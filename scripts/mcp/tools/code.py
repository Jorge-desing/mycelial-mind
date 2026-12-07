"""Source discovery, registries, Hive AI/Colony overview, Mixins, tests, and config MCP tools."""

from __future__ import annotations

import json
import re
from pathlib import Path
from typing import Any

import server as _s

__all__ = [
    "list_mod_sources",
    "search_mod_code",
    "read_mod_file",
    "get_registered_content",
    "list_gametests",
    "get_hive_ai_overview",
    "get_mixin_overview",
    "list_datapack_content",
    "list_unit_tests",
    "list_jmh_benchmarks",
    "get_gradle_config",
]


@_s._tool(tags={"code"})
def list_mod_sources(subdir: str = "", scope: str = "java") -> dict[str, Any]:
    """List relative file paths in the mod's Java sources, resources, or scripts.

    Args:
        subdir: Optional subdirectory filter (e.g. 'hive', 'entity', 'client/model').
        scope: One of 'java', 'resources', or 'scripts'.
    """
    roots = {
        "java": _s.JAVA_SRC_ROOT,
        "resources": _s.RESOURCES_ROOT,
        "scripts": _s.REPO_ROOT / "scripts",
    }
    if scope not in roots:
        raise ValueError(f"Invalid scope '{scope}'. Expected one of: {sorted(roots)}")
    base = roots[scope]
    target = (base / subdir).resolve() if subdir else base
    if target != base and base not in target.parents:
        raise ValueError(f"Subdir escapes scope root: {subdir}")
    if not target.exists():
        return {"scope": scope, "subdir": subdir, "count": 0, "files": []}
    files = [
        p.relative_to(_s.REPO_ROOT).as_posix()
        for p in _s._iter_scandir_files(target, skip_dirs=_s._SKIP_SEARCH_DIRS)
    ]
    return {"scope": scope, "subdir": subdir, "count": len(files), "files": files}


@_s._tool(tags={"code"})
def search_mod_code(
    pattern: str,
    scope: str = "src",
    file_ext: str = ".java",
    max_results: int = 50,
    ignore_case: bool = False,
) -> dict[str, Any]:
    """Search repository source files with a regex pattern.

    Args:
        pattern: Regular expression to search for.
        scope: Relative directory under repo root (default 'src').
        file_ext: File extension filter (e.g. '.java', '.json', '.py', or '' for all).
        max_results: Maximum matching lines to return.
        ignore_case: Whether to match case-insensitively.
    """
    root = _s._resolve_repo_path(scope)
    if not root.exists():
        return {"ok": True, "pattern": pattern, "count": 0, "truncated": False, "matches": []}
    flags = re.IGNORECASE if ignore_case else 0
    try:
        compiled = re.compile(pattern, flags)
    except re.error as exc:
        return {"ok": False, "pattern": pattern, "count": 0, "truncated": False, "matches": [], "error": f"Invalid regex: {exc}"}
    matches: list[dict[str, Any]] = []

    for path in _s._iter_scandir_files(root, skip_dirs=_s._SKIP_SEARCH_DIRS, suffix=file_ext):
        try:
            text = path.read_text(encoding="utf-8", errors="replace")
        except OSError:
            continue
        rel = path.relative_to(_s.REPO_ROOT).as_posix()
        for lineno, line in enumerate(text.splitlines(), start=1):
            if compiled.search(line):
                matches.append({"file": rel, "line": lineno, "text": line.strip()})
                if len(matches) >= max_results:
                    return {
                        "ok": True,
                        "pattern": pattern,
                        "count": len(matches),
                        "truncated": True,
                        "matches": matches,
                    }
    return {
        "ok": True,
        "pattern": pattern,
        "count": len(matches),
        "truncated": False,
        "matches": matches,
    }


