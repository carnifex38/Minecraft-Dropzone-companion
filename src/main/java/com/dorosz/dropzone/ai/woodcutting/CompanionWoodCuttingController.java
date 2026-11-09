package com.dorosz.dropzone.ai.woodcutting;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.CargoSupplyController;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.homebase.ToolSupply;
import com.dorosz.dropzone.worksite.GroveGeometry;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class CompanionWoodCuttingController {
    private CompanionWoodCuttingController() {}

    public static final int[] SEARCH_RADIUS_STEPS = {16, 32, 48, 64};

    private static final int SEARCH_HEIGHT_SPAN = 8;
    private static final int GROVE_HEIGHT_SPAN = 8;
    private static final int MAX_BLOCKS_PER_SCAN = 400_000;
    private static final long MAX_SCAN_NANOS = 3_000_000L;
    private static final int DEADLINE_CHECK_INTERVAL = 512;
    private static final int MAX_REACHABILITY_CHECKS = 5;
    private static final int RECURRING_LOG_SAMPLE_TICKS = 100;
    private static final double SPEED_MODIFIER = 1.0D;
    private static final double CHOP_RANGE = 5.0D;
    private static final double CHOP_RANGE_SQR = CHOP_RANGE * CHOP_RANGE;
    private static final int REACH_RINGS = (int) Math.ceil(CHOP_RANGE);
    private static final int MIN_POSITIONS_BEFORE_DEADLINE = (2 * REACH_RINGS + 1) * (2 * REACH_RINGS + 1) * (2 * SEARCH_HEIGHT_SPAN + 1);
    private static final int APPROACH_TIMEOUT_TICKS = 100;

    private static final Map<Block, Block> LOG_TO_SAPLING = Map.ofEntries(
            Map.entry(Blocks.OAK_LOG, Blocks.OAK_SAPLING),
            Map.entry(Blocks.STRIPPED_OAK_LOG, Blocks.OAK_SAPLING),
            Map.entry(Blocks.SPRUCE_LOG, Blocks.SPRUCE_SAPLING),
            Map.entry(Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_SAPLING),
            Map.entry(Blocks.BIRCH_LOG, Blocks.BIRCH_SAPLING),
            Map.entry(Blocks.STRIPPED_BIRCH_LOG, Blocks.BIRCH_SAPLING),
            Map.entry(Blocks.JUNGLE_LOG, Blocks.JUNGLE_SAPLING),
            Map.entry(Blocks.STRIPPED_JUNGLE_LOG, Blocks.JUNGLE_SAPLING),
            Map.entry(Blocks.ACACIA_LOG, Blocks.ACACIA_SAPLING),
            Map.entry(Blocks.STRIPPED_ACACIA_LOG, Blocks.ACACIA_SAPLING),
            Map.entry(Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_SAPLING),
            Map.entry(Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_SAPLING),
            Map.entry(Blocks.CHERRY_LOG, Blocks.CHERRY_SAPLING),
            Map.entry(Blocks.STRIPPED_CHERRY_LOG, Blocks.CHERRY_SAPLING)
    );

    private static final Set<Item> REPLANTABLE_SAPLING_ITEMS =
            LOG_TO_SAPLING.values().stream().map(Block::asItem).collect(Collectors.toUnmodifiableSet());

    public static boolean isReplantableSapling(ItemStack stack) {
        return REPLANTABLE_SAPLING_ITEMS.contains(stack.getItem());
    }

    @Nullable
    private static Item saplingItemFor(Block species) {
        Block sapling = LOG_TO_SAPLING.get(species);
        return sapling == null ? null : sapling.asItem();
    }

    public static boolean isActive(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (!serverLevel.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        if (!ToolSupply.hasOrCanFetch(companion, AxeItem.class)) {
            return false;
        }
        CompanionWoodCuttingState state = companion.getWoodCuttingState();
        if (state.isWithdrawing() || state.isFelling()) {
            return true;
        }
        BlockPos target = state.targetPos();
        if (target != null) {
            if (isStillValidTarget(companion, target)) {
                return true;
            }
            state.clearTarget();
        }
        Optional<BlockPos> found = findTarget(companion, serverLevel);
        if (found.isPresent()) {
            acquireTarget(companion, serverLevel, found.get());
            return true;
        }
        return false;
    }

    public static void onGainControl(CompanionEntity companion) {
    }

    public static void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        CompanionWoodCuttingState state = companion.getWoodCuttingState();
        if (state.isWithdrawing()) {
            tickSaplingWithdraw(companion, serverLevel, state);
            return;
        }
        if (state.isFelling()) {
            fellNextLog(companion, serverLevel, state);
            return;
        }
        BlockPos target = state.targetPos();
        if (target == null) {
            return;
        }
        if (!isStillValidTarget(companion, target)) {
            state.failedTargets().recordFailure(target);
            state.clearTarget();
            return;
        }

        double distanceSqr = companion.getEyePosition().distanceToSqr(Vec3.atCenterOf(target));
        if (distanceSqr > CHOP_RANGE_SQR) {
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

        TreeFeller.Plan plan = TreeFeller.plan(serverLevel, target);
        state.beginFelling(plan.species(), plan.logsBottomUp(), plan.groundedBases());
        Dropzone.LOGGER.info(
                "[dropzone-woodcutting] {} felling a {} tree of {} logs rooted at {} (replant spots: {})",
                companion.getUUID(), plan.species(), plan.logsBottomUp().size(), plan.logsBottomUp().get(0), plan.groundedBases().size()
        );
        fellNextLog(companion, serverLevel, state);
    }

    private static void tickSaplingWithdraw(CompanionEntity companion, ServerLevel level, CompanionWoodCuttingState state) {
        int ticks = state.incrementWithdrawTicks();
        Item needed = state.pendingSaplingItem();
        boolean tripOver = needed == null || CargoSupplyController.tick(companion, ticks, needed, state.chestVisit());
        if (tripOver) {
            state.endWithdraw();
            state.setLastWithdrawAttemptTick(level.getGameTime());
            companion.markWorkCheckpoint();
        }
    }

    private static void fellNextLog(CompanionEntity companion, ServerLevel level, CompanionWoodCuttingState state) {
        BlockPos log = state.pollNextLog();
        while (log != null && (!level.isAreaLoaded(log, 0) || !isLog(level.getBlockState(log)))) {
            log = state.pollNextLog();
        }
        if (log != null) {
            companion.getLookControl().setLookAt(Vec3.atCenterOf(log));
            if (!tryChopBlock(companion, level, log)) {
                state.failedTargets().recordFailure(log);
            }
        }
        if (state.isFelling()) {
            return;
        }
        finishFelling(companion, level, state);
    }

    private static void finishFelling(CompanionEntity companion, ServerLevel level, CompanionWoodCuttingState state) {
        if (state.activeSitePos() != null) {
            Block species = state.treeSpecies();
            for (BlockPos base : state.replantPositions()) {
                tryReplantSapling(companion, level, base, species);
            }
        }
        state.clearFelling();
        companion.markWorkCheckpoint();
        findTarget(companion, level).ifPresent(pos -> acquireTarget(companion, level, pos));
    }

    private static void acquireTarget(CompanionEntity companion, ServerLevel level, BlockPos target) {
        CompanionWoodCuttingState state = companion.getWoodCuttingState();
        state.setTarget(target);
        if (state.activeSitePos() == null) {
            return;
        }
        Item sapling = saplingItemFor(level.getBlockState(target).getBlock());
        if (sapling == null || AssignedStorage.hasInCargo(companion, sapling)) {
            return;
        }
        if (ChestTripController.isOnCooldown(level, state.lastWithdrawAttemptTick())) {
            return;
        }
        if (!StorageNetwork.beginWithdrawRoute(companion, level, state.chestVisit(), sapling)) {
            return;
        }
        Dropzone.LOGGER.info(
                "[dropzone-woodcutting] {} has no {} in cargo for the tree at {}, fetching some from storage first",
                companion.getUUID(), sapling, target
        );
        state.beginWithdraw(sapling);
    }

    public static void onLoseControl(CompanionEntity companion, ControlLossReason reason) {
        CompanionWoodCuttingState state = companion.getWoodCuttingState();
        ChestTripController.abandon(companion, state.chestVisit());
        if (!state.isFelling()) {
            state.clearTarget();
        }
        if (reason == ControlLossReason.YIELDED && companion.level() instanceof ServerLevel serverLevel) {
            WorkSiteMarkerBlockEntity site = resolveActiveGroveSite(companion, serverLevel);
            if (site != null) {
                site.release(companion);
            }
            state.clearActiveSite();
            state.clearFelling();
            state.endWithdraw();
        }
    }

    public static void debugReset(CompanionEntity companion) {
        CompanionWoodCuttingState state = companion.getWoodCuttingState();
        ChestTripController.abandon(companion, state.chestVisit());
        state.reset();
    }

    public static int searchRadiusBlocks(CompanionEntity companion) {
        int[] sliders = companion.getWorkJobSettings(WorkJob.WOOD_CUTTING).sliderIndices();
        int index = sliders.length > 0
                ? Mth.clamp(sliders[0], 0, SEARCH_RADIUS_STEPS.length - 1)
                : SEARCH_RADIUS_STEPS.length / 2;
        return SEARCH_RADIUS_STEPS[index];
    }

    private static final int FREE_ROAM_TOGGLE_INDEX = 0;

    private static Optional<BlockPos> findTarget(CompanionEntity companion, ServerLevel level) {
        Optional<BlockPos> groveTarget = findGroveTarget(companion, level);
        if (groveTarget.isPresent()) {
            return groveTarget;
        }
        if (!isFreeRoamWoodCuttingEnabled(companion)) {
            return Optional.empty();
        }
        return findScanTarget(companion, level, System::nanoTime);
    }

    private static boolean isFreeRoamWoodCuttingEnabled(CompanionEntity companion) {
        boolean[] toggles = companion.getWorkJobSettings(WorkJob.WOOD_CUTTING).taskToggles();
        return FREE_ROAM_TOGGLE_INDEX < toggles.length && toggles[FREE_ROAM_TOGGLE_INDEX];
    }

    private static Optional<BlockPos> findGroveTarget(CompanionEntity companion, ServerLevel level) {
        CompanionWoodCuttingState state = companion.getWoodCuttingState();
        WorkSiteMarkerBlockEntity site = resolveActiveGroveSite(companion, level);

        if (site == null) {
            Optional<WorkSiteMarkerBlockEntity> found = WorkSiteFinder.findClaimableSite(
                    companion, level, WorkJob.WOOD_CUTTING, null, companion.getWorkRadius()
            );
            if (found.isEmpty()) {
                return Optional.empty();
            }
            WorkSiteMarkerBlockEntity candidate = found.get();
            Optional<BlockPos> target = findGroveFellTarget(companion, level, candidate);
            if (target.isEmpty()) {
                logGroveIdle(companion, level, "[dropzone-grove] {} found site at {} but nothing fellable in its footprint yet", candidate.getBlockPos());
                return Optional.empty();
            }
            if (!candidate.tryClaim(companion)) {
                return Optional.empty();
            }
            state.setActiveSite(candidate.getBlockPos());
            Dropzone.LOGGER.info(
                    "[dropzone-grove] {} claimed site at {} (width={}, length={})",
                    companion.getUUID(), candidate.getBlockPos(), candidate.groveWidth(), candidate.groveLength()
            );
            return target;
        }

        site.renewClaim(companion);
        Optional<BlockPos> target = findGroveFellTarget(companion, level, site);
        if (target.isPresent()) {
            return target;
        }
        logGroveIdle(companion, level, "[dropzone-grove] {} site at {} has nothing fellable right now, releasing until something grows", site.getBlockPos());
        site.release(companion);
        state.clearActiveSite();
        return Optional.empty();
    }

    private static void logGroveIdle(CompanionEntity companion, ServerLevel level, String message, BlockPos sitePos) {
        if (level.getGameTime() % RECURRING_LOG_SAMPLE_TICKS != 0) {
            return;
        }
        Dropzone.LOGGER.info(message, companion.getUUID(), sitePos);
    }

    private static WorkSiteMarkerBlockEntity resolveActiveGroveSite(CompanionEntity companion, ServerLevel level) {
        CompanionWoodCuttingState state = companion.getWoodCuttingState();
        BlockPos sitePos = state.activeSitePos();
        if (sitePos == null) {
            return null;
        }
        if (!level.isAreaLoaded(sitePos, 0) || !(level.getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site)) {
            state.clearActiveSite();
            return null;
        }
        if (site.category() != WorkJob.WOOD_CUTTING) {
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

    private static Optional<BlockPos> findGroveFellTarget(CompanionEntity companion, ServerLevel level, WorkSiteMarkerBlockEntity site) {
        CompanionWoodCuttingState state = companion.getWoodCuttingState();
        BlockPos companionPos = companion.blockPosition();
        BlockPos best = null;
        double bestDistSqr = Double.MAX_VALUE;
        long deadline = System.nanoTime() + MAX_SCAN_NANOS;
        int visited = 0;
        for (BlockPos column : GroveGeometry.footprintColumns(site)) {
            for (int dy = -GROVE_HEIGHT_SPAN; dy <= GROVE_HEIGHT_SPAN; dy++) {
                visited++;
                if (visited % DEADLINE_CHECK_INTERVAL == 0 && System.nanoTime() >= deadline) {
                    return Optional.empty();
                }
                BlockPos pos = column.above(dy);
                if (!GroveGeometry.isTreeBase(level, pos)) {
                    continue;
                }
                if (state.failedTargets().isRecentlyFailed(pos)) {
                    continue;
                }
                double distSqr = pos.distSqr(companionPos);
                if (best == null || distSqr < bestDistSqr) {
                    best = pos.immutable();
                    bestDistSqr = distSqr;
                }
                break;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        if (isReachable(companion, best)) {
            return Optional.of(best);
        }
        state.failedTargets().recordFailure(best);
        return Optional.empty();
    }

    public static Optional<BlockPos> findScanTarget(CompanionEntity companion, ServerLevel level, LongSupplier nanoClock) {
        BlockPos origin = companion.blockPosition();
        CompanionWoodCuttingState state = companion.getWoodCuttingState();
        int radius = searchRadiusBlocks(companion);
        Optional<BlockPos> home = companion.getHomePos();
        boolean boundToHome = home.isPresent() && companion.getHomeDimension() != null
                && level.dimension().equals(companion.getHomeDimension());
        double workRadiusSqr = (double) companion.getWorkRadius() * companion.getWorkRadius();
        long deadline = nanoClock.getAsLong() + MAX_SCAN_NANOS;

        int visited = 0;
        int reachabilityChecks = 0;
        for (int r = 0; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy = -SEARCH_HEIGHT_SPAN; dy <= SEARCH_HEIGHT_SPAN; dy++) {
                        visited++;
                        if (visited >= MAX_BLOCKS_PER_SCAN) {
                            return Optional.empty();
                        }
                        if (visited % DEADLINE_CHECK_INTERVAL == 0 && visited >= MIN_POSITIONS_BEFORE_DEADLINE && nanoClock.getAsLong() >= deadline) {
                            return Optional.empty();
                        }
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (!level.isAreaLoaded(pos, 0)) {
                            continue;
                        }
                        if (boundToHome && home.get().distSqr(pos) > workRadiusSqr) {
                            continue;
                        }
                        if (state.failedTargets().isRecentlyFailed(pos)) {
                            continue;
                        }
                        if (!isChoppable(companion, level.getBlockState(pos))) {
                            continue;
                        }
                        if (nanoClock.getAsLong() >= deadline && !isWithinChopRange(companion, pos)) {
                            return Optional.empty();
                        }
                        BlockPos immutable = pos.immutable();
                        if (isReachable(companion, immutable)) {
                            return Optional.of(immutable);
                        }
                        state.failedTargets().recordFailure(immutable);
                        if (++reachabilityChecks >= MAX_REACHABILITY_CHECKS) {
                            return Optional.empty();
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static boolean isWithinChopRange(CompanionEntity companion, BlockPos pos) {
        return companion.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= CHOP_RANGE_SQR;
    }

    private static boolean isReachable(CompanionEntity companion, BlockPos pos) {
        return isWithinChopRange(companion, pos) || companion.isWorkTargetReachable(pos, CHOP_RANGE_SQR);
    }

    private static boolean isStillValidTarget(CompanionEntity companion, BlockPos pos) {
        Level level = companion.level();
        if (!level.isAreaLoaded(pos, 0)) {
            return false;
        }
        return isFellable(companion, level.getBlockState(pos));
    }

    private static boolean isFellable(CompanionEntity companion, BlockState state) {
        if (companion.getWoodCuttingState().activeSitePos() != null) {
            return isLog(state);
        }
        return isChoppable(companion, state);
    }

    private static boolean isLog(BlockState state) {
        return !state.isAir() && state.is(BlockTags.LOGS);
    }

    static boolean isChoppable(CompanionEntity companion, BlockState state) {
        if (!isLog(state)) {
            return false;
        }
        Item item = state.getBlock().asItem();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (companion.getWorkJobBlacklist(WorkJob.WOOD_CUTTING).contains(id)) {
            return false;
        }
        Set<ResourceLocation> whitelist = companion.getWorkJobWhitelist(WorkJob.WOOD_CUTTING);
        return whitelist.isEmpty() || whitelist.contains(id);
    }

    private static void tryReplantSapling(CompanionEntity companion, ServerLevel level, BlockPos basePos, @Nullable Block species) {
        if (species == null) {
            return;
        }
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            Dropzone.LOGGER.info("[dropzone-woodcutting] {} skip replant at {}: mobGriefing is disabled", companion.getUUID(), basePos);
            return;
        }
        Block sapling = LOG_TO_SAPLING.get(species);
        if (sapling == null) {
            Dropzone.LOGGER.info("[dropzone-woodcutting] {} skip replant at {}: no known sapling for {}", companion.getUUID(), basePos, species);
            return;
        }
        if (!level.isAreaLoaded(basePos, 0) || !level.getBlockState(basePos).isAir()) {
            Dropzone.LOGGER.info(
                    "[dropzone-woodcutting] {} skip replant at {}: base is not clear air (state={})",
                    companion.getUUID(), basePos, level.isAreaLoaded(basePos, 0) ? level.getBlockState(basePos) : "unloaded"
            );
            return;
        }
        BlockState saplingState = sapling.defaultBlockState();
        if (!saplingState.canSurvive(level, basePos)) {
            Dropzone.LOGGER.info(
                    "[dropzone-woodcutting] {} skip replant at {}: {} cannot survive there (ground={})",
                    companion.getUUID(), basePos, sapling, level.getBlockState(basePos.below())
            );
            return;
        }
        Item saplingItem = sapling.asItem();
        if (AssignedStorage.extractFromCargo(companion, saplingItem, 1).isEmpty()) {
            Dropzone.LOGGER.info("[dropzone-woodcutting] {} skip replant at {}: no {} in cargo", companion.getUUID(), basePos, saplingItem);
            return;
        }
        level.setBlockAndUpdate(basePos, saplingState);
        Dropzone.LOGGER.info("[dropzone-woodcutting] {} replanted {} at {}", companion.getUUID(), sapling, basePos);
    }

    private static boolean tryChopBlock(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!isFellable(companion, state)) {
            return false;
        }
        ensureAxeEquipped(companion);
        ItemStack tool = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!tool.isCorrectToolForDrops(state)) {
            return false;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, companion, tool);
        if (!level.destroyBlock(pos, false, companion, 512)) {
            return false;
        }
        for (ItemStack drop : drops) {
            ItemStack remainder = AssignedStorage.insertIntoCargo(companion, drop);
            if (!remainder.isEmpty()) {
                Block.popResource(level, pos, remainder);
            }
        }
        if (tool.isDamageableItem()) {
            tool.hurtAndBreak(1, companion, EquipmentSlot.MAINHAND);
        }
        return true;
    }

    private static void ensureAxeEquipped(CompanionEntity companion) {
        ItemStack mainhand = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (mainhand.getItem() instanceof AxeItem) {
            return;
        }
        companion.trySwapToWeaponOfCategory(stack -> stack.getItem() instanceof AxeItem);
    }
}
