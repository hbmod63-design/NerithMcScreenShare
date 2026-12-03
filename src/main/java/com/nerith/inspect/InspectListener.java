package com.nerith.inspect;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Locale;

public final class InspectListener implements Listener {

    private final InspectPlugin plugin;
    private final InspectManager manager;

    public InspectListener(InspectPlugin plugin, InspectManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        String msg = PlainTextComponentSerializer.plainText()
                .serialize(event.message())
                .trim()
                .toLowerCase(Locale.ROOT);

        if (!msg.equals("ss") && !msg.equals("admit")) return;

        Player player = event.getPlayer();
        boolean isSs = msg.equals("ss");

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (isSs) {
                manager.answerSs(player);
            } else {
                manager.admit(player);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.handleQuit(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        manager.handleJoin(event.getPlayer());
    }
}
