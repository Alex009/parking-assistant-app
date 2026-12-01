#!/usr/bin/env python3
"""Export named native store captures from a completed XCTest result bundle."""
import argparse
import json
import re
import shutil
import subprocess
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
p = argparse.ArgumentParser(description=__doc__)
p.add_argument('result', type=Path)
p.add_argument('platform', choices=['iphone', 'ipad'])
p.add_argument('--allow-partial', action='store_true', help='Recover completed captures from an interrupted run')
a = p.parse_args()
export = ROOT/'.local'/('store-export-'+a.platform+'-'+a.result.stem)
subprocess.run(['xcrun', 'xcresulttool', 'export', 'attachments', '--path', str(a.result), '--output-path', str(export)], check=True, stdout=subprocess.DEVNULL)
count = 0
seen = set()
for test in json.loads((export/'manifest.json').read_text()):
    for item in test['attachments']:
        match = re.match(r'^store-(en|ru)-(0[1-4]-(?:trajectories|steps|rewind|your-spot))_', item['suggestedHumanReadableName'])
        if not match or not item['exportedFileName'].endswith('.png'):
            continue
        language, name = match.groups()
        locale = {'en': 'en-US', 'ru': 'ru-RU'}[language]
        key = (locale, name)
        if key in seen:
            raise ValueError('Ambiguous duplicate capture: '+str(key))
        seen.add(key)
        out = ROOT/'store/sources/0.4.0'/a.platform/locale/(name+'.png')
        out.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(export/item['exportedFileName'], out)
        count += 1
if count != 8 and not a.allow_partial:
    raise SystemExit(f'Expected eight named captures, exported {count}. Complete the capture test for both locales.')
print(f'Imported {count} genuine {a.platform} captures.')
