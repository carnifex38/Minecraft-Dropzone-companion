package com.dorosz.dropzone.gametest;

import java.util.List;

import com.dorosz.dropzone.ai.pathfinding.CompanionNodeEvaluator;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.ai.pathfinding.PathSearchBudget;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.dorosz.dropzone.Dropzone;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class WallCornerGameTests {
    private WallCornerGameTests() {}

    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int BASE_Y = 1;
    private static final int FLOOR_Y = 2;
    private static final int WALK_Y = 3;
    private static final int WALL_TOP_Y = WALK_Y + 3;
    private static final int ROOMS_X = 3;
    private static final int ROOMS_Z = 3;
    private static final int PLANNING_TICK = 5;
    private static final int TICKS_UNTIL_THE_GAME_GIVES_UP_ON_A_ROUTE = 140;

    private static final char WALL = '#';
    private static final char SOUTH_ROOM_FLOOR = ',';
    private static final String[] ROOMS_EACH_SIDE_OF_A_STEPPED_WALL = {
            "###################",
            "#.................#",
            "#.................#",
            "#.................#",
            "#####.............#",
            "#,,,,##...........#",
            "#,,,,,,##.........#",
            "#,,,,,,,,###.######",
            "#,,,,,,,,,,,,,,,,,#",
            "###################",
    };
    private static final int[] FAR_START = {3, 2};
    private static final int[] NOOK_NORTH_OF_THE_CORNER = {5, 4};
    private static final int[] PAST_THE_CORNER = {4, 5};
    private static final int[] BESIDE_THE_SQUARE_PAST_THE_CORNER = {5, 6};
    private static final int[] TWO_PAST_THE_CORNER = {3, 6};
    private static final int[] TARGET_IN_THE_SOUTH_ROOM = {2, 6};
    private static final int[] DOORWAY = {12, 7};

    private static final int[] TAKEOFF_POST = {5, 5};
    private static final int[] LANDING_POST = {7, 7};
    private static final int[] BESIDE_THE_TAKEOFF = {6, 5};
    private static final int[] BESIDE_THE_LANDING = {6, 7};

    private static void place(GameTestHelper helper, int x, int y, int z, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), state, PLACE_FLAGS);
    }

    private static void placeInTheRooms(GameTestHelper helper, int[] square, int y, BlockState state) {
        place(helper, ROOMS_X + square[0], y, ROOMS_Z + square[1], state);
    }

    private static BlockPos inTheRooms(GameTestHelper helper, int[] square, int y) {
        return helper.absolutePos(new BlockPos(ROOMS_X + square[0], y, ROOMS_Z + square[1]));
    }

    private static void buildTheRooms(GameTestHelper helper, int southRoomFloorY) {
        for (int z = 0; z < ROOMS_EACH_SIDE_OF_A_STEPPED_WALL.length; z++) {
            String row = ROOMS_EACH_SIDE_OF_A_STEPPED_WALL[z];
            for (int x = 0; x < row.length(); x++) {
                char mark = row.charAt(x);
                int top = mark == WALL ? WALL_TOP_Y : mark == SOUTH_ROOM_FLOOR ? southRoomFloorY : FLOOR_Y;
                for (int y = BASE_Y; y <= top; y++) {
                    place(helper, ROOMS_X + x, y, ROOMS_Z + z, mark == WALL ? Blocks.RED_NETHER_BRICKS.defaultBlockState() : Blocks.STONE.defaultBlockState());
                }
            }
        }
    }

    private static CompanionEntity companionInTheRooms(GameTestHelper helper, int[] square) {
        return PathfindingTestCompanions.withNoGoalsButFloating(helper, new BlockPos(ROOMS_X + square[0], WALK_Y, ROOMS_Z + square[1]));
    }

    private static Path planned(CompanionEntity companion, BlockPos target) {
        PathSearchBudget.reset();
        return companion.getNavigation().createPath(target, 0);
    }

    private static boolean hasNoCollision(GameTestHelper helper, int x, int y, int z) {
        BlockPos cell = new BlockPos(x, y, z);
        return helper.getLevel().getBlockState(cell).getCollisionShape(helper.getLevel(), cell).isEmpty();
    }

    private static void assertNoStepPassesTheCornerOfABlock(GameTestHelper helper, Path route) {
        for (int index = 1; index < route.getNodeCount(); index++) {
            Node from = route.getNode(index - 1);
            Node to = route.getNode(index);
            int stepX = Integer.signum(to.x - from.x);
            int stepZ = Integer.signum(to.z - from.z);
            if (stepX == 0 || stepZ == 0) {
                continue;
            }
            int headY = Math.max(from.y, to.y) + 1;
            for (int step = 0; step < Math.abs(to.x - from.x); step++) {
                int x = from.x + stepX * step;
                int z = from.z + stepZ * step;
                helper.assertTrue(hasNoCollision(helper, x + stepX, headY, z) && hasNoCollision(helper, x, headY, z + stepZ),
                        "the route goes from " + from.asBlockPos().toShortString() + " to " + to.asBlockPos().toShortString()
                                + " past the corner of a block its body cannot pass");
            }
        }
    }

    private static boolean goesThrough(Path route, BlockPos square) {
        for (int index = 0; index < route.getNodeCount(); index++) {
            if (route.getNode(index).asBlockPos().equals(square)) {
                return true;
            }
        }
        return false;
    }

    private static void assertTheRouteFromTheNookGoesThroughTheDoorway(GameTestHelper helper, int targetY) {
        CompanionEntity companion = companionInTheRooms(helper, NOOK_NORTH_OF_THE_CORNER);
        Path route = planned(companion, inTheRooms(helper, TARGET_IN_THE_SOUTH_ROOM, targetY));
        helper.assertTrue(route != null && route.canReach(), "no route was planned to the room on the far side of the wall");
        assertNoStepPassesTheCornerOfABlock(helper, route);
        helper.assertTrue(goesThrough(route, inTheRooms(helper, DOORWAY, WALK_Y)), "the route to the far side of the wall misses the doorway");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "wallCornerFire")
    public static void noRouteJumpsBetweenTwoWallBlocksTowardASquareBesideAFire(GameTestHelper helper) {
        buildTheRooms(helper, FLOOR_Y);
        placeInTheRooms(helper, BESIDE_THE_SQUARE_PAST_THE_CORNER, WALK_Y, Blocks.CAMPFIRE.defaultBlockState());
        assertTheRouteFromTheNookGoesThroughTheDoorway(helper, WALK_Y);
    }

    @GameTest(template = "empty", batch = "wallCornerMagma")
    public static void noRouteJumpsBetweenTwoWallBlocksTowardASquareBesideMagma(GameTestHelper helper) {
        buildTheRooms(helper, FLOOR_Y);
        placeInTheRooms(helper, BESIDE_THE_SQUARE_PAST_THE_CORNER, FLOOR_Y, Blocks.MAGMA_BLOCK.defaultBlockState());
        assertTheRouteFromTheNookGoesThroughTheDoorway(helper, WALK_Y);
    }

    @GameTest(template = "empty", batch = "wallCornerWater")
    public static void noRouteJumpsBetweenTwoWallBlocksTowardASquareBesideWater(GameTestHelper helper) {
        buildTheRooms(helper, FLOOR_Y);
        placeInTheRooms(helper, BESIDE_THE_SQUARE_PAST_THE_CORNER, FLOOR_Y, Blocks.WATER.defaultBlockState());
        assertTheRouteFromTheNookGoesThroughTheDoorway(helper, WALK_Y);
    }

    @GameTest(template = "empty", batch = "wallCornerLantern")
    public static void noRouteJumpsBetweenTwoWallBlocksOverALantern(GameTestHelper helper) {
        buildTheRooms(helper, FLOOR_Y);
        placeInTheRooms(helper, PAST_THE_CORNER, WALK_Y, Blocks.LANTERN.defaultBlockState());
        assertTheRouteFromTheNookGoesThroughTheDoorway(helper, WALK_Y);
    }

    @GameTest(template = "empty", batch = "wallCornerChest")
    public static void noRouteJumpsBetweenTwoWallBlocksOverAChest(GameTestHelper helper) {
        buildTheRooms(helper, FLOOR_Y);
        placeInTheRooms(helper, PAST_THE_CORNER, WALK_Y, Blocks.CHEST.defaultBlockState());
        assertTheRouteFromTheNookGoesThroughTheDoorway(helper, WALK_Y);
    }

    @GameTest(template = "empty", batch = "wallCornerLowerFloor")
    public static void noRouteJumpsBetweenTwoWallBlocksDownToALowerFloor(GameTestHelper helper) {
        buildTheRooms(helper, FLOOR_Y - 1);
        assertTheRouteFromTheNookGoesThroughTheDoorway(helper, WALK_Y - 1);
    }

    @GameTest(template = "empty", batch = "wallCornerWalk", timeoutTicks = 400)
    public static void aCompanionSentPastASteppedWallWalksRoundThroughItsDoorway(GameTestHelper helper) {
        buildTheRooms(helper, FLOOR_Y);
        placeInTheRooms(helper, BESIDE_THE_SQUARE_PAST_THE_CORNER, WALK_Y, Blocks.CAMPFIRE.defaultBlockState());
        CompanionEntity companion = companionInTheRooms(helper, FAR_START);
        CompanionPathNavigation navigation = (CompanionPathNavigation) companion.getNavigation();
        BlockPos target = inTheRooms(helper, TARGET_IN_THE_SOUTH_ROOM, WALK_Y);
        BlockPos doorway = inTheRooms(helper, DOORWAY, WALK_Y);
        int[] routes = {0};
        boolean[] jumped = {false};
        boolean[] stoodInTheDoorway = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() < PLANNING_TICK) {
                return;
            }
            jumped[0] |= navigation.isMidGapJump();
            stoodInTheDoorway[0] |= companion.blockPosition().equals(doorway);
            if (navigation.isDone() && !companion.blockPosition().equals(target)) {
                Path route = navigation.createPath(target, 0);
                if (route != null) {
                    routes[0]++;
                    navigation.moveTo(route, 1.0D);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(companion.onGround() && companion.blockPosition().equals(target),
                    "the companion never reached the room on the far side of the wall");
            helper.assertTrue(stoodInTheDoorway[0], "the companion reached the far side without going through the doorway");
            helper.assertTrue(!jumped[0], "the companion jumped on a walk that has nothing to jump over");
            helper.assertTrue(routes[0] == 1, "the companion needed " + routes[0] + " routes for one walk through the doorway");
        });
    }

    @GameTest(template = "empty", batch = "wallCornerNeverStarted", timeoutTicks = 200)
    public static void aJumpTheCompanionCannotStartIsRememberedAsFailed(GameTestHelper helper) {
        buildTheRooms(helper, FLOOR_Y);
        CompanionEntity companion = companionInTheRooms(helper, NOOK_NORTH_OF_THE_CORNER);
        CompanionPathNavigation navigation = (CompanionPathNavigation) companion.getNavigation();
        CompanionNodeEvaluator evaluator = (CompanionNodeEvaluator) navigation.getNodeEvaluator();
        BlockPos takeoff = inTheRooms(helper, NOOK_NORTH_OF_THE_CORNER, WALK_Y);
        BlockPos landing = inTheRooms(helper, TWO_PAST_THE_CORNER, WALK_Y);
        List<Node> nodes = List.of(
                new Node(takeoff.getX(), takeoff.getY(), takeoff.getZ()),
                new Node(landing.getX(), landing.getY(), landing.getZ()));
        boolean[] jumped = {false};
        helper.runAtTickTime(PLANNING_TICK, () -> {
            helper.assertTrue(!evaluator.failureTracker().isRecentlyFailed(takeoff, landing), "test setup: the jump is already remembered as failed");
            helper.assertTrue(navigation.moveTo(new Path(nodes, landing, true), 1.0D), "test setup: the companion did not take the route");
        });
        helper.onEachTick(() -> jumped[0] |= navigation.isMidGapJump());
        helper.runAtTickTime(PLANNING_TICK + TICKS_UNTIL_THE_GAME_GIVES_UP_ON_A_ROUTE, () -> {
            helper.assertTrue(!jumped[0], "test setup: the jump between the two wall blocks started after all");
            helper.assertTrue(navigation.isDone(), "the game never gave up on a route whose jump cannot start");
            helper.assertTrue(evaluator.failureTracker().isRecentlyFailed(takeoff, landing),
                    "a jump the companion could not start was not remembered as failed, so the next route would plan it again");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "wallCornerWalkGivenUp", timeoutTicks = 200)
    public static void aWalkingStepTheGameGivesUpOnIsNotRememberedAsAFailedJump(GameTestHelper helper) {
        buildTheRooms(helper, FLOOR_Y);
        CompanionEntity companion = companionInTheRooms(helper, NOOK_NORTH_OF_THE_CORNER);
        CompanionPathNavigation navigation = (CompanionPathNavigation) companion.getNavigation();
        CompanionNodeEvaluator evaluator = (CompanionNodeEvaluator) navigation.getNodeEvaluator();
        BlockPos nook = inTheRooms(helper, NOOK_NORTH_OF_THE_CORNER, WALK_Y);
        BlockPos pastTheCorner = inTheRooms(helper, PAST_THE_CORNER, WALK_Y);
        List<Node> nodes = List.of(
                new Node(nook.getX(), nook.getY(), nook.getZ()),
                new Node(pastTheCorner.getX(), pastTheCorner.getY(), pastTheCorner.getZ()));
        helper.runAtTickTime(PLANNING_TICK, () ->
                helper.assertTrue(navigation.moveTo(new Path(nodes, pastTheCorner, true), 1.0D), "test setup: the companion did not take the route"));
        helper.runAtTickTime(PLANNING_TICK + TICKS_UNTIL_THE_GAME_GIVES_UP_ON_A_ROUTE, () -> {
            helper.assertTrue(navigation.isDone(), "test setup: the game never gave up on a step between two wall blocks");
            helper.assertTrue(!companion.blockPosition().equals(pastTheCorner), "test setup: the companion squeezed between the two wall blocks");
            helper.assertTrue(!evaluator.failureTracker().isRecentlyFailed(nook, pastTheCorner),
                    "a walking step the game gave up on was remembered as a failed jump");
            helper.succeed();
        });
    }

    private static void raisePost(GameTestHelper helper, int[] square, int topY) {
        for (int y = 0; y <= topY; y++) {
            place(helper, square[0], y, square[1], Blocks.STONE.defaultBlockState());
        }
    }

    private static void assertABlockBesideTheJumpRulesItOut(GameTestHelper helper, int landingFeetY, int[] blockSquare, int blockY) {
        raisePost(helper, TAKEOFF_POST, WALK_Y - 1);
        raisePost(helper, LANDING_POST, landingFeetY - 1);
        CompanionEntity companion = PathfindingTestCompanions.withNoGoalsButFloating(helper, new BlockPos(TAKEOFF_POST[0], WALK_Y, TAKEOFF_POST[1]));
        BlockPos landing = helper.absolutePos(new BlockPos(LANDING_POST[0], landingFeetY, LANDING_POST[1]));
        Path open = planned(companion, landing);
        helper.assertTrue(open != null && open.canReach(), "control: with nothing beside it, the diagonal jump between the two posts is planned");
        place(helper, blockSquare[0], blockY, blockSquare[1], Blocks.STONE.defaultBlockState());
        Path crowded = planned(companion, landing);
        helper.assertTrue(crowded == null || !crowded.canReach(),
                "a diagonal jump was planned past the corner of a block the companion's body would hit");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "wallCornerBesideTheTakeoff")
    public static void noDiagonalJumpIsPlannedPastABlockAtFootLevelBesideTheTakeoff(GameTestHelper helper) {
        assertABlockBesideTheJumpRulesItOut(helper, WALK_Y, BESIDE_THE_TAKEOFF, WALK_Y);
    }

    @GameTest(template = "empty", batch = "wallCornerOverhang")
    public static void noDiagonalJumpIsPlannedUnderABlockAtHeadHeightBesideTheTakeoff(GameTestHelper helper) {
        assertABlockBesideTheJumpRulesItOut(helper, WALK_Y, BESIDE_THE_TAKEOFF, WALK_Y + 2);
    }

    @GameTest(template = "empty", batch = "wallCornerBesideTheLanding")
    public static void noDiagonalJumpIsPlannedPastABlockBesideTheLanding(GameTestHelper helper) {
        assertABlockBesideTheJumpRulesItOut(helper, WALK_Y, BESIDE_THE_LANDING, WALK_Y);
    }

    @GameTest(template = "empty", batch = "wallCornerBesideALowerLanding")
    public static void noDiagonalJumpIsPlannedDownPastABlockThatStandsBesideTheLowerLanding(GameTestHelper helper) {
        assertABlockBesideTheJumpRulesItOut(helper, WALK_Y - 1, BESIDE_THE_LANDING, WALK_Y - 1);
    }
}
