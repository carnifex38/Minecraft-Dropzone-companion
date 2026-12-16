package com.dorosz.dropzone.gametest;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionHomeWanderGoal;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class UndergroundBaseGameTests {
    private UndergroundBaseGameTests() {}

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final int VINE_PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int SAMPLED_WANDER_ATTEMPTS = 400;
    private static final int MINIMUM_SAMPLED_TARGETS = 100;

    private static BlockPos abs(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

    private static void fill(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        ServerLevel level = helper.getLevel();
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    level.setBlock(abs(helper, x, y, z), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static CompanionEntity tamedHomeCompanion(GameTestHelper helper, BlockPos homeRelative, BlockPos standRelative, int radius) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        companion.setUUID(UUID.randomUUID());
        companion.setTame(true, false);
        companion.setOwnerUUID(UUID.randomUUID());
        companion.setHomePos(helper.absolutePos(homeRelative), helper.getLevel().dimension());
        companion.setHomeRadius(radius);
        companion.setMode(CompanionMode.HOME);
        BlockPos stand = helper.absolutePos(standRelative);
        companion.setPos(stand.getX() + 0.5D, stand.getY(), stand.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static void placeOwnerBeside(GameTestHelper helper, CompanionEntity companion, BlockPos spotRelative) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos spot = helper.absolutePos(spotRelative);
        owner.setPos(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
        owner.setOnGround(true);
        companion.setOwnerUUID(owner.getUUID());
    }

    private static final int BASE_X0 = 20;
    private static final int BASE_X1 = 30;
    private static final int BASE_Z0 = 20;
    private static final int BASE_Z1 = 30;
    private static final BlockPos BASE_HOME = new BlockPos(25, 2, 25);
    private static final BlockPos BASE_OWNER_SPOT = new BlockPos(BASE_X0 + 1, 2, BASE_Z0 + 1);

    private static void buildBaseCutIntoRock(GameTestHelper helper, boolean tunnelToACaveAbove) {
        fill(helper, 0, -6, 0, 60, 26, 60, STONE);
        fill(helper, BASE_X0, 2, BASE_Z0, BASE_X1, 5, BASE_Z1, AIR);
        if (tunnelToACaveAbove) {
            fill(helper, 14, 10, 14, 48, 14, 36, AIR);
            for (int i = 0; i <= 17; i++) {
                int floorY = 1 + i / 2;
                fill(helper, 31 + i, floorY + 1, 24, 31 + i, floorY + 3, 26, AIR);
            }
        }
    }

    private record WanderSamples(int started, int outsideRadius, int notStandable, int acrossBarrier, int walkingAcrossBarrier, int walkingOnTheCompanionsSide) {}

    private static boolean standsOnSolidGroundWithRoomToStand(ServerLevel level, BlockPos target) {
        return !level.getBlockState(target).blocksMotion()
                && !level.getBlockState(target.above()).blocksMotion()
                && level.getBlockState(target.below()).blocksMotion();
    }

    private static WanderSamples sampleWanderStarts(GameTestHelper helper, CompanionEntity companion, int attempts, int barrierAbsoluteX) {
        ServerLevel level = helper.getLevel();
        BlockPos home = companion.getHomePos().orElseThrow();
        int radius = companion.getHomeRadius();
        companion.restrictTo(home, radius);
        CompanionHomeWanderGoal goal = new CompanionHomeWanderGoal(companion, 1.0D);
        int started = 0;
        int outside = 0;
        int notStandable = 0;
        int across = 0;
        int walkingAcross = 0;
        int walkingSameSide = 0;
        for (int i = 0; i < attempts; i++) {
            goal.trigger();
            if (!goal.canUse()) {
                continue;
            }
            goal.start();
            BlockPos target = companion.getNavigation().getTargetPos();
            boolean walking = !companion.getNavigation().isDone();
            companion.getNavigation().stop();
            if (target == null) {
                continue;
            }
            started++;
            if (Math.sqrt(home.distSqr(target)) > radius) {
                outside++;
            }
            if (!standsOnSolidGroundWithRoomToStand(level, target)) {
                notStandable++;
            }
            if (target.getX() > barrierAbsoluteX) {
                across++;
                if (walking) {
                    walkingAcross++;
                }
            } else if (walking) {
                walkingSameSide++;
            }
        }
        return new WanderSamples(started, outside, notStandable, across, walkingAcross, walkingSameSide);
    }

    private static String describe(WanderSamples samples) {
        return "started=" + samples.started() + " outsideHomeRadius=" + samples.outsideRadius() + " notStandable=" + samples.notStandable()
                + " acrossBarrier=" + samples.acrossBarrier() + " walkingAcrossBarrier=" + samples.walkingAcrossBarrier()
                + " walkingOnOwnSide=" + samples.walkingOnTheCompanionsSide();
    }

    @GameTest(template = "empty", batch = "undergroundWanderTunnel", timeoutTicks = 400)
    public static void aHomeCompanionInABaseCutIntoRockNeverPicksAWanderTargetOutsideItsHomeRadius(GameTestHelper helper) {
        buildBaseCutIntoRock(helper, true);
        CompanionEntity companion = tamedHomeCompanion(helper, BASE_HOME, BASE_HOME, 12);
        placeOwnerBeside(helper, companion, BASE_OWNER_SPOT);
        WanderSamples samples = sampleWanderStarts(helper, companion, SAMPLED_WANDER_ATTEMPTS, Integer.MAX_VALUE);
        helper.assertTrue(samples.started() >= MINIMUM_SAMPLED_TARGETS, "too few wander targets were picked to judge: " + describe(samples));
        helper.assertTrue(samples.outsideRadius() == 0, "wander targets outside the Home Radius: " + describe(samples));
        helper.assertTrue(samples.notStandable() == 0, "wander targets that are not a place to stand (lifted out of rock or in mid-air): " + describe(samples));
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "undergroundWanderSealed", timeoutTicks = 400)
    public static void aHomeCompanionInAnEnclosedRoomInRockOnlyPicksPlacesInsideTheRoom(GameTestHelper helper) {
        buildBaseCutIntoRock(helper, false);
        CompanionEntity companion = tamedHomeCompanion(helper, BASE_HOME, BASE_HOME, 12);
        placeOwnerBeside(helper, companion, BASE_OWNER_SPOT);
        WanderSamples samples = sampleWanderStarts(helper, companion, SAMPLED_WANDER_ATTEMPTS, Integer.MAX_VALUE);
        helper.assertTrue(samples.started() >= MINIMUM_SAMPLED_TARGETS, "too few wander targets were picked to judge: " + describe(samples));
        helper.assertTrue(samples.outsideRadius() == 0, "wander targets outside the Home Radius: " + describe(samples));
        helper.assertTrue(samples.notStandable() == 0, "wander targets that are not a place to stand (lifted out of rock or in mid-air): " + describe(samples));
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "undergroundWanderWall", timeoutTicks = 400)
    public static void aWanderWalkIsNotStartedTowardAPlaceBehindAWallSheCannotGetThrough(GameTestHelper helper) {
        fill(helper, 0, -6, 0, 40, 12, 40, STONE);
        fill(helper, 5, 2, 5, 35, 5, 25, AIR);
        fill(helper, 18, 2, 5, 18, 5, 25, STONE);
        BlockPos home = new BlockPos(12, 2, 15);
        CompanionEntity companion = tamedHomeCompanion(helper, home, home, 14);
        placeOwnerBeside(helper, companion, new BlockPos(7, 2, 7));
        int barrierAbsoluteX = abs(helper, 18, 0, 0).getX();
        WanderSamples samples = sampleWanderStarts(helper, companion, SAMPLED_WANDER_ATTEMPTS, barrierAbsoluteX);
        helper.assertTrue(samples.acrossBarrier() >= 20, "too few targets behind the wall to judge: " + describe(samples));
        helper.assertTrue(samples.walkingOnTheCompanionsSide() >= 20, "she should still walk to places she can reach: " + describe(samples));
        helper.assertTrue(samples.walkingAcrossBarrier() == 0, "walks started toward places behind the wall: " + describe(samples));
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "undergroundReturn", timeoutTicks = 2400)
    public static void aHomeCompanionOutsideItsHomeRadiusWalksBackInAtOnceAndStaysInside(GameTestHelper helper) {
        fill(helper, 0, -6, 0, 32, 12, 24, STONE);
        fill(helper, 4, 2, 4, 14, 5, 14, AIR);
        fill(helper, 15, 2, 8, 30, 4, 10, AIR);
        BlockPos roomHome = new BlockPos(9, 2, 9);
        CompanionEntity companion = tamedHomeCompanion(helper, roomHome, new BlockPos(28, 2, 9), 8);
        placeOwnerBeside(helper, companion, new BlockPos(5, 2, 5));
        BlockPos home = helper.absolutePos(roomHome);
        double radius = companion.getHomeRadius();
        helper.assertTrue(Math.sqrt(companion.blockPosition().distSqr(home)) > radius, "the test needs her to start outside the Home Radius");
        companion.restrictTo(home, companion.getHomeRadius());
        helper.assertTrue(new CompanionHomeWanderGoal(companion, 1.0D).canUse(), "outside the Home Radius the wander goal should start without waiting for its random interval");
        int[] ticksOutsideAfterReturn = {0};
        double[] farthestAfterReturn = {0.0D};
        helper.onEachTick(() -> {
            if (helper.getTick() < 600) {
                return;
            }
            double distance = companion.position().distanceTo(Vec3.atBottomCenterOf(home));
            farthestAfterReturn[0] = Math.max(farthestAfterReturn[0], distance);
            if (distance > radius + 1.0D) {
                ticksOutsideAfterReturn[0]++;
            }
        });
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAtTickTime(2000, () -> {
            helper.assertTrue(ticksOutsideAfterReturn[0] == 0, "after tick 600 she spent " + ticksOutsideAfterReturn[0]
                    + " ticks beyond the Home Radius plus one block, farthest " + String.format("%.1f", farthestAfterReturn[0]) + " of " + radius);
            helper.succeed();
        });
    }

    private enum VineStyle { UP_ONLY, HANGING_WITH_SIDE_FACE, WALL_ATTACHED, CAVE_VINES }

    private static BlockState vineCell(VineStyle style, int index, int length) {
        return switch (style) {
            case UP_ONLY -> Blocks.VINE.defaultBlockState().setValue(VineBlock.UP, true);
            case HANGING_WITH_SIDE_FACE -> {
                BlockState state = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(Direction.NORTH), true);
                yield index == 0 ? state.setValue(VineBlock.UP, true) : state;
            }
            case WALL_ATTACHED -> Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(Direction.NORTH), true);
            case CAVE_VINES -> index == length - 1 ? Blocks.CAVE_VINES.defaultBlockState() : Blocks.CAVE_VINES_PLANT.defaultBlockState();
        };
    }

    private static void climbAVineToItsTop(GameTestHelper helper, VineStyle style, int vineZ) {
        fill(helper, 0, -6, 0, 30, 10, 8, STONE);
        fill(helper, 1, 2, 2, 28, 6, 4, AIR);
        int length = 5;
        for (int y = 6; y >= 2; y--) {
            helper.getLevel().setBlock(abs(helper, 10, y, vineZ), vineCell(style, 6 - y, length), VINE_PLACE_FLAGS);
        }
        CompanionEntity companion = tamedHomeCompanion(helper, new BlockPos(4, 2, 3), new BlockPos(4, 2, 3), 12);
        companion.goalSelector.removeAllGoals(goal -> true);
        companion.targetSelector.removeAllGoals(goal -> true);
        BlockPos top = abs(helper, 10, 5, vineZ);
        boolean[] arrived = {false};
        helper.onEachTick(() -> {
            if (companion.blockPosition().distSqr(top) <= 2.0D) {
                arrived[0] = true;
                return;
            }
            if (companion.getNavigation().isDone()) {
                Path path = companion.getNavigation().createPath(top, 0);
                if (path != null) {
                    companion.getNavigation().moveTo(path, 1.0D);
                }
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(arrived[0], "she never climbed the " + style + " vine to " + top.subtract(helper.absolutePos(BlockPos.ZERO))
                + ", she is at " + companion.position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)))));
    }

    @GameTest(template = "empty", batch = "undergroundVineHanging", timeoutTicks = 400)
    public static void aCompanionClimbsAHangingVineWithNoWallBehindIt(GameTestHelper helper) {
        climbAVineToItsTop(helper, VineStyle.HANGING_WITH_SIDE_FACE, 3);
    }

    @GameTest(template = "empty", batch = "undergroundVineUp", timeoutTicks = 400)
    public static void aCompanionClimbsAVineHangingFromTheCeilingByItsUpFaceOnly(GameTestHelper helper) {
        climbAVineToItsTop(helper, VineStyle.UP_ONLY, 3);
    }

    @GameTest(template = "empty", batch = "undergroundVineCave", timeoutTicks = 400)
    public static void aCompanionClimbsCaveVinesHangingFromTheCeiling(GameTestHelper helper) {
        climbAVineToItsTop(helper, VineStyle.CAVE_VINES, 3);
    }

    @GameTest(template = "empty", batch = "undergroundVineWall", timeoutTicks = 400)
    public static void aCompanionStillClimbsAVineAttachedToAWall(GameTestHelper helper) {
        climbAVineToItsTop(helper, VineStyle.WALL_ATTACHED, 2);
    }

    @GameTest(template = "empty", batch = "undergroundVineFollow", timeoutTicks = 600)
    public static void aFollowingCompanionClimbsAHangingVineToItsOwnerStandingOnALedge(GameTestHelper helper) {
        fill(helper, 0, -2, 0, 40, 14, 24, STONE);
        fill(helper, 2, 2, 11, 38, 11, 13, AIR);
        fill(helper, 18, 2, 11, 24, 5, 13, STONE);
        fill(helper, 17, 5, 12, 17, 5, 12, STONE);
        int length = 10;
        for (int y = 11; y >= 2; y--) {
            helper.getLevel().setBlock(abs(helper, 16, y, 12), vineCell(VineStyle.CAVE_VINES, 11 - y, length), VINE_PLACE_FLAGS);
        }
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ledge = abs(helper, 22, 6, 12);
        owner.setPos(ledge.getX() + 0.5D, ledge.getY(), ledge.getZ() + 0.5D);
        owner.setOnGround(true);
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        companion.setMode(CompanionMode.FOLLOW);
        BlockPos start = abs(helper, 12, 2, 12);
        companion.setPos(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.succeedWhen(() -> helper.assertTrue(companion.getY() > ledge.getY() - 0.5D && companion.distanceTo(owner) < 4.0D,
                "she never climbed the hanging cave vine to her owner on the ledge, she is at " + companion.position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)))));
    }
}
