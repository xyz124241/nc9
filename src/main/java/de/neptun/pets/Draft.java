package de.neptun.pets;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.EntityType;
import org.bukkit.potion.PotionEffectType;

final class Draft {
   String query = "";
   int listPage;
   List<Menus.Entry> shown = new ArrayList<>();
   EntityType type;
   Draft.Tab tab = Draft.Tab.VARIANT;
   String activeProp;
   final Map<String, Object> variants = new LinkedHashMap<>();
   final Map<PotionEffectType, int[]> effects = new LinkedHashMap<>();
   PotionEffectType focus;
   int effPage;
   int flags = 411;
   int babyTicks;
   Component name;

   Draft() {
   }

   void select(EntityType t) {
      this.type = t;
      this.tab = Draft.Tab.VARIANT;
      this.activeProp = null;
      this.variants.clear();
      this.effects.clear();
      this.focus = null;
      this.effPage = 0;
      this.flags = 411;
      this.babyTicks = 0;
      this.name = null;
   }

   static enum Tab {
      VARIANT,
      EFFECTS,
      SETTINGS;

      private Tab() {
      }
   }
}
