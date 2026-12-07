package de.simpleverse;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.World.Environment;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public final class WorldManager {
   public static final List<String> META_KEYS = List.of("alias", "mode", "gamemode", "pvp", "difficulty", "nether", "end", "autoload");
   private final SimpleVerse pl;
   private final File file;
   private YamlConfiguration cfg;

   public WorldManager(SimpleVerse var1) {
      this.pl = var1;
      this.file = new File(var1.getDataFolder(), "worlds.yml");
   }

   public void load() {
      this.cfg = YamlConfiguration.loadConfiguration(this.file);

      for (World var2 : Bukkit.getWorlds()) {
         this.ensure(var2);
      }

      for (String line : this.scanInbox()) {
         this.pl.getLogger().info("[worlds] " + line);
      }

      ConfigurationSection var6 = this.cfg.getConfigurationSection("worlds");
      if (var6 != null) {
         for (String var3 : new ArrayList<String>(var6.getKeys(false))) {
            if (Bukkit.getWorld(var3) == null && var6.getBoolean(var3 + ".autoload", true)) {
               try {
                  this.createFromConfig(var3);
               } catch (Exception var5) {
                  this.pl.getLogger().warning("Could not load world " + var3 + ": " + var5.getMessage());
               }
            }
         }
      }

      for (World var9 : Bukkit.getWorlds()) {
         this.applySettings(var9);
      }

      this.autoLink();
      this.ensureFolders();
      this.save();
   }

   public void save() {
      try {
         this.cfg.save(this.file);
      } catch (IOException var2) {
         this.pl.getLogger().warning("worlds.yml could not be saved: " + var2.getMessage());
      }
   }

   private String path(String var1) {
      return "worlds." + var1;
   }

   private void ensure(World var1) {
      String var2 = this.path(var1.getName());
      if (!this.cfg.contains(var2)) {
         this.cfg.set(var2 + ".env", var1.getEnvironment().name());
         this.cfg.set(var2 + ".type", "NORMAL");
         this.cfg.set(var2 + ".mode", this.pl.getConfig().getString("default-mode", "last"));
         this.cfg.set(var2 + ".autoload", true);
         String var3 = var1.getName();
         String var4 = var3.endsWith("_nether")
            ? var3.substring(0, var3.length() - 7)
            : (var3.endsWith("_the_end") ? var3.substring(0, var3.length() - 8) : var3);
         switch (var1.getEnvironment()) {
            case NORMAL:
               if (Bukkit.getWorld(var3 + "_nether") != null) {
                  this.cfg.set(var2 + ".nether", var3 + "_nether");
               }

               if (Bukkit.getWorld(var3 + "_the_end") != null) {
                  this.cfg.set(var2 + ".end", var3 + "_the_end");
               }
               break;
            case NETHER:
               if (Bukkit.getWorld(var4) != null && !var4.equals(var3)) {
                  this.cfg.set(var2 + ".nether", var4);
               }
               break;
            case THE_END:
               if (Bukkit.getWorld(var4) != null && !var4.equals(var3)) {
                  this.cfg.set(var2 + ".end", var4);
               }
         }
      }
   }

   private WorldCreator creator(String var1) {
      String var2 = this.path(var1);
      WorldCreator var3 = new WorldCreator(var1);
      var3.environment(Environment.valueOf(this.cfg.getString(var2 + ".env", "NORMAL")));
      String var4 = this.cfg.getString(var2 + ".type", "NORMAL");
      if (var4.equals("VOID")) {
         var3.generator(new VoidGenerator());
      } else {
         var3.type(WorldType.valueOf(var4));
      }

      if (this.cfg.contains(var2 + ".seed")) {
         var3.seed(this.cfg.getLong(var2 + ".seed"));
      }

      return var3;
   }

   private World createFromConfig(String var1) {
      World var2 = this.creator(var1).createWorld();
      if (var2 == null) {
         throw new IllegalStateException("World could not be created");
      } else {
         this.applySettings(var2);
         return var2;
      }
   }

   public String create(String var1, Environment var2, String var3, Long var4, boolean var5) {
      if (!var1.matches("[A-Za-z0-9_\\-]+")) {
         return "Invalid name (allowed: letters, numbers, _ and -).";
      } else if (Bukkit.getWorld(var1) != null) {
         return "This world is already loaded.";
      } else {
         File var6 = new File(Bukkit.getWorldContainer(), var1);
         if (var5 && !new File(var6, "level.dat").exists()) {
            return "No world folder '" + var1 + "' with a level.dat found.";
         } else if (!var5 && var6.exists()) {
            return "A folder '" + var1 + "' already exists. Use /mv import.";
         } else {
            String var7 = this.path(var1);
            this.cfg.set(var7 + ".env", var2.name());
            this.cfg.set(var7 + ".type", var3);
            if (var4 != null) {
               this.cfg.set(var7 + ".seed", var4);
            }

            this.cfg.set(var7 + ".mode", this.pl.getConfig().getString("default-mode", "last"));
            this.cfg.set(var7 + ".autoload", true);

            try {
               World var8 = this.createFromConfig(var1);
               if (var3.equals("VOID") && !var5) {
                  for (int var9 = -1; var9 <= 1; var9++) {
                     for (int var10 = -1; var10 <= 1; var10++) {
                        var8.getBlockAt(var9, 63, var10).setType(Material.STONE);
                     }
                  }

                  this.setSpawn(var8, new Location(var8, 0.5, 64.0, 0.5));
               }
            } catch (Exception var12) {
               this.cfg.set(var7, null);
               return "Error: " + var12.getMessage();
            }

            this.save();
            if (!var5 && var2 == Environment.NORMAL && !var3.equals("VOID")) {
               World var13 = Bukkit.getWorld(var1);

               for (String var15 : List.of("nether", "end")) {
                  String var11 = this.setDimension(var13, var15, true);
                  if (var11 != null) {
                     this.pl.getLogger().warning("Dimension " + var15 + " for " + var1 + ": " + var11);
                  }
               }
            }

            return null;
         }
      }
   }

   public String setDimension(World var1, String var2, boolean var3) {
      String var4 = this.path(var1.getName());
      if (!var3) {
         String var9 = this.cfg.getString(var4 + "." + var2 + "-world", this.cfg.getString(var4 + "." + var2));
         if (var9 != null) {
            this.cfg.set(var4 + "." + var2 + "-world", var9);
            this.cfg.set(this.path(var9) + ".disabled", true);
         }

         this.cfg.set(var4 + "." + var2, null);
         this.save();
         return null;
      } else if (var1.getEnvironment() != Environment.NORMAL) {
         return "This only works in normal worlds.";
      } else {
         boolean var5 = var2.equals("nether");
         String var6 = this.cfg.getString(var4 + "." + var2 + "-world", var1.getName() + (var5 ? "_nether" : "_the_end"));
         if (Bukkit.getWorld(var6) == null) {
            String var7;
            if (this.cfg.contains(this.path(var6))) {
               var7 = this.load(var6);
            } else {
               boolean var8 = new File(Bukkit.getWorldContainer(), var6).exists();
               var7 = this.create(var6, var5 ? Environment.NETHER : Environment.THE_END, "NORMAL", var1.getSeed(), var8);
            }

            if (var7 != null) {
               return var7;
            }
         }

         this.cfg.set(var4 + "." + var2, var6);
         this.cfg.set(var4 + "." + var2 + "-world", var6);
         this.cfg.set(this.path(var6) + "." + var2, var1.getName());
         this.cfg.set(this.path(var6) + ".disabled", null);
         this.save();
         return null;
      }
   }

   public boolean isDisabledDimension(World var1) {
      return this.cfg.getBoolean(this.path(var1.getName()) + ".disabled", false);
   }

   /** Ranks (LuckPerms groups) that may enter ("enter") or see ("see") a world. Empty = everybody. Stored at the main world. */
   public List<String> ranks(World var1, String var2) {
      return this.cfg.getStringList(this.path(this.group(var1.getName())) + "." + var2 + "-ranks");
   }

   /** Adds or removes a rank. Returns true if the rank is in the list now. */
   public boolean toggleRank(World var1, String var2, String var3) {
      List<String> var4 = new ArrayList<>(this.ranks(var1, var2));
      boolean var5 = !var4.remove(var3);
      if (var5) {
         var4.add(var3);
      }

      this.cfg.set(this.path(this.group(var1.getName())) + "." + var2 + "-ranks", var4.isEmpty() ? null : var4);
      this.save();
      return var5;
   }

   public void clearRanks(World var1) {
      this.cfg.set(this.path(this.group(var1.getName())) + ".enter-ranks", null);
      this.cfg.set(this.path(this.group(var1.getName())) + ".see-ranks", null);
      this.save();
   }

   public boolean isLocked(World var1) {
      return this.cfg.getBoolean(this.path(var1.getName()) + ".locked", false);
   }

   public void setLocked(World var1, boolean var2) {
      this.cfg.set(this.path(var1.getName()) + ".locked", var2 ? true : null);
      this.save();
   }

   public String load(String var1) {
      if (Bukkit.getWorld(var1) != null) {
         return "World is already loaded.";
      } else if (!this.cfg.contains(this.path(var1))) {
         return "Unknown world. Use /mv import " + var1;
      } else {
         try {
            this.createFromConfig(var1);
         } catch (Exception var3) {
            return "Error: " + var3.getMessage();
         }

         this.cfg.set(this.path(var1) + ".autoload", true);
         this.save();
         return null;
      }
   }

   private String evacuate(World var1) {
      if (var1.equals(Bukkit.getWorlds().get(0))) {
         return "The main world cannot be unloaded.";
      } else {
         Location var2 = this.lobby();
         if (var2.getWorld().equals(var1)) {
            return "The lobby is in this world. Set a new lobby first.";
         } else {
            for (Player var4 : new ArrayList<Player>(var1.getPlayers())) {
               var4.teleport(var2);
            }

            return null;
         }
      }
   }

   public String unload(String var1) {
      World var2 = Bukkit.getWorld(var1);
      if (var2 == null) {
         return "World is not loaded.";
      } else {
         String var3 = this.evacuate(var2);
         if (var3 != null) {
            return var3;
         } else if (!Bukkit.unloadWorld(var2, true)) {
            return "World could not be unloaded.";
         } else {
            this.cfg.set(this.path(var2.getName()) + ".autoload", false);
            this.save();
            return null;
         }
      }
   }

   public String delete(String var1) {
      World var3 = Bukkit.getWorld(var1);
      String var4 = var1;
      File realFolder = null;
      if (var3 != null) {
         var4 = var3.getName();
         realFolder = var3.getWorldFolder();
         String var5 = this.evacuate(var3);
         if (var5 != null) {
            return var5;
         }

         if (!Bukkit.unloadWorld(var3, false)) {
            return "World could not be unloaded.";
         }
      } else if (!this.cfg.contains(this.path(var1))) {
         return "Unknown world.";
      }

      File var2;
      if ((var2 = new File(Bukkit.getWorldContainer(), var4)).exists()) {
         try (Stream<java.nio.file.Path> var11 = Files.walk(var2.toPath())) {
            var11.sorted(Comparator.reverseOrder()).forEach(var0 -> var0.toFile().delete());
         } catch (IOException var10) {
            return "Folder could not be deleted: " + var10.getMessage();
         }
      }

      if (realFolder != null && this.safeToDelete(realFolder)) {
         this.deleteTree(realFolder.toPath());
      }

      this.deleteTree(this.worldFolder(var4).toPath());
      this.cfg.set(this.path(var4), null);
      this.save();
      return null;
   }

   public World find(String var1) {
      if (var1 != null && !var1.isEmpty()) {
         World var2 = Bukkit.getWorld(var1);
         if (var2 != null) {
            return var2;
         } else {
            for (World var6 : Bukkit.getWorlds()) {
               if (var6.getName().equalsIgnoreCase(var1)) {
                  return var6;
               }
            }

            for (World var4 : Bukkit.getWorlds()) {
               String var5 = this.alias(var4);
               if (var5 != null && normalize(var5).equalsIgnoreCase(var1)) {
                  return var4;
               }
            }

            return null;
         }
      } else {
         return null;
      }
   }

   private static String normalize(String var0) {
      return var0.replaceAll("&[0-9a-fk-orA-FK-OR]", "").replace(' ', '_');
   }

   public String shortAlias(World var1) {
      String var2 = this.alias(var1);
      return var2 == null ? null : normalize(var2);
   }

   public String alias(World var1) {
      return this.cfg.getString(this.path(var1.getName()) + ".alias");
   }

   public String displayName(World var1) {
      String var2 = this.alias(var1);
      return var2 != null ? var2 : var1.getName();
   }

   public String mode(World var1) {
      return this.cfg.getString(this.path(var1.getName()) + ".mode", "last");
   }

   public GameMode gamemode(World var1) {
      String var2 = this.cfg.getString(this.path(var1.getName()) + ".gamemode", this.pl.getConfig().getString("default-gamemode", "SURVIVAL"));

      try {
         return GameMode.valueOf(var2.toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException var4) {
         return GameMode.SURVIVAL;
      }
   }

   public String linkTarget(World var1, String var2) {
      return this.cfg.getString(this.path(var1.getName()) + "." + var2);
   }

   public List<String> configuredNames() {
      ConfigurationSection var1 = this.cfg.getConfigurationSection("worlds");
      return var1 == null ? new ArrayList<String>() : new ArrayList<String>(var1.getKeys(false));
   }

   public boolean isConfigured(String var1) {
      return this.cfg.contains(this.path(var1));
   }

   public String env(String var1) {
      return this.cfg.getString(this.path(var1) + ".env", "?");
   }

   public List<String> completions() {
      LinkedHashSet<String> var1 = new LinkedHashSet<>();

      for (World var3 : Bukkit.getWorlds()) {
         var1.add(var3.getName());
         String var4 = this.alias(var3);
         if (var4 != null) {
            var1.add(normalize(var4));
         }
      }

      return new ArrayList<>(var1);
   }

   /**
    * Spawn of a world (/spawn, respawn). Nether and End share the spawn of their main world: the place where /setspawn was done
    * in any world of the group is the spawn of the whole group. A spawn in ANOTHER world group is never used here (see entry()).
    */
   public Location spawn(World var1) {
      Location var2 = this.own(this.path(this.group(var1.getName())) + ".spawn", var1);
      if (var2 == null) {
         var2 = this.own(this.path(var1.getName()) + ".spawn", var1);
      }

      return var2 != null ? var2 : var1.getSpawnLocation().add(0.5, 0.0, 0.5);
   }

   private Location own(String var1, World var2) {
      Location var3 = Locs.de(this.cfg.getString(var1));
      return var3 != null && var3.getWorld() != null && this.sameGroup(var3.getWorld(), var2) ? var3 : null;
   }

   /**
    * Where players come out when they arrive from outside (/sv, /mv tp, portals without own output).
    * Can be a place in another world (e.g. the entry of pvp1 inside pvp); /spawn inside pvp1 still goes to the spawn of pvp1.
    */
   public Location entry(World var1) {
      for (String var3 : new String[]{this.path(var1.getName()) + ".entry", this.path(this.group(var1.getName())) + ".entry", this.path(var1.getName()) + ".spawn"}) {
         Location var4 = Locs.de(this.cfg.getString(var3));
         if (var4 != null && var4.getWorld() != null && (var3.endsWith(".entry") || !this.sameGroup(var4.getWorld(), var1))) {
            return var4;
         }
      }

      return this.spawn(var1);
   }

   /** Same world group: the whole group gets the spawn. Another world: it is only the entry place of this world (portal output). */
   public void setSpawn(World var1, Location var2) {
      String var3 = this.group(var1.getName());
      boolean var4 = var2.getWorld() != null && this.group(var2.getWorld().getName()).equals(var3);
      if (!var4) {
         this.cfg.set(this.path(var1.getName()) + ".entry", Locs.ser(var2));
         this.save();
         return;
      }

      this.cfg.set(this.path(var3) + ".spawn", Locs.ser(var2));
      for (World var7 : Bukkit.getWorlds()) {
         if (!var7.getName().equals(var3) && this.group(var7.getName()).equals(var3)) {
            this.cfg.set(this.path(var7.getName()) + ".spawn", null);
         }
      }

      if (var2.getWorld().equals(var1)) {
         var1.setSpawnLocation(var2);
      }

      this.save();
   }

   public void resetSpawn(World w) {
      this.cfg.set(this.path(w.getName()) + ".spawn", null);
      this.cfg.set(this.path(this.group(w.getName())) + ".spawn", null);
      this.cfg.set(this.path(w.getName()) + ".entry", null);
      this.save();
   }

   /** The real spawn point inside the world itself, ignoring a spawn that was set somewhere else. */
   public Location realSpawn(World w) {
      return w.getSpawnLocation().add(0.5, 0.0, 0.5);
   }

   /** Where players come back after dying in this world (a bed or anchor still wins). Falls back to the spawn. */
   public Location respawn(World w) {
      Location l = Locs.de(this.cfg.getString(this.path(w.getName()) + ".respawn"));
      return l != null ? l : this.spawn(w);
   }

   public void setRespawn(World w, Location l) {
      this.cfg.set(this.path(w.getName()) + ".respawn", Locs.ser(l));
      this.save();
   }

   /** Connects two worlds: same chat, join/leave messages, tab list, inventory, op and gamemode. null = ok. */
   public String connect(World a, World b) {
      String ga = this.group(a);
      String gb = this.group(b);
      if (ga.equals(gb)) {
         return "These worlds are already connected.";
      }
      this.cfg.set(this.path(gb) + ".parent", ga);
      this.save();
      return null;
   }

   /** Cuts the connection between two worlds again. null = ok. */
   public String disconnect(World a, World b) {
      if (!this.group(a).equals(this.group(b))) {
         return "These worlds are not connected.";
      }
      String pa = this.cfg.getString(this.path(a.getName()) + ".parent");
      String pb = this.cfg.getString(this.path(b.getName()) + ".parent");
      if (pb != null && pb.equalsIgnoreCase(a.getName())) {
         this.cfg.set(this.path(b.getName()) + ".parent", null);
         this.cfg.set(this.path(b.getName()) + ".autolinked", true);
      } else if (pa != null && pa.equalsIgnoreCase(b.getName())) {
         this.cfg.set(this.path(a.getName()) + ".parent", null);
         this.cfg.set(this.path(a.getName()) + ".autolinked", true);
      } else if (pb != null) {
         this.cfg.set(this.path(b.getName()) + ".parent", null);
         this.cfg.set(this.path(b.getName()) + ".autolinked", true);
      } else if (pa != null) {
         this.cfg.set(this.path(a.getName()) + ".parent", null);
         this.cfg.set(this.path(a.getName()) + ".autolinked", true);
      } else {
         return "These worlds are not connected.";
      }
      this.save();
      return null;
   }

   public Location lobby() {
      Location var1 = Locs.de(this.cfg.getString("lobby"));
      return var1 != null ? var1 : this.spawn((World)Bukkit.getWorlds().get(0));
   }

   public boolean hasLobby() {
      return Locs.de(this.cfg.getString("lobby")) != null;
   }

   public void setLobby(Location var1) {
      this.cfg.set("lobby", Locs.ser(var1));
      this.save();
   }

   public void applySettings(World var1) {
      String var2 = this.path(var1.getName());
      var1.setPVP(this.cfg.getBoolean(var2 + ".pvp", true));
      String var3 = this.cfg.getString(var2 + ".difficulty");
      if (var3 != null) {
         try {
            var1.setDifficulty(Difficulty.valueOf(var3));
         } catch (IllegalArgumentException var5) {
         }
      }
   }

   public String setMeta(World var1, String var2, String var3) {
      String var4 = this.path(var1.getName()) + "." + var2;
      boolean var5 = var3.equals("-");
      String var6 = var2.toLowerCase(Locale.ROOT);
      switch (var6) {
         case "alias":
            this.cfg.set(var4, var5 ? null : var3);
            break;
         case "mode":
            if (!var3.equalsIgnoreCase("spawn") && !var3.equalsIgnoreCase("last")) {
               return "Allowed: spawn, last";
            }

            this.cfg.set(var4, var3.toLowerCase(Locale.ROOT));
            break;
         case "gamemode":
            try {
               this.cfg.set(var4, GameMode.valueOf(var3.toUpperCase(Locale.ROOT)).name());
               break;
            } catch (IllegalArgumentException var10) {
               return "Allowed: survival, creative, adventure, spectator";
            }
         case "pvp":
         case "autoload":
            if (!var3.equalsIgnoreCase("true") && !var3.equalsIgnoreCase("false")) {
               return "Allowed: true, false";
            }

            this.cfg.set(var4, Boolean.parseBoolean(var3));
            break;
         case "difficulty":
            try {
               this.cfg.set(var4, Difficulty.valueOf(var3.toUpperCase(Locale.ROOT)).name());
               break;
            } catch (IllegalArgumentException var9) {
               return "Allowed: peaceful, easy, normal, hard";
            }
         case "nether":
         case "end":
            if (var5) {
               this.cfg.set(var4, null);
            } else {
               World var8 = this.find(var3);
               if (var8 == null) {
                  return "Target world not found.";
               }

               this.cfg.set(var4, var8.getName());
            }
            break;
         default:
            return "Unknown key. Possible: " + String.join(", ", META_KEYS);
      }

      this.applySettings(var1);
      this.save();
      return null;
   }

   public Map<String, Object> metaView(World var1) {
      LinkedHashMap<String, Object> var2 = new LinkedHashMap<>();
      String var3 = this.path(var1.getName());
      var2.put("alias", this.cfg.getString(var3 + ".alias", "-"));
      var2.put("mode", this.mode(var1));
      var2.put("gamemode", this.gamemode(var1).name().toLowerCase(Locale.ROOT));
      var2.put("pvp", this.cfg.getBoolean(var3 + ".pvp", true));
      var2.put("difficulty", var1.getDifficulty().name().toLowerCase(Locale.ROOT));
      var2.put("nether", this.cfg.getString(var3 + ".nether", "-"));
      var2.put("end", this.cfg.getString(var3 + ".end", "-"));
      var2.put("autoload", this.cfg.getBoolean(var3 + ".autoload", true));
      var2.put("locked", this.isLocked(var1));
      var2.put("disabled", this.isDisabledDimension(var1));
      return var2;
   }

   // ------------------------------------------------------------------
   // Welt-Ordner (plugins/NeptunCore/simpleverse/worlds/<name>/), Import, Gruppen
   // ------------------------------------------------------------------

   private static final Set<String> OWN_FILES = Set.of("tab.yml", "IMPORTED.txt", "README.txt");

   /** Hauptordner, in den Welten zum Importieren gelegt werden. */
   public File inbox() {
      File f = new File(this.pl.getDataFolder(), "worlds");
      f.mkdirs();
      return f;
   }

   /** Eigener Ordner einer Welt (tab.yml und Upload-Platz). */
   public File worldFolder(String name) {
      return new File(this.inbox(), name);
   }

   private static String baseOf(String name) {
      for (String suffix : List.of("_nether", "_the_end", "_end")) {
         if (name.endsWith(suffix) && name.length() > suffix.length()) {
            return name.substring(0, name.length() - suffix.length());
         }
      }
      return null;
   }

   private static Environment envOf(String name) {
      if (name.endsWith("_nether")) {
         return Environment.NETHER;
      }
      if (name.endsWith("_the_end") || name.endsWith("_end")) {
         return Environment.THE_END;
      }
      return Environment.NORMAL;
   }

   /** Name der Haupt-Welt, zu der diese Welt gehoert (Nether/End -> Overworld). Sonst der eigene Name. */
   public String group(String name) {
      if (this.cfg == null) {
         return name;
      }
      String cur = name;
      for (int i = 0; i < 5; i++) {
         String parent = this.cfg.getString(this.path(cur) + ".parent");
         if (parent == null || parent.equalsIgnoreCase(cur) || !this.cfg.contains(this.path(parent))) {
            break;
         }
         cur = parent;
      }
      return cur;
   }

   public String group(World w) {
      return this.group(w.getName());
   }

   public boolean sameGroup(World a, World b) {
      return this.group(a).equals(this.group(b));
   }

   /** Verknuepft eine Dimension (nether/end) mit ihrer Haupt-Welt. Gleicher Chat, gleiches Inventar, gleiche Tab-Liste. */
   public void link(String base, String dim, String kind) {
      this.cfg.set(this.path(base) + "." + kind, dim);
      this.cfg.set(this.path(base) + "." + kind + "-world", dim);
      this.cfg.set(this.path(dim) + "." + kind, base);
      this.cfg.set(this.path(dim) + ".parent", base);
      this.cfg.set(this.path(dim) + ".autolinked", true);
      this.cfg.set(this.path(dim) + ".disabled", null);
   }

   private void autoLink() {
      for (World w : Bukkit.getWorlds()) {
         String name = w.getName();
         String p = this.path(name);
         if (w.getEnvironment() == Environment.NORMAL) {
            for (String kind : List.of("nether", "end")) {
               String dim = this.cfg.getString(p + "." + kind);
               if (dim != null && !dim.equals(name) && this.cfg.contains(this.path(dim)) && !this.cfg.contains(this.path(dim) + ".parent")) {
                  World dw = Bukkit.getWorld(dim);
                  if (dw != null && dw.getEnvironment() != Environment.NORMAL) {
                     this.cfg.set(this.path(dim) + ".parent", name);
                  }
               }
            }
         } else if (!this.cfg.getBoolean(p + ".autolinked", false) && !this.cfg.contains(p + ".parent")) {
            this.cfg.set(p + ".autolinked", true);
            String base = baseOf(name);
            World bw = base == null ? null : Bukkit.getWorld(base);
            if (bw != null && bw.getEnvironment() == Environment.NORMAL) {
               this.link(bw.getName(), name, w.getEnvironment() == Environment.NETHER ? "nether" : "end");
            }
         }
      }
   }

   /** Legt fuer jede Haupt-Welt einen Ordner mit tab.yml an. */
   private void ensureFolders() {
      File readme = new File(this.inbox(), "README.txt");
      if (!readme.exists()) {
         try {
            Files.writeString(readme.toPath(), String.join("\n",
               "NeptunCore / SimpleVerse - Welt-Ordner",
               "",
               "Jede Welt hat hier einen eigenen Ordner: worlds/<name>/",
               "Der Ordnername ist der Weltname. Damit gehst du in die Welt: /sv <name>",
               "",
               "NEUE WELT HOCHLADEN:",
               "  1. Lege hier einen Ordner an, z.B. 'pvp'.",
               "  2. Kopiere den kompletten Map-Inhalt hinein (level.dat, region, data, datapacks, ...).",
               "     Ein zusaetzlicher Unterordner (pvp/MeineMap/level.dat) ist auch ok.",
               "  3. Gib in der Konsole /mv scan ein (oder starte den Server neu).",
               "  4. Danach: /sv pvp",
               "",
               "NETHER / END EINER WELT:",
               "  Nenne den Ordner <welt>_nether bzw. <welt>_the_end (oder <welt>_end).",
               "  Dann gehoert er automatisch zur Welt <welt>: gleicher Chat, gleiches Inventar,",
               "  gleiche Tab-Liste, nur eine andere Dimension.",
               "",
               "TAB-LISTE EINER WELT: worlds/<name>/tab.yml (wird automatisch angelegt).",
               ""));
         } catch (IOException ignored) {
         }
      }
      for (World w : Bukkit.getWorlds()) {
         if (!this.group(w).equals(w.getName())) {
            continue;
         }
         File dir = this.worldFolder(w.getName());
         dir.mkdirs();
         File tab = new File(dir, "tab.yml");
         if (!tab.exists()) {
            try (java.io.InputStream in = this.pl.host().getResource("modules/tab/world-template.yml")) {
               if (in != null) {
                  String text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).replace("%world%", w.getName());
                  Files.writeString(tab.toPath(), text);
               }
            } catch (IOException ex) {
               this.pl.getLogger().warning("tab.yml fuer " + w.getName() + " konnte nicht angelegt werden: " + ex.getMessage());
            }
         }
      }
   }

   private static boolean hasWorldData(File f) {
      return new File(f, "level.dat").isFile()
         || new File(f, "region").isDirectory()
         || new File(f, "dimensions").isDirectory()
         || new File(f, "DIM-1").isDirectory()
         || new File(f, "DIM1").isDirectory();
   }

   private static File findRoot(File home) {
      if (hasWorldData(home)) {
         return home;
      }
      File[] subs = home.listFiles(File::isDirectory);
      if (subs != null) {
         for (File s : subs) {
            if (hasWorldData(s)) {
               return s;
            }
         }
      }
      return null;
   }

   /**
    * Sucht in worlds/ nach Ordnern mit Welt-Daten, die noch nicht geladen sind, und importiert sie.
    * Alt- (level.dat, region, DIM-1) und neues Paper-26-Format (dimensions/minecraft/...) werden erkannt.
    */
   public List<String> scanInbox() {
      List<String> out = new ArrayList<>();
      File[] dirs = this.inbox().listFiles(File::isDirectory);
      if (dirs == null) {
         return out;
      }
      java.util.Arrays.sort(dirs);
      for (File home : dirs) {
         String name = home.getName().toLowerCase(Locale.ROOT);
         File src = findRoot(home);
         if (src == null) {
            continue;
         }
         if (!name.matches("[a-z0-9_\\-]+")) {
            out.add("Uebersprungen: Ordnername '" + home.getName() + "' darf nur a-z, 0-9, _ und - enthalten.");
            continue;
         }
         if (Bukkit.getWorld(name) != null) {
            out.add("Uebersprungen: Welt '" + name + "' ist schon geladen (Ordner " + home.getName() + " enthaelt noch Welt-Daten).");
            continue;
         }
         String err = this.importWorld(name, src, home, out);
         out.add(err == null ? "Welt '" + name + "' importiert. Los geht's mit /sv " + name : "FEHLER bei '" + name + "': " + err);
      }
      this.autoLink();
      this.ensureFolders();
      this.save();
      return out;
   }

   private String importWorld(String name, File src, File home, List<String> log) {
      Environment env = envOf(name);
      File container = Bukkit.getWorldContainer();
      File target = new File(container, name);
      if (target.exists()) {
         return "Im Server-Hauptordner gibt es schon einen Ordner '" + name + "'. Bitte umbenennen oder /mv import " + name + " benutzen.";
      }
      Map<String, Environment> register = new LinkedHashMap<>();
      try {
         File lvl = new File(src, "level.dat");
         File dims = new File(src, "dimensions/minecraft");
         if (dims.isDirectory()) {
            // neues Format (Paper 26): dimensions/minecraft/overworld|the_nether|the_end  ->  klassisches Format, das Paper selbst umwandelt
            File ow = new File(dims, "overworld");
            File ne = new File(dims, "the_nether");
            File en = new File(dims, "the_end");
            if (env == Environment.NORMAL) {
               if (!ow.isDirectory()) {
                  return "In dimensions/minecraft fehlt der Ordner 'overworld'.";
               }
               this.legacyDim(ow, target, null, lvl);
               register.put(name, Environment.NORMAL);
               if (ne.isDirectory() && !new File(container, name + "_nether").exists()) {
                  this.legacyDim(ne, new File(container, name + "_nether"), "DIM-1", lvl);
                  register.put(name + "_nether", Environment.NETHER);
               }
               if (en.isDirectory() && !new File(container, name + "_the_end").exists()) {
                  this.legacyDim(en, new File(container, name + "_the_end"), "DIM1", lvl);
                  register.put(name + "_the_end", Environment.THE_END);
               }
               this.moveIfExists(new File(src, "datapacks"), new File(target, "datapacks"));
            } else {
               File d = env == Environment.NETHER ? ne : en;
               if (!d.isDirectory()) {
                  d = ow;
               }
               if (!d.isDirectory()) {
                  return "In dimensions/minecraft fehlt der Ordner " + (env == Environment.NETHER ? "the_nether" : "the_end") + ".";
               }
               this.legacyDim(d, target, env == Environment.NETHER ? "DIM-1" : "DIM1", lvl);
               register.put(name, env);
            }
         } else if (env == Environment.NORMAL) {
            target.mkdirs();
            File[] kids = src.listFiles();
            if (kids != null) {
               for (File c : kids) {
                  String n = c.getName();
                  if (n.equals("session.lock") || OWN_FILES.contains(n) || n.equals("DIM-1") || n.equals("DIM1")
                     || n.equals("playerdata") || n.equals("players") || n.equals("stats") || n.equals("advancements")) {
                     continue;
                  }
                  this.moveTree(c.toPath(), new File(target, n).toPath());
               }
            }
            register.put(name, Environment.NORMAL);
            File n1 = new File(src, "DIM-1");
            if (n1.isDirectory() && !new File(container, name + "_nether").exists()) {
               File t = new File(container, name + "_nether");
               t.mkdirs();
               this.moveTree(n1.toPath(), new File(t, "DIM-1").toPath());
               this.copyIfExists(new File(target, "level.dat"), new File(t, "level.dat"));
               register.put(name + "_nether", Environment.NETHER);
            }
            File e1 = new File(src, "DIM1");
            if (e1.isDirectory() && !new File(container, name + "_the_end").exists()) {
               File t = new File(container, name + "_the_end");
               t.mkdirs();
               this.moveTree(e1.toPath(), new File(t, "DIM1").toPath());
               this.copyIfExists(new File(target, "level.dat"), new File(t, "level.dat"));
               register.put(name + "_the_end", Environment.THE_END);
            }
         } else {
            // Nether/End als eigener Ordner (z.B. pvp_nether)
            String dimDir = env == Environment.NETHER ? "DIM-1" : "DIM1";
            target.mkdirs();
            File[] kids = src.listFiles();
            if (kids != null) {
               boolean hasDim = new File(src, dimDir).isDirectory();
               for (File c : kids) {
                  String n = c.getName();
                  if (n.equals("session.lock") || OWN_FILES.contains(n) || n.equals("playerdata") || n.equals("players")) {
                     continue;
                  }
                  boolean dimContent = n.equals("region") || n.equals("entities") || n.equals("poi") || n.equals("data");
                  Path to = hasDim || !dimContent ? new File(target, n).toPath() : new File(new File(target, dimDir), n).toPath();
                  this.moveTree(c.toPath(), to);
               }
            }
            register.put(name, env);
         }
      } catch (IOException | RuntimeException ex) {
         return "Ordner konnte nicht verschoben werden: " + ex.getMessage();
      }

      // Welten registrieren und laden
      for (Map.Entry<String, Environment> e : register.entrySet()) {
         String p = this.path(e.getKey());
         this.cfg.set(p + ".env", e.getValue().name());
         this.cfg.set(p + ".type", "NORMAL");
         this.cfg.set(p + ".mode", this.pl.getConfig().getString("default-mode", "last"));
         this.cfg.set(p + ".autoload", true);
         try {
            this.createFromConfig(e.getKey());
         } catch (Exception ex) {
            this.cfg.set(p, null);
            return "Welt '" + e.getKey() + "' konnte nicht geladen werden: " + ex.getMessage();
         }
      }
      // Dimensionen mit der Haupt-Welt verbinden
      for (Map.Entry<String, Environment> e : register.entrySet()) {
         if (e.getValue() == Environment.NORMAL) {
            continue;
         }
         String base = e.getKey().equals(name) ? baseOf(name) : name;
         if (base != null && Bukkit.getWorld(base) != null) {
            this.link(base, e.getKey(), e.getValue() == Environment.NETHER ? "nether" : "end");
            log.add("'" + e.getKey() + "' gehoert jetzt zu '" + base + "' (gleicher Chat, Inventar, Tab).");
         }
      }
      this.cleanHome(home);
      try {
         Files.writeString(new File(home, "IMPORTED.txt").toPath(),
            "Diese Welt wurde importiert. Die Welt-Dateien liegen jetzt im Server-Hauptordner bzw. werden von Paper verwaltet.\n"
               + "Hier bleibt tab.yml fuer die Tab-Liste dieser Welt.\n");
      } catch (IOException ignored) {
      }
      return null;
   }

   private void legacyDim(File from, File outWorld, String dimDir, File levelDat) throws IOException {
      outWorld.mkdirs();
      this.copyIfExists(levelDat, new File(outWorld, "level.dat"));
      File dest = dimDir == null ? outWorld : new File(outWorld, dimDir);
      dest.mkdirs();
      for (String n : List.of("region", "entities", "poi")) {
         this.moveIfExists(new File(from, n), new File(dest, n));
      }
   }

   private void moveIfExists(File from, File to) throws IOException {
      if (from.exists()) {
         this.moveTree(from.toPath(), to.toPath());
      }
   }

   private void copyIfExists(File from, File to) throws IOException {
      if (from.isFile()) {
         to.getParentFile().mkdirs();
         Files.copy(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
   }

   private void moveTree(Path from, Path to) throws IOException {
      if (to.getParent() != null) {
         Files.createDirectories(to.getParent());
      }
      try {
         Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException ex) {
         try (Stream<Path> walk = Files.walk(from)) {
            for (Path p : walk.toList()) {
               Path dest = to.resolve(from.relativize(p).toString());
               if (Files.isDirectory(p)) {
                  Files.createDirectories(dest);
               } else {
                  Files.copy(p, dest, StandardCopyOption.REPLACE_EXISTING);
               }
            }
         }
         this.deleteTree(from);
      }
   }

   private void deleteTree(Path root) {
      if (!Files.exists(root)) {
         return;
      }
      try (Stream<Path> walk = Files.walk(root)) {
         walk.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete());
      } catch (IOException ex) {
         this.pl.getLogger().warning("Konnte " + root + " nicht loeschen: " + ex.getMessage());
      }
   }

   private void cleanHome(File home) {
      File[] kids = home.listFiles();
      if (kids != null) {
         for (File c : kids) {
            if (!OWN_FILES.contains(c.getName())) {
               this.deleteTree(c.toPath());
            }
         }
      }
   }

   private boolean safeToDelete(File f) {
      try {
         Path container = Bukkit.getWorldContainer().getCanonicalFile().toPath();
         Path p = f.getCanonicalFile().toPath();
         if (!p.startsWith(container) || p.equals(container)) {
            return false;
         }
         Path main = Bukkit.getWorlds().get(0).getWorldFolder().getCanonicalFile().toPath();
         Path mainLevel = new File(container.toFile(), Bukkit.getWorlds().get(0).getName()).getCanonicalFile().toPath();
         return !p.equals(main) && !p.equals(mainLevel) && !main.startsWith(p) && !mainLevel.startsWith(p);
      } catch (IOException ex) {
         return false;
      }
   }
}
