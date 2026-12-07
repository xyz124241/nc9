package de.neptun.worth;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;

public final class PriceService {
   private final NeptunWorth plugin;
   private final File pricesFile;
   private final File enchantsFile;
   private final Map<Material, double[]> base = new EnumMap<>(Material.class);
   private final Map<String, double[]> ench = new HashMap<>();
   private final Set<Material> blacklist = EnumSet.noneOf(Material.class);
   private YamlConfiguration prices;
   private double ratio = 100.0;

   public PriceService(NeptunWorth plugin) {
      this.plugin = plugin;
      this.pricesFile = new File(plugin.getDataFolder(), "prices.yml");
      this.enchantsFile = new File(plugin.getDataFolder(), "enchants.yml");
   }

   private static double round2(double v) {
      return Math.round(v * 100.0) / 100.0;
   }

   public void load() {
      ShopList.load(this.plugin.getDataFolder());
      this.plugin.getDataFolder().mkdirs();
      this.blacklist.clear();

      for (String s : this.plugin.getConfig().getStringList("blacklist")) {
         Material m = Material.matchMaterial(s);
         if (m != null) {
            this.blacklist.add(m);
         }
      }

      this.ratio = Math.max(1.0E-4, this.plugin.getConfig().getDouble("neptuns-ratio", 100.0));
      this.prices = YamlConfiguration.loadConfiguration(this.pricesFile);
      boolean dirty = false;
      this.base.clear();

      for (Material m : Catalog.all()) {
         if (!this.blacklist.contains(m)) {
            String path = "prices." + m.name();
            double money;
            if (this.prices.isSet(path + ".money")) {
               money = this.prices.getDouble(path + ".money");
            } else {
               money = DefaultPrices.money(m);
               this.prices.set(path + ".money", money);
               dirty = true;
            }

            double nep;
            if (this.prices.isSet(path + ".neptuns")) {
               nep = this.prices.getDouble(path + ".neptuns");
            } else {
               nep = money <= 0.0 ? 0.0 : round2(Math.max(0.01, money / this.ratio));
               this.prices.set(path + ".neptuns", nep);
               dirty = true;
            }

            this.base.put(m, new double[]{money, nep});
         }
      }

      if (dirty) {
         this.save(this.prices, this.pricesFile);
      }

      YamlConfiguration ey = YamlConfiguration.loadConfiguration(this.enchantsFile);
      boolean edirty = false;
      this.ench.clear();

      for (Enchantment e : Registry.ENCHANTMENT) {
         String id = enchantId(e);
         String pathx = "enchants." + id;
         double moneyx;
         if (ey.isSet(pathx + ".money")) {
            moneyx = ey.getDouble(pathx + ".money");
         } else {
            moneyx = DefaultPrices.enchant(id);
            ey.set(pathx + ".money", moneyx);
            edirty = true;
         }

         double nep;
         if (ey.isSet(pathx + ".neptuns")) {
            nep = ey.getDouble(pathx + ".neptuns");
         } else {
            nep = round2(moneyx / this.ratio);
            ey.set(pathx + ".neptuns", nep);
            edirty = true;
         }

         this.ench.put(id, new double[]{moneyx, nep});
      }

      if (edirty) {
         this.save(ey, this.enchantsFile);
      }
   }

   private void save(YamlConfiguration yml, File file) {
      try {
         yml.save(file);
      } catch (IOException var4) {
         this.plugin.getLogger().warning("Konnte " + file.getName() + " nicht speichern: " + var4.getMessage());
      }
   }

   private static String enchantId(Enchantment e) {
      NamespacedKey k = e.getKey();
      return k.getNamespace().equals("minecraft") ? k.getKey() : k.getNamespace() + "_" + k.getKey();
   }

   public boolean isBlacklisted(Material m) {
      return this.blacklist.contains(m);
   }

   public double base(Material m, Currency c) {
      double[] v = this.base.get(m);
      return v == null ? 0.0 : v[c.ordinal()];
   }

   public double buyUnit(Material m, Currency c) {
      if (!ShopList.listed(m.name())) {
         return 0.0;
      } else {
         double var8 = ShopList.price(m.name(), c.ordinal());
         if (!(var8 < 0.0)) {
            return var8;
         } else {
            double b = this.base(m, c);
            return b <= 0.0 ? 0.0 : b * this.plugin.getConfig().getDouble("shop.buy-multiplier", 3.0);
         }
      }
   }

   public void setPrice(Material m, Currency c, double price) {
      double[] v = this.base.computeIfAbsent(m, k -> new double[]{0.0, 0.0});
      v[c.ordinal()] = price;
      this.blacklist.remove(m);
      this.prices.set("prices." + m.name() + "." + c.arg(), price);
      this.save(this.prices, this.pricesFile);
   }

   private double enchantPerLevel(Enchantment e, Currency c) {
      double[] v = this.ench.get(enchantId(e));
      if (v != null) {
         return v[c.ordinal()];
      } else {
         double money = DefaultPrices.enchant(enchantId(e));
         return c == Currency.MONEY ? money : round2(money / this.ratio);
      }
   }

