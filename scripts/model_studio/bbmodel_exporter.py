"""Blockbench (.bbmodel) and Bedrock/AzureLib/GeckoLib (.geo.json) exporters for Model Studio."""

from __future__ import annotations

import base64
import json
import math
import struct
import uuid
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

from .uv_packer import ModelDef, PartNode

_REPO_ROOT = Path(__file__).resolve().parents[2]
_ASSETS_DIR = _REPO_ROOT / "src" / "main" / "resources" / "assets" / "mycelialmind"
_ENTITY_TEX_DIR = _ASSETS_DIR / "textures" / "entity"
_TEXTURES_ROOT = _ASSETS_DIR / "textures"
_MODELS_ROOT = _ASSETS_DIR / "models"

RICH_ANIM_MODELS = frozenset({
    "spore_behemoth",
    "hive_core",
    "apex_matriarch",
    "goliath_carrier",
    "colony_warden",
})

BOSS_PHASE_MODELS = frozenset({
    "spore_behemoth",
    "hive_core",
    "apex_matriarch",
})


def _box_uv_faces(u: int, v: int, w: int, h: int, d: int, mirror: bool = False) -> Dict[str, Any]:
    raw: Dict[str, Tuple[int, int, int, int]] = {
        "east": (u, v + d, d, h),
        "west": (u + d + w, v + d, d, h),
        "up": (u + d + w, v + d, -w, -d),
        "down": (u + d + 2 * w, v, -w, d),
        "south": (u + 2 * d + w, v + d, w, h),
        "north": (u + d, v + d, w, h),
    }
    if mirror:
        flipped = {f: (fu + fw, fv, -fw, fh) for f, (fu, fv, fw, fh) in raw.items()}
        flipped["east"], flipped["west"] = flipped["west"], flipped["east"]
        raw = flipped
    return {
        face: {"uv": [fu, fv, fu + fw, fv + fh], "texture": 0}
        for face, (fu, fv, fw, fh) in raw.items()
    }


def _rad_to_deg(rad: float) -> float:
    return round(math.degrees(rad), 3)


def _part_uuid(model_id: str, name: str) -> str:
    return str(uuid.uuid5(uuid.NAMESPACE_DNS, f"mycelialmind.{model_id}.{name}"))


def _kf(model_id: str, clip: str, part: str, idx: int, channel: str, time: float, x: float, y: float, z: float, interp: str = "smooth") -> Dict[str, Any]:
    return {
        "channel": channel,
        "data_points": [{"x": str(round(x, 3)), "y": str(round(y, 3)), "z": str(round(z, 3))}],
        "time": round(time, 3),
        "interpolation": interp,
        "uuid": _part_uuid(model_id, f"{clip}.{part}.{channel}.{idx}"),
    }


