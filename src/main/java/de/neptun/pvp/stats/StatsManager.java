package de.neptun.pvp.stats;

import de.neptun.pvp.NeptunPvp;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Kills, deaths, kill streaks and duel results. Only for PvP: this is NOT the vanilla statistic of the server.
 * Saved in stats.yml.
 */
public class StatsManager {
    public static final class Stat {
        public int kills;
        public int deaths;
        public int streak;
        public int bestStreak;
        public int wins;
        public int losses;
        public String name = "?";

        public double kd() {
            return this.deaths == 0 ? (double)this.kills : (double)this.kills / (double)this.deaths;
        }
    }

    private final NeptunPvp plugin;
    private final File file;
    private final Map<UUID, Stat> data = new HashMap<UUID, Stat>();
    private boolean dirty;

    public StatsManager(NeptunPvp plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stats.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(this.file);
        ConfigurationSection players = cfg.getConfigurationSection("players");
        if (players != null) {
            for (String key : players.getKeys(false)) {
                ConfigurationSection sec = players.getConfigurationSection(key);
                if (sec == null) continue;
                try {
                    Stat stat = new Stat();
                    stat.kills = sec.getInt("kills");
                    stat.deaths = sec.getInt("deaths");
                    stat.streak = sec.getInt("streak");
                    stat.bestStreak = sec.getInt("best-streak");
                    stat.wins = sec.getInt("wins");
                    stat.losses = sec.getInt("losses");
                    stat.name = sec.getString("name", "?");
                    this.data.put(UUID.fromString(key), stat);
                }
                catch (IllegalArgumentException e) {
                    // broken entry
                }
            }
        }
        // save from time to time (every minute) and when the server stops
        Bukkit.getScheduler().runTaskTimer(plugin.host(), this::saveIfDirty, 1200L, 1200L);
    }

    public Stat get(UUID id) {
        Stat stat = this.data.computeIfAbsent(id, k -> new Stat());
        String name = Bukkit.getOfflinePlayer(id).getName();
        if (name != null) {
            stat.name = name;
        }
        return stat;
    }

    public boolean has(UUID id) {
        return this.data.containsKey(id);
    }

    /** killer may be null (fall, lava, ...). Returns the new streak of the killer (0 without killer). */
    public int death(UUID victim, UUID killer) {
        Stat v = this.get(victim);
        v.deaths++;
        v.streak = 0;
        int streak = 0;
        if (killer != null && !killer.equals(victim)) {
            Stat k = this.get(killer);
            k.kills++;
            k.streak++;
            k.bestStreak = Math.max(k.bestStreak, k.streak);
            streak = k.streak;
        }
        this.dirty = true;
        return streak;
    }

    public void duelResult(Collection<UUID> winners, Collection<UUID> losers) {
        for (UUID id : winners) {
            this.get(id).wins++;
        }
        for (UUID id : losers) {
            this.get(id).losses++;
        }
        this.dirty = true;
    }

    public void reset(UUID id) {
        this.data.remove(id);
        this.dirty = true;
        this.saveIfDirty();
    }

    /** by: kills, deaths, kd, streak, wins, losses */
    public List<Map.Entry<UUID, Stat>> top(String by, int limit) {
        List<Map.Entry<UUID, Stat>> list = new ArrayList<Map.Entry<UUID, Stat>>(this.data.entrySet());
        list.sort(Comparator.comparingDouble((Map.Entry<UUID, Stat> e) -> value(e.getValue(), by)).reversed());
        return list.subList(0, Math.min(limit, list.size()));
    }

    public static double value(Stat s, String by) {
        switch (by) {
            case "deaths": return s.deaths;
            case "kd": return s.kd();
            case "streak": return s.bestStreak;
            case "wins": return s.wins;
            case "losses": return s.losses;
            default: return s.kills;
        }
    }

    public void saveIfDirty() {
        if (!this.dirty) {
            return;
        }
        this.dirty = false;
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, Stat> e : this.data.entrySet()) {
            String path = "players." + e.getKey() + ".";
            Stat s = e.getValue();
            cfg.set(path + "name", s.name);
            cfg.set(path + "kills", s.kills);
            cfg.set(path + "deaths", s.deaths);
            cfg.set(path + "streak", s.streak);
            cfg.set(path + "best-streak", s.bestStreak);
            cfg.set(path + "wins", s.wins);
            cfg.set(path + "losses", s.losses);
        }
        try {
            cfg.save(this.file);
        }
        catch (IOException e) {
            this.plugin.getLogger().severe("stats.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
    }
}
