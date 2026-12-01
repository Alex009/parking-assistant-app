# Verification — Parking Coach 0.4.0, 25 November 2026

## Home performance on LG K200 — 1 December 2026

Measured on a physical LG K200 running Android 6.0.1, 720×1280 px at 320 dpi, with the screen awake and the existing saved progress. Initial logcat showed `Choreographer: Skipped 62 frames!`; gfxinfo identified slow UI work and slow draw-command submission. The city constructed ten complete parking scenes just to obtain accessible stop names, rebuilt road-point lists during drawing, and rendered the static illustration together with the animated car.

The final change keeps the illustration vector-based. Car animation state is read only during drawing, independently of the static scenery and stop composition. Android retains the static vector commands and caches both the scenery and the complete map in graphics layers, including the expensive rounded controls and gradient. There is no manually generated Bitmap or replacement raster asset. The renderer's temporary textures use the current layout resolution and are invalidated when size or content changes. Oversized maps fall back to ordinary vector rendering; each cached layer is limited to two megapixels and 4096 px per dimension. Atlas previews now draw only their visible 176 dp height. Stop names use the same seed prefix as full lessons without constructing routes or collision geometry; full scenes are created when opened.

Three runs per variant used the same four alternating 500 ms swipes after a process launch and a two-second settling period. Gfxinfo was reset before the swipes. The following are medians of the three run summaries; jank uses Android's 16.7 ms frame budget. Raw run summaries are in [home-performance.json](home-performance.json).

| Variant | P95 frame time | Janky frames |
| --- | ---: | ---: |
| Original installed debug APK | 117 ms | 72.00% |
| Deferred animation reads and retained vector commands only | 117 ms | 68.18% |
| Manual bitmap cache, tested and removed | 44 ms | 75.69% |
| GPU cache of scenery only | 44 ms | 77.93% |
| Final GPU cache of scenery and complete map | 24 ms | 26.44% |

Retaining vector commands alone did not fix this device's rendering cost, which supports caching their rendered output as well. The complete map cache reduces median P95 by about 4.9× and substantially reduces jank. These debug-build measurements still contain frames over budget and do not establish a constant 60 FPS or results on other devices. Median process-launch time was essentially unchanged: 1520 → 1494 ms. On this device the two retained GPU layers occupy 10 MiB in total; final process PSS was about 56 MiB.

Reproduce after installing each comparison build, keeping the phone awake and unlocked:

```sh
python3 scripts/profile_home.py --serial DEVICE_SERIAL --output .local/performance/comparison --runs 3
```

Android unit tests (23 tests, including English/Russian map-name parity for 1000 campaign scenes), debug lint (0 errors, 5 existing warnings), debug APK/test APK assembly, and shared iOS Simulator ARM64 compilation pass. `TextFitDeviceTest` passes on this Android 6.0.1 device in both Russian and English. Actual UI taps open the atlas, return to its district, open stop 2's matching lesson and return home. The current stop remains a 112×112 px (56×56 dp) target. Saved preferences compare equal to the snapshot taken before installing the changes. The final debug APK is installed on the phone.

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

The earlier offline-only release contained no internet permission. The Firebase analytics update adds internet/network access and removes advertising-ID/AdServices permissions; camera, microphone, contacts and device location remain absent. See `analytics.md`. The app-specific AndroidX dynamic-receiver permission remains. Test-runner dependencies are confined to the instrumented-test source set.

The review APK uses a development signature. The release AAB is unsigned because existing upload-key credentials were not supplied. No keystore was changed. Signing, public privacy-policy hosting, optional YouTube upload and Google Play publication remain external release steps; none has been performed automatically.

Physical Android hardware, API 24 runtime, iOS UI, Play pre-launch reports, human usability studies and post-release acquisition/retention measurements have not been completed. No retention uplift is claimed before real measurement.

## UI copy cleanup

Removed promotional/technical subtitles from the header, settings, journey, progress, atlas and editor. Kept maneuver instructions, dimensions, results and checkpoint celebration. English/Russian home and settings were inspected for the removed phrases; all six city phone configurations retained visible first-stop controls, and portrait overviews retained their XP cards. The English/Russian functional capture flow was re-run. Android APK/AAB, shared iOS sources and lint pass; no domain logic changed. Store text, screenshots, feature graphics and promo captions were refreshed.

## Text fitting

All 40 cases in `text-fit-checks.json` pass. The instrumented check measures rendered text, including dialog windows, one-line navigation and absence of ellipsis/clipping. Russian and English are checked on 320 dp portrait at 100%, 130% and 200% text, plus landscape at 130%. The largest-text cases also inspect settings, dimensions, checkpoint and demonstration. See `ui-layout.md` for the method and reproduction steps. Updated captures and the promo use the compact navigation and controls.

