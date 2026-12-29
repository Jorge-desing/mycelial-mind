"""Pure output and source-file parsers for the Mycelial Mind FastMCP bridge."""

from __future__ import annotations

import json
import re
from pathlib import Path
from typing import Any

_ERR_LINE_RE = re.compile(r"(?:\berror:|FAILURE:|Execution failed|FAILED\b)")
_GT_MARKER_RE = re.compile(
    r"(?:All \d+ required tests passed|Failed required tests:|\d+/\d+ GameTests|ALL VERIFICATION STEPS COMPLETED)"
)
_ENUM_CONST_RE = re.compile(r"^\s*([A-Z][A-Z0-9_]+)\s*(?:\(|,|;|$)")

_IGNORED_JVM_MARKERS = ("GradleDaemon", "GradleWrapperMain", "jdk.jcmd", "JCmd", "KotlinCompileDaemon")
_MINECRAFT_JVM_MARKERS = ("BootstrapLauncher", "ServerMain", "cpw.mods", "net.minecraft", "net.neoforged")


def _annotate_gradle_result(res: dict[str, Any]) -> dict[str, Any]:
    """Attach extracted error_lines and GameTest summary markers to Gradle/Verify-Mod results."""
    combined_lines = (res.get("stdout_tail", "") + "\n" + res.get("stderr_tail", "")).splitlines()
    if not res["ok"]:
        res["error_lines"] = [line.strip() for line in combined_lines if _ERR_LINE_RE.search(line)][:20]
    gt_matches = [line.strip() for line in combined_lines if _GT_MARKER_RE.search(line)]
    if gt_matches:
        res["summary_markers"] = gt_matches[-5:]
    return res


def _parse_java_enum_constants(path: Path, enum_name: str) -> list[str]:
    """Extract enum constant names from a Java enum source file."""
    consts: list[str] = []
    in_enum = False
    for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
        if f"enum {enum_name}" in line:
            in_enum = True
            continue
        if in_enum:
            if line.strip().startswith("}"):
                break
            if ";" in line and not _ENUM_CONST_RE.match(line):
                break
            m = _ENUM_CONST_RE.match(line)
            if m:
                consts.append(m.group(1))
            if ";" in line:
                break
    return consts


def _parse_csv_tags(match: re.Match[str] | None) -> list[str]:
    if not match:
        return []
    return [item.strip() for item in match.group(1).split(",") if item.strip() and item.strip().lower() != "none"]


def _parse_bool_field(pattern: str, raw: str) -> bool | None:
    match = re.search(pattern, raw, re.IGNORECASE)
    return (match.group(1).lower() == "true") if match else None


def _parse_hive_status_output(raw: str) -> dict[str, Any]:
    """Parse '/mycelial status' output from MycelialCommands.java into structured fields."""
    threat_m = re.search(r"Threat:\s*([0-9]+(?:[.,][0-9]+)?)%", raw)
    tier_m = re.search(r"Threat:\s*[0-9]+(?:[.,][0-9]+)?%\s*\[([A-Z_]+)\]", raw) or re.search(r"Tier:\s*([A-Z_]+)", raw)
    milestone_m = re.search(r"Milestone:\s*([0-9]+)%", raw)
    links_m = re.search(r"Links:\s*([0-9]+)", raw)
    sup_m = re.search(r"Suppressed:\s*([0-9]+)s", raw)
    rem_m = re.search(r"Remission:\s*([0-9]+)s", raw)
    nearest_m = re.search(r"NearestNode:\s*([^|\n]+)", raw)
    nearest_raw = nearest_m.group(1).strip() if nearest_m else ""
    return {
        "threat_pct": float(threat_m.group(1).replace(",", ".")) if threat_m else None,
        "tier": tier_m.group(1) if tier_m else None,
        "milestone_pct": int(milestone_m.group(1)) if milestone_m else None,
        "protected": _parse_bool_field(r"Protected:\s*(true|false)", raw),
        "traits": _parse_csv_tags(re.search(r"Traits:\s*([^|\n]+)", raw)),
        "tier2_traits": _parse_csv_tags(re.search(r"Tier2:\s*([^|\n]+)", raw)),
        "synergies": _parse_csv_tags(re.search(r"Synergies:\s*([^|\n]+)", raw)),
        "links": int(links_m.group(1)) if links_m else None,
        "suppressed_secs": int(sup_m.group(1)) if sup_m else None,
        "nearest_node": nearest_raw if nearest_raw and nearest_raw.lower() != "none" else None,
        "breached": _parse_bool_field(r"Breached:\s*(true|false)", raw),
        "matriarch_defeated": _parse_bool_field(r"MatriarchDefeated:\s*(true|false)", raw),
        "remission_secs": int(rem_m.group(1)) if rem_m else None,
        "raw": raw,
    }


