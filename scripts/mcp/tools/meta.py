"""Meta, observability, skills, anti-drift, and snapshot MCP tools."""

from __future__ import annotations

import asyncio
import contextlib
import inspect
import io
import os
import re
import sys
import time
from pathlib import Path
from typing import Any, Callable

import server as _s

__all__ = [
    "_PREFLIGHT_ROUTE_RULES",
    "_JAVA_FILTER_ROUTE_RULES",
    "_extract_dirty_rel_path",
    "_infer_java_test_filters",
    "_extract_memory_summary",
    "get_memory_tail",
    "search_memory",
    "validate_skills",
    "list_skills",
    "get_skill_guide",
    "route_skills",
    "run_modding_dod",
    "run_worldgen_dod",
    "run_testing_dod",
    "run_commands_dod",
    "run_imagegen_dod",
    "run_skill_dod",
    "audit_codemode_sync",
    "run_deslop_check",
    "run_preflight_audit",
    "get_bridge_health",
    "get_repo_status",
    "run_bridge_self_tests",
    "list_tool_tags",
    "get_bridge_metrics",
    "clear_bridge_cache",
    "capture_audit_snapshot",
    "diff_audit_snapshots",
]

_PREFLIGHT_ROUTE_RULES: tuple[tuple[tuple[str, ...], tuple[str, ...]], ...] = (
    (("scripts/model_studio/", "assets/mycelialmind/models/", "entity/model/"), ("model_studio",)),
    (("scripts/texture_studio/", "assets/mycelialmind/textures/"), ("texture_studio",)),
    (("scripts/particle_studio/", "assets/mycelialmind/particles/", "client/particle/"), ("particle_studio",)),
    (("scripts/sound_studio/", "assets/mycelialmind/sounds"), ("sound_studio", "sound_masking")),
    (("scripts/codex_studio/", "modonomicon"), ("codex_studio",)),
    (("scripts/build_structures.py", "data/mycelialmind/structure"), ("structure_studio",)),
    (("mixin/", "mycelialmind.mixins.json"), ("mixins",)),
    (("scripts/mcp/", "scripts/validate_agent_skills.py", ".agents/skills/"), ("bridge_self_tests",)),
    (("build.gradle", "config/pmd/", "rewrite.yml"), ("quality_report",)),
    (("src/main/resources/", "src/generated/resources/"), ("assets",)),
)

_JAVA_FILTER_ROUTE_RULES: tuple[tuple[tuple[str, ...], str, str], ...] = (
    (("hive/",), "Hive*", "hive"),
    (("colony/",), "Colony*", "colony"),
    (("hyphal/",), "HyphalPhysicsTest", "hyphal"),
    (("audio/",), "OpenAlEfxLoopbackTest", "audio"),
    (("mixin/", "mycelialmind.mixins.json"), "MixinInfrastructureTest", "mixin_infrastructure"),
    (("datagen/",), "DataGenIntegrityTest", ""),
    (("compat/",), "ModCompatTest", ""),
    (("worldgen/", "structure/"), "", "worldgen"),
    (("blockbench", "Blockbench3dBlockModelsTest", "models/block/", "models/item/"), "Blockbench3dBlockModelsTest", "blockbench_3d_shapes"),
    (("MycelialOutbreakEvent", "OutbreakNaturalGrowth", "OutbreakSurfaceEmergence", "MycelialOutbreakFeature", "SurfaceOutbreakFissure", "OutbreakNeoForgeApiTest"), "OutbreakNeoForgeApiTest", "worldgen"),
    (("MycelialJadePlugin", "MycelialTopCompat"), "ModCompatTest", ""),
    (("homeostasis",), "HomeostasisPersistenceTest", "homeostasis"),
    (("util/perf/", "PerfPrimitivesUnitTest"), "PerfPrimitivesUnitTest", ""),
    (("expedition",), "PostMatriarchExpeditionRulesTest", "expedition_epigenetic_endgame"),
    (("campaign", "HiveCampaignProgress"), "", "campaign_matriarch,campaign_migration"),
    (("MycelialArchitectureTest",), "MycelialArchitectureTest*", ""),
)


def _extract_dirty_rel_path(porcelain_line: str) -> str:
    """Extract normalized relative path from git status --porcelain or bare path string."""
    rel = porcelain_line[3:].strip() if len(porcelain_line) > 3 and porcelain_line[2] == " " else porcelain_line.strip()
    if " -> " in rel:
        rel = rel.split(" -> ", 1)[1].strip()
    return rel.replace("\\", "/")


async def _invoke_preflight_check(fn: Callable[[], Any]) -> dict[str, Any]:
    """Run a sync or async bridge check uniformly inside asyncio.gather."""
    out = fn()
    if inspect.isawaitable(out):
        out = await out
    return out if isinstance(out, dict) else {"ok": bool(out), "value": out}


def _compact_preflight_result(res: dict[str, Any]) -> dict[str, Any]:
    """Keep check verdict and small diagnostic fields so preflight replies stay compact."""
    keep_keys = (
        "ok",
        "error",
        "tool_count",
        "contract_ok",
        "tests_ok",
        "contract_errors",
        "test_warnings",
        "exit_code",
        "tests_run",
        "total_count",
        "missing_files",
        "unlisted_files",
        "high_risk_count",
        "differences",
        "error_lines",
        "summary_markers",
        "gradle_home_fallback",
        "findings_count",
        "files_scanned",
        "advisory_warnings",
        "diff_hash",
    )
    compact = {k: res[k] for k in keep_keys if k in res}
    if "ok" not in compact:
        compact["ok"] = bool(res.get("ok", True))
    return compact


def _infer_java_test_filters(dirty_paths: list[str]) -> tuple[str, str]:
    """Infer a JUnit test_filter and NeoForge gametest_filter from dirty repository paths."""
    junit_patterns: list[str] = []
    gametest_patterns: list[str] = []
    for rel in dirty_paths:
        for markers, junit_pat, gt_pat in _JAVA_FILTER_ROUTE_RULES:
            if any(marker in rel for marker in markers):
                if junit_pat and junit_pat not in junit_patterns:
                    junit_patterns.append(junit_pat)
                if gt_pat and gt_pat not in gametest_patterns:
                    gametest_patterns.append(gt_pat)
    inferred_junit = junit_patterns[0] if len(junit_patterns) == 1 else ""
    inferred_gt = ",".join(gametest_patterns)
    return inferred_junit, inferred_gt


_MEMORY_ENTRY_RE = re.compile(r"^## \[([^\]]+)\]")
_MEMORY_H2_RE = re.compile(r"^## (.+)$")
_MEMORY_TYPE_RE = re.compile(r"^- \*\*Tipo:\*\*\s*(.+)$", re.MULTILINE)
_MEMORY_COMPACT_MAX_LINES = 800
_MEMORY_COMPACT_MAX_BYTES = 150_000


