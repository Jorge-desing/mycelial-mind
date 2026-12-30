# Matriz Completa de Tests de Mycelial Mind (`CodeMode` `mycelial-mind-dev`)

Mapa canónico de las suites actuales del repositorio (`377` JUnit, `261` `@GameTest`, `3` suites JMH, `5` modos de `runVisualSmoke`, `runAnimationVisualSmoke`, `runStructureVisualSmoke`, `runHiveLifecycleSmoke`, `24` escenarios RCON y `6` estudios Python) y su ejecución directa desde `execute()`.

---

## 0. Qué correr según qué archivo tocaste

| Área modificada | Verificación mínima recomendada en `execute` |
| --- | --- |
| `hive/` / `colony/` / `entity/ai/` | `run_gradle_task(["test", "archTest"], test_filter="HiveBrainEngineUnitTest")` + `run_gradle_task(["runGameTestServer"], isolated_gametests=True)` + preset `colony_and_dialects` / `audio_and_ai` |
| `hyphal/` / `audio/` / `scripts/sound_studio/` | `run_sound_studio(check_only=True, run_tests=True)` + `audit_sound_masking()` + `test_filter="OpenAlEfxLoopbackTest"` / `"HyphalPhysicsTest"` / `"AcousticPhysicsEngineTest"` |
| `mixin/` / `MycelialMixinPolicy` / `MycelialClientMixinPolicy` | `run_gradle_task(["test", "archTest"], test_filter="MixinInfrastructureTest")` + `run_gradle_task(["runGameTestServer"], isolated_gametests=True)` (batch `mixin_infrastructure`) |
| `datagen/` / `compat/` / librerías core / NeoForge nativo / JMH / `lang/` | `run_gradle_task(["runData", "test"], test_filter="DataGenIntegrityTest")` + `test_filter="ModCompatTest"` / `"NeoForgeNativeIntegrationTest"` / `"HomeostasisPersistenceTest"` + `list_jmh_benchmarks()` + `audit_mod_assets()` |
| Fronteras arquitectónicas (`MycelialArchitectureTest`, `src/main/java/`) | `run_gradle_task(["archTest"])` o `run_preflight_audit(mode="changed", include_gradle=True)` (añade `archTest` automáticamente cuando hay filtro acotado y cambios en `src/main/java/`) |
| `scripts/{model,texture,particle,codex}_studio/` | Estudio correspondiente (`check_only=True, run_tests=True`) + `runVisualSmoke` (`visual_smoke_mode="default"` o `"particle"`) + `check_visual_regression()` |
| `worldgen/` / `structure/` / `scripts/build_structures.py` | `run_structure_studio()` + `runStructureVisualSmoke` + `check_structure_visual_regression()` + preset `sinkhole_and_worldgen` |
| Pantallas UI / Dialectos / Reliquias / Expediciones | `run_gradle_task(["runVisualSmoke"], visual_smoke_mode="dialect\|relic\|expedition")` + `test_filter="CodexBookScreenLogicTest"` / `"PostMatriarchExpeditionRulesTest"` |
| `scripts/mcp/` / `.agents/skills/` | `run_preflight_audit(mode="changed")` / `validate_skills()` + `audit_codemode_sync()` + `get_bridge_health()` + `run_bridge_self_tests()` (`test_live_lifecycle.py` + `test_bridge_unit.py` + `py_compile`) y `test_server.py` en host |

---

## 1. Pruebas Headless JUnit 6 (**377** tests en **28** suites, ~2–4 s)

Se ejecutan sin bootstrap de FML/Minecraft (`src/test/java/com/alex/mycelialmind/*.java`).

- **Suite completa:** `await call_tool("run_gradle_task", {"tasks": ["test"], "no_daemon": True, "max_workers": 1})`
- **Suite filtrada / Arquitectura:** `await call_tool("run_gradle_task", {"tasks": ["test"], "test_filter": "OpenAlEfxLoopbackTest"})` o `await call_tool("run_gradle_task", {"tasks": ["archTest"]})` (o `task verify:arch` en local)
- **Descubrimiento dinámico:** `await call_tool("list_unit_tests", {"suite_filter": "HyphalPhysicsTest"})` y reporte XML en `get_latest_junit_report()`

