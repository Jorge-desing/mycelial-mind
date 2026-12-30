"""Reference image analysis, Oklab palette extraction, and ordered dithering quantization."""

from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Any, Dict, Tuple, Union

import numpy as np
from PIL import Image

try:
    from .palette_oklab import PALETTES, oklab_to_rgb, rgb_to_oklab
except ImportError:  # pragma: no cover - direct script execution
    from palette_oklab import PALETTES, oklab_to_rgb, rgb_to_oklab

_BAYER4 = (
    np.array(
        [
            [0, 8, 2, 10],
            [12, 4, 14, 6],
            [3, 11, 1, 9],
            [15, 7, 13, 5],
        ],
        dtype=np.float32,
    )
    / 16.0
    - 0.5
)


def _load_rgba(source: Union[str, Path, Image.Image, np.ndarray]) -> np.ndarray:
    if isinstance(source, np.ndarray):
        if source.ndim != 3 or source.shape[2] not in (3, 4):
            raise ValueError(f"Expected HxWx3 or HxWx4 array, got shape {source.shape}")
        if source.shape[2] == 3:
            alpha = np.full(source.shape[:2] + (1,), 255, dtype=np.uint8)
            return np.concatenate([source.astype(np.uint8), alpha], axis=-1)
        return source.astype(np.uint8)
    if isinstance(source, Image.Image):
        return np.array(source.convert("RGBA"), dtype=np.uint8)
    with Image.open(source) as im:
        return np.array(im.convert("RGBA"), dtype=np.uint8)


def _rgba_to_hex(rgb: np.ndarray) -> str:
    return f"#{int(rgb[0]):02x}{int(rgb[1]):02x}{int(rgb[2]):02x}"


def _opaque_rgb01(rgba: np.ndarray, alpha_threshold: int = 16) -> np.ndarray:
    mask = rgba[..., 3] >= alpha_threshold
    if not np.any(mask):
        return np.zeros((1, 3), dtype=np.float32)
    return rgba[mask][..., :3].astype(np.float32) / 255.0


def _kmeans_oklab(points: np.ndarray, k: int, seed: int, max_iter: int) -> np.ndarray:
    n = points.shape[0]
    if n <= k:
        if n == 0:
            return np.zeros((k, 3), dtype=np.float32)
        pad = np.repeat(points[-1:], k - n, axis=0)
        return np.concatenate([points, pad], axis=0)

    rng = np.random.default_rng(seed)
    # Deterministic k-means++ seeding in Oklab space
    centers = np.empty((k, 3), dtype=np.float32)
    centers[0] = points[int(rng.integers(0, n))]
    for ci in range(1, k):
        dists = np.min(np.sum((points[:, None, :] - centers[None, :ci, :]) ** 2, axis=-1), axis=1)
        total = float(dists.sum())
        if total <= 1e-12:
            centers[ci] = points[int(rng.integers(0, n))]
        else:
            probs = dists / total
            centers[ci] = points[int(rng.choice(n, p=probs))]

    for _ in range(max_iter):
        dists = np.sum((points[:, None, :] - centers[None, :, :]) ** 2, axis=-1)
        labels = np.argmin(dists, axis=1)
        new_centers = centers.copy()
        for ci in range(k):
            sel = points[labels == ci]
            if sel.shape[0] > 0:
                new_centers[ci] = sel.mean(axis=0)
        if np.allclose(new_centers, centers, atol=1e-4):
            break
        centers = new_centers
    return centers


