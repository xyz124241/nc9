package de.neptun.minisk;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public class MiniSk extends Module implements Listener {
   private Engine engine;

   public MiniSk(NeptunCore host) {
      super(host, "minisk");
   }

   @Override
   public String[] commands() {
      return new String[]{"minisk", "discord", "store"};
   }

   @Override
   public String legacyFolder() {
      return "MiniSk";
   }

   @Override
   public void onReload() {
      this.reloadConfig();
      if (this.engine != null) {
         this.engine.load();
      }
   }

   @Override
   public void onEnable() {
      this.saveResource("scripts/example.sk", false);
      this.saveDefaultConfig();
      this.engine = new Engine(this);
      this.getServer().getPluginManager().registerEvents(this, this.host());
      this.getLogger().info("Loaded " + this.engine.load() + " script entries.");
   }

   @Override
   public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
      String command = cmd.getName().toLowerCase();
      if (!command.equals("discord") && !command.equals("dc")) {
         if (command.equals("store")) {
            String message = this.getConfig().getString("store-message", "&eUnser Store:");
            if (message != null && !message.isBlank()) {
               sender.sendMessage(Util.chat(message));
            }

            for (Map<?, ?> entry : this.getConfig().getMapList("store-links")) {
               Object labelValue = entry.get("text");
               Object urlValue = entry.get("url");
               if (urlValue != null && !urlValue.toString().isBlank()) {
                  String url = urlValue.toString().trim();
                  String linkText = labelValue != null && !labelValue.toString().isBlank() ? labelValue.toString() : url;
                  sender.sendMessage(Util.link(linkText, url));
               }
            }

            return true;
         } else {
            if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
               sender.sendMessage(Util.color("&aMiniSk: loaded " + this.engine.load() + " entries."));
            } else {
               sender.sendMessage(Util.color("&e/minisk reload"));
            }

            return true;
         }
      } else {
         String url = this.getConfig().getString("discord-url", "https://discord.gg/EaCjRVkEQu");
         if (url != null && !url.isBlank()) {
            sender.sendMessage(Util.link(url, url));
         } else {
            sender.sendMessage(Util.color("&cDer Discord-Link ist noch nicht konfiguriert."));
         }

         return true;
      }
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      if (e.getView().getTopInventory().getHolder() instanceof Menu.Holder h) {
         e.setCancelled(true);
         if (e.getClickedInventory() == e.getView().getTopInventory()) {
            Menu.Item it = h.menu.items.get(e.getSlot());
            if (it != null && !it.actions.isEmpty()) {
               Player p = (Player)e.getWhoClicked();
               Bukkit.getScheduler().runTask(this.host(), () -> this.engine.run(it.actions, p, new String[0]));
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent e) {
      if (e.getView().getTopInventory().getHolder() instanceof Menu.Holder) {
         e.setCancelled(true);
      }
   }
}
