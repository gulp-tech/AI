package tech.gulp.coder;
import java.io.*;
import java.util.UUID;
import java.util.zip.*;
import static java.nio.charset.StandardCharsets.UTF_8;
final class Packs {
    static void entry(ZipOutputStream out,String name,String value)throws IOException{
        out.putNextEntry(new ZipEntry(name));out.write(value.getBytes(UTF_8));out.closeEntry();
    }
    static byte[] command(InputStream template,String command,String response)throws IOException{
        if(!command.matches("[a-z][a-z0-9_]{0,30}")||response.trim().isEmpty())throw new IOException("Укажите команду и текст");
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream out=new ZipOutputStream(bytes)){
            entry(out,"plugin.yml","name: Nova_"+command+"\nversion: '1.0'\nmain: nova.NovaCommand\napi-version: '1.16'\ncommands:\n  "+command+":\n    description: NovaAI command\n");
            entry(out,"reply.txt",response);
            out.putNextEntry(new ZipEntry("nova/NovaCommand.class"));
            byte[] buf=new byte[4096];int n;while((n=template.read(buf))!=-1)out.write(buf,0,n);
        }
        return bytes.toByteArray();
    }
    static byte[] bedrock(String code)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream out=new ZipOutputStream(bytes)){
            entry(out,"manifest.json","{\"format_version\":2,\"header\":{\"name\":\"NovaAI\",\"description\":\"NovaAI Script\",\"version\":[1,0,0],\"min_engine_version\":[1,21,0],\"uuid\":\""+UUID.randomUUID()+"\"},\"modules\":[{\"type\":\"script\",\"language\":\"javascript\",\"entry\":\"scripts/main.js\",\"version\":[1,0,0],\"uuid\":\""+UUID.randomUUID()+"\"}],\"dependencies\":[{\"module_name\":\"@minecraft/server\",\"version\":\"1.11.0\"}]}");
            entry(out,"scripts/main.js",code);
        }
        return bytes.toByteArray();
    }
}
