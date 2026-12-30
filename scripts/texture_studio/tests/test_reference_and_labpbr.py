"""Unit tests for reference_analyzer.py (P1) and labpbr_tools.py (P2)."""

from __future__ import annotations

import json
import tempfile
import unittest
from pathlib import Path

import numpy as np
from PIL import Image, PngImagePlugin

from scripts.texture_studio.labpbr_tools import (
    blend_baked_ao,
    classify_pixels_to_materials,
    compute_crisp_pixel_normals,
    convert_standard_pbr_directory,
    convert_standard_pbr_to_labpbr,
    pack_labpbr_from_albedo,
    validate_labpbr_directory,
    validate_labpbr_files,
    validate_labpbr_pair,
)
from scripts.texture_studio.reference_analyzer import (
    analyze_reference,
    compute_luminance_edges,
    extract_oklab_palette,
    quantize_to_palette,
    suggest_oklab_ramp,
)

REPO_ROOT = Path(__file__).resolve().parents[3]


class ReferenceAnalyzerAndLabPbrTests(unittest.TestCase):
    def _sample_rgba(self) -> np.ndarray:
        img = np.zeros((16, 16, 4), dtype=np.uint8)
        img[:8, :8] = (40, 26, 42, 255)
        img[:8, 8:] = (160, 120, 60, 255)
        img[8:, :8] = (74, 142, 136, 255)
        img[8:, 8:] = (210, 200, 185, 255)
        img[0, 0, 3] = 0
        return img

    def test_extract_oklab_palette_kmeans_and_median_cut(self) -> None:
        rgba = self._sample_rgba()
        pal_km1 = extract_oklab_palette(rgba, k=4, method="kmeans", seed=42)
        pal_km2 = extract_oklab_palette(rgba, k=4, method="kmeans", seed=42)
        np.testing.assert_array_equal(pal_km1, pal_km2)
        self.assertEqual(pal_km1.shape, (4, 4))
        self.assertTrue(np.all(pal_km1[:, 3] == 255))

        pal_mc = extract_oklab_palette(rgba, k=4, method="median_cut")
        self.assertEqual(pal_mc.shape, (4, 4))
        self.assertTrue(np.all(pal_mc[:, 3] == 255))

        pal_oct = extract_oklab_palette(rgba, k=4, method="octree")
        self.assertEqual(pal_oct.shape, (4, 4))
        self.assertTrue(np.all(pal_oct[:, 3] == 255))

    def test_suggest_oklab_ramp_and_quantize_preserve_alpha(self) -> None:
        rgba = self._sample_rgba()
        ramp = suggest_oklab_ramp(rgba, steps=8, chroma_boost=1.08, seed=7)
        self.assertEqual(ramp.shape, (8, 4))

        q_none = quantize_to_palette(rgba, ramp, dither="none")
        q_bayer = quantize_to_palette(rgba, ramp, dither="bayer4")
        q_floyd = quantize_to_palette(rgba, ramp, dither="floyd")
        self.assertEqual(int(q_none[0, 0, 3]), 0)
        self.assertEqual(int(q_bayer[0, 0, 3]), 0)
        self.assertEqual(int(q_floyd[0, 0, 3]), 0)

        allowed = {tuple(int(v) for v in c[:3]) for c in ramp}
        for px in q_none.reshape(-1, 4):
            self.assertIn(tuple(int(v) for v in px[:3]), allowed)
        for px in q_floyd.reshape(-1, 4):
            self.assertIn(tuple(int(v) for v in px[:3]), allowed)

    def test_compute_luminance_edges_detects_step(self) -> None:
        flat = np.full((8, 8, 4), (100, 100, 100, 255), dtype=np.uint8)
        self.assertEqual(float(compute_luminance_edges(flat).max()), 0.0)

        step = flat.copy()
        step[:, 4:] = (240, 240, 240, 255)
        edges = compute_luminance_edges(step)
        self.assertGreater(float(edges[:, 3:5].mean()), 0.5)

    def test_analyze_reference_on_real_media_banner(self) -> None:
        ref = REPO_ROOT / "docs" / "media" / "v2.5.0" / "spotlight-hive-mind.png"
        self.assertTrue(ref.is_file())
        report = analyze_reference(ref, k=6, steps=8, seed=1)
        encoded = json.dumps(report)
        self.assertIn("nearest_palette", encoded)
        self.assertEqual(len(report["palette_hex"]), 6)
        self.assertEqual(len(report["suggested_ramp_hex"]), 8)

    def test_labpbr_classification_packing_and_validation(self) -> None:
        rgba = self._sample_rgba()
        labels, keys = classify_pixels_to_materials(rgba)
        self.assertEqual(labels.shape, (16, 16))
        self.assertIn("PURIFICATION_GOLD", keys)

        height = np.linspace(0.0, 1.0, 16 * 16, dtype=np.float32).reshape(16, 16)
        nx, ny, nz, ao = compute_crisp_pixel_normals(height, strength=1.5, wrap=False)
        lengths = np.sqrt(nx * nx + ny * ny + nz * nz)
        self.assertTrue(np.allclose(lengths, 1.0, atol=1e-4))
        self.assertTrue(np.all((ao >= 0.25) & (ao <= 1.0)))

        normal_rgba, spec_rgba, meta = pack_labpbr_from_albedo(rgba)
        self.assertTrue(meta["material_counts"])
        check = validate_labpbr_pair(normal_rgba, spec_rgba)
        self.assertTrue(check["ok"], f"Unexpected LabPBR errors: {check['errors']}")

        bad_spec = spec_rgba.copy()
        bad_spec[2, 2, 1] = 255
        bad_norm = normal_rgba.copy()
        bad_norm[2, 2, 3] = 0
        bad_check = validate_labpbr_pair(bad_norm, bad_spec)
        self.assertFalse(bad_check["ok"])
        self.assertEqual(len(bad_check["errors"]), 2)

    def test_validate_labpbr_files_warns_on_srgb_metadata(self) -> None:
        rgba = self._sample_rgba()
        normal_rgba, spec_rgba, _ = pack_labpbr_from_albedo(rgba)
        with tempfile.TemporaryDirectory() as tmp:
            n_path = Path(tmp) / "test_n.png"
            s_path = Path(tmp) / "test_s.png"
            info = PngImagePlugin.PngInfo()
            info.add(b"sRGB", b"\x00")
            Image.fromarray(normal_rgba, mode="RGBA").save(n_path, pnginfo=info)
            Image.fromarray(spec_rgba, mode="RGBA").save(s_path)
            report = validate_labpbr_files(n_path, s_path)
            self.assertTrue(report["ok"])
            self.assertTrue(any("sRGB" in w for w in report["warnings"]))

    def test_validate_labpbr_directory_reports_pairs_and_errors(self) -> None:
        rgba = self._sample_rgba()
        normal_rgba, spec_rgba, _ = pack_labpbr_from_albedo(rgba)
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            Image.fromarray(normal_rgba, mode="RGBA").save(root / "ok_n.png")
            Image.fromarray(spec_rgba, mode="RGBA").save(root / "ok_s.png")
            res_ok = validate_labpbr_directory(root)
            self.assertTrue(res_ok["ok"])
            self.assertEqual(res_ok["pairs_checked"], 1)

            bad_spec = spec_rgba.copy()
            bad_spec[0, 0, 1] = 255
            Image.fromarray(normal_rgba, mode="RGBA").save(root / "bad_n.png")
            Image.fromarray(bad_spec, mode="RGBA").save(root / "bad_s.png")
            res_bad = validate_labpbr_directory(root)
            self.assertFalse(res_bad["ok"])
            self.assertEqual(res_bad["pairs_checked"], 2)
            self.assertTrue(res_bad["errors"])

    def test_reference_palette_audit_and_full_labpbr_coverage(self) -> None:
        from scripts.texture_studio.build_textures import TEX_ROOT, export_reference_palette_audit

        tex_root = Path(TEX_ROOT)
        missing = []
        for sub in ("block", "item", "entity", "model_atlas"):
            subdir = tex_root / sub
            if not subdir.is_dir():
                continue
            for png in sorted(subdir.glob("*.png")):
                if png.name.endswith(("_n.png", "_s.png", "_emissive.png")):
                    continue
                if not (png.with_name(f"{png.stem}_n.png").is_file() and png.with_name(f"{png.stem}_s.png").is_file()):
                    missing.append(f"{sub}/{png.name}")
        self.assertEqual(missing, [], f"Diffuse textures missing LabPBR pairs: {missing}")

        with tempfile.TemporaryDirectory() as tmp:
            json_path, sheet_path = export_reference_palette_audit(
                REPO_ROOT / "docs" / "media" / "v2.5.0",
                Path(tmp),
            )
            self.assertTrue(json_path.is_file())
            self.assertTrue(sheet_path.is_file())
            data = json.loads(json_path.read_text(encoding="utf-8"))
            self.assertGreaterEqual(len(data["references"]), 4)
            with Image.open(sheet_path) as im:
                self.assertGreater(im.width, 200)
                self.assertGreater(im.height, 80)

    def test_convert_standard_pbr_to_labpbr_and_directory(self) -> None:
        normal_rgb = np.full((8, 8, 3), (128, 200, 255), dtype=np.uint8)
        roughness = np.full((8, 8), 51, dtype=np.uint8)  # ~0.2 rough -> ~0.8 smooth
        metallic = np.zeros((8, 8), dtype=np.uint8)
        metallic[:, 4:] = 255
        ao = np.full((8, 8), 200, dtype=np.uint8)
        height = np.full((8, 8), 180, dtype=np.uint8)
        emissive = np.zeros((8, 8), dtype=np.uint8)
        emissive[0, 0] = 200

        norm_rgba, spec_rgba, check = convert_standard_pbr_to_labpbr(
            normal_rgb,
            roughness=roughness,
            metallic=metallic,
            ao=ao,
            height=height,
            emissive=emissive,
            metal_id=231,
            flip_green=True,
        )
        self.assertTrue(check["ok"], check["errors"])
        self.assertEqual(int(spec_rgba[0, 6, 1]), 231)
        self.assertGreater(int(spec_rgba[0, 0, 0]), 180)
        self.assertLess(int(spec_rgba[0, 0, 3]), 255)
        self.assertEqual(int(spec_rgba[2, 2, 3]), 255)
        # Flip green inverts ny before LabPBR encoding (-ny * 0.5 + 0.5)
        self.assertGreater(int(norm_rgba[0, 0, 1]), 128)

        with tempfile.TemporaryDirectory() as tmp:
            in_dir = Path(tmp) / "in"
            out_dir = Path(tmp) / "out"
            in_dir.mkdir()
            Image.fromarray(normal_rgb, mode="RGB").save(in_dir / "chitin_normal.png")
            Image.fromarray(roughness, mode="L").save(in_dir / "chitin_roughness.png")
            Image.fromarray(metallic, mode="L").save(in_dir / "chitin_metallic.png")
            res = convert_standard_pbr_directory(in_dir, out_dir / "chitin", size=16)
            self.assertTrue(res["validation"]["ok"])
            self.assertTrue(Path(res["normal"]).is_file())
            self.assertTrue(Path(res["specular"]).is_file())
            with Image.open(res["normal"]) as im:
                self.assertEqual(im.size, (16, 16))

    def test_blend_baked_ao_and_boss_ao_caches(self) -> None:
        proc = np.full((8, 8), 0.8, dtype=np.float32)
        baked = np.full((8, 8), 128, dtype=np.uint8)
        blended = blend_baked_ao(proc, baked, weight=0.65)
        self.assertEqual(blended.shape, (8, 8))
        self.assertTrue(np.all(blended < proc))
        self.assertTrue(np.all(blended >= 0.15))

        baked_dir = REPO_ROOT / "scripts" / "texture_studio" / "baked_ao"
        for boss in ("spore_behemoth", "hive_core", "apex_matriarch"):
            ao_path = baked_dir / f"{boss}_ao.png"
            self.assertTrue(ao_path.is_file(), f"Missing baked AO cache: {ao_path}")
            with Image.open(ao_path) as im:
                self.assertEqual(im.size, (512, 512))
                arr = np.asarray(im.convert("L"))
                self.assertLess(int(arr.min()), int(arr.max()))


if __name__ == "__main__":
    unittest.main()
