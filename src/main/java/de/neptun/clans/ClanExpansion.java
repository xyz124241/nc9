package de.neptun.clans;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

public final class ClanExpansion extends PlaceholderExpansion {
   private final ClansPlugin plugin;

   public ClanExpansion(ClansPlugin plugin) {
      this.plugin = plugin;
   }

   @NotNull
   public String getIdentifier() {
      return "clan";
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
         Clan c = this.plugin.manager().get(player.getUniqueId());
         if (c == null) {
            return "";
         } else {
            String var4 = params.toLowerCase();

            return switch (var4) {
               case "tag" -> c.legacyTag + "\u00a7r ";
               case "name" -> c.name;
               case "rank" -> c.rank(player.getUniqueId()).display;
               case "members" -> c.members.size() + "/" + c.limit;
               default -> null;
            };
         }
      }
   }
}
