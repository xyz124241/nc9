package de.neptun.pets;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

final class PetManager implements Listener {
   private final NeptunPets plugin;
   private final Set<UUID> pets = new LinkedHashSet<>();
   private int tickCounter;

   PetManager(NeptunPets plugin) {
      this.plugin = plugin;
   }

   void start() {
      for (World w : Bukkit.getWorlds()) {
         for (Entity e : w.getEntities()) {
            if (PetData.isPet(e)) {
               this.pets.add(e.getUniqueId());
            }
         }
      }

      Bukkit.getScheduler().runTaskTimer(this.plugin.host(), () -> this.tick(), 10L, 10L);
   }

   Entity spawn(Player p, Draft d) {
      Class<?> raw = d.type.getEntityClass();
      if (raw == null) {
         return null;
      } else {
         Class<? extends Entity> cls = (Class<? extends Entity>)raw;
         Vector dir = p.getLocation().getDirection().setY(0);
         if (dir.lengthSquared() < 1.0E-6) {
            dir = new Vector(1, 0, 0);
         }

         dir.normalize().multiply(2);
         Location loc = p.getLocation().add(dir);
         UUID owner = p.getUniqueId();
         Consumer<Entity> init = ent -> {
            PetData.write(ent, owner, d.flags);

            for (Entry<String, Object> vx : d.variants.entrySet()) {
               Variants.apply(ent, vx.getKey(), vx.getValue());
            }

            ent.setPersistent(true);
            if (ent instanceof LivingEntity lex) {
               lex.setRemoveWhenFarAway(false);
               lex.setCanPickupItems(false);
            }

            if (ent instanceof Ageable a) {
               if (d.babyTicks < 0) {
                  a.setAge(d.babyTicks);
               } else {
                  a.setAdult();
               }

               if ((d.flags & 256) == 0) {
                  a.setAgeLock(true);
               }
            }

            if (d.name != null) {
               ent.customName(d.name);
               ent.setCustomNameVisible(true);
            }
         };

         Entity e;
         try {
            e = loc.getWorld().spawn(loc, cls, init);
         } catch (Throwable var15) {
            this.plugin.getLogger().warning("Pet konnte nicht gespawnt werden: " + var15);
            return null;
         }

         if (e != null && e.isValid()) {
            this.applyFlags(e);
            if (e instanceof LivingEntity le) {
               for (Entry<PotionEffectType, int[]> fx : d.effects.entrySet()) {
                  int[] v = fx.getValue();
                  int ticks = v[1] < 0 ? -1 : v[1] * 20;
                  le.addPotionEffect(new PotionEffect(fx.getKey(), ticks, v[0], false, true, true));
               }
            }

            this.pets.add(e.getUniqueId());
            return e;
         } else {
            return null;
         }
      }
   }

   void applyFlags(Entity e) {
      if (e instanceof LivingEntity le) {
         le.setCollidable(PetData.has(e, 128));

         for (String name : new String[]{"movement_speed", "flying_speed"}) {
            Attribute attr = attribute(name);
            if (attr != null) {
               AttributeInstance ai = le.getAttribute(attr);
               if (ai != null) {
                  NamespacedKey k = new NamespacedKey(this.plugin.host(), "orig_" + name);
                  Double orig = (Double)e.getPersistentDataContainer().get(k, PersistentDataType.DOUBLE);
                  if (orig == null) {
                     orig = ai.getBaseValue();
                     e.getPersistentDataContainer().set(k, PersistentDataType.DOUBLE, orig);
                  }

                  ai.setBaseValue(PetData.has(e, 8) ? orig : 0.0);
               }
            }
         }
      }
   }

   private static Attribute attribute(String name) {
      Attribute a = (Attribute)Registry.ATTRIBUTE.get(NamespacedKey.minecraft(name));
      if (a == null) {
         a = (Attribute)Registry.ATTRIBUTE.get(NamespacedKey.minecraft("generic." + name));
      }

      return a;
   }

   void kill(Entity e) {
      this.pets.remove(e.getUniqueId());
      if (e instanceof LivingEntity le) {
         le.setHealth(0.0);
      }

      if (e.isValid()) {
         e.remove();
      }
   }

   private void tick() {
      this.tickCounter++;
      boolean opCheck = this.tickCounter % 2 == 0;

      for (UUID id : new ArrayList<>(this.pets)) {
         Entity e = Bukkit.getEntity(id);
         if (e != null && e.isValid()) {
            UUID ownerId = PetData.owner(e);
            if (ownerId == null) {
               this.pets.remove(id);
            } else {
               if (opCheck) {
                  OfflinePlayer op = Bukkit.getOfflinePlayer(ownerId);
                  if (!op.isOp()) {
                     this.kill(e);
                     continue;
                  }
               }

               Player owner = Bukkit.getPlayer(ownerId);
               if (owner != null && e instanceof Mob m) {
                  this.behave(m, owner);
               }
            }
         } else {
            this.pets.remove(id);
         }
      }
   }

