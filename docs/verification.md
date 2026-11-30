# Verification — Parking Coach 0.4.0, 25 November 2026

## Android 6 compatibility update — 30 November 2026

The current minimum Android SDK is 23, covering Android 6.0 and 6.0.1. Compile/target SDK remains 36; dependency versions are unchanged. The evidence below this section records the earlier API 24 build and UI checks.

```sh
./scripts/build.sh :composeApp:testDebugUnitTest :composeApp:lintDebug :composeApp:assembleDebug :composeApp:bundleRelease --offline
```

This command passes: all 23 unit tests pass, debug lint reports 0 errors (5 warnings), and the debug APK and unsigned release AAB build successfully. Manifest merging succeeds without minimum-SDK overrides. `aapt dump badging` confirms `sdkVersion:'23'` and `targetSdkVersion:'36'` in the rebuilt APK at `composeApp/build/outputs/apk/debug/composeApp-debug.apk`. The rebuilt bundle is at `composeApp/build/outputs/bundle/release/composeApp-release.aab`.

Android 6.0/6.0.1 runtime testing has not been performed; no API 23 emulator image is installed locally. Earlier API 35 UI evidence does not establish API 23 runtime behavior. Existing packaged archives in `release/` must be regenerated before distribution.

## Build

JDK 17, Gradle 8.13, Android Gradle Plugin 8.10.1. Android minSdk 24, compile/target API 36. Kotlin 2.1.21 and Compose 1.7.3 remain pinned. Version name 0.4.0, versionCode 7. The existing application ID is unchanged.

```sh
./scripts/build.sh :composeApp:testDebugUnitTest :composeApp:compileKotlinIosSimulatorArm64 :composeApp:lintDebug :composeApp:assembleDebug :composeApp:assembleDebugAndroidTest :composeApp:bundleRelease
```

The Android APK/AAB and shared iOS Simulator ARM64 Kotlin code compile. This is not an iOS UI run or a signed iOS archive. Android lint has 0 errors; remaining warnings concern available dependency/tool versions and style/catalog suggestions, not suppressed runtime errors.

## 23 automated tests

- 1000 seeded city districts: ten stops fit 56 dp targets on a 280 dp map; buildings do not cover stop targets; every district has scenery; road interpolation stays in bounds. Seeds reproduce the same city, and the first ten districts have ten distinct themes. Visual generation does not mutate lesson identity or saved progress.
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

A dedicated API 35 ARM64 emulator runs the real APK. `scripts/capture_v4.py` exercises both English and Russian:

1. Current ten-stop chapter appears without a catalog-total counter.
2. A full handwheel input shows its signed angle and full-turn count.
3. Drag a personal layout object, save, force-stop and reopen.
4. Find a path for that edited layout; play and scrub its demonstration.
5. Complete the first campaign task with actual accelerator input, then restart and read saved progress.
6. Run `JourneyDeviceTest` on the emulator: it drives the production motion model through all ten reference maneuvers, records only actual successful sessions, persists the chapter, and verifies the round-trip.
7. Capture the checkpoint celebration, acknowledge it, reveal the next ten tasks and inspect the retained city atlas. The atlas contains only the completed and current districts.

Checkpoint screenshots use this explicit automated physics-driven QA fixture. They do not claim a human user's achievement or mark a score map complete without driving the model. Evidence: `android-smoke-v4.json`; device test source is in `androidInstrumentedTest`.

`scripts/check_city.py` also earns 100 tasks through the production motion model, opens all ten distinct past themes, verifies an actual map-stop button launches driving, and checks city stop targets and atlas access at six phone configurations. These fixture results are not human performance. `city-checks.json` records outcomes; `store/city-gallery-sources.json` records the real capture crops used for the visual review sheet.

## Phone layouts

`check_phone_layouts.py` provides the retained 0.3 baseline for the unchanged driving/editor UI in 12 combinations: driving and editor on 320×568, 360×640, 393×851, 412×915 dp, a 360×640 phone at font scale 1.3, and 640×360 landscape. Screenshots are retained locally in `store/raw/layout-checks`. `phone-layouts.json` records each size and visible map height. This is an emulator configuration matrix, not testing every hardware model.

For 0.4, the English/Russian driving/editor functional flows were re-run, and the new city map was checked on the same six configurations: all current-stop targets are 56×56 dp and the persistent atlas button remains accessible.

The minimum observed map height is 148 dp in landscape driving; the smallest portrait driving layout retains 154 dp, with zoom available. Secondary driving controls move into the overflow menu on compact screens. The editor switches to map/tools columns in landscape.

## Store and release assets

There are 16 promotional phone PNGs (eight per locale), two feature graphics, two store icons, two silent 1280×720 H.264 promos, localized titles/descriptions/release notes and a privacy policy source. App UI comes from actual captures. Marketing frames/headlines are separate artwork. The feature graphic crops the actual map using its recorded on-screen bounds. Video uses an actual app recording, slowed and labeled for clarity; no third-party audio is included.

`scripts/check_release.py` checks localized text limits, 4–8 screenshots per locale, image sizes, video size/codec/duration, and 64-bit ELF load-segment alignment. Machine-readable results are in `asset-validation.json`. Android zip alignment is checked with `zipalign -c -P 16 -v 4`. A 16 KB system-image runtime test was not performed.

The release manifest contains no internet, camera, microphone, contacts or location permission. The app-specific AndroidX dynamic-receiver permission remains. Test-runner dependencies are confined to the instrumented-test source set.

The review APK uses a development signature. The release AAB is unsigned because existing upload-key credentials were not supplied. No keystore was changed. Signing, public privacy-policy hosting, optional YouTube upload and Google Play publication remain external release steps; none has been performed automatically.

Physical Android hardware, API 24 runtime, iOS UI, Play pre-launch reports, human usability studies and post-release acquisition/retention measurements have not been completed. No retention uplift is claimed before real measurement.

## UI copy cleanup

Removed promotional/technical subtitles from the header, settings, journey, progress, atlas and editor. Kept maneuver instructions, dimensions, results and checkpoint celebration. English/Russian home and settings were inspected for the removed phrases; all six city phone configurations retained visible first-stop controls, and portrait overviews retained their XP cards. The English/Russian functional capture flow was re-run. Android APK/AAB, shared iOS sources and lint pass; no domain logic changed. Store text, screenshots, feature graphics and promo captions were refreshed.

## Text fitting

All 40 cases in `text-fit-checks.json` pass. The instrumented check measures rendered text, including dialog windows, one-line navigation and absence of ellipsis/clipping. Russian and English are checked on 320 dp portrait at 100%, 130% and 200% text, plus landscape at 130%. The largest-text cases also inspect settings, dimensions, checkpoint and demonstration. See `ui-layout.md` for the method and reproduction steps. Updated captures and the promo use the compact navigation and controls.

The revised descriptive navigation labels are checked separately in `navigation-checks.json`. The eight cases exercise every tab in both languages at 100%, 130% and 200% text and landscape at 130%. Width is allocated to full labels before using a shorter middle caption. Other text-layout evidence is retained from the unchanged screens.
