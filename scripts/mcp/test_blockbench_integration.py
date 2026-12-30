"""Unit tests for Blockbench Desktop MCP CodeMode integration (`scripts/mcp/tools/blockbench.py`)."""

from __future__ import annotations

import base64
import json
import os
import socket
import sys
import tempfile
import threading
import unittest
from pathlib import Path
from unittest import mock

MCP_DIR = Path(__file__).resolve().parent
if str(MCP_DIR) not in sys.path:
    sys.path.insert(0, str(MCP_DIR))

import server  # noqa: E402
from tools import blockbench as bb  # noqa: E402


class _FakeBlockbenchTcpServer:
    """Minimal loopback TCP server speaking HTTP/1.1 JSON-RPC with Windows chunked quirk."""

    def __init__(self, *, unframed_chunked: bool = True, fail_first_session: bool = False) -> None:
        self.unframed_chunked = unframed_chunked
        self.fail_first_session = fail_first_session
        self.active_sid = "sid-1"
        self.session_counter = 1
        self.requests: list[dict] = []
        self._sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        self._sock.bind(("127.0.0.1", 0))
        self._sock.listen(16)
        self._sock.settimeout(0.2)
        self.port = self._sock.getsockname()[1]
        self._stop = threading.Event()
        self._thread = threading.Thread(target=self._serve, daemon=True)

    def start(self) -> None:
        self._thread.start()

    def stop(self) -> None:
        self._stop.set()
        self._thread.join(timeout=2)
        self._sock.close()

    def _send_json(self, conn: socket.socket, status: str, obj: dict, sid: str | None = None) -> None:
        body = json.dumps(obj).encode("utf-8")
        headers = [f"HTTP/1.1 {status}", "Content-Type: application/json"]
        if sid:
            headers.append(f"Mcp-Session-Id: {sid}")
        if self.unframed_chunked:
            headers.append("Transfer-Encoding: chunked")
            payload = body
        else:
            headers.append(f"Content-Length: {len(body)}")
            payload = body
        headers.append("Connection: close")
        conn.sendall(("\r\n".join(headers) + "\r\n\r\n").encode("ascii") + payload)

    def _serve(self) -> None:
        while not self._stop.is_set():
            try:
                conn, _ = self._sock.accept()
            except socket.timeout:
                continue
            except OSError:
                break
            with conn:
                raw = b""
                while b"\r\n\r\n" not in raw:
                    chunk = conn.recv(65536)
                    if not chunk:
                        break
                    raw += chunk
                sep = raw.find(b"\r\n\r\n")
                if sep == -1:
                    continue
                head = raw[:sep].decode("latin-1")
                cl = 0
                req_sid = None
                for line in head.splitlines()[1:]:
                    low = line.lower()
                    if low.startswith("content-length:"):
                        cl = int(line.split(":", 1)[1].strip())
                    elif low.startswith("mcp-session-id:"):
                        req_sid = line.split(":", 1)[1].strip()
                body = raw[sep + 4 :]
                while len(body) < cl:
                    more = conn.recv(65536)
                    if not more:
                        break
                    body += more
                msg = json.loads(body.decode("utf-8"))
                self.requests.append(msg)
                method = msg.get("method")
                if method == "initialize":
                    self.session_counter += 1
                    self.active_sid = f"sid-{self.session_counter}"
                    self._send_json(
                        conn,
                        "200 OK",
                        {
                            "jsonrpc": "2.0",
                            "id": msg.get("id"),
                            "result": {
                                "protocolVersion": "2025-03-26",
                                "serverInfo": {"name": "Fake Blockbench MCP", "version": "1.11.0"},
                            },
                        },
                        sid=self.active_sid,
                    )
                elif method == "notifications/initialized":
                    conn.sendall(b"HTTP/1.1 202 Accepted\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                elif method == "tools/list":
                    if self.fail_first_session and req_sid == "sid-2":
                        self.fail_first_session = False
                        self._send_json(conn, "404 Not Found", {"error": "stale session"})
                        continue
                    self._send_json(
                        conn,
                        "200 OK",
                        {
                            "jsonrpc": "2.0",
                            "id": msg.get("id"),
                            "result": {
                                "tools": [
                                    {"name": "get_capabilities", "description": "Get capabilities"},
                                    {"name": "capture_app_screenshot", "description": "Capture app"},
                                ]
                            },
                        },
                    )
                elif method == "tools/call":
                    tool_name = msg.get("params", {}).get("name")
                    if tool_name == "capture_app_screenshot":
                        fake_png = base64.b64encode(
                            b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR\x00\x00\x00\x10\x00\x00\x00\x0c\x08\x06\x00\x00\x00"
                        ).decode("ascii")
                        self._send_json(
                            conn,
                            "200 OK",
                            {
                                "jsonrpc": "2.0",
                                "id": msg.get("id"),
                                "result": {"content": [{"type": "image", "data": fake_png}]},
                            },
                        )
                    else:
                        self._send_json(
                            conn,
                            "200 OK",
                            {
                                "jsonrpc": "2.0",
                                "id": msg.get("id"),
                                "result": {"content": [{"type": "text", "text": json.dumps({"ok": True})}]},
                            },
                        )


class BlockbenchIntegrationTest(unittest.TestCase):
    def test_decode_chunked_and_unframed_and_sse(self) -> None:
        self.assertEqual(bb._extract_json_rpc_payload(b'{"result":{"ok":true}}'), {"result": {"ok": True}})
        framed = b'16\r\n{"result":{"ok":true}}\r\n0\r\n\r\n'
        self.assertEqual(bb._extract_json_rpc_payload(framed), {"result": {"ok": True}})
        sse = b'event: message\ndata: {"result":{"count":2}}\n\n'
        self.assertEqual(bb._extract_json_rpc_payload(sse), {"result": {"count": 2}})

    def test_raw_tcp_client_handles_chunked_quirk_and_stale_session_reconnect(self) -> None:
        srv = _FakeBlockbenchTcpServer(unframed_chunked=True, fail_first_session=True)
        srv.start()
        try:
            env = {"BLOCKBENCH_MCP_HOST": "127.0.0.1", "BLOCKBENCH_MCP_PORT": str(srv.port)}
            with mock.patch.dict(os.environ, env, clear=False):
                client = bb._BlockbenchDesktopClient()
                res = client.rpc("tools/list")
                self.assertEqual(len(res["tools"]), 2)
                self.assertEqual(client.server_info["name"], "Fake Blockbench MCP")
                with mock.patch.object(bb, "_CLIENT", client):
                    shot = bb.capture_blockbench_screenshot(mode="app", output_name="unit_test_bb_shot.png")
                    self.assertTrue(shot["ok"])
                    self.assertEqual((shot["width"], shot["height"]), (16, 12))
                    Path(shot["path"]).unlink(missing_ok=True)
        finally:
            srv.stop()

    def test_list_and_validate_repo_bbmodels(self) -> None:
        listing = bb.list_blockbench_models(category="entity")
        self.assertTrue(listing["ok"])
        self.assertEqual(listing["total_matched"], 20)

        drone = bb.validate_blockbench_model("purifier_drone", category="entity")
        self.assertTrue(drone["ok"], drone.get("errors"))
        self.assertGreaterEqual(drone["element_count"], 24)

        codex = bb.validate_blockbench_model("mycelial_codex", category="item")
        self.assertTrue(codex["ok"], codex.get("errors"))

    def test_export_java_block_normalizes_for_mc_1_21_1(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            out_file = Path(td) / "mycelial_codex.json"
            res = bb.export_blockbench_java_block(
                "mycelial_codex",
                category="item",
                output_path=str(out_file),
                particle="mycelialmind:item/mycelial_codex",
            )
            self.assertTrue(res["ok"], res)
            exported = json.loads(out_file.read_text(encoding="utf-8"))
            self.assertNotIn("format_version", exported)
            self.assertEqual(exported["textures"]["particle"], "mycelialmind:item/mycelial_codex")
            self.assertIn("display", exported)
            self.assertEqual(len(exported["elements"]), 16)

    def test_tools_registered_under_blockbench_tag(self) -> None:
        bb_tools = [name for name, tags in server._TOOL_TAGS.items() if "blockbench" in tags]
        self.assertEqual(len(bb_tools), 9, sorted(bb_tools))


if __name__ == "__main__":
    unittest.main()
