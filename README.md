# Snouter Store

Snouter Store is an offline Android APK installer for FRC Team 1902, Exploding Bacon.

## What's new in 0.2.0
- Launcher name changed to **Snouter Store**.
- New orange-and-green Snouter Store launcher icon.
- APK rows read each APK's application label and icon from its package metadata.
- Individual APK checkboxes, Select All, Select None, and Install Selected.

## Add team APKs
Copy APK files into `app/src/main/assets/apps/`, then rebuild the project. APK filenames appear below their display names.

## Build
Open this folder in Android Studio, sync Gradle, then choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

The application ID remains `org.explodingbacon.team1902installer`, so this version updates the existing test installation rather than creating a second app.

## Compatibility and behavior
- Minimum Android version: Android 5.1 (API 22).
- Target SDK: 28.
- No network connection is needed to display the bundled app list or stage APKs.
- Android's package installer still asks for confirmation for each selected APK; there is no silent installation.
- The queue advances when Android returns to Snouter Store. The final status means each selected installer screen was opened; the app does not independently verify that every installation succeeded.
