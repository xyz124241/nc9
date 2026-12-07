package de.neptun.social;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

public final class NeptunSocial extends Module implements Listener, TabExecutor {
   private File friendsFile;
   private File requestsFile;
   private File messagesFile;
   private File giftsFile;
   private File historyFile;
   private File settingsFile;
   private YamlConfiguration friends;
   private YamlConfiguration requests;
   private YamlConfiguration messages;
   private YamlConfiguration gifts;
   private YamlConfiguration history;
   private YamlConfiguration settings;
   private final Map<UUID, String> activeGiftTarget = new ConcurrentHashMap<>();
   private final Map<UUID, UUID> giftMenuOwners = new ConcurrentHashMap<>();
   private final Map<UUID, String> guiModes = new ConcurrentHashMap<>();
   private NamespacedKey actionKey;

   public NeptunSocial(NeptunCore host) {
      super(host, "social");
   }

   @Override
   public String[] commands() {
      return new String[]{"friends", "settings", "friendsread", "friendsgive"};
   }

   @Override
   public String legacyFolder() {
      return "NeptunSocial";
   }

   @Override
   public void onEnable() {
      this.saveDefaultConfig();
      this.friendsFile = this.file("friends.yml");
      this.requestsFile = this.file("requests.yml");
      this.messagesFile = this.file("messages.yml");
      this.giftsFile = this.file("gifts.yml");
      this.historyFile = this.file("gift-history.yml");
      this.settingsFile = this.file("settings.yml");
      this.friends = this.load(this.friendsFile);
      this.requests = this.load(this.requestsFile);
      this.messages = this.load(this.messagesFile);
      this.gifts = this.load(this.giftsFile);
      this.history = this.load(this.historyFile);
      this.settings = this.load(this.settingsFile);
      this.actionKey = new NamespacedKey(this.host(), "social_action");
      Bukkit.getPluginManager().registerEvents(this, this.host());

      for (String cmd : List.of("friends", "settings", "friendsread", "friendsgive")) {
         Objects.requireNonNull(this.getCommand(cmd)).setExecutor(this);
         Objects.requireNonNull(this.getCommand(cmd)).setTabCompleter(this);
      }

      this.getLogger().info("NeptunSocial enabled.");
   }

   private File file(String name) {
      File f = new File(this.getDataFolder(), name);
      if (!this.getDataFolder().exists()) {
         this.getDataFolder().mkdirs();
      }

      return f;
   }

   private YamlConfiguration load(File f) {
      return YamlConfiguration.loadConfiguration(f);
   }

   private void save(YamlConfiguration y, File f) {
      try {
         y.save(f);
      } catch (IOException var4) {
         this.getLogger().severe("Could not save " + f.getName() + ": " + var4.getMessage());
      }
   }

   private String color(String s) {
      return ChatColor.translateAlternateColorCodes('&', s);
   }

   private String prefix() {
      return this.color(this.getConfig().getString("messages.prefix", "&8[&fNeptun&8] "));
   }

   private void msg(CommandSender s, String m) {
      s.sendMessage(this.prefix() + this.color(m));
   }

   private String key(UUID u) {
      return u.toString();
   }

   private String playerName(UUID u) {
      OfflinePlayer p = Bukkit.getOfflinePlayer(u);
      return p.getName() == null ? u.toString().substring(0, 8) : p.getName();
   }

   private List<String> list(YamlConfiguration y, String path) {
      return y.getStringList(path);
   }

   private boolean areFriends(UUID a, UUID b) {
      return this.list(this.friends, this.key(a)).contains(this.key(b));
   }

   private void addFriend(UUID a, UUID b) {
      List<String> al = new ArrayList<>(this.list(this.friends, this.key(a)));
      if (!al.contains(this.key(b))) {
         al.add(this.key(b));
      }

      this.friends.set(this.key(a), al);
      List<String> bl = new ArrayList<>(this.list(this.friends, this.key(b)));
      if (!bl.contains(this.key(a))) {
         bl.add(this.key(a));
      }

      this.friends.set(this.key(b), bl);
      this.save(this.friends, this.friendsFile);
   }

