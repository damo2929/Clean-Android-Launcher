# Checkpoint (2026-12-28): 0.9-RC3 on GitHub and Google Play internal testing; 0.9-RC2 last seen on the owner's phone

> Read this first when resuming. Then read [REQUIREMENTS.md](REQUIREMENTS.md) and [DESIGN.md](DESIGN.md) (the source of truth).

## 1. Where things stand

- **Stage:** every functional requirement is implemented. It runs on Android 12 and Android 16 emulators and on the owner's phone (OPPO CPH2791, Android 17).
- **Repo:** `git@github.com:damo2929/Clean-Android-Launcher.git` (public), branch `main`.
- **GitHub:** 0.9-RC1, 0.9-RC2 and 0.9-RC3 are published as pre-releases. 0.9-RC2 installs over 0.9-RC1. For 0.9-RC1: Checked without signing in: it downloads, matches its checksums and installs on a clean Android 16 emulator, and a fresh clone builds without the key.
- **0.9-RC3** (`versionCode` 4, 2026-12-28): **published on GitHub at 20:25 and on Play internal testing at 20:28.** Built from commit `af9e310`, tagged `v0.9-RC3`. Downloaded without signing in, it matches its checksums. The signed APK, the bundle for Play, the SBOM, checksums and release notes are in `build/release-0.9-RC3/` on the owner's PC (not in git; `gradlew clean` deletes them). That APK was tried on Android 12 and 16 emulators as an update over 0.9-RC2: settings and shortcuts were kept, and adding, opening and removing apps worked. Updating with real widgets in place was not tried.
- **Google Play:** **Internal testing**, by invitation only: 0.9-RC1 (`versionCode` 2) from 2026-12-24 18:52, 0.9-RC2 (`versionCode` 3) from 19:22, and 0.9-RC3 (`versionCode` 4) from 2026-12-28 20:28. Installed from Play on the owner's phone on 2026-12-24 at 19:29: 0.9-RC2, with the same key as the GitHub release, set as the default home app, no crashes. A second tester has been added and has not been heard from yet. The package name is registered to the owner. Play signs with the same key as GitHub, and automatic protection is off (owner's decision), so both versions carry the same code. **Never let Google generate or change the key**, and raise `versionCode` for every upload.
- **Not in this public repository:** developer account details, Play Console links, the tester link, testers' names and email addresses, and keys.
- **Tests:** 96 unit tests and 53 Android tests pass, the Android tests on both Android 12 and 16 (last full run 2026-12-28, for 0.9-RC3). See [TESTING.md](TESTING.md).
- **Dependencies:** listed in [DEPENDENCIES.md](DEPENDENCIES.md) and `sbom.cdx.json`. Run `./gradlew updateSbom` after changing one.
- **Android versions** (N11, decided by the owner on 2026-12-24): the last 6 years, so Android 12 (API 31) and newer. The code for older versions was removed, including a theme bug seen on Android 11. Lint has no errors.
- **Widget resizing** (F8, F31 to F33, 2026-12-24): hold a widget, then drag its handles or use the buttons. Tried on the emulator with real Clock and Calendar widgets.
- **Letters in the app list** (F34 to F38, 2026-12-24): headings and a letter strip, tried on the emulator.
- **Swipe up to open the app list** (F40, F41, 2026-12-24): done and tested on Android 12 and 16 emulators. Released in 0.9-RC2.
- **Widget updates** (N3, 2026-12-28): the owner wants them instant, for car and lock widgets. Measured on both emulators: already shown within 28 ms, with the latest state there on return, so the launcher was not changed. `WidgetUpdateTest` guards this. Any delay left comes from the widget's own app, its server or the phone's battery limits. Not measured on the phone.
- **Apps on the home screen** (F42 to F46, 2026-12-27): hold an app in the app list to add it; it shares the widgets' rows. Tested on Android 12 and 16 emulators. **Not in 0.9-RC2**; released in 0.9-RC3. Known limit: apps do not stack beside a tall widget.
- **Drawer icon** (2026-12-24): made for the app and for Google Play (`store/`). **Not in 0.9-RC2**; released in 0.9-RC3.
- **Release APK:** about 132 KB signed, against a 1 MB limit. It was 83 KB before Android 12 became the minimum: from then on the build stores the code uncompressed, so Android can run it straight from the APK. Releases are signed with the key in `~/.config/clean-android-launcher/` on the owner's PC. It is backed up in a private repository of the owner's, and the copy there was compared and is identical.

