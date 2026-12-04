"""Masterwork 3D multi-element Minecraft JSON model generator for blocks and items."""

from __future__ import annotations

import json
import os
from typing import Any, Dict, List, Optional, Tuple

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
BLOCK_MODEL_DIR = os.path.join(REPO_ROOT, "src", "main", "resources", "assets", "mycelialmind", "models", "block")
ITEM_MODEL_DIR = os.path.join(REPO_ROOT, "src", "main", "resources", "assets", "mycelialmind", "models", "item")

Vec3 = Tuple[float, float, float]
TileRef = Tuple[int, int]  # (col, row) in 4x4 64x64 atlas


def _tile_uv(tile: TileRef, face_w: float = 16.0, face_h: float = 16.0) -> List[float]:
    col, row = tile
    du = min(3.70, max(0.25, abs(face_w) * 0.25))
    dv = min(3.70, max(0.25, abs(face_h) * 0.25))
    cu = col * 4.0 + 2.0
    cv = row * 4.0 + 2.0
    return [
        round(cu - du * 0.5, 3),
        round(cv - dv * 0.5, 3),
        round(cu + du * 0.5, 3),
        round(cv + dv * 0.5, 3),
    ]


def _tbox(
    frm: Vec3,
    to: Vec3,
    tile: TileRef | Dict[str, TileRef],
    tex: str = "#atlas",
    rotation: Optional[Dict[str, Any]] = None,
    shade: bool = True,
) -> Dict[str, Any]:
    x1, y1, z1 = frm
    x2, y2, z2 = to
    dx = abs(x2 - x1)
    dy = abs(y2 - y1)
    dz = abs(z2 - z1)
    if isinstance(tile, tuple):
        face_tiles = {f: tile for f in ("north", "south", "east", "west", "up", "down")}
    else:
        default = tile.get("all", next(iter(tile.values())))
        face_tiles = {f: tile.get(f, default) for f in ("north", "south", "east", "west", "up", "down")}

    face_dims = {
        "north": (dx, dy),
        "south": (dx, dy),
        "east": (dz, dy),
        "west": (dz, dy),
        "up": (dx, dz),
        "down": (dx, dz),
    }
    faces = {
        face: {"uv": _tile_uv(face_tiles[face], *face_dims[face]), "texture": tex}
        for face in ("north", "south", "east", "west", "up", "down")
    }
    elem: Dict[str, Any] = {
        "from": [round(x1, 3), round(y1, 3), round(z1, 3)],
        "to": [round(x2, 3), round(y2, 3), round(z2, 3)],
        "faces": faces,
    }
    if rotation is not None:
        elem["rotation"] = rotation
    if not shade:
        elem["shade"] = False
    return elem


def _flow_box(
    frm: Vec3,
    to: Vec3,
    tex: str = "#flow",
    rotation: Optional[Dict[str, Any]] = None,
) -> Dict[str, Any]:
    x1, y1, z1 = frm
    x2, y2, z2 = to
    faces = {
        face: {"uv": [0.5, 0.5, 15.5, 15.5], "texture": tex}
        for face in ("north", "south", "east", "west", "up", "down")
    }
    elem: Dict[str, Any] = {
        "from": [round(x1, 3), round(y1, 3), round(z1, 3)],
        "to": [round(x2, 3), round(y2, 3), round(z2, 3)],
        "faces": faces,
        "shade": False,
    }
    if rotation is not None:
        elem["rotation"] = rotation
    return elem


def _rot(origin: Vec3, axis: str, angle: float) -> Dict[str, Any]:
    return {"origin": list(origin), "axis": axis, "angle": angle}


# Tile semantic aliases per atlas (col, row)
# atlas_blocks_hive
H_OBS = (0, 0)
H_VEIN = (1, 0)
H_BONE = (2, 0)
H_AMETHYST = (3, 0)
H_INDIGO_RUNE = (0, 1)
H_CHARTREUSE = (1, 1)
H_VENOM = (2, 1)
H_EMBER = (3, 1)
H_VENT = (0, 2)
H_VIOLET_SCALE = (1, 2)
H_BRASS_COIL = (2, 2)
H_CYAN_CRYSTAL = (3, 2)
H_INDIGO_PLATE = (0, 3)
H_IVORY_SCALE = (1, 3)
H_BRASS_RUNE = (2, 3)
H_GOLD_CRYSTAL = (3, 3)

# atlas_blocks_purification
P_PLATINUM = (0, 0)
P_BRUSHED = (1, 0)
P_AQUA = (2, 0)
P_CYAN_VEIN = (3, 0)
P_BRASS_COIL = (0, 1)
P_DARK_VENT = (1, 1)
P_PLAT_RUNE = (2, 1)
P_AQUA_COIL = (3, 1)
P_INDIGO = (0, 2)
P_BONE = (1, 2)
P_CYAN_GRATE = (2, 2)
P_GOLD = (3, 2)
P_PLAT_COIL = (0, 3)
P_AQUA_RUNE = (1, 3)
P_OBS = (2, 3)
P_IVORY = (3, 3)

# atlas_blocks_altars
A_OBS_RUNE = (0, 0)
A_AMETHYST_RUNE = (1, 0)
A_GOLD = (2, 0)
A_GOLD_RUNE = (3, 0)
A_BRASS_COIL = (0, 1)
A_VIOLET_CRYSTAL = (1, 1)
A_EMBER_CRYSTAL = (2, 1)
A_INDIGO = (3, 1)
A_BONE_SCALE = (0, 2)
A_CYAN_CRYSTAL = (1, 2)
A_OBS = (2, 2)
A_CHARTREUSE_VEIN = (3, 2)
A_PLATINUM = (0, 3)
A_IVORY_CRYSTAL = (1, 3)
A_AMETHYST_CRYSTAL = (2, 3)
A_BRASS = (3, 3)

# atlas_items_weapons
W_OBS = (0, 0)
W_BONE = (1, 0)
W_CYAN = (2, 0)
W_BRUSHED = (3, 0)
W_GOLD_COIL = (0, 1)
W_EMBER = (1, 1)
W_AQUA = (2, 1)
W_INDIGO_COIL = (3, 1)
W_VENT = (0, 2)
W_AMETHYST_VEIN = (1, 2)
W_CHARTREUSE = (2, 2)
W_BRASS = (3, 2)
W_VIOLET = (0, 3)
W_PLAT = (1, 3)
W_IVORY = (2, 3)
W_DARK_VENT = (3, 3)

# atlas_items_biotech
B_PLAT = (0, 0)
B_GLASS_CYAN = (1, 0)
B_VENOM = (2, 0)
B_CHARTREUSE = (3, 0)
B_AQUA = (0, 1)
B_EMBER = (1, 1)
B_BRASS_COIL = (2, 1)
B_OBS_COIL = (3, 1)
B_AMETHYST = (0, 2)
B_IVORY = (1, 2)
B_VENT = (2, 2)
B_VIOLET = (3, 2)
B_INDIGO = (0, 3)
B_GOLD_RUNE = (1, 3)
B_BONE = (2, 3)
B_CYAN_COIL = (3, 3)

# atlas_items_armor_relics
R_OBS_SCALE = (0, 0)
R_INDIGO = (1, 0)
R_BONE_SCALE = (2, 0)
R_GOLD_RUNE = (3, 0)
R_AMETHYST = (0, 1)
R_VIOLET_VEIN = (1, 1)
R_CHARTREUSE = (2, 1)
R_BRASS = (3, 1)
R_CYAN = (0, 2)
R_EMBER = (1, 2)
R_PLAT = (2, 2)
R_IVORY = (3, 2)
R_OBS_RUNE = (0, 3)
R_GOLD_CRYSTAL = (1, 3)
R_VENOM = (2, 3)
R_IVORY_SCALE = (3, 3)

# Dedicated material cells for the seven hand-held relics.
S_DARK = (0, 0)
S_ALLOY = (1, 0)
S_CYAN = (2, 0)
S_GOLD = (3, 0)
S_INDIGO = (0, 1)
S_VEIN = (1, 1)
S_VENT = (2, 1)
S_BRASS = (3, 1)
S_AMBER = (0, 2)
S_AQUA = (1, 2)
S_IVORY = (2, 2)
S_AMETHYST = (3, 2)
S_RUNE = (0, 3)
S_PLATE = (1, 3)
S_SCALE = (2, 3)
S_CRYSTAL = (3, 3)

T_VIOLET = (0, 0)
T_OBSIDIAN = (1, 0)
T_BRASS = (2, 0)
T_GOLD = (3, 0)
T_INDIGO = (0, 1)
T_VEIN = (1, 1)
T_CYAN = (2, 1)
T_RUNE = (3, 1)
T_AMETHYST = (0, 2)
T_BONE = (1, 2)
T_VENT = (2, 2)
T_CRYSTAL = (3, 2)
T_DARK = (0, 3)
T_PLATE = (1, 3)
T_GOLD_SCALE = (2, 3)
T_IVORY = (3, 3)

C_OBSIDIAN = (0, 0)
C_GOLD = (1, 0)
C_AMETHYST = (2, 0)
C_VIOLET = (3, 0)
C_INDIGO = (0, 1)
C_BRASS = (1, 1)
C_RUNE = (2, 1)
C_CRYSTAL = (3, 1)
C_BONE = (0, 2)
C_CHITIN = (1, 2)
C_PLATINUM = (2, 2)
C_VEIN = (3, 2)
C_DARK = (0, 3)
C_PURPLE = (1, 3)
C_GEM = (2, 3)
C_HIGHLIGHT = (3, 3)

Q_JADE = (0, 0)
Q_DARK = (1, 0)
Q_BRASS = (2, 0)
Q_RUNE = (3, 0)
Q_EMERALD = (0, 1)
Q_BONE = (1, 1)
Q_GOLD = (2, 1)
Q_GEM = (3, 1)
Q_OLIVE = (0, 2)
Q_PLATE = (1, 2)
Q_VEIN = (2, 2)
Q_SCALE = (3, 2)
Q_OBSIDIAN = (0, 3)
Q_CRYSTAL = (1, 3)
Q_METAL = (2, 3)
Q_HIGHLIGHT = (3, 3)

K_OBSIDIAN = (0, 0)
K_INDIGO = (1, 0)
K_VIOLET = (2, 0)
K_EMBER = (3, 0)
K_RUNE = (0, 1)
K_VEIN = (1, 1)
K_AMETHYST = (2, 1)
K_CRYSTAL = (3, 1)
K_PLATE = (0, 2)
K_DARK = (1, 2)
K_GOLD = (2, 2)
K_CYAN = (3, 2)
K_SCALE = (0, 3)
K_BRASS = (1, 3)
K_GLOW = (2, 3)
K_HIGHLIGHT = (3, 3)

H_HEART = (0, 0)
H_ROSE = (1, 0)
H_VESSEL = (2, 0)
H_DARK = (3, 0)
H_RIB = (0, 1)
H_GOLD = (1, 1)
H_EMBER = (2, 1)
H_GLOW = (3, 1)
H_BONE = (0, 2)
H_SCALE = (1, 2)
H_VEIN = (2, 2)
H_PLATE = (3, 2)
H_OBSIDIAN = (0, 3)
H_RUNE = (1, 3)
H_AMBER = (2, 3)
H_LIGHT = (3, 3)

E_IVORY = (0, 0)
E_GOLD = (1, 0)
E_BONE = (2, 0)
E_OBSIDIAN = (3, 0)
E_CRYSTAL = (0, 1)
E_AMBER = (1, 1)
E_RUNE = (2, 1)
E_INDIGO = (3, 1)
E_PLATE = (0, 2)
E_BRASS = (1, 2)
E_DARK = (2, 2)
E_GLOW = (3, 2)
E_SCALE = (0, 3)
E_VEIN = (1, 3)
E_PURPLE = (2, 3)
E_HIGHLIGHT = (3, 3)


def _atlas_textures(atlas_name: str, particle: str, with_flow: bool = False) -> Dict[str, str]:
    tex = {
        "atlas": f"mycelialmind:model_atlas/{atlas_name}",
        "particle": particle,
    }
    if with_flow:
        tex["flow"] = "mycelialmind:model_atlas/crystal_pulse_flow"
    return tex


# ---------------------------------------------------------------------------
# 17 Masterwork 3D Block Models (+ chitin_pillar_horizontal)
# ---------------------------------------------------------------------------

