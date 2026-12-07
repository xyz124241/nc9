package de.neptun.crates;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * All crate menus. Titles, buttons (material, name, lore, slot) and fillers come from
 * plugins/NeptunCore/crates/config.yml under "menu".
 */
public class Menus {

    private static final int PER_PAGE = 45;

    private final NeptunCrates plugin;

    public Menus(NeptunCrates plugin) {
        this.plugin = plugin;
        applyFiller();
    }

    public void applyFiller() {
        Material m = Material.matchMaterial(plugin.getConfig().getString("menu.filler", "GRAY_STAINED_GLASS_PANE"));
        Gui.setFiller(m);
    }

    // ---------------------------------------------------------------- config helpers

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    private String title(String id, String... ph) {
        return NeptunCrates.fmt(cfg().getString("menu.titles." + id, id), ph);
    }

    private int slot(String id, int def) {
        return cfg().getInt("menu.items." + id + ".slot", def);
    }

    private Material material(String id, Material def) {
        Material m = Material.matchMaterial(cfg().getString("menu.items." + id + ".material", def.name()));
        return m == null ? def : m;
    }

    private List<String> lore(String id, String... ph) {
        List<String> out = new ArrayList<>();
        for (String l : cfg().getStringList("menu.items." + id + ".lore")) {
            out.add(NeptunCrates.fmt(l, ph));
        }
        return out;
    }

    private ItemStack btn(String id, Material def, String... ph) {
        String name = NeptunCrates.fmt(cfg().getString("menu.items." + id + ".name", id), ph);
        return Gui.item(material(id, def), name, lore(id, ph));
    }

