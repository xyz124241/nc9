package de.simpleverse;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import java.util.List;
import de.neptun.core.Module;
import de.neptun.core.NeptunCore;

public final class SimpleVerse extends Module {
   public static final String PREFIX = "&8[&f&lSimpleVerse&8] &f";
   private static final LegacyComponentSerializer LEG = LegacyComponentSerializer.legacyAmpersand();
   private WorldManager worlds;
   private PlayerStore store;
   private PortalManager portals;

   public SimpleVerse(NeptunCore host) {
      super(host, "simpleverse");
   }

   @Override
   public String[] commands() {
      return new String[]{};
   }

   @Override
   public String legacyFolder() {
      return "SimpleVerse";
   }


   public void onEnable() {
      this.saveDefaultConfig();
      this.worlds = new WorldManager(this);
      this.store = new PlayerStore(this);
      this.portals = new PortalManager(this);
      this.worlds.load();
      this.portals.load();
      this.getServer().getPluginManager().registerEvents(new Listeners(this), this.host());
      this.getServer().getPluginManager().registerEvents(this.portals, this.host());
      this.bind("mv", new MvCommand(this));
      TpCommand var1 = new TpCommand(this);
      this.bind("mvtp", var1);
      this.bind("tp", var1);
      this.bind("svtp", new SvtpCommand(this));
      LobbyCommand var2 = new LobbyCommand(this);
      this.bind("lobby", var2);
      this.bind("spawn", var2);
      this.bind("setlobby", var2);

      for (Player var4 : Bukkit.getOnlinePlayers()) {
         this.store.switchTo(var4, var4.getWorld());
      }
   }

   public void onDisable() {
      if (this.store != null) {
         for (Player var2 : Bukkit.getOnlinePlayers()) {
            this.saveAndRelease(var2);
         }
      }
   }

   public void saveAndRelease(Player var1) {
      this.store.setLast(var1, var1.getLocation());
      String var2 = this.store.currentKey(var1);
      if (var2 != null) {
         this.store.capture(var1, var2);
      }

      this.store.release(var1.getUniqueId());
   }

   private void bind(String var1, Object var2) {
      PluginCommand var3 = this.getCommand(var1);
      if (var3 != null && var3.getExecutor() == this.host()) {
         var3.setExecutor((CommandExecutor)var2);
         if (var2 instanceof TabCompleter var4) {
            var3.setTabCompleter(var4);
         }
      }
   }

   public void reloadAll() {
      this.reloadConfig();
      this.worlds.load();
      this.portals.load();
   }

   public WorldManager worlds() {
      return this.worlds;
   }

   public PlayerStore store() {
      return this.store;
   }

   public PortalManager portals() {
      return this.portals;
   }

   public void msg(CommandSender var1, String var2) {
      var1.sendMessage(LEG.deserialize("&8[&f&lSimpleVerse&8] &f" + var2));
   }

   /** Automatic info messages (teleported, lobby, closed ...). Silent unless "messages: true" in the config. */
   public void notice(CommandSender var1, String var2) {
      if (this.getConfig().getBoolean("messages", false)) {
         this.msg(var1, var2);
      }
   }

   /** True for a nether/end world that belongs to another (main) world. These are only reachable with /mv admin tp. */
   public boolean isDimension(World var1) {
      return !this.worlds.group(var1).equals(var1.getName());
   }

   /** Tells the players of a world group that somebody left or joined it (used when he changes group by teleport). */
   public void announce(World var1, Player var2, boolean var3) {
      Component var4 = Component.translatable(var3 ? "multiplayer.player.joined" : "multiplayer.player.left", net.kyori.adventure.text.format.NamedTextColor.YELLOW, var2.displayName());
      for (Player var6 : Bukkit.getOnlinePlayers()) {
         if (!var6.equals(var2) && this.worlds.sameGroup(var6.getWorld(), var1)) {
            var6.sendMessage(var4);
         }
      }
   }

   public void raw(CommandSender var1, String var2) {
      var1.sendMessage(LEG.deserialize(var2));
   }

   public boolean isOwner(CommandSender var1) {
      if (!(var1 instanceof Player)) {
         return true;
      } else {
         String var2 = this.getConfig().getString("owner-group", "owner");
         return var1.hasPermission("group." + var2) || var1.hasPermission("simpleverse.owner");
      }
   }

