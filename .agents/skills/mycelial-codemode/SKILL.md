---
name: mycelial-codemode
description: >-
  ACTIVA cuando operes, audites o amplíes FastMCP CodeMode (mycelial-mind-dev)
  en scripts/mcp/: descubrimiento con search/get_schema, sandbox Monty en
  execute (50 llamadas, 600 s, 100 MB), las 99 herramientas del bridge (NeoForge
  21.1.267, Colonia Soberana/Dialectos, Ciclos, Expediciones, HiveBrain, Mixins,
  JMH, Sound Studio v9, anti-drift y preflight inteligente), matriz de 394 JUnit / 264 GameTests, ciclo servidor+cliente aislado, auditorías y fallback.
---

# Guía Maestra de FastMCP `CodeMode` (`mycelial-mind-dev`)

`scripts/mcp/server.py` (**FastMCP 4.2.1+** + `CodeMode`/`MontySandboxProvider`, modularizado en `scripts/mcp/tools/{meta,code,studios,gradle_tools,diagnostics,rcon,mcpilot,live_sessions}.py` con `parsers.py`, `gradle_support.py` y `codemode_sync.py`) expone **99 herramientas** para **Mycelial Mind (Minecraft 1.21.1 / NeoForge 21.1.267, JUnit 6, Observable 5, Mod Publish Plugin v2)** detrás de tres meta-herramientas: `search`, `get_schema` y `execute`. Es la interfaz obligatoria del proyecto para auditar suites, inspeccionar registros/IA/Colonia/activos y operar Minecraft/NeoForge ([.agents/rules/codemode-first.md](../../rules/codemode-first.md), equivalencias CLI → CodeMode en [references/equivalences.md](references/equivalences.md)).

## 1. Conexión, salud y coexistencia

- **Montaje activo:** `.mcp.json` en la raíz declara `mycelial-mind-dev` (`scripts/mcp/.venv/Scripts/python.exe` → `scripts/mcp/server.py`), y cada cliente activo (Antigravity `~/.gemini/config/mcp_config.json`, Codex `~/.codex/config.toml`) lanza su propio subproceso `stdio` identificado por `instance_id`/`instance_pid`.
- **Instalación y coexistencia:** el setup del `.venv` y la tabla de registro viven en [scripts/mcp/README.md](../../../scripts/mcp/README.md); con varios clientes abiertos a la vez, `run_gradle_task` y `run_verify_mod` coordinan `artifacts/diagnostics/.tmp/gradle.lock` (`lock_wait_secs=30` + limpieza automática de locks huérfanos) y aplican fallbacks automáticos entre wrapper global / `.gradle-user-home`, TLS `JKS` con `--no-daemon` y caché global ante fallos offline (`gradle_home="auto|global|local"` en `run_gradle_task` y `start_smoke_server`).
- **Recursos MCP de solo lectura (10):** `mycelial://bridge/{health,tools,tags}`, `mycelial://repo/status`, `mycelial://mixins/overview`, `mycelial://memory/summary`, `mycelial://memory/tail`, `mycelial://skills`, `mycelial://skills/{skill_name}` y `mycelial://skills/{skill_name}/{document*}`.
- **Autocomprobación:** `get_bridge_health()` devuelve en `<1 ms` `ok=true`, `tool_count=99`, `server="MycelialMindDev"`, `fastmcp_version`, `python_executable`, `java_home_detected`, `jcmd_available`, `temp_dir`, `repo_root`, `gradle_user_home`, `local_gradle_home_available`, `gradle_lock`, `server_file_modified`/`restart_recommended` e identidad de instancia (`instance_id`, `instance_pid`, `instance_started_utc`, `instance_uptime_secs`). Es el primer `call_tool` de cualquier pasada.
- **Caché aislada:** `start_smoke_server` y `run_gradle_task` aceptan `gradle_home="local", gradle_user_home="artifacts/diagnostics/<directorio-existente>"` para seleccionar una caché de Gradle dentro de diagnósticos; se rechazan rutas externas y modos distintos de `local`. La caché se conserva en el reintento TLS. Reinicia la instancia MCP después de cambiar el código del puente para cargar el contrato actualizado.

## 2. Descubrimiento y ejecución

1. **Buscar:** `search(query)` → lista ranking de herramientas con descripción corta (`N of 99 tools`).
2. **Confirmar contrato:** `get_schema(tools=[...], detail="brief|detailed|full")` → parámetros con tipos y defaults. También resuelve las propias meta-herramientas (`get_schema(["execute","search","get_schema"])`); solo responde `Tools not found` para nombres inexistentes.
3. **Ejecutar:** `execute(code)` con un bloque Python `async`.

### Reglas del sandbox `MontySandboxProvider`

