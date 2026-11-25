#!/usr/bin/env python3
"""Record the actual current Android demonstration on a dedicated emulator."""
import re,subprocess,time,xml.etree.ElementTree as ET
from pathlib import Path
R=Path(__file__).resolve().parents[1];A=['adb','-s','emulator-5554'];P='dev.icerock.parking.assistant'
subprocess.run(A+['shell','am','force-stop',P],check=True)
subprocess.run(A+['shell','am','start','-W','-n',P+'/ru.alex009.apps.parking.assistant.MainActivity','--es','language','en','--es','lesson','route1-1'],check=True,stdout=subprocess.DEVNULL)
time.sleep(.5)
subprocess.run(A+['shell','uiautomator','dump','/sdcard/record-ui.xml'],check=True,stdout=subprocess.DEVNULL)
root=ET.fromstring(subprocess.check_output(A+['shell','cat','/sdcard/record-ui.xml']))
n=next(n for n in root.iter('node') if n.get('text')=='Show me');a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')))
process=subprocess.Popen(A+['shell','screenrecord','--time-limit','12','--bit-rate','4000000','/sdcard/parking-v3.mp4'])
time.sleep(1);subprocess.run(A+['shell','input','tap',str((a+c)//2),str((b+d)//2)],check=True)
process.wait(timeout=25)
subprocess.run(A+['pull','/sdcard/parking-v3.mp4',str(R/'store/raw/demo.mp4')],check=True)
