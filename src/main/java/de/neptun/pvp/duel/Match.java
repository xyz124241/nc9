/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.format.NamedTextColor
 *  net.kyori.adventure.text.format.TextColor
 *  net.kyori.adventure.title.Title
 *  org.bukkit.Bukkit
 *  org.bukkit.GameMode
 *  org.bukkit.Location
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.potion.PotionEffect
 *  org.bukkit.scheduler.BukkitRunnable
 *  org.bukkit.scheduler.BukkitTask
 */
package de.neptun.pvp.duel;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.area.BlockSnapshot;
import de.neptun.pvp.area.Entities;
import de.neptun.pvp.duel.DuelMode;
import de.neptun.pvp.duel.MatchManager;
import de.neptun.pvp.util.Items;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

public class Match {
    private final NeptunPvp plugin;
    private final MatchManager manager;
    private final DuelMode mode;
    private final DuelMode.Slot slot;
    private final boolean ffa;
    private final List<Set<UUID>> teams = new ArrayList<Set<UUID>>();
    private final Set<UUID> alive = new LinkedHashSet<UUID>();
    private final Set<UUID> participants = new LinkedHashSet<UUID>();
    private final Map<UUID, PlayerState> saved = new HashMap<UUID, PlayerState>();
    private boolean frozen = true;
    private boolean finished = false;
    private boolean closed = false;
    private BukkitTask countdown;

    Match(NeptunPvp pvpPlugin, MatchManager matchManager, DuelMode duelMode, DuelMode.Slot slot, boolean bl) {
        this.plugin = pvpPlugin;
        this.manager = matchManager;
        this.mode = duelMode;
        this.slot = slot;
        this.ffa = bl;
    }

    public boolean isFrozen() {
        return this.frozen;
    }

    public boolean isFinished() {
        return this.finished;
    }

    public boolean isFfa() {
        return this.ffa;
    }

    public boolean isAlive(UUID uUID) {
        return this.alive.contains(uUID);
    }

    public boolean sameTeam(UUID uUID, UUID uUID2) {
        for (Set<UUID> set : this.teams) {
            if (!set.contains(uUID) || !set.contains(uUID2)) continue;
            return true;
        }
        return false;
    }

    void start(List<List<Player>> list) {
        this.slot.setBusy(true);
        Location location = this.center();
        for (int i = 0; i < list.size(); ++i) {
            LinkedHashSet<UUID> linkedHashSet = new LinkedHashSet<UUID>();
            for (Player player : list.get(i)) {
                UUID uUID = player.getUniqueId();
                linkedHashSet.add(uUID);
                this.alive.add(uUID);
                this.participants.add(uUID);
                this.manager.register(uUID, this);
                this.saved.put(uUID, new PlayerState(Items.snapshot(player), player.getLocation(), player.getGameMode(), player.getHealth(), player.getFoodLevel(), player.getSaturation(), new ArrayList<PotionEffect>(player.getActivePotionEffects())));
                this.prepare(player);
                Location location2 = this.ffa ? location : (i == 0 ? this.slot.getSpawn1() : this.slot.getSpawn2());
                player.teleport(location2);
            }
            this.teams.add(linkedHashSet);
        }
        this.broadcast("match.start", "%mode%", this.mode.getName());
        this.startCountdown();
    }

    private Location center() {
        Location location = this.slot.getSpawn1();
        Location location2 = this.slot.getSpawn2();
        return location.getWorld() != null && location.getWorld().equals((Object)location2.getWorld()) ? new Location(location.getWorld(), (location.getX() + location2.getX()) / 2.0, Math.max(location.getY(), location2.getY()), (location.getZ() + location2.getZ()) / 2.0, location.getYaw(), location.getPitch()) : location;
    }

    private void prepare(Player player) {
        player.closeInventory();
        player.leaveVehicle();
        player.setGameMode(GameMode.SURVIVAL);
        for (PotionEffect potionEffect : player.getActivePotionEffects()) {
            player.removePotionEffect(potionEffect.getType());
        }
        Match.setHealthSafe(player, 20.0);
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        player.setFireTicks(0);
        player.setFallDistance(0.0f);
        Items.apply(player, this.mode.getKit());
    }

    private void startCountdown() {
        final int n = this.plugin.getConfig().getInt("match.countdown-seconds", 3);
        if (n <= 0) {
            this.frozen = false;
        } else {
            this.countdown = new BukkitRunnable(){
                int t;
                {
                    this.t = n;
                }

                public void run() {
                    if (Match.this.finished) {
                        this.cancel();
                    } else if (this.t <= 0) {
                        Match.this.frozen = false;
                        for (UUID uUID : Match.this.alive) {
                            Player player = Bukkit.getPlayer((UUID)uUID);
                            if (player == null) continue;
                            player.showTitle(Title.title((Component)Match.this.plugin.raw("match.go", new String[0]), (Component)Component.empty()));
                        }
                        this.cancel();
                    } else {
                        for (UUID uUID : Match.this.alive) {
                            Player player = Bukkit.getPlayer((UUID)uUID);
                            if (player == null) continue;
                            player.showTitle(Title.title((Component)Component.text((int)this.t, (TextColor)NamedTextColor.WHITE), (Component)Component.empty()));
                        }
                        --this.t;
                    }
                }
            }.runTaskTimer(this.plugin.host(), 20L, 20L);
        }
    }

