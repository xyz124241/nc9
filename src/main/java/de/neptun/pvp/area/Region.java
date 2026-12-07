/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Location
 */
package de.neptun.pvp.area;

import org.bukkit.Location;

public final class Region {
    private final String world;
    private final int minX;
    private final int minY;
    private final int minZ;
    private final int maxX;
    private final int maxY;
    private final int maxZ;

    public Region(String string, int n, int n2, int n3, int n4, int n5, int n6) {
        this.world = string;
        this.minX = Math.min(n, n4);
        this.minY = Math.min(n2, n5);
        this.minZ = Math.min(n3, n6);
        this.maxX = Math.max(n, n4);
        this.maxY = Math.max(n2, n5);
        this.maxZ = Math.max(n3, n6);
    }

    public static Region of(Location location, Location location2, int n, int n2) {
        int n3 = Math.max(n, Math.min(n2 - 1, location.getBlockY()));
        int n4 = Math.max(n, Math.min(n2 - 1, location2.getBlockY()));
        return new Region(location.getWorld().getName(), location.getBlockX(), n3, location.getBlockZ(), location2.getBlockX(), n4, location2.getBlockZ());
    }

    public String world() {
        return this.world;
    }

    public int minX() {
        return this.minX;
    }

    public int minY() {
        return this.minY;
    }

    public int minZ() {
        return this.minZ;
    }

    public int maxX() {
        return this.maxX;
    }

    public int maxY() {
        return this.maxY;
    }

    public int maxZ() {
        return this.maxZ;
    }

    public int sizeX() {
        return this.maxX - this.minX + 1;
    }

    public int sizeY() {
        return this.maxY - this.minY + 1;
    }

    public int sizeZ() {
        return this.maxZ - this.minZ + 1;
    }

    public long volume() {
        return (long)this.sizeX() * (long)this.sizeY() * (long)this.sizeZ();
    }

    public boolean contains(Location location) {
        return location.getWorld() != null && location.getWorld().getName().equalsIgnoreCase(this.world) && location.getBlockX() >= this.minX && location.getBlockX() <= this.maxX && location.getBlockY() >= this.minY && location.getBlockY() <= this.maxY && location.getBlockZ() >= this.minZ && location.getBlockZ() <= this.maxZ;
    }

    public String serialize() {
        return this.world + ";" + this.minX + ";" + this.minY + ";" + this.minZ + ";" + this.maxX + ";" + this.maxY + ";" + this.maxZ;
    }

    public static Region parse(String string) {
        if (string == null) {
            return null;
        }
        String[] stringArray = string.split(";");
        if (stringArray.length != 7) {
            return null;
        }
        try {
            return new Region(stringArray[0], Integer.parseInt(stringArray[1]), Integer.parseInt(stringArray[2]), Integer.parseInt(stringArray[3]), Integer.parseInt(stringArray[4]), Integer.parseInt(stringArray[5]), Integer.parseInt(stringArray[6]));
        }
        catch (NumberFormatException numberFormatException) {
            return null;
        }
    }
}

