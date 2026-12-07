/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.Material
 *  org.bukkit.OfflinePlayer
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 *  org.bukkit.event.inventory.InventoryClickEvent
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.ItemFlag
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.meta.ItemMeta
 *  org.bukkit.inventory.meta.SkullMeta
 */
package de.neptun.pvp.gui;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.duel.DuelMode;
import de.neptun.pvp.gui.PvpHolder;
import de.neptun.pvp.party.Party;
import de.neptun.pvp.util.Items;
import de.neptun.pvp.util.Text;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

public final class PartyGui {
    private static final int MAX_HEADS = 18;
    private static final int SLOT_FFA = 24;
    private static final int SLOT_START = 25;
    private static final int SLOT_MODE = 26;

    private PartyGui() {
    }

    public static void open(NeptunPvp pvpPlugin, Player player, Party party) {
        Inventory inventory = PvpHolder.create(PvpHolder.Type.PARTY, null, 27, pvpPlugin.raw("gui.party", new String[0]));
        PartyGui.fill(pvpPlugin, inventory, party);
        player.openInventory(inventory);
    }

    private static void fill(NeptunPvp pvpPlugin, Inventory inventory, Party party) {
        inventory.clear();
        int n = 0;
        for (UUID uUID : party.getMembers()) {
            if (n >= 18) break;
            inventory.setItem(n++, PartyGui.head(uUID, party.isLeader(uUID)));
        }
        ItemStack itemStack = Items.button(Material.GRAY_STAINED_GLASS_PANE, " ", new String[0]);
        for (int i = 18; i < 27; ++i) {
            inventory.setItem(i, itemStack);
        }
        DuelMode duelMode = pvpPlugin.parties().resolveMode(party);
        String string = duelMode == null ? "&cNo mode" : duelMode.getName();
        inventory.setItem(26, Items.button(Material.DIAMOND_SWORD, "&6Mode: &f" + string, "&7Click to switch the mode."));
        inventory.setItem(25, Items.button(Material.EMERALD_BLOCK, "&a&lStart", "&7Starts the match."));
        inventory.setItem(24, Items.button(party.isFfa() ? Material.LIME_DYE : Material.GRAY_DYE, "&eFFA: " + (party.isFfa() ? "&aON" : "&cOFF"), "&7On: free-for-all in the middle.", "&7Off: teams (e.g. 2 vs 1)."));
    }

    private static ItemStack head(UUID uUID, boolean bl) {
        ItemStack itemStack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta skullMeta = (SkullMeta)itemStack.getItemMeta();
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer((UUID)uUID);
        skullMeta.setOwningPlayer(offlinePlayer);
        String string = offlinePlayer.getName() == null ? "?" : offlinePlayer.getName();
        skullMeta.displayName(Text.item((bl ? "&6\u2605 " : "&f") + string));
        skullMeta.addItemFlags(ItemFlag.values());
        itemStack.setItemMeta((ItemMeta)skullMeta);
        return itemStack;
    }

    public static void onClick(NeptunPvp pvpPlugin, InventoryClickEvent inventoryClickEvent) {
        inventoryClickEvent.setCancelled(true);
        Inventory inventory = inventoryClickEvent.getView().getTopInventory();
        if (inventoryClickEvent.getClickedInventory() == inventory) {
            Player player = (Player)inventoryClickEvent.getWhoClicked();
            Party party = pvpPlugin.parties().get(player.getUniqueId());
            if (party == null) {
                player.closeInventory();
            } else {
                int n = inventoryClickEvent.getRawSlot();
                if (n == 24 || n == 25 || n == 26) {
                    if (!party.isLeader(player.getUniqueId())) {
                        pvpPlugin.send((CommandSender)player, "party.leader-only", new String[0]);
                    } else if (n == 26) {
                        pvpPlugin.parties().cycleMode(party);
                        PartyGui.fill(pvpPlugin, inventory, party);
                    } else if (n == 24) {
                        party.setFfa(!party.isFfa());
                        PartyGui.fill(pvpPlugin, inventory, party);
                    } else {
                        pvpPlugin.parties().start(player, party);
                    }
                }
            }
        }
    }
}

