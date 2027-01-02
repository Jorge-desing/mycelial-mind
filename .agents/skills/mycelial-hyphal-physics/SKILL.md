---
name: mycelial-hyphal-physics
description: >-
  ACTIVA cuando diseñes, optimices, depures o valides el motor de física de
  hifas 3D en Mycelial Mind (HyphalVerletRope, HyphalPhysics, HyphalMorphology,
  HyphalVascularNetwork, HyphalVeinEntity, HyphalVeinRenderer) o prototipes
  solver Verlet/XPBD/Cosserat con PyElastica.
---

# Mycelial Hyphal Physics (`Verlet / XPBD / Cosserat`)

Guía especializada para desarrollar, ajustar y verificar el motor de física 3D de hebras hifales (`mycelialmind:hyphal_vein`) en **Mycelial Mind** (`Minecraft 1.21.1`, `NeoForge 21.1.267`, `Java 21`).

## 1. Mapa de Subsistemas en el Repositorio

- **Solver puro (sin Minecraft `Level`):**
  - `src/main/java/com/alex/mycelialmind/hive/HyphalVerletRope.java`: integración Verlet + **API unificada Verlet v5** (`VerletV5StepParams.forMorphology(...)` y `stepVerletV5(pos, prevPos, params, surfaceCollider, fluidSampler, workspace)` delegando en las sobrecargas legacy 23/24/25-arg de `stepVerletAdvanced`), **fatiga viscoelástica y endurecimiento adaptativo** (`stepWorkHardening`, `computeHardenedXpbdCompliance`, `computeHardenedXpbdBendingCompliance`, `MAX_WORK_HARDENING = 1.0F`: hasta `-35%` de compliance bajo carga cíclica y `+45%` *brittle creep* al cauterizar), **XPBD distancia y flexión 2-hop** (`solveXpbdSegmentPass`, `computeXpbdCompliance`, `solveXpbdBendingPass`, `computeXpbdBendingCompliance`, `xpbdLambdas` y `xpbdBendLambdas` en `SolverWorkspace` zero-GC), **precisión y estabilidad del solver** (`computeAdaptiveSubIterations` escalando por `n / 2` con tope `MAX_ADAPTIVE_SUB_ITERATIONS = 16`, `applyTransverseRayleighDamping` sobre tripletas `(i, i+1, i+2)` para amortiguar zig-zag sin frenar el péndulo, arrastre aerodinámico cuadrático `quadraticAirDragScale` con `QUADRATIC_AIR_DRAG_COEFF = 0.14D`, muestreo de colisión en cuartos `0.25 / 0.75` con `QUARTER_COLLISION_SEG_THRESHOLD = 0.75D`, anti-tunneling continuo barrido `ox -> px` con umbral `SWEPT_COLLISION_THRESHOLD_SQ = 0.35D * 0.35D` y proyección final contra `surfaceCollider` tras el strain-limiting), **integración bidireccional Verlet v5** (`effectiveSporangialBreathingLoad` para modular la carga gravitatoria de sacos maduros en `stepVerletV5`, sobrecarga 8-arg de `tendonVibrationOffset` acoplada a torsión Cosserat y amplitud de onda, `waveTransverseOffset` para desplazamiento transversal visual en campana respetando `isReducedUiMotion()`, y sobrecargas 3-arg `crossSectionAxisScaleA/B(..., tensionRatio, twistAngle)` con adelgazamiento Poisson y anisotropía por torsión en `TENDON`), **curvatura biológica activa Cosserat** (`applyDistalTropicCurl` con `EXPLORATORY_TROPIC_CURL_STRENGTH = 0.018D` y `computePrimedRestLengthFactor` con `PRIMED_TENDON_REST_LENGTH_FACTOR = 0.92D`), **acoplamiento bend-twist Cosserat** (`stepCosseratTwist`, `computeTwistSeverRecoilBonus`, `MAX_COSSERAT_TWIST_RAD = 2.4F`, `MAX_TWIST_SEVER_RECOIL_BONUS = 0.35D`, sobrecarga `helicalTwistAngle(..., dynamicTwistAngle, reducedMotion)`), Gauss-Seidel alternante, strain-limiting, catenaria parabólica, colisión contra `VoxelShape`, ondas sísmicas, spline Catmull-Rom y LOD `16m / 36m` (`256 / 1296`).
  - `src/main/java/com/alex/mycelialmind/hive/HyphalPhysics.java`: constantes globales (`MAX_STRANDS_PER_CHUNK = 8`, `DEFAULT_ROOT_TRAVERSAL_THRESHOLD = 10`, `DEFAULT_GROWTH_INTERVAL_TICKS = 20`, `INITIAL_SPROUT_NUTRIENT = 3`, `MIN_ACTIVE_GROWTH_NUTRIENT = 5`, `DORMANT_NUTRIENT_FLOOR = 1`, `TENDON_WHIPLASH_DAMAGE = 3.0F`, `CHITIN_BOOTS_RESIDUAL_DRAG = 0.50F`, `SPORANGIAL_MATURATION_STEP = 0.005F`, `SPORANGIAL_HARVEST_THRESHOLD = 0.65F`) y BFS vascular (`computeVascularNutrients`).
  - `src/main/java/com/alex/mycelialmind/hive/HyphalMorphology.java`: `EXPLORATORY` (`sensoryRadius = 2.6D`, `xpbdCompliance = 0.0040D`, `xpbdBendingCompliance = 0.065D`), `ARTERIAL` (`bareDragBase = 0.74F`, `0.0018D`, `0.020D`), `TENDON` (`bareDragBase = 0.56F`, `0.0003D`, `0.008D`), `SPORANGIAL` (`0.0025D`, `0.035D`).
