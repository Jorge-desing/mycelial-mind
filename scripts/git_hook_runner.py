#!/usr/bin/env python3
"""Fast, selective Git hook runner for Mycelial Mind (.githooks/pre-commit & pre-push)."""

from __future__ import annotations

import argparse
import os
import re
import site
import subprocess
import sys
import unittest
from pathlib import Path
from typing import Any, Mapping, Sequence

REPO_ROOT = Path(__file__).resolve().parents[1]
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

_AGENT_TMP_RE = re.compile(r"^(?:.*/)?\.agent-tmp(?:/|$)")
_GENERATED_RESOURCES_PREFIX = "src/generated/resources/"
_SPOTLESS_JAVA_PREFIXES = ("src/main/java/", "src/test/java/")
_SECRET_PATTERNS: tuple[tuple[str, re.Pattern[str]], ...] = (
    ("github_token", re.compile(r"\b(?:ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{20,}\b")),
    ("github_pat", re.compile(r"\bgithub_pat_[A-Za-z0-9_]{20,}\b")),
    ("aws_access_key", re.compile(r"\bAKIA[0-9A-Z]{16}\b")),
    ("private_key", re.compile(r"-----BEGIN (?:RSA |EC |DSA |OPENSSH |PGP )?PRIVATE KEY-----")),
    ("google_api_key", re.compile(r"\bAIza[0-9A-Za-z_-]{35}\b")),
    ("api_secret_sk", re.compile(r"\bsk-[A-Za-z0-9_-]{24,}\b")),
)
_DIFF_HUNK_RE = re.compile(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,\d+)? @@")
_MCP_BRIDGE_UNIT_TESTS = (
    "scripts/mcp/test_bridge_unit.py",
    "scripts/mcp/test_live_lifecycle.py",
    "scripts/test_deslop_check.py",
    "scripts/test_antigravity_deslop_hook.py",
)


def sanitize_subprocess_env(base_env: Mapping[str, str]) -> tuple[dict[str, str], bool]:
    """Strip broken GIT_CONFIG_* tuples (e.g. empty GIT_CONFIG_VALUE_<i> dropped on Windows)."""
    has_git_cfg_pairs = any(
        k.startswith("GIT_CONFIG_KEY_") or k.startswith("GIT_CONFIG_VALUE_")
        for k in base_env
    )
    raw_count = base_env.get("GIT_CONFIG_COUNT")
    broken = False
    if raw_count is not None:
        try:
            count = int(raw_count)
        except ValueError:
            broken = True
        else:
            if count < 0 or any(
                f"GIT_CONFIG_KEY_{idx}" not in base_env or f"GIT_CONFIG_VALUE_{idx}" not in base_env
                or (_is_windows() and base_env.get(f"GIT_CONFIG_VALUE_{idx}") == "")
                for idx in range(count)
            ):
                broken = True
    elif has_git_cfg_pairs:
        broken = True

    if not broken:
        return dict(base_env), False

    cleaned = {
        k: v
        for k, v in base_env.items()
        if k != "GIT_CONFIG_COUNT"
        and not k.startswith("GIT_CONFIG_KEY_")
        and not k.startswith("GIT_CONFIG_VALUE_")
    }
    return cleaned, True


def _candidate_repo_roots(repo_root: Path = REPO_ROOT) -> list[Path]:
    """Return repo_root and (if inside a git worktree) its common checkout root."""
    roots = [repo_root]
    res = _run_cmd(["git", "rev-parse", "--git-common-dir"], repo_root=repo_root)
    if res.returncode == 0 and res.stdout.strip():
        common_dir = Path(res.stdout.strip())
        if not common_dir.is_absolute():
            common_dir = (repo_root / common_dir).resolve()
        common_parent = common_dir.parent
        if common_parent != repo_root:
            roots.append(common_parent)
    return roots


