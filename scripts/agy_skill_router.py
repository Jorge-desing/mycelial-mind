"""Antigravity PreInvocation hook and shared router for workspace skills."""

from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime, timezone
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
DEFAULT_METRICS_PATH = REPO_ROOT / ".agent-tmp" / "skill_router_metrics.jsonl"
DIRECT_SKILL_DOC_RE = re.compile(
    r"^\.agents/skills/([a-z0-9-]+)/(?:SKILL\.md|references/[a-z0-9._/-]+\.md)$",
    re.IGNORECASE,
)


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
        codemode_tools=(
            "get_hive_ai_overview",
            "get_live_hive_status",
            "get_live_colony_status",
            "get_live_mind_status",
            "get_live_epigenetics_status",
        ),
        path_prefixes=("src/main/java/com/alex/mycelialmind/hive/", "src/main/java/com/alex/mycelialmind/colony/"),
    ),
    SkillRule(
        name="mycelial-hyphal-physics",
        strong_patterns=_compile((
            r"\bhyphalverletrope\b",
            r"\bhyphalphysics\b",
            r"\bhyphalveinentity\b",
            r"\bhyphalveinrenderer\b",
            r"\bhyphalvascularnetwork\b",
            r"\bhyphal_physics_lab\b",
            r"\bpyelastica\b",
            r"\bcosserat\b",
            r"\bxpbd\b",
        )),
        weak_patterns=_compile((
            r"\b(hifa(s)?|hinfa(s)?|verlet|catenaria|turgencia|morfolog[ií]a\s+hifal)\b",
        )),
        priority=10,
        codemode_tools=("run_skill_dod",),
        path_prefixes=(
            "src/main/java/com/alex/mycelialmind/hive/Hyphal",
            "src/main/java/com/alex/mycelialmind/entity/HyphalVeinEntity.java",
            "src/main/java/com/alex/mycelialmind/client/renderer/HyphalVeinRenderer.java",
        ),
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
    SkillRule(
        name="blockbench-mcp",
        strong_patterns=_compile((
            r"\bblockbench\b",
            r"\bbb-mcp\b",
            r"\bblockbench-headless\b",
            r"\bblockbench-mcp\b",
            r"\.bbmodel\b",
            r"\bbone_rigging\b",
        )),
        weak_patterns=_compile((
            r"\b(modded_entity|java_block|texture_set\.json|snowstorm)\b",
        )),
        priority=10,
        codemode_tools=(
            "get_blockbench_status",
            "open_blockbench_model",
            "validate_blockbench_model",
            "export_blockbench_java_block",
            "capture_blockbench_screenshot",
            "audit_mod_assets",
            "get_uv_manifest",
            "run_model_studio",
            "run_texture_studio",
        ),
        path_prefixes=(".mcp.json", ".agents/skills/blockbench-mcp/"),
    ),
    SkillRule(
        name="antislop",
        strong_patterns=_compile((
            r"\bantislop\b",
            r"\banti-?slop\b",
            r"\bdesign\.md\b",
            r"\.antislop/settings\.json",
        )),
        weak_patterns=_compile((
            r"\b(ui|hud|pantalla|screen|interfaz|accesibilidad|copywriting)\b",
        )),
        priority=8,
        codemode_tools=("run_skill_dod", "run_deslop_check", "validate_skills"),
        path_prefixes=(".antislop/", "DESIGN.md"),
    ),
    SkillRule(
        name="antislop-ui",
        strong_patterns=_compile((
            r"\bantislop-ui\b",
            r"\bclient/screen/\b",
            r"\bclient/hud/\b",
        )),
        weak_patterns=_compile((
            r"\b(ui|hud|pantalla|screen|interfaz|paleta|css)\b",
        )),
        priority=7,
        codemode_tools=("run_skill_dod", "validate_skills"),
        path_prefixes=("src/main/java/com/alex/mycelialmind/client/screen/", "src/main/java/com/alex/mycelialmind/client/hud/"),
    ),
    SkillRule(
        name="antislop-copywriting",
        strong_patterns=_compile((
            r"\bantislop-copywriting\b",
            r"\bcopywriting\b",
            r"\bem-?dash\b",
            r"\br-02\b",
        )),
        weak_patterns=_compile((
            r"\b(copy|prosa|redacci[oó]n|lang/|traducci[oó]n)\b",
        )),
        priority=7,
        codemode_tools=("run_skill_dod", "run_deslop_check"),
        path_prefixes=("src/main/resources/assets/mycelialmind/lang/", "docs/", "README.md"),
    ),
    SkillRule(
        name="antislop-code",
        strong_patterns=_compile((
            r"\bantislop-code\b",
            r"\bcomentarios?\s+de\s+c[oó]digo\b",
        )),
        weak_patterns=(),
        priority=6,
        codemode_tools=("run_skill_dod", "run_deslop_check"),
        path_prefixes=(),
    ),
    SkillRule(
        name="antislop-human",
        strong_patterns=_compile((
            r"\bantislop-human\b",
            r"\bwcag\b",
            r"\bcontraste\b",
            r"\ba11y\b",
            r"\baccesibilidad\b",
        )),
        weak_patterns=(),
        priority=7,
        codemode_tools=("run_skill_dod", "validate_skills"),
        path_prefixes=(),
    ),
    SkillRule(
        name="antislop-layoutmobile",
        strong_patterns=_compile((
            r"\bantislop-layoutmobile\b",
            r"\bresponsive\b",
            r"\breflow\b",
            r"\btap\s+target\b",
        )),
        weak_patterns=(),
        priority=6,
        codemode_tools=("run_skill_dod", "validate_skills"),
        path_prefixes=(),
    ),
    SkillRule(
        name="antislop-pixel",
        strong_patterns=_compile((
            r"\bantislop-pixel\b",
            r"\bpixel\s+1:1\b",
        )),
        weak_patterns=(),
        priority=6,
        codemode_tools=("run_skill_dod", "validate_skills"),
        path_prefixes=(),
    ),
)

