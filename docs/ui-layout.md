# Text and layout rules

Navigation labels are **Уроки / Моя парковка / Прогресс** and **Learn / My parking / Progress**. Each stays on one line. `AppNavigation` shares width according to measured label lengths. If the full names cannot fit at a large font scale, only the middle caption becomes **Парковка / Parking**; its accessible name remains complete. The navigation bar grows with system font size; its captions retain the selected text scale. The latest eight navigation cases in `navigation-checks.json` check both languages, font sizes up to 200%, portrait/landscape and actual transitions to all three tabs.

`ActionLabel` measures wording at the current font scale and available width. It selects a shorter equivalent for constrained controls, rather than shrinking the font or truncating the action. Page titles and instructions may wrap naturally. Critical controls must show their entire label.

The editor toolbar wraps as groups when needed. At large font sizes its tools scroll with a sufficiently tall map. Driving gives the scene all space outside the controls, without an app bar, outer margins or a permanent instruction card. Portrait controls sit below the scene; landscape controls occupy a 280 dp side panel. The larger steering wheel has a fixed marker and rotating stripe, without the tire diagram or visible buttons for setting its position. The angle label stays on one line so steering does not resize the scene. At large font sizes the pedals occupy a separate full-width row; demonstration actions also occupy full width. Map-control symbols and decorative logos/stars are vectors rather than font glyphs inside fixed-size boxes. Stop targets grow from 56 to 72 dp with text size.

Driving options and the lesson title are in the floating top-right menu, including the return action. The top-left info button opens a scrollable dialog with the current step, all steps, scene-guidance toggle and control instructions. Hints do not reduce the star rating. Opening either menu or hints stops motion and pauses the demonstration. A turning-point link appears for four seconds; contact/boundary messages and a rewind action appear only when needed. Scene drawing is clipped to its bounds, including the predicted turning paths.

Parking results show three star slots, an explicit score out of three, and the reason: three stars for no contacts, two for one contact, one for two or more contacts. The same rules appear in the hint dialog; hints, pace and direction changes carry no penalty. Retrying preserves the guidance setting. Progress format 3 upgrades legacy two-star assisted clean parks to three stars once; new two-star contact results round-trip unchanged.

The result dialog also offers Share result. Its main and share actions sit side by side in wide dialogs and stack on narrow phones. The explanation scrolls while actions stay available. Export uses fixed image density, independently of accessibility font settings. See [result sharing](result-sharing.md) for export behavior and checks.

The journey chooses its initial scroll position from measured section positions and current-stop bounds, keeping the overview or district heading intact when it fits.

## Reproduce checks

Build and install both the review and instrumented APKs on the dedicated `emulator-5554`, then run:

```sh
PATH="$ANDROID_HOME/platform-tools:$PATH" python3 scripts/check_text_fit.py
```

The check covers 40 cases: Russian/English; 320×568 dp at font scales 1.0, 1.3 and 2.0; 640×360 landscape at 1.3; the journey, editor, progress and driving screens; and settings, dimensions, checkpoint and demonstration at the largest text size. Scores in this fixture are earned through 100 production-model maneuvers. Tests acknowledge the checkpoint before inspecting ordinary pages.

`TextFitDeviceTest` inspects Compose text-layout results in activity and dialog windows. It checks painted line spans, paragraph height, ellipsis, navigation line count and navigation clipping. Intrinsic Material labels can retain a wider original paragraph than their final width, so checking only `hasVisualOverflow` would produce false width failures. `docs/text-fit-checks.json` records results and source screenshots. This is an emulator matrix, not a claim that every possible device/font configuration was tested.

For the driving layout, run `scripts/check_phone_layouts.py --driving-only` and `scripts/check_text_fit.py --driving-only` after installing the debug and instrumentation APKs. The first checks scene dimensions and visible controls across seven configurations, including 200% text and landscape; `docs/driving-phone-layouts.json` records the results. The second checks driving, hints, options and demonstration in Russian and English at four size/font configurations; results are in `docs/driving-layout-checks.json`.

Run `python3 scripts/check_stars_ui.py` after installing the debug and instrumentation APKs to check all three ratings in Russian and English, at 320×568 dp with standard/200% text and 640×360 dp landscape. The fixture completes through the production motion model and opens the shared result dialog. Checks include full visibility of the star row and heading, in addition to text fitting. `docs/stars-ui-checks.json` records the 18 cases. Unit tests cover real contacts, rewind, restart, guided clean completion and one-time progress migration.

My parking opens directly in the editor. Its Save action stores a named layout; the list button opens saved parkings with previews, edit/practice actions and confirmed deletion. Saving an existing parking updates it unless “Save as a separate variant” is selected. Layouts are independent snapshots and include vehicle calibration, car and target poses, target dimensions and every obstacle. Incomplete layouts can be saved, with practice disabled until their geometry is valid.

The working draft remains automatically retained under `customDraft`; `customDraftId` links it to a saved parking, and `customLibrary` stores the versioned collection. Existing working drafts are retained when the collection is introduced. Switching layouts or choosing a fresh template offers Save, Continue without saving, or Cancel when edits would be replaced. Loading resets the camera to the selected geometry. Practice uses the saved name and returns to the editor; custom parks do not add campaign stars.

Run `python3 scripts/check_saved_parkings.py` after installing the debug and instrumentation APKs on the dedicated emulator. `SavedParkingDeviceTest` exercises creation, copy/update, same-layout save-before-open, repeated practice, activity recreation, deletion cancellation and creating a fresh layout. The script additionally stops the process, checks the on-disk collection and restored editor, then runs 24 Russian/English text-fitting cases covering the editor, saved collection, save dialog and confirmation dialogs at phone/200% text/landscape settings. `docs/saved-parkings-checks.json` records the results. Library unit tests cover serialization, Unicode names, stable identities, independent copies, deletion and malformed payloads.

Saved parking cards expose Share; the collection offers Add from link. Share has native-send and explicit-copy actions. Incoming links open a scrollable preview with a bounded editable link field, a paste action and a fixed Add/Cancel area. Add requires a valid decoded layout. Import refreshes and opens the collection once, while preserving the working draft and its active saved ID. Sharing and import details, wire format and verification are documented in [parking-links.md](parking-links.md).

The system-localization update replaces the EN/RU selector with native resources for twelve languages. Navigation also has localized compact names for all tabs, with full accessibility names retained. Arabic uses RTL for the interface, while city stop controls retain absolute world positions and mathematical ratios retain LTR order. See [localization.md](localization.md).
