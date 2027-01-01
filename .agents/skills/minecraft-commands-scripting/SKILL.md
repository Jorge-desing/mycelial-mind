---
name: minecraft-commands-scripting
description: >-
  ACTIVA cuando añadas, edites o automatices comandos /mycelial (MycelialCommands,
  MycelialPermissions, suites /mycelial verify), sintaxis /execute, selectores o
  DataComponents 1.21.1, y scripts RCON/Live aislados vía CodeMode (mycelial-mind-dev).
---

# Minecraft Commands & RCON Scripting (Mycelial Mind · 1.21.1)

Usa esta skill para ampliar el árbol Brigadier `/mycelial ...`, añadir nuevas suites `/mycelial verify <escenario>`, configurar permisos `PermissionAPI` (`MycelialPermissions`), escribir comandos `1.21.1` (`/execute`, selectores, `DataComponents [...]`) y automatizar pruebas RCON o sesiones en vivo mediante `mycelial-mind-dev` (`CodeMode`).

## 1. Routing Boundaries

- **Usar cuando:** añadas o modifiques subcomandos en `command/MycelialCommands.java`, helpers en `command/MycelialCommandSupport.java`, nodos en `command/MycelialPermissions.java`, suites `/mycelial verify`, cadenas `/execute` `1.21.1` o scripts RCON/Live en `CodeMode`.
- **Delegar a:**
  - `../mycelial-diagnostics/SKILL.md`: investigación de fallos, profiling `spark`/JFR, lectura de `latest.log` y MC Pilot.
  - `../neoforge-gametest/SKILL.md`: pruebas `@GameTest` in-world (`MycelialGameTestRegistry`).
  - `../neoforge-modding/SKILL.md`: mecánicas Java generales del mod.
- **Reglas de aislamiento y seguridad:**
  - **Prohibido** ejecutar `mcrcon` en bash o apuntar RCON a mundos de usuario. Toda ejecución en vivo corre en sesiones aisladas de `mycelial-mind-dev` (`start_live_session` -> `run_live_scenario` / `rcon_command` -> `stop_live_session(..., cleanup_dir=True)`).

## 2. Arquitectura Real de Comandos (`command/`)

- **Registro:** `MycelialCommands.onRegisterCommands(RegisterCommandsEvent)` en `NeoForge.EVENT_BUS`.
- **Permisos (`MycelialPermissions.java`):** nodos `PermissionAPI` (`PermissionGatherEvent.Nodes`) compatibles con LuckPerms, FTB Ranks, OP nivel 2 y consola/RCON:
  - `mycelialmind.command.status` (`COMMAND_STATUS`, configurable público con `COMMAND_STATUS_PUBLIC`)
  - `mycelialmind.command.admin` (`COMMAND_ADMIN`)
  - `mycelialmind.command.debug` (`COMMAND_DEBUG`)
- **Familias principales de `/mycelial`:**
  - `status`, `query <threat|spore|trauma|assimilation|comparator|edaphic> [pos]` (retorno entero para `/execute store result`), `reset`, `stimulus`, `verify <27 suites|all>` (incl. `epigenetics`, `assimilation` y `edaphic_propagation`, con `SuggestionProvider` en `MycelialCommandSupport`)
  - `epigenetics <status|set|reset>`, `assimilation <status|set|purify|decay|scan>`
  - `filament`, `cycle <status|abort|reset|start>`, `homeostasis <status|stress|sedate>`
  - `audio <status|test>`, `worldgen audit`, `symbiosis <status|clear|grant>`
  - `diplomacy`, `schism`, `habits`, `routes`
  - `ai <trace|profile|pause|signal|cortex|plan|perf|squad|htn>`, `mind <status|predict>`
  - `campaign`, `colony <status|spawn|upgrade|biomass|raid|reset>`, `expedition <status|directive|siege|anchors>`

## 3. Automatización RCON y Sesiones Live vía `CodeMode`

En `mycelial-mind-dev` (`execute`), usa las herramientas nativas en lugar de scripts `.sh`:
- **Comandos puntuales / lotes:** `rcon_command(cmd="mycelial status")`, `run_rcon_batch(commands=[...])`, `run_rcon_verify_suite(suite="...")`.
- **Telemetría viva:** `get_live_hive_status()`, `get_live_colony_status()`, `get_live_mind_status()`.
- **Sesiones aisladas completas:** `start_live_session` -> `run_live_scenario(preset=...)` (`progression_ramp`, `swarm_load`, `diplomacy_and_memory`, `homeostasis_and_dimension`, `colony_and_dialects`, `cycles_and_endgame`, `sinkhole_and_worldgen`, `audio_and_ai`, `hive_cognitive_and_htn`, `full_smoke_matrix`, `custom`) -> `stop_live_session(..., cleanup_dir=True)`, y `compare_live_reports`.

## 4. Playbooks y Referencias `1.21.1`

- [references/command-blueprints.md](references/command-blueprints.md): paso a paso para añadir subcomandos `/mycelial`, nuevas suites `/mycelial verify`, nodos `MycelialPermissions` y scripts `CodeMode` RCON/Live.
- [references/vanilla-1211-cheatsheet.md](references/vanilla-1211-cheatsheet.md): sintaxis exacta `1.21.1` de `/execute`, selectores y `DataComponents [...]`.

## 5. Definition of Done

Atajo directo vía `CodeMode`: `run_commands_dod(verify_suite="...")` (rápido por defecto; añade `include_gradle=True` si modificaste `MycelialCommands` / `MycelialPermissions`).

1. Si añadiste o modificaste nodos en `MycelialPermissions`, verifica las claves `permission.mycelialmind.*` en `en_us.json`/`es_es.json` y ejecuta `NeoForgeNativeIntegrationTest`.
2. Ejecuta `run_gradle_task(["spotlessApply", "pmdMain", "pmdTest", "compileJava", "test"])`.
3. Si añadiste un subcomando o suite `/mycelial verify`, pruébalo vía `rcon_command` / `run_rcon_verify_suite` en una sesión aislada y ciérrala con `stop_live_session(..., cleanup_dir=True)`.

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/minecraft-commands-scripting`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "minecraft-commands-scripting"})` (alias retrocompatible: `run_commands_dod`).
