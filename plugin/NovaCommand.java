package nova;
import java.io.*;
import org.bukkit.command.*;
import org.bukkit.plugin.java.JavaPlugin;
public final class NovaCommand extends JavaPlugin {
    @Override public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args){
        try(BufferedReader r=new BufferedReader(new InputStreamReader(getResource("reply.txt"),"UTF-8"))){
            String line;while((line=r.readLine())!=null)sender.sendMessage(line);
            return true;
        }catch(IOException e){return false;}
    }
}
