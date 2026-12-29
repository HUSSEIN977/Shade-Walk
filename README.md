# Shadewalk

We built Shadewalk for a group project at Universiti Malaya on SDG 13 (Climate Action). The idea was simple. When you're walking between classes on a hot day, it helps to know which way has more shade and where you can stop for water.

## What you can do

- Check how hot it feels on campus, whether it's raining, and when it might cool down.
- Pick two places on campus and see how much of the walk is covered. The app gives covered paths more weight when it's raining.
- Mark places with shade, air conditioning, or water, and report things like a broken fan or a damaged walkway cover. You can write in English or Malay and add a photo.

Reports stay on the phone that created them. We're still working with the paths and shelters shown on the map, so some routes will differ from what you find on campus.

## Features

- **Now** shows the current heat risk, rain forecast, and nearby places to cool down.
- **Route and Map** compare the shadier walk with the quickest one. The OpenStreetMap view shows your route and colours open paths based on the estimated heat.
- **Report** suggests a problem type from your description. You can change the type and priority before submitting. Reports about damaged covers can affect later routes on the same phone.
- **Settings** has optional heat alerts, a few colour palettes, and light, dark, or automatic mode.

## Try it on Android

Download `Shadewalk.apk` from [Releases](../../releases). It runs on Android 8.0 or newer. The weather and map tiles need internet access.

## How to open and run

You'll need Android Studio, Android SDK Platform 35, and internet access the first time to download the Gradle dependencies. Use a phone or emulator running Android 8.0 or newer.

1. Clone or unzip the project and choose **File → Open** in Android Studio. Select the folder containing `settings.gradle.kts`.
2. Let Gradle sync and install any SDK components Android Studio asks for.
3. Connect a phone with USB debugging enabled or start an emulator in **Device Manager**.
4. Select the device and press **Run**.

## Build from the command line

Run these commands from the project folder. On Windows, use PowerShell.

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

On macOS or Linux:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

`assembleDebug` puts the APK in `app/build/outputs/apk/debug/app-debug.apk`. `testDebugUnitTest` runs the unit tests.

## A few project notes

- We built the app in Kotlin with Jetpack Compose. Most of the code is in [the app folder](app/src/main/java/com/um/coolspot).
- [`tools/`](tools) has the scripts we used for the campus data and report suggestions. The [report examples and results](tools/report_text) are there too.
- Photos can be attached to reports. The photo categorization files are still a work in progress.
- There are screenshots from earlier builds in [`demo/`](demo).

Map data is from [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) (ODbL). Weather data is from [Open-Meteo](https://open-meteo.com).
