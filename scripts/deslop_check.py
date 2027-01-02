#!/usr/bin/env python3
"""Fast, deterministic heuristic diff scanner for pre-commit AI-slop detection."""

from __future__ import annotations

import argparse
import ast
import hashlib
import json
import os
import re
import subprocess
import sys
from collections import Counter
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Any, Sequence

_INSPECTABLE_JAVA_PREFIXES = ("src/main/java/", "src/test/java/", "src/jmh/java/")
_EXCLUDED_PREFIXES = ("src/generated/",)
_BOUNDARY_SENSITIVE_MARKERS = (
    "/mixin/",
    "/compat/",
    "/registry/",
    "/gametest/",
    "/test/",
)
_BOUNDARY_SENSITIVE_EXACT = frozenset({"scripts/mcp/server.py"})

_HUNK_HEADER_RE = re.compile(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@")
_DECORATIVE_RUN_RE = re.compile(r"(={6,}|-{6,}|#{6,}|\*{6,}|~{6,})")
_BOXED_HEADER_RE = re.compile(r"^\s*(?://|#|/\*)\s*-{3,}\s*[A-Z0-9 _:/-]{3,}\s*-{3,}")

_STEP_NARRATION_RE = re.compile(
    r"^\s*(?://|#)\s*Step\s+\d+\s*[:\-]", re.IGNORECASE
)
_EMPTY_LABEL_RE = re.compile(
    r"^\s*(?://|#)\s*(?:Main logic|Core logic|Helper function|Business logic|Error handling|Note:\s*this is important\.?)\s*$",
    re.IGNORECASE,
)
_VAGUE_TODO_RE = re.compile(
    r"^\s*(?://|#)\s*(?:TODO:\s*(?:improve|optimize|refactor|clean\s*up)\b|Future improvements?\b)",
    re.IGNORECASE,
)
_END_MARKER_RE = re.compile(
    r"^\s*(?:\}\s*//\s*end\s+(?:if|for|while|switch|try|method|class|function)\b|#\s*end\s+(?:of\s+)?(?:function|method|class|if|for|while)\b)",
    re.IGNORECASE,
)
_DECORATIVE_EMOJI_RE = re.compile(r"[✅🚀🔒🔧💡✨🔥]")

_JAVA_SUPPRESS_RE = re.compile(
    r'@SuppressWarnings\(\s*(?:"(?:unchecked|rawtypes)"|\{[^}]*"(?:unchecked|rawtypes)"[^}]*\})\s*\)'
)
_PY_TYPE_IGNORE_RE = re.compile(r"#\s*type:\s*ignore\b(?!\[)")
_PY_BROAD_EXCEPT_RE = re.compile(r"^\s*except(?:\s+(?:Exception|BaseException))?\s*:\s*$")
_JAVA_EMPTY_CATCH_RE = re.compile(
    r"\bcatch\s*\(\s*(?:Exception|Throwable)\s+[A-Za-z_][A-Za-z0-9_]*\s*\)\s*\{\s*\}"
)
_COPY_ROOT_DOCS = frozenset({"README.md", "CONTRIBUTING.md", "SECURITY.md"})
_COPY_EM_DASH = "\u2014"
_COPY_BUZZWORD_RE = re.compile(
    r"\b(?:ai[- ]powered|next[- ]generation|cutting[- ]edge|game[- ]changer|seamless|revolutionary|unlock the power|let's dive in|i hope this helps|as of my last update)\b",
    re.IGNORECASE,
)
_MD_HEADING_EMOJI_RE = re.compile(r"^\s*(?:#{1,6}|[-*])\s*[\u2705\U0001f680\U0001f512\U0001f527\U0001f4a1\u2728\U0001f525]")
_JAVA_PASSTHROUGH_SIG_RE = re.compile(
    r"^\s*private\s+(?:static\s+)?[A-Za-z0-9_<>\[\],\s.?]+\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(([^)]*)\)\s*\{"
)


@dataclass(frozen=True)
class DeslopFinding:
    file: str
    line: int
    rule: str
    severity: str
    message: str
    snippet: str


def _normalize_rel(path: str) -> str:
    return path.strip().replace("\\", "/")


def is_inspectable_path(rel_path: str) -> bool:
    """Return True if `rel_path` is within deslop's Java/Python/PowerShell scope."""
    norm = _normalize_rel(rel_path)
    if not norm or norm == "/dev/null":
        return False
    if any(norm.startswith(prefix) for prefix in _EXCLUDED_PREFIXES):
        return False
    if norm.endswith("/FastNoiseLite.java") or norm == "FastNoiseLite.java":
        return False
    if norm.endswith("Model.java"):
        return False
    if norm.endswith(".java"):
        return any(norm.startswith(prefix) for prefix in _INSPECTABLE_JAVA_PREFIXES)
    if norm.endswith((".py", ".ps1")):
        return norm.startswith("scripts/")
    return False


def is_copywriting_path(rel_path: str) -> bool:
    """Return True if `rel_path` is user-facing lang JSON or Markdown documentation."""
    norm = _normalize_rel(rel_path)
    if not norm or norm == "/dev/null" or "book_export/" in norm:
        return False
    if norm in _COPY_ROOT_DOCS:
        return True
    if norm.startswith("src/main/resources/assets/mycelialmind/lang/") and norm.endswith(".json"):
        return True
    if norm.startswith("docs/") and norm.endswith(".md"):
        return True
    return False


def scan_copywriting_diff(diff_text: str) -> tuple[list[DeslopFinding], list[DeslopFinding]]:
    """Scan added lines in lang/docs diffs for R-02 em dashes (errors) and R-16 buzzwords/emoji (warnings)."""
    added_by_file = _parse_added_lines(diff_text)
    errors: list[DeslopFinding] = []
    warnings: list[DeslopFinding] = []
    for rel_path, added_entries in sorted(added_by_file.items()):
        if not is_copywriting_path(rel_path):
            continue
        is_md = rel_path.endswith(".md")
        for lineno, line_text in added_entries:
            snippet = line_text.strip()[:120]
            if _COPY_EM_DASH in line_text:
                errors.append(
                    DeslopFinding(
                        file=rel_path,
                        line=lineno,
                        rule="em_dash_copywriting",
                        severity="error",
                        message="R-02 (antislop-copywriting): remove em dash (`—`) and use comma, period, colon, or parentheses.",
                        snippet=snippet,
                    )
                )
            if _COPY_BUZZWORD_RE.search(line_text):
                warnings.append(
                    DeslopFinding(
                        file=rel_path,
                        line=lineno,
                        rule="copywriting_buzzword",
                        severity="warn",
                        message="R-16 (antislop-copywriting): replace AI buzzword or chatbot phrase with specific language.",
                        snippet=snippet,
                    )
                )
            if is_md and _MD_HEADING_EMOJI_RE.match(line_text):
                warnings.append(
                    DeslopFinding(
                        file=rel_path,
                        line=lineno,
                        rule="copywriting_emoji",
                        severity="warn",
                        message="R-36 (antislop-copywriting): remove decorative emoji from Markdown heading or bullet.",
                        snippet=snippet,
                    )
                )
    return errors, warnings


def _check_overexplained_comment_blocks(
    rel_path: str,
    file_text: str,
    added_linenos: set[int],
) -> list[DeslopFinding]:
    """Flag added runs of 4+ consecutive single-line comments (antislop-code advisory)."""
    ext = Path(rel_path).suffix.lower()
    prefix = "//" if ext == ".java" else "#"
    lines = file_text.splitlines()
    findings: list[DeslopFinding] = []
    run_start: int | None = None
    run_len = 0
    for idx, raw_line in enumerate(lines, start=1):
        stripped = raw_line.lstrip()
        is_single_comment = stripped.startswith(prefix) and not (ext != ".java" and idx == 1 and stripped.startswith("#!"))
        if is_single_comment and idx > 10:
            if run_start is None:
                run_start = idx
                run_len = 1
            else:
                run_len += 1
        else:
            if run_start is not None and run_len >= 4 and any(run_start <= ln < idx for ln in added_linenos):
                findings.append(
                    DeslopFinding(
                        file=rel_path,
                        line=run_start,
                        rule="overexplained_comment_block",
                        severity="warn",
                        message=f"antislop-code: {run_len}-line comment block; trim to 1-2 lines capturing the core constraint.",
                        snippet=lines[run_start - 1].strip()[:120],
                    )
                )
            run_start = None
            run_len = 0
    if run_start is not None and run_len >= 4 and any(run_start <= ln <= len(lines) for ln in added_linenos):
        findings.append(
            DeslopFinding(
                file=rel_path,
                line=run_start,
                rule="overexplained_comment_block",
                severity="warn",
                message=f"antislop-code: {run_len}-line comment block; trim to 1-2 lines capturing the core constraint.",
                snippet=lines[run_start - 1].strip()[:120],
            )
        )
    return findings


def is_boundary_sensitive(rel_path: str) -> bool:
    """Return True for NeoForge/test/MCP boundary files where wrappers or catches are expected."""
    norm = _normalize_rel(rel_path)
    if norm in _BOUNDARY_SENSITIVE_EXACT:
        return True
    if norm.startswith("src/test/java/"):
        return True
    if any(marker in f"/{norm}" for marker in _BOUNDARY_SENSITIVE_MARKERS):
        return True
    return Path(norm).name.startswith("test_")


def _sanitize_git_env(base_env: dict[str, str] | None = None) -> dict[str, str]:
    env = dict(base_env if base_env is not None else os.environ)
    if os.name != "nt":
        return env
    raw_count = env.get("GIT_CONFIG_COUNT")
    broken = False
    if raw_count is not None:
        try:
            count = int(raw_count)
        except ValueError:
            broken = True
        else:
            if count < 0 or any(
                f"GIT_CONFIG_KEY_{i}" not in env or env.get(f"GIT_CONFIG_VALUE_{i}", "") == ""
                for i in range(count)
            ):
                broken = True
    elif any(k.startswith(("GIT_CONFIG_KEY_", "GIT_CONFIG_VALUE_")) for k in env):
        broken = True
    if broken:
        return {
            k: v
            for k, v in env.items()
            if k != "GIT_CONFIG_COUNT" and not k.startswith(("GIT_CONFIG_KEY_", "GIT_CONFIG_VALUE_"))
        }
    return env


def _run_git(args: Sequence[str], repo_root: Path) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        ["git", *args],
        cwd=str(repo_root),
        env=_sanitize_git_env(),
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )


