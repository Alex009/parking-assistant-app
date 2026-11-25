# Verification — 25 November 2026

## Build and automated checks

Final source builds with JDK 17, Gradle 8.13 and AGP 8.10.1. Android target/compile API is 36; min API remains 24. Kotlin and Compose versions are retained from the original project. The Gradle wrapper was moved to a locally available compatible release and AGP was upgraded to support API 36.

Successful command:

```sh
./scripts/build.sh :composeApp:compileKotlinIosSimulatorArm64 :composeApp:testDebugUnitTest :composeApp:lintDebug :composeApp:assembleDebug :composeApp:bundleRelease
```

- **11 unit tests passed**: six geometry/progress tests and five session tests.
- All six lesson demonstration routes and 31 daily scenario samples stay inside their maps, avoid every obstacle and finish with the complete body inside the target.
- Straight and turning integration are reversible; a quarter turn matches the configured turning radius.
- Collision checks include rotated corners; target checks reject partial parking or an incorrect heading.
- Demonstrations cannot award lesson completion. Releasing the drive control is required for success, and success is recorded once.
- Guided turning points stop the car before the next steering action. Rewind clears the immediate contact state while keeping the attempt's contact count.
- Progress serialization, best-score preservation and stable/day-varying daily exercises are checked.
- Android debug lint: **0 errors, 13 warnings**, limited to available dependency/tool upgrades and a SharedPreferences KTX style suggestion. No runtime or policy warnings are suppressed.
- Shared Kotlin source compilation for **iOS Simulator ARM64 passed**. An iOS simulator/device run and signed iOS app archive were not performed.
- Android APK zip alignment check with `zipalign -c -P 16 -v 4` passed. All bundled 64-bit ELF load segments are checked for at least 16 KB alignment by `scripts/check_release.py`. A 16 KB system-image runtime test was not performed.
- The merged Android release manifest contains no internet, camera, microphone, contacts or location permissions. Its sole permission is the app-specific AndroidX dynamic-receiver permission.
- The release AAB is intentionally unsigned pending the existing upload-key credentials; the review APK uses a development signature.

## Actual Android UI checks

A dedicated Pixel 5 / Android 15 API 35 ARM64 emulator was created under `.local/avd`. The app was exercised using Android input events, not a separately implemented mockup.

Both English and Russian passed:

1. Start the parallel-parking demonstration without earning progress.
2. Complete the first lesson with actual reverse-button input.
3. Force-stop and reopen; the completed lesson and practice count remain.
4. Steer into an obstacle; contact location and feedback appear.
5. Rewind from contact; controls become usable again.
6. Android system Back returns from a lesson to the learning screen.

Machine-readable evidence: `android-smoke.json`. Screenshot 04 was recaptured after enlarging the next-lesson action; source behavior is otherwise unchanged. The capture script reproduces the same scenarios.

Additional layout inspection covers portrait, landscape, and a small phone with increased system font size. The final landscape layout separates the hint/map column from the control column so movement controls remain visible. Raw inspection captures are retained locally in `store/raw/`.

## Store assets

`scripts/check_release.py` validates all localized title/description/release-note limits, 14 phone screenshot dimensions, both feature graphics and both icons, both video dimensions/duration/codecs, plus ELF alignment. All 42 checks passed. Results: `asset-validation.json`.

- Phone images: **14**, seven per language, 1080×1920 PNG.
- Feature graphics: **2**, 1024×500 PNG.
- Store icons: **2**, 512×512 PNG; one shared SVG source and platform icon assets.
- Silent promo videos: **2**, 1280×720 H.264, derived from an actual Android screen recording.
- English/Russian listing text, release notes, alt text/provenance manifest and privacy policy source.

Screenshots show real controls and real earned results. Surrounding marketing headlines are separate artwork. `git diff --check` and Python syntax compilation of helper scripts also pass.

## Limits

These checks establish buildability and the tested educational flow, not better retention or improved driving on real roads. No physical Android device, API 24 runtime, iOS UI session, Google Play pre-launch report, actual store experiment or post-release cohort measurement has been performed. Signing, public privacy-policy hosting, any video upload and store publication remain external release steps described in `release.md`.
