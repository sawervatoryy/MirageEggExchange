package org.github.sawervatoryy.mirageEggExchange.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.Locale;

/** Цвета «&f», «&#00ACFF», подстановки и формат чисел. */
public final class Text {
    private static final LegacyComponentSerializer SERIALIZER =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    private Text() {
    }

    /** @param replacements пары «%ключ%», значение */
    public static String apply(String raw, Object... replacements) {
        String result = raw;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            result = result.replace(String.valueOf(replacements[i]), String.valueOf(replacements[i + 1]));
        }
        return result;
    }

    public static Component color(String raw, Object... replacements) {
        return SERIALIZER.deserialize(apply(raw, replacements))
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static String legacy(Component component) {
        return SERIALIZER.serialize(component);
    }

    /** Очки хранятся в сотых долях, чтобы множители не теряли точность. */
    public static String points(long centi) {
        return centi % 100 == 0 ? Long.toString(centi / 100) : String.format(Locale.US, "%.2f", centi / 100.0);
    }
}
