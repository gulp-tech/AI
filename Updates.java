package tech.gulp.coder;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.widget.*;

final class Updates {
    static final String REPO="gulp-tech/AI";
    static final String BASE="https://github.com/"+REPO+"/releases/download/";
    static final String STABLE="tech.gulp.nova.stable";
    static boolean checking,downloading;
    final String url,digest,title;
    final long code,size;
    Updates(JSONObject release)throws Exception{
        String tag=release.getString("tag_name");
        if(!tag.matches("android-[1-9][0-9]{0,8}")||release.optBoolean("prerelease")||release.optBoolean("draft"))throw new IOException();
        code=Long.parseLong(tag.substring(8));url=BASE+tag+"/NovaAI.apk";
        title=release.optString("name",tag);
        JSONArray assets=release.getJSONArray("assets");
        for(int i=0;i<assets.length();i++){
            JSONObject a=assets.getJSONObject(i);
            if(!url.equals(a.optString("browser_download_url")))continue;
            size=a.getLong("size");digest=a.getString("digest");
            if(size<=0||size>100*1024*1024||!digest.matches("sha256:[0-9a-f]{64}"))throw new IOException();
            return;
        }
        throw new IOException();
    }
    static void menu(Main h){
        boolean enabled=h.store.getBoolean("updates",true);
        String version="";
        try{version=h.getPackageManager().getPackageInfo(h.getPackageName(),0).versionName;}catch(Exception ignored){}
        new Sheet.Builder(h).setTitle("Обновления NovaAI").setMessage("Версия "+version+" · GitHub / gulp-tech/AI\n\nПри включённой автопроверке ищем обновления при запуске раз в сутки. Чаты и файлы не отправляются. Скачивание и установка только с вашего согласия.")
            .setPositiveButton("Проверить сейчас",(d,i)->check(h,true))
            .setNeutralButton(enabled?"Отключить автопроверку":"Включить автопроверку",(d,i)->{
                h.store.edit().putBoolean("updates",!enabled).apply();if(!enabled)check(h,true);else h.notice("Автопроверка выключена");
            }).setNegativeButton("Назад",null).show();
    }
    static HttpURLConnection connect(String url)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(30000);c.setRequestProperty("User-Agent","NovaAI-Android");return c;
    }
    static Updates latest()throws Exception{
        HttpURLConnection c=connect("https://api.github.com/repos/"+REPO+"/releases/latest");
        try{
            if(c.getResponseCode()!=200)throw new IOException();
            try(InputStream in=c.getInputStream()){return new Updates(new JSONObject(new String(Art.read(in),"UTF-8")));}
        }finally{c.disconnect();}
    }
    static void check(Main h,boolean manual){
        long age=System.currentTimeMillis()-h.store.getLong("checked",0);
        if(!manual&&(!h.store.getBoolean("updates",true)||(age>=0&&age<86400000L)))return;
        if(checking||downloading){if(manual)h.notice("Проверка или загрузка уже идёт");return;}
        checking=true;if(manual)h.notice("Проверяю выпуски на GitHub…");
        new Thread(()->{
            try{
                Updates u=latest();long installed=h.getPackageManager().getPackageInfo(h.getPackageName(),0).getLongVersionCode();
                h.runOnUiThread(()->{
                    checking=false;if(h.isFinishing()||h.isDestroyed())return;
                    h.store.edit().putLong("checked",System.currentTimeMillis()).apply();
                    if(u.code<=installed){if(manual)h.notice("Установлена актуальная версия");return;}
                    String note=STABLE.equals(h.getPackageName())?"Обновление поверх текущей версии.":"Первая стабильная версия установится отдельно. Чаты и модели Preview не переносятся.";
                    new Sheet.Builder(h).setTitle(u.title).setMessage(String.format(Locale.getDefault(),"%.1f МБ · сборка %d\n\n%s",u.size/1e6,u.code,note))
                        .setPositiveButton("Скачать обновление",(d,i)->u.download(h)).setNegativeButton("Позже",null).show();
                });
            }catch(Exception e){h.runOnUiThread(()->{checking=false;if(manual)h.notice("Не удалось проверить выпуски GitHub. Попробуйте позже.");});}
        }).start();
    }
    void download(Main h){
        if(downloading)return;downloading=true;
        TextView progress=h.label("Подключаюсь к GitHub…",16,h.WHITE);
        Sheet sheet=new Sheet.Builder(h).setTitle("Загрузка NovaAI").setView(progress).setNegativeButton("Скрыть",null).create();sheet.show();
        new Thread(()->{
            File dir=new File(h.getCacheDir(),"preview");dir.mkdirs();File target=new File(dir,UUID.randomUUID()+".apk");
            try{
                fetch(target,pct->h.runOnUiThread(()->progress.setText("Получено "+pct+" %")));
                verify(h,target);
                h.runOnUiThread(()->{
                    downloading=false;if(h.isDestroyed()||h.isFinishing())return;sheet.dismiss();
                    offerInstall(h,target);
                });
            }catch(Exception e){target.delete();h.runOnUiThread(()->{downloading=false;if(!h.isDestroyed()){sheet.dismiss();h.notice("Не удалось загрузить или проверить APK. Установка отменена.");}});}
        }).start();
    }
    void fetch(File target,java.util.function.IntConsumer progress)throws Exception{
        String next=url;
        for(int i=0;i<4;i++){
            HttpURLConnection c=connect(next);
            try{
                int status=c.getResponseCode();
                if(status==302||status==301||status==307||status==308){
                    URL redirect=new URL(c.getHeaderField("Location"));
                    if(!"https".equals(redirect.getProtocol())||!redirect.getHost().endsWith(".githubusercontent.com"))throw new IOException();
                    next=redirect.toString();continue;
                }
                if(status!=200)throw new IOException();
                MessageDigest sha=MessageDigest.getInstance("SHA-256");long total=0;int last=-1;
                try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(target)){
                    byte[] b=new byte[65536];int n;
                    while((n=in.read(b))!=-1){
                        total+=n;if(total>size)throw new IOException();sha.update(b,0,n);out.write(b,0,n);
                        int pct=(int)(total*100/size);if(pct!=last){last=pct;progress.accept(pct);}
                    }
                }
                String hex=String.format(Locale.ROOT,"%064x",new java.math.BigInteger(1,sha.digest()));
                if(total!=size||!digest.equals("sha256:"+hex))throw new IOException();return;
            }finally{c.disconnect();}
        }
        throw new IOException();
    }
    void verify(Main h,File file)throws Exception{
        PackageManager pm=h.getPackageManager();int flags=PackageManager.GET_SIGNING_CERTIFICATES;
        PackageInfo apk=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
        if(apk==null||!STABLE.equals(apk.packageName)||apk.getLongVersionCode()!=code||apk.signingInfo==null)throw new IOException();
        if(STABLE.equals(h.getPackageName())&&!Arrays.equals(apk.signingInfo.getApkContentsSigners(),pm.getPackageInfo(STABLE,flags).signingInfo.getApkContentsSigners()))throw new IOException();
    }
    static void offerInstall(Main h,File file){
        new Sheet.Builder(h).setTitle("Обновление готово").setMessage("Файл проверен. Подтвердите установку в Android.")
            .setPositiveButton("Установить",(d,i)->{
                Uri apk=Uri.parse("content://"+h.getPackageName()+".preview/"+file.getName());
                try{h.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(apk,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
                catch(Exception e){h.notice("Не удалось открыть установщик Android");}
            }).setNegativeButton("Отмена",(d,i)->file.delete()).show();
    }
}
