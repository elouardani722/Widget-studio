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

Exports are UTF-8 JSON objects with `format: "widget-studio"` and `version: 1`. The project includes a title, canvas dimensions, background ARGB color, and an `elements` array (`id`, `type`, `text`, normalized `x`/`y`, ARGB `color`, and `size`). Imports are limited to 1 MB and 64 elements, reject unknown formats and element types, and clamp dimensions and positions.

## Current scope

The implemented core includes project persistence, editable templates, touch positioning, basic element/color/size editing, JSON import/export, a persisted appearance preference, and a real resizable Android home-screen widget. Installed instances show the latest project rather than a separately assigned project. Image/SVG layers, advanced typography and effects, undo/history, grouping/layers, formula building, weather/calendar/location/media data, custom touch actions, localization, and project backups are not implemented yet. Android restricts background widget refresh frequency; Widget Studio refreshes on project edits and the platform updates the clock using `TextClock`.

Projects remain on-device. No account, network access, analytics, or location/calendar permissions are required.
