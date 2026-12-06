# PhoneBox: build and install the Android app (from scratch)

PhoneBox is a normal Android app. Its screens are Watchman (PC heat / memory / graphics), Bouncer (end a frozen
app), Assistant (Claude Code Allow/Deny), Night (bedside clock + alarm) and Settings (themes). It needs no web
link and no token: plug the phone into the PC with USB and it connects by itself.

You do three things: **(1) build the app once, (2) install it on the phone, (3) run the PC program.**

---
## Part 0: Clean start (skip if this is your first time)
- In Android Studio: File > Close Project.
- Delete the old folders `C:\Users\suraj\AndroidStudioProjects\PhoneBox` and your old `phonebox` folder.
- Unzip the new `phonebox.zip` to `C:\phonebox` (use this exact place; short paths avoid problems).
- On the phone: uninstall the old PhoneBox app if it is there (long-press its icon > Uninstall).

## Part 1: Build the app (Android Studio)
1. Start Android Studio. On the welcome screen click **Open**. (If a project is already open: File > Open.)
2. Pick the folder **`C:\phonebox\android`** and click OK.
   It must be the `android` folder inside phonebox: the one that contains `settings.gradle.kts`.
   Click "Trust Project" if asked.
3. Wait. The first time, the bottom bar shows "Gradle sync" for several minutes. Wait until it stops spinning.
   - If it offers to install a missing "Android SDK" or "Platform 34": click the blue link and accept.
   - If it offers "Update Gradle / AGP": click "Don't remind me" (or accept).
4. Top menu: **Build > Clean Project** (wait until done), then **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. A popup says "APK(s) generated successfully". Done. The file is
   `C:\phonebox\android\app\build\outputs\apk\debug\app-debug.apk`.

## Part 2: Install on the phone
Phone: Settings > About phone > tap "Build number" 7 times; Settings > Developer options > turn on **USB debugging**.
Plug the phone into the PC; on the phone tap **Allow** (tick "Always allow").

On the PC, open a terminal in `C:\phonebox` (File Explorer, click the address bar, type `cmd`, Enter):

    pip install psutil
    python phonebox_usb.py --get-adb
    python install_app.py

`install_app.py` finds the APK, installs it and opens the app. If it says it can't find the phone, check the
USB prompt on the phone and run it again.

## Part 3: Run it every day
    python phonebox_usb.py
Keep that window open (or run `python install_windows.py` once so it starts hidden when Windows starts).
Plug the phone in and PhoneBox opens by itself and shows your PC. If the cable is out, it says "waiting for PC".

Optional, on the phone: PhoneBox > Settings tab > "Allow auto-start" so it opens after the phone restarts.

## Claude Code tab (optional)
See the hooks block in `README.md`. Without it the Assistant tab just says there are no sessions.

## Notes
- Heat shows "n/a" if Windows hides the CPU sensor, and Graphics needs an NVIDIA card. Tell me if so.
- You change look and colours in the app: Settings tab (themes + accent colours).
- Wi-Fi instead of USB: Settings tab > PC address (e.g. `192.168.1.20:8765`) + token (printed by `python agent.py`).

## If something fails
Send me the exact red text (Android Studio "Build" panel) or terminal text.
