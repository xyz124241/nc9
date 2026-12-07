/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.Material
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.TabExecutor
 *  org.bukkit.entity.Player
 */
package de.neptun.pvp.commands;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.area.Region;
import de.neptun.pvp.duel.DuelMode;
import de.neptun.pvp.gui.DuelGui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public class DuelCommand
implements TabExecutor {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,24}");
    private static final List<String> ADMIN_SUBS = List.of("create", "delete", "edit", "admin", "setlobby");
    private final NeptunPvp plugin;

    public DuelCommand(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        if (stringArray.length == 0) {
            this.plugin.send(commandSender, "duel.usage", new String[0]);
            if (commandSender.hasPermission("pvp.admin")) {
                this.plugin.send(commandSender, "duel.usage-admin", new String[0]);
            }
            return true;
        }
        String string2 = stringArray[0].toLowerCase(Locale.ROOT);
        if (!(commandSender instanceof Player)) {
            this.plugin.send(commandSender, "general.players-only", new String[0]);
            return true;
        }
        if (!this.plugin.checkWorld(commandSender)) {
            return true;
        }
        Player player = (Player)commandSender;
        if (string2.equals("leave") || string2.equals("forfeit")) {
            de.neptun.pvp.duel.Match match = this.plugin.matches().get(player.getUniqueId());
            if (match == null) {
                this.plugin.send((CommandSender)player, "duel.not-in-match", new String[0]);
            } else {
                match.forfeit(player);
            }
            return true;
        }
        if (string2.equals("accept")) {
            if (stringArray.length < 2) {
                this.plugin.send((CommandSender)player, "duel.usage", new String[0]);
                return true;
            }
            Player player2 = Bukkit.getPlayerExact((String)stringArray[1]);
            if (player2 == null) {
                this.plugin.send((CommandSender)player, "general.player-offline", "%player%", stringArray[1]);
                return true;
            }
            this.plugin.duels().accept(player, player2);
            return true;
        }
        this.challenge(player, stringArray[0]);
        return true;
    }

    private void challenge(Player player, String string) {
        Player player2 = Bukkit.getPlayerExact((String)string);
        if (player2 == null) {
            this.plugin.send((CommandSender)player, "general.player-offline", "%player%", string);
        } else if (player2.equals((Object)player)) {
            this.plugin.send((CommandSender)player, "duel.self", new String[0]);
        } else if (this.plugin.matches().inMatch(player.getUniqueId()) || this.plugin.matches().inMatch(player2.getUniqueId())) {
            this.plugin.send((CommandSender)player, "duel.already-in-match", new String[0]);
        } else if (this.plugin.duels().all().isEmpty()) {
            this.plugin.send((CommandSender)player, "duel.no-modes", new String[0]);
        } else {
            DuelGui.openSelect(this.plugin, player, player2);
        }
    }

    public void handleAdmin(CommandSender commandSender, String string, String[] stringArray) {
        switch (string) {
            case "create": {
                if (stringArray.length < 3) {
                    this.plugin.send(commandSender, "duel.usage-admin", new String[0]);
                    return;
                }
                if (!NAME.matcher(stringArray[1]).matches()) {
                    this.plugin.send(commandSender, "duel.invalid-name", new String[0]);
                    return;
                }
                Material material = DuelCommand.parseItem(stringArray[2]);
                if (material == null) {
                    this.plugin.send(commandSender, "duel.invalid-item", "%item%", stringArray[2]);
                    return;
                }
                if (this.plugin.duels().create(stringArray[1], material)) {
                    this.plugin.send(commandSender, "duel.created", "%name%", stringArray[1]);
                    break;
                }
                this.plugin.send(commandSender, "duel.exists", new String[0]);
                break;
            }
            case "delete": {
                if (stringArray.length < 2) {
                    this.plugin.send(commandSender, "duel.usage-admin", new String[0]);
                    return;
                }
                DuelMode duelMode = this.plugin.duels().get(stringArray[1]);
                if (duelMode == null) {
                    this.plugin.send(commandSender, "duel.not-found", "%name%", stringArray[1]);
                    return;
                }
                this.plugin.duels().delete(stringArray[1]);
                this.plugin.send(commandSender, "duel.deleted", "%name%", duelMode.getName());
                break;
            }
            case "edit": {
                this.edit(commandSender, stringArray);
                break;
            }
            case "admin": {
                if (commandSender instanceof Player) {
                    Player player = (Player)commandSender;
                    DuelGui.openAdminSelect(this.plugin, player);
                    break;
                }
                this.plugin.send(commandSender, "general.players-only", new String[0]);
                break;
            }
            case "setlobby": {
                if (commandSender instanceof Player) {
                    Player player = (Player)commandSender;
                    this.plugin.duels().setLobby(player.getLocation());
                    this.plugin.send((CommandSender)player, "duel.lobby-set", new String[0]);
                    break;
                }
                this.plugin.send(commandSender, "general.players-only", new String[0]);
                break;
            }
            default: {
                this.plugin.send(commandSender, "duel.usage-admin", new String[0]);
            }
        }
    }

    private void edit(CommandSender commandSender, String[] stringArray) {
        if (stringArray.length < 2) {
            this.plugin.send(commandSender, "duel.usage-admin", new String[0]);
        } else {
            DuelMode duelMode = this.plugin.duels().get(stringArray[1]);
            if (duelMode == null) {
                this.plugin.send(commandSender, "duel.not-found", "%name%", stringArray[1]);
            } else if (stringArray.length == 2) {
                if (commandSender instanceof Player) {
                    Player player = (Player)commandSender;
                    DuelGui.openEdit(this.plugin, player, duelMode);
                } else {
                    this.plugin.send(commandSender, "general.players-only", new String[0]);
                }
            } else {
                String string = stringArray[2].toLowerCase(Locale.ROOT);
                if (string.equals("icon") && stringArray.length >= 4) {
                    Material material = DuelCommand.parseItem(stringArray[3]);
                    if (material == null) {
                        this.plugin.send(commandSender, "duel.invalid-item", "%item%", stringArray[3]);
                        return;
                    }
                    duelMode.setIcon(material);
                    this.plugin.duels().save();
                    this.plugin.send(commandSender, "duel.icon-set", "%name%", duelMode.getName());
                } else if (string.equals("rename") && stringArray.length >= 4) {
                    String string2 = stringArray[3];
                    if (!NAME.matcher(string2).matches()) {
                        this.plugin.send(commandSender, "duel.invalid-name", new String[0]);
                        return;
                    }
                    DuelMode duelMode2 = this.plugin.duels().get(string2);
                    if (duelMode2 != null && duelMode2 != duelMode) {
                        this.plugin.send(commandSender, "duel.exists", new String[0]);
                        return;
                    }
                    this.plugin.duels().rename(duelMode, string2);
                    this.plugin.send(commandSender, "duel.renamed", "%name%", string2);
                } else if (string.equals("arena")) {
                    this.arena(commandSender, duelMode, stringArray);
                } else if (string.equals("slot")) {
                    this.slotCmd(commandSender, duelMode, stringArray);
                } else if (string.equals("spawn")) {
                    this.spawnCmd(commandSender, duelMode, stringArray);
                } else {
                    this.plugin.send(commandSender, "duel.usage-admin", new String[0]);
                }
            }
        }
    }

    /** Slot number typed by an admin (1 = first). Returns the index or -1 if it does not exist. */
    private int slotIndex(CommandSender sender, DuelMode mode, String[] a, int pos) {
        int idx = 0;
        if (a.length > pos) {
            try {
                idx = Integer.parseInt(a[pos]) - 1;
            }
            catch (NumberFormatException e) {
                idx = -1;
            }
        }
        if (mode.slot(idx) == null) {
            this.plugin.send(sender, "duel.slot-invalid", "%name%", mode.getName(), "%max%", String.valueOf(mode.slots().size()));
            return -1;
        }
        return idx;
    }

    /** /pvpadmin gm edit <mode> slot add | remove <n> | list */
    private void slotCmd(CommandSender sender, DuelMode mode, String[] a) {
        String sub = a.length >= 4 ? a[3].toLowerCase(Locale.ROOT) : "list";
        switch (sub) {
            case "add": {
                int idx = this.plugin.duels().addSlot(mode);
                this.plugin.send(sender, "duel.slot-added", "%name%", mode.getName(), "%slot%", String.valueOf(idx + 1));
                break;
            }
            case "remove": {
                int idx = this.slotIndex(sender, mode, a, 4);
                if (idx < 0) {
                    break;
                }
                if (idx == 0) {
                    this.plugin.send(sender, "duel.slot-first");
                } else if (this.plugin.duels().removeSlot(mode, idx)) {
                    this.plugin.send(sender, "duel.slot-removed", "%name%", mode.getName(), "%slot%", String.valueOf(idx + 1));
                } else {
                    this.plugin.send(sender, "duel.arena-busy");
                }
                break;
            }
            default: {
                for (int i = 0; i < mode.slots().size(); ++i) {
                    DuelMode.Slot slot = mode.slot(i);
                    this.plugin.send(sender, "duel.slot-line", "%slot%", String.valueOf(i + 1),
                        "%s1%", slot.getSpawn1() != null ? "set" : "missing", "%s2%", slot.getSpawn2() != null ? "set" : "missing",
                        "%arena%", slot.getArena() == null ? "none" : (slot.isReset() ? "reset on" : "reset off"),
                        "%busy%", slot.isBusy() ? "in use" : "free");
                }
            }
        }
    }

    /** /pvpadmin gm edit <mode> spawn <1|2> [slot] : spawn at your position */
    private void spawnCmd(CommandSender sender, DuelMode mode, String[] a) {
        if (!(sender instanceof Player)) {
            this.plugin.send(sender, "general.players-only");
            return;
        }
        Player player = (Player)sender;
        if (a.length < 4 || !(a[3].equals("1") || a[3].equals("2"))) {
            this.plugin.send(sender, "duel.spawn-usage");
            return;
        }
        int idx = this.slotIndex(sender, mode, a, 4);
        if (idx < 0) {
            return;
        }
        int n = Integer.parseInt(a[3]);
        this.plugin.duels().setSpawn(mode, idx, n, player.getLocation());
        this.plugin.send(sender, "duel.spawn-set", "%n%", n + " (slot " + (idx + 1) + ")", "%name%", mode.getName());
    }

    private void arena(CommandSender commandSender, DuelMode duelMode, String[] stringArray) {
        String string = stringArray.length >= 4 ? stringArray[3].toLowerCase(Locale.ROOT) : "";
        switch (string) {
            case "set": {
                if (!(commandSender instanceof Player)) {
                    this.plugin.send(commandSender, "general.players-only");
                    return;
                }
                Player player = (Player)commandSender;
                int idx = this.slotIndex(commandSender, duelMode, stringArray, 4);
                if (idx < 0) {
                    return;
                }
                Region region = this.plugin.areas().selection(player);
                if (region == null) {
                    return;
                }
                try {
                    this.plugin.duels().setArena(duelMode, idx, region);
                    this.plugin.send(player, "duel.arena-set", "%name%", duelMode.getName() + " (slot " + (idx + 1) + ")", "%blocks%", String.valueOf(region.volume()));
                }
                catch (IllegalStateException illegalStateException) {
                    this.plugin.send(player, "area.world-missing", "%world%", region.world());
                }
                break;
            }
            case "reset": {
                boolean on = stringArray.length >= 5 && stringArray[4].equalsIgnoreCase("on");
                boolean off = stringArray.length >= 5 && stringArray[4].equalsIgnoreCase("off");
                if (!on && !off) {
                    this.plugin.send(commandSender, "duel.arena-usage");
                    break;
                }
                int idx = this.slotIndex(commandSender, duelMode, stringArray, 5);
                if (idx < 0) {
                    break;
                }
                if (duelMode.slot(idx).getArena() == null) {
                    this.plugin.send(commandSender, "duel.arena-none", "%name%", duelMode.getName());
                    break;
                }
                this.plugin.duels().setArenaReset(duelMode, idx, on);
                this.plugin.send(commandSender, on ? "duel.arena-reset-on" : "duel.arena-reset-off", "%name%", duelMode.getName());
                break;
            }
            case "snapshot": {
                int idx = this.slotIndex(commandSender, duelMode, stringArray, 4);
                if (idx < 0) {
                    break;
                }
                DuelMode.Slot slot = duelMode.slot(idx);
                if (slot.getArena() == null) {
                    this.plugin.send(commandSender, "duel.arena-none", "%name%", duelMode.getName());
                    break;
                }
                if (slot.isBusy()) {
                    this.plugin.send(commandSender, "duel.arena-busy");
                    break;
                }
                try {
                    this.plugin.duels().retakeArena(duelMode, idx);
                    this.plugin.send(commandSender, "duel.arena-snapshot", "%name%", duelMode.getName());
                }
                catch (IllegalStateException illegalStateException) {
                    this.plugin.send(commandSender, "area.world-missing", "%world%", slot.getArena().world());
                }
                break;
            }
            case "clear": {
                int idx = this.slotIndex(commandSender, duelMode, stringArray, 4);
                if (idx < 0) {
                    break;
                }
                if (duelMode.slot(idx).getArena() == null) {
                    this.plugin.send(commandSender, "duel.arena-none", "%name%", duelMode.getName());
                    break;
                }
                this.plugin.duels().clearArena(duelMode, idx);
                this.plugin.send(commandSender, "duel.arena-cleared", "%name%", duelMode.getName());
                break;
            }
            default: {
                this.plugin.send(commandSender, "duel.arena-usage");
            }
        }
    }

    public static Material parseItem(String string) {
        Material material = Material.matchMaterial((String)string);
        return material != null && !material.isAir() && material.isItem() ? material : null;
    }

    public List<String> onTabComplete(CommandSender commandSender, Command command, String string, String[] stringArray) {
        ArrayList<String> arrayList = new ArrayList<String>();
        boolean bl = false;
        String string2 = stringArray[stringArray.length - 1].toLowerCase(Locale.ROOT);
        if (stringArray.length == 1) {
            if ("accept".startsWith(string2)) {
                arrayList.add("accept");
            }
            if ("leave".startsWith(string2)) {
                arrayList.add("leave");
            }
            if (bl) {
                for (String string3 : ADMIN_SUBS) {
                    if (!string3.startsWith(string2)) continue;
                    arrayList.add(string3);
                }
            }
            for (String string3 : Bukkit.getOnlinePlayers()) {
                if (!string3.getName().toLowerCase(Locale.ROOT).startsWith(string2)) continue;
                arrayList.add(string3.getName());
            }
            return arrayList;
        }
        String string4 = stringArray[0].toLowerCase(Locale.ROOT);
        if (stringArray.length == 2) {
            if (string4.equals("accept")) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (!player.getName().toLowerCase(Locale.ROOT).startsWith(string2)) continue;
                    arrayList.add(player.getName());
                }
            } else if (bl && (string4.equals("delete") || string4.equals("edit"))) {
                for (DuelMode duelMode : this.plugin.duels().all()) {
                    if (!duelMode.key().startsWith(string2)) continue;
                    arrayList.add(duelMode.getName());
                }
            }
        } else if (bl && string4.equals("create") && stringArray.length == 3) {
            DuelCommand.addItems(arrayList, string2);
        } else if (bl && string4.equals("edit")) {
            if (stringArray.length == 3) {
                for (String string5 : List.of("icon", "rename")) {
                    if (!string5.startsWith(string2)) continue;
                    arrayList.add(string5);
                }
            } else if (stringArray.length == 4 && stringArray[2].equalsIgnoreCase("icon")) {
                DuelCommand.addItems(arrayList, string2);
            }
        }
        return arrayList;
    }

    public static void addItems(List<String> list, String string) {
        for (Material material : Material.values()) {
            if (list.size() >= 50) break;
            if (!material.isItem() || material.isAir() || !material.name().toLowerCase(Locale.ROOT).startsWith(string)) continue;
            list.add(material.name().toLowerCase(Locale.ROOT));
        }
    }
}

