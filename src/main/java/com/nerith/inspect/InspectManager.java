package com.nerith.inspect;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class InspectManager {

    private static final int COUNTDOWN_SECONDS = 60;
    private static final int ADMIT_BAN_DAYS = 7;
    private static final int INSPECTION_BAN_DAYS = 14;
    private static final String PENDING_KEY = "pending-return";
    private static final String BAN_SOURCE = "NerithInspect";

    private final InspectPlugin plugin;
    private final Map<UUID, Inspection> inspections = new HashMap<>();

    public InspectManager(InspectPlugin plugin) {
        this.plugin = plugin;
    }

    private static final class Inspection {
        final UUID inspector;
        int remaining = COUNTDOWN_SECONDS;
        boolean answered;
        BukkitTask task;

        Inspection(UUID inspector) {
            this.inspector = inspector;
        }
    }

    // ---------------- Locations ----------------

    public void setLocation(String key, Location loc) {
        String path = "locations." + key + ".";
        plugin.getConfig().set(path + "world", loc.getWorld().getName());
        plugin.getConfig().set(path + "x", loc.getX());
        plugin.getConfig().set(path + "y", loc.getY());
        plugin.getConfig().set(path + "z", loc.getZ());
        plugin.getConfig().set(path + "yaw", (double) loc.getYaw());
        plugin.getConfig().set(path + "pitch", (double) loc.getPitch());
        plugin.saveConfig();
    }

    public Location getLocation(String key) {
        var section = plugin.getConfig().getConfigurationSection("locations." + key);
        if (section == null) return null;
        World world = Bukkit.getWorld(section.getString("world", ""));
        if (world == null) return null;
        return new Location(world,
                section.getDouble("x"), section.getDouble("y"), section.getDouble("z"),
                (float) section.getDouble("yaw"), (float) section.getDouble("pitch"));
    }

    // ---------------- Inspection ----------------

    public void startInspection(Player staff, Player target) {
        UUID targetId = target.getUniqueId();

        if (inspections.containsKey(targetId)) {
            staff.sendMessage(Component.text("That player is already under inspection.", NamedTextColor.RED));
            return;
        }

        Location spot = getLocation("ss");
        if (spot == null) {
            staff.sendMessage(Component.text("Inspection spot not set. Stand on the spot and use /ssloc set.", NamedTextColor.RED));
            return;
        }

        target.teleport(spot);
        staff.teleport(spot);

        Inspection ins = new Inspection(staff.getUniqueId());
        inspections.put(targetId, ins);
        ins.task = new BukkitRunnable() {
            @Override
            public void run() {
                tick(targetId, ins);
            }
        }.runTaskTimer(plugin, 0L, 20L);

        target.sendMessage(Component.text(
                "You are under inspection. Type 'ss' to confirm you are here, or 'admit' to confess.",
                NamedTextColor.YELLOW));
        staff.sendMessage(Component.text("Inspection started for " + target.getName() + ".", NamedTextColor.GREEN));
    }

    private void tick(UUID targetId, Inspection ins) {
        Player target = Bukkit.getPlayer(targetId);
        if (target == null || inspections.get(targetId) != ins) {
            ins.task.cancel();
            return;
        }

        if (ins.remaining <= 0) {
            ins.task.cancel();
            inspections.remove(targetId);
            ban(target.getName(), targetId, INSPECTION_BAN_DAYS,
                    "No response during inspection", target);
            notifyInspector(ins, target.getName() + " did not respond and was banned for 14 days.");
            return;
        }

        target.sendMessage(Component.text("ss or admit " + ins.remaining + "s", NamedTextColor.RED));
        ins.remaining--;
    }

    /** Called when the inspected player types "ss" in chat. */
    public void answerSs(Player player) {
        Inspection ins = inspections.get(player.getUniqueId());
        if (ins == null || ins.answered) return;

        ins.answered = true;
        ins.task.cancel();

        player.sendMessage(Component.text("ss received. Wait for staff to release you.", NamedTextColor.GREEN));
        notifyInspector(ins, player.getName() + " wrote ss.");
    }

    /** Called by /admit or by typing "admit" in chat. Returns false if the player is not inspected. */
    public boolean admit(Player player) {
        Inspection ins = inspections.remove(player.getUniqueId());
        if (ins == null) return false;

        ins.task.cancel();
        notifyInspector(ins, player.getName() + " admitted and was banned for 7 days.");
        ban(player.getName(), player.getUniqueId(), ADMIT_BAN_DAYS,
                "You admitted during inspection", player);
        return true;
    }

    /** Ends an inspection and sends the player to the return spot. */
    public void endInspection(Player staff, Player target) {
        Inspection ins = inspections.get(target.getUniqueId());
        if (ins == null) {
            staff.sendMessage(Component.text(target.getName() + " is not under inspection.", NamedTextColor.RED));
            return;
        }

        Location back = getLocation("ssback");
        if (back == null) {
            staff.sendMessage(Component.text("Return spot not set. Stand on the spot and use /ssback set.", NamedTextColor.RED));
            return;
        }

        inspections.remove(target.getUniqueId());
        ins.task.cancel();

        target.teleport(back);
        target.sendMessage(Component.text("You have been released from inspection.", NamedTextColor.GREEN));
        staff.sendMessage(Component.text("Released " + target.getName() + ".", NamedTextColor.GREEN));
    }

    // ---------------- Quit / Join ----------------

    /** Player left while under inspection: 14-day ban. */
    public void handleQuit(Player player) {
        Inspection ins = inspections.remove(player.getUniqueId());
        if (ins == null) return;

        ins.task.cancel();
        notifyInspector(ins, player.getName() + " left during inspection and was banned for 14 days.");
        ban(player.getName(), player.getUniqueId(), INSPECTION_BAN_DAYS,
                "Left during inspection", null);
    }

    /** Players banned by inspection are moved to the return spot when they come back. */
    public void handleJoin(Player player) {
        List<String> pending = plugin.getConfig().getStringList(PENDING_KEY);
        if (!pending.remove(player.getUniqueId().toString())) return;

        plugin.getConfig().set(PENDING_KEY, pending);
        plugin.saveConfig();

        Location back = getLocation("ssback");
        if (back == null) return;

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            player.teleport(back);
            player.sendMessage(Component.text(
                    "Your ban has ended. You have been placed at the return spot.", NamedTextColor.YELLOW));
        }, 20L);
    }

    // ---------------- Helpers ----------------

    private void ban(String name, UUID uuid, int days, String reason, Player online) {
        Date expires = new Date(System.currentTimeMillis() + days * 86_400_000L);
        Bukkit.getBanList(BanList.Type.NAME).addBan(name, reason, expires, BAN_SOURCE);
        addPending(uuid);

        if (online != null) {
            online.kick(Component.text(reason + "\nYou are banned for " + days + " days.", NamedTextColor.RED));
        }
    }

    private void addPending(UUID uuid) {
        List<String> pending = plugin.getConfig().getStringList(PENDING_KEY);
        String id = uuid.toString();
        if (!pending.contains(id)) pending.add(id);
        plugin.getConfig().set(PENDING_KEY, pending);
        plugin.saveConfig();
    }

    private void notifyInspector(Inspection ins, String message) {
        Player inspector = Bukkit.getPlayer(ins.inspector);
        if (inspector != null) {
            inspector.sendMessage(Component.text("[SS] " + message, NamedTextColor.AQUA));
        }
    }
}