| Suite JUnit 6 (`src/test/java/com/alex/mycelialmind/`) | Tests | Cobertura principal |
| --- | --- | --- |
| `HiveAlgorithmsUnitTest` | 71 | Amenaza, N1/N2, sinergias, `7` hábitos, arquitectura hifal, `HivePredictiveCortex` (Markov orden 1+2 + saliencia/DoT/Lobotomía + Choque en Cascada), `HiveCognitiveBandwidth` (islas JGraphT), `HiveCampaignDirector` (feedback HTN persistente), `EcosystemPurposeEngine`, `AcquisitionDifficultyEngine`, `BossCombatArchitectureEngine` (hábitos + predicción + shock), `UxJuiceEngine`, sondeo `TerrainPlacementPolicy` |
| `MixinInfrastructureTest` | 20 | Configuración `mycelialmind.mixins.json` (common + 10 entradas `client.*`: `MinecraftMixin`, `LightTextureMixin`, `GuiHeartTypeMixin`, `GuiFoodMixin`, `EntityColorMixin`, `LivingEntityRendererMixin`, `MusicManagerMixin`, `ChannelAccessor`, `SoundManagerAccessor`, `SoundEngineAccessor`), Mixin/MixinExtras (`@ModifyReturnValue`/`@WrapOperation`), accessors tipados, ParchmentMC `2024.11.17` y políticas puras `MycelialMixinPolicy` / `MycelialClientMixinPolicy` |
| `HiveBrainEngineUnitTest` | 39 | Motor nativo clean-room `HiveBrain` 2.0–4.5 (`BitMaskedList` sensores activos, `HashedReferenceList` listeners O(1), Utility AI + inercia `% 10`, HTN 2.0 `HiveHtnPlanner`/`HiveHtnScorer`/`HiveHtnDomains`/`HiveHtnPlanCache`/`HiveHtnPlanState`/`HiveHtnMethodWeights`/`HiveHtnBudget`/`HiveSquadBarrier`/`HiveHtnExecutorBehaviour`, Impronta Sináptica Inicial / `FalseEngram`, `HiveSquadBlackboard`, `HiveDeferredPathfinder`, `HiveSensoryCortex`, `HiveSynapticWeights`, `HiveTacticalPlanner`, `HiveBrainGovernor`, `HiveContextSteering` 2D/3D, señales, blackboard, arbiter, trace, módulos, perfiles, `HiveBehaviorTree`, LOD adaptativo) |
| `AcousticPhysicsEngineTest` | 14 | Absorción por material (`MaterialAbsorption`), oclusión multi-bloque, `SubmersionState`, `SwarmVoiceBudget`, capas EFX |
| `OpenAlEfxLoopbackTest` | 12 | Audio OpenAL `ALC_SOFT_loopback` + `ALC_EXT_EFX` real + Hann/FFT radix-2 (`4` slots `EAXReverb`, `16` LPF, inmersión, sin Minecraft) |
| `MigratedGameTestLogicTest` | 19 | Serialización NBT de `HiveMindSavedData`, snapshots de reconstrucción, lectura headless segura de config y lógica pura migrada desde `@GameTest` |
| `HyphalPhysicsTest` | 44 | Física Verlet 3D v5 (`HyphalVerletRope` + `SolverWorkspace` + física diferenciada por morfología + Gauss-Seidel alternante + strain-limit + carga de sacos `SPORANGIAL` + sub-stepping + Rayleigh + `initCatenary` + `catmullRomVisualNodes` + LOD + torsión helicoidal/respiración/micro-vibración), tropismos, BFS vascular causal, 4 morfologías (`HyphalMorphology`), fricción, fluidos, impulso AABB y efecto Poisson |
| `ModCompatTest` | 10 | `ClaimProtectionCompat` (FTB Chunks/OPAC), `ModdedDamageClassifier`, `MycelialCuriosCompat`, `39` recetas `recipe/compat/`, Better Combat, Epic Fight (`weapons`/`armors`), Silent Gear, Cold Sweat, EMI |
| `ColonyDialectLessonTest` | 7 | Lecciones origen→destino, protagonista maestro, colisiones/variantes de secuencia, limpieza |
| `ColonyReconstructionTest` | 7 | Recuerdos de ruta/patrulla/hábito por testigo, estados bloqueados y abandono |
| `DataGenIntegrityTest` | 7 | Paridad dual-root `src/main/resources` vs `src/generated/resources` (`0` solapamientos, `28` bloques, `96` ítems, `180` JSON generados, `35` logros, `15` recetas `synaptic_synthesis`, `4` DataMaps, EN/ES) |
| `SovereignColonyUnitTest` | 7 | Cola `ColonyOrderBoard`, arrendamientos TTL, fatiga/moral, rasgos `SovereignTrait` T1–T3 |
| `CodexBookScreenLogicTest` | 9 | Parser Markdown del Códice, tintes hex, latido por Amenaza, selección de atlas por Acto I–IV, coordenadas `(x, y)`/padres, layout `CodexSynapticGraphView`, filtros y acceso por accesorios |
| `NeoForgeNativeIntegrationTest` | 5 | Codecs custom de DataMaps, `DeepMyceliumSpecialEffects` (niebla/lightmap acotados), `ItemDecorator`, atributos/tooltips/milestones nativos, encantamientos Ola 3 y packs built-in |
| `PerfPrimitivesUnitTest` | 12 | Primitivas clean-room de rendimiento (`DirectMappedPredicateCache` 2-way MRU, `CompactVoxelVisibilityCache`, `PackedSectionIndex`, `PackedColorArgb`, `MycelialDirections`, `BitMaskedList`, `HashedReferenceList`, `SyncPayloadDeduplicator`, `SpatialCoalescer`), `HiveInfluenceMap` y `HiveBrainBlackboard.getModificationRevision()` |
| `CleanRoomAiCapabilitiesUnitTest` | 4 | Primitivas de IA clean-room (`HiveBtSelector`/`Sequence`/`DynamicGuard`, `HiveSteeringEngine`) |
| `HiveCycleAndEngramUnitTest` | 4 | Mutadores de Ciclo Post-Matriarca, puntuación/grados y reglas de `FieldEngramId` |
| `JavaCoreLibrariesIntegrationTest` | 4 | Topología `JGraphT` (`SynapticNetworkTopology`), bitsets `RoaringBitmap` (`MycelialSpatialBitset`), estadística/picos `Commons Statistics` y `Bucket4j` determinista |
| `OpenSourceApisIntegrationTest` | 4 | Cachés `Caffeine` en `PurificationZoneTracker`, geometría de overlays JourneyMap, listeners `ClientHiveCache`, validación de bindings KubeJS y guarda opcional TOP |
| `HomeostasisPersistenceTest` | 3 | Carga NBT histórica, preservación del orden de chunks activos `fastutil`/`HashMap` tras inserción/eliminación y regresión de expiración |
| `PostMatriarchExpeditionRulesTest` | 7 | Reglas de ruta/jardín/`SYNAPSE`, contramedidas adaptativas, Tríada Resonante, Corredores Micorrízicos (`32..256m`), Asedios Vivos, Directivas Tácticas, Peligros/Anclas Interdimensionales y `EcosystemSynergyEngine` |
| `MycelialArchitectureTest` | 25 | ArchUnit (`./gradlew archTest` / `task verify:arch`): `ClientServerBoundary` (4), `MixinIsolation` (4: paquete `@Mixin`, mixins comunes sin cliente, solo interfaces `@Accessor`/`@Invoker` y `@Unique` en helpers), `OptionalCompatIsolation` (2: 10 APIs `compileOnly`), `LayerAndDomainBoundaries` (5: `datagen`, `test`, `config`, `entity.ai.brain`, `recipe`/`data`), `RuntimeHygiene` (3: sin `System.out/err`/`printStackTrace`, `JUL`, ni `Thread.sleep`), `NeoForgeConventions` (5: ubicación de `DeferredRegister`, `CustomPacketPayload`, `AbstractContainerMenu`, `Screen` y `BlockEntity`) y `PackageCycles` (2: aciclicidad en `entity.ai.brain.*` y `compat.*`) |
| `CombatPoseTransitionTest` | 2 | Transiciones de poses de combate y suavizado en modelos |
| `SpringAnimationTest` | 1 | Amortiguación armónica/spring de extremidades en `ModelStudio` |
| `OutbreakNeoForgeApiTest` | 3 | Codec/helpers de `OutbreakSubstrateData` y eventos `MycelialOutbreakEvent.PreSpawn`/`Growth` |

