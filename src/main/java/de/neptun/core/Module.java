package de.neptun.core;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

public abstract class Module implements CommandExecutor {
   private final NeptunCore host;
   private final String id;
   private final File dataFolder;
   private FileConfiguration config;

   protected Module(NeptunCore host, String id) {
      this.host = host;
      this.id = id;
      this.dataFolder = new File(host.getDataFolder(), id);
   }

   public abstract void onEnable();

   public void onDisable() {
   }

   public void onReload() {
      this.reloadConfig();
   }

   public String[] commands() {
      return new String[0];
   }

   public String legacyFolder() {
      return null;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      return false;
   }

   public final String id() {
      return this.id;
   }

   public final NeptunCore host() {
      return this.host;
   }

   public final Server getServer() {
      return this.host.getServer();
   }

   public final Logger getLogger() {
      return this.host.getLogger();
   }

   public final PluginCommand getCommand(String name) {
      return this.host.getCommand(name);
   }

   public final File getDataFolder() {
      this.dataFolder.mkdirs();
      return this.dataFolder;
   }

   public final void saveDefaultConfig() {
      File f = new File(this.getDataFolder(), "config.yml");
      if (!f.exists()) {
         this.saveResource("config.yml", false);
      }
   }

   public final FileConfiguration getConfig() {
      if (this.config == null) {
         this.reloadConfig();
      }

      return this.config;
   }

   public final void reloadConfig() {
      YamlConfiguration cfg = YamlConfiguration.loadConfiguration(new File(this.getDataFolder(), "config.yml"));

      try (InputStream in = this.host.getResource("modules/" + this.id + "/config.yml")) {
         if (in != null) {
            cfg.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
         }
      } catch (IOException var7) {
      }

      this.config = cfg;
   }

   public final void saveConfig() {
      try {
         this.getConfig().save(new File(this.getDataFolder(), "config.yml"));
      } catch (IOException var2) {
         this.getLogger().warning("[" + this.id + "] config.yml konnte nicht gespeichert werden: " + var2.getMessage());
      }
   }

   public final void saveResource(String path, boolean replace) {
      File out = new File(this.getDataFolder(), path);
      if (!out.exists() || replace) {
         try {
            try (InputStream in = this.host.getResource("modules/" + this.id + "/" + path)) {
               if (in != null) {
                  File parent = out.getParentFile();
                  if (parent != null) {
                     parent.mkdirs();
                  }

                  Files.copy(in, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
                  return;
               }

               this.getLogger().warning("[" + this.id + "] Ressource fehlt im JAR: " + path);
            }
         } catch (IOException var9) {
            this.getLogger().warning("[" + this.id + "] Konnte " + path + " nicht speichern: " + var9.getMessage());
         }
      }
   }
}
