package tech.gulp.coder;

import android.app.Dialog;
import android.content.DialogInterface;
import android.view.*;
import android.widget.*;
import java.util.*;

/** In-app modal, with one scrolling surface even for long forms. */
final class Sheet extends Dialog {
    final Main host;
    final LinearLayout panel;
    final Map<Integer,TextView> buttons=new HashMap<>();
    Sheet(Main h){
        super(h,h.light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
        host=h;panel=h.box(false);h.surface(panel,26);h.pad(panel,18,14);
        Window w=getWindow();w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.52f);
        w.setGravity(Gravity.BOTTOM);w.setWindowAnimations(0);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ScrollView scroll=new ScrollView(h);scroll.setVerticalScrollBarEnabled(false);scroll.addView(panel);
        h.pad(scroll,10,12);setContentView(scroll);setCanceledOnTouchOutside(true);
    }
    public void show(){
        super.show();getWindow().setLayout(Math.min(host.dp(510),host.getResources().getDisplayMetrics().widthPixels),-2);
        host.reveal(panel);
    }
    TextView getButton(int id){return buttons.get(id);}
    static final class Builder {
        final Main h;final Sheet d;
        String title,message;View form;String[] items;DialogInterface.OnClickListener choose;
        final Map<Integer,String> captions=new HashMap<>();
        final Map<Integer,DialogInterface.OnClickListener> handlers=new HashMap<>();
        Builder(Main host){h=host;d=new Sheet(h);}
        Builder setTitle(String s){title=s;return this;}
        Builder setMessage(String s){message=s;return this;}
        Builder setView(View v){form=v;return this;}
        Builder setItems(String[] s,DialogInterface.OnClickListener l){items=s;choose=l;return this;}
        Builder setOnCancelListener(DialogInterface.OnCancelListener l){d.setOnCancelListener(l);return this;}
        Builder button(int id,String text,DialogInterface.OnClickListener l){captions.put(id,text);handlers.put(id,l);return this;}
        Builder setPositiveButton(String s,DialogInterface.OnClickListener l){return button(-1,s,l);}
        Builder setNegativeButton(String s,DialogInterface.OnClickListener l){return button(-2,s,l);}
        Builder setNeutralButton(String s,DialogInterface.OnClickListener l){return button(-3,s,l);}
        void close(int id,DialogInterface.OnClickListener l){d.dismiss();if(l!=null)l.onClick(d,id);}
        Sheet create(){
            LinearLayout p=d.panel;
            TextView heading=h.label(title,21,h.WHITE);heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);h.pad(heading,6,10);p.addView(heading);
            if(message!=null){TextView t=h.label(message,15,h.MUTED);h.pad(t,6,8);p.addView(t);}
            if(items!=null)for(int i=0;i<items.length;i++){
                int index=i;TextView t=h.action(items[i],()->close(index,choose));t.setTextColor(h.WHITE);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);t.setMinHeight(h.dp(50));p.addView(t);
                View line=new View(h);line.setBackgroundColor(h.light?0x13000000:0x18ffffff);p.addView(line,-1,h.dp(1));
            }
            if(form instanceof ScrollView){ScrollView s=(ScrollView)form;form=s.getChildAt(0);s.removeAllViews();}
            if(form!=null)p.addView(form);
            for(int id:new int[]{-1,-3,-2})if(captions.containsKey(id)){
                TextView b=h.action(captions.get(id),()->close(id,handlers.get(id)));b.setMinHeight(h.dp(48));
                if(id==-1){h.shape(b,0xff5145bc,16);b.setTextColor(-1);}
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=h.dp(6);p.addView(b,lp);d.buttons.put(id,b);
            }
            return d;
        }
        void show(){create().show();}
    }
}