@_s._tool(tags={"code"})
def read_mod_file(relative_path: str, start_line: int = 1, end_line: int = 200) -> dict[str, Any]:
    """Read a slice of a repository file with line numbers.

    Args:
        relative_path: Path relative to the repository root.
        start_line: 1-based inclusive start line.
        end_line: 1-based inclusive end line.
    """
    target = _s._resolve_repo_path(relative_path)
    if not target.is_file():
        return {"ok": False, "path": relative_path, "error": f"File not found: {relative_path}"}
    lines = target.read_text(encoding="utf-8", errors="replace").splitlines()
    start_idx = max(0, start_line - 1)
    requested_end = min(len(lines), max(start_idx, end_line))
    max_window = 400
    end_idx = min(requested_end, start_idx + max_window)
    numbered = [f"{i + 1}: {lines[i]}" for i in range(start_idx, end_idx)]
    return {
        "ok": True,
        "path": relative_path,
        "start_line": start_idx + 1,
        "end_line": end_idx,
        "total_lines": len(lines),
        "truncated": end_idx < requested_end,
        "content": "\n".join(numbered),
    }


@_s._tool(tags={"code", "registry"})
def get_registered_content() -> dict[str, list[str]]:
    """Extract registered block, item, entity, block-entity, data-component, and feature IDs from registry/*.java."""
    cached = _s._cache_get("registered_content")
    if cached is not None:
        return cached
    results: dict[str, list[str]] = {}
    if not _s.REGISTRY_DIR.is_dir():
        return results
    for java_file in sorted(_s.REGISTRY_DIR.glob("Mod*.java")):
        text = java_file.read_text(encoding="utf-8", errors="replace")
        ids = sorted(set(_s._REG_ID_RE.findall(text)))
        results[java_file.stem] = ids
    return _s._cache_set("registered_content", results)


@_s._tool(tags={"code", "gradle"})
def list_gametests(batch_filter: str = "") -> dict[str, Any]:
    """List @GameTest methods in src/main/java/**/*.java with class, file, line, batch, and template."""
    cache_key = f"gametests:{batch_filter}"
    cached = _s._cache_get(cache_key)
    if cached is not None:
        return cached
    tests: list[dict[str, Any]] = []
    batches: set[str] = set()
    for java_file in _s._iter_scandir_files(_s.JAVA_SRC_ROOT, suffix=".java"):
        text = java_file.read_text(encoding="utf-8", errors="replace")
        if "@GameTest" not in text:
            continue
        rel = java_file.relative_to(_s.REPO_ROOT).as_posix()
        class_name = java_file.stem
        for ann in _s._GAMETEST_RE.finditer(text):
            args_str = ann.group(1) or ""
            b_m = _s._BATCH_RE.search(args_str)
            t_m = _s._TMPL_RE.search(args_str)
            m = _s._GAMETEST_METHOD_RE.search(text, ann.end())
            if not m:
                continue
            entry = {
                "name": m.group(1),
                "class": class_name,
                "file": rel,
                "line": text.count("\n", 0, m.start()) + 1,
                "batch": b_m.group(1) if b_m else "defaultBatch",
                "template": t_m.group(1) if t_m else "",
            }
            if not batch_filter or entry["batch"] == batch_filter:
                tests.append(entry)
                batches.add(entry["batch"])
    return _s._cache_set(cache_key, {"count": len(tests), "batch_count": len(batches), "tests": tests})


