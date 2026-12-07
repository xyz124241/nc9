package de.neptun.koth;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public class KothManager {
   private final KothPlugin plugin;
   private final File file;
   private final Map<String, Koth> koths = new LinkedHashMap<>();
   private boolean globalEnabled = true;
   public static final String[] BAR_COLORS = new String[]{"PINK", "BLUE", "RED", "GREEN", "YELLOW", "PURPLE", "WHITE"};
   public static final String[] BAR_STYLES = new String[]{"PROGRESS", "NOTCHED_6", "NOTCHED_10", "NOTCHED_12", "NOTCHED_20"};

   public KothManager(KothPlugin var1) {
      this.plugin = var1;
      this.file = new File(var1.getDataFolder(), "koths.yml");
      this.load();
   }

   public Map<String, Koth> all() {
      return this.koths;
   }

   public Koth get(String var1) {
      return this.koths.get(var1.toLowerCase(Locale.ROOT));
   }

   public boolean isGlobalEnabled() {
      return this.globalEnabled;
   }

   public void setGlobalEnabled(boolean var1) {
      this.globalEnabled = var1;
      if (!var1) {
         for (Koth var3 : this.koths.values()) {
            if (var3.running) {
               this.stop(var3, "stopped-disabled");
            }
         }
      }

      this.save();
   }

   public void load() {
      this.koths.clear();
      YamlConfiguration var1 = YamlConfiguration.loadConfiguration(this.file);
      this.globalEnabled = var1.getBoolean("enabled", true);
      ConfigurationSection var2 = var1.getConfigurationSection("koths");
      if (var2 != null) {
         for (String var4 : var2.getKeys(false)) {
            ConfigurationSection var5 = var2.getConfigurationSection(var4);
            if (var5 != null) {
               Koth var6 = new Koth(var4);
               var6.display = var5.getString("display", var4);
               var6.world = var5.getString("world", "");
               var6.hasRegion = var5.getBoolean("has-region", false);
               var6.x1 = var5.getInt("x1", 0);
               var6.y1 = var5.getInt("y1", 0);
               var6.z1 = var5.getInt("z1", 0);
               var6.x2 = var5.getInt("x2", 0);
               var6.y2 = var5.getInt("y2", 0);
               var6.z2 = var5.getInt("z2", 0);
               var6.enabled = var5.getBoolean("enabled", true);
               var6.captureSeconds = var5.getInt("capture-seconds", 300);
               var6.maxDurationSeconds = var5.getInt("max-duration-seconds", 1800);
               var6.minOnline = var5.getInt("min-online", 1);
               var6.intervalMinutes = var5.getInt("interval-minutes", 0);

               for (String var8 : var5.getStringList("schedules")) {
                  try {
                     var6.schedules.add(Schedule.fromString(var8));
                  } catch (IllegalArgumentException var10) {
                     this.plugin.getLogger().warning("KOTH " + var4 + ": ignoring invalid schedule '" + var8 + "': " + var10.getMessage());
                  }
               }

               var6.resetOnContest = false;
               var6.broadcast = var5.getBoolean("broadcast", true);
               var6.actionbar = var5.getBoolean("actionbar", true);
               var6.rewards = new ArrayList<>(var5.getStringList("rewards"));
               var6.abCapturing = var5.getString("actionbar-capturing", "");
               var6.abContested = var5.getString("actionbar-contested", "");
               var6.bossbar = var5.getBoolean("bossbar", false);
               var6.bbColor = var5.getString("bossbar-color", "WHITE");
               var6.bbStyle = var5.getString("bossbar-style", "PROGRESS");
               var6.bbTitle = var5.getString("bossbar-title", "");
               this.scheduleNext(var6);
               this.koths.put(var4.toLowerCase(Locale.ROOT), var6);
            }
         }
      }
   }

   public void save() {
      YamlConfiguration var1 = new YamlConfiguration();
      var1.set("enabled", this.globalEnabled);

      for (Koth var3 : this.koths.values()) {
         String var4 = "koths." + var3.name + ".";
         var1.set(var4 + "display", var3.display);
         var1.set(var4 + "world", var3.world);
         var1.set(var4 + "has-region", var3.hasRegion);
         var1.set(var4 + "x1", var3.x1);
         var1.set(var4 + "y1", var3.y1);
         var1.set(var4 + "z1", var3.z1);
         var1.set(var4 + "x2", var3.x2);
         var1.set(var4 + "y2", var3.y2);
         var1.set(var4 + "z2", var3.z2);
         var1.set(var4 + "enabled", var3.enabled);
         var1.set(var4 + "capture-seconds", var3.captureSeconds);
         var1.set(var4 + "max-duration-seconds", var3.maxDurationSeconds);
         var1.set(var4 + "min-online", var3.minOnline);
         var1.set(var4 + "interval-minutes", var3.intervalMinutes);
         ArrayList var5 = new ArrayList();

         for (Schedule var7 : var3.schedules) {
            var5.add(var7.toString());
         }

         var1.set(var4 + "schedules", var5);
         var1.set(var4 + "broadcast", var3.broadcast);
         var1.set(var4 + "actionbar", var3.actionbar);
         var1.set(var4 + "rewards", var3.rewards);
         var1.set(var4 + "actionbar-capturing", var3.abCapturing);
         var1.set(var4 + "actionbar-contested", var3.abContested);
         var1.set(var4 + "bossbar", var3.bossbar);
         var1.set(var4 + "bossbar-color", var3.bbColor);
         var1.set(var4 + "bossbar-style", var3.bbStyle);
         var1.set(var4 + "bossbar-title", var3.bbTitle);
      }

      try {
         var1.save(this.file);
      } catch (IOException var8) {
         this.plugin.getLogger().severe("koths.yml could not be saved: " + var8.getMessage());
      }
   }

   public Koth create(String var1) {
      Koth var2 = new Koth(var1);
      var2.captureSeconds = this.plugin.getConfig().getInt("defaults.capture-seconds", 300);
      var2.maxDurationSeconds = this.plugin.getConfig().getInt("defaults.max-duration-seconds", 1800);
      var2.rewards = new ArrayList<>(this.plugin.getConfig().getStringList("defaults.rewards"));
      this.koths.put(var1.toLowerCase(Locale.ROOT), var2);
      this.save();
      return var2;
   }

   public void delete(Koth var1) {
      if (var1.running) {
         this.stop(var1, "stopped");
      }

      this.koths.remove(var1.name.toLowerCase(Locale.ROOT));
      this.save();
   }

   public ZoneId zone() {
      String var1 = this.plugin.getConfig().getString("schedule.timezone", "Europe/Berlin");
      if (var1 != null && !var1.isBlank() && !var1.equalsIgnoreCase("system")) {
         try {
            return ZoneId.of(var1.trim());
         } catch (RuntimeException var3) {
            this.plugin.getLogger().warning("Unknown schedule.timezone '" + var1 + "' - using the server time zone.");
         }
      }

      return ZoneId.systemDefault();
   }

   public void scheduleNext(Koth var1) {
      long var2 = var1.intervalMinutes > 0 ? System.currentTimeMillis() + var1.intervalMinutes * 60000L : 0L;
      if (!var1.schedules.isEmpty()) {
         ZonedDateTime var4 = ZonedDateTime.now(this.zone());

         for (Schedule var6 : var1.schedules) {
            ZonedDateTime var7 = var6.next(var4);
            if (var7 != null) {
               long var8 = var7.toInstant().toEpochMilli();
               if (var2 == 0L || var8 < var2) {
                  var2 = var8;
               }
            }
         }
      }

      var1.nextStartMs = var2;
   }

   public void addSchedule(Koth var1, Schedule var2) {
      var1.schedules.add(var2);
      this.scheduleNext(var1);
      this.save();
   }

   public boolean removeSchedule(Koth var1, int var2) {
      if (var2 == -1) {
         var1.schedules.clear();
      } else {
         if (var2 < 0 || var2 >= var1.schedules.size()) {
            return false;
         }

         var1.schedules.remove(var2);
      }

      this.scheduleNext(var1);
      this.save();
      return true;
   }

   public String nextStartText(Koth var1) {
      return var1.nextStartMs <= 0L
         ? "-"
         : DateTimeFormatter.ofPattern("EEE dd.MM. HH:mm", Locale.ENGLISH).format(Instant.ofEpochMilli(var1.nextStartMs).atZone(this.zone()));
   }

   private static String countdown(long var0) {
      long var2 = Math.max(0L, var0);
      long var4 = var2 / 86400L;
      return var4 > 0L ? String.format("%dd %02d:%02d:%02d", var4, var2 % 86400L / 3600L, var2 % 3600L / 60L, var2 % 60L) : Text.time(var2);
   }

   public String start(Koth var1) {
      if (!this.globalEnabled) {
         return "global-disabled";
      } else if (!var1.enabled) {
         return "koth-disabled";
      } else if (var1.running) {
         return "already-running";
      } else if (!var1.hasRegion) {
         return "no-region";
      } else if (Bukkit.getWorld(var1.world) == null) {
         return "no-world";
      } else {
         var1.running = true;
         var1.startedAtMs = System.currentTimeMillis();
         var1.capturer = null;
         var1.capturerName = null;
         var1.progress = 0;
         var1.inside = 0;
         if (var1.broadcast) {
            this.plugin.broadcast("started", "%koth%", var1.display, "%time%", Text.time(var1.captureSeconds));
         }

         return null;
      }
   }

   public void stop(Koth var1, String var2) {
      boolean var3 = var1.running;
      this.hideBar(var1);
      var1.running = false;
      var1.capturer = null;
      var1.capturerName = null;
      var1.progress = 0;
      var1.inside = 0;
      this.scheduleNext(var1);
      if (var3 && var2 != null && var1.broadcast) {
         this.plugin.broadcast(var2, "%koth%", var1.display);
      }
   }

   private boolean eligible(Player var1) {
      GameMode var2 = var1.getGameMode();
      return !var1.isDead()
         && (var2 == GameMode.SURVIVAL || var2 == GameMode.ADVENTURE)
         && this.plugin.host().features().allowed("koth", var1.getWorld());
   }

   public void tick() {
      long var1 = System.currentTimeMillis();

      for (Koth var4 : new ArrayList<>(this.koths.values())) {
         if (this.globalEnabled && var4.enabled) {
            if (var4.running) {
               World var5 = Bukkit.getWorld(var4.world);
               if (var5 == null) {
                  this.stop(var4, "stopped");
               } else {
                  ArrayList<Player> var6 = new ArrayList<>();

                  for (Player var8 : var5.getPlayers()) {
                     if (this.eligible(var8) && var4.contains(var8.getLocation())) {
                        var6.add(var8);
                     }
                  }

                  var4.inside = var6.size();
                  if (var4.capturer != null) {
                     boolean var10 = false;

                     for (Player var9 : var6) {
                        if (var9.getUniqueId().equals(var4.capturer)) {
                           var10 = true;
                        }
                     }

                     if (!var10) {
                        var4.capturer = null;
                        var4.capturerName = null;
                        var4.progress = 0;
                     }
                  }

                  if (var6.size() == 1) {
                     Player var11 = (Player)var6.get(0);
                     if (!var11.getUniqueId().equals(var4.capturer)) {
                        var4.capturer = var11.getUniqueId();
                        var4.capturerName = var11.getName();
                        var4.progress = 0;
                        if (var4.broadcast) {
                           this.plugin.broadcast("capturing", "%koth%", var4.display, "%player%", var11.getName());
                        }
                     }

                     var4.progress++;
                     if (var4.progress >= var4.captureSeconds) {
                        this.win(var4, var11);
                        continue;
                     }

                     if (var4.actionbar) {
                        var11.sendActionBar(Text.c(this.actionbarText(var4, false, var11.getName(), Text.time(var4.captureSeconds - var4.progress))));
                     }
                  } else if (var6.size() > 1 && var4.actionbar) {
                     for (Player var14 : var6) {
                        var14.sendActionBar(Text.c(this.actionbarText(var4, true, var14.getName(), Text.time(var4.captureSeconds - var4.progress))));
                     }
                  }

                  this.updateBar(var4);
                  if (var4.maxDurationSeconds > 0 && (var1 - var4.startedAtMs) / 1000L >= var4.maxDurationSeconds) {
                     this.stop(var4, "timeout");
                  }
               }
            } else if (var4.hasAutoStart() && var4.hasRegion) {
               if (var4.nextStartMs == 0L) {
                  this.scheduleNext(var4);
               } else if (var1 >= var4.nextStartMs) {
                  if (Bukkit.getOnlinePlayers().size() >= var4.minOnline) {
                     if (this.start(var4) != null) {
                        this.scheduleNext(var4);
                     }
                  } else {
                     this.scheduleNext(var4);
                  }
               }
            }
         } else if (var4.running) {
            this.stop(var4, "stopped-disabled");
         }
      }
   }

   public String actionbarText(Koth var1, boolean var2, String var3, String var4) {
      String var5 = var2 ? var1.abContested : var1.abCapturing;
      if (var5 == null || var5.isEmpty()) {
         var5 = this.plugin.raw(var2 ? "contested-bar" : "capturing-bar");
      }

      return var5.replace("%koth%", var1.display).replace("%time%", var4).replace("%player%", var3);
   }

   private Color parseColor(String var1) {
      try {
         return Color.valueOf(var1.toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException var3) {
         return Color.WHITE;
      }
   }

   private Overlay parseOverlay(String var1) {
      try {
         return Overlay.valueOf(var1.toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException var3) {
         return Overlay.PROGRESS;
      }
   }

   public String bossbarTitle(Koth var1) {
      String var2 = var1.bbTitle != null && !var1.bbTitle.isEmpty()
         ? var1.bbTitle
         : this.plugin.getConfig().getString("bossbar.title", "&f%koth% &8| &f%status% &8| &f%time%");
      String var3 = Text.time(var1.capturer != null ? var1.captureSeconds - var1.progress : var1.captureSeconds);
      return var2.replace("%koth%", var1.display)
         .replace("%status%", this.status(var1))
         .replace("%time%", var3)
         .replace("%player%", var1.capturerName == null ? this.none() : var1.capturerName);
   }

   private void updateBar(Koth var1) {
      if (var1.bossbar && var1.running) {
         float var2 = var1.capturer != null ? Math.min(1.0F, (float)var1.progress / Math.max(1, var1.captureSeconds)) : 0.0F;
         Component var3 = Text.c(this.bossbarTitle(var1));
         if (var1.bar == null) {
            var1.bar = BossBar.bossBar(var3, var2, this.parseColor(var1.bbColor), this.parseOverlay(var1.bbStyle));
         } else {
            var1.bar.name(var3);
            var1.bar.progress(var2);
            var1.bar.color(this.parseColor(var1.bbColor));
            var1.bar.overlay(this.parseOverlay(var1.bbStyle));
         }

         String var4 = this.plugin.getConfig().getString("bossbar.show-to", "all").toLowerCase(Locale.ROOT);
         HashSet<UUID> var5 = new HashSet<>();

         for (Player var7 : Bukkit.getOnlinePlayers()) {
            boolean var8 = var4.equals("zone")
               ? var1.contains(var7.getLocation())
               : (var4.equals("world") ? var7.getWorld().getName().equals(var1.world) : true);
            if (var8) {
               var5.add(var7.getUniqueId());
            }
         }

         for (UUID var11 : var5) {
            if (!var1.viewers.contains(var11)) {
               Player var13 = Bukkit.getPlayer(var11);
               if (var13 != null) {
                  var13.showBossBar(var1.bar);
               }
            }
         }

         for (UUID var12 : new ArrayList<>(var1.viewers)) {
            if (!var5.contains(var12)) {
               Player var14 = Bukkit.getPlayer(var12);
               if (var14 != null) {
                  var14.hideBossBar(var1.bar);
               }
            }
         }

         var1.viewers = var5;
      } else {
         this.hideBar(var1);
      }
   }

   private void hideBar(Koth var1) {
      if (var1.bar != null) {
         for (UUID var3 : var1.viewers) {
            Player var4 = Bukkit.getPlayer(var3);
            if (var4 != null) {
               var4.hideBossBar(var1.bar);
            }
         }
      }

      var1.viewers = new HashSet<>();
      var1.bar = null;
   }

   public void shutdown() {
      for (Koth var2 : this.koths.values()) {
         this.hideBar(var2);
      }

      this.save();
   }

   private void win(Koth var1, Player var2) {
      String var3 = var2.getName();
      if (var1.broadcast) {
         this.plugin.broadcast("won", "%koth%", var1.display, "%player%", var3);
      }

      this.stop(var1, null);

      for (String var5 : var1.rewards) {
         String var6 = var5.startsWith("/") ? var5.substring(1) : var5;
         var6 = var6.replace("%player%", var3).replace("%koth%", var1.name);
         Bukkit.dispatchCommand(Bukkit.getConsoleSender(), var6);
      }
   }

   private String none() {
      return this.plugin.getConfig().getString("placeholders.none", "-");
   }

   private String ph(String var1, String var2) {
      return this.plugin.getConfig().getString("placeholders." + var1, var2);
   }

   private Koth firstRunning() {
      for (Koth var2 : this.koths.values()) {
         if (var2.running) {
            return var2;
         }
      }

      return null;
   }

   private Koth soonest() {
      Koth var1 = null;

      for (Koth var3 : this.koths.values()) {
         if (var3.enabled && !var3.running && var3.hasAutoStart() && var3.nextStartMs > 0L && (var1 == null || var1.nextStartMs > var3.nextStartMs)) {
            var1 = var3;
         }
      }

      return var1;
   }

   private String status(Koth var1) {
      if (!this.globalEnabled || !var1.enabled) {
         return this.ph("disabled", "Disabled");
      } else if (!var1.running) {
         return this.ph("idle", "Idle");
      } else if (var1.inside > 1) {
         return this.ph("contested", "Contested");
      } else {
         return var1.capturer != null ? this.ph("capturing", "Capturing") : this.ph("empty", "Empty");
      }
   }

   private String value(Koth var1, String var2) {
      if (var1 == null) {
         return this.none();
      } else {
         switch (var2) {
            case "name":
            case "display":
               return var1.display;
            case "status":
               return this.status(var1);
            case "capturer":
               return var1.running && var1.capturerName != null ? var1.capturerName : this.none();
            case "time":
               if (!var1.running) {
                  return this.none();
               }

               return Text.time(var1.capturer != null ? var1.captureSeconds - var1.progress : var1.captureSeconds);
            case "capture":
               return Text.time(var1.captureSeconds);
            case "players":
               return String.valueOf(var1.running ? var1.inside : 0);
            case "next":
               if (this.globalEnabled && var1.enabled && !var1.running && var1.hasAutoStart() && var1.nextStartMs > 0L) {
                  return countdown((var1.nextStartMs - System.currentTimeMillis()) / 1000L);
               }

               return this.none();
            case "at":
               if (this.globalEnabled && var1.enabled && !var1.running && var1.hasAutoStart() && var1.nextStartMs > 0L) {
                  return this.nextStartText(var1);
               }

               return this.none();
            default:
               return null;
         }
      }
   }

   public String placeholder(String var1) {
      String var2 = var1.toLowerCase(Locale.ROOT);
      switch (var2) {
         case "active":
            int var5 = 0;

            for (Koth var12 : this.koths.values()) {
               if (var12.running) {
                  var5++;
               }
            }

            return String.valueOf(var5);
         case "enabled":
            return this.globalEnabled ? "true" : "false";
         case "next":
            Koth var6 = this.soonest();
            return var6 == null ? this.none() : this.value(var6, "next");
         case "nextat":
            Koth var7 = this.soonest();
            return var7 == null ? this.none() : this.value(var7, "at");
         case "name":
         case "display":
         case "capturer":
         case "time":
         case "players":
         case "capture":
            return this.value(this.firstRunning(), var2);
         case "status":
            Koth var8 = this.firstRunning();
            if (var8 != null) {
               return this.status(var8);
            }

            return this.globalEnabled ? this.ph("idle", "Idle") : this.ph("disabled", "Disabled");
         default:
            int var9 = var2.lastIndexOf(95);
            if (var9 <= 0) {
               return null;
            } else {
               Koth var10 = this.get(var2.substring(0, var9));
               return var10 == null ? null : this.value(var10, var2.substring(var9 + 1));
            }
      }
   }
}
