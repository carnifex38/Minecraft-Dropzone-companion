package com.dorosz.dropzone.gametest;

import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.rescue.PocketExplorer;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class PitRescueGameTests {
    private PitRescueGameTests() {}

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final int PLATFORM_SIZE = 30;
    private static final int PIT_MIN = 14;
    private static final int PIT_MAX = 16;
    private static final int PIT_FLOOR_FEET_Y = 1;
    private static final int HOME_X = 5;
    private static final int HOME_Z = 5;

    private static BlockPos abs(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

    private static void fill(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        ServerLevel level = helper.getLevel();
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    level.setBlock(abs(helper, x, y, z), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static int surfaceFeetY(int rise) {
        return PIT_FLOOR_FEET_Y + rise;
    }

    private static void buildPlatformWithAPit(GameTestHelper helper, int rise) {
        int topBlockY = surfaceFeetY(rise) - 1;
        fill(helper, 0, 0, 0, PLATFORM_SIZE, topBlockY, PLATFORM_SIZE, STONE);
        fill(helper, PIT_MIN, PIT_FLOOR_FEET_Y, PIT_MIN, PIT_MAX, topBlockY, PIT_MAX, AIR);
    }

    private static void buildFlatPlatform(GameTestHelper helper) {
        fill(helper, 0, 0, 0, PLATFORM_SIZE, 0, PLATFORM_SIZE, STONE);
    }

    private static int solidBlocksOnPlatform(GameTestHelper helper, int topBlockY) {
        int solid = 0;
        for (int x = 0; x <= PLATFORM_SIZE; x++) {
            for (int y = 0; y <= topBlockY; y++) {
                for (int z = 0; z <= PLATFORM_SIZE; z++) {
                    if (!helper.getLevel().getBlockState(abs(helper, x, y, z)).isAir()) {
                        solid++;
                    }
                }
            }
        }
        return solid;
    }

    private static CompanionEntity companionAt(GameTestHelper helper, int x, int y, int z, BlockPos home, CompanionMode mode, boolean withPickaxe) {
        ServerLevel level = helper.getLevel();
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(level);
        companion.setUUID(UUID.randomUUID());
        companion.setTame(true, false);
        companion.setOwnerUUID(UUID.randomUUID());
        companion.setHomePos(home, level.dimension());
        companion.setHomeRadius(16);
        companion.setMode(mode);
        if (withPickaxe) {
            companion.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        }
        BlockPos spot = abs(helper, x, y, z);
        companion.setPos(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
        level.addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static CompanionEntity companionInThePit(GameTestHelper helper, BlockPos home, CompanionMode mode, boolean withPickaxe) {
        return companionAt(helper, 15, PIT_FLOOR_FEET_Y, 15, home, mode, withPickaxe);
    }

    private static boolean isNear(CompanionEntity companion, BlockPos spot, double blocks) {
        return companion.position().distanceTo(spot.getCenter()) <= blocks;
    }

    @GameTest(template = "empty", batch = "pitRescueDig", timeoutTicks = 1200)
    public static void aCompanionTrappedInAThreeBlockPitDigsHerselfOutAndStandsOnTheSurface(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        BlockPos homeInThePit = abs(helper, 15, PIT_FLOOR_FEET_Y, 15);
        CompanionEntity companion = companionInThePit(helper, homeInThePit, CompanionMode.HOME, true);
        int surfaceY = abs(helper, 0, surfaceFeetY(rise), 0).getY();
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.succeedWhen(() -> {
            helper.assertTrue(companion.getY() >= surfaceY - 0.01D, "she is still in the pit at y=" + companion.getY() + ", the surface is at y=" + surfaceY);
            int removed = solidBefore - solidBlocksOnPlatform(helper, surfaceFeetY(rise));
            helper.assertTrue(removed >= 2, "she left the pit without digging, " + removed + " blocks were removed");
            helper.assertTrue(removed <= 10, "she dug " + removed + " blocks, more than one route needs");
        });
    }

    @GameTest(template = "empty", batch = "pitRescueTooDeep", timeoutTicks = 1200)
    public static void aCompanionInAPitTooDeepToDigOutIsSentHomeAfterThirtySeconds(GameTestHelper helper) {
        int rise = 14;
        buildPlatformWithAPit(helper, rise);
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        CompanionEntity companion = companionInThePit(helper, home, CompanionMode.HOME, true);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAtTickTime(500, () -> helper.assertTrue(!isNear(companion, home, 6.0D), "she was sent home before the thirty seconds were up"));
        helper.succeedWhen(() -> {
            helper.assertTrue(isNear(companion, home, 4.0D), "she is at " + companion.position() + ", not at home yet");
            helper.assertTrue(solidBefore == solidBlocksOnPlatform(helper, surfaceFeetY(rise)), "she dug although no route out was within reach");
        });
    }

    @GameTest(template = "empty", batch = "pitRescueNoPickaxe", timeoutTicks = 1200)
    public static void aTrappedCompanionWithoutAPickaxeIsSentHomeAfterThirtySeconds(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        CompanionEntity companion = companionInThePit(helper, home, CompanionMode.HOME, false);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAtTickTime(500, () -> helper.assertTrue(!isNear(companion, home, 6.0D), "she was sent home before the thirty seconds were up"));
        helper.succeedWhen(() -> helper.assertTrue(isNear(companion, home, 4.0D), "she is at " + companion.position() + ", not at home yet"));
    }

    @GameTest(template = "empty", batch = "pitRescueOpenGround", timeoutTicks = 900)
    public static void aCompanionOnOpenGroundNeverDigsAndStaysWhereHerHomeIs(GameTestHelper helper) {
        buildFlatPlatform(helper);
        int solidBefore = solidBlocksOnPlatform(helper, 0);
        BlockPos home = abs(helper, 15, 1, 15);
        CompanionEntity companion = companionAt(helper, 15, 1, 15, home, CompanionMode.HOME, true);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAfterDelay(800, () -> {
            helper.assertTrue(isNear(companion, home, 17.0D), "she was moved to " + companion.position());
            helper.assertTrue(solidBefore == solidBlocksOnPlatform(helper, 0), "she dug on open ground");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pitRescueClassification", timeoutTicks = 100)
    public static void aPitIsConfinementOnlyWhenItIsTooDeepToStepOutOf(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        buildPlatformWithAPit(helper, 2);
        PocketExplorer.Result twoBlockPit = PocketExplorer.explore(level, abs(helper, 15, PIT_FLOOR_FEET_Y, 15), Set.of(), cell -> false);
        helper.assertTrue(!twoBlockPit.escaped(), "a pit two blocks deep cannot be stepped out of, yet she was judged free");
        helper.assertTrue(twoBlockPit.cells().size() == 9, "the pit's floor is nine cells, the explorer found " + twoBlockPit.cells().size());
        fill(helper, 0, 0, 0, PLATFORM_SIZE, 4, PLATFORM_SIZE, AIR);
        buildPlatformWithAPit(helper, 1);
        helper.assertTrue(PocketExplorer.explore(level, abs(helper, 15, PIT_FLOOR_FEET_Y, 15), Set.of(), cell -> false).escaped(),
                "a pit one block deep can be stepped out of, yet she was judged confined");
        fill(helper, 0, 0, 0, PLATFORM_SIZE, 4, PLATFORM_SIZE, AIR);
        buildFlatPlatform(helper);
        helper.assertTrue(PocketExplorer.explore(level, abs(helper, 15, 1, 15), Set.of(), cell -> false).escaped(), "open ground was judged a pocket");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "pitRescueStay", timeoutTicks = 900)
    public static void aCompanionOrderedToStayInAPitIsLeftAlone(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        CompanionEntity companion = companionInThePit(helper, home, CompanionMode.STAY, true);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAfterDelay(800, () -> {
            helper.assertTrue(companion.getY() < abs(helper, 0, 2, 0).getY(), "she left the pit: " + companion.position());
            helper.assertTrue(solidBefore == solidBlocksOnPlatform(helper, surfaceFeetY(rise)), "she dug while ordered to stay");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pitRescueLadder", timeoutTicks = 900)
    public static void aPitWithALadderUpItsWallIsNotATrap(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        for (int y = PIT_FLOOR_FEET_Y; y < surfaceFeetY(rise); y++) {
            helper.getLevel().setBlock(abs(helper, PIT_MIN, y, 15), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST), Block.UPDATE_CLIENTS);
        }
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        CompanionEntity companion = companionInThePit(helper, home, CompanionMode.HOME, true);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAfterDelay(800, () -> {
            int removed = solidBefore - solidBlocksOnPlatform(helper, surfaceFeetY(rise));
            helper.assertTrue(removed <= 0, "she dug " + removed + " blocks although the ladder is a way out");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "pitRescueSecondTrap", timeoutTicks = 2400)
    public static void aCompanionTrappedAgainAfterBeingSentHomeStillDigsHerselfOut(GameTestHelper helper) {
        int rise = 3;
        buildPlatformWithAPit(helper, rise);
        int solidBefore = solidBlocksOnPlatform(helper, surfaceFeetY(rise));
        BlockPos home = abs(helper, HOME_X, surfaceFeetY(rise), HOME_Z);
        BlockPos pitFloor = abs(helper, 15, PIT_FLOOR_FEET_Y, 15);
        int surfaceY = abs(helper, 0, surfaceFeetY(rise), 0).getY();
        CompanionEntity companion = companionInThePit(helper, home, CompanionMode.HOME, false);
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.runAtTickTime(900, () -> {
            helper.assertTrue(isNear(companion, home, 4.0D), "the first trapping did not send her home, she is at " + companion.position());
            companion.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
            companion.teleportTo(pitFloor.getX() + 0.5D, pitFloor.getY(), pitFloor.getZ() + 0.5D);
        });
        helper.succeedWhen(() -> {
            int removed = solidBefore - solidBlocksOnPlatform(helper, surfaceFeetY(rise));
            helper.assertTrue(removed >= 2, "she has not dug since she was put back in the pit, " + removed + " blocks were removed, she is at " + companion.position());
            helper.assertTrue(companion.getY() >= surfaceY - 0.01D, "she is still in the pit at y=" + companion.getY() + ", the surface is at y=" + surfaceY);
        });
    }
}
