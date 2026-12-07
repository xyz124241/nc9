/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.World
 *  org.bukkit.block.Block
 *  org.bukkit.block.data.BlockData
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.scheduler.BukkitRunnable
 */
package de.neptun.pvp.area;

import de.neptun.pvp.NeptunPvp;
import de.neptun.pvp.area.Region;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

public final class BlockSnapshot {
    private static final int MAGIC = 1347703601;
    private final Region region;
    private final String[] palette;
    private final int[] data;
    private BlockData[] parsed;

    private BlockSnapshot(Region region, String[] stringArray, int[] nArray) {
        this.region = region;
        this.palette = stringArray;
        this.data = nArray;
    }

    public Region region() {
        return this.region;
    }

    public static BlockSnapshot capture(Region region) {
        World world = Bukkit.getWorld((String)region.world());
        if (world == null) {
            throw new IllegalStateException("Welt nicht geladen: " + region.world());
        }
        if (region.volume() > 100000000L) {
            throw new IllegalStateException("Area too big");
        }
        int[] nArray = new int[(int)region.volume()];
        ArrayList<String> arrayList = new ArrayList<String>();
        HashMap<String, Integer> hashMap = new HashMap<String, Integer>();
        HashMap<BlockData, Integer> hashMap2 = new HashMap<BlockData, Integer>();
        int n = 0;
        for (int i = region.minY(); i <= region.maxY(); ++i) {
            for (int j = region.minX(); j <= region.maxX(); ++j) {
                for (int k = region.minZ(); k <= region.maxZ(); ++k) {
                    BlockData blockData = world.getBlockAt(j, i, k).getBlockData();
                    Integer n2 = (Integer)hashMap2.get(blockData);
                    if (n2 == null) {
                        String string = blockData.getAsString();
                        n2 = (Integer)hashMap.get(string);
                        if (n2 == null) {
                            n2 = arrayList.size();
                            arrayList.add(string);
                            hashMap.put(string, n2);
                        }
                        if (hashMap2.size() < 4096) {
                            hashMap2.put(blockData, n2);
                        }
                    }
                    nArray[n++] = n2;
                }
            }
        }
        return new BlockSnapshot(region, arrayList.toArray(new String[0]), nArray);
    }

