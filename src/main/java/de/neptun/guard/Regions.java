package de.neptun.guard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Animals;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Wither;
import org.bukkit.entity.WitherSkull;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Regions with flags, ranks, members, priority, greeting/farewell and world-wide settings.
 * Everything is set in menus: /nrg (regions), /nrg worlds (a whole world: flags, ranks, time, weather).
 * Every loaded world is listed, so worlds made by SimpleVerse show up on their own.
 *
 * Which value counts: the region with the highest priority that sets the flag, then the world, then the default.
 * Ranks: for every player-action flag you can name LuckPerms groups (or permission nodes) that may still do it
 * where it is denied. No OP needed (shift-click a flag in the table).
 */
public class Regions implements Listener {

    /**
     * key, name, icon, value inside a region when nothing is set, do region members ignore a "denied",
     * does a player act (then ranks can be given), parent flag (used when this flag is not set), short info.
     */
    private record FlagDef(String key, String label, Material icon, boolean regionDefault, boolean membersBypass,
                           boolean actor, String parent, String info) {
    }

    private static final List<FlagDef> FLAGS = List.of(
            // page 1: what players do
            new FlagDef("build", "Build (all)", Material.IRON_PICKAXE, false, true, true, null,
                    "Break and place blocks, buckets"),
            new FlagDef("break", "Break blocks", Material.DIAMOND_PICKAXE, false, true, true, "build",
                    "Only breaking. Not set = same as Build"),
            new FlagDef("place", "Place blocks", Material.BRICKS, false, true, true, "build",
                    "Only placing. Not set = same as Build"),
            new FlagDef("interact", "Interact", Material.OAK_DOOR, true, true, true, null,
                    "Doors, buttons, levers, farmland"),
            new FlagDef("chests", "Chests", Material.CHEST, true, true, true, null,
                    "Open chests, barrels, furnaces"),
            new FlagDef("signs", "Write on signs", Material.OAK_SIGN, true, true, true, null,
                    "Change the text of a sign"),
            new FlagDef("itemdrop", "Item drop", Material.DROPPER, true, true, true, null, "Dropping items"),
            new FlagDef("itempickup", "Item pickup", Material.HOPPER, true, true, true, null, "Picking up items"),
            new FlagDef("enderpearl", "Ender pearls", Material.ENDER_PEARL, true, true, true, null,
                    "Teleporting with pearls"),
            new FlagDef("entry", "Entry", Material.IRON_DOOR, true, true, true, null,
                    "Off = only members/ranks can walk in"),
            new FlagDef("pvp", "PvP", Material.IRON_SWORD, true, false, true, null,
                    "Players hurting players (rank = the attacker)"),
            new FlagDef("hunger", "Hunger", Material.COOKED_BEEF, true, false, false, null, "Losing food level"),
            new FlagDef("falldamage", "Fall damage", Material.FEATHER, true, false, false, null,
                    "Damage from falling"),
            new FlagDef("damage", "Any damage", Material.TOTEM_OF_UNDYING, true, false, false, null,
                    "Off = players are invincible"),
            new FlagDef("mobdamage", "Mob damage", Material.SKELETON_SKULL, true, false, false, null,
                    "Mobs hurting players"),
            new FlagDef("mobs", "Mob spawning", Material.ZOMBIE_HEAD, true, false, false, null,
                    "Natural mob and animal spawns"),
            // page 2: the environment
            new FlagDef("mobdrops", "Mob drops", Material.ROTTEN_FLESH, true, false, false, null,
                    "Items and XP from killed mobs"),
            new FlagDef("explosions", "Explosions (blocks)", Material.TNT, false, false, false, null,
                    "Creepers, TNT, beds destroying blocks"),
            new FlagDef("explosiondamage", "Explosion damage", Material.FIRE_CHARGE, true, false, false, null,
                    "Explosions hurting players and mobs"),
            new FlagDef("crystaldamage", "End crystal damage", Material.END_CRYSTAL, true, false, false, null,
                    "Crystal blocks + damage"),
            new FlagDef("anchor", "Respawn anchor", Material.RESPAWN_ANCHOR, true, true, true, null,
                    "Using anchors (they explode outside the nether)"),
            new FlagDef("witherdamage", "Wither damage", Material.WITHER_SKELETON_SKULL, true, false, false, null,
                    "Wither blocks + damage"),
            new FlagDef("fire", "Fire spread", Material.FLINT_AND_STEEL, true, false, false, null,
                    "Fire spreading, blocks burning"),
            new FlagDef("leafdecay", "Leaf decay", Material.OAK_LEAVES, true, false, false, null,
                    "Leaves disappearing"),
            new FlagDef("mobgriefing", "Mob griefing", Material.CREEPER_HEAD, true, false, false, null,
                    "Endermen, ravagers, sheep and others changing blocks"),
            new FlagDef("animals", "Hurt animals", Material.WHEAT, true, true, true, null,
                    "Hitting cows, sheep, pigs and other animals"),
            new FlagDef("frames", "Frames and stands", Material.ITEM_FRAME, true, true, true, null,
                    "Item frames, paintings and armor stands"),
            new FlagDef("villagers", "Villager trading", Material.EMERALD, true, true, true, null,
                    "Opening the trades of villagers"),
            new FlagDef("vehicles", "Vehicles", Material.MINECART, true, true, true, null,
                    "Getting into boats and minecarts"),
            new FlagDef("elytra", "Elytra", Material.ELYTRA, true, true, true, null,
                    "Gliding with an elytra"),
            new FlagDef("commands", "Commands", Material.COMMAND_BLOCK, true, true, true, null,
                    "Using commands here (admins always can)")
    );