def _parse_colony_status_output(raw: str) -> dict[str, Any]:
    """Parse '/mycelial colony status' output from MycelialCommands.java into structured fields."""
    empty_m = re.search(r"No Sovereign Colony found within \d+ blocks\. Total in dim:\s*([0-9]+)", raw)
    if empty_m:
        return {
            "found": False,
            "total_in_dim": int(empty_m.group(1)),
            "raw": raw,
        }
    nexus_m = re.search(r"Nexus=\s*([^|\n]+)", raw)
    tier_m = re.search(r"Tier=\s*([0-9]+)", raw)
    radius_m = re.search(r"Radius=\s*([0-9]+)m", raw)
    pop_m = re.search(r"Pop=\s*([0-9]+)/([0-9]+)", raw)
    bio_m = re.search(r"Biomass=\s*([0-9]+)", raw)
    morale_m = re.search(r"Morale=\s*([0-9]+(?:[.,][0-9]+)?)%", raw)
    xp_m = re.search(r"DomainXP=\s*([0-9]+)", raw)
    traits_m = re.search(r"Traits=\s*(0x[0-9A-Fa-f]+)", raw)
    outposts_m = re.search(r"Outposts=\s*([0-9]+)", raw)
    orders_m = re.search(r"Orders=\s*([0-9]+)", raw)
    return {
        "found": nexus_m is not None,
        "nexus": nexus_m.group(1).strip() if nexus_m else None,
        "tier": int(tier_m.group(1)) if tier_m else None,
        "radius_m": int(radius_m.group(1)) if radius_m else None,
        "population": int(pop_m.group(1)) if pop_m else None,
        "population_cap": int(pop_m.group(2)) if pop_m else None,
        "biomass": int(bio_m.group(1)) if bio_m else None,
        "morale_pct": float(morale_m.group(1).replace(",", ".")) if morale_m else None,
        "domain_xp": int(xp_m.group(1)) if xp_m else None,
        "trait_mask_hex": traits_m.group(1) if traits_m else None,
        "outposts": int(outposts_m.group(1)) if outposts_m else None,
        "orders": int(orders_m.group(1)) if orders_m else None,
        "raw": raw,
    }


def _parse_cycle_status_output(raw: str) -> dict[str, Any]:
    """Parse '/mycelial cycle status' output from MycelialCommands.java into structured fields."""
    cycle_m = re.search(r"Cycle=\s*([0-9]+)", raw)
    mut_m = re.search(r"Mutators=\[([^\]]*)\]", raw)
    comp_m = re.search(r"Completed=\s*([0-9]+)", raw)
    best_m = re.search(r"BestScore=\s*([0-9]+)\s*\(Cycle\s+([0-9]+),\s*Last=\s*([0-9]+)\s+([^\)\s]+)\)", raw)
    mutators = _parse_csv_tags(mut_m) if mut_m else []
    return {
        "unlocked": _parse_bool_field(r"Unlocked=\s*(true|false)", raw),
        "active": _parse_bool_field(r"Active=\s*(true|false)", raw),
        "cycle_number": int(cycle_m.group(1)) if cycle_m else None,
        "mutators": mutators,
        "completed_cycles": int(comp_m.group(1)) if comp_m else None,
        "best_score": int(best_m.group(1)) if best_m else None,
        "best_cycle": int(best_m.group(2)) if best_m else None,
        "last_score": int(best_m.group(3)) if best_m else None,
        "last_grade": best_m.group(4) if best_m else None,
        "raw": raw,
    }


