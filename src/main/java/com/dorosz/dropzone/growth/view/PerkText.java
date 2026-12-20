package com.dorosz.dropzone.growth.view;

public final class PerkText {
    private static final String NAMESPACE_SEPARATOR = ":";
    private static final String KEY_INFIX = ".growth.perk.";
    private static final String VOW_BARK_PREFIX = "event.growth_vow_";

    private PerkText() {}

    public static String nameKey(String perkId) {
        return key(perkId, "name");
    }

    public static String descriptionKey(String perkId) {
        return key(perkId, "description");
    }

    public static String suitsKey(String perkId) {
        return key(perkId, "suits");
    }

    public static String vowBarkKey(String perkId) {
        int separator = perkId.indexOf(NAMESPACE_SEPARATOR);
        String path = separator < 0 ? perkId : perkId.substring(separator + 1);
        return VOW_BARK_PREFIX + path.replace('/', '_');
    }

    private static String key(String perkId, String part) {
        int separator = perkId.indexOf(NAMESPACE_SEPARATOR);
        String namespace = separator < 0 ? "minecraft" : perkId.substring(0, separator);
        String path = separator < 0 ? perkId : perkId.substring(separator + 1);
        return namespace + KEY_INFIX + path.replace('/', '.') + "." + part;
    }
}
