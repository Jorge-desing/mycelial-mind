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

    def test_bridge_health_reports_98_tools_gradle_lock_and_reload_flags(self) -> None:
        health = server.get_bridge_health()
        self.assertTrue(health["ok"])
        self.assertEqual(health["tool_count"], 98)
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
        self.assertIn("model_studio", report["facts"]["studio_test_counts"])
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
        self.assertIs(server._is_gradle_tls_truststore_error, gradle_support._is_gradle_tls_truststore_error)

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
        self.assertTrue(payload["ok"], payload)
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
            patch.object(server, "run_deslop_check", new=AsyncMock(return_value={"ok": True, "findings_count": 0, "files_scanned": 2, "advisory_warnings": []})) as deslop_mock,
        ):
            changed_res = await server.run_preflight_audit(mode="changed")

        self.assertTrue(changed_res["ok"], changed_res)
        self.assertEqual(changed_res["effective_mode"], "changed")
        self.assertIn("sound_studio", changed_res["selected_checks"])
        self.assertIn("sound_masking", changed_res["selected_checks"])
        self.assertIn("mixins", changed_res["selected_checks"])
        self.assertIn("deslop_check", changed_res["selected_checks"])
        self.assertNotIn("model_studio", changed_res["selected_checks"])
        sound_mock.assert_awaited_once()
        mask_mock.assert_called_once()
        deslop_mock.assert_awaited_once()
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

    async def test_gradle_tls_windows_root_falls_back_to_jks(self) -> None:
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
                    "stderr_tail": "java.security.KeyManagementException: unable to load WINDOWS-ROOT trustStore",
                }
            return {
                "ok": True,
                "exit_code": 0,
                "timed_out": False,
                "duration_secs": 0.03,
                "stdout_tail": "BUILD SUCCESSFUL",
                "stderr_tail": "",
            }

        with patch.object(server, "_run_subprocess_async", side_effect=fake_subproc):
            res = await server.run_gradle_task(["compileJava"])

        self.assertTrue(res["ok"], res)
        self.assertTrue(res["gradle_tls_fallback"])
        self.assertFalse(res["gradle_home_fallback"])
        self.assertEqual(len(calls), 2)
        self.assertIn("-Djavax.net.ssl.trustStoreType=JKS", calls[1][0])
        self.assertIn("-Djavax.net.ssl.trustStoreType=JKS", calls[1][1].get("GRADLE_OPTS", ""))

    async def test_preflight_audit_infers_java_filters_for_gradle_and_gametests(self) -> None:
        with (
            patch.object(
                server,
                "get_repo_status",
                new=AsyncMock(
                    return_value={
                        "ok": True,
                        "dirty_files": [
                            " M src/main/java/com/alex/mycelialmind/hive/HiveMindSavedData.java",
                            " M src/main/java/com/alex/mycelialmind/colony/SovereignColonyDirector.java",
                        ],
                    }
                ),
            ),
            patch.object(server, "get_bridge_health", return_value={"ok": True, "tool_count": 76}),
            patch.object(server, "validate_skills", new=AsyncMock(return_value={"ok": True, "exit_code": 0})),
            patch.object(server, "audit_codemode_sync", return_value={"ok": True, "contract_ok": True, "tests_ok": True}),
            patch.object(server, "get_mixin_overview", return_value={"ok": True}),
            patch.object(server, "audit_mod_assets", return_value={"ok": True}),
            patch.object(server, "run_deslop_check", new=AsyncMock(return_value={"ok": True, "findings_count": 0})),
            patch.object(server, "run_gradle_task", new=AsyncMock(return_value={"ok": True, "summary_markers": ["PASS"]})) as gradle_mock,
        ):
            res = await server.run_preflight_audit(mode="changed", include_gradle=True, include_gametests=True)

        self.assertTrue(res["ok"], res)
        self.assertEqual(res["inferred_test_filter"], "")
        self.assertEqual(res["inferred_gametest_filter"], "hive,colony")
        gradle_mock.assert_awaited_once_with(
            ["test", "runGameTestServer"],
            isolated_gametests=True,
            test_filter="",
            gametest_filter="hive,colony",
            timeout_secs=300,
        )

    async def test_preflight_audit_appends_arch_test_for_filtered_main_java_changes(self) -> None:
        self.assertIn("archTest", gradle_support._ALLOWED_GRADLE_TASKS)
        arch_cmd = gradle_support._build_gradle_task_command(
            ["test", "archTest"], 2, False, True, test_filter="Hive*"
        )
        self.assertEqual(arch_cmd[3:7], ["test", "--tests", "Hive*", "archTest"])

        with (
            patch.object(
                server,
                "get_repo_status",
                new=AsyncMock(
                    return_value={
                        "ok": True,
                        "dirty_files": [
                            " M src/main/java/com/alex/mycelialmind/hive/HiveMindSavedData.java",
                        ],
                    }
                ),
            ),
            patch.object(server, "get_bridge_health", return_value={"ok": True, "tool_count": 76}),
            patch.object(server, "validate_skills", new=AsyncMock(return_value={"ok": True, "exit_code": 0})),
            patch.object(server, "audit_codemode_sync", return_value={"ok": True, "contract_ok": True, "tests_ok": True}),
            patch.object(server, "get_mixin_overview", return_value={"ok": True}),
            patch.object(server, "audit_mod_assets", return_value={"ok": True}),
            patch.object(server, "run_deslop_check", new=AsyncMock(return_value={"ok": True, "findings_count": 0})),
            patch.object(server, "run_gradle_task", new=AsyncMock(return_value={"ok": True, "summary_markers": ["PASS"]})) as gradle_mock,
        ):
            res = await server.run_preflight_audit(mode="changed", include_gradle=True)

        self.assertTrue(res["ok"], res)
        self.assertEqual(res["inferred_test_filter"], "Hive*")
        gradle_mock.assert_awaited_once_with(
            ["test", "archTest"],
            isolated_gametests=False,
            test_filter="Hive*",
            gametest_filter="",
            timeout_secs=300,
        )

    def test_cleanup_diagnostics_preserves_protected_and_active_sessions(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            diag = root / "artifacts" / "diagnostics"
            (diag / "live-smoke-active1").mkdir(parents=True)
            (diag / "live-smoke-active1" / "server.log").write_bytes(b"a" * 50)
            (diag / "live-smoke-closed1").mkdir(parents=True)
            (diag / "live-smoke-closed1" / "server.log").write_bytes(b"b" * 100)
            (diag / "isolated-gametest-server").mkdir(parents=True)
            (diag / "isolated-gametest-server" / "keep.txt").write_bytes(b"c" * 20)
            reports = diag / "live-reports"
            reports.mkdir(parents=True)
            (reports / "live-report-latest.json").write_text("{}", encoding="utf-8")
            for idx in range(12):
                p = reports / f"run-{idx:02d}.json"
                p.write_text("{}", encoding="utf-8")
                os.utime(p, (1000 + idx, 1000 + idx))
            logs_dir = root / "logs"
            logs_dir.mkdir(parents=True)
            old_gz = logs_dir / "old.log.gz"
            old_gz.write_bytes(b"d" * 30)
            os.utime(old_gz, (1000, 1000))
            fresh_gz = logs_dir / "fresh.log.gz"
            fresh_gz.write_bytes(b"e" * 30)

            try:
                server._LIVE_SESSIONS["active1"] = {"server_proc": None}
                with patch.object(server, "REPO_ROOT", root):
                    dry = server.cleanup_diagnostics(dry_run=True, keep_days=7, keep_latest_reports=10)
                    self.assertTrue(dry["ok"])
                    self.assertTrue(dry["dry_run"])
                    self.assertEqual(dry["candidates_count"], 4)  # 1 closed smoke + 1 old.log.gz + 2 excess live-reports
                    self.assertEqual(dry["deleted_count"], 0)
                    self.assertEqual(dry["skipped_active"], ["artifacts/diagnostics/live-smoke-active1"])

                    applied = server.cleanup_diagnostics(dry_run=False, keep_days=7, keep_latest_reports=10)
                    self.assertTrue(applied["ok"])
                    self.assertEqual(applied["deleted_count"], 4)
            finally:
                server._LIVE_SESSIONS.pop("active1", None)

            self.assertTrue((diag / "live-smoke-active1").exists())
            self.assertFalse((diag / "live-smoke-closed1").exists())
            self.assertTrue((diag / "isolated-gametest-server" / "keep.txt").exists())
            self.assertTrue((reports / "live-report-latest.json").exists())
            self.assertFalse(old_gz.exists())
            self.assertTrue(fresh_gz.exists())

    async def test_package_dist_parses_script_json_output(self) -> None:
        mock_payload = {"ok": True, "version": "2.3.0", "jar_sha256": "ABC123", "verified": True}
        with patch.object(
            server,
            "_run_ps1_async",
            new=AsyncMock(
                return_value={
                    "ok": True,
                    "exit_code": 0,
                    "stdout_tail": json.dumps(mock_payload),
                    "stderr_tail": "",
                }
            ),
        ) as ps_mock:
            res = await server.package_dist(verify_only=True, keep_old=True)

        self.assertTrue(res["ok"])
        self.assertEqual(res["jar_sha256"], "ABC123")
        ps_mock.assert_awaited_once_with(
            "scripts/Package-Dist.ps1",
            ["-Json", "-VerifyOnly", "-KeepOld"],
            timeout_secs=120,
            tail_lines=40,
        )

    def test_sanitize_subprocess_env_strips_broken_git_config_and_keeps_valid(self) -> None:
        cleaned_missing_val, changed_missing_val = server._sanitize_subprocess_env(
            {"PATH": "C:/Windows", "GIT_CONFIG_COUNT": "1", "GIT_CONFIG_KEY_0": "http.extraheader"}
        )
        self.assertTrue(changed_missing_val)
        self.assertEqual(cleaned_missing_val, {"PATH": "C:/Windows"})

        cleaned_bad_count, changed_bad_count = server._sanitize_subprocess_env(
            {"PATH": "C:/Windows", "GIT_CONFIG_COUNT": "nan", "GIT_CONFIG_VALUE_0": "v"}
        )
        self.assertTrue(changed_bad_count)
        self.assertEqual(cleaned_bad_count, {"PATH": "C:/Windows"})

        cleaned_orphan, changed_orphan = server._sanitize_subprocess_env(
            {"PATH": "C:/Windows", "GIT_CONFIG_KEY_0": "user.name"}
        )
        self.assertTrue(changed_orphan)
        self.assertEqual(cleaned_orphan, {"PATH": "C:/Windows"})

        preserved, changed_valid = server._sanitize_subprocess_env(
            {
                "PATH": "C:/Windows",
                "GIT_CONFIG_COUNT": "1",
                "GIT_CONFIG_KEY_0": "user.name",
                "GIT_CONFIG_VALUE_0": "",
            }
        )
        self.assertFalse(changed_valid)
        self.assertEqual(preserved["GIT_CONFIG_COUNT"], "1")
        self.assertEqual(preserved["GIT_CONFIG_VALUE_0"], "")

    async def test_run_verify_mod_forwards_filters_and_rejects_unsafe_filter(self) -> None:
        with patch.object(
            server,
            "_run_subprocess_async",
            new=AsyncMock(return_value={"ok": True, "exit_code": 0, "stdout_tail": "ALL VERIFICATION STEPS COMPLETED SUCCESSFULLY", "stderr_tail": ""}),
        ) as sub_mock:
            ok_res = await server.run_verify_mod(
                game_test_filter="homeostasis,colony*",
                isolated_gametests=True,
                skip_studios=True,
            )

        self.assertTrue(ok_res["ok"])
        invoked_cmd = sub_mock.await_args.args[0]
        self.assertIn("-IsolatedGameTests", invoked_cmd)
        self.assertIn("-SkipStudios", invoked_cmd)
        idx = invoked_cmd.index("-GameTestFilter")
        self.assertEqual(invoked_cmd[idx + 1], "homeostasis,colony*")

        with patch.object(server, "_run_subprocess_async", new=AsyncMock()) as bad_sub_mock:
            bad_res = await server.run_verify_mod(game_test_filter="bad;whoami")

        self.assertFalse(bad_res["ok"])
        self.assertIn("Invalid game_test_filter", bad_res["error"])
        bad_sub_mock.assert_not_called()

    def test_git_hook_runner_blocks_tmp_routes_selective_checks_and_runs_pre_push(self) -> None:
        repo_root = Path(__file__).resolve().parents[2]
        if str(repo_root) not in sys.path:
            sys.path.insert(0, str(repo_root))
        from scripts import git_hook_runner

        unrelated = git_hook_runner.plan_pre_commit_checks(["README.md", "docs/notes.md"])
        self.assertEqual(unrelated["blocked_tmp"], [])
        self.assertFalse(unrelated["run_skills_check"])
        self.assertFalse(unrelated["run_mcp_unit_tests"])
        self.assertFalse(unrelated["run_spotless_check"])
        self.assertEqual(unrelated["py_compile_targets"], [])

        java_main = git_hook_runner.plan_pre_commit_checks(["src/main/java/Foo.java"])
        self.assertTrue(java_main["run_spotless_check"])
        self.assertFalse(java_main["run_skills_check"])
        self.assertFalse(java_main["run_mcp_unit_tests"])

        java_test = git_hook_runner.plan_pre_commit_checks(["src/test/java/BarTest.java"])
        self.assertTrue(java_test["run_spotless_check"])

        skill_only = git_hook_runner.plan_pre_commit_checks([".agents/skills/mycelial-codemode/SKILL.md"])
        self.assertFalse(skill_only["run_skills_check"])
        self.assertFalse(skill_only["run_mcp_unit_tests"])
        self.assertFalse(skill_only["run_spotless_check"])

        mcp_edit = git_hook_runner.plan_pre_commit_checks(
            ["scripts/mcp/server.py", "scripts/git_hook_runner.py", "scripts/agy_skill_router.py"]
        )
        self.assertFalse(mcp_edit["run_skills_check"])
        self.assertFalse(mcp_edit["run_mcp_unit_tests"])
        self.assertFalse(mcp_edit["run_spotless_check"])
        self.assertEqual(
            mcp_edit["py_compile_targets"],
            ["scripts/mcp/server.py", "scripts/git_hook_runner.py", "scripts/agy_skill_router.py"],
        )

        self.assertEqual(git_hook_runner.run_pre_commit(staged_files=[".agent-tmp/scratch.py"]), 1)
        self.assertEqual(
            git_hook_runner.run_pre_commit(staged_files=["src/generated/resources/data/mycelialmind/test.json"]),
            1,
        )

        fake_tok = "ghp_" + "A" * 36
        secret_diff = f"+++ b/scripts/leak.py\n@@ -0,0 +1,2 @@\n+TOKEN = '{fake_tok}'\n+x = 1\n"
        self.assertEqual(
            git_hook_runner.scan_diff_for_secrets(secret_diff),
            [{"file": "scripts/leak.py", "line": 1, "rule": "github_token"}],
        )
        self.assertEqual(git_hook_runner.scan_diff_for_secrets("+++ b/scripts/ok.py\n@@ -0,0 +1 @@\n+x = 1\n"), [])
        self.assertEqual(
            git_hook_runner.run_pre_commit(staged_files=["scripts/leak.py"], staged_diff=secret_diff),
            1,
        )
        em_dash_diff = "+++ b/docs/guide.md\n@@ -0,0 +1,1 @@\n+Fast \u2014 bad\n"
        self.assertEqual(
            git_hook_runner.run_pre_commit(staged_files=["docs/guide.md"], staged_diff=em_dash_diff),
            1,
        )

        with patch.object(git_hook_runner, "_execute_step", return_value=False) as spotless_fail_mock:
            self.assertEqual(git_hook_runner.run_pre_commit(staged_files=["src/test/java/BarTest.java"]), 1)
        self.assertEqual([call.args[0] for call in spotless_fail_mock.call_args_list], ["spotlessCheck"])

        with patch.object(git_hook_runner, "_execute_step", return_value=True) as exec_mock:
            push_rc = git_hook_runner.run_pre_push(repo_root=repo_root)

        self.assertEqual(push_rc, 0)
        step_names = [call.args[0] for call in exec_mock.call_args_list]
        self.assertEqual(step_names, ["codemode_sync"])
        self.assertNotIn("--strict", exec_mock.call_args_list[0].args[1])

    def test_hook_strips_empty_git_config_values_only_on_windows(self) -> None:
        from scripts import git_hook_runner
        env = {"PATH": "example", "GIT_CONFIG_COUNT": "1",
               "GIT_CONFIG_KEY_0": "http.extraheader", "GIT_CONFIG_VALUE_0": ""}
        with patch.object(git_hook_runner, "_is_windows", return_value=True):
            cleaned, changed = git_hook_runner.sanitize_subprocess_env(env)
        self.assertTrue(changed)
        self.assertEqual(cleaned, {"PATH": "example"})
        with patch.object(git_hook_runner, "_is_windows", return_value=False):
            preserved, changed = git_hook_runner.sanitize_subprocess_env(env)
        self.assertFalse(changed)
        self.assertEqual(preserved, env)

    def test_git_hook_runner_resolves_pyvenv_base_python_and_fallback(self) -> None:
        repo_root = Path(__file__).resolve().parents[2]
        if str(repo_root) not in sys.path:
            sys.path.insert(0, str(repo_root))
        from scripts import git_hook_runner

        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            venv_dir = root / "scripts" / "mcp" / ".venv"
            site_pkgs = venv_dir / "Lib" / "site-packages"
            base_dir = root / "base_py"
            site_pkgs.mkdir(parents=True)
            base_dir.mkdir(parents=True)
            exe_win = base_dir / "python.exe"
            exe_posix = base_dir / "python"
            exe_win.write_text("", encoding="utf-8")
            exe_posix.write_text("", encoding="utf-8")

            # 1) Explicit `executable = ...` in pyvenv.cfg
            (venv_dir / "pyvenv.cfg").write_text(
                f"home = {base_dir}\nexecutable = {exe_win}\n",
                encoding="utf-8",
            )
            parsed = git_hook_runner._parse_pyvenv_base_python(venv_dir)
            self.assertEqual(parsed, (str(exe_win), site_pkgs))

            # 2) Fallback to `home` when `executable` is omitted
            (venv_dir / "pyvenv.cfg").write_text(
                f"home = {base_dir}\n",
                encoding="utf-8",
            )
            with patch.object(git_hook_runner, "_is_windows", return_value=True):
                fallback_parsed = git_hook_runner._parse_pyvenv_base_python(venv_dir)
                self.assertEqual(fallback_parsed, (str(exe_win), site_pkgs))

            # Restore `executable` for clean cross-platform command checks
            (venv_dir / "pyvenv.cfg").write_text(
                f"home = {base_dir}\nexecutable = {exe_win}\n",
                encoding="utf-8",
            )
            with (
                patch.object(git_hook_runner, "_resolve_mcp_venv_dir", return_value=venv_dir),
                patch.object(git_hook_runner, "_is_windows", return_value=True),
            ):
                win_cmd = git_hook_runner._resolve_mcp_unittest_command(
                    repo_root=root,
                    test_targets=("t1.py", "t2.py"),
                )
            self.assertEqual(win_cmd[0], str(exe_win))
            self.assertEqual(win_cmd[2:5], ["_run-venv-unittest", "--site-packages", str(site_pkgs)])
            self.assertEqual(win_cmd[5:], ["t1.py", "t2.py"])

            with (
                patch.object(git_hook_runner, "_resolve_mcp_python", return_value="/usr/bin/python3"),
                patch.object(git_hook_runner, "_is_windows", return_value=False),
            ):
                posix_cmd = git_hook_runner._resolve_mcp_unittest_command(
                    repo_root=root,
                    test_targets=("t1.py",),
                )
            self.assertEqual(posix_cmd, ["/usr/bin/python3", "-m", "unittest", "t1.py"])

    def test_modular_tools_package_reexports_all_98_tools_and_facts(self) -> None:
        facts = codemode_sync.collect_codemode_facts(server.REPO_ROOT)
        self.assertEqual(facts["tool_count"], 98)
        self.assertEqual(facts["resource_count"], 10)
        self.assertEqual(len(server._TOOL_TAGS), 98)
        self.assertEqual(set(facts["tools"]), set(server._TOOL_TAGS))
        for tool_name in server._TOOL_TAGS:
            self.assertTrue(hasattr(server, tool_name), f"Missing server.{tool_name}")
        for mod_name in ("blockbench", "code", "diagnostics", "gradle_tools", "live_sessions", "mcpilot", "meta", "rcon", "studios"):
            self.assertTrue((server.MCP_DIR / "tools" / f"{mod_name}.py").is_file(), mod_name)

    def test_run_subprocess_preserves_valid_empty_git_config_from_host(self) -> None:
        before_git = server._FALLBACK_STATS["git_env_sanitized"]
        with tempfile.TemporaryDirectory() as temp_dir, patch.dict(os.environ, {
            "TEMP": temp_dir,
            "TMP": temp_dir,
            "GIT_CONFIG_COUNT": "1",
            "GIT_CONFIG_KEY_0": "mycelial.testEmpty",
            "GIT_CONFIG_VALUE_0": "",
        }):
            with patch.object(server, "_resolve_temp_dir", return_value=temp_dir):
                res = server._run_subprocess(
                    [sys.executable, "-c", (
                        "import os, json; print(json.dumps(["
                        "os.getenv('GIT_CONFIG_COUNT'), os.getenv('GIT_CONFIG_KEY_0'), "
                        "os.getenv('GIT_CONFIG_VALUE_0')]))"
                    )],
                    timeout_secs=15,
                )
        self.assertTrue(res["ok"], res)
        self.assertEqual(json.loads(res["stdout_tail"]), ["1", "mycelial.testEmpty", ""])
        self.assertEqual(server._FALLBACK_STATS["git_env_sanitized"], before_git)

    def test_bridge_metrics_reports_uptime_last_ms_and_fallback_counters(self) -> None:
        before_git = server._FALLBACK_STATS["git_env_sanitized"]
        res = server._run_subprocess(
            [sys.executable, "-c", "print('ok')"],
            env={**os.environ, "GIT_CONFIG_COUNT": "1", "GIT_CONFIG_KEY_0": "user.name"},
            timeout_secs=15,
        )
        self.assertTrue(res["ok"])
        server.get_bridge_health()
        metrics = server.get_bridge_metrics()
        self.assertTrue(metrics["ok"])
        self.assertIsInstance(metrics["uptime_secs"], float)
        self.assertGreaterEqual(metrics["uptime_secs"], 0.0)
        self.assertEqual(
            set(metrics["fallbacks"]),
            {"gradle_home_lock", "gradle_tls_jks", "gradle_offline_global", "git_env_sanitized"},
        )
        self.assertGreaterEqual(metrics["fallbacks"]["git_env_sanitized"], before_git + 1)
        self.assertIn("last_ms", metrics["tools"]["get_bridge_health"])

    def test_bridge_health_flags_modified_tool_submodule(self) -> None:
        meta_path = (server.MCP_DIR / "tools" / "meta.py").resolve()
        self.assertIn(meta_path, server._BRIDGE_FILE_MTIMES)
        orig_mtime = server._BRIDGE_FILE_MTIMES[meta_path]
        with patch.dict(server._BRIDGE_FILE_MTIMES, {meta_path: orig_mtime - 5.0}):
            health = server.get_bridge_health()
        self.assertTrue(health["server_file_modified"])
        self.assertTrue(health["restart_recommended"])

    def test_list_gametests_parses_multiline_annotations_consistently(self) -> None:
        gt = server.list_gametests()
        facts = codemode_sync.collect_codemode_facts(server.REPO_ROOT)
        from collections import Counter

        by_batch = dict(Counter(item["batch"] for item in gt["tests"]))
        self.assertEqual(gt["count"], facts["gametest_count"])
        self.assertEqual(by_batch, facts["gametest_batch_counts"])
        self.assertEqual(by_batch.get("hive_brain_clean_room"), 9)

    def test_codemode_sync_flags_undocumented_gametest_batch(self) -> None:
        real_facts = codemode_sync.collect_codemode_facts(server.REPO_ROOT)
        fake_facts = {
            **real_facts,
            "gametest_batch_counts": {**real_facts["gametest_batch_counts"], "fake_unlisted_batch": 1},
        }
        with patch.object(codemode_sync, "collect_codemode_facts", return_value=fake_facts):
            report = codemode_sync.audit_codemode_sync(server.REPO_ROOT, strict_tests=True)
        self.assertFalse(report["ok"])
        self.assertFalse(report["tests_ok"])
        self.assertTrue(
            any("fake_unlisted_batch" in w for w in report["test_warnings"]),
            report["test_warnings"],
        )

    def test_get_registered_content_extracts_helper_wrapped_particles_and_components(self) -> None:
        server._invalidate_cache()
        reg = server.get_registered_content()
        self.assertGreaterEqual(len(reg.get("ModParticles", [])), 34)
        self.assertIn("hive_dust", reg.get("ModParticles", []))
        self.assertIn("infection", reg.get("ModParticles", []))
        self.assertTrue(
            {"armor_rank", "engram_id", "staff_mode", "trait_id"}.issubset(
                set(reg.get("ModDataComponents", []))
            ),
            reg.get("ModDataComponents"),
        )
        audit = server.audit_mod_assets()
        self.assertTrue(audit["ok"], audit)

    def test_anti_slop_gradle_tasks_visual_smoke_modes_and_rewrite_no_config_cache(self) -> None:
        for task in ("check", "jar", "spotlessApply", "spotlessCheck", "pmdMain", "pmdTest", "cpdCheck", "cpdTestCheck", "cpdProductionCheck"):
            cmd = server._build_gradle_task_command([task], 2, False, False)
            self.assertIn(task, cmd)

        for rw_task in ("rewriteDryRun", "rewriteRun"):
            cmd = server._build_gradle_task_command([rw_task], 2, True, False)
            self.assertIn(rw_task, cmd)
            self.assertIn("--no-configuration-cache", cmd)

        for mode, prop in (
            ("weapon", "-PweaponVisualSmoke=true"),
            ("campaign_persistence", "-PcampaignPersistenceSmoke=true"),
            ("campaign_route", "-PcampaignRouteSmoke=true"),
            ("campaign_scanner", "-PcampaignScannerSmoke=true"),
            ("campaign_boss_shield", "-PcampaignBossShieldSmoke=true"),
        ):
            cmd = server._build_gradle_task_command(["runVisualSmoke"], 2, False, False, visual_smoke_mode=mode)
            self.assertIn(prop, cmd)

    async def test_gradle_tls_pkix_forces_no_daemon_on_jks_retry(self) -> None:
        calls: list[tuple[list[str], dict[str, str]]] = []

        async def fake_subproc(cmd, **kwargs):
            calls.append((list(cmd), dict(kwargs.get("env") or {})))
            if len(calls) == 1:
                return {
                    "ok": False,
                    "exit_code": 1,
                    "timed_out": False,
                    "duration_secs": 0.2,
                    "stdout_tail": "PKIX path building failed: trustAnchors parameter must be non-empty",
                    "stderr_tail": "",
                }
            return {"ok": True, "exit_code": 0, "timed_out": False, "duration_secs": 0.2, "stdout_tail": "BUILD SUCCESSFUL", "stderr_tail": ""}

        with patch.object(server, "_run_subprocess_async", side_effect=fake_subproc):
            res = await server.run_gradle_task(["compileJava"], no_daemon=False)
        self.assertTrue(res["ok"], res)
        self.assertTrue(res["gradle_tls_fallback"])
        self.assertEqual(len(calls), 2)
        self.assertNotIn("--no-daemon", calls[0][0])
        self.assertIn("--no-daemon", calls[1][0])
        self.assertIn("-Djavax.net.ssl.trustStoreType=JKS", calls[1][0])

    async def test_gradle_offline_cache_miss_falls_back_to_global_home(self) -> None:
        before_stat = server._FALLBACK_STATS["gradle_offline_global"]
        with tempfile.TemporaryDirectory() as tmp:
            local_home = Path(tmp) / ".gradle-user-home"
            local_home.mkdir()
            calls: list[tuple[list[str], dict[str, str]]] = []

            async def fake_subproc(cmd, **kwargs):
                calls.append((list(cmd), dict(kwargs.get("env") or {})))
                if len(calls) == 1:
                    return {
                        "ok": False,
                        "exit_code": 1,
                        "timed_out": False,
                        "duration_secs": 0.2,
                        "stdout_tail": "No cached version of com.tngtech.archunit:archunit-junit5:1.4.0 available for offline mode.",
                        "stderr_tail": "",
                    }
                return {"ok": True, "exit_code": 0, "timed_out": False, "duration_secs": 0.2, "stdout_tail": "BUILD SUCCESSFUL", "stderr_tail": ""}

            with (
                patch.dict(os.environ, {"GRADLE_USER_HOME": str(local_home)}),
                patch.object(server, "_run_subprocess_async", side_effect=fake_subproc),
            ):
                res = await server.run_gradle_task(["archTest"], gradle_home="auto")
        self.assertTrue(res["ok"], res)
        self.assertTrue(res["gradle_offline_global_fallback"])
        self.assertGreaterEqual(server._FALLBACK_STATS["gradle_offline_global"], before_stat + 1)
        self.assertEqual(len(calls), 2)
        self.assertIn("--offline", calls[0][0])
        self.assertNotIn("--offline", calls[1][0])
        self.assertEqual(calls[0][1].get("GRADLE_USER_HOME"), str(local_home))
        self.assertNotIn("GRADLE_USER_HOME", calls[1][1])

        with self.assertRaises(ValueError):
            server._normalize_gradle_home_mode("invalid_mode")

    def test_get_latest_quality_report_parses_namespaced_pmd_cpd_and_rewrite_patch(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            pmd_dir = root / "build" / "reports" / "pmd"
            cpd_dir = root / "build" / "reports" / "cpd"
            rw_dir = root / "build" / "reports" / "rewrite"
            pmd_dir.mkdir(parents=True)
            cpd_dir.mkdir(parents=True)
            rw_dir.mkdir(parents=True)
            sample_java = root / "src" / "main" / "java" / "Foo.java"
            (pmd_dir / "main.xml").write_text(
                f'<?xml version="1.0" encoding="UTF-8"?>\n'
                f'<pmd xmlns="http://pmd.sourceforge.net/report/2.0.0" version="7.7.0">\n'
                f'  <file name="{sample_java}">\n'
                f'    <violation beginline="42" rule="CognitiveComplexity" priority="3">Too complex</violation>\n'
                f'  </file>\n'
                f'</pmd>\n',
                encoding="utf-8",
            )
            (pmd_dir / "test.xml").write_text(
                '<?xml version="1.0" encoding="UTF-8"?><pmd xmlns="http://pmd.sourceforge.net/report/2.0.0"></pmd>\n',
                encoding="utf-8",
            )
            (cpd_dir / "cpdCheck.xml").write_text(
                f'<?xml version="1.0" encoding="UTF-8"?>\n'
                f'<pmd-cpd xmlns="https://pmd-code.org/schema/cpd-report">\n'
                f'  <duplication lines="8" tokens="75">\n'
                f'    <file line="10" endline="18" path="{sample_java}"/>\n'
                f'  </duplication>\n'
                f'</pmd-cpd>\n',
                encoding="utf-8",
            )
            (rw_dir / "rewrite.patch").write_text(
                "diff --git a/src/main/java/Foo.java b/src/main/java/Foo.java\n"
                "--- a/src/main/java/Foo.java\n"
                "+++ b/src/main/java/Foo.java\n",
                encoding="utf-8",
            )
            with patch.object(server, "REPO_ROOT", root):
                report = server.get_latest_quality_report()
        self.assertTrue(report["exists"])
        self.assertTrue(report["ok"])
        self.assertEqual(report["pmd"]["main"]["violations_count"], 1)
        self.assertEqual(report["pmd"]["main"]["by_rule"], {"CognitiveComplexity": 1})
        self.assertEqual(report["pmd"]["main"]["top_violations"][0]["file"], "src/main/java/Foo.java")
        self.assertEqual(report["pmd"]["test"]["violations_count"], 0)
        self.assertTrue(report["pmd"]["test"]["ok"])
        self.assertEqual(report["cpd"]["check"]["duplications_count"], 1)
        self.assertEqual(report["cpd"]["check"]["top_duplications"][0]["tokens"], 75)
        self.assertEqual(report["rewrite"]["files"], ["src/main/java/Foo.java"])

    async def test_run_clean_slop_check_and_preflight_include_lint_flag(self) -> None:
        recorded_tasks: list[list[str]] = []

        async def fake_gradle(tasks, **kwargs):
            recorded_tasks.append(list(tasks))
            return {"ok": True, "exit_code": 0, "tasks": list(tasks)}

        with (
            patch.object(server, "run_gradle_task", side_effect=fake_gradle),
            patch.object(server, "get_latest_quality_report", return_value={"exists": True, "ok": True}),
            patch.object(server, "get_repo_status", new=AsyncMock(return_value={"ok": True, "dirty_files": [" M src/main/java/com/alex/mycelialmind/hive/Foo.java"]})),
            patch.object(server, "get_bridge_health", return_value={"ok": True}),
            patch.object(server, "validate_skills", new=AsyncMock(return_value={"ok": True})),
            patch.object(server, "audit_codemode_sync", return_value={"ok": True, "contract_ok": True}),
            patch.object(server, "get_mixin_overview", return_value={"ok": True}),
            patch.object(server, "audit_mod_assets", return_value={"ok": True}),
            patch.object(server, "run_deslop_check", new=AsyncMock(return_value={"ok": True, "findings_count": 0})),
        ):
            slop_res = await server.run_clean_slop_check(include_cpd_production=True, include_rewrite_dry_run=True)
            pre_no_lint = await server.run_preflight_audit(mode="changed", include_gradle=True)
            pre_with_lint = await server.run_preflight_audit(mode="changed", include_gradle=True, include_lint=True)

        self.assertTrue(slop_res["ok"])
        self.assertEqual(
            slop_res["tasks"],
            ["spotlessCheck", "pmdTest", "pmdMain", "cpdCheck", "cpdProductionCheck", "rewriteDryRun"],
        )
        self.assertNotIn("spotlessCheck", recorded_tasks[1])
        self.assertNotIn("pmdTest", recorded_tasks[1])
        self.assertIn("spotlessCheck", recorded_tasks[2])
        self.assertIn("pmdTest", recorded_tasks[2])
        self.assertTrue(pre_no_lint["ok"] and pre_with_lint["ok"])
        diag = server.diagnose_symptom("spotless", include_live_state=False)
        self.assertEqual(diag["symptom"], "code_quality")

    def test_run_perf_jmh_and_jmh_include_validation(self) -> None:
        self.assertIn("runPerfJmh", server._ALLOWED_GRADLE_TASKS)
        cmd = gradle_support._build_gradle_task_command(
            ["runPerfJmh"],
            max_workers=2,
            no_daemon=False,
            use_offline=False,
            jmh_include="bitSet|pooling",
        )
        self.assertIn("-PjmhInclude=bitSet|pooling", cmd)
        with self.assertRaises(ValueError):
            gradle_support._build_gradle_task_command(
                ["runPerfJmh"],
                max_workers=2,
                no_daemon=False,
                use_offline=False,
                jmh_include="foo;rm -rf /",
            )
        with self.assertRaisesRegex(ValueError, "Invalid jmh_include"):
            asyncio.run(server.run_gradle_task(tasks=["runPerfJmh"], jmh_include="foo;bar"))

    def test_registered_content_covers_all_24_mod_registries_without_tagkey_false_positives(self) -> None:
        regs = server.get_registered_content()
        for key, minimum in (
            ("ModEffects", 4),
            ("ModAttributes", 2),
            ("ModDamageTypes", 5),
            ("ModDataMaps", 4),
            ("ModEnchantments", 3),
            ("ModStats", 5),
            ("ModAdvancements", 10),
        ):
            self.assertGreaterEqual(len(regs.get(key, [])), minimum, f"{key}: {regs.get(key)}")
        self.assertNotIn("hive_protected_blocks", regs.get("ModBlocks", []))
        self.assertNotIn("mycelial_mobs", regs.get("ModEntities", []))

    def test_hive_ai_overview_snapshot_and_routing_cover_perf_primitives_and_jmh(self) -> None:
        ai_ov = server.get_hive_ai_overview()
        self.assertTrue(ai_ov["ok"])
        self.assertGreaterEqual(ai_ov["perf_primitives_count"], 9)
        self.assertIn("BitMaskedList", ai_ov["perf_primitives"])
        snap1_res = server.capture_audit_snapshot("b1")
        snap2_res = server.capture_audit_snapshot("b2")
        self.assertTrue(snap1_res["ok"] and snap2_res["ok"])
        snap1 = snap1_res["snapshot"]
        self.assertGreaterEqual(snap1["perf_primitives_count"], 9)
        self.assertGreaterEqual(snap1["jmh_benchmarks_count"], 20)
        server._AUDIT_SNAPSHOTS["b2"]["perf_primitives_count"] += 2
        server._AUDIT_SNAPSHOTS["b2"]["jmh_benchmarks_count"] += 1
        diff = server.diff_audit_snapshots("b1", "b2")
        self.assertTrue(diff["ok"] and diff["changed"])
        self.assertEqual(diff["deltas"]["perf_primitives_count"]["delta"], 2)
        self.assertEqual(diff["deltas"]["jmh_benchmarks_count"]["delta"], 1)
        import tools.meta as meta_tools

        j_perf, gt_perf = meta_tools._infer_java_test_filters(
            ["src/main/java/com/alex/mycelialmind/util/perf/BitMaskedList.java"]
        )
        self.assertEqual(j_perf, "PerfPrimitivesUnitTest")
        self.assertEqual(gt_perf, "")
        j_exp, gt_exp = meta_tools._infer_java_test_filters(
            ["src/main/java/com/alex/mycelialmind/expedition/PostMatriarchExpeditionService.java"]
        )
        self.assertEqual(j_exp, "PostMatriarchExpeditionRulesTest")
        self.assertIn("expedition_epigenetic_endgame", gt_exp)
        j_camp, gt_camp = meta_tools._infer_java_test_filters(
            ["src/main/java/com/alex/mycelialmind/hive/campaign/HiveCampaignDirector.java"]
        )
        self.assertEqual(j_camp, "Hive*")
        self.assertIn("campaign_matriarch", gt_camp)

    def test_parse_mind_status_and_ai_perf_outputs_and_live_mind_tool(self) -> None:
        import tools.live_sessions as live_sessions_mod

        mind_raw = (
            "MIND: DEEP(bw=0.85, nodes=12, links=18, clusters=3, relays=2) | "
            "next=SIEGE conf=0.74 (raw=0.80) active=true hits=5 shocks=1 | op=ENCIRCLE (ok=3/fail=1)"
        )
        perf_raw = (
            "AI PERF: dim=minecraft:overworld | pressure=ELEVATED | steps=42 skips=2 cpu=312.5us | "
            "htnBudget=18/24(denied=1) cacheHit=87.5%"
        )
        mind_parsed = server._parse_mind_status_output(mind_raw)
        self.assertEqual(mind_parsed["cognitive_tier"], "DEEP")
        self.assertAlmostEqual(mind_parsed["bandwidth"], 0.85)
        self.assertEqual(mind_parsed["nodes"], 12)
        self.assertEqual(mind_parsed["links"], 18)
        self.assertEqual(mind_parsed["clusters"], 3)
        self.assertEqual(mind_parsed["relays"], 2)
        self.assertEqual(mind_parsed["predicted_next"], "SIEGE")
        self.assertAlmostEqual(mind_parsed["confidence"], 0.74)
        self.assertAlmostEqual(mind_parsed["raw_confidence"], 0.80)
        self.assertTrue(mind_parsed["prediction_active"])
        self.assertFalse(mind_parsed["poisoned"])
        self.assertEqual(mind_parsed["prediction_hits"], 5)
        self.assertEqual(mind_parsed["cognitive_shocks"], 1)
        self.assertEqual(mind_parsed["campaign_op"], "ENCIRCLE")
        self.assertEqual(mind_parsed["campaign_ok"], 3)
        self.assertEqual(mind_parsed["campaign_fail"], 1)
        perf_parsed = server._parse_ai_perf_output(perf_raw)
        self.assertEqual(perf_parsed["dimension"], "minecraft:overworld")
        self.assertEqual(perf_parsed["pressure"], "ELEVATED")
        self.assertEqual(perf_parsed["steps"], 42)
        self.assertEqual(perf_parsed["skips"], 2)
        self.assertAlmostEqual(perf_parsed["cpu_us"], 312.5)
        self.assertEqual(perf_parsed["htn_granted"], 18)
        self.assertEqual(perf_parsed["htn_total"], 24)
        self.assertEqual(perf_parsed["htn_denied"], 1)
        self.assertAlmostEqual(perf_parsed["htn_cache_hit_pct"], 87.5)

        async def fake_rcon(cmd: str, **kwargs: object) -> dict[str, object]:
            if cmd == "mycelial mind status":
                return {"ok": True, "response": mind_raw}
            if cmd == "mycelial ai perf":
                return {"ok": True, "response": perf_raw}
            raise AssertionError(f"Unexpected command: {cmd}")

        with patch.object(server, "rcon_command", side_effect=fake_rcon):
            res = asyncio.run(server.get_live_mind_status(port=25575, password="secret"))
        self.assertTrue(res["ok"])
        self.assertEqual(res["mind"]["cognitive_tier"], "DEEP")
        self.assertEqual(res["ai_perf"]["htn_granted"], 18)
        self.assertIn("hive_cognitive_and_htn", live_sessions_mod._LIVE_SCENARIO_PRESETS)

    def test_memory_tail_summary_search_and_resource(self) -> None:
        tail = server.get_memory_tail(lines=40, include_summary=True)
        self.assertTrue(tail["exists"])
        self.assertGreater(tail["size_bytes"], 0)
        self.assertGreaterEqual(tail["entry_count"], 20)
        self.assertIsInstance(tail["needs_compaction"], bool)
        self.assertIn("1. Estado Vigente del Proyecto (Snapshot 2026-12-26)", tail["sections"])
        self.assertIn("Estado Vigente", tail.get("summary", ""))

        res_q = server.search_memory(query="HiveMind", limit=5)
        self.assertTrue(res_q["ok"])
        self.assertGreaterEqual(res_q["returned"], 1)

        res_type = server.search_memory(entry_type="CORRECCIÓN", limit=5)
        self.assertTrue(res_type["ok"])
        self.assertGreaterEqual(res_type["returned"], 1)

        res_sec = server.search_memory(section="Decisiones")
        self.assertTrue(res_sec["ok"])
        self.assertGreaterEqual(res_sec["returned"], 1)

        bad_re = server.search_memory(query="[invalid")
        self.assertFalse(bad_re["ok"])
        self.assertIn("Invalid regex", bad_re["error"])

        summary_md = server.resource_memory_summary()
        self.assertIn("Estado Vigente", summary_md)
        tail_md = server.resource_memory_tail()
        self.assertIn("bytes", tail_md)

    async def test_run_deslop_check_advisory_and_strict_plus_hook_non_blocking(self) -> None:
        from scripts import deslop_check, git_hook_runner

        sample_report = {
            "ok": True,
            "strict": False,
            "base_ref": "origin/main",
            "staged_only": False,
            "files_scanned": 1,
            "findings_count": 1,
            "counts_by_rule": {"redundant_comment_tell": 1},
            "findings": [
                {
                    "file": "scripts/sample.py",
                    "line": 2,
                    "rule": "redundant_comment_tell",
                    "severity": "warn",
                    "message": "Remove redundant narration.",
                    "snippet": "# Step 1: init",
                }
            ],
            "advisory_warnings": ["scripts/sample.py:2 [redundant_comment_tell] Remove redundant narration."],
        }
        with patch.object(deslop_check, "analyze_diff", return_value=sample_report) as analyze_mock:
            res = await server.run_deslop_check(
                base_ref="origin/main",
                strict=False,
                include_diff=True,
                max_diff_lines=120,
            )
        self.assertTrue(res["ok"])
        self.assertEqual(res["findings_count"], 1)
        analyze_mock.assert_called_once()
        self.assertTrue(analyze_mock.call_args.kwargs["include_diff"])
        self.assertEqual(analyze_mock.call_args.kwargs["max_diff_lines"], 120)

        bad_wt = await server.run_deslop_check(worktree_path="C:/nonexistent/disallowed_wt_12345")
        self.assertFalse(bad_wt["ok"])
        self.assertIn("worktree_path", bad_wt["error"])

        with (
            patch.object(git_hook_runner, "_execute_step", return_value=True),
            patch.object(deslop_check, "analyze_diff", return_value=sample_report),
        ):
            rc = git_hook_runner.run_pre_commit(staged_files=["scripts/deslop_check.py"])
        self.assertEqual(rc, 0)

    async def test_run_gradle_task_custom_gradle_user_home_confinement_and_tls_retry(self) -> None:
        with tempfile.TemporaryDirectory(dir=server.REPO_ROOT) as tmp_dir:
            outside = Path(tmp_dir).resolve()
            diag_root = server.REPO_ROOT / "artifacts" / "diagnostics"
            diag_root.mkdir(parents=True, exist_ok=True)
            custom_home = diag_root / "_unit_custom_gradle_home"
            custom_home.mkdir(exist_ok=True)
            try:
                bad_ext = await server.run_gradle_task(
                    tasks=["classes"],
                    gradle_home="local",
                    gradle_user_home=str(outside),
                )
                self.assertFalse(bad_ext["ok"])
                self.assertEqual(bad_ext["stage"], "validation")

                bad_mode = await server.run_gradle_task(
                    tasks=["classes"],
                    gradle_home="auto",
                    gradle_user_home=str(custom_home),
                )
                self.assertFalse(bad_mode["ok"])
                self.assertEqual(bad_mode["stage"], "validation")

                seen_envs: list[dict[str, str]] = []

                async def fake_subproc(cmd: list[str], env: dict[str, str] | None = None, **kwargs: object) -> dict[str, object]:
                    seen_envs.append(dict(env or {}))
                    if len(seen_envs) == 1:
                        return {
                            "ok": False,
                            "exit_code": 1,
                            "stdout_tail": "",
                            "stderr_tail": "java.security.KeyStoreException: WINDOWS-ROOT not found",
                        }
                    return {"ok": True, "exit_code": 0, "stdout_tail": "BUILD SUCCESSFUL", "stderr_tail": ""}

                with patch.object(server, "_run_subprocess_async", side_effect=fake_subproc):
                    ok_res = await server.run_gradle_task(
                        tasks=["classes"],
                        gradle_home="local",
                        gradle_user_home=str(custom_home),
                    )
                self.assertTrue(ok_res["ok"], ok_res)
                self.assertTrue(ok_res["gradle_tls_fallback"])
                self.assertEqual(ok_res["gradle_user_home"], str(custom_home.resolve()))
                self.assertEqual(len(seen_envs), 2)
                self.assertEqual(seen_envs[0].get("GRADLE_USER_HOME"), str(custom_home.resolve()))
                self.assertEqual(seen_envs[1].get("GRADLE_USER_HOME"), str(custom_home.resolve()))

                self.assertTrue(
                    server._is_gradle_offline_cache_miss(
                        {
                            "ok": False,
                            "stderr_tail": (
                                "Plugin [id: 'com.diffplug.spotless', version: '8.12.0'] "
                                "was not found in any of the following sources:\n"
                                "- Plugin Repositories (could not resolve plugin artifact)"
                            ),
                        }
                    )
                )
            finally:
                try:
                    custom_home.rmdir()
                except OSError:
                    pass

    def test_preflight_routing_covers_blockbench_outbreak_and_jade_top(self) -> None:
        import tools.meta as meta_tools

        j_bb, gt_bb = meta_tools._infer_java_test_filters(
            ["src/main/resources/assets/mycelialmind/models/block/sovereign_nexus.json"]
        )
        self.assertEqual(j_bb, "Blockbench3dBlockModelsTest")
        self.assertEqual(gt_bb, "blockbench_3d_shapes")

        j_ob, gt_ob = meta_tools._infer_java_test_filters(
            ["src/main/java/com/alex/mycelialmind/event/MycelialOutbreakEvent.java"]
        )
        self.assertEqual(j_ob, "OutbreakNeoForgeApiTest")
        self.assertEqual(gt_ob, "worldgen")

        j_jade, gt_jade = meta_tools._infer_java_test_filters(
            ["src/main/java/com/alex/mycelialmind/compat/jade/MycelialJadePlugin.java"]
        )
        self.assertEqual(j_jade, "ModCompatTest")
        self.assertEqual(gt_jade, "")

    async def test_epigenetics_assimilation_tool_presets_blockbench_audit_and_symptoms(self) -> None:
        import tools.live_sessions as live_sessions_mod

        epi_raw = "[Mycelial Epigenetics] chunk=(3,-2) state=CAUTERIZED_SCAR spore=12.5 trauma=88.0 spread=0.45x turret=1.35x"
        assim_raw = "[Mycelial Assimilation] chunk=(3,-2) archetype=village detected=village stage=INFESTED progress=64.2% cauterized=false comparator=9 threatMult=1.40x"
        epi = server._parse_epigenetics_status_output(epi_raw)
        self.assertEqual((epi["chunk_x"], epi["chunk_z"]), (3, -2))
        self.assertEqual(epi["state"], "CAUTERIZED_SCAR")
        self.assertAlmostEqual(epi["spore_saturation"], 12.5)
        self.assertAlmostEqual(epi["purification_trauma"], 88.0)
        self.assertAlmostEqual(epi["spread_multiplier"], 0.45)
        self.assertAlmostEqual(epi["turret_cadence_multiplier"], 1.35)

        assim = server._parse_assimilation_status_output(assim_raw)
        self.assertEqual(assim["archetype"], "village")
        self.assertEqual(assim["stage"], "INFESTED")
        self.assertAlmostEqual(assim["progress_pct"], 64.2)
        self.assertFalse(assim["cauterized"])
        self.assertEqual(assim["comparator"], 9)
        self.assertAlmostEqual(assim["threat_multiplier"], 1.40)

        async def fake_rcon(cmd: str, **kwargs: object) -> dict[str, object]:
            if cmd == "mycelial epigenetics status":
                return {"ok": True, "response": epi_raw}
            if cmd == "mycelial assimilation status":
                return {"ok": True, "response": assim_raw}
            raise AssertionError(f"Unexpected command: {cmd}")

        with patch.object(server, "rcon_command", side_effect=fake_rcon):
            res = await server.get_live_epigenetics_status(port=25575, password="secret")
        self.assertTrue(res["ok"])
        self.assertEqual(res["epigenetics"]["state"], "CAUTERIZED_SCAR")
        self.assertEqual(res["assimilation"]["comparator"], 9)

        self.assertIn("epigenetics_and_assimilation", live_sessions_mod._LIVE_SCENARIO_PRESETS)
        self.assertIn("expedition_and_anchors", live_sessions_mod._LIVE_SCENARIO_PRESETS)

        assets = server.audit_mod_assets()
        self.assertIn("blockbench_bbmodel_counts", assets)
        self.assertEqual(assets["missing_blockbench_exports"], [])
        self.assertGreaterEqual(assets["blockbench_bbmodel_counts"]["blocks"], 8)
        self.assertGreaterEqual(assets["blockbench_bbmodel_counts"]["items"], 7)

        d_epi = server.diagnose_symptom("epigenetica", include_live_state=False)
        self.assertEqual(d_epi["symptom"], "epigenetics_assimilation")
        d_bb = server.diagnose_symptom("bbmodel", include_live_state=False)
        self.assertEqual(d_bb["symptom"], "blockbench_outbreak")


if __name__ == "__main__":
    unittest.main()
