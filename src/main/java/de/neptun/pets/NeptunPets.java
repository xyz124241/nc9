package de.neptun.pets;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import de.neptun.core.Module;
import de.neptun.core.NeptunCore;

public final class NeptunPets extends Module {
   private PetManager pets;
   private Menus menus;
   private AnvilNamer anvil;

   public NeptunPets(NeptunCore host) {
      super(host, "pets");
   }

   @Override
   public String[] commands() {
      return new String[]{"np"};
   }

   @Override
   public String legacyFolder() {
      return "NeptunPets";
   }


   public void onEnable() {
      PetData.init(this.host());
      this.pets = new PetManager(this);
      this.anvil = new AnvilNamer(this);
      this.menus = new Menus(this);
      PluginManager pm = this.getServer().getPluginManager();
      pm.registerEvents(this.pets, this.host());
      pm.registerEvents(this.anvil, this.host());
      pm.registerEvents(this.menus, this.host());

      try {
         pm.registerEvents(new PushListener(), this.host());
      } catch (Throwable var4) {
         this.getLogger().warning("Schubsen-Einstellung nicht verf\u00fcgbar auf dieser Version: " + var4);
      }

      PluginCommand np = this.getCommand("np");
      if (np != null) {
         PetCommand handler = new PetCommand(this);
         np.setExecutor(handler);
         np.setTabCompleter(handler);
      }

      this.pets.start();
      this.getLogger().info("NeptunPets aktiv.");
   }

   PetManager pets() {
      return this.pets;
   }

   Menus menus() {
      return this.menus;
   }

   AnvilNamer anvil() {
      return this.anvil;
   }
}
