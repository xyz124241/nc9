package de.neptun.koth;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

public class KothExpansion extends PlaceholderExpansion {
   private final KothPlugin plugin;

   public KothExpansion(KothPlugin var1) {
      this.plugin = var1;
   }

   public String getIdentifier() {
      return "koth";
   }

   public String getAuthor() {
      return "Neptun";
   }

   public String getVersion() {
      return "1.0.0";
   }

   public boolean persist() {
      return true;
   }

   public String onRequest(OfflinePlayer var1, String var2) {
      return this.plugin.koths().placeholder(var2);
   }
}
