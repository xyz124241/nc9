package de.neptun.koth;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class KothHolder implements InventoryHolder {
   public final KothHolder.Type type;
   public final String koth;
   private Inventory inv;

   public KothHolder(KothHolder.Type var1, String var2) {
      this.type = var1;
      this.koth = var2;
   }

   public void setInventory(Inventory var1) {
      this.inv = var1;
   }

   public Inventory getInventory() {
      return this.inv;
   }

   public static enum Type {
      MAIN,
      SETTINGS;
   }
}
