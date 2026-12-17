package com.dorosz.dropzone.gametest;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionBedSleepGoal;
import com.dorosz.dropzone.ai.fishing.CompanionFisherBedtimeDropOffGoal;
import com.dorosz.dropzone.ai.fishing.CompanionFishingController;
import com.dorosz.dropzone.ai.fishing.CompanionFishingState;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class FisherDropOffGameTests {
    private FisherDropOffGameTests() {}

    private static final long NIGHT = 14000L;
    private static final long DAYTIME = 1000L;
    private static final long ONE_DAY = 24000L;
    private static final int DROP_OFF_TIMEOUT_TICKS = 200;

    private static final class Rig {
        final GameTestHelper helper;
        final CompanionEntity companion;
        final BlockPos markerPos;
        final BlockPos chestPos;
        final BlockPos poolCenter;

        Rig(GameTestHelper helper) {
            this.helper = helper;
            this.companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
            helper.assertTrue(this.companion != null, "companion entity creation failed");
            this.companion.setUUID(UUID.randomUUID());
            BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
            this.companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            this.companion.setHomePos(home, helper.getLevel().dimension());
            this.companion.setMode(CompanionMode.HOME);
            this.companion.setJobEnabled(WorkJob.FISHING, true);
            this.companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
            this.companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));

            this.markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
            this.chestPos = helper.absolutePos(new BlockPos(1, 2, 3));
            this.poolCenter = helper.absolutePos(new BlockPos(8, 2, 3));
            helper.getLevel().setBlockAndUpdate(
                    this.markerPos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
            );
            int halfSize = 1;
            int outer = halfSize + 4;
            for (int dx = -outer; dx <= outer; dx++) {
                for (int dz = -outer; dz <= outer; dz++) {
                    boolean water = Math.abs(dx) <= halfSize && Math.abs(dz) <= halfSize;
                    helper.getLevel().setBlockAndUpdate(this.poolCenter.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                    helper.getLevel().setBlockAndUpdate(this.poolCenter.offset(dx, 0, dz), water ? Blocks.WATER.defaultBlockState() : Blocks.STONE.defaultBlockState());
                    helper.getLevel().setBlockAndUpdate(this.poolCenter.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
                    helper.getLevel().setBlockAndUpdate(this.poolCenter.offset(dx, 2, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }

        Container placeSiteChest() {
            this.helper.getLevel().setBlockAndUpdate(this.chestPos, Blocks.CHEST.defaultBlockState());
            return AssignedStorage.resolveContainerAt(this.helper.getLevel(), this.chestPos).orElseThrow();
        }

        void claimTheSiteAndStandAtTheWater() {
            WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) this.helper.getLevel().getBlockEntity(this.markerPos);
            this.helper.assertTrue(site != null, "the marker block entity should exist by now");
            site.setCategory(WorkJob.FISHING);
            this.helper.assertTrue(CompanionFishingController.isActive(this.companion), "the fisher should find and claim the fishing hole");
            BlockPos stand = this.companion.getFishingState().standPos();
            this.helper.assertTrue(stand != null, "the claimed hole should come with a standing position");
            this.companion.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        }

        void carryCatch(Item item, int count) {
            this.companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(item, count));
            this.companion.getFishingState().noteCatch(count);
        }

        boolean tickUntilDropOffEnds() {
            CompanionFishingState state = this.companion.getFishingState();
            for (int tick = 0; tick < DROP_OFF_TIMEOUT_TICKS; tick++) {
                BlockPos stop = state.chestVisit().currentTarget();
                BlockPos beside = stop != null ? stop : this.chestPos;
                this.companion.setPos(beside.getX() + 1.5, beside.getY(), beside.getZ() + 0.5);
                CompanionFishingController.tick(this.companion);
                if (!state.isDroppingOff()) {
                    return true;
                }
            }
            return false;
        }

        int cargoCount(Item item) {
            return countIn(this.companion.getInventory(), item, CompanionEntity.HOTBAR_SIZE);
        }

        void finish() {
            CompanionFishingController.debugReset(this.companion);
            this.helper.succeed();
        }
    }

    private static int countIn(Container container, Item item, int fromSlot) {
        int total = 0;
        for (int slot = fromSlot; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFisherHoldingTenCatchesTakesThemToTheSiteChestAndKeepsItsRod(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        Container chest = rig.placeSiteChest();
        helper.runAfterDelay(1, () -> {
            rig.claimTheSiteAndStandAtTheWater();
            rig.carryCatch(Items.COD, CompanionFishingController.CATCHES_BEFORE_DROP_OFF);

            CompanionFishingController.tick(rig.companion);
            helper.assertTrue(rig.companion.getFishingState().isDroppingOff(), "ten catches in cargo should send the fisher to the site chest");
            helper.assertTrue(rig.tickUntilDropOffEnds(), "the drop-off trip should finish once the fisher has arrived and held the lid open");

            helper.assertValueEqual(countIn(chest, Items.COD, 0), CompanionFishingController.CATCHES_BEFORE_DROP_OFF, "cod in the site chest");
            helper.assertValueEqual(rig.cargoCount(Items.COD), 0, "cod left in cargo");
            helper.assertValueEqual(rig.companion.getInventory().countItem(Items.FISHING_ROD), 1, "the rod stays with the fisher");
            helper.assertValueEqual(CompanionFishingController.catchStillHeld(rig.companion), 0, "nothing is left counted as held");
            helper.assertTrue(CompanionFishingController.isActive(rig.companion), "the fisher goes back to its hole afterwards");
            rig.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFisherBelowTenCatchesKeepsFishingWithoutATripToTheChest(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        Container chest = rig.placeSiteChest();
        helper.runAfterDelay(1, () -> {
            rig.claimTheSiteAndStandAtTheWater();
            rig.carryCatch(Items.COD, CompanionFishingController.CATCHES_BEFORE_DROP_OFF - 1);

            for (int tick = 0; tick < 5; tick++) {
                CompanionFishingController.tick(rig.companion);
                helper.assertFalse(rig.companion.getFishingState().isDroppingOff(), "nine catches are not enough to leave the water");
            }
            helper.assertValueEqual(countIn(chest, Items.COD, 0), 0, "nothing reaches the chest yet");
            helper.assertValueEqual(rig.cargoCount(Items.COD), CompanionFishingController.CATCHES_BEFORE_DROP_OFF - 1, "the catch stays in cargo");
            rig.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCountOfCatchesALongGoneDepositLeftBehindDoesNotSendTheFisherAnywhere(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        rig.placeSiteChest();
        helper.runAfterDelay(1, () -> {
            rig.claimTheSiteAndStandAtTheWater();
            rig.companion.getFishingState().noteCatch(CompanionFishingController.CATCHES_BEFORE_DROP_OFF);

            CompanionFishingController.tick(rig.companion);
            helper.assertFalse(rig.companion.getFishingState().isDroppingOff(), "the catch was already handed over at a break, so there is nothing to carry");
            helper.assertValueEqual(rig.companion.getFishingState().caughtSinceDropOff(), 0, "the stale count is dropped to what cargo really holds");
            rig.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aFisherWithNoChestInReachKeepsFishingAndAsksAgainAfterTheCooldown(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        helper.runAfterDelay(1, () -> {
            rig.claimTheSiteAndStandAtTheWater();
            rig.carryCatch(Items.COD, CompanionFishingController.CATCHES_BEFORE_DROP_OFF);

            CompanionFishingController.tick(rig.companion);
            helper.assertFalse(rig.companion.getFishingState().isDroppingOff(), "with no chest anywhere there is nowhere to go");
            helper.assertValueEqual(rig.cargoCount(Items.COD), CompanionFishingController.CATCHES_BEFORE_DROP_OFF, "the catch stays in cargo");

            Container chest = rig.placeSiteChest();
            CompanionFishingController.tick(rig.companion);
            helper.assertFalse(rig.companion.getFishingState().isDroppingOff(), "the fisher does not look again straight away");

            helper.runAfterDelay(ChestTripController.WITHDRAW_RETRY_COOLDOWN_TICKS + 5, () -> {
                CompanionFishingController.tick(rig.companion);
                helper.assertTrue(rig.companion.getFishingState().isDroppingOff(), "once the cooldown is over the new chest is used");
                helper.assertTrue(rig.tickUntilDropOffEnds(), "the drop-off trip should finish");
                helper.assertValueEqual(countIn(chest, Items.COD, 0), CompanionFishingController.CATCHES_BEFORE_DROP_OFF, "cod in the new chest");
                rig.finish();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFisherWhoseSiteChestIsFullKeepsItsCatchAndDoesNotHammerTheChest(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        Container chest = rig.placeSiteChest();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        helper.runAfterDelay(1, () -> {
            rig.claimTheSiteAndStandAtTheWater();
            rig.carryCatch(Items.COD, CompanionFishingController.CATCHES_BEFORE_DROP_OFF);

            CompanionFishingController.tick(rig.companion);
            helper.assertTrue(rig.companion.getFishingState().isDroppingOff(), "the fisher cannot tell the chest is full until it looks");
            helper.assertTrue(rig.tickUntilDropOffEnds(), "a chest that takes nothing ends the trip at once");
            helper.assertValueEqual(rig.cargoCount(Items.COD), CompanionFishingController.CATCHES_BEFORE_DROP_OFF, "the catch stays in cargo");
            helper.assertValueEqual(countIn(chest, Items.COD, 0), 0, "nothing fits in the chest");

            for (int tick = 0; tick < 5; tick++) {
                CompanionFishingController.tick(rig.companion);
                helper.assertFalse(rig.companion.getFishingState().isDroppingOff(), "the fisher waits out the cooldown before trying the full chest again");
            }
            rig.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDropOffTripSurvivesAnInterruptionButNotARelease(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        rig.placeSiteChest();
        helper.runAfterDelay(1, () -> {
            rig.claimTheSiteAndStandAtTheWater();
            rig.carryCatch(Items.COD, CompanionFishingController.CATCHES_BEFORE_DROP_OFF);
            CompanionFishingController.tick(rig.companion);
            helper.assertTrue(rig.companion.getFishingState().isDroppingOff(), "the trip has begun");

            CompanionFishingController.onLoseControl(rig.companion, ControlLossReason.INTERRUPTED);
            helper.assertTrue(rig.companion.getFishingState().isDroppingOff(), "an interruption such as a fight leaves the trip to resume");

            CompanionFishingController.onLoseControl(rig.companion, ControlLossReason.RELEASED);
            helper.assertFalse(rig.companion.getFishingState().isDroppingOff(), "a released job does not carry a half trip into its next stretch");
            rig.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theBedtimeDropOffTakesTheCatchToTheSiteChestOncePerNight(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        Container chest = rig.placeSiteChest();
        long[] clock = {NIGHT};
        CompanionFisherBedtimeDropOffGoal goal = new CompanionFisherBedtimeDropOffGoal(rig.companion, level -> clock[0]);
        helper.runAfterDelay(1, () -> {
            rig.claimTheSiteAndStandAtTheWater();
            rig.carryCatch(Items.SALMON, 6);

            helper.assertTrue(goal.canUse(), "a fisher holding a catch at nightfall goes to the chest before bed");
            goal.start();
            for (int tick = 0; tick < DROP_OFF_TIMEOUT_TICKS && goal.canContinueToUse(); tick++) {
                rig.companion.setPos(rig.chestPos.getX() + 1.5, rig.chestPos.getY(), rig.chestPos.getZ() + 0.5);
                goal.tick();
            }
            goal.stop();
            helper.assertFalse(goal.canContinueToUse(), "the errand ends once the chest visit is over");
            helper.assertValueEqual(countIn(chest, Items.SALMON, 0), 6, "salmon in the site chest");
            helper.assertValueEqual(rig.cargoCount(Items.SALMON), 0, "salmon left in cargo");

            rig.carryCatch(Items.COD, 4);
            helper.assertFalse(goal.canUse(), "one errand a night is enough");
            clock[0] = NIGHT + ONE_DAY;
            helper.assertTrue(goal.canUse(), "the next night brings another errand");
            rig.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theBedtimeDropOffStaysAsleepInDaylightAndForCompanionsThatCaughtNothing(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        rig.placeSiteChest();
        long[] clock = {DAYTIME};
        CompanionFisherBedtimeDropOffGoal goal = new CompanionFisherBedtimeDropOffGoal(rig.companion, level -> clock[0]);
        helper.runAfterDelay(1, () -> {
            rig.claimTheSiteAndStandAtTheWater();
            rig.carryCatch(Items.COD, 3);

            helper.assertFalse(goal.canUse(), "nothing happens before night");

            clock[0] = NIGHT;
            rig.companion.getFishingState().catchStillHeld(0);
            helper.assertFalse(goal.canUse(), "a companion that caught nothing keeps to its usual night, whatever else it carries");
            rig.companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE + 1, new ItemStack(Items.COBBLESTONE, 20));
            helper.assertFalse(goal.canUse(), "other jobs' cargo does not start the errand");
            rig.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theBedtimeDropOffLeavesACompanionAlreadyOnItsWayToBedAlone(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        rig.placeSiteChest();
        CompanionFisherBedtimeDropOffGoal goal = new CompanionFisherBedtimeDropOffGoal(rig.companion, level -> NIGHT);
        helper.runAfterDelay(1, () -> {
            rig.claimTheSiteAndStandAtTheWater();
            rig.carryCatch(Items.COD, 3);

            BlockPos bed = helper.absolutePos(new BlockPos(0, 2, 8));
            rig.companion.sleep().claimBed(bed);
            helper.assertFalse(goal.canUse(), "a companion that has already claimed a bed goes there");
            rig.companion.sleep().releaseClaimedBed();
            helper.assertTrue(goal.canUse(), "with no bed claimed the errand is still due");
            rig.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theBedtimeDropOffWithNoChestToVisitStaysOutOfTheWay(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        CompanionFisherBedtimeDropOffGoal goal = new CompanionFisherBedtimeDropOffGoal(rig.companion, level -> NIGHT);
        helper.runAfterDelay(1, () -> {
            rig.claimTheSiteAndStandAtTheWater();
            rig.carryCatch(Items.COD, 3);
            helper.assertFalse(goal.canUse(), "with nowhere to put the catch the companion goes straight to bed");
            rig.finish();
        });
    }

    @GameTest(template = "empty")
    public static void theBedtimeDropOffRunsBeforeTheBedGoalCanTakeOver(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        int errandPriority = Integer.MAX_VALUE;
        int bedPriority = Integer.MAX_VALUE;
        for (var wrapped : rig.companion.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof CompanionFisherBedtimeDropOffGoal) {
                errandPriority = wrapped.getPriority();
            } else if (wrapped.getGoal() instanceof CompanionBedSleepGoal) {
                bedPriority = wrapped.getPriority();
            }
        }
        helper.assertTrue(errandPriority != Integer.MAX_VALUE, "the errand goal is registered on every companion");
        helper.assertTrue(bedPriority != Integer.MAX_VALUE, "the bed goal is registered on every companion");
        helper.assertTrue(errandPriority < bedPriority, "the errand has to be picked before the bed goal can start (lower number wins)");
        helper.succeed();
    }
}
