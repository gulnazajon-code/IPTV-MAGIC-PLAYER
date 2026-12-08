# MifaTV in-app update setup

## Important
- The Android app queries `https://api.github.com/repos/gulnazajon-code/IPTV-MAGIC-PLAYER/releases/latest`.
- The repository must be PUBLIC for unauthenticated Android TV clients to read the release API and download release assets. A private repository returns HTTP 404 to unauthenticated clients.
- The app package ID remains `app.iptv`; do not change it if you want to update the installed app.
- This source increments the app to versionCode 26 / versionName 2.6.1 and sets the launcher label to MifaTV.

## Signing is required for updates
Create one permanent Android release keystore and keep it safe. Add these GitHub Actions repository secrets:
- SIGNING_KEY_BASE64: base64-encoded JKS keystore
- SIGNING_STORE_PASSWORD
- SIGNING_KEY_ALIAS
- SIGNING_KEY_PASSWORD

All future APKs must be signed with this same keystore. Never commit the keystore or passwords to the repository.

The current workflow builds a signed release APK only when the signing secrets exist. For tag pushes (for example `v2.6.1`) it uploads the APK to GitHub Releases. Without signing secrets it builds a DEBUG APK for diagnostics only; DEBUG APKs from GitHub-hosted runners are not suitable for reliable in-place updates because the debug signing key can differ between runs.

## One-time migration
If the APK currently installed on the TV was signed with a different debug key, Android will reject the signed release APK as an update. You must uninstall the old app once (this can erase local app data), then install the first permanently signed MifaTV APK. After that, future updates can be installed in place. Back up playlist/configuration data first if needed.
