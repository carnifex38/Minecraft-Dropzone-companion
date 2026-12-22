package com.dorosz.dropzone.gametest;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.ai.pathfinding.CompanionSwimming;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class SwimmingGameTests {
    private SwimmingGameTests() {}

    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int CORRIDOR_Z = 4;
    private static final int CORRIDOR_FIRST_X = 2;
    private static final int CORRIDOR_LAST_X = 12;
    private static final int WATER_FIRST_X = 5;
    private static final int WATER_LAST_X = 9;
    private static final int HAZARD_X = 7;
    private static final int HEADROOM = 3;
    private static final int FAILED_SEARCH_MEMORY_MARGIN_TICKS = 10;
    private static final int DEPTH_OF_THE_DEEP_WATER = 8;
    private static final int AIR_TICKS_TOO_FEW_FOR_THE_BOTTOM = 80;

    private static void buildFloodedCorridor(GameTestHelper helper, int depth) {
        ServerLevel level = helper.getLevel();
        for (int x = CORRIDOR_FIRST_X - 1; x <= CORRIDOR_LAST_X + 1; x++) {
            for (int z = CORRIDOR_Z - 1; z <= CORRIDOR_Z + 1; z++) {
                for (int y = 1; y <= depth + 1 + HEADROOM; y++) {
                    boolean corridor = z == CORRIDOR_Z && x >= CORRIDOR_FIRST_X && x <= CORRIDOR_LAST_X;
                    boolean water = corridor && x >= WATER_FIRST_X && x <= WATER_LAST_X && y >= 2 && y <= depth + 1;
                    boolean open = corridor && y >= depth + 2;
                    BlockState state = water ? Blocks.WATER.defaultBlockState() : open ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), state, PLACE_FLAGS);
                }
            }
        }
    }

    private static void fillTheHazardColumn(GameTestHelper helper, int depth, BlockState floor, BlockState water) {
        ServerLevel level = helper.getLevel();
        level.setBlock(helper.absolutePos(new BlockPos(HAZARD_X, 1, CORRIDOR_Z)), floor, PLACE_FLAGS);
        for (int y = 2; y <= depth + 1; y++) {
            level.setBlock(helper.absolutePos(new BlockPos(HAZARD_X, y, CORRIDOR_Z)), water, PLACE_FLAGS);
        }
    }

    private static CompanionEntity companionAt(GameTestHelper helper, BlockPos spot) {
        return PathfindingTestCompanions.withNoGoalsButFloating(helper, spot);
    }

    private static boolean reaches(Path path) {
        return path != null && path.canReach();
    }

    @GameTest(template = "empty", batch = "swimmingSurface", timeoutTicks = 400)
    public static void aCompanionCrossesDeepWaterOnTheSurface(GameTestHelper helper) {
        int depth = 3;
        buildFloodedCorridor(helper, depth);
        CompanionEntity companion = companionAt(helper, new BlockPos(CORRIDOR_FIRST_X + 1, depth + 2, CORRIDOR_Z));
        BlockPos target = helper.absolutePos(new BlockPos(CORRIDOR_LAST_X - 1, depth + 2, CORRIDOR_Z));
        ServerLevel level = helper.getLevel();
        boolean[] planned = {false};
        int[] leastAir = {companion.getAirSupply()};
        helper.runAtTickTime(5, () -> {
            Path route = companion.getNavigation().createPath(target, 0);
            helper.assertTrue(reaches(route), "the companion found no way across the water");
            for (int index = 0; index < route.getNodeCount(); index++) {
                helper.assertTrue(!CompanionSwimming.isSubmergedCell(level, route.getNodePos(index)),
                        "the route across open water dives at " + route.getNodePos(index).subtract(helper.absolutePos(BlockPos.ZERO)));
            }
            companion.getNavigation().moveTo(route, 1.0D);
            planned[0] = true;
        });
        helper.onEachTick(() -> {
            leastAir[0] = Math.min(leastAir[0], companion.getAirSupply());
            if (planned[0] && companion.getNavigation().isDone()) {
                Path route = companion.getNavigation().createPath(target, 0);
                if (route != null) {
                    companion.getNavigation().moveTo(route, 1.0D);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(planned[0] && companion.onGround() && companion.blockPosition().equals(target), "the companion never reached the far bank");
            helper.assertTrue(leastAir[0] >= CompanionSwimming.AIR_TICKS_THAT_END_THE_BREATHER,
                    "the companion was down to " + leastAir[0] + " ticks of air on a crossing it could make on the surface");
        });
    }

    @GameTest(template = "empty", batch = "swimmingDeep", timeoutTicks = 100)
    public static void aDiveThatTheAirLeftDoesNotCoverIsPlannedOnlyToWhereTheCompanionCanBreathe(GameTestHelper helper) {
        buildFloodedCorridor(helper, DEPTH_OF_THE_DEEP_WATER);
        CompanionEntity companion = companionAt(helper, new BlockPos(CORRIDOR_FIRST_X + 1, DEPTH_OF_THE_DEEP_WATER + 2, CORRIDOR_Z));
        BlockPos bottom = helper.absolutePos(new BlockPos(HAZARD_X, 2, CORRIDOR_Z));
        ServerLevel level = helper.getLevel();
        helper.runAtTickTime(5, () -> {
            Path onAFullBreath = companion.getNavigation().createPath(bottom, 0);
            helper.assertTrue(reaches(onAFullBreath), "a companion with full lungs planned no dive to the bottom, so the test shows nothing");
            helper.assertValueEqual(onAFullBreath.getEndNode().asBlockPos(), bottom, "where a dive on a full breath ends");

            companion.setAirSupply(AIR_TICKS_TOO_FEW_FOR_THE_BOTTOM);
            Path shortOfAir = companion.getNavigation().createPath(bottom, 0);
            helper.assertTrue(!reaches(shortOfAir), "a companion with " + AIR_TICKS_TOO_FEW_FOR_THE_BOTTOM + " ticks of air planned the whole dive to the bottom");
            helper.assertTrue(shortOfAir == null || !CompanionSwimming.isSubmergedCell(level, shortOfAir.getEndNode().asBlockPos()),
                    "a companion short of air was sent to stop under water at " + (shortOfAir == null ? null : shortOfAir.getEndNode().asBlockPos().subtract(helper.absolutePos(BlockPos.ZERO))));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "swimmingHazards", timeoutTicks = 200)
    public static void aCompanionPlansNoWayThroughABubbleColumnOrOverMagma(GameTestHelper helper) {
        int depth = 1;
        buildFloodedCorridor(helper, depth);
        CompanionEntity companion = companionAt(helper, new BlockPos(CORRIDOR_FIRST_X + 1, depth + 2, CORRIDOR_Z));
        BlockPos target = helper.absolutePos(new BlockPos(CORRIDOR_LAST_X - 1, depth + 2, CORRIDOR_Z));
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        int pause = CompanionPathNavigation.FAILED_SEARCH_MEMORY_TICKS + FAILED_SEARCH_MEMORY_MARGIN_TICKS;
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(reaches(companion.getNavigation().createPath(target, 0)), "the companion found no way along the plain flooded corridor, so the test shows nothing");
            fillTheHazardColumn(helper, depth, Blocks.SOUL_SAND.defaultBlockState(), Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, false));
            helper.assertTrue(!reaches(companion.getNavigation().createPath(target, 0)), "the companion planned a way through a rising bubble column");
        });
        helper.runAtTickTime(5 + pause, () -> {
            fillTheHazardColumn(helper, depth, Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, true));
            helper.assertTrue(!reaches(companion.getNavigation().createPath(target, 0)), "the companion planned a way through a bubble column that pulls down");
        });
        helper.runAtTickTime(5 + 2 * pause, () -> {
            fillTheHazardColumn(helper, depth, Blocks.MAGMA_BLOCK.defaultBlockState(), water);
            helper.assertTrue(!reaches(companion.getNavigation().createPath(target, 0)), "the companion planned a way over a magma block lying under still water");
        });
        helper.runAtTickTime(5 + 3 * pause, () -> {
            fillTheHazardColumn(helper, depth, stone, water);
            helper.assertTrue(reaches(companion.getNavigation().createPath(target, 0)), "the companion found no way once the hazard was gone");
            helper.succeed();
        });
    }
}
