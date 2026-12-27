---
name: neoforge-modding
description: >-
  ACTIVA cuando diseñes, implementes o revises código Java del mod en NeoForge 21.1.267 /
  Minecraft 1.21.1: bloques, ítems, entidades, jefes multiparte, registry/Mod*.java,
  DeferredRegister, Capabilities, eventos, lados cliente/servidor, ModNetworking v"32",
  DataComponents, DataMaps, MixinExtras, ModDataGenerators, compat/* y nuevas funciones.
---

# NeoForge Modding (Mycelial Mind · 1.21.1 / 21.1.267)

Usa esta skill para implementar o revisar código Java del mod y diseñar **futuras funciones** en NeoForge `21.1.267` (Minecraft `1.21.1`, Java `21`, ParchmentMC `2024.11.17`, `mod_id = mycelialmind`, paquete `com.alex.mycelialmind`, `ModNetworking v"32"`).

## 1. Routing Boundaries & Puerta de Originalidad

- **Puerta obligatoria antes de diseñar nuevas mecánicas (`.agents/rules/mod-vision-and-originality.md`):**
  Toda futura función de gameplay debe aportar una **iniciativa inédita y única** (prohibido replicar fórmulas genéricas de infección o escalados planos), acoplarse a los subsistemas vivos (`HiveMindSavedData`, `DimensionalHomeostasisEngine`, `PlayerSymbiosisData`, `SovereignColonyDirector`) y ofrecer contrajuego diegético claro.
- **Playbooks por tipo de feature:** consulta [references/feature-blueprints.md](references/feature-blueprints.md) para el paso a paso completo de bloques, ítems, criaturas/jefes multiparte, payloads, worldgen/Colonia, `DataMaps`, compat opcional y Mixins.
- **Delegar a:**
  - `../minecraft-world-generation/SKILL.md`: dimensiones, biomas, features, sumideros, estructuras Jigsaw/WFC, `.nbt` y `MycelialDatapackProvider`.
  - `../minecraft-commands-scripting/SKILL.md`: árbol Brigadier `/mycelial` (`MycelialCommands`/`MycelialPermissions`), suites `verify` y scripting RCON/Live en `CodeMode`.
  - `../minecraft-testing/SKILL.md`: estrategia integral de pruebas, mapa de las `28` suites JUnit headless, ArchUnit, `DataGenIntegrityTest`, `pitest` y JMH.
  - `../neoforge-gametest/SKILL.md`: pruebas `@GameTest` in-world (`232` tests / `67` batches), `MycelialGameTestSupport`, RCON, MC Pilot y `HiveLifecycleSmoke`.
  - `../clean-slop/SKILL.md`: limpieza automatizada anti-slop (OpenRewrite, Spotless, PMD 7, CPD).
  - `../mycelial-ai-hive/SKILL.md`: arquitectura de IA adaptativa (`HiveBrain` 4.5, HTN, `SensoryCortex`, Colonia Soberana).
  - `../mycelial-codemode/SKILL.md`: operación de suites, Gradle y diagnósticos vía MCP `mycelial-mind-dev`.

## 2. First Checks & Version Contract

- Confirma versiones en `gradle.properties` y `build.gradle` (`Minecraft 1.21.1`, `NeoForge 21.1.267`, `Java 21`, `Mixin 0.8.7` / `MixinExtras 0.5.5`, `ModNetworking v"32"`).
- Consulta [references/version-contracts.md](references/version-contracts.md) antes de adaptar ejemplos externos; **prohibido backportear APIs de 1.21.2+ / 26.1** (`Item.Properties#setId`, `GatherDataEvent.Client`/`Server`, `RegisterClientPayloadHandlersEvent`, `ClientPacketDistributor`, Java 25).
- Usa `mycelial-mind-dev` (`CodeMode`) antes de editar para inspeccionar registros y Mixins existentes: `get_registered_content()`, `get_mixin_overview()`, `get_hive_ai_overview()`.

## 3. Project Structure & Registries (`MycelialMind.java`)

- **Registros (`25` archivos en `registry/Mod*.java`):** `ModSounds`, `ModBlocks`, `ModBlockEntities`, `ModEntities`, `ModMemoryTypes`, `ModFeatures`, `ModStructures`, `ModLootModifiers`, `ModDataComponents`, `ModParticles`, `ModEffects`, `ModAttributes`, `ModAttachments`, `ModArmorMaterials`, `ModMenuTypes`, `ModRecipes`, `ModItems`, `ModCreativeTabs`, `ModCriteriaTriggers`, `ModStats`, más `ModDataMaps` y `MycelialBuiltInPacks`.
- **Directores en `NeoForge.EVENT_BUS`:** `DamageTelemetryTracker`, `HabitTelemetryTracker`, `HiveBlackboard`, `HiveCycleDirector`, `HiveWaveDirector`, `HyphalSiegeDirector`, `MycorrhizalAcousticTracker`, `PostMatriarchExpeditionDirector`, `SovereignColonyDirector`, `DimensionalHomeostasisDirector`, `MycelialCommands`.
- **Inmutabilidad estricta de IDs:** jamás renombres `ResourceLocation` ni `DataComponentType` existentes; corrompe mundos guardados. Usa `snake_case` minúsculo bajo el namespace `mycelialmind`.
- **Recursos dual-root:** manuales en `src/main/resources/{assets,data}/mycelialmind/`; generados en `src/generated/resources/` (solo vía `runData`, nunca editar a mano).

## 4. Items, Blocks & Capabilities

- Usa `DeferredRegister.createItems(MOD_ID)` y `DeferredRegister.createBlocks(MOD_ID)` (sin `setId`, inexistente en `1.21.1`).
- Trata `ItemStack` como mutable: llama `stack.copy()` o `stack.copyWithCount(n)` antes de mutar pilas compartidas.
- Registra el `BlockItem` y añádelo a `ModCreativeTabs` para todo bloque colocable.
- **Sided `IItemHandler` (`Capabilities.ItemHandler.BLOCK`):** las tolvas extraen ítems usando índices locales de cara (`0..getSlots()-1`), no índices globales del contenedor.

## 5. Events, Sides & Compat Isolation

- **Buses:** gameplay en `NeoForge.EVENT_BUS`; ciclo de vida, registro, atributos, capacidades, networking y DataGen en el **Mod Event Bus** (`modBus.addListener(...)`).
- No te suscribas a clases de evento abstractas (`LivingEvent`, `PlayerEvent`, `BlockEvent`); usa subeventos concretos y `event.enqueueWork(...)` para tareas paralelas en hilo principal.
- **Separación Cliente/Servidor:**
  - Lógica autoritativa solo cuando `!level.isClientSide()`.
  - Cero imports `net.minecraft.client.*` en clases comunes (`MycelialArchitectureTest` con ArchUnit lo bloquea).
  - Usa `FMLEnvironment.dist == Dist.CLIENT` y clases cliente aisladas (`ClientSetup`, `ClientConfigScreenRegistrar`).
  - Para bypass de creativo en servidor, comprueba `player.isCreative() || player.getAbilities().instabuild` (soporte `makeMockPlayer`).
- **Compatibilidad opcional (`compat/<modid>/`):** cualquier integración con mods externos debe quedar aislada en su subpaquete `compat.<modid>` (`MycelialArchitectureTest` lo exige).

## 6. Networking (`ModNetworking v"32"`)

- Payloads en `network/` (`24` clases, `Client*Cache` y `*Payload`) registrados en `ModNetworking.onRegisterPayloads` (`event.registrar(MycelialMind.MODID).versioned("32")`).
- `StreamCodec.composite(...)` soporta máximo **6 campos**; para `>= 7` campos implementa `StreamCodec` explícito (ver `NetworkCodecSupport.java`).
- Usa siempre `ModNetworking.sendToPlayerIfReady` / `sendToAllReady` / `sendToPlayersInLevelReady` (guarda `player.connection != null` por `FakePlayer`) y `PacketDistributor.sendToServer` desde cliente.
- Valida permisos, distancias, conteos y chunks cargados en servidor (`<= 32 KiB` serverbound, `<= 1 MiB` clientbound).

## 7. Mixins (`16` archivos en `mixin/`)

- `MixinExtras 0.5.5` primero (`@ModifyExpressionValue`, `@WrapOperation`, `@WrapWithCondition`); prohibido `@Overwrite`/`@Redirect` salvo imposibilidad demostrada.
- Conserva intactas las firmas `@Inject`, aísla helpers/campos nuevos con `@Unique` y usa interfaces `Duck` o `@Accessor` si necesitas acceso externo.

## 8. Dual-Root DataGen (`25` archivos en `datagen/`)

- `ModDataGenerators` usa `GatherDataEvent` único con `event.includeServer()` y `event.includeClient()`.
- Usa `RegistrySetBuilder` + `BootstrapContext` en `MycelialDatapackProvider` y extrae helpers parametrizados si hay `> 3` variantes similares.
- **Cero edición manual en `src/generated/resources/`**: modifica el provider Java, elimina duplicados en `src/main/resources/` y valida con `runData` + `DataGenIntegrityTest`.

## 9. Definition of Done (CodeMode-First)

Para una comprobación rápida en un paso vía `mycelial-mind-dev`, ejecuta `run_modding_dod()` (añade `include_gradle=True` / `include_gametests=True` para validación completa) o consulta `route_skills()`. Detalle completo en [references/feature-blueprints.md](references/feature-blueprints.md):
1. `run_preflight_audit(mode="changed")` vía `mycelial-mind-dev`.
2. Si añadiste texturas, modelos, partículas o sonidos, ejecuta los `run_*_studio(check_only=True)` afectados + `audit_mod_assets`.
3. `run_gradle_task(tasks=["spotlessApply", "pmdMain", "pmdTest", "compileJava", "runData", "archTest", "test"])` (omite `runData` solo si no tocaste registros/DataGen).
4. Si hay cambios in-world, entidades, estructuras o UI/render, ejecuta `@GameTest` (`isolated_gametests=True`) y el smoke visual correspondiente (`runVisualSmoke` / `runStructureVisualSmoke` / `runHiveLifecycleSmoke`).
