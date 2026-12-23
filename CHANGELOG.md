# Changelog

## v2.0.0 rebuilt from scratch

**Recordings from earlier versions don't come along.**

- One record button for taps, swipes, long presses and gestures with several fingers.
- Exact recording with Shizuku: the app you record in keeps responding normally.
- Without Shizuku, AutoClicky checks that each forwarded gesture has arrived and repeats it when needed. Taps right after a swipe are recorded too.
- Countdown, pause, visible touches, cutting silence, and stopping with volume down.
- Every action has a fixed moment on the timeline, so delays no longer add up.
- Speed from 0.5× to 4×, any number of rounds, a pause between rounds, and random variation.
- You get a recording ready in the app and start it yourself with the floating bar, in the app where you need it.
- Editing: change the wait, duration and position of an action, move, duplicate and delete actions, and undo.
- Export and import recordings.
- Nothing is deleted automatically anymore, so pinning is gone.
- New logo and design, light and dark, in English and Dutch.

## v1.3.0 recording in any app

- When an app reports no touch position (games, canvas, web views, Samsung phones), recording switches to a window that receives the touches and sends them back to the app.
- The Stop button became an ✕, right below the blinking red REC dot.
- A recording is saved automatically when you tap the ✕, and is the one that PLAY starts. Without any action, nothing is saved.
- Pin recordings in the main menu. At most five unpinned recordings are kept, the oldest is removed first.
- A thin green frame and a small ▶ show that a recording is playing. The floating menu hides itself meanwhile and no longer has a Stop button.
- Any touch by you, or turning the screen off, stops the playback at once.
