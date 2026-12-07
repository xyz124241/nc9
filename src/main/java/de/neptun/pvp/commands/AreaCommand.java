/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Location
 *  org.bukkit.Material
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.ItemStack
 */
package de.neptun.pvp.commands;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.area.AreaManager;
import de.neptun.pvp.area.Region;
import de.neptun.pvp.area.ResetArea;
import de.neptun.pvp.util.Items;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class AreaCommand {
    private static final List<String> SUBS = List.of("wand", "pos1", "pos2", "create", "delete", "list", "reset", "time", "snapshot", "tab");
    private final NeptunPvp plugin;

    public AreaCommand(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    public void handle(CommandSender commandSender, String[] stringArray) {
        String string = stringArray.length >= 2 ? stringArray[1].toLowerCase(Locale.ROOT) : "";
        AreaManager areaManager = this.plugin.areas();
        switch (string) {
            case "wand": {
                if (commandSender instanceof Player) {
                    Player player = (Player)commandSender;
                    ItemStack itemStack = Items.tag(Items.button(Material.GOLDEN_AXE, "&f&lArea selection", "&fLeft click: point 1", "&fRight click: point 2"), this.plugin.wandKey(), "1");
                    if (!player.getInventory().addItem(new ItemStack[]{itemStack}).isEmpty()) {
                        this.plugin.send((CommandSender)player, "kitroom.inventory-full", new String[0]);
                        break;
                    }
                    this.plugin.send((CommandSender)player, "area.wand-given", new String[0]);
                    break;
                }
                this.plugin.send(commandSender, "general.players-only", new String[0]);
                break;
            }
            case "pos1": 
            case "pos2": {
                if (commandSender instanceof Player) {
                    Player player = (Player)commandSender;
                    int n = string.equals("pos1") ? 1 : 2;
                    Location location = player.getLocation();
                    areaManager.setPoint(player, n, location);
                    this.plugin.send((CommandSender)player, "area.pos-set", "%n%", String.valueOf(n), "%pos%", location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());
                    break;
                }
                this.plugin.send(commandSender, "general.players-only", new String[0]);
                break;
            }
            case "create": {
                this.create(commandSender, stringArray);
                break;
            }
            case "delete": {
                if (stringArray.length < 3) {
                    this.plugin.send(commandSender, "area.usage", new String[0]);
                    break;
                }
                ResetArea resetArea = areaManager.get(stringArray[2]);
                if (resetArea == null) {
                    this.plugin.send(commandSender, "area.not-found", "%name%", stringArray[2]);
                    break;
                }
                areaManager.delete(stringArray[2]);
                this.plugin.send(commandSender, "area.deleted", "%name%", resetArea.name());
                break;
            }
            case "list": {
                List<ResetArea> list = areaManager.all();
                if (list.isEmpty()) {
                    this.plugin.send(commandSender, "area.list-empty", new String[0]);
                    break;
                }
                for (ResetArea resetArea : list) {
                    this.plugin.send(commandSender, "area.list-line", "%name%", resetArea.name(), "%world%", resetArea.region().world(), "%blocks%", String.valueOf(resetArea.region().volume()), "%minutes%", String.valueOf(resetArea.intervalMinutes()), "%time%", areaManager.timeLeft(resetArea));
                }
                break;
            }
            case "reset": {
                // /pvpadmin area reset <name> | all | (nothing: the area you stand in or that your wand selection touches)
                List<ResetArea> targets = new ArrayList<ResetArea>();
                if (stringArray.length >= 3 && stringArray[2].equalsIgnoreCase("all")) {
                    targets.addAll(areaManager.all());
                } else if (stringArray.length >= 3) {
                    ResetArea resetArea = areaManager.get(stringArray[2]);
                    if (resetArea == null) {
                        this.plugin.send(commandSender, "area.not-found", "%name%", stringArray[2]);
                        break;
                    }
                    targets.add(resetArea);
                } else if (commandSender instanceof Player) {
                    targets.addAll(this.atPlayer((Player)commandSender));
                } else {
                    this.plugin.send(commandSender, "area.usage", new String[0]);
                    break;
                }
                if (targets.isEmpty()) {
                    this.plugin.send(commandSender, "area.reset-none", new String[0]);
                    break;
                }
                for (ResetArea resetArea : targets) {
                    if (resetArea.snapshot() == null) {
                        this.plugin.send(commandSender, "area.no-snapshot", "%name%", resetArea.name());
                    } else if (!areaManager.reset(resetArea)) {
                        this.plugin.send(commandSender, "area.reset-busy", new String[0]);
                    } else {
                        this.plugin.send(commandSender, "area.reset-started", "%name%", resetArea.name());
                    }
                }
                break;
            }
            case "time": {
                if (stringArray.length < 4) {
                    this.plugin.send(commandSender, "area.usage", new String[0]);
                    break;
                }
                ResetArea resetArea = areaManager.get(stringArray[2]);
                int n = AreaCommand.parseMinutes(stringArray[3]);
                if (resetArea == null) {
                    this.plugin.send(commandSender, "area.not-found", "%name%", stringArray[2]);
                    break;
                }
                if (n < 0) {
                    this.plugin.send(commandSender, "area.invalid-minutes", new String[0]);
                    break;
                }
                areaManager.setInterval(resetArea, n);
                this.plugin.send(commandSender, "area.time-set", "%name%", resetArea.name(), "%minutes%", String.valueOf(n));
                break;
            }
            case "snapshot": {
                if (stringArray.length < 3) {
                    this.plugin.send(commandSender, "area.usage", new String[0]);
                    break;
                }
                ResetArea resetArea = areaManager.get(stringArray[2]);
                if (resetArea == null) {
                    this.plugin.send(commandSender, "area.not-found", "%name%", stringArray[2]);
                    break;
                }
                if (resetArea.isResetting()) {
                    this.plugin.send(commandSender, "area.reset-busy", new String[0]);
                    break;
                }
                try {
                    areaManager.retake(resetArea);
                    this.plugin.send(commandSender, "area.snapshot-taken", "%name%", resetArea.name());
                }
                catch (IllegalStateException illegalStateException) {
                    this.plugin.send(commandSender, "area.world-missing", "%world%", resetArea.region().world());
                }
                break;
            }
            case "tab": {
                boolean bl = stringArray.length >= 3 && stringArray[2].equalsIgnoreCase("on") ? true : (stringArray.length >= 3 && stringArray[2].equalsIgnoreCase("off") ? false : !areaManager.isTabEnabled());
                areaManager.setTabEnabled(bl);
                this.plugin.send(commandSender, bl ? "area.tab-on" : "area.tab-off", new String[0]);
                break;
            }
            default: {
                this.plugin.send(commandSender, "area.usage", new String[0]);
            }
        }
    }

    /** Areas where the player stands; if none, the areas that touch his wand selection. */
    private List<ResetArea> atPlayer(Player player) {
        List<ResetArea> out = new ArrayList<ResetArea>();
        for (ResetArea resetArea : this.plugin.areas().all()) {
            if (!resetArea.region().contains(player.getLocation())) continue;
            out.add(resetArea);
        }
        if (!out.isEmpty()) {
            return out;
        }
        Region sel = this.plugin.areas().selectionQuiet(player);
        if (sel == null) {
            return out;
        }
        for (ResetArea resetArea : this.plugin.areas().all()) {
            Region r = resetArea.region();
            boolean overlap = r.world().equals(sel.world()) && r.minX() <= sel.maxX() && r.maxX() >= sel.minX()
                && r.minY() <= sel.maxY() && r.maxY() >= sel.minY() && r.minZ() <= sel.maxZ() && r.maxZ() >= sel.minZ();
            if (overlap) {
                out.add(resetArea);
            }
        }
        return out;
    }

    private void create(CommandSender commandSender, String[] stringArray) {
        if (!(commandSender instanceof Player)) {
            this.plugin.send(commandSender, "general.players-only", new String[0]);
        } else {
            Player player = (Player)commandSender;
            if (stringArray.length < 4) {
                this.plugin.send((CommandSender)player, "area.usage", new String[0]);
            } else if (!AreaManager.validName(stringArray[2])) {
                this.plugin.send((CommandSender)player, "area.invalid-name", new String[0]);
            } else {
                int n = AreaCommand.parseMinutes(stringArray[3]);
                if (n < 0) {
                    this.plugin.send((CommandSender)player, "area.invalid-minutes", new String[0]);
                } else if (this.plugin.areas().get(stringArray[2]) != null) {
                    this.plugin.send((CommandSender)player, "area.exists", new String[0]);
                } else {
                    Region region = this.plugin.areas().selection(player);
                    if (region != null) {
                        try {
                            ResetArea resetArea = this.plugin.areas().create(stringArray[2], n, region);
                            this.plugin.send((CommandSender)player, "area.created", "%name%", resetArea.name(), "%blocks%", String.valueOf(region.volume()), "%minutes%", String.valueOf(n));
                        }
                        catch (IllegalStateException illegalStateException) {
                            this.plugin.send((CommandSender)player, "area.world-missing", "%world%", region.world());
                        }
                    }
                }
            }
        }
    }

    public static int parseMinutes(String string) {
        try {
            int n = Integer.parseInt(string);
            return n >= 1 && n <= 10080 ? n : -1;
        }
        catch (NumberFormatException numberFormatException) {
            return -1;
        }
    }

    public List<String> complete(String[] stringArray) {
        String string;
        ArrayList<String> arrayList = new ArrayList<String>();
        if (stringArray.length == 2) {
            arrayList.addAll(SUBS);
        } else if (stringArray.length == 3) {
            string = stringArray[1].toLowerCase(Locale.ROOT);
            if (string.equals("reset")) {
                arrayList.add("all");
            }
            if (string.equals("delete") || string.equals("reset") || string.equals("time") || string.equals("snapshot")) {
                for (ResetArea resetArea : this.plugin.areas().all()) {
                    arrayList.add(resetArea.name());
                }
            } else if (string.equals("tab")) {
                arrayList.addAll(List.of("on", "off"));
            }
        } else if (stringArray.length == 4 && (stringArray[1].equalsIgnoreCase("create") || stringArray[1].equalsIgnoreCase("time"))) {
            arrayList.addAll(List.of("30", "60"));
        }
        string = stringArray[stringArray.length - 1].toLowerCase(Locale.ROOT);
        arrayList.removeIf(string2 -> !string2.toLowerCase(Locale.ROOT).startsWith(string));
        return arrayList;
    }
}

