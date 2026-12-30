"""Unit tests for Blockbench (.bbmodel) entity rigs, blocks, items, and manifest exports."""

from __future__ import annotations

import json
from pathlib import Path
import unittest

from scripts.model_studio.bbmodel_exporter import BOSS_PHASE_MODELS, RICH_ANIM_MODELS

BBMODEL_DIR = Path(__file__).resolve().parents[1] / "exports" / "blockbench"


def _collect_group_uuids(nodes: list) -> set[str]:
    uuids: set[str] = set()
    for node in nodes:
        if isinstance(node, dict):
            uid = node.get("uuid")
            if uid:
                uuids.add(uid)
            uuids.update(_collect_group_uuids(node.get("children", [])))
    return uuids


class BbmodelExportTest(unittest.TestCase):
    def setUp(self) -> None:
        manifest_path = BBMODEL_DIR / "manifest.json"
        self.assertTrue(manifest_path.exists(), f"Missing {manifest_path}")
        self.manifest = json.loads(manifest_path.read_text(encoding="utf-8"))

    def test_manifest_counts_cover_full_mod(self) -> None:
        counts = self.manifest["counts"]
        self.assertEqual(counts["entities"], 20)
        self.assertGreaterEqual(counts["blocks"], 32)
        self.assertGreaterEqual(counts["items"], 42)
        self.assertEqual(
            counts["total"],
            counts["entities"] + counts["blocks"] + counts["items"],
        )

    def test_entity_animations_match_tier_policy(self) -> None:
        for entry in self.manifest["entities"]:
            bb = json.loads((BBMODEL_DIR / entry["file"]).read_text(encoding="utf-8"))
            self.assertEqual(bb["meta"]["model_format"], "modded_entity")
            self.assertEqual(bb["meta"]["format_version"], "4.10")
            bone_uuids = _collect_group_uuids(bb["outliner"])
            anims = bb.get("animations", [])
            names = {a["name"] for a in anims}

            if entry["id"] in RICH_ANIM_MODELS:
                self.assertTrue({"idle", "walk", "attack"}.issubset(names), f"{entry['id']} missing core clips: {names}")
                expected_special = "phase_shift" if entry["id"] in BOSS_PHASE_MODELS else "rally"
                self.assertIn(expected_special, names, f"{entry['id']} missing {expected_special}")
            else:
                self.assertEqual(names, {"idle"}, f"{entry['id']} should only have idle clip")

            for anim in anims:
                animators = anim.get("animators", {})
                self.assertGreater(len(animators), 0, f"{entry['id']}.{anim['name']} has no animators")
                for uid, animator in animators.items():
                    self.assertIn(uid, bone_uuids, f"{entry['id']}.{anim['name']} animator targets missing bone {uid}")
                    self.assertGreaterEqual(len(animator.get("keyframes", [])), 2)

    def test_block_and_item_bbmodels_have_embedded_textures_and_valid_elements(self) -> None:
        for section in ("blocks", "items"):
            entries = self.manifest[section]
            self.assertGreater(len(entries), 0)
            for entry in entries:
                bb_path = BBMODEL_DIR / entry["file"]
                self.assertTrue(bb_path.exists(), f"Missing {bb_path}")
                bb = json.loads(bb_path.read_text(encoding="utf-8"))
                self.assertEqual(bb["meta"]["model_format"], "java_block")
                self.assertFalse(bb["meta"]["box_uv"])
                self.assertGreater(len(bb["elements"]), 0, f"{entry['file']} has 0 elements")
                self.assertEqual(len(bb["outliner"]), len(bb["elements"]))

                tex_count = len(bb["textures"])
                self.assertGreater(tex_count, 0, f"{entry['file']} has 0 textures")
                for tex in bb["textures"]:
                    if tex.get("namespace") == "mycelialmind":
                        self.assertTrue(
                            tex.get("source", "").startswith("data:image/png;base64,"),
                            f"{entry['file']} missing embedded PNG for {tex.get('name')}",
                        )
                for el in bb["elements"]:
                    for face_name, fdata in el["faces"].items():
                        tidx = fdata.get("texture")
                        self.assertIsNotNone(tidx, f"{entry['file']} face {face_name} has null texture")
                        self.assertGreaterEqual(tidx, 0)
                        self.assertLess(tidx, tex_count)

    def test_arachnid_legs_point_downward_in_bbmodel(self) -> None:
        import math

        def walk_groups(nodes):
            for n in nodes:
                if isinstance(n, dict):
                    yield n
                    yield from walk_groups(n.get("children", []))

        for species in ("acid_spitter", "mycelial_chimera", "apex_matriarch"):
            bb = json.loads((BBMODEL_DIR / f"{species}.bbmodel").read_text(encoding="utf-8"))
            groups = {g["name"]: g for g in walk_groups(bb["outliner"])}
            elems = {e["name"]: e for e in bb["elements"]}
            for gname, coxa in groups.items():
                tibia = groups.get(f"{gname}_tibia")
                claw = elems.get(f"{gname}_claw")
                if not tibia or not claw:
                    continue
                rz1 = math.radians(coxa["rotation"][2])
                rz2 = math.radians(tibia["rotation"][2])
                tz = rz1 + rz2
                cx0, cy0 = coxa["origin"][0], coxa["origin"][1]
                tx0, ty0 = tibia["origin"][0], tibia["origin"][1]
                dx1 = tx0 - cx0
                dy1 = ty0 - cy0
                # Posed knee position in XY plane
                kx = cx0 + dx1 * math.cos(rz1) - dy1 * math.sin(rz1)
                ky = cy0 + dx1 * math.sin(rz1) + dy1 * math.cos(rz1)
                # Claw bottom outer corner relative to tibia pivot (in Blockbench +X is right side of model)
                cl_x = (claw["to"][0] if cx0 > 0 else claw["from"][0]) - tx0
                cl_y = claw["from"][1] - ty0
                tip_y = ky + cl_x * math.sin(tz) + cl_y * math.cos(tz)
                self.assertLess(tip_y, cy0 - 3.0, f"{species}.{gname} claw bent upward: tip_y={tip_y:.2f} vs hip={cy0:.2f}")
                self.assertGreaterEqual(tip_y, -0.5, f"{species}.{gname} sank below floor: tip_y={tip_y:.2f}")
                self.assertLessEqual(tip_y, 1.0, f"{species}.{gname} floating above floor: tip_y={tip_y:.2f}")


if __name__ == "__main__":
    unittest.main()
