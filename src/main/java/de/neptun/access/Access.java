package de.neptun.access;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Command access per world category, plus the menus to manage it. */
public class Access implements Listener {

    private static final String VANILLA = "Minecraft";
    private static final int PER_PAGE = 45;

    private final NeptunAccess plugin;

    public Access(NeptunAccess plugin) {
        this.plugin = plugin;
        ensureDefaultCategory();
    }

    // ---------------------------------------------------------------- data

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    private void ensureDefaultCategory() {
        ConfigurationSection s = cfg().getConfigurationSection("categories");
        if (s == null || s.getKeys(false).isEmpty()) {
            List<String> names = new ArrayList<>();
            for (World w : Bukkit.getWorlds()) {
                names.add(w.getName());
            }
            cfg().set("categories.default.worlds", names);
            cfg().set("categories.default.plugins", new ArrayList<String>());
            plugin.saveConfig();
        }
    }

    public List<String> categories() {
        ConfigurationSection s = cfg().getConfigurationSection("categories");
        return s == null ? new ArrayList<>() : new ArrayList<>(s.getKeys(false));
    }

    private List<String> worldsOf(String cat) {
        return cfg().getStringList("categories." + cat + ".worlds");
    }

    private List<String> pluginsOf(String cat) {
        return cfg().getStringList("categories." + cat + ".plugins");
    }

    /** Worlds that are in no category use the category "default". */
    public String categoryOf(String world) {
        for (String c : categories()) {
            if (worldsOf(c).contains(world)) {
                return c;
            }
        }
        return "default";
    }

    private boolean allowed(String cat, String pluginName) {
        for (String n : pluginsOf(cat)) {
            if (n.equalsIgnoreCase(pluginName)) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- command check

    /** Which plugin a command belongs to. Built-in commands count as "Minecraft". */
    private String ownerOf(String label) {
        String l = label;
        int colon = l.indexOf(':');
        if (colon > 0) {
            String ns = l.substring(0, colon);
            if (ns.equals("minecraft") || ns.equals("bukkit") || ns.equals("paper") || ns.equals("spigot")) {
                return VANILLA;
            }
            Plugin pl = Bukkit.getPluginManager().getPlugin(ns);
            if (pl != null) {
                return pl.getName();
            }
        }
        Command c = Bukkit.getCommandMap().getCommand(l);
        if (c instanceof PluginCommand pc) {
            return pc.getPlugin().getName();
        }
        if (c != null) {
            try {
                return JavaPlugin.getProvidingPlugin(c.getClass()).getName();
            } catch (IllegalArgumentException | IllegalStateException ex) {
                // built-in command, not from a plugin
            }
        }
        return VANILLA;
    }

    private boolean canUse(Player p, String label) {
        if (p.hasPermission("neptunaccess.bypass")) {
            return true;
        }
        return allowed(categoryOf(p.getWorld().getName()), ownerOf(label));
    }

    private void refreshAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.updateCommands();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        String msg = e.getMessage();
        if (msg.length() < 2) {
            return;
        }
        String label = msg.substring(1).trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        if (!canUse(e.getPlayer(), label)) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(Gui.gray("You can't use this command here."));
        }
    }

    /** Hides commands the player cannot use from tab completion. */
    @EventHandler
    public void onCommandSend(org.bukkit.event.player.PlayerCommandSendEvent e) {
        Player p = e.getPlayer();
        if (p.hasPermission("neptunaccess.bypass")) {
            return;
        }
        e.getCommands().removeIf(label -> !canUse(p, label));
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent e) {
        e.getPlayer().updateCommands();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        e.getPlayer().updateCommands();
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent e) {
        Bukkit.getScheduler().runTask(plugin.host(), this::refreshAll);
    }

    // ---------------------------------------------------------------- menus

    public void openCategories(Player p) {
        Gui g = new Gui(3, "Access categories");
        int slot = 0;
        for (String cat : categories()) {
            if (slot >= 18) {
                break;
            }
            g.set(slot++, Gui.item(Material.CHEST, cat,
                    "Worlds: " + String.join(", ", worldsOf(cat)),
                    "Plugins allowed: " + pluginsOf(cat).size(),
                    "Click to edit"), e -> openCategory(p, cat, 0));
        }
        g.set(22, Gui.item(Material.EMERALD, "New category", "Example: lobby, smp, pvp"), e ->
                plugin.prompts().ask(p, "Type a name for the category", name -> {
                    if (name != null) {
                        String key = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
                        if (key.isEmpty() || categories().contains(key)) {
                            p.sendMessage(Gui.gray("That name is empty or already used."));
                        } else {
                            cfg().set("categories." + key + ".worlds", new ArrayList<String>());
                            cfg().set("categories." + key + ".plugins", new ArrayList<String>());
                            plugin.saveConfig();
                        }
                    }
                    openCategories(p);
                }));
        g.set(26, Gui.item(Material.BARRIER, "Close"), e -> p.closeInventory());
        g.open(p);
    }