def _resolve_base_ref(repo_root: Path, requested: str) -> str:
    for candidate in (requested, "main", "HEAD"):
        if not candidate:
            continue
        res = _run_git(["rev-parse", "--verify", "--quiet", f"{candidate}^{{commit}}"], repo_root)
        if res.returncode == 0:
            return candidate
    raise RuntimeError(f"Could not resolve any git base ref from {requested!r}")


def _parse_added_lines(diff_text: str) -> dict[str, list[tuple[int, str]]]:
    """Parse unified=0 git diff into `{rel_path: [(added_lineno, line_text), ...]}`."""
    added_by_file: dict[str, list[tuple[int, str]]] = {}
    current_file: str | None = None
    next_lineno = 0

    for raw_line in diff_text.splitlines():
        if raw_line.startswith("diff --git "):
            current_file = None
            continue
        if raw_line.startswith("+++ "):
            target = raw_line[4:].strip()
            if len(target) >= 2 and target[0] == '"' and target[-1] == '"':
                target = target[1:-1].replace('\\"', '"').replace("\\\\", "\\")
            if target == "/dev/null":
                current_file = None
            else:
                rel = target[2:] if target.startswith("b/") else target
                current_file = _normalize_rel(rel)
            continue
        if raw_line.startswith("--- "):
            continue
        if current_file is None:
            continue
        hunk_m = _HUNK_HEADER_RE.match(raw_line)
        if hunk_m:
            next_lineno = int(hunk_m.group(1))
            continue
        if raw_line.startswith("+") and not raw_line.startswith("+++"):
            added_by_file.setdefault(current_file, []).append((next_lineno, raw_line[1:]))
            next_lineno += 1
    return added_by_file


