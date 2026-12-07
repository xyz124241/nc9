package de.neptun;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.scheduler.BukkitTask;

public final class NeptunPlugin extends Module implements Listener {
   private final Map<UUID, Map<String, Location>> homes = new HashMap<>();
   private final Map<UUID, Long> rtpCooldowns = new HashMap<>();
   private final Map<UUID, BukkitTask> rtpTasks = new HashMap<>();
   private static final Set<Material> RTP_UNSAFE = EnumSet.of(
      Material.MAGMA_BLOCK,
      Material.CACTUS,
      Material.FIRE,
      Material.SOUL_FIRE,
      Material.CAMPFIRE,
      Material.SOUL_CAMPFIRE,
      Material.SWEET_BERRY_BUSH,
      Material.POWDER_SNOW,
      Material.WITHER_ROSE,
      Material.BEDROCK,
      Material.LAVA,
      Material.WATER
   );

   public NeptunPlugin(NeptunCore host) {
      super(host, "neptun");
   }

   @Override
   public String[] commands() {
      return new String[]{"spawn", "setspawn", "home", "sethome", "delhome", "rtp"};
   }

   @Override
   public String legacyFolder() {
      return "Neptun";
   }

   @Override
   public void onEnable() {
      this.saveDefaultConfig();
      this.loadHomes();
      Bukkit.getPluginManager().registerEvents(this, this.host());
      this.getLogger().info("[neptun] Spawn/Homes/RTP aktiv.");
   }

   @Override
   public void onDisable() {
      for (BukkitTask t : this.rtpTasks.values()) {
         t.cancel();
      }

      this.rtpTasks.clear();
      this.saveHomes();
   }

   private String msg(String s) {
      return ChatColor.translateAlternateColorCodes('&', this.getConfig().getString("prefix", "&8[&f&lNeptun&8] &f") + s);
   }

   private String color(String s) {
      return ChatColor.translateAlternateColorCodes('&', s);
   }

   private void tell(CommandSender sender, String s) {
      sender.sendMessage(this.msg(s));
   }

   private boolean isAdmin(Player p) {
      return p.hasPermission("neptun.admin");
   }

   @Override
   public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
      if (sender instanceof Player p) {
         String var6 = cmd.getName().toLowerCase(Locale.ROOT);
         switch (var6) {
            case "spawn":
               Location loc = this.getConfig().getLocation("spawns." + p.getWorld().getName());
               if (loc == null) {
                  loc = p.getWorld().getSpawnLocation();
               }

               p.teleportAsync(loc).thenAccept(ok -> {
                  if (ok) {
                     this.tell(p, "&fZum Spawn teleportiert.");
                  }
               });
               break;
            case "setspawn":
               if (!p.hasPermission("neptun.setspawn")) {
                  this.tell(p, "&cKeine Berechtigung.");
                  return true;
               }

               if (this.host().module("simpleverse") instanceof de.simpleverse.SimpleVerse sv) {
                  // one spawn for the whole world group (Overworld + Nether + End)
                  sv.worlds().setSpawn(p.getWorld(), p.getLocation());
               } else {
                  this.getConfig().set("spawns." + p.getWorld().getName(), p.getLocation());
                  this.saveConfig();
               }

               this.tell(p, "&fSpawn f\u00fcr &l" + p.getWorld().getName() + " &fgesetzt.");
               break;
            case "sethome":
               if (args.length != 1) {
                  this.tell(p, "&fVerwendung: &8/sethome <name>");
                  return true;
               }

               String name = this.cleanName(args[0]);
               Map<String, Location> map = this.homes.computeIfAbsent(p.getUniqueId(), k -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER));
               int limit = this.homeLimit(p);
               if (!map.containsKey(name) && map.size() >= limit) {
                  this.tell(p, "&cDu hast dein Home-Limit erreicht (&f" + limit + "&c).");
                  return true;
               }

               map.put(name, p.getLocation());
               this.saveHomes();
               this.tell(p, "&fHome &8&l" + name + " &fgespeichert.");
               break;
            case "home":
               if (args.length > 0) {
                  this.teleportHome(p, args[0]);
               } else {
                  this.openHomes(p, false);
               }
               break;
            case "delhome":
               if (args.length > 0) {
                  Map<String, Location> homeMap = this.homes.get(p.getUniqueId());
                  if (homeMap != null && homeMap.remove(args[0]) != null) {
                     this.saveHomes();
                     this.tell(p, "&fHome gel\u00f6scht.");
                  } else {
                     this.tell(p, "&cDieses Home gibt es nicht.");
                  }
               } else {
                  this.openHomes(p, true);
               }
               break;
            case "rtp":
               if (this.getConfig().getBoolean("rtp.menu.enabled", false)) {
                  this.openRtp(p);
               } else {
                  this.startRtp(p, p.getWorld());
               }
         }

