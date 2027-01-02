"""Unit tests for bidirectional Skills <-> CodeMode integration."""

from __future__ import annotations

import sys
import unittest
from pathlib import Path
from unittest.mock import AsyncMock, patch

REPO_ROOT = Path(__file__).resolve().parents[2]
MCP_DIR = Path(__file__).resolve().parent
for p in (REPO_ROOT, MCP_DIR):
    if str(p) not in sys.path:
        sys.path.insert(0, str(p))

import server  # noqa: E402
from scripts import validate_agent_skills  # noqa: E402


class SkillsCodeModeIntegrationTests(unittest.IsolatedAsyncioTestCase):
    def test_list_skills_includes_descriptions_and_codemode_tools(self) -> None:
        res = server.list_skills()
        self.assertGreaterEqual(res["count"], 15)
        by_name = {item["name"]: item for item in res["skills"]}
        for name in (
            "neoforge-modding",
            "minecraft-world-generation",
            "minecraft-testing",
            "minecraft-commands-scripting",
            "minecraft-imagegen",
        ):
            self.assertIn(name, by_name)
            self.assertTrue(by_name[name]["description"])
            self.assertTrue(by_name[name]["codemode_tools"])

    def test_route_skills_combines_prompt_and_paths(self) -> None:
        res = server.route_skills(
            prompt="Añadir estructura Jigsaw en deep_mycelium",
            paths=["src/main/java/com/alex/mycelialmind/world/MycelialSinkholeFeature.java"],
        )
        self.assertTrue(res["ok"])
        self.assertGreaterEqual(res["count"], 1)
        top = res["skills"][0]
        self.assertEqual(top["name"], "minecraft-world-generation")
        self.assertIn("run_worldgen_dod", top["codemode_tools"])
        self.assertIn("references/worldgen-blueprints.md", top["references"])

    async def test_all_five_dod_tools_support_dry_run_and_fast_execution(self) -> None:
        dry_modding = await server.run_modding_dod(dry_run=True, include_gradle=True)
        self.assertTrue(dry_modding["ok"])
        self.assertEqual(dry_modding["planned_steps"], ["mixins", "assets", "deslop", "gradle"])

        dry_worldgen = await server.run_worldgen_dod(dry_run=True, include_visual_smoke=True)
        self.assertTrue(dry_worldgen["ok"])
        self.assertEqual(
            dry_worldgen["planned_steps"],
            ["structure_studio", "assets", "worldgen_audit", "structure_visual_smoke"],
        )

        dry_testing = await server.run_testing_dod(dry_run=True, include_gametests=True)
        self.assertTrue(dry_testing["ok"])
        self.assertEqual(
            dry_testing["planned_steps"],
            ["unit_tests_index", "gametests_index", "junit_report", "deslop", "gametests"],
        )

        dry_commands = await server.run_commands_dod(dry_run=True, verify_suite="all")
        self.assertTrue(dry_commands["ok"])
        self.assertEqual(dry_commands["planned_steps"], ["skills", "deslop", "rcon_verify"])

        dry_imagegen = await server.run_imagegen_dod(dry_run=True)
        self.assertTrue(dry_imagegen["ok"])
        self.assertEqual(dry_imagegen["planned_steps"], ["assets", "logo_check"])

        with (
            patch.object(server, "audit_mod_assets", return_value={"ok": True}),
            patch.object(server, "get_mixin_overview", return_value={"ok": True}),
            patch.object(server, "run_deslop_check", new=AsyncMock(return_value={"ok": True})),
            patch.object(server, "run_structure_studio", new=AsyncMock(return_value={"ok": True})),
            patch.object(server, "get_latest_worldgen_audit", return_value={"ok": True}),
            patch.object(server, "list_unit_tests", return_value={"ok": True, "count": 305}),
            patch.object(server, "list_gametests", return_value={"ok": True, "count": 232}),
            patch.object(server, "get_latest_junit_report", return_value={"ok": True}),
            patch.object(server, "validate_skills", new=AsyncMock(return_value={"ok": True})),
        ):
            for coro in (
                server.run_modding_dod(),
                server.run_worldgen_dod(),
                server.run_testing_dod(),
                server.run_commands_dod(),
                server.run_imagegen_dod(),
            ):
                out = await coro
                self.assertTrue(out["ok"], msg=f"Failed DoD output: {out}")

    async def test_preflight_audit_changed_includes_recommended_skills(self) -> None:
        with (
            patch.object(
                server,
                "get_repo_status",
                new=AsyncMock(return_value={"dirty_files": [" M src/main/java/com/alex/mycelialmind/world/X.java"]}),
            ),
            patch.object(server, "get_bridge_health", return_value={"ok": True}),
            patch.object(server, "validate_skills", new=AsyncMock(return_value={"ok": True})),
            patch.object(server, "audit_codemode_sync", return_value={"ok": True}),
            patch.object(server, "run_deslop_check", new=AsyncMock(return_value={"ok": True})),
        ):
            out = await server.run_preflight_audit(mode="changed")
            self.assertTrue(out["ok"])
            self.assertIn("minecraft-world-generation", out["recommended_skills"])

    def test_validate_agent_skills_passes_with_hooks_and_router_checks(self) -> None:
        self.assertEqual(validate_agent_skills.validate_all(), 0)

    async def test_run_skill_dod_supports_all_skills_in_dry_run(self) -> None:
        skills_list = [s["name"] for s in server.list_skills()["skills"]]
        self.assertEqual(len(skills_list), 24)
        for name in skills_list:
            with self.subTest(skill=name):
                res = await server.run_skill_dod(skill_name=name, dry_run=True)
                self.assertTrue(res["ok"], msg=f"run_skill_dod dry_run failed for {name}: {res}")
                self.assertTrue(res["dry_run"])
                self.assertTrue(res["planned_steps"])

        unknown = await server.run_skill_dod(skill_name="nonexistent-skill", dry_run=True)
        self.assertFalse(unknown["ok"])
        self.assertIn("available_skills", unknown)

    async def test_run_skill_dod_neoforge_gametest_passes_gametest_filter(self) -> None:
        with (
            patch.object(server, "list_gametests", return_value={"ok": True, "count": 1}),
            patch.object(server, "run_gradle_task", new=AsyncMock(return_value={"ok": True})) as mock_gradle,
        ):
            res = await server.run_skill_dod(
                skill_name="neoforge-gametest",
                dry_run=False,
                include_gametests=True,
                test_filter="blockbench_3d_shapes",
            )
        self.assertTrue(res["ok"], res)
        mock_gradle.assert_awaited_once_with(
            tasks=["runGameTestServer"],
            isolated_gametests=True,
            gametest_filter="blockbench_3d_shapes",
        )

    def test_get_skill_guide_includes_codemode_tools_and_dod_example(self) -> None:
        guide = server.get_skill_guide("mycelial-ai-hive")
        self.assertTrue(guide["ok"])
        self.assertEqual(guide["resource_uri"], "mycelial://skills/mycelial-ai-hive")
        self.assertTrue(guide["dod_supported"])
        self.assertEqual(guide["dod_tool"], "run_skill_dod")
        self.assertIsNone(guide["legacy_dod_tool"])
        self.assertIsInstance(guide["reference_docs"], list)
        self.assertTrue(guide["codemode_tools"])
        self.assertIn("get_live_mind_status", guide["codemode_tools"])
        self.assertIn("get_live_epigenetics_status", guide["codemode_tools"])
        self.assertIn("run_skill_dod", guide["dod_example"])

        modding = server.get_skill_guide("neoforge-modding")
        self.assertEqual(modding["legacy_dod_tool"], "run_modding_dod")

    def test_all_16_skills_have_additive_codemode_metadata_and_updated_tools(self) -> None:
        from scripts.agy_skill_router import LEGACY_SKILL_DOD_TOOLS

        res = server.list_skills()
        self.assertEqual(res["count"], 24)
        by_name = {item["name"]: item for item in res["skills"]}
        for name, item in by_name.items():
            self.assertEqual(item["resource_uri"], f"mycelial://skills/{name}")
            self.assertTrue(item["dod_supported"])
            self.assertEqual(item["dod_tool"], "run_skill_dod")
            self.assertEqual(item["legacy_dod_tool"], LEGACY_SKILL_DOD_TOOLS.get(name))
            self.assertEqual(item["reference_docs"], item["references"])
            self.assertTrue(item["codemode_tools"])

        bb_tools = set(by_name["blockbench-mcp"]["codemode_tools"])
        self.assertTrue(
            {
                "get_blockbench_status",
                "open_blockbench_model",
                "validate_blockbench_model",
                "export_blockbench_java_block",
                "capture_blockbench_screenshot",
            }.issubset(bb_tools)
        )
        routed = server.route_skills(prompt="Abrir modelo .bbmodel en Blockbench Desktop")
        self.assertTrue(routed["ok"])
        top = routed["skills"][0]
        self.assertEqual(top["name"], "blockbench-mcp")
        self.assertEqual(top["resource_uri"], "mycelial://skills/blockbench-mcp")
        self.assertEqual(top["dod_tool"], "run_skill_dod")
        routed_ui = server.route_skills(
            prompt="Configura antislop during con DESIGN.md",
            paths=["DESIGN.md"],
        )
        self.assertTrue(routed_ui["ok"])
        self.assertEqual(routed_ui["skills"][0]["name"], "antislop")
        self.assertEqual(routed_ui["skills"][0]["resource_uri"], "mycelial://skills/antislop")
        self.assertEqual(routed_ui["skills"][0]["dod_tool"], "run_skill_dod")

    def test_tools_skills_module_exports_match_server_and_meta_reexports(self) -> None:
        from tools import meta as tools_meta
        from tools import skills as tools_skills

        for name in tools_skills.__all__:
            self.assertIs(getattr(server, name), getattr(tools_skills, name), f"server.{name} drift")
            self.assertIs(getattr(tools_meta, name), getattr(tools_skills, name), f"tools.meta.{name} drift")

    def test_codemode_sync_verifies_tool_modules_and_readme_skill_count(self) -> None:
        import codemode_sync

        facts = codemode_sync.collect_codemode_facts(REPO_ROOT)
        self.assertIn("skills", facts["tool_modules"])
        self.assertIn("blockbench", facts["tool_modules"])
        report = codemode_sync.audit_codemode_sync(REPO_ROOT, strict_tests=False)
        self.assertTrue(report["contract_ok"], report["contract_errors"])


if __name__ == "__main__":
    unittest.main()
