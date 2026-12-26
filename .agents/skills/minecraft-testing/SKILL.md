---
name: minecraft-testing
description: >-
  Estrategia integral de pruebas automatizadas y QA headless en Mycelial Mind
  (JUnit 5/6 sin bootstrap, ArchUnit, DataGenIntegrityTest, Pitest, JMH y suites
  unittest de Studios Python) con enrutamiento a CodeMode y neoforge-gametest.
---

# Minecraft Testing & Headless QA Strategy (Mycelial Mind)

Usa esta skill para elegir la capa de prueba adecuada, diseñar y mantener pruebas unitarias headless (`src/test/java`), reglas de arquitectura (`ArchUnit`), integridad DataGen/compatibilidad, pruebas de mutación (`pitest`), microbenchmarks JMH (`src/jmh/java`) y suites Python de los studios.

## 1. Routing Boundaries

- **Usar cuando:** necesites decidir en qué capa probar un cambio, escribir o depurar tests JUnit headless, reglas `MycelialArchitectureTest`, `DataGenIntegrityTest`, `ModCompatTest`, `NeoForgeNativeIntegrationTest`, `pitest`, benchmarks JMH o ejecutar auditorías de suites.
- **Delegar a:**
  - `../neoforge-gametest/SKILL.md`: todo lo relativo a `@GameTest` (`232` tests en `67` batches en `MycelialGameTestRegistry`), `MycelialGameTestSupport`, RCON (`/mycelial verify`), MC Pilot, `runVisualSmoke` y `runHiveLifecycleSmoke`.
  - `../neoforge-modding/SKILL.md`: implementación de producción en NeoForge `21.1.267`.
  - `../mycelial-codemode/SKILL.md`: playbooks completos de `mycelial-mind-dev` (`execute`).
  - `../clean-slop/SKILL.md`: formateo y análisis estático (Spotless, PMD `pmdMain`/`pmdTest`, CPD, OpenRewrite).

## 2. Matriz de Selección de Capa de Prueba

| Capa | Qué valida | Entorno / Bootstrap | Ubicación |
| --- | --- | --- | --- |
| **JUnit Headless** | Matemáticas, algoritmos IA, códec puro, lógica de UI, parsers | JVM JDK 21 sin `ModLauncher`/`FML` | `src/test/java/com/alex/mycelialmind/` |
| **ArchUnit (`archTest`)** | Cero `net.minecraft.client.*` en común, aislamiento `compat/*` | Bytecode `build/classes/java/main` | `MycelialArchitectureTest.java` |
| **DataGen & Compat** | Cero solapamientos `generated` vs `main`, 100% cobertura, DataMaps, packs | JUnit sobre recursos y registros puros | `DataGenIntegrityTest`, `ModCompatTest`, `NeoForgeNativeIntegrationTest` |
| **NeoForge `@GameTest`** | Bloques, entidades, IA viva, chunks, mixins, recetas in-world | `GameTestServer` aislado (`-PisolatedGameTests=true`) | `src/main/java/com/alex/mycelialmind/test/` (`../neoforge-gametest/SKILL.md`) |
| **Studios Python** | Motores procedurales de modelos, texturas, partículas, sonido v9, códice | `unittest` Python | `scripts/*_studio/tests/` |
| **JMH** | Regresiones de rendimiento en `HomeostasisMap`, `VoxelVisited`, `util/perf/` | JMH fork aislado (`runPerfJmh`/`runJmh`) | `src/jmh/java/com/alex/mycelialmind/` |
| **Pitest** | Calidad de aserciones JUnit por mutación | Gradle `pitest` bajo demanda | `build.gradle` (`pitest`) |

Consultar [references/test-layouts.md](references/test-layouts.md) para el mapa completo de archivos y convenciones.

## 3. Reglas Críticas de JUnit Headless (`src/test/java`)