@_s._tool(tags={"code", "hive"})
def get_hive_ai_overview() -> dict[str, Any]:
    """Summarize Mycelial Mind Hive AI and Sovereign Colony subsystems, enum constants, and HiveBrain memory types."""
    cached = _s._cache_get("hive_ai_overview")
    if cached is not None:
        return cached
    enums: dict[str, list[str]] = {}
    for enum_name in (
        "StimulusType",
        "AdaptationTrait",
        "EvolutionRank",
        "HiveSynergy",
        "HiveDoctrine",
        "HiveOrder",
        "HiveProgressionTier",
        "HiveStrain",
        "PlayerHabit",
        "SwarmRole",
    ):
        path = _s.JAVA_SRC_ROOT / "hive" / f"{enum_name}.java"
        if path.is_file():
            enums[enum_name] = _s._parse_java_enum_constants(path, enum_name)
    for file_name, enum_name in (
        ("HiveCognitiveBandwidth", "CognitiveTier"),
        ("HiveCampaignDirector", "HiveCampaignOperation"),
    ):
        path = _s.JAVA_SRC_ROOT / "hive" / f"{file_name}.java"
        if path.is_file():
            enums[enum_name] = _s._parse_java_enum_constants(path, enum_name)

    colony_enums: dict[str, list[str]] = {}
    for enum_name in (
        "SymbiontCaste",
        "SymbiontRank",
        "SymbiontTemperament",
        "SovereignTrait",
        "ColonyReconstructionStatus",
    ):
        path = _s.JAVA_SRC_ROOT / "colony" / f"{enum_name}.java"
        if path.is_file():
            colony_enums[enum_name] = _s._parse_java_enum_constants(path, enum_name)

    brain_core_enums: dict[str, list[str]] = {}
    for file_name, enum_name in (
        ("HiveResourceChannel", "HiveResourceChannel"),
        ("HiveBrainSignal", "SignalType"),
        ("HiveBrainTrace", "EventKind"),
        ("HiveSensoryCortex", "Modality"),
        ("HiveSynapticWeights", "TacticalAxis"),
        ("HiveTacticalPlanner", "PlanId"),
        ("HiveSquadBlackboard", "SquadTacticalRole"),
        ("HiveHtnTask", "SyncKind"),
    ):
        path = _s.JAVA_SRC_ROOT / "entity" / "ai" / "brain" / "core" / f"{file_name}.java"
        if path.is_file():
            brain_core_enums[enum_name] = _s._parse_java_enum_constants(path, enum_name)

    hive_files = [
        p.relative_to(_s.REPO_ROOT).as_posix()
        for p in sorted((_s.JAVA_SRC_ROOT / "hive").glob("*.java"))
    ] if (_s.JAVA_SRC_ROOT / "hive").is_dir() else []
    colony_files = [
        p.relative_to(_s.REPO_ROOT).as_posix()
        for p in sorted((_s.JAVA_SRC_ROOT / "colony").glob("*.java"))
    ] if (_s.JAVA_SRC_ROOT / "colony").is_dir() else []
    ai_files = [
        p.relative_to(_s.REPO_ROOT).as_posix()
        for p in sorted((_s.JAVA_SRC_ROOT / "entity" / "ai").rglob("*.java"))
    ] if (_s.JAVA_SRC_ROOT / "entity" / "ai").is_dir() else []
    brain_files_count = sum(1 for p in ai_files if "/entity/ai/brain/" in p)
    perf_dir = _s.JAVA_SRC_ROOT / "util" / "perf"
    perf_primitives = [
        p.stem
        for p in sorted(perf_dir.glob("*.java"))
    ] if perf_dir.is_dir() else []
    mem_types = _s.get_registered_content().get("ModMemoryTypes", [])
    return _s._cache_set(
        "hive_ai_overview",
        {
            "ok": True,
            "hive_files": hive_files,
            "colony_files": colony_files,
            "ai_files": ai_files,
            "brain_files_count": brain_files_count,
            "perf_primitives_count": len(perf_primitives),
            "perf_primitives": perf_primitives,
            "enums": enums,
            "colony_enums": colony_enums,
            "brain_core_enums": brain_core_enums,
            "memory_types": mem_types,
        },
    )