def _is_comment_line(line: str, ext: str) -> bool:
    stripped = line.lstrip()
    if ext == ".java":
        return stripped.startswith(("//", "/*", "*"))
    return stripped.startswith("#")


def _has_comment_portion(line: str, ext: str) -> str:
    if ext == ".java":
        idx = line.find("//")
        return line[idx:] if idx != -1 else ""
    idx = line.find("#")
    return line[idx:] if idx != -1 else ""


def _check_added_line_patterns(
    rel_path: str,
    lineno: int,
    line: str,
    prev_line: str,
) -> list[DeslopFinding]:
    findings: list[DeslopFinding] = []
    ext = Path(rel_path).suffix.lower()
    snippet = line.strip()[:120]

    if _is_comment_line(line, ext) and (_DECORATIVE_RUN_RE.search(line) or _BOXED_HEADER_RE.match(line)):
        findings.append(
            DeslopFinding(
                file=rel_path,
                line=lineno,
                rule="decorative_banner",
                severity="warn",
                message="Remove decorative banner or boxed comment header.",
                snippet=snippet,
            )
        )
    elif (
        _STEP_NARRATION_RE.match(line)
        or _EMPTY_LABEL_RE.match(line)
        or _VAGUE_TODO_RE.match(line)
        or _END_MARKER_RE.match(line)
        or _DECORATIVE_EMOJI_RE.search(_has_comment_portion(line, ext) or (line if _is_comment_line(line, ext) else ""))
    ):
        findings.append(
            DeslopFinding(
                file=rel_path,
                line=lineno,
                rule="redundant_comment_tell",
                severity="warn",
                message="Remove redundant AI narration, empty label, vague TODO, end marker, or comment emoji.",
                snippet=snippet,
            )
        )

    if ext == ".java" and _JAVA_SUPPRESS_RE.search(line):
        if "//" not in line and not prev_line.lstrip().startswith("//"):
            findings.append(
                DeslopFinding(
                    file=rel_path,
                    line=lineno,
                    rule="type_bypass_annotation",
                    severity="warn",
                    message="@SuppressWarnings('unchecked'/'rawtypes') without rationale comment.",
                    snippet=snippet,
                )
            )
    elif ext == ".py" and not is_boundary_sensitive(rel_path) and _PY_TYPE_IGNORE_RE.search(line):
        findings.append(
            DeslopFinding(
                file=rel_path,
                line=lineno,
                rule="type_bypass_annotation",
                severity="warn",
                message="Bare type-ignore comment without specific error code `[...]`.",
                snippet=snippet,
            )
        )

    return findings


