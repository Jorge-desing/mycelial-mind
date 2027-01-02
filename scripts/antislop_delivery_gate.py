#!/usr/bin/env python3
"""Mandatory per-session Antislop Delivery Gate for Mycelial Mind."""

from __future__ import annotations

import argparse
from dataclasses import asdict, dataclass
import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path
from typing import Any, Sequence

REPO_ROOT = Path(__file__).resolve().parents[1]
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from scripts import deslop_check  # noqa: E402

_UI_JAVA_PREFIXES = (
    "src/main/java/com/alex/mycelialmind/client/screen/",
    "src/main/java/com/alex/mycelialmind/client/hud/",
)
_UI_WEB_EXTS = (".html", ".htm", ".css", ".js", ".ts", ".tsx", ".jsx")
_HEX_COLOR_RE = re.compile(r"0x[0-9A-Fa-f]{6,8}\b|#[0-9A-Fa-f]{6,8}\b")
_BITMASK_HEX_LITERALS = frozenset({"0XFF000000", "0X00FFFFFF", "0XFFFFFF", "0XFEFEFE"})
_ANIMATION_HINT_RE = re.compile(
    r"\b(?:animation|keyframes|transition|lerp|easeOut|easeIn|pulse|glow)\b",
    re.IGNORECASE,
)
_REDUCED_MOTION_RE = re.compile(
    r"\b(?:isReducedUiMotion|reducedUiMotion|prefers-reduced-motion)\b",
    re.IGNORECASE,
)
_DESIGN_DIAL_RE = re.compile(
    r"ENERGY\s*[:=]?\s*[123].*RHYTHM\s*[:=]?\s*[123].*MOTION\s*[:=]?\s*[123]",
    re.IGNORECASE,
)
_DIFF_FILE_RE = re.compile(r"^diff --git (\"?a/.+?\"?) (\"?b/.+?\"?)$")
_NEW_FILE_MODE_RE = re.compile(r"^new file mode ")
_DIFF_HUNK_RE = re.compile(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,\d+)? @@")


@dataclass(frozen=True)
class GateCheck:
    block: str
    rule: str
    status: str  # "PASS", "FAIL", "WARN", "N/A"
    message: str
    file: str = ""
    line: int = 0


def _normalize_rel(path: str) -> str:
    return path.replace("\\", "/").lstrip("./")


def _unquote_diff_path(raw_path: str, prefix: str) -> str:
    cleaned = raw_path.strip()
    if len(cleaned) >= 2 and cleaned[0] == '"' and cleaned[-1] == '"':
        cleaned = cleaned[1:-1].replace('\\"', '"').replace("\\\\", "\\")
    if cleaned.startswith(prefix):
        cleaned = cleaned[len(prefix) :]
    return _normalize_rel(cleaned)


def is_ui_path(rel_path: str) -> bool:
    norm = _normalize_rel(rel_path)
    if not norm or norm == "/dev/null":
        return False
    if norm == "DESIGN.md":
        return True
    if any(norm.startswith(prefix) for prefix in _UI_JAVA_PREFIXES) and norm.endswith(".java"):
        return True
    return norm.endswith(_UI_WEB_EXTS)


def _run_git(args: Sequence[str], repo_root: Path) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        ["git", *args],
        cwd=str(repo_root),
        env=deslop_check._sanitize_git_env(),
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )


