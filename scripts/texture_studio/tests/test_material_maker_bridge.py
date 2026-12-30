"""Unit tests for scripts/texture_studio/material_maker_bridge.py."""

from __future__ import annotations

import json
import unittest
from pathlib import Path

from scripts.texture_studio.material_maker_bridge import (
    build_export_command,
    find_material_maker_executable,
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

    def test_starter_ptex_graph_is_valid_json(self) -> None:
        ptex = REPO_ROOT / "scripts" / "texture_studio" / "materials_ptex" / "mycelial_chitin_plate.ptex"
        self.assertTrue(ptex.is_file())
        data = json.loads(ptex.read_text(encoding="utf-8"))
        self.assertEqual(data.get("type"), "graph")
        node_names = {n["name"] for n in data.get("nodes", [])}
        self.assertIn("Material", node_names)
        self.assertIn("voronoi_base", node_names)
        self.assertTrue(data.get("connections"))

    def test_find_material_maker_executable_returns_path_or_none(self) -> None:
        exe = find_material_maker_executable()
        if exe is not None:
            self.assertTrue(exe.is_file())


if __name__ == "__main__":
    unittest.main()
