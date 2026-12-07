/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.Location
 *  org.bukkit.Material
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.Player
 *  org.bukkit.entity.Projectile
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.EventPriority
 *  org.bukkit.event.Listener
 *  org.bukkit.event.entity.EntityDamageByEntityEvent
 *  org.bukkit.event.entity.EntityDamageEvent
 *  org.bukkit.event.player.PlayerMoveEvent
 *  org.bukkit.event.player.PlayerQuitEvent
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.projectiles.ProjectileSource
 */
package de.neptun.pvp.listener;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.duel.Match;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.projectiles.ProjectileSource;

public class MatchListener
implements Listener {
    private final NeptunPvp plugin;

    public MatchListener(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    @EventHandler
    public void onMove(PlayerMoveEvent playerMoveEvent) {
        Match match = this.plugin.matches().get(playerMoveEvent.getPlayer().getUniqueId());
        if (match != null && match.isFrozen()) {
            Location location = playerMoveEvent.getFrom();
            Location location2 = playerMoveEvent.getTo();
            if (location2 != null && (location.getX() != location2.getX() || location.getZ() != location2.getZ())) {
                location2.setX(location.getX());
                location2.setZ(location.getZ());
                playerMoveEvent.setTo(location2);
            }
        }
    }

    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void onHit(EntityDamageByEntityEvent entityDamageByEntityEvent) {
        Entity entity = entityDamageByEntityEvent.getEntity();
        if (entity instanceof Player) {
            Player player = (Player)entity;
            entity = MatchListener.attacker((EntityDamageEvent)entityDamageByEntityEvent);
            if (entity != null) {
                Match match = this.plugin.matches().get(player.getUniqueId());
                Match match2 = this.plugin.matches().get(entity.getUniqueId());
                if (match != null || match2 != null) {
                    if (match != match2) {
                        entityDamageByEntityEvent.setCancelled(true);
                    } else if (!entity.equals((Object)player) && match.sameTeam(entity.getUniqueId(), player.getUniqueId())) {
                        entityDamageByEntityEvent.setCancelled(true);
                    }
                }
            }
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onDamage(EntityDamageEvent entityDamageEvent) {
        Object object = entityDamageEvent.getEntity();
        if (object instanceof Player) {
            Player player = (Player)object;
            object = player.getUniqueId();
            Match match = this.plugin.matches().get((UUID)object);
            if (match != null) {
                if (!match.isFrozen() && !match.isFinished() && match.isAlive((UUID)object)) {
                    if (!this.plugin.getConfig().getBoolean("match.real-death", true) && !(player.getHealth() - entityDamageEvent.getFinalDamage() > 0.0) && player.getInventory().getItemInMainHand().getType() != Material.TOTEM_OF_UNDYING && player.getInventory().getItemInOffHand().getType() != Material.TOTEM_OF_UNDYING) {
                        entityDamageEvent.setCancelled(true);
                        Player player2 = MatchListener.attacker(entityDamageEvent);
                        String string = player2 != null && !player2.equals((Object)player) ? player2.getName() : null;
                        if (this.plugin.getConfig().getBoolean("stats.count-duels", true)) {
                            this.plugin.recordDeath(player, player2, true);
                        }
                        Bukkit.getScheduler().runTask(this.plugin.host(), () -> match.eliminate(player, true, string));
                    }
                } else {
                    entityDamageEvent.setCancelled(true);
                }
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent playerQuitEvent) {
        Player player = playerQuitEvent.getPlayer();
        UUID uUID = player.getUniqueId();
        Match match = this.plugin.matches().get(uUID);
        if (match != null) {
            match.eliminate(player, true, null);
        }
        this.plugin.parties().leave(uUID, player.getName());
        this.plugin.parties().clearInvite(uUID);
        this.plugin.duels().clearPlayer(uUID);
    }

    private static Player attacker(EntityDamageEvent entityDamageEvent) {
        if (entityDamageEvent instanceof EntityDamageByEntityEvent) {
            Projectile projectile;
            ProjectileSource projectileSource;
            EntityDamageByEntityEvent entityDamageByEntityEvent = (EntityDamageByEntityEvent)entityDamageEvent;
            Entity entity = entityDamageByEntityEvent.getDamager();
            if (entity instanceof Player) {
                return (Player)entity;
            }
            if (entity instanceof Projectile && (projectileSource = (projectile = (Projectile)entity).getShooter()) instanceof Player) {
                return (Player)projectileSource;
            }
            return null;
        }
        return null;
    }
}