> **Nota `:pitest`:** La tarea `:pitest` se filtra perezosamente vía `objects.fileCollection()` (reporte en `build/reports/pitest/mutations.csv`, consultable con `get_latest_pitest_report()`). Para validación completa estándar usa `run_gradle_task(["runData", "test", "build", "runGameTestServer"], isolated_gametests=True)` y `get_latest_junit_report()`.

---

## 2. `@GameTest` NeoForge (**261** tests en **83** batches, ~6–12 s)

- **Ejecución aislada canónica:** `await call_tool("run_gradle_task", {"tasks": ["runGameTestServer"], "isolated_gametests": True, "no_daemon": True, "max_workers": 1})` (usa `artifacts/diagnostics/isolated-gametest-server` sin contaminar mundos del usuario).
- **Ejecución filtrada (`gametest_filter`) y tiempos por batch (`get_latest_gametest_timings`):** `await call_tool("run_gradle_task", {"tasks": ["runGameTestServer"], "isolated_gametests": True, "gametest_filter": "homeostasis,entity_ai_*"})` y `await call_tool("get_latest_gametest_timings", {"isolated": True})`.
- **Inspección por batch:** `await call_tool("list_gametests", {"batch_filter": "hive_brain"})`.

| Categoría | Batches registrados (`83` totales) | Cobertura / Tests destacados |
| --- | --- | --- |
| Núcleo e IA `HiveBrain` / `HiveMind 5.0` | `hive_brain_clean_room` (9), `hive_brain_clean_room_core` (1), `hive_htn_v2` (3), `hive_mind_cognitive` (1), `hive_mind_order2_loop` (3), `chimera_evolution` (1), `entity_ai_weaver` (4), `entity_ai_stalker_combat` (1), `entity_ai_local` (2), `entity_ai_spitter_brain` (1), `swarm_coordinator_isolated` (1), `spitter_regroup_utility` (1), `stalker_flank` (1), `rally_squad_movement` (1), `hive_state_sync` (1), `algorithm_integration` (9) | Motor `HiveBrain` 2.0–4.5 (Utility/HTN 2.0 puntuado + barreras + reparación + gates Colonia/Quimera + Squad Blackboard/Quórum/DeferredPathfinder, Cortex, herencia/contrajuego sináptico, Context Steering 3D, Governor, `/mycelial ai htn`), `HiveMind 5.0` (`hive_mind_cognitive`, `hive_mind_order2_loop`: `HivePredictiveCortex` orden 2 + Choque en Cascada + `7` hábitos + feedback HTN-Campaña + `/mycelial mind`), evolución/mutación de quimera aislada, 20/20 entidades `HiveBrainOwner` |
| Hifas Verlet 3D y Acústica | `hyphal_route_veins` (7), `hyphal_route_ambush` (1), `hyphal_verlet_filament` (10) | Física Verlet (sub-stepping, catenaria, `SolverWorkspace`, Catmull-Rom cache), `VoxelShape`/aristas/fluidos, red vascular causal + anastomosis, 4 morfologías en red con histéresis + sesgo doctrinal/epigenético + morph-lerp 3D + persistencia NBT (`EXPLORATORY` antena que arma `TENDON`es / `ARTERIAL` relevo metabólico + purga dual / `TENDON` lazo armado + latigazo físico / `SPORANGIAL` sacos 3D cosechables + nube táctica), cauterización, injerto simbiótico, ruptura localizada, tigmotropismo vivo, crecimiento trópico y emboscada táctica aislada |
| Colonia Soberana y Dialectos | `colony_integration` (1), `colony_dialect_integration` (1), `colony_dialect_journey` (1), `colony_creative_override` (1), `colony_progression_gate` (1), `colony_ownership_auth` (1), `colony_symbiont_incubation` (1), `dialect_live_navigation` (1), `sovereign_colony_sync` (1), `sovereign_nexus_hopper` (1), `sovereign_nexus_upgrade` (1), `sovereign_rival_raid` (1), `blockbench_3d_shapes` (1) | Incubación, tolvas, mejoras T1–T3, bloqueo Post-Matriarca, navegación real de aprendiz, conflictos de dialecto y `VoxelShape`/sync visual 3D |
| Ecosistema, Progresión y UX | `acquisition_difficulty` (1), `ecosystem_purpose` (1), `first_outbreak_research` (1), `four_act_progression` (1), `full_endgame_integration` (2), `expedition_epigenetic_endgame` (4), `homeostasis` (6), `general_polish` (1), `purge_volatile_buffer` (1) | 4 capas funcionales, progresión de 4 actos, expediciones Post-Matriarca / Tríada Resonante, mantenimiento/cargas de estaciones, homeostasis, remisión y limpieza de búfer volátil |
| Worldgen y Estructuras | `sinkhole_ecosystem` (1), `worldgen_sinkhole_adaptation` (1), `worldgen_outbreak_adaptation` (1), `worldgen_outbreak_growth_epigenetics` (1), `worldgen_surface_emergence_epigenetics` (1), `worldgen_outbreak_neoforge_api` (3), `worldgen_terrain_balance` (3), `worldgen_epigenetic_stratum` (1), `worldgen_audit_epigenetics_sinkhole` (1), `worldgen_doctrine_fortification` (1), `worldgen_citadel_adaptation` (1), `worldgen_engram_templates` (1), `worldgen_nether_biome_and_pieces` (1), `structures` (5), `structures_surface_hive` (1), `architectural_reflection` (1), `outbreak_and_hive_fixes` (1), `outbreak_cave_seed` (1), `outbreak_worldgen` (2), `outbreak_grown_sinkhole` (1), `outbreak_grown_surface` (1), `outbreak_growth_to_surface` (1), `outbreak_surface_source` (1), `outbreak_surface_structures` (1), `outbreak_vertical_taproot` (1), `surface_hive_feature` (1), `blind_spot_outbreak` (1) | Topografía `deep_mycelium` `0..192`, Sima Micelial de 3 estratos, brotes (`MycelialOutbreakFeature`), crecimiento (`OutbreakNaturalGrowth`) y emergencia superficial (`OutbreakSurfaceEmergence` / `SurfaceOutbreakFissure`) adaptados por bioma + epigenética + `HiveDoctrine`, DataMap `outbreak_substrate` + eventos `MycelialOutbreakEvent`, procesador epigenético (paridad 5 estructuras), procesador por `HiveDoctrine`, meteorización por bioma (Overworld + Nether), adaptación de ciudadelas (`MatriarchCitadel` WFC + `TwistedCitadel` `engram_vault`), telemetría epigenética/sumideros en `WorldgenAuditEngine`, pilares/meteorización multi-pieza (`hive_sanctum` `engram_sanctuary`, Nether/End) |
| Integración, Mixins y Generales | `defaultBatch` (116), `campaign_old_progression` (1), `campaign_matriarch` (1), `campaign_migration` (1), `symbiotic_blade_arc` (1), `mixin_infrastructure` (3), `open_source_apis` (1), `java_core_libraries` (1), `neoforge_integration_cures` (1), `neoforge_wave4_integration` (5), `neoforge_wave4_neuro_epigenetic` (1), `neoforge_wave4_signal_warfare` (1), `neoforge_wave4_structure_assimilation` (1), `cross_system_integration` (1), `lifecycle_cache_isolation` (1) | Mecánicas base, arco simbiótico (`SymbioticBlade`), UX/conectividad vóxel, curas, Ola 4 NeoForge (`ChunkEpigeneticsData`, FE capabilities, `DataMapEntryIngredient`, `MycelialConfigCondition`, eco neuro-epigenético, guerra de señales hifales, asimilación funcional de estructuras, `AnvilUpdateEvent`/`ItemAttributeModifierEvent`), librerías core, mixins y aislamiento de cachés al descargar dimensiones |

