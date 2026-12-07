package de.neptun.worth;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

public final class Trading {
   private final NeptunWorth plugin;

   public Trading(NeptunWorth plugin) {
      this.plugin = plugin;
   }

   public static int[] range(int from, int toExclusive) {
      int[] r = new int[toExclusive - from];

      for (int i = 0; i < r.length; i++) {
         r[i] = from + i;
      }

      return r;
   }

   public static boolean isPlain(ItemStack item) {
      ItemMeta meta = item.getItemMeta();
      if (meta == null) {
         return true;
      } else {
         return meta.hasEnchants() || meta.hasDisplayName() || meta.hasLore()
            ? false
            : !(meta instanceof EnchantmentStorageMeta) || !((EnchantmentStorageMeta)meta).hasStoredEnchants();
      }
   }

   public boolean sell(Player p, Currency c, Inventory inv, int[] slots, Predicate<ItemStack> filter, int max) {
      if (!this.plugin.economy().isAvailable(c)) {
         p.sendMessage(this.plugin.msg("currency-unavailable", "currency", this.plugin.cname(c)));
         return false;
      } else {
         List<int[]> takes = new ArrayList<>();
         double total = 0.0;
         int count = 0;
         int remaining = max < 0 ? Integer.MAX_VALUE : max;

         for (int slot : slots) {
            if (remaining <= 0) {
               break;
            }

            ItemStack it = inv.getItem(slot);
            if (it != null && !it.getType().isAir() && filter.test(it)) {
               double unit = this.plugin.prices().unitPrice(it, c);
               if (!(unit <= 0.0)) {
                  int take = Math.min(it.getAmount(), remaining);
                  takes.add(new int[]{slot, take});
                  total += unit * take;
                  count += take;
                  remaining -= take;
               }
            }
         }

         if (takes.isEmpty()) {
            p.sendMessage(this.plugin.msg("nothing-sellable"));
            return false;
         } else {
            double pay = this.plugin.payout(c, total);
            if (pay <= 0.0) {
               p.sendMessage(this.plugin.msg("nothing-worth", "currency", this.plugin.cname(c)));
               return false;
            } else {
               List<ItemStack> removed = new ArrayList<>();

               for (int[] t : takes) {
                  ItemStack it = inv.getItem(t[0]);
                  ItemStack copy = it.clone();
                  copy.setAmount(t[1]);
                  removed.add(copy);
                  if (t[1] >= it.getAmount()) {
                     inv.setItem(t[0], null);
                  } else {
                     it.setAmount(it.getAmount() - t[1]);
                     inv.setItem(t[0], it);
                  }
               }

               if (!this.plugin.economy().deposit(p, c, pay)) {
                  this.giveItems(p, removed);
                  p.sendMessage(this.plugin.msg("error"));
                  return false;
               } else {
                  p.sendMessage(this.plugin.msg("sold", "count", String.valueOf(count), "amount", this.plugin.fmt(c, pay)));
                  return true;
               }
            }
         }
      }
   }

   public void sellMaterial(Player p, Currency c, Material m, int amount) {
      if (this.plugin.prices().base(m, c) <= 0.0) {
         p.sendMessage(this.plugin.msg("nothing-sellable"));
      } else {
         this.sell(p, c, p.getInventory(), range(0, 36), it -> it.getType() == m && isPlain(it), amount);
      }
   }

   public void buy(Player p, Currency c, Material m, int amount) {
      double unit = this.plugin.prices().buyUnit(m, c);
      if (unit <= 0.0) {
         p.sendMessage(this.plugin.msg("not-buyable"));
      } else if (!this.plugin.economy().isAvailable(c)) {
         p.sendMessage(this.plugin.msg("currency-unavailable", "currency", this.plugin.cname(c)));
      } else {
         double cost = c == Currency.MONEY ? Math.round(unit * amount * 100.0) / 100.0 : Math.max(1.0, Math.ceil(unit * amount - 1.0E-9));
         if (!this.plugin.economy().has(p, c, cost)) {
            p.sendMessage(this.plugin.msg("not-enough", "price", this.plugin.fmt(c, cost)));
         } else if (!this.plugin.economy().withdraw(p, c, cost)) {
            p.sendMessage(this.plugin.msg("error"));
         } else {
            List<ItemStack> items = new ArrayList<>();
            int left = amount;
            int max = Math.max(1, m.getMaxStackSize());

            while (left > 0) {
               int n = Math.min(max, left);
               items.add(new ItemStack(m, n));
               left -= n;
            }

            this.giveItems(p, items);
            p.sendMessage(this.plugin.msg("bought", "count", String.valueOf(amount), "item", m.name(), "price", this.plugin.fmt(c, cost)));
         }
      }
   }

   public void giveItems(Player p, Collection<ItemStack> items) {
      if (!items.isEmpty()) {
         Map<Integer, ItemStack> left = p.getInventory().addItem(items.toArray(new ItemStack[0]));
         if (!left.isEmpty()) {
            for (ItemStack i : left.values()) {
               p.getWorld().dropItemNaturally(p.getLocation(), i);
            }

            p.sendMessage(this.plugin.msg("inventory-full"));
         }
      }
   }
}
