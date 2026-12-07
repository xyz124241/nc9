package de.neptun.koth;

import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;

public class MenuListener implements Listener {
   public static final Pattern NAME = Pattern.compile("[A-Za-z0-9-]{1,24}");
   private final KothPlugin plugin;

   public MenuListener(KothPlugin var1) {
      this.plugin = var1;
   }

   @EventHandler
   public void onClick(InventoryClickEvent var1) {
      Inventory var2 = var1.getView().getTopInventory();
      if (var2.getHolder() instanceof KothHolder) {
         var1.setCancelled(true);
         Player var3 = (Player)var1.getWhoClicked();
         if (!var3.hasPermission("koth.admin")) {
            var3.closeInventory();
         } else if (var1.getClickedInventory() == var2) {
            KothHolder var4 = (KothHolder)var2.getHolder();
            if (var4.type == KothHolder.Type.MAIN) {
               KothMenu.handleMain(this.plugin, var1);
            } else {
               KothMenu.handleSettings(this.plugin, var1);
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent var1) {
      if (var1.getView().getTopInventory().getHolder() instanceof KothHolder) {
         var1.setCancelled(true);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent var1) {
      this.plugin.prompts.remove(var1.getPlayer().getUniqueId());
   }

   @EventHandler
   public void onChat(AsyncPlayerChatEvent var1) {
      Player var2 = var1.getPlayer();
      String[] var3 = this.plugin.prompts.get(var2.getUniqueId());
      if (var3 != null) {
         var1.setCancelled(true);
         String var4 = var1.getMessage().trim();
         Bukkit.getScheduler().runTask(this.plugin.host(), () -> this.handlePrompt(var2, var3, var4));
      }
   }

   private void handlePrompt(Player var1, String[] var2, String var3) {
      this.plugin.prompts.remove(var1.getUniqueId());
      KothManager var4 = this.plugin.koths();
      if (var3.equalsIgnoreCase("cancel")) {
         this.plugin.msg(var1, "cancelled");
         KothMenu.openMain(this.plugin, var1);
      } else if (var2[0].equals("create")) {
         if (!NAME.matcher(var3).matches()) {
            this.plugin.msg(var1, "invalid-name");
            KothMenu.openMain(this.plugin, var1);
         } else if (var4.get(var3) != null) {
            this.plugin.msg(var1, "exists");
            KothMenu.openMain(this.plugin, var1);
         } else {
            Koth var12 = var4.create(var3);
            this.plugin.applySelection(var1, var12);
            this.plugin.msg(var1, "created", "%koth%", var12.name);
            KothMenu.openSettings(this.plugin, var1, var12);
         }
      } else {
         Koth var5 = var4.get(var2[1]);
         if (var5 == null) {
            KothMenu.openMain(this.plugin, var1);
         } else {
            String var6 = var2[0];
            switch (var6) {
               case "display":
                  var5.display = var3;
                  break;
               case "abcap":
                  var5.abCapturing = var3.equalsIgnoreCase("default") ? "" : var3;
                  break;
               case "abcont":
                  var5.abContested = var3.equalsIgnoreCase("default") ? "" : var3;
                  break;
               case "bbtitle":
                  var5.bbTitle = var3.equalsIgnoreCase("default") ? "" : var3;
                  break;
               case "reward":
                  var5.rewards.add(var3.startsWith("/") ? var3.substring(1) : var3);
                  break;
               case "key":
                  String[] var8 = var3.split("\\s+");
                  int var9 = 1;
                  if (var8.length > 1) {
                     try {
                        var9 = Math.max(1, Integer.parseInt(var8[1]));
                     } catch (NumberFormatException var11) {
                        var9 = 1;
                     }
                  }

                  var5.rewards.add(this.plugin.keyRewardCommand(var8[0], var9));
            }

            var4.save();
            KothMenu.openSettings(this.plugin, var1, var5);
         }
      }
   }
}
