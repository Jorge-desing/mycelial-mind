"""Diagnostics triage, JFR profiling, log reading, worldgen report, and artifact cleanup MCP tools."""

from __future__ import annotations

import fnmatch
import heapq
import json
import os
import re
import unicodedata
from typing import Any

import server as _s

__all__ = [
    "_DIAGNOSTIC_SYMPTOM_MATRIX",
    "_normalize_diag_text",
    "_collect_report_status_summary",
    "_resolve_symptom_key",
    "cleanup_diagnostics",
    "get_diagnostics_guide",
    "diagnose_symptom",
    "collect_diagnostic_bundle",
    "list_diagnostic_artifacts",
    "read_diagnostic_logs",
    "list_java_processes",
    "run_jfr",
    "summarize_jfr",
    "get_latest_worldgen_audit",
]


def _normalize_diag_text(value: str) -> str:
    decomposed = unicodedata.normalize("NFKD", value)
    ascii_only = "".join(ch for ch in decomposed if not unicodedata.combining(ch))
    return re.sub(r"\s+", " ", ascii_only.lower()).strip()


_DIAGNOSTIC_SYMPTOM_MATRIX: dict[str, dict[str, Any]] = {
    "hive_gameplay": {
        "label": "Rasgos, daño, infección, nodos, oleadas, corteza predictiva, HTN o campaña",
        "keywords": ("rasgos", "dano", "infeccion", "nodos", "oleadas", "hive", "traits", "damage", "waves", "mind", "predict", "htn", "squad", "campaign"),
        "tools": ["get_hive_ai_overview", "list_gametests", "get_live_mind_status", "run_gradle_task", "run_live_verify_scenario"],
        "first_step": "Run runGameTestServer / inspect hive AI (incl. HiveMind 5.0 / HTN 2.0) and verify via get_live_mind_status() in an isolated world.",
    },
    "server_rcon": {
        "label": "Comandos o integración de servidor",
        "keywords": ("comandos", "rcon", "servidor", "verify", "status", "server"),
        "tools": ["start_smoke_server", "get_live_hive_status", "run_live_verify_scenario", "run_rcon_batch", "stop_smoke_server"],
        "first_step": "Start an isolated smoke server and verify /mycelial status and /mycelial verify scenarios via RCON.",
    },
    "client_ui_net": {
        "label": "HUD, GUI, animación, shaders o red",
        "keywords": ("hud", "gui", "animacion", "shaders", "red", "network", "mcpilot", "codex"),
        "tools": ["prepare_mcpilot_client", "start_live_session", "capture_mcpilot_screenshot", "read_diagnostic_logs", "stop_live_session"],
        "first_step": "Launch an isolated MC Pilot client session and cross-check server payloads, client logs, and screenshots.",
    },
    "models_textures": {
        "label": "Modelos, UV, texturas o recursos",
        "keywords": ("modelos", "uv", "texturas", "pbr", "recursos", "models", "textures", "assets", "visual"),
        "tools": ["run_model_studio", "run_texture_studio", "audit_mod_assets", "run_gradle_task", "check_visual_regression"],
        "first_step": "Run model/texture studio validators, audit_mod_assets, and refresh runVisualSmoke + SSIM/LPIPS diff.",
    },
    "tps_lag": {
        "label": "Bajadas de TPS o tirones",
        "keywords": ("tps", "mspt", "tirones", "lag", "spark", "observable", "performance", "perf", "jmh", "gc", "alloc"),
        "tools": ["run_live_scenario", "collect_spark_tps", "get_live_mind_status", "list_jmh_benchmarks", "run_gradle_task", "run_jfr", "summarize_jfr", "compare_live_reports"],
        "first_step": "Compare baseline vs load using run_live_scenario(capture_perf=True, enable_diagnostics=True), check util/perf (PerfPrimitivesUnitTest / runPerfJmh), and inspect JFR/spark.",
    },
    "fps_render": {
        "label": "Baja tasa de FPS",
        "keywords": ("fps", "render", "gpu", "frames", "client_perf", "frustum", "culling"),
        "tools": ["start_live_session", "capture_mcpilot_screenshot", "list_jmh_benchmarks", "run_gradle_task", "check_visual_regression", "read_diagnostic_logs", "stop_live_session"],
        "first_step": "Separate GPU/client rendering from server TPS, verify util/perf zero-alloc paths (PerfPrimitivesUnitTest / runPerfJmh), and capture controlled client visuals.",
    },
    "hang_memory": {
        "label": "Cuelgue o fuga de memoria",
        "keywords": ("cuelgue", "fuga", "memoria", "threads", "jcmd", "jfr", "hang", "memory", "deadlock"),
        "tools": ["list_java_processes", "run_jfr", "summarize_jfr", "read_diagnostic_logs"],
        "first_step": "Locate the Minecraft JVM PID via list_java_processes() and inspect Threads + JFR recordings.",
    },
    "worldgen_structures": {
        "label": "Biomas, estructuras o dimensión",
        "keywords": ("biomas", "estructuras", "dimension", "worldgen", "sanctum", "citadel", "structures"),
        "tools": ["run_structure_studio", "get_latest_worldgen_audit", "run_gradle_task", "check_structure_visual_regression", "get_latest_structure_visual_smoke"],
        "first_step": "Audit NBT connectivity, worldgen-audit-latest.json distributions, and runStructureVisualSmoke renders.",
    },
    "colony_dialects": {
        "label": "Colonia Soberana, Reconstrucción o Dialectos",
        "keywords": ("colonia", "colony", "dialect", "dialecto", "nexus", "nexo", "symbiont", "simbionte", "reconstruccion", "reconstruction"),
        "tools": ["get_hive_ai_overview", "get_live_colony_status", "run_live_verify_scenario", "run_gradle_task", "inspect_sound_event"],
        "first_step": "Inspect colony/dialect enums via get_hive_ai_overview(), run '/mycelial verify colony' or get_live_colony_status(), and capture UI with runVisualSmoke -PdialectVisualSmoke=true.",
    },
    "expeditions_cycles": {
        "label": "Expediciones Post-Matriarca, Flores o Ciclos",
        "keywords": ("expedition", "expedicion", "enclave", "bloom", "flor", "cycle", "ciclo", "matriarch", "matriarca"),
        "tools": ["get_live_colony_status", "get_live_hive_status", "run_live_verify_scenario", "run_gradle_task"],
        "first_step": "Check cycle/colony live state via get_live_colony_status() and run '/mycelial verify cycles' or isolated GameTests (-PisolatedGameTests=true).",
    },
    "audio_efx": {
        "label": "Audio OpenAL EFX, oclusión, loops o enmascaramiento Bark",
        "keywords": ("audio", "sonido", "sound", "efx", "openal", "reverb", "oclusion", "occlusion", "bark", "masking", "loop", "loopback"),
        "tools": ["run_gradle_task", "run_sound_studio", "inspect_sound_event", "audit_sound_masking", "rcon_command"],
        "first_step": "Run headless FFT OpenAL tests via run_gradle_task(['test'], test_filter='OpenAlEfxLoopbackTest') + AcousticPhysicsEngineTest, check audit_sound_masking(), and test '/mycelial audio status'.",
    },
    "hyphal_physics": {
        "label": "Física de hifas Verlet, raycast, turgencia u ondas sísmicas",
        "keywords": ("hifa", "hyphal", "verlet", "filament", "filamento", "turgor", "turgencia", "raycast", "sismica", "seismic"),
        "tools": ["run_gradle_task", "list_gametests", "run_live_verify_scenario"],
        "first_step": "Run run_gradle_task(['test'], test_filter='HyphalPhysicsTest') and isolated GameTests in batches 'hyphal_route_veins' / 'hyphal_verlet_filament'.",
    },
    "datagen_compat": {
        "label": "DataGen dual-root, compatibilidad multi-mod o claims",
        "keywords": ("datagen", "generated", "compat", "curios", "create", "mekanism", "ftb", "opac", "claims", "bettercombat", "advancement"),
        "tools": ["run_gradle_task", "audit_mod_assets", "list_datapack_content"],
        "first_step": "Run run_gradle_task(['runData', 'test'], test_filter='DataGenIntegrityTest') and test_filter='ModCompatTest', then verify zero overlaps via audit_mod_assets().",
    },
    "mixins_client": {
        "label": "Mixins common/client, MixinExtras, accessors o políticas de inmersión",
        "keywords": ("mixin", "mixins", "mixinextras", "accessor", "wrapoperation", "modifyreturnvalue", "camuflaje", "traccion", "corazones", "lighttexture", "musicmanager", "guifood", "entitycolor", "parchment"),
        "tools": ["get_mixin_overview", "run_gradle_task", "list_unit_tests", "read_diagnostic_logs"],
        "first_step": "Run get_mixin_overview(), then run_gradle_task(['test'], test_filter='MixinInfrastructureTest') and isolated GameTests in batch 'mixin_infrastructure'.",
    },
    "code_quality": {
        "label": "Anti-slop Java/Python/PS1 (deslop, Spotless, PMD 7.7, CPD 3.0 o OpenRewrite)",
        "keywords": ("deslop", "spotless", "pmd", "cpd", "rewrite", "openrewrite", "slop", "clean_slop", "lint", "format", "complexity", "duplication", "palantir"),
        "tools": ["run_deslop_check", "run_clean_slop_check", "get_latest_quality_report", "run_gradle_task", "get_skill_guide"],
        "first_step": "Run run_deslop_check() (per .agents/skills/deslop/SKILL.md) or run_clean_slop_check() and inspect reports via get_latest_quality_report().",
    },
    "epigenetics_assimilation": {
        "label": "Epigenética de chunk o asimilación estructural",
        "keywords": ("epigenetics", "epigenetica", "assimilation", "asimilacion", "trauma", "cauterized", "comparator", "spore_saturation"),
        "tools": ["get_live_epigenetics_status", "run_live_scenario", "run_live_verify_scenario", "run_gradle_task"],
        "first_step": "Inspect '/mycelial epigenetics status' and '/mycelial assimilation status' via get_live_epigenetics_status() or run_live_scenario(preset='epigenetics_and_assimilation').",
    },
    "blockbench_outbreak": {
        "label": "Modelos 3D Blockbench, DataMaps Outbreak o telemetría Jade/TOP",
        "keywords": ("blockbench", "bbmodel", "outbreak", "brote", "datamap", "outbreak_substrate", "jade", "top", "amber_vein"),
        "tools": ["audit_mod_assets", "run_model_studio", "run_gradle_task", "run_skill_dod"],
        "first_step": "Check Desktop MCP via get_blockbench_status(), verify .bbmodel parity via audit_mod_assets() (missing_blockbench_exports) / validate_blockbench_model(), and run Blockbench3dBlockModelsTest, OutbreakNeoForgeApiTest, or ModCompatTest.",
    },
}


