package com.dorosz.dropzone.ai.formation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.CompanionRegistry;
import com.dorosz.dropzone.homebase.HomePositioning;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

public final class FormationResolver {
    private FormationResolver() {}

    private static final int GROUP_REFRESH_INTERVAL_TICKS = 5;
    private static final int SPREAD_DWELL_TICKS = 20;
    private static final int MAX_AIRBORNE_TICKS = 10;
    private static final int[] STEP_OFFSETS = {0, 1, -1};
    private static final int[][] NEIGHBOUR_OFFSETS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    private static final class OwnerState {
        private final OwnerTrail trail = new OwnerTrail();
        private long groupTick = Long.MIN_VALUE;
        private Map<UUID, BlockPos> targets = Map.of();
        private boolean singleFile;
        private long lastUnsafeTick = Long.MIN_VALUE;
    }

    private static final Map<UUID, OwnerState> STATES = new HashMap<>();

    public static void recordOwnerStep(ServerPlayer owner) {
        STATES.computeIfAbsent(owner.getUUID(), ignored -> new OwnerState()).trail.record(owner);
    }

    public static Optional<BlockPos> targetFor(CompanionEntity companion, LivingEntity owner) {
        if (!(owner.level() instanceof ServerLevel level)) {
            return Optional.empty();
        }
        OwnerState state = STATES.get(owner.getUUID());
        if (state == null) {
            return Optional.empty();
        }
        if (owner.isInWaterOrBubble() || owner.isInLava() || state.trail.airborneTicks() > MAX_AIRBORNE_TICKS) {
            return Optional.empty();
        }
        long tick = level.getGameTime();
        if (state.groupTick == Long.MIN_VALUE || tick - state.groupTick >= GROUP_REFRESH_INTERVAL_TICKS) {
            refreshGroup(level, state, owner, tick);
        }
        return Optional.ofNullable(state.targets.get(companion.getUUID()));
    }

    public static boolean isOwnerMoving(LivingEntity owner) {
        OwnerState state = STATES.get(owner.getUUID());
        return state != null && state.trail.isMoving(owner.level().getGameTime());
    }

    public static Map<UUID, FormationSlot> currentSlots(ServerPlayer owner) {
        return FormationLayout.assign(membersOf(collectFollowers(owner.serverLevel().getServer(), owner)));
    }

    public static boolean isSingleFile(UUID ownerId) {
        OwnerState state = STATES.get(ownerId);
        return state != null && state.singleFile;
    }

    public static void forget(UUID ownerId) {
        STATES.remove(ownerId);
    }

    public static void clearAll() {
        STATES.clear();
    }

    private static void refreshGroup(ServerLevel level, OwnerState state, LivingEntity owner, long tick) {
        state.groupTick = tick;
        Map<UUID, CompanionEntity> followers = collectFollowers(level.getServer(), owner);
        Map<UUID, FormationSlot> slots = FormationLayout.assign(membersOf(followers));
        List<UUID> lineOrder = FormationLayout.lineOrder(slots);
        BlockPos anchor = state.trail.anchor().orElse(owner.blockPosition());
        FormationGeometry.Heading heading = state.trail.heading()
                .orElseGet(() -> FormationGeometry.Heading.fromYaw(owner.getYRot()));

        Map<UUID, BlockPos> spread = new HashMap<>();
        Set<Long> claimedCells = new HashSet<>();
        boolean allSafe = true;
        for (UUID companionId : lineOrder) {
            Optional<BlockPos> target = spreadTarget(level, followers.get(companionId), anchor, heading,
                    slots.get(companionId), claimedCells);
            if (target.isPresent()) {
                spread.put(companionId, target.get());
                claimedCells.add(cellKey(target.get().getX(), target.get().getZ()));
            } else {
                allSafe = false;
            }
        }

        if (!allSafe) {
            state.lastUnsafeTick = tick;
            if (!state.singleFile && DebugSettings.hasPathDebugViewers()) {
                Dropzone.LOGGER.info("[dropzone-formation] owner {} formation collapsed to single file", owner.getUUID());
            }
            state.singleFile = true;
        } else if (state.singleFile && tick - state.lastUnsafeTick >= SPREAD_DWELL_TICKS) {
            state.singleFile = false;
            if (DebugSettings.hasPathDebugViewers()) {
                Dropzone.LOGGER.info("[dropzone-formation] owner {} formation spread back out", owner.getUUID());
            }
        }
        state.targets = state.singleFile ? lineTargets(level, followers, lineOrder, state.trail) : spread;
    }