def _parse_changed_files_and_added(diff_text: str) -> tuple[list[str], set[str], dict[str, list[tuple[int, str]]]]:
    changed: list[str] = []
    added_files: set[str] = set()
    added_lines: dict[str, list[tuple[int, str]]] = {}
    current_file: str | None = None
    next_lineno = 0

    for raw in diff_text.splitlines():
        m_file = _DIFF_FILE_RE.match(raw)
        if m_file:
            rel = _unquote_diff_path(m_file.group(2), "b/")
            current_file = rel if rel and rel != "/dev/null" else None
            if current_file and current_file not in changed:
                changed.append(current_file)
            next_lineno = 0
            continue
        if current_file is None:
            continue
        if _NEW_FILE_MODE_RE.match(raw):
            added_files.add(current_file)
            continue
        m_hunk = _DIFF_HUNK_RE.match(raw)
        if m_hunk:
            next_lineno = int(m_hunk.group(1))
            continue
        if raw.startswith("+") and not raw.startswith("+++"):
            added_lines.setdefault(current_file, []).append((next_lineno, raw[1:]))
            next_lineno += 1
        elif not raw.startswith("-") and not raw.startswith("\\"):
            if next_lineno > 0:
                next_lineno += 1
    return sorted(changed), added_files, added_lines


def compute_gate_fingerprint(diff_text: str) -> tuple[list[str], str]:
    """Return `(sorted_changed_files, sha256_hex)` across all files in `diff_text`."""
    changed, _, _ = _parse_changed_files_and_added(diff_text)
    if not changed:
        return [], ""
    digest = hashlib.sha256(diff_text.encode("utf-8", errors="replace")).hexdigest()
    return changed, digest


def collect_diff_text(
    repo_root: Path,
    *,
    base_ref: str = "origin/main",
    staged_only: bool = False,
    paths: Sequence[str] | None = None,
) -> tuple[str, str]:
    """Collect unified=0 diff text and return `(resolved_base, diff_text)`."""
    path_args = ["--", *paths] if paths else []
    if staged_only:
        res = _run_git(["diff", "--cached", "--unified=0", "--no-color", *path_args], repo_root)
        return "INDEX", res.stdout if res.returncode == 0 else ""

    resolved = deslop_check._resolve_base_ref(repo_root, base_ref)
    if resolved == "HEAD":
        res_work = _run_git(["diff", "--unified=0", "--no-color", "HEAD", *path_args], repo_root)
        return resolved, res_work.stdout if res_work.returncode == 0 else ""

    mb = _run_git(["merge-base", resolved, "HEAD"], repo_root)
    diff_range = f"{resolved}...HEAD" if (mb.returncode == 0 and mb.stdout.strip()) else f"{resolved}..HEAD"
    res_committed = _run_git(["diff", "--unified=0", "--no-color", diff_range, *path_args], repo_root)
    res_working = _run_git(["diff", "--unified=0", "--no-color", "HEAD", *path_args], repo_root)
    parts = [res_committed.stdout if res_committed.returncode == 0 else ""]
    if res_working.returncode == 0 and res_working.stdout.strip():
        parts.append(res_working.stdout)
    return resolved, "\n".join(p for p in parts if p)


def _read_design_dials(repo_root: Path) -> str:
    design_path = repo_root / "DESIGN.md"
    if not design_path.is_file():
        return ""
    text = design_path.read_text(encoding="utf-8", errors="replace")
    for line in text.splitlines():
        if _DESIGN_DIAL_RE.search(line):
            return line.strip()
    return ""


def _check_ui_heuristics(
    added_lines: dict[str, list[tuple[int, str]]],
) -> tuple[list[GateCheck], list[GateCheck]]:
    purpose_checks: list[GateCheck] = []
    liveliness_checks: list[GateCheck] = []

    for rel_path, entries in sorted(added_lines.items()):
        if not is_ui_path(rel_path) or rel_path == "DESIGN.md":
            continue
        saw_anim = False
        saw_reduced = False
        for lineno, text in entries:
            stripped = text.strip()
            if not stripped or stripped.startswith("//") or stripped.startswith("/*") or stripped.startswith("*"):
                continue
            if (
                rel_path.endswith(".java")
                and Path(rel_path).name != "MycelialUiPalette.java"
                and "MycelialUiPalette" not in text
            ):
                hex_hits = [m.group(0).upper() for m in _HEX_COLOR_RE.finditer(text)]
                if any(h not in _BITMASK_HEX_LITERALS for h in hex_hits):
                    purpose_checks.append(
                        GateCheck(
                            block="Purpose-Gate",
                            rule="ui_raw_color_literal",
                            status="WARN",
                            message="Prefer MycelialUiPalette tokens over raw hex color literals in UI code.",
                            file=rel_path,
                            line=lineno,
                        )
                    )
            if _ANIMATION_HINT_RE.search(text):
                saw_anim = True
            if _REDUCED_MOTION_RE.search(text):
                saw_reduced = True
        if saw_anim and not saw_reduced:
            liveliness_checks.append(
                GateCheck(
                    block="Liveliness",
                    rule="ui_reduced_motion_advisory",
                    status="WARN",
                    message="Animation/transition hint added without isReducedUiMotion or prefers-reduced-motion in the diff.",
                    file=rel_path,
                )
            )
    return purpose_checks, liveliness_checks


