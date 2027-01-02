---
name: mycelial-diagnostics
description: >-
  ACTIVA cuando diagnostiques crashes, lag, TPS/MSPT, desincronizaciones, fallos
  visuales, de red o audio de Mycelial Mind usando GameTest, RCON, MC Pilot,
  spark, Observable, JFR y diagnose_symptom / collect_diagnostic_bundle.
---

# Diagnóstico de Mycelial Mind

Consulta primero `mycelial://memory/summary` + `mycelial://memory/tail` (o `get_memory_tail(include_summary=True)` / `search_memory(...)`) y verifica el estado actual de código, procesos y artefactos. Usa prioritariamente FastMCP `CodeMode` (`mycelial-mind-dev`, ver `../mycelial-codemode/SKILL.md`). Para escribir GameTests, consulta `../neoforge-gametest/SKILL.md`.

- **Herramientas y escenarios por síntoma:** [references/herramientas-y-escenarios.md](references/herramientas-y-escenarios.md)
- **Playbooks de partículas, límites, expediciones y JMH:** [references/playbooks.md](references/playbooks.md)

## Flujo (Integrado con FastMCP `CodeMode`)

1. **Delimitar y preservar:** invoca `collect_diagnostic_bundle()`, `read_diagnostic_logs()`, `list_java_processes()` y `smoke_server_status()` antes de reiniciar nada. No ejecutes comandos de reset sobre partidas del usuario.
2. **Reproducir y aislar:** elige el mínimo escenario que falle y usa sesiones aisladas con `start_smoke_server()` o `start_live_session()` en `artifacts/diagnostics/live-smoke-*`. Separa servidor, sincronización, UI, worldgen y rendimiento.
3. **Escoger pruebas por síntoma:** consulta `diagnose_symptom(symptom)` o [references/herramientas-y-escenarios.md](references/herramientas-y-escenarios.md). GameTest valida lógica de mundo; RCON (`get_live_hive_status`, `run_live_verify_scenario`) valida servidor; MC Pilot/cliente verifica UI; `check_visual_regression` / `check_structure_visual_regression` validan imagen; `spark`/Observable localizan coste de ticks; `run_jfr`/`summarize_jfr` investigan JVM e hilos.
4. **Formular hipótesis y medir:** en rendimiento usa `run_live_scenario(preset=..., capture_perf=True, enable_diagnostics=True)` y compara A/B con `compare_live_reports(before_path, after_path)` con la misma semilla, configuración y población.
5. **Corregir y verificar:** toma `capture_audit_snapshot("before")`, añade test de regresión cuando sea posible, aplica el cambio, llama `clear_bridge_cache()` si editaste archivos fuera del bridge, repite la reproducción y verifica el delta con `diff_audit_snapshots("before", "after")`.
6. **Cerrar con evidencia:** documenta pasos, comandos, resultados, rutas a logs/reportes (`artifacts/diagnostics/live-reports/`), causa sustentada y pendientes. Detén sesiones con `stop_live_session(cleanup_dir=True)` / `stop_smoke_server(cleanup_dir=True)` y anexa el hallazgo a `MEMORY.md`.

## Resumen de Smokes Frecuentes

- **Partículas:** `runVisualSmoke -PparticleVisualSmoke=true` (`particle_gallery_644.png` / `652.png`).
- **Estructuras:** `runStructureVisualSmoke` (`8` vistas + `structure_smoke_meta.json`).
- **Expediciones/Campaña:** `runVisualSmoke -PexpeditionVisualSmoke=true` (ver flags de recarga y campaña en [references/playbooks.md](references/playbooks.md)).
- **GameTests aislados:** `runGameTestServer -PisolatedGameTests=true`.
- **Worldgen (4 dimensiones):** `/mycelial worldgen audit` y `get_latest_worldgen_audit()`.

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/mycelial-diagnostics`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "mycelial-diagnostics"})` (o `diagnose_symptom`, `collect_diagnostic_bundle`, `read_diagnostic_logs`, `run_jfr`).
