package org.bukkit.plugin.java;
import org.bukkit.command.*;
public abstract class JavaPlugin {
    public java.io.InputStream getResource(String name){return getClass().getResourceAsStream("/"+name);}
    public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args){return false;}
}