Measured with the release build **before widget resizing and the letters were added**; not measured again since:

| | Target (N7) | Owner's phone | Emulator |
|---|---|---|---|
| Cold start | under 400 ms | 125 to 169 ms (116 to 135 ms after `cmd package compile`) | 355 to 382 ms |
| Warm start | under 150 ms | 27 to 38 ms | 23 to 33 ms |
| Scrolling the app list, first time | no dropped frames | 1 of 110 and 2 of 100 frames late | not measured |
| Scrolling the app list, again | no dropped frames | 0 late | not measured |
| Processor time while hidden for 30 s | none | not measured | none measurable |

Processor time of the 0.9-RC3 release build, 2 minutes each on the Android 16 emulator (2026-12-28), with clock, calendar and test widgets. The launcher's own process only; the emulator cannot measure real battery use:

| | No widget updates | 60 widget updates |
|---|---|---|
| Home screen showing | 20 ms | 330 ms (about 5 ms an update) |
| Another app open | 0 | 0 |
| Screen off | 0 | 0 |

**On the phone:** 0.9-RC2 from Google Play when last checked, on 2026-12-24. Whether it has updated to 0.9-RC3 is not known. The old copy, signed with the PC's debug key, was uninstalled first with the owner's agreement, because Android will not replace an app signed with another key. Its layout went with it. Updates now come through Play. Never run `connectedDebugAndroidTest`, `installDebug` or a debug build with the phone plugged in.

## 2. Checked by hand on the emulator

- Widgets: permission refused, setup cancelled, setup finished, two widgets.
- Widget resizing: dragging the corner and side handles, the narrower, wider and taller buttons, a clock and a calendar side by side, tapping a widget to open its app, sizes kept after a restart.
- The launcher killed while a widget's setup screen was open: the widget was still added.
- A real reboot: widgets and shortcuts were kept.
- Shortcuts: defaults, add, replace, move. Removed when the app is uninstalled, both while the launcher is running and while it is not.
- Light, dark and follow device, 7 columns, landscape, search, launching, App info.
- Adding and removing a work profile.
- Letters: tapping and sliding along the strip, search, the shortcut chooser, 8 columns, dark, landscape.

## 2a. Changed on the owner's phone

- **10-second unlock on the phone (2026-12-24): worked around with a phone setting.** At 17:34 `animator_duration_scale` was set from 1.0 to 0 over adb, with the owner's agreement. OPPO's launcher then answered no, and the next two unlocks into Launcher took 0.07 s each. Undo with `adb -s <phone id> shell settings put global animator_duration_scale 1`. Watch for it coming back, for example after a restart or an OPPO update. Background: On 2 of 3 unlocks with Launcher in front, Android logged `goingAwayTimeout` 10.5 s after the unlock. Launcher had resumed and drawn within 30 ms. OPPO's lock screen plays its unlock animation together with OPPO's own launcher (`LauncherOneShot` in the log), even when that is not the default home app. That animation timed out and the lock screen then waited for Android's 10-second limit. Neither of the 2 unlocks into OPPO's launcher did this. At least the 17:30 one was a fingerprint unlock. Each time the phone sleeps, OPPO's lock screen asks OPPO's launcher whether it can play the animation (`ask_launcher_oneshot`), and it said yes at 17:32 with Launcher as the default. Messages inside OPPO's launcher list what makes it say no, including `Animators disabled`, `hasClockView=false` (probably: no clock widget on OPPO's own home screen) and `isPowerSaveMode`. Setting the animator speed to 0 is the workaround in use. Removing the clock widget from OPPO's home screen might also work, but is untested. Nothing on that list is something Launcher itself can control. The phone has not been restarted since Launcher became the default. Don't disable OPPO's launcher: it also provides recent apps and gestures.

