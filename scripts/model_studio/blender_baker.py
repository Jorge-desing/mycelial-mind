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

from PIL import Image, ImageDraw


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
        faces = {}
        for face_name, face_data in (elem.get("faces") or {}).items():
            if isinstance(face_data, dict) and "uv" in face_data:
                faces[face_name] = [float(v) for v in face_data["uv"]]
        cubes.append(
            {
                "name": str(elem.get("name", "cube")),
                "from": frm,
                "to": to,
                "size": size,
                "center": center,
                "origin": origin,
                "rotation": rot,
                "faces": faces,
            }
        )
        for i in range(3):
            min_pt[i] = min(min_pt[i], frm[i], to[i])
            max_pt[i] = max(max_pt[i], frm[i], to[i])

    if not cubes:
        min_pt = [0.0, 0.0, 0.0]
        max_pt = [16.0, 16.0, 16.0]

    res = data.get("resolution") or {}
    res_w = int(res.get("width", 64))
    res_h = int(res.get("height", 64))

    return {
        "name": str(data.get("name", Path(bbmodel_path).stem)),
        "resolution": [res_w, res_h],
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


def build_blender_uv_ao_script(
    cubes_payload_path: Path,
    out_ao_png: Path,
    samples: int = 24,
) -> str:
    """Generate a headless Blender 4.x bmesh + Cycles script that bakes 3D AO onto .bbmodel UVs."""
    payload_lit = json.dumps(str(Path(cubes_payload_path).resolve()))
    out_lit = json.dumps(str(Path(out_ao_png).resolve()))
    return f"""import json
import math
import bmesh
import bpy
from mathutils import Euler, Matrix, Vector

PAYLOAD_PATH = {payload_lit}
OUT_PNG = {out_lit}
SAMPLES = {int(samples)}

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = SAMPLES
scene.cycles.use_denoising = False
scene.render.bake.margin = 2

with open(PAYLOAD_PATH, "r", encoding="utf-8") as fh:
    payload = json.load(fh)

res_w, res_h = payload["resolution"]
SCALE = 1.0 / 16.0

mesh = bpy.data.meshes.new("BossBakeMesh")
obj = bpy.data.objects.new("BossBakeMesh", mesh)
scene.collection.objects.link(obj)
bm = bmesh.new()
uv_layer = bm.loops.layers.uv.new("UVMap")

def _face_uv(face_name, uv_rect):
    u0, v0, u1, v1 = uv_rect
    # Convert Blockbench top-down pixels to Blender bottom-up normalized UV
    return (u0 / res_w, 1.0 - v0 / res_h, u1 / res_w, 1.0 - v1 / res_h)

for cube in payload["cubes"]:
    sx, sy, sz = cube["size"]
    cx, cy, cz = cube["center"]
    rx, ry, rz = cube["rotation"]
    faces_uv = cube.get("faces") or {{}}
    loc = Matrix.Translation(Vector((cx * SCALE, -cz * SCALE, cy * SCALE)))
    rot = Euler((math.radians(rx), math.radians(-rz), math.radians(ry)), "XYZ").to_matrix().to_4x4()
    scl = Matrix.Diagonal((sx * SCALE, sz * SCALE, sy * SCALE, 1.0))
    mat_xform = loc @ rot @ scl
    ret = bmesh.ops.create_cube(bm, size=1.0, matrix=mat_xform)
    verts = ret["verts"]
    vert_set = set(verts)
    for f in bm.faces:
        if not all(v in vert_set for v in f.verts):
            continue
        # Local normal before cube rotation
        ln = rot.to_3x3().inverted() @ f.normal
        ax, ay, az = abs(ln.x), abs(ln.y), abs(ln.z)
        if ax >= ay and ax >= az:
            fname = "east" if ln.x > 0 else "west"
        elif az >= ax and az >= ay:
            fname = "up" if ln.z > 0 else "down"
        else:
            fname = "north" if ln.y > 0 else "south"
        uv_rect = faces_uv.get(fname)
        if uv_rect is None:
            continue
        u0, v0, u1, v1 = _face_uv(fname, uv_rect)
        local_pts = [mat_xform.inverted() @ loop.vert.co for loop in f.loops]
        if fname in ("east", "west"):
            us = [p.y for p in local_pts]
            vs = [p.z for p in local_pts]
        elif fname in ("north", "south"):
            us = [p.x for p in local_pts]
            vs = [p.z for p in local_pts]
        else:
            us = [p.x for p in local_pts]
            vs = [p.y for p in local_pts]
        umin, umax = min(us), max(us)
        vmin, vmax = min(vs), max(vs)
        du = max(1e-6, umax - umin)
        dv = max(1e-6, vmax - vmin)
        for loop, pu, pv in zip(f.loops, us, vs):
            fu = (pu - umin) / du
            fv = (pv - vmin) / dv
            loop[uv_layer].uv = (u0 + (u1 - u0) * fu, v1 + (v0 - v1) * fv)

bm.to_mesh(mesh)
bm.free()

bake_img = bpy.data.images.new("BakedAO", width=res_w, height=res_h, alpha=False, float_buffer=False)
bake_img.colorspace_settings.name = "Non-Color"

mat = bpy.data.materials.new(name="BakeMat")
mat.use_nodes = True
nodes = mat.node_tree.nodes
tex_node = nodes.new(type="ShaderNodeTexImage")
tex_node.image = bake_img
nodes.active = tex_node
obj.data.materials.append(mat)

bpy.ops.object.select_all(action="DESELECT")
obj.select_set(True)
bpy.context.view_layer.objects.active = obj
bpy.ops.object.bake(type="AO", margin=2, use_clear=True)

bake_img.filepath_raw = OUT_PNG
bake_img.file_format = "PNG"
bake_img.save()
"""


def bake_bbmodel_uv_ao(
    bbmodel_path: Path,
    out_ao_png: Path,
    samples: int = 24,
    include_hidden: bool = True,
    timeout: int = 180,
) -> Dict[str, Any]:
    """Bake 3D raytraced Cycles Ambient Occlusion onto the exact UV atlas of a .bbmodel file."""
    blender = find_blender_executable()
    if blender is None:
        raise FileNotFoundError("Blender executable not found (set BLENDER_EXE or install Blender 4.x).")
    payload = load_bbmodel_cubes(bbmodel_path, include_hidden=include_hidden)
    out_path = Path(out_ao_png).resolve()
    out_path.parent.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory() as tmp:
        tmp_dir = Path(tmp)
        payload_path = tmp_dir / "cubes.json"
        script_path = tmp_dir / "bake_uv_ao.py"
        payload_path.write_text(json.dumps(payload), encoding="utf-8")
        script_path.write_text(build_blender_uv_ao_script(payload_path, out_path, samples=samples), encoding="utf-8")
        proc = subprocess.run(
            [str(blender), "--background", "--factory-startup", "--python", str(script_path)],
            capture_output=True,
            text=True,
            timeout=timeout,
            check=False,
        )
        if proc.returncode != 0 or not out_path.is_file():
            tail = (proc.stderr or proc.stdout)[-800:]
            raise RuntimeError(f"Blender UV AO bake failed (exit={proc.returncode}): {tail}")

    with Image.open(out_path) as im:
        width, height = im.size
    return {
        "ok": True,
        "blender": str(blender),
        "out_ao_png": str(out_path),
        "cubes_count": len(payload["cubes"]),
        "width": width,
        "height": height,
    }


def build_boss_ao_contact_sheet(
    bb_root: Path,
    out_png: Path,
    size: int = 256,
    samples: int = 12,
) -> Dict[str, Any]:
    """Render orthographic Blender AO/silhouette previews of the 3 bosses + 4 monumental blocks."""
    targets = [
        ("spore_behemoth", bb_root / "spore_behemoth.bbmodel"),
        ("hive_core", bb_root / "hive_core.bbmodel"),
        ("apex_matriarch", bb_root / "apex_matriarch.bbmodel"),
        ("hive_altar", bb_root / "blocks" / "hive_altar.bbmodel"),
        ("matriarch_altar", bb_root / "blocks" / "matriarch_altar.bbmodel"),
        ("purification_pylon", bb_root / "blocks" / "purification_pylon.bbmodel"),
        ("synaptic_research_bench", bb_root / "blocks" / "synaptic_research_bench.bbmodel"),
    ]
    cols = 4
    rows = (len(targets) + cols - 1) // cols
    pad = 16
    label_h = 22
    cell_w = size
    cell_h = size + label_h
    sheet = Image.new("RGBA", (pad + cols * (cell_w + pad), pad + rows * (cell_h + pad)), (22, 20, 28, 255))
    draw = ImageDraw.Draw(sheet)

    rendered = []
    with tempfile.TemporaryDirectory() as tmp:
        tmp_dir = Path(tmp)
        for idx, (label, bb_path) in enumerate(targets):
            if not bb_path.is_file():
                continue
            cell_png = tmp_dir / f"{label}.png"
            bake_bbmodel_ao(bb_path, cell_png, size=size, samples=samples, include_hidden=False)
            col = idx % cols
            row = idx // cols
            x0 = pad + col * (cell_w + pad)
            y0 = pad + row * (cell_h + pad)
            with Image.open(cell_png) as im:
                sheet.alpha_composite(im.convert("RGBA"), (x0, y0))
            draw.text((x0 + 4, y0 + size + 4), label, fill=(235, 232, 224, 255))
            rendered.append(label)

    out_path = Path(out_png).resolve()
    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)
    return {"ok": True, "out_png": str(out_path), "rendered": rendered, "size": list(sheet.size)}


