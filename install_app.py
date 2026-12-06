#!/usr/bin/env python3
"""Install (or update) the PhoneBox app on the phone that is plugged in, then open it.

    python install_app.py                 finds the built APK automatically
    python install_app.py path\\to\\app-debug.apk
"""
import subprocess, sys
from pathlib import Path

import phonebox_usb as pb

HERE = Path(__file__).resolve().parent


def run(adb, *args):
    r = subprocess.run([adb, *args], capture_output=True, text=True, creationflags=pb.NOWIN)
    return (r.stdout + r.stderr).strip()


def find_apk():
    if len(sys.argv) > 1:
        return Path(sys.argv[1])
    found = sorted(HERE.glob("android/**/app-debug.apk"), key=lambda p: p.stat().st_mtime, reverse=True)
    # prefer the final output folder over build intermediates
    for f in found:
        if "outputs" in f.parts:
            return f
    return found[0] if found else None


def main():
    adb = pb.find_adb()
    if not adb:
        sys.exit("adb not found. Run:  python phonebox_usb.py --get-adb")
    apk = find_apk()
    if not apk or not apk.exists():
        sys.exit("Could not find app-debug.apk. Build it first in Android Studio (see ANDROID_APP.md), "
                 "or pass the path:  python install_app.py C:\\path\\to\\app-debug.apk")
    print("Phone check:", run(adb, "devices").replace("\n", " | "))
    print("Installing", apk)
    out = run(adb, "install", "-t", str(apk))
    print(out)
    if "Success" not in out:
        if "ALREADY_EXISTS" in out or "UPDATE_INCOMPATIBLE" in out or "INCONSISTENT" in out:
            print("Replacing the old copy...")
            run(adb, "uninstall", "com.phonebox.app")
            out = run(adb, "install", "-t", str(apk))
            print(out)
        if "Success" not in out:
            sys.exit("Install failed. Send me the text above.")
    run(adb, "shell", "am", "start", "-n", "com.phonebox.app/.MainActivity")
    print("\nDone. The PhoneBox app is open on the phone. Now keep  python phonebox_usb.py  running on the PC.")


if __name__ == "__main__":
    main()