def build_3d_block_models() -> Dict[str, Dict[str, Any]]:
    models: Dict[str, Dict[str, Any]] = {}

    # 1. mycelial_node: low organic root-mound with asymmetrical synaptic ganglion, 4 ribs, 4 orbs & 3 floor roots
    models["mycelial_node"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/mycelial_node"),
        "elements": [
            _tbox((2, 0, 2), (14, 2.5, 14), _faces(H_OBS, up=H_INDIGO_PLATE)),
            _tbox((4, 2.5, 4), (12, 5.5, 12), _faces(H_INDIGO_PLATE, north=H_INDIGO_RUNE, south=H_INDIGO_RUNE)),
            _tbox((5, 5.5, 5), (11, 10.5, 11), _faces(H_VIOLET_SCALE, up=H_AMETHYST)),
            _tbox((6, 6.5, 4.3), (10, 9.5, 5.0), H_AMETHYST, shade=False),
            _tbox((6, 6.5, 11.0), (10, 9.5, 11.7), H_AMETHYST, shade=False),
            _tbox((4.3, 6.5, 6.0), (5.0, 9.5, 10.0), H_AMETHYST, shade=False),
            _tbox((11.0, 6.5, 6.0), (11.7, 9.5, 10.0), H_AMETHYST, shade=False),
            # 4 corner synaptic ribs anchored to collar & ganglion
            _tbox((4.2, 5.5, 5.0), (5.0, 9.8, 5.9), H_INDIGO_RUNE),
            _tbox((4.2, 5.5, 10.1), (5.0, 9.8, 11.0), H_INDIGO_RUNE),
            _tbox((11.0, 5.5, 5.0), (11.8, 9.8, 5.9), H_INDIGO_RUNE),
            _tbox((11.0, 5.5, 10.1), (11.8, 9.8, 11.0), H_INDIGO_RUNE),
            # 3 asymmetrical floor roots flush to base faces
            _tbox((0.5, 0, 6.5), (2.0, 2.5, 9.5), H_VEIN),
            _tbox((14.0, 0, 4.0), (15.5, 2.0, 7.0), H_VEIN),
            _tbox((6.5, 0, 14.0), (9.5, 2.2, 15.5), H_VEIN),
        ],
    }

    # 2. incubator_node: horizontal cocoon vat with 3 cradle straps, 4 side ribs, 2 dorsal vents & ember sacs
    models["incubator_node"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/incubator_node"),
        "elements": [
            _tbox((1, 0, 2), (15, 3, 14), _faces(H_OBS, up=H_INDIGO_PLATE)),
            _tbox((2.2, 3, 3.2), (3.8, 11.5, 12.8), _faces(H_BONE, up=H_BRASS_RUNE)),
            _tbox((3.8, 3, 3.5), (7.2, 10.5, 12.5), H_EMBER, shade=False),
            _tbox((7.2, 3, 3.2), (8.8, 11.5, 12.8), _faces(H_BONE, up=H_BRASS_RUNE)),
            _tbox((8.8, 3, 3.5), (12.2, 10.5, 12.5), H_EMBER, shade=False),
            _tbox((12.2, 3, 3.2), (13.8, 11.5, 12.8), _faces(H_BONE, up=H_BRASS_RUNE)),
            _tbox((3.6, 11.5, 5.5), (12.4, 12.8, 10.5), _faces(H_INDIGO_PLATE, up=H_BRASS_RUNE, north=H_VENT, south=H_VENT)),
            # 4 side containment ribs & 2 dorsal ember vents
            _tbox((4.8, 3.0, 2.4), (6.2, 9.6, 3.5), H_INDIGO_PLATE),
            _tbox((9.8, 3.0, 2.4), (11.2, 9.6, 3.5), H_INDIGO_PLATE),
            _tbox((4.8, 3.0, 12.5), (6.2, 9.6, 13.6), H_INDIGO_PLATE),
            _tbox((9.8, 3.0, 12.5), (11.2, 9.6, 13.6), H_INDIGO_PLATE),
            _tbox((4.5, 12.8, 6.8), (6.5, 14.3, 9.2), _faces(H_BRASS_COIL, up=H_EMBER)),
            _tbox((9.5, 12.8, 6.8), (11.5, 14.3, 9.2), _faces(H_BRASS_COIL, up=H_EMBER)),
        ],
    }

    # 3. sentinel_node: tall slender obsidian watch-monolith with flush cyan slit-eye band
    models["sentinel_node"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/sentinel_node"),
        "elements": [
            _tbox((3, 0, 3), (13, 2.5, 13), _faces(H_OBS, up=H_INDIGO_RUNE)),
            _tbox((5, 2.5, 5), (11, 10.5, 11), _faces(H_INDIGO_PLATE, north=H_INDIGO_RUNE, south=H_INDIGO_RUNE)),
            # Four anchored chitin ribs give the watch column a readable silhouette.
            _tbox((4, 2.5, 5.5), (5, 9.5, 7), H_VIOLET_SCALE),
            _tbox((11, 2.5, 9), (12, 9.5, 10.5), H_VIOLET_SCALE),
            _tbox((8.5, 2.5, 4), (10, 9.5, 5), H_VIOLET_SCALE),
            _tbox((6, 2.5, 11), (7.5, 9.5, 12), H_VIOLET_SCALE),
            # Small cyan sensor slits complement the main band on all four faces.
            _tbox((6.4, 6, 4.4), (8.0, 8.2, 5), H_CYAN_CRYSTAL, shade=False),
            _tbox((8, 6, 11), (9.6, 8.2, 11.6), H_CYAN_CRYSTAL, shade=False),
            _tbox((4.4, 6, 8), (5, 8.2, 9.6), H_CYAN_CRYSTAL, shade=False),
            _tbox((11, 6, 6.4), (11.6, 8.2, 8), H_CYAN_CRYSTAL, shade=False),
            _tbox((4.8, 10.5, 4.8), (11.2, 12.2, 11.2), H_CYAN_CRYSTAL, shade=False),
            _tbox((4.5, 12.2, 4.5), (11.5, 13.4, 11.5), _faces(H_OBS, up=H_BRASS_RUNE)),
            _tbox((5, 13.4, 5), (11, 14.8, 11), H_INDIGO_PLATE),
            _tbox((5.5, 14.8, 5.5), (10.5, 16, 10.5), _faces(H_OBS, up=H_CYAN_CRYSTAL)),
        ],
    }

    # 4. symbiotic_node: split-arch tuning fork with notched brass clamps & bio-resonator bridges
    models["symbiotic_node"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/symbiotic_node"),
        "elements": [
            _tbox((1.5, 0, 2.5), (14.5, 2.5, 13.5), _faces(H_OBS, up=H_INDIGO_RUNE)),
            _tbox((3.5, 2.5, 4.5), (12.5, 3.8, 11.5), H_INDIGO_RUNE),
            # notched left & right arms split cleanly at brass clamp height (6.5..8.2)
            _tbox((2.5, 3.8, 5.5), (4.8, 6.5, 10.5), H_BONE),
            _tbox((2.0, 6.5, 5.0), (5.2, 8.2, 11.0), _faces(H_BRASS_COIL, east=H_BRASS_RUNE, west=H_BRASS_RUNE)),
            _tbox((2.5, 8.2, 5.5), (4.8, 12.5, 10.5), H_BONE),
            _tbox((2.8, 12.5, 6.0), (4.6, 14.0, 10.0), H_BRASS_RUNE),
            _tbox((11.2, 3.8, 5.5), (13.5, 6.5, 10.5), H_BONE),
            _tbox((10.8, 6.5, 5.0), (14.0, 8.2, 11.0), _faces(H_BRASS_COIL, east=H_BRASS_RUNE, west=H_BRASS_RUNE)),
            _tbox((11.2, 8.2, 5.5), (13.5, 12.5, 10.5), H_BONE),
            _tbox((11.4, 12.5, 6.0), (13.2, 14.0, 10.0), H_BRASS_RUNE),
            # central cradle + resonator bridges + emerald heart
            _tbox((5.2, 3.8, 6.0), (10.8, 5.2, 10.0), _faces(H_BRASS_COIL, up=H_VENOM)),
            _tbox((5.8, 5.2, 5.8), (10.2, 10.5, 10.2), H_VENOM, shade=False),
            _tbox((5.2, 6.8, 7.2), (5.8, 7.8, 8.8), H_BRASS_COIL),
            _tbox((10.2, 6.8, 7.2), (10.8, 7.8, 8.8), H_BRASS_COIL),
        ],
    }

    # 5. purification_pylon: 3-legged tripod, segmented prism between brass collars & foot capacitors
    models["purification_pylon"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_purification", "mycelialmind:block/purification_pylon_side"),
        "elements": [
            _tbox((2.5, 0, 2.5), (13.5, 1.8, 13.5), _faces(P_OBS, up=P_PLATINUM)),
            _tbox((2.8, 1.8, 2.8), (13.2, 2.8, 13.2), _faces(P_PLATINUM, up=P_PLAT_RUNE)),
            _tbox((6.2, 2.8, 6.2), (9.8, 4.0, 9.8), P_AQUA, shade=False),
            _tbox((5.6, 4.0, 5.6), (10.4, 5.0, 10.4), _faces(P_BRASS_COIL, north=P_CYAN_GRATE, south=P_CYAN_GRATE)),
            _tbox((6.2, 5.0, 6.2), (9.8, 8.5, 9.8), P_AQUA, shade=False),
            _tbox((5.6, 8.5, 5.6), (10.4, 9.5, 10.4), _faces(P_BRASS_COIL, north=P_CYAN_GRATE, south=P_CYAN_GRATE)),
            _tbox((6.2, 9.5, 6.2), (9.8, 10.8, 9.8), P_AQUA, shade=False),
            _tbox((4.8, 10.8, 4.8), (11.2, 12.2, 11.2), _faces(P_PLATINUM, up=P_AQUA_RUNE, east=P_DARK_VENT, west=P_DARK_VENT)),
            _tbox((6.4, 12.2, 6.4), (9.6, 13.4, 9.6), P_AQUA, shade=False),
            _tbox((5.2, 13.4, 5.2), (10.8, 14.8, 10.8), _faces(P_GOLD, up=P_AQUA_RUNE)),
            # 3 foot capacitors + angled tripod struts touching hub underside cleanly
            _tbox((1.0, 2.8, 6.8), (3.2, 4.4, 9.2), P_AQUA_COIL, shade=False),
            _tbox((12.8, 2.8, 6.8), (15.0, 4.4, 9.2), P_AQUA_COIL, shade=False),
            _tbox((6.8, 2.8, 12.8), (9.2, 4.4, 15.0), P_AQUA_COIL, shade=False),
            _tbox((1.4, 4.4, 7.3), (2.8, 10.72, 8.7), P_BRUSHED, rotation=_rot((2.8, 4.4, 8.0), "z", -22.5)),
            _tbox((13.2, 4.4, 7.3), (14.6, 10.72, 8.7), P_BRUSHED, rotation=_rot((13.2, 4.4, 8.0), "z", 22.5)),
            _tbox((7.3, 4.4, 13.2), (8.7, 10.72, 14.6), P_BRUSHED, rotation=_rot((8.0, 4.4, 13.2), "x", -22.5)),
        ],
    }

    # 6. purification_turret: armored base, swivel collar, flush side drums, twin barrels & heatsink
    models["purification_turret"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_purification", "mycelialmind:block/purification_turret"),
        "elements": [
            _tbox((2.0, 0, 2.0), (14.0, 2.0, 14.0), _faces(P_OBS, up=P_PLAT_RUNE)),
            _tbox((2.2, 2.0, 2.2), (3.8, 2.8, 3.8), P_GOLD),
            _tbox((12.2, 2.0, 2.2), (13.8, 2.8, 3.8), P_GOLD),
            _tbox((2.2, 2.0, 12.2), (3.8, 2.8, 13.8), P_GOLD),
            _tbox((12.2, 2.0, 12.2), (13.8, 2.8, 13.8), P_GOLD),
            _tbox((4.8, 2.0, 4.8), (11.2, 4.6, 11.2), P_BRASS_COIL),
            _tbox((4.2, 4.6, 4.2), (11.8, 5.6, 11.8), _faces(P_PLATINUM, up=P_BRASS_COIL)),
            # main turret housing + flush side ammo drums + barrel bridge
            _tbox((4.4, 5.6, 4.8), (11.6, 10.6, 12.2), _faces(P_PLATINUM, up=P_PLAT_RUNE, east=P_DARK_VENT, west=P_DARK_VENT)),
            _tbox((2.6, 6.2, 6.0), (4.4, 9.4, 10.2), P_AQUA_COIL, shade=False),
            _tbox((11.6, 6.2, 6.0), (13.4, 9.4, 10.2), P_AQUA_COIL, shade=False),
            _tbox((4.8, 6.5, 3.8), (11.2, 9.8, 4.8), _faces(P_BRUSHED, north=P_CYAN_GRATE)),
            # twin barrels + recoil dampers flush to barrel bridge
            _tbox((5.4, 6.8, 0.2), (7.2, 8.8, 3.8), P_AQUA, shade=False),
            _tbox((8.8, 6.8, 0.2), (10.6, 8.8, 3.8), P_AQUA, shade=False),
            _tbox((5.2, 8.8, 1.5), (7.4, 9.5, 3.8), P_BRUSHED),
            _tbox((8.6, 8.8, 1.5), (10.8, 9.5, 3.8), P_BRUSHED),
            # rear heatsink + top cooling fins
            _tbox((5.4, 6.4, 12.2), (10.6, 9.6, 14.0), P_DARK_VENT),
            _tbox((5.8, 10.6, 10.8), (10.2, 11.6, 13.4), P_BRASS_COIL),
        ],
    }

    # 7. hive_altar: monolithic sacrificial table, split runic piers, notched bevels & 2-tier basin
    models["hive_altar"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_altars", "mycelialmind:block/hive_altar"),
        "elements": [
            _tbox((0.5, 0, 1.5), (15.5, 2.0, 14.5), _faces(A_OBS, up=A_OBS_RUNE)),
            _tbox((1.5, 2.0, 2.5), (14.5, 2.8, 13.5), _faces(A_GOLD, up=A_GOLD_RUNE)),
            # twin piers split cleanly by runic inlay bands (5.0..6.2)
            _tbox((2, 2.8, 3), (6, 5.0, 13), A_OBS_RUNE),
            _tbox((1.8, 5.0, 4.5), (6.2, 6.2, 11.5), A_AMETHYST_RUNE),
            _tbox((2, 6.2, 3), (6, 8.2, 13), A_OBS_RUNE),
            _tbox((10, 2.8, 3), (14, 5.0, 13), A_OBS_RUNE),
            _tbox((9.8, 5.0, 4.5), (14.2, 6.2, 11.5), A_AMETHYST_RUNE),
            _tbox((10, 6.2, 3), (14, 8.2, 13), A_OBS_RUNE),
            # under-slab bevel + altar slab + corner brass rivets + 2-tier basin
            _tbox((1.5, 8.2, 2.0), (14.5, 9.2, 14.0), A_OBS),
            _tbox((0.5, 9.2, 1.0), (15.5, 11.8, 15.0), _faces(A_AMETHYST_RUNE, up=A_OBS_RUNE, down=A_OBS)),
            _tbox((1.0, 11.8, 1.5), (2.2, 12.4, 2.7), A_GOLD_RUNE),
            _tbox((13.8, 11.8, 1.5), (15.0, 12.4, 2.7), A_GOLD_RUNE),
            _tbox((1.0, 11.8, 13.3), (2.2, 12.4, 14.5), A_GOLD_RUNE),
            _tbox((13.8, 11.8, 13.3), (15.0, 12.4, 14.5), A_GOLD_RUNE),
            _tbox((3.8, 11.8, 3.8), (12.2, 12.4, 12.2), _faces(A_OBS_RUNE, up=A_GOLD_RUNE)),
            _tbox((5.0, 12.4, 5.0), (11.0, 13.0, 11.0), A_VIOLET_CRYSTAL, shade=False),
        ],
    }

    # 8. matriarch_altar: royal chitin throne/lectern with zero-overlap filigree & 2-stage chalice
    models["matriarch_altar"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_altars", "mycelialmind:block/matriarch_altar_side"),
        "elements": [
            _tbox((0.5, 0, 0.5), (15.5, 2.0, 15.5), _faces(A_OBS_RUNE, up=A_GOLD_RUNE)),
            _tbox((1.5, 2.0, 1.5), (14.5, 3.0, 14.5), A_GOLD),
            # royal backrest + flanking gold columns + top crown
            _tbox((3.2, 3.0, 11.2), (12.8, 14.0, 14.5), _faces(A_OBS, north=A_OBS_RUNE, up=A_GOLD_RUNE)),
            _tbox((2.0, 3.0, 10.8), (3.2, 14.0, 12.4), A_GOLD_RUNE),
            _tbox((12.8, 3.0, 10.8), (14.0, 14.0, 12.4), A_GOLD_RUNE),
            _tbox((4.5, 14.0, 10.8), (11.5, 16.0, 14.2), A_GOLD_RUNE),
            _tbox((5.2, 6.5, 10.4), (10.8, 13.5, 11.2), A_AMETHYST_RUNE),
            _tbox((6.5, 9.0, 9.8), (9.5, 12.0, 10.4), A_EMBER_CRYSTAL, shade=False),
            # twin flanking armrests
            _tbox((2.2, 3.0, 5.5), (4.0, 8.2, 10.8), A_INDIGO),
            _tbox((12.0, 3.0, 5.5), (13.8, 8.2, 10.8), A_INDIGO),
            _tbox((2.0, 8.2, 5.0), (4.2, 9.2, 10.8), _faces(A_GOLD, up=A_GOLD_RUNE)),
            _tbox((11.8, 8.2, 5.0), (14.0, 9.2, 10.8), _faces(A_GOLD, up=A_GOLD_RUNE)),
            # connecting seat bridge + stepped lectern + 2-stage chalice
            _tbox((4.0, 3.0, 8.8), (12.0, 6.5, 11.2), A_OBS_RUNE),
            _tbox((4.2, 3.0, 2.8), (11.8, 7.2, 8.8), _faces(A_INDIGO, north=A_AMETHYST_RUNE)),
            _tbox((4.8, 7.2, 3.2), (11.2, 8.4, 8.6), _faces(A_GOLD, up=A_GOLD_RUNE)),
            _tbox((6.5, 8.4, 4.5), (9.5, 9.6, 7.5), A_GOLD_RUNE),
            _tbox((7.0, 9.6, 5.0), (9.0, 10.8, 7.0), A_EMBER_CRYSTAL, shade=False),
        ],
    }

    # 9. synaptic_research_bench: cabinet drawers, crossbar, worktop, articulated microscope & specimen jar
    models["synaptic_research_bench"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_purification", "mycelialmind:block/synaptic_research_bench"),
        "elements": [
            _tbox((1, 0, 2), (6.5, 10, 14), _faces(P_OBS, east=P_DARK_VENT, west=P_DARK_VENT)),
            _tbox((1.5, 2.0, 1.6), (6.0, 4.5, 2.0), P_BRUSHED),
            _tbox((1.5, 6.0, 1.6), (6.0, 8.5, 2.0), P_BRUSHED),
            _tbox((3.0, 3.0, 1.3), (4.5, 3.6, 1.6), P_GOLD),
            _tbox((3.0, 7.0, 1.3), (4.5, 7.6, 1.6), P_GOLD),
            _tbox((12.5, 0, 2), (15, 10, 4.5), P_BRUSHED),
            _tbox((12.5, 0, 11.5), (15, 10, 14), P_BRUSHED),
            _tbox((6.5, 2.5, 11.8), (12.5, 3.8, 13.6), P_OBS),
            # worktop + corner brass brackets
            _tbox((0.5, 10, 1), (15.5, 12.5, 15), _faces(P_PLATINUM, up=P_PLAT_RUNE, down=P_OBS)),
            _tbox((0.4, 12.5, 0.9), (2.2, 13.0, 2.5), P_BRASS_COIL),
            _tbox((13.8, 12.5, 0.9), (15.6, 13.0, 2.5), P_BRASS_COIL),
            # connected articulated microscope (base + focus knob + neck + arm + glowing lens)
            _tbox((10.5, 12.5, 9.5), (13.5, 14.5, 13), _faces(P_OBS, north=P_CYAN_GRATE)),
            _tbox((9.7, 13.3, 10.5), (10.5, 14.3, 11.5), P_GOLD),
            _tbox((11.4, 14.5, 10.0), (12.6, 15.6, 12.0), P_BRASS_COIL),
            _tbox((11.3, 14.6, 7.0), (12.7, 15.6, 10.0), P_BRASS_COIL),
            _tbox((11.4, 13.3, 7.2), (12.6, 14.6, 8.4), P_AQUA, shade=False),
            # sample rack + grounded brass tray & glowing specimen jar
            _tbox((2.0, 12.5, 9.5), (5.5, 13.8, 13.5), _faces(P_BRUSHED, up=P_CYAN_GRATE)),
            _tbox((2.2, 12.5, 4.7), (5.3, 13.1, 7.8), P_BRUSHED),
            _tbox((2.5, 13.1, 5.0), (5.0, 15.2, 7.5), P_AQUA_COIL, shade=False),
            _tbox((2.3, 15.2, 4.8), (5.2, 15.7, 7.7), P_BRASS_COIL),
        ],
    }

    # 10. spore_vent: asymmetrical volcanic fumarole mound with flush glowing crater
    models["spore_vent"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/spore_vent_side"),
        "elements": [
            _tbox((1, 0, 1), (15, 3.5, 15), _faces(H_OBS, up=H_INDIGO_PLATE)),
            _tbox((3, 3.5, 2.5), (13.5, 7, 13), _faces(H_INDIGO_PLATE, north=H_VENT, south=H_VENT)),
            # Uneven mineral ribs bridge the skirt and throat without masking the vents.
            _tbox((1.8, 3.5, 4.0), (3, 6.0, 7.0), _faces(H_OBS, up=H_VIOLET_SCALE)),
            _tbox((13.5, 3.5, 8.0), (14.3, 5.4, 11.0), _faces(H_INDIGO_PLATE, up=H_VIOLET_SCALE)),
            _tbox((6.0, 3.5, 1.4), (9.0, 5.2, 2.5), _faces(H_OBS, up=H_VIOLET_SCALE)),
            _tbox((5, 7, 4), (12, 10.5, 11), _faces(H_VIOLET_SCALE, up=H_OBS)),
            _tbox((6.2, 10.5, 5.2), (10.8, 11.5, 9.8), H_EMBER, shade=False),
            # Three broken lips frame the exposed luminous mouth asymmetrically.
            _tbox((5.0, 10.5, 4.0), (6.2, 11.4, 10.8), H_OBS),
            _tbox((6.2, 10.5, 4.0), (11.3, 11.2, 5.2), H_INDIGO_PLATE),
            _tbox((10.8, 10.5, 5.2), (12.0, 11.1, 9.0), H_VIOLET_SCALE),
        ],
    }

    # 11. bioluminescent_mycelial_cap (flora): curved stalk, glowing gills & stepped cap w/ basal roots & apical nodules
    models["bioluminescent_mycelial_cap"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/bioluminescent_mycelial_cap"),
        "elements": [
            _tbox((6.5, 0, 6.5), (9.5, 5.2, 9.5), H_IVORY_SCALE),
            _tbox((6.8, 5.2, 6.8), (9.2, 8.8, 9.2), H_IVORY_SCALE, rotation=_rot((8, 5.2, 6.8), "x", -22.5)),
            _tbox((4, 9.42, 3.5), (12, 10.6, 11.5), H_CYAN_CRYSTAL, shade=False),
            _tbox((3, 10.6, 2.5), (13, 12.6, 12.5), _faces(H_VIOLET_SCALE, down=H_CYAN_CRYSTAL, up=H_AMETHYST)),
            _tbox((4.5, 12.6, 4), (11.5, 14.1, 11), H_AMETHYST, shade=False),
            _tbox((6, 14.1, 5.5), (10, 15.3, 9.5), H_CYAN_CRYSTAL, shade=False),
            _tbox((5.4, 0.0, 6.8), (6.5, 1.4, 9.2), H_OBS),
            _tbox((9.5, 0.0, 6.8), (10.6, 1.4, 9.2), H_OBS),
            _tbox((4.8, 14.1, 6.5), (5.9, 14.9, 9.5), H_CYAN_CRYSTAL, shade=False),
            _tbox((10.1, 14.1, 6.5), (11.2, 14.9, 9.5), H_CYAN_CRYSTAL, shade=False),
        ],
    }

    # 12. spore_bulb (flora): calyx + 4 basal sepals + 4 angled petals + glowing chartreuse bulb
    models["spore_bulb"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/spore_bulb"),
        "elements": [
            _tbox((5.0, 0, 5.0), (11.0, 2.5, 11.0), _faces(H_OBS, up=H_CHARTREUSE)),
            _tbox((3.8, 0.2, 4.8), (5.0, 2.4, 6.2), H_OBS),
            _tbox((11.0, 0.2, 4.8), (12.2, 2.4, 6.2), H_OBS),
            _tbox((3.8, 0.2, 9.8), (5.0, 2.4, 11.2), H_OBS),
            _tbox((11.0, 0.2, 9.8), (12.2, 2.4, 11.2), H_OBS),
            _tbox((5.2, 2.5, 5.2), (10.8, 8.5, 10.8), H_CHARTREUSE, shade=False),
            _tbox((6, 8.5, 6), (10, 11, 10), H_GOLD_CRYSTAL, shade=False),
            _tbox((3.6, 2.5, 6.5), (5.0, 9.0, 9.5), H_VIOLET_SCALE, rotation=_rot((5.0, 2.5, 8), "z", 22.5)),
            _tbox((11.0, 2.5, 6.5), (12.4, 9.0, 9.5), H_VIOLET_SCALE, rotation=_rot((11.0, 2.5, 8), "z", -22.5)),
            _tbox((6.5, 2.5, 3.6), (9.5, 9.0, 5.0), H_VIOLET_SCALE, rotation=_rot((8, 2.5, 5.0), "x", -22.5)),
            _tbox((6.5, 2.5, 11.0), (9.5, 9.0, 12.4), H_VIOLET_SCALE, rotation=_rot((8, 2.5, 11.0), "x", 22.5)),
        ],
    }

    # 13. mycelial_tendrils: branching fungal fronds around a central spore cup.
    models["mycelial_tendrils"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/mycelial_tendrils"),
        "elements": [
            _tbox((5.2, 0, 5.2), (10.8, 1.5, 10.8), _faces(H_OBS, up=H_VEIN)),
            _tbox((6.5, 1.5, 6.5), (9.5, 4.5, 9.5), H_VEIN),
            _tbox((6.0, 4.5, 6.0), (10.0, 5.5, 10.0), H_VIOLET_SCALE),
            _tbox((6.7, 5.5, 6.7), (9.3, 7.5, 9.3), H_AMETHYST, shade=False),
            _tbox((7.2, 7.5, 7.2), (8.8, 9.0, 8.8), H_CYAN_CRYSTAL, shade=False),
            _tbox((3.8, 1.5, 7.0), (6.5, 3.0, 9.0), H_VEIN),
            _tbox((3.1, 3.0, 7.0), (5.3, 6.0, 9.0), H_VEIN),
            _tbox((2.6, 6.0, 7.15), (4.8, 9.0, 8.85), H_CYAN_CRYSTAL),
            _tbox((2.9, 9.0, 7.3), (4.4, 11.0, 8.7), H_CYAN_CRYSTAL, shade=False),
            _tbox((1.6, 6.5, 7.4), (2.6, 8.5, 8.6), H_AMETHYST),
            _tbox((9.5, 1.5, 7.0), (12.2, 3.0, 9.0), H_VEIN),
            _tbox((10.7, 3.0, 7.0), (12.9, 6.0, 9.0), H_VIOLET_SCALE),
            _tbox((11.2, 6.0, 7.15), (13.4, 9.0, 8.85), H_AMETHYST),
            _tbox((11.6, 9.0, 7.3), (13.1, 12.0, 8.7), H_AMETHYST, shade=False),
            _tbox((13.4, 6.5, 7.4), (14.4, 8.5, 8.6), H_CYAN_CRYSTAL),
            _tbox((7.0, 1.5, 3.8), (9.0, 3.0, 6.5), H_VEIN),
            _tbox((7.0, 3.0, 3.1), (9.0, 6.0, 5.3), H_VIOLET_SCALE),
            _tbox((7.15, 6.0, 2.6), (8.85, 8.5, 4.8), H_AMETHYST),
            _tbox((7.3, 8.5, 2.9), (8.7, 10.0, 4.4), H_CYAN_CRYSTAL, shade=False),
            _tbox((7.0, 1.5, 9.5), (9.0, 3.0, 12.2), H_VEIN),
            _tbox((7.0, 3.0, 10.7), (9.0, 6.0, 12.9), H_VIOLET_SCALE),
            _tbox((7.15, 6.0, 11.2), (8.85, 8.5, 13.4), H_CYAN_CRYSTAL),
            _tbox((7.3, 8.5, 11.6), (8.7, 10.0, 13.1), H_AMETHYST, shade=False),
        ],
    }

    # 14. mycelial_rift (Dimensional Portal): threshold, jambs, buttresses, flush crystal inlays, flow sheet & dual keystones
    models["mycelial_rift"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_altars", "mycelialmind:block/mycelial_rift", with_flow=True),
        "elements": [
            _tbox((1.0, 0, 5.0), (15.0, 2.5, 11.0), _faces(A_OBS_RUNE, up=A_AMETHYST_RUNE)),
            _tbox((1.5, 2.5, 6.0), (3.5, 13.5, 10.0), A_AMETHYST_RUNE),
            _tbox((12.5, 2.5, 6.0), (14.5, 13.5, 10.0), A_AMETHYST_RUNE),
            _tbox((1.5, 2.5, 5.2), (3.2, 6.5, 6.0), A_OBS_RUNE),
            _tbox((12.8, 2.5, 5.2), (14.5, 6.5, 6.0), A_OBS_RUNE),
            _tbox((0.8, 7.0, 6.5), (1.5, 9.0, 9.5), A_AMETHYST_CRYSTAL, shade=False),
            _tbox((14.5, 7.0, 6.5), (15.2, 9.0, 9.5), A_AMETHYST_CRYSTAL, shade=False),
            _flow_box((3.5, 2.5, 7.2), (12.5, 13.5, 8.8)),
            _tbox((1.5, 13.5, 5.5), (14.5, 15.6, 10.5), _faces(A_OBS_RUNE, north=A_GOLD_RUNE, south=A_GOLD_RUNE)),
            _tbox((6.5, 13.5, 4.9), (9.5, 15.8, 5.5), A_GOLD_RUNE),
            _tbox((6.5, 13.5, 10.5), (9.5, 15.8, 11.1), A_GOLD_RUNE),
            _tbox((5.5, 15.6, 6.8), (10.5, 16.0, 9.2), A_AMETHYST_CRYSTAL, shade=False),
        ],
    }

    # 15. chitin_pillar (+ chitin_pillar_horizontal): fluted column with flush external ribs & corner brackets
    models["chitin_pillar"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/chitin_pillar_side"),
        "elements": [
            _tbox((1, 0, 1), (15, 2.5, 15), _faces(H_BONE, up=H_OBS, down=H_OBS)),
            _tbox((2.5, 2.5, 2.5), (13.5, 13.5, 13.5), _faces(H_IVORY_SCALE, north=H_BONE, south=H_BONE, east=H_BONE, west=H_BONE)),
            _tbox((1, 13.5, 1), (15, 16, 15), _faces(H_BONE, up=H_OBS, down=H_OBS)),
            # 4 fluted vertical ribs flush to shaft exterior
            _tbox((1.5, 2.5, 6), (2.5, 13.5, 10), H_OBS),
            _tbox((13.5, 2.5, 6), (14.5, 13.5, 10), H_OBS),
            _tbox((6, 2.5, 1.5), (10, 13.5, 2.5), H_OBS),
            _tbox((6, 2.5, 13.5), (10, 13.5, 14.5), H_OBS),
            # 4 flush corner bracket ribs between capitals
            _tbox((1.8, 2.5, 2.5), (2.5, 13.5, 3.8), H_IVORY_SCALE),
            _tbox((13.5, 2.5, 2.5), (14.2, 13.5, 3.8), H_IVORY_SCALE),
            _tbox((1.8, 2.5, 12.2), (2.5, 13.5, 13.5), H_IVORY_SCALE),
            _tbox((13.5, 2.5, 12.2), (14.2, 13.5, 13.5), H_IVORY_SCALE),
        ],
    }
    models["chitin_pillar_horizontal"] = {
        "parent": "mycelialmind:block/chitin_pillar",
    }

    # 16. bio_chitin_lattice: open outer frame, 4 notched corner struts & central amethyst hub
    models["bio_chitin_lattice"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/bio_chitin_lattice"),
        "elements": [
            _tbox((0, 0, 0), (16, 2, 16), _faces(H_OBS, up=H_INDIGO_RUNE, down=H_INDIGO_RUNE)),
            _tbox((0, 14, 0), (16, 16, 16), _faces(H_OBS, up=H_INDIGO_RUNE, down=H_INDIGO_RUNE)),
            _tbox((0, 2, 0), (2, 14, 2), H_OBS),
            _tbox((14, 2, 0), (16, 14, 2), H_OBS),
            _tbox((0, 2, 14), (2, 14, 16), H_OBS),
            _tbox((14, 2, 14), (16, 14, 16), H_OBS),
            # notched cardinal struts + central hub + front/back amethyst faces
            _tbox((7.2, 2.0, 7.2), (8.8, 4.8, 8.8), H_INDIGO_PLATE),
            _tbox((7.2, 11.2, 7.2), (8.8, 14.0, 8.8), H_INDIGO_PLATE),
            _tbox((4.8, 4.8, 4.8), (11.2, 11.2, 11.2), _faces(H_OBS, east=H_VENT, west=H_VENT, up=H_AMETHYST, down=H_AMETHYST)),
            _tbox((5.6, 5.6, 4.2), (10.4, 10.4, 4.8), H_AMETHYST, shade=False),
            _tbox((5.6, 5.6, 11.2), (10.4, 10.4, 11.8), H_AMETHYST, shade=False),
        ],
    }

    # 17. reinforced_bio_barrier: armored bunker bulkhead with notched perimeter frame & 4 flush armor plates
    models["reinforced_bio_barrier"] = {
        "parent": "minecraft:block/block",
        "textures": _atlas_textures("atlas_blocks_hive", "mycelialmind:block/reinforced_bio_barrier"),
        "elements": [
            _tbox((0, 0, 0), (16, 2.5, 16), _faces(H_OBS, up=H_INDIGO_RUNE)),
            _tbox((0, 13.5, 0), (16, 16, 16), _faces(H_OBS, up=H_INDIGO_RUNE)),
            _tbox((0, 2.5, 0), (2.5, 13.5, 2.5), H_OBS),
            _tbox((13.5, 2.5, 0), (16, 13.5, 2.5), H_OBS),
            _tbox((0, 2.5, 13.5), (2.5, 13.5, 16), H_OBS),
            _tbox((13.5, 2.5, 13.5), (16, 13.5, 16), H_OBS),
            _tbox((2.5, 2.5, 2.5), (13.5, 13.5, 13.5), _faces(H_INDIGO_PLATE, up=H_INDIGO_RUNE)),
            # 4 flush cross armor plates on exterior faces
            _tbox((5, 5, 0.5), (11, 11, 2.5), _faces(H_BONE, north=H_IVORY_SCALE)),
            _tbox((5, 5, 13.5), (11, 11, 15.5), _faces(H_BONE, south=H_IVORY_SCALE)),
            _tbox((0.5, 5, 5), (2.5, 11, 11), _faces(H_BONE, west=H_IVORY_SCALE)),
            _tbox((13.5, 5, 5), (15.5, 11, 11), _faces(H_BONE, east=H_IVORY_SCALE)),
        ],
    }

    models["reclaimed_bloom"] = build_reclaimed_bloom_model()
    for kind in ("melee", "projectile", "fire", "explosion", "magic"):
        models["reclaimed_bloom_" + kind] = build_reclaimed_bloom_variant(kind)
    # Apply the dedicated surface textures to exposed faces of the 3D geometry.
    surface_faces = {
        "chitin_pillar": [(0, "down", "chitin_pillar_top"), (2, "up", "chitin_pillar_top")],
        "matriarch_altar": [(14, "up", "matriarch_altar_top")],
        "purification_pylon": [(9, "up", "purification_pylon_top")],
        "spore_vent": [(0, "down", "spore_vent_bottom"), (6, "up", "spore_vent_top")],
    }
    for model_name, faces in surface_faces.items():
        model = models[model_name]
        for element_index, face_name, texture_name in faces:
            model["textures"][texture_name] = "mycelialmind:block/" + texture_name
            face = model["elements"][element_index]["faces"][face_name]
            face["texture"] = "#" + texture_name
            face["uv"] = [0.0, 0.0, 16.0, 16.0]

    return models


