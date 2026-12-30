"""Headless Blender 4.x bridge for baking AO and silhouette reference renders from .bbmodel files."""

from __future__ import annotations

import argparse
import json
import os
import shutil
import subprocess
import tempfile
from pathlib import Path
from typing import Any, Dict, List, Optional

from PIL import Image


def find_blender_executable() -> Optional[Path]:
    """Locate Blender via BLENDER_EXE, PATH, or standard Windows Blender Foundation installs."""
    env_override = os.environ.get("BLENDER_EXE")
    if env_override:
        p = Path(env_override)
        if p.is_file():
            return p
    which = shutil.which("blender")
    if which:
        return Path(which)
    win_root = Path(r"C:\Program Files\Blender Foundation")
    if win_root.is_dir():
        candidates = sorted(
            win_root.glob("Blender */blender.exe"),
            key=lambda p: p.parent.name,
            reverse=True,
        )
        if candidates:
            return candidates[0]
    return None


def _collect_visible_uuids(nodes: List[Any], parent_visible: bool, out: set[str]) -> None:
    for node in nodes:
        if isinstance(node, str):
            if parent_visible:
                out.add(node)
        elif isinstance(node, dict):
            vis = parent_visible and bool(node.get("visibility", True))
            _collect_visible_uuids(node.get("children", []), vis, out)


def load_bbmodel_cubes(bbmodel_path: Path, include_hidden: bool = False) -> Dict[str, Any]:
    """Parse a .bbmodel JSON file into normalized cube descriptors and model bounds."""
    data = json.loads(Path(bbmodel_path).read_text(encoding="utf-8"))
    visible_uuids: set[str] = set()
    if not include_hidden and data.get("outliner"):
        _collect_visible_uuids(data["outliner"], True, visible_uuids)

    cubes: List[Dict[str, Any]] = []
    min_pt = [float("inf"), float("inf"), float("inf")]
    max_pt = [float("-inf"), float("-inf"), float("-inf")]

    for elem in data.get("elements", []):
        if elem.get("type", "cube") != "cube":
            continue
        if not include_hidden:
            if not elem.get("visibility", True):
                continue
            if visible_uuids and elem.get("uuid") not in visible_uuids:
                continue
        inflate = float(elem.get("inflate", 0.0))
        frm = [float(v) - inflate for v in elem["from"]]
        to = [float(v) + inflate for v in elem["to"]]
        size = [max(0.01, to[i] - frm[i]) for i in range(3)]
        center = [(frm[i] + to[i]) * 0.5 for i in range(3)]
        origin = [float(v) for v in elem.get("origin", center)]
        rot = [float(v) for v in elem.get("rotation", [0.0, 0.0, 0.0])]
        # Convert Blockbench Y-up (1/16 block) to Blender Z-up meters: (x, -z, y) / 16
        cubes.append(
            {
                "name": str(elem.get("name", "cube")),
                "from": frm,
                "to": to,
                "size": size,
                "center": center,
                "origin": origin,
                "rotation": rot,
            }
        )
        for i in range(3):
            min_pt[i] = min(min_pt[i], frm[i], to[i])
            max_pt[i] = max(max_pt[i], frm[i], to[i])

    if not cubes:
        min_pt = [0.0, 0.0, 0.0]
        max_pt = [16.0, 16.0, 16.0]

    return {
        "name": str(data.get("name", Path(bbmodel_path).stem)),
        "cubes": cubes,
        "bounds_min": min_pt,
        "bounds_max": max_pt,
    }


