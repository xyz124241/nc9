package de.neptun.koth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class KothCommand implements CommandExecutor, TabCompleter {
   private static final List<String> SUBS = List.of(
      "menu",
      "list",
      "info",
      "wand",
      "create",
      "delete",
      "start",
      "stop",
      "toggle",
      "enable",
      "disable",
      "tp",
      "setregion",
      "coords",
      "world",
      "display",
      "set",
      "schedule",
      "reward",
      "reload"
   );
   private final KothPlugin plugin;

   public KothCommand(KothPlugin var1) {
      this.plugin = var1;
   }

   private Koth need(CommandSender var1, String[] var2, int var3) {
      if (var2.length <= var3) {
         this.plugin.msg(var1, "usage");
         return null;
      } else {
         Koth var4 = this.plugin.koths().get(var2[var3]);
         if (var4 == null) {
            this.plugin.msg(var1, "unknown-koth", "%name%", var2[var3]);
         }

         return var4;
      }
   }

   private void list(CommandSender var1) {
      KothManager var2 = this.plugin.koths();
      this.plugin.text(var1, "&fKOTHs &8(" + (var2.isGlobalEnabled() ? "system on" : "system OFF") + ")");
      if (var2.all().isEmpty()) {
         this.plugin.text(var1, "&8No KOTHs yet.");
      }

      for (Koth var4 : var2.all().values()) {
         this.plugin
            .text(
               var1,
               "&f"
                  + var4.display
                  + " &8| &f"
                  + var2.placeholder(var4.name + "_status")
                  + " &8| next: &f"
                  + var2.placeholder(var4.name + "_next")
                  + " &8| time: &f"
                  + var2.placeholder(var4.name + "_time")
            );
      }
   }

   private void schedule(CommandSender var1, String[] var2) {
      Koth var3 = this.need(var1, var2, 1);
      if (var3 != null) {
         KothManager var4 = this.plugin.koths();
         String var5 = var2.length >= 3 ? var2[2].toLowerCase(Locale.ROOT) : "list";
         switch (var5) {
            case "list":
               this.plugin.text(var1, "&fAuto start of &f" + var3.display + "&f: &f" + var3.autoText() + " &8(time zone &f" + var4.zone() + "&8)");

               for (int var14 = 0; var14 < var3.schedules.size(); var14++) {
                  this.plugin.text(var1, "&8#" + (var14 + 1) + " &f" + var3.schedules.get(var14).pretty());
               }

               this.plugin.text(var1, "&8Next start: &f" + var4.nextStartText(var3));
               break;
            case "add":
               String var8 = null;
               ArrayList var9 = new ArrayList();

               for (int var15 = 3; var15 < var2.length; var15++) {
                  if (var8 == null && Schedule.looksLikeTime(var2[var15])) {
                     var8 = var2[var15];
                  } else {
                     var9.add(var2[var15]);
                  }
               }

               if (var8 == null) {
                  this.plugin
                     .text(
                        var1,
                        "&fUsage: /koth schedule <name> add <time> [days]  &8time: 12:30  |  hourly (every full hour)  |  hourly:1-3,12-23 (only these hours)   days: sat  |  mon-fri  |  weekend"
                     );
                  return;
               }

               try {
                  Schedule var16 = Schedule.parse(var8, String.join(",", var9));
                  var4.addSchedule(var3, var16);
                  this.plugin.text(var1, "&fAdded: &f" + var16.pretty() + " &8(time zone &f" + var4.zone() + "&8). Next start: &f" + var4.nextStartText(var3));
                  if (!var3.hasRegion) {
                     this.plugin.text(var1, "&fNote: this KOTH has no region yet, so it will not start.");
                  }
               } catch (IllegalArgumentException var13) {
                  this.plugin.text(var1, "&f" + var13.getMessage());
               }
               break;
            case "remove":
               if (var2.length < 4) {
                  this.plugin.text(var1, "&fUsage: /koth schedule <name> remove <number|all>");
                  return;
               }

               int var10;
               if (var2[3].equalsIgnoreCase("all")) {
                  var10 = -1;
               } else {
                  try {
                     var10 = Integer.parseInt(var2[3]) - 1;
                  } catch (NumberFormatException var12) {
                     this.plugin.text(var1, "&fNot a number.");
                     return;
                  }
               }

               this.plugin
                  .text(
                     var1,
                     var4.removeSchedule(var3, var10)
                        ? "&fRemoved. Auto start: &f" + var3.autoText()
                        : "&fNo schedule with that number (see /koth schedule " + var3.name + " list)."
                  );
               break;
            case "clear":
               var4.removeSchedule(var3, -1);
               this.plugin.text(var1, "&fAll fixed times removed. Auto start: &f" + var3.autoText());
               break;
            default:
               this.plugin.text(var1, "&fUsage: /koth schedule <name> [list|add <HH:mm> [days]|remove <number|all>|clear]");
         }
      }
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      boolean var5 = var1.hasPermission("koth.admin");
      if (var4.length == 0) {
         if (var5 && var1 instanceof Player) {
            KothMenu.openMain(this.plugin, (Player)var1);
         } else {
            this.list(var1);
         }

         return true;
      } else {
         String var6 = var4[0].toLowerCase(Locale.ROOT);
         if (var6.equals("list")) {
            this.list(var1);
            return true;
         } else if (var6.equals("info")) {
            Koth var26 = this.need(var1, var4, 1);
            if (var26 == null) {
               return true;
            } else {
               KothManager var8 = this.plugin.koths();
               this.plugin
                  .text(
                     var1,
                     "&f"
                        + var26.display
                        + " &8| status &f"
                        + var8.placeholder(var26.name + "_status")
                        + " &8| capturer &f"
                        + var8.placeholder(var26.name + "_capturer")
                        + " &8| time &f"
                        + var8.placeholder(var26.name + "_time")
                        + " &8| next &f"
                        + var8.placeholder(var26.name + "_next")
                  );
               return true;
            }
         } else if (!var5) {
            this.plugin.msg(var1, "no-permission");
            return true;
         } else {
            KothManager var7 = this.plugin.koths();
            switch (var6) {
               case "menu":
                  if (!(var1 instanceof Player)) {
                     this.plugin.msg(var1, "players-only");
                  } else {
                     KothMenu.openMain(this.plugin, (Player)var1);
                  }
                  break;
               case "wand":
                  if (!(var1 instanceof Player)) {
                     this.plugin.msg(var1, "players-only");
                  } else {
                     ((Player)var1).getInventory().addItem(new ItemStack[]{this.plugin.wand()});
                     this.plugin.msg(var1, "wand-given");
                  }
                  break;
               case "create":
                  if (var4.length < 2) {
                     this.plugin.msg(var1, "usage");
                  } else if (!MenuListener.NAME.matcher(var4[1]).matches()) {
                     this.plugin.msg(var1, "invalid-name");
                  } else if (var7.get(var4[1]) != null) {
                     this.plugin.msg(var1, "exists");
                  } else {
                     Koth var27 = var7.create(var4[1]);
                     if (var1 instanceof Player) {
                        this.plugin.applySelection((Player)var1, var27);
                     }

                     this.plugin.msg(var1, "created", "%koth%", var27.name);
                  }
                  break;
               case "delete":
                  Koth var10 = this.need(var1, var4, 1);
                  if (var10 != null) {
                     String var28 = var10.display;
                     var7.delete(var10);
                     this.plugin.msg(var1, "deleted", "%koth%", var28);
                  }
                  break;
               case "start":
                  Koth var11 = this.need(var1, var4, 1);
                  if (var11 != null) {
                     String var31 = var7.start(var11);
                     if (var31 != null) {
                        this.plugin.msg(var1, var31);
                     }
                  }
                  break;
               case "stop":
                  if (var4.length >= 2 && var4[1].equalsIgnoreCase("all")) {
                     for (Koth var32 : new ArrayList<>(var7.all().values())) {
                        if (var32.running) {
                           var7.stop(var32, "stopped");
                        }
                     }
                  } else {
                     Koth var29 = this.need(var1, var4, 1);
                     if (var29 != null) {
                        var7.stop(var29, "stopped");
                     }
                  }
                  break;
               case "schedule":
                  this.schedule(var1, var4);
                  break;
               case "toggle":
                  boolean var12 = var4.length >= 2 ? var4[1].equalsIgnoreCase("on") : !var7.isGlobalEnabled();
                  var7.setGlobalEnabled(var12);
                  this.plugin.msg(var1, var12 ? "toggled-on" : "toggled-off");
                  break;
               case "enable":
               case "disable":
                  Koth var13 = this.need(var1, var4, 1);
                  if (var13 != null) {
                     var13.enabled = var6.equals("enable");
                     var7.scheduleNext(var13);
                     var7.save();
                     this.plugin.msg(var1, var13.enabled ? "koth-enabled" : "koth-disabled-now", "%koth%", var13.display);
                  }
                  break;
               case "tp":
                  if (!(var1 instanceof Player)) {
                     this.plugin.msg(var1, "players-only");
                  } else {
                     Koth var34 = this.need(var1, var4, 1);
                     if (var34 != null) {
                        World var36 = Bukkit.getWorld(var34.world);
                        if (var34.hasRegion && var36 != null) {
                           ((Player)var1)
                              .teleport(
                                 new Location(
                                    var36,
                                    (Math.min(var34.x1, var34.x2) + Math.max(var34.x1, var34.x2)) / 2.0 + 0.5,
                                    Math.max(var34.y1, var34.y2) + 1.0,
                                    (Math.min(var34.z1, var34.z2) + Math.max(var34.z1, var34.z2)) / 2.0 + 0.5
                                 )
                              );
                        } else {
                           this.plugin.msg(var1, "no-region");
                        }
                     }
                  }
                  break;
               case "setregion":
                  if (!(var1 instanceof Player)) {
                     this.plugin.msg(var1, "players-only");
                  } else {
                     Koth var33 = this.need(var1, var4, 1);
                     if (var33 != null) {
                        String var35 = this.plugin.applySelection((Player)var1, var33);
                        this.plugin.msg(var1, var35 == null ? "region-set" : var35, "%koth%", var33.display);
                     }
                  }
                  break;
               case "coords": {
                  Koth kcc = this.need(var1, var4, 1);
                  if (kcc == null) {
                     break;
                  }
                  if (var4.length < 8) {
                     this.plugin.text(var1, "&fUsage: /koth coords <name> <x1> <y1> <z1> <x2> <y2> <z2> [world]");
                     break;
                  }
                  int[] kcv = new int[6];
                  try {
                     for (int kci = 0; kci < 6; kci++) {
                        kcv[kci] = (int)Math.floor(Double.parseDouble(var4[2 + kci]));
                     }
                  } catch (NumberFormatException kce) {
                     this.plugin.text(var1, "&fThe coordinates must be numbers.");
                     break;
                  }
                  String kcw = null;
                  if (var4.length >= 9) {
                     kcw = this.plugin.findWorld(var4[8]);
                     if (kcw == null) {
                        this.plugin.text(var1, "&fWorld &f" + var4[8] + " &fis not loaded.");
                        break;
                     }
                  } else if (!kcc.world.isEmpty()) {
                     kcw = kcc.world;
                  } else if (var1 instanceof Player) {
                     kcw = ((Player)var1).getWorld().getName();
                  }
                  if (kcw == null) {
                     this.plugin.text(var1, "&fGive the world as the last argument: /koth coords <name> x1 y1 z1 x2 y2 z2 <world>");
                     break;
                  }
                  kcc.world = kcw;
                  kcc.x1 = kcv[0];
                  kcc.y1 = kcv[1];
                  kcc.z1 = kcv[2];
                  kcc.x2 = kcv[3];
                  kcc.y2 = kcv[4];
                  kcc.z2 = kcv[5];
                  kcc.hasRegion = true;
                  var7.save();
                  this.plugin.msg(var1, "region-set", "%koth%", kcc.display);
                  this.plugin.text(var1, "&8" + kcc.regionText());
                  break;
               }
               case "world": {
                  Koth kcx = this.need(var1, var4, 1);
                  if (kcx == null) {
                     break;
                  }
                  if (var4.length < 3) {
                     this.plugin.text(var1, "&fUsage: /koth world <name> <world>  &8(e.g. /koth world hill pvp)");
                     break;
                  }
                  String kcr = this.plugin.findWorld(var4[2]);
                  if (kcr == null) {
                     this.plugin.text(var1, "&fWorld &f" + var4[2] + " &fis not loaded. Create or import it first (/mv scan).");
                     break;
                  }
                  kcx.world = kcr;
                  var7.save();
                  this.plugin.text(var1, "&fKOTH &f" + kcx.display + " &fis now connected to the world &f" + kcr + "&f.");
                  if (!kcx.hasRegion) {
                     this.plugin.text(var1, "&fNow set the area: /koth coords " + kcx.name + " x1 y1 z1 x2 y2 z2");
                  } else {
                     this.plugin.text(var1, "&8" + kcx.regionText());
                  }
                  break;
               }
               case "display":
                  Koth var14 = this.need(var1, var4, 1);
                  if (var14 != null && var4.length >= 3) {
                     var14.display = String.join(" ", Arrays.copyOfRange(var4, 2, var4.length));
                     var7.save();
                  }
                  break;
               case "set":
                  Koth var15 = this.need(var1, var4, 1);
                  if (var15 != null) {
                     if (var4.length < 4) {
                        this.plugin.text(var1, "&fUsage: /koth set <name> <capture|duration|interval|minonline> <number>");
                     } else {
                        int var37;
                        try {
                           var37 = Integer.parseInt(var4[3]);
                        } catch (NumberFormatException var25) {
                           this.plugin.text(var1, "&fNot a number.");
                           return true;
                        }

                        String var38 = var4[2].toLowerCase(Locale.ROOT);
                        switch (var38) {
                           case "capture":
                              var15.captureSeconds = Math.max(5, var37);
                              break;
                           case "duration":
                              var15.maxDurationSeconds = Math.max(0, var37);
                              break;
                           case "interval":
                              var15.intervalMinutes = Math.max(0, var37);
                              var7.scheduleNext(var15);
                              break;
                           case "minonline":
                              var15.minOnline = Math.max(1, var37);
                              break;
                           default:
                              this.plugin.text(var1, "&fUsage: /koth set <name> <capture|duration|interval|minonline> <number>");
                              return true;
                        }

                        var7.save();
                        this.plugin.text(var1, "&fSaved.");
                     }
                  }
                  break;
               case "reward":
                  if (var4.length < 3) {
                     this.plugin.text(var1, "&fUsage: /koth reward <add|key|list|clear> <name> ...");
                  } else {
                     Koth var16 = this.need(var1, var4, 2);
                     if (var16 != null) {
                        String var17 = var4[1].toLowerCase(Locale.ROOT);
                        switch (var17) {
                           case "add":
                              if (var4.length < 4) {
                                 this.plugin.text(var1, "&fUsage: /koth reward add <name> <command...>  (%player% = winner)");
                                 return true;
                              }

                              String var20 = String.join(" ", Arrays.copyOfRange(var4, 3, var4.length));
                              var16.rewards.add(var20.startsWith("/") ? var20.substring(1) : var20);
                              break;
                           case "key":
                              if (var4.length < 4) {
                                 this.plugin.text(var1, "&fUsage: /koth reward key <name> <crate-key> [amount]");
                                 return true;
                              }

                              int var21 = 1;
                              if (var4.length >= 5) {
                                 try {
                                    var21 = Math.max(1, Integer.parseInt(var4[4]));
                                 } catch (NumberFormatException var24) {
                                    var21 = 1;
                                 }
                              }

                              var16.rewards.add(this.plugin.keyRewardCommand(var4[3], var21));
                              break;
                           case "clear":
                              var16.rewards.clear();
                              break;
                           case "list":
                              if (var16.rewards.isEmpty()) {
                                 this.plugin.text(var1, "&8No rewards.");
                              }

                              for (String var23 : var16.rewards) {
                                 this.plugin.text(var1, "&f- " + var23);
                              }

                              return true;
                           default:
                              this.plugin.text(var1, "&fUsage: /koth reward <add|key|list|clear> <name> ...");
                              return true;
                        }

                        var7.save();
                        this.plugin.text(var1, "&fSaved. Rewards: &f" + var16.rewards.size());
                     }
                  }
                  break;
               case "reload":
                  this.plugin.reloadAll();
                  this.plugin.msg(var1, "reloaded");
                  break;
               default:
                  this.plugin.msg(var1, "usage");
            }

            return true;
         }
      }
   }

   public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
      ArrayList<String> var5 = new ArrayList<>();
      if (var4.length == 1) {
         if (var1.hasPermission("koth.admin")) {
            var5.addAll(SUBS);
         } else {
            var5.addAll(List.of("list", "info"));
         }
      } else if (var4.length == 2) {
         String var6 = var4[0].toLowerCase(Locale.ROOT);
         if (List.of("info", "delete", "start", "tp", "setregion", "coords", "world", "display", "set", "schedule", "enable", "disable").contains(var6)) {
            var5.addAll(this.plugin.koths().all().keySet());
         } else if (var6.equals("stop")) {
            var5.add("all");
            var5.addAll(this.plugin.koths().all().keySet());
         } else if (var6.equals("toggle")) {
            var5.addAll(List.of("on", "off"));
         } else if (var6.equals("reward")) {
            var5.addAll(List.of("add", "key", "list", "clear"));
         }
      } else if (var4.length == 3) {
         String var9 = var4[0].toLowerCase(Locale.ROOT);
         if (var9.equals("world")) {
            for (World kw : Bukkit.getWorlds()) {
               var5.add(kw.getName());
            }
         } else if (var9.equals("schedule")) {
            var5.addAll(List.of("list", "add", "remove", "clear"));
         } else if (var9.equals("set")) {
            var5.addAll(List.of("capture", "duration", "interval", "minonline"));
         } else if (var9.equals("reward")) {
            var5.addAll(this.plugin.koths().all().keySet());
         }
      }

      if (var4.length >= 4 && var4[0].equalsIgnoreCase("schedule")) {
         String var10 = var4[2].toLowerCase(Locale.ROOT);
         if (var10.equals("add")) {
            var5.addAll(List.of("12:00", "12:30", "18:00", "20:00", "hourly", "hourly:12-23"));
            var5.addAll(List.of("daily", "mon", "tue", "wed", "thu", "fri", "sat", "sun", "mon-fri", "weekend"));
         } else if (var10.equals("remove")) {
            Koth var7 = this.plugin.koths().get(var4[1]);
            if (var7 != null) {
               for (int var8 = 1; var8 <= var7.schedules.size(); var8++) {
                  var5.add(String.valueOf(var8));
               }
            }

            var5.add("all");
         }
      }

      String var11 = var4[var4.length - 1].toLowerCase(Locale.ROOT);
      var5.removeIf(var1x -> !var1x.toLowerCase(Locale.ROOT).startsWith(var11));
      return var5;
   }
}
