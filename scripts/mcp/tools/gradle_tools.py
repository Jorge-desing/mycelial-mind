"""Gradle build/test runners, cache/dist packaging, and build report MCP tools."""

from __future__ import annotations

import csv
import json
import os
import re
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path
from typing import Any, Callable

import server as _s

__all__ = [
    "_parse_gametest_timings_text",
    "_run_gradle_with_fallbacks",
    "run_gradle_task",
    "run_clean_slop_check",
    "run_verify_mod",
    "manage_verify_cache",
    "package_dist",
    "get_latest_pitest_report",
    "get_latest_junit_report",
    "get_latest_quality_report",
    "get_latest_gametest_timings",
]


async def _run_gradle_with_fallbacks(
    operation: str,
    cmd: list[str],
    *,
    timeout_secs: int,
    tail_lines: int,
    lock_wait_secs: float,
    gradle_home_mode: str = "auto",
    custom_gradle_home: Path | None = None,
    build_retry_cmd: Callable[[bool, bool, bool], list[str]] | None = None,
) -> dict[str, Any]:
    """Run a Gradle or Verify-Mod command under the inter-process lock with lock, TLS JKS, and offline cache fallbacks."""
    mode = _s._normalize_gradle_home_mode(gradle_home_mode)
    env_gradle_home = os.environ.get("GRADLE_USER_HOME", "").rstrip("\\/")
    init_local = mode == "local"
    init_global = mode == "global"
    using_local_home = init_local or (mode == "auto" and env_gradle_home.endswith(".gradle-user-home"))
    fallback_applied = False
    tls_fallback_applied = False
    offline_global_fallback_applied = False
    local_gradle_home = _s.REPO_ROOT / ".gradle-user-home"
    initial_env = _s._build_gradle_env(
        _s.REPO_ROOT,
        force_local_home=init_local,
        force_global_home=init_global,
    )
    if custom_gradle_home is not None:
        initial_env["GRADLE_USER_HOME"] = str(custom_gradle_home)
    used_gradle_home = initial_env.get("GRADLE_USER_HOME") or (env_gradle_home if not init_global else None) or None

    try:
        async with _s._acquire_gradle_lock(operation, wait_secs=lock_wait_secs):
            res = await _s._run_subprocess_async(
                cmd,
                env=initial_env,
                timeout_secs=timeout_secs,
                tail_lines=tail_lines,
            )
            hit_lock = (
                not res.get("ok")
                and not using_local_home
                and mode != "global"
                and local_gradle_home.is_dir()
                and _s._is_gradle_wrapper_lock_error(res)
            )
            hit_tls = not res.get("ok") and _s._is_gradle_tls_truststore_error(res)
            hit_offline_miss = (
                not res.get("ok")
                and using_local_home
                and mode == "auto"
                and _s._is_gradle_offline_cache_miss(res)
            )
            if hit_lock or hit_tls or hit_offline_miss:
                retry_cmd = build_retry_cmd(hit_lock, hit_tls, hit_offline_miss) if build_retry_cmd is not None else cmd
                retry_force_global = init_global or hit_offline_miss
                retry_force_local = not retry_force_global and (using_local_home or hit_lock)
                fallback_env = _s._build_gradle_env(
                    _s.REPO_ROOT,
                    force_local_home=retry_force_local,
                    force_global_home=retry_force_global,
                    avoid_windows_root_tls=hit_tls,
                )
                if custom_gradle_home is not None:
                    fallback_env["GRADLE_USER_HOME"] = str(custom_gradle_home)
                res = await _s._run_subprocess_async(
                    retry_cmd,
                    env=fallback_env,
                    timeout_secs=timeout_secs,
                    tail_lines=tail_lines,
                )
                fallback_applied = hit_lock
                tls_fallback_applied = hit_tls
                offline_global_fallback_applied = hit_offline_miss
                if hit_lock:
                    _s._FALLBACK_STATS["gradle_home_lock"] += 1
                if hit_tls:
                    _s._FALLBACK_STATS["gradle_tls_jks"] += 1
                if hit_offline_miss:
                    _s._FALLBACK_STATS["gradle_offline_global"] += 1
                used_gradle_home = fallback_env.get("GRADLE_USER_HOME") or (None if retry_force_global else used_gradle_home)
    except _s._GradleLockBusyError as exc:
        return {"ok": False, "stage": "gradle_lock", "error": str(exc), "lock_owner": exc.owner}

    _s._invalidate_cache()
    annotated = _s._annotate_gradle_result(res)
    annotated["gradle_home_mode"] = mode
    annotated["gradle_home_fallback"] = fallback_applied
    annotated["gradle_tls_fallback"] = tls_fallback_applied
    annotated["gradle_offline_global_fallback"] = offline_global_fallback_applied
    if used_gradle_home:
        annotated["gradle_user_home"] = used_gradle_home
    return annotated