    private static final int PER_PAGE = 16;
    private static final Map<String, FlagDef> BY_KEY = new HashMap<>();
    private static final String[] TIME_MODES = {null, "day", "night"};
    private static final String[] WEATHER_MODES = {null, "sun", "rain"};

    static {
        for (FlagDef f : FLAGS) {
            BY_KEY.put(f.key(), f);
        }
    }

    static class Region {
        final String name;
        String world = "";
        int minX, maxX, minZ, maxZ;
        int priority = 0;
        String greeting = "";
        String farewell = "";
        final Map<String, Boolean> flags = new HashMap<>();
        final Map<String, Set<String>> ranks = new HashMap<>();
        final Set<String> members = new LinkedHashSet<>();

        Region(String name) {
            this.name = name;
        }

        boolean contains(Location l) {
            return l.getWorld() != null && l.getWorld().getName().equals(world)
                    && l.getBlockX() >= minX && l.getBlockX() <= maxX
                    && l.getBlockZ() >= minZ && l.getBlockZ() <= maxZ;
        }
    }

    /** What the flag table edits: a region or a world. */
    private static final class Scope {
        final String title;
        final Map<String, Boolean> flags;
        final Map<String, Set<String>> ranks;
        final Region region;
        final String world;
        final Runnable back;
        int page = 0;

        Scope(String title, Map<String, Boolean> flags, Map<String, Set<String>> ranks, Region region, String world,
              Runnable back) {
            this.title = title;
            this.flags = flags;
            this.ranks = ranks;
            this.region = region;
            this.world = world;
            this.back = back;
        }
    }

    private final NeptunGuard plugin;
    private final File file;
    private final Map<String, Region> regions = new LinkedHashMap<>();
    private final Map<String, Map<String, Boolean>> worldFlags = new HashMap<>();
    private final Map<String, Map<String, Set<String>>> worldRanks = new HashMap<>();
    private final Map<String, String> worldTime = new HashMap<>();
    private final Map<String, String> worldWeather = new HashMap<>();
    private final Map<UUID, Location> pos1 = new HashMap<>();
    private final Map<UUID, Location> pos2 = new HashMap<>();

