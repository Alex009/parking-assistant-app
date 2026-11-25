#!/usr/bin/env python3
"""Package review artifacts, reproducible sources and Play assets; exclude private keys."""
import hashlib,json,re,shutil,subprocess,zipfile
from pathlib import Path
R=Path(__file__).resolve().parents[1]
build=(R/'composeApp/build.gradle.kts').read_text()
version=re.search(r'versionName = "([^"]+)"',build).group(1)
code=int(re.search(r'versionCode = (\d+)',build).group(1))
out=R/'release';out.mkdir(exist_ok=True)
bundle=R/'composeApp/build/outputs/bundle/release/composeApp-release.aab'
with zipfile.ZipFile(bundle)as z:signed=any(n.startswith('META-INF/')and n.endswith(('.RSA','.DSA','.EC'))for n in z.namelist())
artifacts={f'parking-coach-{version}-review.apk':R/'composeApp/build/outputs/apk/debug/composeApp-debug.apk',
 f'parking-coach-{version}-{"release" if signed else "unsigned"}.aab':bundle}
for name,source in artifacts.items():shutil.copy2(source,out/name)
manifest={'version':version,'versionCode':code,'applicationId':'dev.icerock.parking.assistant','preparedOn':'2026-11-25',
 'releaseSigning':('signed; verify certificate against Play Console' if signed else 'unsigned — requires the existing upload key'),'reviewSigning':'development key, test device/emulator only',
 'artifacts':{name:{'bytes':(out/name).stat().st_size,'sha256':hashlib.sha256((out/name).read_bytes()).hexdigest()}for name in artifacts}}
manifestPath=out/f'parking-coach-{version}-manifest.json';manifestPath.write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
files=subprocess.check_output(['git','ls-files','--cached','--others','--exclude-standard','-z'],cwd=R).decode().split('\0')
archive=out/f'parking-coach-{version}-release.zip'
with zipfile.ZipFile(archive,'w',zipfile.ZIP_DEFLATED)as z:
 for name in artifacts:z.write(out/name,'release/'+name)
 z.write(manifestPath,'release/'+manifestPath.name)
 for relative in sorted(set(files)):
  p=R/relative
  if not relative or not p.is_file() or p.suffix in('.jks','.keystore','.apk','.aab','.pyc') or p.name in('signing.txt','local.properties') or p.name.startswith('.env'):continue
  if any(part.startswith('.')for part in Path(relative).parts) and relative!='.gitignore':continue
  z.write(p,relative)
 raw={x['source']for x in json.loads((R/'store/asset-manifest.json').read_text())}
 raw.update(f'store/raw/{locale}/map-bounds.json'for locale in('en-US','ru-RU'))
 raw.add('store/raw/demo.mp4')
 gallery=R/'store/city-gallery-sources.json'
 if gallery.exists():raw.update(x['source']for x in json.loads(gallery.read_text()))
 raw.update(str(p.relative_to(R))for p in(R/'store/raw/layout-checks').glob('*.png'))
 raw.update(str(p.relative_to(R))for p in(R/'store/raw/text-fit').glob('*.png'))
 for path in sorted(raw):z.write(R/path,path)
with zipfile.ZipFile(archive)as z:
 assert z.testzip()is None
 assert not any(n.endswith(('.jks','.keystore','.pyc'))for n in z.namelist())
print(archive)
print('Archive integrity and private-key exclusion verified.')
