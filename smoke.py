"""Exercise the published compact APK on an Android emulator with an x86-64 CPU."""
import re, subprocess, time, xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(['adb',*args],text=True,stderr=subprocess.STDOUT)

def fail(msg):
    print('::error::'+msg[:1500].replace('\n',' '),flush=True)
    raise SystemExit(1)

def wait_for(label,tap=False,package='tech.gulp.nova.artcompact'):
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
            if label.lower() in text.lower() and (package is None or node.get('package')==package):
                if tap:
                    x,y,r,b=map(int,re.findall(r'\d+',node.get('bounds')))
                    if x>=r or y>=b:continue
                    adb('shell','input','tap',str((x+r)//2),str((y+b)//2))
                print('::notice::Verified '+label,flush=True)
                return
    fail(label+' missing: '+str(labels)+' '+adb('logcat','-b','crash','-d')[-600:])

try:
    adb('install','-g','NovaAI-Studio.apk')
    adb('shell','am','start','-W','-n','tech.gulp.nova.artcompact/tech.gulp.coder.Main')
except subprocess.CalledProcessError as e:fail(e.output)
wait_for('Позже',True)
wait_for('Закрыть',True)
wait_for('Что создадим')
wait_for('Мои приложения',True)
wait_for("Фото и текстуры",True)
wait_for("Камень",True)
wait_for("32 × 32")
wait_for("64",True)
wait_for("64 × 64")
wait_for("Закрыть",True)
wait_for('Пример  ·  Змейка',True)
wait_for('Собрать APK',True)
wait_for('Save',True,None)
time.sleep(2)
import hashlib
pkg='app.nova.p'+hashlib.sha256('Змейка'.encode()).hexdigest()[:16]
try:
    adb('pull','/sdcard/Download/Змейка.apk','Export.apk')
    adb('install','Export.apk')
    adb('shell','am','start','-W','-n',pkg+'/nova.player.WebApp')
except subprocess.CalledProcessError as e:fail(e.output)
wait_for('Играть',True,pkg)
wait_for('Заново',False,pkg)
