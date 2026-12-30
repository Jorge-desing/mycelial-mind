"""Semantic LabPBR 1.3 packer, crisp pixel-art normal generator, and Non-Color validator."""

from __future__ import annotations

from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional, Tuple

import numpy as np
from PIL import Image

try:
    from .compositor import channels_to_labpbr_s, normals_to_labpbr
    from .materials import MATERIALS
    from .palette_oklab import PALETTES, rgb_to_oklab
except ImportError:  # pragma: no cover - direct script execution
    from compositor import channels_to_labpbr_s, normals_to_labpbr
    from materials import MATERIALS
    from palette_oklab import PALETTES, rgb_to_oklab


def classify_pixels_to_materials(
    rgba: np.ndarray,
    candidate_keys: Optional[Iterable[str]] = None,
) -> Tuple[np.ndarray, List[str]]:
    """Classify each pixel into its nearest declarative Material preset using Oklab distance."""
    keys = list(candidate_keys) if candidate_keys is not None else list(MATERIALS.keys())
    if not keys:
        raise ValueError("candidate_keys must not be empty")
    centroids = []
    for key in keys:
        ramp = PALETTES[MATERIALS[key].ramp_key]
        lab_ramp = rgb_to_oklab(ramp[:, :3].astype(np.float32) / 255.0)
        centroids.append(lab_ramp.mean(axis=0))
    centroid_arr = np.stack(centroids, axis=0)

    h, w, _ = rgba.shape
    pix_lab = rgb_to_oklab(rgba[..., :3].astype(np.float32) / 255.0).reshape(-1, 3)
    dists = np.sum((pix_lab[:, None, :] - centroid_arr[None, :, :]) ** 2, axis=-1)
    labels = np.argmin(dists, axis=1).reshape(h, w).astype(np.int32)
    return labels, keys


def compute_crisp_pixel_normals(
    height_map: np.ndarray,
    strength: float = 1.5,
    wrap: bool = True,
) -> Tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
    """Compute discrete bevel-preserving tangent normals and AO proxy without Gaussian blur."""
    h = np.asarray(height_map, dtype=np.float32)
    pad_mode = "wrap" if wrap else "edge"
    p = np.pad(h, 1, mode=pad_mode)
    dx = (p[1:-1, 2:] - p[1:-1, :-2]) * 0.5 * strength
    dy = (p[2:, 1:-1] - p[:-2, 1:-1]) * 0.5 * strength
    nx = -dx
    ny = -dy
    nz = np.ones_like(h, dtype=np.float32)
    inv_len = 1.0 / np.sqrt(nx * nx + ny * ny + nz * nz + 1e-12)
    nx *= inv_len
    ny *= inv_len
    nz *= inv_len

    # Local concavity AO from 4-neighbor height contrast
    neighbor_avg = 0.25 * (p[1:-1, 2:] + p[1:-1, :-2] + p[2:, 1:-1] + p[:-2, 1:-1])
    ao = np.clip(1.0 - np.maximum(0.0, neighbor_avg - h) * 1.8, 0.25, 1.0).astype(np.float32)
    return nx, ny, nz, ao


