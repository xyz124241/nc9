package de.simpleverse;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

final class Locs {
   private Locs() {
   }

   static String ser(Location var0) {
      return var0.getWorld().getName() + ";" + var0.getX() + ";" + var0.getY() + ";" + var0.getZ() + ";" + var0.getYaw() + ";" + var0.getPitch();
   }

   static Location de(String var0) {
      if (var0 == null) {
         return null;
      } else {
         String[] var1 = var0.split(";");
         if (var1.length < 6) {
            return null;
         } else {
            World var2 = Bukkit.getWorld(var1[0]);
            if (var2 == null) {
               return null;
            } else {
               try {
                  return new Location(
                     var2,
                     Double.parseDouble(var1[1]),
                     Double.parseDouble(var1[2]),
                     Double.parseDouble(var1[3]),
                     Float.parseFloat(var1[4]),
                     Float.parseFloat(var1[5])
                  );
               } catch (NumberFormatException var4) {
                  return null;
               }
            }
         }
      }
   }
}