@_s._tool(tags={"gradle"})
async def run_gradle_task(
    tasks: list[str],
    no_daemon: bool = False,
    max_workers: int = 2,
    timeout_secs: int = 300,
    offline: bool | None = None,
    isolated_gametests: bool = False,
    test_filter: str = "",
    gametest_filter: str = "",
    visual_smoke_mode: str = "",
    animation_pair: str = "",
    lock_wait_secs: float = 30.0,
    gradle_home: str = "auto",
    jmh_include: str = "",
    gradle_user_home: str = "",
) -> dict[str, Any]:
    """Run allowlisted Gradle tasks; publishMods is restricted to a forced local dry-run.

    Uses JDK 21 and Windows root truststore automatically. Supports anti-slop tasks
    (check, jar, spotlessApply/Check, pmdMain/Test, cpdCheck/TestCheck/ProductionCheck,
    rewriteDryRun/Run with auto --no-configuration-cache) and jmhClasses/runJmh/runVoxelJmh/runPerfJmh
    (with optional jmh_include filter). Supports gradle_home in {'auto','global','local'},
    auto-enables --offline on local cache, and retries on wrapper locks, TLS WINDOWS-ROOT failures
    (forcing --no-daemon + JKS), or offline cache misses (falling back from .gradle-user-home to global cache).
    """
    mode = _s._normalize_gradle_home_mode(gradle_home)
    custom_home = None
    if gradle_user_home:
        custom_home = Path(gradle_user_home)
        if not custom_home.is_absolute():
            custom_home = _s.REPO_ROOT / custom_home
        custom_home = custom_home.resolve()
        diagnostics_root = (_s.REPO_ROOT / "artifacts" / "diagnostics").resolve()
        if not custom_home.is_relative_to(diagnostics_root) or not custom_home.is_dir():
            return {"ok": False, "stage": "validation", "error": "Gradle user home must be an existing directory under artifacts/diagnostics"}
        if mode != "local":
            return {"ok": False, "stage": "validation", "error": "A custom Gradle user home requires gradle_home=local"}
    env_gradle_home = os.environ.get("GRADLE_USER_HOME", "").rstrip("\\/")
    using_local_home = mode == "local" or (mode == "auto" and env_gradle_home.endswith(".gradle-user-home"))
    use_offline = (
        offline
        if offline is not None
        else (using_local_home and "--refresh-dependencies" not in tasks)
    )
    cmd = _s._build_gradle_task_command(
        tasks,
        max_workers,
        no_daemon,
        use_offline,
        isolated_gametests=isolated_gametests,
        test_filter=test_filter,
        gametest_filter=gametest_filter,
        visual_smoke_mode=visual_smoke_mode,
        animation_pair=animation_pair,
        jmh_include=jmh_include,
    )

    def _retry_cmd(hit_lock: bool, hit_tls: bool, hit_offline_miss: bool) -> list[str]:
        fallback_offline = (
            False
            if hit_offline_miss
            else (use_offline or (hit_lock and "--refresh-dependencies" not in tasks))
        )
        retry_no_daemon = no_daemon or hit_tls
        retry_tasks = list(tasks)
        if hit_tls and "-Djavax.net.ssl.trustStoreType=JKS" not in retry_tasks:
            retry_tasks.append("-Djavax.net.ssl.trustStoreType=JKS")
        return _s._build_gradle_task_command(
            retry_tasks,
            max_workers,
            retry_no_daemon,
            fallback_offline,
            isolated_gametests=isolated_gametests,
            test_filter=test_filter,
            gametest_filter=gametest_filter,
            visual_smoke_mode=visual_smoke_mode,
            animation_pair=animation_pair,
            jmh_include=jmh_include,
        )

    return await _run_gradle_with_fallbacks(
        f"run_gradle_task:{','.join(tasks)}",
        cmd,
        timeout_secs=timeout_secs,
        tail_lines=60,
        lock_wait_secs=lock_wait_secs,
        gradle_home_mode=mode,
        custom_gradle_home=custom_home,
        build_retry_cmd=_retry_cmd,
    )


