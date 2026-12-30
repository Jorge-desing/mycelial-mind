"""FastMCP CodeMode server for Mycelial Mind (Minecraft 1.21.1 / NeoForge 21.1.267).

Exposes repository discovery, registry inspection, Python asset studios,
Gradle build/GameTest/JMH runners, visual regression checks, diagnostics, and RCON controls
behind FastMCP's CodeMode transform so AI agents can discover tools on demand
and chain multi-step workflows in a single sandboxed Python execution.
Domain tools live under scripts/mcp/tools/{meta,code,studios,gradle_tools,diagnostics,live_game}.py
and are re-exported here for backward-compatible imports and unit test patching.
"""

from __future__ import annotations

import asyncio
import atexit
import contextlib
import functools
import importlib
import inspect
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import tempfile
import time
import uuid
from pathlib import Path
from typing import Any, Callable, Mapping

from fastmcp import FastMCP
from fastmcp.experimental.transforms.code_mode import CodeMode, MontySandboxProvider
from fastmcp.experimental.transforms.code_mode import Search as _CodeModeSearch
from fastmcp.server.context import Context as _MCPContext
from fastmcp.server.transforms.search.base import (
    serialize_tools_for_output_json as _serialize_tools_json,
    serialize_tools_for_output_markdown as _serialize_tools_markdown,
)
from fastmcp.tools.base import Tool as _FastMCPTool

# Ensure `import server` inside tools/* resolves to this module even when launched as __main__.
if __name__ == "__main__":
    sys.modules.setdefault("server", sys.modules[__name__])

REPO_ROOT = Path(__file__).resolve().parents[2]
MCP_DIR = Path(__file__).resolve().parent
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))
if str(MCP_DIR) not in sys.path:
    sys.path.insert(0, str(MCP_DIR))

from codemode_sync import audit_codemode_sync as _audit_codemode_sync  # noqa: E402
from gradle_support import (  # noqa: E402
    _ALLOWED_GRADLE_TASKS,
    _ANIMATION_PAIR_RE,
    _GAMETEST_FILTER_RE,
    _JMH_INCLUDE_RE,
    _OFFLINE_CACHE_MISS_MARKERS,
    _PREFERRED_JAVA_HOMES,
    _TEST_FILTER_RE,
    _TLS_TRUSTSTORE_ERROR_MARKERS,
    _VALID_GRADLE_HOME_MODES,
    _VISUAL_SMOKE_MODE_PROPS,
    _WRAPPER_LOCK_ERROR_MARKERS,
    _GradleLockBusyError,
    _build_gradle_env,
    _build_gradle_task_command,
    _get_gradle_async_lock,
    _get_gradle_lock_status,
    _is_gradle_offline_cache_miss,
    _is_gradle_tls_truststore_error,
    _is_gradle_wrapper_lock_error,
    _is_pid_alive,
    _normalize_gradle_home_mode,
    _sanitize_subprocess_env as _gradle_sanitize_subprocess_env,
    acquire_gradle_lock,
)
from parsers import (  # noqa: E402
    _ENUM_CONST_RE,
    _ERR_LINE_RE,
    _GT_MARKER_RE,
    _IGNORED_JVM_MARKERS,
    _MINECRAFT_JVM_MARKERS,
    _annotate_gradle_result,
    _parse_ai_perf_output,
    _parse_assimilation_status_output,
    _parse_bool_field,
    _parse_colony_status_output,
    _parse_csv_tags,
    _parse_cycle_status_output,
    _parse_epigenetics_status_output,
    _parse_hive_status_output,
    _parse_java_enum_constants,
    _parse_mind_status_output,
    _parse_spark_tps_output,
    _pick_minecraft_jvm_pid,
)
from scripts.clean_diagnostics import cleanup_diagnostics_artifacts  # noqa: E402

JAVA_SRC_ROOT = REPO_ROOT / "src" / "main" / "java" / "com" / "alex" / "mycelialmind"
RESOURCES_ROOT = REPO_ROOT / "src" / "main" / "resources"
GENERATED_ROOT = REPO_ROOT / "src" / "generated" / "resources"
REGISTRY_DIR = JAVA_SRC_ROOT / "registry"

