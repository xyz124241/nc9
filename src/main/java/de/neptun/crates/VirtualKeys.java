package de.neptun.crates;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Virtual keys: a counter per player and crate, stored in keys.yml. No item needed. */
public class VirtualKeys {

    private final NeptunCrates plugin;
    private final File file;
    private final Map<UUID, Map<String, Integer>> data = new HashMap<>();

    public VirtualKeys(NeptunCrates plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "keys.yml");
        load();
    }

    public void load() {
        data.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = y.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String uid : players.getKeys(false)) {
            UUID id;
            try {
                id = UUID.fromString(uid);
            } catch (IllegalArgumentException ex) {
                continue;
            }
            ConfigurationSection s = players.getConfigurationSection(uid);
            if (s == null) {
                continue;
            }
            Map<String, Integer> m = new LinkedHashMap<>();
            for (String crate : s.getKeys(false)) {
                int n = s.getInt(crate);
                if (n > 0) {
                    m.put(crate, n);
                }
            }
            if (!m.isEmpty()) {
                data.put(id, m);
            }
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Map<String, Integer>> e : data.entrySet()) {
            for (Map.Entry<String, Integer> k : e.getValue().entrySet()) {
                if (k.getValue() > 0) {
                    y.set("players." + e.getKey() + "." + k.getKey(), k.getValue());
                }
            }
        }
        try {
            file.getParentFile().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("[crates] Could not save keys.yml: " + ex.getMessage());
        }
    }

    public int get(UUID player, String crate) {
        Map<String, Integer> m = data.get(player);
        return m == null ? 0 : m.getOrDefault(crate, 0);
    }

    public Map<String, Integer> all(UUID player) {
        Map<String, Integer> m = data.get(player);
        return m == null ? Map.of() : new LinkedHashMap<>(m);
    }

    public int total(UUID player) {
        int t = 0;
        for (int n : all(player).values()) {
            t += n;
        }
        return t;
    }

    /** Sets the amount (never below 0) and saves. Returns the new amount. */
    public int set(UUID player, String crate, int amount) {
        int v = Math.max(0, amount);
        Map<String, Integer> m = data.computeIfAbsent(player, k -> new LinkedHashMap<>());
        if (v == 0) {
            m.remove(crate);
            if (m.isEmpty()) {
                data.remove(player);
            }
        } else {
            m.put(crate, v);
        }
        save();
        return v;
    }

    public int add(UUID player, String crate, int delta) {
        return set(player, crate, (int) Math.min(Integer.MAX_VALUE, (long) get(player, crate) + delta));
    }
}