@_s._tool(tags={"gradle", "diagnostics"})
async def run_clean_slop_check(
    apply_spotless: bool = False,
    include_pmd_main: bool = True,
    include_cpd: bool = True,
    include_cpd_production: bool = False,
    include_rewrite_dry_run: bool = False,
    gradle_home: str = "auto",
    no_daemon: bool = False,
    max_workers: int = 2,
    timeout_secs: int = 420,
) -> dict[str, Any]:
    """Run Spotless + PMD + optional CPD/OpenRewrite anti-slop pipeline and attach parsed quality report."""
    tasks: list[str] = ["spotlessApply" if apply_spotless else "spotlessCheck", "pmdTest"]
    if include_pmd_main:
        tasks.append("pmdMain")
    if include_cpd:
        tasks.append("cpdCheck")
    if include_cpd_production:
        tasks.append("cpdProductionCheck")
    if include_rewrite_dry_run:
        tasks.append("rewriteDryRun")
    res = await _s.run_gradle_task(
        tasks,
        no_daemon=no_daemon,
        max_workers=max_workers,
        timeout_secs=timeout_secs,
        gradle_home=gradle_home,
    )
    return {
        **res,
        "tasks": tasks,
        "quality_report": _s.get_latest_quality_report(),
    }


@_s._tool(tags={"gradle", "diagnostics"})
async def run_verify_mod(
    include_server_smoke: bool = False,
    include_visual_smoke: bool = False,
    include_structure_visual_smoke: bool = False,
    include_worldgen_audit: bool = False,
    worldgen_audit_radius: int = 8,
    force_regenerate: bool = False,
    no_daemon: bool = False,
    game_test_filter: str = "",
    isolated_gametests: bool = False,
    skip_studios: bool = False,
    timeout_secs: int = 540,
    lock_wait_secs: float = 30.0,
) -> dict[str, Any]:
    """Run scripts/Verify-Mod.ps1 full validation pipeline (serialized via Gradle lock).

    Supports optional `game_test_filter` (passed as `-GameTestFilter`), `isolated_gametests`
    (`-IsolatedGameTests`), and `skip_studios` (`-SkipStudios`) for fast targeted runs.
    """
    clean_gt_filter = game_test_filter.strip()
    if clean_gt_filter and not _s._GAMETEST_FILTER_RE.match(clean_gt_filter):
        return {"ok": False, "error": f"Invalid game_test_filter: {game_test_filter!r}"}

    cmd = [
        "powershell.exe",
        "-NoProfile",
        "-ExecutionPolicy",
        "Bypass",
        "-File",
        "scripts/Verify-Mod.ps1",
    ]
    if include_server_smoke:
        cmd.append("-IncludeServerSmoke")
    if include_visual_smoke:
        cmd.append("-IncludeVisualSmoke")
    if include_structure_visual_smoke:
        cmd.append("-IncludeStructureVisualSmoke")
    if include_worldgen_audit:
        cmd.extend(["-IncludeWorldgenAudit", "-WorldgenAuditRadius", str(worldgen_audit_radius)])
    if force_regenerate:
        cmd.append("-ForceRegenerate")
    if no_daemon:
        cmd.append("-NoDaemon")
    if isolated_gametests:
        cmd.append("-IsolatedGameTests")
    if clean_gt_filter:
        cmd.extend(["-GameTestFilter", clean_gt_filter])
    if skip_studios:
        cmd.append("-SkipStudios")
    return await _run_gradle_with_fallbacks(
        "run_verify_mod",
        cmd,
        timeout_secs=timeout_secs,
        tail_lines=80,
        lock_wait_secs=lock_wait_secs,
    )


