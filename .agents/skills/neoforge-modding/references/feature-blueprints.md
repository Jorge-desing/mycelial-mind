# Feature Blueprints End-to-End (Mycelial Mind)

Usa estos playbooks paso a paso cada vez que diseñes o implementes una futura función en **Mycelial Mind** (`Minecraft 1.21.1`, `NeoForge 21.1.267`, `Java 21`, `ModNetworking v"32"`).

## 0. Puerta Previa de Diseño (Originality Gate)

Antes de escribir código de gameplay o contenido (`.agents/rules/mod-vision-and-originality.md`):
1. **Unicidad real:** ¿Qué hace esta mecánica inédita frente a cualquier otro mod de infección, parásitos o sculk? Rechaza escalados planos, propagación pasiva genérica o copias directas.
2. **Acoplamiento sistémico:** Define explícitamente cómo interactúa con al menos uno de los núcleos vivos: `HiveMindSavedData`, `DimensionalHomeostasisEngine`, `PlayerSymbiosisData`, `SovereignColonyDirector` o la red sináptica.
3. **Contrajuego diegético:** Asegura lectura clara en mundo/audio/partículas/Códice sin castigos arbitrarios ni HUD opaco.

---

## 1. Nuevo Bloque, BlockEntity y Red Sináptica

1. **Registro (`registry/`):**
   - Añade el bloque en `ModBlocks.java` (`DeferredRegister.Blocks`) con ID `snake_case` inmutable.
   - Registra su `BlockItem` en `ModItems.java` y añádelo a `ModCreativeTabs.java`.
   - Si tiene estado/tick/inventario, registra el `BlockEntityType` en `ModBlockEntities.java` (y `ModMenuTypes.java` + pantalla cliente si abre UI).
2. **Red Sináptica o Automatización (si aplica):**
   - Integra con `PurificationZoneTracker` / `SynapticNodeBlockEntity` si afecta zonas protegidas o enlaces.
   - Si acepta tolvas, registra `Capabilities.ItemHandler.BLOCK` en `MycelialVanillaIntegration.java` usando **índices locales por cara (`0..getSlots()-1`)**.
   - Si tiene `BlockEntityRenderer`, sobrescribe `getRenderBoundingBox` para evitar *culling* prematuro.
3. **DataGen y Assets:**
   - Añade estado en `MycelialBlockStateProvider.java`, loot en `MycelialBlockLootSubProvider.java` y tags en `MycelialBlockTagsProvider.java`.
   - Genera texturas `16x16` + LabPBR 1.3 (`_n`/`_s`) en `scripts/texture_studio/generators/blocks.py`, tomando como referencia visual `docs/media/v2.5.0/release-banner-v2-5-0.png` / `spotlight-homeostasis.png` (o un *look-dev* previo vía `../minecraft-imagegen/SKILL.md`).
   - Añade claves bilingües exactas en `en_us.json` y `es_es.json`.
   - Ejecuta `runData`, `run_texture_studio(check_only=True)` y `DataGenIntegrityTest`.

---

## 2. Nuevo Ítem, Herramienta, Reliquia o DataComponent

1. **DataComponents (`ModDataComponents.java`):** declara componentes inmutables con `Codec` + `StreamCodec`; jamás renombres IDs existentes.
2. **Registro (`ModItems.java` + `ModCreativeTabs.java`):** define propiedades sin usar `Item.Properties#setId` (no existe en `1.21.1`). Si mutas pilas, usa `stack.copy()` / `stack.copyWithCount(...)`.
3. **DataGen y Recetas:**
   - Modelo boilerplate en `MycelialItemModelProvider.java` (o modelo 3D `elements` en `src/main/resources/assets/mycelialmind/models/item/` + atlas en `scripts/texture_studio/generators/atlas_3d.py`).
   - Tags en `MycelialItemTagsProvider.java`.
   - Receta vanilla en `MycelialRecipeProvider.java` o receta de síntesis en `data/mycelialmind/recipe/synaptic_synthesis/*.json` (`ModRecipes.java`).
4. **Icono, Armadura y Localización:**
   - Toma como referencia visual `docs/media/v2.5.0/spotlight-hive-mind.png` / `spotlight-sovereign-colony.png` (o genera un *look-dev* previo con `../minecraft-imagegen/SKILL.md`) para siluetas, armaduras y paletas antes de codificar.
   - Implementa el icono con `IconCanvas` + LabPBR en `scripts/texture_studio/generators/items.py` (IoU <= `0.95`, contraste >= `90`).
   - Sincroniza `en_us.json` y `es_es.json` + ejecuta `runData` y `DataGenIntegrityTest`.

---

## 3. Nueva Criatura, Jefe Multiparte o Comportamiento `HiveBrain 4.5`

1. **Registro y Entidad (`ModEntities.java` + `entity/`):**
   - Registra `EntityType`, atributos base y spawn egg.
   - Si es jefe multiparte, usa `MycelialBossPart` (`PartEntity<T>`): asigna IDs contiguos en `setId(int)` (`bossParts[i].setId(id + i + 1)`), llama `refreshDimensions()` en el constructor de la parte y actualiza posiciones en `aiStep()`.
2. **IA (`hive/` + `ModMemoryTypes.java`):**
   - Consulta `../mycelial-ai-hive/SKILL.md` para integrar sensores, `TacticalPlanner`, HTN y pesos sinápticos sin Mixins sobre clases vanilla.
