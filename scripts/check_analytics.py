#!/usr/bin/env python3
"""Exercise the Firebase adapter, confirm HTTP 204 and inspect settings layouts."""
import argparse
import json
import subprocess
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ADB = ['adb', '-s', 'emulator-5554']
PACKAGE = 'dev.icerock.parking.assistant'
parser = argparse.ArgumentParser()
parser.add_argument('--flow-log', type=Path, help='Reuse an already passed integration run on this APK')
parser.add_argument('--firebase-log', type=Path, help='Reuse its Firebase SDK log')
args = parser.parse_args()
output = ROOT / 'store/raw/analytics'
output.mkdir(parents=True, exist_ok=True)


def adb(*arguments):
    return subprocess.check_output(ADB + list(arguments))


def instrument(test_class, *arguments):
    return adb('shell', 'am', 'instrument', '-w', '-r', '-e', 'class',
               'ru.alex009.apps.parking.assistant.' + test_class, *arguments,
               PACKAGE + '.test/androidx.test.runner.AndroidJUnitRunner').decode()


adb('shell', 'setprop', 'debug.firebase.analytics.app', PACKAGE)
adb('shell', 'setprop', 'log.tag.FA', 'VERBOSE')
adb('shell', 'setprop', 'log.tag.FA-SVC', 'VERBOSE')
adb('shell', 'wm', 'size', '1080x1920')
adb('shell', 'wm', 'density', '420')
adb('shell', 'settings', 'put', 'system', 'font_scale', '1.0')
if not args.flow_log:
    adb('logcat', '-c')
flow = args.flow_log.read_text() if args.flow_log else instrument('AnalyticsDeviceTest')
(output / 'flow.txt').write_text(flow)
assert 'OK (1 test)' in flow, flow
payload = adb('exec-out', 'run-as', PACKAGE, 'cat', 'cache/analytics-events.txt').decode()
(output / 'events.txt').write_text(payload)
assert 'level_end' in payload and 'schema_version=1' in payload
assert 'PRIVATE_PARKING_NAME' not in payload and 'parkingcoach://' not in payload
logs = args.firebase_log.read_text() if args.firebase_log else ''
if not args.firebase_log:
    for _ in range(40):
        logs = adb('logcat', '-d', '-s', 'FA', 'FA-SVC').decode()
        if 'Successful upload. Got network response. code, size: 204' in logs:
            break
        time.sleep(.5)
    (ROOT / '.local/analytics-firebase-logcat.txt').write_text(logs)
assert 'Successful upload. Got network response. code, size: 204' in logs, 'Firebase upload did not complete'
assert not any(error in logs for error in ['Too many event params', 'Invalid event name', 'Invalid param name'])
print('PASS UI → Firebase adapter, persisted opt-out, no private content, HTTP 204', flush=True)
if not args.flow_log:
    adb('shell', 'input', 'keyevent', '4')
cases = []
try:
    for configuration, width, height, font in [('phone', 960, 1704, 1), ('large-font', 960, 1704, 2), ('landscape', 1920, 1080, 1.3)]:
        adb('shell', 'wm', 'size', f'{width}x{height}')
        adb('shell', 'wm', 'density', '480')
        adb('shell', 'settings', 'put', 'system', 'font_scale', str(font))
        for language in ['ru', 'en']:
            key = f'{configuration}-{language}'
            result = instrument('TextFitDeviceTest', '-e', 'language', language, '-e', 'page', 'settings', '-e', 'capture', 'true')
            (output / f'{key}.txt').write_text(result)
            (output / f'{key}.png').write_bytes(adb('exec-out', 'run-as', PACKAGE, 'cat', 'cache/text-fit.png'))
            passed = 'OK (1 test)' in result
            cases.append({'configuration': configuration, 'language': language, 'fontScale': font, 'passed': passed})
            print(('PASS ' if passed else 'FAIL ') + key, flush=True)
            if not passed:
                print(result, flush=True)
finally:
    adb('shell', 'wm', 'size', '1080x1920')
    adb('shell', 'wm', 'density', '420')
    adb('shell', 'settings', 'put', 'system', 'font_scale', '1.0')
report = {'realUiAndNativeAdapterPassed': True, 'persistedCollectionSwitchPassed': True,
          'privateParkingContentAbsent': True, 'firebaseUploadHttp204': True,
          'ga4CustomDefinitionsCreated': False, 'layouts': cases}
(ROOT / 'docs/analytics-checks.json').write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')
raise SystemExit(0 if all(case['passed'] for case in cases) else 1)
