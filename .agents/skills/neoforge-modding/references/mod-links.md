# Índice de Documentación Oficial y Ecosistema NeoForge (1.21.1)

Adaptado desde `chouzz/minecraft-mod-dev` y depurado para **Mycelial Mind** (`Minecraft 1.21.1`, `NeoForge 21.1.267`, `Java 21`, sin Fabric).

## 1. Documentación Oficial de NeoForge

- **NeoForge 1.21.1 (rama activa del proyecto):** https://docs.neoforged.net/docs/1.21.1/gettingstarted/
- **NeoForge Latest (solo referencia futura; no backportear APIs 1.21.2+):** https://docs.neoforged.net/docs/gettingstarted/
- **MixinExtras (`0.5.5`):** https://github.com/LlamaLad7/MixinExtras/wiki

## 2. APIs de Mods Integrados (`compat/*`)

Antes de diseñar una integración opcional nueva, consulta la documentación vigente del mod y aísla siempre el código bajo `com.alex.mycelialmind.compat.<modid>` (`MycelialArchitectureTest` lo exige):

- **JEI (Just Enough Items):** https://github.com/mezz/JustEnoughItems/wiki (registrar `RecipeType` y `IModPlugin` para recetas de la Mesa de Investigación Sináptica).
- **EMI:** https://github.com/emilyploszaj/emi/wiki (`EmiPlugin` y categorías de recetas personalizadas).
- **Jade:** https://snownee.gitbook.io/jade (proveedores de tooltip en bloques/entidades).
- **Curios API:** https://docs.illusivesoulworks.com/curios (ranuras `belt`, `head`, `charm` en `curios/entities/player.json`).
- **Applied Energistics 2 (AE2):** https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/main/API.md (tags `ae2:spatial_blacklist`, `ae2:growth_acceleratable` y API Grid).
- **Create Mod:** https://github.com/Creators-of-Create/Create/wiki (tags `create:non_movable` y recetas de compatibilidad en `recipe/compat/create/`).
- **Mekanism / Compatibilidad por recetas:** recetas condicionales con `neoforge:mod_loaded` en `src/main/resources/data/mycelialmind/recipe/compat/`.

## 3. Protocolo de Consulta Dinámica

Cuando integres una API externa o actualices una dependencia:

1. Verifica las versiones exactas en `gradle.properties` y `build.gradle` antes de buscar ejemplos.
2. Usa búsqueda web o documentación oficial (`docs.neoforged.net/docs/1.21.1/`) para confirmar nombres de registros, `Capabilities` y tags de convención `#c:*` de `1.21.1`.
3. Prefiere tags de convención (`#c:ores`, `#c:ingots`, `#c:tools/melee_weapon`, `#c:mushrooms`) y `DataMaps` antes que dependencias duras de compilación.