def _extract_memory_summary(text: str, max_lines: int = 120) -> str:
    """Return the active snapshot and invariant sections of MEMORY.md for fast agent startup."""
    lines = text.splitlines()
    start_idx: int | None = None
    end_idx: int | None = None
    for idx, line in enumerate(lines):
        if start_idx is None and line.startswith("## 1."):
            start_idx = idx
            continue
        if start_idx is not None and (line.startswith("## 3.") or line.startswith("## 4.")):
            end_idx = idx
            break
    if start_idx is not None:
        chunk = lines[start_idx:end_idx] if end_idx is not None else lines[start_idx:]
        return "\n".join(chunk[: max(1, max_lines)]).strip()
    return "\n".join(lines[: max(1, min(max_lines, 80))]).strip()


def _parse_memory_blocks(text: str) -> tuple[list[str], list[dict[str, Any]]]:
    """Parse MEMORY.md top-level sections and individual '## ...' blocks."""
    lines = text.splitlines()
    sections: list[str] = []
    blocks: list[dict[str, Any]] = []
    current_section = ""
    current: dict[str, Any] | None = None
    body_lines: list[str] = []

    def _flush() -> None:
        if current is None:
            return
        body = "\n".join(body_lines).strip()
        type_m = _MEMORY_TYPE_RE.search(body)
        current["type"] = type_m.group(1).strip() if type_m else ""
        current["body"] = body
        blocks.append(current)

    for idx, line in enumerate(lines, start=1):
        h2_m = _MEMORY_H2_RE.match(line)
        if h2_m:
            _flush()
            body_lines = []
            heading = h2_m.group(1).strip()
            entry_m = _MEMORY_ENTRY_RE.match(line)
            if entry_m:
                current = {
                    "heading": heading,
                    "line": idx,
                    "date": entry_m.group(1).strip(),
                    "section": current_section,
                }
            else:
                current_section = heading
                if heading not in sections:
                    sections.append(heading)
                current = {
                    "heading": heading,
                    "line": idx,
                    "date": "",
                    "section": heading,
                }
        elif current is not None:
            body_lines.append(line)
    _flush()
    return sections, blocks


@_s._tool(tags={"code", "meta"})
def get_memory_tail(lines: int = 80, include_summary: bool = False) -> dict[str, Any]:
    """Read the last N lines of MEMORY.md plus size/compaction metadata and optional active summary."""
    memory_file = _s.REPO_ROOT / "MEMORY.md"
    if not memory_file.is_file():
        return {"exists": False, "total_lines": 0, "size_bytes": 0, "content": "MEMORY.md not found."}
    raw = memory_file.read_text(encoding="utf-8", errors="replace")
    all_lines = raw.splitlines()
    size_bytes = memory_file.stat().st_size
    sections, blocks = _parse_memory_blocks(raw)
    entry_count = sum(1 for b in blocks if b["date"])
    total_lines = len(all_lines)
    out: dict[str, Any] = {
        "exists": True,
        "total_lines": total_lines,
        "size_bytes": size_bytes,
        "entry_count": entry_count,
        "sections": sections,
        "needs_compaction": total_lines > _MEMORY_COMPACT_MAX_LINES or size_bytes > _MEMORY_COMPACT_MAX_BYTES,
        "content": "\n".join(all_lines[-max(1, lines) :]),
    }
    if include_summary:
        out["summary"] = _extract_memory_summary(raw)
    return out


@_s._tool(tags={"code", "meta"})
def search_memory(
    query: str = "",
    section: str = "",
    entry_type: str = "",
    limit: int = 15,
) -> dict[str, Any]:
    """Search MEMORY.md entries and sections by regex, section name, or entry type without loading the full file."""
    memory_file = _s.REPO_ROOT / "MEMORY.md"
    if not memory_file.is_file():
        return {"ok": False, "exists": False, "error": "MEMORY.md not found."}
    compiled: re.Pattern[str] | None = None
    if query:
        try:
            compiled = re.compile(query, re.IGNORECASE)
        except re.error as exc:
            return {"ok": False, "query": query, "error": f"Invalid regex: {exc}"}

    raw = memory_file.read_text(encoding="utf-8", errors="replace")
    size_bytes = memory_file.stat().st_size
    total_lines = len(raw.splitlines())
    sections, blocks = _parse_memory_blocks(raw)
    sec_needle = section.strip().lower()
    type_needle = entry_type.strip().lower()

    matches: list[dict[str, Any]] = []
    for block in blocks:
        if sec_needle and sec_needle not in block["section"].lower() and sec_needle not in block["heading"].lower():
            continue
        if type_needle and type_needle not in block["type"].lower():
            continue
        searchable = f"{block['heading']}\n{block['body']}"
        hit = compiled.search(searchable) if compiled is not None else None
        if compiled is not None and hit is None:
            continue
        if hit is not None:
            start = max(0, hit.start() - 60)
            end = min(len(searchable), hit.end() + 180)
            snippet = " ".join(searchable[start:end].split())
        else:
            snippet = " ".join(block["body"][:240].split())
        matches.append(
            {
                "heading": block["heading"],
                "line": block["line"],
                "date": block["date"],
                "type": block["type"],
                "section": block["section"],
                "snippet": snippet,
            }
        )

    cap = max(1, min(limit, 50))
    return {
        "ok": True,
        "query": query,
        "total_matches": len(matches),
        "returned": min(len(matches), cap),
        "total_lines": total_lines,
        "size_bytes": size_bytes,
        "sections": sections,
        "needs_compaction": total_lines > _MEMORY_COMPACT_MAX_LINES or size_bytes > _MEMORY_COMPACT_MAX_BYTES,
        "matches": matches[:cap],
    }


@_s._tool(tags={"skills"})
async def validate_skills() -> dict[str, Any]:
    """Run scripts/validate_agent_skills.py in-process (cached) to verify Open Agent Skills frontmatter."""
    cached = _s._cache_get("validate_skills")
    if cached is not None:
        return cached
    import scripts.validate_agent_skills as _vas_mod

    _vas_mod = _s.importlib.reload(_vas_mod)
    validate_all = _vas_mod.validate_all

    t0 = time.monotonic()
    buf = io.StringIO()
    ok = True
    exit_code = 0
    stderr_tail = ""
    try:
        with contextlib.redirect_stdout(buf):
            rc = validate_all()
        if rc != 0:
            ok = False
            exit_code = int(rc)
    except (AssertionError, ValueError, OSError) as exc:
        ok = False
        exit_code = 1
        stderr_tail = str(exc)

    elapsed = round(time.monotonic() - t0, 4)
    stdout_tail = "\n".join(buf.getvalue().splitlines()[-60:])
    res: dict[str, Any] = {
        "ok": ok,
        "exit_code": exit_code,
        "timed_out": False,
        "duration_secs": elapsed,
        "stdout_tail": stdout_tail,
        "stderr_tail": stderr_tail,
    }
    return _s._cache_set("validate_skills", res)


