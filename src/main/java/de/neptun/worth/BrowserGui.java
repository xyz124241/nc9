package de.neptun.worth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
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

public final class BrowserGui implements Listener {
   private static final int PAGE_SIZE = 45;
   private final NeptunWorth plugin;
   private final Map<UUID, BrowserGui.Holder> awaitingSearch = new ConcurrentHashMap<>();

   public BrowserGui(NeptunWorth plugin) {
      this.plugin = plugin;
   }

   public void open(Player p, BrowserGui.Mode mode, Currency currency, String search) {
      if (mode == BrowserGui.Mode.SHOP) {
         ShopMenu.open(this.plugin, p, currency, search);
      } else {
         BrowserGui.Holder h = new BrowserGui.Holder(mode, currency);
         h.search = search == null ? "" : search;
         this.show(p, h);
      }
   }

   private void show(Player p, BrowserGui.Holder h) {
      ShopMenu.worthPre(h, p);
      h.inv = Bukkit.createInventory(h, 54, this.title(h));
      this.render(h);
      p.openInventory(h.inv);
   }

   private String title(BrowserGui.Holder h) {
      String kind = h.mode == BrowserGui.Mode.WORTH ? "Worth" : "Shop";
      return this.plugin.color("&8" + kind + " &7- &6" + this.plugin.cname(h.currency));
   }

   private double price(BrowserGui.Holder h, Material m) {
      return h.mode == BrowserGui.Mode.SHOP ? this.plugin.prices().buyUnit(m, h.currency) : this.plugin.prices().base(m, h.currency);
   }

