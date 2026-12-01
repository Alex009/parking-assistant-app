# Result sharing

After completing a basic, campaign or custom parking, Share result opens the native system share sheet with a PNG and a localized caption containing the Google Play download link:

https://play.google.com/store/apps/details?id=dev.icerock.parking.assistant

Only Google Play is included, as requested. No upload, account or network permission is needed to generate or share a card. The user chooses the recipient in the system sheet.

The 1080 × 1440 card contains the lesson name, earned rating out of three stars, contacts, direction changes, distance, and the actual final scene. A dashed outline marks the start, a golden line shows the driven path and the mint car marks the finish. The scene uses the same vector renderer as driving and expands to include the full recorded path. It excludes instructional reference routes. The download URL is also printed in the card because some receiving apps omit image captions.

The result is snapshotted before asynchronous encoding. Retrying or leaving the dialog cannot alter the exported attempt. Unfinished attempts and demonstrations cannot be exported as successful results. The button prevents duplicate taps while preparing the image and offers a localized retry message if sharing fails.

Android encodes PNG on the IO dispatcher into a unique file for each share. A non-exported FileProvider exposes only the `parking-results/` cache folder, with temporary read permission, `EXTRA_STREAM`, URI ClipData and `EXTRA_TEXT`. Files are not overwritten; PNG files older than 48 hours are removed when preparing a subsequent share. iOS encodes the bitmap on the default dispatcher and presents a UIImage plus caption through UIActivityViewController, with an iPad popover anchor.

## Verification

Build and install the debug and instrumentation APKs on the dedicated `emulator-5554`, then run:

```sh
python3 scripts/check_result_sharing.py
```

The flow earns completion through the production motion model, renders six cards (both languages and all three ratings) and an 80-character title, decodes the resulting PNGs, checks scene/path/car pixels, verifies unique readable content URIs and the download caption, and taps the real share button. The script confirms that the native chooser opens without choosing a recipient.

It also runs 18 result-dialog checks: Russian and English, three ratings, 320 × 568 dp at standard and 200% font sizes, and 640 × 360 dp landscape at 130% text. Checks cover text fitting, full heading/star/score visibility and the share action. Results are recorded in [result-sharing-checks.json](result-sharing-checks.json); generated PNGs and screenshots are kept in ignored `store/raw/result-sharing/`.

Common unit tests cover snapshot independence after retry, rejection of unfinished/demo results, localized download captions, and scene bounds around detours. Android unit tests, debug lint, shared iOS compilation and the full iOS simulator app build are also checked. iOS share-sheet interaction is not covered by the Android device suite.
