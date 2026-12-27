"""Antigravity PreInvocation hook and shared router for workspace skills."""

from __future__ import annotations

from dataclasses import dataclass
import json
import os
from pathlib import Path
import re
import sys
from typing import Any

REPO_ROOT = Path(__file__).resolve().parent.parent
SKILLS_DIR = REPO_ROOT / ".agents" / "skills"
MIN_SCORE = 2
MAX_SKILLS = 3


@dataclass(frozen=True)
class SkillRule:
    """Weighted regex patterns, repo path prefixes, and CodeMode tools for a skill."""

    name: str
    strong_patterns: tuple[re.Pattern[str], ...]
    weak_patterns: tuple[re.Pattern[str], ...]
    anti_patterns: tuple[re.Pattern[str], ...] = ()
    priority: int = 0
    codemode_tools: tuple[str, ...] = ()
    path_prefixes: tuple[str, ...] = ()


def _compile(patterns: tuple[str, ...]) -> tuple[re.Pattern[str], ...]:
    return tuple(re.compile(p, re.IGNORECASE) for p in patterns)


SKILL_RULES: tuple[SkillRule, ...] = (
    SkillRule(
        name="neoforge-modding",
        strong_patterns=_compile((
            r"\bneoforge\b",
            r"\bdeferredregister\b",
            r"\bmodnetworking\b",
            r"\bcustompacketpayload\b",
            r"\bstreamcodec\b",
            r"\bmixinextras?\b",
            r"\bmoddatagenerators\b",
            r"\brundata\b",
            r"\bdatamap(s|provider)?\b",
            r"\bdatacomponent(s|type)?\b",
            r"\bgloballootmodifier\b",
            r"\bregistry/mod\w*",
            r"\b(nuevo|nueva|add|create|implement)\s+(bloque|block|item|ítem|entidad|entity|reliquia|armadura|efecto|encantamiento|receta|payload|compat)\b",
        )),
        weak_patterns=_compile((
            r"\b(bloque|block|item|ítem|entidad|entity|capa|capability|evento|event|mixin|datagen|compat|registro|registry)\b",
            r"\b1\.21\.1\b",
        )),
        priority=9,
        codemode_tools=("run_modding_dod", "get_registered_content", "get_mixin_overview", "run_preflight_audit"),
        path_prefixes=(
            "src/main/java/com/alex/mycelialmind/registry/",
            "src/main/java/com/alex/mycelialmind/network/",
            "src/main/java/com/alex/mycelialmind/block/",
            "src/main/java/com/alex/mycelialmind/item/",
            "src/main/java/com/alex/mycelialmind/entity/",
            "src/main/java/com/alex/mycelialmind/compat/",
            "src/main/java/com/alex/mycelialmind/mixin/",
            "src/main/java/com/alex/mycelialmind/datagen/ModDataGenerators.java",
            "src/main/java/com/alex/mycelialmind/datagen/MycelialRecipeProvider.java",
        ),
    ),
    SkillRule(
        name="minecraft-world-generation",
        strong_patterns=_compile((
            r"\bworldgen\b",
            r"\bdeep_mycelium\b",
            r"\bmodworldgenkeys\b",
            r"\bmycelialdatapackprovider\b",
            r"\bbiome_?modifier\b",
            r"\btemplate_?pool\b",
            r"\bstructure_?set\b",
            r"\bprocessor_?list\b",
            r"\bwfccavernlayout\b",
            r"\bbuild_structures\.py\b",
            r"\bsinkhole\b",
            r"\bsumidero(s)?\b",
            r"\bjigsaw\b",
            r"\bhomeostasis\b",
        )),
        weak_patterns=_compile((
            r"\b(bioma|biome|dimensión|dimension|estructura|structure|\.nbt|feature|outbreak|procesador|processor)\b",
        )),
        priority=10,
        codemode_tools=(
            "run_worldgen_dod",
            "run_structure_studio",
            "get_latest_worldgen_audit",
            "check_structure_visual_regression",
        ),
        path_prefixes=(
            "src/main/java/com/alex/mycelialmind/world/",
            "src/main/java/com/alex/mycelialmind/datagen/MycelialDatapackProvider.java",
            "src/main/java/com/alex/mycelialmind/datagen/MycelialBiomeBootstrap.java",
            "src/main/java/com/alex/mycelialmind/datagen/MycelialDimensionBootstrap.java",
            "src/main/java/com/alex/mycelialmind/datagen/MycelialFeatureBootstrap.java",
            "src/main/java/com/alex/mycelialmind/datagen/MycelialStructureBootstrap.java",
            "scripts/build_structures.py",
        ),
    ),
    SkillRule(
        name="minecraft-commands-scripting",
        strong_patterns=_compile((
            r"/mycelial\b",
            r"\bmycelialcommands\b",
            r"\bmycelialpermissions\b",
            r"\bpermissionapi\b",
            r"\bbrigadier\b",
            r"\bmcrcon\b",
            r"\brcon\b",
            r"/execute\b",
            r"\bmcfunction\b",
            r"\bpermissiongatherevent\b",
        )),
        weak_patterns=_compile((
            r"\b(comando|command|selector|scoreboard|datacomponents?\s*\[)\b",
        )),
        priority=10,
        codemode_tools=("run_commands_dod", "rcon_command", "run_rcon_verify_suite", "start_live_session"),
        path_prefixes=(
            "src/main/java/com/alex/mycelialmind/command/",
            "scripts/rcon_verify.py",
        ),
    ),
    SkillRule(
        name="minecraft-testing",
        strong_patterns=_compile((
            r"\bjunit\b",
            r"\barchunit\b",
            r"\bmycelialarchitecturetest\b",
            r"\bdatagenintegritytest\b",
            r"\bmodcompattest\b",
            r"\bmixininfrastructuretest\b",
            r"\bpitest\b",
            r"\bjmh\b",
            r"\bsrc/test/java\b",
            r"\bsrc/jmh/java\b",
            r"\b(unit\s*test|prueba(s)?\s+unitaria(s)?|headless)\b",
        )),
        weak_patterns=_compile((
            r"\b(test|tests|prueba|pruebas|asercion|assertion|cobertura|coverage)\b",
        )),
        anti_patterns=_compile((r"@gametest\b|\brungametestserver\b",)),
        priority=8,
        codemode_tools=("run_testing_dod", "list_unit_tests", "get_latest_junit_report", "list_jmh_benchmarks"),
        path_prefixes=("src/test/java/", "src/jmh/java/"),
    ),
    SkillRule(
        name="neoforge-gametest",
        strong_patterns=_compile((
            r"@gametest\b",
            r"\bgametest(s|server|registry|support)?\b",
            r"\brungametestserver\b",
            r"\bhivelifecyclesmoke\b",
            r"\bmcpilot\b",
            r"\bempty\.nbt\b",
        )),
        weak_patterns=_compile((
            r"\b(in-world|batch(es)?|smoke\s+test)\b",
        )),
        priority=10,
        codemode_tools=("list_gametests", "run_gradle_task", "get_latest_gametest_timings"),
        path_prefixes=("src/main/java/com/alex/mycelialmind/test/",),
    ),
    SkillRule(
        name="minecraft-imagegen",
        strong_patterns=_compile((
            r"\bmycelialmind_logo\.png\b",
            r"\bpack\.png\b",
            r"\b(banner|thumbnail|portada|miniatura|mockup|look-?dev|concept\s*art)\b",
            r"\b(modrinth|curseforge)\b",
            r"\bimage-?generator\b",
            r"\bnano\s+banana\b",
        )),
        weak_patterns=_compile((
            r"\b(logo|promocional|promo|ilustraci[oó]n|imagen\s+externa)\b",
        )),
        anti_patterns=_compile((
            r"\b(textura(s)?\s+in-?game|labpbr|oklab|atlas_3d|entity_skins|part[ií]cula|particle_studio|texture_studio)\b",
        )),
        priority=8,
        codemode_tools=("run_imagegen_dod", "audit_mod_assets"),
        path_prefixes=("src/main/resources/mycelialmind_logo.png", "docs/releasing.md"),
    ),
    SkillRule(
        name="mycelial-texture-studio",
        strong_patterns=_compile((
            r"\btexture_studio\b",
            r"\bbuild_textures\.py\b",
            r"\blabpbr\b",
            r"\boklab\b",
            r"\bicon_language\b",
            r"\bentity_skins\b",
            r"\batlas_3d\b",
            r"\b(_n\.png|_s\.png)\b",
        )),
        weak_patterns=_compile((
            r"\b(textura|texture|pbr|specular|normal\s+map|codex_book)\b",
        )),
        priority=9,
        codemode_tools=("run_texture_studio", "audit_mod_assets"),
        path_prefixes=("scripts/texture_studio/", "src/main/resources/assets/mycelialmind/textures/"),
    ),
    SkillRule(
        name="mycelial-model-studio",
        strong_patterns=_compile((
            r"\bmodel_studio\b",
            r"\bbuild_models\.py\b",
            r"\buv_manifest\.json\b",
            r"\blegendary_upgrades\b",
            r"\brunvisualsmoke\b",
            r"\brunanimationvisualsmoke\b",
            r"\bentitymodel\b",
        )),
        weak_patterns=_compile((
            r"\b(modelo\s+3d|animaci[oó]n|entity_specs|hitbox|cube|cubos)\b",
        )),
        priority=9,
        codemode_tools=("run_model_studio", "get_uv_manifest", "check_visual_regression"),
        path_prefixes=("scripts/model_studio/", "src/main/resources/assets/mycelialmind/models/", "client/model/"),
    ),
    SkillRule(
        name="mycelial-particle-studio",
        strong_patterns=_compile((
            r"\bparticle_studio\b",
            r"\bbuild_particles\.py\b",
            r"\bmycelialparticles\b",
            r"\bmodparticles\b",
            r"\bhive_dust\b",
        )),
        weak_patterns=_compile((
            r"\b(part[ií]cula(s)?|particle(s)?|sprite(s)?|emisor(es)?)\b",
        )),
        priority=9,
        codemode_tools=("run_particle_studio", "audit_mod_assets"),
        path_prefixes=("scripts/particle_studio/", "src/main/resources/assets/mycelialmind/particles/", "client/particle/"),
    ),
    SkillRule(
        name="mycelial-sound-studio",
        strong_patterns=_compile((
            r"\bsound_studio\b",
            r"\bbuild_sounds\.py\b",
            r"\bsounds\.json\b",
            r"\bmodsounds\b",
            r"\bopenal\b",
            r"\befx\b",
            r"\bai_stems\b",
        )),
        weak_patterns=_compile((
            r"\b(sonido(s)?|audio|ogg|vorbis|subt[ií]tulo(s)?|lufs)\b",
        )),
        priority=9,
        codemode_tools=("run_sound_studio", "inspect_sound_event", "audit_sound_masking"),
        path_prefixes=("scripts/sound_studio/", "src/main/resources/assets/mycelialmind/sounds/"),
    ),
    SkillRule(
        name="mycelial-ai-hive",
        strong_patterns=_compile((
            r"\bhivebrain\b",
            r"\bhivemindsaveddata\b",
            r"\bsensorycortex\b",
            r"\btacticalplanner\b",
            r"\bcontextsteering\b",
            r"\bhivesquadblackboard\b",
            r"\bsovereign\s*colony\b",
            r"\bcolonia\s+soberana\b",
            r"\bhtn\b",
        )),
        weak_patterns=_compile((
            r"\b(mente\s+colmena|hive\s*mind|dialecto(s)?|simulaci[oó]n\s+ia|mutaci[oó]n\s+t[aá]ctica)\b",
        )),
        priority=9,
        codemode_tools=("get_hive_ai_overview", "get_live_hive_status", "get_live_colony_status"),
        path_prefixes=("src/main/java/com/alex/mycelialmind/hive/", "src/main/java/com/alex/mycelialmind/colony/"),
    ),
    SkillRule(
        name="mycelial-diagnostics",
        strong_patterns=_compile((
            r"\bspark\b",
            r"\bjfr\b",
            r"\bobservable\b",
            r"\blatest\.log\b",
            r"\bdiagnose_symptom\b",
            r"\bcollect_diagnostic_bundle\b",
            r"\bcrash\b",
            r"\blag\b",
        )),
        weak_patterns=_compile((
            r"\b(diagn[oó]stico|perfilado|profiling|tps|mspt|bug\s+en\s+vivo)\b",
        )),
        priority=7,
        codemode_tools=("diagnose_symptom", "collect_diagnostic_bundle", "read_diagnostic_logs", "run_jfr"),
        path_prefixes=("artifacts/diagnostics/",),
    ),
    SkillRule(
        name="mycelial-codemode",
        strong_patterns=_compile((
            r"\bcodemode\b",
            r"\bmycelial-mind-dev\b",
            r"\brun_verify_mod\b",
            r"\brun_preflight_audit\b",
            r"\baudit_codemode_sync\b",
            r"\bscripts/mcp\b",
        )),
        weak_patterns=_compile((
            r"\bmcp\b",
        )),
        priority=7,
        codemode_tools=("get_bridge_health", "audit_codemode_sync", "run_bridge_self_tests", "route_skills"),
        path_prefixes=("scripts/mcp/", ".agents/skills/mycelial-codemode/"),
    ),
    SkillRule(
        name="clean-slop",
        strong_patterns=_compile((
            r"/clean-slop\b",
            r"\bopenrewrite\b",
            r"\bspotless(apply|check)?\b",
            r"\bpmd(main|test)?\b",
            r"\bcpdcheck\b",
        )),
        weak_patterns=_compile((
            r"\b(limpieza\s+profunda|formato\s+java)\b",
        )),
        priority=6,
        codemode_tools=("run_clean_slop_check", "get_latest_quality_report", "run_gradle_task"),
        path_prefixes=("config/pmd/", "rewrite.yml"),
    ),
    SkillRule(
        name="deslop",
        strong_patterns=_compile((
            r"\bdeslop\b",
            r"\brun_deslop_check\b",
            r"\bpre-?commit\s+diff\b",
        )),
        weak_patterns=(),
        priority=6,
        codemode_tools=("run_deslop_check", "run_preflight_audit"),
        path_prefixes=("scripts/deslop_check.py", "scripts/antigravity_deslop_hook.py"),
    ),
)

