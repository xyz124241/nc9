package de.neptun.messages;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.Sound.Source;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.Title.Times;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

public final class MessageSender {
   private final NeptunMessages plugin;

   public MessageSender(NeptunMessages plugin) {
      this.plugin = plugin;
   }

   public MessageSender.Result broadcast(Draft draft, String senderNameForLog) {
      Set<String> excluded = new HashSet<>();

      for (String name : this.plugin.getConfig().getStringList("excluded-worlds")) {
         excluded.add(name.toLowerCase(Locale.ROOT));
      }

      int players = 0;
      int worlds = 0;

      for (World world : Bukkit.getWorlds()) {
         if (!excluded.contains(world.getName().toLowerCase(Locale.ROOT))) {
            List<Player> inWorld = world.getPlayers();
            if (!inWorld.isEmpty()) {
               worlds++;
            }

            for (Player target : inWorld) {
               this.deliver(target, draft, draft.sound);
               players++;
            }
         }
      }

      if (this.plugin.getConfig().getBoolean("log-to-console", true)) {
         String plain = PlainTextComponentSerializer.plainText().serialize(this.plugin.formatter().full(draft));
         this.plugin.getLogger().info("[messages] [" + senderNameForLog + "] -> " + players + " Spieler in " + worlds + " Welten: " + plain);
      }

      return new MessageSender.Result(players, worlds);
   }

   public void preview(Player admin, Draft draft) {
      admin.sendMessage(Component.text("\u25bc Vorschau (nur f\u00fcr dich sichtbar)", NamedTextColor.GRAY));
      this.deliver(admin, draft, false);
   }

   private void deliver(Player target, Draft draft, boolean withSound) {
      MessageFormatter f = this.plugin.formatter();
      switch (draft.display) {
         case CHAT:
            target.sendMessage(f.full(draft));
            break;
         case ACTIONBAR:
            target.sendActionBar(f.full(draft));
            break;
         case TITLE:
            Component subtitle = (Component)(draft.prefix ? f.subtitle() : Component.empty());
            Times times = Times.times(
               ticks(this.plugin.getConfig().getInt("title-fade-in", 10)),
               ticks(this.plugin.getConfig().getInt("title-stay", 80)),
               ticks(this.plugin.getConfig().getInt("title-fade-out", 20))
            );
            target.showTitle(Title.title(f.body(draft), subtitle, times));
      }

      if (withSound) {
         target.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Source.MASTER, 1.0F, 1.0F));
      }
   }

   private static Duration ticks(int ticks) {
      return Duration.ofMillis(ticks * 50L);
   }

   public record Result(int players, int worlds) {
   }
}
