"""Static anti-drift auditor and counter syncer between server.py, Java suites, and /mycelial-codemode docs."""

from __future__ import annotations

import argparse
import ast
import collections
import json
import re
import sys
from pathlib import Path
from typing import Any

_GAME_TEST_ANN_RE = re.compile(r"@GameTest\b(?:\(([^)]*)\))?")
_BATCH_ARG_RE = re.compile(r'batch\s*=\s*"([^"]+)"')
_JUNIT_ANN_RE = re.compile(r"@Test\b")
_JMH_ANN_RE = re.compile(r"@Benchmark\b")

_STUDIO_TEST_LABELS: tuple[tuple[str, str], ...] = (
    ("model_studio", "Model Studio"),
    ("texture_studio", "Texture Studio"),
    ("particle_studio", "Particle Studio"),
    ("sound_studio", "Sound Studio v9"),
    ("codex_studio", "Codex Studio"),
)


def _iter_java_files(root: Path) -> list[Path]:
    if not root.is_dir():
        return []
    return sorted(root.rglob("*.java"))


def _is_tool_decorator(dec: ast.expr) -> ast.Call | None:
    if isinstance(dec, ast.Call):
        if isinstance(dec.func, ast.Name) and dec.func.id == "_tool":
            return dec
        if isinstance(dec.func, ast.Attribute) and dec.func.attr == "_tool":
            return dec
    return None


def _call_name(call: ast.Call) -> str | None:
    if isinstance(call.func, ast.Name):
        return call.func.id
    if isinstance(call.func, ast.Attribute):
        return call.func.attr
    return None


