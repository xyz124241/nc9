/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.World
 *  org.bukkit.entity.AreaEffectCloud
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.ExperienceOrb
 *  org.bukkit.entity.FallingBlock
 *  org.bukkit.entity.Item
 *  org.bukkit.entity.Projectile
 *  org.bukkit.entity.TNTPrimed
 */
package de.neptun.pvp.area;

import de.neptun.pvp.area.Region;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;

public final class Entities {
    private Entities() {
    }

    public static int clear(Region region) {
        World world = Bukkit.getWorld((String)region.world());
        if (world == null) {
            return 0;
        }
        int n = 0;
        for (Entity entity : world.getEntities()) {
            if (!(entity instanceof Item) && !(entity instanceof Projectile) && !(entity instanceof ExperienceOrb) && !(entity instanceof TNTPrimed) && !(entity instanceof FallingBlock) && !(entity instanceof AreaEffectCloud) || !region.contains(entity.getLocation())) continue;
            entity.remove();
            ++n;
        }
        return n;
    }
}