_RULES_BY_NAME: dict[str, SkillRule] = {rule.name: rule for rule in SKILL_RULES}


def get_skill_rule(name: str) -> SkillRule | None:
    """Return the SkillRule for a skill name, if defined."""
    return _RULES_BY_NAME.get(name)


def get_skill_codemode_tools(name: str) -> list[str]:
    """Return primary CodeMode tool names associated with a skill."""
    rule = _RULES_BY_NAME.get(name)
    return list(rule.codemode_tools) if rule else []


def route_skills_for_context(
    prompt: str = "",
    paths: list[str] | None = None,
    skills_dir: Path = SKILLS_DIR,
    max_skills: int = MAX_SKILLS,
) -> list[dict[str, Any]]:
    """Score and rank matching skills using prompt text and/or repository file paths."""
    text = prompt.strip()
    norm_paths = [p.replace("\\", "/").lstrip("./") for p in (paths or ()) if isinstance(p, str) and p.strip()]
    if not text and not norm_paths:
        return []

    scored: list[tuple[int, int, str, list[str], SkillRule]] = []
    for rule in SKILL_RULES:
        if not (skills_dir / rule.name / "SKILL.md").is_file():
            continue
        score = 0
        matched_by: list[str] = []

        if text:
            prompt_score = 0
            for pat in rule.strong_patterns:
                if pat.search(text):
                    prompt_score += 3
            for pat in rule.weak_patterns:
                if pat.search(text):
                    prompt_score += 1
            for pat in rule.anti_patterns:
                if pat.search(text):
                    prompt_score -= 4
            if prompt_score >= MIN_SCORE:
                score += prompt_score
                matched_by.append("prompt")

        if norm_paths and rule.path_prefixes:
            path_hits = sum(
                1 for p in norm_paths if any(prefix in p for prefix in rule.path_prefixes)
            )
            if path_hits > 0:
                score += 4 + min(path_hits, 3)
                matched_by.append("paths")

        if score >= MIN_SCORE and matched_by:
            scored.append((score, rule.priority, rule.name, matched_by, rule))

    scored.sort(key=lambda item: (item[0], item[1], item[2]), reverse=True)
    return [
        {
            "name": name,
            "path": f".agents/skills/{name}/SKILL.md",
            "score": score,
            "matched_by": matched_by,
            "codemode_tools": list(rule.codemode_tools),
        }
        for score, _, name, matched_by, rule in scored[:max_skills]
    ]


