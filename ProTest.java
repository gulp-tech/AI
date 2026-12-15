package tech.gulp.coder;
import java.io.*;
import java.nio.file.Files;
public class ProTest {
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("nova").toFile();File model=new File(dir,"test");
        ProModel p=new ProModel(model,3,"ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",()->false,s->{});
        try{p.copy(new ByteArrayInputStream(new byte[]{97}),0);throw new AssertionError();}catch(EOFException ok){}
        assert p.part.length()==1&&!model.exists();
        p.install(new ByteArrayInputStream(new byte[]{98,99}),1);assert model.length()==3;
        p.copy(new ByteArrayInputStream(new byte[]{0,1,2}),0);
        try{p.verify();throw new AssertionError();}catch(IOException ok){}
        assert !p.part.exists()&&Files.readAllBytes(model.toPath())[0]==97;
        model.delete();p.install(new ByteArrayInputStream(new byte[]{97,98,99}),0);assert model.length()==3;model.delete();dir.delete();
    }
}
