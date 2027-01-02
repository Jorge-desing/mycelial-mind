"""Unit tests for scripts/agy_skill_router.py deduplication and local telemetry."""

from __future__ import annotations

import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest import mock

REPO_ROOT = Path(__file__).resolve().parent.parent
if str(REPO_ROOT) not in sys.path:
    sys.path.insert(0, str(REPO_ROOT))

from scripts import agy_skill_router as router  # noqa: E402


class TestAgySkillRouter(unittest.TestCase):
    def test_direct_read_marks_skill_seen_and_suppresses_injection(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            metrics_file = tmp_path / "metrics.jsonl"
            artifact_dir = tmp_path / "artifact"
            with mock.patch.dict(os.environ, {"AGY_SKILL_METRICS_PATH": str(metrics_file)}):
                pre_result = router.route_hook_payload({
                    "hookEventName": "PreToolUse",
                    "conversationId": "conv-1",
                    "artifactDirectoryPath": str(artifact_dir),
                    "toolCall": {
                        "name": "read_file",
                        "args": {"Path": str(REPO_ROOT / ".agents/skills/neoforge-gametest/SKILL.md")},
                    },
                })
                self.assertEqual(pre_result, {"decision": "allow"})

                inv_result = router.route_hook_payload({
                    "hookEventName": "PreInvocation",
                    "conversationId": "conv-1",
                    "artifactDirectoryPath": str(artifact_dir),
                    "invocationNum": 0,
                    "lastUserInput": "Necesito arreglar un @GameTest en runGameTestServer con MycelialGameTestRegistry",
                })
                injected_text = json.dumps(inv_result, ensure_ascii=False)
                self.assertNotIn("neoforge-gametest/SKILL.md", injected_text)

            lines = [json.loads(line) for line in metrics_file.read_text(encoding="utf-8").splitlines()]
            self.assertTrue(any(e["event"] == "direct_read" and e["skill"] == "neoforge-gametest" for e in lines))

    def test_injected_metric_written_and_unwritable_path_fails_silently(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            metrics_file = tmp_path / "metrics.jsonl"
            artifact_dir = tmp_path / "artifact"
            with mock.patch.dict(os.environ, {"AGY_SKILL_METRICS_PATH": str(metrics_file)}):
                inv_result = router.route_hook_payload({
                    "hookEventName": "PreInvocation",
                    "conversationId": "conv-2",
                    "artifactDirectoryPath": str(artifact_dir),
                    "invocationNum": 0,
                    "lastUserInput": "Depura un @GameTest en runGameTestServer",
                })
                self.assertIn("injectSteps", inv_result)

            lines = [json.loads(line) for line in metrics_file.read_text(encoding="utf-8").splitlines()]
            self.assertTrue(any(e["event"] == "injected" and e["skill"] == "neoforge-gametest" for e in lines))

            # Point metrics path at an existing directory so open(..., "a") raises OSError.
            with mock.patch.dict(os.environ, {"AGY_SKILL_METRICS_PATH": str(tmp_path)}):
                router._record_skill_metric("injected", "neoforge-gametest", "prompt")


if __name__ == "__main__":
    unittest.main()
