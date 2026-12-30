"""Unified bidirectional P4 (Material Maker 1.8) <-> P5 (Blender 4.5) art pipeline orchestrator."""

from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path
from typing import Any, Dict, List

from PIL import Image

REPO_ROOT = Path(__file__).resolve().parents[2]
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from scripts.model_studio.blender_baker import (
    BOSS_IDS,
    bake_all_entity_uv_ao,
    bake_boss_uv_curvatures,
    build_boss_ao_contact_sheet,
    build_entity_ao_contact_sheet,
    build_pbr_lookdev_contact_sheet,
    find_blender_executable,
    list_entity_bbmodels,
)
from scripts.texture_studio.labpbr_tools import validate_labpbr_files
from scripts.texture_studio.material_maker_bridge import (
    MATERIAL_LIBRARY,
    bake_material_library,
    find_material_maker_executable,
)

BB_ROOT = REPO_ROOT / "scripts" / "model_studio" / "exports" / "blockbench"
EXPORTS_DIR = REPO_ROOT / "scripts" / "model_studio" / "exports"
BAKED_AO_DIR = REPO_ROOT / "scripts" / "texture_studio" / "baked_ao"
BAKED_MATERIALS_DIR = REPO_ROOT / "scripts" / "texture_studio" / "baked_materials"
PTEX_DIR = REPO_ROOT / "scripts" / "texture_studio" / "materials_ptex"

CONTACT_SHEETS: tuple[str, ...] = (
    "boss_ao_contact_sheet.png",
    "entity_ao_contact_sheet.png",
    "pbr_lookdev_contact_sheet.png",
    "entity_pbr_lookdev_sheet.png",
    "arsenal_pbr_lookdev_sheet.png",
    "boss_phases_pbr_lookdev_sheet.png",
)


def get_art_pipeline_status() -> Dict[str, Any]:
    """Inspect local availability of P4/P5 binaries, caches, and rendered contact sheets."""
    mm_exe = find_material_maker_executable()
    blender_exe = find_blender_executable()
    entities = list_entity_bbmodels(BB_ROOT)
    ao_present = [p.stem for p in entities if (BAKED_AO_DIR / f"{p.stem}_ao.png").is_file()]
    curv_present = [p.stem for p in entities if (BAKED_AO_DIR / f"{p.stem}_curv.png").is_file()]
    boss_curv_present = [b for b in BOSS_IDS if (BAKED_AO_DIR / f"{b}_curv.png").is_file()]
    mats_present = [
        name
        for name in MATERIAL_LIBRARY
        if (BAKED_MATERIALS_DIR / f"{name}.png").is_file()
        and (BAKED_MATERIALS_DIR / f"{name}_n.png").is_file()
        and (BAKED_MATERIALS_DIR / f"{name}_s.png").is_file()
    ]
    sheets_present = [name for name in CONTACT_SHEETS if (EXPORTS_DIR / name).is_file()]
    return {
        "material_maker": str(mm_exe) if mm_exe else None,
        "blender": str(blender_exe) if blender_exe else None,
        "entity_ao": {"present": len(ao_present), "expected": len(entities)},
        "entity_curvatures": {"present": len(curv_present), "expected": len(entities)},
        "boss_curvatures": {"present": len(boss_curv_present), "expected": len(BOSS_IDS)},
        "material_library": {"present": len(mats_present), "expected": len(MATERIAL_LIBRARY)},
        "contact_sheets": {"present": sheets_present, "expected": list(CONTACT_SHEETS)},
    }


def check_art_pipeline() -> Dict[str, Any]:
    """Deterministic, CI-safe audit of P4/P5 caches, .ptex graphs, LabPBR pairs, and sheets."""
    errors: List[str] = []

    for name, spec in MATERIAL_LIBRARY.items():
        ptex = PTEX_DIR / str(spec["ptex"])
        if not ptex.is_file():
            errors.append(f"Missing .ptex graph: {ptex}")
            continue
        try:
            data = json.loads(ptex.read_text(encoding="utf-8"))
            if data.get("type") != "graph" or not data.get("connections"):
                errors.append(f"Invalid .ptex graph structure: {ptex.name}")
        except json.JSONDecodeError as exc:
            errors.append(f"Corrupt .ptex JSON ({ptex.name}): {exc}")

        albedo = BAKED_MATERIALS_DIR / f"{name}.png"
        normal = BAKED_MATERIALS_DIR / f"{name}_n.png"
        spec_p = BAKED_MATERIALS_DIR / f"{name}_s.png"
        if not (albedo.is_file() and normal.is_file() and spec_p.is_file()):
            errors.append(f"Missing baked material cache set: {name}")
            continue
        rep = validate_labpbr_files(normal, spec_p)
        if not rep["ok"]:
            errors.append(f"LabPBR audit failed for {name}: {rep['errors']}")

    entities = list_entity_bbmodels(BB_ROOT)
    for bb_path in entities:
        ao_path = BAKED_AO_DIR / f"{bb_path.stem}_ao.png"
        if not ao_path.is_file():
            errors.append(f"Missing entity AO cache: {ao_path.name}")
        curv_path = BAKED_AO_DIR / f"{bb_path.stem}_curv.png"
        if not curv_path.is_file():
            errors.append(f"Missing entity curvature cache: {curv_path.name}")

    for boss_id in BOSS_IDS:
        curv_path = BAKED_AO_DIR / f"{boss_id}_curv.png"
        if not curv_path.is_file():
            errors.append(f"Missing boss curvature cache: {curv_path.name}")
            continue
        with Image.open(curv_path) as im:
            if im.size != (512, 512):
                errors.append(f"Unexpected boss curvature size for {boss_id}: {im.size}")

    for sheet_name in CONTACT_SHEETS:
        sheet_path = EXPORTS_DIR / sheet_name
        if not sheet_path.is_file():
            errors.append(f"Missing contact sheet: {sheet_name}")

    return {
        "ok": len(errors) == 0,
        "errors": errors,
        "status": get_art_pipeline_status(),
    }


