package de.neptun.core;

import de.neptun.guard.NeptunGuard;
import de.simpleverse.SimpleVerse;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.plugin.Plugin;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Turns features of NeptunCore on or off per world (menu: /nworld).
 * Example: pvp only in "pvp", clans only in "world", no homes in "survival", nothing in hardcore worlds.
 * Order of the decision: setting of the world, setting of its main world (nether/end/connected), hardcore world = off,
 * global default.
 */
public final class WorldFeatures implements Listener, CommandExecutor, TabCompleter {

    public record Feature(String id, String label, Material icon, boolean def, List<String> commands) {
    }

    public static final List<Feature> FEATURES = List.of(
            new Feature("pvp", "PvP (duel, party, kill rules)", Material.IRON_SWORD, false,
                    List.of("duel", "party", "pvpadmin", "kits", "kitroom", "trash", "stats", "pvptop")),
            new Feature("clans", "Clans", Material.SHIELD, true, List.of("clan")),
            new Feature("koth", "KOTH (capturing)", Material.GOLDEN_HELMET, true, List.of()),
            new Feature("homes", "Homes", Material.RED_BED, true, List.of("home", "sethome", "delhome")),
            new Feature("spawn", "/spawn", Material.COMPASS, true, List.of("spawn")),
            new Feature("rtp", "Random teleport", Material.ENDER_PEARL, true, List.of("rtp")),
            new Feature("shop", "Shop and sell", Material.EMERALD, true, List.of("shop", "sell", "worth")),
            new Feature("ah", "Auction house", Material.GOLD_INGOT, true, List.of("ah")),
            new Feature("trade", "Trade", Material.CHEST, true, List.of("trade")),
            new Feature("pets", "Pets", Material.BONE, true, List.of("np")),
            new Feature("social", "Friends and settings", Material.PLAYER_HEAD, true,
                    List.of("friends", "settings", "friendsread", "friendsgive")),
            new Feature("crates", "Crates", Material.ENDER_CHEST, true, List.of()));

    private static final class Menu implements InventoryHolder {
        final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();
        Inventory inv;

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private final NeptunCore core;
    private final File file;
    private YamlConfiguration cfg;
    private final Map<String, String> byCommand = new HashMap<>();
    private final Map<java.util.UUID, Long> lastWarn = new HashMap<>();

    public WorldFeatures(NeptunCore core) {
        this.core = core;
        this.file = new File(core.getDataFolder(), "worldfeatures.yml");
        for (Feature f : FEATURES) {
            for (String c : f.commands()) {
                byCommand.put(c, f.id());
            }
        }
        load();
    }

    public void load() {
        cfg = YamlConfiguration.loadConfiguration(file);
    }

    private void save() {
        try {
            file.getParentFile().mkdirs();
            cfg.save(file);
        } catch (IOException ex) {
            core.getLogger().warning("worldfeatures.yml could not be saved: " + ex.getMessage());
        }
    }

    // ---------------------------------------------------------------- decision

    private Feature feature(String id) {
        for (Feature f : FEATURES) {
            if (f.id().equals(id)) {
                return f;
            }
        }
        return null;
    }

    public boolean defaultOf(String id) {
        Feature f = feature(id);
        return cfg.getBoolean("defaults." + id, f == null || f.def());
    }

    private Boolean explicit(String world, String id) {
        String path = "worlds." + world + "." + id;
        return cfg.contains(path) ? cfg.getBoolean(path) : null;
    }

    private String groupOf(String world) {
        if (core.module("simpleverse") instanceof SimpleVerse sv) {
            return sv.worlds().group(world);
        }
        return world;
    }

    private boolean isHardcore(String world) {
        return core.module("guard") instanceof NeptunGuard g && g.rules().hardcore(world);
    }

    public boolean allowed(String featureId, World w) {
        if (w == null) {
            return true;
        }
        return allowed(featureId, w.getName());
    }

    public boolean allowed(String featureId, String world) {
        Boolean v = explicit(world, featureId);
        if (v != null) {
            return v;
        }
        String root = groupOf(world);
        if (!root.equals(world)) {
            v = explicit(root, featureId);
            if (v != null) {
                return v;
            }
        }
        if (isHardcore(world)) {
            return false;
        }
        return defaultOf(featureId);
    }

