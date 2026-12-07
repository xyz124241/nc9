package de.neptun.crates;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * The crate wand.
 * Right-click a block: this block becomes the crate (wand is bound to a crate).
 * Right-click a crate block with an unbound wand: binds the wand to that crate.
 * Sneak + right-click a crate block: removes the crate from the block.
 * Left-click a block: shows which crate is there.
 */
public class WandListener implements Listener {

    private final NeptunCrates plugin;

    public WandListener(NeptunCrates plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        ItemStack it = e.getItem();
        if (!plugin.isWand(it)) {
            return;
        }
        Action a = e.getAction();
        if (a != Action.LEFT_CLICK_BLOCK && a != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        e.setCancelled(true);
        Player p = e.getPlayer();
        Block b = e.getClickedBlock();
        if (b == null || !p.hasPermission("neptuncrates.admin")) {
            return;
        }
        Crates crates = plugin.crates();
        Crate at = crates.crateAt(b);
        String id = plugin.wandCrate(it);
        Crate bound = id == null ? null : crates.all().get(id);

        if (a == Action.LEFT_CLICK_BLOCK) {
            if (at != null) {
                plugin.msg(p, "wand-info", "%crate%", at.name, "%id%", at.id);
            } else {
                plugin.msg(p, "wand-nothing");
            }
            return;
        }
        if (p.isSneaking()) {
            if (at != null) {
                crates.unplace(at);
                plugin.msg(p, "wand-removed", "%crate%", at.name);
            } else {
                plugin.msg(p, "wand-nothing");
            }
            return;
        }
        if (bound == null) {
            if (at != null) {
                p.getInventory().setItemInMainHand(plugin.wand(at));
                plugin.msg(p, "wand-bound", "%crate%", at.name);
            } else {
                plugin.msg(p, "wand-unbound");
            }
            return;
        }
        crates.place(bound, b);
        plugin.msg(p, "placed", "%crate%", bound.name, "%x%", String.valueOf(bound.x), "%y%", String.valueOf(bound.y),
                "%z%", String.valueOf(bound.z));
    }
}
