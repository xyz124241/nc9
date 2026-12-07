package de.neptun.clans;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class ClanCommand implements CommandExecutor, TabCompleter {
   private final ClansPlugin plugin;

   public ClanCommand(ClansPlugin plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (sender instanceof Player p) {
         ClanManager mgr = this.plugin.manager();
         Clan clan = mgr.get(p.getUniqueId());
         if (args.length == 0) {
            if (clan == null) {
               this.help(p);
            } else {
               this.plugin.gui().openMain(p);
            }

            return true;
         } else {
            String var8 = args[0].toLowerCase(Locale.ROOT);
            switch (var8) {
               case "create":
                  this.create(p, clan, args);
                  break;
               case "invite":
                  this.invite(p, clan, args);
                  break;
               case "accept":
                  this.accept(p, clan, args);
                  break;
               case "leave":
                  this.leave(p, clan);
                  break;
               case "delete":
                  this.delete(p, clan, args);
                  break;
               default:
                  this.help(p);
            }

            return true;
         }
      } else {
         sender.sendMessage("Nur im Spiel.");
         return true;
      }
   }

   private void help(Player p) {
      Msg.chat(p, "Commands:");
      p.sendMessage(Msg.MM.deserialize("<#bbbbbb> /clan create <name> <dark_gray>- <gray>Create a clan (1-6 characters)"));
      p.sendMessage(Msg.MM.deserialize("<#bbbbbb> /clan invite <player> <dark_gray>- <gray>Invite a player"));
      p.sendMessage(Msg.MM.deserialize("<#bbbbbb> /clan accept <dark_gray>- <gray>Accept an invite"));
      p.sendMessage(Msg.MM.deserialize("<#bbbbbb> /clan leave <dark_gray>- <gray>Leave your clan"));
      p.sendMessage(Msg.MM.deserialize("<#bbbbbb> /clan delete <dark_gray>- <gray>Delete your clan (owner)"));
      p.sendMessage(Msg.MM.deserialize("<#bbbbbb> /clan <dark_gray>- <gray>Open the clan menu"));
   }

   private void create(Player p, Clan clan, String[] args) {
      if (clan != null) {
         Msg.send(p, "<#ff7b7b>You are already in a clan.");
      } else if (args.length < 2) {
         Msg.send(p, "<#ff7b7b>Usage: /clan create <name>");
      } else {
         String name = args[1];
         if (!name.matches("[A-Za-z0-9]{1,6}")) {
            Msg.send(p, "<#ff7b7b>The name must be 1 to 6 letters or numbers.");
         } else if (this.plugin.manager().byName(name) != null) {
            Msg.send(p, "<#ff7b7b>This clan already exists.");
         } else {
            this.plugin.manager().create(p, name);
            Msg.send(p, "Clan <bold>" + name + "</bold> created. Open the menu with <#bbbbbb>/clan<white>.");
         }
      }
   }

   private void invite(Player p, Clan clan, String[] args) {
      if (clan == null) {
         Msg.send(p, "<#ff7b7b>You are not in a clan.");
      } else if (!clan.can(p.getUniqueId(), ClanPerm.INVITE)) {
         Msg.send(p, "<#ff7b7b>No permission.");
      } else if (args.length < 2) {
         Msg.send(p, "<#ff7b7b>Usage: /clan invite <player>");
      } else {
         Player t = Bukkit.getPlayerExact(args[1]);
         if (t == null) {
            Msg.send(p, "<#ff7b7b>Player not found.");
         } else if (!t.equals(p) && this.plugin.manager().get(t.getUniqueId()) == null) {
            this.plugin.manager().refreshLimit(clan);
            if (clan.members.size() >= clan.limit) {
               Msg.send(p, "<#ff7b7b>Your clan is full (" + clan.members.size() + "/" + clan.limit + ").");
            } else {
               this.plugin.manager().invite(t, clan);
               Msg.send(p, "Invite sent to <bold>" + t.getName() + "</bold>.");
               Component msg = Msg.MM
                  .deserialize(
                     "<gradient:#2d6bff:#e5edff><bold>Clan</bold></gradient> <#bbbbbb>\u00bb <white>You were invited to clan <bold>"
                        + clan.name
                        + "</bold>. <#bbbbbb><underlined>[Accept]"
                  )
                  .clickEvent(ClickEvent.runCommand("/clan accept " + clan.name));
               t.sendMessage(msg);
            }
         } else {
            Msg.send(p, "<#ff7b7b>This player cannot be invited.");
         }
      }
   }

   private void accept(Player p, Clan clan, String[] args) {
      if (clan != null) {
         Msg.send(p, "<#ff7b7b>You are already in a clan.");
      } else {
         List<String> pending = this.plugin.manager().pendingInvites(p.getUniqueId());
         if (pending.isEmpty()) {
            Msg.send(p, "<#ff7b7b>You have no open invite.");
         } else {
            String key = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : pending.get(pending.size() - 1);
            if (!pending.contains(key)) {
               Msg.send(p, "<#ff7b7b>No invite from this clan.");
            } else {
               Clan target = this.plugin.manager().byName(key);
               if (target == null) {
                  Msg.send(p, "<#ff7b7b>This clan no longer exists.");
               } else {
                  this.plugin.manager().refreshLimit(target);
                  if (target.members.size() >= target.limit) {
                     Msg.send(p, "<#ff7b7b>This clan is full.");
                  } else {
                     this.plugin.manager().addMember(target, p);
                     this.plugin.manager().clearInvites(p.getUniqueId());
                     Msg.send(p, "You joined clan <bold>" + target.name + "</bold>.");

                     for (UUID u : target.members.keySet()) {
                        Player m = Bukkit.getPlayer(u);
                        if (m != null && !m.equals(p)) {
                           Msg.send(m, "<bold>" + p.getName() + "</bold> joined the clan.");
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void leave(Player p, Clan clan) {
      if (clan == null) {
         Msg.send(p, "<#ff7b7b>You are not in a clan.");
      } else if (clan.owner.equals(p.getUniqueId())) {
         Msg.send(p, "<#ff7b7b>Owners cannot leave. Use <#bbbbbb>/clan delete<#ff7b7b>.");
      } else {
         this.plugin.manager().removeMember(clan, p.getUniqueId());
         Msg.send(p, "You left the clan.");

         for (UUID u : clan.members.keySet()) {
            Player m = Bukkit.getPlayer(u);
            if (m != null) {
               Msg.send(m, "<bold>" + p.getName() + "</bold> left the clan.");
            }
         }
      }
   }

   private void delete(Player p, Clan clan, String[] args) {
      if (clan == null) {
         Msg.send(p, "<#ff7b7b>You are not in a clan.");
      } else if (!clan.owner.equals(p.getUniqueId())) {
         Msg.send(p, "<#ff7b7b>Only the owner can delete the clan.");
      } else if (args.length >= 2 && args[1].equalsIgnoreCase("confirm")) {
         List<UUID> members = new ArrayList<>(clan.members.keySet());
         this.plugin.manager().delete(clan);

         for (UUID u : members) {
            Player m = Bukkit.getPlayer(u);
            if (m != null) {
               m.closeInventory();
               Msg.send(m, "Clan <bold>" + clan.name + "</bold> was deleted.");
            }
         }
      } else {
         Msg.send(p, "Are you sure? Type <#bbbbbb>/clan delete confirm<white>.");
      }
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> out = new ArrayList<>();
      if (!(sender instanceof Player p)) {
         return out;
      } else {
         if (args.length == 1) {
            for (String s : List.of("create", "invite", "accept", "leave", "delete")) {
               if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                  out.add(s);
               }
            }
         } else if (args.length == 2 && args[0].equalsIgnoreCase("invite")) {
            for (Player o : Bukkit.getOnlinePlayers()) {
               if (o.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                  out.add(o.getName());
               }
            }
         } else if (args.length == 2 && args[0].equalsIgnoreCase("accept")) {
            out.addAll(this.plugin.manager().pendingInvites(p.getUniqueId()));
         } else if (args.length == 2 && args[0].equalsIgnoreCase("delete")) {
            out.add("confirm");
         }

         return out;
      }
   }
}
