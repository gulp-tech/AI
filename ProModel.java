package tech.gulp.coder;

import java.io.*;
import java.net.*;
import java.security.*;
import java.util.Locale;
import java.util.function.*;
import java.util.concurrent.CancellationException;

/** A partial download never becomes the active model before SHA-256 verification. */
final class ProModel {
    static final long SIZE=4683074336L;
    static final String SHA="1664fccab734674a50763490a8c6931b70e3f2f8ec10031b54806d30e5f956b6";
    static final String URL_STR="https://huggingface.co/bartowski/Qwen2.5-Coder-7B-Instruct-GGUF/resolve/1f629da0c8bed16b9e50cee91c70693650e66c35/Qwen2.5-Coder-7B-Instruct-Q4_K_M.gguf";
    static final long LITE_SIZE=1117320768L;
    static final String LITE_SHA="cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046";
    static final String LITE_URL="https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/f86cb2c1fa58255f8052cc32aeede1b7482d4361/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf";
    final File part,model;
    final String label;
    final long size;
    final String hash;
    final BooleanSupplier stopped;
    final Consumer<String> report;
    ProModel(File file,long size,String hash,BooleanSupplier stopped,Consumer<String> report){
        label=LITE_SHA.equals(hash)?"Lite":"Pro";this.model=file;this.part=new File(file.getPath()+".part");this.size=size;this.hash=hash;
        this.stopped=stopped;this.report=report;
    }
    void check(){if(stopped.getAsBoolean())throw new CancellationException();}
    void transfer(InputStream input,long offset,OutputStream output,String label)throws IOException{
        byte[] buffer=new byte[262144];long last=-1;int n;
        while((n=input.read(buffer))!=-1){
            check();offset+=n;
            if(offset>size)throw new IOException("Неверный размер файла");
            output.write(buffer,0,n);
            long percent=offset*100/size;
            if(percent!=last){last=percent;report.accept(label+" · "+percent+"%");}
        }
        if(offset!=size)throw new EOFException("Передача прервана. Повторите загрузку для продолжения");
    }
    void copy(InputStream input,long offset)throws IOException{
        if(offset!=0&&offset!=part.length())throw new IOException("Неверная позиция загрузки");
        if(part.getParentFile().getUsableSpace()+part.length()<size+268435456L)throw new IOException("Недостаточно места для модели");
        try(OutputStream out=new FileOutputStream(part,offset>0)){
            transfer(input,offset,out,"Загрузка "+label);
        }
    }
    // Digest bytes as they arrive. Only a resumed prefix requires a disk read.
    void install(InputStream input,long offset)throws IOException{
        if(offset!=0&&offset!=part.length())throw new IOException("Позиция загрузки изменилась");
        if(part.getParentFile().getUsableSpace()+part.length()<size+268435456L)throw new IOException("Недостаточно места для модели");
        MessageDigest digest;
        try{digest=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
        if(offset>0){
            report.accept("Проверка сохранённой части…");
            try(InputStream prefix=new FileInputStream(part)){
                byte[] buf=new byte[524288];int n;
                while((n=prefix.read(buf))!=-1){check();digest.update(buf,0,n);}
            }
        }
        try(OutputStream out=new DigestOutputStream(new BufferedOutputStream(new FileOutputStream(part,offset>0),524288),digest)){
            transfer(input,offset,out,"Загрузка "+label);
        }
        publish(digest);
    }
    void verify()throws IOException{
        MessageDigest digest;
        try{digest=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
        try(InputStream in=new FileInputStream(part)){
            transfer(in,0,new OutputStream(){
                public void write(int b){digest.update((byte)b);}
                public void write(byte[] bytes,int start,int count){digest.update(bytes,start,count);}
            },"Проверка "+label);
        }
        publish(digest);
    }
    void publish(MessageDigest digest)throws IOException{
        StringBuilder actual=new StringBuilder();
        for(byte b:digest.digest())actual.append(String.format(Locale.ROOT,"%02x",b&255));
        if(!hash.contentEquals(actual)){part.delete();throw new IOException("Неверная модель или файл повреждён");}
        check();if(!part.renameTo(model))throw new IOException("Не удалось сохранить модель");
    }
    void download()throws IOException{
        for(int attempt=0;;attempt++){
            try{downloadOnce();return;}
            catch(SocketException|SocketTimeoutException|EOFException|UnknownHostException e){
                check();if(attempt>=3)throw e;
                report.accept("Связь прервалась · повтор "+(attempt+1)+"/3");
                try{Thread.sleep(1500L<<attempt);}catch(InterruptedException interrupted){throw new CancellationException();}
            }
        }
    }
    void downloadOnce()throws IOException{
        long offset=part.length();if(offset==size){verify();return;}
        URL url=new URL(LITE_SHA.equals(hash)?LITE_URL:URL_STR);
        for(int hops=0;hops<8;hops++){
            check();
            if(!url.getProtocol().equals("https"))throw new IOException("Небезопасное перенаправление");
            HttpURLConnection conn=(HttpURLConnection)url.openConnection();
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(20000);conn.setReadTimeout(35000);
            conn.setRequestProperty("Accept-Encoding","identity");
            if(offset>0)conn.setRequestProperty("Range","bytes="+offset+"-");
            try{
                int code=conn.getResponseCode();
                if(code>=300&&code<400&&conn.getHeaderField("Location")!=null){url=new URL(url,conn.getHeaderField("Location"));continue;}
                if(code==200)offset=0;
                else if(code!=206||!String.valueOf(conn.getHeaderField("Content-Range")).startsWith("bytes "+offset+"-"))throw new IOException("Сервер: "+code);
                try(InputStream in=conn.getInputStream()){install(in,offset);}
            }finally{conn.disconnect();}
            return;
        }
        throw new IOException("Слишком много перенаправлений");
    }
}
