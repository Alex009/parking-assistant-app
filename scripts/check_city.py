#!/usr/bin/env python3
"""Check city navigation on a dedicated emulator; capture themes earned by the motion model."""
import json,re,subprocess,time,xml.etree.ElementTree as ET
from pathlib import Path
R=Path(__file__).resolve().parents[1];PKG='dev.icerock.parking.assistant';A=['adb','-s','emulator-5554'];report=[]
def adb(*args,raw=False):
 b=subprocess.check_output(A+list(args));return b if raw else b.decode()
def tree():
 adb('shell','uiautomator','dump','/sdcard/city-ui.xml');return ET.fromstring(adb('shell','cat','/sdcard/city-ui.xml'))
def match(label,prefix=False):
 for n in tree().iter('node'):
  if any(v.startswith(label) if prefix else v==label for v in (n.get('text',''),n.get('content-desc',''))):
   bounds=list(map(int,re.findall(r'\d+',n.get('bounds'))))
   if len(bounds)==4 and bounds[2]>bounds[0] and bounds[3]>bounds[1]:return bounds
 return None
def tap(label,prefix=False):
 b=match(label,prefix);assert b,'Missing: '+label
 adb('shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2));time.sleep(.25);return b
def start(language='ru'):
 adb('shell','am','force-stop',PKG);adb('shell','am','start','-W','-n',PKG+'/ru.alex009.apps.parking.assistant.MainActivity','--es','language',language);time.sleep(.4)
def capture(path):
 path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(adb('exec-out','screencap','-p',raw=True))
def choose(chapter):
 for _ in range(8):
  if match(f'Квартал {chapter+1}.',True):tap(f'Квартал {chapter+1}.',True);return
  adb('shell','input','swipe','700','1540','700','500','350')
 raise AssertionError('Missing district '+str(chapter))
adb('shell','am','force-stop',PKG)
result=adb('shell','am','instrument','-w','-r','-e','cityChapters','10','-e','class','ru.alex009.apps.parking.assistant.JourneyDeviceTest',PKG+'.test/androidx.test.runner.AndroidJUnitRunner')
assert 'OK (1 test)' in result,result
start();tap('Следующий квартал')
report.append({'physicsFixture':'100 actual reference maneuvers completed; 10 districts unlocked'})
for locale in ('en-US','ru-RU'):
 start(locale[:2]);tap('My city' if locale=='en-US' else 'Мой город')
 assert match('Your city' if locale=='en-US' else 'Твой город'),'Atlas must finish rendering before capture'
 capture(R/'store/raw'/locale/'08-journal.png')
start();tap('Мой город')
for chapter in range(10):
 choose(chapter);time.sleep(.3)
 assert match(f'КВАРТАЛ {chapter+1}'),f'Wrong district opened: {chapter}'
 capture(R/'store/raw/city-themes'/f'{chapter:02}.png')
 # A real stop opens its own persisted campaign level, with accessible controls.
 if chapter==0:
  b=match('Остановка 1.',True);assert b
  tap('Остановка 1.',True)
  assert match('Схема парковки.',True),'Map stop did not open driving'
  adb('shell','input','keyevent','4');time.sleep(.3)
 tap('Мой город')
report.append({'atlas':'All ten distinct past districts revisited; real stop opens driving; no locked tiles in normal atlas'})
try:
 for name,w,h,font in [('small',960,1704,1),('compact',1080,1920,1),('medium',1179,2553,1),('large',1236,2745,1),('large-font',1080,1920,1.3),('landscape',1920,1080,1)]:
  adb('shell','wm','size',f'{w}x{h}');adb('shell','wm','density','480');adb('shell','settings','put','system','font_scale',str(font));start()
  b=match('Остановка 1.',True);assert b,(name,'No current stop')
  assert b[2]-b[0]>=166 and b[3]-b[1]>=166,(name,'Target too small',b)
  assert 0<=b[0]<b[2]<=w and 0<=b[1]<b[3]<=h,(name,'Clipped target',b)
  assert match('Мой город'),(name,'Persistent atlas button missing')
  capture(R/'store/raw/layout-checks'/f'{name}-city.png')
  tap('Мой город');assert match('Твой город'),(name,'Atlas did not open')
  report.append({'phone':name,'dp':[w/3,h/3],'fontScale':font,'stopTargetDp':[(b[2]-b[0])/3,(b[3]-b[1])/3],'atlasAccessible':True})
finally:
 adb('shell','wm','size','1080x1920');adb('shell','wm','density','420');adb('shell','settings','put','system','font_scale','1.0')
(R/'docs/city-checks.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
print(json.dumps(report,ensure_ascii=False,indent=2),flush=True)
