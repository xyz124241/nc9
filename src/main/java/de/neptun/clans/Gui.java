package de.neptun.clans;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MenuType;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.inventory.view.AnvilView;

public final class Gui {
   static final String ARROW = "<#9a9a9a>\u00bb";
   private final ClansPlugin plugin;
   final Map<UUID, Clan> anvilSessions = new HashMap<>();

   public Gui(ClansPlugin plugin) {
      this.plugin = plugin;
   }

   static ItemStack item(Material m, String name, String... lore) {
      ItemStack it = new ItemStack(m);
      ItemMeta meta = it.getItemMeta();
      meta.displayName(Msg.c(name));
      if (lore.length > 0) {
         meta.lore(Arrays.stream(lore).map(Msg::c).toList());
      }

      meta.addItemFlags(ItemFlag.values());
      it.setItemMeta(meta);
      return it;
   }

   static void fill(Inventory inv) {
      ItemStack pane = item(Material.GRAY_STAINED_GLASS_PANE, " ");

      for (int i = 0; i < inv.getSize(); i++) {
         inv.setItem(i, pane);
      }
   }

   static String yesNo(boolean b) {
      return b ? "<white>Yes" : "<#7a7a7a>No";
   }

   static String title(String text) {
      return "<#9a9a9a>Clan <#9a9a9a>\u00bb <white>" + text;
   }

   ItemStack head(UUID id, String name, Rank r, String... extra) {
      ClanManager m = this.plugin.manager();
      List<String> lore = new ArrayList<>();
      lore.add("<gray>Rank: " + r.colored());
      lore.add("<gray>K/D: <white>" + ClanManager.fmt(m.kd(id)));
      lore.add("<gray>Kills: <white>" + m.kills(id) + " <gray>Deaths: <white>" + m.deaths(id));
      lore.addAll(Arrays.asList(extra));
      ItemStack head = item(Material.PLAYER_HEAD, r.color + "<bold>" + name, lore.toArray(new String[0]));
      SkullMeta sm = (SkullMeta)head.getItemMeta();
      sm.setOwningPlayer(Bukkit.getOfflinePlayer(id));
      head.setItemMeta(sm);
      return head;
   }