   public boolean isAdmin(CommandSender var1) {
      return this.isOwner(var1) || var1.hasPermission("simpleverse.admin");
   }

   public Location destination(Player var1, World var2) {
      if (this.worlds.lobby().getWorld().equals(var2)) {
         return this.worlds.lobby();
      } else if (var1.getWorld().equals(var2)) {
         return this.worlds.spawn(var2);
      } else if ("spawn".equals(this.worlds.mode(var2))) {
         return this.worlds.entry(var2);
      } else {
         Location var3 = this.store.getLast(var1, var2);
         return var3 != null ? var3 : this.worlds.entry(var2);
      }
   }

   public boolean opIn(Player var1, World var2) {
      if (this.isOwner(var1)) {
         return true;
      } else {
         String var3 = this.store.key(var2.getName());
         return var3.equals(this.store.currentKey(var1)) ? var1.isOp() : this.store.data(var1.getUniqueId()).getBoolean("states." + var3 + ".op", false);
      }
   }

   public boolean opEverywhere(Player var1) {
      if (this.isOwner(var1)) {
         return true;
      } else {
         for (World var3 : Bukkit.getWorlds()) {
            if (!this.opIn(var1, var3)) {
               return false;
            }
         }

         return true;
      }
   }

   private boolean hasRank(Player var1, List<String> var2) {
      for (String var4 : var2) {
         if (var1.hasPermission("group." + var4.toLowerCase(java.util.Locale.ROOT))) {
            return true;
         }
      }

      return false;
   }

   /** Rank check for entering a world (no rank set = everybody). */
   public boolean canEnter(Player var1, World var2) {
      List<String> var3 = this.worlds.ranks(var2, "enter");
      return var3.isEmpty() || this.isAdmin(var1) || this.opEverywhere(var1) || this.hasRank(var1, var3);
   }

   /** Rank check for seeing a world in /sv and tab completion (no rank set = everybody). */
   public boolean canSee(Player var1, World var2) {
      List<String> var3 = this.worlds.ranks(var2, "see");
      return var3.isEmpty() || this.isAdmin(var1) || this.opEverywhere(var1) || this.hasRank(var1, var3);
   }

   /** Keys of the op states: one per main world (Nether/End share it). */
   public List<String> opKeys() {
      java.util.LinkedHashSet<String> var1 = new java.util.LinkedHashSet<>();
      for (World var3 : Bukkit.getWorlds()) {
         var1.add(this.store.key(var3.getName()));
      }

      return new java.util.ArrayList<>(var1);
   }

   public boolean opInKey(org.bukkit.OfflinePlayer var1, String var2) {
      Player var3 = var1.getPlayer();
      if (var3 != null) {
         return var2.equals(this.store.currentKey(var3)) ? var3.isOp() : this.store.data(var3.getUniqueId()).getBoolean("states." + var2 + ".op", false);
      } else {
         return this.store.read(var1.getUniqueId()).getBoolean("states." + var2 + ".op", false);
      }
   }

   public void setOpInKey(org.bukkit.OfflinePlayer var1, String var2, boolean var3) {
      Player var4 = var1.getPlayer();
      this.store.edit(var1.getUniqueId(), var3x -> var3x.set("states." + var2 + ".op", var3));
      if (var4 != null && var2.equals(this.store.currentKey(var4)) && !this.isOwner(var4)) {
         var4.setOp(var3);
         var4.updateCommands();
      }
   }

   public boolean canSeeChatOf(Player var1, World var2) {
      return this.worlds.sameGroup(var1.getWorld(), var2) ? true : this.store.data(var1.getUniqueId()).getBoolean("globalchat", false) && this.opIn(var1, var2);
   }

   public void broadcastInWorld(World var1, Component var2) {
      if (var2 != null) {
         for (Player var4 : Bukkit.getOnlinePlayers()) {
            if (this.worlds.sameGroup(var4.getWorld(), var1)) {
               var4.sendMessage(var2);
            }
         }

         Bukkit.getConsoleSender().sendMessage(var2);
      }
   }

   public void sendToWorld(Player var1, World var2) {
      var1.teleport(this.destination(var1, var2));
   }
}
