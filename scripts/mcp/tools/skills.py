"""Workspace Open Agent Skills discovery, routing, validation, and DoD MCP tools."""

from __future__ import annotations

import asyncio
import contextlib
import io
import time
from pathlib import Path
from typing import Any, Callable

import server as _s

__all__ = [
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
]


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
    raw_results = await asyncio.gather(*(_s._invoke_preflight_check(fn) for _, fn in steps))
    results: dict[str, Any] = {}
    failed: list[str] = []
    for (name, _), raw in zip(steps, raw_results):
        compact = _s._compact_preflight_result(raw)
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
    """Universal skill Definition-of-Done runner dispatching any workspace skill via CodeMode."""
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
            ("deslop", lambda: _s.run_deslop_check(base_ref="origin/main")),
        ],
        "mycelial-hyphal-physics": [
            ("deslop", lambda: _s.run_deslop_check(base_ref="origin/main")),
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
            ("bridge_health", lambda: _s.get_bridge_health()),
            ("diagnostic_artifacts", lambda: _s.list_diagnostic_artifacts()),
        ],
        "mycelial-codemode": [
            ("validate_skills", lambda: _s.validate_skills()),
            ("codemode_sync", lambda: _s.audit_codemode_sync(strict_tests=False)),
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
            ("deslop", lambda: _s.run_deslop_check(base_ref="origin/main")),
        ],
        "blockbench-mcp": [
            ("blockbench_status", lambda: _s.get_blockbench_status(auto_launch=False)),
            ("assets", lambda: _s.audit_mod_assets()),
            ("uv_manifest", lambda: _s.get_uv_manifest()),
        ],
        "antislop": [
            ("validate_skills", lambda: _s.validate_skills()),
            ("deslop", lambda: _s.run_deslop_check(base_ref="origin/main")),
        ],
        "antislop-ui": [
            ("validate_skills", lambda: _s.validate_skills()),
        ],
        "antislop-copywriting": [
            ("deslop", lambda: _s.run_deslop_check(base_ref="origin/main")),
        ],
        "antislop-code": [
            ("deslop", lambda: _s.run_deslop_check(base_ref="origin/main")),
        ],
        "antislop-human": [
            ("validate_skills", lambda: _s.validate_skills()),
        ],
        "antislop-layoutmobile": [
            ("validate_skills", lambda: _s.validate_skills()),
        ],
        "antislop-pixel": [
            ("validate_skills", lambda: _s.validate_skills()),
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
