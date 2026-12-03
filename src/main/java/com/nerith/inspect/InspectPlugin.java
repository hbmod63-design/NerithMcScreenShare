package com.nerith.inspect;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class InspectPlugin extends JavaPlugin {

    private InspectManager manager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        manager = new InspectManager(this);

        InspectCommands commands = new InspectCommands(manager);
        for (String name : new String[]{"ss", "ssloc", "ssback", "unss", "admit", "discord"}) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(commands);
                cmd.setTabCompleter(commands);
            }
        }

        getServer().getPluginManager().registerEvents(new InspectListener(this, manager), this);
        getLogger().info("NerithInspect enabled.");
    }
}
