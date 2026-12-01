# Sharing parking layouts

Saved parkings have a Share action. The app creates a self-contained `parkingcoach://p/<payload>` URI, opens the native share sheet, or copies the link. No domain, server, account, upload, or network request is involved. Both participants need a version of Parking Coach that supports these links. Saved parkings also expose Add from link for messengers that do not make custom URI schemes clickable.

Opening a link displays its name and a preview. Nothing is imported until Add is pressed. A new local ID is assigned; existing layouts and the working draft are preserved. Reopening an identical name/layout finds the existing entry instead of making another copy. Invalid or unsupported links remain in the dialog with an explanation and a disabled Add button.

## Wire format v1

`ParkingLinks.kt` implements a lossless, MSB-first bit stream. Float values retain their IEEE-754 bits, including signed zero; there is no coordinate or angle rounding. Defaults in this protocol are literal constants and must not follow future changes to training templates. A golden link fixture protects compatibility.

1. Version: 3 bits (`001`).
2. Name alphabet: 2 bits. `00` is strict UTF-8 bytes; `01` packs ASCII at 7 bits per character; `10` packs ASCII plus U+0400–U+047F Cyrillic at 8 bits per character. `11` is reserved. Length is unsigned LEB128, measured in bytes for UTF-8 or characters otherwise. Names contain 1–80 UTF-16 code units and no leading/trailing whitespace.
3. Six vehicle numbers, predicted from width 1.8, length 4.4, wheelbase 2.6, rear overhang 0.8, road-wheel angle 35 and handwheel angle 540.
4. Initial pose (x, y, heading), predicted from zero; target pose predicted from the initial pose; target width/length predicted from 2.6/5.5.
5. Obstacle count: 5 bits, limited to 20.
6. Each obstacle has a 2-bit shape code: standard car (1.8 × 4.4), post (0.45 × 0.45), wall (0.25 × 5), or custom. X, Y and angle are predicted from the previous obstacle. The first predictor is x/y from the initial pose, angle 0, width 1.8 and height 4.4. A custom obstacle additionally stores a 1-bit car flag and width/height predicted from the previous obstacle. Shape codes omit dimensions and flags implied by standard shapes.

Each predicted number chooses the shortest applicable representation:

| Prefix | Encoding |
| --- | --- |
| `0` | Bit-identical to predictor; no further data. |
| `10` | Exact decimal: 2-bit scale (1/10/100/1000), 1-bit absolute/relative flag, ZigZag signed integer as unsigned LEB128. Used only when reconstruction produces identical Float bits. |
| `110` | XOR against predictor: 5-bit leading-zero count, 5-bit significant-width-minus-one, then only significant bits. Trailing zero bits are implied. |
| `111` | Original 32 Float bits. |

LEB128 groups are embedded directly in the bit stream without byte-aligning fields. The final byte has at most seven zero padding bits. CRC-16/CCITT-FALSE (polynomial 0x1021, initial value 0xFFFF) is appended in network byte order. CRC detects accidental damage; it is not sender authentication. The bytes use RFC 4648 Base64url with `=` padding removed. Decoding requires a canonical token, checksum, complete payload, zero-only end padding and valid bounded layout values. Input is limited to 2048 characters; names and obstacle counts are bounded before allocation. There is no general-purpose decompressor.

Only the name and geometry are transmitted. Local database IDs, generated routes, progress and stars are excluded. The saved-library format remains independent of this wire protocol.

The fixture “Гараж друга 🚘” with the forward-bay layout uses **58 bytes including checksum**, compared with 174 UTF-8 bytes for the prior textual name/layout representation. Its complete deep link is **95 characters**. Actual length varies with names and geometry; arbitrary Float bits are retained even when they require the raw representation.

## Platform routing

Android registers a browsable VIEW filter for scheme `parkingcoach`, host `p`. `singleTask` and `onNewIntent` handle a link while the app is running. An intent extra marks consumption without changing the original URI. iOS registers the same scheme in `CFBundleURLTypes`, and SwiftUI `onOpenURL` forwards incoming URLs to the shared inbox. Native sharing uses ACTION_SEND / UIActivityViewController.

Platform references: [Android deep links](https://developer.android.com/training/app-links), [Apple custom URL schemes](https://developer.apple.com/documentation/xcode/defining-a-custom-url-scheme-for-your-app), [SwiftUI onOpenURL](https://developer.apple.com/documentation/swiftui/view/onopenurl(perform:)).

## Verification

Build and install the debug/instrumentation APKs, then run `python3 scripts/check_parking_links.py` on the dedicated emulator. This covers implicit cold and warm links, preview/cancel/add, local data preservation, duplicates, malformed input, clipboard copy/paste and the native share sheet, plus 18 Russian/English dialog layouts at standard/200% text and landscape settings. Results are in `docs/parking-links-checks.json`.

Common tests cover 1000 generated layouts, arbitrary Float values and 20 obstacles, Unicode, every single-bit corruption of a fixture, truncation, random input, a stable v1 wire fixture and an independently checksummed future-version fixture. Android and iOS compilation plus a full iOS simulator app build check platform integration.

The full iOS simulator build succeeded and iOS resolved the fixture URI to Parking Coach (system Open confirmation). Interactive iOS import was not exercised because the desktop UI-automation tool failed; the complete interactive flow and clipboard/share sheet were verified on Android.
