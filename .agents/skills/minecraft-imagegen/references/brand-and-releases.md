# Marca Visual, Actos y Releases (Mycelial Mind)

Usa esta guía al diseñar arte promocional, banners de lanzamiento, portadas o conceptos *look-dev* para futuras funciones y versiones de **Mycelial Mind**.

## 1. Identidad Visual por Acto y Subsistemas

| Acto / Subsistema | Atmósfera y Paleta | Sujetos Heroicos y Motivos Vivos |
| --- | --- | --- |
| **Acto I (`DORMANT` -> `AWAKENED`)** | Pizarra/obsidiana subterránea (`#0B1117`), acentos bioluminiscentes esmeralda y resina ámbar | `bio_scanner`, brotes iniciales, `hive_altar`, cavernas húmedas con esporas latentes |
| **Acto II (`ADAPTIVE`)** | Contraste bio-orgánico + cobre/amatista *purifier-tech* (`#FF9B71` coral / cian purificador) | Red sináptica, `SynapticResearchBench`, `purification_pylon`, simbiosis táctica |
| **Acto III (`OVERMIND` / `deep_mycelium`)** | Obsidiana profunda, bruma bioluminiscente verde/cian/ámbar y violeta **localizado** (nunca baño púrpura genérico) | `ApexMatriarch`, `antibody_cyst`, homeostasis inmune, `twisted_citadel` |
| **Post-Matriarca (Colonia Soberana, Dialectos, Ciclos, Expediciones)** | Quitina oscura con acentos diferenciados de las 5 castas (`esmeralda`, `ámbar`, `aguamarina`, `violeta`, `carmesí`) | `sovereign_nexus`, `colony_symbiont`, dialéctica química, portales de expedición |

## 2. Entregables de Releases y Expansiones (`docs/releasing.md`)

El repositorio publica actualmente hacia **GitHub Releases (`Jorge-desing/mycelial-mind`)** vía `.github/workflows/release.yml` / `publishMods`, y deja lista la estética para futuras fichas en **Modrinth** y **CurseForge**:

1. **Logo / Icono del Mod (`src/main/resources/mycelialmind_logo.png`):**
   - `256x256`, composición cuadrada de alto contraste legible a `64x64`.
   - Cualquier reemplazo definitivo debe verificarse visualmente y con `audit_mod_assets` vía `CodeMode`.
2. **Release Banner (`1920x1080` o `16:9`):**
   - Escena heroica de la expansión o función inédita (p. ej. nueva mecánica de Colmena/Colonia + contrajuego diegético del jugador).
   - Espacio negativo oscuro (`#0B1117`) en un lateral para superponer título/versión (`v2.x`) sin tapar el sujeto.
3. **Feature Spotlight Cards (para changelog / README / Modrinth):**
   - Un único concepto protagonista por tarjeta, evitando texto incrustado pequeño o *collage* saturado.
4. **Hojas Look-Dev de Futuras Criaturas / Bloques / Biomas:**
   - Vista plana, frontal y con iluminación neutra para traducir después a `scripts/model_studio/` y `scripts/texture_studio/` (nunca copiar el render IA directo a `textures/`).

## 3. Banco Activo de Referencia Visual (`docs/media/v2.5.0/`) y Originalidad

El directorio `docs/media/v2.5.0/` (`README.md` + 4 PNGs `1344x756` voxel) actúa como **referencia visual oficial (*look-dev*)** para la creación o recreación de nuevos bloques, armaduras, ítems y mobs en `scripts/model_studio/` y `scripts/texture_studio/`.

Alineado con `.agents/rules/mod-vision-and-originality.md`:
- Rechaza clichés genéricos de "plaga púrpura" o cristales sculk repetidos.
- Muestra siempre la **tensión simbiótica y biotecnológica** propia de Mycelial Mind (organismo nervioso adaptativo frente a instrumentación purificadora).
