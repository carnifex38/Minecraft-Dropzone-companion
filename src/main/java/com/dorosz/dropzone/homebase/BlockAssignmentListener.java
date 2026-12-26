package com.dorosz.dropzone.homebase;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.PendingAssignmentState.LookupResult;
import com.dorosz.dropzone.interaction.CompanionClick;
import com.dorosz.dropzone.interaction.InteractionStyles;
import com.dorosz.dropzone.homebase.PendingAssignmentState.LookupStatus;
import com.dorosz.dropzone.homebase.PendingAssignmentState.PendingAssignment;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class BlockAssignmentListener {
    private BlockAssignmentListener() {}

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)
                || !CompanionClick.picksTheHomeSpot(InteractionStyles.of(serverPlayer.getUUID()), serverPlayer.isShiftKeyDown())) {
            return;
        }
        LookupResult lookup = PendingAssignmentState.lookup(
                serverPlayer.getUUID(), serverPlayer.level().dimension(), serverPlayer.getServer().getTickCount()
        );
        if (lookup.status() == LookupStatus.EXPIRED) {
            serverPlayer.displayClientMessage(Component.translatable("dropzone.message.assignment_expired"), true);
            return;
        }
        if (lookup.status() == LookupStatus.DIMENSION_CHANGED) {
            serverPlayer.displayClientMessage(Component.translatable("dropzone.message.assignment_canceled", Component.translatable("dropzone.reason.dimension_changed")), true);
            return;
        }
        if (lookup.status() != LookupStatus.ACTIVE) {
            return;
        }
        PendingAssignment assignment = lookup.assignment().orElseThrow();

        Level level = event.getLevel();
        BlockPos pos = event.getPos();

        CompanionEntity companion = resolveCompanion(serverPlayer, assignment.companionId());
        if (companion == null) {
            PendingAssignmentState.cancel(serverPlayer.getUUID());
            serverPlayer.displayClientMessage(Component.translatable("dropzone.message.assignment_canceled", Component.translatable("dropzone.reason.companion_unavailable")), true);
            return;
        }
        if (!companion.isOwnedBy(serverPlayer)) {
            PendingAssignmentState.cancel(serverPlayer.getUUID());
            serverPlayer.displayClientMessage(Component.translatable("dropzone.message.assignment_canceled", Component.translatable("dropzone.reason.ownership_lost")), true);
            return;
        }

        BlockPos requestedPos = pos.relative(event.getHitVec().getDirection());
        Optional<HomePositioning.StandingSpot> standingSpot = HomePositioning.resolveSafeStandingSpot(level, companion, requestedPos);
        if (standingSpot.isEmpty()) {
            serverPlayer.displayClientMessage(Component.translatable("dropzone.message.no_safe_standing_space"), true);
            return;
        }
        companion.setHomePos(standingSpot.get().cell(), level.dimension());

        PendingAssignmentState.complete(serverPlayer.getUUID(), assignment);
        event.setCanceled(true);

        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    10, 0.3, 0.3, 0.3, 0.0
            );
        }
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
        serverPlayer.displayClientMessage(Component.translatable("dropzone.message.home_set"), false);
    }

    @SubscribeEvent
    static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        PendingAssignmentState.cancel(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer
                && PendingAssignmentState.cancel(serverPlayer.getUUID()).isPresent()) {
            serverPlayer.displayClientMessage(Component.translatable("dropzone.message.assignment_canceled", Component.translatable("dropzone.reason.dimension_changed")), true);
        }
    }

    @SubscribeEvent
    static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof CompanionEntity companion)
                || !(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        PendingAssignmentLifecycle.cancelForCompanion(
                serverLevel.getServer(),
                companion.getUUID(),
                Component.translatable("dropzone.message.assignment_canceled", Component.translatable("dropzone.reason.companion_left_level"))
        );
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        int tick = event.getServer().getTickCount();
        PendingAssignmentLifecycle.notifyPlayers(
                event.getServer(),
                PendingAssignmentState.cancelExpired(tick),
                Component.translatable("dropzone.message.assignment_expired")
        );
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        PendingAssignmentState.clear();
    }

    private static CompanionEntity resolveCompanion(ServerPlayer player, UUID companionId) {
        for (ServerLevel level : player.getServer().getAllLevels()) {
            if (level.getEntity(companionId) instanceof CompanionEntity companion) {
                return companion;
            }
        }
        return null;
    }
}
