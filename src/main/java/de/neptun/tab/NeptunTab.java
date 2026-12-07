package de.neptun.tab;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import de.simpleverse.SimpleVerse;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

/**
 * Tab-Liste mit Gruppen, Seitenleiste (Scoreboard) und eigener tab.yml pro Welt.
 *
 * Suchreihenfolge fuer jeden Wert (header, footer, sidebar.*):
 *   1. simpleverse/worlds/&lt;welt&gt;/tab.yml  -> groups.&lt;gruppe&gt;, danach Welt-Ebene
 *   2. tab/config.yml -> worlds.&lt;welt&gt;.groups.&lt;gruppe&gt;, worlds.&lt;welt&gt;
 *   3. tab/config.yml -> groups.&lt;gruppe&gt;, default
 * Nether/End benutzen die Dateien ihrer Haupt-Welt.
 */
public final class NeptunTab extends Module implements Listener, TabCompleter {
   private static final MiniMessage MM = MiniMessage.miniMessage();
   private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
   private static final String[] ENTRIES = new String[15];

   static {
      for (int i = 0; i < ENTRIES.length; i++) {
         ENTRIES[i] = "§" + Integer.toHexString(i) + "§r";
      }
   }

   private final Map<UUID, Scoreboard> boards = new HashMap<>();
   private final Map<UUID, Set<UUID>> unlisted = new HashMap<>();
   private final Set<UUID> boardOff = new HashSet<>();
   private final Map<String, YamlConfiguration> fileCache = new HashMap<>();
   private final Map<String, Long> fileTime = new HashMap<>();
   private Method listM;
   private Method unlistM;
   private boolean listChecked;
   private boolean listWarned;
   private int taskId = -1;

   public NeptunTab(NeptunCore host) {
      super(host, "tab");
   }

   @Override
   public String[] commands() {
      return new String[]{"ntab"};
   }

   @Override
   public String legacyFolder() {
      return "NeptunTab";
   }

   @Override
   public void onEnable() {
      this.saveDefaultConfig();
      this.loadBoardOff();
      this.getServer().getPluginManager().registerEvents(this, this.host());
      this.startTask();
      this.applyAll();
      this.getLogger().info("NeptunTab enabled.");
   }

