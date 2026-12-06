#!/usr/bin/env python3
"""PhoneBox USB launcher (Windows/Mac/Linux).

Starts the agent (reachable only from this PC), then watches for an Android phone on USB.
Whenever one appears it: forwards the port over the cable, keeps the screen awake while
plugged in, and opens PhoneBox on the phone. No Wi-Fi or IP address involved.

Run by hand:  python phonebox_usb.py
Run at login: python install_windows.py
"""
import json, os, shutil, subprocess, sys, time
from pathlib import Path

HERE = Path(__file__).parent
PORT = os.environ.get("PHONEBOX_PORT", "8765")
LOG = Path.home() / ".phonebox.log"
NOWIN = getattr(subprocess, "CREATE_NO_WINDOW", 0)
KEEP_AWAKE = os.environ.get("PHONEBOX_KEEP_AWAKE", "1") == "1"


def log(msg):
    line = time.strftime("%H:%M:%S ") + msg
    print(line, flush=True)
    try:
        with LOG.open("a") as f:
            f.write(line + "\n")
        if LOG.stat().st_size > 200_000:
            LOG.write_text(LOG.read_text()[-50_000:])
    except Exception:
        pass


def find_adb():
    exe = "adb.exe" if os.name == "nt" else "adb"
    cands = [os.environ.get("PHONEBOX_ADB"), shutil.which("adb"),
             str(HERE / "platform-tools" / exe),
             str(HERE / "platform-tools" / "platform-tools" / exe),
             str(HERE / exe),
             str(Path.home() / "AppData/Local/Android/Sdk/platform-tools/adb.exe")]
    for c in cands:
        if c and Path(c).exists():
            return c
    for c in HERE.glob("**/" + exe):  # unzipped anywhere inside the phonebox folder
        return str(c)
    return None


def get_adb():
    """Download Google's official platform-tools into this folder."""
    import urllib.request, zipfile, io
    plat = {"nt": "windows"}.get(os.name, "darwin" if sys.platform == "darwin" else "linux")
    url = f"https://dl.google.com/android/repository/platform-tools-latest-{plat}.zip"
    print("Downloading", url)
    data = urllib.request.urlopen(url, timeout=120).read()
    zipfile.ZipFile(io.BytesIO(data)).extractall(HERE)
    print("Done. adb is in", HERE / "platform-tools")


def adb(adb_path, *args, serial=None, timeout=15):
    cmd = [adb_path] + (["-s", serial] if serial else []) + list(args)
    try:
        r = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout, creationflags=NOWIN)
        return r.returncode, (r.stdout + r.stderr).strip()
    except Exception as e:
        return 1, str(e)


def devices(adb_path):
    _, out = adb(adb_path, "devices")
    ok, bad = [], []
    for line in out.splitlines()[1:]:
        parts = line.split()
        if len(parts) >= 2:
            (ok if parts[1] == "device" else bad).append(parts[0] if parts[1] == "device" else (parts[0], parts[1]))
    return ok, bad


def start_agent():
    env = dict(os.environ, PHONEBOX_HOST="127.0.0.1", PHONEBOX_PORT=PORT)
    return subprocess.Popen([sys.executable, str(HERE / "agent.py")], env=env, creationflags=NOWIN,
                            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def token():
    for _ in range(50):
        try:
            return json.loads((Path.home() / ".phonebox.json").read_text())["token"]
        except Exception:
            time.sleep(0.2)
    return ""


def main():
    adb_path = find_adb()
    if not adb_path:
        log(f"adb not found (looked in {HERE}). Fix: run  python phonebox_usb.py --get-adb  "
            "to download it automatically, then start again.")
        sys.exit(1)
    log(f"Using adb: {adb_path}")
    agent = start_agent()
    connected, warned = set(), set()
    log("PhoneBox agent started. Waiting for a phone on USB...")
    while True:
        try:
            if agent.poll() is not None:
                log("agent stopped, restarting")
                agent = start_agent()
            if adb_path:
                ok, bad = devices(adb_path)
                for s, state in bad:
                    if (s, state) not in warned:
                        warned.add((s, state))
                        log(f"Phone {s} is '{state}'. Unlock it and tap Allow on the 'Allow USB debugging?' prompt "
                            f"(tick 'Always allow').")
                for s in ok:
                    if s in connected:
                        continue
                    rc, out = adb(adb_path, "reverse", f"tcp:{PORT}", f"tcp:{PORT}", serial=s)
                    if rc != 0:
                        log(f"reverse failed for {s}: {out}")
                        continue
                    if KEEP_AWAKE:
                        adb(adb_path, "shell", "settings", "put", "global", "stay_on_while_plugged_in", "7", serial=s)
                    adb(adb_path, "shell", "input", "keyevent", "KEYCODE_WAKEUP", serial=s)
                    _, out = adb(adb_path, "shell", "am", "start", "-n", "com.phonebox.app/.MainActivity", serial=s)
                    if "Error" in out or "does not exist" in out:
                        log("Could not open the PhoneBox app. Is it installed on the phone? (python install_app.py)")
                    connected.add(s)
                    log(f"Phone {s} connected over USB.")
                connected &= set(ok)  # forget unplugged phones so they re-launch when plugged back in
        except Exception as e:
            log(f"error: {e}")
        time.sleep(3)


if __name__ == "__main__":
    if "--get-adb" in sys.argv:
        get_adb(); sys.exit()
    try:
        main()
    except KeyboardInterrupt:
        pass