def collect_codemode_facts(repo_root: Path) -> dict[str, Any]:
    """Inspect server.py + tools/*.py AST and Java test/benchmark sources without importing FastMCP."""
    mcp_dir = repo_root / "scripts" / "mcp"
    mcp_files = [mcp_dir / "server.py"]
    tools_dir = mcp_dir / "tools"
    if tools_dir.is_dir():
        mcp_files.extend(p for p in sorted(tools_dir.glob("*.py")) if p.name != "__init__.py")

    tools: dict[str, list[str]] = {}
    tag_tools: dict[str, list[str]] = collections.defaultdict(list)
    resources: list[str] = []
    cached_tools: list[str] = []
    blocking_sync_tools: list[str] = []

    for py_file in mcp_files:
        if not py_file.is_file():
            continue
        src = py_file.read_text(encoding="utf-8")
        tree = ast.parse(src, filename=str(py_file))

        for node in ast.walk(tree):
            if not isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)):
                continue
            is_tool = False
            tool_tags: list[str] = []
            for dec in node.decorator_list:
                tool_dec = _is_tool_decorator(dec)
                if tool_dec is not None:
                    is_tool = True
                    for kw in tool_dec.keywords:
                        if kw.arg == "tags":
                            tool_tags = sorted(str(t) for t in ast.literal_eval(kw.value))
                elif (
                    isinstance(dec, ast.Call)
                    and isinstance(dec.func, ast.Attribute)
                    and dec.func.attr == "resource"
                    and dec.args
                ):
                    resources.append(str(ast.literal_eval(dec.args[0])))

            if not is_tool:
                continue

            tools[node.name] = tool_tags
            for tag in tool_tags:
                tag_tools[tag].append(node.name)

            uses_cache_set = False
            uses_sync_subproc = False
            for child in ast.walk(node):
                if isinstance(child, ast.Call):
                    cname = _call_name(child)
                    if cname == "_cache_set":
                        uses_cache_set = True
                    elif cname == "_run_subprocess":
                        uses_sync_subproc = True
            if uses_cache_set:
                cached_tools.append(node.name)
            if isinstance(node, ast.FunctionDef) and uses_sync_subproc and not node.name.startswith("run_"):
                blocking_sync_tools.append(node.name)

    tag_counts = {tag: len(names) for tag, names in sorted(tag_tools.items())}
    sorted_tag_tools = {tag: names for tag, names in sorted(tag_tools.items())}

    # Scan JUnit tests
    junit_count = 0
    junit_suites = 0
    for java_file in _iter_java_files(repo_root / "src" / "test" / "java"):
        text = java_file.read_text(encoding="utf-8", errors="replace")
        matches = _JUNIT_ANN_RE.findall(text)
        if matches:
            junit_suites += 1
            junit_count += len(matches)

    # Scan NeoForge @GameTest methods and batches
    gametest_count = 0
    gametest_batch_counts: dict[str, int] = collections.Counter()
    for java_file in _iter_java_files(repo_root / "src" / "main" / "java" / "com" / "alex" / "mycelialmind"):
        text = java_file.read_text(encoding="utf-8", errors="replace")
        if "@GameTest" not in text:
            continue
        for match in _GAME_TEST_ANN_RE.finditer(text):
            gametest_count += 1
            args_str = match.group(1) or ""
            bm = _BATCH_ARG_RE.search(args_str)
            gametest_batch_counts[bm.group(1) if bm else "defaultBatch"] += 1

    # Scan JMH @Benchmark methods
    jmh_count = 0
    jmh_classes: list[str] = []
    for java_file in _iter_java_files(repo_root / "src" / "jmh" / "java"):
        text = java_file.read_text(encoding="utf-8", errors="replace")
        matches = _JMH_ANN_RE.findall(text)
        if matches:
            jmh_count += len(matches)
            cls_m = re.search(r"\bclass\s+([A-Za-z0-9_]+)", text)
            jmh_classes.append(cls_m.group(1) if cls_m else java_file.stem)

    # Scan Python Studio unittest methods via pure AST (avoids importing numpy/PIL/scipy)
    studio_test_counts: dict[str, int] = {}
    for studio_key, _ in _STUDIO_TEST_LABELS:
        studio_dir = repo_root / "scripts" / studio_key
        count = 0
        if studio_dir.is_dir():
            for test_file in sorted(studio_dir.rglob("test_*.py")):
                try:
                    mod_tree = ast.parse(test_file.read_text(encoding="utf-8", errors="replace"), filename=str(test_file))
                except SyntaxError:
                    continue
                for node in ast.walk(mod_tree):
                    if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)) and node.name.startswith("test_"):
                        count += 1
        studio_test_counts[studio_key] = count

    skills_dir = repo_root / ".agents" / "skills"
    skill_count = sum(1 for p in skills_dir.glob("*/SKILL.md") if p.is_file()) if skills_dir.is_dir() else 0
    tools_dir = repo_root / "scripts" / "mcp" / "tools"
    tool_modules = (
        sorted(p.stem for p in tools_dir.glob("*.py") if p.is_file() and p.stem != "__init__")
        if tools_dir.is_dir()
        else []
    )

    return {
        "tool_count": len(tools),
        "tool_modules": tool_modules,
        "tools": sorted(tools),
        "tag_count": len(tag_counts),
        "tag_counts": tag_counts,
        "tag_tools": sorted_tag_tools,
        "resource_count": len(resources),
        "resources": resources,
        "skill_count": skill_count,
        "cached_tools": sorted(cached_tools),
        "cached_tools_count": len(cached_tools),
        "blocking_sync_tools": sorted(blocking_sync_tools),
        "junit_count": junit_count,
        "junit_suites": junit_suites,
        "gametest_count": gametest_count,
        "gametest_batches": len(gametest_batch_counts),
        "gametest_batch_counts": dict(sorted(gametest_batch_counts.items())),
        "jmh_count": jmh_count,
        "jmh_class_count": len(jmh_classes),
        "jmh_classes": sorted(jmh_classes),
        "studio_test_counts": studio_test_counts,
    }


def _check_int_match(
    errors: list[str],
    rel_path: str,
    text: str,
    pattern: str,
    expected: int,
    label: str,
) -> None:
    match = re.search(pattern, text, re.MULTILINE)
    if not match:
        errors.append(f"{rel_path}: missing expected pattern for {label} ({pattern})")
        return
    actual = int(match.group(1))
    if actual != expected:
        errors.append(f"{rel_path}: {label} is {actual}, expected {expected}")


