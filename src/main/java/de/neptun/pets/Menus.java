package de.neptun.pets;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffectType;

final class Menus implements Listener {
   static final List<Menus.Setting> SETTINGS = List.of(
      new Menus.Setting(1, "Folgt dir", "L\u00e4uft dir wie ein Hund hinterher."),
      new Menus.Setting(2, "Teleportiert sich", "Teleportiert sich zu dir, wenn es zu weit weg ist."),
      new Menus.Setting(4, "Greift Spieler an", "Greift andere Spieler in der N\u00e4he an. Aus = friedlich."),
      new Menus.Setting(8, "Kann sich bewegen", "Aus = bleibt wie festgewurzelt stehen."),
      new Menus.Setting(16, "Leine erlaubt", "Kann mit einer Leine gef\u00fchrt werden."),
      new Menus.Setting(32, "Andere d\u00fcrfen f\u00fcttern", "Andere Spieler k\u00f6nnen es mit Items f\u00fcttern."),
      new Menus.Setting(64, "Andere d\u00fcrfen schlagen", "Andere Spieler k\u00f6nnen es verletzen."),
      new Menus.Setting(128, "Kann geschubst werden", "Kollision und R\u00fccksto\u00df durch andere.")
   );
   private static final int[] SETTING_SLOTS = new int[]{19, 21, 23, 25, 28, 30, 32, 34};
   private static final int GROW_SLOT = 40;
   private static final Menus.Setting GROW_SETTING = new Menus.Setting(256, "Kann \u00e4lter werden", "Aus = Alter eingefroren (Baby bleibt Baby).");
   private static final String AGE = "__age";
   private static final int[] AGE_TICKS = new int[]{0, -24000, -6000, -72000};
   private static final String[] AGE_NAMES = new String[]{
      "Erwachsen", "Baby (w\u00e4chst in 20 min)", "Baby (w\u00e4chst in 5 min)", "Baby (w\u00e4chst in 60 min)"
   };
   private static final int GRID_EFFECT = 27;
   private final NeptunPets plugin;
   private final Map<UUID, Draft> drafts = new HashMap<>();
   private final Set<UUID> searching = new HashSet<>();
   private static List<EntityType> mobCache;
   private static List<PotionEffectType> effectCache;

   Menus(NeptunPets plugin) {
      this.plugin = plugin;
   }

   static synchronized List<EntityType> mobTypes() {
      if (mobCache == null) {
         List<EntityType> l = new ArrayList<>();

         for (EntityType t : EntityType.values()) {
            if (t != EntityType.UNKNOWN && t != EntityType.PLAYER && t != EntityType.ARMOR_STAND) {
               Class<?> c = t.getEntityClass();
               if (c != null && t.isSpawnable() && LivingEntity.class.isAssignableFrom(c)) {
                  l.add(t);
               }
            }
         }

         l.sort(Comparator.comparing(Enum::name));
         mobCache = l;
      }

      return mobCache;
   }

   static synchronized List<PotionEffectType> effects() {
      if (effectCache == null) {
         List<PotionEffectType> l = new ArrayList<>();
         Object reg = null;

         for (String fn : new String[]{"EFFECT", "POTION_EFFECT_TYPE"}) {
            try {
               reg = Registry.class.getField(fn).get(null);
               if (reg != null) {
                  break;
               }
            } catch (Throwable var7) {
            }
         }

         if (reg instanceof Iterable) {
            for (Object o : (Iterable)reg) {
               if (o instanceof PotionEffectType t) {
                  l.add(t);
               }
            }
         }

         if (l.isEmpty()) {
            for (PotionEffectType t : PotionEffectType.values()) {
               l.add(t);
            }
         }

         l.sort(Comparator.comparing(tx -> tx.getKey().getKey()));
         effectCache = l;
      }

      return effectCache;
   }

   static String mobText(EntityType t) {
      return (t.getKey().getKey() + " " + t.name()).toLowerCase(Locale.ROOT).replace('_', ' ');
   }

