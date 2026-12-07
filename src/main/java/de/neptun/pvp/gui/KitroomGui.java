/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Material
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 *  org.bukkit.event.inventory.ClickType
 *  org.bukkit.event.inventory.InventoryAction
 *  org.bukkit.event.inventory.InventoryClickEvent
 *  org.bukkit.event.inventory.InventoryCloseEvent
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.ItemStack
 */
package de.neptun.pvp.gui;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.gui.PvpHolder;
import de.neptun.pvp.kitroom.KitroomManager;
import de.neptun.pvp.util.Items;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class KitroomGui {
    private static final int[] TAB_SLOTS = new int[]{9, 18, 27, 36, 45};
    private static final Material[] TAB_ICONS = new Material[]{Material.NETHERITE_SWORD, Material.NETHERITE_BOOTS, Material.ENDER_PEARL, Material.POTION, Material.GOLDEN_APPLE};
    private static final String[] TAB_NAMES = new String[]{"Sword", "Armor", "Misc", "Potions", "Food"};

    private KitroomGui() {
    }

    public static void open(NeptunPvp pvpPlugin, Player player, boolean bl) {
        Inventory inventory = PvpHolder.create(bl ? PvpHolder.Type.KITROOM_ADMIN : PvpHolder.Type.KITROOM, KitroomManager.CATEGORIES[0], 54, pvpPlugin.raw(bl ? "gui.kitroom-admin" : "gui.kitroom", new String[0]));
        KitroomGui.fill(pvpPlugin, inventory, KitroomManager.CATEGORIES[0]);
        player.openInventory(inventory);
    }

    private static boolean isTab(int n) {
        return n >= 0 && n < 54 && n % 9 == 0;
    }

    private static int tabIndex(int n) {
        for (int i = 0; i < TAB_SLOTS.length; ++i) {
            if (TAB_SLOTS[i] != n) continue;
            return i;
        }
        return -1;
    }

    private static int contentIndex(int n) {
        return n / 9 * 8 + (n % 9 - 1);
    }

    private static void fill(NeptunPvp pvpPlugin, Inventory inventory, String string) {
        int n;
        inventory.setItem(0, Items.button(Material.GRAY_STAINED_GLASS_PANE, " ", new String[0]));
        for (int i = 0; i < TAB_SLOTS.length; ++i) {
            n = KitroomManager.CATEGORIES[i].equals(string);
            inventory.setItem(TAB_SLOTS[i], Items.button(TAB_ICONS[i], (n != 0 ? "&f&l" : "&8") + TAB_NAMES[i], n != 0 ? "&fSelected" : "&fClick to switch"));
        }
        ItemStack[] itemStackArray = pvpPlugin.kitroom().get(string);
        for (n = 0; n < 54; ++n) {
            if (KitroomGui.isTab(n)) continue;
            int n2 = KitroomGui.contentIndex(n);
            ItemStack itemStack = n2 < itemStackArray.length ? itemStackArray[n2] : null;
            inventory.setItem(n, itemStack == null ? null : itemStack.clone());
        }
    }

    private static void saveCurrent(NeptunPvp pvpPlugin, Inventory inventory, String string) {
        ItemStack[] itemStackArray = new ItemStack[48];
        for (int i = 0; i < 54 && i < inventory.getSize(); ++i) {
            if (KitroomGui.isTab(i)) continue;
            itemStackArray[KitroomGui.contentIndex((int)i)] = Items.cloneOrNull(inventory.getItem(i));
        }
        pvpPlugin.kitroom().set(string, itemStackArray);
    }

    public static void onViewClick(NeptunPvp pvpPlugin, InventoryClickEvent inventoryClickEvent) {
        Inventory inventory = inventoryClickEvent.getView().getTopInventory();
        if (inventoryClickEvent.getClickedInventory() == inventory) {
            inventoryClickEvent.setCancelled(true);
            int n = inventoryClickEvent.getRawSlot();
            if (KitroomGui.isTab(n)) {
                int n2 = KitroomGui.tabIndex(n);
                if (n2 >= 0) {
                    PvpHolder pvpHolder = (PvpHolder)inventory.getHolder();
                    pvpHolder.setData(KitroomManager.CATEGORIES[n2]);
                    KitroomGui.fill(pvpPlugin, inventory, KitroomManager.CATEGORIES[n2]);
                }
                return;
            }
            ItemStack itemStack = inventoryClickEvent.getCurrentItem();
            if (itemStack == null || itemStack.getType().isAir()) {
                return;
            }
            Player player = (Player)inventoryClickEvent.getWhoClicked();
            if (!player.getInventory().addItem(new ItemStack[]{itemStack.clone()}).isEmpty()) {
                pvpPlugin.send((CommandSender)player, "kitroom.inventory-full", new String[0]);
            }
        } else if (inventoryClickEvent.isShiftClick() || inventoryClickEvent.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            inventoryClickEvent.setCancelled(true);
        }
    }

    public static void onAdminClick(NeptunPvp pvpPlugin, InventoryClickEvent inventoryClickEvent) {
        if (inventoryClickEvent.getClick() == ClickType.DOUBLE_CLICK) {
            inventoryClickEvent.setCancelled(true);
        } else {
            Inventory inventory = inventoryClickEvent.getView().getTopInventory();
            int n = inventoryClickEvent.getRawSlot();
            if (KitroomGui.isTab(n)) {
                inventoryClickEvent.setCancelled(true);
                int n2 = KitroomGui.tabIndex(n);
                if (n2 >= 0) {
                    PvpHolder pvpHolder = (PvpHolder)inventory.getHolder();
                    KitroomGui.saveCurrent(pvpPlugin, inventory, pvpHolder.data());
                    pvpHolder.setData(KitroomManager.CATEGORIES[n2]);
                    KitroomGui.fill(pvpPlugin, inventory, KitroomManager.CATEGORIES[n2]);
                }
            }
        }
    }

    public static boolean dragTouchesTabs(Set<Integer> set) {
        for (int n : set) {
            if (!KitroomGui.isTab(n)) continue;
            return true;
        }
        return false;
    }

    public static void onAdminClose(NeptunPvp pvpPlugin, InventoryCloseEvent inventoryCloseEvent) {
        PvpHolder pvpHolder = (PvpHolder)inventoryCloseEvent.getInventory().getHolder();
        KitroomGui.saveCurrent(pvpPlugin, inventoryCloseEvent.getInventory(), pvpHolder.data());
        pvpPlugin.send((CommandSender)inventoryCloseEvent.getPlayer(), "kitroom.saved", new String[0]);
    }
}