def _extract_skill_description(skill_md: Path) -> str:
    """Extract the YAML frontmatter description from a SKILL.md without extra dependencies."""
    if not skill_md.is_file():
        return ""
    lines = skill_md.read_text(encoding="utf-8", errors="replace").splitlines()
    if not lines or lines[0].strip() != "---":
        return ""
    in_desc = False
    buf: list[str] = []
    for line in lines[1:]:
        if line.strip() == "---":
            break
        if in_desc:
            if line.startswith((" ", "\t")):
                buf.append(line.strip())
                continue
            break
        if line.startswith("description:"):
            val = line.split(":", 1)[1].strip()
            if val in (">-", "|", ">", "|-"):
                in_desc = True
            else:
                return val.strip("\"'")
    return " ".join(buf).strip()


@_s._tool(tags={"skills"})
def list_skills(include_descriptions: bool = True) -> dict[str, Any]:
    """List all workspace Open Agent Skills under .agents/skills/ with references, descriptions, and CodeMode tools."""
    from scripts.agy_skill_router import LEGACY_SKILL_DOD_TOOLS, get_skill_codemode_tools

    skills_dir = _s.REPO_ROOT / ".agents" / "skills"
    if not skills_dir.is_dir():
        return {"count": 0, "skills": []}
    skills: list[dict[str, Any]] = []
    for folder in sorted(p for p in skills_dir.iterdir() if p.is_dir()):
        skill_md = folder / "SKILL.md"
        refs = (
            [r.relative_to(folder).as_posix() for r in sorted((folder / "references").rglob("*.md"))]
            if (folder / "references").is_dir()
            else []
        )
        entry: dict[str, Any] = {
            "name": folder.name,
            "has_skill_md": skill_md.is_file(),
            "references": refs,
            "reference_docs": refs,
            "resource_uri": f"mycelial://skills/{folder.name}",
            "dod_supported": True,
            "dod_tool": "run_skill_dod",
            "legacy_dod_tool": LEGACY_SKILL_DOD_TOOLS.get(folder.name),
            "codemode_tools": get_skill_codemode_tools(folder.name),
        }
        if include_descriptions:
            entry["description"] = _extract_skill_description(skill_md)
        skills.append(entry)
    return {"count": len(skills), "skills": skills}


@_s._tool(tags={"skills", "meta"})
def route_skills(
    prompt: str = "",
    paths: list[str] | None = None,
    include_tools: bool = True,
    include_references: bool = True,
) -> dict[str, Any]:
    """Route a prompt and/or repository paths to matching workspace skills, references, and CodeMode tools."""
    from scripts.agy_skill_router import route_skills_for_context

    skills_dir = _s.REPO_ROOT / ".agents" / "skills"
    ranked = route_skills_for_context(prompt=prompt, paths=paths, skills_dir=skills_dir)
    items: list[dict[str, Any]] = []
    for entry in ranked:
        folder = skills_dir / entry["name"]
        item: dict[str, Any] = {
            "name": entry["name"],
            "path": entry["path"],
            "matched_by": entry["matched_by"],
            "score": entry["score"],
            "resource_uri": f"mycelial://skills/{entry['name']}",
            "dod_tool": "run_skill_dod",
            "description": _extract_skill_description(folder / "SKILL.md"),
        }
        if include_references:
            item["references"] = (
                [r.relative_to(folder).as_posix() for r in sorted((folder / "references").rglob("*.md"))]
                if (folder / "references").is_dir()
                else []
            )
        if include_tools:
            item["codemode_tools"] = entry["codemode_tools"]
        items.append(item)
    return {"ok": True, "count": len(items), "skills": items}


async def _execute_skill_dod(
    skill_name: str,
    dry_run: bool,
    steps: list[tuple[str, Callable[[], Any]]],
) -> dict[str, Any]:
    """Run or dry-run a skill's Definition of Done steps uniformly."""
    if dry_run:
        return {
            "ok": True,
            "skill": skill_name,
            "dry_run": True,
            "planned_steps": [name for name, _ in steps],
        }

    t0 = time.monotonic()
    raw_results = await asyncio.gather(*(_invoke_preflight_check(fn) for _, fn in steps))
    results: dict[str, Any] = {}
    failed: list[str] = []
    for (name, _), raw in zip(steps, raw_results):
        compact = _compact_preflight_result(raw)
        results[name] = compact
        if not compact.get("ok", False):
            failed.append(name)
    return {
        "ok": len(failed) == 0,
        "skill": skill_name,
        "dry_run": False,
        "executed_steps": [name for name, _ in steps],
        "failed_steps": failed,
        "results": results,
        "duration_secs": round(time.monotonic() - t0, 3),
    }


@_s._tool(tags={"skills", "code", "diagnostics"})
async def run_modding_dod(
    dry_run: bool = False,
    include_gradle: bool = False,
    include_gametests: bool = False,
    test_filter: str = "",
    gametest_filter: str = "",
) -> dict[str, Any]:
    """Run neoforge-modding Definition of Done checks (fast by default, optional Gradle/GameTests)."""
    steps: list[tuple[str, Callable[[], Any]]] = [
        ("mixins", lambda: _s.get_mixin_overview()),
        ("assets", lambda: _s.audit_mod_assets()),
        ("deslop", lambda: _s.run_deslop_check(strict=False)),
    ]
    if include_gradle:
        steps.append(
            (
                "gradle",
                lambda: _s.run_gradle_task(
                    ["spotlessApply", "pmdMain", "pmdTest", "compileJava", "archTest", "test"],
                    test_filter=test_filter,
                ),
            )
        )
    if include_gametests:
        steps.append(
            (
                "gametests",
                lambda: _s.run_gradle_task(
                    ["runGameTestServer"],
                    isolated_gametests=True,
                    gametest_filter=gametest_filter,
                ),
            )
        )
    return await _execute_skill_dod("neoforge-modding", dry_run, steps)