- En `execute` solo existen `call_tool(name, params) -> dict` y la librería estándar del sandbox: **no** hay I/O de disco/red del host ni lectura de archivos.
- **Límite duro:** 50 llamadas `call_tool()` por bloque, `max_feed_duration_secs=600`, `max_memory=100 MB`. Divide auditorías largas en varios `execute` y guarda lo esencial en el resultado.
- Paraleliza comprobaciones independientes con `import asyncio` + `await asyncio.gather(...)`.
- Devuelve siempre un **dict resumen compacto** (booleanos, conteos, rutas, primeros errores). Nunca vuelques logs completos: usa `error_lines`, `matched_lines`, `summary_markers`.
- Los 3 meta-tools **no** son invocables dentro de `execute` (solo las 99 herramientas del bridge). `list_tool_tags()` sí es una herramienta del bridge.
- Valores por defecto conservadores: `check_only=True` y `run_tests=True` en los estudios; los mutantes regeneran activos y tardan más.
- `run_structure_studio(check_only=True)` genera en un directorio temporal y compara el inventario y el NBT descomprimido con los archivos del repositorio. El modo predeterminado genera los archivos del proyecto.

## 3. Enrutador rápido por objetivo

| Objetivo | Herramientas clave | Detalle |
| --- | --- | --- |
| Explorar código, registros, IA/Colonia, Mixins, JMH, repo, tests, anti-drift o métricas | `list_tool_tags`, `get_bridge_health`, `get_bridge_metrics`, `get_repo_status`, `run_bridge_self_tests`, `run_preflight_audit`, `audit_codemode_sync`, `get_registered_content`, `get_hive_ai_overview` (`hive/` + `colony/`), `get_mixin_overview`, `list_gametests`, `list_unit_tests` (`suite_filter`), `list_jmh_benchmarks`, `get_memory_tail`, `search_memory`, `capture_audit_snapshot`, `diff_audit_snapshots`, `clear_bridge_cache` | [references/catalog-and-sandbox.md](references/catalog-and-sandbox.md) |
| Servidor aislado, RCON (`/mycelial colony`, `cycle`, `mind`, `ai perf`, `epigenetics`, `assimilation`, `expedition <status|anchors>`, `audio`, `ai`, `filament`, `verify`), `spark`, MC Pilot, JFR, higiene y reportes | `start_smoke_server`, `start_live_session`, `run_live_scenario` (incl. `colony_and_dialects`, `cycles_and_endgame`, `sinkhole_and_worldgen`, `audio_and_ai`, `hive_cognitive_and_htn`, `epigenetics_and_assimilation`, `expedition_and_anchors`), `get_live_hive_status`, `get_live_colony_status`, `get_live_mind_status`, `get_live_epigenetics_status`, `run_live_verify_scenario` (`26` escenarios), `rcon_command`, `run_rcon_batch`, `run_rcon_verify_suite`, `collect_spark_tps`, `capture_mcpilot_screenshot`, `run_jfr`, `summarize_jfr`, `cleanup_diagnostics`, `get_latest_live_report`, `compare_live_reports`, `stop_live_session` | [references/live-game-lifecycle.md](references/live-game-lifecycle.md) |
| Matriz de tests, calidad y auditorías (394 JUnit, 264 GameTests, 3 suites JMH, 10 modos VisualSmoke, 6 estudios Python) | `validate_skills`, `run_model_studio`, `run_texture_studio`, `run_particle_studio`, `run_sound_studio` v9 (`only`, `changed_only`, `check_baseline`, `update_baseline`), `inspect_sound_event`, `audit_sound_masking`, `run_codex_studio`, `run_structure_studio`, `audit_mod_assets`, `run_gradle_task` (`check`, `jar`, `spotlessApply`/`Check`, `pmdMain`/`Test`, `cpdCheck`/`TestCheck`/`ProductionCheck`, `rewriteDryRun`/`Run`, `archTest`, `isolated_gametests=True`, `gametest_filter=...`, `test_filter=...`, `visual_smoke_mode="default\|dialect\|relic\|weapon\|particle\|expedition\|campaign_*"`, `animation_pair=...`, `gradle_home`, `runJmh`/`runVoxelJmh`/`runPerfJmh`, `jmh_include=...`), `run_clean_slop_check`, `get_latest_quality_report`, `get_latest_gametest_timings`, `run_verify_mod` (`game_test_filter`, `isolated_gametests`, `skip_studios`), `package_dist`, `manage_verify_cache`, `check_visual_regression`, `check_structure_visual_regression`, `read_diagnostic_logs` | [references/test-matrix.md](references/test-matrix.md) y [references/audit-playbooks.md](references/audit-playbooks.md) |
| Diagnosticar fallos, regresiones, calidad anti-slop, Mixins, OpenAL/Bark, Hifas Verlet, DataGen/Compat, Colonia o Ciclos (`/mycelial-diagnostics`) | `collect_diagnostic_bundle`, `diagnose_symptom` (`code_quality`, `audio_efx`, `hyphal_physics`, `datagen_compat`, `colony_dialects`, `mixins_client`, `expeditions_cycles`, `epigenetics_assimilation`, `blockbench_outbreak`, ...), `get_diagnostics_guide`, `list_diagnostic_artifacts`, `run_live_scenario`, `compare_live_reports` | [references/audit-playbooks.md](references/audit-playbooks.md) y [../mycelial-diagnostics/SKILL.md](../mycelial-diagnostics/SKILL.md) |

## 4. Recetas esenciales

