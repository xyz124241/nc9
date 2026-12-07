package de.neptun.pvp.duel;

import de.neptun.pvp.area.BlockSnapshot;
import de.neptun.pvp.area.Region;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * One duel mode (kit + icon) with one or more arena slots. A slot is a pair of spawns with an optional
 * reset area. With several slots several duels of the same mode can run at the same time.
 */
public class DuelMode {
    private String name;
    private Material icon;
    private final ItemStack[] kit = new ItemStack[41];
    private final List<Slot> slots = new ArrayList<Slot>();

    /** One arena of the mode: 2 spawns and an optional area that is reset after the fight. */
    public static class Slot {
        private Location spawn1;
        private Location spawn2;
        private Region arena;
        private BlockSnapshot snapshot;
        private boolean reset = true;
        private boolean busy;

        public boolean isReady() {
            return this.spawn1 != null && this.spawn2 != null;
        }

        public Location getSpawn1() {
            return this.spawn1;
        }

        public void setSpawn1(Location location) {
            this.spawn1 = location;
        }

        public Location getSpawn2() {
            return this.spawn2;
        }

        public void setSpawn2(Location location) {
            this.spawn2 = location;
        }

        public Region getArena() {
            return this.arena;
        }

        public void setArena(Region region) {
            this.arena = region;
        }

        public BlockSnapshot getSnapshot() {
            return this.snapshot;
        }

        public void setSnapshot(BlockSnapshot blockSnapshot) {
            this.snapshot = blockSnapshot;
        }

        public boolean isReset() {
            return this.reset;
        }

        public void setReset(boolean bl) {
            this.reset = bl;
        }

        public boolean isBusy() {
            return this.busy;
        }

        public void setBusy(boolean bl) {
            this.busy = bl;
        }
    }

    public DuelMode(String string, Material material) {
        this.name = string;
        this.icon = material;
        this.slots.add(new Slot());
    }

    public String key() {
        return this.name.toLowerCase(Locale.ROOT);
    }

    /** At least one slot has both spawns. */
    public boolean isReady() {
        for (Slot slot : this.slots) {
            if (slot.isReady()) {
                return true;
            }
        }
        return false;
    }

    public List<Slot> slots() {
        return this.slots;
    }

    /** index 0 = slot 1 for the players. Null if there is no such slot. */
    public Slot slot(int index) {
        return index >= 0 && index < this.slots.size() ? this.slots.get(index) : null;
    }

    public int addSlot() {
        this.slots.add(new Slot());
        return this.slots.size() - 1;
    }

    /** Removes a slot (the first one stays). */
    public boolean removeSlot(int index) {
        if (index <= 0 || index >= this.slots.size()) {
            return false;
        }
        this.slots.remove(index);
        return true;
    }

    /** First slot that is set up and not used by a fight. */
    public Slot freeSlot() {
        for (Slot slot : this.slots) {
            if (slot.isReady() && !slot.isBusy()) {
                return slot;
            }
        }
        return null;
    }

    public boolean anyBusy() {
        for (Slot slot : this.slots) {
            if (slot.isBusy()) {
                return true;
            }
        }
        return false;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String string) {
        this.name = string;
    }

    public Material getIcon() {
        return this.icon;
    }

    public void setIcon(Material material) {
        this.icon = material;
    }

    public ItemStack[] getKit() {
        return this.kit;
    }

    // slot 1 (compatible with the old single arena)
    public Location getSpawn1() {
        return this.slots.get(0).getSpawn1();
    }

    public Location getSpawn2() {
        return this.slots.get(0).getSpawn2();
    }

    public Region getArena() {
        return this.slots.get(0).getArena();
    }
}
