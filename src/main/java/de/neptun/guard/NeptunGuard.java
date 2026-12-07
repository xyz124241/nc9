package de.neptun.guard;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import de.neptun.core.Module;
import de.neptun.core.NeptunCore;

public class NeptunGuard extends Module {
   public NeptunGuard(NeptunCore host) {
      super(host, "guard");
   }

   @Override
   public String[] commands() {
      return new String[]{"nguard", "nguardregion", "death"};
   }

   @Override
   public String legacyFolder() {
      return "NeptunGuard";
   }


    private Prompts prompts;
    private WorldRules rules;
    private Hardcore hardcore;
    private Owners owners;
    private Regions regions;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        prompts = new Prompts(this);
        rules = new WorldRules(this);
        hardcore = new Hardcore(this);
        owners = new Owners(this);
        regions = new Regions(this);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new GuiListener(), this.host());
        pm.registerEvents(prompts, this.host());
        pm.registerEvents(rules, this.host());
        pm.registerEvents(hardcore, this.host());
        pm.registerEvents(owners, this.host());
        pm.registerEvents(regions, this.host());

        rules.applyAll();
        regions.start();
        hardcore.start();
        owners.start();
    }

    public Prompts prompts() {
        return prompts;
    }

    public WorldRules rules() {
        return rules;
    }

    public Hardcore hardcore() {
        return hardcore;
    }

    public Owners owners() {
        return owners;
    }

    public Regions regions() {
        return regions;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("nguardregion")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage(Gui.gray("Only players can use this."));
                return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("wand")) {
                regions.giveWand(p);
            } else if (args.length > 0 && args[0].equalsIgnoreCase("worlds")) {
                regions.openWorlds(p);
            } else {
                regions.openList(p);
            }
            return true;
        }

        if (command.getName().equalsIgnoreCase("death")) {
            if (args.length >= 2 && args[0].equalsIgnoreCase("reset")) {
                org.bukkit.OfflinePlayer target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    target = Bukkit.getOfflinePlayer(args[1]);
                }
                boolean ok = (target.isOnline() || target.hasPlayedBefore()) && hardcore.reset(target.getUniqueId());
                sender.sendMessage(Gui.gray(ok ? "Death of " + args[1] + " reset. He can enter hardcore again." : args[1] + " has no hardcore death."));
            } else {
                sender.sendMessage(Gui.gray("Usage: /death reset <name>"));
            }
            return true;
        }

        // /nrules
        if (args.length > 0 && args[0].equalsIgnoreCase("owner")) {
            if (!(sender instanceof ConsoleCommandSender)) {
                sender.sendMessage(Gui.gray("Only the console can change owners."));
                return true;
            }
            String sub = args.length > 1 ? args[1].toLowerCase() : "list";
            if (sub.equals("add") && args.length > 2) {
                sender.sendMessage(owners.add(args[2]) ? "Owner added: " + args[2] : args[2] + " is already an owner.");
            } else if (sub.equals("remove") && args.length > 2) {
                sender.sendMessage(owners.remove(args[2]) ? "Owner removed: " + args[2] : args[2] + " is not an owner.");
            } else {
                sender.sendMessage("Owners: " + String.join(", ", owners.list()));
            }
            return true;
        }
        if (args.length > 1 && args[0].equalsIgnoreCase("revive")) {
            Player target = Bukkit.getPlayerExact(args[1]);
            boolean ok = target != null && hardcore.revive(target);
            sender.sendMessage(Gui.gray(ok ? "Revived " + target.getName() + "." : "That player is not waiting for a revival."));
            return true;
        }
        if (sender instanceof Player p) {
            rules.openWorlds(p);
        } else {
            sender.sendMessage(Gui.gray("Players: /nrules opens the menu. Console: /nrules owner <add|remove|list>."));
        }
        return true;
    }
}
