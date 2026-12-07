package de.simpleverse;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class SvtpCommand implements CommandExecutor, TabCompleter {
   private final SimpleVerse pl;

   public SvtpCommand(SimpleVerse var1) {
      this.pl = var1;
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      if (!(var1 instanceof Player var5)) {
         this.pl.msg(var1, "Players only.");
         return true;
      } else if (var4.length < 1) {
         this.pl.msg(var5, "Usage: /sv <world>");
         return true;
      } else {
         World var6 = this.pl.worlds().find(var4[0]);
         if (var6 == null || var6.getEnvironment() != Environment.NORMAL) {
            this.pl.msg(var5, "World not found.");
            return true;
         } else if (!this.pl.canEnter(var5, var6)) {
            this.pl.msg(var5, "Your rank cannot enter this world.");
            return true;
         } else if (this.pl.worlds().isLocked(var6) && !this.pl.opEverywhere(var5)) {
            this.pl.msg(var5, "This world is closed.");
            return true;
         } else {
            var5.teleport(this.pl.destination(var5, var6));
            
            return true;
         }
      }
   }

   public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
      ArrayList var5 = new ArrayList();
      if (var4.length == 1 && var1 instanceof Player var6) {
         boolean var7 = this.pl.opEverywhere(var6);
         String var8 = var4[0].toLowerCase(Locale.ROOT);

         for (World var10 : Bukkit.getWorlds()) {
            if (var10.getEnvironment() == Environment.NORMAL && (!this.pl.worlds().isLocked(var10) || var7) && this.pl.canSee(var6, var10)) {
               String var11 = this.pl.worlds().shortAlias(var10);

               for (String var13 : var11 == null ? List.of(var10.getName()) : List.of(var10.getName(), var11)) {
                  if (var13.toLowerCase(Locale.ROOT).startsWith(var8)) {
                     var5.add(var13);
                  }
               }
            }
         }

         return var5;
      } else {
         return var5;
      }
   }
}
