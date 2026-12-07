package de.neptun.worth;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class SellGui implements Listener {
   private static final int ITEM_SLOTS = 45;
   private static final int CONFIRM = 49;
   private static final int CANCEL = 53;
   private static final int[] SLOTS = Trading.range(0, 45);
   private final NeptunWorth plugin;

   public SellGui(NeptunWorth plugin) {
      this.plugin = plugin;
   }

   private ItemStack named(Material m, String name, String... lore) {
      ItemStack it = new ItemStack(m);
      ItemMeta meta = it.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(this.plugin.color(name));
         List<String> l = new ArrayList<>();

         for (String s : lore) {
            l.add(this.plugin.color(s));
         }

         meta.setLore(l);
         it.setItemMeta(meta);
      }

      return it;
   }

   public void open(Player p, Currency c) {
      if (!this.plugin.economy().isAvailable(c)) {
         p.sendMessage(this.plugin.msg("currency-unavailable", "currency", this.plugin.cname(c)));
      } else {
         SellGui.Holder h = new SellGui.Holder(c);
         h.inv = Bukkit.createInventory(h, 54, this.plugin.color("&8Verkaufen &7- &6" + this.plugin.cname(c)));
         ItemStack filler = this.named(Material.GRAY_STAINED_GLASS_PANE, " ");

         for (int s = 45; s < 54; s++) {
            h.inv.setItem(s, filler);
         }

         h.inv
            .setItem(
               45,
               this.named(
                  Material.BOOK,
                  "&bSo geht's",
                  "&7Lege Items in die obere Fl\u00e4che.",
                  "&7Klicke dann auf den gr\u00fcnen Button.",
                  "&7Alles Nicht-Verk\u00e4ufliche bekommst du zur\u00fcck.",
                  "&7Enchants, Tr\u00e4nke & Haltbarkeit z\u00e4hlen mit."
               )
            );
         h.inv.setItem(53, this.named(Material.RED_STAINED_GLASS_PANE, "&cAbbrechen", "&7Schlie\u00dft das Men\u00fc, du bekommst alles zur\u00fcck."));
         this.updateTotal(h);
         p.openInventory(h.inv);
      }
   }

   private void updateTotal(SellGui.Holder h) {
      double total = 0.0;
      int count = 0;

      for (int s : SLOTS) {
         ItemStack it = h.inv.getItem(s);
         if (it != null && !it.getType().isAir()) {
            double unit = this.plugin.prices().unitPrice(it, h.currency);
            if (unit > 0.0) {
               total += unit * it.getAmount();
               count += it.getAmount();
            }
         }
      }

      double pay = this.plugin.payout(h.currency, total);
      h.inv
         .setItem(
            49,
            this.named(
               Material.LIME_STAINED_GLASS_PANE,
               "&aVerkaufen",
               "&7Verk\u00e4ufliche Items: &f" + count,
               "&7Erl\u00f6s: &f" + this.plugin.fmt(h.currency, pay),
               "",
               "&eKlick zum Verkaufen"
            )
         );
   }

   private void scheduleUpdate(SellGui.Holder h) {
      Bukkit.getScheduler().runTask(this.plugin.host(), () -> this.updateTotal(h));
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      Inventory top = e.getView().getTopInventory();
      if (top.getHolder() instanceof SellGui.Holder) {
         SellGui.Holder h = (SellGui.Holder)top.getHolder();
         if (e.getWhoClicked() instanceof Player) {
            Player p = (Player)e.getWhoClicked();
            if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
               e.setCancelled(true);
            } else {
               int raw = e.getRawSlot();
               if (raw >= 45 && raw < top.getSize()) {
                  e.setCancelled(true);
                  if (raw == 49) {
                     if (this.plugin.trading().sell(p, h.currency, h.inv, SLOTS, it -> true, -1)) {
                        this.updateTotal(h);
                        Bukkit.getScheduler().runTask(this.plugin.host(), () -> p.closeInventory());
                     }
                  } else if (raw == 53) {
                     Bukkit.getScheduler().runTask(this.plugin.host(), () -> p.closeInventory());
                  }
               } else {
                  this.scheduleUpdate(h);
               }
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent e) {
      Inventory top = e.getView().getTopInventory();
      if (top.getHolder() instanceof SellGui.Holder) {
         for (int raw : e.getRawSlots()) {
            if (raw >= 45 && raw < top.getSize()) {
               e.setCancelled(true);
               return;
            }
         }

         this.scheduleUpdate((SellGui.Holder)top.getHolder());
      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent e) {
      Inventory inv = e.getInventory();
      if (inv.getHolder() instanceof SellGui.Holder && e.getPlayer() instanceof Player) {
         Player p = (Player)e.getPlayer();
         List<ItemStack> back = new ArrayList<>();

         for (int s : SLOTS) {
            ItemStack it = inv.getItem(s);
            if (it != null && !it.getType().isAir()) {
               back.add(it);
               inv.setItem(s, null);
            }
         }

         this.plugin.trading().giveItems(p, back);
      }
   }

   public static final class Holder implements InventoryHolder {
      final Currency currency;
      Inventory inv;

      Holder(Currency currency) {
         this.currency = currency;
      }

      public Inventory getInventory() {
         return this.inv;
      }
   }
}
