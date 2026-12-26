# Test Recipes & Suite Map (Mycelial Mind)

Usa esta referencia para decidir **exactamente qué suite ampliar**, cómo aislar pruebas nuevas sin disparar `BuiltInRegistries.<clinit>` y cuándo escalar a `@GameTest` o JMH.

## 1. Mapa Exacto de Suites en `src/test/java/com/alex/mycelialmind/`

Antes de crear una clase `*Test.java` nueva, amplía la que corresponda al dominio:

| Dominio | Suites existentes | Qué cubre |
| --- | --- | --- |
| **Arquitectura, DataGen, Mixins y Compat** | `MycelialArchitectureTest`, `DataGenIntegrityTest`, `ModCompatTest`, `NeoForgeNativeIntegrationTest`, `MixinInfrastructureTest`, `JavaCoreLibrariesIntegrationTest`, `OpenSourceApisIntegrationTest` | Aislamiento cliente/servidor, `compat.<modid>`, `176+` JSON generados sin duplicados, `DataMaps`, firma/infraestructura de Mixins |
| **IA Colmena, Progresión, Homeostasis e Hifas** | `HiveAlgorithmsUnitTest`, `HiveBrainEngineUnitTest`, `CleanRoomAiCapabilitiesUnitTest`, `HiveCycleAndEngramUnitTest`, `HiveProgressionAndTelemetryUnitTest`, `HiveWorldgenAndTerrainUnitTest`, `HomeostasisPersistenceTest`, `HyphalPhysicsTest`, `MigratedGameTestLogicTest` | Pesos sinápticos, HTN, `SensoryCortex`, `ProgressionGoalEngine`, ciclos/engramas, estrés dimensional, física Verlet hifal |
| **Colonia Soberana y Expediciones** | `SovereignColonyUnitTest`, `ColonyDialectLessonTest`, `ColonyReconstructionTest`, `PostMatriarchExpeditionRulesTest` | Castas de `colony_symbiont`, aprendizaje/reconstrucción de dialectos, reglas de expediciones post-Matriarca |
| **Cliente, UI, Animación, Audio y Rendimiento** | `CodexBookScreenLogicTest`, `CombatPoseTransitionTest`, `SpringAnimationTest`, `AcousticPhysicsEngineTest`, `OpenAlEfxLoopbackTest`, `PerfPrimitivesUnitTest` | Geometría y paleta WCAG AA del Códice (`MycelialUiPalette`), transiciones de pose/spring, acústica/OpenAL EFX, primitivas `util/perf/` |
| **Soporte interno** | `MinecraftClinitWarmupListener`, `TestRepoPaths` | Warmup compartido de JUnit y resolución de rutas del repo |

## 2. Recetas de Scaffolding para Futuras Funciones

### A. Extraer y probar lógica pura sin bootstrap (`src/test/java`)
1. Coloca matemáticas, transiciones de estado, cálculos de umbrales o validadores en un método/clase pura sin importar `ModItems`, `ModBlocks`, `ModDataComponents`, `ModMemoryTypes`, `Entity` ni `net.minecraft.client.*` (con dependencias GL).
2. Si lee configuración del mod, usa `MycelialConfig.readDoubleSafe` / `readIntSafe` / `readBooleanSafe`.
3. Si usa `RandomSource.create(seed)` en múltiples muestras, instancia **un único `RandomSource` fuera del bucle** (no reinicies con semillas `1..N` en cada iteración).
4. Incluye aserciones reales (`pmdTest` exige `UnitTestShouldIncludeAssert`).

### B. Cubrir nuevos bloques, ítems, recetas, DataMaps o compat opcional
- **Bloque / Ítem / Receta / Logro / Loot:** tras ejecutar `runData`, corre `DataGenIntegrityTest` (`test_filter="DataGenIntegrityTest"`). Verifica que ningún JSON generado esté duplicado en `src/main/resources/` y que existan traducciones `en_us` y `es_es`.
- **Compat con otro mod (`compat.<modid>`):** añade casos en `ModCompatTest.java` (recetas con `neoforge:mod_loaded`, tags, Curios/Epic Fight/etc.) y confirma en `MycelialArchitectureTest` que no hay fugas de paquetes externos fuera de `compat.<modid>`.
- **Mixin nuevo:** añade o actualiza aserciones en `MixinInfrastructureTest.java` (firmas, targets y helpers `@Unique`).

### C. Escalar a `@GameTest` (`src/main/java/com/alex/mycelialmind/test/`)
Cuando necesites `ServerLevel`, entidades vivas, `BlockEntity`, colisiones, chunks o paquetes reales, no fuerces mocks complejos en JUnit: añade un `@GameTest` en la clase modular correspondiente (`../neoforge-gametest/SKILL.md`):
- `MycelialGameTests.java` (núcleo, simbiosis, arsenal, compat, mixins)
- `EntityAiAndCombatGameTests.java` (IA `HiveBrain`, combate, jefes)
- `ColonyAndDialectsGameTests.java` (Colonia Soberana, dialectos, endgame)
- `WorldgenAndOutbreakGameTests.java` (estructuras, worldgen, sumideros)
- `HomeostasisAndHyphalGameTests.java` (homeostasis e hifas)
- `PostMatriarchExpeditionGameTests.java` (expediciones post-Matriarca)
- `NeoForgeWave4GameTests.java` (integraciones NeoForge)

### D. Reglas de Rendimiento (`src/jmh/java`) y Mutación (`pitest`)
- Si tocas estructuras calientes (`HomeostasisMap`, `VoxelVisited`, `util/perf/`), ejecuta `runPerfJmh` o `runJmh` con `jmh_include="..."` para comparar antes/después.
- Para validar la fuerza de tus aserciones en módulos críticos de reglas puras, ejecuta `pitest` y revisa el resultado con `get_latest_pitest_report()`.

## 3. Definition of Done de Pruebas vía `CodeMode`

```python
import asyncio

async def main():
    pre, junit_check = await asyncio.gather(
        call_tool("run_preflight_audit", {"mode": "changed"}),
        call_tool("run_gradle_task", {
            "tasks": ["spotlessApply", "pmdTest", "archTest", "test"],
        }),
    )
    report = await call_tool("get_latest_junit_report", {})
    return {"preflight": pre, "gradle": junit_check, "junit_report": report}

return await main()
```

Si la futura función toca comportamiento in-world o assets, encadena también `run_gradle_task(["runGameTestServer"], isolated_gametests=True, gametest_filter="...")` y los `run_*_studio(check_only=True)` aplicables.