def _clip_animators(model_id: str, clip: str, parts: Tuple[PartNode, ...]) -> Dict[str, Any]:
    animators: Dict[str, Any] = {}

    def walk(nodes: Tuple[PartNode, ...]) -> None:
        for p in nodes:
            uid = _part_uuid(model_id, p.name)
            role = p.anim_role or ""
            kfs: List[Dict[str, Any]] = []

            if clip == "idle":
                if role in ("breath_chest", "sac_pulse", "float_bob", "tendril_sway", "orbit_orb"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 1.0, 4, 0, 2),
                        _kf(model_id, clip, p.name, 2, "rotation", 2.0, 0, 0, 0),
                    ]
                    if role == "float_bob" and model_id in RICH_ANIM_MODELS:
                        kfs.extend([
                            _kf(model_id, clip, p.name, 0, "position", 0.0, 0, 0, 0),
                            _kf(model_id, clip, p.name, 1, "position", 1.0, 0, 2.0, 0),
                            _kf(model_id, clip, p.name, 2, "position", 2.0, 0, 0, 0),
                        ])
                elif model_id in RICH_ANIM_MODELS:
                    if role == "head":
                        kfs = [
                            _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                            _kf(model_id, clip, p.name, 1, "rotation", 0.8, 2.5, 4.0, 0),
                            _kf(model_id, clip, p.name, 2, "rotation", 1.6, -1.5, -3.5, 0),
                            _kf(model_id, clip, p.name, 3, "rotation", 2.0, 0, 0, 0),
                        ]
                    elif role in ("mantle_wing_r", "petal_flare"):
                        kfs = [
                            _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                            _kf(model_id, clip, p.name, 1, "rotation", 1.0, 3, 2, 4),
                            _kf(model_id, clip, p.name, 2, "rotation", 2.0, 0, 0, 0),
                        ]
                    elif role == "mantle_wing_l":
                        kfs = [
                            _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                            _kf(model_id, clip, p.name, 1, "rotation", 1.0, 3, -2, -4),
                            _kf(model_id, clip, p.name, 2, "rotation", 2.0, 0, 0, 0),
                        ]
                    elif role == "tail_chain":
                        kfs = [
                            _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                            _kf(model_id, clip, p.name, 1, "rotation", 0.65, 5, 4, 0),
                            _kf(model_id, clip, p.name, 2, "rotation", 1.35, -5, -4, 0),
                            _kf(model_id, clip, p.name, 3, "rotation", 2.0, 0, 0, 0),
                        ]
                    elif role == "boss_organ_vent":
                        kfs = [
                            _kf(model_id, clip, p.name, 0, "scale", 0.0, 1.0, 1.0, 1.0),
                            _kf(model_id, clip, p.name, 1, "scale", 1.0, 1.05, 1.03, 1.05),
                            _kf(model_id, clip, p.name, 2, "scale", 2.0, 1.0, 1.0, 1.0),
                        ]
                    elif role == "boss_organ_spire":
                        kfs = [
                            _kf(model_id, clip, p.name, 0, "position", 0.0, 0, 0, 0),
                            _kf(model_id, clip, p.name, 1, "position", 1.0, 0, 0.7, 0),
                            _kf(model_id, clip, p.name, 2, "position", 2.0, 0, 0, 0),
                        ]
                    elif role in ("boss_organ_wing_r", "boss_organ_wing_l"):
                        sign = 1 if role == "boss_organ_wing_r" else -1
                        kfs = [
                            _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                            _kf(model_id, clip, p.name, 1, "rotation", 1.0, 0, 0, 8 * sign),
                            _kf(model_id, clip, p.name, 2, "rotation", 2.0, 0, 0, 0),
                        ]
                    elif role == "elite_organ_crest":
                        kfs = [
                            _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                            _kf(model_id, clip, p.name, 1, "rotation", 1.0, 2.5, 0, 0),
                            _kf(model_id, clip, p.name, 2, "rotation", 2.0, 0, 0, 0),
                        ]
                    elif role == "elite_organ_resonance":
                        kfs = [
                            _kf(model_id, clip, p.name, 0, "scale", 0.0, 1.0, 1.0, 1.0),
                            _kf(model_id, clip, p.name, 1, "scale", 1.0, 1.04, 1.04, 1.04),
                            _kf(model_id, clip, p.name, 2, "scale", 2.0, 1.0, 1.0, 1.0),
                        ]

            elif clip == "walk":
                if role in ("biped_leg_r", "quad_leg_a", "arachnid_coxa_r"):
                    amp = 8 if "leg" in role else 8
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, amp, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.5, 0, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.75, -amp, 0, 0),
                        _kf(model_id, clip, p.name, 4, "rotation", 1.0, 0, 0, 0),
                    ]
                    if role == "biped_leg_r":
                        kfs.extend([
                            _kf(model_id, clip, p.name, 0, "position", 0.0, 0, 0, 0),
                            _kf(model_id, clip, p.name, 1, "position", 0.25, 0, 1.0, 0),
                            _kf(model_id, clip, p.name, 2, "position", 0.5, 0, 0, 0),
                            _kf(model_id, clip, p.name, 3, "position", 0.75, 0, 1.0, 0),
                            _kf(model_id, clip, p.name, 4, "position", 1.0, 0, 0, 0),
                        ])
                elif role in ("biped_leg_l", "quad_leg_b", "arachnid_coxa_l"):
                    amp = 8 if "leg" in role else 8
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, -amp, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.5, 0, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.75, amp, 0, 0),
                        _kf(model_id, clip, p.name, 4, "rotation", 1.0, 0, 0, 0),
                    ]
                    if role == "biped_leg_l":
                        kfs.extend([
                            _kf(model_id, clip, p.name, 0, "position", 0.0, 0, 0, 0),
                            _kf(model_id, clip, p.name, 1, "position", 0.25, 0, 1.0, 0),
                            _kf(model_id, clip, p.name, 2, "position", 0.5, 0, 0, 0),
                            _kf(model_id, clip, p.name, 3, "position", 0.75, 0, 1.0, 0),
                            _kf(model_id, clip, p.name, 4, "position", 1.0, 0, 0, 0),
                        ])
                elif role == "arachnid_tibia":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, 10, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.5, 0, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.75, -6, 0, 0),
                        _kf(model_id, clip, p.name, 4, "rotation", 1.0, 0, 0, 0),
                    ]
                elif role in ("biped_arm_l", "combat_arm_l"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, 18, 0, -3),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.5, 0, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.75, -18, 0, -3),
                        _kf(model_id, clip, p.name, 4, "rotation", 1.0, 0, 0, 0),
                    ]
                elif role in ("combat_arm_r", "smash_arm"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, -18, 0, 3),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.5, 0, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.75, 18, 0, 3),
                        _kf(model_id, clip, p.name, 4, "rotation", 1.0, 0, 0, 0),
                    ]
                elif role in ("breath_chest", "float_bob", "sac_pulse"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "position", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "position", 0.25, 0, 1.0, 0),
                        _kf(model_id, clip, p.name, 2, "position", 0.5, 0, 0, 0),
                        _kf(model_id, clip, p.name, 3, "position", 0.75, 0, 1.0, 0),
                        _kf(model_id, clip, p.name, 4, "position", 1.0, 0, 0, 0),
                    ]
                elif role in ("tendril_sway", "tail_chain"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, 10, 4, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.5, 0, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.75, 8, -4, 0),
                        _kf(model_id, clip, p.name, 4, "rotation", 1.0, 0, 0, 0),
                    ]
                elif role == "head":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, -3, 2, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.5, 0, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.75, -3, -2, 0),
                        _kf(model_id, clip, p.name, 4, "rotation", 1.0, 0, 0, 0),
                    ]

            elif clip == "attack":
                if role in ("smash_arm", "combat_arm_r", "mantis_arm_r"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, -55, -10, 8),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.45, 42, 8, -4),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role in ("combat_arm_l", "mantis_arm_l", "biped_arm_l"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, -42, 10, -8),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.48, 30, -6, 4),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role == "forearm":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, -22, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.45, 0, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role == "piston_pump":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "scale", 0.0, 1.0, 1.0, 1.0),
                        _kf(model_id, clip, p.name, 1, "scale", 0.25, 1.12, 0.92, 1.0),
                        _kf(model_id, clip, p.name, 2, "scale", 0.45, 0.96, 1.16, 1.0),
                        _kf(model_id, clip, p.name, 3, "scale", 0.9, 1.0, 1.0, 1.0),
                    ]
                elif role == "jaw":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, 26, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.45, -6, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role == "mandible_r":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, 0, -24, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.45, 0, 18, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role == "mandible_l":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, 0, 24, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.45, 0, -18, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role in ("petal_flare", "shield_plate"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.28, -22, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.5, 18, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role == "head":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, -10, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.45, 14, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role in ("breath_chest", "sac_pulse", "float_bob"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, -4, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.45, 4, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role == "tail_chain":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, 22, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.5, -28, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role == "boss_organ_vent":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "scale", 0.0, 1.0, 1.0, 1.0),
                        _kf(model_id, clip, p.name, 1, "scale", 0.25, 1.14, 1.08, 1.14),
                        _kf(model_id, clip, p.name, 2, "scale", 0.45, 1.08, 1.18, 1.08),
                        _kf(model_id, clip, p.name, 3, "scale", 0.9, 1.0, 1.0, 1.0),
                    ]
                elif role == "boss_organ_spire":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "position", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "position", 0.25, 0, 1.6, 0),
                        _kf(model_id, clip, p.name, 2, "position", 0.45, 0, 2.0, 0),
                        _kf(model_id, clip, p.name, 3, "position", 0.9, 0, 0, 0),
                    ]
                elif role in ("boss_organ_wing_r", "boss_organ_wing_l"):
                    sign = -1 if role == "boss_organ_wing_r" else 1
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, 0, 0, 20 * sign),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.45, 0, -10 * sign, 30 * sign),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role == "elite_organ_crest":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.25, -8, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.45, -14, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 0.9, 0, 0, 0),
                    ]
                elif role == "elite_organ_resonance":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "scale", 0.0, 1.0, 1.0, 1.0),
                        _kf(model_id, clip, p.name, 1, "scale", 0.25, 1.12, 1.12, 1.12),
                        _kf(model_id, clip, p.name, 2, "scale", 0.45, 1.08, 1.08, 1.08),
                        _kf(model_id, clip, p.name, 3, "scale", 0.9, 1.0, 1.0, 1.0),
                    ]

            elif clip == "phase_shift":
                if role in ("petal_flare", "shield_plate"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.5, -34, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 1.1, 14, 0, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 1.6, 0, 0, 0),
                    ]
                elif role == "mantle_wing_r":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.55, 10, 26, 16),
                        _kf(model_id, clip, p.name, 2, "rotation", 1.6, 0, 0, 0),
                    ]
                elif role == "mantle_wing_l":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.55, 10, -26, -16),
                        _kf(model_id, clip, p.name, 2, "rotation", 1.6, 0, 0, 0),
                    ]
                elif role in ("float_bob", "breath_chest", "sac_pulse"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "position", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "position", 0.55, 0, 4.0, 0),
                        _kf(model_id, clip, p.name, 2, "position", 1.1, 0, 1.5, 0),
                        _kf(model_id, clip, p.name, 3, "position", 1.6, 0, 0, 0),
                    ]
                    kfs.extend([
                        _kf(model_id, clip, p.name, 0, "scale", 0.0, 1.0, 1.0, 1.0),
                        _kf(model_id, clip, p.name, 1, "scale", 0.6, 1.12, 1.12, 1.12),
                        _kf(model_id, clip, p.name, 2, "scale", 1.6, 1.0, 1.0, 1.0),
                    ])
                elif role in ("tendril_sway", "tail_chain"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.5, 22, 12, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 1.1, -18, -10, 0),
                        _kf(model_id, clip, p.name, 3, "rotation", 1.6, 0, 0, 0),
                    ]
                elif p.phase_min is not None:
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "scale", 0.0, 0.85, 0.85, 0.85),
                        _kf(model_id, clip, p.name, 1, "scale", 0.6, 1.12, 1.12, 1.12),
                        _kf(model_id, clip, p.name, 2, "scale", 1.6, 1.0, 1.0, 1.0),
                    ]

            elif clip == "rally":
                if role in ("combat_arm_r", "combat_arm_l"):
                    z_dir = 16 if role.endswith("_r") else -16
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.4, -38, 0, z_dir),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.9, -32, 0, z_dir),
                        _kf(model_id, clip, p.name, 3, "rotation", 1.4, 0, 0, 0),
                    ]
                elif role == "head":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.4, -14, 0, 0),
                        _kf(model_id, clip, p.name, 2, "rotation", 1.4, 0, 0, 0),
                    ]
                elif role in ("sac_pulse", "breath_chest"):
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "scale", 0.0, 1.0, 1.0, 1.0),
                        _kf(model_id, clip, p.name, 1, "scale", 0.45, 1.08, 1.12, 1.08),
                        _kf(model_id, clip, p.name, 2, "scale", 1.4, 1.0, 1.0, 1.0),
                    ]
                elif role == "tendril_sway":
                    kfs = [
                        _kf(model_id, clip, p.name, 0, "rotation", 0.0, 0, 0, 0),
                        _kf(model_id, clip, p.name, 1, "rotation", 0.35, 14, 6, 8),
                        _kf(model_id, clip, p.name, 2, "rotation", 0.85, -10, -6, -6),
                        _kf(model_id, clip, p.name, 3, "rotation", 1.4, 0, 0, 0),
                    ]

            if kfs:
                animators[uid] = {
                    "name": p.name,
                    "type": "bone",
                    "keyframes": kfs,
                }
            walk(p.children)

    walk(parts)
    return animators


