"""Isolated smoke server, live session lifecycle, scenario orchestration, and report comparison MCP tools."""

from __future__ import annotations

import asyncio
import contextlib
import json
import os
import re
import subprocess
import time
import uuid
from pathlib import Path
from typing import Any

import server as _s

__all__ = [
    "_LIVE_SCENARIO_PRESETS",
    "_stop_smoke_session",
    "_stop_live_session",
    "start_smoke_server",
    "smoke_server_status",
    "stop_smoke_server",
    "start_live_session",
    "stop_live_session",
    "run_live_scenario",
    "get_latest_live_report",
    "compare_live_reports",
]


@_s._tool(tags={"lifecycle", "rcon", "diagnostics"})
async def start_smoke_server(
    world_type: str = "flat",
    rcon_port: int = 0,
    server_port: int = 0,
    enable_diagnostics: bool = False,
    timeout_secs: int = 120,
    gradle_home: str = "auto",
    gradle_user_home: str = "",
) -> dict[str, Any]:
    """Start an isolated headless smoke server under artifacts/diagnostics/ with RCON enabled (and optional -Pdiagnostics)."""
    if any(not isinstance(port, int) or not 0 <= port <= 65535 for port in (rcon_port, server_port)):
        return {"ok": False, "stage": "validation", "error": "Ports must be between 0 and 65535"}
    if rcon_port and rcon_port == server_port:
        return {"ok": False, "stage": "validation", "error": "RCON and server ports must differ"}
    try:
        mode = _s._normalize_gradle_home_mode(gradle_home)
    except ValueError as exc:
        return {"ok": False, "stage": "validation", "error": str(exc)}

    custom_home = None
    if gradle_user_home:
        custom_home = Path(gradle_user_home)
        if not custom_home.is_absolute():
            custom_home = _s.REPO_ROOT / custom_home
        custom_home = custom_home.resolve()
        diagnostics_root = (_s.REPO_ROOT / "artifacts" / "diagnostics").resolve()
        if not custom_home.is_relative_to(diagnostics_root) or not custom_home.is_dir():
            return {"ok": False, "stage": "validation", "error": "Gradle user home must be an existing directory under artifacts/diagnostics"}
        if mode != "local":
            return {"ok": False, "stage": "validation", "error": "A custom Gradle user home requires gradle_home=local"}

    session_id = f"live-{uuid.uuid4().hex[:8]}"
    run_dir = _s.REPO_ROOT / "artifacts" / "diagnostics" / f"live-smoke-{session_id}"
    run_dir.mkdir(parents=True, exist_ok=True)
    r_port = rcon_port or _s._find_free_port()
    while server_port and not rcon_port and r_port == server_port:
        r_port = _s._find_free_port()
    s_port = server_port or _s._find_free_port()
    while s_port == r_port:
        s_port = _s._find_free_port()
    password = f"mycelial-{uuid.uuid4().hex[:6]}"
    (run_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    props = [
        "server-ip=127.0.0.1",
        f"server-port={s_port}",
        "enable-rcon=true",
        f"rcon.port={r_port}",
        f"rcon.password={password}",
        "online-mode=false",
        "allow-nether=false",
        "spawn-protection=0",
        "max-tick-time=-1",
        "view-distance=2",
        "simulation-distance=2",
    ]
    if world_type == "flat":
        props.append(
            'generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}]}'
        )
        props.append("level-type=minecraft\\:flat")
    (run_dir / "server.properties").write_text("\n".join(props) + "\n", encoding="utf-8")

    log_file = run_dir / "bridge-server.log"
    log_fh = log_file.open("w+b")
    env_gradle_home = os.environ.get("GRADLE_USER_HOME", "").rstrip("\\/")
    init_local = mode == "local"
    init_global = mode == "global"
    using_local_home = init_local or (mode == "auto" and env_gradle_home.endswith(".gradle-user-home"))
    local_gradle_home = _s.REPO_ROOT / ".gradle-user-home"

    def _build_smoke_cmd(force_offline: bool, avoid_windows_root_tls: bool = False) -> list[str]:
        smoke_cmd = [
            "cmd.exe",
            "/c",
            "gradlew.bat",
            "runSmokeServer",
            f"-PsmokeRunDirectory={run_dir}",
            "--max-workers=1",
        ]
        if custom_home is not None:
            smoke_cmd.append(f"--gradle-user-home={custom_home}")
        if avoid_windows_root_tls:
            smoke_cmd.extend(["--no-daemon", "-Djavax.net.ssl.trustStoreType=JKS"])
        if force_offline:
            smoke_cmd.append("--offline")
        if enable_diagnostics:
            smoke_cmd.append("-Pdiagnostics")
        return smoke_cmd

    fallback_applied = False
    tls_fallback_applied = False
    offline_global_fallback_applied = False
    retry_force_local = init_local
    retry_force_global = init_global
    retry_offline = using_local_home
    retry_avoid_tls = False
    used_gradle_home = (str(local_gradle_home) if init_local else (env_gradle_home if not init_global else None)) or None
    deadline = time.monotonic() + timeout_secs
    ready = False
    proc: subprocess.Popen[bytes] | None = None
    sess: dict[str, Any] = {}
    try:
        # Lock, TLS, and offline-global fallbacks may trigger sequentially across retries.
        for attempt in range(3):
            attempt_cmd = _build_smoke_cmd(
                force_offline=retry_offline,
                avoid_windows_root_tls=retry_avoid_tls,
            )
            attempt_env = _s._build_gradle_env(
                _s.REPO_ROOT,
                force_local_home=retry_force_local,
                force_global_home=retry_force_global,
                avoid_windows_root_tls=retry_avoid_tls,
            )
            try:
                proc = _s.subprocess.Popen(
                    attempt_cmd,
                    cwd=str(_s.REPO_ROOT),
                    env=attempt_env,
                    stdin=subprocess.DEVNULL,
                    stdout=log_fh,
                    stderr=subprocess.STDOUT,
                    creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
                )
            except OSError as exc:
                log_fh.close()
                if attempt > 0:
                    _s._LIVE_SESSIONS.pop(session_id, None)
                return {
                    "ok": False,
                    "session_id": session_id,
                    "stage": "launch",
                    "log_path": log_file.relative_to(_s.REPO_ROOT).as_posix(),
                    "log_tail": "",
                    "error": f"Failed to launch smoke server: {exc}",
                }

            if attempt == 0:
                sess = {
                    "session_id": session_id,
                    "server_proc": proc,
                    "log_fh": log_fh,
                    "log_path": log_file.relative_to(_s.REPO_ROOT).as_posix(),
                    "run_dir": run_dir,
                    "rcon_port": r_port,
                    "server_port": s_port,
                    "rcon_password": password,
                    "started_at": time.monotonic(),
                    "client_name": None,
                    "mct_home": "",
                }
                _s._LIVE_SESSIONS[session_id] = sess
                used_gradle_home = str(custom_home) if custom_home else (attempt_env.get("GRADLE_USER_HOME") or used_gradle_home)
            else:
                sess["server_proc"] = proc
                used_gradle_home = str(custom_home) if custom_home else (attempt_env.get("GRADLE_USER_HOME") or (None if retry_force_global else used_gradle_home))

            while time.monotonic() < deadline:
                if proc.poll() is not None:
                    break
                text = log_file.read_text(encoding="utf-8", errors="replace")
                if "RCON running on" in text:
                    remaining = deadline - time.monotonic()
                    if remaining > 0:
                        result = await asyncio.to_thread(
                            _s._rcon_command_sync,
                            "list",
                            "127.0.0.1",
                            r_port,
                            password,
                            min(remaining, 2.0),
                        )
                        if result.get("ok"):
                            ready = True
                            break
                await asyncio.sleep(min(0.5, max(0, deadline - time.monotonic())))

            if ready:
                break
            text = log_file.read_text(encoding="utf-8", errors="replace")
            hit_lock = (
                attempt < 2
                and proc.poll() is not None
                and not retry_force_local
                and not retry_force_global
                and not (mode == "auto" and env_gradle_home.endswith(".gradle-user-home"))
                and mode != "global"
                and local_gradle_home.is_dir()
                and _s._is_gradle_wrapper_lock_error({"ok": False, "stdout_tail": text, "stderr_tail": ""})
            )
            hit_tls = (
                attempt < 2
                and proc.poll() is not None
                and _s._is_gradle_tls_truststore_error({"ok": False, "stdout_tail": text, "stderr_tail": ""})
            )
            currently_local = retry_force_local or (mode == "auto" and env_gradle_home.endswith(".gradle-user-home"))
            hit_offline_miss = (
                attempt < 2
                and proc.poll() is not None
                and currently_local
                and mode == "auto"
                and _s._is_gradle_offline_cache_miss({"ok": False, "stdout_tail": text, "stderr_tail": ""})
            )
            if not (hit_lock or hit_tls or hit_offline_miss):
                break
            if hit_lock:
                retry_force_local = True
                retry_force_global = False
                retry_offline = True
                fallback_applied = True
                _s._FALLBACK_STATS["gradle_home_lock"] += 1
            if hit_offline_miss:
                retry_force_global = True
                retry_force_local = False
                retry_offline = False
                offline_global_fallback_applied = True
                _s._FALLBACK_STATS["gradle_offline_global"] += 1
            if hit_tls:
                retry_avoid_tls = True
                tls_fallback_applied = True
                _s._FALLBACK_STATS["gradle_tls_jks"] += 1
            log_fh.write(
                f"\n[bridge] Retrying runSmokeServer (lock_fallback={hit_lock}, tls_fallback={hit_tls}, offline_global_fallback={hit_offline_miss})\n".encode("utf-8")
            )
            log_fh.flush()
    except asyncio.CancelledError:
        await asyncio.shield(_s.stop_smoke_server(session_id=session_id))
        raise

    assert proc is not None
    if not ready:
        if proc.poll() is None:
            await asyncio.to_thread(_s._kill_process_tree, proc)
        if proc.poll() is not None:
            log_fh.close()
            _s._LIVE_SESSIONS.pop(session_id, None)
        tail = "\n".join(log_file.read_text(encoding="utf-8", errors="replace").splitlines()[-40:]).replace(password, "[redacted]")[-8192:]
        return {
            "ok": False,
            "session_id": session_id,
            "stage": "readiness",
            "error": "Smoke server failed to reach RCON ready",
            "log_path": sess["log_path"],
            "log_tail": tail,
            "running": proc.poll() is None,
        }

    out: dict[str, Any] = {
        "ok": True,
        "session_id": session_id,
        "server_pid": proc.pid,
        "server_port": s_port,
        "rcon_port": r_port,
        "rcon_password": password,
        "log_path": sess["log_path"],
        "gradle_home_mode": mode,
        "gradle_home_fallback": fallback_applied,
        "gradle_tls_fallback": tls_fallback_applied,
        "gradle_offline_global_fallback": offline_global_fallback_applied,
    }
    if used_gradle_home:
        out["gradle_user_home"] = used_gradle_home
    return out


@_s._tool(tags={"lifecycle", "diagnostics"})
def smoke_server_status(session_id: str = "") -> dict[str, Any]:
    """Inspect active bridge-owned smoke server sessions (PID, ports, liveness, uptime)."""
    if session_id:
        sess = _s._LIVE_SESSIONS.get(session_id)
        if not sess:
            return {"ok": False, "exists": False, "session_id": session_id, "active_sessions": sorted(_s._LIVE_SESSIONS)}
        proc = sess["server_proc"]
        return {
            "ok": True,
            "exists": True,
            "session_id": session_id,
            "running": proc.poll() is None,
            "server_pid": proc.pid,
            "server_port": sess["server_port"],
            "rcon_port": sess["rcon_port"],
            "client_name": sess.get("client_name"),
            "uptime_secs": round(time.monotonic() - sess["started_at"], 1),
            "log_path": sess["log_path"],
        }
    return {
        "ok": True,
        "count": len(_s._LIVE_SESSIONS),
        "sessions": [
            {
                "session_id": sid,
                "running": s["server_proc"].poll() is None,
                "server_pid": s["server_proc"].pid,
                "server_port": s["server_port"],
                "rcon_port": s["rcon_port"],
                "client_name": s.get("client_name"),
            }
            for sid, s in sorted(_s._LIVE_SESSIONS.items())
        ],
    }


@_s._tool(tags={"lifecycle", "rcon"})
async def stop_smoke_server(session_id: str = "", cleanup_dir: bool = False) -> dict[str, Any]:
    """Gracefully stop a bridge-owned smoke server via RCON 'stop' (with process-tree kill fallback)."""
    sid = session_id or (next(iter(_s._LIVE_SESSIONS)) if len(_s._LIVE_SESSIONS) == 1 else "")
    sess = _s._LIVE_SESSIONS.get(sid)
    if not sess:
        return {"ok": False, "error": f"Session not found: '{session_id}'", "active_sessions": sorted(_s._LIVE_SESSIONS)}
    task = sess.get("stop_task")
    if task is None or task.done():
        task = asyncio.create_task(_stop_smoke_session(sid, sess, cleanup_dir))
        sess["stop_task"] = task
    return await asyncio.shield(task)


async def _stop_smoke_session(sid: str, sess: dict[str, Any], cleanup_dir: bool) -> dict[str, Any]:
    proc = sess["server_proc"]
    graceful = False
    if proc.poll() is None:
        try:
            result = await _s.rcon_command("stop", host="127.0.0.1", port=sess["rcon_port"], password=sess["rcon_password"])
        except Exception:
            result = {"ok": False}
        try:
            await asyncio.to_thread(proc.wait, 25)
            graceful = bool(result.get("ok"))
        except subprocess.TimeoutExpired:
            await asyncio.to_thread(_s._kill_process_tree, proc)
    if proc.poll() is None:
        return {"ok": False, "session_id": sid, "error": "Server process still running", "graceful_rcon_stop": False, "cleaned_dir": False}
    try:
        sess["log_fh"].close()
    except OSError:
        pass
    cleaned = False
    error = ""
    if cleanup_dir:
        try:
            _s.shutil.rmtree(sess["run_dir"])
            cleaned = True
        except OSError as exc:
            error = str(exc)
    if not error:
        _s._LIVE_SESSIONS.pop(sid, None)
    return {"ok": not error, "session_id": sid, "graceful_rcon_stop": graceful, "cleaned_dir": cleaned, **({"error": error} if error else {})}


@_s._tool(tags={"lifecycle", "mcpilot", "rcon"})
async def start_live_session(
    client_name: str = "mycelial-1211",
    mct_home: str = "",
    world_type: str = "flat",
    enable_diagnostics: bool = False,
    launch_client: bool = True,
    timeout_secs: int = 120,
    gradle_home: str = "auto",
) -> dict[str, Any]:
    """Coordinate an isolated smoke server + optional MC Pilot client launch in a single session."""
    srv = await _s.start_smoke_server(
        world_type=world_type,
        enable_diagnostics=enable_diagnostics,
        timeout_secs=timeout_secs,
        gradle_home=gradle_home,
    )
    if not srv.get("ok"):
        return srv
    sid = srv["session_id"]
    client_res: dict[str, Any] | None = None
    if launch_client:
        try:
            client_res = await _s.mcpilot_command(["client", "launch", client_name, "--no-server"], mct_home=mct_home, timeout_secs=120)
        except asyncio.CancelledError:
            try:
                with contextlib.suppress(Exception):
                    await asyncio.shield(_s.stop_mcpilot_client(client_name=client_name, mct_home=mct_home))
            finally:
                await asyncio.shield(_s.stop_smoke_server(session_id=sid))
            raise
        if not client_res.get("ok"):
            cleanup = await _s.stop_smoke_server(session_id=sid)
            log_path = _s.REPO_ROOT / srv["log_path"]
            try:
                tail = "\n".join(log_path.read_text(encoding="utf-8", errors="replace").splitlines()[-40:])
            except OSError:
                tail = ""
            return {
                "ok": False,
                "session_id": sid,
                "error": "MC Pilot client launch failed",
                "stage": "client_launch",
                "log_path": srv["log_path"],
                "log_tail": tail.replace(srv["rcon_password"], "[redacted]")[-8192:],
                "server": {key: value for key, value in srv.items() if key != "rcon_password"},
                "client": client_res,
                "cleanup": cleanup,
            }
        if sid in _s._LIVE_SESSIONS:
            _s._LIVE_SESSIONS[sid]["client_name"] = client_name
            _s._LIVE_SESSIONS[sid]["mct_home"] = mct_home
    return {
        "ok": True,
        "session_id": sid,
        "server": srv,
        "client": client_res,
    }


@_s._tool(tags={"lifecycle", "mcpilot", "rcon"})
async def stop_live_session(session_id: str = "", cleanup_dir: bool = False) -> dict[str, Any]:
    """Stop both the MC Pilot client (if launched by this session) and the isolated smoke server."""
    sid = session_id or (next(iter(_s._LIVE_SESSIONS)) if len(_s._LIVE_SESSIONS) == 1 else "")
    sess = _s._LIVE_SESSIONS.get(sid)
    if not sess:
        return {"ok": False, "error": f"Session not found: '{session_id}'", "active_sessions": sorted(_s._LIVE_SESSIONS)}
    task = sess.get("live_stop_task")
    if task is None or task.done():
        task = asyncio.create_task(_stop_live_session(sid, sess, cleanup_dir))
        sess["live_stop_task"] = task
    return await asyncio.shield(task)


async def _stop_live_session(sid: str, sess: dict[str, Any], cleanup_dir: bool) -> dict[str, Any]:
    client_res: dict[str, Any] | None = None
    if sess.get("client_name"):
        try:
            client_res = await _s.stop_mcpilot_client(client_name=sess["client_name"], mct_home=sess.get("mct_home", ""))
        except Exception as exc:
            client_res = {"ok": False, "error": str(exc)}
    srv_res = await _s.stop_smoke_server(session_id=sid, cleanup_dir=cleanup_dir)
    return {
        "ok": bool(srv_res.get("ok", False) and (client_res.get("ok", False) if client_res is not None else True)),
        "session_id": sid,
        "client_stop": client_res,
        "server_stop": srv_res,
    }


_LIVE_SCENARIO_PRESETS: dict[str, list[str]] = {
    "progression_ramp": [
        "mycelial reset",
        "mycelial stimulus MELEE 120",
        "mycelial status",
        "mycelial stimulus FIRE 120",
        "mycelial status",
        "mycelial stimulus PROJECTILE 150",
        "mycelial status",
    ],
    "swarm_load": [
        "mycelial verify hive_ai",
        "mycelial verify tactical_ai",
        "mycelial verify chimera",
        "mycelial status",
    ],
    "diplomacy_and_memory": [
        "mycelial diplomacy AMBER 40",
        "mycelial schism CRIMSON",
        "mycelial habits",
        "mycelial verify memory",
    ],
    "full_smoke_matrix": [
        "mycelial status",
        "mycelial verify all",
    ],
    "homeostasis_and_dimension": [
        "mycelial homeostasis status",
        "mycelial verify field_ai",
        "mycelial verify homeostasis",
        "mycelial verify dimension_progression",
        "mycelial status",
    ],
    "colony_and_dialects": [
        "mycelial colony status",
        "mycelial verify colony",
        "mycelial status",
    ],
    "cycles_and_endgame": [
        "mycelial cycle status",
        "mycelial verify cycles",
        "mycelial verify dimension_progression",
        "mycelial status",
    ],
    "sinkhole_and_worldgen": [
        "mycelial verify sinkhole",
        "mycelial verify worldgen",
        "mycelial status",
    ],
    "audio_and_ai": [
        "mycelial audio status",
        "mycelial ai",
        "mycelial verify hive_ai",
        "mycelial verify hyphal_siege",
        "mycelial status",
    ],
    "hive_cognitive_and_htn": [
        "mycelial mind status",
        "mycelial mind predict",
        "mycelial mind campaign",
        "mycelial ai perf",
        "mycelial ai htn",
        "mycelial ai squad",
        "mycelial status",
    ],
    "epigenetics_and_assimilation": [
        "mycelial epigenetics status",
        "mycelial assimilation status",
        "mycelial verify epigenetics",
        "mycelial verify assimilation",
        "mycelial status",
    ],
    "expedition_and_anchors": [
        "mycelial expedition status",
        "mycelial expedition anchors",
        "mycelial query threat",
        "mycelial status",
    ],
}


@_s._tool(tags={"lifecycle", "rcon", "diagnostics"})
async def run_live_scenario(
    preset: str = "progression_ramp",
    custom_commands: list[str] | None = None,
    session_id: str = "",
    rcon_port: int = 0,
    rcon_password: str = "mycelialtest",
    enable_diagnostics: bool = False,
    capture_perf: bool = False,
    jfr_duration_secs: int = 10,
    capture_screenshot: bool = False,
    client_name: str = "mycelial-1211",
    mct_home: str = "",
) -> dict[str, Any]:
    """Run a live RCON scenario preset (or custom commands), optionally collect spark/JFR + screenshot, and save JSON report."""
    if preset == "custom":
        commands = list(custom_commands or [])
        if not commands:
            return {"ok": False, "error": "custom_commands required when preset='custom'"}
    elif preset in _LIVE_SCENARIO_PRESETS:
        commands = list(_LIVE_SCENARIO_PRESETS[preset])
    else:
        return {"ok": False, "error": f"Unknown preset '{preset}'. Expected: {sorted(_LIVE_SCENARIO_PRESETS)} or 'custom'"}

    if session_id and session_id not in _s._LIVE_SESSIONS:
        return {
            "ok": False,
            "error": f"Unknown session_id '{session_id}'",
            "active_sessions": sorted(_s._LIVE_SESSIONS),
        }

    started = time.monotonic()
    run_id = f"{preset}-{time.strftime('%Y%m%d-%H%M%S')}-{uuid.uuid4().hex[:4]}"
    auto_started_sid = ""
    active_port = rcon_port
    active_pass = rcon_password
    active_client = ""

    if session_id:
        sess = _s._LIVE_SESSIONS[session_id]
        active_port = sess["rcon_port"]
        active_pass = sess["rcon_password"]
        active_client = sess.get("client_name") or ""
    elif active_port == 0:
        launch_cli = capture_screenshot or (capture_perf and enable_diagnostics)
        started_sess = await _s.start_live_session(
            client_name=client_name,
            mct_home=mct_home,
            enable_diagnostics=enable_diagnostics,
            launch_client=launch_cli,
        )
        if not started_sess.get("ok"):
            return {"ok": False, "run_id": run_id, "error": "Failed to start ephemeral live session", "detail": started_sess}
        auto_started_sid = started_sess["session_id"]
        active_port = started_sess["server"]["rcon_port"]
        active_pass = started_sess["server"]["rcon_password"]
        active_client = client_name if launch_cli else ""

    try:
        jfr_dur = max(10, min(3600, int(jfr_duration_secs)))
        jfr_pid: int | None = None
        jfr_jvms_count = 0
        jfr_jvms_ok = False
        jfr_start_res: dict[str, Any] | None = None
        jfr_abs_path = ""
        if capture_perf and not active_client:
            jvms = await _s.list_java_processes()
            jfr_jvms_ok = bool(jvms.get("ok", False))
            jfr_jvms_count = int(jvms.get("count", 0))
            jfr_pid = _s._pick_minecraft_jvm_pid(jvms.get("processes", []))
            if jfr_pid is not None:
                jfr_start_res = await _s.run_jfr(process_id=jfr_pid, action="Start", duration_seconds=jfr_dur)
                if jfr_start_res.get("ok"):
                    m_jfr = re.search(r"JFR output path:\s*(.+\.jfr)", str(jfr_start_res.get("stdout_tail", "")))
                    if m_jfr:
                        jfr_abs_path = m_jfr.group(1).strip()

        batch_res = await _s.run_rcon_batch(commands, port=active_port, password=active_pass)
        hive_status = await _s.get_live_hive_status(port=active_port, password=active_pass)

        perf_data: dict[str, Any] | None = None
        if capture_perf:
            if active_client:
                perf_data = {"source": "spark", **(await _s.collect_spark_tps(client_name=active_client, mct_home=mct_home))}
            elif jfr_pid is None:
                perf_data = {
                    "source": "jfr_fallback",
                    "ok": jfr_jvms_ok,
                    "jfr_recorded": False,
                    "pid": None,
                    "jvms_count": jfr_jvms_count,
                }
            else:
                jfr_recorded = False
                rel_jfr = ""
                summary_ok = False
                summary_tail = ""
                if jfr_start_res and jfr_start_res.get("ok"):
                    await _s.run_jfr(process_id=jfr_pid, action="Stop", duration_seconds=jfr_dur)
                    if jfr_abs_path:
                        jfr_file = Path(jfr_abs_path)
                        if jfr_file.is_file():
                            try:
                                rel_jfr = jfr_file.resolve().relative_to(_s.REPO_ROOT.resolve()).as_posix()
                            except ValueError:
                                rel_jfr = ""
                            if rel_jfr:
                                jfr_sum = await _s.summarize_jfr(rel_jfr)
                                summary_ok = bool(jfr_sum.get("ok", False))
                                summary_tail = str(jfr_sum.get("stdout_tail", ""))[-1000:]
                                jfr_recorded = summary_ok
                perf_data = {
                    "source": "jfr_fallback",
                    "ok": jfr_recorded,
                    "jfr_recorded": jfr_recorded,
                    "pid": jfr_pid,
                    "jfr_path": rel_jfr,
                    "summary_ok": summary_ok,
                    "summary_tail": summary_tail,
                    "jvms_count": jfr_jvms_count,
                }

        shot_data: dict[str, Any] | None = None
        if capture_screenshot and active_client:
            shot_data = await _s.capture_mcpilot_screenshot(
                client_name=active_client,
                output_path=f"artifacts/diagnostics/live-reports/{run_id}.png",
                mct_home=mct_home,
            )

        failed_steps = [
            r for r in batch_res.get("results", [])
            if "FAIL" in r.get("response", "") or "ERROR" in r.get("response", "")
        ]
        report: dict[str, Any] = {
            "ok": bool(batch_res.get("ok")) and not failed_steps,
            "run_id": run_id,
            "preset": preset,
            "duration_secs": round(time.monotonic() - started, 2),
            "commands_run": len(batch_res.get("results", [])),
            "failed_steps": failed_steps,
            "hive_status": hive_status,
            "perf": perf_data,
            "screenshot": shot_data,
            "results": batch_res.get("results", []),
        }
        reports_dir = _s.REPO_ROOT / "artifacts" / "diagnostics" / "live-reports"
        reports_dir.mkdir(parents=True, exist_ok=True)
        run_path = reports_dir / f"{run_id}.json"
        latest_path = reports_dir / "live-report-latest.json"
        serialized = json.dumps(report, indent=2)
        run_path.write_text(serialized, encoding="utf-8")
        latest_path.write_text(serialized, encoding="utf-8")
        report["report_path"] = run_path.relative_to(_s.REPO_ROOT).as_posix()
        return report
    finally:
        if auto_started_sid:
            await _s.stop_live_session(session_id=auto_started_sid, cleanup_dir=True)


@_s._tool(tags={"diagnostics", "reports"})
def get_latest_live_report() -> dict[str, Any]:
    """Read artifacts/diagnostics/live-reports/live-report-latest.json."""
    latest = _s.REPO_ROOT / "artifacts" / "diagnostics" / "live-reports" / "live-report-latest.json"
    if not latest.is_file():
        return {"exists": False, "path": "artifacts/diagnostics/live-reports/live-report-latest.json"}
    try:
        data = json.loads(latest.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        return {"exists": True, "ok": False, "error": str(exc)}
    return {"exists": True, "ok": bool(data.get("ok", True)), "path": latest.relative_to(_s.REPO_ROOT).as_posix(), "report": data}


@_s._tool(tags={"diagnostics", "reports"})
def compare_live_reports(before_path: str, after_path: str) -> dict[str, Any]:
    """Compare two live scenario JSON reports (deltas in duration, hive threat, spark TPS/MSPT, and screenshot SSIM)."""
    b_file = _s._resolve_repo_path(before_path)
    a_file = _s._resolve_repo_path(after_path)
    if not b_file.is_file() or not a_file.is_file():
        return {"ok": False, "error": f"Report file missing: before={b_file.is_file()}, after={a_file.is_file()}"}
    try:
        b = json.loads(b_file.read_text(encoding="utf-8"))
        a = json.loads(a_file.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        return {"ok": False, "error": str(exc)}

    deltas: dict[str, Any] = {
        "ok_before": b.get("ok"),
        "ok_after": a.get("ok"),
        "duration_delta_secs": round(float(a.get("duration_secs", 0)) - float(b.get("duration_secs", 0)), 2),
        "failed_steps_delta": len(a.get("failed_steps", [])) - len(b.get("failed_steps", [])),
    }
    b_hive, a_hive = b.get("hive_status") or {}, a.get("hive_status") or {}
    if b_hive.get("threat_pct") is not None and a_hive.get("threat_pct") is not None:
        deltas["threat_pct_delta"] = round(a_hive["threat_pct"] - b_hive["threat_pct"], 2)

    b_perf, a_perf = b.get("perf") or {}, a.get("perf") or {}
    for k in ("tps_10s", "mspt_med", "mspt_p95"):
        if b_perf.get(k) is not None and a_perf.get(k) is not None:
            deltas[f"{k}_delta"] = round(float(a_perf[k]) - float(b_perf[k]), 3)

    b_shot = (b.get("screenshot") or {}).get("path")
    a_shot = (a.get("screenshot") or {}).get("path")
    if b_shot and a_shot:
        vis = _s.check_visual_regression(baseline_path=b_shot, current_path=a_shot)
        if "ssim" in vis:
            deltas["screenshot_ssim"] = vis["ssim"]
            deltas["screenshot_phash_dist"] = vis.get("phash_hamming_distance")

    return {"ok": True, "before": before_path, "after": after_path, "deltas": deltas}
