---
name: neoforge-modding
description: >-
  Implementa, revisa y depura código NeoForge 21.1.267 para Minecraft 1.21.1 en Mycelial Mind
  (Java 21, ParchmentMC 2024.11.17, DeferredRegister, capacidades, eventos, lados,
  ModNetworking v"32", MixinExtras y DataGen dual-root).
---

# NeoForge Modding (Mycelial Mind · 1.21.1 / 21.1.267)

Usa esta skill para implementar o revisar código Java del mod en NeoForge `21.1.267` (Minecraft `1.21.1`, Java `21`, ParchmentMC `2024.11.17`, `mod_id = mycelialmind`, paquete `com.alex.mycelialmind`).

## 1. Routing Boundaries

- **Usar cuando:** diseñes, implementes o revises registros, bloques, ítems, capacidades, eventos, aislamiento cliente/servidor, paquetes de red (`ModNetworking`), Mixins o DataGen en NeoForge `1.21.1`.
- **Delegar a:**
  - `../minecraft-testing/SKILL.md`: estrategia integral de pruebas, JUnit headless (`src/test/java`), ArchUnit, `DataGenIntegrityTest`, `pitest` y JMH.
  - `../neoforge-gametest/SKILL.md`: pruebas `@GameTest` in-world, `MycelialGameTestSupport`, RCON, MC Pilot y `HiveLifecycleSmoke`.
  - `../clean-slop/SKILL.md`: limpieza automatizada anti-slop (OpenRewrite, Spotless, PMD 7, CPD).
  - `../mycelial-ai-hive/SKILL.md`: arquitectura de IA adaptativa de la Mente Colmena (`HiveBrain` 4.5, HTN, `SensoryCortex`, Colonia Soberana).
  - `../mycelial-codemode/SKILL.md`: operación de suites, Gradle y diagnósticos vía MCP `mycelial-mind-dev`.

## 2. First Checks & Version Contract

- Confirma versiones en `gradle.properties` y `build.gradle` (`Minecraft 1.21.1`, `NeoForge 21.1.267`, `Java 21`, `Mixin 0.8.7` / `MixinExtras 0.5.5`, `ModNetworking v"32"`).
- Consulta [references/version-contracts.md](references/version-contracts.md) antes de adaptar ejemplos externos; **prohibido backportear APIs de 1.21.2+ / 26.1** (`Item.Properties#setId`, `GatherDataEvent.Client`/`Server`, `RegisterClientPayloadHandlersEvent`, `ClientPacketDistributor`, Java 25).
- Usa `mycelial-mind-dev` (`CodeMode`) antes de editar para inspeccionar registros y Mixins existentes:
  - `get_registered_content()` (`24` archivos `registry/Mod*.java`)
  - `get_mixin_overview()`
  - `run_gradle_task(...)` (con JDK 21)

## 3. Project Structure & Registries

- Código fuente común y cliente: `src/main/java/com/alex/mycelialmind/` (`registry/Mod*.java`, `block/`, `item/`, `entity/`, `hive/`, `network/`, `datagen/`, `client/`, `mixin/`).
- Recursos manuales: `src/main/resources/assets/mycelialmind/` y `data/mycelialmind/`.
- Recursos generados: `src/generated/resources/` (solo vía `runData`, nunca editar a mano).
- **Registros (`DeferredRegister`):**
  - Crea un `DeferredRegister` por registro y conéctalo al `IEventBus` del mod en el constructor de `MycelialMind`.
  - Expón entradas como `DeferredHolder<R, T>`, `DeferredItem<T>`, `DeferredBlock<T>` o `Supplier<T>` según el archivo `Mod*.java` del módulo.
  - **Inmutabilidad estricta de IDs:** jamás renombres `ResourceLocation` ni `DataComponentType` existentes; corrompe mundos guardados. Usa `snake_case` minúsculo bajo el namespace `mycelialmind`.

## 4. Items, Blocks & Capabilities

- Usa `DeferredRegister.createItems(MOD_ID)` y `DeferredRegister.createBlocks(MOD_ID)`.
- **No uses `Item.Properties#setId` ni `BlockBehaviour.Properties#setId`**: no existen en `1.21.1`.
- Trata `ItemStack` como mutable: llama a `stack.copy()` o `stack.copyWithCount(n)` antes de mutar pilas compartidas.
- Registra el `BlockItem` correspondiente para cualquier bloque colocable o visible en inventario y agrégale pestaña creativa vía `BuildCreativeModeTabContentsEvent` o `ModCreativeTabs`.
- **Sided `IItemHandler` (`Capabilities.ItemHandler.BLOCK`):** las tolvas extraen ítems usando índices locales de cara (`0..getSlots()-1`), no índices globales del contenedor.