@_s._tool(tags={"gradle", "meta"})
def manage_verify_cache(action: str = "status", scope: str = "all") -> dict[str, Any]:
    """Check or clear SHA-256 verification stamps in build/.verify-stamps/.

    Args:
        action: 'status' to check which scopes are cached, or 'clear' to invalidate stamps.
        scope: 'all', 'models', 'textures', or 'datagen'.
    """
    from scripts.verify_cache import SCOPES, STAMP_DIR, _compute_digest, _outputs_present

    if action not in {"status", "clear"}:
        raise ValueError("action must be 'status' or 'clear'")
    targets = sorted(SCOPES) if scope == "all" else [scope]
    for s in targets:
        if s not in SCOPES:
            raise ValueError(f"Invalid scope '{s}'. Expected one of: {['all', *sorted(SCOPES)]}")

    if action == "clear":
        removed: list[str] = []
        for s in targets:
            stamp = STAMP_DIR / f"{s}.sha256"
            if stamp.is_file():
                stamp.unlink()
                removed.append(s)
        return {"ok": True, "action": "clear", "removed": removed}

    status: dict[str, dict[str, Any]] = {}
    for s in targets:
        stamp = STAMP_DIR / f"{s}.sha256"
        outputs_ok = _outputs_present(s)
        digest = _compute_digest(SCOPES[s])
        stored = stamp.read_text(encoding="utf-8").strip() if stamp.is_file() else None
        status[s] = {
            "cached": bool(outputs_ok and stored == digest),
            "outputs_present": outputs_ok,
            "stamp_exists": stamp.is_file(),
        }
    return {
        "ok": True,
        "action": "status",
        "all_cached": all(v["cached"] for v in status.values()),
        "scopes": status,
    }


@_s._tool(tags={"gradle", "meta"})
async def package_dist(
    verify_only: bool = False,
    keep_old: bool = False,
    timeout_secs: int = 120,
) -> dict[str, Any]:
    """Package or verify dist/mycelialmind-<ver>-mc1.21.1-neoforge/ + .zip with bit-for-bit SHA-256 checks."""
    args = ["-Json"]
    if verify_only:
        args.append("-VerifyOnly")
    if keep_old:
        args.append("-KeepOld")
    res = await _s._run_ps1_async("scripts/Package-Dist.ps1", args, timeout_secs=timeout_secs, tail_lines=40)
    parsed: dict[str, Any] | None = None
    for line in reversed((res.get("stdout_tail") or "").splitlines()):
        stripped = line.strip()
        if stripped.startswith("{") and stripped.endswith("}"):
            try:
                candidate = json.loads(stripped)
                if isinstance(candidate, dict):
                    parsed = candidate
                    break
            except json.JSONDecodeError:
                continue
    if res.get("ok") and parsed is not None:
        return parsed
    if parsed is not None:
        return {"ok": bool(res.get("ok")) and bool(parsed.get("ok")), **parsed, "stderr_tail": res.get("stderr_tail", "")}
    return res


@_s._tool(tags={"gradle", "reports"})
def get_latest_pitest_report(max_survived: int = 20) -> dict[str, Any]:
    """Summarize build/reports/pitest/mutations.csv (status counts, mutation score, and survived sample)."""
    csv_file = _s.REPO_ROOT / "build" / "reports" / "pitest" / "mutations.csv"
    if not csv_file.is_file():
        return {"exists": False, "path": "build/reports/pitest/mutations.csv"}

    counts: dict[str, int] = {}
    survived: list[dict[str, Any]] = []
    total = 0
    with csv_file.open("r", encoding="utf-8", errors="replace", newline="") as fh:
        for row in csv.reader(fh):
            if len(row) < 6:
                continue
            total += 1
            status = row[5].strip()
            counts[status] = counts.get(status, 0) + 1
            if status in {"SURVIVED", "NO_COVERAGE"} and len(survived) < max(0, max_survived):
                survived.append(
                    {
                        "file": row[0],
                        "class": row[1],
                        "mutator": row[2].rsplit(".", 1)[-1],
                        "method": row[3],
                        "line": int(row[4]) if row[4].isdigit() else row[4],
                        "status": status,
                    }
                )
    killed = counts.get("KILLED", 0)
    score = round((killed / total) * 100.0, 2) if total > 0 else 0.0
    return {
        "exists": True,
        "ok": True,
        "path": "build/reports/pitest/mutations.csv",
        "total_mutations": total,
        "mutation_score_pct": score,
        "status_counts": counts,
        "survived_sample": survived,
    }


