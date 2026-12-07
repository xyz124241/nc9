/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.Material
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 *  org.bukkit.event.inventory.ClickType
 *  org.bukkit.event.inventory.InventoryClickEvent
 *  org.bukkit.event.inventory.InventoryCloseEvent
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.plugin.Plugin
 */
package de.neptun.pvp.gui;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.duel.DuelMode;
import de.neptun.pvp.gui.PvpHolder;
import de.neptun.pvp.util.Items;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public final class DuelGui {
    private static final int ITEM_SLOTS = 41;
    private static final int SLOT_PEARL_1 = 48;
    private static final int SLOT_INFO = 49;
    private static final int SLOT_PEARL_2 = 50;

    private DuelGui() {
    }

    public static int toPlayerSlot(int n) {
        if (n < 27) {
            return n + 9;
        }
        return n < 36 ? n - 27 : n;
    }

    private static ItemStack modeButton(NeptunPvp pvpPlugin, DuelMode duelMode, boolean bl) {
        ItemStack itemStack;
        String string;
        String string2 = duelMode.getSpawn1() != null ? "&aset" : "&cmissing";
        String string3 = string = duelMode.getSpawn2() != null ? "&aset" : "&cmissing";
        if (bl) {
            String string4 = duelMode.getArena() == null ? "&cnone" : (duelMode.slot(0).isReset() ? "&aReset on" : "&cReset off");
            itemStack = Items.button(duelMode.getIcon(), "&b&l" + duelMode.getName(), "&7Spawn 1: " + string2, "&7Spawn 2: " + string, "&7Arena: " + string4, "&7Slots (parallel duels): &f" + duelMode.slots().size(), "", "&eClick to edit");
        } else {
            itemStack = Items.button(duelMode.getIcon(), "&b&l" + duelMode.getName(), !duelMode.isReady() ? "&cNot ready (spawns missing)" : (pvpPlugin.matches().isBusy(duelMode) ? "&cAll arenas in use" : "&aClick to challenge"));
        }
        return Items.tag(itemStack, pvpPlugin.modeKey(), duelMode.key());
    }

    public static void openSelect(NeptunPvp pvpPlugin, Player player, Player player2) {
        Inventory inventory = PvpHolder.create(PvpHolder.Type.DUEL_SELECT, player2.getUniqueId().toString(), 27, pvpPlugin.raw("gui.duel-select", "%player%", player2.getName()));
        int n = 0;
        for (DuelMode duelMode : pvpPlugin.duels().all()) {
            if (n >= 27) break;
            inventory.setItem(n++, DuelGui.modeButton(pvpPlugin, duelMode, false));
        }
        player.openInventory(inventory);
    }

    public static void onSelectClick(NeptunPvp pvpPlugin, InventoryClickEvent inventoryClickEvent) {
        String string;
        inventoryClickEvent.setCancelled(true);
        if (inventoryClickEvent.getClickedInventory() == inventoryClickEvent.getView().getTopInventory() && (string = Items.tagOf(inventoryClickEvent.getCurrentItem(), pvpPlugin.modeKey())) != null) {
            Player player = (Player)inventoryClickEvent.getWhoClicked();
            PvpHolder pvpHolder = (PvpHolder)inventoryClickEvent.getView().getTopInventory().getHolder();
            Bukkit.getScheduler().runTask(pvpPlugin.host(), () -> {
                player.closeInventory();
                Player player2 = Bukkit.getPlayer((UUID)UUID.fromString(pvpHolder.data()));
                DuelMode duelMode = pvpPlugin.duels().get(string);
                if (player2 == null) {
                    pvpPlugin.send((CommandSender)player, "duel.player-offline", new String[0]);
                } else if (duelMode == null) {
                    pvpPlugin.send((CommandSender)player, "duel.mode-unavailable", new String[0]);
                } else {
                    pvpPlugin.duels().sendChallenge(player, player2, duelMode);
                }
            });
        }
    }

    public static void openAdminSelect(NeptunPvp pvpPlugin, Player player) {
        Inventory inventory = PvpHolder.create(PvpHolder.Type.DUEL_ADMIN_SELECT, null, 27, pvpPlugin.raw("gui.duel-admin", new String[0]));
        int n = 0;
        for (DuelMode duelMode : pvpPlugin.duels().all()) {
            if (n >= 27) break;
            inventory.setItem(n++, DuelGui.modeButton(pvpPlugin, duelMode, true));
        }
        player.openInventory(inventory);
    }

    public static void onAdminSelectClick(NeptunPvp pvpPlugin, InventoryClickEvent inventoryClickEvent) {
        String string;
        inventoryClickEvent.setCancelled(true);
        if (inventoryClickEvent.getClickedInventory() == inventoryClickEvent.getView().getTopInventory() && (string = Items.tagOf(inventoryClickEvent.getCurrentItem(), pvpPlugin.modeKey())) != null) {
            Player player = (Player)inventoryClickEvent.getWhoClicked();
            Bukkit.getScheduler().runTask(pvpPlugin.host(), () -> {
                DuelMode duelMode = pvpPlugin.duels().get(string);
                if (duelMode != null) {
                    DuelGui.openEdit(pvpPlugin, player, duelMode);
                }
            });
        }
    }

    public static void openEdit(NeptunPvp pvpPlugin, Player player, DuelMode duelMode) {
        Inventory inventory = PvpHolder.create(PvpHolder.Type.DUEL_EDIT, duelMode.key(), 54, pvpPlugin.raw("gui.duel-edit", "%name%", duelMode.getName()));
        for (int i = 0; i < 41; ++i) {
            ItemStack itemStack = duelMode.getKit()[DuelGui.toPlayerSlot(i)];
            if (itemStack == null) continue;
            inventory.setItem(i, itemStack.clone());
        }
        ItemStack itemStack = Items.button(Material.GRAY_STAINED_GLASS_PANE, " ", new String[0]);
        for (int i = 41; i < 54; ++i) {
            inventory.setItem(i, itemStack);
        }
        inventory.setItem(48, Items.button(Material.ENDER_PEARL, "&dSet spawn 1", "&7Click to get the pearl.", "&7Stand at the position and", "&7left or right click with it."));
        inventory.setItem(50, Items.button(Material.ENDER_PEARL, "&dSet spawn 2", "&7Click to get the pearl.", "&7Stand at the position and", "&7left or right click with it."));
        inventory.setItem(49, Items.button(Material.BOOK, "&eLayout", "&7Top: main inventory, then hotbar.", "&7Row 5: boots, leggings, chestplate,", "&7Helmet, offhand.", "&7Saved when you close this."));
        player.openInventory(inventory);
    }

    private static void givePearl(NeptunPvp pvpPlugin, Player player, DuelMode duelMode, int n) {
        ItemStack itemStack = Items.button(Material.ENDER_PEARL, "&dSpawn " + n + " &7(" + duelMode.getName() + ")", "&7Left or right click sets", "&7the spawn at your position.");
        Items.tag(itemStack, pvpPlugin.spawnKey(), duelMode.key() + ";" + n);
        player.getInventory().addItem(new ItemStack[]{itemStack});
        pvpPlugin.send((CommandSender)player, "duel.pearl-given", "%n%", String.valueOf(n));
    }

    public static void onEditClick(NeptunPvp pvpPlugin, InventoryClickEvent inventoryClickEvent) {
        if (inventoryClickEvent.getClick() == ClickType.DOUBLE_CLICK) {
            inventoryClickEvent.setCancelled(true);
        } else {
            Inventory inventory = inventoryClickEvent.getView().getTopInventory();
            int n = inventoryClickEvent.getRawSlot();
            if (n >= 41 && n < inventory.getSize()) {
                inventoryClickEvent.setCancelled(true);
                PvpHolder pvpHolder = (PvpHolder)inventory.getHolder();
                DuelMode duelMode = pvpPlugin.duels().get(pvpHolder.data());
                if (duelMode != null) {
                    Player player = (Player)inventoryClickEvent.getWhoClicked();
                    if (n == 48) {
                        DuelGui.givePearl(pvpPlugin, player, duelMode, 1);
                    } else if (n == 50) {
                        DuelGui.givePearl(pvpPlugin, player, duelMode, 2);
                    }
                }
            }
        }
    }

    public static void onEditClose(NeptunPvp pvpPlugin, InventoryCloseEvent inventoryCloseEvent) {
        PvpHolder pvpHolder = (PvpHolder)inventoryCloseEvent.getInventory().getHolder();
        DuelMode duelMode = pvpPlugin.duels().get(pvpHolder.data());
        if (duelMode != null) {
            Inventory inventory = inventoryCloseEvent.getInventory();
            for (int i = 0; i < 41; ++i) {
                duelMode.getKit()[DuelGui.toPlayerSlot((int)i)] = Items.cloneOrNull(inventory.getItem(i));
            }
            pvpPlugin.duels().save();
            pvpPlugin.send((CommandSender)inventoryCloseEvent.getPlayer(), "duel.kit-saved", "%name%", duelMode.getName());
        }
    }

    public static boolean dragTouchesControls(Set<Integer> set, int n) {
        for (int n2 : set) {
            if (n2 < 41 || n2 >= n) continue;
            return true;
        }
        return false;
    }
}

