#!/usr/bin/env python3
"""Antigravity lifecycle hook reinforcing automatic `deslop` review before `git commit`."""

from __future__ import annotations

import ast
import json
import re
import subprocess
import sys
import textwrap
from pathlib import Path
from typing import Any, Sequence

REPO_ROOT = Path(__file__).resolve().parents[1]
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from scripts import antislop_delivery_gate, deslop_check  # noqa: E402

_GIT_COMMIT_RE = re.compile(r"(?:^|[;&|\r\n]\s*)(?:git(?:\.exe)?\s+(?:[^;&|\r\n]*?\s+)?commit\b)")
_GIT_ADD_RE = re.compile(r"(?:^|[;&|\r\n]\s*)(?:git(?:\.exe)?\s+(?:[^;&|\r\n]*?\s+)?add\b)")
_DESLOP_CMD_RE = re.compile(r"(?:deslop_check\.py|\bdeslop:check(?::staged)?\b)", re.IGNORECASE)
_GATE_CMD_RE = re.compile(r"(?:antislop_delivery_gate\.py|\bantislop:gate(?::staged)?\b)", re.IGNORECASE)
_EXIT_CODE_RE = re.compile(r"Command exited with code\s+(-?\d+)", re.IGNORECASE)
_GATE_NO_STAMP_RE = re.compile(r"(?:^|\s)--no-stamp(?:\s|$)")
_WORKTREE_HINT_RE = re.compile(
    r"""(?:["']worktree_path["']\s*:\s*|\bworktree_path\s*=\s*)["']([^"']+)["']""",
    re.IGNORECASE,
)
_PATH_HINT_RES = (
    re.compile(r"""(?:Push-Location|Set-Location|cd)\s+["']([^"']+)["']""", re.IGNORECASE),
    re.compile(r"""(?:Push-Location|Set-Location|cd)\s+([^\s;&|]+)""", re.IGNORECASE),
    re.compile(r"""git(?:\.exe)?\s+-C\s+["']([^"']+)["']""", re.IGNORECASE),
    re.compile(r"""git(?:\.exe)?\s+-C\s+([^\s;&|]+)""", re.IGNORECASE),
)

_SESSION_REMINDER = (
    "Puerta obligatoria Antislop Delivery Gate y deslop activa en cada sesion (incluso backend, datos o tests): "
    "antes de cualquier `git commit`, ejecuta `python scripts/antislop_delivery_gate.py --base origin/main` "
    "(o `task antislop:gate`) para emitir el reporte PASS/FAIL y sellar el diff actual, mas `run_deslop_check` "
    "en CodeMode si tocas Java/Python/PowerShell. `PreToolUse` bloqueara `git commit` ante Hard Gates "
    "(R-02 rayas, R-16 buzzwords, emojis en headings/bullets MD, hallazgos de deslop) o falta del sello PASS "
    "(bypass explicito solo con `--no-verify`)."
)


def _run_git(args: list[str], cwd: Path) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        ["git", *args],
        cwd=str(cwd),
        env=deslop_check._sanitize_git_env(),
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )


def _is_git_worktree(path: Path) -> bool:
    if not path.is_dir():
        return False
    res = _run_git(["rev-parse", "--is-inside-work-tree"], path)
    return res.returncode == 0 and res.stdout.strip().lower() == "true"


def resolve_target_repo_root(command_line: str, payload_cwd: str = "") -> Path:
    """Resolve the git worktree targeted by `command_line`, falling back to `payload_cwd` or REPO_ROOT."""
    candidates: list[Path] = []
    for pat in _PATH_HINT_RES:
        for match in pat.finditer(command_line):
            raw = match.group(1).strip()
            if raw:
                candidates.append(Path(raw))
    if payload_cwd:
        candidates.append(Path(payload_cwd))
    candidates.append(REPO_ROOT)

    for cand in candidates:
        if not cand.is_absolute() and payload_cwd:
            cand = (Path(payload_cwd) / cand).resolve()
        if _is_git_worktree(cand):
            top = _run_git(["rev-parse", "--show-toplevel"], cand)
            if top.returncode == 0 and top.stdout.strip():
                return Path(top.stdout.strip()).resolve()
            return cand.resolve()
    return REPO_ROOT


