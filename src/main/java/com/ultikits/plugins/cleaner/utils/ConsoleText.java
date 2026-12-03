package com.ultikits.plugins.cleaner.utils;

import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class ConsoleText {
    private ConsoleText() {
    }

    public static String render(Messages messages, String key, Arg... args) {
        return render(messages, Text.of(messages.key(key), args));
    }

    public static String render(Messages messages, Text text) {
        return PlainTextComponentSerializer.plainText().serialize(messages.render(text, Audience.empty()));
    }
}