- **Runtime, Red y Render:**
  - `src/main/java/com/alex/mycelialmind/hive/HyphalVascularNetwork.java`: raíz primaria (epigenética `>= 55`), anastomosis, `reconcileLocalConnectivity` con broad-phase `AABB` (`computeExpandedBounds`).
  - `src/main/java/com/alex/mycelialmind/hive/HyphalSiegeDirector.java`: caché `WeakHashMap<ServerLevel, Long2ObjectOpenHashMap>` (TTL `10t`), `feedNearbyStrandsFromTraffic` (reutilizando escaneo para `isNearHyphalVein`), `AMBUSH_COOLDOWN_TICKS = 900L`.
  - `src/main/java/com/alex/mycelialmind/entity/HyphalVeinEntity.java`: ticks escalonados por `(tickCount + getId())`, caché `cachedTropicDir` (`refreshDistalTropicDirection`: fotofobia `>= 9` y tigmotropismo hacia soporte sólido), contracción elástica de `TENDON` armado (`0.92x`), `sampleWaterAndHeatNearby` en un solo recorrido de 6 vecinos, persistencia NBT (`LastFedTick`, `PrimedTicks`, `SporangialCharge`).
  - `src/main/java/com/alex/mycelialmind/client/renderer/HyphalVeinRenderer.java`: `ThreadLocal<RenderScratch>`, constantes estáticas `UNIT_X/Y/Z`, torsión dinámica Cosserat respetando `isReducedUiMotion()` y LOD de tubo `6 -> 4 -> 2`.

## 2. Referencia Teórica y Laboratorio Offline

- **Guía XPBD / Cosserat y librerías open-source:** [references/xpbd-cosserat-guide.md](references/xpbd-cosserat-guide.md)
- **Laboratorio ejecutable (`PyElastica 1.0.0` + Verlet/XPBD):** [scripts/hyphal_physics_lab.py](scripts/hyphal_physics_lab.py)

```powershell
python .agents/skills/mycelial-hyphal-physics/scripts/hyphal_physics_lab.py
```

Usa el laboratorio antes de modificar parámetros de gravedad, rigidez, amortiguación o `maxTensionRatio` en Java para comparar flecha (sag), energía cinética, estabilidad de paso y referencia Cosserat (`PyElastica`).

## 3. Invariantes de Estabilidad Numérica y Rendimiento

1. **Pure Logic First:** Mantén las matemáticas de simulación en `HyphalVerletRope` y `HyphalPhysics` sin referencias a `net.minecraft.client.*` ni registros (`BuiltInRegistries`) para probarlas en JUnit 5/6.
2. **Zero-GC en bucles calientes:** Reutiliza `SolverWorkspace`, `RenderScratch` y constantes estáticas `UNIT_X/Y/Z`; evita `new Vec3(...)` constantes dentro de `render()` o `stepVerlet*()`.
3. **Sub-stepping, precisión y límites de velocidad:** Conserva `MAX_NODE_SPEED`, `DEFAULT_MAX_SEGMENT_STRETCH`, `MAX_ADAPTIVE_SUB_ITERATIONS = 16`, `SWEPT_COLLISION_THRESHOLD_SQ` y la amortiguación Rayleigh transversal acotados para evitar explosiones numéricas o *tunneling* contra `VoxelShape` (incluida proyección post-strain-limiting).
4. **Escalonado de ticks y cachés:** Cualquier escaneo periódico de entidades en `HyphalVeinEntity` debe escalonarse con `(tickCount + getId()) % N` y las consultas por chunk deben pasar por `HyphalSiegeDirector.getChunkHyphalStrands`.
5. **Verificación en pruebas:** Tras ajustar física o balance, ejecuta en local `spotlessApply`, `pmdTest`, `HyphalPhysicsTest`, `HiveProgressionAndTelemetryUnitTest` y los `@GameTest` aislados `hyphal_verlet_filament`, `hyphal_diagonal_trail` y `hyphal_route_ambush`.

## 4. Delegación y CodeMode

- **Recurso MCP:** `mycelial://skills/mycelial-hyphal-physics`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "mycelial-hyphal-physics"})`
- IA de colmena, morfologías en red y ecosistemas: [mycelial-ai-hive](../mycelial-ai-hive/SKILL.md)
- Pruebas JUnit/ArchUnit: [minecraft-testing](../minecraft-testing/SKILL.md)
- `@GameTest` in-world: [neoforge-gametest](../neoforge-gametest/SKILL.md)

```python
import asyncio
r1 = await call_tool("run_gradle_task", {
    "tasks": ["spotlessApply", "pmdTest", "test"],
    "test_filter": "*HyphalPhysicsTest",
})
r2 = await call_tool("run_gradle_task", {
    "tasks": ["runGameTestServer"],
    "isolated_gametests": True,
    "gametest_filter": "hyphal_verlet_filament",
})
return {"unit_ok": r1.get("ok"), "gametest_ok": r2.get("ok")}
```