def _parse_spark_tps_output(text: str) -> dict[str, Any]:
    """Parse spark '/spark tps' chat history output into structured TPS, MSPT, and CPU metrics."""
    parsed: dict[str, Any] = {"ok": False}
    plain_messages: list[str] = []
    for match in re.finditer(r'"plain"\s*:\s*("(?:\\.|[^"\\])*")', text):
        try:
            plain_messages.append(json.loads(match.group(1)))
        except json.JSONDecodeError:
            continue
    if plain_messages:
        text = "\n".join(
            re.sub(r"^\s*\[[^\]]+\]\s*", "", message)
            for message in plain_messages
        )

    tps_m = re.search(
        r"TPS from last 5s, 10s, 1m[^:]*:\s*\*?([0-9.]+),\s*\*?([0-9.]+),\s*\*?([0-9.]+)",
        text,
        re.IGNORECASE,
    )
    if tps_m:
        parsed["tps_5s"] = float(tps_m.group(1))
        parsed["tps_10s"] = float(tps_m.group(2))
        parsed["tps_1m"] = float(tps_m.group(3))
        parsed["ok"] = True
    mspt_m = re.search(
        r"Tick durations \(min/med/95%ile/max\s*ms\)[^:]*:\s*([0-9.]+)/([0-9.]+)/([0-9.]+)/([0-9.]+)",
        text,
        re.IGNORECASE,
    )
    if mspt_m:
        parsed["mspt_min"] = float(mspt_m.group(1))
        parsed["mspt_med"] = float(mspt_m.group(2))
        parsed["mspt_p95"] = float(mspt_m.group(3))
        parsed["mspt_max"] = float(mspt_m.group(4))
        parsed["ok"] = True

    def cpu_percent_for(label: str) -> float | None:
        target = f"({label})"
        for line in text.splitlines():
            if target not in line.lower():
                continue
            values = re.findall(r"([0-9.]+)%", line)
            if not values:
                continue
            if "(process)" in line.lower() and "(system)" in line.lower():
                label_match = re.search(rf"([0-9.]+)%\s*\({label}\)", line, re.IGNORECASE)
                if label_match:
                    return float(label_match.group(1))
            return float(values[0])
        return None

    cpu_process = cpu_percent_for("process")
    cpu_system = cpu_percent_for("system")
    if cpu_process is not None:
        parsed["cpu_process_pct"] = cpu_process
    if cpu_system is not None:
        parsed["cpu_system_pct"] = cpu_system
    return parsed


def _pick_minecraft_jvm_pid(processes: list[dict[str, Any]]) -> int | None:
    """Pick the live Minecraft/NeoForge JVM PID from jcmd -l output, filtering Gradle and jcmd itself."""
    candidates: list[tuple[int, str]] = []
    for proc in processes:
        pid = proc.get("pid")
        main_class = str(proc.get("main_class", "") or "").strip()
        if not isinstance(pid, int) or not main_class:
            continue
        if any(marker in main_class for marker in _IGNORED_JVM_MARKERS):
            continue
        if any(marker in main_class for marker in _MINECRAFT_JVM_MARKERS):
            return pid
        candidates.append((pid, main_class))
    return candidates[0][0] if candidates else None


def _parse_mind_status_output(raw: str) -> dict[str, Any]:
    """Parse '/mycelial mind status' output from MycelialCommands.java into structured fields."""
    bw_m = re.search(
        r"([A-Z_]+)\(\s*bw=\s*([0-9]+(?:[.,][0-9]+)?),\s*nodes=\s*([0-9]+),\s*links=\s*([0-9]+),\s*clusters=\s*([0-9]+),\s*relays=\s*([0-9]+)\)",
        raw,
    )
    next_m = re.search(r"next=\s*([A-Za-z0-9_]+)", raw)
    conf_m = re.search(r"conf=\s*([0-9]+(?:[.,][0-9]+)?)\s*\(raw=\s*([0-9]+(?:[.,][0-9]+)?)\)", raw)
    active_m = re.search(r"active=\s*(true|false)", raw, re.IGNORECASE)
    hits_m = re.search(r"hits=\s*([0-9]+)", raw)
    shocks_m = re.search(r"shocks=\s*([0-9]+)", raw)
    op_m = re.search(r"op=\s*([A-Z_]+)\s*\(ok=\s*([0-9]+)/fail=\s*([0-9]+)\)", raw)
    return {
        "cognitive_tier": bw_m.group(1) if bw_m else None,
        "bandwidth": float(bw_m.group(2).replace(",", ".")) if bw_m else None,
        "nodes": int(bw_m.group(3)) if bw_m else None,
        "links": int(bw_m.group(4)) if bw_m else None,
        "clusters": int(bw_m.group(5)) if bw_m else None,
        "relays": int(bw_m.group(6)) if bw_m else None,
        "predicted_next": next_m.group(1) if next_m else None,
        "confidence": float(conf_m.group(1).replace(",", ".")) if conf_m else None,
        "raw_confidence": float(conf_m.group(2).replace(",", ".")) if conf_m else None,
        "prediction_active": (active_m.group(1).lower() == "true") if active_m else None,
        "poisoned": "[POISONED]" in raw,
        "prediction_hits": int(hits_m.group(1)) if hits_m else None,
        "cognitive_shocks": int(shocks_m.group(1)) if shocks_m else None,
        "campaign_op": op_m.group(1) if op_m else None,
        "campaign_ok": int(op_m.group(2)) if op_m else None,
        "campaign_fail": int(op_m.group(3)) if op_m else None,
        "raw": raw,
    }


