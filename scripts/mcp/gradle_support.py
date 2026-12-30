"""Gradle command builders, wrapper-lock fallback, and inter-process lock helpers."""

from __future__ import annotations

import asyncio
import contextlib
import json
import os
import re
import time
from pathlib import Path
from typing import Any, Callable, Mapping

_PREFERRED_JAVA_HOMES = (
    Path(r"C:\Program Files\Java\jdk-21"),
    Path(r"C:\Program Files\Java\graalvm-jdk-21.0.7+8.1"),
)

_ALLOWED_GRADLE_TASKS = {
    "archTest",
    "build",
    "check",
    "clean",
    "classes",
    "compileJava",
    "cpdCheck",
    "cpdProductionCheck",
    "cpdTestCheck",
    "jar",
    "jmhClasses",
    "pitest",
    "pmdMain",
    "pmdTest",
    "publishMods",
    "rewriteDryRun",
    "rewriteRun",
    "runData",
    "runGameTestServer",
    "runHiveLifecycleSmoke",
    "runJmh",
    "runPerfJmh",
    "runVisualSmoke",
    "runAnimationVisualSmoke",
    "runStructureVisualSmoke",
    "runVoxelJmh",
    "spotlessApply",
    "spotlessCheck",
    "stageMcPilotDependency",
    "test",
    "testClasses",
}

_VISUAL_SMOKE_MODE_PROPS: dict[str, str] = {
    "dialect": "-PdialectVisualSmoke=true",
    "relic": "-PrelicVisualSmoke=true",
    "weapon": "-PweaponVisualSmoke=true",
    "particle": "-PparticleVisualSmoke=true",
    "expedition": "-PexpeditionVisualSmoke=true",
    "campaign_persistence": "-PcampaignPersistenceSmoke=true",
    "campaign_route": "-PcampaignRouteSmoke=true",
    "campaign_scanner": "-PcampaignScannerSmoke=true",
    "campaign_boss_shield": "-PcampaignBossShieldSmoke=true",
}
_VALID_GRADLE_HOME_MODES = frozenset({"auto", "global", "local"})
_TEST_FILTER_RE = re.compile(r"^[A-Za-z0-9_.*$]+$")
_GAMETEST_FILTER_RE = re.compile(r"^[A-Za-z0-9_,.*:-]+$")
_ANIMATION_PAIR_RE = re.compile(r"^[A-Za-z0-9_]+$")
_JMH_INCLUDE_RE = re.compile(r"^[A-Za-z0-9_.*$|()\\-]+$")

_WRAPPER_LOCK_ERROR_MARKERS = (
    "zip.lck",
    "accessdeniedexception",
    "acceso denegado",
    "could not create parent directory for lock file",
    "timeout waiting to lock",
)
_TLS_TRUSTSTORE_ERROR_MARKERS = (
    "keymanagementexception",
    "unable to load windows-root",
    "windowstruststore",
    "windows-root not found",
    "sun.security.mscapi",
    "pkix path building failed",
    "keystoreexception",
    "trustanchors parameter must be non-empty",
    "invalidalgorithmparameterexception",
    "unable to find valid certification path",
)
_OFFLINE_CACHE_MISS_MARKERS = (
    "no cached version of",
    "available for offline mode",
    "not cached for offline",
    "was not found in any of the following sources",
    "could not resolve plugin artifact",
)

_GRADLE_LOOP_LOCKS: dict[int, asyncio.Lock] = {}


class _GradleLockBusyError(RuntimeError):
    def __init__(self, owner: dict[str, Any]):
        self.owner = owner
        super().__init__(
            f"Gradle lock is held by pid={owner.get('pid')} operation={owner.get('operation')}"
        )


def _is_pid_alive(pid: int) -> bool:
    """Check whether a local OS process PID is still running."""
    if pid <= 0:
        return False
    if os.name == "nt":
        try:
            import ctypes

            k32 = ctypes.windll.kernel32
            handle = k32.OpenProcess(0x1000, False, int(pid))
            if not handle:
                return False
            try:
                exit_code = ctypes.c_uint()
                if not k32.GetExitCodeProcess(handle, ctypes.byref(exit_code)):
                    return False
                return exit_code.value == 259  # STILL_ACTIVE
            finally:
                k32.CloseHandle(handle)
        except (ImportError, OSError, AttributeError):
            pass
    try:
        os.kill(int(pid), 0)
        return True
    except PermissionError:
        return True
    except (ProcessLookupError, OSError, SystemError):
        return False


