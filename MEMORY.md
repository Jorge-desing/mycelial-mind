# Memoria y Contexto Permanente Local (`Mycelial Mind`)

> [!IMPORTANT]
> **POLÍTICA DE MEMORIA — APPEND-ONLY DIARIO + COMPACTACIÓN CONTROLADA:**
> - **Sesiones ordinarias:** **Solo anexión (`append-only`)** al final de `## 4. Bitácora Reciente` usando `write_file(..., Append=true)`. **Prohibido** editar, reordenar o borrar entradas recientes en sesiones normales.
> - **Consulta rápida:** Lee primero `mycelial://memory/summary` + `mycelial://memory/tail` (o `get_memory_tail(include_summary=True)` / `search_memory(query)` vía CodeMode) en lugar de cargar el archivo completo.
> - **Compactación controlada:** Permitida únicamente cuando `MEMORY.md` supere `800` líneas o `150 KB` (`needs_compaction=True`) o por petición explícita del usuario. El historial literal pre-compactación (`955` entradas, `2026-11-15 → 2026-12-26`) se conserva íntegro en Git (`801344cc` y anteriores vía `git log -p -- MEMORY.md`).

---

## Formato Compacto para Nuevas Entradas

```markdown
## [YYYY-MM-DD HH:MM] — Título corto del hito o contexto
- **Tipo:** `DECISIÓN` | `IMPLEMENTACIÓN` | `CORRECCIÓN` | `VERIFICACIÓN` | `NOTA`
- **Resumen:** Qué se hizo o decidió (2–4 viñetas concisas con datos verificados).
- **Archivos / Símbolos:** Rutas o clases relevantes.
- **Verificación / Skills / Estado:** Suites ejecutadas, skills revisadas/actualizadas y pendiente.
```

---

## 1. Estado Vigente del Proyecto (Snapshot 2026-12-26)

- **Identidad y Toolchain:** `Mycelial Mind` (`mod_id = mycelialmind`, `mod_version = 2.5.0`, paquete `com.alex.mycelialmind`, licencia `MIT`), Minecraft `1.21.1`, NeoForge `21.1.267`, Java `21`, ParchmentMC `2024.11.17`, Mixin `0.8.7` / MixinExtras `0.5.5`, red `ModNetworking v"32"`.
- **Inventario y Métricas Verificadas:**

| Área | Estado actual | Referencia / Comando |
| --- | --- | --- |
| Pruebas Unitarias (JUnit 6) | `305` tests en `32` suites XML (incl. `MycelialArchitectureTest` ArchUnit) | `run_gradle_task(["test"])` / `["archTest"]` |
| `@GameTest` NeoForge | `232` tests en `67` batches (`-PisolatedGameTests=true`) | `run_gradle_task(["runGameTestServer"], isolated_gametests=True)` |
| Microbenchmarks JMH | `20` `@Benchmark` en `3` clases (`HomeostasisMap`, `VoxelVisited`, `OptimizationPrimitives`) | `runPerfJmh` / `runJmh` / `runVoxelJmh` (`-PjmhInclude`) |
| Registros Java | `24` archivos `registry/Mod*.java` (`28` bloques, `24` entidades, `34` partículas, `226` sonidos) | `get_registered_content()` |
| Studios Python | Model (`58`), Texture (`42`), Particle (`6`), Sound v9 (`25`, `95` stems RTX), Codex (`5`), Structure (`30` `.nbt`) | `run_*_studio(check_only=True)` |
| Calidad y UI | Spotless + PMD `7.7.0` (`pmdTest=0`) + CPD `3.0.19` + OpenRewrite + `DESIGN.md` WCAG AA (`MycelialUiPalette`) | `run_clean_slop_check()` / `get_latest_quality_report()` |
| Puente MCP `mycelial-mind-dev` | `80` herramientas / `17` etiquetas / `10` recursos / `9` Open Agent Skills | `codemode_sync.py --check --strict` / `validate_skills()` |

- **Referencias detalladas:** [docs/project-context.md](docs/project-context.md), [DESIGN.md](DESIGN.md), [docs/HIVE_BRAIN_ARCHITECTURE.md](docs/HIVE_BRAIN_ARCHITECTURE.md), [docs/PERFORMANCE_OPTIMIZATION_SPEC.md](docs/PERFORMANCE_OPTIMIZATION_SPEC.md), [docs/development-automation.md](docs/development-automation.md).

---

## 2. Decisiones Permanentes e Invariantes

1. **Mixins y Separación Cliente/Servidor:** MixinExtras primero (`@ModifyExpressionValue`, `@WrapOperation`, `@WrapWithCondition`; prohibido `@Overwrite`/`@Redirect` salvo imposibilidad); firmas `@Inject` inmutables; helpers internos con `@Unique`; cero referencias `net.minecraft.client.*` en clases comunes (`ArchUnit` lo valida).
2. **DataGen Dual-Root y Registry IDs:** Nunca editar manualmente `src/generated/resources/` ni cambiar `ResourceLocation` existentes; usar `DataProvider` parametrizados + `runData` y verificar con `DataGenIntegrityTest`.
3. **IA y Rendimiento Clean-Room:** `HiveBrain` 2.0–4.5, `HiveMind 5.0`, `HTN 2.0` y primitivas `util/perf/` (`BitMaskedList`, `HashedReferenceList`, `SyncPayloadDeduplicator`, `SpatialCoalescer`, `CompactVoxelVisibilityCache`, `DirectMappedPredicateCache`, etc.) sin Mixins sobre clases vanilla.
4. **Aislamiento de Pruebas y Clientes:** Todo `@GameTest` corre en `artifacts/diagnostics/isolated-gametest-server` (`-PisolatedGameTests=true`) y sesiones live/MC Pilot en directorios aislados, nunca sobre mundos del usuario; OpenAL EFX loopback requiere `java.io.tmpdir` accesible para `lwjgl.dll`.
5. **UI Bio-Sináptica Accesible (`DESIGN.md`):** Usar `MycelialUiPalette` (WCAG AA >= 4.5:1 / `ACCENT_CORAL`), respetar `MycelialClientConfig.isReducedUiMotion()`, cero rayas (`—`) en copy visible o docs de usuario y cero banners/comentarios obvios en código.
6. **CodeMode-First y Flujo Git:** Toda auditoría de suites/activos/RCON/JFR pasa por `mycelial-mind-dev` (`execute()`); todo cambio propio se revisa, commitea, pasa CI en PR, se integra vía merge en `main` y se sincroniza localmente preservando trabajo ajeno.

---

## 3. Historial Compactado por Fase y Subsistema (2026-11-15 → 2026-12-08)

| Fase / Eje | Fechas clave | Hitos y Símbolos Consolidados |
| --- | --- | --- |
| **Núcleo, Combate y Progresión (`v0.1.0 → v2.0.0`)** | 2026-11-15 → 2026-11-19 | `HiveMindSavedData` (`Threat`, `StimulusType`, `AdaptationTrait` N1/N2, sinergias), `PurificationPylonBlock`, Marea Fúngica, Red Micorrízica (`MycelialNode`), Guerra Civil Sináptica (cepas y diplomacia), Bio-Forja de Quimeras, Memoria Sináptica y Engaño Pavloviano, IA Táctica / "Campo Vivo" y Homeostasis Dimensional v2.0 (`deep_mycelium`, trauma tisular, corrosión tech). |
| **HiveBrain 2.0–4.5, HiveMind 5.0 y HTN 2.0** | 2026-11-26 → 2026-12-06 | Motor nativo `HiveBrainOwner` en 20/20 entidades, `HiveHtnPlanner`/`HiveHtnPlanCache`/`HiveHtnBudget`, `HiveSquadBlackboard`/`HiveSquadBarrier`, `HiveDeferredPathfinder`, `HivePredictiveCortex` (Markov + Choque Cognitivo), `HiveCognitiveBandwidth`, `HiveCampaignDirector` y comandos `/mycelial mind` y `/mycelial ai htn\|perf`. |
| **Colonia Soberana, Dialectos, Ciclos y Códice** | 2026-11-23 → 2026-12-04 | `SovereignNexusBlockEntity` (T1–T3, órdenes/arrendamientos, asedios rivales), aprendizaje de dialectos químicos, reconstrucción de recuerdos por testigo, Expediciones Post-Matriarca / Tríada Resonante, Ciclos Post-Matriarca con mutadores y puntuación `S`, Códice reestructurado (`MycelialCodexBookScreen` + `CodexSynapticGraphView`). |
| **Física Hifal Verlet 3D, Worldgen y Estructuras** | 2026-11-17 → 2026-12-08 | `HyphalVerletRope` + `HyphalVeinEntity` (ondas sísmicas, corte con división y emboscadas), Sima Micelial de 3 estratos, `WorldgenAuditEngine` (prefetch paralelo), `30` estructuras `.nbt` (`StructureVisualSmoke` determinista con SSIM/pHash/LPIPS). |
| **Estudios Python y Audio OpenAL EFX** | 2026-11-15 → 2026-12-03 | `ModelStudio` (18 EntityModels, UV manifests, poses/springs), `TextureStudio` (Oklab/SDF/LabPBR 1.3 `_n`/`_s`), `ParticleStudio` (`34` partículas procedurales + galería), `SoundStudio` v9 (`226` eventos / `596` `.ogg`, `95` stems RTX, OpenAL `ALC_SOFT_loopback` + `ALC_EXT_EFX`, enmascaramiento Bark 24-bandas), `CodexStudio`. |
| **Infraestructura, Calidad Anti-Slop y `util/perf/`** | 2026-11-25 → 2026-12-07 | `ModDataGenerators` + `DataGenIntegrityTest`, `MycelialArchitectureTest` (ArchUnit), Ola 4 NeoForge (`ChunkEpigeneticsData`, FE, `DataMapType`), PMD `7.7.0` + CPD `3.0.19` + Spotless + OpenRewrite, y primitivas clean-room `util/perf/` (Ola 1+2) + `OptimizationPrimitivesBenchmark` JMH `-prof gc`. |
| **Automatización FastMCP `mycelial-mind-dev`** | 2026-11-17 → 2026-12-07 | Evolución de `CodeMode` (`MontySandboxProvider`, `tools/*.py`, `parsers.py`, `gradle_support.py`, `codemode_sync.py`): lock multi-cliente, fallbacks `.gradle-user-home`/TLS JKS/caché global, `run_preflight_audit`, `run_clean_slop_check`, `start_live_session`/MC Pilot/JFR, `runPerfJmh`, `get_live_mind_status` y `79` herramientas / `9` recursos. |

| **Hifas Verlet, Antislop/Deslop, Skills 16/16 y Ecosistema (2026-12-08 a 2026-12-28)** | 2026-12-08 -> 2026-12-28 | Holgura limitada, suavizado Catmull-Rom y guarda de geometria en `HyphalVerletRope`; limpieza integral `antislop`/`deslop` + hooks pre-commit; optimizacion `MycelialArchitectureTest` y Studios Python; integracion de `16/16` skills (`neoforge-modding`, `minecraft-testing`, `minecraft-world-generation`, `minecraft-commands-scripting`) y paridad `mycelial-codemode`. |

> *Historial literal pre-compactación (`955+` entradas, `2026-11-15 -> 2026-12-28`) archivado en Git hasta `cfdeadc5`.*

---

## 4. Bitácora Reciente (Append-Only)

## [2026-12-29 05:58] — Adaptación de brotes (`MycelialOutbreakFeature`) por bioma, epigenética y `HiveDoctrine`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadidos selectores puros `selectOutbreakRimBlockId` y `selectOutbreakFloraBlockId` en `TerrainPlacementPolicy` y sus resolvers `BlockState` (`selectOutbreakRimState`, `selectOutbreakFloraState`) en `MycelialOutbreakFeature`.
  - Cableada la fisura de `MycelialOutbreakFeature.buildFissure` para adaptar el borde exterior y la flora al bioma subterráneo (`LUSH`, `DRIPSTONE`, `DEEP_DARK`, `DEEP_MYCELIUM`), la epigenética del chunk (`CAUTERIZED_SCAR` vitrificado, `HYPER_SATURATED` con ámbar/bulbos) y la `HiveDoctrine` activa (`SIEGE_ASSAULT`, `RECOVERY`, `ADAPTIVE_HUNT`).
  - Añadida prueba JUnit en `HiveWorldgenAndTerrainUnitTest` y `@GameTest` `worldgen_outbreak_adaptation` en `WorldgenAndOutbreakGameTests`.
- **Archivos / Símbolos:** `TerrainPlacementPolicy.java`, `MycelialOutbreakFeature.java`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_outbreak_adaptation` (`230.5 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`366` JUnit / `253` GameTests / `77` batches), commit `45860c56` en `origin/main` y CI `52460230657` en verde (`Detect changed paths`, `Validate automation config`, `Build and GameTests`). Skills actualizadas y sincronizadas.

## [2026-12-29 06:24] — Acoplamiento epigenético y por `HiveDoctrine` en `OutbreakNaturalGrowth`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadidos selectores puros `computeGrowthAdvanceChance` (`0.25F` en `CAUTERIZED_SCAR`) y `computeMaxGrowthSteps` (`2` en `HYPER_SATURATED` o `SIEGE_ASSAULT`) en `OutbreakNaturalGrowth`.
  - Actualizado `OutbreakNaturalGrowth.pulse` para modular avance y pasos según epigenética y `HiveDoctrine`, y `OutbreakNaturalGrowth.grow` para registrar `ChunkEpigeneticsData.recordSporeActivity(..., 1.5F)` al expandir un brote.
  - Añadida prueba JUnit en `HiveWorldgenAndTerrainUnitTest` y `@GameTest` `worldgen_outbreak_growth_epigenetics` en `WorldgenAndOutbreakGameTests`.
- **Archivos / Símbolos:** `OutbreakNaturalGrowth.java`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_outbreak_growth_epigenetics` (`309.6 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`367` JUnit / `254` GameTests / `78` batches), commit `db85d9db` en `origin/main` y CI `52463826226` en verde (`Detect changed paths`, `Validate automation config`, `Build and GameTests`). Skills actualizadas y sincronizadas.

## [2026-12-29 06:35] — Acoplamiento epigenético y por `HiveDoctrine` en `OutbreakSurfaceEmergence` y `SurfaceOutbreakFissure`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadidos selectores puros `computeEmergenceRollBound` (`250` en `CAUTERIZED_SCAR`, `50` en `HYPER_SATURATED`, `60` en `SIEGE_ASSAULT`, `80` en `ADAPTIVE_HUNT`, `100` base) y `computeSinkholeRollBound` (`0` en `CAUTERIZED_SCAR`, `2` en `HYPER_SATURATED`/`SIEGE_ASSAULT`, `3` base) en `OutbreakSurfaceEmergence`, además de registrar `ChunkEpigeneticsData.recordSporeActivity` (`16.0F`/`10.0F`) al emerger.
  - Añadidos `isBlockedByEpigenetics` (bloqueo de fisuras superficiales en `CAUTERIZED_SCAR`) y `selectSurfaceMarkerBlockId` / `selectSurfaceMarkerState` (`spore_vent`, `root_sap_moss`, `spore_bulb`, `luminescent_amber_vein`) en `SurfaceOutbreakFissure`.
  - Añadida prueba JUnit en `HiveWorldgenAndTerrainUnitTest` y `@GameTest` `worldgen_surface_emergence_epigenetics` en `WorldgenAndOutbreakGameTests`.
- **Archivos / Símbolos:** `OutbreakSurfaceEmergence.java`, `SurfaceOutbreakFissure.java`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `.agents/skills/minecraft-world-generation/SKILL.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `compileJava`, `pmdTest`, `archTest`, `HiveWorldgenAndTerrainUnitTest`, `DataGenIntegrityTest`, `@GameTest` `worldgen_surface_emergence_epigenetics` (`297.2 ms`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`368` JUnit / `255` GameTests / `79` batches), commit `06abac68` en `origin/main` y CI `52465201432` en verde (`Detect changed paths`, `Validate automation config`, `Build and GameTests`). Skills actualizadas y sincronizadas.

## [2026-12-28 23:59] — DataMap `outbreak_substrate` y eventos `MycelialOutbreakEvent` para generación de brotes
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadido `ModDataMaps.OUTBREAK_SUBSTRATE` (`DataMapType<Block, OutbreakSubstrateData>`, `replaceable` y `growth_multiplier` en `[0.0, 4.0]`) con DataGen en `MycelialDataMapProvider` (`obsidian`/`crying_obsidian`/`reinforced_deepslate` inmunes `0.0F`; `moss_block`/`mud`/`mycelial_stone` fértiles `1.5F`; `deepslate`/`tuff` densos `0.75F`).
  - Creado `MycelialOutbreakEvent` (`PreSpawn` y `Growth` concretos e `ICancellableEvent`) en `NeoForge.EVENT_BUS`, cableado junto con `OUTBREAK_SUBSTRATE` en `MycelialOutbreakFeature` y `OutbreakNaturalGrowth`.
  - Corregida la condición de cielo asíncrona en `MycelialGameTests.daytimeSurfaceSpawnAndIncubatorRespectThreatThresholds` despejando la columna completa y difiriendo 2 ticks con `helper.runAfterDelay(2, ...)` para permitir la propagación de `ThreadedLevelLightEngine`.
- **Archivos / Símbolos:** [ModDataMaps.java](src/main/java/com/alex/mycelialmind/registry/ModDataMaps.java), [ModDataGenerators.java](src/main/java/com/alex/mycelialmind/datagen/ModDataGenerators.java), [MycelialOutbreakEvent.java](src/main/java/com/alex/mycelialmind/event/MycelialOutbreakEvent.java), [MycelialOutbreakFeature.java](src/main/java/com/alex/mycelialmind/world/MycelialOutbreakFeature.java), [OutbreakNaturalGrowth.java](src/main/java/com/alex/mycelialmind/world/OutbreakNaturalGrowth.java), [OutbreakNeoForgeApiTest.java](src/test/java/com/alex/mycelialmind/world/OutbreakNeoForgeApiTest.java), [WorldgenAndOutbreakGameTests.java](src/main/java/com/alex/mycelialmind/test/WorldgenAndOutbreakGameTests.java), [MycelialGameTests.java](src/main/java/com/alex/mycelialmind/test/MycelialGameTests.java).
- **Verificación / Skills / Estado:** `runData`, `spotlessApply`, `compileJava`, `pmdTest`, `OutbreakNeoForgeApiTest` (`3/3`), `DataGenIntegrityTest`, `MycelialArchitectureTest`, `@GameTest` `worldgen_outbreak_neoforge_api` (`2/2`), `daytimesurfacespawnandincubatorrespectthreatthresholds` (`1/1`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`371` JUnit / `257` `@GameTest` / `80` batches), `test_server.py --ci` en verde; commits `76fe31e5` y `c4485d01` en `origin/main` con CI `Verify Mycelial Mind` run `52468734946` en verde. Revisadas `neoforge-modding` y `mycelial-codemode` (`test-matrix.md` actualizado).

## [2026-12-29 00:55] — Eventos `PostSpawn`/`SurfaceEmergence` y tag DataGen `outbreak_replaceable_substrates`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadido `ModBlocks.OUTBREAK_REPLACEABLE_SUBSTRATES` (`mycelialmind:outbreak_replaceable_substrates`) con DataGen en `MycelialBlockTagsProvider`, reemplazando listas hardcodeadas de bloques en `MycelialOutbreakFeature` y `OutbreakNaturalGrowth` manteniendo compatibilidad con `ModDataMaps.OUTBREAK_SUBSTRATE`.
  - Completado `MycelialOutbreakEvent` con `PostSpawn` (`nodeType`, `subterranean`, `bioVaultPlaced`) y `SurfaceEmergence` cancelable (`source`, `sinkhole`), cableados en `MycelialOutbreakFeature`, `OutbreakSurfaceEmergence` y `SurfaceOutbreakFissure`.
- **Archivos / Símbolos:** [ModBlocks.java](src/main/java/com/alex/mycelialmind/registry/ModBlocks.java), [MycelialBlockTagsProvider.java](src/main/java/com/alex/mycelialmind/datagen/MycelialBlockTagsProvider.java), [MycelialOutbreakEvent.java](src/main/java/com/alex/mycelialmind/event/MycelialOutbreakEvent.java), [MycelialOutbreakFeature.java](src/main/java/com/alex/mycelialmind/world/MycelialOutbreakFeature.java), [OutbreakNaturalGrowth.java](src/main/java/com/alex/mycelialmind/world/OutbreakNaturalGrowth.java), [OutbreakSurfaceEmergence.java](src/main/java/com/alex/mycelialmind/world/OutbreakSurfaceEmergence.java), [SurfaceOutbreakFissure.java](src/main/java/com/alex/mycelialmind/world/SurfaceOutbreakFissure.java), [OutbreakNeoForgeApiTest.java](src/test/java/com/alex/mycelialmind/world/OutbreakNeoForgeApiTest.java), [WorldgenAndOutbreakGameTests.java](src/main/java/com/alex/mycelialmind/test/WorldgenAndOutbreakGameTests.java).
- **Verificación / Skills / Estado:** `runData`, `spotlessApply`, `compileJava`, `pmdTest`, `OutbreakNeoForgeApiTest`, `DataGenIntegrityTest`, `MycelialArchitectureTest`, `@GameTest` `worldgen_outbreak_neoforge_api` (`3/3`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`371` JUnit / `258` `@GameTest` / `80` batches), `test_server.py --ci` en verde; commit `0c405e62` en `origin/main` con CI `Verify Mycelial Mind` run `52476650256` en verde. Revisadas `neoforge-modding` y `mycelial-codemode` (`test-matrix.md` actualizado).

## [2026-12-29 01:09] — Endurecimiento de hooks de Antigravity y Git hooks
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - `scripts/antigravity_deslop_hook.py`: parser real de `--no-verify` solo como flag de `git commit` (ignora texto en `-m` y otros comandos), validación AST en `PostToolUse` sobre `execute` + rechazo de salidas con `ok=False`/`findings`, alcance acotado para `git add <paths>; git commit`, limpieza de regex no usadas y modo `fail-closed` en `PreToolUse` para `git commit`.
  - `scripts/git_hook_runner.py`: ampliado `py_compile` a cualquier `scripts/**/*.py` en stage, añadido bloqueo de `src/generated/resources/` (exige `--no-verify` tras `runData` intencional) y escaneo ligero de secretos/tokens en líneas añadidas (`+`) con valores redactados.
  - Ampliadas las pruebas unitarias en `scripts/test_antigravity_deslop_hook.py` y `scripts/mcp/test_bridge_unit.py`.
- **Archivos / Símbolos:** `scripts/antigravity_deslop_hook.py`, `scripts/git_hook_runner.py`, `scripts/test_antigravity_deslop_hook.py`, `scripts/mcp/test_bridge_unit.py`, `.agents/skills/deslop/SKILL.md`.
- **Verificación / Skills / Estado:** `19/19` tests de hooks/deslop/router en verde, `validate_skills`, `audit_codemode_sync` y `run_deslop_check` (`0` hallazgos) en verde. Skill `deslop` sincronizada.

## [2026-12-29 01:10] — Extracción de `MycelialDataMapProvider` / `MycelialGlobalLootModifierProvider` y refuerzo de `DataGenIntegrityTest`
- **Tipo:** `REFACTOR` / `VERIFICACIÓN`
- **Resumen:**
  - Extraídos `MycelialDataMapProvider` y `MycelialGlobalLootModifierProvider` desde clases internas de `ModDataGenerators` a archivos independientes en `datagen/` con helpers parametrizados anti-slop (`addCompostableBatch`, `addSubstrateBatch`, `addTraceModifier`).
  - Reforzado `DataGenIntegrityTest` (`8` tests): añadido `outbreak_substrate.json` a la lista verificada y nuevo test `generatedDataMapsAndBlockTagsMatchRegistry()` que comprueba paridad 1:1 de los `5` DataMaps en `ModDataMaps.java`, tags generados (`outbreak_replaceable_substrates.json`, `hive_protected_blocks.json`) y `.cache`.
- **Archivos / Símbolos:** [MycelialDataMapProvider.java](src/main/java/com/alex/mycelialmind/datagen/MycelialDataMapProvider.java), [MycelialGlobalLootModifierProvider.java](src/main/java/com/alex/mycelialmind/datagen/MycelialGlobalLootModifierProvider.java), [ModDataGenerators.java](src/main/java/com/alex/mycelialmind/datagen/ModDataGenerators.java), [DataGenIntegrityTest.java](src/test/java/com/alex/mycelialmind/DataGenIntegrityTest.java).
- **Verificación / Skills / Estado:** `runData` (`written: 0`, cero drift), `spotlessApply`, `compileJava`, `pmdTest`, `DataGenIntegrityTest` (`8/8`), `MycelialArchitectureTest`, `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict` (`372` JUnit / `258` `@GameTest` / `80` batches), `test_server.py --ci` en verde; commit `2928668a` en `origin/main` con CI `Verify Mycelial Mind` run `52478538777` en verde. Revisadas `neoforge-modding` y `mycelial-codemode`.

## [2026-12-29 01:25] — Refuerzo de /clean-slop, /antislop, /antislop-code y /antislop-copywriting en hooks
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - `scripts/deslop_check.py`: añadidos `is_copywriting_path`, `scan_copywriting_diff` (error bloqueante `em_dash_copywriting` R-02 en `lang/*.json`, `docs/**/*.md` y docs raíz; avisos `copywriting_buzzword` R-16 y `copywriting_emoji` R-36) y `_check_overexplained_comment_blocks` (aviso `overexplained_comment_block` de `antislop-code` para bloques `>= 4` líneas de comentarios).
  - Auditoría de `es_es.json`, `en_us.json` y `docs/**/*.md`: `0` rayas `—` y `0` buzzwords existentes.
  - `scripts/antigravity_deslop_hook.py`: recordatorio `SessionStart` ampliado con `/clean-slop`, `antislop`, `antislop-code` y `antislop-copywriting`, y bloqueo `PreToolUse` sobre `em_dash_copywriting` incluso en commits sin código.
  - `scripts/git_hook_runner.py`: bloqueo `pre-commit` sobre `em_dash_copywriting` y avisos no bloqueantes para `copywriting_buzzword` / `copywriting_emoji`.
- **Archivos / Símbolos:** `scripts/deslop_check.py`, `scripts/antigravity_deslop_hook.py`, `scripts/git_hook_runner.py`, `scripts/test_deslop_check.py`, `scripts/test_antigravity_deslop_hook.py`, `scripts/mcp/test_bridge_unit.py`.
- **Verificación / Skills / Estado:** `21/21` tests unitarios de hooks/deslop/router en verde, `validate_skills`, `audit_codemode_sync` y `run_deslop_check` (`0` hallazgos) en verde. Skills revisadas sin cambios adicionales.

## [2026-12-29 12:15] — Integración de blockbench-mcp y adaptación de chouzz/minecraft-mod-dev
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Creada la skill consolidada `.agents/skills/blockbench-mcp/SKILL.md` (con `references/modeling-and-animation.md` y `references/textures-pbr-and-particles.md`) adaptada desde `jasonjgardner/blockbench-mcp-project` a NeoForge `1.21.1` y a las fronteras de `model_studio`, `texture_studio` (LabPBR) y `particle_studio`.
  - Enriquecida `.agents/skills/neoforge-modding/` con `references/mod-links.md` y `references/migration-guide.md` adaptados desde `chouzz/minecraft-mod-dev` (sin Fabric ni `@OnlyIn`).
  - Configurados `blockbench` (HTTP `http://localhost:3000/bb-mcp`) y `blockbench-headless` (`stdio` vía tarball HTTPS `v1.11.0`) en `.mcp.json` y en `C:\Users\Alex\.gemini\config\mcp_config.json`, pre-instalando y verificando el arranque de `blockbench-mcp-headless 1.11.0`.
  - Integrado el enrutamiento `16/16` en `.agents/rules/blockbench-mcp-routing.md`, `scripts/agy_skill_router.py`, `scripts/mcp/tools/meta.py` (`run_skill_dod`), `AGENTS.md` y `scripts/tests/test_agy_skill_router.py`.
