package com.dorosz.dropzone.gametest;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.mining.CompanionOpportunisticMiningGoal;
import com.dorosz.dropzone.ai.mining.FailedTargetTracker;
import com.dorosz.dropzone.ai.formation.FormationResolver;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class FollowMiningVeinGameTests {
    private FollowMiningVeinGameTests() {}

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final int VEIN_SIZE = 17;

    private static BlockPos abs(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

    private static void fill(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        ServerLevel level = helper.getLevel();
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    level.setBlock(abs(helper, x, y, z), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static void aFollowingCompanionMinesTheWholeVeinAlongsideItsStandingOwner(GameTestHelper helper, long veinSeed) {
        ServerLevel level = helper.getLevel();
        fill(helper, 0, -4, 0, 62, 14, 24, STONE);
        fill(helper, 2, 2, 10, 60, 4, 12, AIR);
        OreConfiguration config = new OreConfiguration(new BlockMatchTest(Blocks.STONE), Blocks.COAL_ORE.defaultBlockState(), VEIN_SIZE);
        Feature.ORE.place(config, level, level.getChunkSource().getGenerator(), RandomSource.create(veinSeed), abs(helper, 30, 3, 13));
        int corridorFloorY = abs(helper, 0, 2, 0).getY();
        Set<BlockPos> vein = new HashSet<>();
        for (BlockPos pos : BlockPos.betweenClosed(abs(helper, 20, -4, 12), abs(helper, 40, 14, 24))) {
            if (!level.getBlockState(pos).is(Blocks.COAL_ORE)) {
                continue;
            }
            if (pos.getY() < corridorFloorY) {
                level.setBlock(pos, STONE, Block.UPDATE_CLIENTS);
            } else {
                vein.add(pos.immutable());
            }
        }
        helper.assertTrue(vein.size() >= 5, "test setup: the generated vein should have at least five blocks above the corridor floor, it has " + vein.size());

        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ownerSpot = abs(helper, 29, 2, 11);
        owner.setPos(ownerSpot.getX() + 0.5D, ownerSpot.getY(), ownerSpot.getZ() + 0.5D);
        owner.setOnGround(true);
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(level);
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        BlockPos start = abs(helper, 27, 2, 11);
        companion.setPos(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
        companion.setMode(CompanionMode.FOLLOW);
        companion.setWorkJobSettings(
                WorkJob.MINING,
                companion.getWorkJobSettings(WorkJob.MINING)
                        .withTaskToggle(WorkJob.MINING, CompanionOpportunisticMiningGoal.WHILE_FOLLOWING_TOGGLE_INDEX, true)
        );
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        level.addFreshEntity(companion);
        companion.setOnGround(true);
        helper.onEachTick(() -> FormationResolver.recordOwnerStep(owner));
        helper.runAtTickTime(10, () -> helper.assertTrue(companion.tickCount > 0, "the companion is not being ticked, so the test cannot show anything"));
        helper.succeedWhen(() -> {
            long left = vein.stream().filter(pos -> level.getBlockState(pos).is(Blocks.COAL_ORE)).count();
            helper.assertTrue(left == 0L, left + " of " + vein.size() + " ore blocks of the vein were left standing beside her owner");
        });
    }

    @GameTest(template = "empty", batch = "followVein5", timeoutTicks = 1500)
    public static void aFollowingCompanionMinesAllOfAnExposedVeinBesideItsOwnerSeed5(GameTestHelper helper) {
        aFollowingCompanionMinesTheWholeVeinAlongsideItsStandingOwner(helper, 5L);
    }

    @GameTest(template = "empty", batch = "followVein6", timeoutTicks = 1500)
    public static void aFollowingCompanionMinesAllOfAnExposedVeinBesideItsOwnerSeed6(GameTestHelper helper) {
        aFollowingCompanionMinesTheWholeVeinAlongsideItsStandingOwner(helper, 6L);
    }

    @GameTest(template = "empty")
    public static void miningABlockForgetsFailedMarksAroundItIncludingTheCornerTwoBlocksAway(GameTestHelper helper) {
        FailedTargetTracker tracker = new FailedTargetTracker();
        BlockPos mined = abs(helper, 5, 5, 5);
        BlockPos beside = mined.offset(1, 0, 0);
        BlockPos twoAwayCorner = mined.offset(2, -2, 2);
        tracker.recordFailure(beside);
        tracker.recordFailure(twoAwayCorner);
        helper.assertTrue(tracker.isRecentlyFailed(beside) && tracker.isRecentlyFailed(twoAwayCorner), "test setup: both failures should be remembered");

        tracker.forgetAround(mined);

        helper.assertFalse(tracker.isRecentlyFailed(beside), "the block beside the mined one should be forgotten");
        helper.assertFalse(tracker.isRecentlyFailed(twoAwayCorner), "the corner two blocks away on every axis should be forgotten");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningABlockLeavesFailedMarksMoreThanTwoBlocksAwayAlone(GameTestHelper helper) {
        FailedTargetTracker tracker = new FailedTargetTracker();
        BlockPos mined = abs(helper, 5, 5, 5);
        BlockPos threeAway = mined.offset(3, 0, 0);
        BlockPos farBelow = mined.offset(0, -3, 0);
        tracker.recordFailure(threeAway);
        tracker.recordFailure(farBelow);

        tracker.forgetAround(mined);

        helper.assertTrue(tracker.isRecentlyFailed(threeAway), "a failure three blocks away has nothing to do with the mined block");
        helper.assertTrue(tracker.isRecentlyFailed(farBelow), "a failure three blocks below has nothing to do with the mined block");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void forgettingFailedMarksAlsoClearsTheStrikeCount(GameTestHelper helper) {
        FailedTargetTracker tracker = new FailedTargetTracker();
        BlockPos mined = abs(helper, 5, 5, 5);
        BlockPos beside = mined.offset(0, 0, -1);
        for (int attempt = 0; attempt < 3; attempt++) {
            tracker.recordFailure(beside);
        }
        helper.assertTrue(tracker.isPermanentlyFailed(beside), "test setup: three failures should make the position permanently failed");

        tracker.forgetAround(mined);

        helper.assertFalse(tracker.isPermanentlyFailed(beside), "mining a neighbour changes what can be reached, so the strike count starts over");
        helper.succeed();
    }
}