@_s._tool(tags={"gradle", "reports"})
def get_latest_junit_report() -> dict[str, Any]:
    """Summarize JUnit 6 XML reports in build/test-results/test/TEST-*.xml."""
    results_dir = _s.REPO_ROOT / "build" / "test-results" / "test"
    xml_files = sorted(results_dir.glob("TEST-*.xml")) if results_dir.is_dir() else []
    if not xml_files:
        return {"exists": False, "path": "build/test-results/test"}

    total = failed = errors = skipped = 0
    time_secs = 0.0
    failures: list[dict[str, str]] = []
    for xml_path in xml_files:
        try:
            root = ET.parse(xml_path).getroot()
        except ET.ParseError:
            continue
        total += int(root.attrib.get("tests", 0))
        failed += int(root.attrib.get("failures", 0))
        errors += int(root.attrib.get("errors", 0))
        skipped += int(root.attrib.get("skipped", 0))
        time_secs += float(root.attrib.get("time", 0.0))
        for tc in root.findall("testcase"):
            fail_node = tc.find("failure") or tc.find("error")
            if fail_node is not None:
                failures.append(
                    {
                        "classname": tc.attrib.get("classname", ""),
                        "name": tc.attrib.get("name", ""),
                        "message": fail_node.attrib.get("message", "")[:300],
                    }
                )
    return {
        "exists": True,
        "ok": failed == 0 and errors == 0,
        "suites": len(xml_files),
        "total": total,
        "passed": total - failed - errors - skipped,
        "failed": failed,
        "errors": errors,
        "skipped": skipped,
        "time_secs": round(time_secs, 3),
        "failures": failures[:20],
    }


def _to_repo_rel_path(raw_path: str) -> str:
    candidate = raw_path.strip()
    if not candidate:
        return ""
    try:
        return Path(candidate).resolve().relative_to(_s.REPO_ROOT.resolve()).as_posix()
    except (OSError, ValueError):
        return candidate.replace("\\", "/")


def _local_xml_tag(tag: str) -> str:
    return tag.rsplit("}", 1)[-1]


def _parse_pmd_xml_report(rel_path: str, max_items: int) -> dict[str, Any]:
    report_file = _s.REPO_ROOT / rel_path
    if not report_file.is_file():
        return {"exists": False, "path": rel_path}
    try:
        root = ET.parse(report_file).getroot()
    except (ET.ParseError, OSError) as exc:
        return {"exists": True, "ok": False, "path": rel_path, "error": str(exc)}
    violations: list[dict[str, Any]] = []
    by_rule: dict[str, int] = {}
    for file_el in root:
        if _local_xml_tag(file_el.tag) != "file":
            continue
        file_rel = _to_repo_rel_path(file_el.attrib.get("name", ""))
        for viol in file_el:
            if _local_xml_tag(viol.tag) != "violation":
                continue
            rule = viol.attrib.get("rule", "Unknown")
            by_rule[rule] = by_rule.get(rule, 0) + 1
            if len(violations) < max_items:
                line_raw = viol.attrib.get("beginline", "0")
                violations.append(
                    {
                        "file": file_rel,
                        "line": int(line_raw) if line_raw.isdigit() else line_raw,
                        "rule": rule,
                        "priority": int(viol.attrib["priority"]) if viol.attrib.get("priority", "").isdigit() else viol.attrib.get("priority"),
                        "message": " ".join((viol.text or "").split())[:240],
                    }
                )
    total = sum(by_rule.values())
    return {
        "exists": True,
        "ok": total == 0,
        "path": rel_path,
        "violations_count": total,
        "by_rule": dict(sorted(by_rule.items(), key=lambda item: (-item[1], item[0]))),
        "top_violations": violations,
    }


