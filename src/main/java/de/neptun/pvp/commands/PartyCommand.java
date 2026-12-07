/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.TabExecutor
 *  org.bukkit.entity.Player
 */
package de.neptun.pvp.commands;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.gui.PartyGui;
import de.neptun.pvp.party.Party;
import de.neptun.pvp.party.PartyManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public class PartyCommand
implements TabExecutor {
    private static final List<String> SUBS = List.of("create", "delete", "invite", "accept", "kick", "leave");
    private final NeptunPvp plugin;

    public PartyCommand(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        String string2;
        if (!(commandSender instanceof Player)) {
            this.plugin.send(commandSender, "general.players-only", new String[0]);
            return true;
        }
        if (!this.plugin.checkWorld(commandSender)) {
            return true;
        }
        Player player = (Player)commandSender;
        PartyManager partyManager = this.plugin.parties();
        UUID uUID = player.getUniqueId();
        Party party = partyManager.get(uUID);
        if (stringArray.length == 0) {
            if (party == null) {
                this.plugin.send((CommandSender)player, "party.no-party-hint", new String[0]);
            } else if (this.plugin.matches().inMatch(uUID)) {
                this.plugin.send((CommandSender)player, "general.in-match", new String[0]);
            } else {
                PartyGui.open(this.plugin, player, party);
            }
            return true;
        }
        switch (string2 = stringArray[0].toLowerCase(Locale.ROOT)) {
            case "create": {
                if (party != null) {
                    this.plugin.send((CommandSender)player, "party.already-in-party", new String[0]);
                    break;
                }
                partyManager.create(player);
                this.plugin.send((CommandSender)player, "party.created", new String[0]);
                break;
            }
            case "delete": {
                if (party == null) {
                    this.plugin.send((CommandSender)player, "party.not-in-party", new String[0]);
                    break;
                }
                if (!party.isLeader(uUID)) {
                    this.plugin.send((CommandSender)player, "party.leader-only", new String[0]);
                    break;
                }
                partyManager.disband(party);
                break;
            }
            case "invite": {
                this.invite(player, party, stringArray);
                break;
            }
            case "accept": {
                partyManager.accept(player);
                break;
            }
            case "kick": {
                this.kick(player, party, stringArray);
                break;
            }
            case "leave": {
                if (party == null) {
                    this.plugin.send((CommandSender)player, "party.not-in-party", new String[0]);
                    break;
                }
                partyManager.leave(uUID, player.getName());
                this.plugin.send((CommandSender)player, "party.you-left", new String[0]);
                break;
            }
            default: {
                this.plugin.send((CommandSender)player, "party.usage", new String[0]);
            }
        }
        return true;
    }

    private void invite(Player player, Party party, String[] stringArray) {
        if (stringArray.length < 2) {
            this.plugin.send((CommandSender)player, "party.usage", new String[0]);
        } else if (party == null) {
            this.plugin.send((CommandSender)player, "party.not-in-party", new String[0]);
        } else if (!party.isLeader(player.getUniqueId())) {
            this.plugin.send((CommandSender)player, "party.leader-only", new String[0]);
        } else {
            Player player2 = Bukkit.getPlayerExact((String)stringArray[1]);
            if (player2 == null) {
                this.plugin.send((CommandSender)player, "general.player-offline", "%player%", stringArray[1]);
            } else if (player2.equals((Object)player) || this.plugin.parties().get(player2.getUniqueId()) != null) {
                this.plugin.send((CommandSender)player, "party.target-in-party", "%player%", player2.getName());
            } else if (party.getMembers().size() >= this.plugin.parties().maxSize()) {
                this.plugin.send((CommandSender)player, "party.full", new String[0]);
            } else {
                this.plugin.parties().invite(party, player, player2);
            }
        }
    }

    private void kick(Player player, Party party, String[] stringArray) {
        if (stringArray.length < 2) {
            this.plugin.send((CommandSender)player, "party.usage", new String[0]);
        } else if (party == null) {
            this.plugin.send((CommandSender)player, "party.not-in-party", new String[0]);
        } else if (!party.isLeader(player.getUniqueId())) {
            this.plugin.send((CommandSender)player, "party.leader-only", new String[0]);
        } else {
            UUID uUID = null;
            String string = stringArray[1];
            for (UUID uUID2 : party.getMembers()) {
                String string2 = Bukkit.getOfflinePlayer((UUID)uUID2).getName();
                if (string2 == null || !string2.equalsIgnoreCase(stringArray[1])) continue;
                uUID = uUID2;
                string = string2;
            }
            if (uUID == null) {
                this.plugin.send((CommandSender)player, "party.not-member", "%player%", stringArray[1]);
            } else if (uUID.equals(player.getUniqueId())) {
                this.plugin.send((CommandSender)player, "party.cant-kick-self", new String[0]);
            } else {
                this.plugin.parties().kick(party, uUID, string);
            }
        }
    }

    public List<String> onTabComplete(CommandSender commandSender, Command command, String string, String[] stringArray) {
        ArrayList<String> arrayList;
        block5: {
            String string2;
            block3: {
                block4: {
                    arrayList = new ArrayList<String>();
                    string2 = stringArray[stringArray.length - 1].toLowerCase(Locale.ROOT);
                    if (stringArray.length == 1) break block3;
                    if (stringArray.length != 2 || !stringArray[0].equalsIgnoreCase("invite")) break block4;
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        if (!player.getName().toLowerCase(Locale.ROOT).startsWith(string2)) continue;
                        arrayList.add(player.getName());
                    }
                    break block5;
                }
                if (stringArray.length != 2 || !stringArray[0].equalsIgnoreCase("kick") || !(commandSender instanceof Player)) break block5;
                Player player = (Player)commandSender;
                Party party = this.plugin.parties().get(player.getUniqueId());
                if (party == null) break block5;
                for (UUID uUID : party.getMembers()) {
                    String string3 = Bukkit.getOfflinePlayer((UUID)uUID).getName();
                    if (string3 == null || !string3.toLowerCase(Locale.ROOT).startsWith(string2)) continue;
                    arrayList.add(string3);
                }
                break block5;
            }
            for (String string4 : SUBS) {
                if (!string4.startsWith(string2)) continue;
                arrayList.add(string4);
            }
        }
        return arrayList;
    }
}

