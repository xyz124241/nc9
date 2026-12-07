/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.Location
 *  org.bukkit.World
 *  org.bukkit.entity.Player
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.EventPriority
 *  org.bukkit.event.Listener
 *  org.bukkit.event.entity.PlayerDeathEvent
 *  org.bukkit.event.player.PlayerChangedWorldEvent
 *  org.bukkit.event.player.PlayerJoinEvent
 *  org.bukkit.event.player.PlayerRespawnEvent
 *  org.bukkit.plugin.Plugin
 */
package de.neptun.pvp.listener;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.duel.Match;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.Plugin;

public class DeathRespawnListener
implements Listener {
    private final NeptunPvp plugin;

    public DeathRespawnListener(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent playerDeathEvent) {
        if (!this.plugin.enabled()) {
            return;
        }
        Player player = playerDeathEvent.getPlayer();
        UUID uUID = player.getUniqueId();
        Player killer = player.getKiller();
        Match match = this.plugin.matches().get(uUID);
        boolean inMatch = match != null && match.isAlive(uUID);
        boolean counts = false;
        if (inMatch) {
            playerDeathEvent.getDrops().clear();
            playerDeathEvent.setDroppedExp(0);
            playerDeathEvent.setKeepInventory(true);
            playerDeathEvent.setKeepLevel(true);
            match.eliminate(player, false, killer != null ? killer.getName() : null);
            counts = this.plugin.getConfig().getBoolean("stats.count-duels", true);
        } else if (this.plugin.worldAllowed(player.getWorld())) {
            counts = this.plugin.getConfig().getBoolean("stats.count-everywhere", true);
        }
        if (counts) {
            this.plugin.recordDeath(player, killer, inMatch);
        }
        if ((inMatch || this.plugin.worldAllowed(player.getWorld())) && this.plugin.getConfig().getBoolean("death.auto-respawn", true)) {
            Bukkit.getScheduler().runTaskLater(this.plugin.host(), () -> {
                if (player.isOnline() && player.isDead()) {
                    player.spigot().respawn();
                }
            }, 2L);
        }
    }

    @EventHandler(priority=EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent playerRespawnEvent) {
        Player player = playerRespawnEvent.getPlayer();
        Location location = this.plugin.matches().pollRespawn(player.getUniqueId());
        if (location != null) {
            playerRespawnEvent.setRespawnLocation(location);
            Runnable restore = this.plugin.matches().pollAfterRespawn(player.getUniqueId());
            if (restore != null) {
                Bukkit.getScheduler().runTask(this.plugin.host(), restore);
            }
        } else {
            World world = player.getWorld();
            if (this.plugin.worldAllowed(world)) {
                Location location2 = this.plugin.spawnFor(world);
                if (location2 != null) {
                    playerRespawnEvent.setRespawnLocation(location2);
                } else {
                    Location location3 = playerRespawnEvent.getRespawnLocation();
                    if (location3 == null || location3.getWorld() == null || !location3.getWorld().equals((Object)world)) {
                        playerRespawnEvent.setRespawnLocation(world.getSpawnLocation());
                    }
                }
            }
            Bukkit.getScheduler().runTask(this.plugin.host(), () -> {
                if (player.isOnline() && !this.plugin.matches().inMatch(player.getUniqueId()) && this.plugin.worldAllowed(player.getWorld())) {
                    this.plugin.kits().giveSelected(player);
                }
            });
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent playerJoinEvent) {
        Player player = playerJoinEvent.getPlayer();
        Bukkit.getScheduler().runTask(this.plugin.host(), () -> {
            player.updateCommands();
            this.enter(player);
        });
    }

    private void enter(Player player) {
        if (this.plugin.enabled() && player.isOnline() && !this.plugin.matches().inMatch(player.getUniqueId()) && this.plugin.worldAllowed(player.getWorld())) {
            Location location = this.plugin.spawnFor(player.getWorld());
            if (location != null && this.plugin.getConfig().getBoolean("spawn.teleport-on-enter", true)) {
                player.teleport(location);
            }
            if (this.plugin.getConfig().getBoolean("kits.equip-on-enter", true)) {
                this.plugin.kits().giveSelected(player);
            }
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent playerChangedWorldEvent) {
        Player player = playerChangedWorldEvent.getPlayer();
        Bukkit.getScheduler().runTask(this.plugin.host(), () -> {
            player.updateCommands();
            this.enter(player);
        });
    }
}

