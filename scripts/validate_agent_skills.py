"""Validate all workspace .agents/skills/*/SKILL.md against Open Agent Skills conventions."""

from __future__ import annotations

import json
import os
import re
import sys
from pathlib import Path

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
MCP_SCRIPTS_DIR = os.path.join(REPO_ROOT, "scripts", "mcp")
if MCP_SCRIPTS_DIR not in sys.path:
    sys.path.insert(0, MCP_SCRIPTS_DIR)

from codemode_sync import audit_codemode_sync  # noqa: E402

SKILLS_DIR = os.path.join(REPO_ROOT, ".agents", "skills")
MAX_SKILL_MD_BYTES = 32_768
NAME_RE = re.compile(r"^[a-z0-9]+(?:-[a-z0-9]+)*$")
FENCED_CODE_RE = re.compile(r"```[\s\S]*?```")
MD_LINK_RE = re.compile(r"\[[^\]]+\]\(([^)\s]+)\)")
IGNORED_SCHEMES = ("http://", "https://", "mailto:", "file://", "mycelial://")


def validate_markdown_links(skill_dir: str) -> int:
    """Validate relative Markdown links inside a skill folder, returning checked link count."""
    checked = 0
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
        assert size_bytes <= MAX_SKILL_MD_BYTES, (
            f"{skill_md}: {size_bytes} bytes exceeds MAX_SKILL_MD_BYTES={MAX_SKILL_MD_BYTES}; "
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
    print(
        f"OK: CodeMode bridge contract synced "
        f"({facts['tool_count']} tools, {facts['tag_count']} tags, {facts['resource_count']} resources)."
    )
    return 0


if __name__ == "__main__":
    sys.exit(validate_all())