## 3. Not checked yet

- **Android 13, 14 and 15.** Not run. Android 12 and 16 are tested, and the phone has 17.
- **On the phone, by the owner:** swiping up, adding and resizing widgets (watch for the Back gesture at the right-hand edge), and locking and unlocking.
- Apps on the home screen, on the phone. Only tried on emulators.
- An update arriving through Play, and one with real widgets in place. Updates were only tested with the APKs, on emulators.
- Swiping up over a real widget that scrolls.
- Everyday use on the phone: the Back gesture, theme switching and battery use. Only start-up and scrolling were measured there.
- The unlock workaround (section 2a) after a phone restart, and with 0.9-RC3. The setting was still in place at 19:30 on 2026-12-24. It has been seen working on two unlocks.
- The occasional late frame on the first scroll, probably icons still being drawn. Not investigated.
- TalkBack.

## 4. Decisions

From the owner: speed, small storage and battery first; no animations; follow device/light/dark; icons per row in Settings; user-defined shortcuts; resizable widgets; app list grouped by starting letter, with **headings and a letter strip** (chosen on 2026-12-24 from three options; F34 to F38); Android releases of the last 6 years; documents, then tests, then code; apps are added to the home screen from the app's menu instead of by dragging, and share the widgets' rows (2026-12-27).

Assumed from the recommendations, **not explicitly confirmed by the owner** (marked [ASSUMED] in the documents): separate app list, no touch ripple, search, work-profile apps, wallpaper colours, up to 5 shortcuts, and an app being on the home screen only once (F46).

## 5. Building on this PC

`java` is not on the PATH, so set `JAVA_HOME` first:

```
export JAVA_HOME=~/.local/jdk/jdk-21.0.12.1+1
~/Android/Sdk/emulator/emulator -avd launcher-test &   # the launcher's own emulator, Android 16
#   launcher-test-31 is Android 12. Test on both.
./gradlew testDebugUnitTest          # unit tests
# Android tests, on the emulator only (gradlew connectedDebugAndroidTest and installDebug use EVERY connected device):
./gradlew assembleDebug assembleDebugAndroidTest
export ANDROID_SERIAL=emulator-5554
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w uk.damiendye.launcher.test/androidx.test.runner.AndroidJUnitRunner
./gradlew sizeBudgetCheck            # release APK must be 1 MB or less
```

Release builds are signed automatically (DESIGN.md section 6): `./gradlew assembleRelease` for GitHub, `./gradlew bundleRelease` for Google Play. Once the phone has the Play version, it is updated through Play, or with `adb -s <phone id> install -r` and a release APK. A debug build will be refused there.

- Just after the emulator starts, Android can take 10 seconds to report an app change, so `reportsAppChanges` waits up to 60.
- The Android tests clear the launcher's saved settings, so don't run them on a phone in daily use.
- To leave the emulators' saved state alone, start them with `-read-only -no-snapshot -no-window`, as on 2026-12-28. Everything done in them is then discarded. The `launcher-test` one holds the owner's copy of 0.9-RC2 as the default home app.
- If Android tests fail with "the launcher is not in front", look for a "System UI isn't responding" message from the emulator starting up. Close it and run them again.
- The Back and Home buttons beside an emulator window only work with `hw.keyboard = yes` in its `config.ini`.
- `auto-bench` is the AutoNavAlerts emulator. Leave it alone.

## 6. Waiting for the owner

- **Next: update the phone to 0.9-RC3 through Play**, and check that it keeps its widgets.
- **Then: how 0.9-RC3 behaves on the phone** (section 3), including how quickly the lock and car widgets change. Fix what turns up, then release again with a higher `versionCode`.
- Going public on Play: finish the app setup (store listing, privacy policy, content forms), run a closed test, then apply for production access. Probably 12 testers for 14 days, not confirmed in the account.
- Declare the trader status in Play Console by February 2027. Only the owner can do this.
- Is GPLv2 only right, or "version 2 or later"? Kotlin's library uses Apache 2.0, which the FSF says is not compatible with GPLv2 alone.
- Are the [ASSUMED] choices in section 4 all right?
