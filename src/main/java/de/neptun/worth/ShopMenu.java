package de.neptun.worth;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ShopMenu implements Listener {
   private static final int PAGE = 45;
   private static final int MAIN = 0;
   private static final int SECTION = 1;
   private static final int ALL = 2;
   private static final int P_SEARCH = 0;
   private static final int P_NEWSEC = 1;
   private static final int P_RENAME = 2;
   private static final int P_PRICE = 3;
   private static final int P_WORTH = 4;
   private static ShopMenu instance;
   private static final Map<BrowserGui.Holder, Player> VIEWER = Collections.synchronizedMap(new WeakHashMap<>());
   private final Set<BrowserGui.Holder> worthEdit = Collections.newSetFromMap(Collections.synchronizedMap(new WeakHashMap<>()));
   private final NeptunWorth plugin;
   private final Map<UUID, ShopMenu.Prompt> prompts = new ConcurrentHashMap<>();
   private final Set<UUID> editing = ConcurrentHashMap.newKeySet();

   private ShopMenu(NeptunWorth var1) {
      this.plugin = var1;
   }

   public static void open(NeptunWorth var0, Player var1, Currency var2, String var3) {
      ensure(var0).openFor(var1, var2, var3);
   }

   private static ShopMenu ensure(NeptunWorth var0) {
      if (instance == null || instance.plugin != var0) {
         instance = new ShopMenu(var0);
         var0.getServer().getPluginManager().registerEvents(instance, var0.host());
      }

      return instance;
   }

   public static boolean worthEditing(BrowserGui.Holder var0) {
      return instance != null && instance.worthEdit.contains(var0);
   }

   public static void worthPre(BrowserGui.Holder var0, Player var1) {
      VIEWER.put(var0, var1);
   }

   public static void worthRender(NeptunWorth var0, BrowserGui.Holder var1) {
      if (var1.mode == BrowserGui.Mode.WORTH && var1.inv != null) {
         Player var2 = VIEWER.get(var1);
         if (var2 != null && admin(var2)) {
            ShopMenu var3 = ensure(var0);
            boolean var4 = var3.worthEdit.contains(var1);
            var1.inv
               .setItem(
                  52,
                  var3.named(
                     var4 ? Material.LIME_DYE : Material.GRAY_DYE,
                     "&dEdit mode: " + (var4 ? "&aON" : "&cOFF"),
                     lines(
                        "&7Admins only.",
                        "",
                        "&eClick: &ftoggle",
                        "",
                        "&7In edit mode:",
                        "&7Left click = change the value",
                        "&7Shift+Right click = remove from worth",
                        "&7Click an item in your inventory = add it"
                     )
                  )
               );
         }
      }
   }

   public static boolean worthClick(NeptunWorth var0, InventoryClickEvent var1) {
      Inventory var2 = var1.getView().getTopInventory();
      if (!(var2.getHolder() instanceof BrowserGui.Holder)) {
         return false;
      } else {
         BrowserGui.Holder var3 = (BrowserGui.Holder)var2.getHolder();
         if (var3.mode == BrowserGui.Mode.WORTH && var1.getWhoClicked() instanceof Player) {
            Player var4 = (Player)var1.getWhoClicked();
            ShopMenu var5 = ensure(var0);
            boolean var6 = admin(var4) && var5.worthEdit.contains(var3);
            Inventory var7 = var1.getClickedInventory();
            if (var7 == null) {
               return false;
            } else if (var7 == var2) {
               int var12 = var1.getRawSlot();
               if (var12 == 52) {
                  var1.setCancelled(true);
                  if (admin(var4)) {
                     if (!var5.worthEdit.remove(var3)) {
                        var5.worthEdit.add(var3);
                     }

                     var0.browser().render(var3);
                  }

                  return true;
               } else if (var6 && var12 < 45) {
                  var1.setCancelled(true);
                  int var13 = var3.page * 45 + var12;
                  if (var13 < var3.view.size()) {
                     Material var10 = var3.view.get(var13);
                     ClickType var11 = var1.getClick();
                     if (var11 == ClickType.LEFT) {
                        var5.promptWorth(var4, var3, var10);
                     } else if (var11 == ClickType.SHIFT_RIGHT) {
                        var0.prices().setPrice(var10, var3.currency, 0.0);
                        var4.sendMessage(
                           var0.color(
                              "&f"
                                 + var10.name()
                                 + " &7was removed from &f/worth "
                                 + var0.cname(var3.currency).toLowerCase(Locale.ROOT)
                                 + "&7 (value 0, also not sellable)."
                           )
                        );
                        var0.browser().render(var3);
                     }
                  }

                  return true;
               } else {
                  return false;
               }
            } else if (!var6) {
               return false;
            } else {
               var1.setCancelled(true);
               ItemStack var8 = var1.getCurrentItem();
               if (var8 != null && !var8.getType().isAir()) {
                  Material var9 = var8.getType();
                  if (var0.prices().isBlacklisted(var9)) {
                     var4.sendMessage(var0.color("&cThis item is blacklisted."));
                     return true;
                  } else {
                     var5.promptWorth(var4, var3, var9);
                     return true;
                  }
               } else {
                  return true;
               }
            }
         } else {
            return false;
         }
      }
   }

   private void promptWorth(Player var1, BrowserGui.Holder var2, Material var3) {
      ShopMenu.Prompt var4 = new ShopMenu.Prompt();
      var4.kind = 4;
      var4.bh = var2;
      var4.mat = var3.name();
      var4.cur = var2.currency;
      this.prompts.put(var1.getUniqueId(), var4);
      var1.sendMessage(
         this.plugin
            .color(
               "&aType the &f"
                  + this.plugin.cname(var2.currency)
                  + " &avalue for &f"
                  + var3.name()
                  + " &ain chat. &7(&f0&7 or &f-&7 = remove, &fcancel&7 = cancel)"
            )
      );
      Bukkit.getScheduler().runTask(this.plugin.host(), () -> var1.closeInventory());
   }

   private void handleWorth(Player var1, ShopMenu.Prompt var2, String var3) {
      BrowserGui.Holder var4 = var2.bh;
      if (!var3.equalsIgnoreCase("abbrechen") && !var3.equalsIgnoreCase("cancel")) {
         double var5;
         if (var3.equals("-")) {
            var5 = 0.0;
         } else {
            try {
               var5 = Double.parseDouble(var3.replace(',', '.'));
            } catch (NumberFormatException var8) {
               var1.sendMessage(this.plugin.color("&cInvalid number."));
               this.plugin.browser().render(var4);
               var1.openInventory(var4.inv);
               return;
            }

            if (var5 < 0.0) {
               var5 = 0.0;
            }
         }

         Material var7 = Material.matchMaterial(var2.mat);
         if (var7 != null) {
            this.plugin.prices().setPrice(var7, var2.cur, var5);
            var1.sendMessage(
               this.plugin.color("&f" + var2.mat + " &7value in &f" + this.plugin.cname(var2.cur) + " &7is now &f" + this.plugin.num(var5) + "&7.")
            );
         }
      } else {
         var1.sendMessage(this.plugin.color("&7Cancelled."));
      }

      this.plugin.browser().render(var4);
      var1.openInventory(var4.inv);
   }

   public static void setClosed(NeptunWorth var0, boolean var1) {
      var0.getConfig().set("shop.closed", var1);
      var0.saveConfig();
   }

   private boolean closed() {
      return this.plugin.getConfig().getBoolean("shop.closed", false);
   }

   private static boolean admin(Player var0) {
      return var0.hasPermission("neptunworth.admin");
   }

   private boolean editOn(Player var1) {
      return this.editing.contains(var1.getUniqueId()) && admin(var1);
   }

   private void openFor(Player var1, Currency var2, String var3) {
      if (this.closed() && !admin(var1)) {
         var1.sendMessage(this.plugin.color("&cThe shop is currently disabled."));
      } else {
         ShopList.load(this.plugin.getDataFolder());
         ShopMenu.H var4 = new ShopMenu.H();
         var4.cur = var2;
         if (var3 != null && !var3.isBlank()) {
            var4.view = 2;
            var4.search = var3.trim();
         }

         this.show(var1, var4);
      }
   }

   private void show(Player var1, ShopMenu.H var2) {
      var2.inv = Bukkit.createInventory(var2, 54, this.plugin.color("&8Shop"));
      this.render(var1, var2);
      var1.openInventory(var2.inv);
   }

   private double price(String var1, Currency var2) {
      ShopList.Entry var3 = ShopList.find(var1);
      return var3 == null ? 0.0 : var3.price(var2.ordinal());
   }

   private static Material matOf(String var0) {
      ShopList.Entry var1 = ShopList.find(var0);
      return var1 == null ? Material.BARRIER : mat(var1.material);
   }

   private static ItemStack stackOf(ShopList.Entry var0) {
      if (var0.data != null) {
         try {
            return ItemStack.deserializeBytes(Base64.getDecoder().decode(var0.data));
         } catch (RuntimeException var2) {
         }
      }

      return new ItemStack(mat(var0.material));
   }

   private static String pretty(Material var0) {
      StringBuilder var1 = new StringBuilder();

      for (String var5 : var0.name().toLowerCase(Locale.ROOT).split("_")) {
         if (!var5.isEmpty()) {
            if (var1.length() > 0) {
               var1.append(' ');
            }

            var1.append(Character.toUpperCase(var5.charAt(0))).append(var5.substring(1));
         }
      }

      return var1.toString();
   }

   private static Material mat(String var0) {
      Material var1 = Material.matchMaterial(var0);
      return var1 == null ? Material.BARRIER : var1;
   }

   private ItemStack named(Material var1, String var2, List<String> var3) {
      ItemStack var4 = new ItemStack(var1);
      ItemMeta var5 = var4.getItemMeta();
      if (var5 != null) {
         var5.setDisplayName(this.plugin.color(var2));
         ArrayList var6 = new ArrayList();

         for (String var8 : var3) {
            var6.add(this.plugin.color(var8));
         }

         var5.setLore(var6);
         var5.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES});
         var4.setItemMeta(var5);
      }

      return var4;
   }

   private static List<String> lines(String... var0) {
      ArrayList var1 = new ArrayList();

      for (String var5 : var0) {
         var1.add(var5);
      }

      return var1;
   }

   private void compute(Player var1, ShopMenu.H var2) {
      boolean var3 = this.editOn(var1);
      ArrayList var4 = new ArrayList();
      if (var2.view == 0) {
         var4.addAll(ShopList.sections().keySet());
         if (var3) {
            var4.add("+");
         }
      } else {
         ArrayList var5 = new ArrayList();
         if (var2.view == 1) {
            ShopList.Section var18 = ShopList.sections().get(var2.sec);
            if (var18 != null) {
               var5.addAll(var18.items.keySet());
            }
         } else {
            for (ShopList.Section var7 : ShopList.sections().values()) {
               for (String var9 : var7.items.keySet()) {
                  if (!var5.contains(var9)) {
                     var5.add(var9);
                  }
               }
            }
         }

         String[] var19 = var2.search.toLowerCase(Locale.ROOT).trim().split("\\s+");
         boolean var20 = !var2.search.isBlank();
         Iterator var21 = var5.iterator();

         label78:
         while (true) {
            String var22;
            while (true) {
               if (!var21.hasNext()) {
                  var4.sort(Comparator.<String, String>comparing(var0 -> pretty(matOf(var0))).thenComparing(var0 -> (String)var0));
                  break label78;
               }

               var22 = (String)var21.next();
               ShopList.Entry var10 = ShopList.find(var22);
               if (var10 != null) {
                  Material var11 = Material.matchMaterial(var10.material);
                  if (var11 != null && (var3 || !(this.price(var22, var2.cur) <= 0.0))) {
                     if (!var20) {
                        break;
                     }

                     String var12 = Catalog.searchText(var11);
                     boolean var13 = true;

                     for (String var17 : var19) {
                        if (!var12.contains(var17)) {
                           var13 = false;
                           break;
                        }
                     }

                     if (var13) {
                        break;
                     }
                  }
               }
            }

            var4.add(var22);
         }
      }

      var2.keys = var4;
   }

   private void render(Player var1, ShopMenu.H var2) {
      boolean var3 = this.editOn(var1);
      this.compute(var1, var2);
      int var4 = Math.max(1, (int)Math.ceil(var2.keys.size() / 45.0));
      if (var2.page >= var4) {
         var2.page = var4 - 1;
      }

      if (var2.page < 0) {
         var2.page = 0;
      }

      Inventory var5 = var2.inv;
      var5.clear();

      for (int var6 = 0; var6 < 45; var6++) {
         int var7 = var2.page * 45 + var6;
         if (var7 >= var2.keys.size()) {
            break;
         }

         String var8 = var2.keys.get(var7);
         if (var2.view == 0) {
            var5.setItem(var6, this.sectionIcon(var8, var3));
         } else {
            var5.setItem(var6, this.itemIcon(var8, var2, var3));
         }
      }

      ItemStack var10 = this.named(Material.GRAY_STAINED_GLASS_PANE, " ", lines());

      for (int var11 = 45; var11 < 54; var11++) {
         var5.setItem(var11, var10);
      }

      if (var2.page > 0) {
         var5.setItem(45, this.named(Material.ARROW, "&e\u00ab Previous page", lines("&7Page " + var2.page + " of " + var4)));
      }

      if (var2.page < var4 - 1) {
         var5.setItem(53, this.named(Material.ARROW, "&eNext page \u00bb", lines("&7Page " + (var2.page + 2) + " of " + var4)));
      }

      var5.setItem(46, this.named(Material.CHEST, "&bAll items", lines("&7Shows all items from all sections.", "", "&eClick: &fopen")));
      var5.setItem(
         47,
         this.named(
            Material.OAK_SIGN,
            "&bSearch",
            lines("&7Current: &f" + (var2.search.isBlank() ? "-" : var2.search), "", "&eClick: &ftype a search term in chat", "&7(searches all sections)")
         )
      );
      if (var2.view != 0) {
         var5.setItem(48, this.named(Material.BARRIER, "&cBack to sections", lines("&7Back to the overview.")));
      }

      String var12 = var2.view == 0
         ? "Sections"
         : (var2.view == 2 ? "All items" : (ShopList.sections().containsKey(var2.sec) ? this.plugin.color(ShopList.sections().get(var2.sec).name) : "?"));
      var5.setItem(
         49,
         this.named(
            Material.BOOK,
            "&6Shop - " + this.plugin.cname(var2.cur),
            lines(
               "&7View: &f" + var12,
               "&7Page: &f" + (var2.page + 1) + "/" + var4,
               "&7Entries: &f" + var2.keys.size(),
               "&7Search: &f" + (var2.search.isBlank() ? "-" : var2.search)
            )
         )
      );
      Currency var13 = var2.cur.other();
      var5.setItem(
         50,
         this.named(
            var2.cur == Currency.MONEY ? Material.NETHER_STAR : Material.EMERALD,
            "&aSwitch to " + this.plugin.cname(var13),
            lines("&7Shows prices in " + this.plugin.cname(var13) + ".")
         )
      );
      if (admin(var1)) {
         var5.setItem(
            51,
            this.named(
               var3 ? Material.LIME_DYE : Material.GRAY_DYE, "&dEdit mode: " + (var3 ? "&aON" : "&cOFF"), lines("&7Admins only.", "", "&eClick: &ftoggle")
            )
         );
         if (var3) {
            boolean var9 = this.closed();
            var5.setItem(
               52,
               this.named(
                  var9 ? Material.RED_WOOL : Material.GREEN_WOOL,
                  "&dShop: " + (var9 ? "&cDISABLED" : "&aENABLED"),
                  lines("&7Disabled: players cannot open /shop.", "", "&eClick: &ftoggle")
               )
            );
         }
      }
   }

   private ItemStack sectionIcon(String var1, boolean var2) {
      if (var1.equals("+")) {
         return this.named(Material.WRITABLE_BOOK, "&a+ New section", lines("&7Icon = item in your hand.", "", "&eClick: &fenter the name in chat"));
      } else {
         ShopList.Section var3 = ShopList.sections().get(var1);
         if (var3 == null) {
            return this.named(Material.BARRIER, "&c?", lines());
         } else {
            List var4 = lines("&7Items: &f" + var3.items.size(), "", "&eLeft click: &fopen");
            if (var2) {
               var4.add("&eRight click: &frename");
               var4.add("&eShift+Left: &ficon = item in hand");
               var4.add("&cShift+Right: &fdelete section");
            }

            return this.named(mat(var3.icon), var3.name, var4);
         }
      }
   }

   private ItemStack itemIcon(String var1, ShopMenu.H var2, boolean var3) {
      ShopList.Entry var4 = ShopList.find(var1);
      ItemStack var5 = var4 == null ? new ItemStack(Material.BARRIER) : stackOf(var4);
      boolean var6 = var4 != null && var4.data != null;
      ItemMeta var7 = var5.getItemMeta();
      if (var7 == null) {
         return var5;
      } else {
         double var8 = this.price(var1, Currency.MONEY);
         double var10 = this.price(var1, Currency.NEPTUNS);
         ArrayList var12 = new ArrayList();
         if (var6) {
            List var13 = var7.getLore();
            if (var13 != null) {
               var12.addAll(var13);
            }
         }

         var12.add("");
         if (var3) {
            var12.add(this.plugin.color("&7" + this.plugin.cname(Currency.MONEY) + ": &f" + (var8 > 0.0 ? this.plugin.num(var8) : "&8not purchasable")));
            var12.add(this.plugin.color("&7" + this.plugin.cname(Currency.NEPTUNS) + ": &f" + (var10 > 0.0 ? this.plugin.num(var10) : "&8not purchasable")));
            var12.add("");
            var12.add(this.plugin.color("&eLeft click: &fchange " + this.plugin.cname(Currency.MONEY) + " price"));
            var12.add(this.plugin.color("&eRight click: &fchange " + this.plugin.cname(Currency.NEPTUNS) + " price"));
            var12.add(this.plugin.color("&cShift+Right click: &fremove" + (var2.view == 2 ? " (from all sections)" : "")));
         } else {
            double var17 = this.price(var1, var2.cur);
            var12.add(this.plugin.color("&7Price: &f" + this.plugin.num(var17) + " " + this.plugin.cname(var2.cur)));
            double var15 = this.price(var1, var2.cur.other());
            if (var15 > 0.0) {
               var12.add(this.plugin.color("&8Also in " + this.plugin.cname(var2.cur.other()) + ": " + this.plugin.num(var15)));
            }

            var12.add("");
            var12.add(this.plugin.color("&eLeft click: &fbuy 1"));
            var12.add(this.plugin.color("&eRight click: &fbuy 8"));
            var12.add(this.plugin.color("&eShift+Left: &fbuy 64"));
            var12.add(this.plugin.color("&eShift+Right: &fbuy 16"));
         }

         var7.setLore(var12);
         if (!var6) {
            var7.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES});
         }

         var5.setItemMeta(var7);
         return var5;
      }
   }

   @EventHandler
   public void onClick(InventoryClickEvent var1) {
      Inventory var2 = var1.getView().getTopInventory();
      if (var2.getHolder() instanceof ShopMenu.H) {
         var1.setCancelled(true);
         ShopMenu.H var3 = (ShopMenu.H)var2.getHolder();
         if (var1.getClickedInventory() != null && var1.getWhoClicked() instanceof Player) {
            Player var4 = (Player)var1.getWhoClicked();
            boolean var5 = this.editOn(var4);
            if (var1.getClickedInventory() != var2) {
               ItemStack var10 = var1.getCurrentItem();
               if (var5 && var10 != null && !var10.getType().isAir()) {
                  if (var3.view != 1) {
                     var4.sendMessage(this.plugin.color("&cOpen a section first."));
                  } else {
                     this.addItem(var4, var3, var10);
                  }
               }
            } else {
               int var6 = var1.getRawSlot();
               ClickType var7 = var1.getClick();
               if (var7 != ClickType.RIGHT && var7 != ClickType.SHIFT_RIGHT) {
                  boolean var11 = false;
               } else {
                  boolean var10000 = true;
               }

               if (var6 < 45) {
                  int var9 = var3.page * 45 + var6;
                  if (var9 < var3.keys.size()) {
                     if (var3.view == 0) {
                        this.sectionClick(var4, var3, var3.keys.get(var9), var7, var5);
                     } else {
                        this.itemClick(var4, var3, var3.keys.get(var9), var7, var5);
                     }
                  }
               } else {
                  switch (var6) {
                     case 45:
                        var3.page--;
                        this.render(var4, var3);
                        break;
                     case 46:
                        var3.view = 2;
                        var3.search = "";
                        var3.page = 0;
                        this.render(var4, var3);
                        break;
                     case 47:
                        this.prompt(var4, var3, 0, null, null, null, "&aType the search term in chat. &7(&f-&7 = clear search, &fcancel&7 = cancel)");
                        break;
                     case 48:
                        if (var3.view != 0) {
                           var3.view = 0;
                           var3.search = "";
                           var3.page = 0;
                           this.render(var4, var3);
                        }
                     case 49:
                     default:
                        break;
                     case 50:
                        var3.cur = var3.cur.other();
                        this.render(var4, var3);
                        break;
                     case 51:
                        if (admin(var4)) {
                           if (!this.editing.remove(var4.getUniqueId())) {
                              this.editing.add(var4.getUniqueId());
                           }

                           this.render(var4, var3);
                        }
                        break;
                     case 52:
                        if (admin(var4) && this.editOn(var4)) {
                           setClosed(this.plugin, !this.closed());
                           this.render(var4, var3);
                        }
                        break;
                     case 53:
                        var3.page++;
                        this.render(var4, var3);
                  }
               }
            }
         }
      }
   }

   private void sectionClick(Player var1, ShopMenu.H var2, String var3, ClickType var4, boolean var5) {
      if (var3.equals("+")) {
         if (var5) {
            this.prompt(var1, var2, 1, null, null, null, "&aType the name of the new section in chat (color codes allowed). &7(&fcancel&7 = cancel)");
         }
      } else {
         ShopList.Section var6 = ShopList.sections().get(var3);
         if (var6 != null) {
            if (var5 && var4 == ClickType.RIGHT) {
               this.prompt(var1, var2, 2, var3, null, null, "&aType the new name in chat. &7(&fcancel&7 = cancel)");
            } else if (var5 && var4 == ClickType.SHIFT_LEFT) {
               Material var7 = var1.getInventory().getItemInMainHand().getType();
               if (var7.isAir()) {
                  var1.sendMessage(this.plugin.color("&cYou are not holding an item."));
                  return;
               }

               var6.icon = var7.name();
               ShopList.save();
               this.render(var1, var2);
            } else if (var5 && var4 == ClickType.SHIFT_RIGHT) {
               ShopList.delete(var3);
               var1.sendMessage(this.plugin.color("&7Section &f" + var6.name + " &7deleted."));
               this.render(var1, var2);
            } else if (var4 == ClickType.LEFT || var4 == ClickType.SHIFT_LEFT) {
               var2.view = 1;
               var2.sec = var3;
               var2.page = 0;
               var2.search = "";
               this.render(var1, var2);
            }
         }
      }
   }

   private void itemClick(Player var1, ShopMenu.H var2, String var3, ClickType var4, boolean var5) {
      ShopList.Entry var6 = ShopList.find(var3);
      if (var6 != null) {
         Material var7 = mat(var6.material);
         if (!var5) {
            byte var10;
            if (var4 == ClickType.LEFT) {
               var10 = 1;
            } else if (var4 == ClickType.RIGHT) {
               var10 = 8;
            } else if (var4 == ClickType.SHIFT_LEFT) {
               var10 = 64;
            } else {
               if (var4 != ClickType.SHIFT_RIGHT) {
                  return;
               }

               var10 = 16;
            }

            if (var6.data == null) {
               this.plugin.trading().buy(var1, var2.cur, var7, var10);
            } else {
               this.buyCustom(var1, var2.cur, var6, var10);
            }
         } else {
            if (var4 == ClickType.LEFT) {
               this.prompt(
                  var1,
                  var2,
                  3,
                  var2.view == 1 ? var2.sec : null,
                  var3,
                  Currency.MONEY,
                  "&aType the &f"
                     + this.plugin.cname(Currency.MONEY)
                     + " &aprice for &f"
                     + var3
                     + " &ain chat. &7(&f-&7 = not purchasable, &fcancel&7 = cancel)"
               );
            } else if (var4 == ClickType.RIGHT) {
               this.prompt(
                  var1,
                  var2,
                  3,
                  var2.view == 1 ? var2.sec : null,
                  var3,
                  Currency.NEPTUNS,
                  "&aType the &f"
                     + this.plugin.cname(Currency.NEPTUNS)
                     + " &aprice for &f"
                     + var3
                     + " &ain chat. &7(&f-&7 = not purchasable, &fcancel&7 = cancel)"
               );
            } else if (var4 == ClickType.SHIFT_RIGHT) {
               for (ShopList.Section var9 : ShopList.sections().values()) {
                  if (var2.view != 1 || var9.id.equals(var2.sec)) {
                     var9.items.remove(var3);
                  }
               }

               ShopList.save();
               var1.sendMessage(this.plugin.color("&f" + var3 + " &7was removed from the shop."));
               this.render(var1, var2);
            }
         }
      }
   }

   private void buyCustom(Player var1, Currency var2, ShopList.Entry var3, int var4) {
      double var5 = var3.price(var2.ordinal());
      if (var5 <= 0.0) {
         var1.sendMessage(this.plugin.msg("not-buyable"));
      } else if (!this.plugin.economy().isAvailable(var2)) {
         var1.sendMessage(this.plugin.msg("currency-unavailable", "currency", this.plugin.cname(var2)));
      } else {
         double var7 = var2 == Currency.MONEY ? Math.round(var5 * var4 * 100.0) / 100.0 : Math.max(1.0, Math.ceil(var5 * var4 - 1.0E-9));
         if (!this.plugin.economy().has(var1, var2, var7)) {
            var1.sendMessage(this.plugin.msg("not-enough", "price", this.plugin.fmt(var2, var7)));
         } else if (!this.plugin.economy().withdraw(var1, var2, var7)) {
            var1.sendMessage(this.plugin.msg("error"));
         } else {
            ItemStack var9 = stackOf(var3);
            int var10 = Math.max(1, var9.getMaxStackSize());
            ArrayList var11 = new ArrayList();
            int var12 = var4;

            while (var12 > 0) {
               int var13 = Math.min(var10, var12);
               ItemStack var14 = var9.clone();
               var14.setAmount(var13);
               var11.add(var14);
               var12 -= var13;
            }

            this.plugin.trading().giveItems(var1, var11);
            var1.sendMessage(this.plugin.msg("bought", "count", String.valueOf(var4), "item", var3.material, "price", this.plugin.fmt(var2, var7)));
         }
      }
   }

   private void addItem(Player var1, ShopMenu.H var2, ItemStack var3) {
      Material var4 = var3.getType();
      ShopList.Section var5 = ShopList.sections().get(var2.sec);
      if (var5 != null) {
         if (this.plugin.prices().isBlacklisted(var4)) {
            var1.sendMessage(this.plugin.color("&cThis item is blacklisted."));
         } else {
            boolean var6 = !var3.isSimilar(new ItemStack(var4));
            String var7 = var4.name();
            ShopList.Entry var8 = new ShopList.Entry();
            var8.material = var4.name();
            if (var6) {
               ItemStack var9 = var3.clone();
               var9.setAmount(1);
               var8.data = Base64.getEncoder().encodeToString(var9.serializeAsBytes());
               int var10 = 1;
               var7 = var4.name() + "_" + var10;

               while (var5.items.containsKey(var7)) {
                  var7 = var4.name() + "_" + ++var10;
               }
            } else if (var5.items.containsKey(var7)) {
               var1.sendMessage(this.plugin.color("&e" + var4.name() + " is already in this section."));
               return;
            }

            double var15 = this.plugin.getConfig().getDouble("shop.buy-multiplier", 3.0);
            double var11 = this.plugin.prices().base(var4, Currency.MONEY) * var15;
            double var13 = this.plugin.prices().base(var4, Currency.NEPTUNS) * var15;
            var8.money = Math.round(var11 * 100.0) / 100.0;
            var8.neptuns = Math.round(var13 * 100.0) / 100.0;
            var5.items.put(var7, var8);
            ShopList.save();
            var1.sendMessage(
               this.plugin
                  .color("&f" + var4.name() + " &7was added" + (var6 ? " &7(with name, enchants and lore)" : "") + ". Click the item to change its prices.")
            );
            this.render(var1, var2);
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent var1) {
      if (var1.getView().getTopInventory().getHolder() instanceof ShopMenu.H) {
         var1.setCancelled(true);
      }
   }

   private void prompt(Player var1, ShopMenu.H var2, int var3, String var4, String var5, Currency var6, String var7) {
      ShopMenu.Prompt var8 = new ShopMenu.Prompt();
      var8.kind = var3;
      var8.holder = var2;
      var8.sec = var4;
      var8.mat = var5;
      var8.cur = var6;
      this.prompts.put(var1.getUniqueId(), var8);
      var1.sendMessage(this.plugin.color(var7));
      Bukkit.getScheduler().runTask(this.plugin.host(), () -> var1.closeInventory());
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onChat(AsyncPlayerChatEvent var1) {
      ShopMenu.Prompt var2 = this.prompts.remove(var1.getPlayer().getUniqueId());
      if (var2 != null) {
         var1.setCancelled(true);
         String var3 = var1.getMessage().trim();
         Player var4 = var1.getPlayer();
         Bukkit.getScheduler().runTask(this.plugin.host(), () -> this.handleInput(var4, var2, var3));
      }
   }

   private void handleInput(Player var1, ShopMenu.Prompt var2, String var3) {
      if (var2.kind == 4) {
         this.handleWorth(var1, var2, var3);
      } else {
         ShopMenu.H var4 = var2.holder;
         if (var3.equalsIgnoreCase("abbrechen") || var3.equalsIgnoreCase("cancel")) {
            var1.sendMessage(this.plugin.color("&7Cancelled."));
         } else if (var2.kind == 0) {
            var4.search = var3.equals("-") ? "" : var3;
            var4.view = 2;
            var4.page = 0;
         } else if (var2.kind == 1) {
            Material var5 = var1.getInventory().getItemInMainHand().getType();
            ShopList.Section var6 = ShopList.create(var3, var5.isAir() ? "CHEST" : var5.name());
            var1.sendMessage(this.plugin.color("&7Section &f" + var6.name + " &7created. Open it and click items in your inventory to add them."));
         } else if (var2.kind == 2) {
            ShopList.Section var11 = ShopList.sections().get(var2.sec);
            if (var11 != null) {
               var11.name = var3;
               ShopList.save();
            }
         } else if (var2.kind == 3) {
            double var12;
            if (!var3.equals("-") && !var3.equalsIgnoreCase("aus")) {
               try {
                  var12 = Double.parseDouble(var3.replace(',', '.'));
               } catch (NumberFormatException var10) {
                  var1.sendMessage(this.plugin.color("&cInvalid number."));
                  this.render(var1, var4);
                  var1.openInventory(var4.inv);
                  return;
               }

               if (var12 < 0.0) {
                  var12 = 0.0;
               }
            } else {
               var12 = 0.0;
            }

            for (ShopList.Section var8 : ShopList.sections().values()) {
               if (var2.sec == null || var8.id.equals(var2.sec)) {
                  ShopList.Entry var9 = var8.items.get(var2.mat);
                  if (var9 != null) {
                     var9.set(var2.cur.ordinal(), var12);
                  }
               }
            }

            ShopList.save();
         }

         this.render(var1, var4);
         var1.openInventory(var4.inv);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent var1) {
      this.prompts.remove(var1.getPlayer().getUniqueId());
      this.editing.remove(var1.getPlayer().getUniqueId());
   }

   static final class H implements InventoryHolder {
      int view = 0;
      String sec;
      Currency cur;
      String search = "";
      int page;
      Inventory inv;
      List<String> keys = new ArrayList<>();

      H() {
      }

      public Inventory getInventory() {
         return this.inv;
      }
   }

   static final class Prompt {
      int kind;
      ShopMenu.H holder;
      String sec;
      String mat;
      Currency cur;
      BrowserGui.Holder bh;

      Prompt() {
      }
   }
}
