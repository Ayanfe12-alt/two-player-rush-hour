"""Integration checks for the browser bridge against the real packaged Java game."""

import json
import os
from pathlib import Path
import shutil
import tempfile
import threading
import time
import unittest
from urllib.error import HTTPError
from urllib.request import Request, urlopen

from browser_console import ConsoleServer, JavaConsole


class BrowserConsoleTest(unittest.TestCase):
    """Verify HTTP input, actual game output, persistence and local access guards."""

    def setUp(self):
        """Start a real Java process with a fresh temporary database and local port."""
        self.project = Path(__file__).resolve().parents[1]
        local_java = self.project.parent.parent / "work/tools/jdk-17.0.20.1+1/bin/java.exe"
        java = os.environ.get("RUSHHOUR_JAVA") or (str(local_java) if local_java.is_file() else shutil.which("java"))
        self.assertTrue(java, "Set RUSHHOUR_JAVA to a Java 17 executable")
        self.directory = tempfile.TemporaryDirectory(prefix="rushhour-browser-test-")
        self.console = JavaConsole([java, "-Dfile.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8",
                                    "-Dsun.stderr.encoding=UTF-8", "-jar", str(self.project / "target/rushhour.jar"),
                                    str(self.project / "levels/default.txt"), str(Path(self.directory.name) / "boards.db")], self.project)
        self.server = ConsoleServer(0, self.console)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.url = f"http://127.0.0.1:{self.server.server_address[1]}"
        self.until(lambda state: "Choose 1" in state["output"])

    def tearDown(self):
        """Stop the server and owned process before cleaning only the test directory."""
        self.server.shutdown()
        self.server.server_close()
        self.console.close()
        self.thread.join(timeout=3)
        self.directory.cleanup()

    def request(self, path, body=None, *, token=True, origin=None):
        """Call one HTTP endpoint and decode its actual JSON response."""
        headers = {"Content-Type": "application/json"}
        if token:
            headers["X-Console-Token"] = self.server.token
        if origin:
            headers["Origin"] = origin
        request = Request(self.url + path, data=None if body is None else json.dumps(body).encode(), headers=headers)
        with urlopen(request, timeout=5) as response:
            return json.load(response)

    def until(self, predicate):
        """Wait briefly for asynchronous Java output, failing on a bounded timeout."""
        deadline = time.monotonic() + 5
        while time.monotonic() < deadline:
            state = self.request("/state")
            if predicate(state):
                return state
            time.sleep(0.02)
        self.fail("Expected console state did not arrive: " + self.console.state()["output"])

    def send(self, line):
        """Send one browser input and require an accepted protocol response."""
        self.assertEqual({"ok": True}, self.request("/input", {"line": line}))

    def test_actual_game_retry_and_winner(self):
        """HTTP input drives the real retry and immediate winner rules."""
        self.send("1")
        self.until(lambda state: "Turn: Human (A)" in state["output"])
        self.send("A UP 1")
        self.until(lambda state: "Invalid move:" in state["output"])
        self.send("A RIGHT 11")
        state = self.until(lambda state: "Winner: Human (A)" in state["output"])
        self.assertNotIn("Machine selected:", state["output"])
        self.assertIn("Winner: A", state["output"])
        self.assertNotIn("\ufffd", state["output"])
        self.send("5")
        self.until(lambda state: not state["running"])

    def test_restart_preserves_saved_layout(self):
        """A fresh process after Restart can select an edited saved board."""
        for line in ["2", "POSITION C 3 3", "DONE", "4", "browser board"]:
            self.send(line)
        self.until(lambda state: "Saved new draft record #1" in state["output"])
        self.assertEqual({"ok": True}, self.request("/restart", {}))
        self.until(lambda state: "Choose 1" in state["output"])
        for line in ["3", "1", "1", "2"]:
            self.send(line)
        state = self.until(lambda state: "Edit:" in state["output"])
        self.assertIn("Loaded saved board #1", state["output"])
        self.assertIn("\n 3  .  .  .  C", state["output"])
        self.assertIn("\n 4  .  .  .  C", state["output"])

    def test_page_and_request_guards(self):
        """Serve the real UI, rejecting untrusted requests before altering input."""
        with urlopen(self.url + "/", timeout=5) as response:
            page = response.read().decode()
            self.assertIn("<title>Rush Hour", page)
            self.assertIn(self.server.token, page)
        for kwargs in [{"token": False}, {"origin": "https://example.invalid"}]:
            with self.assertRaises(HTTPError) as rejected:
                self.request("/input", {"line": "1"}, **kwargs)
            self.assertEqual(403, rejected.exception.code)
        self.assertNotIn("Game started", self.request("/state")["output"])

    def test_malformed_lines_do_not_reach_java(self):
        """Reject multi-line/nonstring payloads and unknown endpoints explicitly."""
        for line in ["1\nA RIGHT 11", None, 42, "x" * 2001]:
            with self.assertRaises(HTTPError) as rejected:
                self.request("/input", {"line": line})
            self.assertEqual(400, rejected.exception.code)
        with self.assertRaises(HTTPError) as rejected:
            self.request("/unknown", {})
        self.assertEqual(404, rejected.exception.code)
        self.assertNotIn("Game started", self.request("/state")["output"])


if __name__ == "__main__":
    unittest.main(verbosity=2)
