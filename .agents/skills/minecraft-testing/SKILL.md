---
name: minecraft-testing
description: >-
  ACTIVA cuando elijas capa de prueba o escribas/depures QA headless en Mycelial Mind:
  JUnit 5/6 (src/test/java), ArchUnit (MycelialArchitectureTest), DataGenIntegrityTest,
  ModCompatTest, MixinInfrastructureTest, Pitest, benchmarks JMH (src/jmh/java) y suites
  unittest de Studios Python. Delega @GameTest in-world a neoforge-gametest.
---

# Minecraft Testing & Headless QA Strategy (Mycelial Mind)

Usa esta skill para elegir la capa de prueba adecuada en **futuras funciones y cambios existentes**, diseñar y mantener pruebas unitarias headless (`src/test/java`, `28` archivos / `378` tests en `28` suites XML), reglas `ArchUnit`, integridad DataGen/compatibilidad, mutación `pitest`, microbenchmarks JMH (`src/jmh/java`, `20` `@Benchmark`) y suites Python de los studios.

## 1. Routing Boundaries

- **Usar cuando:** necesites decidir en qué capa probar una futura función, ampliar una de las suites JUnit existentes, añadir reglas en `MycelialArchitectureTest`, verificar `DataGenIntegrityTest` / `ModCompatTest` / `MixinInfrastructureTest`, ejecutar `pitest`, benchmarks JMH o auditar suites vía `CodeMode`.
- **Puerta de valor (`.agents/rules/mod-vision-and-originality.md`):** cada prueba nueva debe verificar comportamiento real y emergente (no *getters* triviales ni pruebas vacías; `pmdTest` aplica `UnitTestShouldIncludeAssert`).
- **Delegar a:**
  - `../neoforge-gametest/SKILL.md`: todo lo relativo a `@GameTest` (`232` tests en `67` batches en `MycelialGameTestRegistry`), `MycelialGameTestSupport`, RCON (`/mycelial verify`), MC Pilot, `runVisualSmoke` y `runHiveLifecycleSmoke`.
  - `../neoforge-modding/SKILL.md`: implementación de producción y *feature blueprints* en NeoForge `21.1.267`.
  - `../mycelial-codemode/SKILL.md`: playbooks completos de `mycelial-mind-dev` (`execute`).
  - `../clean-slop/SKILL.md`: formateo y análisis estático (Spotless, PMD `pmdMain`/`pmdTest`, CPD, OpenRewrite).

## 2. Matriz de Selección de Capa de Prueba

| Capa | Qué valida | Entorno / Bootstrap | Ubicación |
| --- | --- | --- | --- |
| **JUnit Headless** | Matemáticas, algoritmos IA, códec puro, lógica de UI, parsers | JVM JDK 21 sin `ModLauncher`/`FML` | `src/test/java/com/alex/mycelialmind/` |
| **ArchUnit (`archTest`)** | Cero `net.minecraft.client.*` en común, aislamiento `compat/*` | Bytecode `build/classes/java/main` | `MycelialArchitectureTest.java` |
| **DataGen & Compat** | Cero solapamientos `generated` vs `main`, 100% cobertura, DataMaps, packs | JUnit sobre recursos y registros puros | `DataGenIntegrityTest`, `ModCompatTest`, `NeoForgeNativeIntegrationTest` |
| **NeoForge `@GameTest`** | Bloques, entidades, IA viva, chunks, mixins, recetas in-world | `GameTestServer` aislado (`-PisolatedGameTests=true`) | `src/main/java/com/alex/mycelialmind/test/` (`../neoforge-gametest/SKILL.md`) |
| **Studios Python** | Motores procedurales de modelos (`63`), texturas (`42`), partículas (`6`), sonido v9 (`25`), códice (`5`) | `unittest` Python | `scripts/*_studio/tests/` |
| **JMH** | Regresiones de rendimiento en `HomeostasisMap`, `VoxelVisited`, `util/perf/` | JMH fork aislado (`runPerfJmh`/`runJmh`) | `src/jmh/java/com/alex/mycelialmind/` |
| **Pitest** | Calidad de aserciones JUnit por mutación | Gradle `pitest` bajo demanda | `build.gradle` (`pitest`) |

Consultar [references/test-layouts.md](references/test-layouts.md) para el mapa de directorios y [references/test-recipes.md](references/test-recipes.md) para el catálogo completo de las suites existentes y recetas de scaffolding por tipo de futura función.

