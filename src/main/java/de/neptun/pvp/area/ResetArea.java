/*
 * Decompiled with CFR 0.152.
 */
package de.neptun.pvp.area;

import de.neptun.pvp.area.BlockSnapshot;
import de.neptun.pvp.area.Region;
import java.util.Locale;

public final class ResetArea {
    private final String name;
    private final Region region;
    private int intervalMinutes;
    private long nextReset;
    private BlockSnapshot snapshot;
    private boolean resetting;

    public ResetArea(String string, Region region, int n, long l, BlockSnapshot blockSnapshot) {
        this.name = string;
        this.region = region;
        this.intervalMinutes = n;
        this.nextReset = l;
        this.snapshot = blockSnapshot;
    }

    public String name() {
        return this.name;
    }

    public String key() {
        return this.name.toLowerCase(Locale.ROOT);
    }

    public Region region() {
        return this.region;
    }

    public int intervalMinutes() {
        return this.intervalMinutes;
    }

    public void setIntervalMinutes(int n) {
        this.intervalMinutes = n;
    }

    public long nextReset() {
        return this.nextReset;
    }

    public void setNextReset(long l) {
        this.nextReset = l;
    }

    public BlockSnapshot snapshot() {
        return this.snapshot;
    }

    public void setSnapshot(BlockSnapshot blockSnapshot) {
        this.snapshot = blockSnapshot;
    }

    public boolean isResetting() {
        return this.resetting;
    }

    public void setResetting(boolean bl) {
        this.resetting = bl;
    }
}

