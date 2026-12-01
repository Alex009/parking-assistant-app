# System localization

The app supports **12 languages**: English (`en`, the default), Russian (`ru`), Spanish (`es`), French (`fr`), German (`de`), Portuguese (`pt`), Simplified Chinese (`zh`), Japanese (`ja`), Korean (`ko`), Hindi (`hi`), Arabic (`ar`) and Indonesian (`id`). The ten additions cover widely used languages across major mobile markets; this is not a claim that they are the ten largest languages by speaker count.

The interface follows the primary system/app language configuration. Unsupported primary language tags fall back to the complete English catalog, even if a supported secondary language is listed. Regional variants use their language catalog, including `es-MX`, `pt-BR` and `zh-Hans-CN`. Android's legacy Indonesian `in` tag is normalized to `id`. There is no language picker, persisted app override or runtime EN/RU dictionary. Existing `language` preferences from earlier builds are ignored for localization; user parking names remain literal and unchanged.

## Resource architecture

Android's native `res/values/strings.xml` is the canonical English catalog, with translated `values-xx/strings.xml` directories. Indonesian uses Android's legacy `values-in` qualifier for API 23 compatibility. `Resources.getString` and `Resources.getQuantityString` provide native fallback, positional arguments and CLDR plural selection. `rememberSystemCopy` observes Compose's `LocalConfiguration` and captures a matching resource context. Formatters are cached per locale/precision; no file reading or blocking coroutine is introduced into composition.

`scripts/generate_localizations.py` generates typed common `TextKey` / `QuantityKey` accessors, checked Android resource-ID mappings and matching iOS `Localizable.strings` / `Localizable.stringsdict` files. It validates complete keys, argument parity and plural categories. Edit the Android XML source and regenerate; do not edit the generated files separately.

On iOS, the native Swift localizer reads the primary language from `Locale.preferredLanguages`, then uses `Bundle` and Foundation positional formatting, native plural dictionaries and `NumberFormatter`. Xcode localized variant groups bundle all `.lproj` directories. `CFBundleLocalizations` advertises the supported languages and the development language is English. The shared UI receives an immutable native resource accessor; business models store typed text identifiers, not already translated strings or references to a platform Context. This also supports non-composable scene drawing and result-image exports.

This app uses platform-native resources behind a small `expect`/`actual` Compose adapter. Compose Multiplatform's common resource library is another official option; the native adapter keeps synchronous model/image-export text resolution and delegates localization to the operating systems without maintaining a separate translation-selection engine.

Android advertises the languages through `localeConfig`. All language resources are retained together in the AAB, so changing the system language works offline without downloading another language split. The simulator/editor remain offline features; Firebase behavior is unchanged.

## Text, numbers and direction

Templates use numbered `%1$s` arguments so translators can reorder values. The iOS generator converts these to `%1$@`. Native plural dictionaries receive the numeric selector separately from the already localized display arguments. Statistic labels use plural forms beside their separately displayed number; the narrow `ImpliedQuantity` lint annotation on those label-only resources documents this intentional layout.

Plural categories include Russian `one/few/many/other` and Arabic `zero/one/two/few/many/other`. The app uses quantity resources for contact explanations, successful parks/attempts, lessons, stars, route stops and handwheel turns. Decimal separators, digits and numeric signs come from the system locale. Date keys and the share-link wire format remain locale-independent; visible day numbers are localized.

Arabic uses Compose RTL layout direction, including mirrored navigation actions. Ratios use LTR isolation and strong LTR separator marks to retain mathematical order with Arabic digits. The actual parking map, steering physics and city coordinates remain in world space; city stop hit targets use absolute alignment/offsets so RTL cannot detach a button from its drawn position. Result cards align RTL text independently of their scene geometry.

Long labels have separately translated compact alternatives. The navigation bar tries full names, a shorter middle label, then compact captions for all tabs, retaining full accessibility descriptions. Navigation and city-stop heights account for measured system-font metrics, including taller Arabic fallback fonts at 200% text. User-generated names, URLs, brand names and physical R/D gear letters are never translated.

Maneuvers store typed instructions. Mirrored lessons select an explicit matching resource through `localization/mirrored-instructions.json`, rather than replacing translated words such as “left” or “right” at runtime. Planner instructions retain direction and signed wheel angle as data until rendered. Existing saved layouts and shared links need no migration.

## Checks

```sh
python3 scripts/generate_localizations.py
python3 scripts/generate_localizations.py --check
./scripts/build.sh :composeApp:assembleDebug :composeApp:assembleDebugAndroidTest \
  :composeApp:testDebugUnitTest :composeApp:lintDebug :composeApp:compileKotlinIosSimulatorArm64
# Install both APKs on the dedicated emulator-5554, then:
python3 scripts/check_localizations.py
```

`LocalizationDeviceTest` exercises every native string and plural for all twelve languages, positional arguments, regional tags, unknown-language fallback, decimal separators, literal names, share captions, removal of the old selector and live system locale changes. Android 13+ uses `LocaleManager` for the live-change test; older configurations dispatch the same native resource/view configuration change. The debug-only Activity language argument exists solely to exercise platform configurations in device tests and is ignored in release builds.

The UI matrix covers the journey, editor, progress, driving, completion and settings in all languages, plus representative hint dialogs, 200% fonts, landscape and unknown-language fallback. Its evidence is in [localization-checks.json](localization-checks.json); screenshots are kept in ignored `store/raw/localization/`. `--retry-failed` reruns failed cases while retaining the other evidence. Targeted reruns are available for navigation, individual languages and font-metric changes. Each case records its APK hash.

On iOS, the debug-only `--check-localization` launch argument verifies every bundled string/plural through actual Foundation APIs, including Arabic dual forms, Russian many forms, decimal formatting and unknown-language fallback. It writes `tmp/localization-check.txt` in the simulator's app data container. Launching with `-AppleLanguages '(ar)' -AppleLocale ar_EG` exercises the system Arabic configuration; it adds no product language selector. This diagnostic is excluded from release builds.

Common tests cover fallback-tag normalization, mirrored instructions and unchanged physics/saved data. Native text assertions that previously used an EN/RU Kotlin selector now run against actual device resources.

## References used

- [JetBrains: localizing strings](https://kotlinlang.org/docs/multiplatform/compose-localize-strings.html): resource extraction, placeholders and language variants.
- [JetBrains: regional formats](https://kotlinlang.org/docs/multiplatform/compose-regional-format.html): native number/date conventions.
- [JetBrains: RTL](https://kotlinlang.org/docs/multiplatform/compose-rtl.html): directional layout and testing.
- [Android: resources in Compose](https://developer.android.com/develop/ui/compose/resources): typed string and plural resources.
- [Android: localization](https://developer.android.com/guide/topics/resources/localization): complete defaults and native fallback.
- [Apple: preferred bundle localizations](https://developer.apple.com/documentation/foundation/bundle/preferredlocalizations): OS-selected available localizations.
