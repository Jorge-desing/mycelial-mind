# Banco Oficial de Referencia Visual (`docs/media/v2.5.0/`)

Estas `4` imágenes voxel `16:9` (`1344x756`) sirven como **referencia visual oficial (*look-dev*)** para la creación o recreación de bloques, armaduras, ítems y criaturas de **Mycelial Mind** (además de su uso en releases de GitHub, Modrinth y CurseForge).

> **Regla de pipeline:** Ninguna imagen de este directorio se copia directamente a `src/main/resources/assets/mycelialmind/textures/`. Toda implementación in-game se traduce al pipeline procedural determinista en `scripts/model_studio/` y `scripts/texture_studio/` (Oklab + LabPBR 1.3 `_n`/`_s`).

| Archivo | Dominio de Referencia | Activos del Mod Representados |
| --- | --- | --- |
| [release-banner-v2-5-0.png](release-banner-v2-5-0.png) | Bloques subterráneos, iluminación y red sináptica | `mycelial_stone`, `creeping_mycelium`, `purification_pylon`, `purification_turret`, `mycelial_node`, `spore_bulb`, `bioluminescent_mycelial_cap` |
| [spotlight-hive-mind.png](spotlight-hive-mind.png) | Armaduras, armas, herramientas y mobs de combate | `Chitin Armor` (set completo), `Enzyme Lance`, `Bio-Scanner`, `Chitin Brute`, `Sporeling`, `Mycelial Stalker` |
| [spotlight-homeostasis.png](spotlight-homeostasis.png) | Dimensión `deep_mycelium` y homeostasis inmune | `antibody_cyst`, `spore_vent`, `purification_pylon`, `Purifier Drone` |
| [spotlight-sovereign-colony.png](spotlight-sovereign-colony.png) | Colonia Soberana, castas y arquitectura | `sovereign_nexus`, `synaptic_research_bench`, `chitin_pillar`, `Sovereign Command Staff`, `Colony Symbiont` |