def _get_gradle_async_lock() -> asyncio.Lock:
    loop = asyncio.get_running_loop()
    loop_id = id(loop)
    lock = _GRADLE_LOOP_LOCKS.get(loop_id)
    if lock is None:
        lock = asyncio.Lock()
        _GRADLE_LOOP_LOCKS[loop_id] = lock
    return lock


def _get_gradle_lock_status(
    lock_path: Path,
    *,
    is_pid_alive_fn: Callable[[int], bool] = _is_pid_alive,
) -> dict[str, Any]:
    """Inspect inter-process Gradle lockfile state without mutating it."""
    if not lock_path.is_file():
        return {"active": False, "stale": False, "path": "artifacts/diagnostics/.tmp/gradle.lock"}
    try:
        owner = json.loads(lock_path.read_text(encoding="utf-8"))
        if not isinstance(owner, dict):
            owner = {}
    except (OSError, json.JSONDecodeError):
        owner = {}
    owner_pid = owner.get("pid")
    alive = is_pid_alive_fn(owner_pid) if isinstance(owner_pid, int) else False
    return {
        "active": alive,
        "stale": not alive,
        "path": "artifacts/diagnostics/.tmp/gradle.lock",
        "owner": owner,
    }


def _sanitize_subprocess_env(base_env: Mapping[str, str]) -> tuple[dict[str, str], bool]:
    """Strip broken GIT_CONFIG_* tuples (e.g., Windows dropping empty GIT_CONFIG_VALUE_<i>)."""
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


def _normalize_gradle_home_mode(gradle_home: str) -> str:
    """Validate and normalize gradle_home mode ('auto', 'global', or 'local')."""
    mode = (gradle_home or "auto").strip().lower()
    if mode not in _VALID_GRADLE_HOME_MODES:
        raise ValueError(
            f"Invalid gradle_home '{gradle_home}'. Expected one of: {sorted(_VALID_GRADLE_HOME_MODES)}"
        )
    return mode


def _build_gradle_env(
    repo_root: Path | None = None,
    *,
    force_local_home: bool = False,
    force_global_home: bool = False,
    avoid_windows_root_tls: bool = False,
) -> dict[str, str]:
    """Build subprocess environment matching Verify-Mod.ps1 (JDK 21 + Windows truststore or JKS fallback)."""
    env = os.environ.copy()
    for java_home in _PREFERRED_JAVA_HOMES:
        if java_home.is_dir():
            env["JAVA_HOME"] = str(java_home)
            break
    if avoid_windows_root_tls:
        cleaned_opts = re.sub(r"-Djavax\.net\.ssl\.trustStoreType=\S+", "", env.get("GRADLE_OPTS", "")).strip()
        env["GRADLE_OPTS"] = f"{cleaned_opts} -Djavax.net.ssl.trustStoreType=JKS".strip()
    else:
        env.setdefault("GRADLE_OPTS", "-Djavax.net.ssl.trustStoreType=WINDOWS-ROOT")
    if force_global_home:
        cur_home = env.get("GRADLE_USER_HOME", "").rstrip("\\/")
        if cur_home.endswith(".gradle-user-home"):
            env.pop("GRADLE_USER_HOME", None)
    elif force_local_home and repo_root is not None:
        local_home = repo_root / ".gradle-user-home"
        if local_home.is_dir():
            env["GRADLE_USER_HOME"] = str(local_home)
    return env


def _is_gradle_wrapper_lock_error(result: dict[str, Any]) -> bool:
    """Return True if a failed Gradle run hit a global Gradle wrapper/cache lock error."""
    if result.get("ok"):
        return False
    combined = f"{result.get('error', '')}\n{result.get('stdout_tail', '')}\n{result.get('stderr_tail', '')}".lower()
    return any(marker in combined for marker in _WRAPPER_LOCK_ERROR_MARKERS)