def pack_labpbr_from_albedo(
    rgba: np.ndarray,
    strength: float = 1.5,
    wrap: bool = True,
    candidate_keys: Optional[Iterable[str]] = None,
) -> Tuple[np.ndarray, np.ndarray, Dict[str, Any]]:
    """Derive LabPBR 1.3 (_n, _s) maps from a Blockbench/pixel-art RGBA albedo texture."""
    if rgba.ndim != 3 or rgba.shape[2] != 4:
        raise ValueError(f"Expected HxWx4 RGBA array, got shape {rgba.shape}")
    h, w, _ = rgba.shape
    labels, keys = classify_pixels_to_materials(rgba, candidate_keys=candidate_keys)
    height = rgb_to_oklab(rgba[..., :3].astype(np.float32) / 255.0)[..., 0]
    nx, ny, nz, ao = compute_crisp_pixel_normals(height, strength=strength, wrap=wrap)
    normal_rgba = normals_to_labpbr(nx, ny, nz, ao=ao, height_map=height)

    smoothness = np.zeros((h, w), dtype=np.float32)
    f0 = np.zeros((h, w), dtype=np.float32)
    porosity_sss = np.zeros((h, w), dtype=np.float32)
    emissive = np.zeros((h, w), dtype=np.float32)
    is_sss = np.zeros((h, w), dtype=bool)
    metal_id = np.full((h, w), 231, dtype=np.uint8)
    material_counts: Dict[str, int] = {}

    for idx, key in enumerate(keys):
        mask = labels == idx
        if not np.any(mask):
            continue
        mat = MATERIALS[key]
        material_counts[key] = int(np.sum(mask))
        smoothness[mask] = mat.smoothness
        f0[mask] = mat.f0
        porosity_sss[mask] = mat.porosity_sss
        emissive[mask] = mat.emissive
        is_sss[mask] = mat.is_subsurface
        if mat.metal_id is not None:
            metal_id[mask] = int(np.clip(mat.metal_id, 230, 254))

    spec_dielectric = channels_to_labpbr_s(smoothness, f0, porosity_sss, emissive, is_subsurface=False)
    spec_sss = channels_to_labpbr_s(smoothness, f0, porosity_sss, emissive, is_subsurface=True)
    specular_rgba = np.where(is_sss[..., None], spec_sss, spec_dielectric).astype(np.uint8)
    # Apply per-pixel hardcoded metal_id for metallic regions
    metal_mask = f0 >= 0.90
    if np.any(metal_mask):
        specular_rgba[..., 1] = np.where(metal_mask, metal_id, specular_rgba[..., 1])

    opaque = rgba[..., 3] > 0
    if np.any(~opaque):
        normal_rgba[~opaque] = (128, 128, 255, 255)
        specular_rgba[~opaque] = (0, 0, 0, 255)

    return normal_rgba, specular_rgba, {"material_counts": material_counts}


def validate_labpbr_pair(normal_rgba: np.ndarray, specular_rgba: np.ndarray) -> Dict[str, Any]:
    """Validate channel encoding invariants for a LabPBR 1.3 (_n, _s) texture pair."""
    errors: List[str] = []
    warnings: List[str] = []

    if normal_rgba.ndim != 3 or normal_rgba.shape[2] != 4:
        errors.append(f"Normal map must be HxWx4 RGBA, got {normal_rgba.shape}")
    if specular_rgba.ndim != 3 or specular_rgba.shape[2] != 4:
        errors.append(f"Specular map must be HxWx4 RGBA, got {specular_rgba.shape}")
    if not errors and normal_rgba.shape != specular_rgba.shape:
        errors.append(f"Shape mismatch: normal={normal_rgba.shape} vs specular={specular_rgba.shape}")

    stats: Dict[str, Any] = {}
    if not errors:
        invalid_metals = int(np.sum(specular_rgba[..., 1] == 255))
        if invalid_metals > 0:
            errors.append(f"Specular G contains {invalid_metals} invalid metal_id=255 pixel(s) (max allowed is 254).")
        zero_height = int(np.sum(normal_rgba[..., 3] == 0))
        if zero_height > 0:
            errors.append(f"Normal A contains {zero_height} invalid POM height=0 pixel(s).")

        nx = normal_rgba[..., 0].astype(np.float32) / 255.0 * 2.0 - 1.0
        ny = normal_rgba[..., 1].astype(np.float32) / 255.0 * 2.0 - 1.0
        nz = np.sqrt(np.clip(1.0 - nx * nx - ny * ny, 0.0, 1.0))
        nxy_mag = np.sqrt(nx * nx + ny * ny)
        steep_count = int(np.sum(nxy_mag > 1.02))
        if steep_count > 0:
            warnings.append(f"Normal XY magnitude exceeds 1.02 on {steep_count} pixel(s).")

        stats = {
            "width": int(normal_rgba.shape[1]),
            "height": int(normal_rgba.shape[0]),
            "emissive_pixels": int(np.sum(specular_rgba[..., 3] < 255)),
            "metal_pixels": int(np.sum((specular_rgba[..., 1] >= 230) & (specular_rgba[..., 1] <= 254))),
            "sss_pixels": int(np.sum(specular_rgba[..., 2] >= 65)),
            "mean_nz": round(float(np.mean(nz)), 4),
        }

    return {"ok": len(errors) == 0, "errors": errors, "warnings": warnings, "stats": stats}