3. **Studios Visuales y Audio (obligatorio sin placeholders vanilla):**
   - Inspecciona `docs/media/v2.5.0/` (o genera un *look-dev* voxel previo con `../minecraft-imagegen/SKILL.md`) para alinear proporciones y estética antes de modelar.
   - Modelo 3D + capas MUTATED/ELITE: `scripts/model_studio/` + `ClientSetup.java` (`RegisterLayerDefinitions`).
   - Pieles por cara (`BASE`/`MUTATED`/`ELITE` + firma de especie): `scripts/texture_studio/generators/entity_skins.py`.
   - Audio mono `44100 Hz` + subtítulos: `scripts/sound_studio/` + `ModSounds.java` + `sounds.json`.
   - Partículas propias (cero `ParticleTypes.*` vanilla): `scripts/particle_studio/` + `ModParticles.java` + `util/MycelialParticles.java`.
4. **Loot, Tags y Verificación:**
   - `MycelialEntityLootSubProvider.java` y `MycelialEntityTypeTagsProvider.java`.
   - Valida con `runVisualSmoke` / `runAnimationVisualSmoke` y `@GameTest` en `EntityAiAndCombatGameTests.java`.

---

## 4. Nuevo Payload de Red (`ModNetworking v"32"`)

1. **Record en `network/`:** crea `*Payload` implementando `CustomPacketPayload` con `Type<T>` único y `StreamCodec`. Si tiene `>= 7` campos, implementa `StreamCodec` explícito (apoyándote en `NetworkCodecSupport.java`) porque `StreamCodec.composite` soporta máximo `6`.
2. **Registro (`ModNetworking.java`):** registra en `onRegisterPayloads` sobre `registrar.versioned("32")` (`playToClient`, `playToServer` o `playBidirectional`).
3. **Envío seguro:**
   - Servidor -> Cliente: usa siempre `ModNetworking.sendToPlayerIfReady(...)`, `sendToAllReady(...)` o `sendToPlayersInLevelReady(...)` (incluyen guarda `player.connection != null` para `FakePlayer`).
   - Cliente -> Servidor: usa `PacketDistributor.sendToServer(...)` y valida permisos, distancia, rangos y chunks cargados en servidor (`<= 32 KiB` serverbound).
4. **Caché Cliente:** actualiza o crea `Client*Cache` en `network/` sin exponer clases `net.minecraft.client.*` al lado común.

---

## 5. Worldgen, Dimensión, Colonia Soberana o Expediciones

1. **Worldgen / Dimensión (`datagen/` + `world/`):**
   - Claves tipadas en `ModWorldgenKeys`, registros en `ModFeatures.java` / `ModStructures.java` y bootstraps en `Mycelial{Biome,Dimension,Feature,Structure}Bootstrap.java` dentro de `MycelialDatapackProvider.java`.
   - Tags en `MycelialBiomeTagsProvider.java` / `MycelialStructureTagsProvider.java`.
   - Plantillas `.nbt` vía `scripts/build_structures.py` (`run_structure_studio`).
2. **Directores y Ciclo de Vida (`MycelialMind.java`):**
   - Registra directores nuevos en `NeoForge.EVENT_BUS` dentro de `MycelialMind` y limpia cualquier caché estático por mundo en `LevelEvent.Unload` (verificable con `runHiveLifecycleSmoke`).
3. **Validación:** `runStructureVisualSmoke` + `WorldgenAndOutbreakGameTests` / `ColonyAndDialectsGameTests` / `PostMatriarchExpeditionGameTests`.

---

## 6. DataMaps, GlobalLootModifiers, Compat Opcional y Mixins

- **DataMaps (`ModDataMaps.java` + `ModDataGenerators.java`):** registra el tipo en `RegisterDataMapTypesEvent`, genera JSON con `DataMapProvider` y mantén fallback determinista en headless si el test unitario no carga datapacks.
- **GlobalLootModifiers (`ModLootModifiers.java` + `ModDataGenerators.java`):** usa `GlobalLootModifierProvider` (nunca `LootTableLoadEvent`).
- **Compat Opcional (`compat/<modid>/`):**
  - Aísla todo código que toque APIs externas en `com.alex.mycelialmind.compat.<modid>` (regla verificada por `MycelialArchitectureTest`).
  - Recetas de compat bajo `src/main/resources/data/mycelialmind/recipe/compat/<modid>/*.json` con condición `neoforge:mod_loaded`.
  - Añade cobertura en `ModCompatTest.java`.
- **Mixins (`mixin/`):**
  - Usa `MixinExtras` (`@ModifyExpressionValue`, `@WrapOperation`, `@WrapWithCondition`) antes que `@Redirect`/`@Overwrite`.
  - Conserva intactas las firmas `@Inject`, usa `@Unique` en todo helper/campo nuevo y verifica en `MixinInfrastructureTest.java`.

---

## 7. Definition of Done (DoD) vía `CodeMode`

Antes de dar por terminada una nueva función, ejecuta en `mycelial-mind-dev` (`execute`):

```python
import asyncio

async def main():
    pre = await call_tool("run_preflight_audit", {"mode": "changed"})
    studios = await asyncio.gather(
        call_tool("run_texture_studio", {"check_only": True}),
        call_tool("run_model_studio", {"check_only": True}),
        call_tool("run_particle_studio", {"check_only": True}),
        call_tool("run_sound_studio", {"check_only": True}),
        call_tool("audit_mod_assets", {}),
    )
    gradle = await call_tool("run_gradle_task", {
        "tasks": ["spotlessApply", "pmdMain", "pmdTest", "compileJava", "runData", "archTest", "test"],
    })
    return {"preflight": pre, "studios": studios, "gradle": gradle}

return await main()
```

Si la función modifica comportamiento in-world, entidades, estructuras o UI/render, añade `run_gradle_task(["runGameTestServer"], isolated_gametests=True, gametest_filter="...")` y el smoke visual aplicable (`runVisualSmoke` / `runStructureVisualSmoke` / `runHiveLifecycleSmoke`).
