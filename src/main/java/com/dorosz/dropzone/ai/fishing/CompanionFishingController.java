package com.dorosz.dropzone.ai.fishing;

import java.util.List;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

public final class CompanionFishingController {
    private CompanionFishingController() {}

    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;
    private static final double SPEED_MODIFIER = 1.0D;
    private static final double CAST_RANGE = 5.0D;
    private static final double CAST_RANGE_SQR = CAST_RANGE * CAST_RANGE;
    private static final double STAND_ARRIVAL_DISTANCE_SQR = 4.0D;
    private static final int SHORE_SEARCH_RADIUS = 4;
    private static final int APPROACH_TIMEOUT_TICKS = 100;
    private static final int SITE_SEARCH_RADIUS = 12;
    public static final int CATCHES_BEFORE_DROP_OFF = 10;

    private record FishingTarget(BlockPos spot, BlockPos standPos) {}

    public static boolean isActive(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return false;
        }
        CompanionFishingState state = companion.getFishingState();
        if (state.isWithdrawing() || state.isDroppingOff()) {
            return true;
        }
        if (!hasRodAvailable(companion)) {
            return false;
        }
        BlockPos spot = state.targetSpot();
        BlockPos standPos = state.standPos();
        if (spot != null && standPos != null) {
            if (isStillValidTarget(level, spot, standPos)) {
                return true;
            }
            state.clearTargetSpot();
        }
        Optional<FishingTarget> found = findFishingSpotTarget(companion, level);
        if (found.isPresent()) {
            state.setTarget(found.get().spot(), found.get().standPos());
            return true;
        }
        return state.isWithdrawing();
    }

    public static void onGainControl(CompanionEntity companion) {
    }

    public static void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return;
        }
        CompanionFishingState state = companion.getFishingState();
        if (state.isWithdrawing()) {
            int ticks = state.incrementWithdrawTicks();
            boolean tripOver = RodSupplyController.tick(companion, ticks, state.chestVisit());
            if (tripOver) {
                state.setWithdrawing(false);
                state.setLastWithdrawAttemptTick(level.getGameTime());
                companion.markWorkCheckpoint();
            }
            return;
        }

        if (state.isDroppingOff()) {
            int ticks = state.incrementDropOffTicks();
            if (CompanionBreakController.tickDepositTrip(companion, ticks, state.chestVisit())) {
                state.endDropOff(level.getGameTime());
                companion.markWorkCheckpoint();
            }
            return;
        }
        if (shouldDropOffCatch(companion, state, level)) {
            CompanionAnglerRig.stop(companion);
            state.beginDropOff();
            Dropzone.LOGGER.info(
                    "[dropzone-fishing] {} holds {} catches, taking them to the site chest before fishing on",
                    companion.getUUID(), state.caughtSinceDropOff()
            );
            return;
        }

        BlockPos spot = state.targetSpot();
        BlockPos standPos = state.standPos();
        if (spot == null || standPos == null) {
            return;
        }
        if (!isStillValidTarget(level, spot, standPos)) {
            state.clearTargetSpot();
            return;
        }

        if (!CompanionAnglerRig.isRodEquipped(companion)) {
            tryBeginWithdraw(companion, state, level);
            return;
        }

        double spotDistanceSqr = companion.getEyePosition().distanceToSqr(Vec3.atCenterOf(spot));
        double standDistanceSqr = companion.position().distanceToSqr(Vec3.atCenterOf(standPos));
        if (spotDistanceSqr > CAST_RANGE_SQR || standDistanceSqr > STAND_ARRIVAL_DISTANCE_SQR) {
            int ticks = state.incrementApproachTicks();
            if (ChestTripController.readyToRepath(companion, ticks)) {
                companion.getNavigation().moveTo(companion.getNavigation().createPath(standPos, 0), SPEED_MODIFIER);
            }
            companion.getLookControl().setLookAt(Vec3.atCenterOf(spot));
            if (ticks >= APPROACH_TIMEOUT_TICKS) {
                state.clearTargetSpot();
                companion.markWorkCheckpoint();
            }
            return;
        }

        companion.getLookControl().setLookAt(Vec3.atCenterOf(spot));
        CompanionAnglerRig.CastState castState = CompanionAnglerRig.tick(companion, spot, drops -> deliverCatch(companion, drops));
        if (castState == CompanionAnglerRig.CastState.CAUGHT) {
            companion.markWorkCheckpoint();
        } else if (castState == CompanionAnglerRig.CastState.NO_ROD) {
            CompanionAnglerRig.stop(companion);
            tryBeginWithdraw(companion, state, level);
        }
    }

    public static int catchStillHeld(CompanionEntity companion) {
        int itemsInCargo = 0;
        for (ItemStack stack : AssignedStorage.depositableCargo(companion, held -> CompanionBreakController.isReservedCargo(companion, held))) {
            itemsInCargo += stack.getCount();
        }
        return companion.getFishingState().catchStillHeld(itemsInCargo);
    }

    private static boolean shouldDropOffCatch(CompanionEntity companion, CompanionFishingState state, ServerLevel level) {
        if (state.caughtSinceDropOff() < CATCHES_BEFORE_DROP_OFF || ChestTripController.isOnCooldown(level, state.lastDropOffAttemptTick())) {
            return false;
        }
        if (catchStillHeld(companion) < CATCHES_BEFORE_DROP_OFF) {
            return false;
        }
        if (!CompanionBreakController.hasDepositWork(companion)) {
            state.markDropOffAttempt(level.getGameTime());
            return false;
        }
        return true;
    }

    private static boolean hasRodAvailable(CompanionEntity companion) {
        if (companion.hasToolType(FishingRodItem.class)) {
            return true;
        }
        return companion.level() instanceof ServerLevel level
                && StorageNetwork.findSourceWithItem(companion, level, Items.FISHING_ROD).isPresent();
    }

    private static void tryBeginWithdraw(CompanionEntity companion, CompanionFishingState state, ServerLevel level) {
        if (ChestTripController.isOnCooldown(level, state.lastWithdrawAttemptTick())) {
            return;
        }
        state.setLastWithdrawAttemptTick(level.getGameTime());
        if (!StorageNetwork.beginWithdrawRoute(companion, level, state.chestVisit(), Items.FISHING_ROD)) {
            if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS == 0) {
                Dropzone.LOGGER.info(
                        "[dropzone-fishing] {} still has no fishing rod anywhere; waiting for one to appear in storage", companion.getUUID()
                );
            }
            return;
        }
        Dropzone.LOGGER.info("[dropzone-fishing] {} has no fishing rod, fetching one from storage", companion.getUUID());
        state.setWithdrawing(true);
    }

    public static void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionFishingState state = companion.getFishingState();
        ChestTripController.abandon(companion, state.chestVisit());
        CompanionAnglerRig.stop(companion);
        state.clearTargetSpot();
        if (reason != ControlLossReason.INTERRUPTED) {
            state.cancelDropOff();
        }
        if (reason == ControlLossReason.YIELDED) {
            WorkSiteMarkerBlockEntity site = resolveActiveFishingSite(companion, companion.level());
            if (site != null) {
                site.release(companion);
            }
            state.clearActiveSite();
            state.setWithdrawing(false);
        }
    }

    public static void debugReset(CompanionEntity companion) {
        CompanionFishingState state = companion.getFishingState();
        ChestTripController.abandon(companion, state.chestVisit());
        CompanionAnglerRig.stop(companion);
        state.reset();
    }

    private static void deliverCatch(CompanionEntity companion, List<ItemStack> drops) {
        for (ItemStack drop : drops) {
            int offered = drop.getCount();
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, drop);
            companion.getFishingState().noteCatch(offered - remainder.getCount());
            if (!remainder.isEmpty()) {
                Block.popResource(companion.level(), companion.blockPosition(), remainder);
            }
        }
    }

    private static Optional<FishingTarget> findFishingSpotTarget(CompanionEntity companion, ServerLevel level) {
        CompanionFishingState state = companion.getFishingState();
        WorkSiteMarkerBlockEntity site = resolveActiveFishingSite(companion, level);

        if (site == null) {
            Optional<WorkSiteMarkerBlockEntity> found = WorkSiteFinder.findClaimableSite(
                    companion, level, WorkJob.FISHING, null, companion.getWorkRadius()
            );
            if (found.isEmpty()) {
                return Optional.empty();
            }
            WorkSiteMarkerBlockEntity candidate = found.get();
            Optional<FishingTarget> target = resolveTarget(level, candidate.getBlockPos());
            if (target.isEmpty()) {
                logFishingIdle(companion, level, "[dropzone-fishing] {} found site at {} but no qualifying water nearby yet", candidate.getBlockPos());
                return Optional.empty();
            }
            if (!candidate.tryClaim(companion)) {
                return Optional.empty();
            }
            state.setActiveSite(candidate.getBlockPos());
            Dropzone.LOGGER.info(
                    "[dropzone-fishing] {} claimed site at {}, fishing spot at {}, standing at {}",
                    companion.getUUID(), candidate.getBlockPos(), target.get().spot(), target.get().standPos()
            );
            return target;
        }

        site.renewClaim(companion);
        Optional<FishingTarget> target = resolveTarget(level, site.getBlockPos());
        if (target.isEmpty()) {
            logFishingIdle(
                    companion, level, "[dropzone-fishing] {} site at {} has no qualifying water right now, releasing until something changes",
                    site.getBlockPos()
            );
            site.release(companion);
            state.clearActiveSite();
            return Optional.empty();
        }
        return target;
    }

    private static Optional<FishingTarget> resolveTarget(ServerLevel level, BlockPos siteOrigin) {
        BlockPos spot = FishingSpotFinder.findSpot(level, siteOrigin, SITE_SEARCH_RADIUS);
        if (spot == null) {
            return Optional.empty();
        }
        BlockPos standPos = FishingSpotFinder.findShorePosition(level, spot, SHORE_SEARCH_RADIUS);
        if (standPos == null) {
            return Optional.empty();
        }
        return Optional.of(new FishingTarget(spot, standPos));
    }

    private static void logFishingIdle(CompanionEntity companion, ServerLevel level, String message, BlockPos sitePos) {
        if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS != 0) {
            return;
        }
        Dropzone.LOGGER.info(message, companion.getUUID(), sitePos);
    }

    @Nullable
    private static WorkSiteMarkerBlockEntity resolveActiveFishingSite(CompanionEntity companion, Level level) {
        CompanionFishingState state = companion.getFishingState();
        BlockPos sitePos = state.activeSitePos();
        if (sitePos == null) {
            return null;
        }
        if (!level.isAreaLoaded(sitePos, 0) || !(level.getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site)) {
            state.clearActiveSite();
            return null;
        }
        if (site.category() != WorkJob.FISHING) {
            site.release(companion);
            state.clearActiveSite();
            return null;
        }
        if (!site.isClaimedBy(companion)) {
            state.clearActiveSite();
            return null;
        }
        return site;
    }

    private static boolean isStillValidTarget(Level level, BlockPos spot, BlockPos standPos) {
        return level.isLoaded(spot) && FishingSpotFinder.isValidSpotCenter(level, spot)
                && level.isLoaded(standPos) && FishingSpotFinder.isShorePosition(level, standPos);
    }
}
