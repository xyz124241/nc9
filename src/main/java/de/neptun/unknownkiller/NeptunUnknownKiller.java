package de.neptun.unknownkiller;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.potion.PotionEffectType;

public final class NeptunUnknownKiller extends Module implements Listener {
   private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

   public NeptunUnknownKiller(NeptunCore host) {
      super(host, "unknownkiller");
   }

   @Override
   public String[] commands() {
      return new String[0];
   }

   @Override
   public String legacyFolder() {
      return "NeptunUnknownKiller";
   }

   @Override
   public void onEnable() {
      this.saveDefaultConfig();
      this.getServer().getPluginManager().registerEvents(this, this.host());
      this.getLogger().info("NeptunUnknownKiller enabled.");
   }

   @EventHandler
   public void onPlayerDeath(PlayerDeathEvent event) {
      Player victim = event.getEntity();
      if (!de.neptun.core.Features.enabled(victim.getWorld().getName(), "hidden-killer-name")) {
         return;
      }

      Player killer = victim.getKiller();
      if (killer != null) {
         if (this.getConfig().getBoolean("hide-killer-when-invisible", true)) {
            boolean invisible = killer.hasPotionEffect(PotionEffectType.INVISIBILITY);
            if (invisible) {
               String replacement = this.getConfig().getString("replacement", "&kUnknown&r");
               if (replacement == null || replacement.isBlank()) {
                  replacement = "Unknown";
               }

               String victimName = this.getConfig().getBoolean("hide-victim-name", false) ? "Unknown" : victim.getName();
               String formatted = this.getConfig().getString("pvp-message", "&8%victim% &7was eliminated by &8%killer%&7.");
               if (formatted == null || formatted.isBlank()) {
                  formatted = "&8%victim% &7was eliminated by &8%killer%&7.";
               }

               formatted = formatted.replace("%victim%", victimName).replace("%killer%", replacement);
               Component message = LEGACY.deserialize(formatted);
               event.deathMessage(message);
            }
         }
      }
   }
}
