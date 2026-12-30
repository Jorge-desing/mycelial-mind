"""Headless Material Maker 1.x CLI bridge exporting .ptex graphs to validated LabPBR 1.3 maps."""

from __future__ import annotations

import argparse
import json
import os
import shutil
import subprocess
import tempfile
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional, Sequence

import numpy as np
from PIL import Image

try:
    from .labpbr_tools import convert_standard_pbr_directory
    from .palette_oklab import PALETTES
    from .reference_analyzer import quantize_to_palette
except ImportError:  # pragma: no cover - direct script execution
    from labpbr_tools import convert_standard_pbr_directory
    from palette_oklab import PALETTES
    from reference_analyzer import quantize_to_palette

REPO_ROOT = Path(__file__).resolve().parents[2]

MATERIAL_LIBRARY: Dict[str, Dict[str, Any]] = {
    "mycelial_stone": {
        "ptex": "mycelial_stone_strata.ptex",
        "palettes": ("basalt_slate", "chitin_bone", "abyssal_obsidian"),
        "dither": "bayer4",
        "is_subsurface": False,
    },
    "mycelial_arch_brick": {
        "ptex": "mycelial_arch_brick.ptex",
        "palettes": ("abyssal_obsidian", "mycelial_violet"),
        "dither": "bayer4",
        "is_subsurface": False,
    },
    "chitin_pillar_top": {
        "ptex": "chitin_pillar_cap.ptex",
        "palettes": ("basalt_slate", "chitin_bone", "mutant_amber"),
        "dither": "bayer4",
        "is_subsurface": False,
    },
    "mycelial_chitin_plate": {
        "ptex": "mycelial_chitin_plate.ptex",
        "palettes": ("chitin_bone", "abyssal_obsidian", "predator_amethyst"),
        "dither": "bayer4",
        "is_subsurface": False,
    },
    "reinforced_bio_barrier": {
        "ptex": "reinforced_bio_barrier.ptex",
        "palettes": ("basalt_slate", "chitin_bone", "mycelial_violet"),
        "dither": "bayer4",
        "is_subsurface": False,
    },
    "chitin_pillar_side": {
        "ptex": "chitin_pillar_side.ptex",
        "palettes": ("basalt_slate", "chitin_bone"),
        "dither": "bayer4",
        "is_subsurface": False,
    },
    "beveled_obsidian_plate": {
        "ptex": "beveled_obsidian_plate.ptex",
        "palettes": ("abyssal_obsidian", "basalt_slate", "chitin_bone"),
        "dither": "bayer4",
        "is_subsurface": False,
    },
    "brushed_purifier_metal": {
        "ptex": "brushed_purifier_metal.ptex",
        "palettes": ("platinum_tech", "basalt_slate"),
        "dither": "bayer4",
        "is_subsurface": False,
        "metal_id": 236,
    },
    "boss_behemoth_volcanic_chitin": {
        "ptex": "boss_behemoth_volcanic_chitin.ptex",
        "palettes": ("abyssal_obsidian", "volcanic_ember", "venom_emerald"),
        "dither": "bayer4",
        "is_subsurface": False,
    },
    "boss_hive_core_astral_gold": {
        "ptex": "boss_hive_core_astral_gold.ptex",
        "palettes": ("abyssal_indigo", "royal_gold", "biolum_cyan"),
        "dither": "bayer4",
        "is_subsurface": False,
        "metal_id": 231,
    },
    "boss_matriarch_imperial_filigree": {
        "ptex": "boss_matriarch_imperial_filigree.ptex",
        "palettes": ("abyssal_obsidian", "predator_amethyst", "royal_gold"),
        "dither": "bayer4",
        "is_subsurface": False,
    },
}


def quantize_albedo_to_palettes(
    albedo: Image.Image,
    palette_keys: Sequence[str],
    dither: str = "bayer4",
    dither_strength: float = 0.045,
) -> Image.Image:
    """Quantize an RGBA albedo image onto the union of named Oklab PALETTES ramps."""
    ramps = [PALETTES[k] for k in palette_keys]
    combined = np.concatenate(ramps, axis=0)
    rgba = np.asarray(albedo.convert("RGBA"), dtype=np.uint8)
    quantized = quantize_to_palette(rgba, combined, dither=dither, dither_strength=dither_strength)
    quantized[..., 3] = 255
    return Image.fromarray(quantized, mode="RGBA")