def _check_python_ast_and_catches(
    rel_path: str,
    file_text: str,
    added_linenos: set[int],
    boundary_sensitive: bool,
) -> list[DeslopFinding]:
    if boundary_sensitive:
        return []
    findings: list[DeslopFinding] = []
    lines = file_text.splitlines()

    for lineno in sorted(added_linenos):
        idx = lineno - 1
        if 0 <= idx < len(lines) and _PY_BROAD_EXCEPT_RE.match(lines[idx]):
            next_idx = idx + 1
            while next_idx < len(lines) and not lines[next_idx].strip():
                next_idx += 1
            if next_idx < len(lines) and lines[next_idx].strip() == "pass":
                findings.append(
                    DeslopFinding(
                        file=rel_path,
                        line=lineno,
                        rule="broad_catch_or_swallow",
                        severity="warn",
                        message="Broad `except` immediately swallowed with `pass`.",
                        snippet=lines[idx].strip()[:120],
                    )
                )

    try:
        tree = ast.parse(file_text, filename=rel_path)
    except SyntaxError:
        return findings

    for node in ast.walk(tree):
        if not isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)):
            continue
        if node.lineno not in added_linenos or node.decorator_list:
            continue
        if node.args.vararg or node.args.kwarg or node.args.defaults or node.args.kw_defaults:
            continue
        if len(node.body) != 1 or not isinstance(node.body[0], ast.Return):
            continue
        ret_val = node.body[0].value
        if isinstance(ret_val, ast.Await):
            ret_val = ret_val.value
        if not isinstance(ret_val, ast.Call) or ret_val.keywords:
            continue
        param_names = [a.arg for a in (*node.args.posonlyargs, *node.args.args, *node.args.kwonlyargs)]
        if param_names and param_names[0] in ("self", "cls"):
            call_params = param_names[1:]
        else:
            call_params = param_names
        if len(ret_val.args) != len(call_params):
            continue
        if all(isinstance(arg, ast.Name) and arg.id == pname for arg, pname in zip(ret_val.args, call_params)):
            findings.append(
                DeslopFinding(
                    file=rel_path,
                    line=node.lineno,
                    rule="empty_passthrough_wrapper",
                    severity="warn",
                    message=f"Function `{node.name}` is an undecorated pass-through wrapper.",
                    snippet=lines[node.lineno - 1].strip()[:120] if node.lineno <= len(lines) else node.name,
                )
            )
    return findings


