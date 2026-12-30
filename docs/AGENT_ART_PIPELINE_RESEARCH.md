# Investigación Web: Skills, Técnicas y Utilidades para Diseño de Modelos y Texturas con Agentes

> Fecha: `2026-12-30` · Ámbito: **Mycelial Mind** (`Minecraft 1.21.1` / `NeoForge 21.1.267`) · Criterio: 100% gratuito, *open source* o local.

Este informe compara los ecosistemas, servidores MCP, *skills* y técnicas procedurales disponibles en la web para diseño de modelos 3D, texturas pixel-art/PBR y animación asistida por agentes, contrastándolos con el pipeline ya implementado en **Mycelial Mind** (`model_studio`, `texture_studio`, `particle_studio`, `sound_studio`, `blockbench-mcp` y `minecraft-imagegen`).

---

## 1. Línea Base Actual de Mycelial Mind (Lo que ya cubrimos o superamos)

Antes de adoptar cualquier herramienta externa conviene evitar duplicidades. Nuestro pipeline actual ya integra de serie:

| Área | Implementación actual en el repo | Qué ya resuelve |
| --- | --- | --- |
| **Modelado 3D y Rigs** | `scripts/model_studio/` (`model_defs.py`, `legendary_upgrades.py`, `block_item_3d.py`, `entity_specs.py`, `metrics.py`) | `20` `*Model.java`, `94` `.bbmodel`, `13` atlas `64×64`, presupuestos por tier/fase, tests de conectividad/barrido y contact sheets de 6 vistas (`render_bbmodel_sheets.py`). |
| **Blockbench MCP** | `blockbench` Desktop (`v1.11.0`, `localhost:3000/bb-mcp`) + `blockbench-headless` + `9` herramientas en `CodeMode` | Inspección visual real, exportación `java_block` normalizada a `1.21.1`, validación de pivotes/animaciones y apertura selectiva de capas `MUTATED`/`ELITE`. |
| **Color y Síntesis Procedural** | `scripts/texture_studio/` (`palette_oklab.py`, `sdf_engine.py`, `icon_language.py`) | Rampas **Oklab de 8 pasos** con *hue-shifting*, **Scharr 3×3**, Frangi, Meijering, Sato, **WFC**, `poisson_disc_toroidal`, `IconCanvas` v2 y cero *pillow shading*. |
| **Mapas PBR (Minecraft)** | `channels_to_labpbr_s` / `compute_height_normals` | Exportación **LabPBR 1.3** (`_n.png`/`_s.png`), separación real de porosidad (`0..64`) frente a SSS (`65..255`) y metales (`230..254`). |
| **Cobertura de Activos** | `blocks.py`, `items.py`, `entity_skins.py`, `gui.py`, `reclaimed_blooms.py` | `43` texturas de bloque (`11` flipbooks), `42` iconos (`10` animados), `20` perfiles `EntitySkin` + `5` castas de `colony_symbiont`, `4` atlas GUI evolutivos (`256×256`). |
| **Arte Conceptual** | `minecraft-imagegen` + `docs/media/v2.5.0/` | Banco de referencia visual para siluetas, contraste, banners y *look-dev*. |

> **Conclusión de línea base:** no aporta valor instalar plugins genéricos de "Blockbench básico" ni generadores raster sin control de grilla. El valor real está en **herramientas complementarias**, **técnicas de extracción/cuantización** y **flujos de *baking* y validación de resource packs**.

---

## 2. Comparativa de Herramientas, MCP Servers y Skills en la Web

