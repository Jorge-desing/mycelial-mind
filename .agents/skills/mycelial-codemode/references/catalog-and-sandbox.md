# Catálogo de Herramientas, Etiquetas, Caché y Sandbox

## 0. Identidad y nombres

- El bridge registra **99 herramientas** (`get_bridge_health()["tool_count"]`) y las expone con CodeMode detrás de **3 meta-herramientas**: `search`, `get_schema`, `execute`.
- `get_schema` resuelve las 99 del catálogo **y** las 3 meta-herramientas (un `get_schema` propio, `MycelialCodeMode`, fusiona ambas listas); solo responde `Tools not found` para nombres inexistentes. Dentro de `execute` solo existe `call_tool`, no los meta-tools.
- `list_tool_tags()` devuelve `{"ok", "tags", "tagged_tools"}`; un tool puede pertenecer a varias etiquetas.

## 1. Etiquetas semánticas (miembros reales)

| Etiqueta | Nº | Herramientas |
| --- | --- | --- |
| `meta` | 18 | `get_bridge_health`, `get_bridge_metrics`, `get_repo_status`, `run_bridge_self_tests`, `audit_codemode_sync`, `run_preflight_audit`, `list_tool_tags`, `clear_bridge_cache`, `capture_audit_snapshot`, `diff_audit_snapshots`, `get_memory_tail`, `diagnose_symptom`, `manage_verify_cache`, `cleanup_diagnostics`, `package_dist`, `search_memory`, `route_skills`, `run_skill_dod` |
| `observability` | 6 | `get_bridge_health`, `get_bridge_metrics`, `get_repo_status`, `list_tool_tags`, `clear_bridge_cache`, `collect_diagnostic_bundle` |
| `code` | 15 | `list_mod_sources`, `search_mod_code`, `read_mod_file`, `get_registered_content`, `get_hive_ai_overview`, `get_mixin_overview`, `get_memory_tail`, `list_gametests`, `list_unit_tests`, `list_jmh_benchmarks`, `list_datapack_content`, `get_gradle_config`, `search_memory`, `run_deslop_check`, `run_modding_dod` |
| `registry` | 2 | `get_registered_content`, `list_datapack_content` |
| `hive` | 5 | `get_hive_ai_overview`, `get_live_hive_status`, `get_live_colony_status`, `get_live_mind_status`, `get_live_epigenetics_status` |
| `skills` | 13 | `list_skills`, `get_skill_guide`, `validate_skills`, `audit_codemode_sync`, `diagnose_symptom`, `get_diagnostics_guide`, `route_skills`, `run_modding_dod`, `run_worldgen_dod`, `run_testing_dod`, `run_commands_dod`, `run_imagegen_dod`, `run_skill_dod` |
| `studios` | 11 | `run_model_studio`, `run_texture_studio`, `run_particle_studio`, `run_sound_studio`, `inspect_sound_event`, `audit_sound_masking`, `run_codex_studio`, `run_structure_studio`, `get_uv_manifest`, `audit_mod_assets`, `run_art_pipeline` |
| `assets` | 3 | `inspect_sound_event`, `audit_sound_masking`, `run_imagegen_dod` |
| `blockbench` | 9 | `call_blockbench_tool`, `capture_blockbench_screenshot`, `export_blockbench_java_block`, `get_blockbench_status`, `inspect_blockbench_contact_sheet`, `list_blockbench_models`, `list_blockbench_tools`, `open_blockbench_model`, `validate_blockbench_model` |
| `structures` | 4 | `run_structure_studio`, `check_structure_visual_regression`, `get_latest_structure_visual_smoke`, `run_worldgen_dod` |
| `visual` | 5 | `check_visual_regression`, `check_structure_visual_regression`, `get_latest_structure_visual_smoke`, `capture_mcpilot_screenshot`, `run_imagegen_dod` |
| `gradle` | 13 | `run_gradle_task`, `run_verify_mod`, `manage_verify_cache`, `get_latest_junit_report`, `get_latest_gametest_timings`, `get_latest_pitest_report`, `list_gametests`, `list_unit_tests`, `list_jmh_benchmarks`, `get_gradle_config`, `package_dist`, `run_clean_slop_check`, `get_latest_quality_report` |
| `reports` | 8 | `get_latest_junit_report`, `get_latest_gametest_timings`, `get_latest_pitest_report`, `get_latest_worldgen_audit`, `get_latest_live_report`, `compare_live_reports`, `collect_diagnostic_bundle`, `get_latest_quality_report` |
| `lifecycle` | 17 | `start_smoke_server`, `smoke_server_status`, `stop_smoke_server`, `start_live_session`, `stop_live_session`, `run_live_scenario`, `run_live_verify_scenario`, `get_live_hive_status`, `get_live_colony_status`, `collect_spark_tps`, `capture_mcpilot_screenshot`, `prepare_mcpilot_client`, `mcpilot_command`, `stop_mcpilot_client`, `cleanup_diagnostics`, `get_live_mind_status`, `get_live_epigenetics_status` |
| `rcon` | 14 | `rcon_command`, `run_rcon_batch`, `run_rcon_verify_suite`, `get_live_hive_status`, `get_live_colony_status`, `run_live_verify_scenario`, `run_live_scenario`, `start_smoke_server`, `start_live_session`, `stop_smoke_server`, `stop_live_session`, `get_live_mind_status`, `run_commands_dod`, `get_live_epigenetics_status` |
| `mcpilot` | 9 | `mcpilot_command`, `prepare_mcpilot_client`, `build_mcpilot_compat`, `install_mcpilot_compat`, `stop_mcpilot_client`, `collect_spark_tps`, `capture_mcpilot_screenshot`, `start_live_session`, `stop_live_session` |
| `jfr` | 3 | `list_java_processes`, `run_jfr`, `summarize_jfr` |
| `diagnostics` | 39 | `collect_diagnostic_bundle`, `diagnose_symptom`, `get_diagnostics_guide`, `list_diagnostic_artifacts`, `read_diagnostic_logs`, `get_latest_gametest_timings`, `get_mixin_overview`, `run_bridge_self_tests`, `audit_codemode_sync`, `run_preflight_audit`, `run_live_scenario`, `run_live_verify_scenario`, `run_rcon_verify_suite`, `get_latest_live_report`, `compare_live_reports`, `start_smoke_server`, `smoke_server_status`, `run_jfr`, `summarize_jfr`, `list_java_processes`, `audit_mod_assets`, `audit_sound_masking`, `check_visual_regression`, `capture_audit_snapshot`, `diff_audit_snapshots`, `get_latest_worldgen_audit`, `collect_spark_tps`, `run_verify_mod`, `cleanup_diagnostics`, `run_clean_slop_check`, `get_latest_quality_report`, `get_live_mind_status`, `run_deslop_check`, `run_modding_dod`, `run_worldgen_dod`, `run_testing_dod`, `run_commands_dod`, `run_skill_dod`, `get_live_epigenetics_status` |

