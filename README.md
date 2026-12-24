# Tablet Home Launcher — prototype

A landscape Android launcher prototype for the Samsung Galaxy Tab A7 (2020).

## Included
- Android Home app registration (choose it as the default Home app).
- Landscape-only home screen.
- App shortcuts filtered against the app names provided for the design.
- Five-app dock using installed matching apps.
- Weather launcher shortcut and Google web-search shortcut.
- Wallpaper selection from the tablet's image picker, saved between launches.
- A simple Customize menu.

## Current limitations
- Weather and search panels are shortcuts, not live Android widgets.
- No editable folders, drag-and-drop, app reordering, icon packs, or custom animation yet.
- This first version has not been tested on the exact tablet. App-label matching may vary by installed app version.

## Build
GitHub Actions builds a debug APK when changes are pushed to the main branch. Open the Actions tab, select the latest successful run, then download the `TabletHome-debug-apk` artifact. Extract it to find `app-debug.apk`.

This is a debug build for personal testing, not a Play Store release.

## Restore Samsung Home
Android Settings > Apps > Choose default apps > Home app > One UI Home.

Build configuration: Android Gradle Plugin 8.7.3, Kotlin 2.0.21, compile SDK 35, Java 17.