def _build_animations(model: ModelDef) -> List[Dict[str, Any]]:
    specs: List[Tuple[str, str, float]] = [("idle", "loop", 2.0)]
    if model.registry_id in RICH_ANIM_MODELS:
        specs.extend([
            ("walk", "loop", 1.0),
            ("attack", "once", 0.9),
        ])
        if model.registry_id in BOSS_PHASE_MODELS:
            specs.append(("phase_shift", "once", 1.6))
        else:
            specs.append(("rally", "once", 1.4))

    animations: List[Dict[str, Any]] = []
    for clip_name, loop_mode, length in specs:
        animators = _clip_animators(model.registry_id, clip_name, model.parts)
        if not animators and clip_name == "idle" and model.parts:
            fallback = model.parts[0]
            animators[_part_uuid(model.registry_id, fallback.name)] = {
                "name": fallback.name,
                "type": "bone",
                "keyframes": [
                    _kf(model.registry_id, "idle", fallback.name, 0, "rotation", 0.0, 0, 0, 0),
                    _kf(model.registry_id, "idle", fallback.name, 1, "rotation", 1.0, 1.5, 0, 0),
                    _kf(model.registry_id, "idle", fallback.name, 2, "rotation", 2.0, 0, 0, 0),
                ],
            }
        if not animators:
            continue
        animations.append({
            "uuid": _part_uuid(model.registry_id, f"anim.{clip_name}"),
            "name": clip_name,
            "loop": loop_mode,
            "length": length,
            "snapping": 24,
            "animators": animators,
        })
    return animations


