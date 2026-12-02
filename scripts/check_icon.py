#!/usr/bin/env python3
"""Validate shipped icon files and render real-size/mask previews without a VM."""
import hashlib
import json
import math
import os
import struct
import subprocess
import xml.etree.ElementTree as ET
from pathlib import Path
from xml.sax.saxutils import quoteattr

ROOT = Path(__file__).resolve().parents[1]
TMP = ROOT/'.local/icon-check'; TMP.mkdir(parents=True,exist_ok=True)
os.environ.setdefault('MAGICK_THREAD_LIMIT','2')
os.environ.setdefault('XDG_CACHE_HOME',str(TMP/'cache'))
A='{http://schemas.android.com/apk/res/android}'
checks, errors = [], []

def check(ok,label):
    (checks if ok else errors).append(label)

def run(*args):
    subprocess.run(list(map(str,args)),check=True)

def magick(*args):run('magick',*args)

def rgba(path):
    return subprocess.check_output(['magick',str(path),'-depth','8','RGBA:-'])

def png(path,size):
    data=path.read_bytes()
    w,h,depth,color=struct.unpack_from('>IIBB',data,16)
    check(data[:8]==b'\x89PNG\r\n\x1a\n' and (w,h)==(size,size),str(path.relative_to(ROOT))+f': PNG {size}×{size}')
    check(depth==8 and color==2,str(path.relative_to(ROOT))+': 24-bit RGB, no alpha')
    check(len(data)<8_000_000,str(path.relative_to(ROOT))+': below 8 MB')