_SKIP_SEARCH_DIRS = frozenset({
    ".git",
    ".gradle",
    ".idea",
    ".mct",
    ".tools",
    ".venv",
    "artifacts",
    "build",
    "gradle-alt",
    "out",
    "run",
})

_TRANS_RE = re.compile(r'Component\.translatable\(\s*"([a-z0-9_.-]+)"')
_GAMETEST_RE = re.compile(r"@GameTest\b(?:\(([^)]*)\))?")
_BATCH_RE = re.compile(r'batch\s*=\s*"([^"]+)"')
_TMPL_RE = re.compile(r'template\s*=\s*"([^"]+)"')
_GAMETEST_METHOD_RE = re.compile(r"(?:public\s+)?(?:static\s+)?void\s+([A-Za-z0-9_]+)\s*\(")
_UNIT_ANN_RE = re.compile(r"^\s*@Test\b")
_UNIT_METHOD_RE = re.compile(r"\bvoid\s+([A-Za-z0-9_]+)\s*\(")
_JMH_ANN_RE = re.compile(r"@Benchmark\b")
_JMH_PARAM_RE = re.compile(
    r"@Param\s*\(\s*\{([^}]*)\}\s*\)\s*(?:private|public|protected)?\s*\w+\s+([A-Za-z0-9_]+)"
)
_JMH_METHOD_RE = re.compile(r"\b(?:public\s+|protected\s+|private\s+)?[A-Za-z0-9_<>\[\], ?]+\s+([A-Za-z0-9_]+)\s*\(")
_REG_ID_RE = re.compile(
    r'(?:\b(?:registerBlock|registerItem|registerComponentType|registerStringComponent|registerColorable|registerEffect|registerStat|registerResistanceAttribute|register|key|triggered)|\.\s*register|DataMapType\.builder\(\s*ResourceLocation\.fromNamespaceAndPath\(\s*MycelialMind\.MODID\s*,)\s*\(?\s*"([a-z0-9_]+)"'
)


def _iter_scandir_files(
    root: Path,
    *,
    skip_dirs: frozenset[str] = frozenset(),
    suffix: str = "",
) -> list[Path]:
    """Walk `root` sorted lexicographically via os.scandir, pruning `skip_dirs` before descent."""
    if not root.is_dir():
        return []
    collected: list[Path] = []

    def _walk(dir_path: Path) -> None:
        try:
            with os.scandir(dir_path) as it:
                entries = sorted(it, key=lambda e: e.name)
        except OSError:
            return
        for entry in entries:
            try:
                if entry.is_dir(follow_symlinks=False):
                    if entry.name not in skip_dirs:
                        _walk(Path(entry.path))
                elif entry.is_file(follow_symlinks=False):
                    if not suffix or entry.name.endswith(suffix):
                        collected.append(Path(entry.path))
            except OSError:
                continue

    _walk(root)
    return collected


def _render_tool_selection(tools: list[Any], detail: str) -> str:
    """Render a tool selection like FastMCP's discovery tools do."""
    if detail == "full":
        return json.dumps(_serialize_tools_json(tools), indent=2)
    if detail == "detailed":
        return _serialize_tools_markdown(tools)
    if not tools:
        return "No tools matched the query."
    return "\n".join(
        f"- {tool.name}: {tool.description}" if getattr(tool, "description", "") else f"- {tool.name}"
        for tool in tools
    )


class _MetaAwareSchemas:
    """Discovery-tool factory: `get_schema` that also resolves CodeMode's own tools."""

    def __init__(
        self,
        meta_provider: Callable[[], list[Any]],
        name: str = "get_schema",
        default_detail: str = "detailed",
    ) -> None:
        self._meta_provider = meta_provider
        self._name = name
        self._default_detail = default_detail

    def __call__(self, get_catalog: Callable[[Any], Any]) -> Any:
        meta_provider = self._meta_provider
        default_detail = self._default_detail

        async def get_schema(
            tools: list[str],
            detail: str = default_detail,
            ctx: _MCPContext = None,  # type: ignore[assignment]
        ) -> str:
            """Get parameter schemas for specific tools, CodeMode meta-tools included."""
            available = list(await get_catalog(ctx)) + list(meta_provider())
            meta_by_name = {t.name: t for t in available}
            matched = []
            not_found = []
            for name in tools:
                if name in meta_by_name:
                    matched.append(meta_by_name[name])
                else:
                    not_found.append(name)
            if not matched and not_found:
                return f"Tools not found: {', '.join(not_found)}"
            rendered = _render_tool_selection(matched, detail)
            if not_found:
                rendered += f"\n\nTools not found: {', '.join(not_found)}"
            return rendered

        return _FastMCPTool.from_function(fn=get_schema, name=self._name)


