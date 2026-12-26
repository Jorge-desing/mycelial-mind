---
name: minecraft-imagegen
description: >-
  Genera o edita arte raster externo y conceptual para Mycelial Mind (logo/pack icon,
  banners de lanzamiento para Modrinth/CurseForge/GitHub, thumbnails, hojas look-dev
  y mockups UI). No usar para texturas in-game ni sprites de particulas.
---

# Minecraft Image Generation Skill (Mycelial Mind)

Usa esta skill cuando el proyecto necesite arte raster promocional, iconos de mod/pack, portadas o conceptos visuales que luego puedan refinarse o portarse manualmente a código.

## 1. Routing Boundaries (Anti-Solapamiento Crítico)

- **Usar cuando:** el entregable sea una imagen bitmap externa o conceptual:
  - Icono del mod/pack (`mycelialmind_logo.png` o propuestas alternativas)
  - Banners de lanzamiento para GitHub, Modrinth o CurseForge
  - Thumbnails, portadas o fichas de presentación
  - Hojas de *concept art* / *look-dev* previas a implementar en Python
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

## 3. Identidad Visual de Mycelial Mind (`DESIGN.md`)

Todo arte generado para el mod debe respetar su dirección estética bio-sináptica y *purifier-tech*:
- **Tono:** organismo micelial subterráneo bioluminiscente, nervioso y orgánico en tensión con tecnología de purificación metálica/cristalina.
- **Paleta base:** fondos oscuros de obsidiana y pizarra (`#0B1117`, `#121A22`) con acentos luminosos en esmeralda/ácido, cian purificador, ámbar resina y coral cálido (`#FF9B71` `ACCENT_CORAL`).
- **Evitar:** estética púrpura/magenta genérica de "corrupción estándar", rayas (`—`) en textos de portada, watermarks, logos ajenos o texto diminuto ilegible.

## 4. Workflow y Guardado Seguro

1. Identifica tipo de asset, dimensiones objetivo, destino y si es generación nueva o edición. Si editas una imagen existente (p. ej. `src/main/resources/mycelialmind_logo.png`), léela primero para inspeccionarla.
2. Consulta [references/prompt-patterns.md](references/prompt-patterns.md) y [references/asset-recipes.md](references/asset-recipes.md) según el formato; usa [references/asset-brief-template.md](references/asset-brief-template.md) si conviene alinear un brief antes de iterar.
3. Genera o edita en una ruta versionada o temporal (`.agent-tmp/` si es borrador, o la ruta exacta pedida por el usuario). **Nunca deposites salidas crudas de IA dentro de `src/main/resources/assets/mycelialmind/textures/`**; cualquier textura in-game debe nacer o compilarse en `scripts/texture_studio/`.
4. Inspecciona el resultado al tamaño real de uso (p. ej. `64x64` para `mycelialmind_logo.png`), ajusta una variable por iteración si hace falta y verifica el checklist final.
5. Si actualizaste un recurso del mod o del repo, audita la integridad de assets con `audit_mod_assets` vía `mycelial-mind-dev` (`CodeMode`).

## 5. Review Checklist

- Se lee con claridad al tamaño real de publicación (miniaturas `64x64`, tarjetas de Modrinth/CurseForge o móvil).
- Sin marcas de agua, artefactos de texto ni elementos ajenos al universo de Mycelial Mind.
- Mantiene la paleta oscura obsidiana/pizarra con acentos bioluminiscentes y *purifier-tech* coherentes con `DESIGN.md`.
- Si es un concepto de textura, es plano, frontal y fácil de traducir a algoritmos en `scripts/texture_studio/`.