   @Override
   public void onDisable() {
      if (this.taskId != -1) {
         Bukkit.getScheduler().cancelTask(this.taskId);
      }
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (this.boards.containsKey(p.getUniqueId())) {
            p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
         }
         this.showAll(p);
      }
   }

   @Override
   public void onReload() {
      super.onReload();
      this.fileCache.clear();
      this.fileTime.clear();
      this.startTask();
      this.applyAll();
   }

   private void startTask() {
      if (this.taskId != -1) {
         Bukkit.getScheduler().cancelTask(this.taskId);
      }
      long ticks = Math.max(10L, this.getConfig().getLong("refresh-ticks", 40L));
      this.taskId = Bukkit.getScheduler().runTaskTimer(this.host(), this::applyAll, ticks, ticks).getTaskId();
   }

   // ------------------------------------------------------------------
   // Events
   // ------------------------------------------------------------------

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Bukkit.getScheduler().runTask(this.host(), this::applyAll);
   }

   @EventHandler
   public void onWorld(PlayerChangedWorldEvent e) {
      Bukkit.getScheduler().runTask(this.host(), this::applyAll);
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      UUID id = e.getPlayer().getUniqueId();
      this.boards.remove(id);
      this.unlisted.remove(id);
      for (Set<UUID> s : this.unlisted.values()) {
         s.remove(id);
      }
   }

   // ------------------------------------------------------------------
   // Aufloesen von Welt, Gruppe und Konfiguration
   // ------------------------------------------------------------------

   private SimpleVerse sv() {
      Module m = this.host().module("simpleverse");
      return m instanceof SimpleVerse s && s.worlds() != null ? s : null;
   }

   /** Name der Haupt-Welt (Nether/End zaehlen zu ihrer Welt). */
   private String groupWorld(World w) {
      SimpleVerse s = this.sv();
      return s == null ? w.getName() : s.worlds().group(w.getName());
   }

   private YamlConfiguration worldFile(String gw) {
      SimpleVerse s = this.sv();
      File dir = s != null ? s.worlds().worldFolder(gw) : new File(this.getDataFolder(), "worlds/" + gw);
      File f = new File(dir, "tab.yml");
      if (!f.isFile()) {
         this.fileCache.remove(gw);
         return null;
      }
      long lm = f.lastModified();
      Long old = this.fileTime.get(gw);
      if (old == null || old != lm || !this.fileCache.containsKey(gw)) {
         this.fileCache.put(gw, YamlConfiguration.loadConfiguration(f));
         this.fileTime.put(gw, lm);
      }
      return this.fileCache.get(gw);
   }

   /** Erste passende Gruppe (Reihenfolge in der config = Prioritaet) anhand der Berechtigung group.&lt;name&gt; (LuckPerms). */
   private String groupOf(Player p) {
      ConfigurationSection gs = this.getConfig().getConfigurationSection("groups");
      if (gs != null) {
         for (String g : gs.getKeys(false)) {
            if (p.hasPermission("group." + g)) {
               return g;
            }
         }
      }
      return "default";
   }

   private int orderOf(String group) {
      ConfigurationSection gs = this.getConfig().getConfigurationSection("groups");
      int i = 0;
      if (gs != null) {
         for (String g : gs.getKeys(false)) {
            if (g.equals(group)) {
               return i;
            }
            i++;
         }
      }
      return 99;
   }

   private static void addLayer(List<ConfigurationSection> chain, ConfigurationSection sec, String group) {
      if (sec == null) {
         return;
      }
      ConfigurationSection g = sec.getConfigurationSection("groups." + group);
      if (g != null) {
         chain.add(g);
      }
      chain.add(sec);
   }

   private List<ConfigurationSection> chain(Player p, String group) {
      List<ConfigurationSection> chain = new ArrayList<>();
      String gw = this.groupWorld(p.getWorld());
      addLayer(chain, this.worldFile(gw), group);
      ConfigurationSection ws = this.getConfig().getConfigurationSection("worlds." + gw);
      addLayer(chain, ws, group);
      if (!gw.equals(p.getWorld().getName())) {
         addLayer(chain, this.getConfig().getConfigurationSection("worlds." + p.getWorld().getName()), group);
      }
      ConfigurationSection gs = this.getConfig().getConfigurationSection("groups." + group);
      if (gs != null) {
         chain.add(gs);
      }
      ConfigurationSection def = this.getConfig().getConfigurationSection("default");
      if (def != null) {
         chain.add(def);
      }
      chain.add(this.getConfig());
      return chain;
   }

   private static ConfigurationSection find(List<ConfigurationSection> chain, String key) {
      for (ConfigurationSection s : chain) {
         if (s.contains(key)) {
            return s;
         }
      }
      return null;
   }

   private static List<String> lines(List<ConfigurationSection> chain, String key) {
      ConfigurationSection s = find(chain, key);
      if (s == null) {
         return new ArrayList<>();
      }
      if (s.isList(key)) {
         return s.getStringList(key);
      }
      List<String> one = new ArrayList<>();
      one.add(s.getString(key, ""));
      return one;
   }

   private static String string(List<ConfigurationSection> chain, String key, String def) {
      ConfigurationSection s = find(chain, key);
      return s == null ? def : s.getString(key, def);
   }

   private static boolean bool(List<ConfigurationSection> chain, String key, boolean def) {
      ConfigurationSection s = find(chain, key);
      return s == null ? def : s.getBoolean(key, def);
   }

   // ------------------------------------------------------------------
   // Platzhalter und Rendern
   // ------------------------------------------------------------------

   private int worldOnline(Player p) {
      String gw = this.groupWorld(p.getWorld());
      int n = 0;
      for (Player o : Bukkit.getOnlinePlayers()) {
         if (this.groupWorld(o.getWorld()).equals(gw)) {
            n++;
         }
      }
      return n;
   }

   private String fill(String text, Player p, String group) {
      String rank = this.getConfig().getString("groups." + group + ".display", group);
      String prefix = this.getConfig().getString("groups." + group + ".prefix", "");
      String out = text
         .replace("<player>", p.getName())
         .replace("<world>", this.groupWorld(p.getWorld()))
         .replace("<dimension>", p.getWorld().getName())
         .replace("<online>", Integer.toString(Bukkit.getOnlinePlayers().size()))
         .replace("<world-online>", Integer.toString(this.worldOnline(p)))
         .replace("<max>", Integer.toString(Bukkit.getMaxPlayers()))
         .replace("<group>", group)
         .replace("<rank>", rank)
         .replace("<prefix>", prefix)
         .replace("<ping>", Integer.toString(p.getPing()))
         .replace("<time>", LocalTime.now().format(TIME))
         .replace("<x>", Integer.toString(p.getLocation().getBlockX()))
         .replace("<y>", Integer.toString(p.getLocation().getBlockY()))
         .replace("<z>", Integer.toString(p.getLocation().getBlockZ()));
      if (out.indexOf('%') >= 0 && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
         try {
            out = PlaceholderAPI.setPlaceholders(p, out);
         } catch (Throwable ignored) {
         }
      }
      return legacyToMini(out);
   }

   private Component render(String text, Player p, String group) {
      String filled = this.fill(text, p, group);
      try {
         return MM.deserialize(filled);
      } catch (RuntimeException ex) {
         return Component.text(filled);
      }
   }

   /** Wandelt Paragraph-Farbcodes (z.B. aus PlaceholderAPI) in MiniMessage-Tags um. */
   static String legacyToMini(String s) {
      if (s.indexOf('§') < 0) {
         return s;
      }
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c != '§' || i + 1 >= s.length()) {
            sb.append(c);
            continue;
         }
         char k = Character.toLowerCase(s.charAt(i + 1));
         if (k == 'x' && i + 13 < s.length() + 0 && s.length() >= i + 14) {
            StringBuilder hex = new StringBuilder();
            boolean ok = true;
            for (int j = 0; j < 6; j++) {
               int at = i + 2 + j * 2;
               if (s.charAt(at) != '§') {
                  ok = false;
                  break;
               }
               hex.append(s.charAt(at + 1));
            }
            if (ok) {
               sb.append("<#").append(hex).append('>');
               i += 13;
               continue;
            }
         }
         String tag = switch (k) {
            case '0' -> "<black>";
            case '1' -> "<dark_blue>";
            case '2' -> "<dark_green>";
            case '3' -> "<dark_aqua>";
            case '4' -> "<dark_red>";
            case '5' -> "<dark_purple>";
            case '6' -> "<gold>";
            case '7' -> "<gray>";
            case '8' -> "<dark_gray>";
            case '9' -> "<blue>";
            case 'a' -> "<green>";
            case 'b' -> "<aqua>";
            case 'c' -> "<red>";
            case 'd' -> "<light_purple>";
            case 'e' -> "<yellow>";
            case 'f' -> "<white>";
            case 'l' -> "<bold>";
            case 'm' -> "<strikethrough>";
            case 'n' -> "<underlined>";
            case 'o' -> "<italic>";
            case 'k' -> "<obfuscated>";
            case 'r' -> "<reset>";
            default -> "";
         };
         sb.append(tag);
         i++;
      }
      return sb.toString();
   }

   // ------------------------------------------------------------------
   // Anwenden
   // ------------------------------------------------------------------

   private void applyAll() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         try {
            this.apply(p);
         } catch (RuntimeException ex) {
            this.getLogger().warning("[tab] Fehler bei " + p.getName() + ": " + ex);
         }
      }
   }

   private void apply(Player p) {
      String group = this.groupOf(p);
      List<ConfigurationSection> chain = this.chain(p, group);

      Component header = this.render(String.join("\n", lines(chain, "header")), p, group);
      Component footer = this.render(String.join("\n", lines(chain, "footer")), p, group);
      p.sendPlayerListHeaderAndFooter(header, footer);

      String gw = this.groupWorld(p.getWorld());
      if (this.getConfig().getBoolean("separate-lists", true)) {
         this.updateListing(p, gw);
      } else {
         this.showAll(p);
      }

      String mode = this.getConfig().getString("prefix-mode", "team").toLowerCase(Locale.ROOT);
      boolean sort = this.getConfig().getBoolean("sort-by-group", true);
      boolean sidebar = bool(chain, "sidebar.enabled", true) && !this.boardOff.contains(p.getUniqueId());
      boolean teams = sort || mode.equals("team");

      if (mode.equals("list")) {
         String prefix = this.getConfig().getString("groups." + group + ".prefix", "");
         p.playerListName(prefix.isEmpty() ? null : this.render(prefix + p.getName(), p, group));
      } else {
         p.playerListName(null);
      }

      if (!sidebar && !teams) {
         if (this.boards.remove(p.getUniqueId()) != null) {
            p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
         }
         return;
      }
      Scoreboard sb = this.boards.get(p.getUniqueId());
      if (sb == null) {
         sb = Bukkit.getScoreboardManager().getNewScoreboard();
         this.boards.put(p.getUniqueId(), sb);
      }
      if (p.getScoreboard() != sb) {
         p.setScoreboard(sb);
      }
      if (teams) {
         this.syncTeams(sb, mode.equals("team"));
      }
      if (sidebar) {
         this.updateSidebar(sb, p, group, chain);
      } else {
         Objective o = sb.getObjective("ntab");
         if (o != null) {
            o.unregister();
         }
      }
   }

   private void syncTeams(Scoreboard sb, boolean withPrefix) {
      for (Player o : Bukkit.getOnlinePlayers()) {
         String g = this.groupOf(o);
         int order = this.orderOf(g);
         String abbr = g.length() > 10 ? g.substring(0, 10) : g;
         String tn = String.format("nt%02d%s", order, abbr);
         Team t = sb.getTeam(tn);
         if (t == null) {
            t = sb.registerNewTeam(tn);
         }
         if (withPrefix) {
            String prefix = this.getConfig().getString("groups." + g + ".prefix", "");
            t.prefix(prefix.isEmpty() ? Component.empty() : this.render(prefix, o, g));
            String color = this.getConfig().getString("groups." + g + ".name-color", "");
            if (!color.isEmpty()) {
               NamedTextColor c = NamedTextColor.NAMES.value(color.toLowerCase(Locale.ROOT));
               if (c != null) {
                  t.color(c);
               }
            }
         }
         if (!t.hasEntry(o.getName())) {
            t.addEntry(o.getName());
         }
      }
   }

   private static Method nfBlank;
   private static Method scoreFormat;
   private static boolean nfTried;

   private static void blank(Score sc) {
      try {
         if (!nfTried) {
            nfTried = true;
            Class<?> nf = Class.forName("io.papermc.paper.scoreboard.numbers.NumberFormat");
            nfBlank = nf.getMethod("blank");
            scoreFormat = Score.class.getMethod("numberFormat", nf);
         }
         if (scoreFormat != null) {
            scoreFormat.invoke(sc, nfBlank.invoke(null));
         }
      } catch (Throwable ex) {
         scoreFormat = null;
      }
   }

   private void updateSidebar(Scoreboard sb, Player p, String group, List<ConfigurationSection> chain) {
      Component title = this.render(string(chain, "sidebar.title", "<aqua>NEPTUN"), p, group);
      Objective obj = sb.getObjective("ntab");
      if (obj == null) {
         obj = sb.registerNewObjective("ntab", Criteria.DUMMY, title);
         obj.setDisplaySlot(DisplaySlot.SIDEBAR);
      } else {
         obj.displayName(title);
      }
      List<String> ls = lines(chain, "sidebar.lines");
      if (ls.size() > ENTRIES.length) {
         ls = ls.subList(0, ENTRIES.length);
      }
      for (int i = 0; i < ENTRIES.length; i++) {
         Team t = sb.getTeam("nl" + i);
         if (i < ls.size()) {
            if (t == null) {
               t = sb.registerNewTeam("nl" + i);
               t.addEntry(ENTRIES[i]);
            }
            t.prefix(this.render(ls.get(i), p, group));
            Score sc = obj.getScore(ENTRIES[i]);
            sc.setScore(ls.size() - i);
            blank(sc);
         } else if (t != null) {
            t.unregister();
            sb.resetScores(ENTRIES[i]);
         }
      }
   }

   // ------------------------------------------------------------------
   // Getrennte Tab-Listen pro Welt (Nether/End gehoeren zur Haupt-Welt)
   // ------------------------------------------------------------------

   private void initListing() {
      if (this.listChecked) {
         return;
      }
      this.listChecked = true;
      try {
         this.listM = Player.class.getMethod("listPlayer", Player.class);
         this.unlistM = Player.class.getMethod("unlistPlayer", Player.class);
      } catch (NoSuchMethodException ex) {
         this.listM = null;
         this.unlistM = null;
      }
   }

   private void setListed(Player viewer, Player other, boolean listed) {
      this.initListing();
      if (this.listM == null) {
         if (!this.listWarned) {
            this.listWarned = true;
            this.getLogger().warning("[tab] Diese Server-Version kann Spieler nicht aus der Tab-Liste ausblenden (separate-lists wirkt nicht).");
         }
         return;
      }
      try {
         (listed ? this.listM : this.unlistM).invoke(viewer, other);
      } catch (ReflectiveOperationException | RuntimeException ex) {
         this.getLogger().warning("[tab] Tab-Liste: " + ex);
      }
   }

   private void updateListing(Player viewer, String gw) {
      Set<UUID> hid = this.unlisted.computeIfAbsent(viewer.getUniqueId(), k -> new HashSet<>());
      for (Player o : Bukkit.getOnlinePlayers()) {
         if (o.equals(viewer)) {
            continue;
         }
         boolean want = this.groupWorld(o.getWorld()).equals(gw);
         boolean hidden = hid.contains(o.getUniqueId());
         if (want && hidden) {
            this.setListed(viewer, o, true);
            hid.remove(o.getUniqueId());
         } else if (!want && !hidden) {
            this.setListed(viewer, o, false);
            hid.add(o.getUniqueId());
         }
      }
   }

   private void showAll(Player viewer) {
      Set<UUID> hid = this.unlisted.get(viewer.getUniqueId());
      if (hid == null || hid.isEmpty()) {
         return;
      }
      for (UUID id : new ArrayList<>(hid)) {
         Player o = Bukkit.getPlayer(id);
         if (o != null) {
            this.setListed(viewer, o, true);
         }
      }
      hid.clear();
   }

   // ------------------------------------------------------------------
   // Seitenleiste ein/aus (pro Spieler gemerkt)
   // ------------------------------------------------------------------

   private File offFile() {
      return new File(this.getDataFolder(), "board-off.yml");
   }

   private void loadBoardOff() {
      YamlConfiguration y = YamlConfiguration.loadConfiguration(this.offFile());
      for (String s : y.getStringList("off")) {
         try {
            this.boardOff.add(UUID.fromString(s));
         } catch (IllegalArgumentException ignored) {
         }
      }
   }

   private void saveBoardOff() {
      YamlConfiguration y = new YamlConfiguration();
      List<String> l = new ArrayList<>();
      for (UUID id : this.boardOff) {
         l.add(id.toString());
      }
      y.set("off", l);
      try {
         y.save(this.offFile());
      } catch (IOException ex) {
         this.getLogger().warning("[tab] board-off.yml: " + ex.getMessage());
      }
   }

   // ------------------------------------------------------------------
   // Befehl
   // ------------------------------------------------------------------

   private void say(CommandSender s, String mini) {
      s.sendMessage(MM.deserialize(mini));
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
      if (sub.equals("board") || sub.equals("sidebar")) {
         if (!(sender instanceof Player p)) {
            this.say(sender, "<red>Nur im Spiel.");
            return true;
         }
         if (this.boardOff.remove(p.getUniqueId())) {
            this.say(p, "<green>Seitenleiste an.");
         } else {
            this.boardOff.add(p.getUniqueId());
            this.say(p, "<yellow>Seitenleiste aus. Mit /ntab board wieder an.");
         }
         this.saveBoardOff();
         this.apply(p);
         return true;
      }
      if (!sender.hasPermission("neptuntab.admin")) {
         this.say(sender, "<aqua>/ntab board <gray>- Seitenleiste ein/aus");
         return true;
      }
      if (sub.equals("reload")) {
         this.reloadConfig();
         this.onReload();
         this.say(sender, "<green>NeptunTab wurde neu geladen (config.yml und alle worlds/<name>/tab.yml).");
         return true;
      }
      if (sub.equals("info") && sender instanceof Player p) {
         String g = this.groupOf(p);
         this.say(p, "<gray>Gruppe: <white>" + g + "<gray> | Welt: <white>" + this.groupWorld(p.getWorld())
            + "<gray> | Datei: <white>worlds/" + this.groupWorld(p.getWorld()) + "/tab.yml");
         return true;
      }
      this.say(sender, "<aqua>/ntab reload <gray>- alles neu laden");
      this.say(sender, "<aqua>/ntab info <gray>- deine Gruppe und Welt-Datei");
      this.say(sender, "<aqua>/ntab board <gray>- Seitenleiste ein/aus");
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
      List<String> out = new ArrayList<>();
      if (args.length == 1) {
         for (String s : List.of("board", "reload", "info")) {
            if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
               out.add(s);
            }
         }
      }
      return out;
   }
}
