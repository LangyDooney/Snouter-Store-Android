# Snouter Store

Snouter Store is an offline Android APK installer for FRC Team 1902, Exploding Bacon.

## What's new in 1.0.0
- APKS are now downloaded from pre-set github releases apis.
- Full checks of downloads via SHA-256 and built in app updating handled
- Updates are checked with every app open

## Add team APKs
Copy APK files into `app/src/main/assets/apps/`, then rebuild the project. APK filenames appear below their display names. The newer, better way to add team apks, is to add the github api link for the releases so that the app can automatically check for updates

## Build
Open this folder in Android Studio, sync Gradle, then choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

The application ID remains `org.explodingbacon.team1902installer`, so this version updates the existing test installation rather than creating a second app.

Or Use the latest debug build from the actions tab or latest stable apk from releases tab

## Compatibility and behavior
- Minimum Android version: Android 5.1 (API 22).
- Target SDK: 28.
- No network connection is needed to display the bundled app list or stage APKs.
- Android's package installer still asks for confirmation for each selected APK; there is no silent installation.
- The queue advances when Android returns to Snouter Store. The final status means each selected installer screen was opened; the app does not independently verify that every installation succeeded.
- INSTALL NOT WORKING? Use the Snouter-Store-Legacy.apk file instead, which uses the older `FileView` Intent instead of the more modern `Install` Intent
