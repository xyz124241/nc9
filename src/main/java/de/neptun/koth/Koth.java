package de.neptun.koth;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Location;

public class Koth {
   public final String name;
   public String display;
   public String world = "";
   public int x1;
   public int y1;
   public int z1;
   public int x2;
   public int y2;
   public int z2;
   public boolean hasRegion;
   public boolean enabled = true;
   public int captureSeconds = 300;
   public int maxDurationSeconds = 1800;
   public int minOnline = 1;
   public int intervalMinutes = 0;
   public List<Schedule> schedules = new ArrayList<>();
   public boolean resetOnContest = false;
   public boolean broadcast = true;
   public boolean actionbar = true;
   public List<String> rewards = new ArrayList<>();
   public String abCapturing = "";
   public String abContested = "";
   public boolean bossbar = false;
   public String bbColor = "WHITE";
   public String bbStyle = "PROGRESS";
   public String bbTitle = "";
   public BossBar bar;
   public Set<UUID> viewers = new HashSet<>();
   public boolean running;
   public long startedAtMs;
   public long nextStartMs;
   public UUID capturer;
   public String capturerName;
   public int progress;
   public int inside;

   public Koth(String var1) {
      this.name = var1;
      this.display = var1;
   }

   public boolean contains(Location var1) {
      if (this.hasRegion && var1 != null && var1.getWorld() != null && var1.getWorld().getName().equals(this.world)) {
         double var2 = var1.getX();
         double var4 = var1.getY();
         double var6 = var1.getZ();
         return var2 >= Math.min(this.x1, this.x2)
            && var2 < Math.max(this.x1, this.x2) + 1
            && var4 >= Math.min(this.y1, this.y2)
            && var4 < Math.max(this.y1, this.y2) + 1
            && var6 >= Math.min(this.z1, this.z2)
            && var6 < Math.max(this.z1, this.z2) + 1;
      } else {
         return false;
      }
   }

   public String regionText() {
      return !this.hasRegion ? "not set" : this.world + " " + this.x1 + "," + this.y1 + "," + this.z1 + " -> " + this.x2 + "," + this.y2 + "," + this.z2;
   }

   public boolean hasAutoStart() {
      return this.intervalMinutes > 0 || !this.schedules.isEmpty();
   }

   public String autoText() {
      ArrayList var1 = new ArrayList();
      if (this.intervalMinutes > 0) {
         var1.add("every " + this.intervalMinutes + " min");
      }

      for (Schedule var3 : this.schedules) {
         var1.add(var3.pretty());
      }

      return var1.isEmpty() ? "off" : String.join(", ", var1);
   }
}