def _collect_report_status_summary() -> dict[str, dict[str, Any]]:
    raw_reports = {
        "live_report": _s.get_latest_live_report(),
        "junit": _s.get_latest_junit_report(),
        "pitest": _s.get_latest_pitest_report(),
        "quality": _s.get_latest_quality_report(),
        "worldgen_audit": _s.get_latest_worldgen_audit(),
        "structure_visual_smoke": _s.get_latest_structure_visual_smoke(),
    }
    summary: dict[str, dict[str, Any]] = {}
    for key, val in raw_reports.items():
        entry: dict[str, Any] = {
            "exists": bool(val.get("exists")),
            "ok": val.get("ok"),
            "path": val.get("path"),
        }
        if "mutation_score_pct" in val:
            entry["mutation_score_pct"] = val["mutation_score_pct"]
        summary[key] = entry
    return summary


def _resolve_symptom_key(query: str) -> str | None:
    norm_q = _normalize_diag_text(query)
    if not norm_q:
        return None
    if norm_q in _DIAGNOSTIC_SYMPTOM_MATRIX:
        return norm_q
    for key, entry in _DIAGNOSTIC_SYMPTOM_MATRIX.items():
        norm_keywords = [_normalize_diag_text(k) for k in entry["keywords"]]
        if norm_q in norm_keywords:
            return key
        if any(re.search(rf"\b{re.escape(kw)}\b", norm_q) for kw in norm_keywords):
            return key
        if len(norm_q) >= 3 and (norm_q in _normalize_diag_text(entry["label"]) or norm_q in key):
            return key
    return None


