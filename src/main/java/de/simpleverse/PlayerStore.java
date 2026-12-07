package de.simpleverse;

import java.io.File;
import java.io.IOException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

public final class PlayerStore {
   private final SimpleVerse pl;
   private final File dir;
   private final Map<UUID, YamlConfiguration> cache = new HashMap<>();

   public PlayerStore(SimpleVerse var1) {
      this.pl = var1;
      this.dir = new File(var1.getDataFolder(), "players");
      this.dir.mkdirs();
   }

   private File file(UUID var1) {
      return new File(this.dir, var1 + ".yml");
   }

   public YamlConfiguration data(UUID var1) {
      return this.cache.computeIfAbsent(var1, var1x -> YamlConfiguration.loadConfiguration(this.file(var1x)));
   }

   public void save(UUID var1) {
      YamlConfiguration var2 = this.cache.get(var1);
      if (var2 != null) {
         try {
            var2.save(this.file(var1));
         } catch (IOException var4) {
            this.pl.getLogger().warning("Player data not saved (" + var1 + "): " + var4.getMessage());
         }
      }
   }

   /** Reads the data of a player without keeping it in the cache (also for offline players). */
   public YamlConfiguration read(UUID var1) {
      YamlConfiguration var2 = this.cache.get(var1);
      return var2 != null ? var2 : YamlConfiguration.loadConfiguration(this.file(var1));
   }

   /** Every player that has data. */
   public java.util.List<UUID> known() {
      java.util.List<UUID> var1 = new java.util.ArrayList<>();
      String[] var2 = this.dir.list();
      if (var2 != null) {
         for (String var6 : var2) {
            if (var6.endsWith(".yml")) {
               try {
                  var1.add(UUID.fromString(var6.substring(0, var6.length() - 4)));
               } catch (IllegalArgumentException var7) {
               }
            }
         }
      }

      return var1;
   }

   public void release(UUID var1) {
      this.save(var1);
      this.cache.remove(var1);
   }

   public void edit(UUID var1, Consumer<YamlConfiguration> var2) {
      boolean var3 = this.cache.containsKey(var1);
      var2.accept(this.data(var1));
      this.save(var1);
      if (!var3) {
         this.cache.remove(var1);
      }
   }

   public String key(String var1) {
      return this.pl.getConfig().getString("state-groups." + var1, this.pl.worlds().group(var1));
   }

   public String currentKey(Player var1) {
      return this.data(var1.getUniqueId()).getString("current");
   }

   public void setLast(Player var1, Location var2) {
      this.data(var1.getUniqueId()).set("last." + var2.getWorld().getName(), Locs.ser(var2));
   }

   public Location getLast(Player var1, World var2) {
      return Locs.de(this.data(var1.getUniqueId()).getString("last." + var2.getName()));
   }

   private static String enc(ItemStack[] var0) {
      return Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(var0));
   }

   private static ItemStack[] dec(String var0) {
      return ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(var0));
   }

   public void capture(Player var1, String var2) {
      YamlConfiguration var3 = this.data(var1.getUniqueId());
      String var4 = "states." + var2 + ".";
      var3.set(var4 + "inv", enc(var1.getInventory().getContents()));
      var3.set(var4 + "ender", enc(var1.getEnderChest().getContents()));
      var3.set(var4 + "health", var1.isDead() ? 20.0 : var1.getHealth());
      var3.set(var4 + "food", var1.getFoodLevel());
      var3.set(var4 + "saturation", var1.getSaturation());
      var3.set(var4 + "level", var1.getLevel());
      var3.set(var4 + "exp", var1.getExp());
      var3.set(var4 + "gamemode", var1.getGameMode().name());
      var3.set(var4 + "op", var1.isOp());
   }

   public void apply(Player var1, String var2, World var3) {
      ConfigurationSection var5 = this.data(var1.getUniqueId()).getConfigurationSection("states." + var2);
      var1.getInventory().clear();
      var1.getEnderChest().clear();
      if (var5 != null && var5.getString("inv") != null) {
         var1.getInventory().setContents(dec(var5.getString("inv")));
      }

      if (var5 != null && var5.getString("ender") != null) {
         var1.getEnderChest().setContents(dec(var5.getString("ender")));
      }

      for (PotionEffect var7 : var1.getActivePotionEffects()) {
         var1.removePotionEffect(var7.getType());
      }

      var1.setFireTicks(0);
      var1.setFallDistance(0.0F);
      AttributeInstance var14 = var1.getAttribute(Attribute.MAX_HEALTH);
      double var15 = var14 != null ? var14.getValue() : 20.0;
      double var9 = var5 != null && var5.contains("health") ? var5.getDouble("health") : var15;
      var1.setHealth(Math.max(0.5, Math.min(var15, var9)));
      var1.setFoodLevel(var5 != null ? var5.getInt("food", 20) : 20);
      var1.setSaturation((float)(var5 != null ? var5.getDouble("saturation", 5.0) : 5.0));
      var1.setLevel(var5 != null ? var5.getInt("level", 0) : 0);
      var1.setExp((float)Math.max(0.0, Math.min(1.0, var5 != null ? var5.getDouble("exp", 0.0) : 0.0)));
      GameMode var11 = this.pl.worlds().gamemode(var3);
      if (var5 != null && var5.contains("gamemode")) {
         try {
            var11 = GameMode.valueOf(var5.getString("gamemode"));
         } catch (IllegalArgumentException var13) {
         }
      }

      var1.setGameMode(var11);
      boolean var4 = this.pl.isOwner(var1) || var5 != null && var5.getBoolean("op", false);
      if (var1.isOp() != var4) {
         var1.setOp(var4);
      }

      var1.updateCommands();
   }

   /** After /mv connect or /mv disconnect: the player keeps what he has, his state now belongs to the new group. */
   public void rebind(Player var1) {
      String var2 = this.key(var1.getWorld().getName());
      this.capture(var1, var2);
      this.data(var1.getUniqueId()).set("current", var2);
      this.save(var1.getUniqueId());
   }

   public void switchTo(Player var1, World var2) {
      YamlConfiguration var3 = this.data(var1.getUniqueId());
      String var4 = var3.getString("current");
      String var5 = this.key(var2.getName());
      if (var4 == null) {
         var3.set("current", var5);
         if (!var1.hasPlayedBefore()) {
            this.apply(var1, var5, var2);
         }
      } else if (!var4.equals(var5)) {
         this.capture(var1, var4);
         this.apply(var1, var5, var2);
         var3.set("current", var5);
         this.save(var1.getUniqueId());
      }
   }
}