   private void behave(Mob m, Player owner) {
      Location ol = owner.getLocation();
      Location pl = m.getLocation();
      boolean sameWorld = ol.getWorld() != null && ol.getWorld().equals(pl.getWorld());
      double d2 = sameWorld ? ol.distanceSquared(pl) : Double.MAX_VALUE;
      if (!PetData.has(m, 2) || sameWorld && !(d2 > 576.0)) {
         if (PetData.has(m, 1) && PetData.has(m, 8) && sameWorld && d2 > 9.0) {
            m.getPathfinder().moveTo(ol, 1.2);
         }

         if (PetData.has(m, 4)) {
            LivingEntity t = m.getTarget();
            if (t == null || !t.isValid() || owner.getUniqueId().equals(t.getUniqueId())) {
               m.setTarget(this.nearestOther(m, owner));
            }
         } else if (m.getTarget() instanceof Player) {
            m.setTarget(null);
         }
      } else {
         m.teleport(ol);
      }
   }

   private Player nearestOther(Mob m, Player owner) {
      Player best = null;
      double bestD = 256.0;

      for (Player p : m.getWorld().getPlayers()) {
         if (!p.getUniqueId().equals(owner.getUniqueId()) && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE)) {
            double d = p.getLocation().distanceSquared(m.getLocation());
            if (d < bestD) {
               bestD = d;
               best = p;
            }
         }
      }

      return best;
   }

   @EventHandler
   public void onLoad(EntitiesLoadEvent e) {
      for (Entity en : e.getEntities()) {
         if (PetData.isPet(en)) {
            UUID owner = PetData.owner(en);
            if (owner != null && Bukkit.getOfflinePlayer(owner).isOp()) {
               this.pets.add(en.getUniqueId());
            } else {
               Bukkit.getScheduler().runTask(this.plugin.host(), () -> this.kill(en));
            }
         }
      }
   }

   @EventHandler
   public void onUnload(EntitiesUnloadEvent e) {
      for (Entity en : e.getEntities()) {
         this.pets.remove(en.getUniqueId());
      }
   }

   @EventHandler
   public void onDeath(EntityDeathEvent e) {
      if (PetData.isPet(e.getEntity())) {
         e.getDrops().clear();
         e.setDroppedExp(0);
         this.pets.remove(e.getEntity().getUniqueId());
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onDamage(EntityDamageByEntityEvent e) {
      Entity victim = e.getEntity();
      if (PetData.isPet(victim)) {
         Entity damager = e.getDamager();
         if (damager instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) {
            damager = shooter;
         }

         if (damager instanceof Player p && !p.getUniqueId().equals(PetData.owner(victim)) && !PetData.has(victim, 64)) {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler
   public void onTarget(EntityTargetLivingEntityEvent e) {
      if (PetData.isPet(e.getEntity()) && e.getTarget() instanceof Player p) {
         if (p.getUniqueId().equals(PetData.owner(e.getEntity())) || !PetData.has(e.getEntity(), 4)) {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler
   public void onLeash(PlayerLeashEntityEvent e) {
      if (PetData.isPet(e.getEntity()) && !PetData.has(e.getEntity(), 16)) {
         e.setCancelled(true);
      }
   }

   @EventHandler
   public void onInteract(PlayerInteractEntityEvent e) {
      Entity target = e.getRightClicked();
      if (PetData.isPet(target)) {
         Player p = e.getPlayer();
         ItemStack hand = p.getInventory().getItem(e.getHand());
         if (hand != null && !hand.getType().isAir()) {
            boolean isOwner = p.getUniqueId().equals(PetData.owner(target));
            if (hand.getType() == Material.LEAD) {
               if (!PetData.has(target, 16)) {
                  e.setCancelled(true);
               } else {
                  if (target instanceof Mob m && !m.isLeashed()) {
                     e.setCancelled(true);
                     m.setLeashHolder(p);
                     if (p.getGameMode() != GameMode.CREATIVE) {
                        hand.setAmount(hand.getAmount() - 1);
                     }
                  }
               }
            } else {
               if (!isOwner && !PetData.has(target, 32)) {
                  e.setCancelled(true);
               }
            }
         }
      }
   }
}
