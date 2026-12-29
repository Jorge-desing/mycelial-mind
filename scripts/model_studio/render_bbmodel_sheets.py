"""Batch-render 6-view labeled PNG contact sheets for all exported .bbmodel files.

Uses the cached headless renderer from blockbench-mcp-headless (three-blockbench + Dawn)
and stitches views into composite 3x2 PNG sheets with Pillow.
"""

from __future__ import annotations

import argparse
from concurrent.futures import ThreadPoolExecutor, as_completed
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time
from typing import Any, Dict, List, Tuple

from PIL import Image, ImageDraw, ImageFont

REPO_ROOT = Path(__file__).resolve().parents[2]
BBMODEL_DIR = REPO_ROOT / "scripts" / "model_studio" / "exports" / "blockbench"
OUT_DIR = BBMODEL_DIR / "contact_sheets"
TMP_DIR = REPO_ROOT / ".agent-tmp" / "bb_renders"

VIEWS = ("front", "right", "back", "left", "three-quarter", "top")


def _default_cli_path() -> Path:
    env_home = os.environ.get("BB_RENDER_HOME")
    if env_home:
        return Path(env_home) / "cli.mjs"
    local_app = os.environ.get("LOCALAPPDATA")
    if local_app:
        return Path(local_app) / "blockbench-mcp-headless" / "render" / "cli.mjs"
    return Path.home() / ".cache" / "blockbench-mcp-headless" / "render" / "cli.mjs"


def _render_view(cli: Path, bbmodel: Path, out_png: Path, view: str, size: int) -> None:
    cmd = [
        "node",
        str(cli),
        str(bbmodel),
        "-o",
        str(out_png),
        "--width",
        str(size),
        "--height",
        str(size),
        "--supersample",
        "1",
        "--background",
        "#1f2229",
        "--view",
        view,
        "--ortho",
        "--lighting",
        "flat",
        "--no-shadows",
        "--ground",
        "none",
        "-q",
    ]
    res = subprocess.run(cmd, capture_output=True, text=True, check=False)
    if res.returncode != 0 or not out_png.exists():
        raise RuntimeError(f"Render failed ({bbmodel.name} / {view}): {res.stderr.strip() or res.stdout.strip()}")


def _stitch_sheet(
    title: str,
    subtitle: str,
    view_paths: List[Tuple[str, Path]],
    dest_png: Path,
    cell: int,
) -> None:
    cols, rows = 3, 2
    header_h = 44
    label_h = 22
    pad = 8
    sheet_w = cols * cell + (cols + 1) * pad
    sheet_h = header_h + rows * (cell + label_h) + (rows + 1) * pad

    canvas = Image.new("RGB", (sheet_w, sheet_h), (24, 27, 34))
    draw = ImageDraw.Draw(canvas)
    font = ImageFont.load_default()

    draw.text((pad + 4, 10), title, fill=(235, 240, 250), font=font)
    draw.text((pad + 4, 25), subtitle, fill=(155, 168, 188), font=font)

    for idx, (view_name, img_path) in enumerate(view_paths):
        r, c = divmod(idx, cols)
        x = pad + c * (cell + pad)
        y = header_h + pad + r * (cell + label_h + pad)
        with Image.open(img_path) as im:
            im_rgb = im.convert("RGB")
            if im_rgb.size != (cell, cell):
                im_rgb = im_rgb.resize((cell, cell), Image.Resampling.NEAREST)
            canvas.paste(im_rgb, (x, y))
        draw.rectangle([x, y, x + cell - 1, y + cell - 1], outline=(52, 58, 72))
        draw.text((x + 6, y + cell + 5), view_name, fill=(195, 206, 224), font=font)

    dest_png.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(dest_png, format="PNG", optimize=True)


def _process_entry(
    cli: Path,
    section: str,
    entry: Dict[str, Any],
    size: int,
    tmp_root: Path,
) -> Tuple[str, str, bool, str]:
    entry_id = entry["id"]
    bb_path = BBMODEL_DIR / entry["file"]
    dest_png = OUT_DIR / section / f"{entry_id}.png"
    work_dir = tmp_root / section / entry_id
    work_dir.mkdir(parents=True, exist_ok=True)
    try:
        view_paths: List[Tuple[str, Path]] = []
        for view in VIEWS:
            out_png = work_dir / f"{view}.png"
            _render_view(cli, bb_path, out_png, view, size)
            view_paths.append((view, out_png))
        anims = ", ".join(entry.get("animations") or []) or "none"
        subtitle = (
            f"format={entry['format']}  elements={entry['elements']}  "
            f"textures={entry['textures']}  anims=[{anims}]"
        )
        label_prefix = {"entities": "entity", "blocks": "block", "items": "item"}.get(section, section)
        _stitch_sheet(f"{label_prefix}: {entry_id}", subtitle, view_paths, dest_png, size)
        return section, entry_id, True, ""
    except Exception as exc:  # noqa: BLE001
        return section, entry_id, False, str(exc)
    finally:
        shutil.rmtree(work_dir, ignore_errors=True)


def main() -> None:
    parser = argparse.ArgumentParser(description="Render 6-view PNG contact sheets for all .bbmodel files")
    parser.add_argument("--size", type=int, default=256, help="Width/height of each view cell (default 256)")
    parser.add_argument("--workers", type=int, default=3, help="Concurrent model workers (default 3)")
    parser.add_argument("--section", choices=("all", "entities", "blocks", "items"), default="all")
    parser.add_argument("--cli", type=str, default=None, help="Override path to blockbench-mcp-headless cli.mjs")
    args = parser.parse_args()

    cli = Path(args.cli) if args.cli else _default_cli_path()
    if not cli.exists():
        print(f"ERROR: Headless renderer cli.mjs not found at {cli}", file=sys.stderr)
        print("Run one bbmodel_contact_sheet call via blockbench-headless MCP to bootstrap it.", file=sys.stderr)
        raise SystemExit(1)

    manifest_path = BBMODEL_DIR / "manifest.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    sections = ("entities", "blocks", "items") if args.section == "all" else (args.section,)

    jobs: List[Tuple[str, Dict[str, Any]]] = []
    for section in sections:
        for entry in manifest.get(section, []):
            jobs.append((section, entry))

    TMP_DIR.mkdir(parents=True, exist_ok=True)
    t0 = time.monotonic()
    ok = 0
    errors: List[str] = []

    try:
        with ThreadPoolExecutor(max_workers=max(1, args.workers)) as pool:
            futs = [pool.submit(_process_entry, cli, s, e, args.size, TMP_DIR) for s, e in jobs]
            for idx, fut in enumerate(as_completed(futs), 1):
                section, entry_id, success, err = fut.result()
                if success:
                    ok += 1
                    if idx % 10 == 0 or idx == len(jobs):
                        print(f"[{idx}/{len(jobs)}] ok={ok} err={len(errors)} elapsed={time.monotonic() - t0:.1f}s")
                else:
                    errors.append(f"{section}/{entry_id}: {err}")
                    print(f"[{idx}/{len(jobs)}] FAIL {section}/{entry_id}: {err}", file=sys.stderr)
    finally:
        shutil.rmtree(TMP_DIR, ignore_errors=True)

    print(f"Done: {ok}/{len(jobs)} contact sheets written to {OUT_DIR} in {time.monotonic() - t0:.1f}s")
    if errors:
        for e in errors[:20]:
            print(f"ERROR: {e}", file=sys.stderr)
        raise SystemExit(1)


if __name__ == "__main__":
    main()