    // ---------------------------------------------------------------- other plugins (Essentials, ...)

    private static String key(String plugin) {
        return plugin.replace('.', '_');
    }

    private Boolean explicitPlugin(String world, String plugin) {
        String path = "plugins." + world + "." + key(plugin);
        return cfg.contains(path) ? cfg.getBoolean(path) : null;
    }

    /** Are the commands of this (not NeptunCore) plugin allowed in the world? Own setting, then main world, then ON. */
    public boolean pluginAllowed(String plugin, String world) {
        Boolean v = explicitPlugin(world, plugin);
        if (v != null) {
            return v;
        }
        String root = groupOf(world);
        if (!root.equals(world)) {
            v = explicitPlugin(root, plugin);
            if (v != null) {
                return v;
            }
        }
        return true;
    }

    /** One switch: a whole other plugin ("Essentials") or a single NeptunCore module ("NeptunCore/chat"). */
    private record Entry(String key, boolean module) {
    }

    private List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        for (Module m : core.modules()) {
            out.add(new Entry("NeptunCore/" + m.id(), true));
        }
        out.sort((a, b) -> a.key().compareToIgnoreCase(b.key()));
        List<Entry> plugins = new ArrayList<>();
        for (Plugin pl : Bukkit.getPluginManager().getPlugins()) {
            if (!pl.getName().equals(core.getName())) {
                plugins.add(new Entry(pl.getName(), false));
            }
        }
        plugins.sort((a, b) -> a.key().compareToIgnoreCase(b.key()));
        out.addAll(plugins);
        return out;
    }

    private boolean bypasses(Player p) {
        // OPs have every default-op permission, so for them the switches count as well
        return !p.isOp() && p.hasPermission("neptun.worldfeatures.bypass");
    }

    // ---------------------------------------------------------------- command block

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCommandUse(PlayerCommandPreprocessEvent e) {
        String msg = e.getMessage();
        if (msg.length() < 2) {
            return;
        }
        String label = msg.substring(1).trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        int colon = label.indexOf(':');
        if (colon >= 0) {
            label = label.substring(colon + 1);
        }
        String name = label;
        Command c = Bukkit.getCommandMap().getCommand(label);
        if (c != null) {
            name = c.getName().toLowerCase(Locale.ROOT);
        }
        Player p = e.getPlayer();
        // commands of other plugins (Essentials ...): switched per plugin and world
        if (c instanceof PluginIdentifiableCommand pic && !pic.getPlugin().getName().equals(core.getName())) {
            if (!bypasses(p) && !pluginAllowed(pic.getPlugin().getName(), p.getWorld().getName())) {
                e.setCancelled(true);
                warn(p, cfg.getString("message", "This is turned off in this world."));
            }
            return;
        }
        for (Module m : core.modules()) {
            String[] cmds = m.id().equals("simpleverse") ? new String[]{"mv", "mvtp", "svtp", "lobby", "spawn", "setlobby"} : m.commands();
            for (String cn : cmds) {
                if (cn.equalsIgnoreCase(name) && !bypasses(p) && !pluginAllowed("NeptunCore/" + m.id(), p.getWorld().getName())) {
                    e.setCancelled(true);
                    warn(p, cfg.getString("message", "This is turned off in this world."));
                    return;
                }
            }
        }
        String featureId = byCommand.get(name);
        if (featureId == null) {
            featureId = byCommand.get(label);
        }
        if (featureId == null) {
            return;
        }
        if (bypasses(p)) {
            return;
        }
        if (!allowed(featureId, p.getWorld())) {
            e.setCancelled(true);
            warn(p, cfg.getString("message", "This is turned off in this world."));
        }
    }

    /** Tells the player at most once per second (several checks can fire at once). */
    public void warn(Player p, String text) {
        long now = System.currentTimeMillis();
        Long last = lastWarn.get(p.getUniqueId());
        if (last != null && now - last < 1000) {
            return;
        }
        lastWarn.put(p.getUniqueId(), now);
        p.sendMessage(Component.text(text, NamedTextColor.GRAY));
    }

