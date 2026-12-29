"""Blockbench Desktop MCP integration tools for Mycelial Mind CodeMode.

Connects to Blockbench Desktop (`http://127.0.0.1:3000/bb-mcp`) over a raw TCP socket
to avoid the Windows `v1.11.0` `Transfer-Encoding: chunked` framing quirk in `urllib` /
`http.client`, handles `Mcp-Session-Id` lifecycle and optional auto-launch/shutdown of
Blockbench Desktop, and exposes compact agent-friendly tools for the 94 exported `.bbmodel`
assets under `scripts/model_studio/exports/blockbench/`.
"""

from __future__ import annotations

import atexit
import base64
import json
import os
import re
import shutil
import socket
import struct
import subprocess
import sys
import time
from pathlib import Path
from typing import Any

import server as _s

__all__ = [
    "get_blockbench_status",
    "list_blockbench_models",
    "list_blockbench_tools",
    "call_blockbench_tool",
    "open_blockbench_model",
    "capture_blockbench_screenshot",
    "validate_blockbench_model",
    "export_blockbench_java_block",
    "inspect_blockbench_contact_sheet",
]

_DEFAULT_HOST = "127.0.0.1"
_DEFAULT_PORT = 3000
_DEFAULT_PATH = "/bb-mcp"
_BBMODEL_ROOT = _s.REPO_ROOT / "scripts" / "model_studio" / "exports" / "blockbench"
_MANIFEST_PATH = _BBMODEL_ROOT / "manifest.json"
_SCREENSHOT_DIR = _s.REPO_ROOT / ".agent-tmp" / "blockbench"
_SAFE_NAME_RE = re.compile(r"[^a-zA-Z0-9._-]+")
_CATEGORY_DIRS = {
    "entity": "entities",
    "entities": "entities",
    "block": "blocks",
    "blocks": "blocks",
    "item": "items",
    "items": "items",
}


def _endpoint_config() -> tuple[str, int, str]:
    host = os.environ.get("BLOCKBENCH_MCP_HOST", _DEFAULT_HOST).strip() or _DEFAULT_HOST
    try:
        port = int(os.environ.get("BLOCKBENCH_MCP_PORT", str(_DEFAULT_PORT)))
    except ValueError:
        port = _DEFAULT_PORT
    path = os.environ.get("BLOCKBENCH_MCP_PATH", _DEFAULT_PATH).strip() or _DEFAULT_PATH
    if not path.startswith("/"):
        path = "/" + path
    return host, port, path


def _decode_chunked_or_raw(body: bytes) -> bytes:
    """Decode HTTP chunked body, falling back to raw bytes for unframed JSON (Windows v1.11.0 quirk)."""
    stripped = body.lstrip()
    if stripped.startswith((b"{", b"[", b"data:", b"event:")):
        return stripped
    out = bytearray()
    pos = 0
    total = len(body)
    while pos < total:
        line_end = body.find(b"\r\n", pos)
        if line_end == -1:
            return stripped
        size_token = body[pos:line_end].split(b";", 1)[0].strip()
        try:
            chunk_size = int(size_token, 16)
        except ValueError:
            return stripped
        pos = line_end + 2
        if chunk_size == 0:
            break
        if pos + chunk_size > total:
            return stripped
        out.extend(body[pos : pos + chunk_size])
        pos += chunk_size
        if body[pos : pos + 2] == b"\r\n":
            pos += 2
    return bytes(out) if out else stripped


def _extract_json_rpc_payload(raw_body: bytes) -> dict[str, Any]:
    text = _decode_chunked_or_raw(raw_body).decode("utf-8", errors="replace").strip()
    if not text:
        return {}
    if text.startswith("data:") or "\ndata:" in text:
        data_lines = [
            line.split("data:", 1)[1].strip()
            for line in text.splitlines()
            if line.startswith("data:")
        ]
        text = data_lines[-1] if data_lines else ""
    parsed = json.loads(text) if text else {}
    return parsed if isinstance(parsed, dict) else {"result": parsed}