## 3. Reglas Críticas de JUnit Headless (`src/test/java`)

- **Sin bootstrap completo de Minecraft:** `:test` corre con `maxParallelForks = 1` y `MinecraftClinitWarmupListener` sin arrancar `FML`.
  - **Prohibido** referenciar en tests unitarios clases cuya carga estática dispare `BuiltInRegistries.<clinit>` (`ModItems`, `ModBlocks`, `ModDataComponents`, `ModMemoryTypes`, `MycelialMob`, subclases de `Entity`/`PartEntity`) o clases `net.minecraft.client.*` con dependencias OpenGL/Minecraft activas.
  - Extrae la lógica pura a helpers de dominio (`AdaptiveDropSpec`, `EvolutionRank`, `SynapticCommandSystem`, `HiveBrainScheduler`, `MycelialClientConfig`, etc.) y prueba las entidades/`ItemStack` reales en `@GameTest`.
- **Configuración headless:** usa `MycelialConfig.readDoubleSafe` / `readIntSafe` / `readBooleanSafe` para obtener defaults seguros sin cargar `ModConfigSpec`.
- **Aserciones obligatorias (`pmdTest`):** todo `@Test` debe incluir aserciones reales (`UnitTestShouldIncludeAssert`). Prohibido crear tests vacíos o que solo ejerciten *getters* triviales.
- **Ampliar antes de crear:** revisa las suites mapeadas en [references/test-recipes.md](references/test-recipes.md) para ampliar la del módulo correspondiente; si refactorizas o borras código en `src/main`, actualiza o elimina sus tests en la misma pasada.
- **Muestreo con `RandomSource.create(seed)`:** nunca reinicialices `RandomSource.create(seed)` dentro de un bucle `1..N` (el primer `nextFloat()` colapsa cerca de `~0.73`); instancia un único `RandomSource` antes del bucle.

## 4. ArchUnit, DataGen Integrity, Pitest & JMH

- **`MycelialArchitectureTest`:** usa `importModClasses()` (`build/classes/java/main`) y listas prefiltradas en `@BeforeAll` (`compatClasses`, `nonCompatClasses`, `nonMixinClasses`, `nonDatagenClasses`, `nonGameTestClasses`), además de exigir que todo `PacketDistributor.sendToPlayer(...)` pase por `ModNetworking.sendToPlayerIfReady`/`sendToAllReady`/`sendToPlayersInLevelReady`. Mantén este patrón si añades reglas.
- **`DataGenIntegrityTest`:** verifica cobertura `100%` bloques -> blockstate/loot e ítems -> item_model, validez JSON y `0` duplicados entre `src/generated/resources/` y `src/main/resources/`. Ejecuta `runData` antes si modificaste providers.
- **JMH (`src/jmh/java`):** ejecuta con filtro (`jmh_include="HomeostasisMap"`) para evitar suites largas innecesarias.
- **Pitest:** se carga perezosamente solo al invocar la tarea `pitest`; inspecciona el reporte con `get_latest_pitest_report()`.

## 5. Definition of Done vía FastMCP `CodeMode` (`mycelial-mind-dev`)

Atajo directo: `run_testing_dod()` (inventario/reporte/deslop en `<10s`; pasa `include_gradle=True, test_filter="..."` para ejecutar Gradle) o el bloque completo:

En lugar de scripts `.sh` o comandos sueltos, usa `mycelial-mind-dev` (`execute`):

```python
pre = await call_tool("run_preflight_audit", {"mode": "changed"})
units = await call_tool("list_unit_tests", {"suite_filter": "Hive"})
res = await call_tool("run_gradle_task", {
    "tasks": ["spotlessApply", "pmdTest", "archTest", "test"],
    "test_filter": "*Hive*",
})
report = await call_tool("get_latest_junit_report", {})
```

- **Otros tools útiles:** `list_gametests`, `list_jmh_benchmarks`, `run_model_studio(check_only=True)`, `run_texture_studio(check_only=True)`, `run_particle_studio(check_only=True)`, `run_sound_studio(check_only=True)`, `run_codex_studio(check_only=True)`, `run_verify_mod`.
- **Fallback CLI (solo si `mycelial-mind-dev` no está disponible):**
  ```powershell
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
  .\gradlew.bat spotlessApply pmdTest archTest test --console=plain --max-workers=1
  ```

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/minecraft-testing`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "minecraft-testing"})` (alias retrocompatible: `run_testing_dod`).
