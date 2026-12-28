# Clean Android Launcher

A small, fast home screen for Android. It opens your apps, holds your widgets, and otherwise stays out of the way.

- **Fast and tiny.** The whole app is about 0.1 MB.
- **Easy on the battery.** It does nothing in the background.
- **No animations.** Everything appears instantly.
- **No news feed.** Many built-in home screens come with news, suggested apps or promoted content. This one shows only what you put there.
- **Private.** It collects no data about you, and has no adverts and no tracking.
- **Saves your mobile data.** It never uses the internet, so it uses none of your data allowance.

> **This app was developed by an AI agent.** The code, tests and documents were written by Anthropic's Claude, using Claude Code, under the direction of a person who decided what the app should do. It has been tested as described in [TESTING.md](TESTING.md), but the code has not had an independent human review. Please bear that in mind when deciding whether to use it.

## What you need

A phone or tablet with **Android 12 or newer**.

## Installing it

> **This is a release candidate**, version 0.9-RC4. It is meant for trying out before version 1.0.

1. On your phone, open the [Releases page](https://github.com/damo2929/Clean-Android-Launcher/releases) and download the file ending in **.apk**.
2. Open the file. Android may ask you to allow installing apps from your browser.
3. Tap **Install**.

You can also [build it yourself](#building-it-yourself).

Then make it your home screen:

1. Open **Launcher settings** from your list of apps.
2. Tap **Choose the default home app**.
3. Pick **Launcher**, then press Home.

**To go back to your old home screen**, choose it in the same place, or uninstall Launcher.

## Using it

### Apps
- **Swipe up** anywhere on the home screen, or tap the **grid button** at the bottom right, to see all your apps, grouped by first letter. Start a little above the bottom edge, because Android uses the edge itself to go Home. If a widget under your finger can scroll, it scrolls instead.
- Tap or slide along the **letters on the right** to jump to a letter.
- Type in the **search box** to find an app by name.
- **Hold an app** to add it to your home screen, see its app info, or uninstall it.

### Apps on the home screen
- **Add one:** hold it in the list of apps and choose **Add to home screen**. It goes after your widgets and other apps, and fills the space beside a tall widget.
- **Move or remove one:** hold it on the home screen. Removing it there does not uninstall it.

### Shortcuts at the bottom
The row starts with your phone, messages, browser and camera apps. **Hold a shortcut** to replace, move or remove it, or to add another. You can have up to five.

### Widgets
- **Add one:** hold an empty part of the home screen, or the grid button, and choose **Add widget**.
- **Resize one:** hold the widget, then drag the round handles. Narrow widgets sit side by side.
- **Move or remove one:** hold the widget and use the buttons at the bottom of the screen. Tap **Done** when you have finished.

### Settings
Hold an empty part of the home screen, or the grid button, and choose **Settings**. You can change:

- the number of icons in each row, from 3 to 8
- the theme: follow the device, light or dark
- whether the colours come from your wallpaper
- your shortcuts
- your default home app

## Privacy and mobile data

- **No data is collected.** Launcher does not record what you do, which apps you use or anything else about you. There are no accounts, adverts, statistics or crash reports.
- **No outside data is used.** Everything it shows comes from your own device. It downloads nothing and uses none of your mobile data.
- **Android enforces this.** Launcher does not have Android's internet permission, so it cannot go online even by mistake.
- **Your settings stay with you.** Your layout and settings are kept only on your device, and are deleted if you uninstall Launcher.

The apps you open, and the widgets you add, belong to other people and follow their own rules. A weather widget, for example, may still use the internet through its own app.

The only permission it asks for lets it open Android's own uninstall screen.

Your settings are not included in Android backups, because saved widgets only work on the device they were made on.

## Good to know

- **Android draws the animation when an app opens**, and a launcher can't fully turn it off. Android's own **Remove animations** setting can.
- **Some OPPO phones can take 10 seconds to unlock.** This was seen on one phone with Android 17. The phone's lock screen waits for an animation from OPPO's own launcher, even when that is not your home screen. Setting **Animator duration scale** to **off** in Developer options cured it in our tests. It also turns off many animations in other apps.
- **Very small widgets can look cramped.** Launcher lets you make a widget smaller than its maker intended.

## Building it yourself

You need a JDK (version 21) and the Android SDK.

```
git clone https://github.com/damo2929/Clean-Android-Launcher.git
cd Clean-Android-Launcher
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## For developers

- [REQUIREMENTS.md](REQUIREMENTS.md): what the app must do
- [DESIGN.md](DESIGN.md): how it is built, and why
- [TESTING.md](TESTING.md): every test, and what has not been tested
- [DEPENDENCIES.md](DEPENDENCIES.md) and [sbom.cdx.json](sbom.cdx.json): all third-party parts and their licences
- [CHECKPOINT.md](CHECKPOINT.md): the current state of the work

## Licence

Copyright (C) 2026 Damien Dye

This program is free software; you can redistribute it and/or modify it under the terms of the **GNU General Public License, version 2**, as published by the Free Software Foundation.

It is distributed in the hope that it will be useful, but **without any warranty**; without even the implied warranty of merchantability or fitness for a particular purpose. See [LICENSE](LICENSE) for the full terms.

The app also contains parts of the Kotlin standard library (JetBrains) and some Material icon shapes (Google), both under the Apache License 2.0.
