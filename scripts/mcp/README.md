# Mycelial Mind — FastMCP CodeMode Server

Servidor MCP local para que agentes de IA operen sobre el repositorio **Mycelial Mind** usando **[FastMCP CodeMode](https://gofastmcp.com/docs/servers/transforms/code-mode)** (`MontySandboxProvider`).

## Por qué CodeMode
En lugar de exponer todos los esquemas de herramientas de golpe en el contexto del agente, `CodeMode` expone únicamente meta-herramientas de descubrimiento (`search`, `get_schema`, `tags`) y ejecución (`execute`). El agente busca lo que necesita bajo demanda y encadena múltiples llamadas en un único bloque Python dentro del sandbox, devolviendo solo el resultado final.

## Herramientas encapsuladas (`scripts/mcp/server.py` + `scripts/mcp/tools/{meta,skills,code,studios,gradle_tools,diagnostics,rcon,mcpilot,live_sessions,blockbench}.py`, con `parsers.py`, `gradle_support.py` y `codemode_sync.py`)
- **Exploración, registros y metadata:** `list_mod_sources`, `search_mod_code`, `read_mod_file` (tope seguro de 400 líneas), `get_registered_content` (los 24 archivos `registry/Mod*.java` sin falsos positivos de `TagKey`), `get_hive_ai_overview` (`hive/` + `colony/` + `HiveBrain` + `util/perf/`), `get_mixin_overview` (`mycelialmind.mixins.json` + paridad `mixin/**/*.java` + `neoforge.mods.toml`), `get_memory_tail`, `search_memory`, `list_gametests` (`batch_filter`, 264 tests / 84 batches), `list_unit_tests` (`suite_filter`, 399 tests JUnit 6 / 30 suites), `list_jmh_benchmarks` (`HomeostasisMapBenchmark`, `OptimizationPrimitivesBenchmark`, `VoxelVisitedBenchmark`), `get_latest_junit_report`, `get_latest_gametest_timings`, `get_latest_pitest_report`, `get_latest_quality_report` (PMD 7.7 + CPD 3.0 + `rewrite.patch`), `get_uv_manifest` (`model_id`), `audit_mod_assets` (paridad bilingüe dual-root, claves estáticas `Component.translatable` + `sounds.json`, `blockstates_count`, `sounds_json_count`, `model_atlas`, `model_json_counts` y sincronización UV), `list_datapack_content`, `get_gradle_config`
- **Skills del proyecto (`24` totales):** `list_skills`, `route_skills`, `get_skill_guide`, `validate_skills` (recarga automática + validación anti-drift), `run_skill_dod` (despachador universal), `run_{modding,worldgen,testing,commands,imagegen}_dod`, `audit_codemode_sync` (`strict_tests`)
- **Blockbench Desktop MCP (`9` herramientas):** `get_blockbench_status`, `list_blockbench_models`, `list_blockbench_tools`, `call_blockbench_tool`, `open_blockbench_model`, `capture_blockbench_screenshot`, `validate_blockbench_model`, `export_blockbench_java_block`, `inspect_blockbench_contact_sheet`
- **Estudios y QA visual:** `run_model_studio`, `run_texture_studio`, `run_particle_studio`, `run_sound_studio` v9 (`only`, `changed_only`, `check_baseline`, `update_baseline`), `inspect_sound_event`, `audit_sound_masking`, `run_codex_studio`, `run_structure_studio` (`build_structures.py`), `check_visual_regression` (`include_diff_regions`, `include_lpips`), `check_structure_visual_regression` (`structure_visual_check.py`), `get_latest_structure_visual_smoke`
- **Gradle, calidad anti-slop y suite completa:** `run_gradle_task` (`check`, `jar`, `spotlessApply`/`Check`, `pmdMain`/`Test`, `cpdCheck`/`TestCheck`/`ProductionCheck`, `rewriteDryRun`/`Run` con `--no-configuration-cache` automático, `build`, `runData`, `test` con `test_filter`, `archTest`, `runGameTestServer` con `isolated_gametests=True` → `-PisolatedGameTests=true` y `gametest_filter` → `-PgameTestFilter=...`, `runHiveLifecycleSmoke`, `runVisualSmoke` con 10 modos `visual_smoke_mode="default|dialect|relic|weapon|particle|expedition|campaign_persistence|campaign_route|campaign_scanner|campaign_boss_shield"`, `runAnimationVisualSmoke` con `animation_pair=...`, `runStructureVisualSmoke`, `jmhClasses`, `runJmh`, `runVoxelJmh`, `runPerfJmh` (`jmh_include`), `compileJava`, `stageMcPilotDependency`, `publishMods` solo en simulación forzada; con `gradle_home="auto|global|local"` y fallbacks automáticos `.gradle-user-home`, TLS `JKS` con `--no-daemon`, y caché global ante fallos offline), `run_clean_slop_check`, `run_verify_mod` (`include_server_smoke`, `include_visual_smoke`, `include_structure_visual_smoke`, `include_worldgen_audit`, `worldgen_audit_radius`, `force_regenerate`, `no_daemon=False`; también con fallbacks automáticos), `package_dist` (`verify_only`, `keep_old`; respaldado por `scripts/Package-Dist.ps1` + validación SHA-256), `manage_verify_cache` (`status`/`clear` sobre `build/.verify-stamps/`)
- **Observabilidad, caché, repo y snapshots:** `get_bridge_health` (`server_file_modified`, `restart_recommended` multi-módulo, `gradle_user_home`, `local_gradle_home_available`, `gradle_lock`), `get_bridge_metrics` (`uptime_secs`, `fallbacks` lock/TLS/offline-global/git-env, `last_ms`), `get_repo_status`, `run_bridge_self_tests`, `run_preflight_audit` (`mode="changed|fast|full"`, `include_gradle`, `include_gametests`, `include_lint`, inferencia de `test_filter`/`gametest_filter`), `list_tool_tags`, `clear_bridge_cache`, `capture_audit_snapshot`, `diff_audit_snapshots`
- **Ciclo de vida servidor+cliente, diagnósticos, `spark`, RCON y JFR:** `collect_diagnostic_bundle`, `diagnose_symptom` (incl. `code_quality`, `colony_dialects`, `expeditions_cycles`, `audio_efx`, `hyphal_physics`, `datagen_compat`, `mixins_client`), `get_diagnostics_guide` (`overview`/`tools`/`codemode`), `start_smoke_server(enable_diagnostics, gradle_home)`, `smoke_server_status`, `stop_smoke_server`, `start_live_session(enable_diagnostics, gradle_home)`, `stop_live_session`, `run_live_scenario` (incl. `colony_and_dialects`, `cycles_and_endgame`, `sinkhole_and_worldgen`, `audio_and_ai`, `hive_cognitive_and_htn`, `epigenetics_and_assimilation`, `expedition_and_anchors`), `collect_spark_tps`, `capture_mcpilot_screenshot`, `get_latest_live_report`, `compare_live_reports`, `get_live_hive_status`, `get_live_colony_status`, `get_live_mind_status`, `get_live_epigenetics_status`, `run_live_verify_scenario` (`26` escenarios), `list_diagnostic_artifacts` (`glob_pattern`, `max_results`, poda interna en `subdir=""`), `read_diagnostic_logs`, `cleanup_diagnostics` (`dry_run=True` por defecto), `get_latest_worldgen_audit`, `list_java_processes` (`jcmd -l`), `run_jfr`, `summarize_jfr`, `mcpilot_command`, `prepare_mcpilot_client`, `build_mcpilot_compat`, `install_mcpilot_compat`, `stop_mcpilot_client`, `rcon_command`, `run_rcon_batch`, `run_rcon_verify_suite`

## Instalación
```powershell
python -m venv scripts/mcp/.venv
uv pip install --system-certs --python scripts/mcp/.venv/Scripts/python.exe -r scripts/mcp/requirements.txt
```
*(Si usas `pip` estándar en lugar de `uv`: `.\scripts\mcp\.venv\Scripts\python.exe -m pip install -r scripts/mcp/requirements.txt`.)*

## Verificación rápida
```powershell
.\scripts\mcp\.venv\Scripts\python.exe -m unittest scripts/mcp/test_live_lifecycle.py scripts/mcp/test_bridge_unit.py scripts/mcp/test_skills_integration.py scripts/mcp/test_blockbench_integration.py
.\scripts\mcp\.venv\Scripts\python.exe scripts/mcp/test_server.py
```

## Registro en cliente MCP (Antigravity / Claude / Cursor / Codex)
Agrega esta entrada en tu configuración de servidores MCP (`mcp_config.json`):

```json
{
  "mcpServers": {
    "mycelial-mind-dev": {
      "command": "c:\\Users\\Alex\\Documents\\Mod Minecraft\\scripts\\mcp\\.venv\\Scripts\\python.exe",
      "args": [
        "c:\\Users\\Alex\\Documents\\Mod Minecraft\\scripts\\mcp\\server.py"
      ]
    }
  }
}
```

## Coexistencia entre clientes MCP (`.mcp.json`, Antigravity, Codex)

Cada cliente MCP levanta su propio subproceso `stdio` (`scripts/mcp/.venv/Scripts/python.exe` → `scripts/mcp/server.py`).

| Cliente | Archivo de configuración | Notas |
| --- | --- | --- |
| Workspace estándar | `.mcp.json` (raíz del repo) | Ya configurado con `mycelial-mind-dev` |
| Antigravity | `~/.gemini/config/mcp_config.json` | Usa rutas absolutas al `.venv` y `server.py` |
| Codex | `~/.codex/config.toml` | Bloque `[mcp_servers.mycelial-mind-dev]` en modo `stdio` |

- **Verificación rápida:** dentro de `execute`, llama `get_bridge_health()` → debe devolver `ok=true`, `tool_count=99`, `java_home_detected` con JDK 21, `local_gradle_home_available`, `gradle_lock` e `instance_id`/`instance_pid` propios del proceso (más `server_file_modified`/`restart_recommended`). En local puedes ejecutar `task skills:check`, `task mcp:check`, `task mcp:sync`, `task mcp:test`, `task verify:unit`, `task verify:gametest`, `task verify:jmh`, `task clean:diagnostics` y `task dist:package`; el job `Validate automation config` de GitHub Actions ejecuta `validate_agent_skills.py`, `codemode_sync.py --check`, `py_compile`, `test_live_lifecycle.py`, `test_bridge_unit.py` y `test_server.py --ci`.
- **Regla de coexistencia, lock de Gradle, caché offline y TLS:** aunque varios clientes estén conectados a la vez, `run_gradle_task` y `run_verify_mod` serializan llamadas en proceso y usan `artifacts/diagnostics/.tmp/gradle.lock` (`lock_wait_secs=30`, limpieza automática de locks huérfanos); `run_gradle_task` y `start_smoke_server` aceptan `gradle_home="auto|global|local"` y, junto con `run_verify_mod`, aplican fallbacks automáticos entre `.gradle-user-home` + `--offline` (ante lock `.lck`), `--no-daemon -Djavax.net.ssl.trustStoreType=JKS` (ante fallos TLS `WINDOWS-ROOT`/`PKIX`/`KeyStoreException`) y caché global sin `--offline` cuando `.gradle-user-home` carece de una dependencia (`gradle_offline_global_fallback`).

## Recursos MCP y esquemas de las meta-herramientas

- `get_schema` resuelve también las propias meta-herramientas: `get_schema(["search", "get_schema", "execute"])` devuelve sus contratos en lugar de `Tools not found`.
- Recursos de solo lectura (visibles en `list_mcp_resources` / `list_mcp_resource_templates`, 10 en total): `mycelial://bridge/health`, `mycelial://bridge/tools`, `mycelial://bridge/tags`, `mycelial://repo/status`, `mycelial://mixins/overview`, `mycelial://memory/summary`, `mycelial://memory/tail`, `mycelial://skills`, `mycelial://skills/{skill_name}` y `mycelial://skills/{skill_name}/{document*}` (`*` acepta rutas como `references/test-matrix.md`).
- `get_bridge_health()` incluye `instance_id`, `instance_pid`, `instance_started_utc` e `instance_uptime_secs`: con varios clientes (Antigravity, Codex, otros clientes MCP) cada uno tiene su propio proceso y así se distinguen.