| Herramienta / Repo | Categoría | Licencia / Costo | Estado vs Mycelial Mind | Aporte real no redundante |
| --- | --- | --- | --- | --- |
| **`sosadly/blockbench-mcp`** / **`enfpdev/blockbench-mcp`** | MCP Blockbench | Open Source (GitHub) | Ya cubierto por `blockbench` (`v1.11.0`) + `blockbench-headless` | Ninguno crítico; nuestro flujo ya incluye exportación `1.21.1` y 9 tools `CodeMode`. |
| **`MaterialPilot` / `graysonchalmers/Tool-MaterialMaker-MCP`** | MCP **Material Maker** (`.ptex` procedural) | Open Source / Local | **Nuevo (complementario)** | Permite a agentes editar grafos de nodos procedurales `.ptex` con *undo* y exportar mapas base/normal/roughness para convertirlos a **LabPBR 1.3**. Ideal para materiales orgánicos complejos (quitina fracturada, corteza volcánica, piedra sedimentaria). |
| **`willibrandon/pixel-mcp`** | Utilidades pixel-art (análisis y cuantización) | Open Source (GitHub) | **Nuevo (técnicas portables)** | Análisis de imágenes de referencia (extracción de paleta, mapas de brillo, detección de bordes), cuantización (**median cut**, **k-means**, **octree**), *shading* geométrico y *dithering* multipatrón. |
| **`diivi/aseprite-mcp`** / **`letsagents/aseprite-mcp`** / **`SpriteRelay/aseprite-mcp`** | MCP **Aseprite** (CLI headless / Lua / live) | MCP OSS (Aseprite requiere licencia o compilar fuente) | **Parcialmente útil** | Flujo de *snapshots*/rollback, *tweens* y hojas de sprites para **flipbooks `.mcmeta`** y **partículas animadas** en `particle_studio`. Alternativa 100% libre sin compilación: portar las funciones puras en Python (`Pillow`/`numpy`) dentro de `texture_studio`. |
| **`PoBruno/mcp-blender-agent`** / **`carlosh7/blender-mcp`** / **`trishul-developers/blender-agent-kit`** | MCP **Blender** headless / grafos shader | Open Source / Gratuito | **Nuevo (opcional)** | *Baking* de **Ambient Occlusion (AO)**, mapas de altura/normales desde geometría de alto detalle y validación de color-space (`sRGB` vs `Non-Color`) para prototipos de jefes o bloques complejos antes de voxelizarlos a Blockbench. |
| **`jayzone80/BlendingSubstances`** | Editor PBR en texto (`.bsub`) + hot-reload Blender | Open Source | **Referencia técnica** | Formato declarativo en texto plano editable por LLM con recarga en vivo; buen patrón para describir recetas de materiales procedurales versionables en Git. |
| **`Jahrome907/minecraft-agent-skills` → `minecraft-resource-pack`** | Skill Markdown (`SKILL.md`) | Open Source (GitHub) | **Nuevo (complementario)** | Convenciones de *resource packs* vanilla/OptiFine, fuentes (`font/`), shaders core, `blockstates` y jerarquías JSON. Complementa `mycelial-model-studio` y `mycelial-texture-studio` sin tocar los Studios Python. |

### Alerta de Seguridad (`skills.sh`)
> [!WARNING]
> En diciembre de 2026 se documentó la campaña de cadena de suministro *LeaderboardCoup* en el directorio `skills.sh` (paquetes clonados/suplantadores en rankings). **Regla operativa para Mycelial Mind:** nunca ejecutar instaladores ciegos desde rankings de `skills.sh` en Windows; inspeccionar siempre el repositorio GitHub fuente exacto (ej. `Jahrome907/minecraft-agent-skills`), revisar el contenido de `SKILL.md` y cualquier script antes de copiarlo a `.agents/skills/`.

---

## 3. Técnicas Procedurales de Alto Impacto (Para Portar en Python sin Nuevas Dependencias Pesadas)

Estas técnicas aparecieron repetidamente en la literatura y repositorios de *agent-driven pixel art* y complementan directamente `scripts/texture_studio/` y `scripts/particle_studio/`:

1. **Extracción guiada desde referencias (`docs/media/v2.5.0/` → `texture_studio`)**
   - Extraer paletas dominantes en **Oklab** (usando *k-means* o *octree*), mapas de luminancia/borde (Sobel/Scharr) y proporciones de silueta a partir de *look-dev* aprobados de `minecraft-imagegen`.
   - Beneficio: mantiene fidelidad cromática entre el arte conceptual y los atlas `16×16` / `256×256` / `512×512`.