def evaluate_diff_text(
    diff_text: str,
    repo_root: Path,
    *,
    base_ref: str = "HEAD",
    staged_only: bool = False,
) -> dict[str, Any]:
    """Evaluate the 4 Antislop Delivery Gate blocks against `diff_text`."""
    changed_files, added_files, added_lines = _parse_changed_files_and_added(diff_text)
    _, diff_hash = compute_gate_fingerprint(diff_text)

    ui_files = [p for p in changed_files if is_ui_path(p)]
    new_ui_files = [p for p in ui_files if p in added_files and p != "DESIGN.md"]
    copy_files = [p for p in changed_files if deslop_check.is_copywriting_path(p)]
    code_files = [p for p in changed_files if deslop_check.is_inspectable_path(p)]

    scope = "Full" if new_ui_files else "Scoped"
    checks: list[GateCheck] = []
    blockers: list[GateCheck] = []
    warnings: list[GateCheck] = []

    # Block 1: Hard Gate (measurable rules block delivery)
    copy_errors, copy_warnings = deslop_check.scan_copywriting_diff(diff_text)
    for err in copy_errors:
        chk = GateCheck("Hard Gate", err.rule, "FAIL", err.message, err.file, err.line)
        checks.append(chk)
        blockers.append(chk)
    for warn in copy_warnings:
        # R-16 buzzwords and decorative Markdown heading/bullet emojis are hard blockers per repo policy.
        chk = GateCheck("Hard Gate", warn.rule, "FAIL", warn.message, warn.file, warn.line)
        checks.append(chk)
        blockers.append(chk)
    if copy_files and not copy_errors and not copy_warnings:
        checks.append(
            GateCheck(
                "Hard Gate",
                "copywriting_r02_r16_emoji",
                "PASS",
                f"Checked {len(copy_files)} copy/docs file(s): 0 em dashes (R-02), 0 buzzwords (R-16), 0 heading emojis.",
            )
        )
    elif not copy_files:
        checks.append(GateCheck("Hard Gate", "copywriting_r02_r16_emoji", "N/A", "No lang/docs files modified in diff."))

    slop_findings, _ = deslop_check.scan_diff_text(diff_text, repo_root)
    blocking_slop: list[deslop_check.DeslopFinding] = []
    advisory_comments: list[deslop_check.DeslopFinding] = []
    for finding in slop_findings:
        if finding.rule == "overexplained_comment_block":
            advisory_comments.append(finding)
        else:
            blocking_slop.append(finding)

    for finding in blocking_slop:
        chk = GateCheck("Hard Gate", finding.rule, "FAIL", finding.message, finding.file, finding.line)
        checks.append(chk)
        blockers.append(chk)
    if code_files and not blocking_slop:
        checks.append(
            GateCheck(
                "Hard Gate",
                "deslop_code",
                "PASS",
                f"Checked {len(code_files)} Java/Python/PowerShell file(s): 0 blocking deslop findings.",
            )
        )
    elif not code_files:
        checks.append(GateCheck("Hard Gate", "deslop_code", "N/A", "No inspectable code files modified in diff."))

    # Block 2: Purpose-Gate (UI heuristics are advisory)
    ui_purpose_warns, ui_motion_warns = _check_ui_heuristics(added_lines)
    if ui_files:
        if ui_purpose_warns:
            checks.extend(ui_purpose_warns)
            warnings.extend(ui_purpose_warns)
        else:
            checks.append(
                GateCheck(
                    "Purpose-Gate",
                    "ui_palette_tokens",
                    "PASS",
                    f"Checked {len(ui_files)} UI file(s): no raw hex color literals outside MycelialUiPalette.",
                )
            )
    else:
        checks.append(GateCheck("Purpose-Gate", "ui_palette_tokens", "N/A", "No UI files modified in diff."))

    # Block 3: Liveliness (DESIGN.md dials + reduced motion advisory)
    dials_line = _read_design_dials(repo_root)
    if ui_files:
        if dials_line:
            checks.append(GateCheck("Liveliness", "design_dials", "PASS", f"DESIGN.md dials present: {dials_line}"))
        else:
            warn = GateCheck(
                "Liveliness",
                "design_dials",
                "WARN",
                "UI changed without a declared ENERGY/RHYTHM/MOTION dial line in DESIGN.md.",
                "DESIGN.md",
            )
            checks.append(warn)
            warnings.append(warn)
        checks.extend(ui_motion_warns)
        warnings.extend(ui_motion_warns)
    else:
        note = f"No UI files modified in diff (DESIGN.md: {dials_line})." if dials_line else "No UI files modified in diff."
        checks.append(GateCheck("Liveliness", "design_dials", "N/A", note))

    # Block 4: Craftsmanship & Quality Locks (comment blocks advisory)
    if advisory_comments:
        for finding in advisory_comments:
            chk = GateCheck("Craftsmanship", finding.rule, "WARN", finding.message, finding.file, finding.line)
            checks.append(chk)
            warnings.append(chk)
    elif code_files:
        checks.append(
            GateCheck(
                "Craftsmanship",
                "overexplained_comment_block",
                "PASS",
                "No added 4+ line comment blocks in inspectable code.",
            )
        )
    else:
        checks.append(GateCheck("Craftsmanship", "overexplained_comment_block", "N/A", "No inspectable code files modified."))

    status = "FAIL" if blockers else "PASS"
    return {
        "ok": status == "PASS",
        "status": status,
        "scope": scope,
        "base_ref": base_ref,
        "staged_only": staged_only,
        "diff_hash": diff_hash,
        "surfaces": {
            "changed_files": changed_files,
            "ui_files": ui_files,
            "new_ui_files": new_ui_files,
            "copy_files": copy_files,
            "code_files": code_files,
        },
        "blocker_count": len(blockers),
        "warning_count": len(warnings),
        "checks": [asdict(c) for c in checks],
        "blockers": [asdict(b) for b in blockers],
        "warnings": [asdict(w) for w in warnings],
    }


