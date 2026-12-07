package de.neptun.worth;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

public final class ShopCmd {
   private ShopCmd() {
   }

   public static boolean handle(CommandSender var0, String[] var1, NeptunWorth var2) {
      if (var1.length == 0) {
         return false;
      } else {
         String var3 = var1[0].toLowerCase(Locale.ROOT);
         if (!var3.equals("worth") && !var3.equals("shop") && !var3.equals("shopadd") && !var3.equals("shopremove") && !var3.equals("shoplist")) {
            return false;
         } else if (!var0.hasPermission("neptunworth.admin")) {
            var0.sendMessage("\u00a7cYou do not have permission.");
            return true;
         } else if (var3.equals("worth")) {
            if (var1.length >= 2 && var1[1].equalsIgnoreCase("clear")) {
               clearWorth(var0, var1.length >= 3 ? var1[2].toLowerCase(Locale.ROOT) : "all", var2);
            } else {
               var0.sendMessage(
                  var2.color("&8[&bNeptun&8] &7Usage: &f/nw worth clear <money|neptuns|all> &7- sets every item value to 0 (backup: prices.yml.bak)")
               );
            }

            return true;
         } else {
            if (var3.equals("shop") && var1.length >= 2 && (var1[1].equalsIgnoreCase("on") || var1[1].equalsIgnoreCase("off"))) {
               boolean var4 = var1[1].equalsIgnoreCase("off");
               ShopMenu.setClosed(var2, var4);
               var0.sendMessage(var2.color("&8[&bNeptun&8] &7Shop is now " + (var4 ? "&cdisabled" : "&aenabled") + "&7."));
            } else {
               var0.sendMessage(var2.color("&8[&bNeptun&8] &7Everything else is in the &f/shop money &7menu (edit mode). Shop on/off: &f/nw shop on|off"));
            }

            return true;
         }
      }
   }

   private static void clearWorth(CommandSender var0, String var1, NeptunWorth var2) {
      boolean var3 = var1.equals("money") || var1.equals("all");
      boolean var4 = var1.equals("neptuns") || var1.equals("all");
      if (!var3 && !var4) {
         var0.sendMessage(var2.color("&cUse money, neptuns or all."));
      } else {
         try {
            File var5 = new File(var2.getDataFolder(), "prices.yml");
            if (!var5.exists()) {
               var0.sendMessage(var2.color("&cprices.yml not found."));
               return;
            }

            Files.copy(var5.toPath(), new File(var2.getDataFolder(), "prices.yml.bak").toPath(), StandardCopyOption.REPLACE_EXISTING);
            YamlConfiguration var6 = YamlConfiguration.loadConfiguration(var5);
            ConfigurationSection var7 = var6.getConfigurationSection("prices");
            int var8 = 0;
            if (var7 != null) {
               for (String var10 : var7.getKeys(false)) {
                  if (var3) {
                     var6.set("prices." + var10 + ".money", 0.0);
                  }

                  if (var4) {
                     var6.set("prices." + var10 + ".neptuns", 0.0);
                  }

                  var8++;
               }
            }

            Files.writeString(var5.toPath(), var6.saveToString(), StandardCharsets.UTF_8);
            var2.reloadAll();
            var0.sendMessage(var2.color("&8[&bNeptun&8] &7Cleared &f" + var8 + " &7items (" + var1 + "). Backup: &fprices.yml.bak"));
         } catch (RuntimeException | IOException var11) {
            var0.sendMessage(var2.color("&cCould not clear worth: " + var11.getMessage()));
         }
      }
   }
}
