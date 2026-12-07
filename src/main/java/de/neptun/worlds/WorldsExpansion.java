package de.neptun.worlds;

import java.util.Locale;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class WorldsExpansion extends PlaceholderExpansion {
   private final WorldsPlugin plugin;

   WorldsExpansion(WorldsPlugin plugin) {
      this.plugin = plugin;
   }

   @NotNull
   public String getIdentifier() {
      return "nworlds";
   }

   @NotNull
   public String getAuthor() {
      return "Neptun";
   }

   @NotNull
   public String getVersion() {
      return this.plugin.host().getPluginMeta().getVersion();
   }

   public boolean persist() {
      return true;
   }

   public String onRequest(OfflinePlayer player, @NotNull String params) {
      if (player == null) {
         return "";
      } else {
         String[] a = params.toLowerCase(Locale.ROOT).split("_", 2);
         String key = a[0];
         String world;
         if (a.length == 2) {
            world = params.substring(params.indexOf(95) + 1);
         } else {
            if (player.getPlayer() == null) {
               return "0";
            }

            world = player.getPlayer().getWorld().getName();
         }

         if (key.equals("online")) {
            World w = Bukkit.getWorld(world);
            return String.valueOf(w == null ? 0 : w.getPlayers().size());
         } else {
            long kills = this.plugin.store().getStat(player.getUniqueId(), world, "kills");
            long deaths = this.plugin.store().getStat(player.getUniqueId(), world, "deaths");
            switch (key) {
               case "kills":
                  return String.valueOf(kills);
               case "deaths":
                  return String.valueOf(deaths);
               case "kd":
                  return String.format(Locale.ROOT, "%.2f", deaths == 0L ? kills : (double)kills / deaths);
               case "playtime":
                  long s = this.plugin.store().getStat(player.getUniqueId(), world, "playtime");
                  Player online = player.getPlayer();
                  if (online != null && online.getWorld().getName().equals(world)) {
                     s += this.plugin.pendingSeconds(player.getUniqueId());
                  }

                  return s / 3600L + "h " + s % 3600L / 60L + "m";
               default:
                  return null;
            }
         }
      }
   }
}
