"""Python Asset Studios, visual regression, UV manifest, and asset audit MCP tools."""

from __future__ import annotations

import gzip
import json
import os
import re
import sys
import tempfile
from pathlib import Path
from typing import Any

import server as _s

__all__ = [
    "_run_studio_with_tests",
    "_build_studio_cli_args",
    "run_model_studio",
    "run_texture_studio",
    "run_art_pipeline",
    "run_particle_studio",
    "run_sound_studio",
    "inspect_sound_event",
    "audit_sound_masking",
    "run_codex_studio",
    "check_visual_regression",
    "check_structure_visual_regression",
    "run_structure_studio",
    "get_latest_structure_visual_smoke",
    "get_uv_manifest",
    "audit_mod_assets",
]


async def _run_studio_with_tests(
    result_key: str,
    build_args: list[str],
    tests_dir: str,
    *,
    check_only: bool,
    run_tests: bool,
    build_timeout_secs: int = 180,
) -> dict[str, Any]:
    """Run a Python asset studio script and optionally its unittest suite, invalidating cache on mutations."""
    if not check_only:
        _s._invalidate_cache()
    build_res = await _s._run_subprocess_async(build_args, timeout_secs=build_timeout_secs)
    out: dict[str, Any] = {result_key: build_res}
    if run_tests and build_res["ok"]:
        test_res = await _s._run_subprocess_async(
            [sys.executable, "-m", "unittest", "discover", "-s", tests_dir, "-v"],
            timeout_secs=120,
        )
        out["tests"] = test_res
        out["ok"] = build_res["ok"] and test_res["ok"]
    else:
        out["ok"] = build_res["ok"]
    return out


def _build_studio_cli_args(
    script_path: str,
    *,
    check_only: bool,
    export_extras: bool = False,
    extra_flags: list[str] | None = None,
    include_check_on_rebuild: bool = True,
) -> list[str]:
    """Assemble standard `--check` / `--all` / `--export-extras` flags for studio builders."""
    args = [sys.executable, script_path]
    if check_only or include_check_on_rebuild:
        args.append("--check")
    if not check_only:
        args.append("--all")
        if export_extras:
            args.append("--export-extras")
    if extra_flags:
        args.extend(extra_flags)
    return args


@_s._tool(tags={"studios"})
async def run_model_studio(check_only: bool = True, run_tests: bool = True) -> dict[str, Any]:
    """Run Mycelial Mind 3D Model Studio (emit or check EntityModels) and its unit tests.

    Args:
        check_only: If True, validates UV packing without overwriting Java files.
        run_tests: If True, also runs scripts/model_studio/tests.
    """
    args = _build_studio_cli_args(
        "scripts/model_studio/build_models.py",
        check_only=check_only,
        include_check_on_rebuild=False,
    )
    return await _run_studio_with_tests(
        "model_studio",
        args,
        "scripts/model_studio/tests",
        check_only=check_only,
        run_tests=run_tests,
        build_timeout_secs=120,
    )


@_s._tool(tags={"studios"})
async def run_texture_studio(
    check_only: bool = True,
    pbr: bool = True,
    export_extras: bool = False,
    run_tests: bool = True,
) -> dict[str, Any]:
    """Run Mycelial Mind HD Texture Studio and its unit tests.

    Args:
        check_only: If True, validates textures/LabPBR without regenerating files.
        pbr: Enable LabPBR 1.3 normal/specular generation & validation.
        export_extras: Export palettes and UV guides (used when check_only=False).
        run_tests: Also run scripts/texture_studio/tests.
    """
    args = _build_studio_cli_args(
        "scripts/texture_studio/build_textures.py",
        check_only=check_only,
        export_extras=export_extras,
        extra_flags=["--pbr"] if pbr else None,
    )
    return await _run_studio_with_tests(
        "texture_studio",
        args,
        "scripts/texture_studio/tests",
        check_only=check_only,
        run_tests=run_tests,
    )


