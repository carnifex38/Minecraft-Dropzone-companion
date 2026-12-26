package com.dorosz.dropzone.ai.farming;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.CargoSupplyController;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.worksite.FieldCropKind;
import com.dorosz.dropzone.worksite.FieldGeometry;
import com.dorosz.dropzone.worksite.FieldWater;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

public final class CompanionFarmingController {
    private CompanionFarmingController() {}

    public static final int IDLE_RECHECK_TICKS = 100;
    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;
    private static final double SPEED_MODIFIER = 1.0D;
    private static final double WORK_RANGE = 5.0D;
    private static final double WORK_RANGE_SQR = WORK_RANGE * WORK_RANGE;
    private static final int APPROACH_TIMEOUT_TICKS = 100;
    public static final int TILL_TICKS = 16;
    public static final int PLANT_TICKS = 10;
    public static final int HARVEST_TICKS = 10;
    private static final int TICKS_BETWEEN_ARM_SWINGS = 8;
    private static final int SQUARES_TRIED_PER_SEARCH = 4;

    private static final Map<Block, BlockState> TILLABLE = Map.of(
            Blocks.GRASS_BLOCK, Blocks.FARMLAND.defaultBlockState(),
            Blocks.DIRT, Blocks.FARMLAND.defaultBlockState(),
            Blocks.DIRT_PATH, Blocks.FARMLAND.defaultBlockState()
    );

    private record TargetAndAction(BlockPos pos, CompanionFarmingState.Action action) {}

    private record PlantCandidate(BlockPos pos, double distSqr) {}

    private sealed interface FieldTargetResult {
        record Found(BlockPos pos, CompanionFarmingState.Action action) implements FieldTargetResult {}

        record WaitingOnSupply() implements FieldTargetResult {}

        record Idle() implements FieldTargetResult {}