def _split_command_segments(command_line: str) -> list[str]:
    """Split a shell command line on `;`, `&&`, `||`, `|`, or newlines outside quotes."""
    segments: list[str] = []
    buf: list[str] = []
    quote: str | None = None
    i = 0
    n = len(command_line)
    while i < n:
        ch = command_line[i]
        if quote is not None:
            buf.append(ch)
            if ch == "\\" and quote == '"' and i + 1 < n:
                buf.append(command_line[i + 1])
                i += 2
                continue
            if ch == quote:
                quote = None
            i += 1
            continue
        if ch in ("'", '"'):
            quote = ch
            buf.append(ch)
            i += 1
            continue
        if ch in (";", "|", "\r", "\n"):
            seg = "".join(buf).strip()
            if seg:
                segments.append(seg)
            buf.clear()
            if ch == "|" and i + 1 < n and command_line[i + 1] == "|":
                i += 2
            else:
                i += 1
            continue
        if ch == "&" and i + 1 < n and command_line[i + 1] == "&":
            seg = "".join(buf).strip()
            if seg:
                segments.append(seg)
            buf.clear()
            i += 2
            continue
        buf.append(ch)
        i += 1
    tail = "".join(buf).strip()
    if tail:
        segments.append(tail)
    return segments


def _tokenize_segment(segment: str) -> list[str]:
    """Quote-aware tokenizer preserving Windows backslashes inside unquoted/quoted paths."""
    tokens: list[str] = []
    buf: list[str] = []
    quote: str | None = None
    i = 0
    n = len(segment)
    while i < n:
        ch = segment[i]
        if quote is not None:
            if ch == quote:
                quote = None
            elif ch == "\\" and quote == '"' and i + 1 < n and segment[i + 1] in ('"', "\\"):
                buf.append(segment[i + 1])
                i += 2
                continue
            else:
                buf.append(ch)
            i += 1
            continue
        if ch in ("'", '"'):
            quote = ch
            i += 1
            continue
        if ch.isspace():
            if buf:
                tokens.append("".join(buf))
                buf.clear()
            i += 1
            continue
        buf.append(ch)
        i += 1
    if buf:
        tokens.append("".join(buf))
    return tokens


def _find_git_subcommand(tokens: list[str]) -> tuple[str, int] | None:
    """Return `(subcommand, index)` when `tokens` invokes `git`/`git.exe`."""
    if not tokens:
        return None
    exe = Path(tokens[0]).name.lower()
    if exe not in ("git", "git.exe"):
        return None
    i = 1
    while i < len(tokens):
        tok = tokens[i]
        if tok in ("-C", "-c", "--git-dir", "--work-tree", "--namespace"):
            i += 2
            continue
        if tok.startswith("-"):
            i += 1
            continue
        return tok.lower(), i
    return None


def _has_real_no_verify_flag(command_line: str) -> bool:
    """Return True only when `--no-verify` is passed as a real flag to `git commit`."""
    for seg in _split_command_segments(command_line):
        tokens = _tokenize_segment(seg)
        sub = _find_git_subcommand(tokens)
        if sub is None or sub[0] != "commit":
            continue
        i = sub[1] + 1
        while i < len(tokens):
            tok = tokens[i]
            if tok == "--":
                break
            if tok in ("-m", "--message", "-F", "--file", "-C", "--reuse-message", "-c", "--reedit-message", "--author", "--date"):
                i += 2
                continue
            if tok == "--no-verify":
                return True
            i += 1
    return False


def _extract_chained_git_add_paths(command_line: str) -> list[str]:
    """Return explicit file paths from chained `git add` segments, or `[]` if broad/dynamic."""
    collected: list[str] = []
    saw_add = False
    for seg in _split_command_segments(command_line):
        tokens = _tokenize_segment(seg)
        sub = _find_git_subcommand(tokens)
        if sub is None or sub[0] != "add":
            continue
        saw_add = True
        after_dd = False
        for tok in tokens[sub[1] + 1 :]:
            if tok == "--" and not after_dd:
                after_dd = True
                continue
            if not after_dd and tok.startswith("-"):
                if tok in ("-A", "--all", "-u", "--update", "-p", "--patch"):
                    return []
                continue
            norm = tok.replace("\\", "/").lstrip("./")
            if not norm or norm == "." or "*" in norm or "?" in norm or "[" in norm:
                return []
            if norm not in collected:
                collected.append(norm)
    return collected if saw_add else []


