package tech.gulp.coder;

import java.io.*;
import java.security.*;
import java.util.function.IntConsumer;
import java.util.zip.*;

final class ModelImport {
    private static final String HASH="cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046";
    static void extract(InputStream apk, File model, IntConsumer progress) throws IOException {
        MessageDigest sha;
        try { sha=MessageDigest.getInstance("SHA-256"); }
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
        File tmp=new File(model.getParentFile(),"weights.tmp");
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(apk,262144))){
            byte[] buffer=new byte[262144];
            long total=0;
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null){
                boolean found="assets/model.gguf".equals(entry.getName());
                if(!found){
                    int n;
                    while((n=zip.read(buffer))!=-1){
                        total+=n;
                        if(total>67108864L)throw new IOException("Выберите полный APK NovaAI с моделью Lite");
                    }
                    continue;
                }
                long bytes=0;int last=-1;
                try(OutputStream out=new FileOutputStream(tmp)){
                    int n;
                    while((n=zip.read(buffer))!=-1){
                        bytes+=n;
                        if(bytes>1200000000L)throw new IOException("Неизвестная модель");
                        int pct=(int)(bytes*100/1120000000L);
                        if(pct!=last){progress.accept(pct);last=pct;}
                        sha.update(buffer,0,n);out.write(buffer,0,n);
                    }
                }
                StringBuilder digest=new StringBuilder();
                for(byte b:sha.digest())digest.append(String.format("%02x",b&255));
                if(!HASH.contentEquals(digest))throw new IOException("Модель повреждена или не подходит");
                if(!tmp.renameTo(model))throw new IOException("Проверьте свободное место");
                return;
            }
            throw new IOException("В файле нет модели NovaAI");
        }finally{tmp.delete();}
    }
}
