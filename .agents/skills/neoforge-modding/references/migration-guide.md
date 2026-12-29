# Guía de Migración y Refactorización NeoForge (1.21.1+)

Adaptada desde `chouzz/minecraft-mod-dev` y alineada con **Mycelial Mind** (`Minecraft 1.21.1`, `NeoForge 21.1.267`, `ModNetworking v"33"`, `Java 21`).

## 1. Cambios de Paradigma (Código Legado -> NeoForge 1.21.1)

| Concepto legado (1.12 a 1.20.4) | Estándar actual (NeoForge 1.21.1) | Estrategia en Mycelial Mind |
| --- | --- | --- |
| Nombres ofuscados / SRG | Mojang Mappings + Parchment `2024.11.17` | Usar siempre nombres oficiales (`Level`, `BlockPos`, `ServerPlayer`). |
| `TileEntity` / `ITickable` | `BlockEntity` + `BlockEntityTicker` | Sobrescribir `Block#getTicker`, ejecutar lógica solo si `!level.isClientSide()` y llamar `setChanged()`. |
| NBT crudo en `ItemStack` (`getTag`) | `DataComponentType<T>` (`ModDataComponents`) | Definir `Codec` + `StreamCodec`, usar `stack.get(...)` / `stack.set(...)` sin mutar pilas compartidas. |
| Registro directo / `SimpleImpl` | `DeferredRegister` + `CustomPacketPayload` | Registrar en `registry/Mod*.java` y `ModNetworking.onRegisterPayloads` (`versioned("33")`). |
| `@OnlyIn(Dist.CLIENT)` en lógica | Separación estricta de paquetes cliente | Cero imports `net.minecraft.client.*` en clases comunes (`ArchUnit` lo valida); usar `FMLEnvironment.dist == Dist.CLIENT` y `ClientSetup`. |
| JSON escritos a mano | `DataProvider` (`ModDataGenerators`) | Generar en `src/generated/resources/` con `./gradlew runData`; nunca editar archivos generados a mano. |

## 2. Protocolo de Refactorización o Integración

1. **Extracción de lógica pura:** separa cálculos puros y tablas de datos en clases sin dependencias de `Entity`/`Minecraft` para poder cubrirlas con JUnit headless.
2. **Mapeo de APIs 1.21.1:** consulta [mod-links.md](mod-links.md) y [version-contracts.md](version-contracts.md) para no mezclar APIs de `1.21.2+` (`Item.Properties#setId`, `GatherDataEvent.Client`).
3. **Capacidades y compatibilidad:** usa `Capabilities.ItemHandler.BLOCK` (índices locales por cara) y tags de convención `#c:*` / `compat/<modid>/`.
4. **Barrido de patrones legados:** busca `TileEntity`, `ITickable`, `getTagCompound`, `SimpleImpl`, `IInventory` o `@OnlyIn` al migrar utilidades externas.

## 3. Lista de Verificación para Futuros Saltos de Versión (1.21.x+)

1. Actualizar `gradle.properties`, `build.gradle`, Parchment y NeoForge Gradle; resolver cambios de firma en `ModDataGenerators`, `ModNetworking` y `BlockEntityTicker`.
2. Verificar serialización de `DataComponentType` y `SavedData` (`HiveMindSavedData`, `SovereignColonySavedData`) preservando IDs (`ResourceLocation`) para no corromper mundos.
3. Re-ejecutar `./gradlew runData`, `DataGenIntegrityTest`, `MycelialArchitectureTest` y la batería completa de `@GameTest`.
4. Revisar dependencias opcionales en `compat/*` (`JEI`, `EMI`, `Jade`, `Curios`, `Create`, `AE2`) y validar en cliente/servidor aislado la ausencia de `ClassNotFoundException` o `NoSuchMethodError`.
