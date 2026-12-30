"""Unit tests for scripts/model_studio/blender_baker.py."""

from __future__ import annotations

import ast
import unittest
from pathlib import Path

from PIL import Image

from scripts.model_studio.blender_baker import (
    build_blender_ao_script,
    build_blender_uv_ao_script,
    find_blender_executable,
    list_entity_bbmodels,
    load_bbmodel_cubes,
)

REPO_ROOT = Path(__file__).resolve().parents[3]


class BlenderBakerTests(unittest.TestCase):
    def test_load_bbmodel_cubes_parses_spore_behemoth(self) -> None:
        bbmodel = REPO_ROOT / "scripts" / "model_studio" / "exports" / "blockbench" / "spore_behemoth.bbmodel"
        self.assertTrue(bbmodel.is_file())
        base_payload = load_bbmodel_cubes(bbmodel, include_hidden=False)
        full_payload = load_bbmodel_cubes(bbmodel, include_hidden=True)
        self.assertGreater(len(base_payload["cubes"]), 50)
        self.assertGreaterEqual(len(full_payload["cubes"]), len(base_payload["cubes"]))
        self.assertEqual(len(base_payload["bounds_min"]), 3)
        self.assertEqual(len(base_payload["bounds_max"]), 3)

    def test_build_blender_ao_script_is_valid_python(self) -> None:
        script = build_blender_ao_script(Path("cubes.json"), Path("out.png"), size=128, samples=8)
        tree = ast.parse(script)
        self.assertIsNotNone(tree)
        self.assertIn("ShaderNodeAmbientOcclusion", script)
        self.assertIn("CYCLES", script)

    def test_find_blender_executable_returns_path_or_none(self) -> None:
        exe = find_blender_executable()
        if exe is not None:
            self.assertTrue(exe.is_file())

    def test_build_blender_uv_ao_script_and_contact_sheet(self) -> None:
        script = build_blender_uv_ao_script(Path("cubes.json"), Path("ao.png"), samples=12)
        self.assertIsNotNone(ast.parse(script))
        self.assertIn('bake(type="AO"', script)

        sheet_path = REPO_ROOT / "scripts" / "model_studio" / "exports" / "boss_ao_contact_sheet.png"
        self.assertTrue(sheet_path.is_file(), f"Missing boss AO contact sheet: {sheet_path}")
        with Image.open(sheet_path) as im:
            self.assertGreater(im.width, 800)
            self.assertGreater(im.height, 400)

    def test_all_twenty_entity_uv_ao_caches_and_contact_sheet(self) -> None:
        import json

        bb_root = REPO_ROOT / "scripts" / "model_studio" / "exports" / "blockbench"
        ao_dir = REPO_ROOT / "scripts" / "texture_studio" / "baked_ao"
        manifest_path = REPO_ROOT / "scripts" / "model_studio" / "exports" / "uv_manifest.json"
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        manifest_models = manifest.get("models", manifest)

        entities = list_entity_bbmodels(bb_root)
        self.assertEqual(len(entities), 20)
        for bb_path in entities:
            entity_id = bb_path.stem
            ao_path = ao_dir / f"{entity_id}_ao.png"
            self.assertTrue(ao_path.is_file(), f"Missing baked AO cache: {ao_path}")
            spec = manifest_models.get(entity_id)
            if isinstance(spec, dict) and "atlas_size" in spec:
                expected = tuple(spec["atlas_size"])
            elif isinstance(spec, dict) and "texture_width" in spec and "texture_height" in spec:
                expected = (int(spec["texture_width"]), int(spec["texture_height"]))
            else:
                expected = None
            with Image.open(ao_path) as im:
                if expected is not None:
                    self.assertEqual(im.size, expected, entity_id)
                else:
                    self.assertGreaterEqual(im.width, 64, entity_id)

        sheet_path = REPO_ROOT / "scripts" / "model_studio" / "exports" / "entity_ao_contact_sheet.png"
        self.assertTrue(sheet_path.is_file(), f"Missing entity AO contact sheet: {sheet_path}")
        with Image.open(sheet_path) as im:
            self.assertGreater(im.width, 900)
            self.assertGreater(im.height, 800)


if __name__ == "__main__":
    unittest.main()
