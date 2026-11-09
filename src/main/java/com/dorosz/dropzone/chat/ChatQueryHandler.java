package com.dorosz.dropzone.chat;

import java.util.Optional;
import java.util.stream.Collectors;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.profiling.AiProfiler;
import com.dorosz.dropzone.social.NotableBiome;
import com.dorosz.dropzone.social.NotableStructure;
import com.dorosz.dropzone.social.WorldQueryLocator;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class ChatQueryHandler {
    private static final int MAX_ORE_NAMES_LISTED = 3;

    private ChatQueryHandler() {
    }

    public static Optional<String> handle(CompanionEntity companion, ServerPlayer player, ChatQuery query, boolean wantsNearestLookup) {
        boolean canLocate = query.structure().isPresent() || query.biome().isPresent();
        if (wantsNearestLookup && canLocate) {
            return handleLocate(companion, player, query);
        }
        return handleRecall(companion, player, query);
    }

    private static Optional<String> handleLocate(CompanionEntity companion, ServerPlayer player, ChatQuery query) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        long gameTime = serverLevel.getGameTime();
        if (!WorldQueryCooldown.isReady(player.getUUID(), gameTime) || !companion.tryConsumeWorldQueryCooldown()) {
            return Optional.empty();
        }
        WorldQueryCooldown.tryConsume(player.getUUID(), gameTime);
        long started = AiProfiler.start();
        Optional<String> located = query.structure()
                .flatMap(structure -> WorldQueryLocator.locateStructure(serverLevel, companion.blockPosition(), structure))
                .or(() -> query.biome()
                        .flatMap(biome -> WorldQueryLocator.locateBiome(serverLevel, companion.blockPosition(), biome)));
        AiProfiler.record(AiProfiler.SCAN_PREFIX + "worldQueryLocate", started);
        if (located.isPresent()) {
            return companion.speakLine(player, DialogueCategory.CHAT_RESPONSE, "chat.query.locate_found", query.phrase() + " is about " + located.get());
        }
        return companion.speakLine(player, DialogueCategory.CHAT_RESPONSE, "chat.query.locate_not_found", query.phrase());
    }

    private static Optional<String> handleRecall(CompanionEntity companion, ServerPlayer player, ChatQuery query) {
        Optional<NotableStructure> structure = query.structure();
        if (structure.isPresent()) {
            String key = companion.hasFoundStructure(structure.get()) ? "chat.query.recall_found" : "chat.query.recall_not_found";
            return companion.speakLine(player, DialogueCategory.CHAT_RESPONSE, key, query.phrase());
        }
        Optional<NotableBiome> biome = query.biome();
        if (biome.isPresent()) {
            String key = companion.hasSeenBiome(biome.get()) ? "chat.query.recall_found" : "chat.query.recall_not_found";
            return companion.speakLine(player, DialogueCategory.CHAT_RESPONSE, key, query.phrase());
        }
        return handleOreRecall(companion, player, query);
    }

    private static Optional<String> handleOreRecall(CompanionEntity companion, ServerPlayer player, ChatQuery query) {
        var ores = companion.discoveredOres();
        if (ores.isEmpty()) {
            return companion.speakLine(player, DialogueCategory.CHAT_RESPONSE, "chat.query.recall_not_found", query.phrase());
        }
        String names = ores.stream()
                .map(id -> BuiltInRegistries.BLOCK.get(id).getName().getString())
                .distinct()
                .limit(MAX_ORE_NAMES_LISTED)
                .collect(Collectors.joining(", "));
        return companion.speakLine(player, DialogueCategory.CHAT_RESPONSE, "chat.query.recall_found", names);
    }
}
