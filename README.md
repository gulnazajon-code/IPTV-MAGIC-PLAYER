# IPTV MAGIC PLAYER

Starter Android TV project. This first build is a UI foundation only; playlist parsing,
Xtream login, EPG integration, account authorization and real playback are planned next.

## Build APK in GitHub Actions (no Android Studio required)

1. Create a GitHub account at https://github.com if you do not have one.
2. Create a new repository named `IPTV-MAGIC-PLAYER`.
3. Upload the contents of this ZIP to the repository root (not the ZIP file itself).
4. Open the repository's **Actions** tab.
5. Select **Build IPTV MAGIC PLAYER APK** and press **Run workflow**.
6. When the run completes, open it and download the artifact named
   `IPTV-MAGIC-PLAYER-debug`.
7. Extract the artifact ZIP. The APK is `app-debug.apk`.

## Notes

- This is an initial build scaffold and UI prototype, not a finished IPTV player.
- The debug APK is for testing. A release APK needs a signing key before distribution.
- Do not upload provider passwords, API secrets, customer tokens, or production URLs to a public repository.
