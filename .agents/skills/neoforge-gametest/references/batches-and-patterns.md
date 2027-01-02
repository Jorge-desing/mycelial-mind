# Patrones NeoForge, DataGen y Notas de Suites (`neoforge-gametest`)

Referencia detallada de trampas de NeoForge `21.1.267`, arquitectura DataGen integral, MC Pilot/spark/Observable/JFR y notas de aislamiento de batches. Regresa a [SKILL.md](../SKILL.md) para el flujo rápido.

## 1. Patrones NeoForge `21.1.267` y Trampas en `@GameTest`

- **`ItemEntityPickupEvent.Post`:** hereda de `Event` (no de `PlayerEvent`); usar `event.getPlayer()` en lugar de `event.getEntity()`.
- **Sided `IItemHandler` (`Capabilities.ItemHandler.BLOCK`) con tolvas:** las tolvas extraen ítems usando el índice de ranura local (`0..getSlots()-1`). En salidas multi-ítem (`SLOT_OUTPUT`), usa una bandera transitoria (`outputInputsConsumed`) para consumir una sola vez los ingredientes y regenerar `refreshOutputSlot()` solo al vaciar `SLOT_OUTPUT`.
- **`StreamCodec` con >= 7 campos:** `StreamCodec.composite(...)` en Vanilla `1.21.1` soporta hasta 6 campos (`T1..T6`); implementar `new StreamCodec<ByteBuf, Payload>()` explícito con `ByteBufCodecs.*`.
- **Recetas de Alambique (`RegisterBrewingRecipesEvent`):** usar `DataComponentIngredient.of(false, PotionContents.createItemStack(Items.POTION, Potions.AWKWARD))` como base.
- **Límites verticales en `WorldGenLevel`:** usar `!level.isOutsideBuildHeight(pos)` (no existe `isInWorldBounds(BlockPos)`).
- **`makeMockPlayer` vs `FakePlayer`, Creativo y `EntityJoinLevelEvent`:**
  - `helper.makeMockPlayer(...)` no queda indexado en `serverLevel.getEntitiesOfClass(Player.class, ...)`: las mecánicas con aura deben aplicar explícitamente el efecto también al `player` activador vivo.
  - `helper.makeMockPlayer(GameType.CREATIVE)` deja `getAbilities().instabuild` en `false`: los bypasses en producción deben comprobar `player.isCreative() || player.getAbilities().instabuild`.
  - En pruebas de `BioExtractorItem`, invocar `mob.applyHiveTraits(...)` **después** de `level.addFreshEntity(mob)` porque `HiveWaveDirector.onEntityJoinLevel` sincroniza la colmena al entrar.
  - `FakePlayer` tiene `player.connection == null`: comprobar `player == null || player.connection == null` antes de `PacketDistributor.sendToPlayer` y `serverPlayer.connection != null` antes de `awardRecipesByKey(...)`.
- **`ThreadedLevelLightEngine.runLightUpdates()` prohibido en servidor:** lanza `UnsupportedOperationException`. Usa `threaded.tryScheduleUpdate()`, y para reactividad en un tick combina `LightLayer.BLOCK` con escaneo local (`HyphalSiegeDirector.measureEffectiveBlockLight`).
- **`PartEntity<T>` en jefes (`MycelialBossPart`):** asignar IDs contiguos en `setId(int)` (`bossParts[i].setId(id + i + 1)`), llamar `this.refreshDimensions()` en el constructor y actualizar posiciones en `aiStep()`. Los proyectiles deben desempaquetar `hit instanceof PartEntity<?> p ? p.getParent() : hit` al comprobar instancias de `MycelialMob`, pero invocar `.hurt(...)` sobre `hit`.
- **Trampa `AddPackFindersEvent` + `GameTestServer`:** `GameTestServer.create(...)` habilita todos los datapacks `PackType.SERVER_DATA` descubiertos sin importar `alwaysActive = false`. Los presets mutuos (`MycelialBuiltInPacks`) deben comprobar `GameTestHooks.isGametestServer()`.
- **Trampa `EnchantRandomlyFunction.Builder.withEnchantment(...)`:** reemplaza `options` en cada llamada; usa múltiples entradas `LootItem.lootTableItem(Items.BOOK)` dentro del mismo `LootPool`.
- **`RandomSource.create(seed)` (`LegacyRandomSource` LCG):** no reinicialices en bucle con enteros pequeños consecutivos (`1..N`); instancia un único `RandomSource` fuera del bucle.

## 2. DataGen Integral (`ModDataGenerators` / `runData`)

