# Verification — Parking Coach 0.3.0, 25 November 2026

## Build

JDK 17, Gradle 8.13, Android Gradle Plugin 8.10.1. Android minSdk 24, compile/target API 36. Kotlin 2.1.21 and Compose 1.7.3 remain pinned. Version name 0.3.0, versionCode 6. The existing application ID is unchanged.

```sh
./scripts/build.sh :composeApp:testDebugUnitTest :composeApp:compileKotlinIosSimulatorArm64 :composeApp:lintDebug :composeApp:assembleDebug :composeApp:assembleDebugAndroidTest :composeApp:bundleRelease
```

The Android APK/AAB and shared iOS Simulator ARM64 Kotlin code compile. This is not an iOS UI run or a signed iOS archive. Android lint has 0 errors; remaining warnings concern available dependency/tool versions and style/catalog suggestions, not suppressed runtime errors.

## 20 automated tests

- 1000 distinct procedural campaign scenes: every reference pose avoids obstacles, stays inside the map, and finishes with the entire car inside the target. Initial poses are not already complete.
- All first-block levels also complete through the actual guided-control state machine, including narrow targets. Assisted turning points clamp physical travel at the reference segment boundary instead of teleporting.
- A new chapter unlocks only after all ten tasks. Prior results remain; replaying an equal/worse result does not farm experience.
- Original progress format migrates without losing lessons, practice counts or days. Current progress and custom drafts round-trip; invalid numeric data is rejected.
- Rotated obstacles, different vehicle dimensions, whole-body goal checks, reversible motion and quarter-turn radius are checked.
- Custom parallel/reverse-bay/forward-bay layouts have collision-free found plans. Moving the start and changing the vehicle are tested. An overlapping start is rejected. Bounded search failure is not interpreted as impossibility.
- Camera world/screen conversion and steering drag across the angular seam are checked.
- Demonstrations never award completion. Independent play requires stopping; completion is recorded once. Contact recovery preserves the attempt's contact count.

The generator and planner are sampled mathematical models, not evidence that real driving improves or that the approximate entered scene matches reality.

## Actual Android device/emulator tests

A dedicated API 35 ARM64 emulator runs the real APK. `scripts/capture_v3.py` exercises both English and Russian:

1. Current ten-stop chapter appears without a catalog-total counter.
2. A full handwheel input shows its signed angle and full-turn count.
3. Drag a personal layout object, save, force-stop and reopen.
4. Find a path for that edited layout; play and scrub its demonstration.
5. Complete the first campaign task with actual accelerator input, then restart and read saved progress.
6. Run `JourneyDeviceTest` on the emulator: it drives the production motion model through all ten reference maneuvers, records only actual successful sessions, persists the chapter, and verifies the round-trip.
7. Capture the checkpoint celebration, acknowledge it, reveal the next ten tasks and inspect the retained journal.

Checkpoint screenshots use this explicit automated physics-driven QA fixture. They do not claim a human user's achievement or mark a score map complete without driving the model. Evidence: `android-smoke-v3.json`; device test source is in `androidInstrumentedTest`.

## Phone layouts

`check_phone_layouts.py` inspects actual visible controls and map bounds in 12 combinations: driving and editor on 320×568, 360×640, 393×851, 412×915 dp, a 360×640 phone at font scale 1.3, and 640×360 landscape. Screenshots are retained locally in `store/raw/layout-checks`. `phone-layouts.json` records each size and visible map height. This is an emulator configuration matrix, not testing every hardware model.

The minimum observed map height is 148 dp in landscape driving; the smallest portrait driving layout retains 154 dp, with zoom available. Secondary driving controls move into the overflow menu on compact screens. The editor switches to map/tools columns in landscape.

## Store and release assets

There are 16 promotional phone PNGs (eight per locale), two feature graphics, two store icons, two silent 1280×720 H.264 promos, localized titles/descriptions/release notes and a privacy policy source. App UI comes from actual captures. Marketing frames/headlines are separate artwork. The feature graphic crops the actual map using its recorded on-screen bounds. Video uses an actual app recording, slowed and labeled for clarity; no third-party audio is included.

`scripts/check_release.py` checks localized text limits, 4–8 screenshots per locale, image sizes, video size/codec/duration, and 64-bit ELF load-segment alignment. Machine-readable results are in `asset-validation.json`. Android zip alignment is checked with `zipalign -c -P 16 -v 4`. A 16 KB system-image runtime test was not performed.

The release manifest contains no internet, camera, microphone, contacts or location permission. The app-specific AndroidX dynamic-receiver permission remains. Test-runner dependencies are confined to the instrumented-test source set.

The review APK uses a development signature. The release AAB is unsigned because existing upload-key credentials were not supplied. No keystore was changed. Signing, public privacy-policy hosting, optional YouTube upload and Google Play publication remain external release steps; none has been performed automatically.

Physical Android hardware, API 24 runtime, iOS UI, Play pre-launch reports, human usability studies and post-release acquisition/retention measurements have not been completed. No retention uplift is claimed before real measurement.
