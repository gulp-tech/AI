package tech.gulp.coder;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
public class BuildTest{
    public static void main(String[] args)throws Exception{
        KeyStore ks=KeyStore.getInstance("PKCS12");char[] pw="android".toCharArray();
        try(InputStream in=new FileInputStream("preview.jks")){ks.load(in,pw);}
        byte[] apk=ApkBuilder.build(new FileInputStream("assets/player.bin"),"Моя Змейка",new String(Files.readAllBytes(Paths.get("runtime/snake.html")),"UTF-8"),null,(PrivateKey)ks.getKey("preview",pw),(X509Certificate)ks.getCertificate("preview"));
        Files.write(Paths.get("Snake.apk"),apk);
    }
}
