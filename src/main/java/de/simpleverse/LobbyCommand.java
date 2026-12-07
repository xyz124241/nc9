package de.simpleverse;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class LobbyCommand implements CommandExecutor {
   private final SimpleVerse pl;

   public LobbyCommand(SimpleVerse var1) {
      this.pl = var1;
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      if (!(var1 instanceof Player var5)) {
         this.pl.msg(var1, "&fPlayers only.");
         return true;
      } else {
         if (var2.getName().equalsIgnoreCase("spawn")) {
            var5.teleport(this.pl.worlds().spawn(var5.getWorld()));
            
         } else if (var2.getName().equalsIgnoreCase("setlobby")) {
            if (!this.pl.isAdmin(var5)) {
               this.pl.msg(var5, "&fYou do not have permission.");
               return true;
            }

            this.pl.worlds().setLobby(var5.getLocation());
            this.pl.msg(var5, "&fLobby set.");
         } else {
            var5.teleport(this.pl.worlds().lobby());
            
         }

         return true;
      }
   }
}