class MycelialCodeMode(CodeMode):
    """CodeMode whose `get_schema` also knows `search`, `get_schema` and `execute`."""

    def __init__(self, **kwargs: Any) -> None:
        self._meta_tools_cache: list[Any] | None = None
        kwargs.setdefault(
            "discovery_tools",
            [_CodeModeSearch(), _MetaAwareSchemas(lambda: self._meta_tools())],
        )
        super().__init__(**kwargs)

    def _meta_tools(self) -> list[Any]:
        """The exact Tool objects CodeMode publishes, built once on first use."""
        if self._meta_tools_cache is None:
            meta_tools = list(self._build_discovery_tools())
            meta_tools.append(self._get_execute_tool())
            self._meta_tools_cache = meta_tools
        return self._meta_tools_cache


sandbox = MontySandboxProvider(
    limits={
        "max_feed_duration_secs": 600.0,
        "max_memory": 100_000_000,
    }
)

mcp = FastMCP(
    name="MycelialMindDev",
    instructions=(
        "FastMCP CodeMode server for Mycelial Mind (Minecraft 1.21.1 / NeoForge 21.1.267). "
        "Always use `search`/`get_schema` to discover tools on demand and `execute` to run "
        "sandboxed Python scripts calling `await call_tool(name, args)` (all tools return dicts; "
        "use `asyncio.gather(...)` for parallel checks and return a compact summary dict). "
        "Tool domains (see `list_tool_tags()`): "
        "(1) Meta/Observability: get_bridge_health, get_bridge_metrics, get_repo_status, "
        "run_bridge_self_tests, run_preflight_audit, list_tool_tags, clear_bridge_cache, capture_audit_snapshot, diff_audit_snapshots, "
        "get_memory_tail, search_memory; "
        "(2) Code/Registry/Hive AI/Skills: list_mod_sources, search_mod_code, read_mod_file, "
        "get_registered_content, get_hive_ai_overview, get_mixin_overview, list_gametests, list_unit_tests, list_jmh_benchmarks, "
        "list_datapack_content, get_gradle_config, list_skills, get_skill_guide('mycelial-codemode'), "
        "validate_skills, audit_codemode_sync; "
        "(3) Studios & Visual QA: run_model_studio, run_texture_studio, run_art_pipeline, run_particle_studio, run_sound_studio, "
        "inspect_sound_event, audit_sound_masking, run_codex_studio, run_structure_studio, get_uv_manifest, audit_mod_assets, check_visual_regression, "
        "check_structure_visual_regression, get_latest_structure_visual_smoke; "
        "(4) Build/Suites/Quality/Cache/Reports: manage_verify_cache, package_dist, run_gradle_task (incl. check/jar/spotlessApply/spotlessCheck/pmdMain/pmdTest/cpdCheck/cpdTestCheck/cpdProductionCheck/rewriteDryRun/rewriteRun/archTest/jmhClasses/runJmh/runVoxelJmh/runPerfJmh + jmh_include + gradle_home='auto|global|local' + lock, TLS JKS --no-daemon, and offline global cache fallbacks), run_clean_slop_check, run_verify_mod, "
        "get_latest_junit_report, get_latest_pitest_report, get_latest_quality_report, get_latest_gametest_timings, get_latest_worldgen_audit; "
        "(5) Unified Live Game Control (Server + RCON + MC Pilot + JFR): start_smoke_server, "
        "smoke_server_status, stop_smoke_server, start_live_session, stop_live_session, "
        "run_live_scenario (incl. hive_cognitive_and_htn, epigenetics_and_assimilation, expedition_and_anchors), collect_spark_tps, capture_mcpilot_screenshot, get_latest_live_report, "
        "compare_live_reports, get_live_hive_status, get_live_mind_status, get_live_epigenetics_status, get_live_colony_status, run_live_verify_scenario, rcon_command, "
        "run_rcon_batch, run_rcon_verify_suite, prepare_mcpilot_client, mcpilot_command, "
        "stop_mcpilot_client, list_java_processes, run_jfr, summarize_jfr, get_diagnostics_guide, "
        "diagnose_symptom, collect_diagnostic_bundle, read_diagnostic_logs, list_diagnostic_artifacts, cleanup_diagnostics. "
        "Read-only MCP resources: mycelial://bridge/health, mycelial://bridge/tools, mycelial://bridge/tags, "
        "mycelial://repo/status, mycelial://mixins/overview, "
        "mycelial://memory/summary, mycelial://memory/tail, mycelial://skills, mycelial://skills/{skill_name}, "
        "mycelial://skills/{skill_name}/{document*} (document may contain '/'). get_schema resolves the "
        "CodeMode meta-tools (search, get_schema, execute) as well as every bridge tool."
    ),
    transforms=[MycelialCodeMode(sandbox_provider=sandbox)],
)

