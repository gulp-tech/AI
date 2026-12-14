package tech.gulp.coder;

import android.app.*;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import android.webkit.*;
import java.io.*;
import java.util.concurrent.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public class Main extends Activity {
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    volatile Process engine;
    volatile boolean stopped;
    File model;
    TextView status;
    EditText task, code, name;
    Button run, load;
    Spinner mode;
    String[] modes = {"HTML · игра", "Python", "Java · Paper / Bukkit", "Bedrock · Script API", "Python · бот", "Другое"};
    String[] names = {"game.html", "main.py", "Main.java", "main.js", "bot.py", "code.txt"};
    LinearLayout root;

    LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        root.addView(r,-1,-2);
        return r;
    }
    Button button(LinearLayout r, String label, Runnable action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(14);
        b.setOnClickListener(v -> action.run());
        r.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        return b;
    }
    EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(15);
        e.setGravity(Gravity.TOP);
        e.setTypeface(Typeface.MONOSPACE);
        return e;
    }
    public void onCreate(Bundle state) {
        super.onCreate(state);
        model = new File(getFilesDir(),"coder.gguf");
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff10161f);
        int p = (int)(14*getResources().getDisplayMetrics().density);
        root.setPadding(p,p,p,p);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(p,p+i.getSystemWindowInsetTop(),p,p+i.getSystemWindowInsetBottom());
            return i;
        });
        setContentView(root);
        TextView title = new TextView(this);
        title.setText("Gulp Code   /   LOCAL");
        title.setTextSize(21);
        title.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
        root.addView(title);
        status = new TextView(this);
        status.setTextColor(0xff78e6bf);
        status.setText(model.exists()?"Модель импортирована":"Выберите Qwen2.5-Coder-Instruct GGUF");
        root.addView(status);
        LinearLayout files = row();
        load = button(files,"Модель GGUF",()->pick(1));
        button(files,"Открыть код",()->pick(2));
        mode = new Spinner(this);
        mode.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,modes));
        root.addView(mode,-1,-2);
        task = field("Задача, версия API, требования…");
        task.setMinLines(2);
        task.setMaxLines(3);
        root.addView(task,-1,-2);
        LinearLayout controls = row();
        run = button(controls,"Создать / исправить",this::generate);
        button(controls,"Стоп",this::stop);
        code = field("Редактор · код отсюда попадёт в запрос и будет заменён ответом");
        code.setTextColor(0xffd6e6ff);
        root.addView(code,new LinearLayout.LayoutParams(-1,0,1));
        name = field("Имя файла");
        name.setSingleLine();
        root.addView(name,-1,-2);
        mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(AdapterView<?> a) {}
            public void onItemSelected(AdapterView<?> a, View v,int n,long id){ name.setText(names[n]); }
        });
        LinearLayout actions = row();
        button(actions,"▶ HTML",this::preview);
        button(actions,"Сохранить",()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE,name.getText().toString()),3));
        if(!model.exists()) new AlertDialog.Builder(this).setTitle("Локальная модель")
            .setMessage("Скачайте Qwen2.5-Coder-1.5B-Instruct Q4_K_M в формате GGUF отдельно. Разрешить чтение выбранного файла для копирования в приложение? Доступа ко всему телефону не требуется.")
            .setPositiveButton("Выбрать",(d,w)->pick(1)).setNegativeButton("Позже",null).show();
    }
    void pick(int id) {
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),id);
    }
    interface Work { String execute() throws Exception; }
    void work(String label,Work job) {
        status.setText(label);
        run.setEnabled(false);
        load.setEnabled(false);
        code.setEnabled(false);
        worker.execute(()->{
            String result;
            try { result=job.execute(); }
            catch(Exception e){ result="Ошибка: "+e.getMessage(); }
            String message=result;
            runOnUiThread(()->{
                status.setText(message);
                run.setEnabled(true);
                load.setEnabled(true);
                code.setEnabled(true);
            });
        });
    }
    protected void onActivityResult(int id,int result,Intent data) {
        super.onActivityResult(id,result,data);
        if(result!=RESULT_OK || data==null || data.getData()==null)return;
        Uri uri=data.getData();
        String text=code.getText().toString();
        work("Работа с файлом…",()->{
            if(id==3){
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){out.write(text.getBytes(UTF_8));}
                return "Сохранено";
            }
            try(InputStream in=getContentResolver().openInputStream(uri)){
                if(id==1){
                    File tmp=new File(getFilesDir(),"import.tmp");
                    try {
                        try(FileOutputStream out=new FileOutputStream(tmp)){
                            byte[] buf=new byte[65536];
                            new DataInputStream(in).readFully(buf,0,4);
                            if(!"GGUF".equals(new String(buf,0,4,UTF_8)))throw new IOException("Нужен GGUF");
                            out.write(buf,0,4);
                            int n;
                            while((n=in.read(buf))!=-1)out.write(buf,0,n);
                        }
                        if(!tmp.renameTo(model))throw new IOException("Не удалось заменить модель");
                    } finally {tmp.delete();}
                    return "GGUF импортирован";
                }
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                byte[] buf=new byte[4096];
                int n;
                while((n=in.read(buf))!=-1){
                    if(out.size()+n>131072)throw new IOException("Лимит файла 128 КиБ");
                    out.write(buf,0,n);
                }
                runOnUiThread(()->code.setText(new String(out.toByteArray(),UTF_8)));
                return "Код открыт";
            }
        });
    }
    void generate(){
        if(!model.exists()){pick(1);return;}
        String request=task.getText().toString().trim();
        if(request.isEmpty()){task.setError("Опишите задачу");return;}
        String prompt="<|im_start|>system\nYou are an expert programmer. Output only a complete single source file without markdown. For HTML inline CSS and JS. Never include secrets.<|im_end|>\n<|im_start|>user\n"+mode.getSelectedItem()+"\n"+request+"\nExisting file:\n"+code.getText()+"<|im_end|>\n<|im_start|>assistant\n";
        if(prompt.getBytes(UTF_8).length>12000){status.setText("Сократите запрос и код до 12 КБ");return;}
        stopped=false;
        work("Генерация на CPU…",()->{
            Process proc=new ProcessBuilder(getApplicationInfo().nativeLibraryDir+"/libcoder.so","-m",model.getPath(),"-ngl","0","-n","2048",prompt)
                .redirectError(new File("/dev/null")).start();
            engine=proc;
            if(stopped)proc.destroyForcibly();
            StringBuilder answer=new StringBuilder();
            try(Reader reader=new InputStreamReader(proc.getInputStream(),UTF_8)){
                char[] buf=new char[512];
                int n;
                while((n=reader.read(buf))!=-1){
                    answer.append(buf,0,n);
                    int size=answer.length();
                    runOnUiThread(()->status.setText("Получено символов: "+size));
                }
                int exit=proc.waitFor();
                if(stopped)return "Остановлено";
                if(exit!=0 || answer.toString().trim().isEmpty())return "Сбой модели. Проверьте GGUF и свободную ОЗУ";
                String src=answer.toString().trim().replaceFirst("^```[^\\n]*\\n","").replaceFirst("```$","");
                runOnUiThread(()->code.setText(src));
                return "Проверьте результат перед запуском";
            }finally{proc.destroy();engine=null;}
        });
    }
    void stop(){stopped=true; Process p=engine;if(p!=null)p.destroyForcibly();}
    protected void onDestroy(){stop();worker.shutdownNow();super.onDestroy();}
    void preview(){
        WebView view=new WebView(this);
        WebSettings settings=view.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        settings.setJavaScriptEnabled(true);
        view.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
        });
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        dialog.setContentView(view);
        dialog.setOnDismissListener(d->{dialog.setContentView(new View(this));view.destroy();});
        dialog.show();
        view.loadDataWithBaseURL(null,code.getText().toString(),"text/html","UTF-8",null);
    }
}
