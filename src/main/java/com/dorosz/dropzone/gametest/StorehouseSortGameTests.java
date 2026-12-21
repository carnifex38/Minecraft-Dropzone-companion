package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.worksite.CreativeOrder;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.ModWorkSiteItems;
import com.dorosz.dropzone.worksite.StackKey;
import com.dorosz.dropzone.worksite.StorehouseSorter;
import com.dorosz.dropzone.worksite.WorkSiteKind;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class StorehouseSortGameTests {
    private StorehouseSortGameTests() {}

    private static final int PLACEMENT_TICK = 2;
    private static final BlockPos MARKER = new BlockPos(4, 2, 4);

    private static WorkSiteMarkerBlockEntity placeStorehouse(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(MARKER);
        helper.getLevel().setBlockAndUpdate(
                markerPos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH)
        );
        WorkSiteMarkerBlockEntity site = (WorkSiteMarkerBlockEntity) helper.getLevel().getBlockEntity(markerPos);
        helper.assertTrue(site != null, "the marker block entity should exist");
        site.setPlacedBy(UUID.randomUUID());
        site.setKind(WorkSiteKind.STOREHOUSE);
        site.setStorehouseWidth(5);
        site.setStorehouseLength(5);
        site.setStorehouseHeight(3);
        return site;
    }

    private static Container chestAt(GameTestHelper helper, BlockPos relative) {
        BlockPos pos = helper.absolutePos(relative);
        helper.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return AssignedStorage.resolveContainerAt(helper.getLevel(), pos).orElseThrow();
    }

    private static Container doubleChestAt(GameTestHelper helper, BlockPos relativeLeft) {
        BlockPos left = helper.absolutePos(relativeLeft);
        BlockPos right = left.east();
        helper.getLevel().setBlockAndUpdate(left, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.getLevel().setBlockAndUpdate(right, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        return AssignedStorage.resolveContainerAt(helper.getLevel(), left).orElseThrow();
    }

    private static Container barrelAt(GameTestHelper helper, BlockPos relative) {
        BlockPos pos = helper.absolutePos(relative);
        helper.getLevel().setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        return AssignedStorage.resolveContainerAt(helper.getLevel(), pos).orElseThrow();
    }

    private static int countOf(List<Container> containers, Item item) {
        int total = 0;
        for (Container container : containers) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (container.getItem(slot).is(item)) {
                    total += container.getItem(slot).getCount();
                }
            }
        }
        return total;
    }

    private static int stacksOf(List<Container> containers, Item item, boolean named) {
        int stacks = 0;
        for (Container container : containers) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (stack.is(item) && stack.has(DataComponents.CUSTOM_NAME) == named) {
                    stacks++;
                }
            }
        }
        return stacks;
    }

    private static List<ItemStack> layoutOf(List<Container> containers) {
        List<ItemStack> layout = new ArrayList<>();
        for (Container container : containers) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                layout.add(container.getItem(slot).copy());
            }
        }
        return layout;
    }

    private static boolean sameLayout(List<ItemStack> first, List<ItemStack> second) {
        if (first.size() != second.size()) {
            return false;
        }
        for (int index = 0; index < first.size(); index++) {
            if (!ItemStack.matches(first.get(index), second.get(index))) {
                return false;
            }
        }
        return true;
    }

    private static int rank(Item item) {
        if (item == Items.OAK_PLANKS || item == Items.COBBLESTONE) {
            return 0;
        }
        return item == Items.IRON_PICKAXE ? 1 : 2;
    }

    @GameTest(template = "empty")
    public static void sortMergesStacksAndLaysOutInCreativeMenuOrder(GameTestHelper helper) {
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            WorkSiteMarkerBlockEntity site = placeStorehouse(helper);
            Container west = chestAt(helper, new BlockPos(5, 2, 4));
            Container east = chestAt(helper, new BlockPos(6, 2, 4));
            west.setItem(0, new ItemStack(Items.APPLE, 10));
            west.setItem(1, new ItemStack(Items.IRON_PICKAXE));
            west.setItem(2, new ItemStack(Items.OAK_STAIRS, 5));
            east.setItem(0, new ItemStack(Items.OAK_PLANKS, 20));
            east.setItem(1, new ItemStack(Items.OAK_PLANKS, 30));
            east.setItem(2, new ItemStack(Items.APPLE, 5));

            StorehouseSorter.Result result = StorehouseSorter.sort(helper.getLevel(), site);

            helper.assertValueEqual(result.outcome(), StorehouseSorter.Outcome.SORTED, "the storehouse should have been sorted");
            helper.assertValueEqual(result.items(), 71, "every item is kept");
            helper.assertValueEqual(result.stacks(), 4, "planks, stairs, pickaxe and apples are four stacks");
            helper.assertValueEqual(result.containers(), 2, "the pickaxe starts a second container because there is spare room");
            helper.assertTrue(west.getItem(0).is(Items.OAK_PLANKS) && west.getItem(0).getCount() == 50, "the two partial plank stacks merge into one stack of 50 at the front");
            helper.assertTrue(west.getItem(1).is(Items.OAK_STAIRS) && west.getItem(1).getCount() == 5, "the stairs follow the planks in the creative menu");
            helper.assertTrue(west.getItem(2).isEmpty(), "nothing else is left in the first container");
            helper.assertTrue(east.getItem(0).is(Items.IRON_PICKAXE), "tools start a fresh container");
            helper.assertTrue(east.getItem(1).is(Items.APPLE) && east.getItem(1).getCount() == 15, "the apples merge and follow the tools");
            for (int slot = 2; slot < east.getContainerSize(); slot++) {
                helper.assertTrue(east.getItem(slot).isEmpty(), "slot " + slot + " of the second container should be empty");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sortKeepsEveryItemAndAKeptNameAcrossAMixOfContainers(GameTestHelper helper) {
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            WorkSiteMarkerBlockEntity site = placeStorehouse(helper);
            Container single = chestAt(helper, new BlockPos(5, 2, 4));
            Container barrel = barrelAt(helper, new BlockPos(4, 2, 3));
            Container doubleChest = doubleChestAt(helper, new BlockPos(3, 2, 5));
            helper.assertValueEqual(doubleChest.getContainerSize(), 54, "a double chest resolves as one 54-slot container");

            ItemStack namedPickaxe = new ItemStack(Items.IRON_PICKAXE);
            namedPickaxe.set(DataComponents.CUSTOM_NAME, Component.literal("Keeper"));
            single.setItem(0, new ItemStack(Items.COBBLESTONE, 30));
            single.setItem(3, namedPickaxe);
            single.setItem(5, new ItemStack(Items.APPLE, 7));
            barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
            barrel.setItem(2, new ItemStack(Items.IRON_PICKAXE));
            barrel.setItem(4, new ItemStack(Items.COBBLESTONE, 20));
            barrel.setItem(9, new ItemStack(Items.APPLE, 60));
            barrel.setItem(10, new ItemStack(Items.APPLE, 20));
            doubleChest.setItem(40, new ItemStack(Items.COBBLESTONE, 64));
            doubleChest.setItem(0, new ItemStack(Items.OAK_PLANKS, 3));

            StorehouseSorter.Result first = StorehouseSorter.sort(helper.getLevel(), site);

            List<Container> inReadingOrder = StorehouseSorter.containersInReadingOrder(helper.getLevel(), site);
            helper.assertValueEqual(first.outcome(), StorehouseSorter.Outcome.SORTED, "the first sort should move things");
            helper.assertValueEqual(inReadingOrder.size(), 3, "the double chest counts once");
            helper.assertValueEqual(inReadingOrder.get(0).getContainerSize(), 54, "the double chest nearest the marker's front is read first");
            helper.assertValueEqual(countOf(inReadingOrder, Items.COBBLESTONE), 178, "no cobblestone is lost");
            helper.assertValueEqual(countOf(inReadingOrder, Items.APPLE), 87, "no apple is lost");
            helper.assertValueEqual(countOf(inReadingOrder, Items.OAK_PLANKS), 3, "no plank is lost");
            helper.assertValueEqual(stacksOf(inReadingOrder, Items.IRON_PICKAXE, true), 1, "the renamed pickaxe is still one separate stack");
            helper.assertValueEqual(stacksOf(inReadingOrder, Items.IRON_PICKAXE, false), 1, "the plain pickaxe is still one separate stack");
            helper.assertValueEqual(stacksOf(inReadingOrder, Items.APPLE, false), 2, "87 apples are one full stack and one of 23");

            int previousRank = 0;
            for (Container container : inReadingOrder) {
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    ItemStack stack = container.getItem(slot);
                    if (stack.isEmpty()) {
                        continue;
                    }
                    int rank = rank(stack.getItem());
                    helper.assertTrue(rank >= previousRank, stack + " came after a later creative category");
                    previousRank = rank;
                }
            }

            List<ItemStack> afterFirst = layoutOf(inReadingOrder);
            StorehouseSorter.Result second = StorehouseSorter.sort(helper.getLevel(), site);
            helper.assertValueEqual(second.outcome(), StorehouseSorter.Outcome.ALREADY_SORTED, "sorting a sorted storehouse changes nothing");
            helper.assertTrue(sameLayout(afterFirst, layoutOf(inReadingOrder)), "the second sort must not touch a slot");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sortReadsTheTopRowFirst(GameTestHelper helper) {
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            WorkSiteMarkerBlockEntity site = placeStorehouse(helper);
            Container lower = chestAt(helper, new BlockPos(5, 2, 4));
            Container upper = chestAt(helper, new BlockPos(5, 3, 4));
            lower.setItem(0, new ItemStack(Items.OAK_PLANKS, 10));
            upper.setItem(0, new ItemStack(Items.APPLE, 10));

            StorehouseSorter.Result result = StorehouseSorter.sort(helper.getLevel(), site);

            helper.assertValueEqual(result.outcome(), StorehouseSorter.Outcome.SORTED, "the rows should be swapped");
            helper.assertTrue(upper.getItem(0).is(Items.OAK_PLANKS), "the first category goes in the top container");
            helper.assertTrue(lower.getItem(0).is(Items.APPLE), "the next category goes in the container below");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sortReportsAnEmptyStorehouseAndOneWithNoContainers(GameTestHelper helper) {
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            WorkSiteMarkerBlockEntity site = placeStorehouse(helper);
            helper.assertValueEqual(StorehouseSorter.sort(helper.getLevel(), site).outcome(), StorehouseSorter.Outcome.NO_CONTAINERS, "no chests or barrels in the footprint");
            chestAt(helper, new BlockPos(5, 2, 4));
            StorehouseSorter.Result empty = StorehouseSorter.sort(helper.getLevel(), site);
            helper.assertValueEqual(empty.outcome(), StorehouseSorter.Outcome.ALREADY_SORTED, "an empty chest has nothing to move");
            helper.assertValueEqual(empty.items(), 0, "and holds no items");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sortLeavesEverythingAloneWhenAContainerRefusesAStack(GameTestHelper helper) {
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            SimpleContainer picky = new SimpleContainer(9) {
                @Override
                public boolean canPlaceItem(int slot, ItemStack stack) {
                    return !stack.is(Items.APPLE);
                }
            };
            picky.setItem(3, new ItemStack(Items.APPLE, 3));
            picky.setItem(6, new ItemStack(Items.APPLE, 2));
            picky.setItem(8, new ItemStack(Items.OAK_PLANKS, 4));
            List<ItemStack> before = layoutOf(List.of(picky));

            StorehouseSorter.Result result = StorehouseSorter.sort(List.of(picky), CreativeOrder.of(helper.getLevel()));

            helper.assertValueEqual(result.outcome(), StorehouseSorter.Outcome.FAILED, "a refused stack should stop the sort");
            helper.assertTrue(sameLayout(before, layoutOf(List.of(picky))), "nothing moved");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sortPutsEverythingBackWhenAWriteFailsHalfway(GameTestHelper helper) {
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            int[] writesSinceArmed = {0};
            boolean[] armed = {false};
            SimpleContainer flaky = new SimpleContainer(9) {
                @Override
                public void setItem(int slot, ItemStack stack) {
                    if (armed[0]) {
                        writesSinceArmed[0]++;
                        if (writesSinceArmed[0] == 3) {
                            throw new IllegalStateException("a container failing in the middle of a sort");
                        }
                    }
                    super.setItem(slot, stack);
                }
            };
            flaky.setItem(2, new ItemStack(Items.APPLE, 3));
            flaky.setItem(5, new ItemStack(Items.IRON_PICKAXE));
            flaky.setItem(7, new ItemStack(Items.OAK_PLANKS, 4));
            armed[0] = true;
            List<ItemStack> before = layoutOf(List.of(flaky));

            StorehouseSorter.Result result = StorehouseSorter.sort(List.of(flaky), CreativeOrder.of(helper.getLevel()));

            helper.assertValueEqual(result.outcome(), StorehouseSorter.Outcome.FAILED, "a failed write should be reported");
            helper.assertTrue(sameLayout(before, layoutOf(List.of(flaky))), "every slot is put back as it was");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void creativeMenuOrderIsAvailableOnAServerWithNoClient(GameTestHelper helper) {
        helper.runAfterDelay(PLACEMENT_TICK, () -> {
            CreativeOrder order = CreativeOrder.of(helper.getLevel());
            helper.assertTrue(order.groupCount() >= 8, "the vanilla creative tabs should all be read, found " + order.groupCount());
            helper.assertTrue(order.isListed(Items.OAK_PLANKS), "vanilla building blocks are listed");
            helper.assertTrue(order.isListed(ModWorkSiteItems.WORK_SITE_MARKER.get()), "an item this mod adds to a creative tab is listed too");
            helper.assertFalse(order.isListed(Items.COMMAND_BLOCK), "an operator-only block is not listed for a normal player");

            StackKey planks = StackKey.of(new ItemStack(Items.OAK_PLANKS));
            StackKey stairs = StackKey.of(new ItemStack(Items.OAK_STAIRS));
            StackKey pickaxe = StackKey.of(new ItemStack(Items.IRON_PICKAXE));
            StackKey apple = StackKey.of(new ItemStack(Items.APPLE));
            StackKey commandBlock = StackKey.of(new ItemStack(Items.COMMAND_BLOCK));
            helper.assertTrue(order.group(planks) == order.group(stairs) && order.position(planks) < order.position(stairs), "planks come before stairs in the same tab");
            helper.assertTrue(order.group(planks) < order.group(pickaxe), "building blocks come before tools");
            helper.assertTrue(order.group(pickaxe) < order.group(apple), "tools come before food");
            helper.assertValueEqual(order.group(commandBlock), CreativeOrder.OTHER_GROUP, "unlisted items go in the last group");
            helper.succeed();
        });
    }
}
