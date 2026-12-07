/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.Listener
 *  org.bukkit.event.inventory.InventoryClickEvent
 *  org.bukkit.event.inventory.InventoryCloseEvent
 *  org.bukkit.event.inventory.InventoryDragEvent
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.InventoryHolder
 */
package de.neptun.pvp.listener;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.gui.DuelGui;
import de.neptun.pvp.gui.KitroomGui;
import de.neptun.pvp.gui.PartyGui;
import de.neptun.pvp.gui.PvpHolder;
import java.util.Iterator;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class GuiClickListener
implements Listener {
    private final NeptunPvp plugin;

    public GuiClickListener(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent inventoryClickEvent) {
        InventoryHolder inventoryHolder = inventoryClickEvent.getView().getTopInventory().getHolder();
        if (inventoryHolder instanceof PvpHolder) {
            PvpHolder pvpHolder = (PvpHolder)inventoryHolder;
            switch (pvpHolder.type()) {
                case KITROOM: {
                    KitroomGui.onViewClick(this.plugin, inventoryClickEvent);
                    break;
                }
                case KITROOM_ADMIN: {
                    KitroomGui.onAdminClick(this.plugin, inventoryClickEvent);
                    break;
                }
                case DUEL_SELECT: {
                    DuelGui.onSelectClick(this.plugin, inventoryClickEvent);
                    break;
                }
                case DUEL_ADMIN_SELECT: {
                    DuelGui.onAdminSelectClick(this.plugin, inventoryClickEvent);
                    break;
                }
                case DUEL_EDIT: {
                    DuelGui.onEditClick(this.plugin, inventoryClickEvent);
                    break;
                }
                case PARTY: {
                    PartyGui.onClick(this.plugin, inventoryClickEvent);
                }
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent inventoryDragEvent) {
        Inventory inventory = inventoryDragEvent.getView().getTopInventory();
        InventoryHolder inventoryHolder = inventory.getHolder();
        if (inventoryHolder instanceof PvpHolder) {
            PvpHolder pvpHolder = (PvpHolder)inventoryHolder;
            int n = inventory.getSize();
            boolean bl = false;
            Iterator iterator = inventoryDragEvent.getRawSlots().iterator();
            while (iterator.hasNext()) {
                int n2 = (Integer)iterator.next();
                if (n2 >= n) continue;
                bl = true;
                break;
            }
            if (bl) {
                switch (pvpHolder.type()) {
                    case KITROOM_ADMIN: {
                        if (!KitroomGui.dragTouchesTabs(inventoryDragEvent.getRawSlots())) break;
                        inventoryDragEvent.setCancelled(true);
                        break;
                    }
                    case DUEL_EDIT: {
                        if (!DuelGui.dragTouchesControls(inventoryDragEvent.getRawSlots(), n)) break;
                        inventoryDragEvent.setCancelled(true);
                        break;
                    }
                    default: {
                        inventoryDragEvent.setCancelled(true);
                    }
                }
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent inventoryCloseEvent) {
        InventoryHolder inventoryHolder = inventoryCloseEvent.getInventory().getHolder();
        if (inventoryHolder instanceof PvpHolder) {
            PvpHolder pvpHolder = (PvpHolder)inventoryHolder;
            switch (pvpHolder.type()) {
                case KITROOM_ADMIN: {
                    KitroomGui.onAdminClose(this.plugin, inventoryCloseEvent);
                    break;
                }
                case DUEL_EDIT: {
                    DuelGui.onEditClose(this.plugin, inventoryCloseEvent);
                }
            }
        }
    }
}

