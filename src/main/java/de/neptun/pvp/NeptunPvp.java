/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  org.bukkit.Location
 *  org.bukkit.NamespacedKey
 *  org.bukkit.World
 *  org.bukkit.command.CommandExecutor
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.PluginCommand
 *  org.bukkit.command.TabCompleter
 *  org.bukkit.configuration.Configuration
 *  org.bukkit.configuration.ConfigurationSection
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Player
 *  org.bukkit.event.Listener
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.plugin.java.JavaPlugin
 */
package de.neptun.pvp;

import de.neptun.pvp.area.AreaManager;
import de.neptun.pvp.commands.DuelCommand;
import de.neptun.pvp.commands.GatedCommand;
import de.neptun.pvp.commands.StatsCommand;
import de.neptun.pvp.stats.StatsManager;
import de.neptun.pvp.commands.KitroomCommand;
import de.neptun.pvp.commands.KitsCommand;
import de.neptun.pvp.commands.PartyCommand;
import de.neptun.pvp.commands.PvpCommand;
import de.neptun.pvp.commands.TrashCommand;
import de.neptun.pvp.duel.DuelManager;
import de.neptun.pvp.duel.MatchManager;
import de.neptun.pvp.kit.KitManager;
import de.neptun.pvp.kitroom.KitroomManager;
import de.neptun.pvp.listener.AreaWandListener;
import de.neptun.pvp.listener.DeathRespawnListener;
import de.neptun.pvp.listener.GuiClickListener;
import de.neptun.pvp.listener.MatchListener;
import de.neptun.pvp.listener.PearlSpawnListener;
import de.neptun.pvp.party.PartyManager;
import de.neptun.pvp.util.Text;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import de.neptun.core.Module;
import org.bukkit.command.Command;

