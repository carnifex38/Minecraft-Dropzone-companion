package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.worksite.CraftingBill;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.WorkSiteKind;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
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
public final class SiteChestScenarioGameTests {
    private SiteChestScenarioGameTests() {}

    private static final int PLACEMENT_TICK = 2;
    private static final int TRIP_TICKS = 600;
    private static final int MAX_BREAKS = 3;
    private static final int CELL = 10;
    private static final int COMPANIONS = 3;
    private static final int SITES = 5;
    private static final int MIN_KINDS_PER_BAG = 5;
    private static final int MAX_KINDS_PER_BAG = 8;
    private static final int FREE_SLOTS_PER_STOREHOUSE_CHEST = 14;
    private static final int SLOT_BUDGET_FOR_ALL_BAGS = 2 * FREE_SLOTS_PER_STOREHOUSE_CHEST - 2;
    private static final int MAX_COUNT_PER_KIND = 16;
    private static final double NO_SITE_CHANCE = 1.0 / 6.0;

    private static final List<Item> FARM = List.of(
            Items.WHEAT, Items.WHEAT_SEEDS, Items.CARROT, Items.POTATO, Items.BEETROOT, Items.MELON_SLICE, Items.PUMPKIN, Items.BONE_MEAL
    );
    private static final List<Item> WOOD = List.of(Items.OAK_LOG, Items.SPRUCE_LOG, Items.OAK_SAPLING, Items.APPLE);
    private static final List<Item> MINE = List.of(Items.RAW_IRON, Items.COAL, Items.DIAMOND, Items.REDSTONE, Items.LAPIS_LAZULI, Items.IRON_PICKAXE);
    private static final List<Item> QUARRY = List.of(Items.COBBLESTONE, Items.DIRT, Items.GRAVEL);
    private static final List<Item> FISH = List.of(Items.COD, Items.SALMON, Items.FISHING_ROD, Items.NAME_TAG);
    private static final List<Item> PEN = List.of(Items.BEEF, Items.LEATHER, Items.EGG, Items.FEATHER, Items.WHITE_WOOL, Items.MILK_BUCKET, Items.SHEARS);
    private static final List<Item> PEN_BREEDING_FEED = List.of(Items.WHEAT, Items.WHEAT_SEEDS, Items.CARROT);
    private static final List<Item> LOOT = List.of(
            Items.ROTTEN_FLESH, Items.BONE, Items.SPIDER_EYE, Items.STRING, Items.GUNPOWDER, Items.LILY_PAD, Items.POISONOUS_POTATO, Items.ENDER_PEARL
    );
    private static final List<Item> POOL = pool();

    private static final List<WorkJob> SITE_JOBS = List.of(
            WorkJob.FARMING, WorkJob.WOOD_CUTTING, WorkJob.MINING, WorkJob.FISHING, WorkJob.HUSBANDRY, WorkJob.CRAFTING, WorkJob.SMELTING, WorkJob.COOKING
    );

    private record BillSpec(Item product, List<Item> ingredients) {}

    private static final List<BillSpec> WORKSHOP_BILLS = List.of(
            new BillSpec(Items.TORCH, List.of(Items.COAL)), new BillSpec(Items.FURNACE, List.of(Items.COBBLESTONE)),
            new BillSpec(Items.BREAD, List.of(Items.WHEAT)), new BillSpec(Items.CAKE, List.of(Items.MILK_BUCKET, Items.EGG, Items.WHEAT))
    );
    private static final List<BillSpec> SMELTER_BILLS = List.of(
            new BillSpec(Items.IRON_INGOT, List.of(Items.RAW_IRON)), new BillSpec(Items.STONE, List.of(Items.COBBLESTONE)),
            new BillSpec(Items.CHARCOAL, List.of(Items.OAK_LOG, Items.SPRUCE_LOG))
    );
    private static final List<BillSpec> KITCHEN_BILLS = List.of(
            new BillSpec(Items.COOKED_BEEF, List.of(Items.BEEF)), new BillSpec(Items.BAKED_POTATO, List.of(Items.POTATO)),
            new BillSpec(Items.BREAD, List.of(Items.WHEAT)), new BillSpec(Items.CAKE, List.of(Items.MILK_BUCKET, Items.EGG, Items.WHEAT))
    );

