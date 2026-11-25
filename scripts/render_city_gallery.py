#!/usr/bin/env python3
"""Review sheet of ten city styles, cropped from real, physics-earned app captures."""
import json,os,subprocess
from pathlib import Path
R=Path(__file__).resolve().parents[1];tmp=R/'.local/city-gallery';tmp.mkdir(parents=True,exist_ok=True)
os.environ.setdefault('XDG_CACHE_HOME',str(tmp/'cache'))
font=Path(os.environ.get('STORE_FONT_BOLD','/System/Library/Fonts/Supplemental/Arial Bold.ttf'))
themes=['Старый город','Вдоль реки','Зелёные пригороды','Торговый квартал','У морского порта','Огни большого города','Университетский район','Горный городок','Район мастерских','Осенние бульвары']
def magick(*args):subprocess.run(['magick',*map(str,args)],check=True)
manifest=[];tiles=[]
for index,title in enumerate(themes):
 source=R/'store/raw/city-themes'/f'{index:02}.png';crop=tmp/f'{index}-crop.png';tile=tmp/f'{index}-tile.png'
 magick(source,'-crop','976x800+52+900','+repage','-resize','232x190',crop)
 magick('-size','240x250','xc:#F3F6F8',crop,'-geometry','+4+4','-composite','-font',font,'-pointsize','10','-fill','#087F6D','-annotate','+8+212',f'КВАРТАЛ {index+1}',
   '-pointsize','14' if len(title)<24 else '12','-fill','#172F40','-annotate','+8+233',title,tile)
 tiles.append(tile);manifest.append({'source':str(source.relative_to(R)),'crop':[52,900,976,800],'district':index,'theme':title})
magick('montage',*tiles,'-tile','5x2','-geometry','+4+4','-background','#DDE5EA',R/'store/city-gallery.jpg')
(R/'store/city-gallery-sources.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
print('Rendered ten actual district-map crops; source manifest recorded.')