_CACHE_TTL_SECS = 30.0
_CACHE: dict[str, tuple[float, Any]] = {}
_CACHE_STATS: dict[str, int] = {"hits": 0, "misses": 0, "invalidations": 0}
_HOST_ENV_CACHE: dict[str, Any] | None = None
_SKIP_DIAGNOSTIC_DIRS = frozenset({
    ".git",
    ".gradle",
    ".mixin.out",
    ".tmp",
    "advancements",
    "assets",
    "build",
    "datapacks",
    "downloads",
    "entities",
    "gradle-alt",
    "libraries",
    "mc-pilot-source",
    "observable-5.4.4-vbo-fix-src",
    "playerdata",
    "poi",
    "region",
    "resourcepacks",
    "saves",
    "sbl-pilot",
    "stats",
    "versions",
    "world",
})
_METRICS: dict[str, dict[str, Any]] = {}
_FALLBACK_STATS: dict[str, int] = {
    "gradle_home_lock": 0,
    "gradle_tls_jks": 0,
    "gradle_offline_global": 0,
    "git_env_sanitized": 0,
}
_AUDIT_SNAPSHOTS: dict[str, dict[str, Any]] = {}
_TOOL_TAGS: dict[str, list[str]] = {}
_LIVE_SESSIONS: dict[str, dict[str, Any]] = {}
# Identity of this particular bridge process: several clients (Antigravity, Codex,
# etc.) each spawn their own stdio instance of this server.
_INSTANCE_ID = uuid.uuid4().hex[:8]
_PROCESS_STARTED_EPOCH = time.time()
_SERVER_FILE_PATH = Path(__file__).resolve()
_SERVER_STARTED_MTIME = _SERVER_FILE_PATH.stat().st_mtime
_GRADLE_LOCK_PATH = REPO_ROOT / "artifacts" / "diagnostics" / ".tmp" / "gradle.lock"
_JDK21_TOOL_CACHE: dict[str, Path] = {}


def _cache_get(key: str) -> Any | None:
    entry = _CACHE.get(key)
    if entry is None:
        _CACHE_STATS["misses"] += 1
        return None
    expires_at, val = entry
    if time.monotonic() > expires_at:
        _CACHE.pop(key, None)
        _CACHE_STATS["misses"] += 1
        return None
    _CACHE_STATS["hits"] += 1
    return val


def _cache_set(key: str, value: Any, ttl: float = _CACHE_TTL_SECS) -> Any:
    _CACHE[key] = (time.monotonic() + ttl, value)
    return value


def _invalidate_cache() -> int:
    global _HOST_ENV_CACHE
    count = len(_CACHE)
    _CACHE.clear()
    _HOST_ENV_CACHE = None
    _CACHE_STATS["invalidations"] += 1
    return count


