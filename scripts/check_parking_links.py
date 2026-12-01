#!/usr/bin/env python3
"""Check real Android URI routing, share sheet, payload sizes and dialog layouts."""
import argparse,base64,json,re,subprocess,time,xml.etree.ElementTree as ET
from pathlib import Path
R=Path(__file__).resolve().parents[1];A=['adb','-s','emulator-5554'];P='dev.icerock.parking.assistant'
p=argparse.ArgumentParser();p.add_argument('--flow-log',type=Path);p.add_argument('--retry-config',nargs='+',choices=['small','large-font','landscape']);args=p.parse_args()
out=R/'store/raw/parking-links';out.mkdir(parents=True,exist_ok=True)
def adb(*a):return subprocess.check_output(A+list(a))
def tree():
 adb('shell','uiautomator','dump','/sdcard/parking-links.xml')
 return ET.fromstring(adb('shell','cat','/sdcard/parking-links.xml'))
def tap(label):
 n=next(n for n in tree().iter('node') if label in (n.get('text'),n.get('content-desc')))
 a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')));adb('shell','input','tap',str((a+c)//2),str((b+d)//2));time.sleep(.3)
if args.retry_config:
 report=json.loads((R/'docs/parking-links-checks.json').read_text())
 cases=[c for c in report['layouts'] if c['configuration'] not in args.retry_config]
else:
 flow=args.flow_log.read_text() if args.flow_log else adb('shell','am','instrument','-w','-r','-e','class','ru.alex009.apps.parking.assistant.ParkingLinkDeviceTest',P+'.test/androidx.test.runner.AndroidJUnitRunner').decode()
 (out/'flow.txt').write_text(flow);assert 'OK (1 test)' in flow,flow
 link=adb('exec-out','run-as',P,'cat','cache/parking-link.txt').decode();legacy=adb('exec-out','run-as',P,'cat','cache/parking-link-legacy.txt')
 token=link.rsplit('/',1)[1];payload=base64.urlsafe_b64decode(token+'='*((-len(token))%4))
 before=ET.fromstring(adb('exec-out','run-as',P,'cat','shared_prefs/parking_coach.xml'))
 before={n.get('name'):n.text or '' for n in before}
 adb('shell','am','force-stop',P)
 cold=adb('shell','am','start','-W','-a','android.intent.action.VIEW','-c','android.intent.category.BROWSABLE','-d',link,'--es','language','ru').decode()
 assert 'Status: ok' in cold,cold
 root=tree();assert any(n.get('text')=='Гараж друга 🚘' for n in root.iter('node'))
 after=ET.fromstring(adb('exec-out','run-as',P,'cat','shared_prefs/parking_coach.xml'));after={n.get('name'):n.text or '' for n in after}
 assert before['customLibrary']==after['customLibrary'] and before['customDraft']==after['customDraft']
 (out/'cold-link.png').write_bytes(adb('exec-out','screencap','-p'))
 tap('Отмена');tap('Моя парковка');tap('Сохранённые парковки');tap('Поделиться');tap('Поделиться')
 resumed=adb('shell','dumpsys','activity','activities').decode();assert 'ChooserActivity' in resumed,'Native share sheet did not open'
 (out/'native-share.png').write_bytes(adb('exec-out','screencap','-p'));adb('shell','input','keyevent','4')
 report={'interactionFlowPassed':True,'coldImplicitLinkPassed':True,'nativeShareSheetPassed':True,
  'sample':{'linkCharacters':len(link),'binaryBytes':len(payload),'legacyTextBytes':len(legacy),'binaryReductionPercent':round((1-len(payload)/len(legacy))*100,1)},'layouts':[]}
 cases=[];print('PASS cold/warm links, preview, import, duplicate handling, clipboard and native share sheet',flush=True)
try:
 for name,w,h,font in [('small',960,1704,1),('large-font',960,1704,2),('landscape',1920,1080,1.3)]:
  if args.retry_config and name not in args.retry_config:continue
  adb('shell','wm','size',f'{w}x{h}');adb('shell','wm','density','480');adb('shell','settings','put','system','font_scale',str(font))
  for language in ['ru','en']:
   for page in ['parking-share','parking-import']+(['parking-import-empty','parking-import-invalid','parking-import-duplicate'] if name=='large-font' else []):
    key=f'{name}-{language}-{page}'
    result=adb('shell','am','instrument','-w','-r','-e','language',language,'-e','page',page,'-e','capture','true','-e','class','ru.alex009.apps.parking.assistant.TextFitDeviceTest',P+'.test/androidx.test.runner.AndroidJUnitRunner').decode()
    (out/f'{key}.txt').write_text(result);(out/f'{key}.png').write_bytes(adb('exec-out','run-as',P,'cat','cache/text-fit.png'))
    passed='OK (1 test)' in result;cases.append({'configuration':name,'fontScale':font,'language':language,'page':page,'passed':passed,'screenshot':str((out/f'{key}.png').relative_to(R))})
    print(('PASS ' if passed else 'FAIL ')+key,flush=True)
    if not passed:print(result,flush=True)
finally:
 adb('shell','wm','size','1080x1920');adb('shell','wm','density','420');adb('shell','settings','put','system','font_scale','1.0')
report['layouts']=cases;(R/'docs/parking-links-checks.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
raise SystemExit(0 if all(c['passed'] for c in cases) else 1)