@_s._tool(tags={"diagnostics", "lifecycle", "meta"})
def cleanup_diagnostics(
    dry_run: bool = True,
    keep_days: int = 7,
    keep_latest_reports: int = 10,
) -> dict[str, Any]:
    """Safely prune closed live-smoke sessions, aged .log.gz files, and old live-reports (dry_run=True by default)."""
    return _s.cleanup_diagnostics_artifacts(
        _s.REPO_ROOT,
        dry_run=dry_run,
        keep_days=keep_days,
        keep_latest_reports=keep_latest_reports,
        active_session_ids=set(_s._LIVE_SESSIONS),
    )


@_s._tool(tags={"diagnostics", "skills"})
def get_diagnostics_guide(topic: str = "overview") -> dict[str, Any]:
    """Read the mycelial-diagnostics workflow ('overview'), tool matrix ('tools'), or combined CodeMode playbook ('codemode')."""
    diag_root = _s.REPO_ROOT / ".agents" / "skills" / "mycelial-diagnostics"
    codemode_root = _s.REPO_ROOT / ".agents" / "skills" / "mycelial-codemode"
    if topic == "codemode":
        files = [
            diag_root / "references" / "herramientas-y-escenarios.md",
            codemode_root / "references" / "audit-playbooks.md",
        ]
        missing = [f.relative_to(_s.REPO_ROOT).as_posix() for f in files if not f.is_file()]
        if missing:
            return {"ok": False, "topic": topic, "error": f"Missing reference docs: {missing}"}
        combined = "\n\n---\n\n".join(
            f"# {f.relative_to(_s.REPO_ROOT).as_posix()}\n\n{f.read_text(encoding='utf-8', errors='replace')}"
            for f in files
        )
        return {
            "ok": True,
            "topic": topic,
            "paths": [f.relative_to(_s.REPO_ROOT).as_posix() for f in files],
            "content": combined,
        }
    targets = {
        "overview": diag_root / "SKILL.md",
        "tools": diag_root / "references" / "herramientas-y-escenarios.md",
    }
    if topic not in targets:
        raise ValueError("Invalid topic. Expected one of: ['overview', 'tools', 'codemode']")
    target = targets[topic]
    if not target.is_file():
        return {"ok": False, "topic": topic, "error": f"Guide file not found: {target}"}
    return {
        "ok": True,
        "topic": topic,
        "path": target.relative_to(_s.REPO_ROOT).as_posix(),
        "content": target.read_text(encoding="utf-8", errors="replace"),
    }