## 5. Events & Sides

- **Buses:** eventos de gameplay en `NeoForge.EVENT_BUS`; eventos de ciclo de vida, registro, atributos, capacidades, networking y DataGen en el **Mod Event Bus** (`modBus.addListener(...)`).
- No te suscribas a clases de evento abstractas (`LivingEvent`, `PlayerEvent`, `BlockEvent`); usa subeventos concretos.
- En handlers `void` con un único parámetro de evento, usa `event.enqueueWork(...)` si la tarea de ciclo de vida paralelo debe correr en el hilo principal.
- **Separación Cliente/Servidor:**
  - Lógica autoritativa solo cuando `!level.isClientSide()`.
  - Cero imports `net.minecraft.client.*` en clases comunes (`MycelialArchitectureTest` con ArchUnit falla si se introducen).
  - Usa `FMLEnvironment.dist` (no `getDist()`, propio de versiones posteriores) y clases cliente aisladas para registro de renderers/pantallas.
  - Para bypassed de creativo en servidor, comprueba `player.isCreative() || player.getAbilities().instabuild` (necesario también por `makeMockPlayer` en `@GameTest`).

## 6. Networking (`ModNetworking v"32"`)

- Registra payloads en `RegisterPayloadHandlersEvent` usando `event.registrar("32")` (o la constante vigente en `ModNetworking`).
- Implementa `CustomPacketPayload` con `Type<T>` único y `StreamCodec`.
  - **Límite de `StreamCodec.composite`:** en `1.21.1` soporta hasta **6 campos** (`T1..T6`). Para `>= 7` campos implementa `new StreamCodec<ByteBuf, Payload>()` explícito con `ByteBufCodecs.*`.
- Usa `PacketDistributor.sendToServer(...)` (cliente -> servidor) y `PacketDistributor.sendToPlayer(...)` (servidor -> cliente).
- **Guarda de `FakePlayer`:** antes de `sendToPlayer` o `ServerPlayer#awardRecipesByKey`, comprueba `player != null && player.connection != null`.
- Valida permisos, distancias, límites y chunks cargados en el servidor sin cargar chunks arbitrarios por petición del cliente (`<= 32 KiB` serverbound, `<= 1 MiB` clientbound).

## 7. Mixins (MixinExtras Primero)

- Usa `MixinExtras 0.5.5` (`@ModifyExpressionValue`, `@WrapOperation`, `@WrapWithCondition`) antes que `@Redirect` o `@Overwrite` (prohibidos salvo imposibilidad demostrada).
- **Firmas inmutables:** jamás alteres parámetros, orden, `CallbackInfo` / `CallbackInfoReturnable` ni el tipo de retorno de métodos `@Inject`.
- **Aislamiento:** todo helper o campo nuevo en un `@Mixin` debe llevar `@Unique` y no invocarse desde fuera; usa interfaces `Duck` o `@Accessor` si necesitas acceso externo.

## 8. Dual-Root DataGen (`ModDataGenerators`)

- En `1.21.1`, `GatherDataEvent` no está dividido en `Client`/`Server`: usa `event.includeClient()` / `event.includeServer()` dentro de `ModDataGenerators`.
- Usa `RegistrySetBuilder` y `BootstrapContext` en `MycelialDatapackProvider` para entradas de datapack/worldgen.
- Si registras más de `3` variantes similares de recetas, modelos o loot tables, extrae un **método helper parametrizado**.
- **Prohibido editar o borrar manualmente archivos en `src/generated/resources/`**: modifica el `DataProvider` Java y regenera con `runData`. Cualquier JSON migrado a `generated` debe eliminarse de `src/main/resources/` para evitar solapamientos en `DataGenIntegrityTest`.

## 9. Validation Checklist (CodeMode-First)

Antes de cerrar cambios de código Java:
1. `run_preflight_audit(mode="changed")` vía `mycelial-mind-dev` para enrutar filtros JUnit, `@GameTest` y auditorías de calidad.
2. `run_gradle_task(tasks=["spotlessApply", "pmdMain", "pmdTest", "compileJava", "archTest", "test"])` (añadir `"runData"` si se tocaron DataGen o registros, y `runGameTestServer` con `isolated_gametests=True` si hay interacción in-world).
3. Revisar logs en busca de modelos/traducciones faltantes, congelamiento de registros o carga de clases cliente en servidor.