---

## 3. Pruebas Visuales y Lifecycle Client (`build.gradle`)

| Tarea Gradle | Modo / Propiedad (`tasks` / `visual_smoke_mode`) | Directorio aislado (`artifacts/diagnostics/`) | Qué verifica |
| --- | --- | --- | --- |
| `runVisualSmoke` | `visual_smoke_mode="default"` (o `""`) | `run/screenshots/visual_smoke_mobs.png` | Escena principal de mobs, flores y bloques (`check_visual_regression`) |
| `runVisualSmoke` | `visual_smoke_mode="dialect"` (`-PdialectVisualSmoke=true`) | `dialect-visual-client/` | Pantalla adaptativa `SovereignNexusScreen` + pestaña de Dialectos |
| `runVisualSmoke` | `visual_smoke_mode="relic"` (`-PrelicVisualSmoke=true`) | `relic-visual-client/` | Escena visual de reliquias y efectos |
| `runVisualSmoke` | `visual_smoke_mode="weapon"` (`-PweaponVisualSmoke=true`) | `relic-visual-client/` | Poses y render de armas adaptativas |
| `runVisualSmoke` | `visual_smoke_mode="particle"` (`-PparticleVisualSmoke=true`) | `particle-visual-client/` | Renderizado aditivo y galería in-game de partículas |
| `runVisualSmoke` | `visual_smoke_mode="expedition"` (`-PexpeditionVisualSmoke=true` + `-PexpeditionHoldTicks`, `-PexpeditionForceFailure`, `-PexpeditionReloadWorld`, `-PexpeditionReloadPulse`, `-PexpeditionKeepSmokeEntities`) | `expedition-visual-client/` | Escena de expediciones, flores recuperadas y recarga en cliente |
| `runVisualSmoke` | `visual_smoke_mode="campaign_persistence"` (`-PcampaignPersistenceSmoke=true`) | `run/` (`-PexpeditionSmokeDirectory`) | Persistencia en disco de evidencias y puertas de campaña |
| `runVisualSmoke` | `visual_smoke_mode="campaign_route"` (`-PcampaignRouteSmoke=true`) | `run/` | Finalización real de ruta de 3 pulsos y primer ciclo |
| `runVisualSmoke` | `visual_smoke_mode="campaign_scanner"` (`-PcampaignScannerSmoke=true`) | `run/` | Lecturas de predicción cognitiva y ancla de quórum en `BioScanner` |
| `runVisualSmoke` | `visual_smoke_mode="campaign_boss_shield"` (`-PcampaignBossShieldSmoke=true`) | `campaign-boss-shield-smoke/` | Escudo mecánico adaptativo de jefe en campaña |
| `runAnimationVisualSmoke` | `-PanimationPair=<par>` (ej. `brute_warden`), `-PanimationHideEmissive`, `-PanimationRank` | `animation-visual-client/` | Poses/animaciones de combate y capas emisivas |
| `runStructureVisualSmoke` | Sin flags extra + `check_structure_visual_regression()` | `structure-visual-client/` | `5/5` capturas de estructuras (SSIM/pHash/LPIPS deterministas) |
| `runHiveLifecycleSmoke` | `-PhiveLifecycleForceFailure`, `-PhiveLifecycleHoldTicks` | `hive-lifecycle-client/` | Ciclo completo de cliente integrado de la Colmena |

