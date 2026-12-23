<p align="center">
  <img src="docs/logo.svg" width="120" alt="AutoClicky logo">
</p>

<h1 align="center">AutoClicky</h1>

<p align="center"><b>Do it once, let your phone repeat it. AutoClicky records your taps, swipes and gestures in any app and plays them back exactly. Fully offline.</b></p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0--or--later-blue" alt="License: GPL-3.0-or-later"></a>
  <a href="#install"><img src="https://img.shields.io/badge/Platform-Android%2016%2B-3DDC84" alt="Platform: Android 16 or newer"></a>
  <a href="docs/DEVELOPMENT.md"><img src="https://img.shields.io/badge/Language-Kotlin-7F52FF" alt="Language: Kotlin"></a>
  <a href="#privacy"><img src="https://img.shields.io/badge/Internet%20permission-none-1F5F5B" alt="No internet permission"></a>
  <a href="https://github.com/notoriouzz/AutoClicky/releases/latest/download/AutoClicky.apk"><img src="https://img.shields.io/badge/Download-APK-3D5AFE" alt="Download the APK"></a>
</p>

---

## Features

- **One record button** for taps, swipes, long presses and gestures with several fingers, all in one recording.
- **You choose the moment.** Get a recording ready, open the app you need it in, and tap play in the floating bar.
- **Exact recording with [Shizuku](https://shizuku.rikka.app/).** The app you record in keeps responding normally. It also works without Shizuku, see [Good to know](#good-to-know).
- **Playback that stays in time.** Speed from 0.5× to 4×, any number of rounds or endless, a pause between rounds, and small random variations if you like.
- **Editing.** Change the wait, duration and position of an action. Move, duplicate or delete it, shorten long pauses, and undo.
- **Recording settings.** Countdown, pause, visible touches, and cutting the silence at the start and end.
- **Stop at any time.** Touch the screen, press volume down, or turn the screen off.
- **Your recordings stay.** Nothing is deleted automatically, and you can export and import recordings as files.
- **Light and dark theme**, in **English and Dutch**.

The [user guide](USER_GUIDE.md) explains how everything works.

## Screenshots

| Recordings | Edit a recording | In any app | Settings |
|---|---|---|---|
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="200" alt="List of recordings"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="200" alt="Speed, repeat and actions of a recording"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="200" alt="Floating bar above another app"> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="200" alt="Settings"> |

## Install

1. On your Android phone (Android 16 or newer), tap the **Download** badge above. You can also open the [latest release](https://github.com/notoriouzz/AutoClicky/releases/latest) and download **AutoClicky.apk**.
2. Open the file. Android may ask you to allow installing apps from this source. Google Play Protect may warn about an unknown app, because AutoClicky doesn't come from the Play Store.
3. Open **AutoClicky** and tap **Open settings**. Turn on **accessibility access** for AutoClicky, because Android only lets an app perform touches in other apps that way.
4. **Is the switch grey, or does Android say "Restricted setting"?** Open the phone's Settings → Apps → AutoClicky, tap **⋮** at the top right and choose **Allow restricted settings**. Then try step 3 again.
5. Optional: set up [Shizuku](https://shizuku.rikka.app/) for exact recording. The settings of AutoClicky show the next step.

**Updating:** install the new version over the old one. Your recordings stay, except when you come from version 1: version 2 is a new app inside and can't read those recordings.

## Good to know

- **Without Shizuku**, an app responds only after you lift your finger while you record. It can lag behind when you tap and swipe quickly.
- **With Shizuku**, you have to start Shizuku again after each restart of your phone. Until then AutoClicky records without it.
- A recording plays at the positions where you recorded it. It adapts to another screen size, but not to the other orientation.
- Touching the screen to stop also touches the app underneath.
- Tested on a Galaxy S22+ with Android 17. Other phones have not been tested yet.
- Some games and apps don't allow automation. Check their rules first.

## Privacy

AutoClicky has no account, no internet permission, no ads and no tracking. It can't read what is on your screen. Read the full [privacy statement](PRIVACY.md).

## Support

Enjoying the app? You can buy me a coffee on Ko-fi:

[![Support me on Ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/tartaruzz)

Found a problem? Open an issue in this repository, with your phone, Android version, whether you use Shizuku, and the app where it happened.

## For developers

The source code is in this repository. See [how to build, test and release](docs/DEVELOPMENT.md) and the [design](docs/DESIGN.md).

## License

© 2026 Notoriouzz. AutoClicky is free software under the [GNU General Public License v3.0 or later](LICENSE). Playing gestures builds on Smart AutoClicker (Klick'r) by Kevin Buzeau. That project and the open-source components are listed in the [third-party notices](THIRD_PARTY_NOTICES.md).