    public void eliminate(Player player, boolean bl, String string) {
        UUID uUID = player.getUniqueId();
        if (this.alive.remove(uUID)) {
            if (!this.finished) {
                if (string != null) {
                    this.broadcast("match.killed", "%player%", player.getName(), "%killer%", string);
                } else {
                    this.broadcast("match.eliminated", "%player%", player.getName());
                }
            }
            this.restore(player, bl);
            this.manager.unregister(uUID);
            if (!this.finished) {
                this.checkEnd();
            }
        }
    }

    private void checkEnd() {
        long l = this.teams.stream().filter(set -> set.stream().anyMatch(this.alive::contains)).count();
        if (l <= 1L) {
            this.finish();
        }
    }

    private void finish() {
        this.finished = true;
        this.frozen = false;
        if (this.countdown != null) {
            this.countdown.cancel();
        }
        if (this.alive.isEmpty()) {
            this.broadcast("match.draw", new String[0]);
        } else {
            ArrayList<String> arrayList = new ArrayList<String>();
            for (UUID uUID : this.alive) {
                String string = Bukkit.getOfflinePlayer((UUID)uUID).getName();
                arrayList.add(string == null ? "?" : string);
            }
            this.broadcast("match.winner", "%winners%", String.join((CharSequence)", ", arrayList));
        }
        List<UUID> winners = new ArrayList<UUID>(this.alive);
        List<UUID> losers = new ArrayList<UUID>(this.participants);
        losers.removeAll(winners);
        this.plugin.stats().duelResult(winners, losers);
        long l = this.plugin.getConfig().getLong("match.end-delay-seconds", 3L) * 20L;
        Bukkit.getScheduler().runTaskLater(this.plugin.host(), () -> {
            for (UUID uUID : new ArrayList<UUID>(this.alive)) {
                Player player = Bukkit.getPlayer((UUID)uUID);
                this.alive.remove(uUID);
                this.manager.unregister(uUID);
                if (player == null) continue;
                this.restore(player, true);
            }
            this.closeArena();
        }, l);
    }

    /** /duel leave: gives up (counts as a loss). */
    public void forfeit(Player player) {
        this.eliminate(player, true, null);
    }

    public DuelMode mode() {
        return this.mode;
    }

    void abort() {
        this.finished = true;
        if (this.countdown != null) {
            this.countdown.cancel();
        }
        for (UUID uUID : new ArrayList<UUID>(this.alive)) {
            Player player = Bukkit.getPlayer((UUID)uUID);
            this.alive.remove(uUID);
            this.manager.unregister(uUID);
            if (player == null) continue;
            this.restore(player, true);
        }
        this.closeArena();
    }

    private void closeArena() {
        if (!this.closed) {
            this.closed = true;
            BlockSnapshot blockSnapshot = this.slot.getSnapshot();
            if (this.slot.isReset() && blockSnapshot != null) {
                boolean bl = this.plugin.getConfig().getBoolean("area.clear-entities", true);
                if (bl) {
                    Entities.clear(blockSnapshot.region());
                }
                blockSnapshot.restore(this.plugin, this.plugin.getConfig().getInt("area.blocks-per-tick", 25000), () -> {
                    if (bl) {
                        Entities.clear(blockSnapshot.region());
                    }
                    this.slot.setBusy(false);
                });
            } else {
                this.slot.setBusy(false);
            }
        }
    }

    /**
     * Gives the player his old things back. Dead players (real death) get them right after the respawn.
     * bl = teleport now; otherwise he is sent back when he respawns.
     */
    private void restore(Player player, boolean bl) {
        final PlayerState playerState = this.saved.remove(player.getUniqueId());
        if (playerState == null) {
            return;
        }
        Location lobby = this.plugin.duels().getLobby();
        Location destination = lobby != null ? lobby : playerState.location();
        if (player.isDead()) {
            this.manager.setRespawn(player.getUniqueId(), destination);
            this.manager.runAfterRespawn(player.getUniqueId(), () -> this.applyState(player, playerState));
            return;
        }
        this.applyState(player, playerState);
        if (bl) {
            player.teleport(destination);
        } else {
            this.manager.setRespawn(player.getUniqueId(), destination);
        }
    }

    private void applyState(Player player, PlayerState playerState) {
        for (PotionEffect potionEffect : player.getActivePotionEffects()) {
            player.removePotionEffect(potionEffect.getType());
        }
        player.setFireTicks(0);
        player.setFallDistance(0.0f);
        Items.apply(player, playerState.items());
        player.setGameMode(playerState.gameMode());
        Match.setHealthSafe(player, playerState.health());
        player.setFoodLevel(playerState.food());
        player.setSaturation(playerState.saturation());
        player.addPotionEffects(playerState.effects());
    }

    private static void setHealthSafe(Player player, double d) {
        try {
            player.setHealth(Math.max(1.0, Math.min(d, 20.0)));
        }
        catch (IllegalArgumentException illegalArgumentException) {
            // empty catch block
        }
    }

    private void broadcast(String string, String ... stringArray) {
        for (UUID uUID : this.participants) {
            Player player = Bukkit.getPlayer((UUID)uUID);
            if (player == null) continue;
            player.sendMessage(this.plugin.msg(string, stringArray));
        }
    }

    private record PlayerState(ItemStack[] items, Location location, GameMode gameMode, double health, int food, float saturation, Collection<PotionEffect> effects) {
    }
}

