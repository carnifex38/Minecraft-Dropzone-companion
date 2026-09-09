package com.dorosz.dropzone.social;

import java.util.Locale;

public enum GiftCategory {
    FOOD,
    ROTTEN_FOOD,
    CURRENCY;

    public String labelKey() {
        return "dropzone.gift_category." + this.name().toLowerCase(Locale.ROOT);
    }
}
