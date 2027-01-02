---
name: neoforge-gametest
description: >-
  ACTIVA cuando escribas, depures o ejecutes pruebas @GameTest in-world en
  Mycelial Mind (NeoForge 21.1.267 / 1.21.1, MycelialGameTestRegistry,
  runGameTestServer, runHiveLifecycleSmoke). NO usar para JUnit headless o
  ArchUnit (usa minecraft-testing).
---

# NeoForge GameTest & Runtime Verification Workflow

Para síntomas y pruebas visuales/rendimiento, consulta `../mycelial-diagnostics/SKILL.md`. Para JUnit/ArchUnit/Pitest/JMH headless, usa `../minecraft-testing/SKILL.md`; para contratos de producción NeoForge 1.21.1, `../neoforge-modding/SKILL.md`.

- **Trampas NeoForge 21.1.267, DataGen integral, notas de batches y MC Pilot/spark/Observable/JFR:** [references/batches-and-patterns.md](references/batches-and-patterns.md)

## 1. Convenciones en la Suite Modular (`src/main/java/com/alex/mycelialmind/test/`)

- **7 clases registradas por `MycelialGameTestRegistry`:** `MycelialGameTests`, `EntityAiAndCombatGameTests`, `ColonyAndDialectsGameTests`, `WorldgenAndOutbreakGameTests`, `HomeostasisAndHyphalGameTests`, `PostMatriarchExpeditionGameTests` y `NeoForgeWave4GameTests`.
- **Sin `@GameTestHolder`:** usar solo `@PrefixGameTestTemplate(false)` y declarar `templateNamespace = MycelialMind.MODID` en cada `@GameTest(...)` en una sola línea (NeoForge `21.1.267` auto-registra `@GameTestHolder` tras `RegisterGameTestsEvent`, anulando el filtrado).
- **Filtrado y sharding:** `-PgameTestFilter=<tokens>` (batch, Clase, método o `*`, case-insensitive; lanza `IllegalArgumentException` si no coincide), `-PgameTestShard=<i>/<n>` y `-PgameTestDir=<ruta>`.
- **Aislamiento sobre `template = "mycelialmind:empty"`:**
  - Los batches comparten el Overworld; estructuras amplias van en su propia banda `Y` (`10`/`120`/`180`) y con `batch` dedicado.
  - Si se mueven/spawnean entidades fuera de `0..2`, usa `MycelialGameTestSupport.forceArenaChunks(helper, minBlockX, maxBlockX, minBlockZ, maxBlockZ)` (offsets en bloques; precarga el anillo `5x5` con `pollTask()` acotado) y asegúrate de que cubra `[center ± radius]` de cualquier `entityChunksReady(level, center, radius)` posterior. Libera siempre con `releaseArenaChunks(...)`.
  - Resetea estado global (`MycelialGameTestSupport.resetHive(level)`) si la prueba toca `HiveMindSavedData`.
  - Usa `MycelialConfig.read*Safe` para lógica pura compartida con JUnit (`MigratedGameTestLogicTest`).
  - Pruebas de `outbreak_*` que usen `tryReserve*`/`clearAll()` requieren `batch` dedicado.
  - En pruebas de adaptación calcula el estímulo a partir de los umbrales activos y del multiplicador (`stimulusForScore`).
- **Lifecycle smoke:** cuando un cambio afecte estado estático de la colmena o descarga de mundos, ejecuta `./gradlew.bat runHiveLifecycleSmoke --no-daemon` con JDK 21 y confirma `HiveLifecycleSmoke PASSED`.

## 2. Validación vía FastMCP `CodeMode` (`mycelial-mind-dev`) y JDK 21

Usa siempre `run_verify_mod` y `run_gradle_task` vía `execute` cuando `mycelial-mind-dev` esté conectado:

```python
await call_tool("run_verify_mod", {
    "include_server_smoke": True,
    "include_visual_smoke": True,
    "no_daemon": False,
})
```

Fallback por consola en Windows (JDK 21 obligatorio):
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
.\gradlew.bat runGameTestServer -PisolatedGameTests=true --console=plain --max-workers=1
.\gradlew.bat test --console=plain
.\gradlew.bat build --console=plain
```

Para terreno rápido en `@GameTest`, usa `homeostasisTestPos(..., slot * 64)` y `level.setBlock(..., 18)` (o `MycelialGameTestSupport.fillBlocks`/`fillPlatform`/`clearAirBox`).

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/neoforge-gametest`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "neoforge-gametest", "include_gametests": True, "test_filter": "..."})` (o `list_gametests()`, `get_latest_gametest_timings()`).