def _resolve_mcp_venv_dir(repo_root: Path = REPO_ROOT) -> Path | None:
    """Locate `scripts/mcp/.venv` in repo_root or the parent checkout of a worktree."""
    for root in _candidate_repo_roots(repo_root=repo_root):
        candidate = root / "scripts" / "mcp" / ".venv"
        if candidate.is_dir():
            return candidate
    return None


def _is_windows() -> bool:
    """Return True when running on native Windows (test-patchable without mutating os.name)."""
    return os.name == "nt"


def _parse_pyvenv_base_python(venv_dir: Path) -> tuple[str, Path] | None:
    """Resolve `(base_python_exe, site_packages_dir)` from a venv's `pyvenv.cfg`."""
    cfg_path = venv_dir / "pyvenv.cfg"
    if not cfg_path.is_file():
        return None
    site_packages = venv_dir / "Lib" / "site-packages"
    if not site_packages.is_dir():
        return None

    entries: dict[str, str] = {}
    for line in cfg_path.read_text(encoding="utf-8", errors="replace").splitlines():
        if "=" not in line:
            continue
        key, val = line.split("=", 1)
        entries[key.strip().lower()] = val.strip()

    base_exe: Path | None = None
    if entries.get("executable"):
        base_exe = Path(entries["executable"])
    elif entries.get("home"):
        exe_name = "python.exe" if _is_windows() else "python"
        base_exe = Path(entries["home"]) / exe_name

    if base_exe is None or not base_exe.is_file():
        return None
    return str(base_exe), site_packages


def _resolve_mcp_python(repo_root: Path = REPO_ROOT) -> str:
    """Prefer the project MCP venv Python when present (including parent checkout of a worktree)."""
    for root in _candidate_repo_roots(repo_root=repo_root):
        for rel in (
            Path("scripts") / "mcp" / ".venv" / "Scripts" / "python.exe",
            Path("scripts") / "mcp" / ".venv" / "bin" / "python",
        ):
            candidate = root / rel
            if candidate.is_file():
                return str(candidate)
    return sys.executable


def _resolve_mcp_unittest_command(
    repo_root: Path = REPO_ROOT,
    test_targets: Sequence[str] = _MCP_BRIDGE_UNIT_TESTS,
) -> list[str]:
    """Build the unittest invocation, avoiding Windows `venvlauncher.exe` DLL sandbox blocks."""
    if _is_windows():
        venv_dir = _resolve_mcp_venv_dir(repo_root=repo_root)
        if venv_dir is not None:
            resolved = _parse_pyvenv_base_python(venv_dir)
            if resolved is not None:
                base_py, site_packages = resolved
                return [
                    base_py,
                    str(Path(__file__).resolve()),
                    "_run-venv-unittest",
                    "--site-packages",
                    str(site_packages),
                    *test_targets,
                ]
    mcp_py = _resolve_mcp_python(repo_root=repo_root)
    return [mcp_py, "-m", "unittest", *test_targets]


def _run_cmd(
    cmd: list[str],
    *,
    repo_root: Path = REPO_ROOT,
    env: dict[str, str] | None = None,
) -> subprocess.CompletedProcess[str]:
    clean_env, _ = sanitize_subprocess_env(env if env is not None else os.environ)
    mcp_path = str(repo_root / "scripts" / "mcp")
    existing_pp = clean_env.get("PYTHONPATH", "")
    pp_parts = [p for p in existing_pp.split(os.pathsep) if p]
    if str(repo_root) not in pp_parts:
        pp_parts.insert(0, str(repo_root))
    if mcp_path not in pp_parts:
        pp_parts.insert(0, mcp_path)
    clean_env["PYTHONPATH"] = os.pathsep.join(pp_parts)
    return subprocess.run(
        cmd,
        cwd=str(repo_root),
        env=clean_env,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )


def get_staged_files(repo_root: Path = REPO_ROOT) -> list[str]:
    """Return staged paths (Add/Copy/Modify/Rename) normalized with forward slashes."""
    res = _run_cmd(
        ["git", "diff", "--cached", "--name-only", "--diff-filter=ACMR"],
        repo_root=repo_root,
    )
    if res.returncode != 0:
        raise RuntimeError(
            f"git diff --cached failed ({res.returncode}): {(res.stderr or res.stdout).strip()}"
        )
    return [line.strip().replace("\\", "/") for line in res.stdout.splitlines() if line.strip()]


