/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  org.bukkit.Bukkit
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.InventoryHolder
 */
package de.neptun.pvp.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class PvpHolder
implements InventoryHolder {
    private final Type type;
    private String data;
    private Inventory inventory;

    private PvpHolder(Type type, String string) {
        this.type = type;
        this.data = string;
    }

    public static Inventory create(Type type, String string, int n, Component component) {
        Inventory inventory;
        PvpHolder pvpHolder = new PvpHolder(type, string);
        pvpHolder.inventory = inventory = Bukkit.createInventory((InventoryHolder)pvpHolder, (int)n, (Component)component);
        return inventory;
    }

    public Type type() {
        return this.type;
    }

    public void setData(String string) {
        this.data = string;
    }

    public String data() {
        return this.data;
    }

    public Inventory getInventory() {
        return this.inventory;
    }

    public static enum Type {
        KITROOM,
        KITROOM_ADMIN,
        DUEL_SELECT,
        DUEL_ADMIN_SELECT,
        DUEL_EDIT,
        PARTY;

    }
}

