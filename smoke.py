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
            if label.lower() in text.lower() and node.get('package')=='tech.gulp.nova.auroracompact':
                if tap:
                    x,y,r,b=map(int,re.findall(r'\d+',node.get('bounds')))
                    if x>=r or y>=b:continue
                    adb('shell','input','tap',str((x+r)//2),str((y+b)//2))
                print('::notice::Verified '+label,flush=True)
                return
    fail(label+' missing: '+str(labels)+' '+adb('logcat','-b','crash','-d')[-600:])

try:
    adb('install','-g','NovaAI-Compact.apk')
    adb('shell','am','start','-W','-n','tech.gulp.nova.auroracompact/tech.gulp.coder.Main')
except subprocess.CalledProcessError as e:fail(e.output)
wait_for('Позже',True)
wait_for('Lite · 1,5',True)
wait_for('Что создадим')
wait_for('Облачный запрос',True)
wait_for('openrouter/free')
wait_for('Назад',True)
wait_for('Спросите NovaAI',True)
adb('shell','input','text','who%sare%syou')
wait_for('Отправить',True)
wait_for('Я NovaAI.')
wait_for('Сменить тему',True)
wait_for('Я NovaAI.')
wait_for('Новый чат',True)
wait_for('Что создадим')
wait_for('История чатов',True)
wait_for('who are you',True)
wait_for('Я NovaAI.')
adb('shell','input','keyevent','KEYCODE_HOME')
adb('shell','am','start','-W','-n','tech.gulp.nova.auroracompact/tech.gulp.coder.Main')
wait_for('Я NovaAI.')
