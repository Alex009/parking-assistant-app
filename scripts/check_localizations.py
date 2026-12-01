#!/usr/bin/env python3
"""Check native localization plus UI fit, including RTL, 200% fonts and fallback."""
import argparse
import hashlib
import json
import subprocess
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
ADB = ['adb', '-s', 'emulator-5554']
PACKAGE = 'dev.icerock.parking.assistant'
LANGUAGES = ['en', 'ru', 'es', 'fr', 'de', 'pt', 'zh', 'ja', 'ko', 'hi', 'ar', 'id']
parser = argparse.ArgumentParser()
parser.add_argument('--native-log', type=Path)
parser.add_argument('--retry-failed', action='store_true')
parser.add_argument('--recheck-navigation', action='store_true')
parser.add_argument('--recheck-language', nargs='+', choices=LANGUAGES + ['tr'])
parser.add_argument('--recheck-font-metrics', action='store_true')
args = parser.parse_args()
output = ROOT / 'store/raw/localization'; output.mkdir(parents=True, exist_ok=True)
report_path = ROOT / 'docs/localization-checks.json'
apk_hash = hashlib.sha256((ROOT / 'composeApp/build/outputs/apk/debug/composeApp-debug.apk').read_bytes()).hexdigest()

def adb(*arguments): return subprocess.check_output(ADB + list(arguments))
def instrument(test_class, *arguments):
    return adb('shell', 'am', 'instrument', '-w', '-r', '-e', 'class',
               'ru.alex009.apps.parking.assistant.' + test_class, *arguments,
               PACKAGE + '.test/androidx.test.runner.AndroidJUnitRunner').decode()
def save(report): report_path.write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')

adb('shell', 'setprop', 'debug.firebase.analytics.app', PACKAGE)
if args.retry_failed or args.recheck_navigation or args.recheck_language or args.recheck_font_metrics:
    report = json.loads(report_path.read_text())
    cases = [case for case in report['layouts'] if not case['passed']
             or (args.recheck_navigation and case['page'] in ['learn', 'custom', 'progress', 'settings'])
             or (args.recheck_font_metrics and (case['language'] == 'ar' or case['configuration'] == 'large-font'))
             or (args.recheck_language and case['language'] in args.recheck_language)]
else:
    native = args.native_log.read_text() if args.native_log else instrument('LocalizationDeviceTest')
    (output / 'native-android.txt').write_text(native)
    assert 'OK (1 test)' in native, native
    (output / 'native-resources.txt').write_bytes(adb('exec-out', 'run-as', PACKAGE, 'cat', 'cache/localization-native.txt'))
    print('PASS native Android resources: 12 locales, plurals, numbers, fallback, live system change', flush=True)
    cases = []
    def add(configuration, language, pages):
        for page in pages:
            cases.append({'configuration': configuration, 'language': language, 'page': page, 'passed': False})
    for language in LANGUAGES:
        add('phone', language, ['learn', 'custom', 'progress', 'driving', 'completion', 'settings'])
    for language in ['ar', 'de', 'ja', 'hi']: add('phone', language, ['hints'])
    for language in ['ar', 'de', 'fr', 'hi']: add('large-font', language, ['learn', 'driving', 'completion', 'settings'])
    for language in ['ar', 'de', 'zh']: add('landscape', language, ['driving', 'completion'])
    add('phone', 'tr', ['learn'])
    report = {'languages': LANGUAGES, 'defaultLanguage': 'en', 'nativeAndroidPassed': True,
              'systemLocaleChangePassed': True, 'legacyLanguagePreferenceIgnored': True,
              'manualLanguageSelectorAbsent': True, 'layouts': cases}
    save(report)
try:
    for case in cases:
        configuration = case['configuration']; language = case['language']; page = case['page']
        width, height, font = {'phone': (960, 1704, 1), 'large-font': (960, 1704, 2), 'landscape': (1920, 1080, 1.3)}[configuration]
        adb('shell', 'wm', 'size', f'{width}x{height}'); adb('shell', 'wm', 'density', '480')
        adb('shell', 'settings', 'put', 'system', 'font_scale', str(font))
        name = f'{configuration}-{language}-{page}'
        result = instrument('TextFitDeviceTest', '-e', 'language', language, '-e', 'page', page, '-e', 'capture', 'true')
        (output / f'{name}.txt').write_text(result)
        screenshot = output / f'{name}.png'
        screenshot.write_bytes(adb('exec-out', 'run-as', PACKAGE, 'cat', 'cache/text-fit.png'))
        case.update(passed='OK (1 test)' in result, fontScale=font, apkSha256=apk_hash, screenshot=str(screenshot.relative_to(ROOT)))
        print(('PASS ' if case['passed'] else 'FAIL ') + name, flush=True)
        if not case['passed']: print(result, flush=True)
        save(report)
finally:
    adb('shell', 'wm', 'size', '1080x1920'); adb('shell', 'wm', 'density', '420')
    adb('shell', 'settings', 'put', 'system', 'font_scale', '1.0')
raise SystemExit(0 if all(case['passed'] for case in report['layouts']) else 1)
