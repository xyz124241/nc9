package de.neptun.ah;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import de.neptun.worth.Currency;
import de.neptun.worth.EconomyBridge;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class NeptunAH extends Module implements Listener {
   private final EconomyBridge eco = new EconomyBridge();
   private final Map<Integer, NeptunAH.Listing> listings = new LinkedHashMap<>();
   private final Map<UUID, Integer> page = new HashMap<>();
   private final Map<UUID, String> search = new HashMap<>();
   private final Set<UUID> awaitingSearch = ConcurrentHashMap.newKeySet();
   private final NamespacedKey listingKey = new NamespacedKey(this.host(), "listing_id");
   private File listingsFile;
   private File historyFile;
   private YamlConfiguration history;

   public NeptunAH(NeptunCore host) {
      super(host, "ah");
   }

   @Override
   public String[] commands() {
      return new String[]{"ah"};
   }

   @Override
   public String legacyFolder() {
      return "NeptunAH";
   }

   @Override
   public void onEnable() {
      this.saveDefaultConfig();
      this.listingsFile = new File(this.getDataFolder(), "listings.yml");
      this.historyFile = new File(this.getDataFolder(), "history.yml");
      this.loadListings();
      this.history = YamlConfiguration.loadConfiguration(this.historyFile);
      Objects.requireNonNull(this.getCommand("ah")).setExecutor(this);
      Bukkit.getPluginManager().registerEvents(this, this.host());
      this.getLogger()
         .info("[ah] Auktionshaus aktiv. Vault: " + this.eco.isAvailable(Currency.MONEY) + ", PlayerPoints: " + this.eco.isAvailable(Currency.NEPTUNS));
   }

   private String c(String s) {
      return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s);
   }

   private String msg(String s) {
      return this.c(this.getConfig().getString("prefix", "&8[&f&lNeptun AH&8] &f") + s);
   }

   private void say(CommandSender s, String t) {
      s.sendMessage(this.msg(t));
   }

   @Override
   public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
      if (sender instanceof Player p) {
         if (args.length == 0) {
            this.page.put(p.getUniqueId(), 0);
            this.open(p);
            return true;
         } else if (args[0].equalsIgnoreCase("history")) {
            this.openHistory(p, 0);
            return true;
         } else if (args[0].equalsIgnoreCase("sell")) {
            if (args.length < 3) {
               this.say(p, "&fVerwendung: &8/ah sell <preis> <money|neptuns>");
               return true;
            } else {
               double price;
               try {
                  price = Double.parseDouble(args[1]);
               } catch (NumberFormatException var15) {
                  this.say(p, "&cUng\u00fcltiger Preis.");
                  return true;
               }

               if (Double.isFinite(price) && !(price <= 0.0)) {
                  String currency = args[2].toLowerCase(Locale.ROOT);
                  if (!currency.equals("money") && !currency.equals("neptuns") && !currency.equals("points")) {
                     this.say(p, "&cW\u00e4hrung: money oder neptuns.");
                     return true;
                  } else {
                     if (currency.equals("points")) {
                        currency = "neptuns";
                     }

                     ItemStack hand = p.getInventory().getItemInMainHand();
                     if (hand.getType().isAir()) {
                        this.say(p, "&cHalte das Item in der Hand, das du verkaufen m\u00f6chtest.");
                        return true;
                     } else {
                        int limit = this.limit(p);
                        long active = this.listings.values().stream().filter(l -> l.seller.equals(p.getUniqueId())).count();
                        if (active >= limit) {
                           this.say(p, this.getConfig().getString("messages.list-full", "&cLimit erreicht.").replace("%limit", String.valueOf(limit)));
                           return true;
                        } else {
                           if (hand.getType().name().endsWith("SHULKER_BOX") && !this.hasShulkerContents(hand)) {
                           }

                           ItemStack listed = hand.clone();
                           p.getInventory().setItemInMainHand(null);
                           int id = this.listings.keySet().stream().mapToInt(Integer::intValue).max().orElse(0) + 1;
                           this.listings.put(id, new NeptunAH.Listing(id, p.getUniqueId(), p.getName(), listed, price, currency, System.currentTimeMillis()));
                           this.saveListings();
                           this.record(p.getUniqueId(), p.getName(), p.getUniqueId(), p.getName(), "LISTED", listed, price, currency, id);
                           this.say(
                              p,
                              "&fAngebot erstellt: &8&l"
                                 + listed.getAmount()
                                 + "x "
                                 + this.pretty(listed)
                                 + " &ff\u00fcr &8&l"
                                 + this.fmt(price)
                                 + " "
                                 + currency
                                 + "&f."
                           );
                           return true;
                        }
                     }
                  }
               } else {
                  this.say(p, "&cDer Preis muss gr\u00f6\u00dfer als 0 sein.");
                  return true;
               }
            }
         } else {
            this.say(p, "&f/ah &8| &f/ah sell <preis> <money|neptuns> &8| &f/ah history");
            return true;
         }
      } else {
         this.say(sender, "&cNur Spieler k\u00f6nnen das nutzen.");
         return true;
      }
   }

   private int limit(Player p) {
      String[] ranks = new String[]{"neptun", "lunar", "astro", "astat", "titan", "platin", "member"};

      for (String r : ranks) {
         if (p.hasPermission("neptunah.limit." + r)) {
            return this.getConfig().getInt("limits." + r, 3);
         }
      }

      return 3;
   }

   private void open(Player p) {
      int pg = Math.max(0, this.page.getOrDefault(p.getUniqueId(), 0));
      int size = 54;
      Inventory inv = Bukkit.createInventory(null, size, this.c(this.getConfig().getString("menu.title", "&8&lNeptun AH")) + " &8(" + (pg + 1) + ")");
      String query = this.search.getOrDefault(p.getUniqueId(), "");
      List<NeptunAH.Listing> visible = this.listings
         .values()
         .stream()
         .filter(
            lx -> query.isBlank()
               || this.pretty(lx.item).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))
               || lx.item.getType().name().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))
         )
         .sorted(Comparator.comparingLong(lx -> -lx.created))
         .toList();
      int start = pg * 45;

      for (int i = start; i < Math.min(visible.size(), start + 45); i++) {
         NeptunAH.Listing l = visible.get(i);
         ItemStack icon = l.item.clone();
         ItemMeta meta = icon.getItemMeta();
         List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
         lore.add(this.c("&8&m----------------"));
         lore.add(this.c("&fPreis: &8&l" + this.fmt(l.price) + " " + l.currency));
         lore.add(this.c("&fVerk\u00e4ufer: &8" + l.sellerName));
         lore.add(this.c("&7Klicken zum Kaufen"));
         if (this.isShulker(icon)) {
            lore.add(this.c("&eRechtsklick: Inhalt ansehen"));
         }

         meta.setLore(lore);
         meta.getPersistentDataContainer().set(this.listingKey, PersistentDataType.INTEGER, l.id);
         icon.setItemMeta(meta);
         inv.setItem(i - start, icon);
      }

      inv.setItem(
         45, this.named(Material.COMPASS, "&f&lSuchen", "&8Klicken und Suchbegriff eingeben", "&8Aktuell: " + (query.isBlank() ? "alle Items" : query))
      );
      inv.setItem(48, this.named(Material.ARROW, "&f&lVorherige Seite"));
      inv.setItem(49, this.named(Material.WRITABLE_BOOK, "&f&lAH-History", "&8Deine K\u00e4ufe und Verk\u00e4ufe"));
      inv.setItem(50, this.named(Material.ARROW, "&f&lN\u00e4chste Seite"));
      inv.setItem(53, this.named(Material.BARRIER, "&8&lSchlie\u00dfen"));
      p.openInventory(inv);
   }

   private void openHistory(Player p, int pg) {
      Inventory inv = Bukkit.createInventory(null, 54, this.c("&8&lAH-History") + " &8(" + (pg + 1) + ")");
      List<String> keys = new ArrayList<>(this.history.getKeys(false));
      Collections.reverse(keys);
      int start = pg * 45;
      int slot = 0;

      for (int i = start; i < Math.min(keys.size(), start + 45); i++) {
         String k = keys.get(i);
         String base = k + ".";
         UUID buyerId = UUID.fromString(this.history.getString(base + "buyerUuid", p.getUniqueId().toString()));
         UUID sellerId = UUID.fromString(this.history.getString(base + "sellerUuid", p.getUniqueId().toString()));
         if (buyerId.equals(p.getUniqueId()) || sellerId.equals(p.getUniqueId())) {
            ItemStack it = this.history.getItemStack(base + "item");
            if (it == null) {
               it = new ItemStack(Material.PAPER);
            }

            ItemMeta m = it.getItemMeta();
            List<String> lore = m.hasLore() ? new ArrayList<>(m.getLore()) : new ArrayList<>();
            lore.add(this.c("&8Aktion: &f" + this.history.getString(base + "action", "UNKNOWN")));
            lore.add(this.c("&8Preis: &f" + this.fmt(this.history.getDouble(base + "price")) + " " + this.history.getString(base + "currency", "money")));
            lore.add(this.c("&8Von: &f" + this.history.getString(base + "sellerName", "?")));
            lore.add(this.c("&8An: &f" + this.history.getString(base + "buyerName", "?")));
            lore.add(this.c("&8Zeit: &f" + new Date(this.history.getLong(base + "time"))));
            m.setLore(lore);
            it.setItemMeta(m);
            inv.setItem(slot++, it);
            if (slot >= 45) {
               break;
            }
         }
      }

      inv.setItem(48, this.named(Material.ARROW, "&f&lVorherige Seite"));
      inv.setItem(50, this.named(Material.ARROW, "&f&lN\u00e4chste Seite"));
      inv.setItem(53, this.named(Material.BARRIER, "&8&lSchlie\u00dfen"));
      p.openInventory(inv);
   }

   private ItemStack named(Material material, String title, String... lore) {
      ItemStack i = new ItemStack(material);
      ItemMeta m = i.getItemMeta();
      m.setDisplayName(this.c(title));
      if (lore.length > 0) {
         m.setLore(Arrays.stream(lore).map(this::c).toList());
      }

      i.setItemMeta(m);
      return i;
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      if (e.getWhoClicked() instanceof Player p) {
         String title = e.getView().getTitle();
         if (title.startsWith(this.c(this.getConfig().getString("menu.title", "&8&lNeptun AH"))) || title.startsWith(this.c("&8&lAH-History"))) {
            e.setCancelled(true);
            if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) {
               return;
            }

            ItemStack item = e.getCurrentItem();
            if (item == null || item.getType().isAir()) {
               return;
            }

            int slot = e.getRawSlot();
            if (title.startsWith(this.c("&8&lAH-History"))) {
               if (slot == 53) {
                  p.closeInventory();
               } else if (slot == 48) {
                  this.openHistory(p, Math.max(0, this.page.getOrDefault(p.getUniqueId(), 0) - 1));
               } else if (slot == 50) {
                  this.openHistory(p, this.page.getOrDefault(p.getUniqueId(), 0) + 1);
               }

               return;
            }

            if (slot == 45) {
               p.closeInventory();
               this.awaitingSearch.add(p.getUniqueId());
               p.sendMessage(this.msg("&fSchreibe deinen Suchbegriff in den Chat. Schreibe &8abbrechen &fum abzubrechen."));
               return;
            }

            if (slot == 48) {
               this.page.put(p.getUniqueId(), Math.max(0, this.page.getOrDefault(p.getUniqueId(), 0) - 1));
               this.open(p);
               return;
            }

            if (slot == 49) {
               this.openHistory(p, 0);
               return;
            }

            if (slot == 50) {
               this.page.put(p.getUniqueId(), this.page.getOrDefault(p.getUniqueId(), 0) + 1);
               this.open(p);
               return;
            }

            if (slot == 53) {
               p.closeInventory();
               return;
            }

            if (!item.hasItemMeta()) {
               return;
            }

            Integer id = (Integer)item.getItemMeta().getPersistentDataContainer().get(this.listingKey, PersistentDataType.INTEGER);
            if (id == null) {
               return;
            }

            NeptunAH.Listing l = this.listings.get(id);
            if (l == null) {
               this.say(p, "&cDieses Angebot ist nicht mehr verf\u00fcgbar.");
               this.open(p);
               return;
            }

            if (this.isShulker(l.item) && e.isRightClick()) {
               this.openShulker(p, l.item);
               return;
            }

            this.buy(p, l);
         }
      }
   }

   private void buy(Player buyer, NeptunAH.Listing l) {
      if (buyer.getUniqueId().equals(l.seller)) {
         this.say(buyer, "&cDu kannst dein eigenes Angebot nicht kaufen.");
      } else {
         Currency cur = Currency.parse(l.currency);
         if (cur == null) {
            this.say(buyer, "&cUnbekannte W\u00e4hrung.");
         } else {
            double cost = cur == Currency.MONEY ? l.price : Math.ceil(l.price);
            if (!this.eco.isAvailable(cur)) {
               this.say(buyer, cur == Currency.MONEY ? "&cVault/Economy ist nicht verf\u00fcgbar." : "&cPlayerPoints ist nicht verf\u00fcgbar.");
            } else if (!this.eco.has(buyer, cur, cost)) {
               this.say(buyer, this.getConfig().getString(cur == Currency.MONEY ? "messages.no-money" : "messages.no-neptuns", "&cZu wenig Guthaben."));
            } else {
               boolean paid = this.eco.withdraw(buyer, cur, cost);
               if (!paid) {
                  this.say(buyer, "&cZahlung fehlgeschlagen.");
               } else if (!this.listings.containsKey(l.id)) {
                  this.refund(buyer, l);
                  this.say(buyer, "&cAngebot nicht mehr verf\u00fcgbar; Erstattung versucht.");
               } else {
                  Map<Integer, ItemStack> overflow = buyer.getInventory().addItem(new ItemStack[]{l.item.clone()});
                  overflow.values().forEach(it -> buyer.getWorld().dropItemNaturally(buyer.getLocation(), it));
                  this.listings.remove(l.id);
                  this.saveListings();
                  if (l.currency.equals("money")) {
                     this.eco.deposit(Bukkit.getOfflinePlayer(l.seller), Currency.MONEY, l.price);
                  } else {
                     this.eco.deposit(Bukkit.getOfflinePlayer(l.seller), Currency.NEPTUNS, Math.floor(l.price));
                  }

                  this.record(buyer.getUniqueId(), buyer.getName(), l.seller, l.sellerName, "BOUGHT", l.item, l.price, l.currency, l.id);
                  this.say(buyer, "&fGekauft f\u00fcr &8&l" + this.fmt(l.price) + " " + l.currency + "&f.");
                  Player seller = Bukkit.getPlayer(l.seller);
                  if (seller != null) {
                     this.say(seller, "&fDein Angebot wurde von &8&l" + buyer.getName() + " &fgekauft.");
                  }

                  buyer.closeInventory();
               }
            }
         }
      }
   }

   private void refund(Player p, NeptunAH.Listing l) {
      if (l.currency.equals("money")) {
         this.eco.deposit(p, Currency.MONEY, l.price);
      } else {
         this.eco.deposit(p, Currency.NEPTUNS, Math.ceil(l.price));
      }
   }

   private boolean isShulker(ItemStack i) {
      return i.getType().name().endsWith("SHULKER_BOX");
   }

   private boolean hasShulkerContents(ItemStack i) {
      return !(i.getItemMeta() instanceof BlockStateMeta meta)
         ? false
         : meta.getBlockState() instanceof ShulkerBox box && Arrays.stream(box.getInventory().getContents()).anyMatch(x -> x != null && !x.getType().isAir());
   }

   private void openShulker(Player p, ItemStack item) {
      if (item.getItemMeta() instanceof BlockStateMeta meta && meta.getBlockState() instanceof ShulkerBox box) {
         Inventory var9 = Bukkit.createInventory(null, 27, this.c("&8&lShulker-Inhalt"));
         ItemStack[] contents = box.getInventory().getContents();

         for (int i = 0; i < Math.min(27, contents.length); i++) {
            if (contents[i] != null) {
               var9.setItem(i, contents[i].clone());
            }
         }

         p.openInventory(var9);
      } else {
         this.say(p, "&cInhalt kann nicht angezeigt werden.");
      }
   }

   @EventHandler
   public void onChat(AsyncPlayerChatEvent e) {
      if (this.awaitingSearch.remove(e.getPlayer().getUniqueId())) {
         e.setCancelled(true);
         String text = e.getMessage().trim();
         Bukkit.getScheduler().runTask(this.host(), () -> {
            if (text.equalsIgnoreCase("abbrechen")) {
               this.say(e.getPlayer(), "&cSuche abgebrochen.");
            } else {
               this.search.put(e.getPlayer().getUniqueId(), text);
               this.page.put(e.getPlayer().getUniqueId(), 0);
               this.say(e.getPlayer(), "&fSuche: &8&l" + text);
               this.open(e.getPlayer());
            }
         });
      }
   }

   private void record(UUID buyer, String buyerName, UUID seller, String sellerName, String action, ItemStack item, double price, String currency, int id) {
      String key = System.currentTimeMillis() + "-" + UUID.randomUUID();
      String b = key + ".";
      this.history.set(b + "buyerUuid", buyer.toString());
      this.history.set(b + "buyerName", buyerName);
      this.history.set(b + "sellerUuid", seller.toString());
      this.history.set(b + "sellerName", sellerName);
      this.history.set(b + "action", action);
      this.history.set(b + "item", item);
      this.history.set(b + "price", price);
      this.history.set(b + "currency", currency);
      this.history.set(b + "listingId", id);
      this.history.set(b + "time", System.currentTimeMillis());

      try {
         this.history.save(this.historyFile);
      } catch (IOException var14) {
         this.getLogger().warning("History save failed: " + var14.getMessage());
      }
   }

   private String pretty(ItemStack i) {
      ItemMeta m = i.getItemMeta();
      if (m != null && m.hasDisplayName()) {
         return ChatColor.stripColor(m.getDisplayName());
      } else {
         String n = i.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
         return Arrays.stream(n.split(" "))
            .map(s -> (String)(s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1)))
            .reduce((a, b) -> a + " " + b)
            .orElse(n);
      }
   }

   private String fmt(double d) {
      return String.format(Locale.US, "%.2f", d).replaceAll("\\.?0+$", "");
   }

   private void loadListings() {
      YamlConfiguration cfg = YamlConfiguration.loadConfiguration(this.listingsFile);

      for (String key : cfg.getKeys(false)) {
         ConfigurationSection s = cfg.getConfigurationSection(key);
         if (s != null) {
            try {
               int id = Integer.parseInt(key);
               UUID seller = UUID.fromString(s.getString("seller"));
               ItemStack item = s.getItemStack("item");
               if (item != null) {
                  this.listings
                     .put(
                        id,
                        new NeptunAH.Listing(
                           id,
                           seller,
                           s.getString("seller-name", "Unknown"),
                           item,
                           s.getDouble("price"),
                           s.getString("currency", "money"),
                           s.getLong("created")
                        )
                     );
               }
            } catch (Exception var8) {
               this.getLogger().warning("Skipping invalid listing " + key);
            }
         }
      }
   }

   private void saveListings() {
      YamlConfiguration cfg = new YamlConfiguration();

      for (NeptunAH.Listing l : this.listings.values()) {
         String b = l.id + ".";
         cfg.set(b + "seller", l.seller.toString());
         cfg.set(b + "seller-name", l.sellerName);
         cfg.set(b + "item", l.item);
         cfg.set(b + "price", l.price);
         cfg.set(b + "currency", l.currency);
         cfg.set(b + "created", l.created);
      }

      try {
         cfg.save(this.listingsFile);
      } catch (IOException var5) {
         this.getLogger().severe("Could not save listings: " + var5.getMessage());
      }
   }

   private record Listing(int id, UUID seller, String sellerName, ItemStack item, double price, String currency, long created) {
   }
}