@_s._tool(tags={"skills", "structures", "diagnostics"})
async def run_worldgen_dod(
    dry_run: bool = False,
    include_gradle: bool = False,
    include_gametests: bool = False,
    include_visual_smoke: bool = False,
) -> dict[str, Any]:
    """Run minecraft-world-generation Definition of Done checks (fast by default, optional DataGen/GameTests/Visual)."""
    steps: list[tuple[str, Callable[[], Any]]] = [
        ("structure_studio", lambda: _s.run_structure_studio(check_only=True)),
        ("assets", lambda: _s.audit_mod_assets()),
        ("worldgen_audit", lambda: _s.get_latest_worldgen_audit()),
    ]
    if include_gradle:
        steps.append(
            (
                "gradle",
                lambda: _s.run_gradle_task(
                    ["runData", "test"],
                    test_filter="*DataGenIntegrityTest,*Worldgen*,*Homeostasis*",
                ),
            )
        )
    if include_gametests:
        steps.append(
            (
                "gametests",
                lambda: _s.run_gradle_task(
                    ["runGameTestServer"],
                    isolated_gametests=True,
                    gametest_filter="WorldgenAndOutbreakGameTests",
                ),
            )
        )
    if include_visual_smoke:
        steps.append(("structure_visual_smoke", lambda: _s.run_gradle_task(["runStructureVisualSmoke"])))
    return await _execute_skill_dod("minecraft-world-generation", dry_run, steps)


@_s._tool(tags={"skills", "diagnostics"})
async def run_testing_dod(
    dry_run: bool = False,
    include_gradle: bool = False,
    include_gametests: bool = False,
    test_filter: str = "",
    gametest_filter: str = "",
) -> dict[str, Any]:
    """Run minecraft-testing Definition of Done checks (fast test inventory/report/deslop, optional Gradle/GameTests)."""
    steps: list[tuple[str, Callable[[], Any]]] = [
        ("unit_tests_index", lambda: _s.list_unit_tests()),
        ("gametests_index", lambda: _s.list_gametests()),
        ("junit_report", lambda: _s.get_latest_junit_report()),
        ("deslop", lambda: _s.run_deslop_check(strict=False)),
    ]
    if include_gradle:
        steps.append(
            (
                "gradle",
                lambda: _s.run_gradle_task(
                    ["spotlessApply", "pmdTest", "archTest", "test"],
                    test_filter=test_filter,
                ),
            )
        )
    if include_gametests:
        steps.append(
            (
                "gametests",
                lambda: _s.run_gradle_task(
                    ["runGameTestServer"],
                    isolated_gametests=True,
                    gametest_filter=gametest_filter,
                ),
            )
        )
    return await _execute_skill_dod("minecraft-testing", dry_run, steps)


@_s._tool(tags={"skills", "rcon", "diagnostics"})
async def run_commands_dod(
    dry_run: bool = False,
    include_gradle: bool = False,
    verify_suite: str = "",
) -> dict[str, Any]:
    """Run minecraft-commands-scripting Definition of Done checks (fast skills/deslop, optional Gradle/RCON verify suite)."""
    steps: list[tuple[str, Callable[[], Any]]] = [
        ("skills", lambda: _s.validate_skills()),
        ("deslop", lambda: _s.run_deslop_check(strict=False)),
    ]
    suite = verify_suite.strip()
    if suite:
        steps.append(("rcon_verify", lambda: _s.run_rcon_verify_suite(suite=suite)))
    if include_gradle:
        steps.append(
            (
                "gradle",
                lambda: _s.run_gradle_task(
                    ["spotlessApply", "pmdMain", "pmdTest", "compileJava", "test"],
                    test_filter="*NeoForgeNativeIntegrationTest*",
                ),
            )
        )
    return await _execute_skill_dod("minecraft-commands-scripting", dry_run, steps)


@_s._tool(tags={"skills", "assets", "visual"})
async def run_imagegen_dod(
    dry_run: bool = False,
    include_logo_check: bool = True,
) -> dict[str, Any]:
    """Run minecraft-imagegen Definition of Done checks (mod asset audit and optional logo presence check)."""
    steps: list[tuple[str, Callable[[], Any]]] = [
        ("assets", lambda: _s.audit_mod_assets()),
    ]
    if include_logo_check:
        def _check_logo() -> dict[str, Any]:
            logo = _s.REPO_ROOT / "src" / "main" / "resources" / "mycelialmind_logo.png"
            return {
                "ok": logo.is_file() and logo.stat().st_size > 0,
                "path": "src/main/resources/mycelialmind_logo.png",
                "size_bytes": logo.stat().st_size if logo.is_file() else 0,
            }

        steps.append(("logo_check", _check_logo))
    return await _execute_skill_dod("minecraft-imagegen", dry_run, steps)


@_s._tool(tags={"skills", "diagnostics", "meta"})
async def run_skill_dod(
    skill_name: str,
    dry_run: bool = False,
    include_gradle: bool = False,
    include_gametests: bool = False,
    test_filter: str = "",
) -> dict[str, Any]:
    """Universal 23/23 skill Definition-of-Done runner dispatching any workspace skill via CodeMode."""
    if skill_name == "neoforge-modding":
        return await run_modding_dod(
            include_gradle=include_gradle,
            include_gametests=include_gametests,
            dry_run=dry_run,
        )
    if skill_name == "minecraft-world-generation":
        return await run_worldgen_dod(
            include_gradle=include_gradle,
            include_gametests=include_gametests,
            dry_run=dry_run,
        )
    if skill_name == "minecraft-testing":
        return await run_testing_dod(
            include_gradle=include_gradle,
            include_gametests=include_gametests,
            test_filter=test_filter,
            dry_run=dry_run,
        )
    if skill_name == "minecraft-commands-scripting":
        return await run_commands_dod(dry_run=dry_run)
    if skill_name == "minecraft-imagegen":
        return await run_imagegen_dod(dry_run=dry_run)

    steps_by_skill: dict[str, list[tuple[str, Callable[[], Any]]]] = {
        "mycelial-texture-studio": [
            ("texture_studio", lambda: _s.run_texture_studio(check_only=True)),
            ("assets", lambda: _s.audit_mod_assets()),
        ],
        "mycelial-model-studio": [
            ("model_studio", lambda: _s.run_model_studio(check_only=True)),
            ("uv_manifest", lambda: _s.get_uv_manifest()),
        ],
        "mycelial-particle-studio": [
            ("particle_studio", lambda: _s.run_particle_studio(check_only=True)),
            ("assets", lambda: _s.audit_mod_assets()),
        ],
        "mycelial-sound-studio": [
            ("sound_studio", lambda: _s.run_sound_studio(check_only=True)),
            ("sound_masking", lambda: _s.audit_sound_masking()),
        ],
        "mycelial-ai-hive": [
            ("hive_ai_overview", lambda: _s.get_hive_ai_overview()),
            ("deslop", lambda: run_deslop_check(base_ref="origin/main")),
        ],
        "mycelial-hyphal-physics": [
            ("deslop", lambda: run_deslop_check(base_ref="origin/main")),
            ("validate_skills", lambda: _s.validate_skills()),
        ],
        "neoforge-gametest": [
            ("gametests", lambda: _s.list_gametests()),
            *(
                [(
                    "run_gametest_server",
                    lambda: _s.run_gradle_task(
                        tasks=["runGameTestServer"],
                        isolated_gametests=True,
                        gametest_filter=test_filter,
                    ),
                )]
                if include_gametests
                else []
            ),
        ],
        "mycelial-diagnostics": [
            ("bridge_health", lambda: get_bridge_health()),
            ("diagnostic_artifacts", lambda: _s.list_diagnostic_artifacts()),
        ],
        "mycelial-codemode": [
            ("validate_skills", lambda: validate_skills()),
            ("codemode_sync", lambda: audit_codemode_sync(strict_tests=False)),
        ],
        "clean-slop": [
            ("quality_report", lambda: _s.get_latest_quality_report()),
            *(
                [("clean_slop_check", lambda: _s.run_clean_slop_check())]
                if include_gradle
                else []
            ),
        ],
        "deslop": [
            ("deslop", lambda: run_deslop_check(base_ref="origin/main")),
        ],
        "blockbench-mcp": [
            ("blockbench_status", lambda: _s.get_blockbench_status(auto_launch=False)),
            ("assets", lambda: _s.audit_mod_assets()),
            ("uv_manifest", lambda: _s.get_uv_manifest()),
        ],
        "antislop": [
            ("validate_skills", lambda: validate_skills()),
            ("deslop", lambda: run_deslop_check(base_ref="origin/main")),
        ],
        "antislop-ui": [
            ("validate_skills", lambda: validate_skills()),
        ],
        "antislop-copywriting": [
            ("deslop", lambda: run_deslop_check(base_ref="origin/main")),
        ],
        "antislop-code": [
            ("deslop", lambda: run_deslop_check(base_ref="origin/main")),
        ],
        "antislop-human": [
            ("validate_skills", lambda: validate_skills()),
        ],
        "antislop-layoutmobile": [
            ("validate_skills", lambda: validate_skills()),
        ],
        "antislop-pixel": [
            ("validate_skills", lambda: validate_skills()),
        ],
    }

    steps = steps_by_skill.get(skill_name)
    if steps is None:
        return {
            "ok": False,
            "skill": skill_name,
            "error": f"Unknown skill: {skill_name}",
            "available_skills": [s["name"] for s in list_skills().get("skills", [])],
        }
    return await _execute_skill_dod(skill_name, dry_run, steps)


