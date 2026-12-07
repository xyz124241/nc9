package de.neptun.clans;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class ClanManager {
   private final ClansPlugin plugin;
   private final File file;
   private final Map<String, Clan> clans = new LinkedHashMap<>();
   private final Map<UUID, Clan> byPlayer = new HashMap<>();
   private final Map<UUID, Map<String, Long>> invites = new HashMap<>();

   public ClanManager(ClansPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "clans.yml");
   }

   public Clan get(UUID player) {
      return this.byPlayer.get(player);
   }

   public Clan byName(String name) {
      return this.clans.get(name.toLowerCase(Locale.ROOT));
   }

   public Iterable<Clan> all() {
      return this.clans.values();
   }

   public Clan create(Player owner, String name) {
      Clan c = new Clan(name);
      c.owner = owner.getUniqueId();
      c.members.put(owner.getUniqueId(), Rank.OWNER);
      c.names.put(owner.getUniqueId(), owner.getName());
      c.limit = this.computeLimit(owner);
      this.clans.put(c.key(), c);
      this.byPlayer.put(owner.getUniqueId(), c);
      this.save();
      return c;
   }

   public void delete(Clan c) {
      for (UUID u : new ArrayList<>(c.members.keySet())) {
         this.byPlayer.remove(u);
      }

      this.clans.remove(c.key());

      for (Map<String, Long> m : this.invites.values()) {
         m.remove(c.key());
      }

      this.save();
   }

   public void addMember(Clan c, Player p) {
      c.members.put(p.getUniqueId(), Rank.MEMBER);
      c.names.put(p.getUniqueId(), p.getName());
      this.byPlayer.put(p.getUniqueId(), c);
      this.save();
   }

   public void removeMember(Clan c, UUID u) {
      c.members.remove(u);
      this.byPlayer.remove(u);
      this.save();
   }

   public int kills(UUID u) {
      try {
         return Bukkit.getOfflinePlayer(u).getStatistic(Statistic.PLAYER_KILLS);
      } catch (Exception var3) {
         return 0;
      }
   }

   public int deaths(UUID u) {
      try {
         return Bukkit.getOfflinePlayer(u).getStatistic(Statistic.DEATHS);
      } catch (Exception var3) {
         return 0;
      }
   }

   public double kd(UUID u) {
      int k = this.kills(u);
      int d = this.deaths(u);
      if ("average".equalsIgnoreCase(this.plugin.getConfig().getString("kd-mode", "ratio"))) {
         return (k + d) / 2.0;
      } else {
         return d == 0 ? k : (double)k / d;
      }
   }

   public double clanKd(Clan c) {
      if (c.members.isEmpty()) {
         return 0.0;
      } else {
         double sum = 0.0;

         for (UUID u : c.members.keySet()) {
            sum += this.kd(u);
         }

         return sum / c.members.size();
      }
   }

   public static String fmt(double d) {
      return String.format(Locale.ROOT, "%.2f", d);
   }

   public int computeLimit(Player owner) {
      int best = this.plugin.getConfig().getInt("default-limit", 5);
      ConfigurationSection s = this.plugin.getConfig().getConfigurationSection("limits");
      if (s != null && Bukkit.getPluginManager().getPlugin("LuckPerms") != null) {
         try {
            Set<String> groups = LuckPermsHook.groups(owner);

            for (String group : s.getKeys(false)) {
               if (groups.contains(group.toLowerCase(Locale.ROOT))) {
                  best = Math.max(best, s.getInt(group));
               }
            }
         } catch (Throwable var7) {
            this.plugin.getLogger().warning("LuckPerms-Gruppen konnten nicht gelesen werden: " + var7.getMessage());
         }

         return best;
      } else {
         return best;
      }
   }

   public void refreshLimit(Clan c) {
      Player o = Bukkit.getPlayer(c.owner);
      if (o != null) {
         c.limit = this.computeLimit(o);
      }
   }

   public void invite(Player target, Clan c) {
      long ms = this.plugin.getConfig().getInt("invite-seconds", 60) * 1000L;
      this.invites.computeIfAbsent(target.getUniqueId(), k -> new LinkedHashMap<>()).put(c.key(), System.currentTimeMillis() + ms);
   }

   public List<String> pendingInvites(UUID target) {
      Map<String, Long> m = this.invites.get(target);
      List<String> out = new ArrayList<>();
      if (m == null) {
         return out;
      } else {
         long now = System.currentTimeMillis();
         m.entrySet().removeIf(e -> e.getValue() < now || !this.clans.containsKey(e.getKey()));
         out.addAll(m.keySet());
         return out;
      }
   }

   public void clearInvites(UUID target) {
      this.invites.remove(target);
   }

   public void load() {
      this.clans.clear();
      this.byPlayer.clear();
      if (this.file.exists()) {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(this.file);
         ConfigurationSection root = y.getConfigurationSection("clans");
         if (root != null) {
            for (String key : root.getKeys(false)) {
               ConfigurationSection s = root.getConfigurationSection(key);
               if (s != null) {
                  try {
                     Clan c = new Clan(s.getString("name", key));
                     c.owner = UUID.fromString(s.getString("owner"));
                     String tag = s.getString("tag");
                     if (tag != null && ClanText.validate(tag) == null) {
                        c.setTag(tag);
                     }

                     c.limit = s.getInt("limit", 5);
                     c.friendlyFire = s.getBoolean("friendly-fire", false);
                     ConfigurationSection ms = s.getConfigurationSection("members");
                     if (ms != null) {
                        for (String u : ms.getKeys(false)) {
                           UUID id = UUID.fromString(u);
                           c.members.put(id, Rank.valueOf(ms.getString(u + ".rank", "MEMBER")));
                           c.names.put(id, ms.getString(u + ".name", "?"));
                           this.byPlayer.put(id, c);
                        }
                     }

                     ConfigurationSection ps = s.getConfigurationSection("perms");
                     if (ps != null) {
                        for (ClanPerm p : ClanPerm.values()) {
                           String r = ps.getString(p.name());
                           if (r != null) {
                              c.perms.put(p, Rank.valueOf(r));
                           }
                        }
                     }

                     ConfigurationSection hs = s.getConfigurationSection("home");
                     if (hs != null) {
                        World w = Bukkit.getWorld(hs.getString("world", ""));
                        if (w != null) {
                           c.home = new Location(
                              w, hs.getDouble("x"), hs.getDouble("y"), hs.getDouble("z"), (float)hs.getDouble("yaw"), (float)hs.getDouble("pitch")
                           );
                        }
                     }

                     String ender = s.getString("ender");
                     if (ender != null && !ender.isEmpty()) {
                        c.enderData = Base64.getDecoder().decode(ender);
                     }

                     this.clans.put(c.key(), c);
                  } catch (Exception var15) {
                     this.plugin.getLogger().warning("Clan '" + key + "' konnte nicht geladen werden: " + var15.getMessage());
                  }
               }
            }
         }
      }
   }

   public void save() {
      YamlConfiguration y = new YamlConfiguration();

      for (Clan c : this.clans.values()) {
         String p = "clans." + c.key();
         y.set(p + ".name", c.name);
         y.set(p + ".tag", c.tag);
         y.set(p + ".owner", c.owner.toString());
         y.set(p + ".limit", c.limit);
         y.set(p + ".friendly-fire", c.friendlyFire);

         for (Entry<UUID, Rank> e : c.members.entrySet()) {
            y.set(p + ".members." + e.getKey() + ".rank", e.getValue().name());
            y.set(p + ".members." + e.getKey() + ".name", c.names.getOrDefault(e.getKey(), "?"));
         }

         for (ClanPerm perm : ClanPerm.values()) {
            y.set(p + ".perms." + perm.name(), c.perms.get(perm).name());
         }

         if (c.home != null && c.home.getWorld() != null) {
            y.set(p + ".home.world", c.home.getWorld().getName());
            y.set(p + ".home.x", c.home.getX());
            y.set(p + ".home.y", c.home.getY());
            y.set(p + ".home.z", c.home.getZ());
            y.set(p + ".home.yaw", c.home.getYaw());
            y.set(p + ".home.pitch", c.home.getPitch());
         }

         byte[] data = c.enderData;
         if (c.ender != null) {
            ItemStack[] contents = c.ender.getContents();
            data = ItemStack.serializeItemsAsBytes(contents);
            c.enderData = data;
         }

         if (data != null) {
            y.set(p + ".ender", Base64.getEncoder().encodeToString(data));
         }
      }

      try {
         this.plugin.getDataFolder().mkdirs();
         y.save(this.file);
      } catch (IOException var9) {
         this.plugin.getLogger().severe("clans.yml konnte nicht gespeichert werden: " + var9.getMessage());
      }
   }
}
