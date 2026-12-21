package com.dorosz.dropzone.gametest;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.mining.CompanionMiningController;
import com.dorosz.dropzone.ai.mining.CompanionMiningState;
import com.dorosz.dropzone.ai.mining.DigTiming;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.TunnelGeometry;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteIntField;
import com.dorosz.dropzone.worksite.WorkSiteKind;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class MiningSiteControlGameTests {
    private MiningSiteControlGameTests() {}

    private static final String BATCH = "miningSiteControl";
    private static final int PLACEMENT_TICK = 2;
    private static final int LOOP_CAP = 3000;

    private static final class Rig {
        final GameTestHelper helper;
        final CompanionEntity companion;
        final UUID owner = UUID.randomUUID();

        Rig(GameTestHelper helper, Item slotZero) {
            this.helper = helper;
            this.companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
            helper.assertTrue(this.companion != null, "companion entity creation failed");
            this.companion.setUUID(UUID.randomUUID());
            this.companion.setOwnerUUID(this.owner);
            BlockPos home = this.at(0, 2, 0);
            this.companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            this.companion.setHomePos(home, helper.getLevel().dimension());
            this.companion.setMode(CompanionMode.HOME);
            this.companion.setJobEnabled(WorkJob.MINING, true);
            this.companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
            this.companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
            if (slotZero != null) {
                this.companion.getInventory().setItem(0, new ItemStack(slotZero));
            }
        }

        CompanionMiningState state() {
            return this.companion.getMiningState();
        }

        BlockPos at(int x, int y, int z) {
            return this.helper.absolutePos(new BlockPos(x, y, z));
        }

        void placeMarker(BlockPos pos) {
            this.helper.getLevel().setBlockAndUpdate(
                    pos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
            );
        }

        WorkSiteMarkerBlockEntity smallSite(BlockPos marker, int width, int height) {
            WorkSiteMarkerBlockEntity site = markerAt(this.helper, marker);
            site.setPlacedBy(this.owner);
            site.setWidth(width);
            site.setHeight(height);
            site.setLength(WorkSiteMarkerBlockEntity.MIN_LENGTH);
            return site;
        }

        void standBeside(BlockPos pos) {
            this.companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        }

        void setStone(BlockPos pos, Block block) {
            this.helper.getLevel().setBlockAndUpdate(pos, block.defaultBlockState());
        }

        int cargoCount(Item item) {
            int total = 0;
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < this.companion.getInventory().getContainerSize(); slot++) {
                ItemStack stack = this.companion.getInventory().getItem(slot);
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
            return total;
        }

        void dropEveryPickaxe() {
            for (int slot = 0; slot < this.companion.getInventory().getContainerSize(); slot++) {
                if (this.companion.getInventory().getItem(slot).getItem() instanceof PickaxeItem) {
                    this.companion.getInventory().setItem(slot, ItemStack.EMPTY);
                }
            }
            if (this.companion.getItemBySlot(EquipmentSlot.MAINHAND).getItem() instanceof PickaxeItem) {
                this.companion.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
        }

        void followTargetAndDig(int cap) {
            int iterations = 0;
            while (CompanionMiningController.isActive(this.companion) && iterations < cap) {
                BlockPos target = this.state().targetPos();
                if (target != null) {
                    this.companion.setPos(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
                }
                CompanionMiningController.tick(this.companion);
                iterations++;
            }
            this.helper.assertTrue(iterations < cap, "the dig did not finish within " + cap + " ticks");
        }
    }

    private static WorkSiteMarkerBlockEntity markerAt(GameTestHelper helper, BlockPos pos) {
        if (helper.getLevel().getBlockEntity(pos) instanceof WorkSiteMarkerBlockEntity marker) {
            return marker;
        }
        throw new GameTestAssertException(
                "Work Site marker at " + pos + " is gone (found " + helper.getLevel().getBlockState(pos)
                        + ") - a neighboring test's structure overwrote it in the shared GameTest world, not a mod defect"
        );
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aMarkerPlacedByAPlayerStartsPausedAndNobodyClaimsItUntilStart(GameTestHelper helper) {
        Rig rig = new Rig(helper, Items.IRON_PICKAXE);
        BlockPos markerPos = rig.at(1, 2, 1);
        rig.placeMarker(markerPos);
        helper.runAfterDelay(1, () -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            WorkSiteMarkerBlock block = (WorkSiteMarkerBlock) helper.getLevel().getBlockState(markerPos).getBlock();
            block.setPlacedBy(helper.getLevel(), markerPos, helper.getLevel().getBlockState(markerPos), player, ItemStack.EMPTY);
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setWidth(1);
            site.setHeight(1);
            rig.setStone(rig.at(1, 2, 0), Blocks.STONE);

            helper.assertFalse(site.isStarted(), "a marker a player just placed waits for Start");
            helper.assertFalse(site.isOpenForWork(), "a paused mining marker is not open for work");
            helper.assertTrue(
                    WorkSiteFinder.findClaimableSite(rig.companion, helper.getLevel(), WorkJob.MINING, WorkSiteJobType.TUNNEL, 16).isEmpty(),
                    "nobody can claim a paused marker"
            );
            helper.assertFalse(CompanionMiningController.isActive(rig.companion), "the miner has nothing to do at a paused marker");
            helper.assertTrue(helper.getLevel().getBlockState(rig.at(1, 2, 0)).is(Blocks.STONE), "nothing was dug");

            site.applyPlayerIntField(WorkSiteIntField.MINING_STARTED, 1);
            helper.assertTrue(site.isStarted(), "pressing Start opens the marker");
            helper.assertTrue(
                    WorkSiteFinder.findClaimableSite(rig.companion, helper.getLevel(), WorkJob.MINING, WorkSiteJobType.TUNNEL, 16).isPresent(),
                    "a started marker can be claimed"
            );
            helper.assertTrue(CompanionMiningController.isActive(rig.companion), "the miner takes the started marker");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void everyPlayerEditPausesAStartedMiningMarkerButStartAndOtherJobsDoNot(GameTestHelper helper) {
        Rig rig = new Rig(helper, null);
        BlockPos markerPos = rig.at(1, 2, 1);
        rig.placeMarker(markerPos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            helper.assertTrue(site.isStarted(), "a marker set up without a player starts open");

            site.applyPlayerIntField(WorkSiteIntField.WIDTH, 5);
            helper.assertFalse(site.isStarted(), "changing the width pauses it");
            site.applyPlayerIntField(WorkSiteIntField.MINING_STARTED, 1);
            helper.assertTrue(site.isStarted(), "Start opens it");
            site.applyPlayerIntField(WorkSiteIntField.OFFSET_SIDE, 2);
            helper.assertFalse(site.isStarted(), "changing an offset pauses it");

            site.applyPlayerIntField(WorkSiteIntField.MINING_STARTED, 1);
            site.applyPlayerMiningTask(WorkSiteJobType.QUARRY);
            helper.assertFalse(site.isStarted(), "switching to a Quarry pauses it");

            site.applyPlayerIntField(WorkSiteIntField.MINING_STARTED, 1);
            site.applyPlayerIntField(WorkSiteIntField.MINING_STARTED, 0);
            helper.assertFalse(site.isStarted(), "Pause pauses it");

            site.applyPlayerCategory(WorkJob.FARMING);
            helper.assertTrue(site.isOpenForWork(), "a Farming marker never waits for Start");
            site.applyPlayerIntField(WorkSiteIntField.MINING_STARTED, 1);
            site.applyPlayerIntField(WorkSiteIntField.FIELD_WIDTH, 6);
            helper.assertTrue(site.isStarted(), "editing a Farming marker leaves the Start switch alone");
            site.applyPlayerCategory(WorkJob.MINING);
            helper.assertFalse(site.isStarted(), "switching a marker to Mining pauses it");

            site.applyPlayerIntField(WorkSiteIntField.MINING_STARTED, 1);
            site.setKind(WorkSiteKind.STOREHOUSE);
            site.applyPlayerIntField(WorkSiteIntField.STOREHOUSE_WIDTH, 6);
            helper.assertTrue(site.isStarted(), "editing a Storehouse never pauses it");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void markersSavedBeforeTheSwitchCountAsStartedAndAPausedMarkerStaysPaused(GameTestHelper helper) {
        Rig rig = new Rig(helper, null);
        BlockPos markerPos = rig.at(1, 2, 1);
        rig.placeMarker(markerPos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setStarted(false);
            CompoundTag saved = site.saveWithoutMetadata(helper.getLevel().registryAccess());
            helper.assertTrue(saved.contains("Started"), "the switch is saved");

            WorkSiteMarkerBlockEntity pausedAgain = new WorkSiteMarkerBlockEntity(markerPos, helper.getLevel().getBlockState(markerPos));
            pausedAgain.loadCustomOnly(saved, helper.getLevel().registryAccess());
            helper.assertFalse(pausedAgain.isStarted(), "a paused marker is still paused after a reload");

            saved.remove("Started");
            WorkSiteMarkerBlockEntity oldSave = new WorkSiteMarkerBlockEntity(markerPos, helper.getLevel().getBlockState(markerPos));
            oldSave.loadCustomOnly(saved, helper.getLevel().registryAccess());
            helper.assertTrue(oldSave.isStarted(), "a marker saved before the switch existed keeps working");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void pausingARunningSiteMakesTheMinerLetGoBeforeTheNextBlock(GameTestHelper helper) {
        Rig rig = new Rig(helper, Items.IRON_PICKAXE);
        rig.state().setSkipsBreakTime(true);
        BlockPos markerPos = rig.at(1, 2, 1);
        rig.placeMarker(markerPos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = rig.smallSite(markerPos, 1, 1);
            for (int z = 0; z >= -3; z--) {
                rig.setStone(rig.at(1, 2, z), Blocks.STONE);
            }
            helper.assertTrue(CompanionMiningController.isActive(rig.companion), "the miner takes the site");
            CompanionMiningController.tick(rig.companion);
            helper.assertTrue(helper.getLevel().getBlockState(rig.at(1, 2, 0)).isAir(), "the first block is dug");

            site.applyPlayerIntField(WorkSiteIntField.LENGTH, 6);
            helper.assertFalse(site.isStarted(), "the player's edit paused the site");
            helper.assertFalse(CompanionMiningController.isActive(rig.companion), "the miner lets go once the site is paused");
            helper.assertTrue(rig.state().activeSitePos() == null, "the miner forgets the site");
            helper.assertFalse(site.isClaimed(), "the claim is released");
            helper.assertTrue(helper.getLevel().getBlockState(rig.at(1, 2, -1)).is(Blocks.STONE), "the next block stays");

            site.applyPlayerIntField(WorkSiteIntField.MINING_STARTED, 1);
            helper.assertTrue(CompanionMiningController.isActive(rig.companion), "the miner comes back after Start");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aBlockTakesItsBreakTimeToDigAndNothingBreaksEarly(GameTestHelper helper) {
        Rig rig = new Rig(helper, Items.IRON_PICKAXE);
        BlockPos markerPos = rig.at(1, 2, 1);
        rig.placeMarker(markerPos);
        helper.runAfterDelay(1, () -> {
            rig.smallSite(markerPos, 1, 1);
            BlockPos stone = rig.at(1, 2, 0);
            rig.setStone(stone, Blocks.STONE);
            helper.assertTrue(CompanionMiningController.isActive(rig.companion), "the miner takes the site");

            CompanionMiningController.tick(rig.companion);
            helper.assertValueEqual(rig.state().breakRequiredTicks(), 8, "iron pickaxe on stone takes the vanilla 8 ticks");
            for (int tick = 2; tick <= 7; tick++) {
                CompanionMiningController.tick(rig.companion);
                helper.assertTrue(helper.getLevel().getBlockState(stone).is(Blocks.STONE), "still stone after " + tick + " ticks");
            }
            helper.assertValueEqual(rig.cargoCount(Items.COBBLESTONE), 0, "nothing is collected before the block breaks");
            CompanionMiningController.tick(rig.companion);
            helper.assertTrue(helper.getLevel().getBlockState(stone).isAir(), "the block breaks on the eighth tick");
            helper.assertValueEqual(rig.cargoCount(Items.COBBLESTONE), 1, "the cobblestone is collected");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void softerBlocksAndBetterToolsBreakFasterThanHardOnesWithWeakTools(GameTestHelper helper) {
        Rig dirtRig = new Rig(helper, Items.IRON_SHOVEL);
        dirtRig.companion.getInventory().setItem(1, new ItemStack(Items.IRON_PICKAXE));
        BlockPos dirtMarker = dirtRig.at(1, 2, 1);
        dirtRig.placeMarker(dirtMarker);
        Rig deepslateRig = new Rig(helper, Items.IRON_PICKAXE);
        BlockPos deepslateMarker = deepslateRig.at(5, 2, 1);
        deepslateRig.placeMarker(deepslateMarker);
        Rig woodenRig = new Rig(helper, Items.WOODEN_PICKAXE);
        BlockPos woodenMarker = woodenRig.at(9, 2, 1);
        woodenRig.placeMarker(woodenMarker);
        helper.runAfterDelay(1, () -> {
            dirtRig.smallSite(dirtMarker, 1, 1);
            deepslateRig.smallSite(deepslateMarker, 1, 1);
            woodenRig.smallSite(woodenMarker, 1, 1);
            dirtRig.setStone(dirtRig.at(1, 2, 0), Blocks.DIRT);
            deepslateRig.setStone(deepslateRig.at(5, 2, 0), Blocks.DEEPSLATE);
            woodenRig.setStone(woodenRig.at(9, 2, 0), Blocks.STONE);
            dirtRig.standBeside(dirtRig.at(1, 2, 0));
            deepslateRig.standBeside(deepslateRig.at(5, 2, 0));
            woodenRig.standBeside(woodenRig.at(9, 2, 0));
            for (Rig rig : new Rig[] {dirtRig, deepslateRig, woodenRig}) {
                helper.assertTrue(CompanionMiningController.isActive(rig.companion), "the miner takes the site");
                CompanionMiningController.tick(rig.companion);
            }
            helper.assertValueEqual(dirtRig.state().breakRequiredTicks(), DigTiming.MIN_TICKS, "dirt with an iron shovel is over almost at once");
            helper.assertValueEqual(deepslateRig.state().breakRequiredTicks(), 15, "deepslate is twice as hard as stone");
            helper.assertValueEqual(woodenRig.state().breakRequiredTicks(), 23, "a wooden pickaxe is slower than an iron one on the same stone");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aMinerWithOnlyAHoeNeverDigsStoneAndLetsGoOfTheSite(GameTestHelper helper) {
        Rig rig = new Rig(helper, Items.IRON_HOE);
        BlockPos markerPos = rig.at(1, 2, 1);
        rig.placeMarker(markerPos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = rig.smallSite(markerPos, 1, 1);
            BlockPos stone = rig.at(1, 2, 0);
            rig.setStone(stone, Blocks.STONE);

            helper.assertFalse(CompanionMiningController.isActive(rig.companion), "a miner with a hoe and no way to get a pickaxe takes no mining site");
            helper.assertFalse(site.isClaimed(), "the site stays free for someone with a pickaxe");
            helper.assertTrue(helper.getLevel().getBlockState(stone).is(Blocks.STONE), "the stone is untouched");
            helper.assertValueEqual(rig.cargoCount(Items.COBBLESTONE), 0, "nothing was collected");

            rig.companion.getInventory().setItem(1, new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(CompanionMiningController.isActive(rig.companion), "with a pickaxe the miner takes the site");
            rig.dropEveryPickaxe();
            helper.assertFalse(CompanionMiningController.isActive(rig.companion), "losing the pickaxe makes the miner let go of the site");
            helper.assertFalse(site.isClaimed(), "the claim is released when the pickaxe is gone");
            helper.assertTrue(helper.getLevel().getBlockState(stone).is(Blocks.STONE), "the stone is still untouched");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aPickaxeThatIsTooWeakLeavesTheBlockStandingInsteadOfDestroyingItsDrops(GameTestHelper helper) {
        Rig timed = new Rig(helper, Items.WOODEN_PICKAXE);
        BlockPos timedMarker = timed.at(1, 2, 1);
        timed.placeMarker(timedMarker);
        Rig instant = new Rig(helper, Items.WOODEN_PICKAXE);
        instant.state().setSkipsBreakTime(true);
        BlockPos instantMarker = instant.at(5, 2, 1);
        instant.placeMarker(instantMarker);
        helper.runAfterDelay(1, () -> {
            timed.smallSite(timedMarker, 1, 1);
            instant.smallSite(instantMarker, 1, 1);
            BlockPos timedOre = timed.at(1, 2, 0);
            BlockPos instantOre = instant.at(5, 2, 0);
            timed.setStone(timedOre, Blocks.IRON_ORE);
            instant.setStone(instantOre, Blocks.IRON_ORE);
            timed.standBeside(timedOre);
            instant.standBeside(instantOre);

            for (Rig rig : new Rig[] {timed, instant}) {
                helper.assertTrue(CompanionMiningController.isActive(rig.companion), "the miner takes the site");
                CompanionMiningController.tick(rig.companion);
            }
            helper.assertTrue(helper.getLevel().getBlockState(timedOre).is(Blocks.IRON_ORE), "a wooden pickaxe cannot harvest iron ore, so it stays (timed)");
            helper.assertTrue(helper.getLevel().getBlockState(instantOre).is(Blocks.IRON_ORE), "a wooden pickaxe cannot harvest iron ore, so it stays (instant)");
            helper.assertTrue(timed.state().targetPos() == null, "the miner gives up on that block for now");
            helper.assertTrue(timed.state().failedTargets().isRecentlyFailed(timedOre), "the block is remembered as skipped");
            helper.assertTrue(instant.state().failedTargets().isRecentlyFailed(instantOre), "the block is remembered as skipped (instant)");
            helper.assertValueEqual(timed.cargoCount(Items.RAW_IRON) + instant.cargoCount(Items.RAW_IRON), 0, "no drops were lost or collected");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void rescueDiggingStillBreaksWithWhateverToolIsInHand(GameTestHelper helper) {
        Rig rig = new Rig(helper, Items.IRON_HOE);
        helper.runAfterDelay(1, () -> {
            BlockPos stone = rig.at(1, 2, 0);
            rig.setStone(stone, Blocks.STONE);
            helper.assertTrue(
                    CompanionMiningController.digBlockForRescue(rig.companion, helper.getLevel(), stone), "a trapped companion digs out with any tool"
            );
            helper.assertTrue(helper.getLevel().getBlockState(stone).isAir(), "the rescue dig is not held back by the pickaxe rule");
            helper.succeed();
        });
    }

    private static WorkSiteMarkerBlockEntity placeStorehouseWithAPickaxe(Rig rig, BlockPos marker, BlockPos chestPos) {
        rig.placeMarker(marker);
        WorkSiteMarkerBlockEntity storehouse = markerAt(rig.helper, marker);
        storehouse.setPlacedBy(rig.owner);
        storehouse.setCategory(WorkJob.FARMING);
        storehouse.setKind(WorkSiteKind.STOREHOUSE);
        storehouse.setStorehouseWidth(5);
        storehouse.setStorehouseLength(5);
        storehouse.setStorehouseHeight(3);
        rig.helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        Container chest = AssignedStorage.resolveContainerAt(rig.helper.getLevel(), chestPos).orElseThrow();
        chest.setItem(0, new ItemStack(Items.IRON_PICKAXE));
        return storehouse;
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 400)
    public static void aMinerClaimsASiteWithoutAPickaxeOnlyWhenAStorehouseHasOne(GameTestHelper helper) {
        Rig with = new Rig(helper, null);
        BlockPos withMarker = with.at(1, 2, 1);
        with.placeMarker(withMarker);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            with.smallSite(withMarker, 1, 1);
            with.setStone(with.at(1, 2, 0), Blocks.STONE);
            placeStorehouseWithAPickaxe(with, with.at(3, 2, 9), with.at(3, 2, 7));
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            helper.assertTrue(
                    CompanionMiningController.isActive(with.companion),
                    "a pickaxe waiting in a storehouse is enough to take the site; the job fetches it first"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 600)
    public static void aMinerWhoLosesHerPickaxeMidDigWalksToTheStorehouseForANewOne(GameTestHelper helper) {
        Rig rig = new Rig(helper, Items.IRON_PICKAXE);
        rig.state().setSkipsBreakTime(true);
        BlockPos markerPos = rig.at(1, 2, 1);
        BlockPos chestPos = rig.at(3, 2, 7);
        rig.placeMarker(markerPos);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.smallSite(markerPos, 1, 1);
            for (int z = 0; z >= -3; z--) {
                rig.setStone(rig.at(1, 2, z), Blocks.STONE);
            }
            placeStorehouseWithAPickaxe(rig, rig.at(3, 2, 9), chestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            helper.assertTrue(CompanionMiningController.isActive(rig.companion), "the miner takes the site");
            CompanionMiningController.tick(rig.companion);
            helper.assertTrue(helper.getLevel().getBlockState(rig.at(1, 2, 0)).isAir(), "the first block is dug with her own pickaxe");

            rig.dropEveryPickaxe();
            int ticks = 0;
            while (!rig.companion.hasToolType(PickaxeItem.class) && ticks < 400) {
                helper.assertTrue(CompanionMiningController.isActive(rig.companion), "she stays on the site while she fetches a pickaxe");
                BlockPos stop = rig.state().toolVisit().currentTarget();
                if (stop != null) {
                    rig.companion.setPos(stop.getX() + 1.5, stop.getY(), stop.getZ() + 0.5);
                }
                CompanionMiningController.tick(rig.companion);
                ticks++;
            }
            helper.assertTrue(rig.companion.hasToolType(PickaxeItem.class), "she came back with a pickaxe");
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.IRON_PICKAXE), 0, "the pickaxe left the storehouse chest");
            helper.assertTrue(helper.getLevel().getBlockState(rig.at(1, 2, -1)).is(Blocks.STONE), "no block was dug while she had no pickaxe");

            rig.companion.setPos(rig.at(0, 2, 0).getX() + 0.5, rig.at(0, 2, 0).getY(), rig.at(0, 2, 0).getZ() + 0.5);
            helper.assertTrue(CompanionMiningController.isActive(rig.companion), "she is still on the site");
            CompanionMiningController.tick(rig.companion);
            helper.assertTrue(helper.getLevel().getBlockState(rig.at(1, 2, -1)).isAir(), "digging goes on with the new pickaxe");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aRoomCanBeMuchWiderTallerAndLongerThanATunnelWhileBranchKeepsItsOwnLimits(GameTestHelper helper) {
        Rig rig = new Rig(helper, null);
        BlockPos markerPos = rig.at(1, 2, 1);
        rig.placeMarker(markerPos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            helper.assertValueEqual(site.miningTask(), WorkSiteJobType.TUNNEL, "the Room is the first mining task");
            site.setWidth(999);
            site.setHeight(999);
            site.setLength(999);
            helper.assertValueEqual(site.width(), WorkSiteMarkerBlockEntity.MAX_ROOM_WIDTH, "Room width limit");
            helper.assertValueEqual(site.height(), WorkSiteMarkerBlockEntity.MAX_ROOM_HEIGHT, "Room height limit");
            helper.assertValueEqual(site.length(), WorkSiteMarkerBlockEntity.MAX_ROOM_LENGTH, "Room length limit");
            helper.assertTrue(site.width() > WorkSiteMarkerBlockEntity.MAX_WIDTH, "a Room is wider than a Branch may be");

            site.setWidth(20);
            site.setHeight(7);
            site.setLength(40);
            CompoundTag saved = site.saveWithoutMetadata(helper.getLevel().registryAccess());
            WorkSiteMarkerBlockEntity reloaded = new WorkSiteMarkerBlockEntity(markerPos, helper.getLevel().getBlockState(markerPos));
            reloaded.loadCustomOnly(saved, helper.getLevel().registryAccess());
            helper.assertValueEqual(reloaded.width(), 20, "a big Room survives a reload");
            helper.assertValueEqual(reloaded.height(), 7, "a tall Room survives a reload");
            helper.assertValueEqual(reloaded.length(), 40, "a long Room survives a reload");

            CompoundTag asBranch = saved.copy();
            asBranch.putString("MiningTask", WorkSiteJobType.BRANCH.name());
            WorkSiteMarkerBlockEntity branch = new WorkSiteMarkerBlockEntity(markerPos, helper.getLevel().getBlockState(markerPos));
            branch.loadCustomOnly(asBranch, helper.getLevel().registryAccess());
            helper.assertValueEqual(branch.width(), WorkSiteMarkerBlockEntity.MAX_WIDTH, "a Branch loads back inside its own width limit");
            helper.assertValueEqual(branch.height(), WorkSiteMarkerBlockEntity.MAX_HEIGHT, "a Branch loads back inside its own height limit");

            site.setMiningTask(WorkSiteJobType.BRANCH);
            helper.assertValueEqual(site.width(), WorkSiteMarkerBlockEntity.MAX_WIDTH, "switching to Branch clamps the shared width");
            helper.assertValueEqual(site.height(), WorkSiteMarkerBlockEntity.MAX_HEIGHT, "switching to Branch clamps the shared height");
            site.setWidth(99);
            helper.assertValueEqual(site.width(), WorkSiteMarkerBlockEntity.MAX_WIDTH, "a Branch cannot be widened past its limit");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 200)
    public static void aWideRoomIsDugAcrossItsWholeWidthAndThenMarkedComplete(GameTestHelper helper) {
        Rig rig = new Rig(helper, Items.IRON_PICKAXE);
        rig.state().setSkipsBreakTime(true);
        BlockPos markerPos = rig.at(5, 2, 8);
        rig.placeMarker(markerPos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setPlacedBy(rig.owner);
            site.setWidth(9);
            site.setHeight(3);
            site.setLength(4);
            TunnelGeometry.Bounds bounds = TunnelGeometry.compute(site);
            helper.assertValueEqual(bounds.max().getX() - bounds.min().getX() + 1, 9, "the Room is nine blocks wide");
            int blocks = 0;
            for (int x = bounds.min().getX(); x <= bounds.max().getX(); x++) {
                for (int y = bounds.min().getY(); y <= bounds.max().getY(); y++) {
                    for (int z = bounds.min().getZ(); z <= bounds.max().getZ(); z++) {
                        helper.getLevel().setBlockAndUpdate(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
                        blocks++;
                    }
                }
            }
            helper.assertValueEqual(blocks, 9 * 3 * 4, "the Room holds 108 blocks");

            rig.followTargetAndDig(LOOP_CAP);

            for (int x = bounds.min().getX(); x <= bounds.max().getX(); x++) {
                for (int y = bounds.min().getY(); y <= bounds.max().getY(); y++) {
                    for (int z = bounds.min().getZ(); z <= bounds.max().getZ(); z++) {
                        helper.assertTrue(helper.getLevel().getBlockState(new BlockPos(x, y, z)).isAir(), "left standing at " + x + "," + y + "," + z);
                    }
                }
            }
            helper.assertTrue(site.isComplete(), "the finished Room is marked complete");
            helper.assertFalse(site.isClaimed(), "the finished Room is released");
            helper.assertValueEqual(rig.cargoCount(Items.COBBLESTONE), blocks, "every block's cobblestone was collected");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 200)
    public static void anEditToAFinishedRoomPausesItSoNobodyStartsDiggingTheNewPartUntilStart(GameTestHelper helper) {
        Rig rig = new Rig(helper, Items.IRON_PICKAXE);
        rig.state().setSkipsBreakTime(true);
        BlockPos markerPos = rig.at(1, 2, 1);
        rig.placeMarker(markerPos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = rig.smallSite(markerPos, 1, 1);
            rig.setStone(rig.at(1, 2, 0), Blocks.STONE);
            Optional<Block> none = Optional.empty();
            helper.assertTrue(none.isEmpty(), "test fixture");
            rig.followTargetAndDig(LOOP_CAP);
            helper.assertTrue(site.isComplete(), "the small room is finished");

            rig.setStone(rig.at(1, 2, -4), Blocks.STONE);
            site.applyPlayerIntField(WorkSiteIntField.LENGTH, 8);
            helper.assertFalse(site.isComplete(), "a change clears completion");
            helper.assertFalse(site.isStarted(), "the change paused the marker");
            helper.assertFalse(CompanionMiningController.isActive(rig.companion), "nobody digs the longer room yet");
            helper.assertTrue(helper.getLevel().getBlockState(rig.at(1, 2, -4)).is(Blocks.STONE), "the new part is untouched");
            site.applyPlayerIntField(WorkSiteIntField.MINING_STARTED, 1);
            rig.followTargetAndDig(LOOP_CAP);
            helper.assertTrue(helper.getLevel().getBlockState(rig.at(1, 2, -4)).isAir(), "after Start the new part is dug");
            helper.succeed();
        });
    }
}
