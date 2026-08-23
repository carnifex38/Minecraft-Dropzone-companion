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

/**
 * Completes both "Set Home" and "Assign Base Chest" (see StartHomeAssignmentPayload/
 * StartChestAssignmentPayload/PendingAssignmentState) - originally two separate, near-identical
 * classes (ChestAssignmentListener was chest-only); generalized once Peter asked for "Set Home"
 * to work the exact same shift-right-click way, rather than duplicating the whole per-player-
 * pending-map + event-subscription shape a second time. Genuinely new territory for this mod
 * (confirmed during M1 planning via exhaustive grep: no PlayerInteractEvent subscriber, and no
 * NeoForge.EVENT_BUS usage at all, existed anywhere else in this codebase before this).
 *
 * No `bus =` specified here on purpose: confirmed via decompiled bytecode (javap -v on the real
 * EventBusSubscriber.class shipped with this project's own NeoForge version, since no sources
 * jar for it exists in the usual caches) that the `bus()` annotation element is itself
 * @Deprecated(forRemoval=true) as of 1.21.1 - NeoForge now infers the correct bus from the event
 * type itself (PlayerInteractEvent is not an IModBusEvent, so it's dispatched via
 * NeoForge.EVENT_BUS automatically), matching how this same annotation, with no `bus=` specified,
 * already correctly routes this mod's other MOD-bus @EventBusSubscriber classes today.
 *
 * Not Dist-restricted (matches DropzoneCommands' own reasoning) - this only ever acts on the
 * ServerPlayer branch (see below), which needs to exist on a dedicated server too, not just the
 * client's integrated server.
 */
@EventBusSubscriber(modid = Dropzone.MODID)
public final class BlockAssignmentListener {
    private BlockAssignmentListener() {}

    /** PlayerInteractEvent.RightClickBlock fires on BOTH sides (verified via decompiled source
     *  during M1 planning) - this only ever acts when the event's own player is a real
     *  ServerPlayer, the same "only handle the authoritative half" idiom
     *  Dropzone.registerPayloads() already uses for every network handler in this mod. */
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
            // The correct, not-hardcoded-to-vanilla-chest check (verified against decompiled
            // vanilla source during M1 planning): every real storage BlockEntity - chest,
            // barrel, shulker box, hopper, and any modded storage that follows the standard
            // modding convention of implementing/extending the same real Container-implementing
            // hierarchy - implements Container. Deliberately NOT the narrower WorldlyContainer
            // sub-interface, which only adds hopper-style side-aware automation and would
            // wrongly exclude a plain non-side-aware container.
            if (!(level.getBlockEntity(pos) instanceof Container)) {
                // Not a container - leave the pending assignment in place rather than cancelling
                // it (forgiving UX: a stray shift-right-click on the wrong block shouldn't force
                // the player to click "Assign Base Chest" again), and don't touch the event at
                // all so whatever normal interaction the block has still happens.
                return;
            }
        }
        // HOME accepts any block position at all - no validity check beyond "a block exists
        // here to click," which right-clicking it in the first place already guarantees.

        if (!(serverPlayer.level().getEntity(assignment.companionEntityId()) instanceof CompanionEntity companion)
                || !companion.isOwnedBy(serverPlayer)) {
            // The companion despawned/died, or ownership somehow no longer checks out, between
            // the assignment being started and this click landing - same ownership guard every
            // other companion-mutating code path in this mod already applies, just re-checked
            // here since real time passed in between.
            return;
        }

        String confirmationMessage;
        if (assignment.type() == AssignmentType.HOME) {
            // Real bug Peter reported: storing the CLICKED block's own position made the
            // companion teleport in standing INSIDE that block (its feet land at the clicked
            // block's own base, which is solid ground, not the open space above it) - the same
            // real vanilla idiom block-placement code uses fixes this: offset one block in the
            // direction of whichever face was actually clicked (event.getHitVec().getDirection()),
            // via the standard BlockPos.relative(Direction) step. Clicking the TOP of a floor
            // block (the overwhelmingly common case for "pick a spot to stand") correctly resolves
            // to the open air space directly above it; this also generalizes to a side/bottom
            // face if one of those is ever clicked instead. Deliberately NOT applied to CHEST
            // below - that one needs the container BLOCK's own position, not the space beside it,
            // to actually open/deposit into later.
            BlockPos standingPos = pos.relative(event.getHitVec().getDirection());
            companion.setHomePos(standingPos, level.dimension());
            confirmationMessage = "Home set successfully!";
        } else {
            companion.setHomeChestPos(pos);
            confirmationMessage = "Base chest assigned successfully!";
        }

        // Cancel so nothing else (a container's own inventory screen, etc.) ALSO triggers on the
        // same click - this click means "assign," not "open"/"use".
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
