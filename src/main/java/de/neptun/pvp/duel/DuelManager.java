/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.event.ClickEvent
 *  net.kyori.adventure.text.event.HoverEventSource
 *  org.bukkit.Location
 *  org.bukkit.Material
 *  org.bukkit.command.CommandSender
 *  org.bukkit.configuration.ConfigurationSection
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.ItemStack
 */
package de.neptun.pvp.duel;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.area.BlockSnapshot;
import de.neptun.pvp.area.Region;
import de.neptun.pvp.duel.DuelMode;
import de.neptun.pvp.util.Items;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEventSource;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class DuelManager {
    private final NeptunPvp plugin;
    private final File file;
    private final Map<String, DuelMode> modes = new TreeMap<String, DuelMode>();
    private Location lobby;
    private final Map<UUID, Map<UUID, Challenge>> challenges = new HashMap<UUID, Map<UUID, Challenge>>();

    public DuelManager(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
        this.file = new File(pvpPlugin.getDataFolder(), "duels.yml");
        this.load();
    }

    private void load() {
        YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)this.file);
        this.lobby = yamlConfiguration.getLocation("lobby");
        ConfigurationSection configurationSection = yamlConfiguration.getConfigurationSection("duels");
        if (configurationSection != null) {
            for (String string : configurationSection.getKeys(false)) {
                ConfigurationSection configurationSection2 = configurationSection.getConfigurationSection(string);
                if (configurationSection2 == null) continue;
                Material material = Material.matchMaterial((String)configurationSection2.getString("icon", "IRON_SWORD"));
                if (material == null || material.isAir()) {
                    material = Material.IRON_SWORD;
                }
                DuelMode duelMode = new DuelMode(configurationSection2.getString("name", string), material);
                ItemStack[] itemStackArray = Items.decodeAll(configurationSection2.getStringList("kit"), 41);
                System.arraycopy(itemStackArray, 0, duelMode.getKit(), 0, 41);
                this.loadSlot(duelMode.slot(0), configurationSection2, "", duelMode, 0);
                ConfigurationSection configurationSection3 = configurationSection2.getConfigurationSection("slots");
                if (configurationSection3 != null) {
                    for (int i = 1; i < 100 && configurationSection3.contains(String.valueOf(i)); ++i) {
                        int idx = duelMode.addSlot();
                        this.loadSlot(duelMode.slot(idx), configurationSection3.getConfigurationSection(String.valueOf(i)), "", duelMode, idx);
                    }
                }
                this.modes.put(duelMode.key(), duelMode);
            }
        }
    }

    private void loadSlot(DuelMode.Slot slot, ConfigurationSection section, String prefix, DuelMode mode, int idx) {
        if (section == null) {
            return;
        }
        slot.setSpawn1(section.getLocation(prefix + "spawn1"));
        slot.setSpawn2(section.getLocation(prefix + "spawn2"));
        slot.setArena(Region.parse(section.getString(prefix + "arena.region")));
        slot.setReset(section.getBoolean(prefix + "arena.reset", true));
        if (slot.getArena() != null && this.arenaFile(mode, idx).exists()) {
            try {
                slot.setSnapshot(BlockSnapshot.load(this.arenaFile(mode, idx)));
            }
            catch (IOException iOException) {
                this.plugin.getLogger().severe("Arena-Ursprung von " + mode.getName() + " (Slot " + (idx + 1) + ") konnte nicht geladen werden: " + iOException.getMessage());
            }
        }
    }

    private void saveSlot(YamlConfiguration cfg, String path, DuelMode.Slot slot) {
        if (slot.getSpawn1() != null) {
            cfg.set(path + "spawn1", (Object)slot.getSpawn1());
        }
        if (slot.getSpawn2() != null) {
            cfg.set(path + "spawn2", (Object)slot.getSpawn2());
        }
        if (slot.getArena() != null) {
            cfg.set(path + "arena.region", (Object)slot.getArena().serialize());
            cfg.set(path + "arena.reset", (Object)slot.isReset());
        }
    }

    public void save() {
        YamlConfiguration yamlConfiguration = new YamlConfiguration();
        if (this.lobby != null) {
            yamlConfiguration.set("lobby", (Object)this.lobby);
        }
        for (DuelMode duelMode : this.modes.values()) {
            String string = "duels." + duelMode.key();
            yamlConfiguration.set(string + ".name", (Object)duelMode.getName());
            yamlConfiguration.set(string + ".icon", (Object)duelMode.getIcon().name());
            yamlConfiguration.set(string + ".kit", Items.encodeAll(duelMode.getKit()));
            this.saveSlot(yamlConfiguration, string + ".", duelMode.slot(0));
            for (int i = 1; i < duelMode.slots().size(); ++i) {
                this.saveSlot(yamlConfiguration, string + ".slots." + i + ".", duelMode.slot(i));
            }
        }
        try {
            yamlConfiguration.save(this.file);
        }
        catch (IOException iOException) {
            this.plugin.getLogger().severe("duels.yml konnte nicht gespeichert werden: " + iOException.getMessage());
        }
    }

    public DuelMode get(String string) {
        return string == null ? null : this.modes.get(string.toLowerCase(Locale.ROOT));
    }

    public Collection<DuelMode> all() {
        return this.modes.values();
    }

    public boolean create(String string, Material material) {
        if (this.get(string) != null) {
            return false;
        }
        DuelMode duelMode = new DuelMode(string, material);
        this.modes.put(duelMode.key(), duelMode);
        this.save();
        return true;
    }

    public boolean delete(String string) {
        DuelMode duelMode = this.modes.remove(string.toLowerCase(Locale.ROOT));
        if (duelMode == null) {
            return false;
        }
        for (int i = 0; i < duelMode.slots().size(); ++i) {
            this.arenaFile(duelMode, i).delete();
        }
        this.save();
        return true;
    }

    public void rename(DuelMode duelMode, String string) {
        this.modes.remove(duelMode.key());
        java.util.List<File> oldFiles = new java.util.ArrayList<File>();
        for (int i = 0; i < duelMode.slots().size(); ++i) {
            oldFiles.add(this.arenaFile(duelMode, i));
        }
        duelMode.setName(string);
        for (int i = 0; i < oldFiles.size(); ++i) {
            if (!oldFiles.get(i).exists()) continue;
            try {
                Files.move(oldFiles.get(i).toPath(), this.arenaFile(duelMode, i).toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            catch (IOException iOException) {
                this.plugin.getLogger().severe("Arena-Datei konnte nicht umbenannt werden: " + iOException.getMessage());
            }
        }
        this.modes.put(duelMode.key(), duelMode);
        this.save();
    }

    public void setSpawn(DuelMode duelMode, int n, Location location) {
        this.setSpawn(duelMode, 0, n, location);
    }

    public void setSpawn(DuelMode duelMode, int slotIndex, int n, Location location) {
        DuelMode.Slot slot = duelMode.slot(slotIndex);
        if (slot == null) {
            return;
        }
        if (n == 1) {
            slot.setSpawn1(location);
        } else {
            slot.setSpawn2(location);
        }
        this.save();
    }

    public File arenaFile(DuelMode duelMode) {
        return this.arenaFile(duelMode, 0);
    }

    public File arenaFile(DuelMode duelMode, int slotIndex) {
        String suffix = slotIndex == 0 ? "" : "-" + slotIndex;
        return new File(new File(this.plugin.getDataFolder(), "arenas"), "duel-" + duelMode.key() + suffix + ".snap");
    }

    private void writeArena(DuelMode duelMode, int slotIndex) {
        try {
            duelMode.slot(slotIndex).getSnapshot().save(this.arenaFile(duelMode, slotIndex));
        }
        catch (IOException iOException) {
            this.plugin.getLogger().severe("Arena-Ursprung von " + duelMode.getName() + " konnte nicht gespeichert werden: " + iOException.getMessage());
        }
    }

    public void setArena(DuelMode duelMode, int slotIndex, Region region) {
        DuelMode.Slot slot = duelMode.slot(slotIndex);
        BlockSnapshot blockSnapshot = BlockSnapshot.capture(region);
        slot.setArena(region);
        slot.setSnapshot(blockSnapshot);
        slot.setReset(true);
        this.writeArena(duelMode, slotIndex);
        this.save();
    }

    public void retakeArena(DuelMode duelMode, int slotIndex) {
        DuelMode.Slot slot = duelMode.slot(slotIndex);
        if (slot != null && slot.getArena() != null) {
            slot.setSnapshot(BlockSnapshot.capture(slot.getArena()));
            this.writeArena(duelMode, slotIndex);
        }
    }

    public void setArenaReset(DuelMode duelMode, int slotIndex, boolean bl) {
        duelMode.slot(slotIndex).setReset(bl);
        this.save();
    }

    public void clearArena(DuelMode duelMode, int slotIndex) {
        DuelMode.Slot slot = duelMode.slot(slotIndex);
        slot.setArena(null);
        slot.setSnapshot(null);
        this.arenaFile(duelMode, slotIndex).delete();
        this.save();
    }

    public int addSlot(DuelMode duelMode) {
        int idx = duelMode.addSlot();
        this.save();
        return idx;
    }

    public boolean removeSlot(DuelMode duelMode, int slotIndex) {
        if (duelMode.slot(slotIndex) != null && duelMode.slot(slotIndex).isBusy()) {
            return false;
        }
        boolean ok = duelMode.removeSlot(slotIndex);
        if (ok) {
            // the snapshot files of the later slots move up by one: rewrite them
            for (int i = slotIndex; i < duelMode.slots().size(); ++i) {
                this.arenaFile(duelMode, i).delete();
                if (duelMode.slot(i).getSnapshot() != null) {
                    this.writeArena(duelMode, i);
                }
            }
            this.arenaFile(duelMode, duelMode.slots().size()).delete();
            this.save();
        }
        return ok;
    }

    public Location getLobby() {
        return this.lobby;
    }

    public void setLobby(Location location) {
        this.lobby = location;
        this.save();
    }

    public void sendChallenge(Player player, Player player2, DuelMode duelMode) {
        if (!duelMode.isReady()) {
            this.plugin.send((CommandSender)player, "duel.mode-not-ready", new String[0]);
        } else if (this.plugin.matches().isBusy(duelMode)) {
            this.plugin.send((CommandSender)player, "duel.arena-busy", new String[0]);
        } else if (!this.plugin.matches().inMatch(player.getUniqueId()) && !this.plugin.matches().inMatch(player2.getUniqueId())) {
            this.challenges.computeIfAbsent(player2.getUniqueId(), uUID -> new HashMap()).put(player.getUniqueId(), new Challenge(duelMode.key(), System.currentTimeMillis()));
            this.plugin.send((CommandSender)player, "duel.challenge-sent", "%player%", player2.getName(), "%mode%", duelMode.getName());
            Component component = this.plugin.msg("duel.challenge-received", "%player%", player.getName(), "%mode%", duelMode.getName()).clickEvent(ClickEvent.runCommand((String)("/duel accept " + player.getName()))).hoverEvent((HoverEventSource)Component.text((String)("/duel accept " + player.getName())));
            player2.sendMessage(component);
        } else {
            this.plugin.send((CommandSender)player, "duel.already-in-match", new String[0]);
        }
    }

    public void accept(Player player, Player player2) {
        Map<UUID, Challenge> map = this.challenges.get(player.getUniqueId());
        Challenge challenge = map == null ? null : map.remove(player2.getUniqueId());
        long l = this.plugin.getConfig().getLong("duel.challenge-timeout-seconds", 60L) * 1000L;
        if (challenge != null && System.currentTimeMillis() - challenge.time() <= l) {
            DuelMode duelMode = this.get(challenge.modeKey());
            if (duelMode == null || !duelMode.isReady()) {
                this.plugin.send((CommandSender)player, "duel.mode-unavailable", new String[0]);
            } else if (this.plugin.matches().isBusy(duelMode)) {
                this.plugin.send((CommandSender)player, "duel.arena-busy", new String[0]);
                this.plugin.send((CommandSender)player2, "duel.arena-busy", new String[0]);
            } else if (!this.plugin.matches().inMatch(player.getUniqueId()) && !this.plugin.matches().inMatch(player2.getUniqueId())) {
                this.plugin.matches().start(duelMode, List.of(List.of(player2), List.of(player)), false);
            } else {
                this.plugin.send((CommandSender)player, "duel.already-in-match", new String[0]);
            }
        } else {
            this.plugin.send((CommandSender)player, "duel.no-challenge", "%player%", player2.getName());
        }
    }

    public void clearPlayer(UUID uUID) {
        this.challenges.remove(uUID);
        for (Map<UUID, Challenge> map : this.challenges.values()) {
            map.remove(uUID);
        }
    }

    private record Challenge(String modeKey, long time) {
    }
}

