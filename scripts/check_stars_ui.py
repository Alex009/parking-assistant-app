#!/usr/bin/env python3
"""Check all parking ratings and visible result stars at phone sizes and font scales."""
import json,subprocess
from pathlib import Path
R=Path(__file__).resolve().parents[1];A=['adb','-s','emulator-5554'];P='dev.icerock.parking.assistant'
out=R/'store/raw/stars';out.mkdir(parents=True,exist_ok=True);report=[]
def adb(*args):return subprocess.check_output(A+list(args))
try:
 for name,w,h,font in [('small',960,1704,1),('large-font',960,1704,2),('landscape',1920,1080,1.3)]:
  adb('shell','wm','size',f'{w}x{h}');adb('shell','wm','density','480');adb('shell','settings','put','system','font_scale',str(font))
  for language in ['ru','en']:
   for contacts in [0,1,2]:
    key=f'{name}-{language}-{contacts}-contacts'
    result=adb('shell','am','instrument','-w','-r','-e','language',language,'-e','page','completion','-e','contacts',str(contacts),'-e','capture','true','-e','class','ru.alex009.apps.parking.assistant.TextFitDeviceTest',P+'.test/androidx.test.runner.AndroidJUnitRunner').decode()
    (out/f'{key}.txt').write_text(result)
    (out/f'{key}.png').write_bytes(adb('exec-out','run-as',P,'cat','cache/text-fit.png'))
    passed='OK (1 test)' in result
    report.append({'configuration':name,'fontScale':font,'language':language,'contacts':contacts,'stars':3-contacts,'passed':passed,'screenshot':str((out/f'{key}.png').relative_to(R))})
    print(('PASS ' if passed else 'FAIL ')+key,flush=True)
    if not passed:print(result,flush=True)
finally:
 adb('shell','wm','size','1080x1920');adb('shell','wm','density','420');adb('shell','settings','put','system','font_scale','1.0')
(R/'docs/stars-ui-checks.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
raise SystemExit(0 if all(r['passed'] for r in report) else 1)
