package com.dorosz.dropzone.ai.farming;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.CargoSupplyController;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.worksite.FieldGeometry;
import com.dorosz.dropzone.worksite.FieldWater;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class CompanionFarmingController {
    private CompanionFarmingController() {}

    public static final int IDLE_RECHECK_TICKS = 1200;
    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;
    private static final double SPEED_MODIFIER = 1.0D;
    private static final double WORK_RANGE = 5.0D;
    private static final double WORK_RANGE_SQR = WORK_RANGE * WORK_RANGE;
    private static final int APPROACH_TIMEOUT_TICKS = 100;

    private static final Map<Block, BlockState> TILLABLE = Map.of(
            Blocks.GRASS_BLOCK, Blocks.FARMLAND.defaultBlockState(),
            Blocks.DIRT, Blocks.FARMLAND.defaultBlockState(),
            Blocks.DIRT_PATH, Blocks.FARMLAND.defaultBlockState()
    );

    private record TargetAndAction(BlockPos pos, CompanionFarmingState.Action action) {}

    private sealed interface FieldTargetResult {
        record Found(BlockPos pos, CompanionFarmingState.Action action) implements FieldTargetResult {}

        record WaitingOnSupply() implements FieldTargetResult {}

        record Idle() implements FieldTargetResult {}
    }

    public static boolean isActive(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (!serverLevel.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        CompanionFarmingState state = companion.getFarmingState();
        if (state.isWithdrawing()) {
            return true;
        }
        BlockPos target = state.targetPos();
        if (target != null) {
            if (isStillValidTarget(companion, serverLevel, target, state.action())) {
                return true;
            }
            state.clearTarget();
        }
        Optional<TargetAndAction> found = findFieldTarget(companion, serverLevel);
        if (found.isPresent()) {
            state.setTarget(found.get().pos(), found.get().action());
            return true;
        }
        return state.isWithdrawing();
    }

    public static void onGainControl(CompanionEntity companion) {
    }

    public static void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        CompanionFarmingState state = companion.getFarmingState();
        if (state.isWithdrawing()) {
            int ticks = state.incrementWithdrawTicks();
            Item neededItem = resolveNeededSeedItem(companion, serverLevel);
            boolean tripOver;
            if (neededItem == null) {
                ChestTripController.abandon(companion, state.chestVisit());
                tripOver = true;
            } else {
                tripOver = CargoSupplyController.tick(companion, ticks, neededItem, state.chestVisit());
            }
            if (tripOver) {
                state.setWithdrawing(false);
                state.setLastWithdrawAttemptTick(serverLevel.getGameTime());
                companion.markWorkCheckpoint();
            }
            return;
        }
        BlockPos target = state.targetPos();
        CompanionFarmingState.Action action = state.action();
        if (target == null || action == null) {
            return;
        }
        if (!isStillValidTarget(companion, serverLevel, target, action)) {
            state.failedTargets().recordFailure(target);
            state.clearTarget();
            return;
        }

        double distanceSqr = companion.getEyePosition().distanceToSqr(Vec3.atCenterOf(target));
        if (distanceSqr > WORK_RANGE_SQR) {
            int ticks = state.incrementApproachTicks();
            if (ChestTripController.readyToRepath(companion, ticks)) {
                companion.getNavigation().moveTo(companion.getNavigation().createPath(target, 1), SPEED_MODIFIER);
            }
            companion.getLookControl().setLookAt(Vec3.atCenterOf(target));
            if (ticks >= APPROACH_TIMEOUT_TICKS) {
                state.failedTargets().recordFailure(target);
                state.clearTarget();
                companion.markWorkCheckpoint();
            }
            return;
        }

        boolean succeeded = switch (action) {
            case HARVEST -> tryHarvest(companion, serverLevel, target);
            case PLANT -> tryPlant(companion, serverLevel, target);
            case TILL -> tryTill(companion, serverLevel, target);
        };
        state.clearTarget();
        companion.markWorkCheckpoint();
        if (!succeeded) {
            state.failedTargets().recordFailure(target);
        }
    }

    public static void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionFarmingState state = companion.getFarmingState();
        ChestTripController.abandon(companion, state.chestVisit());
        state.clearTarget();
        if (reason == ControlLossReason.YIELDED) {
            WorkSiteMarkerBlockEntity site = resolveActiveFieldSite(companion, companion.level());
            if (site != null) {
                site.release(companion);
            }
            state.clearActiveSite();
            state.setWithdrawing(false);
        }
    }

    public static void debugReset(CompanionEntity companion) {
        CompanionFarmingState state = companion.getFarmingState();
        ChestTripController.abandon(companion, state.chestVisit());
        state.reset();
    }

    public static boolean isReplantableSeed(CompanionEntity companion, ItemStack stack) {
        WorkSiteMarkerBlockEntity site = resolveActiveFieldSite(companion, companion.level());
        if (site == null) {
            return false;
        }
        Item seedItem = resolveSeedItem(companion.level(), site);
        return seedItem != null && stack.is(seedItem);
    }

    @Nullable
    private static Item resolveNeededSeedItem(CompanionEntity companion, ServerLevel level) {
        WorkSiteMarkerBlockEntity site = resolveActiveFieldSite(companion, level);
        return site == null ? null : resolveSeedItem(level, site);
    }

    @Nullable
    private static Item resolveSeedItem(Level level, WorkSiteMarkerBlockEntity site) {
        Block cropBlock = site.cropBlock();
        if (!(cropBlock instanceof CropBlock crop)) {
            return null;
        }
        return crop.getCloneItemStack(level, site.getBlockPos(), cropBlock.defaultBlockState()).getItem();
    }

    private static Optional<TargetAndAction> findFieldTarget(CompanionEntity companion, ServerLevel level) {
        CompanionFarmingState state = companion.getFarmingState();
        WorkSiteMarkerBlockEntity site = resolveActiveFieldSite(companion, level);

        if (site == null) {
            Optional<WorkSiteMarkerBlockEntity> found = WorkSiteFinder.findClaimableSite(
                    companion, level, WorkJob.FARMING, null, companion.getWorkRadius()
            );
            if (found.isEmpty()) {
                return Optional.empty();
            }
            WorkSiteMarkerBlockEntity candidate = found.get();
            FieldTargetResult result = findFieldWorkTarget(companion, level, candidate);
            if (result instanceof FieldTargetResult.Idle) {
                logFieldIdle(companion, level, "[dropzone-field] {} found site at {} but nothing to do in its footprint yet", candidate.getBlockPos());
                return Optional.empty();
            }
            if (!candidate.tryClaim(companion)) {
                state.setWithdrawing(false);
                return Optional.empty();
            }
            state.setActiveSite(candidate.getBlockPos());
            FieldWater.ensureBeneathMarker(level, candidate.getBlockPos());
            Dropzone.LOGGER.info(
                    "[dropzone-field] {} claimed site at {} (width={}, length={}, crop={})",
                    companion.getUUID(), candidate.getBlockPos(), candidate.fieldWidth(), candidate.fieldLength(), candidate.cropBlockId()
            );
            return asTarget(result);
        }

        site.renewClaim(companion);
        FieldTargetResult result = findFieldWorkTarget(companion, level, site);
        if (result instanceof FieldTargetResult.Idle) {
            logFieldIdle(companion, level, "[dropzone-field] {} site at {} has nothing to do right now, releasing until something changes", site.getBlockPos());
            site.release(companion);
            state.clearActiveSite();
            return Optional.empty();
        }
        return asTarget(result);
    }

    private static Optional<TargetAndAction> asTarget(FieldTargetResult result) {
        return result instanceof FieldTargetResult.Found(BlockPos pos, CompanionFarmingState.Action action)
                ? Optional.of(new TargetAndAction(pos, action))
                : Optional.empty();
    }

    private static void logFieldIdle(CompanionEntity companion, ServerLevel level, String message, BlockPos sitePos) {
        if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS != 0) {
            return;
        }
        Dropzone.LOGGER.info(message, companion.getUUID(), sitePos);
    }

    @Nullable
    private static WorkSiteMarkerBlockEntity resolveActiveFieldSite(CompanionEntity companion, Level level) {
        CompanionFarmingState state = companion.getFarmingState();
        BlockPos sitePos = state.activeSitePos();
        if (sitePos == null) {
            return null;
        }
        if (!level.isAreaLoaded(sitePos, 0) || !(level.getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site)) {
            state.clearActiveSite();
            return null;
        }
        if (site.category() != WorkJob.FARMING) {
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

    private static FieldTargetResult findFieldWorkTarget(CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site) {
        CompanionFarmingState state = companion.getFarmingState();
        Block cropBlock = site.cropBlock();
        if (cropBlock == null) {
            return new FieldTargetResult.Idle();
        }
        BlockPos companionPos = companion.blockPosition();

        BlockPos bestHarvest = null;
        double bestHarvestDistSqr = Double.MAX_VALUE;
        BlockPos bestPlant = null;
        double bestPlantDistSqr = Double.MAX_VALUE;
        BlockPos bestTill = null;
        double bestTillDistSqr = Double.MAX_VALUE;

        for (BlockPos ground : FieldGeometry.footprintColumns(site)) {
            if (!level.isAreaLoaded(ground, 0)) {
                continue;
            }
            BlockPos above = ground.above();
            BlockState groundState = level.getBlockState(ground);

            if (groundState.is(Blocks.FARMLAND)) {
                BlockState aboveState = level.getBlockState(above);
                if (aboveState.getBlock() == cropBlock && cropBlock instanceof CropBlock crop && crop.isMaxAge(aboveState)) {
                    if (!state.failedTargets().isRecentlyFailed(above)) {
                        double distSqr = above.distSqr(companionPos);
                        if (bestHarvest == null || distSqr < bestHarvestDistSqr) {
                            bestHarvest = above.immutable();
                            bestHarvestDistSqr = distSqr;
                        }
                    }
                } else if (isClearOrReplaceable(aboveState) && !state.failedTargets().isRecentlyFailed(above)) {
                    double distSqr = above.distSqr(companionPos);
                    if (bestPlant == null || distSqr < bestPlantDistSqr) {
                        bestPlant = above.immutable();
                        bestPlantDistSqr = distSqr;
                    }
                }
            } else if (isTillable(groundState) && isClearOrReplaceable(level.getBlockState(above)) && !state.failedTargets().isRecentlyFailed(ground)) {
                double distSqr = ground.distSqr(companionPos);
                if (bestTill == null || distSqr < bestTillDistSqr) {
                    bestTill = ground.immutable();
                    bestTillDistSqr = distSqr;
                }
            }
        }

        if (bestTill != null && companion.trySwapToToolType(HoeItem.class)) {
            return acceptIfReachable(companion, state, bestTill, CompanionFarmingState.Action.TILL);
        }
        if (bestHarvest != null) {
            return acceptIfReachable(companion, state, bestHarvest, CompanionFarmingState.Action.HARVEST);
        }
        if (bestPlant != null) {
            Item seedItem = resolveSeedItem(level, site);
            if (seedItem != null && !carriesSeed(companion, seedItem)) {
                if (!ChestTripController.isOnCooldown(level, state.lastWithdrawAttemptTick())) {
                    if (StorageNetwork.beginWithdrawRoute(companion, level, state.chestVisit(), seedItem, site)) {
                        Dropzone.LOGGER.info(
                                "[dropzone-field] {} has no {} in cargo for site {}, fetching some from storage", companion.getUUID(), seedItem, site.getBlockPos()
                        );
                        state.setWithdrawing(true);
                    } else {
                        state.setLastWithdrawAttemptTick(level.getGameTime());
                    }
                }
                return new FieldTargetResult.WaitingOnSupply();
            }
            return acceptIfReachable(companion, state, bestPlant, CompanionFarmingState.Action.PLANT);
        }
        return new FieldTargetResult.Idle();
    }

    private static boolean isClearOrReplaceable(BlockState state) {
        return state.isAir() || state.is(BlockTags.REPLACEABLE);
    }

    private static FieldTargetResult acceptIfReachable(
            CompanionEntity companion, CompanionFarmingState state, BlockPos pos, CompanionFarmingState.Action action
    ) {
        if (isReachable(companion, pos)) {
            return new FieldTargetResult.Found(pos, action);
        }
        state.failedTargets().recordFailure(pos);
        return new FieldTargetResult.Idle();
    }

    private static boolean isReachable(CompanionEntity companion, BlockPos pos) {
        if (companion.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= WORK_RANGE_SQR) {
            return true;
        }
        return companion.isWorkTargetReachable(pos, WORK_RANGE_SQR);
    }

    private static boolean isStillValidTarget(CompanionEntity companion, ServerLevel level, BlockPos pos, @Nullable CompanionFarmingState.Action action) {
        if (action == null || !level.isAreaLoaded(pos, 0)) {
            return false;
        }
        WorkSiteMarkerBlockEntity site = resolveActiveFieldSite(companion, level);
        if (site == null) {
            return false;
        }
        Block cropBlock = site.cropBlock();
        if (cropBlock == null) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return switch (action) {
            case HARVEST -> state.getBlock() == cropBlock && cropBlock instanceof CropBlock crop && crop.isMaxAge(state);
            case PLANT -> isClearOrReplaceable(state) && level.getBlockState(pos.below()).is(Blocks.FARMLAND);
            case TILL -> isTillable(state) && isClearOrReplaceable(level.getBlockState(pos.above()));
        };
    }

    private static boolean isTillable(BlockState state) {
        return TILLABLE.containsKey(state.getBlock());
    }

    private static boolean tryHarvest(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        WorkSiteMarkerBlockEntity site = resolveActiveFieldSite(companion, level);
        if (site == null) {
            return false;
        }
        Block cropBlock = site.cropBlock();
        BlockState state = level.getBlockState(pos);
        if (cropBlock == null || state.getBlock() != cropBlock || !(cropBlock instanceof CropBlock crop) || !crop.isMaxAge(state)) {
            return false;
        }

        ItemStack seedTemplate = crop.getCloneItemStack(level, pos, state);
        ItemStack tool = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        List<ItemStack> drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), companion, tool);
        if (!level.destroyBlock(pos, false, companion, 512)) {
            return false;
        }

        tryReplant(companion, level, pos, cropBlock, drops, seedTemplate);

        for (ItemStack drop : drops) {
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, drop);
            if (!remainder.isEmpty()) {
                Block.popResource(level, pos, remainder);
            }
        }
        return true;
    }

    private static void tryReplant(
            CompanionEntity companion, ServerLevel level, BlockPos pos, Block cropBlock, List<ItemStack> harvestDrops, ItemStack seedTemplate
    ) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return;
        }
        if (!level.isAreaLoaded(pos, 0) || !level.getBlockState(pos).isAir()) {
            Dropzone.LOGGER.info("[dropzone-field] {} skip replant at {}: not clear air", companion.getUUID(), pos);
            return;
        }
        BlockState cropState = cropBlock.defaultBlockState();
        if (!cropState.canSurvive(level, pos)) {
            Dropzone.LOGGER.info("[dropzone-field] {} skip replant at {}: cannot survive there (ground={})", companion.getUUID(), pos, level.getBlockState(pos.below()));
            return;
        }
        ItemStack seed = takeReplantSeed(companion, harvestDrops, seedTemplate);
        if (seed.isEmpty()) {
            Dropzone.LOGGER.info("[dropzone-field] {} skip replant at {}: no {} in the harvest, cargo or hotbar", companion.getUUID(), pos, seedTemplate.getItem());
            return;
        }
        level.setBlockAndUpdate(pos, cropState);
        Dropzone.LOGGER.info("[dropzone-field] {} replanted {} at {}", companion.getUUID(), cropBlock, pos);
    }

    private static ItemStack takeReplantSeed(CompanionEntity companion, List<ItemStack> harvestDrops, ItemStack seedTemplate) {
        Item seedItem = seedTemplate.getItem();
        for (ItemStack drop : harvestDrops) {
            if (!drop.isEmpty() && drop.is(seedItem)) {
                drop.shrink(1);
                return seedTemplate.copyWithCount(1);
            }
        }
        return takeCarriedSeed(companion, seedItem);
    }

    private static boolean carriesSeed(CompanionEntity companion, Item seedItem) {
        return AssignedStorage.hasInCargo(companion, seedItem) || AssignedStorage.hasInHotbar(companion, seedItem);
    }

    private static ItemStack takeCarriedSeed(CompanionEntity companion, Item seedItem) {
        ItemStack fromCargo = AssignedStorage.extractFromCargo(companion, seedItem, 1);
        return fromCargo.isEmpty() ? AssignedStorage.extractFromHotbar(companion, seedItem, 1) : fromCargo;
    }

    private static boolean tryPlant(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        WorkSiteMarkerBlockEntity site = resolveActiveFieldSite(companion, level);
        if (site == null) {
            return false;
        }
        Block cropBlock = site.cropBlock();
        BlockState aboveState = level.getBlockState(pos);
        if (cropBlock == null || !isClearOrReplaceable(aboveState) || !level.getBlockState(pos.below()).is(Blocks.FARMLAND)) {
            return false;
        }
        BlockState cropState = cropBlock.defaultBlockState();
        if (!cropState.canSurvive(level, pos)) {
            return false;
        }
        Item seedItem = resolveSeedItem(level, site);
        ItemStack seed = seedItem == null ? ItemStack.EMPTY : takeCarriedSeed(companion, seedItem);
        if (seed.isEmpty()) {
            return false;
        }
        if (!aboveState.isAir()) {
            clearObstruction(companion, level, pos);
        }
        level.setBlockAndUpdate(pos, cropState);
        return true;
    }

    private static boolean tryTill(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        BlockState tilled = TILLABLE.get(level.getBlockState(pos).getBlock());
        BlockState aboveState = level.getBlockState(pos.above());
        if (tilled == null || !isClearOrReplaceable(aboveState) || !companion.trySwapToToolType(HoeItem.class)) {
            return false;
        }
        ItemStack tool = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!aboveState.isAir()) {
            clearObstruction(companion, level, pos.above());
        }
        level.setBlockAndUpdate(pos, tilled);
        if (tool.isDamageableItem()) {
            tool.hurtAndBreak(1, companion, EquipmentSlot.MAINHAND);
        }
        tryPlant(companion, level, pos.above());
        return true;
    }

    private static void clearObstruction(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        List<ItemStack> drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), companion, ItemStack.EMPTY);
        if (!level.destroyBlock(pos, false, companion, 512)) {
            return;
        }
        for (ItemStack drop : drops) {
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, drop);
            if (!remainder.isEmpty()) {
                Block.popResource(level, pos, remainder);
            }
        }
    }
}