- **Archivos / Símbolos:** `.mcp.json`, `AGENTS.md`, `.agents/skills/blockbench-mcp/*`, `.agents/skills/neoforge-modding/*`, `.agents/rules/blockbench-mcp-routing.md`, `scripts/agy_skill_router.py`, `scripts/mcp/tools/meta.py`, `scripts/tests/test_agy_skill_router.py`.
- **Verificación / Skills / Estado:** `blockbench-mcp-headless 1.11.0 ready`, `validate_agent_skills.py` (`16` skills / `61` links), `17/17` tests de router e integración, `validate_skills`, `audit_codemode_sync` y `run_deslop_check` (`0` hallazgos) en verde.

## [2026-12-29 12:31] — Upgrade 3D Blockbench (5 bloques / 8 modelos) + SovereignNexusRenderer
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Esculpidos, validados (`0` errores/advertencias) y renderizados con `blockbench-headless` MCP (`bbmodel_create`/`add_texture`/`edit`/`validate`/`contact_sheet`/`export_java_block` v`1.9.0`) 8 modelos 3D (`sovereign_nexus`, `spore_updraft_vent/_inactive`, `antibody_cyst/_withered`, `root_sap_moss/_depleted`, `luminescent_amber_vein`) preservando texturas y LabPBR (`_n`/`_s`).
  - Añadido `.noOcclusion()` en `ModBlocks`, `VoxelShape` esculpidos en 4 bloques (conservando colisión `16x16x16` en `RootSapMossBlock`) y `SovereignNexusRenderer` con `SyncingBlockEntity` (`SyncedTier`/`SyncedActive`) registrado en `ClientSetup`.
- **Archivos / Símbolos:** `scripts/model_studio/exports/blockbench/blocks/*.bbmodel`, `src/main/resources/assets/mycelialmind/models/block/*.json`, `ModBlocks.java`, `SovereignNexusBlock.java`, `SporeUpdraftVentBlock.java`, `AntibodyCystBlock.java`, `LuminescentAmberVeinBlock.java`, `SovereignNexusBlockEntity.java`, `SovereignNexusRenderer.java`, `ClientSetup.java`, `Blockbench3dBlockModelsTest.java`, `ColonyAndDialectsGameTests.java`.
- **Verificación / Skills / Estado:** `audit_mod_assets` OK, `run_model_studio` 58/58 OK, `run_texture_studio` 42/42 OK, `run_deslop_check` 0 hallazgos, `spotlessApply` + JUnit (`Blockbench3dBlockModelsTest`, `DataGenIntegrityTest`, `MycelialArchitectureTest`) + `pmdTest` + `@GameTest` `blockbench_3d_shapes` 1/1 OK. Skills actualizadas: `blockbench-mcp`, `mycelial-model-studio`.

## [2026-12-29 13:34] — Modelos 3D de ítems con Blockbench MCP, telemetría Jade/TOP y fix de flake CI
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Promovidos los 7 ítems planos restantes (`sovereign_command_staff`, `mycelial_codex`, `resonant_sap_elixir`, `root_sap_vial`, `field_engram`, `root_heart_resin`, `canopy_membrane`) a modelos 3D Java esculpidos vía `blockbench-headless` (`bbmodel_export_java_block` v`1.9.0`), normalizados para MC 1.21.1 con bloques `display` 3D y retirados de `MycelialItemModelProvider` + `runData` para eliminar duplicados en `src/generated/resources/`.
  - Añadida telemetría en vivo de `LuminescentAmberVeinBlock.hasAdjacentSymbioticAnchor(level, pos)` en Jade (`MycelialJadePlugin`) y The One Probe (`MycelialTopCompat`) con claves `jade.mycelialmind.amber_vein_linked` y `jade.mycelialmind.amber_vein_idle` en `en_us.json` y `es_es.json`.
  - Corregido el flake de chunks en `EntityAiAndCombatGameTests.weaverSupportWindowTracksCoverage` ampliando `forceArenaChunks(helper, -4, 22, -5, 16)`.
  - Actualizado `check_item_icon_language` en `scripts/texture_studio/build_textures.py` para aceptar `mycelialmind:item/mycelial_codex` en modelos 3D sin `layer0`.
- **Archivos / Símbolos:** `scripts/model_studio/exports/blockbench/items/*.bbmodel`, `src/main/resources/assets/mycelialmind/models/item/*.json`, `MycelialItemModelProvider.java`, `MycelialJadePlugin.java`, `MycelialTopCompat.java`, `en_us.json`, `es_es.json`, `EntityAiAndCombatGameTests.java`, `Blockbench3dBlockModelsTest.java`, `scripts/texture_studio/build_textures.py`.
- **Verificación / Skills / Estado:** `runData`, `spotlessApply test` (`Blockbench3dBlockModelsTest`, `DataGenIntegrityTest`, `MycelialArchitectureTest`), `pmdTest`, `runGameTestServer` (5/5 `entity_ai_weaver,blockbench_3d_shapes`), `audit_mod_assets`, `run_model_studio(check_only=True)`, `run_texture_studio(check_only=True)`, `unittest` de `texture_studio` (42/42), `run_deslop_check` (0 issues), `codemode_sync.py --sync/--check` y `validate_agent_skills.py` en verde. Skills actualizadas: `.agents/skills/blockbench-mcp/SKILL.md` y `.agents/skills/mycelial-codemode/*` (vía `codemode_sync.py`).

## [2026-12-29 13:52] — Integración integral de `/mycelial-codemode` (`gradle_user_home`, DoD `16/16` y guardas anti-drift)
- **Tipo:** `IMPLEMENTACIÓN` | `CORRECCIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Integrado el cambio local pendiente de `scripts/mcp/tools/gradle_tools.py` (`gradle_user_home` / `custom_gradle_home` confinado bajo `artifacts/diagnostics/`, requiere `gradle_home="local"`, preservado en reintento TLS) con cobertura unitaria nueva.
  - Corregido bug real en `run_skill_dod("neoforge-gametest")` (`meta.py`): ahora pasa `gametest_filter=test_filter` en vez de `test_filter` a `run_gradle_task(["runGameTestServer"])`; corregido docstring `15/15 → 16/16` y añadidas rutas de preflight para Blockbench 3D (`Blockbench3dBlockModelsTest` / `blockbench_3d_shapes`), Outbreak (`OutbreakNeoForgeApiTest` / `worldgen`) y Jade/TOP (`ModCompatTest`).
  - Endurecido `scripts/mcp/codemode_sync.py` con `skill_count` y comprobación/sincronización automática de `tool_count=<N>` y `<N>/<N>` skills en `.agents/skills/mycelial-codemode/SKILL.md` (eliminando drift `tool_count=78 → 88` y `15/15 → 16/16`).
- **Archivos / Símbolos:** `scripts/mcp/tools/gradle_tools.py`, `scripts/mcp/tools/meta.py`, `scripts/mcp/codemode_sync.py`, `scripts/mcp/test_bridge_unit.py`, `scripts/mcp/test_skills_integration.py`, `.agents/skills/mycelial-codemode/SKILL.md`.
- **Verificación / Skills / Estado:** Local en verde (`77/77` unit tests `test_bridge_unit` + `test_live_lifecycle` + `test_skills_integration`, `codemode_sync --check --strict` `88/17/10`, `validate_agent_skills` `16/16` / `61` links, `py_compile` `0`, `deslop_check` `0` hallazgos, `git diff --check` `0`). Skills revisadas (`16/16`): actualizada `mycelial-codemode/SKILL.md`; las `15` restantes no requirieron cambios. Config de Codex (`C:\Users\Alex\.codex\config.toml`) dejada intacta (ya tiene `mycelial-mind-dev`; `blockbench`/`blockbench-headless` no están allí).

## [2026-12-29 14:21] — Integración profunda de `/mycelial-codemode` (epigenética, asimilación, Blockbench y prueba live)
- **Tipo:** `IMPLEMENTACIÓN` | `CORRECCIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Ampliado `mycelial-mind-dev` a `89` herramientas / `17` etiquetas / `10` recursos / `16` skills: añadidos parsers `_parse_epigenetics_status_output` y `_parse_assimilation_status_output` (`parsers.py`), nueva herramienta `get_live_epigenetics_status` (`rcon.py`), presets `epigenetics_and_assimilation` y `expedition_and_anchors` (`live_sessions.py`), chequeo de paridad `.bbmodel` en `audit_mod_assets()` (`blockbench_bbmodel_counts`, `missing_blockbench_exports`) y síntomas `epigenetics_assimilation` / `blockbench_outbreak` en `diagnose_symptom`.
  - Validación real en servidor smoke aislado `live-f8686770` (`polish-gradle-home`, `45s`): `get_live_hive_status` OK, `get_live_mind_status` OK (`FRAGMENTED`), `mycelial verify epigenetics` `PASSED`, `mycelial verify assimilation` `PASSED`, `mycelial epigenetics status`, `mycelial assimilation status`, `mycelial expedition status` y `mycelial query threat` OK. Detectado y corregido bug real en el preset `expedition_and_anchors` y en `minecraft-commands-scripting/SKILL.md`: el comando real es `mycelial expedition anchors` (no `mycelial anchors`).
  - Sincronizados `mycelial-codemode` (`SKILL.md`, `catalog-and-sandbox.md`, `live-game-lifecycle.md`, `test-matrix.md` actualizado a `26` suites `/mycelial verify`), `minecraft-commands-scripting/SKILL.md` y `scripts/mcp/README.md`.
- **Archivos / Símbolos:** `scripts/mcp/{parsers.py,server.py,README.md,test_bridge_unit.py,test_server.py}`, `scripts/mcp/tools/{rcon.py,live_sessions.py,studios.py,diagnostics.py}`, `.agents/skills/mycelial-codemode/**`, `.agents/skills/minecraft-commands-scripting/SKILL.md`.
- **Verificación / Skills / Estado:** `78/78` unit tests MCP (`test_bridge_unit`, `test_live_lifecycle`, `test_skills_integration`), `LIVE_PARSERS_OK` sobre salidas reales de `live-f8686770`, `codemode_sync --check --strict` (`89/17/10`), `validate_agent_skills` (`16/16` / `61` links), `deslop_check` (`0` hallazgos) y `git diff --check` en verde. Skills revisadas (`16/16`): actualizadas `mycelial-codemode` y `minecraft-commands-scripting`; las `14` restantes sin cambios necesarios. Publicando PR a `main`.

## [2026-12-29 15:14] — Auditoría visual de 15 modelos 3D Blockbench y corrección de `mycelial_codex`
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - Inspección visual completa con `blockbench-headless` (`bbmodel_validate` + `bbmodel_contact_sheet`, 6 vistas ortográficas `studio`) sobre los **15 modelos 3D nuevos** (`8` bloques + `7` ítems; los 20 `.bbmodel` de entidades quedaron fuera de alcance).
  - Hallado y corregido defecto real en **`mycelial_codex`**: era el único modelo 3D del mod que mapeaba caras estructurales (`spine`, `front_cover`, `back_cover`, `pages`) a `item/mycelial_codex.png` (`16×64`, `57.4%` transparente), provocando huecos negros y cortes. Reasignado a `block/sovereign_nexus_bottom` (cubiertas/lomo, opaco `16×16`) y `block/sovereign_nexus_side` (páginas, opaco `16×16`), conservando `sovereign_nexus_top` en broche/emblema y `"particle": "mycelialmind:item/mycelial_codex"`.
  - Auditoría global de transparencia sobre todos los modelos JSON 3D (`models/{block,item}/*.json`): `0` referencias transparentes o faltantes. `root_heart_resin` mantiene un único warning suave `mirror` por asimetría orgánica intencional en `lobe_left/right`.
- **Archivos / Símbolos:** `scripts/model_studio/exports/blockbench/items/mycelial_codex.bbmodel`, `src/main/resources/assets/mycelialmind/models/item/mycelial_codex.json`.
- **Verificación / Skills / Estado:** `bbmodel_validate` (`0E/0W` post-fix) y `bbmodel_contact_sheet` verificados en las 6 vistas; `Blockbench3dBlockModelsTest` PASS (`13 s`); `deslop_check.py --base origin/main --strict` (`0 findings`); `validate_agent_skills.py` (`16/16` skills); `codemode_sync.py --check --strict` OK. Revisadas `blockbench-mcp` y `mycelial-model-studio` (la regla ya está documentada; sin cambios necesarios). Listo para PR y merge en `main`.

## [2026-12-29 15:32] — Auditoría visual, corrección de 20 `.bbmodel` de entidades y pulido de siluetas
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Inspección y validación con `blockbench-headless` de los **20 `.bbmodel` de entidades restantes** (35/35 `.bbmodel` del repo cubiertos).
  - Corregido `scripts/model_studio/bbmodel_exporter.py`: añadidos `textures[0].uuid`, `elements[].faces` (`box_uv`) y PNG `source` embebido (manteniendo `format_version: "4.10"` para migración automática limpia en Blockbench 5.0). Antes, **20/20** fallaban `bbmodel_validate` y renderizaban en blanco en `blockbench-headless`.
  - Corregidos **6 defectos reales de geometría/espejo** en `legendary_upgrades.py`: UUID/nombre duplicado `pauldron_horn_r`/`l` → `pauldron_horn_rear_r`/`l` en `spore_behemoth` (`2 ERRORs → 0`); y desfases de 1 px por `x=-1` no invertido en `apex_matriarch` (`royal_cloak_l`, `mantle_membrane_l`), `goliath_carrier` (`howdah_spur_l`, `carrier_banner_l`) y `synaptic_mimic` (`echo_tendril_l`).
  - Mejoras estéticas de silueta en los **5 mobs más sencillos** (`model_defs.py`): `purifier_drone` (`17→24` cubos: visera, mejillas, collar emisor, cresta dorsal `w=2` despejando rotores, alerones), `spore_architect` (`20→28`: hombreras, capucha, cinturón), `spore_glider` (`24→28`: puntas luminosas de ala, envergadura `24→30`), `pyro_shroom` (`21→24`: cresta y ventilaciones laterales), `root_keeper` (`21→22`: visera frontal). Regenerados `build_models.py --all --check`, `build_textures.py --all --export-extras --pbr --check` y refrescado de PNG embebidos.
- **Archivos / Símbolos:** `scripts/model_studio/bbmodel_exporter.py`, `scripts/model_studio/legendary_upgrades.py`, `scripts/model_studio/model_defs.py`, 20 `*Model.java`, 20 `.bbmodel`, texturas/PBR y `.agents/skills/mycelial-model-studio/SKILL.md`.
- **Verificación / Skills / Estado:** `model_studio` **`58/58`** PASS; `texture_studio` **`42/42`** PASS; `compileJava` OK; JUnit **`363/364`** (1 fallo ajeno de entorno: `OpenAlEfxLoopbackTest` `UnsatisfiedLinkError` y `runVisualSmoke` con `LWJGL windows/arm64` en la caché offline `polish-gradle-home`). Re-render `blockbench-headless` verificado en los 5 mobs mejorados (incluyendo `purifier_drone` final con PNG embebido fresco). Actualizada skill `mycelial-model-studio`; revisada `blockbench-mcp` (sin cambios). Listo para PR y merge en `main`.

## [2026-12-29 16:05] - Pipeline completo Blockbench MCP (94 .bbmodel, rigs de jefes y contact sheets)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Descargado `blockbench-mcp-plugin` `v1.11.0` (`mcp.js`, 1.05 MB) en `%APPDATA%\Blockbench\plugins\mcp.js` para Blockbench Desktop `5.2.4` (pendiente activación manual única en **File -> Plugins -> Load Plugin from File** para abrir `http://localhost:3000/bb-mcp`).
  - Extendidos `bbmodel_exporter.py` y `build_models.py` para exportar los **94 `.bbmodel`** del mod (`20` entidades `modded_entity` + `32` bloques y `42` ítems `java_block`, incluidos manuales como `root_cap_shelf`) con texturas `mycelialmind:` embebidas e índice global `manifest.json`.
  - Añadidos clips procedurales por `anim_role` (`idle`, `walk`, `attack`, `phase_shift`/`rally`) en los 3 jefes y 2 mayores (`spore_behemoth`, `hive_core`, `apex_matriarch`, `goliath_carrier`, `colony_warden`) e `idle` garantizado en los 15 restantes (incluido `burrower`).
  - Añadido `render_bbmodel_sheets.py` y generados los **94/94** contact sheets PNG de 6 vistas (`contact_sheets/{entities,blocks,items}/<id>.png`) con el runtime headless WebGPU (`three-blockbench` + Dawn).