def export_bbmodel_dict(model: ModelDef) -> Dict[str, Any]:
    """Convert a ModelDef into a valid Blockbench .bbmodel JSON structure."""
    tex_w, tex_h = model.tex_size
    elements: List[Dict[str, Any]] = []
    outliner: List[Dict[str, Any]] = []

    def walk(parts: Tuple[PartNode, ...], parent_pivot: Tuple[float, float, float]) -> List[Dict[str, Any]]:
        nodes: List[Dict[str, Any]] = []
        for p in parts:
            abs_pivot = (
                -(parent_pivot[0] + p.pivot[0]),
                24.0 - (parent_pivot[1] + p.pivot[1]),
                parent_pivot[2] + p.pivot[2],
            )
            children_entries: List[Any] = []
            for c in p.cubes:
                elem_id = _part_uuid(model.registry_id, f"{p.name}.{c.name}")
                ox, oy, oz = c.origin
                w, h, d = c.size
                u, v = c.uv
                x0 = abs_pivot[0] - ox - w
                y0 = abs_pivot[1] - oy - h
                z0 = abs_pivot[2] + oz
                elements.append({
                    "name": c.name,
                    "box_uv": True,
                    "rescale": False,
                    "locked": False,
                    "from": [round(x0, 3), round(y0, 3), round(z0, 3)],
                    "to": [round(x0 + w, 3), round(y0 + h, 3), round(z0 + d, 3)],
                    "inflate": c.inflation,
                    "mirror_uv": bool(c.mirror),
                    "uv_offset": [int(u), int(v)],
                    "faces": _box_uv_faces(int(u), int(v), int(w), int(h), int(d), mirror=bool(c.mirror)),
                    "origin": [round(abs_pivot[0], 3), round(abs_pivot[1], 3), round(abs_pivot[2], 3)],
                    "uuid": elem_id,
                })
                children_entries.append(elem_id)

            sub_groups = walk(
                p.children,
                (parent_pivot[0] + p.pivot[0], parent_pivot[1] + p.pivot[1], parent_pivot[2] + p.pivot[2]),
            )
            children_entries.extend(sub_groups)
            nodes.append({
                "name": p.name,
                "origin": [round(abs_pivot[0], 3), round(abs_pivot[1], 3), round(abs_pivot[2], 3)],
                "rotation": [_rad_to_deg(-p.rotation[0]), _rad_to_deg(-p.rotation[1]), _rad_to_deg(p.rotation[2])],
                "uuid": _part_uuid(model.registry_id, p.name),
                "export": True,
                "isOpen": p.rank_min is None and p.phase_min is None,
                "visibility": p.rank_min is None and p.phase_min is None,
                "children": children_entries,
            })
        return nodes

    outliner = walk(model.parts, (0.0, 0.0, 0.0))

    tex_entry: Dict[str, Any] = {
        "name": f"{model.registry_id}.png",
        "folder": "entity",
        "namespace": "mycelialmind",
        "id": "0",
        "uuid": _part_uuid(model.registry_id, f"texture.{model.registry_id}"),
        "particle": True,
        "visible": True,
        "width": int(tex_w),
        "height": int(tex_h),
        "uv_width": int(tex_w),
        "uv_height": int(tex_h),
        "relative_path": f"../../../../src/main/resources/assets/mycelialmind/textures/entity/{model.registry_id}.png",
    }
    tex_path = _ENTITY_TEX_DIR / f"{model.registry_id}.png"
    if tex_path.exists():
        tex_entry["source"] = "data:image/png;base64," + base64.b64encode(tex_path.read_bytes()).decode("ascii")
        tex_entry["internal"] = True
        tex_entry["saved"] = False

    return {
        "meta": {
            "format_version": "4.10",
            "model_format": "modded_entity",
            "box_uv": True,
        },
        "name": model.registry_id,
        "model_identifier": f"mycelialmind:{model.registry_id}",
        "resolution": {"width": int(tex_w), "height": int(tex_h)},
        "elements": elements,
        "outliner": outliner,
        "textures": [tex_entry],
        "animations": _build_animations(model),
    }