   private void removeFriend(UUID a, UUID b) {
      List<String> al = new ArrayList<>(this.list(this.friends, this.key(a)));
      al.remove(this.key(b));
      this.friends.set(this.key(a), al);
      List<String> bl = new ArrayList<>(this.list(this.friends, this.key(b)));
      bl.remove(this.key(a));
      this.friends.set(this.key(b), bl);
      this.save(this.friends, this.friendsFile);
   }

   public boolean itemDisplay(UUID u) {
      return this.setting(u, "item-display");
   }

   private boolean setting(UUID u, String s) {
      return this.settings.getBoolean(this.key(u) + "." + s, this.getConfig().getBoolean("settings-defaults." + s, true));
   }

   private void toggleSetting(Player p, String s) {
      this.settings.set(this.key(p.getUniqueId()) + "." + s, !this.setting(p.getUniqueId(), s));
      this.save(this.settings, this.settingsFile);
      this.openSettings(p);
   }

   private ItemStack item(Material mat, String name, String action, String... lore) {
      ItemStack i = new ItemStack(mat);
      ItemMeta m = i.getItemMeta();
      m.setDisplayName(this.color(name));
      if (lore.length > 0) {
         m.setLore(Arrays.stream(lore).map(this::color).toList());
      }

      if (action != null) {
         m.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, action);
      }