## 2. Argumentos con defaults que importan (verificados con `get_schema`)

| Herramienta | Defaults / notas |
| --- | --- |
| `read_mod_file` | `start_line=1`, `end_line=200`; el servidor recorta a **400 líneas** por llamada. |
| `search_mod_code` | `scope="src"`, `file_ext=".java"`, `max_results=50`, `ignore_case=false` (regex). |
| `list_gametests` | `batch_filter=""` filtra por batch. |
| `list_unit_tests` | `suite_filter=""` filtra por clase/archivo JUnit 6 (ej. `OpenAlEfxLoopbackTest`); devuelve `count`, `suites` y `tests`. |
| `list_jmh_benchmarks` | Sin args; lista los benchmarks JMH en `src/jmh/**/*.java` (`class`, `file`, `methods`, `params`, `method_count`). |
| `audit_codemode_sync` | `strict_tests=false`; audita drift de herramientas/tags/recursos/caché (`contract_errors`) y conteos JUnit/GameTest/JMH (`test_warnings`). |
| `run_preflight_audit` | `mode="changed"\|"fast"\|"full"`, `include_gradle=false`, `include_gametests=false`, `include_lint=false`, `test_filter=""`, `gametest_filter=""`, `timeout_secs=300`; en `changed` inspecciona `git status`, ejecuta en paralelo estudios/auditorías relevantes (incl. `quality_report` si tocas `build.gradle`/`config/pmd/`/`rewrite.yml`) + salud + skills + `audit_codemode_sync` e infiere `test_filter`/`gametest_filter` si activas Gradle/`@GameTest`. Con `include_lint=true` añade `spotlessCheck` y `pmdTest`. |
| `cleanup_diagnostics` | `dry_run=true` (por defecto), `keep_days=7`, `keep_latest_reports=10`; limpia sesiones cerradas `live-smoke-*`, `logs/*.log.gz` >7d y reportes antiguos protegiendo baselines/sesiones activas. |
| `package_dist` | `verify_only=false`, `keep_old=false`, `timeout_secs=120`; ejecuta `scripts/Package-Dist.ps1 -Json` para empaquetar `dist/` + `.zip` y validar SHA-256 bit a bit. |
| `run_gradle_task` | `tasks` obligatorio (incluye `check`, `jar`, `spotlessApply`/`Check`, `pmdMain`/`Test`, `cpdCheck`/`TestCheck`/`ProductionCheck`, `rewriteDryRun`/`Run` con `--no-configuration-cache` automático, `jmhClasses`, `runJmh`, `runVoxelJmh`, `runPerfJmh`); `timeout_secs=300`, `max_workers=2`, `no_daemon=false`, `offline=None` (auto `--offline` con `.gradle-user-home`), **`gradle_home="auto"`** (`auto\|global\|local`), **`isolated_gametests=false`** (`-PisolatedGameTests=true` si `runGameTestServer` está en `tasks`), **`gametest_filter=""`** (`-PgameTestFilter=<filter>` por batch/clase/método si `runGameTestServer` está en `tasks`), **`test_filter=""`** (`--tests <filter>` si `test` está en `tasks`), **`visual_smoke_mode=""`** (`default\|dialect\|relic\|weapon\|particle\|expedition\|campaign_persistence\|campaign_route\|campaign_scanner\|campaign_boss_shield` → `-P<mode>Smoke=true` si `runVisualSmoke` está en `tasks`), **`animation_pair=""`** (`-PanimationPair=<pair>` si `runAnimationVisualSmoke` está en `tasks`), **`jmh_include=""`** (`-PjmhInclude=<regex>` para filtrar métodos JMH en `runJmh`/`runVoxelJmh`/`runPerfJmh`), **`lock_wait_secs=30.0`** (serialización en proceso + `gradle.lock`). Reintenta automáticamente con `.gradle-user-home` + `--offline` ante bloqueo de wrapper (`zip.lck`), con `--no-daemon` + `-Djavax.net.ssl.trustStoreType=JKS` ante `KeyManagementException`/`PKIX`/`WINDOWS-ROOT`, y con caché global cuando `.gradle-user-home --offline` no tiene la dependencia (`gradle_home_fallback`, `gradle_tls_fallback`, `gradle_offline_global_fallback`). `publishMods` solo corre en dry-run estricto y rechaza filtros/banderas extra. |
| `run_clean_slop_check` | `apply_spotless=false`, `include_pmd_main=true`, `include_cpd=true`, `include_cpd_production=false`, `include_rewrite_dry_run=false`, `gradle_home="auto"`, `no_daemon=false`, `max_workers=2`, `timeout_secs=420`; encadena `spotlessCheck`/`Apply`, `pmdTest` y análisis opcionales, devolviendo `quality_report`. |
| `get_latest_quality_report` | `max_items=20`; resume `build/reports/pmd/{main,test}.xml`, `build/reports/cpd/cpd{Check,TestCheck,ProductionCheck}.xml` y `build/reports/rewrite/rewrite.patch` sin volcar XML crudo. |
| `get_latest_gametest_timings` | `isolated=True` (lee `artifacts/diagnostics/isolated-gametest-server/logs/latest.log` o `run/logs/latest.log` si `isolated=False`); devuelve `total_tests`, `total_seconds`, `batch_count`, `batches` y `top_slowest`. |
| `run_verify_mod` | `timeout_secs=540`, `lock_wait_secs=30.0`; flags `include_server_smoke`, `include_visual_smoke`, `include_structure_visual_smoke`, `include_worldgen_audit`, `worldgen_audit_radius=8`, `force_regenerate`, `no_daemon`. Si falla por lock del wrapper global y existe `.gradle-user-home`, reintenta automáticamente con `.gradle-user-home`. |
| `manage_verify_cache` | `action="status"\|"clear"`, `scope="all"\|"gradle"\|"studios"` sobre `build/.verify-stamps/`. |
| `run_model_studio` | `check_only=true`, `run_tests=true`. |
| `run_particle_studio` | `check_only=true`, `export_extras=false`, `run_tests=true`; valida sprites/descriptores/registro y paridad con `particles.json`. |
| `run_texture_studio` | `check_only=true`, **`pbr=true`**, `export_extras=false`, `run_tests=true`. |
| `run_sound_studio` | `check_only=true`, `run_tests=true`, `only=None`, `changed_only=false`, `check_baseline=false`, `update_baseline=false`; no expone `--regen-ai-stems` (hazlo por consola con `build_sounds.py --regen-ai-stems`). |
| `inspect_sound_event` | `sound_id` obligatorio; inspecciona telemetría acústica + QA psicoacústico Sound Studio v9 (clave `psychoacoustic_v4`: `lra_lu`, `short_term_lufs_max`, `mud_ratio`, `harshness_ratio`, `bark_peak_band`, `timbral_diversity`), IR room, stem IA, `.ogg` y delta respecto a `sound_baseline.json`. |
| `audit_sound_masking` | `top_n=12`; audita enmascaramiento espectral Bark 24-bandas en matriz 11×20 (`220` pares Bark) entre camas y primer plano, headroom dB, LRA, diversidad tímbrica y QC de los `95` stems RTX. |
| `run_codex_studio` | `check_only=true`, `report=false`, `run_tests=true`; valida cobertura/refs/presupuesto del códice o exporta con `check_only=false`. |
| `get_hive_ai_overview` | Sin args; resume `hive/` (`enums`, `hive_files`), **`colony/` (`colony_enums`, `colony_files`)**, **`util/perf/` (`perf_primitives`, `perf_primitives_count`)**, `entity/ai/**` (`ai_files`) y `ModMemoryTypes`. |
| `get_registered_content` | Sin args; extrae IDs registrados de todos los **24** archivos `registry/Mod*.java` (incl. `ModEffects`, `ModAttributes`, `ModDamageTypes`, `ModDataMaps`, `ModEnchantments`, `ModStats`, `ModAdvancements`) sin falsos positivos de `TagKey`. |
| `get_mixin_overview` | Sin args; audita `mycelialmind.mixins.json` (`mixins`, `client`) ↔ `mixin/**/*.java`, anotaciones Mixin/MixinExtras y `[[mixins]]` en `neoforge.mods.toml`. |
| `get_repo_status` | `include_worktrees=false`, `max_dirty_files=25`; devuelve `branch`, `upstream`, `ahead`, `behind`, `head_sha`, `clean`, conteos/rutas sucias y `worktrees`. |
| `get_memory_tail` | `lines=80`, `include_summary=false`; devuelve `total_lines`, `size_bytes`, `entry_count`, `sections`, `needs_compaction`, `content` y opcionalmente `summary`. |
| `search_memory` | `query=""`, `section=""`, `entry_type=""`, `limit=15`; busca en bloques de `MEMORY.md` por regex, sección o tipo devolviendo snippets compactos. |
| `run_bridge_self_tests` | `include_py_compile=true`, `timeout_secs=60`; corre `py_compile` + `unittest` sobre `test_live_lifecycle.py` y `test_bridge_unit.py`. |
| `get_live_colony_status` | `host="127.0.0.1"`, `port=25575`, `password="mycelialtest"`, `include_cycle=true`; parsa `/mycelial colony status` y `/mycelial cycle status`. |
| `get_live_mind_status` | `host="127.0.0.1"`, `port=25575`, `password="mycelialtest"`, `include_ai_perf=true`; parsa `/mycelial mind status` (`cognitive_tier`, `bandwidth`, `predicted_next`, `confidence`, `poisoned`, `campaign_op`) y `/mycelial ai perf` (`pressure`, `cpu_us`, `htn_granted`, `htn_cache_hit_pct`). |
| `get_live_epigenetics_status` | `host="127.0.0.1"`, `port=25575`, `password="mycelialtest"`, `include_assimilation=true`; parsa `/mycelial epigenetics status` (`state`, `spore_saturation`, `purification_trauma`, `spread_multiplier`, `turret_cadence_multiplier`) y `/mycelial assimilation status` (`archetype`, `stage`, `progress_pct`, `cauterized`, `comparator`, `threat_multiplier`). |
| `check_visual_regression` | baseline `scripts/model_studio/exports/baseline_visual_smoke.png`, actual `run/screenshots/visual_smoke_mobs.png`, `threshold_ssim=0.9`, `include_diff_regions=false`, `include_lpips=false`. |
| `start_smoke_server` | `world_type="flat"`, puertos `0` (auto), `enable_diagnostics=false`, `timeout_secs=120`, `gradle_home="auto"` (`auto\|global\|local`). |
| `start_live_session` | `client_name="mycelial-1211"`, `world_type="flat"`, `launch_client=true`, `enable_diagnostics=false`, `timeout_secs=120`, `gradle_home="auto"`. |
| `run_live_scenario` | `preset="progression_ramp"`, `rcon_password="mycelialtest"`, `capture_perf=false`, `jfr_duration_secs=10`, `capture_screenshot=false`. |
| `rcon_command` / `run_rcon_batch` | puerto `25575`, password `mycelialtest`, `timeout_secs` 10/15. |
| `run_rcon_verify_suite` | `timeout_secs=120`, `include_worldgen_audit=false`, `worldgen_audit_radius=8`. |
| `read_diagnostic_logs` | `log_path="run/logs/latest.log"`, `tail_lines=120`, `filter_pattern=""`. |
| `list_diagnostic_artifacts` | `glob_pattern="*"`, `max_results=200`, orden más reciente primero; si `subdir=""`, omite `.tmp` y subdirectorios internos de mundo/assets (`region`, `entities`, `poi`, `libraries`, etc.). |
| `run_jfr` | `action="Check"` (`Start`/`Stop`/`Threads`), `duration_seconds=120`, requiere `process_id`. |

