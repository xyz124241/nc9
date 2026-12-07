package de.neptun.worth;

import java.util.Locale;

public enum Currency {
   MONEY,
   NEPTUNS;

   private Currency() {
   }

   public static Currency parse(String s) {
      if (s == null) {
         return null;
      } else {
         String var1 = s.toLowerCase(Locale.ROOT);
         switch (var1) {
            case "money":
            case "geld":
               return MONEY;
            case "neptuns":
            case "neptun":
            case "points":
            case "playerpoints":
               return NEPTUNS;
            default:
               return null;
         }
      }
   }

   public Currency other() {
      return this == MONEY ? NEPTUNS : MONEY;
   }

   public String arg() {
      return this.name().toLowerCase(Locale.ROOT);
   }
}
