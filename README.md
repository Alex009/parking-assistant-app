# Parking Coach

Free, offline parking education built with Kotlin Multiplatform and Compose for Android and iOS. Application ID remains `dev.icerock.parking.assistant`.

Version **0.2.0 (5)** replaces the original geometry sandbox with six lessons, controllable demonstrations, guided turning-point pauses, independent practice, collision feedback/rewind, daily exercises and locally saved progress. English and Russian are included. No ads, accounts, purchases or remote analytics.

## Build

Requirements: JDK 17, Android SDK 36, build tools, and an Android SDK location in `local.properties` (`sdk.dir=...`) or `ANDROID_HOME`. The wrapper uses Gradle 8.13 / AGP 8.10.1. The helper keeps Gradle and Kotlin/Native caches inside `.local/` by default.

```sh
./scripts/build.sh
```

Default tasks: Android unit tests, debug lint, review APK and release AAB. The AAB is **unsigned unless upload-signing environment variables are supplied**. Build outputs:

- `composeApp/build/outputs/apk/debug/composeApp-debug.apk` — installable review build, signed with a development key; not an update for the published app.
- `composeApp/build/outputs/bundle/release/composeApp-release.aab` — release bundle, requires the existing upload key before submission.

For iOS, use Xcode with `iosApp/iosApp.xcodeproj` or compile shared sources:

```sh
./scripts/build.sh :composeApp:compileKotlinIosSimulatorArm64
```

See [release instructions](docs/release.md) for signing. Do not replace or commit credentials. The checked-in keystore has not been changed.

## Review the release

- [Store material overview](store/README.md)
- [Screenshot contact sheet](store/preview.jpg)
- [Product choices and validation plan](docs/product-plan.md)
- [Verification evidence](docs/verification.md)

## Architecture

- `Driving.kt`: metric rear-axle bicycle model, whole-body collision and goal checks, validated reference routes, mirrored daily scenarios.
- `DriveSession.kt`: simulation state, guided checkpoints, undo, safe demonstration/completion separation.
- `ParkingMap.kt`: density-independent vector drawing; no generated or licensed stock art.
- `App.kt`, `Dashboard.kt`, `DrivingScreen.kt`: learning, practice, progress and adaptive driving UI.
- `Progress.kt` and platform storage files: versioned local preferences, language and local-calendar dates.
- `commonTest`: geometry, safe lesson paths, progress round-trip and session behavior tests.

The Android build requires no internet permission. The app is an educational model; it does not reproduce a real driver's view or establish transfer to real-world driving.
