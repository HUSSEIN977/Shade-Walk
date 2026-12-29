# Shadewalk

**Heat-aware campus navigation for Universiti Malaya.**

Shadewalk helps students move around campus while staying out of the sun. It plans walking
routes that favour covered walkways and shade, shows the live heat risk and whether it's
raining, lets you report campus problems, and draws everything on
an OpenStreetMap map of campus. It is a student group project built around UN SDG 13 (climate
action).

---

## Features

- **Now screen** – live "feels like" heat index, heat-risk score, rain status, the coolest
  upcoming hours, and the nearest cool spots. The banner follows your chosen colour theme.
- **Cool route planner** – A* pathfinding over a real campus walkway network, weighted so the
  route prefers shade and covered walkways and steers around reported shade outages. When
  it is raining, covered walkways are preferred even more strongly.
- **Interactive map** – OpenStreetMap-based map with the active route and heat-tinted paths.
- **Report a problem** – describe it in English or Malay and the app suggests the
  type and priority; you confirm it. Reports can steer future routes. The model is a softmax
  regression over TF-IDF text features, trained by `tools/train_report_model.py` on synthetic
  example phrases in `tools/report_text/`. Scores are in `tools/report_text/results.txt`.
- **Photos on reports** – attach a photo from the camera or gallery. Suggestions from photos are
  unfinished: the trained photo model (`issue_model.tflite` and `issue_model.json`) is not included yet: add both to
  `app/src/main/assets/` to turn them on.
- **Microclimate model** – a small offline regression (trained in `tools/`) predicts how much
  hotter each spot feels than the campus-wide reading.
- **Heat alerts** – optional background notifications when campus heat reaches dangerous levels.
- **Themes** – several colour palettes, plus light / dark / system modes.

---

## Requirements

- **Android Studio** (latest stable) – it bundles the JDK and Android SDK.
- **Android SDK Platform 35** – Android Studio will offer to install it on first open.
- **Internet connection on the first build** – Gradle downloads the libraries (osmdroid, LiteRT,
  WorkManager, etc.).
- A device or emulator running **Android 8.0 (API 26) or newer**.

No API keys are needed. Weather comes from the free, keyless [Open-Meteo](https://open-meteo.com)
API, so the app needs internet at runtime to fetch weather and map tiles.

---

## How to open and run (Android Studio)

1. Unzip the project (or clone the repository).
2. In Android Studio: **File → Open** and select the project **folder** (the one containing
   `settings.gradle.kts`). Do **not** open a single file.
3. Let Gradle sync finish. If prompted, install any missing SDK components.
4. Pick a device: start an emulator (**Device Manager**) or plug in a phone with USB debugging on.
5. Press the green **Run ▶** button. Android Studio builds, installs, and launches the app.

> `local.properties` is intentionally not included. Android Studio generates it automatically and
> points it at *your* machine's SDK, so there is nothing to configure by hand.

### Build from the command line (optional)

From the project root:

```bash
# Windows
gradlew.bat assembleDebug

# macOS / Linux
./gradlew assembleDebug
```

The built APK lands in `app/build/outputs/apk/debug/app-debug.apk`.

---

### Run the automated tests

```bash
gradlew.bat testDebugUnitTest
```

---

## Installing the APK directly (no Android Studio)

If you only want to try the app on a phone, copy `app-debug.apk` to the device, tap it, and allow
"install from unknown sources" when asked. This is a debug build — fine for testing and sharing
within the team, not signed for the Play Store.

---

## Project structure

```
app/src/main/
├── java/com/um/coolspot/
│   ├── MainActivity.kt            App entry point + navigation
│   ├── data/                      Weather, heat, routing, map data, storage, report categorization
│   └── ui/                        Compose screens, view model, theming
│   └── res/                       Icons, strings, themes
│   └── assets/walkways.json       Campus walkway network
tools/                             Report text model training + data, photo model training notebook, map + microclimate data scripts
demo/                              Screenshots
```

> **Note on data:** reports you create in the app are saved on the device at runtime (not in this
> project). Each install starts with an empty report list.

### Suggested study split (for a group of four)

- **Part 1 — Weather & Heat Intelligence:** `WeatherRepository.kt`, `Heat.kt`, `Microclimate.kt`,
  `HeatAlerts.kt`, `NowScreen.kt`
- **Part 2 — Routing & Navigation:** `WalkNetwork.kt`, `RoutePlanner.kt`, `RouteScreen.kt`,
  `Campus.kt`, `AllPlaces.kt`
- **Part 3 — Map & Photo Reporting:** `MapScreen.kt`, `WalkwayOverlay.kt`, `IssueClassifier.kt`,
  `ReportTextClassifier.kt`, `ReportPhotos.kt`, `ReportScreen.kt`
- **Part 4 — App Shell, State & Theming:** `MainActivity.kt`, `AppViewModel.kt`, `AppStore.kt`,
  `Common.kt`, `SettingsScreen.kt`, `Theme.kt`

---

## Tech stack

Kotlin · Jetpack Compose · Material 3 · osmdroid · LiteRT (MobileNetV3 photo model) · WorkManager · Open-Meteo

## Credits & licences

- Map data © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors (ODbL).
- Weather by [Open-Meteo](https://open-meteo.com).
- Built as a Universiti Malaya group project (SDG 13). Cool spots and covered walkways are
  indicative and have not all been field-surveyed.