@_s._tool(tags={"code", "diagnostics"})
def get_mixin_overview() -> dict[str, Any]:
    """Audit mycelialmind.mixins.json parity against mixin/**/*.java, annotation counts, and neoforge.mods.toml wiring."""
    cached = _s._cache_get("mixin_overview")
    if cached is not None:
        return cached

    config_path = _s.RESOURCES_ROOT / "mycelialmind.mixins.json"
    if not config_path.is_file():
        return {"ok": False, "error": f"Missing {config_path.relative_to(_s.REPO_ROOT).as_posix()}"}

    try:
        cfg = json.loads(config_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        return {"ok": False, "error": f"Invalid mycelialmind.mixins.json: {exc}"}

    common_entries = list(cfg.get("mixins") or [])
    client_entries = list(cfg.get("client") or [])
    declared_entries = set(common_entries) | set(client_entries)

    mixin_root = _s.JAVA_SRC_ROOT / "mixin"
    actual_entries: set[str] = set()
    annotation_names = (
        "@Mixin",
        "@ModifyReturnValue",
        "@WrapOperation",
        "@Inject",
        "@Redirect",
        "@Accessor",
        "@Invoker",
    )
    annotation_counts = {name: 0 for name in annotation_names}
    for java_file in _s._iter_scandir_files(mixin_root, suffix=".java"):
        rel_mixin = java_file.relative_to(mixin_root).with_suffix("").as_posix()
        actual_entries.add(rel_mixin.replace("/", "."))
        text = java_file.read_text(encoding="utf-8", errors="replace")
        for ann in annotation_names:
            annotation_counts[ann] += len(re.findall(rf"(?<!\w){re.escape(ann)}(?!\w)", text))

    missing_files = sorted(declared_entries - actual_entries)
    unlisted_files = sorted(actual_entries - declared_entries)

    mods_toml_path = _s.REPO_ROOT / "src" / "main" / "templates" / "META-INF" / "neoforge.mods.toml"
    mods_toml_enabled = False
    if mods_toml_path.is_file():
        for raw_line in mods_toml_path.read_text(encoding="utf-8", errors="replace").splitlines():
            stripped = raw_line.strip()
            if stripped.startswith("#"):
                continue
            if stripped == "[[mixins]]":
                mods_toml_enabled = True
                break

    ok = not missing_files and not unlisted_files and mods_toml_enabled
    return _s._cache_set(
        "mixin_overview",
        {
            "ok": ok,
            "config_path": config_path.relative_to(_s.REPO_ROOT).as_posix(),
            "min_version": cfg.get("minVersion", ""),
            "compatibility_level": cfg.get("compatibilityLevel", ""),
            "package": cfg.get("package", ""),
            "common_count": len(common_entries),
            "client_count": len(client_entries),
            "total_count": len(common_entries) + len(client_entries),
            "common_entries": common_entries,
            "client_entries": client_entries,
            "missing_files": missing_files,
            "unlisted_files": unlisted_files,
            "annotation_counts": annotation_counts,
            "mods_toml_enabled": mods_toml_enabled,
        },
    )


@_s._tool(tags={"code", "registry"})
def list_datapack_content() -> dict[str, Any]:
    """Summarize data/mycelialmind/ datapack files and external namespaces across main and generated resources."""
    cached = _s._cache_get("datapack_content")
    if cached is not None:
        return cached
    data_bases = [base / "data" for base in (_s.RESOURCES_ROOT, _s.GENERATED_ROOT) if (base / "data").is_dir()]
    if not data_bases:
        return {"ok": False, "total": 0, "categories": {}, "external_total": 0, "external_namespaces": {}}
    categories: dict[str, list[str]] = {}
    seen_rel: set[str] = set()
    external_namespaces: dict[str, list[str]] = {}
    seen_ext: dict[str, set[str]] = {}
    for data_base in data_bases:
        data_root = data_base / "mycelialmind"
        if data_root.is_dir():
            for path in _s._iter_scandir_files(data_root):
                rel = path.relative_to(data_root).as_posix()
                if rel in seen_rel:
                    continue
                seen_rel.add(rel)
                parts = rel.split("/")
                cat = f"{parts[0]}/{parts[1]}" if parts[0] == "worldgen" and len(parts) > 1 else parts[0]
                categories.setdefault(cat, []).append(rel)
        for ns_dir in sorted(p for p in data_base.iterdir() if p.is_dir() and p.name != "mycelialmind"):
            ext_seen = seen_ext.setdefault(ns_dir.name, set())
            for p in _s._iter_scandir_files(ns_dir):
                rel = p.relative_to(ns_dir).as_posix()
                if rel not in ext_seen:
                    ext_seen.add(rel)
                    external_namespaces.setdefault(ns_dir.name, []).append(rel)
    categories = {k: sorted(v) for k, v in sorted(categories.items())}
    external_namespaces = {k: sorted(v) for k, v in sorted(external_namespaces.items())}
    total = sum(len(v) for v in categories.values())
    external_total = sum(len(v) for v in external_namespaces.values())
    return _s._cache_set(
        "datapack_content",
        {
            "ok": True,
            "total": total,
            "counts": {k: len(v) for k, v in categories.items()},
            "categories": categories,
            "external_total": external_total,
            "external_counts": {k: len(v) for k, v in external_namespaces.items()},
            "external_namespaces": external_namespaces,
        },
    )


@_s._tool(tags={"code", "gradle"})
def list_unit_tests(suite_filter: str = "") -> dict[str, Any]:
    """List all JUnit 6 @Test methods in src/test/java/**/*.java, optionally filtered by suite/file name."""
    cached = _s._cache_get("unit_tests")
    if cached is None:
        test_root = _s.REPO_ROOT / "src" / "test" / "java"
        tests: list[dict[str, Any]] = []
        for java_file in _s._iter_scandir_files(test_root, suffix=".java"):
            text = java_file.read_text(encoding="utf-8", errors="replace")
            if "@Test" not in text:
                continue
            lines = text.splitlines()
            rel = java_file.relative_to(_s.REPO_ROOT).as_posix()
            pending = False
            for idx, line in enumerate(lines, start=1):
                if _s._UNIT_ANN_RE.search(line):
                    pending = True
                    continue
                if pending:
                    m = _s._UNIT_METHOD_RE.search(line)
                    if m:
                        tests.append({"name": m.group(1), "file": rel, "line": idx})
                        pending = False
        cached = _s._cache_set(
            "unit_tests",
            {
                "ok": True,
                "count": len(tests),
                "suites": sorted({t["file"].rsplit("/", 1)[-1] for t in tests}),
                "tests": tests,
            },
        )
    if suite_filter:
        needle = suite_filter.strip().lower()
        filtered = [t for t in cached["tests"] if needle in t["file"].lower()]
        return {
            "ok": True,
            "suite_filter": suite_filter,
            "count": len(filtered),
            "suites": sorted({t["file"].rsplit("/", 1)[-1] for t in filtered}),
            "tests": filtered,
        }
    return cached


@_s._tool(tags={"code", "gradle"})
def list_jmh_benchmarks() -> dict[str, Any]:
    """List JMH @Benchmark methods and @Param dimensions under src/jmh/java/**/*.java."""
    cached = _s._cache_get("jmh_benchmarks")
    if cached is not None:
        return cached
    jmh_root = _s.REPO_ROOT / "src" / "jmh" / "java"
    benchmarks: list[dict[str, Any]] = []
    total_methods = 0
    if jmh_root.is_dir():
        for java_file in sorted(_s._iter_scandir_files(jmh_root, suffix=".java")):
            text = java_file.read_text(encoding="utf-8", errors="replace")
            if "@Benchmark" not in text:
                continue
            rel = java_file.relative_to(_s.REPO_ROOT).as_posix()
            cls_match = re.search(r"\bclass\s+([A-Za-z0-9_]+)", text)
            cls_name = cls_match.group(1) if cls_match else java_file.stem
            params: list[dict[str, Any]] = []
            for raw_vals, field_name in _s._JMH_PARAM_RE.findall(text):
                vals = re.findall(r'"([^"]*)"', raw_vals)
                if not vals:
                    vals = [item.strip() for item in raw_vals.split(",") if item.strip()]
                params.append({"name": field_name, "values": vals})
            methods: list[dict[str, Any]] = []
            pending = False
            for idx, line in enumerate(text.splitlines(), start=1):
                stripped = line.strip()
                if stripped.startswith(("//", "/*", "*")):
                    continue
                ann_match = _s._JMH_ANN_RE.search(line)
                candidate = line
                if ann_match:
                    pending = True
                    candidate = line[ann_match.end():]
                if pending:
                    if not ann_match and stripped.startswith("@"):
                        continue
                    m = _s._JMH_METHOD_RE.search(candidate)
                    if m:
                        methods.append({"name": m.group(1), "line": idx})
                        pending = False
            total_methods += len(methods)
            benchmarks.append(
                {
                    "class": cls_name,
                    "file": rel,
                    "method_count": len(methods),
                    "methods": methods,
                    "params": params,
                }
            )
    return _s._cache_set(
        "jmh_benchmarks",
        {
            "ok": True,
            "count": total_methods,
            "benchmarks_count": len(benchmarks),
            "benchmarks": benchmarks,
        },
    )


@_s._tool(tags={"code", "gradle"})
def get_gradle_config() -> dict[str, Any]:
    """Read key-value properties from gradle.properties (versions, mod metadata, memory)."""
    cached = _s._cache_get("gradle_config")
    if cached is not None:
        return cached
    props_file = _s.REPO_ROOT / "gradle.properties"
    if not props_file.is_file():
        return {"exists": False, "properties": {}}
    props: dict[str, str] = {}
    for line in props_file.read_text(encoding="utf-8", errors="replace").splitlines():
        stripped = line.strip()
        if not stripped or stripped.startswith("#") or "=" not in stripped:
            continue
        k, v = stripped.split("=", 1)
        props[k.strip()] = v.strip()
    return _s._cache_set("gradle_config", {"exists": True, "properties": props})