def _check_java_catches_and_wrappers(
    rel_path: str,
    file_text: str,
    added_linenos: set[int],
    boundary_sensitive: bool,
) -> list[DeslopFinding]:
    if boundary_sensitive:
        return []
    findings: list[DeslopFinding] = []
    lines = file_text.splitlines()

    for lineno in sorted(added_linenos):
        idx = lineno - 1
        if idx < 0 or idx >= len(lines):
            continue
        line = lines[idx]
        if _JAVA_EMPTY_CATCH_RE.search(line):
            findings.append(
                DeslopFinding(
                    file=rel_path,
                    line=lineno,
                    rule="broad_catch_or_swallow",
                    severity="warn",
                    message="Empty `catch (Exception/Throwable)` block.",
                    snippet=line.strip()[:120],
                )
            )
            continue

        sig_m = _JAVA_PASSTHROUGH_SIG_RE.match(line)
        if not sig_m:
            continue
        prev_line = lines[idx - 1].strip() if idx > 0 else ""
        if prev_line.startswith(("@Override", "@Unique", "@Inject")):
            continue
        if idx + 2 >= len(lines):
            continue
        body_line = lines[idx + 1].strip()
        close_line = lines[idx + 2].strip()
        if close_line != "}":
            continue
        raw_params = [p.strip() for p in sig_m.group(2).split(",") if p.strip()]
        param_names = [p.split()[-1] for p in raw_params if p.split()]
        call_m = re.fullmatch(r"(?:return\s+)?[A-Za-z_][A-Za-z0-9_.]*\s*\(([^)]*)\)\s*;", body_line)
        if not call_m:
            continue
        call_args = [a.strip() for a in call_m.group(1).split(",") if a.strip()]
        if call_args == param_names:
            findings.append(
                DeslopFinding(
                    file=rel_path,
                    line=lineno,
                    rule="empty_passthrough_wrapper",
                    severity="warn",
                    message=f"Private method `{sig_m.group(1)}` is a single-line pass-through wrapper.",
                    snippet=line.strip()[:120],
                )
            )
    return findings


def scan_diff_text(diff_text: str, repo_root: Path) -> tuple[list[DeslopFinding], int]:
    """Scan unified=0 diff text for AI-slop patterns on added lines inside inspectable files."""
    added_by_file = _parse_added_lines(diff_text)
    findings: list[DeslopFinding] = []
    files_scanned = 0

    for rel_path, added_entries in sorted(added_by_file.items()):
        if not is_inspectable_path(rel_path):
            continue
        files_scanned += 1
        boundary_sensitive = is_boundary_sensitive(rel_path)
        full_path = repo_root / rel_path
        file_text = full_path.read_text(encoding="utf-8", errors="replace") if full_path.is_file() else ""
        file_lines = file_text.splitlines() if file_text else []
        added_linenos = {lineno for lineno, _ in added_entries}

        for lineno, line_text in added_entries:
            prev_line = file_lines[lineno - 2] if file_lines and 2 <= lineno <= len(file_lines) + 1 else ""
            findings.extend(_check_added_line_patterns(rel_path, lineno, line_text, prev_line))

        if file_text:
            ext = Path(rel_path).suffix.lower()
            if ext == ".py":
                findings.extend(_check_python_ast_and_catches(rel_path, file_text, added_linenos, boundary_sensitive))
            elif ext == ".java":
                findings.extend(_check_java_catches_and_wrappers(rel_path, file_text, added_linenos, boundary_sensitive))
            findings.extend(_check_overexplained_comment_blocks(rel_path, file_text, added_linenos))

    deduped: list[DeslopFinding] = []
    seen: set[tuple[str, int, str]] = set()
    for item in sorted(findings, key=lambda f: (f.file, f.line, f.rule)):
        key = (item.file, item.line, item.rule)
        if key not in seen:
            seen.add(key)
            deduped.append(item)
    return deduped, files_scanned


