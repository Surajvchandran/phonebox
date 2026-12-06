#!/usr/bin/env python3
"""Make PhoneBox start automatically when you log in to Windows.

    python install_windows.py            install
    python install_windows.py --remove   uninstall
"""
import os, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
startup = Path(os.environ.get("APPDATA", str(Path.home()))) / "Microsoft/Windows/Start Menu/Programs/Startup"
target = startup / "PhoneBox.vbs"

exe = Path(sys.executable)
pyw = exe.with_name("pythonw.exe") if exe.with_name("pythonw.exe").exists() else exe
vbs = (f'Set s = CreateObject("WScript.Shell")\r\n'
       f's.CurrentDirectory = "{HERE}"\r\n'
       f's.Run """{pyw}"" ""{HERE / "phonebox_usb.py"}""", 0, False\r\n')

if "--print" in sys.argv:
    print(target, "\n", vbs); sys.exit()
if "--remove" in sys.argv:
    target.unlink(missing_ok=True); print("Removed", target); sys.exit()
startup.mkdir(parents=True, exist_ok=True)
target.write_text(vbs)
print("Installed:", target)
print("PhoneBox will now start (hidden) every time you log in. Log file: ~/.phonebox.log")
