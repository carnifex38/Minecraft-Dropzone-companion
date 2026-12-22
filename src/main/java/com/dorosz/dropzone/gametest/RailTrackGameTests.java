package com.dorosz.dropzone.gametest;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionHomeWanderGoal;
import com.dorosz.dropzone.ai.pathfinding.RailTracks;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.homebase.StandingSpots;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class RailTrackGameTests {
    private RailTrackGameTests() {}

    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int FLOOR_Y = 1;
    private static final int WALK_Y = 2;
    private static final int FIRST_X = 2;
    private static final int LAST_X = 12;
    private static final int FIRST_Z = 1;
    private static final int LAST_Z = 13;
    private static final int MIDDLE_Z = 7;
    private static final int TRACK_X = 7;
    private static final double HIGHEST_STEP_THAT_IS_NO_JUMP = 0.05D;
    private static final int WANDER_HOME_RADIUS = 5;
    private static final int WANDER_ATTEMPTS = 80;
    private static final int FEWEST_WANDER_WALKS = 10;
    private static final int SPACING_OF_THE_SPOTS_OFF_THE_TRACK = 3;

    private static final BlockState TRACK_ALONG_Z = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH);
    private static final BlockState TRACK_ALONG_X = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST);

    private static void layFloor(GameTestHelper helper, int firstX, int lastX, int firstZ, int lastZ) {
        for (int x = firstX; x <= lastX; x++) {
            for (int z = firstZ; z <= lastZ; z++) {
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, FLOOR_Y, z)), Blocks.STONE.defaultBlockState(), PLACE_FLAGS);
            }
        }
    }

    private static void place(GameTestHelper helper, int x, int y, int z, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), state, PLACE_FLAGS);
    }

    private static void layFloorWithATrackAcrossIt(GameTestHelper helper) {
        layFloor(helper, FIRST_X, LAST_X, FIRST_Z, LAST_Z);
        for (int z = FIRST_Z; z <= LAST_Z; z++) {
            place(helper, TRACK_X, WALK_Y, z, TRACK_ALONG_Z);
        }
    }

    private static CompanionEntity companionAt(GameTestHelper helper, BlockPos spot) {
        return PathfindingTestCompanions.withNoGoalsButFloating(helper, spot);
    }

    private static int stepsOnATrack(ServerLevel level, Path route) {
        int steps = 0;
        for (int index = 0; index < route.getNodeCount(); index++) {
            if (RailTracks.isTrack(level, route.getNodePos(index))) {
                steps++;
            }
        }
        return steps;
    }

    private static int longestStep(Path route) {
        int longest = 0;
        for (int index = 1; index < route.getNodeCount(); index++) {
            BlockPos from = route.getNodePos(index - 1);
            BlockPos to = route.getNodePos(index);
            longest = Math.max(longest, Math.max(Math.abs(to.getX() - from.getX()), Math.abs(to.getZ() - from.getZ())));
        }
        return longest;
    }

    private static String describe(GameTestHelper helper, Path route) {
        if (route == null) {
            return "no path";
        }
        StringBuilder nodes = new StringBuilder();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (int index = 0; index < route.getNodeCount(); index++) {
            BlockPos node = route.getNodePos(index).subtract(origin);
            nodes.append(' ').append(node.getX()).append(',').append(node.getY()).append(',').append(node.getZ());
        }
        return nodes + (route.canReach() ? " (reaches)" : " (falls short)");
    }

    private static void walkTheRouteOnFoot(GameTestHelper helper, CompanionEntity companion, BlockPos target, int stepsExpectedOnATrack, String way) {
        ServerLevel level = helper.getLevel();
        boolean[] planned = {false};
        double[] highestStep = {0.0D};
        double floorHeight = helper.absolutePos(new BlockPos(0, WALK_Y, 0)).getY();
        helper.runAtTickTime(5, () -> {
            Path route = companion.getNavigation().createPath(target, 0);
            helper.assertTrue(route != null && route.canReach(), "no way " + way + " was planned: " + describe(helper, route));
            helper.assertTrue(longestStep(route) == 1, "the way " + way + " has a jump in it: " + describe(helper, route));
            helper.assertTrue(stepsOnATrack(level, route) == stepsExpectedOnATrack,
                    "the way " + way + " has " + stepsOnATrack(level, route) + " steps on a track instead of " + stepsExpectedOnATrack + ": " + describe(helper, route));
            companion.getNavigation().moveTo(route, 1.0D);
            planned[0] = true;
        });
        helper.onEachTick(() -> {
            highestStep[0] = Math.max(highestStep[0], companion.getY() - floorHeight);
            if (planned[0] && companion.getNavigation().isDone()) {
                Path route = companion.getNavigation().createPath(target, 0);
                if (route != null) {
                    companion.getNavigation().moveTo(route, 1.0D);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(companion.onGround() && companion.blockPosition().equals(target), "the companion never arrived " + way);
            helper.assertTrue(highestStep[0] <= HIGHEST_STEP_THAT_IS_NO_JUMP, "the companion left the ground by " + highestStep[0] + " blocks on the way " + way);
        });
    }

    @GameTest(template = "empty", batch = "railTrackAcross", timeoutTicks = 300)
    public static void aCompanionWalksAcrossATrackWithoutJumpingIt(GameTestHelper helper) {
        layFloorWithATrackAcrossIt(helper);
        CompanionEntity companion = companionAt(helper, new BlockPos(TRACK_X - 3, WALK_Y, MIDDLE_Z));
        walkTheRouteOnFoot(helper, companion, helper.absolutePos(new BlockPos(TRACK_X + 3, WALK_Y, MIDDLE_Z)), 1, "across the track");
    }

    @GameTest(template = "empty", batch = "railTrackCorridor", timeoutTicks = 400)
    public static void aCompanionWalksAlongATrackWhereThereIsNoOtherWay(GameTestHelper helper) {
        layFloor(helper, FIRST_X, LAST_X, MIDDLE_Z - 1, MIDDLE_Z + 1);
        for (int x = FIRST_X; x <= LAST_X; x++) {
            for (int y = WALK_Y; y <= WALK_Y + 2; y++) {
                boolean end = x == FIRST_X || x == LAST_X;
                place(helper, x, y, MIDDLE_Z - 1, Blocks.STONE.defaultBlockState());
                place(helper, x, y, MIDDLE_Z + 1, Blocks.STONE.defaultBlockState());
                if (end) {
                    place(helper, x, y, MIDDLE_Z, Blocks.STONE.defaultBlockState());
                }
            }
        }
        int firstTrackX = FIRST_X + 2;
        int lastTrackX = LAST_X - 2;
        for (int x = firstTrackX; x <= lastTrackX; x++) {
            place(helper, x, WALK_Y, MIDDLE_Z, TRACK_ALONG_X);
        }
        CompanionEntity companion = companionAt(helper, new BlockPos(FIRST_X + 1, WALK_Y, MIDDLE_Z));
        walkTheRouteOnFoot(helper, companion, helper.absolutePos(new BlockPos(LAST_X - 1, WALK_Y, MIDDLE_Z)), lastTrackX - firstTrackX + 1,
                "down a corridor whose floor is a track");
    }

    @GameTest(template = "empty", batch = "railTrackAlong", timeoutTicks = 100)
    public static void aCompanionStandingOnATrackLeavesItRatherThanWalkAlongIt(GameTestHelper helper) {
        layFloorWithATrackAcrossIt(helper);
        CompanionEntity companion = companionAt(helper, new BlockPos(TRACK_X, WALK_Y, FIRST_Z + 1));
        BlockPos target = helper.absolutePos(new BlockPos(TRACK_X, WALK_Y, LAST_Z - 1));
        ServerLevel level = helper.getLevel();
        helper.runAtTickTime(5, () -> {
            Path route = companion.getNavigation().createPath(target, 0);
            helper.assertTrue(route != null && route.canReach(), "no way along the track was planned: " + describe(helper, route));
            helper.assertTrue(longestStep(route) == 1, "the way along the track has a jump in it: " + describe(helper, route));
            helper.assertTrue(stepsOnATrack(level, route) == 2,
                    "a companion that starts and ends on the track should touch it only there, and its way has " + stepsOnATrack(level, route) + " steps on it: " + describe(helper, route));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "railTrackWander", timeoutTicks = 200)
    public static void theHomeWanderNeverPicksASpotOnATrack(GameTestHelper helper) {
        layFloor(helper, FIRST_X, LAST_X, FIRST_X, LAST_X);
        for (int x = FIRST_X; x <= LAST_X; x++) {
            for (int z = FIRST_X; z <= LAST_X; z++) {
                if (x % SPACING_OF_THE_SPOTS_OFF_THE_TRACK != 1 || z % SPACING_OF_THE_SPOTS_OFF_THE_TRACK != 1) {
                    place(helper, x, WALK_Y, z, TRACK_ALONG_Z);
                }
            }
        }
        CompanionEntity companion = companionAt(helper, new BlockPos(TRACK_X, WALK_Y, TRACK_X));
        companion.setHomeRadius(WANDER_HOME_RADIUS);
        CompanionHomeWanderGoal wander = new CompanionHomeWanderGoal(companion, 1.0D);
        ServerLevel level = helper.getLevel();
        int[] walks = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() > WANDER_ATTEMPTS) {
                return;
            }
            companion.getNavigation().stop();
            wander.trigger();
            if (!wander.canUse()) {
                return;
            }
            wander.start();
            Path route = companion.getNavigation().getPath();
            if (route != null) {
                walks[0]++;
                helper.assertTrue(!RailTracks.isTrack(level, route.getTarget()),
                        "the Home wander sent the companion to stand on a track at " + route.getTarget().subtract(helper.absolutePos(BlockPos.ZERO)));
            }
        });
        helper.runAtTickTime(WANDER_ATTEMPTS + 1, () -> {
            helper.assertTrue(walks[0] >= FEWEST_WANDER_WALKS, "the Home wander set out only " + walks[0] + " times in " + WANDER_ATTEMPTS + " tries, too few to say where it goes");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "railTrackChest", timeoutTicks = 100)
    public static void theSpotBesideAChestIsTakenOffTheTrackWhenThereIsOne(GameTestHelper helper) {
        layFloor(helper, FIRST_X, LAST_X, FIRST_Z, LAST_Z);
        place(helper, TRACK_X, WALK_Y, MIDDLE_Z, Blocks.CHEST.defaultBlockState());
        place(helper, TRACK_X - 1, WALK_Y, MIDDLE_Z, TRACK_ALONG_Z);
        CompanionEntity companion = companionAt(helper, new BlockPos(TRACK_X - 3, WALK_Y, MIDDLE_Z));
        BlockPos chest = helper.absolutePos(new BlockPos(TRACK_X, WALK_Y, MIDDLE_Z));
        helper.runAtTickTime(5, () -> {
            Optional<BlockPos> spot = StandingSpots.findBeside(companion, chest);
            helper.assertTrue(spot.isPresent(), "no spot beside the chest was found");
            helper.assertTrue(!RailTracks.isTrack(helper.getLevel(), spot.get()),
                    "the spot beside the chest is on the track at " + spot.get().subtract(helper.absolutePos(BlockPos.ZERO)) + " although the chest has free sides");
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) {
                        place(helper, TRACK_X + dx, WALK_Y, MIDDLE_Z + dz, TRACK_ALONG_Z);
                    }
                }
            }
            helper.assertTrue(StandingSpots.findBeside(companion, chest).isPresent(), "a chest ringed by track has no spot beside it at all, so it could not be used");
            helper.succeed();
        });
    }
}
