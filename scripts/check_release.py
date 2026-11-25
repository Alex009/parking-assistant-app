#!/usr/bin/env python3
"""Validate store text limits, image dimensions and native ELF page alignment."""
import json, struct, subprocess, sys, zipfile
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
errors = []; checks = []
def check(ok, label):
    (checks if ok else errors).append(label)
for locale in ('en-US', 'ru-RU'):
    for name, limit in [('title', 30), ('short-description', 80), ('full-description', 4000), ('release-notes', 500)]:
        p = ROOT / 'store/listings' / locale / (name + '.txt')
        text = p.read_text().strip()
        check(0 < len(text) <= limit, f'{locale}/{name}: {len(text)}/{limit} characters')
    images = ROOT / 'store/listings' / locale / 'images'
    shots = list((images / 'phoneScreenshots').glob('*.png'))
    check(len(shots) >= 4, f'{locale}: at least 4 phone screenshots')
    for p in shots + list(images.glob('*.png')):
        w, h = map(int, subprocess.check_output(['magick', 'identify', '-format', '%w %h', str(p)]).decode().split())
        if p.name == 'featureGraphic.png': ok = (w, h) == (1024, 500)
        elif p.name == 'icon.png': ok = (w, h) == (512, 512)
        else: ok = min(w, h) >= 320 and max(w, h) <= 3840 and max(w, h) <= 2 * min(w, h)
        check(ok, f'{p.relative_to(ROOT)}: {w}×{h}')
    video = ROOT / 'store/listings' / locale / 'promo-1280x720.mp4'
    if video.exists():
        info = json.loads(subprocess.check_output(['ffprobe','-v','error','-show_streams','-show_format','-of','json',str(video)]))
        streams = info['streams']; v = next(s for s in streams if s['codec_type'] == 'video')
        check((v['width'], v['height'], v['codec_name']) == (1280,720,'h264'), f'{locale}: H.264 promo 1280×720')
        check(float(info['format']['duration']) >= 10, f'{locale}: promo duration at least 10 seconds')
        check(not any(s['codec_type'] == 'audio' for s in streams), f'{locale}: promo has no unlicensed audio')
apk = ROOT / 'composeApp/build/outputs/apk/debug/composeApp-debug.apk'
if apk.exists():
    with zipfile.ZipFile(apk) as z:
        for name in z.namelist():
            if not name.endswith('.so') or not any(x in name for x in ('arm64-v8a', 'x86_64')): continue
            data = z.read(name)
            check(data[:4] == b'\x7fELF' and data[4] == 2, f'{name}: ELF64')
            offset, = struct.unpack_from('<Q', data, 32)
            size, count = struct.unpack_from('<HH', data, 54)
            for i in range(count):
                header = offset + i * size
                p_type, = struct.unpack_from('<I', data, header)
                if p_type == 1:
                    alignment, = struct.unpack_from('<Q', data, header + 48)
                    check(alignment >= 16384, f'{name}: load segment alignment {alignment}')
report = {'passed': checks, 'failed': errors}
output = ROOT / 'docs/asset-validation.json'; output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')
print(f'{len(checks)} checks passed; {len(errors)} failed')
for error in errors: print('FAIL:', error)
sys.exit(bool(errors))
