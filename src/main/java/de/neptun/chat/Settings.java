package de.neptun.chat;

import org.bukkit.configuration.file.FileConfiguration;
import de.neptun.core.Module;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/** All settings. Read from any thread, changed through the menu and saved to config.yml. */
public class Settings {

    private final Module plugin;

    public volatile boolean spamEnabled;
    public volatile int maxRepeats;
    public volatile int cooldownSeconds;
    public volatile boolean wordsEnabled;
    public final List<String> words = new CopyOnWriteArrayList<>();

    public Settings(Module plugin) {
        this.plugin = plugin;
        load();
    }

    public synchronized void load() {
        plugin.reloadConfig();
        FileConfiguration c = plugin.getConfig();
        spamEnabled = c.getBoolean("spam.enabled", true);
        maxRepeats = Math.max(1, c.getInt("spam.max-repeats", 2));
        cooldownSeconds = Math.max(1, c.getInt("spam.cooldown-seconds", 120));
        wordsEnabled = c.getBoolean("blocked-words.enabled", true);
        words.clear();
        for (String w : c.getStringList("blocked-words.list")) {
            String n = clean(w);
            if (!n.isEmpty() && !words.contains(n)) {
                words.add(n);
            }
        }
    }

    public synchronized void save() {
        FileConfiguration c = plugin.getConfig();
        c.set("spam.enabled", spamEnabled);
        c.set("spam.max-repeats", maxRepeats);
        c.set("spam.cooldown-seconds", cooldownSeconds);
        c.set("blocked-words.enabled", wordsEnabled);
        c.set("blocked-words.list", List.copyOf(words));
        plugin.saveConfig();
    }

    /** Lowercase, punctuation becomes spaces, spaces are collapsed. */
    public static String clean(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}