def find_material_maker_executable(repo_root: Optional[Path] = None) -> Optional[Path]:
    """Locate Material Maker via MATERIAL_MAKER_EXE, PATH, or repo-local material_maker_*_windows/."""
    env_override = os.environ.get("MATERIAL_MAKER_EXE")
    if env_override:
        p = Path(env_override)
        if p.is_file():
            return p
    which = shutil.which("material_maker")
    if which:
        return Path(which)
    root = repo_root or REPO_ROOT
    candidates = sorted(
        root.glob("material_maker_*_windows/material_maker.exe"),
        key=lambda p: p.parent.name,
        reverse=True,
    )
    return candidates[0] if candidates else None


def build_export_command(mm_exe: Path, ptex_path: Path, out_dir: Path, target: str = "Blender") -> List[str]:
    """Build the Material Maker headless material export command."""
    return [
        str(mm_exe),
        "--export-material",
        "--target",
        target,
        "-o",
        str(out_dir),
        str(ptex_path),
    ]


def _find_albedo_png(export_dir: Path, tokens: Iterable[str] = ("albedo", "basecolor", "color", "diffuse")) -> Optional[Path]:
    for token in tokens:
        for path in sorted(export_dir.glob("*.png")):
            stem = path.stem.lower()
            if stem == token or stem.endswith(f"_{token}") or stem.endswith(f"-{token}"):
                return path
    return None


def export_ptex_to_labpbr(
    ptex_path: Path,
    out_prefix: Path,
    size: Optional[int] = 16,
    target: str = "Blender",
    flip_green: bool = False,
    metal_id: int = 231,
    is_subsurface: bool = False,
    palettes: Optional[Sequence[str]] = None,
    dither: str = "bayer4",
    timeout: int = 120,
) -> Dict[str, Any]:
    """Export a Material Maker .ptex graph and convert its PBR outputs into LabPBR 1.3 (_n, _s)."""
    mm_exe = find_material_maker_executable()
    if mm_exe is None:
        raise FileNotFoundError(
            "Material Maker executable not found (set MATERIAL_MAKER_EXE or place material_maker_*_windows/ in repo root)."
        )
    src = Path(ptex_path).resolve()
    if not src.is_file():
        raise FileNotFoundError(f".ptex file not found: {src}")

    out_pref = Path(out_prefix).resolve()
    out_pref.parent.mkdir(parents=True, exist_ok=True)

    wait_gd = Path(__file__).resolve().with_name("mm_wait_device.gd")
    override_cfg = mm_exe.parent / "override.cfg"
    previous_override: Optional[bytes] = override_cfg.read_bytes() if override_cfg.is_file() else None
    mm_exit_code = -1

    with tempfile.TemporaryDirectory() as tmp:
        export_dir = Path(tmp) / "mm_out"
        export_dir.mkdir(parents=True, exist_ok=True)
        cmd = build_export_command(mm_exe, src, export_dir, target=target)
        try:
            if wait_gd.is_file():
                override_cfg.write_text(
                    f'[autoload]\n\nmm_wait_device="*{wait_gd.as_posix()}"\n',
                    encoding="utf-8",
                )
            proc = subprocess.run(
                cmd,
                cwd=str(mm_exe.parent),
                capture_output=True,
                text=True,
                timeout=timeout,
                check=False,
            )
            mm_exit_code = proc.returncode
        finally:
            if previous_override is not None:
                override_cfg.write_bytes(previous_override)
            elif override_cfg.is_file():
                override_cfg.unlink()

        exported_pngs = sorted(export_dir.glob("*.png"))
        if not exported_pngs:
            tail = (proc.stderr or proc.stdout)[-800:]
            raise RuntimeError(f"Material Maker export failed (exit={mm_exit_code}, pngs=0): {tail}")

        albedo_src = _find_albedo_png(export_dir)
        albedo_out: Optional[str] = None
        if albedo_src is not None:
            with Image.open(albedo_src) as im:
                conv = im.convert("RGBA")
                if size is not None:
                    conv = conv.resize((size, size), Image.Resampling.NEAREST)
                if palettes:
                    conv = quantize_albedo_to_palettes(conv, palettes, dither=dither)
                dest = out_pref.with_name(f"{out_pref.name}.png")
                conv.save(dest)
                albedo_out = str(dest)

        conv_res = convert_standard_pbr_directory(
            export_dir,
            out_pref,
            size=size,
            flip_green=flip_green,
            metal_id=metal_id,
            is_subsurface=is_subsurface,
        )

    return {
        "ok": bool(conv_res["validation"]["ok"]),
        "mm_exit_code": mm_exit_code,
        "material_maker": str(mm_exe),
        "ptex": str(src),
        "exported_files": [p.name for p in exported_pngs],
        "albedo": albedo_out,
        "normal": conv_res["normal"],
        "specular": conv_res["specular"],
        "validation": conv_res["validation"],
    }


