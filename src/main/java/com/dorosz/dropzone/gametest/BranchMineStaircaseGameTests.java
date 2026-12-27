package com.dorosz.dropzone.gametest;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.mining.BranchBuildState;
import com.dorosz.dropzone.ai.mining.DigBuildPhase;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.worksite.BranchGeometry;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.TunnelGeometry;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class BranchMineStaircaseGameTests {
    private BranchMineStaircaseGameTests() {}

    private static final int TICKS_ALLOWED = 6000;
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int MORNING = 1000;
    private static final int ROCK_BESIDE_THE_MINE = 11;
    private static final int ROCK_BELOW_THE_MARKER = 24;
    private static final int ROCK_ABOVE_THE_MARKER = 7;
    private static final float DEEPEST_HARMLESS_FALL = 3.0F;

    private static final class Watch {
        int floorBeingDug;
        float fallLastTick;
        float deepestFall;
        float healthLost;
        float healthLastTick;
        String floorDugBeforeItsStairs;
        boolean finished;
    }

    @GameTest(template = "empty", batch = "branchMineThreeLowFloors", timeoutTicks = TICKS_ALLOWED + 100)
    public static void aWalkingCompanionFinishesEachFlightBeforeItDigsTheFloorBelowWithLowFloors(GameTestHelper helper) {
        digAWholeBranchMine(helper, 1, 2, 3, 3);
    }

    @GameTest(template = "empty", batch = "branchMineTwoTallFloors", timeoutTicks = TICKS_ALLOWED + 100)
    public static void aWalkingCompanionFinishesEachFlightBeforeItDigsTheFloorBelowWithTallFloors(GameTestHelper helper) {
        digAWholeBranchMine(helper, 1, 4, 3, 2);
    }

    private static void digAWholeBranchMine(GameTestHelper helper, int width, int height, int length, int floors) {
        ServerLevel level = helper.getLevel();
        level.getServer().tickRateManager().requestGameToSprint(TICKS_ALLOWED + 100);
        level.setDayTime(MORNING);
        BlockPos marker = helper.absolutePos(new BlockPos(12, 24, 6));
        fillTheHillside(level, marker);
        level.setBlockAndUpdate(marker, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.NORTH));

        UUID owner = UUID.randomUUID();
        CompanionEntity companion = homeMiner(level, owner, marker.offset(2, 0, -2));
        Watch watch = new Watch();
        watch.healthLastTick = companion.getHealth();

        helper.runAfterDelay(2, () -> {
            WorkSiteMarkerBlockEntity site = siteAt(level, marker);
            site.setPlacedBy(owner);
            site.setMiningTask(WorkSiteJobType.BRANCH);
            site.setWidth(width);
            site.setHeight(height);
            site.setLength(length);
            site.setFloorCount(floors);
            site.setBranchesPerFloor(1);
        });

        helper.onEachTick(() -> {
            if (helper.getTick() < 4 || watch.finished) {
                return;
            }
            level.setDayTime(MORNING);
            WorkSiteMarkerBlockEntity site = siteAt(level, marker);
            BranchBuildState build = companion.getMiningState().branchBuildState();
            if (build != null && build.phase() == DigBuildPhase.DIGGING && build.floorIndex() > watch.floorBeingDug) {
                watch.floorBeingDug = build.floorIndex();
                int unfinished = unfinishedStairCellsDownTo(site, level, BranchGeometry.floorOrigin(site, build.floorIndex()).getY());
                if (unfinished > 0 && watch.floorDugBeforeItsStairs == null) {
                    watch.floorDugBeforeItsStairs = "floor " + build.floorIndex() + " with " + unfinished + " stair cells unfinished above it";
                }
            }
            if (watch.fallLastTick > 0.0F && companion.fallDistance == 0.0F) {
                watch.deepestFall = Math.max(watch.deepestFall, watch.fallLastTick);
            }
            watch.fallLastTick = companion.fallDistance;
            watch.healthLost += Math.max(0.0F, watch.healthLastTick - companion.getHealth());
            watch.healthLastTick = companion.getHealth();

            if (!site.isComplete() && helper.getTick() < TICKS_ALLOWED) {
                return;
            }
            watch.finished = true;
            level.getServer().tickRateManager().stopSprinting();
            helper.assertTrue(site.isComplete(), "the mine was not finished in " + TICKS_ALLOWED + " ticks; the companion stopped at " + companion.blockPosition());
            helper.assertTrue(watch.floorDugBeforeItsStairs == null, "the companion began digging " + watch.floorDugBeforeItsStairs);
            helper.assertValueEqual(watch.floorBeingDug, floors - 1, "the last floor the companion dug");
            helper.assertValueEqual(
                    unfinishedStairCellsDownTo(site, level, BranchGeometry.staircaseColumn(site).min().getY()), 0, "stair cells left unfinished in the whole staircase"
            );
            helper.assertTrue(watch.healthLost == 0.0F, "the companion lost " + watch.healthLost + " health digging the mine");
            helper.assertTrue(watch.deepestFall <= DEEPEST_HARMLESS_FALL, "the companion fell " + watch.deepestFall + " blocks");
            for (int floor = 1; floor < floors; floor++) {
                BlockPos upper = BranchGeometry.floorOrigin(site, floor - 1).relative(TunnelGeometry.forward(site), 1);
                BlockPos lower = BranchGeometry.floorOrigin(site, floor).relative(TunnelGeometry.forward(site), 1);
                helper.assertTrue(walks(companion, upper, lower), "no walk down from floor " + (floor - 1) + " to floor " + floor);
                helper.assertTrue(walks(companion, lower, upper), "no walk up from floor " + floor + " to floor " + (floor - 1));
            }
            companion.discard();
            helper.succeed();
        });
    }

    private static void fillTheHillside(ServerLevel level, BlockPos marker) {
        for (int x = marker.getX() - ROCK_BESIDE_THE_MINE; x <= marker.getX() + ROCK_BESIDE_THE_MINE; x++) {
            for (int z = marker.getZ() - 4; z <= marker.getZ() + ROCK_BESIDE_THE_MINE; z++) {
                for (int y = marker.getY() - ROCK_BELOW_THE_MARKER; y <= marker.getY() + ROCK_ABOVE_THE_MARKER; y++) {
                    boolean clearingInFrontOfTheMine = z <= marker.getZ() && y >= marker.getY() && y <= marker.getY() + 4;
                    level.setBlock(new BlockPos(x, y, z), clearingInFrontOfTheMine ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState(), PLACE_FLAGS);
                }
            }
        }
    }

    private static CompanionEntity homeMiner(ServerLevel level, UUID owner, BlockPos home) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(level);
        if (companion == null) {
            throw new GameTestAssertException("companion entity creation failed");
        }
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(owner);
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, level.dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setWorkRadius(32);
        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(0, new int[] {0}, new boolean[] {false}));
        companion.getInventory().setItem(0, new ItemStack(Items.NETHERITE_PICKAXE));
        level.addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static WorkSiteMarkerBlockEntity siteAt(ServerLevel level, BlockPos marker) {
        if (level.getBlockEntity(marker) instanceof WorkSiteMarkerBlockEntity site) {
            return site;
        }
        throw new GameTestAssertException("the Work Site marker at " + marker + " is gone");
    }

    private static int unfinishedStairCellsDownTo(WorkSiteMarkerBlockEntity site, ServerLevel level, int lowestY) {
        TunnelGeometry.Bounds column = BranchGeometry.staircaseColumn(site);
        int unfinished = 0;
        for (BlockPos pos : BlockPos.betweenClosed(column.min().atY(lowestY), column.max())) {
            if (!BranchGeometry.staircaseCellAlreadyMatchesExpected(site, level, pos, Blocks.COBBLESTONE)) {
                unfinished++;
            }
        }
        return unfinished;
    }

    private static boolean walks(CompanionEntity companion, BlockPos from, BlockPos to) {
        companion.setPos(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
        Path path = companion.getNavigation().createPath(to, 0);
        return path != null && path.canReach();
    }
}
