"""Gradle build/test runners, cache/dist packaging, and build report MCP tools."""

from __future__ import annotations

import csv
import json
import os
import re
import xml.etree.ElementTree as ET
from datetime import datetime
from typing import Any, Callable

import server as _s

__all__ = [
    "_parse_gametest_timings_text",
    "_run_gradle_with_fallbacks",
    "run_gradle_task",
    "run_verify_mod",
    "manage_verify_cache",
    "package_dist",
    "get_latest_pitest_report",
    "get_latest_junit_report",
    "get_latest_gametest_timings",
]


async def _run_gradle_with_fallbacks(
    operation: str,
    cmd: list[str],
    *,
    timeout_secs: int,
    tail_lines: int,
    lock_wait_secs: float,
    build_retry_cmd: Callable[[bool, bool], list[str]] | None = None,
) -> dict[str, Any]:
    """Run a Gradle or Verify-Mod command under the inter-process lock with lock/TLS JKS fallback."""
    env_gradle_home = os.environ.get("GRADLE_USER_HOME", "").rstrip("\\/")
    using_local_home = env_gradle_home.endswith(".gradle-user-home")
    fallback_applied = False
    tls_fallback_applied = False
    used_gradle_home = env_gradle_home or None
    local_gradle_home = _s.REPO_ROOT / ".gradle-user-home"

    try:
        async with _s._acquire_gradle_lock(operation, wait_secs=lock_wait_secs):
            res = await _s._run_subprocess_async(
                cmd,
                env=_s._build_gradle_env(_s.REPO_ROOT),
                timeout_secs=timeout_secs,
                tail_lines=tail_lines,
            )
            hit_lock = (
                not res.get("ok")
                and not using_local_home
                and local_gradle_home.is_dir()
                and _s._is_gradle_wrapper_lock_error(res)
            )
            hit_tls = not res.get("ok") and _s._is_gradle_tls_truststore_error(res)
            if hit_lock or hit_tls:
                retry_cmd = build_retry_cmd(hit_lock, hit_tls) if build_retry_cmd is not None else cmd
                fallback_env = _s._build_gradle_env(
                    _s.REPO_ROOT,
                    force_local_home=(using_local_home or hit_lock),
                    avoid_windows_root_tls=hit_tls,
                )
                res = await _s._run_subprocess_async(
                    retry_cmd,
                    env=fallback_env,
                    timeout_secs=timeout_secs,
                    tail_lines=tail_lines,
                )
                fallback_applied = hit_lock
                tls_fallback_applied = hit_tls
                if hit_lock:
                    _s._FALLBACK_STATS["gradle_home_lock"] += 1
                if hit_tls:
                    _s._FALLBACK_STATS["gradle_tls_jks"] += 1
                used_gradle_home = fallback_env.get("GRADLE_USER_HOME") or used_gradle_home
    except _s._GradleLockBusyError as exc:
        return {"ok": False, "stage": "gradle_lock", "error": str(exc), "lock_owner": exc.owner}

    _s._invalidate_cache()
    annotated = _s._annotate_gradle_result(res)
    annotated["gradle_home_fallback"] = fallback_applied
    annotated["gradle_tls_fallback"] = tls_fallback_applied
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
) -> dict[str, Any]:
    """Run allowlisted Gradle tasks; publishMods is restricted to a forced local dry-run.

    Uses JDK 21 and Windows root truststore automatically. Supports jmhClasses, runJmh,
    and runVoxelJmh alongside build/test/smoke tasks. Defaults to max_workers=2, auto-enables
    --offline when GRADLE_USER_HOME uses .gradle-user-home, and retries automatically with
    REPO_ROOT/.gradle-user-home + --offline on global wrapper lock errors (zip.lck /
    AccessDeniedException). Pass isolated_gametests=True and optional gametest_filter='homeostasis'
    with runGameTestServer, test_filter='OpenAlEfxLoopbackTest' with 'test', visual_smoke_mode in
    {'default','dialect','relic','particle','expedition'} with 'runVisualSmoke', or
    animation_pair='brute_warden' with 'runAnimationVisualSmoke'. Serialized via Gradle lock.
    """
    env_gradle_home = os.environ.get("GRADLE_USER_HOME", "").rstrip("\\/")
    using_local_home = env_gradle_home.endswith(".gradle-user-home")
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
    )

    def _retry_cmd(hit_lock: bool, hit_tls: bool) -> list[str]:
        fallback_offline = use_offline or (hit_lock and "--refresh-dependencies" not in tasks)
        retry_tasks = list(tasks)
        if hit_tls and "-Djavax.net.ssl.trustStoreType=JKS" not in retry_tasks:
            retry_tasks.append("-Djavax.net.ssl.trustStoreType=JKS")
        return _s._build_gradle_task_command(
            retry_tasks,
            max_workers,
            no_daemon,
            fallback_offline,
            isolated_gametests=isolated_gametests,
            test_filter=test_filter,
            gametest_filter=gametest_filter,
            visual_smoke_mode=visual_smoke_mode,
            animation_pair=animation_pair,
        )

    return await _run_gradle_with_fallbacks(
        f"run_gradle_task:{','.join(tasks)}",
        cmd,
        timeout_secs=timeout_secs,
        tail_lines=60,
        lock_wait_secs=lock_wait_secs,
        build_retry_cmd=_retry_cmd,
    )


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
