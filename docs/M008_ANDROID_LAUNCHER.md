# M008 — Android launcher APK

## Included
- Native Kotlin Hatred-only launcher shell; no game library.
- Select Hatred executable using Android's Storage Access Framework.
- Runtime presence check against `files/tux-runtime/`.
- Touch-control profiles for Menu, Cutscene, On Foot and Vehicle.
- Saved automatic-context preference, per-control visibility, button size and opacity.
- GitHub Actions debug APK build and artifact upload.

## Not included yet
- Box64/Wine process launch bridge.
- Runtime package importer into app-private storage.
- Game-state detection that switches the overlay automatically.
- Touch-to-keyboard/mouse injection or live in-game overlay.
- Android Vulkan/Turnip bridge.

This milestone must not be described as a working Hatred launch until those integrations are implemented and tested on the target device.

## Build
GitHub Actions -> `Build TUXlarped Android APK` -> artifact `TUXlarped-android-debug-apk`.

Local build requires JDK 17 and Gradle 8.9:
`gradle :app:assembleDebug`

Output: `app/build/outputs/apk/debug/app-debug.apk`.

Package ID: `id.tuxlarped`. A debug APK may not upgrade an APK signed with a different key; uninstall the old build first if Android reports a signature mismatch.