def score_skills(prompt: str, skills_dir: Path = SKILLS_DIR) -> list[str]:
    """Return up to MAX_SKILLS matching skill names sorted by relevance."""
    return [item["name"] for item in route_skills_for_context(prompt=prompt, skills_dir=skills_dir)]


def _state_file(payload: dict[str, Any]) -> Path | None:
    artifact_dir = payload.get("artifactDirectoryPath")
    if not isinstance(artifact_dir, str) or not artifact_dir.strip():
        return None
    return Path(artifact_dir) / "scratch" / ".skill_router_state.json"


def _filter_unseen_skills(payload: dict[str, Any], candidates: list[str]) -> list[str]:
    if not candidates:
        return []
    conv_id = str(payload.get("conversationId") or "default")
    state_path = _state_file(payload)
    if state_path is None:
        return candidates

    state: dict[str, list[str]] = {}
    try:
        if state_path.is_file():
            loaded = json.loads(state_path.read_text(encoding="utf-8"))
            if isinstance(loaded, dict):
                state = {str(k): list(v) for k, v in loaded.items() if isinstance(v, list)}
    except (OSError, ValueError):
        state = {}

    seen = set(state.get(conv_id, []))
    unseen = [name for name in candidates if name not in seen]
    if not unseen:
        return []

    state[conv_id] = sorted(seen | set(unseen))
    try:
        state_path.parent.mkdir(parents=True, exist_ok=True)
        state_path.write_text(json.dumps(state, ensure_ascii=False), encoding="utf-8")
    except OSError:
        pass
    return unseen


