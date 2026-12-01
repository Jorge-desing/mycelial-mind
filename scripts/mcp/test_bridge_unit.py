"""Unit regression coverage for mycelial-mind-dev bridge tools and helpers."""

from __future__ import annotations

import asyncio
import json
import os
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import AsyncMock, patch

MCP_DIR = Path(__file__).resolve().parent
if str(MCP_DIR) not in sys.path:
    sys.path.insert(0, str(MCP_DIR))

import gradle_support
import parsers
import codemode_sync
import server


class BridgeUpgradeTests(unittest.TestCase):
    def setUp(self) -> None:
        server._CACHE.clear()
        server._AUDIT_SNAPSHOTS.clear()
        server._GRADLE_LOCK_PATH.unlink(missing_ok=True)

    def tearDown(self) -> None:
        server._GRADLE_LOCK_PATH.unlink(missing_ok=True)

    def test_bridge_health_reports_74_tools_gradle_lock_and_reload_flags(self) -> None:
        health = server.get_bridge_health()
        self.assertTrue(health["ok"])
        self.assertEqual(health["tool_count"], 74)
        self.assertIn("gradle_user_home", health)
        self.assertIn("local_gradle_home_available", health)
        self.assertIn("gradle_lock", health)
        self.assertFalse(health["gradle_lock"]["active"])
        self.assertIn("server_file_modified", health)
        self.assertIn("restart_recommended", health)
        self.assertEqual(health["server_file_modified"], health["restart_recommended"])

    def test_audit_codemode_sync_and_dry_run_sync(self) -> None:
        report = server.audit_codemode_sync(strict_tests=True)
        self.assertTrue(report["ok"], report)
        self.assertEqual(report["contract_errors"], [])
        self.assertEqual(report["test_warnings"], [])
        sync_dry = codemode_sync.sync_codemode_docs(server.REPO_ROOT, dry_run=True)
        self.assertTrue(sync_dry["ok"])
        self.assertEqual(sync_dry["changed_files"], [])

    def test_reexports_from_parsers_and_gradle_support(self) -> None:
        self.assertIs(server._annotate_gradle_result, parsers._annotate_gradle_result)
        self.assertIs(server._parse_hive_status_output, parsers._parse_hive_status_output)
        self.assertIs(server._parse_spark_tps_output, parsers._parse_spark_tps_output)
        self.assertIs(server._pick_minecraft_jvm_pid, parsers._pick_minecraft_jvm_pid)
        self.assertIs(server._build_gradle_task_command, gradle_support._build_gradle_task_command)
        self.assertIs(server._build_gradle_env, gradle_support._build_gradle_env)
        self.assertIs(server._is_gradle_wrapper_lock_error, gradle_support._is_gradle_wrapper_lock_error)

    def test_list_jmh_benchmarks_discovers_jmh_suites(self) -> None:
        jmh = server.list_jmh_benchmarks()
        self.assertTrue(jmh["ok"], jmh)
        self.assertGreaterEqual(jmh["benchmarks_count"], 2)
        self.assertGreaterEqual(jmh["count"], 9)
        by_class = {entry["class"]: entry for entry in jmh["benchmarks"]}
        self.assertIn("HomeostasisMapBenchmark", by_class)
        self.assertIn("VoxelVisitedBenchmark", by_class)
        self.assertGreaterEqual(by_class["HomeostasisMapBenchmark"]["method_count"], 7)
        self.assertGreaterEqual(by_class["VoxelVisitedBenchmark"]["method_count"], 2)

    def test_jmh_tasks_allowed_in_gradle_command_builder(self) -> None:
        cmd = server._build_gradle_task_command(["jmhClasses", "runJmh", "runVoxelJmh"], 2, False, True)
        self.assertEqual(cmd[:3], ["cmd.exe", "/c", "gradlew.bat"])
        self.assertEqual(cmd[3:6], ["jmhClasses", "runJmh", "runVoxelJmh"])
        self.assertIn("--offline", cmd)

    def test_get_mixin_overview_matches_repo_config(self) -> None:
        mx = server.get_mixin_overview()
        self.assertTrue(mx["ok"], mx)
        self.assertGreaterEqual(mx["common_count"], 6)
        self.assertGreaterEqual(mx["client_count"], 10)
        self.assertEqual(mx["total_count"], mx["common_count"] + mx["client_count"])
        self.assertEqual(mx["missing_files"], [])
        self.assertEqual(mx["unlisted_files"], [])
        self.assertTrue(mx["mods_toml_enabled"])
        self.assertGreaterEqual(mx["annotation_counts"].get("@Mixin", 0), 10)

    def test_animation_pair_validation(self) -> None:
        cmd = server._build_gradle_task_command(
            ["runAnimationVisualSmoke"],
            2,
            False,
            True,
            animation_pair="brute_warden",
        )
        self.assertIn("-PanimationPair=brute_warden", cmd)

        for bad_kwargs in (
            {"tasks": ["test"], "animation_pair": "brute_warden"},
            {"tasks": ["publishMods"], "animation_pair": "brute_warden"},
            {"tasks": ["runAnimationVisualSmoke"], "animation_pair": "bad;pair"},
        ):
            with self.assertRaises(ValueError):
                server._build_gradle_task_command(
                    max_workers=2,
                    no_daemon=False,
                    use_offline=True,
                    **bad_kwargs,
                )

    def test_diagnose_symptom_resolves_mixins_client(self) -> None:
        diag = server.diagnose_symptom("mixin", include_live_state=False)
        self.assertTrue(diag["ok"], diag)
        self.assertEqual(diag["symptom"], "mixins_client")
        self.assertIn("get_mixin_overview", diag["tools"])

    def test_audit_snapshot_and_diff_include_mixins(self) -> None:
        before = server.capture_audit_snapshot("before")["snapshot"]
        self.assertIn("mixins_ok", before)
        self.assertIn("mixins_common_count", before)
        self.assertIn("mixins_client_count", before)
        server._AUDIT_SNAPSHOTS["after"] = {
            **before,
            "mixins_client_count": before["mixins_client_count"] + 1,
        }
        diff = server.diff_audit_snapshots("before", "after")
        self.assertTrue(diff["ok"])
        self.assertEqual(diff["deltas"]["mixins_client_count"]["delta"], 1)

    def test_resource_mixins_overview_returns_valid_json(self) -> None:
        payload = json.loads(server.resource_mixins_overview())
        self.assertTrue(payload["ok"])
        self.assertGreaterEqual(payload["client_count"], 10)


