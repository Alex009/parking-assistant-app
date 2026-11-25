#!/usr/bin/env python3
"""Make a silent landscape promo from an actual emulator screen recording."""
import subprocess
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
TMP=ROOT/'.local/store-render'; TMP.mkdir(parents=True,exist_ok=True)
for locale in ('en-US','ru-RU'):
    en=locale=='en-US'
    title=TMP/(locale+'-video-title.txt'); title.write_text('Know when to\nturn the wheel.' if en else 'Пойми, когда\nкрутить руль.')
    subtitle=TMP/(locale+'-video-subtitle.txt'); subtitle.write_text('Watch the maneuver. Try it yourself.\nWheel position, turning points and pedals.' if en else 'Посмотри манёвр. Попробуй сам.\nПоложение руля, точки поворота и педали.')
    note=TMP/(locale+'-video-note.txt'); note.write_text('Recorded in the app · slowed for clarity' if en else 'Запись приложения · замедлено для наглядности')
    filters=("[0:v]setpts=2.2*PTS,fps=30,scale=-2:660,setsar=1[phone];color=c=0x172F40:s=1280x720:r=30[bg];"
        "[bg][phone]overlay=x=850:y=30:shortest=1,"
        "drawtext=fontfile='/System/Library/Fonts/Supplemental/Arial Bold.ttf':text='PARKING COACH':fontcolor=0x5CE0BB:fontsize=27:x=64:y=84,"
        f"drawtext=fontfile='/System/Library/Fonts/Supplemental/Arial Bold.ttf':textfile='{title}':fontcolor=0xF3F6F8:fontsize=61:line_spacing=14:x=64:y=212,"
        f"drawtext=fontfile='/System/Library/Fonts/Supplemental/Arial.ttf':textfile='{subtitle}':fontcolor=0xBCD0DB:fontsize=25:line_spacing=14:x=64:y=430,"
        f"drawtext=fontfile='/System/Library/Fonts/Supplemental/Arial.ttf':textfile='{note}':fontcolor=0xBCD0DB:fontsize=17:x=64:y=640[out]")
    target=ROOT/'store/listings'/locale/'promo-1280x720.mp4'
    subprocess.run(['ffmpeg','-y','-v','error','-i',str(ROOT/'store/raw/demo.mp4'),'-filter_complex',filters,'-map','[out]',
        '-an','-c:v','libx264','-preset','medium','-crf','20','-pix_fmt','yuv420p','-movflags','+faststart',str(target)],check=True)
print('Rendered two 1280×720 silent promo videos from actual gameplay.')