## 3. Caché TTL (30 s) y métricas

- Se cachean **10** herramientas (`TTL = 30 s`): `validate_skills`, `get_registered_content`, `list_gametests`, `list_unit_tests`, `list_jmh_benchmarks`, `get_hive_ai_overview`, `get_mixin_overview`, `audit_mod_assets`, `list_datapack_content`, `get_gradle_config`. Además, `get_bridge_health()` cachea la detección estática del host (`JAVA_HOME`, `jcmd_available`, `temp_dir`).
- Las mutantes invalidan toda la caché (incluida la del entorno host): `run_model_studio`/`run_texture_studio`/`run_particle_studio`/`run_sound_studio`/`run_codex_studio` con `check_only=false`, `run_structure_studio`, `run_gradle_task`, `run_verify_mod`.
- Tras editar Java/JSON por fuera del bridge: `clear_bridge_cache()` antes de leer o de capturar el snapshot `after`.
- `get_bridge_metrics()` da `uptime_secs`, `fallbacks` (`gradle_home_lock`, `gradle_tls_jks`, `gradle_offline_global`, `git_env_sanitized`), llamadas/errores/latencia (`avg_ms`, `last_ms`, `max_ms`) por herramienta y `hits`/`misses`; `get_bridge_health()` da `tool_count`, `cache_entries`, `active_live_sessions`, `jdk21`/`jcmd`, `gradle_user_home`, `local_gradle_home_available`, `gradle_lock` y `server_file_modified`/`restart_recommended` (vigilando `server.py`, `parsers.py`, `gradle_support.py`, `codemode_sync.py` y los 8 submódulos `tools/{meta,code,studios,gradle_tools,diagnostics,rcon,mcpilot,live_sessions}.py`).