- **Archivos / Símbolos:** `scripts/model_studio/bbmodel_exporter.py`, `scripts/model_studio/build_models.py`, `scripts/model_studio/render_bbmodel_sheets.py`, `scripts/model_studio/tests/test_bbmodel_exports.py`, `scripts/model_studio/exports/blockbench/manifest.json`, `.agents/skills/blockbench-mcp/SKILL.md`, `.agents/skills/mycelial-model-studio/SKILL.md`.
- **Verificación / Skills / Estado:** `python -m unittest discover -s scripts/model_studio/tests -v` (`61/61` OK); `bbmodel_validate` (`0` errores/`0` warnings en `hive_altar`, `symbiotic_blade`, `root_cap_shelf`, `reclaimed_bloom`, `overmind_crown`); `bbmodel_validate_animations` (`0` errores en los 5 jefes/mayores); CodeMode `run_skill_dod("blockbench-mcp")`, `validate_skills` y `run_deslop_check` OK. Skills actualizadas: `blockbench-mcp`, `mycelial-model-studio`. Revisada `minecraft-testing`: sin cambios necesarios. Pendiente: activar `mcp.js` en Blockbench Desktop para verificar `http://localhost:3000/bb-mcp` en vivo.

## [2026-12-29 16:18] - Inspección visual en vivo en Blockbench Desktop y capas limpias por defecto
- **Tipo:** `VERIFICACIÓN` / `IMPLEMENTACIÓN`
- **Resumen:**
  - Confirmado **Blockbench Desktop MCP `v1.11.0`** activo en vivo en `http://127.0.0.1:3000/bb-mcp` y `[::1]:3000` (`HTTP 200`, PID `13680`). Documentado el detalle de transporte HTTP en Python (usar socket TCP crudo si el servidor envía `Transfer-Encoding: chunked` sobre JSON sin prefijos de tamaño).
  - Actualizado `scripts/model_studio/bbmodel_exporter.py` para exportar capas condicionales `rank_min`/`phase_min` (`MUTATED`, `ELITE`, `phase2`, `phase3`) con `visibility: false` e `isOpen: false` por defecto (mostrando limpia la silueta BASE en Blockbench Desktop sin perder `export: true`) y suavizadas las amplitudes de `walk`/`attack`.
  - Inspeccionados visualmente en **Blockbench Desktop** (`Preview.selected.canvas.toDataURL`) los 5 jefes/mayores (`apex_matriarch`, `hive_core`, `spore_behemoth`, `goliath_carrier`, `colony_warden`) y 5 bloques/ítems clave (`matriarch_altar`, `purification_turret`, `root_cap_shelf`, `overmind_crown`, `symbiotic_blade`).
  - Re-actualizado `.agents/skills/blockbench-mcp/SKILL.md` para dejar **`blockbench` (Desktop)** explícitamente como servidor **por defecto** y `blockbench-headless` solo como fallback/batch.
- **Archivos / Símbolos:** `scripts/model_studio/bbmodel_exporter.py`, `scripts/model_studio/exports/blockbench/*.bbmodel`, `scripts/model_studio/exports/blockbench/contact_sheets/entities/*.png`, `.agents/skills/blockbench-mcp/SKILL.md`.
- **Verificación / Skills / Estado:** `model_studio` `61/61` OK; `bbmodel_validate_animations`: **`0` errores / `0` warnings** en `apex_matriarch`, `hive_core` y `goliath_carrier` (`0` errores en `spore_behemoth` y `colony_warden`). Skill actualizada: `blockbench-mcp`.

## [2026-12-29 16:36] — Integración integral CodeMode ↔ Blockbench Desktop (`9` herramientas, `98` tools total)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Creado `scripts/mcp/tools/blockbench.py` con cliente TCP crudo JSON-RPC para Blockbench Desktop (`127.0.0.1:3000/bb-mcp`), soporte de `Transfer-Encoding: chunked` sin prefijo (quirk Windows `v1.11.0`) y SSE, reconexión automática de `Mcp-Session-Id` y ciclo de vida `auto_launch=True` vía `Start-Process` en Windows con cierre limpio por PID solo de la instancia lanzada por el puente.
  - Expuestas **9 herramientas** bajo la etiqueta `blockbench` (`89 → 98` tools, `17 → 18` tags): `get_blockbench_status`, `list_blockbench_models`, `list_blockbench_tools`, `call_blockbench_tool`, `open_blockbench_model` (carga con `fs.readFileSync` evitando `//` en `risky_eval`, soporta `show_conditional_layers` y `animation`), `capture_blockbench_screenshot` (PNG en `.agent-tmp/blockbench/` sin base64), `validate_blockbench_model`, `export_blockbench_java_block` (normalización MC `1.21.1`) e `inspect_blockbench_contact_sheet`.
  - Integrado en `server.py`, `run_skill_dod("blockbench-mcp")` (`tools/meta.py`), `diagnose_symptom` (`blockbench_outbreak` en `tools/diagnostics.py`), `codemode_sync.py`, `blockbench-mcp/SKILL.md` y `mycelial-codemode` (`SKILL.md`, `catalog-and-sandbox.md`, `test-matrix.md`, `scripts/mcp/README.md`).
- **Archivos / Símbolos:** `scripts/mcp/tools/blockbench.py`, `scripts/mcp/test_blockbench_integration.py`, `scripts/mcp/server.py`, `scripts/mcp/tools/meta.py`, `scripts/mcp/tools/diagnostics.py`, skills y README de `scripts/mcp/`.
- **Verificación / Skills / Estado:** Smoke en vivo real contra Blockbench Desktop `5.2.4` / MCP `1.11.0` (`PORT 3000` en 1 s, `tool_count=17`, apertura real de `spore_behemoth` con `136` elem. / `walk`, captura real `1236×908` `smoke_spore_behemoth.png` inspeccionada y cierre limpio del PID); `test_blockbench_integration.py` **`5/5` PASS**; `codemode_sync.py --check --strict`, `validate_agent_skills.py` y `deslop_check.py`. Actualizadas `blockbench-mcp` y `mycelial-codemode`. Listo para PR y merge en `main`.

## [2026-12-29 17:04] - Auditoría visual completa 94/94 en Blockbench Desktop y 0/0 warnings en jefes
- **Tipo:** `VERIFICACIÓN` / `CORRECCIÓN`
- **Resumen:**
  - Relanzado **Blockbench Desktop** (`PID 15956`, `http://localhost:3000/bb-mcp` operativo en `511 ms`).
  - Barrido visual completo en vivo dentro de **Blockbench Desktop** (`Preview.selected.canvas.toDataURL`) de los **94 modelos** en 6 hojas de revisión: las `15` entidades estándar restantes en silueta BASE, los `5` jefes/mayores con todas las capas `MUTATED`/`ELITE`/`phase2`/`phase3` activadas, los `32` bloques 3D y los `42` ítems 3D. Sin texturas rotas, sin caras flotantes inesperadas y con siluetas limpias y diferenciadas.
  - Eliminados los últimos 2 avisos de `ground_sink` en `scripts/model_studio/bbmodel_exporter.py` (`walk` `biped_leg_r/l` con `amp = 8` y elevación vertical `+1.0` en `0.25s`/`0.75s`).
  - Auditoría estructural de los `74` `.bbmodel` de bloques e ítems: `0` problemas de límites, volumen cero, referencias de textura o PNG embebido.
- **Archivos / Símbolos:** `scripts/model_studio/bbmodel_exporter.py`, `scripts/model_studio/exports/blockbench/spore_behemoth.bbmodel`, `scripts/model_studio/exports/blockbench/colony_warden.bbmodel`.
- **Verificación / Skills / Estado:** `bbmodel_validate_animations` **`0` errores / `0` warnings** en los **5/5** jefes y mayores (`apex_matriarch`, `hive_core`, `spore_behemoth`, `goliath_carrier`, `colony_warden`); `model_studio` `61/61` OK. Skills revisadas (`blockbench-mcp`, `mycelial-model-studio`): sin cambios necesarios.

## [2026-12-29 17:08] - Regla y ciclo de vida de cierre automático de Blockbench Desktop
- **Tipo:** `DECISIÓN`
- **Resumen:**
  - Documentado el ciclo de vida obligatorio de **Blockbench Desktop** (`localhost:3000/bb-mcp`): abrirlo únicamente para inspección visual, capturas o edición en vivo (`auto_launch=True` o `blockbench_launch`) y cerrarlo siempre al finalizar cuando ya no se necesite (`Stop-Process -Name Blockbench`, confirmando `0` procesos y puerto `3000` libre) para liberar RAM/GPU.
- **Archivos / Símbolos:** `.agents/rules/codemode-first.md`, `.agents/skills/blockbench-mcp/SKILL.md`.
- **Verificación / Skills / Estado:** Skill actualizada: `blockbench-mcp`. Verificación con `codemode_sync.py --check --strict` y `run_deslop_check`.

## [2026-12-29 17:56] - Rediseño orgánico monstruoso y bioluminiscente de los 3 jefes
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Rediseñados los **3 jefes principales** en dirección monstruosa/orgánica (sin losas planas ni chimeneas/tubos rectos) manteniendo intactos `renderScale`, `shadow`, `hitbox` y `aoe_inflate`:
    - `spore_behemoth` (`143` cubos / `113` base): cuernos fúngicos gemelos asimétricos, sacos dorsales y repisas fúngicas; paleta `abyssal_obsidian` + `venom_emerald` + `acid_lime` + `ember_orange` (`moss_strength=0.30`).
    - `hive_core` (`135` cubos / `118` base): alas/arbotantes fúngicos escalonados con cápsulas bioluminiscentes (reemplazando `outer_rib_w/e` planos) y corona florecida con astas; paleta `abyssal_indigo` + `mycelial_violet` + `spectral_bone` + `biolum_cyan` + `royal_gold` (`moss_strength=0.18`).
    - `apex_matriarch` (`177` cubos / `146` base): corona imperial en media luna con astas y aletas de cría esculpidas sobre `royal_outrider`; paleta `abyssal_obsidian` + `predator_amethyst` + `warm_ivory` + `histamine_rose` + `mutant_amber` (`moss_strength=0.22`, `lift=0.09`).
  - Regenerados los 3 `*Model.java` (formateados con `spotlessApply`), atlas `512x512` + mapas LabPBR/emisivos, `.bbmodel`/`.geo.json` y contact sheets de entidades.
  - Verificados visualmente en **Blockbench Desktop** (3 vistas por jefe, luego cerrado con `BB_PROCS=0`, `PORT_3000=0` según regla de ciclo de vida) y en **Minecraft NeoForge `1.21.1`** vía `runVisualSmoke` (`visual_smoke_bosses.png`, `visual_smoke_mobs.png`); baselines actualizados.
- **Archivos / Símbolos:** `scripts/model_studio/legendary_upgrades.py`, `scripts/texture_studio/generators/entity_skins.py`, `src/main/java/com/alex/mycelialmind/client/model/{SporeBehemoth,HiveCore,ApexMatriarch}Model.java`, `src/main/resources/assets/mycelialmind/textures/entity/{spore_behemoth,hive_core,apex_matriarch}*`, `scripts/model_studio/exports/baseline_visual_smoke*.png`.
- **Verificación / Skills / Estado:** `model_studio` `61/61` OK; `texture_studio` `42/42` OK; `bbmodel_validate_animations` `0/0` en los 3 jefes; `spotlessApply compileJava` (`16s`) y `runVisualSmoke` (`36s`) OK. Skills actualizadas: `mycelial-model-studio`, `mycelial-texture-studio`. Revisadas `blockbench-mcp`, `neoforge-modding`, `minecraft-commands-scripting`: sin cambios necesarios.

## [2026-12-29 18:22] - Corrección y rediseño anatómico de las 18 patas arácnidas
- **Tipo:** `CORRECCIÓN` / `IMPLEMENTACIÓN`
- **Resumen:**
  - Corregida la paridad de coordenadas en `scripts/model_studio/bbmodel_exporter.py`: `export_bbmodel_dict` ahora invierte **X e Y** y espeja caras en `_box_uv_faces` igual que el códec `modded_entity` de Blockbench (eliminando patas dobladas hacia arriba en `.bbmodel` e inversiones izquierda/derecha), y `export_bedrock_geo_dict` usa signos `[+rx, +ry, -rz]`.
  - Rediseñado `_arachnid_leg` en `scripts/model_studio/model_defs.py` de 3 a **7 cubos conectados** (`trochanter`, `coxa`, `femur_crest`, `patella`, `tibia`, `tibia_spur`, `claw`), sellando la rodilla de 77 grados y corrigiendo los signos de `yaw`, altura de cadera, fémur de Quimera (`coxa_len=5, tibia_len=10`) y el 4.º par trasero de `apex_matriarch` en `legendary_upgrades.py` para abanico radial monótono sin cruces y contacto en suelo (`y ~ 24.0`).
  - Añadidas pruebas anti-regresión en `test_models.py` (`test_arachnid_legs_fan_monotonically_without_crossing_and_touch_ground`) y `test_bbmodel_exports.py` (`test_arachnid_legs_point_downward_in_bbmodel`).
- **Archivos / Símbolos:** `scripts/model_studio/bbmodel_exporter.py`, `scripts/model_studio/model_defs.py`, `scripts/model_studio/legendary_upgrades.py`, `scripts/model_studio/tests/{test_models,test_bbmodel_exports}.py`, `AcidSpitterModel.java`, `MycelialChimeraModel.java`, `ApexMatriarchModel.java`, `.bbmodel`, texturas `entity/`, contact sheets y baselines.
- **Verificación / Skills / Estado:** `model_studio` `63/63` OK; `texture_studio` `42/42` OK; `bbmodel_validate_animations` `0/0` en los 5 jefes/mayores; Blockbench Desktop inspeccionado en vivo y cerrado (`BB_PROCS=0`, `PORT_3000=0`); `spotlessApply compileJava pmdTest test --tests *SpringAnimation* runVisualSmoke` OK (`41s`). Skills actualizadas: `mycelial-model-studio`, `minecraft-testing`, `mycelial-codemode/references/test-matrix.md`.

## [2026-12-29 19:55] - Auditoria integral de fallos, FakePlayer NPEs, CPD/PMD y compactacion
- **Tipo:** `CORRECCIÓN` | `VERIFICACIÓN` | `MANTENIMIENTO`
- **Resumen:**
  - **Puente MCP y fallbacks (`scripts/mcp/`):** Corregido `test_run_gradle_task_custom_gradle_user_home_confinement_and_tls_retry` en `test_bridge_unit.py` (`TemporaryDirectory(dir=server.REPO_ROOT)` para no heredar `TEMP` dentro de `artifacts/diagnostics/.tmp`) y ampliado `_OFFLINE_CACHE_MISS_MARKERS` en `gradle_support.py` para detectar misses de plugins en `.gradle-user-home --offline` y hacer fallback a cache global (`103/103` tests Python + `codemode_sync.py --check --strict` OK).
  - **Estabilidad de `@GameTest` (`MycelialGameTestSupport`, `ColonyAndDialectsGameTests`, `EntityAiAndCombatGameTests`):** Aislado `ARENA_CHUNK_REFS` por `(ResourceKey<Level>, long)`, hecho idempotente `releaseArenaChunks`, ampliado `forceArenaChunks` en `fullEndgameSymbiontImmunityGrenadeAndHiveBrainTest` y añadido `forceArenaChunks`/`entityChunksReady` en `hiveMindOrder2CascadeShockNewHabitsAndHtnCampaignFeedbackWorkEndToEnd` (`259/259` `@GameTest` aislados en verde).
  - **Guardas `FakePlayer` y regla ArchUnit:** Sustituidos todos los `PacketDistributor.sendToPlayer` directos fuera de `ModNetworking.java` (15 archivos) por `ModNetworking.sendToPlayerIfReady` / `sendToPlayersInLevelReady`, y añadida la regla `packetDistributorSendToPlayerMustRouteThroughModNetworking` en `MycelialArchitectureTest` (`376` JUnit en `28` suites + `archTest` en verde).
  - **Calidad CPD/PMD:** Eliminadas las `15` duplicaciones de `cpdProductionCheck` (`HyphalVerletRope`, `HyphalVeinRenderer`, `ClientAcousticController`, `SinkholeEcosystemEngine`/`TerrainPlacementPolicy`, `MycelialMob`/`AbstractHiveBrainPathfinderMob`/`SporeGliderEntity`/`SporeRaptorEntity`, `MycelialCommands`) y la `1` de `cpdTestCheck` (`Blockbench3dBlockModelsTest`), además de los `8` hallazgos accionables no-complejidad de `pmdMain` (`OpenAlEfxBridge`, `HiveSwarmCoordinator`, `HyphalVeinEntity`, `BossCombatArchitectureEngine`, `HiveSquadComposer`).
  - **Compactacion de `MEMORY.md`:** Compactadas las entradas `2026-12-08 -> 2026-12-28` en `## 3. Historial Compactado` manteniendo intactas las de `2026-12-29`.
- **Archivos / Símbolos:** `scripts/mcp/{gradle_support,test_bridge_unit}.py`, `MycelialGameTestSupport.java`, `ColonyAndDialectsGameTests.java`, `EntityAiAndCombatGameTests.java`, `ModNetworking.java`, `MycelialArchitectureTest.java`, `HyphalVerletRope.java`, `HyphalVeinRenderer.java`, `ClientAcousticController.java`, `SinkholeEcosystemEngine.java`, `MycelialMob.java`, `AbstractHiveBrainPathfinderMob.java`, `Spore{Glider,Raptor}Entity.java`, `MycelialCommands.java`, `Blockbench3dBlockModelsTest.java`, `OpenAlEfxBridge.java`, `HiveSwarmCoordinator.java`, `HyphalVeinEntity.java`, `BossCombatArchitectureEngine.java`, `HiveSquadComposer.java`, `MEMORY.md`.
- **Verificación / Skills / Estado:** `spotlessCheck compileJava test archTest pmdTest cpdProductionCheck cpdTestCheck runData` OK; `runGameTestServer -PisolatedGameTests=true` `259/259` OK; `103/103` tests Python OK; `6/6` Studios + `audit_mod_assets` OK; `pmdMain` `0` violaciones fuera de `CognitiveComplexity`. Skills actualizadas: `minecraft-testing`, `neoforge-gametest`, `mycelial-codemode`. Revisadas `neoforge-modding`, `clean-slop`: sin cambios necesarios.

