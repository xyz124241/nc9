/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  org.bukkit.Bukkit
 *  org.bukkit.Location
 *  org.bukkit.World
 *  org.bukkit.command.CommandSender
 *  org.bukkit.configuration.ConfigurationSection
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Player
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.scheduler.BukkitTask
 */
package de.neptun.pvp.area;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.area.BlockSnapshot;
import de.neptun.pvp.area.Entities;
import de.neptun.pvp.area.Region;
import de.neptun.pvp.area.ResetArea;
import de.neptun.pvp.util.Text;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

public class AreaManager {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,24}");
    public static final int MAX_MINUTES = 10080;
    private final NeptunPvp plugin;
    private final File file;
    private final File dir;
    private final Map<String, ResetArea> areas = new TreeMap<String, ResetArea>();
    private final Map<UUID, Location[]> selections = new HashMap<UUID, Location[]>();
    private final Set<UUID> tabShown = new HashSet<UUID>();
    private boolean tabEnabled = true;
    private BukkitTask task;

    public AreaManager(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
        this.file = new File(pvpPlugin.getDataFolder(), "areas.yml");
        this.dir = new File(pvpPlugin.getDataFolder(), "areas");
        this.load();
    }

    public static boolean validName(String string) {
        return NAME.matcher(string).matches();
    }

    private File snapFile(ResetArea resetArea) {
        return new File(this.dir, resetArea.key() + ".snap");
    }

    private void load() {
        YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)this.file);
        this.tabEnabled = yamlConfiguration.getBoolean("tab", true);
        ConfigurationSection configurationSection = yamlConfiguration.getConfigurationSection("areas");
        if (configurationSection != null) {
            for (String string : configurationSection.getKeys(false)) {
                Region region;
                ConfigurationSection configurationSection2 = configurationSection.getConfigurationSection(string);
                if (configurationSection2 == null || (region = Region.parse(configurationSection2.getString("region"))) == null) continue;
                ResetArea resetArea = new ResetArea(configurationSection2.getString("name", string), region, Math.max(1, configurationSection2.getInt("minutes", 60)), configurationSection2.getLong("next", 0L), null);
                File file = this.snapFile(resetArea);
                if (file.exists()) {
                    try {
                        resetArea.setSnapshot(BlockSnapshot.load(file));
                    }
                    catch (IOException iOException) {
                        this.plugin.getLogger().severe("Could not load original of area " + resetArea.name() + ": " + iOException.getMessage());
                    }
                }
                this.areas.put(resetArea.key(), resetArea);
            }
        }
    }

    public void save() {
        YamlConfiguration yamlConfiguration = new YamlConfiguration();
        yamlConfiguration.set("tab", (Object)this.tabEnabled);
        for (ResetArea resetArea : this.areas.values()) {
            String string = "areas." + resetArea.key();
            yamlConfiguration.set(string + ".name", (Object)resetArea.name());
            yamlConfiguration.set(string + ".region", (Object)resetArea.region().serialize());
            yamlConfiguration.set(string + ".minutes", (Object)resetArea.intervalMinutes());
            yamlConfiguration.set(string + ".next", (Object)resetArea.nextReset());
        }
        try {
            yamlConfiguration.save(this.file);
        }
        catch (IOException iOException) {
            this.plugin.getLogger().severe("areas.yml konnte nicht gespeichert werden: " + iOException.getMessage());
        }
    }

    public void start() {
        this.task = Bukkit.getScheduler().runTaskTimer(this.plugin.host(), this::tick, 20L, 20L);
    }

    public void shutdown() {
        if (this.task != null) {
            this.task.cancel();
        }
        for (ResetArea resetArea : this.areas.values()) {
            if (!resetArea.isResetting() || resetArea.snapshot() == null) continue;
            resetArea.snapshot().restore(this.plugin, 0, null);
            resetArea.setResetting(false);
        }
        this.save();
    }

    private void clearEntities(Region region) {
        if (this.plugin.getConfig().getBoolean("area.clear-entities", true)) {
            Entities.clear(region);
        }
    }

    private int perTick() {
        return this.plugin.getConfig().getInt("area.blocks-per-tick", 25000);
    }

    private void tick() {
        long l = System.currentTimeMillis();
        for (ResetArea resetArea : new ArrayList<ResetArea>(this.areas.values())) {
            if (resetArea.isResetting() || resetArea.snapshot() == null || l < resetArea.nextReset()) continue;
            this.reset(resetArea);
        }
        this.updateTab();
    }

    public void setPoint(Player player, int n, Location location) {
        Location[] locationArray = this.selections.computeIfAbsent(player.getUniqueId(), uUID -> new Location[2]);
        locationArray[n == 1 ? 0 : 1] = location.clone();
    }

    public void forget(UUID uUID) {
        this.selections.remove(uUID);
        this.tabShown.remove(uUID);
    }

    public Region selection(Player player) {
        Location[] locationArray = this.selections.get(player.getUniqueId());
        if (locationArray != null && locationArray[0] != null && locationArray[1] != null) {
            World world = locationArray[0].getWorld();
            if (world != null && world.equals((Object)locationArray[1].getWorld())) {
                Region region = Region.of(locationArray[0], locationArray[1], world.getMinHeight(), world.getMaxHeight());
                int n = this.plugin.getConfig().getInt("area.max-blocks", 1000000);
                if (region.volume() > (long)n) {
                    this.plugin.send((CommandSender)player, "area.too-big", "%blocks%", String.valueOf(region.volume()), "%max%", String.valueOf(n));
                    return null;
                }
                return region;
            }
            this.plugin.send((CommandSender)player, "area.different-worlds", new String[0]);
            return null;
        }
        this.plugin.send((CommandSender)player, "area.need-selection", new String[0]);
        return null;
    }

    /** Selection of the wand without error messages (null = nothing selected). */
    public Region selectionQuiet(Player player) {
        Location[] locationArray = this.selections.get(player.getUniqueId());
        if (locationArray == null || locationArray[0] == null || locationArray[1] == null) {
            return null;
        }
        World world = locationArray[0].getWorld();
        if (world == null || !world.equals((Object)locationArray[1].getWorld())) {
            return null;
        }
        return Region.of(locationArray[0], locationArray[1], world.getMinHeight(), world.getMaxHeight());
    }

    public ResetArea get(String string) {
        return string == null ? null : this.areas.get(string.toLowerCase(Locale.ROOT));
    }

    public List<ResetArea> all() {
        return new ArrayList<ResetArea>(this.areas.values());
    }

    public ResetArea create(String string, int n, Region region) {
        BlockSnapshot blockSnapshot = BlockSnapshot.capture(region);
        ResetArea resetArea = new ResetArea(string, region, n, System.currentTimeMillis() + (long)n * 60000L, blockSnapshot);
        this.writeSnapshot(resetArea);
        this.areas.put(resetArea.key(), resetArea);
        this.save();
        return resetArea;
    }

    private void writeSnapshot(ResetArea resetArea) {
        try {
            resetArea.snapshot().save(this.snapFile(resetArea));
        }
        catch (IOException iOException) {
            this.plugin.getLogger().severe("Could not save original of area " + resetArea.name() + ": " + iOException.getMessage());
        }
    }

    public boolean delete(String string) {
        ResetArea resetArea = this.areas.remove(string.toLowerCase(Locale.ROOT));
        if (resetArea == null) {
            return false;
        }
        this.snapFile(resetArea).delete();
        this.save();
        return true;
    }

    public void retake(ResetArea resetArea) {
        resetArea.setSnapshot(BlockSnapshot.capture(resetArea.region()));
        this.writeSnapshot(resetArea);
    }

    public void setInterval(ResetArea resetArea, int n) {
        resetArea.setIntervalMinutes(n);
        resetArea.setNextReset(System.currentTimeMillis() + (long)n * 60000L);
        this.save();
    }

    public boolean isTabEnabled() {
        return this.tabEnabled;
    }

    public void setTabEnabled(boolean bl) {
        this.tabEnabled = bl;
        this.save();
        if (!bl) {
            this.clearTab();
        }
    }

    public boolean reset(ResetArea resetArea) {
        if (!resetArea.isResetting() && resetArea.snapshot() != null) {
            resetArea.setResetting(true);
            resetArea.setNextReset(System.currentTimeMillis() + (long)resetArea.intervalMinutes() * 60000L);
            this.save();
            this.clearEntities(resetArea.region());
            resetArea.snapshot().restore(this.plugin, this.perTick(), () -> {
                this.clearEntities(resetArea.region());
                resetArea.setResetting(false);
                if (this.plugin.getConfig().getBoolean("area.announce", true)) {
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        if (!player.getWorld().getName().equalsIgnoreCase(resetArea.region().world()) || !this.plugin.worldAllowed(player.getWorld())) continue;
                        this.plugin.send((CommandSender)player, "area.reset-done", "%name%", resetArea.name());
                    }
                }
            });
            return true;
        }
        return false;
    }

    public static String formatTime(long l) {
        long l2 = Math.max(0L, l);
        long l3 = l2 / 3600L;
        long l4 = l2 % 3600L / 60L;
        long l5 = l2 % 60L;
        return l3 > 0L ? String.format("%d:%02d:%02d", l3, l4, l5) : String.format("%d:%02d", l4, l5);
    }

    public String timeLeft(ResetArea resetArea) {
        return AreaManager.formatTime((resetArea.nextReset() - System.currentTimeMillis() + 999L) / 1000L);
    }

    private void clearTab() {
        for (UUID uUID : new ArrayList<UUID>(this.tabShown)) {
            Player player = Bukkit.getPlayer((UUID)uUID);
            if (player == null) continue;
            player.sendPlayerListHeaderAndFooter((Component)Component.empty(), (Component)Component.empty());
        }
        this.tabShown.clear();
    }

    private void updateTab() {
        if (!this.tabEnabled) {
            if (!this.tabShown.isEmpty()) {
                this.clearTab();
            }
        } else {
            for (Player player : Bukkit.getOnlinePlayers()) {
                ArrayList<String> arrayList = new ArrayList<String>();
                if (this.plugin.worldAllowed(player.getWorld())) {
                    for (ResetArea resetArea : this.areas.values()) {
                        if (!resetArea.region().world().equalsIgnoreCase(player.getWorld().getName())) continue;
                        if (resetArea.isResetting()) {
                            arrayList.add(this.plugin.str("area.tab-resetting", "%name%", resetArea.name()));
                            continue;
                        }
                        arrayList.add(this.plugin.str("area.tab-line", "%name%", resetArea.name(), "%time%", this.timeLeft(resetArea)));
                    }
                }
                UUID uUID = player.getUniqueId();
                if (arrayList.isEmpty()) {
                    if (!this.tabShown.remove(uUID)) continue;
                    player.sendPlayerListHeaderAndFooter((Component)Component.empty(), (Component)Component.empty());
                    continue;
                }
                player.sendPlayerListHeaderAndFooter(Text.c(this.plugin.str("area.tab-header", new String[0])), Text.c(String.join((CharSequence)"\n", arrayList)));
                this.tabShown.add(uUID);
            }
        }
    }
}