def _is_gradle_tls_truststore_error(result: dict[str, Any]) -> bool:
    """Return True if a failed Gradle run hit a WINDOWS-ROOT Java TLS truststore failure."""
    if result.get("ok"):
        return False
    combined = f"{result.get('error', '')}\n{result.get('stdout_tail', '')}\n{result.get('stderr_tail', '')}".lower()
    if any(marker in combined for marker in _TLS_TRUSTSTORE_ERROR_MARKERS):
        return True
    return "windows-root" in combined and any(tok in combined for tok in ("truststore", "keystore", "ssl", "exception"))


def _is_gradle_offline_cache_miss(result: dict[str, Any]) -> bool:
    """Return True if a failed Gradle run missed an artifact/plugin in offline cache."""
    if result.get("ok"):
        return False
    combined = f"{result.get('error', '')}\n{result.get('stdout_tail', '')}\n{result.get('stderr_tail', '')}".lower()
    if any(marker in combined for marker in _OFFLINE_CACHE_MISS_MARKERS):
        return True
    return "could not resolve" in combined and "offline" in combined


@contextlib.asynccontextmanager
async def acquire_gradle_lock(
    operation: str,
    *,
    lock_path: Path,
    instance_id: str,
    wait_secs: float = 30.0,
    is_pid_alive_fn: Callable[[int], bool] = _is_pid_alive,
):
    """Serialize Gradle/Verify-Mod runs in-process and across MCP client PIDs."""
    async_lock = _get_gradle_async_lock()
    async with async_lock:
        lock_path.parent.mkdir(parents=True, exist_ok=True)
        deadline = time.monotonic() + max(0.0, float(wait_secs))
        payload = json.dumps(
            {
                "pid": os.getpid(),
                "instance_id": instance_id,
                "operation": operation,
                "started_utc": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
            }
        ).encode("utf-8")
        while True:
            try:
                fd = os.open(str(lock_path), os.O_CREAT | os.O_EXCL | os.O_WRONLY)
                try:
                    os.write(fd, payload)
                finally:
                    os.close(fd)
                break
            except FileExistsError:
                owner: dict[str, Any] = {}
                try:
                    owner = json.loads(lock_path.read_text(encoding="utf-8"))
                except (OSError, json.JSONDecodeError):
                    owner = {}
                owner_pid = owner.get("pid")
                if isinstance(owner_pid, int) and owner_pid != os.getpid() and not is_pid_alive_fn(owner_pid):
                    try:
                        lock_path.unlink()
                    except OSError:
                        pass
                    continue
                if time.monotonic() >= deadline:
                    raise _GradleLockBusyError(owner)
                await asyncio.sleep(min(0.5, max(0.02, deadline - time.monotonic())))
        try:
            yield
        finally:
            try:
                current = json.loads(lock_path.read_text(encoding="utf-8"))
                if current.get("pid") == os.getpid() and current.get("instance_id") == instance_id:
                    lock_path.unlink(missing_ok=True)
            except (OSError, json.JSONDecodeError):
                pass


