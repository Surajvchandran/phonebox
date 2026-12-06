#!/usr/bin/env python3
"""Claude Code hook -> PhoneBox.

Usage (set in Claude Code settings, see README):
    python claude_hook.py status      # UserPromptSubmit / Stop / Notification: updates the phone
    python claude_hook.py permission  # PermissionRequest: asks the phone, waits for Allow/Deny

If the phone doesn't answer in time (or PhoneBox isn't running) it prints nothing,
so Claude Code just shows its normal prompt on the PC. It never blocks you.
"""
import json, os, sys, urllib.request
from pathlib import Path

BASE = os.environ.get("PHONEBOX_URL", "http://127.0.0.1:8765")
WAIT = int(os.environ.get("PHONEBOX_WAIT", "100"))


def token():
    try:
        return json.loads((Path.home() / ".phonebox.json").read_text())["token"]
    except Exception:
        return ""


def call(path, data=None, timeout=5):
    req = urllib.request.Request(BASE + path, data=json.dumps(data).encode() if data is not None else None,
                                 headers={"X-Token": token(), "Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return json.loads(r.read())


def main():
    mode = sys.argv[1] if len(sys.argv) > 1 else "status"
    try:
        ev = json.load(sys.stdin)
    except Exception:
        ev = {}
    name = ev.get("hook_event_name", "")
    try:
        if mode == "permission":
            r = call("/api/permission/request", ev)
            d = call(f"/api/permission/wait?id={r['id']}&timeout={WAIT}", timeout=WAIT + 10).get("decision")
            if d == "allow":
                decision = {"behavior": "allow"}
            elif d == "deny":
                decision = {"behavior": "deny", "message": "Denied from PhoneBox"}
            else:
                return
            print(json.dumps({"hookSpecificOutput": {"hookEventName": "PermissionRequest", "decision": decision}}))
        else:
            status = {"UserPromptSubmit": "running", "Stop": "done", "Notification": "waiting",
                      "SessionStart": "idle", "SessionEnd": "idle"}.get(name, "running")
            detail = ev.get("prompt", "")[:80] if name == "UserPromptSubmit" else ev.get("message", "")[:120]
            call("/api/claude/event", {"session_id": ev.get("session_id"), "cwd": ev.get("cwd"),
                                       "status": status, "detail": detail})
    except Exception:
        pass  # PhoneBox down or unreachable: stay out of the way


if __name__ == "__main__":
    main()
