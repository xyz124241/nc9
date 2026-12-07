package de.neptun.worth;

import java.lang.reflect.Method;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class EconomyBridge {
   private Object vault;
   private Method vHas;
   private Method vDeposit;
   private Method vWithdraw;
   private Method vBalance;
   private Method vOk;

   public EconomyBridge() {
   }

   private boolean vault() {
      if (this.vault != null) {
         return true;
      } else {
         try {
            if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
               return false;
            } else {
               Class<Object> eco = (Class<Object>)Class.forName("net.milkbowl.vault.economy.Economy");
               RegisteredServiceProvider<Object> rsp = Bukkit.getServicesManager().getRegistration(eco);
               if (rsp == null) {
                  return false;
               } else {
                  this.vHas = eco.getMethod("has", OfflinePlayer.class, double.class);
                  this.vDeposit = eco.getMethod("depositPlayer", OfflinePlayer.class, double.class);
                  this.vWithdraw = eco.getMethod("withdrawPlayer", OfflinePlayer.class, double.class);
                  this.vBalance = eco.getMethod("getBalance", OfflinePlayer.class);
                  this.vOk = Class.forName("net.milkbowl.vault.economy.EconomyResponse").getMethod("transactionSuccess");
                  this.vault = rsp.getProvider();
                  return true;
               }
            }
         } catch (Throwable var3) {
            return false;
         }
      }
   }

   private Object points() {
      try {
         Plugin pp = Bukkit.getPluginManager().getPlugin("PlayerPoints");
         return pp != null && pp.isEnabled() ? pp.getClass().getMethod("getAPI").invoke(pp) : null;
      } catch (Throwable var2) {
         return null;
      }
   }

   public boolean isAvailable(Currency c) {
      return c == Currency.MONEY ? this.vault() : this.points() != null;
   }

   public double balance(OfflinePlayer p, Currency c) {
      try {
         if (c == Currency.MONEY) {
            return this.vault() ? (Double)this.vBalance.invoke(this.vault, p) : 0.0;
         } else {
            Object api = this.points();
            if (api == null) {
               return 0.0;
            } else {
               UUID id = p.getUniqueId();
               return ((Integer)api.getClass().getMethod("look", UUID.class).invoke(api, id)).intValue();
            }
         }
      } catch (Throwable var5) {
         return 0.0;
      }
   }

   public boolean has(OfflinePlayer p, Currency c, double amount) {
      return this.balance(p, c) + 1.0E-9 >= amount;
   }

   public boolean deposit(OfflinePlayer p, Currency c, double amount) {
      try {
         if (c == Currency.MONEY) {
            if (!this.vault()) {
               return false;
            } else {
               Object resp = this.vDeposit.invoke(this.vault, p, amount);
               return (Boolean)this.vOk.invoke(resp);
            }
         } else {
            Object api = this.points();
            return api == null ? false : (Boolean)api.getClass().getMethod("give", UUID.class, int.class).invoke(api, p.getUniqueId(), (int)Math.round(amount));
         }
      } catch (Throwable var6) {
         return false;
      }
   }

   public boolean withdraw(OfflinePlayer p, Currency c, double amount) {
      try {
         if (c == Currency.MONEY) {
            if (!this.vault()) {
               return false;
            } else {
               Object resp = this.vWithdraw.invoke(this.vault, p, amount);
               return (Boolean)this.vOk.invoke(resp);
            }
         } else {
            Object api = this.points();
            return api == null ? false : (Boolean)api.getClass().getMethod("take", UUID.class, int.class).invoke(api, p.getUniqueId(), (int)Math.round(amount));
         }
      } catch (Throwable var6) {
         return false;
      }
   }
}
