package com.dorosz.dropzone.social;

import java.util.Locale;

public enum GiftCategory {
    WEAPONS,
    TOOLS,
    FOOD,
    FLOWERS,
    BOOKS,
    SHINY_RARE;

    public String labelKey() {
        return "dropzone.gift_category." + this.name().toLowerCase(Locale.ROOT);
    }
}
