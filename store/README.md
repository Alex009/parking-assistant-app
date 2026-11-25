# Google Play material pack

A complete English/Russian listing set for Parking Coach 0.2.0. The app is free, offline and contains no ads or purchases.

| Asset | English | Russian |
| --- | --- | --- |
| Title, short/full description, release notes | `listings/en-US/*.txt` | `listings/ru-RU/*.txt` |
| Phone screenshots (7 per language) | `listings/en-US/images/phoneScreenshots/` | `listings/ru-RU/images/phoneScreenshots/` |
| Feature graphic, 1024×500 | `listings/en-US/images/featureGraphic.png` | `listings/ru-RU/images/featureGraphic.png` |
| Store icon, 512×512 | `listings/en-US/images/icon.png` | `listings/ru-RU/images/icon.png` |
| Silent promo, 1280×720 | `listings/en-US/promo-1280x720.mp4` | `listings/ru-RU/promo-1280x720.mp4` |

[Preview every screenshot](preview.jpg). The contact sheet is for review; upload the individual PNGs. `asset-manifest.json` maps every promotional screenshot to its original actual capture and supplies localized alt text.

Screenshot story:

1. A clear first lesson and first action.
2. Understand when to steer.
3. Watch, pause, then try independently.
4. Complete a real parking attempt.
5. See locally saved progress.
6. Revisit lessons and daily practice.
7. See a contact, rewind and retry.

All phone images come from the actual running Android build. Progress shown was earned using the controls on a dedicated emulator; demonstration playback does not award progress. Surrounding headlines and frames are artwork, not additional app screens. Demo screenshots show different moments because they were captured during real playback. No AI-generated UI or invented usage statistics are used.

## Reproduce

Requirements: JDK/Android SDK for the app, `adb`, Python 3, ImageMagick 7, and FFmpeg (for videos). Artwork uses Arial on macOS; set `STORE_FONT` and `STORE_FONT_BOLD` to available fonts on another system. The upload images are already generated; no tools are needed just to use them.

```sh
./scripts/build.sh
adb -s emulator-5554 install -r composeApp/build/outputs/apk/debug/composeApp-debug.apk
python3 scripts/capture_android.py --serial emulator-5554
python3 scripts/render_store.py
python3 scripts/check_release.py
```

The capture script **clears this package's test data** and accepts only emulator serials; use a dedicated emulator. `store/raw/` retains original captures locally and is ignored by Git. Generated PNGs, SVG source, text, videos and the provenance manifest are regular project files. Keep the raw sources with the release archive if needed for review.

The raw demo video was recorded on the same test emulator with Android `screenrecord`, showing the actual parallel-parking demonstration. `scripts/render_video.py` makes both localized silent videos from `raw/demo.mp4`. No music or third-party footage is included. Promos require a YouTube URL to appear in Play; the files have not been uploaded.

`privacy-policy.html` is an English/Russian policy source to host at your own HTTPS destination. See [release instructions](../docs/release.md) for signing and store submission details.

Reference: [Google Play preview asset requirements](https://support.google.com/googleplay/android-developer/answer/9866151). Text limits and image dimensions are checked by `scripts/check_release.py`.