def build_reclaimed_bloom_variant(kind: str) -> Dict[str, Any]:
    """Distinct flowering structures for each stimulus, with a shared rooted stalk."""
    elements = [
        _tbox((5.5, 0, 5.5), (10.5, 1, 10.5), H_OBS),
        _tbox((7, 1, 7), (9, 5, 9), H_VEIN),
        _tbox((6, 5, 6), (10, 7, 10), H_VIOLET_SCALE),
    ]
    def petal(frm, to, tile=H_IVORY_SCALE):
        part = _tbox(frm, to, tile, shade=False)
        for face in part["faces"].values():
            face["tintindex"] = 0
        elements.append(part)
    petal((6, 7, 6), (10, 9, 10))
    # Each arm is built in three connected steps, keeping the outer tip distinct.
    def arm(turn, near, far, bottom, top, half_width, tile=H_IVORY_SCALE):
        x1, x2, z1, z2 = 8 - half_width, 8 + half_width, near, far
        corners = [(x1, z1), (x2, z2)]
        for _ in range(turn):
            corners = [(16 - z, x) for x, z in corners]
        xs, zs = zip(*corners)
        petal((min(xs), bottom, min(zs)), (max(xs), top, max(zs)), tile)

    for turn in range(4):
        if kind == "explosion":
            arm(turn, 4, 6, 7, 8.5, 2)
            arm(turn, 2, 4, 7, 8, 1.5)
        elif kind == "melee":
            arm(turn, 4, 6, 7, 11.5, 1.5)
            arm(turn, 3.5, 4, 7.5, 10, 1)
            arm(turn, 4.5, 5.5, 11.5, 12.5, 0.8)
        elif kind == "projectile":
            arm(turn, 5.5, 6, 7, 12.5, 0.9)
            arm(turn, 5.5, 6, 12.5, 14.5, 0.45)
        elif kind == "fire":
            arm(turn, 4, 6, 7, 11, 0.85)
            arm(turn, 4, 5.5, 11, 13, 0.55)
            arm(turn, 4, 5, 13, 14.5 - (turn % 2), 0.3)
        else:
            arm(turn, 5, 6, 7, 11.5, 1)
            arm(turn, 5, 5.75, 11.5, 13.5, 0.55)

    # Connected chitin collars and paired leaf fins give each variant a layered stem.
    for turn in range(4):
        arm(turn, 5.5, 7, 1.5, 2.5, 0.65, H_VIOLET_SCALE)
        arm(turn, 5.0, 7, 3.0, 4.0, 0.55, H_VEIN)
        arm(turn, 4.75, 6, 5.5, 6.5, 0.7, H_BONE)

    if kind == "magic":
        petal((7, 9, 7), (9, 14.5, 9), H_BONE)
        petal((7.25, 14.5, 7.25), (8.75, 15.5, 8.75), H_BONE)
    elif kind == "fire":
        petal((7, 9, 7), (9, 14.5, 9))
        petal((7.25, 14.5, 7.25), (8.75, 16, 8.75))
    elif kind == "melee":
        petal((6.5, 9, 6.5), (9.5, 11, 9.5), H_BONE)
        petal((7, 11, 7), (9, 12, 9), H_BONE)
    elif kind == "projectile":
        petal((7.25, 9, 7.25), (8.75, 13, 8.75), H_BONE)
    for element in elements:
        for face in element["faces"].values():
            face.pop("tintindex", None)
        width = element["to"][0] - element["from"][0]
        depth = element["to"][2] - element["from"][2]
        if width > depth:
            element["faces"]["up"]["rotation"] = 90
            element["faces"]["down"]["rotation"] = 90
    textures = _atlas_textures("atlas_blocks_hive", "mycelialmind:block/spore_bulb")
    textures["atlas"] = "mycelialmind:model_atlas/reclaimed_bloom_" + kind
    textures["particle"] = "mycelialmind:model_atlas/reclaimed_bloom_" + kind + "_particle"
    return {"parent": "minecraft:block/block", "textures": textures, "elements": elements}


