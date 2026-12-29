#!/usr/bin/env python3
"""Unit tests for scripts/deslop_check.py."""

from __future__ import annotations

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

from scripts import deslop_check  # noqa: E402


class DeslopCheckTests(unittest.TestCase):
    def test_path_filtering_and_boundary_sensitivity(self) -> None:
        self.assertTrue(deslop_check.is_inspectable_path("src/main/java/com/alex/mycelialmind/hive/Foo.java"))
        self.assertTrue(deslop_check.is_inspectable_path("src/test/java/com/alex/mycelialmind/FooTest.java"))
        self.assertTrue(deslop_check.is_inspectable_path("src/jmh/java/com/alex/mycelialmind/Bench.java"))
        self.assertTrue(deslop_check.is_inspectable_path("scripts/deslop_check.py"))
        self.assertTrue(deslop_check.is_inspectable_path("scripts/Verify-Mod.ps1"))

        self.assertFalse(deslop_check.is_inspectable_path("src/generated/resources/data/foo.json"))
        self.assertFalse(deslop_check.is_inspectable_path("src/main/java/com/alex/mycelialmind/util/FastNoiseLite.java"))
        self.assertFalse(deslop_check.is_inspectable_path("src/main/java/com/alex/mycelialmind/client/model/SporeModel.java"))
        self.assertFalse(deslop_check.is_inspectable_path("README.md"))

        self.assertTrue(deslop_check.is_boundary_sensitive("src/main/java/com/alex/mycelialmind/mixin/PlayerMixin.java"))
        self.assertTrue(deslop_check.is_boundary_sensitive("src/main/java/com/alex/mycelialmind/compat/emi/EmiPlugin.java"))
        self.assertTrue(deslop_check.is_boundary_sensitive("src/test/java/com/alex/mycelialmind/HiveTest.java"))
        self.assertTrue(deslop_check.is_boundary_sensitive("scripts/mcp/server.py"))
        self.assertFalse(deslop_check.is_boundary_sensitive("src/main/java/com/alex/mycelialmind/hive/HiveService.java"))

    def test_scan_diff_detects_slop_and_respects_exclusions(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            py_file = root / "scripts" / "sample_tool.py"
            py_file.parent.mkdir(parents=True, exist_ok=True)
            py_file.write_text(
                "\n".join([
                    "# ===========================",
                    "def _inner(a, b):",
                    "    return a + b",
                    "",
                    "def pass_through(a, b):",
                    "    return _inner(a, b)",
                    "",
                    "def decorated_ok(a, b):",
                    "    return _inner(a, b)",
                    "",
                    "def swallow():",
                    "    try:",
                    "        _inner(1, 2)",
                    "    except Exception:",
                    "        pass",
                    "",
                    "x = 1  # type: ignore",
                    "y = 2  # type: ignore[arg-type]",
                ]) + "\n",
                encoding="utf-8",
            )

            java_file = root / "src/main/java/com/alex/mycelialmind/hive/Sample.java"
            java_file.parent.mkdir(parents=True, exist_ok=True)
            java_file.write_text(
                "\n".join([
                    "class Sample {",
                    "  @SuppressWarnings(\"unchecked\")",
                    "  void bad() {",
                    "    // Step 1: validate input",
                    "    try { foo(); } catch (Exception ignored) {}",
                    "  }",
                    "  private int wrap(int a) {",
                    "    return inner(a);",
                    "  }",
                    "  @Override",
                    "  private int overrideOk(int a) {",
                    "    return inner(a);",
                    "  }",
                    "}",
                ]) + "\n",
                encoding="utf-8",
            )

            diff_aligned = "\n".join([
                "diff --git a/scripts/sample_tool.py b/scripts/sample_tool.py",
                "+++ b/scripts/sample_tool.py",
                "@@ -0,0 +1,18 @@",
                *[f"+{line}" for line in py_file.read_text(encoding="utf-8").splitlines()],
                "diff --git a/src/main/java/com/alex/mycelialmind/hive/Sample.java b/src/main/java/com/alex/mycelialmind/hive/Sample.java",
                "+++ b/src/main/java/com/alex/mycelialmind/hive/Sample.java",
                "@@ -0,0 +1,14 @@",
                *[f"+{line}" for line in java_file.read_text(encoding="utf-8").splitlines()],
                "diff --git a/src/main/java/com/alex/mycelialmind/util/FastNoiseLite.java b/src/main/java/com/alex/mycelialmind/util/FastNoiseLite.java",
                "+++ b/src/main/java/com/alex/mycelialmind/util/FastNoiseLite.java",
                "@@ -0,0 +1,1 @@",
                "+// ===========================",
            ])
            findings, files_scanned = deslop_check.scan_diff_text(diff_aligned, root)
            self.assertEqual(files_scanned, 2)
            rules = {(f.file, f.rule) for f in findings}
            self.assertIn(("scripts/sample_tool.py", "decorative_banner"), rules)
            self.assertIn(("scripts/sample_tool.py", "empty_passthrough_wrapper"), rules)
            self.assertIn(("scripts/sample_tool.py", "broad_catch_or_swallow"), rules)
            self.assertIn(("scripts/sample_tool.py", "type_bypass_annotation"), rules)
            self.assertIn(("src/main/java/com/alex/mycelialmind/hive/Sample.java", "redundant_comment_tell"), rules)
            self.assertIn(("src/main/java/com/alex/mycelialmind/hive/Sample.java", "type_bypass_annotation"), rules)
            self.assertIn(("src/main/java/com/alex/mycelialmind/hive/Sample.java", "broad_catch_or_swallow"), rules)
            self.assertIn(("src/main/java/com/alex/mycelialmind/hive/Sample.java", "empty_passthrough_wrapper"), rules)
            # @Override method must not be flagged as empty_passthrough_wrapper
            wrapper_lines = [f.line for f in findings if f.file.endswith("Sample.java") and f.rule == "empty_passthrough_wrapper"]
            self.assertEqual(wrapper_lines, [7])
            # # type: ignore[arg-type] must not be flagged
            ignore_lines = [f.line for f in findings if f.file.endswith("sample_tool.py") and f.rule == "type_bypass_annotation"]
            self.assertEqual(ignore_lines, [17])

    def test_analyze_diff_staged_and_branch_in_real_git_repo(self) -> None:
        clean_env = {
            k: v
            for k, v in os.environ.items()
            if k not in {
                "GIT_DIR",
                "GIT_WORK_TREE",
                "GIT_INDEX_FILE",
                "GIT_OBJECT_DIRECTORY",
                "GIT_ALTERNATE_OBJECT_DIRECTORIES",
                "GIT_COMMON_DIR",
                "GIT_PREFIX",
            }
        }
        with patch.dict(os.environ, clean_env, clear=True), tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            subprocess.run(["git", "init", "-b", "main"], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "config", "user.email", "test@example.com"], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "config", "user.name", "Tester"], cwd=root, check=True, capture_output=True)

            target = root / "scripts" / "ok.py"
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text("def clean(x):\n    return x + 1\n", encoding="utf-8")
            subprocess.run(["git", "add", "."], cwd=root, check=True, capture_output=True)
            subprocess.run(["git", "commit", "-m", "init"], cwd=root, check=True, capture_output=True)

            target.write_text("def clean(x):\n    # Step 1: add one\n    return x + 1\n", encoding="utf-8")
            subprocess.run(["git", "add", "scripts/ok.py"], cwd=root, check=True, capture_output=True)

            advisory = deslop_check.analyze_diff(root, staged_only=True, strict=False, include_diff=True, max_diff_lines=2)
            self.assertTrue(advisory["ok"])
            self.assertEqual(advisory["findings_count"], 1)
            self.assertEqual(advisory["inspectable_files"], ["scripts/ok.py"])
            self.assertTrue(advisory["diff_hash"])
            self.assertTrue(advisory["diff_truncated"])
            self.assertGreater(advisory["diff_total_lines"], 2)
            self.assertEqual(len(advisory["diff_excerpt"].splitlines()), 2)

            strict = deslop_check.analyze_diff(root, staged_only=True, strict=True)
            self.assertFalse(strict["ok"])
            self.assertEqual(strict["counts_by_rule"], {"redundant_comment_tell": 1})

            self.assertEqual(deslop_check.resolve_allowed_worktree(root, ""), root.resolve())
            with self.assertRaises(ValueError):
                deslop_check.resolve_allowed_worktree(root, str(root.parent / "outside-wt"))

    def test_copywriting_and_overexplained_comment_rules(self) -> None:
        self.assertTrue(deslop_check.is_copywriting_path("src/main/resources/assets/mycelialmind/lang/es_es.json"))
        self.assertTrue(deslop_check.is_copywriting_path("docs/guide.md"))
        self.assertTrue(deslop_check.is_copywriting_path("README.md"))
        self.assertFalse(deslop_check.is_copywriting_path("docs/codex/book_export/native/foo.json"))
        self.assertFalse(deslop_check.is_copywriting_path("scripts/tool.py"))

        copy_diff = "\n".join([
            "+++ b/src/main/resources/assets/mycelialmind/lang/en_us.json",
            "@@ -0,0 +1,2 @@",
            '+  "item.test": "Fast \u2014 seamless tool",',
            '+  "item.ok": "Clean tooltip",',
            "+++ b/docs/notes.md",
            "@@ -0,0 +1,1 @@",
            "+## \U0001f680 Launch",
        ])
        errors, warnings = deslop_check.scan_copywriting_diff(copy_diff)
        self.assertEqual([(e.file, e.line, e.rule) for e in errors], [
            ("src/main/resources/assets/mycelialmind/lang/en_us.json", 1, "em_dash_copywriting")
        ])
        warn_rules = {(w.file, w.rule) for w in warnings}
        self.assertIn(("src/main/resources/assets/mycelialmind/lang/en_us.json", "copywriting_buzzword"), warn_rules)
        self.assertIn(("docs/notes.md", "copywriting_emoji"), warn_rules)

        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            py_file = root / "scripts" / "verbose.py"
            py_file.parent.mkdir(parents=True, exist_ok=True)
            lines = ["# header\n"] * 10 + [
                "# line one\n",
                "# line two\n",
                "# line three\n",
                "# line four\n",
                "x = 1\n",
            ]
            py_file.write_text("".join(lines), encoding="utf-8")
            diff_text = "+++ b/scripts/verbose.py\n@@ -0,0 +11,4 @@\n+# line one\n+# line two\n+# line three\n+# line four\n"
            findings, _ = deslop_check.scan_diff_text(diff_text, root)
            self.assertTrue(any(f.rule == "overexplained_comment_block" for f in findings))


if __name__ == "__main__":
    unittest.main()