def _is_mcp_execute_deslop_call(code: str) -> bool:
    """Return True when CodeMode `execute` code actually calls deslop or changed preflight audit."""
    if not code.strip():
        return False
    wrapped = "async def _mycelial_hook_check():\n" + textwrap.indent(code, "    ")
    try:
        tree = ast.parse(wrapped)
    except SyntaxError:
        return False
    for node in ast.walk(tree):
        if not isinstance(node, ast.Call):
            continue
        func = node.func
        if not isinstance(func, ast.Name) or func.id != "call_tool":
            continue
        if not node.args or not isinstance(node.args[0], ast.Constant) or not isinstance(node.args[0].value, str):
            continue
        target_tool = node.args[0].value
        if target_tool == "run_deslop_check":
            return True
        if target_tool == "run_preflight_audit":
            mode_val = "changed"
            if len(node.args) >= 2 and isinstance(node.args[1], ast.Dict):
                for k, v in zip(node.args[1].keys, node.args[1].values):
                    if isinstance(k, ast.Constant) and k.value == "mode" and isinstance(v, ast.Constant):
                        mode_val = str(v.value).lower()
            if mode_val not in ("fast", "full"):
                return True
    return False


def _post_tool_use_succeeded(payload: dict[str, Any]) -> bool:
    """Verify PostToolUse did not fail and did not return deslop findings."""
    if payload.get("error"):
        return False
    for key in ("toolOutput", "toolResult", "result", "output"):
        raw = payload.get(key)
        if raw is None:
            continue
        data: Any = raw
        if isinstance(raw, str):
            stripped = raw.strip()
            if not stripped:
                continue
            exit_m = _EXIT_CODE_RE.search(stripped)
            if exit_m and int(exit_m.group(1)) != 0:
                return False
            if "Antislop Delivery Gate: FAIL" in stripped:
                return False
            if stripped.startswith("{"):
                try:
                    data = json.loads(stripped)
                except json.JSONDecodeError:
                    continue
            else:
                continue
        if isinstance(data, dict):
            if data.get("ok") is False:
                return False
            if str(data.get("status") or "").upper() == "FAIL":
                return False
            findings = data.get("findings")
            if isinstance(findings, list) and len(findings) > 0:
                return False
            blockers = data.get("blockers")
            if isinstance(blockers, list) and len(blockers) > 0:
                return False
            exit_code = data.get("exit_code")
            if isinstance(exit_code, int) and exit_code != 0:
                return False
    return True


def _get_raw_diff(
    repo_root: Path,
    *,
    staged_only: bool,
    paths: Sequence[str] | None = None,
) -> str:
    """Return raw unified=0 diff text for the target commit scope."""
    path_args = ["--", *paths] if paths else []
    if staged_only:
        res = _run_git(["diff", "--cached", "--unified=0", "--no-color", *path_args], repo_root)
        return res.stdout if res.returncode == 0 else ""
    res_working = _run_git(["diff", "--unified=0", "--no-color", "HEAD", *path_args], repo_root)
    return res_working.stdout if res_working.returncode == 0 else ""


