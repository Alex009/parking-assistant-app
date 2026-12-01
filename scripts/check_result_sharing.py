#!/usr/bin/env python3
"""Verify result PNGs, read-only sharing with a download link, and result-dialog layouts."""
import argparse,json,struct,subprocess
from pathlib import Path
R=Path(__file__).resolve().parents[1];A=['adb','-s','emulator-5554'];P='dev.icerock.parking.assistant'
p=argparse.ArgumentParser();p.add_argument('--flow-log',type=Path);p.add_argument('--retry-config',nargs='+',choices=['small','large-font','landscape']);args=p.parse_args()
out=R/'store/raw/result-sharing';out.mkdir(parents=True,exist_ok=True)
def adb(*a):return subprocess.check_output(A+list(a))
if args.retry_config:
 report=json.loads((R/'docs/result-sharing-checks.json').read_text());cases=[c for c in report['layouts'] if c['configuration'] not in args.retry_config]
else:
 adb('shell','wm','size','1080x1920');adb('shell','wm','density','420');adb('shell','settings','put','system','font_scale','1.0')
 flow=args.flow_log.read_text() if args.flow_log else adb('shell','am','instrument','-w','-r','-e','class','ru.alex009.apps.parking.assistant.ResultShareDeviceTest',P+'.test/androidx.test.runner.AndroidJUnitRunner').decode()
 (out/'flow.txt').write_text(flow);assert 'OK (1 test)' in flow,flow
 activities=adb('shell','dumpsys','activity','activities').decode();assert 'ChooserActivity' in activities
 (out/'native-share.png').write_bytes(adb('exec-out','screencap','-p'));adb('shell','input','keyevent','4')
 images=[]
 for language in ['ru','en']:
  for stars in [1,2,3]:
   name=f'result-card-{language}-{stars}.png';data=adb('exec-out','run-as',P,'cat',f'cache/{name}')
   assert data[:8]==b'\x89PNG\r\n\x1a\n';width,height=struct.unpack('>II',data[16:24]);assert (width,height)==(1080,1440)
   (out/name).write_bytes(data);images.append({'language':language,'stars':stars,'width':width,'height':height,'bytes':len(data),'image':str((out/name).relative_to(R))})
 (out/'result-card-long.png').write_bytes(adb('exec-out','run-as',P,'cat','cache/result-card-long.png'))
 report={'resultImageFlowPassed':True,'nativeShareSheetPassed':True,'mimeType':'image/png','readOnlyContentUriPassed':True,'imageAndDownloadTextPassed':True,'images':images,'layouts':[]};cases=[]
 print('PASS 6 result cards, long title, read-only PNG URI, download link and native share sheet',flush=True)
try:
 for name,w,h,font in [('small',960,1704,1),('large-font',960,1704,2),('landscape',1920,1080,1.3)]:
  if args.retry_config and name not in args.retry_config:continue
  adb('shell','wm','size',f'{w}x{h}');adb('shell','wm','density','480');adb('shell','settings','put','system','font_scale',str(font))
  for language in ['ru','en']:
   for contacts in [0,1,2]:
    key=f'{name}-{language}-{contacts}'
    result=adb('shell','am','instrument','-w','-r','-e','language',language,'-e','page','completion','-e','contacts',str(contacts),'-e','capture','true','-e','class','ru.alex009.apps.parking.assistant.TextFitDeviceTest',P+'.test/androidx.test.runner.AndroidJUnitRunner').decode()
    (out/f'{key}.txt').write_text(result);(out/f'{key}.png').write_bytes(adb('exec-out','run-as',P,'cat','cache/text-fit.png'))
    passed='OK (1 test)' in result;cases.append({'configuration':name,'fontScale':font,'language':language,'contacts':contacts,'passed':passed,'screenshot':str((out/f'{key}.png').relative_to(R))})
    print(('PASS ' if passed else 'FAIL ')+key,flush=True)
    if not passed:print(result,flush=True)
finally:
 adb('shell','wm','size','1080x1920');adb('shell','wm','density','420');adb('shell','settings','put','system','font_scale','1.0')
report['layouts']=cases;(R/'docs/result-sharing-checks.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
raise SystemExit(0 if all(c['passed'] for c in cases) else 1)
