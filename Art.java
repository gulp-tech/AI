package tech.gulp.coder;

import android.graphics.*;
import java.net.*;
import java.io.*;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Art {
    static Bitmap generate(String prompt,String model,String key)throws Exception{
        JSONObject req=new JSONObject().put("model",model)
            .put("messages",new JSONArray().put(Cloud.message("user",prompt)))
            .put("modalities",new JSONArray().put("image").put("text"));
        HttpURLConnection c=(HttpURLConnection)new URL("https://openrouter.ai/api/v1/chat/completions").openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(150000);
            c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
            c.setRequestProperty("Authorization","Bearer "+key);
            try(OutputStream out=c.getOutputStream()){out.write(req.toString().getBytes(UTF_8));}
            int status=c.getResponseCode();if(status!=200)throw new IOException(Cloud.error(status));
            String url;
            try(InputStream stream=c.getInputStream()){
                url=new JSONObject(new String(read(stream),UTF_8)).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getJSONArray("images").getJSONObject(0).getJSONObject("image_url").getString("url");
            }
            int i=url.indexOf(",");
            if(i<0||!url.startsWith("data:image/")||!url.substring(0,i).endsWith(";base64"))throw new IOException("Нет встроенного изображения");
            return decode(android.util.Base64.decode(url.substring(i+1),0));
        }finally{c.disconnect();}
    }
    static byte[] read(InputStream in)throws IOException{
        ByteArrayOutputStream buf=new ByteArrayOutputStream();byte[] block=new byte[8192];int n;
        while((n=in.read(block))!=-1){
            if(buf.size()+n>12*1024*1024)throw new IOException("Лимит входных данных — 12 МБ");
            buf.write(block,0,n);
        }
        return buf.toByteArray();
    }
    static Bitmap decode(byte[] bytes)throws IOException{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);o.inJustDecodeBounds=false;o.inSampleSize=1;
        while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>2048)o.inSampleSize*=2;
        Bitmap b=BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
        if(b==null)throw new IOException("Не удалось открыть изображение");return b;
    }
    static Bitmap tile(Bitmap src,int size){
        if(size==0)return src;
        int w=src.getWidth(),h=src.getHeight(),s=Math.min(w,h);
        return Bitmap.createScaledBitmap(Bitmap.createBitmap(src,(w-s)/2,(h-s)/2,s,s),size,size,false);
    }
    static Bitmap preview(Bitmap tile){
        int s=tile.getWidth();Bitmap out=Bitmap.createBitmap(s*3,s*3,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(out);
        for(int y=0;y<3;y++)for(int x=0;x<3;x++)c.drawBitmap(tile,x*s,y*s,null);
        return out;
    }
}