def route_hook_payload(payload: dict[str, Any], skills_dir: Path = SKILLS_DIR) -> dict[str, Any]:
    """Compute strict camelCase PreInvocationHookResult for Antigravity."""
    if payload.get("invocationNum", 0) != 0:
        return {}

    prompt = payload.get("lastUserInput")
    if not isinstance(prompt, str) or not prompt.strip():
        return {}

    ranked = route_skills_for_context(prompt=prompt, skills_dir=skills_dir)
    unseen_names = set(_filter_unseen_skills(payload, [item["name"] for item in ranked]))
    selected = [item for item in ranked if item["name"] in unseen_names]
    if not selected:
        return {}

    entries = []
    for item in selected:
        tools = ", ".join(item["codemode_tools"]) if item["codemode_tools"] else "search/execute"
        entries.append(f"{item['path']} (CodeMode: {tools})")
    return {
        "injectSteps": [
            {
                "systemMessage": {
                    "systemMessage": (
                        "[Antigravity Skill Router] Antes de planificar o editar, lee obligatoriamente: "
                        + "; ".join(entries)
                    )
                }
            }
        ],
        "terminationBehavior": "",
    }


def main() -> int:
    try:
        raw = sys.stdin.read()
        if not raw.strip():
            sys.stdout.write("{}")
            return 0
        payload = json.loads(raw)
        if not isinstance(payload, dict):
            sys.stdout.write("{}")
            return 0
        result = route_hook_payload(payload)
        sys.stdout.write(json.dumps(result, ensure_ascii=False))
    except Exception:
        sys.stdout.write("{}")
    return 0


if __name__ == "__main__":
    os.environ.setdefault("PYTHONUTF8", "1")
    sys.exit(main())
