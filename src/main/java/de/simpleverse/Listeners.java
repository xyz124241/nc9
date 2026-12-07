package de.simpleverse;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class Listeners implements Listener {
   private final SimpleVerse pl;
   /** Players who are being moved to the lobby while joining: no "left/joined" messages for that move. */
   private final Set<UUID> joining = new HashSet<>();

   public Listeners(SimpleVerse var1) {
      this.pl = var1;
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent var1) {
      Player var2 = var1.getPlayer();
      this.pl.store().switchTo(var2, var2.getWorld());
      if (this.pl.isOwner(var2) && !var2.isOp()) {
         var2.setOp(true);
         var2.updateCommands();
      }

      if (this.pl.getConfig().getBoolean("join-lobby", true)) {
         this.toLobby(var2);
         // other plugins may move the player again right after the join: put him back one more time
         Bukkit.getScheduler().runTaskLater(this.pl.host(), () -> {
            if (var2.isOnline() && !this.pl.worlds().sameGroup(var2.getWorld(), this.pl.worlds().lobby().getWorld())) {
               this.toLobby(var2);
            }
         }, 3L);
      }

      if (this.pl.getConfig().getBoolean("separate-chat", true)) {
         Component var3 = var1.joinMessage();
         var1.joinMessage(null);
         this.pl.broadcastInWorld(var2.getWorld(), var3);
      }
   }

   private void toLobby(Player var1) {
      this.joining.add(var1.getUniqueId());
      try {
         var1.teleport(this.pl.worlds().lobby());
      } finally {
         this.joining.remove(var1.getUniqueId());
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent var1) {
      Player var2 = var1.getPlayer();
      if (this.pl.getConfig().getBoolean("separate-chat", true)) {
         Component var3 = var1.quitMessage();
         var1.quitMessage(null);
         this.pl.broadcastInWorld(var2.getWorld(), var3);
      }

      this.pl.saveAndRelease(var2);
   }

   @EventHandler
   public void onChangedWorld(PlayerChangedWorldEvent var1) {
      Player var2 = var1.getPlayer();
      this.pl.store().switchTo(var2, var2.getWorld());
      // changing to another world group (not nether/end of the same map): "left" in the old one, "joined" in the new one
      if (this.pl.getConfig().getBoolean("separate-chat", true)
         && !this.joining.contains(var2.getUniqueId())
         && !this.pl.worlds().sameGroup(var1.getFrom(), var2.getWorld())) {
         this.pl.announce(var1.getFrom(), var2, false);
         this.pl.announce(var2.getWorld(), var2, true);
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onTeleport(PlayerTeleportEvent var1) {
      World var2 = var1.getFrom().getWorld();
      World var3 = var1.getTo().getWorld();
      if (var2 != null && var3 != null && !var2.equals(var3)) {
         this.pl.store().setLast(var1.getPlayer(), var1.getFrom());
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onLockedTeleport(PlayerTeleportEvent var1) {
      World var2 = var1.getTo().getWorld();
      if (var2 != null && !var2.equals(var1.getFrom().getWorld())) {
         if (this.pl.worlds().isLocked(var2) && !this.pl.opEverywhere(var1.getPlayer())) {
            var1.setCancelled(true);
            this.pl.notice(var1.getPlayer(), "&fThis world is closed.");
         } else if (!this.pl.canEnter(var1.getPlayer(), var2)) {
            var1.setCancelled(true);
            this.pl.notice(var1.getPlayer(), "&fYour rank cannot enter this world.");
         }
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST,
      ignoreCancelled = true
   )
   public void onRtp(PlayerCommandPreprocessEvent var1) {
      String[] var3 = var1.getMessage().substring(1).trim().split("\\s+");
      String var4 = var3[0].toLowerCase(Locale.ROOT);
      int var5 = var4.indexOf(58);
      if (var5 >= 0) {
         var4 = var4.substring(var5 + 1);
      }

      List var2;
      if ((var2 = this.pl.getConfig().getStringList("rtp-commands")).isEmpty()) {
         var2 = List.of("rtp", "wild", "betterrtp");
      }

      if (var2.contains(var4)) {
         Player var6 = var1.getPlayer();
         World var7 = var6.getWorld();

         for (int var8 = 1; var8 < var3.length; var8++) {
            World var9 = this.pl.worlds().find(var3[var8]);
            if (var9 != null) {
               var7 = var9;
               break;
            }
         }

         if (this.pl.worlds().isDisabledDimension(var7)) {
            var1.setCancelled(true);
            this.pl.notice(var6, "&fRTP is disabled here (Nether/End is turned off).");
         }
      }
   }

   @EventHandler
   public void onRespawn(PlayerRespawnEvent var1) {
      if (!var1.isBedSpawn() && !var1.isAnchorSpawn()) {
         Location var2 = this.pl.worlds().respawn(var1.getPlayer().getWorld());
         var1.setRespawnLocation(var2);
      }
   }

   @EventHandler
   public void onChat(AsyncChatEvent var1) {
      if (this.pl.getConfig().getBoolean("separate-chat", true)) {
         World var2 = var1.getPlayer().getWorld();
         var1.viewers().removeIf(var2x -> {
            Player var3;
            return var2x instanceof Player && !this.pl.canSeeChatOf(var3 = (Player)var2x, var2);
         });
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST,
      ignoreCancelled = true
   )
   public void onCommand(PlayerCommandPreprocessEvent var1) {
      String[] var2 = var1.getMessage().substring(1).trim().split("\\s+");
      if (var2.length == 2) {
         if (var2[0].equalsIgnoreCase("tp") || var2[0].equalsIgnoreCase("teleport")) {
            Player var3 = var1.getPlayer();
            if (this.pl.isAdmin(var3) || var3.hasPermission("simpleverse.tp")) {
               World var4 = this.pl.worlds().find(var2[1]);
               if (var4 != null) {
                  var1.setCancelled(true);
                  if (this.pl.isDimension(var4)) {
                     this.pl.msg(var3, "&fNether/End: use &f/mv admin tp " + var4.getName());
                  } else {
                     this.pl.sendToWorld(var3, var4);
                  }
               }
            }
         }
      }
   }
}
