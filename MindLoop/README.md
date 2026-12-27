# MindLoop (Android MVP)

MindLoop displays a local reminder when it detects repeated switches between launchable apps.

## What this MVP does
- Stores one daily note locally.
- Observes `TYPE_WINDOW_STATE_CHANGED` accessibility events.
- Reads only the event package name and event timestamp.
- Counts app transitions; default trigger is 5 transitions within 2 minutes.
- Sends a notification, then applies a 30-minute cooldown.
- Does not retrieve window content, screen text, messages, or keystrokes.
- Does not use a server, account, analytics, or internet permission.

## Important limitations
- Android/OEM power management can affect background service availability. Xiaomi/MIUI/HyperOS may require enabling Autostart and setting battery use to No restrictions.
- App-switch events are system accessibility events; some apps or system surfaces may not produce a clean event for every transition.
- This is a personal sideload MVP, not a Play Store-ready product. Accessibility API use is subject to Google Play policy if distribution is ever considered.
- The app intentionally does not read UI content. It only counts package transitions and timestamps.

## Build APK with GitHub Actions
1. Create a new GitHub repository.
2. Upload the contents of this folder to the repository (not the enclosing folder).
3. Open the repository's **Actions** tab.
4. Select **Build MindLoop APK** and press **Run workflow** (or push to `main`).
5. Open the completed run and download the `MindLoop-debug-apk` artifact.
6. Extract the ZIP and install `app-debug.apk` on the phone. Android may ask permission to install unknown apps for the browser/file manager you used.

## First-run setup
1. Open MindLoop and write today's note; tap Save.
2. Tap **Enable app-switch detection**.
3. In Android Accessibility settings, open **Downloaded apps / Installed apps / Services** (wording varies), choose **MindLoop app-switch reminder**, and enable it.
4. Allow notifications when prompted.
5. Return to MindLoop. It should report Detection: ENABLED.
6. Test using several app switches. The default threshold is 5 transitions within 2 minutes.

## Xiaomi battery settings
If detection stops after some time, open Settings → Apps → Manage apps → MindLoop → Battery saver and choose **No restrictions** if available. Also enable **Autostart** for MindLoop if your MIUI/HyperOS version exposes that setting.

## Build details
- Kotlin, native Android Views
- compileSdk 35, minSdk 26, targetSdk 35
- Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Gradle 8.9, JDK 17
