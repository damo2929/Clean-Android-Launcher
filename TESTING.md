# Testing

How Clean Android Launcher is tested, and what has not been tested. Requirement numbers refer to [REQUIREMENTS.md](REQUIREMENTS.md).

**Last full run:** 2026-12-28, for 0.9-RC4. All 155 automated tests passed: the 101 unit tests on a PC, and the 54 Android tests on Android 12 and Android 16 emulators.

## 1. Unit tests (101)

These check the app's logic. They need no device and take a few seconds.

```
./gradlew testDebugUnitTest
```

| Test class | Tests | Requirements | What it checks |
|---|---|---|---|
| `GridConfigTest` | 6 | F18 | clamp below 3 and above 8, default 5, icon size limits |
| `ThemeResolverTest` | 6 | F19, F20 | all 3 modes × system light/dark; unknown stored value → SYSTEM |
| `WidgetLayoutTest` | 37 | F6 to F9, F31, F33, F42 to F47 | widgets and apps: add (duplicate id replaced), remove, move at both ends, width and height limits, snapping, rows, apps stacked beside tall widgets, encode/decode round trip, old text without widths, corrupt string → empty/skips bad entries, uninstalled apps dropped and paused profiles kept |
| `AddWidgetFlowTest` | 9 | F4, F5 | bind, permission and set-up paths; every cancelled path releases the id; resuming after process death |
| `ShortcutBarTest` | 18 | F25, F27 to F30 | add, replace, remove, move at both ends, limit reached, duplicate app rejected, encode/decode round trip, corrupt entries skipped |
| `AppSectionsTest` | 9 | F34, F35 | letters with accents, numbers and symbols, several languages; one heading per letter; empty cells for every column count |
| `SwipeUpTest` | 8 | F40, F41 | how far, how straight and how soon a swipe must be, other directions, long press, cancelled touches |
| `AppFilterTest` | 8 | F11, F15 | locale sort, case-insensitive and accent-insensitive search, empty query returns all |

## 2. Android tests (54)

These run inside Android, with real screens, touches and storage. **They clear the launcher's settings, so use an emulator and never a phone you rely on.** Gradle's `connectedDebugAndroidTest` runs on every connected device, so the commands below name one.

```
./gradlew assembleDebug assembleDebugAndroidTest
export ANDROID_SERIAL=emulator-5554
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w uk.damiendye.launcher.test/androidx.test.runner.AndroidJUnitRunner
```

