/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.inventory.ItemStack
 */
package de.neptun.pvp.kitroom;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.util.Items;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

public class KitroomManager {
    public static final String[] CATEGORIES = new String[]{"sword", "armor", "misc", "potions", "food"};
    public static final int CONTENT = 48;
    private final NeptunPvp plugin;
    private final File file;
    private final Map<String, ItemStack[]> items = new LinkedHashMap<String, ItemStack[]>();

    public KitroomManager(NeptunPvp pvpPlugin) {
        this.plugin = pvpPlugin;
        this.file = new File(pvpPlugin.getDataFolder(), "kitroom.yml");
        YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)this.file);
        for (String string : CATEGORIES) {
            this.items.put(string, Items.decodeAll(yamlConfiguration.getStringList("categories." + string), 48));
        }
        if (!yamlConfiguration.contains("categories") && yamlConfiguration.contains("items")) {
            String[] stringArray = Items.decodeAll(yamlConfiguration.getStringList("items"), 54);
            ItemStack[] itemStackArray = this.items.get("misc");
            System.arraycopy(stringArray, 0, itemStackArray, 0, 48);
        }
    }

    public ItemStack[] get(String string) {
        ItemStack[] itemStackArray = this.items.get(string);
        return itemStackArray == null ? new ItemStack[48] : itemStackArray;
    }

    public void set(String string, ItemStack[] itemStackArray) {
        this.items.put(string, itemStackArray);
        this.save();
    }

    private void save() {
        YamlConfiguration yamlConfiguration = new YamlConfiguration();
        for (Map.Entry<String, ItemStack[]> entry : this.items.entrySet()) {
            List<String> list = Items.encodeAll(entry.getValue());
            yamlConfiguration.set("categories." + entry.getKey(), list);
        }
        try {
            yamlConfiguration.save(this.file);
        }
        catch (IOException iOException) {
            this.plugin.getLogger().severe("kitroom.yml konnte nicht gespeichert werden: " + iOException.getMessage());
        }
    }
}

