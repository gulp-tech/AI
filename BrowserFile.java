package tech.gulp.coder;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.UUID;

/** Share just one rendered document via temporary read permission. */
public final class BrowserFile extends ContentProvider {
    static Uri create(Context context,String source)throws IOException{
        File dir=new File(context.getCacheDir(),"preview");dir.mkdirs();
        File[] old=dir.listFiles();
        if(old!=null)for(File f:old)if(f.lastModified()<System.currentTimeMillis()-86400000L)f.delete();
        File target=new File(dir,UUID.randomUUID()+".html");
        try(FileOutputStream out=new FileOutputStream(target)){out.write(source.getBytes("UTF-8"));}
        return Uri.parse("content://"+context.getPackageName()+".preview/"+target.getName());
    }
    File file(Uri uri){
        String path=uri.getLastPathSegment();
        if(path==null||!path.matches("[a-f0-9-]{36}\\.(html|apk)"))throw new IllegalArgumentException();
        return new File(new File(getContext().getCacheDir(),"preview"),path);
    }
    public boolean onCreate(){return true;}
    public String getType(Uri u){return file(u).getName().endsWith(".apk")?"application/vnd.android.package-archive":"text/html";}
    public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
        if(!mode.equals("r"))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri u,String[] projection,String where,String[] args,String sort){
        MatrixCursor c=new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE});
        c.addRow(new Object[]{file(u).getName().endsWith(".apk")?"NovaAI.apk":"Nova.html",file(u).length()});return c;
    }
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
}
