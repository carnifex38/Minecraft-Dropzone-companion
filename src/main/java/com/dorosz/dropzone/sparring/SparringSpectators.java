package com.dorosz.dropzone.sparring;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class SparringSpectators {
    static final int MOST_SPECTATORS = 24;
    private static final double CLOSEST_TWO_SPOTS_MAY_BE = 1.0D;
    static final double CALL_RADIUS = 24.0D;
    private static final double CALL_HEIGHT = 8.0D;
    private static final int GROUND_SEARCH_HEIGHT = 3;
    private static final float CHANCE_TO_CHEER_A_KNOCKDOWN = 0.6F;

    private final Set<UUID> watching = new LinkedHashSet<>();

    Set<UUID> watching() {
        return Set.copyOf(this.watching);
    }

    boolean includes(UUID companionId) {
        return this.watching.contains(companionId);
    }

    void invite(ServerLevel level, SparringBellBlockEntity bell) {
        this.dismiss(level);
        SparringSpectatorRule rule = bell.spectatorRule();
        if (!rule.callsAnyone()) {
            return;
        }
        BlockPos centre = bell.arenaCentre();
        SparringArena arena = bell.arena();
        Set<UUID> owners = bell.ownersOnTheBoard();
        Vec3 middle = Vec3.atBottomCenterOf(centre);
        AABB nearTheArena = new AABB(centre).inflate(CALL_RADIUS, CALL_HEIGHT, CALL_RADIUS);
        List<CompanionEntity> idle = new ArrayList<>(level.getEntities(ModEntityTypes.COMPANION.get(),
                companion -> rule.calls(
                        nearTheArena.contains(companion.position()),
                        mayWatch(companion, owners),
                        bell.isTheHomeBaseOf(companion),
                        isAbleToCome(companion, owners))));
        idle.sort(Comparator.<CompanionEntity>comparingDouble(companion -> companion.position().distanceToSqr(middle))
                .thenComparing(CompanionEntity::getUUID));
        if (idle.isEmpty()) {
            return;
        }
        Vec3 towardsTheNearest = idle.get(0).position().subtract(middle);
        List<Vec3> spots = standingSpots(level, centre, arena, Math.min(idle.size(), MOST_SPECTATORS),
                arena.alongTheOutlineTowards(towardsTheNearest.x, towardsTheNearest.z));
        for (CompanionEntity companion : idle) {
            if (this.watching.size() >= MOST_SPECTATORS || spots.isEmpty()) {
                break;
            }
            Vec3 nearest = null;
            for (Vec3 spot : spots) {
                if ((rule == SparringSpectatorRule.EVERYONE || companion.isWithinRestriction(BlockPos.containing(spot)))
                        && (nearest == null || companion.position().distanceToSqr(spot) < companion.position().distanceToSqr(nearest))) {
                    nearest = spot;
                }
            }
            if (nearest != null) {
                spots.remove(nearest);
                companion.sparring().watch(bell.getBlockPos(), nearest);
                this.watching.add(companion.getUUID());
            }
        }
    }

    void dismiss(ServerLevel level) {
        for (UUID companionId : this.watching) {
            if (level.getEntity(companionId) instanceof CompanionEntity companion) {
                companion.sparring().stopWatching();
            }
        }
        this.watching.clear();
    }

    void cheerAKnockdown(ServerLevel level, @Nullable CompanionEntity whoLandedTheBlow) {
        List<CompanionEntity> present = this.present(level);
        for (CompanionEntity spectator : present) {
            if (level.random.nextFloat() < CHANCE_TO_CHEER_A_KNOCKDOWN) {
                spectator.sparring().cheer();
            }
        }
        if (whoLandedTheBlow != null && !present.isEmpty()) {
            SparringDialogue.cheer(present.get(level.random.nextInt(present.size())), whoLandedTheBlow);
        }
    }

    void cheerTheWinners(ServerLevel level) {
        for (CompanionEntity spectator : this.present(level)) {
            spectator.sparring().cheer();
        }
    }

    private List<CompanionEntity> present(ServerLevel level) {
        List<CompanionEntity> present = new ArrayList<>();
        for (UUID companionId : this.watching) {
            if (level.getEntity(companionId) instanceof CompanionEntity companion && companion.isAlive() && companion.sparring().isWatching()) {
                present.add(companion);
            }
        }
        return present;
    }

    private static boolean isAbleToCome(CompanionEntity companion, Set<UUID> owners) {
        return companion.isAlive()
                && companion.isTame()
                && companion.getOwnerUUID() != null
                && owners.contains(companion.getOwnerUUID())
                && (companion.getMode() == CompanionMode.WANDER || companion.getMode() == CompanionMode.HOME)
                && !companion.sparring().isEnlisted()
                && !companion.isSleeping()
                && !companion.isAwayRecovering();
    }

    private static boolean mayWatch(CompanionEntity companion, Set<UUID> owners) {
        return isAbleToCome(companion, owners)
                && !companion.isWorkJobRunning()
                && !companion.isOnOrderedErrand()
                && companion.getTarget() == null;
    }

    private static List<Vec3> standingSpots(ServerLevel level, BlockPos centre, SparringArena arena, int spectators, double firstPlaceAlongTheOutline) {
        List<Vec3> spots = new ArrayList<>();
        for (SparringArena.CrowdPlace place : arena.crowdPlaces(spectators, firstPlaceAlongTheOutline)) {
            for (int row = place.row(); row < SparringArena.SPECTATOR_ROWS; row++) {
                Vec3 spot = standingSpot(level, centre, arena.spectatorSpot(row, place.alongTheOutline()));
                if (spot != null && isClearOf(spots, spot)) {
                    spots.add(spot);
                    break;
                }
            }
        }
        return spots;
    }

    @Nullable
    private static Vec3 standingSpot(ServerLevel level, BlockPos centre, SparringArena.Spot spot) {
        BlockPos column = BlockPos.containing(centre.getX() + 0.5D + spot.east(), centre.getY(), centre.getZ() + 0.5D + spot.south());
        for (int rise = GROUND_SEARCH_HEIGHT; rise >= -GROUND_SEARCH_HEIGHT; rise--) {
            BlockPos feet = column.above(rise);
            if (canStandAt(level, feet)) {
                return Vec3.atBottomCenterOf(feet);
            }
        }
        return null;
    }

    private static boolean isClearOf(List<Vec3> taken, Vec3 spot) {
        for (Vec3 other : taken) {
            if (other.distanceToSqr(spot) < CLOSEST_TWO_SPOTS_MAY_BE * CLOSEST_TWO_SPOTS_MAY_BE) {
                return false;
            }
        }
        return true;
    }

    private static boolean canStandAt(ServerLevel level, BlockPos feet) {
        BlockState floor = level.getBlockState(feet.below());
        return floor.isFaceSturdy(level, feet.below(), Direction.UP)
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && level.getFluidState(feet).isEmpty();
    }
}
