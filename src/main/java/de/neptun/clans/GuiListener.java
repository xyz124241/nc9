package de.neptun.clans;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.view.AnvilView;

public final class GuiListener implements Listener {
   private final ClansPlugin plugin;

   public GuiListener(ClansPlugin plugin) {
      this.plugin = plugin;
   }

   private boolean inAnvil(Player p) {
      return this.plugin.gui().anvilSessions.containsKey(p.getUniqueId());
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      if (e.getWhoClicked() instanceof Player p) {
         if (this.inAnvil(p) && e.getView() instanceof AnvilView) {
            e.setCancelled(true);
            if (e.getRawSlot() == 2) {
               this.plugin.gui().confirmTag(p, e.getView());
            }
         } else {
            Inventory top = e.getView().getTopInventory();
            if (top.getHolder() instanceof Gui.ClanMenu menu) {
               e.setCancelled(true);
               if (e.getClickedInventory() == top) {
                  menu.click(p, e.getSlot(), e.getClick());
               }
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent e) {
      if (e.getWhoClicked() instanceof Player p) {
         if (this.inAnvil(p) && e.getView() instanceof AnvilView || e.getView().getTopInventory().getHolder() instanceof Gui.ClanMenu) {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler
   public void onPrepare(PrepareAnvilEvent e) {
      if (e.getView().getPlayer() instanceof Player p && this.inAnvil(p)) {
         AnvilView v = e.getView();
         e.setResult(this.plugin.gui().anvilResult(v.getRenameText()));
      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent e) {
      if (e.getPlayer() instanceof Player p) {
         if (e.getView() instanceof AnvilView) {
            e.getView().getTopInventory().clear();
            this.plugin.gui().anvilSessions.remove(p.getUniqueId());
         } else {
            if (e.getView().getTopInventory().getHolder() instanceof Gui.EnderHolder) {
               this.plugin.manager().save();
            }
         }
      }
   }
}