def export_bedrock_geo_dict(model: ModelDef) -> Dict[str, Any]:
    """Convert a ModelDef into a Bedrock/AzureLib/GeckoLib .geo.json structure."""
    tex_w, tex_h = model.tex_size
    bones: List[Dict[str, Any]] = []

    def walk(parts: Tuple[PartNode, ...], parent_name: str | None, parent_pivot: Tuple[float, float, float]) -> None:
        for p in parts:
            abs_pivot = (
                parent_pivot[0] + p.pivot[0],
                24.0 - (parent_pivot[1] + p.pivot[1]),
                parent_pivot[2] + p.pivot[2],
            )
            cubes: List[Dict[str, Any]] = []
            for c in p.cubes:
                ox, oy, oz = c.origin
                w, h, d = c.size
                u, v = c.uv
                cubes.append({
                    "origin": [round(abs_pivot[0] + ox, 3), round(abs_pivot[1] - oy - h, 3), round(abs_pivot[2] + oz, 3)],
                    "size": [int(w), int(h), int(d)],
                    "uv": [int(u), int(v)],
                    "inflate": c.inflation,
                    "mirror": bool(c.mirror),
                })
            bone: Dict[str, Any] = {
                "name": p.name,
                "pivot": [round(abs_pivot[0], 3), round(abs_pivot[1], 3), round(abs_pivot[2], 3)],
                "rotation": [_rad_to_deg(p.rotation[0]), _rad_to_deg(p.rotation[1]), _rad_to_deg(-p.rotation[2])],
                "cubes": cubes,
            }
            if parent_name is not None:
                bone["parent"] = parent_name
            bones.append(bone)
            walk(p.children, p.name, (parent_pivot[0] + p.pivot[0], parent_pivot[1] + p.pivot[1], parent_pivot[2] + p.pivot[2]))

    walk(model.parts, None, (0.0, 0.0, 0.0))
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": f"geometry.mycelialmind.{model.registry_id}",
                    "texture_width": int(tex_w),
                    "texture_height": int(tex_h),
                    "visible_bounds_width": 3,
                    "visible_bounds_height": 3,
                    "visible_bounds_offset": [0, 1.25, 0],
                },
                "bones": bones,
            }
        ],
    }


