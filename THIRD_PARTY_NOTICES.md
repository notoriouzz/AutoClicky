# Third party notices

## Smart AutoClicker (Klick'r)

- Upstream project: <https://github.com/Nain57/Smart-AutoClicker>
- Author: Kevin Buzeau and contributors
- Upstream revision: `699bff818519bc418addb7f0bdad5fbfb6c3f720` (application version 4.1.2)
- License: GNU General Public License v3.0 or later (see `LICENSE`)

`app/src/main/java/nl/tartaruzz/autoclicky/play/GestureSlicer.kt` is derived from the gesture builder in
`core/common/actions`: the way a gesture is cut into slices that continue each other. It was rewritten for the recording
format of AutoClicky. Versions of AutoClicky before 2.0.0 contained larger parts of the project.

## Libraries in the app

| Library | License |
|---|---|
| AndroidX and Jetpack Compose | Apache License 2.0 |
| Kotlin, kotlinx.coroutines and kotlinx.serialization | Apache License 2.0 |
| [Shizuku API](https://github.com/RikkaApps/Shizuku-API) | MIT License |

JUnit 4 (EPL 1.0) is only used by the unit tests and isn't part of the app.

## License of AutoClicky

AutoClicky is distributed under the GNU General Public License v3.0 or later. The text is in `LICENSE`, and in the app
under Settings, License.
