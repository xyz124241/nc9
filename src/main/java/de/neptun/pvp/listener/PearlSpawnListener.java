/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Location
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.Listener
 *  org.bukkit.event.block.Action
 *  org.bukkit.event.player.PlayerInteractEvent
 *  org.bukkit.inventory.EquipmentSlot
 */
package de.neptun.pvp.listener;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.duel.DuelMode;
import de.neptun.pvp.util.Items;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

public class PearlSpawnListener
implements Listener {
    private final NeptunPvp plugin;

    public PearlSpawnListener(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent playerInteractEvent) {
        String string;
        if (playerInteractEvent.getAction() != Action.PHYSICAL && playerInteractEvent.getHand() == EquipmentSlot.HAND && (string = Items.tagOf(playerInteractEvent.getItem(), this.plugin.spawnKey())) != null) {
            String[] stringArray;
            playerInteractEvent.setCancelled(true);
            Player player = playerInteractEvent.getPlayer();
            if (player.hasPermission("pvp.admin") && (stringArray = string.split(";")).length >= 2) {
                DuelMode duelMode = this.plugin.duels().get(stringArray[0]);
                if (duelMode == null) {
                    this.plugin.send((CommandSender)player, "duel.not-found", "%name%", stringArray[0]);
                } else {
                    int n = "2".equals(stringArray[1]) ? 2 : 1;
                    Location location = player.getLocation();
                    int slotIndex = 0;
                    if (stringArray.length >= 3) {
                        try {
                            slotIndex = Integer.parseInt(stringArray[2]);
                        }
                        catch (NumberFormatException numberFormatException) {
                            slotIndex = 0;
                        }
                    }
                    if (duelMode.slot(slotIndex) == null) {
                        slotIndex = 0;
                    }
                    this.plugin.duels().setSpawn(duelMode, slotIndex, n, location);
                    this.plugin.send((CommandSender)player, "duel.spawn-set", "%n%", String.valueOf(n) + " (slot " + (slotIndex + 1) + ")", "%name%", duelMode.getName());
                }
            }
        }
    }
}