def _get_inspectable_diff_info(
    repo_root: Path,
    *,
    staged_only: bool,
    paths: Sequence[str] | None = None,
) -> tuple[list[str], str]:
    """Return `(sorted_inspectable_files, sha256_hex)` for the target diff scope."""
    path_args = ["--", *paths] if paths else []
    if staged_only:
        res = _run_git(["diff", "--cached", "--unified=0", "--no-color", *path_args], repo_root)
        diff_text = res.stdout if res.returncode == 0 else ""
    else:
        base_ref = "HEAD"
        for cand in ("origin/main", "main", "HEAD"):
            chk = _run_git(["rev-parse", "--verify", "--quiet", f"{cand}^{{commit}}"], repo_root)
            if chk.returncode == 0:
                base_ref = cand
                break
        res_committed = _run_git(["diff", "--unified=0", "--no-color", f"{base_ref}...HEAD", *path_args], repo_root)
        res_working = _run_git(["diff", "--unified=0", "--no-color", "HEAD", *path_args], repo_root)
        parts = [res_committed.stdout if res_committed.returncode == 0 else ""]
        if res_working.returncode == 0 and res_working.stdout.strip():
            parts.append(res_working.stdout)
        diff_text = "\n".join(p for p in parts if p)

    return deslop_check.compute_diff_fingerprint(diff_text)


def _stamp_path(payload: dict[str, Any], repo_root: Path) -> Path:
    art_dir = str(payload.get("artifactDirectoryPath") or "").strip()
    if art_dir:
        return Path(art_dir) / "scratch" / ".deslop_reviewed.json"
    return repo_root / ".agent-tmp" / "deslop_reviewed.json"


def _gate_stamp_path(payload: dict[str, Any], repo_root: Path) -> Path:
    art_dir = str(payload.get("artifactDirectoryPath") or "").strip()
    if art_dir:
        return Path(art_dir) / "scratch" / ".antislop_gate.json"
    return repo_root / ".agent-tmp" / "antislop_gate.json"


def _load_stamps(path: Path) -> dict[str, Any]:
    if not path.is_file():
        return {}
    try:
        data = json.loads(path.read_text(encoding="utf-8", errors="replace"))
        return data if isinstance(data, dict) else {}
    except (OSError, json.JSONDecodeError):
        return {}


def _save_stamps(path: Path, data: dict[str, Any]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False), encoding="utf-8")


def _stamp_key(payload: dict[str, Any], repo_root: Path) -> str:
    conv_id = str(payload.get("conversationId") or "default").strip() or "default"
    return f"{conv_id}::{repo_root.as_posix().lower()}"


def _handle_post_tool_use(payload: dict[str, Any]) -> dict[str, Any]:
    if not _post_tool_use_succeeded(payload):
        return {}
    tool_call = payload.get("toolCall") or {}
    tool_name = str(tool_call.get("name") or "")
    args = tool_call.get("args") or {}

    matched_deslop = False
    matched_gate = False
    command_line = ""
    worktree_hint = ""
    if tool_name == "run_command":
        command_line = str(args.get("CommandLine") or "")
        matched_deslop = bool(_DESLOP_CMD_RE.search(command_line))
        matched_gate = bool(_GATE_CMD_RE.search(command_line)) and not bool(_GATE_NO_STAMP_RE.search(command_line))
    elif tool_name == "call_mcp_tool":
        server_name = str(args.get("ServerName") or "")
        mcp_tool = str(args.get("ToolName") or "")
        mcp_args = args.get("Arguments") or {}
        code = str(mcp_args.get("code") or "") if isinstance(mcp_args, dict) else ""
        if server_name == "mycelial-mind-dev":
            if mcp_tool == "run_deslop_check":
                matched_deslop = True
            elif mcp_tool == "execute":
                matched_deslop = _is_mcp_execute_deslop_call(code)
        if matched_deslop and code:
            wt_m = _WORKTREE_HINT_RE.search(code)
            if wt_m:
                worktree_hint = wt_m.group(1).strip()

    if not matched_deslop and not matched_gate:
        return {}

    target_root = resolve_target_repo_root(
        command_line,
        worktree_hint or str(payload.get("cwd") or ""),
    )

    if matched_deslop or matched_gate:
        _, staged_hash = _get_inspectable_diff_info(target_root, staged_only=True)
        _, combined_hash = _get_inspectable_diff_info(target_root, staged_only=False)
        hashes = [h for h in (staged_hash, combined_hash) if h]
        if hashes:
            stamp_file = _stamp_path(payload, target_root)
            stamps = _load_stamps(stamp_file)
            stamps[_stamp_key(payload, target_root)] = {
                "hashes": hashes,
                "staged_hash": staged_hash,
                "combined_hash": combined_hash,
            }
            _save_stamps(stamp_file, stamps)

    if matched_gate:
        _, staged_diff = antislop_delivery_gate.collect_diff_text(target_root, staged_only=True)
        _, combined_diff = antislop_delivery_gate.collect_diff_text(target_root, staged_only=False)
        _, gate_staged_hash = antislop_delivery_gate.compute_gate_fingerprint(staged_diff)
        _, gate_combined_hash = antislop_delivery_gate.compute_gate_fingerprint(combined_diff)
        gate_hashes = [h for h in (gate_staged_hash, gate_combined_hash) if h]
        if gate_hashes:
            antislop_delivery_gate.write_gate_stamp(
                _gate_stamp_path(payload, target_root),
                conversation_id=str(payload.get("conversationId") or "default"),
                repo_root=target_root,
                hashes=gate_hashes,
                status="PASS",
                scope="Stamped",
            )
    return {}


