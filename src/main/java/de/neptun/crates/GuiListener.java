package de.neptun.crates;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

public class GuiListener implements Listener {

    private static final String ADMIN = "neptuncrates.admin";

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Gui g)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) {
            return;
        }
        if (g.adminOnly() && !p.hasPermission(ADMIN)) {
            p.closeInventory();
            return;
        }
        boolean top = e.getClickedInventory() == e.getView().getTopInventory();
        if (!g.adminOnly()) {
            // public menu (preview, opening): only its own buttons work, nothing can be taken out
            if (top) {
                g.click(e);
            }
            return;
        }
        ItemStack cursor = e.getCursor();
        boolean cursorHasItem = cursor != null && !cursor.getType().isAir();

        if (!top) {
            // click in the player's own inventory: this item is "dragged" into the menu
            if (g.acceptsItems() && e.getAction() != InventoryAction.COLLECT_TO_CURSOR) {
                ItemStack clicked = e.getCurrentItem();
                if (clicked != null && !clicked.getType().isAir()) {
                    g.input(clicked);
                }
            }
            return;
        }
        if (cursorHasItem && g.acceptsItems()) {
            // item held on the cursor was dropped onto the menu
            g.input(cursor);
            return;
        }
        g.click(e);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Gui) {
            e.setCancelled(true);
        }
    }
}
