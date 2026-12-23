# AutoClicky design

A macro recorder that records touches exactly and plays them back in time. Recording means touches here, not a video of the screen.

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

## Two ways to record

| | With Shizuku | Without |
|---|---|---|
| Source | `/dev/input`, read by a small process with the rights of `adb shell` | A transparent window that receives the touches |
| The app underneath | Gets the real touches | Gets a repeated gesture after the lift |

Both give the same `TouchAction`s. The process that Shizuku starts can only read. Movements are simplified to at most 2 px of deviation in time.

`onMotionEvent` and `TouchInteractionController` were rejected: the service gets its own injected touches back, or sees nothing anymore once the app receives them.

## Playing

Every action has an absolute moment on the timeline, so delays don't add up. A gesture is cut into slices that continue each other, because Android limits how long and how detailed one gesture can be. A touch by the user stops the playback, touches by AutoClicky itself don't.

A recording never starts in AutoClicky itself. **Get ready** selects it and goes to the home screen, and the play button of the floating bar starts it in the app where it belongs.

## Storage

Each recording is one JSON file, and an export has the same format. An imported file comes from outside, so it is validated completely before it is saved, and it gets a new id. Nothing is deleted automatically.

## Look

The logo is an "a" that is also a tap target, with a red record dot. Colors: cobalt `#3D5AFE`, record red `#FF5A4F`, ink `#10131C`. Every recording shows its own timeline, with dots for taps and bars for movements.

## Limits

- Android 16 (API 36) and later.
- At most ten fingers in one gesture, which is what Android can play.
- No image recognition and no conditions.
