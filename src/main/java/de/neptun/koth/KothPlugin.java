package de.neptun.koth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import de.neptun.core.Module;
import de.neptun.core.NeptunCore;

public class KothPlugin extends Module {
   public final Map<UUID, String[]> prompts = new ConcurrentHashMap<>();
   private KothManager manager;
   private NamespacedKey wandKey;
   private final Map<UUID, int[]> pos1 = new HashMap<>();
   private final Map<UUID, int[]> pos2 = new HashMap<>();
   private final Map<UUID, String> selWorld = new HashMap<>();

   public KothPlugin(NeptunCore host) {
      super(host, "koth");
   }

   @Override
   public String[] commands() {
      return new String[]{"koth"};
   }

   /** Name einer geladenen Welt (Gross/Klein egal) oder null. */
   public String findWorld(String name) {
      for (org.bukkit.World w : Bukkit.getWorlds()) {
         if (w.getName().equalsIgnoreCase(name)) {
            return w.getName();
         }
      }
      return null;
   }

   @Override
   public void onEnable() {
      this.saveDefaultConfig();
      this.wandKey = new NamespacedKey(this.host(), "wand");
      this.manager = new KothManager(this);
      KothCommand var1 = new KothCommand(this);
      this.getCommand("koth").setExecutor(var1);
      this.getCommand("koth").setTabCompleter(var1);
      MenuListener var2 = new MenuListener(this);
      this.getServer().getPluginManager().registerEvents(var2, this.host());
      this.getServer().getPluginManager().registerEvents(new WandListener(this), this.host());
      Bukkit.getScheduler().runTaskTimer(this.host(), () -> this.manager.tick(), 20L, 20L);
      if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
         try {
            PapiHook.register(this);
            this.getLogger().info("PlaceholderAPI expansion registered (%koth_...%).");
         } catch (Throwable var4) {
            this.getLogger().warning("Could not register PlaceholderAPI expansion: " + var4.getMessage());
         }
      }
   }

   @Override
   public void onDisable() {
      if (this.manager != null) {
         this.manager.shutdown();
      }
   }

   public KothManager koths() {
      return this.manager;
   }

   @Override
   public void onReload() {
      this.reloadAll();
   }

   public void reloadAll() {
      this.reloadConfig();
      this.manager.load();
   }

   public String raw(String var1) {
      return this.getConfig().getString("messages." + var1, var1);
   }

   private static String fmt(String var0, String... var1) {
      for (byte var2 = 0; var2 + 1 < var1.length; var2 += 2) {
         var0 = var0.replace(var1[var2], var1[var2 + 1]);
      }

      return var0;
   }

   public void msg(CommandSender var1, String var2, String... var3) {
      var1.sendMessage(Text.c(this.getConfig().getString("prefix", "&8[&fKOTH&8] &f") + fmt(this.raw(var2), var3)));
   }

   public void text(CommandSender var1, String var2) {
      var1.sendMessage(Text.c(this.getConfig().getString("prefix", "&8[&fKOTH&8] &f") + var2));
   }

   public void broadcast(String var1, String... var2) {
      Component var3 = Text.c(this.getConfig().getString("prefix", "&8[&fKOTH&8] &f") + fmt(this.raw(var1), var2));

      for (Player var5 : Bukkit.getOnlinePlayers()) {
         var5.sendMessage(var3);
      }

      Bukkit.getConsoleSender().sendMessage(var3);
   }

   public ItemStack wand() {
      Material var1 = Material.matchMaterial(this.getConfig().getString("wand.material", "BLAZE_ROD"));
      ItemStack var2 = new ItemStack(var1 == null ? Material.BLAZE_ROD : var1);
      ItemMeta var3 = var2.getItemMeta();
      var3.displayName(Text.item(this.getConfig().getString("wand.name", "&f&lKOTH Wand")));
      ArrayList var4 = new ArrayList();

      for (String var6 : this.getConfig().getStringList("wand.lore")) {
         var4.add(Text.item(var6));
      }

      var3.lore(var4);
      var3.getPersistentDataContainer().set(this.wandKey, PersistentDataType.STRING, "wand");
      var2.setItemMeta(var3);
      return var2;
   }

   public boolean isWand(ItemStack var1) {
      if (var1 != null && var1.hasItemMeta()) {
         Object var2 = var1.getItemMeta().getPersistentDataContainer().get(this.wandKey, PersistentDataType.STRING);
         return "wand".equals(var2);
      } else {
         return false;
      }
   }

   public void setPos(Player var1, boolean var2, Location var3) {
      UUID var4 = var1.getUniqueId();
      String var5 = var3.getWorld().getName();
      if (!var5.equals(this.selWorld.get(var4))) {
         this.pos1.remove(var4);
         this.pos2.remove(var4);
      }

      this.selWorld.put(var4, var5);
      int[] var6 = new int[]{var3.getBlockX(), var3.getBlockY(), var3.getBlockZ()};
      if (var2) {
         this.pos1.put(var4, var6);
      } else {
         this.pos2.put(var4, var6);
      }
   }

   public int[] selection(Player var1) {
      int[] var2 = this.pos1.get(var1.getUniqueId());
      int[] var3 = this.pos2.get(var1.getUniqueId());
      return var2 != null && var3 != null ? new int[]{var2[0], var2[1], var2[2], var3[0], var3[1], var3[2]} : null;
   }

   public String selectionWorld(Player var1) {
      return this.selWorld.get(var1.getUniqueId());
   }

   public String applySelection(Player var1, Koth var2) {
      int[] var3 = this.selection(var1);
      if (var3 == null) {
         return "no-selection";
      } else {
         var2.world = this.selectionWorld(var1);
         var2.x1 = var3[0];
         var2.y1 = var3[1];
         var2.z1 = var3[2];
         var2.x2 = var3[3];
         var2.y2 = var3[4];
         var2.z2 = var3[5];
         var2.hasRegion = true;
         this.manager.save();
         return null;
      }
   }

   public String keyRewardCommand(String var1, int var2) {
      return this.getConfig()
         .getString("crate-key-command", "ncrates key give %player% %key% %amount%")
         .replace("%key%", var1)
         .replace("%amount%", String.valueOf(var2));
   }
}