def _read_png_dimensions(png_bytes: bytes) -> Tuple[int, int]:
    """Read (width, height) from PNG IHDR header without external deps."""
    if len(png_bytes) >= 24 and png_bytes[:8] == b"\x89PNG\r\n\x1a\n":
        w, h = struct.unpack(">II", png_bytes[16:24])
        return int(w), int(h)
    return 16, 16


def _resolve_texture_ref(ref: str, tex_map: Dict[str, str]) -> Optional[str]:
    seen = set()
    cur = ref
    while cur.startswith("#"):
        key = cur[1:]
        if key in seen or key not in tex_map:
            return None
        seen.add(key)
        cur = tex_map[key]
    return cur


def _split_texture_id(tex_ref: str) -> Tuple[str, str, str]:
    if ":" in tex_ref:
        ns, rel = tex_ref.split(":", 1)
    else:
        ns, rel = "minecraft", tex_ref
    if "/" in rel:
        folder, name = rel.rsplit("/", 1)
    else:
        folder, name = "", rel
    return ns, folder, name


def export_java_block_bbmodel_dict(
    model_id: str,
    model_json: Dict[str, Any],
    kind: str,
    textures_root: Path = _TEXTURES_ROOT,
) -> Dict[str, Any]:
    """Convert a Minecraft 1.21.1 java_block/item JSON model into a Blockbench .bbmodel dict."""
    tex_map: Dict[str, str] = model_json.get("textures", {}) or {}
    particle_raw = tex_map.get("particle")
    particle_resolved = _resolve_texture_ref(particle_raw, tex_map) if particle_raw else None

    unique_paths: List[str] = []
    path_to_idx: Dict[str, int] = {}
    textures: List[Dict[str, Any]] = []

    def ensure_tex(resolved_id: str) -> int:
        if resolved_id in path_to_idx:
            return path_to_idx[resolved_id]
        idx = len(unique_paths)
        unique_paths.append(resolved_id)
        path_to_idx[resolved_id] = idx
        ns, folder, name = _split_texture_id(resolved_id)
        tex_entry: Dict[str, Any] = {
            "name": f"{name}.png",
            "folder": folder,
            "namespace": ns,
            "id": str(idx),
            "uuid": _part_uuid(f"{kind}.{model_id}", f"texture.{resolved_id}"),
            "particle": resolved_id == particle_resolved,
            "visible": True,
            "width": 16,
            "height": 16,
            "uv_width": 16,
            "uv_height": 16,
        }
        if ns == "mycelialmind":
            rel_sub = f"{folder}/{name}.png" if folder else f"{name}.png"
            png_path = textures_root / rel_sub
            tex_entry["relative_path"] = f"../../../../../src/main/resources/assets/mycelialmind/textures/{rel_sub}"
            if png_path.exists():
                raw = png_path.read_bytes()
                w, h = _read_png_dimensions(raw)
                tex_entry["width"] = w
                tex_entry["height"] = h
                tex_entry["uv_width"] = 16
                tex_entry["uv_height"] = 16
                tex_entry["source"] = "data:image/png;base64," + base64.b64encode(raw).decode("ascii")
                tex_entry["internal"] = True
                tex_entry["saved"] = False
        textures.append(tex_entry)
        return idx

    # Pre-register resolved textures referenced by elements (and particle fallback)
    for k, v in tex_map.items():
        if k == "particle":
            continue
        res = _resolve_texture_ref(v, tex_map)
        if res:
            ensure_tex(res)
    if particle_resolved:
        ensure_tex(particle_resolved)

    elements: List[Dict[str, Any]] = []
    outliner: List[str] = []
    for i, el in enumerate(model_json.get("elements", []) or []):
        frm = el.get("from", [0, 0, 0])
        to = el.get("to", [16, 16, 16])
        elem_uuid = _part_uuid(f"{kind}.{model_id}", f"cube.{i}")
        rot_info = el.get("rotation")
        if rot_info:
            origin = [round(float(x), 3) for x in rot_info.get("origin", [8, 8, 8])]
            axis = rot_info.get("axis", "y")
            angle = float(rot_info.get("angle", 0.0))
            rot_vec = [
                angle if axis == "x" else 0.0,
                angle if axis == "y" else 0.0,
                angle if axis == "z" else 0.0,
            ]
            rescale = bool(rot_info.get("rescale", False))
        else:
            origin = [round((float(frm[j]) + float(to[j])) * 0.5, 3) for j in range(3)]
            rot_vec = [0.0, 0.0, 0.0]
            rescale = False

        faces: Dict[str, Any] = {}
        for face_name, fdata in (el.get("faces") or {}).items():
            raw_tex = fdata.get("texture", "")
            resolved = _resolve_texture_ref(raw_tex, tex_map) if isinstance(raw_tex, str) else None
            tex_idx = ensure_tex(resolved) if resolved else (0 if textures else None)
            face_out: Dict[str, Any] = {
                "uv": [round(float(u), 3) for u in fdata.get("uv", [0, 0, 16, 16])],
                "texture": tex_idx,
            }
            if "rotation" in fdata:
                face_out["rotation"] = int(fdata["rotation"])
            if "cullface" in fdata:
                face_out["cullface"] = fdata["cullface"]
            if "tintindex" in fdata:
                face_out["tintindex"] = int(fdata["tintindex"])
            faces[face_name] = face_out

        elem_out: Dict[str, Any] = {
            "name": el.get("name", f"cube_{i}"),
            "box_uv": False,
            "rescale": rescale,
            "locked": False,
            "from": [round(float(x), 3) for x in frm],
            "to": [round(float(x), 3) for x in to],
            "origin": origin,
            "rotation": [round(float(r), 3) for r in rot_vec],
            "shade": bool(el.get("shade", True)),
            "faces": faces,
            "uuid": elem_uuid,
        }
        elements.append(elem_out)
        outliner.append(elem_uuid)

    bb: Dict[str, Any] = {
        "meta": {
            "format_version": "4.10",
            "model_format": "java_block",
            "box_uv": False,
        },
        "name": model_id,
        "model_identifier": f"mycelialmind:{kind}/{model_id}",
        "ambientocclusion": bool(model_json.get("ambientocclusion", True)),
        "resolution": {"width": 16, "height": 16},
        "elements": elements,
        "outliner": outliner,
        "textures": textures,
    }
    if "display" in model_json:
        bb["display"] = model_json["display"]
    return bb


