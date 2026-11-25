#!/usr/bin/env python3
"""Inspect the actual app at phone sizes and font scales on a dedicated emulator."""
import json,re,subprocess,time,xml.etree.ElementTree as ET
from pathlib import Path
R=Path(__file__).resolve().parents[1];A=['adb','-s','emulator-5554'];PKG='dev.icerock.parking.assistant'
def adb(*a,raw=False):
 b=subprocess.check_output(A+list(a));return b if raw else b.decode()
def node(root,label):
 n=next((n for n in root.iter('node') if n.get('text')==label or n.get('content-desc')==label),None)
 assert n is not None,'Missing visible control: '+label
 return list(map(int,re.findall(r'\d+',n.get('bounds'))))
report=[];out=R/'store/raw/layout-checks';out.mkdir(parents=True,exist_ok=True)
try:
 for name,w,h,scale in [('small',960,1704,1),('compact',1080,1920,1),('medium',1179,2553,1),('large',1236,2745,1),('large-font',1080,1920,1.3),('landscape',1920,1080,1)]:
  adb('shell','wm','size',f'{w}x{h}');adb('shell','wm','density','480');adb('shell','settings','put','system','font_scale',str(scale))
  for screen in ('driving','editor'):
   adb('shell','am','force-stop',PKG)
   cmd=['shell','am','start','-W','-n',PKG+'/ru.alex009.apps.parking.assistant.MainActivity','--es','language','ru']
   cmd+=['--es','lesson','route1-1'] if screen=='driving' else ['--es','page','custom']
   adb(*cmd);time.sleep(.3);adb('shell','uiautomator','dump','/sdcard/layout.xml')
   root=ET.fromstring(adb('shell','cat','/sdcard/layout.xml'))
   for label in (['ГАЗ','СТОП','Выпрямить руль'] if screen=='driving' else ['Попробовать','Размеры','Моё авто']):
    a,b,c,d=node(root,label);assert 0<=a<c<=w and 0<=b<d<=h,(name,screen,label,(a,b,c,d))
   label='Схема парковки. Твоя машина мятного цвета. Поставь её целиком в зелёную зону.' if screen=='driving' else 'Редактор парковки. Выбирай объекты на схеме или кнопками ниже.'
   a,b,c,d=node(root,label);assert d-b>=300,(name,screen,'map too short',d-b)
   (out/f'{name}-{screen}.png').write_bytes(adb('exec-out','screencap','-p',raw=True))
   report.append({'phone':name,'dp':[w/3,h/3],'fontScale':scale,'screen':screen,'mapHeightDp':round((d-b)/3,1),'controlsVisible':True})
finally:
 adb('shell','wm','size','1080x1920');adb('shell','wm','density','420');adb('shell','settings','put','system','font_scale','1.0')
(R/'docs/phone-layouts.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
print('Verified',len(report),'actual phone layouts; controls and map are visible.')