def _record_metric(name: str, ok: bool, duration_ms: float) -> None:
    m = _METRICS.setdefault(
        name,
        {"calls": 0, "errors": 0, "total_ms": 0.0, "max_ms": 0.0, "last_ms": 0.0},
    )
    m["calls"] += 1
    if not ok:
        m["errors"] += 1
    m["total_ms"] += duration_ms
    m["last_ms"] = duration_ms
    if duration_ms > m["max_ms"]:
        m["max_ms"] = duration_ms


def _tool(tags: set[str] | None = None) -> Callable[[Callable[..., Any]], Callable[..., Any]]:
    """Register an MCP tool with semantic tags and automatic latency/error telemetry."""
    tag_set = set(tags or ())

    def decorator(fn: Callable[..., Any]) -> Callable[..., Any]:
        _TOOL_TAGS[fn.__name__] = sorted(tag_set)
        if inspect.iscoroutinefunction(fn):
            @functools.wraps(fn)
            async def async_wrapper(*args: Any, **kwargs: Any) -> Any:
                t0 = time.monotonic()
                ok = True
                try:
                    res = await fn(*args, **kwargs)
                    if isinstance(res, dict) and res.get("ok") is False:
                        ok = False
                    return res
                except Exception:
                    ok = False
                    raise
                finally:
                    _record_metric(fn.__name__, ok, round((time.monotonic() - t0) * 1000.0, 2))

            return mcp.tool(tags=tag_set)(async_wrapper)

        @functools.wraps(fn)
        def sync_wrapper(*args: Any, **kwargs: Any) -> Any:
            t0 = time.monotonic()
            ok = True
            try:
                res = fn(*args, **kwargs)
                if isinstance(res, dict) and res.get("ok") is False:
                    ok = False
                return res
            except Exception:
                ok = False
                raise
            finally:
                _record_metric(fn.__name__, ok, round((time.monotonic() - t0) * 1000.0, 2))

        return mcp.tool(tags=tag_set)(sync_wrapper)

    return decorator


def _find_free_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.bind(("127.0.0.1", 0))
        return int(s.getsockname()[1])


def _cleanup_all_live_sessions() -> None:
    """Best-effort cleanup of bridge-owned smoke server processes and log handles on interpreter exit."""
    for sess in list(_LIVE_SESSIONS.values()):
        proc = sess.get("server_proc")
        if proc is not None and proc.poll() is None:
            _kill_process_tree(proc)
        log_fh = sess.get("log_fh")
        if log_fh is not None:
            try:
                log_fh.close()
            except OSError:
                pass
    _LIVE_SESSIONS.clear()


atexit.register(_cleanup_all_live_sessions)


def _resolve_repo_path(relative_path: str) -> Path:
    """Resolve a path relative to REPO_ROOT and block directory traversal."""
    candidate = (REPO_ROOT / relative_path).resolve()
    if candidate != REPO_ROOT and REPO_ROOT not in candidate.parents:
        raise ValueError(f"Path escapes repository root: {relative_path}")
    return candidate


def _kill_process_tree(proc: subprocess.Popen[bytes]) -> None:
    """Terminate a process and all its Windows child processes cleanly."""
    if os.name == "nt":
        subprocess.run(
            ["taskkill", "/F", "/T", "/PID", str(proc.pid)],
            stdin=subprocess.DEVNULL,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
            creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
        )
    try:
        proc.kill()
    except OSError:
        pass
    try:
        proc.wait(timeout=5)
    except subprocess.TimeoutExpired:
        pass


def _resolve_temp_dir() -> str:
    """Return a writable temporary directory, falling back inside artifacts/diagnostics/.tmp."""
    try:
        candidate = tempfile.gettempdir()
        with tempfile.TemporaryFile(mode="w+b", dir=candidate):
            pass
        return candidate
    except OSError:
        fallback = REPO_ROOT / "artifacts" / "diagnostics" / ".tmp"
        fallback.mkdir(parents=True, exist_ok=True)
        return str(fallback)


def _sanitize_subprocess_env(base_env: Mapping[str, str]) -> tuple[dict[str, str], bool]:
    """Delegate broken GIT_CONFIG_* env tuple cleanup to gradle_support."""
    return _gradle_sanitize_subprocess_env(base_env)


