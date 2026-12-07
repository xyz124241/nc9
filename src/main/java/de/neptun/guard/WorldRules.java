package de.neptun.guard;

import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;

import java.util.List;

/** Per-world modes: hardcore, advancements and gamerules. Menu: /nrules */
public class WorldRules implements Listener {

    private record Rule(String key, String label, GameRule<Boolean> rule) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule("keep-inventory", "Keep inventory", GameRule.KEEP_INVENTORY),
            new Rule("mob-griefing", "Mob griefing", GameRule.MOB_GRIEFING),
            new Rule("daylight-cycle", "Daylight cycle", GameRule.DO_DAYLIGHT_CYCLE),
            new Rule("weather-cycle", "Weather cycle", GameRule.DO_WEATHER_CYCLE),
            new Rule("mob-spawning", "Mob spawning", GameRule.DO_MOB_SPAWNING));

    private final NeptunGuard plugin;

    public WorldRules(NeptunGuard plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- settings

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    public boolean hardcore(String world) {
        return cfg().getBoolean("worlds." + world + ".hardcore", false);
    }

    public int reviveMinutes(String world) {
        return Math.max(0, cfg().getInt("worlds." + world + ".revive-minutes", 0));
    }

    public boolean advancements(String world) {
        return cfg().getBoolean("worlds." + world + ".advancements", true);
    }

    private void put(String world, String path, Object value) {
        cfg().set("worlds." + world + "." + path, value);
        plugin.saveConfig();
        if (path.equals("hardcore") && value instanceof Boolean on) {
            World w = Bukkit.getWorld(world);
            if (w != null) {
                setHearts(w, on);
            }
        }
    }

    /** Hardcore hearts for the world (players see them after they change world or rejoin). */
    private void setHearts(World w, boolean on) {
        try {
            w.setHardcore(on);
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Could not change the hardcore hearts of " + w.getName() + ": " + ex.getMessage());
        }
    }

    /** Applies the saved gamerules to every loaded world. */
    public void applyAll() {
        for (World w : Bukkit.getWorlds()) {
            apply(w);
        }
    }

    private void apply(World w) {
        if (cfg().contains("worlds." + w.getName() + ".hardcore")) {
            setHearts(w, hardcore(w.getName()));
        }
        for (Rule r : RULES) {
            String path = "worlds." + w.getName() + ".rules." + r.key();
            if (cfg().contains(path)) {
                w.setGameRule(r.rule(), cfg().getBoolean(path));
            }
        }
    }

    // ---------------------------------------------------------------- events

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        apply(e.getWorld());
    }

    @EventHandler
    public void onAdvancement(PlayerAdvancementCriterionGrantEvent e) {
        if (!advancements(e.getPlayer().getWorld().getName())) {
            e.setCancelled(true);
        }
    }

    // ---------------------------------------------------------------- menus

    public void openWorlds(Player p) {
        Gui g = new Gui(6, "Worlds");
        int slot = 0;
        for (World w : Bukkit.getWorlds()) {
            if (slot >= 45) {
                break;
            }
            Material m = switch (w.getEnvironment()) {
                case NETHER -> Material.NETHERRACK;
                case THE_END -> Material.END_STONE;
                default -> Material.GRASS_BLOCK;
            };
            String name = w.getName();
            g.set(slot++, Gui.item(m, name,
                    "Hardcore: " + (hardcore(name) ? "ON" : "OFF"),
                    "Advancements: " + (advancements(name) ? "ON" : "OFF"),
                    "Click to edit"), e -> openWorld(p, name));
        }
        g.set(49, Gui.item(Material.BARRIER, "Close"), e -> p.closeInventory());
        g.open(p);
    }

    public void openWorld(Player p, String name) {
        World w = Bukkit.getWorld(name);
        if (w == null) {
            openWorlds(p);
            return;
        }
        Gui g = new Gui(4, "World: " + name);

        boolean hc = hardcore(name);
        g.set(10, Gui.toggle(hc, "Hardcore", "Hardcore hearts. On death the player goes to the lobby",
                "and cannot enter this world until the time is over"), e -> {
            put(name, "hardcore", !hc);
            openWorld(p, name);
        });

        g.set(11, Gui.item(Material.CLOCK, "Revive after: " + (reviveMinutes(name) == 0 ? "never (/death reset <name>)" : reviveMinutes(name) + " min"),
                "Left click +5, right click -5", "Hold shift for 1 minute steps", "0 = only with /death reset <name>"), e -> {
            int step = e.isShiftClick() ? 1 : 5;
            int v = reviveMinutes(name);
            if (e.isLeftClick()) v += step;
            if (e.isRightClick()) v -= step;
            put(name, "revive-minutes", Math.max(0, Math.min(1440, v)));
            openWorld(p, name);
        });

        boolean adv = advancements(name);
        g.set(12, Gui.toggle(adv, "Advancements", "OFF = nobody can earn advancements here"), e -> {
            put(name, "advancements", !adv);
            openWorld(p, name);
        });

        int slot = 19;
        for (Rule r : RULES) {
            boolean on = Boolean.TRUE.equals(w.getGameRuleValue(r.rule()));
            g.set(slot++, Gui.toggle(on, r.label(), "Gamerule for this world"), e -> {
                w.setGameRule(r.rule(), !on);
                put(name, "rules." + r.key(), !on);
                openWorld(p, name);
            });
        }

        g.set(31, Gui.item(Material.OAK_DOOR, "Back"), e -> openWorlds(p));
        g.open(p);
    }
}
