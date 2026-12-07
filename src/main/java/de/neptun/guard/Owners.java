package de.neptun.guard;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Owners are always OP. Only the owner himself or the console can take it away. */
public class Owners implements Listener {

    private final NeptunGuard plugin;
    private final Set<UUID> selfDeop = new HashSet<>();

    public Owners(NeptunGuard plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin.host(), () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (isOwner(p) && !p.isOp() && !selfDeop.contains(p.getUniqueId())) {
                    p.setOp(true);
                }
            }
        }, 200L, 200L);
    }

    public List<String> list() {
        return plugin.getConfig().getStringList("owners");
    }

    public boolean isOwnerName(String name) {
        for (String o : list()) {
            if (o.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    public boolean isOwner(Player p) {
        return isOwnerName(p.getName());
    }

    public boolean add(String name) {
        if (isOwnerName(name)) {
            return false;
        }
        List<String> l = new ArrayList<>(list());
        l.add(name);
        plugin.getConfig().set("owners", l);
        plugin.saveConfig();
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            online.setOp(true);
        }
        return true;
    }

    public boolean remove(String name) {
        List<String> l = new ArrayList<>(list());
        boolean removed = l.removeIf(o -> o.equalsIgnoreCase(name));
        if (removed) {
            plugin.getConfig().set("owners", l);
            plugin.saveConfig();
        }
        return removed;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        selfDeop.remove(e.getPlayer().getUniqueId());
        if (isOwner(e.getPlayer()) && !e.getPlayer().isOp()) {
            e.getPlayer().setOp(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        selfDeop.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        String[] a = e.getMessage().substring(1).trim().split("\\s+");
        if (a.length < 2) {
            return;
        }
        String cmd = a[0].toLowerCase(Locale.ROOT);
        if (cmd.startsWith("minecraft:")) {
            cmd = cmd.substring("minecraft:".length());
        }
        if (!cmd.equals("deop")) {
            return;
        }
        Player sender = e.getPlayer();
        String target = a[1];
        boolean self = target.equalsIgnoreCase(sender.getName());

        if (self && isOwner(sender)) {
            selfDeop.add(sender.getUniqueId());
            return;
        }
        boolean selector = target.startsWith("@");
        if ((isOwnerName(target) || selector) && !isOwner(sender)) {
            e.setCancelled(true);
            sender.sendMessage(Gui.gray("Owners cannot be de-opped."));
        }
    }
}
