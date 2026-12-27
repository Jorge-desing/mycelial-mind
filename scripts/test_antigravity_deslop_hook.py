#!/usr/bin/env python3
"""Unit tests for .agents/hooks.json and scripts/antigravity_deslop_hook.py."""

from __future__ import annotations

import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

REPO_ROOT = Path(__file__).resolve().parents[1]
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from scripts import antigravity_deslop_hook  # noqa: E402

_GIT_ENV_STRIP = {
    "GIT_DIR",
    "GIT_WORK_TREE",
    "GIT_INDEX_FILE",
    "GIT_OBJECT_DIRECTORY",
    "GIT_ALTERNATE_OBJECT_DIRECTORIES",
    "GIT_COMMON_DIR",
    "GIT_PREFIX",
}


def _clean_git_env() -> dict[str, str]:
    return {k: v for k, v in os.environ.items() if k not in _GIT_ENV_STRIP}


class AntigravityDeslopHookTests(unittest.TestCase):
    def test_hooks_json_schema_and_handler_path(self) -> None:
        hooks_path = REPO_ROOT / ".agents" / "hooks.json"
        self.assertTrue(hooks_path.is_file(), f"Missing {hooks_path}")
        data = json.loads(hooks_path.read_text(encoding="utf-8"))
        self.assertIn("deslop-precommit-gate", data)
        gate = data["deslop-precommit-gate"]
        self.assertTrue(gate["enabled"])

        self.assertEqual(len(gate["SessionStart"]), 1)
        self.assertEqual(gate["PreToolUse"][0]["matcher"], "run_command")
        self.assertEqual(gate["PostToolUse"][0]["matcher"], "run_command|call_mcp_tool")

        for cmd in (
            gate["SessionStart"][0]["command"],
            gate["PreToolUse"][0]["hooks"][0]["command"],
            gate["PostToolUse"][0]["hooks"][0]["command"],
        ):
            self.assertIn("antigravity_deslop_hook.py", cmd)
            rel_script = cmd.split()[-1]
            resolved = (hooks_path.parent / rel_script).resolve()
            self.assertTrue(resolved.is_file(), f"Broken hook script path: {resolved}")

    def test_session_start_and_fast_allow_paths(self) -> None:
        sess = antigravity_deslop_hook.handle_hook_event({"hookEventName": "SessionStart"})
        msg = sess["injectSteps"][0]["systemMessage"]["systemMessage"]
        self.assertIn("deslop", msg)

        non_commit = antigravity_deslop_hook.handle_hook_event({
            "hookEventName": "PreToolUse",
            "toolCall": {"name": "run_command", "args": {"CommandLine": "git status -sb"}},
        })
        self.assertEqual(non_commit, {"decision": "allow"})

        no_verify = antigravity_deslop_hook.handle_hook_event({
            "hookEventName": "PreToolUse",
            "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit --no-verify -m 'bypass'"}},
        })
        self.assertEqual(no_verify, {"decision": "allow"})

    def test_pre_tool_use_allows_non_inspectable_and_enforces_slop_plus_stamp(self) -> None:
        with patch.dict(os.environ, _clean_git_env(), clear=True), tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "repo"
            art_dir = Path(tmp) / "artifacts"
            root.mkdir()
            art_dir.mkdir()

            subprocess.run(["git", "init", "-b", "main"], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "config", "user.email", "test@example.com"], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "config", "user.name", "Tester"], cwd=root, check=True, capture_output=True)

            readme = root / "README.md"
            readme.write_text("# Init\n", encoding="utf-8")
            py_file = root / "scripts" / "tool.py"
            py_file.parent.mkdir(parents=True, exist_ok=True)
            py_file.write_text("def add(a, b):\n    return a + b\n", encoding="utf-8")
            subprocess.run(["git", "add", "."], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "commit", "-m", "init"], cwd=root, check=True, capture_output=True)

            # 1. Non-inspectable only -> allow without stamp
            readme.write_text("# Updated\n", encoding="utf-8")
            subprocess.run(["git", "add", "README.md"], cwd=root, check=True, capture_output=True)
            allow_docs = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit -m 'docs'"}},
            })
            self.assertEqual(allow_docs, {"decision": "allow"})

            # 2. Slop in inspectable Python -> deny with finding details
            py_file.write_text("def add(a, b):\n    # Step 1: sum\n    return a + b\n", encoding="utf-8")
            subprocess.run(["git", "add", "scripts/tool.py"], cwd=root, check=True, capture_output=True)
            deny_slop = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit -m 'slop'"}},
            })
            self.assertEqual(deny_slop["decision"], "deny")
            self.assertIn("redundant_comment_tell", deny_slop["reason"])

            # 3. Clean Python without PostToolUse stamp -> deny requesting deslop review
            py_file.write_text("def add(a, b):\n    return a + b + 0\n", encoding="utf-8")
            subprocess.run(["git", "add", "scripts/tool.py"], cwd=root, check=True, capture_output=True)
            deny_unstamped = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit -m 'clean'"}},
            })
            self.assertEqual(deny_unstamped["decision"], "deny")
            self.assertIn("SKILL.md", deny_unstamped["reason"])
            self.assertIn("run_deslop_check", deny_unstamped["reason"])
            self.assertIn("include_diff", deny_unstamped["reason"])

            # 4. PostToolUse (run_command deslop_check.py) stamps hash -> PreToolUse allows
            post_res = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PostToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {
                    "name": "run_command",
                    "args": {"CommandLine": f'Push-Location "{root}"; python scripts/deslop_check.py --base main'},
                },
            })
            self.assertEqual(post_res, {})

            allow_stamped = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {
                    "name": "run_command",
                    "args": {"CommandLine": f'git -C "{root}" commit -m "clean"'},
                },
            })
            self.assertEqual(allow_stamped, {"decision": "allow"})

            # 5. Editing file invalidates hash -> PreToolUse denies again
            py_file.write_text("def add(a, b):\n    return a + b + 1\n", encoding="utf-8")
            subprocess.run(["git", "add", "scripts/tool.py"], cwd=root, check=True, capture_output=True)
            deny_stale = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit -m 'changed'"}},
            })
            self.assertEqual(deny_stale["decision"], "deny")

            # 5b. run_preflight_audit(mode='fast') must NOT stamp
            antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PostToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {
                    "name": "call_mcp_tool",
                    "args": {
                        "ServerName": "mycelial-mind-dev",
                        "ToolName": "execute",
                        "Arguments": {"code": 'return await call_tool("run_preflight_audit", {"mode": "fast"})'},
                    },
                },
            })
            still_denied = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit -m 'fast not stamped'"}},
            })
            self.assertEqual(still_denied["decision"], "deny")

            # 6. PostToolUse via CodeMode run_preflight_audit(mode='changed') stamps hash -> PreToolUse allows
            antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PostToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {
                    "name": "call_mcp_tool",
                    "args": {
                        "ServerName": "mycelial-mind-dev",
                        "ToolName": "execute",
                        "Arguments": {"code": 'return await call_tool("run_preflight_audit", {"mode": "changed"})'},
                    },
                },
            })
            allow_mcp = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit -m 'mcp stamped'"}},
            })
            self.assertEqual(allow_mcp, {"decision": "allow"})


if __name__ == "__main__":
    unittest.main()