def _median_cut_oklab(points: np.ndarray, k: int) -> np.ndarray:
    if points.shape[0] == 0:
        return np.zeros((k, 3), dtype=np.float32)
    buckets = [points]
    while len(buckets) < k:
        split_idx = -1
        best_range = -1.0
        split_axis = 0
        for idx, bucket in enumerate(buckets):
            if bucket.shape[0] < 2:
                continue
            ranges = bucket.max(axis=0) - bucket.min(axis=0)
            axis = int(np.argmax(ranges))
            if float(ranges[axis]) > best_range:
                best_range = float(ranges[axis])
                split_idx = idx
                split_axis = axis
        if split_idx == -1:
            break
        bucket = buckets.pop(split_idx)
        order = np.argsort(bucket[:, split_axis])
        mid = max(1, bucket.shape[0] // 2)
        buckets.append(bucket[order[:mid]])
        buckets.append(bucket[order[mid:]])

    centers = [b.mean(axis=0) for b in buckets]
    while len(centers) < k:
        centers.append(centers[-1].copy())
    return np.stack(centers[:k], axis=0).astype(np.float32)


def _octree_oklab(points: np.ndarray, k: int) -> np.ndarray:
    if points.shape[0] == 0:
        return np.zeros((k, 3), dtype=np.float32)
    leaves = [points]
    while len(leaves) < k:
        split_idx = -1
        best_size = 1
        for idx, leaf in enumerate(leaves):
            if leaf.shape[0] > best_size and not np.allclose(leaf, leaf[0], atol=1e-5):
                best_size = leaf.shape[0]
                split_idx = idx
        if split_idx == -1:
            break
        leaf = leaves.pop(split_idx)
        center = leaf.mean(axis=0)
        octant_ids = (
            ((leaf[:, 0] >= center[0]).astype(np.int32) << 2)
            | ((leaf[:, 1] >= center[1]).astype(np.int32) << 1)
            | (leaf[:, 2] >= center[2]).astype(np.int32)
        )
        new_leaves = [leaf[octant_ids == oid] for oid in range(8)]
        new_leaves = [nl for nl in new_leaves if nl.shape[0] > 0]
        if len(new_leaves) <= 1:
            leaves.append(leaf)
            break
        leaves.extend(new_leaves)

    leaves.sort(key=lambda arr: arr.shape[0], reverse=True)
    centers = [leaf.mean(axis=0) for leaf in leaves[:k]]
    while len(centers) < k:
        centers.append(centers[-1].copy())
    return np.stack(centers, axis=0).astype(np.float32)


def extract_oklab_palette(
    source: Union[str, Path, Image.Image, np.ndarray],
    k: int = 8,
    method: str = "kmeans",
    seed: int = 0,
    max_iter: int = 20,
    alpha_threshold: int = 16,
    max_samples: int = 4096,
) -> np.ndarray:
    """Extract a lightness-sorted RGBA uint8 palette in Oklab space."""
    if k < 1:
        raise ValueError("k must be >= 1")
    rgba = _load_rgba(source)
    rgb01 = _opaque_rgb01(rgba, alpha_threshold=alpha_threshold)
    if rgb01.shape[0] > max_samples:
        step = max(1, rgb01.shape[0] // max_samples)
        rgb01 = rgb01[::step][:max_samples]
    lab = rgb_to_oklab(rgb01)

    if method == "kmeans":
        centers_lab = _kmeans_oklab(lab, k=k, seed=seed, max_iter=max_iter)
    elif method == "median_cut":
        centers_lab = _median_cut_oklab(lab, k=k)
    elif method == "octree":
        centers_lab = _octree_oklab(lab, k=k)
    else:
        raise ValueError(f"Unsupported method '{method}'; expected 'kmeans', 'median_cut', or 'octree'")

    centers_lab = centers_lab[np.argsort(centers_lab[:, 0])]
    rgb_u8 = np.clip(oklab_to_rgb(centers_lab) * 255.0, 0, 255).astype(np.uint8)
    alpha_u8 = np.full((k, 1), 255, dtype=np.uint8)
    return np.concatenate([rgb_u8, alpha_u8], axis=-1)


def suggest_oklab_ramp(
    source: Union[str, Path, Image.Image, np.ndarray],
    steps: int = 8,
    chroma_boost: float = 1.08,
    seed: int = 0,
) -> np.ndarray:
    """Build a hue-shifted N-step RGBA ramp anchored to dark/mid/light Oklab clusters."""
    if steps < 2:
        raise ValueError("steps must be >= 2")
    anchors = extract_oklab_palette(source, k=3, method="kmeans", seed=seed)
    anchor_lab = rgb_to_oklab(anchors[:, :3].astype(np.float32) / 255.0)
    s_lab, m_lab, h_lab = anchor_lab[0], anchor_lab[1], anchor_lab[2]

    ramp_lab = np.empty((steps, 3), dtype=np.float32)
    for i in range(steps):
        t = i / (steps - 1)
        if t <= 0.5:
            lab = s_lab * (1.0 - t * 2.0) + m_lab * (t * 2.0)
        else:
            lab = m_lab * (1.0 - (t - 0.5) * 2.0) + h_lab * ((t - 0.5) * 2.0)
        # Boost chroma slightly in mid-dark range to prevent muddy grays
        boost = 1.0 + (chroma_boost - 1.0) * float(np.sin(np.pi * t))
        lab[1] *= boost
        lab[2] *= boost
        ramp_lab[i] = lab

    rgb_u8 = np.clip(oklab_to_rgb(ramp_lab) * 255.0, 0, 255).astype(np.uint8)
    alpha_u8 = np.full((steps, 1), 255, dtype=np.uint8)
    return np.concatenate([rgb_u8, alpha_u8], axis=-1)


def quantize_to_palette(
    source: Union[str, Path, Image.Image, np.ndarray],
    palette_rgba: np.ndarray,
    dither: str = "none",
    dither_strength: float = 0.04,
) -> np.ndarray:
    """Quantize an RGBA image to a target palette in Oklab space while preserving alpha."""
    rgba = _load_rgba(source)
    h, w, _ = rgba.shape
    lab = rgb_to_oklab(rgba[..., :3].astype(np.float32) / 255.0)
    pal_u8 = np.asarray(palette_rgba, dtype=np.uint8)
    pal_lab = rgb_to_oklab(pal_u8[:, :3].astype(np.float32) / 255.0)

    if dither == "floyd":
        work = lab.copy()
        idx = np.empty((h, w), dtype=np.int32)
        for y in range(h):
            for x in range(w):
                old = work[y, x]
                ci = int(np.argmin(np.sum((pal_lab - old) ** 2, axis=-1)))
                idx[y, x] = ci
                err = old - pal_lab[ci]
                if x + 1 < w:
                    work[y, x + 1] += err * (7.0 / 16.0)
                if y + 1 < h:
                    if x > 0:
                        work[y + 1, x - 1] += err * (3.0 / 16.0)
                    work[y + 1, x] += err * (5.0 / 16.0)
                    if x + 1 < w:
                        work[y + 1, x + 1] += err * (1.0 / 16.0)
    else:
        if dither == "bayer4":
            tiled = np.tile(_BAYER4, ((h + 3) // 4, (w + 3) // 4))[:h, :w]
            lab = lab.copy()
            lab[..., 0] = np.clip(lab[..., 0] + tiled * dither_strength, 0.0, 1.0)
        elif dither != "none":
            raise ValueError(f"Unsupported dither mode '{dither}'; expected 'none', 'bayer4', or 'floyd'")
        flat_lab = lab.reshape(-1, 3)
        dists = np.sum((flat_lab[:, None, :] - pal_lab[None, :, :]) ** 2, axis=-1)
        idx = np.argmin(dists, axis=1).reshape(h, w)

    out = np.empty_like(rgba)
    out[..., :3] = pal_u8[idx, :3]
    out[..., 3] = rgba[..., 3]
    return out


def compute_luminance_edges(source: Union[str, Path, Image.Image, np.ndarray]) -> np.ndarray:
    """Return normalized [0, 1] Scharr 3x3 edge magnitude over perceptual Oklab lightness."""
    rgba = _load_rgba(source)
    lab = rgb_to_oklab(rgba[..., :3].astype(np.float32) / 255.0)
    lum = np.pad(lab[..., 0], 1, mode="edge")
    gx = (
        3.0 * (lum[:-2, 2:] - lum[:-2, :-2])
        + 10.0 * (lum[1:-1, 2:] - lum[1:-1, :-2])
        + 3.0 * (lum[2:, 2:] - lum[2:, :-2])
    )
    gy = (
        3.0 * (lum[2:, :-2] - lum[:-2, :-2])
        + 10.0 * (lum[2:, 1:-1] - lum[:-2, 1:-1])
        + 3.0 * (lum[2:, 2:] - lum[:-2, 2:])
    )
    mag = np.sqrt(gx * gx + gy * gy)
    peak = float(mag.max())
    if peak <= 1e-6:
        return np.zeros_like(mag, dtype=np.float32)
    return (mag / peak).astype(np.float32)


def find_nearest_palette(palette_rgba: np.ndarray) -> Tuple[str, float]:
    """Match an extracted palette to the closest built-in PALETTES ramp by mean Oklab distance."""
    src_lab = rgb_to_oklab(palette_rgba[:, :3].astype(np.float32) / 255.0)
    best_name = ""
    best_dist = float("inf")
    for name, ramp in PALETTES.items():
        ref_lab = rgb_to_oklab(ramp[:, :3].astype(np.float32) / 255.0)
        d = float(np.mean(np.min(np.sqrt(np.sum((src_lab[:, None, :] - ref_lab[None, :, :]) ** 2, axis=-1)), axis=1)))
        if d < best_dist:
            best_dist = d
            best_name = name
    return best_name, round(best_dist, 4)


def analyze_reference(
    source: Union[str, Path, Image.Image, np.ndarray],
    k: int = 8,
    steps: int = 8,
    method: str = "kmeans",
    seed: int = 0,
) -> Dict[str, Any]:
    """Return a compact JSON-serializable analysis summary of a reference image."""
    rgba = _load_rgba(source)
    palette = extract_oklab_palette(rgba, k=k, method=method, seed=seed)
    ramp = suggest_oklab_ramp(rgba, steps=steps, seed=seed)
    edges = compute_luminance_edges(rgba)
    nearest_name, nearest_dist = find_nearest_palette(palette)
    lum = rgb_to_oklab(_opaque_rgb01(rgba))[..., 0]
    p10, p50, p90 = [round(float(v), 4) for v in np.percentile(lum, [10, 50, 90])]
    return {
        "width": int(rgba.shape[1]),
        "height": int(rgba.shape[0]),
        "method": method,
        "palette_hex": [_rgba_to_hex(c) for c in palette],
        "suggested_ramp_hex": [_rgba_to_hex(c) for c in ramp],
        "nearest_palette": nearest_name,
        "nearest_palette_delta_oklab": nearest_dist,
        "edge_density": round(float(np.mean(edges > 0.25)), 4),
        "luminance_percentiles": {"p10": p10, "p50": p50, "p90": p90},
    }


def _main() -> int:
    parser = argparse.ArgumentParser(description="Analyze a reference image into Oklab palettes and edge metrics.")
    parser.add_argument("image", help="Path to reference PNG/JPG image.")
    parser.add_argument("--k", type=int, default=8, help="Palette color count.")
    parser.add_argument("--steps", type=int, default=8, help="Suggested Oklab ramp steps.")
    parser.add_argument("--method", choices=("kmeans", "median_cut", "octree"), default="kmeans")
    parser.add_argument("--seed", type=int, default=0)
    args = parser.parse_args()
    report = analyze_reference(args.image, k=args.k, steps=args.steps, method=args.method, seed=args.seed)
    print(json.dumps(report, indent=2))
    return 0


if __name__ == "__main__":  # pragma: no cover
    raise SystemExit(_main())