    // ---------------------------------------------------------------- menu

    private static ItemStack icon(Material m, String name, NamedTextColor color, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
            List<Component> lines = new ArrayList<>();
            for (String l : lore) {
                lines.add(Component.text(l, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(lines);
            it.setItemMeta(meta);
        }
        return it;
    }

    private Menu menu(int rows, String title) {
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, rows * 9, Component.text(title));
        ItemStack pane = icon(Material.GRAY_STAINED_GLASS_PANE, " ", NamedTextColor.GRAY);
        for (int i = 0; i < m.inv.getSize(); i++) {
            m.inv.setItem(i, pane);
        }
        return m;
    }

    private void set(Menu m, int slot, ItemStack it, Consumer<InventoryClickEvent> action) {
        m.inv.setItem(slot, it);
        if (action != null) {
            m.actions.put(slot, action);
        }
    }

    private String onOff(boolean b) {
        return b ? "ON" : "OFF";
    }

    public void openWorlds(Player p) {
        Menu m = menu(6, "Worlds: features");
        int slot = 0;
        for (World w : Bukkit.getWorlds()) {
            if (slot >= 45) {
                break;
            }
            String name = w.getName();
            String root = groupOf(name);
            int on = 0;
            for (Feature f : FEATURES) {
                if (allowed(f.id(), name)) {
                    on++;
                }
            }
            Material mat = switch (w.getEnvironment()) {
                case NETHER -> Material.NETHERRACK;
                case THE_END -> Material.END_STONE;
                default -> Material.GRASS_BLOCK;
            };
            String conn = root.equals(name) ? "Main world" : "Connected to " + root;
            String hc = isHardcore(name) ? "Hardcore world: everything off unless set" : "";
            set(m, slot++, icon(mat, name, NamedTextColor.WHITE, conn, "Features on: " + on + "/" + FEATURES.size(),
                    hc, "Click to edit"), e -> openWorld(p, name));
        }
        set(m, 48, icon(Material.COMPARATOR, "Global defaults", NamedTextColor.WHITE,
                "What a world gets that has no own setting"), e -> openDefaults(p));
        set(m, 49, icon(Material.BARRIER, "Close", NamedTextColor.WHITE), e -> p.closeInventory());
        p.openInventory(m.inv);
    }

    public void openWorld(Player p, String world) {
        Menu m = menu(4, "World: " + world);
        int slot = 10;
        for (Feature f : FEATURES) {
            boolean on = allowed(f.id(), world);
            Boolean own = explicit(world, f.id());
            String how = own == null ? "Default / inherited" : "Set for this world";
            if (slot % 9 == 8) {
                slot += 2;
            }
            set(m, slot++, icon(f.icon(), f.label() + ": " + onOff(on), on ? NamedTextColor.GREEN : NamedTextColor.RED,
                    how, "Click: toggle", "Right click: back to default"), e -> {
                if (e.isRightClick()) {
                    cfg.set("worlds." + world + "." + f.id(), null);
                } else {
                    cfg.set("worlds." + world + "." + f.id(), !on);
                }
                save();
                openWorld(p, world);
            });
        }
        set(m, 30, icon(Material.COMMAND_BLOCK, "Other plugins", NamedTextColor.WHITE,
                "Every plugin and every NeptunCore module", "on or off in this world"), e -> openPlugins(p, world, 0));
        set(m, 31, icon(Material.OAK_DOOR, "Back", NamedTextColor.WHITE), e -> openWorlds(p));
        p.openInventory(m.inv);
    }

    /** Every installed plugin (except NeptunCore) with an on/off switch for one world. */
    public void openPlugins(Player p, String world, int page) {
        List<Entry> all = entries();
        int maxPage = Math.max(0, (all.size() - 1) / 45);
        int pg = Math.max(0, Math.min(page, maxPage));
        Menu m = menu(6, "Plugins: " + world);
        for (int i = 0; i < 45 && pg * 45 + i < all.size(); i++) {
            String name = all.get(pg * 45 + i).key();
            boolean on = pluginAllowed(name, world);
            Boolean own = explicitPlugin(world, name);
            set(m, i, icon(on ? Material.LIME_DYE : Material.GRAY_DYE, name + ": " + onOff(on),
                    on ? NamedTextColor.GREEN : NamedTextColor.RED,
                    own == null ? "Default / inherited" : "Set for this world",
                    "Off = its commands cannot be used here", "Hardcore etc.: switch off what you do not want", "Click: toggle", "Right click: back to default"), e -> {
                if (e.isRightClick()) {
                    cfg.set("plugins." + world + "." + key(name), null);
                } else {
                    cfg.set("plugins." + world + "." + key(name), !on);
                }
                save();
                openPlugins(p, world, pg);
            });
        }
        if (pg > 0) {
            set(m, 45, icon(Material.ARROW, "Previous page", NamedTextColor.WHITE), e -> openPlugins(p, world, pg - 1));
        }
        set(m, 46, icon(Material.LIME_CONCRETE, "All plugins ON", NamedTextColor.GREEN, "For this world"), e -> {
            for (Entry pl : all) {
                cfg.set("plugins." + world + "." + key(pl.key()), true);
            }
            save();
            openPlugins(p, world, pg);
        });
        set(m, 47, icon(Material.RED_CONCRETE, "All plugins OFF", NamedTextColor.RED, "For this world"), e -> {
            for (Entry pl : all) {
                cfg.set("plugins." + world + "." + key(pl.key()), false);
            }
            save();
            openPlugins(p, world, pg);
        });
        set(m, 48, icon(Material.PAPER, "Reset all", NamedTextColor.WHITE, "Back to default for every plugin"), e -> {
            cfg.set("plugins." + world, null);
            save();
            openPlugins(p, world, pg);
        });
        set(m, 49, icon(Material.OAK_DOOR, "Back", NamedTextColor.WHITE), e -> openWorld(p, world));
        if ((pg + 1) * 45 < all.size()) {
            set(m, 53, icon(Material.ARROW, "Next page", NamedTextColor.WHITE), e -> openPlugins(p, world, pg + 1));
        }
        p.openInventory(m.inv);
    }

    private void openDefaults(Player p) {
        Menu m = menu(4, "Global defaults");
        int slot = 10;
        for (Feature f : FEATURES) {
            boolean on = defaultOf(f.id());
            if (slot % 9 == 8) {
                slot += 2;
            }
            set(m, slot++, icon(f.icon(), f.label() + ": " + onOff(on), on ? NamedTextColor.GREEN : NamedTextColor.RED,
                    "For worlds without their own setting", "Click: toggle"), e -> {
                cfg.set("defaults." + f.id(), !on);
                save();
                openDefaults(p);
            });
        }
        set(m, 31, icon(Material.OAK_DOOR, "Back", NamedTextColor.WHITE), e -> openWorlds(p));
        p.openInventory(m.inv);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu m)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || !p.hasPermission("neptun.admin")) {
            e.getWhoClicked().closeInventory();
            return;
        }
        if (e.getClickedInventory() == e.getView().getTopInventory()) {
            Consumer<InventoryClickEvent> a = m.actions.get(e.getSlot());
            if (a != null) {
                a.accept(e);
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) {
            e.setCancelled(true);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("neptun.admin")) {
            sender.sendMessage(Component.text("You do not have permission.", NamedTextColor.RED));
            return true;
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage(Component.text("Players only.", NamedTextColor.GRAY));
            return true;
        }
        if (args.length > 0 && Bukkit.getWorld(args[0]) != null) {
            openWorld(p, Bukkit.getWorld(args[0]).getName());
        } else {
            openWorlds(p);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (World w : Bukkit.getWorlds()) {
                if (w.getName().toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(w.getName());
                }
            }
        }
        return out;
    }

    /** Names of worlds that have an own setting (for debugging). */
    public List<String> configuredWorlds() {
        ConfigurationSection s = cfg.getConfigurationSection("worlds");
        return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
    }
}
