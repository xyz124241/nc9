package de.neptun.chatitem;

import de.neptun.core.Module;
import de.neptun.core.NeptunCore;
import de.neptun.social.NeptunSocial;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

public final class NeptunChatItem extends Module implements Listener {
   private Pattern pattern;

   public NeptunChatItem(NeptunCore host) {
      super(host, "chatitem");
   }

   @Override
   public void onEnable() {
      this.saveDefaultConfig();
      this.compile();
      this.getServer().getPluginManager().registerEvents(this, this.host());
      this.getLogger().info("[chatitem] aktiv. Platzhalter: " + this.getConfig().getStringList("tokens"));
   }

   @Override
   public void onReload() {
      this.reloadConfig();
      this.compile();
   }

   private void compile() {
      List<String> tokens = this.getConfig().getStringList("tokens");
      if (tokens.isEmpty()) {
         tokens = List.of("[i]", "[item]");
      }

      List<String> quoted = new ArrayList<>();

      for (String t : tokens) {
         if (!t.isBlank()) {
            quoted.add(Pattern.quote(t));
         }
      }

      this.pattern = Pattern.compile(String.join("|", quoted), 2);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onChat(AsyncChatEvent event) {
      Player player = event.getPlayer();
      if (player.hasPermission("neptun.chatitem")) {
         if (!(this.host().module("social") instanceof NeptunSocial ns && !ns.itemDisplay(player.getUniqueId()))) {
            String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
            if (this.pattern.matcher(plain).find()) {
               ItemStack hand = player.getInventory().getItemInMainHand();
               Component replacement;
               if (hand != null && !hand.getType().isAir()) {
                  replacement = this.itemComponent(hand);
               } else {
                  replacement = MiniMessage.miniMessage().deserialize(this.getConfig().getString("empty-hand-text", "<gray>[Leere Hand]"));
               }

               event.message(
                  event.message()
                     .replaceText((TextReplacementConfig)TextReplacementConfig.builder().match(this.pattern).once().replacement(replacement).build())
               );
            }
         }
      }
   }

   private Component itemComponent(ItemStack hand) {
      Component result = ChatItemFmt.base(hand);
      if (this.getConfig().getBoolean("show-amount", true) && hand.getAmount() > 1) {
         result = result.append(Component.text(" x" + hand.getAmount(), NamedTextColor.GRAY).hoverEvent(hand));
      }

      if (this.getConfig().getBoolean("inline-enchants", false)) {
         Component ench = this.enchantList(hand);
         if (ench != null) {
            result = result.append(Component.text(" ")).append(ench.hoverEvent(hand));
         }
      }

      return result;
   }

   private Component enchantList(ItemStack hand) {
      Map<Enchantment, Integer> all = new LinkedHashMap<>(hand.getEnchantments());
      if (hand.getItemMeta() instanceof EnchantmentStorageMeta storage) {
         all.putAll(storage.getStoredEnchants());
      }

      if (all.isEmpty()) {
         return null;
      } else {
         Component out = Component.text("(", NamedTextColor.DARK_GRAY);
         boolean first = true;

         for (Entry<Enchantment, Integer> e : all.entrySet()) {
            if (!first) {
               out = out.append(Component.text(", ", NamedTextColor.DARK_GRAY));
            }

            first = false;
            String key = e.getKey().getKey().getNamespace() + "." + e.getKey().getKey().getKey();
            Component name = Component.translatable("enchantment." + key, NamedTextColor.AQUA);
            if (e.getKey().getMaxLevel() != 1 || e.getValue() != 1) {
               name = name.append(Component.text(" ")).append(Component.translatable("enchantment.level." + e.getValue(), NamedTextColor.AQUA));
            }

            out = out.append(name);
         }

         return out.append(Component.text(")", NamedTextColor.DARK_GRAY));
      }
   }
}
