package de.neptun.clans;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class ClanText {
   private static final MiniMessage RESTRICTED = MiniMessage.builder()
      .tags(
         TagResolver.builder()
            .resolver(StandardTags.color())
            .resolver(StandardTags.decorations())
            .resolver(StandardTags.gradient())
            .resolver(StandardTags.rainbow())
            .build()
      )
      .build();
   private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
      .character('\u00a7')
      .hexColors()
      .useUnusualXRepeatedCharacterHexFormat()
      .build();

   private ClanText() {
   }

   public static String validate(String raw) {
      if (raw != null && !raw.isBlank()) {
         Component c;
         try {
            c = RESTRICTED.deserialize(raw);
         } catch (Exception var3) {
            return "Invalid format.";
         }

         String plain = PlainTextComponentSerializer.plainText().serialize(c);
         if (plain.length() < 1 || plain.length() > 6) {
            return "The visible name must be 1 to 6 characters.";
         } else {
            return !plain.matches("[\\p{L}\\p{N}]+") ? "Only letters and numbers are allowed." : null;
         }
      } else {
         return "The name cannot be empty.";
      }
   }

   public static Component component(String raw) {
      return RESTRICTED.deserialize(raw).decoration(TextDecoration.ITALIC, false);
   }

   public static String plain(String raw) {
      return PlainTextComponentSerializer.plainText().serialize(RESTRICTED.deserialize(raw));
   }

   public static String toLegacy(String raw) {
      return LEGACY.serialize(RESTRICTED.deserialize(raw));
   }
}
