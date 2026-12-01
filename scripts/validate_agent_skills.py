"""Validate all workspace .agents/skills/*/SKILL.md against Open Agent Skills conventions."""

from __future__ import annotations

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
