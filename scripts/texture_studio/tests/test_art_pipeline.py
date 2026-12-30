"""Unit tests for bidirectional P4 (Material Maker) <-> P5 (Blender Cycles) pipeline integration."""

from __future__ import annotations

import ast
import unittest
from pathlib import Path

import numpy as np

from scripts.model_studio.blender_baker import (
    build_blender_pbr_lookdev_script,
    build_blender_uv_curvature_script,
)
from scripts.texture_studio.art_pipeline import check_art_pipeline, get_art_pipeline_status
from scripts.texture_studio.labpbr_tools import (
    blend_baked_curvature,
    unpack_labpbr_to_standard_pbr,
)


class ArtPipelineIntegrationTests(unittest.TestCase):
    def test_unpack_labpbr_to_standard_pbr_channels_and_sentinels(self) -> None:
        normal_rgba = np.array(
            [
                [[128, 128, 210, 180], [200, 128, 140, 90]],
            ],
            dtype=np.uint8,
        )
        spec_rgba = np.array(
            [
                [[200, 231, 0, 255], [50, 20, 100, 180]],
            ],
            dtype=np.uint8,
        )
        out = unpack_labpbr_to_standard_pbr(normal_rgba, spec_rgba)
        self.assertEqual(out["normal"].shape, (1, 2, 3))
        self.assertEqual(int(out["normal"][0, 0, 2]), 255)
        self.assertEqual(int(out["ao"][0, 0]), 210)
        self.assertEqual(int(out["height"][0, 1]), 90)
        self.assertEqual(int(out["roughness"][0, 0]), 55)
        self.assertEqual(int(out["roughness"][0, 1]), 205)
        self.assertEqual(int(out["metallic"][0, 0]), 255)
        self.assertEqual(int(out["metallic"][0, 1]), 0)
        # LabPBR 1.3 emissive sentinel: alpha=255 means zero emission.
        self.assertEqual(int(out["emissive"][0, 0]), 0)
        self.assertEqual(int(out["emissive"][0, 1]), 180)

    def test_blend_baked_curvature_boosts_edges_and_darkens_cavities(self) -> None:
        sm = np.full((2, 2), 0.50, dtype=np.float32)
        ht = np.full((2, 2), 0.50, dtype=np.float32)
        curv = np.array([[255, 128], [0, 192]], dtype=np.uint8)
        out_sm, out_ht = blend_baked_curvature(sm, ht, curv, edge_smooth_boost=0.14, edge_height_boost=0.10)
        self.assertGreater(float(out_sm[0, 0]), 0.60)
        self.assertLess(float(out_sm[1, 0]), 0.40)
        self.assertAlmostEqual(float(out_sm[0, 1]), 0.50, delta=0.01)
        self.assertGreater(float(out_ht[0, 0]), 0.58)
        self.assertLess(float(out_ht[1, 0]), 0.42)

    def test_blender_curvature_and_lookdev_scripts_parse(self) -> None:
        curv_script = build_blender_uv_curvature_script(Path("cubes.json"), Path("curv.png"), samples=8)
        self.assertIsNotNone(ast.parse(curv_script))
        self.assertIn("ShaderNodeBevel", curv_script)
        self.assertIn('bake(type="EMIT"', curv_script)

        lookdev_script = build_blender_pbr_lookdev_script(
            Path("cubes.json"),
            Path("lookdev.png"),
            [{"albedo": "a.png", "normal": "n.png", "roughness": "r.png", "metallic": "m.png", "emissive": "e.png"}],
            size=128,
            samples=8,
        )
        self.assertIsNotNone(ast.parse(lookdev_script))
        self.assertIn("ShaderNodeBsdfPrincipled", lookdev_script)
        self.assertIn('interpolation = "Closest"', lookdev_script)

    def test_check_art_pipeline_passes_ci_safe_audit(self) -> None:
        status = get_art_pipeline_status()
        self.assertEqual(status["entity_ao"], {"present": 20, "expected": 20})
        self.assertEqual(status["entity_curvatures"], {"present": 20, "expected": 20})
        self.assertEqual(status["boss_curvatures"], {"present": 3, "expected": 3})
        self.assertEqual(status["material_library"], {"present": 11, "expected": 11})
        self.assertEqual(len(status["contact_sheets"]["present"]), 6)
        report = check_art_pipeline()
        self.assertTrue(report["ok"], report["errors"])
        self.assertEqual(report["errors"], [])


if __name__ == "__main__":
    unittest.main()
