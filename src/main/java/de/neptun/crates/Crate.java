package de.neptun.crates;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** One crate: where it is, how it looks, how it is opened and what it gives. */
public class Crate {

    public static class Reward {
        public final ItemStack item;
        public int weight;
        /** Optional console command, %player% = winner. Empty = none. */
        public String command = "";
        /** false = the item is only the icon, the player gets nothing but the command. */
        public boolean give = true;

        public Reward(ItemStack item, int weight) {
            this.item = item;
            this.weight = weight;
        }
    }

    public final String id;
    public String name;
    public boolean enabled = true;
    public boolean placed;
    public String world = "";
    public int x, y, z;

    // look
    public String particle = "END_ROD";
    public String shape = "RING";
    public String animation = "ROULETTE";
    public double radius = 1.2;
    public double height = 2.0;
    public double speed = 1.0;
    public int density = 1;
    /** Color for the DUST particle: a name from Crates.COLORS or #RRGGBB. */
    public String color = "WHITE";
    public double dustSize = 1.2;

    // keys
    /** PHYSICAL = item, VIRTUAL = counter on the player, BOTH = either works. */
    public String keyMode = "BOTH";
    /** Item used as the key (null = default key from the config). */
    public ItemStack keyItem;
    public int keyCost = 1;
    /** true = every item that looks like keyItem opens the crate, not only keys made by the plugin. */
    public boolean keyAnyItem = false;

    // rules
    public String permission = "";
    public int cooldown = 0;
    public boolean broadcast = false;

    public final List<Reward> rewards = new ArrayList<>();

    public Crate(String id) {
        this.id = id;
        this.name = id;
    }

    public int totalWeight() {
        int total = 0;
        for (Reward r : rewards) {
            total += r.weight;
        }
        return total;
    }

    public boolean allowsPhysical() {
        return !"VIRTUAL".equals(keyMode);
    }

    public boolean allowsVirtual() {
        return !"PHYSICAL".equals(keyMode);
    }
}