class BridgeAsyncAndLockTests(unittest.IsolatedAsyncioTestCase):
    def setUp(self) -> None:
        server._CACHE.clear()
        server._GRADLE_LOCK_PATH.unlink(missing_ok=True)

    def tearDown(self) -> None:
        server._GRADLE_LOCK_PATH.unlink(missing_ok=True)

    async def test_validate_skills_reloads_module(self) -> None:
        server._CACHE.clear()
        with patch.object(server.importlib, "reload", wraps=server.importlib.reload) as reload_spy:
            res = await server.validate_skills()
        self.assertTrue(res["ok"], res)
        self.assertGreaterEqual(reload_spy.call_count, 1)

    async def test_get_repo_status_reads_git_worktree_async(self) -> None:
        repo = await server.get_repo_status(include_worktrees=True, max_dirty_files=10)
        self.assertTrue(repo["ok"], repo)
        self.assertTrue(repo["branch"])
        self.assertTrue(repo["head_sha"])
        self.assertGreaterEqual(repo["worktrees_count"], 1)
        self.assertLessEqual(len(repo["dirty_files"]), 10)

    async def test_resource_repo_status_returns_valid_json(self) -> None:
        payload = json.loads(await server.resource_repo_status())
        self.assertTrue(payload["ok"])
        self.assertTrue(payload["head_sha"])

    async def test_run_bridge_self_tests_parses_unittest_output_async(self) -> None:
        with patch.object(
            server,
            "_run_subprocess_async",
            new=AsyncMock(
                side_effect=[
                    {"ok": True, "exit_code": 0, "timed_out": False, "duration_secs": 0.1, "stdout_tail": "", "stderr_tail": ""},
                    {
                        "ok": True,
                        "exit_code": 0,
                        "timed_out": False,
                        "duration_secs": 0.4,
                        "stdout_tail": "",
                        "stderr_tail": "......\nRan 24 tests in 0.123s\n\nOK",
                    },
                ]
            ),
        ) as mock_run:
            res = await server.run_bridge_self_tests(include_py_compile=True)
        self.assertTrue(res["ok"], res)
        self.assertTrue(res["py_compile_ok"])
        self.assertTrue(res["unittest_ok"])
        self.assertEqual(res["tests_run"], 24)
        self.assertEqual(mock_run.call_count, 2)

    async def test_gradle_lock_serializes_in_process_calls(self) -> None:
        active = 0
        max_active = 0

        async def fake_subproc(*args, **kwargs):
            nonlocal active, max_active
            active += 1
            max_active = max(max_active, active)
            await asyncio.sleep(0.03)
            active -= 1
            return {"ok": True, "exit_code": 0, "timed_out": False, "duration_secs": 0.03, "stdout_tail": "", "stderr_tail": ""}

        with patch.object(server, "_run_subprocess_async", side_effect=fake_subproc):
            r1, r2 = await asyncio.gather(
                server.run_gradle_task(["test"], test_filter="HyphalPhysicsTest"),
                server.run_gradle_task(["test"], test_filter="ModCompatTest"),
            )
        self.assertTrue(r1["ok"] and r2["ok"])
        self.assertEqual(max_active, 1)
        self.assertFalse(server._GRADLE_LOCK_PATH.exists())

    async def test_gradle_lock_cleans_stale_dead_pid_lock(self) -> None:
        server._GRADLE_LOCK_PATH.parent.mkdir(parents=True, exist_ok=True)
        server._GRADLE_LOCK_PATH.write_text(
            json.dumps({"pid": 9999999, "instance_id": "dead", "operation": "old"}),
            encoding="utf-8",
        )
        with (
            patch.object(server, "_is_pid_alive", return_value=False),
            patch.object(
                server,
                "_run_subprocess_async",
                new=AsyncMock(
                    return_value={"ok": True, "exit_code": 0, "timed_out": False, "duration_secs": 0.01, "stdout_tail": "", "stderr_tail": ""}
                ),
            ),
        ):
            res = await server.run_gradle_task(["compileJava"])
        self.assertTrue(res["ok"], res)
        self.assertFalse(server._GRADLE_LOCK_PATH.exists())

    async def test_gradle_lock_returns_busy_error_when_live_pid_holds_lock(self) -> None:
        server._GRADLE_LOCK_PATH.parent.mkdir(parents=True, exist_ok=True)
        server._GRADLE_LOCK_PATH.write_text(
            json.dumps({"pid": 424242, "instance_id": "other", "operation": "runVerifyMod"}),
            encoding="utf-8",
        )
        with patch.object(server, "_is_pid_alive", return_value=True):
            health = server.get_bridge_health()
            self.assertTrue(health["gradle_lock"]["active"])
            self.assertEqual(health["gradle_lock"]["owner"]["pid"], 424242)
            res = await server.run_gradle_task(["compileJava"], lock_wait_secs=0.05)
        self.assertFalse(res["ok"])
        self.assertEqual(res["stage"], "gradle_lock")
        self.assertEqual(res["lock_owner"]["pid"], 424242)
        self.assertEqual(res["lock_owner"]["operation"], "runVerifyMod")

    async def test_gradle_wrapper_lock_falls_back_to_local_gradle_home(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            repo_tmp = Path(tmp)
            local_home = repo_tmp / ".gradle-user-home"
            local_home.mkdir()
            calls: list[tuple[list[str], dict[str, str]]] = []

            async def fake_subproc(cmd, **kwargs):
                calls.append((list(cmd), dict(kwargs.get("env") or {})))
                if len(calls) == 1:
                    return {
                        "ok": False,
                        "exit_code": 1,
                        "timed_out": False,
                        "duration_secs": 0.02,
                        "stdout_tail": "",
                        "stderr_tail": "java.nio.file.AccessDeniedException: C:\\Users\\test\\.gradle\\wrapper\\dists\\gradle.zip.lck",
                    }
                return {
                    "ok": True,
                    "exit_code": 0,
                    "timed_out": False,
                    "duration_secs": 0.03,
                    "stdout_tail": "BUILD SUCCESSFUL",
                    "stderr_tail": "",
                }

            clean_env = {k: v for k, v in os.environ.items() if k != "GRADLE_USER_HOME"}
            with (
                patch.dict(os.environ, clean_env, clear=True),
                patch.object(server, "REPO_ROOT", repo_tmp),
                patch.object(server, "_run_subprocess_async", side_effect=fake_subproc),
            ):
                res = await server.run_gradle_task(["test"], test_filter="HomeostasisPersistenceTest")

        self.assertTrue(res["ok"], res)
        self.assertTrue(res["gradle_home_fallback"])
        self.assertEqual(res["gradle_user_home"], str(local_home))
        self.assertEqual(len(calls), 2)
        self.assertNotIn("--offline", calls[0][0])
        self.assertIn("--offline", calls[1][0])
        self.assertEqual(calls[1][1].get("GRADLE_USER_HOME"), str(local_home))

    async def test_gradle_non_lock_failure_does_not_retry_fallback(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            repo_tmp = Path(tmp)
            (repo_tmp / ".gradle-user-home").mkdir()
            clean_env = {k: v for k, v in os.environ.items() if k != "GRADLE_USER_HOME"}
            with (
                patch.dict(os.environ, clean_env, clear=True),
                patch.object(server, "REPO_ROOT", repo_tmp),
                patch.object(
                    server,
                    "_run_subprocess_async",
                    new=AsyncMock(
                        return_value={
                            "ok": False,
                            "exit_code": 1,
                            "timed_out": False,
                            "duration_secs": 0.02,
                            "stdout_tail": "",
                            "stderr_tail": "error: cannot find symbol",
                        }
                    ),
                ) as mock_run,
            ):
                res = await server.run_gradle_task(["compileJava"])

        self.assertFalse(res["ok"])
        self.assertFalse(res["gradle_home_fallback"])
        self.assertEqual(mock_run.call_count, 1)

    async def test_run_verify_mod_wrapper_lock_falls_back_to_local_gradle_home(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            repo_tmp = Path(tmp)
            local_home = repo_tmp / ".gradle-user-home"
            local_home.mkdir()
            calls: list[dict[str, str]] = []

            async def fake_subproc(cmd, **kwargs):
                calls.append(dict(kwargs.get("env") or {}))
                if len(calls) == 1:
                    return {
                        "ok": False,
                        "exit_code": 1,
                        "timed_out": False,
                        "duration_secs": 0.02,
                        "stdout_tail": "",
                        "stderr_tail": "Could not create parent directory for lock file C:\\Users\\test\\.gradle\\wrapper\\dists\\gradle.zip.lck",
                    }
                return {
                    "ok": True,
                    "exit_code": 0,
                    "timed_out": False,
                    "duration_secs": 0.03,
                    "stdout_tail": "ALL VERIFICATION STEPS COMPLETED",
                    "stderr_tail": "",
                }

            clean_env = {k: v for k, v in os.environ.items() if k != "GRADLE_USER_HOME"}
            with (
                patch.dict(os.environ, clean_env, clear=True),
                patch.object(server, "REPO_ROOT", repo_tmp),
                patch.object(server, "_run_subprocess_async", side_effect=fake_subproc),
            ):
                res = await server.run_verify_mod(no_daemon=True)

        self.assertTrue(res["ok"], res)
        self.assertTrue(res["gradle_home_fallback"])
        self.assertEqual(res["gradle_user_home"], str(local_home))
        self.assertEqual(len(calls), 2)
        self.assertEqual(calls[1].get("GRADLE_USER_HOME"), str(local_home))

    async def test_run_preflight_audit_routes_changed_fast_and_rejects_invalid(self) -> None:
        bad = await server.run_preflight_audit(mode="bogus")
        self.assertFalse(bad["ok"])
        self.assertIn("Invalid mode", bad["error"])

        with (
            patch.object(
                server,
                "get_repo_status",
                new=AsyncMock(return_value={"ok": True, "dirty_files": [" M scripts/sound_studio/build_sounds.py", " M src/main/java/com/alex/mycelialmind/mixin/MinecraftMixin.java"]}),
            ),
            patch.object(server, "get_bridge_health", return_value={"ok": True, "tool_count": 73}),
            patch.object(server, "validate_skills", new=AsyncMock(return_value={"ok": True, "exit_code": 0})),
            patch.object(server, "audit_codemode_sync", return_value={"ok": True, "contract_ok": True, "tests_ok": True, "contract_errors": [], "test_warnings": []}),
            patch.object(server, "get_mixin_overview", return_value={"ok": True, "total_count": 16}),
            patch.object(server, "run_sound_studio", new=AsyncMock(return_value={"ok": True})) as sound_mock,
            patch.object(server, "audit_sound_masking", return_value={"ok": True, "high_risk_count": 0}) as mask_mock,
            patch.object(server, "run_model_studio", new=AsyncMock(return_value={"ok": True})) as model_mock,
        ):
            changed_res = await server.run_preflight_audit(mode="changed")

        self.assertTrue(changed_res["ok"], changed_res)
        self.assertEqual(changed_res["effective_mode"], "changed")
        self.assertIn("sound_studio", changed_res["selected_checks"])
        self.assertIn("sound_masking", changed_res["selected_checks"])
        self.assertIn("mixins", changed_res["selected_checks"])
        self.assertNotIn("model_studio", changed_res["selected_checks"])
        sound_mock.assert_awaited_once()
        mask_mock.assert_called_once()
        model_mock.assert_not_awaited()

        with (
            patch.object(server, "get_repo_status", new=AsyncMock(return_value={"ok": True, "dirty_files": []})),
            patch.object(server, "get_bridge_health", return_value={"ok": True, "tool_count": 73}),
            patch.object(server, "validate_skills", new=AsyncMock(return_value={"ok": True, "exit_code": 0})),
            patch.object(server, "audit_codemode_sync", return_value={"ok": True, "contract_ok": True, "tests_ok": True, "contract_errors": [], "test_warnings": []}),
            patch.object(server, "get_mixin_overview", return_value={"ok": True, "total_count": 16}),
            patch.object(server, "audit_mod_assets", return_value={"ok": True}),
        ):
            fast_res = await server.run_preflight_audit(mode="changed")

        self.assertTrue(fast_res["ok"], fast_res)
        self.assertEqual(fast_res["effective_mode"], "fast")
        self.assertEqual(fast_res["selected_checks"], ["health", "skills", "codemode_sync", "mixins", "assets"])

    def test_gametest_filter_and_timings_parser(self) -> None:
        cmd = gradle_support._build_gradle_task_command(
            ["runGameTestServer"], 2, False, True, isolated_gametests=True, gametest_filter="homeostasis,entity_ai_*"
        )
        self.assertIn("-PgameTestFilter=homeostasis,entity_ai_*", cmd)
        self.assertIn("-PisolatedGameTests=true", cmd)
        with self.assertRaises(ValueError):
            gradle_support._build_gradle_task_command(["test"], 2, False, True, gametest_filter="homeostasis")
        with self.assertRaises(ValueError):
            gradle_support._build_gradle_task_command(["runGameTestServer"], 2, False, True, gametest_filter="bad;cmd")

        parsed = server._parse_gametest_timings_text(
            "[01dic2026 11:47:08.000] [Server thread/INFO] [net.minecraft.gametest.framework.GameTestRunner/]: Running test batch 'fast_b:0' (2 tests)...\n"
            "[01dic2026 11:47:08.150] [Server thread/INFO] [net.minecraft.gametest.framework.GameTestRunner/]: Running test batch 'slow_b:0' (4 tests)...\n"
            "[01dic2026 11:47:08.900] [Server thread/INFO] [net.minecraft.gametest.framework.GameTestServer/]: ========= 6 GAME TESTS COMPLETE IN 0.900 s ======================\n"
            "[01dic2026 11:47:08.901] [Server thread/INFO] [net.minecraft.gametest.framework.GameTestServer/]: All 6 required tests passed :)\n",
            "artifacts/diagnostics/isolated-gametest-server/logs/latest.log",
        )
        self.assertTrue(parsed["ok"])
        self.assertEqual(parsed["total_tests"], 6)
        self.assertEqual(parsed["batch_count"], 2)
        self.assertEqual(parsed["top_slowest"][0]["batch"], "slow_b:0")
        self.assertEqual(parsed["top_slowest"][0]["seconds"], 0.75)


if __name__ == "__main__":
    unittest.main()