   static List<Menus.Entry> entries(String query) {
      String q = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
      String[] tokens = q.isEmpty() ? new String[0] : q.split("\\s+");
      List<Menus.Entry> out = new ArrayList<>();

      for (EntityType t : mobTypes()) {
         String mt = mobText(t);
         if (containsAll(mt, tokens)) {
            out.add(new Menus.Entry(t, null, null));
         } else if (tokens.length != 0) {
            for (Variants.Prop p : Variants.props(t.getEntityClass())) {
               for (Object v : p.values()) {
                  String text = mt + " " + p.name().toLowerCase(Locale.ROOT) + " " + Variants.name(v);
                  if (containsAll(text, tokens)) {
                     out.add(new Menus.Entry(t, p.name(), v));
                  }
               }
            }
         }
      }

      return out;
   }

   private static boolean containsAll(String text, String[] tokens) {
      for (String t : tokens) {
         if (!text.contains(t)) {
            return false;
         }
      }

      return true;
   }

   static Component txt(String s, NamedTextColor c) {
      return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
   }

   static List<Component> lore(String... lines) {
      List<Component> l = new ArrayList<>();

      for (String s : lines) {
         l.add(txt(s, NamedTextColor.GRAY));
      }

      return l;
   }

   static ItemStack item(Material m, Component name, List<Component> lore, boolean glow) {
      ItemStack it = new ItemStack(m);
      ItemMeta meta = it.getItemMeta();
      meta.displayName(name.decoration(TextDecoration.ITALIC, false));
      if (lore != null && !lore.isEmpty()) {
         List<Component> l = new ArrayList<>();

         for (Component c : lore) {
            l.add(c.decoration(TextDecoration.ITALIC, false));
         }

         meta.lore(l);
      }

      if (glow) {
         meta.setEnchantmentGlintOverride(true);
      }

      meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP});
      it.setItemMeta(meta);
      return it;
   }

   static String pretty(String s) {
      String spaced = s.replaceAll("([a-z])([A-Z])", "$1 $2").replace('_', ' ').toLowerCase(Locale.ROOT);
      StringBuilder sb = new StringBuilder();

      for (String w : spaced.split(" ")) {
         if (!w.isEmpty()) {
            if (sb.length() > 0) {
               sb.append(' ');
            }

            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
         }
      }

      return sb.toString();
   }

   static Material egg(EntityType t) {
      Material m = Material.matchMaterial(t.name() + "_SPAWN_EGG");
      return m != null ? m : Material.NAME_TAG;
   }

   static Component mobName(EntityType t) {
      return Component.translatable(t.translationKey());
   }

   private static Material valueIcon(Object v) {
      if (v instanceof DyeColor dc) {
         Material m = Material.matchMaterial(dc.name() + "_WOOL");
         if (m != null) {
            return m;
         }
      }

      return Material.PAPER;
   }

   private static ItemStack pane() {
      return item(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), null, false);
   }

   Draft draft(Player p) {
      return this.drafts.computeIfAbsent(p.getUniqueId(), k -> new Draft());
   }

   void search(Player p, String query) {
      List<Menus.Entry> found = entries(query);
      if (found.size() == 1) {
         this.select(p, found.get(0));
         this.openEditor(p);
      } else {
         this.openList(p, query);
      }
   }

   private void select(Player p, Menus.Entry en) {
      Draft d = this.draft(p);
      d.select(en.type());
      if (en.prop() != null) {
         d.variants.put(en.prop(), en.value());
         d.activeProp = en.prop();
      }
   }

   void openList(Player p, String query) {
      Draft d = this.draft(p);
      d.query = query == null ? "" : query;
      d.listPage = 0;
      this.renderList(p);
   }

   private void renderList(Player p) {
      Draft d = this.draft(p);
      List<Menus.Entry> all = entries(d.query);
      int pages = Math.max(1, (all.size() + 44) / 45);
      d.listPage = Math.max(0, Math.min(d.listPage, pages - 1));
      d.shown = new ArrayList<>();
      Menus.Gui g = new Menus.Gui(Menus.Gui.Kind.LIST);
      String title = "Neptun Pets" + (d.query.isBlank() ? "" : " \u00b7 " + d.query);
      Inventory inv = Bukkit.createInventory(g, 54, Component.text(title));
      g.inv = inv;

      for (int i = 0; i < 45; i++) {
         int idx = d.listPage * 45 + i;
         if (idx >= all.size()) {
            break;
         }

         Menus.Entry en = all.get(idx);
         d.shown.add(en);
         Component name = mobName(en.type()).color(NamedTextColor.WHITE);
         List<Component> lore = new ArrayList<>();
         if (en.prop() != null) {
            lore.add(txt(pretty(en.prop()) + ": " + Variants.name(en.value()), NamedTextColor.AQUA));
         }

         lore.add(txt("Klick: ausw\u00e4hlen", NamedTextColor.GRAY));
         inv.setItem(i, item(egg(en.type()), name, lore, false));
      }

      for (int i = 45; i < 54; i++) {
         inv.setItem(i, pane());
      }

      if (d.listPage > 0) {
         inv.setItem(45, item(Material.ARROW, txt("Vorherige Seite", NamedTextColor.YELLOW), null, false));
      }

      inv.setItem(46, item(Material.PAPER, txt("Seite " + (d.listPage + 1) + "/" + pages, NamedTextColor.WHITE), lore(all.size() + " Treffer"), false));
      inv.setItem(
         47,
         item(
            Material.COMPASS,
            txt("Suchen", NamedTextColor.GREEN),
            lore("Mob oder Variante, z. B.", "\"blue axolotl\" oder \"tabby\".", "Auch per /np blue axolotl"),
            false
         )
      );
      if (!d.query.isBlank()) {
         inv.setItem(48, item(Material.BARRIER, txt("Suche l\u00f6schen", NamedTextColor.RED), null, false));
      }

      inv.setItem(49, item(Material.RED_DYE, txt("Schlie\u00dfen", NamedTextColor.RED), null, false));
      if (d.listPage < pages - 1) {
         inv.setItem(53, item(Material.ARROW, txt("N\u00e4chste Seite", NamedTextColor.YELLOW), null, false));
      }

      p.openInventory(inv);
   }

   private void clickList(Player p, Draft d, int slot) {
      if (slot < 45) {
         if (slot < d.shown.size()) {
            this.select(p, d.shown.get(slot));
            this.openEditor(p);
         }
      } else {
         switch (slot) {
            case 45:
               d.listPage--;
               this.renderList(p);
            case 46:
            case 50:
            case 51:
            case 52:
            default:
               break;
            case 47:
               p.closeInventory();
               this.searching.add(p.getUniqueId());
               p.sendMessage(
                  Component.text("Schreibe den Suchbegriff in den Chat ", NamedTextColor.GREEN)
                     .append(Component.text("(abbrechen = abbrechen)", NamedTextColor.GRAY))
               );
               break;
            case 48:
               this.openList(p, "");
               break;
            case 49:
               p.closeInventory();
               break;
            case 53:
               d.listPage++;
               this.renderList(p);
         }
      }
   }

   @EventHandler
   public void onChat(AsyncChatEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      if (this.searching.remove(id)) {
         e.setCancelled(true);
         String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
         Player p = e.getPlayer();
         Bukkit.getScheduler().runTask(this.plugin.host(), () -> {
            if (text.equalsIgnoreCase("abbrechen")) {
               this.renderList(p);
            } else {
               this.openList(p, text);
            }
         });
      }
   }

   void openEditor(Player p) {
      Draft d = this.drafts.get(p.getUniqueId());
      if (d != null && d.type != null) {
         Menus.Gui g = new Menus.Gui(Menus.Gui.Kind.EDITOR);
         Inventory inv = Bukkit.createInventory(g, 54, Component.text("Pet: ").append(mobName(d.type)));
         g.inv = inv;

         for (int i = 0; i < 54; i++) {
            inv.setItem(i, pane());
         }

         inv.setItem(1, item(egg(d.type), txt("Variante", NamedTextColor.GOLD), lore("Farbe, Typ, Muster ..."), d.tab == Draft.Tab.VARIANT));
         inv.setItem(
            3, item(Material.BREWING_STAND, txt("Effekte", NamedTextColor.LIGHT_PURPLE), lore("Trankeffekte, St\u00e4rke, Dauer"), d.tab == Draft.Tab.EFFECTS)
         );
         inv.setItem(5, item(Material.COMPARATOR, txt("Einstellungen", NamedTextColor.AQUA), lore("Folgen, Angriff, Leine ..."), d.tab == Draft.Tab.SETTINGS));
         List<Component> nameLore = new ArrayList<>();
         nameLore.add(txt(d.name == null ? "Aktuell: kein Name" : "Name gesetzt", NamedTextColor.GRAY));
         if (d.name != null) {
            nameLore.add(((TextComponent)Component.empty().decoration(TextDecoration.ITALIC, false)).append(d.name));
            nameLore.add(txt("Rechtsklick: Name entfernen", NamedTextColor.DARK_GRAY));
         }

         nameLore.add(txt("Klick: Amboss \u00f6ffnen (MiniMessage)", NamedTextColor.GRAY));
         inv.setItem(7, item(Material.NAME_TAG, txt("Name", NamedTextColor.YELLOW), nameLore, d.name != null));
         inv.setItem(45, item(Material.ARROW, txt("Zur\u00fcck zur Liste", NamedTextColor.YELLOW), null, false));
         inv.setItem(49, item(Material.LIME_CONCRETE, txt("Pet spawnen", NamedTextColor.GREEN), lore("Spawnt das Pet vor dir."), true));
         inv.setItem(53, item(Material.RED_DYE, txt("Schlie\u00dfen", NamedTextColor.RED), null, false));
         switch (d.tab) {
            case VARIANT:
               this.renderVariant(inv, d);
               break;
            case EFFECTS:
               this.renderEffects(inv, d);
               break;
            case SETTINGS:
               this.renderSettings(inv, d);
         }

         p.openInventory(inv);
      } else {
         this.openList(p, "");
      }
   }

   private static boolean ageable(Draft d) {
      Class<?> c = d.type.getEntityClass();
      return c != null && Ageable.class.isAssignableFrom(c);
   }

   private static String ageName(int ticks) {
      for (int i = 0; i < AGE_TICKS.length; i++) {
         if (AGE_TICKS[i] == ticks) {
            return AGE_NAMES[i];
         }
      }

      return AGE_NAMES[0];
   }

   private static List<String> variantRows(Draft d) {
      List<String> rows = new ArrayList<>();

      for (Variants.Prop pr : Variants.props(d.type.getEntityClass())) {
         rows.add(pr.name());
      }

      if (ageable(d)) {
         rows.add("__age");
      }

      return rows;
   }

   private void renderVariant(Inventory inv, Draft d) {
      List<String> rows = variantRows(d);
      if (rows.isEmpty()) {
         inv.setItem(22, item(Material.BARRIER, txt("Keine Varianten", NamedTextColor.RED), lore("Dieser Mob hat keine einstellbaren", "Varianten."), false));
      } else {
         if (d.activeProp == null || !rows.contains(d.activeProp)) {
            d.activeProp = rows.get(0);
         }

         for (int i = 0; i < Math.min(rows.size(), 9); i++) {
            String r = rows.get(i);
            boolean on = r.equals(d.activeProp);
            boolean age = r.equals("__age");
            String cur;
            if (age) {
               cur = ageName(d.babyTicks);
            } else {
               Object v = d.variants.get(r);
               cur = v == null ? "zuf\u00e4llig" : Variants.name(v);
            }

            inv.setItem(
               9 + i,
               item(
                  age ? Material.WHEAT : Material.BOOK,
                  txt(age ? "Alter" : pretty(r), on ? NamedTextColor.GREEN : NamedTextColor.WHITE),
                  lore("Aktuell: " + cur, "Klick: bearbeiten"),
                  on
               )
            );
         }

         if ("__age".equals(d.activeProp)) {
            for (int k = 0; k < AGE_TICKS.length; k++) {
               boolean sel = AGE_TICKS[k] == d.babyTicks;
               inv.setItem(
                  18 + k,
                  item(
                     k == 0 ? Material.WHEAT : Material.EGG,
                     txt(AGE_NAMES[k], sel ? NamedTextColor.GREEN : NamedTextColor.WHITE),
                     sel ? lore("Ausgew\u00e4hlt") : lore("Klick: ausw\u00e4hlen"),
                     sel
                  )
               );
            }
         } else {
            Variants.Prop ap = null;

            for (Variants.Prop pr : Variants.props(d.type.getEntityClass())) {
               if (pr.name().equals(d.activeProp)) {
                  ap = pr;
               }
            }

            if (ap != null) {
               Object selected = d.variants.get(ap.name());

               for (int j = 0; j < Math.min(ap.values().size(), 27); j++) {
                  Object v = ap.values().get(j);
                  boolean sel = v.equals(selected);
                  inv.setItem(
                     18 + j,
                     item(
                        valueIcon(v),
                        txt(pretty(Variants.name(v)), sel ? NamedTextColor.GREEN : NamedTextColor.WHITE),
                        sel ? lore("Ausgew\u00e4hlt", "Nochmal klicken = zuf\u00e4llig") : lore("Klick: ausw\u00e4hlen"),
                        sel
                     )
                  );
               }
            }
         }
      }
   }

   private void renderEffects(Inventory inv, Draft d) {
      List<PotionEffectType> all = effects();
      int pages = Math.max(1, (all.size() + 27 - 1) / 27);
      d.effPage = Math.max(0, Math.min(d.effPage, pages - 1));

      for (int i = 0; i < 27; i++) {
         int idx = d.effPage * 27 + i;
         if (idx >= all.size()) {
            break;
         }

         PotionEffectType t = all.get(idx);
         int[] v = d.effects.get(t);
         ItemStack it = new ItemStack(Material.POTION);
         ItemMeta meta = it.getItemMeta();
         meta.displayName(
            ((TranslatableComponent)Component.translatable(t.translationKey()).color(v != null ? NamedTextColor.GREEN : NamedTextColor.WHITE))
               .decoration(TextDecoration.ITALIC, false)
         );
         List<Component> l = new ArrayList<>();
         if (v != null) {
            l.add(txt("Aktiv: Stufe " + (v[0] + 1) + ", " + durationText(v[1]), NamedTextColor.GREEN));
            l.add(txt("Linksklick: entfernen", NamedTextColor.GRAY));
            l.add(txt("Rechtsklick: bearbeiten", NamedTextColor.GRAY));
         } else {
            l.add(txt("Linksklick: hinzuf\u00fcgen", NamedTextColor.GRAY));
         }

         meta.lore(l);
         if (meta instanceof PotionMeta pm) {
            try {
               pm.setColor(t.getColor());
            } catch (Throwable var14) {
            }
         }

         meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ATTRIBUTES});
         if (t.equals(d.focus)) {
            meta.setEnchantmentGlintOverride(true);
         }

         it.setItemMeta(meta);
         inv.setItem(9 + i, it);
      }

      int[] f = d.focus == null ? null : d.effects.get(d.focus);
      inv.setItem(36, item(Material.RED_CONCRETE, txt("St\u00e4rke \u2212", NamedTextColor.RED), lore("Klick: \u22121"), false));
      List<Component> info = new ArrayList<>();
      if (f == null) {
         info.add(txt("W\u00e4hle einen Effekt,", NamedTextColor.GRAY));
         info.add(txt("um St\u00e4rke und Dauer zu \u00e4ndern.", NamedTextColor.GRAY));
      } else {
         info.add(txt("Stufe " + (f[0] + 1), NamedTextColor.WHITE));
         info.add(txt("Dauer: " + durationText(f[1]), NamedTextColor.WHITE));
      }

      inv.setItem(
         37,
         item(
            Material.PAPER,
            d.focus == null
               ? txt("Kein Effekt gew\u00e4hlt", NamedTextColor.GRAY)
               : Component.translatable(d.focus.translationKey()).color(NamedTextColor.GOLD),
            info,
            false
         )
      );
      inv.setItem(38, item(Material.LIME_CONCRETE, txt("St\u00e4rke +", NamedTextColor.GREEN), lore("Klick: +1"), false));
      inv.setItem(39, item(Material.RED_CONCRETE, txt("Dauer \u2212", NamedTextColor.RED), lore("Links: \u221210 s", "Rechts: \u221260 s"), false));
      inv.setItem(40, item(Material.LIME_CONCRETE, txt("Dauer +", NamedTextColor.GREEN), lore("Links: +10 s", "Rechts: +60 s"), false));
      inv.setItem(41, item(Material.CLOCK, txt("Unendlich an/aus", NamedTextColor.AQUA), null, f != null && f[1] < 0));
      inv.setItem(44, item(Material.BARRIER, txt("Alle Effekte entfernen", NamedTextColor.RED), null, false));
      if (d.effPage > 0) {
         inv.setItem(47, item(Material.ARROW, txt("Vorherige Seite", NamedTextColor.YELLOW), null, false));
      }

      if (d.effPage < pages - 1) {
         inv.setItem(51, item(Material.ARROW, txt("N\u00e4chste Seite", NamedTextColor.YELLOW), null, false));
      }
   }

   private static String durationText(int sec) {
      if (sec < 0) {
         return "unendlich";
      } else {
         return sec >= 60 ? sec / 60 + " min " + sec % 60 + " s" : sec + " s";
      }
   }

   private void renderSettings(Inventory inv, Draft d) {
      for (int i = 0; i < SETTINGS.size(); i++) {
         Menus.Setting s = SETTINGS.get(i);
         boolean on = (d.flags & s.flag()) != 0;
         inv.setItem(
            SETTING_SLOTS[i],
            item(
               on ? Material.LIME_DYE : Material.GRAY_DYE,
               txt(s.name(), on ? NamedTextColor.GREEN : NamedTextColor.RED),
               lore(s.desc(), on ? "Status: an" : "Status: aus", "Klick: umschalten"),
               on
            )
         );
      }

      if (ageable(d)) {
         boolean on = (d.flags & 256) != 0;
         inv.setItem(
            40,
            item(
               on ? Material.LIME_DYE : Material.GRAY_DYE,
               txt(GROW_SETTING.name(), on ? NamedTextColor.GREEN : NamedTextColor.RED),
               lore(GROW_SETTING.desc(), on ? "Status: an" : "Status: aus", "Klick: umschalten"),
               on
            )
         );
      }
   }

   private void clickEditor(Player p, Draft d, int slot, ClickType click) {
      switch (slot) {
         case 1:
            d.tab = Draft.Tab.VARIANT;
            this.openEditor(p);
            return;
         case 3:
            d.tab = Draft.Tab.EFFECTS;
            this.openEditor(p);
            return;
         case 5:
            d.tab = Draft.Tab.SETTINGS;
            this.openEditor(p);
            return;
         case 7:
            if (click.isRightClick()) {
               d.name = null;
               this.openEditor(p);
            } else {
               Bukkit.getScheduler().runTask(this.plugin.host(), () -> this.plugin.anvil().open(p, c -> {
                  d.name = c;
                  this.openEditor(p);
               }, () -> this.openEditor(p)));
            }

            return;
         case 45:
            this.openList(p, d.query);
            return;
         case 49:
            this.spawn(p, d);
            return;
         case 53:
            p.closeInventory();
            return;
         default:
            switch (d.tab) {
               case VARIANT:
                  this.clickVariant(p, d, slot);
                  break;
               case EFFECTS:
                  this.clickEffects(p, d, slot, click);
                  break;
               case SETTINGS:
                  this.clickSettings(p, d, slot);
            }
      }
   }

   private void clickVariant(Player p, Draft d, int slot) {
      List<String> rows = variantRows(d);
      if (!rows.isEmpty()) {
         if (slot >= 9 && slot <= 17) {
            int i = slot - 9;
            if (i < rows.size()) {
               d.activeProp = rows.get(i);
               this.openEditor(p);
            }
         } else if (slot >= 18 && slot <= 44) {
            int j = slot - 18;
            if ("__age".equals(d.activeProp)) {
               if (j < AGE_TICKS.length) {
                  d.babyTicks = AGE_TICKS[j];
                  this.openEditor(p);
               }
            } else {
               Variants.Prop ap = null;

               for (Variants.Prop pr : Variants.props(d.type.getEntityClass())) {
                  if (pr.name().equals(d.activeProp)) {
                     ap = pr;
                  }
               }

               if (ap != null && j < ap.values().size()) {
                  Object v = ap.values().get(j);
                  if (v.equals(d.variants.get(ap.name()))) {
                     d.variants.remove(ap.name());
                  } else {
                     d.variants.put(ap.name(), v);
                  }

                  this.openEditor(p);
               }
            }
         }
      }
   }

   private void clickEffects(Player p, Draft d, int slot, ClickType click) {
      List<PotionEffectType> all = effects();
      if (slot >= 9 && slot < 36) {
         int idx = d.effPage * 27 + (slot - 9);
         if (idx < all.size()) {
            PotionEffectType t = all.get(idx);
            if (click.isRightClick()) {
               if (d.effects.containsKey(t)) {
                  d.focus = t;
               }
            } else if (d.effects.containsKey(t)) {
               d.effects.remove(t);
               if (t.equals(d.focus)) {
                  d.focus = null;
               }
            } else {
               d.effects.put(t, new int[]{0, 60});
               d.focus = t;
            }

            this.openEditor(p);
         }
      } else {
         int[] f = d.focus == null ? null : d.effects.get(d.focus);
         boolean change = false;
         switch (slot) {
            case 36:
               if (f != null) {
                  f[0] = Math.max(0, f[0] - 1);
                  change = true;
               }
            case 37:
            case 42:
            case 43:
            case 45:
            case 46:
            case 48:
            case 49:
            case 50:
            default:
               break;
            case 38:
               if (f != null) {
                  f[0] = Math.min(254, f[0] + 1);
                  change = true;
               }
               break;
            case 39:
            case 40:
               if (f != null && f[1] >= 0) {
                  int step = click.isRightClick() ? 60 : 10;
                  f[1] = Math.max(1, f[1] + (slot == 40 ? step : -step));
                  change = true;
               }
               break;
            case 41:
               if (f != null) {
                  f[1] = f[1] < 0 ? 60 : -1;
                  change = true;
               }
               break;
            case 44:
               d.effects.clear();
               d.focus = null;
               change = true;
               break;
            case 47:
               d.effPage--;
               change = true;
               break;
            case 51:
               d.effPage++;
               change = true;
         }

         if (change) {
            this.openEditor(p);
         }
      }
   }

   private void clickSettings(Player p, Draft d, int slot) {
      for (int i = 0; i < SETTINGS.size(); i++) {
         if (SETTING_SLOTS[i] == slot) {
            d.flags = d.flags ^ SETTINGS.get(i).flag();
            this.openEditor(p);
            return;
         }
      }

      if (slot == 40 && ageable(d)) {
         d.flags ^= 256;
         this.openEditor(p);
      }
   }

   private void spawn(Player p, Draft d) {
      p.closeInventory();
      Entity e = this.plugin.pets().spawn(p, d);
      if (e == null) {
         p.sendMessage(Component.text("Das Pet konnte nicht gespawnt werden (von einem anderen Plugin blockiert?).", NamedTextColor.RED));
      } else {
         p.sendMessage(
            Component.text("Pet gespawnt. ", NamedTextColor.GREEN)
               .append(Component.text("Umbenennen: /np name, entfernen: /np remove (Pet anschauen).", NamedTextColor.GRAY))
         );
      }
   }

   @EventHandler
   public void onClick(InventoryClickEvent e) {
      if (e.getInventory().getHolder() instanceof Menus.Gui g && e.getWhoClicked() instanceof Player p) {
         e.setCancelled(true);
         if (!p.isOp()) {
            p.closeInventory();
         } else if (e.getClickedInventory() != null && e.getClickedInventory().equals(e.getView().getTopInventory())) {
            Draft d = this.drafts.get(p.getUniqueId());
            if (d == null) {
               p.closeInventory();
            } else {
               if (g.kind == Menus.Gui.Kind.LIST) {
                  this.clickList(p, d, e.getSlot());
               } else {
                  this.clickEditor(p, d, e.getSlot(), e.getClick());
               }
            }
         }
      }
   }

   @EventHandler
   public void onDrag(InventoryDragEvent e) {
      if (e.getInventory().getHolder() instanceof Menus.Gui) {
         e.setCancelled(true);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      this.drafts.remove(e.getPlayer().getUniqueId());
      this.searching.remove(e.getPlayer().getUniqueId());
   }

   record Entry(EntityType type, String prop, Object value) {
   }

   static final class Gui implements InventoryHolder {
      final Menus.Gui.Kind kind;
      Inventory inv;

      Gui(Menus.Gui.Kind kind) {
         this.kind = kind;
      }

      public Inventory getInventory() {
         return this.inv;
      }

      static enum Kind {
         LIST,
         EDITOR;

         private Kind() {
         }
      }
   }

   record Setting(int flag, String name, String desc) {
   }
}