def plan_pre_commit_checks(staged_files: Sequence[str]) -> dict[str, Any]:
    """Determine blocked paths and fast local checks (`py_compile`, `spotlessCheck`)."""
    normalized = [p.strip().replace("\\", "/") for p in staged_files if p.strip()]
    blocked_tmp = [p for p in normalized if _AGENT_TMP_RE.match(p)]
    blocked_generated = [p for p in normalized if p.startswith(_GENERATED_RESOURCES_PREFIX)]

    script_py_targets = [
        p for p in normalized if p.endswith(".py") and p.startswith("scripts/")
    ]
    touches_spotless_java = any(
        p.endswith(".java")
        and any(p.startswith(prefix) for prefix in _SPOTLESS_JAVA_PREFIXES)
        for p in normalized
    )

    return {
        "blocked_tmp": blocked_tmp,
        "blocked_generated": blocked_generated,
        "run_skills_check": False,
        "py_compile_targets": script_py_targets,
        "run_mcp_unit_tests": False,
        "run_spotless_check": touches_spotless_java,
    }


def scan_diff_for_secrets(diff_text: str) -> list[dict[str, Any]]:
    """Scan added lines in a unified diff for common secret/token patterns without echoing values."""
    findings: list[dict[str, Any]] = []
    current_file = ""
    lineno = 0
    for raw_line in diff_text.splitlines():
        if raw_line.startswith("+++ b/"):
            current_file = raw_line[6:].strip()
            continue
        if raw_line.startswith("@@ "):
            match = _DIFF_HUNK_RE.match(raw_line)
            lineno = int(match.group(1)) if match else 0
            continue
        if raw_line.startswith("+") and not raw_line.startswith("+++"):
            content = raw_line[1:]
            for rule_name, pattern in _SECRET_PATTERNS:
                if pattern.search(content):
                    findings.append({"file": current_file or "<unknown>", "line": lineno, "rule": rule_name})
            lineno += 1
        elif not raw_line.startswith("-"):
            lineno += 1
    return findings


def get_staged_diff(repo_root: Path = REPO_ROOT) -> str:
    """Return the unified diff of staged additions/modifications for lightweight secret scanning."""
    res = _run_cmd(["git", "diff", "--cached", "--unified=0", "--no-color"], repo_root=repo_root)
    return res.stdout if res.returncode == 0 else ""


def _resolve_spotless_check_command(repo_root: Path = REPO_ROOT) -> list[str]:
    """Return the Gradle spotlessCheck invocation for the active OS."""
    if _is_windows():
        return [
            "cmd.exe",
            "/d",
            "/c",
            "gradlew.bat",
            "spotlessCheck",
            "--console=plain",
            "--max-workers=1",
        ]
    return ["./gradlew", "spotlessCheck", "--console=plain", "--max-workers=1"]


def _build_gradle_env(base_env: Mapping[str, str] | None = None) -> dict[str, str]:
    """Ensure JDK 21 is selected when invoking Gradle on Windows hosts with newer defaults."""
    env = dict(base_env if base_env is not None else os.environ)
    if _is_windows():
        jdk21_dir = Path(r"C:\Program Files\Java\jdk-21")
        if (jdk21_dir / "bin" / "java.exe").is_file() and "jdk-21" not in env.get("JAVA_HOME", "").lower():
            env["JAVA_HOME"] = str(jdk21_dir)
            env["PATH"] = f"{jdk21_dir / 'bin'}{os.pathsep}{env.get('PATH', '')}"
    return env


