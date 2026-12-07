package de.neptun.crates;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Storage, keys (item and virtual), idle particle shapes, previews and the opening animations. */
public class Crates implements Listener {

    public static final String[] SHAPES = {"RING", "HELIX", "SPIRAL", "SPHERE", "VORTEX", "PULSE", "RAIN", "BEAM", "ORBIT"};
    public static final String[] ANIMATIONS = {"INSTANT", "ROULETTE", "SPARK"};
    public static final String[] KEY_MODES = {"PHYSICAL", "VIRTUAL", "BOTH"};

    /** Colors for the DUST particle (name -> RGB). A crate can also use any #RRGGBB. */
    public static final Map<String, int[]> COLORS = new LinkedHashMap<>();

    static {
        COLORS.put("WHITE", new int[]{255, 255, 255});
        COLORS.put("RED", new int[]{255, 40, 40});
        COLORS.put("ORANGE", new int[]{255, 140, 0});
        COLORS.put("YELLOW", new int[]{255, 230, 0});
        COLORS.put("LIME", new int[]{80, 255, 60});
        COLORS.put("AQUA", new int[]{0, 230, 255});
        COLORS.put("BLUE", new int[]{40, 90, 255});
        COLORS.put("PURPLE", new int[]{170, 60, 255});
        COLORS.put("PINK", new int[]{255, 100, 200});
        COLORS.put("BLACK", new int[]{20, 20, 20});
    }

    /** Candidates for the particle list. Names that do not exist on this server version are skipped. */
    private static final String[] PARTICLE_CANDIDATES = {
            "END_ROD", "FLAME", "SOUL_FIRE_FLAME", "SOUL", "HEART", "NOTE", "CRIT", "ENCHANTED_HIT", "ENCHANT",
            "PORTAL", "REVERSE_PORTAL", "CLOUD", "SNOWFLAKE", "ELECTRIC_SPARK", "TOTEM_OF_UNDYING",
            "HAPPY_VILLAGER", "ANGRY_VILLAGER", "FIREWORK", "WITCH", "LAVA", "GLOW", "WAX_ON", "WAX_OFF", "SCRAPE",
            "CHERRY_LEAVES", "SPORE_BLOSSOM_AIR", "WHITE_ASH", "ASH", "SMALL_FLAME", "DRIPPING_OBSIDIAN_TEAR",
            "FALLING_NECTAR", "SCULK_SOUL", "SCULK_CHARGE_POP", "DUST", "REDSTONE", "SMOKE", "LARGE_SMOKE", "SNEEZE",
            "BUBBLE", "BUBBLE_POP", "SPLASH", "DRIPPING_LAVA", "DRIPPING_WATER", "DRIPPING_HONEY", "CRIMSON_SPORE",
            "WARPED_SPORE", "SQUID_INK", "GLOW_SQUID_INK", "DRAGON_BREATH", "SPIT", "NAUTILUS", "COMPOSTER",
            "FIREFLY", "TRIAL_SPAWNER_DETECTION", "VAULT_CONNECTION", "OMINOUS_SPAWNING", "INFESTED", "RAID_OMEN",
            "TRIAL_OMEN", "EGG_CRACK", "SONIC_BOOM", "GUST_EMITTER_SMALL", "BUBBLE_COLUMN_UP", "CAMPFIRE_COSY_SMOKE"
    };

    private static class Session {
        final Crate crate;
        final Crate.Reward win;
        boolean done;

        Session(Crate crate, Crate.Reward win) {
            this.crate = crate;
            this.win = win;
        }
    }

    private final NeptunCrates plugin;
    private final File file;
    private final NamespacedKey keyId;
    private final VirtualKeys vkeys;
    private final Map<String, Crate> crates = new LinkedHashMap<>();
    private final List<String> particles = new ArrayList<>();
    private final Map<String, Particle> particleCache = new HashMap<>();
    private final Map<UUID, String> placing = new HashMap<>();
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<UUID, BukkitRunnable> previews = new HashMap<>();
    private final Map<String, Long> lastOpen = new HashMap<>();
    private int tick;

