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

            # 1. Non-code docs edit -> still requires Antislop Delivery Gate PASS stamp
            readme.write_text("# Updated\n", encoding="utf-8")
            subprocess.run(["git", "add", "README.md"], cwd=root, check=True, capture_output=True)
            deny_docs_unstamped = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit -m 'docs'"}},
            })
            self.assertEqual(deny_docs_unstamped["decision"], "deny")
            self.assertIn("Antislop Delivery Gate", deny_docs_unstamped["reason"])

            antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PostToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {
                    "name": "run_command",
                    "args": {"CommandLine": f'Push-Location "{root}"; python scripts/antislop_delivery_gate.py --base main'},
                },
            })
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
            self.assertIn("Antislop Delivery Gate", deny_unstamped["reason"])

            # 4. PostToolUse (run_command antislop_delivery_gate.py) stamps both gate & deslop -> PreToolUse allows
            post_res = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PostToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {
                    "name": "run_command",
                    "args": {"CommandLine": f'Push-Location "{root}"; python scripts/antislop_delivery_gate.py --base main'},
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

            # 6. PostToolUse via task antislop:gate stamps hash -> PreToolUse allows
            antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PostToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {
                    "name": "run_command",
                    "args": {"CommandLine": f'Push-Location "{root}"; task antislop:gate'},
                },
            })
            allow_mcp = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-1",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit -m 'gate stamped'"}},
            })
            self.assertEqual(allow_mcp, {"decision": "allow"})

    def test_no_verify_flag_parsing_comment_ignore_and_fail_closed(self) -> None:
        self.assertTrue(antigravity_deslop_hook._has_real_no_verify_flag("git commit --no-verify -m 'bypass'"))
        self.assertFalse(antigravity_deslop_hook._has_real_no_verify_flag('git commit -m "avoid --no-verify in docs"'))
        self.assertFalse(antigravity_deslop_hook._has_real_no_verify_flag("git commit -m 'msg' -- --no-verify"))
        self.assertFalse(antigravity_deslop_hook._has_real_no_verify_flag("echo --no-verify; git commit -m 'msg'"))

        # Comment or failed MCP output must not count as a deslop review call
        self.assertFalse(antigravity_deslop_hook._is_mcp_execute_deslop_call("# call_tool('run_deslop_check', {})"))
        self.assertTrue(antigravity_deslop_hook._is_mcp_execute_deslop_call('return await call_tool("run_deslop_check", {})'))
        self.assertFalse(antigravity_deslop_hook._post_tool_use_succeeded({"toolOutput": {"ok": False}}))
        self.assertFalse(antigravity_deslop_hook._post_tool_use_succeeded({"toolOutput": json.dumps({"findings": [{"rule": "x"}]})}))
        self.assertFalse(antigravity_deslop_hook._post_tool_use_succeeded({"toolOutput": "Command exited with code 1.\nFAIL"}))
        self.assertFalse(antigravity_deslop_hook._post_tool_use_succeeded({"toolOutput": "Antislop Delivery Gate: FAIL (Scoped)"}))
        self.assertTrue(antigravity_deslop_hook._post_tool_use_succeeded({"toolOutput": json.dumps({"ok": True, "findings": []})}))
        self.assertTrue(antigravity_deslop_hook._post_tool_use_succeeded({"toolOutput": "Command exited with code 0.\nAntislop Delivery Gate: PASS (Scoped)"}))

        # Chained `git add <file>; git commit` extracts explicit path and ignores broad add
        self.assertEqual(
            antigravity_deslop_hook._extract_chained_git_add_paths("git add 'scripts/a.py' 'scripts/b.py'; git commit -m 'ok'"),
            ["scripts/a.py", "scripts/b.py"],
        )
        self.assertEqual(
            antigravity_deslop_hook._extract_chained_git_add_paths("git add .; git commit -m 'all'"),
            [],
        )

        # Fail-closed on PreToolUse exception for `git commit`
        payload = json.dumps({
            "hookEventName": "PreToolUse",
            "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit -m 'test'"}},
        })
        with patch.object(antigravity_deslop_hook, "handle_hook_event", side_effect=RuntimeError("boom")), \
             patch("sys.stdin", new=sys.modules["io"].StringIO(payload)), \
             patch("sys.stdout", new=sys.modules["io"].StringIO()) as fake_out:
            rc = antigravity_deslop_hook.main()
        self.assertEqual(rc, 0)
        parsed = json.loads(fake_out.getvalue())
        self.assertEqual(parsed["decision"], "deny")
        self.assertIn("fail-closed", parsed["reason"])

    def test_chained_git_add_scopes_diff_to_selected_file(self) -> None:
        with patch.dict(os.environ, _clean_git_env(), clear=True), tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "repo"
            art_dir = Path(tmp) / "artifacts"
            root.mkdir()
            art_dir.mkdir()

            subprocess.run(["git", "init", "-b", "main"], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "config", "user.email", "test@example.com"], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "config", "user.name", "Tester"], cwd=root, check=True, capture_output=True)

            clean_py = root / "scripts" / "clean.py"
            dirty_py = root / "scripts" / "dirty.py"
            clean_py.parent.mkdir(parents=True, exist_ok=True)
            clean_py.write_text("x = 1\n", encoding="utf-8")
            dirty_py.write_text("y = 1\n", encoding="utf-8")
            subprocess.run(["git", "add", "."], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "commit", "-m", "init"], cwd=root, check=True, capture_output=True)

            # Unrelated dirty file has slop; target file is clean
            dirty_py.write_text("y = 2\n# Step 1: slop\n", encoding="utf-8")
            clean_py.write_text("x = 2\n", encoding="utf-8")

            # PostToolUse full scan would fail if findings exist, so stamp clean scoped hash directly via analyze?
            # Verify PreToolUse asks for stamp (not dirty.py slop!) when adding only scripts/clean.py
            res = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-scope",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {
                    "name": "run_command",
                    "args": {"CommandLine": "git add 'scripts/clean.py'; git commit -m 'clean only'"},
                },
            })
            self.assertEqual(res["decision"], "deny")
            self.assertNotIn("redundant_comment_tell", res["reason"])
            self.assertIn("Antislop Delivery Gate", res["reason"])

    def test_pre_tool_use_blocks_em_dash_in_lang_and_docs(self) -> None:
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
            subprocess.run(["git", "add", "README.md"], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "commit", "-m", "init"], cwd=root, check=True, capture_output=True)

            readme.write_text("# Init\nFast \u2014 broken rule\n", encoding="utf-8")
            subprocess.run(["git", "add", "README.md"], cwd=root, check=True, capture_output=True)
            res = antigravity_deslop_hook.handle_hook_event({
                "hookEventName": "PreToolUse",
                "conversationId": "conv-copy",
                "artifactDirectoryPath": str(art_dir),
                "cwd": str(root),
                "toolCall": {"name": "run_command", "args": {"CommandLine": "git commit -m 'docs'"}},
            })
            self.assertEqual(res["decision"], "deny")
            self.assertIn("em_dash_copywriting", res["reason"])


if __name__ == "__main__":
    unittest.main()
