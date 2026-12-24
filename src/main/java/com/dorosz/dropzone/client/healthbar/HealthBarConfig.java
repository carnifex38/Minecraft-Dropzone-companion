package com.dorosz.dropzone.client.healthbar;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class HealthBarConfig {
    private HealthBarConfig() {}

    public static final ModConfigSpec.EnumValue<HealthBarDisplay> DISPLAY;
    public static final ModConfigSpec.BooleanValue EPIC_FIGHT_TARGET_OUTLINE_ON_OWN_COMPANIONS;
    public static final ModConfigSpec.BooleanValue EPIC_FIGHT_STAMINA_STRIP;
    public static final ModConfigSpec.BooleanValue DRAW_OVER_SHADERS;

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
        EPIC_FIGHT_STAMINA_STRIP = builder
                .comment("Only with the Epic Fight mod. ON shows a thin strip under a companion's health bar while its stamina, which pays for dodging and guarding, is below full: yellow when nearly full, red when nearly spent. A full pool shows nothing. OFF never shows it. The strip appears only when the health bar itself does.")
                .define("staminaStrip", true);
        builder.pop();

        builder.push("shaders");
        DRAW_OVER_SHADERS = builder
                .comment("For shader packs that turn a companion's name, speech bubble and health bar dark or black in front of blocks. ON draws the three after the shader pack has finished the picture, so the pack cannot change their colours. They then show in front of everything, your own hand included, and fade when a block is in the way. OFF draws them inside the world as the game normally does.")
                .define("drawOverShaders", false);
        builder.pop();

        SPEC = builder.build();
    }
}
