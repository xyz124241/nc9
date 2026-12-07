package de.neptun.crates;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** Text helper: MiniMessage plus the old &amp; color codes. Every text in the config can use both. */
public final class Txt {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private Txt() {
    }

    private static String legacyTag(char code) {
        return switch (code) {
            case '0' -> "<black>";
            case '1' -> "<dark_blue>";
            case '2' -> "<dark_green>";
            case '3' -> "<dark_aqua>";
            case '4' -> "<dark_red>";
            case '5' -> "<dark_purple>";
            case '6' -> "<gold>";
            case '7' -> "<gray>";
            case '8' -> "<dark_gray>";
            case '9' -> "<blue>";
            case 'a' -> "<green>";
            case 'b' -> "<aqua>";
            case 'c' -> "<red>";
            case 'd' -> "<light_purple>";
            case 'e' -> "<yellow>";
            case 'f' -> "<white>";
            case 'k' -> "<obfuscated>";
            case 'l' -> "<bold>";
            case 'm' -> "<strikethrough>";
            case 'n' -> "<underlined>";
            case 'o' -> "<italic>";
            case 'r' -> "<reset>";
            default -> null;
        };
    }

    /** Turns &amp;a, &amp;l, &amp;#RRGGBB ... into MiniMessage tags. */
    public static String toMini(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(s.length() + 16);
        int n = s.length();
        for (int i = 0; i < n; i++) {
            char ch = s.charAt(i);
            if (ch == '&' && i + 1 < n) {
                char next = Character.toLowerCase(s.charAt(i + 1));
                if (next == '#' && i + 7 < n && s.substring(i + 2, i + 8).matches("[0-9a-fA-F]{6}")) {
                    out.append("<#").append(s, i + 2, i + 8).append('>');
                    i += 7;
                    continue;
                }
                String tag = legacyTag(next);
                if (tag != null) {
                    out.append(tag);
                    i++;
                    continue;
                }
            }
            out.append(ch);
        }
        return out.toString();
    }

    public static Component c(String s) {
        try {
            return MM.deserialize(toMini(s));
        } catch (RuntimeException ex) {
            // broken tag in a config text: show it as plain text instead of crashing the menu
            return Component.text(s == null ? "" : s);
        }
    }

    /** For item names and lore: not italic unless the text says so. */
    public static Component item(String s) {
        return c(s).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** Escapes tags in text that came from players or items, so they cannot inject formatting. */
    public static String esc(String s) {
        return s == null ? "" : MM.escapeTags(s);
    }

    public static String plain(Component c) {
        return c == null ? "" : PlainTextComponentSerializer.plainText().serialize(c);
    }

    public static String time(long seconds) {
        long s = Math.max(0, seconds);
        long h = s / 3600;
        long m = s % 3600 / 60;
        long r = s % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, r) : String.format("%02d:%02d", m, r);
    }
}
