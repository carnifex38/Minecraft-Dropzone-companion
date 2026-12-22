package com.dorosz.dropzone.gametest;

import java.util.Random;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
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
import net.minecraft.tags.BlockTags;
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
    private static final BlockPos TUNNEL_UNDER_THE_POOL_WALL = new BlockPos(16, 2, 23);
    private static final int MOST_TICKS_AFLOAT_DURING_THE_DIVE = 6;
    private static final int SOUTH_END_OF_THE_LAVA_PIT_Z = 19;
    private static final int NORTH_END_OF_THE_LAVA_PIT_Z = 13;
    private static final int LOWEST_VINE_ROW_OVER_THE_LAVA_Y = 8;
    private static final int GAP_IN_THE_LOWEST_VINE_ROW_Z = 17;
    private static final BlockPos VINE_OVER_THE_MIDDLE_OF_THE_LAVA = new BlockPos(13, 8, 16);
    private static final int TICKS_LEFT_HANGING_WITHOUT_ORDERS = 100;
    private static final int TICKS_BETWEEN_SHOVES_OFF_THE_VINE = 20;
    private static final double SHOVE_AWAY_FROM_THE_VINE_WALL = -0.4D;
    private static final int LAPS_OF_THE_WHOLE_COURSE = 2;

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
        return PathfindingTestCompanions.withNoGoalsButFloating(helper, spot);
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
        int[] ticksAfloatDuringTheDive = {0};
        helper.onEachTick(() -> {
            BlockPos feet = companion.blockPosition().subtract(origin);
            swamUnderTheWall[0] |= feet.getZ() == TUNNEL_UNDER_THE_POOL_WALL_Z && feet.getX() >= LOWEST_X_OF_THE_FIRST_POOL_CHAMBER && companion.isUnderWater();
            if (isDiving(companion) && isKeptAfloat(companion)) {
                ticksAfloatDuringTheDive[0]++;
            }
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
            helper.assertTrue(ticksAfloatDuringTheDive[0] <= MOST_TICKS_AFLOAT_DURING_THE_DIVE,
                    "the float goal pushed the companion up for " + ticksAfloatDuringTheDive[0] + " ticks while its route led under water");
            helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt in the pool and has " + companion.getHealth() + " health");
        });
    }

    private static boolean isDiving(CompanionEntity companion) {
        return companion.getNavigation() instanceof CompanionPathNavigation navigation && navigation.isDivingAlongItsPath();
    }

    private static boolean isKeptAfloat(CompanionEntity companion) {
        return companion.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.isRunning() && goal.getGoal() instanceof FloatGoal);
    }

    @GameTest(template = "empty", batch = "obstacleCoursePoolRoute", timeoutTicks = 100)
    public static void theRouteThroughThePoolAvoidsEveryHazardAndFitsOneBreath(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, FLOOR_BEFORE_THE_POOL);
        CompanionEntity diver = companionAt(helper, BOTTOM_OF_THE_FIRST_POOL_CHAMBER);
        BlockPos target = helper.absolutePos(FLOOR_AFTER_THE_POOL);
        ServerLevel level = helper.getLevel();
        helper.runAtTickTime(5, () -> {
            diver.setPos(Vec3.atBottomCenterOf(helper.absolutePos(BOTTOM_OF_THE_FIRST_POOL_CHAMBER)));
            Path fromTheBottom = diver.getNavigation().createPath(target, 0);
            helper.assertTrue(fromTheBottom != null && fromTheBottom.canReach(), "a companion on the bottom of the pool found no way out: " + describe(helper, fromTheBottom));
            helper.assertValueEqual(fromTheBottom.getNodePos(0), helper.absolutePos(BOTTOM_OF_THE_FIRST_POOL_CHAMBER), "the cell a route planned from the bottom of the pool starts in");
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

    @GameTest(template = "empty", batch = "obstacleCoursePoolReflex", timeoutTicks = 400)
    public static void aCompanionWithNoOrdersUnderThePoolWallComesUpForAirByItself(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, TUNNEL_UNDER_THE_POOL_WALL);
        companion.setAirSupply(AIR_TICKS_OF_A_COMPANION_ABOUT_TO_DROWN);
        BlockPos farSide = helper.absolutePos(FLOOR_AFTER_THE_POOL);
        int[] leastAir = {companion.getAirSupply()};
        String[] touchedBubbleColumn = {null};
        int[] ordersRefusedOnTheWayUp = {0};
        int[] ordersTakenOnTheWayUp = {0};
        helper.onEachTick(() -> {
            leastAir[0] = Math.min(leastAir[0], companion.getAirSupply());
            if (touchedBubbleColumn[0] == null && touchesABubbleColumn(companion)) {
                touchedBubbleColumn[0] = whereIs(helper, companion) + " at tick " + helper.getTick();
            }
            if (companion.getNavigation() instanceof CompanionPathNavigation navigation && navigation.isSwimmingForAir()) {
                if (navigation.createPath(farSide, 0) == null) {
                    ordersRefusedOnTheWayUp[0]++;
                } else {
                    ordersTakenOnTheWayUp[0]++;
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(companion.getAirSupply() >= CompanionSwimming.AIR_TICKS_THAT_END_THE_BREATHER,
                    "a companion left under the wall with no orders has " + companion.getAirSupply() + " ticks of air and is at " + whereIs(helper, companion));
            helper.assertTrue(ordersRefusedOnTheWayUp[0] > 0, "the companion was never seen swimming for air, so nothing shows that it refuses other routes meanwhile");
            helper.assertTrue(ordersTakenOnTheWayUp[0] == 0, "the companion planned another route " + ordersTakenOnTheWayUp[0] + " times while it was swimming for air");
            helper.assertTrue(leastAir[0] > 0, "the companion ran out of air under the wall");
            helper.assertTrue(touchedBubbleColumn[0] == null, "the companion touched a bubble column at " + touchedBubbleColumn[0]);
            helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt under the wall and has " + companion.getHealth() + " health");
        });
    }

    private static boolean isOverTheLavaPit(BlockPos relativeCell) {
        return relativeCell.getZ() >= NORTH_END_OF_THE_LAVA_PIT_Z && relativeCell.getZ() <= SOUTH_END_OF_THE_LAVA_PIT_Z
                && relativeCell.getX() >= 11 && relativeCell.getX() <= 13;
    }

    private static final class LavaPitWatch {
        private boolean hungOverThePit;
        private double lowestHeightOverThePit = Double.MAX_VALUE;
        private String burned;
        private int ticksOverThePit;

        private void look(GameTestHelper helper, CompanionEntity companion) {
            BlockPos feet = companion.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO));
            if (isOverTheLavaPit(feet)) {
                this.ticksOverThePit++;
                this.hungOverThePit |= companion.onClimbable() && !companion.onGround();
                this.lowestHeightOverThePit = Math.min(this.lowestHeightOverThePit, companion.getY() - helper.absolutePos(BlockPos.ZERO).getY());
            }
            if (this.burned == null && (companion.isInLava() || companion.isOnFire())) {
                this.burned = whereIs(helper, companion) + " at tick " + helper.getTick();
            }
        }

        private void assertACleanCrossing(GameTestHelper helper, CompanionEntity companion) {
            helper.assertTrue(this.burned == null, "the companion was in the lava or on fire at " + this.burned);
            helper.assertTrue(this.hungOverThePit, "the companion got across the lava pit without hanging on the vines");
            helper.assertTrue(this.lowestHeightOverThePit >= LOWEST_VINE_ROW_OVER_THE_LAVA_Y - 1,
                    "the companion was as low as " + this.lowestHeightOverThePit + " over the lava, below the ladder at the pit's north end");
            helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt over the lava and has " + companion.getHealth() + " health");
        }
    }

    @GameTest(template = "empty", batch = "obstacleCourseLava", timeoutTicks = 900)
    public static void theCompanionCrossesTheLavaPitAlongTheVines(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, FLOOR_AFTER_THE_POOL);
        BlockPos target = helper.absolutePos(GREEN_WOOL_FINISH);
        LavaPitWatch watch = new LavaPitWatch();
        helper.onEachTick(() -> {
            watch.look(helper, companion);
            keepWalkingTo(companion, target);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(standsOn(companion, target), "the companion never reached the green wool beyond the lava pit, the companion is at " + whereIs(helper, companion)
                    + (watch.burned == null ? "" : " and was in the lava or on fire at " + watch.burned));
            watch.assertACleanCrossing(helper, companion);
            Dropzone.LOGGER.info("[dropzone-gametest] lava pit northward: {} ticks over the pit", watch.ticksOverThePit);
        });
    }

    @GameTest(template = "empty", batch = "obstacleCourseLavaBack", timeoutTicks = 900)
    public static void theCompanionCrossesTheLavaPitBackAlongTheVines(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, GREEN_WOOL_FINISH);
        BlockPos target = helper.absolutePos(FLOOR_AFTER_THE_POOL);
        LavaPitWatch watch = new LavaPitWatch();
        helper.onEachTick(() -> {
            watch.look(helper, companion);
            keepWalkingTo(companion, target);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(standsOn(companion, target), "the companion never came back over the lava pit from the green wool, the companion is at " + whereIs(helper, companion)
                    + (watch.burned == null ? "" : " and was in the lava or on fire at " + watch.burned));
            watch.assertACleanCrossing(helper, companion);
            Dropzone.LOGGER.info("[dropzone-gametest] lava pit southward: {} ticks over the pit", watch.ticksOverThePit);
        });
    }

    @GameTest(template = "empty", batch = "obstacleCourseLavaRoute", timeoutTicks = 100)
    public static void theRouteOverTheLavaPitStaysOnTheVinesAndTheLadder(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, FLOOR_AFTER_THE_POOL);
        CompanionEntity returning = companionAt(helper, GREEN_WOOL_FINISH);
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        helper.runAtTickTime(5, () -> {
            Path there = companion.getNavigation().createPath(helper.absolutePos(GREEN_WOOL_FINISH), 0);
            Path back = returning.getNavigation().createPath(helper.absolutePos(FLOOR_AFTER_THE_POOL), 0);
            for (Path route : new Path[] {there, back}) {
                helper.assertTrue(route != null && route.canReach(), "no way over the lava pit was planned: " + describe(helper, route));
                int cellsOverThePit = 0;
                for (int index = 0; index < route.getNodeCount(); index++) {
                    BlockPos cell = route.getNodePos(index);
                    BlockPos relative = cell.subtract(origin);
                    if (!isOverTheLavaPit(relative)) {
                        continue;
                    }
                    cellsOverThePit++;
                    helper.assertTrue(level.getBlockState(cell).is(BlockTags.CLIMBABLE), "the route crosses the lava pit through a cell with nothing to hold on to: " + describe(helper, route));
                    helper.assertTrue(relative.getZ() != GAP_IN_THE_LOWEST_VINE_ROW_Z || relative.getY() > LOWEST_VINE_ROW_OVER_THE_LAVA_Y,
                            "the route passes through the gap in the lowest row of vines: " + describe(helper, route));
                    if (index + 1 < route.getNodeCount()) {
                        BlockPos following = route.getNodePos(index + 1);
                        helper.assertTrue(following.getX() == cell.getX() || following.getZ() == cell.getZ(),
                                "the route leaves a cell over the lava pit across a corner: " + describe(helper, route));
                    }
                }
                helper.assertTrue(cellsOverThePit >= SOUTH_END_OF_THE_LAVA_PIT_Z - NORTH_END_OF_THE_LAVA_PIT_Z + 1,
                        "the route has only " + cellsOverThePit + " cells over the lava pit, which is seven blocks long: " + describe(helper, route));
            }
            for (int z = NORTH_END_OF_THE_LAVA_PIT_Z; z <= SOUTH_END_OF_THE_LAVA_PIT_Z; z++) {
                for (int y = LOWEST_VINE_ROW_OVER_THE_LAVA_Y - 1; y <= LOWEST_VINE_ROW_OVER_THE_LAVA_Y + 3; y++) {
                    level.setBlock(helper.absolutePos(new BlockPos(13, y, z)), Blocks.AIR.defaultBlockState(), PLACE_FLAGS);
                }
            }
            Path withoutTheVines = companion.getNavigation().createPath(helper.absolutePos(GREEN_WOOL_FINISH), 0);
            helper.assertTrue(withoutTheVines == null || !withoutTheVines.canReach(), "a way over the lava pit was planned with the vines and the ladder gone: " + describe(helper, withoutTheVines));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "obstacleCourseLavaHold", timeoutTicks = 900)
    public static void aCompanionLeftWithoutOrdersOnAVineOverTheLavaHoldsOnAndThenGoesOn(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, FLOOR_AFTER_THE_POOL);
        BlockPos vine = helper.absolutePos(VINE_OVER_THE_MIDDLE_OF_THE_LAVA);
        BlockPos target = helper.absolutePos(GREEN_WOOL_FINISH);
        companion.setPos(vine.getX() + 0.5D, vine.getY() + 0.5D, vine.getZ() + 0.5D);
        companion.setOnGround(false);
        LavaPitWatch watch = new LavaPitWatch();
        double[] lowestWhileLeftAlone = {Double.MAX_VALUE};
        helper.onEachTick(() -> {
            watch.look(helper, companion);
            if (helper.getTick() <= TICKS_LEFT_HANGING_WITHOUT_ORDERS) {
                lowestWhileLeftAlone[0] = Math.min(lowestWhileLeftAlone[0], companion.getY() - vine.getY());
                if (helper.getTick() % TICKS_BETWEEN_SHOVES_OFF_THE_VINE == 0) {
                    Vec3 motion = companion.getDeltaMovement();
                    companion.setDeltaMovement(SHOVE_AWAY_FROM_THE_VINE_WALL, motion.y, motion.z);
                }
            } else {
                keepWalkingTo(companion, target);
            }
        });
        helper.runAtTickTime(TICKS_LEFT_HANGING_WITHOUT_ORDERS, () -> {
            helper.assertTrue(hangsIn(companion, vine), "a companion with no orders did not stay on its vine over the lava, the companion is at " + whereIs(helper, companion));
            helper.assertTrue(lowestWhileLeftAlone[0] >= 0.0D, "a companion with no orders slid " + -lowestWhileLeftAlone[0] + " below the last vine cell over the lava");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > TICKS_LEFT_HANGING_WITHOUT_ORDERS && standsOn(companion, target),
                    "the companion left hanging over the lava never went on to the green wool, the companion is at " + whereIs(helper, companion));
            watch.assertACleanCrossing(helper, companion);
        });
    }

    @GameTest(template = "empty", batch = "obstacleCourseWhole", timeoutTicks = 4000)
    public static void theCompanionRunsTheWholeObstacleCourseTwiceFromTheRedWoolToTheGreenWool(GameTestHelper helper) {
        CompanionEntity companion = companionOnTheCourse(helper, RED_WOOL_START);
        BlockPos start = helper.absolutePos(RED_WOOL_START);
        BlockPos target = helper.absolutePos(GREEN_WOOL_FINISH);
        LavaPitWatch watch = new LavaPitWatch();
        String[] touchedBubbleColumn = {null};
        int[] leastAir = {companion.getAirSupply()};
        long[] lapStartedAt = {0L};
        long[] lapTicks = new long[LAPS_OF_THE_WHOLE_COURSE];
        int[] lapsRun = {0};
        helper.onEachTick(() -> {
            watch.look(helper, companion);
            if (touchedBubbleColumn[0] == null && touchesABubbleColumn(companion)) {
                touchedBubbleColumn[0] = whereIs(helper, companion) + " at tick " + helper.getTick();
            }
            leastAir[0] = Math.min(leastAir[0], companion.getAirSupply());
            if (lapsRun[0] < LAPS_OF_THE_WHOLE_COURSE && standsOn(companion, target)) {
                lapTicks[lapsRun[0]] = helper.getTick() - lapStartedAt[0];
                lapsRun[0]++;
                if (lapsRun[0] < LAPS_OF_THE_WHOLE_COURSE) {
                    companion.getNavigation().stop();
                    companion.setPos(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
                    companion.setDeltaMovement(Vec3.ZERO);
                    lapStartedAt[0] = helper.getTick();
                }
                return;
            }
            if (lapsRun[0] < LAPS_OF_THE_WHOLE_COURSE) {
                keepWalkingTo(companion, target);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(lapsRun[0] == LAPS_OF_THE_WHOLE_COURSE, "the companion finished " + lapsRun[0] + " of " + LAPS_OF_THE_WHOLE_COURSE
                    + " runs of the whole course (first run " + lapTicks[0] + " ticks), the companion is at " + whereIs(helper, companion)
                    + (watch.burned == null ? "" : " and was in the lava or on fire at " + watch.burned));
            watch.assertACleanCrossing(helper, companion);
            helper.assertTrue(touchedBubbleColumn[0] == null, "the companion touched a bubble column at " + touchedBubbleColumn[0]);
            helper.assertTrue(leastAir[0] >= CompanionSwimming.AIR_TICKS_THAT_SEND_A_COMPANION_UP, "the companion was down to " + leastAir[0] + " ticks of air");
            Dropzone.LOGGER.info("[dropzone-gametest] whole obstacle course: first run {} ticks, second run {} ticks, least air {}", lapTicks[0], lapTicks[1], leastAir[0]);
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
