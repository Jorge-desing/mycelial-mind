#!/usr/bin/env python3
"""Unit tests for scripts/antislop_delivery_gate.py."""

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

from scripts import antislop_delivery_gate  # noqa: E402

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


class AntislopDeliveryGateTests(unittest.TestCase):
    def test_pure_backend_or_data_diff_returns_scoped_pass(self) -> None:
        diff_text = (
            "diff --git a/data/config.json b/data/config.json\n"
            "index 1111111..2222222 100644\n"
            "--- a/data/config.json\n"
            "+++ b/data/config.json\n"
            "@@ -1 +1 @@\n"
            "-{}\n"
            "+{\"enabled\": true}\n"
        )
        report = antislop_delivery_gate.evaluate_diff_text(diff_text, REPO_ROOT)
        self.assertEqual(report["status"], "PASS")
        self.assertEqual(report["scope"], "Scoped")
        self.assertEqual(report["blocker_count"], 0)
        rendered = antislop_delivery_gate.format_markdown_report(report)
        self.assertIn("Antislop Delivery Gate: PASS (Scoped)", rendered)
        self.assertIn("Untouched blocks", rendered)

    def test_blocks_r02_em_dash_r16_buzzword_and_heading_emoji(self) -> None:
        diff_text = (
            "diff --git a/docs/guide.md b/docs/guide.md\n"
            "index 1111111..2222222 100644\n"
            "--- a/docs/guide.md\n"
            "+++ b/docs/guide.md\n"
            "@@ -1 +1,3 @@\n"
            "-# Guide\n"
            "+# Guide \u2014 Overview\n"
            "+This seamless solution unlocks everything.\n"
            "+## \u2728 Features\n"
        )
        report = antislop_delivery_gate.evaluate_diff_text(diff_text, REPO_ROOT)
        self.assertEqual(report["status"], "FAIL")
        rules = {b["rule"] for b in report["blockers"]}
        self.assertIn("em_dash_copywriting", rules)
        self.assertIn("copywriting_buzzword", rules)
        self.assertIn("copywriting_emoji", rules)

    def test_new_ui_file_uses_full_scope_and_advisory_warnings(self) -> None:
        diff_text = (
            "diff --git a/src/main/java/com/alex/mycelialmind/client/screen/NewScreen.java "
            "b/src/main/java/com/alex/mycelialmind/client/screen/NewScreen.java\n"
            "new file mode 100644\n"
            "index 0000000..1111111\n"
            "--- /dev/null\n"
            "+++ b/src/main/java/com/alex/mycelialmind/client/screen/NewScreen.java\n"
            "@@ -0,0 +1,4 @@\n"
            "+public class NewScreen {\n"
            "+    int bg = 0xFF123456;\n"
            "+    float pulse = 0.5f;\n"
            "+}\n"
        )
        report = antislop_delivery_gate.evaluate_diff_text(diff_text, REPO_ROOT)
        self.assertEqual(report["status"], "PASS")
        self.assertEqual(report["scope"], "Full")
        warn_rules = {w["rule"] for w in report["warnings"]}
        self.assertIn("ui_raw_color_literal", warn_rules)
        self.assertIn("ui_reduced_motion_advisory", warn_rules)

    def test_overexplained_comment_block_is_warning_not_blocker(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            py_file = root / "scripts" / "sample.py"
            py_file.parent.mkdir(parents=True, exist_ok=True)
            lines = [f"# line {i}" for i in range(1, 16)]
            py_file.write_text("\n".join(lines) + "\n", encoding="utf-8")
            diff_text = (
                "diff --git a/scripts/sample.py b/scripts/sample.py\n"
                "index 1111111..2222222 100644\n"
                "--- a/scripts/sample.py\n"
                "+++ b/scripts/sample.py\n"
                "@@ -11,5 +11,5 @@\n"
                "+# line 11\n"
                "+# line 12\n"
                "+# line 13\n"
                "+# line 14\n"
                "+# line 15\n"
            )
            report = antislop_delivery_gate.evaluate_diff_text(diff_text, root)
            self.assertEqual(report["status"], "PASS")
            self.assertIn("overexplained_comment_block", {w["rule"] for w in report["warnings"]})

    def test_cli_stamps_pass_receipt_and_outputs_json(self) -> None:
        with patch.dict(os.environ, _clean_git_env(), clear=True), tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "repo"
            stamp_file = Path(tmp) / "gate.json"
            root.mkdir()
            subprocess.run(["git", "init", "-b", "main"], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "config", "user.email", "test@example.com"], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "config", "user.name", "Tester"], cwd=root, check=True, capture_output=True)

            readme = root / "README.md"
            readme.write_text("# Init\n", encoding="utf-8")
            subprocess.run(["git", "add", "README.md"], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "commit", "-m", "init"], cwd=root, check=True, capture_output=True)

            readme.write_text("# Updated\n", encoding="utf-8")
            subprocess.run(["git", "add", "README.md"], cwd=root, check=True, capture_output=True)

            with patch("sys.stdout", new=sys.modules["io"].StringIO()) as fake_out:
                rc = antislop_delivery_gate.main([
                    "--repo-root",
                    str(root),
                    "--staged",
                    "--format",
                    "json",
                    "--stamp-file",
                    str(stamp_file),
                    "--conversation-id",
                    "conv-gate",
                ])
            self.assertEqual(rc, 0)
            payload = json.loads(fake_out.getvalue())
            self.assertEqual(payload["status"], "PASS")
            self.assertTrue(stamp_file.is_file())
            stamps = json.loads(stamp_file.read_text(encoding="utf-8"))
            key = f"conv-gate::{root.resolve().as_posix().lower()}"
            self.assertIn(key, stamps)
            self.assertIn(payload["diff_hash"], stamps[key]["hashes"])

    def test_palette_definition_skips_raw_hex_warning_and_unquotes_spaces(self) -> None:
        diff_text = (
            "diff --git a/src/main/java/com/alex/mycelialmind/client/screen/MycelialUiPalette.java "
            "b/src/main/java/com/alex/mycelialmind/client/screen/MycelialUiPalette.java\n"
            "index 1111111..2222222 100644\n"
            "--- a/src/main/java/com/alex/mycelialmind/client/screen/MycelialUiPalette.java\n"
            "+++ b/src/main/java/com/alex/mycelialmind/client/screen/MycelialUiPalette.java\n"
            "@@ -1 +1 @@\n"
            "+    public static final int SURFACE = 0xFF0A1416;\n"
            'diff --git "a/docs/user guide.md" "b/docs/user guide.md"\n'
            "index 1111111..2222222 100644\n"
            '--- "a/docs/user guide.md"\n'
            '+++ "b/docs/user guide.md"\n'
            "@@ -1 +1 @@\n"
            "+Clean guide line.\n"
        )
        report = antislop_delivery_gate.evaluate_diff_text(diff_text, REPO_ROOT)
        self.assertEqual(report["status"], "PASS")
        self.assertEqual(report["warning_count"], 0)
        self.assertIn("docs/user guide.md", report["surfaces"]["changed_files"])

    def test_quoted_copywriting_path_with_spaces_is_still_blocked(self) -> None:
        diff_text = (
            'diff --git "a/docs/user guide.md" "b/docs/user guide.md"\n'
            "index 1111111..2222222 100644\n"
            '--- "a/docs/user guide.md"\n'
            '+++ "b/docs/user guide.md"\n'
            "@@ -1 +1 @@\n"
            "+Fast \u2014 broken rule\n"
        )
        report = antislop_delivery_gate.evaluate_diff_text(diff_text, REPO_ROOT)
        self.assertEqual(report["status"], "FAIL")
        self.assertEqual(report["blockers"][0]["file"], "docs/user guide.md")
        self.assertEqual(report["blockers"][0]["rule"], "em_dash_copywriting")

    def test_java_bitmask_hex_literals_do_not_trigger_ui_warning(self) -> None:
        diff_text = (
            "diff --git a/src/main/java/com/alex/mycelialmind/client/screen/MaskScreen.java "
            "b/src/main/java/com/alex/mycelialmind/client/screen/MaskScreen.java\n"
            "index 1111111..2222222 100644\n"
            "--- a/src/main/java/com/alex/mycelialmind/client/screen/MaskScreen.java\n"
            "+++ b/src/main/java/com/alex/mycelialmind/client/screen/MaskScreen.java\n"
            "@@ -1 +1,2 @@\n"
            "+int opaque = 0xFF000000 | (rgb & 0x00FFFFFF);\n"
            "+int whiteTint = (0x55 << 24) | ((c & 0xFEFEFE) >> 2);\n"
        )
        report = antislop_delivery_gate.evaluate_diff_text(diff_text, REPO_ROOT)
        self.assertEqual(report["status"], "PASS")
        self.assertEqual(report["warning_count"], 0)

    def test_collect_diff_falls_back_to_two_dot_when_merge_base_missing(self) -> None:
        with patch.object(antislop_delivery_gate.deslop_check, "_resolve_base_ref", return_value="deadbeef"):
            calls: list[list[str]] = []

            def fake_run_git(args, repo_root):
                calls.append(list(args))
                if args[0] == "merge-base":
                    return subprocess.CompletedProcess(args, 1, "", "no merge base")
                if args[0] == "diff" and args[3] == "deadbeef..HEAD":
                    return subprocess.CompletedProcess(
                        args,
                        0,
                        "diff --git a/a.txt b/a.txt\nindex 1..2 100644\n--- a/a.txt\n+++ b/a.txt\n@@ -1 +1 @@\n+hi\n",
                        "",
                    )
                return subprocess.CompletedProcess(args, 0, "", "")

            with patch.object(antislop_delivery_gate, "_run_git", side_effect=fake_run_git):
                resolved, diff_text = antislop_delivery_gate.collect_diff_text(REPO_ROOT, base_ref="deadbeef")
            self.assertEqual(resolved, "deadbeef")
            self.assertIn("diff --git a/a.txt b/a.txt", diff_text)
            self.assertTrue(any("deadbeef..HEAD" in c for c in calls))


if __name__ == "__main__":
    unittest.main()
