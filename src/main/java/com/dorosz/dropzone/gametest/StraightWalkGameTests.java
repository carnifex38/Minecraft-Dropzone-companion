package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.pathfinding.ClearGround;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.ai.pathfinding.RailTracks;
import com.dorosz.dropzone.ai.pathfinding.StraightWalk;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class StraightWalkGameTests {
    private StraightWalkGameTests() {}

    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int FLOOR_Y = 1;
    private static final int WALK_Y = 2;
    private static final int PLANNING_TICK = 5;
    private static final String SWITCHED_OFF_BATCH = "straightWalkSwitchedOff";
    private static final double FARTHEST_FROM_THE_LINE_ON_OPEN_FLOOR = 0.1D;
    private static final double DEEPEST_CLIP_OF_THE_BLOCKS_BESIDE_A_FIRE = 0.25D;
    private static final double FARTHEST_OFF_THE_CENTRE_IN_THE_MIDDLE_OF_THE_BRIDGE = 0.1D;
    private static final double HIGHEST_STEP_THAT_IS_NO_JUMP = 0.05D;
    private static final int MOST_TICKS_ON_A_TRACK = 12;
    private static final int MOST_TRACK_BLOCKS_STOOD_ON = 2;
    private static final int MOST_TICKS_ON_THE_OLD_LINE_AFTER_A_SHOVE = 2;
    private static final int TICKS_FROM_A_FRESH_ROUTE_TO_THE_NEXT_SHOVE = 6;
    private static final int LATEST_SHOVE_INSIDE_THE_WAIT_THE_GAME_PUTS_BETWEEN_RECOMPUTES = 15;
    private static final double NEAR_ENOUGH_TO_HAVE_WALKED_UP_TO_A_SQUARE = 1.0D;
    private static final int HOLE_DUG_JUST_AHEAD = 2;
    private static final int HOLE_DUG_FARTHER_AHEAD = 5;
    private static final double OFF_THE_CENTRE_OF_ITS_ROW = 0.2D;
    private static final double DRIFT_THAT_KEEPS_ITS_BODY_ON_ITS_ROW = 0.15D;
    private static final double SHOVE_THAT_PUTS_ITS_BODY_OVER_THE_ROW_BESIDE = 0.35D;
    private static final int MOST_TICKS_OFF_ITS_LANE_AFTER_A_DRIFT = 5;
    private static final double SLACK_ON_THE_REACH = 0.5D;
    private static final double SHORTEST_LONG_AIM = StraightWalk.REACH - 2.0D;

    private static final class Watch {
        private boolean planned;
        private boolean walkedALane;
        private boolean walkedALaneLastTick;
        private boolean stoodOnTheGroundLastTick;
        private boolean reported;
        private int ticks;
        private int routesWalked;
        private Path latestRoute;

        private void report(String message, Object... measurements) {
            if (!this.reported) {
                this.reported = true;
                Dropzone.LOGGER.info("[dropzone-gametest] " + message, measurements);
            }
        }
    }

    private static void place(GameTestHelper helper, int x, int y, int z, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), state, PLACE_FLAGS);
    }

    private static void fill(GameTestHelper helper, int firstX, int lastX, int y, int firstZ, int lastZ, BlockState state) {
        for (int x = firstX; x <= lastX; x++) {
            for (int z = firstZ; z <= lastZ; z++) {
                place(helper, x, y, z, state);
            }
        }
    }

    private static void layFloor(GameTestHelper helper, int firstX, int lastX, int firstZ, int lastZ) {
        fill(helper, firstX, lastX, FLOOR_Y, firstZ, lastZ, Blocks.STONE.defaultBlockState());
    }

    private static CompanionEntity companionAt(GameTestHelper helper, int x, int y, int z) {
        return PathfindingTestCompanions.withNoGoalsButFloating(helper, new BlockPos(x, y, z));
    }

    private static CompanionPathNavigation navigationOf(CompanionEntity companion) {
        return (CompanionPathNavigation) companion.getNavigation();
    }

    private static double distanceFromTheLine(Vec3 spot, Vec3 from, Vec3 to) {
        double runX = to.x - from.x;
        double runZ = to.z - from.z;
        return Math.abs(runX * (spot.z - from.z) - runZ * (spot.x - from.x)) / Math.sqrt(runX * runX + runZ * runZ);
    }

    private static double depthInsideTheBlocksBeside(Vec3 spot, BlockPos fire) {
        double fromWest = spot.x - (fire.getX() - 1);
        double fromEast = fire.getX() + 2 - spot.x;
        double fromNorth = spot.z - (fire.getZ() - 1);
        double fromSouth = fire.getZ() + 2 - spot.z;
        return Math.min(Math.min(fromWest, fromEast), Math.min(fromNorth, fromSouth));
    }

    private static void walk(
            GameTestHelper helper, CompanionEntity companion, BlockPos target, Watch watch, Runnable eachTick, Runnable atTheEnd
    ) {
        helper.runAtTickTime(PLANNING_TICK, () -> {
            Path route = companion.getNavigation().createPath(target, 0);
            helper.assertTrue(route != null && route.canReach(), "no route was planned");
            companion.getNavigation().moveTo(route, 1.0D);
            watch.planned = true;
        });
        helper.onEachTick(() -> {
            boolean walkingALane = navigationOf(companion).isWalkingALane();
            boolean beganALaneOffTheGround = walkingALane && !watch.walkedALaneLastTick && !watch.stoodOnTheGroundLastTick;
            watch.walkedALaneLastTick = walkingALane;
            watch.stoodOnTheGroundLastTick = companion.onGround();
            if (!watch.planned) {
                return;
            }
            helper.assertTrue(!beganALaneOffTheGround, "the companion aimed past the next square of its route while off the ground");
            watch.ticks++;
            if (walkingALane) {
                watch.walkedALane = true;
            }
            Path route = companion.getNavigation().getPath();
            if (route != null && route != watch.latestRoute) {
                watch.latestRoute = route;
                watch.routesWalked++;
            }
            eachTick.run();
            if (companion.getNavigation().isDone() && !companion.blockPosition().equals(target)) {
                Path secondTry = companion.getNavigation().createPath(target, 0);
                if (secondTry != null) {
                    companion.getNavigation().moveTo(secondTry, 1.0D);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    companion.onGround() && companion.blockPosition().equals(target) && companion.getNavigation().isDone(),
                    "the companion never came to rest on the block it was sent to");
            atTheEnd.run();
        });
    }

    private static void assertRoutesWalked(GameTestHelper helper, Watch watch, int expected) {
        helper.assertTrue(watch.routesWalked == expected,
                "the companion walked " + watch.routesWalked + " routes where " + expected + " were expected");
    }

    @GameTest(template = "empty", batch = "straightWalkOpenFloor", timeoutTicks = 300)
    public static void aCompanionCrossesOpenFloorInOneStraightLine(GameTestHelper helper) {
        layFloor(helper, 2, 28, 2, 18);
        CompanionEntity companion = companionAt(helper, 4, WALK_Y, 5);
        BlockPos target = helper.absolutePos(new BlockPos(24, WALK_Y, 13));
        Vec3 from = companion.position();
        Vec3 to = Vec3.atBottomCenterOf(target);
        Watch watch = new Watch();
        double[] farthestFromTheLine = {0.0D};
        walk(helper, companion, target, watch,
                () -> farthestFromTheLine[0] = Math.max(farthestFromTheLine[0], distanceFromTheLine(companion.position(), from, to)),
                () -> {
                    watch.report("straight walk over open floor: {} ticks, farthest from the line {}",
                            watch.ticks, farthestFromTheLine[0]);
                    helper.assertTrue(watch.walkedALane, "the companion never aimed past the next square of its route");
                    helper.assertTrue(farthestFromTheLine[0] <= FARTHEST_FROM_THE_LINE_ON_OPEN_FLOOR,
                            "the companion strayed " + farthestFromTheLine[0] + " blocks from the straight line");
                    assertRoutesWalked(helper, watch, 1);
                });
    }

    @GameTest(template = "empty", batch = "straightWalkCampfire", timeoutTicks = 400)
    public static void aCompanionKeepsClearOfACampfireOnItsStraightLine(GameTestHelper helper) {
        layFloor(helper, 2, 27, 3, 13);
        BlockPos fire = helper.absolutePos(new BlockPos(14, WALK_Y, 8));
        place(helper, 14, WALK_Y, 8, Blocks.CAMPFIRE.defaultBlockState());
        CompanionEntity companion = companionAt(helper, 4, WALK_Y, 8);
        BlockPos target = helper.absolutePos(new BlockPos(24, WALK_Y, 8));
        Watch watch = new Watch();
        double[] deepestBesideTheFire = {0.0D};
        walk(helper, companion, target, watch,
                () -> {
                    deepestBesideTheFire[0] = Math.max(deepestBesideTheFire[0], depthInsideTheBlocksBeside(companion.position(), fire));
                    helper.assertTrue(deepestBesideTheFire[0] <= DEEPEST_CLIP_OF_THE_BLOCKS_BESIDE_A_FIRE,
                            "the companion went " + deepestBesideTheFire[0] + " blocks into the blocks beside the campfire");
                },
                () -> {
                    watch.report("straight walk past a campfire: {} ticks, deepest beside the fire {}",
                            watch.ticks, deepestBesideTheFire[0]);
                    helper.assertTrue(watch.walkedALane, "the companion never aimed past the next square of its route");
                    helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt on the way");
                    assertRoutesWalked(helper, watch, 1);
                });
    }

    @GameTest(template = "empty", batch = "straightWalkWallCorner", timeoutTicks = 300)
    public static void aCompanionRoundsTheEndOfAWall(GameTestHelper helper) {
        layFloor(helper, 2, 22, 3, 17);
        fill(helper, 2, 16, WALK_Y, 10, 10, Blocks.STONE.defaultBlockState());
        fill(helper, 2, 16, WALK_Y + 1, 10, 10, Blocks.STONE.defaultBlockState());
        CompanionEntity companion = companionAt(helper, 9, WALK_Y, 6);
        BlockPos target = helper.absolutePos(new BlockPos(9, WALK_Y, 14));
        Watch watch = new Watch();
        walk(helper, companion, target, watch,
                () -> { },
                () -> {
                    watch.report("straight walk round a wall end: {} ticks", watch.ticks);
                    helper.assertTrue(watch.walkedALane, "the companion never aimed past the next square of its route");
                    assertRoutesWalked(helper, watch, 1);
                });
    }

    @GameTest(template = "empty", batch = "straightWalkBridge", timeoutTicks = 400)
    public static void aCompanionWalksABridgeWithNoRailsSquareBySquare(GameTestHelper helper) {
        int deckY = 6;
        int walkY = deckY + 1;
        int bridgeZ = 9;
        layFloor(helper, 2, 26, 3, 15);
        fill(helper, 3, 9, deckY, 5, 13, Blocks.STONE.defaultBlockState());
        fill(helper, 18, 24, deckY, 5, 13, Blocks.STONE.defaultBlockState());
        fill(helper, 10, 17, deckY, bridgeZ, bridgeZ, Blocks.STONE.defaultBlockState());
        CompanionEntity companion = companionAt(helper, 5, walkY, 6);
        BlockPos target = helper.absolutePos(new BlockPos(22, walkY, 12));
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        double bridgeCentre = origin.getZ() + bridgeZ + 0.5D;
        double deckTop = origin.getY() + walkY;
        Watch watch = new Watch();
        double[] farthestOffTheCentreInTheMiddle = {0.0D};
        walk(helper, companion, target, watch,
                () -> {
                    int x = companion.blockPosition().getX() - origin.getX();
                    int z = companion.blockPosition().getZ() - origin.getZ();
                    boolean onTheBridge = x >= 10 && x <= 17;
                    boolean inTheMiddleOfTheBridge = x >= 11 && x <= 16;
                    boolean onARim = x == 3 || x == 9 || x == 18 || x == 24 || z == 5 || z == 13;
                    helper.assertTrue(companion.getY() >= deckTop - 0.5D, "the companion fell off the deck");
                    helper.assertTrue(!(onTheBridge || onARim) || !navigationOf(companion).isWalkingALane(),
                            "the companion aimed past the next square of its route beside the drop at " + x + "," + z);
                    helper.assertTrue(!onTheBridge || z == bridgeZ, "the companion's middle left the row of the bridge at " + x + "," + z);
                    if (inTheMiddleOfTheBridge) {
                        farthestOffTheCentreInTheMiddle[0] = Math.max(farthestOffTheCentreInTheMiddle[0], Math.abs(companion.getZ() - bridgeCentre));
                    }
                },
                () -> {
                    watch.report("straight walk over a bridge: {} ticks, farthest off its centre in the middle {}",
                            watch.ticks, farthestOffTheCentreInTheMiddle[0]);
                    helper.assertTrue(watch.walkedALane, "the companion never aimed past the next square of its route on the platforms");
                    helper.assertTrue(farthestOffTheCentreInTheMiddle[0] <= FARTHEST_OFF_THE_CENTRE_IN_THE_MIDDLE_OF_THE_BRIDGE,
                            "the companion strayed " + farthestOffTheCentreInTheMiddle[0] + " blocks off the centre in the middle of the bridge");
                    assertRoutesWalked(helper, watch, 1);
                });
    }

    @GameTest(template = "empty", batch = "straightWalkStep", timeoutTicks = 400)
    public static void aCompanionWalksStraightOnEachLevelAndTakesTheStepBetweenThem(GameTestHelper helper) {
        layFloor(helper, 2, 28, 2, 18);
        fill(helper, 16, 28, WALK_Y, 2, 18, Blocks.STONE.defaultBlockState());
        CompanionEntity companion = companionAt(helper, 4, WALK_Y, 4);
        BlockPos target = helper.absolutePos(new BlockPos(26, WALK_Y + 1, 15));
        int lowerLevel = helper.absolutePos(new BlockPos(0, WALK_Y, 0)).getY();
        int footOfTheStep = helper.absolutePos(new BlockPos(15, WALK_Y, 0)).getX();
        Watch watch = new Watch();
        boolean[] walkedALaneOnTheLowerLevel = {false};
        boolean[] walkedALaneOnTheUpperLevel = {false};
        walk(helper, companion, target, watch,
                () -> {
                    CompanionPathNavigation navigation = navigationOf(companion);
                    if (!navigation.isWalkingALane()) {
                        return;
                    }
                    int level = Mth.floor(companion.getY() + 0.5D);
                    int aimLevel = navigation.getPath().getNextNode().y;
                    helper.assertTrue(!companion.onGround() || aimLevel == level,
                            "the companion on level " + level + " aimed straight at a square on level " + aimLevel);
                    helper.assertTrue(level != lowerLevel || navigation.getPath().getNextNode().x != footOfTheStep,
                            "the companion aimed straight at the square at the foot of the step");
                    if (level == lowerLevel) {
                        walkedALaneOnTheLowerLevel[0] = true;
                    } else {
                        walkedALaneOnTheUpperLevel[0] = true;
                    }
                },
                () -> {
                    watch.report("straight walk over a step: {} ticks", watch.ticks);
                    helper.assertTrue(walkedALaneOnTheLowerLevel[0], "the companion never aimed past the next square on the lower level");
                    helper.assertTrue(walkedALaneOnTheUpperLevel[0], "the companion never aimed past the next square on the upper level");
                    assertRoutesWalked(helper, watch, 1);
                });
    }

    @GameTest(template = "empty", batch = "straightWalkRail", timeoutTicks = 400)
    public static void aCompanionCrossesATrackInAFieldWithoutWalkingAlongIt(GameTestHelper helper) {
        int trackX = 15;
        layFloor(helper, 2, 28, 2, 18);
        fill(helper, trackX, trackX, WALK_Y, 2, 18, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        CompanionEntity companion = companionAt(helper, 5, WALK_Y, 4);
        BlockPos target = helper.absolutePos(new BlockPos(25, WALK_Y, 15));
        ServerLevel level = helper.getLevel();
        int track = helper.absolutePos(new BlockPos(trackX, WALK_Y, 0)).getX();
        double floorTop = helper.absolutePos(new BlockPos(0, WALK_Y, 0)).getY();
        Watch watch = new Watch();
        int[] ticksOnTheTrack = {0};
        double[] highestStep = {0.0D};
        boolean[] walkedALaneBeforeTheTrack = {false};
        boolean[] walkedALaneAfterTheTrack = {false};
        Set<BlockPos> trackBlocksStoodOn = new HashSet<>();
        walk(helper, companion, target, watch,
                () -> {
                    highestStep[0] = Math.max(highestStep[0], companion.getY() - floorTop);
                    boolean walkingALane = navigationOf(companion).isWalkingALane();
                    if (RailTracks.isTrack(level, companion.blockPosition())) {
                        ticksOnTheTrack[0]++;
                        trackBlocksStoodOn.add(companion.blockPosition());
                        helper.assertTrue(!walkingALane, "the companion aimed past the next square of its route while on the track");
                    } else if (walkingALane && companion.blockPosition().getX() < track) {
                        walkedALaneBeforeTheTrack[0] = true;
                        helper.assertTrue(navigationOf(companion).getPath().getNextNode().x != track - 1,
                                "the companion aimed straight at the square right before the track");
                    } else if (walkingALane) {
                        walkedALaneAfterTheTrack[0] = true;
                    }
                },
                () -> {
                    watch.report("straight walk across a track: {} ticks, {} on the track over {} of its blocks",
                            watch.ticks, ticksOnTheTrack[0], trackBlocksStoodOn.size());
                    helper.assertTrue(walkedALaneBeforeTheTrack[0], "the companion never aimed past the next square before the track");
                    helper.assertTrue(walkedALaneAfterTheTrack[0], "the companion never aimed past the next square after the track");
                    helper.assertTrue(ticksOnTheTrack[0] <= MOST_TICKS_ON_A_TRACK,
                            "the companion spent " + ticksOnTheTrack[0] + " ticks on the track");
                    helper.assertTrue(trackBlocksStoodOn.size() <= MOST_TRACK_BLOCKS_STOOD_ON,
                            "the companion stood on " + trackBlocksStoodOn.size() + " blocks of the track");
                    helper.assertTrue(highestStep[0] <= HIGHEST_STEP_THAT_IS_NO_JUMP,
                            "the companion left the ground by " + highestStep[0] + " blocks");
                    assertRoutesWalked(helper, watch, 1);
                });
    }

    @BeforeBatch(batch = SWITCHED_OFF_BATCH)
    public static void switchStraightWalkingOff(ServerLevel level) {
        DebugSettings.setStraightWalkEnabled(false);
    }

    @AfterBatch(batch = SWITCHED_OFF_BATCH)
    public static void switchStraightWalkingBackOn(ServerLevel level) {
        DebugSettings.setStraightWalkEnabled(true);
    }

    @GameTest(template = "empty", batch = SWITCHED_OFF_BATCH, timeoutTicks = 300)
    public static void aCompanionWalksSquareBySquareWithStraightWalkingSwitchedOff(GameTestHelper helper) {
        helper.assertTrue(!DebugSettings.isStraightWalkEnabled(), "straight walking was not switched off for this test");
        layFloor(helper, 2, 28, 2, 18);
        CompanionEntity companion = companionAt(helper, 4, WALK_Y, 5);
        BlockPos target = helper.absolutePos(new BlockPos(24, WALK_Y, 13));
        Watch watch = new Watch();
        Path[] routeLastTick = {null};
        int[] nextSquareLastTick = {0};
        walk(helper, companion, target, watch,
                () -> {
                    CompanionPathNavigation navigation = navigationOf(companion);
                    helper.assertTrue(!navigation.isWalkingALane(), "the companion aimed past the next square of its route");
                    Path route = navigation.getPath();
                    if (route != null && route == routeLastTick[0]) {
                        helper.assertTrue(route.getNextNodeIndex() - nextSquareLastTick[0] <= 1,
                                "the route moved on by " + (route.getNextNodeIndex() - nextSquareLastTick[0]) + " squares in one tick");
                    }
                    routeLastTick[0] = route;
                    nextSquareLastTick[0] = route == null ? 0 : route.getNextNodeIndex();
                },
                () -> {
                    watch.report("square by square over open floor: {} ticks", watch.ticks);
                    assertRoutesWalked(helper, watch, 1);
                });
    }

    @GameTest(template = "empty", batch = "straightWalkShovedOffItsLevel", timeoutTicks = 400)
    public static void aCompanionShovedOffItsLevelPlansAFreshRouteAtOnce(GameTestHelper helper) {
        layFloor(helper, 2, 28, 2, 18);
        fill(helper, 2, 28, WALK_Y, 9, 18, Blocks.STONE.defaultBlockState());
        CompanionEntity companion = companionAt(helper, 4, WALK_Y + 1, 12);
        BlockPos target = helper.absolutePos(new BlockPos(26, WALK_Y + 1, 12));
        BlockPos ontoTheLowerLevel = helper.absolutePos(new BlockPos(12, WALK_Y, 5));
        BlockPos backOntoTheUpperLevel = helper.absolutePos(new BlockPos(12, WALK_Y + 1, 12));
        Watch watch = new Watch();
        Path[] routeBeforeTheShove = {null};
        int[] shoves = {0};
        int[] ticksOnTheOldRoute = {0};
        int[] ticksSinceAFreshRoute = {0};
        int[] secondShoveCameAfterTicks = {0};
        walk(helper, companion, target, watch,
                () -> {
                    CompanionPathNavigation navigation = navigationOf(companion);
                    if (routeBeforeTheShove[0] != null) {
                        if (navigation.getPath() != routeBeforeTheShove[0]) {
                            routeBeforeTheShove[0] = null;
                            ticksSinceAFreshRoute[0] = 0;
                            return;
                        }
                        ticksOnTheOldRoute[0]++;
                        helper.assertTrue(ticksOnTheOldRoute[0] <= MOST_TICKS_ON_THE_OLD_LINE_AFTER_A_SHOVE,
                                "the companion kept its old route for " + ticksOnTheOldRoute[0] + " ticks after shove " + shoves[0] + " off its level");
                        return;
                    }
                    ticksSinceAFreshRoute[0]++;
                    boolean firstShoveIsDue = shoves[0] == 0 && companion.getX() >= ontoTheLowerLevel.getX();
                    boolean secondShoveIsDue = shoves[0] == 1 && ticksSinceAFreshRoute[0] >= TICKS_FROM_A_FRESH_ROUTE_TO_THE_NEXT_SHOVE;
                    if (!(firstShoveIsDue || secondShoveIsDue) || !navigation.isWalkingALane()) {
                        return;
                    }
                    BlockPos shovedTo = shoves[0] == 0 ? ontoTheLowerLevel : backOntoTheUpperLevel;
                    if (shoves[0] == 1) {
                        secondShoveCameAfterTicks[0] = ticksSinceAFreshRoute[0];
                    }
                    shoves[0]++;
                    routeBeforeTheShove[0] = navigation.getPath();
                    ticksOnTheOldRoute[0] = 0;
                    companion.setPos(companion.getX(), shovedTo.getY(), shovedTo.getZ() + 0.5D);
                },
                () -> {
                    watch.report("straight walk shoved off its level twice: {} ticks, second shove {} ticks after the first fresh route",
                            watch.ticks, secondShoveCameAfterTicks[0]);
                    helper.assertTrue(shoves[0] == 2 && routeBeforeTheShove[0] == null, "the companion was not shoved off its level twice");
                    helper.assertTrue(secondShoveCameAfterTicks[0] <= LATEST_SHOVE_INSIDE_THE_WAIT_THE_GAME_PUTS_BETWEEN_RECOMPUTES,
                            "test setup: the second shove came " + secondShoveCameAfterTicks[0] + " ticks after the first fresh route, outside the wait the game puts between recomputes");
                    assertRoutesWalked(helper, watch, 3);
                });
    }

    @GameTest(template = "empty", batch = "straightWalkSpecialSquares", timeoutTicks = 400)
    public static void aCompanionWalksUpToEverySpecialSquareAndTheSquareBeforeIt(GameTestHelper helper) {
        int rowZ = 8;
        int[] squaresAlongTheRow = {3, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 18, 19, 20, 21, 22};
        int squareWithACost = 6;
        int[] squaresNeverSkipped = {1, 4, 5, 6, 9, 10, 11};
        layFloor(helper, 2, 26, 4, 12);
        CompanionEntity companion = companionAt(helper, squaresAlongTheRow[0], WALK_Y, rowZ);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        List<Node> squares = new ArrayList<>();
        for (int x : squaresAlongTheRow) {
            Node square = new Node(origin.getX() + x, origin.getY() + WALK_Y, origin.getZ() + rowZ);
            square.type = PathType.WALKABLE;
            squares.add(square);
        }
        squares.get(squareWithACost).costMalus = 4.0F;
        BlockPos target = squares.get(squares.size() - 1).asBlockPos();
        Path route = new Path(squares, target, true);
        double[] nearestEver = new double[squares.size()];
        Arrays.fill(nearestEver, Double.MAX_VALUE);
        boolean[] planned = {false};
        boolean[] walkedALane = {false};
        int[] ticks = {0};
        helper.runAtTickTime(PLANNING_TICK, () -> {
            helper.assertTrue(companion.getNavigation().moveTo(route, 1.0D), "the companion did not take the route it was handed");
            planned[0] = true;
        });
        helper.onEachTick(() -> {
            if (!planned[0]) {
                return;
            }
            ticks[0]++;
            CompanionPathNavigation navigation = navigationOf(companion);
            if (navigation.isWalkingALane()) {
                walkedALane[0] = true;
            }
            for (int index = 0; index < squares.size(); index++) {
                Node square = squares.get(index);
                nearestEver[index] = Math.min(nearestEver[index],
                        Math.hypot(square.x + 0.5D - companion.getX(), square.z + 0.5D - companion.getZ()));
            }
            Path walked = navigation.getPath();
            helper.assertTrue(walked == null || walked == route, "the navigation swapped the route it was handed for another");
            int next = walked == null ? squares.size() : walked.getNextNodeIndex();
            for (int index : squaresNeverSkipped) {
                helper.assertTrue(next <= index || nearestEver[index] <= NEAR_ENOUGH_TO_HAVE_WALKED_UP_TO_A_SQUARE,
                        "the companion went on past square " + index + " of its route from " + nearestEver[index] + " blocks away");
            }
        });
        boolean[] reported = {false};
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    companion.onGround() && companion.blockPosition().equals(target) && companion.getNavigation().isDone(),
                    "the companion never came to rest on the last square of its route");
            if (!reported[0]) {
                reported[0] = true;
                Dropzone.LOGGER.info("[dropzone-gametest] straight walk past special squares: {} ticks", ticks[0]);
            }
            helper.assertTrue(walkedALane[0], "the companion never aimed past the next square between the special ones");
        });
    }

    private static void walkPastAHoleDugAhead(GameTestHelper helper, int blocksAhead) {
        int deckY = 6;
        int walkY = deckY + 1;
        int rowZ = 9;
        layFloor(helper, 2, 26, 3, 15);
        fill(helper, 3, 25, deckY, 5, 13, Blocks.STONE.defaultBlockState());
        CompanionEntity companion = companionAt(helper, 4, walkY, rowZ);
        companion.setPos(companion.getX(), companion.getY(), companion.getZ() + OFF_THE_CENTRE_OF_ITS_ROW);
        BlockPos target = helper.absolutePos(new BlockPos(23, walkY, rowZ));
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        double deckTop = origin.getY() + walkY;
        Watch watch = new Watch();
        boolean[] dug = {false};
        walk(helper, companion, target, watch,
                () -> {
                    if (!dug[0] && navigationOf(companion).isWalkingALane()) {
                        dug[0] = true;
                        int hole = companion.blockPosition().getX() - origin.getX() + blocksAhead;
                        place(helper, hole, deckY, rowZ, Blocks.AIR.defaultBlockState());
                    }
                    helper.assertTrue(companion.getY() >= deckTop - 0.5D, "the companion fell into the hole dug ahead of it");
                },
                () -> {
                    watch.report("straight walk past a hole dug {} blocks ahead: {} ticks", blocksAhead, watch.ticks);
                    helper.assertTrue(dug[0], "no hole was dug ahead of the companion");
                    assertRoutesWalked(helper, watch, 2);
                });
    }

    @GameTest(template = "empty", batch = "straightWalkHoleJustAhead", timeoutTicks = 400)
    public static void aCompanionGoesRoundAHoleDugJustAheadOnItsStraightLine(GameTestHelper helper) {
        walkPastAHoleDugAhead(helper, HOLE_DUG_JUST_AHEAD);
    }

    @GameTest(template = "empty", batch = "straightWalkHoleFartherAhead", timeoutTicks = 400)
    public static void aCompanionGoesRoundAHoleDugFartherAheadOnItsStraightLine(GameTestHelper helper) {
        walkPastAHoleDugAhead(helper, HOLE_DUG_FARTHER_AHEAD);
    }

    private static void walkTheRowBesideTheEdgeRowOfADeck(
            GameTestHelper helper, double sidewaysTowardTheEdge, int routesExpected, boolean keepsItsLane
    ) {
        int deckY = 6;
        int walkY = deckY + 1;
        int rowZ = 6;
        layFloor(helper, 2, 26, 3, 15);
        fill(helper, 3, 25, deckY, 5, 13, Blocks.STONE.defaultBlockState());
        CompanionEntity companion = companionAt(helper, 4, walkY, rowZ);
        BlockPos target = helper.absolutePos(new BlockPos(23, walkY, rowZ));
        double deckTop = helper.absolutePos(BlockPos.ZERO).getY() + walkY;
        Watch watch = new Watch();
        boolean[] moved = {false};
        int[] ticksOffItsLaneAfterwards = {0};
        walk(helper, companion, target, watch,
                () -> {
                    boolean walkingALane = navigationOf(companion).isWalkingALane();
                    if (!moved[0] && walkingALane) {
                        moved[0] = true;
                        companion.setPos(companion.getX(), companion.getY(), companion.getZ() - sidewaysTowardTheEdge);
                    } else if (moved[0] && !walkingALane) {
                        ticksOffItsLaneAfterwards[0]++;
                    }
                    helper.assertTrue(companion.getY() >= deckTop - 0.5D, "the companion left the deck");
                },
                () -> {
                    watch.report("straight walk moved {} sideways beside an edge row: {} ticks, {} routes, {} ticks off its lane afterwards",
                            sidewaysTowardTheEdge, watch.ticks, watch.routesWalked, ticksOffItsLaneAfterwards[0]);
                    helper.assertTrue(moved[0], "the companion was never moved sideways");
                    assertRoutesWalked(helper, watch, routesExpected);
                    helper.assertTrue(!keepsItsLane || ticksOffItsLaneAfterwards[0] <= MOST_TICKS_OFF_ITS_LANE_AFTER_A_DRIFT,
                            "the companion walked " + ticksOffItsLaneAfterwards[0] + " ticks square by square after drifting on its row");
                });
    }

    @GameTest(template = "empty", batch = "straightWalkDriftBesideAnEdgeRow", timeoutTicks = 400)
    public static void aCompanionThatDriftsOnItsRowKeepsItsStraightLineWhileItsBodyIsOverClearGround(GameTestHelper helper) {
        walkTheRowBesideTheEdgeRowOfADeck(helper, DRIFT_THAT_KEEPS_ITS_BODY_ON_ITS_ROW, 1, true);
    }

    @GameTest(template = "empty", batch = "straightWalkShovedOverAnEdgeRow", timeoutTicks = 400)
    public static void aCompanionShovedUntilItsBodyIsOverGroundThatIsNotClearPlansAFreshRoute(GameTestHelper helper) {
        walkTheRowBesideTheEdgeRowOfADeck(helper, SHOVE_THAT_PUTS_ITS_BODY_OVER_THE_ROW_BESIDE, 2, false);
    }

    @GameTest(template = "empty", batch = "straightWalkShovedBesideAFire", timeoutTicks = 400)
    public static void aCompanionShovedOffItsLineDoesNotWalkThroughAFireOnItsNewLine(GameTestHelper helper) {
        layFloor(helper, 2, 28, 3, 15);
        BlockPos fire = helper.absolutePos(new BlockPos(16, WALK_Y, 11));
        place(helper, 16, WALK_Y, 11, Blocks.CAMPFIRE.defaultBlockState());
        CompanionEntity companion = companionAt(helper, 4, WALK_Y, 8);
        BlockPos target = helper.absolutePos(new BlockPos(26, WALK_Y, 8));
        BlockPos shovedTo = helper.absolutePos(new BlockPos(8, WALK_Y, 12));
        Watch watch = new Watch();
        boolean[] shoved = {false};
        double[] deepestBesideTheFire = {0.0D};
        walk(helper, companion, target, watch,
                () -> {
                    if (!shoved[0] && navigationOf(companion).isWalkingALane() && companion.getX() >= shovedTo.getX()) {
                        shoved[0] = true;
                        companion.setPos(shovedTo.getX() + 0.5D, companion.getY(), shovedTo.getZ() + 0.5D);
                    }
                    deepestBesideTheFire[0] = Math.max(deepestBesideTheFire[0], depthInsideTheBlocksBeside(companion.position(), fire));
                    helper.assertTrue(deepestBesideTheFire[0] <= DEEPEST_CLIP_OF_THE_BLOCKS_BESIDE_A_FIRE,
                            "the companion went " + deepestBesideTheFire[0] + " blocks into the blocks beside the campfire");
                },
                () -> {
                    watch.report("straight walk shoved off its line: {} ticks, deepest beside the fire {}",
                            watch.ticks, deepestBesideTheFire[0]);
                    helper.assertTrue(shoved[0], "the companion was never shoved off its line");
                    helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt on the way");
                    assertRoutesWalked(helper, watch, 1);
                });
    }

    @GameTest(template = "empty", batch = "straightWalkReach", timeoutTicks = 400)
    public static void aCompanionAimsNoFartherThanItsReach(GameTestHelper helper) {
        layFloor(helper, 1, 30, 3, 9);
        CompanionEntity companion = companionAt(helper, 2, WALK_Y, 6);
        BlockPos target = helper.absolutePos(new BlockPos(29, WALK_Y, 6));
        Watch watch = new Watch();
        double[] longestAim = {0.0D};
        walk(helper, companion, target, watch,
                () -> {
                    CompanionPathNavigation navigation = navigationOf(companion);
                    if (!navigation.isWalkingALane()) {
                        return;
                    }
                    Node aim = navigation.getPath().getNextNode();
                    double aimedFrom = Math.hypot(aim.x + 0.5D - companion.getX(), aim.z + 0.5D - companion.getZ());
                    longestAim[0] = Math.max(longestAim[0], aimedFrom);
                    helper.assertTrue(aimedFrom <= StraightWalk.REACH + SLACK_ON_THE_REACH,
                            "the companion aimed at a square " + aimedFrom + " blocks away");
                },
                () -> {
                    watch.report("straight walk reach: {} ticks, longest aim {}", watch.ticks, longestAim[0]);
                    helper.assertTrue(longestAim[0] >= SHORTEST_LONG_AIM,
                            "the companion never aimed farther than " + longestAim[0] + " blocks on a floor longer than its reach");
                    assertRoutesWalked(helper, watch, 1);
                });
    }

    private static final int PAD_Y = 3;
    private static final int PAD_WALK_Y = PAD_Y + 1;
    private static final int PAD_SPACING = 5;
    private static final int PADS_IN_A_ROW = 6;

    private static final class Pads {
        private final GameTestHelper helper;
        private final ClearGround ground;
        private int built;

        private Pads(GameTestHelper helper, ClearGround ground) {
            this.helper = helper;
            this.ground = ground;
        }

        private BlockPos build() {
            int x = 3 + this.built % PADS_IN_A_ROW * PAD_SPACING;
            int z = 3 + this.built / PADS_IN_A_ROW * PAD_SPACING;
            this.built++;
            fill(this.helper, x - 1, x + 1, PAD_Y, z - 1, z + 1, Blocks.STONE.defaultBlockState());
            return new BlockPos(x, PAD_WALK_Y, z);
        }

        private boolean isClear(BlockPos middle) {
            BlockPos cell = this.helper.absolutePos(middle);
            return this.ground.isClear(cell.getX(), cell.getY(), cell.getZ());
        }
    }

    private static void put(GameTestHelper helper, BlockPos spot, BlockState state) {
        place(helper, spot.getX(), spot.getY(), spot.getZ(), state);
    }

    @GameTest(template = "empty", batch = "straightWalkClearGround", timeoutTicks = 40)
    public static void clearGroundIsPlainLevelFloorAwayFromHazardsAndDeepDrops(GameTestHelper helper) {
        layFloor(helper, 1, 30, 1, 30);
        CompanionEntity companion = companionAt(helper, 1, WALK_Y, 30);
        ClearGround ground = new ClearGround(companion);
        Pads pads = new Pads(helper, ground);
        BlockState air = Blocks.AIR.defaultBlockState();

        BlockPos plain = pads.build();
        BlockPos carpeted = pads.build();
        put(helper, carpeted, Blocks.WHITE_CARPET.defaultBlockState());
        BlockPos lowCrystal = pads.build();
        put(helper, lowCrystal, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
        BlockPos besideAStepDown = pads.build();
        put(helper, besideAStepDown.east().below(), air);
        put(helper, besideAStepDown.east().below(2), Blocks.STONE.defaultBlockState());
        BlockPos twoFromAFire = pads.build();
        put(helper, twoFromAFire.east(2), Blocks.CAMPFIRE.defaultBlockState());
        BlockPos besideAStepDownOntoLeaves = pads.build();
        put(helper, besideAStepDownOntoLeaves.east().below(), air);
        put(helper, besideAStepDownOntoLeaves.east().below(2), Blocks.OAK_LEAVES.defaultBlockState());

        BlockPos pressurePlate = pads.build();
        put(helper, pressurePlate, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        BlockPos tripwire = pads.build();
        put(helper, tripwire, Blocks.TRIPWIRE.defaultBlockState());
        BlockPos openGate = pads.build();
        put(helper, openGate, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN, true));
        BlockPos shutGate = pads.build();
        put(helper, shutGate, Blocks.OAK_FENCE_GATE.defaultBlockState());
        BlockPos openDoor = pads.build();
        put(helper, openDoor, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, true));
        put(helper, openDoor.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, true).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos ladder = pads.build();
        put(helper, ladder, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        BlockPos twistingVines = pads.build();
        put(helper, twistingVines, Blocks.TWISTING_VINES.defaultBlockState());
        BlockPos vineAtTheHead = pads.build();
        put(helper, vineAtTheHead.above(), Blocks.VINE.defaultBlockState().setValue(VineBlock.NORTH, true));
        BlockPos blockAtTheHead = pads.build();
        put(helper, blockAtTheHead.above(), Blocks.STONE.defaultBlockState());
        BlockPos berryBushAtTheHead = pads.build();
        put(helper, berryBushAtTheHead.above(), Blocks.SWEET_BERRY_BUSH.defaultBlockState());
        BlockPos crystalAtTheHead = pads.build();
        put(helper, crystalAtTheHead.above(), Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.DOWN));
        BlockPos tallCrystal = pads.build();
        put(helper, tallCrystal, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.EAST));
        BlockPos track = pads.build();
        put(helper, track, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        BlockPos besideAFire = pads.build();
        put(helper, besideAFire.east(), Blocks.CAMPFIRE.defaultBlockState());
        BlockPos besideACactus = pads.build();
        put(helper, besideACactus.east(), Blocks.CACTUS.defaultBlockState());
        BlockPos noFloor = pads.build();
        put(helper, noFloor.below(), air);
        BlockPos besideADeepDrop = pads.build();
        put(helper, besideADeepDrop.east().below(), air);
        BlockPos besideADeepDropAtACorner = pads.build();
        put(helper, besideADeepDropAtACorner.east().north().below(), air);
        BlockPos besideAStepDownOntoMagma = pads.build();
        put(helper, besideAStepDownOntoMagma.east().below(), air);
        put(helper, besideAStepDownOntoMagma.east().below(2), Blocks.MAGMA_BLOCK.defaultBlockState());

        long tick = helper.getLevel().getGameTime();
        ground.startLooking(tick);
        helper.assertTrue(pads.isClear(plain), "plain floor is not clear ground");
        helper.assertTrue(pads.isClear(carpeted), "a carpet is not clear ground");
        helper.assertTrue(pads.isClear(lowCrystal), "a low crystal underfoot is not clear ground");
        helper.assertTrue(pads.isClear(besideAStepDown), "floor beside one step down is not clear ground");
        helper.assertTrue(pads.isClear(twoFromAFire), "floor two blocks from a campfire is not clear ground");
        helper.assertTrue(pads.isClear(besideAStepDownOntoLeaves), "floor beside one step down onto leaves is not clear ground");
        helper.assertTrue(!pads.isClear(pressurePlate), "a pressure plate is clear ground");
        helper.assertTrue(!pads.isClear(tripwire), "a tripwire is clear ground");
        helper.assertTrue(!pads.isClear(openGate), "an open fence gate is clear ground");
        helper.assertTrue(!pads.isClear(shutGate), "a shut fence gate is clear ground");
        helper.assertTrue(!pads.isClear(openDoor), "an open door is clear ground");
        helper.assertTrue(!pads.isClear(ladder), "a ladder is clear ground");
        helper.assertTrue(!pads.isClear(twistingVines), "twisting vines underfoot are clear ground");
        helper.assertTrue(!pads.isClear(vineAtTheHead), "a vine at head height is clear ground");
        helper.assertTrue(!pads.isClear(blockAtTheHead), "floor under a block at head height is clear ground");
        helper.assertTrue(!pads.isClear(berryBushAtTheHead), "floor under a berry bush at head height is clear ground");
        helper.assertTrue(!pads.isClear(crystalAtTheHead), "floor under a crystal at head height is clear ground");
        helper.assertTrue(!pads.isClear(tallCrystal), "a tall crystal underfoot is clear ground");
        helper.assertTrue(!pads.isClear(track), "a rail track is clear ground");
        helper.assertTrue(!pads.isClear(besideAFire), "floor beside a campfire is clear ground");
        helper.assertTrue(!pads.isClear(besideACactus), "floor beside a cactus is clear ground");
        helper.assertTrue(!pads.isClear(noFloor), "a block with no floor is clear ground");
        helper.assertTrue(!pads.isClear(besideADeepDrop), "floor beside a two-block drop is clear ground");
        helper.assertTrue(!pads.isClear(besideADeepDropAtACorner), "floor at the corner of a two-block drop is clear ground");
        helper.assertTrue(!pads.isClear(besideAStepDownOntoMagma), "floor beside one step down onto magma is clear ground");

        put(helper, plain.east(), Blocks.CAMPFIRE.defaultBlockState());
        helper.assertTrue(pads.isClear(plain), "the look in progress forgot the floor it had already judged");
        ground.stopLooking();
        ground.startLooking(tick + ClearGround.MEMORY_TICKS - 1);
        helper.assertTrue(pads.isClear(plain), "the floor was judged again before the memory ran out");
        ground.stopLooking();
        ground.startLooking(tick + ClearGround.MEMORY_TICKS);
        helper.assertTrue(!pads.isClear(plain), "the campfire lit beside the floor was not noticed once the memory ran out");
        ground.stopLooking();
        helper.succeed();
    }
}
