# Release 0.4.0 (versionCode 7)

## Prepared outputs

The Android application ID is unchanged. The app is entirely free and has no ads, purchases or account requirements; optional Firebase usage analytics can be disabled in Settings. Android minSdk is 23 (Android 6.0/6.0.1); compile/target SDK is 36. The existing upload keystore in the repository is unchanged.

`release/parking-coach-0.4.0-review.apk` is a development-signed APK for a separate test device or emulator. It cannot update an installed production-signed copy; do not uninstall a real user's app just to test it.

`release/parking-coach-0.4.0-unsigned.aab` is the release bundle. Signing was deliberately not fabricated: the existing key's credentials were not provided. An unsigned bundle cannot be uploaded to Google Play.

## Sign with the existing upload key

Supply the following environment variables through your local secret manager or shell environment; do not put passwords in source files or command history:

- `PARKING_KEYSTORE`: path to the existing upload keystore (defaults to the unchanged `android-release.jks`).
- `PARKING_KEY_ALIAS`: alias for the existing upload key.
- `PARKING_STORE_PASSWORD`: keystore password.
- `PARKING_KEY_PASSWORD`: key password.

Then run:

```sh
./scripts/build.sh :composeApp:bundleRelease
```

With all three credentials present, the build uses the `upload` signing configuration. Verify the resulting bundle's signature with `jarsigner -verify`. Match its certificate to the upload certificate in Play Console. Do not create a replacement key merely to make the build sign.

Before submission, check the highest versionCode already used in Play Console; 7 was chosen from this repository's previous value of 6. If Console already has versionCode 7 or higher, raise the project value and rebuild.

## Google Play content

Copy the localized title, short description, full description and release notes from `store/listings/en-US` and `store/listings/ru-RU`. Upload the corresponding `images/icon.png` (512×512), `images/featureGraphic.png` (1024×500), and `images/phoneScreenshots/01…08` (1080×1920).

The two silent 1280×720 promo files are ready for a separately authorized YouTube upload; Play's preview field takes a video URL, not an MP4. No upload or publication has been performed.

The privacy policy source is `store/privacy-policy.html`. Host it at a public HTTPS URL under your control and use that URL in Console, or reconcile it with the existing policy destination. Local file paths are not valid public policy URLs. Its statements now describe Firebase usage analytics, pseudonymous installation/device data, local preferences, the collection switch, user-initiated sharing, no ads/accounts and no camera/location/microphone access. Publish the updated policy and revise Play Data safety / App Store privacy declarations before distributing this analytics-enabled build. See `analytics.md` for collected fields and Firebase setup.

The listing describes the generated city with ten visual district themes, a moving car, a persistent city atlas, the ten-stop procedural journey, local layout editor with bounded route search, and visible multi-turn wheel/pedals. The app's application ID and installed-user update path are preserved. The simulator does not claim to find parking spaces or to replace practical driving instruction.

## Validation evidence

Release builds now enable R8 optimization and resource shrinking. The isolated `benchmark` variant inherits those settings and uses a separate application ID; its fixture Activity is absent from the production manifest. Run the physical-device UI performance checks in [performance.md](performance.md) before changing rendering paths or benchmark baselines.

See `docs/verification.md`, `docs/android-smoke-v4.json` and `docs/asset-validation.json`. Review on a physical device and use Play's pre-launch report before promoting a signed release. Population retention improvements are hypotheses until actual post-release measurement; no uplift has been claimed.

This preparation does not publish, commit, push or contact users/instructors automatically.
