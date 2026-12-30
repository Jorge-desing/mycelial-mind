"""Unit tests for scripts/texture_studio/material_maker_bridge.py."""

from __future__ import annotations

import json
import unittest
from pathlib import Path

import numpy as np
from PIL import Image

from scripts.texture_studio.generators.entities import _resolve_baked_ao_species
from scripts.texture_studio.labpbr_tools import validate_labpbr_files
from scripts.texture_studio.material_maker_bridge import (
    MATERIAL_LIBRARY,
    build_export_command,
    find_material_maker_executable,
    quantize_albedo_to_palettes,
)

REPO_ROOT = Path(__file__).resolve().parents[3]


class MaterialMakerBridgeTests(unittest.TestCase):
    def test_build_export_command_shape(self) -> None:
        cmd = build_export_command(Path("mm.exe"), Path("mat.ptex"), Path("out"), target="Blender")
        self.assertEqual(cmd, ["mm.exe", "--export-material", "--target", "Blender", "-o", "out", "mat.ptex"])

    def test_wait_device_workaround_exists(self) -> None:
        gd = REPO_ROOT / "scripts" / "texture_studio" / "mm_wait_device.gd"
        self.assertTrue(gd.is_file())
        content = gd.read_text(encoding="utf-8")
        self.assertIn("mm_renderer", content)
        self.assertIn("rendering_device", content)

    def test_all_library_ptex_graphs_are_valid_json(self) -> None:
        ptex_dir = REPO_ROOT / "scripts" / "texture_studio" / "materials_ptex"
        for name, spec in MATERIAL_LIBRARY.items():
            with self.subTest(material=name):
                ptex = ptex_dir / str(spec["ptex"])
                self.assertTrue(ptex.is_file(), f"Missing .ptex graph: {ptex}")
                data = json.loads(ptex.read_text(encoding="utf-8"))
                self.assertEqual(data.get("type"), "graph")
                node_names = {n["name"] for n in data.get("nodes", [])}
                self.assertIn("Material", node_names)
                self.assertTrue(data.get("connections"))

    def test_baked_material_library_caches_pass_labpbr_and_contrast(self) -> None:
        baked_dir = REPO_ROOT / "scripts" / "texture_studio" / "baked_materials"
        for name in MATERIAL_LIBRARY:
            with self.subTest(material=name):
                albedo = baked_dir / f"{name}.png"
                normal = baked_dir / f"{name}_n.png"
                spec = baked_dir / f"{name}_s.png"
                self.assertTrue(albedo.is_file(), f"Missing {albedo}")
                self.assertTrue(normal.is_file(), f"Missing {normal}")
                self.assertTrue(spec.is_file(), f"Missing {spec}")
                report = validate_labpbr_files(normal, spec)
                self.assertTrue(report["ok"], report)
                self.assertEqual(report["errors"], [], report)
                with Image.open(albedo) as im:
                    self.assertEqual(im.size, (16, 16))
                    arr = np.asarray(im.convert("RGBA"))
                self.assertTrue(bool((arr[..., 3] == 255).all()))
                lum = 0.2126 * arr[..., 0] + 0.7152 * arr[..., 1] + 0.0722 * arr[..., 2]
                contrast = float(np.percentile(lum, 90) - np.percentile(lum, 10))
                self.assertGreaterEqual(contrast, 35.0, name)
                colors = len({tuple(int(c) for c in row) for row in arr.reshape(-1, 4)[:, :3]})
                min_colors = 5 if MATERIAL_LIBRARY[name].get("metal_id") else 6
                self.assertGreaterEqual(colors, min_colors, name)

    def test_quantize_albedo_to_palettes_forces_opaque_output(self) -> None:
        grad = np.linspace(0, 255, 16 * 16, dtype=np.uint8).reshape(16, 16)
        rgba = np.stack([grad, grad, grad, np.full_like(grad, 128)], axis=-1)
        out = quantize_albedo_to_palettes(Image.fromarray(rgba, mode="RGBA"), ("basalt_slate", "chitin_bone"))
        arr = np.asarray(out)
        self.assertEqual(arr.shape, (16, 16, 4))
        self.assertTrue(bool((arr[..., 3] == 255).all()))

    def test_colony_symbiont_castes_resolve_base_baked_ao(self) -> None:
        self.assertEqual(_resolve_baked_ao_species("colony_symbiont_harvester"), "colony_symbiont")
        self.assertEqual(_resolve_baked_ao_species("colony_symbiont_sentinel"), "colony_symbiont")
        self.assertEqual(_resolve_baked_ao_species("spore_behemoth_elite"), "spore_behemoth")
        self.assertEqual(_resolve_baked_ao_species("chitin_brute_mutated"), "chitin_brute")

    def test_find_material_maker_executable_returns_path_or_none(self) -> None:
        exe = find_material_maker_executable()
        if exe is not None:
            self.assertTrue(exe.is_file())


if __name__ == "__main__":
    unittest.main()
