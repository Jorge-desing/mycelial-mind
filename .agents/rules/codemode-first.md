---
trigger: always_on
description: Política obligatoria para usar FastMCP CodeMode (mycelial-mind-dev) al auditar todas las suites, explorar el mod y operar el juego Minecraft/NeoForge
---

# Política Obligatoria: FastMCP `CodeMode` (`mycelial-mind-dev`)

Cuando **`mycelial-mind-dev`** ([scripts/mcp/server.py](file:///c:/Users/Alex/Documents/Mod%20Minecraft/scripts/mcp/server.py)) esté conectado, **usa siempre FastMCP `CodeMode` (`search`, `get_schema`, `execute`) para auditar suites, inspeccionar registros/activos y operar Minecraft/NeoForge** en vez de lanzar scripts manuales por consola. Guía completa: [.agents/skills/mycelial-codemode/SKILL.md](file:///c:/Users/Alex/Documents/Mod%20Minecraft/.agents/skills/mycelial-codemode/SKILL.md) y tabla de equivalencias en [references/equivalences.md](file:///c:/Users/Alex/Documents/Mod%20Minecraft/.agents/skills/mycelial-codemode/references/equivalences.md).

## 1. Operación en `execute` (`MontySandboxProvider`)
- Clientes MCP activos (`.mcp.json` en raíz, Antigravity y Codex): cada cliente lanza su propio proceso `stdio` (`get_bridge_health()` los distingue por `instance_id`/`instance_pid`); no lances `run_gradle_task` ni `run_verify_mod` en paralelo desde dos clientes.
- Invoca con `await call_tool("nombre", {...})` (devuelven `dict`); paraleliza checks independientes con `asyncio.gather(...)`.
- Límite duro por `execute()`: **50 `call_tool()`**, **600 s** y **100 MB**. Sin I/O de disco/red directo; devuelve un `dict` resumen compacto.

## 2. Operación en vivo, auditoría y cumplimiento
- **Sesión aislada (`start_smoke_server` / `start_live_session`):** nunca usar mundos de usuario; cierra siempre con `stop_live_session(..., cleanup_dir=True)`.
- **Ciclo de vida de Blockbench Desktop (`localhost:3000/bb-mcp`):** ábrelo únicamente cuando necesites inspección visual, capturas o edición en vivo (`auto_launch=True` o `blockbench_launch`), y ciérralo siempre al finalizar la tarea si ya no se necesita (`Stop-Process -Name Blockbench`, confirmando `0` procesos y puerto `3000` libre) para liberar RAM/GPU.
- **Receta estándar de cierre:** ver §4 de [SKILL.md](../skills/mycelial-codemode/SKILL.md) (`run_preflight_audit(mode="changed")` o `asyncio.gather(...)` con estudios + `audit_mod_assets` + `run_verify_mod`).
- **Cumplimiento y fallback:** (1) encadena descubrimiento + ejecución en un solo `execute`; (2) usa `search`/`get_schema` bajo demanda; (3) tras editar `scripts/mcp/server.py`, valida con `scripts/mcp/.venv/Scripts/python.exe scripts/mcp/test_server.py`; (4) usa `.bat`/`.ps1`/`.py` directos por consola **solo** si `mycelial-mind-dev` no está conectado o al depurar `server.py`.
