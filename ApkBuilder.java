package tech.gulp.coder;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.zip.*;

/** Builds a single offline WebView application, not a general Android compiler. */
final class ApkBuilder {
    static final String PLACEHOLDER="NovaTitlePlaceholder0123456789AB";
    static String packageName(String name)throws Exception{
        byte[] hash=MessageDigest.getInstance("SHA-256").digest(name.getBytes(StandardCharsets.UTF_8));
        StringBuilder id=new StringBuilder("app.nova.p");
        for(int i=0;i<8;i++)id.append(String.format(Locale.ROOT,"%02x",hash[i]&255));
        return id.toString();
    }
    // Binary XML uses a UTF-16 string pool. Leave the offsets of other entries intact.
    static void replace(byte[] xml,String original,String value)throws IOException{
        byte[] src=original.getBytes(StandardCharsets.UTF_16LE),dst=value.getBytes(StandardCharsets.UTF_16LE);
        for(int i=2;i<=xml.length-src.length;i++){
            if((xml[i-2]&255)!=original.length()||xml[i-1]!=0)continue;
            int k=0;while(k<src.length&&xml[i+k]==src[k])k++;
            if(k!=src.length)continue;
            xml[i-2]=(byte)value.length();Arrays.fill(xml,i,i+src.length,(byte)0);
            System.arraycopy(dst,0,xml,i,dst.length);return;
        }
        throw new IOException("Неизвестный формат манифеста");
    }
    private static void put(ZipOutputStream z,String name,byte[] data)throws IOException{
        z.putNextEntry(new ZipEntry(name));z.write(data);z.closeEntry();
    }
    static byte[] build(InputStream template,String title,String html,byte[] icon,PrivateKey key,X509Certificate cert)throws Exception{
        if(title.trim().isEmpty()||title.length()>PLACEHOLDER.length()||title.matches("(?s).*[\\p{Cntrl}/\\\\].*"))throw new IOException("Название: от 1 до 32 знаков без / и \\");
        if(html.trim().isEmpty()||html.length()>1000000)throw new IOException("Проверьте размер HTML");
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();boolean manifest=false,dex=false;
        Map<String,byte[]> entries=new LinkedHashMap<>();
        try(ZipInputStream in=new ZipInputStream(template)){
            ZipEntry entry;byte[] buf=new byte[8192];
            while((entry=in.getNextEntry())!=null){
                String path=entry.getName();if(!path.equals("AndroidManifest.xml")&&!path.equals("classes.dex")&&!path.equals("resources.arsc")&&!path.equals("res/drawable/badge.png"))continue;
                ByteArrayOutputStream chunk=new ByteArrayOutputStream();int n;while((n=in.read(buf))!=-1)chunk.write(buf,0,n);
                byte[] data=chunk.toByteArray();
                if(path.equals("AndroidManifest.xml")){
                    replace(data,"app.nova.p0000000000000000",packageName(title));replace(data,PLACEHOLDER,title);manifest=true;
                }else if(path.equals("classes.dex"))dex=true;
                entries.put(path,data);
            }
        }
        try(ZipOutputStream out=new ZipOutputStream(bytes)){
            // resources.arsc must be stored and aligned to 4 bytes. First local header: 30+14.
            byte[] table=entries.remove("resources.arsc");
            byte[] pkg="app.nova.p0000000000000000".getBytes(StandardCharsets.UTF_16LE);
            for(int i=0;i<=table.length-pkg.length;i++){
                int n=0;while(n<pkg.length&&table[i+n]==pkg[n])n++;
                if(n==pkg.length){System.arraycopy(packageName(title).getBytes(StandardCharsets.UTF_16LE),0,table,i,n);break;}
            }
            ZipEntry res=new ZipEntry("resources.arsc");CRC32 crc=new CRC32();crc.update(table);
            res.setMethod(ZipEntry.STORED);res.setSize(table.length);res.setCompressedSize(table.length);res.setCrc(crc.getValue());
            out.putNextEntry(res);out.write(table);out.closeEntry();
            if(icon!=null)entries.put("res/drawable/badge.png",icon);
            for(Map.Entry<String,byte[]> item:entries.entrySet())put(out,item.getKey(),item.getValue());
            put(out,"assets/index.html",html.getBytes(StandardCharsets.UTF_8));
        }
        if(!manifest||!dex)throw new IOException("Нет шаблона приложения");
        return sign(bytes.toByteArray(),key,cert);
    }
    // APK Signature Scheme v2, RSA PKCS#1 v1.5 with SHA-256, little-endian lengths.
    static byte[] le(int v){return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array();}
    static byte[] wide(long v){return ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(v).array();}
    static byte[] join(byte[]... parts){int n=0;for(byte[] p:parts)n+=p.length;byte[] r=new byte[n];int i=0;for(byte[] p:parts){System.arraycopy(p,0,r,i,p.length);i+=p.length;}return r;}
    static byte[] field(byte[] b){return join(le(b.length),b);}
    static byte[] sign(byte[] apk,PrivateKey key,X509Certificate cert)throws Exception{
        int end=apk.length-22;
        ByteBuffer zip=ByteBuffer.wrap(apk).order(ByteOrder.LITTLE_ENDIAN);
        if(zip.getInt(end)!=0x06054b50)throw new IOException("Неверный архив");
        int cd=zip.getInt(end+16);
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        ByteArrayOutputStream chunks=new ByteArrayOutputStream();
        int start=0;
        for(int limit:new int[]{cd,end,apk.length})while(start<limit){
            int size=Math.min(1<<20,limit-start);sha.update((byte)0xa5);sha.update(le(size));sha.update(apk,start,size);
            chunks.write(sha.digest());start+=size;
        }
        byte[] digest=sha.digest(join(new byte[]{0x5a},le(chunks.size()/32),chunks.toByteArray()));
        byte[] alg=le(0x0103);
        byte[] data=join(field(field(join(alg,field(digest)))),field(field(cert.getEncoded())),le(0));
        Signature signer=Signature.getInstance("SHA256withRSA");signer.initSign(key);signer.update(data);byte[] sig=signer.sign();
        Signature verify=Signature.getInstance("SHA256withRSA");verify.initVerify(cert.getPublicKey());verify.update(data);
        if(!verify.verify(sig))throw new IOException("Ошибка подписи");
        byte[] record=join(field(data),field(field(join(alg,field(sig)))),field(cert.getPublicKey().getEncoded()));
        byte[] pair=join(le(0x7109871a),field(field(record)));
        byte[] length=wide(8+pair.length+24);
        byte[] block=join(length,wide(pair.length),pair,length,"APK Sig Block 42".getBytes(StandardCharsets.US_ASCII));
        zip.putInt(end+16,cd+block.length);
        return join(Arrays.copyOf(apk,cd),block,Arrays.copyOfRange(apk,cd,apk.length));
    }
}
