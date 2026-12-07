/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  org.bukkit.Bukkit
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandExecutor
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.InventoryHolder
 */
package de.neptun.pvp.commands;

import de.neptun.pvp.NeptunPvp;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;

public class TrashCommand
implements CommandExecutor {
    private final NeptunPvp plugin;

    public TrashCommand(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        if (!(commandSender instanceof Player)) {
            this.plugin.send(commandSender, "general.players-only", new String[0]);
            return true;
        }
        Player player = (Player)commandSender;
        if (!this.plugin.checkWorld((CommandSender)player)) {
            return true;
        }
        if (this.plugin.matches().inMatch(player.getUniqueId())) {
            this.plugin.send((CommandSender)player, "general.in-match", new String[0]);
            return true;
        }
        player.openInventory(Bukkit.createInventory((InventoryHolder)null, (int)54, (Component)this.plugin.raw("gui.trash", new String[0])));
        return true;
    }
}

