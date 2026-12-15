"""Exercise the published compact APK on an Android emulator with an x86-64 CPU."""
import re, subprocess, time, xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(['adb',*args],text=True,stderr=subprocess.STDOUT)

def fail(msg):
    print('::error::'+msg[:1500].replace('\n',' '),flush=True)
    raise SystemExit(1)

def wait_for(label,tap=False):
    labels=[]
    for _ in range(7):
        time.sleep(1)
        try:
            adb('shell','uiautomator','dump','/sdcard/nova.xml')
            root=ET.fromstring(adb('exec-out','cat','/sdcard/nova.xml'))
        except (ET.ParseError,subprocess.CalledProcessError):continue
        labels=[]
        for node in root.iter('node'):
            text=node.get('text') or node.get('content-desc') or ''
            if text:labels.append(text)
            if label in text and node.get('package')=='tech.gulp.nova.pro8compact':
                if tap:
                    x,y,r,b=map(int,re.findall(r'\d+',node.get('bounds')))
                    if x>=r or y>=b:continue
                    adb('shell','input','tap',str((x+r)//2),str((y+b)//2))
                print('::notice::Verified '+label,flush=True)
                return
    fail(label+' missing: '+str(labels)+' '+adb('logcat','-b','crash','-d')[-600:])

try:
    adb('install','NovaAI-Compact.apk')
    adb('shell','am','start','-W','-n','tech.gulp.nova.pro8compact/tech.gulp.coder.Main')
except subprocess.CalledProcessError as e:fail(e.output)
wait_for('Скачать Pro',True)
wait_for('Загрузить',True)
wait_for('Загрузка Pro')
wait_for('Остановить',True)
wait_for('Пауза')
wait_for('NovaAI Lite',True)
wait_for('Продолжить загрузку Pro')
wait_for('Lite · 1,5',True)
wait_for('Чем могу помочь')
wait_for('Создать игру',True)
wait_for('Играть',True)
wait_for('Заново')
wait_for('На весь экран',True)
wait_for('Выйти из полного экрана',True)
wait_for('Закрыть',True)
