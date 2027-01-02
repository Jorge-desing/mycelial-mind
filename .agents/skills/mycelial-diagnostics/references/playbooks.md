# Playbooks de Diagnóstico, Límites y Expediciones (`mycelial-diagnostics`)

Referencia operativa detallada de capturas visuales, límites de herramientas, smokes de expediciones post-Matriarca y microbenchmarks. Regresa a [SKILL.md](../SKILL.md) para el flujo rápido. Complementa a [herramientas-y-escenarios.md](herramientas-y-escenarios.md).

## 1. Captura de Partículas

- Ejecutar vía CodeMode `run_gradle_task` con `runVisualSmoke` y `-PparticleVisualSmoke=true`. La escena aislada guarda fotogramas `particle_smoke_*`, `particle_status_*`, `particle_cure_*`, `particle_serum_*`, `particle_engram_action.png`, `particle_projectile_*`, `particle_block_impact_*`, `particle_scan_*` y la galería `particle_gallery_644.png` / `particle_gallery_652.png` (25 tipos directos en panel oscuro, noche forzada) en `artifacts/diagnostics/particle-visual-client/screenshots/`. A partir del tick 640 la escena construye un muro de `black_concrete`, fuerza `dayTime=18000` y termina en el tick 700; el log registra `Particle gallery: N small + M large types`.
- La escena prueba emisores enviados desde servidor, estados visibles y ocultos, uso de antídotos, sueros, escáner y engrama, y colisiones de espora (`Particle smoke turret cleared`). Es una prueba visual dirigida y no registra vídeo ni valida automáticamente legibilidad o temporización.

## 2. Límites de las Herramientas Actuales

