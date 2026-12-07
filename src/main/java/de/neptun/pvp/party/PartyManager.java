/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.event.ClickEvent
 *  net.kyori.adventure.text.event.HoverEventSource
 *  org.bukkit.Bukkit
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 */
package de.neptun.pvp.party;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.duel.DuelMode;
import de.neptun.pvp.party.Party;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEventSource;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class PartyManager {
    private final NeptunPvp plugin;
    private final Map<UUID, Party> byMember = new HashMap<UUID, Party>();
    private final Map<UUID, Invite> invites = new HashMap<UUID, Invite>();

    public PartyManager(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
    }

    public Party get(UUID uUID) {
        return this.byMember.get(uUID);
    }

    public int maxSize() {
        return this.plugin.getConfig().getInt("party.max-size", 8);
    }

    public Party create(Player player) {
        Party party = new Party(player.getUniqueId());
        this.byMember.put(player.getUniqueId(), party);
        return party;
    }

    public void disband(Party party) {
        this.notifyMembers(party, "party.disbanded", new String[0]);
        for (UUID uUID : new ArrayList<UUID>(party.getMembers())) {
            this.byMember.remove(uUID);
        }
        this.invites.values().removeIf(invite -> invite.party() == party);
    }

    public void invite(Party party, Player player, Player player2) {
        this.invites.put(player2.getUniqueId(), new Invite(party, System.currentTimeMillis()));
        this.plugin.send((CommandSender)player, "party.invite-sent", "%player%", player2.getName());
        Component component = this.plugin.msg("party.invite-received", "%player%", player.getName()).clickEvent(ClickEvent.runCommand((String)"/party accept")).hoverEvent((HoverEventSource)Component.text((String)"/party accept"));
        player2.sendMessage(component);
    }

    public void accept(Player player) {
        UUID uUID = player.getUniqueId();
        Invite invite = this.invites.remove(uUID);
        long l = this.plugin.getConfig().getLong("party.invite-timeout-seconds", 60L) * 1000L;
        if (invite == null || System.currentTimeMillis() - invite.time() > l || this.byMember.get(invite.party().getLeader()) != invite.party()) {
            this.plugin.send((CommandSender)player, "party.no-invite", new String[0]);
        } else if (this.byMember.containsKey(uUID)) {
            this.plugin.send((CommandSender)player, "party.already-in-party", new String[0]);
        } else {
            Party party = invite.party();
            if (party.getMembers().size() >= this.maxSize()) {
                this.plugin.send((CommandSender)player, "party.full", new String[0]);
            } else {
                party.getMembers().add(uUID);
                this.byMember.put(uUID, party);
                this.notifyMembers(party, "party.joined", "%player%", player.getName());
            }
        }
    }

    public void kick(Party party, UUID uUID, String string) {
        party.getMembers().remove(uUID);
        this.byMember.remove(uUID);
        this.notifyMembers(party, "party.kicked", "%player%", string);
        Player player = Bukkit.getPlayer((UUID)uUID);
        if (player != null) {
            this.plugin.send((CommandSender)player, "party.you-kicked", new String[0]);
        }
    }

    public void leave(UUID uUID, String string) {
        Party party = this.byMember.remove(uUID);
        if (party != null) {
            party.getMembers().remove(uUID);
            if (!party.getMembers().isEmpty()) {
                this.notifyMembers(party, "party.left", "%player%", string);
                if (party.isLeader(uUID)) {
                    if (this.plugin.getConfig().getBoolean("party.disband-on-leader-leave", false)) {
                        this.disband(party);
                    } else {
                        UUID uUID2 = party.getMembers().iterator().next();
                        party.setLeader(uUID2);
                        String string2 = Bukkit.getOfflinePlayer((UUID)uUID2).getName();
                        this.notifyMembers(party, "party.new-leader", "%player%", string2 == null ? "?" : string2);
                    }
                }
            }
        }
    }

    public void notifyMembers(Party party, String string, String ... stringArray) {
        for (UUID uUID : party.getMembers()) {
            Player player = Bukkit.getPlayer((UUID)uUID);
            if (player == null) continue;
            player.sendMessage(this.plugin.msg(string, stringArray));
        }
    }

    private List<DuelMode> readyModes() {
        ArrayList<DuelMode> arrayList = new ArrayList<DuelMode>();
        for (DuelMode duelMode : this.plugin.duels().all()) {
            if (!duelMode.isReady()) continue;
            arrayList.add(duelMode);
        }
        return arrayList;
    }

    public DuelMode resolveMode(Party party) {
        DuelMode duelMode = this.plugin.duels().get(party.getModeKey());
        if (duelMode != null && duelMode.isReady()) {
            return duelMode;
        }
        List<DuelMode> list = this.readyModes();
        if (list.isEmpty()) {
            party.setModeKey(null);
            return null;
        }
        party.setModeKey(list.get(0).key());
        return list.get(0);
    }

    public void cycleMode(Party party) {
        List<DuelMode> list = this.readyModes();
        if (list.isEmpty()) {
            party.setModeKey(null);
        } else {
            int n = -1;
            for (int i = 0; i < list.size(); ++i) {
                if (!list.get(i).key().equals(party.getModeKey())) continue;
                n = i;
            }
            party.setModeKey(list.get((n + 1) % list.size()).key());
        }
    }

    public void start(Player player, Party party) {
        if (!party.isLeader(player.getUniqueId())) {
            this.plugin.send((CommandSender)player, "party.leader-only", new String[0]);
        } else {
            DuelMode duelMode = this.resolveMode(party);
            if (duelMode == null) {
                this.plugin.send((CommandSender)player, "party.no-mode", new String[0]);
            } else if (this.plugin.matches().isBusy(duelMode)) {
                this.plugin.send((CommandSender)player, "duel.arena-busy", new String[0]);
            } else {
                ArrayList<Player> arrayList = new ArrayList<Player>();
                for (UUID object : party.getMembers()) {
                    Player player2 = Bukkit.getPlayer((UUID)object);
                    if (player2 == null) {
                        this.plugin.send((CommandSender)player, "party.member-offline", new String[0]);
                        return;
                    }
                    if (this.plugin.matches().inMatch(object)) {
                        this.plugin.send((CommandSender)player, "party.member-in-match", new String[0]);
                        return;
                    }
                    arrayList.add(player2);
                }
                if (arrayList.size() < 2) {
                    this.plugin.send((CommandSender)player, "party.too-few", new String[0]);
                } else {
                    ArrayList arrayList2 = new ArrayList();
                    if (party.isFfa()) {
                        for (Player player2 : arrayList) {
                            arrayList2.add(List.of(player2));
                        }
                    } else {
                        Collections.shuffle(arrayList);
                        int n = (arrayList.size() + 1) / 2;
                        arrayList2.add(new ArrayList(arrayList.subList(0, n)));
                        arrayList2.add(new ArrayList(arrayList.subList(n, arrayList.size())));
                    }
                    this.plugin.matches().start(duelMode, arrayList2, party.isFfa());
                }
            }
        }
    }

    public void clearInvite(UUID uUID) {
        this.invites.remove(uUID);
    }

    public HashSet<UUID> allMembers() {
        return new HashSet<UUID>(this.byMember.keySet());
    }

    private record Invite(Party party, long time) {
    }
}

