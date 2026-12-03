IPTV MAGIC PLAYER — STABLE TEST SOURCE

This package is based on the user's original 2.4.3 project.
Only the app label and version metadata were changed:
- App label: IPTV MAGIC PLAYER
- Version: 2.4.4-test (versionCode 25)
- Existing Kotlin player, playlists, EPG, and UI source files are preserved unchanged.

Build in Android Studio:
1. Open this folder as a project.
2. Allow Gradle sync to finish.
3. Build > Build Bundle(s) / APK(s) > Build APK(s).
4. Install app/build/outputs/apk/debug/app-debug.apk.

Important: this is source code, not a prebuilt APK. This environment could not download Gradle 8.7 because network/DNS access was unavailable, so an APK build could not be verified here. If updating an already-installed app, Android requires the same signing key as the installed APK; otherwise uninstall the old app first (this can erase local app data).