def _parse_cpd_xml_report(rel_path: str, max_items: int) -> dict[str, Any]:
    report_file = _s.REPO_ROOT / rel_path
    if not report_file.is_file():
        return {"exists": False, "path": rel_path}
    try:
        root = ET.parse(report_file).getroot()
    except (ET.ParseError, OSError) as exc:
        return {"exists": True, "ok": False, "path": rel_path, "error": str(exc)}
    dups: list[dict[str, Any]] = []
    for dup_el in root:
        if _local_xml_tag(dup_el.tag) != "duplication":
            continue
        lines_val = int(dup_el.attrib["lines"]) if dup_el.attrib.get("lines", "").isdigit() else 0
        tokens_val = int(dup_el.attrib["tokens"]) if dup_el.attrib.get("tokens", "").isdigit() else 0
        files = [
            {
                "file": _to_repo_rel_path(f_el.attrib.get("path", "")),
                "line": int(f_el.attrib["line"]) if f_el.attrib.get("line", "").isdigit() else f_el.attrib.get("line"),
                "endline": int(f_el.attrib["endline"]) if f_el.attrib.get("endline", "").isdigit() else f_el.attrib.get("endline"),
            }
            for f_el in dup_el
            if _local_xml_tag(f_el.tag) == "file"
        ]
        dups.append({"lines": lines_val, "tokens": tokens_val, "files": files})
    dups.sort(key=lambda item: (-item["tokens"], -item["lines"]))
    return {
        "exists": True,
        "ok": len(dups) == 0,
        "path": rel_path,
        "duplications_count": len(dups),
        "top_duplications": dups[:max_items],
    }


def _parse_rewrite_patch_report(rel_path: str, max_items: int) -> dict[str, Any]:
    patch_file = _s.REPO_ROOT / rel_path
    if not patch_file.is_file():
        return {"exists": False, "path": rel_path}
    try:
        raw = patch_file.read_text(encoding="utf-8", errors="replace")
        size_bytes = patch_file.stat().st_size
    except OSError as exc:
        return {"exists": True, "ok": False, "path": rel_path, "error": str(exc)}
    touched: list[str] = []
    seen: set[str] = set()
    for line in raw.splitlines():
        if line.startswith("+++ "):
            path_part = line[4:].split("\t", 1)[0].strip()
            if path_part.startswith("b/"):
                path_part = path_part[2:]
            if path_part and path_part != "/dev/null" and path_part not in seen:
                seen.add(path_part)
                touched.append(path_part)
    return {
        "exists": True,
        "ok": True,
        "path": rel_path,
        "patch_bytes": size_bytes,
        "files_count": len(touched),
        "files": touched[:max_items],
    }


@_s._tool(tags={"gradle", "diagnostics", "reports"})
def get_latest_quality_report(max_items: int = 20) -> dict[str, Any]:
    """Summarize PMD 7.7 (main/test), CPD 3.0 (check/test/production), and OpenRewrite patch reports."""
    limit = max(0, int(max_items))
    pmd = {
        "main": _parse_pmd_xml_report("build/reports/pmd/main.xml", limit),
        "test": _parse_pmd_xml_report("build/reports/pmd/test.xml", limit),
    }
    cpd = {
        "check": _parse_cpd_xml_report("build/reports/cpd/cpdCheck.xml", limit),
        "test": _parse_cpd_xml_report("build/reports/cpd/cpdTestCheck.xml", limit),
        "production": _parse_cpd_xml_report("build/reports/cpd/cpdProductionCheck.xml", limit),
    }
    rewrite = _parse_rewrite_patch_report("build/reports/rewrite/rewrite.patch", limit)
    any_exists = (
        any(v.get("exists") for v in pmd.values())
        or any(v.get("exists") for v in cpd.values())
        or bool(rewrite.get("exists"))
    )
    if not any_exists:
        return {"exists": False, "pmd": pmd, "cpd": cpd, "rewrite": rewrite}
    test_pmd_ok = bool(pmd["test"].get("ok", True)) if pmd["test"].get("exists") else True
    return {
        "exists": True,
        "ok": test_pmd_ok,
        "pmd": pmd,
        "cpd": cpd,
        "rewrite": rewrite,
    }