def _build_gradle_task_command(
    tasks: list[str],
    max_workers: int,
    no_daemon: bool,
    use_offline: bool,
    isolated_gametests: bool = False,
    test_filter: str = "",
    gametest_filter: str = "",
    visual_smoke_mode: str = "",
    animation_pair: str = "",
    jmh_include: str = "",
) -> list[str]:
    """Build a safe Gradle command; CodeMode can only run publishMods in dry-run mode."""
    publish_dry_run = "publishMods" in tasks
    if publish_dry_run:
        safe_publish_args = {"publishMods", "--offline", "--refresh-dependencies"}
        unsafe_publish_args = [t for t in tasks if t not in safe_publish_args]
        if unsafe_publish_args:
            raise ValueError(
                "publishMods is available through CodeMode only as a forced dry-run; "
                f"remove project/system properties and unsupported flags: {unsafe_publish_args}"
            )
        if (
            test_filter
            or gametest_filter
            or animation_pair
            or jmh_include
            or (visual_smoke_mode and visual_smoke_mode.strip().lower() not in {"", "default"})
        ):
            raise ValueError(
                "test_filter, gametest_filter, visual_smoke_mode, animation_pair, and jmh_include cannot be combined with publishMods"
            )

    for t in tasks:
        if t not in _ALLOWED_GRADLE_TASKS and not t.startswith(("--", "-P", "-D")):
            raise ValueError(f"Task '{t}' is not in allowed Gradle tasks: {sorted(_ALLOWED_GRADLE_TASKS)}")

    cmd = ["cmd.exe", "/c", "gradlew.bat", *tasks]
    cleaned_filter = test_filter.strip()
    if cleaned_filter:
        if "test" not in tasks:
            raise ValueError("test_filter requires 'test' in tasks")
        if not _TEST_FILTER_RE.fullmatch(cleaned_filter):
            raise ValueError(f"Invalid test_filter '{cleaned_filter}': allowed characters [A-Za-z0-9_.*$]")
        test_idx = cmd.index("test")
        cmd[test_idx + 1 : test_idx + 1] = ["--tests", cleaned_filter]

    cleaned_gt_filter = gametest_filter.strip()
    if cleaned_gt_filter:
        if "runGameTestServer" not in tasks:
            raise ValueError("gametest_filter requires 'runGameTestServer' in tasks")
        if not _GAMETEST_FILTER_RE.fullmatch(cleaned_gt_filter):
            raise ValueError(
                f"Invalid gametest_filter '{cleaned_gt_filter}': allowed characters [A-Za-z0-9_,.*:-]"
            )
        if not any(t == "-PgameTestFilter" or t.startswith("-PgameTestFilter=") for t in tasks):
            cmd.append(f"-PgameTestFilter={cleaned_gt_filter}")

    mode_key = visual_smoke_mode.strip().lower()
    if mode_key and mode_key != "default":
        if "runVisualSmoke" not in tasks:
            raise ValueError("visual_smoke_mode requires 'runVisualSmoke' in tasks")
        if mode_key not in _VISUAL_SMOKE_MODE_PROPS:
            raise ValueError(
                f"Invalid visual_smoke_mode '{visual_smoke_mode}'. Expected 'default' or one of: {sorted(_VISUAL_SMOKE_MODE_PROPS)}"
            )
        mode_prop = _VISUAL_SMOKE_MODE_PROPS[mode_key]
        if mode_prop not in tasks:
            cmd.append(mode_prop)

    cleaned_pair = animation_pair.strip()
    if cleaned_pair:
        if "runAnimationVisualSmoke" not in tasks:
            raise ValueError("animation_pair requires 'runAnimationVisualSmoke' in tasks")
        if not _ANIMATION_PAIR_RE.fullmatch(cleaned_pair):
            raise ValueError(f"Invalid animation_pair '{cleaned_pair}': allowed characters [A-Za-z0-9_]")
        if not any(t == "-PanimationPair" or t.startswith("-PanimationPair=") for t in tasks):
            cmd.append(f"-PanimationPair={cleaned_pair}")

    cleaned_jmh = jmh_include.strip()
    if cleaned_jmh:
        if not any(t in tasks for t in ("runJmh", "runVoxelJmh", "runPerfJmh")):
            raise ValueError("jmh_include requires 'runJmh', 'runVoxelJmh', or 'runPerfJmh' in tasks")
        if not _JMH_INCLUDE_RE.fullmatch(cleaned_jmh):
            raise ValueError(f"Invalid jmh_include '{cleaned_jmh}': contains unsupported characters")
        if not any(t == "-PjmhInclude" or t.startswith("-PjmhInclude=") for t in tasks):
            cmd.append(f"-PjmhInclude={cleaned_jmh}")

    if isolated_gametests and "runGameTestServer" in tasks and not publish_dry_run and "-PisolatedGameTests=true" not in tasks:
        cmd.append("-PisolatedGameTests=true")
    if publish_dry_run:
        # Never allow the MCP route to publish remotely, even if user Gradle properties differ.
        cmd.append("-PpublishDryRun=true")
    if ("rewriteDryRun" in tasks or "rewriteRun" in tasks) and "--no-configuration-cache" not in tasks:
        cmd.append("--no-configuration-cache")
    cmd.append(f"--max-workers={max_workers}")
    if no_daemon:
        cmd.append("--no-daemon")
    if use_offline and "--offline" not in tasks:
        cmd.append("--offline")
    return cmd