        record OutOfReach() implements FieldTargetResult {}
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
            WorkSiteMarkerBlockEntity withdrawSite = resolveActiveFieldSite(companion, serverLevel);
            Map<Item, Integer> needs = state.withdrawNeeds();
            if (withdrawSite != null) {
                needs.keySet().retainAll(withdrawSite.plannedSeedItems(serverLevel));
            }
            boolean tripOver;
            if (withdrawSite == null || needs.isEmpty() && !state.chestVisit().isOpen()) {
                ChestTripController.abandon(companion, state.chestVisit());
                tripOver = true;
            } else {
                tripOver = CargoSupplyController.tick(companion, ticks, needs, state.chestVisit());
            }
            if (tripOver) {
                boolean broughtNothing = state.withdrewNothing();
                Dropzone.LOGGER.info("[dropzone-field] {} is back from storage after {} ticks, still short of {}", companion.getUUID(), ticks, needs);
                state.endWithdrawing();
                state.setLastWithdrawAttemptTick(broughtNothing ? serverLevel.getGameTime() : Long.MIN_VALUE);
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

        int handsOnTicks = state.incrementHandsOnTicks();
        if (handsOnTicks < ticksToFinish(action)) {
            companion.getNavigation().stop();
            companion.getLookControl().setLookAt(Vec3.atCenterOf(target));
            if (handsOnTicks % TICKS_BETWEEN_ARM_SWINGS == 1) {
                companion.swing(InteractionHand.MAIN_HAND);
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

    public static void tickThroughTheSquareInHand(CompanionEntity companion) {
        tick(companion);
        while (companion.getFarmingState().isWorkingTheSquare()) {
            tick(companion);
        }
    }

    public static int ticksToFinish(CompanionFarmingState.Action action) {
        return switch (action) {
            case HARVEST -> HARVEST_TICKS;
            case PLANT -> PLANT_TICKS;
            case TILL -> TILL_TICKS;
        };
    }

    public static void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionFarmingState state = companion.getFarmingState();
        ChestTripController.abandon(companion, state.chestVisit());
        state.clearTarget();
        WorkSiteMarkerBlockEntity site = resolveActiveFieldSite(companion, companion.level());
        if (site != null) {
            Dropzone.LOGGER.info("[dropzone-field] {} left site {} ({}), the field is free for another farmer", companion.getUUID(), site.getBlockPos(), reason);
            site.release(companion);
        }
        state.clearActiveSite();
        state.endWithdrawing();
    }

    public static void debugReset(CompanionEntity companion) {
        CompanionFarmingState state = companion.getFarmingState();
        ChestTripController.abandon(companion, state.chestVisit());
        state.reset();
    }

    public static boolean isReplantableSeed(CompanionEntity companion, ItemStack stack) {
        WorkSiteMarkerBlockEntity site = resolveActiveFieldSite(companion, companion.level());
        if (site != null) {
            return site.plannedSeedItems(companion.level()).contains(stack.getItem());
        }
        return seedsTheLastFieldStillWaitsFor(companion).contains(stack.getItem());
    }

    private static Set<Item> seedsTheLastFieldStillWaitsFor(CompanionEntity companion) {
        CompanionFarmingState state = companion.getFarmingState();
        BlockPos sitePos = state.lastSitePos();
        if (sitePos == null || !(companion.level() instanceof ServerLevel level)) {
            return Set.of();
        }
        return state.seedsStillWaited(level.getGameTime(), () -> seedsOfBareSquares(companion, level, sitePos));
    }

    private static Set<Item> seedsOfBareSquares(CompanionEntity companion, ServerLevel level, BlockPos sitePos) {
        if (!level.isAreaLoaded(sitePos, 0) || !(level.getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site)
                || site.category() != WorkJob.FARMING || site.isClaimed() && !site.isClaimedBy(companion)) {
            return Set.of();
        }
        Set<Item> seeds = new HashSet<>();
        for (FieldGeometry.FieldCell cell : FieldGeometry.cells(site)) {
            BlockPos ground = cell.ground();
            Block planned = site.cropBlockAt(cell.side(), cell.forward());
            FieldCropKind kind = planned == null ? null : FieldCropKind.of(planned);
            if (kind == null || !level.isAreaLoaded(ground, 0) || !isClearOrReplaceable(level.getBlockState(ground.above()))) {
                continue;
            }
            BlockState groundState = level.getBlockState(ground);
            if (kind.acceptsGround(groundState) || kind.needsTilledGround() && isTillable(groundState)) {
                seeds.add(FieldCropKind.seedItem(planned, level));
            }
        }
        return seeds;
    }

    private static Optional<TargetAndAction> findFieldTarget(CompanionEntity companion, ServerLevel level) {
        CompanionFarmingState state = companion.getFarmingState();
        WorkSiteMarkerBlockEntity site = resolveActiveFieldSite(companion, level);

        if (site == null) {
            List<WorkSiteMarkerBlockEntity> fieldsLongestLeftFirst = new ArrayList<>(
                    WorkSiteFinder.claimableSites(companion, level, WorkJob.FARMING, null, companion.getWorkRadius())
            );
            fieldsLongestLeftFirst.sort(Comparator.comparingLong(field -> state.lastTickFieldWasTaken(field.getBlockPos())));
            for (WorkSiteMarkerBlockEntity candidate : fieldsLongestLeftFirst) {
                FieldTargetResult result = findFieldWorkTarget(companion, level, candidate);
                if (result instanceof FieldTargetResult.Idle) {
                    logFieldIdle(companion, level, "[dropzone-field] {} found site at {} but nothing to do in its footprint yet", candidate.getBlockPos());
                    continue;
                }
                if (!(result instanceof FieldTargetResult.Found) && !state.isWithdrawing()) {
                    continue;
                }
                if (!candidate.tryClaim(companion)) {
                    state.endWithdrawing();
                    continue;
                }
                state.setActiveSite(candidate.getBlockPos());
                state.markFieldTaken(candidate.getBlockPos(), level.getGameTime());
                FieldWater.ensureBeneathMarker(level, candidate.getBlockPos());
                Dropzone.LOGGER.info(
                        "[dropzone-field] {} claimed site at {} (width={}, length={}, crop={})",
                        companion.getUUID(), candidate.getBlockPos(), candidate.fieldWidth(), candidate.fieldLength(), candidate.cropBlockId()
                );
                return asTarget(result);
            }
            return Optional.empty();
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
        FieldTargetResult result = searchField(companion, level, site);
        for (int tried = 1; tried < SQUARES_TRIED_PER_SEARCH && result instanceof FieldTargetResult.OutOfReach; tried++) {
            result = searchField(companion, level, site);
        }
        return result;
    }

    private static FieldTargetResult searchField(CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site) {
        CompanionFarmingState state = companion.getFarmingState();
        BlockPos companionPos = companion.blockPosition();

        BlockPos bestHarvest = null;
        double bestHarvestDistSqr = Double.MAX_VALUE;
        PlantCandidate bestPlantWithSeedInHand = null;
        Map<Item, Integer> squaresMissingSeed = new LinkedHashMap<>();
        Map<Item, Boolean> carriedBySeed = new HashMap<>();
        BlockPos bestTill = null;
        double bestTillDistSqr = Double.MAX_VALUE;

        for (FieldGeometry.FieldCell cell : FieldGeometry.cells(site)) {
            BlockPos ground = cell.ground();
            Block planned = site.cropBlockAt(cell.side(), cell.forward());
            if (planned == null || !level.isAreaLoaded(ground, 0)) {
                continue;
            }
            FieldCropKind plannedKind = FieldCropKind.of(planned);
            if (plannedKind == null) {
                continue;
            }
            BlockPos above = ground.above();
            BlockState aboveState = level.getBlockState(above);

            BlockPos harvestPos = harvestTargetFor(level, site, planned, above, aboveState);
            if (harvestPos != null) {
                if (!state.failedTargets().isRecentlyFailed(harvestPos)) {
                    double distSqr = harvestPos.distSqr(companionPos);
                    if (bestHarvest == null || distSqr < bestHarvestDistSqr) {
                        bestHarvest = harvestPos.immutable();
                        bestHarvestDistSqr = distSqr;
                    }
                }
                continue;
            }

            BlockState groundState = level.getBlockState(ground);
            if (plannedKind.acceptsGround(groundState)) {
                if (isClearOrReplaceable(aboveState) && !state.failedTargets().isRecentlyFailed(above)) {
                    Item seed = FieldCropKind.seedItem(planned, level);
                    PlantCandidate candidate = new PlantCandidate(above.immutable(), above.distSqr(companionPos));
                    if (carriedBySeed.computeIfAbsent(seed, carried -> carriesSeed(companion, carried))) {
                        if (bestPlantWithSeedInHand == null || candidate.distSqr() < bestPlantWithSeedInHand.distSqr()) {
                            bestPlantWithSeedInHand = candidate;
                        }
                    } else {
                        squaresMissingSeed.merge(seed, 1, Integer::sum);
                    }
                }
            } else if (plannedKind.needsTilledGround() && isTillable(groundState) && isClearOrReplaceable(aboveState)
                    && !state.failedTargets().isRecentlyFailed(ground)) {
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
        if (bestPlantWithSeedInHand != null) {
            return acceptIfReachable(companion, state, bestPlantWithSeedInHand.pos(), CompanionFarmingState.Action.PLANT);
        }
        if (!squaresMissingSeed.isEmpty()) {
            fetchMissingSeeds(companion, level, site, squaresMissingSeed);
            return new FieldTargetResult.WaitingOnSupply();
        }
        return new FieldTargetResult.Idle();
    }

    @Nullable
    private static BlockPos harvestTargetFor(Level level, WorkSiteMarkerBlockEntity site, Block planned, BlockPos above, BlockState aboveState) {
        if (FieldHarvestRules.methodAt(level, site, above, planned).isPresent()) {
            return above;
        }
        BlockPos fruit = FieldHarvestRules.fruitBesideAttachedStem(above, aboveState);
        return fruit != null && FieldHarvestRules.methodAt(level, site, fruit).isPresent() ? fruit : null;
    }

    private static void fetchMissingSeeds(
            CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, Map<Item, Integer> squaresMissingSeed
    ) {
        CompanionFarmingState state = companion.getFarmingState();
        if (ChestTripController.isOnCooldown(level, state.lastWithdrawAttemptTick())
                || ChestTripController.isOnCooldown(level, state.lastTickStorageHadNoSeedsFor(site.getBlockPos()))) {
            return;
        }
        Map<Item, Integer> needs = new LinkedHashMap<>();
        squaresMissingSeed.forEach((seed, squares) -> needs.put(seed, Math.min(squares, CargoSupplyController.WITHDRAW_STACK_CAP)));
        List<BlockPos> route = StorageNetwork.planWithdrawalRoute(StorageNetwork.sources(companion, level, site), needs);
        if (route.isEmpty()) {
            state.markStorageHadNoSeedsFor(site.getBlockPos(), level.getGameTime());
            return;
        }
        Dropzone.LOGGER.info(
                "[dropzone-field] {} has no seeds in cargo for site {}, fetching {} from storage in one trip", companion.getUUID(), site.getBlockPos(), needs
        );
        state.chestVisit().beginRoute(route);
        state.beginWithdrawing(needs);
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
        return new FieldTargetResult.OutOfReach();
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
        BlockState state = level.getBlockState(pos);
        return switch (action) {
            case HARVEST -> FieldHarvestRules.methodAt(level, site, pos).isPresent();
            case PLANT -> {
                FieldCropKind kind = plannedKindAboveGround(site, pos.below());
                yield kind != null && isClearOrReplaceable(state) && kind.acceptsGround(level.getBlockState(pos.below()));
            }
            case TILL -> {
                FieldCropKind kind = plannedKindAboveGround(site, pos);
                yield kind != null && kind.needsTilledGround() && isTillable(state) && isClearOrReplaceable(level.getBlockState(pos.above()));
            }
        };
    }

    @Nullable
    private static FieldCropKind plannedKindAboveGround(WorkSiteMarkerBlockEntity site, BlockPos ground) {
        Block planned = site.cropBlockAboveGround(ground);
        return planned == null ? null : FieldCropKind.of(planned);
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
        Optional<FieldHarvestRules.Method> method = FieldHarvestRules.methodAt(level, site, pos);
        if (method.isEmpty()) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return switch (method.get()) {
            case BREAK_AND_REPLANT -> breakAndReplant(companion, level, site, pos, state);
            case BREAK_FRUIT -> breakAndCollect(companion, level, pos, state);
            case PICK_BERRIES -> pickBerries(companion, level, pos, state);
        };
    }

    private static boolean breakAndReplant(CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site, BlockPos pos, BlockState state) {
        Block planned = site.cropBlockAboveGround(pos.below());
        if (planned == null) {
            return false;
        }
        ItemStack seedTemplate = new ItemStack(FieldCropKind.seedItem(planned, level));
        List<ItemStack> drops = harvestDrops(companion, level, pos, state);
        if (!level.destroyBlock(pos, false, companion, 512)) {
            return false;
        }
        tryReplant(companion, level, pos, planned, drops, seedTemplate);
        collectIntoCargo(companion, level, pos, drops);
        return true;
    }

    private static boolean breakAndCollect(CompanionEntity companion, ServerLevel level, BlockPos pos, BlockState state) {
        List<ItemStack> drops = harvestDrops(companion, level, pos, state);
        if (!level.destroyBlock(pos, false, companion, 512)) {
            return false;
        }
        collectIntoCargo(companion, level, pos, drops);
        return true;
    }

    private static boolean pickBerries(CompanionEntity companion, ServerLevel level, BlockPos pos, BlockState state) {
        boolean fullyGrown = state.getValue(SweetBerryBushBlock.AGE) >= SweetBerryBushBlock.MAX_AGE;
        int berries = 1 + level.random.nextInt(2) + (fullyGrown ? 1 : 0);
        BlockState picked = state.setValue(SweetBerryBushBlock.AGE, 1);
        level.setBlock(pos, picked, Block.UPDATE_CLIENTS);
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F, 0.8F + level.random.nextFloat() * 0.4F);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(companion, picked));
        collectIntoCargo(companion, level, pos, List.of(new ItemStack(Items.SWEET_BERRIES, berries)));
        return true;
    }

    private static List<ItemStack> harvestDrops(CompanionEntity companion, ServerLevel level, BlockPos pos, BlockState state) {
        return Block.getDrops(state, level, pos, level.getBlockEntity(pos), companion, companion.getItemBySlot(EquipmentSlot.MAINHAND));
    }

    private static void collectIntoCargo(CompanionEntity companion, ServerLevel level, BlockPos pos, List<ItemStack> drops) {
        for (ItemStack drop : drops) {
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, drop);
            if (!remainder.isEmpty()) {
                Block.popResource(level, pos, remainder);
            }
        }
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
        Block planned = site.cropBlockAboveGround(pos.below());
        FieldCropKind kind = planned == null ? null : FieldCropKind.of(planned);
        BlockState aboveState = level.getBlockState(pos);
        if (kind == null || !isClearOrReplaceable(aboveState) || !kind.acceptsGround(level.getBlockState(pos.below()))) {
            return false;
        }
        BlockState cropState = planned.defaultBlockState();
        if (!cropState.canSurvive(level, pos)) {
            return false;
        }
        ItemStack seed = takeCarriedSeed(companion, FieldCropKind.seedItem(planned, level));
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
        collectIntoCargo(companion, level, pos, drops);
    }
}
