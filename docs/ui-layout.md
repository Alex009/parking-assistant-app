# Text and layout rules

Navigation labels are **Уроки / Моя парковка / Прогресс** and **Learn / My parking / Progress**. Each stays on one line. `AppNavigation` shares width according to measured label lengths. If the full names cannot fit at a large font scale, only the middle caption becomes **Парковка / Parking**; its accessible name remains complete. The navigation bar grows with system font size; its captions retain the selected text scale. The latest eight navigation cases in `navigation-checks.json` check both languages, font sizes up to 200%, portrait/landscape and actual transitions to all three tabs.

`ActionLabel` measures wording at the current font scale and available width. It selects a shorter equivalent for constrained controls, rather than shrinking the font or truncating the action. Page titles and instructions may wrap naturally. Critical controls must show their entire label.

The editor toolbar wraps as groups when needed. At large font sizes its tools scroll with a sufficiently tall map. Driving has a readable portrait layout with a fixed minimum map height and separate full-width pedals; demonstration actions also occupy full width. Map-control symbols and decorative logos/stars are vectors rather than font glyphs inside fixed-size boxes. Stop targets grow from 56 to 72 dp with text size.

The journey chooses its initial scroll position from measured section positions and current-stop bounds, keeping the overview or district heading intact when it fits.

## Reproduce checks

Build and install both the review and instrumented APKs on the dedicated `emulator-5554`, then run:

```sh
PATH="$ANDROID_HOME/platform-tools:$PATH" python3 scripts/check_text_fit.py
```

The check covers 40 cases: Russian/English; 320×568 dp at font scales 1.0, 1.3 and 2.0; 640×360 landscape at 1.3; the journey, editor, progress and driving screens; and settings, dimensions, checkpoint and demonstration at the largest text size. Scores in this fixture are earned through 100 production-model maneuvers. Tests acknowledge the checkpoint before inspecting ordinary pages.

`TextFitDeviceTest` inspects Compose text-layout results in activity and dialog windows. It checks painted line spans, paragraph height, ellipsis, navigation line count and navigation clipping. Intrinsic Material labels can retain a wider original paragraph than their final width, so checking only `hasVisualOverflow` would produce false width failures. `docs/text-fit-checks.json` records results and source screenshots. This is an emulator matrix, not a claim that every possible device/font configuration was tested.