LEGACY_SKILL_DOD_TOOLS: dict[str, str] = {
    "neoforge-modding": "run_modding_dod",
    "minecraft-world-generation": "run_worldgen_dod",
    "minecraft-testing": "run_testing_dod",
    "minecraft-commands-scripting": "run_commands_dod",
    "minecraft-imagegen": "run_imagegen_dod",
}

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


def _load_conv_state(state_path: Path | None, conv_id: str) -> tuple[dict[str, Any], set[str], list[str]]:
    if state_path is None or not state_path.is_file():
        return {}, set(), []
    try:
        loaded = json.loads(state_path.read_text(encoding="utf-8"))
        if not isinstance(loaded, dict):
            return {}, set(), []
    except (OSError, ValueError):
        return {}, set(), []

    raw_entry = loaded.get(conv_id)
    if isinstance(raw_entry, list):
        return loaded, {str(x) for x in raw_entry if isinstance(x, str)}, []
    if isinstance(raw_entry, dict):
        seen = {str(x) for x in raw_entry.get("seen", []) if isinstance(x, str)}
        pending = [str(x) for x in raw_entry.get("pending_paths", []) if isinstance(x, str)]
        return loaded, seen, pending
    return loaded, set(), []


def _save_conv_state(
    state_path: Path | None,
    state: dict[str, Any],
    conv_id: str,
    seen: set[str],
    pending_paths: list[str],
) -> None:
    if state_path is None:
        return
    state[conv_id] = {
        "seen": sorted(seen),
        "pending_paths": pending_paths,
    }
    try:
        state_path.parent.mkdir(parents=True, exist_ok=True)
        state_path.write_text(json.dumps(state, ensure_ascii=False), encoding="utf-8")
    except OSError:
        pass