   public void closeAll() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         InventoryHolder h = p.getOpenInventory().getTopInventory().getHolder();
         if (h instanceof Gui.ClanMenu || h instanceof Gui.EnderHolder || this.anvilSessions.containsKey(p.getUniqueId())) {
            p.closeInventory();
         }
      }
   }

   public void openMain(Player p) {
      Clan c = this.plugin.manager().get(p.getUniqueId());
      if (c != null) {
         p.openInventory(new Gui.MainMenu(this, c, p).getInventory());
      }
   }

   public void openEnder(Player p, Clan c) {
      if (c.ender == null) {
         Gui.EnderHolder h = new Gui.EnderHolder();
         Inventory inv = Bukkit.createInventory(h, 27, Msg.c(title("Ender Chest")));
         if (c.enderData != null) {
            try {
               inv.setContents(ItemStack.deserializeItemsFromBytes(c.enderData));
            } catch (Exception var6) {
               this.plugin.getLogger().warning("Could not load the ender chest of " + c.name + ".");
            }
         }

         h.inv = inv;
         h.clan = c;
         c.ender = inv;
      }

      p.openInventory(c.ender);
   }

   public void openTagInput(Player p, Clan c) {
      p.closeInventory();
      AnvilView view = (AnvilView)MenuType.ANVIL.create(p, Msg.c(title("Name Tag")));
      view.getTopInventory().setFirstItem(item(Material.PAPER, ClanText.plain(c.tag)));
      this.anvilSessions.put(p.getUniqueId(), c);
      p.openInventory(view);
   }

   static boolean canManage(Clan clan, UUID viewer, UUID target) {
      Rank v = clan.rank(viewer);
      Rank t = clan.rank(target);
      if (v == null || t == null || viewer.equals(target) || t == Rank.OWNER) {
         return false;
      } else {
         return v == Rank.OWNER ? true : clan.can(viewer, ClanPerm.MANAGE) && v.ordinal() > t.ordinal();
      }
   }

   ItemStack anvilResult(String text) {
      if (text != null && !text.isBlank()) {
         String err = ClanText.validate(text);
         if (err != null) {
            return item(Material.PAPER, "<#ff7b7b>" + err);
         } else {
            ItemStack it = new ItemStack(Material.PAPER);
            ItemMeta meta = it.getItemMeta();
            meta.displayName(ClanText.component(text));
            meta.lore(List.of(Msg.c("<#9a9a9a>Click to confirm")));
            it.setItemMeta(meta);
            return it;
         }
      } else {
         return item(Material.PAPER, "<#9a9a9a>Type a name");
      }
   }

   void confirmTag(Player p, InventoryView view) {
      Clan c = this.anvilSessions.get(p.getUniqueId());
      if (c != null && view instanceof AnvilView av) {
         if (!c.can(p.getUniqueId(), ClanPerm.NAMETAG)) {
            p.closeInventory();
         } else {
            String text = av.getRenameText();
            String err = ClanText.validate(text);
            if (err != null) {
               Msg.send(p, "<#ff7b7b>" + err);
            } else {
               c.setTag(text);
               this.plugin.manager().save();
               p.closeInventory();
               Msg.send(p, "Name tag updated.");
               Bukkit.getScheduler().runTask(this.plugin.host(), () -> this.openMain(p));
            }
         }
      }
   }

   ClansPlugin plugin() {
      return this.plugin;
   }

   abstract static class ClanMenu implements InventoryHolder {
      final Gui gui;
      final Clan clan;
      Inventory inv;

      ClanMenu(Gui gui, Clan clan) {
         this.gui = gui;
         this.clan = clan;
      }

      public Inventory getInventory() {
         return this.inv;
      }

      abstract void click(Player var1, int var2, ClickType var3);
   }

   static final class EnderHolder implements InventoryHolder {
      Inventory inv;
      Clan clan;

      EnderHolder() {
      }

      public Inventory getInventory() {
         return this.inv;
      }
   }

   static final class MainMenu extends Gui.ClanMenu {
      MainMenu(Gui gui, Clan clan, Player p) {
         super(gui, clan);
         this.inv = Bukkit.createInventory(this, 27, Msg.c(Gui.title("<bold>" + clan.name)));
         this.build(p);
      }

      void build(Player p) {
         Gui.fill(this.inv);
         UUID u = p.getUniqueId();
         Rank r = this.clan.rank(u);
         ClanManager m = this.gui.plugin.manager();
         this.inv
            .setItem(
               4,
               Gui.item(
                  Material.NETHER_STAR,
                  "<white><bold>" + this.clan.name,
                  "<gray>Members: <white>" + this.clan.members.size() + "/" + this.clan.limit,
                  "<gray>Clan K/D: <white>" + ClanManager.fmt(m.clanKd(this.clan)),
                  "<gray>Your rank: " + r.colored(),
                  "<gray>Tag: <white>" + this.clan.tag
               )
            );
         this.inv
            .setItem(
               10,
               Gui.item(
                  Material.WHITE_BED,
                  "<white><bold>Clan Home",
                  "<gray>Left click: <white>Teleport",
                  "<gray>Right click: <white>Set home",
                  " ",
                  "<gray>Teleport: " + Gui.yesNo(this.clan.can(u, ClanPerm.HOME)),
                  "<gray>Set: " + Gui.yesNo(this.clan.can(u, ClanPerm.SETHOME))
               )
            );
         this.inv.setItem(12, Gui.item(Material.ENDER_CHEST, "<white><bold>Ender Chest", "<gray>Access: " + Gui.yesNo(this.clan.can(u, ClanPerm.ENDERCHEST))));
         this.inv.setItem(14, Gui.item(Material.NAME_TAG, "<white><bold>Name Tag", "<gray>Access: " + Gui.yesNo(this.clan.can(u, ClanPerm.NAMETAG))));
         this.inv.setItem(16, Gui.item(Material.PLAYER_HEAD, "<white><bold>Members", "<gray>" + this.clan.members.size() + "/" + this.clan.limit));
         if (r == Rank.OWNER) {
            this.inv.setItem(20, Gui.item(Material.COMPARATOR, "<white><bold>Permissions"));
         }

         this.inv.setItem(24, Gui.item(Material.IRON_SWORD, "<white><bold>Top Clans", "<gray>Best 5 by K/D"));
      }

      @Override
      void click(Player p, int slot, ClickType type) {
         UUID u = p.getUniqueId();
         switch (slot) {
            case 10:
               if (type.isRightClick()) {
                  if (!this.clan.can(u, ClanPerm.SETHOME)) {
                     Msg.send(p, "<#ff7b7b>No permission.");
                     return;
                  }

                  this.clan.home = p.getLocation();
                  this.gui.plugin.manager().save();
                  Msg.send(p, "Clan home set.");
                  this.build(p);
               } else {
                  if (!this.clan.can(u, ClanPerm.HOME)) {
                     Msg.send(p, "<#ff7b7b>No permission.");
                     return;
                  }

                  if (this.clan.home == null) {
                     Msg.send(p, "<#ff7b7b>No clan home set.");
                     return;
                  }

                  p.closeInventory();
                  p.teleportAsync(this.clan.home);
                  Msg.send(p, "Teleported.");
               }
            case 11:
            case 13:
            case 15:
            case 17:
            case 18:
            case 19:
            case 21:
            case 22:
            case 23:
            default:
               break;
            case 12:
               if (!this.clan.can(u, ClanPerm.ENDERCHEST)) {
                  Msg.send(p, "<#ff7b7b>No permission.");
                  return;
               }

               this.gui.openEnder(p, this.clan);
               break;
            case 14:
               if (!this.clan.can(u, ClanPerm.NAMETAG)) {
                  Msg.send(p, "<#ff7b7b>No permission.");
                  return;
               }

               this.gui.openTagInput(p, this.clan);
               break;
            case 16:
               p.openInventory(new Gui.MembersMenu(this.gui, this.clan, p).getInventory());
               break;
            case 20:
               if (this.clan.rank(u) == Rank.OWNER) {
                  p.openInventory(new Gui.PermsMenu(this.gui, this.clan).getInventory());
               }
               break;
            case 24:
               p.openInventory(new Gui.TopMenu(this.gui, this.clan).getInventory());
         }
      }
   }

   static final class MemberMenu extends Gui.ClanMenu {
      private final UUID target;

      MemberMenu(Gui gui, Clan clan, Player p, UUID target) {
         super(gui, clan);
         this.target = target;
         this.inv = Bukkit.createInventory(this, 27, Msg.c(Gui.title(clan.names.getOrDefault(target, "?"))));
         this.build(p);
      }

      void build(Player p) {
         Gui.fill(this.inv);
         Rank r = this.clan.rank(this.target);
         this.inv.setItem(4, this.gui.head(this.target, this.clan.names.getOrDefault(this.target, "?"), r));
         boolean owner = this.clan.rank(p.getUniqueId()) == Rank.OWNER;
         if (owner) {
            this.inv
               .setItem(
                  10,
                  Gui.item(
                     Material.LIME_DYE,
                     "<white><bold>Promote",
                     r.ordinal() < Rank.ADMIN.ordinal() ? "<gray>" + r.colored() + " <gray>\u00bb " + r.next().colored() : "<#7a7a7a>Highest rank"
                  )
               );
            this.inv
               .setItem(
                  12,
                  Gui.item(
                     Material.GRAY_DYE,
                     "<white><bold>Demote",
                     r.ordinal() > Rank.MEMBER.ordinal() ? "<gray>" + r.colored() + " <gray>\u00bb " + r.prev().colored() : "<#7a7a7a>Lowest rank"
                  )
               );
         }

         this.inv.setItem(14, Gui.item(Material.BARRIER, "<white><bold>Kick"));
         this.inv.setItem(22, Gui.item(Material.ARROW, "<white>Back"));
      }

      @Override
      void click(Player p, int slot, ClickType type) {
         UUID me = p.getUniqueId();
         if (slot == 22) {
            p.openInventory(new Gui.MembersMenu(this.gui, this.clan, p).getInventory());
         } else if (Gui.canManage(this.clan, me, this.target) && this.clan.rank(this.target) != null) {
            Rank r = this.clan.rank(this.target);
            boolean owner = this.clan.rank(me) == Rank.OWNER;
            switch (slot) {
               case 10:
                  if (owner && r.ordinal() < Rank.ADMIN.ordinal()) {
                     this.clan.members.put(this.target, r.next());
                     this.gui.plugin.manager().save();
                     this.build(p);
                  }
               case 11:
               case 13:
               default:
                  break;
               case 12:
                  if (owner && r.ordinal() > Rank.MEMBER.ordinal()) {
                     this.clan.members.put(this.target, r.prev());
                     this.gui.plugin.manager().save();
                     this.build(p);
                  }
                  break;
               case 14:
                  String name = this.clan.names.getOrDefault(this.target, "?");
                  this.gui.plugin.manager().removeMember(this.clan, this.target);
                  Player t = Bukkit.getPlayer(this.target);
                  if (t != null) {
                     t.closeInventory();
                     Msg.send(t, "You were kicked from the clan.");
                  }

                  Msg.send(p, "<bold>" + name + "</bold> was kicked.");
                  p.openInventory(new Gui.MembersMenu(this.gui, this.clan, p).getInventory());
            }
         } else {
            p.openInventory(new Gui.MembersMenu(this.gui, this.clan, p).getInventory());
         }
      }
   }

   static final class MembersMenu extends Gui.ClanMenu {
      private final Map<Integer, UUID> slots = new HashMap<>();

      MembersMenu(Gui gui, Clan clan, Player p) {
         super(gui, clan);
         this.inv = Bukkit.createInventory(this, 54, Msg.c(Gui.title("Members")));
         this.build(p);
      }

      void build(Player p) {
         Gui.fill(this.inv);
         this.slots.clear();
         List<UUID> sorted = new ArrayList<>(this.clan.members.keySet());
         sorted.sort((a, b) -> {
            int c = Integer.compare(this.clan.rank(b).ordinal(), this.clan.rank(a).ordinal());
            return c != 0 ? c : this.clan.names.getOrDefault(a, "").compareToIgnoreCase(this.clan.names.getOrDefault(b, ""));
         });
         int slot = 0;

         for (UUID id : sorted) {
            if (slot >= 45) {
               break;
            }

            boolean manage = Gui.canManage(this.clan, p.getUniqueId(), id);
            this.inv.setItem(slot, this.gui.head(id, this.clan.names.getOrDefault(id, "?"), this.clan.rank(id), manage ? "<#9a9a9a>Click to manage" : " "));
            this.slots.put(slot, id);
            slot++;
         }

         this.inv.setItem(49, Gui.item(Material.ARROW, "<white>Back"));
      }

      @Override
      void click(Player p, int slot, ClickType type) {
         if (slot == 49) {
            this.gui.openMain(p);
         } else {
            UUID target = this.slots.get(slot);
            if (target != null && Gui.canManage(this.clan, p.getUniqueId(), target)) {
               p.openInventory(new Gui.MemberMenu(this.gui, this.clan, p, target).getInventory());
            }
         }
      }
   }

   static final class PermsMenu extends Gui.ClanMenu {
      private static final int[] SLOTS = new int[]{10, 11, 12, 13, 14, 15};

      PermsMenu(Gui gui, Clan clan) {
         super(gui, clan);
         this.inv = Bukkit.createInventory(this, 27, Msg.c(Gui.title("Permissions")));
         this.build();
      }

      void build() {
         Gui.fill(this.inv);
         ClanPerm[] perms = ClanPerm.values();

         for (int i = 0; i < perms.length; i++) {
            ClanPerm p = perms[i];
            this.inv
               .setItem(
                  SLOTS[i],
                  Gui.item(
                     p.icon,
                     "<white><bold>" + p.label,
                     "<gray>From rank: " + this.clan.perms.get(p).colored(),
                     "<gray>Left: <white>higher <gray>Right: <white>lower"
                  )
               );
         }

         this.inv.setItem(16, Gui.item(Material.IRON_SWORD, "<white><bold>Friendly fire", "<gray>Enabled: " + Gui.yesNo(this.clan.friendlyFire)));
         this.inv.setItem(22, Gui.item(Material.ARROW, "<white>Back"));
      }

      @Override
      void click(Player p, int slot, ClickType type) {
         if (this.clan.rank(p.getUniqueId()) != Rank.OWNER) {
            p.closeInventory();
         } else if (slot == 22) {
            this.gui.openMain(p);
         } else if (slot == 16) {
            this.clan.friendlyFire = !this.clan.friendlyFire;
            this.gui.plugin.manager().save();
            this.build();
         } else {
            ClanPerm[] perms = ClanPerm.values();

            for (int i = 0; i < perms.length; i++) {
               if (SLOTS[i] == slot) {
                  Rank r = this.clan.perms.get(perms[i]);
                  this.clan.perms.put(perms[i], type.isRightClick() ? r.prev() : r.next());
                  this.gui.plugin.manager().save();
                  this.build();
                  return;
               }
            }
         }
      }
   }

   static final class TopMenu extends Gui.ClanMenu {
      private static final int[] SLOTS = new int[]{11, 12, 13, 14, 15};

      TopMenu(Gui gui, Clan clan) {
         super(gui, clan);
         this.inv = Bukkit.createInventory(this, 27, Msg.c(Gui.title("Top Clans")));
         this.build();
      }

      void build() {
         Gui.fill(this.inv);
         ClanManager m = this.gui.plugin.manager();
         List<Clan> list = new ArrayList<>();

         for (Clan c : m.all()) {
            list.add(c);
         }

         list.sort((a, b) -> Double.compare(m.clanKd(b), m.clanKd(a)));

         for (int i = 0; i < Math.min(5, list.size()); i++) {
            Clan c = list.get(i);
            this.inv
               .setItem(
                  SLOTS[i],
                  Gui.item(
                     Material.SHIELD,
                     "<white><bold>#" + (i + 1) + "</bold> " + c.tag,
                     "<gray>Clan K/D: <white>" + ClanManager.fmt(m.clanKd(c)),
                     "<gray>Members: <white>" + c.members.size(),
                     c == this.clan ? "<#9cc0ff>Your clan" : " "
                  )
               );
         }

         this.inv.setItem(22, Gui.item(Material.ARROW, "<white>Back"));
      }

      @Override
      void click(Player p, int slot, ClickType type) {
         if (slot == 22) {
            this.gui.openMain(p);
         }
      }
   }
}
