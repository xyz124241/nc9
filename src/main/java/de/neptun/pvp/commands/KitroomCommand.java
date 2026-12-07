/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandExecutor
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 */
package de.neptun.pvp.commands;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.gui.KitroomGui;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class KitroomCommand
implements CommandExecutor {
    private final NeptunPvp plugin;
    private final boolean admin;

    public KitroomCommand(NeptunPvp pvpPlugin, boolean bl) {
        this.plugin = pvpPlugin;
        this.admin = bl;
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        if (!(commandSender instanceof Player)) {
            this.plugin.send(commandSender, "general.players-only", new String[0]);
            return true;
        }
        Player player = (Player)commandSender;
        if (!this.admin && !this.plugin.checkWorld((CommandSender)player)) {
            return true;
        }
        if (this.admin && !player.hasPermission("pvp.admin")) {
            this.plugin.send((CommandSender)player, "general.no-permission", new String[0]);
            return true;
        }
        if (this.plugin.matches().inMatch(player.getUniqueId())) {
            this.plugin.send((CommandSender)player, "general.in-match", new String[0]);
            return true;
        }
        KitroomGui.open(this.plugin, player, this.admin);
        return true;
    }
}