def list_entity_bbmodels(bb_root: Path) -> List[Path]:
    """Return sorted root-level entity .bbmodel files inside exports/blockbench/."""
    root = Path(bb_root)
    return sorted(p for p in root.glob("*.bbmodel") if p.is_file())


def bake_all_entity_uv_ao(
    bb_root: Path,
    out_dir: Path,
    samples: int = 20,
    skip_existing: bool = False,
) -> Dict[str, Any]:
    """Bake 3D raytraced Cycles UV Ambient Occlusion for all root entity .bbmodel files."""
    targets = list_entity_bbmodels(bb_root)
    out_path = Path(out_dir).resolve()
    out_path.mkdir(parents=True, exist_ok=True)

    baked: List[str] = []
    skipped: List[str] = []
    results: Dict[str, Any] = {}
    for bb_path in targets:
        entity_id = bb_path.stem
        dest = out_path / f"{entity_id}_ao.png"
        if skip_existing and dest.is_file():
            with Image.open(dest) as im:
                results[entity_id] = {"skipped": True, "width": im.width, "height": im.height}
            skipped.append(entity_id)
            continue
        res = bake_bbmodel_uv_ao(bb_path, dest, samples=samples, include_hidden=True)
        results[entity_id] = {
            "skipped": False,
            "cubes_count": res["cubes_count"],
            "width": res["width"],
            "height": res["height"],
        }
        baked.append(entity_id)

    return {
        "ok": True,
        "total": len(targets),
        "baked": baked,
        "skipped": skipped,
        "out_dir": str(out_path),
        "results": results,
    }


