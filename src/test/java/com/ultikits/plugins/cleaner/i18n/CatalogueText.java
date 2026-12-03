package com.ultikits.plugins.cleaner.i18n;

import com.ultikits.plugins.cleaner.i18n.UltiCleanerLanguageCatalogueTest.Catalogue;

import java.util.Map;

/** Reads shipped catalogue entries for source and generated-comment assertions. */
public final class CatalogueText {

    private CatalogueText() {
    }

    /** The catalogue for {@code code} ({@code "en"} or {@code "zh"}) as a key-to-text map. */
    public static Map<String, String> entries(String code) {
        try {
            for (Catalogue c : UltiCleanerLanguageCatalogueTest.loadModuleCatalogues()) {
                if (c.code.equals(code)) {
                    return c.entries;
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("cannot read the module's catalogues", e);
        }
        throw new IllegalArgumentException("no catalogue for language " + code);
    }

    /** The text {@code key} has in {@code code}'s catalogue; fails loudly when the key is missing. */
    public static String text(String code, String key) {
        String text = entries(code).get(key);
        if (text == null) {
            throw new AssertionError("messages/" + code + " has no key " + key);
        }
        return text;
    }
}
