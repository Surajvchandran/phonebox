#!/usr/bin/env python3
"""PhoneBox agent: runs on your PC, serves a web app that your old phone opens.

    pip install psutil
    python agent.py

Then open the printed URL in the phone's browser (same Wi-Fi).
"""
import json, os, secrets, socket, subprocess, sys, threading, time, uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlparse, parse_qs

try:
    import psutil
except ImportError:
    sys.exit("PhoneBox needs psutil:  pip install psutil")

ROOT = Path(__file__).parent
STATIC = ROOT / "static"
CONFIG = Path.home() / ".phonebox.json"
PORT = int(os.environ.get("PHONEBOX_PORT", "8765"))
# In USB mode the agent only listens on this PC (127.0.0.1). The Android app then needs no token, but
# we still require a custom header (a web page in your browser can't send one) and a localhost Host name
# (blocks DNS-rebinding tricks).
LOCAL_ONLY = os.environ.get("PHONEBOX_HOST", "0.0.0.0") in ("127.0.0.1", "localhost")
IS_WIN = os.name == "nt"

# Never offered for ending from the phone.
PROTECTED = {
    "system", "system idle process", "registry", "smss.exe", "csrss.exe", "wininit.exe",
    "winlogon.exe", "services.exe", "lsass.exe", "svchost.exe", "dwm.exe", "explorer.exe",
    "launchd", "kernel_task", "loginwindow", "windowserver", "init", "systemd", "sshd",
    "python", "python.exe", "python3", "pythonw.exe",
}


def load_config():
    if CONFIG.exists():
        try:
            return json.loads(CONFIG.read_text())
        except Exception:
            pass
    cfg = {"token": secrets.token_urlsafe(16)}
    CONFIG.write_text(json.dumps(cfg))
    try:
        CONFIG.chmod(0o600)
    except Exception:
        pass
    return cfg


CFG = load_config()
TOKEN = CFG["token"]


# ---------------------------------------------------------------- stats
def gpu_stats():
    try:
        out = subprocess.run(
            ["nvidia-smi", "--query-gpu=utilization.gpu,temperature.gpu,memory.used,memory.total",
             "--format=csv,noheader,nounits"],
            capture_output=True, text=True, timeout=2).stdout.strip().splitlines()[0]
        u, t, mu, mt = [float(x) for x in out.split(",")]
        return {"load": u, "temp": t, "mem_used": mu, "mem_total": mt}
    except Exception:
        return None


def cpu_temp():
    try:
        temps = psutil.sensors_temperatures()
    except Exception:
        return None
    best = None
    for name, entries in temps.items():
        for e in entries:
            if e.current and (name in ("coretemp", "k10temp", "cpu_thermal", "zenpower")
                              or "package" in (e.label or "").lower() or "tctl" in (e.label or "").lower()):
                best = max(best or 0, e.current)
    if best is None:
        vals = [e.current for es in temps.values() for e in es if e.current]
        best = max(vals) if vals else None
    return best


def stats():
    vm = psutil.virtual_memory()
    gpu = gpu_stats()
    batt = None
    try:
        b = psutil.sensors_battery()
        if b:
            batt = {"percent": b.percent, "plugged": b.power_plugged}
    except Exception:
        pass
    return {
        "time": time.time(),
        "host": socket.gethostname(),
        "cpu": psutil.cpu_percent(interval=None),
        "heat": cpu_temp(),
        "memory": {"used_gb": round(vm.used / 1e9, 1), "total_gb": round(vm.total / 1e9, 1), "percent": vm.percent},
        "gpu": gpu,
        "battery": batt,
    }


# ---------------------------------------------------------------- processes
def not_responding_names():
    if not IS_WIN:
        return set()
    try:
        out = subprocess.run(["tasklist", "/FI", "STATUS eq NOT RESPONDING", "/FO", "CSV", "/NH"],
                             capture_output=True, text=True, timeout=5).stdout
        names = set()
        for line in out.splitlines():
            parts = [p.strip('"') for p in line.split('","')]
            if parts and parts[0] and "No tasks" not in line:
                names.add(parts[0].strip('"').lower())
        return names
    except Exception:
        return set()