def _parse_ai_perf_output(raw: str) -> dict[str, Any]:
    """Parse '/mycelial ai perf' output from MycelialCommands.java into structured fields."""
    dim_m = re.search(r"dim=\s*([^\s|]+)", raw)
    press_m = re.search(r"pressure=\s*([A-Z_]+)", raw)
    steps_m = re.search(r"steps=\s*([0-9]+)", raw)
    skips_m = re.search(r"skips=\s*([0-9]+)", raw)
    cpu_m = re.search(r"cpu=\s*([0-9]+(?:[.,][0-9]+)?)us", raw)
    htn_m = re.search(r"htnBudget=\s*([0-9]+)/([0-9]+)(?:\(denied=\s*([0-9]+)\))?", raw)
    hit_m = re.search(r"cacheHit=\s*([0-9]+(?:[.,][0-9]+)?)%", raw)
    return {
        "dimension": dim_m.group(1) if dim_m else None,
        "pressure": press_m.group(1) if press_m else None,
        "steps": int(steps_m.group(1)) if steps_m else None,
        "skips": int(skips_m.group(1)) if skips_m else None,
        "cpu_us": float(cpu_m.group(1).replace(",", ".")) if cpu_m else None,
        "htn_granted": int(htn_m.group(1)) if htn_m else None,
        "htn_total": int(htn_m.group(2)) if htn_m else None,
        "htn_denied": int(htn_m.group(3)) if htn_m and htn_m.group(3) is not None else 0 if htn_m else None,
        "htn_cache_hit_pct": float(hit_m.group(1).replace(",", ".")) if hit_m else None,
        "raw": raw,
    }


def _parse_epigenetics_status_output(raw: str) -> dict[str, Any]:
    """Parse '/mycelial epigenetics status' output from MycelialCommands.java into structured fields."""
    chunk_m = re.search(r"chunk=\((-?\d+),\s*(-?\d+)\)", raw)
    state_m = re.search(r"state=([A-Za-z0-9_]+)", raw)
    spore_m = re.search(r"spore=([0-9]+(?:[.,][0-9]+)?)", raw)
    trauma_m = re.search(r"trauma=([0-9]+(?:[.,][0-9]+)?)", raw)
    spread_m = re.search(r"spread=([0-9]+(?:[.,][0-9]+)?)x", raw)
    turret_m = re.search(r"turret=([0-9]+(?:[.,][0-9]+)?)x", raw)
    return {
        "chunk_x": int(chunk_m.group(1)) if chunk_m else None,
        "chunk_z": int(chunk_m.group(2)) if chunk_m else None,
        "state": state_m.group(1) if state_m else None,
        "spore_saturation": float(spore_m.group(1).replace(",", ".")) if spore_m else None,
        "purification_trauma": float(trauma_m.group(1).replace(",", ".")) if trauma_m else None,
        "spread_multiplier": float(spread_m.group(1).replace(",", ".")) if spread_m else None,
        "turret_cadence_multiplier": float(turret_m.group(1).replace(",", ".")) if turret_m else None,
        "raw": raw,
    }


def _parse_assimilation_status_output(raw: str) -> dict[str, Any]:
    """Parse '/mycelial assimilation status' output from MycelialCommands.java into structured fields."""
    chunk_m = re.search(r"chunk=\((-?\d+),\s*(-?\d+)\)", raw)
    arch_m = re.search(r"archetype=([A-Za-z0-9_]+)", raw)
    det_m = re.search(r"detected=([A-Za-z0-9_]+)", raw)
    stage_m = re.search(r"stage=([A-Za-z0-9_]+)", raw)
    prog_m = re.search(r"progress=([0-9]+(?:[.,][0-9]+)?)%", raw)
    caut_m = re.search(r"cauterized=(true|false)", raw, re.IGNORECASE)
    comp_m = re.search(r"comparator=(\d+)", raw)
    mult_m = re.search(r"threatMult=([0-9]+(?:[.,][0-9]+)?)x", raw)
    return {
        "chunk_x": int(chunk_m.group(1)) if chunk_m else None,
        "chunk_z": int(chunk_m.group(2)) if chunk_m else None,
        "archetype": arch_m.group(1) if arch_m else None,
        "detected": det_m.group(1) if det_m else None,
        "stage": stage_m.group(1) if stage_m else None,
        "progress_pct": float(prog_m.group(1).replace(",", ".")) if prog_m else None,
        "cauterized": (caut_m.group(1).lower() == "true") if caut_m else None,
        "comparator": int(comp_m.group(1)) if comp_m else None,
        "threat_multiplier": float(mult_m.group(1).replace(",", ".")) if mult_m else None,
        "raw": raw,
    }