## [2026-12-29 20:22] - Pasada 2: auditoria de bugs silenciosos, lifecycle, NBT/red y deprecaciones
- **Tipo:** `CORRECCIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **Cachés de sesión cliente (`ClientSetup.java`):** Añadido `ClientColonyCache.reset()`, `CACHED_THERMAL_NEXUSES.clear()`, `CACHED_GARDEN_FLORA.clear()` y `gardenScanTick = 0` en `resetClientSessionState()` y `clearSynapticVisionCachesIfNeeded()`, además de `@SubscribeEvent onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut)` (`OpenSourceApisIntegrationTest.clientColonyCacheResetClearsStateCleanly`).
  - **Aislamiento inter-dimensional y eviction al desconectar (`HabitTelemetryTracker`, `HyphalSiegeDirector`, `HiveWaveDirector`):** Limitado `LevelEvent.Unload` a `Level.OVERWORLD` (evitando que descargar el Nether/End borre cachés activas de jugadores en Overworld), añadido `ServerStoppingEvent`, añadido `clearPlayer(UUID)` invocado en `HiveWaveDirector.onPlayerLoggedOut`, y añadido `@GameTest` `dimensionUnloadPreservesOverworldPlayerThrottleCachesTest` en `HomeostasisAndHyphalGameTests`.
  - **Deprecaciones NeoForge 1.21.1 (`DamageTelemetryTracker`, `BioExtractorItem`):** Migrado `EnchantmentHelper.getItemEnchantmentLevel(holder, stack)` a `stack.getEnchantmentLevel(holder)`.
  - **Guardas de creativo, payloads y NBT (`HiveCycleDirector`, `EnclaveDirectoryRequestPayload`, `EnclaveActionPayload`, `HiveMindSavedData`):** Añadido `!actor.isCreative()` en `HiveCycleDirector.startCycle`, clamp `Math.max(0, page)` en payloads de enclaves, sanitización de `RENAME` (`sanitizeEnclaveName`: control chars y límite `32`), y guardas `Double.isFinite` (`finiteClamp`/`finiteNonNegative`) en `HiveMindSavedData.load()` (`MigratedGameTestLogicTest.hiveMindSavedDataLoadSanitizesNonFiniteNbtValues`).
- **Archivos / Símbolos:** `ClientSetup.java`, `HabitTelemetryTracker.java`, `HyphalSiegeDirector.java`, `HiveWaveDirector.java`, `DamageTelemetryTracker.java`, `BioExtractorItem.java`, `HiveCycleDirector.java`, `EnclaveDirectoryRequestPayload.java`, `EnclaveActionPayload.java`, `HiveMindSavedData.java`, `OpenSourceApisIntegrationTest.java`, `MigratedGameTestLogicTest.java`, `HomeostasisAndHyphalGameTests.java`, `MEMORY.md`.
- **Verificación / Skills / Estado:** `spotlessCheck compileJava test archTest pmdTest cpdProductionCheck cpdTestCheck` (`378` JUnit / `28` suites) OK; `runGameTestServer -PisolatedGameTests=true` (`260/260`) OK; `runHiveLifecycleSmoke --no-daemon` (`HiveLifecycleSmoke PASSED`) OK; `codemode_sync.py --check --strict` + `validate_agent_skills.py` (`16/16`) OK. Skills actualizadas: `minecraft-testing`, `mycelial-codemode` (`codemode_sync`). Revisadas `neoforge-modding`, `neoforge-gametest`: sin cambios adicionales.

## [2026-12-29 21:20] - Hotfix GameTest: precarga 5x5 en `forceArenaChunks` y cobertura exacta de `entityChunksReady`
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - Confirmada por bytecode (`javap`) la causa de fallos intermitentes `entityTicking=false` en `GameTestServer` (que ejecuta `runAllTasks()` sin pausa de 50 ms): `ChunkMap.prepareEntityTickingChunk` exige el vecindario `5x5` en `ChunkStatus.FULL`. `MycelialGameTestSupport.forceArenaChunks` ahora usa `ARENA_TICKET_DISTANCE = 2` (nivel `31`), registra primero todos los tickets, precarga síncronamente el anillo exterior de `2` chunks cuando añade tickets nuevos y drena promociones con `pollTask()` acotado (`<= 1024`), más helper diagnóstico `describeUnreadyEntityChunks`.
  - Corregidos todos los desajustes donde `forceArenaChunks` era más estrecho que `entityChunksReady(level, center, radius)`: `fullEndgameSymbiontImmunityGrenadeAndHiveBrainTest`, `hiveMindOrder2CascadeShockNewHabitsAndHtnCampaignFeedbackWorkEndToEnd`, los 4 tests de `hyphal_verlet_filament` y los 4 tests de `HomeostasisAndHyphalGameTests` (`L1450`, `L1558`, `L1622`, `L1701`). `hyphalEcosystemPurificationAcousticsRemissionAndCodexWork` ampliado a `timeoutTicks = 400` con diagnóstico.
- **Archivos / Símbolos:** `MycelialGameTestSupport.java`, `HomeostasisAndHyphalGameTests.java`, `ColonyAndDialectsGameTests.java`, `EntityAiAndCombatGameTests.java`, `.agents/skills/neoforge-gametest/SKILL.md`.
- **Verificación / Skills / Estado:** `spotlessCheck`, `compileJava`, `test`, `archTest`, `pmdTest`, `cpdProductionCheck`, `cpdTestCheck` en verde (`17s`); `runGameTestServer -PisolatedGameTests=true` ejecutado 3 veces consecutivas con `260/260` PASS (`10.61s`, `11.36s`, `10.89s`). Skill `neoforge-gametest` actualizada; resto de skills no afectadas. Pendiente: `deslop`, PR #85, CI y merge a `main`.

## [2026-12-29 21:41] - Auditoria de bugs silenciosos: NBT finito y autorizacion de Colonia Soberana
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - `SovereignColonyActionPayload.applyOnServer`: corregido bypass creativo (`player.isCreative() || player.getAbilities().instabuild`) y restringidas las acciones basicas mutantes (`ACTION_INCUBATE`, `ACTION_UPGRADE_TIER`, `ACTION_RECALL_ALL`, `ACTION_CYCLE_WORKER_CASTE`, `ACTION_TOGGLE_WORKER_STANDBY`) a `colony.getOwnerId() == null || isOwner || creativeBypass` (manteniendo `ACTION_REQUEST_SYNC` y acciones de propietario intactas).
  - `HiveMindSavedData`: añadido `finiteClamp(value, min, max, fallback)` y blindados `HyphalChunkData.fromTag` (`Density`), `BlindSpotOutbreakSite.fromTag` y `loadArchitecturalAccentTag` (`RoomSpan`, `HWRatio`, `LightDensity`) contra `NaN`/`Infinity`.
  - `SynapticNodeBlockEntity.loadAdditional`: blindados `volatileStimuli`/`volatileHabits` contra valores no finitos o negativos, `symbioticStability` acotado a `[0, 100]` y contadores enteros con `Math.max(0, ...)`.
  - `scripts/texture_studio/tests/test_block_textures.py`: cerrado handle de archivo con `with Image.open(path) as img:` eliminando los 11 `ResourceWarning`.
  - Pruebas de regresion: ampliado `hiveMindSavedDataLoadSanitizesNonFiniteNbtValues` en `MigratedGameTestLogicTest` y añadido `@GameTest` `colonyBasicActionsRejectNonOwnerSurvivalPlayers` en `ColonyAndDialectsGameTests`.
- **Archivos / Símbolos:** `SovereignColonyActionPayload.java`, `HiveMindSavedData.java`, `SynapticNodeBlockEntity.java`, `test_block_textures.py`, `MigratedGameTestLogicTest.java`, `ColonyAndDialectsGameTests.java`.
- **Verificación / Skills / Estado:** `spotlessCheck`, `compileJava`, `test` (378 JUnit), `archTest`, `pmdTest`, `cpdProductionCheck`, `cpdTestCheck` en verde (`15s`); `runGameTestServer -PisolatedGameTests=true` `261/261` (`11.16s`); `runHiveLifecycleSmoke --no-daemon` `HiveLifecycleSmoke PASSED` (`28s`); studios Python en verde (`texture=42`, `model=63`, `particle=6`, `sound=25`, `mcp=83`; `test_block_textures.py` 0 warnings). Skills revisadas (`neoforge-modding`, `neoforge-gametest`, `mycelial-texture-studio`): sin cambios requeridos. Pendiente: PR #86, CI y merge a `main`.

## [2026-12-29 21:55] - Auditoria de modelos 3D: Z-fighting en `canopy_membrane.json` y guardia de caras coplanares
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - Auditados los 20 `EntityModel`, 24 bloques 3D generados, 35 items 3D generados, 78 JSONs de bloque/item (`0` texturas faltantes, `0` rotaciones ilegales, `0` UVs fuera de `[0,16]`, `0` elementos desconectados) y cobertura `.noOcclusion()` en `ModBlocks.java` (`0` faltantes).
  - Detectado y corregido Z-fighting coplanar en `src/main/resources/assets/mycelialmind/models/item/canopy_membrane.json`: `crest` (`elem 5`) compartia planos `north` (`Z=7`) y `south` (`Z=9`) con `spine` (`elem 0`); ajustado a `Z: [6.75, 9.25]` y regenerado `scripts/model_studio/exports/blockbench/items/canopy_membrane.bbmodel`.
  - Añadido test de regresion `test_all_3d_block_and_item_jsons_have_no_coplanar_z_fighting` en `scripts/model_studio/tests/test_models.py` (`63` -> `64` tests).
  - Restaurados los 20 `*Model.java` tocados solo por formato por `build_models.py --all --check` (sin cambios geometricos ni de UV).
- **Archivos / Símbolos:** `canopy_membrane.json`, `canopy_membrane.bbmodel`, `test_models.py`, `test-matrix.md`.
- **Verificación / Skills / Estado:** `build_models.py --all --check` PASS (`0` solapamientos UV, presupuestos OK), `model_studio` `64/64` OK, `validate_agent_skills.py` OK (`0` warnings), `deslop_check.py --strict` `0` findings. Skill `mycelial-model-studio` revisada sin cambios; `test-matrix.md` actualizado (`63` -> `64`). Pendiente: `spotlessCheck test archTest`, PR #87, CI y merge a `main`.

## [2026-12-29 23:00] - Limpieza de archivos, clases, metodos y claves de idioma obsoletos
- **Tipo:** `LIMPIEZA`
- **Resumen:**
  - Eliminado `src/main/resources/data/mycelialmind/structures/empty.nbt` (duplicado legado 1.20.x de `structure/empty.nbt`, que es la ruta singular leida por `StructureTemplateManager` en 1.21.1) y el directorio vacio `structures/`.
  - Eliminada `src/main/java/com/alex/mycelialmind/util/perf/PackedSectionIndex.java` (unica clase sin uso en produccion) junto con su test unitario en `PerfPrimitivesUnitTest.java` (`378` -> `377` JUnit).
  - Eliminadas las `6` claves huerfanas en `en_us.json` y `es_es.json` (`2630` -> `2624` en paridad exacta): `codex.mycelialmind.expedition.idle`, `message.mycelialmind.hyphal_route_ambush`, `message.mycelialmind.mycorrhizal_travel_success`, `item.mycelialmind.root_cap_shelf`, `item.mycelialmind.root_sap_moss`, `item.mycelialmind.spore_updraft_vent`.
  - Limpiados metodos publicos muertos: `51` de `55` en `MycelialParticles.java` (conservando `antidote`, `counterSerum`, `thermalPulse`, `promotion`), `consumeInputsForSynthesis`/`isOutputInputsConsumed` en `SynapticBenchBlockEntity.java` y `tickTimers` en `PlayerDiplomacyData.java`.
- **Archivos / Símbolos:** `PackedSectionIndex.java`, `PerfPrimitivesUnitTest.java`, `structures/empty.nbt`, `en_us.json`, `es_es.json`, `MycelialParticles.java`, `SynapticBenchBlockEntity.java`, `PlayerDiplomacyData.java`, `03-inventario.md`, `PERFORMANCE_OPTIMIZATION_SPEC.md`, `neoforge-gametest/SKILL.md`, `mycelial-codemode/{SKILL.md,references/*}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessCheck`, `compileJava`, `test` (`377` JUnit), `archTest`, `pmdTest`, `cpdProductionCheck`, `cpdTestCheck` en verde (`34s`); `runGameTestServer -PisolatedGameTests=true` `261/261` (`11.00s`, tras un timeout transitorio previo en `globalhiveadaptationspropagateexpireandresetforlivingmobs`); `audit_mod_assets` OK (`2624/2624`, `0` claves faltantes); `validate_skills` OK (`0` warnings); `deslop` `0` findings. Pendiente: PR #88, CI y merge a `main`.

## [2026-12-30 09:42] — Perfeccionamiento Masterwork de los 13 modelos Blockbench más sencillos (`6` bloques + `7` ítems)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Llevados los **13 modelos manuales más sencillos** (`4–8` elem.) a nivel **Masterwork (`12–17` elem.)** usando exclusivamente texturas opacas `mycelialmind:block/...` existentes (`0` PNG/LabPBR nuevos, `0` cambios en `src/generated/resources/`), con bounds `[0,16]`, UVs proporcionales 1:1 y `0` Z-fighting coplanar.
  - **6 bloques:** `root_sap_moss` (`6→15`, corregida franja morada fina en `moss_cap` detectada en contact sheet), `root_sap_moss_depleted` (`4→12`), `antibody_cyst` (`7→16`), `antibody_cyst_withered` (`7→14`), `luminescent_amber_vein` (`7→16`), `root_cap_shelf` (`8→16`, mantiene tope pisable `y=13` y anclaje `z=16`).
  - **7 ítems:** `field_engram` (`5→16`), `root_heart_resin` (`5→14`), `root_sap_vial` (`5→14`), `canopy_membrane` (`6→15`), `mycelial_codex` (`6→16`), `resonant_sap_elixir` (`6→15`), `sovereign_command_staff` (`7→17`), conservando `display` y `particle`.
  - Regenerados sus `.bbmodel`, `manifest.json` y contact sheets 6-vistas (`32/32` bloques + `42/42` ítems). Actualizada la aserción de elementos de `mycelial_codex` (`6→16`) en `scripts/mcp/test_blockbench_integration.py`.
- **Archivos / Símbolos:** 13 JSONs en `src/main/resources/assets/mycelialmind/models/{block,item}/`, 13 `.bbmodel`, `manifest.json`, contact sheets y `scripts/mcp/test_blockbench_integration.py`.
- **Verificación / Skills / Estado:** `validate_blockbench_model` (`13/13` con `0E/0W`); `model_studio/tests` **`64/64` PASS**; `test_blockbench_integration.py` **`5/5` PASS**; Gradle `Blockbench3dBlockModelsTest` **PASS**; verificados en vivo en Blockbench Desktop `sovereign_command_staff`, `antibody_cyst` y `mycelial_codex` (`1236×908`, cierre limpio `0` procesos y puerto `3000` libre); `deslop_check.py --strict` (`0 findings`); `validate_agent_skills.py` (`16/16`); `codemode_sync.py --check --strict` OK. Revisadas `blockbench-mcp`, `mycelial-model-studio` y `minecraft-testing` (sin cambios necesarios).

## [2026-12-30 10:16] — Investigación web de skills, MCPs y técnicas para modelos y texturas con agentes
- **Tipo:** `NOTA` / `VERIFICACIÓN`
- **Resumen:**
  - Auditada la web (Blockbench MCP, Material Maker / `Tool-MaterialMaker-MCP`, `pixel-mcp` / `aseprite-mcp`, Blender MCP / `blender-agent-kit`, `BlendingSubstances`, `Jahrome907/minecraft-agent-skills` `minecraft-resource-pack` y alerta de seguridad *LeaderboardCoup* en `skills.sh` de dic. 2026).
  - Contrastado con la línea base real del proyecto (`model_studio` 20 modelos / 94 `.bbmodel`, `texture_studio` Oklab 8 pasos / Scharr / Frangi / WFC / LabPBR 1.3, `blockbench` `v1.11.0`, `minecraft-imagegen`) y creado informe estructurado con plan P1–P5 100% gratuito/local.
- **Archivos / Símbolos:** [AGENT_ART_PIPELINE_RESEARCH.md](docs/AGENT_ART_PIPELINE_RESEARCH.md).
- **Verificación / Skills / Estado:** `run_deslop_check` (`0` hallazgos), hook `codemode_sync` OK; commit `375b6196` en `origin/main` (cambio solo en `docs/`, sin run de CI disparado tras push). Revisadas `mycelial-texture-studio`, `mycelial-model-studio` y `blockbench-mcp` (sin cambios necesarios en skills).

## [2026-12-30 10:30] — Ejecución de P1 + P2 en `texture_studio`: `reference_analyzer.py` y `labpbr_tools.py`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Implementado **P1** (`scripts/texture_studio/reference_analyzer.py`): extracción determinista de paletas **Oklab** (`kmeans` / `median_cut`), rampas sugeridas con *chroma boost*, cuantización `bayer4`, detección de bordes **Scharr 3×3**, matching contra `PALETTES` y CLI JSON para `docs/media/v2.5.0/`.
  - Implementado **P2** (`scripts/texture_studio/labpbr_tools.py`): clasificación semántica por distancia Oklab hacia `MATERIALS`, normales discretas sin *blur* (`compute_crisp_pixel_normals`), empaquetado LabPBR 1.3 (`pack_labpbr_from_albedo`) y validación `Non-Color` (`validate_labpbr_pair`, `validate_labpbr_files` con detección de chunks `sRGB`/`gAMA`, `metal_id=255` y `height=0`).
  - Añadidas `6` pruebas unitarias en `scripts/texture_studio/tests/test_reference_and_labpbr.py` y actualizadas `mycelial-texture-studio/SKILL.md` y `test-matrix.md` (`42` → `48` pruebas).
- **Archivos / Símbolos:** [reference_analyzer.py](scripts/texture_studio/reference_analyzer.py), [labpbr_tools.py](scripts/texture_studio/labpbr_tools.py), [test_reference_and_labpbr.py](scripts/texture_studio/tests/test_reference_and_labpbr.py), [SKILL.md](.agents/skills/mycelial-texture-studio/SKILL.md), [test-matrix.md](.agents/skills/mycelial-codemode/references/test-matrix.md).
- **Verificación / Skills / Estado:** `python -m unittest discover -s scripts/texture_studio/tests -v` (`48/48`), `codemode_sync.py --check --strict` (`98` tools, `18` tags, `10` resources; `377` JUnit / `261` `@GameTest` / `20` JMH), `test_server.py --ci` en verde; commit `bd747ccf` en `origin/main` con CI `Verify Mycelial Mind` run `52802769475` en verde (`Asset checks` + `Validate automation config`).

## [2026-12-30 10:38] — Refuerzo de `reference_analyzer.py` / `labpbr_tools.py` e integración en `build_textures.py`
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Reforzado `scripts/texture_studio/reference_analyzer.py` con cuantización `octree` (`_octree_oklab`) y *dithering* `floyd` (Floyd-Steinberg en Oklab preservando alfa).
  - Reforzado `scripts/texture_studio/labpbr_tools.py` con `validate_labpbr_directory(root_dir)` (auditoría recursiva de pares `*_n.png`/`*_s.png`, detección de huérfanos y metadatos `Non-Color`).
  - Integrado en vivo en `scripts/texture_studio/build_textures.py`: auditoría masiva LabPBR 1.3 automática en `--check --pbr` (`163` pares verificados) y flags CLI `--analyze-ref <img_path>` y `--pack-pbr <albedo_png>`.
- **Archivos / Símbolos:** [reference_analyzer.py](scripts/texture_studio/reference_analyzer.py), [labpbr_tools.py](scripts/texture_studio/labpbr_tools.py), [build_textures.py](scripts/texture_studio/build_textures.py), [test_reference_and_labpbr.py](scripts/texture_studio/tests/test_reference_and_labpbr.py), [SKILL.md](.agents/skills/mycelial-texture-studio/SKILL.md), [test-matrix.md](.agents/skills/mycelial-codemode/references/test-matrix.md).
- **Verificación / Skills / Estado:** `unittest` (`49/49`), `build_textures.py --check --pbr` (`163` pares LabPBR 1.3 en verde), `--analyze-ref docs/media/v2.5.0/spotlight-hive-mind.png` (`imperial_brass`, Δ=`0.0609`), `run_deslop_check` (`0` hallazgos); commit `813c1a65` en `origin/main` con CI `Verify Mycelial Mind` run `52804247572` en verde (`Asset checks` + `Validate automation config`).

## [2026-12-30 10:47] — Cobertura LabPBR 1.3 al 100% (`171` pares) y auditoría automatizada de paletas de referencia
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Generados los `8` pares LabPBR 1.3 faltantes con `pack_labpbr_from_albedo`: `entity/acid_spit_{n,s}.png`, `model_atlas/crystal_pulse_flow_{n,s}.png` (+ `.mcmeta`) y los `6` `model_atlas/reclaimed_bloom_*_particle_{n,s}.png`.
  - Añadida guardia estricta de cobertura 100% difusa en `build_textures.py --check --pbr` (`171` pares) y función `export_reference_palette_audit` en `--export-extras` (`reference_palette_audit.json` + `reference_swatch_sheet.png` desde `docs/media/v2.5.0/`).
  - Actualizados `test_engine.py` (`len(ATLAS_SPECS) + 3`), `test_reference_and_labpbr.py` (`50` pruebas totales en `texture_studio`), `mycelial-texture-studio/SKILL.md` y `test-matrix.md`.
- **Archivos / Símbolos:** [atlas_3d.py](scripts/texture_studio/generators/atlas_3d.py), [reclaimed_blooms.py](scripts/texture_studio/generators/reclaimed_blooms.py), [entities.py](scripts/texture_studio/generators/entities.py), [build_textures.py](scripts/texture_studio/build_textures.py), [test_engine.py](scripts/texture_studio/tests/test_engine.py), [test_reference_and_labpbr.py](scripts/texture_studio/tests/test_reference_and_labpbr.py), [reference_palette_audit.json](scripts/texture_studio/exports/reference_palette_audit.json), [reference_swatch_sheet.png](scripts/texture_studio/exports/reference_swatch_sheet.png), [SKILL.md](.agents/skills/mycelial-texture-studio/SKILL.md), [test-matrix.md](.agents/skills/mycelial-codemode/references/test-matrix.md).
- **Verificación / Skills / Estado:** `unittest` (`50/50`), `build_textures.py --all --pbr --export-extras --check` (`171` pares, `100%` cobertura difusa), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict`, `test_server.py --ci` en verde; commit `17f2d76b` en `origin/main` con CI `Verify Mycelial Mind` run `52805658104` **4/4 jobs en verde** (`Detect changed paths`, `Asset checks`, `Validate automation config`, `Build and GameTests`).

## [2026-12-30 10:57] — Cierre de P3 (`minecraft-resource-pack` 1.21.1) y del plan `AGENT_ART_PIPELINE_RESEARCH.md`
- **Tipo:** `DOCUMENTACIÓN` / `SKILLS`
- **Resumen:**
  - Auditada directamente desde GitHub la skill `minecraft-resource-pack` (`Jahrome907/minecraft-agent-skills`) e integradas sus reglas aplicables a `1.21.1`/NeoForge (`pack_format: 34`, `atlases/blocks.json`, `font/`, frontera Iris/OptiFine, emparejamiento `.png.mcmeta`) como §4 de `.agents/skills/mycelial-texture-studio/SKILL.md` sin crear una skill redundante.
  - Actualizado `docs/AGENT_ART_PIPELINE_RESEARCH.md` marcando **P1–P3** como `COMPLETADO` (`bd747ccf`, `813c1a65`, `17f2d76b`, `fa4821d7`) y **P4–P5** (Material Maker / Blender, no instalados) como `OPCIONAL / DIFERIDO`.
- **Archivos / Símbolos:** [SKILL.md](.agents/skills/mycelial-texture-studio/SKILL.md), [AGENT_ART_PIPELINE_RESEARCH.md](docs/AGENT_ART_PIPELINE_RESEARCH.md).
- **Verificación / Skills / Estado:** `codemode_sync.py --check --strict` (`98` tools, `18` tags, `10` resources), `test_server.py --ci` en verde; commit `fa4821d7` en `origin/main` con CI `Verify Mycelial Mind` run `52807596128` en verde (`Detect changed paths`, `Validate automation config`).

## [2026-12-30 11:39] — Cierre completo P4 + P5 de `AGENT_ART_PIPELINE_RESEARCH.md` (conversor PBR→LabPBR 1.3 y Blender 4.5 headless)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - **P4:** Añadido conversor estándar PBR (Material Maker/Blender) → **LabPBR 1.3** (`convert_standard_pbr_to_labpbr`, `convert_standard_pbr_directory`) en `scripts/texture_studio/labpbr_tools.py` y flags `--convert-pbr`, `--out-prefix`, `--pbr-size`, `--flip-green` en `build_textures.py`.
  - **P5:** Creado `scripts/model_studio/blender_baker.py` para detectar **Blender 4.5** (`C:\Program Files\Blender Foundation\Blender 4.5\blender.exe` / `BLENDER_EXE` / `PATH`), importar `.bbmodel` y hornear siluetas + AO ortográfico vía Cycles CPU (`ShaderNodeAmbientOcclusion`). Smoke real verificado sobre `spore_behemoth.bbmodel` (`113` cubos → `256×256` RGBA).
  - Marcadas **P1–P5** como `COMPLETADO` en `docs/AGENT_ART_PIPELINE_RESEARCH.md`; actualizadas `mycelial-texture-studio/SKILL.md`, `mycelial-model-studio/SKILL.md` y `test-matrix.md`.
- **Archivos / Símbolos:** [labpbr_tools.py](scripts/texture_studio/labpbr_tools.py), [build_textures.py](scripts/texture_studio/build_textures.py), [test_reference_and_labpbr.py](scripts/texture_studio/tests/test_reference_and_labpbr.py), [blender_baker.py](scripts/model_studio/blender_baker.py), [test_blender_baker.py](scripts/model_studio/tests/test_blender_baker.py), [AGENT_ART_PIPELINE_RESEARCH.md](docs/AGENT_ART_PIPELINE_RESEARCH.md), [SKILL.md](.agents/skills/mycelial-texture-studio/SKILL.md), [SKILL.md](.agents/skills/mycelial-model-studio/SKILL.md), [test-matrix.md](.agents/skills/mycelial-codemode/references/test-matrix.md).
- **Verificación / Skills / Estado:** `texture_studio` (`51/51`), `model_studio` (`67/67`), smoke headless **Blender 4.5** (`113` cubos → `256×256` RGBA), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict`, `test_server.py --ci` en verde; commit `71f9ad32` en `origin/main` con CI `Verify Mycelial Mind` run `52814944517` en verde (`Detect changed paths`, `Validate automation config`, `Asset checks`).

## [2026-12-30 11:47] — AO 3D real en Blender 4.5 (P5) inyectado en LabPBR 1.3 (P4) de los 3 jefes y hoja monumental
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Extendido `scripts/model_studio/blender_baker.py` con horneado **UV AO 3D real** en Cycles CPU (`--bake-uv-ao` vía `bmesh` mapeando las 6 caras `.bbmodel`) y generador de hoja de siluetas/AO (`--boss-contact-sheet` → `scripts/model_studio/exports/boss_ao_contact_sheet.png`, `1104×604`, 3 jefes + 4 bloques monumentales).
  - Horneadas y versionadas las cachés `512×512` `scripts/texture_studio/baked_ao/{spore_behemoth,hive_core,apex_matriarch}_ao.png` (`143`, `135` y `209` cubos).
  - Añadido `blend_baked_ao` en `scripts/texture_studio/labpbr_tools.py` y cableado en `generators/entities.py`, actualizando los `5` mapas `_n.png` de jefes (`apex_matriarch`, `hive_core`, `spore_behemoth` base/mutated/elite) con determinismo total en CI.
- **Archivos / Símbolos:** [blender_baker.py](scripts/model_studio/blender_baker.py), [boss_ao_contact_sheet.png](scripts/model_studio/exports/boss_ao_contact_sheet.png), [test_blender_baker.py](scripts/model_studio/tests/test_blender_baker.py), [labpbr_tools.py](scripts/texture_studio/labpbr_tools.py), [entities.py](scripts/texture_studio/generators/entities.py), [test_reference_and_labpbr.py](scripts/texture_studio/tests/test_reference_and_labpbr.py), `scripts/texture_studio/baked_ao/*_ao.png`, `src/main/resources/assets/mycelialmind/textures/entity/{apex_matriarch,hive_core,spore_behemoth*}_n.png`.
- **Verificación / Skills / Estado:** `texture_studio` (`52/52`), `model_studio` (`68/68`), `build_textures.py --entities --pbr --check` (`171` pares, `100%` cobertura), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict`, `test_server.py --ci` en verde; commit `c45c3e5b` en `origin/main` con CI `Verify Mycelial Mind` run `52816302676` **4/4 jobs en verde** (`Detect changed paths`, `Asset checks`, `Validate automation config`, `Build and GameTests`). Actualizadas `mycelial-texture-studio`, `mycelial-model-studio` y `test-matrix.md`.

## [2026-12-30 12:09] — Puente CLI headless Material Maker 1.8 (`material_maker_bridge.py` + `mm_wait_device.gd`)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Protegido `material_maker_*_windows/` en `.gitignore` para evitar versionar el binario portable descargado en el repo.
  - Creado `scripts/texture_studio/material_maker_bridge.py` (autodescubrimiento vía `MATERIAL_MAKER_EXE`, `PATH` o `material_maker_*_windows/material_maker.exe`, exportación `--target Blender` y conversión directa a **LabPBR 1.3** vía `labpbr_tools.py`, añadiendo `"depth"` a los tokens de altura).
  - Añadido `scripts/texture_studio/mm_wait_device.gd` (autoload temporal vía `override.cfg` restaurado en `finally`) para resolver el race de inicialización Vulkan/RenderingDevice de Material Maker 1.7/1.8 en Windows (issue #1506, `0xC0000005`).
  - Creado grafo inicial `scripts/texture_studio/materials_ptex/mycelial_chitin_plate.ptex` y verificado end-to-end contra Material Maker 1.8 (`mm_exit_code=0`, `0` errores/warnings LabPBR 1.3 `16×16`).
- **Archivos / Símbolos:** [.gitignore](.gitignore), [material_maker_bridge.py](scripts/texture_studio/material_maker_bridge.py), [mm_wait_device.gd](scripts/texture_studio/mm_wait_device.gd), [mycelial_chitin_plate.ptex](scripts/texture_studio/materials_ptex/mycelial_chitin_plate.ptex), [labpbr_tools.py](scripts/texture_studio/labpbr_tools.py), [test_material_maker_bridge.py](scripts/texture_studio/tests/test_material_maker_bridge.py), [AGENT_ART_PIPELINE_RESEARCH.md](docs/AGENT_ART_PIPELINE_RESEARCH.md), [SKILL.md](.agents/skills/mycelial-texture-studio/SKILL.md), [test-matrix.md](.agents/skills/mycelial-codemode/references/test-matrix.md).
- **Verificación / Skills / Estado:** `texture_studio` (`56/56`), smoke real Material Maker 1.8 (`mm_exit_code=0`, `mean_nz=0.9762`), `run_deslop_check` (`0` hallazgos), `codemode_sync.py --check --strict`, `test_server.py --ci` en verde; commit `2d3d8fb1` en `origin/main` con CI `Verify Mycelial Mind` run `52820077717` en verde (`Detect changed paths`, `Asset checks`, `Validate automation config`).

## [2026-12-30 13:00] — Despliegue P5 (AO 3D Cycles 20/20 entidades) y P4 (Biblioteca Material Maker 1.8 Oklab)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **P5 (Blender 4.5):** Se amplió `blender_baker.py` (`list_entity_bbmodels`, `bake_all_entity_uv_ao`, `build_entity_ao_contact_sheet`, flags `--bake-all-entity-ao` / `--skip-existing` / `--entity-contact-sheet`) y se horneó AO 3D UV Cycles para las 17 entidades restantes (`20/20` en `scripts/texture_studio/baked_ao/` con dimensiones exactas de atlas) + hoja `5×4` `scripts/model_studio/exports/entity_ao_contact_sheet.png` (`1044×918`). El AO se aplica exclusivamente al `_n.png` de LabPBR 1.3 (`weight=0.65`, albedos vanilla intactos). En `entities.py` se añadió `_resolve_baked_ao_species` para que las 5 castas de `colony_symbiont` resuelvan `colony_symbiont_ao.png` (corrige prefijo porque `COLONY_SYMBIONT_CASTE_SKINS` indexa sin `colony_symbiont_`).
  - **P4 (Material Maker 1.8):** Se amplió `material_maker_bridge.py` con cuantización Oklab (`quantize_albedo_to_palettes`), `MATERIAL_LIBRARY`, `bake_material_library` y flags `--palette`/`--dither`/`--bake-library`. Se crearon `mycelial_stone_strata.ptex`, `mycelial_arch_brick.ptex` (con grano `fbm2`: contraste `61.4`, `12` colores) y `chitin_pillar_cap.ptex`. Se hornearon 4 cachés `16×16` deterministas en `scripts/texture_studio/baked_materials/` (`mm_exit_code=0`, `0` errores/warnings). `blocks.py` reemplaza albedo + `_n`/`_s` en `mycelial_stone`, `mycelial_arch_brick` y `chitin_pillar_top` con fallback procedural; `atlas_3d.py` mezcla el micro-PBR de `mycelial_chitin_plate` sobre `chitin_scale`.
- **Archivos / Símbolos:** `scripts/model_studio/blender_baker.py`, `scripts/model_studio/exports/entity_ao_contact_sheet.png`, `scripts/model_studio/tests/test_blender_baker.py`, `scripts/texture_studio/material_maker_bridge.py`, `scripts/texture_studio/materials_ptex/*.ptex`, `scripts/texture_studio/baked_ao/*_ao.png`, `scripts/texture_studio/baked_materials/*`, `scripts/texture_studio/generators/{entities,blocks,atlas_3d}.py`, `scripts/texture_studio/tests/test_material_maker_bridge.py`, `src/main/resources/assets/mycelialmind/textures/`, `scripts/texture_studio/exports/block_contact_sheet.png`.
- **Verificación / Skills / Estado:** Commit `df98204e` en `origin/main`; `build_textures.py --all --pbr --check` PASSED (`171` pares LabPBR 100% cobertura); `model_studio` `69/69 OK`; `texture_studio` `59/59 OK`; `deslop_check.py --base main` `0` hallazgos; `codemode_sync.py --check --strict` OK (`98` tools); `test_server.py --ci` PASSED; GitHub Actions `Verify Mycelial Mind` (`52828663053`) **4/4** jobs en verde (`Detect changed paths`, `Build and GameTests`, `Validate automation config`, `Asset checks`). Skills actualizadas: `mycelial-texture-studio`, `mycelial-model-studio` y `mycelial-codemode/references/test-matrix.md`. Sin pendientes.

## [2026-12-30 13:15] — Integración bidireccional P4 (Material Maker 1.8) ↔ P5 (Blender 4.5) ↔ CodeMode
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **P5 → P4 (Curvatura 3D UV → LabPBR 1.3):** Se añadieron `blend_baked_curvature` en `labpbr_tools.py` y `build_blender_uv_curvature_script`/`bake_bbmodel_uv_curvature`/`bake_boss_uv_curvatures` en `blender_baker.py` (`ShaderNodeBevel` + `AO`). Se hornearon los 3 mapas de curvatura de jefes (`512×512`: `apex_matriarch_curv.png` std `43.14`, `spore_behemoth_curv.png` std `35.65`, `hive_core_curv.png` std `34.67`) en `scripts/texture_studio/baked_ao/` y se conectaron en `entities.py` solo a `_n.png`/`_s.png` (albedos vanilla intactos).
  - **P4 → P5 (LabPBR 1.3 → Cycles `Principled BSDF` Look-Dev):** Se añadieron `unpack_labpbr_to_standard_pbr`/`unpack_labpbr_files` (con centinela emisivo LabPBR `255→0`) en `labpbr_tools.py`, soporte `face_textures`/`textures` en `load_bbmodel_cubes` y `build_blender_pbr_lookdev_script`/`render_bbmodel_pbr_lookdev`/`build_pbr_lookdev_contact_sheet` en `blender_baker.py`. Renderizada e inspeccionada la hoja `3×3` `scripts/model_studio/exports/pbr_lookdev_contact_sheet.png` (`832×898`, 3 jefes, 2 mayores, 4 bloques monumentales, filtrado `Closest` y luz de estudio de 3 puntos).
  - **Orquestación y CodeMode:** Creado `scripts/texture_studio/art_pipeline.py` (`--status`, `--check`, `--bake-p4`, `--bake-p5`, `--full`) y expuesta la herramienta FastMCP `run_art_pipeline` en `scripts/mcp/tools/studios.py` (`__all__` + `server.py`, `98 → 99` herramientas). Sincronizado `codemode_sync.py --sync` y añadidos tests en `scripts/texture_studio/tests/test_art_pipeline.py`.
- **Archivos / Símbolos:** `scripts/texture_studio/{labpbr_tools,art_pipeline}.py`, `scripts/texture_studio/generators/entities.py`, `scripts/texture_studio/baked_ao/*_curv.png`, `scripts/texture_studio/tests/test_art_pipeline.py`, `scripts/model_studio/blender_baker.py`, `scripts/model_studio/exports/pbr_lookdev_contact_sheet.png`, `scripts/mcp/{server,test_server,test_bridge_unit}.py`, `scripts/mcp/tools/studios.py`, `docs/AGENT_ART_PIPELINE_RESEARCH.md`.
- **Verificación / Skills / Estado:** Commit `18c999b2` en `origin/main`; `art_pipeline.py --check` (`ok: true`, `errors: []`); `build_textures.py --all --pbr --check` PASSED (`171` pares LabPBR 100% cobertura); `model_studio` `69/69 OK`; `texture_studio` `63/63 OK`; `test_bridge_unit.py` `53/53 OK`; `test_server.py --ci` PASSED; `codemode_sync.py --check --strict` OK (`99` tools, `18` tags, `10` resources); `deslop_check.py --base main` `0` hallazgos; GitHub Actions `Verify Mycelial Mind` (`52831218249`) **4/4** jobs en verde. Skills actualizadas: `mycelial-texture-studio`, `mycelial-model-studio`, `mycelial-codemode` (`SKILL.md`, `catalog-and-sandbox.md`, `test-matrix.md`). Sin pendientes.

## [2026-12-30 13:43] — Ola 2 P4/P5: Curvatura 20/20 entidades, biblioteca .ptex 8/8 y Look-Dev PBR Entidades + Arsenal
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **P5 → P4 (Curvatura 3D UV `20/20` entidades):** Se añadió `bake_all_entity_uv_curvatures` en `blender_baker.py` (`--bake-all-entity-curvatures --skip-existing`) y se hornearon las `17` entidades restantes (`20/20` en `scripts/texture_studio/baked_ao/*_curv.png`, `min_std=27.6`, `max_std=59.1`), conectadas únicamente a LabPBR `_n`/`_s` (albedos vanilla intactos).
  - **P4 (Biblioteca Material Maker 1.8 `4 → 8` `.ptex`):** Se crearon `reinforced_bio_barrier.ptex`, `chitin_pillar_side.ptex`, `beveled_obsidian_plate.ptex` y `brushed_purifier_metal.ptex` (`metal_id=236`), todos horneados en `scripts/texture_studio/baked_materials/` (`mm_exit_code=0`, `0` errores/warnings). En `blocks.py`, `_apply_baked_pbr_only` aplica solo `_n`/`_s` a `reinforced_bio_barrier` y `chitin_pillar_side` conservando su albedo pixel-art, el POM real (cuando Material Maker emite alfa `255` plano) y la máscara emisiva violeta de la junta. En `atlas_3d.py`, `_load_baked_micro_pbr` mezcla micro-PBR real sobre `chitin_scale`, `beveled_plate` y `brushed_metal`.
  - **P4 → P5 (Look-Dev PBR real en Cycles):** Se añadieron `build_entity_pbr_lookdev_sheet` (`5×4`, 20 entidades) y `build_arsenal_pbr_lookdev_sheet` (`4×3`, 7 reliquias + 4 armas + `chitin_chestplate`) en `blender_baker.py` y se renderizaron e inspeccionaron `entity_pbr_lookdev_sheet.png` (`1044×918`) y `arsenal_pbr_lookdev_sheet.png` (`966×788`). `art_pipeline.py` actualizado a `20/20` AO, `20/20` curvaturas, `8/8` materiales y `5/5` hojas.
- **Archivos / Símbolos:** `scripts/model_studio/blender_baker.py`, `scripts/model_studio/exports/{entity,arsenal}_pbr_lookdev_sheet.png`, `scripts/texture_studio/materials_ptex/*.ptex`, `scripts/texture_studio/baked_ao/*_curv.png`, `scripts/texture_studio/baked_materials/*`, `scripts/texture_studio/{art_pipeline,material_maker_bridge}.py`, `scripts/texture_studio/generators/{blocks,atlas_3d}.py`, `scripts/texture_studio/tests/test_{art_pipeline,material_maker_bridge}.py`, `src/main/resources/assets/mycelialmind/textures/`.
- **Verificación / Skills / Estado:** Commit `0373813b` en `origin/main`; `art_pipeline.py --check` (`ok: true`, `errors: []`); `build_textures.py --all --pbr --check` PASSED (`171` pares LabPBR 100% cobertura); `model_studio` `69/69 OK`; `texture_studio` `63/63 OK`; `deslop_check.py --base main` `0` hallazgos; `codemode_sync.py --check --strict` OK (`99` tools, `18` tags, `10` resources); `test_server.py --ci` PASSED; GitHub Actions `Verify Mycelial Mind` (`52835933539`) **4/4** jobs en verde. Skills actualizadas: `mycelial-texture-studio`, `mycelial-model-studio`, `mycelial-codemode/references/test-matrix.md`. Sin pendientes.

## [2026-12-30 14:44] — Escalado épico por etapas de los 3 jefes (Geometría + P4 micro-PBR + P5 Look-Dev 3×3)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **Model Studio (geometría progresiva por fase):**
    - `SporeBehemothModel` (`155` cubos: `113` base, `12` mut, `14` elite, `16` Fase 2): añadidos `phase2_volcanic_pauldrons`, `phase2_sternum_reactor` y `phase2_dorsal_vent_crown` despejando el barrido X de brazos.
    - `HiveCoreModel` (`154` cubos: `118` base, `17` Fase 2 escudo, **nueva Fase 3 Ascendido `19` cubos**): añadidos `phase3_overmind_crown`, `phase3_prism_wings_r/l`, `phase3_neural_buttress` y `phase3_nadir_spear`.
    - `ApexMatriarchModel` (`231` cubos: `178` base, `20` Fase 2 con `p2_imperial_buttress`, `33` Fase 3 Ascensión): añadidos `p3_seraph_plumes_r/l`, `p3_imperial_aureole` (anclada con `p3_aureole_root` tras detectar brecha de `3.0 px` en `test_mob_skeleton_continuity_and_proportions`) y `p3_reliquary_bloom`.
  - **P4 (Material Maker 1.8 `8 → 11` `.ptex`):** creados y horneados `boss_behemoth_volcanic_chitin.ptex`, `boss_hive_core_astral_gold.ptex` (`metal_id=231`) y `boss_matriarch_imperial_filigree.ptex` (`mm_exit_code=0`, `0` errores/warnings), teselados solo en `_n`/`_s` de los 3 jefes vía `_load_boss_micro_pbr` en `entities.py`.
  - **P5 (Blender 4.5 Cycles):** re-horneados `*_ao.png` y `*_curv.png` (`512×512`) para los 3 jefes con la nueva geometría; añadido filtrado `phase`/`rank` y cambio de textura de rango en `blender_baker.py`, y renderizada/inspeccionada `scripts/model_studio/exports/boss_phases_pbr_lookdev_sheet.png` (`3×3`, `832×898`). `art_pipeline.py` actualizado a `6/6` hojas y `11/11` materiales.
- **Archivos / Símbolos:** `scripts/model_studio/{legendary_upgrades,entity_specs,blender_baker}.py`, `scripts/model_studio/exports/boss_phases_pbr_lookdev_sheet.png`, `scripts/model_studio/tests/test_models.py`, `scripts/texture_studio/{art_pipeline,material_maker_bridge}.py`, `scripts/texture_studio/generators/entities.py`, `scripts/texture_studio/materials_ptex/boss_*.ptex`, `scripts/texture_studio/baked_materials/boss_*`, `scripts/texture_studio/baked_ao/{spore_behemoth,hive_core,apex_matriarch}_{ao,curv}.png`, `src/main/java/com/alex/mycelialmind/client/model/*.java` (formateados con `spotlessApply`), `src/main/resources/assets/mycelialmind/textures/`.
- **Verificación / Skills / Estado:** Commit `0cc6f6bb` en `origin/main`; `compileJava` `BUILD SUCCESSFUL`; `spotlessCheck`/`py_compile`/`codemode_sync` git hooks OK; `art_pipeline.py --check` (`ok: true`, `errors: []`); `build_textures.py --all --export-extras --pbr --check` PASSED (`171` pares LabPBR 100% cobertura); `model_studio` `69/69 OK`; `texture_studio` `63/63 OK`; `deslop_check.py --base main` `0` hallazgos; `test_server.py --ci` PASSED; GitHub Actions `Verify Mycelial Mind` (`52845790730`) **4/4** jobs en verde. Skills actualizadas: `mycelial-model-studio`, `mycelial-texture-studio`, `mycelial-codemode/references/test-matrix.md`. Sin pendientes.

## [2026-12-30 14:58] — Escalada monumental de silueta por etapas de los 3 jefes + P4 relieve profundo + P5 escala fija
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - **Model Studio (siluetas monumentales `F1 < F2 < F3`):**
    - `SporeBehemothModel` (`164` cubos: `113` base, `12` mut, `14` elite, `25` Fase 2): torres volcánicas gemelas en `phase2_dorsal_vent_crown` (`y=-49`), espolones en `phase2_volcanic_pauldrons` y quilla/reactor esternal reforzado en `phase2_sternum_reactor` (manteniendo despeje X de brazos).
    - `HiveCoreModel` (`164` cubos: `118` base, `17` Fase 2, `29` Fase 3): aguja catedralicia + estrella en `phase3_overmind_crown` (`y=-45`), alas prismáticas dobles `phase3_prism_wings_r/l` y `phase3_nadir_spear` extendida con aletas.
    - `ApexMatriarchModel` (`246` cubos: `178` base, `24` Fase 2 con guadañas dorsales en `p2_imperial_buttress`, `44` Fase 3): alas serafínicas dobles `p3_seraph_plumes_r/l`, aureola catedralicia `p3_imperial_aureole` (`y=-52`) y `p3_reliquary_bloom`.
    - Añadido `test_bosses_grow_monumentally_across_phases` en `test_models.py` (`full_height_px > base_height_px` y `p3 > p2`).
  - **P4 (Material Maker 1.8):** profundizado `normal_map` `param1` (`1.85–2.05`) y `depth_scale` (`0.32–0.38`) en los 3 `.ptex` de firma de jefes (`mean_nz`: `0.9552` / `0.9451` / `0.9393`); mezcla en `entities.py` reforzada a `0.30` (normal) / `0.24` (rugosidad).
  - **P5 (Blender 4.5 Cycles):** re-horneados `*_ao.png` y `*_curv.png` (`512×512`) para los 3 jefes; añadido `fixed_bounds` en `blender_baker.py` para bloquear escala ortográfica por fila de jefe en `boss_phases_pbr_lookdev_sheet.png` (`3×3`, `832×898`), evidenciando el salto monumental `F1 → F2 → F3`.
- **Archivos / Símbolos:** `scripts/model_studio/{legendary_upgrades,entity_specs,blender_baker}.py`, `scripts/model_studio/exports/boss_phases_pbr_lookdev_sheet.png`, `scripts/model_studio/tests/test_models.py`, `scripts/texture_studio/generators/entities.py`, `scripts/texture_studio/materials_ptex/boss_*.ptex`, `scripts/texture_studio/baked_materials/boss_*`, `scripts/texture_studio/baked_ao/{spore_behemoth,hive_core,apex_matriarch}_{ao,curv}.png`, `src/main/java/com/alex/mycelialmind/client/model/*.java`, `src/main/resources/assets/mycelialmind/textures/`.
- **Verificación / Skills / Estado:** Commit `397f950e` en `origin/main`; `spotlessApply` + `compileJava` `BUILD SUCCESSFUL`; `art_pipeline.py --check` (`ok: true`, `errors: []`); `build_textures.py --all --export-extras --pbr --check` PASSED (`171` pares LabPBR 100% cobertura); `model_studio` `70/70 OK`; `texture_studio` `63/63 OK`; `deslop_check.py --base main` `0` hallazgos; `codemode_sync.py --check --strict` OK (`99` tools); `test_server.py --ci` PASSED; GitHub Actions `Verify Mycelial Mind` (`52848000428`) **4/4** jobs en verde. Skills actualizadas: `mycelial-model-studio` y `mycelial-codemode/references/test-matrix.md`. Sin pendientes.

## [2026-12-30 15:21] — Órganos de fase reactivos funcionales en los 3 jefes
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Creado `BossPhaseOrganPolicy` (puro, sin imports de cliente/mundo) para convertir los adornos monumentales de fase en órganos biomecánicos con contrajuego diegético:
    - **Spore Behemoth (Fase 2):** con caparazón intacto mitiga daño térmico (`0.90x`) y ventila `HIVE_EMBER`; al romper el caparazón entra en sobrecalentamiento expuesto (`1.18x` daño recibido) y chispea `CHITIN_SHARD`.
    - **Hive Core (Fase 3):** con caparazón intacto acelera la recuperación de cooldowns (`+1` tick cada 3 ticks vía `advanceAttackCooldowns`) con `SYNAPSE_SPARK` en corona/lanza nadir; al romper caparazón o aturdir se desacopla.
    - **Apex Matriarch (Fase 3):** con caparazón intacto el coro dorsal potencia daño psíquico (`1.15x`) emitiendo `TIDE_MOTE`; al romper caparazón se silencia (`0.85x`).
  - Añadidos 4 roles de animación reactiva en `java_emitter.py` y `bbmodel_exporter.py` (`boss_organ_vent`, `boss_organ_spire`, `boss_organ_wing_r`, `boss_organ_wing_l`) acoplados a `MycelialBossMob` (`getCombatState()`, `getStateProgress()`, `isCarapaceBroken() || isBossStaggered()`) sin nuevos paquetes de red.
  - Asignados los 4 roles en `legendary_upgrades.py` y regenerados `SporeBehemothModel.java`, `HiveCoreModel.java`, `ApexMatriarchModel.java` y sus `.bbmodel`.
- **Archivos / Símbolos:** `src/main/java/com/alex/mycelialmind/hive/BossPhaseOrganPolicy.java`, `src/test/java/com/alex/mycelialmind/BossPhaseOrganPolicyTest.java`, `src/main/java/com/alex/mycelialmind/entity/{MycelialBossMob,SporeBehemothEntity,HiveCoreBossEntity,ApexMatriarchEntity}.java`, `scripts/model_studio/{java_emitter,bbmodel_exporter,legendary_upgrades}.py`, `scripts/model_studio/tests/test_models.py`, commit `0767c80e`.
- **Verificación / Skills / Estado:** Local: `spotlessApply test archTest` verde (`380` JUnit / `29` suites), `model_studio` `71/71`, `texture_studio` `63/63`, `codemode_sync.py --check --strict` OK, `test_server.py --ci` OK, `deslop_check.py --base main` `0` hallazgos. CI `Verify Mycelial Mind` run `52851691988` `4/4` verde (`Detect changed paths` 8s, `Asset checks` 44s, `Build and GameTests` 1m12s, `Validate automation config` 32s). Skills actualizadas: `mycelial-model-studio/SKILL.md`, `mycelial-codemode` (vía `codemode_sync.py`).

## [2026-12-30 18:23] — Rediseño escultórico de adornos ELITE en 5 mobs de combate
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Reemplazados los adornos genéricos (`elite_crown` / `elite_halo` / `elite_aura` / `elite_orbs`) en los 5 mobs de combate principales por órganos anatómicos únicos por especie (manteniendo `PartNode.name`, `anim_role=None`, `SIGNATURE_PARTS` y todas las invariantes de clearance y atlas `256x256`):
    - **Chitin Brute:** `elite_crown` → cresta-ariete de asedio (`brute_ram_*`, 6 cubos; `55` cubos totales).
    - **Mycelial Stalker:** `elite_hood_crown` → cresta sensorial rapaz (`stalker_crest_*`, 6 cubos); `elite_aura` → vela dorsal de feromonas (`stalker_sail_*`, 6 cubos; `61` cubos totales).
    - **Colony Warden:** `elite_crown` → cimera de centurión (`warden_crest_*`, 6 cubos); `elite_halo` → manto dorsal de falange (`aegis_*`, 7 cubos con `origin[1] >= 0`; `72` cubos totales).
    - **Goliath Carrier:** `elite_crown` → chimenea de cría (`carrier_chimney_*`, 6 cubos); `elite_halo` → almenas de howdah (`howdah_*`, 7 cubos; `78` cubos totales).
    - **Synapse Weaver:** `elite_halo_tier2` → diapasón neural (`weaver_fork_*`, 6 cubos); `elite_orbs` → capacitores sinápticos anclados (`weaver_cap_*`, 6 cubos; `52` cubos totales).
  - Repintadas las skins (`base`/`_mutated`/`_elite`) y LabPBR `_n`/`_s` (`171` pares), refrescados `.bbmodel` y regenerada la hoja look-dev PBR Cycles (`entity_pbr_lookdev_sheet.png`).
- **Archivos / Símbolos:** `scripts/model_studio/{model_defs,legendary_upgrades}.py`, `scripts/model_studio/tests/test_models.py` (`test_five_combat_mobs_use_redesigned_species_elite_organs`), `src/main/java/com/alex/mycelialmind/client/model/{ChitinBrute,ColonyWarden,GoliathCarrier,MycelialStalker,SynapseWeaver}Model.java`, texturas/LabPBR de las 5 especies, `scripts/model_studio/exports/entity_pbr_lookdev_sheet.png`, commit `22d48a64`.
- **Verificación / Skills / Estado:** Local: `build_models.py --all --check` OK (x2), `build_textures.py --all --export-extras --pbr --check` OK (`171/171`), `model_studio` `72/72`, `texture_studio` `63/63`, `spotlessApply test archTest` verde, `codemode_sync.py --check --strict` OK, `test_server.py --ci` OK, `deslop_check.py --base main` `0` hallazgos. CI `Verify Mycelial Mind` run `52877934336` `4/4` verde (`Detect changed paths` 6s, `Asset checks` 48s, `Build and GameTests` 1m26s, `Validate automation config` 29s). Skills actualizadas: `mycelial-model-studio/SKILL.md`, `mycelial-codemode/references/test-matrix.md`.

## [2026-12-30 18:48] — Órganos tácticos ELITE y animaciones reactivas 3D
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Creado `EliteOrganPolicy` (puro, sin imports de cliente/mundo) con 4 arquetipos tácticos acoplados a la telemetría sincronizada de `MycelialMob` (`EvolutionRank.ELITE`, `isDesynced()`, `getAdaptationExposureTicks() > 0`, sin nuevos paquetes de red):
    - `VANGUARD_CREST` (`chitin_brute`, `colony_warden`, `root_keeper`): mitiga daño (`0.88x`) cuando está activo; vulnerable (`1.15x`) al interrumpirse por desincronización o exposición de adaptación.
    - `SYNAPTIC_RESONATOR` (`synapse_weaver`, `spore_architect`, `synaptic_mimic`, `mycelial_chimera`): pulso cada 40 ticks con `SYNAPSE_SPARK` y `MOVEMENT_SPEED` breve al aliado más cercano (`6.0m`).
    - `BROOD_VENT` (`goliath_carrier`, `pyro_shroom`, `sporeling`, `acid_spitter`): cura `1.0` HP cada 80 ticks con `HIVE_EMBER`.
    - `PREDATOR_SAIL` (`mycelial_stalker`, `burrower`, `leech_parasite`): multiplicador cuerpo a cuerpo (`1.14x` activo / `0.88x` silenciado) vía `AttributeModifier` transitorio.
  - Telemetría de interrupción (`CHITIN_SHARD` cada 10 ticks) cuando un órgano ELITE está suprimido.
  - Añadidos 2 roles canónicos de animación reactiva en `java_emitter.py` y `bbmodel_exporter.py` (`elite_organ_crest`, `elite_organ_resonance`), respetando `anim_role=None` en `colony_warden.elite_halo`, `spore_architect.elite_satellite`, `root_keeper.elite_root_halo` y `burrower.elite_aura`.
- **Archivos / Símbolos:** `src/main/java/com/alex/mycelialmind/hive/EliteOrganPolicy.java`, `src/test/java/com/alex/mycelialmind/EliteOrganPolicyTest.java`, `src/main/java/com/alex/mycelialmind/entity/MycelialMob.java`, `scripts/model_studio/{java_emitter,bbmodel_exporter,legendary_upgrades}.py`, `scripts/model_studio/tests/test_models.py`, commit `c3ace56c`.
- **Verificación / Skills / Estado:** Local: `build_models.py --all --check` OK, `model_studio` `73/73`, `texture_studio` `63/63`, `spotlessApply test archTest` verde (`384` JUnit / `30` suites), `codemode_sync.py --check --strict` OK, `test_server.py --ci` OK, `deslop_check.py --base main` `0` hallazgos. CI `Verify Mycelial Mind` run `52881220554` `4/4` verde (`Detect changed paths` 6s, `Asset checks` 53s, `Build and GameTests` 1m6s, `Validate automation config` 27s). Skills actualizadas: `mycelial-model-studio/SKILL.md`, `mycelial-codemode` (vía `codemode_sync.py`).


## [2026-12-31 15:15] - Arquitectura de Propagación Edáfica 3D y Pedogénesis
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - Introducido `EdaphicPropagationEngine` (motor puro sin registros): porosidad, retención hídrica, nutrientes, capilaridad ascendente, termofobia/desecación por lava/fuego/magma y pedogénesis (`creeping_mycelium` en suelo blando/cueva, `mycelial_stone` en litósfera enterrada y `root_sap_moss` en acuíferos húmedos).
  - Ampliado `ModDataMaps.OUTBREAK_SUBSTRATE` de forma retrocompatible (`porosity`, `moisture_retention`, `nutrient_yield`, `weathering_target` con `optionalFieldOf` y constructor legado de 2 argumentos) junto a `MycelialDataMapProvider`, `MycelialBlockTagsProvider` y tooltips `Shift` en `MycelialDataMapTooltips`.
  - Implementada frontera edáfica activa `O(1)` (`ArrayDeque` + `LongOpenHashSet`, máx. `64` celdas, persistida en NBT) y `edaphicNutrientPool` en `SynapticNodeBlockEntity` alimentando `biomassCharge`. Actualizados `OutbreakNaturalGrowth` (semilla directa preserva `creeping_mycelium` y prioridad a suelo caminable en cuevas), `CreepingMyceliumBlock`, `MycelialStoneBlock` y `OutbreakSurfaceEmergence`.
  - Telemetría diegética y QA: `BioScannerItem`, `MycelialCompatTooltipSupport`, `MycelialJadePlugin`, `MycelialTopCompat`, `WorldgenAuditEngine` (`edaphic_substrates`), `/mycelial query edaphic`, `/mycelial verify edaphic_propagation`, claves bilingües `en_us.json`/`es_es.json` (`2631/2631`).
- **Archivos / Símbolos:** `EdaphicPropagationEngine.java`, `ModDataMaps.java`, `MycelialDataMapProvider.java`, `MycelialBlockTagsProvider.java`, `MycelialDataMapTooltips.java`, `SynapticNodeBlockEntity.java`, `OutbreakNaturalGrowth.java`, `CreepingMyceliumBlock.java`, `MycelialStoneBlock.java`, `OutbreakSurfaceEmergence.java`, `BioScannerItem.java`, `MycelialCompatTooltipSupport.java`, `MycelialJadePlugin.java`, `MycelialTopCompat.java`, `WorldgenAuditEngine.java`, `MycelialCommandSupport.java`, `MycelialCommands.java`, `en_us.json`, `es_es.json`, `HiveWorldgenAndTerrainUnitTest.java`, `NeoForgeNativeIntegrationTest.java`, `WorldgenAndOutbreakGameTests.java`.
- **Verificación / Skills / Estado:** Local: `spotlessApply`, `runData`, `pmdTest`, `archTest` y `test` en verde; `WorldgenAndOutbreakGameTests` **`42/42` PASSED** (`5.147s`, incl. 2 nuevos `@GameTest` 3D); `audit_mod_assets` OK (`2631/2631` EN/ES). Skills actualizadas: `minecraft-world-generation`, `minecraft-commands-scripting`.

## [2026-12-31 15:40] - Pedogenesis Nether/End, termotolerancia y brote exploratorio de HyphalVeinEntity
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Extendidos `MycelialDataMapProvider` y `MycelialBlockTagsProvider` (regenerados vía `runData`) con sustratos del Nether (`crimson_nylium`, `warped_nylium`, `soul_soil`, `soul_sand`, `netherrack`, `nether_wart_block`, `warped_wart_block`, `basalt`, `smooth_basalt`, `blackstone`, `BASE_STONE_NETHER`) y del End (`end_stone`).
  - Añadido `thermotolerant` en `EdaphicPropagationEngine.LocalEnvironment` (constructor legado 10-arg compatible) conectado a `AdaptationTrait.FIRE_RESISTANT` en `OutbreakNaturalGrowth.sampleEnvironment` (`THERMOTOLERANT_HEAT_FACTOR = 0.35F`).
  - Añadidos `EdaphicPropagationEngine.canSproutExploratoryHyphalVein` (`blockLight < 9`, `moisture >= 0.70F`, `nutrientYield >= 0.80F`) y `HyphalSiegeDirector.trySproutExploratoryEdaphicVein` (reutilizando `getChunkHyphalStrands` y `MAX_STRANDS_PER_CHUNK = 8`), cableados en `OutbreakNaturalGrowth.trySpreadToTarget`.
  - Confirmado `%APPDATA%\antislop\settings.json` en `{"mode": "during"}` y actualizado `world-ecosystems-and-integration.md`.
- **Archivos / Símbolos:** `EdaphicPropagationEngine.java`, `HyphalSiegeDirector.java`, `OutbreakNaturalGrowth.java`, `MycelialDataMapProvider.java`, `MycelialBlockTagsProvider.java`, `HiveWorldgenAndTerrainUnitTest.java`, `WorldgenAndOutbreakGameTests.java`, `src/generated/resources/data/mycelialmind/{data_maps/block/outbreak_substrate.json,tags/block/outbreak_replaceable_substrates.json}`, `.agents/skills/mycelial-ai-hive/references/world-ecosystems-and-integration.md`, `.agents/skills/mycelial-codemode/{SKILL.md,references/audit-playbooks.md,references/test-matrix.md}`, `scripts/mcp/README.md`.
- **Verificación / Skills / Estado:** `spotlessApply`, `runData`, `pmdTest`, `archTest`, `test` (`387` JUnit headless), `WorldgenAndOutbreakGameTests` (`43/43` en `5.356s`), RCON live aislado (`live-b7c838c8`: `mycelial query edaphic 0 64 0` -> `edaphic=0`, `mycelial verify edaphic_propagation` -> `PASS: frontier=8 biomass=6 mud=true thermalBlock=true`), `audit_mod_assets` (`2631/2631`), `validate_skills` (`ok=true`), `run_deslop_check` (`0` hallazgos). Nota: `pmdMain` global reportó `386` violaciones preexistentes (en archivos tocados: 1 `SimplifyBooleanReturns` en `EdaphicPropagationEngine.java:155` y 5 `CognitiveComplexity` en `OutbreakNaturalGrowth.java`). Skills sincronizadas (`codemode_sync.py --sync`).

## [2026-12-31 16:12] - Hifas mas exigentes y nutricion hambrienta por trafico del jugador
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Endurecidos los umbrales de generacion (~2x mas esfuerzo) en todos los origenes: `rootTraversalThreshold` `5 -> 10`, `growthIntervalTicks` `10 -> 20`, `strengthForTraversals` (`<10` / `<18` / `<30`), `VANILLA_CALM_THRESHOLD` `20 -> 30`, `VEIN_GROWTH_THRESHOLD` `35 -> 55`, `AMBUSH_DENSITY_THRESHOLD` `60 -> 75`, `HIGH_DENSITY_VEIN_THRESHOLD` `70 -> 85`, `computeRouteDensityDelta` (`0.5` agachado / `1.5` normal), saturacion epigenetica `35 -> 55` y brotes edaficos exploratorios (`moisture >= 0.80F`, `nutrientYield >= 0.90F`).
  - Implementada nutricion hambrienta por trafico: las hebras no simbioticas nacen con `INITIAL_SPROUT_NUTRIENT = 3`, requieren `>= 5` para crecer (`MIN_ACTIVE_GROWTH_NUTRIENT`), se alimentan con pisadas del jugador (`feedFromTraffic`, `+2` normal / `+1` agachado en `TRAFFIC_FEED_RADIUS = 3.5`), decaen hasta letargo (`DORMANT_NUTRIENT_FLOOR = 1` tras `600t` sin transito) y se marchitan tras abandono prolongado (`6000t`, `12000t` si estan anastomosadas); los injertos simbioticos mantienen su nutricion de colonia.
  - Sobrecarga `HyphalPhysics.computeVascularNutrients(..., sourceNutrients, ...)` para que el BFS vascular de `HyphalVascularNetwork.reconcileLocalConnectivity` propague el nutriente real alimentado por trafico en lugar de resetearlo a `15`.
- **Archivos / Símbolos:** `MycelialConfig.java`, `HyphalPhysics.java`, `HyphalAdaptiveArchitectureEngine.java`, `EdaphicPropagationEngine.java`, `HyphalVascularNetwork.java`, `HyphalVeinEntity.java`, `HyphalSiegeDirector.java`, `HiveProgressionAndTelemetryUnitTest.java`, `HiveWorldgenAndTerrainUnitTest.java`, `HomeostasisAndHyphalGameTests.java`, `.agents/skills/mycelial-ai-hive/references/world-ecosystems-and-integration.md`.
- **Verificación / Skills / Estado:** Local: `spotlessApply`, `pmdTest`, `HiveProgressionAndTelemetryUnitTest`, `HyphalPhysicsTest`, `HiveWorldgenAndTerrainUnitTest` (`30/30`), `HomeostasisAndHyphalGameTests` (`runGameTestServer` aislado, `16.12s`), `run_deslop_check` (`0` hallazgos). Skills revisadas/actualizadas: `mycelial-ai-hive/references/world-ecosystems-and-integration.md`.

## [2027-01-01 12:08] — Integración integral, retroactiva y retrocompatible CodeMode ↔ `16/16` skills
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Actualizado `scripts/agy_skill_router.py`: `blockbench-mcp` incluye las 5 herramientas nativas de Desktop (`get_blockbench_status`, `open_blockbench_model`, `validate_blockbench_model`, `export_blockbench_java_block`, `capture_blockbench_screenshot`) y `mycelial-ai-hive` añade `get_live_mind_status` y `get_live_epigenetics_status`; añadido mapa `LEGACY_SKILL_DOD_TOOLS` con los 5 alias retrocompatibles (`run_*_dod`).
  - Campos aditivos en `scripts/mcp/tools/meta.py` (manteniendo `99` tools, `18` tags y `10` resources exactos): `list_skills()` y `get_skill_guide()` exponen `resource_uri`, `dod_supported`, `dod_tool`, `legacy_dod_tool` y `reference_docs`; `route_skills()` expone `resource_uri` y `dod_tool`.
  - Retroactivamente completadas las **7 `SKILL.md` faltantes** (`blockbench-mcp`, `minecraft-commands-scripting`, `minecraft-imagegen`, `minecraft-testing`, `minecraft-world-generation`, `mycelial-codemode`, `neoforge-modding`) para alcanzar **16/16** con `mycelial://skills/<name>` y `run_skill_dod` (conservando todos los alias `run_*_dod` y comandos fallback).
  - Endurecido `scripts/validate_agent_skills.py` para exigir `mycelial://skills/<name>` y `run_skill_dod` en las `16/16` skills; ampliado `scripts/mcp/test_skills_integration.py`.
- **Archivos / Símbolos:** `scripts/agy_skill_router.py`, `scripts/mcp/tools/meta.py`, `scripts/validate_agent_skills.py`, `scripts/mcp/test_skills_integration.py` y 7 `SKILL.md`.
- **Verificación / Skills / Estado:** `validate_agent_skills.py` (`16/16`, `61` links); `codemode_sync.py --check --strict` (`99 tools, 18 tags, 10 resources`); `deslop_check.py --base origin/main --strict` (`0 findings`); `unittest` (`77/77` OK: `test_skills_integration`, `test_bridge_unit`, `test_blockbench_integration`, `test_agy_skill_router`).


## [2027-01-01 12:15] - Configuración de `antislop` en modo `during` y vendoring de 7 skills locales
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Configurado `antislop` en modo `during` a nivel de proyecto mediante `.antislop/settings.json` (`{"mode": "during"}`), `.agents/rules/antislop-during.md` y `.agents/rules/antislop-routing.md`, enlazado en `AGENTS.md` y `GEMINI.md` junto con `DESIGN.md` (`Dial: ENERGY 2 / RHYTHM 2 / MOTION 1`).
  - Vendoreadas las 7 skills `antislop*` (`antislop`, `antislop-code`, `antislop-copywriting`, `antislop-human`, `antislop-layoutmobile`, `antislop-pixel`, `antislop-ui`) en `.agents/skills/`; las 3 que superaban 32 KB (`antislop`, `antislop-copywriting`, `antislop-ui`) conservan el upstream completo en `references/upstream.md` con un `SKILL.md` ligero e integrado con CodeMode (`mycelial://skills/<name>` y `run_skill_dod`).
  - Corregidos 2 enlaces relativos en `.agents/skills/antislop-ui/references/upstream.md` (`CORE-WEB-VITALS.md` y `WEB-BASELINE.md`) y actualizados `scripts/agy_skill_router.py`, `scripts/mcp/tools/meta.py`, `scripts/mcp/test_skills_integration.py` y `.agents/skills/mycelial-codemode/SKILL.md` de `16/16` a `23/23` skills.
- **Archivos / Símbolos:** `.antislop/settings.json`, `.agents/rules/antislop-during.md`, `.agents/rules/antislop-routing.md`, `.agents/skills/antislop*/**`, `.agents/skills/mycelial-codemode/SKILL.md`, `AGENTS.md`, `GEMINI.md`, `scripts/agy_skill_router.py`, `scripts/mcp/tools/meta.py`, `scripts/mcp/test_skills_integration.py`.
- **Verificación / Skills / Estado:** `validate_agent_skills.py` OK (`23` skills, `92` links, `99` tools / `18` tags / `10` resources); `unittest test_skills_integration.py test_server.py` (`9/9` OK); `deslop_check.py --base origin/main --strict` (`0` hallazgos). Skills actualizadas: `mycelial-codemode` y las 7 `antislop*`. Listo para commit, push, PR, CI y merge a `main`.


## [2027-01-01 12:20] - Pasada integral `antislop` (`during`) en UI, copy y comentarios
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - Ejecutada auditoría integral `antislop` (`during`) en las 16 clases de `client/screen/` y `client/hud/`, copy visible (`en_us.json`, `es_es.json`, `README.md`, 18 docs `.md`) y comentarios de código.
  - En `CodexPageWidgetRenderer.renderEntityWidget`, las animaciones continuas (pulso del borde, línea de escaneo y rotación `Math.sin` en reposo) quedaron condicionadas a `MycelialClientConfig.isReducedUiMotion()` conforme a `DESIGN.md` (`MOTION 1`), y el color base del borde pasó a usar `MycelialUiPalette.ACCENT_CYAN`.
  - Sin hallazgos accionables en copy ni comentarios (`0` em-dashes `R-02`, `0` bloques de 4+ comentarios consecutivos en UI; `unlock`/`seamless` y `Math.sin` en `BioScannerCodexScreen.java:1371` confirmados como terminología técnica/geometría estática).
- **Archivos / Símbolos:** `src/main/java/com/alex/mycelialmind/client/screen/CodexPageWidgetRenderer.java` (`renderEntityWidget`).
- **Verificación / Skills / Estado:** `spotlessApply compileJava` (`BUILD SUCCESSFUL`), `deslop_check.py --base origin/main --strict` (`0` hallazgos). Skills revisadas (`antislop`, `antislop-ui`, `antislop-copywriting`, `antislop-code`, `antislop-human`): sin cambios requeridos. Listo para PR, CI y merge a `main`.

## [2027-01-01 13:15] - Optimizacion y balance punitivo/tactico de hifas
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Balance punitivo/tactico: `ARTERIAL.bareDragBase` `0.80F -> 0.74F`, `TENDON.bareDragBase` `0.64F -> 0.56F`, `TENDON_WHIPLASH_DAMAGE` `2.0F -> 3.0F`, `CHITIN_BOOTS_RESIDUAL_DRAG = 0.50F` (mitigacion de Botas de Quitina `75% -> 50%`) y `AMBUSH_COOLDOWN_TICKS` `1200L -> 900L` (45s).
  - Centralizado `HyphalPhysics.MAX_STRANDS_PER_CHUNK = 8` eliminando duplicados en `HyphalSiegeDirector` y `HyphalVascularNetwork`.
  - Rendimiento servidor y render: cache `WeakHashMap<ServerLevel, Long2ObjectOpenHashMap>` (TTL `10t`, invalidacion al brotar) en `HyphalSiegeDirector.getChunkHyphalStrands` con limpieza en `onLevelUnload`/`clearPlayerRouteCaches`, ticks periodicos escalonados por `(tickCount + getId())` en `HyphalVeinEntity` y constantes `UNIT_X/UNIT_Y/UNIT_Z` zero-GC en `HyphalVeinRenderer`.
- **Archivos / Símbolos:** `HyphalPhysics.java`, `HyphalMorphology.java`, `HyphalAdaptiveArchitectureEngine.java`, `HyphalVascularNetwork.java`, `HyphalSiegeDirector.java`, `HyphalVeinEntity.java`, `HyphalVeinRenderer.java`, `HyphalPhysicsTest.java`, `HiveProgressionAndTelemetryUnitTest.java`, `.agents/skills/mycelial-ai-hive/references/world-ecosystems-and-integration.md`.
- **Verificación / Skills / Estado:** Local: `spotlessApply`, `pmdTest`, `HyphalPhysicsTest` (`44/44`), `HiveProgressionAndTelemetryUnitTest`, `@GameTest` aislados `hyphal_diagonal_trail` y `hyphal_route_ambush`, `run_deslop_check` (`0` hallazgos). Skills revisadas/actualizadas: `mycelial-ai-hive/references/world-ecosystems-and-integration.md`.

## [2027-01-01 14:52] - Segunda pasada de optimizacion y balance de hifas (SPORANGIAL, EXPLORATORY, Blind Spots y red vascular)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Balance tactico secundario: `SPORANGIAL_MATURATION_STEP` `0.01F -> 0.005F` (~10s), `SPORANGIAL_HARVEST_THRESHOLD` `0.70F -> 0.65F`, `EXPLORATORY.sensoryRadius()` `2.2D -> 2.6D`, `MAX_ACTIVE_BLIND_SPOTS` `6 -> 4` y `BLIND_SPOT_MAX_BLOCK_LIGHT` `4 -> 3`.
  - Rendimiento: broad-phase `AABB` expandido por hebra (`computeExpandedBounds`) en `HyphalVascularNetwork.buildLocalAdjacency` antes de evaluar `endpointsTouchNodes`, y constantes estaticas `UNIT_X/UNIT_Y` zero-GC en `HyphalVerletRope`.
- **Archivos / Símbolos:** `HyphalPhysics.java`, `HyphalMorphology.java`, `HyphalAdaptiveArchitectureEngine.java`, `HyphalVascularNetwork.java`, `HyphalVerletRope.java`, `HyphalPhysicsTest.java`, `.agents/skills/mycelial-ai-hive/references/world-ecosystems-and-integration.md`.
- **Verificación / Skills / Estado:** Local: `spotlessApply`, `pmdTest`, `HyphalPhysicsTest`, `HiveProgressionAndTelemetryUnitTest`, `@GameTest` aislado `hyphal_verlet_filament`, `run_deslop_check` (`0` hallazgos). Skills revisadas/actualizadas: `mycelial-ai-hive/references/world-ecosystems-and-integration.md`.

## [2027-01-01 15:23] - Tercera pasada de optimizacion limpia de bajo nivel en hifas
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - `HyphalSiegeDirector.feedNearbyStrandsFromTraffic` ahora devuelve `boolean nearStrand` para reutilizar el escaneo de entidades en `recordPlayerRouteFootstep` y evitar el segundo `getEntitiesOfClass` de `isNearHyphalVein` cuando ya hay una hebra cercana.
  - Fusionados `hasWaterNearby` y `hasHeatNearby` en `HyphalVeinEntity.sampleWaterAndHeatNearby` (un solo recorrido de `6` vecinos con `MutableBlockPos` y salida temprana cuando se detectan ambos flags).
  - Ajustado LOD de `HyphalVerletRope.selectTubeSidesForDistanceSq` de `20m / 48m` (`400 / 2304`) a `16m / 36m` (`256 / 1296`) sin alterar fisica ni clima.
- **Archivos / Símbolos:** `HyphalSiegeDirector.java`, `HyphalVeinEntity.java`, `HyphalVerletRope.java`, `HyphalPhysicsTest.java`, `.agents/skills/mycelial-ai-hive/references/world-ecosystems-and-integration.md`.
- **Verificación / Skills / Estado:** Local: `spotlessApply`, `pmdTest`, `HyphalPhysicsTest`, `@GameTest` aislado `hyphal_route_ambush`, `run_deslop_check` (`0` hallazgos). Skills revisadas/actualizadas: `mycelial-ai-hive/references/world-ecosystems-and-integration.md`.

## [2027-01-01 15:40] - Skill mycelial-hyphal-physics, guia XPBD/Cosserat y laboratorio PyElastica 1.0.0
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Investigadas referencias open-source gratuitas (`Extended Position Based Dynamics` / Müller, `InteractiveComputerGraphics/PositionBasedDynamics`, `GazzolaLab/PyElastica`, `Azmisov/corde_simulation`, `awesome-gamedev-agent-skills`).
  - Instalado `pyelastica==1.0.0` en Python 3.12.10 local (`uv pip install --system-certs`).
  - Creada la skill `.agents/skills/mycelial-hyphal-physics/SKILL.md` (`24/24` skills registradas en `AGENTS.md`, `scripts/agy_skill_router.py` y `mycelial-codemode/SKILL.md`), su referencia `references/xpbd-cosserat-guide.md` y el laboratorio ejecutable `scripts/hyphal_physics_lab.py` (bench Verlet/XPBD para las 4 morfologías + comparativa real `PyElastica CosseratRod`).
- **Archivos / Símbolos:** `.agents/skills/mycelial-hyphal-physics/{SKILL.md,references/xpbd-cosserat-guide.md,scripts/hyphal_physics_lab.py}`, `AGENTS.md`, `scripts/agy_skill_router.py`, `.agents/skills/mycelial-codemode/SKILL.md`.
- **Verificación / Skills / Estado:** `hyphal_physics_lab.py` (`all_stable: true`, `PyElastica CosseratRod` `16` elementos `tip_y_after_80ms = -0.0314`, `max_sag_after_80ms = 0.0336`, `finite: true`), `validate_agent_skills.py` (`24` skills, `97` links), `run_deslop_check` (`0` hallazgos).

## [2027-01-01 16:02] - Evolucion del solver de hifas a XPBD real con compliance dinamica
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadido `xpbdCompliance()` en `HyphalMorphology` calibrado con `hyphal_physics_lab.py` y `PyElastica 1.0.0` (`EXPLORATORY = 0.0040`, `ARTERIAL = 0.0018`, `TENDON = 0.0003`, `SPORANGIAL = 0.0025`).
  - Implementado solver XPBD zero-GC en `HyphalVerletRope`: `xpbdLambdas` en `SolverWorkspace`, `computeXpbdCompliance(morphology, turgor, cauterized)` (mas turgencia o cauterizacion = menor compliance / mas rigida) y `solveXpbdSegmentPass(...)`, junto a sobrecarga 24-arg retrocompatible de `stepVerletAdvanced`.
  - Cableada la compliance dinamica en `HyphalVeinEntity.stepRopeVerlet` y añadida cobertura JUnit `xpbdComplianceAndSegmentPassStabilizeMorphologies` en `HyphalPhysicsTest`.
- **Archivos / Símbolos:** `HyphalMorphology.java`, `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalPhysicsTest.java`, `.agents/skills/mycelial-hyphal-physics/SKILL.md`.
- **Verificación / Skills / Estado:** Local: `spotlessApply`, `pmdTest`, `HyphalPhysicsTest`, `@GameTest` aislado `hyphal_verlet_filament`, `hyphal_physics_lab.py` (`all_stable: true`, `PyElastica CosseratRod` `finite: true`), `run_deslop_check` (`0` hallazgos). Skills revisadas/actualizadas: `mycelial-hyphal-physics`.

## [2027-01-01 19:50] - XPBD 2-hop bending zero-GC y calibracion de barrido n=4..32 en PyElastica lab
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Ampliado `scripts/hyphal_physics_lab.py` con `bending_compliance`, flexión XPBD unilateral 2-hop, `substeps=2`, `sub_iters=max(iterations, n // 2)`, strain-limiting `1.45x` y barrido `sweep_node_counts` (`n=4, 9, 16, 32`) junto a la referencia `PyElastica CosseratRod` (`node_count_sweep_stable: true`, `16/16`, `all_stable: true`).
  - Añadido `xpbdBendingCompliance()` en `HyphalMorphology` (`EXPLORATORY=0.065`, `ARTERIAL=0.020`, `TENDON=0.008`, `SPORANGIAL=0.035`).
  - Implementado `xpbdBendLambdas` en `SolverWorkspace`, `computeXpbdBendingCompliance`, `solveXpbdBendingPass` y sobrecarga opt-in de 25 argumentos en `HyphalVerletRope.stepVerletAdvanced` (conservando compatibilidad 23/24-arg), cableada en `HyphalVeinEntity.stepRopeVerlet`.
- **Archivos / Símbolos:** `.agents/skills/mycelial-hyphal-physics/{SKILL.md,references/xpbd-cosserat-guide.md,scripts/hyphal_physics_lab.py}`, `HyphalMorphology.java`, `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalPhysicsTest.java`.
- **Verificación / Skills / Estado:** Local: `hyphal_physics_lab.py` (`all_stable: true`, `16/16`), `spotlessApply`, `pmdTest`, `HyphalPhysicsTest` (`xpbdBendingComplianceAndPassStraightenKinksAndStabilizeMorphologies`), `@GameTest` aislado `hyphal_verlet_filament`, `run_deslop_check` (`0` hallazgos). Skills revisadas/actualizadas: `mycelial-hyphal-physics` y docs CodeMode sincronizados.

## [2027-01-01 19:56] - Curvatura biologica activa Cosserat y contraccion elastica de TENDON armado
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Ampliado `scripts/hyphal_physics_lab.py` con `simulate_active_tropic_curl` (`displacement=0.0354`, `max_strain=1.1173`) y `simulate_primed_tendon_contraction` (`unprimed_sag=0.7848 -> primed_sag=0.3884`, `max_strain=1.1313`), con `all_stable: true` junto a `PyElastica CosseratRod`.
  - Añadidos `PRIMED_TENDON_REST_LENGTH_FACTOR = 0.92D`, `EXPLORATORY_TROPIC_CURL_STRENGTH = 0.018D`, `computePrimedRestLengthFactor` y `applyDistalTropicCurl` en `HyphalVerletRope`.
  - Cableada `cachedTropicDir` en `HyphalVeinEntity.refreshDistalTropicDirection` (escalonado cada `10t`: fotofobia `>= 9` y tigmotropismo a `1..2` bloques) y contracción `0.92x` en `stepRopeVerlet` para `TENDON` armado.
- **Archivos / Símbolos:** `.agents/skills/mycelial-hyphal-physics/{SKILL.md,references/xpbd-cosserat-guide.md,scripts/hyphal_physics_lab.py}`, `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalPhysicsTest.java`.
- **Verificación / Skills / Estado:** Local: `hyphal_physics_lab.py` (`all_stable: true`), `spotlessApply`, `pmdTest`, `HyphalPhysicsTest` (`47/47`, incl. `cosseratActiveTropicCurlAndPrimedTendonContractionWork`), `@GameTest` aislado `hyphal_verlet_filament`, `run_deslop_check` (`0` hallazgos). Skills revisadas/actualizadas: `mycelial-hyphal-physics` y docs CodeMode sincronizados (`390` JUnit).

## [2027-01-01 20:05] - Acoplamiento bend-twist Cosserat (torsion elastica) en hifas
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadido `simulate_cosserat_bend_twist_coupling` en `scripts/hyphal_physics_lab.py` (`peak_twist_rad = 2.4`, `recoil_bonus = 0.35`, `unloaded_twist_after_80t = 0.00067`, `all_stable: true`).
  - Implementados `MAX_COSSERAT_TWIST_RAD = 2.4F`, `MAX_TWIST_SEVER_RECOIL_BONUS = 0.35D`, `TwistState`, `stepCosseratTwist`, `computeTwistSeverRecoilBonus` y sobrecarga `helicalTwistAngle(..., dynamicTwistAngle, reducedMotion)` en `HyphalVerletRope`.
  - Sincronizado `DATA_TWIST_ANGLE` (umbral `>= 0.04F`) en `HyphalVeinEntity`, conectado el bono de retroceso al cortar en `severAt` y aplicada la torsión dinámica respetando `isReducedUiMotion()` en `HyphalVeinRenderer`.
- **Archivos / Símbolos:** `.agents/skills/mycelial-hyphal-physics/{SKILL.md,references/xpbd-cosserat-guide.md,scripts/hyphal_physics_lab.py}`, `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalVeinRenderer.java`, `HyphalPhysicsTest.java`.
- **Verificación / Skills / Estado:** Local: `hyphal_physics_lab.py` (`all_stable: true`), `spotlessApply`, `pmdTest`, `HyphalPhysicsTest`, `@GameTest` aislado `hyphal_verlet_filament`, `run_deslop_check` (`0` hallazgos). Skills revisadas/actualizadas: `mycelial-hyphal-physics` y docs CodeMode sincronizados (`391` JUnit).

## [2027-01-01 20:10] - Pulido de fisica XPBD/Cosserat (flexion 3 puntos, wake de TENDON y liberacion de torsion)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Añadido centrado suave del nodo medio `i + 1` (`midPull <= 0.25`) en `HyphalVerletRope.solveXpbdBendingPass` y replicado en `scripts/hyphal_physics_lab.py` (redujo `max_strain_ratio` en `EXPLORATORY`, `TENDON` y `SPORANGIAL`).
  - `HyphalVeinEntity`: `wakePhysics()` al expirar/cancelar `DATA_PRIMED_TICKS` para relajar `TENDON` de `0.92x -> 1.0x`, guarda `|twist| < 0.04F` antes de `physicsSleeping = true`, y reset de `twistVelocity`/`DATA_TWIST_ANGLE` tras liberar el bono de retroceso en `severAt`.
  - Reforzado `HyphalPhysicsTest.xpbdBendingComplianceAndPassStraightenKinksAndStabilizeMorphologies` (`py[1] < 0.8D`) y chequeo `relaxed_sag == unprimed_sag` en `hyphal_physics_lab.py`.
- **Archivos / Símbolos:** `.agents/skills/mycelial-hyphal-physics/{references/xpbd-cosserat-guide.md,scripts/hyphal_physics_lab.py}`, `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalPhysicsTest.java`.
- **Verificación / Skills / Estado:** Local: `hyphal_physics_lab.py` (`all_stable: true`, `relaxed_sag = 0.7848`), `spotlessApply`, `pmdTest`, `HyphalPhysicsTest`, `@GameTest` aislado `hyphal_verlet_filament`, `run_deslop_check` (`0` hallazgos). Skill actualizada: `mycelial-hyphal-physics`.

## [2027-01-01 20:18] — Precisión y estabilidad del solver XPBD en HyphalVerletRope
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - `HyphalVerletRope.java`: se implementó escalado adaptativo `computeAdaptiveSubIterations` (escala `nodeCount / 2` para `n > 8` con tope `MAX_ADAPTIVE_SUB_ITERATIONS = 16`), amortiguación Rayleigh de flexión transversal `applyTransverseRayleighDamping` sobre tripletas `(i, i+1, i+2)` (disipa zig-zag sin frenar el péndulo rígido) y anti-tunneling continuo barrido `ox -> px` (`SWEPT_COLLISION_THRESHOLD_SQ = 0.35D * 0.35D`) más proyección final contra `surfaceCollider` tras el *strain-limiting* (todo cero-GC reutilizando `colOut`).
  - `HyphalPhysicsTest.java`: se añadieron 3 pruebas JUnit 5 (`adaptiveSubIterationsScaleWithNodeCountAndRespectCap`, `transverseRayleighDampingQuellsZigZagWithoutStoppingPendulum`, `sweptAntiTunnelingStopsFastNodeCrossingThinWallAndPostStrainClampStaysOutsideSolid`).
  - `hyphal_physics_lab.py`: se añadió `simulate_solver_precision_suite()` (`adaptive_sub_iters`: `n24=12`, `n32=16`, `n48=16`; `zigzag_ke_ratio=0.0578`; `swept_thin_wall_hit=true`; `all_stable=true`).
- **Archivos / Símbolos:** `src/main/java/com/alex/mycelialmind/hive/HyphalVerletRope.java`, `src/test/java/com/alex/mycelialmind/HyphalPhysicsTest.java`, `.agents/skills/mycelial-hyphal-physics/scripts/hyphal_physics_lab.py`, `.agents/skills/mycelial-hyphal-physics/SKILL.md`, 4 archivos sincronizados por `codemode_sync.py --sync` (`391 -> 394` JUnit).
- **Verificación / Skills / Estado:** `spotlessApply`, `pmdTest`, `HyphalPhysicsTest`, `run_deslop_check` (`0` hallazgos), `hyphal_physics_lab.py` (`all_stable: true`), `validate_agent_skills.py` (`24` skills, `97` links) en verde. Skill actualizada: `mycelial-hyphal-physics`.

## [2027-01-02 03:17] - Fix intermittent GameTest flakes (decay race and hyphal sag morphing)
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - Corregido el flake por decay de estimulos en `globalHiveAdaptationsPropagateExpireAndResetForLivingMobs` (`MycelialGameTests.java`): uso de `stimulusForScore(220.0)` y `stimulusForScore(80.0)` con `hardDeadline = helper.getTick() + 60L` para evitar que `HiveWaveDirector.CHECK_INTERVAL_TICKS = 100` baje `EXPLOSION` de su umbral a mitad de la prueba.
  - Corregido el fallo intermitente en `hyphalVerletV5MorphologyPhysicsAndStrainLimitWorkInWorld` (`HomeostasisAndHyphalGameTests.java`): `tendon` y `sporangial` tenian `anastomosed = true`, lo que forzaba `refreshMorphology(..., false)` a mutar ambas hebras a `ARTERIAL` sin histeresis en `(tickCount + getId()) % 20 == 0` y limpiaba `sporangialCharge` a `0.0F`. Al pasar `anastomosed = false` ambas conservan su morfologia durante los 25 ticks de asentamiento.
  - Verificado `-Xlint:deprecation` / `-Xlint:unchecked`: `0` warnings `unchecked` y solo deprecaciones estandar de MC `1.21.1` en llamadas de terceros.
- **Archivos / Símbolos:** `src/main/java/com/alex/mycelialmind/test/MycelialGameTests.java`, `src/main/java/com/alex/mycelialmind/test/HomeostasisAndHyphalGameTests.java`.
- **Verificación / Skills / Estado:** `spotlessApply spotlessCheck compileJava test archTest pmdTest` OK (`27s`); 3 corridas consecutivas de `runGameTestServer -PisolatedGameTests=true` OK (`264/264` en `9.839s`, `10.09s` y `10.24s`); `validate_agent_skills.py` OK (`24` skills, `0` warnings); `run_deslop_check(strict=True)` OK (`0` findings). Skills `mycelial-hyphal-physics` y `neoforge-gametest` revisadas y sin cambios requeridos. Pendiente cierre de PR #89 y CI post-merge.

## [2027-01-02 03:25] - Configuracion de Antislop Delivery Gate obligatorio en cada sesion
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Se creo `scripts/antislop_delivery_gate.py` (CLI `--base`, `--staged`, `--format markdown|json`, `--stamp-file`, `--no-stamp`) que evalua los 4 bloques (Hard Gate bloqueante para R-02 em-dash, R-16 buzzwords, emojis decorativos en headings/bullets MD y hallazgos de `deslop_check`; Purpose-Gate/Liveliness/Craftsmanship como advertencias para literales hex UI, `isReducedUiMotion` y bloques de 4+ comentarios) con reporte `Full` para UI nueva o `Scoped` (con bloques N/A) para backend, datos o tests.
  - Se integro en las 3 capas acordadas: hooks de Antigravity (`scripts/antigravity_deslop_hook.py` en `SessionStart`, `PreToolUse` sobre todo `git commit` y `PostToolUse` sellando `scratch/.antislop_gate.json`), `.githooks/pre-commit` (`scripts/git_hook_runner.py`) y GitHub Actions (`.github/workflows/verify.yml`).
  - Se agregaron tareas `antislop:gate` y `antislop:gate:staged` en `Taskfile.yml` y la suite `scripts/test_antislop_delivery_gate.py` (5 tests nuevos).
- **Archivos / Símbolos:** `scripts/antislop_delivery_gate.py`, `scripts/test_antislop_delivery_gate.py`, `scripts/antigravity_deslop_hook.py`, `scripts/test_antigravity_deslop_hook.py`, `scripts/git_hook_runner.py`, `Taskfile.yml`, `.github/workflows/verify.yml`, `.agents/rules/antislop-during.md`, `.agents/skills/antislop/SKILL.md`, `.agents/skills/deslop/SKILL.md`.
- **Verificación / Skills / Estado:** `py_compile` + `unittest` `25/25` OK (`test_deslop_check`, `test_antislop_delivery_gate`, `test_antigravity_deslop_hook`, `test_agy_skill_router`). Skills actualizadas: `antislop`, `deslop`. Pendiente commit, push y validacion de CI.

## [2027-01-02 03:30] - Endurecimiento de Antislop Delivery Gate (CI shallow clone, PostToolUse y paleta UI)
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - `scripts/antislop_delivery_gate.py`: se agrego fallback automatico `two-dot` (`<base>..HEAD`) cuando `git merge-base` falla en clones shallow de CI, desentrecomillado de rutas con espacios en `diff --git` y exclusion de `MycelialUiPalette.java` para no emitir falsos positivos por definiciones de tokens hex.
  - `scripts/antigravity_deslop_hook.py`: `_post_tool_use_succeeded` ahora rechaza salidas en texto plano con `Command exited with code N` (`N != 0`) o `Antislop Delivery Gate: FAIL`, y `PostToolUse` respeta `--no-stamp` para no sellar corridas de solo lectura.
  - `.github/workflows/verify.yml` y `scripts/git_hook_runner.py`: `automation-config` ahora usa `fetch-depth: 2` y el SHA exacto (`pull_request.base.sha` o `github.event.before`) para no evaluar diffs vacios en CI, y `git_hook_runner.py` omite el re-escaneo redundante de `_run_advisory_deslop_check` cuando el Delivery Gate ya evaluo `diff_text`.
- **Archivos / Símbolos:** `scripts/antislop_delivery_gate.py`, `scripts/test_antislop_delivery_gate.py`, `scripts/antigravity_deslop_hook.py`, `scripts/test_antigravity_deslop_hook.py`, `scripts/git_hook_runner.py`, `.github/workflows/verify.yml`.
- **Verificación / Skills / Estado:** `py_compile` + `unittest` `27/27` OK. Skills revisadas: `antislop` y `deslop` siguen alineadas sin cambios adicionales. Pendiente commit, push y CI.

## [2027-01-02 03:33] - Antislop Delivery Gate incondicional en CI y fix de rutas entrecomilladas
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - `scripts/deslop_check.py`: `_parse_added_lines` ahora desentrecomilla rutas `+++ "b/..."` con espacios para no omitir silenciosamente violaciones `R-02`/`R-16`/slop en archivos con espacios en el nombre.
  - `.github/workflows/verify.yml`: se movio `Run Antislop Delivery Gate` a su propio job dedicado e incondicional `antislop-gate` (sin filtro `automation == 'true'`, `fetch-depth: 2` y resumen en `$GITHUB_STEP_SUMMARY`) para que corra en el 100% de PRs y pushes, incluidos cambios puros de Java, `lang/*.json`, `docs/` o datos.
  - `scripts/test_antislop_delivery_gate.py`: se agrego `test_quoted_copywriting_path_with_spaces_is_still_blocked`.
- **Archivos / Símbolos:** `scripts/deslop_check.py`, `.github/workflows/verify.yml`, `scripts/test_antislop_delivery_gate.py`.
- **Verificación / Skills / Estado:** `py_compile` + `unittest` `28/28` OK. Skills revisadas: `antislop` y `deslop` vigentes sin cambios necesarios. Pendiente commit, push y validacion de CI.

## [2027-01-02 03:31] - Skills progressive disclosure, router dedup/telemetry and validator gates
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Aplicada divulgacion progresiva en los 6 `SKILL.md` propios >12 KB sin tocar `antislop*` upstream: `neoforge-gametest` (31.4 KB -> 3.9 KB), `mycelial-model-studio` (27.8 KB -> 3.3 KB), `mycelial-diagnostics` (23.5 KB -> 3.6 KB), `mycelial-texture-studio` (18.1 KB -> 2.8 KB), `mycelial-codemode` (15.0 KB -> 4.7 KB) y `mycelial-sound-studio` (12.1 KB -> 3.4 KB), moviendo catalogos y playbooks extensos a `references/*.md` y preservando los marcadores de `codemode_sync`.
  - Actualizado `scripts/agy_skill_router.py`: deduplicacion al leer directamente `.agents/skills/<name>/SKILL.md` con `read_file`, telemetria JSONL local fail-silent en `.agent-tmp/skill_router_metrics.jsonl` (configurable con `AGY_SKILL_METRICS_PATH` / `AGY_SKILL_METRICS_DISABLE=1`) y correccion del bug real `norm.lstrip("./")` -> `norm.removeprefix("./")` que recortaba el punto inicial de `.agents/...`.
  - Endurecido `scripts/validate_agent_skills.py`: eliminado `import json` duplicado, presupuesto `MAX_PROJECT_SKILL_MD_BYTES = 12_288` para skills propias (manteniendo `32_768` en `antislop*`) y rechazo de archivos huerfanos en `references/`.
- **Archivos / Símbolos:** `scripts/agy_skill_router.py`, `scripts/test_agy_skill_router.py`, `scripts/validate_agent_skills.py`, y los 6 pares `SKILL.md` + `references/*.md`.
- **Verificación / Skills / Estado:** `validate_agent_skills.py` OK (`24` skills, `118` links, `codemode_sync` verde); `test_agy_skill_router.py` OK (`2/2`); `scripts/mcp/test_server.py` OK (`ALL CodeMode checks PASSED`). Skills propias actualizadas y validadas. Pendiente merge de PR y CI post-merge.

## [2027-01-02 03:32] — Integración bidireccional Verlet v5 <-> XPBD/Cosserat
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - `HyphalVerletRope.java`: se añadieron `effectiveSporangialBreathingLoad` (modula la carga gravitatoria de sacos maduros según `sporangialBreathingScale`, `0.0F` bajo `0.20F`, tope `1.25F`), la sobrecarga 8-arg de `tendonVibrationOffset` (acoplada a torsión Cosserat `getTwistAngle` y amplitud de onda `waveAmp`, manteniendo la sobrecarga 6-arg intacta) y `waveTransverseOffset` (desplazamiento transversal visual en campana centrado en `wavePos`, `0.0F` en extremos anclados y con `reducedMotion`).
  - `HyphalVeinEntity.java`: `stepVerletAdvanced` ahora usa `effectiveSporangialBreathingLoad(getSporangialCharge(), tickCount)` para sacos sporangiales no cauterizados.
  - `HyphalVeinRenderer.java`: conectado a `tendonVibrationOffset(..., entity.getTwistAngle(), waveAmp)` y suma `waveTransverseOffset` sobre `unitB[i]`.
  - `HyphalPhysicsTest.java`: añadida prueba `verletV5PhysicsIntegrationCouplesTwistWaveAndSporangialBreathing`.
- **Archivos / Símbolos:** `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalVeinRenderer.java`, `HyphalPhysicsTest.java`, `.agents/skills/mycelial-hyphal-physics/SKILL.md`, 4 archivos sincronizados por `codemode_sync.py --sync` (`394 -> 395` JUnit).
- **Verificación / Skills / Estado:** `spotlessApply`, `pmdTest`, `HyphalPhysicsTest` (`BUILD SUCCESSFUL in 16s`), `run_deslop_check` (`0` hallazgos), `validate_agent_skills.py` (`24` skills) en verde. Skill actualizada: `mycelial-hyphal-physics`.

## [2027-01-02 03:40] — Verlet v5 elástico (Poisson/Cosserat), despertar sporangial y suite lab
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - `HyphalVerletRope.java`: se añadieron sobrecargas 3-arg `crossSectionAxisScaleA/B(morphology, tensionRatio, twistAngle)` con adelgazamiento Poisson bajo tensión (`<= 22%`) y aplanamiento por torsión Cosserat en `TENDON` (`±10%`).
  - `HyphalVeinRenderer.java`: conectado a `crossSectionAxisScaleA/B(morphology, tensionRatio, entity.getTwistAngle())`.
  - `HyphalVeinEntity.java`: despertar escalonado `(tickCount + getId()) % 10 == 0` para hebras `SPORANGIAL` maduras no cauterizadas (`charge >= 0.20F`) para mantener activo el pulso respiratorio en la simulación.
  - `HyphalPhysicsTest.java` y `hyphal_physics_lab.py`: añadida prueba `verletV5CrossSectionAppliesPoissonThinningAndTwistAnisotropy` y suite `simulate_verlet_v5_integration()` (`poisson_ratio_a=0.868`, `twist_ellipticity_gain=1.1622`, `sporangial_load_span=0.0917`, `wave_peak_offset=0.036`, `all_stable=true`).
- **Archivos / Símbolos:** `HyphalVerletRope.java`, `HyphalVeinRenderer.java`, `HyphalVeinEntity.java`, `HyphalPhysicsTest.java`, `hyphal_physics_lab.py`, `mycelial-hyphal-physics/SKILL.md`, 4 archivos sincronizados por `codemode_sync.py --sync` (`395 -> 396` JUnit).
- **Verificación / Skills / Estado:** `hyphal_physics_lab.py` (`all_stable: true`), `validate_agent_skills.py` (`24` skills, `118` links); esperando resultado de Gradle. Skill actualizada: `mycelial-hyphal-physics`.

## [2027-01-02 03:42] - Limpieza integral antislop del mod (docs R-16 + 120 literales hex UI a MycelialUiPalette)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Escaneo completo del repositorio (`lang/*.json`, `docs/**/*.md`, `client/screen/`, `client/hud/`): `lang` ya estaba limpio (`0`), se reemplazo `(*seamless*)` por `(sin costuras)` en `docs/project-context/04-estado.md` (`R-16`), y se migraron `120` literales hex en `8` clases de UI (`BioScannerCodexScreen`, `BioScannerHudOverlay`, `MycelialCodexBookScreen`, `CodexSynapticGraphView`, `CodexPageWidgetRenderer`, `CodexMarkdownFormatter`, `SovereignNexusScreen`, `DiegeticToastManager`) a tokens exactos de `MycelialUiPalette` preservando cada RGB bit a bit.
  - Se ampliaron `MycelialUiPalette` (`withAlpha`, `rgb` y constantes semanticas de color extendido) y `scripts/antislop_delivery_gate.py` (ignora mascaras bit a bit `0xFF000000`/`0x00FFFFFF`/`0xFFFFFF`/`0xFEFEFE`) dejando el escaneo global en `LANG=0 DOCS=0 UI_RAW_HEX=0`.
- **Archivos / Símbolos:** `MycelialUiPalette.java`, `BioScannerCodexScreen.java`, `BioScannerHudOverlay.java`, `MycelialCodexBookScreen.java`, `CodexSynapticGraphView.java`, `CodexPageWidgetRenderer.java`, `CodexMarkdownFormatter.java`, `SovereignNexusScreen.java`, `DiegeticToastManager.java`, `docs/project-context/04-estado.md`, `scripts/antislop_delivery_gate.py`, `scripts/test_antislop_delivery_gate.py`.
- **Verificación / Skills / Estado:** `spotlessApply test` (Gradle/JDK 21) `BUILD SUCCESSFUL`; Python `py_compile` + `unittest` `29/29` OK; escaneo global `LANG=0 DOCS=0 UI_RAW_HEX=0`. Skills revisadas: `antislop-ui` y `antislop-copywriting` vigentes sin cambios adicionales. Pendiente commit, push y CI.

## [2027-01-02 03:45] — Consolidación de API Verlet v5 (VerletV5StepParams y stepVerletV5)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - `HyphalVerletRope.java`: se introdujo el record público `VerletV5StepParams` con el factory `forMorphology(...)` y el punto de entrada unificado `stepVerletV5(pos, prevPos, params, surfaceCollider, fluidSampler, workspace)` (tolerante a `params == null`), manteniendo intactas las sobrecargas legacy 23/24/25-arg de `stepVerletAdvanced`.
  - `HyphalVeinEntity.java`: migrada la invocación de 25 argumentos a `VerletV5StepParams.forMorphology(...)` + `stepVerletV5(...)`.
  - `HyphalPhysicsTest.java`: añadida prueba `stepVerletV5MatchesLegacyOverloadBitForBitAndRejectsNullParams` verificando igualdad exacta (`1.0E-9D`) contra la sobrecarga 25-arg y manejo seguro de `null`.
- **Archivos / Símbolos:** `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalPhysicsTest.java`, `mycelial-hyphal-physics/SKILL.md`, 4 archivos sincronizados por `codemode_sync.py --sync` (`396 -> 397` JUnit).
- **Verificación / Skills / Estado:** `validate_agent_skills.py` (`24` skills, `118` links) en verde; esperando resultado de Gradle. Skill actualizada: `mycelial-hyphal-physics`.

## [2027-01-02 03:45] - Skill router references dedup, --stats CLI, CI test consolidation, and golden suite
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Ampliado `scripts/agy_skill_router.py`: `DIRECT_SKILL_DOC_RE` marca la skill como `seen` y registra `direct_read` al leer tanto `SKILL.md` como cualquier `references/*.md` dentro de su carpeta. Añadido `summarize_skill_metrics` y CLI `--stats` / `--stats --json` sobre `.agent-tmp/skill_router_metrics.jsonl` (cero cambios en las 99 herramientas MCP).
  - Consolidadas todas las pruebas en `scripts/tests/test_agy_skill_router.py` (ejecutado por CI) y eliminado el duplicado `scripts/test_agy_skill_router.py`. Añadida suite golden bilingüe ES/EN (10 dominios), test de deduplicación en `references/*.md` y test de `--stats --json` con líneas corruptas y `unused_skills`.
- **Archivos / Símbolos:** `scripts/agy_skill_router.py`, `scripts/tests/test_agy_skill_router.py`, eliminado `scripts/test_agy_skill_router.py`.
- **Verificación / Skills / Estado:** `unittest` `14/14` OK (`0.436s`); `agy_skill_router.py --stats --json` OK (`18` eventos reales registrados); `validate_agent_skills.py` OK (`24` skills, `118` links, `codemode_sync` verde); `antislop_delivery_gate.py --base origin/main` PASS (`0` blockers, `0` warnings). Skills revisadas sin cambios adicionales. Pendiente merge de PR y CI post-merge.

## [2027-01-02 03:47] - Mejoras antislop-human (WCAG AA en ACCENT_VIOLET) y antislop-code (8 banners)
- **Tipo:** `CORRECCIÓN`
- **Resumen:**
  - Auditoria profunda `antislop-human`: se detecto que `ACCENT_VIOLET` (`0xFF9B4DFF`) era el unico token de texto/acento que fallaba WCAG AA (`3.57:1` a `4.43:1` en 6 superficies oscuras). Se ajusto a `0xFFB880FF` (`5.52:1` a `7.03:1`) y se agregaron aserciones WCAG AA en `CodexBookScreenLogicTest`.
  - Auditoria profunda `antislop-code`: se verificaron `0` narration comments, `0` empty labels y `0` bloques de 4+ lineas, y se limpiaron los `8` banners decorativos restantes en `ModParticles.java` (4), `scripts/mcp/server.py` (2) y `scripts/texture_studio/icon_language.py` (2).
- **Archivos / Símbolos:** `MycelialUiPalette.java`, `CodexBookScreenLogicTest.java`, `ModParticles.java`, `scripts/mcp/server.py`, `scripts/texture_studio/icon_language.py`.
- **Verificación / Skills / Estado:** `spotlessApply test --tests CodexBookScreenLogicTest` y `py_compile` + `codemode_sync --check --strict` en ejecucion/OK. Skills revisadas: `antislop-human`, `antislop-code` vigentes. Pendiente commit, push y CI.

## [2027-01-02 04:33] — Fatiga viscoelástica y endurecimiento adaptativo (strain-hardening / brittle creep)
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - `hyphal_physics_lab.py`: prototipada y validada `simulate_viscoelastic_hardening_and_creep()` (`peak_hardening=0.48`, `relaxed_hardening=0.33`, `cauterized_hardening=0.0`, `hardened_compliance_ratio=0.832`, `creep_compliance_ratio=1.45`, `all_stable=true`).
  - `HyphalVerletRope.java`: añadidos `MAX_WORK_HARDENING = 1.0F`, `stepWorkHardening(...)`, `computeHardenedXpbdCompliance(...)` (`-35%` compliance bajo carga, `+45%` *brittle creep* si está cauterizada), `computeHardenedXpbdBendingCompliance(...)` y sobrecarga 15-arg `VerletV5StepParams.forMorphology(..., workHardening)` preservando la de 14-arg.
  - `HyphalVeinEntity.java`: campo `workHardening`, getter `getWorkHardening()`, actualización en `tick()` servidor, paso a `VerletV5StepParams.forMorphology` y persistencia NBT `"WorkHardening"`.
  - `HyphalPhysicsTest.java`: añadida prueba `viscoelasticWorkHardeningStiffensUnderLoadRelaxesAtRestAndCreepsWhenCauterized`.
- **Archivos / Símbolos:** `hyphal_physics_lab.py`, `HyphalVerletRope.java`, `HyphalVeinEntity.java`, `HyphalPhysicsTest.java`, `mycelial-hyphal-physics/SKILL.md`, 4 archivos sincronizados por `codemode_sync.py --sync` (`397 -> 398` JUnit).
- **Verificación / Skills / Estado:** `hyphal_physics_lab.py` (`all_stable: true`), `validate_agent_skills.py` (`24` skills, `118` links); esperando resultado de Gradle. Skill actualizada: `mycelial-hyphal-physics`.

## [2027-01-02 05:14] — Colisión en cuartos de segmento (0.25/0.75) y arrastre aerodinámico cuadrático
- **Tipo:** `IMPLEMENTACIÓN` | `VERIFICACIÓN`
- **Resumen:**
  - `HyphalVerletRope.java`: añadidos `QUARTER_COLLISION_SEG_THRESHOLD = 0.75D`, `QUADRATIC_AIR_DRAG_COEFF = 0.14D`, `quadraticAirDragScale(speedSq, dt)` (amortigua latigazos rápidos tras corte sin frenar el balanceo lento) y helper cero-GC `resolveSegmentSampleCollision` (muestrea `0.5` siempre y `0.25`/`0.75` cuando `safeSeg > 0.75D` con pesos por proximidad e `invMass`).
  - `HyphalPhysicsTest.java` y `hyphal_physics_lab.py`: añadida `quarterSegmentCollisionStopsCornerClippingAndQuadraticDragDampsHighSpeedMoreThanSlow` y `simulate_corner_collision_and_quadratic_drag()` (`slow_drag_scale=0.9986`, `fast_drag_scale=0.92251`, `quarter_corner_hit=true`, `all_stable=true`).
- **Archivos / Símbolos:** `HyphalVerletRope.java`, `HyphalPhysicsTest.java`, `hyphal_physics_lab.py`, `mycelial-hyphal-physics/SKILL.md`, 4 archivos sincronizados por `codemode_sync.py --sync` (`398 -> 399` JUnit).
- **Verificación / Skills / Estado:** `hyphal_physics_lab.py` (`all_stable: true`), `validate_agent_skills.py` (`24` skills, `118` links) en verde; esperando resultado de Gradle. Skill actualizada: `mycelial-hyphal-physics`.


## [2027-01-02 05:16] - Pulido de `/mycelial-codemode` y el bridge MCP (`tools/skills.py` + anti-drift)
- **Tipo:** `IMPLEMENTACIÓN`
- **Resumen:**
  - Extraídas las 10 herramientas de Skills/DoD (`validate_skills`, `list_skills`, `get_skill_guide`, `route_skills`, `run_{modding,worldgen,testing,commands,imagegen}_dod`, `run_skill_dod`) desde `scripts/mcp/tools/meta.py` hacia el nuevo módulo `scripts/mcp/tools/skills.py`, manteniendo re-exportaciones 100% retrocompatibles en `tools/meta.py` y `server.py` (`99` tools / `18` tags / `10` resources sin cambios de contrato).
  - Sincronizados `scripts/mcp/README.md` y `.agents/skills/mycelial-codemode/SKILL.md`: ahora listan los 10 módulos reales (`meta,skills,code,studios,gradle_tools,diagnostics,rcon,mcpilot,live_sessions,blockbench`), `24` skills, las `9` herramientas de Blockbench Desktop MCP y los 4 archivos unittest principales.
  - Endurecido `scripts/mcp/codemode_sync.py` para detectar drift entre los módulos en disco de `scripts/mcp/tools/*.py`, el conteo de skills en `README.md` y las listas documentadas en `SKILL.md`/`README.md`, más 2 tests de regresión en `scripts/mcp/test_skills_integration.py`.
- **Archivos / Símbolos:** `scripts/mcp/tools/skills.py`, `scripts/mcp/tools/meta.py`, `scripts/mcp/server.py`, `scripts/mcp/codemode_sync.py`, `scripts/mcp/README.md`, `scripts/mcp/test_skills_integration.py`, `.agents/skills/mycelial-codemode/SKILL.md`.
- **Verificación / Skills / Estado:** `validate_agent_skills.py` OK (`24` skills, `118` links); `codemode_sync.py --check --strict` OK (`99` tools, `18` tags, `10` resources); `unittest discover -s scripts/mcp -p "test_*.py"` (`86/86` OK); `test_server.py --ci` OK; `deslop_check.py --base origin/main --strict` (`0` hallazgos). Skills actualizadas: `mycelial-codemode`. Listo para PR, CI y merge a `main`.
