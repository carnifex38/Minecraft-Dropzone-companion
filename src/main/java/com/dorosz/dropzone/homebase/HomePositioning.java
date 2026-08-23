package com.dorosz.dropzone.homebase;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shared "find a safe place to stand near a stored home position" logic - extracted from
 * CompanionDismissalGoal (M2) once CompanionDeathRecoveryListener (M3) needed the identical
 * behavior, the same "promote shared logic to its own class the moment a second real consumer
 * appears" precedent this project already followed for CompanionThreatSensor. Deliberately a
 * plain static utility rather than an instance-owned class like CompanionThreatSensor -
 * CompanionThreatSensor holds a companion field because its queries are relative to that specific
 * companion's own distances/radii; this method needs neither a companion reference nor any other
 * state, just a Level and a BlockPos.
 */
public final class HomePositioning {
    /** How far resolveSafeStandingPos() will search straight up from a stored position before
     *  giving up and using it as-is anyway. Real bug this originally fixed (M2): a companion kept
     *  teleporting in embedded in the ground - a HomePos saved before BlockAssignmentListener
     *  started storing the space ABOVE the clicked block (or a spot where terrain simply changed
     *  since) is still the old, solid position, and nothing re-validates it at the point it's
     *  actually used, potentially real time later. Bounded so a home buried under a truly
     *  enormous solid mass doesn't search forever. */
    private static final int MAX_UPWARD_SEARCH = 16;

    private HomePositioning() {}

    /** Walks straight up from pos, a block at a time, until it finds one that's actually open to
     *  stand in - the real vanilla "is this space actually open" check (BlockState's own
     *  collision shape, not just "is it literally air" - a carpet, torch, or flower still counts
     *  as open here), AND not a fluid (lava/water have no collision shape of their own, so the
     *  collision check alone would happily revive something straight into a lava pool - vanilla
     *  itself pairs these same two checks together elsewhere for its own "is this open air" test).
     *  Falls back to the original position unchanged if nothing open turns up within
     *  MAX_UPWARD_SEARCH - same "don't get stuck, do SOMETHING" spirit as every other fallback in
     *  this feature area. */
    public static BlockPos resolveSafeStandingPos(Level level, BlockPos pos) {
        BlockPos candidate = pos;
        for (int i = 0; i < MAX_UPWARD_SEARCH; i++) {
            BlockState state = level.getBlockState(candidate);
            if (state.getCollisionShape(level, candidate).isEmpty() && state.getFluidState().isEmpty()) {
                return candidate;
            }
            candidate = candidate.above();
        }
        return pos;
    }
}
