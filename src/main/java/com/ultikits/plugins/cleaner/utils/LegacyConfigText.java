package com.ultikits.plugins.cleaner.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.Locale;
import java.util.regex.Pattern;

public final class LegacyConfigText {
    private static final Pattern UPPERCASE_CODE = Pattern.compile("&[A-FK-ORX]");

    private LegacyConfigText() {
    }

    public static Component text(String value) {
        String normalized = UPPERCASE_CODE.matcher(value).replaceAll(match -> match.group().toLowerCase(Locale.ROOT));
        return LegacyComponentSerializer.legacyAmpersand().deserialize(normalized);
    }
}