def build_blender_ao_script(
    cubes_payload_path: Path,
    out_png: Path,
    size: int = 256,
    samples: int = 16,
) -> str:
    """Generate a self-contained headless Blender 4.x Cycles AO render script."""
    payload_lit = json.dumps(str(Path(cubes_payload_path).resolve()))
    out_lit = json.dumps(str(Path(out_png).resolve()))
    return f"""import json
import math
import bpy
from mathutils import Euler, Vector

PAYLOAD_PATH = {payload_lit}
OUT_PNG = {out_lit}
RENDER_SIZE = {int(size)}
SAMPLES = {int(samples)}

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = SAMPLES
scene.cycles.use_denoising = False
scene.render.film_transparent = True
scene.render.resolution_x = RENDER_SIZE
scene.render.resolution_y = RENDER_SIZE
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "PNG"
scene.render.image_settings.color_mode = "RGBA"
scene.render.filepath = OUT_PNG

mat = bpy.data.materials.new(name="MycelialAO")
mat.use_nodes = True
nodes = mat.node_tree.nodes
links = mat.node_tree.links
nodes.clear()
out_node = nodes.new(type="ShaderNodeOutputMaterial")
emis_node = nodes.new(type="ShaderNodeEmission")
ao_node = nodes.new(type="ShaderNodeAmbientOcclusion")
ao_node.samples = 8
ao_node.inputs["Distance"].default_value = 1.5
links.new(ao_node.outputs["AO"], emis_node.inputs["Color"])
links.new(emis_node.outputs["Emission"], out_node.inputs["Surface"])

with open(PAYLOAD_PATH, "r", encoding="utf-8") as fh:
    payload = json.load(fh)

SCALE = 1.0 / 16.0
for cube in payload["cubes"]:
    sx, sy, sz = cube["size"]
    cx, cy, cz = cube["center"]
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(cx * SCALE, -cz * SCALE, cy * SCALE))
    obj = bpy.context.active_object
    obj.name = cube["name"]
    obj.scale = (sx * SCALE, sz * SCALE, sy * SCALE)
    rx, ry, rz = cube["rotation"]
    if any(abs(a) > 1e-4 for a in (rx, ry, rz)):
        obj.rotation_euler = Euler((math.radians(rx), math.radians(-rz), math.radians(ry)), "XYZ")
    obj.data.materials.append(mat)

bmin = payload["bounds_min"]
bmax = payload["bounds_max"]
center = Vector(((bmin[0] + bmax[0]) * 0.5 * SCALE, -(bmin[2] + bmax[2]) * 0.5 * SCALE, (bmin[1] + bmax[1]) * 0.5 * SCALE))
span = max(bmax[0] - bmin[0], bmax[1] - bmin[1], bmax[2] - bmin[2], 1.0) * SCALE

cam_data = bpy.data.cameras.new(name="IsoCam")
cam_data.type = "ORTHO"
cam_data.ortho_scale = span * 1.45
cam_obj = bpy.data.objects.new("IsoCam", cam_data)
scene.collection.objects.link(cam_obj)
cam_offset = Vector((span * 2.5, -span * 2.5, span * 2.0))
cam_obj.location = center + cam_offset
direction = (center - cam_obj.location).normalized()
cam_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam_obj

bpy.ops.render.render(write_still=True)
"""


def bake_bbmodel_ao(
    bbmodel_path: Path,
    out_png: Path,
    size: int = 256,
    samples: int = 16,
    include_hidden: bool = False,
    timeout: int = 120,
) -> Dict[str, Any]:
    """Run headless Blender to render an orthographic AO/silhouette PNG for a .bbmodel file."""
    blender = find_blender_executable()
    if blender is None:
        raise FileNotFoundError("Blender executable not found (set BLENDER_EXE or install Blender 4.x).")
    payload = load_bbmodel_cubes(bbmodel_path, include_hidden=include_hidden)
    out_path = Path(out_png).resolve()
    out_path.parent.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory() as tmp:
        tmp_dir = Path(tmp)
        payload_path = tmp_dir / "cubes.json"
        script_path = tmp_dir / "bake_ao.py"
        payload_path.write_text(json.dumps(payload), encoding="utf-8")
        script_path.write_text(
            build_blender_ao_script(payload_path, out_path, size=size, samples=samples),
            encoding="utf-8",
        )
        proc = subprocess.run(
            [str(blender), "--background", "--factory-startup", "--python", str(script_path)],
            capture_output=True,
            text=True,
            timeout=timeout,
            check=False,
        )
        if proc.returncode != 0 or not out_path.is_file():
            tail = (proc.stderr or proc.stdout)[-800:]
            raise RuntimeError(f"Blender AO bake failed (exit={proc.returncode}): {tail}")

    with Image.open(out_path) as im:
        width, height = im.size
    return {
        "ok": True,
        "blender": str(blender),
        "out_png": str(out_path),
        "cubes_count": len(payload["cubes"]),
        "width": width,
        "height": height,
    }


def _main() -> int:
    parser = argparse.ArgumentParser(description="Headless Blender 4.x AO/silhouette baker for .bbmodel files.")
    parser.add_argument("bbmodel", nargs="?", help="Path to .bbmodel file.")
    parser.add_argument("--out", help="Output PNG path.")
    parser.add_argument("--size", type=int, default=256)
    parser.add_argument("--samples", type=int, default=16)
    parser.add_argument("--include-hidden", action="store_true")
    parser.add_argument("--check-blender", action="store_true", help="Print detected Blender path and exit.")
    args = parser.parse_args()

    if args.check_blender:
        found = find_blender_executable()
        print(json.dumps({"found": found is not None, "blender": str(found) if found else None}, indent=2))
        return 0 if found is not None else 1
    if not args.bbmodel or not args.out:
        parser.error("bbmodel and --out are required unless --check-blender is passed.")
    result = bake_bbmodel_ao(
        Path(args.bbmodel),
        Path(args.out),
        size=args.size,
        samples=args.samples,
        include_hidden=args.include_hidden,
    )
    print(json.dumps(result, indent=2))
    return 0


if __name__ == "__main__":  # pragma: no cover
    raise SystemExit(_main())