## 4. Comparativa entre corridas

```python
await call_tool("capture_audit_snapshot", {"label": "before"})
# ... cambios, regeneración de activos, suites ...
await call_tool("clear_bridge_cache", {})
await call_tool("capture_audit_snapshot", {"label": "after"})
return await call_tool("diff_audit_snapshots", {"before_label": "before", "after_label": "after"})
```

`diff_audit_snapshots` informa deltas numéricos/booleanos (tests, mixins, `perf_primitives_count`, `jmh_benchmarks_count`, pitest, calidad PMD/CPD, registros, activos, datapacks, SSIM) y respeta el tope de 50 llamadas por bloque.

## 5. Límites del sandbox

- Máximo **50 `call_tool()`** por `execute()`, `max_feed_duration_secs=600`, `max_memory=100 MB`.
- Sin acceso al host: nada de `open()`, `pathlib`, `requests` ni `subprocess`; usa `read_mod_file`/`search_mod_code`/`read_diagnostic_logs`.
- Devuelve un `dict` compacto; para listas largas devuelve conteos, rutas y los primeros N elementos.
- En el servidor MCP (`_run_subprocess`), si `%TEMP%` del host no es utilizable, hace fallback automático a `artifacts/diagnostics/.tmp` y propaga `TEMP`/`TMP` a los subprocesos; además `_sanitize_subprocess_env` limpia tuplas `GIT_CONFIG_*` rotas heredadas en Windows.