def _run_subprocess(
    cmd: list[str],
    *,
    env: dict[str, str] | None = None,
    timeout_secs: float = 300,
    tail_lines: int = 80,
) -> dict[str, Any]:
    """Execute a command in REPO_ROOT and return a compact structured summary.

    Uses temporary files instead of OS pipes so background grandchildren such as
    the Gradle Daemon cannot hold stdout/stderr handles open after exit, and
    detaches stdin from the MCP stdio transport.
    """
    start = time.monotonic()
    tmp_dir = _resolve_temp_dir()
    base_env = env if env is not None else os.environ
    sanitized_env, env_sanitized = _sanitize_subprocess_env(base_env)
    if env_sanitized:
        _FALLBACK_STATS["git_env_sanitized"] += 1
    fallback_tmp = str(REPO_ROOT / "artifacts" / "diagnostics" / ".tmp")
    needs_tmp_override = (
        tmp_dir == fallback_tmp
        or not os.path.isdir(base_env.get("TEMP", ""))
        or not os.path.isdir(base_env.get("TMP", ""))
    )
    # Pass the sanitized mapping explicitly. On Windows an empty value can be
    # present in os.environ while absent from the inherited process environment.
    child_env = dict(sanitized_env)
    if needs_tmp_override:
        child_env["TEMP"] = tmp_dir
        child_env["TMP"] = tmp_dir
    with (
        tempfile.TemporaryFile(mode="w+b", dir=tmp_dir) as out_f,
        tempfile.TemporaryFile(mode="w+b", dir=tmp_dir) as err_f,
    ):
        proc = subprocess.Popen(
            cmd,
            cwd=str(REPO_ROOT),
            env=child_env,
            stdin=subprocess.DEVNULL,
            stdout=out_f,
            stderr=err_f,
            creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
        )
        try:
            returncode = proc.wait(timeout=timeout_secs)
            timed_out = False
        except subprocess.TimeoutExpired:
            _kill_process_tree(proc)
            returncode = -1
            timed_out = True

        elapsed = round(time.monotonic() - start, 2)
        out_f.seek(0)
        err_f.seek(0)
        out_text = out_f.read().decode("utf-8", errors="replace")
        err_text = err_f.read().decode("utf-8", errors="replace")

    stdout_lines = out_text.splitlines()
    stderr_lines = err_text.splitlines()
    if timed_out:
        return {
            "ok": False,
            "exit_code": -1,
            "timed_out": True,
            "duration_secs": elapsed,
            "error": f"Command timed out after {timeout_secs}s",
            "stdout_tail": "\n".join(stdout_lines[-tail_lines:]),
            "stderr_tail": "\n".join(stderr_lines[-tail_lines:]),
        }

    return {
        "ok": returncode == 0,
        "exit_code": returncode,
        "timed_out": False,
        "duration_secs": elapsed,
        "stdout_tail": "\n".join(stdout_lines[-tail_lines:]),
        "stderr_tail": "\n".join(stderr_lines[-tail_lines:]),
    }


async def _run_subprocess_async(
    cmd: list[str],
    *,
    env: dict[str, str] | None = None,
    timeout_secs: float = 300,
    tail_lines: int = 80,
) -> dict[str, Any]:
    """Run _run_subprocess on a worker thread so the MCP event loop stays responsive."""
    return await asyncio.to_thread(
        _run_subprocess,
        cmd,
        env=env,
        timeout_secs=timeout_secs,
        tail_lines=tail_lines,
    )


@contextlib.asynccontextmanager
async def _acquire_gradle_lock(operation: str, wait_secs: float = 30.0):
    async with acquire_gradle_lock(
        operation,
        lock_path=_GRADLE_LOCK_PATH,
        instance_id=_INSTANCE_ID,
        wait_secs=wait_secs,
        is_pid_alive_fn=_is_pid_alive,
    ):
        yield