@_s._tool(tags={"skills"})
def get_skill_guide(skill_name: str, doc: str = "SKILL.md") -> dict[str, Any]:
    """Read any workspace skill's SKILL.md or reference markdown (e.g. 'mycelial-codemode', 'mycelial-ai-hive', 'neoforge-gametest')."""
    from scripts.agy_skill_router import LEGACY_SKILL_DOD_TOOLS, get_skill_codemode_tools

    skills_root = (_s.REPO_ROOT / ".agents" / "skills").resolve()
    target = (skills_root / skill_name / doc).resolve()
    if skills_root not in target.parents:
        raise ValueError(f"Path escapes .agents/skills: {skill_name}/{doc}")
    if not target.is_file():
        return {"ok": False, "skill": skill_name, "doc": doc, "error": "Skill document not found"}
    folder = skills_root / skill_name
    refs = (
        [r.relative_to(folder).as_posix() for r in sorted((folder / "references").rglob("*.md"))]
        if (folder / "references").is_dir()
        else []
    )
    return {
        "ok": True,
        "skill": skill_name,
        "doc": doc,
        "path": target.relative_to(_s.REPO_ROOT).as_posix(),
        "resource_uri": f"mycelial://skills/{skill_name}",
        "dod_supported": True,
        "dod_tool": "run_skill_dod",
        "legacy_dod_tool": LEGACY_SKILL_DOD_TOOLS.get(skill_name),
        "reference_docs": refs,
        "codemode_tools": get_skill_codemode_tools(skill_name),
        "dod_example": f'await call_tool("run_skill_dod", {{"skill_name": "{skill_name}", "dry_run": False}})',
        "content": target.read_text(encoding="utf-8", errors="replace"),
    }


@_s._tool(tags={"meta", "skills", "diagnostics"})
def audit_codemode_sync(strict_tests: bool = False) -> dict[str, Any]:
    """Audit drift between scripts/mcp/server.py + tools/*.py, Java suites, and /mycelial-codemode docs."""
    return _s._audit_codemode_sync(_s.REPO_ROOT, strict_tests=strict_tests)


@_s._tool(tags={"code", "diagnostics"})
async def run_deslop_check(
    base_ref: str = "origin/main",
    staged_only: bool = False,
    paths: list[str] | None = None,
    strict: bool = False,
    include_diff: bool = False,
    max_diff_lines: int = 200,
    worktree_path: str = "",
) -> dict[str, Any]:
    """Run heuristic pre-commit deslop scan on git diff against base_ref (advisory unless strict=True)."""
    from scripts.deslop_check import analyze_diff, resolve_allowed_worktree

    try:
        target_root = resolve_allowed_worktree(_s.REPO_ROOT, worktree_path)
    except ValueError as exc:
        return {"ok": False, "error": str(exc)}

    return await asyncio.to_thread(
        analyze_diff,
        target_root,
        base_ref=base_ref,
        staged_only=staged_only,
        paths=paths,
        strict=strict,
        include_diff=include_diff,
        max_diff_lines=max_diff_lines,
    )