---

## 4. Smoke RCON Headless (**26** escenarios en `verify all`)

- **Suite completa aislada:** `start_smoke_server()` → `run_rcon_verify_suite(include_worldgen_audit=True)` → `stop_smoke_server(cleanup_dir=True)`.
- **Verificación individual:** `run_live_verify_scenario(scenario=...)` con cualquiera de los `26` escenarios (`projectile_adaptation`, `pylon_containment`, `boss_encounter`, `tier2_synergy`, `synaptic_network`, `symbiosis`, `units`, `expansion`, `tide`, `counteroffensive`, `arsenal`, `mycorrhizal`, `hive_ai`, `chimera`, `memory`, `tactical_ai`, `field_ai`, `hyphal_siege`, `loot`, `homeostasis`, `polish`, `dimension_progression`, `cycles`, `colony`, `sinkhole`, `epigenetics`, `assimilation`) o `worldgen`.
- **Presets paramétricos en `run_live_scenario`:** `progression_ramp`, `swarm_load`, `diplomacy_and_memory`, `homeostasis_and_dimension`, `colony_and_dialects`, `cycles_and_endgame`, `sinkhole_and_worldgen`, `audio_and_ai`, `hive_cognitive_and_htn`, `epigenetics_and_assimilation`, `expedition_and_anchors`, `full_smoke_matrix`, `custom`.