def compute_diff_fingerprint(diff_text: str) -> tuple[list[str], str]:
    """Return `(sorted_inspectable_files, sha256_hex)` for added lines in `diff_text`."""
    added_by_file = _parse_added_lines(diff_text)
    inspectable = sorted(f for f in added_by_file if is_inspectable_path(f))
    if not inspectable:
        return [], ""

    hasher = hashlib.sha256()
    for rel_path in inspectable:
        hasher.update(rel_path.encode("utf-8"))
        hasher.update(b"\0")
        for lineno, line_text in added_by_file[rel_path]:
            hasher.update(f"{lineno}:{line_text}\n".encode("utf-8", errors="replace"))
    return inspectable, hasher.hexdigest()


def _extract_inspectable_diff_excerpt(
    diff_text: str,
    inspectable_set: set[str],
    max_lines: int,
) -> tuple[str, int, bool]:
    """Filter unified diff text to inspectable files and bound output to `max_lines`."""
    if not inspectable_set or not diff_text:
        return "", 0, False

    filtered: list[str] = []
    include_block = False
    for raw_line in diff_text.splitlines():
        if raw_line.startswith("diff --git "):
            parts = raw_line.split()
            cand = parts[-1] if parts else ""
            rel = _normalize_rel(cand[2:] if cand.startswith("b/") else cand)
            include_block = rel in inspectable_set
        elif raw_line.startswith("+++ "):
            target = raw_line[4:].strip()
            if target != "/dev/null":
                rel = _normalize_rel(target[2:] if target.startswith("b/") else target)
                include_block = rel in inspectable_set
        if include_block:
            filtered.append(raw_line)

    cap = max(1, min(500, int(max_lines)))
    total_lines = len(filtered)
    truncated = total_lines > cap
    return "\n".join(filtered[:cap]), total_lines, truncated


def resolve_allowed_worktree(repo_root: Path, worktree_path: str = "") -> Path:
    """Resolve `worktree_path` only if it matches a registered worktree in `git worktree list`."""
    base_root = Path(repo_root).resolve()
    raw = worktree_path.strip()
    if not raw:
        return base_root

    candidate = Path(raw)
    if not candidate.is_absolute():
        candidate = (base_root / candidate).resolve()
    else:
        candidate = candidate.resolve()

    res = _run_git(["worktree", "list", "--porcelain"], base_root)
    if res.returncode != 0:
        raise ValueError(f"Could not enumerate git worktrees: {(res.stderr or res.stdout).strip()}")

    registered: set[Path] = {base_root}
    for line in res.stdout.splitlines():
        if line.startswith("worktree "):
            wt = line[9:].strip()
            if wt:
                registered.add(Path(wt).resolve())

    if candidate not in registered:
        raise ValueError(f"Unregistered or disallowed worktree_path: {worktree_path}")
    return candidate