@_s._tool(tags={"meta", "diagnostics"})
async def run_preflight_audit(
    mode: str = "changed",
    include_gradle: bool = False,
    include_gametests: bool = False,
    include_lint: bool = False,
    test_filter: str = "",
    gametest_filter: str = "",
    timeout_secs: int = 300,
) -> dict[str, Any]:
    """Run parallel preflight checks routed by git diff (mode='changed'|'fast'|'full') plus optional Gradle JUnit/GameTest/lint."""
    mode_norm = mode.strip().lower()
    if mode_norm not in {"changed", "fast", "full"}:
        return {"ok": False, "error": f"Invalid mode '{mode}'. Expected 'changed', 'fast', or 'full'."}

    t0 = time.monotonic()
    dirty_paths: list[str] = []
    domain_checks: list[str] = []
    inferred_test_filter = ""
    inferred_gametest_filter = ""

    if mode_norm == "changed":
        from scripts.deslop_check import is_inspectable_path

        repo_stat = await _s.get_repo_status(include_worktrees=False, max_dirty_files=100)
        dirty_paths = [_extract_dirty_rel_path(line) for line in repo_stat.get("dirty_files", [])]
        for rel in dirty_paths:
            for prefixes, checks in _PREFLIGHT_ROUTE_RULES:
                if any(prefix in rel for prefix in prefixes):
                    for chk in checks:
                        if chk not in domain_checks:
                            domain_checks.append(chk)
        if any(is_inspectable_path(rel) for rel in dirty_paths) and "deslop_check" not in domain_checks:
            domain_checks.append("deslop_check")
        inferred_test_filter, inferred_gametest_filter = _infer_java_test_filters(dirty_paths)
        if domain_checks:
            effective_mode = "changed"
        else:
            effective_mode = "fast"
            domain_checks = ["mixins", "assets"]
    elif mode_norm == "fast":
        effective_mode = "fast"
        domain_checks = ["mixins", "assets"]
    else:
        effective_mode = "full"
        domain_checks = [
            "mixins",
            "assets",
            "model_studio",
            "texture_studio",
            "particle_studio",
            "sound_studio",
            "sound_masking",
            "codex_studio",
            "structure_studio",
        ]

    selected_checks: list[str] = []
    for chk in ("health", "skills", "codemode_sync", *domain_checks):
        if chk not in selected_checks:
            selected_checks.append(chk)

    dispatch: dict[str, Callable[[], Any]] = {
        "health": lambda: _s.get_bridge_health(),
        "skills": lambda: _s.validate_skills(),
        "codemode_sync": lambda: _s.audit_codemode_sync(strict_tests=False),
        "mixins": lambda: _s.get_mixin_overview(),
        "assets": lambda: _s.audit_mod_assets(),
        "model_studio": lambda: _s.run_model_studio(check_only=True, run_tests=True),
        "texture_studio": lambda: _s.run_texture_studio(check_only=True, pbr=True, run_tests=True),
        "particle_studio": lambda: _s.run_particle_studio(check_only=True, run_tests=True),
        "sound_studio": lambda: _s.run_sound_studio(check_only=True, run_tests=True),
        "sound_masking": lambda: _s.audit_sound_masking(top_n=8),
        "codex_studio": lambda: _s.run_codex_studio(check_only=True, run_tests=True),
        "structure_studio": lambda: _s.run_structure_studio(check_only=True),
        "bridge_self_tests": lambda: _s.run_bridge_self_tests(include_py_compile=True),
        "quality_report": lambda: _s.get_latest_quality_report(),
        "deslop_check": lambda: _s.run_deslop_check(strict=False),
    }

    raw_results = await asyncio.gather(*(_invoke_preflight_check(dispatch[name]) for name in selected_checks))
    results: dict[str, Any] = {}
    failed_checks: list[str] = []
    for name, raw in zip(selected_checks, raw_results):
        compact = _compact_preflight_result(raw)
        results[name] = compact
        if not compact.get("ok", False):
            failed_checks.append(name)

    effective_test_filter = test_filter.strip() or (inferred_test_filter if mode_norm == "changed" else "")
    effective_gametest_filter = gametest_filter.strip() or (inferred_gametest_filter if mode_norm == "changed" else "")

    if include_gradle or include_gametests or include_lint:
        gradle_tasks: list[str] = []
        if include_lint:
            gradle_tasks.extend(["spotlessCheck", "pmdTest"])
        if include_gradle:
            gradle_tasks.append("test")
            if (
                effective_test_filter
                and "MycelialArchitectureTest" not in effective_test_filter
                and any(path.startswith("src/main/java/") for path in dirty_paths)
            ):
                gradle_tasks.append("archTest")
            if not effective_test_filter and not include_gametests:
                gradle_tasks.append("classes")
        if include_gametests:
            gradle_tasks.append("runGameTestServer")
        gradle_res = await _s.run_gradle_task(
            gradle_tasks,
            isolated_gametests=include_gametests,
            test_filter=effective_test_filter if include_gradle else "",
            gametest_filter=effective_gametest_filter if include_gametests else "",
            timeout_secs=timeout_secs,
        )
        selected_checks.append("gradle")
        results["gradle"] = _compact_preflight_result(gradle_res)
        if not gradle_res.get("ok", False):
            failed_checks.append("gradle")

    out: dict[str, Any] = {
        "ok": len(failed_checks) == 0,
        "mode": mode_norm,
        "effective_mode": effective_mode,
        "dirty_files_count": len(dirty_paths),
        "selected_checks": selected_checks,
        "failed_checks": failed_checks,
        "results": results,
        "duration_secs": round(time.monotonic() - t0, 3),
    }
    if mode_norm == "changed":
        from scripts.agy_skill_router import route_skills_for_context

        out["inferred_test_filter"] = inferred_test_filter
        out["inferred_gametest_filter"] = inferred_gametest_filter
        out["recommended_skills"] = [
            item["name"] for item in route_skills_for_context(paths=dirty_paths, max_skills=6)
        ]
    return out


@_s._tool(tags={"meta", "observability"})
def get_bridge_health() -> dict[str, Any]:
    """Return instant MCP bridge runtime diagnostics (FastMCP version, Python, JDK 21 detection, and Gradle lock state)."""
    import fastmcp

    host_env = _s._get_host_env_snapshot()
    local_gradle_home = _s.REPO_ROOT / ".gradle-user-home"
    configured_gradle_home = os.environ.get("GRADLE_USER_HOME", "").strip()
    try:
        server_file_modified = _s._SERVER_FILE_PATH.stat().st_mtime > (_s._SERVER_STARTED_MTIME + 1e-6)
        if not server_file_modified:
            server_file_modified = any(
                p.is_file() and p.stat().st_mtime > (orig_mtime + 1e-6)
                for p, orig_mtime in _s._BRIDGE_FILE_MTIMES.items()
            )
    except OSError:
        server_file_modified = False
    return {
        "ok": True,
        "server": _s.mcp.name,
        "fastmcp_version": getattr(fastmcp, "__version__", "unknown"),
        "tool_count": len(_s._TOOL_TAGS),
        "active_live_sessions": len(_s._LIVE_SESSIONS),
        "cache_entries": len(_s._CACHE),
        "repo_root": str(_s.REPO_ROOT),
        "python_executable": sys.executable,
        "java_home_detected": host_env["java_home_detected"],
        "jcmd_available": host_env["jcmd_available"],
        "temp_dir": host_env["temp_dir"],
        "gradle_user_home": configured_gradle_home or None,
        "local_gradle_home_available": local_gradle_home.is_dir(),
        "gradle_lock": _s._get_gradle_lock_status(_s._GRADLE_LOCK_PATH, is_pid_alive_fn=_s._is_pid_alive),
        "server_file_modified": server_file_modified,
        "restart_recommended": server_file_modified,
        "instance_id": _s._INSTANCE_ID,
        "instance_pid": os.getpid(),
        "instance_started_utc": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime(_s._PROCESS_STARTED_EPOCH)),
        "instance_uptime_secs": round(time.time() - _s._PROCESS_STARTED_EPOCH, 1),
    }


