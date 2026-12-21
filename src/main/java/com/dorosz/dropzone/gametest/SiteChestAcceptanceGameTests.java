package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.husbandry.HusbandrySupplyController;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.ai.work.CompanionJobGoal;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.worksite.CraftingBill;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.SiteAcceptance;
import com.dorosz.dropzone.worksite.WorkSiteKind;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class SiteChestAcceptanceGameTests {
    private SiteChestAcceptanceGameTests() {}

    private static final int TRIP_TICKS = 300;
    private static final int PLACEMENT_TICK = 2;

    private static final class Rig {
        final GameTestHelper helper;
        final CompanionEntity companion;
        final UUID owner = UUID.randomUUID();

        Rig(GameTestHelper helper, WorkJob job) {
            this.helper = helper;
            this.companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
            helper.assertTrue(this.companion != null, "companion entity creation failed");
            this.companion.setUUID(UUID.randomUUID());
            this.companion.setOwnerUUID(this.owner);
            BlockPos home = this.at(0, 2, 0);
            this.companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            this.companion.setHomePos(home, helper.getLevel().dimension());
            this.companion.setMode(CompanionMode.HOME);
            this.companion.setJobEnabled(job, true);
            this.companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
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

        WorkSiteMarkerBlockEntity placeStorehouse(BlockPos pos, int width, int length, int height) {
            WorkSiteMarkerBlockEntity site = this.placeSite(pos, WorkJob.FARMING);
            site.setKind(WorkSiteKind.STOREHOUSE);
            site.setStorehouseWidth(width);
            site.setStorehouseLength(length);
            site.setStorehouseHeight(height);
            return site;
        }

        Container placeChest(BlockPos pos) {
            this.helper.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            return AssignedStorage.resolveContainerAt(this.helper.getLevel(), pos).orElseThrow();
        }

        Container chestAt(BlockPos pos) {
            return AssignedStorage.resolveContainerAt(this.helper.getLevel(), pos).orElseThrow();
        }

        void carry(Item item, int count) {
            AssignedStorage.insertIntoCargo(this.companion, new ItemStack(item, count));
        }

        int carried(Item item) {
            return AssignedStorage.cargoCounts(this.companion).getOrDefault(item, 0);
        }

        boolean hasDepositWork() {
            return CompanionBreakController.hasDepositWork(this.companion);
        }

        boolean runDepositTrip(ChestVisit visit, BlockPos fallback) {
            for (int tick = 1; tick <= TRIP_TICKS; tick++) {
                BlockPos stop = visit.currentTarget();
                BlockPos beside = stop != null ? stop : fallback;
                this.companion.setPos(beside.getX() + 1.5, beside.getY(), beside.getZ() + 0.5);
                if (CompanionBreakController.tickDepositTrip(this.companion, tick, visit)) {
                    return true;
                }
            }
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

    private static void expect(GameTestHelper helper, WorkSiteMarkerBlockEntity site, String label, List<Item> accepted, List<Item> refused) {
        for (Item item : accepted) {
            helper.assertTrue(SiteAcceptance.accepts(site, new ItemStack(item)), label + " should accept " + BuiltInRegistries.ITEM.getKey(item));
        }
        for (Item item : refused) {
            helper.assertFalse(SiteAcceptance.accepts(site, new ItemStack(item)), label + " should refuse " + BuiltInRegistries.ITEM.getKey(item));
        }
    }

    private static final List<Item> LOOT = List.of(
            Items.ROTTEN_FLESH, Items.BONE, Items.SPIDER_EYE, Items.STRING, Items.GUNPOWDER, Items.ARROW, Items.LILY_PAD, Items.POISONOUS_POTATO
    );

    private static List<Item> loot(Item... extra) {
        List<Item> all = new ArrayList<>(LOOT);
        all.addAll(List.of(extra));
        return all;
    }

    @GameTest(template = "empty")
    public static void aFarmChestAcceptsCropsSeedsAndHoesButNotLoot(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity farm = rig.placeSite(rig.at(3, 2, 3), WorkJob.FARMING);
            expect(helper, farm, "a farm chest", List.of(
                    Items.WHEAT, Items.WHEAT_SEEDS, Items.CARROT, Items.POTATO, Items.BEETROOT, Items.BEETROOT_SEEDS, Items.MELON_SLICE, Items.MELON_SEEDS,
                    Items.PUMPKIN, Items.PUMPKIN_SEEDS, Items.TORCHFLOWER_SEEDS, Items.SWEET_BERRIES, Items.NETHER_WART, Items.BONE_MEAL,
                    Items.WOODEN_HOE, Items.IRON_HOE, Items.DIAMOND_HOE
            ), loot(Items.COBBLESTONE, Items.DIRT, Items.DIAMOND, Items.IRON_PICKAXE, Items.OAK_LOG, Items.COD, Items.LEATHER));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aGroveChestAcceptsLogsSaplingsAndAxesButNotLoot(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.WOOD_CUTTING);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity grove = rig.placeSite(rig.at(3, 2, 3), WorkJob.WOOD_CUTTING);
            expect(helper, grove, "a grove chest", List.of(
                    Items.OAK_LOG, Items.SPRUCE_LOG, Items.CHERRY_LOG, Items.MANGROVE_LOG, Items.OAK_SAPLING, Items.BIRCH_SAPLING, Items.STICK, Items.APPLE,
                    Items.IRON_AXE, Items.DIAMOND_AXE
            ), loot(Items.COBBLESTONE, Items.OAK_PLANKS, Items.WHEAT, Items.OAK_LEAVES, Items.IRON_PICKAXE));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aMineChestAcceptsOresAndPicksAndOnlyAQuarryAcceptsStone(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.MINING);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity mine = rig.placeSite(rig.at(3, 2, 3), WorkJob.MINING);
            mine.setMiningTask(WorkSiteJobType.TUNNEL);
            List<Item> ores = List.of(
                    Items.RAW_IRON, Items.RAW_COPPER, Items.RAW_GOLD, Items.COAL, Items.DIAMOND, Items.EMERALD, Items.LAPIS_LAZULI, Items.REDSTONE,
                    Items.QUARTZ, Items.AMETHYST_SHARD, Items.ANCIENT_DEBRIS, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.IRON_SHOVEL
            );
            List<Item> stone = List.of(Items.COBBLESTONE, Items.DIRT, Items.GRAVEL, Items.SAND, Items.STONE, Items.DEEPSLATE, Items.FLINT);
            expect(helper, mine, "a tunnel chest", ores, loot(Items.WHEAT, Items.OAK_LOG, Items.COD));
            expect(helper, mine, "a tunnel chest", List.of(), stone);
            mine.setMiningTask(WorkSiteJobType.QUARRY);
            expect(helper, mine, "a quarry chest", ores, loot(Items.WHEAT, Items.OAK_LOG, Items.COD));
            expect(helper, mine, "a quarry chest", stone, List.of());
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aFishingChestAcceptsCatchesAndRodsButNotFishingJunk(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FISHING);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity hole = rig.placeSite(rig.at(3, 2, 3), WorkJob.FISHING);
            expect(helper, hole, "a fishing chest", List.of(
                    Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.PUFFERFISH, Items.FISHING_ROD, Items.NAME_TAG, Items.SADDLE, Items.NAUTILUS_SHELL,
                    Items.ENCHANTED_BOOK
            ), loot(Items.BOWL, Items.LEATHER_BOOTS, Items.INK_SAC, Items.TRIPWIRE_HOOK, Items.WATER_BUCKET, Items.COBBLESTONE));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aPenChestAcceptsAnimalProductsButNotLoot(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.HUSBANDRY);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity pen = rig.placeSite(rig.at(3, 2, 3), WorkJob.HUSBANDRY);
            expect(helper, pen, "a pen chest", List.of(
                    Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON, Items.RABBIT, Items.LEATHER, Items.FEATHER, Items.EGG, Items.WHITE_WOOL,
                    Items.BLACK_WOOL, Items.MILK_BUCKET, Items.BUCKET, Items.SHEARS, Items.WHEAT
            ), loot(Items.COBBLESTONE, Items.DIAMOND, Items.COD, Items.IRON_PICKAXE));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void stationChestsAcceptWhatTheyMakeAndWhatTheirBillsConsume(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.CRAFTING);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity workshop = rig.placeSite(rig.at(2, 2, 2), WorkJob.CRAFTING);
            expect(
                    helper, workshop, "a workshop chest with no bill", List.of(Items.IRON_AXE, Items.STICK, Items.TORCH, Items.CAKE, Items.BUCKET),
                    List.of(Items.COBBLESTONE, Items.DIRT, Items.ROTTEN_FLESH, Items.BONE, Items.SPIDER_EYE, Items.STRING, Items.GUNPOWDER, Items.LILY_PAD)
            );
            workshop.setCraftingBills(List.of(new CraftingBill(id(Items.FURNACE), CraftingBill.Mode.TIMES, 2)));
            expect(
                    helper, workshop, "a workshop chest with a furnace bill", List.of(Items.FURNACE, Items.COBBLESTONE), List.of(Items.DIRT, Items.ROTTEN_FLESH, Items.BONE)
            );
            workshop.setCraftingBills(List.of());
            workshop.setStockRules(List.of(new CraftingBill(id(Items.COBBLESTONE), CraftingBill.Mode.UNTIL_HAVE, 16)));
            expect(helper, workshop, "a workshop chest with a cobblestone stock rule", List.of(Items.COBBLESTONE), List.of(Items.DIRT, Items.ROTTEN_FLESH));

            WorkSiteMarkerBlockEntity smelter = rig.placeSite(rig.at(2, 2, 6), WorkJob.SMELTING);
            smelter.setCraftingBills(List.of(new CraftingBill(id(Items.IRON_INGOT), CraftingBill.Mode.TIMES, 8)));
            smelter.setStationFuel(Set.of(id(Items.COAL)));
            expect(
                    helper, smelter, "a smelter chest with an iron ingot bill",
                    List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.STONE, Items.GLASS, Items.COAL, Items.RAW_IRON, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE),
                    loot(Items.COBBLESTONE, Items.RAW_GOLD, Items.RAW_COPPER, Items.IRON_PICKAXE, Items.COOKED_BEEF, Items.BEEF)
            );
            smelter.setStationFuel(Set.of(id(Items.LAVA_BUCKET)));
            expect(helper, smelter, "a smelter chest fuelled by lava buckets", List.of(Items.LAVA_BUCKET, Items.BUCKET, Items.GLASS_BOTTLE), List.of(Items.COBBLESTONE, Items.ROTTEN_FLESH));

            WorkSiteMarkerBlockEntity kitchen = rig.placeSite(rig.at(6, 2, 2), WorkJob.COOKING);
            expect(
                    helper, kitchen, "a kitchen chest with no bill", List.of(Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.BREAD, Items.CAKE, Items.PUMPKIN_PIE),
                    List.of(Items.BEEF, Items.ROTTEN_FLESH, Items.COBBLESTONE, Items.IRON_PICKAXE, Items.BONE, Items.SPIDER_EYE)
            );
            kitchen.setCraftingBills(List.of(
                    new CraftingBill(id(Items.COOKED_BEEF), CraftingBill.Mode.TIMES, 4), new CraftingBill(id(Items.CAKE), CraftingBill.Mode.TIMES, 1)
            ));
            expect(
                    helper, kitchen, "a kitchen chest with a cooked beef and a cake bill",
                    List.of(Items.COOKED_BEEF, Items.CAKE, Items.BEEF, Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.WHEAT, Items.BUCKET),
                    List.of(Items.PORKCHOP, Items.CHICKEN, Items.ROTTEN_FLESH, Items.COBBLESTONE, Items.BONE)
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSmelterChestKeepsTheOreItsBillNeedsAndTheStorehouseGetsTheRest(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.SMELTING);
        BlockPos markerPos = rig.at(6, 2, 2);
        BlockPos chestPos = rig.at(7, 2, 2);
        BlockPos storeMarker = rig.at(2, 2, 7);
        BlockPos storeChestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            WorkSiteMarkerBlockEntity smelter = rig.placeSite(markerPos, WorkJob.SMELTING);
            smelter.setCraftingBills(List.of(new CraftingBill(id(Items.IRON_INGOT), CraftingBill.Mode.TIMES, 8)));
            rig.placeChest(chestPos);
            rig.placeStorehouse(storeMarker, 3, 3, 3);
            rig.placeChest(storeChestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            Container siteChest = rig.chestAt(chestPos);
            Container store = rig.chestAt(storeChestPos);
            rig.companion.rememberLastWorkSite(markerPos);
            rig.carry(Items.RAW_IRON, 6);
            rig.carry(Items.IRON_INGOT, 2);
            rig.carry(Items.RAW_GOLD, 4);
            rig.carry(Items.COBBLESTONE, 9);
            helper.assertValueEqual(
                    StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false), List.of(chestPos, storeChestPos), "the smelter chest first, then the storehouse"
            );
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), chestPos), "the two-stop trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.RAW_IRON), 6, "the bill's ore stays beside the smelter");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.IRON_INGOT), 2, "the product stays beside the smelter");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.RAW_GOLD) + AssignedStorage.countItem(siteChest, Items.COBBLESTONE), 0, "ore no bill uses stays out");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.RAW_GOLD), 4, "the other ore goes to the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.COBBLESTONE), 9, "cobblestone goes to the storehouse");
            helper.succeed();
        });
    }

    private static boolean runSupplyVisit(Rig rig, BlockPos chest) {
        ChestVisit visit = new ChestVisit();
        visit.beginRoute(List.of(chest));
        for (int tick = 1; tick <= TRIP_TICKS; tick++) {
            rig.companion.setPos(chest.getX() + 1.5, chest.getY(), chest.getZ() + 0.5);
            if (HusbandrySupplyController.tick(rig.companion, tick, visit)) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHusbandrySupplyVisitKeepsLootOutOfThePenChestButNotOutOfTheStorehouse(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.HUSBANDRY);
        BlockPos penMarker = rig.at(6, 2, 2);
        BlockPos penChest = rig.at(7, 2, 2);
        BlockPos storeMarker = rig.at(2, 2, 7);
        BlockPos storeChest = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(penMarker, WorkJob.HUSBANDRY);
            rig.placeChest(penChest).setItem(0, new ItemStack(Items.BUCKET));
            rig.placeStorehouse(storeMarker, 3, 3, 3);
            rig.placeChest(storeChest).setItem(0, new ItemStack(Items.BUCKET));
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            Container pen = rig.chestAt(penChest);
            Container store = rig.chestAt(storeChest);
            rig.companion.rememberLastWorkSite(penMarker);
            rig.carry(Items.ROTTEN_FLESH, 4);
            rig.carry(Items.BONE, 3);
            rig.carry(Items.EGG, 5);
            helper.assertTrue(runSupplyVisit(rig, penChest), "the visit to the pen chest should finish");
            helper.assertValueEqual(AssignedStorage.countItem(pen, Items.ROTTEN_FLESH), 0, "no rotten flesh may land in the pen chest on a supply visit");
            helper.assertValueEqual(AssignedStorage.countItem(pen, Items.BONE), 0, "no bone may land in the pen chest on a supply visit");
            helper.assertValueEqual(AssignedStorage.countItem(pen, Items.EGG), 5, "the pen's own produce still goes into the pen chest");
            helper.assertValueEqual(rig.carried(Items.ROTTEN_FLESH), 4, "the rotten flesh stays in the bag");
            helper.assertValueEqual(rig.carried(Items.BONE), 3, "the bone stays in the bag");
            helper.assertTrue(runSupplyVisit(rig, storeChest), "the visit to the storehouse chest should finish");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.ROTTEN_FLESH), 4, "a storehouse chest takes the loot");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.BONE), 3, "a storehouse chest takes the bone");
            helper.assertValueEqual(rig.carried(Items.ROTTEN_FLESH) + rig.carried(Items.BONE), 0, "the loot has left the bag");
            helper.succeed();
        });
    }

    private static int stacksOf(List<ItemStack> stacks) {
        return stacks.stream().mapToInt(ItemStack::getCount).sum();
    }

    private static int dirtIn(Container chest) {
        return AssignedStorage.countItem(chest, Items.DIRT);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDoubleChestAndABarrelAreCountedByTheirRealRoomAndPlanningChangesNothing(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos marker = rig.at(3, 2, 9);
        BlockPos doubleLeft = rig.at(1, 2, 7);
        BlockPos doubleRight = rig.at(2, 2, 7);
        BlockPos single = rig.at(5, 2, 7);
        BlockPos barrel = rig.at(1, 2, 11);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeStorehouse(marker, 5, 5, 3);
            BlockState base = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
            helper.getLevel().setBlockAndUpdate(doubleLeft, base.setValue(ChestBlock.TYPE, ChestType.LEFT));
            helper.getLevel().setBlockAndUpdate(doubleRight, base.setValue(ChestBlock.TYPE, ChestType.RIGHT));
            rig.placeChest(single);
            helper.getLevel().setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            Container doubleChest = rig.chestAt(doubleLeft);
            Container singleChest = rig.chestAt(single);
            Container barrelBox = rig.chestAt(barrel);
            helper.assertValueEqual(doubleChest.getContainerSize(), 54, "the double chest resolves as one 54 slot container");
            fillAllButSlots(doubleChest, 2);
            fillAllButSlots(barrelBox, 2);
            fillAllButSlots(singleChest, 1);
            for (Item item : FIVE_KINDS_OF_LOOT) {
                rig.carry(item, 3);
            }
            int dirtBefore = dirtIn(doubleChest) + dirtIn(singleChest) + dirtIn(barrelBox);
            int bagBefore = FIVE_KINDS_OF_LOOT.stream().mapToInt(rig::carried).sum();
            List<BlockPos> route = StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false);
            List<BlockPos> again = StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false);
            helper.assertValueEqual(route, again, "planning twice from the same state gives the same route");
            helper.assertValueEqual(dirtIn(doubleChest) + dirtIn(singleChest) + dirtIn(barrelBox), dirtBefore, "planning put nothing in a chest");
            helper.assertValueEqual(FIVE_KINDS_OF_LOOT.stream().mapToInt(rig::carried).sum(), bagBefore, "planning took nothing from the bag");
            helper.assertValueEqual(new HashSet<>(route), Set.of(doubleLeft, barrel, single), "the double chest (room only in its right half), the barrel and the single chest are all needed");
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), route.get(0)), "the trip should finish");
            int stored = 0;
            for (Item item : FIVE_KINDS_OF_LOOT) {
                helper.assertValueEqual(rig.carried(item), 0, id(item).getPath() + " left in the bag");
                stored += AssignedStorage.countItem(doubleChest, item) + AssignedStorage.countItem(singleChest, item) + AssignedStorage.countItem(barrelBox, item);
            }
            helper.assertValueEqual(stored, 15, "all fifteen items reached the three containers");
            helper.succeed();
        });
    }

    private static final List<Item> RANDOM_POOL = List.of(
            Items.DIRT, Items.COBBLESTONE, Items.BONE, Items.ROTTEN_FLESH, Items.WHEAT, Items.ENDER_PEARL, Items.EGG, Items.SNOWBALL, Items.IRON_PICKAXE,
            Items.MILK_BUCKET, Items.SHEARS, Items.FISHING_ROD
    );

    private static ItemStack randomStack(Random random) {
        Item item = RANDOM_POOL.get(random.nextInt(RANDOM_POOL.size()));
        int most = new ItemStack(item).getMaxStackSize();
        return new ItemStack(item, 1 + random.nextInt(most));
    }

    private static void emptyBag(Rig rig) {
        for (Map.Entry<Item, Integer> entry : Map.copyOf(AssignedStorage.cargoCounts(rig.companion)).entrySet()) {
            int left = entry.getValue();
            while (left > 0) {
                ItemStack taken = AssignedStorage.extractFromCargo(rig.companion, entry.getKey(), left);
                if (taken.isEmpty()) {
                    break;
                }
                left -= taken.getCount();
            }
        }
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theDryRunPredictsWhatARealDepositLeavesInTheBag(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos single = rig.at(3, 2, 3);
        BlockPos doubleLeft = rig.at(8, 2, 3);
        BlockPos doubleRight = rig.at(9, 2, 3);
        helper.runAfterDelay(1, () -> {
            helper.getLevel().setBlockAndUpdate(single, Blocks.CHEST.defaultBlockState());
            BlockState base = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
            helper.getLevel().setBlockAndUpdate(doubleLeft, base.setValue(ChestBlock.TYPE, ChestType.LEFT));
            helper.getLevel().setBlockAndUpdate(doubleRight, base.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        });
        helper.runAfterDelay(2, () -> {
            Random random = new Random(20261220L);
            int trialsThatKeptSomething = 0;
            for (int trial = 0; trial < 400; trial++) {
                Container target = rig.chestAt(trial % 2 == 0 ? single : doubleLeft);
                target.clearContent();
                for (int slot = 0; slot < target.getContainerSize(); slot++) {
                    if (random.nextInt(10) < 7) {
                        target.setItem(slot, randomStack(random));
                    }
                }
                emptyBag(rig);
                int stacks = 1 + random.nextInt(30);
                for (int index = 0; index < stacks; index++) {
                    AssignedStorage.insertIntoCargo(rig.companion, randomStack(random));
                }
                List<ItemStack> outgoing = AssignedStorage.depositableCargo(rig.companion, stack -> false);
                int predicted = stacksOf(AssignedStorage.leftoverAfterInserting(target, outgoing));
                AssignedStorage.depositCargo(rig.companion, target, stack -> false);
                int actual = AssignedStorage.cargoCounts(rig.companion).values().stream().mapToInt(Integer::intValue).sum();
                helper.assertValueEqual(actual, predicted, "trial " + trial + " into a " + target.getContainerSize() + " slot container: the dry run and the real deposit must leave the same count in the bag");
                if (actual > 0) {
                    trialsThatKeptSomething++;
                }
            }
            helper.assertTrue(trialsThatKeptSomething > 40, "the trials should include many full containers (" + trialsThatKeptSomething + " did)");
            helper.assertTrue(trialsThatKeptSomething < 360, "the trials should include many that fit completely (" + trialsThatKeptSomething + " did not fit)");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFullStorehouseLeavesTheBagAloneAndTheBreakVisitDoesNotRepeat(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos marker = rig.at(3, 2, 9);
        List<BlockPos> chests = sixStorehouseChests(rig);
        helper.runAfterDelay(PLACEMENT_TICK, () -> placeStorehouseWithSixChests(rig, marker, chests));
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            for (BlockPos pos : chests) {
                fillAllButSlots(rig.chestAt(pos), 0);
            }
            for (Item item : FIVE_KINDS_OF_LOOT) {
                rig.carry(item, 3);
            }
            helper.assertTrue(StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false).isEmpty(), "no chest has room, so there is no route");
            CompanionBreakController.startBreak(rig.companion);
            CompanionJobGoal goal = new CompanionJobGoal(rig.companion, job -> null);
            helper.assertTrue(goal.canUse(), "the break starts one deposit attempt");
            goal.start();
            int ticks = 0;
            while (goal.canContinueToUse() && ticks < 100) {
                goal.tick();
                ticks++;
            }
            helper.assertTrue(ticks < 100, "the attempt ends by itself");
            goal.stop();
            helper.assertFalse(goal.canUse(), "a failed attempt is not repeated on the same break");
            for (Item item : FIVE_KINDS_OF_LOOT) {
                helper.assertValueEqual(rig.carried(item), 3, id(item).getPath() + " stays in the bag when there is nowhere to put it");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theDepositCheckStaysCheapForAFullBagAtABusySmelter(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.SMELTING);
        BlockPos smelterMarker = rig.at(6, 2, 2);
        BlockPos smelterChest = rig.at(7, 2, 2);
        BlockPos storeMarker = rig.at(2, 2, 7);
        BlockPos storeChest = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            WorkSiteMarkerBlockEntity smelter = rig.placeSite(smelterMarker, WorkJob.SMELTING);
            smelter.setCraftingBills(List.of(
                    new CraftingBill(id(Items.IRON_INGOT), CraftingBill.Mode.TIMES, 8), new CraftingBill(id(Items.STONE), CraftingBill.Mode.TIMES, 8),
                    new CraftingBill(id(Items.GLASS), CraftingBill.Mode.TIMES, 8), new CraftingBill(id(Items.CHARCOAL), CraftingBill.Mode.TIMES, 8)
            ));
            rig.placeChest(smelterChest);
            rig.placeStorehouse(storeMarker, 3, 3, 3);
            rig.placeChest(storeChest);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.companion.rememberLastWorkSite(smelterMarker);
            List<Item> junk = List.of(
                    Items.ROTTEN_FLESH, Items.BONE, Items.STRING, Items.SPIDER_EYE, Items.GUNPOWDER, Items.ARROW, Items.LILY_PAD, Items.POISONOUS_POTATO, Items.COBBLESTONE,
                    Items.DIRT, Items.GRAVEL, Items.SAND, Items.FLINT, Items.FEATHER, Items.LEATHER, Items.INK_SAC, Items.SLIME_BALL, Items.ENDER_PEARL, Items.BLAZE_ROD,
                    Items.NETHERRACK, Items.ANDESITE, Items.DIORITE, Items.GRANITE, Items.TUFF, Items.CLAY_BALL, Items.PAPER, Items.SUGAR_CANE, Items.KELP
            );
            for (Item item : junk) {
                rig.carry(item, 5);
            }
            int calls = 4000;
            boolean any = false;
            for (int warmup = 0; warmup < 200; warmup++) {
                any |= rig.hasDepositWork();
            }
            long started = System.nanoTime();
            for (int call = 0; call < calls; call++) {
                any |= rig.hasDepositWork();
            }
            double microsecondsPerCall = (System.nanoTime() - started) / 1000.0 / calls;
            Dropzone.LOGGER.info("[site-chest cost] hasDepositWork over a {} stack bag at a four bill smelter: {} microseconds per call", junk.size(), String.format("%.1f", microsecondsPerCall));
            helper.assertTrue(any, "the bag has deposit work");
            helper.assertTrue(microsecondsPerCall < 1000.0, "the deposit check should cost well under a millisecond per call, took " + microsecondsPerCall + " microseconds");
            helper.succeed();
        });
    }

    private static final List<Item> FIVE_KINDS_OF_LOOT = List.of(Items.ROTTEN_FLESH, Items.BONE, Items.STRING, Items.SPIDER_EYE, Items.GUNPOWDER);

    private static void fillAllButSlots(Container chest, int freeSlots) {
        for (int slot = 0; slot < chest.getContainerSize() - freeSlots; slot++) {
            chest.setItem(slot, new ItemStack(Items.DIRT, 64));
        }
    }

    private static void placeStorehouseWithSixChests(Rig rig, BlockPos marker, List<BlockPos> chests) {
        rig.placeStorehouse(marker, 5, 5, 3);
        for (BlockPos chest : chests) {
            rig.placeChest(chest);
        }
    }

    private static List<BlockPos> sixStorehouseChests(Rig rig) {
        return List.of(
                rig.at(1, 2, 7), rig.at(3, 2, 7), rig.at(5, 2, 7), rig.at(1, 2, 11), rig.at(3, 2, 11), rig.at(5, 2, 11)
        );
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBagTooBigForOneStorehouseChestVisitsTheNext(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos marker = rig.at(3, 2, 9);
        List<BlockPos> chests = sixStorehouseChests(rig);
        helper.runAfterDelay(PLACEMENT_TICK, () -> placeStorehouseWithSixChests(rig, marker, chests));
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            for (BlockPos pos : chests) {
                fillAllButSlots(rig.chestAt(pos), 2);
            }
            for (Item item : FIVE_KINDS_OF_LOOT) {
                rig.carry(item, 3);
            }
            List<BlockPos> route = StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false);
            helper.assertValueEqual(route.size(), 3, "two free slots a chest and five stacks need three chests");
            helper.assertValueEqual(new HashSet<>(route).size(), 3, "the three stops are three different chests");
            helper.assertTrue(chests.containsAll(route), "every stop is a storehouse chest");
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), route.get(0)), "the three-stop trip should finish");
            int stored = 0;
            for (Item item : FIVE_KINDS_OF_LOOT) {
                helper.assertValueEqual(rig.carried(item), 0, id(item).getPath() + " left in the bag");
                for (BlockPos pos : chests) {
                    stored += AssignedStorage.countItem(rig.chestAt(pos), item);
                }
            }
            helper.assertValueEqual(stored, 15, "all fifteen items are in the storehouse");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDepositTripNeverVisitsMoreThanFourChests(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos marker = rig.at(3, 2, 9);
        List<BlockPos> chests = sixStorehouseChests(rig);
        helper.runAfterDelay(PLACEMENT_TICK, () -> placeStorehouseWithSixChests(rig, marker, chests));
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            for (BlockPos pos : chests) {
                fillAllButSlots(rig.chestAt(pos), 1);
            }
            for (Item item : FIVE_KINDS_OF_LOOT) {
                rig.carry(item, 3);
            }
            rig.carry(Items.ENDER_PEARL, 3);
            List<BlockPos> route = StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false);
            helper.assertValueEqual(route.size(), 4, "one free slot a chest and six stacks would need six chests, but a trip stops at four");
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), route.get(0)), "the four-stop trip should finish");
            int inBag = 0;
            for (Item item : FIVE_KINDS_OF_LOOT) {
                inBag += rig.carried(item);
            }
            inBag += rig.carried(Items.ENDER_PEARL);
            helper.assertValueEqual(inBag, 6, "two of the six stacks wait in the bag for the next break");
            helper.assertTrue(rig.hasDepositWork(), "what is left is still deposit work");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSiteChestWithOneFreeSlotTakesOneStackAndTheStorehouseTakesTheRest(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos markerPos = rig.at(6, 2, 2);
        BlockPos chestPos = rig.at(7, 2, 2);
        BlockPos storeMarker = rig.at(2, 2, 7);
        BlockPos storeChestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(markerPos, WorkJob.FARMING);
            rig.placeChest(chestPos);
            rig.placeStorehouse(storeMarker, 3, 3, 3);
            rig.placeChest(storeChestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            Container siteChest = rig.chestAt(chestPos);
            Container store = rig.chestAt(storeChestPos);
            fillAllButSlots(siteChest, 1);
            rig.companion.rememberLastWorkSite(markerPos);
            rig.carry(Items.WHEAT, 10);
            rig.carry(Items.MELON_SLICE, 10);
            rig.carry(Items.ROTTEN_FLESH, 4);
            helper.assertValueEqual(
                    StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false), List.of(chestPos, storeChestPos), "the site chest first, then the storehouse for the rest"
            );
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), chestPos), "the trip should finish");
            int cropsAtSite = AssignedStorage.countItem(siteChest, Items.WHEAT) + AssignedStorage.countItem(siteChest, Items.MELON_SLICE);
            int cropsAtStore = AssignedStorage.countItem(store, Items.WHEAT) + AssignedStorage.countItem(store, Items.MELON_SLICE);
            helper.assertValueEqual(cropsAtSite, 10, "the one free slot took one crop stack");
            helper.assertValueEqual(cropsAtStore, 10, "the other crop stack that did not fit went to the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.ROTTEN_FLESH), 4, "the loot went to the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.ROTTEN_FLESH), 0, "no loot at the site");
            helper.assertValueEqual(rig.carried(Items.WHEAT) + rig.carried(Items.MELON_SLICE) + rig.carried(Items.ROTTEN_FLESH), 0, "the bag is empty");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aStockRuleItemIsAlwaysAcceptedAtItsOwnSite(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity farm = rig.placeSite(rig.at(3, 2, 3), WorkJob.FARMING);
            expect(helper, farm, "a farm chest", List.of(), List.of(Items.DIAMOND_PICKAXE, Items.BREAD));
            farm.setStockRules(List.of(
                    new CraftingBill(id(Items.DIAMOND_PICKAXE), CraftingBill.Mode.UNTIL_HAVE, 1), new CraftingBill(id(Items.BREAD), CraftingBill.Mode.UNTIL_HAVE, 4)
            ));
            expect(helper, farm, "a farm chest with stock rules", List.of(Items.DIAMOND_PICKAXE, Items.BREAD), List.of(Items.COBBLESTONE));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBreakDepositTakesEverythingToTheSiteChestWhenNoStorehouseExists(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos markerPos = rig.at(6, 2, 2);
        BlockPos chestPos = rig.at(7, 2, 2);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity field = rig.placeSite(markerPos, WorkJob.FARMING);
            Container siteChest = rig.placeChest(chestPos);
            rig.companion.rememberLastWorkSite(field.getBlockPos());
            rig.carry(Items.WHEAT, 10);
            rig.carry(Items.ROTTEN_FLESH, 5);
            rig.carry(Items.COBBLESTONE, 7);

            helper.assertValueEqual(StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false), List.of(chestPos), "the site chest is the only stop");
            helper.assertTrue(rig.hasDepositWork(), "with no storehouse anywhere the site chest takes the whole bag");
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), chestPos), "the deposit trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.WHEAT), 10, "wheat in the field chest");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.ROTTEN_FLESH), 5, "rotten flesh in the field chest");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.COBBLESTONE), 7, "cobblestone in the field chest");
            helper.assertValueEqual(rig.carried(Items.WHEAT) + rig.carried(Items.ROTTEN_FLESH) + rig.carried(Items.COBBLESTONE), 0, "the bag is empty");
            helper.assertFalse(rig.hasDepositWork(), "an empty bag is no deposit work");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void lootGoesToAReceivingStorehouseInTheSameTripAsTheProduce(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos markerPos = rig.at(6, 2, 2);
        BlockPos chestPos = rig.at(7, 2, 2);
        BlockPos storeMarker = rig.at(2, 2, 7);
        BlockPos storeChestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(markerPos, WorkJob.FARMING);
            rig.placeChest(chestPos);
            rig.placeStorehouse(storeMarker, 3, 3, 3);
            rig.placeChest(storeChestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            Container siteChest = rig.chestAt(chestPos);
            Container store = rig.chestAt(storeChestPos);
            rig.companion.rememberLastWorkSite(markerPos);
            rig.carry(Items.WHEAT, 10);
            rig.carry(Items.ROTTEN_FLESH, 5);
            rig.carry(Items.COBBLESTONE, 7);

            helper.assertValueEqual(
                    StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false), List.of(chestPos, storeChestPos), "produce stop first, then the storehouse for the loot"
            );
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), chestPos), "the two-stop trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.WHEAT), 10, "wheat in the field chest");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.ROTTEN_FLESH) + AssignedStorage.countItem(siteChest, Items.COBBLESTONE), 0, "no loot in the field chest");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.ROTTEN_FLESH), 5, "rotten flesh in the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.COBBLESTONE), 7, "cobblestone in the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.WHEAT), 0, "the produce already went to the field chest");
            helper.assertValueEqual(rig.carried(Items.WHEAT) + rig.carried(Items.ROTTEN_FLESH) + rig.carried(Items.COBBLESTONE), 0, "the bag is empty afterwards");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBagOfOnlyProduceNeedsNoStorehouseStop(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos markerPos = rig.at(6, 2, 2);
        BlockPos chestPos = rig.at(7, 2, 2);
        BlockPos storeMarker = rig.at(2, 2, 7);
        BlockPos storeChestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(markerPos, WorkJob.FARMING);
            rig.placeChest(chestPos);
            rig.placeStorehouse(storeMarker, 3, 3, 3);
            rig.placeChest(storeChestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.companion.rememberLastWorkSite(markerPos);
            rig.carry(Items.WHEAT, 10);
            helper.assertValueEqual(StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false), List.of(chestPos), "only the field chest");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aChestInsideAReceivingStorehouseTakesEverythingEvenBesideAMarker(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos markerPos = rig.at(6, 2, 2);
        BlockPos storeMarker = rig.at(8, 2, 5);
        BlockPos sharedChest = rig.at(8, 2, 4);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(markerPos, WorkJob.FARMING);
            rig.placeStorehouse(storeMarker, 3, 3, 3);
            rig.placeChest(sharedChest);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity field = markerAt(helper, markerPos);
            Container chest = rig.chestAt(sharedChest);
            helper.assertTrue(
                    field.siteContainerPositions(helper.getLevel(), helper.getLevel().getGameTime()).contains(sharedChest), "test setup: the chest is also in the field's reach"
            );
            rig.companion.rememberLastWorkSite(markerPos);
            rig.carry(Items.WHEAT, 4);
            rig.carry(Items.ROTTEN_FLESH, 3);

            helper.assertValueEqual(StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false), List.of(sharedChest), "one stop at the shared chest");
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), sharedChest), "the deposit trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.WHEAT), 4, "wheat in the shared chest");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.ROTTEN_FLESH), 3, "a storehouse chest takes loot even when a field reaches it");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStorehouseWithNoChestDoesNotCountAsADestination(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos markerPos = rig.at(6, 2, 2);
        BlockPos chestPos = rig.at(7, 2, 2);
        BlockPos storeMarker = rig.at(2, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(markerPos, WorkJob.FARMING);
            rig.placeChest(chestPos);
            rig.placeStorehouse(storeMarker, 3, 3, 3);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.companion.rememberLastWorkSite(markerPos);
            rig.carry(Items.ROTTEN_FLESH, 2);
            rig.carry(Items.COBBLESTONE, 3);
            helper.assertValueEqual(
                    StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false), List.of(chestPos), "a storehouse with no chest is no destination, so the site chest takes the whole bag"
            );
            helper.assertTrue(rig.hasDepositWork(), "the site chest makes it deposit work");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStorehouseThatDoesNotReceiveDepositsDoesNotCountAsADestination(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos markerPos = rig.at(6, 2, 2);
        BlockPos chestPos = rig.at(7, 2, 2);
        BlockPos storeMarker = rig.at(2, 2, 7);
        BlockPos storeChestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(markerPos, WorkJob.FARMING);
            rig.placeChest(chestPos);
            WorkSiteMarkerBlockEntity store = rig.placeStorehouse(storeMarker, 3, 3, 3);
            store.setReceivesDeposits(false);
            rig.placeChest(storeChestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            rig.companion.rememberLastWorkSite(markerPos);
            rig.carry(Items.ROTTEN_FLESH, 2);
            rig.carry(Items.COBBLESTONE, 3);
            helper.assertValueEqual(
                    StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false), List.of(chestPos), "a storehouse that does not receive deposits is no destination, so the site chest takes the whole bag"
            );
            markerAt(helper, storeMarker).setReceivesDeposits(true);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 2, () -> {
            helper.assertValueEqual(
                    StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false), List.of(storeChestPos), "once it receives deposits the loot goes there and the site chest is picky again"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFullSiteChestWithNoStorehouseKeepsTheLootInTheBag(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos markerPos = rig.at(6, 2, 2);
        BlockPos chestPos = rig.at(7, 2, 2);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(markerPos, WorkJob.FARMING);
            rig.placeChest(chestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            fillAllButSlots(rig.chestAt(chestPos), 1);
            rig.companion.rememberLastWorkSite(markerPos);
            rig.carry(Items.ROTTEN_FLESH, 3);
            rig.carry(Items.COBBLESTONE, 3);
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), chestPos), "the trip should finish");
            helper.assertValueEqual(
                    AssignedStorage.countItem(rig.chestAt(chestPos), Items.ROTTEN_FLESH) + AssignedStorage.countItem(rig.chestAt(chestPos), Items.COBBLESTONE), 3,
                    "one free slot takes one stack and nothing is deleted"
            );
            helper.assertValueEqual(rig.carried(Items.ROTTEN_FLESH) + rig.carried(Items.COBBLESTONE), 3, "the other stack stays in the bag");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStorehouseAppearingMakesTheSiteChestPickyAgain(GameTestHelper helper) {
        Rig rig = new Rig(helper, WorkJob.FARMING);
        BlockPos markerPos = rig.at(6, 2, 2);
        BlockPos chestPos = rig.at(7, 2, 2);
        BlockPos storeMarker = rig.at(2, 2, 7);
        BlockPos storeChestPos = rig.at(3, 2, 7);
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            rig.placeSite(markerPos, WorkJob.FARMING);
            rig.placeChest(chestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> {
            Container siteChest = rig.chestAt(chestPos);
            rig.companion.rememberLastWorkSite(markerPos);
            rig.carry(Items.ROTTEN_FLESH, 3);
            helper.assertTrue(rig.hasDepositWork(), "with no storehouse the loot is deposit work for the site chest");
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), chestPos), "the deposit trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.ROTTEN_FLESH), 3, "the loot goes into the site chest");
            helper.assertValueEqual(rig.carried(Items.ROTTEN_FLESH), 0, "the bag is clear");
            rig.placeStorehouse(storeMarker, 3, 3, 3);
            rig.placeChest(storeChestPos);
        });
        helper.runAfterDelay(PLACEMENT_TICK + 2, () -> {
            Container siteChest = rig.chestAt(chestPos);
            Container store = rig.chestAt(storeChestPos);
            rig.carry(Items.ROTTEN_FLESH, 2);
            rig.carry(Items.WHEAT, 4);
            helper.assertValueEqual(
                    StorageNetwork.depositRoute(rig.companion, helper.getLevel(), stack -> false), List.of(chestPos, storeChestPos), "the wheat to the site chest, the loot on to the storehouse"
            );
            helper.assertTrue(rig.runDepositTrip(new ChestVisit(), chestPos), "the deposit trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.ROTTEN_FLESH), 2, "the new loot reaches the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.ROTTEN_FLESH), 3, "the site chest keeps only the loot from before the storehouse existed");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.WHEAT), 4, "the wheat goes to the site chest");
            helper.succeed();
        });
    }

    private static ResourceLocation id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }
}