def evaluate_diff(
    repo_root: Path,
    *,
    base_ref: str = "origin/main",
    staged_only: bool = False,
    paths: Sequence[str] | None = None,
) -> dict[str, Any]:
    """Collect diff from `repo_root` and evaluate the Antislop Delivery Gate."""
    resolved, diff_text = collect_diff_text(
        repo_root,
        base_ref=base_ref,
        staged_only=staged_only,
        paths=paths,
    )
    return evaluate_diff_text(diff_text, repo_root, base_ref=resolved, staged_only=staged_only)


def format_markdown_report(report: dict[str, Any]) -> str:
    """Render a compact PASS/FAIL Delivery Gate report without em dashes or decorative emojis."""
    surfaces = report["surfaces"]
    lines = [
        f"Antislop Delivery Gate: {report['status']} ({report['scope']})",
        (
            f"Base: {report['base_ref']} | Changed: {len(surfaces['changed_files'])} | "
            f"UI: {len(surfaces['ui_files'])} | Copy: {len(surfaces['copy_files'])} | "
            f"Code: {len(surfaces['code_files'])}"
        ),
        f"Blockers: {report['blocker_count']} | Warnings: {report['warning_count']}",
    ]
    for chk in report["checks"]:
        loc = f" ({chk['file']}:{chk['line']})" if chk["file"] and chk["line"] else (f" ({chk['file']})" if chk["file"] else "")
        lines.append(f"- [{chk['status']}] {chk['block']} / {chk['rule']}{loc}: {chk['message']}")
    if not surfaces["ui_files"] and report["scope"] == "Scoped":
        lines.append("Untouched blocks (outside this edit): UI Purpose-Gate / Liveliness N/A.")
    return "\n".join(lines)


