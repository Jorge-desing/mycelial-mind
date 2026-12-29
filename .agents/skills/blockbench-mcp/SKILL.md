---
name: blockbench-mcp
description: >-
  ACTIVA cuando diseñes, edites, inspecciones o exportes modelos 3D, rigs,
  animaciones, UVs, texturas PBR o partículas mediante los servidores MCP
  `blockbench` (HTTP localhost:3000/bb-mcp) o `blockbench-headless` (stdio)
  integrados con Mycelial Mind (NeoForge 1.21.1, model_studio, texture_studio).
---

# Blockbench MCP (Mycelial Mind · 1.21.1 / NeoForge)

Skill consolidada y adaptada desde `jasonjgardner/blockbench-mcp-project` para operar Blockbench vía MCP (`blockbench` en escritorio o `blockbench-headless` vía `npx`) respetando el pipeline de activos de **Mycelial Mind**.

## 1. Servidores MCP Disponibles

- **`blockbench` (HTTP `http://localhost:3000/bb-mcp`):** conecta con una instancia abierta de Blockbench Desktop que tenga activo `blockbench-mcp-plugin`. Ideal para vista previa en vivo, inspección visual y capturas.
- **`blockbench-headless` (stdio vía `npx -y https://github.com/jasonjgardner/blockbench-mcp-plugin/archive/refs/tags/v1.11.0.tar.gz`):** ejecuta herramientas MCP sin abrir Blockbench Desktop. Ideal para generación, inspección o exportación automatizada desde el agente.

## 2. Descubrimiento Obligatorio Antes de Editar

Antes de crear o modificar geometría, texturas o animaciones en Blockbench:

1. Llama a `get_capabilities(include_tools=true)` para descubrir el formato activo, las herramientas registradas y las capacidades reales del servidor (`pbr`, animación, formatos de exportación).
2. Llama a `list_modes` para confirmar el modo actual (`edit`, `paint`, `animate`).
3. No asumas el resultado por el texto de éxito de una herramienta: inspecciona la estructura, UVs, texturas o exportación resultante.

## 3. Frontera con los Studios de Mycelial Mind

Blockbench MCP es un **complemento interactivo y de prototipado/inspección** para el pipeline de activos del mod; no sustituye los contratos verificados de Mycelial Mind:

- **Modelos Java 3D de bloques e ítems (`models/{block,item}/*.json`) en MC 1.21.1:** al exportar con `bbmodel_export_java_block`, pasa siempre `version: "1.9.0"`, `export_groups: false` y `export_pivots: false`, y normaliza el JSON resultante para 1.21.1: elimina `format_version`, añade `"parent": "minecraft:block/block"` en bloques (o bloque `"display"` handheld/relic en ítems), mapea todas las texturas a `"mycelialmind:{block,item}/<nombre>"` e incluye `"particle"`. En ítems cuyo PNG 2D tenga borde transparente, usa texturas opacas de bloque para las caras 3D y conserva `"particle": "mycelialmind:item/<item>"`. Al promover un ítem 2D a 3D en `src/main/resources/`, retíralo de `MycelialItemModelProvider.java` y ejecuta `runData` para limpiar el JSON obsoleto de `src/generated/resources/`. Todo bloque no cúbico debe llevar `.noOcclusion()` en `ModBlocks.java` y, salvo requisito explícito de colisión completa, un `VoxelShape` acorde.
- **Modelos Java 3D de entidades (`client/model/*.java`) y `uv_manifest.json`:** la fuente canónica del mod sigue siendo `../mycelial-model-studio/SKILL.md` (`scripts/model_studio/`). Usa Blockbench MCP para prototipar siluetas, validar pivotes/articulaciones o editar modelos `.json` de bloques/ítems en `src/main/resources/assets/mycelialmind/models/{block,item}/`.
- **Texturas HD pixel-art y mapas LabPBR (`_n.png`, `_s.png`):** tras pintar o iterar en Blockbench, valida paridad y mapas LabPBR con `../mycelial-texture-studio/SKILL.md` (`run_texture_studio(check_only=True)`).
- **Partículas in-game:** Minecraft Java `1.21.1` no ejecuta partículas Bedrock/Snowstorm directamente; usa Blockbench MCP solo para bocetar trayectorias o emisores, y traslada la implementación final a `../mycelial-particle-studio/SKILL.md` (`ModParticles` + `client/particle/`).
- **Prohibido editar `src/generated/resources/` a mano:** los `blockstates` y modelos boilerplate generados provienen de `ModDataGenerators` (`runData`).

## 4. Referencias Temáticas

- [references/modeling-and-animation.md](references/modeling-and-animation.md): presupuesto de cubos/caras, pivotes rígidos compatibles con Java `EntityModel`, grupos/huesos, keyframes y exportación Java Block/Item (`java_block`) o Modded Entity (`modded_entity`).
- [references/textures-pbr-and-particles.md](references/textures-pbr-and-particles.md): planificación UV, pintura procedural, adaptación a LabPBR (`_n`/`_s`), flipbooks `.mcmeta` y traducción de conceptos de partículas Snowstorm a Java 1.21.1.

## 5. CodeMode y Verificación (DoD)

Tras exportar o modificar modelos/texturas desde Blockbench hacia `src/main/resources/assets/mycelialmind/`:

- Ejecuta `await call_tool("run_skill_dod", {"skill_name": "blockbench-mcp"})` (verifica `audit_mod_assets` y `get_uv_manifest`).
- Si tocaste modelos de entidades o bloques/ítems visibles, valida con `run_model_studio(check_only=True)` y `run_texture_studio(check_only=True)`.