    private static List<Item> pool() {
        List<Item> all = new ArrayList<>();
        for (List<Item> group : List.of(FARM, WOOD, MINE, QUARRY, FISH, PEN, LOOT)) {
            for (Item item : group) {
                if (!all.contains(item)) {
                    all.add(item);
                }
            }
        }
        return List.copyOf(all);
    }

    private static boolean isStation(WorkJob job) {
        return job == WorkJob.CRAFTING || job == WorkJob.SMELTING || job == WorkJob.COOKING;
    }

    private static final class Site {
        final WorkJob job;
        final WorkSiteJobType task;
        final List<BillSpec> bills;
        final BlockPos marker;
        final BlockPos chest;

        Site(WorkJob job, WorkSiteJobType task, List<BillSpec> bills, BlockPos marker, BlockPos chest) {
            this.job = job;
            this.task = task;
            this.bills = bills;
            this.marker = marker;
            this.chest = chest;
        }

        boolean mustTake(Item item) {
            return switch (this.job) {
                case FARMING -> FARM.contains(item);
                case WOOD_CUTTING -> WOOD.contains(item);
                case MINING -> MINE.contains(item) || (this.task == WorkSiteJobType.QUARRY && QUARRY.contains(item));
                case FISHING -> FISH.contains(item);
                case HUSBANDRY -> PEN.contains(item) || PEN_BREEDING_FEED.contains(item);
                default -> this.bills.stream().anyMatch(bill -> bill.product() == item || bill.ingredients().contains(item));
            };
        }

        boolean mustRefuse(Item item) {
            if (LOOT.contains(item)) {
                return true;
            }
            return !isStation(this.job) && POOL.contains(item) && !this.mustTake(item);
        }

        String describe() {
            String detail = this.job == WorkJob.MINING ? " " + this.task : isStation(this.job) ? " bills " + this.bills.stream().map(bill -> name(bill.product())).toList() : "";
            return this.job + detail + " at " + this.marker.toShortString();
        }
    }

    private static final class Traveller {
        final CompanionEntity companion;
        final Site lastSite;
        ChestVisit visit = new ChestVisit();
        final Map<Item, Integer> bagBefore = new LinkedHashMap<>();
        final Map<Item, Integer> notReservedBefore = new HashMap<>();
        boolean finished;

        Traveller(CompanionEntity companion, Site lastSite) {
            this.companion = companion;
            this.lastSite = lastSite;
        }

        boolean mustRefuse(Item item) {
            return this.lastSite == null || this.lastSite.mustRefuse(item);
        }

        boolean mustTake(Item item) {
            return this.lastSite != null && this.lastSite.mustTake(item);
        }
    }

    private static String name(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    private static int count(Container container, Item item) {
        return AssignedStorage.countItem(container, item);
    }

    private static Map<Item, Integer> contents(Container container) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty()) {
                counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    private static void assertScenario(GameTestHelper helper, long seed, boolean condition, String message) {
        if (!condition) {
            throw new GameTestAssertException("[site-scenario seed " + seed + "] " + message);
        }
    }

    private static void runScenario(GameTestHelper helper, long seed) {
        Random random = new Random(seed);
        UUID owner = UUID.randomUUID();
        BlockPos home = helper.absolutePos(new BlockPos(CELL, 2, CELL));
        BlockPos storehouseMarker = helper.absolutePos(new BlockPos(CELL, 2, CELL));
        List<BlockPos> storehouseChests = List.of(
                helper.absolutePos(new BlockPos(CELL - 1, 2, CELL - 1)), helper.absolutePos(new BlockPos(CELL + 1, 2, CELL + 1))
        );

        List<int[]> cells = new ArrayList<>();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                if (x != 1 || z != 1) {
                    cells.add(new int[] {x, z});
                }
            }
        }
        Collections.shuffle(cells, random);

