# Patrones de Prompt (Mycelial Mind)

Carga esta referencia cuando necesites estructurar un prompt limpio para `image-generator` (Nano Banana) o `gemini-api`.

## Especificación Base

```text
Use case: <mod-logo | release-banner | store-thumbnail | lookdev-concept | ui-mockup>
Asset target: <ruta o plataforma destino>
Aesthetic: Mycelial Mind bio-synaptic underground mycelium + purifier-tech (obsidian/slate #0B1117 base, bioluminescent emerald/cyan/amber and warm coral #FF9B71 accents)
Primary subject: <elemento principal>
Important details: <motivos concretos: hifas, quitina, esporas, cristales purificadores>
Composition: <square icon | wide banner with negative space | flat orthographic study | UI panel>
Style: <pixel-art-inspired | painterly key art | clean concept sheet>
Keep: <elementos que deben mantenerse en iteraciones>
Avoid: generic purple corruption, watermarks, unrelated logos, tiny unreadable text
```

## Generación Nueva

```text
Create a new <asset target> for the Minecraft mod Mycelial Mind.
Show <primary subject>.
Style: <style>.
Composition: <composition>.
Palette: dark obsidian and slate (#0B1117) with bioluminescent emerald, cyan purifier glow, and warm amber/coral accents; no generic purple haze.
Constraints: <hard constraints>.
Avoid: watermarks, extra logos, cluttered tiny details.
```

## Edición Delta (Imagen Existente)

Inspecciona primero la imagen original con `read_file` antes de pedir la edición:

```text
Edit the provided image.
Change only: <background / lighting / accent glow / framing>.
Keep unchanged: <main silhouette, central emblem, layout>.
Target use: <asset target>.
Avoid: watermarks, extra objects, generic purple shift.
```

## Icono de Mod (`256x256`, legible a `64x64`)

```text
Create a square Minecraft mod icon with a bold central silhouette for Mycelial Mind.
Primary subject: <synaptic spore core / purifier relic / mycelial emblem>.
Keep high contrast against dark obsidian slate so it reads clearly at 64x64.
No text, no watermark, no busy border.
```

## Banner de Lanzamiento

```text
Create a wide release banner for Mycelial Mind.
Show <hero subject or subterranean mycelial sanctuary>.
Leave clean dark negative space on the <left or right> for title overlay.
No embedded text or logos unless exact copy was requested.
```

## Loop de Revisión

En cada iteración posterior cambia **una sola variable** cada vez (composición, paleta, énfasis del sujeto, iluminación o densidad del fondo):

```text
Keep the exact central silhouette and framing.
Increase contrast on the bioluminescent cyan veins and simplify the outer background.
```
