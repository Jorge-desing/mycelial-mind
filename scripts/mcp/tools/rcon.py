"""RCON command execution and live server state MCP tools."""

from __future__ import annotations

import asyncio
import re
import socket
import sys
from typing import Any

import server as _s

__all__ = [
    "_rcon_command_sync",
    "_rcon_batch_sync",
    "rcon_command",
    "run_rcon_batch",
    "run_rcon_verify_suite",
    "get_live_hive_status",
    "get_live_mind_status",
    "get_live_epigenetics_status",
    "get_live_colony_status",
    "run_live_verify_scenario",
]


def _rcon_command_sync(
    command: str,
    host: str,
    port: int,
    password: str,
    timeout_secs: float = 10.0,
) -> dict[str, Any]:
    from scripts.rcon_verify import recv_packet, send_packet

    try:
        with socket.create_connection((host, port), timeout=timeout_secs) as sock:
            send_packet(sock, 1, 3, password)
            rid, _, _ = recv_packet(sock)
            if rid == -1:
                return {"ok": False, "error": "RCON authentication failed"}
            send_packet(sock, 2, 2, command)
            _, _, body = recv_packet(sock)
            return {"ok": True, "command": command, "response": body}
    except (OSError, EOFError, ValueError) as exc:
        return {"ok": False, "command": command, "error": str(exc)}


def _rcon_batch_sync(
    commands: list[str],
    host: str,
    port: int,
    password: str,
    timeout_secs: float = 15.0,
) -> dict[str, Any]:
    from scripts.rcon_verify import recv_packet, send_packet

    results: list[dict[str, str]] = []
    try:
        with socket.create_connection((host, port), timeout=timeout_secs) as sock:
            send_packet(sock, 1, 3, password)
            rid, _, _ = recv_packet(sock)
            if rid == -1:
                return {"ok": False, "error": "RCON authentication failed", "results": results}
            for idx, cmd in enumerate(commands, start=2):
                send_packet(sock, idx, 2, cmd)
                _, _, body = recv_packet(sock)
                results.append({"command": cmd, "response": body})
        return {"ok": True, "count": len(results), "results": results}
    except (OSError, EOFError, ValueError) as exc:
        return {"ok": False, "error": str(exc), "results": results}


@_s._tool(tags={"rcon"})
async def rcon_command(
    command: str,
    host: str = "127.0.0.1",
    port: int = 25575,
    password: str = "mycelialtest",
    timeout_secs: float = 10.0,
) -> dict[str, Any]:
    """Send a single RCON command to a running local Minecraft dev/smoke server."""
    return await asyncio.to_thread(_s._rcon_command_sync, command, host, port, password, timeout_secs)


@_s._tool(tags={"rcon"})
async def run_rcon_batch(
    commands: list[str],
    host: str = "127.0.0.1",
    port: int = 25575,
    password: str = "mycelialtest",
    timeout_secs: float = 15.0,
) -> dict[str, Any]:
    """Send multiple RCON commands over a single authenticated TCP session."""
    if not commands:
        return {"ok": True, "count": 0, "results": []}
    return await asyncio.to_thread(_s._rcon_batch_sync, commands, host, port, password, timeout_secs)


@_s._tool(tags={"rcon", "diagnostics"})
async def run_rcon_verify_suite(
    host: str = "127.0.0.1",
    port: int = 25575,
    password: str = "mycelialtest",
    include_worldgen_audit: bool = False,
    worldgen_audit_radius: int = 8,
    timeout_secs: int = 120,
) -> dict[str, Any]:
    """Run scripts/rcon_verify.py (mycelial status + mycelial verify all + optional worldgen audit + stop)."""
    cmd = [sys.executable, "scripts/rcon_verify.py", host, str(port), password]
    if include_worldgen_audit:
        cmd.extend(["--worldgen-audit", "--worldgen-radius", str(worldgen_audit_radius)])
    return await _s._run_subprocess_async(
        cmd,
        timeout_secs=timeout_secs,
        tail_lines=100,
    )


@_s._tool(tags={"rcon", "hive", "lifecycle"})
async def get_live_hive_status(
    host: str = "127.0.0.1",
    port: int = 25575,
    password: str = "mycelialtest",
) -> dict[str, Any]:
    """Run '/mycelial status' via RCON and parse threat, tier, milestone, zone, traits, synergies, links, nearest node, breach, and remission."""
    res = await _s.rcon_command("mycelial status", host=host, port=port, password=password)
    if not res.get("ok"):
        return res
    return {"ok": True, **_s._parse_hive_status_output(str(res.get("response", "")))}