    public static boolean isFollowing(CompanionEntity companion, LivingEntity owner) {
        return companion.isAlive()
                && companion.getMode() == CompanionMode.FOLLOW
                && companion.level() == owner.level()
                && !companion.unableToMoveToOwner();
    }

    private static Map<UUID, CompanionEntity> collectFollowers(MinecraftServer server, LivingEntity owner) {
        Map<UUID, CompanionEntity> followers = new HashMap<>();
        for (UUID companionId : CompanionRegistry.ownedBy(server, owner.getUUID()).keySet()) {
            CompanionEntity companion = CompanionRegistry.tryGetLoaded(server, companionId);
            if (companion != null && isFollowing(companion, owner)) {
                followers.put(companionId, companion);
            }
        }
        return followers;
    }

    private static List<FormationLayout.Member> membersOf(Map<UUID, CompanionEntity> followers) {
        List<FormationLayout.Member> members = new ArrayList<>();
        followers.forEach((companionId, companion) -> members.add(new FormationLayout.Member(companionId, companion.getManualFormationSlot())));
        return members;
    }

    private static Optional<BlockPos> spreadTarget(ServerLevel level, CompanionEntity companion, BlockPos anchor,
                                                   FormationGeometry.Heading heading, FormationSlot slot, Set<Long> claimedCells) {
        FormationGeometry.Offset offset = heading.offsetFor(slot);
        double exactX = anchor.getX() + 0.5D + offset.x();
        double exactZ = anchor.getZ() + 0.5D + offset.z();
        int cellX = Mth.floor(exactX);
        int cellZ = Mth.floor(exactZ);
        if (claimedCells.contains(cellKey(cellX, cellZ))) {
            int bestX = cellX;
            int bestZ = cellZ;
            double bestDistSqr = Double.MAX_VALUE;
            for (int[] neighbour : NEIGHBOUR_OFFSETS) {
                int candidateX = cellX + neighbour[0];
                int candidateZ = cellZ + neighbour[1];
                if (claimedCells.contains(cellKey(candidateX, candidateZ))) {
                    continue;
                }
                double dx = candidateX + 0.5D - exactX;
                double dz = candidateZ + 0.5D - exactZ;
                double distSqr = dx * dx + dz * dz;
                if (distSqr < bestDistSqr) {
                    bestDistSqr = distSqr;
                    bestX = candidateX;
                    bestZ = candidateZ;
                }
            }
            if (bestDistSqr == Double.MAX_VALUE) {
                return Optional.empty();
            }
            cellX = bestX;
            cellZ = bestZ;
        }
        if (!walkIsClear(level, companion, anchor, cellX, cellZ)) {
            return Optional.empty();
        }
        return findStandable(level, companion, new BlockPos(cellX, anchor.getY(), cellZ));
    }

    private static boolean walkIsClear(ServerLevel level, CompanionEntity companion, BlockPos anchor, int cellX, int cellZ) {
        int dx = cellX - anchor.getX();
        int dz = cellZ - anchor.getZ();
        if (Math.max(Math.abs(dx), Math.abs(dz)) < 2) {
            return true;
        }
        int midX = Mth.floor(anchor.getX() + 0.5D + dx / 2.0D);
        int midZ = Mth.floor(anchor.getZ() + 0.5D + dz / 2.0D);
        return findStandable(level, companion, new BlockPos(midX, anchor.getY(), midZ)).isPresent();
    }

    private static Map<UUID, BlockPos> lineTargets(ServerLevel level, Map<UUID, CompanionEntity> followers,
                                                   List<UUID> lineOrder, OwnerTrail trail) {
        Map<UUID, BlockPos> targets = new HashMap<>();
        List<BlockPos> crumbs = trail.crumbsBehind(OwnerTrail.CAPACITY);
        int crumbIndex = 0;
        BlockPos lastAssigned = null;
        for (UUID companionId : lineOrder) {
            CompanionEntity companion = followers.get(companionId);
            BlockPos target = null;
            while (target == null && crumbIndex < crumbs.size()) {
                target = findStandable(level, companion, crumbs.get(crumbIndex++)).orElse(null);
            }
            if (target == null) {
                target = lastAssigned;
            }
            if (target != null) {
                targets.put(companionId, target);
                lastAssigned = target;
            }
        }
        return targets;
    }

    private static Optional<BlockPos> findStandable(ServerLevel level, CompanionEntity companion, BlockPos base) {
        for (int dy : STEP_OFFSETS) {
            BlockPos candidate = base.offset(0, dy, 0);
            if (HomePositioning.isSafeStandingPos(level, companion, candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private static long cellKey(int x, int z) {
        return BlockPos.asLong(x, 0, z);
    }
}
