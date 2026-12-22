package com.dorosz.dropzone.gametest;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
public final class HangingVineGameTests {
    private HangingVineGameTests() {}

    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int FLOOR_Y = 1;
    private static final int LAVA_Y = 2;
    private static final int LEDGE_TOP_Y = 3;
    private static final int WALK_Y = 4;
    private static final int WALL_TOP_Y = 8;
    private static final int FIRST_X = 1;
    private static final int LAST_X = 13;
    private static final int PIT_FIRST_X = 5;
    private static final int PIT_LAST_X = 9;
    private static final int VINE_WALL_Z = 3;
    private static final int VINE_Z = 4;
    private static final int OPEN_SIDE_WALL_Z = 7;
    private static final int VINE_ROWS = 3;
    private static final double ROUNDING = 1.0E-6D;
    private static final int TICKS_BETWEEN_SHOVES = 10;
    private static final double SHOVE_TOWARD_THE_OPEN_PIT = 0.4D;
    private static final int FEWEST_SHOVES_IN_A_CROSSING = 3;

    private static final BlockState VINE_ON_THE_WALL = Blocks.VINE.defaultBlockState().setValue(VineBlock.NORTH, true);

    private static void place(GameTestHelper helper, int x, int y, int z, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), state, PLACE_FLAGS);
    }

    private static void buildALavaPitWithVinesOnItsWall(GameTestHelper helper, int lowestVineY) {
        BlockState stone = Blocks.STONE.defaultBlockState();
        for (int x = FIRST_X; x <= LAST_X; x++) {
            boolean pit = x >= PIT_FIRST_X && x <= PIT_LAST_X;
            for (int z = VINE_WALL_Z; z <= OPEN_SIDE_WALL_Z; z++) {
                place(helper, x, FLOOR_Y, z, stone);
                boolean wall = z == VINE_WALL_Z || z == OPEN_SIDE_WALL_Z;
                for (int y = LAVA_Y; y <= WALL_TOP_Y; y++) {
                    BlockState state = wall ? stone
                            : y > LEDGE_TOP_Y ? Blocks.AIR.defaultBlockState()
                            : !pit ? stone
                            : y == LAVA_Y ? Blocks.LAVA.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    place(helper, x, y, z, state);
                }
            }
            if (pit) {
                for (int y = lowestVineY; y < lowestVineY + VINE_ROWS; y++) {
                    place(helper, x, y, VINE_Z, VINE_ON_THE_WALL);
                }
            }
        }
    }

    private static void crossThePit(GameTestHelper helper, int lowestVineY, String vines, boolean shoved) {
        buildALavaPitWithVinesOnItsWall(helper, lowestVineY);
        CompanionEntity companion = PathfindingTestCompanions.withNoGoalsButFloating(helper, new BlockPos(PIT_FIRST_X - 2, WALK_Y, VINE_Z + 1));
        BlockPos target = helper.absolutePos(new BlockPos(PIT_LAST_X + 2, WALK_Y, VINE_Z + 1));
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        double[] lowestOverThePit = {Double.MAX_VALUE};
        boolean[] hungOverThePit = {false};
        String[] burned = {null};
        int[] shoves = {0};
        helper.onEachTick(() -> {
            int x = companion.getBlockX() - origin.getX();
            if (x >= PIT_FIRST_X && x <= PIT_LAST_X) {
                lowestOverThePit[0] = Math.min(lowestOverThePit[0], companion.getY() - origin.getY());
                boolean hangs = companion.onClimbable() && !companion.onGround();
                hungOverThePit[0] |= hangs;
                if (shoved && hangs && helper.getTick() % TICKS_BETWEEN_SHOVES == 0) {
                    Vec3 motion = companion.getDeltaMovement();
                    companion.setDeltaMovement(motion.x, motion.y, SHOVE_TOWARD_THE_OPEN_PIT);
                    shoves[0]++;
                }
            }
            if (burned[0] == null && (companion.isInLava() || companion.isOnFire())) {
                burned[0] = "tick " + helper.getTick();
            }
            if (companion.getNavigation().isDone()) {
                Path route = companion.getNavigation().createPath(target, 0);
                if (route != null) {
                    companion.getNavigation().moveTo(route, 1.0D);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(companion.onGround() && companion.blockPosition().equals(target),
                    "the companion never got across the pit along vines " + vines + (burned[0] == null ? "" : ", and was in the lava or on fire at " + burned[0]));
            helper.assertTrue(burned[0] == null, "the companion was in the lava or on fire at " + burned[0]);
            helper.assertTrue(hungOverThePit[0], "the companion got across without hanging on the vines " + vines);
            helper.assertTrue(lowestOverThePit[0] >= lowestVineY - ROUNDING,
                    "the companion was at height " + lowestOverThePit[0] + " over the pit, under the lowest vine at " + lowestVineY);
            helper.assertTrue(companion.getHealth() >= companion.getMaxHealth(), "the companion was hurt and has " + companion.getHealth() + " health");
            helper.assertTrue(!shoved || shoves[0] >= FEWEST_SHOVES_IN_A_CROSSING, "the companion was shoved only " + shoves[0] + " times while it hung over the pit");
        });
    }

    @GameTest(template = "empty", batch = "hangingVineLevel", timeoutTicks = 600)
    public static void aCompanionWalksIntoVinesThatHangLevelWithTheLedgeAndCrossesThePit(GameTestHelper helper) {
        crossThePit(helper, WALK_Y, "that hang level with the ledge", false);
    }

    @GameTest(template = "empty", batch = "hangingVineAbove", timeoutTicks = 600)
    public static void aCompanionLeapsIntoVinesThatHangABlockAboveTheLedgeAndDropsOffAtTheFarEnd(GameTestHelper helper) {
        crossThePit(helper, WALK_Y + 1, "that hang one block above the ledge", false);
    }

    @GameTest(template = "empty", batch = "hangingVineShoved", timeoutTicks = 600)
    public static void aCompanionShovedTowardTheLavaWhileItCrossesKeepsItsHoldOnTheVines(GameTestHelper helper) {
        crossThePit(helper, WALK_Y + 1, "while it is shoved toward the lava", true);
    }
}
