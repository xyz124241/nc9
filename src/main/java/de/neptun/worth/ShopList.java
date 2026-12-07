package de.neptun.worth;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

public final class ShopList {
   private static volatile LinkedHashMap<String, ShopList.Section> sections = new LinkedHashMap<>();
   private static volatile Map<String, ShopList.Entry> flat = new HashMap<>();
   private static volatile File folder;
   private static final String HEADER = String.join(
      "\n",
      "# NeptunWorth - Shop",
      "# Managed in-game via /shop (edit mode). Editing by hand works too, then /nw reload.",
      "# Price 0 = not purchasable in that currency.",
      ""
   );

   private ShopList() {
   }

   public static synchronized void load(File var0) {
      folder = var0;
      LinkedHashMap var1 = new LinkedHashMap();

      try {
         File var2 = new File(var0, "shop.yml");
         if (!var2.exists()) {
            var0.mkdirs();
            Files.writeString(var2.toPath(), HEADER + "sections: {}\n", StandardCharsets.UTF_8);
         }

         YamlConfiguration var3 = YamlConfiguration.loadConfiguration(var2);
         ConfigurationSection var4 = var3.getConfigurationSection("sections");
         if (var4 != null) {
            for (String var6 : var4.getKeys(false)) {
               ShopList.Section var7 = new ShopList.Section();
               var7.id = var6;
               var7.name = var3.getString("sections." + var6 + ".name", var6);
               var7.icon = var3.getString("sections." + var6 + ".icon", "CHEST");
               ConfigurationSection var8 = var3.getConfigurationSection("sections." + var6 + ".items");
               if (var8 != null) {
                  for (String var10 : var8.getKeys(false)) {
                     String var11 = "sections." + var6 + ".items." + var10;
                     ShopList.Entry var12 = new ShopList.Entry();
                     var12.material = var3.getString(var11 + ".material", var10).toUpperCase(Locale.ROOT);
                     String var13 = var3.getString(var11 + ".data", "");
                     var12.data = var13 != null && !var13.isEmpty() ? var13 : null;
                     var12.money = var3.getDouble(var11 + ".money", 0.0);
                     var12.neptuns = var3.getDouble(var11 + ".neptuns", 0.0);
                     var7.items.put(var10, var12);
                  }
               }

               var1.put(var6, var7);
            }
         }

         ConfigurationSection var15 = var3.getConfigurationSection("items");
         if (var15 != null && !var15.getKeys(false).isEmpty() && var1.isEmpty()) {
            ShopList.Section var16 = new ShopList.Section();
            var16.id = "standard";
            var16.name = "&eDefault";

            for (String var18 : var15.getKeys(false)) {
               ShopList.Entry var19 = new ShopList.Entry();
               var19.material = var18.toUpperCase(Locale.ROOT);
               var19.money = Math.max(0.0, var3.getDouble("items." + var18 + ".money", 0.0));
               var19.neptuns = Math.max(0.0, var3.getDouble("items." + var18 + ".neptuns", 0.0));
               var16.items.put(var19.material, var19);
            }

            var1.put(var16.id, var16);
         }
      } catch (RuntimeException | IOException var14) {
         System.err.println("[NeptunWorth] shop.yml konnte nicht gelesen werden: " + var14.getMessage());
      }

      sections = var1;
      rebuild();
   }

   public static synchronized void save() {
      if (folder != null) {
         try {
            YamlConfiguration var0 = new YamlConfiguration();
            if (sections.isEmpty()) {
               var0.set("sections", new LinkedHashMap());
            }

            for (ShopList.Section var2 : sections.values()) {
               String var3 = "sections." + var2.id;
               var0.set(var3 + ".name", var2.name);
               var0.set(var3 + ".icon", var2.icon);
               if (var2.items.isEmpty()) {
                  var0.set(var3 + ".items", new LinkedHashMap());
               }

               for (Map.Entry var5 : var2.items.entrySet()) {
                  String var6 = var3 + ".items." + (String)var5.getKey();
                  var0.set(var6 + ".material", ((ShopList.Entry)var5.getValue()).material);
                  if (((ShopList.Entry)var5.getValue()).data != null) {
                     var0.set(var6 + ".data", ((ShopList.Entry)var5.getValue()).data);
                  }

                  var0.set(var6 + ".money", ((ShopList.Entry)var5.getValue()).money);
                  var0.set(var6 + ".neptuns", ((ShopList.Entry)var5.getValue()).neptuns);
               }
            }

            folder.mkdirs();
            Files.writeString(new File(folder, "shop.yml").toPath(), HEADER + var0.saveToString(), StandardCharsets.UTF_8);
         } catch (RuntimeException | IOException var7) {
            System.err.println("[NeptunWorth] shop.yml konnte nicht gespeichert werden: " + var7.getMessage());
         }

         rebuild();
      }
   }

   private static void rebuild() {
      HashMap var0 = new HashMap();

      for (ShopList.Section var2 : sections.values()) {
         for (ShopList.Entry var4 : var2.items.values()) {
            if (var4.data == null) {
               var0.putIfAbsent(var4.material, var4);
            }
         }
      }

      flat = var0;
   }

   public static Map<String, ShopList.Section> sections() {
      return sections;
   }

   public static boolean listed(String var0) {
      return flat.containsKey(var0);
   }

   public static double price(String var0, int var1) {
      ShopList.Entry var2 = flat.get(var0);
      return var2 != null && var1 >= 0 && var1 <= 1 ? var2.price(var1) : 0.0;
   }

   public static synchronized ShopList.Section create(String var0, String var1) {
      String var2 = var0.replaceAll("(?i)[&\u00a7][0-9a-fk-or]", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
      var2 = var2.replaceAll("^_+|_+$", "");
      if (var2.isEmpty()) {
         var2 = "sektion";
      }

      String var3 = var2;
      int var4 = 2;

      while (sections.containsKey(var3)) {
         var3 = var2 + "_" + var4++;
      }

      ShopList.Section var5 = new ShopList.Section();
      var5.id = var3;
      var5.name = var0;
      var5.icon = var1;
      sections.put(var3, var5);
      save();
      return var5;
   }

   public static synchronized void delete(String var0) {
      sections.remove(var0);
      save();
   }

   public static ShopList.Entry find(String var0) {
      for (ShopList.Section var2 : sections.values()) {
         ShopList.Entry var3 = var2.items.get(var0);
         if (var3 != null) {
            return var3;
         }
      }

      return null;
   }

   public static final class Entry {
      public String material;
      public String data;
      public double money;
      public double neptuns;

      public Entry() {
      }

      public double price(int var1) {
         return Math.max(0.0, var1 == 0 ? this.money : this.neptuns);
      }

      public void set(int var1, double var2) {
         if (var1 == 0) {
            this.money = var2;
         } else {
            this.neptuns = var2;
         }
      }
   }

   public static final class Section {
      public String id;
      public String name;
      public String icon = "CHEST";
      public final LinkedHashMap<String, ShopList.Entry> items = new LinkedHashMap<>();

      public Section() {
      }
   }
}