   private List<Material> compute(BrowserGui.Holder h) {
      List<Material> out = new ArrayList<>();
      String[] words = h.search.toLowerCase(Locale.ROOT).trim().split("\\s+");
      boolean hasSearch = !h.search.isBlank();

      label60:
      for (Material m : Catalog.all()) {
         if ((h.mode != h.mode || !(this.price(h, m) <= 0.0)) && (h.category == Catalog.Category.ALL || Catalog.categoryOf(m) == h.category)) {
            if (hasSearch) {
               String text = Catalog.searchText(m);

               for (String w : words) {
                  if (!text.contains(w)) {
                     continue label60;
                  }
               }
            }

            out.add(m);
         }
      }

      Comparator<Material> byName = Comparator.comparing(Catalog::germanName).thenComparing(Enum::name);

      out.sort(switch (h.sort) {
         case NAME_DESC -> byName.reversed();
         case PRICE_ASC -> Comparator.<Material>comparingDouble(m -> this.plugin.prices().base(m, h.currency)).thenComparing(byName);
         case PRICE_DESC -> Comparator.<Material>comparingDouble(m -> this.plugin.prices().base(m, h.currency)).reversed().thenComparing(byName);
         case COLOR -> Comparator.comparingInt(Catalog::colorIndex).thenComparing(byName);
         case CATEGORY -> Comparator.<Material>comparingInt(m -> Catalog.categoryOf(m).ordinal()).thenComparing(byName);
         case STACK -> Comparator.<Material>comparingInt(m -> -m.getMaxStackSize()).thenComparing(byName);
         default -> byName;
      });
      return out;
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
         meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES});
         it.setItemMeta(meta);
      }

      return it;
   }

   private ItemStack icon(Material m, BrowserGui.Holder h) {
      if (h.mode == BrowserGui.Mode.WORTH) {
         return WorthIcon.build(this.plugin, m, h);
      } else {
         ItemStack it = new ItemStack(m);
         ItemMeta meta = it.getItemMeta();
         if (meta == null) {
            return it;
         } else {
            List<String> lore = new ArrayList<>();
            lore.add("");
            Currency cur = h.currency;
            double unit = this.price(h, m);
            if (h.mode == BrowserGui.Mode.WORTH) {
               double mp = this.plugin.prices().base(m, Currency.MONEY);
               double np = this.plugin.prices().base(m, Currency.NEPTUNS);
               if (mp <= 0.0 && np <= 0.0) {
                  lore.add(this.plugin.color("&cNicht verk\u00e4uflich"));
               } else {
                  lore.add(this.plugin.color((cur == Currency.MONEY ? "&a\u25b6 " : "&7  ") + this.plugin.cname(Currency.MONEY) + ": &f" + this.plugin.num(mp)));
                  lore.add(
                     this.plugin.color((cur == Currency.NEPTUNS ? "&a\u25b6 " : "&7  ") + this.plugin.cname(Currency.NEPTUNS) + ": &f" + this.plugin.num(np))
                  );
                  if (m.getMaxStackSize() > 1 && unit > 0.0) {
                     lore.add(
                        this.plugin
                           .color("&7Stapel (" + m.getMaxStackSize() + "): &f" + this.plugin.num(unit * m.getMaxStackSize()) + " " + this.plugin.cname(cur))
                     );
                  }

                  if (unit > 0.0 && this.plugin.getConfig().getBoolean("worth.click-to-sell", true)) {
                     lore.add("");
                     lore.add(this.plugin.color("&eLinksklick: &f1 verkaufen"));
                     lore.add(this.plugin.color("&eRechtsklick: &f8 verkaufen"));
                     lore.add(this.plugin.color("&eShift+Links: &f64 verkaufen"));
                     lore.add(this.plugin.color("&eShift+Rechts: &falle verkaufen"));
                  }
               }
            } else {
               lore.add(this.plugin.color("&7Preis: &f" + this.plugin.num(unit) + " " + this.plugin.cname(cur)));
               lore.add("");
               lore.add(this.plugin.color("&eLinksklick: &f1 kaufen"));
               lore.add(this.plugin.color("&eRechtsklick: &f8 kaufen"));
               lore.add(this.plugin.color("&eShift+Links: &f64 kaufen"));
               lore.add(this.plugin.color("&eShift+Rechts: &f16 kaufen"));
            }

            meta.setLore(lore);
            meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES});
            it.setItemMeta(meta);
            return it;
         }
      }
   }

   void render(BrowserGui.Holder h) {
      h.view = this.compute(h);
      int pages = Math.max(1, (int)Math.ceil(h.view.size() / 45.0));
      if (h.page >= pages) {
         h.page = pages - 1;
      }

      if (h.page < 0) {
         h.page = 0;
      }

      Inventory inv = h.inv;
      inv.clear();

      for (int s = 0; s < 45; s++) {
         int idx = h.page * 45 + s;
         if (idx >= h.view.size()) {
            break;
         }

         inv.setItem(s, this.icon(h.view.get(idx), h));
      }

      ItemStack filler = this.named(Material.GRAY_STAINED_GLASS_PANE, " ");

      for (int s = 45; s < 54; s++) {
         inv.setItem(s, filler);
      }

      inv.setItem(45, h.page > 0 ? this.named(Material.ARROW, "&e\u00ab Vorherige Seite", "&7Seite " + h.page + " von " + pages) : filler);
      List<String> sortLore = new ArrayList<>();
      sortLore.add("&7Sortierung \u00e4ndern:");

      for (Catalog.Sort s : Catalog.Sort.values()) {
         sortLore.add((s == h.sort ? "&a\u25b6 " : "&8  ") + s.label);
      }

      sortLore.add("");
      sortLore.add("&eLinksklick: &fn\u00e4chste");
      sortLore.add("&eRechtsklick: &fvorherige");
      inv.setItem(46, this.named(Material.HOPPER, "&bSortieren", sortLore.toArray(new String[0])));
      inv.setItem(
         47,
         this.named(
            Material.OAK_SIGN,
            "&bSuchen",
            "&7Aktuell: &f" + (h.search.isBlank() ? "-" : h.search),
            "",
            "&eKlick: &fSuchbegriff im Chat eingeben",
            "&7Englisch oder Deutsch, z.B. &fdiamant spitzhacke"
         )
      );
      List<String> catLore = new ArrayList<>();
      catLore.add("&7Kategorie \u00e4ndern:");

      for (Catalog.Category c : Catalog.Category.values()) {
         catLore.add((c == h.category ? "&a\u25b6 " : "&8  ") + c.label);
      }

      catLore.add("");
      catLore.add("&eLinksklick: &fn\u00e4chste");
      catLore.add("&eRechtsklick: &fvorherige");
      inv.setItem(48, this.named(h.category.icon, "&bKategorie", catLore.toArray(new String[0])));
      inv.setItem(
         49,
         this.named(
            Material.BOOK,
            "&6" + (h.mode == BrowserGui.Mode.WORTH ? "Worth" : "Shop") + " - " + this.plugin.cname(h.currency),
            "&7Seite: &f" + (h.page + 1) + "/" + pages,
            "&7Items: &f" + h.view.size(),
            "&7Suche: &f" + (h.search.isBlank() ? "-" : h.search),
            "&7Kategorie: &f" + h.category.label,
            "&7Sortierung: &f" + h.sort.label
         )
      );
      inv.setItem(50, this.named(Material.BARRIER, "&cFilter zur\u00fccksetzen", "&7L\u00f6scht Suche und Kategorie."));
      Currency other = h.currency.other();
      inv.setItem(
         51,
         this.named(
            h.currency == Currency.MONEY ? Material.NETHER_STAR : Material.EMERALD,
            "&aWechsel zu " + this.plugin.cname(other),
            "&7Gleiche Ansicht in " + this.plugin.cname(other) + "."
         )
      );
      inv.setItem(53, h.page < pages - 1 ? this.named(Material.ARROW, "&eN\u00e4chste Seite \u00bb", "&7Seite " + (h.page + 2) + " von " + pages) : filler);
      ShopMenu.worthRender(this.plugin, h);
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      if (!ShopMenu.worthClick(this.plugin, e)) {
         Inventory top = e.getView().getTopInventory();
         if (top.getHolder() instanceof BrowserGui.Holder) {
            e.setCancelled(true);
            BrowserGui.Holder h = (BrowserGui.Holder)top.getHolder();
            if (e.getClickedInventory() != null && e.getClickedInventory() == top) {
               if (e.getWhoClicked() instanceof Player) {
                  Player p = (Player)e.getWhoClicked();
                  int slot = e.getRawSlot();
                  ClickType click = e.getClick();
                  if (slot < 45) {
                     int idx = h.page * 45 + slot;
                     if (idx < h.view.size()) {
                        this.itemClick(p, h, h.view.get(idx), click);
                     }
                  } else {
                     boolean right = click == ClickType.RIGHT || click == ClickType.SHIFT_RIGHT;
                     switch (slot) {
                        case 45:
                           h.page--;
                           this.render(h);
                           break;
                        case 46: {
                           Catalog.Sort[] all = Catalog.Sort.values();
                           h.sort = all[Math.floorMod(h.sort.ordinal() + (right ? -1 : 1), all.length)];
                           h.page = 0;
                           this.render(h);
                           break;
                        }
                        case 47:
                           this.awaitingSearch.put(p.getUniqueId(), h);
                           p.sendMessage(this.plugin.msg("search-prompt"));
                           Bukkit.getScheduler().runTask(this.plugin.host(), () -> p.closeInventory());
                           break;
                        case 48: {
                           Catalog.Category[] all = Catalog.Category.values();
                           h.category = all[Math.floorMod(h.category.ordinal() + (right ? -1 : 1), all.length)];
                           h.page = 0;
                           this.render(h);
                        }
                        case 49:
                        case 52:
                        default:
                           break;
                        case 50:
                           h.search = "";
                           h.category = Catalog.Category.ALL;
                           h.page = 0;
                           this.render(h);
                           break;
                        case 51:
                           BrowserGui.Holder n = new BrowserGui.Holder(h.mode, h.currency.other());
                           n.search = h.search;
                           n.sort = h.sort;
                           n.category = h.category;
                           Bukkit.getScheduler().runTask(this.plugin.host(), () -> this.show(p, n));
                           break;
                        case 53:
                           h.page++;
                           this.render(h);
                     }
                  }
               }
            }
         }
      }
   }

   private void itemClick(Player p, BrowserGui.Holder h, Material m, ClickType click) {
      if (h.mode == BrowserGui.Mode.WORTH) {
         if (!this.plugin.getConfig().getBoolean("worth.click-to-sell", true)) {
            return;
         }

         int amount;
         switch (click) {
            case LEFT:
               amount = 1;
               break;
            case RIGHT:
               amount = 8;
               break;
            case SHIFT_LEFT:
               amount = 64;
               break;
            case SHIFT_RIGHT:
               amount = -1;
               break;
            default:
               return;
         }

         this.plugin.trading().sellMaterial(p, h.currency, m, amount);
      } else {
         int amount;
         switch (click) {
            case LEFT:
               amount = 1;
               break;
            case RIGHT:
               amount = 8;
               break;
            case SHIFT_LEFT:
               amount = 64;
               break;
            case SHIFT_RIGHT:
               amount = 16;
               break;
            default:
               return;
         }

         this.plugin.trading().buy(p, h.currency, m, amount);
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent e) {
      if (e.getView().getTopInventory().getHolder() instanceof BrowserGui.Holder) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onChat(AsyncPlayerChatEvent e) {
      BrowserGui.Holder h = this.awaitingSearch.remove(e.getPlayer().getUniqueId());
      if (h != null) {
         e.setCancelled(true);
         String text = e.getMessage().trim();
         Player p = e.getPlayer();
         Bukkit.getScheduler().runTask(this.plugin.host(), () -> {
            if (!text.equalsIgnoreCase("abbrechen") && !text.equalsIgnoreCase("cancel")) {
               h.search = text.equals("-") ? "" : text;
               h.page = 0;
            } else {
               p.sendMessage(this.plugin.msg("search-cancelled"));
            }

            this.render(h);
            p.openInventory(h.inv);
         });
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      this.awaitingSearch.remove(e.getPlayer().getUniqueId());
   }

   public static final class Holder implements InventoryHolder {
      final BrowserGui.Mode mode;
      Currency currency;
      String search = "";
      Catalog.Sort sort = Catalog.Sort.NAME_ASC;
      Catalog.Category category = Catalog.Category.ALL;
      int page = 0;
      List<Material> view = new ArrayList<>();
      Inventory inv;

      Holder(BrowserGui.Mode mode, Currency currency) {
         this.mode = mode;
         this.currency = currency;
      }

      public Inventory getInventory() {
         return this.inv;
      }
   }

   public static enum Mode {
      WORTH,
      SHOP;

      private Mode() {
      }
   }
}
