/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.configuration.ConfigurationSection
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.ItemStack
 */
package de.neptun.pvp.kit;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.util.Items;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class KitManager {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,16}");
    private final NeptunPvp plugin;
    private final File file;
    private final Map<UUID, Map<String, ItemStack[]>> kits = new HashMap<UUID, Map<String, ItemStack[]>>();
    private final Map<UUID, String> selected = new HashMap<UUID, String>();

    public KitManager(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
        this.file = new File(pvpPlugin.getDataFolder(), "kits.yml");
        this.load();
    }

    public static boolean validName(String string) {
        return NAME.matcher(string).matches();
    }

    private void load() {
        YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)this.file);
        ConfigurationSection configurationSection = yamlConfiguration.getConfigurationSection("players");
        if (configurationSection != null) {
            for (String string : configurationSection.getKeys(false)) {
                UUID uUID;
                try {
                    uUID = UUID.fromString(string);
                }
                catch (IllegalArgumentException illegalArgumentException) {
                    continue;
                }
                ConfigurationSection configurationSection2 = configurationSection.getConfigurationSection(string);
                if (configurationSection2 == null) continue;
                TreeMap<String, ItemStack[]> treeMap = new TreeMap<String, ItemStack[]>();
                ConfigurationSection configurationSection3 = configurationSection2.getConfigurationSection("kits");
                if (configurationSection3 != null) {
                    for (String string2 : configurationSection3.getKeys(false)) {
                        treeMap.put(string2, Items.decodeAll(configurationSection3.getStringList(string2), 41));
                    }
                }
                this.kits.put(uUID, treeMap);
                String string3 = configurationSection2.getString("selected");
                if (string3 == null || !treeMap.containsKey(string3)) continue;
                this.selected.put(uUID, string3);
            }
        }
    }

    private void save() {
        YamlConfiguration yamlConfiguration = new YamlConfiguration();
        for (Map.Entry<UUID, Map<String, ItemStack[]>> entry : this.kits.entrySet()) {
            String string = "players." + String.valueOf(entry.getKey());
            for (Map.Entry<String, ItemStack[]> entry2 : entry.getValue().entrySet()) {
                yamlConfiguration.set(string + ".kits." + entry2.getKey(), Items.encodeAll(entry2.getValue()));
            }
            String string2 = this.selected.get(entry.getKey());
            if (string2 == null) continue;
            yamlConfiguration.set(string + ".selected", (Object)string2);
        }
        try {
            yamlConfiguration.save(this.file);
        }
        catch (IOException iOException) {
            this.plugin.getLogger().severe("kits.yml konnte nicht gespeichert werden: " + iOException.getMessage());
        }
    }

    private static String key(String string) {
        return string.toLowerCase(Locale.ROOT);
    }

    public boolean exists(UUID uUID, String string) {
        Map<String, ItemStack[]> map = this.kits.get(uUID);
        return map != null && map.containsKey(KitManager.key(string));
    }

    public boolean save(Player player, String string) {
        Map map = this.kits.computeIfAbsent(player.getUniqueId(), uUID -> new TreeMap());
        int n = this.plugin.getConfig().getInt("kits.max-per-player", 10);
        if (!map.containsKey(KitManager.key(string)) && map.size() >= n) {
            return false;
        }
        map.put(KitManager.key(string), Items.snapshot(player));
        this.save();
        return true;
    }

    public boolean delete(UUID uUID, String string) {
        Map<String, ItemStack[]> map = this.kits.get(uUID);
        if (map != null && map.remove(KitManager.key(string)) != null) {
            if (KitManager.key(string).equals(this.selected.get(uUID))) {
                this.selected.remove(uUID);
            }
            this.save();
            return true;
        }
        return false;
    }

    public boolean select(UUID uUID, String string) {
        if (!this.exists(uUID, string)) {
            return false;
        }
        this.selected.put(uUID, KitManager.key(string));
        this.save();
        return true;
    }

    public Set<String> names(UUID uUID) {
        Map<String, ItemStack[]> map = this.kits.get(uUID);
        return map == null ? Set.of() : map.keySet();
    }

    public boolean hasSelected(UUID uUID) {
        String string = this.selected.get(uUID);
        Map<String, ItemStack[]> map = this.kits.get(uUID);
        return string != null && map != null && map.containsKey(string);
    }

    public String selectedName(UUID uUID) {
        String string = this.selected.get(uUID);
        return string == null ? "" : string;
    }

    public void giveSelected(Player player) {
        Map<String, ItemStack[]> map;
        String string = this.selected.get(player.getUniqueId());
        if (string != null && (map = this.kits.get(player.getUniqueId())) != null && map.containsKey(string)) {
            Items.apply(player, map.get(string));
        }
    }
}