def process_groups():
    frozen = not_responding_names()
    groups = {}
    me = os.getpid()
    for p in psutil.process_iter(["pid", "name", "memory_info", "status"]):
        try:
            name = p.info["name"] or "?"
            if p.info["pid"] == me:
                continue
            g = groups.setdefault(name, {"name": name, "pids": [], "mem_mb": 0.0, "cpu": 0.0, "frozen": False})
            g["pids"].append(p.info["pid"])
            g["mem_mb"] += (p.info["memory_info"].rss if p.info["memory_info"] else 0) / 1e6
            g["cpu"] += p.cpu_percent(interval=None)
            if name.lower() in frozen or p.info["status"] == psutil.STATUS_ZOMBIE:
                g["frozen"] = True
        except (psutil.NoSuchProcess, psutil.AccessDenied):
            continue
    out = []
    for g in groups.values():
        g["mem_mb"] = round(g["mem_mb"])
        g["cpu"] = round(g["cpu"], 1)
        g["protected"] = g["name"].lower() in PROTECTED
        out.append(g)
    out.sort(key=lambda g: (not g["frozen"], -g["mem_mb"]))
    return out[:25]


def end_group(name):
    if name.lower() in PROTECTED:
        return {"ok": False, "error": "protected process"}
    killed = 0
    procs = []
    for p in psutil.process_iter(["pid", "name"]):
        if p.info["name"] == name and p.info["pid"] != os.getpid():
            procs.append(p)
    for p in procs:
        try:
            p.terminate()
        except Exception:
            pass
    _, alive = psutil.wait_procs(procs, timeout=3)
    for p in alive:
        try:
            p.kill()
        except Exception:
            pass
    killed = len(procs)
    return {"ok": killed > 0, "ended": killed}


# ---------------------------------------------------------------- Claude Code state
CLAUDE = {"sessions": {}, "pending": {}}
CLAUDE_LOCK = threading.Condition()


def claude_event(ev):
    sid = ev.get("session_id", "?")
    with CLAUDE_LOCK:
        s = CLAUDE["sessions"].setdefault(sid, {"id": sid})
        s.update({"cwd": ev.get("cwd", s.get("cwd", "")), "status": ev.get("status", s.get("status", "idle")),
                  "detail": ev.get("detail", ""), "updated": time.time()})
        # drop sessions idle for over 6 hours
        for k in [k for k, v in CLAUDE["sessions"].items() if time.time() - v["updated"] > 21600]:
            del CLAUDE["sessions"][k]


def claude_state():
    with CLAUDE_LOCK:
        pend = [{k: v for k, v in p.items() if k != "decision_event"} for p in CLAUDE["pending"].values()
                if p["decision"] is None]
        return {"sessions": sorted(CLAUDE["sessions"].values(), key=lambda s: -s["updated"]), "pending": pend}


def claude_request_permission(req):
    pid = uuid.uuid4().hex[:10]
    entry = {"id": pid, "session_id": req.get("session_id"), "cwd": req.get("cwd", ""),
             "tool": req.get("tool_name", "?"), "input": req.get("tool_input", {}),
             "created": time.time(), "decision": None}
    with CLAUDE_LOCK:
        CLAUDE["pending"][pid] = entry
    claude_event({"session_id": req.get("session_id"), "cwd": req.get("cwd"), "status": "waiting",
                  "detail": f"{entry['tool']}"})
    return pid


def claude_wait_decision(pid, timeout):
    end = time.time() + timeout
    with CLAUDE_LOCK:
        while time.time() < end:
            e = CLAUDE["pending"].get(pid)
            if not e:
                return None
            if e["decision"]:
                return e["decision"]
            CLAUDE_LOCK.wait(timeout=min(1.0, end - time.time()))
        e = CLAUDE["pending"].pop(pid, None)  # expired: fall back to the normal prompt on the PC
    return None


def claude_decide(pid, decision):
    with CLAUDE_LOCK:
        e = CLAUDE["pending"].get(pid)
        if not e or e["decision"]:
            return False
        e["decision"] = decision
        CLAUDE_LOCK.notify_all()
    sid = e["session_id"]
    claude_event({"session_id": sid, "cwd": e["cwd"], "status": "running" if decision == "allow" else "idle",
                  "detail": ("Allowed " if decision == "allow" else "Denied ") + e["tool"] + " from the phone"})
    return True


