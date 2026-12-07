package de.neptun.clans;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public final class ClanListener implements Listener {
   private final ClansPlugin plugin;

   public ClanListener(ClansPlugin plugin) {
      this.plugin = plugin;
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Player p = e.getPlayer();
      Clan c = this.plugin.manager().get(p.getUniqueId());
      if (c != null) {
         c.names.put(p.getUniqueId(), p.getName());
         if (c.owner.equals(p.getUniqueId())) {
            c.limit = this.plugin.manager().computeLimit(p);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onChat(AsyncChatEvent e) {
      if (this.plugin.getConfig().getBoolean("chat-tag", true)) {
         Clan c = this.plugin.manager().get(e.getPlayer().getUniqueId());
         if (c != null) {
            ChatRenderer prev = e.renderer();
            Component tag = ClanText.component(c.tag);
            e.renderer(
               (source, name, msg, viewer) -> ((TextComponent)((TextComponent)Component.empty().append(tag)).append(Component.space()))
                  .append(prev.render(source, name, msg, viewer))
            );
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageByEntityEvent e) {
      if (e.getEntity() instanceof Player victim) {
         Player var9 = null;
         Entity d = e.getDamager();
         if (d instanceof Player pd) {
            var9 = pd;
         } else if (d instanceof Projectile proj && proj.getShooter() instanceof Player ps) {
            var9 = ps;
         }

         if (var9 != null && !var9.equals(victim)) {
            Clan a = this.plugin.manager().get(var9.getUniqueId());
            if (a != null && a == this.plugin.manager().get(victim.getUniqueId()) && !a.friendlyFire) {
               e.setCancelled(true);
            }
         }
      }
   }
}