def run_art_pipeline_full() -> Dict[str, Any]:
    """Run local end-to-end P4 -> P5 -> Texture Studio -> P5 Look-Dev pipeline."""
    p4_report = bake_material_library(ptex_dir=PTEX_DIR, out_dir=BAKED_MATERIALS_DIR, size=16)
    ao_report = bake_all_entity_uv_ao(BB_ROOT, BAKED_AO_DIR, samples=20, skip_existing=True)
    curv_report = bake_boss_uv_curvatures(BB_ROOT, BAKED_AO_DIR, samples=16)
    tex_proc = subprocess.run(
        [sys.executable, str(REPO_ROOT / "scripts" / "texture_studio" / "build_textures.py"), "--all", "--export-extras", "--pbr", "--check"],
        cwd=str(REPO_ROOT),
        capture_output=True,
        text=True,
        check=False,
    )
    if tex_proc.returncode != 0:
        raise RuntimeError(f"build_textures.py failed:\n{tex_proc.stderr or tex_proc.stdout}")
    boss_sheet = build_boss_ao_contact_sheet(BB_ROOT, EXPORTS_DIR / "boss_ao_contact_sheet.png")
    ent_sheet = build_entity_ao_contact_sheet(BB_ROOT, EXPORTS_DIR / "entity_ao_contact_sheet.png")
    lookdev_sheet = build_pbr_lookdev_contact_sheet(BB_ROOT, EXPORTS_DIR / "pbr_lookdev_contact_sheet.png")
    check = check_art_pipeline()
    return {
        "ok": bool(check["ok"] and p4_report["ok"] and ao_report["ok"] and curv_report["ok"]),
        "p4": p4_report,
        "entity_ao": {"total": ao_report["total"], "baked": len(ao_report["baked"]), "skipped": len(ao_report["skipped"])},
        "boss_curvatures": curv_report["bosses"],
        "sheets": {
            "boss_ao": boss_sheet["size"],
            "entity_ao": ent_sheet["size"],
            "pbr_lookdev": lookdev_sheet["size"],
        },
        "check": check,
    }


def _main() -> int:
    parser = argparse.ArgumentParser(description="Unified P4 (Material Maker) <-> P5 (Blender Cycles) pipeline.")
    group = parser.add_mutually_exclusive_group()
    group.add_argument("--status", action="store_true", help="Report binary/cache/sheet availability.")
    group.add_argument("--check", action="store_true", help="Run CI-safe audit of P4/P5 caches and sheets.")
    group.add_argument("--bake-p4", action="store_true", help="Bake all Material Maker .ptex library entries.")
    group.add_argument("--bake-p5", action="store_true", help="Bake entity AO, boss curvatures, and contact sheets.")
    group.add_argument("--full", action="store_true", help="Run the full bidirectional P4 <-> P5 pipeline.")
    args = parser.parse_args()

    if args.status:
        print(json.dumps(get_art_pipeline_status(), indent=2))
        return 0
    if args.bake_p4:
        res = bake_material_library(ptex_dir=PTEX_DIR, out_dir=BAKED_MATERIALS_DIR, size=16)
        print(json.dumps(res, indent=2))
        return 0 if res["ok"] else 1
    if args.bake_p5:
        ao = bake_all_entity_uv_ao(BB_ROOT, BAKED_AO_DIR, samples=20, skip_existing=True)
        curv = bake_boss_uv_curvatures(BB_ROOT, BAKED_AO_DIR, samples=16)
        boss_s = build_boss_ao_contact_sheet(BB_ROOT, EXPORTS_DIR / "boss_ao_contact_sheet.png")
        ent_s = build_entity_ao_contact_sheet(BB_ROOT, EXPORTS_DIR / "entity_ao_contact_sheet.png")
        look_s = build_pbr_lookdev_contact_sheet(BB_ROOT, EXPORTS_DIR / "pbr_lookdev_contact_sheet.png")
        print(json.dumps({"ok": True, "ao": ao["total"], "curv": list(curv["bosses"].keys()), "sheets": [boss_s["size"], ent_s["size"], look_s["size"]]}, indent=2))
        return 0
    if args.full:
        res = run_art_pipeline_full()
        print(json.dumps(res, indent=2))
        return 0 if res["ok"] else 1

    res = check_art_pipeline()
    print(json.dumps(res, indent=2))
    return 0 if res["ok"] else 1


if __name__ == "__main__":  # pragma: no cover
    raise SystemExit(_main())
