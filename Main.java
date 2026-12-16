package tech.gulp.coder;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import android.webkit.*;
import org.json.JSONArray;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public class Main extends Activity {
    int BG=0xff0b101b,PANEL=0xff161e30,LILAC=0xff9ebaff,WHITE=0xfff1f5ff,MUTED=0xffa2b0c9;
    boolean light,follow=true,touching;
    String current,searchQuery;
    final ExecutorService worker=Executors.newSingleThreadExecutor();

    volatile boolean stopped;
    boolean busy;
    LinearLayout chat, files;
    ScrollView scroll;
    TextView status;
    ImageButton send,attach;
    EditText input;
    JSONArray history;
    SharedPreferences store;
    byte[] export;
    final Map<View,String> attachments=new LinkedHashMap<>();

    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    void shape(View v,int color,int radius){
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);g.setCornerRadius(dp(radius));v.setBackground(g);
    }
    void surface(View v,int radius){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,light?new int[]{0xffffffff,0xfffafdff}:new int[]{0xff1a2439,0xff131b2b});
        g.setCornerRadius(dp(radius));g.setStroke(dp(1),light?0xffdfe7f6:0xff28354c);v.setBackground(g);
    }
    LinearLayout box(boolean row){
        LinearLayout b=new LinearLayout(this);
        b.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(row)b.setGravity(Gravity.CENTER_VERTICAL);
        return b;
    }
    TextView label(String s,int size,int color){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        v.setLineSpacing(dp(2),1);return v;
    }
    TextView action(String s,Runnable r){
        TextView v=label(s,15,LILAC);pad(v,13,12);v.setGravity(Gravity.CENTER);
        v.setOnClickListener(w->r.run());press(v);return v;
    }
    LinearLayout.LayoutParams flex(){return new LinearLayout.LayoutParams(0,-2,1);}
    public void onCreate(Bundle state){
        store=getSharedPreferences("nova",MODE_PRIVATE);
        light=store.getBoolean("light",false);
        if(light){
            setTheme(android.R.style.Theme_Material_Light_NoActionBar);
            BG=0xfff6f8ff;PANEL=0xffe8efff;LILAC=0xff3458b6;WHITE=0xff181925;MUTED=0xff66687c;
        }
        super.onCreate(state);
        if(light)getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        LinearLayout root=box(false);root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(dp(14)+i.getSystemWindowInsetLeft(),dp(6)+i.getSystemWindowInsetTop(),
                dp(14)+i.getSystemWindowInsetRight(),dp(12)+i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();
        });
        setContentView(root);
        LinearLayout bar=box(true);root.addView(bar,-1,-2);pad(bar,0,4);
        bar.addView(icon("history","История чатов",this::chats));
        logo=label("NovaAI",18,WHITE);logo.setSingleLine();selectMode(store.getBoolean("pro",false));logo.setOnClickListener(v->modelMenu());logo.setGravity(Gravity.CENTER);logo.setTypeface(Typeface.DEFAULT_BOLD);pad(logo,8,0);
        bar.addView(logo,flex());
        ImageButton theme=icon(light?"moon":"sun","Сменить тему",()->{
            saveDraft();store.edit().putBoolean("light",!light).apply();recreate();
        });bar.addView(theme);
        bar.addView(icon("packagebox","Мои приложения",this::projects));
        bar.addView(icon("compose","Новый чат",this::newChat));
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.setFillViewport(true);chat=box(false);scroll.addView(chat);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        scroll.setOnTouchListener((v,e)->{
            int a=e.getActionMasked();
            if(a==MotionEvent.ACTION_DOWN){touching=true;follow=false;}
            if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){touching=false;follow=!scroll.canScrollVertically(1);}
            return false;
        });
        scroll.setOnScrollChangeListener((v,x,y,oldX,oldY)->{
            if(!touching&&y>oldY&&!scroll.canScrollVertically(1))follow=true;
        });
        status=label("",12,MUTED);status.setMaxLines(2);pad(status,8,4);
        LinearLayout progress=box(true);progress.addView(status,flex());
        pause=icon("stop","Приостановить загрузку",()->cancel(NovaService.DOWNLOAD));pause.setVisibility(View.GONE);progress.addView(pause);root.addView(progress,-1,-2);
        status.setOnClickListener(v->{if(!busy&&!NovaService.jobs.containsKey(NovaService.DOWNLOAD)){searchQuery=null;status.setText("");}});
        LinearLayout composer=box(false);surface(composer,25);composer.setElevation(dp(3));pad(composer,7,7);root.addView(composer,-1,-2);
        HorizontalScrollView strip=new HorizontalScrollView(this);files=box(true);strip.addView(files);composer.addView(strip);
        LinearLayout line=box(true);composer.addView(line,-1,-2);
        attach=icon("clip","Прикрепить файлы",()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true),1));
        line.addView(attach);line.addView(icon("search","Поиск в интернете",this::search));
        input=new EditText(this);input.setBackground(null);input.setHint("Спросите NovaAI…");input.setHintTextColor(MUTED);
        input.setTextColor(WHITE);input.setTextSize(16);input.setMaxLines(6);pad(input,12,12);composer.addView(input,1,new LinearLayout.LayoutParams(-1,-2));
        line.addView(icon("cloud","Облачный запрос",()->cloud(null)));
        TextView mode=label("На устройстве",12,MUTED);mode.setGravity(Gravity.END);pad(mode,10,0);line.addView(mode,flex());
        send=icon("send","Отправить",()->{if(busy)stopped=true;else ask();});send.setColorFilter(0xffffffff);GradientDrawable accent=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff719aff,0xff5942cd});accent.setCornerRadius(dp(23));send.setBackground(accent);
        line.addView(send,dp(46),dp(46));
        openChat(store.getString("current","chat:"+UUID.randomUUID()));
        reveal(root);root.post(this::batteryIntro);Updates.check(this,false);
    }
    final Map<String,TextView> live=new HashMap<>();
    final Map<String,TextView> phases=new HashMap<>();
    ImageButton pause;
    final Runnable tick=new Runnable(){
        public void run(){
            if(NovaService.screen!=Main.this)return;
            for(String id:live.keySet()){
                NovaService.Job j=NovaService.jobs.get(id);if(j==null)continue;
                String msg=j.cancelled?"Остановлено":j.started==0?"В очереди":(j.first<0?"Думаю · ":"Пишу · ")+Rules.duration(j.elapsed())+"  ·  "+(j.first<0?j.phase:TaskRouter.TITLES[j.task])+j.events;
                phases.get(id).setText(msg);
                TextView v=live.get(id);String partial=j.partial;
                if(!partial.contentEquals(v.getText())){v.setText(partial);bottom();}
            }
            NovaService.Job download=NovaService.jobs.get(NovaService.DOWNLOAD);
            if(download!=null)status.setText(download.phase);
            pause.setVisibility(download!=null?View.VISIBLE:View.GONE);
            if(!NovaService.jobs.isEmpty())status.postDelayed(this,350);
        }
    };
    void refresh(){
        status.removeCallbacks(tick);
        try{history=new JSONArray(store.getString(current,"[]"));}catch(Exception e){history=new JSONArray();}
        int y=scroll.getScrollY();render();if(!follow)scroll.post(()->scroll.scrollTo(0,y));tick.run();
    }
    protected void onStart(){
        super.onStart();NovaService.screen=this;selectMode(store.getBoolean("pro",false));refresh();
    }
    protected void onStop(){
        if(NovaService.screen==this)NovaService.screen=null;
        status.removeCallbacks(tick);saveDraft();super.onStop();
    }
    // Keep unsent file snippets in memory only, never in preferences.
    static final Map<String,List<String>> draftFiles=new HashMap<>();
    void saveDraft(){
        if(current!=null){
            if(attachments.isEmpty())draftFiles.remove(current);
            else draftFiles.put(current,new ArrayList<>(attachments.values()));
        }
        if(current!=null&&input!=null)store.edit().putString("draft:"+current,input.getText().toString()).apply();
    }
    void cancel(String id){
        if(NovaService.jobs.containsKey(id))startService(new Intent(this,NovaService.class).setAction("stop").putExtra("id",id));
    }
    void completed(NovaService.Job j,String result,String html){
        if(j.chat==null){
            selectMode(store.getBoolean("pro",false));status.setText(result);pause.setVisibility(View.GONE);return;
        }
        if(!j.chat.equals(current))return;
        refresh();status.setText(result);
        if(html!=null&&follow&&!isDestroyed()&&hasWindowFocus()&&input.length()==0&&!NovaService.pending(current)){
            int slot=history.length()-2;
            if(slot>=0&&Rules.apk(history.optJSONArray(slot).optString(1)))editor("Мой проект",html,0);else preview(html);
        }
    }
    void pending(String id){
        chat.setGravity(Gravity.TOP);
        NovaService.Job j=NovaService.jobs.get(id);
        if(j==null){add(label("Выполнение прервано системой. Отправьте запрос ещё раз.",14,MUTED));return;}
        LinearLayout bar=box(true);TextView phase=label(j.phase,13,LILAC);phases.put(id,phase);bar.addView(phase,flex());
        bar.addView(icon("stop","Остановить ответ",()->cancel(id)));add(bar);
        TextView partial=label(j.partial,16,WHITE);partial.setTextIsSelectable(true);live.put(id,partial);add(partial);
    }
    void batteryIntro(){
        if(store.getBoolean("batteryIntro",false))return;
        store.edit().putBoolean("batteryIntro",true).apply();
        android.os.PowerManager power=getSystemService(android.os.PowerManager.class);
        if(power.isIgnoringBatteryOptimizations(getPackageName())){notifications();return;}
        new Sheet.Builder(this).setTitle("Работать в фоне?")
            .setMessage("Чтобы ответы и загрузка Pro продолжались при заблокированном экране, разрешите NovaAI работу без ограничений батареи. На POCO: Батарея → NovaAI → Без ограничений. Это может увеличить расход заряда. Настройка необязательна.")
            .setPositiveButton("Настройки",(d,w)->{
                try{startActivityForResult(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),8);}
                catch(ActivityNotFoundException e){notifications();}
            }).setNegativeButton("Позже",(d,w)->notifications()).setOnCancelListener(d->notifications()).show();
    }
    void notifications(){
        if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},9);
        }else firstModel();
    }
    public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(request,permissions,grants);if(request==9)firstModel();
    }
    void firstModel(){
        if(!store.getBoolean("modelIntro",false)){
            store.edit().putBoolean("modelIntro",true).apply();modelMenu();
        }
    }
    TextView logo;
    volatile boolean pro;

    File proFile(){return new File(getFilesDir(),"coder-pro.gguf");}
    void selectMode(boolean usePro){
        pro=usePro&&proFile().length()==ProModel.SIZE;
        store.edit().putBoolean("pro",pro).apply();
        logo.setText(pro?"NovaAI Pro ▾":"NovaAI Lite ▾");
        logo.setContentDescription(pro?"NovaAI Pro 7,62 млрд":"NovaAI Lite 1,5 млрд");
    }
    void cloud(String review){
        boolean checking=review!=null;
        String text=checking?review:input.getText().toString().trim();
        if(!checking&&(!attachments.isEmpty()||searchQuery!=null)){
            notice("Для облака уберите вложения и выключите поиск. Отправляется только текст.");return;
        }
        ScrollView scroll=new ScrollView(this);LinearLayout form=box(false);pad(form,22,10);scroll.addView(form);
        TextView note=label("OpenRouter и провайдер модели получат только текст ниже. История и файлы не добавляются. Возможна плата за токены. Удалите секреты перед отправкой.",14,MUTED);form.addView(note);
        EditText prompt=new EditText(this);prompt.setHint(checking?"Текст для проверки":"Запрос в облако");prompt.setText(text);prompt.setMinLines(2);prompt.setMaxLines(5);form.addView(prompt);
        EditText model=new EditText(this);model.setSingleLine();model.setHint("ID модели OpenRouter");model.setText(store.getString("cloudModel","openrouter/free"));form.addView(model);
        EditText secret=new EditText(this);secret.setSingleLine();secret.setHint(Cloud.sessionKey.isEmpty()?"Ключ OpenRouter":"Ключ в памяти · введите для замены");
        secret.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        secret.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);secret.setSaveEnabled(false);form.addView(secret);
        form.addView(label("Ключ хранится только до завершения процесса. Для бесплатного маршрута openrouter/free тоже нужен ключ.",12,MUTED));
        form.addView(action("Получить ключ на OpenRouter ↗",()->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://openrouter.ai/keys")));}catch(ActivityNotFoundException e){notice("Откройте openrouter.ai/keys");}
        }));
        Sheet dialog=new Sheet.Builder(this).setTitle(checking?"Проверить ответ":"Облачный запрос").setView(scroll)
            .setNegativeButton("Назад",null).setPositiveButton("Отправить",null)
            .setNeutralButton("Забыть ключ",(d,w)->{Cloud.sessionKey="";notice("Ключ удалён из памяти приложения");}).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=prompt.getText().toString().trim(),key=secret.getText().toString().trim(),name=model.getText().toString().trim();
            if(value.isEmpty()||value.length()>48000){prompt.setError("От 1 до 48 000 символов");return;}
            if(!name.matches("[a-zA-Z0-9_.-]+/[a-zA-Z0-9_./:-]+")){model.setError("Нужен ID вида provider/model");return;}
            if(key.isEmpty())key=Cloud.sessionKey;
            if(!key.matches("[!-~]{12,512}")){secret.setError("Введите ключ OpenRouter");return;}
            Cloud.sessionKey=key;store.edit().putString("cloudModel",name).apply();
            String title=checking?"Проверка ответа · "+name:"Облако · "+name+"\n"+value;
            Intent intent=new Intent().putExtra("question",checking?"Проверь ответ":value).putExtra("request",value).putExtra("cloud",name).putExtra("review",checking);
            enqueue(intent,title,!checking);dialog.dismiss();
        });
    }
    void modelMenu(){
        if(busy){notice("Сначала остановите текущую задачу");return;}
        boolean installed=proFile().length()==ProModel.SIZE;
        boolean partial=new File(proFile().getPath()+".part").length()>0;
        ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(info);
        String memory=String.format(Locale.ROOT,"ОЗУ: %.1f ГБ · свободно %.1f ГБ",info.totalMem/1e9,info.availMem/1e9);
        String[] items={installed?"Pro · 7,62 млрд":partial?"Продолжить загрузку Pro":"Скачать Pro · 4,68 ГБ", "Lite · 1,5 млрд",installed?"Удалить веса Pro":"Выбрать файл Pro (.gguf)","Облачный запрос · OpenRouter","Обновления NovaAI"};
        new Sheet.Builder(this).setTitle("Режим NovaAI").setItems(items,(d,i)->{
            if(i==4){Updates.menu(this);return;}
            if(i==3){cloud(null);return;}
            if(i==1){selectMode(false);status.setText("");if(needsImport())chooseModel();return;}
            if(i==0&&installed){selectMode(true);status.setText("Pro · 7 615 616 512 параметров");return;}
            if(i==2&&installed){
                if(!NovaService.jobs.isEmpty()){notice("Дождитесь окончания задач");return;}
                new Sheet.Builder(this).setTitle("Удалить 4,68 ГБ весов Pro?").setNegativeButton("Отмена",null)
                    .setPositiveButton("Удалить",(a,b)->{if(proFile().delete()){selectMode(false);status.setText("");}}).show();return;
            }
            if(i==2){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),4);return;}
            new Sheet.Builder(this).setTitle("NovaAI Pro · 7,62 млрд")
                .setMessage(memory+"\n\nРекомендуется от 10–12 ГБ ОЗУ. На слабых устройствах используйте Lite.\n\nЗагрузка до 4,68 ГБ с Hugging Face. Нужны Wi-Fi и около 5 ГБ свободного места. Загрузка продолжится в фоне. После проверки модель работает локально.")
                .setPositiveButton("Загрузить",(a,b)->installModel(null,false)).setNegativeButton("Отмена",null).show();
        }).setNegativeButton("Закрыть",null).show();
    }
    void installModel(Uri uri,boolean lite){
        if(NovaService.jobs.containsKey(NovaService.DOWNLOAD)){notice("Модель уже загружается");return;}
        Intent task=new Intent().putExtra("lite",lite);
        if(uri!=null)task.setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{NovaService.submit(this,task,NovaService.DOWNLOAD,null);status.removeCallbacks(tick);tick.run();}
        catch(RuntimeException e){notice("Не удалось начать загрузку");}
    }
    File modelFile(){return pro?proFile():new File(getFilesDir(),"nova-v1.gguf");}
    boolean needsImport(){
        if(modelFile().exists())return false;
        try(android.content.res.AssetFileDescriptor fd=getAssets().openFd("model.gguf")){return false;}
        catch(IOException e){return true;}
    }
    void chooseModel(){
        if(NovaService.jobs.containsKey(NovaService.DOWNLOAD)){notice("Дождитесь завершения загрузки");return;}
        boolean resume=new File(getFilesDir(),"nova-v1.gguf.part").length()>0;
        new Sheet.Builder(this).setTitle("Установка Lite")
            .setMessage("Скачайте модель напрямую с Hugging Face. Большой APK не нужен. До 1,12 ГБ трафика, рекомендуется Wi-Fi. После проверки SHA-256 модель работает без сети.")
            .setPositiveButton(resume?"Продолжить":"Скачать Lite",(d,w)->installModel(null,true))
            .setNeutralButton("Из файла",(d,w)->new Sheet.Builder(this).setTitle("Источник Lite")
                .setItems(new String[]{"Файл модели .gguf","Исправный полный APK"},(a,i)->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),i==0?5:3)).show())
            .setNegativeButton("Позже",null).show();
    }
    void importModel(Uri uri){
        lock(true);stopped=false;status.setText("Проверка файла…");
        worker.execute(()->{
            String result;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException("Нет доступа к файлу");
                ModelImport.extract(in,new File(getFilesDir(),"nova-v1.gguf"),pct->{
                    if(stopped)throw new CancellationException();
                    runOnUiThread(()->status.setText("Импорт модели · "+pct+"%"));
                });
                result="Модель проверена · можно писать";
            }catch(CancellationException e){result="Импорт остановлен";}
            catch(java.util.zip.ZipException e){result="Ошибка целостности APK. Выберите «Скачать Lite» вместо импорта.";}
            catch(Exception e){result="Ошибка импорта: "+e.getMessage();}
            String message=result;
            runOnUiThread(()->{lock(false);status.setText(message);if(!isDestroyed()&&needsImport())chooseModel();});
        });
    }
    ImageButton icon(String name,String desc,Runnable task){
        ImageButton b=new ImageButton(this);
        b.setImageResource(getResources().getIdentifier(name,"drawable",getPackageName()));
        b.setColorFilter(WHITE);b.setContentDescription(desc);b.setBackgroundColor(0);pad(b,11,11);
        b.setOnClickListener(v->task.run());press(b);return b;
    }
    void copy(String s){
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("NovaAI",s));
        notice("Скопировано");
    }
    void openChat(String id){
        saveDraft();current=id;store.edit().putString("current",id).apply();
        try{history=new JSONArray(store.getString(id,"[]"));}catch(Exception e){history=new JSONArray();}
        files.removeAllViews();attachments.clear();input.setText(store.getString("draft:"+id,""));input.setSelection(input.length());
        for(String payload:draftFiles.getOrDefault(id,Collections.emptyList()))addChip(payload);
        status.setText("");searchQuery=null;follow=true;render();
    }
    void newChat(){
        openChat("chat:"+UUID.randomUUID());
    }
    void chats(){
        Dialog d=new Dialog(this,light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
        LinearLayout panel=box(false);panel.setBackgroundColor(BG);pad(panel,18,24);
        LinearLayout top=box(true);top.addView(label("История",24,WHITE),flex());top.addView(action("Закрыть",d::dismiss));panel.addView(top);
        panel.addView(action("Мои приложения  ·  APK",()->{d.dismiss();projects();}));
        panel.addView(action("＋  Новый чат",()->{d.dismiss();newChat();}));
        ScrollView list=new ScrollView(this);LinearLayout items=box(false);list.addView(items);panel.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        List<String> ids=new ArrayList<>();
        for(String id:store.getAll().keySet())if(id.startsWith("chat:"))ids.add(id);
        ids.sort((a,b)->Long.compare(store.getLong("time"+b,0),store.getLong("time"+a,0)));
        if(ids.isEmpty())items.addView(label("Здесь появятся ваши диалоги",15,MUTED));
        for(String id:ids){
            LinearLayout row=box(true);if(id.equals(current))shape(row,PANEL,14);
            TextView t=action((NovaService.pending(id)?"●  ":"")+store.getString("title"+id,"Диалог"),()->{d.dismiss();openChat(id);});
            t.setGravity(Gravity.START);t.setMaxLines(2);t.setTextColor(WHITE);row.addView(t,flex());
            row.addView(action("×",()->new Sheet.Builder(this).setTitle("Удалить этот чат?")
                .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(a,b)->{
                    if(NovaService.pending(id)){notice("Сначала остановите задачи этого чата");return;}
                    store.edit().remove("draft:"+id).remove(id).remove("title"+id).remove("time"+id).apply();items.removeView(row);
                    draftFiles.remove(id);if(id.equals(current)){current=null;newChat();}
                }).show()));items.addView(row);
        }
        panel.addView(label("NovaAI 1.1 · Studio",13,MUTED));
        d.setContentView(panel);pop(d,panel);
    }
    void persist(){
        SharedPreferences.Editor e=store.edit();
        if(!store.contains("title"+current)){
            String title=history.optJSONArray(0).optString(1).split("\n",2)[0];
            e.putString("title"+current,title.substring(0,Math.min(70,title.length())));
        }
        e.putString(current,history.toString()).putLong("time"+current,System.currentTimeMillis()).apply();
    }
    void bottom(){scroll.post(()->{if(follow)scroll.scrollTo(0,chat.getHeight());});}
    void prose(LinearLayout container,String s){
        if(s.trim().isEmpty())return;
        TextView v=label(s.trim(),16,WHITE);v.setTextIsSelectable(true);pad(v,2,9);container.addView(v);
    }
    void timing(long first,long total,int task){
        if(total<0)return;
        String time=(first<0?"":"До ответа: "+Rules.duration(first)+"   ·   ")+"Всего: "+Rules.duration(total);
        TextView t=label((task>0&&task<TaskRouter.TITLES.length?TaskRouter.TITLES[task]+"  ·  ":"")+time,13,MUTED);pad(t,3,4);add(t);
    }
    void message(boolean user,String text,boolean artifact,String question){
        chat.setGravity(Gravity.TOP);
        LinearLayout bubble=box(false);
        if(user){
            shape(bubble,PANEL,20);pad(bubble,14,3);prose(bubble,text);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.gravity=Gravity.END;lp.leftMargin=dp(40);lp.bottomMargin=dp(16);chat.addView(bubble,lp);reveal(bubble);return;
        }
        TextView signature=label("✦  NovaAI",14,LILAC);signature.setTypeface(Typeface.DEFAULT_BOLD);pad(signature,1,7);bubble.addView(signature);
        String html=Rules.bundle(text);
        if(html!=null){
            // Keep the complete original output separate from the runnable bundle.
            if(!text.trim().equals(html.trim())){
                prose(bubble,text);
                bubble.addView(action("Копировать ответ целиком",()->copy(text)));
            }
            tools(bubble,"html",html,1,true);
        }
        else{
            Matcher m=Pattern.compile("```([\\w.+#-]*)[^\\n]*\\n([\\s\\S]*?)(?:```|$)").matcher(text);
            int index=0,pos=0;
            while(index<24&&m.find()){
                prose(bubble,text.substring(pos,m.start()));tools(bubble,m.group(1),m.group(2),++index,false);pos=m.end();
            }
            prose(bubble,text.substring(pos));
            if(index!=1||!text.startsWith("```"))bubble.addView(icon("copy","Копировать ответ",()->copy(text)));
        }
        if(!question.isEmpty()&&!question.startsWith("Проверка ответа ·")){
            TextView improve=action("Доработать ответ",()->{
                if(needsImport()){chooseModel();return;}
                EditText feedback=new EditText(this);feedback.setHint("Что исправить? Например: убери повторы, добавь пример");feedback.setMaxLines(4);
                new Sheet.Builder(this).setTitle("Доработать на устройстве").setMessage("Сохраню старый ответ и напишу новую версию по исходному вопросу и черновику. Файлы повторно не читаются.").setView(feedback)
                    .setNegativeButton("Отмена",null).setPositiveButton("Переписать",(d,w)->{
                        String fix=feedback.getText().toString().trim();if(fix.isEmpty())fix="Исправь ошибки и пропуски, убери лишнее.";
                        String req=Prompt.review(question,text)+"\n\nПравка пользователя: "+Prompt.shorten(fix,2000)+"\nДай полностью исправленную версию без разбора черновика.";
                        enqueue(new Intent().putExtra("question",question).putExtra("request",req).putExtra("rewrite",true).putExtra("pro",pro),question+"\nПравка: "+fix,false);
                    }).show();
            });improve.setTextSize(13);bubble.addView(improve,-2,-2);
        }
        if(text.length()>65||text.contains("```")){
            TextView review=action("Проверить в облаке",()->cloud(Prompt.review(question,text)));review.setTextSize(13);review.setTextColor(LILAC);shape(review,PANEL,20);bubble.addView(review,-2,-2);
        }
        add(bubble);reveal(bubble);
    }
    void tools(LinearLayout bubble,String language,String src,int index,boolean artifact){
        String ext=language.toLowerCase(Locale.ROOT);
        if(ext.equals("python"))ext="py";
        if(ext.equals("javascript"))ext="js";
        if(Rules.html(src)!=null&&ext.isEmpty())ext="html";
        String file=(artifact?"app":"nova"+index)+"."+(ext.isEmpty()?"txt":ext);
        LinearLayout card=box(false);surface(card,18);pad(card,10,4);bubble.addView(card,-1,-2);
        LinearLayout head=box(true);card.addView(head,-1,-2);
        head.addView(label(file,14,WHITE),flex());head.addView(action("Копировать",()->copy(src)));
        head.addView(icon("save","Сохранить файл",()->saveBytes(file,src.getBytes(UTF_8))));
        HorizontalScrollView pane=new HorizontalScrollView(this);TextView code=label(src,14,WHITE);
        code.setTypeface(Typeface.MONOSPACE);code.setTextIsSelectable(true);pad(code,4,10);pane.addView(code);card.addView(pane);
        if(src.length()>550){
            pane.setVisibility(View.GONE);
            TextView show=action("Показать код",()->{});
            show.setOnClickListener(v->{boolean visible=pane.getVisibility()==View.VISIBLE;android.transition.TransitionManager.beginDelayedTransition(card,new android.transition.AutoTransition().setDuration(200));pane.setVisibility(visible?View.GONE:View.VISIBLE);show.setText(visible?"Показать код":"Скрыть код");if(!visible)reveal(pane);});
            card.addView(show);
        }
        if(src.length()>550)card.addView(action("Копировать весь код",()->copy(src)));
        if(ext.equals("py")||ext.equals("python3"))card.addView(action("▶  Python",()->python(src)));
        if(ext.equals("js")||ext.equals("mjs")){
            if(!Rules.bedrock(src))card.addView(action("▶  JavaScript",()->javascript(src)));
            if(Rules.bedrock(src))card.addView(action("Собрать Bedrock .mcpack",()->{
                try{saveBytes("Nova.mcpack",Packs.bedrock(src));}catch(IOException e){notice(e.getMessage());}
            }));
        }
        if(ext.equals("svg"))card.addView(action("Открыть SVG",()->preview(src)));
        if(ext.equals("java")&&src.contains("org.bukkit"))card.addView(action("JAR · шаблон команды",this::plugin));
        if(ext.equals("html")){
            TextView apk=action("Собрать APK",()->editor(src.contains("Змейка")?"Змейка":"Мой проект",src,0));
            apk.setTypeface(Typeface.DEFAULT_BOLD);card.addView(apk,-1,-2);
            LinearLayout row=box(true);card.addView(row,-1,-2);
            TextView play=action("Открыть игру",()->preview(src));play.setText(src.contains("Змейка")?"Играть":"Открыть здесь");
            shape(play,0xff5367e5,14);play.setTextColor(0xffffffff);row.addView(play,flex());
            row.addView(icon("external","Открыть в браузере",()->browser(src)));pad(card,12,12);
        }
    }
    void press(View view){
        android.animation.StateListAnimator states=new android.animation.StateListAnimator();
        for(boolean down:new boolean[]{true,false}){
            float size=down?.956f:1f;
            android.animation.ObjectAnimator animation=android.animation.ObjectAnimator.ofPropertyValuesHolder(view,
                android.animation.PropertyValuesHolder.ofFloat("scaleX",size),android.animation.PropertyValuesHolder.ofFloat("scaleY",size));
            animation.setDuration(down?85:180);animation.setInterpolator(new android.view.animation.DecelerateInterpolator());
            states.addState(down?new int[]{android.R.attr.state_pressed}:new int[0],animation);
        }
        view.setStateListAnimator(states);
    }
    void pop(Dialog dialog,View content){
        dialog.show();Window w=dialog.getWindow();w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        w.setStatusBarColor(BG);w.setNavigationBarColor(BG);
        if(light)w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        content.setFitsSystemWindows(true);reveal(content);
    }
    Dialog page(){return new Dialog(this,light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);}
    java.util.function.Consumer<Uri> artPicker;
    void art(String initial){
        Dialog d=page();ScrollView scroll=new ScrollView(this);LinearLayout f=box(false);pad(f,18,16);scroll.addView(f);
        LinearLayout head=box(true);head.addView(icon("close","Закрыть",d::dismiss));head.addView(label("Фото и текстуры",22,WHITE));f.addView(head);
        ImageView image=new ImageView(this);shape(image,PANEL,18);f.addView(image,-1,dp(196));
        TextView info=label("Откройте фото или создайте текстуру",14,LILAC);f.addView(info);
        class State {
            android.graphics.Bitmap source,result;int size;boolean working;
            void render(){
                if(source==null)return;
                result=Art.tile(source,size);
                android.graphics.drawable.BitmapDrawable drawable=new android.graphics.drawable.BitmapDrawable(getResources(),size==0?result:Art.preview(result));
                drawable.setFilterBitmap(size==0);image.setImageDrawable(drawable);reveal(image);
                info.setText(result.getWidth()+" × "+result.getHeight()+(size==0?" · фото":" · повтор 3 × 3, экспорт одной плитки"));
            }
            void load(Callable<android.graphics.Bitmap> task){
                if(working){notice("Дождитесь результата");return;}
                working=true;info.setText("Создаю изображение…");
                new Thread(()->{
                    try{android.graphics.Bitmap b=task.call();runOnUiThread(()->{working=false;if(d.isShowing()){source=b;render();}});}
                    catch(Exception e){runOnUiThread(()->{working=false;info.setText(e instanceof IOException?e.getMessage():"Нет изображения. Проверьте модель и запрос.");});}
                }).start();
            }
        }
        State state=new State();LinearLayout sizes=box(true);f.addView(sizes);
        for(int n:new int[]{0,16,32,64,128})sizes.addView(action(n==0?"Фото":""+n,()->{state.size=n;state.render();}),flex());
        f.addView(action("Сохранить PNG",()->{
            android.graphics.Bitmap b=state.result;if(b==null){notice("Сначала создайте изображение");return;}
            worker.execute(()->{ByteArrayOutputStream out=new ByteArrayOutputStream();b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);byte[] bytes=out.toByteArray();runOnUiThread(()->saveBytes("Nova-"+System.currentTimeMillis()+".png",bytes));});
        }));
        artPicker=uri->state.load(()->{try(InputStream in=getContentResolver().openInputStream(uri)){return Art.decode(Art.read(in));}});
        d.setOnDismissListener(x->artPicker=null);
        f.addView(action("Открыть фото с устройства",()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*"),13)));
        f.addView(label("Без интернета · случайная текстура",14,MUTED));
        LinearLayout presets=box(true);f.addView(presets);
        for(String name:new String[]{"Камень","Мох","Лава"})presets.addView(action(name,()->{
            if(state.working)return;
            int base=name.equals("Мох")?0x668947:name.equals("Лава")?0xdc6027:0x858393;
            Random r=new Random();android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(64,64,android.graphics.Bitmap.Config.ARGB_8888);
            for(int y=0;y<64;y++)for(int x=0;x<64;x++)b.setPixel(x,y,0xff000000|base+(r.nextInt(65)-32)*0x010101);
            state.source=b;if(state.size==0)state.size=32;state.render();
        }),flex());
        f.addView(label("Генерация по описанию",19,WHITE));
        EditText p=new EditText(this);p.setHint("Например, маяк у моря на рассвете");p.setText(initial);p.setTextColor(WHITE);p.setHintTextColor(MUTED);f.addView(p);
        CheckBox texture=new CheckBox(this);texture.setText("Игровая текстура · квадрат, без теней и рамок");texture.setTextColor(WHITE);texture.setChecked(initial.toLowerCase(Locale.ROOT).contains("текстур"));f.addView(texture);
        EditText model=new EditText(this);model.setSingleLine();model.setTextColor(WHITE);model.setText(store.getString("artModel","google/gemini-2.5-flash-image"));f.addView(model);
        EditText key=new EditText(this);key.setHint(Cloud.sessionKey.isEmpty()?"Ключ OpenRouter":"Ключ уже в памяти");key.setHintTextColor(MUTED);key.setTextColor(WHITE);key.setInputType(129);key.setSaveEnabled(false);key.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);f.addView(key);
        f.addView(label("OpenRouter и модель получат описание и настройки стиля. Фото и история не отправляются. Возможна плата. Ключ хранится в памяти.",14,MUTED));
        TextView go=action("Отправить и создать",()->{
            String token=key.length()==0?Cloud.sessionKey:key.getText().toString().trim(),id=model.getText().toString().trim(),text=p.getText().toString().trim();
            if(token.isEmpty()||id.isEmpty()||text.isEmpty()){notice("Нужны ключ, модель и описание");return;}
            if(state.working)return;
            Cloud.sessionKey=token;key.setText("");key.setHint("Ключ уже в памяти");store.edit().putString("artModel",id).apply();
            String style=texture.isChecked()?"Create one seamless square pixel art texture, orthographic, edge to edge, uniform lighting, no borders, text or shadows: ":"Generate one image: ";
            state.size=texture.isChecked()?32:0;state.load(()->Art.generate(style+text,id,token));
        });shape(go,0xff6153db,18);go.setTextColor(-1);f.addView(go);
        d.setContentView(scroll);pop(d,scroll);
    }
    java.util.function.Consumer<Uri> movieOpen,movieSave;
    EditText movieField(LinearLayout body,String hint){
        EditText e=new EditText(this);e.setSingleLine();e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setHint(hint);body.addView(e);return e;
    }
    void movie(){
        Dialog d=page();ScrollView scroll=new ScrollView(this);LinearLayout f=box(false);pad(f,18,12);scroll.addView(f);
        LinearLayout top=box(true);top.addView(icon("close","Закрыть",d::dismiss));top.addView(label("Видеомонтаж",22,WHITE));f.addView(top);
        VideoView screen=new VideoView(this);f.addView(screen,-1,dp(186));screen.setMediaController(new MediaController(this));
        TextView report=label("Выберите MP4 или найдите ролик на Pexels",15,LILAC);f.addView(report);
        class Clip {
            Uri uri;File temp;boolean busy;
            void update(String msg){runOnUiThread(()->{if(d.isShowing())report.setText(msg);});}
            void open(Uri value,File file){
                if(!d.isShowing()){if(file!=null)file.delete();return;}
                screen.stopPlayback();if(temp!=null)temp.delete();temp=file;uri=value;
                screen.setVideoURI(value);screen.setOnPreparedListener(mp->screen.seekTo(1));
                busy=true;update("Сравниваю яркость 16 кадров по всей длине…");
                worker.execute(()->{
                    try{update(Movie.inspect(Main.this,value));}catch(Exception e){update("Кадры не прочитаны. Попробуйте MP4 H.264.");}
                    finally{runOnUiThread(()->busy=false);}
                });
            }
            boolean ready(){if(busy)notice("Дождитесь завершения операции");return !busy;}
        }
        Clip clip=new Clip();movieOpen=u->clip.open(u,null);
        f.addView(action("Открыть видео",()->{if(clip.ready())startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*"),14);}));
        EditText begin=movieField(f,"Начало, секунд · 0"),finish=movieField(f,"Конец, секунд · до конца ролика");
        CheckBox mute=new CheckBox(this);mute.setText("Убрать звук");mute.setTextColor(WHITE);f.addView(mute);
        f.addView(label("Без перекодирования. Начало сдвигается к предыдущему ключевому кадру. Сохраняйте в новый файл.",13,MUTED));
        TextView save=action("Экспорт MP4",()->{
            if(!clip.ready())return;if(clip.uri==null){notice("Сначала выберите видео");return;}
            try{
                long a=begin.length()==0?0:micros(begin),b=finish.length()==0?Long.MAX_VALUE:micros(finish);
                if(b<=a)throw new NumberFormatException();boolean silent=mute.isChecked();Uri src=clip.uri;
                movieSave=dst->{
                    if(src.equals(dst)){notice("Нужен новый файл");return;}
                    clip.busy=true;clip.update("Готовлю дорожки…");worker.execute(()->{
                        try{Movie.cut(this,src,dst,a,b,silent,clip::update);}
                        catch(Exception e){clip.update("Экспорт не завершён. Проверьте диапазон, свободное место и формат (H.264 + AAC). Удалите неполный файл.");}
                        finally{runOnUiThread(()->clip.busy=false);}
                    });
                };
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("video/mp4").putExtra(Intent.EXTRA_TITLE,"Nova-clip.mp4"),15);
            }catch(NumberFormatException e){notice("Нужны секунды от 0, конец позже начала");}
        });shape(save,0xff6153db,18);save.setTextColor(-1);f.addView(save);
        f.addView(action("Тренды монтажа → в чат",()->{
            if(!clip.ready())return;
            String topic="Популярные стили видеомонтажа Shorts Reels "+new java.text.SimpleDateFormat("MMMM yyyy",new Locale("ru")).format(new Date());
            if(input.length()>0||!attachments.isEmpty()){notice("Сначала освободите поле чата и уберите вложения");return;}
            d.dismiss();input.setText(topic+". Сравни источники по датам, предложи монтаж на 15 секунд.");search(true);
        }));
        f.addView(label("Стоковые видео · Pexels",19,WHITE));
        f.addView(label("Поиск отправит только запрос и ключ Pexels. Нажмите результат для загрузки до 64 МБ во временный файл и анализа. Проверьте лицензию перед публикацией.",14,MUTED));
        EditText term=movieField(f,"Например, city sunset"),key=movieField(f,"API-ключ Pexels");key.setInputType(129);key.setSaveEnabled(false);key.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        LinearLayout results=box(false);
        f.addView(action("Искать на Pexels",()->{
            if(!clip.ready())return;String q=term.getText().toString().trim(),k=key.getText().toString().trim();
            if(q.isEmpty()||k.isEmpty()){notice("Введите запрос и ключ Pexels");return;}
            results.removeAllViews();clip.busy=true;TextView status=label("Ищу подходящие MP4…",14,LILAC);results.addView(status);
            worker.execute(()->{
                try{Map<String,String> found=Movie.search(q,k);runOnUiThread(()->{
                    status.setText(found.isEmpty()?"Нет подходящих MP4":"Скачать и открыть:");
                    found.forEach((name,url)->results.addView(action(name,()->{
                        if(!clip.ready())return;clip.busy=true;status.setText("Скачиваю «"+name+"»…");
                        worker.execute(()->{
                            try{File file=Movie.download(this,url);runOnUiThread(()->{status.setText("Скачано · "+name);clip.open(Uri.fromFile(file),file);scroll.smoothScrollTo(0,0);});}
                            catch(Exception e){runOnUiThread(()->{clip.busy=false;status.setText("Не удалось скачать MP4 до 64 МБ");});}
                        });
                    })));
                });}catch(Exception e){runOnUiThread(()->status.setText("Проверьте сеть и ключ Pexels"));}
                finally{runOnUiThread(()->clip.busy=false);}
            });
        }));f.addView(results);
        d.setOnDismissListener(x->{screen.stopPlayback();movieOpen=movieSave=null;File file=clip.temp;if(file!=null)worker.execute(()->file.delete());});
        d.setContentView(scroll);pop(d,scroll);
    }
    static long micros(EditText field){
        double value=Double.parseDouble(field.getText().toString().replace(',','.'));
        if(!Double.isFinite(value)||value<0||value>Long.MAX_VALUE/1e6)throw new NumberFormatException();return Math.round(value*1e6);
    }
    void projects(){
        Dialog d=page();LinearLayout body=box(false);body.setBackgroundColor(BG);
        LinearLayout header=box(true);pad(header,12,8);header.addView(icon("close","Закрыть",d::dismiss));
        TextView title=label("Мои приложения",21,WHITE);title.setTypeface(Typeface.DEFAULT_BOLD);header.addView(title,flex());body.addView(header);
        ScrollView scroll=new ScrollView(this);LinearLayout cards=box(false);pad(cards,18,12);scroll.addView(cards);body.addView(scroll,-1,-1);
        cards.addView(action("Видеомонтаж",this::movie));
        cards.addView(action("Фото и текстуры",()->art("")));
        TextView create=action("＋   Новый проект",()->{d.dismiss();editor("Мой проект","<!doctype html><html lang='ru'><head><meta charset='utf-8'><title>Мой проект</title></head><body style='font:18px system-ui;padding:24px'><h1>Привет!</h1></body></html>",0);});
        shape(create,0xff6153db,16);create.setTextColor(0xffffffff);cards.addView(create,-1,-2);
        cards.addView(action("Открыть файл HTML",()->{d.dismiss();startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),12);}));
        List<String> keys=new ArrayList<>();for(String k:store.getAll().keySet())if(k.startsWith("project:"))keys.add(k);
        keys.sort((a,b)->Long.compare(store.getLong("modified:"+b,0),store.getLong("modified:"+a,0)));
        if(keys.isEmpty()){
            TextView hint=label("Здесь сохраняются исходники ваших приложений. Начните с примера или попросите NovaAI создать игру в чате.",15,MUTED);pad(hint,8,14);cards.addView(hint);
        }
        cards.addView(action("Пример  ·  Змейка",()->{
            try(Scanner scan=new Scanner(getAssets().open("snake.html"),"UTF-8")){d.dismiss();editor("Змейка",scan.useDelimiter("\\A").next(),2);}catch(IOException e){notice("Не удалось открыть пример");}
        }));
        for(String k:keys){
            String name=k.substring(8);int color=store.getInt("color:"+k,0);
            LinearLayout row=box(true);surface(row,18);pad(row,12,10);
            ImageView badge=new ImageView(this);badge.setImageBitmap(DeviceBuild.icon(name,DeviceBuild.COLORS[color]));row.addView(badge,dp(44),dp(44));
            TextView link=action(name,()->{d.dismiss();editor(name,store.getString(k,""),color);});link.setGravity(Gravity.START);link.setTextColor(WHITE);row.addView(link,flex());
            row.addView(icon("close","Удалить проект",()->new Sheet.Builder(this).setTitle("Удалить исходник «"+name+"»?").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(a,b)->{
                store.edit().remove(k).remove("color:"+k).remove("modified:"+k).apply();cards.removeView(row);
            }).show()));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);cards.addView(row,lp);
        }
        d.setContentView(body);pop(d,body);
    }
    void editor(String initial,String html,int startColor){
        Dialog d=page();LinearLayout body=box(false);body.setBackgroundColor(BG);
        LinearLayout head=box(true);pad(head,12,8);head.addView(icon("close","Закрыть редактор",d::dismiss));
        TextView title=label("Сборка APK",21,WHITE);title.setTypeface(Typeface.DEFAULT_BOLD);head.addView(title,flex());body.addView(head);
        LinearLayout form=box(false);pad(form,18,6);body.addView(form,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout row=box(true);form.addView(row,-1,-2);ImageView badge=new ImageView(this);row.addView(badge,dp(64),dp(64));
        LinearLayout meta=box(false);pad(meta,12,0);row.addView(meta,flex());meta.addView(label("Название приложения",12,MUTED));
        EditText name=new EditText(this);name.setTextColor(WHITE);name.setSingleLine();name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});name.setText(initial);meta.addView(name,-1,-2);
        int[] color={startColor};Runnable update=()->badge.setImageBitmap(DeviceBuild.icon(name.getText().toString().trim(),DeviceBuild.COLORS[color[0]]));update.run();
        name.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){update.run();}public void afterTextChanged(android.text.Editable s){}});
        LinearLayout palette=box(true);palette.setGravity(Gravity.CENTER);form.addView(palette,-1,-2);
        for(int i=0;i<DeviceBuild.COLORS.length;i++){
            int index=i;TextView swatch=label(i==startColor?"✓":"",19,0xffffffff);swatch.setGravity(Gravity.CENTER);shape(swatch,DeviceBuild.COLORS[i],20);press(swatch);
            swatch.setContentDescription("Цвет иконки "+(i+1));swatch.setOnClickListener(v->{((TextView)palette.getChildAt(color[0])).setText("");color[0]=index;swatch.setText("✓");update.run();reveal(badge);});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(36),dp(36));lp.setMargins(dp(7),dp(12),dp(7),dp(12));palette.addView(swatch,lp);
        }
        LinearLayout tools=box(true);tools.addView(label("index.html",14,LILAC),flex());form.addView(tools,-1,-2);
        EditText src=new EditText(this);src.setTextColor(WHITE);src.setTypeface(Typeface.MONOSPACE);src.setTextSize(14);src.setGravity(Gravity.TOP|Gravity.START);src.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);surface(src,18);pad(src,14,12);src.setText(html);form.addView(src,new LinearLayout.LayoutParams(-1,0,1));
        tools.addView(icon("copy","Копировать HTML",()->copy(src.getText().toString())));
        tools.addView(action("Просмотр",()->preview(src.getText().toString())));
        TextView info=label("Автономный HTML, CSS и JavaScript. Без доступа к сети. Для обновления оставьте прежнее название.",12,MUTED);pad(info,2,10);form.addView(info);
        LinearLayout actions=box(true);form.addView(actions,-1,-2);
        TextView build=action("Собрать APK",()->{});shape(build,0xff6355dc,16);build.setTextColor(0xffffffff);build.setTypeface(Typeface.DEFAULT_BOLD);
        Runnable save=()->{
            String key="project:"+name.getText().toString().trim();
            store.edit().putString(key,src.getText().toString()).putInt("color:"+key,color[0]).putLong("modified:"+key,System.currentTimeMillis()).apply();
        };
        actions.addView(action("Сохранить",()->{if(name.length()==0||name.getText().toString().trim().isEmpty()){name.setError("Введите название");return;}save.run();notice("В моих приложениях");}));actions.addView(build,flex());
        build.setOnClickListener(v->{
            String text=src.getText().toString(),titleText=name.getText().toString().trim();int picked=DeviceBuild.COLORS[color[0]];
            if(titleText.isEmpty()){name.setError("Введите название");return;}
            if(Rules.html(text)==null){info.setText("Нужен полный документ с <html> и </html>.");return;}
            build.setEnabled(false);build.setText("Подписываю…");save.run();
            worker.execute(()->{
                try{
                    byte[] bytes=DeviceBuild.build(this,titleText,text,picked);
                    runOnUiThread(()->{
                        if(!d.isShowing()||isDestroyed())return;
                        build.setEnabled(true);build.setText("Собрать APK");info.setText("Подпись APK v2 проверена. Выберите папку для файла.");
                        saveBytes(titleText+".apk",bytes);
                    });
                }catch(Exception e){runOnUiThread(()->{build.setEnabled(true);build.setText("Повторить");info.setText("Ошибка сборки: "+e.getMessage());});}
            });
        });
        d.setContentView(body);pop(d,body);
    }
    void saveBytes(String file,byte[] bytes){
        export=bytes;
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(file.endsWith(".png")?"image/png":file.endsWith(".apk")?"application/vnd.android.package-archive":"application/octet-stream").putExtra(Intent.EXTRA_TITLE,file),2);
    }
    void plugin(){
        LinearLayout form=box(false);pad(form,20,6);
        EditText command=new EditText(this),reply=new EditText(this);
        command.setHint("Команда без /, например hello");command.setSingleLine();reply.setHint("Ответ игроку");
        form.addView(command);form.addView(reply);
        new Sheet.Builder(this).setTitle("Paper / Spigot · JAR").setMessage("Плагин с одной командой и текстовым ответом. Используйте латинские буквы, цифры и подчёркивание.")
            .setView(form).setNegativeButton("Отмена",null).setPositiveButton("Собрать JAR",(d,w)->{
                String name=command.getText().toString().trim().toLowerCase(Locale.ROOT);
                try(InputStream in=getAssets().open("template.bin")){
                    saveBytes("Nova_"+name+".jar",Packs.command(in,name,reply.getText().toString()));
                }catch(Exception e){notice(e.getMessage());}
            }).show();
    }
    void reveal(View v){
        if(!android.animation.ValueAnimator.areAnimatorsEnabled())return;
        v.setAlpha(0f);v.setTranslationY(dp(12));
        v.animate().alpha(1f).translationY(0).setDuration(290).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }
    void browser(String html){
        try{
            Uri file=BrowserFile.create(this,html);
            Intent open=new Intent(Intent.ACTION_VIEW).setDataAndType(file,"text/html").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(open);
        }catch(ActivityNotFoundException|IOException e){
            notice("Нет браузера для локальных HTML. Сохраните файл или откройте здесь.");
        }
    }
    String latestPage(){
        for(int i=history.length()-1;i>=0;i--){
            JSONArray m=history.optJSONArray(i);if(m.optBoolean(0))continue;
            String page=Rules.bundle(m.optString(1));if(page!=null)return page;
        }
        return null;
    }
    void quick(String q,String answer,boolean open){
        if(history.length()==0)chat.removeAllViews();
        input.setText("");follow=true;searchQuery=null;status.setText("");
        history.put(new JSONArray().put(true).put(q));
        history.put(new JSONArray().put(false).put(answer).put(open));persist();
        message(true,q,false,"");message(false,answer,open,q);bottom();
        if(open)preview(answer);
    }
    boolean shortcut(String q){
        if(Rules.buildLast(q)){
            String html=attachments.isEmpty()?latestPage():Rules.bundle(attachments.values().iterator().next());
            if(html!=null){input.setText("");editor("Мой проект",html,0);}else projects();
            return true;
        }
        if(!attachments.isEmpty())return false;
        if(Rules.snake(q)){
            try(Scanner scan=new Scanner(getAssets().open("snake.html"),"UTF-8")){
                quick(q,scan.useDelimiter("\\A").next(),true);return true;
            }catch(IOException e){return false;}
        }
        if(Rules.reopen(q)){
            String html=latestPage();
            if(html!=null){
                quick(q,"Открываю игру. Для отдельного браузера нажмите значок со стрелкой в окне игры.",false);
                preview(html);return true;
            }
        }
        if(searchQuery!=null)return false;
        if(q.toLowerCase(Locale.ROOT).matches("(привет|здравствуй|здравствуйте|hello|hi)[!. ]*")){
            quick(q,"Привет! Что создадим?",false);return true;
        }
        if(q.equalsIgnoreCase("открой python")||q.equalsIgnoreCase("open python")){
            input.setText("");python("print('Привет, NovaAI!')");return true;
        }
        return false;
    }
    void javascript(String code){
        preview("<pre id='out' style='white-space:pre-wrap'></pre><script>console.log=(...s)=>out.textContent+=s.join(' ')+'\\n';window.onerror=m=>console.log(m);</script><script>"+code+"</script>");
    }
    void python(String source){
        String encoded=android.util.Base64.encodeToString(source.getBytes(UTF_8),android.util.Base64.NO_WRAP);
        WebView view=new WebView(this);
        WebSettings cfg=view.getSettings();cfg.setAllowFileAccess(false);cfg.setAllowContentAccess(false);
        cfg.setBlockNetworkLoads(true);cfg.setJavaScriptEnabled(true);
        view.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
            public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                Uri u=r.getUrl();String file=u.getLastPathSegment();
                if("nova.invalid".equals(u.getHost())&&file!=null&&file.matches("runner.html|pyodide.js|pyodide.asm.js|pyodide.asm.wasm|python_stdlib.zip|pyodide-lock.json")){
                    try{
                        InputStream in=getAssets().open("python/"+file);
                        String type=file.endsWith(".js")?"application/javascript":file.endsWith(".wasm")?"application/wasm":file.endsWith(".json")?"application/json":"application/zip";
                        if(file.equals("runner.html")){
                            String html;
                            try(Scanner scan=new Scanner(in,"UTF-8")){html=scan.useDelimiter("\\A").next();}
                            in=new ByteArrayInputStream(html.replace("SOURCE_BASE64",encoded).getBytes(UTF_8));type="text/html";
                        }
                        return new WebResourceResponse(type,type.startsWith("text")?"UTF-8":null,in);
                    }catch(IOException ignored){}
                }
                return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
            }
        });
        stage(view,"Python");view.loadUrl("https://nova.invalid/runner.html");
    }
    void search(){search(false);}
    void search(boolean sendNow){
        if(busy)return;
        EditText term=new EditText(this);term.setHint("Запрос без личных данных");term.setText(input.getText());term.setMaxLines(3);
        new Sheet.Builder(this).setTitle("Поиск для одного ответа")
            .setMessage("Только текст ниже будет отправлен в Bing, а при отсутствии результатов — в Википедию и Stack Overflow. История и файлы не отправляются. До 200 символов.")
            .setView(term).setNegativeButton(sendNow?"Ответить без сети":"Выключить",(d,w)->{searchQuery=null;status.setText("");if(sendNow)ask(true);})
            .setPositiveButton("Разрешить",(d,w)->{
                String q=term.getText().toString().trim();
                if(q.isEmpty()||q.length()>200){notice("Введите от 1 до 200 символов");return;}
                searchQuery=q;if(input.length()==0)input.setText(q);status.setText("⌕  Поиск: "+q+"  ×");if(sendNow)ask(true);
            }).show();
    }
    void suggestion(LinearLayout list,String category,String title,String prompt,boolean submit){
        LinearLayout row=box(true);surface(row,19);pad(row,13,12);
        String glyph=category.equals("APK")?"packagebox":category.equals("Игры")?"game":"terminal";
        int tint=category.equals("Игры")?(light?0xff7045cd:0xffbfa1ff):category.equals("APK")?(light?0xff087e75:0xff5ad9c2):LILAC;
        ImageView tile=new ImageView(this);tile.setImageResource(getResources().getIdentifier(glyph,"drawable",getPackageName()));
        tile.setColorFilter(tint);shape(tile,(tint&0xffffff)|0x1c000000,12);pad(tile,9,9);row.addView(tile,dp(40),dp(40));
        TextView caption=label(title,15,WHITE);pad(caption,12,0);caption.setTypeface(Typeface.create("sans-serif-medium",0));row.addView(caption,flex());
        ImageView arrow=new ImageView(this);arrow.setImageResource(getResources().getIdentifier("forward","drawable",getPackageName()));arrow.setColorFilter(MUTED);row.addView(arrow,dp(19),dp(19));
        press(row);row.setOnClickListener(v->{input.setText(prompt);input.setSelection(prompt.length());if(submit)ask();else input.requestFocus();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(9);list.addView(row,lp);
    }
    void render(){
        live.clear();phases.clear();chat.removeAllViews();
        if(history.length()==0){
            chat.setGravity(Gravity.CENTER);
            Aurora star=new Aurora(this,light);chat.addView(star,-1,dp(125));
            TextView title=label("Что создадим?",31,WHITE);title.setLetterSpacing(-.035f);title.setTypeface(Typeface.DEFAULT_BOLD);pad(title,8,3);chat.addView(title);
            TextView sub=label("Начните с идеи или прикрепите код",15,MUTED);pad(sub,0,6);chat.addView(sub);
            LinearLayout ideas=box(false);pad(ideas,5,22);chat.addView(ideas,-1,-2);
            suggestion(ideas,"Игры","Создать игру «Змейка»","Сделай мне игру в браузере про змейку",true);
            suggestion(ideas,"APK","Создать приложение","Создай APK для Android: ",false);
            suggestion(ideas,"Python","Запустить Python","Открой Python",true);
            if(android.animation.ValueAnimator.areAnimatorsEnabled())for(int k=0;k<ideas.getChildCount();k++){
                View item=ideas.getChildAt(k);item.setAlpha(0f);item.setTranslationY(dp(15));item.animate().alpha(1).translationY(0).setStartDelay(70*k).setDuration(340).start();
            }
        }else{
            for(int i=0;i<history.length();i++){
                JSONArray m=history.optJSONArray(i);if(m.length()>6){pending(m.optString(6));continue;}timing(m.optLong(3,-1),m.optLong(4,-1),m.optInt(5,0));message(m.optBoolean(0),m.optString(1),m.optBoolean(2),i>0?history.optJSONArray(i-1).optString(1):"");
            }
            bottom();
        }
    }
    void add(View v){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(10);chat.addView(v,lp);}
    void lock(boolean value){busy=value;attach.setEnabled(!value);send.setImageResource(getResources().getIdentifier(value?"stop":"send","drawable",getPackageName()));send.setContentDescription(value?"Остановить":"Отправить");}
    protected void onActivityResult(int id,int result,Intent data){
        super.onActivityResult(id,result,data);if(id==8){notifications();return;}if(result!=RESULT_OK||data==null)return;
        if(id==14||id==15){java.util.function.Consumer<Uri> pick=id==14?movieOpen:movieSave;if(pick!=null&&data.getData()!=null)pick.accept(data.getData());return;}
        if(id==13){if(artPicker!=null)artPicker.accept(data.getData());return;}
        if(id==12){
            worker.execute(()->{
                try(InputStream in=getContentResolver().openInputStream(data.getData())){
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
                    while((n=in.read(buf))!=-1){if(bytes.size()+n>1000000)throw new IOException("До 1 МБ");bytes.write(buf,0,n);}
                    String page=bytes.toString("UTF-8");if(Rules.html(page)==null)throw new IOException("Нужен полный HTML");
                    runOnUiThread(()->{if(!isDestroyed())editor("Мой проект",page,0);});
                }catch(Exception e){notice("Не удалось открыть: "+e.getMessage());}
            });return;
        }
        if(id==5){if(data.getData()!=null)installModel(data.getData(),true);return;}
        if(id==4){if(data.getData()!=null)installModel(data.getData(),false);return;}
        if(id==3){if(data.getData()!=null)importModel(data.getData());return;}
        if(id==2){
            byte[] src=export;if(src==null)return;
            worker.execute(()->{
                try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){
                    out.write(src);notice("Файл сохранён");
                }catch(Exception e){notice("Не удалось сохранить файл");}
            });return;
        }
        ClipData clip=data.getClipData();int total=clip==null?1:clip.getItemCount();
        int n=Math.min(total,8-attachments.size());
        if(n==0){notice("Максимум 8 вложений");return;}
        String owner=current;lock(true);stopped=false;status.setText("Читаю вложения…");
        worker.execute(()->{
            for(int i=0;i<n&&!stopped;i++){
                Uri uri=clip==null?data.getData():clip.getItemAt(i).getUri();
                try{read(uri,owner);}catch(Exception e){notice("Не удалось прочитать вложение");}
            }
            runOnUiThread(()->{lock(false);status.setText(total>n?"Лимит: 8 вложений":"●  Локально · для двоичных файлов только имя");});
        });
    }
    void notice(String s){runOnUiThread(()->Toast.makeText(this,s,Toast.LENGTH_SHORT).show());}
    void read(Uri uri,String owner)throws Exception{
        String name="file";
        try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst())name=c.getString(0);
        }
        byte[] bytes=new byte[8193];int used=0;
        try(InputStream in=getContentResolver().openInputStream(uri)){
            int n;while(used<bytes.length&&(n=in.read(bytes,used,bytes.length-used))>0)used+=n;
        }
        String text=new String(bytes,0,used,UTF_8);
        boolean binary=text.indexOf('\0')>=0||text.substring(0,Math.max(0,text.length()-1)).contains("\ufffd");
        String title=name+(binary?" (только имя)":used>8192?" (фрагмент)":"");

        String payload=title+"\n"+(binary?"":text);
        runOnUiThread(()->{if(owner.equals(current))addChip(payload);});
    }
    void addChip(String payload){
            String[] pair=payload.split("\n",2);
            String title=pair[0],text=pair.length>1?pair[1]:"";
            TextView chip=label(title+"  ×",13,LILAC);pad(chip,10,9);
            chip.setOnClickListener(v->{attachments.remove(v);files.removeView(v);});
            files.addView(chip);attachments.put(chip,payload);
            if(title.toLowerCase(Locale.ROOT).matches(".*\\.(py|js|svg|html?)")){
                chip.setOnLongClickListener(v->{String lower=title.toLowerCase(Locale.ROOT);
                    if(lower.endsWith(".py"))python(text);else if(lower.endsWith(".js"))javascript(text);else preview(text);return true;});
                chip.setText(title+" · удержать для открытия  ×");
            }
    }
    void ask(){ask(false);}
    void ask(boolean confirmed){
        String q=input.getText().toString().trim();if(q.isEmpty()){input.setError("Введите запрос");return;}
        if(busy)return;
        if(q.toLowerCase(Locale.ROOT).matches("(открой видеомонтаж|видеомонтаж|(?:смонтируй|обрежь) (?:видео|ролик))")){input.setText("");movie();return;}
        if(attachments.isEmpty()&&q.toLowerCase(Locale.ROOT).matches("(?s)^(нарисуй|(?:создай|сгенерируй|сделай) (?:мне )?(?:фото|картинк|изображени|текстур|иллюстраци)).*")){art(q);return;}
        if(shortcut(q))return;
        if(needsImport()&&!Rules.identity(q)){chooseModel();return;}
        if(q.length()>4000){notice("Запрос до 4000 символов");return;}
        if(!confirmed&&searchQuery==null&&Rules.needsWeb(q)){search(true);return;}
        String display=q,context="";
        for(String file:attachments.values()){
            int limit=6000/attachments.size();display+="\n↳ "+file.split("\n",2)[0]+(file.length()>limit?" …":"");
            context+="\nFile: "+file.substring(0,Math.min(file.length(),limit));
        }
        Intent request=new Intent().putExtra("question",q).putExtra("request",q+context).putExtra("term",searchQuery).putExtra("pro",pro);
        enqueue(request,display,true);
    }
    void enqueue(Intent request,String display,boolean clear){
        String id=UUID.randomUUID().toString();
        try{NovaService.submit(this,request,id,current);}catch(RuntimeException e){notice("Запуск в фоне недоступен");return;}
        history.put(new JSONArray().put(true).put(display));
        history.put(new JSONArray().put(false).put("").put(false).put(-1).put(-1).put(0).put(id));persist();
        if(clear){input.setText("");searchQuery=null;attachments.clear();files.removeAllViews();saveDraft();}
        follow=true;status.setText("");refresh();
    }
    protected void onDestroy(){stopped=true;worker.shutdownNow();super.onDestroy();}
    void preview(String src){
        WebView view=new WebView(this);
        WebSettings settings=view.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        settings.setJavaScriptEnabled(true);
        view.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
        });
        stage(view,src.contains("Змейка")?"Змейка":"Просмотр",src);
        view.loadDataWithBaseURL(null,"<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data: blob:; media-src data: blob:; form-action 'none'; base-uri 'none'\"><meta name=viewport content=\"width=device-width,initial-scale=1\">"+src,"text/html","UTF-8",null);
    }
    void stage(WebView view,String title){stage(view,title,null);}
    void stage(WebView view,String title,String src){
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        Window window=dialog.getWindow();
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        window.setDimAmount(.62f);window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        LinearLayout frame=box(false);shape(frame,BG,22);frame.setClipToOutline(true);
        LinearLayout header=box(true);pad(header,10,4);
        TextView caption=label(title,15,WHITE);caption.setTypeface(Typeface.DEFAULT_BOLD);caption.setSingleLine();header.addView(caption,flex());
        if(src!=null&&Rules.html(src)!=null)header.addView(icon("packagebox","Собрать APK",()->{dialog.dismiss();editor("Мой проект",src,0);}));
        if(src!=null)header.addView(icon("external","Открыть в браузере",()->browser(src)));
        ImageButton toggle=icon("expand","На весь экран",()->{});header.addView(toggle);
        header.addView(icon("close","Закрыть",dialog::dismiss));frame.addView(header);
        frame.addView(view,new LinearLayout.LayoutParams(-1,0,1));dialog.setContentView(frame);
        final boolean[] full={false};
        Runnable resize=()->{
            boolean wide=full[0];
            android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
            window.setLayout(wide?-1:Math.min(dm.widthPixels-dp(24),dp(650)),wide?-1:(int)(dm.heightPixels*.78));
            window.getDecorView().setSystemUiVisibility(wide?View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY:0);
            shape(frame,BG,wide?0:22);
            toggle.setImageResource(getResources().getIdentifier(wide?"shrink":"expand","drawable",getPackageName()));
            toggle.setContentDescription(wide?"Выйти из полного экрана":"На весь экран");
        };
        toggle.setOnClickListener(v->{full[0]=!full[0];resize.run();reveal(header);});
        dialog.setOnKeyListener((d,key,event)->{
            if(key!=KeyEvent.KEYCODE_BACK||!full[0])return false;
            if(event.getAction()==KeyEvent.ACTION_UP)toggle.performClick();return true;
        });
        dialog.setOnDismissListener(d->{frame.removeView(view);view.destroy();});
        dialog.show();resize.run();reveal(frame);
    }
}
