/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.TabExecutor
 *  org.bukkit.entity.Player
 */
package de.neptun.pvp.commands;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.kit.KitManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public class KitsCommand
implements TabExecutor {
    private final NeptunPvp plugin;

    public KitsCommand(NeptunPvp pvpPlugin) {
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
        if (stringArray.length == 0) {
            this.plugin.send((CommandSender)player, "kits.usage-v2", new String[0]);
            return true;
        }
        UUID uUID = player.getUniqueId();
        KitManager kitManager = this.plugin.kits();
        String string2 = stringArray[0].toLowerCase(Locale.ROOT);
        if (string2.equals("list")) {
            if (kitManager.names(uUID).isEmpty()) {
                this.plugin.send((CommandSender)player, "kits.list-empty", new String[0]);
            } else {
                this.plugin.send((CommandSender)player, "kits.list", "%kits%", String.join((CharSequence)", ", kitManager.names(uUID)));
            }
            return true;
        }
        if (string2.equals("equip")) {
            if (this.plugin.matches().inMatch(uUID)) {
                this.plugin.send((CommandSender)player, "general.in-match", new String[0]);
                return true;
            }
            if (stringArray.length >= 2 && !KitManager.validName(stringArray[1])) {
                this.plugin.send((CommandSender)player, "kits.invalid-name", new String[0]);
                return true;
            }
            if (stringArray.length >= 2 && !kitManager.select(uUID, stringArray[1])) {
                this.plugin.send((CommandSender)player, "kits.not-found", "%name%", stringArray[1]);
                return true;
            }
            if (!kitManager.hasSelected(uUID)) {
                this.plugin.send((CommandSender)player, "kits.none-selected", new String[0]);
                return true;
            }
            kitManager.giveSelected(player);
            this.plugin.send((CommandSender)player, "kits.equipped", "%name%", kitManager.selectedName(uUID));
            return true;
        }
        if ((string2.equals("save") || string2.equals("delete") || string2.equals("select")) && stringArray.length >= 2) {
            String string3 = stringArray[1];
            if (!KitManager.validName(string3)) {
                this.plugin.send((CommandSender)player, "kits.invalid-name", new String[0]);
                return true;
            }
            switch (string2) {
                case "save": {
                    if (this.plugin.matches().inMatch(uUID)) {
                        this.plugin.send((CommandSender)player, "general.in-match", new String[0]);
                        break;
                    }
                    if (kitManager.save(player, string3)) {
                        this.plugin.send((CommandSender)player, "kits.saved", "%name%", string3);
                        break;
                    }
                    this.plugin.send((CommandSender)player, "kits.limit", new String[0]);
                    break;
                }
                case "delete": {
                    if (kitManager.delete(uUID, string3)) {
                        this.plugin.send((CommandSender)player, "kits.deleted", "%name%", string3);
                        break;
                    }
                    this.plugin.send((CommandSender)player, "kits.not-found", "%name%", string3);
                    break;
                }
                case "select": {
                    if (!kitManager.select(uUID, string3)) {
                        this.plugin.send((CommandSender)player, "kits.not-found", "%name%", string3);
                        break;
                    }
                    if (this.plugin.matches().inMatch(uUID)) {
                        this.plugin.send((CommandSender)player, "kits.selected-match", "%name%", string3);
                        break;
                    }
                    if (this.plugin.getConfig().getBoolean("kits.equip-on-select", true)) {
                        kitManager.giveSelected(player);
                        this.plugin.send((CommandSender)player, "kits.equipped", "%name%", string3);
                        break;
                    }
                    this.plugin.send((CommandSender)player, "kits.selected-v2", "%name%", string3);
                    break;
                }
                default: {
                    this.plugin.send((CommandSender)player, "kits.usage-v2", new String[0]);
                }
            }
            return true;
        }
        this.plugin.send((CommandSender)player, "kits.usage-v2", new String[0]);
        return true;
    }

    public List<String> onTabComplete(CommandSender commandSender, Command command, String string, String[] stringArray) {
        ArrayList<String> arrayList;
        block4: {
            block3: {
                arrayList = new ArrayList<String>();
                if (stringArray.length != 1) break block3;
                for (String string2 : List.of("save", "delete", "select", "equip", "list")) {
                    if (!string2.startsWith(stringArray[0].toLowerCase(Locale.ROOT))) continue;
                    arrayList.add(string2);
                }
                break block4;
            }
            if (stringArray.length != 2 || !(commandSender instanceof Player)) break block4;
            Player player = (Player)commandSender;
            String string3 = stringArray[0].toLowerCase(Locale.ROOT);
            if (string3.equals("delete") || string3.equals("select") || string3.equals("equip")) {
                for (String string4 : this.plugin.kits().names(player.getUniqueId())) {
                    if (!string4.startsWith(stringArray[1].toLowerCase(Locale.ROOT))) continue;
                    arrayList.add(string4);
                }
            }
        }
        return arrayList;
    }
}

