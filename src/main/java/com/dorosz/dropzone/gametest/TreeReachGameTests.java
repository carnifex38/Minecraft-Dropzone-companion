package com.dorosz.dropzone.gametest;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.woodcutting.CompanionWoodCuttingController;
import com.dorosz.dropzone.ai.woodcutting.TreeSaplings;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class TreeReachGameTests {
    private TreeReachGameTests() {}

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState LEAVES = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    private static final int PLATFORM_SIZE = 30;
    private static final int FEET_Y = 1;
    private static final int TRUNK_X = 20;
    private static final int TRUNK_Z = 15;
    private static final int TRUNK_HEIGHT = 4;
    private static final int WALL_RADIUS = 5;
    private static final int CLOSEST_STANDING_X = TRUNK_X - WALL_RADIUS - 1;
    private static final int APPROACH_TIMEOUT_TICKS = 100;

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

    private static void buildPlatform(GameTestHelper helper) {
        fill(helper, 0, 0, 0, PLATFORM_SIZE, 0, PLATFORM_SIZE, STONE);
    }

    private static void plantTrunk(GameTestHelper helper, int x, int z, BlockState log) {
        fill(helper, x, 0, z, x, 0, z, DIRT);
        fill(helper, x, FEET_Y, z, x, TRUNK_HEIGHT, z, log);
    }

    private static void wrapTrunkIn(GameTestHelper helper, BlockState wall) {
        for (int x = TRUNK_X - WALL_RADIUS; x <= TRUNK_X + WALL_RADIUS; x++) {
            for (int z = TRUNK_Z - WALL_RADIUS; z <= TRUNK_Z + WALL_RADIUS; z++) {
                if (x != TRUNK_X || z != TRUNK_Z) {
                    fill(helper, x, FEET_Y, z, x, TRUNK_HEIGHT, z, wall);
                }
            }
        }
    }

    private static int countOf(GameTestHelper helper, Block block) {
        int count = 0;
        for (int x = TRUNK_X - WALL_RADIUS; x <= TRUNK_X + WALL_RADIUS; x++) {
            for (int y = FEET_Y; y <= TRUNK_HEIGHT; y++) {
                for (int z = TRUNK_Z - WALL_RADIUS; z <= TRUNK_Z + WALL_RADIUS; z++) {
                    if (helper.getLevel().getBlockState(abs(helper, x, y, z)).is(block)) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private static CompanionEntity woodcutterAt(GameTestHelper helper, int x, int z) {
        ServerLevel level = helper.getLevel();
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(level);
        companion.setUUID(UUID.randomUUID());
        companion.setTame(true, false);
        companion.setOwnerUUID(UUID.randomUUID());
        BlockPos spot = abs(helper, x, FEET_Y, z);
        companion.setHomePos(spot, level.dimension());
        companion.setHomeRadius(16);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.WOOD_CUTTING, true);
        companion.setWorkJobSettings(WorkJob.WOOD_CUTTING, new WorkJobSettings(0, new int[] {0}, new boolean[] {true}));
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));
        companion.setPos(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
        level.addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    @GameTest(template = "empty")
    public static void aTreeWrappedInLeavesTooThickToWalkUpToIsStillChosen(GameTestHelper helper) {
        buildPlatform(helper);
        plantTrunk(helper, TRUNK_X, TRUNK_Z, Blocks.OAK_LOG.defaultBlockState());
        wrapTrunkIn(helper, LEAVES);
        CompanionEntity companion = woodcutterAt(helper, CLOSEST_STANDING_X, TRUNK_Z);

        Optional<BlockPos> chosen = CompanionWoodCuttingController.findScanTarget(companion, helper.getLevel(), () -> 0L);

        helper.assertTrue(chosen.isPresent(), "the nearest she can stand is six blocks from the trunk, but only leaves are between them");
        helper.assertTrue(helper.getLevel().getBlockState(chosen.get()).is(Blocks.OAK_LOG), "the chosen target should be a log of the wrapped tree");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aLeafWrappedTreeComesDownWholeWithTheLeavesStandingAndIsReplanted(GameTestHelper helper) {
        buildPlatform(helper);
        plantTrunk(helper, TRUNK_X, TRUNK_Z, Blocks.OAK_LOG.defaultBlockState());
        wrapTrunkIn(helper, LEAVES);
        int leavesBefore = countOf(helper, Blocks.OAK_LEAVES);
        CompanionEntity companion = woodcutterAt(helper, CLOSEST_STANDING_X, TRUNK_Z);
        Optional<BlockPos> chosen = CompanionWoodCuttingController.findScanTarget(companion, helper.getLevel(), () -> 0L);
        helper.assertTrue(chosen.isPresent(), "test setup: the wrapped tree should be chosen");
        companion.getWoodCuttingState().setTarget(chosen.get());

        CompanionWoodCuttingController.tick(companion);
        helper.assertFalse(companion.getWoodCuttingState().isFelling(), "she must walk as close as the leaves allow before she chops");
        companion.getNavigation().stop();
        CompanionWoodCuttingController.tick(companion);
        for (int tick = 0; tick < TRUNK_HEIGHT && companion.getWoodCuttingState().isFelling(); tick++) {
            CompanionWoodCuttingController.tick(companion);
        }

        for (int y = FEET_Y + 1; y <= TRUNK_HEIGHT; y++) {
            helper.assertTrue(helper.getLevel().getBlockState(abs(helper, TRUNK_X, y, TRUNK_Z)).isAir(), "trunk log at height " + y + " was not chopped");
        }
        helper.assertValueEqual(countOf(helper, Blocks.OAK_LEAVES), leavesBefore, "the leaves around the trunk must be left standing");
        helper.assertTrue(
                helper.getLevel().getBlockState(abs(helper, TRUNK_X, FEET_Y, TRUNK_Z)).is(Blocks.OAK_SAPLING),
                "the felled tree's base should be replanted with its own sapling"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aTreeBehindAStoneWallIsNotChoppedThroughItAndTheWholeTreeIsRemembered(GameTestHelper helper) {
        buildPlatform(helper);
        plantTrunk(helper, TRUNK_X, TRUNK_Z, Blocks.OAK_LOG.defaultBlockState());
        wrapTrunkIn(helper, STONE);
        CompanionEntity companion = woodcutterAt(helper, CLOSEST_STANDING_X, TRUNK_Z);

        Optional<BlockPos> chosen = CompanionWoodCuttingController.findScanTarget(companion, helper.getLevel(), () -> 0L);

        helper.assertTrue(chosen.isEmpty(), "only leaves are ignored; a stone wall between her and the trunk must still stop her");
        for (int y = FEET_Y; y <= TRUNK_HEIGHT; y++) {
            helper.assertTrue(
                    companion.getWoodCuttingState().failedTargets().isRecentlyFailed(abs(helper, TRUNK_X, y, TRUNK_Z)),
                    "the log at height " + y + " should be remembered as failed together with the rest of its tree"
            );
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void givingUpOnAnApproachRemembersEveryLogOfTheTree(GameTestHelper helper) {
        buildPlatform(helper);
        plantTrunk(helper, TRUNK_X, TRUNK_Z, Blocks.OAK_LOG.defaultBlockState());
        wrapTrunkIn(helper, STONE);
        CompanionEntity companion = woodcutterAt(helper, CLOSEST_STANDING_X, TRUNK_Z);
        companion.getWoodCuttingState().setTarget(abs(helper, TRUNK_X, FEET_Y + 1, TRUNK_Z));

        for (int tick = 0; tick < APPROACH_TIMEOUT_TICKS + 5; tick++) {
            CompanionWoodCuttingController.tick(companion);
        }

        helper.assertTrue(companion.getWoodCuttingState().targetPos() == null, "she should have given up on the walled-in tree");
        for (int y = FEET_Y; y <= TRUNK_HEIGHT; y++) {
            helper.assertTrue(
                    companion.getWoodCuttingState().failedTargets().isRecentlyFailed(abs(helper, TRUNK_X, y, TRUNK_Z)),
                    "the log at height " + y + " should be remembered as failed, not only the one she walked toward"
            );
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aGroveTreeWrappedInLeavesIsStillClaimedAndTargeted(GameTestHelper helper) {
        buildPlatform(helper);
        plantTrunk(helper, TRUNK_X, TRUNK_Z, Blocks.OAK_LOG.defaultBlockState());
        wrapTrunkIn(helper, LEAVES);
        BlockPos markerPos = abs(helper, TRUNK_X, FEET_Y, TRUNK_Z + 1);
        helper.getLevel().setBlockAndUpdate(
                markerPos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
        );
        CompanionEntity companion = woodcutterAt(helper, CLOSEST_STANDING_X, TRUNK_Z);
        companion.setWorkJobSettings(WorkJob.WOOD_CUTTING, new WorkJobSettings(0, new int[] {0}, new boolean[] {false}));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
            helper.assertTrue(site != null, "test setup: the marker block entity is missing");
            companion.setOnGround(true);
            site.setCategory(WorkJob.WOOD_CUTTING);
            site.setGroveWidth(3);
            site.setGroveLength(3);
            BlockPos trunkBase = abs(helper, TRUNK_X, FEET_Y, TRUNK_Z);
            helper.assertTrue(helper.getLevel().getBlockState(trunkBase).is(Blocks.OAK_LOG), "test setup: the trunk is missing");
            helper.assertTrue(companion.canProbePathNow(), "test setup: she must be able to search for a path, or the reach check turns optimistic");
            helper.assertTrue(
                    companion.getEyePosition().distanceTo(Vec3.atCenterOf(trunkBase)) > 5.0D,
                    "test setup: the trunk must be out of her eye reach, she is at " + companion.position()
            );

            helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "the Grove's tree is wrapped in leaves but only leaves are in the way");
            helper.assertTrue(site.isClaimedBy(companion), "she should have claimed the Grove");
            BlockPos target = companion.getWoodCuttingState().targetPos();
            helper.assertTrue(target != null && helper.getLevel().getBlockState(target).is(Blocks.OAK_LOG), "her target should be a log of the wrapped tree");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aFelledDarkOakGiantIsReplantedWithFourSaplingsOfItsOwnSpecies(GameTestHelper helper) {
        buildPlatform(helper);
        BlockState darkOak = Blocks.DARK_OAK_LOG.defaultBlockState();
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                fill(helper, TRUNK_X + dx, 0, TRUNK_Z + dz, TRUNK_X + dx, 0, TRUNK_Z + dz, DIRT);
                fill(helper, TRUNK_X + dx, FEET_Y, TRUNK_Z + dz, TRUNK_X + dx, FEET_Y + 2, TRUNK_Z + dz, darkOak);
            }
        }
        CompanionEntity companion = woodcutterAt(helper, TRUNK_X - 2, TRUNK_Z);
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.OAK_SAPLING, 2));

        helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "the giant should be targeted");
        for (int tick = 0; tick < 30 && CompanionWoodCuttingController.isActive(companion); tick++) {
            CompanionWoodCuttingController.tick(companion);
        }

        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                helper.assertTrue(
                        helper.getLevel().getBlockState(abs(helper, TRUNK_X + dx, FEET_Y, TRUNK_Z + dz)).is(Blocks.DARK_OAK_SAPLING),
                        "each of the four trunk cells should be replanted with a dark oak sapling"
                );
            }
        }
        helper.assertValueEqual(
                companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE).getCount(), 2, "free-roam replanting must not spend the saplings she carries"
        );
        helper.assertFalse(AssignedStorage.hasInCargo(companion, Items.DARK_OAK_SAPLING), "the trees' own saplings are planted, not carried");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyVanillaTrunkFormFindsItsSaplingAndNothingElseDoes(GameTestHelper helper) {
        Block[][] trunkToSapling = {
            {Blocks.OAK_LOG, Blocks.OAK_SAPLING}, {Blocks.STRIPPED_OAK_LOG, Blocks.OAK_SAPLING}, {Blocks.OAK_WOOD, Blocks.OAK_SAPLING},
            {Blocks.STRIPPED_OAK_WOOD, Blocks.OAK_SAPLING}, {Blocks.SPRUCE_LOG, Blocks.SPRUCE_SAPLING}, {Blocks.BIRCH_LOG, Blocks.BIRCH_SAPLING},
            {Blocks.JUNGLE_LOG, Blocks.JUNGLE_SAPLING}, {Blocks.ACACIA_LOG, Blocks.ACACIA_SAPLING}, {Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_SAPLING},
            {Blocks.DARK_OAK_WOOD, Blocks.DARK_OAK_SAPLING}, {Blocks.CHERRY_LOG, Blocks.CHERRY_SAPLING},
            {Blocks.STRIPPED_CHERRY_WOOD, Blocks.CHERRY_SAPLING}
        };
        for (Block[] pair : trunkToSapling) {
            helper.assertValueEqual(TreeSaplings.saplingFor(pair[0]), Optional.of(pair[1]), "the sapling for " + pair[0]);
        }
        for (Block notATree : new Block[] {Blocks.MANGROVE_LOG, Blocks.CRIMSON_STEM, Blocks.WARPED_HYPHAE, Blocks.OAK_PLANKS, Blocks.OAK_LEAVES, Blocks.STONE}) {
            helper.assertTrue(TreeSaplings.saplingFor(notATree).isEmpty(), notATree + " has no sapling she can plant");
        }
        helper.assertTrue(TreeSaplings.isReplantableSapling(new ItemStack(Items.BIRCH_SAPLING)), "a birch sapling is replantable cargo");
        helper.assertFalse(TreeSaplings.isReplantableSapling(new ItemStack(Items.MANGROVE_PROPAGULE)), "a mangrove propagule is not replanted, so it is not reserved");
        helper.assertFalse(TreeSaplings.isReplantableSapling(new ItemStack(Items.OAK_LOG)), "a log is not a sapling");
        helper.assertFalse(TreeSaplings.isReplantable(Blocks.AZALEA), "azalea is not a tree sapling");
        helper.succeed();
    }
}
