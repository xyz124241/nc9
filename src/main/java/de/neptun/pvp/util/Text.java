/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.format.TextDecoration
 *  net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
 */
package de.neptun.pvp.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public final class Text {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private Text() {
    }

    public static String clean(String string) {
        return string.replaceAll("&[0-79a-eA-E]", "&f");
    }

    public static Component c(String string) {
        return LEGACY.deserialize(Text.clean(string));
    }

    public static Component item(String string) {
        return LEGACY.deserialize(Text.clean(string)).decoration(TextDecoration.ITALIC, false);
    }
}

