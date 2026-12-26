package com.dorosz.dropzone.gametest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.ArrivalDropOff;
import com.dorosz.dropzone.ai.CompanionArrivalDropOffGoal;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.homebase.ContainerAnimation;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.WorkSiteKind;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class ArrivalDropOffGameTests {
    private ArrivalDropOffGameTests() {}

    private static final String DAY_BATCH = "arrivalDropOff";
    private static final String NIGHT_BATCH = "arrivalDropOffBedtime";
    private static final long DAYTIME = 1000L;
    private static final long NIGHT = 14000L;
    private static final int TRIP_TICKS = 400;
    private static final int PLACEMENT_TICK = 2;
    private static final int CHEST_SLOTS = 27;

    private static final class Rig {
        final GameTestHelper helper;
        final CompanionEntity companion;
        final UUID owner;
        final ChestVisit visit = new ChestVisit();
        final CompanionArrivalDropOffGoal goal;

        Rig(GameTestHelper helper) {
            this(helper, UUID.randomUUID(), 0);
        }

        Rig(GameTestHelper helper, UUID owner, int xOffset) {
            this.helper = helper;
            this.owner = owner;
            helper.getLevel().setDayTime(DAYTIME);
            this.companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
            helper.assertTrue(this.companion != null, "companion entity creation failed");
            this.companion.setUUID(UUID.randomUUID());
            this.companion.setOwnerUUID(owner);
            BlockPos home = this.at(xOffset, 2, 0);
            this.companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            this.companion.setHomePos(home, helper.getLevel().dimension());
            this.companion.setMode(CompanionMode.HOME);
            this.companion.setJobEnabled(WorkJob.WOOD_CUTTING, true);
            this.companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
            this.goal = new CompanionArrivalDropOffGoal(this.companion, this.visit);
        }

        BlockPos at(int x, int y, int z) {
            return this.helper.absolutePos(new BlockPos(x, y, z));
        }

        WorkSiteMarkerBlockEntity placeSite(BlockPos pos, WorkJob job) {
            this.helper.getLevel().setBlockAndUpdate(
                    pos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
            );
            WorkSiteMarkerBlockEntity site = markerAt(this.helper, pos);
            site.setCategory(job);
            site.setPlacedBy(this.owner);
            return site;
        }

        WorkSiteMarkerBlockEntity placeStorehouse(BlockPos pos) {
            WorkSiteMarkerBlockEntity site = this.placeSite(pos, WorkJob.FARMING);
            site.setKind(WorkSiteKind.STOREHOUSE);
            site.setStorehouseWidth(5);
            site.setStorehouseLength(5);
            site.setStorehouseHeight(3);
            return site;
        }

        Container placeChest(BlockPos pos) {
            this.helper.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            return this.chestAt(pos);
        }

        Container chestAt(BlockPos pos) {
            return AssignedStorage.resolveContainerAt(this.helper.getLevel(), pos).orElseThrow();
        }

        void carry(ItemStack stack) {
            ItemStack leftover = AssignedStorage.insertIntoCargo(this.companion, stack);
            this.helper.assertTrue(leftover.isEmpty(), "the test bag has room for " + stack);
        }

        void carry(Item item, int count) {
            this.carry(new ItemStack(item, count));
        }

        int carried(Item item) {
            return AssignedStorage.cargoCounts(this.companion).getOrDefault(item, 0);
        }

        Map<Item, Integer> bagCounts() {
            return new HashMap<>(AssignedStorage.cargoCounts(this.companion));
        }

        void arriveFromAnAdventure() {
            this.companion.markArrivalDropOffPending();
        }

        boolean step(BlockPos fallback) {
            if (!this.goal.canContinueToUse()) {
                return true;
            }
            BlockPos stop = this.visit.currentTarget();
            BlockPos beside = stop != null ? stop : fallback;
            this.companion.setPos(beside.getX() + 1.5, beside.getY(), beside.getZ() + 0.5);
            this.goal.tick();
            return false;
        }

        boolean runTrip(BlockPos fallback) {
            this.goal.start();
            for (int tick = 1; tick <= TRIP_TICKS; tick++) {
                if (this.step(fallback)) {
                    this.goal.stop();
                    return true;
                }
            }
            this.goal.stop();
            return false;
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

    private static void fillAllButSlots(Container chest, int freeSlots) {
        for (int slot = 0; slot < chest.getContainerSize() - freeSlots; slot++) {
            chest.setItem(slot, new ItemStack(Items.DIAMOND_SWORD));
        }
    }

    private static int total(Map<Item, Integer> counts) {
        return counts.values().stream().mapToInt(Integer::intValue).sum();
    }

    private static final List<Item> LOOT = List.of(Items.COBBLESTONE, Items.ROTTEN_FLESH, Items.BONE, Items.STRING, Items.GUNPOWDER, Items.DIAMOND);

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 400)
    public static void aCompanionReturningFromAnAdventureEmptiesItsBagIntoTheStorehouseAndKeepsItsGear(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos marker = rig.at(3, 2, 9);
        BlockPos chestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeStorehouse(marker);
            rig.placeChest(chestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.carry(Items.COBBLESTONE, 20);
            rig.carry(Items.ROTTEN_FLESH, 4);
            rig.carry(Items.DIAMOND, 3);
            rig.carry(Items.OAK_SAPLING, 8);
            rig.carry(Items.IRON_SWORD, 1);
            rig.carry(Items.BOW, 1);
            rig.carry(Items.IRON_CHESTPLATE, 1);
            rig.carry(Items.SHIELD, 1);
            rig.carry(Items.POTION, 1);
            rig.arriveFromAnAdventure();
            helper.assertTrue(rig.goal.canUse(), "a bag with loot and a storehouse with a chest starts the trip");
            helper.assertFalse(rig.companion.isArrivalDropOffPending(), "starting the trip uses up the arrival");
            helper.assertTrue(rig.runTrip(chestPos), "the trip should finish");
            Container chest = rig.chestAt(chestPos);
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.COBBLESTONE), 20, "cobblestone in the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.ROTTEN_FLESH), 4, "rotten flesh in the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.DIAMOND), 3, "diamonds in the storehouse");
            for (Item item : List.of(Items.COBBLESTONE, Items.ROTTEN_FLESH, Items.DIAMOND)) {
                helper.assertValueEqual(rig.carried(item), 0, "the bag is empty of " + item);
            }
            for (Item item : List.of(Items.OAK_SAPLING, Items.IRON_SWORD, Items.BOW, Items.IRON_CHESTPLATE, Items.SHIELD, Items.POTION)) {
                helper.assertTrue(rig.carried(item) > 0, "the companion keeps " + item);
                helper.assertValueEqual(AssignedStorage.countItem(chest, item), 0, item + " must not be stored");
            }
            helper.assertValueEqual(rig.carried(Items.OAK_SAPLING), 8, "the reserved saplings are all still in the bag");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 200)
    public static void theKeepRuleCoversWeaponsToolsArmorShieldsAndPotionsButNotLoot(GameTestHelper helper) {
        for (Item item : List.of(
                Items.IRON_SWORD, Items.DIAMOND_AXE, Items.IRON_PICKAXE, Items.IRON_HOE, Items.BOW, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.LEATHER_BOOTS,
                Items.SHIELD, Items.POTION, Items.SPLASH_POTION
        )) {
            helper.assertTrue(ArrivalDropOff.isSpareGear(new ItemStack(item)), item + " is spare gear");
        }
        for (Item item : List.of(
                Items.COBBLESTONE, Items.ROTTEN_FLESH, Items.DIAMOND, Items.ARROW, Items.WHEAT, Items.ENDER_PEARL, Items.BONE, Items.STICK, Items.GLASS_BOTTLE, Items.COOKED_BEEF
        )) {
            helper.assertFalse(ArrivalDropOff.isSpareGear(new ItemStack(item)), item + " is loot");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 200)
    public static void aCompanionThatNeverLeftHomeDoesNotMakeTheTrip(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos marker = rig.at(3, 2, 9);
        BlockPos chestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeStorehouse(marker);
            rig.placeChest(chestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.carry(Items.COBBLESTONE, 20);
            helper.assertFalse(rig.companion.isArrivalDropOffPending(), "a companion that was never away has nothing pending");
            helper.assertFalse(rig.goal.canUse(), "no arrival, no trip");
            helper.assertValueEqual(rig.carried(Items.COBBLESTONE), 20, "the bag is untouched");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 200)
    public static void anArrivalOutsideTheHomeRadiusWaitsUntilTheCompanionIsInside(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos marker = rig.at(3, 2, 9);
        BlockPos chestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeStorehouse(marker);
            rig.placeChest(chestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.carry(Items.COBBLESTONE, 20);
            rig.arriveFromAnAdventure();
            BlockPos far = rig.at(60, 2, 0);
            rig.companion.setPos(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
            helper.assertFalse(rig.goal.canUse(), "still walking home, outside the home radius");
            helper.assertTrue(rig.companion.isArrivalDropOffPending(), "the arrival is still waiting");
            BlockPos inside = rig.at(2, 2, 2);
            rig.companion.setPos(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
            helper.assertTrue(rig.goal.canUse(), "inside the home radius the trip starts");
            rig.goal.stop();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 200)
    public static void aCompanionStillOutAndAboutKeepsItsArrivalForLater(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos marker = rig.at(3, 2, 9);
        BlockPos chestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeStorehouse(marker);
            rig.placeChest(chestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.carry(Items.COBBLESTONE, 20);
            rig.arriveFromAnAdventure();
            rig.companion.setMode(CompanionMode.FOLLOW);
            helper.assertFalse(rig.goal.canUse(), "a following companion never starts the trip");
            helper.assertTrue(rig.companion.isArrivalDropOffPending(), "the arrival waits for the companion to be home");
            rig.companion.setMode(CompanionMode.HOME);
            helper.assertTrue(rig.goal.canUse(), "back in Home mode inside the radius the trip starts");
            rig.goal.stop();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 200)
    public static void aCompanionInAFightWaitsAndOneAlreadyWorkingForgetsTheArrival(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos marker = rig.at(3, 2, 9);
        BlockPos chestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeStorehouse(marker);
            rig.placeChest(chestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.carry(Items.COBBLESTONE, 20);
            rig.arriveFromAnAdventure();
            Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
            rig.companion.setTarget(zombie);
            helper.assertTrue(rig.companion.getTarget() != null, "the test needs the companion to have a target");
            helper.assertFalse(rig.goal.canUse(), "no trip during a fight");
            helper.assertTrue(rig.companion.isArrivalDropOffPending(), "the arrival waits for the fight to end");
            rig.companion.setTarget(null);
            rig.companion.setWorkJobRunning(true);
            helper.assertFalse(rig.goal.canUse(), "a companion already working leaves the deposit to its job");
            helper.assertFalse(rig.companion.isArrivalDropOffPending(), "and the arrival is forgotten");
            helper.assertValueEqual(rig.carried(Items.COBBLESTONE), 20, "the bag is untouched");
            rig.companion.setWorkJobRunning(false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = NIGHT_BATCH, timeoutTicks = 200)
    public static void aCompanionArrivingAtNightWaitsForTheMorning(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos marker = rig.at(3, 2, 9);
        BlockPos chestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeStorehouse(marker);
            rig.placeChest(chestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.carry(Items.COBBLESTONE, 20);
            rig.arriveFromAnAdventure();
            helper.getLevel().setDayTime(NIGHT);
            helper.assertFalse(rig.goal.canUse(), "at night the companion goes to bed instead");
            helper.assertTrue(rig.companion.isArrivalDropOffPending(), "the arrival waits for the morning");
            helper.getLevel().setDayTime(DAYTIME);
            helper.assertTrue(rig.goal.canUse(), "in the morning the trip starts");
            rig.goal.stop();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 400)
    public static void aFullStorehouseMakesNoTripAndTheBagStaysIntact(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos marker = rig.at(3, 2, 9);
        BlockPos chestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeStorehouse(marker);
            rig.placeChest(chestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            fillAllButSlots(rig.chestAt(chestPos), 0);
            for (Item item : LOOT) {
                rig.carry(item, 3);
            }
            rig.arriveFromAnAdventure();
            helper.assertFalse(rig.goal.canUse(), "no chest has room, so there is no trip");
            helper.assertFalse(rig.companion.isArrivalDropOffPending(), "and the arrival is used up, so nothing is retried");
            helper.assertFalse(rig.goal.canUse(), "asking again does not start anything either");
            for (Item item : LOOT) {
                helper.assertValueEqual(rig.carried(item), 3, item + " stays in the bag when there is nowhere to put it");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 400)
    public static void withNoStorehouseTheBagStaysEvenBesideARememberedSiteChest(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos siteMarker = rig.at(6, 2, 2);
        BlockPos siteChestPos = rig.at(7, 2, 2);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(siteMarker, WorkJob.FARMING);
            rig.placeChest(siteChestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.companion.rememberLastWorkSite(siteMarker);
            rig.carry(Items.WHEAT, 5);
            rig.carry(Items.COBBLESTONE, 20);
            rig.arriveFromAnAdventure();
            helper.assertFalse(rig.goal.canUse(), "with no storehouse there is nowhere to take the bag");
            helper.assertValueEqual(AssignedStorage.countItem(rig.chestAt(siteChestPos), Items.WHEAT), 0, "the site chest is not a drop-off for a returning adventurer");
            helper.assertValueEqual(AssignedStorage.countItem(rig.chestAt(siteChestPos), Items.COBBLESTONE), 0, "not even for junk when there is no storehouse");
            helper.assertValueEqual(rig.carried(Items.WHEAT), 5, "the wheat is still in the bag");
            helper.assertValueEqual(rig.carried(Items.COBBLESTONE), 20, "the cobblestone is still in the bag");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 400)
    public static void aRememberedSiteChestIsNotVisitedWhenAStorehouseExists(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos siteMarker = rig.at(6, 2, 2);
        BlockPos siteChestPos = rig.at(7, 2, 2);
        BlockPos storeMarker = rig.at(3, 2, 9);
        BlockPos storeChestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(siteMarker, WorkJob.FARMING);
            rig.placeChest(siteChestPos);
            rig.placeStorehouse(storeMarker);
            rig.placeChest(storeChestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.companion.rememberLastWorkSite(siteMarker);
            rig.carry(Items.WHEAT, 5);
            rig.carry(Items.COBBLESTONE, 20);
            rig.arriveFromAnAdventure();
            helper.assertTrue(rig.goal.canUse(), "the storehouse takes the bag");
            helper.assertTrue(rig.runTrip(storeChestPos), "the trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(rig.chestAt(siteChestPos), Items.WHEAT), 0, "even the wheat a farm chest would take goes to the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(rig.chestAt(storeChestPos), Items.WHEAT), 5, "wheat in the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(rig.chestAt(storeChestPos), Items.COBBLESTONE), 20, "cobblestone in the storehouse");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 600)
    public static void aBagTooBigForOneStorehouseChestVisitsTheNext(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos marker = rig.at(3, 2, 9);
        List<BlockPos> chests = List.of(rig.at(1, 2, 7), rig.at(3, 2, 7), rig.at(5, 2, 7));
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeStorehouse(marker);
            for (BlockPos pos : chests) {
                rig.placeChest(pos);
            }
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            for (BlockPos pos : chests) {
                fillAllButSlots(rig.chestAt(pos), 2);
            }
            for (Item item : LOOT) {
                rig.carry(item, 3);
            }
            int before = total(rig.bagCounts());
            rig.arriveFromAnAdventure();
            helper.assertTrue(rig.goal.canUse(), "the storehouse has room");
            helper.assertTrue(rig.runTrip(chests.get(0)), "the multi-stop trip should finish");
            int stored = 0;
            for (Item item : LOOT) {
                helper.assertValueEqual(rig.carried(item), 0, item + " left in the bag");
                for (BlockPos pos : chests) {
                    stored += AssignedStorage.countItem(rig.chestAt(pos), item);
                }
            }
            helper.assertValueEqual(stored, before, "everything the bag held is in the storehouse");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 400)
    public static void aStorehouseThatDoesNotReceiveDepositsOrBelongsToSomeoneElseIsIgnored(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos refusingMarker = rig.at(3, 2, 9);
        BlockPos refusingChest = rig.at(3, 2, 7);
        BlockPos strangersMarker = rig.at(9, 2, 9);
        BlockPos strangersChest = rig.at(9, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeStorehouse(refusingMarker).setReceivesDeposits(false);
            rig.placeChest(refusingChest);
            rig.placeStorehouse(strangersMarker).setPlacedBy(UUID.randomUUID());
            rig.placeChest(strangersChest);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.carry(Items.COBBLESTONE, 20);
            rig.arriveFromAnAdventure();
            helper.assertFalse(rig.goal.canUse(), "neither storehouse is a destination for this companion");
            helper.assertValueEqual(AssignedStorage.countItem(rig.chestAt(refusingChest), Items.COBBLESTONE), 0, "the storehouse that does not receive deposits stays empty");
            helper.assertValueEqual(AssignedStorage.countItem(rig.chestAt(strangersChest), Items.COBBLESTONE), 0, "someone else's storehouse stays empty");
            helper.assertValueEqual(rig.carried(Items.COBBLESTONE), 20, "the bag is untouched");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 600)
    public static void twoCompanionsArrivingTogetherLoseAndDuplicateNothing(GameTestHelper helper) {
        UUID owner = UUID.randomUUID();
        Rig first = new Rig(helper, owner, 0);
        Rig second = new Rig(helper, owner, 2);
        BlockPos marker = first.at(3, 2, 9);
        List<BlockPos> chests = List.of(first.at(1, 2, 7), first.at(3, 2, 7));
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            first.placeStorehouse(marker);
            for (BlockPos pos : chests) {
                first.placeChest(pos);
            }
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            for (BlockPos pos : chests) {
                fillAllButSlots(first.chestAt(pos), 5);
            }
            for (Item item : LOOT) {
                first.carry(item, 3);
                second.carry(item, 5);
            }
            first.carry(Items.IRON_SWORD, 1);
            second.carry(Items.SHIELD, 1);
            Map<Item, Integer> loot = new HashMap<>();
            for (Item item : LOOT) {
                loot.put(item, 8);
            }
            first.arriveFromAnAdventure();
            second.arriveFromAnAdventure();
            helper.assertTrue(first.goal.canUse(), "the first companion starts");
            helper.assertTrue(second.goal.canUse(), "the second companion starts");
            first.goal.start();
            second.goal.start();
            boolean firstDone = false;
            boolean secondDone = false;
            for (int tick = 1; tick <= TRIP_TICKS && !(firstDone && secondDone); tick++) {
                firstDone = firstDone || first.step(chests.get(0));
                secondDone = secondDone || second.step(chests.get(0));
            }
            first.goal.stop();
            second.goal.stop();
            helper.assertTrue(firstDone && secondDone, "both trips should finish");
            for (Item item : LOOT) {
                int held = first.carried(item) + second.carried(item);
                int stored = 0;
                for (BlockPos pos : chests) {
                    stored += AssignedStorage.countItem(first.chestAt(pos), item);
                }
                helper.assertValueEqual(held + stored, loot.get(item), item + " is neither lost nor duplicated");
            }
            for (BlockPos pos : chests) {
                helper.assertValueEqual(AssignedStorage.countItem(first.chestAt(pos), Items.IRON_SWORD), 0, "the spare sword is not stored");
                helper.assertValueEqual(AssignedStorage.countItem(first.chestAt(pos), Items.SHIELD), 0, "the spare shield is not stored");
            }
            helper.assertValueEqual(first.carried(Items.IRON_SWORD), 1, "the first companion keeps its sword");
            helper.assertValueEqual(second.carried(Items.SHIELD), 1, "the second companion keeps its shield");
            helper.succeed();
        });
    }

    private static void layFloor(GameTestHelper helper, int size) {
        for (int x = 0; x <= size; x++) {
            for (int z = 0; z <= size; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
                for (int y = 2; y <= 5; y++) {
                    helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private static CompanionEntity tickingCompanion(GameTestHelper helper, UUID owner, CompanionMode mode) {
        helper.getLevel().setDayTime(DAYTIME);
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion entity creation failed");
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(owner);
        BlockPos home = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(mode);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static void keepOnlyTheArrivalGoal(CompanionEntity companion) {
        companion.goalSelector.removeAllGoals(goal -> true);
        companion.targetSelector.removeAllGoals(goal -> true);
        companion.goalSelector.addGoal(6, new CompanionArrivalDropOffGoal(companion));
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 600)
    public static void aCompanionBroughtHomeFromFollowingWalksToTheStorehouseOnItsOwn(GameTestHelper helper) {
        layFloor(helper, 14);
        UUID owner = UUID.randomUUID();
        CompanionEntity companion = tickingCompanion(helper, owner, CompanionMode.FOLLOW);
        helper.assertTrue(
                companion.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.getGoal() instanceof CompanionArrivalDropOffGoal && goal.getPriority() == 6),
                "the entity registers the arrival goal at priority 6"
        );
        keepOnlyTheArrivalGoal(companion);
        BlockPos marker = helper.absolutePos(new BlockPos(9, 2, 11));
        BlockPos chestPos = helper.absolutePos(new BlockPos(9, 2, 9));
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            helper.getLevel().setBlockAndUpdate(
                    marker, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
            );
            WorkSiteMarkerBlockEntity site = markerAt(helper, marker);
            site.setCategory(WorkJob.FARMING);
            site.setPlacedBy(owner);
            site.setKind(WorkSiteKind.STOREHOUSE);
            site.setStorehouseWidth(5);
            site.setStorehouseLength(5);
            site.setStorehouseHeight(3);
            helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        });
        helper.runAfterDelay(PLACEMENT_TICK + 3, () -> {
            helper.assertTrue(companion.isArrivalDropOffPending(), "ticking in Follow mode marks the companion as away from home");
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 20));
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.ROTTEN_FLESH, 4));
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.IRON_SWORD));
            companion.setMode(CompanionMode.HOME);
        });
        helper.succeedWhen(() -> {
            Optional<Container> placed = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos);
            helper.assertTrue(placed.isPresent(), "the storehouse chest is not placed yet");
            Container chest = placed.get();
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.COBBLESTONE), 20, "the cobblestone reaches the storehouse by itself");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.ROTTEN_FLESH), 4, "the rotten flesh reaches the storehouse by itself");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.IRON_SWORD), 0, "the sword stays with the companion");
            helper.assertValueEqual(AssignedStorage.cargoCounts(companion).getOrDefault(Items.IRON_SWORD, 0), 1, "the companion still carries the sword");
            companion.discard();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH, timeoutTicks = 300)
    public static void aHomeCompanionThatNeverLeftDoesNotWalkToTheStorehouse(GameTestHelper helper) {
        layFloor(helper, 14);
        UUID owner = UUID.randomUUID();
        CompanionEntity companion = tickingCompanion(helper, owner, CompanionMode.HOME);
        keepOnlyTheArrivalGoal(companion);
        BlockPos marker = helper.absolutePos(new BlockPos(9, 2, 11));
        BlockPos chestPos = helper.absolutePos(new BlockPos(9, 2, 9));
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            helper.getLevel().setBlockAndUpdate(
                    marker, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
            );
            WorkSiteMarkerBlockEntity site = markerAt(helper, marker);
            site.setCategory(WorkJob.FARMING);
            site.setPlacedBy(owner);
            site.setKind(WorkSiteKind.STOREHOUSE);
            site.setStorehouseWidth(5);
            site.setStorehouseLength(5);
            site.setStorehouseHeight(3);
            helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 20));
        });
        helper.runAfterDelay(120, () -> {
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
            helper.assertFalse(companion.isArrivalDropOffPending(), "a companion in Home mode all along was never away");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.COBBLESTONE), 0, "nothing is stored without an arrival");
            helper.assertValueEqual(AssignedStorage.cargoCounts(companion).getOrDefault(Items.COBBLESTONE, 0), 20, "the bag is untouched");
            companion.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = DAY_BATCH)
    public static void aCompanionRemovedWhileItsDropOffChestIsOpenClosesTheLid(GameTestHelper helper) {
        Rig rig = new Rig(helper);
        BlockPos chestPos = rig.at(0, 2, 2);
        rig.placeChest(chestPos);
        helper.getLevel().addFreshEntity(rig.companion);
        rig.companion.goalSelector.addGoal(6, rig.goal);

        helper.runAfterDelay(1, () -> {
            ContainerAnimation.open(helper.getLevel(), chestPos);
            rig.visit.open(chestPos, 0);
            helper.assertTrue(ContainerAnimation.isHeldOpen(helper.getLevel(), chestPos), "expected the chest to be held open before removal");

            rig.companion.discard();

            helper.assertFalse(
                    ContainerAnimation.isHeldOpen(helper.getLevel(), chestPos),
                    "a goal that makes its own chest trip must close its chest when the companion is removed mid-visit"
            );
            helper.assertFalse(rig.visit.isOpen(), "the visit must be cleared with the lid");
            helper.succeed();
        });
    }
}
