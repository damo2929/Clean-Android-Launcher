# Launcher: design

Status: version 0.9-RC4, 2026-12-28. Implements [REQUIREMENTS.md](REQUIREMENTS.md).

## 1. Technology choices (driven by N1, N8, N9)

| Choice | Picked | Rejected, and why |
|---|---|---|
| UI | Platform Views (`android.widget.*`), layouts in XML | Jetpack Compose: adds 2 to 4 MB, slower cold start, animates by default |
| Language | Kotlin, R8-shrunk stdlib (about 100 KB after shrinking) | Java: a little smaller, but more code to maintain |
| Theme base | `android:Theme.DeviceDefault.DayNight` / `Theme.Material` | AppCompat and Material Components: large libraries |
| App grid | Platform `GridView` (recycles views) | RecyclerView: adds a library, and its default item animator would have to be switched off |
| Storage | `SharedPreferences` (built in) | DataStore: pulls in coroutines and protobuf |
| Threads | One single-thread `Executor` for icon decoding, results posted to the main `Handler` | Coroutines library |
| App list source | `LauncherApps` (covers work profiles and change callbacks) | `PackageManager` queries plus a broadcast receiver |

Runtime dependencies: none apart from the Kotlin stdlib. Test-only dependencies: JUnit 4 and AndroidX Test (runner, core, ext-junit).

## 2. Screens

1. **Home** (`MainActivity`, `singleTask`, HOME filter). The wallpaper shows through. Widgets and apps fill rows from the top in one order, starting a new row when the next one doesn't fit, and scroll if they overflow. A fixed shortcut bar sits at the bottom: the user's chosen apps plus the "Apps" button. Long-pressing a shortcut offers Replace, Move left, Move right and Remove. Long-pressing an empty area, or the "Apps" button (for when widgets fill the screen), opens a plain menu: Add widget, Edit widgets, Add shortcut, Settings.
2. **App list.** A full-screen view inside `MainActivity` that is shown or hidden instantly with `View.VISIBLE`/`GONE` and no animation. It has a search box, a `GridView` with N columns, and the letter strip. A `GridView` cannot have a full-width row, so a letter heading is one cell followed by empty cells, and each group is filled up with empty cells to the end of its row. This keeps a single recycling view and no added library. It is opened with the "Apps" button or by swiping up. `HomeLayout`, the home view, watches every touch and takes it over once `SwipeUp` recognises a swipe (48 dp, mostly upwards, begun before the long-press time), so an icon under the finger does not open. It does not watch touches that start on something that can still scroll up, in the bottom gesture area, or while widgets are being edited. Back or Home returns to the home view.
3. **Widget picker.** A plain list of installed providers (label, app name, preview).
4. **Edit mode.** Opened by holding a widget, or from the home menu. A clear view (`WidgetEditOverlay`) covers the widgets, so they get no touches. It outlines the selected widget and draws three handles: side (width), bottom (height) and corner (both). Tapping another widget selects it. While dragging, only the outline changes; the widget is resized once, on release, which saves redrawing. A bar at the bottom has the same actions as buttons, plus move and remove. The handles are excluded from the system Back gesture, which would otherwise steal drags at the screen edge.
5. **Settings** (`SettingsActivity`). A row of buttons for the number of columns with a live sample row (a slider would animate), a shortcut bar editor (add, replace, reorder, remove), theme choice, device-colours toggle and a "Set as default home" link.

**[ASSUMED]** The app list is a separate view, as above. Alternative not taken: put the app grid directly on the home screen below the widgets, with no separate app list. This is one less screen and one less tap. The cost is that widgets and apps then compete for space.

**Icon.** App tiles rising out of an opening drawer. `store/icon.svg` is the original and `store/icon-512.png` is the Google Play version. The app's icon (`ic_launcher_foreground`) is the same drawing scaled into the adaptive-icon safe zone, and `ic_launcher_monochrome` is its shape for themed icons. It is original work, with no third-party artwork.

## 3. Module structure

Pure logic sits in classes with **no Android imports**, so it runs in fast JVM unit tests. Android glue is kept thin.

```
uk.damiendye.launcher
├── core/                      pure Kotlin, JVM-unit-tested
│   ├── GridConfig             columns clamp (3..8), icon size from cell width
│   ├── ThemeResolver          (ThemeMode, systemIsDark) -> isDark; ThemeMode <-> stored string
│   ├── WidgetLayout           immutable list of PlacedWidget and PlacedApp: add/remove/move/resize, rows, snapping, encode/decode
│   ├── AddWidgetFlow          steps for adding a widget (bind, permission, set-up); WidgetBinder is the seam to Android
│   ├── ShortcutBar            immutable list of app keys (component + profile): add/replace/remove/move, limit, encode/decode
│   ├── SwipeUp                tells a swipe up from other touches
│   ├── AppSections            starting letter for the device language, groups, and the grid's cells
│   ├── AppFilter              locale-aware sort, case/accent-insensitive search
│   └── Settings               data class + defaults
├── data/                      Android, instrumented-tested
│   ├── LauncherPrefs          (in Stores.kt, with the three stores) opens the launcher's one preferences file
│   ├── SettingsStore          SharedPreferences <-> Settings
│   ├── WidgetLayoutStore      SharedPreferences <-> WidgetLayout
│   ├── ShortcutBarStore       SharedPreferences <-> ShortcutBar; "not set yet" is distinct from "empty"
│   ├── DefaultShortcuts       resolves the device's phone, messages, browser and camera apps
│   ├── AppSource              LauncherApps -> List<AppEntry>, change callback
│   └── IconCache              LruCache sized to 1/8 of the memory class, decode on one executor
└── ui/
    ├── LauncherActivity       base of every screen: theme, no animations, system bars, menus
    ├── MainActivity           home, app list, shortcut bar
    ├── HomeLayout             the home view; notices the swipe up
    ├── HomeWidgets            widget host lifecycle, add/edit widgets, rows of widgets and apps
    ├── WidgetEditOverlay      outline, handles and dragging in edit mode
    ├── ShortcutEditor         shortcut menus and changes, shared by home and Settings
    ├── AppGrid                searchable grid and its adapter, no animation
    ├── WidgetPickerActivity
    ├── LetterStrip            the letters down the side; tap or slide to jump
    ├── AppPickerActivity      choose an app for a shortcut; reuses AppGrid
    └── SettingsActivity
```

