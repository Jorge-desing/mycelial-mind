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


if __name__ == "__main__":
    unittest.main()