def build_entity_ao_contact_sheet(
    bb_root: Path,
    out_png: Path,
    size: int = 192,
    samples: int = 10,
) -> Dict[str, Any]:
    """Render a 5x4 orthographic Blender AO/silhouette contact sheet for all 20 entities."""
    targets = list_entity_bbmodels(bb_root)
    cols = 5
    rows = max(1, (len(targets) + cols - 1) // cols)
    pad = 14
    label_h = 20
    cell_w = size
    cell_h = size + label_h
    sheet = Image.new("RGBA", (pad + cols * (cell_w + pad), pad + rows * (cell_h + pad)), (22, 20, 28, 255))
    draw = ImageDraw.Draw(sheet)

    rendered: List[str] = []
    with tempfile.TemporaryDirectory() as tmp:
        tmp_dir = Path(tmp)
        for idx, bb_path in enumerate(targets):
            label = bb_path.stem
            cell_png = tmp_dir / f"{label}.png"
            bake_bbmodel_ao(bb_path, cell_png, size=size, samples=samples, include_hidden=False)
            col = idx % cols
            row = idx // cols
            x0 = pad + col * (cell_w + pad)
            y0 = pad + row * (cell_h + pad)
            with Image.open(cell_png) as im:
                sheet.alpha_composite(im.convert("RGBA"), (x0, y0))
            draw.text((x0 + 4, y0 + size + 3), label, fill=(235, 232, 224, 255))
            rendered.append(label)

    out_path = Path(out_png).resolve()
    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)
    return {"ok": True, "out_png": str(out_path), "rendered": rendered, "size": list(sheet.size)}