def _raw_http_post(
    payload: dict[str, Any],
    *,
    session_id: str | None = None,
    timeout_secs: float = 15.0,
) -> tuple[int, str | None, dict[str, Any]]:
    host, port, path = _endpoint_config()
    body = json.dumps(payload).encode("utf-8")
    headers = [
        f"POST {path} HTTP/1.1",
        f"Host: {host}:{port}",
        "Content-Type: application/json",
        "Accept: application/json, text/event-stream",
        f"Content-Length: {len(body)}",
        "Connection: close",
    ]
    if session_id:
        headers.append(f"Mcp-Session-Id: {session_id}")
    req = ("\r\n".join(headers) + "\r\n\r\n").encode("ascii") + body

    with socket.create_connection((host, port), timeout=timeout_secs) as sock:
        sock.settimeout(timeout_secs)
        sock.sendall(req)
        chunks: list[bytes] = []
        while True:
            data = sock.recv(65536)
            if not data:
                break
            chunks.append(data)

    raw = b"".join(chunks)
    sep = raw.find(b"\r\n\r\n")
    if sep == -1:
        raise ConnectionError(f"Invalid HTTP response from Blockbench Desktop at {host}:{port}{path}")

    head = raw[:sep].decode("latin-1", errors="replace")
    status_line = head.splitlines()[0] if head else ""
    parts = status_line.split()
    status_code = int(parts[1]) if len(parts) >= 2 and parts[1].isdigit() else 0

    new_sid: str | None = None
    for line in head.splitlines()[1:]:
        if line.lower().startswith("mcp-session-id:"):
            new_sid = line.split(":", 1)[1].strip()
            break

    parsed = _extract_json_rpc_payload(raw[sep + 4 :])
    return status_code, new_sid, parsed


def _find_blockbench_executable() -> Path | None:
    env_exe = os.environ.get("BLOCKBENCH_EXE", "").strip()
    if env_exe:
        p = Path(env_exe)
        if p.is_file():
            return p
    local_app = os.environ.get("LOCALAPPDATA", "")
    candidates = [
        Path(local_app) / "Programs" / "Blockbench" / "Blockbench.exe" if local_app else None,
        Path(r"C:\Program Files\Blockbench\Blockbench.exe"),
        Path(r"C:\Program Files (x86)\Blockbench\Blockbench.exe"),
    ]
    for cand in candidates:
        if cand is not None and cand.is_file():
            return cand
    found = shutil.which("blockbench") or shutil.which("Blockbench")
    return Path(found) if found else None