         return true;
      } else {
         this.tell(sender, "&cNur im Spiel verf\u00fcgbar.");
         return true;
      }
   }

   private String cleanName(String n) {
      String s = n.replaceAll("[^A-Za-z0-9_-]", "");
      return s.length() > 24 ? s.substring(0, 24) : s;
   }

   private int homeLimit(Player p) {
      return this.getConfig().getInt("homes.limits." + this.effectiveRank(p), this.getConfig().getInt("homes.default-limit", 3));
   }

   private void teleportHome(Player p, String name) {
      Map<String, Location> map = this.homes.get(p.getUniqueId());
      Location loc = map == null ? null : map.get(name);
      if (loc != null && loc.getWorld() != null) {
         p.closeInventory();
         p.teleportAsync(loc).thenAccept(ok -> {
            if (ok) {
               this.tell(p, "&fZum Home &8&l" + name + " &fteleportiert.");
            }
         });
      } else {
         this.tell(p, "&cHome nicht gefunden.");
      }
   }

   private void openHomes(Player p, boolean delete) {
      Map<String, Location> map = this.homes.getOrDefault(p.getUniqueId(), Collections.emptyMap());
      Inventory inv = Bukkit.createInventory(
         null, 54, this.color(delete ? "&8&lHome l\u00f6schen" : this.getConfig().getString("homes-menu.title", "&8&lDeine Homes"))
      );
      int slot = 0;

      for (String name : map.keySet()) {
         if (slot >= inv.getSize()) {
            break;
         }

         ItemStack item = new ItemStack(delete ? Material.BARRIER : Material.ENDER_PEARL);
         ItemMeta meta = item.getItemMeta();
         meta.setDisplayName(this.color("&f&l" + name));
         meta.setLore(List.of(this.color(delete ? "&8Klicken zum L\u00f6schen" : "&8Klicken zum Teleportieren")));
         item.setItemMeta(meta);
         inv.setItem(slot++, item);
      }

      if (map.isEmpty()) {
         inv.setItem(22, this.named(Material.PAPER, "&f&lKeine Homes", "&8Nutze &f/sethome <name>"));
      }

      p.openInventory(inv);
      p.setMetadata("neptun_delete_menu", new FixedMetadataValue(this.host(), delete));
   }

   private ItemStack named(Material mat, String name, String... lore) {
      ItemStack it = new ItemStack(mat);
      ItemMeta meta = it.getItemMeta();
      meta.setDisplayName(this.color(name));
      if (lore.length > 0) {
         meta.setLore(Arrays.stream(lore).map(this::color).toList());
      }

      it.setItemMeta(meta);
      return it;
   }

   @EventHandler
   public void onInventoryClick(InventoryClickEvent e) {
      if (e.getWhoClicked() instanceof Player p) {
         String title = e.getView().getTitle();
         if (!title.equals(this.color(this.getConfig().getString("homes-menu.title", "&8&lDeine Homes"))) && !title.equals(this.color("&8&lHome l\u00f6schen"))
            )
          {
            if (title.equals(this.color(this.getConfig().getString("rtp-menu.title", "&8&lZufalls-Teleport")))) {
               e.setCancelled(true);
               if (e.getCurrentItem() == null || !e.getCurrentItem().hasItemMeta()) {
                  return;
               }

               String worldName = ChatColor.stripColor(e.getCurrentItem().getItemMeta().getDisplayName());
               World w = Bukkit.getWorld(worldName);
               if (w != null) {
                  this.startRtp(p, w);
               }
            }
         } else {
            e.setCancelled(true);
            if (e.getCurrentItem() == null || !e.getCurrentItem().hasItemMeta()) {
               return;
            }

            String name = ChatColor.stripColor(e.getCurrentItem().getItemMeta().getDisplayName());
            if (name == null || name.isBlank() || name.equals("Keine Homes")) {
               return;
            }

            boolean delete = p.hasMetadata("neptun_delete_menu") && ((MetadataValue)p.getMetadata("neptun_delete_menu").get(0)).asBoolean();
            if (delete) {
               Map<String, Location> map = this.homes.get(p.getUniqueId());
               if (map != null && map.remove(name) != null) {
                  this.saveHomes();
                  this.tell(p, "&fHome &8&l" + name + " &fgel\u00f6scht.");
               }

               this.openHomes(p, true);
            } else {
               this.teleportHome(p, name);
            }
         }
      }
   }

   private List<String> rankOrder() {
      ConfigurationSection sec = this.getConfig().getConfigurationSection("rtp.ranks");
      List<String> names = new ArrayList<>();
      if (sec != null) {
         names.addAll(sec.getKeys(false));
      }

      names.sort(Comparator.comparingInt(r -> this.getConfig().getInt("rtp.ranks." + r + ".priority", 99)));
      return names;
   }

   private boolean hasRank(Player p, String rank) {
      return p.hasPermission("group." + rank) || p.hasPermission("neptun.rank." + rank);
   }

   private String effectiveRank(Player p) {
      for (String r : this.rankOrder()) {
         if (this.hasRank(p, r)) {
            return r;
         }
      }

      return "member";
   }

   private boolean rtpWorldEnabled(World w) {
      return this.getConfig().getBoolean("rtp.worlds." + w.getName() + ".enabled", w.getEnvironment() == Environment.NORMAL);
   }

   private void openRtp(Player p) {
      Inventory inv = Bukkit.createInventory(null, 27, this.color(this.getConfig().getString("rtp-menu.title", "&8&lZufalls-Teleport")));

      for (int i = 0; i < inv.getSize(); i++) {
         inv.setItem(i, this.named(Material.GRAY_STAINED_GLASS_PANE, "&8 "));
      }

      boolean currentOnly = this.getConfig().getBoolean("rtp.current-world-only", true);
      int[] normalSlots = new int[]{13, 12, 14, 22, 4};
      int[] netherSlots = new int[]{11, 10};
      int[] endSlots = new int[]{15, 16};
      int n = 0;
      int ne = 0;
      int en = 0;

      for (World w : Bukkit.getWorlds()) {
         if (this.rtpWorldEnabled(w) && (!currentOnly || w.equals(p.getWorld()))) {
            Environment env = w.getEnvironment();
            int slot;
            Material icon;
            if (env == Environment.NETHER) {
               if (ne >= netherSlots.length) {
                  continue;
               }

               slot = netherSlots[ne++];
               icon = Material.NETHERRACK;
            } else if (env == Environment.THE_END) {
               if (en >= endSlots.length) {
                  continue;
               }

               slot = endSlots[en++];
               icon = Material.END_STONE;
            } else {
               if (n >= normalSlots.length) {
                  continue;
               }

               slot = normalSlots[n++];
               icon = Material.GRASS_BLOCK;
            }

            inv.setItem(slot, this.named(icon, "&f&l" + w.getName(), "&8Klicken f\u00fcr Zufalls-Teleport"));
         }
      }

      p.openInventory(inv);
   }

   private void stopRtp(UUID id) {
      BukkitTask t = this.rtpTasks.remove(id);
      if (t != null) {
         t.cancel();
      }
   }

   private static String formatSeconds(long s) {
      return s >= 60L ? s / 60L + "m " + s % 60L + "s" : s + "s";
   }

   private void startRtp(final Player p, final World w) {
      if ((
            w.getEnvironment() == Environment.NETHER && this.getConfig().getBoolean("dimensions.disable-nether")
               || w.getEnvironment() == Environment.THE_END && this.getConfig().getBoolean("dimensions.disable-end")
         )
         && !p.hasPermission("neptun.bypass.dimension")) {
         this.tell(p, "&cDiese Dimension ist deaktiviert.");
      } else if (!this.rtpWorldEnabled(w)) {
         this.tell(p, "&cIn dieser Welt ist RTP nicht erlaubt.");
      } else if (this.getConfig().getBoolean("rtp.current-world-only", true) && !w.equals(p.getWorld())) {
         this.tell(p, "&cRTP geht nur in der Welt, in der du gerade bist.");
      } else {
         final UUID id = p.getUniqueId();
         if (this.rtpTasks.containsKey(id)) {
            this.tell(p, "&cDein Teleport l\u00e4uft bereits.");
         } else {
            final String rank = this.effectiveRank(p);
            long now = System.currentTimeMillis();
            long until = this.rtpCooldowns.getOrDefault(id, 0L);
            if (!p.hasPermission("neptun.bypass.cooldown") && until > now) {
               this.tell(p, "&cBitte warte noch &f" + formatSeconds((until - now + 999L) / 1000L) + "&c.");
            } else {
               p.closeInventory();
               final int delay = Math.max(0, this.getConfig().getInt("rtp.delay-seconds", 5));
               if (delay == 0) {
                  this.searchSpot(p, w, rank);
               } else {
                  final boolean cancelOnMove = this.getConfig().getBoolean("rtp.cancel-on-move", true);
                  final Location start = p.getLocation().clone();
                  this.tell(p, "&fTeleport in &l" + delay + "s&f." + (cancelOnMove ? " Bewege dich nicht!" : ""));
                  BukkitTask task = Bukkit.getScheduler()
                     .runTaskTimer(
                        this.host(),
                        new Runnable() {
                           int left = delay;

                           @Override
                           public void run() {
                              if (!p.isOnline()) {
                                 NeptunPlugin.this.stopRtp(id);
                              } else {
                                 if (cancelOnMove) {
                                    Location c = p.getLocation();
                                    if (!c.getWorld().equals(start.getWorld())
                                       || c.getBlockX() != start.getBlockX()
                                       || c.getBlockY() != start.getBlockY()
                                       || c.getBlockZ() != start.getBlockZ()) {
                                       NeptunPlugin.this.stopRtp(id);
                                       p.sendActionBar(Component.text("Teleport abgebrochen", NamedTextColor.RED));
                                       NeptunPlugin.this.tell(p, "&cTeleport abgebrochen, weil du dich bewegt hast.");
                                       return;
                                    }
                                 }

                                 if (this.left <= 0) {
                                    NeptunPlugin.this.stopRtp(id);
                                    NeptunPlugin.this.searchSpot(p, w, rank);
                                 } else {
                                    p.sendActionBar(Component.text("Teleport in " + this.left + "s ...", NamedTextColor.AQUA));
                                    this.left--;
                                 }
                              }
                           }
                        },
                        0L,
                        20L
                     );
                  this.rtpTasks.put(id, task);
               }
            }
         }
      }
   }

   private void searchSpot(Player p, World w, String rank) {
      String path = "rtp.ranks." + rank;
      int a = this.getConfig().getInt(path + ".min-radius", 500);
      int b = this.getConfig().getInt(path + ".max-radius", 10000);
      int min = Math.max(0, Math.min(a, b));
      int max = Math.max(min + 1, Math.max(a, b));
      this.tell(p, "&fSuche einen sicheren Ort...");
      this.trySpot(p, w, rank, min, max, Math.max(1, this.getConfig().getInt("rtp.max-attempts", 40)));
   }

   private void trySpot(Player p, World w, String rank, int min, int max, int left) {
      if (p.isOnline()) {
         if (left <= 0) {
            this.tell(p, "&cKein sicherer Ort gefunden. Versuche es erneut.");
         } else {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            double angle = r.nextDouble() * Math.PI * 2.0;
            double dist = min + r.nextDouble() * (max - min);
            Location center = w.getWorldBorder().getCenter();
            int x = center.getBlockX() + (int)Math.round(Math.cos(angle) * dist);
            int z = center.getBlockZ() + (int)Math.round(Math.sin(angle) * dist);
            if (!w.getWorldBorder().isInside(new Location(w, x, 64.0, z))) {
               this.trySpot(p, w, rank, min, max, left - 1);
            } else {
               w.getChunkAtAsync(x >> 4, z >> 4).thenAccept(chunk -> Bukkit.getScheduler().runTask(this.host(), () -> {
                  Location loc = this.findSafe(w, x, z);
                  if (loc == null) {
                     this.trySpot(p, w, rank, min, max, left - 1);
                  } else {
                     this.finishRtp(p, rank, loc);
                  }
               })).exceptionally(ex -> {
                  Bukkit.getScheduler().runTask(this.host(), () -> this.trySpot(p, w, rank, min, max, left - 1));
                  return null;
               });
            }
         }
      }
   }

   private Location findSafe(World w, int x, int z) {
      if (w.getEnvironment() == Environment.NETHER) {
         for (int y = 120; y >= 33; y--) {
            if (this.safeSpot(w.getBlockAt(x, y - 1, z), w.getBlockAt(x, y, z), w.getBlockAt(x, y + 1, z))) {
               return new Location(w, x + 0.5, y, z + 0.5);
            }
         }

         return null;
      } else {
         int yx = w.getHighestBlockYAt(x, z) + 1;
         if (yx > w.getMinHeight() + 1 && yx < w.getMaxHeight() - 2) {
            return this.safeSpot(w.getBlockAt(x, yx - 1, z), w.getBlockAt(x, yx, z), w.getBlockAt(x, yx + 1, z)) ? new Location(w, x + 0.5, yx, z + 0.5) : null;
         } else {
            return null;
         }
      }
   }

   private boolean safeSpot(Block floor, Block feet, Block head) {
      Material f = floor.getType();
      return f.isSolid() && !floor.isLiquid() && !RTP_UNSAFE.contains(f) && !f.name().endsWith("_LEAVES")
         ? !feet.getType().isSolid()
            && !feet.isLiquid()
            && !RTP_UNSAFE.contains(feet.getType())
            && !head.getType().isSolid()
            && !head.isLiquid()
            && !RTP_UNSAFE.contains(head.getType())
         : false;
   }

   private void finishRtp(Player p, String rank, Location loc) {
      long cooldown = this.getConfig().getLong("rtp.ranks." + rank + ".cooldown", 360L);
      p.teleportAsync(loc).thenAccept(ok -> Bukkit.getScheduler().runTask(this.host(), () -> {
         if (!ok) {
            this.tell(p, "&cTeleport fehlgeschlagen.");
         } else {
            this.rtpCooldowns.put(p.getUniqueId(), System.currentTimeMillis() + cooldown * 1000L);
            p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 1.0F);
            p.spawnParticle(Particle.PORTAL, p.getLocation(), 24);
            this.tell(p, "&fZuf\u00e4llig teleportiert. &8(Cooldown: " + formatSeconds(cooldown) + ")");
         }
      }));
   }

   @EventHandler
   public void onRtpQuit(PlayerQuitEvent e) {
      this.stopRtp(e.getPlayer().getUniqueId());
   }

   @EventHandler
   public void onPortal(PlayerPortalEvent e) {
      if (!e.getPlayer().hasPermission("neptun.bypass.dimension")) {
         if (e.getTo() != null) {
            Environment env = e.getTo().getWorld().getEnvironment();
            if (env == Environment.NETHER && this.getConfig().getBoolean("dimensions.disable-nether")) {
               e.setCancelled(true);
               this.tell(e.getPlayer(), "&cDer Nether ist deaktiviert.");
            }

            if (env == Environment.THE_END && this.getConfig().getBoolean("dimensions.disable-end")) {
               e.setCancelled(true);
               this.tell(e.getPlayer(), "&cDas End ist deaktiviert.");
            }
         }
      }
   }

   private void loadHomes() {
      if (!this.getDataFolder().exists()) {
         this.getDataFolder().mkdirs();
      }

      YamlConfiguration cfg = new YamlConfiguration();

      try {
         cfg.load(new File(this.getDataFolder(), "homes.yml"));
      } catch (Exception var9) {
      }

      for (String uuid : cfg.getKeys(false)) {
         Map<String, Location> map = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
         ConfigurationSection sec = cfg.getConfigurationSection(uuid);
         if (sec != null) {
            for (String name : sec.getKeys(false)) {
               Location loc = cfg.getLocation(uuid + "." + name);
               if (loc != null) {
                  map.put(name, loc);
               }
            }

            this.homes.put(UUID.fromString(uuid), map);
         }
      }
   }

   private void saveHomes() {
      YamlConfiguration cfg = new YamlConfiguration();

      for (Entry<UUID, Map<String, Location>> entry : this.homes.entrySet()) {
         for (Entry<String, Location> home : entry.getValue().entrySet()) {
            cfg.set(entry.getKey() + "." + home.getKey(), home.getValue());
         }
      }

      try {
         cfg.save(new File(this.getDataFolder(), "homes.yml"));
      } catch (Exception var6) {
         this.getLogger().warning("Could not save homes: " + var6.getMessage());
      }
   }
}
