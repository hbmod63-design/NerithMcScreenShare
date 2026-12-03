package com.nerith.inspect;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class InspectCommands implements CommandExecutor, TabCompleter {

    private static final String DISCORD_URL = "https://discord.gg/nerithmc";

    private final InspectManager manager;

    public InspectCommands(InspectManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);

        if (name.equals("discord")) {
            handleDiscord(sender);
            return true;
        }

        if (!(sender instanceof Player staff)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        switch (name) {
            case "ss" -> handleList(staff);

            case "ssloc" -> {
                if (args.length != 1) {
                    staff.sendMessage(Component.text("Usage: /ssloc <player> or /ssloc set", NamedTextColor.RED));
                } else if (args[0].equalsIgnoreCase("set")) {
                    manager.setLocation("ss", staff.getLocation());
                    staff.sendMessage(Component.text("Inspection spot saved.", NamedTextColor.GREEN));
                } else {
                    Player target = Bukkit.getPlayer(args[0]);
                    if (target == null) {
                        staff.sendMessage(Component.text("That player is not online.", NamedTextColor.RED));
                    } else if (target.equals(staff)) {
                        staff.sendMessage(Component.text("You cannot inspect yourself.", NamedTextColor.RED));
                    } else {
                        manager.startInspection(staff, target);
                    }
                }
            }

            case "ssback" -> {
                if (args.length == 1 && args[0].equalsIgnoreCase("set")) {
                    manager.setLocation("ssback", staff.getLocation());
                    staff.sendMessage(Component.text("Return spot saved.", NamedTextColor.GREEN));
                } else {
                    staff.sendMessage(Component.text("Usage: /ssback set", NamedTextColor.RED));
                }
            }

            case "unss" -> {
                if (args.length != 1) {
                    staff.sendMessage(Component.text("Usage: /unss <player>", NamedTextColor.RED));
                } else {
                    Player target = Bukkit.getPlayer(args[0]);
                    if (target == null) {
                        staff.sendMessage(Component.text("That player is not online.", NamedTextColor.RED));
                    } else {
                        manager.endInspection(staff, target);
                    }
                }
            }

            case "admit" -> {
                if (!manager.admit(staff)) {
                    staff.sendMessage(Component.text("You are not under inspection.", NamedTextColor.RED));
                }
            }
        }
        return true;
    }

    private void handleList(Player staff) {
        List<Component> names = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            names.add(Component.text(p.getName(), NamedTextColor.AQUA)
                    .clickEvent(ClickEvent.suggestCommand("/ssloc " + p.getName())));
        }

        Component line = Component.text("Online players (" + names.size() + "): ", NamedTextColor.GOLD)
                .append(Component.join(JoinConfiguration.separator(Component.text(", ")), names));
        staff.sendMessage(line);
    }

    private void handleDiscord(CommandSender sender) {
        Component link = Component.text(DISCORD_URL, NamedTextColor.GREEN)
                .clickEvent(ClickEvent.openUrl(DISCORD_URL));
        sender.sendMessage(link);

        Title title = Title.title(
                Component.text("Join our Discord!", NamedTextColor.GREEN),
                Component.text("discord.gg/nerithmc", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(5), Duration.ofMillis(500)));

        Component message = Component.text("Join our Discord for news, support and events: ", NamedTextColor.WHITE)
                .append(link);

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(title);
            p.sendMessage(message);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1 || !(sender instanceof Player)) return List.of();

        String name = command.getName().toLowerCase(Locale.ROOT);
        List<String> options = new ArrayList<>();

        if (name.equals("ssback")) {
            options.add("set");
        } else if (name.equals("ssloc") || name.equals("unss")) {
            if (name.equals("ssloc")) options.add("set");
            for (Player p : Bukkit.getOnlinePlayers()) options.add(p.getName());
        }

        String prefix = args[0].toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }
}
