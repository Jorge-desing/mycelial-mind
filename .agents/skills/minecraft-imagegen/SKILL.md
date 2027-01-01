---
name: minecraft-imagegen
description: >-
  ACTIVA cuando generes o edites arte raster externo o conceptual: mycelialmind_logo.png,
  pack.png, banners de lanzamiento (GitHub/Modrinth/CurseForge), thumbnails, hojas
  look-dev y mockups UI. NO usar para texturas in-game (mycelial-texture-studio) ni
  sprites de partículas (mycelial-particle-studio).
---

# Minecraft Image Generation Skill (Mycelial Mind)

Usa esta skill cuando el proyecto necesite arte raster promocional, iconos de mod/pack, portadas de releases o conceptos visuales para futuras funciones que luego puedan refinarse o portarse manualmente a código.

## 1. Routing Boundaries (Anti-Solapamiento Crítico)

- **Usar cuando:** el entregable sea una imagen bitmap externa o conceptual:
  - Icono del mod/pack (`src/main/resources/mycelialmind_logo.png` o propuestas alternativas)
  - Banners de lanzamiento para GitHub Releases (`Jorge-desing/mycelial-mind`), Modrinth o CurseForge (`docs/releasing.md`)
  - Thumbnails, tarjetas *spotlight* de nuevas features o portadas de presentación
  - Hojas de *concept art* / *look-dev* previas a implementar en Python (incluyendo el banco oficial en `docs/media/v2.5.0/` usado como referencia para crear o recrear bloques, armaduras, ítems y mobs del mod)
  - Mockups visuales de UI antes de programarlos
- **PROHIBIDO usar cuando:**
  - El activo sea una **textura in-game** de bloque, ítem, entidad, armadura, atlas 3D `64x64`, icono HUD `18x18` o atlas GUI del Códice: usa `../mycelial-texture-studio/SKILL.md` (pipeline determinista SDF v2 + Oklab + LabPBR 1.3 `_n`/`_s`).
  - El activo sea un **sprite de partícula**: usa `../mycelial-particle-studio/SKILL.md`.
  - El activo sea un **modelo 3D o estructura**: usa `../mycelial-model-studio/SKILL.md`.
  - El entregable sea JSON, blockstates, SVG, código Java o `pack.mcmeta`.
  - El host actual no disponga de herramienta de generación o edición de imágenes.

## 2. Herramientas del Host (Antigravity)

- En Antigravity, delega la generación o edición raster al subagente **`image-generator`** (Nano Banana) o usa la skill `gemini-api-cli` (`gemini-api`) si está configurada.
- Si el host activo no expone generación de imágenes, detente e informa al usuario; ofrece preparar el brief con [references/asset-brief-template.md](references/asset-brief-template.md) sin inventar archivos de imagen.

## 3. Identidad Visual, Actos y Originalidad (`DESIGN.md` + `mod-vision-and-originality.md`)

Todo arte generado para el mod debe reflejar su propuesta inédita (organismo micelial subterráneo adaptativo en tensión con biotecnología purificadora, nunca infección púrpura genérica):
- **Paleta base:** fondos oscuros de obsidiana y pizarra (`#0B1117`, `#121A22`) con acentos luminosos en esmeralda/ácido, cian purificador, ámbar resina y coral cálido (`#FF9B71` `ACCENT_CORAL`).
- **Narrativa por Acto y futuros releases:** consulta [references/brand-and-releases.md](references/brand-and-releases.md) para adaptar paleta y sujetos según Acto I–III, Post-Matriarca (Colonia Soberana / Dialectos / Expediciones) o tarjetas de lanzamiento.
- **Evitar:** estética púrpura/magenta genérica, rayas (`—`) en textos de portada, watermarks, logos ajenos o texto diminuto ilegible.

## 4. Workflow y Guardado Seguro

1. Identifica tipo de asset, dimensiones objetivo, destino y si es generación nueva o edición. Si editas una imagen existente (p. ej. `src/main/resources/mycelialmind_logo.png`), léela primero con `read_file`.
2. Consulta [references/prompt-patterns.md](references/prompt-patterns.md), [references/asset-recipes.md](references/asset-recipes.md) y [references/brand-and-releases.md](references/brand-and-releases.md); usa [references/asset-brief-template.md](references/asset-brief-template.md) si conviene alinear un brief antes de iterar.
3. Genera o edita en una ruta versionada o temporal (`.agent-tmp/` si es borrador, o la ruta exacta pedida por el usuario). **Nunca deposites salidas crudas de IA dentro de `src/main/resources/assets/mycelialmind/textures/`**; cualquier textura in-game debe nacer o compilarse en `scripts/texture_studio/`.
4. Inspecciona el resultado al tamaño real de uso (p. ej. `64x64` para `mycelialmind_logo.png`) y ajusta una variable por iteración si hace falta.
5. **Definition of Done:** si actualizaste `mycelialmind_logo.png` o cualquier asset del repo, ejecuta `run_imagegen_dod()` (respaldado por `audit_mod_assets` + verificación de logo) vía `mycelial-mind-dev` (`CodeMode`) y limpia borradores temporales de `.agent-tmp/` antes de entregar.

## 5. Review Checklist

- Se lee con claridad al tamaño real de publicación (miniaturas `64x64`, tarjetas de Modrinth/CurseForge o móvil).
- Sin marcas de agua, artefactos de texto ni elementos ajenos al universo de Mycelial Mind.
- Mantiene la paleta oscura obsidiana/pizarra con acentos bioluminiscentes y *purifier-tech* coherentes con `DESIGN.md`.
- Si es un concepto de textura, es plano, frontal y fácil de traducir a algoritmos en `scripts/texture_studio/`.

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/minecraft-imagegen`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "minecraft-imagegen"})` (alias retrocompatible: `run_imagegen_dod`).
