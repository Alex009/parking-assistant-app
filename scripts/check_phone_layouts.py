#!/usr/bin/env python3
"""Inspect the actual app at phone sizes and font scales on a dedicated emulator."""
import argparse,json,re,subprocess,time,xml.etree.ElementTree as ET
from pathlib import Path
R=Path(__file__).resolve().parents[1];A=['adb','-s','emulator-5554'];PKG='dev.icerock.parking.assistant'
p=argparse.ArgumentParser();p.add_argument('--driving-only',action='store_true');args=p.parse_args()
def adb(*a,raw=False):
 b=subprocess.check_output(A+list(a));return b if raw else b.decode()
def node(root,label):
 n=next((n for n in root.iter('node') if n.get('text')==label or n.get('content-desc')==label),None)
 assert n is not None,'Missing visible control: '+label
 return list(map(int,re.findall(r'\d+',n.get('bounds'))))
report=[];out=R/'store/raw/layout-checks';out.mkdir(parents=True,exist_ok=True)
try:
 for name,w,h,scale in [('small',960,1704,1),('compact',1080,1920,1),('medium',1179,2553,1),('large',1236,2745,1),('large-font',1080,1920,1.3),('largest-font',960,1704,2),('landscape',1920,1080,1)]:
  adb('shell','wm','size',f'{w}x{h}');adb('shell','wm','density','480');adb('shell','settings','put','system','font_scale',str(scale))
  for screen in (('driving',) if args.driving_only else ('driving','editor')):
   if name=='largest-font' and screen=='editor':continue
   adb('shell','am','force-stop',PKG)
   cmd=['shell','am','start','-W','-n',PKG+'/ru.alex009.apps.parking.assistant.MainActivity','--es','language','ru']
   cmd+=['--es','lesson','route1-1'] if screen=='driving' else ['--es','page','custom']
   adb(*cmd);time.sleep(.3);adb('shell','uiautomator','dump','/sdcard/layout.xml')
   root=ET.fromstring(adb('shell','cat','/sdcard/layout.xml'))
   for label in (['ГАЗ','СТОП','Руль. Вращай за обод. Прямо — ноль градусов.','Подсказки шагов','Управление и подсказки'] if screen=='driving' else ['Попробовать','Размеры','Авто']):
    a,b,c,d=node(root,label);assert 0<=a<c<=w and 0<=b<d<=h,(name,screen,label,(a,b,c,d))
   label='Схема парковки. Твоя машина мятного цвета. Поставь её целиком в зелёную зону.' if screen=='driving' else 'Редактор парковки. Выбирай объекты на схеме или кнопками ниже.'
   a,b,c,d=node(root,label);assert d-b>=300,(name,screen,'map too short',d-b)
   if screen=='driving':
    if name!='landscape':assert a==0 and c==w,(name,'scene must use full available width')
    assert b<=h*.1,(name,'app bar must not consume scene height',b)
    if scale<=1.3 and name!='landscape':assert d-b>=h*.5,(name,'scene must occupy at least half the screen')
    for n in root.iter('node'):
     assert n.get('content-desc')!='Выпрямить руль','Wheel reset button is still visible'
     assert 'Держи ГАЗ' not in n.get('text',''),'Pedal instruction is still visible'
   (out/f'{name}-{screen}.png').write_bytes(adb('exec-out','screencap','-p',raw=True))
   report.append({'phone':name,'dp':[w/3,h/3],'fontScale':scale,'screen':screen,'mapHeightDp':round((d-b)/3,1),'controlsVisible':True})
   print(name,screen,'scene height:',round((d-b)/3,1),'dp',flush=True)
finally:
 adb('shell','wm','size','1080x1920');adb('shell','wm','density','420');adb('shell','settings','put','system','font_scale','1.0')
(R/('docs/driving-phone-layouts.json'if args.driving_only else'docs/phone-layouts.json')).write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
print('Verified',len(report),'actual phone layouts; controls and map are visible.')
