"""Unit tests for Antigravity PreInvocation skill router and hooks.json contract."""

from __future__ import annotations

import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest import mock

REPO_ROOT = Path(__file__).resolve().parents[2]
SCRIPTS_DIR = REPO_ROOT / "scripts"
if str(SCRIPTS_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPTS_DIR))

import agy_skill_router as router  # noqa: E402


class AgySkillRouterTests(unittest.TestCase):
    def test_hooks_json_is_valid_and_targets_existing_script(self) -> None:
        hooks_path = REPO_ROOT / ".agents" / "hooks.json"
        self.assertTrue(hooks_path.is_file())
        data = json.loads(hooks_path.read_text(encoding="utf-8"))
        entry = data["mycelial-skill-router"]
        self.assertTrue(entry["enabled"])
        cmd = entry["PreInvocation"][0]["command"]
        self.assertIn("agy_skill_router.py", cmd)
        script_rel = cmd.split()[-1]
        self.assertTrue((hooks_path.parent / script_rel).resolve().is_file())

    def test_all_rules_define_codemode_tools(self) -> None:
        for rule in router.SKILL_RULES:
            with self.subTest(skill=rule.name):
                self.assertTrue(rule.codemode_tools)

    def test_skips_followup_invocations_and_empty_prompts(self) -> None:
        self.assertEqual(router.route_hook_payload({"invocationNum": 1, "lastUserInput": "neoforge block"}), {})
        self.assertEqual(router.route_hook_payload({"invocationNum": 0, "lastUserInput": "hola"}), {})

    def test_routes_five_new_skills_accurately(self) -> None:
        cases = [
            ("Implementar nuevo bloque con DeferredRegister y ModNetworking en NeoForge 1.21.1", "neoforge-modding"),
            ("Añadir prueba JUnit headless y regla ArchUnit en MycelialArchitectureTest", "minecraft-testing"),
            ("Generar banner de lanzamiento para Modrinth y nuevo mycelialmind_logo.png", "minecraft-imagegen"),
            ("Crear nuevo bioma en deep_mycelium con MycelialDatapackProvider y estructura .nbt", "minecraft-world-generation"),
            ("Agregar subcomando /mycelial verify nuevo en MycelialCommands con PermissionAPI", "minecraft-commands-scripting"),
            ("Crear modelo .bbmodel en Blockbench MCP con blockbench-headless", "blockbench-mcp"),
        ]
        for prompt, expected in cases:
            with self.subTest(expected=expected):
                selected = router.score_skills(prompt)
                self.assertIn(expected, selected)

    def test_routes_by_repository_paths(self) -> None:
        routed = router.route_skills_for_context(
            paths=[
                "src/main/java/com/alex/mycelialmind/world/MycelialSinkholeFeature.java",
                "src/main/java/com/alex/mycelialmind/command/MycelialCommands.java",
            ],
            max_skills=5,
        )
        names = [item["name"] for item in routed]
        self.assertIn("minecraft-world-generation", names)
        self.assertIn("minecraft-commands-scripting", names)
        for item in routed:
            self.assertIn("paths", item["matched_by"])
            self.assertTrue(item["codemode_tools"])

    def test_anti_overlap_excludes_wrong_skill(self) -> None:
        tex = router.score_skills("Actualizar texturas in-game con LabPBR y Oklab en texture_studio")
        self.assertIn("mycelial-texture-studio", tex)
        self.assertNotIn("minecraft-imagegen", tex)

        gt = router.score_skills("Correr @GameTest con runGameTestServer en batch aislado")
        self.assertIn("neoforge-gametest", gt)
        self.assertNotIn("minecraft-testing", gt)

    def test_caps_at_three_skills_and_deduplicates_per_conversation(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            payload = {
                "conversationId": "conv-123",
                "artifactDirectoryPath": tmp,
                "invocationNum": 0,
                "lastUserInput": (
                    "Nuevo bioma en worldgen, nuevo bloque NeoForge, comandos /mycelial y pruebas JUnit y @GameTest"
                ),
            }
            first = router.route_hook_payload(payload)
            self.assertEqual(set(first.keys()), {"injectSteps", "terminationBehavior"})
            self.assertEqual(first["terminationBehavior"], "")
            msg = first["injectSteps"][0]["systemMessage"]["systemMessage"]
            self.assertEqual(msg.count(".agents/skills/"), 3)
            self.assertIn("CodeMode:", msg)

            # Second turn with same prompt should be deduplicated in scratch/
            second = router.route_hook_payload(payload)
            self.assertEqual(second, {})

    def test_subprocess_cli_from_agents_dir_matches_contract(self) -> None:
        payload = json.dumps({
            "conversationId": "cli-test",
            "invocationNum": 0,
            "lastUserInput": "Necesito depurar HiveBrain y SensoryCortex en la Mente Colmena",
        })
        proc = subprocess.run(
            [sys.executable, "../scripts/agy_skill_router.py"],
            cwd=str(REPO_ROOT / ".agents"),
            input=payload,
            text=True,
            capture_output=True,
            check=True,
            timeout=5,
        )
        out = json.loads(proc.stdout)
        self.assertIn("injectSteps", out)
        msg = out["injectSteps"][0]["systemMessage"]["systemMessage"]
        self.assertIn("mycelial-ai-hive/SKILL.md", msg)
        self.assertIn("get_hive_ai_overview", msg)

    def test_pre_tool_use_queues_unseen_path_and_followup_pre_invocation_injects(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            pre_tool_payload = {
                "conversationId": "conv-pretool",
                "artifactDirectoryPath": tmp,
                "hookEventName": "PreToolUse",
                "toolCall": {
                    "name": "read_file",
                    "args": {
                        "Path": str(REPO_ROOT / "scripts" / "sound_studio" / "build_sounds.py"),
                    },
                },
            }
            tool_res = router.route_hook_payload(pre_tool_payload)
            self.assertEqual(tool_res, {"decision": "allow"})

            followup_payload = {
                "conversationId": "conv-pretool",
                "artifactDirectoryPath": tmp,
                "hookEventName": "PreInvocation",
                "invocationNum": 1,
                "lastUserInput": "hola",
            }
            inv_res = router.route_hook_payload(followup_payload)
            self.assertIn("injectSteps", inv_res)
            msg = inv_res["injectSteps"][0]["systemMessage"]["systemMessage"]
            self.assertIn("mycelial-sound-studio/SKILL.md", msg)

            # Next turn with no new matching paths must not re-inject
            self.assertEqual(router.route_hook_payload(followup_payload), {})

    def test_all_fifteen_skills_have_rules_and_glob_routing_files(self) -> None:
        disk_skills = {p.name for p in router.SKILLS_DIR.iterdir() if p.is_dir() and (p / "SKILL.md").is_file()}
        rule_names = {r.name for r in router.SKILL_RULES}
        self.assertEqual(disk_skills, rule_names)

        rules_dir = REPO_ROOT / ".agents" / "rules"
        routing_text = "\n".join(p.read_text(encoding="utf-8") for p in rules_dir.glob("*-routing.md"))
        for skill in sorted(disk_skills):
            with self.subTest(skill=skill):
                self.assertIn(f".agents/skills/{skill}/SKILL.md", routing_text)

    def test_direct_read_of_skill_md_or_reference_suppresses_injection(self) -> None:
        targets = [
            (".agents/skills/neoforge-gametest/SKILL.md", "neoforge-gametest", "Arregla un @GameTest en runGameTestServer"),
            (
                ".agents/skills/mycelial-sound-studio/references/sound-catalog.md",
                "mycelial-sound-studio",
                "Audita build_sounds.py y los efectos .ogg mono 44100 Hz",
            ),
        ]
        for rel_doc, expected_skill, prompt in targets:
            with self.subTest(doc=rel_doc), tempfile.TemporaryDirectory() as tmp:
                tmp_path = Path(tmp)
                metrics_file = tmp_path / "metrics.jsonl"
                artifact_dir = tmp_path / "artifact"
                with mock.patch.dict(os.environ, {"AGY_SKILL_METRICS_PATH": str(metrics_file)}):
                    pre_result = router.route_hook_payload({
                        "hookEventName": "PreToolUse",
                        "conversationId": f"conv-{expected_skill}",
                        "artifactDirectoryPath": str(artifact_dir),
                        "toolCall": {
                            "name": "read_file",
                            "args": {"Path": str(REPO_ROOT / rel_doc)},
                        },
                    })
                    self.assertEqual(pre_result, {"decision": "allow"})

                    inv_result = router.route_hook_payload({
                        "hookEventName": "PreInvocation",
                        "conversationId": f"conv-{expected_skill}",
                        "artifactDirectoryPath": str(artifact_dir),
                        "invocationNum": 0,
                        "lastUserInput": prompt,
                    })
                    injected_text = json.dumps(inv_result, ensure_ascii=False)
                    self.assertNotIn(f"{expected_skill}/SKILL.md", injected_text)

                lines = [json.loads(line) for line in metrics_file.read_text(encoding="utf-8").splitlines()]
                self.assertTrue(any(e["event"] == "direct_read" and e["skill"] == expected_skill for e in lines))

    def test_injected_metric_written_and_unwritable_path_fails_silently(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            metrics_file = tmp_path / "metrics.jsonl"
            artifact_dir = tmp_path / "artifact"
            with mock.patch.dict(os.environ, {"AGY_SKILL_METRICS_PATH": str(metrics_file)}):
                inv_result = router.route_hook_payload({
                    "hookEventName": "PreInvocation",
                    "conversationId": "conv-metric",
                    "artifactDirectoryPath": str(artifact_dir),
                    "invocationNum": 0,
                    "lastUserInput": "Depura un @GameTest en runGameTestServer",
                })
                self.assertIn("injectSteps", inv_result)

            lines = [json.loads(line) for line in metrics_file.read_text(encoding="utf-8").splitlines()]
            self.assertTrue(any(e["event"] == "injected" and e["skill"] == "neoforge-gametest" for e in lines))

            with mock.patch.dict(os.environ, {"AGY_SKILL_METRICS_PATH": str(tmp_path)}):
                router._record_skill_metric("injected", "neoforge-gametest", "prompt")

    def test_summarize_skill_metrics_and_stats_cli_json(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            metrics_file = Path(tmp) / "skill_router_metrics.jsonl"
            metrics_file.write_text(
                "\n".join([
                    json.dumps({"ts": "2027-01-02T00:00:00+00:00", "event": "injected", "skill": "neoforge-gametest", "source": "prompt"}),
                    json.dumps({"ts": "2027-01-02T00:01:00+00:00", "event": "direct_read", "skill": "neoforge-gametest", "source": "read_file"}),
                    json.dumps({"ts": "2027-01-02T00:02:00+00:00", "event": "injected", "skill": "deslop", "source": "prompt"}),
                    "{not valid json",
                    json.dumps({"event": "unknown", "skill": "deslop"}),
                ])
                + "\n",
                encoding="utf-8",
            )
            summary = router.summarize_skill_metrics(metrics_path=metrics_file)
            self.assertEqual(summary["total_events"], 3)
            self.assertEqual(summary["invalid_lines"], 2)
            self.assertEqual(summary["skills"][0], {
                "skill": "neoforge-gametest",
                "injected": 1,
                "direct_read": 1,
                "total": 2,
            })
            self.assertIn("mycelial-sound-studio", summary["unused_skills"])

            env = dict(os.environ, AGY_SKILL_METRICS_PATH=str(metrics_file))
            proc = subprocess.run(
                [sys.executable, str(SCRIPTS_DIR / "agy_skill_router.py"), "--stats", "--json"],
                cwd=str(REPO_ROOT),
                env=env,
                text=True,
                capture_output=True,
                check=True,
                timeout=5,
            )
            cli_out = json.loads(proc.stdout)
            self.assertEqual(cli_out["total_events"], 3)
            self.assertEqual(cli_out["skills"][0]["skill"], "neoforge-gametest")

    def test_golden_bilingual_prompt_routing_suite(self) -> None:
        cases = [
            ("Fix flaky @GameTest in runGameTestServer using MycelialGameTestRegistry", "neoforge-gametest"),
            ("Ajusta la fisica XPBD en HyphalVerletRope y HyphalVeinEntity", "mycelial-hyphal-physics"),
            ("Regenerate mono 44100 Hz .ogg sound effects and sounds.json in sound_studio", "mycelial-sound-studio"),
            ("Refine 3D EntityModel UV mapping in model_studio and uv_manifest.json", "mycelial-model-studio"),
            ("Update LabPBR _n/_s maps and Oklab ramps in texture_studio", "mycelial-texture-studio"),
            ("Investigate server TPS lag with spark, Observable, and collect_diagnostic_bundle", "mycelial-diagnostics"),
            ("Update FastMCP CodeMode tool schema in scripts/mcp/server.py", "mycelial-codemode"),
            ("Design new deep_mycelium biome feature with MycelialDatapackProvider", "minecraft-world-generation"),
            ("Add a new NeoForge 1.21.1 block with DeferredRegister and DataComponents", "neoforge-modding"),
            ("Run pre-commit deslop check with run_deslop_check against main", "deslop"),
        ]
        for prompt, expected in cases:
            with self.subTest(expected=expected, prompt=prompt):
                selected = router.score_skills(prompt)
                self.assertIn(expected, selected, f"Expected {expected} in {selected} for: {prompt}")


if __name__ == "__main__":
    unittest.main()