@_s._tool(tags={"studios"})
async def run_art_pipeline(mode: str = "check") -> dict[str, Any]:
    """Run or audit the bidirectional P4 (Material Maker) <-> P5 (Blender Cycles) art pipeline.

    Args:
        mode: One of 'check' (CI-safe audit), 'status', 'bake_p4', 'bake_p5', or 'full'.
    """
    flag_map = {
        "check": "--check",
        "status": "--status",
        "bake_p4": "--bake-p4",
        "bake_p5": "--bake-p5",
        "full": "--full",
    }
    flag = flag_map.get(mode)
    if flag is None:
        return {"ok": False, "error": f"Invalid mode '{mode}'. Expected one of {sorted(flag_map)}."}
    return await _s._run_subprocess_async(
        [sys.executable, "scripts/texture_studio/art_pipeline.py", flag],
        cwd=_s.REPO_ROOT,
        timeout_secs=300,
    )


@_s._tool(tags={"studios"})
async def run_particle_studio(
    check_only: bool = True,
    export_extras: bool = False,
    run_tests: bool = True,
) -> dict[str, Any]:
    """Run Mycelial Mind procedural Particle Studio and its unit tests.

    Args:
        check_only: If True, validates sprites/descriptors/registry parity without regenerating.
        export_extras: Export the contact sheet and HTML gallery (used when check_only=False).
        run_tests: Also run scripts/particle_studio/tests.
    """
    args = _build_studio_cli_args(
        "scripts/particle_studio/build_particles.py",
        check_only=check_only,
        export_extras=export_extras,
    )
    return await _run_studio_with_tests(
        "particle_studio",
        args,
        "scripts/particle_studio/tests",
        check_only=check_only,
        run_tests=run_tests,
    )


@_s._tool(tags={"studios"})
async def run_sound_studio(
    check_only: bool = True,
    run_tests: bool = True,
    only: str | None = None,
    changed_only: bool = False,
    check_baseline: bool = False,
    update_baseline: bool = False,
) -> dict[str, Any]:
    """Run Mycelial Mind Procedural Sound Studio and its unit tests.

    Args:
        check_only: If True, validates .ogg headers, sounds.json, bilingual subtitles, and ModSounds.java without regenerating files.
        run_tests: Also run scripts/sound_studio/tests.
        only: Optional comma-separated sound_ids to synthesize incrementally (when check_only=False).
        changed_only: If True (and check_only=False), only rebuild sound events whose code, spec, IR, or AI stem changed.
        check_baseline: If True, verify acoustic metrics against exports/sound_baseline.json.
        update_baseline: If True (and check_only=False), update exports/sound_baseline.json.
    """
    args = [sys.executable, "scripts/sound_studio/build_sounds.py", "--check"]
    if not check_only:
        if only:
            cleaned = ",".join(s.strip() for s in only.split(",") if s.strip())
            if not re.fullmatch(r"[a-z0-9_,]+", cleaned):
                return {"ok": False, "studio": "sound_studio", "error": f"Invalid sound_id filter: {only}"}
            args.extend(["--only", cleaned])
        elif changed_only:
            args.append("--changed-only")
        else:
            args.append("--all")
        if update_baseline:
            args.append("--update-baseline")
    if check_baseline:
        args.append("--check-baseline")
    res = await _run_studio_with_tests(
        "sound_studio",
        args,
        "scripts/sound_studio/tests",
        check_only=check_only,
        run_tests=run_tests,
    )
    qr_path = _s.REPO_ROOT / "scripts" / "sound_studio" / "exports" / "sound_quality_report.json"
    if qr_path.is_file():
        try:
            qr_data = json.loads(qr_path.read_text(encoding="utf-8"))
            res["mean_organic_index"] = qr_data.get("mean_organic_index")
            res["mean_timbral_diversity"] = qr_data.get("mean_timbral_diversity")
            res["worst_correlation"] = qr_data.get("worst_correlation")
        except (OSError, json.JSONDecodeError):
            pass
    return res