def validate_labpbr_files(normal_path: Path, specular_path: Path) -> Dict[str, Any]:
    """Validate a LabPBR 1.3 file pair on disk, including Non-Color PNG metadata checks."""
    metadata_warnings: List[str] = []
    for label, path in (("normal", normal_path), ("specular", specular_path)):
        with Image.open(path) as im:
            if "srgb" in im.info:
                metadata_warnings.append(f"{label} PNG embeds sRGB chunk; LabPBR maps must be Non-Color.")
            if "gamma" in im.info:
                metadata_warnings.append(f"{label} PNG embeds gAMA chunk; LabPBR maps must be Non-Color.")
            arr = np.array(im.convert("RGBA"), dtype=np.uint8)
        if label == "normal":
            normal_rgba = arr
        else:
            specular_rgba = arr

    report = validate_labpbr_pair(normal_rgba, specular_rgba)
    report["warnings"].extend(metadata_warnings)
    return report


def validate_labpbr_directory(root_dir: Path) -> Dict[str, Any]:
    """Recursively validate all LabPBR 1.3 (_n.png / _s.png) pairs under root_dir."""
    root = Path(root_dir)
    errors: List[str] = []
    warnings: List[str] = []
    pairs_checked = 0

    normal_files = {p for p in root.rglob("*_n.png") if p.is_file()}
    spec_files = {p for p in root.rglob("*_s.png") if p.is_file()}

    for n_path in sorted(normal_files):
        s_path = n_path.with_name(n_path.name[:-6] + "_s.png")
        rel = n_path.relative_to(root).as_posix()
        if s_path not in spec_files:
            warnings.append(f"Orphan normal map without _s.png sibling: {rel}")
            continue
        res = validate_labpbr_files(n_path, s_path)
        pairs_checked += 1
        errors.extend(f"{rel}: {err}" for err in res["errors"])
        warnings.extend(f"{rel}: {warn}" for warn in res["warnings"])

    for s_path in sorted(spec_files):
        n_path = s_path.with_name(s_path.name[:-6] + "_n.png")
        if n_path not in normal_files:
            rel = s_path.relative_to(root).as_posix()
            warnings.append(f"Orphan specular map without _n.png sibling: {rel}")

    return {"ok": len(errors) == 0, "pairs_checked": pairs_checked, "errors": errors, "warnings": warnings}


def _to_gray01(arr: np.ndarray) -> np.ndarray:
    a = np.asarray(arr, dtype=np.float32)
    if a.ndim == 3:
        a = a[..., 0]
    if a.max() > 1.0:
        a = a / 255.0
    return np.clip(a, 0.0, 1.0)


def convert_standard_pbr_to_labpbr(
    normal_rgb: np.ndarray,
    roughness: Optional[np.ndarray] = None,
    metallic: Optional[np.ndarray] = None,
    ao: Optional[np.ndarray] = None,
    height: Optional[np.ndarray] = None,
    emissive: Optional[np.ndarray] = None,
    metal_id: int = 231,
    is_subsurface: bool = False,
    flip_green: bool = False,
) -> Tuple[np.ndarray, np.ndarray, Dict[str, Any]]:
    """Convert standard PBR maps (Material Maker / Blender) into LabPBR 1.3 (_n, _s) RGBA arrays."""
    n_arr = np.asarray(normal_rgb, dtype=np.float32)
    if n_arr.ndim != 3 or n_arr.shape[2] < 3:
        raise ValueError(f"Expected HxWx3+ normal map, got shape {n_arr.shape}")
    if n_arr.max() > 1.0:
        n_arr = n_arr / 255.0
    h, w, _ = n_arr.shape

    nx = n_arr[..., 0] * 2.0 - 1.0
    ny = n_arr[..., 1] * 2.0 - 1.0
    if flip_green:
        ny = -ny
    nz = np.sqrt(np.clip(1.0 - nx * nx - ny * ny, 0.0, 1.0))
    ao_map = _to_gray01(ao) if ao is not None else np.ones((h, w), dtype=np.float32)
    height_map = _to_gray01(height) if height is not None else np.ones((h, w), dtype=np.float32)
    normal_rgba = normals_to_labpbr(nx, ny, nz, ao=ao_map, height_map=height_map)

    rough_map = _to_gray01(roughness) if roughness is not None else np.full((h, w), 0.5, dtype=np.float32)
    smooth_map = 1.0 - rough_map
    metal_map = _to_gray01(metallic) if metallic is not None else np.zeros((h, w), dtype=np.float32)
    f0_map = np.where(metal_map >= 0.5, 0.95, 0.04).astype(np.float32)
    emis_map = _to_gray01(emissive) if emissive is not None else np.zeros((h, w), dtype=np.float32)
    porosity_map = np.zeros((h, w), dtype=np.float32)
    specular_rgba = channels_to_labpbr_s(
        smooth_map,
        f0_map,
        porosity_map,
        emis_map,
        is_subsurface=is_subsurface,
        metal_id=metal_id,
    )
    return normal_rgba, specular_rgba, validate_labpbr_pair(normal_rgba, specular_rgba)


