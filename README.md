# Shadewalk

We built Shadewalk for a group project at Universiti Malaya on SDG 13 (Climate Action). The idea was simple. When you're walking between classes on a hot day, it helps to know which way has more shade and where you can stop for water.

## What you can do

- Check how hot it feels on campus, whether it's raining, and when it might cool down.
- Pick two places on campus and see how much of the walk is covered. The app gives covered paths more weight when it's raining.
- Mark places with shade, air conditioning, or water, and report things like a broken fan or a damaged walkway cover. You can write in English or Malay and add a photo.

Reports stay on the phone that created them. We're still working with the paths and shelters shown on the map, so some routes will differ from what you find on campus.

## Try it on Android

Download `Shadewalk.apk` from [Releases](../../releases). It runs on Android 8.0 or newer. The weather and map tiles need internet access.

## Run it from the source

1. Open this folder in Android Studio and let Gradle sync. Install Android SDK 35 if prompted.
2. Connect a phone with USB debugging or start an emulator.
3. Select the device and press **Run**.

On Windows you can also build and test from PowerShell.

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

On macOS or Linux, use `./gradlew` with the same task names. The debug APK goes to `app/build/outputs/apk/debug/app-debug.apk`.

## A few project notes

- We built the app in Kotlin with Jetpack Compose. Most of the code is in [the app folder](app/src/main/java/com/um/coolspot).
- [`tools/`](tools) has the scripts we used for the campus data and report suggestions. The [report examples and results](tools/report_text) are there too.
- Photos can be attached to reports. The photo categorization files are still a work in progress.
- There are screenshots from earlier builds in [`demo/`](demo).

Map data is from [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) (ODbL). Weather data is from [Open-Meteo](https://open-meteo.com).