@_s._tool(tags={"studios", "assets"})
def inspect_sound_event(sound_id: str) -> dict[str, Any]:
    """Inspect acoustic telemetry, IR room, AI stem, Ogg files, and baseline delta for a sound event."""
    sid = sound_id.strip()
    if not sid:
        return {"ok": False, "error": "sound_id must be non-empty"}
    exports_dir = _s.REPO_ROOT / "scripts" / "sound_studio" / "exports"
    manifest_path = exports_dir / "sound_manifest.json"
    qr_path = exports_dir / "sound_quality_report.json"
    baseline_path = exports_dir / "sound_baseline.json"
    if not manifest_path.is_file():
        return {"ok": False, "error": f"Missing manifest at {manifest_path}"}
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    entry = next((e for e in manifest.get("sounds", []) if e.get("sound_id") == sid), None)
    if entry is None:
        return {"ok": False, "error": f"Unknown sound_id '{sid}'", "total_events": len(manifest.get("sounds", []))}

    corr = entry.get("max_variant_corr", 0.0)
    if qr_path.is_file():
        qr = json.loads(qr_path.read_text(encoding="utf-8"))
        corr = qr.get("event_correlations", {}).get(sid, corr)

    base_entry = None
    delta: dict[str, float] | None = None
    if baseline_path.is_file():
        base = json.loads(baseline_path.read_text(encoding="utf-8"))
        base_entry = (base.get("events", {}) or {}).get(sid)
        if isinstance(base_entry, dict):
            m = entry.get("metrics", {})
            delta = {
                "active_rms_delta_db": round(float(m.get("active_rms_dbfs", 0.0)) - float(base_entry.get("active_rms_dbfs", 0.0)), 2),
                "lufs_delta": round(float(m.get("integrated_lufs", 0.0)) - float(base_entry.get("integrated_lufs", 0.0)), 2),
                "true_peak_delta_db": round(
                    float(m.get("true_peak_dbfs", m.get("peak_dbfs", 0.0))) - float(base_entry.get("true_peak_dbfs", 0.0)),
                    2,
                ),
                "centroid_delta_hz": round(float(m.get("spectral_centroid_hz", 0.0)) - float(base_entry.get("spectral_centroid_hz", 0.0)), 1),
            }

    m_dict = entry.get("metrics", {}) or {}
    return {
        "ok": True,
        "sound_id": sid,
        "category": entry.get("category"),
        "species": entry.get("species"),
        "loudness_group": entry.get("loudness_group"),
        "ir_space": entry.get("ir_space"),
        "ai_hybrid": bool(entry.get("ai_hybrid", False)),
        "stem_id": entry.get("stem_id", ""),
        "attenuation_distance": entry.get("attenuation_distance"),
        "files": entry.get("files", []),
        "max_variant_corr": corr,
        "timbral_diversity": entry.get("timbral_diversity", 0.0),
        "psychoacoustic_v4": {
            "short_term_lufs_max": m_dict.get("short_term_lufs_max"),
            "momentary_lufs_max": m_dict.get("momentary_lufs_max"),
            "lra_lu": m_dict.get("lra_lu"),
            "mud_ratio": m_dict.get("mud_ratio"),
            "harshness_ratio": m_dict.get("harshness_ratio"),
            "bark_peak_band": m_dict.get("bark_peak_band"),
            "bark_peak_hz": m_dict.get("bark_peak_hz"),
        },
        "metrics": m_dict,
        "baseline": base_entry,
        "baseline_delta": delta,
    }


