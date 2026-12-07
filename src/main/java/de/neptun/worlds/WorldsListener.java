package de.neptun.worlds;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class WorldsListener implements Listener {
   private final WorldsPlugin plugin;

   public WorldsListener(WorldsPlugin plugin) {
      this.plugin = plugin;
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Player p = e.getPlayer();
      this.plugin.initPoints(p);
      this.plugin.startTime(p);
      this.plugin.store().saveLast(p.getUniqueId(), p.getLocation());
      this.plugin.store().saveGamemode(p.getUniqueId(), p.getWorld().getName(), p.getGameMode());
      this.plugin.store().saveOp(p.getUniqueId(), p.getWorld().getName(), p.isOp());
      String joinWorld = this.plugin.getConfig().getString("join-world", "lobby");
      World target = Bukkit.getWorld(joinWorld);
      if (target != null && !p.getWorld().equals(target)) {
         p.teleport(this.plugin.spawnOf(target));
      }

      this.plugin.switchPoints(p);
      this.applyWorldState(p);
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      Player p = e.getPlayer();
      this.plugin.store().saveLast(p.getUniqueId(), p.getLocation());
      this.plugin.store().saveGamemode(p.getUniqueId(), p.getWorld().getName(), p.getGameMode());
      this.plugin.store().saveOp(p.getUniqueId(), p.getWorld().getName(), p.isOp());
      this.plugin.stopTime(p, p.getWorld().getName());
      this.plugin.store().save();
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onTeleport(PlayerTeleportEvent e) {
      Location from = e.getFrom();
      Location to = e.getTo();
      if (to != null && from.getWorld() != null && to.getWorld() != null && !from.getWorld().equals(to.getWorld())) {
         Player p = e.getPlayer();
         this.plugin.flushTime(p, from.getWorld().getName());
         this.plugin.store().saveLast(p.getUniqueId(), from);
         this.plugin.store().saveGamemode(p.getUniqueId(), from.getWorld().getName(), p.getGameMode());
         this.plugin.store().saveOp(p.getUniqueId(), from.getWorld().getName(), p.isOp());
         List<String> restore = this.plugin.getConfig().getStringList("restore-last-location");
         World tw = to.getWorld();
         Location custom = this.plugin.store().getSpawn(tw);
         boolean spawnLike = to.distanceSquared(tw.getSpawnLocation()) < 16.0
            || custom != null && to.distanceSquared(custom) < 16.0
            || Math.abs(to.getX()) < 2.0 && Math.abs(to.getZ()) < 2.0;
         if (spawnLike) {
            Location target = null;
            if (restore.contains(tw.getName())) {
               target = this.plugin.store().getLast(p.getUniqueId(), tw);
            }

            if (target == null) {
               target = custom;
            }

            if (target != null) {
               e.setTo(target);
            }
         }
      }
   }

   @EventHandler
   public void onRespawn(PlayerRespawnEvent e) {
      if (!e.isBedSpawn() && !e.isAnchorSpawn()) {
         Location c = this.plugin.store().getSpawn(e.getRespawnLocation().getWorld());
         if (c != null) {
            e.setRespawnLocation(c);
         }
      }
   }

   @EventHandler
   public void onWorldChange(PlayerChangedWorldEvent e) {
      this.plugin.switchPoints(e.getPlayer());
      this.applyWorldState(e.getPlayer());
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p && this.plugin.getConfig().getStringList("safe-worlds").contains(p.getWorld().getName())) {
         e.setCancelled(true);
         if (e.getCause() == DamageCause.VOID) {
            p.setFallDistance(0.0F);
            p.teleportAsync(p.getWorld().getSpawnLocation().add(0.5, 0.0, 0.5));
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onDeath(PlayerDeathEvent e) {
      Player victim = e.getEntity();
      this.plugin.store().addStat(victim.getUniqueId(), victim.getWorld().getName(), "deaths", 1L);
      Player killer = victim.getKiller();
      if (killer != null && !killer.equals(victim)) {
         this.plugin.store().addStat(killer.getUniqueId(), killer.getWorld().getName(), "kills", 1L);
      }
   }

   private void applyWorldState(Player p) {
      String world = p.getWorld().getName();
      GameMode gm = this.plugin.store().getGamemode(p.getUniqueId(), world);
      if (gm == null) {
         String def = this.plugin.getConfig().getString("gamemode." + world);
         if (def != null) {
            try {
               gm = GameMode.valueOf(def.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException var6) {
            }
         }
      }

      if (gm != null && p.getGameMode() != gm) {
         p.setGameMode(gm);
      }

      Boolean stored = this.plugin.store().getOp(p.getUniqueId(), world);
      boolean shouldBeOp = stored != null
         ? stored
         : this.plugin.getConfig().getStringList("world-ops." + world).stream().anyMatch(n -> n.equalsIgnoreCase(p.getName()));
      if (p.isOp() != shouldBeOp) {
         p.setOp(shouldBeOp);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onCommand(PlayerCommandPreprocessEvent e) {
      Player p = e.getPlayer();
      if (!p.hasPermission("neptunworlds.bypass")) {
         List<String> blocked = this.plugin.getConfig().getStringList("blocked-commands." + p.getWorld().getName());
         if (!blocked.isEmpty()) {
            String label = e.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
            int colon = label.indexOf(58);
            if (colon >= 0) {
               label = label.substring(colon + 1);
            }

            for (String b : blocked) {
               if (b.equalsIgnoreCase(label)) {
                  e.setCancelled(true);
                  this.plugin.notify(p, "<#ff7b7b>You cannot use this command here.");
                  return;
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.LOW
   )
   public void onChat(AsyncChatEvent e) {
      if (this.plugin.getConfig().getBoolean("world-chat", true)) {
         World w = e.getPlayer().getWorld();
         e.viewers().removeIf(a -> a instanceof Player v && !v.getWorld().equals(w));
      }
   }
}
