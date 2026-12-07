package de.neptun.pets;

import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

final class PushListener implements Listener {
   PushListener() {
   }

   @EventHandler
   public void onPush(EntityPushedByEntityAttackEvent e) {
      if (PetData.isPet(e.getEntity()) && !PetData.has(e.getEntity(), 128)) {
         e.setCancelled(true);
      }
   }
}
