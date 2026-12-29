# Blockbench MCP: Modelado 3D y Animación para Minecraft 1.21.1

Guía adaptada desde `blockbench-modeling` y `blockbench-animation` (`jasonjgardner/blockbench-mcp-project`) para NeoForge `1.21.1` y los estándares de **Mycelial Mind**.

## 1. Selección de Formato al Crear un Proyecto

Consulta `get_capabilities(format_id=...)` antes de crear el proyecto:

- **Bloques e ítems Java (`java_block`):** usa cubos ortogonales o rotaciones en múltiplos de `22.5` grados en un solo eje por elemento (restricción del cargador JSON de Minecraft Java 1.21.1). Exporta a `src/main/resources/assets/mycelialmind/models/{block,item}/`.
- **Entidades NeoForge (`modded_entity`):** usa jerarquía de grupos (`outliner` / `bone_rigging`) con pivotes exactos para traducir a `ModelPart` (`PartDefinition` / `CubeListBuilder`) en `scripts/model_studio/` o `client/model/`.

## 2. Presupuesto de Geometría y Silueta

- Invierte cubos en silueta, paralaje y articulaciones visibles; no conviertas cada remache, placa o detalle plano en cubos separados cuando el relieve pertenece a la textura o al mapa normal LabPBR (`_n.png`).
- Prototipa y cuenta una sección repetida (por ejemplo, una pata arácnida o un segmento hifal) antes de duplicarla simétricamente.
- Elimina caras ocultas que ninguna vista ni pose expone; las mallas en tiempo real no necesitan ser estancas.
- Permite intersección limpia en las articulaciones para evitar huecos al rotar.

## 3. Rigs Rígidos y Animación Java

- Minecraft Java soporta animación rígida por nodos (`ModelPart` / grupos de Blockbench), no skinning suave por vértice.
- Coloca el **pivote** de cada grupo exactamente en el centro de rotación anatómico (cadera, rodilla, mandíbula, tallo) antes de animar.
- Solapa ligeramente las piezas adyacentes en la articulación para que las rotaciones de marcha, ataque o latido no abran grietas visuales.
- Usa `bone_rigging` y `manage_keyframes` sobre grupos (no confundir con huesos nativos de `ArmatureBone`).
- Tras prototipar ciclos (`idle`, `walk`, `attack`, `surge`) en Blockbench, traslada los ángulos en radianes y fases a los métodos `setupAnim` / `model_studio` del mod y verifica con `runAnimationVisualSmoke`.