- **`Verify-Mod.ps1 -IncludeServerSmoke`:** directorio aislado nuevo bajo `artifacts/diagnostics/`, servidor y RCON en localhost `25577`/`25578`, se elimina automáticamente al pasar (conservándose si falla). Usa stamps SHA-256 en `build/.verify-stamps/` (`-ForceRegenerate` / `force_regenerate=True` fuerza regeneración).
- **`Verify-Mod.ps1 -IncludeVisualSmoke`:** exige captura nueva antes de compararla. `scripts/visual_regression.py` evalúa `SSIM` (`scikit-image`), `pHash`, **LPIPS** (`lpips` AlexNet cuando PyTorch está disponible) y genera mapa de calor OpenCV (`artifacts/diagnostics/visual_diff_heatmap.png`). No actualizar la referencia para ocultar una falla.
- **Partículas de estado:** aplica `mycelialmind:mycelial_infection`, `mycelialmind:spore_rot` y `mycelialmind:synaptic_insight` por separado en un mundo aislado. Comprueba variante con partículas ocultas y pulso del Bioescáner.
- **`runAnimationVisualSmoke`:** captura fotogramas de Brute y Colony Warden con IA activa y objetivos aislados; consultar `mycelial-model-studio` para sus límites. No prueba automáticamente ausencia de parpadeo.
- **`Verify-Mod.ps1 -IncludeStructureVisualSmoke` (`runStructureVisualSmoke`):** ejecuta `StructureVisualSmokeClient` (`WATCHDOG_MAX_TICKS = 1200`) en `artifacts/diagnostics/structure-visual-client`, genera 8 vistas (`outbreak_surface.png`, `outbreak_cave.png`, `outbreak_cave_route.png`, `structure_outbreak_and_hive.png`, `structure_hive_sanctum.png`, `structure_sanctum_interior.png`, `structure_matriarch_citadel.png`, `structure_citadel_interior.png`) más `structure_smoke_meta.json`. `scripts/structure_visual_check.py` valida frescura (`--min-mtime`), metadatos, `compute_foreground_ratio >= 0.08` y regresión `SSIM`/`pHash`/`LPIPS` contra `scripts/model_studio/exports/structure_baselines/`. `rcon_command` acepta `timeout_secs` (defecto `10.0`).
- **`get_latest_worldgen_audit()` y `/mycelial worldgen audit`:** operan en **4 dimensiones** (Overworld, `mycelialmind:deep_mycelium`, `minecraft:the_nether`, `minecraft:the_end`): Nether valida `nether_mycelial_breach` (`spacing=28, sep=14`), End valida `end_spore_spire` (`spacing=32, sep=16`, probar `/locate structure` desde `positioned 1200 64 0`), `deep_mycelium` reporta `sampled_columns`, `cavern_columns`, `multi_tier_columns`, `bedrock_violations`, `biome_feature_blocks`, `matriarch_citadel_grid` y `twisted_citadel_grid`, Overworld verifica `hive_sanctum` (`14` piezas `.nbt`). `/mycelial verify loot` valida `14` tablas de cofres. Revisar siempre los conteos muestreados (`inspected_hives`, `cavern_columns`, `bedrock_violations`), no solo `passed=true`.
- **MC Pilot 0.10.1 vs Observable 5.4.4:** parche local `scripts/patches/mc-pilot-0.20.2-world-init.patch` compilado con `scripts/Build-McPilotCompat.ps1`. Cliente y servidor deben compartir registros exactos antes de conectar.
- **spark, Observable y JFR:** confirmar carga, PID, escenario y artefacto en cada sesión. Ver [Compatibilidad local de Observable 5.4.4](herramientas-y-escenarios.md#compatibilidad-local-de-observable-544).

## 3. Expediciones post-Matriarca y Smokes de Campaña

- `runVisualSmoke -PexpeditionVisualSmoke=true` usa `artifacts/diagnostics/expedition-visual-client` y crea un mundo aislado en Micelio Profundo; captura `expedition_garden_before.png`, `expedition_garden_after.png`, `expedition_radar.png`, `expedition_directory.png`, `expedition_named.png` y `expedition_pinned_hud.png`.
- Para evitar colisiones con servidores dev activos, ejecutar GameTests con `-PisolatedGameTests=true` (`artifacts/diagnostics/isolated-gametest-server`).
- Marcadores clave en log de expedición:
  - `pylon removal interrupted`: retirar un Pilón real durante un pulso preparado interrumpe el estado.
  - `four cysts interrupted`: cuatro quistes reales alrededor del Pilón interrumpen el pulso.
  - `allied escort survived`: escolta aliada sobrevive durante un pulso y este avanza.
  - `scanner started a pulse`, `scanner and graft completed a three-focus garden`, `cap and two-focus checks passed`, `three scanner pulses recovered`.
  - `route marker followed pylon protection changes`, `obstructed pylon did not start or award a pulse`, `rebuilt pylon preserved the first defended pulse`.
- Flags útiles de depuración de cierre/chunks: `-PexpeditionKeepSmokeEntities=true|mob|blocks`, `-PexpeditionHoldTicks=600`, `-PexpeditionForceFailure=true`.
- Recarga de mundos: `-PexpeditionReloadWorld=<nombre>` (marcadores `route, garden and Matriarch victory restored from disk`, `prepared evidence and cycle gate restored from disk`, `two-focus garden restored and completed after restart`), `-PexpeditionReloadPulse=true` (`paused, resumed and resolved`, `restored pulse completed exactly once`).
- Flags de campaña y HUD: `-PcampaignRouteSmoke=true`, `-PcampaignScannerSmoke=true` (`campaign_prediction_scanner.png`, `campaign_squad_anchor_scanner.png`), `-PcampaignBossShieldSmoke=true` (`visual_smoke_bosses.png` en `artifacts/diagnostics/campaign-boss-shield-smoke`), `-PcampaignBossPhaseThree=true`, `-PcampaignHudEffects=true`, `-PvisualWidth`, `-PvisualHeight`, `-PcampaignBossSmokeDirectory`.
- Evidencia cooperativa histórica: `artifacts/diagnostics/expedition-coop-evidence/results.md` y capturas `radar-{protected,unprotected,restored}.png`.
- Brotes superficiales naturales (`SurfaceOutbreakFissure`): rareza `1/192-1/56` por chunk; la escena histórica `outbreak_surface.png` usa colocación directa de diagnóstico.
- Panel de jefes (`BossOverlaySpace`): se ubica tras las barras vanilla visibles en `run/screenshots/visual_smoke.png` y se recorta al ancho disponible.

## 4. Optimizaciones Clean-Room y Microbenchmarks (`util.perf` / JMH)

- Primitivas zero-Mixin (`DirectMappedPredicateCache` 2-way MRU, `MycelialDirections`, `CompactVoxelVisibilityCache`, `PackedColorArgb`, `BitMaskedList`, `HashedReferenceList`, `SyncPayloadDeduplicator`, `SpatialCoalescer`), almacenamiento `fastutil` sin boxing en `HiveInfluenceMap`/`HiveMindSavedData.hyphalChunks`/`HyphalVeinEntity.growthAnchors`, caché de oclusión 2-bit en `HyphalSiegeDirector.measureEffectiveBlockLight`, deduplicación periódica en `HiveWaveDirector`, cachés acústicos/salto de aire en `ClientAcousticController`, coalescing 4x4x4 en `MycelialEmissions`, backoff en `PurificationTurretBlockEntity`, culling en `ClientSetup` e IDs REA están en [PERFORMANCE_OPTIMIZATION_SPEC.md](../../../../docs/PERFORMANCE_OPTIMIZATION_SPEC.md).
- `OptimizationPrimitivesBenchmark` en `src/jmh/` mide hits 2-way (`~0.005 B/op`), listas cacheadas, arrays 2-bit, `BitSet.nextSetBit` y coalescing espacial (ver `PerfPrimitivesUnitTest`).
