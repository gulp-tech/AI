"""Exercise the published compact APK on an Android emulator with an x86-64 CPU."""
import re, subprocess, time, xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(['adb',*args],text=True,stderr=subprocess.STDOUT)

def fail(msg):
    print('::error::'+msg[:1500].replace('\n',' '),flush=True)
    raise SystemExit(1)

def wait_for(label,tap=False,package='tech.gulp.nova.sheetcompact'):
    labels=[]
    for _ in range(7):
        time.sleep(1)
        try:
            adb('shell','uiautomator','dump','/sdcard/nova.xml')
            root=ET.fromstring(adb('exec-out','cat','/sdcard/nova.xml'))
        except (ET.ParseError,subprocess.CalledProcessError):continue
        labels=[]
        for node in root.iter('node'):
            text=node.get('text') or node.get('content-desc') or node.get('hint') or ''
            if text:labels.append(text)
            if label.lower() in text.lower() and (package is None or node.get('package')==package):
                if tap:
                    x,y,r,b=map(int,re.findall(r'\d+',node.get('bounds')))
                    if x>=r or y>=b:continue
                    adb('shell','input','tap',str((x+r)//2),str((y+b)//2))
                print('::notice::Verified '+label,flush=True)
                return
    if label in ("Позже","Закрыть") and "Что создадим?" in labels:return
    fail(label+' missing: '+str(labels)+' '+adb('logcat','-b','crash','-d')[-600:])

try:
    adb('install','-g','NovaAI-Studio.apk')
    adb('shell','am','start','-W','-n','tech.gulp.nova.sheetcompact/tech.gulp.coder.Main')
except subprocess.CalledProcessError as e:fail(e.output)
wait_for('Позже',True)
wait_for('Закрыть',True)
wait_for('Что создадим')
wait_for('NovaAI Lite',True)
wait_for('Обновления NovaAI',True)
wait_for('Включить автопроверку')
wait_for('Назад',True)
wait_for('Сменить тему',True)
wait_for('NovaAI Lite',True)
wait_for('Закрыть',True)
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
wait_for("Собрать APK")
for _ in range(20):
    if adb("shell","stat","-c","%s","/sdcard/Download/Змейка.apk").strip() not in ("0",""):break
    time.sleep(1)
import hashlib
pkg='app.nova.p'+hashlib.sha256('Змейка'.encode()).hexdigest()[:16]
try:
    adb('pull','/sdcard/Download/Змейка.apk','Export.apk')
    adb('install','Export.apk')
    adb('shell','am','start','-W','-n',pkg+'/nova.player.WebApp')
except subprocess.CalledProcessError as e:fail(e.output)
wait_for('Играть',True,pkg)
wait_for('Заново',False,pkg)

adb("shell","am","force-stop","tech.gulp.nova.sheetcompact")
adb('shell','am','start','-W','-n','tech.gulp.nova.sheetcompact/tech.gulp.coder.Main')
wait_for('Мои приложения',True)
wait_for("Видеомонтаж",True)
import imageio_ffmpeg
ffmpeg=imageio_ffmpeg.get_ffmpeg_exe()
subprocess.check_call([ffmpeg,'-loglevel','error','-f','lavfi','-i','testsrc2=size=320x240:rate=25','-f','lavfi','-i','sine=frequency=1000','-t','4','-c:v','libx264','-bf','0','-g','25','-c:a','aac','test.mp4'])
adb('push','test.mp4','/sdcard/Download/test.mp4')
adb('shell','am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/test.mp4')
wait_for('Открыть видео',True)
wait_for("Show roots",True,None)
wait_for("Downloads",True,None)
wait_for('test',True,None)
wait_for('кадров проверено: 16')
wait_for('Конец, секунд',True)
adb('shell','input','text','2')
adb('shell','input','keyevent','4')
wait_for('Убрать звук',True)
wait_for('Экспорт MP4',True)
wait_for('Save',True,None)
wait_for('Готово · начало')
adb('pull','/sdcard/Download/Nova-clip.mp4','clip.mp4')
metadata=subprocess.run([ffmpeg,'-i','clip.mp4','-f','null','-'],capture_output=True,text=True,check=True).stderr
assert 'Duration: 00:00:02.' in metadata and 'Audio:' not in metadata and 'Video: h264' in metadata,metadata
wait_for('Закрыть',True)
