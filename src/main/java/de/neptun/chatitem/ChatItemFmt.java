package de.neptun.chatitem;

import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ChatItemFmt {
   private ChatItemFmt() {
   }

   public static Component base(ItemStack var0) {
      Component var1 = null;
      ItemMeta var2 = var0.getItemMeta();
      if (var2 != null) {
         if (var2.hasDisplayName()) {
            var1 = var2.displayName();
         } else if (var2.hasItemName()) {
            var1 = var2.itemName();
         }
      }

      if (var1 == null) {
         var1 = Component.text(pretty(var0.getType()));
      } else {
         var1 = mini(var1);
      }

      TextComponent var3 = Component.text("[", NamedTextColor.WHITE);
      Component var5 = var3.append(var1);
      Component var6 = var5.append(Component.text("]", NamedTextColor.WHITE));
      return var6.hoverEvent(var0);
   }

   private static Component mini(Component var0) {
      String var1 = PlainTextComponentSerializer.plainText().serialize(var0);
      if (var1.matches("(?s).*<[#/!a-zA-Z][^<>]*>.*")) {
         try {
            return MiniMessage.miniMessage().deserialize(var1);
         } catch (RuntimeException var3) {
            return var0;
         }
      } else {
         return var0;
      }
   }

   private static String pretty(Material var0) {
      StringBuilder var1 = new StringBuilder();

      for (String var5 : var0.name().toLowerCase(Locale.ROOT).split("_")) {
         if (!var5.isEmpty()) {
            if (var1.length() > 0) {
               var1.append(' ');
            }

            var1.append(Character.toUpperCase(var5.charAt(0))).append(var5.substring(1));
         }
      }

      return var1.toString();
   }
}
