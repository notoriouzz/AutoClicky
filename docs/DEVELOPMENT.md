# Development

Package `nl.tartaruzz.autoclicky`, Android 16 (API 36) and later. See the [design](DESIGN.md) for how it works.

Run all commands from the project root. You need JDK 21 or later and Android SDK platform 37. The Gradle wrapper pins the build version. The location of the SDK comes from `local.properties` (`sdk.dir=...`).

## Build and test

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

On macOS or Linux use `./gradlew`. The APK is built at `app/build/outputs/apk/debug/app-debug.apk`. It has its own app id, so it installs next to the released app.

The unit tests cover reading the touchscreen, recording, editing, import checks and the timing of playback. Recording and playing in other apps has to be checked on a phone, with and without Shizuku.

English texts are in `app/src/main/res/values/strings.xml`, Dutch texts in `values-nl`.

## Release build

```powershell
.\gradlew.bat :app:assembleRelease
```

This gives an optimized APK at `app/build/outputs/apk/release/app-release.apk`. It is signed with a key that is not in this repository. The credentials come from `keystore.properties` in the project root, which Git ignores:

```properties
storeFile=C:/path/to/autoclicky-release.jks
storePassword=…
keyAlias=autoclicky
keyPassword=…
```

You can also use the environment variables `AUTOCLICKY_KEYSTORE`, `AUTOCLICKY_KEYSTORE_PASSWORD`, `AUTOCLICKY_KEY_ALIAS` and `AUTOCLICKY_KEY_PASSWORD`. Without them the APK stays unsigned (`app-release-unsigned.apk`) and can't be installed.

Keep a safe copy of the key and its password. Losing the key means that nobody can install updates over the old app.

## Release checklist

1. Raise `versionCode` and set `versionName` in `app/build.gradle.kts`. Add `fastlane/metadata/android/<language>/changelogs/<versionCode>.txt`.
2. Run the build command above and check recording and playing on a phone with the release build.
3. Update the [changelog](../CHANGELOG.md), and the screenshots in `fastlane/metadata/android` when the screens have changed.
4. Create a GitHub release with a version tag. Name the APK `AutoClicky.apk`, because the download link in the README depends on that name. Put the SHA-256 in the release notes.