def _handle_pre_tool_use(payload: dict[str, Any]) -> dict[str, Any]:
    tool_call = payload.get("toolCall") or {}
    if str(tool_call.get("name") or "") != "run_command":
        return {"decision": "allow"}

    args = tool_call.get("args") or {}
    command_line = str(args.get("CommandLine") or "")
    if not _GIT_COMMIT_RE.search(command_line):
        return {"decision": "allow"}
    if _has_real_no_verify_flag(command_line):
        return {"decision": "allow"}

    target_root = resolve_target_repo_root(command_line, str(payload.get("cwd") or ""))
    has_chained_add = bool(_GIT_ADD_RE.search(command_line))
    chained_paths = _extract_chained_git_add_paths(command_line) if has_chained_add else []
    staged_files, staged_hash = _get_inspectable_diff_info(target_root, staged_only=True)
    _, raw_staged_diff = antislop_delivery_gate.collect_diff_text(target_root, staged_only=True)
    all_staged_files, _ = antislop_delivery_gate.compute_gate_fingerprint(raw_staged_diff)
    use_staged_only = (not has_chained_add) and bool(all_staged_files)
    scope_paths: list[str] | None = None

    if use_staged_only:
        inspectable, current_hash = staged_files, staged_hash
        target_diff = raw_staged_diff
        resolved_base = "INDEX"
    elif chained_paths:
        scope_paths = chained_paths
        inspectable, current_hash = _get_inspectable_diff_info(target_root, staged_only=False, paths=scope_paths)
        resolved_base, target_diff = antislop_delivery_gate.collect_diff_text(
            target_root,
            staged_only=False,
            paths=scope_paths,
        )
    else:
        inspectable, current_hash = _get_inspectable_diff_info(target_root, staged_only=False)
        resolved_base, target_diff = antislop_delivery_gate.collect_diff_text(target_root, staged_only=False)

    all_changed, gate_hash = antislop_delivery_gate.compute_gate_fingerprint(target_diff)
    if not all_changed:
        return {"decision": "allow"}

    gate_report = antislop_delivery_gate.evaluate_diff_text(
        target_diff,
        target_root,
        base_ref=resolved_base,
        staged_only=use_staged_only,
    )
    if gate_report["status"] == "FAIL":
        blockers = gate_report["blockers"]
        preview = "; ".join(
            f"{b['file']}:{b['line']} ({b['rule']})" if b["line"] else f"{b['file']} ({b['rule']})"
            for b in blockers[:5]
        )
        return {
            "decision": "deny",
            "reason": (
                f"Antislop Delivery Gate FAIL ({len(blockers)} bloqueo(s)): {preview}. "
                "Corrige los Hard Gates (R-02 rayas, R-16 buzzwords, emojis MD o slop de deslop_check) "
                "y vuelve a ejecutar `python scripts/antislop_delivery_gate.py` (o `task antislop:gate`) "
                "antes de hacer `git commit` (bypass explicito solo con `--no-verify`)."
            ),
        }

    gate_stamps = _load_stamps(_gate_stamp_path(payload, target_root))
    gate_entry = gate_stamps.get(_stamp_key(payload, target_root)) or {}
    gate_hashes = gate_entry.get("hashes") if isinstance(gate_entry, dict) else []
    gate_combined_ok = False
    if scope_paths:
        _, full_combined_diff = antislop_delivery_gate.collect_diff_text(target_root, staged_only=False)
        _, full_gate_hash = antislop_delivery_gate.compute_gate_fingerprint(full_combined_diff)
        gate_combined_ok = isinstance(gate_hashes, list) and full_gate_hash in gate_hashes

    if (not isinstance(gate_hashes, list) or gate_hash not in gate_hashes) and not gate_combined_ok:
        return {
            "decision": "deny",
            "reason": (
                "Antislop Delivery Gate pendiente: en cada sesion (incluso backend, datos o tests) "
                "ejecuta primero `python scripts/antislop_delivery_gate.py --base origin/main` "
                "(o `task antislop:gate`) para emitir el reporte PASS/FAIL y sellar el diff actual "
                "antes de hacer `git commit` (bypass explicito solo con `--no-verify`)."
            ),
        }

    if inspectable:
        stamps = _load_stamps(_stamp_path(payload, target_root))
        entry = stamps.get(_stamp_key(payload, target_root)) or {}
        recorded_hashes = entry.get("hashes") if isinstance(entry, dict) else []
        combined_ok = False
        if scope_paths and isinstance(entry, dict) and entry.get("combined_hash"):
            _, full_combined = _get_inspectable_diff_info(target_root, staged_only=False)
            combined_ok = full_combined == entry.get("combined_hash")
        if (not isinstance(recorded_hashes, list) or current_hash not in recorded_hashes) and not combined_ok:
            return {
                "decision": "deny",
                "reason": (
                    "Puerta deslop (Antigravity): ejecuta primero `.agents/skills/deslop/SKILL.md` "
                    "(`await call_tool(\"run_deslop_check\", {\"base_ref\": \"origin/main\", \"include_diff\": True})` "
                    "en CodeMode o `task deslop:check` + revision semantica del diff) sobre los cambios actuales "
                    "antes de reintentar `git commit` (o usa `--no-verify` solo ante un falso positivo justificado)."
                ),
            }

    return {"decision": "allow"}


