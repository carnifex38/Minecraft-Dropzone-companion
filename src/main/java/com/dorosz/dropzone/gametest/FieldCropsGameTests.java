package com.dorosz.dropzone.gametest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.farming.CompanionFarmingController;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.worksite.FieldCropOptions;
import com.dorosz.dropzone.worksite.FieldCropPlan;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BeetrootBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TorchflowerCropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class FieldCropsGameTests {
    private FieldCropsGameTests() {}

    private static final int WORK_CYCLES = 80;
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState FARMLAND = Blocks.FARMLAND.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private static ResourceLocation id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    private static void leaveEverythingElseEmpty(FieldCropPlan plan, int... plantedSidesAndForwards) {
        for (int forward = -1; forward <= 1; forward++) {
            for (int side = -1; side <= 1; side++) {
                boolean planted = false;
                for (int i = 0; i < plantedSidesAndForwards.length; i += 2) {
                    planted |= plantedSidesAndForwards[i] == side && plantedSidesAndForwards[i + 1] == forward;
                }
                if (!planted && !(side == 0 && forward == 0)) {
                    plan.leaveEmpty(side, forward);
                }
            }
        }
    }

    private static final class Rig {
        private final GameTestHelper helper;
        private final CompanionEntity companion;
        private final BlockPos markerPos;
        private int nextCargoSlot = CompanionEntity.HOTBAR_SIZE;

        Rig(GameTestHelper helper) {
            this.helper = helper;
            this.companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
            helper.assertTrue(this.companion != null, "companion entity creation failed");
            this.companion.setUUID(UUID.randomUUID());
            BlockPos home = helper.absolutePos(new BlockPos(1, 2, 3));
            this.companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            this.companion.setHomePos(home, helper.getLevel().dimension());
            this.companion.setMode(CompanionMode.HOME);
            this.companion.setJobEnabled(WorkJob.FARMING, true);
            this.companion.setWorkJobSettings(WorkJob.FARMING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
            this.companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
            this.markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
            helper.getLevel().setBlockAndUpdate(
                    this.markerPos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
            );
        }

        WorkSiteMarkerBlockEntity site() {
            if (this.helper.getLevel().getBlockEntity(this.markerPos) instanceof WorkSiteMarkerBlockEntity marker) {
                return marker;
            }
            throw new GameTestAssertException("Work Site marker at " + this.markerPos + " is gone");
        }

        void configure(FieldCropPlan plan) {
            WorkSiteMarkerBlockEntity site = this.site();
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(3);
            site.setFieldLength(3);
            site.setCropPlan(plan);
            for (int forward = -1; forward <= 1; forward++) {
                for (int side = -1; side <= 1; side++) {
                    this.setGround(side, forward, side == 0 && forward == 0 ? Blocks.WATER.defaultBlockState() : DIRT);
                    this.setAbove(side, forward, side == 0 && forward == 0 ? this.helper.getLevel().getBlockState(this.markerPos) : AIR);
                }
            }
        }

        BlockPos ground(int side, int forward) {
            return this.helper.absolutePos(new BlockPos(1 + side, 1, 1 - forward));
        }

        BlockPos above(int side, int forward) {
            return this.ground(side, forward).above();
        }

        void setGround(int side, int forward, BlockState state) {
            this.helper.getLevel().setBlock(this.ground(side, forward), state, Block.UPDATE_CLIENTS);
        }

        void setAbove(int side, int forward, BlockState state) {
            this.helper.getLevel().setBlock(this.above(side, forward), state, Block.UPDATE_CLIENTS);
        }

        BlockState groundState(int side, int forward) {
            return this.helper.getLevel().getBlockState(this.ground(side, forward));
        }

        BlockState stateAbove(int side, int forward) {
            return this.helper.getLevel().getBlockState(this.above(side, forward));
        }

        void give(Item item, int count) {
            this.companion.getInventory().setItem(this.nextCargoSlot++, new ItemStack(item, count));
        }

        Container placeChestWhereSheStands() {
            BlockPos chestPos = this.helper.absolutePos(new BlockPos(1, 2, 3));
            this.helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
            return AssignedStorage.resolveContainerAt(this.helper.getLevel(), chestPos).orElseThrow();
        }

        boolean isWaitingBeforeAskingStorageAgain() {
            return ChestTripController.isOnCooldown(
                    this.helper.getLevel(), this.companion.getFarmingState().lastTickStorageHadNoSeedsFor(this.markerPos)
            );
        }

        void giveHoe() {
            this.companion.getInventory().setItem(0, new ItemStack(Items.IRON_HOE));
        }

        int carried(Item item) {
            int total = 0;
            for (int slot = 0; slot < this.companion.getInventory().getContainerSize(); slot++) {
                ItemStack stack = this.companion.getInventory().getItem(slot);
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
            return total;
        }

        void work() {
            for (int cycle = 0; cycle < WORK_CYCLES; cycle++) {
                CompanionFarmingController.isActive(this.companion);
                CompanionFarmingController.tickThroughTheSquareInHand(this.companion);
            }
        }
    }

    @GameTest(template = "empty")
    public static void farmerPlantsEachSquareWithItsOwnCropAndLeavesEmptySquaresUntilled(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.CARROTS));
            plan.assign(1, 1, id(Blocks.WHEAT));
            leaveEverythingElseEmpty(plan, 0, 1, 1, 1);
            rig.configure(plan);
            rig.giveHoe();
            rig.give(Items.WHEAT_SEEDS, 2);
            rig.give(Items.CARROT, 2);

            rig.work();

            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.CARROTS), "the carrot square should hold carrots, found " + rig.stateAbove(0, 1));
            helper.assertTrue(rig.stateAbove(1, 1).is(Blocks.WHEAT), "the wheat square should hold wheat, found " + rig.stateAbove(1, 1));
            helper.assertTrue(rig.groundState(0, 1).is(Blocks.FARMLAND), "the carrot square should have been tilled");
            helper.assertTrue(rig.groundState(1, 1).is(Blocks.FARMLAND), "the wheat square should have been tilled");
            helper.assertTrue(rig.groundState(-1, 1).is(Blocks.DIRT), "a square left empty must not be tilled");
            helper.assertTrue(rig.groundState(-1, -1).is(Blocks.DIRT), "a square left empty must not be tilled");
            helper.assertTrue(rig.stateAbove(-1, 0).isAir(), "a square left empty must stay bare");
            helper.assertValueEqual(rig.carried(Items.WHEAT_SEEDS), 1, "one wheat seed should be left");
            helper.assertValueEqual(rig.carried(Items.CARROT), 1, "one carrot should be left");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerPlantsEveryKindOfSeedOnItsOwnSquare(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.BEETROOTS));
            plan.assign(1, 1, id(Blocks.MELON_STEM));
            plan.assign(-1, 0, id(Blocks.PUMPKIN_STEM));
            plan.assign(1, 0, id(Blocks.TORCHFLOWER_CROP));
            plan.assign(-1, -1, id(Blocks.PITCHER_CROP));
            plan.assign(0, -1, id(Blocks.SWEET_BERRY_BUSH));
            plan.assign(1, -1, id(Blocks.NETHER_WART));
            rig.configure(plan);
            for (int forward = -1; forward <= 1; forward++) {
                for (int side = -1; side <= 1; side++) {
                    if (!(side == 0 && forward == 0)) {
                        rig.setGround(side, forward, FARMLAND);
                    }
                }
            }
            rig.setGround(1, -1, Blocks.SOUL_SAND.defaultBlockState());
            rig.give(Items.WHEAT_SEEDS, 1);
            rig.give(Items.BEETROOT_SEEDS, 1);
            rig.give(Items.MELON_SEEDS, 1);
            rig.give(Items.PUMPKIN_SEEDS, 1);
            rig.give(Items.TORCHFLOWER_SEEDS, 1);
            rig.give(Items.PITCHER_POD, 1);
            rig.give(Items.SWEET_BERRIES, 1);
            rig.give(Items.NETHER_WART, 1);

            rig.work();

            helper.assertTrue(rig.stateAbove(-1, 1).is(Blocks.WHEAT), "unassigned squares follow the field's crop, wheat; found " + rig.stateAbove(-1, 1));
            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.BEETROOTS), "beetroot square holds " + rig.stateAbove(0, 1));
            helper.assertTrue(rig.stateAbove(1, 1).is(Blocks.MELON_STEM), "melon square holds " + rig.stateAbove(1, 1));
            helper.assertTrue(rig.stateAbove(-1, 0).is(Blocks.PUMPKIN_STEM), "pumpkin square holds " + rig.stateAbove(-1, 0));
            helper.assertTrue(rig.stateAbove(1, 0).is(Blocks.TORCHFLOWER_CROP), "torchflower square holds " + rig.stateAbove(1, 0));
            helper.assertTrue(rig.stateAbove(-1, -1).is(Blocks.PITCHER_CROP), "pitcher square holds " + rig.stateAbove(-1, -1));
            helper.assertTrue(rig.stateAbove(0, -1).is(Blocks.SWEET_BERRY_BUSH), "berry square holds " + rig.stateAbove(0, -1));
            helper.assertTrue(rig.stateAbove(1, -1).is(Blocks.NETHER_WART), "nether wart square holds " + rig.stateAbove(1, -1));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerHarvestsRipeMelonAndPumpkinBesideTheirStemsAndKeepsTheStems(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(-1, 1, id(Blocks.MELON_STEM));
            plan.assign(-1, 0, id(Blocks.PUMPKIN_STEM));
            leaveEverythingElseEmpty(plan, -1, 1, -1, 0);
            rig.configure(plan);
            rig.setGround(-1, 1, FARMLAND);
            rig.setGround(-1, 0, FARMLAND);
            rig.setAbove(-1, 1, Blocks.ATTACHED_MELON_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.WEST));
            rig.setAbove(-1, 0, Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.WEST));
            BlockPos melon = rig.above(-1, 1).west();
            BlockPos pumpkin = rig.above(-1, 0).west();
            helper.getLevel().setBlock(melon, Blocks.MELON.defaultBlockState(), Block.UPDATE_CLIENTS);
            helper.getLevel().setBlock(pumpkin, Blocks.PUMPKIN.defaultBlockState(), Block.UPDATE_CLIENTS);

            rig.work();

            helper.assertTrue(helper.getLevel().getBlockState(melon).isAir(), "the melon should have been harvested");
            helper.assertTrue(helper.getLevel().getBlockState(pumpkin).isAir(), "the pumpkin should have been harvested");
            helper.assertTrue(rig.carried(Items.MELON_SLICE) >= 3, "melon slices should be in her cargo, found " + rig.carried(Items.MELON_SLICE));
            helper.assertValueEqual(rig.carried(Items.PUMPKIN), 1, "the pumpkin should be in her cargo");
            helper.assertTrue(rig.stateAbove(-1, 1).is(Blocks.MELON_STEM), "the melon stem must be left to grow again, found " + rig.stateAbove(-1, 1));
            helper.assertTrue(rig.stateAbove(-1, 0).is(Blocks.PUMPKIN_STEM), "the pumpkin stem must be left to grow again, found " + rig.stateAbove(-1, 0));
            helper.assertValueEqual(rig.stateAbove(-1, 1).getValue(StemBlock.AGE), 7, "the stem is left at full growth so the next fruit comes soon");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerHarvestsFruitThatGrewOnASquareAnotherCropIsPlannedFor(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.MELON_STEM));
            plan.assign(1, 1, id(Blocks.WHEAT));
            leaveEverythingElseEmpty(plan, 0, 1, 1, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            rig.setGround(1, 1, FARMLAND);
            rig.setAbove(0, 1, Blocks.ATTACHED_MELON_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.EAST));
            rig.setAbove(1, 1, Blocks.MELON.defaultBlockState());
            rig.give(Items.WHEAT_SEEDS, 1);

            rig.work();

            helper.assertTrue(rig.carried(Items.MELON_SLICE) >= 3, "the melon on the wheat square should be harvested, found " + rig.carried(Items.MELON_SLICE));
            helper.assertTrue(rig.stateAbove(1, 1).is(Blocks.WHEAT), "once the melon is gone the square is sown with its own crop, found " + rig.stateAbove(1, 1));
            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.MELON_STEM), "the stem must survive, found " + rig.stateAbove(0, 1));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerPicksSweetBerriesWithoutDestroyingTheBush(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.SWEET_BERRY_BUSH));
            plan.assign(1, 1, id(Blocks.SWEET_BERRY_BUSH));
            leaveEverythingElseEmpty(plan, 0, 1, 1, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            rig.setGround(1, 1, FARMLAND);
            rig.setAbove(0, 1, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
            rig.setAbove(1, 1, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 2));

            rig.work();

            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.SWEET_BERRY_BUSH), "the ripe bush must stay in place");
            helper.assertValueEqual(rig.stateAbove(0, 1).getValue(SweetBerryBushBlock.AGE), 1, "a picked bush goes back to age 1");
            helper.assertTrue(rig.carried(Items.SWEET_BERRIES) >= 2, "a full bush gives at least two berries, found " + rig.carried(Items.SWEET_BERRIES));
            helper.assertValueEqual(rig.stateAbove(1, 1).getValue(SweetBerryBushBlock.AGE), 2, "a bush that is not fully grown is left alone");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerHarvestsNetherWartFromSoulSandAndReplantsIt(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.NETHER_WART));
            leaveEverythingElseEmpty(plan, 0, 1);
            rig.configure(plan);
            rig.setGround(0, 1, Blocks.SOUL_SAND.defaultBlockState());
            rig.setAbove(0, 1, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));

            rig.work();

            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.NETHER_WART), "the wart is replanted, found " + rig.stateAbove(0, 1));
            helper.assertValueEqual(rig.stateAbove(0, 1).getValue(NetherWartBlock.AGE), 0, "the replanted wart starts again");
            helper.assertTrue(rig.carried(Items.NETHER_WART) >= 1, "the rest of the harvest is carried, found " + rig.carried(Items.NETHER_WART));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerDoesNotTillDirtForNetherWart(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.NETHER_WART));
            leaveEverythingElseEmpty(plan, 0, 1);
            rig.configure(plan);
            rig.giveHoe();
            rig.give(Items.NETHER_WART, 2);

            rig.work();

            helper.assertTrue(rig.groundState(0, 1).is(Blocks.DIRT), "nether wart cannot grow on farmland, so the dirt stays dirt");
            helper.assertTrue(rig.stateAbove(0, 1).isAir(), "nothing is planted on dirt");
            helper.assertValueEqual(rig.carried(Items.NETHER_WART), 2, "the wart stays in her cargo");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerHarvestsPitcherPlantAndReplantsFromAPod(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.PITCHER_CROP));
            leaveEverythingElseEmpty(plan, 0, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            BlockState lower = Blocks.PITCHER_CROP.defaultBlockState().setValue(PitcherCropBlock.AGE, PitcherCropBlock.MAX_AGE);
            rig.setAbove(0, 1, lower);
            helper.getLevel().setBlock(rig.above(0, 1).above(), lower.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
            rig.give(Items.PITCHER_POD, 1);

            rig.work();

            helper.assertTrue(rig.carried(Items.PITCHER_PLANT) >= 1, "the bloom should be in her cargo, found " + rig.carried(Items.PITCHER_PLANT));
            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.PITCHER_CROP), "the pod is planted again, found " + rig.stateAbove(0, 1));
            helper.assertValueEqual(rig.stateAbove(0, 1).getValue(PitcherCropBlock.AGE), 0, "the replanted pitcher crop starts again");
            helper.assertTrue(helper.getLevel().getBlockState(rig.above(0, 1).above()).isAir(), "the old top half must be gone");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerHarvestsTorchflowerBloomAndReplantsFromASeed(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.TORCHFLOWER_CROP));
            leaveEverythingElseEmpty(plan, 0, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            rig.setAbove(0, 1, Blocks.TORCHFLOWER.defaultBlockState());
            rig.give(Items.TORCHFLOWER_SEEDS, 1);

            rig.work();

            helper.assertTrue(rig.carried(Items.TORCHFLOWER) >= 1, "the bloom should be in her cargo, found " + rig.carried(Items.TORCHFLOWER));
            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.TORCHFLOWER_CROP), "a seed is planted in its place, found " + rig.stateAbove(0, 1));
            helper.assertValueEqual(rig.stateAbove(0, 1).getValue(TorchflowerCropBlock.AGE), 0, "the replanted crop starts again");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerLeavesAGrowingTorchflowerCropAlone(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.TORCHFLOWER_CROP));
            leaveEverythingElseEmpty(plan, 0, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            rig.setAbove(0, 1, Blocks.TORCHFLOWER_CROP.defaultBlockState().setValue(TorchflowerCropBlock.AGE, 1));
            rig.give(Items.TORCHFLOWER_SEEDS, 1);

            rig.work();

            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.TORCHFLOWER_CROP), "the crop is still growing, found " + rig.stateAbove(0, 1));
            helper.assertValueEqual(rig.stateAbove(0, 1).getValue(TorchflowerCropBlock.AGE), 1, "a growing crop is not harvested early");
            helper.assertValueEqual(rig.carried(Items.TORCHFLOWER_SEEDS), 1, "no seeds are spent or gained");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerHarvestsBeetrootsAndReplantsThem(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.BEETROOTS));
            leaveEverythingElseEmpty(plan, 0, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            rig.setAbove(0, 1, Blocks.BEETROOTS.defaultBlockState().setValue(BeetrootBlock.AGE, 3));
            rig.give(Items.BEETROOT_SEEDS, 1);

            rig.work();

            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.BEETROOTS), "beetroots are replanted, found " + rig.stateAbove(0, 1));
            helper.assertValueEqual(rig.stateAbove(0, 1).getValue(BeetrootBlock.AGE), 0, "the replanted beetroots start again");
            helper.assertTrue(rig.carried(Items.BEETROOT) >= 1, "the beetroot is carried, found " + rig.carried(Items.BEETROOT));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerReplacesARipeCropThatNoLongerMatchesThePlanButNotAGrowingOne(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.WHEAT));
            plan.assign(1, 1, id(Blocks.WHEAT));
            leaveEverythingElseEmpty(plan, 0, 1, 1, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            rig.setGround(1, 1, FARMLAND);
            rig.setAbove(0, 1, Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7));
            rig.setAbove(1, 1, Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 2));
            rig.give(Items.WHEAT_SEEDS, 2);

            rig.work();

            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.WHEAT), "the ripe carrots are harvested and wheat takes their place, found " + rig.stateAbove(0, 1));
            helper.assertTrue(rig.carried(Items.CARROT) >= 1, "the carrots are kept");
            helper.assertTrue(rig.stateAbove(1, 1).is(Blocks.CARROTS), "carrots that are still growing are left alone, found " + rig.stateAbove(1, 1));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerKeepsPlantingOneCropWhileSeedsForAnotherAreMissing(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.CARROTS));
            plan.assign(1, 1, id(Blocks.WHEAT));
            leaveEverythingElseEmpty(plan, 0, 1, 1, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            rig.setGround(1, 1, FARMLAND);
            rig.give(Items.WHEAT_SEEDS, 2);

            rig.work();

            helper.assertTrue(rig.stateAbove(1, 1).is(Blocks.WHEAT), "the wheat square is planted from the seeds she has, found " + rig.stateAbove(1, 1));
            helper.assertTrue(rig.stateAbove(0, 1).isAir(), "the carrot square waits for carrots");
            helper.assertFalse(CompanionFarmingController.isActive(rig.companion), "with nothing left she can do, the job should be idle, not stuck");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerReservesTheSeedsOfEveryCropInThePlan(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.CARROTS));
            plan.assign(1, 1, id(Blocks.SWEET_BERRY_BUSH));
            leaveEverythingElseEmpty(plan, 0, 1, 1, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            rig.give(Items.CARROT, 1);

            helper.assertTrue(CompanionFarmingController.isActive(rig.companion), "the bare carrot square gives her work and claims the field");

            helper.assertTrue(CompanionFarmingController.isReplantableSeed(rig.companion, new ItemStack(Items.CARROT)), "carrots are in the plan");
            helper.assertTrue(CompanionFarmingController.isReplantableSeed(rig.companion, new ItemStack(Items.SWEET_BERRIES)), "sweet berries are in the plan");
            helper.assertTrue(CompanionFarmingController.isReplantableSeed(rig.companion, new ItemStack(Items.WHEAT_SEEDS)), "wheat is the field's default crop");
            helper.assertFalse(CompanionFarmingController.isReplantableSeed(rig.companion, new ItemStack(Items.BEETROOT_SEEDS)), "beetroot is not in the plan");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerFetchesEverySeedTheFieldNeedsInOneTrip(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.CARROTS));
            plan.assign(1, 1, id(Blocks.CARROTS));
            plan.assign(-1, 1, id(Blocks.POTATOES));
            plan.assign(0, -1, id(Blocks.BEETROOTS));
            leaveEverythingElseEmpty(plan, 0, 1, 1, 1, -1, 1, 0, -1, 1, -1);
            rig.configure(plan);
            for (int[] square : new int[][] {{0, 1}, {1, 1}, {-1, 1}, {0, -1}, {1, -1}}) {
                rig.setGround(square[0], square[1], FARMLAND);
            }
            Container chest = rig.placeChestWhereSheStands();
            chest.setItem(0, new ItemStack(Items.CARROT, 64));
            chest.setItem(1, new ItemStack(Items.POTATO, 64));
            chest.setItem(2, new ItemStack(Items.BEETROOT_SEEDS, 64));
            chest.setItem(3, new ItemStack(Items.WHEAT_SEEDS, 64));

            helper.assertTrue(CompanionFarmingController.isActive(rig.companion), "bare squares with no seeds in cargo send her to storage");
            helper.assertTrue(rig.companion.getFarmingState().isWithdrawing(), "the trip to storage has begun");
            for (int tick = 0; tick < WORK_CYCLES && rig.companion.getFarmingState().isWithdrawing(); tick++) {
                CompanionFarmingController.tickThroughTheSquareInHand(rig.companion);
            }
            helper.assertFalse(rig.companion.getFarmingState().isWithdrawing(), "the first trip should finish");
            helper.assertValueEqual(rig.carried(Items.CARROT), 2, "the first trip brings the carrots for both carrot squares");
            helper.assertValueEqual(rig.carried(Items.POTATO), 1, "the first trip brings the potato");
            helper.assertValueEqual(rig.carried(Items.BEETROOT_SEEDS), 1, "the first trip brings the beetroot seed");
            helper.assertValueEqual(rig.carried(Items.WHEAT_SEEDS), 1, "the first trip brings the wheat seed");

            rig.work();

            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.CARROTS), "carrot square, found " + rig.stateAbove(0, 1));
            helper.assertTrue(rig.stateAbove(1, 1).is(Blocks.CARROTS), "second carrot square, found " + rig.stateAbove(1, 1));
            helper.assertTrue(rig.stateAbove(-1, 1).is(Blocks.POTATOES), "potato square, found " + rig.stateAbove(-1, 1));
            helper.assertTrue(rig.stateAbove(0, -1).is(Blocks.BEETROOTS), "beetroot square, found " + rig.stateAbove(0, -1));
            helper.assertTrue(rig.stateAbove(1, -1).is(Blocks.WHEAT), "wheat square, found " + rig.stateAbove(1, -1));
            helper.assertFalse(rig.isWaitingBeforeAskingStorageAgain(), "a trip that brought seeds must not make her wait before the next one");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerTakesOnlyAsManySeedsAsTheSquaresNeed(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(-1, 1, id(Blocks.CARROTS));
            plan.assign(0, 1, id(Blocks.CARROTS));
            plan.assign(1, 1, id(Blocks.CARROTS));
            leaveEverythingElseEmpty(plan, -1, 1, 0, 1, 1, 1);
            rig.configure(plan);
            for (int side = -1; side <= 1; side++) {
                rig.setGround(side, 1, FARMLAND);
            }
            Container chest = rig.placeChestWhereSheStands();
            chest.setItem(0, new ItemStack(Items.CARROT, 64));

            rig.work();

            for (int side = -1; side <= 1; side++) {
                helper.assertTrue(rig.stateAbove(side, 1).is(Blocks.CARROTS), "carrots at side " + side + ", found " + rig.stateAbove(side, 1));
            }
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.CARROT), 61, "three squares need three carrots, the rest stays in the chest");
            helper.assertValueEqual(rig.carried(Items.CARROT), 0, "nothing is left over in cargo");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerWorksAFartherFieldWhenTheNearestOneHasNothingItCanDo(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos fartherMarker = helper.absolutePos(new BlockPos(1, 2, 6));
        helper.getLevel().setBlockAndUpdate(
                fartherMarker, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
        );
        helper.runAfterDelay(1, () -> {
            FieldCropPlan nearPlan = FieldCropPlan.unassigned();
            nearPlan.assign(0, 1, id(Blocks.CARROTS));
            leaveEverythingElseEmpty(nearPlan, 0, 1);
            rig.configure(nearPlan);
            rig.setGround(0, 1, FARMLAND);

            BlockPos fartherSquare = helper.absolutePos(new BlockPos(1, 1, 5));
            if (!(helper.getLevel().getBlockEntity(fartherMarker) instanceof WorkSiteMarkerBlockEntity farther)) {
                throw new GameTestAssertException("the farther Work Site marker is missing");
            }
            FieldCropPlan fartherPlan = FieldCropPlan.unassigned();
            fartherPlan.assign(0, 1, id(Blocks.WHEAT));
            leaveEverythingElseEmpty(fartherPlan, 0, 1);
            farther.setCategory(WorkJob.FARMING);
            farther.setFieldWidth(3);
            farther.setFieldLength(3);
            farther.setCropPlan(fartherPlan);
            helper.getLevel().setBlock(fartherSquare, FARMLAND, Block.UPDATE_CLIENTS);
            helper.getLevel().setBlock(fartherSquare.above(), AIR, Block.UPDATE_CLIENTS);
            rig.give(Items.WHEAT_SEEDS, 4);

            rig.work();

            helper.assertTrue(rig.stateAbove(0, 1).isAir(), "there are no carrots anywhere, so the nearest field stays bare");
            helper.assertTrue(
                    helper.getLevel().getBlockState(fartherSquare.above()).is(Blocks.WHEAT),
                    "the farther field has a square the farmer holds seed for, so it is planted, found " + helper.getLevel().getBlockState(fartherSquare.above())
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerTakesTheFieldItHasLeftLongestBeforeTheNearestOne(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos fartherMarker = helper.absolutePos(new BlockPos(1, 2, 6));
        helper.getLevel().setBlockAndUpdate(
                fartherMarker, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
        );
        helper.runAfterDelay(1, () -> {
            FieldCropPlan nearPlan = FieldCropPlan.unassigned();
            nearPlan.assign(0, 1, id(Blocks.WHEAT));
            leaveEverythingElseEmpty(nearPlan, 0, 1);
            rig.configure(nearPlan);
            rig.setGround(0, 1, FARMLAND);

            BlockPos fartherSquare = helper.absolutePos(new BlockPos(1, 1, 5));
            if (!(helper.getLevel().getBlockEntity(fartherMarker) instanceof WorkSiteMarkerBlockEntity farther)) {
                throw new GameTestAssertException("the farther Work Site marker is missing");
            }
            FieldCropPlan fartherPlan = FieldCropPlan.unassigned();
            fartherPlan.assign(0, 1, id(Blocks.WHEAT));
            leaveEverythingElseEmpty(fartherPlan, 0, 1);
            farther.setCategory(WorkJob.FARMING);
            farther.setFieldWidth(3);
            farther.setFieldLength(3);
            farther.setCropPlan(fartherPlan);
            helper.getLevel().setBlock(fartherSquare, FARMLAND, Block.UPDATE_CLIENTS);
            helper.getLevel().setBlock(fartherSquare.above(), AIR, Block.UPDATE_CLIENTS);
            rig.give(Items.WHEAT_SEEDS, 4);
            rig.companion.getFarmingState().markFieldTaken(rig.markerPos, helper.getLevel().getGameTime());

            helper.assertTrue(CompanionFarmingController.isActive(rig.companion), "both fields have a square to plant");
            helper.assertValueEqual(
                    rig.companion.getFarmingState().activeSitePos(), fartherMarker, "the field the farmer has not been to goes before the nearest one"
            );
            CompanionFarmingController.debugReset(rig.companion);
            helper.assertTrue(CompanionFarmingController.isActive(rig.companion), "both fields still have a square to plant");
            helper.assertValueEqual(rig.companion.getFarmingState().activeSitePos(), rig.markerPos, "with no history the nearest field goes first");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerWaitsBeforeAskingStorageAgainWhenItHadNoSeeds(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.CARROTS));
            leaveEverythingElseEmpty(plan, 0, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            Container chest = rig.placeChestWhereSheStands();
            chest.setItem(0, new ItemStack(Items.STONE, 64));

            rig.work();

            helper.assertTrue(rig.stateAbove(0, 1).isAir(), "there are no carrots anywhere, so nothing is planted");
            helper.assertTrue(rig.isWaitingBeforeAskingStorageAgain(), "a search that found no seeds makes her wait before asking again");
            helper.assertFalse(rig.companion.getFarmingState().isWithdrawing(), "there is no trip to make");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerPlantsWhatStorageHasAndWaitsOnlyForTheSeedItLacks(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.CARROTS));
            plan.assign(1, 1, id(Blocks.POTATOES));
            plan.assign(-1, 1, id(Blocks.WHEAT));
            leaveEverythingElseEmpty(plan, 0, 1, 1, 1, -1, 1);
            rig.configure(plan);
            for (int side = -1; side <= 1; side++) {
                rig.setGround(side, 1, FARMLAND);
            }
            Container chest = rig.placeChestWhereSheStands();
            chest.setItem(0, new ItemStack(Items.CARROT, 64));
            chest.setItem(1, new ItemStack(Items.WHEAT_SEEDS, 64));

            rig.work();

            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.CARROTS), "carrots are in storage, so they are planted, found " + rig.stateAbove(0, 1));
            helper.assertTrue(rig.stateAbove(-1, 1).is(Blocks.WHEAT), "wheat seeds are in storage, so they are planted, found " + rig.stateAbove(-1, 1));
            helper.assertTrue(rig.stateAbove(1, 1).isAir(), "no potatoes anywhere, so that square waits");
            helper.assertTrue(rig.isWaitingBeforeAskingStorageAgain(), "only the missing potatoes make her wait");
            helper.assertFalse(CompanionFarmingController.isActive(rig.companion), "with only the missing seed left the job should rest, not hold on");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmerFreesTheFieldWhenSomethingElseTakesOverAndKeepsTheSeedsItStillNeeds(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.WHEAT));
            plan.assign(1, 1, id(Blocks.WHEAT));
            leaveEverythingElseEmpty(plan, 0, 1, 1, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);
            rig.setGround(1, 1, FARMLAND);
            rig.give(Items.WHEAT_SEEDS, 2);
            rig.give(Items.CARROT, 2);

            helper.assertTrue(CompanionFarmingController.isActive(rig.companion), "bare farmland and seeds in cargo start the job");
            helper.assertTrue(rig.site().isClaimedBy(rig.companion), "the working farmer holds the field");
            CompanionFarmingController.onLoseControl(rig.companion, ControlLossReason.INTERRUPTED);
            helper.assertFalse(rig.site().isClaimed(), "a farmer pulled away must not keep the field");
            helper.assertTrue(CompanionFarmingController.isReplantableSeed(rig.companion, new ItemStack(Items.WHEAT_SEEDS)),
                    "seeds for squares that are still bare stay with the farmer");
            helper.assertFalse(CompanionFarmingController.isReplantableSeed(rig.companion, new ItemStack(Items.CARROT)),
                    "a seed the field does not plan is not kept");

            rig.work();
            helper.assertTrue(rig.stateAbove(0, 1).is(Blocks.WHEAT) && rig.stateAbove(1, 1).is(Blocks.WHEAT), "the farmer takes the field again and plants it");
            CompanionFarmingController.onLoseControl(rig.companion, ControlLossReason.RELEASED);
            helper.runAfterDelay(1, () -> {
                helper.assertFalse(CompanionFarmingController.isReplantableSeed(rig.companion, new ItemStack(Items.WHEAT_SEEDS)),
                        "once every square is planted the seeds may go to storage");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void farmerDoesNotHoldAFieldItCanOnlyWaitFor(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.WHEAT));
            leaveEverythingElseEmpty(plan, 0, 1);
            rig.configure(plan);
            rig.setGround(0, 1, FARMLAND);

            helper.assertFalse(CompanionFarmingController.isActive(rig.companion), "no seeds anywhere leaves nothing to do");
            helper.assertFalse(rig.site().isClaimed(), "a farmer with no seeds and none in storage must leave the field free");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void siteKeepsItsCropPlanThroughSaveAndLoadAndReadsOldSingleCropSites(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = rig.site();
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 1, id(Blocks.CARROTS));
            plan.leaveEmpty(1, 1);
            plan.assign(-1, -1, id(Blocks.MELON_STEM));
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(3);
            site.setFieldLength(3);
            site.setCropPlan(plan);

            CompoundTag saved = site.saveWithoutMetadata(helper.getLevel().registryAccess());
            site.setCrop(id(Blocks.POTATOES));
            helper.assertTrue(site.cropBlockAt(0, 1) == Blocks.POTATOES, "setCrop makes the whole field one crop again");
            site.loadWithComponents(saved, helper.getLevel().registryAccess());

            helper.assertTrue(site.cropBlockAt(0, 1) == Blocks.CARROTS, "the carrot square is restored");
            helper.assertTrue(site.cropBlockAt(1, 1) == null, "the empty square is restored");
            helper.assertTrue(site.cropBlockAt(-1, -1) == Blocks.MELON_STEM, "the melon square is restored");
            helper.assertTrue(site.cropBlockAt(1, -1) == Blocks.WHEAT, "unassigned squares follow the default crop");

            CompoundTag oldSite = new CompoundTag();
            oldSite.putString("CropBlockId", "minecraft:carrots");
            site.loadWithComponents(oldSite, helper.getLevel().registryAccess());
            helper.assertTrue(site.cropBlockAt(0, 0) == Blocks.CARROTS, "an old site grows its one crop on every square");
            helper.assertTrue(site.cropBlockAt(1, 1) == Blocks.CARROTS, "an old site grows its one crop on every square");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void siteRefusesCropsItCannotTend(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = rig.site();
            FieldCropPlan plan = FieldCropPlan.unassigned();
            plan.assign(0, 0, id(Blocks.STONE));
            plan.assign(1, 0, id(Blocks.CARROTS));
            site.setCropPlan(plan);

            helper.assertTrue(site.cropBlockAt(0, 0) == Blocks.WHEAT, "stone is not a crop, so the square falls back to the default");
            helper.assertTrue(site.cropBlockAt(1, 0) == Blocks.CARROTS, "carrots are accepted");
            site.setCrop(id(Blocks.STONE));
            helper.assertTrue(site.cropBlockId().equals(id(Blocks.WHEAT)), "the default crop is unchanged by a refused crop");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void cropListOffersEveryVanillaSeedExactlyOnce(GameTestHelper helper) {
        Map<Item, Block> blockBySeed = new HashMap<>();
        Set<Item> seen = new HashSet<>();
        for (FieldCropOptions.Option option : FieldCropOptions.all(helper.getLevel())) {
            helper.assertTrue(seen.add(option.seed()), "seed listed twice: " + option.seed());
            blockBySeed.put(option.seed(), option.block());
        }

        helper.assertTrue(blockBySeed.get(Items.WHEAT_SEEDS) == Blocks.WHEAT, "wheat seeds");
        helper.assertTrue(blockBySeed.get(Items.BEETROOT_SEEDS) == Blocks.BEETROOTS, "beetroot seeds");
        helper.assertTrue(blockBySeed.get(Items.MELON_SEEDS) == Blocks.MELON_STEM, "melon seeds");
        helper.assertTrue(blockBySeed.get(Items.PUMPKIN_SEEDS) == Blocks.PUMPKIN_STEM, "pumpkin seeds");
        helper.assertTrue(blockBySeed.get(Items.TORCHFLOWER_SEEDS) == Blocks.TORCHFLOWER_CROP, "torchflower seeds");
        helper.assertTrue(blockBySeed.get(Items.PITCHER_POD) == Blocks.PITCHER_CROP, "pitcher pods");
        helper.assertTrue(blockBySeed.get(Items.CARROT) == Blocks.CARROTS, "carrots");
        helper.assertTrue(blockBySeed.get(Items.POTATO) == Blocks.POTATOES, "potatoes");
        helper.assertTrue(blockBySeed.get(Items.SWEET_BERRIES) == Blocks.SWEET_BERRY_BUSH, "sweet berries");
        helper.assertTrue(blockBySeed.get(Items.NETHER_WART) == Blocks.NETHER_WART, "nether wart");
        helper.succeed();
    }
}
