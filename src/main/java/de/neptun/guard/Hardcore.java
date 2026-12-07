package de.neptun.guard;

import de.simpleverse.SimpleVerse;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Hardcore worlds. When a player dies in one:
 * he respawns in the lobby in SURVIVAL (no spectator, no timer, no extra messages), gets one message with the
 * time he has to wait, and cannot enter a hardcore world again until the time is over.
 * Every try to enter earlier shows the same message with the time that is left.
 */
public class Hardcore implements Listener {

    /** Waiting time "until /death reset <name>". */
    private static final long FOREVER = Long.MAX_VALUE;

    private final NeptunGuard plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Map<UUID, String> diedIn = new HashMap<>();
    private final Map<UUID, Long> lastWarn = new HashMap<>();

    public Hardcore(NeptunGuard plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "revive.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    /** Cleans up finished waiting times once a minute. */
    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin.host(), this::cleanup, 1200L, 1200L);
    }

    private void save() {
        try {
            file.getParentFile().mkdirs();
            data.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save revive.yml: " + ex.getMessage());
        }
    }

    private void cleanup() {
        long now = System.currentTimeMillis();
        boolean changed = false;
        if (data.getConfigurationSection("revive") != null) {
            for (String id : new ArrayList<>(data.getConfigurationSection("revive").getKeys(false))) {
                long at = data.getLong("revive." + id + ".at");
                if (at != FOREVER && at <= now) {
                    data.set("revive." + id, null);
                    changed = true;
                }
            }
        }
        if (changed) {
            save();
        }
    }

    /** Seconds the player still has to wait (0 = free). */
    public long remaining(UUID id) {
        String key = "revive." + id;
        if (!data.contains(key)) {
            return 0;
        }
        if (data.getLong(key + ".at") == FOREVER) {
            return Long.MAX_VALUE;
        }
        long left = (data.getLong(key + ".at") - System.currentTimeMillis() + 999) / 1000;
        if (left <= 0) {
            data.set(key, null);
            save();
            return 0;
        }
        return left;
    }

    private String waitMessage(long seconds) {
        if (seconds == Long.MAX_VALUE) {
            return "You died in hardcore. You cannot enter hardcore again until an admin resets your death.";
        }
        return "You died. You have to wait " + format(seconds) + " until you can play again.";
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        String world = p.getWorld().getName();
        if (plugin.rules().hardcore(world)) {
            diedIn.put(p.getUniqueId(), world);
            int minutes = plugin.rules().reviveMinutes(world);
            long at = minutes <= 0 ? FOREVER : System.currentTimeMillis() + minutes * 60_000L;
            data.set("revive." + p.getUniqueId() + ".world", world);
            data.set("revive." + p.getUniqueId() + ".at", at);
            save();
        }
    }

    /** Lobby of SimpleVerse, or the spawn of the first world that is not hardcore. */
    private Location safePlace() {
        if (plugin.host().module("simpleverse") instanceof SimpleVerse sv && sv.worlds().hasLobby()) {
            Location l = sv.worlds().lobby();
            if (l != null && l.getWorld() != null && !plugin.rules().hardcore(l.getWorld().getName())) {
                return l;
            }
        }
        for (World w : Bukkit.getWorlds()) {
            if (!plugin.rules().hardcore(w.getName())) {
                return w.getSpawnLocation();
            }
        }
        return Bukkit.getWorlds().get(0).getSpawnLocation();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        String world = diedIn.remove(p.getUniqueId());
        if (world == null) {
            return;
        }
        e.setRespawnLocation(safePlace());
        Bukkit.getScheduler().runTaskLater(plugin.host(), () -> {
            if (!p.isOnline()) {
                return;
            }
            p.setGameMode(GameMode.SURVIVAL);
            long left = remaining(p.getUniqueId());
            if (left > 0) {
                p.sendMessage(Gui.gray(waitMessage(left)));
            }
        }, 2L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        World to = e.getTo() == null ? null : e.getTo().getWorld();
        if (to == null || to.equals(e.getFrom().getWorld()) || !plugin.rules().hardcore(to.getName())) {
            return;
        }
        Player p = e.getPlayer();
        long left = remaining(p.getUniqueId());
        if (left > 0) {
            e.setCancelled(true);
            long now = System.currentTimeMillis();
            Long last = lastWarn.get(p.getUniqueId());
            if (last == null || now - last > 1000) {
                lastWarn.put(p.getUniqueId(), now);
                p.sendMessage(Gui.gray(waitMessage(left)));
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        long left = remaining(p.getUniqueId());
        if (left > 0 && plugin.rules().hardcore(p.getWorld().getName())) {
            Bukkit.getScheduler().runTaskLater(plugin.host(), () -> {
                if (p.isOnline()) {
                    p.teleport(safePlace());
                    p.setGameMode(GameMode.SURVIVAL);
                    p.sendMessage(Gui.gray(waitMessage(remaining(p.getUniqueId()))));
                }
            }, 2L);
        } else if (p.getGameMode() == GameMode.SPECTATOR && left == 0 && data.contains("revive." + p.getUniqueId())) {
            data.set("revive." + p.getUniqueId(), null);
            save();
        }
    }

    /** /death reset <name>: the player may enter hardcore worlds again. Works for offline players too. */
    public boolean reset(UUID id) {
        String key = "revive." + id;
        if (!data.contains(key)) {
            return false;
        }
        data.set(key, null);
        save();
        Player p = Bukkit.getPlayer(id);
        if (p != null) {
            p.sendMessage(Gui.gray("You can play hardcore again."));
        }
        return true;
    }

    /** Lets a player into hardcore worlds again right now (/nguard revive). */
    public boolean revive(Player p) {
        String key = "revive." + p.getUniqueId();
        if (!data.contains(key)) {
            return false;
        }
        data.set(key, null);
        save();
        p.sendMessage(Gui.gray("You can play hardcore again."));
        return true;
    }

    public List<String> waiting() {
        List<String> out = new ArrayList<>();
        if (data.getConfigurationSection("revive") != null) {
            out.addAll(data.getConfigurationSection("revive").getKeys(false));
        }
        return out;
    }

    private static String format(long seconds) {
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        if (h > 0) {
            return h + "h " + m + "m " + s + "s";
        }
        return m > 0 ? m + "m " + s + "s" : s + "s";
    }
}
