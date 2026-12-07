package de.neptun.messages;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class NMMenu implements InventoryHolder {
   public static final int SLOT_PREVIEW = 4;
   public static final int SLOT_TEXT = 10;
   public static final int SLOT_MODE = 11;
   public static final int SLOT_PREFIX = 12;
   public static final int SLOT_DISPLAY = 13;
   public static final int SLOT_SOUND = 14;
   public static final int SLOT_CLEAR = 16;
   public static final int SLOT_BOLD = 19;
   public static final int SLOT_ITALIC = 20;
   public static final int SLOT_UNDERLINED = 21;
   public static final int SLOT_STRIKE = 22;
   public static final int SLOT_OBFUSCATED = 23;
   public static final int SLOT_RESET = 25;
   public static final int[] COLOR_SLOTS = new int[]{28, 29, 30, 31, 32, 33, 34, 35, 37, 38, 39, 40, 41, 42, 43, 44};
   public static final int SLOT_HEX = 46;
   public static final int SLOT_PREVIEW_BUTTON = 48;
   public static final int SLOT_SEND = 50;
   public static final int SLOT_CLOSE = 52;
   public static final List<NMMenu.ColorEntry> COLORS = List.of(
      new NMMenu.ColorEntry("Schwarz", NamedTextColor.BLACK, Material.BLACK_WOOL),
      new NMMenu.ColorEntry("Dunkelblau", NamedTextColor.DARK_BLUE, Material.BLUE_WOOL),
      new NMMenu.ColorEntry("Dunkelgr\u00fcn", NamedTextColor.DARK_GREEN, Material.GREEN_WOOL),
      new NMMenu.ColorEntry("T\u00fcrkis", NamedTextColor.DARK_AQUA, Material.CYAN_WOOL),
      new NMMenu.ColorEntry("Dunkelrot", NamedTextColor.DARK_RED, Material.RED_WOOL),
      new NMMenu.ColorEntry("Lila", NamedTextColor.DARK_PURPLE, Material.PURPLE_WOOL),
      new NMMenu.ColorEntry("Gold", NamedTextColor.GOLD, Material.ORANGE_WOOL),
      new NMMenu.ColorEntry("Grau", NamedTextColor.GRAY, Material.LIGHT_GRAY_WOOL),
      new NMMenu.ColorEntry("Dunkelgrau", NamedTextColor.DARK_GRAY, Material.GRAY_WOOL),
      new NMMenu.ColorEntry("Blau", NamedTextColor.BLUE, Material.LIGHT_BLUE_WOOL),
      new NMMenu.ColorEntry("Gr\u00fcn", NamedTextColor.GREEN, Material.LIME_WOOL),
      new NMMenu.ColorEntry("Aqua", NamedTextColor.AQUA, Material.DIAMOND_BLOCK),
      new NMMenu.ColorEntry("Rot", NamedTextColor.RED, Material.REDSTONE_BLOCK),
      new NMMenu.ColorEntry("Pink", NamedTextColor.LIGHT_PURPLE, Material.MAGENTA_WOOL),
      new NMMenu.ColorEntry("Gelb", NamedTextColor.YELLOW, Material.YELLOW_WOOL),
      new NMMenu.ColorEntry("Wei\u00df", NamedTextColor.WHITE, Material.WHITE_WOOL)
   );
   private final NeptunMessages plugin;
   private final Draft draft;
   private final Inventory inventory;

   public NMMenu(NeptunMessages plugin, Draft draft) {
      this.plugin = plugin;
      this.draft = draft;
      this.inventory = Bukkit.createInventory(this, 54, Component.text("Neptune Messages", NamedTextColor.DARK_AQUA));
      this.render();
   }

   public Draft draft() {
      return this.draft;
   }

   public void open(Player player) {
      player.openInventory(this.inventory);
   }

   public Inventory getInventory() {
      return this.inventory;
   }

   public void render() {
      ItemStack filler = make(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "), false);

      for (int i = 0; i < this.inventory.getSize(); i++) {
         this.inventory.setItem(i, filler);
      }

      this.inventory.setItem(4, this.previewItem());
      this.inventory
         .setItem(
            10,
            make(
               Material.OAK_SIGN,
               t("<aqua><bold>Text eingeben"),
               false,
               t("<gray>Aktuell:"),
               this.draft.hasText()
                  ? Component.text(shorten(this.draft.text, 40), NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false)
                  : t("<dark_gray>(noch kein Text)"),
               Component.empty(),
               t("<yellow>Klick: <gray>Text im Chat schreiben")
            )
         );
      this.inventory
         .setItem(
            11,
            make(
               this.draft.legacy ? Material.WRITABLE_BOOK : Material.COMMAND_BLOCK,
               t("<aqua><bold>Format-Modus"),
               false,
               t(this.draft.legacy ? "<green>\u25b6 &-Farbcodes <gray>(&c, &l, &#ff8800)" : "<gray>  &-Farbcodes"),
               t(this.draft.legacy ? "<gray>  MiniMessage" : "<green>\u25b6 MiniMessage <gray>(<red>, <bold>, <gradient:...>)"),
               Component.empty(),
               t("<yellow>Klick: <gray>umschalten")
            )
         );
      this.inventory
         .setItem(
            12,
            make(
               Material.NAME_TAG,
               t("<aqua><bold>Neptune-SMP-Prefix: " + onOff(this.draft.prefix)),
               this.draft.prefix,
               t("<gray>Setzt \u201eNeptune SMP \u00bb\u201c vor die Nachricht."),
               t("<gray>Es steht nie ein Spielername dabei."),
               Component.empty(),
               t("<yellow>Klick: <gray>an/aus")
            )
         );
      this.inventory
         .setItem(
            13,
            make(
               Material.ITEM_FRAME,
               t("<aqua><bold>Anzeige: <white>" + this.draft.display.label()),
               false,
               t("<gray>Chat, Titel (Mitte des Bildschirms)"),
               t("<gray>oder Actionbar (\u00fcber der Hotbar)."),
               Component.empty(),
               t("<yellow>Klick: <gray>weiterschalten")
            )
         );
      this.inventory
         .setItem(
            14,
            make(
               Material.NOTE_BLOCK,
               t("<aqua><bold>Sound: " + onOff(this.draft.sound)),
               this.draft.sound,
               t("<gray>Kurzer Ton beim Empfangen."),
               Component.empty(),
               t("<yellow>Klick: <gray>an/aus")
            )
         );
      this.inventory
         .setItem(
            16, make(Material.BARRIER, t("<red><bold>Text l\u00f6schen"), false, t("<gray>L\u00f6scht nur den Text,"), t("<gray>Farbe und Stil bleiben."))
         );
      this.inventory.setItem(19, this.styleItem(Material.ANVIL, "Fett", TextDecoration.BOLD, this.draft.bold));
      this.inventory.setItem(20, this.styleItem(Material.FEATHER, "Kursiv", TextDecoration.ITALIC, this.draft.italic));
      this.inventory.setItem(21, this.styleItem(Material.STICK, "Unterstrichen", TextDecoration.UNDERLINED, this.draft.underlined));
      this.inventory.setItem(22, this.styleItem(Material.SHEARS, "Durchgestrichen", TextDecoration.STRIKETHROUGH, this.draft.strikethrough));
      this.inventory.setItem(23, this.styleItem(Material.ENDER_EYE, "Magisch (zuf\u00e4llige Zeichen)", TextDecoration.OBFUSCATED, this.draft.obfuscated));
      this.inventory
         .setItem(25, make(Material.MILK_BUCKET, t("<white><bold>Farbe & Stil zur\u00fccksetzen"), false, t("<gray>Entfernt Grundfarbe und alle Stile.")));

      for (int i = 0; i < COLORS.size(); i++) {
         NMMenu.ColorEntry entry = COLORS.get(i);
         boolean selected = entry.color().equals(this.draft.color);
         this.inventory
            .setItem(
               COLOR_SLOTS[i],
               make(
                  entry.material(),
                  ((TextComponent)Component.text(entry.name(), entry.color()).decoration(TextDecoration.ITALIC, false)).decoration(TextDecoration.BOLD, true),
                  selected,
                  t(selected ? "<green>\u2714 Ausgew\u00e4hlt <gray>(Klick: abw\u00e4hlen)" : "<yellow>Klick: <gray>als Grundfarbe")
               )
            );
      }

      TextColor c = this.draft.color;
      boolean custom = c != null && COLORS.stream().noneMatch(e -> e.color().equals(c));
      this.inventory
         .setItem(
            46,
            make(
               Material.PAINTING,
               t("<aqua><bold>Eigene Farbe (Hex)"),
               custom,
               t("<gray>Aktuell: <white>" + (c == null ? "keine" : c.asHexString())),
               Component.empty(),
               t("<yellow>Klick: <gray>z. B. #ff8800 im Chat eingeben")
            )
         );
      this.inventory
         .setItem(
            48,
            make(
               Material.SPYGLASS,
               t("<aqua><bold>Vorschau im Chat"),
               false,
               t("<gray>Zeigt dir die Nachricht genau so,"),
               t("<gray>wie sie im Spiel aussehen w\u00fcrde."),
               t("<gray>Nur du siehst sie.")
            )
         );
      this.inventory
         .setItem(
            50,
            make(
               Material.LIME_CONCRETE,
               t("<green><bold>SENDEN"),
               true,
               t("<gray>Schickt die Nachricht an alle Spieler"),
               t("<gray>in <white>allen Welten<gray>."),
               t("<gray>Absender: <white>Neptune SMP"),
               Component.empty(),
               t("<yellow>Klick: <gray>jetzt senden")
            )
         );
      this.inventory.setItem(52, make(Material.RED_CONCRETE, t("<red><bold>Schlie\u00dfen"), false));
   }

   private ItemStack previewItem() {
      Component name = this.draft.hasText()
         ? ((TextComponent)Component.empty().decoration(TextDecoration.ITALIC, false)).append(this.plugin.formatter().full(this.draft))
         : t("<dark_gray>(noch kein Text)");
      return make(
         Material.PAPER,
         name,
         false,
         t("<gray>\u25b2 So sieht die Nachricht im Spiel aus."),
         t("<gray>Anzeige: <white>" + this.draft.display.label()),
         Component.empty(),
         t("<yellow>Klick: <gray>Vorschau im Chat")
      );
   }

   private ItemStack styleItem(Material material, String label, TextDecoration decoration, boolean on) {
      Component name = ((TextComponent)Component.text(label, NamedTextColor.WHITE).decoration(decoration, true))
         .decoration(TextDecoration.ITALIC, decoration == TextDecoration.ITALIC);
      return make(material, name, on, t(on ? "<green>\u2714 An" : "<red>\u2718 Aus"), t("<yellow>Klick: <gray>umschalten"));
   }

   private static String onOff(boolean on) {
      return on ? "<green>AN" : "<red>AUS";
   }

   private static String shorten(String s, int max) {
      return s.length() <= max ? s : s.substring(0, max - 1) + "\u2026";
   }

   private static Component t(String miniMessage) {
      return MessageFormatter.MM.deserialize(miniMessage).decoration(TextDecoration.ITALIC, false);
   }

   private static ItemStack make(Material material, Component name, boolean glow, Component... lore) {
      ItemStack item = new ItemStack(material);
      ItemMeta meta = item.getItemMeta();
      meta.displayName(name);
      if (lore.length > 0) {
         meta.lore(new ArrayList<>(List.of(lore)));
      }

      if (glow) {
         meta.setEnchantmentGlintOverride(Boolean.TRUE);
      }

      meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP});
      item.setItemMeta(meta);
      return item;
   }

   public record ColorEntry(String name, NamedTextColor color, Material material) {
   }
}
