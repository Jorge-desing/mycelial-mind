# Plantilla de Asset Brief (Mycelial Mind)

Usa esta plantilla Markdown para documentar briefs complejos de arte externo o *look-dev* antes de invocar `image-generator` (reemplaza scripts `.sh` en Windows). Guarda borradores temporales únicamente en `.agent-tmp/` si no van a versionarse.

```markdown
# Asset Brief: <Nombre del Asset>

- **Tipo:** `mod-logo` | `release-banner` | `store-thumbnail` | `lookdev-concept` | `ui-mockup`
- **Dimensiones / Proporción objetivo:** `<ej. 256x256 | 1920x1080 | 16:9>`
- **Ruta de salida prevista:** `<ej. .agent-tmp/banner_v1.png>`
- **Origen / Referencia existente:** `<ninguna | ruta a imagen inspeccionada>`

## Dirección Visual
- **Sujeto principal:** <qué debe protagonizar la imagen>
- **Detalles obligatorios:** <elementos de Mycelial Mind: hifas, quitina, Nexo, Pilón, etc.>
- **Paleta:** Base oscura (`#0B1117` / `#121A22`) + acentos (`esmeralda/cian/ámbar/#FF9B71`), sin púrpura genérico.
- **Espacio negativo / Composición:** <dónde queda aire libre para texto o recorte>

## Restricciones
- **No incluir:** watermarks, texto improvisado, logos externos.
- **Criterio de aceptación:** <ej. silueta legible a 64x64 / recorte móvil limpio>.
```
