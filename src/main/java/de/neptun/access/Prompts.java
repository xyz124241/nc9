package de.neptun.access;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Lets a menu ask for a text input. The next chat message of the player is the answer. */
public class Prompts implements Listener {

    private final NeptunAccess plugin;
    private final Map<UUID, Consumer<String>> pending = new ConcurrentHashMap<>();

    public Prompts(NeptunAccess plugin) {
        this.plugin = plugin;
    }

    /** done gets the text, or null if the player typed cancel. */
    public void ask(Player p, String question, Consumer<String> done) {
        p.closeInventory();
        pending.put(p.getUniqueId(), done);
        p.sendMessage(Gui.gray(question + " (type cancel to stop)"));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Consumer<String> done = pending.remove(e.getPlayer().getUniqueId());
        if (done == null) {
            return;
        }
        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
        Bukkit.getScheduler().runTask(plugin.host(), () -> done.accept(text.equalsIgnoreCase("cancel") || text.isEmpty() ? null : text));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        pending.remove(e.getPlayer().getUniqueId());
    }
}
