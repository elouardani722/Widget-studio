# Widget Studio

Widget Studio is an offline-first native Android app for creating, saving, and placing simple custom widgets. It uses Kotlin, Jetpack Compose, Room, DataStore, and the Android AppWidget framework. The minimum supported Android version is 8.0 (API 26).

## Build

Open this project in Android Studio, or use Gradle 8.9 with JDK 17 and Android SDK platform/build-tools 35:

```sh
gradle testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. A push to `main` runs the same tests and build in GitHub Actions and publishes `WidgetStudio-debug-apk` as a downloadable workflow artifact. A release variant is configured by the Android Gradle plugin; a signed release requires a keystore supplied by the project owner and is intentionally not committed.

## Use

1. Create a widget or start from one of the editable clock, battery, or focus templates.
2. Add text, shape labels, a digital clock, or a battery label. Drag elements to position them, select one to change its color or delete it, and choose a canvas size.
3. Projects save locally as you edit. Export or import the documented JSON project format from **My Widgets**.
4. Add **Widget Studio** from your Android launcher's widget picker. The actual resizable AppWidget displays a live clock and the most recently edited project's name and text details. Saving changes refreshes installed widgets.

## Project format

Exports are UTF-8 JSON objects with `format: "widget-studio"` and `version: 2`. Version 1 projects remain importable. Each element stores its type, normalized position and dimensions, rotation, colors, transparency, shape and independent corner radii, font styling, alignment, borders, gradient settings, layer state, and image scaling. Imported gallery images are copied into app-private storage; JSON exports embed image assets as Base64 so the project can move between devices. Projects are limited to 16 MB, images to 8 MB each, and elements to 64; unknown formats/types are rejected and dimensions/positions are clamped.

## Current scope

The editor now includes RGB/HSV/ARGB-HEX and alpha color controls, palette/recent/favorite colors, linear and radial two-color gradients for text, shapes, and the canvas, editable text/font style, a selectable shape library with resize handles and independent rounded corners, gallery image import/replacement with app-private asset storage and portable JSON assets, canvas size presets, grid snapping, undo/redo, duplicate/reorder/hide/lock/rename layer controls, opacity, border, and shadow controls. Installed AppWidgets still show the latest project's title/details instead of rendering all canvas element types. Multi-selection, arbitrary custom paths/SVG, custom font import, per-widget instance assignment, grouping, pan/zoom, formula building, live dynamic data beyond the system clock, custom touch actions, localization, and backup/restore are not implemented. The debug build and project codec/database tests run in GitHub Actions; manual gallery testing across physical device sizes is not available in this environment. Android restricts background widget refresh frequency; Widget Studio refreshes on project edits and the platform updates the clock using `TextClock`.

Projects remain on-device. No account, network access, analytics, or location/calendar permissions are required.