def vector_svg(path):
    root=ET.parse(path).getroot()
    w,h=root.get(A+'viewportWidth'),root.get(A+'viewportHeight')
    def element(node):
        if node.tag=='group':
            transform=f'translate({node.get(A+"translateX","0")} {node.get(A+"translateY","0")})'
            return '<g transform='+quoteattr(transform)+'>'+''.join(element(c) for c in node)+'</g>'
        assert node.tag=='path',node.tag
        attrs={'d':node.get(A+'pathData'),'fill':node.get(A+'fillColor')}
        if node.get(A+'fillType')=='evenOdd':attrs['fill-rule']='evenodd'
        return '<path '+' '.join(k+'='+quoteattr(v) for k,v in attrs.items())+'/>'
    source=TMP/(path.stem+'.svg')
    source.write_text(f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">'+''.join(element(c) for c in root)+'</svg>')
    return source,int(w)


for path,size in [(ROOT/'store/graphics/icon-512.png',512),(ROOT/'store/app-store/icon-1024.png',1024),(ROOT/'iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png',1024)]+[(ROOT/'store/listings'/locale/'images/icon.png',512) for locale in ['ru-RU','en-US']]:
    png(path,size)
for locale in ['ru-RU','en-US']:
    check(rgba(ROOT/'store/listings'/locale/'images/icon.png')==rgba(ROOT/'store/graphics/icon-512.png'),locale+': store icon matches canonical image')
check(rgba(ROOT/'store/app-store/icon-1024.png')==rgba(ROOT/'iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png'),'iOS app and App Store icons match')

res=ROOT/'composeApp/src/androidMain/res'
legacy,_=vector_svg(res/'mipmap-anydpi/ic_launcher.xml')
run('rsvg-convert',legacy,'-w','1024','-h','1024','-o',TMP/'legacy.png')
check(rgba(TMP/'legacy.png')==rgba(ROOT/'store/app-store/icon-1024.png'),'Android legacy vector and canonical mark match at 1024px')
# Older vector parsers use nonzero winding; the P counter must remain open.
fallback=ET.parse(legacy)
for node in fallback.iter():
    node.attrib.pop('fill-rule',None)
fallback.write(TMP/'legacy-nonzero.svg')
run('rsvg-convert',TMP/'legacy-nonzero.svg','-w','1024','-h','1024','-o',TMP/'legacy-nonzero.png')
check(rgba(TMP/'legacy-nonzero.png')==rgba(TMP/'legacy.png'),'Legacy mark retains P counter with nonzero fill fallback')
foreground,size=vector_svg(res/'drawable/coach_foreground.xml')
run('rsvg-convert',foreground,'-o',TMP/'foreground.png')
alpha=TMP/'alpha.png'
magick(TMP/'foreground.png','-alpha','extract','-threshold','50%',alpha)
x,y,w,h=map(int,subprocess.check_output(['magick',str(alpha),'-trim','-format','%X %Y %w %h','info:']).split())
scale=108/size
check(48<=w*scale<=66 and 48<=h*scale<=66,f'Adaptive mark: {w*scale:.2f}×{h*scale:.2f} dp (48–66 dp)')
check(x*scale>=21 and y*scale>=21 and (x+w)*scale<=87 and (y+h)*scale<=87,'Adaptive mark stays in central 66×66 dp safe zone')
# Strict circular safe-zone check, including OEM circle masks and motion margin.
pixels=subprocess.check_output(['magick',str(alpha),'-depth','8','GRAY:-'])
radius=math.sqrt(max((i%size+.5-size/2)**2+(i//size+.5-size/2)**2 for i,a in enumerate(pixels) if a>127))
check(radius*scale<=33,f'Adaptive foreground radius {radius*scale:.2f} dp fits 33 dp circular safe radius')
mono,_=vector_svg(res/'drawable/coach_monochrome.xml')
run('rsvg-convert',mono,'-o',TMP/'mono.png')
check(b'fill-rule="evenodd"' in mono.read_bytes(),'Monochrome mark keeps transparent P counter and vehicle windows')
adaptive=ET.parse(res/'mipmap-anydpi-v26/ic_launcher.xml').getroot()
check(adaptive.find('monochrome').get(A+'drawable')=='@drawable/coach_monochrome','Android themed icon uses dedicated monochrome resource')

# Review thumbnails at their actual 64/48/32 pixel sizes; do not enlarge them.
for s in [256,64,48,32]:
    magick(ROOT/'store/graphics/icon-512.png','-filter','Lanczos','-resize',f'{s}x{s}',TMP/f'flat-{s}.png')
# Match the 72dp viewport in the 108dp adaptive layer, then apply OEM masks.
viewport=round(size*72/108); offset=(size-viewport)//2
for name in ['foreground','mono']:
    magick(TMP/(name+'.png'),'-crop',f'{viewport}x{viewport}+{offset}+{offset}','+repage','-resize','180x180',TMP/(name+'-180.png'))
for shape in ['circle','squircle']:
    draw='circle 90,90 90,0' if shape=='circle' else 'roundrectangle 0,0 179,179 40,40'
    magick('-size','180x180','xc:none','-fill','#172F40','-draw',draw,TMP/'foreground-180.png','-compose','Over','-composite','(', '-size','180x180','xc:none','-fill','white','-draw',draw,')','-alpha','off','-compose','CopyOpacity','-composite',TMP/(shape+'.png'))
magick(TMP/'mono-180.png','-fill','#0F4539','-colorize','100','-background','#C7F0D8','-alpha','remove',TMP/'themed.png')
font='/System/Library/Fonts/Supplemental/Arial.ttf'
magick('-size','680x340','xc:#E7EEF1','-font',font,'-pointsize','21','-fill','#172F40','-annotate','+24+32','APP ICON',
       TMP/'flat-256.png','-geometry','+24+55','-compose','Over','-composite',
       '-annotate','+330+63','64 px',TMP/'flat-64.png','-geometry','+330+86','-composite',
       '-annotate','+452+63','48 px',TMP/'flat-48.png','-geometry','+452+86','-composite',
       '-annotate','+558+63','32 px',TMP/'flat-32.png','-geometry','+558+86','-composite',
       '-pointsize','17','-annotate','+330+185','ACTUAL PIXEL SIZES',
       '-alpha','off','-strip','PNG24:'+str(ROOT/'store/graphics/icon-preview.png'))
# Separate, unscaled shape sheet.
magick('montage',TMP/'circle.png',TMP/'squircle.png',TMP/'themed.png','-tile','3x1','-geometry','180x180+16+16','-background','#E7EEF1',ROOT/'store/graphics/icon-masks.png')
report={'checkedOn':'2026-12-02','adaptiveBoundsDp':[round(v*scale,2) for v in [x,y,w,h]],'passed':checks,'failed':errors}
(ROOT/'store/graphics/icon-validation.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
print(f'{len(checks)} icon checks passed; {len(errors)} failed')
for error in errors:print('FAIL:',error)
if errors:raise SystemExit(1)
