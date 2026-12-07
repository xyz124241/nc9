package de.simpleverse;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

public final class PortalManager implements Listener {
   private final SimpleVerse pl;
   private final File file;
   private final Map<String, PortalManager.Portal> portals = new LinkedHashMap<>();
   private final Map<UUID, Location> pos1 = new HashMap<>();
   private final Map<UUID, Location> pos2 = new HashMap<>();
   private final Map<UUID, Long> cooldown = new HashMap<>();

   public PortalManager(SimpleVerse var1) {
      this.pl = var1;
      this.file = new File(var1.getDataFolder(), "portals.yml");
   }

   public void load() {
      this.portals.clear();
      YamlConfiguration var1 = YamlConfiguration.loadConfiguration(this.file);
      ConfigurationSection var2 = var1.getConfigurationSection("portals");
      if (var2 != null) {
         for (String var4 : var2.getKeys(false)) {
            ConfigurationSection var5 = var2.getConfigurationSection(var4);
            if (var5 != null) {
               this.portals
                  .put(
                     var4,
                     new PortalManager.Portal(
                        var5.getString("world"),
                        var5.getInt("x1"),
                        var5.getInt("y1"),
                        var5.getInt("z1"),
                        var5.getInt("x2"),
                        var5.getInt("y2"),
                        var5.getInt("z2"),
                        var5.getString("target"),
                        var5.getString("out")
                     )
                  );
            }
         }
      }
   }

   private void save() {
      YamlConfiguration var1 = new YamlConfiguration();
      this.portals.forEach((var1x, var2) -> {
         String var3x = "portals." + var1x + ".";
         var1.set(var3x + "world", var2.world());
         var1.set(var3x + "x1", var2.x1());
         var1.set(var3x + "y1", var2.y1());
         var1.set(var3x + "z1", var2.z1());
         var1.set(var3x + "x2", var2.x2());
         var1.set(var3x + "y2", var2.y2());
         var1.set(var3x + "z2", var2.z2());
         var1.set(var3x + "target", var2.target());
         var1.set(var3x + "out", var2.out());
      });

      try {
         var1.save(this.file);
      } catch (IOException var3) {
         this.pl.getLogger().warning("portals.yml could not be saved: " + var3.getMessage());
      }
   }

   public void setPos(Player var1, int var2) {
      Location var3 = var1.getLocation().getBlock().getLocation();
      (var2 == 1 ? this.pos1 : this.pos2).put(var1.getUniqueId(), var3);
   }

   public String create(Player var1, String var2, String var3) {
      if (!var2.matches("[A-Za-z0-9_\\-]+")) {
         return "Invalid name.";
      } else if (this.portals.containsKey(var2)) {
         return "Portal already exists.";
      } else {
         World var4 = this.pl.worlds().find(var3);
         if (var4 == null) {
            return "Target world not found.";
         } else {
            Location var5 = this.pos1.get(var1.getUniqueId());
            Location var6 = this.pos2.get(var1.getUniqueId());
            if (var5 != null && var6 != null) {
               if (!var5.getWorld().equals(var6.getWorld())) {
                  return "Both points must be in the same world.";
               } else {
                  this.portals
                     .put(
                        var2,
                        new PortalManager.Portal(
                           var5.getWorld().getName(),
                           Math.min(var5.getBlockX(), var6.getBlockX()),
                           Math.min(var5.getBlockY(), var6.getBlockY()),
                           Math.min(var5.getBlockZ(), var6.getBlockZ()),
                           Math.max(var5.getBlockX(), var6.getBlockX()),
                           Math.max(var5.getBlockY(), var6.getBlockY()),
                           Math.max(var5.getBlockZ(), var6.getBlockZ()),
                           var4.getName(),
                           null
                        )
                     );
                  this.save();
                  return null;
               }
            } else {
               return "Set /mv portal pos1 and pos2 first.";
            }
         }
      }
   }

   /** Sets where players come out when they walk into this portal: the place you stand (also inside another world). */
   public String setOut(String var1, Location var2) {
      PortalManager.Portal var3 = this.portals.get(var1);
      if (var3 == null) {
         return "Portal not found.";
      } else {
         this.portals.put(var1, var3.withOut(var2 == null ? null : Locs.ser(var2)));
         this.save();
         return null;
      }
   }

