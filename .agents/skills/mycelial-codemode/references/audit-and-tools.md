# Recetas de Auditoría, Enrutador y Mantenimiento (`mycelial-codemode`)

Referencia operativa extendida de `scripts/mcp/server.py` (**99 herramientas**). Regresa a [SKILL.md](../SKILL.md) para el resumen y reglas del sandbox.

## 1. Enrutador Rápido por Objetivo

| Objetivo | Herramientas clave | Detalle |
| --- | --- | --- |
| Explorar código, registros, IA/Colonia, Mixins, JMH, repo, tests, anti-drift o métricas | `list_tool_tags`, `get_bridge_health`, `get_bridge_metrics`, `get_repo_status`, `run_bridge_self_tests`, `run_preflight_audit`, `audit_codemode_sync`, `get_registered_content`, `get_hive_ai_overview` (`hive/` + `colony/`), `get_mixin_overview`, `list_gametests`, `list_unit_tests` (`suite_filter`), `list_jmh_benchmarks`, `get_memory_tail`, `search_memory`, `capture_audit_snapshot`, `diff_audit_snapshots`, `clear_bridge_cache` | [catalog-and-sandbox.md](catalog-and-sandbox.md) |
| Servidor aislado, RCON (`/mycelial colony`, `cycle`, `mind`, `ai perf`, `epigenetics`, `assimilation`, `expedition <status|anchors>`, `audio`, `ai`, `filament`, `verify`), `spark`, MC Pilot, JFR, higiene y reportes | `start_smoke_server`, `start_live_session`, `run_live_scenario` (incl. `colony_and_dialects`, `cycles_and_endgame`, `sinkhole_and_worldgen`, `audio_and_ai`, `hive_cognitive_and_htn`, `epigenetics_and_assimilation`, `expedition_and_anchors`), `get_live_hive_status`, `get_live_colony_status`, `get_live_mind_status`, `get_live_epigenetics_status`, `run_live_verify_scenario` (`26` escenarios), `rcon_command`, `run_rcon_batch`, `run_rcon_verify_suite`, `collect_spark_tps`, `capture_mcpilot_screenshot`, `run_jfr`, `summarize_jfr`, `cleanup_diagnostics`, `get_latest_live_report`, `compare_live_reports`, `stop_live_session` | [live-game-lifecycle.md](live-game-lifecycle.md) |
| Matriz de tests, calidad y auditorías (394 JUnit, 264 GameTests, 3 suites JMH, 10 modos VisualSmoke, 6 estudios Python) | `validate_skills`, `run_model_studio`, `run_texture_studio`, `run_particle_studio`, `run_sound_studio` v9 (`only`, `changed_only`, `check_baseline`, `update_baseline`), `inspect_sound_event`, `audit_sound_masking`, `run_codex_studio`, `run_structure_studio`, `audit_mod_assets`, `run_gradle_task` (`check`, `jar`, `spotlessApply`/`Check`, `pmdMain`/`Test`, `cpdCheck`/`TestCheck`/`ProductionCheck`, `rewriteDryRun`/`Run`, `archTest`, `isolated_gametests=True`, `gametest_filter=...`, `test_filter=...`, `visual_smoke_mode="default\|dialect\|relic\|weapon\|particle\|expedition\|campaign_*"`, `animation_pair=...`, `gradle_home`, `runJmh`/`runVoxelJmh`/`runPerfJmh`, `jmh_include=...`), `run_clean_slop_check`, `get_latest_quality_report`, `get_latest_gametest_timings`, `run_verify_mod` (`game_test_filter`, `isolated_gametests`, `skip_studios`), `package_dist`, `manage_verify_cache`, `check_visual_regression`, `check_structure_visual_regression`, `read_diagnostic_logs` | [test-matrix.md](test-matrix.md) y [audit-playbooks.md](audit-playbooks.md) |
| Diagnosticar fallos, regresiones, calidad anti-slop, Mixins, OpenAL/Bark, Hifas Verlet, DataGen/Compat, Colonia o Ciclos (`/mycelial-diagnostics`) | `collect_diagnostic_bundle`, `diagnose_symptom` (`code_quality`, `audio_efx`, `hyphal_physics`, `datagen_compat`, `colony_dialects`, `mixins_client`, `expeditions_cycles`, `epigenetics_assimilation`, `blockbench_outbreak`, ...), `get_diagnostics_guide`, `list_diagnostic_artifacts`, `run_live_scenario`, `compare_live_reports` | [audit-playbooks.md](audit-playbooks.md) y [../../mycelial-diagnostics/SKILL.md](../../mycelial-diagnostics/SKILL.md) |

