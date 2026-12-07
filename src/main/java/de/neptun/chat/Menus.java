package de.neptun.chat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** The /nchat menu: main page and the blocked words list. */
public class Menus implements Listener {

    private static final int MAIN = 0;
    private static final int WORDS = 1;
    private static final int PER_PAGE = 45;

    private final NeptunChat plugin;

    public Menus(NeptunChat plugin) {
        this.plugin = plugin;
    }

    private static class Holder implements InventoryHolder {
        final int type;
        final int page;
        Inventory inv;

        Holder(int type, int page) {
            this.type = type;
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    // ---------------------------------------------------------------- open

    public void openMain(Player p) {
        Holder h = new Holder(MAIN, 0);
        h.inv = Bukkit.createInventory(h, 27, Component.text("Chat protection"));
        fillMain(h.inv);
        p.openInventory(h.inv);
    }

    public void openWords(Player p, int page) {
        int maxPage = Math.max(0, (plugin.settings().words.size() - 1) / PER_PAGE);
        int pg = Math.max(0, Math.min(page, maxPage));
        Holder h = new Holder(WORDS, pg);
        h.inv = Bukkit.createInventory(h, 54, Component.text("Blocked words"));
        fillWords(h.inv, pg);
        p.openInventory(h.inv);
    }

    // ---------------------------------------------------------------- fill

    private void fillMain(Inventory inv) {
        Settings s = plugin.settings();
        ItemStack pane = item(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, pane);
        }
        inv.setItem(10, item(s.spamEnabled ? Material.LIME_DYE : Material.GRAY_DYE,
                "Spam limit: " + (s.spamEnabled ? "ON" : "OFF"), "Click to switch"));
        inv.setItem(11, item(Material.PAPER, "Repeats allowed: " + s.maxRepeats,
                "How often the same message may be sent in a row",
                "Left click +1, right click -1"));
        inv.setItem(12, item(Material.CLOCK, "Wait time: " + s.cooldownSeconds + "s",
                "How long to wait before sending it again",
                "Left click +30s, right click -30s",
                "Hold shift for 10s steps"));
        inv.setItem(14, item(s.wordsEnabled ? Material.LIME_DYE : Material.GRAY_DYE,
                "Word filter: " + (s.wordsEnabled ? "ON" : "OFF"), "Click to switch"));
        inv.setItem(15, item(Material.BOOK, "Blocked words (" + s.words.size() + ")", "Click to edit the list"));
        inv.setItem(22, item(Material.BARRIER, "Close"));
    }

    private void fillWords(Inventory inv, int page) {
        inv.clear();
        List<String> words = plugin.settings().words;
        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && start + i < words.size(); i++) {
            inv.setItem(i, item(Material.PAPER, words.get(start + i), "Click to remove"));
        }
        ItemStack pane = item(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 45; i < 54; i++) {
            inv.setItem(i, pane);
        }
        if (page > 0) {
            inv.setItem(45, item(Material.ARROW, "Previous page"));
        }
        inv.setItem(47, item(Material.OAK_DOOR, "Back"));
        inv.setItem(49, item(Material.EMERALD, "Add a word", "Click, then type the word in chat"));
        if ((page + 1) * PER_PAGE < words.size()) {
            inv.setItem(53, item(Material.ARROW, "Next page"));
        }
    }

    // ---------------------------------------------------------------- clicks

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder h)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) {
            return;
        }
        if (!p.hasPermission("neptunchat.admin")) {
            p.closeInventory();
            return;
        }
        if (e.getClickedInventory() != e.getView().getTopInventory()) {
            return;
        }
        int slot = e.getSlot();
        if (h.type == MAIN) {
            clickMain(p, h, slot, e);
        } else {
            clickWords(p, h, slot);
        }
    }

    private void clickMain(Player p, Holder h, int slot, InventoryClickEvent e) {
        Settings s = plugin.settings();
        boolean left = e.getClick().isLeftClick();
        boolean right = e.getClick().isRightClick();
        switch (slot) {
            case 10 -> s.spamEnabled = !s.spamEnabled;
            case 11 -> {
                if (left) s.maxRepeats = Math.min(10, s.maxRepeats + 1);
                if (right) s.maxRepeats = Math.max(1, s.maxRepeats - 1);
            }
            case 12 -> {
                int step = e.getClick().isShiftClick() ? 10 : 30;
                if (left) s.cooldownSeconds = Math.min(3600, s.cooldownSeconds + step);
                if (right) s.cooldownSeconds = Math.max(10, s.cooldownSeconds - step);
            }
            case 14 -> s.wordsEnabled = !s.wordsEnabled;
            case 15 -> {
                openWords(p, 0);
                return;
            }
            case 22 -> {
                p.closeInventory();
                return;
            }
            default -> {
                return;
            }
        }
        s.save();
        fillMain(h.inv);
    }

    private void clickWords(Player p, Holder h, int slot) {
        Settings s = plugin.settings();
        if (slot >= 0 && slot < PER_PAGE) {
            int index = h.page * PER_PAGE + slot;
            if (index < s.words.size()) {
                s.words.remove(index);
                s.save();
                openWords(p, h.page);
            }
        } else if (slot == 45 && h.page > 0) {
            openWords(p, h.page - 1);
        } else if (slot == 47) {
            openMain(p);
        } else if (slot == 49) {
            p.closeInventory();
            plugin.prompts.put(p.getUniqueId(), Boolean.TRUE);
            p.sendMessage(Component.text("Type the new word in chat. Type cancel to stop.", NamedTextColor.GRAY));
        } else if (slot == 53 && (h.page + 1) * PER_PAGE < s.words.size()) {
            openWords(p, h.page + 1);
        }
    }

    // ---------------------------------------------------------------- items

    private static ItemStack item(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
        if (lore.length > 0) {
            List<Component> lines = new ArrayList<>();
            for (String l : lore) {
                lines.add(Component.text(l, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(lines);
        }
        it.setItemMeta(meta);
        return it;
    }
}
