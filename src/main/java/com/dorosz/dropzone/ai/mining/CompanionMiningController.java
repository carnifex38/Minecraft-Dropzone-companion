package com.dorosz.dropzone.ai.mining;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.MiningTask;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.network.CompanionMiningDebugClearPayload;
import com.dorosz.dropzone.network.CompanionMiningDebugPayload;
import com.dorosz.dropzone.network.DebugPacketDistribution;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public final class CompanionMiningController {
    private CompanionMiningController() {}

    public static final int[] SEARCH_RADIUS_STEPS = {16, 32, 48, 64};

    private static final TagKey<Item> ORES_TAG = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static final Direction[] FACES = Direction.values();
    private static final int SEARCH_HEIGHT_SPAN = 8;
    private static final int MAX_BLOCKS_PER_SCAN = 400_000;
    private static final long MAX_SCAN_NANOS = 3_000_000L;
    private static final int DEADLINE_CHECK_INTERVAL = 512;
    private static final double SPEED_MODIFIER = 1.0D;
    private static final double MINE_RANGE = 3.0D;
    private static final double MINE_RANGE_SQR = MINE_RANGE * MINE_RANGE;
    private static final int APPROACH_TIMEOUT_TICKS = 100;
    private static final int STUCK_WARNING_TICKS = 40;
    private static final int MAX_REACHABILITY_CHECKS = 5;
    private static final int DEBUG_PACKET_INTERVAL_TICKS = 5;

    public static boolean isActive(CompanionEntity companion) {
        if (currentTask(companion) != MiningTask.SCOUT) {
            return false;
        }
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (!serverLevel.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        CompanionMiningState state = companion.getMiningState();
        BlockPos target = state.targetPos();
        if (target != null) {
            if (isStillValidTarget(companion, target)) {
                return true;
            }
            state.clearTarget();
        }
        Optional<BlockPos> found = findTarget(companion);
        found.ifPresent(state::setTarget);
        return found.isPresent();
    }

    public static void onGainControl(CompanionEntity companion) {

    }

    public static void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        CompanionMiningState state = companion.getMiningState();
        BlockPos target = state.targetPos();
        if (target == null) {
            publishMiningDebug(companion, serverLevel, null, false);
            return;
        }
        if (!isStillValidTarget(companion, target)) {
            state.clearTarget();
            publishMiningDebug(companion, serverLevel, null, false);
            return;
        }

        double distanceSqr = companion.distanceToSqr(Vec3.atCenterOf(target));
        if (distanceSqr > MINE_RANGE_SQR) {
            int ticks = state.incrementApproachTicks();
            if (companion.getNavigation().isDone()) {
                companion.getNavigation().moveTo(target.getX() + 0.5D, target.getY() + 0.5D, target.getZ() + 0.5D, SPEED_MODIFIER);
            }
            companion.getLookControl().setLookAt(Vec3.atCenterOf(target));
            publishMiningDebug(companion, serverLevel, target, ticks >= STUCK_WARNING_TICKS);
            if (ticks >= APPROACH_TIMEOUT_TICKS) {
                state.failedTargets().recordFailure(target);
                state.clearTarget();
            }
            return;
        }

        publishMiningDebug(companion, serverLevel, target, false);
        boolean mined = tryMineBlock(companion, serverLevel, target);
        state.clearTarget();
        if (!mined) {
            state.failedTargets().recordFailure(target);
            return;
        }
        findTarget(companion).ifPresent(state::setTarget);
    }

    public static void onLoseControl(CompanionEntity companion) {
        companion.getMiningState().clearTarget();
    }

    private static void publishMiningDebug(CompanionEntity companion, ServerLevel serverLevel, BlockPos target, boolean stuck) {
        if (!DebugSettings.hasMiningDebugViewers()) {
            return;
        }
        if (serverLevel.getGameTime() % DEBUG_PACKET_INTERVAL_TICKS != 0) {
            return;
        }
        if (target != null) {
            DebugPacketDistribution.sendToAuthorizedTrackingPlayers(
                    serverLevel, companion, DebugSettings::isMiningDebugEnabled,
                    new CompanionMiningDebugPayload(companion.getId(), target, stuck)
            );
        } else {
            DebugPacketDistribution.sendToAuthorizedTrackingPlayers(
                    serverLevel, companion, DebugSettings::isMiningDebugEnabled,
                    new CompanionMiningDebugClearPayload(companion.getId())
            );
        }
    }

    public static void debugReset(CompanionEntity companion) {
        companion.getMiningState().reset();
    }

    public static int searchRadiusBlocks(CompanionEntity companion) {
        int[] sliders = companion.getWorkJobSettings(WorkJob.MINING).sliderIndices();
        int index = sliders.length > 0
                ? Mth.clamp(sliders[0], 0, SEARCH_RADIUS_STEPS.length - 1)
                : SEARCH_RADIUS_STEPS.length / 2;
        return SEARCH_RADIUS_STEPS[index];
    }

    private static MiningTask currentTask(CompanionEntity companion) {
        int fieldIndex = companion.getWorkJobSettings(WorkJob.MINING).fieldIndex();
        MiningTask[] tasks = MiningTask.values();
        return tasks[Mth.clamp(fieldIndex, 0, tasks.length - 1)];
    }

    private static Optional<BlockPos> findTarget(CompanionEntity companion) {
        Level level = companion.level();
        BlockPos origin = companion.blockPosition();
        CompanionMiningState state = companion.getMiningState();
        int radius = searchRadiusBlocks(companion);
        Optional<BlockPos> home = companion.getHomePos();
        boolean boundToHome = home.isPresent() && companion.getHomeDimension() != null
                && level.dimension().equals(companion.getHomeDimension());
        double workRadiusSqr = (double) companion.getWorkRadius() * companion.getWorkRadius();
        long deadline = System.nanoTime() + MAX_SCAN_NANOS;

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
                        if (visited % DEADLINE_CHECK_INTERVAL == 0 && System.nanoTime() >= deadline) {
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
                        if (!isStillValidTarget(companion, pos)) {
                            continue;
                        }
                        if (System.nanoTime() >= deadline) {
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

    private static boolean isReachable(CompanionEntity companion, BlockPos pos) {
        if (companion.distanceToSqr(Vec3.atCenterOf(pos)) <= MINE_RANGE_SQR) {
            return true;
        }
        Path path = companion.getNavigation().createPath(pos, 0);
        return path != null && path.canReach();
    }

    private static boolean isStillValidTarget(CompanionEntity companion, BlockPos pos) {
        Level level = companion.level();
        if (!level.isAreaLoaded(pos, 0)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        boolean minable = isMinable(companion, state);
        boolean exposed = isExposed(level, pos);
        boolean safe = isSafeToMine(level, pos);
        return minable && exposed && safe;
    }

    static boolean isMinable(CompanionEntity companion, BlockState state) {
        if (state.isAir()) {
            return false;
        }
        Item item = state.getBlock().asItem();
        if (item == Items.AIR) {
            return false;
        }
        boolean tagged = item.builtInRegistryHolder().is(ORES_TAG);
        if (!tagged) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (companion.getWorkJobBlacklist(WorkJob.MINING).contains(id)) {
            return false;
        }
        Set<ResourceLocation> whitelist = companion.getWorkJobWhitelist(WorkJob.MINING);
        return whitelist.isEmpty() || whitelist.contains(id);
    }

    static boolean isExposed(Level level, BlockPos pos) {
        for (Direction face : FACES) {
            if (isOpenFace(level.getBlockState(pos.relative(face)))) {
                return true;
            }
        }
        return false;
    }

    static boolean isSafeToMine(Level level, BlockPos pos) {
        for (Direction face : FACES) {
            BlockState neighbor = level.getBlockState(pos.relative(face));
            if (isOpenFace(neighbor) && neighbor.getFluidState().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isOpenFace(BlockState state) {
        return state.isAir() || !state.getFluidState().isEmpty() || !state.canOcclude();
    }

    private static boolean tryMineBlock(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!isMinable(companion, state)) {
            return false;
        }
        ensurePickaxeEquipped(companion);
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

    private static void ensurePickaxeEquipped(CompanionEntity companion) {
        ItemStack mainhand = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (mainhand.getItem() instanceof PickaxeItem) {
            return;
        }
        companion.trySwapToWeaponOfCategory(stack -> stack.getItem() instanceof PickaxeItem);
    }
}