   public boolean delete(String var1) {
      boolean var2 = this.portals.remove(var1) != null;
      if (var2) {
         this.save();
      }

      return var2;
   }

   public Map<String, PortalManager.Portal> all() {
      return this.portals;
   }

   @EventHandler
   public void onMove(PlayerMoveEvent var1) {
      if (!this.portals.isEmpty()) {
         Location var2 = var1.getFrom();
         Location var3 = var1.getTo();
         if (var3 != null) {
            if (var2.getWorld() != var3.getWorld()
               || var2.getBlockX() != var3.getBlockX()
               || var2.getBlockY() != var3.getBlockY()
               || var2.getBlockZ() != var3.getBlockZ()) {
               Player var4 = var1.getPlayer();

               for (PortalManager.Portal var6 : this.portals.values()) {
                  if (var6.contains(var3)) {
                     long var7 = System.currentTimeMillis();
                     if (this.cooldown.getOrDefault(var4.getUniqueId(), 0L) > var7) {
                        return;
                     }

                     World var9 = Bukkit.getWorld(var6.target());
                     if (var9 == null) {
                        return;
                     }

                     this.cooldown.put(var4.getUniqueId(), var7 + 3000L);
                     Location var10 = Locs.de(var6.out());
                     Bukkit.getScheduler().runTask(this.pl.host(), () -> {
                        if (var10 != null) {
                           var4.teleport(var10);
                        } else {
                           this.pl.sendToWorld(var4, var9);
                        }
                     });
                     return;
                  }
               }
            }
         }
      }
   }

   @EventHandler
   public void onPortal(PlayerPortalEvent var1) {
      TeleportCause var5 = var1.getCause();
      String var4;
      if (var5 == TeleportCause.NETHER_PORTAL) {
         var4 = "nether";
      } else {
         if (var5 != TeleportCause.END_PORTAL) {
            return;
         }

         var4 = "end";
      }

      World var6 = var1.getFrom().getWorld();
      String var7 = this.pl.worlds().linkTarget(var6, var4);
      World var3 = var7 == null ? null : Bukkit.getWorld(var7);
      if (var3 == null) {
         var1.setCancelled(true);
         this.pl.notice(var1.getPlayer(), "&fThis portal is not linked in this world. &f(/mv meta " + var6.getName() + " " + var4 + " <world>)");
      } else if (!this.pl.canEnter(var1.getPlayer(), var3)) {
         var1.setCancelled(true);
         this.pl.notice(var1.getPlayer(), "&fYour rank cannot enter this world.");
      } else if (this.pl.worlds().isLocked(var3) && !this.pl.opEverywhere(var1.getPlayer())) {
         var1.setCancelled(true);
         this.pl.notice(var1.getPlayer(), "&fThis world is closed.");
      } else {
         Location var2;
         if (var5 == TeleportCause.NETHER_PORTAL) {
            double var9 = 1.0;
            if (var6.getEnvironment() == Environment.NORMAL && var3.getEnvironment() == Environment.NETHER) {
               var9 = 0.125;
            } else if (var6.getEnvironment() == Environment.NETHER && var3.getEnvironment() == Environment.NORMAL) {
               var9 = 8.0;
            }

            Location var11 = var1.getFrom();
            var2 = new Location(var3, var11.getX() * var9, var11.getY(), var11.getZ() * var9, var11.getYaw(), var11.getPitch());
            var1.setCanCreatePortal(true);
         } else {
            var2 = var3.getEnvironment() == Environment.THE_END ? new Location(var3, 100.5, 49.0, 0.5, 90.0F, 0.0F) : this.pl.worlds().entry(var3);
         }

         var1.setTo(var2);
      }
   }

   record Portal(String world, int x1, int y1, int z1, int x2, int y2, int z2, String target, String out) {
      Portal withOut(String var1) {
         return new Portal(this.world, this.x1, this.y1, this.z1, this.x2, this.y2, this.z2, this.target, var1);
      }

      boolean contains(Location var1) {
         return var1.getWorld().getName().equals(this.world)
            && var1.getBlockX() >= this.x1
            && var1.getBlockX() <= this.x2
            && var1.getBlockY() >= this.y1
            && var1.getBlockY() <= this.y2
            && var1.getBlockZ() >= this.z1
            && var1.getBlockZ() <= this.z2;
      }
   }
}
