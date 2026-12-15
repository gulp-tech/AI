package tech.gulp.coder;

import java.io.*;
import java.net.*;
import org.json.*;
import android.content.*;
import android.net.Uri;

final class Updates {
    static final String REPO="gulp-tech/NovaAI-Updates";
    static final String BASE="https://github.com/"+REPO+"/releases/download/";
    static boolean checking;
    static void menu(Main h){
        boolean enabled=h.store.getBoolean("updates",false);
        new Sheet.Builder(h).setTitle("Обновления NovaAI").setMessage("Версия 1.4 · GitHub / NovaAI-Updates\n\nПри включении проверяем новые версии при запуске, не чаще раза в сутки. Чаты и файлы не отправляются. Установка только с вашего согласия.")
            .setPositiveButton("Проверить сейчас",(d,i)->check(h,true))
            .setNeutralButton(enabled?"Отключить автопроверку":"Включить автопроверку",(d,i)->{
                h.store.edit().putBoolean("updates",!enabled).apply();if(!enabled)check(h,true);else h.notice("Автопроверка выключена");
            }).setNegativeButton("Назад",null).show();
    }
    static String latest(long installed)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.github.com/repos/"+REPO+"/releases/latest").openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","NovaAI-Android");
        try{
            if(c.getResponseCode()==404)throw new FileNotFoundException();
            if(c.getResponseCode()!=200)throw new IOException();
            try(InputStream in=c.getInputStream()){
                JSONObject data=new JSONObject(new String(Art.read(in),"UTF-8"));String tag=data.getString("tag_name");
                if(!tag.matches("android-[1-9][0-9]{0,8}"))throw new IOException();
                JSONArray assets=data.getJSONArray("assets");
                for(int i=0;i<assets.length();i++){
                    JSONObject a=assets.getJSONObject(i);
                    if((BASE+tag+"/NovaAI.apk").equals(a.optString("browser_download_url"))&&a.optLong("size")>0)
                        return Long.parseLong(tag.substring(8))>installed?tag:"";
                }
                throw new IOException();
            }
        }finally{c.disconnect();}
    }
    static void check(Main h,boolean manual){
        if(!manual&&(!h.store.getBoolean("updates",false)||System.currentTimeMillis()-h.store.getLong("checked",0)<86400000L))return;
        if(checking)return;checking=true;if(manual)h.notice("Проверяю выпуски на GitHub…");
        h.store.edit().putLong("checked",System.currentTimeMillis()).apply();
        new Thread(()->{
            String result=null,error="Не удалось проверить обновления. Повторите позже.";
            try{result=latest(h.getPackageManager().getPackageInfo(h.getPackageName(),0).getLongVersionCode());}
            catch(FileNotFoundException e){error="Публичный канал ещё не доступен или в нём нет выпусков.";}
            catch(Exception ignored){}
            String tag=result,msg=error;
            h.runOnUiThread(()->{
                checking=false;if(h.isFinishing()||h.isDestroyed())return;
                if(tag==null||tag.isEmpty()){if(manual)h.notice(tag==null?msg:"Новых версий нет");return;}
                new Sheet.Builder(h).setTitle("Доступна сборка "+tag.substring(8)).setMessage("Браузер скачает NovaAI.apk с GitHub. Откройте файл и подтвердите установку в Android.")
                    .setPositiveButton("Скачать APK",(d,i)->{try{h.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(BASE+tag+"/NovaAI.apk")));}catch(ActivityNotFoundException e){h.notice("Нет браузера");}})
                    .setNegativeButton("Позже",null).show();
            });
        }).start();
    }
}
