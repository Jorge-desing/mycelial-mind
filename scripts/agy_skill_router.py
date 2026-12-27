"""Antigravity PreInvocation hook that routes user prompts to relevant project skills."""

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
    """Weighted regex patterns for matching a workspace skill."""

    name: str
    strong_patterns: tuple[re.Pattern[str], ...]
    weak_patterns: tuple[re.Pattern[str], ...]
    anti_patterns: tuple[re.Pattern[str], ...] = ()
    priority: int = 0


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
            r"\bpermissiongatherEvent\b",
        )),
        weak_patterns=_compile((
            r"\b(comando|command|selector|scoreboard|datacomponents?\s*\[)\b",
        )),
        priority=10,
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
    ),
)


def score_skills(prompt: str, skills_dir: Path = SKILLS_DIR) -> list[str]:
    """Return up to MAX_SKILLS matching skill names sorted by relevance."""
    text = prompt.strip()
    if not text:
        return []

    scored: list[tuple[int, int, str]] = []
    for rule in SKILL_RULES:
        if not (skills_dir / rule.name / "SKILL.md").is_file():
            continue
        score = 0
        for pat in rule.strong_patterns:
            if pat.search(text):
                score += 3
        for pat in rule.weak_patterns:
            if pat.search(text):
                score += 1
        for pat in rule.anti_patterns:
            if pat.search(text):
                score -= 4
        if score >= MIN_SCORE:
            scored.append((score, rule.priority, rule.name))

    scored.sort(key=lambda item: (item[0], item[1], item[2]), reverse=True)
    return [name for _, _, name in scored[:MAX_SKILLS]]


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

    selected = _filter_unseen_skills(payload, score_skills(prompt, skills_dir=skills_dir))
    if not selected:
        return {}

    paths_list = ", ".join(f".agents/skills/{name}/SKILL.md" for name in selected)
    return {
        "injectSteps": [
            {
                "systemMessage": {
                    "systemMessage": (
                        f"[Antigravity Skill Router] Antes de planificar o editar, lee obligatoriamente: {paths_list}"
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
