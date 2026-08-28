package com.dorosz.dropzone.ai.work.mining;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.ai.work.WorldSafety;
import com.dorosz.dropzone.attachment.WorkSiteMarkerData;
import com.dorosz.dropzone.attachment.WorkSiteMarkerLookup;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public final class MiningJobBehavior implements WorkJobBehavior {
    private static final int[] JOB_TIMER_MINUTES = {5, 10, 15, 30};
    private static final long TORCH_INTERVAL_ROWS = 8L;
    private static final double MOVE_SPEED = 1.0D;
    private static final double INTERACT_RANGE_SQR = 3.0D * 3.0D;
    private static final int MAX_VEIN_SIZE = 32;

    private enum CellStatus {
        RESOLVED,
        NEEDS_TRAVEL,
        NEEDS_HAZARD_PLUG,
        NEEDS_BREAK_ORE,
        NEEDS_BREAK_FILLER
    }

    private static final class JobTimerState {
        long sessionStartTick = -1L;
        long yieldedUntilTick = -1L;
    }

    private final WeakHashMap<CompanionEntity, JobTimerState> jobTimers = new WeakHashMap<>();
    private final WeakHashMap<CompanionEntity, Deque<BlockPos>> veins = new WeakHashMap<>();

    @Override
    public boolean isDomainReady(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel)) {
            return false;
        }
        if (!companion.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        long now = companion.level().getGameTime();
        JobTimerState timer = this.timerFor(companion);
        if (now < timer.yieldedUntilTick) {
            return false;
        }
        Optional<WorkSiteMarkerData> data = WorkSiteMarkerLookup.resolve(companion, WorkJob.MINING);
        if (data.isEmpty()) {
            return false;
        }
        WorkSiteMarkerData.Bookmark bookmark = data.get().bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
        return !StripTunnel.isExhausted(data.get().miningRules(), bookmark.advanced());
    }

    @Override
    public void start(CompanionEntity companion) {
        JobTimerState timer = this.timerFor(companion);
        if (timer.sessionStartTick < 0) {
            timer.sessionStartTick = companion.level().getGameTime();
        }
    }

    @Override
    public void tick(CompanionEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return;
        }

        JobTimerState timer = this.timerFor(companion);
        long now = level.getGameTime();
        int jobTimerMinutes = stepValue(companion.getWorkJobSettings(WorkJob.MINING).sliderIndices(), 1, JOB_TIMER_MINUTES, 10);
        long timerTicks = jobTimerMinutes * 60L * 20L;
        if (timer.sessionStartTick >= 0 && now - timer.sessionStartTick >= timerTicks) {
            timer.yieldedUntilTick = now + timerTicks;
            timer.sessionStartTick = -1L;
            return;
        }

        Optional<WorkSiteMarkerLookup.Handle> handleOpt = WorkSiteMarkerLookup.resolveHandle(companion, WorkJob.MINING);
        if (handleOpt.isEmpty()) {
            return;
        }
        WorkSiteMarkerLookup.Handle handle = handleOpt.get();
        WorkSiteMarkerData data = handle.data();
        WorkSiteMarkerData.MiningRules rules = data.miningRules();
        WorkSiteMarkerData.Bookmark bookmark = data.bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);

        if (StripTunnel.isExhausted(rules, bookmark.advanced())) {
            return;
        }

        if (isCargoFull(companion)) {
            this.tickReturningToDeposit(companion);
            return;
        }

        Deque<BlockPos> vein = this.veinFor(companion);
        if (!vein.isEmpty()) {
            this.tickVein(companion, level, vein);
            return;
        }

        BlockPos markerPos = handle.sign().getBlockPos();
        Direction facing = readSignFacing(handle.sign().getBlockState());
        BlockPos origin = markerPos.relative(facing, 1);

        List<BlockPos> crossSection = StripTunnel.crossSection(origin, facing, rules, bookmark.advanced());
        for (BlockPos cell : crossSection) {
            CellStatus status = this.classify(companion, level, cell);
            if (status == CellStatus.RESOLVED) {
                continue;
            }
            this.act(companion, level, cell, status);
            return;
        }

        WorkSiteMarkerData.Bookmark advanced = new WorkSiteMarkerData.Bookmark(bookmark.advanced() + 1);
        handle.save(data.withBookmark(companion.getUUID(), advanced));
        this.maybePlaceTorch(companion, level, StripTunnel.floorOf(origin, facing, bookmark.advanced()), bookmark.advanced() + 1L);
    }

    @Override
    public void stop(CompanionEntity companion) {
        companion.getNavigation().stop();
    }

    public List<String> diagnose(CompanionEntity companion) {
        List<String> lines = new ArrayList<>();
        if (!(companion.level() instanceof ServerLevel level)) {
            lines.add("mining: companion is not in a ServerLevel");
            return lines;
        }
        lines.add("mining: mobGriefing=" + level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING));
        JobTimerState timer = this.timerFor(companion);
        long now = level.getGameTime();
        lines.add("mining: yieldedUntilTick=" + timer.yieldedUntilTick + " now=" + now + " yielded=" + (now < timer.yieldedUntilTick));
        Optional<WorkSiteMarkerData> data = WorkSiteMarkerLookup.resolve(companion, WorkJob.MINING);
        if (data.isEmpty()) {
            lines.add("mining: no resolvable marker (not placed, wrong dimension, chunk not loaded, or attachment missing)");
            return lines;
        }
        WorkSiteMarkerData.Bookmark bookmark = data.get().bookmarks().getOrDefault(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY);
        lines.add("mining: rules=" + data.get().miningRules());
        lines.add("mining: bookmark.advanced=" + bookmark.advanced()
                + " exhausted=" + StripTunnel.isExhausted(data.get().miningRules(), bookmark.advanced()));
        lines.add("mining: veinQueueSize=" + this.veinFor(companion).size());
        return lines;
    }

    private CellStatus classify(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return CellStatus.RESOLVED;
        }
        if (WorldSafety.isWithinHomeSafeZone(companion, pos) || WorldSafety.isRefinedBlock(state)) {
            return CellStatus.RESOLVED;
        }
        if (state.getDestroySpeed(level, pos) < 0) {
            return CellStatus.RESOLVED;
        }
        boolean isOre = isWantedOre(companion, state);
        if (isOre && !companion.tryEquipPickaxe(state)) {
            return CellStatus.RESOLVED;
        }
        if (companion.distanceToSqr(Vec3.atCenterOf(pos)) > INTERACT_RANGE_SQR) {
            return CellStatus.NEEDS_TRAVEL;
        }
        if (findAdjacentLava(level, pos) != null) {
            return CellStatus.NEEDS_HAZARD_PLUG;
        }
        return isOre ? CellStatus.NEEDS_BREAK_ORE : CellStatus.NEEDS_BREAK_FILLER;
    }

    private void act(CompanionEntity companion, ServerLevel level, BlockPos pos, CellStatus status) {
        switch (status) {
            case NEEDS_TRAVEL -> this.travelToward(companion, pos);
            case NEEDS_HAZARD_PLUG -> this.plugHazard(companion, level, pos);
            case NEEDS_BREAK_ORE -> this.breakOreAndDiscoverVein(companion, level, pos);
            case NEEDS_BREAK_FILLER -> this.breakFiller(companion, level, pos);
            case RESOLVED -> {
            }
        }
    }

    private void travelToward(CompanionEntity companion, BlockPos pos) {
        PathNavigation navigation = companion.getNavigation();
        if (!navigation.isDone()) {
            return;
        }
        Path path = navigation.createPath(pos, 0);
        if (path != null) {
            navigation.moveTo(path, MOVE_SPEED);
        }
    }

    private void plugHazard(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        BlockPos lavaPos = findAdjacentLava(level, pos);
        if (lavaPos == null) {
            return;
        }
        if (consumeOne(companion, Items.COBBLESTONE)) {
            level.setBlockAndUpdate(lavaPos, Blocks.COBBLESTONE.defaultBlockState());
        }
    }

    private void breakOre(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        ItemStack tool = companion.getItemBySlot(EquipmentSlot.MAINHAND);
        List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, companion, tool);

        companion.swing(InteractionHand.MAIN_HAND);
        level.destroyBlock(pos, false, companion);
        for (ItemStack drop : drops) {
            ItemStack remainder = companion.getInventory().addItem(drop);
            if (!remainder.isEmpty()) {
                Containers.dropItemStack(level, companion.getX(), companion.getY(), companion.getZ(), remainder);
            }
        }
    }

    private void breakOreAndDiscoverVein(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        Item oreItem = level.getBlockState(pos).getBlock().asItem();
        this.breakOre(companion, level, pos);
        List<BlockPos> vein = findConnectedVein(level, pos, oreItem, companion);
        if (!vein.isEmpty()) {
            this.veinFor(companion).addAll(vein);
        }
    }

    private void tickVein(CompanionEntity companion, ServerLevel level, Deque<BlockPos> vein) {
        BlockPos pos = vein.peekFirst();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || WorldSafety.isWithinHomeSafeZone(companion, pos) || WorldSafety.isRefinedBlock(state)
                || state.getDestroySpeed(level, pos) < 0) {
            vein.pollFirst();
            return;
        }
        if (!companion.tryEquipPickaxe(state)) {
            vein.pollFirst();
            return;
        }
        if (companion.distanceToSqr(Vec3.atCenterOf(pos)) > INTERACT_RANGE_SQR) {
            this.travelToward(companion, pos);
            return;
        }
        if (findAdjacentLava(level, pos) != null) {
            this.plugHazard(companion, level, pos);
            return;
        }
        this.breakOre(companion, level, pos);
        vein.pollFirst();
    }

    private void breakFiller(CompanionEntity companion, ServerLevel level, BlockPos pos) {
        companion.swing(InteractionHand.MAIN_HAND);
        level.destroyBlock(pos, false, companion);
    }

    private void maybePlaceTorch(CompanionEntity companion, ServerLevel level, BlockPos floorPos, long completedRows) {
        if (completedRows % TORCH_INTERVAL_ROWS != 0) {
            return;
        }
        if (!level.getBlockState(floorPos).isAir() || level.getMaxLocalRawBrightness(floorPos) >= 8) {
            return;
        }
        if (consumeOne(companion, Items.TORCH)) {
            level.setBlockAndUpdate(floorPos, Blocks.TORCH.defaultBlockState());
        }
    }

    private void tickReturningToDeposit(CompanionEntity companion) {
        Optional<Container> chest = AssignedStorage.resolveChest(companion);
        if (chest.isEmpty()) {
            return;
        }
        BlockPos chestPos = companion.getHomeChestPos().orElse(null);
        if (chestPos == null) {
            return;
        }
        if (companion.distanceToSqr(Vec3.atCenterOf(chestPos)) <= INTERACT_RANGE_SQR) {
            AssignedStorage.depositAll(companion, chest.get());
            return;
        }
        PathNavigation navigation = companion.getNavigation();
        if (navigation.isDone()) {
            Path path = navigation.createPath(chestPos, 0);
            if (path != null) {
                navigation.moveTo(path, MOVE_SPEED);
            }
        }
    }

    private JobTimerState timerFor(CompanionEntity companion) {
        return this.jobTimers.computeIfAbsent(companion, ignored -> new JobTimerState());
    }

    private Deque<BlockPos> veinFor(CompanionEntity companion) {
        return this.veins.computeIfAbsent(companion, ignored -> new ArrayDeque<>());
    }

    private static boolean isCargoFull(CompanionEntity companion) {
        SimpleContainer inventory = companion.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static boolean consumeOne(CompanionEntity companion, Item item) {
        SimpleContainer inventory = companion.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                stack.shrink(1);
                inventory.setItem(slot, stack);
                return true;
            }
        }
        return false;
    }

    private static boolean isWantedOre(CompanionEntity companion, BlockState state) {
        Item item = state.getBlock().asItem();
        if (item == Items.AIR) {
            return false;
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        return companion.getWorkJobWhitelist(WorkJob.MINING).contains(key) && !companion.getWorkJobBlacklist(WorkJob.MINING).contains(key);
    }

    private static List<BlockPos> findConnectedVein(ServerLevel level, BlockPos start, Item oreItem, CompanionEntity companion) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        visited.add(start);
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(start);

        while (!frontier.isEmpty() && found.size() < MAX_VEIN_SIZE) {
            BlockPos current = frontier.poll();
            for (Direction direction : Direction.values()) {
                if (found.size() >= MAX_VEIN_SIZE) {
                    break;
                }
                BlockPos neighbor = current.relative(direction);
                if (!visited.add(neighbor) || !level.isAreaLoaded(neighbor, 0)) {
                    continue;
                }
                BlockState state = level.getBlockState(neighbor);
                if (state.getBlock().asItem() != oreItem) {
                    continue;
                }
                if (WorldSafety.isWithinHomeSafeZone(companion, neighbor) || WorldSafety.isRefinedBlock(state)) {
                    continue;
                }
                found.add(neighbor);
                frontier.add(neighbor);
            }
        }
        return found;
    }

    @Nullable
    private static BlockPos findAdjacentLava(ServerLevel level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            if (level.getFluidState(neighbor).is(FluidTags.LAVA)) {
                return neighbor;
            }
        }
        return null;
    }

    private static Direction readSignFacing(BlockState signState) {
        if (signState.hasProperty(WallSignBlock.FACING)) {
            return signState.getValue(WallSignBlock.FACING);
        }
        if (signState.hasProperty(StandingSignBlock.ROTATION)) {
            int rotation = signState.getValue(StandingSignBlock.ROTATION);
            return Direction.fromYRot(RotationSegment.convertToDegrees(rotation));
        }
        return Direction.NORTH;
    }

    private static int stepValue(int[] sliderIndices, int position, int[] steps, int fallback) {
        if (position >= sliderIndices.length) {
            return fallback;
        }
        int index = sliderIndices[position];
        if (index < 0 || index >= steps.length) {
            return fallback;
        }
        return steps[index];
    }
}