@_s._tool(tags={"diagnostics", "skills", "meta"})
def diagnose_symptom(symptom: str = "all", include_live_state: bool = True) -> dict[str, Any]:
    """Map a mycelial-diagnostics symptom to recommended CodeMode tools and optionally attach live repo/session state."""
    def _build_live_state() -> dict[str, Any]:
        log_errors = (
            read_diagnostic_logs("run/logs/latest.log", tail_lines=30, filter_pattern="ERROR|WARN|FAIL|Exception").get("matched_lines", 0)
            if (_s.REPO_ROOT / "run" / "logs" / "latest.log").is_file()
            else 0
        )
        return {
            "active_smoke_sessions": _s.smoke_server_status().get("count", 0),
            "latest_log_errors": log_errors,
            "latest_reports": _collect_report_status_summary(),
        }

    if _normalize_diag_text(symptom) == "all":
        out: dict[str, Any] = {
            "ok": True,
            "symptom": "all",
            "count": len(_DIAGNOSTIC_SYMPTOM_MATRIX),
            "symptoms": _DIAGNOSTIC_SYMPTOM_MATRIX,
        }
        if include_live_state:
            out["live_state"] = _build_live_state()
        return out

    matched_key = _resolve_symptom_key(symptom)
    if matched_key is None:
        return {
            "ok": False,
            "symptom": symptom,
            "error": f"Unknown symptom '{symptom}'",
            "available_symptoms": sorted(_DIAGNOSTIC_SYMPTOM_MATRIX),
        }

    entry = _DIAGNOSTIC_SYMPTOM_MATRIX[matched_key]
    res: dict[str, Any] = {
        "ok": True,
        "symptom": matched_key,
        "query": symptom,
        "label": entry["label"],
        "tools": list(entry["tools"]),
        "first_step": entry["first_step"],
    }
    if include_live_state:
        res["live_state"] = _build_live_state()
    return res