@_s._tool(tags={"rcon", "hive", "lifecycle", "diagnostics"})
async def get_live_mind_status(
    host: str = "127.0.0.1",
    port: int = 25575,
    password: str = "mycelialtest",
    include_ai_perf: bool = True,
    timeout_secs: float = 10.0,
) -> dict[str, Any]:
    """Run '/mycelial mind status' (and optional '/mycelial ai perf') via RCON for HiveMind 5.0 & HTN 2.0 telemetry."""
    mind_res = await _s.rcon_command(
        "mycelial mind status",
        host=host,
        port=port,
        password=password,
        timeout_secs=timeout_secs,
    )
    if not mind_res.get("ok"):
        return mind_res
    out: dict[str, Any] = {
        "ok": True,
        "mind": _s._parse_mind_status_output(str(mind_res.get("response", ""))),
    }
    if include_ai_perf:
        perf_res = await _s.rcon_command(
            "mycelial ai perf",
            host=host,
            port=port,
            password=password,
            timeout_secs=timeout_secs,
        )
        if perf_res.get("ok"):
            out["ai_perf"] = _s._parse_ai_perf_output(str(perf_res.get("response", "")))
        else:
            out["ai_perf"] = {"ok": False, "error": perf_res.get("error", "RCON ai perf failed")}
    return out


@_s._tool(tags={"rcon", "hive", "lifecycle", "diagnostics"})
async def get_live_epigenetics_status(
    host: str = "127.0.0.1",
    port: int = 25575,
    password: str = "mycelialtest",
    include_assimilation: bool = True,
    timeout_secs: float = 10.0,
) -> dict[str, Any]:
    """Run '/mycelial epigenetics status' (and optional '/mycelial assimilation status') via RCON."""
    epi_res = await _s.rcon_command(
        "mycelial epigenetics status",
        host=host,
        port=port,
        password=password,
        timeout_secs=timeout_secs,
    )
    if not epi_res.get("ok"):
        return epi_res
    out: dict[str, Any] = {
        "ok": True,
        "epigenetics": _s._parse_epigenetics_status_output(str(epi_res.get("response", ""))),
    }
    if include_assimilation:
        assim_res = await _s.rcon_command(
            "mycelial assimilation status",
            host=host,
            port=port,
            password=password,
            timeout_secs=timeout_secs,
        )
        if assim_res.get("ok"):
            out["assimilation"] = _s._parse_assimilation_status_output(str(assim_res.get("response", "")))
        else:
            out["assimilation"] = {"ok": False, "error": assim_res.get("error", "RCON assimilation status failed")}
    return out


@_s._tool(tags={"rcon", "hive", "lifecycle"})
async def get_live_colony_status(
    host: str = "127.0.0.1",
    port: int = 25575,
    password: str = "mycelialtest",
    include_cycle: bool = True,
    timeout_secs: float = 10.0,
) -> dict[str, Any]:
    """Run '/mycelial colony status' (and optional '/mycelial cycle status') via RCON and return parsed telemetry."""
    col_res = await _s.rcon_command("mycelial colony status", host=host, port=port, password=password, timeout_secs=timeout_secs)
    if not col_res.get("ok"):
        return col_res
    out: dict[str, Any] = {
        "ok": True,
        "colony": _s._parse_colony_status_output(str(col_res.get("response", ""))),
    }
    if include_cycle:
        cyc_res = await _s.rcon_command("mycelial cycle status", host=host, port=port, password=password, timeout_secs=timeout_secs)
        if cyc_res.get("ok"):
            out["cycle"] = _s._parse_cycle_status_output(str(cyc_res.get("response", "")))
        else:
            out["cycle"] = {"ok": False, "error": cyc_res.get("error", "RCON cycle status failed")}
    return out


@_s._tool(tags={"rcon", "diagnostics", "lifecycle"})
async def run_live_verify_scenario(
    scenario: str = "all",
    host: str = "127.0.0.1",
    port: int = 25575,
    password: str = "mycelialtest",
    timeout_secs: float = 30.0,
) -> dict[str, Any]:
    """Run '/mycelial verify <scenario>' via RCON and return structured pass/fail status."""
    if not re.fullmatch(r"[a-z0-9_]+", scenario):
        return {"ok": False, "scenario": scenario, "error": "Invalid scenario name"}
    res = await _s.rcon_command(f"mycelial verify {scenario}", host=host, port=port, password=password, timeout_secs=timeout_secs)
    if not res.get("ok"):
        return res
    raw = str(res.get("response", ""))
    passed = ("PASSED" in raw or "PASS" in raw) and ("FAILED" not in raw and "FAIL" not in raw)
    return {"ok": passed, "scenario": scenario, "passed": passed, "raw": raw}