@_s._tool(tags={"studios", "assets", "diagnostics"})
def audit_sound_masking(top_n: int = 12) -> dict[str, Any]:
    """Audit Bark 24-band concurrent spectral masking, headroom, EBU R128 LRA, timbral diversity & RTX stem QC."""
    exports_dir = _s.REPO_ROOT / "scripts" / "sound_studio" / "exports"
    qr_path = exports_dir / "sound_quality_report.json"
    manifest_path = exports_dir / "sound_manifest.json"
    if not qr_path.is_file():
        return {"ok": False, "error": f"Missing quality report at {qr_path}"}
    qr = json.loads(qr_path.read_text(encoding="utf-8"))
    masking = qr.get("psychoacoustic_masking")
    if not isinstance(masking, dict) and manifest_path.is_file():
        from scripts.sound_studio.metrics import audit_spectral_masking

        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        masking = audit_spectral_masking(manifest.get("sounds", []))
    masking = masking or {}
    limit = max(1, min(50, int(top_n)))
    top_pairs = list(masking.get("top_overlap_pairs", []))[:limit]
    stem_qc = qr.get("stem_qc_summary") or {}
    return {
        "ok": bool(masking.get("ok", False)) and bool(stem_qc.get("ok", True)) and bool(qr.get("ok", False)),
        "total_events": qr.get("total_events"),
        "total_ogg_files": qr.get("total_ogg_files"),
        "worst_correlation": qr.get("worst_correlation"),
        "mean_timbral_diversity": qr.get("mean_timbral_diversity"),
        "mean_organic_index": qr.get("mean_organic_index"),
        "max_true_peak_dbfs": qr.get("max_true_peak_dbfs"),
        "loop_seam_ok": qr.get("loop_seam_ok"),
        "stem_qc_summary": stem_qc,
        "bark_unmasking_applied": masking.get("bark_unmasking_applied", False),
        "unmasking_carve_bands_hz": masking.get("unmasking_carve_bands_hz", []),
        "beds_checked": masking.get("beds_checked", 0),
        "foregrounds_checked": masking.get("foregrounds_checked", 0),
        "pairs_evaluated": masking.get("pairs_evaluated", 0),
        "mean_bark_overlap": masking.get("mean_bark_overlap"),
        "mean_headroom_db": masking.get("mean_headroom_db"),
        "max_masking_risk": masking.get("max_masking_risk"),
        "high_risk_count": masking.get("high_risk_count", 0),
        "high_risk_pairs": masking.get("high_risk_pairs", []),
        "top_overlap_pairs": top_pairs,
    }


@_s._tool(tags={"studios"})
async def run_codex_studio(
    check_only: bool = True,
    report: bool = False,
    run_tests: bool = True,
) -> dict[str, Any]:
    """Run Mycelial Mind Codex Studio (10 chapters / 64 entries) and its unit tests.

    Args:
        check_only: If True, audits coverage, refs, recipe pairs, and page budgets without exporting files.
        report: If True, emits full JSON coverage report to stdout.
        run_tests: Also run scripts/codex_studio/tests.
    """
    args = _build_studio_cli_args(
        "scripts/codex_studio/build_codex.py",
        check_only=check_only,
        extra_flags=["--report"] if report else None,
    )
    return await _run_studio_with_tests(
        "codex_studio",
        args,
        "scripts/codex_studio/tests",
        check_only=check_only,
        run_tests=run_tests,
    )


@_s._tool(tags={"visual", "diagnostics"})
def check_visual_regression(
    baseline_path: str = "scripts/model_studio/exports/baseline_visual_smoke.png",
    current_path: str = "run/screenshots/visual_smoke_mobs.png",
    threshold_ssim: float = 0.90,
    include_diff_regions: bool = False,
    include_lpips: bool = False,
) -> dict[str, Any]:
    """Compare a current screenshot against the baseline using SSIM, 64-bit DCT pHash, and optional diff_regions/LPIPS."""
    from scripts.visual_regression import _load_gray, compute_diff_regions, compute_lpips, compute_phash, compute_ssim

    base_file = _s._resolve_repo_path(baseline_path)
    curr_file = _s._resolve_repo_path(current_path)
    if not base_file.is_file():
        return {"ok": False, "error": f"Baseline not found: {baseline_path}"}
    if not curr_file.is_file():
        return {"ok": False, "error": f"Current screenshot not found: {current_path}"}

    try:
        base_arr = _load_gray(str(base_file))
        curr_arr = _load_gray(str(curr_file), size=(base_arr.shape[1], base_arr.shape[0]))
        ssim = round(compute_ssim(base_arr, curr_arr), 4)
        phash_dist = (compute_phash(str(base_file)) ^ compute_phash(str(curr_file))).bit_count()
        out: dict[str, Any] = {
            "ok": ssim >= threshold_ssim,
            "ssim": ssim,
            "threshold_ssim": threshold_ssim,
            "phash_hamming_distance": phash_dist,
        }
        if include_diff_regions:
            out["diff_regions_count"] = len(compute_diff_regions(base_arr, curr_arr))
        if include_lpips:
            lpips_val = compute_lpips(str(base_file), str(curr_file))
            out["lpips"] = round(lpips_val, 4) if lpips_val is not None else None
        return out
    except (OSError, ValueError) as exc:
        return {"ok": False, "error": str(exc)}


