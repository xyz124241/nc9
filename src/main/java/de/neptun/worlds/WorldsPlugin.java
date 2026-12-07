package de.neptun.worlds;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import de.neptun.core.Module;
import de.neptun.core.NeptunCore;

public final class WorldsPlugin extends Module implements CommandExecutor {
   private Store store;
   private final Map<UUID, Long> since = new HashMap<>();

   public WorldsPlugin(NeptunCore host) {
      super(host, "worlds");
   }

   @Override
   public String[] commands() {
      return new String[]{"spawn", "lobby", "smp", "pvp", "setspawn"};
   }

   @Override
   public String legacyFolder() {
      return "NeptunWorlds";
   }


   public void onEnable() {
      this.saveDefaultConfig();
      this.store = new Store(this);
      Bukkit.getPluginManager().registerEvents(new WorldsListener(this), this.host());

      if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
         new WorldsExpansion(this).register();
      }

      for (Player p : Bukkit.getOnlinePlayers()) {
         this.startTime(p);
      }

      Bukkit.getScheduler().runTaskTimer(this.host(), () -> {
         for (Player p : Bukkit.getOnlinePlayers()) {
            this.flushTime(p, p.getWorld().getName());
         }

         this.store.save();
      }, 1200L, 1200L);
   }

   public void onDisable() {
      if (this.store != null) {
         for (Player p : Bukkit.getOnlinePlayers()) {
            this.flushTime(p, p.getWorld().getName());
         }

         this.store.save();
      }
   }

   Store store() {
      return this.store;
   }

   void startTime(Player p) {
      this.since.put(p.getUniqueId(), System.currentTimeMillis());
   }

   void flushTime(Player p, String world) {
      long now = System.currentTimeMillis();
      Long start = this.since.put(p.getUniqueId(), now);
      if (start != null && now > start) {
         this.store.addStat(p.getUniqueId(), world, "playtime", (now - start) / 1000L);
      }
   }

   void stopTime(Player p, String world) {
      this.flushTime(p, world);
      this.since.remove(p.getUniqueId());
   }

   long pendingSeconds(UUID u) {
      Long s = this.since.get(u);
      return s == null ? 0L : Math.max(0L, (System.currentTimeMillis() - s) / 1000L);
   }

   void initPoints(Player p) {
      if (this.store.getLoaded(p.getUniqueId()) == null) {
         this.store.setLoaded(p.getUniqueId(), p.getWorld().getName());
      }
   }

   void switchPoints(Player p) {
      if (this.getConfig().getBoolean("separate-neptuns", true)
         && Bukkit.getPluginManager().isPluginEnabled("PlayerPoints")
         && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
         UUID u = p.getUniqueId();
         String now = p.getWorld().getName();
         String loaded = this.store.getLoaded(u);
         if (loaded == null) {
            this.store.setLoaded(u, now);
         } else if (!loaded.equals(now)) {
            String raw = PlaceholderAPI.setPlaceholders(p, "%playerpoints_points%").replace(",", "").replace(".", "").trim();

            long current;
            try {
               current = Long.parseLong(raw);
            } catch (NumberFormatException var10) {
               this.getLogger().warning("Could not read Neptuns of " + p.getName() + " (" + raw + "), not switching.");
               return;
            }

            this.store.setPoints(u, loaded, current);
            long target = this.store.getPoints(u, now);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "points set " + p.getName() + " " + target);
            this.store.setLoaded(u, now);
         }
      }
   }

   void notify(Player p, String mm) {
      p.sendActionBar(MiniMessage.miniMessage().deserialize(mm));
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player p) {
         String var6 = command.getName().toLowerCase();
         switch (var6) {
            case "lobby":
            case "smp":
            case "pvp":
               this.travel(p, command.getName().toLowerCase());
               break;
            case "setspawn":
               this.store.saveSpawn(p.getLocation());
               p.getWorld().setSpawnLocation(p.getLocation());
               this.store.save();
               this.notify(p, "<#bbbbbb>Spawn of this world set to your position.");
               break;
            default:
               p.teleportAsync(this.spawnOf(p.getWorld()));
               this.notify(p, "<#bbbbbb>Teleported to spawn.");
         }

         return true;
      } else {
         sender.sendMessage("Players only.");
         return true;
      }
   }

   Location spawnOf(World w) {
      Location l = this.store.getSpawn(w);
      return l != null ? l : w.getSpawnLocation().add(0.5, 0.0, 0.5);
   }

   void travel(Player p, String key) {
      World w = Bukkit.getWorld(this.getConfig().getString("travel." + key, key));
      if (w == null) {
         this.notify(p, "<#ff7b7b>This world is not available.");
      } else {
         p.teleportAsync(this.spawnOf(w));
      }
   }
}
