package com.dorosz.dropzone.gametest;

import java.util.Random;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.pathfinding.CompanionSwimming;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class ObstacleCourseGameTests {
    private ObstacleCourseGameTests() {}

    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static final BlockPos RED_WOOL_START = new BlockPos(4, 6, 8);
    private static final BlockPos GREEN_WOOL_FINISH = new BlockPos(12, 7, 11);
    private static final BlockPos FLOOR_WEST_OF_THE_LADDER_WALL = new BlockPos(8, 6, 6);
    private static final BlockPos FOOT_OF_THE_WEST_LADDER = new BlockPos(10, 6, 6);
    private static final BlockPos MIDDLE_RUNG_OF_THE_WEST_LADDER = new BlockPos(12, 8, 5);
    private static final BlockPos LADDER_WALL_TOP = new BlockPos(13, 10, 6);
    private static final BlockPos LADDER_SHAFT_MIDDLE = new BlockPos(14, 8, 7);
    private static final BlockPos FLOOR_PAST_THE_SHAFT_DOORWAY = new BlockPos(16, 6, 7);
    private static final BlockPos FLOOR_NORTH_OF_THE_VINE_WALL = new BlockPos(16, 6, 10);
    private static final BlockPos FLOOR_INSIDE_THE_WALL_VINE = new BlockPos(15, 6, 11);
    private static final BlockPos WALL_BEHIND_THE_WALL_VINE = new BlockPos(14, 6, 11);
    private static final BlockPos VINE_WALL_TOP = new BlockPos(16, 10, 13);
    private static final BlockPos FLOOR_SOUTH_OF_THE_VINE_WALL = new BlockPos(16, 6, 19);
    private static final BlockPos FLOOR_BEFORE_THE_POOL = new BlockPos(16, 6, 20);
    private static final BlockPos FLOOR_AFTER_THE_POOL = new BlockPos(12, 6, 23);
    private static final int TUNNEL_UNDER_THE_POOL_WALL_Z = 23;
    private static final int LOWEST_X_OF_THE_FIRST_POOL_CHAMBER = 15;
    private static final BlockPos BOTTOM_OF_THE_FIRST_POOL_CHAMBER = new BlockPos(17, 2, 21);
    private static final int AIR_TICKS_OF_A_COMPANION_ABOUT_TO_DROWN = 60;

    private static final BlockPos[] WANDER_SPOTS = {
            new BlockPos(16, 6, 7), new BlockPos(16, 6, 19), new BlockPos(16, 10, 13), new BlockPos(13, 10, 6),
            new BlockPos(10, 6, 6), new BlockPos(16, 11, 15), new BlockPos(16, 9, 17), new BlockPos(15, 6, 10),
            new BlockPos(17, 6, 4), new BlockPos(15, 6, 18), new BlockPos(17, 10, 12), new BlockPos(8, 6, 6),
            new BlockPos(14, 6, 4), new BlockPos(17, 6, 16), new BlockPos(11, 6, 8), new BlockPos(15, 11, 15),
            new BlockPos(17, 6, 9), new BlockPos(13, 10, 7)
    };
    private static final long WANDER_SEED = 7L;
    private static final int WANDER_LEG_LIMIT_TICKS = 600;
    private static final int WANDER_TICKS = 3000;
    private static final int WANDER_MINIMUM_ARRIVALS = 15;

    private static void buildCourse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState[] palette = new BlockState[ObstacleCourseLayout.PALETTE.length];
        for (int index = 0; index < palette.length; index++) {
            try {
                palette[index] = BlockStateParser.parseForBlock(level.holderLookup(Registries.BLOCK), ObstacleCourseLayout.PALETTE[index], false).blockState();
            } catch (Exception exception) {
                throw new IllegalStateException(ObstacleCourseLayout.PALETTE[index], exception);
            }
        }
        for (String entry : ObstacleCourseLayout.BLOCKS.split(";")) {
            String[] parts = entry.split(",");
            BlockPos pos = helper.absolutePos(new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])));
            level.setBlock(pos, palette[Integer.parseInt(parts[3])], PLACE_FLAGS);
        }
    }

    private static CompanionEntity companionOnTheCourse(GameTestHelper helper, BlockPos spot) {
        buildCourse(helper);
        return companionAt(helper, spot);
    }

    private static CompanionEntity companionAt(GameTestHelper helper, BlockPos spot) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        companion.setUUID(UUID.randomUUID());
        companion.setTame(true, false);
        companion.setOwnerUUID(UUID.randomUUID());
        BlockPos start = helper.absolutePos(spot);
        companion.setHomePos(start, helper.getLevel().dimension());
        companion.setHomeRadius(64);
        companion.setMode(CompanionMode.HOME);
        companion.setPos(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.goalSelector.removeAllGoals(goal -> !(goal instanceof FloatGoal));
        companion.targetSelector.removeAllGoals(goal -> true);
        return companion;
    }

    private static void keepWalkingTo(CompanionEntity companion, BlockPos target) {
        if (companion.getNavigation().isDone()) {
            Path path = companion.getNavigation().createPath(target, 0);
            if (path != null) {
                companion.getNavigation().moveTo(path, 1.0D);
            }
        }
    }

    private static boolean standsOn(CompanionEntity companion, BlockPos spot) {
        return companion.onGround() && companion.blockPosition().equals(spot);
    }

    private static boolean hangsIn(CompanionEntity companion, BlockPos cell) {
        return companion.onClimbable() && !companion.onGround() && companion.blockPosition().equals(cell);
    }

    private static String whereIs(GameTestHelper helper, CompanionEntity companion) {
        Vec3 spot = companion.position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)));
        return String.format("%.2f, %.2f, %.2f", spot.x, spot.y, spot.z);
    }

    private static void walkTheCourse(GameTestHelper helper, BlockPos from, BlockPos to, String failure) {
        CompanionEntity companion = companionOnTheCourse(helper, from);
        BlockPos target = helper.absolutePos(to);
        helper.onEachTick(() -> keepWalkingTo(companion, target));
        helper.succeedWhen(() -> {
            helper.assertTrue(standsOn(companion, target), failure + ", the companion is at " + whereIs(helper, companion));
            helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt on the way and has " + companion.getHealth() + " health");
        });
    }

    @GameTest(template = "empty", batch = "obstacleCourseForward", timeoutTicks = 1200)
    public static void theCompanionRunsTheObstacleCourseFromTheRedWoolToThePool(GameTestHelper helper) {
        walkTheCourse(helper, RED_WOOL_START, FLOOR_SOUTH_OF_THE_VINE_WALL, "the companion never reached the floor before the pool from the red wool");
    }

    @GameTest(template = "empty", batch = "obstacleCourseBackward", timeoutTicks = 900)
    public static void theCompanionRunsTheObstacleCourseBackFromThePoolPastBothWalls(GameTestHelper helper) {
        walkTheCourse(helper, FLOOR_SOUTH_OF_THE_VINE_WALL, FLOOR_WEST_OF_THE_LADDER_WALL, "the companion never came back over the vine wall and the ladder wall");
    }

    @GameTest(template = "empty", batch = "obstacleCoursePool", timeoutTicks = 600)
    public static void theCompanionSwimsThroughThePoolUnderItsWall(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, FLOOR_BEFORE_THE_POOL);
        BlockPos target = helper.absolutePos(FLOOR_AFTER_THE_POOL);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        boolean[] swamUnderTheWall = {false};
        String[] touchedBubbleColumn = {null};
        int[] leastAir = {companion.getAirSupply()};
        helper.onEachTick(() -> {
            BlockPos feet = companion.blockPosition().subtract(origin);
            swamUnderTheWall[0] |= feet.getZ() == TUNNEL_UNDER_THE_POOL_WALL_Z && feet.getX() >= LOWEST_X_OF_THE_FIRST_POOL_CHAMBER && companion.isUnderWater();
            if (touchedBubbleColumn[0] == null && touchesABubbleColumn(companion)) {
                touchedBubbleColumn[0] = whereIs(helper, companion) + " at tick " + helper.getTick();
            }
            leastAir[0] = Math.min(leastAir[0], companion.getAirSupply());
            keepWalkingTo(companion, target);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(standsOn(companion, target), "the companion never came out of the pool on the far side, the companion is at " + whereIs(helper, companion));
            helper.assertTrue(swamUnderTheWall[0], "the companion reached the far side without swimming under the wall across the pool");
            helper.assertTrue(touchedBubbleColumn[0] == null, "the companion touched a bubble column at " + touchedBubbleColumn[0]);
            helper.assertTrue(leastAir[0] >= CompanionSwimming.AIR_TICKS_THAT_SEND_A_COMPANION_UP,
                    "the companion was down to " + leastAir[0] + " ticks of air, which is where it gives up a dive");
            helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt in the pool and has " + companion.getHealth() + " health");
        });
    }

    @GameTest(template = "empty", batch = "obstacleCoursePoolRoute", timeoutTicks = 100)
    public static void theRouteThroughThePoolAvoidsEveryHazardAndFitsOneBreath(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, FLOOR_BEFORE_THE_POOL);
        BlockPos target = helper.absolutePos(FLOOR_AFTER_THE_POOL);
        ServerLevel level = helper.getLevel();
        helper.runAtTickTime(5, () -> {
            Path route = companion.getNavigation().createPath(target, 0);
            helper.assertTrue(route != null && route.canReach(), "a companion with a full breath found no way through the pool: " + describe(helper, route));
            double swumUnderWater = 0.0D;
            for (int index = 0; index < route.getNodeCount(); index++) {
                BlockPos cell = route.getNodePos(index);
                helper.assertTrue(!level.getBlockState(cell).is(Blocks.BUBBLE_COLUMN) && !level.getBlockState(cell.above()).is(Blocks.BUBBLE_COLUMN),
                        "the route passes through a bubble column: " + describe(helper, route));
                helper.assertTrue(!level.getBlockState(cell.below()).is(Blocks.MAGMA_BLOCK), "the route passes over a magma block: " + describe(helper, route));
                if (index > 0 && CompanionSwimming.isSubmergedCell(level, cell)) {
                    swumUnderWater += Math.sqrt(cell.distSqr(route.getNodePos(index - 1)));
                }
            }
            float oneBreath = CompanionSwimming.blocksOnOneBreath(companion.getMaxAirSupply(), false);
            helper.assertTrue(swumUnderWater > 10.0D, "the route is under water for only " + swumUnderWater + " blocks, so it does not go under the wall: " + describe(helper, route));
            helper.assertTrue(swumUnderWater <= oneBreath, "the route is under water for " + swumUnderWater + " blocks and one breath covers " + oneBreath);

            companion.setAirSupply(CompanionSwimming.AIR_TICKS_THAT_SEND_A_COMPANION_UP);
            Path shortOfBreath = companion.getNavigation().createPath(target, 0);
            helper.assertTrue(shortOfBreath == null || !shortOfBreath.canReach(), "a companion with a third of its air still planned the whole dive: " + describe(helper, shortOfBreath));
            helper.assertTrue(shortOfBreath == null || !CompanionSwimming.isSubmergedCell(level, shortOfBreath.getEndNode().asBlockPos()),
                    "a companion short of air was sent to a spot under water: " + describe(helper, shortOfBreath));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "obstacleCoursePoolAir", timeoutTicks = 800)
    public static void aCompanionShortOfAirComesUpToBreatheBeforeItSwimsOn(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, BOTTOM_OF_THE_FIRST_POOL_CHAMBER);
        companion.setAirSupply(AIR_TICKS_OF_A_COMPANION_ABOUT_TO_DROWN);
        BlockPos target = helper.absolutePos(FLOOR_AFTER_THE_POOL);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        boolean[] breathedInTheFirstChamber = {false};
        boolean[] wentOnBeforeBreathing = {false};
        int[] leastAir = {companion.getAirSupply()};
        helper.onEachTick(() -> {
            boolean pastTheWall = companion.blockPosition().subtract(origin).getZ() >= TUNNEL_UNDER_THE_POOL_WALL_Z;
            breathedInTheFirstChamber[0] |= !pastTheWall && companion.getAirSupply() >= CompanionSwimming.AIR_TICKS_THAT_END_THE_BREATHER;
            wentOnBeforeBreathing[0] |= pastTheWall && !breathedInTheFirstChamber[0];
            leastAir[0] = Math.min(leastAir[0], companion.getAirSupply());
            keepWalkingTo(companion, target);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(standsOn(companion, target), "the companion never came out of the pool on the far side, the companion is at " + whereIs(helper, companion));
            helper.assertTrue(breathedInTheFirstChamber[0], "the companion never filled its lungs before the dive");
            helper.assertTrue(!wentOnBeforeBreathing[0], "the companion swam under the wall while it was short of air");
            helper.assertTrue(leastAir[0] > 0, "the companion ran out of air");
            helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt in the pool and has " + companion.getHealth() + " health");
        });
    }

    private static String describe(GameTestHelper helper, Path path) {
        if (path == null) {
            return "no path";
        }
        StringBuilder nodes = new StringBuilder();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (int index = 0; index < path.getNodeCount(); index++) {
            BlockPos node = path.getNodePos(index).subtract(origin);
            nodes.append(' ').append(node.getX()).append(',').append(node.getY()).append(',').append(node.getZ());
        }
        return nodes + (path.canReach() ? " (reaches)" : " (falls short)");
    }

    private static boolean touchesABubbleColumn(CompanionEntity companion) {
        for (BlockPos cell : BlockPos.betweenClosed(BlockPos.containing(companion.getBoundingBox().minX, companion.getBoundingBox().minY, companion.getBoundingBox().minZ),
                BlockPos.containing(companion.getBoundingBox().maxX, companion.getBoundingBox().maxY, companion.getBoundingBox().maxZ))) {
            if (companion.level().getBlockState(cell).is(Blocks.BUBBLE_COLUMN)) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty", batch = "obstacleCourseLadderDown", timeoutTicks = 400)
    public static void theCompanionClimbsDownTheLadderShaftAndLeavesThroughItsLowDoorway(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, LADDER_WALL_TOP);
        BlockPos target = helper.absolutePos(FLOOR_PAST_THE_SHAFT_DOORWAY);
        BlockPos shaftMiddle = helper.absolutePos(LADDER_SHAFT_MIDDLE);
        boolean[] cameDownTheLadder = {false};
        helper.onEachTick(() -> {
            cameDownTheLadder[0] |= hangsIn(companion, shaftMiddle);
            keepWalkingTo(companion, target);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(standsOn(companion, target), "the companion never got down the ladder and out through the doorway, the companion is at " + whereIs(helper, companion));
            helper.assertTrue(cameDownTheLadder[0], "the companion reached the floor without hanging on the ladder in the shaft");
            helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt on the way down and has " + companion.getHealth() + " health");
        });
    }

    @GameTest(template = "empty", batch = "obstacleCourseLadderUp", timeoutTicks = 400)
    public static void theCompanionStillClimbsTheLadderUpTheWall(GameTestHelper helper) {
        walkTheCourse(helper, FOOT_OF_THE_WEST_LADDER, LADDER_WALL_TOP, "the companion never climbed the ladder to the top of the wall");
    }

    @GameTest(template = "empty", batch = "obstacleCourseVineUp", timeoutTicks = 400)
    public static void theCompanionClimbsVinesThatEndOneBlockBelowTheLedge(GameTestHelper helper) {
        walkTheCourse(helper, FLOOR_NORTH_OF_THE_VINE_WALL, VINE_WALL_TOP, "the companion never climbed the vines onto the wall above them");
    }

    @GameTest(template = "empty", batch = "obstacleCourseVineDownNorth", timeoutTicks = 400)
    public static void theCompanionClimbsDownVinesThatEndOneBlockBelowTheLedge(GameTestHelper helper) {
        walkTheCourse(helper, VINE_WALL_TOP, FLOOR_NORTH_OF_THE_VINE_WALL, "the companion never came down the vines on the north side of the wall");
    }

    @GameTest(template = "empty", batch = "obstacleCourseVineDownSouth", timeoutTicks = 600)
    public static void theCompanionClimbsDownVinesThatReachTheLedge(GameTestHelper helper) {
        walkTheCourse(helper, VINE_WALL_TOP, FLOOR_SOUTH_OF_THE_VINE_WALL, "the companion never came down the vines on the south side of the wall");
    }

    @GameTest(template = "empty", batch = "obstacleCourseVineUpSouth", timeoutTicks = 600)
    public static void theCompanionClimbsVinesThatReachTheLedge(GameTestHelper helper) {
        walkTheCourse(helper, FLOOR_SOUTH_OF_THE_VINE_WALL, VINE_WALL_TOP, "the companion never climbed the vines on the south side of the wall");
    }

    @GameTest(template = "empty", batch = "obstacleCourseVineFloor", timeoutTicks = 200)
    public static void aCompanionPushedIntoAVineCoveredWallStaysOnTheFloor(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, FLOOR_INSIDE_THE_WALL_VINE);
        BlockPos wall = helper.absolutePos(WALL_BEHIND_THE_WALL_VINE);
        double floorY = companion.getY();
        boolean[] pressedAgainstTheWall = {false};
        double[] highestFeet = {floorY};
        helper.onEachTick(() -> {
            companion.getMoveControl().setWantedPosition(wall.getX() + 0.5D, floorY, wall.getZ() + 0.5D, 1.0D);
            pressedAgainstTheWall[0] |= companion.horizontalCollision && companion.onClimbable();
            highestFeet[0] = Math.max(highestFeet[0], companion.getY());
        });
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(pressedAgainstTheWall[0], "the companion never pressed against the wall behind the vine, so the test shows nothing");
            helper.assertTrue(highestFeet[0] - floorY < 0.2D, "the companion rose " + (highestFeet[0] - floorY) + " blocks up a vine while only being pushed along the floor");
            helper.assertTrue(companion.onGround(), "the companion ended up hanging in the vine instead of standing on the floor");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "obstacleCourseLadderRung", timeoutTicks = 300)
    public static void aCompanionHangingOnALadderPlansItsWayFromItsOwnRung(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, MIDDLE_RUNG_OF_THE_WEST_LADDER);
        companion.setOnGround(false);
        BlockPos target = helper.absolutePos(LADDER_WALL_TOP);
        boolean[] planned = {false};
        helper.runAtTickTime(3, () -> {
            helper.assertTrue(companion.onClimbable() && !companion.onGround(), "the companion is not hanging on the ladder, so the test shows nothing");
            BlockPos rung = companion.blockPosition();
            Path path = companion.getNavigation().createPath(target, 0);
            helper.assertTrue(path != null, "a companion hanging on a ladder could not plan a path at all");
            helper.assertTrue(path.getNodePos(0).equals(rung), "the path starts at " + path.getNodePos(0).subtract(helper.absolutePos(BlockPos.ZERO))
                    + " and not at the rung the companion hangs on");
            helper.assertTrue(path.canReach(), "the path from the rung does not reach the top of the wall");
            companion.getNavigation().moveTo(path, 1.0D);
            planned[0] = true;
        });
        helper.onEachTick(() -> {
            if (planned[0]) {
                keepWalkingTo(companion, target);
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(planned[0] && standsOn(companion, target),
                "the companion never climbed from the middle rung to the top of the wall, the companion is at " + whereIs(helper, companion)));
    }

    @GameTest(template = "empty", batch = "obstacleCourseScaffolding", timeoutTicks = 100)
    public static void aCompanionDoesNotPlanAWayDownThroughScaffolding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState scaffolding = Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE, 0);
        for (int x = 2; x <= 8; x++) {
            for (int z = 2; z <= 6; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 1, z)), stone, PLACE_FLAGS);
            }
        }
        for (int y = 2; y <= 6; y++) {
            level.setBlock(helper.absolutePos(new BlockPos(4, y, 4)), stone, PLACE_FLAGS);
            level.setBlock(helper.absolutePos(new BlockPos(5, y, 4)), scaffolding, PLACE_FLAGS);
        }
        CompanionEntity companion = companionAt(helper, new BlockPos(4, 7, 4));
        BlockPos floor = helper.absolutePos(new BlockPos(7, 2, 4));
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(5, 6, 4))).is(Blocks.SCAFFOLDING), "the scaffolding beside the pillar is gone, so the test shows nothing");
            helper.assertTrue(standsOn(companion, helper.absolutePos(new BlockPos(4, 7, 4))), "the companion left the pillar, the companion is at " + whereIs(helper, companion));
            Path path = companion.getNavigation().createPath(floor, 0);
            helper.assertTrue(path == null || !path.canReach(), "the companion planned a way down through scaffolding it cannot sink through");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "obstacleCourseWander", timeoutTicks = 3200)
    public static void theCompanionWandersTheObstacleCourseWithoutGettingStuck(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, WANDER_SPOTS[0]);
        Random random = new Random(WANDER_SEED);
        int[] spot = {0};
        int[] legStartTick = {0};
        int[] arrivals = {0};
        String[] stuck = {null};
        helper.onEachTick(() -> {
            if (stuck[0] != null) {
                return;
            }
            int tick = (int) helper.getTick();
            BlockPos target = helper.absolutePos(WANDER_SPOTS[spot[0]]);
            if (standsOn(companion, target)) {
                arrivals[0]++;
                int next = random.nextInt(WANDER_SPOTS.length);
                spot[0] = next == spot[0] ? (next + 1) % WANDER_SPOTS.length : next;
                legStartTick[0] = tick;
                companion.getNavigation().stop();
                return;
            }
            if (tick - legStartTick[0] > WANDER_LEG_LIMIT_TICKS) {
                stuck[0] = "the companion set out for " + WANDER_SPOTS[spot[0]] + " at tick " + legStartTick[0] + " and is still at " + whereIs(helper, companion)
                        + " after " + arrivals[0] + " arrivals";
                return;
            }
            keepWalkingTo(companion, target);
        });
        helper.runAtTickTime(WANDER_TICKS, () -> {
            helper.assertTrue(stuck[0] == null, String.valueOf(stuck[0]));
            helper.assertTrue(arrivals[0] >= WANDER_MINIMUM_ARRIVALS, "the companion reached only " + arrivals[0] + " spots in " + WANDER_TICKS + " ticks");
            helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt while wandering and has " + companion.getHealth() + " health");
            helper.succeed();
        });
    }
}