@_s._tool(tags={"visual", "structures"})
async def check_structure_visual_regression(
    screenshot_dir: str = "",
    update_baseline: bool = False,
    require_baseline: bool = False,
    min_ssim: float = 0.90,
    max_hamming: int = 6,
    max_lpips: float = 0.35,
    timeout_secs: int = 120,
) -> dict[str, Any]:
    """Run scripts/structure_visual_check.py to validate structure smoke captures, update contact sheet, and run SSIM/pHash/LPIPS regression."""
    cmd = [
        sys.executable,
        "scripts/structure_visual_check.py",
        "--min-ssim",
        str(min_ssim),
        "--max-hamming",
        str(max_hamming),
        "--max-lpips",
        str(max_lpips),
    ]
    if screenshot_dir:
        resolved = _s._resolve_repo_path(screenshot_dir)
        cmd.extend(["--screenshot-dir", str(resolved)])
    if update_baseline:
        cmd.append("--update-baseline")
    if require_baseline:
        cmd.append("--require-baseline")
    res = await _s._run_subprocess_async(cmd, timeout_secs=timeout_secs)
    report_file = _s.REPO_ROOT / "artifacts" / "diagnostics" / "structures" / "structure-visual-smoke-latest.json"
    if report_file.is_file():
        try:
            res["report"] = json.loads(report_file.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            pass
    return res


@_s._tool(tags={"studios", "structures"})
async def run_structure_studio(timeout_secs: int = 120, check_only: bool = False) -> dict[str, Any]:
    """Build 6-connected structures, or compare generated NBT with the repository in check-only mode."""
    if not check_only:
        _s._invalidate_cache()
        return await _s._run_subprocess_async([sys.executable, "scripts/build_structures.py"], timeout_secs=timeout_secs)
    tmp_root = _s.REPO_ROOT / "artifacts" / "diagnostics" / ".tmp"
    tmp_root.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="mycelial-structures-", dir=str(tmp_root)) as temp_dir:
        generated = Path(temp_dir)
        result = await _s._run_subprocess_async(
            [sys.executable, "scripts/build_structures.py", "--output-dir", temp_dir], timeout_secs=timeout_secs
        )
        if not result["ok"]:
            return result
        source = _s.REPO_ROOT / "src/main/resources/data/mycelialmind/structure"
        generated_files = {path.relative_to(generated) for path in generated.rglob("*.nbt")}
        if not generated_files:
            result.update(ok=False, generated_count=0, differences=["No structures generated"])
            return result
        # Root-level templates are maintained separately from generated groups.
        source_files = {path.relative_to(source) for path in source.glob("*/**/*.nbt")}
        differences = sorted(str(path) for path in generated_files ^ source_files)
        for path in sorted(generated_files & source_files):
            try:
                if gzip.decompress((generated / path).read_bytes()) != gzip.decompress((source / path).read_bytes()):
                    differences.append(str(path))
            except (OSError, EOFError) as exc:
                differences.append(f"{path}: {exc}")
        result.update(ok=not differences, generated_count=len(generated_files), differences=differences)
        return result


