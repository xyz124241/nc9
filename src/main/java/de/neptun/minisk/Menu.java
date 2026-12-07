package de.neptun.minisk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class Menu {
   public String name;
   public String title = "Menu";
   public int rows = 3;
   public String fill;
   public final Map<Integer, Menu.Item> items = new HashMap<>();

   public Menu() {
   }

   public static class Holder implements InventoryHolder {
      public final Menu menu;

      public Holder(Menu menu) {
         this.menu = menu;
      }

      public Inventory getInventory() {
         return null;
      }
   }

   public static class Item {
      public String material = "STONE";
      public String name;
      public final List<String> lore = new ArrayList<>();
      public int amount = 1;
      public final List<Node> actions = new ArrayList<>();

      public Item() {
      }
   }
}
