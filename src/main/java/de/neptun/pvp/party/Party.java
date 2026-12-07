/*
 * Decompiled with CFR 0.152.
 */
package de.neptun.pvp.party;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public class Party {
    private UUID leader;
    private final Set<UUID> members = new LinkedHashSet<UUID>();
    private String modeKey;
    private boolean ffa;

    public Party(UUID uUID) {
        this.leader = uUID;
        this.members.add(uUID);
    }

    public UUID getLeader() {
        return this.leader;
    }

    public void setLeader(UUID uUID) {
        this.leader = uUID;
    }

    public boolean isLeader(UUID uUID) {
        return this.leader.equals(uUID);
    }

    public Set<UUID> getMembers() {
        return this.members;
    }

    public String getModeKey() {
        return this.modeKey;
    }

    public void setModeKey(String string) {
        this.modeKey = string;
    }

    public boolean isFfa() {
        return this.ffa;
    }

    public void setFfa(boolean bl) {
        this.ffa = bl;
    }
}