- **Sin bootstrap completo de Minecraft:** `:test` corre con `maxParallelForks = 1` y `MinecraftClinitWarmupListener` sin arrancar `FML`.
  - **Prohibido** referenciar en tests unitarios clases cuya carga estática dispare `BuiltInRegistries.<clinit>` (`ModItems`, `ModBlocks`, `ModDataComponents`, `ModMemoryTypes`, `MycelialMob`, subclases de `Entity`/`PartEntity`) o clases `net.minecraft.client.*` con dependencias OpenGL/Minecraft activas.
  - Extrae la lógica pura a helpers de dominio (`AdaptiveDropSpec`, `EvolutionRank`, `SynapticCommandSystem`, `HiveBrainScheduler`, `MycelialClientConfig`, etc.) y prueba las entidades/`ItemStack` reales en `@GameTest`.
- **Configuración headless:** usa `MycelialConfig.readDoubleSafe` / `readIntSafe` / `readBooleanSafe` para obtener defaults seguros sin cargar `ModConfigSpec`.
- **Aserciones obligatorias (`pmdTest`):** todo `@Test` debe incluir aserciones reales (`UnitTestShouldIncludeAssert`). Prohibido crear tests vacíos o que solo ejerciten *getters* triviales.
- **Ampliar antes de crear:** antes de crear una clase `*Test.java` nueva, revisa las `32` suites existentes en `src/test/java` para ampliar la del módulo correspondiente; si refactorizas o borras código en `src/main`, actualiza o elimina sus tests en la misma pasada.
- **Muestreo con `RandomSource.create(seed)`:** nunca reinicialices `RandomSource.create(seed)` dentro de un bucle `1..N` (el primer `nextFloat()` colapsa cerca de `~0.73`); instancia un único `RandomSource` antes del bucle.

## 4. ArchUnit, DataGen Integrity, Pitest & JMH

- **`MycelialArchitectureTest`:** usa `importModClasses()` (`build/classes/java/main`) y listas prefiltradas en `@BeforeAll` (`compatClasses`, `nonCompatClasses`, `nonMixinClasses`, `nonDatagenClasses`, `nonGameTestClasses`). Mantén este patrón si añades reglas.
- **`DataGenIntegrityTest`:** verifica cobertura `100%` bloques -> blockstate/loot e ítems -> item_model, validez JSON y `0` duplicados entre `src/generated/resources/` y `src/main/resources/`. Ejecuta `runData` antes si modificaste providers.
- **JMH (`src/jmh/java`):** ejecuta con filtro (`jmh_include="HomeostasisMap"`) para evitar suites largas innecesarias.
- **Pitest:** se carga perezosamente solo al invocar la tarea `pitest`; inspecciona el reporte con `get_latest_pitest_report()`.

## 5. Ejecución vía FastMCP `CodeMode` (`mycelial-mind-dev`)

En lugar de scripts `.sh` o comandos sueltos, usa `mycelial-mind-dev` (`execute`):

```python
# Auditoría pre-commit enrutada automáticamente según git status
preflight = await call_tool("run_preflight_audit", {"mode": "changed"})

# Descubrir tests existentes y ejecutar tareas Gradle focalizadas
units = await call_tool("list_unit_tests", {"suite_filter": "Hive"})
res = await call_tool("run_gradle_task", {
    "tasks": ["pmdTest", "test"],
    "test_filter": "*Hive*",
})
report = await call_tool("get_latest_junit_report", {})
```

- **Otros tools útiles:** `list_gametests`, `list_jmh_benchmarks`, `run_model_studio(check_only=True)`, `run_texture_studio(check_only=True)`, `run_particle_studio(check_only=True)`, `run_sound_studio(check_only=True)`, `run_codex_studio(check_only=True)`, `run_verify_mod`.
- **Fallback CLI (solo si `mycelial-mind-dev` no está disponible):**
  ```powershell
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
  .\gradlew.bat spotlessApply pmdTest test --console=plain --max-workers=1
  ```
