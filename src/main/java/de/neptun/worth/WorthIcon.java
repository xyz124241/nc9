package de.neptun.worth;

import java.util.ArrayList;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class WorthIcon {
   private WorthIcon() {
   }

   public static ItemStack build(NeptunWorth var0, Material var1, BrowserGui.Holder var2) {
      Currency var3 = var2.currency;
      ItemStack var4 = new ItemStack(var1);
      ItemMeta var5 = var4.getItemMeta();
      if (var5 == null) {
         return var4;
      } else {
         ArrayList var6 = new ArrayList();
         var6.add("");
         double var7 = var0.prices().base(var1, var3);
         if (var7 <= 0.0) {
            var6.add(var0.color("&cNot purchasable"));
         } else {
            var6.add(var0.color("&7" + var0.cname(var3) + ": &f" + var0.num(var7)));
            if (var1.getMaxStackSize() > 1) {
               var6.add(var0.color("&7Stack (" + var1.getMaxStackSize() + "): &f" + var0.num(var7 * var1.getMaxStackSize()) + " " + var0.cname(var3)));
            }

            if (ShopMenu.worthEditing(var2)) {
               var6.add("");
               var6.add(var0.color("&dEdit mode"));
               var6.add(var0.color("&eLeft click: &fchange value"));
               var6.add(var0.color("&cShift+Right click: &fremove from worth"));
            } else if (var0.getConfig().getBoolean("worth.click-to-sell", true)) {
               var6.add("");
               var6.add(var0.color("&eLeft click: &fsell 1"));
               var6.add(var0.color("&eRight click: &fsell 8"));
               var6.add(var0.color("&eShift+Left: &fsell 64"));
               var6.add(var0.color("&eShift+Right: &fsell all"));
            }
         }

         var5.setLore(var6);
         var5.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES});
         var4.setItemMeta(var5);
         return var4;
      }
   }
}