def _check_pair_match(
    errors: list[str],
    rel_path: str,
    text: str,
    pattern: str,
    expected_first: int,
    expected_second: int,
    label: str,
) -> None:
    match = re.search(pattern, text)
    if not match:
        errors.append(f"{rel_path}: missing expected pattern for {label} ({pattern})")
        return
    first, second = int(match.group(1)), int(match.group(2))
    if (first, second) != (expected_first, expected_second):
        errors.append(
            f"{rel_path}: {label} is ({first}, {second}), expected ({expected_first}, {expected_second})"
        )


def audit_codemode_sync(repo_root: Path, strict_tests: bool = False) -> dict[str, Any]:
    """Audit sync between server.py/Java test counts and mycelial-codemode skill docs.

    Hard bridge contract mismatches (tool_count, tag counts/members, resource_count,
    cached_tools_count, blocking_sync_tools) always fail in `contract_errors`.
    Java test-matrix count drift (JUnit/GameTest/JMH) populates `test_warnings` unless
    `strict_tests=True`, in which case it also fails `ok`.
    """
    facts = collect_codemode_facts(repo_root)
    contract_errors: list[str] = []
    test_warnings: list[str] = []

    if facts["blocking_sync_tools"]:
        contract_errors.append(
            f"scripts/mcp/server.py: synchronous blocking @tool subprocess functions found: {facts['blocking_sync_tools']}"
        )

    rel_skill = ".agents/skills/mycelial-codemode/SKILL.md"
    rel_cat = ".agents/skills/mycelial-codemode/references/catalog-and-sandbox.md"
    rel_matrix = ".agents/skills/mycelial-codemode/references/test-matrix.md"
    rel_playbooks = ".agents/skills/mycelial-codemode/references/audit-playbooks.md"
    rel_readme = "scripts/mcp/README.md"

    def read_rel(rel: str) -> str:
        path = repo_root / rel
        if not path.is_file():
            contract_errors.append(f"{rel}: file missing")
            return ""
        return path.read_text(encoding="utf-8")

    skill_text = read_rel(rel_skill)
    cat_text = read_rel(rel_cat)
    matrix_text = read_rel(rel_matrix)
    playbooks_text = read_rel(rel_playbooks)
    readme_text = read_rel(rel_readme)

    tool_count = facts["tool_count"]
    resource_count = facts["resource_count"]
    cached_count = facts["cached_tools_count"]
    tag_counts = facts["tag_counts"]
    tag_tools = facts["tag_tools"]

    if skill_text:
        _check_int_match(contract_errors, rel_skill, skill_text, r"las\s+(\d+)\s+herramientas", tool_count, "frontmatter tool_count")
        _check_int_match(contract_errors, rel_skill, skill_text, r"expone\s+\*\*(\d+)\s+herramientas\*\*", tool_count, "intro tool_count")
        _check_int_match(contract_errors, rel_skill, skill_text, r"of\s+(\d+)\s+tools\b", tool_count, "search example tool_count")
        _check_int_match(contract_errors, rel_skill, skill_text, r"`tool_count=(\d+)`", tool_count, "health check tool_count")
        _check_int_match(contract_errors, rel_skill, skill_text, r"solo\s+las\s+(\d+)\s+herramientas\s+del\s+bridge", tool_count, "sandbox note tool_count")
        _check_int_match(contract_errors, rel_skill, skill_text, r'get_bridge_health\(\)\["tool_count"\]`\s*\(\*\*(\d+)\*\*\)', tool_count, "maintenance canonical tool_count")
        _check_int_match(contract_errors, rel_skill, skill_text, r"Recursos MCP de solo lectura\s+\((\d+)\):", resource_count, "SKILL resource_count")
        _check_pair_match(
            contract_errors,
            rel_skill,
            skill_text,
            r"Ejecución Rápida\s+`(\d+)/(\d+)`",
            facts["skill_count"],
            facts["skill_count"],
            "SKILL quick execution skill_count",
        )
        _check_pair_match(
            contract_errors,
            rel_skill,
            skill_text,
            r"cubre las\s+`(\d+)/(\d+)`\s+skills",
            facts["skill_count"],
            facts["skill_count"],
            "SKILL run_skill_dod skill_count",
        )

        tags_line_m = re.search(r"`list_tool_tags\(\)` da los grupos semánticos \(([^\n)]+)\)", skill_text)
        if not tags_line_m:
            contract_errors.append(f"{rel_skill}: missing `list_tool_tags()` tag count summary in section 6")
        else:
            doc_tags = {tag: int(cnt) for tag, cnt in re.findall(r"`([a-z0-9_]+)`\s+(\d+)", tags_line_m.group(1))}
            if doc_tags != tag_counts:
                contract_errors.append(f"{rel_skill}: section 6 tag counts {doc_tags} != server.py {tag_counts}")

        mods_m = re.search(r"scripts/mcp/tools/\{([^}]+)\}\.py", skill_text)
        actual_mods = sorted(facts.get("tool_modules", []))
        if not mods_m:
            contract_errors.append(f"{rel_skill}: missing `scripts/mcp/tools/{{...}}.py` module list")
        else:
            doc_mods = sorted(m.strip() for m in mods_m.group(1).split(",") if m.strip())
            if doc_mods != actual_mods:
                contract_errors.append(f"{rel_skill}: tool modules {doc_mods} != disk {actual_mods}")

        _check_pair_match(
            test_warnings,
            rel_skill,
            skill_text,
            r"matriz de\s+(\d+)\s+JUnit\s*/\s*(\d+)\s+GameTests",
            facts["junit_count"],
            facts["gametest_count"],
            "frontmatter JUnit/GameTests",
        )
        _check_pair_match(
            test_warnings,
            rel_skill,
            skill_text,
            r"\((\d+)\s+JUnit,\s*(\d+)\s+GameTests,",
            facts["junit_count"],
            facts["gametest_count"],
            "router table JUnit/GameTests",
        )

    if cat_text:
        _check_int_match(contract_errors, rel_cat, cat_text, r"El bridge registra \*\*(\d+)\s+herramientas\*\*", tool_count, "header tool_count")
        _check_int_match(contract_errors, rel_cat, cat_text, r"resuelve las\s+(\d+)\s+del catálogo", tool_count, "get_schema tool_count")
        _check_int_match(contract_errors, rel_cat, cat_text, r"Se cachean\s+\*\*(\d+)\*\*\s+herramientas", cached_count, "cached_tools_count")
        _check_int_match(contract_errors, rel_cat, cat_text, r"\(`(\d+)`\s+totales\)", resource_count, "resources total")
        _check_int_match(contract_errors, rel_cat, cat_text, r"de las\s+(\d+)\s+herramientas", tool_count, "mycelial://bridge/tools count")

        cat_tag_counts: dict[str, int] = {}
        for row_m in re.finditer(r"^\|\s*`([a-z0-9_]+)`\s*\|\s*(\d+)\s*\|\s*([^\n|]+)\|", cat_text, re.MULTILINE):
            tag_name = row_m.group(1)
            row_count = int(row_m.group(2))
            row_tools = set(re.findall(r"`([a-z0-9_]+)`", row_m.group(3)))
            cat_tag_counts[tag_name] = row_count
            expected_tools = set(tag_tools.get(tag_name, []))
            if row_tools != expected_tools:
                missing = sorted(expected_tools - row_tools)
                extra = sorted(row_tools - expected_tools)
                contract_errors.append(
                    f"{rel_cat}: tag `{tag_name}` tools drift (missing={missing}, extra={extra})"
                )
        if cat_tag_counts != tag_counts:
            contract_errors.append(f"{rel_cat}: section 1 tag counts {cat_tag_counts} != server.py {tag_counts}")

    if matrix_text:
        _check_int_match(contract_errors, rel_matrix, matrix_text, r"Handshake `CodeMode`,\s*(\d+)\s+tools", tool_count, "FastMCP Bridge E2E tool_count")
        _check_pair_match(
            test_warnings,
            rel_matrix,
            matrix_text,
            r"\(`(\d+)`\s+JUnit,\s*`(\d+)`\s+`@GameTest`",
            facts["junit_count"],
            facts["gametest_count"],
            "test-matrix intro JUnit/GameTests",
        )
        _check_pair_match(
            test_warnings,
            rel_matrix,
            matrix_text,
            r"Pruebas Headless JUnit 6 \(\*\*(\d+)\*\* tests en \*\*(\d+)\*\* suites",
            facts["junit_count"],
            facts["junit_suites"],
            "test-matrix JUnit heading",
        )
        _check_pair_match(
            test_warnings,
            rel_matrix,
            matrix_text,
            r"`@GameTest` NeoForge \(\*\*(\d+)\*\* tests en \*\*(\d+)\*\* batches",
            facts["gametest_count"],
            facts["gametest_batches"],
            "test-matrix GameTest heading",
        )
        _check_int_match(
            test_warnings,
            rel_matrix,
            matrix_text,
            r"Batches registrados \(`(\d+)` totales\)",
            facts["gametest_batches"],
            "test-matrix GameTest batches table",
        )
        sec2_m = re.search(r"Batches registrados[^\n]*\n(.*?)(?=\n##\s+3\.|\Z)", matrix_text, re.DOTALL)
        if sec2_m:
            doc_batches: dict[str, int | None] = {}
            for row_m in re.finditer(r"^\|\s*[^|\n]+\|\s*([^|\n]+)\|", sec2_m.group(1), re.MULTILINE):
                for bm in re.finditer(r"`([A-Za-z_][A-Za-z0-9_]*)`(?:\s*\((\d+)\))?", row_m.group(1)):
                    doc_batches[bm.group(1)] = int(bm.group(2)) if bm.group(2) else None
            actual_batches = facts["gametest_batch_counts"]
            missing_batches = sorted(b for b in actual_batches if b not in doc_batches)
            stale_batches = sorted(b for b in doc_batches if b not in actual_batches)
            count_mismatches = {
                b: {"doc": doc_batches[b], "actual": actual_batches[b]}
                for b in sorted(set(actual_batches) & set(doc_batches))
                if doc_batches[b] is not None and doc_batches[b] != actual_batches[b]
            }
            if missing_batches:
                test_warnings.append(f"{rel_matrix}: undocumented @GameTest batches: {missing_batches}")
            if stale_batches:
                test_warnings.append(f"{rel_matrix}: stale @GameTest batches listed: {stale_batches}")
            if count_mismatches:
                test_warnings.append(f"{rel_matrix}: @GameTest batch count mismatches: {count_mismatches}")
        _check_int_match(
            test_warnings,
            rel_matrix,
            matrix_text,
            r"\|\s*(\d+)\s*`@Benchmark`",
            facts["jmh_count"],
            "test-matrix JMH @Benchmark count",
        )
        for studio_key, studio_label in _STUDIO_TEST_LABELS:
            _check_int_match(
                test_warnings,
                rel_matrix,
                matrix_text,
                rf"^\|\s*{re.escape(studio_label)}\s*\|[^|\n]+\|\s*(\d+)\s*\|",
                facts["studio_test_counts"][studio_key],
                f"test-matrix {studio_label} tests",
            )

    if playbooks_text:
        _check_pair_match(
            test_warnings,
            rel_playbooks,
            playbooks_text,
            r"suites JUnit \(`(\d+)` en `(\d+)` suites\)",
            facts["junit_count"],
            facts["junit_suites"],
            "audit-playbooks JUnit summary",
        )
        _check_pair_match(
            test_warnings,
            rel_playbooks,
            playbooks_text,
            r"batches `@GameTest` \(`(\d+)` en `(\d+)` batches\)",
            facts["gametest_count"],
            facts["gametest_batches"],
            "audit-playbooks GameTest summary",
        )

    if readme_text:
        _check_int_match(contract_errors, rel_readme, readme_text, r"`tool_count=(\d+)`", tool_count, "README tool_count")
        _check_int_match(
            contract_errors,
            rel_readme,
            readme_text,
            r"Skills del proyecto \(`(\d+)` totales\)",
            facts["skill_count"],
            "README skill_count",
        )
        readme_mods_m = re.search(r"scripts/mcp/tools/\{([^}]+)\}\.py", readme_text)
        actual_mods = sorted(facts.get("tool_modules", []))
        if not readme_mods_m:
            contract_errors.append(f"{rel_readme}: missing `scripts/mcp/tools/{{...}}.py` module list")
        else:
            readme_mods = sorted(m.strip() for m in readme_mods_m.group(1).split(",") if m.strip())
            if readme_mods != actual_mods:
                contract_errors.append(f"{rel_readme}: tool modules {readme_mods} != disk {actual_mods}")
        _check_pair_match(
            test_warnings,
            rel_readme,
            readme_text,
            r"`list_gametests` \(`batch_filter`,\s*(\d+)\s+tests\s*/\s*(\d+)\s+batches\)",
            facts["gametest_count"],
            facts["gametest_batches"],
            "README GameTest counts",
        )
        _check_pair_match(
            test_warnings,
            rel_readme,
            readme_text,
            r"`list_unit_tests` \(`suite_filter`,\s*(\d+)\s+tests JUnit 6\s*/\s*(\d+)\s+suites\)",
            facts["junit_count"],
            facts["junit_suites"],
            "README JUnit counts",
        )

    ok = not contract_errors and (not strict_tests or not test_warnings)
    return {
        "ok": ok,
        "contract_ok": not contract_errors,
        "tests_ok": not test_warnings,
        "strict_tests": strict_tests,
        "contract_errors": contract_errors,
        "test_warnings": test_warnings,
        "facts": {
            k: v
            for k, v in facts.items()
            if k not in {"tools", "tag_tools", "resources", "gametest_batch_counts"}
        },
    }