def bake_material_library(
    ptex_dir: Optional[Path] = None,
    out_dir: Optional[Path] = None,
    size: int = 16,
) -> Dict[str, Any]:
    """Bake every entry in MATERIAL_LIBRARY into deterministic Oklab-quantized LabPBR 1.3 caches."""
    base = Path(__file__).resolve().parent
    src_root = Path(ptex_dir).resolve() if ptex_dir else base / "materials_ptex"
    dst_root = Path(out_dir).resolve() if out_dir else base / "baked_materials"
    dst_root.mkdir(parents=True, exist_ok=True)

    reports: Dict[str, Any] = {}
    all_ok = True
    for name, spec in MATERIAL_LIBRARY.items():
        report = export_ptex_to_labpbr(
            src_root / str(spec["ptex"]),
            dst_root / name,
            size=size,
            metal_id=int(spec.get("metal_id", 231)),
            is_subsurface=bool(spec.get("is_subsurface", False)),
            palettes=tuple(spec["palettes"]),
            dither=str(spec.get("dither", "bayer4")),
        )
        reports[name] = {
            "ok": report["ok"],
            "mm_exit_code": report["mm_exit_code"],
            "errors": report["validation"].get("errors", []),
            "warnings": report["validation"].get("warnings", []),
        }
        if not report["ok"]:
            all_ok = False
    return {"ok": all_ok, "out_dir": str(dst_root), "materials": reports}


def _main() -> int:
    parser = argparse.ArgumentParser(description="Material Maker 1.x CLI bridge to LabPBR 1.3.")
    parser.add_argument("ptex", nargs="?", help="Path to .ptex material graph.")
    parser.add_argument("--out-prefix", help="Output path prefix (writes <prefix>.png, _n.png, _s.png).")
    parser.add_argument("--size", type=int, default=16)
    parser.add_argument("--target", default="Blender")
    parser.add_argument("--flip-green", action="store_true")
    parser.add_argument("--subsurface", action="store_true")
    parser.add_argument("--palette", action="append", help="Oklab PALETTES key (repeatable or comma-separated).")
    parser.add_argument("--dither", choices=("none", "bayer4", "floyd"), default="bayer4")
    parser.add_argument("--bake-library", action="store_true", help="Bake all MATERIAL_LIBRARY entries into baked_materials/.")
    parser.add_argument("--check-mm", action="store_true", help="Print detected Material Maker path and exit.")
    args = parser.parse_args()

    if args.check_mm:
        found = find_material_maker_executable()
        print(json.dumps({"found": found is not None, "material_maker": str(found) if found else None}, indent=2))
        return 0 if found is not None else 1
    if args.bake_library:
        report = bake_material_library(size=args.size)
        print(json.dumps(report, indent=2))
        return 0 if report["ok"] else 1
    if not args.ptex or not args.out_prefix:
        parser.error("ptex and --out-prefix are required unless --check-mm or --bake-library is passed.")
    palettes: Optional[List[str]] = None
    if args.palette:
        palettes = [k.strip() for item in args.palette for k in item.split(",") if k.strip()]
    report = export_ptex_to_labpbr(
        Path(args.ptex),
        Path(args.out_prefix),
        size=args.size,
        target=args.target,
        flip_green=args.flip_green,
        is_subsurface=args.subsurface,
        palettes=palettes,
        dither=args.dither,
    )
    print(json.dumps(report, indent=2))
    return 0 if report["ok"] else 1


if __name__ == "__main__":  # pragma: no cover
    raise SystemExit(_main())