The revised descriptive navigation labels are checked separately in `navigation-checks.json`. The eight cases exercise every tab in both languages at 100%, 130% and 200% text and landscape at 130%. Width is allocated to full labels before using a shorter middle caption. Other text-layout evidence is retained from the unchanged screens.

## Firebase Analytics — 1 December 2026

The analytics update uses the provided Android/iOS client configs for `parking-assistant-e39c1`. The final Android unit suite passes 51 tests (including eight analytics tests), debug lint has no errors, and shared iOS compilation plus the full Xcode simulator app build pass. The Android UI integration test verifies the collection switch, its persisted setting, actual editor/save/copy/result-share actions and the real Firebase adapter. Firebase accepted its event upload with HTTP 204; SDK logs show the numeric schema parameters without invalid-name/parameter-limit errors. Six RU/EN settings cases include standard text, 200% text and landscape; both heading visibility and text fitting are checked. See [analytics-checks.json](analytics-checks.json).

The iOS simulator initializes Analytics 12.11.0 with collection enabled and the advertising identity dependency absent; its Analytics upload endpoint returned HTTP 204. This was an unsigned simulator build, whose Firebase Installations helper also logged a Keychain `-34018` warning; physical iOS release signing was not tested. No iOS share-sheet interaction or Firebase-console dashboard inspection is implied by these checks.

The review APK was installed on the connected LG K200 with `adb install -r`, retaining existing app data, and MainActivity resumed successfully. DebugView mode is enabled on that development device. GA4 custom definitions, BigQuery export and dashboard configuration have not been created automatically; the event dictionary and instructions are in [analytics.md](analytics.md). The hosted privacy policy and store declarations still need their described release updates before publication.

## System localization — 1 December 2026

All twelve native catalogs contain 298 strings and eight plural resources. Catalog generation/parity, 52 common unit tests, Android debug/test assembly, lint (zero errors) and shared iOS compilation pass. The full Xcode simulator app builds successfully. Android device checks resolve every native string/plural, regional language variants, Arabic/Russian plural categories and decimal/digit formatting; they verify that a legacy saved language is ignored, the selector is absent, live system changes update Compose, and an unsupported primary language falls back to English even with Russian as a secondary language. Actual Compose text geometry verifies mathematical ratio order in RTL. Twelve localized result PNGs are rendered; Arabic, German and Japanese cards were visually inspected.

All 99 UI cases pass in [localization-checks.json](localization-checks.json): six main screens in all twelve languages, representative hints, Arabic/German/French/Hindi at 200% text, three landscape languages and Turkish-to-English fallback. Targeted reruns cover navigation changes and measured font heights. Each case retains its tested APK hash; unchanged cases retain their earlier passing evidence. Screenshots remain in ignored `store/raw/localization/`.

The final iOS simulator app validates all twelve catalogs through Foundation, including native plurals, positional arguments and number formatting. Launch checks select Arabic for primary `ar`, and English for primary `tr` with secondary `ru`; the Arabic screen and world-space stop positions were inspected. Physical iOS and a complete iOS UI matrix were not tested.

The final review APK was installed on LG K200 with `adb install -r`, retaining existing user data. MainActivity resumed successfully. Architecture, editing workflow and official Compose/Android/Apple references are documented in [localization.md](localization.md).

## Compose UI performance — 1 December 2026

The isolated release-like Macrobenchmark app completes six real UI scenarios on LG K200 / Android 6, with three measured repetitions per build. The final CPU frame p95 changes are 46.9→33.7 ms for driving, 93.7→42.0 ms for editor drags, 71.1→30.8 ms for demonstration, 20.1→21.0 ms for journey scrolling and 36.6→30.5 ms for atlas scrolling. All five comparisons pass the documented device-specific regression gate; the small journey-scroll difference is within its noise allowance. Cold-start UI assertions pass, but two baseline and one candidate timing samples are insufficient for a startup performance gate. Native JSON, trace links, hashes and measurement limits are in [performance.md](performance.md).

Four deterministic Compose UI tests pass, including actual input/cancellation, twelve rendering comparisons against direct export drawing and an object outside the initial fit bounds. Sixty pose updates produce zero composition changes, compared with sixty in the original implementation. Editor pan and two zoom actions stay within a two-composition budget. Four feature integration tests (saved layouts, result sharing, links and native localization), ten 200%-text/landscape/RTL layout checks, 52 common unit tests, Android lint (zero errors), optimized release APK/AAB, shared iOS compilation and the full Xcode simulator app build pass. See [performance-checks.json](performance-checks.json).

Production release uses R8/resource shrinking and excludes the benchmark fixture Activity/profileable manifest. The review APK is signed with the existing development certificate; no upload key was changed. Android timings do not establish iOS performance or universally jank-free behavior.

The optimized, development-signed release APK was installed on LG K200 with `adb install -r`; MainActivity resumed, the existing three-star results and current route stop remained visible, and package flags confirm `DEBUGGABLE` is absent. Temporary benchmark packages and their device-side traces were removed after host collection.