def _parse_gametest_timings_text(text: str, log_path: str) -> dict[str, Any]:
    """Parse GameTest batch timestamps and summary from latest.log text."""
    month_map = {
        "jan": 1, "ene": 1,
        "feb": 2,
        "mar": 3,
        "apr": 4, "abr": 4,
        "may": 5,
        "jun": 6,
        "jul": 7,
        "aug": 8, "ago": 8,
        "sep": 9, "set": 9,
        "oct": 10,
        "nov": 11,
        "dec": 12, "dic": 12,
    }

    def _parse_ts(raw: str) -> datetime:
        m_ts = re.fullmatch(r"(\d{2})([A-Za-z]{3})(\d{4}) (\d{2}):(\d{2}):(\d{2})\.(\d{3})", raw)
        if not m_ts:
            return datetime.strptime(raw, "%d%b%Y %H:%M:%S.%f")
        day, mon_s, year, hour, minute, sec, ms = m_ts.groups()
        month = month_map.get(mon_s.lower())
        if month is None:
            return datetime.strptime(raw, "%d%b%Y %H:%M:%S.%f")
        return datetime(int(year), month, int(day), int(hour), int(minute), int(sec), int(ms) * 1000)

    batch_events: list[tuple[datetime, str, int]] = []
    total_tests = 0
    total_seconds: float | None = None
    all_passed = False

    for line in text.splitlines():
        m_batch = re.match(
            r"\[(\d+\w+\d+ \d+:\d+:\d+\.\d+)\].*Running test batch '([^']+)' \((\d+) tests\)",
            line,
        )
        if m_batch:
            batch_events.append((_parse_ts(m_batch.group(1)), m_batch.group(2), int(m_batch.group(3))))
            continue
        m_done = re.match(
            r"\[(\d+\w+\d+ \d+:\d+:\d+\.\d+)\].*=+\s+(\d+)\s+GAME TESTS COMPLETE IN\s+([0-9.]+)\s+s",
            line,
        )
        if m_done:
            total_tests = int(m_done.group(2))
            total_seconds = float(m_done.group(3))
            batch_events.append((_parse_ts(m_done.group(1)), "__END__", 0))
            continue
        if "required tests passed" in line:
            all_passed = True

    batches: list[dict[str, Any]] = []
    for idx in range(len(batch_events) - 1):
        ts_start, batch_name, count = batch_events[idx]
        if batch_name == "__END__":
            continue
        ts_end = batch_events[idx + 1][0]
        secs = max(0.0, (ts_end - ts_start).total_seconds())
        batches.append({
            "batch": batch_name,
            "tests": count,
            "seconds": round(secs, 3),
        })

    batches.sort(key=lambda item: (-item["seconds"], item["batch"]))
    return {
        "exists": True,
        "ok": all_passed and total_tests > 0,
        "log_path": log_path,
        "total_tests": total_tests,
        "total_seconds": total_seconds,
        "batch_count": len(batches),
        "batches": batches,
        "top_slowest": batches[:10],
    }


@_s._tool(tags={"gradle", "diagnostics", "reports"})
def get_latest_gametest_timings(isolated: bool = True) -> dict[str, Any]:
    """Summarize GameTest batch timings from isolated-gametest-server or run/logs/latest.log."""
    rel = (
        "artifacts/diagnostics/isolated-gametest-server/logs/latest.log"
        if isolated
        else "run/logs/latest.log"
    )
    log_file = _s.REPO_ROOT / rel
    if not log_file.is_file():
        return {"exists": False, "ok": False, "log_path": rel}
    return _parse_gametest_timings_text(log_file.read_text(encoding="utf-8", errors="replace"), rel)