public final class NeptunPvp
extends Module implements TabCompleter {
    private final Map<String, CommandExecutor> executors = new HashMap<String, CommandExecutor>();

    public NeptunPvp(de.neptun.core.NeptunCore host) {
        super(host, "pvp");
    }

    @Override
    public String[] commands() {
        return new String[]{"kitroom", "admin-kitman-kitroom", "duel", "pvpadmin", "party", "kits", "trash", "stats", "pvptop"};
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        CommandExecutor ex = this.executors.get(command.getName().toLowerCase(Locale.ROOT));
        return ex != null && ex.onCommand(sender, command, label, args);
    }

    @Override
    public java.util.List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        CommandExecutor ex = this.executors.get(command.getName().toLowerCase(Locale.ROOT));
        if (ex instanceof TabCompleter tc) {
            return tc.onTabComplete(sender, command, alias, args);
        }
        return java.util.List.of();
    }

    private YamlConfiguration messages;
    private NamespacedKey spawnKey;
    private NamespacedKey modeKey;
    private NamespacedKey wandKey;
    private AreaManager areas;
    private KitroomManager kitroom;
    private DuelManager duels;
    private PartyManager parties;
    private KitManager kits;
    private MatchManager matches;
    private StatsManager stats;
    private File togglesFile;
    private YamlConfiguration toggles = new YamlConfiguration();
    public static final java.util.List<String> FEATURES = java.util.List.of("duel", "party", "kits", "kitroom", "trash", "stats");
    private File worldsFile;
    private List<String> enabledWorlds = new ArrayList<String>();
    private File spawnsFile;
    private final Map<String, Location> spawns = new HashMap<String, Location>();

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        this.loadMessages();
        this.loadWorlds();
        this.loadSpawns();
        this.togglesFile = new File(this.getDataFolder(), "toggles.yml");
        this.toggles = YamlConfiguration.loadConfiguration((File)this.togglesFile);
        this.spawnKey = new NamespacedKey(this.host(), "spawn_pearl");
        this.modeKey = new NamespacedKey(this.host(), "duel_mode");
        this.wandKey = new NamespacedKey(this.host(), "area_wand");
        this.kitroom = new KitroomManager(this);
        this.duels = new DuelManager(this);
        this.parties = new PartyManager(this);
        this.kits = new KitManager(this);
        this.matches = new MatchManager(this);
        this.stats = new StatsManager(this);
        this.areas = new AreaManager(this);
        DuelCommand duelCommand = new DuelCommand(this);
        this.register("kitroom", new GatedCommand(this, "kitroom", new KitroomCommand(this, false)));
        this.register("admin-kitman-kitroom", new KitroomCommand(this, true));
        this.register("duel", (CommandExecutor)new GatedCommand(this, "duel", duelCommand));
        this.register("pvpadmin", (CommandExecutor)new PvpCommand(this, duelCommand));
        this.register("party", (CommandExecutor)new GatedCommand(this, "party", new PartyCommand(this)));
        this.register("kits", (CommandExecutor)new GatedCommand(this, "kits", new KitsCommand(this)));
        this.register("trash", new GatedCommand(this, "trash", new TrashCommand(this)));
        this.register("stats", new GatedCommand(this, "stats", new StatsCommand(this, false)));
        this.register("pvptop", new GatedCommand(this, "stats", new StatsCommand(this, true)));
        this.getServer().getPluginManager().registerEvents((Listener)new GuiClickListener(this), this.host());
        this.getServer().getPluginManager().registerEvents((Listener)new PearlSpawnListener(this), this.host());
        this.getServer().getPluginManager().registerEvents((Listener)new MatchListener(this), this.host());
        this.getServer().getPluginManager().registerEvents((Listener)new DeathRespawnListener(this), this.host());
        this.getServer().getPluginManager().registerEvents((Listener)new AreaWandListener(this), this.host());
        this.areas.start();
    }

    @Override
    public void onReload() {
        super.onReload();
        this.loadMessages();
    }

    @Override
    public void onDisable() {
        if (this.stats != null) {
            this.stats.saveIfDirty();
        }
        if (this.matches != null) {
            this.matches.endAll();
        }
        if (this.areas != null) {
            this.areas.shutdown();
        }
    }

    private void register(String string, CommandExecutor commandExecutor) {
        this.executors.put(string, commandExecutor);
    }

    private void loadMessages() {
        File file = new File(this.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            this.saveResource("messages.yml", false);
        }
        this.messages = YamlConfiguration.loadConfiguration((File)file);
        try (InputStream inputStream = this.host().getResource("modules/pvp/messages.yml");){
            if (inputStream != null) {
                this.messages.setDefaults((Configuration)YamlConfiguration.loadConfiguration((Reader)new InputStreamReader(inputStream, StandardCharsets.UTF_8)));
            }
        }
        catch (IOException iOException) {
            // empty catch block
        }
    }

    private String format(String string, String ... stringArray) {
        String string2 = this.messages.getString(string);
        if (string2 == null) {
            string2 = string;
        }
        int n = 0;
        while (n + 1 < stringArray.length) {
            string2 = string2.replace(stringArray[n], stringArray[n + 1]);
            n = (byte)(n + 2);
        }
        return string2;
    }

    public String str(String string, String ... stringArray) {
        return this.format(string, stringArray);
    }

    public Component raw(String string, String ... stringArray) {
        return Text.c(this.format(string, stringArray));
    }

    public Component msg(String string, String ... stringArray) {
        return Text.c(this.messages.getString("prefix", "") + this.format(string, stringArray));
    }

    public void send(CommandSender commandSender, String string, String ... stringArray) {
        commandSender.sendMessage(this.msg(string, stringArray));
    }

    private void loadWorlds() {
        this.worldsFile = new File(this.getDataFolder(), "worlds.yml");
        YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)this.worldsFile);
        this.enabledWorlds = new ArrayList<String>(yamlConfiguration.getStringList("enabled-worlds"));
    }

    private void loadSpawns() {
        this.spawnsFile = new File(this.getDataFolder(), "spawns.yml");
        YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)this.spawnsFile);
        ConfigurationSection configurationSection = yamlConfiguration.getConfigurationSection("spawns");
        if (configurationSection != null) {
            for (String string : configurationSection.getKeys(false)) {
                Location location = configurationSection.getLocation(string);
                if (location == null || location.getWorld() == null) continue;
                this.spawns.put(location.getWorld().getName().toLowerCase(Locale.ROOT), location);
            }
        }
    }

    private void saveSpawns() {
        YamlConfiguration yamlConfiguration = new YamlConfiguration();
        int n = 0;
        for (Location location : this.spawns.values()) {
            yamlConfiguration.set("spawns.s" + n++, (Object)location);
        }
        try {
            yamlConfiguration.save(this.spawnsFile);
        }
        catch (IOException iOException) {
            this.getLogger().severe("spawns.yml konnte nicht gespeichert werden: " + iOException.getMessage());
        }
    }

    public Location spawnFor(World world) {
        return world == null ? null : this.spawns.get(world.getName().toLowerCase(Locale.ROOT));
    }

    public void setSpawn(Location location) {
        this.spawns.put(location.getWorld().getName().toLowerCase(Locale.ROOT), location.clone());
        this.saveSpawns();
    }

    public boolean clearSpawn(World world) {
        boolean bl;
        boolean bl2 = bl = this.spawns.remove(world.getName().toLowerCase(Locale.ROOT)) != null;
        if (bl) {
            this.saveSpawns();
        }
        return bl;
    }

    public List<String> enabledWorlds() {
        return new ArrayList<String>(this.enabledWorlds);
    }

    public void setEnabledWorlds(List<String> list) {
        this.enabledWorlds = new ArrayList<String>(list);
        YamlConfiguration yamlConfiguration = new YamlConfiguration();
        yamlConfiguration.set("enabled-worlds", this.enabledWorlds);
        try {
            yamlConfiguration.save(this.worldsFile);
        }
        catch (IOException iOException) {
            this.getLogger().severe("worlds.yml konnte nicht gespeichert werden: " + iOException.getMessage());
        }
    }

    public boolean worldAllowed(World world) {
        if (this.enabledWorlds.isEmpty()) {
            return this.getConfig().getBoolean("world.allow-all-when-empty", false);
        }
        for (String string : this.enabledWorlds) {
            if (!string.equalsIgnoreCase(world.getName())) continue;
            return true;
        }
        return false;
    }

    public boolean checkWorld(CommandSender commandSender) {
        if (!(commandSender instanceof Player)) {
            return true;
        }
        Player player = (Player)commandSender;
        if (this.worldAllowed(player.getWorld())) {
            return true;
        }
        this.send(commandSender, this.enabledWorlds.isEmpty() ? "general.no-world-set" : "general.wrong-world", new String[0]);
        return false;
    }

    public NamespacedKey spawnKey() {
        return this.spawnKey;
    }

    public NamespacedKey wandKey() {
        return this.wandKey;
    }

    public AreaManager areas() {
        return this.areas;
    }

    public NamespacedKey modeKey() {
        return this.modeKey;
    }

    public KitroomManager kitroom() {
        return this.kitroom;
    }

    public DuelManager duels() {
        return this.duels;
    }

    public PartyManager parties() {
        return this.parties;
    }

    /**
     * Counts a PvP death (kills, deaths, streak) and gives the rewards from the config.
     * killer = null for deaths without a player (fall, lava ...).
     */
    public void recordDeath(Player victim, Player killer, boolean inDuel) {
        if (!this.featureOn("stats")) {
            return;
        }
        int streak = this.stats.death(victim.getUniqueId(), killer == null ? null : killer.getUniqueId());
        if (killer == null || killer.equals(victim)) {
            return;
        }
        if (!inDuel || this.getConfig().getBoolean("rewards.in-duels", false)) {
            if (this.getConfig().getBoolean("rewards.heal-on-kill", true)) {
                org.bukkit.attribute.AttributeInstance max = killer.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                killer.setHealth(max != null ? max.getValue() : 20.0);
                killer.setFoodLevel(20);
            }
            int hearts = this.getConfig().getInt("rewards.absorption-hearts", 0);
            if (hearts > 0) {
                killer.setAbsorptionAmount(hearts * 2.0);
            }
        }
        int every = this.getConfig().getInt("rewards.streak-announce-every", 5);
        if (every > 0 && streak >= every && streak % every == 0) {
            for (Player other : killer.getWorld().getPlayers()) {
                this.send(other, "stats.streak", "%player%", killer.getName(), "%streak%", String.valueOf(streak));
            }
        }
    }

    public StatsManager stats() {
        return this.stats;
    }

    /** Master switch (/pvpadmin on|off). Off = no duels, kits, stats ... and nothing is changed on join/respawn. */
    public boolean enabled() {
        return this.toggles.getBoolean("enabled", this.getConfig().getBoolean("enabled", true));
    }

    public void setEnabled(boolean on) {
        this.toggles.set("enabled", on);
        this.saveToggles();
        if (!on && this.matches != null) {
            this.matches.endAll();
        }
    }

    /** Is a part (duel, party, kits, kitroom, trash, stats) on? Master switch included. */
    public boolean featureOn(String feature) {
        return this.enabled() && this.toggles.getBoolean("features." + feature, this.getConfig().getBoolean("features." + feature, true));
    }

    public void setFeature(String feature, boolean on) {
        this.toggles.set("features." + feature, on);
        this.saveToggles();
        if (!on && feature.equals("duel") && this.matches != null) {
            this.matches.endAll();
        }
    }

    private void saveToggles() {
        try {
            this.toggles.save(this.togglesFile);
        }
        catch (IOException iOException) {
            this.getLogger().severe("toggles.yml konnte nicht gespeichert werden: " + iOException.getMessage());
        }
    }

    public KitManager kits() {
        return this.kits;
    }

    public MatchManager matches() {
        return this.matches;
    }
}

