package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.worksite.CraftingBill;
import com.dorosz.dropzone.worksite.FieldGeometry;
import com.dorosz.dropzone.worksite.GroveGeometry;
import com.dorosz.dropzone.worksite.HusbandryGeometry;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.TunnelGeometry;
import com.dorosz.dropzone.worksite.WorkSiteKind;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class TownGameTests {
    private TownGameTests() {}

    private static final int SETUP_TICK = 2;
    private static final int RUN_TICKS = 12000;
    private static final int REPORT_EVERY_TICKS = 1000;
    private static final int CROPS_GROW_EVERY_TICKS = 150;
    private static final int SAPLINGS_GROW_EVERY_TICKS = 900;
    private static final String LOG = "[town] ";

    private record Villager(String name, CompanionEntity companion) {}

    private record Site(String name, BlockPos marker, List<BlockPos> chests) {}

    @GameTest(template = "empty", batch = "town", timeoutTicks = RUN_TICKS + 200)
    public static void aTownWithEveryJobFeedsItself(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        BlockPos home = at(helper, 12, 2, 12);
        for (BlockPos floor : BlockPos.betweenClosed(at(helper, 0, 1, 0), at(helper, 24, 1, 24))) {
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        }
        for (BlockPos air : BlockPos.betweenClosed(at(helper, 0, 2, 0), at(helper, 24, 8, 24))) {
            level.setBlockAndUpdate(air, Blocks.AIR.defaultBlockState());
        }

        List<Villager> villagers = new ArrayList<>();
        List<Site> sites = new ArrayList<>();
        List<Animal> herd = new ArrayList<>();
        List<WorkSiteMarkerBlockEntity> fields = new ArrayList<>();
        List<WorkSiteMarkerBlockEntity> groves = new ArrayList<>();
        List<WorkSiteMarkerBlockEntity> pens = new ArrayList<>();

        CompanionEntity farmer = villager(helper, villagers, "Farmer", owner, home, WorkJob.FARMING);
        farmer.setWorkJobSettings(WorkJob.FARMING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        farmer.getInventory().setItem(0, new ItemStack(Items.IRON_HOE));
        CompanionEntity herder = villager(helper, villagers, "Herder", owner, home, WorkJob.HUSBANDRY);
        herder.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {true, true, true, true, true}));
        herder.getInventory().setItem(0, new ItemStack(Items.SHEARS));
        herder.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.BUCKET, 2));
        CompanionEntity fisher = villager(helper, villagers, "Fisher", owner, home, WorkJob.FISHING);
        fisher.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));
        CompanionEntity woodcutter = villager(helper, villagers, "Woodcutter", owner, home, WorkJob.WOOD_CUTTING);
        woodcutter.setWorkJobSettings(WorkJob.WOOD_CUTTING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        woodcutter.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));
        villager(helper, villagers, "Cook", owner, home, WorkJob.COOKING);
        villager(helper, villagers, "Smelter", owner, home, WorkJob.SMELTING);
        villager(helper, villagers, "Crafter", owner, home, WorkJob.CRAFTING);
        CompanionEntity courier = villager(helper, villagers, "Courier", owner, home, WorkJob.COURIER);
        courier.setWorkJobSettings(WorkJob.COURIER, new WorkJobSettings(0, new int[0], new boolean[] {true}));

        Set<ResourceLocation> woodFuel = Set.of(id(Items.CHARCOAL), id(Items.COAL), id(Items.OAK_LOG));

        helper.runAfterDelay(SETUP_TICK, () -> {
            WorkSiteMarkerBlockEntity storehouse = marker(helper, at(helper, 12, 2, 9), owner);
            storehouse.setKind(WorkSiteKind.STOREHOUSE);
            storehouse.setStorehouseWidth(5);
            storehouse.setStorehouseLength(5);
            storehouse.setStorehouseHeight(3);
            sites.add(new Site("Storehouse", storehouse.getBlockPos(), List.of(chest(helper, 11, 2, 9), chest(helper, 13, 2, 9))));

            WorkSiteMarkerBlockEntity wheat = field(helper, owner, at(helper, 3, 2, 3), 5, Blocks.WHEAT);
            chestWith(helper, 3, 2, 7, new ItemStack(Items.WHEAT_SEEDS, 24));
            sites.add(new Site("Wheat field", wheat.getBlockPos(), List.of(at(helper, 3, 2, 7))));
            WorkSiteMarkerBlockEntity carrots = field(helper, owner, at(helper, 9, 2, 3), 3, Blocks.CARROTS);
            chestWith(helper, 9, 2, 6, new ItemStack(Items.CARROT, 8));
            sites.add(new Site("Carrot field", carrots.getBlockPos(), List.of(at(helper, 9, 2, 6))));
            WorkSiteMarkerBlockEntity potatoes = field(helper, owner, at(helper, 15, 2, 3), 3, Blocks.POTATOES);
            chestWith(helper, 15, 2, 6, new ItemStack(Items.POTATO, 8));
            sites.add(new Site("Potato field", potatoes.getBlockPos(), List.of(at(helper, 15, 2, 6))));
            fields.addAll(List.of(wheat, carrots, potatoes));

            WorkSiteMarkerBlockEntity pen = marker(helper, at(helper, 21, 2, 7), owner);
            pen.setCategory(WorkJob.HUSBANDRY);
            pen.setHusbandryWidth(5);
            pen.setHusbandryLength(5);
            pen.setStockRules(List.of(keep(Items.WHEAT, 8), keep(Items.CARROT, 8), keep(Items.WHEAT_SEEDS, 8)));
            pens.add(pen);
            TunnelGeometry.Bounds penBounds = HusbandryGeometry.previewBounds(pen);
            Dropzone.LOGGER.info(LOG + "pen bounds {} to {} (test origin {})", rel(helper, penBounds.min()), rel(helper, penBounds.max()), at(helper, 0, 0, 0));
            BlockPos penCenter = new BlockPos((penBounds.min().getX() + penBounds.max().getX()) / 2, home.getY(), (penBounds.min().getZ() + penBounds.max().getZ()) / 2);
            for (EntityType<? extends Animal> kind : List.of(EntityType.COW, EntityType.COW, EntityType.COW, EntityType.SHEEP, EntityType.SHEEP,
                    EntityType.CHICKEN, EntityType.CHICKEN, EntityType.CHICKEN, EntityType.PIG, EntityType.PIG)) {
                Animal animal = kind.create(level);
                animal.setPos(penCenter.getX() + 0.5, penCenter.getY(), penCenter.getZ() + 0.5);
                animal.setPersistenceRequired();
                level.addFreshEntity(animal);
                herd.add(animal);
            }
            BlockPos penChest = penBounds.min().offset(-1, 0, 0).atY(home.getY());
            level.setBlockAndUpdate(penChest, Blocks.CHEST.defaultBlockState());
            sites.add(new Site("Pen", pen.getBlockPos(), List.of(penChest)));

            WorkSiteMarkerBlockEntity grove = marker(helper, at(helper, 4, 2, 13), owner);
            grove.setCategory(WorkJob.WOOD_CUTTING);
            grove.setGroveWidth(5);
            grove.setGroveLength(5);
            groves.add(grove);
            TunnelGeometry.Bounds groveBounds = GroveGeometry.previewBounds(grove);
            Dropzone.LOGGER.info(LOG + "grove bounds {} to {}", rel(helper, groveBounds.min()), rel(helper, groveBounds.max()));
            List<BlockPos> groveColumns = GroveGeometry.footprintColumns(grove);
            for (int index = 0; index < groveColumns.size(); index += 6) {
                growTree(level, groveColumns.get(index).atY(home.getY()));
            }
            BlockPos groveChest = at(helper, 1, 2, 13);
            level.setBlockAndUpdate(groveChest, Blocks.CHEST.defaultBlockState());
            sites.add(new Site("Grove", grove.getBlockPos(), List.of(groveChest)));

            WorkSiteMarkerBlockEntity pond = marker(helper, at(helper, 20, 2, 15), owner);
            pond.setCategory(WorkJob.FISHING);
            for (BlockPos water : BlockPos.betweenClosed(at(helper, 18, 1, 19), at(helper, 22, 1, 23))) {
                level.setBlockAndUpdate(water.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
            }
            sites.add(new Site("Pond", pond.getBlockPos(), List.of(chest(helper, 21, 2, 15))));

            WorkSiteMarkerBlockEntity kitchen = marker(helper, at(helper, 6, 2, 21), owner);
            kitchen.setCategory(WorkJob.COOKING);
            level.setBlockAndUpdate(at(helper, 7, 2, 21), Blocks.SMOKER.defaultBlockState());
            level.setBlockAndUpdate(at(helper, 6, 2, 22), Blocks.CRAFTING_TABLE.defaultBlockState());
            kitchen.setCraftingBills(List.of(
                    bill(Items.BREAD, 8), bill(Items.BAKED_POTATO, 8), bill(Items.COOKED_COD, 8), bill(Items.COOKED_BEEF, 8), bill(Items.COOKED_PORKCHOP, 8)
            ));
            kitchen.setStationFuel(woodFuel);
            kitchen.setStockRules(List.of(keep(Items.WHEAT, 12), keep(Items.POTATO, 8), keep(Items.COD, 4), keep(Items.CHARCOAL, 4)));
            sites.add(new Site("Kitchen", kitchen.getBlockPos(), List.of(chest(helper, 5, 2, 21))));

            WorkSiteMarkerBlockEntity smelter = marker(helper, at(helper, 13, 2, 16), owner);
            smelter.setCategory(WorkJob.SMELTING);
            level.setBlockAndUpdate(at(helper, 14, 2, 16), Blocks.FURNACE.defaultBlockState());
            smelter.setCraftingBills(List.of(bill(Items.CHARCOAL, 16)));
            smelter.setStationFuel(woodFuel);
            smelter.setStockRules(List.of(keep(Items.OAK_LOG, 16)));
            sites.add(new Site("Smelter", smelter.getBlockPos(), List.of(chest(helper, 13, 2, 17))));

            WorkSiteMarkerBlockEntity workshop = marker(helper, at(helper, 12, 2, 22), owner);
            workshop.setCategory(WorkJob.CRAFTING);
            level.setBlockAndUpdate(at(helper, 13, 2, 22), Blocks.CRAFTING_TABLE.defaultBlockState());
            workshop.setCraftingBills(List.of(bill(Items.OAK_PLANKS, 16), bill(Items.STICK, 8)));
            workshop.setStockRules(List.of(keep(Items.OAK_LOG, 8)));
            sites.add(new Site("Workshop", workshop.getBlockPos(), List.of(chest(helper, 12, 2, 23))));

            for (Site site : sites) {
                WorkSiteMarkerBlockEntity marker = (WorkSiteMarkerBlockEntity) level.getBlockEntity(site.marker());
                List<BlockPos> reach = marker.isStorehouse()
                        ? marker.storehouseContainerPositions(level, level.getGameTime())
                        : marker.siteContainerPositions(level, level.getGameTime());
                Dropzone.LOGGER.info(LOG + "site {} at {} reaches chests {}", site.name(), rel(helper, site.marker()), reach.stream().map(pos -> rel(helper, pos)).toList());
            }
        });
        helper.runAfterDelay(SETUP_TICK + 4, () -> villagers.forEach(villager -> level.addFreshEntity(villager.companion())));

        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (tick <= SETUP_TICK + 4) {
                return;
            }
            if (tick % 200 == 0) {
                level.setDayTime(6000);
            }
            for (WorkSiteMarkerBlockEntity pen : pens) {
                TunnelGeometry.Bounds bounds = HusbandryGeometry.previewBounds(pen);
                List<Animal> penned = level.getEntitiesOfClass(Animal.class, HusbandryGeometry.penBounds(pen).inflate(12.0));
                for (Mob animal : penned) {
                    if (animal instanceof CompanionEntity) {
                        continue;
                    }
                    boolean outside = animal.getX() < bounds.min().getX() || animal.getX() > bounds.max().getX() + 1.0
                            || animal.getZ() < bounds.min().getZ() || animal.getZ() > bounds.max().getZ() + 1.0;
                    if (outside) {
                        animal.setPos((bounds.min().getX() + bounds.max().getX()) / 2.0 + 0.5, home.getY(), (bounds.min().getZ() + bounds.max().getZ()) / 2.0 + 0.5);
                        animal.getNavigation().stop();
                    }
                }
            }
            if (tick % CROPS_GROW_EVERY_TICKS == 0) {
                for (WorkSiteMarkerBlockEntity field : fields) {
                    for (BlockPos ground : FieldGeometry.footprintColumns(field)) {
                        BlockState crop = level.getBlockState(ground.above());
                        if (crop.getBlock() instanceof CropBlock block && !block.isMaxAge(crop)) {
                            level.setBlockAndUpdate(ground.above(), block.getStateForAge(Math.min(block.getMaxAge(), block.getAge(crop) + 2)));
                        }
                    }
                }
            }
            if (tick % SAPLINGS_GROW_EVERY_TICKS == 0) {
                for (WorkSiteMarkerBlockEntity grove : groves) {
                    for (BlockPos column : GroveGeometry.footprintColumns(grove)) {
                        BlockPos spot = column.atY(home.getY());
                        if (level.getBlockState(spot).is(Blocks.OAK_SAPLING)) {
                            growTree(level, spot);
                        }
                    }
                }
            }
            if (tick % REPORT_EVERY_TICKS == 0) {
                report(helper, tick, villagers, sites);
            }
        });

        helper.runAfterDelay(RUN_TICKS, () -> {
            report(helper, RUN_TICKS, villagers, sites);
            Map<String, Integer> totals = totals(helper, villagers, sites);
            Dropzone.LOGGER.info(LOG + "FINAL totals everywhere: {}", totals);
            Map<String, Integer> animals = new TreeMap<>();
            for (Animal animal : level.getEntitiesOfClass(Animal.class, HusbandryGeometry.penBounds(pens.get(0)).inflate(12.0))) {
                if (animal instanceof CompanionEntity) {
                    continue;
                }
                animals.merge(BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType()).getPath() + (animal.isBaby() ? " (baby)" : ""), 1, Integer::sum);
            }
            Dropzone.LOGGER.info(LOG + "FINAL animals alive: {}", animals);
            helper.succeed();
        });
    }

    private static void report(GameTestHelper helper, long tick, List<Villager> villagers, List<Site> sites) {
        ServerLevel level = helper.getLevel();
        for (Villager villager : villagers) {
            CompanionEntity companion = villager.companion();
            List<String> goals = companion.goalSelector.getAvailableGoals().stream().filter(goal -> goal.isRunning())
                    .map(goal -> goal.getGoal().getClass().getSimpleName()).filter(name -> !name.contains("Social") && !name.contains("Bark")).toList();
            Map<Item, Integer> hotbar = new LinkedHashMap<>();
            for (int slot = 0; slot < CompanionEntity.HOTBAR_SIZE; slot++) {
                ItemStack held = companion.getInventory().getItem(slot);
                if (!held.isEmpty()) {
                    hotbar.merge(held.getItem(), held.getCount(), Integer::sum);
                }
            }
            Dropzone.LOGGER.info(
                    LOG + "t={} {} at {} working={} site={} goals={} health={} hotbar={} cargo={}", tick, villager.name(), rel(helper, companion.blockPosition()),
                    companion.isWorkJobRunning(), companion.activeWorkSitePos().map(pos -> siteName(sites, pos)).orElse("-"), goals,
                    companion.getHealth(), names(hotbar), names(AssignedStorage.cargoCounts(companion))
            );
        }
        for (Site site : sites) {
            Map<Item, Integer> held = new LinkedHashMap<>();
            for (BlockPos chest : site.chests()) {
                AssignedStorage.resolveContainerAt(level, chest)
                        .ifPresent(container -> AssignedStorage.containerCounts(container).forEach((item, count) -> held.merge(item, count, Integer::sum)));
            }
            WorkSiteMarkerBlockEntity marker = level.getBlockEntity(site.marker()) instanceof WorkSiteMarkerBlockEntity found ? found : null;
            Dropzone.LOGGER.info(LOG + "t={} chest {} claimed={} holds {}", tick, site.name(), marker != null && marker.isClaimed(), names(held));
            if (marker != null && marker.category() == WorkJob.FARMING) {
                Map<String, Integer> squares = new TreeMap<>();
                for (FieldGeometry.FieldCell cell : FieldGeometry.cells(marker)) {
                    BlockState above = level.getBlockState(cell.ground().above());
                    String square = above.getBlock() instanceof CropBlock crop ? (crop.isMaxAge(above) ? "ripe" : "growing") : above.isAir() ? "bare" : "other";
                    squares.merge(square, 1, Integer::sum);
                }
                Dropzone.LOGGER.info(LOG + "t={} field {} squares {}", tick, site.name(), squares);
            }
        }
    }

    private static Map<String, Integer> totals(GameTestHelper helper, List<Villager> villagers, List<Site> sites) {
        Map<Item, Integer> all = new LinkedHashMap<>();
        for (Villager villager : villagers) {
            AssignedStorage.cargoCounts(villager.companion()).forEach((item, count) -> all.merge(item, count, Integer::sum));
        }
        for (Site site : sites) {
            for (BlockPos chest : site.chests()) {
                AssignedStorage.resolveContainerAt(helper.getLevel(), chest)
                        .ifPresent(container -> AssignedStorage.containerCounts(container).forEach((item, count) -> all.merge(item, count, Integer::sum)));
            }
        }
        return names(all);
    }

    private static Map<String, Integer> names(Map<Item, Integer> counts) {
        Map<String, Integer> named = new TreeMap<>();
        counts.forEach((item, count) -> named.put(BuiltInRegistries.ITEM.getKey(item).getPath(), count));
        return named;
    }

    private static String siteName(List<Site> sites, BlockPos marker) {
        for (Site site : sites) {
            if (site.marker().equals(marker)) {
                return site.name();
            }
        }
        return marker.toShortString();
    }

    private static CompanionEntity villager(GameTestHelper helper, List<Villager> villagers, String name, UUID owner, BlockPos home, WorkJob job) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(owner);
        companion.setCustomName(Component.literal(name));
        companion.setPos(home.getX() + 0.5 + villagers.size() % 3, home.getY(), home.getZ() + 0.5 + villagers.size() / 3);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(job, true);
        villagers.add(new Villager(name, companion));
        return companion;
    }

    private static WorkSiteMarkerBlockEntity marker(GameTestHelper helper, BlockPos pos, UUID owner) {
        helper.getLevel().setBlockAndUpdate(
                pos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
        );
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(pos);
        site.setPlacedBy(owner);
        return site;
    }

    private static WorkSiteMarkerBlockEntity field(GameTestHelper helper, UUID owner, BlockPos markerPos, int size, Block crop) {
        WorkSiteMarkerBlockEntity field = marker(helper, markerPos, owner);
        field.setCategory(WorkJob.FARMING);
        field.setFieldWidth(size);
        field.setFieldLength(size);
        field.setCrop(BuiltInRegistries.BLOCK.getKey(crop));
        for (BlockPos ground : FieldGeometry.footprintColumns(field)) {
            if (!ground.above().equals(markerPos)) {
                helper.getLevel().setBlockAndUpdate(ground, Blocks.DIRT.defaultBlockState());
            }
        }
        return field;
    }

    private static void growTree(ServerLevel level, BlockPos base) {
        level.setBlockAndUpdate(base.below(), Blocks.DIRT.defaultBlockState());
        for (int height = 0; height < 4; height++) {
            level.setBlockAndUpdate(base.above(height), Blocks.OAK_LOG.defaultBlockState());
        }
        level.setBlockAndUpdate(base.above(4), Blocks.OAK_LEAVES.defaultBlockState());
    }

    private static BlockPos chest(GameTestHelper helper, int x, int y, int z) {
        BlockPos pos = at(helper, x, y, z);
        helper.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return pos;
    }

    private static void chestWith(GameTestHelper helper, int x, int y, int z, ItemStack stack) {
        Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chest(helper, x, y, z)).orElseThrow();
        chest.setItem(0, stack);
    }

    private static CraftingBill bill(Item item, int untilHave) {
        return new CraftingBill(BuiltInRegistries.ITEM.getKey(item), CraftingBill.Mode.UNTIL_HAVE, untilHave);
    }

    private static CraftingBill keep(Item item, int count) {
        return new CraftingBill(BuiltInRegistries.ITEM.getKey(item), CraftingBill.Mode.UNTIL_HAVE, count);
    }

    private static ResourceLocation id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    private static BlockPos at(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

    private static String rel(GameTestHelper helper, BlockPos absolute) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        return "(" + (absolute.getX() - origin.getX()) + "," + (absolute.getY() - origin.getY()) + "," + (absolute.getZ() - origin.getZ()) + ")";
    }
}
