# Google Play pack — Parking Coach 0.4.0

English and Russian assets for the free, offline, ad-free app. [Preview all 16 screenshots](preview.jpg). [Ten district themes from the real app](city-gallery.jpg).

| Asset | English | Russian |
| --- | --- | --- |
| Title, short/full description, release notes | `listings/en-US/*.txt` | `listings/ru-RU/*.txt` |
| Eight phone screenshots | `listings/en-US/images/phoneScreenshots/` | `listings/ru-RU/images/phoneScreenshots/` |
| Feature graphic 1024×500 | `listings/en-US/images/featureGraphic.png` | `listings/ru-RU/images/featureGraphic.png` |
| Store icon 512×512 | `listings/en-US/images/icon.png` | `listings/ru-RU/images/icon.png` |
| Silent H.264 promo 1280×720 | `listings/en-US/promo-1280x720.mp4` | `listings/ru-RU/promo-1280x720.mp4` |

Screenshot order: journey, steering/tires/pedals, personal layout editor, found maneuver, first success, saved progress, ten-stop checkpoint, generated-city atlas. Upload individual PNGs; the contact sheet is for review only. `asset-manifest.json` supplies localized alt text and each image's actual source capture.

Checkpoint and expanded-city screenshots use an automated device test that drives each maneuver through the production motion model, then saves the earned results. They show a reproducible QA fixture, not human performance. No AI-generated UI, fake user statistics, remote achievement data or stock driving footage is included.

## Reproduce

JDK 17, Android SDK, Python 3, adb and a dedicated emulator are needed for capture. ImageMagick 7 and fonts are needed to render artwork; FFmpeg renders videos. On non-macOS systems, set `STORE_FONT` and `STORE_FONT_BOLD` to available fonts. Finished assets are already generated and need none of these tools merely to upload them.

```sh
./scripts/build.sh :composeApp:assembleDebug :composeApp:assembleDebugAndroidTest
adb -s emulator-5554 install -r composeApp/build/outputs/apk/debug/composeApp-debug.apk
adb -s emulator-5554 install -r composeApp/build/outputs/apk/androidTest/debug/composeApp-debug-androidTest.apk
python3 scripts/check_phone_layouts.py
python3 scripts/capture_v4.py --serial emulator-5554
python3 scripts/check_city.py
python3 scripts/render_city_gallery.py
python3 scripts/record_demo.py
python3 scripts/render_store.py
python3 scripts/render_video.py
python3 scripts/check_release.py
```

Capture explicitly clears this package's data on the dedicated emulator. It does not support physical devices. Raw captures/recordings are retained locally in ignored `store/raw/`; upload-ready artwork, videos and texts are regular project files. Keep the referenced raw captures with a release archive for provenance.

The promo is slowed and labeled for clarity. Its MP4 must be uploaded separately to YouTube before a Play preview URL can be supplied; no upload has been performed. `promotion-copy.txt` contains unsent release-announcement drafts.

`privacy-policy.html` is an English/Russian source describing local progress and personal layouts; host it at a public HTTPS address. See [release steps](../docs/release.md) and [Russian instructions](../docs/release-ru.md). [Google Play asset requirements](https://support.google.com/googleplay/android-developer/answer/9866151).
