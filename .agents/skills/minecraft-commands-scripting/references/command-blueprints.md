# Command & Scripting Blueprints (Mycelial Mind)

Usa estos playbooks al extender `/mycelial` o automatizar escenarios RCON/Live para futuras funciones.

## 1. Añadir un Nuevo Subcomando `/mycelial <familia>`

1. **Árbol Brigadier (`MycelialCommands.java`):**
   - Añade el nodo en `MycelialCommands.register(CommandDispatcher<CommandSourceStack>)` protegiendo la rama con `.requires(source -> MycelialPermissions.hasPermission(source, MycelialPermissions.COMMAND_ADMIN))` (o `COMMAND_STATUS` / `COMMAND_DEBUG` según corresponda).
   - **Compatibilidad RCON / consola:** evita depender ciegamente de `source.getPlayerOrException()` salvo en acciones estrictamente ligadas al jugador que ejecuta; cuando sea posible, acepta coordenadas `BlockPosArgument` o jugador objetivo explícito y usa `source.getLevel()` para funcionar desde RCON.
   - Reutiliza `MycelialCommandSupport.java` para formateo, búsqueda de entidades/bloques y resolución de argumentos.
2. **Permisos (`MycelialPermissions.java`):**
   - Si creas un `PermissionNode<Boolean>` nuevo, regístralo en `onGatherPermissions(PermissionGatherEvent.Nodes)`, añade sus traducciones `permission.mycelialmind.*` en `en_us.json`/`es_es.json` y cúbrelo en `NeoForgeNativeIntegrationTest.java`.

## 2. Añadir una Nueva Suite `/mycelial verify <nombre>`

1. **Diseño determinista y reversible:**
   - Registra el literal dentro de la rama `verify` en `MycelialCommands.java` e inclúyelo en `/mycelial verify all` si aplica a la matriz general.
   - Captura bloques modificados con `SavedBlock` (`MycelialCommandSupport`) y restaura terreno, entidades de prueba y estado global (`HiveMindSavedData`) en bloque `try/finally`.
   - Devuelve resultados claros por paso (`VerifyCheck`) y código de retorno Brigadier `> 0` solo en éxito (`0` si falla alguna aserción).
2. **Integración `CodeMode`:** verifica que `run_rcon_verify_suite(suite="<nombre>")` en `mycelial-mind-dev` ejecuta y reporta la nueva suite correctamente.

## 3. Plantilla de Automatización RCON/Live en `CodeMode` (`execute`)

```python
async def main():
    session = await call_tool("start_live_session", {"profile": "smoke"})
    try:
        batch = await call_tool("run_rcon_batch", {
            "commands": [
                "mycelial status",
                "mycelial worldgen audit",
            ]
        })
        scenario = await call_tool("run_live_scenario", {"preset": "hive_cognitive_and_htn"})
        return {"session": session, "batch": batch, "scenario": scenario}
    finally:
        await call_tool("stop_live_session", {"cleanup_dir": True})

return await main()
```

Cierra **siempre** la sesión aislada en `finally` con `cleanup_dir=True` para no dejar procesos ni directorios temporales en `artifacts/`.
