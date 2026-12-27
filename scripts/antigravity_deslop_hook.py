#!/usr/bin/env python3
"""Antigravity lifecycle hook reinforcing automatic `deslop` review before `git commit`."""

from __future__ import annotations

import json
import re
import subprocess
import sys
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parents[1]
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from scripts import deslop_check  # noqa: E402

_GIT_COMMIT_RE = re.compile(r"(?:^|[;&|\r\n]\s*)(?:git(?:\.exe)?\s+(?:[^;&|\r\n]*?\s+)?commit\b)")
_GIT_ADD_RE = re.compile(r"(?:^|[;&|\r\n]\s*)(?:git(?:\.exe)?\s+(?:[^;&|\r\n]*?\s+)?add\b)")
_NO_VERIFY_RE = re.compile(r"(?:^|\s)--no-verify(?:\s|$|[;&|\r\n])")
_DESLOP_CMD_RE = re.compile(r"(?:deslop_check\.py|\bdeslop:check(?::staged)?\b)", re.IGNORECASE)
_PREFLIGHT_EXCLUDED_MODE_RE = re.compile(
    r"""(?:["']mode["']\s*:\s*|\bmode\s*=\s*)["'](?:fast|full)["']""",
    re.IGNORECASE,
)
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
    "Puerta automática `deslop` activa en Antigravity: antes de cualquier `git commit` con cambios en "
    "Java/Python/PowerShell, ejecuta `.agents/skills/deslop/SKILL.md` (`run_deslop_check` en CodeMode o "
    "`task deslop:check` + revisión semántica del diff contra `main`). `PreToolUse` bloqueará `git commit` "
    "si hay hallazgos o si el diff actual no ha sido revisado (bypass explícito solo con `--no-verify`)."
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


def _get_inspectable_diff_info(repo_root: Path, *, staged_only: bool) -> tuple[list[str], str]:
    """Return `(sorted_inspectable_files, sha256_hex)` for the target diff scope."""
    if staged_only:
        res = _run_git(["diff", "--cached", "--unified=0", "--no-color"], repo_root)
        diff_text = res.stdout if res.returncode == 0 else ""
    else:
        base_ref = "HEAD"
        for cand in ("origin/main", "main", "HEAD"):
            chk = _run_git(["rev-parse", "--verify", "--quiet", f"{cand}^{{commit}}"], repo_root)
            if chk.returncode == 0:
                base_ref = cand
                break
        res_committed = _run_git(["diff", "--unified=0", "--no-color", f"{base_ref}...HEAD"], repo_root)
        res_working = _run_git(["diff", "--unified=0", "--no-color", "HEAD"], repo_root)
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
    if payload.get("error"):
        return {}
    tool_call = payload.get("toolCall") or {}
    tool_name = str(tool_call.get("name") or "")
    args = tool_call.get("args") or {}

    matched = False
    command_line = ""
    worktree_hint = ""
    if tool_name == "run_command":
        command_line = str(args.get("CommandLine") or "")
        matched = bool(_DESLOP_CMD_RE.search(command_line))
    elif tool_name == "call_mcp_tool":
        server_name = str(args.get("ServerName") or "")
        mcp_tool = str(args.get("ToolName") or "")
        mcp_args = args.get("Arguments") or {}
        code = str(mcp_args.get("code") or "") if isinstance(mcp_args, dict) else ""
        if server_name == "mycelial-mind-dev":
            if mcp_tool == "run_deslop_check":
                matched = True
            elif mcp_tool == "execute":
                if "run_deslop_check" in code:
                    matched = True
                elif "run_preflight_audit" in code and not _PREFLIGHT_EXCLUDED_MODE_RE.search(code):
                    matched = True
        if matched and code:
            wt_m = _WORKTREE_HINT_RE.search(code)
            if wt_m:
                worktree_hint = wt_m.group(1).strip()

    if not matched:
        return {}

    target_root = resolve_target_repo_root(
        command_line,
        worktree_hint or str(payload.get("cwd") or ""),
    )
    _, staged_hash = _get_inspectable_diff_info(target_root, staged_only=True)
    _, combined_hash = _get_inspectable_diff_info(target_root, staged_only=False)
    hashes = [h for h in (staged_hash, combined_hash) if h]
    if not hashes:
        return {}

    stamp_file = _stamp_path(payload, target_root)
    stamps = _load_stamps(stamp_file)
    stamps[_stamp_key(payload, target_root)] = {
        "hashes": hashes,
        "staged_hash": staged_hash,
        "combined_hash": combined_hash,
    }
    _save_stamps(stamp_file, stamps)
    return {}


def _handle_pre_tool_use(payload: dict[str, Any]) -> dict[str, Any]:
    tool_call = payload.get("toolCall") or {}
    if str(tool_call.get("name") or "") != "run_command":
        return {"decision": "allow"}

    args = tool_call.get("args") or {}
    command_line = str(args.get("CommandLine") or "")
    if not _GIT_COMMIT_RE.search(command_line):
        return {"decision": "allow"}
    if _NO_VERIFY_RE.search(command_line):
        return {"decision": "allow"}

    target_root = resolve_target_repo_root(command_line, str(payload.get("cwd") or ""))
    has_chained_add = bool(_GIT_ADD_RE.search(command_line))
    staged_files, staged_hash = _get_inspectable_diff_info(target_root, staged_only=True)
    use_staged_only = (not has_chained_add) and bool(staged_files)

    if use_staged_only:
        inspectable, current_hash = staged_files, staged_hash
    else:
        inspectable, current_hash = _get_inspectable_diff_info(target_root, staged_only=False)

    if not inspectable:
        return {"decision": "allow"}

    report = deslop_check.analyze_diff(target_root, staged_only=use_staged_only, strict=False)
    findings = report.get("findings") or []
    if findings:
        preview = "; ".join(report.get("advisory_warnings", [])[:5])
        return {
            "decision": "deny",
            "reason": (
                f"Puerta deslop (Antigravity): se detectaron {len(findings)} posible(s) hallazgo(s) de slop "
                f"({preview}). Límpialos siguiendo `.agents/skills/deslop/SKILL.md` y vuelve a ejecutar "
                "`await call_tool(\"run_deslop_check\", {\"base_ref\": \"origin/main\", \"include_diff\": True})` "
                "en CodeMode (o `task deslop:check`) antes de hacer `git commit` (o usa `--no-verify` "
                "solo ante un falso positivo justificado)."
            ),
        }

    stamps = _load_stamps(_stamp_path(payload, target_root))
    entry = stamps.get(_stamp_key(payload, target_root)) or {}
    recorded_hashes = entry.get("hashes") if isinstance(entry, dict) else []
    if not isinstance(recorded_hashes, list) or current_hash not in recorded_hashes:
        return {
            "decision": "deny",
            "reason": (
                "Puerta deslop (Antigravity): ejecuta primero `.agents/skills/deslop/SKILL.md` "
                "(`await call_tool(\"run_deslop_check\", {\"base_ref\": \"origin/main\", \"include_diff\": True})` "
                "en CodeMode o `task deslop:check` + revisión semántica del diff) sobre los cambios actuales "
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


def main() -> int:
    try:
        raw = sys.stdin.read()
        payload = json.loads(raw) if raw.strip() else {}
        result = handle_hook_event(payload) if isinstance(payload, dict) else {}
    except Exception as exc:
        print(f"[antigravity-deslop-hook] fail-open: {exc}", file=sys.stderr)
        result = {}
    print(json.dumps(result, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
