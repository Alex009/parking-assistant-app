#!/usr/bin/env python3
"""Run actual Compose text-layout checks on the dedicated emulator, not OCR guesses."""
import argparse,json,subprocess
from pathlib import Path
R=Path(__file__).resolve().parents[1];A=['adb','-s','emulator-5554'];P='dev.icerock.parking.assistant'
p=argparse.ArgumentParser();p.add_argument('--navigation-only',action='store_true');p.add_argument('--driving-only',action='store_true');p.add_argument('--probe',action='store_true');p.add_argument('--retry-failed',action='store_true');args=p.parse_args()
configs=[('small',960,1704,1),('small-font',960,1704,1.3),('large-font',960,1704,2),('landscape',1920,1080,1.3)]
if args.probe:configs=[configs[2]]
out=R/'store/raw/text-fit';out.mkdir(parents=True,exist_ok=True);report=[]
report_path=R/('docs/navigation-checks.json'if args.navigation_only else'docs/driving-layout-checks.json'if args.driving_only else'docs/text-fit-checks.json')
failed=set()
if args.retry_failed:
 previous=json.loads(report_path.read_text())
 failed={(x['phone'],x['language'],x['page'])for x in previous if not x['passed']}
 report=[x for x in previous if x['passed']]
def adb(*a):return subprocess.check_output(A+list(a))
if not args.retry_failed and not args.navigation_only and not args.driving_only:
 fixture=adb('shell','am','instrument','-w','-r','-e','cityChapters','10','-e','class','ru.alex009.apps.parking.assistant.JourneyDeviceTest',P+'.test/androidx.test.runner.AndroidJUnitRunner').decode()
 assert 'OK (1 test)'in fixture,fixture
try:
 for name,w,h,font in configs:
  adb('shell','wm','size',f'{w}x{h}');adb('shell','wm','density','480');adb('shell','settings','put','system','font_scale',str(font))
  for language in (['ru']if args.probe else['ru','en']):
   for page in (['navigation']if args.navigation_only else ['driving','hints','driving-options','demo']if args.driving_only else ['learn','custom','progress','driving']+(['settings','dimensions','checkpoint','demo']if name=='large-font'and not args.probe else [])):
    if args.retry_failed and (name,language,page)not in failed:continue
    key=f'{name}-{language}-{page}'
    result=adb('shell','am','instrument','-w','-r','-e','language',language,'-e','page',page,'-e','capture','true','-e','class','ru.alex009.apps.parking.assistant.TextFitDeviceTest',P+'.test/androidx.test.runner.AndroidJUnitRunner').decode()
    (out/f'{key}.txt').write_text(result)
    (out/f'{key}.png').write_bytes(adb('exec-out','run-as',P,'cat','cache/text-fit.png'))
    passed='OK (1 test)'in result
    report.append({'phone':name,'dp':[w/3,h/3],'fontScale':font,'language':language,'page':page,'passed':passed,'screenshot':str((out/f'{key}.png').relative_to(R))})
    print(('PASS 'if passed else'FAIL ')+key,flush=True)
    if not passed:print(next((x for x in result.splitlines()if 'AssertionError:'in x),result[-500:]),flush=True)
finally:
 adb('shell','wm','size','1080x1920');adb('shell','wm','density','420');adb('shell','settings','put','system','font_scale','1.0')
report_path.write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
raise SystemExit(0 if all(x['passed']for x in report)else 1)
