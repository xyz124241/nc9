package de.neptun.crates;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

import java.util.Locale;

/**
 * PlaceholderAPI: %ncrates_keys_&lt;crate&gt;% virtual keys, %ncrates_keys_total%, %ncrates_rewards_&lt;crate&gt;%.
 */
public class CratesExpansion extends PlaceholderExpansion {

    private final NeptunCrates plugin;

    public CratesExpansion(NeptunCrates plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "ncrates";
    }

    @Override
    public String getAuthor() {
        return "Neptun";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        String p = params.toLowerCase(Locale.ROOT);
        if (p.startsWith("keys_")) {
            if (player == null) {
                return "0";
            }
            String rest = p.substring(5);
            if (rest.equals("total")) {
                return String.valueOf(plugin.crates().virtualKeys().total(player.getUniqueId()));
            }
            return String.valueOf(plugin.crates().virtualKeys().get(player.getUniqueId(), rest));
        }
        if (p.startsWith("rewards_")) {
            Crate c = plugin.crates().all().get(p.substring(8));
            return c == null ? "0" : String.valueOf(c.rewards.size());
        }
        return null;
    }
}
