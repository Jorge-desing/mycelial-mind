# Blockbench MCP: Texturas, LabPBR y Partículas (Java 1.21.1)

Guía adaptada desde `blockbench-texturing`, `blockbench-pbr-materials`, `blockbench-flipbook-textures`, `blockbench-vanilla-textures` y `blockbench-particles` (`jasonjgardner/blockbench-mcp-project`) para **Mycelial Mind**.

## 1. Planificación UV y Densidad de Píxeles

- Mantén una densidad de píxeles coherente (`16x16` base o atlas `32x32` / `64x64` / `128x128` según `uv_manifest.json`).
- Reutiliza regiones UV compartidas en piezas simétricas o repetidas para ahorrar espacio en el atlas y mantener nitidez.
- Comprueba siempre con `list_textures` y `list_materials` antes de crear nuevas capas o reasignar referencias; prefiere UUIDs devueltos por las herramientas cuando haya nombres repetidos.

## 2. Materiales PBR: Bedrock MER vs LabPBR (Mycelial Mind)

- Blockbench soporta de forma nativa `texture_set.json` (convención Bedrock MER: Metallic, Emissive, Roughness), que **no** es idéntica a **LabPBR 1.3** usado por shaders Java (`Iris` / `Oculus`) y por `scripts/texture_studio/`.
- En **Mycelial Mind**, las texturas PBR en disco siguen el convenio LabPBR:
  - `<nombre>.png`: albedo.
  - `<nombre>_n.png`: mapa normal (`RG`), oclusión ambiental (`B`) y altura (`A`).
  - `<nombre>_s.png`: suavidad (`R`), reflectancia/metal (`G`), porosidad/subsurface (`B`) y emisividad (`A`).
- Si pintas canales de rugosidad, desgaste de bordes o emisividad en Blockbench, convierte o regenera los mapas finales mediante `scripts/texture_studio/` y valida con `run_texture_studio(check_only=True)` y `audit_mod_assets()`.

## 3. Flipbooks Animados (`.mcmeta`)

- Para texturas animadas de bloques, ítems o fluidos miceliales, organiza los fotogramas en una tira vertical (`ancho = W`, `alto = W * N`) con UV de un solo fotograma y añade el archivo `<textura>.png.mcmeta` con `"frametime"` e `"interpolate"`.

## 4. Partículas: Traducción desde Snowstorm a Java 1.21.1

- Blockbench previsualiza partículas en formato Bedrock/Snowstorm mediante `locators` y `particle keyframes` en animaciones.
- Minecraft Java `1.21.1` sin GeckoLib no exporta ni ejecuta archivos Snowstorm directamente. Usa los `locators` de Blockbench para medir los offsets locales `(x, y, z)` respecto al cuerpo/cabeza de la entidad y traslada el emisor y el sprite procedural a `scripts/particle_studio/`, `ModParticles` y `client/particle/`.
