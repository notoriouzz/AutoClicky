# AutoClicky

Record what you do on your Android screen and play it back exactly: taps, swipes, long presses and gestures with several
fingers, in any app.

> **New here?** Read the **[user guide](USER_GUIDE.md)**.

AutoClicky has no ads and no internet access, and it can't read what is on your screen.
Made by **Notoriouzz** — <https://github.com/notoriouzz/AutoClicky>. Support: <https://ko-fi.com/tartaruzz>.

## Features

- **One record button** for every kind of touch, with a countdown, pause, a live action counter and visible touches.
- **Exact recording with [Shizuku](https://shizuku.rikka.app/)**: the app you record in keeps responding normally.
  Without Shizuku, AutoClicky forwards each gesture after you lift your fingers.
- **Playback on a fixed timeline**, so delays don't add up. Speed 0.5× to 4×, any number of rounds or endless, a pause
  between rounds, and optional random variation.
- **Editing**: change the wait, duration and position of an action, move, duplicate or delete it, shorten long pauses,
  and undo.
- **Stop at any time**: touch the screen, press volume down, or turn the screen off.
- **Nothing is deleted automatically.** Recordings can be exported and imported as JSON files.
- English and Dutch, light and dark theme.

## Requirements

| Tool | Version |
|---|---|
| Android Studio | latest (AGP 9 project) |
| JDK | 21+ (Gradle daemon JVM is pinned by `gradle/gradle-daemon-jvm.properties`) |
| Gradle | 9.6.0 (wrapper included) |
| Android Gradle Plugin | 9.5.1 (built-in Kotlin 2.2.10) |
| Android SDK | platform 37 (compile/target), device or emulator with **API 36+** |

The app targets `minSdk 36`, `targetSdk 37` and uses only APIs available on those versions (no desugaring needed).

## Build and test

The SDK location comes from `local.properties` (`sdk.dir=...`).

```bash
# Debug APK
./gradlew :app:assembleDebug          # Windows: gradlew.bat :app:assembleDebug

# Unit tests (touch reading, recording, editing and playback timing)
./gradlew :app:testDebugUnitTest

# Release APK (R8 + resource shrinking)
./gradlew :app:assembleRelease
```

Outputs:

- `app/build/outputs/apk/debug/app-debug.apk` (its own app id, so it installs next to the released app)
- `app/build/outputs/apk/release/app-release.apk` — signed and installable (see below)
- `app/build/outputs/apk/release/app-release-unsigned.apk` — only when no signing credentials are available

### Release signing

The release APK is signed with a keystore that is **not** part of this repository. Credentials are read from the
git-ignored `keystore.properties` in the repository root:

```properties
storeFile=C:/path/to/autoclicky-release.jks
storePassword=…
keyAlias=autoclicky
keyPassword=…
```

or from the `AUTOCLICKY_KEYSTORE`, `AUTOCLICKY_KEYSTORE_PASSWORD`, `AUTOCLICKY_KEY_ALIAS` and
`AUTOCLICKY_KEY_PASSWORD` environment variables (handy for CI). Without them the release build stays unsigned and cannot
be installed on a device. Keystores, `keystore.properties` and `*.jks` are listed in `.gitignore`: never commit them,
and keep a safe backup — Android refuses to update an app whose APK is signed with a different key.

## Install

Download the signed APK from the **Releases** page and open it. AutoClicky needs **Android 16 (API 36) or newer**.
Then turn on its accessibility service, which the app asks for.

## How it works

```
ExactSource  (Shizuku: reads /dev/input) ─┐
RelaySource  (full screen window)        ─┴─> RecordingSession ──> Recording (JSON file)
                                                                       │
                         GestureDispatcher <── Player <── Pass <───────┘
                 (AccessibilityService.dispatchGesture)
```

| Package | Contents |
|---|---|
| `model` | The recording, its edits and its storage: one JSON file each, in `files/recordings` |
| `input` | From raw touchscreen events or window events to actions |
| `shell` | The reader that Shizuku starts with the rights of `adb shell`, and the connection with it |
| `record`, `play` | Recording and playing |
| `overlay` | The windows above other apps: floating bar, touch trail, touch watcher |
| `service` | The accessibility service and what lives as long as it does |
| `ui` | The screens |

Why there are two ways to record: Android doesn't let an ordinary app see touches that go to another app. Shizuku can,
because `adb shell` may read the touchscreen. Without it, a window has to receive the touches and repeat them, and
Android cancels a repeated gesture as soon as a real finger touches the screen. So it can only repeat after the lift.
The window opens only at the points where the repeated gesture starts, so the next touch is still recorded.

## Known limitations

- Shizuku has to be started again after each restart of the phone. AutoClicky falls back to forwarding until then.
- Without Shizuku, a new touch interrupts the gesture that is being forwarded. Everything is recorded, but the app can
  lag behind, or receive part of a swipe twice, when you don't wait for it.
- A recording plays at the positions it was recorded at. It scales to another screen size, but not to the other
  orientation.
- Touching the screen to stop also touches the app underneath.
- A gesture is limited to what Android can play: at most ten fingers.

## License

AutoClicky is licensed under the **GNU General Public License v3.0 or later**, see [`LICENSE`](LICENSE). The gesture
playback is derived from Smart AutoClicker (Klick'r), see [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md). Whoever
receives an APK must be able to get the complete source code of that build under the same license.
