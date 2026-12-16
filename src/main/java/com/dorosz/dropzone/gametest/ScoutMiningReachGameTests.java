package com.dorosz.dropzone.gametest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.mining.CompanionMiningController;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class ScoutMiningReachGameTests {
    private ScoutMiningReachGameTests() {}

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState COAL = Blocks.COAL_ORE.defaultBlockState();

    private static final int WORLD_X0 = -1857;
    private static final int WORLD_Z0 = 9;
    private static final int WORLD_TOP_Y = 45;
    private static final int SHIFT_X = 10;
    private static final int SHIFT_Y = 4;
    private static final int SHIFT_Z = 10;

    private static final String[][] CAVE_TOP_DOWN = {
            {
                "#####......",
                "#####.....#",
                "#####...###",
                "####..#####",
                "#.##.######",
                "..#.#######",
                "..#########",
                ".##########",
                ".##########",
                ".##########",
                ".##########"
            },
            {
                "##.........",
                "###........",
                "###.....###",
                "####...####",
                "#.##..#####",
                "..##.######",
                "..#########",
                "###########",
                "###########",
                "..#########",
                "..#########"
            },
            {
                "##.....####",
                "###....####",
                "###.....###",
                "####....###",
                "####..#####",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########"
            },
            {
                "##..#######",
                "###.#######",
                "###.#######",
                "####.######",
                "####.######",
                "####.######",
                "####...####",
                "####....###",
                "####......#",
                "#####.....#",
                "#####......"
            },
            {
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "####.######",
                "####..#####",
                "#####....##",
                "#####.....#"
            },
            {
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "##.....C###",
                "###..CCC###",
                "####.######",
                "#####.#####",
                "#####.....#"
            },
            {
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "##....CC###",
                "###CCCCC###",
                "###########",
                "###########",
                "#####...###"
            },
            {
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "###########",
                "#####..####"
            }
    };

    private static BlockPos inCave(GameTestHelper helper, int worldX, int worldY, int worldZ) {
        BlockPos relative = new BlockPos(worldX - WORLD_X0 + SHIFT_X, worldY - (WORLD_TOP_Y - CAVE_TOP_DOWN.length + 1) + SHIFT_Y, worldZ - WORLD_Z0 + SHIFT_Z);
        return helper.absolutePos(relative);
    }

    private static void buildCaveWithACrawlSpaceBetweenTheRoomAndTheCoalPit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 0, 0)), helper.absolutePos(new BlockPos(30, 20, 30)))) {
            level.setBlock(pos, STONE, Block.UPDATE_CLIENTS);
        }
        for (int layer = 0; layer < CAVE_TOP_DOWN.length; layer++) {
            int worldY = WORLD_TOP_Y - layer;
            String[] rows = CAVE_TOP_DOWN[layer];
            for (int row = 0; row < rows.length; row++) {
                for (int column = 0; column < rows[row].length(); column++) {
                    char cell = rows[row].charAt(column);
                    if (cell == '#') {
                        continue;
                    }
                    level.setBlock(inCave(helper, WORLD_X0 + column, worldY, WORLD_Z0 + row), cell == 'C' ? COAL : AIR, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static CompanionEntity homeCompanionAtTheSouthEndOfTheRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(level);
        companion.setUUID(UUID.randomUUID());
        companion.setTame(true, false);
        companion.setOwnerUUID(UUID.randomUUID());
        BlockPos standingCell = inCave(helper, -1853, 42, 13);
        companion.setHomePos(standingCell, level.dimension());
        companion.setHomeRadius(16);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        companion.setPos(standingCell.getX() + 0.35D, standingCell.getY(), standingCell.getZ() + 0.7D);
        level.addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static double eyeDistanceTo(CompanionEntity companion, BlockPos ore) {
        return companion.getEyePosition().distanceTo(Vec3.atCenterOf(ore));
    }

    @GameTest(template = "empty", batch = "scoutReachTarget", timeoutTicks = 100)
    public static void aHomeCompanionNeverPicksOreJustPastHerEyeReachThatSheCannotWalkCloserTo(GameTestHelper helper) {
        buildCaveWithACrawlSpaceBetweenTheRoomAndTheCoalPit(helper);
        CompanionEntity companion = homeCompanionAtTheSouthEndOfTheRoom(helper);
        BlockPos justOutOfReach = inCave(helper, -1851, 39, 15);
        helper.assertTrue(helper.getLevel().getBlockState(justOutOfReach).is(Blocks.COAL_ORE), "test setup: the coal just out of reach is missing");
        double outOfReachBy = eyeDistanceTo(companion, justOutOfReach) - 5.0D;
        helper.assertTrue(outOfReachBy > 0.0D && outOfReachBy < 0.1D, "test setup: the coal should be just past her eye reach, it is past it by " + outOfReachBy);

        Optional<BlockPos> chosen = CompanionMiningController.findScoutTarget(companion, () -> 0L);

        helper.assertTrue(chosen.isPresent(), "there is coal within her eye reach, so she should have chosen one");
        helper.assertTrue(
                eyeDistanceTo(companion, chosen.get()) <= 5.0D,
                "she chose coal " + eyeDistanceTo(companion, chosen.get()) + " blocks from her eyes, which she can neither mine nor walk closer to"
        );
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "scoutReachMines", timeoutTicks = 900)
    public static void aHomeCompanionMinesTheCoalWithinReachInsteadOfWaitingOnCoalPastHerReach(GameTestHelper helper) {
        buildCaveWithACrawlSpaceBetweenTheRoomAndTheCoalPit(helper);
        CompanionEntity companion = homeCompanionAtTheSouthEndOfTheRoom(helper);
        List<BlockPos> withinReach = List.of(inCave(helper, -1852, 40, 16), inCave(helper, -1851, 40, 16), inCave(helper, -1850, 40, 15));
        for (BlockPos ore : withinReach) {
            helper.assertTrue(helper.getLevel().getBlockState(ore).is(Blocks.COAL_ORE), "test setup: coal within reach is missing");
            helper.assertTrue(eyeDistanceTo(companion, ore) <= 5.0D, "test setup: this coal should be within her eye reach");
        }
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.succeedWhen(() -> {
            long left = withinReach.stream().filter(ore -> helper.getLevel().getBlockState(ore).is(Blocks.COAL_ORE)).count();
            helper.assertTrue(left == 0L, left + " of the 3 coal blocks within her reach were still standing");
        });
    }
}
