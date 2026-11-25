#!/usr/bin/env python3
"""Real-device smoke checks and screenshots. Uses a dedicated emulator, never a phone."""
import argparse, json, re, subprocess, time, xml.etree.ElementTree as ET
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
PKG = 'dev.icerock.parking.assistant'
ACTIVITY = PKG + '/ru.alex009.apps.parking.assistant.MainActivity'
p = argparse.ArgumentParser(); p.add_argument('--serial', default='emulator-5554'); args = p.parse_args()
if not args.serial.startswith('emulator-'): raise SystemExit('Use a dedicated test emulator; physical devices are not supported.')
ADB = ['adb', '-s', args.serial]
def adb(*parts, binary=False):
    out = subprocess.check_output(ADB + list(parts))
    return out if binary else out.decode()
def dump():
    adb('shell', 'uiautomator', 'dump', '/sdcard/parking-window.xml')
    return ET.fromstring(adb('shell', 'cat', '/sdcard/parking-window.xml'))
def find(label):
    for n in dump().iter('node'):
        if n.get('text') == label or n.get('content-desc') == label:
            a,b,c,d = map(int, re.findall(r'\d+', n.get('bounds')))
            return (a+c)//2, (b+d)//2, (a,b,c,d)
    raise AssertionError('UI element not found: ' + label)
def tap(label):
    x,y,_=find(label); adb('shell','input','tap',str(x),str(y)); time.sleep(.25)
def screenshot(locale, name):
    target = ROOT / 'store/raw' / locale; target.mkdir(parents=True, exist_ok=True)
    time.sleep(.4); (target / (name+'.png')).write_bytes(adb('exec-out','screencap','-p',binary=True))
def start(locale, lesson=None, page=None):
    adb('shell','am','force-stop',PKG)
    command=['shell','am','start','-W','-n',ACTIVITY,'--es','language',locale[:2]]
    if lesson: command += ['--es','lesson',lesson]
    if page: command += ['--es','page',page]
    adb(*command); time.sleep(.6)
def has(text):
    return any(n.get('text') == text for n in dump().iter('node'))
report=[]
adb('shell','wm','size','1080x1920'); adb('shell','wm','density','420')
adb('shell','settings','put','global','sysui_demo_allowed','1')
adb('shell','am','broadcast','-a','com.android.systemui.demo','-e','command','clock','-e','hhmm','0941')
adb('shell','am','broadcast','-a','com.android.systemui.demo','-e','command','battery','-e','level','100','-e','plugged','false')
for locale in ('en-US','ru-RU'):
    # Clearing data is restricted to this emulator and this package.
    adb('shell','pm','clear',PKG)
    start(locale); screenshot(locale,'01-home')
    start(locale,'parallel'); screenshot(locale,'02-guided')
    tap('Show me' if locale=='en-US' else 'Покажи'); time.sleep(2)
    # Pause the live demonstration using its actual control.
    tap('Pause' if locale=='en-US' else 'Пауза'); screenshot(locale,'03-demonstration')
    assert not has('You parked it!' if locale=='en-US' else 'Получилось!')
    report.append(locale+': demonstration does not award completion')
    start(locale,'first-move')
    label='REVERSE' if locale=='en-US' else 'НАЗАД'
    x,y,_=find(label)
    adb('shell','input','swipe',str(x),str(y),str(x),str(y),'5500')
    time.sleep(.5)
    assert has('You parked it!' if locale=='en-US' else 'Получилось!'), 'First lesson must be completable by a new user'
    screenshot(locale,'04-success'); report.append(locale+': first lesson completed with real controls')
    start(locale,page='progress'); assert has('1 / 6')
    screenshot(locale,'05-progress'); report.append(locale+': progress survives force-stop')
    start(locale,page='practice'); screenshot(locale,'06-practice')
    # Reverse straight into the front car in the reverse-bay exercise to exercise contact feedback.
    start(locale,'first-move')
    wheel = 'Steering wheel: left to right' if locale=='en-US' else 'Руль: от упора влево до упора вправо'
    _, sy, bounds = find(wheel)
    adb('shell','input','tap',str(bounds[2]-20),str(sy))
    x,y,_=find(label)
    adb('shell','input','swipe',str(x),str(y),str(x),str(y),'8000'); time.sleep(.3)
    # Capture contact only when an obstacle is actually touched, not a fabricated result.
    if has("CONTACT · LET'S FIX IT") or has('КАСАНИЕ · ДАВАЙ ИСПРАВИМ'):
        screenshot(locale,'07-contact'); tap('Rewind' if locale=='en-US' else 'Откатить')
        assert not has("CONTACT · LET'S FIX IT") and not has('КАСАНИЕ · ДАВАЙ ИСПРАВИМ')
        report.append(locale+': contact and rewind verified')
    start(locale,'parallel')
    adb('shell','input','keyevent','4'); time.sleep(.2)
    assert has('Parking Coach'), 'System Back must return to lessons'
    report.append(locale+': Android Back returns to lessons')
(ROOT / 'docs/android-smoke.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
print('\n'.join(report))