def _extract_tool_path(payload: dict[str, Any]) -> str:
    tool_call = payload.get("toolCall")
    if not isinstance(tool_call, dict):
        return ""
    args = tool_call.get("args")
    if not isinstance(args, dict):
        return ""
    raw_path = args.get("Path") or args.get("path") or ""
    if not isinstance(raw_path, str) or not raw_path.strip():
        return ""
    norm = raw_path.strip().replace("\\", "/")
    repo_prefix = REPO_ROOT.as_posix().rstrip("/") + "/"
    if norm.lower().startswith(repo_prefix.lower()):
        norm = norm[len(repo_prefix) :]
    return norm.removeprefix("./")


def _resolve_metrics_path(metrics_path: Path | None = None) -> Path | None:
    if os.environ.get("AGY_SKILL_METRICS_DISABLE") == "1":
        return None
    if metrics_path is not None:
        return metrics_path
    override = os.environ.get("AGY_SKILL_METRICS_PATH", "").strip()
    if override:
        return Path(override)
    return DEFAULT_METRICS_PATH


def _record_skill_metric(
    event: str,
    skill: str,
    source: str,
    metrics_path: Path | None = None,
) -> None:
    target = _resolve_metrics_path(metrics_path)
    if target is None:
        return
    entry = {
        "ts": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "event": event,
        "skill": skill,
        "source": source,
    }
    try:
        target.parent.mkdir(parents=True, exist_ok=True)
        with target.open("a", encoding="utf-8") as fh:
            fh.write(json.dumps(entry, ensure_ascii=False) + "\n")
    except OSError:
        pass


def handle_pre_tool_use(payload: dict[str, Any], skills_dir: Path = SKILLS_DIR) -> dict[str, Any]:
    """Record matching unseen skill paths or direct SKILL.md reads on PreToolUse without blocking."""
    rel_path = _extract_tool_path(payload)
    if not rel_path:
        return {"decision": "allow"}

    tool_call = payload.get("toolCall")
    tool_name = str(tool_call.get("name") or "") if isinstance(tool_call, dict) else ""
    conv_id = str(payload.get("conversationId") or "default")
    state_path = _state_file(payload)

    direct_match = DIRECT_SKILL_DOC_RE.match(rel_path)
    if direct_match and tool_name == "read_file":
        skill_name = direct_match.group(1)
        state, seen, pending_paths = _load_conv_state(state_path, conv_id)
        if skill_name not in seen:
            _save_conv_state(state_path, state, conv_id, seen | {skill_name}, pending_paths)
        _record_skill_metric("direct_read", skill_name, "read_file")
        return {"decision": "allow"}

    candidates = route_skills_for_context(paths=[rel_path], skills_dir=skills_dir)
    if not candidates:
        return {"decision": "allow"}

    state, seen, pending_paths = _load_conv_state(state_path, conv_id)
    if any(item["name"] not in seen for item in candidates) and rel_path not in pending_paths:
        pending_paths.append(rel_path)
        _save_conv_state(state_path, state, conv_id, seen, pending_paths)
    return {"decision": "allow"}


def _filter_unseen_skills(payload: dict[str, Any], candidates: list[str]) -> list[str]:
    if not candidates:
        return []
    conv_id = str(payload.get("conversationId") or "default")
    state_path = _state_file(payload)
    if state_path is None:
        return candidates

    state, seen, pending_paths = _load_conv_state(state_path, conv_id)
    unseen = [name for name in candidates if name not in seen]
    if not unseen:
        return []

    _save_conv_state(state_path, state, conv_id, seen | set(unseen), pending_paths)
    return unseen


