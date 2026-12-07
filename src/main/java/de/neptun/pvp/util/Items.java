/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Material
 *  org.bukkit.NamespacedKey
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.ItemFlag
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.PlayerInventory
 *  org.bukkit.inventory.meta.ItemMeta
 *  org.bukkit.persistence.PersistentDataType
 */
package de.neptun.pvp.util;

import de.neptun.pvp.util.Text;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class Items {
    public static final int INV_SIZE = 41;

    private Items() {
    }

    public static String encode(ItemStack itemStack) {
        return itemStack != null && !itemStack.getType().isAir() ? Base64.getEncoder().encodeToString(itemStack.serializeAsBytes()) : "";
    }

    public static ItemStack decode(String string) {
        if (string != null && !string.isEmpty()) {
            try {
                return ItemStack.deserializeBytes((byte[])Base64.getDecoder().decode(string));
            }
            catch (Exception exception) {
                return null;
            }
        }
        return null;
    }

    public static List<String> encodeAll(ItemStack[] itemStackArray) {
        ArrayList<String> arrayList = new ArrayList<String>(itemStackArray.length);
        for (ItemStack itemStack : itemStackArray) {
            arrayList.add(Items.encode(itemStack));
        }
        return arrayList;
    }

    public static ItemStack[] decodeAll(List<String> list, int n) {
        ItemStack[] itemStackArray = new ItemStack[n];
        for (int i = 0; i < n && i < list.size(); ++i) {
            itemStackArray[i] = Items.decode(list.get(i));
        }
        return itemStackArray;
    }

    public static ItemStack cloneOrNull(ItemStack itemStack) {
        return itemStack != null && !itemStack.getType().isAir() ? itemStack.clone() : null;
    }

    public static ItemStack[] snapshot(Player player) {
        ItemStack[] itemStackArray = player.getInventory().getContents();
        ItemStack[] itemStackArray2 = new ItemStack[41];
        for (int i = 0; i < 41 && i < itemStackArray.length; ++i) {
            itemStackArray2[i] = Items.cloneOrNull(itemStackArray[i]);
        }
        return itemStackArray2;
    }

    public static void apply(Player player, ItemStack[] itemStackArray) {
        PlayerInventory playerInventory = player.getInventory();
        playerInventory.clear();
        for (int i = 0; i < 41; ++i) {
            ItemStack itemStack;
            ItemStack itemStack2 = itemStack = itemStackArray != null && i < itemStackArray.length ? Items.cloneOrNull(itemStackArray[i]) : null;
            if (itemStack == null) continue;
            playerInventory.setItem(i, itemStack);
        }
    }

    public static ItemStack button(Material material, String string, String ... stringArray) {
        ItemStack itemStack = new ItemStack(material);
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.displayName(Text.item(string));
        if (stringArray.length > 0) {
            itemMeta.lore(Arrays.stream(stringArray).map(Text::item).toList());
        }
        itemMeta.addItemFlags(ItemFlag.values());
        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }

    public static ItemStack tag(ItemStack itemStack, NamespacedKey namespacedKey, String string) {
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.getPersistentDataContainer().set(namespacedKey, PersistentDataType.STRING, (Object)string);
        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }

    public static String tagOf(ItemStack itemStack, NamespacedKey namespacedKey) {
        return itemStack != null && itemStack.hasItemMeta() ? (String)itemStack.getItemMeta().getPersistentDataContainer().get(namespacedKey, PersistentDataType.STRING) : null;
    }
}