def _find_pbr_map(input_dir: Path, tokens: Iterable[str]) -> Optional[Path]:
    for token in tokens:
        for path in sorted(input_dir.glob("*.png")):
            stem = path.stem.lower()
            if stem == token or stem.endswith(f"_{token}") or stem.endswith(f"-{token}"):
                return path
    return None


def _load_optional_png(path: Optional[Path], size: Optional[int], mode: str) -> Optional[np.ndarray]:
    if path is None:
        return None
    with Image.open(path) as im:
        conv = im.convert(mode)
        if size is not None:
            conv = conv.resize((size, size), Image.Resampling.NEAREST)
        return np.array(conv, dtype=np.uint8)


def convert_standard_pbr_directory(
    input_dir: Path,
    output_prefix: Path,
    size: Optional[int] = None,
    flip_green: bool = False,
    metal_id: int = 231,
    is_subsurface: bool = False,
) -> Dict[str, Any]:
    """Discover standard PBR maps in input_dir and export validated LabPBR 1.3 _n.png / _s.png."""
    src = Path(input_dir)
    normal_path = _find_pbr_map(src, ("normal", "norm", "nrm", "n"))
    if normal_path is None:
        raise FileNotFoundError(f"No normal map found in {src}")
    normal_rgb = _load_optional_png(normal_path, size, "RGB")
    assert normal_rgb is not None
    roughness = _load_optional_png(_find_pbr_map(src, ("roughness", "rough", "r")), size, "L")
    metallic = _load_optional_png(_find_pbr_map(src, ("metallic", "metal", "metalness", "m")), size, "L")
    ao = _load_optional_png(_find_pbr_map(src, ("ao", "ambient_occlusion", "occlusion")), size, "L")
    height = _load_optional_png(_find_pbr_map(src, ("height", "depth", "disp", "displacement", "bump")), size, "L")
    emissive = _load_optional_png(_find_pbr_map(src, ("emissive", "emission", "glow")), size, "L")

    normal_rgba, spec_rgba, _ = convert_standard_pbr_to_labpbr(
        normal_rgb,
        roughness=roughness,
        metallic=metallic,
        ao=ao,
        height=height,
        emissive=emissive,
        metal_id=metal_id,
        is_subsurface=is_subsurface,
        flip_green=flip_green,
    )
    out_prefix = Path(output_prefix)
    out_prefix.parent.mkdir(parents=True, exist_ok=True)
    n_out = out_prefix.with_name(f"{out_prefix.name}_n.png")
    s_out = out_prefix.with_name(f"{out_prefix.name}_s.png")
    Image.fromarray(normal_rgba, mode="RGBA").save(n_out)
    Image.fromarray(spec_rgba, mode="RGBA").save(s_out)
    validation = validate_labpbr_files(n_out, s_out)
    return {"normal": str(n_out), "specular": str(s_out), "validation": validation}


def blend_baked_ao(procedural_ao: np.ndarray, baked_ao: np.ndarray, weight: float = 0.65) -> np.ndarray:
    """Multiply 2D procedural AO with 3D raytraced Blender AO while preserving LabPBR shadow floor."""
    proc = np.clip(np.asarray(procedural_ao, dtype=np.float32), 0.0, 1.0)
    baked = _to_gray01(baked_ao)
    w = float(np.clip(weight, 0.0, 1.0))
    return np.clip(proc * ((1.0 - w) + w * baked), 0.15, 1.0).astype(np.float32)


