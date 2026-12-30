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


def _is_group_visible_for_stage(
    group_name: str,
    default_vis: bool,
    model_id: str,
    phase: Optional[int],
    rank: Optional[str],
) -> bool:
    low = group_name.lower()
    if phase is None and rank is None:
        return default_vis
    eff_phase = phase if phase is not None else 1
    eff_rank = (rank or "BASE").upper()
    if low == "phase2_armor_shell" and model_id == "hive_core":
        return eff_phase == 2
    if low.startswith(("phase3_", "p3_")):
        return eff_phase >= 3
    if low.startswith(("phase2_", "p2_")):
        return eff_phase >= 2
    if low.startswith("elite_"):
        return eff_rank == "ELITE"
    if low.startswith("mutated_"):
        return eff_rank in ("MUTATED", "ELITE")
    return True


def _collect_visible_uuids(
    nodes: List[Any],
    parent_visible: bool,
    out: set[str],
    model_id: str = "",
    phase: Optional[int] = None,
    rank: Optional[str] = None,
) -> None:
    for node in nodes:
        if isinstance(node, str):
            if parent_visible:
                out.add(node)
        elif isinstance(node, dict):
            gname = str(node.get("name", ""))
            gvis = _is_group_visible_for_stage(gname, bool(node.get("visibility", True)), model_id, phase, rank)
            vis = parent_visible and gvis
            _collect_visible_uuids(node.get("children", []), vis, out, model_id=model_id, phase=phase, rank=rank)


