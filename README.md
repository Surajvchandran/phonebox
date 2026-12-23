# PhoneBox

**Turn an Android phone into a live companion dashboard for your Windows PC.**

PhoneBox brings useful desktop information and controls to a phone-sized interface. Connect over USB or Wi-Fi, open the interface on your phone, and keep your PC's status within reach.

## Features

| Feature | What it does |
|---|---|
| **Watchman** | Displays live CPU/memory information and graphics-card load where supported. |
| **Bouncer** | Lists running applications and lets you end an unresponsive app. |
| **Assistant** | Shows Claude Code activity and lets you respond to permission prompts from your phone. |
| **Night** | Provides a bedside clock, screen-dimming overlay, and alarm. |

## Connection options

### Option 1 — Android app (recommended)

The native Android app is the recommended way to use PhoneBox. Follow the setup instructions in **[ANDROID_APP.md](ANDROID_APP.md)**.

### Option 2 — USB-C browser mode

This mode connects the phone directly to the PC over USB. It does not require a Wi-Fi connection or a local network IP address.

**Requirements**
- Windows PC
- Android phone and USB cable
- Python and `pip`
- Android SDK Platform-Tools for Windows (`adb.exe`)

**Setup**

1. On Android, open **Settings → About phone** and tap **Build number** seven times to enable Developer options.
2. Open **Developer options** and enable **USB debugging**.
3. Download Google's Android SDK Platform-Tools for Windows and extract them so `adb.exe` is located at `phonebox/platform-tools/adb.exe`.
4. Connect the phone to the PC. Accept the **Allow USB debugging?** prompt on the phone and select **Always allow**.
5. Open a terminal in the PhoneBox project folder and run:

   ```powershell
   pip install psutil
   python install_windows.py
   ```

After setup, PhoneBox is configured to start hidden when you sign in to Windows and open on the phone when it is connected. The USB-mode agent listens only on the PC itself rather than exposing the service to your Wi-Fi network.

To remove the Windows startup setup:

```powershell
python install_windows.py --remove
```

To test the USB mode manually:

```powershell
python phonebox_usb.py
```

### Option 3 — Wi-Fi browser mode

This option serves the PhoneBox interface from your PC to a browser on your phone. Both devices must be connected to the same Wi-Fi network.

1. In the PhoneBox project folder, install the Python dependency and start the agent:

   ```powershell
   pip install psutil
   python agent.py
   ```

2. The agent prints a URL similar to `http://192.168.1.20:8765/?t=...`.
3. Open the printed URL in Chrome on your Android phone.
4. Use Chrome's menu and choose **Add to Home screen** if you want an app-like shortcut.

**Keep the URL private.** It contains a private access token. If the phone cannot connect, check that Python is allowed through Windows Firewall on private networks.

## Claude Code integration

The Assistant tab can display Claude Code status and relay permission prompts to the phone.

Add the following hooks to your Claude Code `~/.claude/settings.json`. Replace `/path/to/phonebox` with the actual path to your project folder.

```json
{
  "hooks": {
    "UserPromptSubmit": [{"hooks": [{"type": "command", "command": "python /path/to/phonebox/hooks/claude_hook.py status"}]}],
    "Stop": [{"hooks": [{"type": "command", "command": "python /path/to/phonebox/hooks/claude_hook.py status"}]}],
    "Notification": [{"hooks": [{"type": "command", "command": "python /path/to/phonebox/hooks/claude_hook.py status"}]}],
    "PermissionRequest": [{"hooks": [{"type": "command", "timeout": 120, "command": "python /path/to/phonebox/hooks/claude_hook.py permission"}]}]
  }
}
```

If the phone does not respond in time, or PhoneBox is not running, Claude Code falls back to its normal prompt on the PC.

## Create custom widgets

PhoneBox can load custom JavaScript widgets from `static/widgets/`.

A widget registers itself with:

```javascript
PhoneBox.register({
  id,
  title,
  icon,
  order,
  mount(root, pb)
});
```

The widget API includes:
- `pb.on('stats', fn)` to receive live PC statistics.
- `pb.api(path)` to communicate with the agent.

Use `watchman.js` as a starting point for a new widget.

## Notes and limitations

- CPU temperature depends on an available, readable hardware sensor. On Windows, `psutil` may not expose one, so temperature can show as `n/a`.
- NVIDIA graphics-card information requires `nvidia-smi`.
- Application “Not responding” detection is Windows-only. The End action is available on other supported platforms.
- PhoneBox protects critical Windows processes from being ended through Bouncer.
- A browser page cannot change the phone's physical screen brightness. Night mode uses a dark overlay instead.
- For the bedside display, enable Android's **Stay awake while charging** option and allow the browser to play sound for the alarm.

## Project

PhoneBox combines a lightweight PC-side agent with a phone-friendly interface, with USB and Wi-Fi connection options.

**Repository:** [Surajvchandran/phonebox](https://github.com/Surajvchandran/phonebox)

---

*Built to make an old phone useful again.*
