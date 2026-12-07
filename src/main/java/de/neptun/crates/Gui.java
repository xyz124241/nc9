package de.neptun.crates;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * One small menu. Every slot can have an action.
 * A menu can also accept items: when the player clicks an item in his own inventory, or puts an item
 * from the cursor onto the menu, the item is handed to {@link #onItem(Consumer)}.
 */
public class Gui implements InventoryHolder {

    private static Material filler = Material.GRAY_STAINED_GLASS_PANE;

    private final Inventory inv;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();
    private boolean adminOnly = true;
    private Consumer<ItemStack> itemInput;

    public Gui(int rows, Component title) {
        inv = Bukkit.createInventory(this, rows * 9, title);
        ItemStack pane = item(filler, " ");
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, pane);
        }
    }

    public Gui(int rows, String title) {
        this(rows, Txt.c(title));
    }

    public static void setFiller(Material m) {
        filler = m == null ? Material.GRAY_STAINED_GLASS_PANE : m;
    }

    /** Menus everybody may look at (preview, opening animation): clicks are blocked but never closed. */
    public Gui publicGui() {
        this.adminOnly = false;
        return this;
    }

    public boolean adminOnly() {
        return adminOnly;
    }

    public Gui onItem(Consumer<ItemStack> input) {
        this.itemInput = input;
        return this;
    }

    public boolean acceptsItems() {
        return itemInput != null;
    }

    void input(ItemStack it) {
        if (itemInput != null && it != null && !it.getType().isAir()) {
            itemInput.accept(it.clone());
        }
    }

    public int size() {
        return inv.getSize();
    }

    public Gui set(int slot, ItemStack item, Consumer<InventoryClickEvent> action) {
        if (slot < 0 || slot >= inv.getSize()) {
            return this;
        }
        inv.setItem(slot, item);
        if (action != null) {
            actions.put(slot, action);
        } else {
            actions.remove(slot);
        }
        return this;
    }

    public void open(Player p) {
        p.openInventory(inv);
    }

    void click(InventoryClickEvent e) {
        Consumer<InventoryClickEvent> a = actions.get(e.getSlot());
        if (a != null) {
            a.accept(e);
        }
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    public static ItemStack item(Material m, String name, String... lore) {
        return item(m, name, List.of(lore));
    }

    public static ItemStack item(Material m, String name, List<String> lore) {
        ItemStack it = new ItemStack(m == null ? Material.STONE : m);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) {
            return it;
        }
        meta.displayName(Txt.item(name));
        if (!lore.isEmpty()) {
            List<Component> lines = new ArrayList<>();
            for (String l : lore) {
                lines.add(Txt.item("<gray>" + l));
            }
            meta.lore(lines);
        }
        it.setItemMeta(meta);
        return it;
    }

    public static Component gray(String s) {
        return Component.text(s, NamedTextColor.GRAY);
    }
}
