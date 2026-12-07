package de.neptun.pets;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MenuType;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.view.AnvilView;
import org.bukkit.inventory.view.builder.LocationInventoryViewBuilder;

final class AnvilNamer implements Listener {
   private final NeptunPets plugin;
   private final Map<UUID, AnvilNamer.Session> sessions = new HashMap<>();

   AnvilNamer(NeptunPets plugin) {
      this.plugin = plugin;
   }

   void open(Player p, Consumer<Component> done, Runnable cancel) {
      try {
         AnvilView view = (AnvilView)((LocationInventoryViewBuilder)MenuType.ANVIL.builder())
            .title(Component.text("Name (MiniMessage)"))
            .checkReachable(false)
            .build(p);
         ItemStack paper = new ItemStack(Material.PAPER);
         ItemMeta meta = paper.getItemMeta();
         meta.displayName(Component.text("Name hier eingeben", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
         meta.lore(
            List.of(
               Component.text("MiniMessage erlaubt, z. B.", NamedTextColor.DARK_GRAY),
               Component.text("<red>Bello</red>  <rainbow>Max</rainbow>", NamedTextColor.DARK_GRAY)
            )
         );
         paper.setItemMeta(meta);
         view.getTopInventory().setItem(0, paper);
         this.sessions.put(p.getUniqueId(), new AnvilNamer.Session(done, cancel));
         p.openInventory(view);
      } catch (Throwable var7) {
         this.sessions.remove(p.getUniqueId());
         this.plugin.getLogger().warning("Amboss-Men\u00fc konnte nicht ge\u00f6ffnet werden: " + var7);
         p.sendMessage(Component.text("Das Amboss-Men\u00fc ist auf dieser Server-Version nicht verf\u00fcgbar.", NamedTextColor.RED));
         cancel.run();
      }
   }

   private static Component parse(String text) {
      if (text != null && !text.isBlank()) {
         try {
            return MiniMessage.miniMessage().deserialize(text);
         } catch (Throwable var2) {
            return Component.text(text);
         }
      } else {
         return null;
      }
   }

   @EventHandler
   public void onPrepare(PrepareAnvilEvent e) {
      if (this.sessions.containsKey(e.getView().getPlayer().getUniqueId())) {
         AnvilView view = e.getView();
         Component c = parse(view.getRenameText());
         if (c == null) {
            e.setResult(null);
         } else {
            ItemStack tag = new ItemStack(Material.NAME_TAG);
            ItemMeta meta = tag.getItemMeta();
            meta.displayName(c.decoration(TextDecoration.ITALIC, false));
            tag.setItemMeta(meta);
            e.setResult(tag);
            view.setRepairCost(0);
         }
      }
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      AnvilNamer.Session s = this.sessions.get(e.getWhoClicked().getUniqueId());
      if (s != null && e.getView().getTopInventory().getType() == InventoryType.ANVIL) {
         e.setCancelled(true);
         if (e.getRawSlot() == 2 && e.getView() instanceof AnvilView view) {
            Component c = parse(view.getRenameText());
            if (c != null) {
               s.result = c;
               Player p = (Player)e.getWhoClicked();
               Bukkit.getScheduler().runTask(this.plugin.host(), () -> p.closeInventory());
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent e) {
      if (this.sessions.containsKey(e.getWhoClicked().getUniqueId()) && e.getView().getTopInventory().getType() == InventoryType.ANVIL) {
         e.setCancelled(true);
      }
   }

   @EventHandler
   public void onClose(InventoryCloseEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      AnvilNamer.Session s = this.sessions.get(id);
      if (s != null && e.getInventory() instanceof AnvilInventory) {
         this.sessions.remove(id);
         e.getInventory().clear();
         Bukkit.getScheduler().runTask(this.plugin.host(), () -> {
            if (s.result != null) {
               s.done.accept(s.result);
            } else {
               s.cancel.run();
            }
         });
      }
   }

   private static final class Session {
      final Consumer<Component> done;
      final Runnable cancel;
      Component result;

      Session(Consumer<Component> done, Runnable cancel) {
         this.done = done;
         this.cancel = cancel;
      }
   }
}
