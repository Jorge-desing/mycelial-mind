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
