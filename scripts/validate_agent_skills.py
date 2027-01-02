"""Validate all workspace .agents/skills/*/SKILL.md against Open Agent Skills conventions."""

from __future__ import annotations

import json
import os
import re
import sys
from pathlib import Path

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
if REPO_ROOT not in sys.path:
    sys.path.insert(0, REPO_ROOT)
MCP_SCRIPTS_DIR = os.path.join(REPO_ROOT, "scripts", "mcp")
if MCP_SCRIPTS_DIR not in sys.path:
    sys.path.insert(0, MCP_SCRIPTS_DIR)

from codemode_sync import audit_codemode_sync, collect_codemode_facts  # noqa: E402

SKILLS_DIR = os.path.join(REPO_ROOT, ".agents", "skills")
MAX_SKILL_MD_BYTES = 32_768
MAX_PROJECT_SKILL_MD_BYTES = 12_288
NAME_RE = re.compile(r"^[a-z0-9]+(?:-[a-z0-9]+)*$")
FENCED_CODE_RE = re.compile(r"```[\s\S]*?```")
MD_LINK_RE = re.compile(r"\[[^\]]+\]\(([^)\s]+)\)")
SKILL_PATH_RE = re.compile(r"\.agents/skills/[a-z0-9-]+/(?:SKILL\.md|references/[a-z0-9._/-]+\.md)")
IGNORED_SCHEMES = ("http://", "https://", "mailto:", "file://", "mycelial://")


def validate_markdown_links(skill_dir: str) -> int:
    """Validate relative Markdown links inside a skill folder and reject orphan references/ files."""
    checked = 0
    referenced_abs: set[str] = set()
    for root, _, files in os.walk(skill_dir):
        for fname in sorted(files):
            if not fname.endswith(".md"):
                continue
            md_path = os.path.join(root, fname)
            with open(md_path, "r", encoding="utf-8") as f:
                stripped = FENCED_CODE_RE.sub("", f.read())
            for match in MD_LINK_RE.finditer(stripped):
                raw_target = match.group(1)
                if raw_target.startswith("#") or raw_target.startswith(IGNORED_SCHEMES):
                    continue
                target_path = raw_target.split("#", 1)[0]
                if not target_path:
                    continue
                checked += 1
                resolved = os.path.normpath(os.path.join(root, target_path))
                if not os.path.exists(resolved):
                    rel_md = os.path.relpath(md_path, REPO_ROOT).replace("\\", "/")
                    raise AssertionError(f"{rel_md}: broken link '{raw_target}' -> '{resolved}'")
                referenced_abs.add(os.path.normcase(os.path.abspath(resolved)))

    refs_dir = os.path.join(skill_dir, "references")
    if os.path.isdir(refs_dir):
        for root, _, files in os.walk(refs_dir):
            for fname in sorted(files):
                if not fname.endswith(".md"):
                    continue
                ref_path = os.path.join(root, fname)
                if os.path.normcase(os.path.abspath(ref_path)) not in referenced_abs:
                    rel_ref = os.path.relpath(ref_path, REPO_ROOT).replace("\\", "/")
                    raise AssertionError(f"{rel_ref}: orphan reference doc not linked from SKILL.md or sibling docs")
    return checked


def parse_frontmatter(text: str) -> dict[str, str]:
    lines = text.splitlines()
    if not lines or lines[0].strip() != "---":
        raise ValueError("Missing opening YAML frontmatter '---'")
    end_idx = None
    for i in range(1, len(lines)):
        if lines[i].strip() == "---":
            end_idx = i
            break
    if end_idx is None:
        raise ValueError("Missing closing YAML frontmatter '---'")

    data: dict[str, str] = {}
    current_key: str | None = None
    buf: list[str] = []
    for line in lines[1:end_idx]:
        if ":" in line and not line.startswith((" ", "\t")):
            if current_key is not None:
                data[current_key] = " ".join(buf).strip()
            k, v = line.split(":", 1)
            current_key = k.strip()
            v_clean = v.strip()
            buf = [] if v_clean in (">-", "|", ">", "|-") else [v_clean]
        elif current_key is not None:
            buf.append(line.strip())
    if current_key is not None:
        data[current_key] = " ".join(buf).strip()
    return data


