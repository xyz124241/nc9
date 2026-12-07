package de.neptun.pvp.commands;

import de.neptun.pvp.NeptunPvp;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

/** Wraps a command so that it can be switched off with /pvpadmin toggle. */
public class GatedCommand implements CommandExecutor, TabCompleter {
    private final NeptunPvp plugin;
    private final String feature;
    private final CommandExecutor inner;

    public GatedCommand(NeptunPvp plugin, String feature, CommandExecutor inner) {
        this.plugin = plugin;
        this.feature = feature;
        this.inner = inner;
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!this.plugin.featureOn(this.feature)) {
            this.plugin.send(sender, "general.disabled", "%feature%", this.feature);
            return true;
        }
        return this.inner.onCommand(sender, command, label, args);
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!this.plugin.featureOn(this.feature) || !(this.inner instanceof TabCompleter)) {
            return new ArrayList<String>();
        }
        return ((TabCompleter)this.inner).onTabComplete(sender, command, label, args);
    }
}
