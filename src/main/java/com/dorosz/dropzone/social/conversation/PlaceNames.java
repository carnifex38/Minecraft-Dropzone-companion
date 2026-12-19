package com.dorosz.dropzone.social.conversation;

import java.util.Locale;

public final class PlaceNames {
    private PlaceNames() {}

    public static String spoken(String translated, String translationKey, String idPath) {
        String name = translated == null || translated.isEmpty() || translated.equals(translationKey)
                ? idPath.replace('_', ' ').replace('/', ' ')
                : translated;
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
