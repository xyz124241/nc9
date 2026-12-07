package de.neptun.koth;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public class WandListener implements Listener {
   private final KothPlugin plugin;

   public WandListener(KothPlugin var1) {
      this.plugin = var1;
   }

   @EventHandler
   public void onInteract(PlayerInteractEvent var1) {
      if (var1.getHand() == EquipmentSlot.HAND) {
         ItemStack var2 = var1.getItem();
         if (var2 != null && this.plugin.isWand(var2)) {
            Action var3 = var1.getAction();
            if (var3 == Action.LEFT_CLICK_BLOCK || var3 == Action.RIGHT_CLICK_BLOCK) {
               var1.setCancelled(true);
               Player var4 = var1.getPlayer();
               if (var4.hasPermission("koth.admin")) {
                  Block var5 = var1.getClickedBlock();
                  if (var5 != null) {
                     Location var6 = var5.getLocation();
                     boolean var7 = var3 == Action.LEFT_CLICK_BLOCK;
                     this.plugin.setPos(var4, var7, var6);
                     this.plugin
                        .msg(
                           var4,
                           var7 ? "pos1" : "pos2",
                           "%x%",
                           String.valueOf(var6.getBlockX()),
                           "%y%",
                           String.valueOf(var6.getBlockY()),
                           "%z%",
                           String.valueOf(var6.getBlockZ())
                        );
                  }
               }
            }
         }
      }
   }
}
