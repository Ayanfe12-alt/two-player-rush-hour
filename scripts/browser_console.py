"""Serve the existing Java CLI as a loopback-only browser console.

Python 3.9+ and Java 17 are required. Build with mvn package, then run:
python scripts/browser_console.py --java path/to/jdk-17/bin/java
The database defaults to rushhour.db in the project directory. No game rules
are duplicated here: browser commands are lines sent to the same executable JAR.
"""

import argparse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
from pathlib import Path
import secrets
import subprocess
import threading


PAGE = r'''<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Rush Hour — Local Console</title>
<style>
:root{color-scheme:dark;font-family:system-ui,sans-serif;background:#101823;color:#eef2f7}
body{max-width:1050px;margin:32px auto;padding:0 20px}h1{font-size:28px;margin-bottom:8px}
p{color:#b9c8d8;line-height:1.6}header{display:flex;align-items:center;justify-content:space-between;gap:16px}
button,input{font:inherit;border-radius:8px;border:1px solid #496079;padding:12px;background:#172638;color:inherit}
button{cursor:pointer}button:hover{background:#24405b}button:disabled,input:disabled{opacity:.5;cursor:default}
pre{height:55vh;min-height:300px;overflow:auto;white-space:pre-wrap;background:#07111c;border:1px solid #34475b;
border-radius:12px;padding:20px;font:14px/1.6 Consolas,monospace;tab-size:4}
form{display:flex;gap:10px;margin-top:8px}input{flex:1;min-width:0}label{display:block;margin-top:16px}
#status{font-size:14px;color:#8de0ad}#error{color:#ffb2a7;min-height:24px}code{color:#e6edf5}
@media(max-width:600px){header{align-items:flex-start}body{margin-top:16px}pre{padding:12px;font-size:12px}}
</style></head><body>
<header><div><h1>Rush Hour</h1><span id="status" role="status">Connecting…</span></div>
<button id="restart" type="button">Restart console</button></header>
<p>Enter one console command at a time. At the main menu: <b>1</b> start, <b>2</b> edit,
<b>3</b> load, <b>4</b> save, <b>5</b> exit. During play: <code>A RIGHT 2</code>, or
<code>MENU</code> to return. Coordinates are zero-based.</p>
<pre id="terminal" aria-label="Java game console output" tabindex="0"></pre>
<form id="commands"><div style="display:contents"><label for="command" style="position:absolute;left:-10000px">Console command</label>
<input id="command" autocomplete="off" placeholder="Enter 1 to start a game" autofocus>
<button id="send" type="submit">Send</button></div></form>
<p id="error" role="alert"></p>
<p>Restart starts a fresh console and cancels the current game. Saved boards remain in the local database.
This page runs the Java command-line application; its output and logging appear above.</p>
<script>
const token=__TOKEN__, terminal=document.querySelector('#terminal'), command=document.querySelector('#command');
const error=document.querySelector('#error'), status=document.querySelector('#status'), send=document.querySelector('#send');
let busy=false;
async function request(path,body){
  const response=await fetch(path,{method:body===undefined?'GET':'POST',
    headers:{'Content-Type':'application/json','X-Console-Token':token},
    body:body===undefined?undefined:JSON.stringify(body),cache:'no-store'});
  const value=await response.json();if(!response.ok)throw new Error(value.error||'Request failed');return value;
}
async function refresh(){
  const state=await request('/state');
  if(terminal.textContent!==state.output){const atBottom=terminal.scrollHeight-terminal.scrollTop-terminal.clientHeight<80;
    terminal.textContent=state.output;if(atBottom)terminal.scrollTop=terminal.scrollHeight;}
  status.textContent=state.running?'Java console running':'Console exited (code '+state.exitCode+'). Restart to play again.';
  command.disabled=send.disabled=!state.running||busy;
}
document.querySelector('#commands').addEventListener('submit',async event=>{
  event.preventDefault();if(busy)return;busy=true;send.disabled=true;error.textContent='';
  try{await request('/input',{line:command.value});command.value='';await refresh();}
  catch(problem){error.textContent=problem.message;}finally{busy=false;await refresh().catch(()=>{});command.focus();}
});
document.querySelector('#restart').addEventListener('click',async()=>{
  if(busy)return;busy=true;error.textContent='';
  try{await request('/restart',{});command.value='';await refresh();}
  catch(problem){error.textContent=problem.message;}finally{busy=false;await refresh().catch(()=>{});command.focus();}
});
async function poll(){try{await refresh();}catch(problem){status.textContent='Server unavailable';error.textContent=problem.message;}
  setTimeout(poll,500);}poll();
</script></body></html>'''