_HOOK_EVENTS = frozenset({
    "SessionStart",
    "PreToolUse",
    "PostToolUse",
    "PreInvocation",
    "PostInvocation",
    "Stop",
})
_GROUPED_HOOK_EVENTS = frozenset({"PreToolUse", "PostToolUse"})


def validate_hooks_json(repo_root: Path) -> tuple[int, int]:
    """Validate `.agents/hooks.json` structure and relative handler script paths."""
    hooks_path = repo_root / ".agents" / "hooks.json"
    if not hooks_path.is_file():
        return 0, 0

    data = json.loads(hooks_path.read_text(encoding="utf-8"))
    assert isinstance(data, dict), ".agents/hooks.json: top-level JSON must be an object"
    hook_count = 0
    handler_count = 0

    for hook_name, spec in data.items():
        assert isinstance(spec, dict), f".agents/hooks.json[{hook_name}]: must be an object"
        hook_count += 1
        for event_name, entries in spec.items():
            if event_name == "enabled":
                assert isinstance(entries, bool), f".agents/hooks.json[{hook_name}].enabled: must be bool"
                continue
            assert event_name in _HOOK_EVENTS, f".agents/hooks.json[{hook_name}]: unsupported event '{event_name}'"
            assert isinstance(entries, list), f".agents/hooks.json[{hook_name}].{event_name}: must be a list"
            handlers: list[dict[str, object]] = []
            if event_name in _GROUPED_HOOK_EVENTS:
                for group in entries:
                    assert isinstance(group, dict) and isinstance(group.get("hooks"), list), (
                        f".agents/hooks.json[{hook_name}].{event_name}: group must define 'hooks' list"
                    )
                    handlers.extend(group["hooks"])
            else:
                handlers.extend(entries)

            for handler in handlers:
                assert isinstance(handler, dict), f".agents/hooks.json[{hook_name}].{event_name}: handler must be object"
                cmd = str(handler.get("command") or "").strip()
                assert cmd, f".agents/hooks.json[{hook_name}].{event_name}: handler missing non-empty 'command'"
                handler_count += 1
                for token in cmd.split():
                    cleaned = token.strip("\"'")
                    if cleaned.startswith(("../", "./", "..\\", ".\\")):
                        resolved = (hooks_path.parent / cleaned).resolve()
                        assert resolved.exists(), (
                            f".agents/hooks.json[{hook_name}].{event_name}: missing script '{cleaned}' -> '{resolved}'"
                        )
    return hook_count, handler_count


def validate_hooks_router_and_rules(entries: list[str], known_tools: set[str]) -> None:
    """Verify .agents/hooks.json, scripts/agy_skill_router.py, and *-routing.md stay synced."""
    agents_dir = Path(REPO_ROOT) / ".agents"
    hooks_path = agents_dir / "hooks.json"
    assert hooks_path.is_file(), f"Missing {hooks_path}"
    hooks_data = json.loads(hooks_path.read_text(encoding="utf-8"))
    assert isinstance(hooks_data, dict), "hooks.json root must be a JSON object"
    for hook_name, cfg in hooks_data.items():
        if not isinstance(cfg, dict):
            continue
        for event_name, handlers in cfg.items():
            if event_name == "enabled" or not isinstance(handlers, list):
                continue
            for item in handlers:
                sub = item.get("hooks", [item]) if isinstance(item, dict) else []
                for handler in sub:
                    cmd = handler.get("command", "") if isinstance(handler, dict) else ""
                    if cmd:
                        parts = cmd.split()
                        script_arg = parts[-1].strip("\"'")
                        if script_arg.endswith(".py"):
                            resolved = (agents_dir / script_arg).resolve()
                            assert resolved.is_file(), f"hooks.json[{hook_name}.{event_name}]: missing script {resolved}"

    from scripts.agy_skill_router import SKILL_RULES

    entry_set = set(entries)
    routed_rule_names = {rule.name for rule in SKILL_RULES}
    missing_in_router = sorted(entry_set - routed_rule_names)
    assert not missing_in_router, f"agy_skill_router: missing SkillRule for skills: {missing_in_router}"
    for rule in SKILL_RULES:
        assert rule.name in entry_set, f"agy_skill_router: unknown skill '{rule.name}'"
        assert rule.codemode_tools, f"agy_skill_router: skill '{rule.name}' has no codemode_tools"
        for tool_name in rule.codemode_tools:
            assert tool_name in known_tools, (
                f"agy_skill_router: skill '{rule.name}' references unknown CodeMode tool '{tool_name}'"
            )

    for skill_name in entries:
        skill_md_path = Path(SKILLS_DIR) / skill_name / "SKILL.md"
        skill_text = skill_md_path.read_text(encoding="utf-8")
        expected_uri = f"mycelial://skills/{skill_name}"
        assert expected_uri in skill_text, (
            f"{skill_md_path}: missing CodeMode resource URI '{expected_uri}'"
        )
        assert "run_skill_dod" in skill_text, (
            f"{skill_md_path}: missing unified DoD reference 'run_skill_dod'"
        )

    rules_dir = agents_dir / "rules"
    referenced_skills: set[str] = set()
    if rules_dir.is_dir():
        for rule_file in sorted(rules_dir.glob("*-routing.md")):
            text = rule_file.read_text(encoding="utf-8")
            refs = SKILL_PATH_RE.findall(text)
            assert refs, f"{rule_file}: routing rule must reference at least one .agents/skills/* doc"
            for rel_ref in refs:
                target = Path(REPO_ROOT) / rel_ref
                assert target.is_file(), f"{rule_file}: missing skill doc '{rel_ref}'"
                parts = Path(rel_ref).parts
                if len(parts) >= 3 and parts[0] == ".agents" and parts[1] == "skills":
                    referenced_skills.add(parts[2])
    missing_glob_rules = sorted(entry_set - referenced_skills)
    assert not missing_glob_rules, (
        f".agents/rules/*-routing.md: missing glob routing rule for skills: {missing_glob_rules}"
    )


