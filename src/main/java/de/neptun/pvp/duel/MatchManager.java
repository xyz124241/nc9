package de.neptun.pvp.duel;

import de.neptun.pvp.NeptunPvp;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public class MatchManager {
    private final NeptunPvp plugin;
    private final Map<UUID, Match> byPlayer = new HashMap<UUID, Match>();
    private final Map<UUID, Location> respawn = new HashMap<UUID, Location>();
    private final Map<UUID, Runnable> afterRespawn = new HashMap<UUID, Runnable>();

    public MatchManager(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    public Match get(UUID uUID) {
        return this.byPlayer.get(uUID);
    }

    public boolean inMatch(UUID uUID) {
        return this.byPlayer.containsKey(uUID);
    }

    /** No free arena slot (or, with duel.one-match-per-mode, a fight of this mode is running). */
    public boolean isBusy(DuelMode duelMode) {
        if (this.plugin.getConfig().getBoolean("duel.one-match-per-mode", false) && duelMode.anyBusy()) {
            return true;
        }
        return duelMode.freeSlot() == null;
    }

    void register(UUID uUID, Match match) {
        this.byPlayer.put(uUID, match);
    }

    void unregister(UUID uUID) {
        this.byPlayer.remove(uUID);
    }

    public void start(DuelMode duelMode, List<List<Player>> list, boolean bl) {
        DuelMode.Slot slot = duelMode.freeSlot();
        if (slot == null) {
            for (List<Player> team : list) {
                for (Player player : team) {
                    this.plugin.send(player, "duel.arena-busy");
                }
            }
            return;
        }
        new Match(this.plugin, this, duelMode, slot, bl).start(list);
    }

    void setRespawn(UUID uUID, Location location) {
        this.respawn.put(uUID, location);
    }

    public Location pollRespawn(UUID uUID) {
        return this.respawn.remove(uUID);
    }

    /** Runs once, right after the player has respawned (restoring his items after a real death). */
    void runAfterRespawn(UUID uUID, Runnable runnable) {
        this.afterRespawn.put(uUID, runnable);
    }

    public Runnable pollAfterRespawn(UUID uUID) {
        return this.afterRespawn.remove(uUID);
    }

    public int running() {
        return new HashSet<Match>(this.byPlayer.values()).size();
    }

    public void endAll() {
        for (Match match : new HashSet<Match>(this.byPlayer.values())) {
            match.abort();
        }
    }
}
