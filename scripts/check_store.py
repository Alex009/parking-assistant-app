#!/usr/bin/env python3
"""Check store limits, opaque PNGs, four-panel order and native aspect ratios."""
import argparse
import hashlib
import json
import struct
import sys
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--google-play-only', action='store_true')
parser.add_argument('--report', type=Path, help='Write a check report outside the tracked release report')
args = parser.parse_args()
checks, errors = [], []

def check(ok, label):
    (checks if ok else errors).append(label)

def image(path, size):
    data = path.read_bytes()
    check(data[:8] == b'\x89PNG\r\n\x1a\n', str(path.relative_to(ROOT))+': PNG')
    w, h, depth, color = struct.unpack_from('>IIBB', data, 16)
    check((w, h) == tuple(size), f'{path.relative_to(ROOT)}: {w}×{h}')
    check(depth == 8 and color == 2, f'{path.relative_to(ROOT)}: 24-bit RGB without alpha')
    check(len(data) <= 8_000_000, f'{path.relative_to(ROOT)}: under 8 MB')

def text(path, limit, byte_limit=False):
    value = path.read_text().strip()
    length = len(value.encode('utf-8')) if byte_limit else len(value)
    check(0 < length <= limit, f'{path.relative_to(ROOT)}: {length}/{limit} '+('UTF-8 bytes' if byte_limit else 'characters'))

for locale in ['ru-RU', 'en-US']:
    gp = ROOT/'store/listings'/locale
    for name, limit in [('title', 30), ('short-description', 80), ('full-description', 4000), ('release-notes', 500)]:
        text(gp/(name+'.txt'), limit)
    image(gp/'images/featureGraphic.png', (1024, 500))
    image(gp/'images/icon.png', (512, 512))
    apple = ROOT/'store/app-store'/locale
    for name, limit in [('name', 30), ('subtitle', 30), ('description', 4000), ('promotional-text', 170), ('release-notes', 4000)]:
        text(apple/(name+'.txt'), limit)
    text(apple/'keywords.txt', 100, byte_limit=True)
image(ROOT/'store/app-store/icon-1024.png', (1024, 1024))
manifest = json.loads((ROOT/'store/asset-manifest.json').read_text())
if args.google_play_only:
    manifest = [entry for entry in manifest if entry['store'] == 'google-play']
check(len(manifest) == (8 if args.google_play_only else 32), 'Complete panel count for selected stores')
names = ['01-trajectories', '02-steps', '03-rewind', '04-your-spot']
for locale in ['ru-RU', 'en-US']:
    for family in (['phoneScreenshots'] if args.google_play_only else ['phoneScreenshots', 'iphone-6.9', 'iphone-6.3', 'ipad-13']):
        entries = [e for e in manifest if e['locale'] == locale and e['family'] == family]
        check([Path(e['asset']).stem for e in entries] == names, locale+'/'+family+': four panels in benefit order')
        directory = ROOT/entries[0]['asset'] if entries else ROOT/'missing'
        check(sorted(x.stem for x in directory.parent.glob('*.png')) == names, locale+'/'+family+': only four upload images')
for entry in manifest:
    path, source = ROOT/entry['asset'], ROOT/entry['source']
    image(path, entry['size'])
    check(hashlib.sha256(source.read_bytes()).hexdigest() == entry['sourceSha256'], entry['asset']+': original capture SHA-256')
    rw, rh = entry['sourceSize']; sw, sh = entry['screenSize']
    expected_source = {'android': (1080, 2400), 'iphone': (1320, 2868), 'ipad': (2064, 2752)}[entry['platform']]
    check((rw, rh) == expected_source, entry['asset']+': correct native device capture dimensions')
    check(abs(sw/rw - sh/rh) < 2/min(rw, rh), entry['asset']+': native interface proportions preserved')
    x, y = entry['screenPlacement']; w, h = entry['size']
    check(x >= 0 and y >= 0 and x+sw <= w and y+sh <= h, entry['asset']+': entire capture inside canvas')
    check(entry['taglineRegionFraction'] <= .20, entry['asset']+': tagline region at most 20%')
    check(entry['mode'] in ['normal practice', 'layout editor'], entry['asset']+': training/editor mode')
    if entry['store'] == 'google-play':
        check((w, h) == (1080, 1920) and w*16 == h*9, entry['asset']+': recommended Play 9:16 format')
        check((rw, rh) == (1080, 2400), entry['asset']+': modern 20:9 Android capture')
report = {'release': '0.4.0 (7)', 'checkedOn': '2026-12-02', 'passed': checks, 'failed': errors}
destination = args.report or ROOT/'store'/('validation-google-play.json' if args.google_play_only else 'validation.json')
destination.write_text(json.dumps(report, ensure_ascii=False, indent=2)+'\n')
print(f'{len(checks)} store checks passed; {len(errors)} failed')
for error in errors: print('FAIL:', error)
sys.exit(bool(errors))
