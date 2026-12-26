package com.dorosz.dropzone.interaction;

import java.util.Locale;

public enum InteractionStyle {
    RIGHT_CLICK_OPENS,
    SNEAK_RIGHT_CLICK_OPENS;

    public InteractionStyle next() {
        InteractionStyle[] all = values();
        return all[(this.ordinal() + 1) % all.length];
    }

    public String translationKey() {
        return "dropzone.interaction_style." + this.name().toLowerCase(Locale.ROOT);
    }
}