def validate_all() -> int:
    if not os.path.isdir(SKILLS_DIR):
        print(f"ERROR: Missing skills dir: {SKILLS_DIR}")
        return 1
    entries = sorted(
        d for d in os.listdir(SKILLS_DIR)
        if os.path.isdir(os.path.join(SKILLS_DIR, d))
    )
    if not entries:
        print("ERROR: No skill folders found.")
        return 1

    total_links = 0
    for folder in entries:
        skill_dir = os.path.join(SKILLS_DIR, folder)
        skill_md = os.path.join(skill_dir, "SKILL.md")
        if not os.path.isfile(skill_md):
            raise AssertionError(f"Missing SKILL.md in {folder}")
        with open(skill_md, "r", encoding="utf-8") as f:
            content = f.read()
        size_bytes = len(content.encode("utf-8"))
        max_bytes = MAX_SKILL_MD_BYTES if folder.startswith("antislop") else MAX_PROJECT_SKILL_MD_BYTES
        assert size_bytes <= max_bytes, (
            f"{skill_md}: {size_bytes} bytes exceeds limit={max_bytes}; "
            "move details into references/"
        )
        fm = parse_frontmatter(content)
        name = fm.get("name", "")
        desc = fm.get("description", "")
        assert NAME_RE.match(name), f"{skill_md}: invalid name '{name}'"
        assert name == folder, f"{skill_md}: name '{name}' != folder '{folder}'"
        assert len(desc) >= 15, f"{skill_md}: description too short"
        links = validate_markdown_links(skill_dir)
        total_links += links
        print(f"OK: .agents/skills/{folder}/SKILL.md (name={name}, bytes={size_bytes}, links={links})")
    print(f"Validated {len(entries)} Open Agent Skills ({total_links} links) successfully.")

    hook_count, handler_count = validate_hooks_json(Path(REPO_ROOT))
    if hook_count:
        print(f"OK: .agents/hooks.json ({hook_count} hook group(s), {handler_count} handler(s)).")

    sync_report = audit_codemode_sync(Path(REPO_ROOT), strict_tests=False)
    for warn in sync_report["test_warnings"]:
        print(f"WARN: {warn}")
    if sync_report["contract_errors"]:
        for err in sync_report["contract_errors"]:
            print(f"ERROR: {err}")
        return 1
    facts = sync_report["facts"]
    known_tools = set(collect_codemode_facts(Path(REPO_ROOT)).get("tools", ()))
    validate_hooks_router_and_rules(entries, known_tools)
    print(
        f"OK: CodeMode bridge contract synced "
        f"({facts['tool_count']} tools, {facts['tag_count']} tags, {facts['resource_count']} resources) "
        f"and hooks/router/rules verified."
    )
    return 0


if __name__ == "__main__":
    sys.exit(validate_all())
