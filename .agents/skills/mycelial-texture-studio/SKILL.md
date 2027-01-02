---
name: mycelial-texture-studio
description: >-
  ACTIVA cuando generes, retoques o valides texturas in-game HD pixel-art,
  atlas 3D, skins o mapas LabPBR (_n/_s) en scripts/texture_studio/. NO usar
  para banners, logos o look-dev promocional externo (usa minecraft-imagegen).
---

# Mycelial Texture Studio Workflow

Para arte promocional externo, banners o logos fuera de `scripts/texture_studio/`, usa `../minecraft-imagegen/SKILL.md`. Antes de crear o recrear texturas de bloques, armaduras, ítems o entidades, inspecciona con `read_file` las referencias en `docs/media/v2.5.0/`.

- **Catálogo completo (paletas Oklab, Skin v2, 13 atlas 3D, Icon Language v2, Material Maker, AO/Curvatura, 43 bloques y contrato Resource Pack):** [references/texture-catalog.md](references/texture-catalog.md)

## 1. Inventario y Pruebas

- **63 pruebas `unittest`** en `scripts/texture_studio/tests/` (`test_entity_skins.py`, `test_block_textures.py`, `test_reclaimed_blooms.py`, `test_entity_evolution.py`, `test_icon_language.py`, `test_reference_and_labpbr.py`, `test_material_maker_bridge.py`, `test_art_pipeline.py`).
- **Activos:** 20 perfiles `EntitySkin` + 5 castas `colony_symbiont_*`, 43 texturas de bloque (`11` flipbooks, `7` cutout), 42 iconos de ítem (`10` animados), 13 atlas UV `64x64`, 4 atlas GUI evolutivos (`256x256`) y **171 pares LabPBR 1.3** (`_n`/`_s`).

```powershell
python -m unittest discover -s scripts/texture_studio/tests -v
python scripts/texture_studio/build_textures.py --all --export-extras --pbr --check
```

## 2. Reglas Clave

- Usar `[-2]` y `[-1]` en rampas Oklab de 8 pasos (nunca `[3]`/`[4]` fijos).
- `pack.mcmeta` usa exclusivamente `pack_format: 34`; `assets/minecraft/atlases/blocks.json` es propiedad exclusiva de DataGen (`MycelialSpriteSourceProvider`).
- Todo mapa LabPBR `_n.png`/`_s.png` debe permanecer en espacio *Non-Color* (sin chunks `sRGB`/`gAMA`); `metal_id` en `230..254` (evitar `255`); porosidad `0..64` vs SSS `65..255`.
- Cero texturas vanilla `minecraft:item/*` en `models/item`; todo `*.png.mcmeta` con su `*.png` homónimo.

## 3. Verificación y Close-ups de Rango

Vía `mycelial-mind-dev` CodeMode usa `run_texture_studio`, `run_gradle_task` y `run_verify_mod`. Para close-ups de rango:
`run_gradle_task(["runAnimationVisualSmoke", "-PanimationPair=brute_warden", "-PanimationRank=elite"])`
(pares: `spitter_warden`, `pyro_warden`, `carrier_warden`, `weaver_warden`, `mimic_warden`, `chimera_warden`, `behemoth_warden`).

Fallback JDK 21: `$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"; .\gradlew.bat build`.

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/mycelial-texture-studio`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "mycelial-texture-studio"})` (o `run_texture_studio(check_only=True)`, `audit_mod_assets()`).