def route_hook_payload(payload: dict[str, Any], skills_dir: Path = SKILLS_DIR) -> dict[str, Any]:
    """Compute strict camelCase PreToolUse or PreInvocationHookResult for Antigravity."""
    if str(payload.get("hookEventName") or "") == "PreToolUse":
        return handle_pre_tool_use(payload, skills_dir=skills_dir)

    conv_id = str(payload.get("conversationId") or "default")
    state_path = _state_file(payload)
    state, seen, pending_paths = _load_conv_state(state_path, conv_id)
    if pending_paths and state_path is not None:
        _save_conv_state(state_path, state, conv_id, seen, [])

    is_first = payload.get("invocationNum", 0) == 0
    prompt = payload.get("lastUserInput")
    prompt_text = prompt.strip() if is_first and isinstance(prompt, str) else ""
    if not prompt_text and not pending_paths:
        return {}

    ranked = route_skills_for_context(prompt=prompt_text, paths=pending_paths, skills_dir=skills_dir)
    unseen_names = set(_filter_unseen_skills(payload, [item["name"] for item in ranked]))
    selected = [item for item in ranked if item["name"] in unseen_names]
    if not selected:
        return {}

    entries = []
    source = "prompt+paths" if (prompt_text and pending_paths) else ("paths" if pending_paths else "prompt")
    for item in selected:
        tools = ", ".join(item["codemode_tools"]) if item["codemode_tools"] else "search/execute"
        entries.append(f"{item['path']} (CodeMode: {tools})")
        _record_skill_metric("injected", item["name"], source)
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


def summarize_skill_metrics(
    metrics_path: Path | None = None,
    skills_dir: Path = SKILLS_DIR,
) -> dict[str, Any]:
    """Aggregate local JSONL skill telemetry across installed skills."""
    target = _resolve_metrics_path(metrics_path) if metrics_path is None else metrics_path
    counts: dict[str, dict[str, int]] = {}
    total_events = 0
    invalid_lines = 0

    if target is not None and target.is_file():
        for raw_line in target.read_text(encoding="utf-8", errors="replace").splitlines():
            line = raw_line.strip()
            if not line:
                continue
            try:
                entry = json.loads(line)
            except ValueError:
                invalid_lines += 1
                continue
            if not isinstance(entry, dict):
                invalid_lines += 1
                continue
            skill = str(entry.get("skill") or "").strip()
            event = str(entry.get("event") or "").strip()
            if not skill or event not in ("injected", "direct_read"):
                invalid_lines += 1
                continue
            bucket = counts.setdefault(skill, {"injected": 0, "direct_read": 0})
            bucket[event] += 1
            total_events += 1

    all_skills = sorted(
        p.name for p in skills_dir.iterdir() if p.is_dir() and (p / "SKILL.md").is_file()
    ) if skills_dir.is_dir() else []

    skills_summary = [
        {
            "skill": name,
            "injected": bucket["injected"],
            "direct_read": bucket["direct_read"],
            "total": bucket["injected"] + bucket["direct_read"],
        }
        for name, bucket in counts.items()
    ]
    skills_summary.sort(key=lambda item: (-item["total"], item["skill"]))
    unused_skills = [name for name in all_skills if name not in counts]

    return {
        "metrics_path": str(target) if target is not None else None,
        "total_events": total_events,
        "invalid_lines": invalid_lines,
        "active_skills_count": len(skills_summary),
        "unused_skills_count": len(unused_skills),
        "skills": skills_summary,
        "unused_skills": unused_skills,
    }


def _print_stats_table(summary: dict[str, Any]) -> None:
    print(
        f"Skill router telemetry: {summary['total_events']} event(s), "
        f"{summary['active_skills_count']} active, {summary['unused_skills_count']} unused "
        f"(path={summary['metrics_path']})"
    )
    if summary["invalid_lines"]:
        print(f"Ignored invalid JSONL lines: {summary['invalid_lines']}")
    if summary["skills"]:
        print("skill                          injected  direct_read  total")
        for row in summary["skills"]:
            print(
                f"{row['skill']:<30} {row['injected']:>8}  {row['direct_read']:>11}  {row['total']:>5}"
            )
    if summary["unused_skills"]:
        print("Unused skills: " + ", ".join(summary["unused_skills"]))


def main(argv: list[str] | None = None) -> int:
    args = sys.argv[1:] if argv is None else argv
    if "--stats" in args:
        summary = summarize_skill_metrics()
        if "--json" in args:
            sys.stdout.write(json.dumps(summary, ensure_ascii=False, indent=2) + "\n")
        else:
            _print_stats_table(summary)
        return 0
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