def write_gate_stamp(
    stamp_file: Path,
    *,
    conversation_id: str,
    repo_root: Path,
    hashes: Sequence[str],
    status: str,
    scope: str,
) -> None:
    """Write or update the ephemeral PASS receipt stamp."""
    if status != "PASS":
        return
    clean_hashes = [h for h in hashes if h]
    if not clean_hashes:
        return
    existing: dict[str, Any] = {}
    if stamp_file.is_file():
        try:
            loaded = json.loads(stamp_file.read_text(encoding="utf-8", errors="replace"))
            if isinstance(loaded, dict):
                existing = loaded
        except (OSError, json.JSONDecodeError):
            existing = {}
    key = f"{(conversation_id or 'default').strip() or 'default'}::{repo_root.as_posix().lower()}"
    existing[key] = {
        "status": status,
        "scope": scope,
        "hashes": clean_hashes,
    }
    stamp_file.parent.mkdir(parents=True, exist_ok=True)
    stamp_file.write_text(json.dumps(existing, indent=2, ensure_ascii=False), encoding="utf-8")


def main(argv: Sequence[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Run the Mycelial Mind Antislop Delivery Gate.")
    parser.add_argument("--base", default="origin/main", help="Git base ref for diff comparison.")
    parser.add_argument("--staged", action="store_true", help="Evaluate staged index diff only.")
    parser.add_argument("--paths", nargs="*", help="Optional path scope filter.")
    parser.add_argument("--format", choices=("markdown", "json"), default="markdown")
    parser.add_argument("--repo-root", default=str(REPO_ROOT), help="Repository root path.")
    parser.add_argument("--stamp-file", default="", help="Optional path to write PASS stamp JSON.")
    parser.add_argument("--conversation-id", default="default", help="Conversation key for stamp file.")
    parser.add_argument("--no-stamp", action="store_true", help="Do not write default .agent-tmp stamp file.")
    args = parser.parse_args(argv)

    repo_root = Path(args.repo_root).resolve()
    report = evaluate_diff(
        repo_root,
        base_ref=args.base,
        staged_only=args.staged,
        paths=args.paths or None,
    )

    if report["status"] == "PASS" and not args.no_stamp:
        stamp_path = Path(args.stamp_file) if args.stamp_file else (repo_root / ".agent-tmp" / "antislop_gate.json")
        hashes = [report["diff_hash"]] if report["diff_hash"] else []
        if not args.staged:
            _, staged_diff = collect_diff_text(repo_root, staged_only=True, paths=args.paths or None)
            _, staged_hash = compute_gate_fingerprint(staged_diff)
            if staged_hash and staged_hash not in hashes:
                hashes.append(staged_hash)
        write_gate_stamp(
            stamp_path,
            conversation_id=args.conversation_id,
            repo_root=repo_root,
            hashes=hashes,
            status=report["status"],
            scope=report["scope"],
        )

    if args.format == "json":
        print(json.dumps(report, indent=2, ensure_ascii=False))
    else:
        print(format_markdown_report(report))

    return 0 if report["status"] == "PASS" else 1


if __name__ == "__main__":
    raise SystemExit(main())