## 2. Recetas Completas en `execute`

### Auditoría paralela de estudios y contrato

```python
import asyncio
health, skills, sync, models, textures, particles, sounds, masking, codex, assets = await asyncio.gather(
    call_tool("get_bridge_health", {}),
    call_tool("validate_skills", {}),
    call_tool("audit_codemode_sync", {}),
    call_tool("run_model_studio", {"check_only": True, "run_tests": True}),
    call_tool("run_texture_studio", {"check_only": True, "pbr": True, "run_tests": True}),
    call_tool("run_particle_studio", {"check_only": True, "run_tests": True}),
    call_tool("run_sound_studio", {"check_only": True, "run_tests": True}),
    call_tool("audit_sound_masking", {"top_n": 8}),
    call_tool("run_codex_studio", {"check_only": True, "run_tests": True}),
    call_tool("audit_mod_assets", {}),
)
return {"health": health["ok"], "tools": health["tool_count"],
        "skills": skills["ok"], "sync": sync["contract_ok"],
        "models": models["ok"], "textures": textures["ok"],
        "particles": particles["ok"], "sounds": sounds["ok"],
        "masking": masking["ok"], "codex": codex["ok"], "assets": assets["ok"]}
```

### Batería completa bajo demanda

```python
build = await call_tool("run_gradle_task", {
    "tasks": ["runData", "test", "build", "runGameTestServer"],
    "isolated_gametests": True, "no_daemon": True, "max_workers": 1, "timeout_secs": 600,
})
return {"ok": build["ok"], "markers": build.get("summary_markers"),
        "errors": build.get("error_lines", [])[:10],
        "junit": await call_tool("get_latest_junit_report", {})}
```

### Sesión viva aislada y siempre cerrada

```python
sess = await call_tool("start_live_session", {"launch_client": False, "world_type": "flat"})
if not sess.get("ok"):
    return sess
try:
    status = await call_tool("get_live_hive_status", {
        "port": sess["server"]["rcon_port"], "password": sess["server"]["rcon_password"]})
    verify = await call_tool("run_live_verify_scenario", {
        "scenario": "polish", "port": sess["server"]["rcon_port"],
        "password": sess["server"]["rcon_password"]})
finally:
    stop = await call_tool("stop_live_session", {"session_id": sess["session_id"], "cleanup_dir": True})
return {"status": status.get("threat_pct"), "verify_ok": verify.get("ok"), "stopped": stop.get("ok")}
```

## 3. Recursos MCP y Grupos Semánticos (`list_tool_tags()`)

- **Recursos MCP de solo lectura (10):** `mycelial://bridge/{health,tools,tags}`, `mycelial://repo/status`, `mycelial://mixins/overview`, `mycelial://memory/summary`, `mycelial://memory/tail`, `mycelial://skills`, `mycelial://skills/{skill_name}` y `mycelial://skills/{skill_name}/{document*}`.
- **Tags (`99` herramientas):** `meta` 18, `code` 15, `gradle` 13, `lifecycle` 17, `rcon` 14, `mcpilot` 9, `jfr` 3, `diagnostics` 39, `studios` 11, `assets` 3, `structures` 4, `visual` 5, `reports` 8, `skills` 13, `registry` 2, `hive` 5, `observability` 6, `blockbench` 9.
- **Publicación y assets en CI:** `scripts/Verify-Assets.ps1` se comparte con `task verify:assets`; `run_gradle_task` acepta `publishMods` forzando `publishDryRun=true` (alias local `task release:dry-run`). Consulta [Verificación de desarrollo](../../../../docs/development-automation.md) y [Preparar una release](../../../../docs/releasing.md).
- **Caché aislada:** `start_smoke_server` y `run_gradle_task` aceptan `gradle_home="local", gradle_user_home="artifacts/diagnostics/<directorio-existente>"`.
