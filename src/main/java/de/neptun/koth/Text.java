package de.neptun.koth;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.format.TextDecoration.State;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class Text {
   private static final MiniMessage MM = MiniMessage.miniMessage();

   private Text() {
   }

   public static String clean(String var0) {
      return var0.replaceAll("&[0-79a-eA-E]", "&f");
   }

   public static String toMini(String var0) {
      StringBuilder var1 = new StringBuilder();
      int var2 = var0.length();

      for (int var3 = 0; var3 < var2; var3++) {
         char var4 = var0.charAt(var3);
         if (var4 == '&' && var3 + 1 < var2) {
            char var5 = Character.toLowerCase(var0.charAt(var3 + 1));
            if (var5 == '#' && var3 + 7 < var2 && var0.substring(var3 + 2, var3 + 8).matches("[0-9a-fA-F]{6}")) {
               var1.append("<reset><#").append(var0, var3 + 2, var3 + 8).append('>');
               var3 += 7;
               continue;
            }

            String var6;
            label63: {
               var6 = null;
               switch (var5) {
                  case '8':
                     var6 = "<reset><dark_gray>";
                     break label63;
                  case 'k':
                     var6 = "<obfuscated>";
                     break label63;
                  case 'l':
                     var6 = "<bold>";
                     break label63;
                  case 'm':
                     var6 = "<strikethrough>";
                     break label63;
                  case 'n':
                     var6 = "<underlined>";
                     break label63;
                  case 'o':
                     var6 = "<italic>";
                     break label63;
                  case 'r':
                     var6 = "<reset>";
                     break label63;
               }

               if (var5 >= '0' && var5 <= '9' || var5 >= 'a' && var5 <= 'f') {
                  var6 = "<reset><white>";
               }
            }

            if (var6 != null) {
               var1.append(var6);
               var3++;
               continue;
            }
         }

         var1.append(var4);
      }

      return var1.toString();
   }

   public static Component c(String var0) {
      return MM.deserialize(toMini(var0));
   }

   public static Component item(String var0) {
      return c(var0).decorationIfAbsent(TextDecoration.ITALIC, State.FALSE);
   }

   public static String time(long var0) {
      if (var0 < 0L) {
         var0 = 0L;
      }

      long var2 = var0 / 3600L;
      long var4 = var0 % 3600L / 60L;
      long var6 = var0 % 60L;
      return var2 > 0L ? String.format("%d:%02d:%02d", var2, var4, var6) : String.format("%02d:%02d", var4, var6);
   }
}
