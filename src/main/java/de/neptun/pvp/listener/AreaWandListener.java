/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Location
 *  org.bukkit.block.Block
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.Listener
 *  org.bukkit.event.block.Action
 *  org.bukkit.event.player.PlayerInteractEvent
 *  org.bukkit.event.player.PlayerQuitEvent
 *  org.bukkit.inventory.EquipmentSlot
 */
package de.neptun.pvp.listener;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.util.Items;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

public class AreaWandListener
implements Listener {
    private final NeptunPvp plugin;

    public AreaWandListener(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent playerInteractEvent) {
        Action action;
        if (playerInteractEvent.getHand() == EquipmentSlot.HAND && ((action = playerInteractEvent.getAction()) == Action.LEFT_CLICK_BLOCK || action == Action.RIGHT_CLICK_BLOCK) && Items.tagOf(playerInteractEvent.getItem(), this.plugin.wandKey()) != null) {
            Block block;
            playerInteractEvent.setCancelled(true);
            Player player = playerInteractEvent.getPlayer();
            if (player.hasPermission("pvp.admin") && (block = playerInteractEvent.getClickedBlock()) != null) {
                Location location = block.getLocation();
                int n = action == Action.LEFT_CLICK_BLOCK ? 1 : 2;
                this.plugin.areas().setPoint(player, n, location);
                this.plugin.send((CommandSender)player, "area.pos-set", "%n%", String.valueOf(n), "%pos%", location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent playerQuitEvent) {
        this.plugin.areas().forget(playerQuitEvent.getPlayer().getUniqueId());
    }
}

