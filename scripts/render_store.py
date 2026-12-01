#!/usr/bin/env python3
"""Render four benefit-led store panels from genuine native practice captures."""
import argparse
import hashlib
import json
import os
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TMP = ROOT/'.local/store-render'
TMP.mkdir(parents=True, exist_ok=True)
os.environ.setdefault('XDG_CACHE_HOME', str(TMP/'cache'))
os.environ.setdefault('MAGICK_THREAD_LIMIT', '2')
FONT = Path(os.environ.get('STORE_FONT', '/System/Library/Fonts/Supplemental/Arial.ttf'))
BOLD = Path(os.environ.get('STORE_FONT_BOLD', '/System/Library/Fonts/Supplemental/Arial Bold.ttf'))
NAMES = ['01-trajectories', '02-steps', '03-rewind', '04-your-spot']
COPY = {
    'ru-RU': [
        ('Увидь траектории.', 'Пойми поворот.', 'Куда пойдут углы кузова при движении назад.'),
        ('Когда крутить руль?', 'Подсказки по шагам.', 'Остановки в точках смены руля.'),
        ('Ошибся?', 'Откати и попробуй.', 'Место касания видно. Можно зайти иначе.'),
        ('Твоя парковка.', 'Спокойная репетиция.', 'Собери знакомую ситуацию и попробуй заехать.'),
    ],
    'en-US': [
        ('See the trajectories.', 'Understand the turn.', 'See where the corners go as you reverse.'),
        ('When should you turn?', 'Follow each step.', 'Pause at steering changes. See what comes next.'),
        ('Made a mistake?', 'Rewind. Try again.', 'See the contact point. Try another approach.'),
        ('Your parking spot.', 'Room to rehearse.', 'Build a familiar layout and try the maneuver.'),
    ],
}
# Apple sizes verified against current App Store Connect specifications.
FORMATS = [
    ('google-play', 'android', 'phoneScreenshots', 1080, 1920),
    ('app-store', 'iphone', 'iphone-6.9', 1320, 2868),
    ('app-store', 'iphone', 'iphone-6.3', 1206, 2622),
    ('app-store', 'ipad', 'ipad-13', 2064, 2752),
]


def magick(*args):
    subprocess.run(['magick', *map(str, args)], check=True)


def dimensions(path):
    return tuple(map(int, subprocess.check_output(['magick', 'identify', '-format', '%w %h', str(path)]).split()))


def fit(text, size, width, font=BOLD):
    while size > 16:
        measured = int(subprocess.check_output(['magick', '-font', str(font), '-pointsize', str(size), 'label:'+text, '-format', '%w', 'info:']))
        if measured <= width:
            return size
        size -= 1
    raise ValueError('Copy does not fit: '+text)


