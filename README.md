# Flip to DND

Android app that turns Do Not Disturb on when the phone is placed face down on a
surface, and restores the previous setting when it is picked up.

## Install

1. Copy `FlipToDnd.apk` to the phone and open it (allow "install unknown apps" when asked),
   or with USB debugging: `adb install FlipToDnd.apk`.
2. Open **Flip to DND**, tap **Grant access**, find Flip to DND in the list and allow it.
3. Back in the app, switch on **Turn on DND when face down**. Allow notifications if asked.
4. Choose which DND level to use (Priority only, Alarms only, Total silence).

A small, silent notification stays while the watcher runs; it has a **Stop** button.
The watcher restarts on its own after a reboot.

## How it behaves

- Face down means screen-down, nearly flat and still for 1.5 s, so flipping the phone over
  in your hand does nothing.
- Picked up means tilted more than about 45° away from face down. DND is restored within
  about a quarter of a second, or instantly when the screen turns on.
- **Vibrate on flip** (on by default, switch it off in the app): two short taps when the
  phone goes face down, one tap when it is picked up. They're sent as alarm vibrations so
  silent mode doesn't block them, but DND set to total silence can.
- If DND was **already on** when you flipped the phone, the app leaves it alone and won't
  turn it off on pickup.
- If you change DND yourself while the phone is face down, your change is kept on pickup.
- If the app is stopped or killed while face down, DND is still restored.
- On Android 15+, the app shows up as its own entry under Settings › Modes; that is how
  Android now handles apps that switch DND.

## Battery

Most phones have a "wake-up" accelerometer, which lets the motion chip wake the phone
only when needed. The app shows which kind your phone has. Without one, the app keeps
the processor partly awake while switched on, which uses noticeably more battery.

## Build

Requires JDK 17+ and the Android SDK (platform 35).

    ./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
    ./gradlew testDebugUnitTest    # face-down detection tests

The release build is signed with the debug key so it can be sideloaded. Add your own
signing config before distributing it.

Min Android 8.0 (API 26), targets Android 15 (API 35).