def _sub_n(text: str, pattern: str, replacement: str) -> str:
    return re.sub(pattern, replacement, text, count=1)


def sync_codemode_docs(repo_root: Path, dry_run: bool = False) -> dict[str, Any]:
    """Deterministically synchronize tool, tag, resource, cache, and test counts in docs."""
    facts = collect_codemode_facts(repo_root)
    tool_count = facts["tool_count"]
    resource_count = facts["resource_count"]
    cached_count = facts["cached_tools_count"]
    tag_counts = facts["tag_counts"]
    tag_tools = facts["tag_tools"]
    junit_count = facts["junit_count"]
    junit_suites = facts["junit_suites"]
    gt_count = facts["gametest_count"]
    gt_batches = facts["gametest_batches"]
    jmh_count = facts["jmh_count"]
    jmh_classes = facts["jmh_class_count"]

    changed_files: list[str] = []

    def update_file(rel: str, transform: Any) -> None:
        path = repo_root / rel
        if not path.is_file():
            return
        old = path.read_text(encoding="utf-8")
        new = transform(old)
        if new != old:
            changed_files.append(rel)
            if not dry_run:
                path.write_text(new, encoding="utf-8", newline="\n")

    def sync_skill(text: str) -> str:
        skill_count = facts["skill_count"]
        text = _sub_n(text, r"las\s+\d+\s+herramientas", f"las {tool_count} herramientas")
        text = _sub_n(text, r"expone\s+\*\*\d+\s+herramientas\*\*", f"expone **{tool_count} herramientas**")
        text = _sub_n(text, r"Recursos MCP de solo lectura\s+\(\d+\):", f"Recursos MCP de solo lectura ({resource_count}):")
        text = _sub_n(text, r"`tool_count=\d+`", f"`tool_count={tool_count}`")
        text = _sub_n(text, r"of\s+\d+\s+tools\b", f"of {tool_count} tools")
        text = _sub_n(text, r"solo\s+las\s+\d+\s+herramientas\s+del\s+bridge", f"solo las {tool_count} herramientas del bridge")
        text = _sub_n(
            text,
            r'get_bridge_health\(\)\["tool_count"\]`\s*\(\*\*\d+\*\*\)',
            f'get_bridge_health()["tool_count"]` (**{tool_count}**)',
        )
        text = _sub_n(text, r"Ejecución Rápida\s+`\d+/\d+`", f"Ejecución Rápida `{skill_count}/{skill_count}`")
        text = _sub_n(text, r"cubre las\s+`\d+/\d+`\s+skills", f"cubre las `{skill_count}/{skill_count}` skills")
        text = _sub_n(text, r"matriz de\s+\d+\s+JUnit\s*/\s*\d+\s+GameTests", f"matriz de {junit_count} JUnit / {gt_count} GameTests")
        text = _sub_n(
            text,
            r"\(\d+\s+JUnit,\s*\d+\s+GameTests,\s*\d+\s+suites JMH",
            f"({junit_count} JUnit, {gt_count} GameTests, {jmh_classes} suites JMH",
        )

        def replace_tag_list(m: re.Match[str]) -> str:
            existing_order = re.findall(r"`([a-z0-9_]+)`\s+\d+", m.group(1))
            ordered_tags = [t for t in existing_order if t in tag_counts]
            for t in sorted(tag_counts):
                if t not in ordered_tags:
                    ordered_tags.append(t)
            joined = ", ".join(f"`{t}` {tag_counts[t]}" for t in ordered_tags)
            return f"`list_tool_tags()` da los grupos semánticos ({joined})"

        return _sub_n(text, r"`list_tool_tags\(\)` da los grupos semánticos \(([^\n)]+)\)", replace_tag_list)

    def sync_catalog(text: str) -> str:
        text = _sub_n(text, r"El bridge registra \*\*\d+\s+herramientas\*\*", f"El bridge registra **{tool_count} herramientas**")
        text = _sub_n(text, r"resuelve las\s+\d+\s+del catálogo", f"resuelve las {tool_count} del catálogo")
        text = _sub_n(text, r"Se cachean\s+\*\*\d+\*\*\s+herramientas", f"Se cachean **{cached_count}** herramientas")
        text = _sub_n(text, r"\(`\d+`\s+totales\)", f"(`{resource_count}` totales)")
        text = _sub_n(text, r"de las\s+\d+\s+herramientas", f"de las {tool_count} herramientas")

        def replace_tag_row(m: re.Match[str]) -> str:
            tag = m.group(1)
            if tag not in tag_tools:
                return m.group(0)
            existing_names = re.findall(r"`([a-z0-9_]+)`", m.group(2))
            actual_set = set(tag_tools[tag])
            ordered = [name for name in existing_names if name in actual_set]
            for name in tag_tools[tag]:
                if name not in ordered:
                    ordered.append(name)
            tools_str = ", ".join(f"`{name}`" for name in ordered)
            return f"| `{tag}` | {len(ordered)} | {tools_str} |"

        return re.sub(
            r"^\|\s*`([a-z0-9_]+)`\s*\|\s*\d+\s*\|\s*([^\n|]+)\|",
            replace_tag_row,
            text,
            flags=re.MULTILINE,
        )

    def sync_matrix(text: str) -> str:
        text = _sub_n(text, r"\(`\d+`\s+JUnit,\s*`\d+`\s+`@GameTest`", f"(`{junit_count}` JUnit, `{gt_count}` `@GameTest`")
        text = _sub_n(text, r"\d+\s+suites JMH", f"{jmh_classes} suites JMH")
        text = _sub_n(
            text,
            r"Pruebas Headless JUnit 6 \(\*\*\d+\*\* tests en \*\*\d+\*\* suites",
            f"Pruebas Headless JUnit 6 (**{junit_count}** tests en **{junit_suites}** suites",
        )
        text = _sub_n(
            text,
            r"`@GameTest` NeoForge \(\*\*\d+\*\* tests en \*\*\d+\*\* batches",
            f"`@GameTest` NeoForge (**{gt_count}** tests en **{gt_batches}** batches",
        )
        text = _sub_n(text, r"Batches registrados \(`\d+` totales\)", f"Batches registrados (`{gt_batches}` totales)")
        text = _sub_n(text, r"\|\s*\d+\s*`@Benchmark`", f"| {jmh_count} `@Benchmark`")
        studio_counts = facts.get("studio_test_counts", {})
        for studio_key, studio_label in _STUDIO_TEST_LABELS:
            if studio_key in studio_counts:
                cnt = studio_counts[studio_key]
                text = re.sub(
                    rf"^(\|\s*{re.escape(studio_label)}\s*\|[^|\n]+\|\s*)\d+(\s*\|)",
                    rf"\g<1>{cnt}\g<2>",
                    text,
                    count=1,
                    flags=re.MULTILINE,
                )
                if studio_key == "model_studio":
                    text = _sub_n(text, r"\(`\d+`\s+pruebas en conjunto;", f"(`{cnt}` pruebas en conjunto;")
        return _sub_n(text, r"Handshake `CodeMode`,\s*\d+\s+tools", f"Handshake `CodeMode`, {tool_count} tools")

    def sync_playbooks(text: str) -> str:
        text = _sub_n(text, r"suites JUnit \(`\d+` en `\d+` suites\)", f"suites JUnit (`{junit_count}` en `{junit_suites}` suites)")
        return _sub_n(text, r"batches `@GameTest` \(`\d+` en `\d+` batches\)", f"batches `@GameTest` (`{gt_count}` en `{gt_batches}` batches)")

    def sync_readme(text: str) -> str:
        text = _sub_n(
            text,
            r"`list_gametests` \(`batch_filter`,\s*\d+\s+tests\s*/\s*\d+\s+batches\)",
            f"`list_gametests` (`batch_filter`, {gt_count} tests / {gt_batches} batches)",
        )
        text = _sub_n(
            text,
            r"`list_unit_tests` \(`suite_filter`,\s*\d+\s+tests JUnit 6\s*/\s*\d+\s+suites\)",
            f"`list_unit_tests` (`suite_filter`, {junit_count} tests JUnit 6 / {junit_suites} suites)",
        )
        return _sub_n(text, r"`tool_count=\d+`", f"`tool_count={tool_count}`")

    update_file(".agents/skills/mycelial-codemode/SKILL.md", sync_skill)
    update_file(".agents/skills/mycelial-codemode/references/catalog-and-sandbox.md", sync_catalog)
    update_file(".agents/skills/mycelial-codemode/references/test-matrix.md", sync_matrix)
    update_file(".agents/skills/mycelial-codemode/references/audit-playbooks.md", sync_playbooks)
    update_file("scripts/mcp/README.md", sync_readme)

    return {
        "ok": True,
        "dry_run": dry_run,
        "changed_files": changed_files,
        "facts": {
            k: v
            for k, v in facts.items()
            if k not in {"tools", "tag_tools", "resources", "gametest_batch_counts"}
        },
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Audit or sync /mycelial-codemode docs with server.py & Java suites.")
    mode_group = parser.add_mutually_exclusive_group()
    mode_group.add_argument("--check", action="store_true", help="Verify bridge contract (default).")
    mode_group.add_argument("--sync", action="store_true", help="Synchronize counters and tag tables in skill docs.")
    parser.add_argument("--strict", action="store_true", help="Fail if Java test-matrix counts drift during --check.")
    parser.add_argument("--dry-run", action="store_true", help="Compute --sync changes without writing files.")
    parser.add_argument("--json", action="store_true", help="Emit structured JSON output.")
    args = parser.parse_args(argv)

    repo_root = Path(__file__).resolve().parents[2]
    if args.sync:
        result = sync_codemode_docs(repo_root, dry_run=args.dry_run)
        if args.json:
            print(json.dumps(result, indent=2, ensure_ascii=False))
        else:
            mode_label = "DRY-RUN" if args.dry_run else "SYNC"
            print(f"{mode_label}: updated {len(result['changed_files'])} file(s): {result['changed_files']}")
        return 0

    report = audit_codemode_sync(repo_root, strict_tests=args.strict)
    if args.json:
        print(json.dumps(report, indent=2, ensure_ascii=False))
    else:
        for err in report["contract_errors"]:
            print(f"ERROR: {err}")
        for warn in report["test_warnings"]:
            level = "ERROR" if args.strict else "WARN"
            print(f"{level}: {warn}")
        facts = report["facts"]
        if report["ok"]:
            print(
                f"OK: CodeMode bridge contract synced "
                f"({facts['tool_count']} tools, {facts['tag_count']} tags, "
                f"{facts['resource_count']} resources, cached={facts['cached_tools_count']}; "
                f"JUnit={facts['junit_count']}/{facts['junit_suites']}, "
                f"GameTests={facts['gametest_count']}/{facts['gametest_batches']}, "
                f"JMH={facts['jmh_count']}/{facts['jmh_class_count']})."
            )
    return 0 if report["ok"] else 1


if __name__ == "__main__":
    sys.exit(main())