def png(path):
    return 'PNG24:'+str(path)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--google-play-only', action='store_true')
    args = parser.parse_args()
    manifest = []
    for store, platform, family, w, h in (FORMATS[:1] if args.google_play_only else FORMATS):
        for locale, items in COPY.items():
            target = ROOT/'store/listings'/locale/'images/phoneScreenshots' if store == 'google-play' else ROOT/'store/app-store'/locale/'screenshots'/family
            target.mkdir(parents=True, exist_ok=True)
            sources = ROOT/'store/sources/0.4.0'/platform/locale
            # Fail before replacing any artwork if a native capture is missing.
            for name in NAMES:
                if not (sources/(name+'.png')).exists():
                    raise FileNotFoundError(sources/(name+'.png'))
            for previous in target.glob('*.png'):
                previous.unlink()
            for index, (name, (line1, line2, sub)) in enumerate(zip(NAMES, items)):
                source = sources/(name+'.png')
                screen = TMP/f'{platform}-{locale}-{family}-{name}.png'
                # Preserve native aspect ratio: never use ImageMagick's ! resize.
                magick(source, '-resize', f'{round(w*.89)}x{round(h*.805)}', screen)
                sw, sh = dimensions(screen)
                x, y = (w-sw)//2, round(h*.18)
                radius = round(w*.025)
                magick(screen, '(', '-size', f'{sw}x{sh}', 'xc:none', '-fill', 'white', '-draw', f'roundrectangle 0,0 {sw-1},{sh-1} {radius},{radius}', ')', '-alpha', 'off', '-compose', 'CopyOpacity', '-composite', screen)
                title_size = min(fit(line1, round(w*.067), w*.87), fit(line2, round(w*.067), w*.87))
                out = target/(name+'.png')
                magick('-size', f'{w}x{h}', 'xc:#172F40',
                    '-font', BOLD, '-pointsize', title_size, '-fill', '#F3F6F8', '-annotate', f'+{round(w*.065)}+{round(h*.065)}', line1,
                    '-fill', '#5CE0BB', '-annotate', f'+{round(w*.065)}+{round(h*.065+w*.075)}', line2,
                    '-font', FONT, '-pointsize', fit(sub, round(w*.027), w*.87, FONT), '-fill', '#BCD0DB', '-annotate', f'+{round(w*.065)}+{round(h*.153)}', sub,
                    '-fill', '#0B202C', '-draw', f'roundrectangle {x-9},{y-9} {x+sw+9},{y+sh+9} {radius+8},{radius+8}',
                    screen, '-geometry', f'+{x}+{y}', '-compose', 'Over', '-composite', '-alpha', 'off', '-strip', png(out))
                manifest.append({'store': store, 'platform': platform, 'family': family, 'locale': locale, 'position': index+1,
                    'asset': str(out.relative_to(ROOT)), 'source': str(source.relative_to(ROOT)),
                    'sourceSha256': hashlib.sha256(source.read_bytes()).hexdigest(),
                    'size': [w, h], 'sourceSize': list(dimensions(source)), 'screenSize': [sw, sh],
                    'screenPlacement': [x, y], 'taglineRegionFraction': .165,
                    'alt': line1+' '+line2+' '+sub,
                    'mode': 'normal practice' if index < 3 else 'layout editor'})
    for locale in COPY:
        images = ROOT/'store/listings'/locale/'images'
        magick(ROOT/'store/graphics/icon-512.png', '-alpha', 'off', '-strip', png(images/'icon.png'))
        # Feature graphic: a genuine crop of the normal-training map, no invented paths.
        source = ROOT/'store/sources/0.4.0/android'/locale/'01-trajectories.png'
        crop = TMP/f'feature-map-{locale}.png'
        magick(source, '-crop', '900x1200+100+260', '+repage', '-resize', '430x410', crop)
        cw, ch = dimensions(crop)
        lines = ('Увидь траектории.', 'Пойми парковку.') if locale == 'ru-RU' else ('See the trajectories.', 'Understand parking.')
        magick('-size', '1024x500', 'xc:#172F40', '-font', BOLD, '-fill', '#F3F6F8', '-pointsize', '20', '-annotate', '+48+76', 'PARKING COACH',
            '-pointsize', min(fit(t, 43, 560) for t in lines), '-annotate', '+48+220', lines[0], '-fill', '#5CE0BB', '-annotate', '+48+280', lines[1],
            crop, '-geometry', f'+{1000-cw}+{(500-ch)//2}', '-compose', 'Over', '-composite', '-alpha', 'off', '-strip', png(images/'featureGraphic.png'))
    icon = ROOT/'store/app-store/icon-1024.png'
    icon.parent.mkdir(parents=True, exist_ok=True)
    magick(ROOT/'iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png', '-alpha', 'off', '-strip', png(icon))
    (ROOT/'store/asset-manifest.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2)+'\n')
    for store, family, filename in [('google-play', 'phoneScreenshots', 'preview.jpg'), ('app-store', 'iphone-6.9', 'app-store/preview-iphone.jpg'), ('app-store', 'ipad-13', 'app-store/preview-ipad.jpg')]:
        entries = [e for e in manifest if e['store'] == store and e['family'] == family]
        if not entries:
            continue
        magick('montage', *[ROOT/e['asset'] for e in entries], '-thumbnail', '270x520', '-tile', '4x', '-geometry', '+10+10', '-background', '#E3E9ED', ROOT/'store'/filename)
        if store == 'google-play':
            for locale in COPY:
                magick('montage', *[ROOT/e['asset'] for e in entries if e['locale'] == locale], '-thumbnail', '270x480', '-tile', '4x', '-geometry', '+10+10', '-background', '#E3E9ED', ROOT/'store'/f'preview-{locale}.jpg')
    print(f'Rendered {len(manifest)} panels: four benefits per locale and format.')


if __name__ == '__main__':
    main()
