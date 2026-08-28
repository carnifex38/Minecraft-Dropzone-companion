package com.dorosz.dropzone.homebase;

import java.util.Optional;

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

@EventBusSubscriber(modid = Dropzone.MODID)
public final class BlockAssignmentListener {
    private BlockAssignmentListener() {}

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer) || !serverPlayer.isShiftKeyDown()) {
            return;
        }
        Optional<PendingAssignment> pendingAssignment = PendingAssignmentState.consume(serverPlayer.getUUID());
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

        if (!(serverPlayer.level().getEntity(assignment.companionEntityId()) instanceof CompanionEntity companion)
                || !companion.isOwnedBy(serverPlayer)) {

            return;
        }

        String confirmationMessage;
        if (assignment.type() == AssignmentType.HOME) {

            BlockPos standingPos = pos.relative(event.getHitVec().getDirection());
            companion.setHomePos(standingPos, level.dimension());
            confirmationMessage = "Home set successfully!";
        } else {
            companion.setHomeChestPos(pos);
            confirmationMessage = "Base chest assigned successfully!";
        }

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
}
