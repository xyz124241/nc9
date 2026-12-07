package de.neptun.chat;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public class ChatListener implements Listener {

    private final NeptunChat plugin;

    public ChatListener(NeptunChat plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        String text = PlainTextComponentSerializer.plainText().serialize(e.message());

        // The admin is adding a blocked word from the menu
        if (plugin.prompts.remove(p.getUniqueId()) != null) {
            e.setCancelled(true);
            Bukkit.getScheduler().runTask(plugin.host(), () -> {
                String word = Settings.clean(text);
                if (text.trim().equalsIgnoreCase("cancel") || word.isEmpty()) {
                    p.sendMessage(gray("Cancelled."));
                } else if (plugin.settings().words.contains(word)) {
                    p.sendMessage(gray("This word is already blocked."));
                } else {
                    plugin.settings().words.add(word);
                    plugin.settings().save();
                    p.sendMessage(gray("Blocked: " + word));
                }
                plugin.menus().openWords(p, 0);
            });
            return;
        }

        // OPs have every default-op permission, so they are checked like everybody else (the filter applies to OPs too)
        if (!p.isOp() && p.hasPermission("neptunchat.bypass")) {
            return;
        }

        if (plugin.settings().wordsEnabled && plugin.guard().containsBlockedWord(text)) {
            e.setCancelled(true);
            p.sendMessage(gray("Your message was blocked."));
            return;
        }

        if (plugin.settings().spamEnabled) {
            long wait = plugin.guard().checkSpam(p.getUniqueId(), text);
            if (wait > 0) {
                e.setCancelled(true);
                p.sendMessage(gray("Please wait " + wait + " seconds before sending this message again."));
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.guard().forget(e.getPlayer().getUniqueId());
        plugin.prompts.remove(e.getPlayer().getUniqueId());
    }

    private static Component gray(String s) {
        return Component.text(s, NamedTextColor.GRAY);
    }
}
