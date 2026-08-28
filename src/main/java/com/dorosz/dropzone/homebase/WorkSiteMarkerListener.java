package com.dorosz.dropzone.homebase;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.attachment.WorkSiteMarkers;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.PendingAssignmentState.AssignmentType;
import com.dorosz.dropzone.homebase.PendingAssignmentState.LookupResult;
import com.dorosz.dropzone.homebase.PendingAssignmentState.LookupStatus;
import com.dorosz.dropzone.homebase.PendingAssignmentState.PendingAssignment;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class WorkSiteMarkerListener {
    private WorkSiteMarkerListener() {}

    @SubscribeEvent
    static void onEntityPlace(BlockEvent.EntityPlaceEvent event) {
        Entity placer = event.getEntity();
        if (!(placer instanceof ServerPlayer serverPlayer) || !(event.getPlacedBlock().getBlock() instanceof SignBlock)) {
            return;
        }
        LookupResult lookup = PendingAssignmentState.lookup(
                serverPlayer.getUUID(), serverPlayer.level().dimension(), serverPlayer.getServer().getTickCount()
        );
        if (lookup.status() != LookupStatus.ACTIVE) {
            return;
        }
        PendingAssignment assignment = lookup.assignment().orElseThrow();
        WorkJob job = assignment.job();
        if (assignment.type() != AssignmentType.WORK_MARKER_CREATE || job == null) {
            return;
        }

        CompanionEntity companion = BlockAssignmentListener.resolveCompanion(serverPlayer, assignment.companionId());
        if (companion == null || !companion.isOwnedBy(serverPlayer)) {
            PendingAssignmentState.cancel(serverPlayer.getUUID());
            return;
        }

        BlockPos pos = event.getPos();
        if (!(serverPlayer.level() instanceof ServerLevel level) || !(level.getBlockEntity(pos) instanceof SignBlockEntity sign)) {
            return;
        }

        WorkSiteMarkers.assign(level, sign, pos, job, companion);
        PendingAssignmentState.complete(serverPlayer.getUUID(), assignment);
        serverPlayer.displayClientMessage(Component.literal("Work site marker placed"), true);
    }
}