    private List<String> allPlugins() {
        List<String> l = new ArrayList<>();
        for (Plugin pl : Bukkit.getPluginManager().getPlugins()) {
            l.add(pl.getName());
        }
        l.sort(String.CASE_INSENSITIVE_ORDER);
        l.add(0, VANILLA);
        return l;
    }

    private void openCategory(Player p, String cat, int page) {
        List<String> all = allPlugins();
        int maxPage = Math.max(0, (all.size() - 1) / PER_PAGE);
        int pg = Math.max(0, Math.min(page, maxPage));
        Gui g = new Gui(6, "Category: " + cat);

        for (int i = 0; i < PER_PAGE && pg * PER_PAGE + i < all.size(); i++) {
            String name = all.get(pg * PER_PAGE + i);
            boolean on = allowed(cat, name);
            g.set(i, Gui.toggle(on, name, name.equals(VANILLA) ? "Built-in commands" : "Commands of this plugin",
                    "Click to switch"), e -> {
                List<String> list = new ArrayList<>(pluginsOf(cat));
                if (on) {
                    list.removeIf(n -> n.equalsIgnoreCase(name));
                } else {
                    list.add(name);
                }
                cfg().set("categories." + cat + ".plugins", list);
                plugin.saveConfig();
                refreshAll();
                openCategory(p, cat, pg);
            });
        }
        if (pg > 0) {
            g.set(45, Gui.item(Material.ARROW, "Previous page"), e -> openCategory(p, cat, pg - 1));
        }
        g.set(47, Gui.item(Material.GRASS_BLOCK, "Worlds of this category", "Click to choose the worlds"),
                e -> openWorlds(p, cat));
        g.set(48, Gui.item(Material.COMPARATOR, "Features", "Switch extra features on or off",
                "for this category"), e -> openFeatures(p, cat));
        g.set(49, Gui.item(Material.OAK_DOOR, "Back"), e -> openCategories(p));
        g.set(51, Gui.item(Material.TNT, "Delete category", "Shift-click to delete"), e -> {
            if (!e.isShiftClick()) {
                p.sendMessage(Gui.gray("Shift-click to delete."));
                return;
            }
            if (categories().size() <= 1) {
                p.sendMessage(Gui.gray("You need at least one category."));
                return;
            }
            cfg().set("categories." + cat, null);
            plugin.saveConfig();
            refreshAll();
            openCategories(p);
        });
        if (pg < maxPage) {
            g.set(53, Gui.item(Material.ARROW, "Next page"), e -> openCategory(p, cat, pg + 1));
        }
        g.open(p);
    }

    private void openWorlds(Player p, String cat) {
        Gui g = new Gui(6, "Worlds: " + cat);
        int slot = 0;
        for (World w : Bukkit.getWorlds()) {
            if (slot >= 45) {
                break;
            }
            String name = w.getName();
            boolean in = worldsOf(cat).contains(name);
            g.set(slot++, Gui.toggle(in, name, "Currently in: " + categoryOf(name), "Click to move it here"), e -> {
                for (String c : categories()) {
                    List<String> l = new ArrayList<>(worldsOf(c));
                    l.remove(name);
                    if (c.equals(cat) && !in) {
                        l.add(name);
                    }
                    cfg().set("categories." + c + ".worlds", l);
                }
                plugin.saveConfig();
                refreshAll();
                openWorlds(p, cat);
            });
        }
        g.set(49, Gui.item(Material.OAK_DOOR, "Back"), e -> openCategory(p, cat, 0));
        g.open(p);
    }

    // ---------------------------------------------------------------- features

    /** id, label, description. Features are ON in every category until you switch them off here. */
    private static final String[][] FEATURES = {
            {"book-commands", "Book commands", "Commands made with /book (NeptunBook)"},
            {"hidden-killer-name", "Hide invisible killers", "Death messages show scrambled text, not the name"}
    };

    private boolean featureOn(String cat, String id) {
        return !cfg().getStringList("categories." + cat + ".disabled-features").contains(id);
    }

    private void openFeatures(Player p, String cat) {
        Gui g = new Gui(3, "Features: " + cat);
        int slot = 10;
        for (String[] f : FEATURES) {
            String id = f[0];
            boolean on = featureOn(cat, id);
            g.set(slot++, Gui.toggle(on, f[1], f[2], "Click to switch for this category"), e -> {
                List<String> off = new ArrayList<>(cfg().getStringList("categories." + cat + ".disabled-features"));
                if (on) {
                    off.add(id);
                } else {
                    off.remove(id);
                }
                cfg().set("categories." + cat + ".disabled-features", off);
                plugin.saveConfig();
                openFeatures(p, cat);
            });
        }
        g.set(22, Gui.item(Material.OAK_DOOR, "Back"), e -> openCategory(p, cat, 0));
        g.open(p);
    }
}
