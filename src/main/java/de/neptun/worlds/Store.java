package de.neptun.worlds;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;

final class Store {
   private final File file;
   private final YamlConfiguration y;
   private final WorldsPlugin plugin;
   private boolean dirty;

   Store(WorldsPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "data.yml");
      this.y = YamlConfiguration.loadConfiguration(this.file);
   }

   void saveLast(UUID u, Location l) {
      if (l != null && l.getWorld() != null) {
         this.y.set("last." + u + "." + l.getWorld().getName(), l.getX() + ";" + l.getY() + ";" + l.getZ() + ";" + l.getYaw() + ";" + l.getPitch());
         this.dirty = true;
      }
   }

   Location getLast(UUID u, World w) {
      String s = this.y.getString("last." + u + "." + w.getName());
      if (s == null) {
         return null;
      } else {
         try {
            String[] p = s.split(";");
            return new Location(w, Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Float.parseFloat(p[3]), Float.parseFloat(p[4]));
         } catch (Exception var5) {
            return null;
         }
      }
   }

   void saveSpawn(Location l) {
      this.y.set("spawn." + l.getWorld().getName(), l.getX() + ";" + l.getY() + ";" + l.getZ() + ";" + l.getYaw() + ";" + l.getPitch());
      this.dirty = true;
   }

   Location getSpawn(World w) {
      String s = this.y.getString("spawn." + w.getName());
      if (s == null) {
         return null;
      } else {
         try {
            String[] p = s.split(";");
            return new Location(w, Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Float.parseFloat(p[3]), Float.parseFloat(p[4]));
         } catch (Exception var4) {
            return null;
         }
      }
   }

   void saveGamemode(UUID u, String world, GameMode gm) {
      this.y.set("gm." + u + "." + world, gm.name());
      this.dirty = true;
   }

   GameMode getGamemode(UUID u, String world) {
      String s = this.y.getString("gm." + u + "." + world);
      if (s == null) {
         return null;
      } else {
         try {
            return GameMode.valueOf(s);
         } catch (IllegalArgumentException var5) {
            return null;
         }
      }
   }

   long getStat(UUID u, String world, String key) {
      return this.y.getLong("stats." + u + "." + world + "." + key);
   }

   void addStat(UUID u, String world, String key, long amount) {
      String path = "stats." + u + "." + world + "." + key;
      this.y.set(path, this.y.getLong(path) + amount);
      this.dirty = true;
   }

   long getPoints(UUID u, String world) {
      return this.y.getLong("points." + u + "." + world);
   }

   void setPoints(UUID u, String world, long v) {
      this.y.set("points." + u + "." + world, v);
      this.dirty = true;
   }

   String getLoaded(UUID u) {
      return this.y.getString("loaded." + u);
   }

   void setLoaded(UUID u, String world) {
      this.y.set("loaded." + u, world);
      this.dirty = true;
   }

   void saveOp(UUID u, String world, boolean op) {
      this.y.set("op." + u + "." + world, op);
      this.dirty = true;
   }

   Boolean getOp(UUID u, String world) {
      String path = "op." + u + "." + world;
      return this.y.contains(path) ? this.y.getBoolean(path) : null;
   }

   void save() {
      if (this.dirty) {
         try {
            this.plugin.getDataFolder().mkdirs();
            this.y.save(this.file);
            this.dirty = false;
         } catch (IOException var2) {
            this.plugin.getLogger().severe("data.yml could not be saved: " + var2.getMessage());
         }
      }
   }
}
