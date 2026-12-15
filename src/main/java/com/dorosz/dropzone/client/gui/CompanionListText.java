package com.dorosz.dropzone.client.gui;

import java.util.Locale;

import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.network.CompanionListPayload;

import net.minecraft.network.chat.Component;

final class CompanionListText {
    private CompanionListText() {}

    static Component modeLabel(CompanionMode mode) {
        return Component.translatable("dropzone.screen.companion_list.mode." + mode.name().toLowerCase(Locale.ROOT));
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