## 4. Key flows

**Add widget.**
1. `allocateAppWidgetId`.
2. `bindAppWidgetIdIfAllowed`. If refused, launch `ACTION_APPWIDGET_BIND`.
3. If the provider has a configure activity, `startAppWidgetConfigureActivityForResult`.
4. On success, add to `WidgetLayout`. On cancel, `deleteAppWidgetId`.

The pending id is kept in `onSaveInstanceState`, so the flow survives process death. On start, host ids that are not in the stored layout are deleted, so a cancelled flow leaves no orphans.

**Shortcut bar.**
1. On first run nothing is stored, so `DefaultShortcuts` resolves the default apps and the result is saved.
2. After that only the stored list is used. An empty list means the user removed them all, so the defaults are not put back.
3. `onPackageRemoved` drops that app's shortcuts. `onPackagesUnavailable` keeps them. Removals missed while the launcher wasn't running are caught when the app list loads.

Phone, messages, browser and camera are found by resolving their standard intents, so the manifest `<queries>` block needs an entry for each.

**Apps on the home screen (F42 to F47).**
- They are kept in the same ordered list as the widgets, and in the same `widgets` preference: `app:package/class/profile` beside `id:height:columns`. Older layouts read unchanged. 0.9-RC2 skips the entries it doesn't know.
- An app's cell is as tall as its icon and one line of text, so it grows with the font size (N13). A row is as tall as its tallest item.
- **Beside a tall widget (F47).** `WidgetLayout.rows` gives each row as columns: a widget, or apps stacked top to bottom. Once the first line is full, further apps go under the apps on it, line by line, while a whole line still fits in the height of the row's tallest widget. The height of an app's cell depends on the font, so `HomeWidgets` measures the cells and gives them all the same height, which keeps the lines straight. Nothing about this is stored. **Limit:** only apps stack. A widget always starts at the top of a row, so a short widget leaves the space under it empty.
- Uninstalled apps are dropped at the same two moments as shortcuts: `onPackageRemoved`, and when the app list loads.
- Edit mode selects widgets only. Apps have their own menu.

**Theme.**
- `UiModeManager.setApplicationNightMode` applies the choice to the window theme and to hosted widgets. The system persists it.
- "Follow device" means `MODE_NIGHT_AUTO`. When the device switches, Android redraws the screen by itself. The app list and icons are kept in `LauncherApp`, so nothing is loaded again.

**Back.** From Android 16, apps targeting API 36 no longer get `onBackPressed`. The app list therefore registers an `OnBackInvokedCallback` on Android 13+ while it is open, and uses `onBackPressed` below that.

**App list changes.** `LauncherApps.Callback` drops the changed package's icons and reloads the list on the worker thread. If the home screen is hidden, the reload waits until it is shown (N2). Profiles being added, paused or removed are not reported app by app, so the profiles and their state are compared each time the home screen is shown.

**Backup.** Switched off, because widget ids are only valid on the device that made them.

**No animation.**
- `android:windowAnimationStyle="@null"` and `windowDisablePreview` in the theme.
- App launch uses `ActivityOptions.makeCustomAnimation(ctx, 0, 0)`.
- `GridView` has no layout animation.
- Pressed state is a static colour selector, not a ripple.

## 5. Tests

Tests were written before the code. See [TESTING.md](TESTING.md) for all of them, what they cover, and what is not tested.

## 6. Releases

1. Set `appVersion` and raise `versionCode` in `app/build.gradle.kts`, and run `./gradlew updateSbom`.
2. Run `./gradlew check` and the Android tests ([TESTING.md](TESTING.md)), then commit.
3. Run `./gradlew assembleRelease` on the clean commit and try that exact APK on an emulator.
4. Tag the commit `v<version>`, and publish the APK, its SHA-256 checksum and the SBOM on GitHub. Release candidates are marked as pre-releases.

**Signing.** Android only installs an update that is signed with the same key as the version before it. The key is therefore never in this repository, and losing it would mean every user has to uninstall before updating. The build looks for `~/.config/clean-android-launcher/signing.properties`, or the file named by `LAUNCHER_SIGNING`. Without it the release APK is unsigned, and everything else still works.
