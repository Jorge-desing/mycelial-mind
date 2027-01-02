---
name: mycelial-codemode
description: >-
  ACTIVA cuando operes, audites o amplíes FastMCP CodeMode (mycelial-mind-dev)
  en scripts/mcp/: descubrimiento con search/get_schema, sandbox Monty en
  execute (50 llamadas, 600 s, 100 MB), las 99 herramientas del bridge (NeoForge
  21.1.267, Colonia Soberana/Dialectos, Ciclos, Expediciones, HiveBrain, Mixins,
  JMH, Sound Studio v9, anti-drift y preflight inteligente), matriz de 399 JUnit / 264 GameTests, ciclo servidor+cliente aislado, auditorías y fallback.
---

# Guía Maestra de FastMCP `CodeMode` (`mycelial-mind-dev`)

`scripts/mcp/server.py` (**FastMCP 4.2.1+** + `CodeMode`/`MontySandboxProvider`, modularizado en `scripts/mcp/tools/{meta,skills,code,studios,gradle_tools,diagnostics,rcon,mcpilot,live_sessions,blockbench}.py`) expone **99 herramientas** detrás de `search`, `get_schema` y `execute` ([codemode-first.md](../../rules/codemode-first.md)).

- **Enrutador, recetas paralelas, sesiones vivas y tags:** [references/audit-and-tools.md](references/audit-and-tools.md)
- **Equivalencias CLI a CodeMode:** [references/equivalences.md](references/equivalences.md)
- **Catálogo y sandbox:** [references/catalog-and-sandbox.md](references/catalog-and-sandbox.md)
- **Ciclo de juego en vivo:** [references/live-game-lifecycle.md](references/live-game-lifecycle.md)
- **Matriz de tests y playbooks:** [references/test-matrix.md](references/test-matrix.md) | [references/audit-playbooks.md](references/audit-playbooks.md)

## 1. Conexión, Salud y Coexistencia

- **Montaje:** `.mcp.json` declara `mycelial-mind-dev` (`scripts/mcp/.venv/Scripts/python.exe` -> `scripts/mcp/server.py`). Setup y registro en [scripts/mcp/README.md](../../../scripts/mcp/README.md).
- **Autocomprobación:** `get_bridge_health()` devuelve `ok=true`, `tool_count=99`, `gradle_lock`, `restart_recommended` e `instance_id`/`instance_pid`.
- **Bloqueo Gradle compartido:** `run_gradle_task` y `run_verify_mod` coordinan `artifacts/diagnostics/.tmp/gradle.lock` (`lock_wait_secs=30`). Reinicia la instancia MCP tras modificar `scripts/mcp/`.

## 2. Descubrimiento y Reglas del Sandbox (`MontySandboxProvider`)

1. `search(query)` -> ranking de herramientas (`N of 99 tools`).
2. `get_schema(tools=[...], detail="brief|detailed|full")` -> parámetros y defaults.
3. `execute(code)` -> bloque Python `async` con `call_tool(name, params) -> dict` (sin I/O de disco/red del host).
- **Límite duro:** `50` llamadas `call_tool()`, `600 s`, `100 MB`. Paraleliza con `asyncio.gather(...)` y devuelve siempre un `dict` resumen compacto.
- Los 3 meta-tools (`search`, `get_schema`, `execute`) no son invocables dentro de `execute` (solo las 99 herramientas del bridge).
- **Recursos MCP de solo lectura (10):** `mycelial://bridge/{health,tools,tags}`, `mycelial://repo/status`, `mycelial://mixins/overview`, `mycelial://memory/summary`, `mycelial://memory/tail`, `mycelial://skills`, `mycelial://skills/{skill_name}` y `mycelial://skills/{skill_name}/{document*}`.
- Valores por defecto conservadores: `check_only=True` y `run_tests=True` en estudios (`run_structure_studio(check_only=True)` valida en dir temporal).

## 3. Preflight Rápido y Seguridad

```python
preflight = await call_tool("run_preflight_audit", {"mode": "changed", "include_gradle": False, "include_lint": False})
```

- **Nunca** ejecutes `/mycelial reset` ni escenarios RCON sobre mundos de usuario: usa `start_smoke_server` / `start_live_session` y cierra siempre con `stop_live_session(cleanup_dir=True)`.
- Tras editar Java/JSON por fuera del bridge, llama `clear_bridge_cache()` (TTL 30 s).
- Al cambiar herramientas en `scripts/mcp/`, ejecuta `python scripts/mcp/codemode_sync.py --sync` (o `task mcp:sync`) y valida con `validate_skills`, `audit_codemode_sync(strict_tests=True)`, `run_bridge_self_tests()` y `scripts/mcp/.venv/Scripts/python.exe scripts/mcp/test_server.py`.
- El conteo canónico vive en `get_bridge_health()["tool_count"]` (**99**); matriz actual (399 JUnit, 264 GameTests, 3 suites JMH) y `list_tool_tags()` da los grupos semánticos (`meta` 18, `code` 15, `gradle` 13, `lifecycle` 17, `rcon` 14, `mcpilot` 9, `jfr` 3, `diagnostics` 39, `studios` 11, `assets` 3, `structures` 4, `visual` 5, `reports` 8, `skills` 13, `registry` 2, `hive` 5, `observability` 6, `blockbench` 9).
- Fallback por consola **solo** si `mycelial-mind-dev` no está conectado o al depurar `server.py`.

## CodeMode (Ejecución Rápida `24/24`)

- **Despachador universal:** `await call_tool("run_skill_dod", {"skill_name": "<skill>", "dry_run": False})` cubre las `24/24` skills.
- **Recursos MCP:** `mycelial://skills/mycelial-codemode`, `mycelial://skills`, `mycelial://skills/{skill_name}`, `mycelial://skills/{skill_name}/{document*}`.
