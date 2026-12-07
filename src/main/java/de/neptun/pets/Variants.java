package de.neptun.pets;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Keyed;
import org.bukkit.entity.Entity;

final class Variants {
   private static final Set<String> BASE = Set.of(
      "Entity",
      "LivingEntity",
      "Mob",
      "Ageable",
      "Breedable",
      "Damageable",
      "Attributable",
      "Tameable",
      "Animals",
      "Creature",
      "Sittable",
      "Steerable",
      "Lootable",
      "Vehicle",
      "Boss",
      "Raider",
      "Monster",
      "Spellcaster",
      "Golem",
      "Enemy",
      "AbstractVillager",
      "Fish",
      "WaterMob",
      "Flying"
   );
   private static final Set<String> BAD_PARAM = Set.of(
      "Pose",
      "Spell",
      "State",
      "Phase",
      "Material",
      "EntityType",
      "Color",
      "Location",
      "Vector",
      "GameMode",
      "EquipmentSlot",
      "Difficulty",
      "Sound",
      "Biome",
      "Particle",
      "Attribute",
      "Block",
      "BlockData",
      "World"
   );
   private static final Map<Class<?>, List<Variants.Prop>> CACHE = new HashMap<>();

   private Variants() {
   }

   static synchronized List<Variants.Prop> props(Class<?> entityClass) {
      return entityClass == null ? List.of() : CACHE.computeIfAbsent(entityClass, Variants::discover);
   }

   private static List<Variants.Prop> discover(Class<?> ec) {
      Map<String, Variants.Prop> out = new LinkedHashMap<>();

      for (Method m : ec.getMethods()) {
         String mn = m.getName();
         if (m.getParameterCount() == 1 && mn.startsWith("set") && mn.length() >= 4) {
            Class<?> owner = m.getDeclaringClass();
            if (owner.getName().startsWith("org.bukkit.entity.") && !BASE.contains(owner.getSimpleName())) {
               Class<?> pt = m.getParameterTypes()[0];
               if (!pt.isPrimitive() && pt.getName().startsWith("org.bukkit.") && !BAD_PARAM.contains(pt.getSimpleName())) {
                  List<Object> vals = valuesOf(pt);
                  if (vals.size() >= 2) {
                     String n = Character.toLowerCase(mn.charAt(3)) + mn.substring(4);
                     out.putIfAbsent(n, new Variants.Prop(n, m, vals));
                  }
               }
            }
         }
      }

      return List.copyOf(out.values());
   }

   private static List<Object> valuesOf(Class<?> t) {
      List<Object> l = new ArrayList<>();
      if (t.isEnum()) {
         l.addAll(Arrays.asList(t.getEnumConstants()));
         return l;
      } else {
         for (Field f : t.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) && t.isAssignableFrom(f.getType())) {
               try {
                  Object v = f.get(null);
                  if (v != null && !l.contains(v)) {
                     l.add(v);
                  }
               } catch (Throwable var7) {
               }
            }
         }

         return l;
      }
   }

   static String name(Object v) {
      if (v instanceof Enum<?> e) {
         return e.name().toLowerCase(Locale.ROOT);
      } else {
         if (v instanceof Keyed k) {
            try {
               String s = k.getKey().toString();
               return s.startsWith("minecraft:") ? s.substring(10) : s;
            } catch (Throwable var3) {
            }
         }

         return String.valueOf(v).toLowerCase(Locale.ROOT);
      }
   }

   static void apply(Entity e, String prop, Object value) {
      for (Variants.Prop p : props(e.getType().getEntityClass())) {
         if (p.name().equals(prop)) {
            try {
               p.setter().invoke(e, value);
            } catch (Throwable var6) {
            }
         }
      }
   }

   record Prop(String name, Method setter, List<Object> values) {
   }
}
