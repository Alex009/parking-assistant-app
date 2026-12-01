#!/usr/bin/env python3
"""Validate and package current upload assets; exclude old videos and app binaries."""
import hashlib
import subprocess
import zipfile
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
subprocess.run(['python3', str(ROOT/'scripts/check_store.py')], check=True)
files = [ROOT/'store'/name for name in ['README.md', 'submission-notes.md', 'support.html', 'privacy-policy.html', 'asset-manifest.json', 'validation.json', 'validation-google-play.json', 'preview.jpg', 'preview-ru-RU.jpg', 'preview-en-US.jpg', 'promotion-copy.txt']]
for locale in ['ru-RU', 'en-US']:
    folder = ROOT/'store/listings'/locale
    files += list(folder.glob('*.txt')) + list((folder/'images').rglob('*.png'))
files += [p for p in (ROOT/'store/app-store').rglob('*') if p.is_file()]
files += [p for p in (ROOT/'store/sources/0.4.0').rglob('*') if p.is_file()]
target = ROOT/'release/parking-coach-0.4.0-store-assets.zip'
target.parent.mkdir(parents=True, exist_ok=True)
with zipfile.ZipFile(target, 'w', compression=zipfile.ZIP_DEFLATED) as archive:
    for path in sorted(set(files)):
        archive.write(path, path.relative_to(ROOT))
with zipfile.ZipFile(target) as archive:
    assert archive.testzip() is None
print(f'{target}\n{len(set(files))} files; {target.stat().st_size:,} bytes\nSHA-256: {hashlib.sha256(target.read_bytes()).hexdigest()}')
