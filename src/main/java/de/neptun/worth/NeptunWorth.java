package de.neptun.worth;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;

public final class NeptunWorth extends Module {
   private PriceService prices;
   private EconomyBridge economy;
   private Trading trading;
   private BrowserGui browser;
   private SellGui sellGui;

   public NeptunWorth(NeptunCore host) {
      super(host, "worth");
   }

   @Override
   public String[] commands() {
      return new String[]{"worth", "sell", "shop", "neptunworth"};
   }

   @Override
   public String legacyFolder() {
      return "NeptunWorth";
   }

   @Override
   public void onReload() {
      this.reloadAll();
   }

   @Override
   public void onEnable() {
      this.saveDefaultConfig();
      this.economy = new EconomyBridge();
      this.prices = new PriceService(this);
      this.prices.load();
      this.trading = new Trading(this);
      this.browser = new BrowserGui(this);
      this.sellGui = new SellGui(this);
      this.getServer().getPluginManager().registerEvents(this.browser, this.host());
      this.getServer().getPluginManager().registerEvents(this.sellGui, this.host());
      MainCommand handler = new MainCommand(this);

      for (String name : new String[]{"worth", "sell", "shop", "neptunworth"}) {
         PluginCommand pc = this.getCommand(name);
         if (pc != null) {
            pc.setExecutor(handler);
            pc.setTabCompleter(handler);
         }
      }

      this.getLogger()
         .info(
            "[worth] aktiv: "
               + Catalog.all().size()
               + " Items im Katalog. Vault(Money): "
               + this.economy.isAvailable(Currency.MONEY)
               + ", PlayerPoints(Neptuns): "
               + this.economy.isAvailable(Currency.NEPTUNS)
         );
   }

   @Override
   public void onDisable() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         Object holder = p.getOpenInventory().getTopInventory().getHolder();
         if (holder instanceof SellGui.Holder || holder instanceof BrowserGui.Holder) {
            p.closeInventory();
         }
      }
   }

   public void reloadAll() {
      this.reloadConfig();
      this.prices.load();
   }

   public PriceService prices() {
      return this.prices;
   }

   public EconomyBridge economy() {
      return this.economy;
   }

   public Trading trading() {
      return this.trading;
   }

   public BrowserGui browser() {
      return this.browser;
   }

   public SellGui sellGui() {
      return this.sellGui;
   }

   public String color(String s) {
      return ChatColor.translateAlternateColorCodes('&', s);
   }

   public String msg(String key, String... kv) {
      return this.color(this.getConfig().getString("messages.prefix", "") + this.raw(key, kv));
   }

   public String raw(String key, String... kv) {
      String s = this.getConfig().getString("messages." + key, "&c[Nachricht fehlt: " + key + "]");

      for (int i = 0; i + 1 < kv.length; i += 2) {
         s = s.replace("{" + kv[i] + "}", kv[i + 1]);
      }

      return s;
   }

   public String cname(Currency c) {
      return c == Currency.MONEY ? this.getConfig().getString("currency.money-name", "Money") : this.getConfig().getString("currency.neptuns-name", "Neptuns");
   }

   public String num(double v) {
      return new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.GERMANY)).format(v);
   }

   public String fmt(Currency c, double v) {
      return this.num(v) + " " + this.cname(c);
   }

   public double payout(Currency c, double total) {
      return c == Currency.MONEY ? Math.round(total * 100.0) / 100.0 : Math.floor(total + 1.0E-9);
   }
}
