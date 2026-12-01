#!/usr/bin/env python3
"""Run release UI Macrobenchmarks on an explicit device, retain traces, optionally gate regressions."""
import argparse
import hashlib
import json
import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'dev.icerock.parking.assistant.benchmark'
RUNNER = 'dev.icerock.parking.benchmark'
# Increment when gestures, fixtures, timing windows or compilation mode change.
PROTOCOL = 1
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--serial', required=True)
parser.add_argument('--label', required=True)
parser.add_argument('--adb', default='adb')
parser.add_argument('--iterations', type=int, default=5)
parser.add_argument('--apk', type=Path, default=ROOT / 'composeApp/build/outputs/apk/benchmark/composeApp-benchmark.apk')
parser.add_argument('--report', type=Path, required=True)
parser.add_argument('--baseline', type=Path)
parser.add_argument('--collect-only', action='store_true')
parser.add_argument('--log', type=Path, help='Existing instrumentation log for --collect-only')
args = parser.parse_args()
assert re.fullmatch(r'[a-zA-Z0-9_-]+', args.label), 'Use a simple artifact label'
assert args.iterations >= 3, 'Use at least three measured iterations'
adb = [args.adb, '-s', args.serial]
output = ROOT / 'store/raw/performance' / args.label
output.mkdir(parents=True, exist_ok=True)
remote = f'/sdcard/Android/media/{RUNNER}/{args.label}'
apk_hash = hashlib.sha256(args.apk.read_bytes()).hexdigest()
runner_hash = hashlib.sha256((ROOT / 'benchmark/build/outputs/apk/benchmark/benchmark-benchmark.apk').read_bytes()).hexdigest()

def command(*parts):
    return subprocess.check_output(adb + list(parts)).decode().strip()

assert command('shell', 'getprop', 'ro.kernel.qemu') != '1', 'Use physical hardware for performance evidence'
screen = {name: command('shell', 'wm', name) for name in ['size', 'density']}
screen['fontScale'] = command('shell', 'settings', 'get', 'system', 'font_scale')
battery_before = None if args.collect_only else command('shell', 'dumpsys', 'battery')
if not args.collect_only:
    subprocess.run(adb + ['install', '-r', '-g', str(args.apk)], check=True)
    subprocess.run(adb + ['install', '-r', '-g', str(ROOT / 'benchmark/build/outputs/apk/benchmark/benchmark-benchmark.apk')], check=True)
    # Keep cold-start data identical across runs, regardless of earlier test order.
    # This fixture Activity exists only in the isolated benchmark application.
    command('shell', 'am', 'start', '-W', '-n', f'{PACKAGE}/ru.alex009.apps.parking.assistant.BenchmarkActivity', '--es', 'scenario', 'atlas')
    command('shell', 'am', 'force-stop', PACKAGE)
    command('shell', 'mkdir', '-p', remote)
    with (output / 'instrumentation.txt').open('w') as log:
        subprocess.run(adb + ['shell', 'am', 'instrument', '-w', '-r', '-e', 'class',
            'dev.icerock.parking.benchmark.ParkingBenchmarks', '-e', 'iterations', str(args.iterations),
            '-e', 'additionalTestOutputDir', remote, f'{RUNNER}/androidx.test.runner.AndroidJUnitRunner'],
            stdout=log, stderr=subprocess.STDOUT, check=True)
elif args.log:
    (output / 'instrumentation.txt').write_bytes(args.log.read_bytes())
log = (output / 'instrumentation.txt').read_text()
assert re.search(r'OK \(6 tests\)', log), 'Benchmark UI assertions failed; inspect instrumentation.txt'
subprocess.run(adb + ['pull', remote + '/.', str(output)], check=True)
raw = json.loads((output / f'{RUNNER}-benchmarkData.json').read_text())
summary = {}
for case in raw['benchmarks']:
    metrics = {}
    for key, value in case['metrics'].items():
        metrics[key] = {k: v for k, v in value.items() if k != 'runs'}
        metrics[key]['validSamples'] = len(value['runs'])
    for key, value in case['sampledMetrics'].items():
        metrics[key] = {k: v for k, v in value.items() if k != 'runs'}
        metrics[key]['validSamples'] = sum(len(run) for run in value['runs'])
    summary[case['name']] = {'iterations': case['repeatIterations'], 'metrics': metrics,
        'thermalThrottleSleepSeconds': case['thermalThrottleSleepSeconds']}
report = {'protocol': PROTOCOL, 'context': raw['context'], 'screen': screen, 'apkSha256': apk_hash,
    'runnerApkSha256': runner_hash,
    'uiTestsPassed': 6, 'summary': summary,
    'rawArtifacts': str(output.relative_to(ROOT)), 'batteryBefore': battery_before,
    'batteryAfter': command('shell', 'dumpsys', 'battery')}
regressions = []
if args.baseline:
    baseline = json.loads(args.baseline.read_text())
    assert baseline['protocol'] == report['protocol'], 'Benchmark workload changed; create a new baseline'
    assert baseline['context']['compilationMode'] == report['context']['compilationMode'], 'Compilation mode changed'
    assert baseline['context']['build']['fingerprint'] == report['context']['build']['fingerprint'], 'Device/OS changed'
    assert baseline['screen'] == report['screen'], 'Screen configuration changed'
    comparison = {}
    for name, case in summary.items():
        key, percentile, allowance = ('timeToInitialDisplayMs', 'median', 150) if name == 'coldStartup' else ('frameDurationCpuMs', 'P95', 2)
        before = baseline['summary'][name]['metrics'][key]
        after = case['metrics'][key]
        enough_samples = min(before['validSamples'], after['validSamples']) >= (3 if name == 'coldStartup' else 30)
        # A device-specific guard, with headroom for scheduling noise. Never compare different hardware.
        limit = before[percentile] * 1.25 + allowance
        passed = after[percentile] <= limit if enough_samples else None
        comparison[name] = {'metric': key, 'percentile': percentile, 'before': before[percentile],
            'after': after[percentile], 'changePercent': (after[percentile] / before[percentile] - 1) * 100,
            'regressionLimit': limit, 'passed': passed, 'enoughSamplesForGate': enough_samples}
        if passed is False: regressions.append(name)
    report['comparison'] = comparison
args.report.parent.mkdir(parents=True, exist_ok=True)
args.report.write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')
print(json.dumps(report.get('comparison', summary), indent=2))
assert not regressions, f'Performance regressions: {regressions}'