    private static String[] join(String[] a, String... b) {
        String[] r = new String[a.length + b.length];
        System.arraycopy(a, 0, r, 0, a.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    private String[] ph(Crate c, String... more) {
        String state = c.enabled ? plugin.raw("word-on") : plugin.raw("word-off");
        String place = c.placed ? c.world + " " + c.x + ", " + c.y + ", " + c.z : plugin.raw("word-not-placed");
        return join(new String[]{
                "%crate%", c.name, "%id%", c.id, "%rewards%", String.valueOf(c.rewards.size()),
                "%state%", state, "%place%", place, "%particle%", c.particle, "%shape%", nice(c.shape),
                "%animation%", nice(c.animation), "%mode%", nice(c.keyMode), "%cost%", String.valueOf(c.keyCost),
                "%cooldown%", c.cooldown <= 0 ? plugin.raw("word-none") : Txt.time(c.cooldown),
                "%permission%", c.permission.isEmpty() ? plugin.raw("word-none") : c.permission,
                "%color%", c.color, "%size%", num(c.dustSize), "%radius%", num(c.radius), "%height%", num(c.height),
                "%density%", String.valueOf(c.density), "%speed%", num(c.speed),
                "%broadcast%", c.broadcast ? plugin.raw("word-on") : plugin.raw("word-off"),
                "%anyitem%", c.keyAnyItem ? plugin.raw("word-on") : plugin.raw("word-off")
        }, more);
    }

    private static String cycle(String[] opts, String cur, boolean back) {
        int i = 0;
        for (int n = 0; n < opts.length; n++) {
            if (opts[n].equals(cur)) {
                i = n;
            }
        }
        i = (i + (back ? opts.length - 1 : 1)) % opts.length;
        return opts[i];
    }

    private static String nice(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        return s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String num(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private static double step(double value, double step, double bigStep, org.bukkit.event.inventory.InventoryClickEvent e,
                               double min, double max) {
        double s = e.isShiftClick() ? bigStep : step;
        double v = value + (e.isRightClick() ? -s : s);
        v = Math.round(v * 10.0) / 10.0;
        return Math.max(min, Math.min(max, v));
    }

    private ItemStack withLore(ItemStack base, List<String> lines) {
        ItemStack it = base.clone();
        ItemMeta m = it.getItemMeta();
        if (m == null) {
            return it;
        }
        List<Component> lore = m.hasLore() && m.lore() != null ? new ArrayList<>(m.lore()) : new ArrayList<>();
        for (String l : lines) {
            lore.add(Txt.item("<gray>" + l));
        }
        m.lore(lore);
        it.setItemMeta(m);
        return it;
    }

    // ---------------------------------------------------------------- list

    public void openList(Player p) {
        openList(p, 0);
    }

    public void openList(Player p, int page) {
        List<Crate> list = new ArrayList<>(plugin.crates().all().values());
        int maxPage = Math.max(0, (list.size() - 1) / PER_PAGE);
        int pg = Math.max(0, Math.min(page, maxPage));
        Gui g = new Gui(6, title("list", "%page%", String.valueOf(pg + 1), "%pages%", String.valueOf(maxPage + 1)));
        for (int i = 0; i < PER_PAGE && pg * PER_PAGE + i < list.size(); i++) {
            Crate c = list.get(pg * PER_PAGE + i);
            Material def = c.enabled ? (c.placed ? Material.CHEST : Material.ENDER_CHEST) : Material.BARRIER;
            g.set(i, btn("crate-entry", def, ph(c)), e -> {
                if (e.isRightClick()) {
                    openPreview(p, c, true);
                } else {
                    openCrate(p, c);
                }
            });
        }
        if (pg > 0) {
            g.set(slot("prev-page", 45), btn("prev-page", Material.ARROW), e -> openList(p, pg - 1));
        }
        g.set(slot("list-wand", 46), btn("list-wand", Material.BLAZE_ROD), e -> {
            p.getInventory().addItem(plugin.wand(null));
            plugin.msg(p, "wand-given-unbound");
        });
        g.set(slot("list-reload", 47), btn("list-reload", Material.COMPARATOR), e -> {
            plugin.reloadAll();
            plugin.msg(p, "reloaded");
            openList(p, pg);
        });
        g.set(slot("new-crate", 49), btn("new-crate", Material.EMERALD), e ->
                plugin.prompts().ask(p, plugin.raw("prompt-new"), name -> {
                    if (name != null) {
                        Crate c = plugin.crates().create(name);
                        if (c == null) {
                            plugin.msg(p, "name-used");
                        } else {
                            plugin.msg(p, "created", "%crate%", c.name);
                            openCrate(p, c);
                            return;
                        }
                    }
                    openList(p, pg);
                }));
        g.set(slot("list-close", 52), btn("list-close", Material.BARRIER), e -> p.closeInventory());
        if (pg < maxPage) {
            g.set(slot("next-page", 53), btn("next-page", Material.ARROW), e -> openList(p, pg + 1));
        }
        g.open(p);
    }

    // ---------------------------------------------------------------- one crate

    public void openCrate(Player p, Crate c) {
        String[] ph = ph(c);
        Gui g = new Gui(6, title("crate", ph));
        g.set(slot("enabled", 10), btn(c.enabled ? "enabled-on" : "enabled-off",
                c.enabled ? Material.LIME_DYE : Material.GRAY_DYE, ph), e -> {
            c.enabled = !c.enabled;
            plugin.crates().save();
            openCrate(p, c);
        });
        g.set(slot("rename", 11), btn("rename", Material.NAME_TAG, ph), e ->
                plugin.prompts().ask(p, plugin.raw("prompt-rename"), name -> {
                    if (name != null) {
                        c.name = name;
                        plugin.crates().save();
                    }
                    openCrate(p, c);
                }));
        g.set(slot("place", 12), btn("place", Material.GRASS_BLOCK, ph), e -> {
            if (e.isRightClick()) {
                plugin.crates().unplace(c);
                openCrate(p, c);
            } else {
                plugin.crates().startPlacing(p, c);
            }
        });
        g.set(slot("crate-wand", 13), btn("crate-wand", Material.BLAZE_ROD, ph), e -> {
            p.getInventory().addItem(plugin.wand(c));
            plugin.msg(p, "wand-given", "%crate%", c.name);
        });
        g.set(slot("look", 14), btn("look", Material.BLAZE_POWDER, ph), e -> openEffects(p, c));
        g.set(slot("animation", 15), btn("animation", Material.FIREWORK_ROCKET, ph), e -> {
            c.animation = cycle(Crates.ANIMATIONS, c.animation, e.isRightClick());
            plugin.crates().save();
            openCrate(p, c);
        });
        g.set(slot("keys", 16), btn("keys", Material.TRIPWIRE_HOOK, ph), e -> openKeys(p, c));

        g.set(slot("rewards", 19), btn("rewards", Material.DIAMOND, ph), e -> openRewards(p, c, 0));
        g.set(slot("preview-rewards", 20), btn("preview-rewards", Material.ENDER_EYE, ph),
                e -> openPreview(p, c, true));
        g.set(slot("preview-particles", 21), btn("preview-particles", Material.SPYGLASS, ph),
                e -> plugin.crates().preview(p, c, c.particle, () -> openCrate(p, c)));
        g.set(slot("permission", 22), btn("permission", Material.PAPER, ph), e -> {
            if (e.isRightClick()) {
                c.permission = "";
                plugin.crates().save();
                openCrate(p, c);
                return;
            }
            plugin.prompts().ask(p, plugin.raw("prompt-permission"), text -> {
                if (text != null) {
                    c.permission = text.equalsIgnoreCase("none") ? "" : text;
                    plugin.crates().save();
                }
                openCrate(p, c);
            });
        });
        g.set(slot("cooldown", 23), btn("cooldown", Material.CLOCK, ph), e -> {
            int stepSec = e.isShiftClick() ? 60 : 5;
            c.cooldown = Math.max(0, Math.min(86400, c.cooldown + (e.isRightClick() ? -stepSec : stepSec)));
            plugin.crates().save();
            openCrate(p, c);
        });
        g.set(slot("broadcast", 24), btn("broadcast", Material.BELL, ph), e -> {
            c.broadcast = !c.broadcast;
            plugin.crates().save();
            openCrate(p, c);
        });
        g.set(slot("delete", 43), btn("delete", Material.TNT, ph), e -> {
            if (!e.isShiftClick()) {
                plugin.msg(p, "delete-hint");
                return;
            }
            plugin.crates().delete(c);
            plugin.msg(p, "deleted", "%crate%", c.name);
            openList(p);
        });
        g.set(slot("back", 49), btn("back", Material.OAK_DOOR, ph), e -> openList(p));
        g.open(p);
    }

    // ---------------------------------------------------------------- look / particles

    public void openEffects(Player p, Crate c) {
        String[] ph = ph(c);
        Gui g = new Gui(4, title("effects", ph));
        g.set(slot("fx-particle", 10), btn("fx-particle", Material.BLAZE_POWDER, ph), e -> openParticles(p, c, 0));
        g.set(slot("fx-shape", 11), btn("fx-shape", Material.NAUTILUS_SHELL, ph), e -> {
            c.shape = cycle(Crates.SHAPES, c.shape, e.isRightClick());
            plugin.crates().save();
            openEffects(p, c);
        });
        g.set(slot("fx-color", 12), btn("fx-color", Material.RED_DYE, ph), e -> {
            if (e.isShiftClick()) {
                plugin.prompts().ask(p, plugin.raw("prompt-color"), text -> {
                    if (text != null) {
                        String t = text.trim().toUpperCase(Locale.ROOT);
                        if (Crates.COLORS.containsKey(t) || t.matches("#[0-9A-F]{6}")) {
                            c.color = t;
                            plugin.crates().save();
                        } else {
                            plugin.msg(p, "color-invalid");
                        }
                    }
                    openEffects(p, c);
                });
                return;
            }
            String[] names = Crates.COLORS.keySet().toArray(new String[0]);
            c.color = cycle(names, c.color, e.isRightClick());
            plugin.crates().save();
            openEffects(p, c);
        });
        g.set(slot("fx-size", 13), btn("fx-size", Material.GLOWSTONE_DUST, ph), e -> {
            c.dustSize = step(c.dustSize, 0.2, 1.0, e, 0.2, 4.0);
            plugin.crates().save();
            openEffects(p, c);
        });
        g.set(slot("fx-radius", 14), btn("fx-radius", Material.HEART_OF_THE_SEA, ph), e -> {
            c.radius = step(c.radius, 0.1, 0.5, e, 0.3, 5.0);
            plugin.crates().save();
            openEffects(p, c);
        });
        g.set(slot("fx-height", 15), btn("fx-height", Material.LADDER, ph), e -> {
            c.height = step(c.height, 0.1, 0.5, e, 0.3, 6.0);
            plugin.crates().save();
            openEffects(p, c);
        });
        g.set(slot("fx-density", 16), btn("fx-density", Material.GUNPOWDER, ph), e -> {
            c.density = Math.max(1, Math.min(5, c.density + (e.isRightClick() ? -1 : 1)));
            plugin.crates().save();
            openEffects(p, c);
        });
        g.set(slot("fx-speed", 19), btn("fx-speed", Material.SUGAR, ph), e -> {
            c.speed = step(c.speed, 0.1, 0.5, e, 0.2, 4.0);
            plugin.crates().save();
            openEffects(p, c);
        });
        g.set(slot("fx-preview", 21), btn("fx-preview", Material.SPYGLASS, ph),
                e -> plugin.crates().preview(p, c, c.particle, () -> openEffects(p, c)));
        g.set(slot("fx-back", 31), btn("back", Material.OAK_DOOR, ph), e -> openCrate(p, c));
        g.open(p);
    }

    private void openParticles(Player p, Crate c, int page) {
        List<String> all = plugin.crates().particleNames();
        int maxPage = Math.max(0, (all.size() - 1) / PER_PAGE);
        int pg = Math.max(0, Math.min(page, maxPage));
        Gui g = new Gui(6, title("particles", ph(c, "%page%", String.valueOf(pg + 1), "%pages%",
                String.valueOf(maxPage + 1))));
        for (int i = 0; i < PER_PAGE && pg * PER_PAGE + i < all.size(); i++) {
            String name = all.get(pg * PER_PAGE + i);
            boolean on = name.equals(c.particle);
            String id = on ? "particle-selected" : "particle-entry";
            g.set(i, btn(id, on ? Material.LIME_DYE : Material.BLAZE_POWDER, ph(c, "%particle%", name)), e -> {
                if (e.isRightClick() || e.isShiftClick()) {
                    c.particle = name;
                    plugin.crates().save();
                    openEffects(p, c);
                } else {
                    plugin.crates().preview(p, c, name, () -> openParticles(p, c, pg));
                }
            });
        }
        if (pg > 0) {
            g.set(slot("prev-page", 45), btn("prev-page", Material.ARROW), e -> openParticles(p, c, pg - 1));
        }
        g.set(slot("particle-help", 47), btn("particle-help", Material.BOOK, ph(c)), null);
        g.set(slot("particles-back", 49), btn("back", Material.OAK_DOOR, ph(c)), e -> openEffects(p, c));
        if (pg < maxPage) {
            g.set(slot("next-page", 53), btn("next-page", Material.ARROW), e -> openParticles(p, c, pg + 1));
        }
        g.open(p);
    }

    // ---------------------------------------------------------------- keys

    public void openKeys(Player p, Crate c) {
        String[] ph = ph(c, "%virtual%", String.valueOf(plugin.crates().virtualCount(p, c)),
                "%physical%", String.valueOf(plugin.crates().physicalCount(p, c)));
        Gui g = new Gui(4, title("keys", ph));
        g.onItem(item -> {
            item.setAmount(1);
            c.keyItem = item;
            plugin.crates().save();
            plugin.msg(p, "key-item-set");
            openKeys(p, c);
        });
        g.set(slot("k-mode", 10), btn("k-mode", Material.COMPARATOR, ph), e -> {
            c.keyMode = cycle(Crates.KEY_MODES, c.keyMode, e.isRightClick());
            plugin.crates().save();
            openKeys(p, c);
        });
        ItemStack shown = withLore(c.keyItem != null ? c.keyItem.clone() : plugin.crates().defaultKey(c), lore("k-item", ph));
        g.set(slot("k-item", 11), shown, e -> {
            if (e.isRightClick()) {
                c.keyItem = null;
                plugin.crates().save();
                plugin.msg(p, "key-item-reset");
                openKeys(p, c);
                return;
            }
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType().isAir()) {
                plugin.msg(p, "hold-item");
                return;
            }
            ItemStack copy = hand.clone();
            copy.setAmount(1);
            c.keyItem = copy;
            plugin.crates().save();
            plugin.msg(p, "key-item-set");
            openKeys(p, c);
        });
        g.set(slot("k-name", 12), btn("k-name", Material.NAME_TAG, ph), e ->
                plugin.prompts().ask(p, plugin.raw("prompt-key-name"), text -> {
                    if (text != null) {
                        ItemStack base = c.keyItem != null ? c.keyItem.clone() : plugin.crates().defaultKey(c);
                        ItemMeta m = base.getItemMeta();
                        if (m != null) {
                            m.displayName(Txt.item(text));
                            base.setItemMeta(m);
                            c.keyItem = base;
                            plugin.crates().save();
                        }
                    }
                    openKeys(p, c);
                }));
        g.set(slot("k-cost", 13), btn("k-cost", Material.GOLD_NUGGET, ph), e -> {
            int step = e.isShiftClick() ? 5 : 1;
            c.keyCost = Math.max(1, Math.min(64, c.keyCost + (e.isRightClick() ? -step : step)));
            plugin.crates().save();
            openKeys(p, c);
        });
        g.set(slot("k-any", 14), btn(c.keyAnyItem ? "k-any-on" : "k-any-off",
                c.keyAnyItem ? Material.LIME_DYE : Material.GRAY_DYE, ph), e -> {
            c.keyAnyItem = !c.keyAnyItem;
            plugin.crates().save();
            openKeys(p, c);
        });
        g.set(slot("k-give-item", 19), btn("k-give-item", Material.TRIPWIRE_HOOK, ph), e -> {
            int n = e.isShiftClick() ? 16 : 1;
            plugin.crates().giveKeys(p, c, n, false);
            plugin.msg(p, "key-given-self", "%amount%", String.valueOf(n), "%crate%", c.name, "%type%", "item");
        });
        g.set(slot("k-give-virtual", 20), btn("k-give-virtual", Material.ENDER_PEARL, ph), e -> {
            int n = e.isShiftClick() ? 16 : 1;
            if (e.isRightClick()) {
                plugin.crates().virtualKeys().add(p.getUniqueId(), c.id, -n);
            } else {
                plugin.crates().virtualKeys().add(p.getUniqueId(), c.id, n);
            }
            openKeys(p, c);
        });
        g.set(slot("k-balance", 21), btn("k-balance", Material.BOOK, ph), null);
        g.set(slot("k-back", 31), btn("back", Material.OAK_DOOR, ph), e -> openCrate(p, c));
        g.open(p);
    }

    // ---------------------------------------------------------------- rewards

    private String chance(Crate c, Crate.Reward r) {
        int total = Math.max(1, c.totalWeight());
        return String.format(Locale.ROOT, "%.1f", r.weight * 100.0 / total);
    }

    public void openRewards(Player p, Crate c, int page) {
        int maxPage = Math.max(0, (c.rewards.size() - 1) / PER_PAGE);
        int pg = Math.max(0, Math.min(page, maxPage));
        Gui g = new Gui(6, title("rewards", ph(c, "%page%", String.valueOf(pg + 1), "%pages%",
                String.valueOf(maxPage + 1))));
        g.onItem(item -> {
            c.rewards.add(new Crate.Reward(item, 1));
            plugin.crates().save();
            plugin.msg(p, "reward-added");
            openRewards(p, c, (c.rewards.size() - 1) / PER_PAGE);
        });
        for (int i = 0; i < PER_PAGE && pg * PER_PAGE + i < c.rewards.size(); i++) {
            Crate.Reward r = c.rewards.get(pg * PER_PAGE + i);
            List<String> lines = new ArrayList<>();
            for (String l : cfg().getStringList("menu.rewards.lore")) {
                lines.add(NeptunCrates.fmt(l, "%weight%", String.valueOf(r.weight), "%chance%", chance(c, r),
                        "%command%", r.command.isEmpty() ? plugin.raw("word-none") : Txt.esc(r.command),
                        "%give%", r.give ? plugin.raw("word-on") : plugin.raw("word-off")));
            }
            g.set(i, withLore(r.item, lines), e -> {
                ClickType t = e.getClick();
                if (t == ClickType.DROP || t == ClickType.CONTROL_DROP) {
                    c.rewards.remove(r);
                } else if (t == ClickType.SWAP_OFFHAND) {
                    plugin.prompts().ask(p, plugin.raw("prompt-reward-command"), text -> {
                        if (text != null) {
                            r.command = text.equalsIgnoreCase("none") ? "" : text;
                            plugin.crates().save();
                        }
                        openRewards(p, c, pg);
                    });
                    return;
                } else if (t == ClickType.NUMBER_KEY) {
                    r.give = !r.give;
                } else if (e.isLeftClick()) {
                    r.weight = Math.min(100000, r.weight + (e.isShiftClick() ? 10 : 1));
                } else if (e.isRightClick()) {
                    r.weight = Math.max(1, r.weight - (e.isShiftClick() ? 10 : 1));
                }
                plugin.crates().save();
                openRewards(p, c, pg);
            });
        }
        if (pg > 0) {
            g.set(slot("prev-page", 45), btn("prev-page", Material.ARROW), e -> openRewards(p, c, pg - 1));
        }
        g.set(slot("rewards-back", 47), btn("back", Material.OAK_DOOR, ph(c)), e -> openCrate(p, c));
        g.set(slot("add-hand", 49), btn("add-hand", Material.EMERALD, ph(c)), e -> {
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType().isAir()) {
                plugin.msg(p, "hold-item");
                return;
            }
            c.rewards.add(new Crate.Reward(hand.clone(), 1));
            plugin.crates().save();
            plugin.msg(p, "reward-added");
            openRewards(p, c, (c.rewards.size() - 1) / PER_PAGE);
        });
        g.set(slot("rewards-help", 51), btn("rewards-help", Material.BOOK, ph(c)), null);
        if (pg < maxPage) {
            g.set(slot("next-page", 53), btn("next-page", Material.ARROW), e -> openRewards(p, c, pg + 1));
        }
        g.open(p);
    }

    // ---------------------------------------------------------------- preview (everybody)

    /** Left-click on the crate block: everybody can look at the rewards. */
    public void openPreview(Player p, Crate c) {
        openPreview(p, c, false);
    }

    public void openPreview(Player p, Crate c, boolean fromMenu) {
        Gui g = new Gui(6, title("preview", ph(c)));
        if (!fromMenu) {
            g.publicGui();
        }
        int slot = 0;
        for (Crate.Reward r : c.rewards) {
            if (slot >= PER_PAGE) {
                break;
            }
            List<String> lines = new ArrayList<>();
            for (String l : cfg().getStringList("menu.preview.lore")) {
                lines.add(NeptunCrates.fmt(l, "%weight%", String.valueOf(r.weight), "%chance%", chance(c, r)));
            }
            g.set(slot++, withLore(r.item, lines), null);
        }
        if (fromMenu) {
            g.set(slot("preview-back", 49), btn("back", Material.OAK_DOOR, ph(c)), e -> openCrate(p, c));
        } else {
            g.set(slot("preview-close", 49), btn("preview-close", Material.BARRIER, ph(c)), e -> p.closeInventory());
        }
        g.open(p);
    }
}
