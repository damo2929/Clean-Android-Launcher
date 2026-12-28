# Launcher: requirements

Status: version 0.9-RC3, 2026-12-28. Every requirement below is implemented. [TESTING.md](TESTING.md) shows how each one is checked, and [DESIGN.md](DESIGN.md) how it is built.

Requirement numbers never change, so they are not always in order. Items marked **[ASSUMED]** were chosen by the developer's recommendation and have not been explicitly confirmed by the owner.

## 1. Purpose

A minimal Android home-screen app that launches applications and hosts widgets. Its main quality goals are speed, small storage use and low battery use.

## 2. Functional requirements

### Home screen
- **F1** The app can be chosen as the device's home app (HOME intent).
- **F2** The home screen shows the device wallpaper behind its content.
- **F3** The user can add widgets to the home screen from a list of the widgets installed on the device.
- **F4** Widgets that need set-up open their configuration screen when added. If the user cancels, the widget is not added and its id is released.
- **F5** If the system asks for permission to bind a widget, the launcher requests it. If permission is refused, the widget is not added.
- **F6** The user can remove a widget.
- **F7** The user can reorder widgets (move earlier or later).
- **F8** The user can resize a widget in both directions by dragging its edges or corner. Sizes snap to a grid: the screen is 6 columns wide, and heights go in steps of 20 dp.
- **F31** Widgets that are narrow enough sit side by side.
- **F32** Holding a widget starts editing with that widget selected. Buttons do the same as dragging, for anyone who can't drag.
- **F33** Widgets placed before widths existed keep their height and stay full width.
- **F9** Widgets and their order survive a reboot and a launcher restart.
- **F10** A widget whose provider has been uninstalled shows a placeholder that can be removed.
- **F39** Pressing Home closes anything open on top of the home screen: the app list, a menu, or widget editing. Back does the same, and never leaves the home screen.
- **F40** Swiping up anywhere on the home screen opens the app list, as soon as the finger has moved far enough and without waiting for it to lift. The list appears instantly (N1). The "Apps" button does the same, for anyone who can't swipe.
- **F41** The swipe never gets in the way of anything else. If the widget or page under the finger can still scroll up, it scrolls instead. A swipe does nothing while widgets are being edited or after a long press, and one that starts in Android's own gesture area at the bottom edge is left to Android. (With three-button navigation, Android itself passes on a swipe that slides up off the buttons, so that one does open the list.)

### Apps on the home screen
- **F42** Holding an app in the app list offers "Add to home screen" in its menu (F14). The app is then on the home screen as an icon with its name, and tapping it launches the app. (Chosen by the owner on 2026-12-27 instead of dragging.)
- **F43** Apps share the widgets' rows, in one order (decided by the owner, 2026-12-27). An app is one of the 6 columns wide, and a new one goes last. There is no limit on their number; the page scrolls.
- **F47** Apps fill the free space beside a tall widget: when the row's first line is full, the next apps go on further lines there, for as many whole lines as the widget is tall. This works with the widget on the left, on the right or in the middle. Their order does not change. (Asked for by the owner on 2026-12-28.)
- **F44** Holding an app on the home screen offers Move earlier, Move later and Remove from home screen. Removing it does not uninstall the app.
- **F45** Apps on the home screen and their order survive a reboot and a launcher restart. They follow the same rule as shortcuts when an app is uninstalled or temporarily unavailable (F29). Home screens made before this feature are kept as they are.
- **F46** **[ASSUMED]** An app can be on the home screen once, and may be in the shortcut bar as well. The menu does not offer to add one that is already there. The app list stays open after adding, with a short message, so that several can be added in a row.

### Shortcut bar
- **F24** A fixed row of app shortcuts sits at the bottom of the home screen. Tapping one launches the app.
- **F25** The user defines which apps are in the row: add, replace, remove and reorder.
- **F26** Shortcuts can be changed by long-pressing one on the home screen, or from Settings.
- **F27** On first run the row is filled with the device's own default phone, messages, browser and camera apps. Any the device doesn't have are left out. Once the user changes the row, the defaults are never put back.
- **F28** The shortcuts and their order survive a reboot and a launcher restart.
- **F29** If a shortcut's app is uninstalled, the shortcut is removed. If the app is only temporarily unavailable (being updated, or its work profile is paused), the shortcut is kept.
- **F30** **[ASSUMED]** The row holds 0 to 5 shortcuts, plus the fixed "Apps" button. This is separate from the "icons per row" setting.

