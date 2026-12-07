package de.neptun.crates;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class NeptunCrates extends Module implements TabCompleter {

    private static final String ADMIN = "neptuncrates.admin";

    private Prompts prompts;
    private Crates crates;
    private Menus menus;
    private NamespacedKey wandKey;

    public NeptunCrates(NeptunCore host) {
        super(host, "crates");
    }

    @Override
    public String[] commands() {
        return new String[]{"ncrates"};
    }

    @Override
    public String legacyFolder() {
        return "NeptunCrates";
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        wandKey = new NamespacedKey(host(), "crate-wand");
        prompts = new Prompts(this);
        crates = new Crates(this);
        menus = new Menus(this);
        getServer().getPluginManager().registerEvents(new GuiListener(), host());
        getServer().getPluginManager().registerEvents(prompts, host());
        getServer().getPluginManager().registerEvents(crates, host());
        getServer().getPluginManager().registerEvents(new WandListener(this), host());
        crates.start();
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                new CratesExpansion(this).register();
                getLogger().info("[crates] PlaceholderAPI expansion registered (%ncrates_...%).");
            } catch (Throwable t) {
                getLogger().warning("[crates] Could not register PlaceholderAPI expansion: " + t.getMessage());
            }
        }
    }

    @Override
    public void onDisable() {
        if (crates != null) {
            crates.shutdown();
        }
    }

    @Override
    public void onReload() {
        reloadAll();
    }

    /** Reloads config.yml and crates.yml (keys.yml is always up to date in memory). */
    public void reloadAll() {
        reloadConfig();
        if (crates != null) {
            crates.load();
        }
        if (menus != null) {
            menus.applyFiller();
        }
    }

    public Prompts prompts() {
        return prompts;
    }

    public Crates crates() {
        return crates;
    }

    public Menus menus() {
        return menus;
    }

    // ---------------------------------------------------------------- texts

    public String prefix() {
        return getConfig().getString("prefix", "<dark_gray>[<white>Crates<dark_gray>] <white>");
    }

    public String raw(String key) {
        return getConfig().getString("messages." + key, key);
    }

    /** Replaces %placeholder% pairs: fmt(text, "%a%", "1", "%b%", "2"). */
    public static String fmt(String text, String... pairs) {
        String s = text == null ? "" : text;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            s = s.replace(pairs[i], pairs[i + 1] == null ? "" : pairs[i + 1]);
        }
        return s;
    }

    public void msg(CommandSender to, String key, String... pairs) {
        to.sendMessage(Txt.c(prefix() + fmt(raw(key), pairs)));
    }

    public void broadcast(String key, String... pairs) {
        var c = Txt.c(prefix() + fmt(raw(key), pairs));
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(c);
        }
        Bukkit.getConsoleSender().sendMessage(c);
    }

    // ---------------------------------------------------------------- wand

    /** The crate wand, bound to a crate (or free = null). */
    public ItemStack wand(Crate c) {
        Material mat = Material.matchMaterial(getConfig().getString("wand.material", "BLAZE_ROD"));
        ItemStack it = new ItemStack(mat == null ? Material.BLAZE_ROD : mat);
        ItemMeta m = it.getItemMeta();
        if (m != null) {
            String crateName = c == null ? raw("word-none") : c.name;
            m.displayName(Txt.item(fmt(getConfig().getString("wand.name", "<white><bold>Crate Wand"),
                    "%crate%", crateName)));
            List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
            for (String l : getConfig().getStringList("wand.lore")) {
                lore.add(Txt.item(fmt(l, "%crate%", crateName)));
            }
            m.lore(lore);
            m.getPersistentDataContainer().set(wandKey, PersistentDataType.STRING, c == null ? "-" : c.id);
            it.setItemMeta(m);
        }
        return it;
    }

    public boolean isWand(ItemStack it) {
        if (it == null || !it.hasItemMeta()) {
            return false;
        }
        return it.getItemMeta().getPersistentDataContainer().has(wandKey, PersistentDataType.STRING);
    }

    /** Crate id the wand is bound to, or null. */
    public String wandCrate(ItemStack it) {
        if (!isWand(it)) {
            return null;
        }
        String id = it.getItemMeta().getPersistentDataContainer().get(wandKey, PersistentDataType.STRING);
        return id == null || id.equals("-") ? null : id;
    }

    // ---------------------------------------------------------------- commands

    private Crate crate(CommandSender s, String name) {
        Crate c = crates.all().get(name.toLowerCase(Locale.ROOT));
        if (c == null) {
            msg(s, "unknown-crate", "%name%", Txt.esc(name));
        }
        return c;
    }

    private static int parseInt(String s, int def, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(s)));
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        boolean admin = sender.hasPermission(ADMIN);
        if (args.length == 0) {
            if (admin && sender instanceof Player p) {
                menus.openList(p);
            } else {
                showKeys(sender, sender instanceof Player ? sender.getName() : null);
            }
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("keys") || sub.equals("balance")) {
            if (!sender.hasPermission("neptuncrates.keys") && !admin) {
                msg(sender, "no-permission");
                return true;
            }
            String who = args.length > 1 && admin ? args[1] : (sender instanceof Player ? sender.getName() : null);
            showKeys(sender, who);
            return true;
        }
        if (!admin) {
            msg(sender, "no-permission");
            return true;
        }
        switch (sub) {
            case "reload" -> {
                reloadAll();
                msg(sender, "reloaded");
            }
            case "menu" -> {
                if (!(sender instanceof Player p)) {
                    msg(sender, "players-only");
                    return true;
                }
                if (args.length > 1) {
                    Crate c = crate(sender, args[1]);
                    if (c != null) {
                        menus.openCrate(p, c);
                    }
                } else {
                    menus.openList(p);
                }
            }
            case "list" -> {
                msg(sender, "list-header", "%count%", String.valueOf(crates.all().size()));
                for (Crate c : crates.all().values()) {
                    msg(sender, "list-line", "%crate%", c.name, "%id%", c.id, "%rewards%",
                            String.valueOf(c.rewards.size()), "%mode%", c.keyMode.toLowerCase(Locale.ROOT),
                            "%state%", c.enabled ? raw("word-on") : raw("word-off"));
                }
            }
            case "create" -> {
                if (args.length < 2) {
                    msg(sender, "usage");
                    return true;
                }
                Crate c = crates.create(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                if (c == null) {
                    msg(sender, "name-used");
                } else {
                    msg(sender, "created", "%crate%", c.name);
                }
            }
            case "delete" -> {
                if (args.length < 2) {
                    msg(sender, "usage");
                    return true;
                }
                Crate c = crate(sender, args[1]);
                if (c != null) {
                    crates.delete(c);
                    msg(sender, "deleted", "%crate%", c.name);
                }
            }
            case "wand" -> {
                if (!(sender instanceof Player p)) {
                    msg(sender, "players-only");
                    return true;
                }
                Crate c = null;
                if (args.length > 1) {
                    c = crate(sender, args[1]);
                    if (c == null) {
                        return true;
                    }
                }
                p.getInventory().addItem(wand(c));
                if (c == null) {
                    msg(sender, "wand-given-unbound");
                } else {
                    msg(sender, "wand-given", "%crate%", c.name);
                }
            }
            case "preview" -> {
                if (!(sender instanceof Player p)) {
                    msg(sender, "players-only");
                    return true;
                }
                if (args.length < 2) {
                    msg(sender, "usage");
                    return true;
                }
                Crate c = crate(sender, args[1]);
                if (c != null) {
                    crates.preview(p, c, args.length > 2 ? args[2] : c.particle, null);
                }
            }
            case "key" -> key(sender, args);
            default -> msg(sender, "usage");
        }
        return true;
    }

    private void showKeys(CommandSender sender, String who) {
        if (who == null) {
            msg(sender, "usage");
            return;
        }
        UUID id = lookup(who);
        if (id == null) {
            msg(sender, "player-not-found", "%name%", Txt.esc(who));
            return;
        }
        Map<String, Integer> have = crates.virtualKeys().all(id);
        msg(sender, "keys-header", "%player%", Txt.esc(who));
        if (have.isEmpty()) {
            msg(sender, "keys-none");
            return;
        }
        for (Map.Entry<String, Integer> en : have.entrySet()) {
            Crate c = crates.all().get(en.getKey());
            msg(sender, "keys-line", "%crate%", c == null ? en.getKey() : c.name, "%amount%",
                    String.valueOf(en.getValue()));
        }
    }

    private UUID lookup(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online.getUniqueId();
        }
        OfflinePlayer off = Bukkit.getOfflinePlayerIfCached(name);
        return off == null ? null : off.getUniqueId();
    }

    /**
     * /ncrates key give|take|set &lt;player&gt; &lt;crate&gt; [amount] [virtual|item]
     * (old form without give/take/set still works: /ncrates key &lt;player&gt; &lt;crate&gt; [amount]).
     */
    private void key(CommandSender sender, String[] args) {
        int i = 1;
        String op = "give";
        if (args.length > 1) {
            String a1 = args[1].toLowerCase(Locale.ROOT);
            if (a1.equals("give") || a1.equals("take") || a1.equals("set")) {
                op = a1;
                i = 2;
            }
        }
        if (args.length < i + 2) {
            msg(sender, "usage-key");
            return;
        }
        String who = args[i];
        Crate c = crate(sender, args[i + 1]);
        if (c == null) {
            return;
        }
        boolean needsAmount = op.equals("set");
        if (needsAmount && args.length < i + 3) {
            msg(sender, "usage-key");
            return;
        }
        boolean virtual = c.allowsVirtual();
        if (args.length > i + 3) {
            String t = args[i + 3].toLowerCase(Locale.ROOT);
            if (t.startsWith("v")) {
                virtual = true;
            } else if (t.startsWith("i") || t.startsWith("p")) {
                virtual = false;
            }
        }
        if (op.equals("take") || op.equals("set")) {
            virtual = true;
        }
        if (virtual && !c.allowsVirtual()) {
            msg(sender, "mode-mismatch", "%crate%", c.name, "%mode%", c.keyMode.toLowerCase(Locale.ROOT));
            return;
        }
        if (!virtual && !c.allowsPhysical()) {
            msg(sender, "mode-mismatch", "%crate%", c.name, "%mode%", c.keyMode.toLowerCase(Locale.ROOT));
            return;
        }
        int amount = args.length > i + 2 ? parseInt(args[i + 2], 1, op.equals("set") ? 0 : 1, virtual ? 1_000_000 : 2304) : 1;

        Player online = Bukkit.getPlayerExact(who);
        UUID id = online != null ? online.getUniqueId() : (virtual ? lookup(who) : null);
        if (id == null) {
            msg(sender, "player-not-found", "%name%", Txt.esc(who));
            return;
        }
        String shownName = online != null ? online.getName() : who;
        String type = virtual ? "virtual" : "item";
        switch (op) {
            case "take" -> {
                int before = crates.virtualKeys().get(id, c.id);
                int after = crates.virtualKeys().add(id, c.id, -amount);
                msg(sender, "key-taken", "%amount%", String.valueOf(before - after), "%player%", Txt.esc(shownName),
                        "%crate%", c.name);
            }
            case "set" -> {
                crates.virtualKeys().set(id, c.id, amount);
                msg(sender, "key-set", "%amount%", String.valueOf(amount), "%player%", Txt.esc(shownName),
                        "%crate%", c.name);
            }
            default -> {
                if (virtual) {
                    crates.virtualKeys().add(id, c.id, amount);
                } else {
                    crates.giveKeys(online, c, amount, false);
                }
                msg(sender, "key-given", "%amount%", String.valueOf(amount), "%player%", Txt.esc(shownName),
                        "%crate%", c.name, "%type%", type);
                if (online != null && online != sender) {
                    msg(online, "key-received", "%amount%", String.valueOf(amount), "%crate%", c.name,
                            "%type%", type);
                }
            }
        }
    }

    // ---------------------------------------------------------------- tab completion

    private static List<String> match(List<String> options, String typed) {
        String t = typed.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(t)) {
                out.add(o);
            }
        }
        return out;
    }

    private List<String> players() {
        List<String> names = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            names.add(p.getName());
        }
        return names;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean admin = sender.hasPermission(ADMIN);
        if (args.length == 1) {
            List<String> subs = admin
                    ? List.of("menu", "list", "keys", "key", "wand", "preview", "create", "delete", "reload")
                    : List.of("keys");
            return match(subs, args[0]);
        }
        if (!admin) {
            return List.of();
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        List<String> crateIds = new ArrayList<>(crates.all().keySet());
        if (sub.equals("keys") && args.length == 2) {
            return match(players(), args[1]);
        }
        if ((sub.equals("menu") || sub.equals("wand") || sub.equals("delete") || sub.equals("preview"))
                && args.length == 2) {
            return match(crateIds, args[1]);
        }
        if (sub.equals("preview") && args.length == 3) {
            return match(crates.particleNames(), args[2]);
        }
        if (sub.equals("key")) {
            boolean op = args.length > 1 && List.of("give", "take", "set").contains(args[1].toLowerCase(Locale.ROOT));
            int base = op ? 2 : 1;
            if (args.length == 2) {
                List<String> first = new ArrayList<>(List.of("give", "take", "set"));
                first.addAll(players());
                return match(first, args[1]);
            }
            int pos = args.length - 1 - base; // 0 = player, 1 = crate, 2 = amount, 3 = type
            return switch (pos) {
                case 0 -> match(players(), args[args.length - 1]);
                case 1 -> match(crateIds, args[args.length - 1]);
                case 2 -> match(List.of("1", "5", "10", "64"), args[args.length - 1]);
                case 3 -> match(List.of("virtual", "item"), args[args.length - 1]);
                default -> List.of();
            };
        }
        return List.of();
    }
}
