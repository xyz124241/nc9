package de.neptun.messages;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.format.TextDecoration.State;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public final class MessageFormatter {
   public static final MiniMessage MM = MiniMessage.miniMessage();
   private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder().character('&').hexColors().build();
   private static final String DEFAULT_PREFIX = "<gradient:#00c6ff:#0072ff><bold>Neptune SMP</bold></gradient> <dark_gray>\u00bb</dark_gray> ";
   private static final String DEFAULT_SUBTITLE = "<gradient:#00c6ff:#0072ff>Neptune SMP</gradient>";
   private final NeptunMessages plugin;

   public MessageFormatter(NeptunMessages plugin) {
      this.plugin = plugin;
   }

   public Component body(Draft d) {
      Component parsed = (Component)(d.legacy ? LEGACY.deserialize(d.text) : MM.deserialize(d.text));
      Component base = Component.empty().color(d.color);
      base = base.decoration(TextDecoration.BOLD, state(d.bold));
      base = base.decoration(TextDecoration.ITALIC, state(d.italic));
      base = base.decoration(TextDecoration.UNDERLINED, state(d.underlined));
      base = base.decoration(TextDecoration.STRIKETHROUGH, state(d.strikethrough));
      base = base.decoration(TextDecoration.OBFUSCATED, state(d.obfuscated));
      return base.append(parsed);
   }

   public Component prefix() {
      return MM.deserialize(
         this.plugin.getConfig().getString("prefix", "<gradient:#00c6ff:#0072ff><bold>Neptune SMP</bold></gradient> <dark_gray>\u00bb</dark_gray> ")
      );
   }

   public Component subtitle() {
      return MM.deserialize(this.plugin.getConfig().getString("title-subtitle", "<gradient:#00c6ff:#0072ff>Neptune SMP</gradient>"));
   }

   public Component full(Draft d) {
      Component body = this.body(d);
      return !d.prefix ? body : ((TextComponent)Component.empty().append(this.prefix())).append(body);
   }

   private static State state(boolean on) {
      return on ? State.TRUE : State.NOT_SET;
   }
}