def _execute_step(
    name: str,
    cmd: list[str],
    *,
    repo_root: Path = REPO_ROOT,
    env: dict[str, str] | None = None,
) -> bool:
    res = _run_cmd(cmd, repo_root=repo_root, env=env)
    if res.returncode == 0:
        print(f"[git-hook] OK: {name}")
        return True
    print(f"[git-hook] FAIL: {name} (exit {res.returncode})", file=sys.stderr)
    if res.stdout.strip():
        print(res.stdout.strip(), file=sys.stderr)
    if res.stderr.strip():
        print(res.stderr.strip(), file=sys.stderr)
    return False


def _run_advisory_deslop_check(
    staged_files: Sequence[str],
    *,
    repo_root: Path = REPO_ROOT,
) -> None:
    """Emit non-blocking deslop warnings on added lines of staged inspectable files."""
    try:
        from scripts import deslop_check

        inspectable = [p for p in staged_files if deslop_check.is_inspectable_path(p)]
        if not inspectable:
            return
        report = deslop_check.analyze_diff(
            repo_root,
            staged_only=True,
            paths=inspectable,
            strict=False,
        )
        findings = report.get("findings") or []
        if not findings:
            return
        print(
            f"[git-hook] ADVISORY (deslop): {len(findings)} potential slop item(s) in staged diff (non-blocking):",
            file=sys.stderr,
        )
        for warning in report.get("advisory_warnings", [])[:8]:
            print(f"  - {warning}", file=sys.stderr)
        if len(findings) > 8:
            print(f"  ... ({len(findings) - 8} more; run `task deslop:check:staged`)", file=sys.stderr)
    except Exception as exc:
        print(f"[git-hook] ADVISORY (deslop) skipped: {exc}", file=sys.stderr)


def run_pre_commit(
    staged_files: Sequence[str] | None = None,
    *,
    repo_root: Path = REPO_ROOT,
    staged_diff: str | None = None,
) -> int:
    """Execute pre-commit hygiene blocks, secret scan, and selective validation checks."""
    files = list(staged_files) if staged_files is not None else get_staged_files(repo_root=repo_root)
    plan = plan_pre_commit_checks(files)

    if plan["blocked_tmp"]:
        print(
            "[git-hook] BLOCKED: staged files inside .agent-tmp/ are not allowed:\n  - "
            + "\n  - ".join(plan["blocked_tmp"]),
            file=sys.stderr,
        )
        return 1

    if plan["blocked_generated"]:
        print(
            "[git-hook] BLOCKED: staged files inside src/generated/resources/ are protected "
            "(edit the DataProvider and run `./gradlew runData`, using `--no-verify` only when "
            "intentionally committing regenerated output):\n  - "
            + "\n  - ".join(plan["blocked_generated"]),
            file=sys.stderr,
        )
        return 1

    diff_text = staged_diff if staged_diff is not None else (get_staged_diff(repo_root=repo_root) if staged_files is None else "")
    secret_hits = scan_diff_for_secrets(diff_text) if diff_text else []
    if secret_hits:
        details = "\n  - ".join(f"{h['file']}:{h['line']} ({h['rule']})" for h in secret_hits)
        print(
            "[git-hook] BLOCKED: potential secret/token detected in staged diff (values redacted):\n  - "
            + details,
            file=sys.stderr,
        )
        return 1

    if diff_text:
        from scripts import antislop_delivery_gate

        gate_report = antislop_delivery_gate.evaluate_diff_text(
            diff_text,
            repo_root,
            base_ref="INDEX",
            staged_only=True,
        )
        if gate_report["status"] == "FAIL":
            details = "\n  - ".join(
                f"{b['file']}:{b['line']} [{b['rule']}] {b['message']}"
                if b["line"]
                else f"{b['file']} [{b['rule']}] {b['message']}"
                for b in gate_report["blockers"][:8]
            )
            print(
                "[git-hook] BLOCKED: Antislop Delivery Gate FAIL:\n  - " + details,
                file=sys.stderr,
            )
            return 1
        if gate_report["warnings"]:
            print(
                f"[git-hook] ADVISORY (Antislop Delivery Gate): {len(gate_report['warnings'])} warning(s):",
                file=sys.stderr,
            )
            for w in gate_report["warnings"][:8]:
                loc = f"{w['file']}:{w['line']}" if w["line"] else w["file"]
                print(f"  - {loc} [{w['rule']}] {w['message']}", file=sys.stderr)

    steps: list[tuple[str, list[str], dict[str, str] | None]] = []
    if plan["run_skills_check"]:
        steps.append(("validate_agent_skills", [sys.executable, "scripts/validate_agent_skills.py"], None))
    if plan["py_compile_targets"]:
        steps.append(("py_compile", [sys.executable, "-m", "py_compile", *plan["py_compile_targets"]], None))
    if plan["run_mcp_unit_tests"]:
        steps.append(("mcp_unit_tests", _resolve_mcp_unittest_command(repo_root=repo_root), None))
    if plan["run_spotless_check"]:
        steps.append(("spotlessCheck", _resolve_spotless_check_command(repo_root=repo_root), _build_gradle_env()))

    if not steps:
        if not diff_text:
            _run_advisory_deslop_check(files, repo_root=repo_root)
        print("[git-hook] pre-commit: no matching automation/skill/Java changes staged; skipping heavy checks.")
        return 0

    for name, cmd, step_env in steps:
        ok = _execute_step(name, cmd, repo_root=repo_root, env=step_env) if step_env is not None else _execute_step(name, cmd, repo_root=repo_root)
        if not ok:
            if name == "spotlessCheck":
                print(
                    "[git-hook] Java formatting check failed. Run: task format (or .\\gradlew.bat spotlessApply)",
                    file=sys.stderr,
                )
            return 1
    if not diff_text:
        _run_advisory_deslop_check(files, repo_root=repo_root)
    return 0


