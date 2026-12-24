package com.dorosz.dropzone.homebase;

import com.dorosz.dropzone.config.DropzoneServerConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class CompanionCrossDimensionRecallListener {
    private CompanionCrossDimensionRecallListener() {}

    @SubscribeEvent
    static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof CompanionEntity companion) {
            CompanionRegistry.refresh(companion);
        }
    }

    @SubscribeEvent
    static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof CompanionEntity companion
                && companion.getRemovalReason() != null && companion.getRemovalReason().shouldDestroy()
                && event.getLevel() instanceof ServerLevel serverLevel) {
            CompanionRegistry.forget(serverLevel.getServer(), companion.getUUID());
        }
    }

    @SubscribeEvent
    static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null || !DropzoneServerConfig.followsAcrossDimensions()) {
            return;
        }
        ResourceKey<Level> currentDimension = event.getTo();
        List<UUID> candidates = autoRecallCandidates(server, player.getUUID(), currentDimension);
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone-recall] {} changed dimension to {}; {} Follow-mode companion(s) registered elsewhere",
                    player.getGameProfile().getName(), currentDimension.location(), candidates.size());
        }
        for (UUID companionId : candidates) {
            PendingCompanionCommandQueue.enqueue(server, companionId, player.getUUID(), PendingCompanionCommandQueue.Action.AUTO_RECALL);
        }
    }

    public static List<UUID> autoRecallCandidates(MinecraftServer server, UUID ownerId, ResourceKey<Level> destination) {
        List<UUID> candidates = new ArrayList<>();
        for (Map.Entry<UUID, CompanionRegistry.Entry> entry : CompanionRegistry.ownedBy(server, ownerId).entrySet()) {
            CompanionRegistry.Entry location = entry.getValue();
            if (location.mode() == CompanionMode.FOLLOW && !location.dimension().equals(destination)) {
                candidates.add(entry.getKey());
            }
        }
        return candidates;
    }
}
