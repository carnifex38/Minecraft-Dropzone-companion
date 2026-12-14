package com.dorosz.dropzone.client.gui;

import java.util.Locale;

import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.network.CompanionListPayload;

import net.minecraft.network.chat.Component;

final class CompanionListText {
    private CompanionListText() {}

    private static final int IDLE_COLOR = 0xFFAAAAAA;

    static Component modeLabel(CompanionMode mode) {
        return Component.translatable("dropzone.screen.companion_list.mode." + mode.name().toLowerCase(Locale.ROOT));
    }

    static int modeColor(CompanionMode mode) {
        return mode == CompanionMode.FOLLOW ? GuiTheme.ACCENT_COLOR() : IDLE_COLOR;
    }

    static Component dimensionLabel(String dimensionId) {
        return switch (dimensionId) {
            case "minecraft:overworld" -> Component.translatable("dropzone.dimension.overworld");
            case "minecraft:the_nether" -> Component.translatable("dropzone.dimension.nether");
            case "minecraft:the_end" -> Component.translatable("dropzone.dimension.end");
            default -> Component.literal(dimensionId);
        };
    }

    static Component location(CompanionListPayload.Entry entry) {
        return Component.translatable("dropzone.screen.companion_list.card_location", dimensionLabel(entry.dimensionId()),
                entry.position().getX(), entry.position().getY(), entry.position().getZ());
    }

    static String health(CompanionListPayload.Entry entry) {
        return (int) Math.ceil(entry.health()) + "/" + Math.round(entry.maxHealth());
    }

    static long followingCount(java.util.List<CompanionListPayload.Entry> entries) {
        return entries.stream().filter(entry -> entry.mode() == CompanionMode.FOLLOW).count();
    }
}