   private double potionBonus(PotionMeta pm, Currency c) {
      double money = 0.0;
      double potion = this.plugin.getConfig().getDouble("potion-bonus", 150.0);
      PotionType type = pm.getBasePotionType();
      if (type != null) {
         String key = type.getKey().getKey();
         boolean plain = key.equals("water") || key.equals("mundane") || key.equals("thick") || key.equals("awkward");
         if (!plain) {
            money += potion;
            if (key.startsWith("strong_") || key.startsWith("long_")) {
               money += potion * 0.5;
            }
         }
      }

      for (PotionEffect pe : pm.getCustomEffects()) {
         money += 50.0 * (pe.getAmplifier() + 1) * Math.max(1.0, pe.getDuration() / 1200.0);
      }

      return c == Currency.MONEY ? money : money / this.ratio;
   }

   private double durabilityFactor(ItemStack item, ItemMeta meta) {
      if (!this.plugin.getConfig().getBoolean("sell.durability-scaling", true)) {
         return 1.0;
      } else {
         short max = item.getType().getMaxDurability();
         if (max > 0 && meta instanceof Damageable) {
            int damage = ((Damageable)meta).getDamage();
            double frac = 1.0 - (double)damage / max;
            double min = this.plugin.getConfig().getDouble("sell.min-durability-fraction", 0.25);
            return Math.max(min, Math.min(1.0, frac));
         } else {
            return 1.0;
         }
      }
   }

   public double unitPrice(ItemStack item, Currency c) {
      double b = this.base(item.getType(), c);
      if (b <= 0.0) {
         return 0.0;
      } else {
         double total = b;
         ItemMeta meta = item.getItemMeta();
         if (meta == null) {
            return b;
         } else {
            for (Entry<Enchantment, Integer> en : meta.getEnchants().entrySet()) {
               total += this.enchantPerLevel(en.getKey(), c) * en.getValue().intValue();
            }

            if (meta instanceof EnchantmentStorageMeta) {
               for (Entry<Enchantment, Integer> en : ((EnchantmentStorageMeta)meta).getStoredEnchants().entrySet()) {
                  total += this.enchantPerLevel(en.getKey(), c) * en.getValue().intValue();
               }
            }

            if (meta instanceof PotionMeta) {
               total += this.potionBonus((PotionMeta)meta, c);
            }

            return total * this.durabilityFactor(item, meta);
         }
      }
   }

   public List<String> breakdown(ItemStack item, Currency c) {
      List<String> out = new ArrayList<>();
      double b = this.base(item.getType(), c);
      if (b <= 0.0) {
         out.add(this.plugin.color("&cDieses Item ist nicht verk\u00e4uflich."));
         return out;
      } else {
         out.add(this.plugin.color("&8&m      &r &bWert: &f" + item.getType().name() + " &8&m      "));
         out.add(this.plugin.color("&7Basis: &f" + this.plugin.fmt(c, b)));
         ItemMeta meta = item.getItemMeta();
         if (meta != null) {
            for (Entry<Enchantment, Integer> en : meta.getEnchants().entrySet()) {
               out.add(
                  this.plugin
                     .color(
                        "&7+ "
                           + enchantId(en.getKey())
                           + " "
                           + en.getValue()
                           + ": &f"
                           + this.plugin.fmt(c, this.enchantPerLevel(en.getKey(), c) * en.getValue().intValue())
                     )
               );
            }

            if (meta instanceof EnchantmentStorageMeta) {
               for (Entry<Enchantment, Integer> en : ((EnchantmentStorageMeta)meta).getStoredEnchants().entrySet()) {
                  out.add(
                     this.plugin
                        .color(
                           "&7+ Buch "
                              + enchantId(en.getKey())
                              + " "
                              + en.getValue()
                              + ": &f"
                              + this.plugin.fmt(c, this.enchantPerLevel(en.getKey(), c) * en.getValue().intValue())
                        )
                  );
               }
            }

            if (meta instanceof PotionMeta) {
               double pb = this.potionBonus((PotionMeta)meta, c);
               if (pb > 0.0) {
                  out.add(this.plugin.color("&7+ Trank: &f" + this.plugin.fmt(c, pb)));
               }
            }

            double f = this.durabilityFactor(item, meta);
            if (f < 0.999) {
               out.add(this.plugin.color("&7Haltbarkeit: &f" + Math.round(f * 100.0) + "%"));
            }
         }

         double unit = this.unitPrice(item, c);
         out.add(this.plugin.color("&aPro St\u00fcck: &f" + this.plugin.fmt(c, unit)));
         if (item.getAmount() > 1) {
            out.add(this.plugin.color("&aF\u00fcr " + item.getAmount() + " St\u00fcck: &f" + this.plugin.fmt(c, unit * item.getAmount())));
         }

         return out;
      }
   }
}