def analyze_diff(
    repo_root: Path,
    *,
    base_ref: str = "origin/main",
    staged_only: bool = False,
    paths: Sequence[str] | None = None,
    strict: bool = False,
    include_diff: bool = False,
    max_diff_lines: int = 200,
) -> dict[str, Any]:
    """Run heuristic deslop scan over staged or branch-vs-base git diff."""
    root = Path(repo_root).resolve()
    scoped_paths = [_normalize_rel(p) for p in paths if p and p.strip()] if paths else []

    if staged_only:
        resolved_ref = "INDEX"
        cmd = ["diff", "--cached", "--unified=0", "--no-color"]
        if scoped_paths:
            cmd.extend(["--", *scoped_paths])
        res = _run_git(cmd, root)
        if res.returncode != 0:
            return {"ok": False, "error": f"git diff --cached failed: {(res.stderr or res.stdout).strip()}"}
        diff_text = res.stdout
    else:
        resolved_ref = _resolve_base_ref(root, base_ref)
        cmd_committed = ["diff", "--unified=0", "--no-color", f"{resolved_ref}...HEAD"]
        cmd_working = ["diff", "--unified=0", "--no-color", "HEAD"]
        if scoped_paths:
            cmd_committed.extend(["--", *scoped_paths])
            cmd_working.extend(["--", *scoped_paths])
        res_committed = _run_git(cmd_committed, root)
        res_working = _run_git(cmd_working, root)
        if res_committed.returncode != 0:
            return {"ok": False, "error": f"git diff {resolved_ref}...HEAD failed: {(res_committed.stderr or res_committed.stdout).strip()}"}
        diff_text = res_committed.stdout
        if res_working.returncode == 0 and res_working.stdout.strip():
            diff_text = f"{diff_text}\n{res_working.stdout}"

    inspectable_files, diff_hash = compute_diff_fingerprint(diff_text)
    findings, files_scanned = scan_diff_text(diff_text, root)
    counts = dict(sorted(Counter(f.rule for f in findings).items()))
    advisory_warnings = [
        f"{f.file}:{f.line} [{f.rule}] {f.message}"
        for f in findings[:20]
    ]
    out: dict[str, Any] = {
        "ok": (not strict) or (len(findings) == 0),
        "strict": strict,
        "base_ref": resolved_ref,
        "staged_only": staged_only,
        "files_scanned": files_scanned,
        "inspectable_files": inspectable_files,
        "diff_hash": diff_hash,
        "findings_count": len(findings),
        "counts_by_rule": counts,
        "findings": [asdict(f) for f in findings],
        "advisory_warnings": advisory_warnings,
    }
    if include_diff:
        excerpt, total_lines, truncated = _extract_inspectable_diff_excerpt(
            diff_text, set(inspectable_files), max_diff_lines
        )
        out["diff_excerpt"] = excerpt
        out["diff_total_lines"] = total_lines
        out["diff_truncated"] = truncated
    return out


def main(argv: Sequence[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Heuristic pre-commit AI-slop diff scanner.")
    parser.add_argument("--base", default="origin/main", help="Git base ref for branch diff (default: origin/main).")
    parser.add_argument("--staged", action="store_true", help="Inspect only staged index diff.")
    parser.add_argument("--strict", action="store_true", help="Exit 1 if any findings are detected.")
    parser.add_argument("--json", action="store_true", help="Emit JSON output.")
    parser.add_argument("paths", nargs="*", help="Optional path filters.")
    args = parser.parse_args(argv)

    try:
        report = analyze_diff(
            Path(__file__).resolve().parents[1],
            base_ref=args.base,
            staged_only=args.staged,
            paths=args.paths or None,
            strict=args.strict,
        )
    except Exception as exc:
        if args.json:
            print(json.dumps({"ok": False, "error": str(exc)}, indent=2))
        else:
            print(f"[deslop] ERROR: {exc}", file=sys.stderr)
        return 2

    if "error" in report:
        if args.json:
            print(json.dumps(report, indent=2))
        else:
            print(f"[deslop] ERROR: {report['error']}", file=sys.stderr)
        return 2

    if args.json:
        print(json.dumps(report, indent=2, ensure_ascii=False))
    else:
        count = report["findings_count"]
        mode = "staged" if report["staged_only"] else f"diff vs {report['base_ref']}"
        if count == 0:
            print(f"[deslop] OK ({mode}, {report['files_scanned']} file(s) scanned): 0 findings.")
        else:
            print(f"[deslop] {count} potential slop finding(s) ({mode}, {report['files_scanned']} file(s) scanned):")
            for warning in report["advisory_warnings"]:
                print(f"  - {warning}")
    return 0 if report["ok"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
