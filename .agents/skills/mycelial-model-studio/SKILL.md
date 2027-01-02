---
name: mycelial-model-studio
description: >-
  ACTIVA cuando diseñes, valides o modifiques EntityModels 3D multi-articulados
  y modelos 3D en scripts/model_studio/ o client/model/, sincronices
  uv_manifest.json con texture_studio o verifiques renderizado con runVisualSmoke.
---

# Mycelial Model Studio Workflow

Para la flor de los jardines de expedición, consulta [reclaimed-bloom.md](reclaimed-bloom.md). Antes de diseñar o recrear modelos 3D, inspecciona con `read_file` las referencias en `docs/media/v2.5.0/`.

- **Catálogo completo (atlas, presupuestos de jefes, evolución por rangos, 18 bloques + 35 ítems 3D, roles de animación, Blockbench y Blender 4.x):** [references/catalog-and-workflows.md](references/catalog-and-workflows.md)

## 1. Orden Obligatorio de Regeneración (Geometría -> Manifiesto -> Texturas)

1. Editar entidades en `scripts/model_studio/model_defs.py` (+ `legendary_upgrades.py`, presupuestos en `entity_specs.py`) o bloques/ítems 3D en `scripts/model_studio/block_item_3d.py`.
2. Emitir los 20 `*Model.java`, 24 JSONs de bloques 3D, 35 JSONs de ítems 3D, **94 `.bbmodel`**, validar `0` solapamientos UV y actualizar `scripts/model_studio/exports/uv_manifest.json`:
   ```powershell
   python scripts/model_studio/build_models.py --all --check
   ```
   Cualquier bloque 3D inset (`from/to` distinto de `0..16`) **debe** tener `.noOcclusion()` en `ModBlocks.java`.
3. Repintar texturas 1:1 desde `uv_manifest.json` (incl. `_mutated` y `_elite`):
   ```powershell
   python scripts/texture_studio/build_textures.py --all --export-extras --pbr --check
   ```
4. Re-ejecutar `build_models.py --all --check` tras `build_textures.py` para refrescar previews embebidos en `.bbmodel`.

## 2. Invariantes Clave

- Nunca editar `*Model.java` generados manualmente sin actualizar `model_defs.py` y regenerar.
- `CubeSpec.size` debe usar enteros `(int, int, int)`; `CubeSpec.mirror=True` emite `.mirror(true)`.
- `test_3d_items_no_interpenetration_and_connected` exige `0` interpenetraciones (OBB SAT 3D), `0` piezas flotantes (BFS) y unicidad `35/35`.
- `PartNode.rank_min` (`MUTATED`/`ELITE`), `gene_match` y `phase_min` (`2`/`3`) controlan visibilidad dinámica en cliente (no usar consultas exclusivas de servidor como `isShieldedPhaseTwo()`).
- Tests: **73 pruebas** en `scripts/model_studio/tests/` (incl. `test_blender_baker.py`, `test_entity_specs.py`, `test_models.py`).

## 3. Verificación Rápida y Fallback

Vía `mycelial-mind-dev` CodeMode usa `get_uv_manifest`, `run_model_studio`, `run_texture_studio`, `run_gradle_task` o `run_verify_mod(include_visual_smoke=True)`.

```powershell
python -m unittest discover -s scripts/model_studio/tests -v
python -m unittest discover -s scripts/texture_studio/tests -v
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"; .\gradlew.bat runVisualSmoke
```

Para detalles de `runAnimationVisualSmoke` (`-PanimationPair`, `-PanimationRank`, `-PanimationHideEmissive`), contact sheets y baselines, ver [references/catalog-and-workflows.md](references/catalog-and-workflows.md).

## CodeMode (Ejecución Rápida)

- **Recurso MCP:** `mycelial://skills/mycelial-model-studio`
- **DoD unificado:** `await call_tool("run_skill_dod", {"skill_name": "mycelial-model-studio"})` (o `run_model_studio(check_only=True)`, `get_uv_manifest()`, `check_visual_regression()`).