@_s._tool(tags={"visual", "structures"})
def get_latest_structure_visual_smoke() -> dict[str, Any]:
    """Read artifacts/diagnostics/structures/structure-visual-smoke-latest.json for AI agent inspection."""
    report_file = _s.REPO_ROOT / "artifacts" / "diagnostics" / "structures" / "structure-visual-smoke-latest.json"
    if not report_file.is_file():
        return {"exists": False, "path": "artifacts/diagnostics/structures/structure-visual-smoke-latest.json"}
    try:
        data = json.loads(report_file.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        return {"exists": True, "ok": False, "path": "artifacts/diagnostics/structures/structure-visual-smoke-latest.json", "error": str(exc)}
    return {"exists": True, "ok": bool(data.get("ok", True)), "path": "artifacts/diagnostics/structures/structure-visual-smoke-latest.json", "report": data}


@_s._tool(tags={"studios"})
def get_uv_manifest(model_id: str = "") -> dict[str, Any]:
    """Summarize scripts/model_studio/exports/uv_manifest.json, or inspect a single model_id in detail."""
    manifest_file = _s.REPO_ROOT / "scripts" / "model_studio" / "exports" / "uv_manifest.json"
    if not manifest_file.is_file():
        return {"exists": False, "models": {}}
    try:
        data = json.loads(manifest_file.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        return {"exists": True, "ok": False, "error": str(exc), "models": {}}
    if model_id:
        if model_id not in data:
            return {"exists": True, "ok": False, "error": f"Unknown model_id '{model_id}'", "available": sorted(data)}
        return {"exists": True, "ok": True, "model_id": model_id, "manifest": data[model_id]}
    summary = {
        reg_id: {
            "class_name": info.get("class_name"),
            "tex_size": info.get("tex_size"),
            "palettes": info.get("palettes", []),
            "cube_count": len(info.get("cubes", [])),
        }
        for reg_id, info in data.items()
    }
    return {"exists": True, "ok": True, "count": len(summary), "models": summary}


@_s._tool(tags={"studios", "diagnostics"})
def audit_mod_assets() -> dict[str, Any]:
    """Cross-check lang parity (en_us vs es_es), static Java/subtitle key references, blockstates/sounds, and UV sync."""
    cached = _s._cache_get("audit_mod_assets")
    if cached is not None:
        return cached
    assets_root = _s.RESOURCES_ROOT / "assets" / "mycelialmind"
    lang_dir = assets_root / "lang"
    en_path = lang_dir / "en_us.json"
    es_path = lang_dir / "es_es.json"
    sounds_path = assets_root / "sounds.json"
    sounds_data: dict[str, Any] = {}
    if sounds_path.is_file():
        try:
            loaded_sounds = json.loads(sounds_path.read_text(encoding="utf-8"))
            if isinstance(loaded_sounds, dict):
                sounds_data = loaded_sounds
        except (OSError, json.JSONDecodeError):
            sounds_data = {}
    sounds_json_count = len(sounds_data)
    sounds_dir = assets_root / "sounds"
    ogg_rel_set: set[str] = set()
    if sounds_dir.is_dir():
        sounds_prefix_len = len(str(sounds_dir)) + 1
        for ogg_path in _s._iter_scandir_files(sounds_dir, suffix=".ogg"):
            ogg_rel_set.add(str(ogg_path)[sounds_prefix_len:-4].replace("\\", "/"))
    ogg_files_count = len(ogg_rel_set)
    missing_sound_files: list[str] = []
    vanilla_event_redirects: list[str] = []
    for evt_id, evt_def in sounds_data.items():
        if not isinstance(evt_def, dict):
            missing_sound_files.append(str(evt_id))
            continue
        for s_entry in evt_def.get("sounds", []):
            if isinstance(s_entry, dict):
                if s_entry.get("type") == "event":
                    vanilla_event_redirects.append(str(evt_id))
                    continue
                s_name = s_entry.get("name", "")
            else:
                s_name = str(s_entry)
            if ":" in s_name:
                ns, rel = s_name.split(":", 1)
                if ns != "mycelialmind":
                    vanilla_event_redirects.append(str(evt_id))
                    continue
                ogg_rel = rel
            else:
                ogg_rel = s_name
            if ogg_rel not in ogg_rel_set:
                missing_sound_files.append(f"{evt_id}:{ogg_rel}.ogg")

    referenced_keys = {
        v["subtitle"]
        for v in sounds_data.values()
        if isinstance(v, dict) and isinstance(v.get("subtitle"), str) and v["subtitle"]
    }
    src_java_root = _s.REPO_ROOT / "src" / "main" / "java"
    for java_file in _s._iter_scandir_files(src_java_root, suffix=".java"):
        try:
            java_text = java_file.read_text(encoding="utf-8", errors="replace")
        except OSError:
            continue
        if "Component.translatable" not in java_text:
            continue
        for key in _s._TRANS_RE.findall(java_text):
            if not key.endswith("."):
                referenced_keys.add(key)

    lang_report: dict[str, Any] = {"ok": False}
    if en_path.is_file() and es_path.is_file():
        try:
            en_keys = set(json.loads(en_path.read_text(encoding="utf-8")).keys())
            es_keys = set(json.loads(es_path.read_text(encoding="utf-8")).keys())
            missing_in_es = sorted(en_keys - es_keys)
            missing_in_en = sorted(es_keys - en_keys)
            missing_refs = sorted(referenced_keys - en_keys)
            lang_report = {
                "ok": not missing_in_es and not missing_in_en and not missing_refs,
                "en_count": len(en_keys),
                "es_count": len(es_keys),
                "missing_in_es": missing_in_es,
                "missing_in_en": missing_in_en,
                "referenced_keys_count": len(referenced_keys),
                "missing_referenced_keys": missing_refs,
            }
        except json.JSONDecodeError as exc:
            lang_report = {"ok": False, "error": str(exc)}

    tex_dir = assets_root / "textures"
    tex_counts = {"block": 0, "item": 0, "entity": 0, "models": 0, "model_atlas": 0}
    pbr_counts: dict[str, int] = {"normal_n": 0, "specular_s": 0, "emissive": 0, "mcmeta": 0}
    if tex_dir.is_dir():
        tex_prefix_len = len(str(tex_dir)) + 1
        for tex_path in _s._iter_scandir_files(tex_dir):
            name = tex_path.name
            if name.endswith(".png"):
                top_cat = str(tex_path)[tex_prefix_len:].replace("\\", "/").split("/", 1)[0]
                if top_cat in tex_counts:
                    tex_counts[top_cat] += 1
                if name.endswith("_n.png"):
                    pbr_counts["normal_n"] += 1
                elif name.endswith("_s.png"):
                    pbr_counts["specular_s"] += 1
                elif name.endswith("_emissive.png"):
                    pbr_counts["emissive"] += 1
            elif name.endswith(".png.mcmeta"):
                pbr_counts["mcmeta"] += 1

    generated_assets_root = _s.GENERATED_ROOT / "assets" / "mycelialmind"
    asset_roots = [root for root in (assets_root, generated_assets_root) if root.is_dir()]
    model_json_counts = {
        "block": len({
            e.name
            for root in asset_roots
            if (root / "models" / "block").is_dir()
            for e in os.scandir(root / "models" / "block")
            if e.name.endswith(".json") and e.is_file(follow_symlinks=False)
        }),
        "item": len({
            e.name
            for root in asset_roots
            if (root / "models" / "item").is_dir()
            for e in os.scandir(root / "models" / "item")
            if e.name.endswith(".json") and e.is_file(follow_symlinks=False)
        }),
    }
    blockstates_count = len({
        e.name
        for root in asset_roots
        if (root / "blockstates").is_dir()
        for e in os.scandir(root / "blockstates")
        if e.name.endswith(".json") and e.is_file(follow_symlinks=False)
    })

    uv_info = get_uv_manifest()
    uv_models = set(uv_info.get("models", {}).keys()) if uv_info.get("ok") else set()
    reg_entities = set(_s.get_registered_content().get("ModEntities", []))
    entities_without_uv = sorted(
        e
        for e in reg_entities
        if e not in uv_models
        and e not in ("acid_spit", "neutralizing_spore", "purifier_grenade", "hyphal_vein")
    )

    particles_dir = assets_root / "particles"
    particle_tex_dir = assets_root / "textures" / "particle"
    registered_particles = _s.get_registered_content().get("ModParticles", [])
    particle_json_count = (
        sum(1 for e in os.scandir(particles_dir) if e.name.endswith(".json") and e.is_file(follow_symlinks=False))
        if particles_dir.is_dir() else 0
    )
    particle_texture_count = (
        sum(1 for e in os.scandir(particle_tex_dir) if e.name.endswith(".png") and e.is_file(follow_symlinks=False))
        if particle_tex_dir.is_dir() else 0
    )
    missing_particle_assets: list[str] = []
    for particle_id in registered_particles:
        descriptor = particles_dir / f"{particle_id}.json"
        if not descriptor.is_file():
            missing_particle_assets.append(f"{particle_id}:json")
            continue
        try:
            payload = json.loads(descriptor.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            missing_particle_assets.append(f"{particle_id}:invalid-json")
            continue
        textures = payload.get("textures", []) if isinstance(payload, dict) else []
        if not textures:
            missing_particle_assets.append(f"{particle_id}:no-textures")
        for texture in textures:
            name = texture.split(":", 1)[1] if isinstance(texture, str) and ":" in texture else None
            if not name or not (particle_tex_dir / f"{name}.png").is_file():
                missing_particle_assets.append(f"{particle_id}:{texture}")
    vanilla_particle_hits = 0
    for java_file in _s._iter_scandir_files(src_java_root, suffix=".java"):
        try:
            java_text = java_file.read_text(encoding="utf-8", errors="replace")
        except OSError:
            continue
        vanilla_particle_hits += java_text.count("ParticleTypes.")
        vanilla_particle_hits += java_text.count("new DustParticleOptions")
    particle_manifest = _s.REPO_ROOT / "scripts" / "particle_studio" / "exports" / "particle_manifest.json"
    particle_studio_ok = particle_manifest.is_file()

    qr_path = _s.REPO_ROOT / "scripts" / "sound_studio" / "exports" / "sound_quality_report.json"
    audio_quality_ok = False
    if qr_path.is_file():
        try:
            qr_data = json.loads(qr_path.read_text(encoding="utf-8"))
            audio_quality_ok = bool(qr_data.get("ok"))
        except (OSError, json.JSONDecodeError):
            audio_quality_ok = False

    bb_root = _s.REPO_ROOT / "scripts" / "model_studio" / "exports" / "blockbench"
    bb_entities = sorted(p for p in bb_root.glob("*.bbmodel")) if bb_root.is_dir() else []
    bb_blocks = sorted(p for p in (bb_root / "blocks").glob("*.bbmodel")) if (bb_root / "blocks").is_dir() else []
    bb_items = sorted(p for p in (bb_root / "items").glob("*.bbmodel")) if (bb_root / "items").is_dir() else []
    missing_blockbench_exports: list[str] = []
    for bb_file in bb_blocks:
        if not any((root / "models" / "block" / f"{bb_file.stem}.json").is_file() for root in asset_roots):
            missing_blockbench_exports.append(f"block:{bb_file.stem}")
    for bb_file in bb_items:
        if not any((root / "models" / "item" / f"{bb_file.stem}.json").is_file() for root in asset_roots):
            missing_blockbench_exports.append(f"item:{bb_file.stem}")
    blockbench_bbmodel_counts = {
        "entities": len(bb_entities),
        "blocks": len(bb_blocks),
        "items": len(bb_items),
        "total": len(bb_entities) + len(bb_blocks) + len(bb_items),
    }

    return _s._cache_set(
        "audit_mod_assets",
        {
            "ok": (
                bool(lang_report.get("ok"))
                and not entities_without_uv
                and sounds_json_count > 0
                and not missing_sound_files
                and not vanilla_event_redirects
                and audio_quality_ok
                and not missing_particle_assets
                and vanilla_particle_hits == 0
                and particle_json_count >= 30
                and len(registered_particles) >= 30
                and not missing_blockbench_exports
            ),
            "lang": lang_report,
            "texture_counts": tex_counts,
            "pbr_counts": pbr_counts,
            "model_json_counts": model_json_counts,
            "blockbench_bbmodel_counts": blockbench_bbmodel_counts,
            "missing_blockbench_exports": missing_blockbench_exports,
            "blockstates_count": blockstates_count,
            "sounds_json_count": sounds_json_count,
            "ogg_files_count": ogg_files_count,
            "missing_sound_files": missing_sound_files,
            "vanilla_event_redirects": len(vanilla_event_redirects),
            "audio_quality_ok": audio_quality_ok,
            "uv_model_count": len(uv_models),
            "entities_without_uv": entities_without_uv,
            "particle_count": len(registered_particles),
            "particles_json_count": particle_json_count,
            "particle_texture_count": particle_texture_count,
            "missing_particle_assets": missing_particle_assets,
            "vanilla_particle_hits": vanilla_particle_hits,
            "particle_studio_ok": particle_studio_ok,
        },
    )
