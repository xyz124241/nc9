package de.neptun.messages;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class MenuListener implements Listener {
   private final NeptunMessages plugin;
   private final Map<UUID, MenuListener.Input> awaiting = new ConcurrentHashMap<>();

   public MenuListener(NeptunMessages plugin) {
      this.plugin = plugin;
   }

   @EventHandler
   public void onClick(InventoryClickEvent event) {
      if (event.getView().getTopInventory().getHolder() instanceof NMMenu menu) {
         event.setCancelled(true);
         if (event.getWhoClicked() instanceof Player player) {
            if (!NeptunMessages.allowed(player)) {
               player.closeInventory();
            } else if (event.getClickedInventory() != null && event.getClickedInventory() == event.getView().getTopInventory()) {
               this.handleClick(player, menu, event.getSlot());
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent event) {
      if (event.getView().getTopInventory().getHolder() instanceof NMMenu) {
         event.setCancelled(true);
      }
   }

   private void handleClick(Player player, NMMenu menu, int slot) {
      Draft draft = menu.draft();
      switch (slot) {
         case 4:
         case 48:
            this.preview(player, draft);
            break;
         case 5:
         case 6:
         case 7:
         case 8:
         case 9:
         case 15:
         case 17:
         case 18:
         case 24:
         case 26:
         case 27:
         case 28:
         case 29:
         case 30:
         case 31:
         case 32:
         case 33:
         case 34:
         case 35:
         case 36:
         case 37:
         case 38:
         case 39:
         case 40:
         case 41:
         case 42:
         case 43:
         case 44:
         case 45:
         case 47:
         case 49:
         case 51:
         default:
            this.handleColorClick(menu, draft, slot);
            break;
         case 10:
            this.startInput(player, MenuListener.Input.TEXT);
            break;
         case 11:
            draft.legacy = !draft.legacy;
            menu.render();
            break;
         case 12:
            draft.prefix = !draft.prefix;
            menu.render();
            break;
         case 13:
            draft.display = draft.display.next();
            menu.render();
            break;
         case 14:
            draft.sound = !draft.sound;
            menu.render();
            break;
         case 16:
            draft.text = "";
            menu.render();
            break;
         case 19:
            draft.bold = !draft.bold;
            menu.render();
            break;
         case 20:
            draft.italic = !draft.italic;
            menu.render();
            break;
         case 21:
            draft.underlined = !draft.underlined;
            menu.render();
            break;
         case 22:
            draft.strikethrough = !draft.strikethrough;
            menu.render();
            break;
         case 23:
            draft.obfuscated = !draft.obfuscated;
            menu.render();
            break;
         case 25:
            draft.resetStyle();
            menu.render();
            break;
         case 46:
            this.startInput(player, MenuListener.Input.HEX);
            break;
         case 50:
            this.send(player, draft);
            break;
         case 52:
            player.closeInventory();
      }
   }

   private void handleColorClick(NMMenu menu, Draft draft, int slot) {
      for (int i = 0; i < NMMenu.COLOR_SLOTS.length; i++) {
         if (NMMenu.COLOR_SLOTS[i] == slot) {
            TextColor clicked = NMMenu.COLORS.get(i).color();
            draft.color = clicked.equals(draft.color) ? null : clicked;
            menu.render();
            return;
         }
      }
   }

   private void preview(Player player, Draft draft) {
      if (!draft.hasText()) {
         player.sendMessage(Component.text("Gib zuerst einen Text ein.", NamedTextColor.RED));
      } else {
         this.plugin.sender().preview(player, draft);
      }
   }

   private void send(Player player, Draft draft) {
      if (!draft.hasText()) {
         player.sendMessage(Component.text("Gib zuerst einen Text ein.", NamedTextColor.RED));
      } else {
         player.closeInventory();
         MessageSender.Result result = this.plugin.sender().broadcast(draft, player.getName());
         player.sendMessage(Component.text("\u2714 Gesendet an " + result.players() + " Spieler in " + result.worlds() + " Welt(en).", NamedTextColor.GREEN));
      }
   }

   private void startInput(Player player, MenuListener.Input type) {
      this.awaiting.put(player.getUniqueId(), type);
      player.closeInventory();
      if (type == MenuListener.Input.TEXT) {
         player.sendMessage(Component.text("Schreibe jetzt deinen Text in den Chat (MiniMessage oder &-Codes). Zum Abbrechen: abbrechen", NamedTextColor.AQUA));
      } else {
         player.sendMessage(Component.text("Schreibe jetzt eine Hex-Farbe in den Chat, z. B. #ff8800. Zum Abbrechen: abbrechen", NamedTextColor.AQUA));
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onChat(AsyncChatEvent event) {
      Player player = event.getPlayer();
      if (this.awaiting.containsKey(player.getUniqueId())) {
         event.setCancelled(true);
         String raw = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
         Bukkit.getScheduler().runTask(this.plugin.host(), () -> this.finishInput(player, raw));
      }
   }

   private void finishInput(Player player, String raw) {
      MenuListener.Input type = this.awaiting.remove(player.getUniqueId());
      if (type != null && player.isOnline() && NeptunMessages.allowed(player)) {
         Draft draft = this.plugin.draft(player.getUniqueId());
         if (raw.equalsIgnoreCase("abbrechen")) {
            player.sendMessage(Component.text("Abgebrochen.", NamedTextColor.GRAY));
         } else if (type == MenuListener.Input.TEXT) {
            draft.text = raw;
         } else {
            String hex = raw.startsWith("#") ? raw : "#" + raw;
            TextColor parsed = TextColor.fromHexString(hex);
            if (parsed == null) {
               player.sendMessage(Component.text("Das ist keine g\u00fcltige Hex-Farbe (Beispiel: #ff8800).", NamedTextColor.RED));
            } else {
               draft.color = parsed;
            }
         }

         if (draft.hasText()) {
            this.plugin.sender().preview(player, draft);
         }

         new NMMenu(this.plugin, draft).open(player);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.awaiting.remove(event.getPlayer().getUniqueId());
   }

   private static enum Input {
      TEXT,
      HEX;

      private Input() {
      }
   }
}
