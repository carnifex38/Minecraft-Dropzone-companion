package com.dorosz.dropzone.client.healthbar;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class HealthBarConfig {
    private HealthBarConfig() {}

    public static final ModConfigSpec.EnumValue<HealthBarDisplay> DISPLAY;
    public static final ModConfigSpec.BooleanValue EPIC_FIGHT_TARGET_OUTLINE_ON_OWN_COMPANIONS;

    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("healthBars");
        DISPLAY = builder
                .comment("When the health bar, and a spellcaster's mana strip, shows above a companion. OFF never shows it. WHEN_FIGHTING shows it from the moment the companion has a target until a few seconds after the fight, after any hit it takes, and for as long as it is at or below half health. ALWAYS shows it whenever the companion is in view.")
                .defineEnum("display", HealthBarDisplay.WHEN_FIGHTING);
        builder.pop();

        builder.push("epicFight");
        EPIC_FIGHT_TARGET_OUTLINE_ON_OWN_COMPANIONS = builder
                .comment("Only with the Epic Fight mod. Epic Fight outlines the creature under your crosshair while you hold a weapon, and puts a marker over your target. OFF keeps both off your own companions. ON shows them on your own companions as on any other creature. Other players' companions always get them.")
                .define("targetOutlineOnOwnCompanions", false);
        builder.pop();

        SPEC = builder.build();
    }
}
