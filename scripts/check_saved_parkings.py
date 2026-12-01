#!/usr/bin/env python3
"""Verify saved-layout flows, process restart, and editor/library dialog text fitting."""
import argparse,json,subprocess,time,xml.etree.ElementTree as ET
from pathlib import Path
R=Path(__file__).resolve().parents[1];A=['adb','-s','emulator-5554'];P='dev.icerock.parking.assistant'
p=argparse.ArgumentParser();p.add_argument('--flow-log',type=Path,help='Reuse a successful SavedParkingDeviceTest run');p.add_argument('--retry-config',nargs='+',choices=['small','large-font','landscape']);args=p.parse_args()
out=R/'store/raw/saved-parkings';out.mkdir(parents=True,exist_ok=True)
def adb(*a):return subprocess.check_output(A+list(a))
report=[]
if args.retry_config:
 previous=json.loads((R/'docs/saved-parkings-checks.json').read_text())
 assert previous['interactionFlowPassed'] and previous['processRestartPassed']
 report=[case for case in previous['layouts'] if case['configuration'] not in args.retry_config]
else:
 flow=args.flow_log.read_text() if args.flow_log else adb('shell','am','instrument','-w','-r','-e','class','ru.alex009.apps.parking.assistant.SavedParkingDeviceTest',P+'.test/androidx.test.runner.AndroidJUnitRunner').decode()
 (out/'flow.txt').write_text(flow);assert 'OK (1 test)' in flow,flow
 adb('shell','am','force-stop',P)
 adb('shell','am','start','-W','-n',P+'/ru.alex009.apps.parking.assistant.MainActivity','--es','page','custom','--es','language','ru');time.sleep(.4)
 xml=ET.fromstring(adb('exec-out','run-as',P,'cat','shared_prefs/parking_coach.xml'))
 prefs={n.get('name'):n.text or '' for n in xml}
 assert 'У работы' in prefs['customLibrary'] and 'У дома — правка' in prefs['customLibrary']
 assert prefs['customDraftId']=='3'
 adb('shell','uiautomator','dump','/sdcard/saved-parkings.xml')
 root=ET.fromstring(adb('shell','cat','/sdcard/saved-parkings.xml'))
 assert any(n.get('text')=='У работы' for n in root.iter('node')),'Editor did not restore the named parking after process restart'
 (out/'editor-reopened.png').write_bytes(adb('exec-out','screencap','-p'))
 print('PASS save/copy/open/practice/delete flow and process restart',flush=True)
try:
 for name,w,h,font in [('small',960,1704,1),('large-font',960,1704,2),('landscape',1920,1080,1.3)]:
  if args.retry_config and name not in args.retry_config:continue
  adb('shell','wm','size',f'{w}x{h}');adb('shell','wm','density','480');adb('shell','settings','put','system','font_scale',str(font))
  for language in ['ru','en']:
   for page in ['custom','parking-library','parking-save']+(['parking-library-empty','parking-unsaved','parking-delete'] if name=='large-font' else []):
    key=f'{name}-{language}-{page}'
    result=adb('shell','am','instrument','-w','-r','-e','language',language,'-e','page',page,'-e','capture','true','-e','class','ru.alex009.apps.parking.assistant.TextFitDeviceTest',P+'.test/androidx.test.runner.AndroidJUnitRunner').decode()
    (out/f'{key}.txt').write_text(result)
    (out/f'{key}.png').write_bytes(adb('exec-out','run-as',P,'cat','cache/text-fit.png'))
    passed='OK (1 test)' in result
    report.append({'configuration':name,'fontScale':font,'language':language,'page':page,'passed':passed,'screenshot':str((out/f'{key}.png').relative_to(R))})
    print(('PASS ' if passed else 'FAIL ')+key,flush=True)
    if not passed:print(result,flush=True)
finally:
 adb('shell','wm','size','1080x1920');adb('shell','wm','density','420');adb('shell','settings','put','system','font_scale','1.0')
(R/'docs/saved-parkings-checks.json').write_text(json.dumps({'interactionFlowPassed':True,'processRestartPassed':True,'layouts':report},ensure_ascii=False,indent=2)+'\n')
raise SystemExit(0 if all(r['passed'] for r in report) else 1)