def handle_hook_event(payload: dict[str, Any]) -> dict[str, Any]:
    """Dispatch an Antigravity lifecycle hook payload and return strict camelCase JSON."""
    event_name = str(payload.get("hookEventName") or "")
    if event_name == "SessionStart":
        return {"injectSteps": [{"systemMessage": {"systemMessage": _SESSION_REMINDER}}]}
    if event_name == "PostToolUse":
        return _handle_post_tool_use(payload)
    if event_name == "PreToolUse":
        return _handle_pre_tool_use(payload)
    return {}


def _should_fail_closed(payload: Any) -> bool:
    """Return True when an error occurred while inspecting a `git commit` PreToolUse call."""
    if not isinstance(payload, dict) or str(payload.get("hookEventName") or "") != "PreToolUse":
        return False
    tool_call = payload.get("toolCall")
    if not isinstance(tool_call, dict) or str(tool_call.get("name") or "") != "run_command":
        return False
    args = tool_call.get("args")
    cmd = str(args.get("CommandLine") or "") if isinstance(args, dict) else ""
    return bool(_GIT_COMMIT_RE.search(cmd)) and not _has_real_no_verify_flag(cmd)


def main() -> int:
    payload: Any = {}
    try:
        raw = sys.stdin.read()
        payload = json.loads(raw) if raw.strip() else {}
        result = handle_hook_event(payload) if isinstance(payload, dict) else {}
    except Exception as exc:
        if _should_fail_closed(payload):
            result = {
                "decision": "deny",
                "reason": (
                    f"Puerta deslop (Antigravity) fail-closed al verificar git commit: {exc}. "
                    "Corrige el error del hook o usa `--no-verify` solo ante un falso positivo justificado."
                ),
            }
        else:
            print(f"[antigravity-deslop-hook] fail-open: {exc}", file=sys.stderr)
            result = {}
    print(json.dumps(result, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
