package tech.gulp.coder;

import android.content.Context;
import android.graphics.*;
import android.security.keystore.*;
import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.Locale;
import javax.security.auth.x500.X500Principal;

final class DeviceBuild {
    static final int[] COLORS={0xff6545ce,0xff076db8,0xff03796d,0xffbc415f,0xffc35214};
    static Bitmap icon(String title,int color){
        Bitmap b=Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0,0,190,190,color,Color.rgb(Color.red(color)/2,Color.green(color)/2,Color.blue(color)/2),Shader.TileMode.CLAMP));
        canvas.drawRoundRect(0,0,192,192,44,44,paint);paint.setShader(null);
        paint.setColor(0x20ffffff);canvas.drawCircle(25,4,105,paint);canvas.drawCircle(182,170,61,paint);
        paint.setTextAlign(Paint.Align.CENTER);paint.setColor(Color.WHITE);paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextSize(99);
        String initial=title.isEmpty()?"N":title.substring(0,title.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
        canvas.drawText(initial,96,96-(paint.ascent()+paint.descent())/2,paint);return b;
    }
    static byte[] build(Context context,String title,String html,int color)throws Exception{
        String alias="nova.export.1";
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(!store.containsAlias(alias)){
            KeyPairGenerator generator=KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA,"AndroidKeyStore");
            generator.initialize(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_SIGN|KeyProperties.PURPOSE_VERIFY)
                .setKeySize(2048).setDigests(KeyProperties.DIGEST_SHA256).setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                .setCertificateSubject(new X500Principal("CN=Nova Local Apps")).build());
            generator.generateKeyPair();
        }
        ByteArrayOutputStream png=new ByteArrayOutputStream();icon(title,color).compress(Bitmap.CompressFormat.PNG,100,png);
        return ApkBuilder.build(context.getAssets().open("player.bin"),title,html,png.toByteArray(),(PrivateKey)store.getKey(alias,null),(X509Certificate)store.getCertificate(alias));
    }
}
