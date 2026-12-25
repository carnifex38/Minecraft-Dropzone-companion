package com.dorosz.dropzone.client.healthbar;

import com.dorosz.dropzone.client.overlay.OverShaderPacks;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class HealthBarConfig {
    private HealthBarConfig() {}

    public static final ModConfigSpec.EnumValue<HealthBarDisplay> DISPLAY;
    public static final ModConfigSpec.BooleanValue EPIC_FIGHT_TARGET_OUTLINE_ON_OWN_COMPANIONS;
    public static final ModConfigSpec.BooleanValue EPIC_FIGHT_STAMINA_STRIP;
    public static final ModConfigSpec.EnumValue<OverShaderPacks> OVER_SHADER_PACKS;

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
        OVER_SHADER_PACKS = builder
                .comment("Some shader packs turn name tags, speech bubbles and health bars dark or black in front of blocks. Drawing them after the shader pack has finished the picture stops the pack changing their colours; they then show in front of everything, your own hand included, and fade when a block is in the way. This covers every name tag in the game, players included. AUTOMATIC does this only while an Iris shader pack is in use. ALWAYS does it all the time. NEVER draws them inside the world as the game normally does.")
                .defineEnum("overShaderPacks", OverShaderPacks.AUTOMATIC);
        builder.pop();

        SPEC = builder.build();
    }
}