@_s._tool(tags={"meta", "observability"})
async def get_repo_status(include_worktrees: bool = False, max_dirty_files: int = 25) -> dict[str, Any]:
    """Read-only Git status summary (branch, upstream, ahead/behind, HEAD SHA, dirty files, and optional worktrees)."""
    limit = max(1, min(100, int(max_dirty_files)))
    status_res, head_res = await asyncio.gather(
        _s._run_subprocess_async(["git", "status", "--porcelain=v1", "--branch"], timeout_secs=15, tail_lines=5000),
        _s._run_subprocess_async(["git", "rev-parse", "--short", "HEAD"], timeout_secs=10, tail_lines=5),
    )
    head_sha = (head_res.get("stdout_tail") or "").strip().splitlines()[-1] if head_res.get("ok") and head_res.get("stdout_tail") else ""

    branch = ""
    upstream = ""
    ahead = 0
    behind = 0
    staged_count = 0
    unstaged_count = 0
    untracked_count = 0
    dirty_files: list[str] = []

    for raw_line in (status_res.get("stdout_tail") or "").splitlines():
        if raw_line.startswith("## "):
            hdr = raw_line[3:].strip()
            if "..." in hdr:
                branch_part, rest = hdr.split("...", 1)
                branch = branch_part.strip()
                if " [" in rest:
                    upstream, bracket = rest.split(" [", 1)
                    upstream = upstream.strip()
                    ahead_m = re.search(r"ahead (\d+)", bracket)
                    behind_m = re.search(r"behind (\d+)", bracket)
                    if ahead_m:
                        ahead = int(ahead_m.group(1))
                    if behind_m:
                        behind = int(behind_m.group(1))
                else:
                    upstream = rest.strip()
            else:
                branch = hdr
            continue
        if len(raw_line) < 4:
            continue
        xy = raw_line[:2]
        if xy == "??":
            untracked_count += 1
        else:
            if xy[0] != " ":
                staged_count += 1
            if xy[1] != " ":
                unstaged_count += 1
        dirty_files.append(raw_line)

    if not branch:
        br_res = await _s._run_subprocess_async(["git", "rev-parse", "--abbrev-ref", "HEAD"], timeout_secs=10, tail_lines=5)
        if br_res.get("ok") and br_res.get("stdout_tail"):
            branch = br_res["stdout_tail"].strip().splitlines()[-1]

    out: dict[str, Any] = {
        "ok": bool(status_res.get("ok")),
        "branch": branch,
        "upstream": upstream,
        "ahead": ahead,
        "behind": behind,
        "head_sha": head_sha,
        "clean": len(dirty_files) == 0,
        "dirty_count": len(dirty_files),
        "staged_count": staged_count,
        "unstaged_count": unstaged_count,
        "untracked_count": untracked_count,
        "dirty_files": dirty_files[:limit],
    }
    if not status_res.get("ok"):
        out["error"] = status_res.get("stderr_tail") or "git status failed"

    if include_worktrees:
        wt_res = await _s._run_subprocess_async(["git", "worktree", "list", "--porcelain"], timeout_secs=15, tail_lines=300)
        worktrees: list[dict[str, str]] = []
        current: dict[str, str] = {}
        for line in (wt_res.get("stdout_tail") or "").splitlines():
            line = line.strip()
            if not line:
                if current:
                    worktrees.append(current)
                    current = {}
                continue
            if line.startswith("worktree "):
                current["path"] = line[len("worktree "):]
            elif line.startswith("HEAD "):
                current["head"] = line[len("HEAD "):][:12]
            elif line.startswith("branch "):
                current["branch"] = line[len("branch "):].replace("refs/heads/", "")
            elif line in {"bare", "detached"}:
                current["state"] = line
        if current:
            worktrees.append(current)
        out["worktrees_count"] = len(worktrees)
        out["worktrees"] = worktrees
    return out


@_s._tool(tags={"meta", "diagnostics"})
async def run_bridge_self_tests(include_py_compile: bool = True, timeout_secs: int = 60) -> dict[str, Any]:
    """Run MCP bridge py_compile checks and unittest suites (test_live_lifecycle.py + test_bridge_unit.py)."""
    compile_candidates = [
        "scripts/mcp/server.py",
        "scripts/mcp/parsers.py",
        "scripts/mcp/gradle_support.py",
        "scripts/mcp/codemode_sync.py",
        "scripts/clean_diagnostics.py",
        "scripts/git_hook_runner.py",
        "scripts/mcp/test_server.py",
        "scripts/mcp/test_live_lifecycle.py",
        "scripts/mcp/test_bridge_unit.py",
        "scripts/validate_agent_skills.py",
    ]
    tools_dir = _s.REPO_ROOT / "scripts" / "mcp" / "tools"
    if tools_dir.is_dir():
        compile_candidates.extend(
            p.relative_to(_s.REPO_ROOT).as_posix() for p in sorted(tools_dir.glob("*.py"))
        )
    compile_targets = [rel for rel in compile_candidates if (_s.REPO_ROOT / rel).is_file()]
    unit_targets = [
        rel
        for rel in ("scripts/mcp/test_live_lifecycle.py", "scripts/mcp/test_bridge_unit.py")
        if (_s.REPO_ROOT / rel).is_file()
    ]
    t0 = time.monotonic()
    py_compile_ok = True
    compile_res: dict[str, Any] = {"ok": True}
    if include_py_compile and compile_targets:
        compile_res = await _s._run_subprocess_async(
            [sys.executable, "-m", "py_compile", *compile_targets],
            timeout_secs=min(30, max(5, int(timeout_secs))),
            tail_lines=40,
        )
        py_compile_ok = bool(compile_res.get("ok"))

    env = os.environ.copy()
    mcp_dir = str(_s.REPO_ROOT / "scripts" / "mcp")
    env["PYTHONPATH"] = f"{mcp_dir}{os.pathsep}{env['PYTHONPATH']}" if env.get("PYTHONPATH") else mcp_dir
    unit_res = await _s._run_subprocess_async(
        [sys.executable, "-m", "unittest", *unit_targets],
        env=env,
        timeout_secs=max(10, int(timeout_secs)),
        tail_lines=80,
    )
    combined = f"{unit_res.get('stdout_tail', '')}\n{unit_res.get('stderr_tail', '')}"
    ran_m = re.search(r"Ran\s+(\d+)\s+tests?", combined)
    tests_run = int(ran_m.group(1)) if ran_m else 0
    unittest_ok = bool(unit_res.get("ok"))
    return {
        "ok": py_compile_ok and unittest_ok,
        "py_compile_ok": py_compile_ok,
        "unittest_ok": unittest_ok,
        "tests_run": tests_run,
        "unit_targets": unit_targets,
        "duration_secs": round(time.monotonic() - t0, 3),
        "stdout_tail": unit_res.get("stdout_tail", ""),
        "stderr_tail": unit_res.get("stderr_tail", "") if unittest_ok else (compile_res.get("stderr_tail", "") or unit_res.get("stderr_tail", "")),
    }


