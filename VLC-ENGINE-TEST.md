# LibVLC engine test build

This branch adds an independent **VLC Stream Test** launcher to the existing IPTV MAGIC PLAYER project.

## What changed
- Added the official VideoLAN Android LibVLC dependency (`org.videolan.android:libvlc-all:3.7.8`).
- Added `VlcTestActivity`, a simple stream test screen with URL input, Play, Pause and Reconnect.
- Added a launcher alias named **VLC Stream Test** for Android TV and phones.
- Kept the existing Media3 player intact so the original app remains usable while comparing engines.

## How to test
1. Push this project to your GitHub repository.
2. Open **Actions** and run `Build IPTV MAGIC PLAYER APK` (or push to `main`).
3. Download the `IPTV-MAGIC-PLAYER-debug` artifact.
4. Install the APK. The launcher should show the original app and **VLC Stream Test**.
5. Open **VLC Stream Test**, paste a stream URL that fails in the original player, and press **PLAY**.
6. Compare picture, sound, startup time and stability.

## Important
This is an engine comparison build, **not yet a full replacement of Media3 throughout the app**. The current TV/phone UI, PiP and catch-up continue using Media3. This staged test avoids breaking the existing app before the problem streams have been checked with LibVLC.

A successful build does not guarantee every provider stream will play: authentication, expired URLs, provider restrictions, unsupported codecs on a device, and malformed streams can still cause failures.


## GitHub Actions build compatibility update
- Android Gradle Plugin upgraded to 8.10.1.
- Gradle wrapper upgraded to 8.11.1.
- compileSdk set to 36 because LibVLC 3.7.8 requires Android API 36 or newer at compile time.
- Workflow installs Android SDK platform 36 and build-tools 36.0.0.


## Kotlin compiler compatibility fix
- Kotlin Gradle plugin upgraded from 1.9.24 to 2.2.10.
- This resolves the reported compiler error where Kotlin metadata 2.2.0 was unreadable by compiler 1.9.0.
