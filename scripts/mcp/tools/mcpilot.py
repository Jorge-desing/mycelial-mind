"""MC Pilot client lifecycle, spark chat TPS, and screenshot MCP tools."""

from __future__ import annotations

import asyncio
import uuid
from typing import Any

import server as _s

__all__ = [
    "mcpilot_command",
    "prepare_mcpilot_client",
    "build_mcpilot_compat",
    "install_mcpilot_compat",
    "stop_mcpilot_client",
    "collect_spark_tps",
    "capture_mcpilot_screenshot",
]


@_s._tool(tags={"mcpilot", "lifecycle"})
async def mcpilot_command(
    args: list[str],
    mct_home: str = "",
    timeout_secs: int = 120,
) -> dict[str, Any]:
    """Run scripts/Invoke-McPilot.ps1 (e.g. ['client', 'list'] or ['--client', 'mycelial-1211', 'screenshot']).

    Args:
        args: Arguments passed directly to mct.cmd via Invoke-McPilot.ps1.
        mct_home: Optional isolated MCT_HOME directory (relative to repo root or absolute).
        timeout_secs: Subprocess timeout in seconds.
    """
    return await _s._run_ps1_async("scripts/Invoke-McPilot.ps1", args, mct_home=mct_home, timeout_secs=timeout_secs)


@_s._tool(tags={"mcpilot", "lifecycle"})
async def prepare_mcpilot_client(mct_home: str = "", timeout_secs: int = 240) -> dict[str, Any]:
    """Run scripts/Prepare-McPilotClient.ps1 to stage the mod JAR into MC Pilot."""
    return await _s._run_ps1_async("scripts/Prepare-McPilotClient.ps1", mct_home=mct_home, timeout_secs=timeout_secs)


@_s._tool(tags={"mcpilot"})
async def build_mcpilot_compat(
    source: str = "artifacts/diagnostics/mc-pilot-source",
    timeout_secs: int = 600,
) -> dict[str, Any]:
    """Run scripts/Build-McPilotCompat.ps1 to build the patched MC Pilot 0.20.2 client mod."""
    return await _s._run_ps1_async(
        "scripts/Build-McPilotCompat.ps1",
        ["-Source", source],
        timeout_secs=timeout_secs,
        tail_lines=120,
    )


@_s._tool(tags={"mcpilot"})
async def install_mcpilot_compat(
    client_name: str = "mycelial-1211",
    mct_home: str = "",
    timeout_secs: int = 120,
) -> dict[str, Any]:
    """Run scripts/Install-McPilotCompat.ps1 to install the patched MC Pilot JAR into a stopped client."""
    return await _s._run_ps1_async(
        "scripts/Install-McPilotCompat.ps1",
        ["-ClientName", client_name],
        mct_home=mct_home,
        timeout_secs=timeout_secs,
    )


@_s._tool(tags={"mcpilot", "lifecycle"})
async def stop_mcpilot_client(
    client_name: str = "mycelial-1211",
    mct_home: str = "",
    timeout_secs: int = 120,
) -> dict[str, Any]:
    """Run scripts/Stop-McPilotClient.ps1 to cleanly stop an MC Pilot client and verify port release."""
    return await _s._run_ps1_async(
        "scripts/Stop-McPilotClient.ps1",
        ["-ClientName", client_name],
        mct_home=mct_home,
        timeout_secs=timeout_secs,
    )


@_s._tool(tags={"diagnostics", "mcpilot", "lifecycle"})
async def collect_spark_tps(
    client_name: str = "mycelial-1211",
    mct_home: str = "",
    wait_secs: float = 1.5,
) -> dict[str, Any]:
    """Run 'spark tps' via MC Pilot chat command and parse TPS/MSPT/CPU from chat history."""
    send_res = await _s.mcpilot_command(
        ["--client", client_name, "chat", "command", "spark tps"],
        mct_home=mct_home,
        timeout_secs=30,
    )
    if not send_res.get("ok"):
        return {"ok": False, "error": "Failed to send spark tps command", "detail": send_res}
    await asyncio.sleep(max(0.2, wait_secs))
    hist_res = await _s.mcpilot_command(
        ["--client", client_name, "chat", "history", "--last", "16"],
        mct_home=mct_home,
        timeout_secs=30,
    )
    if not hist_res.get("ok"):
        return {"ok": False, "error": "Failed to read MC Pilot chat history", "detail": hist_res}
    raw = hist_res.get("stdout_tail", "")
    parsed = _s._parse_spark_tps_output(raw)
    parsed["raw_tail"] = raw[-1000:]
    return parsed


@_s._tool(tags={"visual", "mcpilot", "lifecycle"})
async def capture_mcpilot_screenshot(
    client_name: str = "mycelial-1211",
    output_path: str = "",
    mct_home: str = "",
) -> dict[str, Any]:
    """Capture a screenshot via MC Pilot into artifacts/diagnostics/live-reports/ and return dimensions."""
    reports_dir = _s.REPO_ROOT / "artifacts" / "diagnostics" / "live-reports"
    reports_dir.mkdir(parents=True, exist_ok=True)
    rel_out = output_path or f"artifacts/diagnostics/live-reports/shot-{uuid.uuid4().hex[:8]}.png"
    target = _s._resolve_repo_path(rel_out)
    target.parent.mkdir(parents=True, exist_ok=True)
    res = await _s.mcpilot_command(
        ["--client", client_name, "screenshot", "--output", str(target)],
        mct_home=mct_home,
        timeout_secs=45,
    )
    if not res.get("ok") or not target.is_file():
        return {"ok": False, "path": rel_out, "error": "Screenshot capture failed", "detail": res}
    from PIL import Image

    with Image.open(target) as im:
        w, h = im.size
    return {"ok": True, "path": target.relative_to(_s.REPO_ROOT).as_posix(), "width": w, "height": h}
