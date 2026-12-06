# PhoneBox

Turns an old Android phone into a desk companion for your PC.
Nothing to install on the phone: it just opens a web page.

| Tab | Job |
|---|---|
| Watchman | Live heat, memory and graphics-card load of your PC |
| Bouncer | List of running apps; tap End twice to close a frozen one |
| Assistant | Claude Code status, plus Allow / Deny for its permission prompts |
| Night | Bedside clock, dims at night, alarm |

## USB-C mode (no Wi-Fi, no IP address, starts with Windows)
One-time setup:
1. **Phone:** Settings > About phone > tap "Build number" 7 times, then Settings > Developer options > turn on **USB debugging**.
2. **PC:** download Google's "SDK Platform-Tools for Windows" (search: android platform-tools), unzip it so you have
   `phonebox\platform-tools\adb.exe`.
3. Plug the phone into the PC with the USB-C cable. On the phone, tap **Allow** on "Allow USB debugging?" and tick "Always allow".
4. In a terminal in the phonebox folder:

       pip install psutil
       python install_windows.py

From then on, every time you log in to Windows PhoneBox starts hidden, and the moment the phone is plugged in it
opens PhoneBox by itself (and stays awake while charging). Unplug and replug any time. In this mode the agent
only listens on the PC itself, so nothing is exposed to your Wi-Fi.
To remove: `python install_windows.py --remove`. Problems? Read `.phonebox.log` in your user folder.
Test without rebooting: `python phonebox_usb.py`.

(The Wi-Fi method below still works if you prefer it.)

**Recommended: the real Android app.** Follow `ANDROID_APP.md` (no link, no token, connects over USB by itself). The browser page below is the older option.

## Wi-Fi mode
## 1. Run it on your PC
    pip install psutil
    python agent.py

It prints a link like `http://192.168.1.20:8765/?t=...`. Open that link in Chrome on the
phone (same Wi-Fi). Then Chrome menu > Add to Home screen for a full-screen app.
The link contains a private token; anyone without it gets nothing. Don't share it.
If it won't connect, allow Python through the PC firewall for private networks.

## 2. Connect Claude Code (Assistant tab)
Add this to `~/.claude/settings.json` (change the path to where you put the folder):

    {
      "hooks": {
        "UserPromptSubmit": [{"hooks": [{"type": "command", "command": "python /path/to/phonebox/hooks/claude_hook.py status"}]}],
        "Stop":             [{"hooks": [{"type": "command", "command": "python /path/to/phonebox/hooks/claude_hook.py status"}]}],
        "Notification":     [{"hooks": [{"type": "command", "command": "python /path/to/phonebox/hooks/claude_hook.py status"}]}],
        "PermissionRequest":[{"hooks": [{"type": "command", "timeout": 120, "command": "python /path/to/phonebox/hooks/claude_hook.py permission"}]}]
      }
    }

If the phone doesn't answer within ~100 seconds, or PhoneBox isn't running, Claude Code
shows its normal prompt on the PC, so you are never locked out.

## Night tab on a bedside phone
- Android Settings > Developer options > "Stay awake" (while charging).
- Web pages can't change real screen brightness, so "dimming" darkens the screen to near black.
- Tap the Alarm toggle once so the browser allows sound. Keep the volume up.

## Add your own widgets
Drop a `.js` file in `static/widgets/` that calls `PhoneBox.register({id,title,icon,order,mount(root,pb)})`.
It shows up as a new tab. `pb.on('stats', fn)` gives live PC stats, `pb.api(path)` talks to the agent.
Copy `watchman.js` as a starting point, or ask Claude to write one.

## Notes
- Heat needs a readable CPU sensor: works on Linux/Mac-ish setups; on Windows `psutil` often
  has none, so it shows n/a (tell me and I'll add LibreHardwareMonitor support). Graphics needs an NVIDIA GPU (`nvidia-smi`).
- "Not responding" detection is Windows-only. Elsewhere, End still works on any app.
- Bouncer refuses system processes (explorer, svchost, etc.).
