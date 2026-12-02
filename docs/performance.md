# UI performance

## Running the benchmarks

The `benchmark` Android test module uses AndroidX Macrobenchmark 1.4.1 and UI Automator against an isolated, non-debuggable, R8-optimized app. Its package is `dev.icerock.parking.assistant.benchmark`; the runner is `dev.icerock.parking.benchmark`. Normal app data is untouched. Fixtures are confined to `src/androidBenchmark/kotlin`, with their manifest and `profileable` in `src/benchmark`, where Firebase collection is deactivated.

Six production-UI journeys cover cold MainActivity launch, journey/atlas scrolling, editor map drags, accelerator/steering gestures and demonstration playback. Journey fixtures have 80 completed stops; atlas and cold-start fixtures have 800, exposing 81 district cards. Editor zoom-in/out are checked during setup, outside the timed drag interval. UI assertions prevent silently timing the wrong screen. Demonstration starts inside timing, with two native screenshot probes confirming that scene pixels move; legacy Android 6 accessibility ranges can stay zero during visible playback. UI Automator implicit idle synchronization is disabled/restored, and initial settling happens outside timing.

```sh
./scripts/build.sh :composeApp:assembleBenchmark :benchmark:assembleBenchmark
# Put SDK platform-tools on PATH and use an unlocked physical device.
python3 scripts/benchmark_ui.py --serial DEVICE --label current \
  --iterations 5 --report .local/performance-current.json \
  --baseline docs/performance-after.json
```

The runner retains native JSON, logs and Perfetto traces in ignored `store/raw/performance/<label>/`. Reports retain device/OS identity, resolution/density/font scale, valid sample counts, compilation mode, APK/runner hashes, battery state and thermal sleeps. Both reference and candidate use `CompilationMode.Full`. No emulator, profileable or debuggable errors are suppressed.

The baseline APK was built with the same benchmark harness and R8 settings before the rendering changes. Its exact hash and measurements are preserved in [performance-before.json](performance-before.json). Temporary APKs and raw traces under `.local/` were removed during cleanup on 2 December 2026; rebuild comparison binaries from the relevant source revision when rerunning the benchmark.

Regression gates require matching workload protocol, device fingerprint and screen configuration. Frame CPU p95 has baseline × 1.25 + 2 ms headroom; startup median has baseline × 1.25 + 150 ms, and needs at least three valid samples. These are device-specific noise allowances. Change `protocol` when gestures, fixtures, timing windows or compilation mode change. Rebaseline when hardware, OS or benchmark dependencies change.

## Deterministic Compose UI tests

`ComposePerformanceTest` uses Android Compose UI Test 1.7.6, matching the Android version resolved by Compose Multiplatform 1.7.3. Emulator tests validate correctness independently of physical timing:

- Sixty pose updates must move actual car pixels with at most two composition changes; the original renderer caused sixty changes.
- Real accelerator/brake hold and release, multi-sample wheel input and touch cancellation operate `DriveSession`.
- Editor pan plus two zoom actions have a budget of two composition changes. Zoom may re-record the scene; pan changes its layer transform.
- Twelve states compare the driving/editor renderers with direct result-export drawing, including pan, zoom, steering, contact colour, hints and an object moved outside the initial fit bounds. Viewports are clipped independently. Small anti-aliasing differences are tolerated; visible differences fail and save comparison PNGs.

```sh
./scripts/build.sh :composeApp:assembleDebug :composeApp:assembleDebugAndroidTest
# Install both APKs on the test emulator, then:
adb -s emulator-5554 shell am instrument -w -r \
  -e class ru.alex009.apps.parking.assistant.ComposePerformanceTest \
  dev.icerock.parking.assistant.test/androidx.test.runner.AndroidJUnitRunner
```

## Rendering structure

`ParkingMap.kt` owns grid, object, foreground and scale-ruler drawing shared with result export. `DrivingMap` reads pose/trail/contact during drawing; the screen observes discrete UI state. Its static backdrop has a bounded cached layer. Predicted tracks are built in car-local coordinates when steering changes, then transformed with the car.

The editor retains vector commands at the current zoom. Panning updates `graphicsLayer` translation and the grid/ruler, without rebuilding cars or recomposing tools. Zoom re-records the vectors, preserving sharpness and pixel stroke widths. Cars use local geometry, so moving them changes a transform instead of repeatedly tessellating positioned shapes on Android 6. `DrawingCache.kt` bounds offscreen textures by dimensions and area; large surfaces retain normal vector rendering.

`DemonstrationTimeline` isolates the frequently changing slider; gear uses `derivedStateOf`, and wheel animation is read during drawing. Pointer rotation accumulates locally so several samples arriving before the next composition are retained. The app avoids constructing basic lesson routes when no start lesson was requested, and the editor remembers its bounded scene across camera changes.

Release enables R8 and resource shrinking. ProfileInstaller supports library-provided profiles and benchmark compilation controls. No blanket stability annotations or global stability exceptions were added. Compiler reports are opt-in and stay under `build/`:

```sh
./scripts/build.sh -PcomposeReports=true :composeApp:compileReleaseKotlinAndroid --rerun-tasks
```

Inspect `composeApp/build/compose-reports`. Strong skipping is already enabled by the existing Kotlin compiler. An aggregate skippable percentage is not a performance score.

## Measurement limits

The checked-in [baseline](performance-before.json) and [candidate](performance-after.json) contain physical LG K200 / Android 6 evidence. CPU frame duration is the UI/render pipeline interval, not GPU time or a dropped-frame percentage. Android 6 lacks the modern frame-overrun metric. Its legacy startup trace can yield fewer valid samples than requested; insufficient samples remain visible and do not produce a startup pass/fail claim.

The retained hardware run uses unlocked CPU clocks and three measured repetitions per case. Small changes may be noise. These results do not establish jank-free behavior on every device. iOS shares and compiles the rendering changes; Android timing results are not iOS benchmarks.

## References

- [Android: Macrobenchmark setup](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview)
- [Android: frame/startup metrics](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics)
- [Compose: defer state reads](https://developer.android.com/develop/ui/compose/performance/bestpractices)
- [Perfetto analysis](https://perfetto.dev/docs/analysis/getting-started)

## Retained run — 1 December 2026

| Journey | Before p95, ms | After p95, ms | Change |
| --- | ---: | ---: | ---: |
| Driving with guidance | 46.9 | 33.7 | -28.3% |
| Demonstration | 71.1 | 30.8 | -56.7% |
| Editor map drags | 93.7 | 42.0 | -55.2% |
| Journey scroll | 20.1 | 21.1 | +4.8% |
| Atlas scroll | 36.6 | 30.5 | -16.7% |

All six UI benchmark scenarios passed in both builds. The five frame comparisons pass the device-specific regression gate. The +4.8% journey-scroll change is within the configured noise allowance; no improvement is claimed for that unchanged city-rendering path. Startup yielded two valid baseline samples and one candidate sample, so its timing is retained but excluded from the performance gate.

The deterministic suite passes four Compose UI tests, four existing feature integration tests, 52 common unit tests and ten layout configurations. Pose changes produce zero composition changes; editor pan plus two zoom actions produce two. See [performance-checks.json](performance-checks.json).