      i.setItemMeta(m);
      return i;
   }

   private String action(ItemStack i) {
      return i != null && i.hasItemMeta() ? (String)i.getItemMeta().getPersistentDataContainer().get(this.actionKey, PersistentDataType.STRING) : null;
   }

   private void openFriends(Player p, String search) {
      List<UUID> ids = this.list(this.friends, this.key(p.getUniqueId())).stream().map(s -> {
         try {
            return UUID.fromString(s);
         } catch (Exception var2x) {
            return null;
         }
      }).filter(Objects::nonNull).filter(u -> search == null || this.playerName(u).toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))).toList();
      Inventory inv = Bukkit.createInventory(null, 54, this.color("&8Friends"));
      int slot = 0;

      for (UUID id : ids) {
         if (slot >= 45) {
            break;
         }

         Player online = Bukkit.getPlayer(id);
         ItemStack head = new ItemStack(Material.PLAYER_HEAD);
         SkullMeta meta = (SkullMeta)head.getItemMeta();
         meta.setOwningPlayer(Bukkit.getOfflinePlayer(id));
         meta.setDisplayName(this.color((online != null ? "&f" : "&8") + this.playerName(id)));
         meta.setLore(List.of(this.color("&8Right-click to manage"), this.color(online != null ? "&fOnline" : "&8Offline")));
         meta.getPersistentDataContainer().set(this.actionKey, PersistentDataType.STRING, "friend:" + id);
         head.setItemMeta(meta);
         inv.setItem(slot++, head);
      }

      inv.setItem(45, this.item(Material.COMPASS, "&fSearch friends", "search", "&8Click to search by name"));
      inv.setItem(49, this.item(Material.WRITABLE_BOOK, "&fSettings", "settings", "&8Personal preferences"));
      inv.setItem(53, this.item(Material.BARRIER, "&8Close", "close"));
      p.openInventory(inv);
      this.guiModes.put(p.getUniqueId(), "friends");
   }

   private void openFriendManage(Player p, UUID friend) {
      Inventory inv = Bukkit.createInventory(null, 27, this.color("&8Friend: &f" + this.playerName(friend)));
      inv.setItem(11, this.item(Material.BOOK, "&fRead saved messages", "read:" + friend, "&8View messages saved from this friend"));
      inv.setItem(13, this.item(Material.NETHER_STAR, "&fToggle priority", "priority:" + friend, "&8Prioritised friends appear first"));
      inv.setItem(15, this.item(Material.RED_DYE, "&8Remove friend", "remove:" + friend, "&8Remove this player from your friends"));
      inv.setItem(22, this.item(Material.ARROW, "&fBack", "back", "&8Return to friends"));
      p.openInventory(inv);
      this.guiModes.put(p.getUniqueId(), "friendmanage:" + friend);
   }

   private void openSettings(Player p) {
      Inventory inv = Bukkit.createInventory(null, 27, this.color("&8Settings"));
      String[] ids = new String[]{"join-message", "leave-message", "payments", "tpa", "chat-messages", "friend-messages", "friend-gifts", "item-display"};
      String[] labels = new String[]{
         "Join messages", "Leave messages", "Payments", "TPA requests", "Chat messages", "Friend messages", "Friend gifts", "Item display"
      };
      Material[] mats = new Material[]{
         Material.OAK_DOOR,
         Material.IRON_DOOR,
         Material.GOLD_INGOT,
         Material.ENDER_PEARL,
         Material.PAPER,
         Material.WRITABLE_BOOK,
         Material.CHEST,
         Material.ITEM_FRAME
      };

      for (int n = 0; n < ids.length; n++) {
         String id = ids[n];
         boolean on = this.setting(p.getUniqueId(), id);
         inv.setItem(
            n, this.item(mats[n], (on ? "&f" : "&8") + labels[n], "toggle:" + id, "&8Status: " + (on ? "&fEnabled" : "&8Disabled"), "&8Click to toggle")
         );
      }

      inv.setItem(22, this.item(Material.ARROW, "&fBack", "back", "&8Return to friends"));
      p.openInventory(inv);
      this.guiModes.put(p.getUniqueId(), "settings");
   }

   private void openGiftDeposit(Player sender, String targetName) {
      Player target = Bukkit.getPlayerExact(targetName);
      if (target == null) {
         this.msg(sender, "&8That player must be online to receive a gift.");
      } else if (!this.areFriends(sender.getUniqueId(), target.getUniqueId())) {
         this.msg(sender, "&8You can only send gifts to friends.");
      } else {
         Inventory inv = Bukkit.createInventory(null, 27, this.color("&8Gift for &f" + target.getName()));
         inv.setItem(22, this.item(Material.LIME_DYE, "&fSend gift", "gift-send:" + target.getUniqueId(), "&8Confirm to send all items in this menu"));
         this.activeGiftTarget.put(sender.getUniqueId(), targetName);
         sender.openInventory(inv);
         this.guiModes.put(sender.getUniqueId(), "giftdeposit");
      }
   }

   private void openGiftInbox(Player p, boolean historyView) {
      String path = this.key(p.getUniqueId());
      Inventory inv = Bukkit.createInventory(null, 54, this.color(historyView ? "&8Gift History" : "&8Gift Inbox"));
      List<Map<?, ?>> entries = this.gifts.getMapList(path);
      if (historyView) {
         entries = this.history.getMapList(path);
      }

      int slot = 0;

      for (Map<?, ?> entry : entries) {
         if (slot >= 45) {
            break;
         }

         if (entry.get("item") instanceof ItemStack stack) {
            ItemStack shown = stack.clone();
            ItemMeta m = shown.getItemMeta();
            List<String> lore = m.hasLore() ? new ArrayList<>(m.getLore()) : new ArrayList<>();
            lore.add(this.color("&8From: &f" + (entry.containsKey("from") ? entry.get("from") : "Unknown")));
            if (historyView) {
               lore.add(this.color("&8Already claimed"));
            } else {
               lore.add(this.color("&fClick to claim"));
            }

            m.setLore(lore);
            shown.setItemMeta(m);
            shown.setAmount(Math.max(1, Math.min(64, shown.getAmount())));
            inv.setItem(slot, shown);
            slot++;
         }
      }

      inv.setItem(49, this.item(Material.ARROW, "&fBack", "back", "&8Return to friends"));
      p.openInventory(inv);
      this.guiModes.put(p.getUniqueId(), historyView ? "gifthistory" : "giftinbox");
   }

   private void saveMessage(UUID receiver, UUID sender, String text) {
      String path = this.key(receiver);
      List<String> l = new ArrayList<>(this.messages.getStringList(path));
      l.add("[" + this.playerName(sender) + "] " + text);
      this.messages.set(path, l);
      this.save(this.messages, this.messagesFile);
   }

   private void readMessages(Player p, UUID from) {
      String path = this.key(p.getUniqueId());
      List<String> all = new ArrayList<>(this.messages.getStringList(path));
      List<String> selected = all.stream().filter(s -> from == null || s.startsWith("[" + this.playerName(from) + "]")).toList();
      if (selected.isEmpty()) {
         this.msg(p, "&8No saved friend messages.");
      } else {
         this.msg(p, "&fSaved friend messages:");
         selected.forEach(s -> p.sendMessage(this.color("&8" + s)));
      }
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player p) {
         String cmd = command.getName().toLowerCase(Locale.ROOT);
         if (cmd.equals("settings")) {
            this.openSettings(p);
            return true;
         } else if (cmd.equals("friendsread")) {
            this.readMessages(p, null);
            return true;
         } else if (cmd.equals("friendsgive")) {
            if (args.length == 1 && args[0].equalsIgnoreCase("see")) {
               this.openGiftInbox(p, false);
               return true;
            } else if (args.length >= 2 && args[0].equalsIgnoreCase("see") && args[1].equalsIgnoreCase("history")) {
               this.openGiftInbox(p, true);
               return true;
            } else if (args.length >= 1) {
               this.openGiftDeposit(p, args[0]);
               return true;
            } else {
               this.msg(p, "&8Usage: /friends give <player|see|see history>");
               return true;
            }
         } else if (args.length == 0) {
            this.openFriends(p, null);
            return true;
         } else if (args[0].equalsIgnoreCase("add") && args.length >= 2) {
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
               this.msg(p, "&8That player must be online to receive a request.");
               return true;
            } else if (target.equals(p)) {
               this.msg(p, "&8You cannot add yourself.");
               return true;
            } else {
               this.requests.set(this.key(target.getUniqueId()) + "." + this.key(p.getUniqueId()), p.getName());
               this.save(this.requests, this.requestsFile);
               this.msg(p, "&fFriend request sent to &8" + target.getName());
               this.msg(target, "&f" + p.getName() + " &8sent you a friend request. Use &f/friends accept " + p.getName());
               return true;
            }
         } else if (args[0].equalsIgnoreCase("accept") && args.length >= 2) {
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
               this.msg(p, "&8That player is offline.");
               return true;
            } else {
               String path = this.key(p.getUniqueId()) + "." + this.key(target.getUniqueId());
               if (!this.requests.contains(path)) {
                  this.msg(p, "&8No pending request from that player.");
                  return true;
               } else {
                  this.requests.set(path, null);
                  this.save(this.requests, this.requestsFile);
                  this.addFriend(p.getUniqueId(), target.getUniqueId());
                  this.msg(p, "&fYou are now friends with &8" + target.getName());
                  this.msg(target, "&f" + p.getName() + " &8accepted your friend request.");
                  return true;
               }
            }
         } else if (args[0].equalsIgnoreCase("remove") && args.length >= 2) {
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
            if (target.getUniqueId() != null && this.areFriends(p.getUniqueId(), target.getUniqueId())) {
               this.removeFriend(p.getUniqueId(), target.getUniqueId());
               this.msg(p, "&8Friend removed.");
               return true;
            } else {
               this.msg(p, "&8That player is not your friend.");
               return true;
            }
         } else if (args[0].equalsIgnoreCase("read")) {
            this.readMessages(p, null);
            return true;
         } else {
            if (args[0].equalsIgnoreCase("give")) {
               if (args.length == 2 && args[1].equalsIgnoreCase("see")) {
                  this.openGiftInbox(p, false);
                  return true;
               }

               if (args.length >= 3 && args[1].equalsIgnoreCase("see") && args[2].equalsIgnoreCase("history")) {
                  this.openGiftInbox(p, true);
                  return true;
               }

               if (args.length >= 2) {
                  this.openGiftDeposit(p, args[1]);
                  return true;
               }
            }

            if (args[0].equalsIgnoreCase("search") && args.length >= 2) {
               this.openFriends(p, String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
               return true;
            } else {
               this.msg(p, "&8Usage: /friends [add|accept|remove|read|give|search]");
               return true;
            }
         }
      } else {
         sender.sendMessage("Players only.");
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
      if (args.length == 1) {
         return List.of("add", "accept", "remove", "read", "give", "search");
      } else {
         return args.length == 2 && List.of("add", "accept", "remove", "give").contains(args[0].toLowerCase(Locale.ROOT))
            ? Bukkit.getOnlinePlayers()
               .stream()
               .<String>map(Player::getName)
               .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
               .toList()
            : Collections.emptyList();
      }
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      if (e.getWhoClicked() instanceof Player p) {
         String title = e.getView().getTitle();
         if (title.equals(this.color("&8Gift for &f" + this.activeGiftTarget.getOrDefault(p.getUniqueId(), "")))) {
            if (e.getRawSlot() >= 0 && e.getRawSlot() < e.getView().getTopInventory().getSize()) {
               if (e.getRawSlot() == 22 && this.action(e.getCurrentItem()) != null && this.action(e.getCurrentItem()).startsWith("gift-send:")) {
                  e.setCancelled(true);
                  String targetName = this.activeGiftTarget.remove(p.getUniqueId());
                  Player target = Bukkit.getPlayerExact(targetName);
                  if (target == null) {
                     this.msg(p, "&8The recipient went offline.");
                     p.closeInventory();
                     return;
                  }

                  List<Map<?, ?>> list = new ArrayList<>(this.gifts.getMapList(this.key(target.getUniqueId())));

                  for (ItemStack stack : e.getView().getTopInventory().getContents()) {
                     if (stack != null && stack.getType() != Material.AIR && this.action(stack) == null) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("item", stack.clone());
                        m.put("from", p.getName());
                        list.add(m);
                     }
                  }

                  this.gifts.set(this.key(target.getUniqueId()), list);
                  this.save(this.gifts, this.giftsFile);
                  this.msg(p, "&fGift sent to &8" + target.getName());
                  this.msg(target, "&fYou received a gift from &8" + p.getName() + ". Use &f/friends give see");
                  p.closeInventory();
                  return;
               }

               if (e.getRawSlot() >= 27) {
                  e.setCancelled(true);
               }
            }
         } else if (title.equals(this.color("&8Gift Inbox"))) {
            e.setCancelled(true);
            if (e.getRawSlot() >= 0 && e.getRawSlot() < 45) {
               List<Map<?, ?>> entries = new ArrayList<>(this.gifts.getMapList(this.key(p.getUniqueId())));
               if (e.getRawSlot() < entries.size()) {
                  Map<?, ?> entry = entries.get(e.getRawSlot());
                  if (entry.get("item") instanceof ItemStack stackx) {
                     HashMap<Integer, ItemStack> leftover = p.getInventory().addItem(new ItemStack[]{stackx.clone()});
                     if (!leftover.isEmpty()) {
                        this.msg(p, "&8Your inventory is full.");
                        return;
                     }

                     entries.remove(e.getRawSlot());
                     this.gifts.set(this.key(p.getUniqueId()), entries);
                     this.save(this.gifts, this.giftsFile);
                     List<Map<String, Object>> hist = new ArrayList<>();

                     for (Map<?, ?> x : this.history.getMapList(this.key(p.getUniqueId()))) {
                        hist.add(new HashMap<>((Map<? extends String, ? extends Object>)x));
                     }

                     hist.add(new HashMap<>((Map<? extends String, ? extends Object>)entry));
                     this.history.set(this.key(p.getUniqueId()), hist);
                     this.save(this.history, this.historyFile);
                     this.openGiftInbox(p, false);
                  }
               }
            } else if ("back".equals(this.action(e.getCurrentItem()))) {
               e.setCancelled(true);
               this.openFriends(p, null);
            }
         } else if (title.equals(this.color("&8Gift History"))) {
            e.setCancelled(true);
            if ("back".equals(this.action(e.getCurrentItem()))) {
               this.openFriends(p, null);
            }
         } else {
            if (title.equals(this.color("&8Friends")) || title.equals(this.color("&8Settings")) || title.startsWith(this.color("&8Friend:"))) {
               e.setCancelled(true);
               String a = this.action(e.getCurrentItem());
               if (a == null) {
                  return;
               }

               if (a.startsWith("friend:")) {
                  try {
                     this.openFriendManage(p, UUID.fromString(a.substring(7)));
                  } catch (Exception var13) {
                  }
               } else if (a.startsWith("remove:")) {
                  try {
                     this.removeFriend(p.getUniqueId(), UUID.fromString(a.substring(7)));
                     this.msg(p, "&8Friend removed.");
                     this.openFriends(p, null);
                  } catch (Exception var12) {
                  }
               } else if (a.startsWith("priority:")) {
                  UUID id = UUID.fromString(a.substring(9));
                  String path = this.key(p.getUniqueId()) + ".priority";
                  List<String> l = new ArrayList<>(this.settings.getStringList(path));
                  if (l.contains(this.key(id))) {
                     l.remove(this.key(id));
                  } else {
                     l.add(this.key(id));
                  }

                  this.settings.set(path, l);
                  this.save(this.settings, this.settingsFile);
                  this.msg(p, "&fFriend priority updated.");
                  this.openFriendManage(p, id);
               } else if (a.startsWith("read:")) {
                  this.readMessages(p, UUID.fromString(a.substring(5)));
               } else if (a.startsWith("toggle:")) {
                  this.toggleSetting(p, a.substring(7));
               } else if (a.equals("settings")) {
                  this.openSettings(p);
               } else if (a.equals("back")) {
                  this.openFriends(p, null);
               } else if (a.equals("search")) {
                  this.msg(p, "&8Use /friends search <name> to search friends.");
                  p.closeInventory();
               } else if (a.equals("close")) {
                  p.closeInventory();
               }
            }
         }
      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent e) {
      if (e.getPlayer() instanceof Player p) {
         if (this.guiModes.getOrDefault(p.getUniqueId(), "").equals("giftdeposit")
            && e.getView().getTitle().startsWith(this.color("&8Gift for "))
            && this.activeGiftTarget.containsKey(p.getUniqueId())) {
            for (ItemStack i : e.getView().getTopInventory().getContents()) {
               if (i != null && i.getType() != Material.AIR && this.action(i) == null) {
                  HashMap<Integer, ItemStack> leftovers = p.getInventory().addItem(new ItemStack[]{i.clone()});
                  leftovers.values().forEach(item -> p.getWorld().dropItemNaturally(p.getLocation(), item));
               }
            }

            this.activeGiftTarget.remove(p.getUniqueId());
         }

         this.guiModes.remove(p.getUniqueId());
      }
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Player p = e.getPlayer();
      if (!this.setting(p.getUniqueId(), "join-message")) {
         e.setJoinMessage(null);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      Player p = e.getPlayer();
      if (!this.setting(p.getUniqueId(), "leave-message")) {
         e.setQuitMessage(null);
      }
   }

   @EventHandler
   public void onChat(AsyncPlayerChatEvent e) {
      Player p = e.getPlayer();
      String message = e.getMessage();
      if (!this.setting(p.getUniqueId(), "chat-messages")) {
         e.setCancelled(true);
      }

      if (!this.setting(p.getUniqueId(), "friend-messages") && message.startsWith("/msg ")) {
         e.setCancelled(true);
      }

      if (message.startsWith("/msg ") && this.setting(p.getUniqueId(), "friend-messages")) {
         String[] parts = message.split(" ", 3);
         if (parts.length >= 3) {
            Player receiver = Bukkit.getPlayerExact(parts[1]);
            if (receiver != null && this.areFriends(p.getUniqueId(), receiver.getUniqueId())) {
               this.saveMessage(receiver.getUniqueId(), p.getUniqueId(), parts[2]);
            }
         }
      }
   }
}