    public Crates(NeptunCrates plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "crates.yml");
        this.keyId = new NamespacedKey(plugin.host(), "crate-key");
        this.vkeys = new VirtualKeys(plugin);
        for (String n : PARTICLE_CANDIDATES) {
            if (usable(particle(n)) && !particles.contains(n)) {
                particles.add(n);
            }
        }
        load();
    }

    public void start() {
        long period = Math.max(1, plugin.getConfig().getLong("effects.tick-interval", 2L));
        Bukkit.getScheduler().runTaskTimer(plugin.host(), this::effects, 20L, period);
    }

    public Map<String, Crate> all() {
        return crates;
    }

    public List<String> particleNames() {
        return particles;
    }

    public VirtualKeys virtualKeys() {
        return vkeys;
    }

    // ---------------------------------------------------------------- particles

    /**
     * Looks a particle up by name. Uses reflection on the constant, so this works whether Particle is an
     * enum (older servers) or a class with constants (newer servers).
     */
    public Particle particle(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        String n = name.toUpperCase(Locale.ROOT);
        if (particleCache.containsKey(n)) {
            return particleCache.get(n);
        }
        Particle found = null;
        try {
            Object o = Particle.class.getField(n).get(null);
            if (o instanceof Particle pp) {
                found = pp;
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            found = null;
        }
        particleCache.put(n, found);
        return found;
    }

    /** Only particles without extra data, and DUST (which gets the crate color). */
    private static boolean usable(Particle p) {
        if (p == null) {
            return false;
        }
        try {
            Class<?> t = p.getDataType();
            return t == Void.class || t == Particle.DustOptions.class;
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }

    private static Color dustColor(Crate c) {
        String s = c.color == null ? "WHITE" : c.color.trim();
        if (s.startsWith("#") && s.length() == 7) {
            try {
                return Color.fromRGB(Integer.parseInt(s.substring(1), 16));
            } catch (IllegalArgumentException ex) {
                return Color.WHITE;
            }
        }
        int[] rgb = COLORS.get(s.toUpperCase(Locale.ROOT));
        return rgb == null ? Color.WHITE : Color.fromRGB(rgb[0], rgb[1], rgb[2]);
    }

    /** One particle at one place. only != null: shown to that player only (previews). */
    private static void emit(Particle p, Location l, Crate c, Player only) {
        try {
            Class<?> t = p.getDataType();
            if (t == Particle.DustOptions.class) {
                Particle.DustOptions o = new Particle.DustOptions(dustColor(c), (float) Math.max(0.2, c.dustSize));
                if (only != null) {
                    only.spawnParticle(p, l, 1, 0, 0, 0, 0, o);
                } else {
                    l.getWorld().spawnParticle(p, l, 1, 0, 0, 0, 0, o);
                }
            } else if (t == Void.class) {
                if (only != null) {
                    only.spawnParticle(p, l, 1, 0, 0, 0, 0);
                } else {
                    l.getWorld().spawnParticle(p, l, 1, 0, 0, 0, 0);
                }
            }
        } catch (RuntimeException ignored) {
            // particle not supported on this version
        }
    }

    /** Draws one frame of the crate's shape. Used for idle effects, previews and the SPARK animation. */
    public static void shape(Crate c, Particle p, Location base, int t, Player only) {
        int d = Math.max(1, Math.min(5, c.density));
        double k = c.radius / 1.2;
        double h = c.height / 2.0;
        double a = t * 0.25 * c.speed;
        int ts = (int) (t * c.speed);
        switch (c.shape) {
            case "HELIX" -> {
                double y = (ts % 40) / 40.0 * 2.0 * h;
                int strands = 1 + d;
                for (int s = 0; s < strands; s++) {
                    double ang = a + s * Math.PI * 2 / strands;
                    emit(p, base.clone().add(Math.cos(ang) * 0.9 * k, y, Math.sin(ang) * 0.9 * k), c, only);
                }
            }
            case "SPIRAL" -> {
                for (int i = 0; i < 16 * d; i++) {
                    double ii = i / (double) d;
                    double y = ii * 0.12 * h;
                    double ang = a + ii * 0.5;
                    double r = (0.3 + ii * 0.12 * 0.4) * k;
                    emit(p, base.clone().add(Math.cos(ang) * r, y, Math.sin(ang) * r), c, only);
                }
            }
            case "SPHERE" -> {
                ThreadLocalRandom rnd = ThreadLocalRandom.current();
                for (int i = 0; i < 6 * d; i++) {
                    double u = rnd.nextDouble() * Math.PI * 2;
                    double v = Math.acos(2 * rnd.nextDouble() - 1);
                    double r = 1.3 * k;
                    emit(p, base.clone().add(Math.sin(v) * Math.cos(u) * r, Math.cos(v) * r * h + h,
                            Math.sin(v) * Math.sin(u) * r), c, only);
                }
            }
            case "VORTEX" -> {
                for (int i = 0; i < 10 * d; i++) {
                    double ii = i / (double) d;
                    double y = ii * 0.2 * h;
                    double ang = -a * 2 + ii * 0.8;
                    double r = (0.2 + ii * 0.2 * 0.5) * k;
                    emit(p, base.clone().add(Math.cos(ang) * r, y, Math.sin(ang) * r), c, only);
                }
            }
            case "PULSE" -> {
                double r = (0.3 + (ts % 30) / 30.0 * 2.0) * k;
                int n = 16 * d;
                for (int i = 0; i < n; i++) {
                    double ang = i * Math.PI * 2 / n;
                    emit(p, base.clone().add(Math.cos(ang) * r, 0.1, Math.sin(ang) * r), c, only);
                }
            }
            case "RAIN" -> {
                ThreadLocalRandom rnd = ThreadLocalRandom.current();
                double w = 1.2 * k;
                for (int i = 0; i < 4 * d; i++) {
                    emit(p, base.clone().add(rnd.nextDouble(-w, w), rnd.nextDouble(0.2, 2.5 * h),
                            rnd.nextDouble(-w, w)), c, only);
                }
            }
            case "BEAM" -> {
                int n = 8 * d;
                for (int i = 0; i < n; i++) {
                    emit(p, base.clone().add(0, i * (2.0 * h) / n, 0), c, only);
                }
            }
            case "ORBIT" -> {
                int orbs = 2 * d;
                for (int s = 0; s < orbs; s++) {
                    double ang = a * 2 + s * Math.PI * 2 / orbs;
                    double y = h + Math.sin(a + s) * 0.5 * h;
                    emit(p, base.clone().add(Math.cos(ang) * k, y, Math.sin(ang) * k), c, only);
                }
            }
            default -> {
                int n = 12 * d;
                for (int i = 0; i < n; i++) {
                    double ang = a + i * Math.PI * 2 / n;
                    emit(p, base.clone().add(Math.cos(ang) * 1.2 * k, 0.2, Math.sin(ang) * 1.2 * k), c, only);
                }
            }
        }
    }

    /**
     * Shows the crate effect in front of the player (only he sees it) for a few seconds,
     * then runs "after" (usually: open the menu again).
     */
    public void preview(Player p, Crate c, String particleName, Runnable after) {
        Particle part = particle(particleName);
        stopPreview(p.getUniqueId());
        if (!usable(part)) {
            plugin.msg(p, "preview-unsupported");
            if (after != null) {
                after.run();
            }
            return;
        }
        p.closeInventory();
        Location loc = p.getLocation();
        Vector dir = loc.getDirection().clone();
        dir.setY(0);
        if (dir.lengthSquared() < 0.01) {
            dir = new Vector(0, 0, 1);
        }
        dir.normalize().multiply(3.0);
        Location base = loc.clone().add(dir).add(0, 0.1, 0);
        int seconds = Math.max(2, plugin.getConfig().getInt("preview.seconds", 6));
        int frames = seconds * 10;
        plugin.msg(p, "preview-start", "%particle%", particleName, "%seconds%", String.valueOf(seconds));
        BukkitRunnable run = new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline()) {
                    cancel();
                    previews.remove(p.getUniqueId());
                    return;
                }
                t++;
                shape(c, part, base, t, p);
                if (t >= frames) {
                    cancel();
                    previews.remove(p.getUniqueId());
                    if (after != null) {
                        after.run();
                    }
                }
            }
        };
        previews.put(p.getUniqueId(), run);
        run.runTaskTimer(plugin.host(), 2L, 2L);
    }

    private void stopPreview(UUID id) {
        BukkitRunnable r = previews.remove(id);
        if (r != null) {
            try {
                r.cancel();
            } catch (IllegalStateException ignored) {
                // already finished
            }
        }
    }

    // ---------------------------------------------------------------- storage

    public void load() {
        crates.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = y.getConfigurationSection("crates");
        if (sec == null) {
            return;
        }
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            Crate c = new Crate(id);
            c.name = s.getString("name", id);
            c.enabled = s.getBoolean("enabled", true);
            c.placed = s.getBoolean("placed", false);
            c.world = s.getString("world", "");
            c.x = s.getInt("x");
            c.y = s.getInt("y");
            c.z = s.getInt("z");
            c.particle = s.getString("particle", plugin.getConfig().getString("defaults.particle", "END_ROD"));
            c.shape = s.getString("shape", plugin.getConfig().getString("defaults.shape", "RING"));
            c.animation = s.getString("animation", plugin.getConfig().getString("defaults.animation", "ROULETTE"));
            c.radius = clamp(s.getDouble("radius", plugin.getConfig().getDouble("defaults.radius", 1.2)), 0.3, 5.0);
            c.height = clamp(s.getDouble("height", plugin.getConfig().getDouble("defaults.height", 2.0)), 0.3, 6.0);
            c.speed = clamp(s.getDouble("speed", plugin.getConfig().getDouble("defaults.speed", 1.0)), 0.2, 4.0);
            c.density = (int) clamp(s.getInt("density", plugin.getConfig().getInt("defaults.density", 1)), 1, 5);
            c.color = s.getString("color", plugin.getConfig().getString("defaults.color", "WHITE"));
            c.dustSize = clamp(s.getDouble("dust-size", plugin.getConfig().getDouble("defaults.dust-size", 1.2)), 0.2, 4.0);
            c.keyMode = s.getString("key.mode", plugin.getConfig().getString("defaults.key-mode", "BOTH"));
            if (!isOneOf(KEY_MODES, c.keyMode)) {
                c.keyMode = "BOTH";
            }
            c.keyItem = s.getItemStack("key.item");
            c.keyCost = (int) clamp(s.getInt("key.cost", 1), 1, 64);
            c.keyAnyItem = s.getBoolean("key.any-item", false);
            c.permission = s.getString("permission", "");
            c.cooldown = Math.max(0, s.getInt("cooldown", 0));
            c.broadcast = s.getBoolean("broadcast", plugin.getConfig().getBoolean("defaults.broadcast", false));
            ConfigurationSection rs = s.getConfigurationSection("rewards");
            if (rs != null) {
                for (String k : rs.getKeys(false)) {
                    ConfigurationSection r = rs.getConfigurationSection(k);
                    if (r == null) {
                        continue;
                    }
                    ItemStack it = r.getItemStack("item");
                    if (it != null && !it.getType().isAir()) {
                        Crate.Reward rw = new Crate.Reward(it, Math.max(1, r.getInt("weight", 1)));
                        rw.command = r.getString("command", "");
                        rw.give = r.getBoolean("give", true);
                        c.rewards.add(rw);
                    }
                }
            }
            crates.put(id, c);
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Crate c : crates.values()) {
            String b = "crates." + c.id + ".";
            y.set(b + "name", c.name);
            y.set(b + "enabled", c.enabled);
            y.set(b + "placed", c.placed);
            y.set(b + "world", c.world);
            y.set(b + "x", c.x);
            y.set(b + "y", c.y);
            y.set(b + "z", c.z);
            y.set(b + "particle", c.particle);
            y.set(b + "shape", c.shape);
            y.set(b + "animation", c.animation);
            y.set(b + "radius", c.radius);
            y.set(b + "height", c.height);
            y.set(b + "speed", c.speed);
            y.set(b + "density", c.density);
            y.set(b + "color", c.color);
            y.set(b + "dust-size", c.dustSize);
            y.set(b + "key.mode", c.keyMode);
            y.set(b + "key.item", c.keyItem);
            y.set(b + "key.cost", c.keyCost);
            y.set(b + "key.any-item", c.keyAnyItem);
            y.set(b + "permission", c.permission);
            y.set(b + "cooldown", c.cooldown);
            y.set(b + "broadcast", c.broadcast);
            for (int i = 0; i < c.rewards.size(); i++) {
                Crate.Reward r = c.rewards.get(i);
                y.set(b + "rewards." + i + ".item", r.item);
                y.set(b + "rewards." + i + ".weight", r.weight);
                y.set(b + "rewards." + i + ".command", r.command);
                y.set(b + "rewards." + i + ".give", r.give);
            }
        }
        try {
            file.getParentFile().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("[crates] Could not save crates.yml: " + ex.getMessage());
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static boolean isOneOf(String[] arr, String v) {
        for (String s : arr) {
            if (s.equals(v)) {
                return true;
            }
        }
        return false;
    }

    public Crate create(String rawName) {
        String id = rawName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
        if (id.isEmpty() || crates.containsKey(id)) {
            return null;
        }
        Crate c = new Crate(id);
        c.name = rawName.trim().isEmpty() ? id : rawName.trim();
        c.particle = plugin.getConfig().getString("defaults.particle", "END_ROD");
        c.shape = plugin.getConfig().getString("defaults.shape", "RING");
        c.animation = plugin.getConfig().getString("defaults.animation", "ROULETTE");
        c.radius = clamp(plugin.getConfig().getDouble("defaults.radius", 1.2), 0.3, 5.0);
        c.height = clamp(plugin.getConfig().getDouble("defaults.height", 2.0), 0.3, 6.0);
        c.speed = clamp(plugin.getConfig().getDouble("defaults.speed", 1.0), 0.2, 4.0);
        c.density = (int) clamp(plugin.getConfig().getInt("defaults.density", 1), 1, 5);
        c.color = plugin.getConfig().getString("defaults.color", "WHITE");
        c.dustSize = clamp(plugin.getConfig().getDouble("defaults.dust-size", 1.2), 0.2, 4.0);
        String mode = plugin.getConfig().getString("defaults.key-mode", "BOTH");
        c.keyMode = isOneOf(KEY_MODES, mode) ? mode : "BOTH";
        c.broadcast = plugin.getConfig().getBoolean("defaults.broadcast", false);
        crates.put(id, c);
        save();
        return c;
    }

    public void delete(Crate c) {
        crates.remove(c.id);
        placing.values().removeIf(id -> id.equals(c.id));
        save();
    }

    public void startPlacing(Player p, Crate c) {
        placing.put(p.getUniqueId(), c.id);
        p.closeInventory();
        plugin.msg(p, "placing-hint");
    }

    /** Puts the crate on this block (used by the menu and by the wand). */
    public void place(Crate c, Block b) {
        c.placed = true;
        c.world = b.getWorld().getName();
        c.x = b.getX();
        c.y = b.getY();
        c.z = b.getZ();
        save();
    }

    public void unplace(Crate c) {
        c.placed = false;
        save();
    }

    public Crate crateAt(Block b) {
        for (Crate c : crates.values()) {
            if (c.placed && c.x == b.getX() && c.y == b.getY() && c.z == b.getZ()
                    && c.world.equals(b.getWorld().getName())) {
                return c;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- keys

    /** Makes a key item for this crate: the chosen key item (or the default one) tagged for the crate. */
    public ItemStack makeKey(Crate c, int amount) {
        ItemStack k;
        if (c.keyItem != null && !c.keyItem.getType().isAir()) {
            k = c.keyItem.clone();
        } else {
            k = defaultKey(c);
        }
        k.setAmount(Math.max(1, Math.min(64, amount)));
        ItemMeta m = k.getItemMeta();
        if (m != null) {
            m.getPersistentDataContainer().set(keyId, PersistentDataType.STRING, c.id);
            k.setItemMeta(m);
        }
        return k;
    }

    /** The key from the config (material, name, lore) for a crate without own key item. */
    public ItemStack defaultKey(Crate c) {
        Material mat = Material.matchMaterial(plugin.getConfig().getString("key.material", "TRIPWIRE_HOOK"));
        ItemStack k = new ItemStack(mat == null ? Material.TRIPWIRE_HOOK : mat);
        ItemMeta m = k.getItemMeta();
        if (m != null) {
            m.displayName(Txt.item(NeptunCrates.fmt(plugin.getConfig().getString("key.name", "<white>%crate% key"),
                    "%crate%", c.name)));
            List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
            for (String l : plugin.getConfig().getStringList("key.lore")) {
                lore.add(Txt.item(NeptunCrates.fmt(l, "%crate%", c.name)));
            }
            if (!lore.isEmpty()) {
                m.lore(lore);
            }
            k.setItemMeta(m);
        }
        return k;
    }

    public boolean isKey(ItemStack it, Crate c) {
        if (it == null || it.getType().isAir()) {
            return false;
        }
        if (it.hasItemMeta()) {
            String tag = it.getItemMeta().getPersistentDataContainer().get(keyId, PersistentDataType.STRING);
            if (c.id.equals(tag)) {
                return true;
            }
        }
        return c.keyAnyItem && c.keyItem != null && it.isSimilar(c.keyItem);
    }

    public int physicalCount(Player p, Crate c) {
        PlayerInventory inv = p.getInventory();
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack it = inv.getItem(i);
            if (isKey(it, c)) {
                n += it.getAmount();
            }
        }
        ItemStack off = inv.getItemInOffHand();
        if (isKey(off, c)) {
            n += off.getAmount();
        }
        return n;
    }

    public int virtualCount(Player p, Crate c) {
        return vkeys.get(p.getUniqueId(), c.id);
    }

    /** Keys this player can use on the crate, following the key mode. */
    public int usableKeys(Player p, Crate c) {
        int n = 0;
        if (c.allowsVirtual()) {
            n += virtualCount(p, c);
        }
        if (c.allowsPhysical()) {
            n += physicalCount(p, c);
        }
        return n;
    }

    private void removePhysical(Player p, Crate c, int amount) {
        PlayerInventory inv = p.getInventory();
        int left = amount;
        for (int i = 0; i < 36 && left > 0; i++) {
            ItemStack it = inv.getItem(i);
            if (!isKey(it, c)) {
                continue;
            }
            int take = Math.min(left, it.getAmount());
            left -= take;
            if (take >= it.getAmount()) {
                inv.setItem(i, null);
            } else {
                it.setAmount(it.getAmount() - take);
                inv.setItem(i, it);
            }
        }
        if (left > 0) {
            ItemStack off = inv.getItemInOffHand();
            if (isKey(off, c)) {
                int take = Math.min(left, off.getAmount());
                if (take >= off.getAmount()) {
                    inv.setItemInOffHand(null);
                } else {
                    off.setAmount(off.getAmount() - take);
                    inv.setItemInOffHand(off);
                }
            }
        }
    }

    /** Takes the price of one opening (virtual keys first). false = not enough keys, nothing taken. */
    public boolean takeKeys(Player p, Crate c) {
        int cost = Math.max(1, c.keyCost);
        if (usableKeys(p, c) < cost) {
            return false;
        }
        int rest = cost;
        if (c.allowsVirtual()) {
            int take = Math.min(rest, virtualCount(p, c));
            if (take > 0) {
                vkeys.add(p.getUniqueId(), c.id, -take);
                rest -= take;
            }
        }
        if (rest > 0 && c.allowsPhysical()) {
            removePhysical(p, c, rest);
        }
        return true;
    }

    /** Gives keys to an online player. */
    public void giveKeys(Player target, Crate c, int amount, boolean virtual) {
        if (virtual) {
            vkeys.add(target.getUniqueId(), c.id, amount);
            return;
        }
        int left = amount;
        while (left > 0) {
            int part = Math.min(64, left);
            left -= part;
            for (ItemStack rest : target.getInventory().addItem(makeKey(c, part)).values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), rest);
            }
        }
    }

    // ---------------------------------------------------------------- idle effects

    private Location center(Crate c) {
        World w = Bukkit.getWorld(c.world);
        return w == null ? null : new Location(w, c.x + 0.5, c.y + 0.5, c.z + 0.5);
    }

    private void effects() {
        tick++;
        double dist = plugin.getConfig().getDouble("effects.view-distance", 40.0);
        double max = dist * dist;
        for (Crate c : crates.values()) {
            if (!c.enabled || !c.placed) {
                continue;
            }
            Location base = center(c);
            Particle p = particle(c.particle);
            if (base == null || !usable(p) || !playerNear(base, max)) {
                continue;
            }
            shape(c, p, base, tick, null);
        }
    }

    private static boolean playerNear(Location base, double maxSquared) {
        for (Player pl : base.getWorld().getPlayers()) {
            if (pl.getLocation().distanceSquared(base) < maxSquared) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- events

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null) {
            return;
        }
        if (plugin.isWand(e.getItem())) {
            return; // the wand has its own listener
        }
        Player p = e.getPlayer();
        Action action = e.getAction();

        String placingId = placing.get(p.getUniqueId());
        if (placingId != null && action == Action.RIGHT_CLICK_BLOCK) {
            placing.remove(p.getUniqueId());
            Crate c = crates.get(placingId);
            if (c != null) {
                Block b = e.getClickedBlock();
                place(c, b);
                plugin.msg(p, "placed", "%crate%", c.name, "%x%", String.valueOf(c.x), "%y%", String.valueOf(c.y),
                        "%z%", String.valueOf(c.z));
                Bukkit.getScheduler().runTask(plugin.host(), () -> plugin.menus().openCrate(p, c));
            }
            e.setCancelled(true);
            return;
        }

        Crate c = crateAt(e.getClickedBlock());
        if (c == null) {
            return;
        }
        e.setCancelled(true);
        if (action == Action.LEFT_CLICK_BLOCK) {
            plugin.menus().openPreview(p, c);
        } else if (action == Action.RIGHT_CLICK_BLOCK) {
            open(p, c);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (crateAt(e.getBlock()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> crateAt(b) != null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> crateAt(b) != null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        for (Block b : e.getBlocks()) {
            if (crateAt(b) != null) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        for (Block b : e.getBlocks()) {
            if (crateAt(b) != null) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        if (crateAt(e.getBlock()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        placing.remove(id);
        stopPreview(id);
        Session s = sessions.get(id);
        if (s != null) {
            finish(e.getPlayer(), s); // the player already paid, so he gets the reward now
        }
    }

    /** Called when the plugin stops: players in the middle of an opening still get their reward. */
    public void shutdown() {
        for (Map.Entry<UUID, Session> en : new ArrayList<>(sessions.entrySet())) {
            Player p = Bukkit.getPlayer(en.getKey());
            if (p != null) {
                finish(p, en.getValue());
            }
        }
        sessions.clear();
        for (UUID id : new ArrayList<>(previews.keySet())) {
            stopPreview(id);
        }
    }

    // ---------------------------------------------------------------- opening

    private Crate.Reward pick(Crate c) {
        int roll = ThreadLocalRandom.current().nextInt(Math.max(1, c.totalWeight()));
        for (Crate.Reward r : c.rewards) {
            roll -= r.weight;
            if (roll < 0) {
                return r;
            }
        }
        return c.rewards.get(c.rewards.size() - 1);
    }

    private void sound(Player p, String key, String def, float pitch) {
        String name = plugin.getConfig().getString("sounds." + key, def);
        if (name == null || name.isBlank() || name.equalsIgnoreCase("none")) {
            return;
        }
        try {
            // lookup by name so it works on every version
            Object o = Sound.class.getField(name.toUpperCase(Locale.ROOT)).get(null);
            if (o instanceof Sound snd) {
                float vol = (float) plugin.getConfig().getDouble("sounds.volume", 1.0);
                p.playSound(p.getLocation(), snd, vol, pitch);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // unknown sound name in the config
        }
    }

    private void open(Player p, Crate c) {
        if (!c.enabled) {
            plugin.msg(p, "crate-disabled");
            return;
        }
        if (sessions.containsKey(p.getUniqueId())) {
            return;
        }
        boolean admin = p.hasPermission("neptuncrates.admin");
        if (!plugin.host().features().allowed("crates", p.getWorld()) && !admin) {
            plugin.msg(p, "crates-off-here");
            return;
        }
        if (!c.permission.isEmpty() && !p.hasPermission(c.permission) && !admin) {
            plugin.msg(p, "no-open-permission");
            return;
        }
        if (c.rewards.isEmpty()) {
            plugin.msg(p, "no-rewards");
            return;
        }
        if (c.cooldown > 0 && !admin) {
            Long last = lastOpen.get(p.getUniqueId() + ":" + c.id);
            if (last != null) {
                long left = c.cooldown - (System.currentTimeMillis() - last) / 1000;
                if (left > 0) {
                    plugin.msg(p, "cooldown", "%seconds%", String.valueOf(left));
                    return;
                }
            }
        }
        int cost = Math.max(1, c.keyCost);
        if (!takeKeys(p, c)) {
            plugin.msg(p, "no-key", "%crate%", c.name, "%cost%", String.valueOf(cost),
                    "%have%", String.valueOf(usableKeys(p, c)));
            sound(p, "no-key", "ENTITY_VILLAGER_NO", 1f);
            return;
        }
        lastOpen.put(p.getUniqueId() + ":" + c.id, System.currentTimeMillis());
        Crate.Reward win = pick(c);
        Session s = new Session(c, win);
        sessions.put(p.getUniqueId(), s);
        try {
            switch (c.animation) {
                case "ROULETTE" -> roulette(p, s);
                case "SPARK" -> spark(p, s);
                default -> finish(p, s);
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("[crates] Opening failed, reward given directly: " + ex);
            finish(p, s);
        }
    }

    private static String describe(ItemStack it) {
        String n = it.hasItemMeta() && it.getItemMeta().hasDisplayName()
                ? Txt.plain(it.getItemMeta().displayName())
                : it.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return it.getAmount() + "x " + n;
    }

    private void finish(Player p, Session s) {
        if (s.done) {
            return;
        }
        s.done = true;
        sessions.remove(p.getUniqueId());
        give(p, s.crate, s.win);
    }

    private void give(Player p, Crate c, Crate.Reward r) {
        ItemStack it = r.item.clone();
        Location base = center(c);
        String shown = describe(it);
        if (p.isOnline()) {
            if (r.give) {
                for (ItemStack rest : p.getInventory().addItem(it).values()) {
                    p.getWorld().dropItemNaturally(p.getLocation(), rest);
                }
            }
            plugin.msg(p, "won", "%reward%", Txt.esc(shown), "%crate%", c.name);
            sound(p, "win", "ENTITY_PLAYER_LEVELUP", 1f);
        } else if (base != null && r.give) {
            base.getWorld().dropItemNaturally(base.clone().add(0, 1, 0), it);
        }
        if (r.command != null && !r.command.isBlank()) {
            String cmd = r.command.startsWith("/") ? r.command.substring(1) : r.command;
            try {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("%player%", p.getName()));
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("[crates] Reward command failed: " + ex.getMessage());
            }
        }
        if (c.broadcast) {
            plugin.broadcast("broadcast-win", "%player%", Txt.esc(p.getName()), "%reward%", Txt.esc(shown),
                    "%crate%", c.name);
        }
        Particle part = particle(c.particle);
        if (base != null && usable(part)) {
            try {
                Class<?> t = part.getDataType();
                Location at = base.clone().add(0, 1, 0);
                if (t == Particle.DustOptions.class) {
                    base.getWorld().spawnParticle(part, at, 30, 0.4, 0.4, 0.4, 0.05,
                            new Particle.DustOptions(dustColor(c), (float) Math.max(0.2, c.dustSize)));
                } else {
                    base.getWorld().spawnParticle(part, at, 30, 0.4, 0.4, 0.4, 0.05);
                }
            } catch (RuntimeException ignored) {
                // not supported on this version
            }
        }
    }

    /** Items scroll through a window of 9 slots and stop on the reward in the middle. */
    private void roulette(Player p, Session s) {
        Crate c = s.crate;
        int n = 30;
        List<Crate.Reward> strip = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            strip.add(pick(c));
        }
        strip.set(n - 5, s.win);
        Gui g = new Gui(3, NeptunCrates.fmt(plugin.getConfig().getString("menu.titles.opening", "Opening %crate%"),
                "%crate%", c.name)).publicGui();
        Material pm = Material.matchMaterial(plugin.getConfig().getString("menu.roulette-pointer", "HOPPER"));
        ItemStack pointer = Gui.item(pm == null ? Material.HOPPER : pm, " ");
        g.set(4, pointer, null);
        g.set(22, pointer, null);
        g.open(p);
        step(p, s, g, strip, 0);
    }

    private void step(Player p, Session s, Gui g, List<Crate.Reward> strip, int k) {
        if (s.done || !p.isOnline()) {
            if (!s.done) {
                finish(p, s);
            }
            return;
        }
        for (int i = 0; i < 9; i++) {
            g.set(9 + i, strip.get(k + i).item.clone(), null);
        }
        sound(p, "roulette", "UI_BUTTON_CLICK", 1.2f);
        if (k >= strip.size() - 9) {
            Bukkit.getScheduler().runTaskLater(plugin.host(), () -> {
                if (s.done) {
                    return;
                }
                finish(p, s);
                if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() == g) {
                    p.closeInventory();
                }
            }, 20L);
            return;
        }
        long delay = 2 + k / 4;
        Bukkit.getScheduler().runTaskLater(plugin.host(), () -> step(p, s, g, strip, k + 1), delay);
    }

    /** Particles circle into the crate for 3 seconds, then the reward is given. */
    private void spark(Player p, Session s) {
        Crate c = s.crate;
        Location base = center(c);
        Particle part = particle(c.particle);
        if (base == null || !usable(part)) {
            finish(p, s);
            return;
        }
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (s.done) {
                    cancel();
                    return;
                }
                t++;
                double r = Math.max(0.2, 1.6 - t * 0.045) * (c.radius / 1.2);
                for (int arm = 0; arm < 3; arm++) {
                    double ang = t * 0.5 + arm * Math.PI * 2 / 3;
                    emit(part, base.clone().add(Math.cos(ang) * r, 0.2 + t * 0.03, Math.sin(ang) * r), c, null);
                }
                if (t >= 30) {
                    cancel();
                    finish(p, s);
                }
            }
        }.runTaskTimer(plugin.host(), 0L, 2L);
    }
}
