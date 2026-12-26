# Recetas de Assets Raster (Mycelial Mind)

Usa esta guía cuando necesites dimensiones, nombres recomendados y criterios de revisión por tipo de entregable externo o conceptual.

## Mapa Rápido

| Tipo de Asset | Enfoque | Criterio de Revisión | Notas en Mycelial Mind |
| --- | --- | --- | --- |
| Logo / `pack.png` | Silueta central fuerte, composición cuadrada | Legible a `64x64` | El logo oficial vive en `src/main/resources/mycelialmind_logo.png` (`256x256`) |
| Banner de lanzamiento | Escena hero + espacio negativo para título | Funciona en crop desktop y móvil | Ideal para releases en GitHub, Modrinth y CurseForge |
| Thumbnail / Store card | Un punto focal claro y alto contraste | Legible en grillas pequeñas | Evitar párrafos o subtítulos diminutos |
| Concepto de textura (*look-dev*) | Estudio plano y frontal de material | Fácil de portar a `16x16` o `64x64` en `texture_studio` | Solo referencia visual; nunca copiar directo a `textures/` |
| Mockup de UI | Jerarquía limpia de paneles y huecos para widgets | Coherente con `DESIGN.md` (`#0B1117`, `#FF9B71`) | Dejar espacio libre para texto real renderizado en Java |

## Logo / Icono de Mod (`256x256`)

- **Nombres sugeridos:** `logo-concept-a.png`, `logo-concept-b.png` (guardar borradores en `.agent-tmp/` hasta aprobar).
- **Receta:**
  1. Composición cuadrada centrada en un motivo icónico (núcleo micelial sináptico, espora bioluminiscente, reliquia *purifier-tech*).
  2. Verifica legibilidad reduciendo mentalmente o visualmente a `64x64`.
  3. Sin texto decorativo ni bordes recargados salvo petición explícita.

## Banner de Lanzamiento (Modrinth / CurseForge / GitHub)

- **Nombres sugeridos:** `release-banner-art.png`, `release-banner-composed.png`.
- **Receta:**
  1. Encuadre panorámico (`16:9` o `2:1`) con espacio negativo limpio en un lateral para el título del mod/versión.
  2. Un único sujeto heroico (p. ej. Matriarca, Santuario Micelial, Nexo Soberano o Pilón Purificador) en lugar de escenas sobrecargadas.
  3. Si el texto de la versión no está cerrado, genera primero el arte limpio y compón la tipografía después.

## Concept Sheet / Look-Dev de Textura

- **Nombres sugeridos:** `material-lookdev-v1.png`, `creature-silhouette-concept.png`.
- **Receta:**
  1. Presentación plana, frontal e iluminación neutra (sin perspectiva ni escena de fondo).
  2. Describe propiedades del material (quitina segmentada, hifas emisivas, pizarra porosa, cobre remachado).
  3. Recuerda que la implementación final in-game se programa en `scripts/texture_studio/` con Oklab + LabPBR 1.3.
