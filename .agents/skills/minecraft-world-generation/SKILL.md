---
name: minecraft-world-generation
description: >-
  ACTIVA cuando diseñes, registres, generes o depures generación de mundo (worldgen):
  world/*, MycelialDatapackProvider, ModWorldgenKeys, dimensiones (deep_mycelium),
  biomas, features, sumideros, estructuras Jigsaw/WFC, procesadores, .nbt
  (build_structures.py), BiomeModifier y homeostasis territorial en 1.21.1.
---

# Minecraft World Generation (Mycelial Mind · 1.21.1 / 21.1.267)

Usa esta skill para crear, ampliar o depurar **dimensiones, biomas, features, sumideros, estructuras, procesadores, `StructureSet`, `TemplatePool`, `BiomeModifier`, WFC/FastNoise y homeostasis territorial** en Mycelial Mind (`Minecraft 1.21.1`, `NeoForge 21.1.267`, `Java 21`).

## 1. Routing Boundaries & Puerta de Originalidad

- **Puerta obligatoria antes de diseñar nuevas mecánicas de mundo (`.agents/rules/mod-vision-and-originality.md`):**
  Prohibido añadir biomas pasivos, menas genéricas o estructuras repetitivas sin agencia. Todo nuevo elemento de worldgen debe dialogar con los subsistemas vivos del mod (`HiveMindSavedData`, `DimensionalHomeostasisEngine`, `ChunkEpigeneticsData`, `SinkholeEcosystemEngine` o `StructureProgressionPolicy`) y aportar contrajuego o lectura diegética real.
- **Usar cuando:** modifiques `world/`, `world/structure/`, `ModFeatures`, `ModStructures`, `ModDimensions`, `MycelialDatapackProvider`, `Mycelial{Dimension,Biome,Feature,Structure}Bootstrap`, `Mycelial{Biome,Structure}TagsProvider` o `scripts/build_structures.py`.
- **Delegar a:**
  - `../neoforge-modding/SKILL.md`: registros generales, bloques, ítems, entidades, networking y Mixins.
  - `../minecraft-testing/SKILL.md`: `DataGenIntegrityTest`, `HiveWorldgenAndTerrainUnitTest`, `HomeostasisPersistenceTest`.
  - `../neoforge-gametest/SKILL.md`: `@GameTest` in-world (`WorldgenAndOutbreakGameTests.java`).
  - `../minecraft-commands-scripting/SKILL.md`: `/mycelial worldgen audit`, `/mycelial verify sinkhole|worldgen` y scripting RCON/Live.

## 2. Arquitectura Real de Worldgen (`100% DataGen 1.21.1`)

- **Prohibido editar a mano `src/generated/resources/data/mycelialmind/`** ni backportear rutas `26.x` (`worldgen/feature/`): en `1.21.1` las rutas son `worldgen/configured_feature/` y `worldgen/placed_feature/`.
- **Claves tipadas centralizadas:** `world/ModWorldgenKeys.java` concentra `ResourceKey` y `TagKey` de dimensión (`DEEP_MYCELIUM_*`), biomas (`DEEP_MYCELIUM_CAVERNS`, `HIVE_HEART_SANCTUM`, `LATENT_SPORE_FOREST`), features, processor lists (`ARCHITECTURAL_REFLECTION`, `NETHER_BREACH_DEGRADE`, `END_SPIRE_DEGRADE`), template pools, estructuras y `BIOME_MODIFIERS`.
- **DataGen (`datagen/`):** `MycelialDatapackProvider.BUILDER` (`13` registros) agrupa `MycelialDimensionBootstrap`, `MycelialBiomeBootstrap` (incluidos `BIOME_MODIFIERS`), `MycelialFeatureBootstrap` y `MycelialStructureBootstrap`, complementados por `MycelialBiomeTagsProvider` y `MycelialStructureTagsProvider`.
- **Motores en `world/`:**
  - Features y colocación: `MycelialOutbreakFeature` (borde y flora adaptados por bioma, epigenética y `HiveDoctrine`), `MycelialSinkholeFeature` (garganta y flora radicular adaptadas por bioma y `HiveDoctrine`), `SurfaceHiveFeature`, `DeepMyceliumTerrainFeature`, `HiveTierRarityPlacement`, `WorldgenFeatureSupport`, `TerrainPlacementPolicy`, `EdaphicPropagationEngine` (física edáfica 3D pura: hidrotropismo, capilaridad, porosidad, nutrientes, desecación térmica y pedogénesis `creeping_mycelium`/`mycelial_stone`/`root_sap_moss`), `OutbreakNaturalGrowth` (frontera activa `O(1)` acotada en `SynapticNodeBlockEntity`, `max 64` celdas, acoplada a `EdaphicPropagationEngine`, `ChunkEpigeneticsData` y `HiveDoctrine`), `OutbreakSurfaceEmergence` & `SurfaceOutbreakFissure` (probabilidad ajustada por humedad/nutrientes sobre línea base, guarda cauterizada y marcadores adaptados por epigenética y `HiveDoctrine`).
  - Algoritmos e homeostasis: `WfcCavernLayout` (`11` tiles direccionales + `verifyAdjacency`), `MycelialFastNoise` / `FastNoiseLite`, `MycelialSpatialBitset`, `DimensionalHomeostasisEngine`, `DimensionalHomeostasisDirector`, `SinkholeEcosystemEngine`, `ChunkEpigeneticsData`, `WorldgenAuditEngine` (incluye telemetría `epigenetics` y `sinkhole_ecosystem`).
- **Estructuras (`world/structure/`):**
  - Estructuras: `HiveSanctumStructure`, `MatriarchCitadelStructure` (suelo WFC `41×41` + paleta/defensas por epigenética y `HiveDoctrine`), `TwistedCitadelStructure` (`ArchitecturalAccent` + `EpigeneticStratum` + `DoctrineFortification`), `NetherBreachStructure`, `EndSpireStructure`, `AbstractMycelialJigsawStructure`, `AbstractGuardedStructurePiece`, `StructureProgressionPolicy`.
  - `6` procesadores custom: `MycelialBiomeDegradeProcessor`, `MycelialFluidClearProcessor`, `MycelialFoundationPillarProcessor`, `ArchitecturalAccentProcessor`, `EpigeneticStratumProcessor`, `DoctrineFortificationProcessor`.
  - `36` plantillas `.nbt` en `src/main/resources/data/mycelialmind/structure/` construidas por `scripts/build_structures.py` (`run_structure_studio`).
- **Trampa `1.21.1` en `WorldGenLevel`:** usa `!level.isOutsideBuildHeight(pos)` (no existe `isInWorldBounds(BlockPos)`).

## 3. Playbooks para Futuras Funciones

Consulta [references/worldgen-blueprints.md](references/worldgen-blueprints.md) para el paso a paso completo de:
- Nuevo bioma o dimensión (con audio ambiental y tags)
- Nueva estructura Jigsaw/WFC + procesador + `.nbt`
- Nuevo feature, sumidero o `BiomeModifier`
- Grafo de dependencias *bottom-up* `1.21.1`

## 4. Definition of Done vía `CodeMode` (`mycelial-mind-dev`)

Atajo directo: `run_worldgen_dod()` (rápido por defecto; usa `include_gradle=True, include_gametests=True, include_visual_smoke=True` para la suite completa) o el bloque detallado:

```python
import asyncio

async def main():
    struct = await call_tool("run_structure_studio", {})
    gradle = await call_tool("run_gradle_task", {
        "tasks": ["spotlessApply", "pmdMain", "pmdTest", "runData", "test"],
        "test_filter": "*DataGenIntegrityTest,*Worldgen*,*Homeostasis*",
    })
    gametests = await call_tool("run_gradle_task", {
        "tasks": ["runGameTestServer"],
        "isolated_gametests": True,
        "gametest_filter": "WorldgenAndOutbreakGameTests",
    })
    audit = await call_tool("get_latest_worldgen_audit", {})
    return {"struct": struct, "gradle": gradle, "gametests": gametests, "audit": audit}

return await main()
```

Para cambios visuales de estructuras, añade `run_gradle_task(["runStructureVisualSmoke"])` + `check_structure_visual_regression`, o valida en vivo con `run_live_scenario(preset="sinkhole_and_worldgen")`.

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/minecraft-world-generation`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "minecraft-world-generation"})` (alias retrocompatible: `run_worldgen_dod`).
