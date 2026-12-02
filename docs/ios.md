# iOS preparation and verification

Builds, `.xcresult` bundles and diagnostic captures in `.local/` are temporary
run artifacts. Reproduce checks with the test sources and commands below;
do not commit reports or captures from individual runs.

Open `iosApp/iosApp.xcodeproj`, select the shared **ParkingCoach** scheme, then an iPhone or iPad destination. The deployment target is iOS 15.3. Xcode's build phase uses `scripts/build.sh`, including its Java 17 fallback and project-local Gradle/Kotlin Native caches.

Gradle's heap limit is 4 GB for Kotlin/Native Release linking. The first 2 GB build lost its daemon during linking; the complete arm64 framework build succeeded with 4 GB. Subsequent archives reuse that framework when its inputs are unchanged.

`iosApp/Configuration/Config.xcconfig` keeps `TEAM_ID` separate from `BUNDLE_ID`. Changing the development team must not change `dev.icerock.parking.assistant`: the Firebase configuration and custom URL registration belong to that identifier. Choose your team's signing identity and provisioning profile in Xcode before installing on a physical device or distributing the app. No signing credentials are stored by this task.

## Native integration

- SwiftUI hosts the shared Compose UI. Compose handles keyboard adjustments; content respects UIKit safe areas in portrait and landscape.
- Back navigation recognizes a completed inward swipe from the leading screen edge, including right-to-left layouts. Center drags remain available to the steering wheel and map. Visible navigation remains available through the driving menu.
- Save and import fields have Done actions. Link input uses the URL keyboard without autocorrection.
- Sharing uses `UIActivityViewController` on the active scene. On iPad its popover is centered in the presenter's current bounds, including split view. Result sharing includes the rendered scene, earned score and existing Google Play download link. An App Store link has not been supplied.
- `parkingcoach://…` links are handled by SwiftUI `onOpenURL`, including cold starts, and preview the parking before saving it.
- Localization uses Foundation resources and the primary system language. English is the fallback; there is no language picker.
- `PrivacyInfo.xcprivacy` declares app-container file metadata (`C617.1`, including the stat/fstat symbols in the linked Compose runtime), UserDefaults (`CA92.1`) and elapsed-time calculations (`35F9.1`). Firebase's own bundled manifests remain present. App Store Connect privacy answers still need to reflect the analytics described in `analytics.md`; the required-reason manifest does not replace those answers.

## Repeatable checks

```sh
xcrun simctl list devices available
./scripts/test-ios.sh SIMULATOR_UUID
python3 scripts/check_ios_bundle.py .local/ios-readiness/Build/Products/Debug-iphonesimulator/ParkingAssistant.app
```

The XCTest target uses real taps, keyboard input, pedal holds and native system sharing. It checks navigation, safe areas, saved parking persistence, valid/invalid warm links, cold deep links, actual completion of the first lesson, sharing its result, rotation, edge back and Russian/German/Arabic layouts plus Polish fallback. Screenshots and native element trees are retained in the `.xcresult` bundle, outside version control. The system print preview verifies that sharing receives the rendered scene and earned result, without sending anything to a printer.

## Verified on December 1, 2026

The [verification report](ios-checks.json) records five passing scenarios on iPhone 17 Pro / iOS 26.1 with extra-extra-extra-large system text, and the same five scenarios on iPad mini / iPadOS 18.5. Four iPad scenarios passed in the full run; saving was rerun successfully after avoiding XCUITest's ambiguous duplicate numeric-mode keyboard identifiers. The final keyboard test types an actual English or Russian name, saves it, relaunches the app and imports its shared link after a cold start.

All 52 common unit tests passed on both Kotlin/Native and Android. Android lint passed. The five Android UI regression cases passed, with one targeted camera-test retry: its initial cold-emulator run observed three composition changes against a budget of two, and the unchanged retry recorded two. Sixty car pose changes still produced zero composition changes and visibly moved the rendered pixels. Existing native benchmark navigation identifiers remain available.

The unsigned arm64 Release archive passed bundle validation. The shared UI/text update was also installed on LG K200 with its existing development certificate and without clearing application data. A physical iPhone 12 mini was discoverable, but device access returned `DeviceLocked`; physical iOS execution and App Store submission have not been verified. Select a valid signing team/profile before device installation.

Test launch/reset flags are handled only by Swift `#if DEBUG`. They disable analytics and reset only the test app's defaults. Compose 1.7 requires explicit native tree synchronization for XCTest; it is enabled only for these test launches, preserving production synchronization behavior. This is test infrastructure, not a VoiceOver adaptation.

To exercise larger system text, use `xcrun simctl ui SIMULATOR_UUID content_size extra-extra-extra-large`, run the layout test with `-only-testing:iosAppUITests/ParkingCoachUITests/testSystemLanguagesAndEditorLayout`, then restore `large`.

To produce an unsigned device archive for signing review:

```sh
JAVA_HOME="$(/usr/libexec/java_home -v 17)" xcodebuild \
  -project iosApp/iosApp.xcodeproj -scheme ParkingCoach -configuration Release \
  -destination 'generic/platform=iOS' -derivedDataPath .local/ios-release \
  -archivePath .local/ios-release/ParkingCoach.xcarchive \
  CODE_SIGNING_ALLOWED=NO archive
python3 scripts/check_ios_bundle.py .local/ios-release/ParkingCoach.xcarchive/Products/Applications/ParkingAssistant.app
```

An unsigned archive cannot be installed or submitted. Simulator checks do not establish physical-device frame pacing, memory behavior, haptics, or successful App Store validation.

References: [Compose iOS automation and synchronization](https://kotlinlang.org/docs/multiplatform/compose-ios-accessibility.html), [Kotlin required-reason API usage](https://kotlinlang.org/docs/multiplatform/multiplatform-privacy-manifest.html), [Apple system sharing](https://developer.apple.com/documentation/uikit/uiactivityviewcontroller), [Apple required-reason API declarations](https://developer.apple.com/documentation/bundleresources/describing-use-of-required-reason-api).
