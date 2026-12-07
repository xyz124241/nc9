package de.neptun.book;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.Plugin;

/** Fragt das Access-Modul, ob ein Feature in der Kategorie einer Welt aktiv ist. */
public final class Features {

    private Features() {
    }

    public static boolean enabled(String world, String feature) {
        Plugin host = Bukkit.getPluginManager().getPlugin("NeptunCore");
        if (!(host instanceof NeptunCore core) || !host.isEnabled()) {
            return true;
        }
        Module access = core.module("access");
        if (access == null) {
            return true;
        }
        FileConfiguration c = access.getConfig();
        String category = "default";
        ConfigurationSection cats = c.getConfigurationSection("categories");
        if (cats != null) {
            for (String k : cats.getKeys(false)) {
                if (c.getStringList("categories." + k + ".worlds").contains(world)) {
                    category = k;
                    break;
                }
            }
        }
        return !c.getStringList("categories." + category + ".disabled-features").contains(feature);
    }
}
