# Mycelial Mind

[![Verify Mycelial Mind](https://github.com/Jorge-desing/mycelial-mind/actions/workflows/verify.yml/badge.svg)](https://github.com/Jorge-desing/mycelial-mind/actions/workflows/verify.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-brightgreen)
![NeoForge 21.1.267](https://img.shields.io/badge/NeoForge-21.1.267-orange)

**Mycelial Mind** (`mycelialmind`) es un mod para **Minecraft 1.21.1** (**NeoForge 21.1.267**) sobre un organismo micelial subterráneo adaptativo que observa tus tácticas de combate y defensa, aprende de ellas en tiempo real y hace evolucionar a sus criaturas, su red neuronal y su territorio.

> **Objetivo y filosofía de diseño:** Mantener intacta la esencia del organismo micelial adaptativo y llevar cada evolución hacia **iniciativas inéditas, sistémicas e irrepetibles que ningún otro mod tenga** — evitando mecánicas genéricas de infección o escalados planos a favor de neuroplasticidad territorial, causalidad ecológica viva, manipulación sensorial/simbiótica y contrajuego emergente.

> **Versión actual:** `2.5.0` · **Minecraft:** `1.21.1` · **Loader:** NeoForge `21.1.267` · **Java:** `21` · **Mappings & Mixin:** ParchmentMC `2024.11.17` · Mixin `0.8.7` + MixinExtras `0.5.5` (`mycelialmind.mixins.json`: `LivingEntityMixin`, `EntityMixin`, `MonsterMixin`, `FoodDataMixin` `@WrapOperation`, accessors common y 10 mixins/accessors exclusivos de cliente `MinecraftMixin`, `LightTextureMixin`, `GuiHeartTypeMixin`, `GuiFoodMixin`, `EntityColorMixin`, `LivingEntityRendererMixin`, `MusicManagerMixin`, `ChannelAccessor`, `SoundManagerAccessor`, `SoundEngineAccessor`) · **Dependencias externas:** Ninguna (motor nativo `HiveBrain` + librerías Java open source embebidas vía Jar-in-Jar: `Caffeine 3.2.0`, `JGraphT 1.5.3`, `RoaringBitmap 1.6.30`, `Commons Statistics 1.3`, `Bucket4j 8.22.0`) · **Licencia:** `MIT` · **Autor:** `Alex`

---

## Descripción general

A diferencia de los enemigos estáticos tradicionales, la **Mente Colmena** (*Hive Mind*) registra cómo luchas en cada dimensión (cuerpo a cuerpo, proyectiles, fuego, explosiones o magia) y responde de forma global:

- **Memoria, Evolución y Ventana de Contra-Adaptación:** Cada tipo de daño alimenta los estímulos de la Colmena y eleva el nivel de amenaza (`0–100%`), progresando por 4 actos (`DORMANT`, `AWAKENED`, `ADAPTIVE`, `OVERMIND`). Las criaturas desbloquean rasgos defensivos de **Nivel 1**, comportamientos tácticos de **Nivel 2**, **sinergias de élite**, **Ventana de Contra-Adaptación** (`AdaptationCounterWindow`, rompiendo bloqueos de rasgo al alternar `StimulusType`) y contra-adaptaciones a hábitos del jugador (`HabitTelemetryTracker`), con memoria volátil en nodos enemigos purgable en `VolatileEngramItem` y señuelos/injertos pavlovianos (`FalseEngramInjectorItem`).
- **Memoria Epigenética por Chunk, Circuito Neuro-Epigenético, Señales Hifales y Endgame Integrado (`v2.3.0`–`v2.5.0`):** `ModAttachments.CHUNK_EPIGENETICS` (`ChunkEpigeneticsData`) registra saturación de esporas y trauma de purificación por chunk, habilitando cicatrices cauterizadas, **Eco de Cauterización**, **Resonancia Simbiótica de Colonia** (`ColonySymbioticResonance`), el **Circuito Neuro-Epigenético** (`v2.3.0`), la **Guerra de Señales Nerviosas Hifales** (`v2.4.0`: dialectos amortiguan hebras 3D con pulido visual Verlet en `16m`, cosecha en colonia, **Engaño Pavloviano** acotado y superficies de bloque dedicadas) y el **Endgame Integrado** (`v2.5.0`: Ciclos `HiveCycleDirector` y Expediciones `PostMatriarchExpeditionDirector` acoplados a cicatrices/saturación de chunks con **Contra-Pulso Epigenético**, metabolismo floral en Homeostasis y bono acotado de Síntesis de Ciclo con anti-cheese).
- **IA Táctica, Campo Vivo y Motor Nativo `HiveBrain`:** Las unidades coordinan escuadrones mediante doctrinas (`HiveDoctrine`), mapa de influencia `16x16` (`HiveInfluenceMap`), árbol táctico nativo `HiveBehaviorTree` (`HiveTacticalTree`), flujo `FastNoiseLite`, evaluación de utilidad, perfiles nativos `HiveBrain` sin Access Transformers (sensores, compuestos y comportamientos tácticos) y hooks Mixin/MixinExtras con reglas anti-cheese, terraformación efímera, memoria de zonas letales y necrófagos de campo.
- **Guerra Civil Sináptica, Diplomacia Química, Simbiosis y Bio-Forja:** Las cepas rivalizan bajo cisma (`ORTHODOX`/`AMBER`/`CRIMSON` con daño de proyectiles ácidos entre cepas rivales), el jugador gestiona reputación (`PlayerDiplomacyData`), escoltas temporales (`QuorumSealItem` / `AlliedEscortSavedData`), mutágenos simbióticos con atributos sincronizados (`SymbiosisAttributeSync`), injertos de nodos `SYMBIOTIC` (`SynapticGraftItem`) y crianza de `MycelialChimeraEntity` (`ChimeraOwnershipSavedData`).
- **Evolución de Unidades:** Las criaturas pueden nacer o ser promovidas en vivo a rangos `BASE`, `MUTATED` y `ELITE`, con cambios de escala, estadísticas, efectos visuales y botín adaptativo multi-pool.
- **Red Sináptica y Territorio:** El micelio se propaga y se articula mediante nodos interconectados (`mycelial_node`, `incubator_node`, `sentinel_node`) que refuerzan a las tropas y maduran de forma autónoma.
- **Marea Fúngica y Jefes:** Al alcanzar niveles altos de amenaza se desencadena la **Marea Fúngica**, acompañada por el mini-jefe **Spore Behemoth** y los encuentros de jefe contra el **Hive Core** y la **Apex Matriarch** (cuya derrota activa **Remisión Post-Matriarca** entre dimensiones).
- **Contraofensiva, Biotecnología, Energía FE y Arsenal:**
  - **Contención y defensa:** Protege tu base con **Pilones de Purificación** (`purification_pylon`), **Torretas de Purificación** mejorables (`Tier 1 -> 3`) —ambos compatibles con entrada conservadora de energía FE (`Capabilities.EnergyStorage.BLOCK`)— y **Drones Purificadores** aliados (`purifier_drone`).
  - **Análisis y Códice:** Usa el **Bio-Escáner** (`bio_scanner`, con visión sináptica 3D) para consultar el HUD, inspeccionar bloques/entidades y abrir el Códice con radar territorial 2D, mapa de calor homeostático y compatibilidad opcional JEI/EMI/Jade/The One Probe/JourneyMap/Create/Farmer's Delight/Curios/KubeJS/Epic Fight/PneumaticCraft/Actually Additions/Silent Gear/Cold Sweat/AE2/Mekanism/Integrated Dynamics/Immersive Engineering.
  - **Arsenal evolutivo:** Extrae muestras genéticas con `bio_extractor`, sintetiza en la **Mesa de Investigación Sináptica** (`synaptic_research_bench`, vía `DataMapEntryIngredient` e `ICondition`), evoluciona la **Armadura de Quitina** (`BASE -> MUTATED -> ELITE` en yunque y con atributos dinámicos `ModAttributes`) y empuña `symbiotic_blade`, `enzyme_lance`, `neutralizing_spore_launcher`, `purifier_grenade` y `synaptic_suppressor`.
- **Exploración y Homeostasis Dimensional (`mycelialmind:deep_mycelium`):** Descubre brotes miceliales, colmenas de superficie y el santuario `hive_sanctum` en el Overworld, y cruza mediante `mycelial_rift` a `deep_mycelium`, una dimensión viva con homeostasis por chunk (`STABLE`/`IRRITATED`/`IMMUNE_RESPONSE`), sensibilización antigénica, difusión inflamatoria, lluvia ácida enzimática, `AntibodyCystBlock` y patrullas leucocitarias.
- **Idiomas:** Localización completa bilingüe (`en_us` / `es_es`, 2397 claves sincronizadas por idioma), logros, `PermissionAPI` para `/mycelial` y recetas integradas.

---

## Requisitos

- **Minecraft:** `1.21.1` (`[1.21.1, 1.22)`)
- **NeoForge:** `21.1.267` (rango compatible `[21.1.0,)`)
- **Java:** JDK `21` (para compilación y entorno de desarrollo)

---

## Compatibilidad opcional con otros mods

Versiones probadas en servidor con Minecraft 1.21.1 y NeoForge 21.1.267: Curios 9.6.0, Create 6.0.10 y Farmer’s Delight 1.3.4.

- **Curios API** permite equipar el bioescáner en el cinturón para consultar el HUD y abrir el Códice con `K`. El pulso y la inspección mediante clic derecho requieren sostener el escáner.
- **JourneyMap API** renderiza en el minimapa y mapa completo los perímetros de Pilones de Purificación (activos/ahogados), Nodos Sinápticos y chunks inflamados de `deep_mycelium` (configurable en `[integrations].journeymapOverlaysEnabled`).
- **The One Probe** y **Jade** muestran telemetría localizada en vivo de nodos sinápticos, pilones, torretas, banco sináptico, nexo soberano y criaturas (respetando el camuflaje de `SynapticMimicEntity`).
- **KubeJS** expone el binding global `MycelialMind` (`getThreat`, `setThreat`, `addStimulus`, `hasTrait`, `isProtected`, `getHomeostasisStress`, `suppressHive`, `resetHive`, etc.) para scripts de modpacks.
- **Create** permite cortar piedra micelial en ladrillos de arco (`arch_brick`), ladrillos de arco en pilares de quitina (`chitin_pillar`) y placas de quitina en celosías bioquitinosas (`bio_chitin_lattice`) en la sierra mecánica (`3` recetas `stonecut_*`), siempre que su opción de recetas de cortapiedras esté activada (expuestas también en EMI standalone mediante `CreateSawEmiCompat`).
- **Farmer’s Delight** permite cortar un zarcillo micelial con un cuchillo en la tabla de cortar para obtener una biomasa micelial.

### Optional mod compatibility

Server-tested versions on Minecraft 1.21.1 and NeoForge 21.1.267: Curios 9.6.0, Create 6.0.10 and Farmer’s Delight 1.3.4.

- **Curios API** lets you equip the bio-scanner in the belt slot to view its HUD and open the Codex with `K`. Hold the scanner to use its pulse and right-click inspections.
- **JourneyMap API** draws Purification Pylon perimeters (active/smothered), Synaptic Nodes, and inflamed `deep_mycelium` chunks on the minimap and fullscreen map (toggleable via `[integrations].journeymapOverlaysEnabled`).
- **The One Probe** & **Jade** expose localized live block and entity telemetry across nodes, pylons, turrets, benches, Sovereign Nexus colonies, and Hive entities (respecting `SynapticMimicEntity` spoofing).
- **KubeJS** registers the global `MycelialMind` script binding (`getThreat`, `setThreat`, `addStimulus`, `hasTrait`, `isProtected`, `getHomeostasisStress`, `suppressHive`, `resetHive`, etc.) for modpack automation.
- **Create** can cut mycelial stone into arch bricks, arch bricks into chitin pillars, and chitin plates into bio-chitin lattice on the mechanical saw (`3` `stonecut_*` recipes) when stonecutting recipes are enabled in Create's configuration (also surfaced in standalone EMI via `CreateSawEmiCompat`).
- **Farmer’s Delight** lets you cut a mycelial tendril with a knife on the cutting board to obtain one mycelial biomass.

---

## Compilación y ejecución (Desarrollo)

Desde la raíz del proyecto:

```powershell
# Compilar el mod
.\gradlew.bat build

# Lanzar cliente de desarrollo
.\gradlew.bat runClient

# Lanzar servidor dedicado de pruebas
.\gradlew.bat runServer

# Ejecutar pruebas automatizadas (@GameTest)
.\gradlew.bat runGameTestServer -PisolatedGameTests=true

# Ejecutar pruebas unitarias y de mutación
.\gradlew.bat test pitest

# Pipeline completo (build, datagen, GameTests, smoke RCON y regresión visual)
.\scripts\Verify-Mod.ps1 -IncludeServerSmoke -IncludeVisualSmoke
```

El paquete listo para distribución se genera bajo [`dist/`](dist/mycelialmind-2.5.0-mc1.21.1-neoforge/) (`mycelialmind-2.5.0.jar` standalone sin dependencias externas obligatorias, hash SHA-256 verificado en `INSTALACION.txt` y empaquetado en `dist/mycelialmind-2.5.0-mc1.21.1-neoforge.zip`).

Dentro del juego (con permisos de operador) están disponibles comandos de diagnóstico y prueba bajo `/mycelial` (`status`, `reset`, `stimulus`, `symbiosis`, `diplomacy`, `schism`, `habits`, `homeostasis`, `verify`, `worldgen audit`).

---

## Documentación técnica del repositorio

- [AGENTS.md](AGENTS.md) — Reglas obligatorias e instrucciones de inicio para agentes.
- [docs/project-context.md](docs/project-context.md) — Arquitectura, inventario de contenido y estado del proyecto.
- [MEMORY.md](MEMORY.md) — Bitácora cronológica de desarrollo y verificaciones (`append-only`).
- [docs/codex/CODICE_MICELIAL.md](docs/codex/CODICE_MICELIAL.md) — Códice enciclopédico completo de **Mycelial Mind v2.5.0** (12 capítulos, 62 entradas, 268 páginas).
- [docs/codex/INTEGRACION_LIBRO_JUEGO.md](docs/codex/INTEGRACION_LIBRO_JUEGO.md) — Guía de integración del libro en Minecraft (`Native`, `Modonomicon 1.123.1` y `Vanilla written_book`).
- [scripts/mcp/README.md](scripts/mcp/README.md) — Documentación del servidor MCP `mycelial-mind-dev` (FastMCP `CodeMode`) para auditoría, Gradle, JFR, MC Pilot y control en vivo.