def _main() -> int:
    parser = argparse.ArgumentParser(description="Headless Blender 4.x AO/silhouette baker for .bbmodel files.")
    parser.add_argument("bbmodel", nargs="?", help="Path to .bbmodel file.")
    parser.add_argument("--out", help="Output PNG path.")
    parser.add_argument("--size", type=int, default=256)
    parser.add_argument("--samples", type=int, default=16)
    parser.add_argument("--include-hidden", action="store_true")
    parser.add_argument("--bake-uv-ao", action="store_true", help="Bake 3D AO onto the .bbmodel UV atlas.")
    parser.add_argument("--skip-existing", action="store_true", help="Skip already baked entity AO PNGs.")
    parser.add_argument(
        "--bake-all-entity-ao",
        metavar="OUT_DIR",
        help="Bake Cycles UV AO for all root entity .bbmodel files into OUT_DIR.",
    )
    parser.add_argument(
        "--entity-contact-sheet",
        metavar="OUT_PNG",
        help="Render a 5x4 AO/silhouette contact sheet for all root entity .bbmodel files.",
    )
    parser.add_argument(
        "--boss-contact-sheet",
        metavar="OUT_PNG",
        help="Render AO/silhouette contact sheet for the 3 bosses and 4 monumental blocks.",
    )
    parser.add_argument("--check-blender", action="store_true", help="Print detected Blender path and exit.")
    args = parser.parse_args()

    bb_root = Path(__file__).resolve().parent / "exports" / "blockbench"
    if args.check_blender:
        found = find_blender_executable()
        print(json.dumps({"found": found is not None, "blender": str(found) if found else None}, indent=2))
        return 0 if found is not None else 1
    if args.bake_all_entity_ao:
        result = bake_all_entity_uv_ao(
            bb_root,
            Path(args.bake_all_entity_ao),
            samples=args.samples,
            skip_existing=args.skip_existing,
        )
        print(json.dumps(result, indent=2))
        return 0
    if args.entity_contact_sheet:
        result = build_entity_ao_contact_sheet(
            bb_root,
            Path(args.entity_contact_sheet),
            size=args.size,
            samples=args.samples,
        )
        print(json.dumps(result, indent=2))
        return 0
    if args.boss_contact_sheet:
        result = build_boss_ao_contact_sheet(bb_root, Path(args.boss_contact_sheet), size=args.size, samples=args.samples)
        print(json.dumps(result, indent=2))
        return 0
    if not args.bbmodel or not args.out:
        parser.error("bbmodel and --out are required unless --check-blender or --boss-contact-sheet is passed.")
    if args.bake_uv_ao:
        result = bake_bbmodel_uv_ao(
            Path(args.bbmodel),
            Path(args.out),
            samples=args.samples,
            include_hidden=args.include_hidden or True,
        )
    else:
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