@_s._tool(tags={"diagnostics", "reports", "observability"})
async def collect_diagnostic_bundle(log_tail_lines: int = 40, max_artifacts: int = 15) -> dict[str, Any]:
    """Automate Step 1 ('Delimitar y preservar') of mycelial-diagnostics with zero side effects."""
    jvms = await list_java_processes()
    logs: dict[str, Any] = {}
    for log_key, rel_log in (
        ("client_latest", "run/logs/latest.log"),
        ("gametest_latest", "run/gametest-server/logs/latest.log"),
    ):
        if (_s.REPO_ROOT / rel_log).is_file():
            logs[log_key] = read_diagnostic_logs(
                rel_log,
                tail_lines=log_tail_lines,
                filter_pattern="ERROR|WARN|FAIL|Exception",
            )
        else:
            logs[log_key] = {"exists": False, "path": rel_log}

    return {
        "ok": True,
        "health": _s.get_bridge_health(),
        "mod_properties": _s.get_gradle_config().get("properties", {}),
        "java_processes": {**jvms, "minecraft_pid": _s._pick_minecraft_jvm_pid(jvms.get("processes", []))},
        "smoke_sessions": _s.smoke_server_status(),
        "logs": logs,
        "reports": _collect_report_status_summary(),
        "recent_artifacts": list_diagnostic_artifacts(max_results=max_artifacts),
    }


@_s._tool(tags={"diagnostics"})
def list_diagnostic_artifacts(
    subdir: str = "",
    glob_pattern: str = "*",
    max_results: int = 200,
) -> dict[str, Any]:
    """List files under artifacts/diagnostics/ newest-first (JFR profiles, Observable JSONs, smoke logs, screenshots)."""
    base = _s.REPO_ROOT / "artifacts" / "diagnostics"
    target = (base / subdir).resolve() if subdir else base
    if target != base and base not in target.parents:
        raise ValueError(f"Subdir escapes artifacts/diagnostics: {subdir}")
    if not target.exists():
        return {"exists": False, "count": 0, "returned_count": 0, "truncated": False, "files": []}
    repo_prefix_len = len(str(_s.REPO_ROOT)) + 1
    match_all = glob_pattern == "*"
    use_path_pattern = "/" in glob_pattern or "\\" in glob_pattern
    prune_internal = not subdir
    target_prefix_len = len(str(target)) + 1
    matched: list[tuple[float, str]] = []
    stack = [str(target)]
    while stack:
        current = stack.pop()
        try:
            with os.scandir(current) as it:
                for entry in it:
                    try:
                        if entry.is_dir(follow_symlinks=False):
                            if prune_internal and entry.name in _s._SKIP_DIAGNOSTIC_DIRS:
                                continue
                            stack.append(entry.path)
                        elif entry.is_file(follow_symlinks=False):
                            if not match_all:
                                target_name = entry.path[target_prefix_len:].replace("\\", "/") if use_path_pattern else entry.name
                                if not fnmatch.fnmatchcase(target_name, glob_pattern):
                                    continue
                            mtime = entry.stat(follow_symlinks=False).st_mtime
                            matched.append((mtime, entry.path[repo_prefix_len:].replace("\\", "/")))
                    except OSError:
                        continue
        except OSError:
            continue
    total_count = len(matched)
    top = heapq.nlargest(max(1, max_results), matched, key=lambda item: item[0])
    files = [rel for _, rel in top]
    return {
        "exists": True,
        "count": total_count,
        "returned_count": len(files),
        "truncated": total_count > len(files),
        "files": files,
    }