    public void save(File file) throws IOException {
        File file2 = file.getParentFile();
        if (file2 != null) {
            file2.mkdirs();
        }
        File file3 = new File(file.getPath() + ".tmp");
        try (DataOutputStream dataOutputStream = new DataOutputStream(new GZIPOutputStream(new BufferedOutputStream(new FileOutputStream(file3))));){
            int n;
            dataOutputStream.writeInt(1347703601);
            dataOutputStream.writeUTF(this.region.world());
            dataOutputStream.writeInt(this.region.minX());
            dataOutputStream.writeInt(this.region.minY());
            dataOutputStream.writeInt(this.region.minZ());
            dataOutputStream.writeInt(this.region.maxX());
            dataOutputStream.writeInt(this.region.maxY());
            dataOutputStream.writeInt(this.region.maxZ());
            dataOutputStream.writeInt(this.palette.length);
            String[] stringArray = this.palette;
            int n2 = stringArray.length;
            for (n = 0; n < n2; ++n) {
                String string = stringArray[n];
                dataOutputStream.writeUTF(string);
            }
            int n3 = 0;
            for (n2 = 0; n2 < this.data.length; ++n2) {
                if (n2 != 0 && this.data[n2] == this.data[n2 - 1]) continue;
                ++n3;
            }
            dataOutputStream.writeInt(n3);
            n2 = 0;
            while (n2 < this.data.length) {
                for (n = n2; n < this.data.length && this.data[n] == this.data[n2]; ++n) {
                }
                dataOutputStream.writeInt(n - n2);
                dataOutputStream.writeInt(this.data[n2]);
                n2 = n;
            }
        }
        Files.move(file3.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    public static BlockSnapshot load(File file) throws IOException {
        try (DataInputStream dataInputStream = new DataInputStream(new GZIPInputStream(new BufferedInputStream(new FileInputStream(file))));){
            int n;
            if (dataInputStream.readInt() != 1347703601) {
                throw new IOException("Unbekanntes Dateiformat");
            }
            String string = dataInputStream.readUTF();
            int n2 = dataInputStream.readInt();
            int n3 = dataInputStream.readInt();
            int n4 = dataInputStream.readInt();
            int n5 = dataInputStream.readInt();
            int n6 = dataInputStream.readInt();
            int n7 = dataInputStream.readInt();
            Region region = new Region(string, n2, n3, n4, n5, n6, n7);
            int n8 = dataInputStream.readInt();
            String[] stringArray = new String[n8];
            for (n = 0; n < n8; ++n) {
                stringArray[n] = dataInputStream.readUTF();
            }
            n = dataInputStream.readInt();
            int[] nArray = new int[(int)region.volume()];
            int n9 = 0;
            for (int i = 0; i < n; ++i) {
                int n10 = dataInputStream.readInt();
                int n11 = dataInputStream.readInt();
                if (n10 < 0 || n9 + n10 > nArray.length || n11 < 0 || n11 >= n8) {
                    throw new IOException("File is corrupted");
                }
                for (int j = 0; j < n10; ++j) {
                    nArray[n9++] = n11;
                }
            }
            if (n9 != nArray.length) {
                throw new IOException("File is incomplete");
            }
            BlockSnapshot blockSnapshot = new BlockSnapshot(region, stringArray, nArray);
            return blockSnapshot;
        }
    }

    private BlockData[] parse() {
        if (this.parsed == null) {
            BlockData[] blockDataArray = new BlockData[this.palette.length];
            for (int i = 0; i < blockDataArray.length; ++i) {
                try {
                    blockDataArray[i] = Bukkit.createBlockData((String)this.palette[i]);
                    continue;
                }
                catch (IllegalArgumentException illegalArgumentException) {
                    blockDataArray[i] = null;
                }
            }
            this.parsed = blockDataArray;
        }
        return this.parsed;
    }

    public void restore(final NeptunPvp pvpPlugin, final int n, final Runnable runnable) {
        final World world = Bukkit.getWorld((String)this.region.world());
        if (world != null && this.data.length != 0) {
            final BlockData[] blockDataArray = this.parse();
            if (n > 0 && pvpPlugin.host().isEnabled()) {
                new BukkitRunnable(){
                    int pos = 0;

                    public void run() {
                        int n2 = Math.min(BlockSnapshot.this.data.length, this.pos + n);
                        try {
                            BlockSnapshot.this.apply(world, blockDataArray, this.pos, n2);
                        }
                        catch (RuntimeException runtimeException) {
                            pvpPlugin.getLogger().warning("Error while resetting an area: " + String.valueOf(runtimeException));
                        }
                        this.pos = n2;
                        if (this.pos >= BlockSnapshot.this.data.length) {
                            this.cancel();
                            if (runnable != null) {
                                runnable.run();
                            }
                        }
                    }
                }.runTaskTimer(pvpPlugin.host(), 1L, 1L);
            } else {
                this.apply(world, blockDataArray, 0, this.data.length);
                if (runnable != null) {
                    runnable.run();
                }
            }
        } else if (runnable != null) {
            runnable.run();
        }
    }

    private void apply(World world, BlockData[] blockDataArray, int n, int n2) {
        int n3 = this.region.sizeX();
        int n4 = this.region.sizeZ();
        int n5 = n3 * n4;
        for (int i = n; i < n2; ++i) {
            BlockData blockData = blockDataArray[this.data[i]];
            if (blockData == null) continue;
            int n6 = i / n5;
            int n7 = i - n6 * n5;
            int n8 = n7 / n4;
            int n9 = n7 - n8 * n4;
            Block block = world.getBlockAt(this.region.minX() + n8, this.region.minY() + n6, this.region.minZ() + n9);
            if (block.getBlockData().equals((Object)blockData)) continue;
            block.setBlockData(blockData, false);
        }
    }
}

