package tech.gulp.coder;
import java.io.*;
import java.nio.file.*;
public class PackTest {
    public static void main(String[] args)throws Exception{
        try(InputStream in=new FileInputStream("assets/template.bin")){
            Files.write(Paths.get("test.jar"),Packs.command(in,"hello","Привет"));
        }
        Files.write(Paths.get("test.mcpack"),Packs.bedrock("console.log('ok')"));
    }
}