async def _run_ps1_async(
    script_rel_path: str,
    ps_args: list[str] | None = None,
    *,
    mct_home: str = "",
    timeout_secs: int = 120,
    tail_lines: int = 100,
) -> dict[str, Any]:
    """Run a repository PowerShell script asynchronously with JDK 21 env and optional MCT_HOME."""
    _resolve_repo_path(script_rel_path)
    env = _build_gradle_env(REPO_ROOT)
    if mct_home:
        env["MCT_HOME"] = (
            str(_resolve_repo_path(mct_home)) if not Path(mct_home).is_absolute() else mct_home
        )
    cmd = [
        "powershell.exe",
        "-NoProfile",
        "-ExecutionPolicy",
        "Bypass",
        "-File",
        script_rel_path,
        *(ps_args or []),
    ]
    return await _run_subprocess_async(cmd, env=env, timeout_secs=timeout_secs, tail_lines=tail_lines)


def _find_jdk21_tool(exe_name: str) -> Path:
    """Locate a JDK 21 binary such as jcmd.exe or jfr.exe, caching resolved paths."""
    cached = _JDK21_TOOL_CACHE.get(exe_name)
    if cached is not None and cached.is_file():
        return cached
    candidates = list(_PREFERRED_JAVA_HOMES)
    env_java_home = os.environ.get("JAVA_HOME")
    if env_java_home:
        candidates.append(Path(env_java_home))
    for java_home in candidates:
        candidate = java_home / "bin" / exe_name
        if candidate.is_file():
            _JDK21_TOOL_CACHE[exe_name] = candidate
            return candidate
    on_path = shutil.which(exe_name)
    if on_path:
        resolved = Path(on_path)
        _JDK21_TOOL_CACHE[exe_name] = resolved
        return resolved
    raise FileNotFoundError(f"JDK 21 tool '{exe_name}' not found under {candidates}")


def _get_host_env_snapshot() -> dict[str, Any]:
    """Resolve static host environment details (JAVA_HOME, jcmd, temp_dir) once until cache invalidation."""
    global _HOST_ENV_CACHE
    if _HOST_ENV_CACHE is not None:
        return _HOST_ENV_CACHE
    env = _build_gradle_env(REPO_ROOT)
    try:
        jcmd_path = str(_find_jdk21_tool("jcmd.exe"))
    except FileNotFoundError:
        jcmd_path = ""
    _HOST_ENV_CACHE = {
        "java_home_detected": env.get("JAVA_HOME", ""),
        "jcmd_available": bool(jcmd_path),
        "temp_dir": _resolve_temp_dir(),
    }
    return _HOST_ENV_CACHE


# --- Register and re-export modular domain tools ---------------------------
from tools import (  # noqa: E402
    blockbench as _tools_blockbench,
    code as _tools_code,
    diagnostics as _tools_diagnostics,
    gradle_tools as _tools_gradle,
    live_sessions as _tools_live_sessions,
    mcpilot as _tools_mcpilot,
    meta as _tools_meta,
    rcon as _tools_rcon,
    studios as _tools_studios,
)

for _domain_mod in (
    _tools_meta,
    _tools_code,
    _tools_studios,
    _tools_blockbench,
    _tools_gradle,
    _tools_diagnostics,
    _tools_rcon,
    _tools_mcpilot,
    _tools_live_sessions,
):
    for _export_name in getattr(_domain_mod, "__all__", ()):
        globals()[_export_name] = getattr(_domain_mod, _export_name)

_BRIDGE_FILE_MTIMES: dict[Path, float] = {}
for _watched_file in (
    MCP_DIR / "server.py",
    MCP_DIR / "parsers.py",
    MCP_DIR / "gradle_support.py",
    MCP_DIR / "codemode_sync.py",
    *sorted((MCP_DIR / "tools").glob("*.py")),
):
    if _watched_file.is_file():
        _BRIDGE_FILE_MTIMES[_watched_file.resolve()] = _watched_file.stat().st_mtime


# --- Read-only MCP resources ----------------------------------------------
@mcp.resource(
    "mycelial://bridge/health",
    name="bridge_health",
    description="Runtime health of this bridge process (FastMCP/Python/JDK, tool count, instance identity).",
    mime_type="application/json",
)
def resource_bridge_health() -> str:
    return json.dumps(get_bridge_health(), indent=2, ensure_ascii=False)