# ---------------------------------------------------------------- http
MIME = {".html": "text/html", ".js": "text/javascript", ".css": "text/css", ".json": "application/json",
        ".svg": "image/svg+xml", ".png": "image/png", ".webmanifest": "application/manifest+json"}


class H(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *a):
        pass

    def _authed(self, q):
        if (LOCAL_ONLY and self.headers.get("X-PhoneBox") == "1"
                and self.headers.get("Host", "").lower() in (f"localhost:{PORT}", f"127.0.0.1:{PORT}")):
            return True
        if secrets.compare_digest(self.headers.get("X-Token", ""), TOKEN):
            return True
        if "t" in q and secrets.compare_digest(q["t"][0], TOKEN):
            return True
        for part in self.headers.get("Cookie", "").split(";"):
            k, _, v = part.strip().partition("=")
            if k == "pb" and secrets.compare_digest(v, TOKEN):
                return True
        return False

    def _send(self, code, body, ctype="application/json", extra=None):
        if not isinstance(body, (bytes, bytearray)):
            body = json.dumps(body).encode()
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        for k, v in (extra or {}).items():
            self.send_header(k, v)
        self.end_headers()
        self.wfile.write(body)

    def _body(self):
        n = int(self.headers.get("Content-Length") or 0)
        try:
            return json.loads(self.rfile.read(n) or b"{}")
        except Exception:
            return {}

    def do_GET(self):
        u = urlparse(self.path)
        q = parse_qs(u.query)
        if not self._authed(q):
            return self._send(401, {"error": "bad token"})
        extra = {"Set-Cookie": f"pb={TOKEN}; Path=/; Max-Age=31536000; SameSite=Strict"} if "t" in q else None
        p = u.path
        if p == "/api/stats":
            return self._send(200, stats())
        if p == "/api/procs":
            return self._send(200, process_groups())
        if p == "/api/claude":
            return self._send(200, claude_state())
        if p == "/api/widgets":  # list widget scripts so dropping a file in static/widgets just works
            files = sorted(f.name for f in (STATIC / "widgets").glob("*.js"))
            return self._send(200, files)
        if p == "/api/permission/wait":
            d = claude_wait_decision(q.get("id", [""])[0], float(q.get("timeout", ["110"])[0]))
            return self._send(200, {"decision": d})
        rel = "index.html" if p == "/" else p.lstrip("/")
        f = (STATIC / rel).resolve()
        if STATIC.resolve() in f.parents and f.is_file():
            return self._send(200, f.read_bytes(), MIME.get(f.suffix, "application/octet-stream"), extra)
        self._send(404, {"error": "not found"})

    def do_POST(self):
        q = parse_qs(urlparse(self.path).query)
        if not self._authed(q):
            return self._send(401, {"error": "bad token"})
        b = self._body()
        p = urlparse(self.path).path
        if p == "/api/kill":
            return self._send(200, end_group(b.get("name", "")))
        if p == "/api/claude/event":
            claude_event(b)
            return self._send(200, {"ok": True})
        if p == "/api/permission/request":
            return self._send(200, {"id": claude_request_permission(b)})
        if p == "/api/permission/decide":
            return self._send(200, {"ok": claude_decide(b.get("id"), b.get("decision"))})
        self._send(404, {"error": "not found"})


def lan_ip():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("10.255.255.255", 1))
        return s.getsockname()[0]
    except Exception:
        return "127.0.0.1"
    finally:
        s.close()


if __name__ == "__main__":
    psutil.cpu_percent(interval=None)
    host = os.environ.get("PHONEBOX_HOST", "0.0.0.0")
    srv = ThreadingHTTPServer((host, PORT), H)
    url = f"http://{lan_ip()}:{PORT}/?t={TOKEN}"
    print("\nPhoneBox is running.\nOpen this on your phone (same Wi-Fi):\n\n  " + url + "\n")
    print(f"Token is saved in {CONFIG}. Ctrl+C to stop.")
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        pass