def build_reclaimed_bloom_model() -> Dict[str, Any]:
    """Build the alternating crown described in the reclaimed bloom studio guide."""
    elements = [
        _tbox((5.5, 0, 5.5), (10.5, 0.75, 10.5), H_OBS),
        _tbox((6.25, 0.75, 6.25), (9.75, 1.5, 9.75), H_VIOLET_SCALE),
        _tbox((7, 1.5, 7), (9, 4.75, 9), H_VEIN),
        _tbox((6.5, 4.75, 6.5), (9.5, 5.5, 9.5), H_VIOLET_SCALE),
    ]

    # Turn one sculpted petal around the stem in four quarter turns.
    def radial_box(x1, y1, z1, x2, y2, z2, tile, turn, tinted=False, shade=True):
        corners = [(x1, z1), (x2, z2)]
        for _ in range(turn):
            corners = [(16 - z, x) for x, z in corners]
        xs, zs = zip(*corners)
        element = _tbox((min(xs), y1, min(zs)), (max(xs), y2, max(zs)), tile, shade=shade)
        if tinted:
            for face in element["faces"].values():
                face["tintindex"] = 0
        elements.append(element)

    for turn in range(4):
        radial_box(7.25, 1.5, 5.25, 8.75, 2.5, 7, H_VIOLET_SCALE, turn)
        radial_box(6.9, 2.5, 3.75, 9.1, 3.25, 6, H_VIOLET_SCALE, turn)
        if turn % 2 == 0:
            radial_box(7.25, 3.25, 3.5, 8.75, 4, 4.75, H_VEIN, turn)
    elements.append(_tbox((5.75, 5.5, 5.75), (10.25, 7.25, 10.25), H_VIOLET_SCALE))
    for turn in range(4):
        # A low shoulder fills each gap without closing the negative space between tips.
        radial_box(4.5, 5.75, 5.5, 5.75, 7.25, 6.5, H_BONE, turn, tinted=True)
        radial_box(4, 7.25, 5, 5.75, 8, 6, H_IVORY_SCALE, turn, tinted=True)
        radial_box(6.5, 6.25, 4.75, 9.5, 7.25, 5.75, H_BONE, turn, tinted=True)
        radial_box(6, 7.25, 3.5, 10, 8.25, 5.75, H_IVORY_SCALE, turn, tinted=True)
        radial_box(6.25, 8.25, 3, 9.75, 9.25, 4.75, H_IVORY_SCALE, turn, tinted=True)
        tip_height = 10.5 if turn % 2 == 0 else 9.75
        radial_box(7.15, 9.25, 2.5, 8.85, tip_height, 3.75, H_IVORY_SCALE, turn, tinted=True)
    radial_box(6.5, 7.25, 6.5, 9.5, 8.25, 9.5, H_BONE, 0, tinted=True)
    radial_box(7.25, 8.25, 7.25, 8.75, 9.75, 8.75, H_IVORY_SCALE, 0, tinted=True, shade=False)
    radial_box(6.75, 9.75, 6.75, 9.25, 10.75, 9.25, H_IVORY_SCALE, 0, tinted=True, shade=False)
    for element in elements:
        for face in element["faces"].values():
            face.pop("tintindex", None)
        width = element["to"][0] - element["from"][0]
        depth = element["to"][2] - element["from"][2]
        if width > depth:
            element["faces"]["up"]["rotation"] = 90
            element["faces"]["down"]["rotation"] = 90
    textures = _atlas_textures("atlas_blocks_hive", "mycelialmind:block/spore_bulb")
    textures["atlas"] = "mycelialmind:model_atlas/reclaimed_bloom_base"
    textures["particle"] = "mycelialmind:model_atlas/reclaimed_bloom_base_particle"
    return {"parent": "minecraft:block/block", "textures": textures, "elements": elements}


# ---------------------------------------------------------------------------
# 35 Masterwork 3D Item Models (100% unique architecture per item)
# ---------------------------------------------------------------------------

def _faces(all_tile: TileRef, **overrides: TileRef) -> Dict[str, TileRef]:
    d: Dict[str, TileRef] = {"all": all_tile}
    d.update(overrides)
    return d


_WEAPON_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.5, 0.5], "scale": [0.90, 0.90, 0.90]},
    "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4.5, 0.5], "scale": [0.90, 0.90, 0.90]},
    "firstperson_righthand": {"rotation": [0, -90, 28], "translation": [1.0, 2.2, 1.0], "scale": [0.75, 0.75, 0.75]},
    "firstperson_lefthand": {"rotation": [0, 90, -28], "translation": [1.0, 2.2, 1.0], "scale": [0.75, 0.75, 0.75]},
    "gui": {"rotation": [25, 45, -35], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.55, 0.55, 0.55]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
}

_LAUNCHER_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 1.5, -2.0], "scale": [0.9, 0.9, 0.9]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 1.5, -2.0], "scale": [0.9, 0.9, 0.9]},
    "firstperson_righthand": {"rotation": [0, -10, 5], "translation": [0, 3.0, -1.0], "scale": [0.75, 0.75, 0.75]},
    "firstperson_lefthand": {"rotation": [0, 10, -5], "translation": [0, 3.0, -1.0], "scale": [0.75, 0.75, 0.75]},
    "gui": {"rotation": [25, 135, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.55, 0.55, 0.55]},
    "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
}

_TOOL_INJECTOR_DISPLAY = {
    "thirdperson_righthand": {"rotation": [10, -90, 25], "translation": [0, 3.0, 1.0], "scale": [0.68, 0.68, 0.68]},
    "thirdperson_lefthand": {"rotation": [10, 90, -25], "translation": [0, 3.0, 1.0], "scale": [0.68, 0.68, 0.68]},
    "firstperson_righthand": {"rotation": [0, -75, 18], "translation": [0.8, 2.5, 0.5], "scale": [0.62, 0.62, 0.62]},
    "firstperson_lefthand": {"rotation": [0, 75, -18], "translation": [0.8, 2.5, 0.5], "scale": [0.62, 0.62, 0.62]},
    "gui": {"rotation": [28, 225, 0], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.55, 0.55, 0.55]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.90, 0.90, 0.90]},
}

_RELIC_DISPLAY = {
    "thirdperson_righthand": {"rotation": [15, 45, 0], "translation": [0, 2.5, 1.0], "scale": [0.65, 0.65, 0.65]},
    "thirdperson_lefthand": {"rotation": [15, -45, 0], "translation": [0, 2.5, 1.0], "scale": [0.65, 0.65, 0.65]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2.5, 0], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, -45, 0], "translation": [0, 2.5, 0], "scale": [0.6, 0.6, 0.6]},
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.55, 0.55, 0.55]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
}


