package com.dorosz.dropzone.homebase;

import java.util.Map;
import java.util.UUID;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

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
        if (server == null) {
            return;
        }
        ResourceKey<Level> currentDimension = event.getTo();
        Map<UUID, CompanionRegistry.Entry> owned = CompanionRegistry.ownedBy(server, player.getUUID());
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone-recall] {} changed dimension to {}; {} registered companion(s) found for this owner",
                    player.getGameProfile().getName(), currentDimension.location(), owned.size());
        }
        for (Map.Entry<UUID, CompanionRegistry.Entry> entry : owned.entrySet()) {
            CompanionRegistry.Entry location = entry.getValue();
            if (location.dimension().equals(currentDimension)) {
                continue;
            }
            PendingCompanionCommandQueue.enqueue(server, entry.getKey(), player.getUUID(), PendingCompanionCommandQueue.Action.AUTO_RECALL);
        }
    }
}
