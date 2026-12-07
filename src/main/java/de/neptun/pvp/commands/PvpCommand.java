/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.World
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.TabExecutor
 *  org.bukkit.entity.Player
 */
package de.neptun.pvp.commands;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.commands.AreaCommand;
import de.neptun.pvp.commands.DuelCommand;
import de.neptun.pvp.duel.DuelMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public class PvpCommand
implements TabExecutor {
    private static final List<String> GM = List.of("create", "delete", "edit", "admin", "setlobby");
    private static final List<String> WORLD = List.of("add", "remove", "list", "clear");
    private final NeptunPvp plugin;
    private final DuelCommand duel;
    private final AreaCommand area;

    public PvpCommand(NeptunPvp pvpPlugin, DuelCommand duelCommand) {
        this.plugin = pvpPlugin;
        this.duel = duelCommand;
        this.area = new AreaCommand(pvpPlugin);
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        if (!commandSender.hasPermission("pvp.admin")) {
            this.plugin.send(commandSender, "general.no-permission", new String[0]);
            return true;
        }
        if (stringArray.length == 0) {
            this.plugin.send(commandSender, "pvp.usage-v2", new String[0]);
            return true;
        }
        String string2 = stringArray[0].toLowerCase(Locale.ROOT);
        if (string2.equals("gamemode") || string2.equals("gm")) {
            if (stringArray.length >= 2 && GM.contains(stringArray[1].toLowerCase(Locale.ROOT))) {
                this.duel.handleAdmin(commandSender, stringArray[1].toLowerCase(Locale.ROOT), Arrays.copyOfRange(stringArray, 1, stringArray.length));
            } else {
                this.plugin.send(commandSender, "duel.usage-admin", new String[0]);
            }
        } else if (string2.equals("world")) {
            this.world(commandSender, stringArray);
        } else if (WORLD.contains(string2)) {
            String[] stringArray2 = new String[stringArray.length + 1];
            stringArray2[0] = "world";
            System.arraycopy(stringArray, 0, stringArray2, 1, stringArray.length);
            this.world(commandSender, stringArray2);
        } else if (string2.equals("on") || string2.equals("off")) {
            this.plugin.setEnabled(string2.equals("on"));
            this.plugin.send(commandSender, string2.equals("on") ? "pvp.enabled" : "pvp.disabled");
        } else if (string2.equals("toggle")) {
            this.toggle(commandSender, stringArray);
        } else if (string2.equals("status")) {
            this.plugin.send(commandSender, "pvp.status-master", "%state%", this.plugin.enabled() ? "ON" : "OFF");
            for (String feature : NeptunPvp.FEATURES) {
                this.plugin.send(commandSender, "pvp.status-line", "%feature%", feature, "%state%", this.plugin.featureOn(feature) ? "ON" : "OFF");
            }
            this.plugin.send(commandSender, "pvp.status-running", "%n%", String.valueOf(this.plugin.matches().running()));
        } else if (string2.equals("stats")) {
            if (stringArray.length >= 3 && stringArray[1].equalsIgnoreCase("reset")) {
                org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayer(stringArray[2]);
                this.plugin.stats().reset(target.getUniqueId());
                this.plugin.send(commandSender, "stats.reset", "%player%", stringArray[2]);
            } else {
                this.plugin.send(commandSender, "stats.reset-usage");
            }
        } else if (string2.equals("area")) {
            this.area.handle(commandSender, stringArray);
        } else if (string2.equals("setspawn")) {
            if (commandSender instanceof Player) {
                Player player = (Player)commandSender;
                this.plugin.setSpawn(player.getLocation());
                this.plugin.send((CommandSender)player, "pvp.spawn-set", "%world%", player.getWorld().getName());
            } else {
                this.plugin.send(commandSender, "general.players-only", new String[0]);
            }
        } else if (string2.equals("clearspawn")) {
            if (commandSender instanceof Player) {
                Player player;
                this.plugin.send((CommandSender)player, this.plugin.clearSpawn((player = (Player)commandSender).getWorld()) ? "pvp.spawn-cleared" : "pvp.spawn-none", "%world%", player.getWorld().getName());
            } else {
                this.plugin.send(commandSender, "general.players-only", new String[0]);
            }
        } else {
            this.plugin.send(commandSender, "pvp.usage-v2", new String[0]);
        }
        return true;
    }

    /** /pvpadmin toggle            -> master switch on/off
     *  /pvpadmin toggle <feature> [on|off] -> duel, party, kits, kitroom, trash, stats */
    private void toggle(CommandSender sender, String[] a) {
        if (a.length < 2) {
            this.plugin.setEnabled(!this.plugin.enabled());
            this.plugin.send(sender, this.plugin.enabled() ? "pvp.enabled" : "pvp.disabled");
            return;
        }
        String feature = a[1].toLowerCase(Locale.ROOT);
        if (!NeptunPvp.FEATURES.contains(feature)) {
            this.plugin.send(sender, "pvp.toggle-usage", "%features%", String.join(", ", NeptunPvp.FEATURES));
            return;
        }
        boolean on = a.length >= 3 ? a[2].equalsIgnoreCase("on") : !this.plugin.featureOn(feature);
        this.plugin.setFeature(feature, on);
        this.plugin.send(sender, "pvp.status-line", "%feature%", feature, "%state%", on ? "ON" : "OFF");
    }

    private void world(CommandSender commandSender, String[] stringArray) {
        String string;
        String string2 = string = stringArray.length >= 2 ? stringArray[1].toLowerCase(Locale.ROOT) : "";
        if (!WORLD.contains(string)) {
            this.plugin.send(commandSender, "pvp.world-usage", new String[0]);
        } else {
            List<String> list = this.plugin.enabledWorlds();
            boolean bl = this.plugin.getConfig().getBoolean("world.allow-all-when-empty", false);
            if (string.equals("list")) {
                if (list.isEmpty()) {
                    this.plugin.send(commandSender, bl ? "pvp.world-all" : "pvp.world-none", new String[0]);
                } else {
                    this.plugin.send(commandSender, "pvp.world-list", "%worlds%", String.join((CharSequence)", ", list));
                }
            } else if (string.equals("clear")) {
                this.plugin.setEnabledWorlds(new ArrayList<String>());
                this.plugin.send(commandSender, bl ? "pvp.world-cleared-all" : "pvp.world-cleared-none", new String[0]);
            } else {
                String string3;
                Object object;
                String string4;
                String string5 = string4 = stringArray.length >= 3 ? String.join((CharSequence)" ", Arrays.copyOfRange(stringArray, 2, stringArray.length)) : null;
                if (string4 == null) {
                    if (!(commandSender instanceof Player)) {
                        this.plugin.send(commandSender, "pvp.world-usage", new String[0]);
                        return;
                    }
                    object = (Player)commandSender;
                    string3 = object.getWorld().getName();
                } else {
                    object = Bukkit.getWorld(string4);
                    String string6 = string3 = object == null ? null : object.getName();
                    if (string3 == null && string.equals("remove")) {
                        for (String string7 : list) {
                            if (!string7.equalsIgnoreCase(string4)) continue;
                            string3 = string7;
                        }
                    }
                    if (string3 == null) {
                        this.plugin.send(commandSender, "pvp.world-not-found", "%world%", string4);
                        return;
                    }
                }
                object = null;
                for (String string7 : list) {
                    if (!string7.equalsIgnoreCase(string3)) continue;
                    object = string7;
                }
                if (string.equals("add")) {
                    if (object != null) {
                        this.plugin.send(commandSender, "pvp.world-already", "%world%", string3);
                    } else {
                        list.add(string3);
                        this.plugin.setEnabledWorlds(list);
                        this.plugin.send(commandSender, "pvp.world-added", "%world%", string3);
                    }
                } else if (object == null) {
                    this.plugin.send(commandSender, "pvp.world-not-in-list", "%world%", string3);
                } else {
                    list.remove(object);
                    this.plugin.setEnabledWorlds(list);
                    this.plugin.send(commandSender, "pvp.world-removed", "%world%", string3);
                }
            }
        }
    }

    public List<String> onTabComplete(CommandSender commandSender, Command command, String string, String[] stringArray) {
        ArrayList<String> arrayList = new ArrayList<String>();
        if (!commandSender.hasPermission("pvp.admin")) {
            return arrayList;
        }
        String string3 = stringArray[stringArray.length - 1].toLowerCase(Locale.ROOT);
        String string4 = stringArray[0].toLowerCase(Locale.ROOT);
        if (stringArray.length == 1) {
            arrayList.addAll(List.of("gamemode", "world", "add", "remove", "list", "clear", "area", "setspawn", "clearspawn", "on", "off", "toggle", "status", "stats"));
        } else {
            if (string4.equals("area")) {
                return this.area.complete(stringArray);
            }
            if (string4.equals("toggle") && stringArray.length == 2) {
                arrayList.addAll(NeptunPvp.FEATURES);
            } else if (string4.equals("toggle") && stringArray.length == 3) {
                arrayList.addAll(List.of("on", "off"));
            } else if (string4.equals("stats") && stringArray.length == 2) {
                arrayList.add("reset");
            }
            if (string4.equals("world") || WORLD.contains(string4)) {
                int n;
                int n2 = n = string4.equals("world") ? 1 : 0;
                if (string4.equals("world") && stringArray.length == 2) {
                    arrayList.addAll(WORLD);
                } else if (stringArray.length == 2 + n) {
                    String string5;
                    String string6 = string5 = string4.equals("world") ? stringArray[1].toLowerCase(Locale.ROOT) : string4;
                    if (string5.equals("remove")) {
                        arrayList.addAll(this.plugin.enabledWorlds());
                    } else if (string5.equals("add")) {
                        for (World world : Bukkit.getWorlds()) {
                            arrayList.add(world.getName());
                        }
                    }
                }
            } else if (string4.equals("gamemode") || string4.equals("gm")) {
                if (stringArray.length == 2) {
                    arrayList.addAll(GM);
                } else {
                    String string7 = stringArray[1].toLowerCase(Locale.ROOT);
                    if (stringArray.length == 3 && (string7.equals("delete") || string7.equals("edit"))) {
                        for (DuelMode duelMode : this.plugin.duels().all()) {
                            arrayList.add(duelMode.getName());
                        }
                    } else if (string7.equals("create") && stringArray.length == 4) {
                        DuelCommand.addItems(arrayList, string3);
                    } else if (string7.equals("edit") && stringArray.length == 4) {
                        arrayList.addAll(List.of("icon", "rename", "arena", "slot", "spawn"));
                    } else if (string7.equals("edit") && stringArray.length == 5 && stringArray[3].equalsIgnoreCase("icon")) {
                        DuelCommand.addItems(arrayList, string3);
                    } else if (string7.equals("edit") && stringArray.length == 5 && stringArray[3].equalsIgnoreCase("arena")) {
                        arrayList.addAll(List.of("set", "reset", "snapshot", "clear"));
                    } else if (string7.equals("edit") && stringArray.length == 5 && stringArray[3].equalsIgnoreCase("slot")) {
                        arrayList.addAll(List.of("add", "remove", "list"));
                    } else if (string7.equals("edit") && stringArray.length == 5 && stringArray[3].equalsIgnoreCase("spawn")) {
                        arrayList.addAll(List.of("1", "2"));
                    } else if (string7.equals("edit") && stringArray.length == 6 && stringArray[3].equalsIgnoreCase("arena") && stringArray[4].equalsIgnoreCase("reset")) {
                        arrayList.addAll(List.of("on", "off"));
                    }
                }
            }
        }
        arrayList.removeIf(string2 -> !string2.toLowerCase(Locale.ROOT).startsWith(string3));
        return arrayList;
    }
}

