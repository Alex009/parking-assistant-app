#!/usr/bin/env python3
"""Compose Play artwork around unmodified captures of the running app (ImageMagick)."""
import json, os, shutil, subprocess
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
TMP=ROOT/'.local/store-render'; TMP.mkdir(parents=True,exist_ok=True)
os.environ.setdefault('XDG_CACHE_HOME', str(TMP/'cache'))
FONT=Path('/System/Library/Fonts/Supplemental/Arial.ttf')
BOLD=Path('/System/Library/Fonts/Supplemental/Arial Bold.ttf')
if not FONT.exists():
    import os
    FONT=Path(os.environ['STORE_FONT']); BOLD=Path(os.environ.get('STORE_FONT_BOLD',str(FONT)))
def run(*args): subprocess.run([str(x) for x in args],check=True)
def magick(*args): run('magick',*args)
def fit(text,size,width):
    while size>20:
        result=subprocess.check_output(['magick','-font',str(BOLD),'-pointsize',str(size),'label:'+text,'-format','%w','info:'])
        if int(result)<=width: break
        size-=2
    return size
COPY={
'en-US':[
('01-home','Your journey.\nA growing city.','Explore colorful districts, ten stops at a time.'),
('02-guided','See the wheel.\nUnderstand the turn.','Full turns, tire angles and easy pedals.'),
('03-editor','Your parking spot.\nYour rehearsal.','Move cars, walls and the space. Set dimensions.'),
('04-plan','Find one way in.\nWatch it first.','Try a maneuver in your approximate layout.'),
('05-success','Your first park.\nYour first win.','Earn stars. Build experience. Try again.'),
('06-progress','Small steps.\nVisible progress.','Completed stops, stars and practice history.'),
('07-checkpoint','A whole block.\nYou did it!','A checkpoint reveals ten new challenges.'),
('08-journal','A city full\nof your progress.','Open the atlas. Revisit every district.')],
'ru-RU':[
('01-home','Твой путь.\nТвой растущий город.','Разные районы. По десять остановок за раз.'),
('02-guided','Видишь руль —\nпонимаешь поворот.','Обороты, положение колёс и удобные педали.'),
('03-editor','Твоё место.\nТвоя репетиция.','Расставь машины и препятствия. Задай размеры.'),
('04-plan','Найди вариант.\nСначала посмотри.','Попробуй манёвр в своей примерной схеме.'),
('05-success','Первая парковка —\nпервая победа.','Зарабатывай звёзды и опыт. Пробуй ещё.'),
('06-progress','Маленькие шаги.\nЗаметный прогресс.','Пройденные задачи, звёзды и история практики.'),
('07-checkpoint','Целый квартал.\nТы справился!','На чекпоинте откроются десять новых задач.'),
('08-journal','Город твоих\nдостижений.','Открывай атлас. Возвращайся в пройденные районы.')]
}
manifest=[]
for locale,items in COPY.items():
    images=ROOT/'store/listings'/locale/'images'; shots=images/'phoneScreenshots'; shots.mkdir(parents=True,exist_ok=True)
    for previous in shots.glob('*.png'): previous.unlink()
    shutil.copy2(ROOT/'store/graphics/icon-512.png',images/'icon.png')
    for i,(name,title,subtitle) in enumerate(items):
        raw=ROOT/'store/raw'/locale/(name+'.png')
        if not raw.exists():
            if name!='07-contact': raise FileNotFoundError(raw)
            continue
        screen=TMP/(locale+'-'+name+'.png')
        magick(raw,'-resize','820x1458!','(', '-size','820x1458','xc:none','-fill','white','-draw','roundrectangle 0,0 819,1457 28,28',')',
            '-alpha','off','-compose','CopyOpacity','-composite',screen)
        dark=i==0; background='#172F40' if dark else '#F3F6F8'; ink='#F3F6F8' if dark else '#172F40'; muted='#BBD0DA' if dark else '#617584'
        out=shots/(name+'.png')
        magick('-size','1080x1920','xc:'+background,
            '-font',BOLD,'-pointsize','27','-fill','#5CE0BB' if dark else '#087F6D','-annotate','+70+78','PARKING COACH',
            '-font',BOLD,'-pointsize',str(fit(title,72,940)),'-fill',ink,'-interline-spacing','8','-annotate','+70+175',title,
            '-font',FONT,'-pointsize',str(fit(subtitle,30,940)),'-fill',muted,'-annotate','+70+318',subtitle,
            '-fill','#0B202C','-draw','roundrectangle 114,362 966,1854 44,44',screen,'-geometry','+130+380','-compose','Over','-composite',
            '-alpha','off',out)
        manifest.append({'locale':locale,'asset':str(out.relative_to(ROOT)),'source':str(raw.relative_to(ROOT)),'alt':title.replace('\n',' ')+' '+subtitle})
    raw=ROOT/'store/raw'/locale/'02-guided.png'; crop=TMP/(locale+'-map.png')
    a,b,c,d=json.loads((ROOT/'store/raw'/locale/'map-bounds.json').read_text())
    magick(raw,'-crop',f'{c-a}x{d-b}+{a}+{b}','+repage','-resize','440x284!', '(', '-size','440x284','xc:none','-fill','white','-draw','roundrectangle 0,0 439,283 28,28',')','-alpha','off','-compose','CopyOpacity','-composite',crop)
    title='Parking makes\nsense.' if locale=='en-US' else 'Парковка\nстанет понятнее.'
    sub='See the path. Try it yourself.' if locale=='en-US' else 'Увидь траекторию. Попробуй сам.'
    badge='Steering · Trajectory · Practice' if locale=='en-US' else 'Руль · Траектория · Практика'
    magick('-size','1024x500','xc:#172F40','-fill','#5CE0BB','-font',BOLD,'-pointsize','20','-annotate','+48+65','PARKING COACH',
        '-fill','#F3F6F8','-pointsize',str(fit(title,58,480)),'-interline-spacing','6','-annotate','+48+170',title,
        '-font',FONT,'-pointsize','23','-fill','#BCD0DB','-annotate','+48+310',sub,
        '-fill','#5CE0BB','-pointsize','21','-annotate','+48+427',badge,
        crop,'-geometry','+550+115','-compose','Over','-composite','-alpha','off',images/'featureGraphic.png')
(ROOT/'store/asset-manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
# A review sheet only; individual files above are the upload assets.
magick('montage',*[ROOT/entry['asset'] for entry in manifest],'-thumbnail','216x384','-tile','8x','-geometry','+10+10','-background','#DDE5EA',ROOT/'store/preview.jpg')
print(f'Rendered {len(manifest)} screenshots, two feature graphics and two icons.')
