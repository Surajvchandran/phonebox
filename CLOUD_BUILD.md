# Build the APK in the cloud (free) and install it on the phone without a cable

GitHub builds the app for you on their computers (GitHub Actions). You never need Android Studio again.
It is free for public repositories, and private ones get a monthly free allowance. Nothing secret is in this
project (your token lives in `C:\Users\<you>\.phonebox.json`, not in the folder).

## One-time setup
1. Make a free account at github.com (skip if you have one).
2. Put the phonebox folder on GitHub. Easiest with **GitHub Desktop** (desktop.github.com):
   - File > Add local repository > pick `C:\Users\suraj\Documents\GitHub\phonebox`.
     (If it says "not a git repository", click **create a repository** there.)
   - Write any summary, click **Commit to main**.
   - Click **Publish repository**. Untick "Keep this code private" if you want it public (free and unlimited).
   The `.gitignore` file already keeps big or local files (platform-tools, build folders) out.

## Get the APK
1. On github.com open your repository > **Actions** tab. A run called "Build APK" starts by itself after you
   publish. Wait about 3 to 6 minutes for the green tick.
2. Click the run > scroll to **Artifacts** > download **PhoneBox-apk** (a zip with `app-debug.apk` inside).

## Easier on the phone: a download link
1. Repository > **Releases** (right side) > **Create a new release**.
2. In "Choose a tag" type `v1.0` and pick "Create new tag", give it a title, click **Publish release**.
3. Wait for the Actions run to finish (about 5 minutes). Refresh the release page: `app-debug.apk` appears
   under Assets.
4. On the phone open that page in Chrome, tap `app-debug.apk`, and install it. If Android asks, allow
   "Install unknown apps" for Chrome.

For updates, change the code, commit and publish in GitHub Desktop, make a new release (v1.1, v1.2...) and install
the new APK over the old one.

## Using the app without a cable
The numbers come from your PC, so the PC program still has to run. Over Wi-Fi no cable is needed:
1. On the PC run `python agent.py`. It prints a link such as `http://192.168.1.20:8765/?t=LONGTOKEN`.
2. On the phone open PhoneBox > **Settings** > Connection: put `192.168.1.20:8765` in "PC address" and the
   `LONGTOKEN` part in "Token". Tap Save. Both devices must be on the same Wi-Fi.
(If Windows asks, allow Python through the firewall on private networks.)

## If the build fails
Open the failed run in Actions, click the red step, and send me the last ~30 lines of red text.