@mcp.resource(
    "mycelial://bridge/tools",
    name="bridge_tools",
    description="Every bridge tool with its semantic tags (use get_schema for parameters).",
    mime_type="application/json",
)
def resource_bridge_tools() -> str:
    return json.dumps(
        {
            "count": len(_TOOL_TAGS),
            "tools": [
                {"name": name, "tags": tags}
                for name, tags in sorted(_TOOL_TAGS.items())
            ],
        },
        indent=2,
        ensure_ascii=False,
    )


@mcp.resource(
    "mycelial://bridge/tags",
    name="bridge_tags",
    description="Semantic tag groups and the tools registered under each tag.",
    mime_type="application/json",
)
def resource_bridge_tags() -> str:
    return json.dumps(list_tool_tags(), indent=2, ensure_ascii=False)


@mcp.resource(
    "mycelial://repo/status",
    name="repo_status",
    description="Read-only Git branch, HEAD SHA, ahead/behind, and dirty files summary.",
    mime_type="application/json",
)
async def resource_repo_status() -> str:
    return json.dumps(await get_repo_status(include_worktrees=False), indent=2, ensure_ascii=False)


@mcp.resource(
    "mycelial://mixins/overview",
    name="mixins_overview",
    description="Audit of mycelialmind.mixins.json parity, annotation counts, and neoforge.mods.toml.",
    mime_type="application/json",
)
def resource_mixins_overview() -> str:
    return json.dumps(get_mixin_overview(), indent=2, ensure_ascii=False)


@mcp.resource(
    "mycelial://memory/summary",
    name="memory_summary",
    description="Active project snapshot and permanent invariants extracted from MEMORY.md.",
    mime_type="text/markdown",
)
def resource_memory_summary() -> str:
    tail = get_memory_tail(lines=1, include_summary=True)
    header = (
        f"<!-- MEMORY.md summary: {tail.get('total_lines', 0)} lines, "
        f"{tail.get('size_bytes', 0)} bytes, {tail.get('entry_count', 0)} entries, "
        f"needs_compaction={tail.get('needs_compaction', False)} -->\n\n"
    )
    return header + str(tail.get("summary", ""))


@mcp.resource(
    "mycelial://memory/tail",
    name="memory_tail",
    description="Last 60 lines of MEMORY.md: recent project sessions and active status metadata.",
    mime_type="text/markdown",
)
def resource_memory_tail() -> str:
    tail = get_memory_tail(lines=60)
    header = (
        f"<!-- MEMORY.md: {tail.get('total_lines', 0)} lines, "
        f"{tail.get('size_bytes', 0)} bytes, {tail.get('entry_count', 0)} entries, "
        f"needs_compaction={tail.get('needs_compaction', False)} -->\n\n"
    )
    return header + str(tail.get("content", ""))


@mcp.resource(
    "mycelial://skills",
    name="skills_index",
    description="Workspace Open Agent Skills and their reference documents.",
    mime_type="application/json",
)
def resource_skills_index() -> str:
    return json.dumps(list_skills(), indent=2, ensure_ascii=False)


@mcp.resource(
    "mycelial://skills/{skill_name}",
    name="skill_guide",
    description="A workspace skill's SKILL.md (for example mycelial-codemode).",
    mime_type="text/markdown",
)
def resource_skill_guide(skill_name: str) -> str:
    guide = get_skill_guide(skill_name=skill_name)
    if not guide.get("ok"):
        return f"# {skill_name}\n\n{guide.get('error', 'Skill document not found')}\n"
    return str(guide.get("content", ""))


@mcp.resource(
    "mycelial://skills/{skill_name}/{document*}",
    name="skill_reference",
    description="A reference document inside a skill (for example references/test-matrix.md).",
    mime_type="text/markdown",
)
def resource_skill_reference(skill_name: str, document: str) -> str:
    guide = get_skill_guide(skill_name=skill_name, doc=document)
    if not guide.get("ok"):
        return f"# {skill_name}/{document}\n\n{guide.get('error', 'Skill document not found')}\n"
    return str(guide.get("content", ""))


if __name__ == "__main__":
    mcp.run()
