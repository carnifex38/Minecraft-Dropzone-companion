package com.dorosz.dropzone.client.gui;

import java.util.Locale;

final class BehaviorHints {
    static final String HOME_NEEDS_A_HOME_KEY = "dropzone.hint.mode.home_unset";

    static final String MODE = "mode";
    static final String STANCE = "stance";
    static final String LOW_HEALTH = "low_health";
    static final String PROFILE = "profile";
    static final String DODGE = "dodge";
    static final String GUARD = "guard";
    static final String PASSIVE = "passive";

    enum Setting {
        WANDER_RADIUS,
        TETHER_DISTANCE,
        FOOD_AT_HAND,
        USE_LANTERN,
        ALLIES_AND_ENEMIES,
        CHAT_SETTINGS,
        RELEASE;

        String key() {
            return "dropzone.hint.setting." + this.name().toLowerCase(Locale.ROOT);
        }
    }

    private BehaviorHints() {}

    static String optionKey(String group, Enum<?> value) {
        return "dropzone.hint." + group + "." + value.name().toLowerCase(Locale.ROOT);
    }

    static String nameKey(String group, Enum<?> value) {
        return "dropzone." + group + "." + value.name().toLowerCase(Locale.ROOT);
    }

    static String nounKey(Enum<?> mode) {
        return "dropzone.screen.behavior.noun." + mode.name().toLowerCase(Locale.ROOT);
    }

    static String overviewModeKey(Enum<?> mode) {
        return "dropzone.screen.behavior.overview.mode." + mode.name().toLowerCase(Locale.ROOT);
    }

    static String overviewStanceKey(Enum<?> stance) {
        return "dropzone.screen.behavior.overview.stance." + stance.name().toLowerCase(Locale.ROOT);
    }

    static String overviewLowHealthKey(Enum<?> response) {
        return "dropzone.screen.behavior.overview.low_health." + response.name().toLowerCase(Locale.ROOT);
    }
}
