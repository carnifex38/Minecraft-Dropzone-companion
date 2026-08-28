package com.dorosz.dropzone.homebase;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.homebase.PendingAssignmentState.AssignmentType;
import com.dorosz.dropzone.homebase.PendingAssignmentState.PendingAssignment;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class BlockAssignmentListener {
    private BlockAssignmentListener() {}

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer) || !serverPlayer.isShiftKeyDown()) {
            return;
        }
        Optional<PendingAssignment> pendingAssignment = PendingAssignmentState.get(
                serverPlayer.getUUID(), serverPlayer.serverLevel().getGameTime()
        );
        if (pendingAssignment.isEmpty()) {
            return;
        }
        PendingAssignment assignment = pendingAssignment.get();

        Level level = event.getLevel();
        BlockPos pos = event.getPos();

        if (assignment.type() == AssignmentType.CHEST) {

            if (!(level.getBlockEntity(pos) instanceof Container)) {

                return;
            }
        }

        CompanionEntity companion = resolveCompanion(serverPlayer, assignment.companionId());
        if (companion == null || !companion.isOwnedBy(serverPlayer)) {
            PendingAssignmentState.cancel(serverPlayer.getUUID());
            return;
        }

        String confirmationMessage;
        if (assignment.type() == AssignmentType.HOME) {

            BlockPos requestedPos = pos.relative(event.getHitVec().getDirection());
            Optional<BlockPos> standingPos = HomePositioning.resolveSafeStandingPos(level, companion, requestedPos);
            if (standingPos.isEmpty()) {
                serverPlayer.displayClientMessage(Component.literal("That area has no safe standing space. Choose another block."), true);
                return;
            }
            companion.setHomePos(standingPos.get(), level.dimension());
            confirmationMessage = "Home set successfully!";
        } else {
            companion.setHomeChestPos(pos);
            confirmationMessage = "Base chest assigned successfully!";
        }

        PendingAssignmentState.complete(serverPlayer.getUUID(), assignment);
        event.setCanceled(true);

        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    10, 0.3, 0.3, 0.3, 0.0
            );
        }
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
        serverPlayer.displayClientMessage(Component.literal(confirmationMessage), false);
    }

    @SubscribeEvent
    static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        PendingAssignmentState.cancel(event.getEntity().getUUID());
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