        List<Site> sites = new ArrayList<>();
        int rotation = random.nextInt(SITE_JOBS.size());
        for (int index = 0; index < SITES; index++) {
            WorkJob job = SITE_JOBS.get((rotation + index * 3) % SITE_JOBS.size());
            WorkSiteJobType task = job == WorkJob.MINING ? WorkSiteJobType.values()[random.nextInt(WorkSiteJobType.values().length)] : null;
            List<BillSpec> bills = billsFor(job, random);
            BlockPos marker = helper.absolutePos(new BlockPos(cells.get(index)[0] * CELL, 2, cells.get(index)[1] * CELL));
            sites.add(new Site(job, task, bills, marker, marker.offset(2, 0, 0)));
        }

        List<CompanionEntity> companions = new ArrayList<>();
        for (int index = 0; index < COMPANIONS; index++) {
            CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
            helper.assertTrue(companion != null, "companion entity creation failed");
            companion.setUUID(UUID.randomUUID());
            companion.setOwnerUUID(owner);
            companion.setPos(home.getX() + 0.5 + index, home.getY(), home.getZ() + 0.5);
            companion.setHomePos(home, helper.getLevel().dimension());
            companion.setMode(CompanionMode.HOME);
            companion.setWorkRadius(64);
            companions.add(companion);
        }

        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            placeStorehouse(helper, owner, storehouseMarker, storehouseChests);
            for (Site site : sites) {
                placeSite(helper, owner, site);
            }
        });
        helper.runAfterDelay(PLACEMENT_TICK + 1, () -> returnHome(helper, seed, random, sites, companions, storehouseChests));
    }

    private static List<BillSpec> billsFor(WorkJob job, Random random) {
        List<BillSpec> bank = switch (job) {
            case CRAFTING -> WORKSHOP_BILLS;
            case SMELTING -> SMELTER_BILLS;
            case COOKING -> KITCHEN_BILLS;
            default -> List.of();
        };
        if (bank.isEmpty()) {
            return List.of();
        }
        List<BillSpec> shuffled = new ArrayList<>(bank);
        Collections.shuffle(shuffled, random);
        return List.copyOf(shuffled.subList(0, 1 + random.nextInt(2)));
    }

    private static void placeStorehouse(GameTestHelper helper, UUID owner, BlockPos marker, List<BlockPos> chests) {
        helper.getLevel().setBlockAndUpdate(
                marker, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
        );
        WorkSiteMarkerBlockEntity storehouse = markerAt(helper, marker);
        storehouse.setPlacedBy(owner);
        storehouse.setKind(WorkSiteKind.STOREHOUSE);
        storehouse.setStorehouseWidth(3);
        storehouse.setStorehouseLength(3);
        storehouse.setStorehouseHeight(3);
        for (BlockPos chest : chests) {
            helper.getLevel().setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        }
    }

    private static void placeSite(GameTestHelper helper, UUID owner, Site site) {
        helper.getLevel().setBlockAndUpdate(
                site.marker, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
        );
        WorkSiteMarkerBlockEntity marker = markerAt(helper, site.marker);
        marker.setCategory(site.job);
        marker.setPlacedBy(owner);
        if (site.task != null) {
            marker.setMiningTask(site.task);
        }
        if (!site.bills.isEmpty()) {
            marker.setCraftingBills(
                    site.bills.stream().map(bill -> new CraftingBill(BuiltInRegistries.ITEM.getKey(bill.product()), CraftingBill.Mode.TIMES, 4)).toList()
            );
        }
        helper.getLevel().setBlockAndUpdate(site.chest, Blocks.CHEST.defaultBlockState());
    }

    private static WorkSiteMarkerBlockEntity markerAt(GameTestHelper helper, BlockPos pos) {
        if (helper.getLevel().getBlockEntity(pos) instanceof WorkSiteMarkerBlockEntity marker) {
            return marker;
        }
        throw new GameTestAssertException("Work Site marker at " + pos + " is gone - a neighboring test's structure overwrote it in the shared GameTest world");
    }

    private static Container chestAt(GameTestHelper helper, BlockPos pos) {
        return AssignedStorage.resolveContainerAt(helper.getLevel(), pos).orElseThrow(() -> new GameTestAssertException("no container at " + pos));
    }

    private static void returnHome(
            GameTestHelper helper, long seed, Random random, List<Site> sites, List<CompanionEntity> companions, List<BlockPos> storehouseChests
    ) {
        for (BlockPos pos : storehouseChests) {
            Container chest = chestAt(helper, pos);
            for (int slot = 0; slot < chest.getContainerSize() - FREE_SLOTS_PER_STOREHOUSE_CHEST; slot++) {
                chest.setItem(slot, new ItemStack(Items.STONE_BRICKS, 64));
            }
        }
        List<Traveller> travellers = new ArrayList<>();
        Map<Item, Integer> totalBefore = new LinkedHashMap<>();
        int[] slotsLeft = {SLOT_BUDGET_FOR_ALL_BAGS};
        for (CompanionEntity companion : companions) {
            Site last = random.nextDouble() < NO_SITE_CHANCE ? null : sites.get(random.nextInt(sites.size()));
            Traveller traveller = new Traveller(companion, last);
            if (last != null) {
                companion.setJobEnabled(last.job, true);
                companion.rememberLastWorkSite(last.marker);
            }
            fillBag(random, traveller, slotsLeft);
            for (Map.Entry<Item, Integer> entry : traveller.bagBefore.entrySet()) {
                totalBefore.merge(entry.getKey(), entry.getValue(), Integer::sum);
            }
            travellers.add(traveller);
        }

        Dropzone.LOGGER.info("[site-scenario seed {}] sites: {}", seed, sites.stream().map(Site::describe).toList());
        for (int index = 0; index < travellers.size(); index++) {
            Traveller traveller = travellers.get(index);
            Dropzone.LOGGER.info(
                    "[site-scenario seed {}] companion {} last site {} carries {}", seed, index,
                    traveller.lastSite == null ? "none" : traveller.lastSite.describe(),
                    traveller.bagBefore.entrySet().stream().map(entry -> name(entry.getKey()) + " x" + entry.getValue()).toList()
            );
            boolean anythingToLeave = !traveller.notReservedBefore.isEmpty();
            assertScenario(
                    helper, seed, CompanionBreakController.hasDepositWork(traveller.companion) == anythingToLeave,
                    "companion " + index + " deposit work should be " + anythingToLeave + " with a Storehouse chest around"
            );
        }

        List<Traveller> onBreak = travellers;
        int breaks = 0;
        while (!onBreak.isEmpty() && breaks < MAX_BREAKS) {
            breaks++;
            runTrips(helper, seed, travellers, onBreak);
            onBreak = travellers.stream().filter(traveller -> CompanionBreakController.hasDepositWork(traveller.companion)).toList();
            if (!onBreak.isEmpty() && breaks < MAX_BREAKS) {
                Dropzone.LOGGER.info("[site-scenario seed {}] after break {} companions {} still carry something to deposit", seed, breaks, onBreak.stream().map(traveller -> travellers.indexOf(traveller)).toList());
            }
        }
        Dropzone.LOGGER.info("[site-scenario seed {}] breaks needed: {}", seed, breaks);

        verify(helper, seed, sites, travellers, storehouseChests, totalBefore);
        helper.succeed();
    }

    private static void runTrips(GameTestHelper helper, long seed, List<Traveller> everyone, List<Traveller> onBreak) {
        for (Traveller traveller : onBreak) {
            traveller.visit = new ChestVisit();
            traveller.finished = false;
        }
        for (int tick = 1; tick <= TRIP_TICKS && onBreak.stream().anyMatch(traveller -> !traveller.finished); tick++) {
            for (Traveller traveller : onBreak) {
                if (traveller.finished) {
                    continue;
                }
                BlockPos stop = traveller.visit.currentTarget();
                if (stop != null) {
                    traveller.companion.setPos(stop.getX() + 1.5, stop.getY(), stop.getZ() + 0.5);
                }
                traveller.finished = CompanionBreakController.tickDepositTrip(traveller.companion, tick, traveller.visit);
            }
        }
        for (Traveller traveller : onBreak) {
            assertScenario(helper, seed, traveller.finished, "companion " + everyone.indexOf(traveller) + " never finished its deposit trip");
        }
    }

    private static void fillBag(Random random, Traveller traveller, int[] slotsLeft) {
        List<Item> candidates = new ArrayList<>(POOL);
        Collections.shuffle(candidates, random);
        int kinds = MIN_KINDS_PER_BAG + random.nextInt(MAX_KINDS_PER_BAG - MIN_KINDS_PER_BAG + 1);
        List<Item> chosen = new ArrayList<>(candidates.subList(0, kinds));
        Item guaranteedLoot = LOOT.get(random.nextInt(LOOT.size()));
        if (!chosen.contains(guaranteedLoot)) {
            chosen.set(0, guaranteedLoot);
        }
        if (traveller.lastSite != null) {
            List<Item> own = POOL.stream().filter(traveller.lastSite::mustTake).toList();
            Item guaranteedOwn = own.get(random.nextInt(own.size()));
            if (!chosen.contains(guaranteedOwn)) {
                chosen.set(1, guaranteedOwn);
            }
        }
        for (Item item : chosen) {
            int stackSize = new ItemStack(item).getMaxStackSize();
            int count = 1 + random.nextInt(Math.min(MAX_COUNT_PER_KIND, stackSize * 2));
            int slots = (count + stackSize - 1) / stackSize;
            if (slots > slotsLeft[0]) {
                count = slotsLeft[0] * stackSize;
                slots = slotsLeft[0];
            }
            if (count > 0) {
                slotsLeft[0] -= slots;
                AssignedStorage.insertIntoCargo(traveller.companion, new ItemStack(item, count));
            }
        }
        traveller.bagBefore.putAll(AssignedStorage.cargoCounts(traveller.companion));
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < traveller.companion.getInventory().getContainerSize(); slot++) {
            ItemStack stack = traveller.companion.getInventory().getItem(slot);
            if (!stack.isEmpty() && !CompanionBreakController.isReservedCargo(traveller.companion, stack)) {
                traveller.notReservedBefore.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
    }

    private static void verify(
            GameTestHelper helper, long seed, List<Site> sites, List<Traveller> travellers, List<BlockPos> storehouseChests, Map<Item, Integer> totalBefore
    ) {
        Map<Item, Integer> inStorehouse = new HashMap<>();
        for (BlockPos pos : storehouseChests) {
            contents(chestAt(helper, pos)).forEach((item, amount) -> inStorehouse.merge(item, amount, Integer::sum));
        }
        Map<Site, Map<Item, Integer>> inSiteChest = new LinkedHashMap<>();
        for (Site site : sites) {
            inSiteChest.put(site, contents(chestAt(helper, site.chest)));
        }
        Map<Item, Integer> inBags = new HashMap<>();
        for (Traveller traveller : travellers) {
            AssignedStorage.cargoCounts(traveller.companion).forEach((item, amount) -> inBags.merge(item, amount, Integer::sum));
        }

        Set<Item> everything = new HashSet<>(POOL);
        for (Item item : everything) {
            int total = inStorehouse.getOrDefault(item, 0) + inBags.getOrDefault(item, 0);
            for (Map<Item, Integer> chest : inSiteChest.values()) {
                total += chest.getOrDefault(item, 0);
            }
            assertScenario(
                    helper, seed, total == totalBefore.getOrDefault(item, 0),
                    name(item) + " was " + totalBefore.getOrDefault(item, 0) + " before and is " + total + " now: items were lost or duplicated"
            );
        }

        for (Map.Entry<Site, Map<Item, Integer>> entry : inSiteChest.entrySet()) {
            for (Item item : entry.getValue().keySet()) {
                assertScenario(
                        helper, seed, !entry.getKey().mustRefuse(item),
                        "the " + entry.getKey().describe() + " chest holds " + entry.getValue().get(item) + " " + name(item) + ", which that site must refuse"
                );
            }
        }

        for (int index = 0; index < travellers.size(); index++) {
            Traveller traveller = travellers.get(index);
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < traveller.companion.getInventory().getContainerSize(); slot++) {
                ItemStack stack = traveller.companion.getInventory().getItem(slot);
                assertScenario(
                        helper, seed, stack.isEmpty() || CompanionBreakController.isReservedCargo(traveller.companion, stack),
                        "companion " + index + " still carries " + stack.getCount() + " " + name(stack.getItem()) + " that is not reserved and the Storehouse has room"
                );
            }
        }

        Map<Item, Integer> mustReachStorehouse = new HashMap<>();
        Map<Site, Map<Item, Integer>> mustReachSiteChest = new LinkedHashMap<>();
        for (Traveller traveller : travellers) {
            for (Map.Entry<Item, Integer> entry : traveller.notReservedBefore.entrySet()) {
                Item item = entry.getKey();
                if (traveller.mustRefuse(item)) {
                    mustReachStorehouse.merge(item, entry.getValue(), Integer::sum);
                } else if (traveller.mustTake(item)) {
                    mustReachSiteChest.computeIfAbsent(traveller.lastSite, ignored -> new HashMap<>()).merge(item, entry.getValue(), Integer::sum);
                }
            }
        }
        mustReachStorehouse.forEach(
                (item, amount) -> assertScenario(
                        helper, seed, inStorehouse.getOrDefault(item, 0) >= amount,
                        "the Storehouse holds " + inStorehouse.getOrDefault(item, 0) + " " + name(item) + " but at least " + amount + " belonged there"
                )
        );
        mustReachSiteChest.forEach(
                (site, wanted) -> wanted.forEach(
                        (item, amount) -> assertScenario(
                                helper, seed, inSiteChest.get(site).getOrDefault(item, 0) >= amount,
                                "the " + site.describe() + " chest holds " + inSiteChest.get(site).getOrDefault(item, 0) + " " + name(item) + " but at least " + amount
                                        + " of its own belonged there"
                        )
                )
        );

        Dropzone.LOGGER.info(
                "[site-scenario seed {}] ok: storehouse {} site chests {}", seed, inStorehouse.entrySet().stream().map(entry -> name(entry.getKey()) + " x" + entry.getValue()).toList(),
                inSiteChest.entrySet().stream().map(entry -> entry.getKey().describe() + " -> " + entry.getValue().entrySet().stream().map(item -> name(item.getKey()) + " x" + item.getValue()).toList()).toList()
        );
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mixedBagsReturnHomeScenarioSeed1(GameTestHelper helper) {
        runScenario(helper, 1L);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mixedBagsReturnHomeScenarioSeed2(GameTestHelper helper) {
        runScenario(helper, 2L);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mixedBagsReturnHomeScenarioSeed3(GameTestHelper helper) {
        runScenario(helper, 3L);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mixedBagsReturnHomeScenarioSeed4(GameTestHelper helper) {
        runScenario(helper, 4L);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mixedBagsReturnHomeScenarioSeed5(GameTestHelper helper) {
        runScenario(helper, 5L);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mixedBagsReturnHomeScenarioSeed6(GameTestHelper helper) {
        runScenario(helper, 6L);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mixedBagsReturnHomeScenarioSeed7(GameTestHelper helper) {
        runScenario(helper, 7L);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mixedBagsReturnHomeScenarioSeed8(GameTestHelper helper) {
        runScenario(helper, 8L);
    }
}
