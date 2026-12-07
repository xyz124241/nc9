package de.neptun.worth;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.Material;

final class DefaultPrices {
   private static final Map<String, Double> E = new HashMap<>();
   private static final Map<String, Integer> PARTS = new HashMap<>();
   private static final Map<String, Double> ORE = new HashMap<>();
   private static final Map<String, Double> ENCH = new HashMap<>();

   private DefaultPrices() {
   }

   private static void p(String name, double price) {
      E.put(name, price);
   }

   static double enchant(String id) {
      Double v = ENCH.get(id);
      if (v != null) {
         return v;
      } else {
         return id.contains("curse") ? 1.0 : 1000.0;
      }
   }

   private static double tool(String n) {
      String[] tiers = new String[]{"WOODEN_", "STONE_", "LEATHER_", "COPPER_", "IRON_", "CHAINMAIL_", "GOLDEN_", "DIAMOND_", "NETHERITE_", "TURTLE_"};
      double[] val = new double[]{4.0, 1.0, 8.0, 12.0, 40.0, 30.0, 80.0, 300.0, 300.0, 60.0};

      for (int i = 0; i < tiers.length; i++) {
         if (n.startsWith(tiers[i])) {
            Integer count = PARTS.get(n.substring(tiers[i].length()));
            if (count == null) {
               return -1.0;
            }

            double v = val[i] * count.intValue();
            if (i == 8) {
               v += 3500.0;
            }

            return v;
         }
      }

      return -1.0;
   }

   static double money(Material m) {
      String n = m.name();
      Double e = E.get(n);
      if (e != null) {
         return e;
      } else {
         double t = tool(n);
         if (t >= 0.0) {
            return t;
         } else if (n.endsWith("_SPAWN_EGG")) {
            return 500.0;
         } else if (n.startsWith("MUSIC_DISC_")) {
            return 1500.0;
         } else if (n.endsWith("_SMITHING_TEMPLATE")) {
            return 400.0;
         } else if (n.endsWith("_POTTERY_SHERD")) {
            return 150.0;
         } else if (n.endsWith("_BANNER_PATTERN")) {
            return 200.0;
         } else if (n.endsWith("_ORE")) {
            boolean deep = n.startsWith("DEEPSLATE_");
            String core = n.replace("DEEPSLATE_", "").replace("_ORE", "");
            return ORE.getOrDefault(core, 20.0) + (deep ? 3 : 0);
         } else if (n.endsWith("_LOG") || n.endsWith("_STEM") || n.endsWith("_WOOD") || n.endsWith("_HYPHAE")) {
            return 6.0;
         } else if (n.endsWith("_PLANKS")) {
            return 2.0;
         } else if (n.endsWith("_SAPLING")) {
            return 4.0;
         } else if (n.endsWith("_LEAVES")) {
            return 1.0;
         } else if (n.endsWith("_STAIRS")) {
            return 3.0;
         } else if (n.endsWith("_SLAB")) {
            return 1.5;
         } else if (n.endsWith("_FENCE_GATE")) {
            return 6.0;
         } else if (n.endsWith("_FENCE")) {
            return 3.0;
         } else if (n.endsWith("_TRAPDOOR")) {
            return 8.0;
         } else if (n.endsWith("_DOOR")) {
            return 6.0;
         } else if (n.endsWith("_PRESSURE_PLATE")) {
            return 5.0;
         } else if (n.endsWith("_BUTTON")) {
            return 2.0;
         } else if (n.endsWith("_HANGING_SIGN")) {
            return 20.0;
         } else if (n.endsWith("_SIGN")) {
            return 8.0;
         } else if (n.endsWith("_CHEST_BOAT") || n.endsWith("_CHEST_RAFT")) {
            return 25.0;
         } else if (n.endsWith("_BOAT") || n.endsWith("_RAFT")) {
            return 15.0;
         } else if (n.endsWith("_WALL")) {
            return 3.0;
         } else if (n.endsWith("_WOOL")) {
            return 6.0;
         } else if (n.endsWith("_CARPET")) {
            return 3.0;
         } else if (n.endsWith("_BED")) {
            return 40.0;
         } else if (n.endsWith("_BANNER")) {
            return 20.0;
         } else if (n.endsWith("_CONCRETE_POWDER")) {
            return 3.0;
         } else if (n.endsWith("_CONCRETE")) {
            return 3.0;
         } else if (n.endsWith("_GLAZED_TERRACOTTA")) {
            return 8.0;
         } else if (n.endsWith("_TERRACOTTA")) {
            return 5.0;
         } else if (n.endsWith("_STAINED_GLASS_PANE")) {
            return 1.0;
         } else if (n.endsWith("_STAINED_GLASS")) {
            return 4.0;
         } else if (n.endsWith("_SHULKER_BOX")) {
            return 1000.0;
         } else if (n.endsWith("_CANDLE")) {
            return 10.0;
         } else if (n.endsWith("_DYE")) {
            return 4.0;
         } else if (n.endsWith("_CORAL") || n.endsWith("_CORAL_FAN") || n.endsWith("_CORAL_BLOCK")) {
            return 8.0;
         } else if (n.endsWith("_BRICKS")) {
            return 4.0;
         } else if (n.endsWith("_HEAD") || n.endsWith("_SKULL")) {
            return 500.0;
         } else if (n.endsWith("_BLOCK")) {
            return 5.0;
         } else {
            return m.isBlock() ? 3.0 : 5.0;
         }
      }
   }

