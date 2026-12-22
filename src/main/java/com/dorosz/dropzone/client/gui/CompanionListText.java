package com.dorosz.dropzone.client.gui;

import java.util.Locale;

import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.DefeatRecovery;
import com.dorosz.dropzone.network.CompanionListPayload;

import net.minecraft.network.chat.Component;

final class CompanionListText {
    private CompanionListText() {}

    static Component modeLabel(CompanionMode mode) {
        return Component.translatable("dropzone.screen.companion_list.mode." + mode.name().toLowerCase(Locale.ROOT));
    }

    static Component modeLabel(CompanionListPayload.Entry entry) {
        return entry.awayRecovering() ? Component.translatable("dropzone.screen.companion_list.mode.away") : modeLabel(entry.mode());
    }

    static Component whereabouts(CompanionListPayload.Entry entry, long gameTime) {
        long ticksLeft = entry.ticksUntilSummon(gameTime);
        if (ticksLeft > 0L) {
            return Component.translatable("dropzone.screen.companion_list.recovering", DefeatRecovery.clock(ticksLeft));
        }
        return entry.awayRecovering() ? Component.translatable("dropzone.screen.companion_list.ready_to_summon") : location(entry);
    }

    static Component summonLabel(CompanionListPayload.Entry entry, long gameTime) {
        long ticksLeft = entry.ticksUntilSummon(gameTime);
        return ticksLeft > 0L
                ? Component.translatable("dropzone.screen.companion_list.summon_in", DefeatRecovery.clock(ticksLeft))
                : Component.translatable("dropzone.screen.companion_list.summon");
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
