package tech.gulp.coder;
import java.io.*;
import java.util.zip.*;
public class ImportTest {
    public static void main(String[] args)throws Exception{
        File out=new File("test-model.gguf");
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){
            zip.putNextEntry(new ZipEntry("assets/model.gguf"));zip.write(42);
        }
        try{ModelImport.extract(new ByteArrayInputStream(bytes.toByteArray()),out,p->{});throw new AssertionError();}
        catch(IOException expected){assert !out.exists();}
        ModelImport.extract(new FileInputStream(args[0]),out,p->{});
        assert out.length()>1000000000L;
        out.delete();
    }
}
