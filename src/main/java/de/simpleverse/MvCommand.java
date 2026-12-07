package de.simpleverse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class MvCommand implements CommandExecutor, TabCompleter {
   private static final List<String> SUBS = List.of(
      "create",
      "import",
      "delete",
      "unload",
      "load",
      "list",
      "info",
      "state",
      "reload",
      "scan",
      "setspawn",
      "spawn",
      "meta",
      "tp",
      "op",
      "deop",
      "setlobby",
      "set",
      "lobby",
      "portal",
      "nether",
      "end",
      "chat",
      "lock",
      "unlock",
      "rename",
      "connect",
      "disconnect",
      "enter",
      "respawnpoint",
      "admin",
      "joinlobby",
      "help"
   );
   private static final List<String> TYPES = List.of("normal", "flat", "amplified", "large_biomes", "void");
   private static final List<String> ENVS = List.of("normal", "nether", "end");
   private final SimpleVerse pl;
   private final Set<String> pendingDelete = new HashSet<>();

   public MvCommand(SimpleVerse var1) {
      this.pl = var1;
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      if (var4.length == 1 && !SUBS.contains(var4[0].toLowerCase(Locale.ROOT)) && !var4[0].equalsIgnoreCase("neu") && this.pl.worlds().find(var4[0]) != null) {
         return new SvtpCommand(this.pl).onCommand(var1, var2, var3, var4);
      } else if (!this.pl.isAdmin(var1)) {
         this.pl.msg(var1, "&fYou do not have permission. Use &f/sv <world>&f or &f/lobby&f.");
         return true;
      } else {
         if (var4.length >= 2 && var4[0].equalsIgnoreCase("set") && (var4[1].equalsIgnoreCase("lobby") || var4[1].equalsIgnoreCase("spawn"))) {
            String[] var5 = new String[var4.length - 1];
            var5[0] = "set" + var4[1].toLowerCase(Locale.ROOT);
            System.arraycopy(var4, 2, var5, 1, var4.length - 2);
            var4 = var5;
         }

         if (var4.length >= 2 && !SUBS.contains(var4[0].toLowerCase(Locale.ROOT)) && var4[1].equalsIgnoreCase("respawnpoint")
            && this.pl.worlds().find(var4[0]) != null) {
            String[] swapped = new String[var4.length];
            swapped[0] = "respawnpoint";
            swapped[1] = var4[0];
            System.arraycopy(var4, 2, swapped, 2, var4.length - 2);
            var4 = swapped;
         }

         if (var4.length != 0 && !var4[0].equalsIgnoreCase("help")) {
            String var10 = var4[0].toLowerCase(Locale.ROOT);
            switch (var10) {
               case "create":
               case "neu":
                  this.create(var1, var4, false);
                  break;
               case "import":
                  this.create(var1, var4, true);
                  break;
               case "delete":
                  this.delete(var1, var4);
                  break;
               case "unload":
                  if (var4.length < 2) {
                     return this.usage(var1, "/mv unload <world>");
                  }

                  this.result(var1, this.pl.worlds().unload(var4[1]), "World &f" + var4[1] + " &funloaded.");
                  break;
               case "load":
                  if (var4.length < 2) {
                     return this.usage(var1, "/mv load <world>");
                  }

                  this.result(var1, this.pl.worlds().load(var4[1]), "World &f" + var4[1] + " &floaded.");
                  break;
               case "list":
                  this.list(var1);
                  break;
               case "info":
               case "state":
                  this.info(var1, var4);
                  break;
               case "scan":
                  this.pl.msg(var1, "&fSuche in plugins/NeptunCore/simpleverse/worlds/ nach neuen Welten ...");
                  for (String line : this.pl.worlds().scanInbox()) {
                     this.pl.msg(var1, "&f" + line);
                  }
                  break;
               case "reload":
                  this.pl.reloadAll();
                  this.pl.msg(var1, "&fConfig, worlds and portals reloaded.");
                  break;
               case "setspawn":
                  this.setSpawnCmd(var1, var4);
                  break;
               case "enter":
               case "goto":
                  this.enter(var1, var4);
                  break;
               case "connect":
               case "conect":
               case "link":
                  this.connect(var1, var4, true);
                  break;
               case "disconnect":
               case "unlink":
                  this.connect(var1, var4, false);
                  break;
               case "respawnpoint":
                  this.respawnPoint(var1, var4);
                  break;
               case "spawn":
                  this.spawn(var1, var4);
                  break;
               case "meta":
                  this.meta(var1, var4);
                  break;
               case "tp":
                  this.tp(var1, var4, false);
                  break;
               case "admin":
                  if (var4.length >= 2 && var4[1].equalsIgnoreCase("tp")) {
                     this.tp(var1, Arrays.copyOfRange(var4, 1, var4.length), true);
                  } else {
                     return this.usage(var1, "/mv admin tp <world> [player]");
                  }
                  break;
               case "joinlobby":
                  if (var4.length < 2 || !(var4[1].equalsIgnoreCase("on") || var4[1].equalsIgnoreCase("off"))) {
                     return this.usage(var1, "/mv joinlobby on|off");
                  }

                  this.pl.getConfig().set("join-lobby", var4[1].equalsIgnoreCase("on"));
                  this.pl.saveConfig();
                  this.pl.msg(var1, var4[1].equalsIgnoreCase("on") ? "&fEverybody now joins in the lobby." : "&fPlayers now join where they logged out.");
                  break;
               case "op":
                  this.op(var1, var4, true);
                  break;
               case "deop":
                  this.op(var1, var4, false);
                  break;
               case "setlobby":
                  if (!(var1 instanceof Player var12)) {
                     return this.onlyPlayer(var1);
                  }

                  this.pl.worlds().setLobby(var12.getLocation());
                  this.pl.msg(var1, "&fLobby set.");
                  break;
               case "lobby":
                  if (!(var1 instanceof Player var11)) {
                     return this.onlyPlayer(var1);
                  }

                  var11.teleport(this.pl.worlds().lobby());
                  break;
               case "portal":
                  this.portal(var1, var4);
                  break;
               case "nether":
               case "end":
                  this.dimension(var1, var4);
                  break;
               case "chat":
                  this.chat(var1, var4);
                  break;
               case "lock":
               case "unlock":
                  if (var4.length < 2) {
                     return this.usage(var1, "/sv <world> lock|unlock");
                  }

                  this.lock(var1, var4[1], var4[0].equalsIgnoreCase("lock"));
                  break;
               case "rename":
                  if (var4.length < 3) {
                     return this.usage(var1, "/sv <world> rename <name>");
                  }

                  this.rename(var1, var4[1], String.join(" ", Arrays.copyOfRange(var4, 2, var4.length)));
                  break;
               default:
                  if (var4.length >= 2 && this.pl.worlds().find(var4[0]) != null) {
                     String var7 = var4[1].toLowerCase(Locale.ROOT);
                     if (!var7.equals("lock") && !var7.equals("unlock")) {
                        String var8 = var7.equals("alwaysspawn") || var7.equals("always-spawn") || var7.equals("always")
                           ? "spawn"
                           : (!var7.equals("lastlogout") && !var7.equals("last-logout") && !var7.equals("last") ? null : "last");
                        if (var8 != null) {
                           World var9 = this.pl.worlds().find(var4[0]);
                           this.result(
                              var1,
                              this.pl.worlds().setMeta(var9, "mode", var8),
                              var8.equals("spawn")
                                 ? "Players now always start at the spawn of &f" + var9.getName() + "&f."
                                 : "Players now return to their last location in &f" + var9.getName() + "&f."
                           );
                        } else if (var7.equals("rename")) {
                           if (var4.length < 3) {
                              return this.usage(var1, "/sv " + var4[0] + " rename <name>");
                           }

                           this.rename(var1, var4[0], String.join(" ", Arrays.copyOfRange(var4, 2, var4.length)));
                        } else {
                           this.help(var1);
                        }
                     } else {
                        this.lock(var1, var4[0], var7.equals("lock"));
                     }
                  } else {
                     this.help(var1);
                  }
            }

            return true;
         } else {
            this.help(var1);
            return true;
         }
      }
   }

   /** /mv setspawn [world]: the spawn of that world (default: the world you stand in) becomes the place you stand. */
   private void setSpawnCmd(CommandSender var1, String[] var2) {
      if (!(var1 instanceof Player var3)) {
         this.onlyPlayer(var1);
         return;
      }
      World var4 = var2.length >= 2 ? this.world(var1, var2[1]) : var3.getWorld();
      if (var4 == null) {
         return;
      }
      if (var2.length >= 3 && var2[2].equalsIgnoreCase("reset")) {
         this.pl.worlds().resetSpawn(var4);
         this.pl.msg(var1, "&fSpawn of &f" + this.pl.worlds().displayName(var4) + " &fis back to its own spawn.");
         return;
      }
      this.pl.worlds().setSpawn(var4, var3.getLocation());
      this.pl.msg(var1, "&fSpawn of &f" + this.pl.worlds().displayName(var4) + " &fset to your position in &f"
         + this.pl.worlds().displayName(var3.getWorld()) + "&f.");
   }

   /** /mv enter &lt;world&gt;: goes to the real spawn inside that world, even if its spawn was set in another world. */
   private void enter(CommandSender var1, String[] var2) {
      if (!(var1 instanceof Player var3)) {
         this.onlyPlayer(var1);
         return;
      }
      if (var2.length < 2) {
         this.usage(var1, "/mv enter <world>");
         return;
      }
      World var4 = this.world(var1, var2[1]);
      if (var4 != null) {
         var3.teleport(this.pl.worlds().realSpawn(var4));
         this.pl.notice(var1, "&fYou are in &f" + this.pl.worlds().displayName(var4) + "&f.");
      }
   }

   /** /mv respawnpoint [world] [setspawn]: where players of this world respawn after dying (bed/anchor still wins). */
   private void respawnPoint(CommandSender var1, String[] var2) {
      if (!(var1 instanceof Player var3)) {
         this.onlyPlayer(var1);
         return;
      }
      boolean var5 = var2.length < 2 || var2[1].equalsIgnoreCase("setspawn");
      World var4 = var5 ? var3.getWorld() : this.world(var1, var2[1]);
      if (var4 == null) {
         return;
      }
      this.pl.worlds().setRespawn(var4, var3.getLocation());
      this.pl.msg(var1, "&fRespawn point of &f" + this.pl.worlds().displayName(var4)
         + " &fset to your position. A bed or respawn anchor still overrides it.");
   }

   /** /mv connect|disconnect &lt;world&gt; &lt;world&gt; */
   private void connect(CommandSender var1, String[] var2, boolean var3) {
      if (var2.length < 3) {
         this.usage(var1, "/mv " + (var3 ? "connect" : "disconnect") + " <world> <world>");
         return;
      }
      World var4 = this.world(var1, var2[1]);
      World var5 = this.world(var1, var2[2]);
      if (var4 == null || var5 == null) {
         return;
      }
      if (var4.equals(var5)) {
         this.pl.msg(var1, "&fPick two different worlds.");
         return;
      }
      String var6 = var3 ? this.pl.worlds().connect(var4, var5) : this.pl.worlds().disconnect(var4, var5);
      if (var6 != null) {
         this.pl.msg(var1, "&f" + var6);
         return;
      }
      for (Player var7 : Bukkit.getOnlinePlayers()) {
         if (var7.getWorld().equals(var4) || var7.getWorld().equals(var5)) {
            this.pl.store().rebind(var7);
         }
      }
      this.pl.msg(var1, var3
         ? "&fWorlds &f" + var4.getName() + " &fand &f" + var5.getName() + " &fare connected: same chat, join/leave messages, tab list, inventory and gamemode."
         : "&fWorlds &f" + var4.getName() + " &fand &f" + var5.getName() + " &fare no longer connected.");
   }

   private boolean usage(CommandSender var1, String var2) {
      this.pl.msg(var1, "&fUsage: " + var2);
      return true;
   }

   private boolean onlyPlayer(CommandSender var1) {
      this.pl.msg(var1, "&fThis only works as a player.");
      return true;
   }

   private void result(CommandSender var1, String var2, String var3) {
      if (var2 == null) {
         this.pl.msg(var1, "&f" + var3);
      } else {
         this.pl.msg(var1, "&f" + var2);
      }
   }

   private void help(CommandSender var1) {
      this.pl.raw(var1, "&8--- &f&lSimpleVerse &8---");

      for (String[] var6 : new String[][]{
         {"/sv <world>", "Go to a world (all players)"},
         {"/lobby, /spawn", "Go to the lobby / spawn of this world (all players)"},
         {"/mv create <name> <normal|void> [seed]", "New world (normal gets its own Nether + End, void does not)"},
         {"/mv nether|end enable|disable [world]", "Turn Nether/End of a world on/off"},
         {"/mv chat enable|disable", "See chat of all worlds where you are op"},
         {"/sv <world> rename <name>", "Change the display name of a world"},
         {"/sv <world> lock|unlock", "Lock a world (only ops in all worlds may enter)"},
         {"/sv <world> alwaysspawn|lastlogout", "Return to the spawn always, or to the last location"},
         {"/mv scan", "Welten aus plugins/NeptunCore/simpleverse/worlds/<name>/ importieren"},
         {"/mv import <name> [normal|nether|end]", "Import an existing world folder"},
         {"/mv delete <world>", "Delete a world (with confirmation)"},
         {"/mv load|unload <world>", "Load / unload a world"},
         {"/mv list", "All worlds"},
         {"/mv info|state [world]", "Details about a world"},
         {"/mv meta <world> [key] [value]", "alias, mode, gamemode, pvp, difficulty, nether, end, autoload"},
         {"/mv set spawn | /mv spawn [world]", "Set the spawn of this world / go there"},
         {"/mv tp <world> [player]  (or /tp <world>)", "Teleport to a world"},
         {"/mv op|deop <player> [world]", "Op for one world only"},
         {"/mv set lobby", "Set the lobby (also /setlobby)"},
         {"/mv portal pos1|pos2|create|delete|list", "Custom portals"},
         {"/mv portal <name> setspawn|reset", "Where a portal brings you out (your position / the world spawn)"},
         {"/mv admin tp <world> [player]", "Teleport to a Nether/End world (normal tp only reaches main worlds)"},
         {"/mv joinlobby on|off", "Everybody joins in the lobby (/setlobby)"},
         {"/mv reload", "Reload"}
      }) {
         this.pl.raw(var1, "&f" + var6[0] + " &8- &f" + var6[1]);
      }
   }

   private World world(CommandSender var1, String var2) {
      World var3 = this.pl.worlds().find(var2);
      if (var3 == null) {
         this.pl.msg(var1, "&fWorld '" + var2 + "' not found or not loaded.");
      }

      return var3;
   }

   private void create(CommandSender var1, String[] var2, boolean var3) {
      if (var2.length < 2) {
         this.usage(var1, var3 ? "/mv import <name> [normal|nether|end]" : "/mv create <name> [normal|nether|end] [type] [seed]");
      } else {
         Environment var4 = Environment.NORMAL;
         String var5 = "NORMAL";
         Long var6 = null;
         int var7 = 2;
         if (var2.length > var7) {
            String var8 = var2[var7].toLowerCase(Locale.ROOT);
            switch (var8) {
               case "normal":
                  var4 = Environment.NORMAL;
                  var7++;
                  break;
               case "nether":
                  var4 = Environment.NETHER;
                  var7++;
                  break;
               case "end":
               case "the_end":
                  var4 = Environment.THE_END;
                  var7++;
            }
         }

         if (!var3 && var2.length > var7 && TYPES.contains(var2[var7].toLowerCase(Locale.ROOT))) {
            var5 = var2[var7].toUpperCase(Locale.ROOT);
            var7++;
         }

         if (!var3 && var2.length > var7) {
            try {
               var6 = Long.parseLong(var2[var7]);
            } catch (NumberFormatException var10) {
               var6 = (long)var2[var7].hashCode();
            }
         }

         this.pl.msg(var1, "&fWorld &f" + var2[1] + " &fis being " + (var3 ? "imported" : "created") + " ...");
         this.result(var1, this.pl.worlds().create(var2[1], var4, var5, var6, var3), "World &f" + var2[1] + " &fis ready. &8(/tp " + var2[1] + ")");
      }
   }

   private void delete(CommandSender var1, String[] var2) {
      if (var2.length < 2) {
         this.usage(var1, "/mv delete <world>");
      } else {
         String var3 = var1.getName() + ":" + var2[1].toLowerCase(Locale.ROOT);
         if (var2.length >= 3 && var2[2].equalsIgnoreCase("confirm") && this.pendingDelete.remove(var3)) {
            this.result(var1, this.pl.worlds().delete(var2[1]), "World &f" + var2[1] + " &fdeleted.");
         } else {
            this.pendingDelete.add(var3);
            this.pl.msg(var1, "&fWarning: This permanently deletes the world &f" + var2[1] + "&f! Confirm with &f/mv delete " + var2[1] + " confirm");
         }
      }
   }

   private void list(CommandSender var1) {
      this.pl.raw(var1, "&8--- &f&lWorlds &8---");

      for (String var3 : this.pl.worlds().configuredNames()) {
         World var4 = Bukkit.getWorld(var3);
         String var5 = (var4 != null ? "&f\u25cf " : "&8\u25cf ") + "&f" + var3;
         if (var4 != null && this.pl.worlds().alias(var4) != null) {
            var5 = var5 + " &8(" + this.pl.worlds().alias(var4) + "&8)";
         }

         var5 = var5 + " &f" + this.pl.worlds().env(var3).toLowerCase(Locale.ROOT);
         var5 = var5 + (var4 != null ? " &8| &fPlayers: &f" + var4.getPlayers().size() : " &8| &fnot loaded");
         this.pl.raw(var1, var5);
      }
   }

   private void info(CommandSender var1, String[] var2) {
      World var3;
      if (var2.length >= 2) {
         var3 = this.world(var1, var2[1]);
      } else {
         if (!(var1 instanceof Player var4)) {
            this.usage(var1, "/mv info <world>");
            return;
         }

         var3 = var4.getWorld();
      }

      if (var3 != null) {
         this.pl.raw(var1, "&8--- &f&l" + var3.getName() + " &8---");
         this.pl
            .raw(
               var1,
               "&fType: &f"
                  + var3.getEnvironment().name().toLowerCase(Locale.ROOT)
                  + " &8| &fPlayers: &f"
                  + var3.getPlayers().size()
                  + " &8| &fLoaded chunks: &f"
                  + var3.getLoadedChunks().length
            );
         this.pl.worlds().metaView(var3).forEach((var2x, var3x) -> this.pl.raw(var1, "&f" + var2x + ": &f" + var3x));
         this.pl
            .raw(
               var1,
               "&fSpawn: &f"
                  + (int)this.pl.worlds().spawn(var3).getX()
                  + " "
                  + (int)this.pl.worlds().spawn(var3).getY()
                  + " "
                  + (int)this.pl.worlds().spawn(var3).getZ()
            );
      }
   }

   private void spawn(CommandSender var1, String[] var2) {
      if (!(var1 instanceof Player var4)) {
         this.onlyPlayer(var1);
      } else {
         World var3 = var2.length >= 2 ? this.world(var1, var2[1]) : var4.getWorld();
         if (var3 != null) {
            var4.teleport(this.pl.worlds().spawn(var3));
         }
      }
   }

   private void meta(CommandSender var1, String[] var2) {
      if (var2.length < 2) {
         this.usage(var1, "/mv meta <world> [key] [value]");
      } else {
         World var3 = this.world(var1, var2[1]);
         if (var3 != null) {
            if (var2.length == 2) {
               this.pl.raw(var1, "&8--- &f&lMeta: " + var3.getName() + " &8---");
               this.pl.worlds().metaView(var3).forEach((var2x, var3x) -> this.pl.raw(var1, "&f" + var2x + ": &f" + var3x));
            } else if (var2.length < 4) {
               this.usage(var1, "/mv meta " + var3.getName() + " " + var2[2] + " <value|->");
            } else {
               String var4 = String.join(" ", Arrays.copyOfRange(var2, 3, var2.length));
               this.result(var1, this.pl.worlds().setMeta(var3, var2[2], var4), var2[2] + " of &f" + var3.getName() + " &fset.");
            }
         }
      }
   }

   private void tp(CommandSender var1, String[] var2, boolean var6) {
      if (var2.length < 2) {
         this.usage(var1, var6 ? "/mv admin tp <world> [player]" : "/mv tp <world> [player]");
      } else {
         World var4 = this.world(var1, var2[1]);
         if (var4 != null && !var6 && this.pl.isDimension(var4)) {
            this.pl.msg(var1, "&fNether/End: use &f/mv admin tp " + var4.getName());
         } else if (var4 != null) {
            Player var3;
            if (var2.length >= 3) {
               var3 = Bukkit.getPlayerExact(var2[2]);
               if (var3 == null) {
                  this.pl.msg(var1, "&fPlayer not found.");
                  return;
               }
            } else {
               if (!(var1 instanceof Player)) {
                  this.onlyPlayer(var1);
                  return;
               }

               Player var5;
               var3 = var5 = (Player)var1;
            }

            this.pl.sendToWorld(var3, var4);
         }
      }
   }

   private void op(CommandSender var1, String[] var2, boolean var3) {
      if (var2.length < 2) {
         this.usage(var1, "/mv " + (var3 ? "op" : "deop") + " <player> [world]");
      } else {
         World var4;
         if (var2.length >= 3) {
            var4 = this.world(var1, var2[2]);
         } else {
            if (!(var1 instanceof Player var5)) {
               this.usage(var1, "/mv " + (var3 ? "op" : "deop") + " <player> <world>");
               return;
            }

            var4 = var5.getWorld();
         }

         if (var4 != null) {
            OfflinePlayer var8 = Bukkit.getOfflinePlayer(var2[1]);
            if (!var8.hasPlayedBefore() && !var8.isOnline()) {
               this.pl.msg(var1, "&fPlayer '" + var2[1] + "' has never joined the server.");
            } else {
               String var6 = this.pl.store().key(var4.getName());
               this.pl.store().edit(var8.getUniqueId(), var2x -> var2x.set("states." + var6 + ".op", var3));
               Player var7 = var8.getPlayer();
               if (var7 != null && var6.equals(this.pl.store().currentKey(var7))) {
                  var7.setOp(var3);
                  var7.updateCommands();
               }

               this.pl.msg(var1, "&f" + var2[1] + " &fis now " + (var3 ? "&fop" : "&fnot op") + " &fin &f" + var4.getName() + "&f.");
            }
         }
      }
   }

   private void rename(CommandSender var1, String var2, String var3) {
      World var4 = this.world(var1, var2);
      if (var4 != null) {
         this.result(var1, this.pl.worlds().setMeta(var4, "alias", var3), var4.getName() + " is now called " + var3 + "&f.");
      }
   }

   private void lock(CommandSender var1, String var2, boolean var3) {
      Player var4;
      if (var1 instanceof Player && !this.pl.opEverywhere(var4 = (Player)var1)) {
         this.pl.msg(var1, "&fYou can only do this if you are op in every world.");
      } else {
         World var5 = this.world(var1, var2);
         if (var5 != null) {
            if (var3) {
               if (this.pl.worlds().lobby().getWorld().equals(var5)) {
                  this.pl.msg(var1, "&fThe lobby world cannot be locked.");
                  return;
               }

               this.pl.worlds().setLocked(var5, true);

               for (Player var7 : new ArrayList<Player>(var5.getPlayers())) {
                  if (!this.pl.opEverywhere(var7)) {
                     var7.teleport(this.pl.worlds().lobby());
                     this.pl.msg(var7, "&fThe world was locked.");
                  }
               }

               this.pl.msg(var1, "&f" + var5.getName() + " &fis now &flocked&f.");
            } else {
               this.pl.worlds().setLocked(var5, false);
               this.pl.msg(var1, "&f" + var5.getName() + " &fis now &funlocked&f.");
            }
         }
      }
   }

   private void dimension(CommandSender var1, String[] var2) {
      String var4 = var2[0].toLowerCase(Locale.ROOT);
      if (var2.length >= 2 && (var2[1].equalsIgnoreCase("enable") || var2[1].equalsIgnoreCase("disable"))) {
         World var3;
         if (var2.length >= 3) {
            var3 = this.world(var1, var2[2]);
         } else {
            if (!(var1 instanceof Player var5)) {
               this.usage(var1, "/mv " + var4 + " " + var2[1] + " <world>");
               return;
            }

            var3 = var5.getWorld();
         }

         if (var3 != null) {
            boolean var6 = var2[1].equalsIgnoreCase("enable");
            if (var6) {
               this.pl.msg(var1, "&fEnabling (world is created if needed) ...");
            }

            this.result(var1, this.pl.worlds().setDimension(var3, var4, var6), var4 + " in &f" + var3.getName() + " &f" + (var6 ? "enabled." : "disabled."));
         }
      } else {
         this.usage(var1, "/mv " + var4 + " enable|disable [world]");
      }
   }

   private void chat(CommandSender var1, String[] var2) {
      if (!(var1 instanceof Player var3)) {
         this.onlyPlayer(var1);
      } else if (var2.length >= 2 && (var2[1].equalsIgnoreCase("enable") || var2[1].equalsIgnoreCase("disable"))) {
         boolean var4 = var2[1].equalsIgnoreCase("enable");
         this.pl.store().data(var3.getUniqueId()).set("globalchat", var4);
         this.pl.store().save(var3.getUniqueId());
         this.pl.msg(var1, var4 ? "&fYou now see the chat of all worlds." : "&fYou now only see the chat of your world.");
      } else {
         this.usage(var1, "/mv chat enable|disable");
      }
   }

   private void portal(CommandSender var1, String[] var2) {
      if (var2.length < 2) {
         this.usage(var1, "/mv portal pos1|pos2|create <name> <target world>|<name> setspawn|<name> reset|delete <name>|list");
      } else {
         PortalManager var3 = this.pl.portals();
         String var4 = var2[1].toLowerCase(Locale.ROOT);
         if (var2.length >= 3 && var3.all().containsKey(var2[1]) && (var2[2].equalsIgnoreCase("setspawn") || var2[2].equalsIgnoreCase("reset"))) {
            // /mv portal <name> setspawn | reset
            var4 = var2[2].toLowerCase(Locale.ROOT);
            var2 = new String[]{var2[0], var4, var2[1]};
         }

         switch (var4) {
            case "pos1":
            case "pos2":
               if (!(var1 instanceof Player var7)) {
                  this.onlyPlayer(var1);
                  return;
               }

               var3.setPos(var7, var2[1].equalsIgnoreCase("pos1") ? 1 : 2);
               this.pl.msg(var1, "&f" + var2[1] + " set.");
               break;
            case "create":
               if (!(var1 instanceof Player var6)) {
                  this.onlyPlayer(var1);
                  return;
               }

               if (var2.length < 4) {
                  this.usage(var1, "/mv portal create <name> <target world>");
                  return;
               }

               this.result(var1, var3.create(var6, var2[2], var2[3]), "Portal &f" + var2[2] + " &fcreated.");
               break;
            case "setspawn":
               if (!(var1 instanceof Player var8)) {
                  this.onlyPlayer(var1);
                  return;
               }

               if (var2.length < 3) {
                  this.usage(var1, "/mv portal <name> setspawn");
                  return;
               }

               this.result(var1, var3.setOut(var2[2], var8.getLocation()), "Portal &f" + var2[2] + " &fnow leads to your position.");
               break;
            case "reset":
               if (var2.length < 3) {
                  this.usage(var1, "/mv portal <name> reset");
                  return;
               }

               this.result(var1, var3.setOut(var2[2], null), "Portal &f" + var2[2] + " &fleads to the spawn of its world again.");
               break;
            case "delete":
               if (var2.length < 3) {
                  this.usage(var1, "/mv portal delete <name>");
                  return;
               }

               if (var3.delete(var2[2])) {
                  this.pl.msg(var1, "&fPortal deleted.");
               } else {
                  this.pl.msg(var1, "&fPortal not found.");
               }
               break;
            case "list":
               var3.all().forEach((var2x, var3x) -> this.pl.raw(var1, "&f" + var2x + " &8- &f" + var3x.world() + " &8-> &f" + var3x.target() + (var3x.out() != null ? " &8(out: &f" + var3x.out().replace(';', ' ') + "&8)" : "")));
               break;
            default:
               this.usage(var1, "/mv portal pos1|pos2|create|delete|list");
         }
      }
   }

   public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
      ArrayList<String> var5 = new ArrayList<>();
      if (this.pl.isAdmin(var1) && var4.length >= 2) {
         String sub = var4[0].toLowerCase(Locale.ROOT);
         if (sub.equals("connect") || sub.equals("disconnect") || sub.equals("enter") || sub.equals("setspawn") || sub.equals("respawnpoint")) {
            String typed = var4[var4.length - 1].toLowerCase(Locale.ROOT);
            List<String> names = new ArrayList<>();
            if (sub.equals("respawnpoint") && var4.length == 3) {
               names.add("setspawn");
            } else if (var4.length <= 3) {
               for (World w : Bukkit.getWorlds()) {
                  names.add(w.getName());
               }
            }
            for (String n : names) {
               if (n.toLowerCase(Locale.ROOT).startsWith(typed)) {
                  var5.add(n);
               }
            }
            return var5;
         }
      }
      if (!this.pl.isAdmin(var1)) {
         if (var4.length == 1) {
            for (World var14 : Bukkit.getWorlds()) {
               if (var14.getEnvironment() == Environment.NORMAL && !this.pl.worlds().isLocked(var14) && (!(var1 instanceof Player var15) || this.pl.canSee(var15, var14))) {
                  var5.add(var14.getName());
               }
            }

            String var13 = var4[0].toLowerCase(Locale.ROOT);
            var5.removeIf(var1x -> !var1x.toLowerCase(Locale.ROOT).startsWith(var13));
         }

         return var5;
      } else {
         if (var4.length == 1) {
            var5.addAll(SUBS);
            var5.addAll(this.pl.worlds().completions());
         } else if (var4.length == 2 && this.pl.worlds().find(var4[0]) != null && !SUBS.contains(var4[0].toLowerCase(Locale.ROOT))) {
            var5.addAll(List.of("lock", "unlock", "rename", "alwaysspawn", "lastlogout"));
         } else {
            String var6;
            String var7 = var6 = var4[0].toLowerCase(Locale.ROOT);
            label213:
            switch (var7) {
               case "create":
               case "import":
                  if (var4.length == 3) {
                     var5.addAll(var6.equals("import") ? ENVS : List.of("normal", "void"));
                  }
                  break;
               case "nether":
               case "end":
                  if (var4.length == 2) {
                     var5.addAll(List.of("enable", "disable"));
                  } else if (var4.length == 3) {
                     var5.addAll(this.pl.worlds().completions());
                  }
                  break;
               case "chat":
                  if (var4.length == 2) {
                     var5.addAll(List.of("enable", "disable"));
                  }
                  break;
               case "lock":
               case "unlock":
               case "rename":
                  if (var4.length == 2) {
                     var5.addAll(this.pl.worlds().completions());
                  }
                  break;
               case "unload":
               case "delete":
               case "info":
               case "state":
               case "spawn":
                  if (var4.length == 2) {
                     var5.addAll(this.pl.worlds().completions());
                  } else if (var6.equals("delete") && var4.length == 3) {
                     var5.add("confirm");
                  }
                  break;
               case "load":
                  if (var4.length == 2) {
                     var5.addAll(this.pl.worlds().configuredNames());
                  }
                  break;
               case "tp":
                  if (var4.length == 2) {
                     var5.addAll(this.pl.worlds().completions());
                  } else if (var4.length == 3) {
                     Bukkit.getOnlinePlayers().forEach(var1x -> var5.add(var1x.getName()));
                  }
                  break;
               case "meta":
                  if (var4.length == 2) {
                     var5.addAll(this.pl.worlds().completions());
                  } else if (var4.length == 3) {
                     var5.addAll(WorldManager.META_KEYS);
                  } else if (var4.length == 4) {
                     String var9 = var4[2].toLowerCase(Locale.ROOT);
                     switch (var9) {
                        case "mode":
                           var5.addAll(List.of("spawn", "last"));
                           break label213;
                        case "gamemode":
                           var5.addAll(List.of("survival", "creative", "adventure", "spectator"));
                           break label213;
                        case "pvp":
                        case "autoload":
                           var5.addAll(List.of("true", "false"));
                           break label213;
                        case "difficulty":
                           var5.addAll(List.of("peaceful", "easy", "normal", "hard"));
                           break label213;
                        case "nether":
                        case "end":
                           var5.addAll(this.pl.worlds().completions());
                           var5.add("-");
                           break label213;
                        case "alias":
                           var5.add("-");
                     }
                  }
                  break;
               case "set":
                  if (var4.length == 2) {
                     var5.addAll(List.of("lobby", "spawn"));
                  }
                  break;
               case "op":
               case "deop":
                  if (var4.length == 2) {
                     Bukkit.getOnlinePlayers().forEach(var1x -> var5.add(var1x.getName()));
                  } else if (var4.length == 3) {
                     var5.addAll(this.pl.worlds().completions());
                  }
                  break;
               case "admin":
                  if (var4.length == 2) {
                     var5.add("tp");
                  } else if (var4.length == 3 && var4[1].equalsIgnoreCase("tp")) {
                     var5.addAll(this.pl.worlds().completions());
                  }
                  break;
               case "joinlobby":
                  if (var4.length == 2) {
                     var5.addAll(List.of("on", "off"));
                  }
                  break;
               case "portal":
                  if (var4.length == 2) {
                     var5.addAll(List.of("pos1", "pos2", "create", "delete", "list"));
                     var5.addAll(this.pl.portals().all().keySet());
                  } else if (var4.length == 3 && this.pl.portals().all().containsKey(var4[1])) {
                     var5.addAll(List.of("setspawn", "reset"));
                  } else if (var4.length == 3 && var4[1].equalsIgnoreCase("delete")) {
                     var5.addAll(this.pl.portals().all().keySet());
                  } else if (var4.length == 4 && var4[1].equalsIgnoreCase("create")) {
                     var5.addAll(this.pl.worlds().completions());
                  }
            }
         }

         String var11 = var4[var4.length - 1].toLowerCase(Locale.ROOT);
         var5.removeIf(var1x -> !var1x.toLowerCase(Locale.ROOT).startsWith(var11));
         return var5;
      }
   }
}
