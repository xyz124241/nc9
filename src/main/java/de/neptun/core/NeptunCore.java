package de.neptun.core;

import de.neptun.NeptunPlugin;
import de.neptun.access.NeptunAccess;
import de.neptun.book.NeptunBook;
import de.neptun.chat.NeptunChat;
import de.neptun.clans.ClansPlugin;
import de.neptun.pets.NeptunPets;
import de.neptun.pvp.NeptunPvp;
import de.neptun.koth.KothPlugin;
import de.neptun.crates.NeptunCrates;
import de.neptun.guard.NeptunGuard;
import de.neptun.tab.NeptunTab;
import de.neptun.worlds.WorldsPlugin;
import de.simpleverse.SimpleVerse;
import de.neptun.ah.NeptunAH;
import de.neptun.chatitem.NeptunChatItem;
import de.neptun.messages.NeptunMessages;
import de.neptun.minisk.MiniSk;
import de.neptun.social.NeptunSocial;
import de.neptun.trade.NeptunTrade;
import de.neptun.unknownkiller.NeptunUnknownKiller;
import de.neptun.whitelist.NeptunWhitelist;
import de.neptun.worth.NeptunWorth;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Function;
import java.util.stream.Stream;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

public final class NeptunCore extends JavaPlugin implements TabCompleter {
   private static final String PREFIX = "&8[&f&lNeptun&8] &f";
   private static final Map<String, Function<NeptunCore, Module>> FACTORIES = new LinkedHashMap<>();
   private static final Map<String, String> REQUIRES = Map.of("whitelist", "LuckPerms");
   private final Map<String, Module> modules = new LinkedHashMap<>();
   private final List<String> failed = new ArrayList<>();
   private WorldFeatures features;

   public NeptunCore() {
   }

   public void onEnable() {
      this.saveDefaultConfig();
      this.getConfig().addDefaults(Map.of("migrate-old-data", true));
      this.features = new WorldFeatures(this);
      this.getServer().getPluginManager().registerEvents(this.features, this);
      PluginCommand worldCmd = this.getCommand("nworld");
      if (worldCmd != null) {
         worldCmd.setExecutor(this.features);
         worldCmd.setTabCompleter(this.features);
      }
      PluginCommand admin = this.getCommand("neptun");
      if (admin != null) {
         admin.setExecutor(this);
         admin.setTabCompleter(this);
      }

      for (Entry<String, Function<NeptunCore, Module>> e : FACTORIES.entrySet()) {
         String id = e.getKey();
         if (!this.getConfig().getBoolean("modules." + id, true)) {
            this.getLogger().info("Modul '" + id + "' ist in der config.yml deaktiviert.");
         } else {
            String required = REQUIRES.get(id);
            if (required != null && this.getServer().getPluginManager().getPlugin(required) == null) {
               this.getLogger().warning("Modul '" + id + "' braucht das Plugin " + required + " und wird uebersprungen.");
            } else {
               Module m = null;

               try {
                  m = e.getValue().apply(this);
                  if (this.getConfig().getBoolean("migrate-old-data", true)) {
                     this.migrateLegacy(m);
                  }

                  for (String name : m.commands()) {
                     PluginCommand pc = this.getCommand(name);
                     if (pc == null) {
                        this.getLogger().warning("[" + id + "] Befehl /" + name + " fehlt in der plugin.yml");
                     } else {
                        if (pc.getExecutor() != this) {
                           this.getLogger().info("[" + id + "] /" + name + " ist schon von einem anderen Modul belegt und wird uebersprungen.");
                           continue;
                        }
                        pc.setExecutor(m);
                        if (m instanceof TabCompleter tc) {
                           pc.setTabCompleter(tc);
                        }
                     }
                  }

                  m.onEnable();
                  this.modules.put(id, m);
               } catch (Throwable var13) {
                  this.failed.add(id);
                  this.getLogger().severe("Modul '" + id + "' konnte nicht gestartet werden: " + var13);
                  var13.printStackTrace();
                  if (m != null) {
                     for (String namex : m.commands()) {
                        PluginCommand pc = this.getCommand(namex);
                        if (pc != null) {
                           pc.setExecutor((s, c, l, a) -> {
                              s.sendMessage(color("&8[&f&lNeptun&8] &f&cDieses Modul ist wegen eines Fehlers nicht verf\u00fcgbar."));
                              return true;
                           });
                           pc.setTabCompleter(null);
                        }
                     }
                  }
               }
            }
         }
      }

      this.getLogger()
         .info(
            "NeptunCore aktiv. Module: "
               + String.join(", ", this.modules.keySet())
               + (this.failed.isEmpty() ? "" : " | FEHLGESCHLAGEN: " + String.join(", ", this.failed))
         );
   }

