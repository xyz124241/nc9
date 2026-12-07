package de.neptun.chat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import de.neptun.core.Module;
import de.neptun.core.NeptunCore;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class NeptunChat extends Module {
   public NeptunChat(NeptunCore host) {
      super(host, "chat");
   }

   @Override
   public String[] commands() {
      return new String[]{"nchat"};
   }

   @Override
   public String legacyFolder() {
      return "NeptunChat";
   }


    /** Players who are about to type a new blocked word in chat. */
    public final Map<UUID, Boolean> prompts = new ConcurrentHashMap<>();

    private Settings settings;
    private ChatGuard guard;
    private Menus menus;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = new Settings(this);
        guard = new ChatGuard(settings);
        menus = new Menus(this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this.host());
        getServer().getPluginManager().registerEvents(menus, this.host());
    }

    public Settings settings() {
        return settings;
    }

    public ChatGuard guard() {
        return guard;
    }

    public Menus menus() {
        return menus;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            settings.load();
            sender.sendMessage(Component.text("NeptunChat reloaded.", NamedTextColor.GRAY));
            return true;
        }
        if (sender instanceof Player p) {
            menus.openMain(p);
        } else {
            sender.sendMessage(Component.text("Only players can open the menu. Use /nchat reload.", NamedTextColor.GRAY));
        }
        return true;
    }
}