## 6. Recursos MCP publicados (solo lectura)

`list_mcp_resources` devuelve 8 recursos estáticos y `list_mcp_resource_templates` 2 plantillas (`10` totales); ninguno muta el repo ni arranca JVMs:

| Recurso | Tipo | Contenido |
| --- | --- | --- |
| `mycelial://bridge/health` | JSON | `get_bridge_health()` (incluye `instance_id`/`pid`/uptime, `gradle_lock` y aviso de reinicio) |
| `mycelial://bridge/tools` | JSON | `{count, tools:[{name, tags}]}` de las 99 herramientas |
| `mycelial://bridge/tags` | JSON | `list_tool_tags()` |
| `mycelial://repo/status` | JSON | `await get_repo_status(include_worktrees=False)` (rama, HEAD, dirty) |
| `mycelial://mixins/overview` | JSON | `get_mixin_overview()` (paridad JSON ↔ `mixin/**/*.java` y `neoforge.mods.toml`) |
| `mycelial://memory/summary` | Markdown | estado vigente e invariantes permanentes extraídos de `MEMORY.md` |
| `mycelial://memory/tail` | Markdown | últimas 60 líneas de `MEMORY.md` más metadatos de tamaño/compactación |
| `mycelial://skills` | JSON | índice de skills y sus referencias |
| `mycelial://skills/{skill_name}` | Markdown | `SKILL.md` de la skill |
| `mycelial://skills/{skill_name}/{document*}` | Markdown | cualquier doc, p. ej. `references/test-matrix.md` (el `*` acepta `/`) |

Los recursos se leen con `read_mcp_resource(server=..., uri=...)` en el cliente; `get_schema` sigue siendo el canal para parámetros de herramientas.