    public Regions(NeptunGuard plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "regions.yml");
        load();
    }

    /** Keeps fixed time and weather of the worlds (checked every second). */
    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin.host(), this::applyLocks, 40L, 20L);
    }

    private void applyLocks() {
        for (World w : Bukkit.getWorlds()) {
            String t = worldTime.get(w.getName());
            if (t != null) {
                long target = t.equals("night") ? 18000L : 6000L;
                if (w.getTime() != target) {
                    w.setTime(target);
                }
            }
            String wt = worldWeather.get(w.getName());
            if ("sun".equals(wt)) {
                if (w.hasStorm() || w.isThundering()) {
                    w.setStorm(false);
                    w.setThundering(false);
                }
            } else if ("rain".equals(wt)) {
                if (!w.hasStorm()) {
                    w.setStorm(true);
                }
                w.setWeatherDuration(12000);
            }
        }
    }

    // ---------------------------------------------------------------- storage

    private static Map<String, Set<String>> readRanks(ConfigurationSection s) {
        Map<String, Set<String>> out = new HashMap<>();
        if (s != null) {
            for (String k : s.getKeys(false)) {
                Set<String> set = new LinkedHashSet<>();
                for (String r : s.getStringList(k)) {
                    set.add(r.toLowerCase(Locale.ROOT));
                }
                if (!set.isEmpty()) {
                    out.put(k, set);
                }
            }
        }
        return out;
    }

    private void load() {
        regions.clear();
        worldFlags.clear();
        worldRanks.clear();
        worldTime.clear();
        worldWeather.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = y.getConfigurationSection("regions");
        if (sec != null) {
            for (String n : sec.getKeys(false)) {
                ConfigurationSection s = sec.getConfigurationSection(n);
                if (s == null) {
                    continue;
                }
                Region r = new Region(n);
                r.world = s.getString("world", "");
                r.minX = s.getInt("minX");
                r.maxX = s.getInt("maxX");
                r.minZ = s.getInt("minZ");
                r.maxZ = s.getInt("maxZ");
                r.priority = s.getInt("priority", 0);
                r.greeting = s.getString("greeting", "");
                r.farewell = s.getString("farewell", "");
                ConfigurationSection f = s.getConfigurationSection("flags");
                if (f != null) {
                    for (String k : f.getKeys(false)) {
                        r.flags.put(k, f.getBoolean(k));
                    }
                }
                r.ranks.putAll(readRanks(s.getConfigurationSection("ranks")));
                for (String m : s.getStringList("members")) {
                    r.members.add(m.toLowerCase(Locale.ROOT));
                }
                regions.put(n, r);
            }
        }
        ConfigurationSection ws = y.getConfigurationSection("worlds");
        if (ws != null) {
            for (String w : ws.getKeys(false)) {
                ConfigurationSection s = ws.getConfigurationSection(w);
                if (s == null) {
                    continue;
                }
                Map<String, Boolean> m = new HashMap<>();
                for (String k : s.getKeys(false)) {
                    m.put(k, s.getBoolean(k));
                }
                worldFlags.put(w, m);
            }
        }
        ConfigurationSection wr = y.getConfigurationSection("worldRanks");
        if (wr != null) {
            for (String w : wr.getKeys(false)) {
                worldRanks.put(w, readRanks(wr.getConfigurationSection(w)));
            }
        }
        ConfigurationSection wt = y.getConfigurationSection("worldTime");
        if (wt != null) {
            for (String w : wt.getKeys(false)) {
                worldTime.put(w, wt.getString(w, "day"));
            }
        }
        ConfigurationSection ww = y.getConfigurationSection("worldWeather");
        if (ww != null) {
            for (String w : ww.getKeys(false)) {
                worldWeather.put(w, ww.getString(w, "sun"));
            }
        }
    }

    private static void writeRanks(YamlConfiguration y, String base, Map<String, Set<String>> ranks) {
        for (Map.Entry<String, Set<String>> en : ranks.entrySet()) {
            if (!en.getValue().isEmpty()) {
                y.set(base + en.getKey(), new ArrayList<>(en.getValue()));
            }
        }
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Region r : regions.values()) {
            String b = "regions." + r.name + ".";
            y.set(b + "world", r.world);
            y.set(b + "minX", r.minX);
            y.set(b + "maxX", r.maxX);
            y.set(b + "minZ", r.minZ);
            y.set(b + "maxZ", r.maxZ);
            y.set(b + "priority", r.priority);
            y.set(b + "greeting", r.greeting);
            y.set(b + "farewell", r.farewell);
            for (Map.Entry<String, Boolean> en : r.flags.entrySet()) {
                y.set(b + "flags." + en.getKey(), en.getValue());
            }
            writeRanks(y, b + "ranks.", r.ranks);
            y.set(b + "members", new ArrayList<>(r.members));
        }
        for (Map.Entry<String, Map<String, Boolean>> w : worldFlags.entrySet()) {
            for (Map.Entry<String, Boolean> en : w.getValue().entrySet()) {
                y.set("worlds." + w.getKey() + "." + en.getKey(), en.getValue());
            }
        }
        for (Map.Entry<String, Map<String, Set<String>>> w : worldRanks.entrySet()) {
            writeRanks(y, "worldRanks." + w.getKey() + ".", w.getValue());
        }
        for (Map.Entry<String, String> en : worldTime.entrySet()) {
            y.set("worldTime." + en.getKey(), en.getValue());
        }
        for (Map.Entry<String, String> en : worldWeather.entrySet()) {
            y.set("worldWeather." + en.getKey(), en.getValue());
        }
        try {
            file.getParentFile().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save regions.yml: " + ex.getMessage());
        }
    }

    // ---------------------------------------------------------------- wand + selection

    public void giveWand(Player p) {
        ItemStack wand = Gui.item(Material.GOLDEN_AXE, "Region wand",
                "Left click a block: position 1", "Right click a block: position 2");
        p.getInventory().addItem(wand);
        p.sendMessage(Gui.gray("Select two corners with the wand, then open /nrg."));
    }

    private static boolean isWand(ItemStack it) {
        if (it == null || it.getType() != Material.GOLDEN_AXE || !it.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = it.getItemMeta();
        return meta.hasDisplayName()
                && PlainTextComponentSerializer.plainText().serialize(meta.displayName()).equals("Region wand");
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onWand(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null || !isWand(e.getItem())) {
            return;
        }
        Player p = e.getPlayer();
        if (!p.hasPermission("neptunguard.admin")) {
            return;
        }
        Location l = e.getClickedBlock().getLocation();
        if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
            pos1.put(p.getUniqueId(), l);
            p.sendMessage(Gui.gray("Position 1: " + l.getBlockX() + ", " + l.getBlockZ()));
            e.setCancelled(true);
        } else if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            pos2.put(p.getUniqueId(), l);
            p.sendMessage(Gui.gray("Position 2: " + l.getBlockX() + ", " + l.getBlockZ()));
            e.setCancelled(true);
        }
    }

    private Location[] selection(Player p) {
        Location a = pos1.get(p.getUniqueId());
        Location b = pos2.get(p.getUniqueId());
        if (a == null || b == null || a.getWorld() == null || !a.getWorld().equals(b.getWorld())) {
            p.sendMessage(Gui.gray("Select two positions with the region wand first (/nrg wand)."));
            return null;
        }
        return new Location[]{a, b};
    }

    private static void apply(Region r, Location[] s) {
        r.world = s[0].getWorld().getName();
        r.minX = Math.min(s[0].getBlockX(), s[1].getBlockX());
        r.maxX = Math.max(s[0].getBlockX(), s[1].getBlockX());
        r.minZ = Math.min(s[0].getBlockZ(), s[1].getBlockZ());
        r.maxZ = Math.max(s[0].getBlockZ(), s[1].getBlockZ());
    }

    // ---------------------------------------------------------------- menus

    public void openList(Player p) {
        Gui g = new Gui(6, "Regions");
        List<Region> sorted = new ArrayList<>(regions.values());
        sorted.sort(Comparator.comparing(r -> r.name));
        int slot = 0;
        for (Region r : sorted) {
            if (slot >= 45) {
                break;
            }
            g.set(slot++, Gui.item(Material.OAK_FENCE, r.name,
                    "World: " + r.world,
                    "Size: " + (r.maxX - r.minX + 1) + " x " + (r.maxZ - r.minZ + 1),
                    "Priority: " + r.priority + "  |  Flags set: " + r.flags.size(),
                    "Click to edit"), e -> openRegion(p, r));
        }
        g.set(45, Gui.item(Material.GOLDEN_AXE, "Get the region wand"), e -> giveWand(p));
        g.set(47, Gui.item(Material.GRASS_BLOCK, "World settings",
                "Flags, ranks, time and weather", "for a whole world", "(every loaded world is listed)"),
                e -> openWorlds(p));
        g.set(49, Gui.item(Material.EMERALD, "New region from selection"), e -> {
            Location[] s = selection(p);
            if (s == null) {
                return;
            }
            plugin.prompts().ask(p, "Type a name for the region", name -> {
                if (name == null) {
                    openList(p);
                    return;
                }
                String key = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
                if (key.isEmpty() || regions.containsKey(key)) {
                    p.sendMessage(Gui.gray("That name is empty or already used."));
                    openList(p);
                    return;
                }
                Region r = new Region(key);
                apply(r, s);
                regions.put(key, r);
                save();
                openRegion(p, r);
            });
        });
        g.set(53, Gui.item(Material.BARRIER, "Close"), e -> p.closeInventory());
        g.open(p);
    }

    /** One menu with every loaded world. Click a world to set its flags, ranks, time and weather. */
    public void openWorlds(Player p) {
        Gui g = new Gui(6, "World settings");
        int slot = 0;
        for (World w : Bukkit.getWorlds()) {
            if (slot >= 45) {
                break;
            }
            String name = w.getName();
            Map<String, Boolean> wf = worldFlags.computeIfAbsent(name, k -> new HashMap<>());
            Map<String, Set<String>> wr = worldRanks.computeIfAbsent(name, k -> new HashMap<>());
            Material icon = switch (w.getEnvironment()) {
                case NETHER -> Material.NETHERRACK;
                case THE_END -> Material.END_STONE;
                default -> Material.GRASS_BLOCK;
            };
            g.set(slot++, Gui.item(icon, name,
                    "Flags set: " + wf.size(),
                    "Players inside: " + w.getPlayers().size(),
                    "Click to edit"),
                    e -> openFlags(p, new Scope("World: " + name, wf, wr, null, name, () -> openWorlds(p))));
        }
        g.set(49, Gui.item(Material.OAK_DOOR, "Back"), e -> openList(p));
        g.open(p);
    }

    private static Boolean next(Boolean b) {
        return b == null ? Boolean.TRUE : (b ? Boolean.FALSE : null);
    }

    private static Boolean prev(Boolean b) {
        return b == null ? Boolean.FALSE : (b ? null : Boolean.TRUE);
    }

    private static String cycleMode(String cur, String[] opts, boolean back) {
        int i = 0;
        for (int k = 0; k < opts.length; k++) {
            if (Objects.equals(opts[k], cur)) {
                i = k;
            }
        }
        i = (i + (back ? opts.length - 1 : 1)) % opts.length;
        return opts[i];
    }

    private static String node(String rank) {
        return rank.contains(".") ? rank : "group." + rank;
    }

    /**
     * The flag table (16 flags per page). Every flag has two slots: the icon (name and info) and the state next
     * to it (gray = default, green = allowed, red = denied). Left click = next state, right click = previous
     * state, shift-click = ranks that may do it anyway.
     */
    private void openFlags(Player p, Scope s) {
        int pages = (FLAGS.size() + PER_PAGE - 1) / PER_PAGE;
        s.page = Math.max(0, Math.min(s.page, pages - 1));
        Gui g = new Gui(6, s.title + " (" + (s.page + 1) + "/" + pages + ")");
        int start = s.page * PER_PAGE;
        for (int n = 0; n < PER_PAGE && start + n < FLAGS.size(); n++) {
            FlagDef f = FLAGS.get(start + n);
            Boolean cur = s.flags.get(f.key());
            int slot = (n / 4) * 9 + (n % 4) * 2;
            boolean inRegion = s.region != null;
            Boolean parentValue = f.parent() == null ? null : s.flags.get(f.parent());
            boolean effective = cur != null ? cur
                    : (parentValue != null ? parentValue : (!inRegion || (f.parent() != null
                    ? BY_KEY.get(f.parent()).regionDefault() : f.regionDefault())));
            Consumer<InventoryClickEvent> click = e -> {
                if (e.isShiftClick()) {
                    if (f.actor()) {
                        openRanks(p, s, f);
                    } else {
                        p.sendMessage(Gui.gray("Ranks only work for things a player does. This flag applies to everyone."));
                    }
                    return;
                }
                Boolean nv = e.isRightClick() ? prev(cur) : next(cur);
                if (nv == null) {
                    s.flags.remove(f.key());
                } else {
                    s.flags.put(f.key(), nv);
                }
                save();
                openFlags(p, s);
            };
            Set<String> rs = s.ranks.get(f.key());
            String rankLine = !f.actor() ? "Applies to everyone"
                    : (rs == null || rs.isEmpty() ? "Ranks: none (shift-click to add)"
                    : "Ranks: " + String.join(", ", rs));
            g.set(slot, Gui.item(f.icon(), f.label(), f.info(),
                    f.membersBypass() ? "Region members are never blocked" : "Region members are blocked too",
                    rankLine,
                    "Left: next  |  Right: back  |  Shift: ranks"), click);
            Material m = cur == null ? Material.GRAY_STAINED_GLASS_PANE
                    : (cur ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE);
            String state = cur == null ? "Default (" + (effective ? "allowed" : "denied") + ")"
                    : (cur ? "Allowed" : "Denied");
            g.set(slot + 1, Gui.item(m, f.label() + ": " + state,
                    "Left: next  |  Right: back  |  Shift: ranks"), click);
        }
        g.set(36, Gui.item(Material.LAVA_BUCKET, "Reset all flags and ranks",
                "Shift-click to set everything to default"), e -> {
            if (!e.isShiftClick()) {
                p.sendMessage(Gui.gray("Shift-click to reset."));
                return;
            }
            s.flags.clear();
            s.ranks.clear();
            save();
            openFlags(p, s);
        });
        if (s.region != null) {
            Region region = s.region;
            g.set(38, Gui.item(Material.OAK_SIGN, "Greeting",
                    region.greeting.isEmpty() ? "Not set" : region.greeting,
                    "Shown when a player walks in", "Click to change"), e ->
                    plugin.prompts().ask(p, "Type the greeting (& color codes work, 'off' removes it)", text -> {
                        if (text != null) {
                            region.greeting = text.equalsIgnoreCase("off") ? "" : text;
                            save();
                        }
                        openFlags(p, s);
                    }));
            g.set(39, Gui.item(Material.SPRUCE_SIGN, "Farewell",
                    region.farewell.isEmpty() ? "Not set" : region.farewell,
                    "Shown when a player walks out", "Click to change"), e ->
                    plugin.prompts().ask(p, "Type the farewell (& color codes work, 'off' removes it)", text -> {
                        if (text != null) {
                            region.farewell = text.equalsIgnoreCase("off") ? "" : text;
                            save();
                        }
                        openFlags(p, s);
                    }));
            g.set(41, Gui.item(Material.COMPARATOR, "Priority: " + region.priority,
                    "Overlapping regions: the higher number wins",
                    "Left click: +1  |  Right click: -1"), e -> {
                region.priority += e.isRightClick() ? -1 : 1;
                save();
                openFlags(p, s);
            });
        }
        if (s.world != null) {
            String w = s.world;
            String t = worldTime.get(w);
            g.set(38, Gui.item(t == null ? Material.CLOCK : (t.equals("day") ? Material.SUNFLOWER : Material.INK_SAC),
                    "Time: " + (t == null ? "normal" : (t.equals("day") ? "always day" : "always night")),
                    "Left click: next  |  Right click: back",
                    "Does not change the daylight cycle rule"), e -> {
                String nt = cycleMode(worldTime.get(w), TIME_MODES, e.isRightClick());
                if (nt == null) {
                    worldTime.remove(w);
                } else {
                    worldTime.put(w, nt);
                }
                save();
                applyLocks();
                openFlags(p, s);
            });
            String wt = worldWeather.get(w);
            g.set(39, Gui.item(wt == null ? Material.BUCKET : (wt.equals("sun") ? Material.YELLOW_DYE : Material.WATER_BUCKET),
                    "Weather: " + (wt == null ? "normal" : (wt.equals("sun") ? "always sun" : "always rain")),
                    "Left click: next  |  Right click: back"), e -> {
                String nw = cycleMode(worldWeather.get(w), WEATHER_MODES, e.isRightClick());
                if (nw == null) {
                    worldWeather.remove(w);
                } else {
                    worldWeather.put(w, nw);
                }
                save();
                applyLocks();
                openFlags(p, s);
            });
        }
        if (s.page > 0) {
            g.set(45, Gui.item(Material.ARROW, "Previous page"), e -> {
                s.page--;
                openFlags(p, s);
            });
        }
        if (s.page < pages - 1) {
            g.set(53, Gui.item(Material.ARROW, "Next page"), e -> {
                s.page++;
                openFlags(p, s);
            });
        }
        g.set(49, Gui.item(Material.OAK_DOOR, "Back"), e -> s.back.run());
        g.open(p);
    }

    /** The ranks that may do this even where it is denied. */
    private void openRanks(Player p, Scope s, FlagDef f) {
        Gui g = new Gui(6, "Ranks: " + f.label());
        Set<String> set = s.ranks.computeIfAbsent(f.key(), k -> new LinkedHashSet<>());
        int slot = 0;
        for (String r : new ArrayList<>(set)) {
            if (slot >= 45) {
                break;
            }
            g.set(slot++, Gui.item(Material.NAME_TAG, r,
                    "Needs the permission: " + node(r), "Click to remove"), e -> {
                set.remove(r);
                save();
                openRanks(p, s, f);
            });
        }
        g.set(45, Gui.item(Material.OAK_DOOR, "Back"), e -> openFlags(p, s));
        g.set(49, Gui.item(Material.EMERALD, "Add a rank",
                "Type a LuckPerms group, for example: mod",
                "Or a permission node, for example: my.perm",
                "These players may do \"" + f.label() + "\" here even if it is denied"), e ->
                plugin.prompts().ask(p, "Type the LuckPerms group (e.g. mod) or a permission node", text -> {
                    if (text != null) {
                        String clean = text.toLowerCase(Locale.ROOT).replace(" ", "");
                        if (!clean.isEmpty()) {
                            set.add(clean);
                            save();
                        }
                    }
                    openRanks(p, s, f);
                }));
        g.open(p);
    }

    private void openRegion(Player p, Region r) {
        Gui g = new Gui(4, "Region: " + r.name);
        g.set(11, Gui.item(Material.WRITABLE_BOOK, "Flags (" + r.flags.size() + " set)",
                "Table with every flag", "Ranks, greeting, farewell, priority", "Click to open"),
                e -> openFlags(p, new Scope("Flags: " + r.name, r.flags, r.ranks, r, null, () -> openRegion(p, r))));
        g.set(13, Gui.item(Material.PLAYER_HEAD, "Members (" + r.members.size() + ")", "Click to edit"),
                e -> openMembers(p, r));
        g.set(15, Gui.item(Material.ENDER_PEARL, "Teleport to the region"), e -> {
            World w = Bukkit.getWorld(r.world);
            if (w == null) {
                p.sendMessage(Gui.gray("This world is not loaded."));
                return;
            }
            int cx = (r.minX + r.maxX) / 2;
            int cz = (r.minZ + r.maxZ) / 2;
            p.teleport(new Location(w, cx + 0.5, w.getHighestBlockYAt(cx, cz) + 1, cz + 0.5));
        });
        g.set(20, Gui.item(Material.COMPASS, "Use the current selection", "Moves the region to your two positions"), e -> {
            Location[] s = selection(p);
            if (s != null) {
                apply(r, s);
                save();
                p.sendMessage(Gui.gray("Region updated."));
                openRegion(p, r);
            }
        });
        g.set(24, Gui.item(Material.TNT, "Delete region", "Shift-click to delete"), e -> {
            if (!e.isShiftClick()) {
                p.sendMessage(Gui.gray("Shift-click to delete."));
                return;
            }
            regions.remove(r.name);
            save();
            openList(p);
        });
        g.set(31, Gui.item(Material.OAK_DOOR, "Back"), e -> openList(p));
        g.open(p);
    }

    private void openMembers(Player p, Region r) {
        Gui g = new Gui(6, "Members: " + r.name);
        int slot = 0;
        for (String m : new ArrayList<>(r.members)) {
            if (slot >= 45) {
                break;
            }
            g.set(slot++, Gui.item(Material.PAPER, m, "Click to remove"), e -> {
                r.members.remove(m);
                save();
                openMembers(p, r);
            });
        }
        g.set(45, Gui.item(Material.OAK_DOOR, "Back"), e -> openRegion(p, r));
        g.set(49, Gui.item(Material.EMERALD, "Add a player"), e ->
                plugin.prompts().ask(p, "Type the player name", name -> {
                    if (name != null) {
                        r.members.add(name.toLowerCase(Locale.ROOT));
                        save();
                    }
                    openMembers(p, r);
                }));
        g.open(p);
    }

    // ---------------------------------------------------------------- flag logic

    /** All regions at this place, the one with the highest priority first. */
    private List<Region> at(Location l) {
        List<Region> out = new ArrayList<>();
        for (Region r : regions.values()) {
            if (r.contains(l)) {
                out.add(r);
            }
        }
        out.sort(Comparator.comparingInt((Region r) -> r.priority).reversed());
        return out;
    }

    /** The value of a flag at a place: region (highest priority that sets it), then world, then the default. */
    private boolean value(Location l, String key) {
        FlagDef f = BY_KEY.get(key);
        String parent = f == null ? null : f.parent();
        List<Region> in = at(l);
        for (Region r : in) {
            Boolean b = r.flags.get(key);
            if (b == null && parent != null) {
                b = r.flags.get(parent);
            }
            if (b != null) {
                return b;
            }
        }
        World w = l.getWorld();
        if (w != null) {
            Map<String, Boolean> wf = worldFlags.get(w.getName());
            if (wf != null) {
                Boolean b = wf.get(key);
                if (b == null && parent != null) {
                    b = wf.get(parent);
                }
                if (b != null) {
                    return b;
                }
            }
        }
        if (in.isEmpty() || f == null) {
            return true;
        }
        FlagDef d = parent != null ? BY_KEY.get(parent) : f;
        return d == null || d.regionDefault();
    }

    private static void addRanks(Set<String> out, Map<String, Set<String>> m, String key, String parent) {
        if (m == null) {
            return;
        }
        Set<String> a = m.get(key);
        if (a != null) {
            out.addAll(a);
        }
        if (parent != null) {
            Set<String> b = m.get(parent);
            if (b != null) {
                out.addAll(b);
            }
        }
    }

    /** Ranks that may do this flag at this place (regions here + the world). */
    private Set<String> ranksAt(Location l, String key) {
        FlagDef f = BY_KEY.get(key);
        String parent = f == null ? null : f.parent();
        Set<String> out = new LinkedHashSet<>();
        for (Region r : at(l)) {
            addRanks(out, r.ranks, key, parent);
        }
        if (l.getWorld() != null) {
            addRanks(out, worldRanks.get(l.getWorld().getName()), key, parent);
        }
        return out;
    }

    private static boolean hasRank(Player p, Set<String> ranks) {
        for (String r : ranks) {
            if (p.hasPermission(node(r))) {
                return true;
            }
        }
        return false;
    }

    /**
     * False if the flag is denied here and the player is no admin (neptunguard.bypass), no member of a region
     * here and has none of the ranks that were given for this flag.
     */
    private boolean allowed(Player p, Location l, String key) {
        if (p.hasPermission("neptunguard.bypass")) {
            return true;
        }
        if (value(l, key)) {
            return true;
        }
        FlagDef f = BY_KEY.get(key);
        if (f != null && f.membersBypass()) {
            String name = p.getName().toLowerCase(Locale.ROOT);
            for (Region r : at(l)) {
                if (r.members.contains(name)) {
                    return true;
                }
            }
        }
        return f != null && f.actor() && hasRank(p, ranksAt(l, key));
    }

    private void deny(Player p) {
        p.sendActionBar(Component.text("You can't do that here."));
    }

    // ---------------------------------------------------------------- protection: blocks

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!allowed(e.getPlayer(), e.getBlock().getLocation(), "break")) {
            e.setCancelled(true);
            deny(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!allowed(e.getPlayer(), e.getBlock().getLocation(), "place")) {
            e.setCancelled(true);
            deny(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (!allowed(e.getPlayer(), e.getBlock().getLocation(), "place")) {
            e.setCancelled(true);
            deny(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (!allowed(e.getPlayer(), e.getBlock().getLocation(), "break")) {
            e.setCancelled(true);
            deny(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSign(SignChangeEvent e) {
        if (!allowed(e.getPlayer(), e.getBlock().getLocation(), "signs")) {
            e.setCancelled(true);
            deny(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null || isWand(e.getItem())) {
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.PHYSICAL) {
            return;
        }
        Player p = e.getPlayer();
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && b.getType() == Material.RESPAWN_ANCHOR
                && b.getWorld().getEnvironment() != World.Environment.NETHER
                && !allowed(p, b.getLocation(), "anchor")) {
            e.setCancelled(true);
            deny(p);
            return;
        }
        String flag = e.getAction() == Action.RIGHT_CLICK_BLOCK && b.getState() instanceof Container
                ? "chests" : "interact";
        if (!allowed(p, b.getLocation(), flag)) {
            e.setCancelled(true);
            deny(p);
        }
    }

    // ---------------------------------------------------------------- protection: damage

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityHit(EntityDamageByEntityEvent e) {
        Entity victim = e.getEntity();
        Entity damager = e.getDamager();
        Location where = victim.getLocation();

        if ((damager instanceof EnderCrystal) && !value(where, "crystaldamage")) {
            e.setCancelled(true);
            return;
        }
        if ((damager instanceof Wither || damager instanceof WitherSkull) && !value(where, "witherdamage")) {
            e.setCancelled(true);
            return;
        }
        if (!(victim instanceof Player)) {
            return;
        }
        Player attacker = null;
        boolean mob = false;
        if (damager instanceof Player p) {
            attacker = p;
        } else if (damager instanceof Projectile pr) {
            if (pr.getShooter() instanceof Player p) {
                attacker = p;
            } else if (pr.getShooter() instanceof Mob) {
                mob = true;
            }
        } else if (damager instanceof Mob) {
            mob = true;
        }
        if (attacker != null && !allowed(attacker, where, "pvp")) {
            e.setCancelled(true);
            deny(attacker);
        } else if (mob && !value(where, "mobdamage")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAnyDamage(EntityDamageEvent e) {
        Entity en = e.getEntity();
        EntityDamageEvent.DamageCause c = e.getCause();
        if (en instanceof LivingEntity
                && (c == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || c == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION)
                && !value(en.getLocation(), "explosiondamage")) {
            e.setCancelled(true);
            return;
        }
        if (!(en instanceof Player p)) {
            return;
        }
        if (!value(p.getLocation(), "damage")
                || (c == EntityDamageEvent.DamageCause.FALL && !value(p.getLocation(), "falldamage"))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && e.getFoodLevel() < p.getFoodLevel()
                && !value(p.getLocation(), "hunger")) {
            e.setCancelled(true);
        }
    }

    // ---------------------------------------------------------------- protection: world

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        Entity src = e.getEntity();
        if (src instanceof EnderCrystal && !value(e.getLocation(), "crystaldamage")) {
            e.blockList().clear();
        } else if ((src instanceof WitherSkull || src instanceof Wither) && !value(e.getLocation(), "witherdamage")) {
            e.blockList().clear();
        }
        e.blockList().removeIf(b -> !value(b.getLocation(), "explosions"));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> !value(b.getLocation(), "explosions"));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWitherBreak(EntityChangeBlockEvent e) {
        if (e.getEntity() instanceof Wither && !value(e.getBlock().getLocation(), "witherdamage")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL && !value(e.getLocation(), "mobs")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof Player) && !value(e.getEntity().getLocation(), "mobdrops")) {
            e.getDrops().clear();
            e.setDroppedExp(0);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        if (!value(e.getBlock().getLocation(), "fire")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        BlockIgniteEvent.IgniteCause c = e.getCause();
        boolean natural = c == BlockIgniteEvent.IgniteCause.SPREAD || c == BlockIgniteEvent.IgniteCause.LAVA
                || c == BlockIgniteEvent.IgniteCause.LIGHTNING;
        if (natural && !value(e.getBlock().getLocation(), "fire")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLeaves(LeavesDecayEvent e) {
        if (!value(e.getBlock().getLocation(), "leafdecay")) {
            e.setCancelled(true);
        }
    }

    /** "Always sun": rain cannot start. ("Always rain" is kept by the timer.) */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWeather(WeatherChangeEvent e) {
        if (e.toWeatherState() && "sun".equals(worldWeather.get(e.getWorld().getName()))) {
            e.setCancelled(true);
        }
    }

    // ---------------------------------------------------------------- protection: items and walking

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (!allowed(e.getPlayer(), e.getPlayer().getLocation(), "itemdrop")) {
            e.setCancelled(true);
            deny(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && !allowed(p, p.getLocation(), "itempickup")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPearl(PlayerTeleportEvent e) {
        if (e.getCause() != PlayerTeleportEvent.TeleportCause.ENDER_PEARL || e.getTo() == null) {
            return;
        }
        if (!allowed(e.getPlayer(), e.getFrom(), "enderpearl") || !allowed(e.getPlayer(), e.getTo(), "enderpearl")) {
            e.setCancelled(true);
            deny(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null || (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()
                && from.getWorld() == to.getWorld())) {
            return;
        }
        Player p = e.getPlayer();
        // only block walking IN, so nobody gets locked inside
        if (!allowed(p, to, "entry") && allowed(p, from, "entry")) {
            e.setCancelled(true);
            p.sendActionBar(Component.text("You can't enter this area."));
            return;
        }
        List<Region> a = at(from);
        List<Region> b = at(to);
        Region oldTop = a.isEmpty() ? null : a.get(0);
        Region newTop = b.isEmpty() ? null : b.get(0);
        if (oldTop == newTop) {
            return;
        }
        if (oldTop != null && !oldTop.farewell.isEmpty()) {
            p.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(oldTop.farewell));
        }
        if (newTop != null && !newTop.greeting.isEmpty()) {
            p.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(newTop.greeting));
        }
    }

    // ---------------------------------------------------------------- protection: more player actions

    /** The player behind a hit (direct or with a projectile), or null. */
    private static Player playerBehind(Entity damager) {
        if (damager instanceof Player p) {
            return p;
        }
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Player p) {
            return p;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAnimalHit(EntityDamageByEntityEvent e) {
        Player attacker = playerBehind(e.getDamager());
        if (attacker == null) {
            return;
        }
        Entity victim = e.getEntity();
        String flag = null;
        if (victim instanceof Animals) {
            flag = "animals";
        } else if (victim instanceof ArmorStand || victim instanceof Hanging) {
            flag = "frames";
        }
        if (flag != null && !allowed(attacker, victim.getLocation(), flag)) {
            e.setCancelled(true);
            deny(attacker);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent e) {
        Player p = playerBehind(e.getRemover());
        if (p != null && !allowed(p, e.getEntity().getLocation(), "frames")) {
            e.setCancelled(true);
            deny(p);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onStandManipulate(PlayerArmorStandManipulateEvent e) {
        if (!allowed(e.getPlayer(), e.getRightClicked().getLocation(), "frames")) {
            e.setCancelled(true);
            deny(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityClick(PlayerInteractEntityEvent e) {
        Entity target = e.getRightClicked();
        String flag = null;
        if (target instanceof AbstractVillager) {
            flag = "villagers";
        } else if (target instanceof Hanging || target instanceof ArmorStand) {
            flag = "frames";
        }
        if (flag != null && !allowed(e.getPlayer(), target.getLocation(), flag)) {
            e.setCancelled(true);
            deny(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicle(VehicleEnterEvent e) {
        if (e.getEntered() instanceof Player p && !allowed(p, e.getVehicle().getLocation(), "vehicles")) {
            e.setCancelled(true);
            deny(p);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onGlide(EntityToggleGlideEvent e) {
        if (e.isGliding() && e.getEntity() instanceof Player p && !allowed(p, p.getLocation(), "elytra")) {
            e.setCancelled(true);
            deny(p);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommandUse(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!allowed(p, p.getLocation(), "commands")) {
            e.setCancelled(true);
            deny(p);
        }
    }

    /** Mobs (not the wither, it has its own flag) changing blocks: endermen, ravagers, sheep ... */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMobGrief(EntityChangeBlockEvent e) {
        Entity en = e.getEntity();
        if (en instanceof Mob && !(en instanceof Wither) && !value(e.getBlock().getLocation(), "mobgriefing")) {
            e.setCancelled(true);
        }
    }
}