def blend_baked_curvature(
    smoothness: np.ndarray,
    height: np.ndarray,
    baked_curv_l: np.ndarray,
    edge_smooth_boost: float = 0.14,
    edge_height_boost: float = 0.10,
) -> Tuple[np.ndarray, np.ndarray]:
    """Modulate LabPBR smoothness and POM height from a 3D Blender curvature mask (128 = neutral)."""
    sm = np.clip(np.asarray(smoothness, dtype=np.float32), 0.0, 1.0)
    ht = np.clip(np.asarray(height, dtype=np.float32), 0.0, 1.0)
    curv_signed = (_to_gray01(baked_curv_l) - 0.5) * 2.0  # -1 cavity .. +1 exposed edge
    out_sm = np.clip(sm + curv_signed * float(edge_smooth_boost), 0.05, 0.98).astype(np.float32)
    out_ht = np.clip(ht + curv_signed * float(edge_height_boost), 0.05, 0.98).astype(np.float32)
    return out_sm, out_ht


def unpack_labpbr_to_standard_pbr(
    normal_rgba: np.ndarray,
    specular_rgba: np.ndarray,
) -> Dict[str, np.ndarray]:
    """Unpack LabPBR 1.3 (_n, _s) maps into standard PBR images for Blender Cycles Principled BSDF."""
    n = np.asarray(normal_rgba, dtype=np.uint8)
    s = np.asarray(specular_rgba, dtype=np.uint8)
    if n.ndim != 3 or n.shape[2] < 4 or s.ndim != 3 or s.shape[2] < 4:
        raise ValueError(f"Expected HxWx4 LabPBR arrays, got {n.shape} and {s.shape}")
    if n.shape[:2] != s.shape[:2]:
        raise ValueError(f"LabPBR size mismatch: normal={n.shape[:2]} vs specular={s.shape[:2]}")

    nx = (n[..., 0].astype(np.float32) / 255.0) * 2.0 - 1.0
    ny = (n[..., 1].astype(np.float32) / 255.0) * 2.0 - 1.0
    nz = np.sqrt(np.clip(1.0 - nx * nx - ny * ny, 0.0, 1.0))
    normal_rgb = np.stack(
        [
            n[..., 0],
            n[..., 1],
            np.clip(np.round((nz * 0.5 + 0.5) * 255.0), 0, 255).astype(np.uint8),
        ],
        axis=-1,
    )
    ao = n[..., 2].copy()
    height = n[..., 3].copy()
    roughness = (255 - s[..., 0]).astype(np.uint8)
    metallic = np.where((s[..., 1] >= 230) & (s[..., 1] <= 254), 255, 0).astype(np.uint8)
    # Per LabPBR 1.3 spec, alpha=255 encodes zero emission (sentinel value).
    emissive = np.where(s[..., 3] == 255, 0, s[..., 3]).astype(np.uint8)
    return {
        "normal": normal_rgb,
        "ao": ao,
        "height": height,
        "roughness": roughness,
        "metallic": metallic,
        "emissive": emissive,
    }


def unpack_labpbr_files(
    normal_path: Path,
    spec_path: Path,
    out_dir: Path,
    prefix: str,
) -> Dict[str, str]:
    """Read LabPBR 1.3 _n.png / _s.png files and write Cycles-ready standard PBR PNGs."""
    with Image.open(normal_path) as im_n, Image.open(spec_path) as im_s:
        n_arr = np.asarray(im_n.convert("RGBA"), dtype=np.uint8)
        s_arr = np.asarray(im_s.convert("RGBA"), dtype=np.uint8)
    maps = unpack_labpbr_to_standard_pbr(n_arr, s_arr)
    out = Path(out_dir)
    out.mkdir(parents=True, exist_ok=True)
    paths: Dict[str, str] = {}
    for key, arr in maps.items():
        dest = out / f"{prefix}_{key}.png"
        mode = "RGB" if arr.ndim == 3 else "L"
        Image.fromarray(arr, mode=mode).save(dest)
        paths[key] = str(dest)
    return paths
