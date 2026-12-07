package de.simpleverse;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class TpCommand implements CommandExecutor, TabCompleter {
   private final SimpleVerse pl;

   public TpCommand(SimpleVerse var1) {
      this.pl = var1;
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      boolean var6 = var2.getName().equalsIgnoreCase("tp");
      World var5;
      if (var4.length >= 1 && var4.length <= 2 && (var5 = this.pl.worlds().find(var4[0])) != null) {
         if (this.pl.isDimension(var5)) {
            this.pl.msg(var1, "&fNether/End can only be reached with &f/mv admin tp " + var5.getName());
            return true;
         }

         Player var9;
         if (var4.length == 2) {
            var9 = Bukkit.getPlayerExact(var4[1]);
            if (var9 == null) {
               this.pl.msg(var1, "&fPlayer not found.");
               return true;
            }

            if (!var9.equals(var1) && !this.pl.isAdmin(var1) && !var1.hasPermission("simpleverse.tp.others")) {
               this.pl.msg(var1, "&fYou may not teleport other players.");
               return true;
            }
         } else {
            if (!(var1 instanceof Player)) {
               this.pl.msg(var1, "&fUsage: /" + var3 + " <world> <player>");
               return true;
            }

            Player var8;
            var9 = var8 = (Player)var1;
         }

         this.pl.sendToWorld(var9, var5);
         
         return true;
      } else {
         if (var6) {
            String var7 = ("minecraft:tp " + String.join(" ", var4)).trim();
            Bukkit.dispatchCommand(var1, var7);
         } else {
            this.pl.msg(var1, "&fUsage: /" + var3 + " <world> [player]");
         }

         return true;
      }
   }

   public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
      LinkedHashSet var6 = new LinkedHashSet();
      String var7 = var4[var4.length - 1].toLowerCase(Locale.ROOT);
      if (var4.length == 1) {
         for (String var9 : this.pl.worlds().completions()) {
            World var14 = this.pl.worlds().find(var9);
            if (var14 != null && this.pl.isDimension(var14)) {
               continue;
            }

            if (var9.toLowerCase(Locale.ROOT).startsWith(var7)) {
               var6.add(var9);
            }
         }
      } else if (var4.length == 2 && this.pl.worlds().find(var4[0]) != null) {
         for (Player var13 : Bukkit.getOnlinePlayers()) {
            if (var13.getName().toLowerCase(Locale.ROOT).startsWith(var7)) {
               var6.add(var13.getName());
            }
         }
      }

      Command var5;
      if (var2.getName().equalsIgnoreCase("tp") && (var5 = this.pl.getServer().getCommandMap().getCommand("minecraft:tp")) != null) {
         try {
            List var12 = var5.tabComplete(var1, "tp", var4);
            var6.addAll(var12);
         } catch (Exception var10) {
         }
      }

      return new ArrayList<>(var6);
   }
}