| Test class | Tests | Requirements | What it checks |
|---|---|---|---|
| `SettingsStoreTest` | 3 | F18, F19, F21, F23 | defaults, round trip, values persist across new instances |
| `WidgetLayoutStoreTest` | 2 | F9 | round trip and survives a new instance |
| `ShortcutBarStoreTest` | 3 | F27, F28 | not-set and empty are distinct, order persists across new instances |
| `DefaultShortcutsTest` | 1 | F27 | resolved apps are launchable, missing ones are left out, defaults are not restored after the user clears the row |
| `HomeIntentTest` | 1 | F1 | HOME intent resolves to `MainActivity` |
| `ManifestTest` | 2 | N2, N4, N19 | only the uninstall permission is requested; no services, receivers or providers (N2, N4) |
| `HomeScreenTest` | 8 | F18, F24, F34, F36, F37, F39, N6 | app list opens and closes with Back and Home, Home does not recreate the screen, chosen columns and shortcuts are shown, letter headings, jumping with the strip, no headings while searching |
| `SwipeUpGestureTest` | 8 | F40, F41 | opens from empty space, shortcuts and widgets, before the finger lifts; a page that scrolls goes first; nothing while editing, in other directions or from the bottom edge |
| `WidgetEditTest` | 8 | F8, F31, F32 | side by side, holding a widget starts editing, dragging each handle, the buttons, removing |
| `HomeAppsTest` | 6 | F42 to F47 | adding from the app's menu, not offered twice, beside a widget, stacked beside a tall one, tapping opens it, moving and removing, uninstalled apps go |
| `WidgetUpdateTest` | 3 | N3 | with a real widget from another process: its updates are shown at once (measured 1 to 28 ms), the latest state is there on returning to the home screen, and tapping its button updates it at once (measured 24 to 130 ms, most of it in the widget's own app) |
| `AppSourceTest` | 4 | F11, F13, F17 | the list contains the system Settings app and launcher settings, has no duplicates, and reports changes |
| `ThemeSwitchTest` | 1 | F19, F20 | the home screen follows every theme change made in Settings, several times over |
| `NoAnimationTest` | 4 | N1 | resolved theme has a null window animation style; GridView has no layout animation; no view lifts or ripples when pressed |

The screen must be unlocked, and **Launcher must not be the emulator's default home app**: Android 12 will not let a test close the current home screen. Just after an emulator starts, Android can take 10 seconds to report an app change, so `AppSourceTest` waits up to 60.

## 3. Build checks

| Command | Requirement | What it checks |
|---|---|---|
| `./gradlew sizeBudgetCheck` | N8 | Fails if the release APK is over 1 MB. Last result: 134,701 bytes. |
| `./gradlew checkSbom` | N21 | Fails if the list of third-party parts is out of date. See [DEPENDENCIES.md](DEPENDENCIES.md). |
| `./gradlew lintDebug` | – | Android's own code checks. No errors. |

## 4. Checks done by using the app

Done on an Android 16 emulator with the release build on 2026-12-24 (apps on the home screen: 2026-12-27), by a script that taps the screen like a user and reads back what is shown.

| Area | Requirements | What was checked | Result |
|---|---|---|---|
| Home | F1, F39 | Is the home app; Home and Back close the app list; Back never leaves the home screen | Pass |
| Swipe up | F40, F41 | Opens the app list, also on Android 12; the bottom edge still goes Home with gesture navigation; swiping up to unlock the device does not open it | Pass |
| Shortcuts | F24 to F30 | First-run apps, open, move, remove, replace, add, limit of five | Pass |
| Apps on the home screen | F42, F44, F45 | Add three from the app list, kept after a restart, open one, remove one and still find it in the app list | Pass |
| App list | F11 to F15 | Open an app, app info, a newly installed app appears, uninstall | Pass |
| Letters | F34 to F38 | Headings, tapping and sliding along the strip, none while searching, also in the app chooser | Pass |
| Uninstalled app | F29 | Its shortcut disappears; a switched-off app's shortcut stays | Pass |
| Adding widgets | F3, F4, F5 | Setup finished, setup cancelled, permission given and refused | Pass |
| Editing widgets | F6 to F8, F31, F32 | Hold to edit, drag width and height, side by side, move, remove | Pass |
| Missing widget | F10 | A placeholder is shown and can be removed | Pass |
| Settings | F17 to F22 | 3 and 8 icons per row, light, dark, follow device, wallpaper colours, default home screen, opening Settings again afterwards | Pass |
| Work profile | F16, F29 | Its apps are listed; a paused profile keeps its shortcuts | Pass |
| Removed work profile | F16, F29 | Its apps and shortcuts go, even if the profile was paused first | Pass |
| Tablet-sized screen | N12 | Home screen and app list | Pass |
| Double text size | N13 | App list and Settings | Pass |
| Device restart | F9, F23, F28 | Widgets, their sizes and the shortcuts are kept | Pass |

Earlier the same day, by hand: the launcher was stopped by force during a widget's setup and carried on (F4), and landscape worked (N12).

## 5. Speed

Measured with the release build **before widget resizing and the letters were added**. Not measured again since.

| | Target (N7) | OPPO CPH2791, Android 17 |
|---|---|---|
| Cold start | under 400 ms | 125 to 169 ms |
| Warm start | under 150 ms | 27 to 38 ms |
| Scrolling the app list | no dropped frames | 1 to 2 late frames in about 100 the first time, none after that |

On the emulator, the hidden launcher used no measurable processor time in 30 seconds (N2).

## 6. Known problems

- **10-second unlock on an OPPO phone.** Caused by the phone's lock screen, not by the launcher. The README has a workaround.

## 7. Bugs found by testing, and fixed

| Bug | Found by |
|---|---|
| Pressing Home left an open menu on the screen | Using the app |
| Apps from a removed work profile stayed in the list; later, also its shortcuts if the profile was paused first | Using the app |
| Choosing Settings could reopen Android's default-home screen | Using the app |
| Dragging a widget's side also changed its height slightly | Using the app |
| Tapping a letter did not move the list | `HomeScreenTest` |
| One settings button still had Android's press animation | Looking at a screenshot |

## 8. Not tested

- Android 13, 14 and 15.
- Resizing widgets and swiping up on a real phone.
- Swiping up on a real widget that scrolls, such as a mail list. The scrolling page around the widgets is tested.
- Battery use over a day.
- TalkBack and other accessibility tools.
- Languages other than English on a device. Sorting and letters are unit tested for German, Swedish and Russian.
