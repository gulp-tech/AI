package tech.gulp.coder;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;
import org.json.*;

final class Movie {
    static void cut(Context c,Uri src,Uri dst,long from,long end,boolean silent,java.util.function.Consumer<String> progress)throws Exception{
        MediaExtractor ex=new MediaExtractor();
        try(android.os.ParcelFileDescriptor fd=c.getContentResolver().openFileDescriptor(dst,"rwt")){
            ex.setDataSource(c,src,null);
            MediaMuxer mux=new MediaMuxer(fd.getFileDescriptor(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            try{
                int video=-1,audio=-1;
                for(int i=0;i<ex.getTrackCount();i++){
                    MediaFormat f=ex.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);
                    if(video<0&&mime.startsWith("video/"))video=i;
                    if(audio<0&&!silent&&mime.startsWith("audio/"))audio=i;
                }
                if(video<0)throw new IOException("Нет видеодорожки");
                MediaFormat vf=ex.getTrackFormat(video);
                if(vf.containsKey(MediaFormat.KEY_ROTATION))mux.setOrientationHint(vf.getInteger(MediaFormat.KEY_ROTATION));
                if(vf.containsKey(MediaFormat.KEY_DURATION)&&from>=vf.getLong(MediaFormat.KEY_DURATION))throw new IOException("Начало за пределами видео");
                int v=mux.addTrack(vf),a=audio<0?-1:mux.addTrack(ex.getTrackFormat(audio));
                ex.selectTrack(video);ex.seekTo(from,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                long start=ex.getSampleTime();if(start<0||start>=end)throw new IOException("Пустой фрагмент");
                if(audio>=0){ex.selectTrack(audio);ex.seekTo(start,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);}
                mux.start();ByteBuffer data=ByteBuffer.allocateDirect(8*1024*1024);MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
                int count=0;
                while(ex.getSampleTrackIndex()>=0){
                    long t=ex.getSampleTime();int track=ex.getSampleTrackIndex();
                    if(t>=end)break;
                    if(t>=start){
                        data.clear();int n=ex.readSampleData(data,0);if(n<0)break;
                        info.set(0,n,t-start,(ex.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_SYNC)!=0?MediaCodec.BUFFER_FLAG_KEY_FRAME:0);
                        mux.writeSampleData(track==video?v:a,data,info);
                        if(track==video&&count++%60==0)progress.accept("Записываю MP4 · "+((t-start)/1000000)+" с");
                    }
                    if(!ex.advance())break;
                }
                if(count==0)throw new IOException("Нет кадров");mux.stop();
                progress.accept("Готово · начало с ключевого кадра на "+start/1000000.0+" с");
            }finally{mux.release();}
        }finally{ex.release();}
    }
    // Largest sampled change in luminance, not semantic scene recognition.
    static String inspect(Context c,Uri uri)throws Exception{
        MediaMetadataRetriever r=new MediaMetadataRetriever();
        try{
            r.setDataSource(c,uri);long ms=Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            int[] last=null;long change=0;int best=0,frames=0;
            for(int i=0;i<16;i++){
                long t=ms*i/16;Bitmap b=r.getScaledFrameAtTime(t*1000,MediaMetadataRetriever.OPTION_CLOSEST,48,48);
                if(b==null)continue;
                int[] now=new int[256];int diff=0;
                for(int j=0;j<256;j++){
                    int p=b.getPixel(j%16*b.getWidth()/16,j/16*b.getHeight()/16);
                    now[j]=((p>>16&255)+2*(p>>8&255)+(p&255))/4;
                    if(last!=null)diff+=Math.abs(now[j]-last[j]);
                }
                if(diff>best){best=diff;change=t;}last=now;frames++;b.recycle();
            }
            return "Длина: "+ms/1000.0+" с · кадров проверено: "+frames+(best==0?" · перепад не найден":"\nНаибольшая смена яркости около "+change/1000.0+" с. Проверьте для склейки.");
        }finally{r.release();}
    }
    static HttpURLConnection connect(String url)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(25000);return c;
    }
    static Map<String,String> search(String query,String key)throws Exception{
        HttpURLConnection c=connect("https://api.pexels.com/videos/search?per_page=5&query="+Uri.encode(query));
        c.setRequestProperty("Authorization",key);
        Map<String,String> out=new LinkedHashMap<>();
        try(InputStream in=c.getInputStream()){
            JSONArray hits=new JSONObject(new String(Art.read(in),"UTF-8")).getJSONArray("videos");
            for(int i=0;i<hits.length();i++){
                JSONObject hit=hits.getJSONObject(i);JSONArray files=hit.getJSONArray("video_files");
                for(int j=0;j<files.length();j++){
                    JSONObject f=files.getJSONObject(j);String link=f.optString("link");
                    if("video/mp4".equals(f.optString("file_type"))&&f.optInt("width")<=1280&&link.startsWith("https://videos.pexels.com/")){
                        out.put((i+1)+" · "+hit.getJSONObject("user").optString("name")+" · "+hit.optInt("duration")+" с · "+f.optInt("width")+" px",link);break;
                    }
                }
            }
        }finally{c.disconnect();}return out;
    }
    static File download(Context context,String link)throws Exception{
        File dest=File.createTempFile("stock-",".mp4",context.getCacheDir());HttpURLConnection c=connect(link);
        try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(dest)){
            if(c.getResponseCode()!=200)throw new IOException();
            byte[] buf=new byte[65536];int n,total=0;
            while((n=in.read(buf))!=-1){if((total+=n)>64*1024*1024)throw new IOException();out.write(buf,0,n);}
        }catch(Exception e){dest.delete();throw e;}finally{c.disconnect();}return dest;
    }
}
