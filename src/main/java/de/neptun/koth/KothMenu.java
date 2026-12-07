package de.neptun.koth;

import java.util.ArrayList;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class KothMenu {
   private KothMenu() {
   }

   private static ItemStack item(Material var0, String var1, String... var2) {
      ItemStack var3 = new ItemStack(var0);
      ItemMeta var4 = var3.getItemMeta();
      var4.displayName(Text.item(var1));
      ArrayList var5 = new ArrayList();

      for (String var9 : var2) {
         var5.add(Text.item(var9));
      }

      var4.lore(var5);
      var3.setItemMeta(var4);
      return var3;
   }

   private static String previewAb(KothPlugin var0, Koth var1, boolean var2) {
      return var0.koths().actionbarText(var1, var2, "Player", "01:23");
   }

   private static ItemStack pane() {
      return item(Material.GRAY_STAINED_GLASS_PANE, " ");
   }

   private static String onoff(boolean var0) {
      return var0 ? "&fON" : "&8OFF";
   }

   public static void openMain(KothPlugin var0, Player var1) {
      KothHolder var2 = new KothHolder(KothHolder.Type.MAIN, "");
      Inventory var3 = Bukkit.createInventory(var2, 54, Text.c("&8KOTH Menu"));
      var2.setInventory(var3);
      fillMain(var0, var3);
      var1.openInventory(var3);
   }

   private static void fillMain(KothPlugin var0, Inventory var1) {
      for (int var2 = 0; var2 < 54; var2++) {
         var1.setItem(var2, null);
      }

      int var6 = 0;

      for (Koth var4 : var0.koths().all().values()) {
         if (var6 >= 45) {
            break;
         }

         Material var5 = var0.koths().isGlobalEnabled() && var4.enabled ? (var4.running ? Material.BEACON : Material.LIME_CONCRETE) : Material.RED_CONCRETE;
         var1.setItem(
            var6++,
            item(
               var5,
               "&f&l" + var4.display,
               "&8Name: &f" + var4.name,
               "&8Enabled: " + onoff(var4.enabled),
               "&8Running: " + onoff(var4.running),
               "&8Capture time: &f" + Text.time(var4.captureSeconds),
               "&8Auto start: &f" + var4.autoText(),
               "&8Region: &f" + (var4.hasRegion ? "set" : "not set"),
               " ",
               "&fLeft-click: &8settings",
               "&fRight-click: &8enable / disable"
            )
         );
      }

      for (int var7 = 45; var7 < 54; var7++) {
         var1.setItem(var7, pane());
      }

      var1.setItem(45, item(Material.COMPARATOR, "&f&lReload", "&8Reload config and koths.yml"));
      var1.setItem(47, item(Material.BLAZE_ROD, "&f&lGet KOTH Wand", "&8Left-click block: &fpos 1", "&8Right-click block: &fpos 2"));
      boolean var8 = var0.koths().isGlobalEnabled();
      var1.setItem(
         49,
         item(
            var8 ? Material.LIME_DYE : Material.GRAY_DYE,
            "&f&lKOTH system: " + onoff(var8),
            "&8Turns ALL koths on / off",
            "&8(running koths stop when turned off)",
            " ",
            "&fClick: &8toggle"
         )
      );
      var1.setItem(51, item(Material.EMERALD, "&f&lCreate new KOTH", "&8Select an area with the wand first,", "&8then click and type a name in chat."));
      var1.setItem(53, item(Material.BARRIER, "&f&lClose"));
   }

   public static void handleMain(KothPlugin var0, InventoryClickEvent var1) {
      Player var2 = (Player)var1.getWhoClicked();
      int var3 = var1.getRawSlot();
      Inventory var4 = var1.getView().getTopInventory();
      if (var3 >= 0 && var3 < 54) {
         if (var3 < 45) {
            ArrayList var5 = new ArrayList<>(var0.koths().all().values());
            if (var3 < var5.size()) {
               Koth var6 = (Koth)var5.get(var3);
               if (var1.getClick().isRightClick()) {
                  var6.enabled = !var6.enabled;
                  var0.koths().scheduleNext(var6);
                  var0.koths().save();
                  fillMain(var0, var4);
               } else {
                  openSettings(var0, var2, var6);
               }
            }
         } else {
            switch (var3) {
               case 45:
                  var0.reloadAll();
                  var0.msg(var2, "reloaded");
                  fillMain(var0, var4);
               case 46:
               case 48:
               case 50:
               case 52:
               default:
                  break;
               case 47:
                  var2.getInventory().addItem(new ItemStack[]{var0.wand()});
                  var0.msg(var2, "wand-given");
                  break;
               case 49:
                  var0.koths().setGlobalEnabled(!var0.koths().isGlobalEnabled());
                  fillMain(var0, var4);
                  break;
               case 51:
                  var0.prompts.put(var2.getUniqueId(), new String[]{"create", ""});
                  var2.closeInventory();
                  var0.msg(var2, "prompt-create");
                  break;
               case 53:
                  var2.closeInventory();
            }
         }
      }
   }

   public static void openSettings(KothPlugin var0, Player var1, Koth var2) {
      KothHolder var3 = new KothHolder(KothHolder.Type.SETTINGS, var2.name);
      Inventory var4 = Bukkit.createInventory(var3, 54, Text.c("&8KOTH: &f" + var2.name));
      var3.setInventory(var4);
      fillSettings(var0, var4, var2);
      var1.openInventory(var4);
   }

   private static void fillSettings(KothPlugin var0, Inventory var1, Koth var2) {
      for (int var3 = 0; var3 < 54; var3++) {
         var1.setItem(var3, pane());
      }

      var1.setItem(4, item(Material.BEACON, "&f&l" + var2.display, "&8Name: &f" + var2.name, "&8Status: &f" + (var2.running ? "running" : "idle")));
      var1.setItem(
         10,
         item(
            var2.enabled ? Material.LIME_DYE : Material.GRAY_DYE,
            "&f&lEnabled: " + onoff(var2.enabled),
            "&8Disabled koths never start automatically",
            "&8and are stopped immediately.",
            " ",
            "&fClick: &8toggle"
         )
      );
      var1.setItem(
         11,
         item(
            var2.running ? Material.REDSTONE_TORCH : Material.LEVER,
            var2.running ? "&f&lStop KOTH" : "&f&lStart KOTH now",
            "&fClick: &8" + (var2.running ? "stop" : "start")
         )
      );
      var1.setItem(
         12,
         item(
            Material.CLOCK,
            "&f&lCapture time: &f" + Text.time(var2.captureSeconds),
            "&8Seconds a player must stand alone",
            "&8in the zone to win.",
            " ",
            "&fLeft: &8+10s  &fRight: &8-10s",
            "&fShift: &8+/-60s"
         )
      );
      var1.setItem(
         13,
         item(
            Material.HOPPER,
            "&f&lMax duration: &f" + (var2.maxDurationSeconds > 0 ? Text.time(var2.maxDurationSeconds) : "unlimited"),
            "&8KOTH ends without a winner after this time.",
            "&80 = unlimited",
            " ",
            "&fLeft: &8+1min  &fRight: &8-1min",
            "&fShift: &8+/-10min"
         )
      );
      var1.setItem(
         14,
         item(
            Material.REPEATER,
            "&f&lAuto start: &f" + var2.autoText(),
            "&8Starts the KOTH on its own (interval).",
            "&80 = no interval. Fixed times (e.g. daily 12:30,",
            "&8Sat 17:40): &f/koth schedule " + var2.name + " add <HH:mm> [days]",
            " ",
            "&fLeft: &8+5min  &fRight: &8-5min",
            "&fShift: &8+/-30min"
         )
      );
      var1.setItem(
         15,
         item(
            Material.COMPARATOR,
            "&f&lMin. players online: &f" + var2.minOnline,
            "&8Auto start only if this many",
            "&8players are online.",
            " ",
            "&fLeft: &8+1  &fRight: &8-1  &fShift: &8+/-5"
         )
      );
      var1.setItem(
         16,
         item(
            Material.TNT,
            "&f&lContested: &fpause progress",
            "&8While 2+ players are inside the zone",
            "&8the timer stops. It continues when only",
            "&8the capturer is left. If the capturer",
            "&8leaves, the next player starts from 0."
         )
      );
      var1.setItem(19, item(Material.PAPER, "&f&lBroadcasts: " + onoff(var2.broadcast), "&8Start / capture / win messages in chat.", " ", "&fClick: &8toggle"));
      var1.setItem(
         20,
         item(
            Material.COMPASS,
            "&f&lAction bar: " + onoff(var2.actionbar),
            "&8Shows the capture timer to players",
            "&8inside the zone.",
            " ",
            "&fClick: &8toggle"
         )
      );
      var1.setItem(21, item(Material.NAME_TAG, "&f&lDisplay name: &f" + var2.display, "&8Used in messages and placeholders.", " ", "&fClick: &8change in chat"));
      var1.setItem(22, item(Material.BLAZE_ROD, "&f&lSet region from wand", "&8Current: &f" + var2.regionText(), " ", "&fClick: &8use your wand selection"));
      var1.setItem(23, item(Material.ENDER_PEARL, "&f&lTeleport to KOTH", "&fClick: &8teleport"));
      ArrayList<String> var6 = new ArrayList<>();
      var6.add("&8Commands run from console when someone wins.");
      var6.add("&8%player% = winner");
      var6.add(" ");
      if (var2.rewards.isEmpty()) {
         var6.add("&8(no rewards)");
      }

      for (String var5 : var2.rewards) {
         var6.add("&f- " + var5);
      }

      var6.add(" ");
      var6.add("&fLeft: &8add command   &fRight: &8clear all");
      var1.setItem(24, item(Material.CHEST, "&f&lRewards (" + var2.rewards.size() + ")", var6.toArray(new String[0])));
      var1.setItem(
         25,
         item(
            Material.TRIPWIRE_HOOK,
            "&f&lAdd crate key reward",
            "&8Crate key (NeptunCore crates) for the winner.",
            "&8Type in chat: &f<key> [amount]",
            "&8Example: &fhill 1  &8(crate id, amount)",
            " ",
            "&fClick: &8add in chat"
         )
      );
      String var7 = previewAb(var0, var2, false);
      String var8 = previewAb(var0, var2, true);
      var1.setItem(
         28,
         item(
            Material.WRITABLE_BOOK,
            "&f&lAction bar text (capturing)",
            "&8Shown above the hotbar to the capturer.",
            "&8Preview: &f" + var7,
            "&8Placeholders: &f%koth% %time% %player%",
            "&8MiniMessage colors allowed.",
            " ",
            "&fLeft: &8edit in chat   &fShift+Right: &8reset"
         )
      );
      var1.setItem(
         29,
         item(
            Material.BOOK,
            "&f&lAction bar text (contested)",
            "&8Shown when 2+ players are in the zone.",
            "&8Preview: &f" + var8,
            " ",
            "&fLeft: &8edit in chat   &fShift+Right: &8reset"
         )
      );
      var1.setItem(
         30,
         item(
            Material.ENDER_EYE,
            "&f&lBoss bar: " + onoff(var2.bossbar),
            "&8Progress bar at the top of the screen.",
            "&8Shown to: &f" + var0.getConfig().getString("bossbar.show-to", "all") + " &8(see config.yml)",
            " ",
            "&fClick: &8toggle"
         )
      );
      var1.setItem(
         31,
         item(
            Material.MAGENTA_DYE,
            "&f&lBoss bar color: &f" + var2.bbColor,
            "&8Pink, blue, red, green, yellow, purple, white",
            " ",
            "&fLeft: &8next   &fRight: &8previous"
         )
      );
      var1.setItem(32, item(Material.LADDER, "&f&lBoss bar style: &f" + var2.bbStyle, "&8Solid or segmented bar", " ", "&fLeft: &8next   &fRight: &8previous"));
      var1.setItem(
         33,
         item(
            Material.OAK_SIGN,
            "&f&lBoss bar title",
            "&8Preview: &f" + var0.koths().bossbarTitle(var2),
            "&8Placeholders: &f%koth% %status% %time% %player%",
            "&8MiniMessage colors allowed.",
            " ",
            "&fLeft: &8edit in chat   &fShift+Right: &8reset"
         )
      );
      var1.setItem(40, item(Material.TNT, "&f&lDelete KOTH", "&fShift + Right-click: &8delete forever"));
      var1.setItem(49, item(Material.ARROW, "&f&lBack"));
   }

   private static String cycle(String[] var0, String var1, boolean var2) {
      int var3 = 0;

      for (int var4 = 0; var4 < var0.length; var4++) {
         if (var0[var4].equalsIgnoreCase(var1)) {
            var3 = var4;
         }
      }

      var3 = (var3 + (var2 ? var0.length - 1 : 1)) % var0.length;
      return var0[var3];
   }

   private static int step(int var0, int var1, boolean var2, int var3) {
      return Math.max(var3, var0 + (var2 ? -var1 : var1));
   }

   public static void handleSettings(KothPlugin var0, InventoryClickEvent var1) {
      Player var2 = (Player)var1.getWhoClicked();
      KothHolder var3 = (KothHolder)var1.getView().getTopInventory().getHolder();
      Koth var4 = var0.koths().get(var3.koth);
      if (var4 == null) {
         var2.closeInventory();
      } else {
         int var5 = var1.getRawSlot();
         ClickType var6 = var1.getClick();
         boolean var7 = var6.isRightClick();
         boolean var8 = var6.isShiftClick();
         Inventory var9 = var1.getView().getTopInventory();
         boolean var10 = true;
         switch (var5) {
            case 10:
               var4.enabled = !var4.enabled;
               var0.koths().scheduleNext(var4);
               break;
            case 11:
               if (var4.running) {
                  var0.koths().stop(var4, "stopped");
               } else {
                  String var15 = var0.koths().start(var4);
                  if (var15 != null) {
                     var0.msg(var2, var15);
                  }
               }
               break;
            case 12:
               var4.captureSeconds = step(var4.captureSeconds, var8 ? 60 : 10, var7, 5);
               break;
            case 13:
               var4.maxDurationSeconds = step(var4.maxDurationSeconds, var8 ? 600 : 60, var7, 0);
               break;
            case 14:
               var4.intervalMinutes = step(var4.intervalMinutes, var8 ? 30 : 5, var7, 0);
               var0.koths().scheduleNext(var4);
               break;
            case 15:
               var4.minOnline = step(var4.minOnline, var8 ? 5 : 1, var7, 1);
            case 16:
               break;
            case 17:
            case 18:
            case 26:
            case 27:
            case 34:
            case 35:
            case 36:
            case 37:
            case 38:
            case 39:
            case 41:
            case 42:
            case 43:
            case 44:
            case 45:
            case 46:
            case 47:
            case 48:
            default:
               var10 = false;
               break;
            case 19:
               var4.broadcast = !var4.broadcast;
               break;
            case 20:
               var4.actionbar = !var4.actionbar;
               break;
            case 21:
               var0.prompts.put(var2.getUniqueId(), new String[]{"display", var4.name});
               var2.closeInventory();
               var0.msg(var2, "prompt-display");
               return;
            case 22:
               String var11 = var0.applySelection(var2, var4);
               if (var11 == null) {
                  var0.msg(var2, "region-set", "%koth%", var4.display);
               } else {
                  var0.msg(var2, var11);
                  var10 = false;
               }
               break;
            case 23:
               World var12 = Bukkit.getWorld(var4.world);
               if (var4.hasRegion && var12 != null) {
                  var2.closeInventory();
                  var2.teleport(
                     new Location(
                        var12,
                        (Math.min(var4.x1, var4.x2) + Math.max(var4.x1, var4.x2)) / 2.0 + 0.5,
                        Math.max(var4.y1, var4.y2) + 1.0,
                        (Math.min(var4.z1, var4.z2) + Math.max(var4.z1, var4.z2)) / 2.0 + 0.5
                     )
                  );
               } else {
                  var0.msg(var2, "no-region");
               }

               return;
            case 24:
               if (!var7) {
                  var0.prompts.put(var2.getUniqueId(), new String[]{"reward", var4.name});
                  var2.closeInventory();
                  var0.msg(var2, "prompt-reward");
                  return;
               }

               var4.rewards.clear();
               break;
            case 25:
               var0.prompts.put(var2.getUniqueId(), new String[]{"key", var4.name});
               var2.closeInventory();
               var0.msg(var2, "prompt-key");
               return;
            case 28:
            case 29:
            case 33:
               boolean var13 = var5 == 28;
               if (!var7 || !var8) {
                  var0.prompts.put(var2.getUniqueId(), new String[]{var5 == 33 ? "bbtitle" : (var13 ? "abcap" : "abcont"), var4.name});
                  var2.closeInventory();
                  var0.msg(var2, var5 == 33 ? "prompt-bossbar" : "prompt-actionbar");
                  return;
               }

               if (var5 == 33) {
                  var4.bbTitle = "";
               } else if (var13) {
                  var4.abCapturing = "";
               } else {
                  var4.abContested = "";
               }
               break;
            case 30:
               var4.bossbar = !var4.bossbar;
               break;
            case 31:
               var4.bbColor = cycle(KothManager.BAR_COLORS, var4.bbColor, var7);
               break;
            case 32:
               var4.bbStyle = cycle(KothManager.BAR_STYLES, var4.bbStyle, var7);
               break;
            case 40:
               if (var7 && var8) {
                  String var14 = var4.display;
                  var0.koths().delete(var4);
                  var0.msg(var2, "deleted", "%koth%", var14);
                  openMain(var0, var2);
               }

               return;
            case 49:
               openMain(var0, var2);
               return;
         }

         if (var10) {
            var0.koths().save();
            fillSettings(var0, var9, var4);
         }
      }
   }
}
