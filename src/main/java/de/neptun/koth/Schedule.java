package de.neptun.koth;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Schedule {
   private static final Pattern TIME = Pattern.compile("(\\d{1,2})[:.](\\d{2})");
   private static final Pattern HOURLY = Pattern.compile("hourly(?::([0-9,\\-]+))?");
   private static final Map<String, DayOfWeek> DAY_NAMES = new HashMap<>();
   private final Set<DayOfWeek> days;
   private final NavigableSet<LocalTime> times;

   private static void day(DayOfWeek var0, String... var1) {
      for (String var5 : var1) {
         DAY_NAMES.put(var5, var0);
      }
   }

   private Schedule(Set<DayOfWeek> var1, NavigableSet<LocalTime> var2) {
      this.days = var1;
      this.times = var2;
   }

   public Set<DayOfWeek> days() {
      return this.days;
   }

   public NavigableSet<LocalTime> times() {
      return this.times;
   }

   public static boolean looksLikeTime(String var0) {
      String var1 = var0.toLowerCase(Locale.ROOT);
      return TIME.matcher(var1).matches() || HOURLY.matcher(var1).matches();
   }

   private static NavigableSet<LocalTime> parseTimes(String var0) {
      String var1 = var0 == null ? "" : var0.trim().toLowerCase(Locale.ROOT);
      TreeSet var2 = new TreeSet();
      Matcher var3 = TIME.matcher(var1);
      if (var3.matches()) {
         int var14 = Integer.parseInt(var3.group(1));
         int var15 = Integer.parseInt(var3.group(2));
         if (var14 <= 23 && var15 <= 59) {
            var2.add(LocalTime.of(var14, var15));
            return var2;
         } else {
            throw new IllegalArgumentException("'" + var0 + "' is not a valid time: hours must be 0-23 and minutes 0-59.");
         }
      } else {
         Matcher var4 = HOURLY.matcher(var1);
         if (!var4.matches()) {
            throw new IllegalArgumentException(
               "'" + var0 + "' is not a time. Use HH:mm (e.g. 12:30), hourly (every full hour) or hourly:1-3,12-23 (only these hours)."
            );
         } else {
            String var5 = var4.group(1);
            if (var5 == null) {
               for (int var16 = 0; var16 < 24; var16++) {
                  var2.add(LocalTime.of(var16, 0));
               }

               return var2;
            } else {
               for (String var9 : var5.split(",")) {
                  if (!var9.isEmpty()) {
                     Matcher var10 = Pattern.compile("(\\d{1,2})(?:-(\\d{1,2}))?").matcher(var9);
                     if (!var10.matches()) {
                        throw new IllegalArgumentException("'" + var9 + "' is not a valid hour or range (e.g. 12 or 12-23).");
                     }

                     int var11 = Integer.parseInt(var10.group(1));
                     int var12 = var10.group(2) == null ? var11 : Integer.parseInt(var10.group(2));
                     if (var11 > 23 || var12 > 23) {
                        throw new IllegalArgumentException("Hours must be between 0 and 23 (got '" + var9 + "').");
                     }

                     int var13 = var11;

                     while (true) {
                        var2.add(LocalTime.of(var13, 0));
                        if (var13 == var12) {
                           break;
                        }

                        var13 = (var13 + 1) % 24;
                     }
                  }
               }

               if (var2.isEmpty()) {
                  throw new IllegalArgumentException("No hours given. Example: hourly:12-23");
               } else {
                  return var2;
               }
            }
         }
      }
   }

   private boolean isHourly() {
      return this.times.size() > 1;
   }

   private List<String> hourRanges() {
      ArrayList<String> var1 = new ArrayList<>();
      ArrayList<Integer> var2 = new ArrayList<>();

      for (LocalTime var4 : this.times) {
         var2.add(var4.getHour());
      }

      int var5 = 0;

      while (var5 < var2.size()) {
         int var6 = var5;

         while (var6 + 1 < var2.size() && var2.get(var6 + 1) == var2.get(var6) + 1) {
            var6++;
         }

         var1.add(var6 > var5 ? var2.get(var5) + "-" + var2.get(var6) : String.valueOf(var2.get(var5)));
         var5 = var6 + 1;
      }

      return var1;
   }

   private String timeText() {
      if (!this.isHourly()) {
         LocalTime var1 = this.times.first();
         return String.format("%02d:%02d", var1.getHour(), var1.getMinute());
      } else {
         return this.times.size() == 24 ? "hourly" : "hourly:" + String.join(",", this.hourRanges());
      }
   }

   public static Schedule parse(String var0, String var1) {
      NavigableSet var2 = parseTimes(var0);
      EnumSet var3 = EnumSet.noneOf(DayOfWeek.class);
      if (var1 != null && !var1.isBlank()) {
         for (String var7 : var1.toLowerCase(Locale.ROOT).split("[,;/]+")) {
            String var8 = var7.trim();
            if (!var8.isEmpty()) {
               addDays(var3, var8);
            }
         }
      }

      if (var3.size() == 7) {
         var3.clear();
      }

      return new Schedule(var3, var2);
   }

   private static void addDays(Set<DayOfWeek> var0, String var1) {
      switch (var1) {
         case "daily":
         case "everyday":
         case "all":
         case "taeglich":
         case "täglich":
            var0.addAll(EnumSet.allOf(DayOfWeek.class));
            return;
         case "weekdays":
         case "werktags":
            var0.addAll(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));
            return;
         case "weekend":
         case "wochenende":
            var0.add(DayOfWeek.SATURDAY);
            var0.add(DayOfWeek.SUNDAY);
            return;
         default:
            DayOfWeek var4 = DAY_NAMES.get(var1);
            if (var4 != null) {
               var0.add(var4);
            } else {
               int var5 = var1.indexOf(45);
               DayOfWeek var6 = var5 > 0 ? DAY_NAMES.get(var1.substring(0, var5)) : null;
               DayOfWeek var7 = var5 > 0 ? DAY_NAMES.get(var1.substring(var5 + 1)) : null;
               if (var6 != null && var7 != null) {
                  DayOfWeek var8 = var6;

                  while (true) {
                     var0.add(var8);
                     if (var8 == var7) {
                        return;
                     }

                     var8 = var8.plus(1L);
                  }
               } else {
                  throw new IllegalArgumentException("Unknown day '" + var1 + "'. Use mon, tue, wed, thu, fri, sat, sun, mon-fri, weekdays, weekend or daily.");
               }
            }
      }
   }

   public static Schedule fromString(String var0) {
      String[] var1 = var0.trim().split("\\s+");
      if (var1.length == 1) {
         return parse(var1[0], null);
      } else if (var1.length == 2) {
         return looksLikeTime(var1[0]) ? parse(var1[0], var1[1]) : parse(var1[1], var1[0]);
      } else {
         throw new IllegalArgumentException("Bad schedule: " + var0);
      }
   }

   public ZonedDateTime next(ZonedDateTime var1) {
      for (int var2 = 0; var2 <= 7; var2++) {
         LocalDate var3 = var1.toLocalDate().plusDays(var2);
         if (this.days.isEmpty() || this.days.contains(var3.getDayOfWeek())) {
            for (LocalTime var5 : this.times) {
               ZonedDateTime var6 = ZonedDateTime.of(var3, var5, var1.getZone());
               if (var6.isAfter(var1)) {
                  return var6;
               }
            }
         }
      }

      return null;
   }

   private static String shortDay(DayOfWeek var0) {
      return var0.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).toLowerCase(Locale.ROOT);
   }

   @Override
   public String toString() {
      ArrayList var1 = new ArrayList();

      for (DayOfWeek var3 : this.days) {
         var1.add(shortDay(var3));
      }

      return (var1.isEmpty() ? "daily" : String.join(",", var1)) + " " + this.timeText();
   }

   public String pretty() {
      ArrayList var1 = new ArrayList();

      for (DayOfWeek var3 : this.days) {
         var1.add(var3.getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
      }

      String var4 = var1.isEmpty() ? "every day" : String.join(", ", var1);
      if (!this.isHourly()) {
         return var4 + " " + this.timeText();
      } else {
         return this.times.size() == 24 ? var4 + ", every full hour" : var4 + ", full hours " + String.join(", ", this.hourRanges());
      }
   }

   static {
      day(DayOfWeek.MONDAY, "mon", "monday", "mo", "montag");
      day(DayOfWeek.TUESDAY, "tue", "tuesday", "tu", "di", "dienstag");
      day(DayOfWeek.WEDNESDAY, "wed", "wednesday", "mi", "mittwoch");
      day(DayOfWeek.THURSDAY, "thu", "thursday", "th", "do", "donnerstag");
      day(DayOfWeek.FRIDAY, "fri", "friday", "fr", "freitag");
      day(DayOfWeek.SATURDAY, "sat", "saturday", "sa", "samstag");
      day(DayOfWeek.SUNDAY, "sun", "sunday", "su", "so", "sonntag");
   }
}
