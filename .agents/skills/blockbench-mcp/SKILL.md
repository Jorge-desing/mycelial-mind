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

## 1. Servidores MCP Disponibles (Blockbench Desktop por defecto)

- **Por defecto (`blockbench`, HTTP `http://localhost:3000/bb-mcp`):** conecta con la instancia abierta de **Blockbench Desktop (`5.2.4`)** con `MCP Server` (`v1.11.0`, `%APPDATA%\Blockbench\plugins\mcp.js`) activo. Úsalo siempre primero para inspección visual real (`capture_app_screenshot`, `Preview.selected.canvas.toDataURL`), edición interactiva y verificación de siluetas/animaciones en vivo.
  - **Nota HTTP Windows (`v1.11.0`):** si necesitas consultar `http://127.0.0.1:3000/bb-mcp` desde Python fuera del cliente MCP, usa socket TCP crudo (no `urllib`/`http.client`), ya que la respuesta puede incluir cabecera `Transfer-Encoding: chunked` sobre cuerpo JSON sin prefijos de tamaño.
- **Fallback / batch (`blockbench-headless`, stdio vía `npx -y https://github.com/jasonjgardner/blockbench-mcp-plugin/archive/refs/tags/v1.11.0.tar.gz`):** úsalo únicamente cuando Blockbench Desktop no esté abierto o para validaciones/renders por lotes (`bbmodel_validate`, `bbmodel_validate_animations`, `render_bbmodel_sheets.py`).
- **Ciclo de vida obligatorio de Blockbench Desktop:** ábrelo solo para inspección visual, capturas o edición en vivo (`auto_launch=True` o `blockbench_launch`) y ciérralo siempre al terminar la sesión cuando ya no se necesite (`Stop-Process -Name Blockbench` en Windows), verificando `0` procesos y el puerto `3000` libre para liberar RAM/GPU.

## 1.5 Exportación Completa del Mod (`94` `.bbmodel`)

- `python scripts/model_studio/build_models.py --all` exporta automáticamente:
  - **20 entidades** (`modded_entity`) en `scripts/model_studio/exports/blockbench/<id>.bbmodel` (+ `.geo.json`). Las capas condicionales `rank_min`/`phase_min` (`MUTATED`, `ELITE`, `phase2`, `phase3`) se exportan con `visibility: false` y `isOpen: false` por defecto para mostrar limpia la silueta BASE en Blockbench Desktop (activables en el Outliner, conservando `export: true`). Los 3 jefes y 2 mayores (`spore_behemoth`, `hive_core`, `apex_matriarch`, `goliath_carrier`, `colony_warden`) incluyen clips `idle`, `walk`, `attack` y `phase_shift`/`rally`; los otros 15 incluyen `idle` garantizado.
  - **32 bloques 3D** y **42 ítems 3D** (`java_block`, incluidos modelos manuales como `root_cap_shelf`) en `scripts/model_studio/exports/blockbench/{blocks,items}/<id>.bbmodel` con texturas `mycelialmind:` embebidas y perfiles `display`.
  - **Índice global:** `scripts/model_studio/exports/blockbench/manifest.json`.
- **Contact sheets 6-vistas:** `python scripts/model_studio/render_bbmodel_sheets.py --size 256 --workers 3` genera `contact_sheets/{entities,blocks,items}/<id>.png` usando el runtime cacheado en `%LOCALAPPDATA%\blockbench-mcp-headless\render\cli.mjs`.
- **Pruebas:** `scripts/model_studio/tests/test_bbmodel_exports.py` valida conteos, huesos animados, texturas embebidas y formato.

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

`mycelial-mind-dev` integra **9 herramientas nativas** bajo la etiqueta `blockbench` (`scripts/mcp/tools/blockbench.py`) usando cliente TCP crudo para el quirk `Transfer-Encoding: chunked` de Windows `v1.11.0`, reconexión automática de `Mcp-Session-Id` y auto-arranque/cierre limpio opcional de Blockbench Desktop (`auto_launch=True` vía `Start-Process`; solo cierra la instancia que lanzó el puente):

- **Sin abrir Blockbench Desktop:** `list_blockbench_models`, `validate_blockbench_model`, `export_blockbench_java_block` (normaliza para MC `1.21.1`) e `inspect_blockbench_contact_sheet` (`render_if_missing=True`).
- **En vivo con Blockbench Desktop (`localhost:3000/bb-mcp`):** `get_blockbench_status`, `list_blockbench_tools`, `call_blockbench_tool` (proxy JSON-RPC genérico que guarda imágenes en `.agent-tmp/blockbench/`), `open_blockbench_model` (lee desde disco con `fs.readFileSync` evitando `//` en `risky_eval`, permite `show_conditional_layers=True` y `animation`) y `capture_blockbench_screenshot` (`mode="viewport"|"app"`, devuelve ruta y dimensiones PNG sin base64).

Tras exportar o modificar modelos/texturas desde Blockbench hacia `src/main/resources/assets/mycelialmind/`:

- Ejecuta `await call_tool("run_skill_dod", {"skill_name": "blockbench-mcp"})` (verifica `get_blockbench_status`, `audit_mod_assets` y `get_uv_manifest`).
- Si tocaste modelos de entidades o bloques/ítems visibles, valida con `run_model_studio(check_only=True)` y `run_texture_studio(check_only=True)`.
- **Recurso MCP:** `mycelial://skills/blockbench-mcp`
