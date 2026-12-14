package com.dorosz.dropzone.client.healthbar;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class HealthBarConfig {
    private HealthBarConfig() {}

    public static final ModConfigSpec.EnumValue<HealthBarDisplay> DISPLAY;

    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("healthBars");
        DISPLAY = builder
                .comment("When the health bar, and a spellcaster's mana strip, shows above a companion. OFF never shows it. WHEN_FIGHTING shows it from the moment the companion has a target until a few seconds after the fight, after any hit it takes, and for as long as it is at or below half health. ALWAYS shows it whenever the companion is in view.")
                .defineEnum("display", HealthBarDisplay.WHEN_FIGHTING);
        builder.pop();

        SPEC = builder.build();
    }
}