### Apps
- **F11** The launcher lists every launchable app on the device, sorted by name using the device locale.
- **F12** Tapping an app launches it.
- **F13** The list updates when an app is installed, removed or updated, with no restart needed.
- **F14** Long-pressing an app offers "App info" and, unless the app is built into the device, "Uninstall".
- **F15** **[ASSUMED]** A search box at the top of the app list finds apps by any part of their name, ignoring capitals and accents.
- **F16** **[ASSUMED]** Apps in a work profile are listed too, with the system badge.
- **F34** The app list is grouped by starting letter, with a heading for each letter that has apps. Accented letters follow the device language: "Ä" is under A in English and German, and has its own heading in Swedish.
- **F35** Apps whose name starts with a number or symbol are grouped under "#", at the top.
- **F36** A strip of letters down the side of the app list jumps to that letter, by tapping it or sliding along it. It only shows letters that have apps. The jump is instant (N1).
- **F37** While searching, the results are shown without headings or the strip.
- **F38** The same headings and strip are shown when choosing an app for a shortcut.

### Settings
- **F17** The settings screen opens from the home screen (long press → Settings). It also appears as an entry in the app list.
- **F18** The user can choose how many icons are shown in each row: 3 to 8, default 5. The change applies straight away.
- **F19** The user can choose the theme: **Follow device** (default), **Light** or **Dark**.
- **F20** With "Follow device", the launcher switches between light and dark when the device setting changes, with no restart.
- **F21** **[ASSUMED]** An option to take the colour palette from the wallpaper ("Material You"), on by default.
- **F22** A shortcut opens the system screen for choosing the default home app.
- **F23** Settings survive a reboot.

## 3. Non-functional requirements

### Performance and battery
- **N1** No animations of the launcher's own: no transitions, no slides, no fades, no list item animations. Window animations are switched off in the theme.
  - Limit: the system draws the app-open animation itself, and a launcher cannot fully disable it. The system setting "Remove animations" does disable it.
  - **[ASSUMED]** The touch ripple is an animation too, so a plain pressed colour is used instead. Scroll bars, which fade, are hidden.
- **N2** No background work while the home screen is not visible. This means no services, no alarms, no WorkManager, no wakelocks and no polling. App-list changes arrive through the system callback only.
- **N3** Widget updates are listened for only while the home screen is visible (`startListening` in `onStart`, `stopListening` in `onStop`). While it is visible, an update is shown at once, and on returning to it the latest state is already there, never an old one. This matters for widgets that control locks and cars. How soon the widget's own app learns of a change is up to that app and Android.
- **N4** No network access. The `INTERNET` permission is not declared, so the launcher uses none of the user's data allowance.
- **N19** No data is collected: no analytics, adverts, accounts, crash reporting or usage records. The launcher uses no external data, and everything it stores stays on the device. The README tells users this.
- **N5** Icons are decoded at display size, off the main thread, into a memory-bounded cache.
- **N6** Pressing Home from the launcher itself shows the home screen without reloading anything.
- **N7** Targets, measured on the owner's phone (OPPO CPH2791, Android 17, 120 Hz):
  - cold start under 400 ms
  - warm start under 150 ms (`adb shell am start -W`)
  - no dropped frames when scrolling the app list (`adb shell dumpsys gfxinfo`)

### Size
- **N8** Release APK of 1 MB or less. Minified with R8, resources shrunk.
- **N9** No runtime libraries beyond the Kotlin standard library. Test-only libraries are allowed, because they don't ship in the APK.
- **N10** Data stored is a few KB of preferences. There are no databases and no icon files on disk.

### Compatibility
- **N11** Supports the Android releases of the last 6 years (decided by the owner, 2026-12-24). In December 2026 that is Android 12 (API 31, October 2021) to Android 17. Android 11 (September 2020) and older are not supported. Raise the minimum as releases pass 6 years.
- **N12** Works in portrait and landscape, and on phones and tablets.
- **N13** Text and icons follow the system font size and display size settings.

### Quality
- **N14** Logic is written test-first. Pure logic has JVM unit tests. System behaviour has instrumented tests on an emulator.

- **N15** Every requirement is covered in [TESTING.md](TESTING.md), by an automated test or a written check done by hand.

### Content
- **N20** No news feeds, suggested apps, promoted content or web search. The home screen shows only what the user put there, and the app list shows only the apps on the device.

### Licence and openness
- **N16** The app is free software under the GNU General Public License, version 2.
- **N17** The README is written for people who use the app, and says plainly that the app was developed by an AI agent.
- **N21** Every third-party component is listed with its version and licence, in [DEPENDENCIES.md](DEPENDENCIES.md) and in a CycloneDX SBOM (`sbom.cdx.json`). The SBOM is made by the build, which fails if it is out of date.
- **N18** No personal details, signing keys or built apps are kept in the public repository.