@_s._tool(tags={"meta", "observability"})
def list_tool_tags() -> dict[str, Any]:
    """List semantic tags and the tools registered under each tag for CodeMode discovery."""
    by_tag: dict[str, list[str]] = {}
    for tool_name, tags in sorted(_s._TOOL_TAGS.items()):
        for tag in tags:
            by_tag.setdefault(tag, []).append(tool_name)
    return {
        "ok": True,
        "tagged_tools": len(_s._TOOL_TAGS),
        "tags": {k: sorted(v) for k, v in sorted(by_tag.items())},
    }


@_s._tool(tags={"meta", "observability"})
def get_bridge_metrics() -> dict[str, Any]:
    """Return in-memory call counts, error counts, avg/last/max latencies, uptime, fallback counts, and cache statistics."""
    summary: dict[str, dict[str, Any]] = {}
    for name, m in sorted(_s._METRICS.items()):
        calls = m["calls"]
        summary[name] = {
            "calls": calls,
            "errors": m["errors"],
            "avg_ms": round(m["total_ms"] / calls, 2) if calls else 0.0,
            "last_ms": round(m.get("last_ms", 0.0), 2),
            "max_ms": round(m["max_ms"], 2),
        }
    return {
        "ok": True,
        "uptime_secs": round(time.time() - _s._PROCESS_STARTED_EPOCH, 1),
        "fallbacks": dict(_s._FALLBACK_STATS),
        "cache": {
            "ttl_secs": _s._CACHE_TTL_SECS,
            "entries": len(_s._CACHE),
            **_s._CACHE_STATS,
        },
        "active_live_sessions": len(_s._LIVE_SESSIONS),
        "tools": summary,
    }


@_s._tool(tags={"meta", "observability"})
def clear_bridge_cache() -> dict[str, Any]:
    """Invalidate all in-memory TTL cache entries in the MCP bridge."""
    cleared = _s._invalidate_cache()
    return {"ok": True, "cleared_entries": cleared}


@_s._tool(tags={"meta", "diagnostics"})
def capture_audit_snapshot(label: str = "baseline") -> dict[str, Any]:
    """Capture a lightweight project audit snapshot (tests, mixins, pitest, registries, assets, datapacks, visual SSIM) for diffing."""
    reg = _s.get_registered_content()
    gt = _s.list_gametests()
    ut = _s.list_unit_tests()
    mx = _s.get_mixin_overview()
    assets = _s.audit_mod_assets()
    dp = _s.list_datapack_content()
    vis = _s.check_visual_regression()
    cfg = _s.get_gradle_config()
    junit = _s.get_latest_junit_report()
    pitest = _s.get_latest_pitest_report()
    quality = _s.get_latest_quality_report()
    hive_ov = _s.get_hive_ai_overview()
    jmh_ov = _s.list_jmh_benchmarks()
    pmd_sections = quality.get("pmd") or {}
    cpd_sections = quality.get("cpd") or {}
    snap = {
        "label": label,
        "captured_at": round(time.time(), 2),
        "mod_version": cfg.get("properties", {}).get("mod_version", ""),
        "gametests_count": gt.get("count", 0),
        "unit_tests_count": ut.get("count", 0),
        "mixins_ok": mx.get("ok", False),
        "mixins_common_count": mx.get("common_count", 0),
        "mixins_client_count": mx.get("client_count", 0),
        "perf_primitives_count": hive_ov.get("perf_primitives_count", 0),
        "jmh_benchmarks_count": jmh_ov.get("count", 0),
        "junit_passed": junit.get("passed", 0),
        "pitest_score_pct": pitest.get("mutation_score_pct"),
        "pmd_main_violations": (pmd_sections.get("main") or {}).get("violations_count"),
        "pmd_test_violations": (pmd_sections.get("test") or {}).get("violations_count"),
        "cpd_check_duplications": (cpd_sections.get("check") or {}).get("duplications_count"),
        "registries": {k: len(v) for k, v in reg.items()},
        "asset_audit_ok": assets.get("ok", False),
        "lang_en": assets.get("lang", {}).get("en_count", 0),
        "lang_es": assets.get("lang", {}).get("es_count", 0),
        "datapack_total": dp.get("total", 0),
        "external_datapack_total": dp.get("external_total", 0),
        "visual_ok": vis.get("ok", False),
        "visual_ssim": vis.get("ssim"),
    }
    _s._AUDIT_SNAPSHOTS[label] = snap
    return {"ok": True, "snapshot": snap}


@_s._tool(tags={"meta", "diagnostics"})
def diff_audit_snapshots(before_label: str, after_label: str) -> dict[str, Any]:
    """Compare two previously captured audit snapshots and report numeric/boolean deltas."""
    if before_label not in _s._AUDIT_SNAPSHOTS:
        return {"ok": False, "error": f"Unknown snapshot '{before_label}'", "available": sorted(_s._AUDIT_SNAPSHOTS)}
    if after_label not in _s._AUDIT_SNAPSHOTS:
        return {"ok": False, "error": f"Unknown snapshot '{after_label}'", "available": sorted(_s._AUDIT_SNAPSHOTS)}
    b = _s._AUDIT_SNAPSHOTS[before_label]
    a = _s._AUDIT_SNAPSHOTS[after_label]
    deltas: dict[str, Any] = {}
    for key in (
        "gametests_count",
        "unit_tests_count",
        "mixins_common_count",
        "mixins_client_count",
        "perf_primitives_count",
        "jmh_benchmarks_count",
        "junit_passed",
        "lang_en",
        "lang_es",
        "datapack_total",
        "external_datapack_total",
    ):
        diff = a.get(key, 0) - b.get(key, 0)
        if diff != 0:
            deltas[key] = {"before": b.get(key, 0), "after": a.get(key, 0), "delta": diff}
    for key in (
        "visual_ssim",
        "pitest_score_pct",
        "pmd_main_violations",
        "pmd_test_violations",
        "cpd_check_duplications",
        "mod_version",
        "mixins_ok",
    ):
        if b.get(key) != a.get(key):
            deltas[key] = {"before": b.get(key), "after": a.get(key)}
    reg_deltas: dict[str, Any] = {}
    for rk in sorted(set(b["registries"]) | set(a["registries"])):
        bv = b["registries"].get(rk, 0)
        av = a["registries"].get(rk, 0)
        if av != bv:
            reg_deltas[rk] = {"before": bv, "after": av, "delta": av - bv}
    if reg_deltas:
        deltas["registries"] = reg_deltas
    return {
        "ok": True,
        "before": before_label,
        "after": after_label,
        "changed": bool(deltas),
        "deltas": deltas,
    }