def _individual_relic_display(yaw: float, scale: float) -> Dict[str, Dict[str, Any]]:
    return {
        "thirdperson_righthand": {"rotation": [12, yaw, 0], "translation": [0, 2.5, 1.0], "scale": [scale, scale, scale]},
        "thirdperson_lefthand": {"rotation": [12, -yaw, 0], "translation": [0, 2.5, 1.0], "scale": [scale, scale, scale]},
        "firstperson_righthand": {"rotation": [0, yaw, 0], "translation": [0, 2.5, 0], "scale": [scale * 0.92, scale * 0.92, scale * 0.92]},
        "firstperson_lefthand": {"rotation": [0, -yaw, 0], "translation": [0, 2.5, 0], "scale": [scale * 0.92, scale * 0.92, scale * 0.92]},
        "gui": {"rotation": [25, 225 + yaw, 0], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
        "ground": {"rotation": [0, yaw, 0], "translation": [0, 3, 0], "scale": [0.55, 0.55, 0.55]},
        "fixed": {"rotation": [0, yaw, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
    }

_MATERIAL_COMPACT_DISPLAY = {
    "thirdperson_righthand": {"rotation": [20, 45, 0], "translation": [0, 2.0, 1.0], "scale": [0.50, 0.50, 0.50]},
    "thirdperson_lefthand": {"rotation": [20, -45, 0], "translation": [0, 2.0, 1.0], "scale": [0.50, 0.50, 0.50]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2.5, 0], "scale": [0.52, 0.52, 0.52]},
    "firstperson_lefthand": {"rotation": [0, -45, 0], "translation": [0, 2.5, 0], "scale": [0.52, 0.52, 0.52]},
    "gui": {"rotation": [32, 225, 0], "translation": [0, 0.5, 0], "scale": [1.05, 1.05, 1.05]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
}


def build_3d_item_models() -> Dict[str, Dict[str, Any]]:
    models: Dict[str, Dict[str, Any]] = {}

    # === 11 Masterwork Weapons, Tech Tools & Relics ===
    # 1. symbiotic_blade: functional sword hierarchy (pommel -> slim waisted grip -> ricasso -> split quillons -> fuller + tapered 3-step blade)
    models["symbiotic_blade"] = {
        "textures": _atlas_textures("atlas_weapon_symbiotic_blade", "mycelialmind:item/symbiotic_blade"),
        "elements": [
            # Pommel + pommel collar + slim ergonomic grip + ricasso
            _tbox((7.0, 0.0, 7.0), (9.0, 1.2, 9.0), W_GOLD_COIL),
            _tbox((7.2, 1.2, 7.2), (8.8, 1.7, 8.8), W_OBS),
            _tbox((7.4, 1.7, 7.4), (8.6, 4.6, 8.6), W_INDIGO_COIL),
            _tbox((7.2, 4.6, 7.0), (8.8, 5.4, 9.0), W_OBS),
            _tbox((6.4, 2.5, 7.0), (7.2, 5.4, 9.0), W_OBS),
            # Split crossguard with central cyan tang socket + tapered swept quillons
            _tbox((5.2, 5.4, 6.8), (7.0, 6.2, 9.2), W_OBS),
            _tbox((9.0, 5.4, 6.8), (10.8, 6.2, 9.2), W_OBS),
            _tbox((7.0, 5.4, 6.7), (9.0, 6.2, 9.3), W_CYAN, shade=False),
            _tbox((3.8, 5.5, 7.0), (5.2, 6.2, 9.0), W_BONE, rotation=_rot((5.2, 6.2, 8.0), "z", -22.5)),
            _tbox((10.8, 5.5, 7.0), (12.2, 6.2, 9.0), W_BONE, rotation=_rot((10.8, 6.2, 8.0), "z", 22.5)),
            # Stepped single-edged blade with a shallow curve and a luminous vein.
            _tbox((6.2, 6.2, 7.5), (9.4, 10.0, 8.6), W_CYAN),
            _tbox((6.4, 10.0, 7.5), (8.8, 13.6, 8.6), W_CYAN),
            _tbox((7.2, 6.2, 6.9), (8.2, 10.0, 7.5), W_VIOLET),
            _tbox((7.2, 10.0, 6.9), (8.2, 13.6, 7.5), W_VIOLET),
            _tbox((5.6, 6.2, 7.0), (6.2, 10.0, 8.6), W_BONE),
            _tbox((5.8, 10.0, 7.0), (6.4, 12.8, 8.6), W_BONE),
            _tbox((7.2, 7.2, 8.6), (8.4, 8.1, 9.0), W_VIOLET),
            _tbox((7.7, 8.1, 8.6), (8.1, 9.0, 8.9), W_VIOLET),
            _tbox((7.5, 9.0, 8.6), (8.5, 9.9, 9.0), W_VIOLET),
            _tbox((7.9, 9.9, 8.6), (8.3, 10.8, 8.9), W_VIOLET),
            _tbox((7.8, 10.8, 8.6), (8.6, 11.6, 8.95), W_VIOLET),
            _tbox((7.65, 13.6, 6.9), (8.35, 14.9, 8.3), W_CYAN, shade=False),
            _tbox((7.8, 14.9, 7.2), (8.2, 16.0, 8.0), W_CYAN, shade=False),
        ],
        "display": {
            **_WEAPON_DISPLAY,
            "firstperson_righthand": {**_WEAPON_DISPLAY["firstperson_righthand"], "rotation": [0, -45, 28]},
            "firstperson_lefthand": {**_WEAPON_DISPLAY["firstperson_lefthand"], "rotation": [0, 45, -28]},
        },
    }

    # 2. enzyme_lance: functional polearm hierarchy (butt cap -> slim fluted shaft -> guard cup -> capillary enzyme chamber -> 3-stage needle)
    models["enzyme_lance"] = {
        "textures": _atlas_textures("atlas_weapon_enzyme_lance", "mycelialmind:item/enzyme_lance"),
        "elements": [
            _tbox((7.2, 0.0, 7.2), (8.8, 1.2, 8.8), W_OBS),
            _tbox((7.5, 1.2, 7.5), (8.5, 5.2, 8.5), W_BONE),
            _tbox((7.1, 5.2, 7.1), (8.9, 5.9, 8.9), W_GOLD_COIL),
            _tbox((7.5, 5.9, 7.5), (8.5, 8.6, 8.5), W_BONE),
            _tbox((6.0, 8.6, 6.0), (10.0, 9.6, 10.0), W_OBS),
            _tbox((6.9, 9.6, 6.9), (9.1, 12.0, 9.1), W_EMBER, shade=False),
            # Exterior capillary feed-tubes
            _tbox((6.3, 9.6, 7.5), (6.9, 12.0, 8.5), W_BRASS),
            _tbox((9.1, 9.6, 7.5), (9.7, 12.0, 8.5), W_BRASS),
            _tbox((6.6, 12.0, 6.6), (9.4, 12.8, 9.4), W_BRUSHED),
            _tbox((7.1, 12.8, 7.1), (8.9, 14.1, 8.9), W_BRUSHED),
            _tbox((7.4, 14.1, 7.4), (8.6, 15.1, 8.6), W_BRASS),
            _tbox((7.7, 15.1, 7.7), (8.3, 16.0, 8.3), W_IVORY),
            _tbox((6.0, 12.0, 7.4), (6.6, 15.0, 8.6), W_BONE),
            _tbox((9.4, 12.0, 7.4), (10.0, 15.0, 8.6), W_BONE),
        ],
        "display": _WEAPON_DISPLAY,
    }

    # 3. neutralizing_spore_launcher: stock + grip + trigger guard + picatinny rail + side drum + shrouded barrel & muzzle brake
    models["neutralizing_spore_launcher"] = {
        "textures": _atlas_textures("atlas_weapon_spore_launcher", "mycelialmind:item/neutralizing_spore_launcher"),
        "elements": [
            _tbox((6.9, 6.6, 12.0), (9.1, 10.0, 15.5), W_OBS),
            _tbox((7.1, 2.5, 9.2), (8.9, 6.5, 11.2), W_INDIGO_COIL, rotation=_rot((8.0, 6.5, 11.2), "x", -22.5)),
            _tbox((7.5, 5.2, 7.0), (8.5, 6.5, 9.0), W_OBS),
            _tbox((6.3, 6.5, 4.8), (9.7, 10.5, 12.0), _faces(W_PLAT, east=W_VENT, west=W_VENT, up=W_BRUSHED)),
            _tbox((9.7, 6.4, 6.8), (11.2, 9.8, 9.8), W_AQUA),
            _tbox((11.2, 6.8, 6.4), (12.2, 9.4, 10.2), W_AQUA),
            _tbox((12.2, 7.2, 7.0), (12.8, 9.0, 9.6), W_CHARTREUSE),
            # Layered spore chamber above the receiver.
            _tbox((7.0, 10.5, 6.0), (9.0, 11.1, 10.0), W_OBS),
            _tbox((6.3, 11.1, 5.7), (9.7, 12.5, 10.3), W_AQUA),
            _tbox((6.7, 12.5, 6.1), (9.3, 13.2, 9.9), W_CHARTREUSE),
            # Shrouded barrel + stepped muzzle brake
            _tbox((6.8, 7.3, 1.4), (9.2, 9.7, 4.8), _faces(W_VENT, up=W_BRUSHED, down=W_OBS)),
            _tbox((6.5, 7.0, 0.0), (7.2, 10.0, 1.4), W_AQUA),
            _tbox((8.8, 7.0, 0.0), (9.5, 10.0, 1.4), W_AQUA),
            _tbox((7.2, 9.3, 0.0), (8.8, 10.0, 1.4), W_AQUA),
            _tbox((7.2, 7.0, 0.0), (8.8, 7.7, 1.4), W_AQUA),
        ],
        "display": _LAUNCHER_DISPLAY,
    }

    # 4. bio_scanner
    models["bio_scanner"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/bio_scanner"),
        "elements": [
            # Ergonomic lower handle grip + pommel + brass collar + slimmer upper reader head + emitter & secondary lens
            _tbox((6.1, 0.3, 6.7), (9.9, 1.2, 9.3), B_BRASS_COIL),
            _tbox((6.5, 1.2, 7.0), (9.5, 4.8, 9.0), _faces(B_OBS_COIL, south=B_VENT)),
            _tbox((6.1, 4.8, 6.7), (9.9, 5.6, 9.3), B_BRASS_COIL),
            _tbox((4.8, 5.6, 6.6), (11.2, 11.2, 9.4), _faces(B_OBS_COIL, up=B_PLAT, south=B_VENT)),
            _tbox((5.4, 6.6, 6.1), (10.6, 10.5, 6.6), B_GLASS_CYAN, shade=False),
            _tbox((5.4, 5.7, 6.1), (10.6, 6.4, 6.6), _faces(B_VENT, north=B_BRASS_COIL)),
            _tbox((4.1, 6.6, 7.2), (4.8, 10.2, 8.8), B_PLAT),
            _tbox((11.2, 6.2, 7.1), (12.3, 10.2, 8.9), _faces(B_BRASS_COIL, east=B_GOLD_RUNE)),
            _tbox((5.6, 6.4, 9.4), (10.4, 10.2, 10.2), _faces(B_OBS_COIL, south=B_VENT)),
            _tbox((7.0, 11.2, 7.2), (9.0, 12.2, 8.8), B_GLASS_CYAN, shade=False),
            _tbox((5.3, 11.2, 7.4), (6.4, 15.2, 8.6), B_PLAT, rotation=_rot((5.3, 11.2, 8.0), "z", 22.5)),
            _tbox((9.6, 11.2, 7.4), (10.7, 14.4, 8.6), B_AQUA, rotation=_rot((10.7, 11.2, 8.0), "z", -22.5), shade=False),
        ],
        "display": _TOOL_INJECTOR_DISPLAY,
    }

    # 5. bio_extractor (Surgical Biopsy Extractor: angled pistol grip, vacuum plunger, venom chamber & twin biopsy jaws)
    models["bio_extractor"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/bio_extractor"),
        "elements": [
            _tbox((7.0, 1.2, 7.2), (9.0, 5.4, 9.2), _faces(B_OBS_COIL, south=B_BRASS_COIL), rotation=_rot((8.0, 5.4, 9.2), "x", -22.5)),
            _tbox((5.8, 5.4, 5.2), (10.2, 8.4, 10.8), _faces(B_PLAT, north=B_VENT, south=B_OBS_COIL)),
            _tbox((6.8, 6.0, 10.8), (9.2, 7.8, 13.4), B_BRASS_COIL),
            _tbox((6.2, 5.6, 13.4), (9.8, 8.2, 14.4), B_OBS_COIL),
            _tbox((6.5, 8.4, 5.6), (9.5, 10.4, 10.0), B_VENOM, shade=False),
            _tbox((6.2, 10.4, 5.6), (9.8, 11.2, 10.0), _faces(B_PLAT, up=B_GOLD_RUNE)),
            _tbox((5.6, 5.6, 4.0), (10.4, 8.2, 5.2), _faces(B_BRASS_COIL, north=B_VENT)),
            _tbox((7.6, 6.5, 0.8), (8.4, 7.3, 4.0), B_VENOM, shade=False),
            _tbox((5.6, 6.4, 1.6), (6.5, 7.4, 4.0), B_PLAT, rotation=_rot((5.6, 6.9, 4.0), "y", 22.5)),
            _tbox((9.5, 6.4, 1.6), (10.4, 7.4, 4.0), B_PLAT, rotation=_rot((10.4, 6.9, 4.0), "y", -22.5)),
        ],
        "display": _TOOL_INJECTOR_DISPLAY,
    }

    # 6. synaptic_suppressor: forked emitter cage around a narrow cyan suppressor spine
    models["synaptic_suppressor"] = {
        "textures": _atlas_textures("atlas_relic_synaptic_suppressor", "mycelialmind:item/synaptic_suppressor"),
        "elements": [
            _tbox((7.0, 0.5, 7.0), (9.0, 1.8, 9.0), S_GOLD),
            _tbox((7.4, 1.8, 7.4), (8.6, 5.3, 8.6), S_DARK),
            _tbox((5.2, 5.3, 6.3), (10.8, 6.7, 9.7), S_ALLOY),
            _tbox((7.25, 6.7, 7.2), (8.75, 13.25, 8.8), S_CYAN, shade=False),
            _tbox((4.3, 6.7, 7.0), (5.5, 13.25, 9.0), _faces(S_DARK, east=S_VENT)),
            _tbox((10.5, 6.7, 7.0), (11.7, 13.25, 9.0), _faces(S_DARK, west=S_VENT)),
            _tbox((4.3, 13.25, 7.0), (11.7, 14.5, 9.0), S_GOLD),
            _tbox((7.6, 14.5, 7.5), (8.4, 15.6, 8.5), S_AMETHYST, shade=False),
        ],
        "display": _individual_relic_display(-18, 0.76),
    }

    # 7. tide_beacon: three-footed tide bell with a wide stepped crown
    models["tide_beacon"] = {
        "textures": _atlas_textures("atlas_relic_tide_beacon", "mycelialmind:item/tide_beacon"),
        "elements": [
            _tbox((3.2, 0.0, 6.6), (7.0, 1.0, 9.4), T_BRASS),
            _tbox((9.0, 0.0, 6.6), (12.8, 1.0, 9.4), T_BRASS),
            _tbox((7.0, 0.0, 3.2), (9.0, 1.0, 7.0), T_BRASS),
            _tbox((4.0, 1.0, 7.0), (7.0, 4.8, 9.0), T_VIOLET),
            _tbox((9.0, 1.0, 7.0), (12.0, 4.8, 9.0), T_VIOLET),
            _tbox((7.0, 1.0, 4.0), (9.0, 4.8, 7.0), T_VIOLET),
            _tbox((6.0, 4.8, 6.0), (10.0, 6.2, 10.0), T_GOLD),
            _tbox((7.2, 6.2, 7.2), (8.8, 10.5, 8.8), T_INDIGO),
            _tbox((5.5, 10.5, 5.5), (10.5, 12.4, 10.5), T_CYAN, shade=False),
            _tbox((4.2, 12.4, 4.2), (11.8, 13.4, 11.8), T_VENT),
            _tbox((6.0, 13.4, 6.0), (10.0, 15.4, 10.0), T_CRYSTAL, shade=False),
        ],
        "display": _individual_relic_display(22, 0.72),
    }

    # 8. neural_echo_decoy: central emitter stem, flush base plinth & anchor feet connecting orb & 4 antennae
    models["neural_echo_decoy"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/neural_echo_decoy"),
        "elements": [
            _tbox((5.2, 0.2, 5.2), (10.8, 1.0, 10.8), R_BRASS),
            _tbox((4.5, 1.0, 4.5), (11.5, 3.2, 11.5), R_OBS_RUNE),
            _tbox((3.6, 1.0, 6.5), (4.5, 2.5, 9.5), R_BRASS),
            _tbox((11.5, 1.0, 6.5), (12.4, 2.5, 9.5), R_BRASS),
            _tbox((6.0, 3.2, 6.0), (10.0, 8.0, 10.0), R_INDIGO),
            _tbox((7.2, 8.0, 7.2), (8.8, 9.5, 8.8), R_BRASS),
            _tbox((6.5, 9.5, 6.5), (9.5, 12.8, 9.5), R_AMETHYST, shade=False),
            _tbox((4.5, 3.2, 7.3), (5.7, 11.8, 8.7), R_PLAT, rotation=_rot((4.5, 3.2, 8.0), "z", 22.5)),
            _tbox((10.3, 3.2, 7.3), (11.5, 11.8, 8.7), R_PLAT, rotation=_rot((11.5, 3.2, 8.0), "z", -22.5)),
            _tbox((7.3, 3.2, 4.5), (8.7, 11.8, 5.7), R_PLAT, rotation=_rot((8.0, 3.2, 4.5), "x", -22.5)),
            _tbox((7.3, 3.2, 10.3), (8.7, 11.8, 11.5), R_PLAT, rotation=_rot((8.0, 3.2, 11.5), "x", 22.5)),
        ],
        "display": _RELIC_DISPLAY,
    }

    # 9. overmind_crown: three high neural tines above a broad dark diadem and inset eye
    models["overmind_crown"] = {
        "textures": _atlas_textures("atlas_relic_overmind_crown", "mycelialmind:item/overmind_crown"),
        "elements": [
            _tbox((3.0, 3.8, 6.5), (13.0, 5.2, 9.5), C_OBSIDIAN),
            _tbox((3.0, 5.2, 6.8), (13.0, 6.5, 9.2), C_GOLD),
            _tbox((1.4, 5.0, 7.0), (3.0, 8.2, 9.0), C_OBSIDIAN),
            _tbox((13.0, 5.0, 7.0), (14.6, 8.2, 9.0), C_OBSIDIAN),
            _tbox((6.5, 6.5, 5.5), (9.5, 8.6, 7.0), C_GEM, shade=False),
            _tbox((3.8, 6.5, 7.0), (5.2, 9.2, 9.0), C_AMETHYST),
            _tbox((2.8, 9.2, 7.2), (4.2, 12.0, 8.8), C_GOLD),
            _tbox((7.1, 8.6, 5.8), (8.9, 10.5, 7.0), C_VIOLET),
            _tbox((7.3, 10.5, 5.8), (8.7, 14.0, 7.4), C_GOLD),
            _tbox((10.8, 6.5, 7.0), (12.2, 9.2, 9.0), C_AMETHYST),
            _tbox((11.8, 9.2, 7.2), (13.2, 12.0, 8.8), C_GOLD),
        ],
        "display": _individual_relic_display(0, 0.68),
    }

    # 10. purifier_drone_core: chassis with non-overlapping rotor arms connecting all 4 micro-rotors
    models["purifier_drone_core"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/purifier_drone_core"),
        "elements": [
            _tbox((5.0, 5.0, 5.0), (11.0, 11.0, 11.0), R_PLAT),
            _tbox((6.2, 6.2, 4.4), (9.8, 9.8, 5.0), R_CYAN, shade=False),
            _tbox((4.0, 7.2, 4.0), (6.2, 8.8, 5.0), R_BRASS),
            _tbox((9.8, 7.2, 4.0), (12.0, 8.8, 5.0), R_BRASS),
            _tbox((4.0, 7.2, 11.0), (12.0, 8.8, 12.2), R_BRASS),
            # 4 individual outward rotor arms flush to upper chassis corners + rotors on top
            _tbox((3.2, 9.2, 3.2), (5.0, 10.2, 5.0), R_PLAT),
            _tbox((11.0, 9.2, 3.2), (12.8, 10.2, 5.0), R_PLAT),
            _tbox((3.2, 9.2, 11.0), (5.0, 10.2, 12.8), R_PLAT),
            _tbox((11.0, 9.2, 11.0), (12.8, 10.2, 12.8), R_PLAT),
            _tbox((2.0, 10.2, 2.0), (4.5, 11.2, 4.5), R_CYAN, shade=False),
            _tbox((11.5, 10.2, 2.0), (14.0, 11.2, 4.5), R_CYAN, shade=False),
            _tbox((2.0, 10.2, 11.5), (4.5, 11.2, 14.0), R_CYAN, shade=False),
            _tbox((11.5, 10.2, 11.5), (14.0, 11.2, 14.0), R_CYAN, shade=False),
            _tbox((5.8, 11.0, 5.8), (10.2, 12.2, 10.2), R_OBS_RUNE),
            _tbox((4.8, 3.6, 5.4), (5.8, 5.0, 10.6), R_BRASS),
            _tbox((10.2, 3.6, 5.4), (11.2, 5.0, 10.6), R_BRASS),
        ],
        "display": _RELIC_DISPLAY,
    }

    # 11. chimera_ovum
    models["chimera_ovum"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/chimera_ovum"),
        "elements": [
            _tbox((5.0, 2.0, 5.0), (11.0, 4.0, 11.0), R_VIOLET_VEIN),
            _tbox((4.2, 4.0, 4.2), (11.8, 10.5, 11.8), R_OBS_SCALE),
            _tbox((6.0, 6.0, 3.6), (10.0, 9.5, 4.2), R_CHARTREUSE, shade=False),
            _tbox((6.0, 6.0, 11.8), (10.0, 9.5, 12.4), R_CHARTREUSE, shade=False),
            _tbox((5.0, 10.5, 5.0), (11.0, 12.5, 11.0), R_VIOLET_VEIN),
            _tbox((5.5, 12.5, 5.5), (10.5, 14.2, 10.5), R_BONE_SCALE),
            _tbox((2.8, 4.2, 6.8), (4.2, 9.2, 9.2), R_BONE_SCALE, rotation=_rot((4.2, 4.2, 8.0), "z", 22.5)),
            _tbox((11.8, 4.2, 6.8), (13.2, 9.2, 9.2), R_BONE_SCALE, rotation=_rot((11.8, 4.2, 8.0), "z", -22.5)),
        ],
        "display": _RELIC_DISPLAY,
    }

    # === 4 Chitin Armor 3D Gear Models (multi-face interior/exterior) ===
    models["chitin_helmet"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/chitin_helmet"),
        "elements": [
            _tbox((3.6, 4.5, 3.6), (12.4, 10.5, 12.4), _faces(R_OBS_SCALE, north=R_OBS_RUNE, east=R_BONE_SCALE, west=R_BONE_SCALE, down=R_INDIGO)),
            _tbox((4.2, 5.4, 2.9), (11.8, 7.2, 3.6), R_AMETHYST, shade=False),
            _tbox((3.6, 3.2, 3.6), (5.6, 4.5, 6.2), _faces(R_BONE_SCALE, east=R_INDIGO)),
            _tbox((10.4, 3.2, 3.6), (12.4, 4.5, 6.2), _faces(R_BONE_SCALE, west=R_INDIGO)),
            _tbox((2.3, 10.5, 4.2), (13.7, 12.33, 11.8), _faces(R_BONE_SCALE, up=R_OBS_RUNE)),
            _tbox((7.3, 12.33, 4.8), (8.7, 13.6, 11.2), R_OBS_RUNE),
            _tbox((2.4, 12.3, 6.6), (4.0, 15.2, 8.4), R_BONE_SCALE, rotation=_rot((2.4, 12.3, 7.5), "z", 22.5)),
            _tbox((12.0, 12.3, 6.6), (13.6, 15.2, 8.4), R_BONE_SCALE, rotation=_rot((13.6, 12.3, 7.5), "z", -22.5)),
        ],
        "display": _RELIC_DISPLAY,
    }

    models["chitin_chestplate"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/chitin_chestplate"),
        "elements": [
            _tbox((4.8, 1.8, 5.0), (11.2, 3.6, 11.0), _faces(R_INDIGO, north=R_OBS_RUNE)),
            _tbox((6.8, 2.0, 4.4), (9.2, 3.4, 5.0), R_BONE_SCALE),
            _tbox((4.0, 3.6, 5.0), (12.0, 10.8, 11.0), _faces(R_OBS_SCALE, north=R_OBS_RUNE, south=R_INDIGO, east=R_BONE_SCALE, west=R_BONE_SCALE)),
            _tbox((5.8, 6.2, 4.3), (10.2, 9.8, 5.0), R_AMETHYST, shade=False),
            _tbox((7.2, 4.4, 11.0), (8.8, 10.4, 11.8), R_BONE_SCALE),
            _tbox((3.62, 10.8, 5.0), (12.38, 12.6, 11.0), _faces(R_INDIGO, up=R_OBS_RUNE)),
            _tbox((1.4, 9.6, 4.6), (3.8, 13.0, 11.4), _faces(R_BONE_SCALE, down=R_INDIGO), rotation=_rot((3.8, 13.0, 8.0), "z", -22.5)),
            _tbox((12.2, 9.6, 4.6), (14.6, 13.0, 11.4), _faces(R_BONE_SCALE, down=R_INDIGO), rotation=_rot((12.2, 13.0, 8.0), "z", 22.5)),
        ],
        "display": _RELIC_DISPLAY,
    }

    models["chitin_leggings"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/chitin_leggings"),
        "elements": [
            _tbox((4.0, 10.6, 5.2), (12.0, 13.2, 10.8), _faces(R_OBS_RUNE, up=R_INDIGO)),
            _tbox((6.8, 11.0, 4.6), (9.2, 12.8, 5.2), R_BONE_SCALE),
            _tbox((4.3, 2.0, 5.5), (7.3, 10.6, 10.5), _faces(R_OBS_SCALE, east=R_INDIGO, west=R_BONE_SCALE)),
            _tbox((8.7, 2.0, 5.5), (11.7, 10.6, 10.5), _faces(R_OBS_SCALE, west=R_INDIGO, east=R_BONE_SCALE)),
            _tbox((4.3, 5.4, 4.7), (7.3, 8.0, 5.5), R_BONE_SCALE),
            _tbox((8.7, 5.4, 4.7), (11.7, 8.0, 5.5), R_BONE_SCALE),
            # 2 lateral thigh armor plates & 2 lower shin greaves
            _tbox((3.5, 6.2, 6.0), (4.3, 10.0, 10.0), R_BONE_SCALE),
            _tbox((11.7, 6.2, 6.0), (12.5, 10.0, 10.0), R_BONE_SCALE),
            _tbox((4.5, 2.4, 4.8), (7.1, 4.9, 5.5), _faces(R_OBS_RUNE, north=R_BONE_SCALE)),
            _tbox((8.9, 2.4, 4.8), (11.5, 4.9, 5.5), _faces(R_OBS_RUNE, north=R_BONE_SCALE)),
        ],
        "display": _RELIC_DISPLAY,
    }

    models["chitin_boots"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/chitin_boots"),
        "elements": [
            _tbox((3.3, 2.0, 4.2), (7.1, 7.6, 11.4), _faces(R_OBS_SCALE, west=R_BONE_SCALE, down=R_INDIGO)),
            _tbox((8.9, 2.0, 4.2), (12.7, 7.6, 11.4), _faces(R_OBS_SCALE, east=R_BONE_SCALE, down=R_INDIGO)),
            # heel strap bridging left & right boots for a connected pair display
            _tbox((7.1, 6.2, 7.2), (8.9, 7.2, 8.8), R_BONE_SCALE),
            _tbox((3.1, 2.0, 2.6), (7.3, 4.4, 4.2), R_BONE_SCALE),
            _tbox((8.7, 2.0, 2.6), (12.9, 4.4, 4.2), R_BONE_SCALE),
            _tbox((3.5, 7.6, 4.4), (6.9, 8.6, 11.2), _faces(R_OBS_RUNE, up=R_INDIGO)),
            _tbox((9.1, 7.6, 4.4), (12.5, 8.6, 11.2), _faces(R_OBS_RUNE, up=R_INDIGO)),
            _tbox((4.5, 4.5, 11.4), (5.9, 7.4, 12.8), R_AMETHYST, shade=False),
            _tbox((10.1, 4.5, 11.4), (11.5, 7.4, 12.8), R_AMETHYST, shade=False),
        ],
        "display": _RELIC_DISPLAY,
    }

    # === 17 Tactical, Biotech & Endgame Relics (100% unique silhouettes) ===
    models["purifier_grenade"] = {
        "textures": _atlas_textures("atlas_weapon_purifier_grenade", "mycelialmind:item/purifier_grenade"),
        "elements": [
            _tbox((5.6, 2.0, 5.6), (10.4, 3.0, 10.4), _faces(B_IVORY, down=B_OBS_COIL)),
            _tbox((5.2, 3.0, 5.2), (10.8, 4.2, 10.8), B_IVORY),
            _tbox((4.8, 4.2, 4.8), (11.2, 8.6, 11.2), B_IVORY),
            _tbox((4.2, 4.4, 7.2), (4.8, 8.4, 8.8), B_OBS_COIL),
            _tbox((11.2, 4.4, 7.2), (11.8, 8.4, 8.8), B_OBS_COIL),
            _tbox((7.2, 4.4, 4.2), (8.8, 8.4, 4.8), B_OBS_COIL),
            _tbox((5.2, 8.6, 5.2), (10.8, 9.6, 10.8), B_IVORY),
            _tbox((5.6, 9.6, 5.6), (10.4, 10.6, 10.4), B_IVORY),
            _tbox((7.0, 10.6, 6.6), (9.8, 11.6, 9.4), B_EMBER),
            _tbox((7.0, 11.6, 6.6), (9.8, 12.6, 9.4), B_BRASS_COIL),
            _tbox((5.8, 12.6, 7.1), (10.2, 14.3, 8.9), B_VENT),
            _tbox((4.2, 11.4, 7.6), (7.0, 12.2, 8.4), B_GOLD_RUNE),
            _tbox((10.2, 8.4, 7.4), (10.8, 13.6, 8.6), B_PLAT, rotation=_rot((10.2, 13.6, 8.0), "z", 22.5)),
        ],
        "display": _TOOL_INJECTOR_DISPLAY,
    }

    # 5 Unique Vials (no shared template)
    # 1) spore_antidote: compact medical ampoule with horizontal platinum band & pressure ring cap
    models["spore_antidote"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/spore_antidote"),
        "elements": [
            _tbox((5.2, 1.0, 5.2), (10.8, 2.4, 10.8), _faces(B_OBS_COIL, up=B_PLAT)),
            _tbox((5.6, 2.4, 5.6), (10.4, 4.4, 10.4), B_VENOM, shade=False),
            _tbox((5.2, 4.4, 5.2), (10.8, 5.6, 10.8), _faces(B_PLAT, north=B_IVORY, south=B_IVORY)),
            _tbox((6.6, 4.6, 4.8), (9.4, 5.4, 5.2), B_IVORY, shade=False),
            _tbox((5.6, 5.6, 5.6), (10.4, 8.2, 10.4), B_VENOM, shade=False),
            _tbox((6.6, 8.2, 6.6), (9.4, 10.0, 9.4), B_BRASS_COIL),
            _tbox((6.0, 10.0, 6.0), (10.0, 12.0, 10.0), B_OBS_COIL),
            _tbox((7.2, 12.0, 7.4), (8.8, 13.4, 8.6), B_PLAT),
        ],
        "display": _RELIC_DISPLAY,
    }

    # 2) concentrated_antidote: twin-chamber pressurized flask with mixer header & purge valve
    models["concentrated_antidote"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/concentrated_antidote"),
        "elements": [
            _tbox((4.0, 1.2, 5.6), (12.0, 2.6, 10.4), _faces(B_OBS_COIL, up=B_GOLD_RUNE)),
            _tbox((4.6, 2.6, 6.2), (7.2, 9.4, 9.8), B_AQUA, shade=False),
            _tbox((8.8, 2.6, 6.2), (11.4, 9.4, 9.8), B_AQUA, shade=False),
            _tbox((7.2, 5.2, 7.2), (8.8, 6.8, 8.8), B_PLAT),
            _tbox((4.2, 9.4, 5.8), (11.8, 11.2, 10.2), _faces(B_GOLD_RUNE, north=B_GLASS_CYAN, south=B_GLASS_CYAN)),
            _tbox((6.4, 11.2, 6.4), (9.6, 12.8, 9.6), B_PLAT),
            _tbox((7.3, 12.8, 7.3), (8.7, 14.4, 8.7), B_BRASS_COIL),
            _tbox((6.2, 13.4, 7.6), (7.3, 14.2, 8.4), B_VENT),
        ],
        "display": _RELIC_DISPLAY,
    }

    # 3) counter_serum: reactive centrifuge capsule suspended inside an octagonal gyro ring
    models["counter_serum"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/counter_serum"),
        "elements": [
            _tbox((5.0, 1.0, 5.0), (11.0, 2.4, 11.0), _faces(B_OBS_COIL, up=B_PLAT)),
            _tbox((6.8, 2.4, 6.8), (9.2, 4.2, 9.2), B_BRASS_COIL),
            _tbox((5.8, 4.2, 5.8), (10.2, 9.8, 10.2), B_CHARTREUSE, shade=False),
            _tbox((3.6, 6.2, 7.0), (5.8, 7.8, 9.0), B_PLAT),
            _tbox((10.2, 6.2, 7.0), (12.4, 7.8, 9.0), B_PLAT),
            _tbox((3.8, 7.8, 7.4), (5.0, 11.2, 8.6), B_BRASS_COIL, rotation=_rot((3.8, 7.8, 8.0), "z", 22.5)),
            _tbox((11.0, 7.8, 7.4), (12.2, 11.2, 8.6), B_BRASS_COIL, rotation=_rot((12.2, 7.8, 8.0), "z", -22.5)),
            _tbox((5.6, 9.8, 5.6), (10.4, 11.4, 10.4), _faces(B_PLAT, north=B_CHARTREUSE, up=B_GOLD_RUNE)),
            _tbox((10.4, 9.9, 7.3), (11.6, 11.2, 8.7), B_BRASS_COIL),
            _tbox((6.8, 11.4, 6.8), (9.2, 13.4, 9.2), B_BONE),
        ],
        "display": _RELIC_DISPLAY,
    }

    # 4) genetic_sample: cryo-biopsy tube with 4-step alternating double helix core & reader cap
    models["genetic_sample"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/genetic_sample"),
        "elements": [
            _tbox((5.2, 0.8, 5.2), (10.8, 2.2, 10.8), _faces(B_OBS_COIL, up=B_CYAN_COIL)),
            _tbox((4.6, 2.2, 7.3), (5.4, 11.8, 8.7), B_PLAT),
            _tbox((10.6, 2.2, 7.3), (11.4, 11.8, 8.7), B_PLAT),
            _tbox((6.0, 2.2, 6.6), (8.6, 4.6, 9.4), B_AMETHYST, shade=False),
            _tbox((7.4, 4.6, 6.6), (10.0, 7.0, 9.4), B_CYAN_COIL, shade=False),
            _tbox((6.0, 7.0, 6.6), (8.6, 9.4, 9.4), B_AMETHYST, shade=False),
            _tbox((7.4, 9.4, 6.6), (10.0, 11.8, 9.4), B_CYAN_COIL, shade=False),
            _tbox((4.6, 11.8, 5.8), (11.4, 13.4, 10.2), _faces(B_PLAT, north=B_GLASS_CYAN, up=B_OBS_COIL)),
            _tbox((6.8, 13.4, 6.8), (9.2, 15.0, 9.2), B_BRASS_COIL),
        ],
        "display": _RELIC_DISPLAY,
    }

    # 5) symbiotic_mutagen: embryonic mutagenic reactor clasped by chitinous claws & inoculation needle
    models["symbiotic_mutagen"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/symbiotic_mutagen"),
        "elements": [
            _tbox((5.4, 1.0, 5.4), (10.6, 2.4, 10.6), B_OBS_COIL),
            _tbox((5.0, 2.4, 5.0), (11.0, 3.6, 11.0), _faces(B_GOLD_RUNE, up=B_EMBER)),
            _tbox((5.4, 3.6, 5.4), (10.6, 9.6, 10.6), B_EMBER, shade=False),
            _tbox((10.6, 4.8, 6.2), (11.8, 8.2, 9.8), B_CHARTREUSE, shade=False),
            _tbox((3.8, 3.6, 7.3), (5.0, 10.4, 8.7), B_BONE, rotation=_rot((5.0, 3.6, 8.0), "z", 22.5)),
            _tbox((7.3, 3.6, 11.0), (8.7, 10.4, 12.2), B_BONE, rotation=_rot((8.0, 3.6, 11.0), "x", 22.5)),
            _tbox((5.6, 9.6, 5.6), (10.4, 11.2, 10.4), _faces(B_GOLD_RUNE, up=B_EMBER)),
            _tbox((6.8, 11.2, 6.8), (9.2, 13.0, 9.2), B_BONE),
            _tbox((7.5, 13.0, 7.5), (8.5, 15.2, 8.5), B_EMBER, shade=False),
        ],
        "display": _RELIC_DISPLAY,
    }

    # 4 Unique Cores (no shared template)
    # 1) synaptic_core: living synaptic ganglion on bone cradle with curved ribs & 4 upper axons
    models["synaptic_core"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/synaptic_core"),
        "elements": [
            _tbox((5.0, 2.0, 4.8), (11.0, 3.8, 11.2), _faces(R_BONE_SCALE, up=R_VIOLET_VEIN)),
            _tbox((5.4, 3.8, 5.4), (10.6, 9.8, 10.6), R_AMETHYST, shade=False),
            _tbox((3.8, 3.8, 6.8), (5.0, 10.6, 9.2), R_BONE_SCALE, rotation=_rot((5.0, 3.8, 8.0), "z", 22.5)),
            _tbox((11.0, 3.8, 6.8), (12.2, 10.6, 9.2), R_BONE_SCALE, rotation=_rot((11.0, 3.8, 8.0), "z", -22.5)),
            _tbox((5.6, 9.8, 5.6), (7.0, 13.8, 7.0), R_GOLD_CRYSTAL, shade=False),
            _tbox((9.0, 9.8, 5.6), (10.4, 13.8, 7.0), R_VIOLET_VEIN, shade=False),
            _tbox((5.6, 9.8, 9.0), (7.0, 13.8, 10.4), R_VIOLET_VEIN, shade=False),
            _tbox((9.0, 9.8, 9.0), (10.4, 13.8, 10.4), R_GOLD_CRYSTAL, shade=False),
        ],
        "display": _RELIC_DISPLAY,
    }

    models["hive_heart"] = {
        "textures": _atlas_textures("atlas_relic_hive_heart", "mycelialmind:item/hive_heart"),
        "elements": [
            _tbox((7.2, 0.8, 7.1), (8.8, 2.5, 8.9), H_DARK),
            _tbox((6.0, 2.5, 6.5), (10.0, 5.0, 9.5), H_HEART, shade=False),
            _tbox((5.0, 5.0, 6.5), (11.0, 10.0, 9.5), H_HEART, shade=False),
            _tbox((4.0, 10.0, 6.5), (7.0, 13.5, 9.5), H_ROSE, shade=False),
            _tbox((9.0, 10.0, 6.5), (12.0, 13.5, 9.5), H_ROSE, shade=False),
            _tbox((7.0, 11.0, 6.5), (9.0, 13.5, 9.5), H_VESSEL),
            _tbox((4.8, 13.5, 7.0), (6.2, 15.5, 9.0), H_GOLD),
            _tbox((9.8, 13.5, 7.0), (11.2, 15.5, 9.0), H_AMBER),
            _tbox((7.0, 10.0, 5.8), (9.0, 12.5, 6.5), H_DARK),
            _tbox((6.0, 5.5, 5.8), (6.8, 9.5, 6.5), H_VEIN),
        ],
        "display": _individual_relic_display(15, 0.78),
    }

    # 2) neural_echo_core: perpendicular dual-ring gyroscope around a cyan echo sphere
    models["neural_echo_core"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/neural_echo_core"),
        "elements": [
            _tbox((6.0, 6.0, 6.0), (10.0, 10.0, 10.0), R_CYAN, shade=False),
            _tbox((4.2, 7.4, 7.4), (6.0, 8.6, 8.6), R_PLAT),
            _tbox((10.0, 7.4, 7.4), (11.8, 8.6, 8.6), R_PLAT),
            _tbox((7.4, 4.4, 7.4), (8.6, 6.0, 8.6), R_BRASS),
            _tbox((7.4, 10.0, 7.4), (8.6, 11.6, 8.6), R_BRASS),
            # Horizontal equatorial platinum ring
            _tbox((3.2, 7.2, 4.2), (4.2, 8.8, 11.8), R_PLAT),
            _tbox((11.8, 7.2, 4.2), (12.8, 8.8, 11.8), R_PLAT),
            _tbox((3.2, 7.2, 3.2), (12.8, 8.8, 4.2), R_PLAT),
            _tbox((3.2, 7.2, 11.8), (12.8, 8.8, 12.8), R_PLAT),
            # Vertical meridian brass ring outside equatorial Z-bounds + polar plates
            _tbox((7.2, 4.4, 2.2), (8.8, 11.6, 3.2), R_BRASS),
            _tbox((7.2, 4.4, 12.8), (8.8, 11.6, 13.8), R_BRASS),
            _tbox((7.2, 3.2, 2.2), (8.8, 4.4, 13.8), _faces(R_BRASS, down=R_PLAT)),
            _tbox((7.2, 11.6, 2.2), (8.8, 12.8, 13.8), _faces(R_BRASS, up=R_PLAT)),
            _tbox((7.5, 12.8, 7.5), (8.5, 14.8, 8.5), R_CYAN, shade=False),
        ],
        "display": _RELIC_DISPLAY,
    }

    # 3) overmind_essence: ivory crystal held inside a narrow, connected reliquary frame
    models["overmind_essence"] = {
        "textures": _atlas_textures("atlas_relic_overmind_essence", "mycelialmind:item/overmind_essence"),
        "elements": [
            _tbox((5.0, 0.8, 6.2), (11.0, 2.2, 10.2), E_OBSIDIAN),
            _tbox((7.25, 2.2, 7.2), (8.75, 5.4, 9.2), E_GOLD),
            _tbox((6.0, 5.4, 6.2), (10.0, 6.5, 10.2), E_BRASS),
            _tbox((6.8, 6.5, 6.8), (9.2, 9.5, 9.2), E_IVORY, shade=False),
            _tbox((7.2, 9.5, 7.2), (8.8, 12.0, 8.8), E_CRYSTAL, shade=False),
            _tbox((6.5, 12.0, 6.5), (9.5, 13.0, 9.5), E_RUNE),
            _tbox((7.4, 13.0, 7.4), (8.6, 15.2, 8.6), E_AMBER, shade=False),
            _tbox((4.5, 3.5, 7.0), (6.0, 10.5, 9.0), E_DARK),
            _tbox((10.0, 3.5, 7.0), (11.5, 10.5, 9.0), E_DARK),
            _tbox((6.0, 9.5, 7.2), (7.2, 10.5, 8.8), E_GOLD),
            _tbox((8.8, 9.5, 7.2), (10.0, 10.5, 8.8), E_GOLD),
        ],
        "display": _individual_relic_display(0, 0.74),
    }

    # 4) rift_catalyst: asymmetrical portal key with a toothed stem and inset tear
    models["rift_catalyst"] = {
        "textures": _atlas_textures("atlas_relic_rift_catalyst", "mycelialmind:item/rift_catalyst"),
        "elements": [
            _tbox((7.0, 0.8, 7.0), (9.0, 2.0, 9.0), K_OBSIDIAN),
            _tbox((7.4, 2.0, 7.2), (8.6, 5.5, 8.8), K_DARK),
            _tbox((8.6, 3.0, 7.0), (11.0, 4.2, 9.0), K_GOLD),
            _tbox((6.0, 5.5, 6.2), (10.0, 6.8, 9.8), K_BRASS),
            _tbox((4.2, 6.8, 7.0), (6.2, 7.8, 9.0), K_OBSIDIAN),
            _tbox((10.0, 6.8, 7.0), (12.0, 7.8, 9.0), K_OBSIDIAN),
            _tbox((4.2, 7.8, 7.0), (6.2, 12.0, 9.0), K_OBSIDIAN),
            _tbox((10.0, 7.8, 7.0), (12.0, 10.8, 9.0), K_INDIGO),
            _tbox((10.0, 10.8, 7.0), (12.0, 12.0, 9.0), K_VIOLET),
            _tbox((4.2, 12.0, 7.0), (12.0, 13.5, 9.0), K_RUNE),
            _tbox((7.2, 7.8, 8.9), (8.8, 12.0, 9.5), K_GLOW, shade=False),
            _tbox((4.8, 8.6, 6.2), (6.0, 11.0, 7.0), K_AMETHYST),
        ],
        "display": _individual_relic_display(-28, 0.74),
    }

    models["synaptic_graft"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/synaptic_graft"),
        "elements": [
            _tbox((5.4, 1.2, 5.4), (10.6, 2.8, 10.6), _faces(B_PLAT, up=B_BRASS_COIL)),
            _tbox((6.4, 2.8, 6.4), (9.6, 5.2, 9.6), B_OBS_COIL),
            _tbox((5.2, 5.2, 5.2), (10.8, 10.0, 10.8), _faces(B_PLAT, east=B_VENT, west=B_VENT)),
            _tbox((6.2, 6.2, 4.6), (9.8, 9.0, 5.2), B_AQUA, shade=False),
            _tbox((5.2, 10.0, 6.0), (10.8, 11.0, 10.0), B_BRASS_COIL),
            _tbox((5.2, 11.0, 7.3), (6.4, 14.8, 8.7), B_VENOM, rotation=_rot((5.2, 11.0, 8.0), "z", 22.5), shade=False),
            _tbox((9.6, 11.0, 7.3), (10.8, 14.8, 8.7), B_VENOM, rotation=_rot((10.8, 11.0, 8.0), "z", -22.5), shade=False),
            _tbox((7.3, 11.0, 5.2), (8.7, 14.4, 6.4), B_AQUA, shade=False),
            _tbox((7.3, 11.0, 9.6), (8.7, 14.4, 10.8), B_VENOM, shade=False),
        ],
        "display": _RELIC_DISPLAY,
    }

    # 2) schism_injector: heavy dual-chamber syringe with twin needles to induce faction schism
    models["schism_injector"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/schism_injector"),
        "elements": [
            _tbox((6.0, 0.5, 6.8), (10.0, 1.8, 9.2), _faces(B_OBS_COIL, up=B_INDIGO)),
            _tbox((7.1, 1.8, 7.1), (8.9, 4.4, 8.9), B_INDIGO),
            _tbox((4.6, 4.4, 6.0), (11.4, 5.6, 10.0), _faces(B_OBS_COIL, up=B_GOLD_RUNE)),
            _tbox((5.0, 5.6, 6.4), (7.2, 10.2, 9.6), B_EMBER, shade=False),
            _tbox((8.8, 5.6, 6.4), (11.0, 10.2, 9.6), B_EMBER, shade=False),
            _tbox((7.2, 6.6, 7.0), (8.8, 9.2, 9.0), B_BRASS_COIL),
            _tbox((4.6, 10.2, 6.0), (11.4, 11.4, 10.0), B_GOLD_RUNE),
            _tbox((5.4, 11.4, 7.2), (6.8, 12.8, 8.8), B_VENT),
            _tbox((5.8, 12.8, 7.6), (6.4, 15.8, 8.4), B_EMBER, shade=False),
            _tbox((9.2, 11.4, 7.2), (10.6, 12.8, 8.8), B_VENT),
            _tbox((9.6, 12.8, 7.6), (10.2, 15.8, 8.4), B_EMBER, shade=False),
        ],
        "display": _TOOL_INJECTOR_DISPLAY,
    }

    # 3) false_engram_injector: slender psionic lancet with 3 stepped resonator coils & emitter tip
    models["false_engram_injector"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/false_engram_injector"),
        "elements": [
            _tbox((6.4, 0.5, 6.4), (9.6, 1.8, 9.6), _faces(B_GOLD_RUNE, up=B_INDIGO)),
            _tbox((7.3, 1.8, 7.3), (8.7, 5.0, 8.7), B_INDIGO),
            _tbox((6.4, 5.0, 6.4), (9.6, 10.2, 9.6), B_AMETHYST, shade=False),
            _tbox((4.8, 5.4, 7.2), (6.4, 6.4, 8.8), B_GOLD_RUNE),
            _tbox((9.6, 5.4, 7.2), (11.2, 6.4, 8.8), B_GOLD_RUNE),
            _tbox((4.8, 7.1, 7.2), (6.4, 8.1, 8.8), B_INDIGO),
            _tbox((9.6, 7.1, 7.2), (11.2, 8.1, 8.8), B_INDIGO),
            _tbox((4.8, 8.8, 7.2), (6.4, 9.8, 8.8), B_GOLD_RUNE),
            _tbox((9.6, 8.8, 7.2), (11.2, 9.8, 8.8), B_GOLD_RUNE),
            _tbox((6.8, 10.2, 6.8), (9.2, 11.6, 9.2), B_INDIGO),
            _tbox((7.6, 11.6, 7.6), (8.4, 15.0, 8.4), B_PLAT),
            _tbox((7.2, 15.0, 7.2), (8.8, 16.0, 8.8), B_AMETHYST, shade=False),
        ],
        "display": _TOOL_INJECTOR_DISPLAY,
    }

    models["truce_pheromone"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/truce_pheromone"),
        "elements": [
            _tbox((4.7, 1.2, 4.7), (11.3, 2.4, 11.3), _faces(B_PLAT, down=B_OBS_COIL)),
            _tbox((5.2, 2.4, 5.2), (10.8, 4.4, 10.8), B_VENOM, shade=False),
            _tbox((4.7, 4.4, 4.7), (11.3, 5.8, 11.3), _faces(B_GOLD_RUNE, north=B_GLASS_CYAN, south=B_GLASS_CYAN)),
            _tbox((5.2, 5.8, 5.2), (10.8, 8.4, 10.8), B_VENOM, shade=False),
            _tbox((4.1, 2.4, 7.2), (4.7, 8.4, 8.8), B_PLAT),
            _tbox((11.3, 2.4, 7.2), (11.9, 8.4, 8.8), B_PLAT),
            _tbox((6.4, 8.4, 6.4), (9.6, 10.8, 9.6), B_PLAT),
            _tbox((5.6, 10.8, 7.0), (10.4, 12.8, 9.0), B_BRASS_COIL),
            _tbox((10.4, 11.2, 7.3), (12.8, 12.6, 8.7), B_VENT),
            _tbox((4.2, 10.2, 7.4), (5.6, 12.0, 8.6), B_OBS_COIL),
        ],
        "display": _TOOL_INJECTOR_DISPLAY,
    }

    models["quorum_seal"] = {
        "textures": _atlas_textures("atlas_relic_quorum_seal", "mycelialmind:item/quorum_seal"),
        "elements": [
            _tbox((5.5, 5.5, 6.5), (10.5, 10.5, 9.5), Q_JADE),
            _tbox((6.5, 10.5, 6.5), (9.5, 13.5, 9.5), Q_EMERALD),
            _tbox((2.5, 6.5, 6.5), (5.5, 9.5, 9.5), Q_DARK),
            _tbox((10.5, 6.5, 6.5), (13.5, 9.5, 9.5), Q_DARK),
            _tbox((6.5, 2.5, 6.5), (9.5, 5.5, 9.5), Q_EMERALD),
            _tbox((5.5, 7.0, 5.5), (7.0, 9.0, 6.5), Q_BRASS),
            _tbox((9.0, 7.0, 5.5), (10.5, 9.0, 6.5), Q_BRASS),
            _tbox((7.0, 9.0, 5.5), (9.0, 10.5, 6.5), Q_GOLD),
            _tbox((7.0, 5.5, 5.5), (9.0, 7.0, 6.5), Q_GOLD),
            _tbox((7.0, 7.0, 5.5), (9.0, 9.0, 6.5), Q_GEM, shade=False),
            _tbox((7.2, 13.5, 7.2), (8.8, 15.0, 8.8), Q_HIGHLIGHT, shade=False),
        ],
        "display": _individual_relic_display(38, 0.80),
    }

    models["volatile_engram"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/volatile_engram"),
        "elements": [
            _tbox((5.6, 5.6, 5.6), (10.4, 10.4, 10.4), R_CYAN, shade=False),
            _tbox((6.4, 4.0, 6.4), (9.6, 5.6, 9.6), _faces(R_OBS_RUNE, north=R_CYAN, south=R_CYAN)),
            _tbox((7.3, 2.0, 7.3), (8.7, 4.0, 8.7), R_GOLD_CRYSTAL, shade=False),
            _tbox((6.4, 10.4, 6.4), (9.6, 12.0, 9.6), _faces(R_OBS_RUNE, north=R_CYAN, south=R_CYAN)),
            _tbox((7.3, 12.0, 7.3), (8.7, 14.0, 8.7), R_GOLD_CRYSTAL, shade=False),
            _tbox((4.2, 6.4, 6.8), (5.6, 9.6, 9.2), R_AMETHYST, shade=False),
            _tbox((3.4, 7.2, 7.4), (4.2, 8.8, 8.6), R_GOLD_RUNE),
            _tbox((10.4, 6.4, 6.8), (11.8, 9.6, 9.2), R_AMETHYST, shade=False),
            _tbox((11.8, 7.2, 7.4), (12.6, 8.8, 8.6), R_GOLD_RUNE),
            _tbox((6.8, 6.4, 4.2), (9.2, 9.6, 5.6), R_GOLD_CRYSTAL, shade=False),
            _tbox((7.4, 7.2, 3.4), (8.6, 8.8, 4.2), R_OBS_RUNE),
            _tbox((6.8, 6.4, 10.4), (9.2, 9.6, 11.8), R_GOLD_CRYSTAL, shade=False),
            _tbox((7.4, 7.2, 11.8), (8.6, 8.8, 12.6), R_OBS_RUNE),
        ],
        "display": _RELIC_DISPLAY,
    }

    # === 3 Sculpted 3D Biological Materials (35 total 3D items) ===
    models["mycelial_biomass"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/mycelial_biomass"),
        "elements": [
            _tbox((4.8, 1.8, 4.8), (11.2, 3.6, 11.2), _faces(R_INDIGO, up=R_VIOLET_VEIN)),
            _tbox((3.4, 2.0, 6.2), (4.8, 3.4, 9.8), R_VIOLET_VEIN),
            _tbox((4.8, 3.6, 4.8), (9.2, 9.0, 9.6), _faces(R_VIOLET_VEIN, up=R_CHARTREUSE)),
            _tbox((9.2, 3.6, 6.0), (12.4, 7.6, 10.4), R_AMETHYST, shade=False),
            _tbox((5.6, 3.6, 9.6), (9.2, 7.0, 12.2), R_VIOLET_VEIN),
            _tbox((5.6, 9.0, 5.8), (8.0, 10.8, 8.2), R_CHARTREUSE, shade=False),
            _tbox((10.0, 7.6, 7.2), (11.6, 9.2, 9.0), R_CHARTREUSE, shade=False),
            _tbox((2.8, 3.4, 6.8), (4.4, 5.4, 8.8), R_CHARTREUSE, shade=False),
        ],
        "display": _MATERIAL_COMPACT_DISPLAY,
    }

    models["chitin_plate"] = {
        "textures": _atlas_textures("atlas_items_armor_relics", "mycelialmind:item/chitin_plate"),
        "elements": [
            _tbox((3.0, 2.2, 7.0), (12.5, 5.0, 9.0), _faces(R_OBS_SCALE, north=R_BONE_SCALE, south=R_INDIGO)),
            _tbox((3.8, 5.0, 6.7), (11.8, 8.2, 9.3), _faces(R_OBS_SCALE, north=R_VIOLET_VEIN, south=R_VIOLET_VEIN)),
            _tbox((4.8, 8.2, 7.0), (10.8, 11.0, 9.0), _faces(R_OBS_SCALE, up=R_BONE_SCALE)),
            _tbox((7.0, 3.0, 6.0), (9.0, 10.8, 6.7), R_BONE_SCALE),
            _tbox((2.2, 2.2, 7.5), (3.0, 4.2, 8.5), R_BONE_SCALE),
            _tbox((12.5, 2.2, 7.5), (13.4, 3.5, 8.5), R_BONE_SCALE),
            _tbox((10.8, 8.2, 7.3), (11.6, 9.5, 8.7), R_BONE_SCALE),
        ],
        "display": _MATERIAL_COMPACT_DISPLAY,
    }

    models["latent_spore"] = {
        "textures": _atlas_textures("atlas_items_biotech", "mycelialmind:item/latent_spore"),
        "elements": [
            _tbox((4.6, 1.4, 4.6), (11.4, 3.6, 11.4), _faces(B_BONE, up=B_VIOLET)),
            _tbox((5.0, 3.6, 5.0), (11.0, 9.6, 11.0), B_AMETHYST, shade=False),
            _tbox((6.2, 9.6, 6.2), (9.8, 11.8, 9.8), B_CHARTREUSE, shade=False),
            _tbox((7.3, 11.8, 7.3), (8.7, 13.6, 8.7), B_AMETHYST, shade=False),
            _tbox((3.4, 3.6, 7.4), (4.6, 10.0, 8.6), B_CHARTREUSE, rotation=_rot((4.6, 3.6, 8.0), "z", 22.5), shade=False),
            _tbox((11.4, 3.6, 7.4), (12.6, 10.0, 8.6), B_CHARTREUSE, rotation=_rot((11.4, 3.6, 8.0), "z", -22.5), shade=False),
            _tbox((7.4, 3.6, 11.4), (8.6, 10.0, 12.6), B_AMETHYST, rotation=_rot((8.0, 3.6, 11.4), "x", 22.5), shade=False),
        ],
        "display": _MATERIAL_COMPACT_DISPLAY,
    }

    return models


def emit_block_and_item_3d_models(check_only: bool = False) -> Tuple[int, int]:
    block_models = build_3d_block_models()
    item_models = build_3d_item_models()

    if not check_only:
        os.makedirs(BLOCK_MODEL_DIR, exist_ok=True)
        os.makedirs(ITEM_MODEL_DIR, exist_ok=True)
        for name, payload in block_models.items():
            out_path = os.path.join(BLOCK_MODEL_DIR, f"{name}.json")
            with open(out_path, "w", encoding="utf-8") as f:
                json.dump(payload, f, indent=2)
        for name, payload in item_models.items():
            out_path = os.path.join(ITEM_MODEL_DIR, f"{name}.json")
            with open(out_path, "w", encoding="utf-8") as f:
                json.dump(payload, f, indent=2)

    return len(block_models), len(item_models)
