package de.neptun.worth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class MainCommand implements CommandExecutor, TabCompleter {
   private final NeptunWorth plugin;

   public MainCommand(NeptunWorth plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
      String var5 = cmd.getName().toLowerCase(Locale.ROOT);
      switch (var5) {
         case "worth":
            return this.worth(s, a);
         case "sell":
            return this.sell(s, a);
         case "shop":
            return this.shop(s, a);
         case "neptunworth":
            return this.admin(s, a);
         default:
            return false;
      }
   }

   private Player player(CommandSender s, String permission) {
      if (!(s instanceof Player)) {
         s.sendMessage(this.plugin.msg("player-only"));
         return null;
      } else if (!s.hasPermission(permission)) {
         s.sendMessage(this.plugin.msg("no-permission"));
         return null;
      } else {
         return (Player)s;
      }
   }

   private Currency currency(Player p, String[] a, String usage) {
      if (a.length == 0) {
         p.sendMessage(this.plugin.msg("usage", "usage", usage));
         return null;
      } else {
         Currency c = Currency.parse(a[0]);
         if (c == null) {
            p.sendMessage(this.plugin.msg("unknown-currency"));
         }

         return c;
      }
   }

   private String joinFrom(String[] a, int from) {
      return a.length > from ? String.join(" ", Arrays.copyOfRange(a, from, a.length)) : "";
   }

   private boolean worth(CommandSender s, String[] a) {
      Player p = this.player(s, "neptunworth.worth");
      if (p == null) {
         return true;
      } else {
         Currency c = this.currency(p, a, "/worth <money|neptuns> [hand|Suchbegriff]");
         if (c == null) {
            return true;
         } else if (a.length >= 2 && a[1].equalsIgnoreCase("hand")) {
            ItemStack item = p.getInventory().getItemInMainHand();
            if (item.getType().isAir()) {
               p.sendMessage(this.plugin.msg("no-item"));
               return true;
            } else {
               for (String line : this.plugin.prices().breakdown(item, c)) {
                  p.sendMessage(line);
               }

               return true;
            }
         } else {
            this.plugin.browser().open(p, BrowserGui.Mode.WORTH, c, this.joinFrom(a, 1));
            return true;
         }
      }
   }

   private boolean shop(CommandSender s, String[] a) {
      Player p = this.player(s, "neptunworth.shop");
      if (p == null) {
         return true;
      } else if (!this.plugin.getConfig().getBoolean("shop.enabled", true)) {
         p.sendMessage(this.plugin.msg("shop-disabled"));
         return true;
      } else {
         Currency c = this.currency(p, a, "/shop <money|neptuns> [Suchbegriff]");
         if (c == null) {
            return true;
         } else {
            this.plugin.browser().open(p, BrowserGui.Mode.SHOP, c, this.joinFrom(a, 1));
            return true;
         }
      }
   }

   private boolean sell(CommandSender s, String[] a) {
      Player p = this.player(s, "neptunworth.sell");
      if (p == null) {
         return true;
      } else {
         Currency c = this.currency(p, a, "/sell <money|neptuns> [hand|all]");
         if (c == null) {
            return true;
         } else if (a.length >= 2) {
            if (a[1].equalsIgnoreCase("hand")) {
               this.plugin.trading().sell(p, c, p.getInventory(), new int[]{p.getInventory().getHeldItemSlot()}, it -> true, -1);
            } else if (a[1].equalsIgnoreCase("all")) {
               if (!p.hasPermission("neptunworth.sell.all")) {
                  p.sendMessage(this.plugin.msg("no-permission"));
                  return true;
               }

               this.plugin.trading().sell(p, c, p.getInventory(), Trading.range(0, 36), it -> true, -1);
            } else {
               p.sendMessage(this.plugin.msg("usage", "usage", "/sell <money|neptuns> [hand|all]"));
            }

            return true;
         } else {
            this.plugin.sellGui().open(p, c);
            return true;
         }
      }
   }

   private boolean admin(CommandSender s, String[] a) {
      if (ShopCmd.handle(s, a, this.plugin)) {
         return true;
      } else if (!s.hasPermission("neptunworth.admin")) {
         s.sendMessage(this.plugin.msg("no-permission"));
         return true;
      } else if (a.length == 0) {
         s.sendMessage(this.plugin.msg("usage", "usage", "/neptunworth <reload|set <money|neptuns> <Preis>>"));
         return true;
      } else if (a[0].equalsIgnoreCase("reload")) {
         this.plugin.reloadAll();
         s.sendMessage(this.plugin.msg("reload-ok"));
         return true;
      } else if (a[0].equalsIgnoreCase("set")) {
         if (!(s instanceof Player p)) {
            s.sendMessage(this.plugin.msg("player-only"));
            return true;
         } else if (a.length < 3) {
            p.sendMessage(this.plugin.msg("usage", "usage", "/neptunworth set <money|neptuns> <Preis>"));
            return true;
         } else {
            Currency c = Currency.parse(a[1]);
            if (c == null) {
               p.sendMessage(this.plugin.msg("unknown-currency"));
               return true;
            } else {
               Material m = p.getInventory().getItemInMainHand().getType();
               if (m.isAir()) {
                  p.sendMessage(this.plugin.msg("no-item"));
                  return true;
               } else {
                  double price;
                  try {
                     price = Double.parseDouble(a[2].replace(',', '.'));
                  } catch (NumberFormatException var9) {
                     p.sendMessage(this.plugin.msg("invalid-number"));
                     return true;
                  }

                  if (!(price < 0.0) && !Double.isNaN(price) && !Double.isInfinite(price)) {
                     this.plugin.prices().setPrice(m, c, price);
                     p.sendMessage(this.plugin.msg("price-set", "item", m.name(), "price", this.plugin.fmt(c, price)));
                     return true;
                  } else {
                     p.sendMessage(this.plugin.msg("invalid-number"));
                     return true;
                  }
               }
            }
         }
      } else {
         s.sendMessage(this.plugin.msg("usage", "usage", "/neptunworth <reload|set>"));
         return true;
      }
   }

   public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
      List<String> options = new ArrayList<>();
      String name = cmd.getName().toLowerCase(Locale.ROOT);
      String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase(Locale.ROOT);
      if (name.equals("neptunworth")) {
         if (a.length == 1) {
            options.addAll(Arrays.asList("reload", "set"));
         } else if (a.length == 2 && a[0].equalsIgnoreCase("set")) {
            options.addAll(Arrays.asList("money", "neptuns"));
         }
      } else if (a.length == 1) {
         options.addAll(Arrays.asList("money", "neptuns"));
      } else if (a.length == 2) {
         if (name.equals("worth")) {
            options.add("hand");
         } else if (name.equals("sell")) {
            options.addAll(Arrays.asList("hand", "all"));
         }
      }

      List<String> out = new ArrayList<>();

      for (String o : options) {
         if (o.startsWith(last)) {
            out.add(o);
         }
      }

      return out;
   }
}
