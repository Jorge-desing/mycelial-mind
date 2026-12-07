# Clean-Room Performance Optimization Specification (`Mycelial Mind`)

## 1. Overview & Compatibility Mandate

This specification documents the clean-room performance optimization primitives and hot-path improvements extracted via static reverse engineering (**REA**) from six production Minecraft 1.21.1 optimization mods.

**Core Design Constraints:**
- **100% Mod-Pack Compatibility:** Zero invasive vanilla Mixins are introduced. Every optimization is implemented strictly inside `com.alex.mycelialmind.*` so `Mycelial Mind` composes seamlessly alongside `Lithium`, `FerriteCore`, `ModernFix`, `EntityCulling`, `ImmediatelyFast`, `Sodium`, and `Iris`.
- **Zero / Minimal Functional Loss:** Exact optimizations (zero-allocation caching, unboxed primitive maps, immutable constant views, empty chunk-section air skipping, and frustum culling) preserve 100% of observable gameplay semantics without adding unnecessary config toggles.

---

## 2. REA Shipped-Artifact Evidence Table

All six local MC 1.21.1 artifacts under `C:\Users\Alex\AppData\Roaming\.minecraft\mods\` were inspected through the REA MCP pipeline (`open_binary` → `inspect_artifact(detail="summary")` → `close_binary`):

| Artifact | SHA-256 Digest | REA Summary Evidence ID |
| --- | --- | --- |
| `lithium-fabric-0.15.4+mc1.21.1.jar` | `92329d98c57f5a22091a0adb509fdb1d60113a5602c708b799b13134bad13baa` | `ev_e66bcd979c88936d38536650ec5ab25d4fadb7bc151ea45a369a11dbdec9a9b5` |
| `ferritecore-7.0.3-fabric.jar` | `98c3ab1d5aab8f14b5d082d3f1a467727fd335f02d124555c94339761c4c18f2` | `ev_2fa372f04009df58f937d37a47af9794e447d0a0c546769ec8e04d3950f64130` |
| `modernfix-fabric-5.25.1+mc1.21.1.jar` | `3ce5a9ce75066961b7fa5382692bb1387cc3536cc984b064ab7d70b97f3c674c` | `ev_0af7c9441099e26cd79377850546c0ce23d480f64c497af7ac89e860952e5f18` |
| `entityculling-fabric-1.12.1-mc1.21.1.jar` | `6633d4bd692ac9bc4db26547abe31004ee06ff7f0fb99dcff60f34cf610e9779` | `ev_1a149807f0ab9d9d97b2a481b3888ff02ba32b8af2d0ac46f0aad8a275461b92` |
| `ImmediatelyFast-Fabric-1.6.15+1.21.1.jar` | `9c391f0864caf9083cac98e44b1ab6235e45fbf340efda5ba75e0a21929d05d5` | `ev_e24ef0f0509dd2f30a94696d8db98d8e61ebd5d6d4d914dccd06717298208352` |
| `sodium-fabric-0.8.13+mc1.21.1.jar` | `3d43c14985a4deb19c654aad3393b454cf57e1ebcbba86c4ae6a98dfc60eca2d` | `ev_c48a7c1db3d81a888d9f7a209dda634266e780fc9426a25f7b9e206ebbbb77be` |

---

## 3. Extracted Clean-Room Techniques & Mapping to `Mycelial Mind`

| Source Mod | Observed Pattern | Clean-Room Primitive (`com.alex.mycelialmind.util.perf`) | Target Hot Paths in `Mycelial Mind` |
| --- | --- | --- | --- |
| **Lithium 0.15.4** | Direct-mapped power-of-two `Object2BooleanCacheTable` for pure flyweight predicates | `DirectMappedPredicateCache<T>` (2-way MRU set-associative immutable slots + power-of-2 bitmask, `0.005 B/op` hit allocation, JMM-safe) | Pure `BlockState` classification predicates in `HyphalSiegeDirector`, `BurrowerEntity`, and `ClientSetup.scanGardenFlora` |
| **Lithium 0.15.4** | Precomputed `DirectionConstants` eliminating per-call `Enum.values()` array cloning | `MycelialDirections` (`ALL`, `HORIZONTAL`, `VERTICAL` immutable `List<Direction>`) + `VALUES` immutable lists on hot enums | `AntibodyCystBlock`, `HyphalSiegeDirector`, `HyphalVeinEntity`, `PurificationPylonBlock`, `LuminescentAmberVeinBlock`, `BioScannerItem`, `ColonyReconstructionDirector`, `SurfaceOutbreakFissure`, `MycelialCommands`, `ClientSetup`, `HiveMindSavedData`, `HivePredictiveCortex`, `HiveSquadComposer`, `HiveCoreBossEntity`, `MycelialLootSystem`, and all hot enum callers |
| **FerriteCore 7.0.3** & **ModernFix 5.25.1** | Unboxed primitive hash maps & canonical zero-allocation sentinels | Fastutil `Long2ObjectOpenHashMap` / `LongOpenHashSet` + shared `EMPTY_CELL` sentinel | `HiveInfluenceMap` (`Long2ObjectOpenHashMap<Cell>`), `HiveMindSavedData.hyphalChunks` (`Long2ObjectOpenHashMap<HyphalChunkData>` + `fastIterator`), `HyphalVeinEntity.growthAnchors` (`LongOpenHashSet` + `toLongArray()`) |
| **EntityCulling 1.12.1** | Compact 2-bit packed visibility array (`ArrayOcclusionCache`) + empty section / frustum / camera-plane skipping | `CompactVoxelVisibilityCache` (4 states per byte: `UNKNOWN`/`VISIBLE`/`HIDDEN`) | `HyphalSiegeDirector.measureEffectiveBlockLight` (`ThreadLocal<CompactVoxelVisibilityCache>` radius 7 occlusion cache), `ClientSetup.forEachNonAirBlockInBox` (`LevelChunkSection.hasOnlyAir()` skipping across `scanThermalTargets` & `scanGardenFlora`), `Frustum` entity culling & `isBlockInFrontOfCamera` block outline culling |
| **Sodium 0.8.13** & **ImmediatelyFast 1.6.15** | Flat local section indexing (`LocalSectionIndex`), bit-packed ARGB math (`ColorARGB`), single-pass batched line rendering | `PackedSectionIndex` (12-bit `(y << 8) \| (z << 4) \| x`) & `PackedColorArgb` (`pack`/`withAlpha`) | `BioScannerHudOverlay`, `DiegeticToastManager`, `CodexMarkdownFormatter` (`PackedColorArgb`), and `ClientSetup.onRenderLevelStage` single-pass `RenderType.lines()` batch using 6-double `LevelRenderer.renderLineBox` overloads (zero per-frame `new AABB(...)` / `.inflate(...)` allocations) |

---

## 4. Compatibility Matrix

| Co-installed Optimization Mod | Potential Conflict Vector | Why `Mycelial Mind` Remains 100% Compatible |
| --- | --- | --- |
| **Lithium** | Competing Mixins on `BlockState`, `Entity`, `Level`, AI goals | Zero vanilla Mixins added; `DirectMappedPredicateCache` and `MycelialDirections` operate solely on Mycelial Mind classes/callers |
| **FerriteCore** | BlockState property map / multipart deduplication Mixins | Does not alter vanilla `StateHolder` or `BlockState` storage; uses `fastutil` locally inside `HiveInfluenceMap` |
| **ModernFix** | Dynamic model loading, baked model caching, safe block getters | Uses standard NeoForge APIs and read-only `getChunkNow`/`LevelChunkSection` checks on render/scan thread |
| **EntityCulling** | Async raytrace culling Mixins on `EntityRenderer` / `BlockEntityRenderDispatcher` | Custom outlines in `ClientSetup` use `RenderLevelStageEvent` + vanilla `Frustum.isVisible`, never hooking EntityCulling internals |
| **ImmediatelyFast** | `MultiBufferSource.BufferSource` HUD/entity batching Mixins | `ClientSetup` submits all lines into `mc.renderBuffers().bufferSource().getBuffer(RenderType.lines())` and flushes once cleanly |
| **Sodium / Iris** | `LevelRenderer`, chunk rebuilding, shader fog uniforms | `ClientSetup` does not inject into `LevelRenderer` Mixins; respects `RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS` and restores shader fog state |

---

## 5. Benchmarks & Verification Summary

- **Unit Tests:** `PerfPrimitivesUnitTest` (`7` tests) validates `DirectMappedPredicateCache` (incl. 2-way collision associativity), `CompactVoxelVisibilityCache`, `PackedSectionIndex`, `PackedColorArgb`, `MycelialDirections`, and `HiveInfluenceMap`. Total JUnit 5/6 suite: **`296/296` passed** (`26` test classes).
- **NeoForge `@GameTest`:** **`232/232` passed** in `10.53 s` (`runGameTestServer -PisolatedGameTests=true`, `67` batches).
- **Formatting & Static Analysis:** `spotlessApply` / `spotlessCheck` clean; `pmdTest` `0` violations; `pmdMain` `330` baseline violations (zero new violations introduced).
- **JMH Microbenchmark Results (`OptimizationPrimitivesBenchmark`, JDK 21 `-prof gc`):**

| Benchmark | Mean Time (ns/op) | Normalized Alloc (`B/op`) | Speedup vs Baseline |
| --- | --- | --- | --- |
| `unboxedInfluenceLookup` (`Long2ObjectOpenHashMap`) | `1.876` | `0.003` (zero-alloc) | **20.16x faster** than `boxedConcurrentInfluenceLookup` (`37.826 ns/op`, `77.564 B/op`) |
| `enumCachedListLoop` (`List.of(values())`) | `0.305` | `0.001` (zero-alloc) | **17.77x faster** than `enumValuesCloningLoop` (`5.421 ns/op`, `40.009 B/op`) |
| `compactVisibilityLookup` (2-bit `byte[]`) | `1.175` | `0.002` (zero-alloc) | **4.54x faster** than `boxedVisibilityLookup` (`5.334 ns/op`, `24.009 B/op`) |
| `directMappedPredicateHit` (2-way MRU slot cache) | `3.227 ± 0.919` | `0.005 ± 0.002` (~0 GC) | Zero pairwise collision thrashing (`-f 1 -wi 2 -i 3 -w 300ms -r 300ms`) |

