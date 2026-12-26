# Worldgen Blueprints End-to-End (Mycelial Mind · 1.21.1)

Usa estos playbooks para añadir nuevas dimensiones, biomas, estructuras o features sin romper `MycelialDatapackProvider`, `DataGenIntegrityTest` ni `WorldgenAuditEngine`.

## 0. Grafo de Dependencias Bottom-Up (`1.21.1`)

Construye y valida siempre de las hojas hacia la raíz:
1. **Features:** `ConfiguredFeature` -> `PlacedFeature` -> `Biome` o `neoforge:biome_modifier` (paso de decoración explícito).
2. **Estructuras:** `.nbt` (`scripts/build_structures.py`) + `StructureProcessorList` -> `StructureTemplatePool` -> `Structure` -> `StructureSet` -> `MycelialStructureTagsProvider`.
3. **Dimensión:** `DimensionType` + `NoiseGeneratorSettings` + `Biome`s -> `LevelStem`.

Usa claves tipadas en `world/ModWorldgenKeys.java` en lugar de strings sueltos.

---

## 1. Nuevo Bioma o Dimensión

1. **Claves y Registro (`world/`):**
   - Añade los `ResourceKey` en `ModWorldgenKeys.java` (`BIOME`, y si es dimensión nueva: `DIMENSION_TYPE`, `NOISE_SETTINGS`, `LEVEL_STEM`, más `ModDimensions.java`).
2. **Bootstraps (`datagen/`):**
   - Define el bioma en `MycelialBiomeBootstrap.bootstrapBiomes(...)` (efectos atmosféricos, `ambient_sound` / `mood_sound` / `additions_sound` registrados en `ModSounds`, spawns y features).
   - Si es dimensión nueva, define `DimensionType`, `NoiseGeneratorSettings` y `LevelStem` en `MycelialDimensionBootstrap.java`.
3. **Tags y Homeostasis:**
   - Añade tags en `MycelialBiomeTagsProvider.java` (usando `datapackLookup` + `existingFileHelper`).
   - Conecta efectos dimensionales o reglas de estrés en `DimensionalHomeostasisEngine` / `DimensionalHomeostasisDirector` si aplica.
4. **Verificación:** `runData`, `DataGenIntegrityTest`, `HiveWorldgenAndTerrainUnitTest` y `run_sound_studio(check_only=True)` si añadiste sonidos ambientales.

---

## 2. Nueva Estructura Jigsaw / WFC + Procesador + `.nbt`

1. **Plantilla `.nbt` (`scripts/build_structures.py`):**
   - Genera o actualiza el `.nbt` en `src/main/resources/data/mycelialmind/structure/` vía `run_structure_studio` (nunca dejes piezas sin salida o con bloques legacy inválidos).
2. **Código Java (`world/structure/` + `registry/ModStructures.java`):**
   - Implementa la estructura heredando de `AbstractMycelialJigsawStructure` (o `Structure` propio con `StructurePieceSupport` / `AbstractGuardedStructurePiece`).
   - Si requiere lógica de degradación o acentos dinámicos, crea o reutiliza un `StructureProcessor` (`MycelialBiomeDegradeProcessor`, `ArchitecturalAccentProcessor`, etc.) y conéctalo a `StructureProgressionPolicy`.
3. **DataGen (`datagen/MycelialStructureBootstrap.java`):**
   - Registra `StructureProcessorList` -> `StructureTemplatePool` -> `Structure` -> `StructureSet` usando `ModWorldgenKeys`.
   - Añade tags en `MycelialStructureTagsProvider.java`.
4. **Verificación:** `runData`, `runStructureVisualSmoke`, `check_structure_visual_regression`, `WorldgenAndOutbreakGameTests` y `WorldgenAuditEngine` (`/mycelial worldgen audit`).

---

## 3. Nuevo Feature, Outbreak, Sumidero o `BiomeModifier`

1. **Feature (`registry/ModFeatures.java` + `world/`):**
   - Implementa la clase `Feature<...>` reutilizando `WorldgenFeatureSupport`, `TerrainPlacementPolicy`, `MycelialFastNoise` o `WfcCavernLayout`.
   - **Regla `1.21.1`:** comprueba siempre `!level.isOutsideBuildHeight(pos)` (nunca `isInWorldBounds`).
   - Si reserva territorio o interactúa con zonas purificadas, coordina con `PurificationZoneTracker` / `SinkholeEcosystemEngine`.
2. **DataGen (`datagen/`):**
   - Añade `ConfiguredFeature` y `PlacedFeature` en `MycelialFeatureBootstrap.java`.
   - Inyecta en biomas vanilla o del mod desde `MycelialBiomeBootstrap.bootstrapBiomeModifiers(...)`.
3. **Verificación:** `runData`, `DataGenIntegrityTest`, `WorldgenAndOutbreakGameTests` y `run_live_scenario(preset="sinkhole_and_worldgen")`.
