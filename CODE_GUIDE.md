# How PhoneBox works (read the code with this open)

## The big picture
    PC                                              Phone
    agent.py  (Python web server, port 8765)  <---  PhoneBox app (Java) asks every 2 seconds:
      /api/stats   heat, memory, GPU                  "give me your stats" -> draws the gauges
      /api/procs   running apps
      /api/kill    end an app                         taps on End / Allow send a request back
      /api/claude  Claude Code state
      /api/permission/...  Allow / Deny

Why a server? A phone app cannot read your PC's temperature. The PC program can (Python + `psutil`), so it
publishes the numbers and the app just displays them. USB (`adb reverse`) or Wi-Fi only decide how the two talk.

## Part 1: the PC side (Python)
**agent.py** (read it top to bottom)
- `stats()` builds one dictionary: `cpu`, `heat`, `memory`, `gpu`, `battery`. psutil does the reading.
  Each value is `None` when the PC doesn't have that sensor; the app shows "n/a".
- `process_groups()` groups processes by name (Chrome has dozens) and sorts frozen/biggest first.
- `end_group(name)` ends every process with that name, but refuses names in `PROTECTED`.
- `CLAUDE` dict + `claude_*` functions: a to-do list of permission requests. The Claude Code hook posts a
  request, then waits (long poll) until the phone calls `decide`.
- class `H`: one method per HTTP verb. `do_GET` returns JSON for `/api/...`; `_authed` is the lock on the door
  (token for Wi-Fi, or the localhost + `X-PhoneBox` header rule for USB).
- Run `python agent.py`, then open `http://127.0.0.1:8765/api/stats` style URLs to see the raw data.

**phonebox_usb.py**: a loop that every 3 s asks `adb devices`. For each new phone it runs
`adb reverse tcp:8765 tcp:8765` (makes the phone's "localhost:8765" point at your PC), keeps the screen awake
while charging, and opens the app.

**hooks/claude_hook.py**: tiny script Claude Code runs on events. It never blocks you: if the phone doesn't
answer, it prints nothing and Claude Code asks on the PC as usual.

## Part 2: the app (Java), in the order to read it
All files are in `android/app/src/main/java/com/phonebox/app/`.

1. **Theme.java**: just colours. `Theme.bg`, `Theme.card`, `Theme.accent`... are plain `int` colour values
   (`0xFF0B0D10` = opaque, hex RGB). `load()` reads the saved choice. *Concept: static fields as global settings.*
2. **Api.java**: `get("/api/stats")` opens an HTTP connection to `Api.base`, adds the `X-PhoneBox` header, reads
   the answer and parses it as JSON. `async(...)` runs something on a background thread.
   *Concept: network calls must never run on the UI thread (Android crashes the app if they do).*
3. **Ui.java**: helpers: `dp()` (converts "16 dp" to real pixels for this screen), `text()`, `card()`, `button()`,
   `box()` (rounded rectangle background). We build screens in code instead of XML so every line is visible.
4. **Page.java**: the base class for a screen. It owns a `ScrollView` containing a vertical `LinearLayout`
   called `col`. Subclasses add views to `col` and override `onStats`, `onProcs`, `onClaude`, `tick`.
   *Concept: inheritance. Every screen "is a" Page, so MainActivity can treat them all alike.*
5. **GaugeView.java**: a custom `View`. `onMeasure` decides its size, `onDraw` paints a grey ring, a coloured
   arc (`drawArc`) whose length is the percentage, and the number. `set(pct, text)` changes it and calls
   `invalidate()` which says "redraw me". *Concept: Canvas and Paint.*
6. **MainActivity.java**: the heart.
   - `onCreate` loads the theme, builds header + content area + tab bar, creates the five pages.
   - `startPolling()` starts one background thread: every 0.5 s counter `n` ticks; `n % 4 == 0` means every 2 s
     fetch stats, `n % 3 == 0` every 1.5 s fetch Claude state; apps only while the Bouncer tab is open.
   - `ui.post(() -> ...)` hops back onto the UI thread to touch views (the golden rule: network on background
     threads, drawing on the UI thread).
   - `gotStats()` hands the result to every page and updates the green "live" / red "waiting" pill.
   - `setBrightness()` changes the real screen brightness of this window.
7. **WatchmanPage.java**: three `GaugeView`s in a row (each `weight = 1` so they share the width). `onStats`
   reads the JSON (`optDouble`, `optJSONObject` return safe defaults instead of crashing) and calls `set(...)`.
8. **BouncerPage.java**: `render()` clears the list and rebuilds one row per app. The two-tap safety: first tap
   sets `armed = name` and redraws the button red ("Tap again to END"); a second tap within 4 s sends
   `POST /api/kill`. *Concept: lambdas (`v -> {...}`) as click handlers.*
9. **AssistantPage.java**: pending requests become cards with Deny / Allow buttons. A `Set seen` makes the phone
   buzz once per new request. `sig` (the whole JSON as text) avoids redrawing when nothing changed.
10. **NightPage.java**: `tick()` runs every second (called from MainActivity): updates the clock, decides if it
    is "night" (handles ranges that cross midnight like 22:00 to 07:00), lowers brightness, fires the alarm
    when the minute matches. Settings are saved with `SharedPreferences` (a tiny key/value file on the phone).
11. **SettingsPage.java**: theme and accent buttons save a number and call `recreate()`, which rebuilds the
    whole activity with the new colours. The connection form edits `Api.base` and `Api.token`.
12. **BootReceiver.java**: Android tells it "the phone finished booting"; it opens MainActivity.
13. **AndroidManifest.xml**: the app's ID card: permissions (internet, vibrate, boot), the launcher activity,
    the boot receiver, and that plain `http://` is allowed.
14. **build.gradle.kts**: build instructions (min Android 7, Java 17). No libraries on purpose.

## Try these (each teaches one idea)
1. **Change a colour**: in `Theme.java` edit the accent list, rebuild, see it in Settings.
2. **Rename a tab**: `TITLES` / `ICONS` at the top of `MainActivity.java`.
3. **Add a 4th gauge for CPU**: in `WatchmanPage` copy the `heat` gauge, add `new GaugeView(c, "CPU")` to the
   array in the constructor, and in `onStats` call `cpu.set((float) s.optDouble("cpu", 0), ...)`.
4. **Faster updates**: in `MainActivity.startPolling` change `n % 4` to `n % 2` (every 1 s).
5. **Add a new screen** (e.g. "Network speed"): (a) in `agent.py` add `psutil.net_io_counters()` to `stats()`,
   (b) copy `WatchmanPage.java` to `NetworkPage.java`, (c) add it to `TITLES`, `ICONS` and the `pages` array in
   `MainActivity`. Ask me and we do it together, line by line.