def export_all_block_item_bbmodels(
    bbmodel_dir: Path,
    models_root: Path = _MODELS_ROOT,
    textures_root: Path = _TEXTURES_ROOT,
) -> Dict[str, List[Dict[str, Any]]]:
    """Export all 3D block and item JSON models (including manual ones) to .bbmodel files."""
    result: Dict[str, List[Dict[str, Any]]] = {"blocks": [], "items": []}
    for kind, sub in (("block", "blocks"), ("item", "items")):
        src_dir = models_root / kind
        out_dir = bbmodel_dir / sub
        out_dir.mkdir(parents=True, exist_ok=True)
        for p in sorted(src_dir.glob("*.json")):
            data = json.loads(p.read_text(encoding="utf-8"))
            if not data.get("elements"):
                continue
            bb = export_java_block_bbmodel_dict(p.stem, data, kind, textures_root=textures_root)
            out_path = out_dir / f"{p.stem}.bbmodel"
            out_path.write_text(json.dumps(bb, indent=2), encoding="utf-8")
            result[sub].append({
                "id": p.stem,
                "format": "java_block",
                "file": f"{sub}/{p.stem}.bbmodel",
                "elements": len(bb["elements"]),
                "textures": len(bb["textures"]),
                "embedded_textures": sum(1 for t in bb["textures"] if t.get("source")),
                "animations": [],
                "source_json": f"src/main/resources/assets/mycelialmind/models/{kind}/{p.name}",
            })
    return result