- `ModDataGenerators` emite en `src/generated/resources/data/` (vía `MycelialDatapackProvider`) sobre 13 registros: `Registries.DAMAGE_TYPE` (5 tipos en `ModDamageTypes`), `Registries.ENCHANTMENT` (3 tesoro en `ModEnchantments`), biomas, dimensión/tipo/noise `deep_mycelium`, features, processor lists (`architectural_reflection`, `nether_breach_degrade`, `end_spire_degrade`), **12** template pools, estructuras (`HiveSanctum`, `MatriarchCitadel`, `TwistedCitadel`, `NetherBreach`, `EndSpire`), structure sets y `neoforge/biome_modifier`s.
- Tags (`Mycelial{Block,Item,EntityType,Biome,Structure,DamageType,Enchantment}TagsProvider`), **43** recetas vanilla (`MycelialRecipeProvider`) + **15** recetas `recipe/synaptic_synthesis/*.json`, **31** logros (`MycelialAdvancementProvider`), **61** loot tables (incl. 14 cofres y 3 jefes), `DataMapProvider` (`ModDataMaps`: `damage_stimulus`, `symbiotic_nutrient`, `pylon_fuel`, `turret_ammo`) y `GlobalLootModifierProvider`.
- Bajo `includeClient` emite en `src/generated/resources/assets/`: atlas `assets/minecraft/atlases/blocks.json` (`MycelialSpriteSourceProvider`), **29** `blockstates` (`MycelialBlockStateProvider`) y **61** modelos boilerplate de ítem (`MycelialItemModelProvider`).
- En `src/main/resources/` solo permanecen los **43** `models/block/*.json`, **35** `models/item/*.json` 3D `elements`, **30** `.nbt` de estructuras, `recipe/compat/*`, integraciones de terceros (`weapon_attributes`, `capabilities`, `silentgear_materials`, `cold_sweat`, `curios`), `packs/{hardcore_overmind,relaxed_research}/`, `mycelialmind_logo.png` y recursos de estudios Python.
- `DataGenIntegrityTest`, `ModCompatTest` y `NeoForgeNativeIntegrationTest` verifican `0` solapamientos, cobertura `100%` y compatibilidad de mods; las auditorías Python (`scripts/codex_studio/`, `scripts/mcp/server.py`, `test_reclaimed_blooms.py`) deben leer ambos árboles.

## 3. Notas Específicas de Suites y Batches

- **Flanqueo (`EntityAiAndCombatGameTests`):** el radio base de `4.5` bloques se combina con steering `1.1` y ruido orgánico `1.15 * sqrt(2)`; usar un límite inferior coherente con esas contribuciones.
- **`hyphalRouteDensitySproutsVeinsTriggersTacticalAmbushAndToolSeveringWorks`:** batch dedicado `hyphal_route_ambush`, espera chunks entity-ticking en radio de 12 bloques y libera tickets al terminar.
- **`chimeraGeneRerollRankEvolutionAndAutonomousMutation`:** batch aislado, espera chunks entity-ticking y presencia del objetivo en el índice antes de comprobar la habilidad.
- **`neoforgeIntegrationGlmDataMapsCapabilitiesBossPartsAndCuresWork`:** batch dedicado, espera chunks del dispensador antes de crear/localizar al aldeano.
- **`hive_brain_clean_room`:** arenas concurrentes; la prueba de herencia de HiveBrain 4 sitúa sus criaturas 64 bloques más arriba.
- **`hyphalVerletV5MorphologyPhysicsAndStrainLimitWorkInWorld`:** mantener `anastomosed = false` en `tendon` y `sporangial` para evitar que `refreshMorphology(..., false)` los fuerce a `ARTERIAL` sin histéresis en `(tickCount + getId()) % 20 == 0`.
- **`globalHiveAdaptationsPropagateExpireAndResetForLivingMobs`:** usar `stimulusForScore(220.0)` y `stimulusForScore(80.0)` con `hardDeadline + 60L` para que el decay cada 100 ticks de `HiveWaveDirector` no baje `EXPLOSION` de su umbral a mitad de la prueba.
- **`runHiveLifecycleSmoke --no-daemon`:** cliente aislado con dos mundos integrados consecutivos; comprueba limpieza de informes, espera global de viaje (incluida descarga simulada del Nether), traslado de seguidores (quimera y dron) frente a aliados en espera/patrulla y desmontaje tras viaje. Confirmar marcador `HiveLifecycleSmoke PASSED` (`-PhiveLifecycleForceFailure=true` verifica propagación de fallo).

## 4. Pruebas con Cliente Real y Perfiles de Rendimiento

- **MC Pilot 0.20.2:** `npm install --prefix .tools/mc-pilot --no-audit --no-fund --ignore-scripts @kzheart_/mc-pilot@0.20.2`; `./scripts/Invoke-McPilot.ps1 --help` y `./scripts/Prepare-McPilotClient.ps1` (NeoForge `21.1.235`). Si `client stop` reporta `PORT_CONFLICT`, usar `scripts/Stop-McPilotClient.ps1`.
- **spark `1.10.124` y Observable `5.4.4`:** `./gradlew.bat runClient -Pdiagnostics` o `runServer -Pdiagnostics` (no incluir en publicación).
- **JFR (JDK 21):** `./scripts/Invoke-Jfr.ps1 -ProcessId <PID> -Action Start -DurationSeconds 120` (usar el PID real de Minecraft, no el daemon Gradle).
- **`runBridgeDevClient`:** carga MC Pilot desde directorio aislado; ver `../../mycelial-diagnostics/references/herramientas-y-escenarios.md`.
- **Gradle headless:** `maxParallelForks = 1` con `junit-platform.properties` (`MinecraftClinitWarmupListener`), `-XX:TieredStopAtLevel=1`; `pitest`, `cpd*` y `rewrite*` solo se cargan cuando `taskNames` los invoca. Runs dev/smoke usan `-Xms512m -Xmx2G -XX:+UseParallelGC`.
