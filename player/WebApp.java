package nova.player;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.Scanner;

/** Offline host. No Android bridge, network permission, file access or external navigation. */
public final class WebApp extends Activity {
    WebView web;
    public void onCreate(Bundle state){
        super.onCreate(state);
        web=new WebView(this);
        FrameLayout root=new FrameLayout(this);root.addView(web);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        setContentView(root);
        WebSettings s=web.getSettings();s.setAllowFileAccess(false);s.setAllowContentAccess(false);
        s.setBlockNetworkLoads(true);s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
        });
        try(Scanner sc=new Scanner(getAssets().open("index.html"),"UTF-8")){
            String html=sc.useDelimiter("\\A").next();
            String policy="<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data: blob:; media-src data: blob:; font-src data:; form-action 'none'; base-uri 'none'\">";
            web.loadDataWithBaseURL("https://offline.invalid/",policy+html,"text/html","UTF-8",null);
        }catch(IOException e){finish();}
    }
    protected void onPause(){web.onPause();super.onPause();}
    protected void onResume(){super.onResume();web.onResume();}
    protected void onDestroy(){web.destroy();super.onDestroy();}
}
