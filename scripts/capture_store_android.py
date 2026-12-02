#!/usr/bin/env python3
"""Capture the learning story on a dedicated Android emulator (clears test data)."""
import argparse
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PKG = 'dev.icerock.parking.assistant'
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--serial', default='emulator-5554')
parser.add_argument('--locale', choices=['en-US', 'ru-RU'])
parser.add_argument('--panel', choices=['01-trajectories', '02-steps', '03-rewind', '04-your-spot'])
args = parser.parse_args()
if not args.serial.startswith('emulator-'):
    parser.error('Only a dedicated test emulator is supported; its app data is cleared.')
A = ['adb', '-s', args.serial]


def adb(*args, data=None):
    return subprocess.check_output(A + list(args), input=data)


def nodes():
    adb('shell', 'uiautomator', 'dump', '/sdcard/store-ui.xml')
    return list(ET.fromstring(adb('shell', 'cat', '/sdcard/store-ui.xml')).iter('node'))


def bounds(label):
    for node in nodes():
        if label in (node.get('text'), node.get('content-desc'), node.get('resource-id')):
            return tuple(map(int, re.findall(r'\d+', node.get('bounds'))))
    raise AssertionError('Missing UI: ' + label)


def tap(label):
    a, b, c, d = bounds(label)
    adb('shell', 'input', 'tap', str((a+c)//2), str((b+d)//2))
    time.sleep(.25)


def start(language, page=None, lesson=None):
    adb('shell', 'am', 'force-stop', PKG)
    command = ['shell', 'am', 'start', '-W', '-n', PKG+'/ru.alex009.apps.parking.assistant.MainActivity', '--es', 'language', language]
    if page: command += ['--es', 'page', page]
    if lesson: command += ['--es', 'lesson', lesson]
    adb(*command)
    time.sleep(.7)


def capture(locale, name):
    if args.panel and args.panel != name:
        return
    target = ROOT/'store/sources/0.4.0/android'/locale
    target.mkdir(parents=True, exist_ok=True)
    time.sleep(.4)
    (target/(name+'.png')).write_bytes(adb('exec-out', 'screencap', '-p'))


adb('shell', 'wm', 'size', '1080x2400')
adb('shell', 'wm', 'density', '420')
adb('shell', 'settings', 'put', 'system', 'font_scale', '1.0')
adb('shell', 'settings', 'put', 'system', 'accelerometer_rotation', '0')
adb('shell', 'settings', 'put', 'system', 'user_rotation', '0')
adb('shell', 'settings', 'put', 'global', 'sysui_demo_allowed', '1')
adb('shell', 'am', 'broadcast', '-a', 'com.android.systemui.demo', '-e', 'command', 'clock', '-e', 'hhmm', '0941')
adb('shell', 'am', 'broadcast', '-a', 'com.android.systemui.demo', '-e', 'command', 'notifications', '-e', 'visible', 'false')
adb('shell', 'am', 'broadcast', '-a', 'com.android.systemui.demo', '-e', 'command', 'battery', '-e', 'level', '100', '-e', 'plugged', 'false')
adb('shell', 'am', 'broadcast', '-a', 'com.android.systemui.demo', '-e', 'command', 'network', '-e', 'wifi', 'show', '-e', 'level', '4')
for language, locale in [('en', 'en-US'), ('ru', 'ru-RU')]:
    if args.locale and args.locale != locale:
        continue
    adb('shell', 'pm', 'clear', PKG)
    adb('shell', 'run-as', PKG, 'mkdir', '-p', 'shared_prefs')
    adb('shell', 'run-as', PKG, 'sh', '-c', "'cat > shared_prefs/parking_coach.xml'",
        data=b'<?xml version="1.0" encoding="utf-8"?><map><string name="analyticsEnabled">false</string></map>')
    def full_right():
        label = 'Steering wheel. Drag around the rim. Center is zero.' if language == 'en' else 'Руль. Вращай за обод. Прямо — ноль градусов.'
        a, b, c, d = bounds(label)
        for _ in range(10):
            adb('shell', 'input', 'swipe', str((a+c)//2), str(round(b+(d-b)*.12)), str(round(a+(c-a)*.88)), str((b+d)//2), '500')
        assert any('540°' in n.get('text', '') for n in nodes()), 'Full right lock must be reached'

    def drive(milliseconds):
        a, b, c, d = bounds('GO' if language == 'en' else 'ГАЗ')
        adb('shell', 'input', 'swipe', str((a+c)//2), str((b+d)//2), str((a+c)//2), str((b+d)//2), str(milliseconds))

    if args.panel in (None, '01-trajectories', '02-steps'):
        start(language, lesson='parallel')
        full_right(); drive(2000)
        assert not any(n.get('content-desc') in ('Demonstration timeline', 'Ход демонстрации') for n in nodes()), 'Normal training must have no demo timeline'
        capture(locale, '01-trajectories')
        if args.panel != '01-trajectories':
            drive(2000)
            # Keep the native checkpoint hint visible without opening its dialog.
            # One UI dump avoids spending the hint's four-second lifetime on checks.
            visible = nodes()
            hint = 'Turning point · step hint' if language == 'en' else 'Точка поворота · подсказка шага'
            assert any(n.get('text') == hint for n in visible), 'Steering-change checkpoint must be visible'
            assert not any(n.get('text') in ('Back to driving', 'К движению') for n in visible), 'Step capture must have no hint dialog'
            capture(locale, '02-steps')
    if args.panel in (None, '03-rewind'):
        start(language, lesson='first-move')
        full_right(); drive(10000)
        rewind = 'Rewind' if language == 'en' else 'Откатить попытку'
        bounds(rewind); capture(locale, '03-rewind'); tap(rewind)
    if args.panel in (None, '04-your-spot'):
        start(language, page='custom'); capture(locale, '04-your-spot')
    print('Captured normal-practice screens:', locale, args.panel or 'all four', flush=True)