class _BlockbenchDesktopClient:
    """Lightweight JSON-RPC session manager for Blockbench Desktop MCP."""

    def __init__(self) -> None:
        self.session_id: str | None = None
        self.server_info: dict[str, Any] = {}
        self.protocol_version: str = ""
        self.launched_proc: subprocess.Popen[Any] | None = None
        self.launched_pid: int | None = None
        self._req_id = 0

    def _next_id(self) -> int:
        self._req_id += 1
        return self._req_id

    def _is_launched_alive(self) -> bool:
        if self.launched_pid is not None:
            return _s._is_pid_alive(self.launched_pid)
        return self.launched_proc is not None and self.launched_proc.poll() is None

    def close_if_launched(self) -> bool:
        proc = self.launched_proc
        pid = self.launched_pid
        self.launched_proc = None
        self.launched_pid = None
        self.session_id = None
        closed = False
        if pid is not None and _s._is_pid_alive(pid):
            try:
                if os.name == "nt":
                    subprocess.run(["taskkill", "/PID", str(pid), "/T", "/F"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=5)
                else:
                    os.kill(pid, 15)
                closed = True
            except (OSError, subprocess.SubprocessError):
                closed = False
        if proc is not None and proc.poll() is None:
            try:
                proc.terminate()
                proc.wait(timeout=5)
                closed = True
            except (OSError, subprocess.SubprocessError):
                try:
                    proc.kill()
                except OSError:
                    closed = False
        return closed

    def ensure_running(self, *, auto_launch: bool = False, timeout_secs: float = 15.0) -> bool:
        if self.session_id:
            try:
                status, _, _ = _raw_http_post(
                    {"jsonrpc": "2.0", "id": self._next_id(), "method": "tools/list", "params": {}},
                    session_id=self.session_id,
                    timeout_secs=min(timeout_secs, 4.0),
                )
                if 200 <= status < 300:
                    return True
            except OSError:
                self.session_id = None

        try:
            self.initialize(timeout_secs=min(timeout_secs, 4.0))
            return True
        except Exception:
            self.session_id = None

        if not auto_launch:
            return False

        exe = _find_blockbench_executable()
        if exe is None:
            return False
        if os.name == "nt":
            pid_proc = subprocess.run(
                ["powershell", "-NoProfile", "-Command", f"(Start-Process -FilePath '{exe}' -PassThru).Id"],
                capture_output=True,
                text=True,
                timeout=10,
            )
            pid_txt = pid_proc.stdout.strip()
            self.launched_pid = int(pid_txt) if pid_txt.isdigit() else None
        else:
            self.launched_proc = subprocess.Popen(
                [str(exe)],
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
            )
        deadline = time.monotonic() + max(timeout_secs, 25.0)
        while time.monotonic() < deadline:
            try:
                self.initialize(timeout_secs=3.0)
                return True
            except Exception:
                time.sleep(0.75)
        return False

    def initialize(self, *, timeout_secs: float = 5.0) -> dict[str, Any]:
        status, sid, data = _raw_http_post(
            {
                "jsonrpc": "2.0",
                "id": self._next_id(),
                "method": "initialize",
                "params": {
                    "protocolVersion": "2025-03-26",
                    "capabilities": {},
                    "clientInfo": {"name": "mycelial-mind-codemode", "version": "1.0"},
                },
            },
            timeout_secs=timeout_secs,
        )
        if status < 200 or status >= 300 or not sid:
            raise ConnectionError(f"Blockbench initialize failed (HTTP {status}, session={sid})")
        self.session_id = sid
        result = data.get("result", {}) if isinstance(data, dict) else {}
        self.server_info = result.get("serverInfo", {})
        self.protocol_version = str(result.get("protocolVersion", ""))
        _raw_http_post(
            {"jsonrpc": "2.0", "method": "notifications/initialized"},
            session_id=sid,
            timeout_secs=timeout_secs,
        )
        return result

    def rpc(
        self,
        method: str,
        params: dict[str, Any] | None = None,
        *,
        auto_launch: bool = False,
        timeout_secs: float = 20.0,
    ) -> dict[str, Any]:
        if not self.ensure_running(auto_launch=auto_launch, timeout_secs=timeout_secs):
            host, port, path = _endpoint_config()
            raise ConnectionError(
                f"Blockbench Desktop MCP is not reachable at http://{host}:{port}{path}. "
                "Open Blockbench Desktop with MCP Server enabled or pass auto_launch=True."
            )

        payload = {"jsonrpc": "2.0", "id": self._next_id(), "method": method, "params": params or {}}
        status, _, data = _raw_http_post(payload, session_id=self.session_id, timeout_secs=timeout_secs)
        if status in (400, 404):
            self.session_id = None
            self.initialize(timeout_secs=5.0)
            status, _, data = _raw_http_post(payload, session_id=self.session_id, timeout_secs=timeout_secs)
        if status < 200 or status >= 300:
            raise RuntimeError(f"Blockbench RPC {method} failed (HTTP {status}): {data}")
        if "error" in data:
            raise RuntimeError(f"Blockbench RPC {method} error: {data['error']}")
        return data.get("result", {}) if isinstance(data.get("result"), dict) else {"value": data.get("result")}


_CLIENT = _BlockbenchDesktopClient()
atexit.register(_CLIENT.close_if_launched)


def _load_manifest() -> dict[str, Any]:
    if not _MANIFEST_PATH.is_file():
        return {"entities": [], "blocks": [], "items": []}
    return json.loads(_MANIFEST_PATH.read_text(encoding="utf-8"))


def _iter_manifest_entries(manifest: dict[str, Any]) -> list[dict[str, Any]]:
    entries: list[dict[str, Any]] = []
    for raw_cat, norm_cat in (("entities", "entity"), ("blocks", "block"), ("items", "item")):
        bucket = manifest.get(raw_cat, [])
        if isinstance(bucket, dict):
            iterable = [{"id": k, **(v if isinstance(v, dict) else {"path": v})} for k, v in bucket.items()]
        elif isinstance(bucket, list):
            iterable = bucket
        else:
            iterable = []
        for item in iterable:
            if not isinstance(item, dict):
                continue
            mid = str(item.get("id") or item.get("name") or "").strip()
            rel = str(item.get("path") or item.get("bbmodel") or "").strip()
            if not mid and rel:
                mid = Path(rel).stem
            if not rel:
                if norm_cat == "entity":
                    rel = f"scripts/model_studio/exports/blockbench/{mid}.bbmodel"
                else:
                    rel = f"scripts/model_studio/exports/blockbench/{raw_cat}/{mid}.bbmodel"
            abs_path = Path(rel) if Path(rel).is_absolute() else (_s.REPO_ROOT / rel)
            if not abs_path.is_file():
                alt = _BBMODEL_ROOT / rel
                if alt.is_file():
                    abs_path = alt
            sheet_path = _BBMODEL_ROOT / "contact_sheets" / raw_cat / f"{mid}.png"
            entries.append({
                "id": mid,
                "category": norm_cat,
                "path": str(abs_path),
                "relative_path": str(abs_path.relative_to(_s.REPO_ROOT)) if abs_path.is_absolute() and _s.REPO_ROOT in abs_path.parents else rel,
                "exists": abs_path.is_file(),
                "animations": item.get("animations", []),
                "contact_sheet_path": str(sheet_path),
                "contact_sheet_exists": sheet_path.is_file(),
            })
    return entries


def _resolve_bbmodel_entry(model_id: str, category: str = "") -> dict[str, Any] | None:
    candidate = Path(model_id)
    if candidate.suffix == ".bbmodel" and candidate.is_file():
        return {
            "id": candidate.stem,
            "category": category or "unknown",
            "path": str(candidate.resolve()),
            "exists": True,
        }
    rel_candidate = _s.REPO_ROOT / model_id
    if rel_candidate.suffix == ".bbmodel" and rel_candidate.is_file():
        return {
            "id": rel_candidate.stem,
            "category": category or "unknown",
            "path": str(rel_candidate.resolve()),
            "exists": True,
        }

    norm_filter = category.strip().lower()
    if norm_filter in _CATEGORY_DIRS:
        norm_filter = {"entities": "entity", "blocks": "block", "items": "item"}.get(norm_filter, norm_filter)
    entries = _iter_manifest_entries(_load_manifest())
    for entry in entries:
        if entry["id"] == model_id and (not norm_filter or entry["category"] == norm_filter):
            return entry
    return None


def _parse_png_dimensions(png_bytes: bytes) -> tuple[int, int]:
    if len(png_bytes) >= 24 and png_bytes[:8] == b"\x89PNG\r\n\x1a\n":
        w, h = struct.unpack(">II", png_bytes[16:24])
        return int(w), int(h)
    return 0, 0


def _save_base64_image(data_url_or_b64: str, output_name: str) -> dict[str, Any]:
    raw_b64 = data_url_or_b64.split(",", 1)[1] if "," in data_url_or_b64 else data_url_or_b64
    png_bytes = base64.b64decode(raw_b64)
    _SCREENSHOT_DIR.mkdir(parents=True, exist_ok=True)
    safe = _SAFE_NAME_RE.sub("_", output_name or f"bb_{int(time.time())}").strip("_") or "bb_shot"
    if not safe.lower().endswith(".png"):
        safe += ".png"
    out_path = _SCREENSHOT_DIR / safe
    out_path.write_bytes(png_bytes)
    width, height = _parse_png_dimensions(png_bytes)
    return {
        "path": str(out_path),
        "size_bytes": len(png_bytes),
        "width": width,
        "height": height,
    }


def _extract_tool_text(result: dict[str, Any]) -> str:
    content = result.get("content", [])
    if isinstance(content, list):
        texts = [str(item.get("text", "")) for item in content if isinstance(item, dict) and item.get("type") == "text"]
        if texts:
            return "\n".join(texts)
    return json.dumps(result, ensure_ascii=False)


def _eval_desktop_js(code: str, *, auto_launch: bool = False, timeout_secs: float = 20.0) -> Any:
    res = _CLIENT.rpc(
        "tools/call",
        {"name": "risky_eval", "arguments": {"code": code}},
        auto_launch=auto_launch,
        timeout_secs=timeout_secs,
    )
    txt = _extract_tool_text(res).strip()
    try:
        return json.loads(txt)
    except Exception:
        return txt


@_s._tool(tags={"blockbench"})
def get_blockbench_status(auto_launch: bool = False, probe_timeout_secs: float = 3.0) -> dict[str, Any]:
    """Check Blockbench Desktop MCP health, active project/mode, and local 94-model manifest summary."""
    host, port, path = _endpoint_config()
    entries = _iter_manifest_entries(_load_manifest())
    counts: dict[str, int] = {"entity": 0, "block": 0, "item": 0}
    for e in entries:
        counts[e["category"]] = counts.get(e["category"], 0) + 1

    running = _CLIENT.ensure_running(auto_launch=auto_launch, timeout_secs=probe_timeout_secs)
    out: dict[str, Any] = {
        "ok": True,
        "desktop_running": running,
        "launched_by_bridge": _CLIENT._is_launched_alive(),
        "endpoint": f"http://{host}:{port}{path}",
        "executable_found": str(_find_blockbench_executable() or ""),
        "manifest_total": len(entries),
        "manifest_counts": counts,
    }
    if not running:
        return out

    try:
        tools_res = _CLIENT.rpc("tools/list", {}, timeout_secs=5.0)
        tools = tools_res.get("tools", [])
        out["server_info"] = _CLIENT.server_info
        out["protocol_version"] = _CLIENT.protocol_version
        out["tool_count"] = len(tools)
        state = _eval_desktop_js(
            "(() => ({ project: Project ? (Project.name || 'untitled') : null, "
            "format: Format ? Format.id : null, "
            "mode: Modes && Modes.selected ? Modes.selected.id : null, "
            "elements: (typeof Outliner !== 'undefined' && Outliner.elements) ? Outliner.elements.length : 0 }))()",
            timeout_secs=5.0,
        )
        if isinstance(state, dict):
            out["active_project"] = state.get("project")
            out["active_format"] = state.get("format")
            out["active_mode"] = state.get("mode")
            out["active_elements"] = state.get("elements")
    except Exception as exc:
        out["warning"] = str(exc)
    return out


@_s._tool(tags={"blockbench"})
def list_blockbench_models(
    category: str = "",
    query: str = "",
    has_animations: bool | None = None,
    limit: int = 100,
) -> dict[str, Any]:
    """List exported `.bbmodel` assets from `scripts/model_studio/exports/blockbench/manifest.json`."""
    entries = _iter_manifest_entries(_load_manifest())
    norm_cat = category.strip().lower()
    norm_cat = {"entities": "entity", "blocks": "block", "items": "item"}.get(norm_cat, norm_cat)
    q = query.strip().lower()
    filtered: list[dict[str, Any]] = []
    for e in entries:
        if norm_cat and e["category"] != norm_cat:
            continue
        if q and q not in e["id"].lower() and q not in e["relative_path"].lower():
            continue
        if has_animations is True and not e.get("animations"):
            continue
        if has_animations is False and e.get("animations"):
            continue
        filtered.append(e)
    capped = filtered[: max(1, min(int(limit), 200))]
    return {
        "ok": True,
        "total_matched": len(filtered),
        "returned": len(capped),
        "models": capped,
    }


@_s._tool(tags={"blockbench"})
def list_blockbench_tools(query: str = "", auto_launch: bool = False) -> dict[str, Any]:
    """Discover live tools registered on Blockbench Desktop MCP, optionally filtered by keyword."""
    try:
        res = _CLIENT.rpc("tools/list", {}, auto_launch=auto_launch, timeout_secs=10.0)
    except Exception as exc:
        return {"ok": False, "error": str(exc)}
    tools = res.get("tools", [])
    q = query.strip().lower()
    matched = [
        {"name": t.get("name", ""), "description": str(t.get("description", ""))[:220]}
        for t in tools
        if not q or q in str(t.get("name", "")).lower() or q in str(t.get("description", "")).lower()
    ]
    return {"ok": True, "total": len(tools), "matched": len(matched), "tools": matched}


@_s._tool(tags={"blockbench"})
def call_blockbench_tool(
    tool_name: str,
    arguments: dict[str, Any] | None = None,
    auto_launch: bool = False,
    timeout_secs: float = 30.0,
) -> dict[str, Any]:
    """Call any live Blockbench Desktop MCP tool via JSON-RPC proxy (saves returned images to `.agent-tmp/blockbench/`)."""
    try:
        res = _CLIENT.rpc(
            "tools/call",
            {"name": tool_name, "arguments": arguments or {}},
            auto_launch=auto_launch,
            timeout_secs=timeout_secs,
        )
    except Exception as exc:
        return {"ok": False, "tool": tool_name, "error": str(exc)}

    saved_images: list[dict[str, Any]] = []
    texts: list[str] = []
    content = res.get("content", [])
    if isinstance(content, list):
        for idx, item in enumerate(content):
            if not isinstance(item, dict):
                continue
            ctype = item.get("type")
            if ctype == "image" and item.get("data"):
                saved_images.append(_save_base64_image(str(item["data"]), f"{tool_name}_{idx}.png"))
            elif ctype == "text":
                texts.append(str(item.get("text", "")))
    out: dict[str, Any] = {
        "ok": not bool(res.get("isError", False)),
        "tool": tool_name,
        "text": "\n".join(texts)[:8000],
    }
    if saved_images:
        out["images"] = saved_images
    return out


@_s._tool(tags={"blockbench"})
def open_blockbench_model(
    model_id: str,
    category: str = "",
    auto_launch: bool = True,
    show_conditional_layers: bool = False,
    animation: str = "",
) -> dict[str, Any]:
    """Open any `.bbmodel` from `manifest.json` (or path) in Blockbench Desktop, optionally toggling rank/phase layers or animation."""
    entry = _resolve_bbmodel_entry(model_id, category)
    if entry is None or not entry.get("exists"):
        return {"ok": False, "error": f"Model not found in manifest or disk: {model_id}"}

    bb_path = Path(entry["path"]).resolve()
    js_path = json.dumps(str(bb_path))
    js_name = json.dumps(bb_path.name)
    js_show_cond = "true" if show_conditional_layers else "false"
    js_anim = json.dumps(animation.strip())
    code = (
        f"(() => {{"
        f" const fs = require('fs');"
        f" const filePath = {js_path};"
        f" const content = fs.readFileSync(filePath, 'utf8');"
        f" loadModelFile({{ content, path: filePath, name: {js_name} }});"
        f" if ({js_show_cond} && typeof Group !== 'undefined') {{"
        f"   for (const g of Group.all) {{"
        f"     if (/^(mutated|elite|phase2|phase3|p2_|p3_)/i.test(g.name)) g.visibility = true;"
        f"   }}"
        f"   Canvas.updateVisibility();"
        f" }}"
        f" const reqAnim = {js_anim};"
        f" let activeAnim = null;"
        f" if (reqAnim && typeof Animation !== 'undefined' && Animation.all) {{"
        f"   const found = Animation.all.find(a => a.name === reqAnim);"
        f"   if (found) {{ found.select(); activeAnim = found.name; }}"
        f" }}"
        f" return JSON.stringify({{"
        f"   opened: Project ? Project.name : null,"
        f"   format: Format ? Format.id : null,"
        f"   elements: (typeof Outliner !== 'undefined' && Outliner.elements) ? Outliner.elements.length : 0,"
        f"   groups: (typeof Group !== 'undefined' && Group.all) ? Group.all.length : 0,"
        f"   animations: (typeof Animation !== 'undefined' && Animation.all) ? Animation.all.map(a => a.name) : [],"
        f"   selected_animation: activeAnim"
        f" }});"
        f"}})()"
    )
    try:
        info = _eval_desktop_js(code, auto_launch=auto_launch, timeout_secs=25.0)
    except Exception as exc:
        return {"ok": False, "model_id": entry["id"], "error": str(exc)}
    return {"ok": True, "model_id": entry["id"], "category": entry["category"], "path": str(bb_path), "desktop": info}


@_s._tool(tags={"blockbench"})
def capture_blockbench_screenshot(
    output_name: str = "",
    mode: str = "viewport",
    auto_launch: bool = False,
) -> dict[str, Any]:
    """Capture Blockbench Desktop viewport or full app screenshot into `.agent-tmp/blockbench/` and return compact metadata."""
    norm_mode = mode.strip().lower()
    if norm_mode == "app":
        res = call_blockbench_tool("capture_app_screenshot", {}, auto_launch=auto_launch, timeout_secs=15.0)
        if not res.get("ok"):
            return res
        imgs = res.get("images", [])
        if imgs:
            return {"ok": True, "mode": "app", **imgs[0]}
        return {"ok": False, "mode": "app", "error": "Desktop returned no image content"}

    try:
        data_url = _eval_desktop_js(
            "(() => (typeof Preview !== 'undefined' && Preview.selected && Preview.selected.canvas) "
            "? Preview.selected.canvas.toDataURL('image/png') : '')()",
            auto_launch=auto_launch,
            timeout_secs=15.0,
        )
    except Exception as exc:
        return {"ok": False, "mode": "viewport", "error": str(exc)}
    if not isinstance(data_url, str) or not data_url.startswith("data:image/png;base64,"):
        return {"ok": False, "mode": "viewport", "error": "No active Blockbench viewport canvas found."}
    saved = _save_base64_image(data_url, output_name or "bb_viewport.png")
    return {"ok": True, "mode": "viewport", **saved}


@_s._tool(tags={"blockbench"})
def validate_blockbench_model(
    model_id: str,
    category: str = "",
    check_textures: bool = True,
) -> dict[str, Any]:
    """Validate a `.bbmodel` structurally (UUIDs, outliner refs, faces, embedded textures, transparent 3D sprite guards)."""
    entry = _resolve_bbmodel_entry(model_id, category)
    if entry is None or not entry.get("exists"):
        return {"ok": False, "error": f"Model not found: {model_id}"}

    bb_path = Path(entry["path"])
    data = json.loads(bb_path.read_text(encoding="utf-8"))
    errors: list[str] = []
    warnings: list[str] = []

    elements = data.get("elements", [])
    elem_uuids: set[str] = set()
    for idx, elem in enumerate(elements):
        uid = elem.get("uuid")
        if not uid:
            errors.append(f"elements[{idx}] missing uuid")
        elif uid in elem_uuids:
            errors.append(f"duplicate element uuid: {uid}")
        else:
            elem_uuids.add(uid)
        if not elem.get("faces"):
            warnings.append(f"elements[{idx}] ({elem.get('name', '?')}) has no explicit faces")

    textures = data.get("textures", [])
    used_tex_ids = {
        str(fv.get("texture"))
        for elem in elements
        for fv in elem.get("faces", {}).values()
        if isinstance(fv, dict) and fv.get("texture") is not None
    }
    for idx, tex in enumerate(textures):
        if not tex.get("uuid"):
            errors.append(f"textures[{idx}] missing uuid")
        if check_textures and str(tex.get("id")) in used_tex_ids and tex.get("source"):
            try:
                from PIL import Image
                import io

                b64 = str(tex["source"]).split(",", 1)[1] if "," in str(tex["source"]) else str(tex["source"])
                im = Image.open(io.BytesIO(base64.b64decode(b64))).convert("RGBA")
                tr_cnt = sum(1 for a in im.getchannel("A").get_flattened_data() if a < 255)
                fmt = data.get("meta", {}).get("model_format")
                if fmt == "java_block" and tr_cnt > 0:
                    errors.append(f"textures[{idx}] ({tex.get('name')}) has {tr_cnt} transparent pixels on 3D java_block faces")
            except Exception as exc:
                warnings.append(f"textures[{idx}] alpha check skipped: {exc}")

    return {
        "ok": not errors,
        "model_id": entry["id"],
        "category": entry["category"],
        "format": data.get("meta", {}).get("model_format"),
        "format_version": data.get("meta", {}).get("format_version"),
        "element_count": len(elements),
        "texture_count": len(textures),
        "animation_count": len(data.get("animations", [])),
        "errors": errors,
        "warnings": warnings,
    }


@_s._tool(tags={"blockbench"})
def export_blockbench_java_block(
    model_id: str,
    category: str = "",
    output_path: str = "",
    particle: str = "",
) -> dict[str, Any]:
    """Export a `java_block` `.bbmodel` to normalized Minecraft 1.21.1 JSON (`models/{block,item}/<id>.json`)."""
    entry = _resolve_bbmodel_entry(model_id, category)
    if entry is None or not entry.get("exists"):
        return {"ok": False, "error": f"Model not found: {model_id}"}

    bb_path = Path(entry["path"])
    data = json.loads(bb_path.read_text(encoding="utf-8"))
    fmt = data.get("meta", {}).get("model_format")
    if fmt != "java_block":
        return {"ok": False, "error": f"Model {entry['id']} has format '{fmt}', expected 'java_block'"}

    kind = "block" if entry["category"] == "block" else "item"
    tex_map: dict[str, str] = {}
    for tex in data.get("textures", []):
        tid = str(tex.get("id", "0"))
        name = Path(str(tex.get("name", entry["id"]))).stem
        folder = str(tex.get("folder", "")).strip("/").lower()
        if folder not in ("block", "item"):
            cand_block = _s.RESOURCES_ROOT / "assets" / "mycelialmind" / "textures" / "block" / f"{name}.png"
            folder = "block" if cand_block.is_file() else "item"
        tex_map[tid] = f"mycelialmind:{folder}/{name}"
    if particle:
        tex_map["particle"] = particle
    elif "particle" not in tex_map:
        tex_map["particle"] = f"mycelialmind:{kind}/{entry['id']}"

    exported_elements: list[dict[str, Any]] = []
    for elem in data.get("elements", []):
        faces_out: dict[str, Any] = {}
        for fname, fv in elem.get("faces", {}).items():
            if not isinstance(fv, dict):
                continue
            f_entry: dict[str, Any] = {"uv": fv.get("uv", [0, 0, 16, 16])}
            if fv.get("texture") is not None:
                f_entry["texture"] = f"#{fv['texture']}"
            if fv.get("rotation"):
                f_entry["rotation"] = fv["rotation"]
            if fv.get("cullface"):
                f_entry["cullface"] = fv["cullface"]
            faces_out[fname] = f_entry
        e_out: dict[str, Any] = {
            "name": elem.get("name", "cube"),
            "from": elem["from"],
            "to": elem["to"],
            "faces": faces_out,
        }
        if elem.get("rotation") and any(elem["rotation"]):
            rot = elem["rotation"]
            for axis, val in zip(("x", "y", "z"), rot):
                if val:
                    e_out["rotation"] = {"origin": elem.get("origin", [8, 8, 8]), "axis": axis, "angle": val}
                    break
        exported_elements.append(e_out)

    normalized: dict[str, Any] = {"credit": "Made with Blockbench"}
    if kind == "block":
        normalized["parent"] = "minecraft:block/block"
    normalized["textures"] = tex_map
    normalized["elements"] = exported_elements
    if kind == "item" and isinstance(data.get("display"), dict):
        normalized["display"] = data["display"]

    dst = Path(output_path) if output_path else (
        _s.RESOURCES_ROOT / "assets" / "mycelialmind" / "models" / kind / f"{entry['id']}.json"
    )
    dst.parent.mkdir(parents=True, exist_ok=True)
    dst.write_text(json.dumps(normalized, indent=2) + "\n", encoding="utf-8")
    return {
        "ok": True,
        "model_id": entry["id"],
        "output_path": str(dst),
        "element_count": len(exported_elements),
        "textures": tex_map,
    }


@_s._tool(tags={"blockbench"})
def inspect_blockbench_contact_sheet(
    model_id: str,
    category: str = "",
    render_if_missing: bool = False,
    size: int = 256,
) -> dict[str, Any]:
    """Return path/metadata for a model's 6-view contact sheet, optionally rendering it via `render_bbmodel_sheets.py`."""
    entry = _resolve_bbmodel_entry(model_id, category)
    if entry is None:
        return {"ok": False, "error": f"Model not found: {model_id}"}
    sheet = Path(entry.get("contact_sheet_path", ""))
    if not sheet.is_file() and render_if_missing:
        cmd = [
            sys.executable,
            "scripts/model_studio/render_bbmodel_sheets.py",
            "--size",
            str(max(64, min(int(size), 1024))),
            "--only",
            entry["id"],
        ]
        try:
            proc = subprocess.run(cmd, cwd=str(_s.REPO_ROOT), capture_output=True, text=True, timeout=120)
            if proc.returncode != 0:
                return {"ok": False, "model_id": entry["id"], "error": (proc.stderr or proc.stdout)[:1000]}
        except Exception as exc:
            return {"ok": False, "model_id": entry["id"], "error": str(exc)}
    exists = sheet.is_file()
    return {
        "ok": exists,
        "model_id": entry["id"],
        "category": entry["category"],
        "path": str(sheet),
        "exists": exists,
        "size_bytes": sheet.stat().st_size if exists else 0,
    }
