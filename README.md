# Parking Coach

Free, offline parking education built with Kotlin Multiplatform and Compose for Android and iOS. Application ID remains `dev.icerock.parking.assistant`.

Android 6.0 and newer (API 23), including Android 6.0.1, are supported.

Version **0.4.0 (7)** turns the journey into a procedurally drawn city with ten visual district themes, a moving car and a revisitable city atlas. It includes ten-stop chapters, checkpoint celebrations, stars/XP, a personal parking-layout editor with named saved variants and bounded route search, and a visible multi-turn steering wheel with R/D gears and pedals. Saved layouts can be edited, copied, practiced repeatedly and shared with friends through compact offline deep links. Six basic lessons, rewind and daily practice remain available. Twelve system-selected languages are included, with English fallback. No ads, accounts or purchases. Optional usage collection through Firebase Analytics can be disabled in Settings.

## Build

Requirements: JDK 17, Android SDK 36, build tools, and an Android SDK location in `local.properties` (`sdk.dir=...`) or `ANDROID_HOME`. The wrapper uses Gradle 8.13 / AGP 8.10.1. The helper keeps Gradle and Kotlin/Native caches inside `.local/` by default.

```sh
./scripts/build.sh
```

Default tasks: Android unit tests, debug lint, review APK and release AAB. The AAB is **unsigned unless upload-signing environment variables are supplied**. Build outputs:

- `composeApp/build/outputs/apk/debug/composeApp-debug.apk` — installable review build, signed with a development key; not an update for the published app.
- `composeApp/build/outputs/bundle/release/composeApp-release.aab` — release bundle, requires the existing upload key before submission.

For iOS, open `iosApp/iosApp.xcodeproj` and select the shared `ParkingCoach` scheme, or compile shared sources:

```sh
./scripts/build.sh :composeApp:compileKotlinIosSimulatorArm64
```

See [release instructions](docs/release.md) for signing. Do not replace or commit credentials. The checked-in keystore has not been changed.

See [iOS setup and UI checks](docs/ios.md) for native integration, simulator tests and device archives.

## Review the release

- [Store material overview](store/README.md)
- [Screenshot contact sheet](store/preview.jpg)
- [City map design](docs/v0.4-city.md)
- [Journey, generator and personal rehearsal design](docs/v0.3-design.md)
- [Verification evidence](docs/verification.md)
- [Text fitting and responsive layout](docs/ui-layout.md)
- [Firebase analytics and retention reports](docs/analytics.md)
- [System localization](docs/localization.md)
- [UI benchmarks and Compose performance](docs/performance.md)

## Architecture

- `Driving.kt` / `Campaign.kt`: vehicle-aware bicycle model, rotated-body collisions, goal checks and constructive procedural levels.
- `DriveSession.kt`: exact guided turning-point stops, undo, pedal/gear state and safe demonstration/completion separation.
- `ParkingMap.kt` / `MapCamera.kt`: metric vector drawing, zoom/pan and invertible editor coordinates; no stock art.
- `App.kt`, `Journey.kt`, `DrivingScreen.kt`, `SteeringControls.kt`: ten-stop journey, checkpoints, responsive driving and handwheel controls.
- `SituationEditor.kt`, `CustomSituation.kt`, `PathPlanner.kt`: personal layout editing, vehicle calibration, local persistence and bounded analytic/hybrid A* planning.
- `ParkingLinks.kt` / `ParkingLinkDialogs.kt`: lossless bit-packed sharing, Base64url links, preview/confirmed import and native Android/iOS deep-link handling. See [wire format](docs/parking-links.md).
- `SavedParkings.kt` / `SavedParkingsDialog.kt`: named local layouts, independent snapshots, stable identities, reusable practice and collection management. The editor remains the initial screen.
- `ResultSharing.kt`: earned-result cards with the actual scene, driven path, stars and statistics; native image sharing with the Google Play download link. See [result sharing](docs/result-sharing.md).
- `CityMapModel.kt`, `CityMapDrawing.kt`, `CityJourneyMap.kt`: independent seeded city art, ten district themes, accessible stop buttons and a lazy city atlas.
- `Localization.kt` and native adapters: system resources, typed strings/plurals, number formatting and Arabic RTL; generated iOS resources share the Android XML catalog.
- `Analytics.kt` / `DrivingAnalytics.kt`: shared event schema, foreground attempt timing, interrupted-attempt checkpoints and native Firebase adapters.
- `Progress.kt` and platform storage files: versioned local preferences, system-language reads and local-calendar dates.
- `commonTest`: geometry, 1000 distinct safe campaign routes, guided chapter completion, planner, persistence migration and steering/camera tests.
- `androidInstrumentedTest`: a physics-driven first-chapter run and persisted checkpoint validation.
- `scripts/capture_v4.py` / `check_phone_layouts.py`: actual UI flows and phone-size/font layout checks.
- `scripts/check_parking_links.py`: cold/warm URI routing, share sheet, clipboard, exact import and link-dialog layouts.
- `scripts/check_saved_parkings.py`: save/copy/edit/practice/delete flow, process restart and saved-parking dialog layout checks.
- `scripts/check_result_sharing.py`: PNG export, native image sharing, download caption and result-dialog layouts.
- `scripts/generate_localizations.py` / `check_localizations.py`: native catalog parity, twelve locales and layout/fallback checks.
- `scripts/check_analytics.py`: real UI events through Firebase, persisted opt-out, HTTP 204 and settings layouts.

Firebase Analytics uses internet access; lessons and the editor remain usable offline. The app is an educational model; it does not reproduce a real driver's view or establish transfer to real-world driving.
