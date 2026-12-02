#!/usr/bin/env python3
"""One vector mark for Android launchers, iOS and store uploads. No simulator needed."""
import argparse
import os
import subprocess
from pathlib import Path
from xml.sax.saxutils import quoteattr

ROOT = Path(__file__).resolve().parents[1]
TMP = ROOT/'.local/icon-render'
BG, MINT, PAPER = '#172F40', '#5CE0BB', '#F3F6F8'
os.environ.setdefault('MAGICK_THREAD_LIMIT', '2')
os.environ.setdefault('XDG_CACHE_HOME', str(TMP/'cache'))


def rect(x, y, w, h, r=0):
    return f'M{x+r},{y} H{x+w-r} Q{x+w},{y} {x+w},{y+r} V{y+h-r} Q{x+w},{y+h} {x+w-r},{y+h} H{x+r} Q{x},{y+h} {x},{y+h-r} V{y+r} Q{x},{y} {x+r},{y} Z'


def path(d, fill, **attrs):
    return {'d':d, 'fill':fill, **attrs}


PARKING = 'M270,150 H454 C620,150 705,230 705,360 C705,490 620,568 454,568 H325 V860 H270 Q160,860 160,750 V260 Q160,150 270,150 Z M325,295 V423 H444 C510,423 550,406 550,360 C550,314 510,295 444,295 Z'
BODY = 'M393,702 L425,601 Q437,575 468,575 H737 Q768,575 781,601 L813,702 Q852,714 852,757 V826 Q852,851 825,851 H380 Q353,851 353,826 V757 Q353,714 393,702 Z'
GLASS = 'M432,697 L459,614 H747 L774,697 Z'
LIGHTS = [rect(397,742,65,38,18), rect(744,742,65,38,18)]
GRILLE = rect(520,759,164,22,10)
TIRES = [path(rect(x,815,75,50,20), MINT) for x in [380,752]]
MARK = [path(PARKING, PAPER, rule='evenodd'), *TIRES, path(BODY,MINT), path(GLASS,BG),
        *[path(d,PAPER) for d in LIGHTS], path(GRILLE,BG)]
MONO = [path(PARKING,'#FFFFFF',rule='evenodd'), *TIRES,
        path(BODY+' '+GLASS+' '+' '.join(LIGHTS)+' '+GRILLE,'#FFFFFF',rule='evenodd')]


def svg_path(p, mono=False):
    attrs = {'d': p['d'], 'fill': '#FFFFFF' if mono and p['fill'] != 'none' else p['fill']}
    if 'stroke' in p:
        attrs.update({'stroke':'#FFFFFF' if mono else p['stroke'], 'stroke-width':str(p['width']), 'stroke-linecap':'round', 'stroke-linejoin':'round'})
    if 'rule' in p:
        attrs['fill-rule'] = p['rule']
    return '<path '+' '.join(k+'='+quoteattr(str(v)) for k,v in attrs.items())+'/>'


def mark_svg(mono=False):
    return ''.join(svg_path(p,mono) for p in (MONO if mono else MARK))


def svg(mono=False, adaptive=False):
    size = 1552 if adaptive else 1024
    mark = mark_svg(mono)
    if adaptive:
        mark='<g transform="translate(264 264)">'+mark+'</g>'
    background = '' if mono else f'<path fill="{BG}" d="M0,0 H{size} V{size} H0 Z"/>'
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 {size} {size}">{background}{mark}</svg>\n'


def xml_path(p, mono=False):
    attrs = {'android:pathData':p['d'], 'android:fillColor': '#FFFFFF' if mono and p['fill'] != 'none' else ('#00000000' if p['fill']=='none' else p['fill'])}
    if 'stroke' in p:
        attrs.update({'android:strokeColor':'#FFFFFF' if mono else p['stroke'], 'android:strokeWidth':str(p['width']), 'android:strokeLineCap':'round', 'android:strokeLineJoin':'round'})
    if 'rule' in p:
        attrs['android:fillType'] = 'evenOdd'
    return '    <path '+' '.join(k+'='+quoteattr(str(v)) for k,v in attrs.items())+'/>'


def vector(mono=False, adaptive=False):
    size = 1552 if adaptive else 1024
    lines=[f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="{size}" android:viewportHeight="{size}">']
    if not adaptive and not mono:
        lines.append(xml_path(path(f'M0,0 H{size} V{size} H0 Z', BG)))
    if adaptive:
        lines.append('  <group android:translateX="264" android:translateY="264">')
    lines.extend(xml_path(p,mono) for p in (MONO if mono else MARK))
    if adaptive:lines.append('  </group>')
    lines.append('</vector>')
    return '\n'.join(lines)+'\n'


def magick(*args):
    subprocess.run(['magick',*map(str,args)], check=True)


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--preview-only', action='store_true')
    args=parser.parse_args()
    TMP.mkdir(parents=True,exist_ok=True)
    source=TMP/'icon.svg'; source.write_text(svg())
    mono=TMP/'monochrome.svg'; mono.write_text(svg(mono=True,adaptive=True))
    subprocess.run(['rsvg-convert',str(source),'-w','1024','-h','1024','-o',str(TMP/'master.png')],check=True)
    for size in [1024,512,256,180,64,48,32]:
        magick(TMP/'master.png','-filter','Lanczos','-resize',f'{size}x{size}','-alpha','off','-strip','PNG24:'+str(TMP/f'icon-{size}.png'))
    if args.preview_only:
        print(TMP/'icon-512.png')
        return
    (ROOT/'store/graphics/icon.svg').write_text(svg())
    magick(TMP/'icon-512.png',ROOT/'store/graphics/icon-512.png')
    magick(TMP/'icon-1024.png',ROOT/'iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png')
    res=ROOT/'composeApp/src/androidMain/res'
    (res/'drawable/coach_foreground.xml').write_text(vector(adaptive=True))
    (res/'drawable/coach_monochrome.xml').write_text(vector(mono=True,adaptive=True))
    (res/'mipmap-anydpi/ic_launcher.xml').write_text(vector())
    (res/'drawable/coach_background.xml').write_text(f'<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle"><solid android:color="{BG}"/></shape>\n')
    adaptive=res/'mipmap-anydpi-v26/ic_launcher.xml'
    adaptive.write_text('<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@drawable/coach_background"/><foreground android:drawable="@drawable/coach_foreground"/><monochrome android:drawable="@drawable/coach_monochrome"/></adaptive-icon>\n')
    for locale in ['ru-RU','en-US']:
        magick(TMP/'icon-512.png','PNG24:'+str(ROOT/'store/listings'/locale/'images/icon.png'))
    magick(TMP/'icon-1024.png','PNG24:'+str(ROOT/'store/app-store/icon-1024.png'))
    # Small-size and mask previews are generated by the validation script.

    print('Updated Android legacy/adaptive/monochrome, iOS 1024, Play 512 and store icon assets.')


if __name__=='__main__':main()
