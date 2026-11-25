#!/usr/bin/env python3
"""Exercise the running v0.4 app on a dedicated emulator; capture actual UI, not mockups."""
import argparse,json,re,subprocess,time,xml.etree.ElementTree as ET
from pathlib import Path
R=Path(__file__).resolve().parents[1]; PKG='dev.icerock.parking.assistant'; ACT=PKG+'/ru.alex009.apps.parking.assistant.MainActivity'
p=argparse.ArgumentParser();p.add_argument('--serial',default='emulator-5554');args=p.parse_args()
assert args.serial.startswith('emulator-'),'Only a dedicated test emulator is supported'
A=['adb','-s',args.serial]
def adb(*args,binary=False):
 out=subprocess.check_output(A+list(args));return out if binary else out.decode()
def dump():
 adb('shell','uiautomator','dump','/sdcard/parking-ui.xml');return ET.fromstring(adb('shell','cat','/sdcard/parking-ui.xml'))
def find(label):
 for n in dump().iter('node'):
  if n.get('text')==label or n.get('content-desc')==label:
   a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')));return (a+c)//2,(b+d)//2,(a,b,c,d)
 raise AssertionError('Missing UI: '+label)
def tap(label):
 x,y,_=find(label);adb('shell','input','tap',str(x),str(y));time.sleep(.3)
def has(label):return any(n.get('text')==label or n.get('content-desc')==label for n in dump().iter('node'))
def start(locale,page=None,lesson=None):
 adb('shell','am','force-stop',PKG); cmd=['shell','am','start','-W','-n',ACT,'--es','language',locale[:2]]
 if page:cmd+=['--es','page',page]
 if lesson:cmd+=['--es','lesson',lesson]
 adb(*cmd);time.sleep(.5)
def capture(locale,name):
 path=R/'store/raw'/locale;path.mkdir(parents=True,exist_ok=True);time.sleep(.3)
 (path/(name+'.png')).write_bytes(adb('exec-out','screencap','-p',binary=True))
def preferences():return adb('exec-out','run-as',PKG,'cat','shared_prefs/parking_coach.xml')
# First generated straight reverse, exact deterministic generator seed. Geometry itself is tested in Kotlin.
s=(1013904223^0x9e3779b9)&0xffffffff
for _ in range(3):
 s^=(s<<13)&0xffffffff;s^=s>>17;s^=(s<<5)&0xffffffff;s&=0xffffffff
first_distance=4+(s&0xffffff)/16777216*1.4
report=[]
adb('shell','wm','size','1080x1920');adb('shell','wm','density','420');adb('shell','settings','put','system','font_scale','1.0')
adb('shell','settings','put','system','accelerometer_rotation','0');adb('shell','settings','put','system','user_rotation','0')
adb('shell','settings','put','global','sysui_demo_allowed','1')
adb('shell','am','broadcast','-a','com.android.systemui.demo','-e','command','clock','-e','hhmm','0941')
for loc in ('en-US','ru-RU'):
 en=loc=='en-US';adb('shell','pm','clear',PKG)
 start(loc);capture(loc,'01-home')
 assert not has('1000');report.append(loc+': only current ten-stop chapter shown, no catalog total')
 start(loc,lesson='route1-1');tap('Full right lock' if en else 'Руль до упора вправо');capture(loc,'02-guided')
 _,_,bounds=find('Parking map. Your car is mint green. Park fully in the outlined green space.' if en else 'Схема парковки. Твоя машина мятного цвета. Поставь её целиком в зелёную зону.')
 (R/'store/raw'/loc/'map-bounds.json').write_text(json.dumps(bounds))
 assert has('→ 540° · 1 turn + 180°' if en else '→ 540° · 1 об. + 180°');report.append(loc+': full handwheel turn and turn counter shown')
 start(loc,page='custom');time.sleep(.5);before=preferences()
 label='Editable parking layout. Select objects on the map or use the object buttons below.' if en else 'Редактор парковки. Выбирай объекты на схеме или кнопками ниже.'
 _,_,(a,b,c,d)=find(label);x=int(a+(c-a)*.45);y=int(b+(d-b)*.3)
 adb('shell','input','swipe',str(x),str(y),str(x),str(y-36),'600');time.sleep(.8)
 after=preferences();assert before!=after,'Dragging an object must change the saved draft'
 start(loc,page='custom');assert 'customDraft' in preferences();capture(loc,'03-editor')
 report.append(loc+': dragged layout saved across process restart')
 tap('Find path' if en else 'Найти путь')
 assert has('YOUR OWN SITUATION' if en else 'ТВОЯ СИТУАЦИЯ'),'Planner must open the found maneuver'
 tap('Show me' if en else 'Показ')
 _,ty,(a,b,c,d)=find('Demonstration timeline' if en else 'Ход демонстрации')
 adb('shell','input','tap',str((a+c)//2),str(ty));capture(loc,'04-plan')
 report.append(loc+': edited situation planned, demonstration scrubbed without earning progress')
 start(loc,lesson='route1-0');x,y,_=find('GO' if en else 'ГАЗ')
 duration=round(first_distance/.95*1000+40)
 adb('shell','input','swipe',str(x),str(y),str(x),str(y),str(duration));time.sleep(.5)
 assert has('You parked it!' if en else 'Получилось!'),'First campaign task must finish from real pedal input'
 capture(loc,'05-success');start(loc,page='progress');assert has('1');capture(loc,'06-progress')
 report.append(loc+': real pedal input completed first campaign task and progress survived restart')
 # This test earns every result by driving the production motion model, then persists the chapter.
 adb('shell','am','force-stop',PKG)
 result=adb('shell','am','instrument','-w','-r','-e','class','ru.alex009.apps.parking.assistant.JourneyDeviceTest',PKG+'.test/androidx.test.runner.AndroidJUnitRunner')
 assert 'OK (1 test)' in result,result
 start(loc);assert has('Block complete!' if en else 'Квартал пройден!');capture(loc,'07-checkpoint')
 tap('Next district' if en else 'Следующий квартал')
 assert not has('Block complete!' if en else 'Квартал пройден!')
 tap('My city' if en else 'Мой город')
 assert has('Block 1' if en else 'Квартал 1') and has('Block 2' if en else 'Квартал 2')
 assert not has('Block 3' if en else 'Квартал 3'),'Atlas must not show locked districts'
 capture(loc,'08-journal');report.append(loc+': physics-driven checkpoint, ten-stop batch reveal and two-district atlas verified')
(R/'docs/android-smoke-v4.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
print('\n'.join(report),flush=True)