class JavaConsole:
    """Own one Java process and its bounded captured transcript."""

    def __init__(self, command, directory):
        """Store the argument vector and working directory, then start Java."""
        self.command = command
        self.directory = directory
        self.lock = threading.RLock()
        self.actions = threading.Lock()
        self.process = None
        self.output = ""
        self.restart()

    def restart(self):
        """Cancel the current process and start a fresh menu using the same DB."""
        with self.actions:
            self._stop()
            process = subprocess.Popen(self.command, cwd=self.directory, stdin=subprocess.PIPE,
                                       stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                       encoding="utf-8", errors="replace", bufsize=1,
                                       creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
            with self.lock:
                self.process = process
                self.output = ""
            threading.Thread(target=self._capture, args=(process,), daemon=True).start()

    def _capture(self, process):
        """Read characters so prompts without a newline reach the browser too."""
        try:
            while True:
                character = process.stdout.read(1)
                if not character:
                    break
                with self.lock:
                    if process is not self.process:
                        break
                    self.output = (self.output + character)[-240000:]
        finally:
            process.stdout.close()

    def send(self, line):
        """Send exactly one user input line; never evaluate shell commands."""
        if not isinstance(line, str) or len(line) > 2000 or any(c in line for c in "\r\n\0"):
            raise ValueError("Enter one console line of at most 2000 characters")
        with self.actions:
            with self.lock:
                process = self.process
                if process.poll() is not None:
                    raise ValueError("The console has exited. Use Restart console")
                self.output = (self.output + line + "\n")[-240000:]
            try:
                process.stdin.write(line + "\n")
                process.stdin.flush()
            except (BrokenPipeError, OSError) as failure:
                raise ValueError("The console has exited. Use Restart console") from failure

    def state(self):
        """Return the captured text and actual process status atomically."""
        with self.lock:
            code = self.process.poll()
            return {"output": self.output, "running": code is None, "exitCode": code}

    def _stop(self):
        """Close input and terminate the owned Java process if still running."""
        if self.process is not None:
            if self.process.stdin is not None:
                try:
                    self.process.stdin.close()
                except OSError:
                    pass  # A console that exited need not accept another input flush.
            if self.process.poll() is None:
                self.process.terminate()
                try:
                    self.process.wait(timeout=3)
                except subprocess.TimeoutExpired:
                    self.process.kill()
                    self.process.wait(timeout=3)

    def close(self):
        """Release the Java process when the local server stops."""
        with self.actions:
            self._stop()


class ConsoleServer(ThreadingHTTPServer):
    """Serve only a local console, with a per-launch request token."""
    daemon_threads = True

    def __init__(self, port, console):
        """Bind IPv4 loopback and retain the owned console and request token."""
        self.console = console
        self.token = secrets.token_urlsafe(32)
        super().__init__(("127.0.0.1", port), ConsoleHandler)


class ConsoleHandler(BaseHTTPRequestHandler):
    """Expose an HTML page and narrowly scoped state/input/restart endpoints."""

    def log_message(self, format_string, *args):
        """Keep polling out of the terminal; Java events remain in the transcript."""

    def _reply(self, status, value, content_type="application/json"):
        """Send UTF-8 content with caching disabled and no external page assets."""
        body = value.encode("utf-8") if isinstance(value, str) else json.dumps(value).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", content_type + "; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("X-Frame-Options", "DENY")
        self.end_headers()
        self.wfile.write(body)

    def _allowed(self, token_required):
        """Reject nonlocal hosts/origins and unauthenticated API requests."""
        port = self.server.server_address[1]
        hosts = {f"127.0.0.1:{port}", f"localhost:{port}"}
        if self.headers.get("Host") not in hosts:
            self._reply(403, {"error": "Localhost access only"})
            return False
        origin = self.headers.get("Origin")
        if origin is not None and origin not in {"http://" + host for host in hosts}:
            self._reply(403, {"error": "Local origin required"})
            return False
        if token_required and not secrets.compare_digest(self.headers.get("X-Console-Token", "").encode("utf-8"), self.server.token.encode("utf-8")):
            self._reply(403, {"error": "Reload the local console page"})
            return False
        return True

    def do_GET(self):
        """Serve the console page or an authenticated process snapshot."""
        if not self._allowed(self.path != "/"):
            return
        if self.path == "/":
            self._reply(200, PAGE.replace("__TOKEN__", json.dumps(self.server.token)), "text/html")
        elif self.path == "/state":
            self._reply(200, self.server.console.state())
        else:
            self._reply(404, {"error": "Not found"})

    def do_POST(self):
        """Apply a single console line or restart after local request validation."""
        if not self._allowed(True):
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 8192:
                raise ValueError("Invalid request size")
            body = json.loads(self.rfile.read(length).decode("utf-8"))
            if not isinstance(body, dict):
                raise ValueError("Expected a command object")
            if self.path == "/input":
                self.server.console.send(body.get("line"))
            elif self.path == "/restart":
                self.server.console.restart()
            else:
                self._reply(404, {"error": "Not found"})
                return
            self._reply(200, {"ok": True})
        except (ValueError, UnicodeError) as failure:
            self._reply(400, {"error": str(failure)})
        except OSError as failure:
            self._reply(500, {"error": "Could not start Java: " + str(failure)})


def main():
    """Launch the JAR and local HTTP console until interrupted with Ctrl+C."""
    project = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", default="java", help="Java 17 executable")
    parser.add_argument("--port", type=int, default=8765, help="Loopback port (default 8765)")
    parser.add_argument("--level", default=str(project / "levels/default.txt"))
    parser.add_argument("--database", default=str(project / "rushhour.db"))
    options = parser.parse_args()
    jar = project / "target/rushhour.jar"
    if not jar.is_file():
        parser.error("Run mvn package to create target/rushhour.jar first")
    if not 0 <= options.port <= 65535:
        parser.error("Port must be between 0 and 65535")
    console = None
    server = None
    try:
        # Bind before starting Java so a port conflict cannot leave an orphan game.
        server = ConsoleServer(options.port, None)
        console = JavaConsole([options.java, "-Dfile.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8",
                               "-Dsun.stderr.encoding=UTF-8", "-jar", str(jar),
                               options.level, options.database], project)
        server.console = console
        print(f"Rush Hour local console: http://127.0.0.1:{server.server_address[1]}/", flush=True)
        print("Press Ctrl+C to stop. This is one shared console session on this computer.", flush=True)
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    except OSError as failure:
        parser.exit(1, "Could not start the local console: " + str(failure) + "\n")
    finally:
        if server is not None:
            server.server_close()
        if console is not None:
            console.close()


if __name__ == "__main__":
    main()