@_s._tool(tags={"diagnostics"})
def read_diagnostic_logs(
    log_path: str = "run/logs/latest.log",
    tail_lines: int = 120,
    filter_pattern: str = "",
) -> dict[str, Any]:
    """Read and optionally regex-filter a Minecraft or diagnostic log file inside the repo."""
    target = _s._resolve_repo_path(log_path)
    if not target.is_file():
        return {"ok": False, "path": log_path, "error": f"Log file not found: {log_path}"}
    lines = target.read_text(encoding="utf-8", errors="replace").splitlines()
    if filter_pattern:
        try:
            compiled = re.compile(filter_pattern)
        except re.error as exc:
            return {"ok": False, "path": log_path, "error": f"Invalid regex: {exc}"}
        matched = [line for line in lines if compiled.search(line)]
    else:
        matched = lines
    selected = matched[-max(1, tail_lines) :]
    return {
        "ok": True,
        "path": log_path,
        "total_lines": len(lines),
        "matched_lines": len(matched),
        "returned_lines": len(selected),
        "content": "\n".join(selected),
    }


@_s._tool(tags={"diagnostics", "jfr"})
async def list_java_processes() -> dict[str, Any]:
    """List local JVM processes via JDK 21 jcmd -l so agents can identify Minecraft PIDs."""
    try:
        jcmd = _s._find_jdk21_tool("jcmd.exe")
    except FileNotFoundError as exc:
        return {"ok": False, "count": 0, "processes": [], "error": str(exc)}
    res = await _s._run_subprocess_async([str(jcmd), "-l"], timeout_secs=30, tail_lines=100)
    processes: list[dict[str, Any]] = []
    if res["ok"]:
        for line in res["stdout_tail"].splitlines():
            line = line.strip()
            if not line:
                continue
            parts = line.split(None, 1)
            if parts and parts[0].isdigit():
                processes.append(
                    {"pid": int(parts[0]), "main_class": parts[1] if len(parts) > 1 else ""}
                )
    return {"ok": res["ok"], "count": len(processes), "processes": processes, "raw": res["stdout_tail"]}


@_s._tool(tags={"diagnostics", "jfr"})
async def run_jfr(
    process_id: int,
    action: str = "Check",
    duration_seconds: int = 120,
) -> dict[str, Any]:
    """Run scripts/Invoke-Jfr.ps1 against a target Minecraft JVM PID (Start, Check, Stop, Threads)."""
    allowed_actions = ("Start", "Check", "Stop", "Threads")
    if action not in allowed_actions:
        raise ValueError(f"Invalid JFR action '{action}'. Expected one of: {allowed_actions}")
    if not (10 <= duration_seconds <= 3600):
        raise ValueError("duration_seconds must be between 10 and 3600")
    return await _s._run_ps1_async(
        "scripts/Invoke-Jfr.ps1",
        ["-ProcessId", str(process_id), "-Action", action, "-DurationSeconds", str(duration_seconds)],
        timeout_secs=60,
        tail_lines=120,
    )


@_s._tool(tags={"diagnostics", "jfr"})
async def summarize_jfr(relative_path: str) -> dict[str, Any]:
    """Run JDK 21 jfr.exe summary on a .jfr recording inside the repository."""
    try:
        jfr = _s._find_jdk21_tool("jfr.exe")
    except FileNotFoundError as exc:
        return {"ok": False, "path": relative_path, "error": str(exc)}
    target = _s._resolve_repo_path(relative_path)
    if not target.is_file():
        return {"ok": False, "path": relative_path, "error": f"JFR file not found: {relative_path}"}
    return await _s._run_subprocess_async([str(jfr), "summary", str(target)], timeout_secs=60, tail_lines=120)


@_s._tool(tags={"diagnostics", "reports"})
def get_latest_worldgen_audit() -> dict[str, Any]:
    """Read and parse artifacts/diagnostics/worldgen-audit-latest.json for AI agent inspection."""
    report_file = _s.REPO_ROOT / "artifacts" / "diagnostics" / "worldgen-audit-latest.json"
    if not report_file.is_file():
        return {"exists": False, "path": "artifacts/diagnostics/worldgen-audit-latest.json"}
    try:
        data = json.loads(report_file.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        return {"exists": True, "ok": False, "path": "artifacts/diagnostics/worldgen-audit-latest.json", "error": str(exc)}
    return {"exists": True, "ok": True, "path": "artifacts/diagnostics/worldgen-audit-latest.json", "report": data}