def run_pre_push(*, repo_root: Path = REPO_ROOT) -> int:
    """Execute fast pre-push CodeMode contract check (<0.5s); full suites run in CI."""
    steps: list[tuple[str, list[str]]] = [
        ("codemode_sync", [sys.executable, "scripts/mcp/codemode_sync.py", "--check"]),
    ]
    for name, cmd in steps:
        if not _execute_step(name, cmd, repo_root=repo_root):
            return 1
    return 0


def _run_venv_unittest(
    site_packages: Path,
    tests: Sequence[str],
    *,
    repo_root: Path = REPO_ROOT,
) -> int:
    """Attach venv site-packages via `site.addsitedir` (`.pth` aware) and run unittest."""
    site.addsitedir(str(site_packages))
    mcp_path = str(repo_root / "scripts" / "mcp")
    for path_entry in (mcp_path, str(repo_root)):
        if path_entry not in sys.path:
            sys.path.insert(0, path_entry)
    targets = list(tests) if tests else list(_MCP_BRIDGE_UNIT_TESTS)
    program = unittest.main(module=None, argv=["unittest", *targets], exit=False)
    return 0 if program.result.wasSuccessful() else 1


def main(argv: Sequence[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Mycelial Mind opt-in Git hook runner")
    parser.add_argument(
        "hook",
        choices=("pre-commit", "pre-push", "_run-venv-unittest"),
        help="Git hook stage to execute",
    )
    parser.add_argument(
        "--staged-files",
        nargs="*",
        default=None,
        help="Optional staged file paths override for deterministic testing",
    )
    parser.add_argument(
        "--site-packages",
        default=None,
        help="Venv site-packages directory for `_run-venv-unittest`",
    )
    parser.add_argument(
        "tests",
        nargs="*",
        help="Test targets for `_run-venv-unittest`",
    )
    args = parser.parse_args(argv)
    if args.hook == "pre-commit":
        return run_pre_commit(staged_files=args.staged_files)
    if args.hook == "_run-venv-unittest":
        if not args.site_packages:
            parser.error("--site-packages is required with _run-venv-unittest")
        return _run_venv_unittest(Path(args.site_packages), args.tests)
    return run_pre_push()


if __name__ == "__main__":
    raise SystemExit(main())