La comprobación reproducible de recursos de GitHub Actions comparte `scripts/Verify-Assets.ps1` con `task verify:assets`. Usa el entorno de uv para modelos, texturas y partículas. Para auditorías desde el bridge y para la verificación completa se mantienen los tools de CodeMode. Consulta [Verificación de desarrollo](../../../docs/development-automation.md).

Para revisar una release sin subirla, `run_gradle_task` acepta `publishMods` y fuerza `publishDryRun=true`; no admite propiedades ni opciones que puedan desactivar el modo de simulación. También existe el alias local `task release:dry-run`. Consulta [Preparar una release](../../../docs/releasing.md). La publicación real requiere un comando local explícito y las credenciales correspondientes.

**Preflight inteligente (1 llamada guiada por `git status`) o auditoría paralela explícita:**

```python
# Ruta rápida automática según los archivos modificados (changed | fast | full; include_lint=True añade spotlessCheck + pmdTest):
preflight = await call_tool("run_preflight_audit", {"mode": "changed", "include_gradle": False, "include_lint": False})
```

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

**Iteración local rápida vs batería completa de CI:**

En el día a día local evita duplicar lo que ya valida `.github/workflows/verify.yml` (`build` completo, `237` `@GameTest`, `Verify-Assets.ps1` y suites completas del puente MCP): ejecuta `task verify:quick` (o `run_gradle_task` con `test_filter` / `gametest_filter` + `spotlessApply`) junto con los checks locales que no corren en CI (`codex_studio`, `sound_studio`, `structure_studio`, `runData`, `runVisualSmoke`, RCON, PMD/JMH) cuando toques esa área, y deja la batería completa para CI (o auditorías explícitas):

```python
# Iteración rápida: run_gradle_task({"tasks": ["spotlessApply", "test"], "test_filter": "OpenAlEfxLoopbackTest"})
# Batería completa bajo demanda:
build = await call_tool("run_gradle_task", {
    "tasks": ["runData", "test", "build", "runGameTestServer"],
    "isolated_gametests": True, "no_daemon": True, "max_workers": 1, "timeout_secs": 600,
})
# :pitest filtrado perezosamente vía objects.fileCollection() (reporte en build/reports/pitest/mutations.csv)
return {"ok": build["ok"], "markers": build.get("summary_markers"),
        "errors": build.get("error_lines", [])[:10],
        "junit": await call_tool("get_latest_junit_report", {})}
```

**Sesión viva aislada y siempre cerrada:**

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

## 5. Seguridad operativa

- **Nunca** `/mycelial reset` ni escenarios RCON sobre mundos de usuario: usa `start_smoke_server`/`start_live_session` (directorios `artifacts/diagnostics/live-smoke-*`).
- Cierra siempre con `stop_live_session(cleanup_dir=True)` / `stop_smoke_server`; nunca mates procesos ajenos.
- Las llamadas dentro de `execute` no piden confirmación interactiva: la disciplina de estas reglas es la única barrera, así que no lances comandos destructivos "para probar".
- Tras editar Java/JSON por fuera del bridge, llama `clear_bridge_cache()` (TTL de 30 s) antes de capturar métricas o snapshots.
- Filtra logs con `filter_pattern` (`ERROR|WARN|FAIL|Exception`) en lugar de leer archivos completos.

## 6. Mantenimiento

- Al añadir/renombrar herramientas en `scripts/mcp/server.py` o `scripts/mcp/tools/*.py`, actualiza con `python scripts/mcp/codemode_sync.py --sync` (o `task mcp:sync`) y [references/catalog-and-sandbox.md](references/catalog-and-sandbox.md), y verifica con `validate_skills` + `audit_codemode_sync(strict_tests=True)` + `run_bridge_self_tests()` (`test_live_lifecycle.py` + `test_bridge_unit.py`) y `python scripts/mcp/.venv/Scripts/python.exe scripts/mcp/test_server.py` (`--ci` se ejecuta además automáticamente en `verify.yml`). Los desarrolladores locales pueden activar los Git hooks selectivos `.githooks/` con `task hooks:install`.
- El conteo canónico vive en `get_bridge_health()["tool_count"]` (**99**); `list_tool_tags()` da los grupos semánticos (`meta` 18, `code` 15, `gradle` 13, `lifecycle` 17, `rcon` 14, `mcpilot` 9, `jfr` 3, `diagnostics` 39, `studios` 11, `assets` 3, `structures` 4, `visual` 5, `reports` 8, `skills` 13, `registry` 2, `hive` 5, `observability` 6, `blockbench` 9).
- Fallback por consola **solo** si el servidor no está conectado o al depurar el propio `server.py` (ver `AGENTS.md` §5).

## CodeMode (Ejecución Rápida `24/24`)

- **Despachador universal:** `await call_tool("run_skill_dod", {"skill_name": "<skill>", "dry_run": False})` cubre las `24/24` skills del workspace.
- **Recursos MCP:** `mycelial://skills/mycelial-codemode`, `mycelial://skills`, `mycelial://skills/{skill_name}`, `mycelial://skills/{skill_name}/{document*}`.