def load_bbmodel_cubes(
    bbmodel_path: Path,
    include_hidden: bool = False,
    phase: Optional[int] = None,
    rank: Optional[str] = None,
) -> Dict[str, Any]:
    """Parse a .bbmodel JSON file into normalized cube descriptors and model bounds."""
    data = json.loads(Path(bbmodel_path).read_text(encoding="utf-8"))
    model_id = str(data.get("name", Path(bbmodel_path).stem))
    visible_uuids: set[str] = set()
    if not include_hidden and data.get("outliner"):
        _collect_visible_uuids(data["outliner"], True, visible_uuids, model_id=model_id, phase=phase, rank=rank)

    cubes: List[Dict[str, Any]] = []
    min_pt = [float("inf"), float("inf"), float("inf")]
    max_pt = [float("-inf"), float("-inf"), float("-inf")]

    for elem in data.get("elements", []):
        if elem.get("type", "cube") != "cube":
            continue
        if not include_hidden:
            if phase is None and rank is None and not elem.get("visibility", True):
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
        face_textures = {}
        for face_name, face_data in (elem.get("faces") or {}).items():
            if isinstance(face_data, dict):
                if "uv" in face_data:
                    faces[face_name] = [float(v) for v in face_data["uv"]]
                tex_idx = face_data.get("texture")
                if isinstance(tex_idx, int) and tex_idx >= 0:
                    face_textures[face_name] = tex_idx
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
                "face_textures": face_textures,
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
    textures = [
        {
            "name": str(t.get("name", "")),
            "relative_path": str(t.get("relative_path", "")),
        }
        for t in (data.get("textures") or [])
        if isinstance(t, dict)
    ]

    return {
        "name": str(data.get("name", Path(bbmodel_path).stem)),
        "resolution": [res_w, res_h],
        "cubes": cubes,
        "textures": textures,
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


BOSS_IDS: tuple[str, ...] = ("spore_behemoth", "hive_core", "apex_matriarch")


def build_blender_uv_curvature_script(
    cubes_payload_path: Path,
    out_curv_png: Path,
    samples: int = 16,
) -> str:
    """Generate a headless Blender 4.x Cycles script baking edge curvature (Bevel + AO) onto UVs."""
    payload_lit = json.dumps(str(Path(cubes_payload_path).resolve()))
    out_lit = json.dumps(str(Path(out_curv_png).resolve()))
    return f"""import json
import math
import bpy
import bmesh
from mathutils import Euler, Vector

PAYLOAD_PATH = {payload_lit}
OUT_PNG = {out_lit}
SAMPLES = {int(samples)}

with open(PAYLOAD_PATH, "r", encoding="utf-8") as handle:
    payload = json.load(handle)

res_w, res_h = payload["resolution"]
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = SAMPLES
scene.cycles.use_denoising = False

def bb_to_bl(pt):
    return Vector((pt[0] / 16.0, -pt[2] / 16.0, pt[1] / 16.0))

def add_uv_cube(cube):
    frm = cube["from"]
    to = cube["to"]
    corners = [
        bb_to_bl([frm[0], frm[1], frm[2]]),
        bb_to_bl([to[0],  frm[1], frm[2]]),
        bb_to_bl([to[0],  to[1],  frm[2]]),
        bb_to_bl([frm[0], to[1],  frm[2]]),
        bb_to_bl([frm[0], frm[1], to[2]]),
        bb_to_bl([to[0],  frm[1], to[2]]),
        bb_to_bl([to[0],  to[1],  to[2]]),
        bb_to_bl([frm[0], to[1],  to[2]]),
    ]
    face_defs = [
        ("north", [0, 3, 2, 1]),
        ("south", [5, 6, 7, 4]),
        ("east",  [1, 2, 6, 5]),
        ("west",  [4, 7, 3, 0]),
        ("up",    [3, 7, 6, 2]),
        ("down",  [4, 0, 1, 5]),
    ]
    mesh = bpy.data.meshes.new(cube["name"])
    bm = bmesh.new()
    verts = [bm.verts.new(c) for c in corners]
    uv_layer = bm.loops.layers.uv.new("UVMap")
    faces_uv = cube.get("faces") or {{}}
    for fname, idxs in face_defs:
        try:
            f = bm.faces.new([verts[i] for i in idxs])
        except ValueError:
            continue
        uv_box = faces_uv.get(fname)
        if uv_box and len(uv_box) == 4:
            u0, v0, u1, v1 = [float(x) for x in uv_box]
            coords = [
                (u0 / res_w, 1.0 - v1 / res_h),
                (u0 / res_w, 1.0 - v0 / res_h),
                (u1 / res_w, 1.0 - v0 / res_h),
                (u1 / res_w, 1.0 - v1 / res_h),
            ]
            for loop, uv in zip(f.loops, coords):
                loop[uv_layer].uv = uv
    bm.normal_update()
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(cube["name"], mesh)
    scene.collection.objects.link(obj)
    rot = cube.get("rotation") or [0.0, 0.0, 0.0]
    if any(abs(r) > 1e-4 for r in rot):
        origin = bb_to_bl(cube.get("origin", cube["center"]))
        for v in mesh.vertices:
            v.co -= origin
        obj.location = origin
        rx, ry, rz = [math.radians(a) for a in rot]
        obj.rotation_euler = Euler((rx, -rz, ry), "XYZ")
    return obj

objs = [add_uv_cube(c) for c in payload["cubes"]]
bpy.ops.object.select_all(action="DESELECT")
for o in objs:
    o.select_set(True)
bpy.context.view_layer.objects.active = objs[0]
bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
bpy.ops.object.join()
joined = bpy.context.view_layer.objects.active

# Bevel normal delta detects convex voxel edges; AO darkens inner cavities.
mat = bpy.data.materials.new("CurvBakeMat")
mat.use_nodes = True
nodes = mat.node_tree.nodes
links = mat.node_tree.links
nodes.clear()

geom = nodes.new("ShaderNodeNewGeometry")
bevel = nodes.new("ShaderNodeBevel")
bevel.samples = 4
bevel.inputs["Radius"].default_value = 0.055

vdist = nodes.new("ShaderNodeVectorMath")
vdist.operation = "DISTANCE"
links.new(geom.outputs["Normal"], vdist.inputs[0])
links.new(bevel.outputs["Normal"], vdist.inputs[1])

ao = nodes.new("ShaderNodeAmbientOcclusion")
ao.samples = 8
ao.inputs["Distance"].default_value = 0.45

edge_scale = nodes.new("ShaderNodeMath")
edge_scale.operation = "MULTIPLY"
edge_scale.inputs[1].default_value = 0.48
links.new(vdist.outputs["Value"], edge_scale.inputs[0])

ao_inv = nodes.new("ShaderNodeMath")
ao_inv.operation = "SUBTRACT"
ao_inv.inputs[0].default_value = 1.0
links.new(ao.outputs["AO"], ao_inv.inputs[1])

cav_scale = nodes.new("ShaderNodeMath")
cav_scale.operation = "MULTIPLY"
cav_scale.inputs[1].default_value = 0.36
links.new(ao_inv.outputs["Value"], cav_scale.inputs[0])

plus_edge = nodes.new("ShaderNodeMath")
plus_edge.operation = "ADD"
plus_edge.inputs[0].default_value = 0.50
links.new(edge_scale.outputs["Value"], plus_edge.inputs[1])

curv_val = nodes.new("ShaderNodeMath")
curv_val.operation = "SUBTRACT"
curv_val.use_clamp = True
links.new(plus_edge.outputs["Value"], curv_val.inputs[0])
links.new(cav_scale.outputs["Value"], curv_val.inputs[1])

emit = nodes.new("ShaderNodeEmission")
links.new(curv_val.outputs["Value"], emit.inputs["Color"])
out = nodes.new("ShaderNodeOutputMaterial")
links.new(emit.outputs["Emission"], out.inputs["Surface"])

bake_img = bpy.data.images.new("CurvBakeTarget", width=res_w, height=res_h, alpha=False, float_buffer=False)
bake_img.colorspace_settings.name = "Non-Color"
tex_node = nodes.new("ShaderNodeTexImage")
tex_node.image = bake_img
nodes.active = tex_node

joined.data.materials.clear()
joined.data.materials.append(mat)
bpy.ops.object.select_all(action="DESELECT")
joined.select_set(True)
bpy.context.view_layer.objects.active = joined

bpy.ops.object.bake(type="EMIT", margin=2, use_clear=True)
bake_img.filepath_raw = OUT_PNG
bake_img.file_format = "PNG"
bake_img.save()
"""


def bake_bbmodel_uv_curvature(
    bbmodel_path: Path,
    out_curv_png: Path,
    samples: int = 16,
    include_hidden: bool = True,
    timeout: int = 180,
) -> Dict[str, Any]:
    """Bake 3D edge curvature + cavity mask onto the exact UV atlas of a .bbmodel file."""
    blender = find_blender_executable()
    if blender is None:
        raise FileNotFoundError("Blender executable not found (set BLENDER_EXE or install Blender 4.x).")
    payload = load_bbmodel_cubes(bbmodel_path, include_hidden=include_hidden)
    out_path = Path(out_curv_png).resolve()
    out_path.parent.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory() as tmp:
        tmp_dir = Path(tmp)
        payload_path = tmp_dir / "cubes.json"
        script_path = tmp_dir / "bake_uv_curv.py"
        payload_path.write_text(json.dumps(payload), encoding="utf-8")
        script_path.write_text(build_blender_uv_curvature_script(payload_path, out_path, samples=samples), encoding="utf-8")
        proc = subprocess.run(
            [str(blender), "--background", "--factory-startup", "--python", str(script_path)],
            capture_output=True,
            text=True,
            timeout=timeout,
            check=False,
        )
        if proc.returncode != 0 or not out_path.is_file():
            tail = (proc.stderr or proc.stdout)[-800:]
            raise RuntimeError(f"Blender UV curvature bake failed (exit={proc.returncode}): {tail}")

    with Image.open(out_path) as im:
        width, height = im.size
    return {
        "ok": True,
        "blender": str(blender),
        "out_curv_png": str(out_path),
        "cubes_count": len(payload["cubes"]),
        "width": width,
        "height": height,
    }


def bake_boss_uv_curvatures(bb_root: Path, out_dir: Path, samples: int = 16) -> Dict[str, Any]:
    """Bake 3D Cycles UV curvature masks for the 3 bosses into out_dir."""
    dst = Path(out_dir).resolve()
    dst.mkdir(parents=True, exist_ok=True)
    results: Dict[str, Any] = {}
    for boss_id in BOSS_IDS:
        bb_path = Path(bb_root) / f"{boss_id}.bbmodel"
        res = bake_bbmodel_uv_curvature(bb_path, dst / f"{boss_id}_curv.png", samples=samples, include_hidden=True)
        results[boss_id] = {"width": res["width"], "height": res["height"], "cubes_count": res["cubes_count"]}
    return {"ok": True, "out_dir": str(dst), "bosses": results}


def build_blender_pbr_lookdev_script(
    cubes_payload_path: Path,
    out_png: Path,
    material_slots: List[Dict[str, str]],
    size: int = 256,
    samples: int = 20,
    fixed_bounds: Optional[tuple[List[float], List[float]]] = None,
) -> str:
    """Generate a headless Blender 4.x Cycles Principled BSDF look-dev render script."""
    payload_lit = json.dumps(str(Path(cubes_payload_path).resolve()))
    out_lit = json.dumps(str(Path(out_png).resolve()))
    slots_lit = json.dumps(material_slots)
    fixed_lit = json.dumps(list(fixed_bounds) if fixed_bounds is not None else None)
    return f"""import json
import math
import bpy
import bmesh
from mathutils import Euler, Vector

PAYLOAD_PATH = {payload_lit}
OUT_PNG = {out_lit}
MATERIAL_SLOTS = json.loads({json.dumps(slots_lit)})
FIXED_BOUNDS = json.loads({json.dumps(fixed_lit)})
RENDER_SIZE = {int(size)}
SAMPLES = {int(samples)}

with open(PAYLOAD_PATH, "r", encoding="utf-8") as handle:
    payload = json.load(handle)

res_w, res_h = payload["resolution"]
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = SAMPLES
scene.cycles.use_denoising = False
scene.render.resolution_x = RENDER_SIZE
scene.render.resolution_y = RENDER_SIZE
scene.render.film_transparent = True
scene.view_settings.view_transform = "Standard"

def load_img(path, colorspace):
    img = bpy.data.images.load(path, check_existing=True)
    img.colorspace_settings.name = colorspace
    return img

def build_slot_material(idx, slot):
    mat = bpy.data.materials.new(f"PbrSlot_{{idx}}")
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    links = mat.node_tree.links
    nodes.clear()
    out = nodes.new("ShaderNodeOutputMaterial")
    bsdf = nodes.new("ShaderNodeBsdfPrincipled")
    links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])

    if slot.get("albedo"):
        t_alb = nodes.new("ShaderNodeTexImage")
        t_alb.image = load_img(slot["albedo"], "sRGB")
        t_alb.interpolation = "Closest"
        links.new(t_alb.outputs["Color"], bsdf.inputs["Base Color"])
        links.new(t_alb.outputs["Alpha"], bsdf.inputs["Alpha"])
        if slot.get("emissive"):
            t_em = nodes.new("ShaderNodeTexImage")
            t_em.image = load_img(slot["emissive"], "Non-Color")
            t_em.interpolation = "Closest"
            em_mul = nodes.new("ShaderNodeMath")
            em_mul.operation = "MULTIPLY"
            em_mul.inputs[1].default_value = 2.4
            links.new(t_em.outputs["Color"], em_mul.inputs[0])
            links.new(t_alb.outputs["Color"], bsdf.inputs["Emission Color"])
            links.new(em_mul.outputs["Value"], bsdf.inputs["Emission Strength"])
    if slot.get("roughness"):
        t_r = nodes.new("ShaderNodeTexImage")
        t_r.image = load_img(slot["roughness"], "Non-Color")
        t_r.interpolation = "Closest"
        links.new(t_r.outputs["Color"], bsdf.inputs["Roughness"])
    if slot.get("metallic"):
        t_m = nodes.new("ShaderNodeTexImage")
        t_m.image = load_img(slot["metallic"], "Non-Color")
        t_m.interpolation = "Closest"
        links.new(t_m.outputs["Color"], bsdf.inputs["Metallic"])
    if slot.get("normal"):
        t_n = nodes.new("ShaderNodeTexImage")
        t_n.image = load_img(slot["normal"], "Non-Color")
        t_n.interpolation = "Closest"
        nmap = nodes.new("ShaderNodeNormalMap")
        nmap.inputs["Strength"].default_value = 0.75
        links.new(t_n.outputs["Color"], nmap.inputs["Color"])
        links.new(nmap.outputs["Normal"], bsdf.inputs["Normal"])
    return mat

materials = [build_slot_material(i, s) for i, s in enumerate(MATERIAL_SLOTS)]
if not materials:
    materials = [bpy.data.materials.new("FallbackMat")]

def bb_to_bl(pt):
    return Vector((pt[0] / 16.0, -pt[2] / 16.0, pt[1] / 16.0))

def add_pbr_cube(cube):
    frm = cube["from"]
    to = cube["to"]
    corners = [
        bb_to_bl([frm[0], frm[1], frm[2]]),
        bb_to_bl([to[0],  frm[1], frm[2]]),
        bb_to_bl([to[0],  to[1],  frm[2]]),
        bb_to_bl([frm[0], to[1],  frm[2]]),
        bb_to_bl([frm[0], frm[1], to[2]]),
        bb_to_bl([to[0],  frm[1], to[2]]),
        bb_to_bl([to[0],  to[1],  to[2]]),
        bb_to_bl([frm[0], to[1],  to[2]]),
    ]
    face_defs = [
        ("north", [0, 3, 2, 1]),
        ("south", [5, 6, 7, 4]),
        ("east",  [1, 2, 6, 5]),
        ("west",  [4, 7, 3, 0]),
        ("up",    [3, 7, 6, 2]),
        ("down",  [4, 0, 1, 5]),
    ]
    mesh = bpy.data.meshes.new(cube["name"])
    for m in materials:
        mesh.materials.append(m)
    bm = bmesh.new()
    verts = [bm.verts.new(c) for c in corners]
    uv_layer = bm.loops.layers.uv.new("UVMap")
    faces_uv = cube.get("faces") or {{}}
    faces_tex = cube.get("face_textures") or {{}}
    for fname, idxs in face_defs:
        try:
            f = bm.faces.new([verts[i] for i in idxs])
        except ValueError:
            continue
        t_idx = int(faces_tex.get(fname, 0))
        if 0 <= t_idx < len(materials):
            f.material_index = t_idx
        uv_box = faces_uv.get(fname)
        if uv_box and len(uv_box) == 4:
            u0, v0, u1, v1 = [float(x) for x in uv_box]
            coords = [
                (u0 / res_w, 1.0 - v1 / res_h),
                (u0 / res_w, 1.0 - v0 / res_h),
                (u1 / res_w, 1.0 - v0 / res_h),
                (u1 / res_w, 1.0 - v1 / res_h),
            ]
            for loop, uv in zip(f.loops, coords):
                loop[uv_layer].uv = uv
    bm.normal_update()
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(cube["name"], mesh)
    scene.collection.objects.link(obj)
    rot = cube.get("rotation") or [0.0, 0.0, 0.0]
    if any(abs(r) > 1e-4 for r in rot):
        origin = bb_to_bl(cube.get("origin", cube["center"]))
        for v in mesh.vertices:
            v.co -= origin
        obj.location = origin
        rx, ry, rz = [math.radians(a) for a in rot]
        obj.rotation_euler = Euler((rx, -rz, ry), "XYZ")
    return obj

for c in payload["cubes"]:
    add_pbr_cube(c)

if FIXED_BOUNDS is not None:
    bmin = bb_to_bl(FIXED_BOUNDS[0])
    bmax = bb_to_bl(FIXED_BOUNDS[1])
else:
    bmin = bb_to_bl(payload["bounds_min"])
    bmax = bb_to_bl(payload["bounds_max"])
center = (bmin + bmax) * 0.5
span = max(abs(bmax.x - bmin.x), abs(bmax.y - bmin.y), abs(bmax.z - bmin.z), 0.5)

# Three-point studio lighting + low ambient world
world = bpy.data.worlds.new("LookdevWorld")
world.use_nodes = True
bg = world.node_tree.nodes.get("Background")
bg.inputs["Color"].default_value = (0.14, 0.13, 0.18, 1.0)
bg.inputs["Strength"].default_value = 0.65
scene.world = world

def add_area_light(name, offset, energy, color, light_size):
    ldata = bpy.data.lights.new(name, type="AREA")
    ldata.energy = energy
    ldata.color = color
    ldata.size = light_size
    lobj = bpy.data.objects.new(name, ldata)
    scene.collection.objects.link(lobj)
    lobj.location = center + Vector(offset) * span
    direction = center - lobj.location
    lobj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()

add_area_light("KeyLight", (1.6, -1.8, 2.0), 42.0 * span * span, (1.0, 0.94, 0.86), span * 1.4)
add_area_light("RimLight", (-1.8, 1.6, 1.5), 26.0 * span * span, (0.68, 0.82, 1.0), span * 1.2)
add_area_light("FillLight", (-1.5, -1.5, 0.6), 14.0 * span * span, (0.85, 0.78, 1.0), span * 1.8)

cam_data = bpy.data.cameras.new("Cam")
cam_data.type = "ORTHO"
cam_data.ortho_scale = span * 1.45
cam_obj = bpy.data.objects.new("Cam", cam_data)
scene.collection.objects.link(cam_obj)
cam_obj.location = center + Vector((span * 2.1, -span * 2.1, span * 1.55))
direction = center - cam_obj.location
cam_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
scene.camera = cam_obj

scene.render.filepath = OUT_PNG
bpy.ops.render.render(write_still=True)
"""


def _resolve_bbmodel_material_slots(
    bbmodel_path: Path,
    payload: Dict[str, Any],
    work_dir: Path,
    rank: Optional[str] = None,
) -> List[Dict[str, str]]:
    """Resolve .bbmodel texture entries to albedo PNGs plus unpacked LabPBR 1.3 maps."""
    import sys as _sys

    repo_root = Path(__file__).resolve().parents[2]
    if str(repo_root) not in _sys.path:
        _sys.path.insert(0, str(repo_root))
    from scripts.texture_studio.labpbr_tools import unpack_labpbr_files

    rank_suffix = f"_{rank.lower()}" if rank and rank.upper() in ("MUTATED", "ELITE") else ""
    slots: List[Dict[str, str]] = []
    bb_dir = Path(bbmodel_path).resolve().parent
    for idx, tex in enumerate(payload.get("textures") or []):
        rel = tex.get("relative_path", "")
        albedo_path = (bb_dir / rel).resolve() if rel else None
        if albedo_path and rank_suffix:
            ranked_candidate = albedo_path.with_name(f"{albedo_path.stem}{rank_suffix}.png")
            if ranked_candidate.is_file():
                albedo_path = ranked_candidate
        slot: Dict[str, str] = {}
        if albedo_path and albedo_path.is_file():
            slot["albedo"] = str(albedo_path)
            n_path = albedo_path.with_name(f"{albedo_path.stem}_n.png")
            s_path = albedo_path.with_name(f"{albedo_path.stem}_s.png")
            if n_path.is_file() and s_path.is_file():
                unpacked = unpack_labpbr_files(n_path, s_path, work_dir, f"slot_{idx}_{albedo_path.stem}")
                slot["normal"] = unpacked["normal"]
                slot["roughness"] = unpacked["roughness"]
                slot["metallic"] = unpacked["metallic"]
                slot["emissive"] = unpacked["emissive"]
        slots.append(slot)
    return slots


def render_bbmodel_pbr_lookdev(
    bbmodel_path: Path,
    out_png: Path,
    size: int = 256,
    samples: int = 20,
    phase: Optional[int] = None,
    rank: Optional[str] = None,
    fixed_bounds: Optional[tuple[List[float], List[float]]] = None,
    timeout: int = 180,
) -> Dict[str, Any]:
    """Render a real Cycles Principled BSDF look-dev frame from unpacked LabPBR 1.3 maps."""
    blender = find_blender_executable()
    if blender is None:
        raise FileNotFoundError("Blender executable not found (set BLENDER_EXE or install Blender 4.x).")
    payload = load_bbmodel_cubes(bbmodel_path, include_hidden=False, phase=phase, rank=rank)
    out_path = Path(out_png).resolve()
    out_path.parent.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory() as tmp:
        tmp_dir = Path(tmp)
        slots = _resolve_bbmodel_material_slots(bbmodel_path, payload, tmp_dir, rank=rank)
        payload_path = tmp_dir / "cubes.json"
        script_path = tmp_dir / "render_pbr_lookdev.py"
        payload_path.write_text(json.dumps(payload), encoding="utf-8")
        script_path.write_text(
            build_blender_pbr_lookdev_script(
                payload_path, out_path, slots, size=size, samples=samples, fixed_bounds=fixed_bounds
            ),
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
            raise RuntimeError(f"Blender PBR look-dev render failed (exit={proc.returncode}): {tail}")

    return {"ok": True, "out_png": str(out_path), "slots": len(slots), "cubes_count": len(payload["cubes"])}


def build_pbr_lookdev_contact_sheet(
    bb_root: Path,
    out_png: Path,
    size: int = 256,
    samples: int = 20,
) -> Dict[str, Any]:
    """Render a 3x3 Cycles Principled BSDF look-dev sheet for 3 bosses, 2 majors, and 4 blocks."""
    targets = [
        ("spore_behemoth", bb_root / "spore_behemoth.bbmodel"),
        ("hive_core", bb_root / "hive_core.bbmodel"),
        ("apex_matriarch", bb_root / "apex_matriarch.bbmodel"),
        ("goliath_carrier", bb_root / "goliath_carrier.bbmodel"),
        ("colony_warden", bb_root / "colony_warden.bbmodel"),
        ("hive_altar", bb_root / "blocks" / "hive_altar.bbmodel"),
        ("matriarch_altar", bb_root / "blocks" / "matriarch_altar.bbmodel"),
        ("purification_pylon", bb_root / "blocks" / "purification_pylon.bbmodel"),
        ("synaptic_research_bench", bb_root / "blocks" / "synaptic_research_bench.bbmodel"),
    ]
    cols = 3
    rows = (len(targets) + cols - 1) // cols
    pad = 16
    label_h = 22
    cell_w = size
    cell_h = size + label_h
    sheet = Image.new("RGBA", (pad + cols * (cell_w + pad), pad + rows * (cell_h + pad)), (22, 20, 28, 255))
    draw = ImageDraw.Draw(sheet)

    rendered: List[str] = []
    with tempfile.TemporaryDirectory() as tmp:
        tmp_dir = Path(tmp)
        for idx, (label, bb_path) in enumerate(targets):
            if not bb_path.is_file():
                continue
            cell_png = tmp_dir / f"{label}.png"
            render_bbmodel_pbr_lookdev(bb_path, cell_png, size=size, samples=samples)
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


ARSENAL_LOOKDEV_IDS: tuple[str, ...] = (
    "synaptic_suppressor",
    "tide_beacon",
    "overmind_crown",
    "quorum_seal",
    "rift_catalyst",
    "hive_heart",
    "overmind_essence",
    "symbiotic_blade",
    "enzyme_lance",
    "neutralizing_spore_launcher",
    "sovereign_command_staff",
    "chitin_chestplate",
)


def bake_all_entity_uv_curvatures(
    bb_root: Path,
    out_dir: Path,
    samples: int = 16,
    skip_existing: bool = False,
) -> Dict[str, Any]:
    """Bake 3D Cycles UV edge curvature masks for all root entity .bbmodel files."""
    targets = list_entity_bbmodels(bb_root)
    dst = Path(out_dir).resolve()
    dst.mkdir(parents=True, exist_ok=True)
    baked: List[str] = []
    skipped: List[str] = []
    results: Dict[str, Any] = {}
    for bb_path in targets:
        entity_id = bb_path.stem
        out_curv = dst / f"{entity_id}_curv.png"
        if skip_existing and out_curv.is_file():
            with Image.open(out_curv) as im:
                results[entity_id] = {"skipped": True, "width": im.width, "height": im.height}
            skipped.append(entity_id)
            continue
        res = bake_bbmodel_uv_curvature(bb_path, out_curv, samples=samples, include_hidden=True)
        results[entity_id] = {
            "skipped": False,
            "width": res["width"],
            "height": res["height"],
            "cubes_count": res["cubes_count"],
        }
        baked.append(entity_id)
    return {
        "ok": True,
        "total": len(targets),
        "baked": baked,
        "skipped": skipped,
        "out_dir": str(dst),
        "results": results,
    }


def _build_pbr_grid_sheet(
    targets: List[tuple[str, Path]],
    out_png: Path,
    cols: int,
    size: int,
    samples: int,
) -> Dict[str, Any]:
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
        for idx, (label, bb_path) in enumerate(targets):
            if not bb_path.is_file():
                continue
            cell_png = tmp_dir / f"{label}.png"
            render_bbmodel_pbr_lookdev(bb_path, cell_png, size=size, samples=samples)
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


def build_entity_pbr_lookdev_sheet(
    bb_root: Path,
    out_png: Path,
    size: int = 192,
    samples: int = 16,
) -> Dict[str, Any]:
    """Render a 5x4 Cycles Principled BSDF look-dev sheet for all 20 entities."""
    targets = [(p.stem, p) for p in list_entity_bbmodels(bb_root)]
    return _build_pbr_grid_sheet(targets, out_png, cols=5, size=size, samples=samples)


def build_arsenal_pbr_lookdev_sheet(
    bb_root: Path,
    out_png: Path,
    size: int = 224,
    samples: int = 20,
) -> Dict[str, Any]:
    """Render a 4x3 Cycles Principled BSDF look-dev sheet for 7 relics, 4 weapons, and chitin chestplate."""
    items_dir = Path(bb_root) / "items"
    targets = [(item_id, items_dir / f"{item_id}.bbmodel") for item_id in ARSENAL_LOOKDEV_IDS]
    return _build_pbr_grid_sheet(targets, out_png, cols=4, size=size, samples=samples)


def build_boss_phases_pbr_lookdev_sheet(
    bb_root: Path,
    out_png: Path,
    size: int = 256,
    samples: int = 20,
) -> Dict[str, Any]:
    """Render a 3x3 Cycles PBR look-dev progression sheet across all boss stages."""
    rows_def = [
        (
            Path(bb_root) / "spore_behemoth.bbmodel",
            [("behemoth F1 Base", 1, "BASE"), ("behemoth F2 Base", 2, "BASE"), ("behemoth F2 Elite", 2, "ELITE")],
        ),
        (
            Path(bb_root) / "hive_core.bbmodel",
            [("hive_core F1", 1, "BASE"), ("hive_core F2 Shield", 2, "BASE"), ("hive_core F3 Ascended", 3, "BASE")],
        ),
        (
            Path(bb_root) / "apex_matriarch.bbmodel",
            [("matriarch F1", 1, "BASE"), ("matriarch F2", 2, "BASE"), ("matriarch F3 Ascension", 3, "BASE")],
        ),
    ]
    cols = 3
    rows = 3
    pad = 16
    label_h = 22
    cell_w = size
    cell_h = size + label_h
    sheet = Image.new("RGBA", (pad + cols * (cell_w + pad), pad + rows * (cell_h + pad)), (22, 20, 28, 255))
    draw = ImageDraw.Draw(sheet)
    rendered: List[str] = []
    with tempfile.TemporaryDirectory() as tmp:
        tmp_dir = Path(tmp)
        for row, (bb_path, stage_list) in enumerate(rows_def):
            # Lock camera scale across each boss row to its final monumental stage.
            max_label, max_phase, max_rank = stage_list[-1]
            _ = max_label
            max_payload = load_bbmodel_cubes(bb_path, include_hidden=False, phase=max_phase, rank=max_rank)
            fixed_bounds = (max_payload["bounds_min"], max_payload["bounds_max"])
            for col, (label, phase, rank) in enumerate(stage_list):
                cell_png = tmp_dir / f"stage_{row}_{col}.png"
                render_bbmodel_pbr_lookdev(
                    bb_path,
                    cell_png,
                    size=size,
                    samples=samples,
                    phase=phase,
                    rank=rank,
                    fixed_bounds=fixed_bounds,
                )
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


def _main() -> int:
    parser = argparse.ArgumentParser(description="Headless Blender 4.x AO/curvature/look-dev baker for .bbmodel files.")
    parser.add_argument("bbmodel", nargs="?", help="Path to .bbmodel file.")
    parser.add_argument("--out", help="Output PNG path.")
    parser.add_argument("--size", type=int, default=256)
    parser.add_argument("--samples", type=int, default=16)
    parser.add_argument("--include-hidden", action="store_true")
    parser.add_argument("--bake-uv-ao", action="store_true", help="Bake 3D AO onto the .bbmodel UV atlas.")
    parser.add_argument("--skip-existing", action="store_true", help="Skip already baked entity AO/curvature PNGs.")
    parser.add_argument(
        "--bake-all-entity-ao",
        metavar="OUT_DIR",
        help="Bake Cycles UV AO for all root entity .bbmodel files into OUT_DIR.",
    )
    parser.add_argument(
        "--bake-all-entity-curvatures",
        metavar="OUT_DIR",
        help="Bake Cycles UV curvature masks for all root entity .bbmodel files into OUT_DIR.",
    )
    parser.add_argument(
        "--bake-boss-curvatures",
        metavar="OUT_DIR",
        help="Bake Cycles UV edge curvature masks for the 3 bosses into OUT_DIR.",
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
    parser.add_argument(
        "--pbr-lookdev-sheet",
        metavar="OUT_PNG",
        help="Render a 3x3 Cycles Principled BSDF look-dev sheet from unpacked LabPBR 1.3 maps.",
    )
    parser.add_argument(
        "--entity-pbr-lookdev-sheet",
        metavar="OUT_PNG",
        help="Render a 5x4 Cycles Principled BSDF look-dev sheet for all 20 entities.",
    )
    parser.add_argument(
        "--arsenal-pbr-lookdev-sheet",
        metavar="OUT_PNG",
        help="Render a 4x3 Cycles Principled BSDF look-dev sheet for relics, weapons, and armor.",
    )
    parser.add_argument(
        "--boss-phases-pbr-sheet",
        metavar="OUT_PNG",
        help="Render a 3x3 Cycles PBR look-dev progression sheet across all boss phases.",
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
    if args.bake_all_entity_curvatures:
        result = bake_all_entity_uv_curvatures(
            bb_root,
            Path(args.bake_all_entity_curvatures),
            samples=args.samples,
            skip_existing=args.skip_existing,
        )
        print(json.dumps(result, indent=2))
        return 0
    if args.bake_boss_curvatures:
        result = bake_boss_uv_curvatures(bb_root, Path(args.bake_boss_curvatures), samples=args.samples)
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
    if args.pbr_lookdev_sheet:
        result = build_pbr_lookdev_contact_sheet(
            bb_root,
            Path(args.pbr_lookdev_sheet),
            size=args.size,
            samples=args.samples,
        )
        print(json.dumps(result, indent=2))
        return 0
    if args.entity_pbr_lookdev_sheet:
        result = build_entity_pbr_lookdev_sheet(
            bb_root,
            Path(args.entity_pbr_lookdev_sheet),
            size=args.size,
            samples=args.samples,
        )
        print(json.dumps(result, indent=2))
        return 0
    if args.arsenal_pbr_lookdev_sheet:
        result = build_arsenal_pbr_lookdev_sheet(
            bb_root,
            Path(args.arsenal_pbr_lookdev_sheet),
            size=args.size,
            samples=args.samples,
        )
        print(json.dumps(result, indent=2))
        return 0
    if args.boss_phases_pbr_sheet:
        result = build_boss_phases_pbr_lookdev_sheet(
            bb_root,
            Path(args.boss_phases_pbr_sheet),
            size=args.size,
            samples=args.samples,
        )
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
