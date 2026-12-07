package de.neptun.trade;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import de.neptun.worth.Currency;
import de.neptun.worth.EconomyBridge;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;

public final class NeptunTrade extends Module implements Listener, TabCompleter {
   private final EconomyBridge eco = new EconomyBridge();
   private final Map<UUID, UUID> requests = new HashMap<>();
   private final Map<UUID, NeptunTrade.Trade> trades = new HashMap<>();
   private final Map<UUID, String> inputMode = new ConcurrentHashMap<>();
   private final Map<UUID, Long> lastRequest = new HashMap<>();
   private final Set<UUID> previewing = new HashSet<>();
   private String prefix;

   public NeptunTrade(NeptunCore host) {
      super(host, "trade");
   }

   @Override
   public String[] commands() {
      return new String[]{"trade"};
   }

   @Override
   public String legacyFolder() {
      return "NeptunTrade";
   }

   @Override
   public void onReload() {
      this.reloadConfig();
      this.prefix = this.color(this.getConfig().getString("messages.prefix", "&8[&fNeptun&8] "));
   }

   @Override
   public void onEnable() {
      this.saveDefaultConfig();
      this.prefix = this.color(this.getConfig().getString("messages.prefix", "&8[&fNeptun&8] "));
      this.getServer().getPluginManager().registerEvents(this, this.host());
      this.getLogger()
         .info("[trade] Trade aktiv. Vault: " + this.eco.isAvailable(Currency.MONEY) + ", PlayerPoints: " + this.eco.isAvailable(Currency.NEPTUNS));
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player p) {
         if (!p.hasPermission("neptuntrade.use")) {
            this.msg(p, "&8You do not have permission.");
            return true;
         } else if (args.length == 0) {
            this.msg(p, "&fUse &8/trade <player> &for sneak and right-click a player. &8/trade accept &fto accept.");
            return true;
         } else {
            String var6 = args[0].toLowerCase(Locale.ROOT);
            switch (var6) {
               case "accept":
                  this.accept(p);
                  break;
               case "deny":
                  this.requests.remove(p.getUniqueId());
                  this.msg(p, "&8Trade request denied.");
                  break;
               case "cancel":
                  this.cancelFor(p, "&8Trade cancelled.");
                  break;
               case "money":
                  if (this.trades.containsKey(p.getUniqueId())) {
                     this.inputMode.put(p.getUniqueId(), "money");
                     this.msg(p, this.getConfig().getString("messages.enter-amount"));
                  } else {
                     this.msg(p, "&8You are not in a trade.");
                  }
                  break;
               case "neptuns":
               case "points":
                  if (this.trades.containsKey(p.getUniqueId())) {
                     this.inputMode.put(p.getUniqueId(), "points");
                     this.msg(p, this.getConfig().getString("messages.enter-amount"));
                  } else {
                     this.msg(p, "&8You are not in a trade.");
                  }
                  break;
               default:
                  Player target = Bukkit.getPlayerExact(args[0]);
                  if (target == null) {
                     this.msg(p, "&fUsage: &8/trade <player>&f, &8/trade accept&f, &8/trade deny&f, &8/trade cancel&f, &8/trade money&f, &8/trade neptuns");
                     return true;
                  }

                  this.sendRequest(p, target);
            }

            return true;
         }
      } else {
         sender.sendMessage("Players only.");
         return true;
      }
   }

   @EventHandler
   public void onInteract(PlayerInteractEntityEvent e) {
      if (e.getRightClicked() instanceof Player target && e.getPlayer().isSneaking()) {
         e.setCancelled(true);
         this.sendRequest(e.getPlayer(), target);
      }
   }

   private void sendRequest(Player sender, Player target) {
      if (sender.equals(target)) {
         this.msg(sender, "&8You cannot trade with yourself.");
      } else if (!sender.hasPermission("neptuntrade.use")) {
         this.msg(sender, "&8You do not have permission.");
      } else if (!this.trades.containsKey(sender.getUniqueId()) && !this.trades.containsKey(target.getUniqueId())) {
         long now = System.currentTimeMillis();
         if (now - this.lastRequest.getOrDefault(sender.getUniqueId(), 0L) >= 1000L) {
            this.lastRequest.put(sender.getUniqueId(), now);
            this.requests.put(target.getUniqueId(), sender.getUniqueId());
            this.msg(sender, this.getConfig().getString("messages.request-sent").replace("%player%", target.getName()));
            this.msg(target, this.getConfig().getString("messages.request-received").replace("%player%", sender.getName()));
            target.sendMessage(
               ((TextComponent)Component.text("   [Annehmen]", NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/trade accept")))
                  .append(Component.text("  [Ablehnen]", NamedTextColor.RED).clickEvent(ClickEvent.runCommand("/trade deny")))
            );
            int expiry = Math.max(5, this.getConfig().getInt("settings.request-expire-seconds", 30));
            Bukkit.getScheduler().runTaskLater(this.host(), () -> {
               if (Objects.equals(this.requests.get(target.getUniqueId()), sender.getUniqueId())) {
                  this.requests.remove(target.getUniqueId());
                  this.msg(target, this.getConfig().getString("messages.request-expired"));
               }
            }, expiry * 20L);
         }
      } else {
         this.msg(sender, this.getConfig().getString("messages.busy"));
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1) {
         return Collections.emptyList();
      } else {
         String t = args[0].toLowerCase(Locale.ROOT);
         List<String> out = new ArrayList<>();

         for (String o : List.of("accept", "deny", "cancel", "money", "neptuns")) {
            if (o.startsWith(t)) {
               out.add(o);
            }
         }

         for (Player pl : Bukkit.getOnlinePlayers()) {
            if (!pl.equals(sender) && pl.getName().toLowerCase(Locale.ROOT).startsWith(t)) {
               out.add(pl.getName());
            }
         }

         return out;
      }
   }

   private void accept(Player receiver) {
      UUID fromId = this.requests.remove(receiver.getUniqueId());
      if (fromId == null) {
         this.msg(receiver, this.getConfig().getString("messages.no-request"));
      } else {
         Player other = Bukkit.getPlayer(fromId);
         if (other != null && other.isOnline()) {
            if (!this.trades.containsKey(receiver.getUniqueId()) && !this.trades.containsKey(other.getUniqueId())) {
               NeptunTrade.Trade trade = new NeptunTrade.Trade(other.getUniqueId(), receiver.getUniqueId());
               this.trades.put(other.getUniqueId(), trade);
               this.trades.put(receiver.getUniqueId(), trade);
               this.openTrade(other, trade);
               this.openTrade(receiver, trade);
               this.msg(other, this.getConfig().getString("messages.trade-started").replace("%player%", receiver.getName()));
               this.msg(receiver, this.getConfig().getString("messages.trade-started").replace("%player%", other.getName()));
            } else {
               this.msg(receiver, this.getConfig().getString("messages.busy"));
            }
         } else {
            this.msg(receiver, "&8That player is no longer online.");
         }
      }
   }

   private void openTrade(Player p, NeptunTrade.Trade t) {
      Inventory inv = Bukkit.createInventory(null, 54, this.color("&8Trade &f| &8" + this.name(t.other(p))));
      t.inventories.put(p.getUniqueId(), inv);
      this.render(p, t);
      p.openInventory(inv);
   }

   private void render(Player p, NeptunTrade.Trade t) {
      Inventory inv = t.inventories.get(p.getUniqueId());
      if (inv != null) {
         UUID otherId = t.other(p);

         for (int i = 24; i <= 44; i++) {
            inv.setItem(i, null);
         }

         Inventory otherInv = t.inventories.get(otherId);
         if (otherInv != null) {
            for (int i = 0; i <= 20; i++) {
               ItemStack it = otherInv.getItem(i);
               inv.setItem(i + 24, it == null ? null : it.clone());
            }
         }

         inv.setItem(
            21,
            this.button(
               Material.GOLD_INGOT, "&fMoney: &8" + this.money(t.money.getOrDefault(p.getUniqueId(), 0.0)), "&8Click to set money offer", "&8Use /trade money"
            )
         );
         inv.setItem(
            22,
            this.button(
               Material.PRISMARINE_CRYSTALS,
               "&fNeptuns: &8" + t.points.getOrDefault(p.getUniqueId(), 0L),
               "&8Click to set Neptuns offer",
               "&8Use /trade neptuns"
            )
         );
         inv.setItem(
            23,
            this.button(
               t.confirmed.contains(p.getUniqueId()) ? Material.LIME_DYE : Material.GRAY_DYE,
               t.confirmed.contains(p.getUniqueId()) ? "&fConfirmed" : "&8Confirm Trade",
               "&8Both players must confirm"
            )
         );
         inv.setItem(45, this.button(Material.PAPER, "&fYour Offer", "&8Place items in slots 1-21"));
         inv.setItem(46, this.button(Material.PLAYER_HEAD, "&fTrading with &8" + this.name(otherId)));
         inv.setItem(49, this.button(Material.BARRIER, "&8Cancel Trade"));
         inv.setItem(50, this.button(Material.CLOCK, t.countdownRunning ? "&fCompleting in &8" + t.countdown : "&8Waiting for confirmation"));
      }
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      if (e.getWhoClicked() instanceof Player p) {
         String title = e.getView().getTitle();
         if (title.startsWith(this.color("&8Shulker Contents"))) {
            e.setCancelled(true);
         } else {
            NeptunTrade.Trade t = this.trades.get(p.getUniqueId());
            if (t != null && t.inventories.get(p.getUniqueId()) == e.getView().getTopInventory()) {
               int slot = e.getRawSlot();
               if (slot >= 0) {
                  if (slot < 54) {
                     e.setCancelled(true);
                     if (slot >= 24 && slot <= 44) {
                        ItemStack item = e.getCurrentItem();
                        if (e.getClick() == ClickType.RIGHT && this.isShulker(item)) {
                           this.showShulker(p, item);
                        }
                     } else if (slot >= 0 && slot <= 20) {
                        if (!t.countdownRunning) {
                           e.setCancelled(false);
                           Bukkit.getScheduler().runTask(this.host(), () -> this.changed(t));
                        }
                     } else {
                        if (slot == 21) {
                           this.inputMode.put(p.getUniqueId(), "money");
                           this.msg(p, this.getConfig().getString("messages.enter-amount"));
                           p.closeInventory();
                        } else if (slot == 22) {
                           this.inputMode.put(p.getUniqueId(), "points");
                           this.msg(p, this.getConfig().getString("messages.enter-amount"));
                           p.closeInventory();
                        } else if (slot == 23) {
                           this.toggleConfirm(p, t);
                        } else if (slot == 49) {
                           this.cancelTrade(t, "&8Trade cancelled.");
                        }
                     }
                  } else if (t.countdownRunning) {
                     e.setCancelled(true);
                  } else {
                     Bukkit.getScheduler().runTask(this.host(), () -> this.changed(t));
                  }
               }
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent e) {
      if (e.getWhoClicked() instanceof Player p) {
         NeptunTrade.Trade t = this.trades.get(p.getUniqueId());
         if (t != null && t.inventories.get(p.getUniqueId()) == e.getView().getTopInventory()) {
            if (!t.countdownRunning && !e.getRawSlots().stream().anyMatch(s -> s < 54 && (s < 0 || s > 20))) {
               Bukkit.getScheduler().runTask(this.host(), () -> this.changed(t));
            } else {
               e.setCancelled(true);
            }
         }
      }
   }

   private void changed(NeptunTrade.Trade t) {
      if (!t.finished) {
         boolean wasConfirmed = !t.confirmed.isEmpty() || t.countdownRunning;
         t.confirmed.clear();
         t.countdownRunning = false;
         t.countdown = 0;

         for (UUID id : List.of(t.a, t.b)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
               this.render(p, t);
               if (wasConfirmed) {
                  this.msg(p, this.getConfig().getString("messages.offer-changed"));
               }
            }
         }
      }
   }

   private void toggleConfirm(Player p, NeptunTrade.Trade t) {
      if (t.countdownRunning) {
         this.msg(p, "&8The trade is already completing.");
      } else {
         if (t.confirmed.contains(p.getUniqueId())) {
            t.confirmed.remove(p.getUniqueId());
         } else {
            t.confirmed.add(p.getUniqueId());
         }

         for (UUID id : List.of(t.a, t.b)) {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null) {
               this.render(pl, t);
            }
         }

         if (t.confirmed.size() == 2) {
            if (!this.canAfford(t.a, t) || !this.canAfford(t.b, t)) {
               t.confirmed.clear();
               Player a = Bukkit.getPlayer(t.a);
               Player b = Bukkit.getPlayer(t.b);
               if (a != null) {
                  this.msg(a, "&8One player cannot afford their offer.");
               }

               if (b != null) {
                  this.msg(b, "&8One player cannot afford their offer.");
               }

               this.changed(t);
               return;
            }

            t.countdownRunning = true;
            t.countdown = Math.max(1, this.getConfig().getInt("settings.confirmation-countdown-seconds", 5));
            this.countdownTick(t);
         }
      }
   }

   private void countdownTick(NeptunTrade.Trade t) {
      if (!t.finished && t.countdownRunning) {
         if (t.countdown <= 0) {
            this.complete(t);
         } else {
            for (UUID id : List.of(t.a, t.b)) {
               Player p = Bukkit.getPlayer(id);
               if (p != null) {
                  this.render(p, t);
                  this.msg(p, this.getConfig().getString("messages.countdown").replace("%seconds%", String.valueOf(t.countdown)));
               }
            }

            t.countdown--;
            Bukkit.getScheduler().runTaskLater(this.host(), () -> this.countdownTick(t), 20L);
         }
      }
   }

   private boolean canAfford(UUID id, NeptunTrade.Trade t) {
      Player p = Bukkit.getPlayer(id);
      if (p == null) {
         return false;
      } else {
         double m = t.money.getOrDefault(id, 0.0);
         long pts = t.points.getOrDefault(id, 0L);
         return (m <= 0.0 || this.eco.has(p, Currency.MONEY, m)) && (pts <= 0L || this.eco.has(p, Currency.NEPTUNS, pts));
      }
   }

   private void complete(NeptunTrade.Trade t) {
      if (!t.finished) {
         Player a = Bukkit.getPlayer(t.a);
         Player b = Bukkit.getPlayer(t.b);
         if (a != null && b != null && this.canAfford(t.a, t) && this.canAfford(t.b, t)) {
            t.finished = true;
            double am = t.money.getOrDefault(t.a, 0.0);
            double bm = t.money.getOrDefault(t.b, 0.0);
            long ap = t.points.getOrDefault(t.a, 0L);
            long bp = t.points.getOrDefault(t.b, 0L);
            boolean wA = am <= 0.0 || this.eco.withdraw(a, Currency.MONEY, am);
            boolean wB = bm <= 0.0 || this.eco.withdraw(b, Currency.MONEY, bm);
            boolean pA = ap <= 0L || this.eco.withdraw(a, Currency.NEPTUNS, ap);
            boolean pB = bp <= 0L || this.eco.withdraw(b, Currency.NEPTUNS, bp);
            if (wA && wB && pA && pB) {
               if (am > 0.0) {
                  this.eco.deposit(b, Currency.MONEY, am);
               }

               if (bm > 0.0) {
                  this.eco.deposit(a, Currency.MONEY, bm);
               }

               if (ap > 0L) {
                  this.eco.deposit(b, Currency.NEPTUNS, ap);
               }

               if (bp > 0L) {
                  this.eco.deposit(a, Currency.NEPTUNS, bp);
               }

               this.transferItems(t, a, b);
               this.transferItems(t, b, a);
               this.trades.remove(t.a);
               this.trades.remove(t.b);

               for (Player p : List.of(a, b)) {
                  p.closeInventory();
                  this.msg(p, this.getConfig().getString("messages.trade-complete"));
                  p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7F, 1.2F);
               }
            } else {
               if (wA && am > 0.0) {
                  this.eco.deposit(a, Currency.MONEY, am);
               }

               if (wB && bm > 0.0) {
                  this.eco.deposit(b, Currency.MONEY, bm);
               }

               if (pA && ap > 0L) {
                  this.eco.deposit(a, Currency.NEPTUNS, ap);
               }

               if (pB && bp > 0L) {
                  this.eco.deposit(b, Currency.NEPTUNS, bp);
               }

               t.finished = false;
               this.cancelTrade(t, "&8Currency transaction failed. Trade cancelled.");
            }
         } else {
            this.cancelTrade(t, "&8Trade cancelled because a player left or could not pay.");
         }
      }
   }

   private void transferItems(NeptunTrade.Trade t, Player from, Player to) {
      Inventory inv = t.inventories.get(from.getUniqueId());
      if (inv != null) {
         for (int i = 0; i <= 20; i++) {
            ItemStack it = inv.getItem(i);
            if (it != null && it.getType() != Material.AIR) {
               Map<Integer, ItemStack> leftovers = to.getInventory().addItem(new ItemStack[]{it.clone()});
               leftovers.values().forEach(left -> from.getWorld().dropItemNaturally(from.getLocation(), left));
               inv.setItem(i, null);
            }
         }
      }
   }

   private void cancelFor(Player p, String message) {
      NeptunTrade.Trade t = this.trades.get(p.getUniqueId());
      if (t != null) {
         this.cancelTrade(t, message);
      } else {
         this.msg(p, "&8You are not in a trade.");
      }
   }

   private void cancelTrade(NeptunTrade.Trade t, String message) {
      if (!t.finished) {
         t.finished = true;

         for (UUID id : List.of(t.a, t.b)) {
            Player p = Bukkit.getPlayer(id);
            Inventory inv = t.inventories.get(id);
            if (p != null) {
               if (inv != null) {
                  for (int i = 0; i <= 20; i++) {
                     ItemStack it = inv.getItem(i);
                     if (it != null && it.getType() != Material.AIR) {
                        Map<Integer, ItemStack> left = p.getInventory().addItem(new ItemStack[]{it.clone()});
                        left.values().forEach(x -> p.getWorld().dropItemNaturally(p.getLocation(), x));
                        inv.setItem(i, null);
                     }
                  }
               }

               p.closeInventory();
               this.msg(p, message);
            }

            this.trades.remove(id);
            this.inputMode.remove(id);
         }
      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent e) {
      if (e.getPlayer() instanceof Player p) {
         if (e.getView().getTitle().startsWith(this.color("&8Shulker Contents"))) {
            this.previewing.remove(p.getUniqueId());
            Bukkit.getScheduler().runTask(this.host(), () -> this.reopen(p));
         } else if (!this.previewing.contains(p.getUniqueId()) && !this.inputMode.containsKey(p.getUniqueId())) {
            NeptunTrade.Trade t = this.trades.get(p.getUniqueId());
            if (t != null && !t.finished && t.inventories.get(p.getUniqueId()) == e.getInventory()) {
               Bukkit.getScheduler().runTask(this.host(), () -> {
                  if (this.trades.get(p.getUniqueId()) == t && !t.finished) {
                     this.cancelTrade(t, "&8Trade cancelled because a trade window was closed.");
                  }
               });
            }
         }
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      Player p = e.getPlayer();
      this.requests.remove(p.getUniqueId());
      NeptunTrade.Trade t = this.trades.get(p.getUniqueId());
      if (t != null) {
         this.cancelTrade(t, this.getConfig().getString("messages.player-left"));
      }

      this.inputMode.remove(p.getUniqueId());
   }

   @EventHandler
   public void onChat(AsyncPlayerChatEvent e) {
      Player p = e.getPlayer();
      String mode = this.inputMode.get(p.getUniqueId());
      if (mode != null) {
         e.setCancelled(true);
         String text = e.getMessage().trim();
         Bukkit.getScheduler().runTask(this.host(), () -> {
            if (text.equalsIgnoreCase("cancel")) {
               this.inputMode.remove(p.getUniqueId());
               this.msg(p, "&8Cancelled.");
               this.reopen(p);
            } else {
               double amount;
               try {
                  amount = Double.parseDouble(text);
                  if (!Double.isFinite(amount) || amount < 0.0 || amount > 1.0E12) {
                     throw new NumberFormatException();
                  }
               } catch (NumberFormatException var7) {
                  this.msg(p, this.getConfig().getString("messages.invalid-amount"));
                  return;
               }

               NeptunTrade.Trade t = this.trades.get(p.getUniqueId());
               if (t == null) {
                  this.inputMode.remove(p.getUniqueId());
               } else {
                  if (mode.equals("money")) {
                     if (amount > 0.0 && !this.eco.isAvailable(Currency.MONEY)) {
                        this.msg(p, "&8Vault economy is not available.");
                        return;
                     }

                     t.money.put(p.getUniqueId(), amount);
                  } else {
                     if (amount != Math.floor(amount)) {
                        this.msg(p, "&8Neptuns must be a whole number.");
                        return;
                     }

                     if (amount > 0.0 && !this.eco.isAvailable(Currency.NEPTUNS)) {
                        this.msg(p, "&8PlayerPoints is not available.");
                        return;
                     }

                     t.points.put(p.getUniqueId(), (long)amount);
                  }

                  this.inputMode.remove(p.getUniqueId());
                  this.changed(t);
                  this.reopen(p);
               }
            }
         });
      }
   }

   private void reopen(Player p) {
      NeptunTrade.Trade t = this.trades.get(p.getUniqueId());
      if (t != null && !t.finished) {
         Inventory inv = t.inventories.get(p.getUniqueId());
         if (inv != null) {
            p.openInventory(inv);
         }
      }
   }

   private void showShulker(Player p, ItemStack item) {
      if (item.getItemMeta() instanceof BlockStateMeta meta && meta.getBlockState() instanceof ShulkerBox box) {
         Inventory var9 = Bukkit.createInventory(null, 27, this.color("&8Shulker Contents &f| &8Preview"));

         for (int i = 0; i < Math.min(27, box.getInventory().getSize()); i++) {
            ItemStack it = box.getInventory().getItem(i);
            if (it != null) {
               var9.setItem(i, it.clone());
            }
         }

         this.previewing.add(p.getUniqueId());
         p.openInventory(var9);
      }
   }

   private boolean isShulker(ItemStack it) {
      return it != null && it.getType().name().endsWith("SHULKER_BOX");
   }

   private ItemStack button(Material material, String name, String... lore) {
      ItemStack it = new ItemStack(material);
      ItemMeta meta = it.getItemMeta();
      meta.setDisplayName(this.color(name));
      if (lore.length > 0) {
         meta.setLore(Arrays.stream(lore).map(this::color).toList());
      }

      it.setItemMeta(meta);
      return it;
   }

   private String name(UUID id) {
      OfflinePlayer p = Bukkit.getOfflinePlayer(id);
      return p.getName() == null ? "Player" : p.getName();
   }

   private String money(double d) {
      return String.format(Locale.US, "%.2f", d);
   }

   private String color(String s) {
      return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s);
   }

   private void msg(Player p, String s) {
      p.sendMessage(this.prefix + this.color(s));
   }

   private static final class Trade {
      final UUID a;
      final UUID b;
      final Map<UUID, Inventory> inventories = new HashMap<>();
      final Map<UUID, Double> money = new HashMap<>();
      final Map<UUID, Long> points = new HashMap<>();
      final Set<UUID> confirmed = new HashSet<>();
      boolean countdownRunning;
      boolean finished;
      int countdown;

      Trade(UUID a, UUID b) {
         this.a = a;
         this.b = b;
      }

      UUID other(Player p) {
         return p.getUniqueId().equals(this.a) ? this.b : this.a;
      }
   }
}