   public void onDisable() {
      List<Module> reversed = new ArrayList<>(this.modules.values());
      Collections.reverse(reversed);

      for (Module m : reversed) {
         try {
            m.onDisable();
         } catch (Throwable var5) {
            this.getLogger().warning("Fehler beim Beenden von '" + m.id() + "': " + var5);
         }
      }

      this.modules.clear();
   }

   public WorldFeatures features() {
      return this.features;
   }

   public java.util.Collection<Module> modules() {
      return java.util.Collections.unmodifiableCollection(this.modules.values());
   }

   public Module module(String id) {
      return this.modules.get(id);
   }

   private static String color(String s) {
      return ChatColor.translateAlternateColorCodes('&', s);
   }

   public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
      if (!cmd.getName().equalsIgnoreCase("neptun")) {
         sender.sendMessage(color("&8[&f&lNeptun&8] &f&cDieses Modul ist ausgeschaltet. (plugins/NeptunCore/config.yml)"));
         return true;
      }
      if (!sender.hasPermission("neptun.admin")) {
         sender.sendMessage(color("&8[&f&lNeptun&8] &f&cKeine Berechtigung."));
         return true;
      } else if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
         this.reloadConfig();
         this.features.load();

         for (Module m : this.modules.values()) {
            try {
               m.onReload();
            } catch (Throwable var8) {
               sender.sendMessage(color("&8[&f&lNeptun&8] &f&cReload von &f" + m.id() + " &cfehlgeschlagen: " + var8.getMessage()));
            }
         }

         sender.sendMessage(color("&8[&f&lNeptun&8] &f&aKonfiguration aller Module neu geladen. &7(Module an-/abschalten braucht einen Neustart.)"));
         return true;
      } else {
         sender.sendMessage(color("&8[&f&lNeptun&8] &f&fNeptunCore &8v" + this.getPluginMeta().getVersion()));

         for (String id : FACTORIES.keySet()) {
            String state = this.modules.containsKey(id) ? "&aan" : (this.failed.contains(id) ? "&cFehler" : "&7aus");
            sender.sendMessage(color("&8 - &f" + id + "&8: " + state));
         }

         sender.sendMessage(color("&f/neptun reload"));
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
      return args.length == 1 && "reload".startsWith(args[0].toLowerCase(Locale.ROOT)) ? List.of("reload") : List.of();
   }

   private void migrateLegacy(Module m) {
      String legacy = m.legacyFolder();
      if (legacy != null) {
         File target = new File(this.getDataFolder(), m.id());
         File source = new File(this.getDataFolder().getParentFile(), legacy);
         if (!target.exists() && source.isDirectory()) {
            try (Stream<Path> walk = Files.walk(source.toPath())) {
               for (Path p : walk.toList()) {
                  Path dest = target.toPath().resolve(source.toPath().relativize(p).toString());
                  if (Files.isDirectory(p)) {
                     Files.createDirectories(dest);
                  } else {
                     Files.createDirectories(dest.getParent());
                     Files.copy(p, dest);
                  }
               }

               this.getLogger().info("[" + m.id() + "] Daten aus plugins/" + legacy + " \u00fcbernommen.");
            } catch (IOException var11) {
               this.getLogger().warning("[" + m.id() + "] Daten\u00fcbernahme aus plugins/" + legacy + " fehlgeschlagen: " + var11.getMessage());
            }
         }
      }
   }

   static {
      FACTORIES.put("neptun", NeptunPlugin::new);
      FACTORIES.put("worth", NeptunWorth::new);
      FACTORIES.put("ah", NeptunAH::new);
      FACTORIES.put("trade", NeptunTrade::new);
      FACTORIES.put("social", NeptunSocial::new);
      FACTORIES.put("unknownkiller", NeptunUnknownKiller::new);
      FACTORIES.put("minisk", MiniSk::new);
      FACTORIES.put("chatitem", NeptunChatItem::new);
      FACTORIES.put("messages", NeptunMessages::new);
      FACTORIES.put("whitelist", NeptunWhitelist::new);
      FACTORIES.put("access", NeptunAccess::new);
      FACTORIES.put("book", NeptunBook::new);
      FACTORIES.put("chat", NeptunChat::new);
      FACTORIES.put("crates", NeptunCrates::new);
      FACTORIES.put("guard", NeptunGuard::new);
      FACTORIES.put("tab", NeptunTab::new);
      FACTORIES.put("simpleverse", SimpleVerse::new);
      FACTORIES.put("worlds", WorldsPlugin::new);
      FACTORIES.put("clans", ClansPlugin::new);
      FACTORIES.put("pets", NeptunPets::new);
      FACTORIES.put("pvp", NeptunPvp::new);
      FACTORIES.put("koth", KothPlugin::new);
      FACTORIES.put("staff", de.neptun.staff.NeptunStaff::new);
   }
}
