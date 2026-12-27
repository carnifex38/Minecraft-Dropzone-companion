package com.dorosz.dropzone.gametest;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.sparring.ModSparring;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class SparringBellPathfindingGameTests {
    private SparringBellPathfindingGameTests() {}

    @GameTest(template = "empty")
    public static void aCompanionsRouteGoesAroundASparringBellStandingInItsWay(GameTestHelper helper) {
        for (BlockPos floor : BlockPos.betweenClosed(new BlockPos(8, 1, 8), new BlockPos(16, 1, 14))) {
            helper.setBlock(floor, Blocks.STONE);
        }
        BlockPos bell = new BlockPos(12, 2, 11);
        helper.setBlock(bell, ModSparring.SPARRING_BELL.get());
        BlockPos bellInTheWorld = helper.absolutePos(bell);

        CompanionEntity companion = helper.spawn(ModEntityTypes.COMPANION.get(), new BlockPos(9, 2, 11));
        companion.setOnGround(true);

        helper.runAfterDelay(2, () -> {
            Path path = companion.getNavigation().createPath(helper.absolutePos(new BlockPos(15, 2, 11)), 0);
            helper.assertTrue(path != null && path.canReach(), "the companion found no route to the far side of the bell");
            for (int i = 0; i < path.getNodeCount(); i++) {
                BlockPos step = path.getNode(i).asBlockPos();
                helper.assertFalse(
                        step.getX() == bellInTheWorld.getX() && step.getZ() == bellInTheWorld.getZ() && step.getY() == bellInTheWorld.getY(),
                        "the route walks through the bell's own block at step " + i
                );
            }
            helper.succeed();
        });
    }
}