---

## 5. Suites Python de Studios y MCP (`scripts/`)

| Estudio / Puente | Herramienta / Comando | Tests | Alcance |
| --- | --- | --- | --- |
| Model Studio | `run_model_studio(check_only=True, run_tests=True)` | 69 | `test_entity_specs.py`, `test_models.py`, `test_visual_regression.py`, `test_bbmodel_exports.py`, `test_blender_baker.py` (`69` pruebas en conjunto; `20` EntityModels, `94` `.bbmodel`, `blender_baker.py` AO UV **20/20** + `entity_ao_contact_sheet.png`, UV manifests, geometría 3D) |
| Texture Studio | `run_texture_studio(check_only=True, pbr=True, run_tests=True)` | 59 | Oklab/SDF/LabPBR `_n`/`_s` (100% cobertura, `171` pares, AO 3D Blender **20/20** entidades + 5 castas de `colony_symbiont`), `reference_analyzer.py` (`kmeans`/`median_cut`/`octree`/`bayer4`/`floyd`), `labpbr_tools.py` (`convert_standard_pbr_*`, `blend_baked_ao`, `validate_labpbr_directory`, `Non-Color`), `material_maker_bridge.py` (`1.8` + `mm_wait_device.gd` + biblioteca Oklab `baked_materials/` para `mycelial_stone`, `mycelial_arch_brick`, `chitin_pillar_top`, `mycelial_chitin_plate`), dual-root `ReclaimedBloom`, atlas GUI I–IV |
| Particle Studio | `run_particle_studio(check_only=True, run_tests=True)` | 6 | `34` partículas procedurales y `particles/*.json` |
| Sound Studio v9 | `run_sound_studio(check_only=True, run_tests=True)` + `audit_sound_masking` + `inspect_sound_event` | 25 | `226` eventos / `596` `.ogg`, `95` stems RTX, True-Peak 4x, costuras `11` loops, matriz Bark `11×20` (`220` pares) GPU/CPU |
| Codex Studio | `run_codex_studio(check_only=True, run_tests=True)` | 5 | `12` capítulos / `62` entradas / `271` páginas, paridad EN/ES + Modonomicon |
| Structure Studio | `run_structure_studio(check_only=True)` | — | Comparación temporal de inventario y NBT descomprimido (`36` `.nbt` en `4` grupos) |
| JMH Benchmarks | `list_jmh_benchmarks()` + `run_gradle_task(["jmhClasses"])` / `["runJmh"]` / `["runVoxelJmh"]` / `["runPerfJmh"]` (`jmh_include="..."`) | 20 `@Benchmark` | `HomeostasisMapBenchmark` (`7` métodos, `@Param({"256","4096"})`) + `OptimizationPrimitivesBenchmark` (`11` métodos: caché 2-way, enums cacheados, visibilidad 2-bit, `Long2ObjectOpenHashMap`, iteración `BitSet.nextSetBit`, coalescing `Long2IntOpenHashMap`) + `VoxelVisitedBenchmark` (`2` métodos, `@Param({"16","32"}) × {"compact","sparse"}`) |
| FastMCP Bridge (Unit & Lifecycle) | `run_bridge_self_tests()` (`unittest` `test_live_lifecycle.py` + `test_bridge_unit.py` + `py_compile` incl. `tools/*.py`) + `audit_codemode_sync()` + `.githooks/` (`task hooks:install`) | 66 unit | Puertos, cierres concurrentes, Mixins, 8 submódulos en `tools/`, `get_repo_status`, `animation_pair`, `runPerfJmh`/`jmh_include`, 24 registros sin falsos positivos de `TagKey`, `perf_primitives` en `get_hive_ai_overview`/snapshots, `get_live_mind_status`, preset `hive_cognitive_and_htn`, `get_memory_tail(include_summary=True)`/`search_memory`/`mycelial://memory/summary`, fallback `.gradle-user-home` + TLS `JKS` `--no-daemon` + caché global offline, `gradle_home`, `gradle_lock`, telemetría `fallbacks`/`uptime_secs`/`last_ms`, recarga multi-archivo, `list_jmh_benchmarks`, `run_preflight_audit` (`include_lint`), `run_clean_slop_check`, `get_latest_quality_report`, `run_verify_mod` (`game_test_filter`/`skip_studios`), saneamiento `GIT_CONFIG_*`, `git_hook_runner.py` (incl. `spotlessCheck` selectivo en `.java` de `main`/`test`), `cleanup_diagnostics`, `package_dist`, anti-drift `codemode_sync` (incl. batches `@GameTest`) y snapshots |
| FastMCP Bridge (E2E) | `python scripts/mcp/test_server.py` (local completo o `--ci` en `verify.yml` Ubuntu CI) | suite e2e | Handshake `CodeMode`, 98 tools, recursos MCP (`mycelial://memory/summary`), RCON mock (`mind status`/`ai perf`/`epigenetics status`/`assimilation status`), telemetría `fallbacks`/`uptime_secs`, calidad/diagnósticos anti-slop, validadores de parámetros |
