# Contratos de Versión NeoForge (1.21.1 / 21.1.267 vs 1.21.2+ / 26.1)

## Regla de Oro: No backportear documentación de 1.21.2+ o 26.1

Mycelial Mind fija **Minecraft `1.21.1`**, **NeoForge `21.1.267`**, **Java `21`** y **ParchmentMC `2024.11.17`**. No copies ejemplos de NeoForge `21.2+` o `26.1` sin verificar antes la firma real en las fuentes del proyecto.

| Área | API válida en `1.21.1` (`21.1.267`) | API de `1.21.2+` / `26.1` (NO usar aquí) |
| --- | --- | --- |
| Java | JDK `21` | Java `25` |
| Ítems / Bloques | `DeferredRegister.createItems` / `createBlocks`; propiedades sin ID explícito | `Item.Properties#setId`, `BlockBehaviour.Properties#setId` |
| Lado físico | `FMLEnvironment.dist` | `FMLEnvironment.getDist()` |
| DataGen | `GatherDataEvent` único con `includeClient()` / `includeServer()` | `GatherDataEvent.Client` / `GatherDataEvent.Server` |
| Networking registro | `RegisterPayloadHandlersEvent` + `event.registrar("32")` con handlers cliente/servidor | `RegisterClientPayloadHandlersEvent` separado |
| Networking envío | `PacketDistributor.sendToServer(...)` | `ClientPacketDistributor.sendToServer(...)` |
| `@GameTest` | `@PrefixGameTestTemplate(false)` + `RegisterGameTestsEvent` en `MycelialGameTestRegistry` (`templateNamespace = MycelialMind.MODID`) | `data/*/test_instance/` + `BuiltInRegistries.TEST_FUNCTION` |

## Trampas verificadas en `21.1.267` dentro de Mycelial Mind

- **`ItemEntityPickupEvent.Post`:** hereda de `ItemEntityPickupEvent` (`Event`), no de `PlayerEvent`; usar `event.getPlayer()`.
- **`WorldGenLevel`:** usar `!level.isOutsideBuildHeight(pos)` (no existe `isInWorldBounds(BlockPos)`).
- **`ThreadedLevelLightEngine.runLightUpdates()`:** lanza `UnsupportedOperationException` en servidor; usar `tryScheduleUpdate()`.
- **`AddPackFindersEvent`:** `GameTestServer.create(...)` activa todos los datapacks descubiertos; filtrar presets opcionales con `GameTestHooks.isGametestServer()`.
- **`EnchantRandomlyFunction.Builder.withEnchantment(...)`:** sobrescribe `options` en cada llamada; usar entradas `LootItem` separadas dentro del mismo `LootPool`.
- **`StreamCodec.composite(...)`:** máximo 6 campos; usar `StreamCodec` explícito para payloads mayores.

## Referencias Oficiales 1.21.1

- Documentación 1.21.1: `https://docs.neoforged.net/docs/1.21.1/`
- Ítems 1.21.1: `https://docs.neoforged.net/docs/1.21.1/items/`
- Networking Payloads 1.21.1: `https://docs.neoforged.net/docs/1.21.1/networking/payload/`
- Recursos y DataGen 1.21.1: `https://docs.neoforged.net/docs/1.21.1/resources/`
- Eventos 1.21.1: `https://docs.neoforged.net/docs/1.21.1/concepts/events/`