2. **Cuantización y rampas con *hue-shifting* adaptativo**
   - Combinar la rampa Oklab de 8 pasos actual con un **filtro de posterización consciente de croma** (elevar ligeramente la saturación en tonos medios-oscuros para evitar grises muertos) y cuantización *median-cut*/*octree* al derivar variantes desde imágenes de referencia.

3. **Etiquetado semántico de material por clúster para LabPBR 1.3**
   - Asignar propiedades LabPBR (porosidad, SSS, `metal_id` `230..254`, emisivo y suavidad) mediante **reglas de clasificación por clúster** (quitina vs hueso vs metal vs esporas bioluminiscentes) cuando se importan texturas pintadas a mano en Blockbench.

4. **Normales discretas escalonadas ("Crisp Pixel Bevel")**
   - Asegurar que cualquier mapa normal convertido desde una referencia externa pase por un cuantizado discreto por téxel (sin *blur* gaussiano) para preservar el bisel característico de pixel-art HD en shaders Iris/Oculus.

5. **Validación de espacio de color (`sRGB` vs `Non-Color`) y *Scale-Lock***
   - Adoptar la regla de los *agent kits* de Blender: añadir un chequeo automatizado que garantice que mapas `_n.png` y `_s.png` no sufran conversiones gamma/sRGB accidentales y que el rango `[0..255]` respete LabPBR 1.3 (especialmente evitando `metal_id = 255` inválido).

---

## 4. Plan Priorizado de Adopción (100% Gratuito / Local)

| Prioridad | Estado | Acción concreta | Esfuerzo | Beneficio |
| --- | --- | --- | --- | --- |
| **P1** | **COMPLETADO** (`bd747ccf` / `813c1a65` / `17f2d76b`) | `scripts/texture_studio/reference_analyzer.py` (`kmeans`/`median_cut`/`octree` en Oklab, `bayer4`/`floyd`, Scharr 3×3, CLI `--analyze-ref`, `reference_palette_audit.json` + `reference_swatch_sheet.png`). | Bajo | Alinea `docs/media/v2.5.0/` con `PALETTES` de `texture_studio`. |
| **P2** | **COMPLETADO** (`bd747ccf` / `813c1a65` / `17f2d76b`) | `scripts/texture_studio/labpbr_tools.py` (`pack_labpbr_from_albedo`, `validate_labpbr_directory`, `Non-Color` `sRGB`/`gAMA`, CLI `--pack-pbr`, guardia de **cobertura 100% difusa** con `171` pares en `--check --pbr`). | Bajo–Medio | Validación y empaquetado LabPBR 1.3 automático sin pérdida de nitidez. |
| **P3** | **COMPLETADO** | Reglas `1.21.1` de `minecraft-resource-pack` (`Jahrome907/minecraft-agent-skills`) auditadas directamente desde GitHub e integradas en `.agents/skills/mycelial-texture-studio/SKILL.md` (§4: `pack_format: 34`, `atlases/`, `font/`, frontera Iris/OptiFine, `.png.mcmeta`) sin crear una skill redundante. | Bajo | Cierra el único hueco de contrato de resource pack sin duplicar skills. |
| **P4** | **COMPLETADO** | Conversor estándar PBR → **LabPBR 1.3** (`labpbr_tools.py`, flags `--convert-pbr`, `--out-prefix`, `--pbr-size`, `--flip-green` en `build_textures.py`) + puente headless **Material Maker 1.8** (`material_maker_bridge.py` + `mm_wait_device.gd` workaround issue #1506 + grafo inicial `materials_ptex/mycelial_chitin_plate.ptex`). | Bajo–Medio | Exportación CLI real verificada (`mm_exit_code=0`, `0` errores/warnings LabPBR 1.3 `16×16`). |
| **P5** | **COMPLETADO** | Puente headless **Blender 4.5** (`scripts/model_studio/blender_baker.py`, detecta `C:\Program Files\Blender Foundation\Blender 4.5\blender.exe` / `BLENDER_EXE` / `PATH`) para importar `.bbmodel` y hornear siluetas + AO ortográfico vía Cycles CPU (`ShaderNodeAmbientOcclusion`). | Medio | Smoke real verificado sobre `spore_behemoth.bbmodel` (`113` cubos base → `256×256` RGBA). |

---

## 5. Integración Bidireccional P4 ↔ P5 ↔ CodeMode (Completada)

- **P5 → P4 (Máscaras 3D Cycles → LabPBR 1.3):** `scripts/model_studio/blender_baker.py` hornea **AO 3D UV (`20/20` entidades)** y **Curvatura 3D UV (`20/20` entidades)** (`ShaderNodeBevel` + `AO` en `scripts/texture_studio/baked_ao/*_{ao,curv}.png`). `entities.py` fusiona AO en `_n.png` (`blend_baked_ao`, incluidas las 5 castas de `colony_symbiont`) y curvatura en suavidad/POM (`blend_baked_curvature`), dejando intacto el albedo vanilla.
- **P4 (Biblioteca Material Maker 1.8 `11/11` `.ptex`):** `material_maker_bridge.py` + `materials_ptex/` → `baked_materials/`: `mycelial_stone`, `mycelial_arch_brick` y `chitin_pillar_top` (albedo Oklab + LabPBR); `reinforced_bio_barrier` y `chitin_pillar_side` (**solo LabPBR `_n`/`_s`** con POM real y máscara emisiva preservada); `mycelial_chitin_plate`, `beveled_obsidian_plate` y `brushed_purifier_metal` (micro-PBR en `atlas_3d.py`); y `boss_behemoth_volcanic_chitin`, `boss_hive_core_astral_gold` y `boss_matriarch_imperial_filigree` (micro-PBR de firma en los 3 jefes en `entities.py`).
- **P4 → P5 (LabPBR 1.3 → Cycles `Principled BSDF` Look-Dev):** `labpbr_tools.py` incorpora `unpack_labpbr_to_standard_pbr` / `unpack_labpbr_files` (centinela emisivo `255 → 0`) para renderizar **6** hojas en `scripts/model_studio/exports/`: `boss_ao_contact_sheet.png`, `entity_ao_contact_sheet.png`, `pbr_lookdev_contact_sheet.png` (`3×3`), `entity_pbr_lookdev_sheet.png` (`5×4`, 20 entidades), `arsenal_pbr_lookdev_sheet.png` (`4×3`, 7 reliquias + 4 armas + `chitin_chestplate`) y **`boss_phases_pbr_lookdev_sheet.png`** (`3×3`, progresión por etapas de los 3 jefes incl. Fase 3 de Hive Core y Ascensión de Matriarch).
- **Orquestador y CodeMode:** `scripts/texture_studio/art_pipeline.py` (`--status`, `--check`, `--bake-p4`, `--bake-p5`, `--full`) y la herramienta FastMCP `run_art_pipeline(mode="check"|"status"|"bake_p4"|"bake_p5"|"full")` unifican auditoría CI-safe y ejecución local completa.

---

## 6. Referencias Verificadas en Esta Sesión

- Blockbench MCP: `github.com/sosadly/blockbench-mcp`, `github.com/enfpdev/blockbench-mcp` (y nuestro plugin activo `jasonjgardner/blockbench-mcp-plugin v1.11.0`).
- Pixel Art / Aseprite MCP: `github.com/willibrandon/pixel-mcp`, `github.com/diivi/aseprite-mcp`, `github.com/letsagents/aseprite-mcp`, `github.com/SpriteRelay/aseprite-mcp`.
- Material Maker / PBR MCP: `github.com/graysonchalmers/Tool-MaterialMaker-MCP`, `MaterialPilot` (MCP Market), `BlendingSubstances` (`.bsub`).
- Blender MCP / Toolkits: `github.com/PoBruno/mcp-blender-agent`, `github.com/carlosh7/blender-mcp`, `github.com/trishul-developers/blender-agent-kit`.
- Minecraft Agent Skills: `github.com/Jahrome907/minecraft-agent-skills` (`minecraft-resource-pack`, `minecraft-imagegen`).
- Seguridad en directorios de skills: aviso sobre *LeaderboardCoup* en `skills.sh` (`snyk.io` / `stepsecurity.io`, diciembre 2026).