   static {
      p("COAL", 15.0);
      p("CHARCOAL", 12.0);
      p("RAW_IRON", 25.0);
      p("IRON_INGOT", 40.0);
      p("IRON_NUGGET", 4.5);
      p("RAW_COPPER", 8.0);
      p("COPPER_INGOT", 12.0);
      p("RAW_GOLD", 60.0);
      p("GOLD_INGOT", 80.0);
      p("GOLD_NUGGET", 9.0);
      p("DIAMOND", 300.0);
      p("EMERALD", 200.0);
      p("LAPIS_LAZULI", 20.0);
      p("REDSTONE", 12.0);
      p("QUARTZ", 25.0);
      p("AMETHYST_SHARD", 20.0);
      p("NETHERITE_SCRAP", 600.0);
      p("NETHERITE_INGOT", 3000.0);
      p("ANCIENT_DEBRIS", 700.0);
      p("COAL_BLOCK", 135.0);
      p("IRON_BLOCK", 360.0);
      p("GOLD_BLOCK", 720.0);
      p("DIAMOND_BLOCK", 2700.0);
      p("EMERALD_BLOCK", 1800.0);
      p("LAPIS_BLOCK", 180.0);
      p("REDSTONE_BLOCK", 108.0);
      p("COPPER_BLOCK", 108.0);
      p("NETHERITE_BLOCK", 27000.0);
      p("QUARTZ_BLOCK", 100.0);
      p("RAW_IRON_BLOCK", 225.0);
      p("RAW_GOLD_BLOCK", 540.0);
      p("RAW_COPPER_BLOCK", 72.0);
      p("AMETHYST_BLOCK", 80.0);
      p("DIRT", 1.0);
      p("GRASS_BLOCK", 2.0);
      p("COBBLESTONE", 1.0);
      p("STONE", 2.0);
      p("DEEPSLATE", 2.0);
      p("COBBLED_DEEPSLATE", 1.0);
      p("GRANITE", 1.0);
      p("DIORITE", 1.0);
      p("ANDESITE", 1.0);
      p("SAND", 2.0);
      p("RED_SAND", 2.0);
      p("GRAVEL", 1.0);
      p("CLAY_BALL", 4.0);
      p("CLAY", 16.0);
      p("OBSIDIAN", 40.0);
      p("CRYING_OBSIDIAN", 120.0);
      p("NETHERRACK", 1.0);
      p("GLOWSTONE_DUST", 12.0);
      p("GLOWSTONE", 48.0);
      p("SOUL_SAND", 4.0);
      p("END_STONE", 3.0);
      p("PURPUR_BLOCK", 8.0);
      p("SPONGE", 80.0);
      p("PRISMARINE_SHARD", 10.0);
      p("PRISMARINE_CRYSTALS", 15.0);
      p("STICK", 1.0);
      p("BAMBOO", 1.0);
      p("SUGAR_CANE", 3.0);
      p("CACTUS", 3.0);
      p("COBWEB", 20.0);
      p("SNOWBALL", 1.0);
      p("SNOW_BLOCK", 4.0);
      p("ICE", 4.0);
      p("PACKED_ICE", 12.0);
      p("BLUE_ICE", 50.0);
      p("MOSS_BLOCK", 3.0);
      p("GLASS", 3.0);
      p("TORCH", 2.0);
      p("LANTERN", 25.0);
      p("CHEST", 12.0);
      p("BARREL", 12.0);
      p("CRAFTING_TABLE", 8.0);
      p("FURNACE", 8.0);
      p("BLAST_FURNACE", 130.0);
      p("SMOKER", 50.0);
      p("ANVIL", 400.0);
      p("ENCHANTING_TABLE", 1500.0);
      p("BREWING_STAND", 150.0);
      p("CAULDRON", 280.0);
      p("BUCKET", 120.0);
      p("WATER_BUCKET", 125.0);
      p("LAVA_BUCKET", 160.0);
      p("MILK_BUCKET", 130.0);
      p("PAPER", 4.0);
      p("BOOK", 30.0);
      p("ENCHANTED_BOOK", 100.0);
      p("BOOKSHELF", 100.0);
      p("TNT", 60.0);
      p("HOPPER", 150.0);
      p("PISTON", 50.0);
      p("STICKY_PISTON", 75.0);
      p("OBSERVER", 60.0);
      p("DISPENSER", 40.0);
      p("DROPPER", 35.0);
      p("REPEATER", 30.0);
      p("COMPARATOR", 70.0);
      p("RAIL", 6.0);
      p("POWERED_RAIL", 90.0);
      p("MINECART", 120.0);
      p("SADDLE", 200.0);
      p("NAME_TAG", 150.0);
      p("LEAD", 40.0);
      p("BREAD", 10.0);
      p("APPLE", 8.0);
      p("GOLDEN_APPLE", 250.0);
      p("ENCHANTED_GOLDEN_APPLE", 5000.0);
      p("GOLDEN_CARROT", 60.0);
      p("COOKED_BEEF", 14.0);
      p("BEEF", 6.0);
      p("PORKCHOP", 6.0);
      p("COOKED_PORKCHOP", 14.0);
      p("CHICKEN", 5.0);
      p("COOKED_CHICKEN", 12.0);
      p("MUTTON", 5.0);
      p("COOKED_MUTTON", 12.0);
      p("RABBIT", 5.0);
      p("COOKED_RABBIT", 12.0);
      p("COD", 4.0);
      p("COOKED_COD", 10.0);
      p("SALMON", 5.0);
      p("COOKED_SALMON", 12.0);
      p("POTATO", 2.0);
      p("BAKED_POTATO", 6.0);
      p("CARROT", 2.0);
      p("BEETROOT", 2.0);
      p("WHEAT", 3.0);
      p("WHEAT_SEEDS", 1.0);
      p("MELON_SLICE", 1.0);
      p("MELON", 9.0);
      p("PUMPKIN", 6.0);
      p("CAKE", 100.0);
      p("COOKIE", 3.0);
      p("PUMPKIN_PIE", 40.0);
      p("SUGAR", 4.0);
      p("EGG", 3.0);
      p("HONEY_BOTTLE", 20.0);
      p("HONEYCOMB", 12.0);
      p("MUSHROOM_STEW", 20.0);
      p("SWEET_BERRIES", 2.0);
      p("GLOW_BERRIES", 4.0);
      p("DRIED_KELP", 2.0);
      p("ROTTEN_FLESH", 2.0);
      p("BONE", 6.0);
      p("STRING", 5.0);
      p("SPIDER_EYE", 8.0);
      p("GUNPOWDER", 15.0);
      p("ENDER_PEARL", 80.0);
      p("BLAZE_ROD", 100.0);
      p("BLAZE_POWDER", 50.0);
      p("GHAST_TEAR", 250.0);
      p("SLIME_BALL", 20.0);
      p("MAGMA_CREAM", 40.0);
      p("FEATHER", 3.0);
      p("LEATHER", 8.0);
      p("PHANTOM_MEMBRANE", 60.0);
      p("NAUTILUS_SHELL", 200.0);
      p("HEART_OF_THE_SEA", 3000.0);
      p("NETHER_STAR", 8000.0);
      p("DRAGON_EGG", 100000.0);
      p("DRAGON_HEAD", 20000.0);
      p("ELYTRA", 8000.0);
      p("TOTEM_OF_UNDYING", 4000.0);
      p("TRIDENT", 3000.0);
      p("SHULKER_SHELL", 400.0);
      p("END_CRYSTAL", 700.0);
      p("ENDER_EYE", 140.0);
      p("WITHER_SKELETON_SKULL", 3000.0);
      p("BEACON", 12000.0);
      p("CONDUIT", 15000.0);
      p("ARMADILLO_SCUTE", 80.0);
      p("TURTLE_SCUTE", 80.0);
      p("TURTLE_HELMET", 400.0);
      p("EXPERIENCE_BOTTLE", 120.0);
      p("MACE", 12000.0);
      p("HEAVY_CORE", 15000.0);
      p("BREEZE_ROD", 120.0);
      p("WIND_CHARGE", 30.0);
      p("TRIAL_KEY", 300.0);
      p("OMINOUS_TRIAL_KEY", 600.0);
      p("ECHO_SHARD", 400.0);
      p("DISC_FRAGMENT_5", 300.0);
      p("GOAT_HORN", 300.0);
      p("TOTEM", 4000.0);
      p("SHULKER_BOX", 1000.0);
      p("NETHERITE_UPGRADE_SMITHING_TEMPLATE", 2000.0);
      p("ENDER_CHEST", 900.0);
      p("ELDER_GUARDIAN_SPAWN_EGG", 800.0);
      p("IRON_DOOR", 80.0);
      p("SHIELD", 60.0);
      p("BOW", 60.0);
      p("CROSSBOW", 120.0);
      p("ARROW", 3.0);
      p("SPECTRAL_ARROW", 12.0);
      p("FISHING_ROD", 40.0);
      p("SHEARS", 80.0);
      p("FLINT_AND_STEEL", 45.0);
      p("FLINT", 3.0);
      p("COMPASS", 480.0);
      p("CLOCK", 960.0);
      p("MAP", 500.0);
      p("RECOVERY_COMPASS", 5000.0);
      PARTS.put("SWORD", 2);
      PARTS.put("PICKAXE", 3);
      PARTS.put("AXE", 3);
      PARTS.put("SHOVEL", 1);
      PARTS.put("HOE", 2);
      PARTS.put("HELMET", 5);
      PARTS.put("CHESTPLATE", 8);
      PARTS.put("LEGGINGS", 7);
      PARTS.put("BOOTS", 4);
      PARTS.put("HORSE_ARMOR", 6);
      PARTS.put("SPEAR", 2);
      ORE.put("COAL", 20.0);
      ORE.put("COPPER", 25.0);
      ORE.put("IRON", 45.0);
      ORE.put("GOLD", 90.0);
      ORE.put("REDSTONE", 60.0);
      ORE.put("LAPIS", 120.0);
      ORE.put("DIAMOND", 320.0);
      ORE.put("EMERALD", 220.0);
      ORE.put("NETHER_GOLD", 60.0);
      ORE.put("NETHER_QUARTZ", 40.0);
      ENCH.put("mending", 5000.0);
      ENCH.put("silk_touch", 3000.0);
      ENCH.put("fortune", 1500.0);
      ENCH.put("looting", 1000.0);
      ENCH.put("efficiency", 600.0);
      ENCH.put("unbreaking", 800.0);
      ENCH.put("sharpness", 700.0);
      ENCH.put("smite", 400.0);
      ENCH.put("bane_of_arthropods", 300.0);
      ENCH.put("power", 700.0);
      ENCH.put("protection", 700.0);
      ENCH.put("fire_protection", 450.0);
      ENCH.put("blast_protection", 450.0);
      ENCH.put("projectile_protection", 450.0);
      ENCH.put("feather_falling", 450.0);
      ENCH.put("respiration", 400.0);
      ENCH.put("aqua_affinity", 600.0);
      ENCH.put("thorns", 500.0);
      ENCH.put("depth_strider", 500.0);
      ENCH.put("frost_walker", 800.0);
      ENCH.put("soul_speed", 800.0);
      ENCH.put("swift_sneak", 1500.0);
      ENCH.put("riptide", 1500.0);
      ENCH.put("loyalty", 600.0);
      ENCH.put("channeling", 800.0);
      ENCH.put("impaling", 500.0);
      ENCH.put("luck_of_the_sea", 900.0);
      ENCH.put("lure", 700.0);
      ENCH.put("multishot", 1200.0);
      ENCH.put("piercing", 600.0);
      ENCH.put("quick_charge", 700.0);
      ENCH.put("punch", 400.0);
      ENCH.put("flame", 700.0);
      ENCH.put("infinity", 1500.0);
      ENCH.put("knockback", 400.0);
      ENCH.put("fire_aspect", 700.0);
      ENCH.put("sweeping_edge", 500.0);
      ENCH.put("density", 600.0);
      ENCH.put("breach", 900.0);
      ENCH.put("wind_burst", 1500.0);
      ENCH.put("binding_curse", 1.0);
      ENCH.put("vanishing_curse", 1.0);
   }
}
