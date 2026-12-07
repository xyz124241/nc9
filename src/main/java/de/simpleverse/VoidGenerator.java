package de.simpleverse;

import java.util.Random;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;

public final class VoidGenerator extends ChunkGenerator {
   public VoidGenerator() {
   }

   public Location getFixedSpawnLocation(World var1, Random var2) {
      return new Location(var1, 0.5, 64.0, 0.5);
   }
}
