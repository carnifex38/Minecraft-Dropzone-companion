package com.dorosz.dropzone.gametest;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.mining.CompanionMiningController;
import com.dorosz.dropzone.ai.mining.DigTiming;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.gametest.MiningSiteControlGameTests.Rig;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class ToolsInTheBagGameTests {
    private ToolsInTheBagGameTests() {}

    private static final String BATCH = "toolsInTheBag";
    private static final int FIRST_HOTBAR_SLOT = 0;
    private static final int SECOND_HOTBAR_SLOT = 1;
    private static final int A_HOTBAR_SLOT_FURTHER_ALONG = 4;
    private static final int A_BAG_SLOT = CompanionEntity.HOTBAR_SIZE + 11;
    private static final int A_SECOND_BAG_SLOT = CompanionEntity.HOTBAR_SIZE + 15;
    private static final int A_THIRD_BAG_SLOT = CompanionEntity.HOTBAR_SIZE + 20;
    private static final int TICKS_FOR_A_PLANK_WITH_AN_IRON_AXE = 10;
    private static final int TICKS_FOR_A_PLANK_WITH_A_PICKAXE = 60;
    private static final int TICKS_FOR_DIRT_WITH_A_PICKAXE = 15;
    private static final int TICKS_FOR_A_COBWEB_WITH_A_PICKAXE = 400;
    private static final int TICKS_FOR_IRON_ORE_WITH_AN_IRON_PICKAXE = 15;

    private static CompanionEntity aCompanionHolding(GameTestHelper helper, Item held) {
        CompanionEntity companion = new Rig(helper, null).companion;
        hold(companion, held);
        return companion;
    }

    private static CompanionEntity aCompanionWithAnEmptyHand(GameTestHelper helper) {
        return new Rig(helper, null).companion;
    }

    private static void hold(CompanionEntity companion, Item item) {
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
    }

    private static void putInSlot(CompanionEntity companion, int slot, Item item) {
        companion.getInventory().setItem(slot, new ItemStack(item));
    }

    private static void fillTheHotbarWithBread(CompanionEntity companion) {
        for (int slot = 0; slot < CompanionEntity.HOTBAR_SIZE; slot++) {
            putInSlot(companion, slot, Items.BREAD);
        }
    }

    private static Item inHand(CompanionEntity companion) {
        return companion.getItemBySlot(EquipmentSlot.MAINHAND).getItem();
    }

    private static Item inSlot(CompanionEntity companion, int slot) {
        return companion.getInventory().getItem(slot).getItem();
    }

    private static void assertTheHotbarIsStillAllBread(GameTestHelper helper, CompanionEntity companion) {
        for (int slot = 0; slot < CompanionEntity.HOTBAR_SIZE; slot++) {
            helper.assertValueEqual(inSlot(companion, slot), Items.BREAD, "hotbar slot " + slot);
        }
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aToolInTheBagIsTakenInHandAndWhatWasHeldMovesToAFreeHotbarSlot(GameTestHelper helper) {
        CompanionEntity companion = aCompanionHolding(helper, Items.IRON_PICKAXE);
        putInSlot(companion, FIRST_HOTBAR_SLOT, Items.BREAD);
        putInSlot(companion, A_BAG_SLOT, Items.IRON_AXE);

        helper.assertTrue(companion.hasToolType(AxeItem.class), "an axe in the bag counts as carried");
        helper.assertTrue(companion.trySwapToToolType(AxeItem.class), "the axe is taken from the bag");
        helper.assertValueEqual(inHand(companion), Items.IRON_AXE, "the hand");
        helper.assertValueEqual(inSlot(companion, A_BAG_SLOT), Items.AIR, "the bag slot the axe came from");
        helper.assertValueEqual(inSlot(companion, SECOND_HOTBAR_SLOT), Items.IRON_PICKAXE, "the first free hotbar slot");
        helper.assertValueEqual(inSlot(companion, FIRST_HOTBAR_SLOT), Items.BREAD, "the hotbar slot that was already taken");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void withTheHandAndTheHotbarFullAToolInTheBagStaysThereAndDoesNotCountAsCarried(GameTestHelper helper) {
        CompanionEntity companion = aCompanionHolding(helper, Items.IRON_PICKAXE);
        fillTheHotbarWithBread(companion);
        putInSlot(companion, A_BAG_SLOT, Items.IRON_AXE);

        helper.assertFalse(companion.hasToolType(AxeItem.class), "an axe that cannot be taken in hand does not count as carried");
        helper.assertFalse(companion.trySwapToToolType(AxeItem.class), "nothing held or on the hotbar is pushed into the bag to make room");
        helper.assertValueEqual(inHand(companion), Items.IRON_PICKAXE, "the hand");
        helper.assertValueEqual(inSlot(companion, A_BAG_SLOT), Items.IRON_AXE, "the bag slot of the axe");
        assertTheHotbarIsStillAllBread(helper, companion);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void anEmptyHandTakesAToolFromTheBagEvenWhenTheHotbarIsFull(GameTestHelper helper) {
        CompanionEntity companion = aCompanionWithAnEmptyHand(helper);
        fillTheHotbarWithBread(companion);
        putInSlot(companion, A_BAG_SLOT, Items.IRON_AXE);

        helper.assertTrue(companion.hasToolType(AxeItem.class), "an empty hand can take the axe, so it counts as carried");
        helper.assertTrue(companion.trySwapToToolType(AxeItem.class), "the axe is taken from the bag");
        helper.assertValueEqual(inHand(companion), Items.IRON_AXE, "the hand");
        helper.assertValueEqual(inSlot(companion, A_BAG_SLOT), Items.AIR, "the bag slot the axe came from");
        assertTheHotbarIsStillAllBread(helper, companion);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aToolOnTheHotbarIsUsedBeforeABetterOneInTheBag(GameTestHelper helper) {
        CompanionEntity companion = aCompanionWithAnEmptyHand(helper);
        putInSlot(companion, A_HOTBAR_SLOT_FURTHER_ALONG, Items.WOODEN_AXE);
        putInSlot(companion, A_BAG_SLOT, Items.DIAMOND_AXE);

        helper.assertTrue(companion.trySwapToToolType(AxeItem.class), "an axe is taken in hand");
        helper.assertValueEqual(inHand(companion), Items.WOODEN_AXE, "the hand");
        helper.assertValueEqual(inSlot(companion, A_BAG_SLOT), Items.DIAMOND_AXE, "the bag slot of the diamond axe");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void theStrongestOfSeveralPickaxesInTheBagIsTaken(GameTestHelper helper) {
        CompanionEntity companion = aCompanionWithAnEmptyHand(helper);
        putInSlot(companion, A_BAG_SLOT, Items.STONE_PICKAXE);
        putInSlot(companion, A_SECOND_BAG_SLOT, Items.DIAMOND_PICKAXE);
        putInSlot(companion, A_THIRD_BAG_SLOT, Items.IRON_PICKAXE);

        helper.assertTrue(companion.trySwapToToolType(PickaxeItem.class), "a pickaxe is taken from the bag");
        helper.assertValueEqual(inHand(companion), Items.DIAMOND_PICKAXE, "the hand");
        helper.assertValueEqual(inSlot(companion, A_BAG_SLOT), Items.STONE_PICKAXE, "the bag slot of the stone pickaxe");
        helper.assertValueEqual(inSlot(companion, A_SECOND_BAG_SLOT), Items.AIR, "the bag slot the diamond pickaxe came from");
        helper.assertValueEqual(inSlot(companion, A_THIRD_BAG_SLOT), Items.IRON_PICKAXE, "the bag slot of the iron pickaxe");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aPickaxeThatCanHarvestTheBlockReplacesAWeakerOneInHand(GameTestHelper helper) {
        BlockState diamondOre = Blocks.DIAMOND_ORE.defaultBlockState();
        CompanionEntity withOneInTheBag = aCompanionHolding(helper, Items.STONE_PICKAXE);
        putInSlot(withOneInTheBag, A_BAG_SLOT, Items.IRON_PICKAXE);
        CompanionEntity withOneOnTheHotbar = aCompanionHolding(helper, Items.STONE_PICKAXE);
        putInSlot(withOneOnTheHotbar, A_HOTBAR_SLOT_FURTHER_ALONG, Items.IRON_PICKAXE);

        helper.assertTrue(withOneInTheBag.hasToolForDrops(PickaxeItem.class, diamondOre), "the iron pickaxe in the bag can harvest diamond ore");
        helper.assertTrue(withOneInTheBag.trySwapToToolForDrops(PickaxeItem.class, diamondOre), "a pickaxe is in hand");
        helper.assertValueEqual(inHand(withOneInTheBag), Items.IRON_PICKAXE, "the hand of the companion with an iron pickaxe in the bag");
        helper.assertValueEqual(inSlot(withOneInTheBag, FIRST_HOTBAR_SLOT), Items.STONE_PICKAXE, "the first free hotbar slot");
        helper.assertValueEqual(inSlot(withOneInTheBag, A_BAG_SLOT), Items.AIR, "the bag slot the iron pickaxe came from");

        helper.assertTrue(withOneOnTheHotbar.trySwapToToolForDrops(PickaxeItem.class, diamondOre), "a pickaxe is in hand");
        helper.assertValueEqual(inHand(withOneOnTheHotbar), Items.IRON_PICKAXE, "the hand of the companion with an iron pickaxe on the hotbar");
        helper.assertValueEqual(
                inSlot(withOneOnTheHotbar, A_HOTBAR_SLOT_FURTHER_ALONG), Items.STONE_PICKAXE, "the hotbar slot the iron pickaxe came from"
        );
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void whenNoPickaxeCarriedCanHarvestTheBlockTheOneInHandStays(GameTestHelper helper) {
        BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
        CompanionEntity companion = aCompanionHolding(helper, Items.STONE_PICKAXE);
        putInSlot(companion, A_BAG_SLOT, Items.WOODEN_PICKAXE);

        helper.assertFalse(companion.hasToolForDrops(PickaxeItem.class, obsidian), "neither pickaxe can harvest obsidian");
        helper.assertTrue(companion.trySwapToToolForDrops(PickaxeItem.class, obsidian), "a pickaxe is in hand all the same");
        helper.assertValueEqual(inHand(companion), Items.STONE_PICKAXE, "the hand");
        helper.assertValueEqual(inSlot(companion, A_BAG_SLOT), Items.WOODEN_PICKAXE, "the bag slot of the wooden pickaxe");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void withNoPickaxeAbleToHarvestTheBlockAnyPickaxeIsStillTakenInHand(GameTestHelper helper) {
        CompanionEntity companion = aCompanionWithAnEmptyHand(helper);
        putInSlot(companion, A_BAG_SLOT, Items.WOODEN_PICKAXE);

        helper.assertTrue(
                companion.trySwapToToolForDrops(PickaxeItem.class, Blocks.OBSIDIAN.defaultBlockState()), "the wooden pickaxe is better than an empty hand"
        );
        helper.assertValueEqual(inHand(companion), Items.WOODEN_PICKAXE, "the hand");
        helper.succeed();
    }

    private static Rig aMinerHoldingAPickaxe(GameTestHelper helper) {
        Rig rig = new Rig(helper, null);
        hold(rig.companion, Items.IRON_PICKAXE);
        return rig;
    }

    private static void startDiggingTheOneBlockOfASite(Rig rig, BlockPos marker, BlockPos face, Block block) {
        rig.smallSite(marker, 1, 1);
        rig.setStone(face, block);
        rig.standBeside(face);
        rig.helper.assertTrue(CompanionMiningController.isActive(rig.companion), "the miner takes the site");
        CompanionMiningController.tick(rig.companion);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aMinerDigsWoodAndDirtWithTheAxeAndShovelCarriedInTheBag(GameTestHelper helper) {
        Rig woodRig = aMinerHoldingAPickaxe(helper);
        putInSlot(woodRig.companion, A_BAG_SLOT, Items.IRON_AXE);
        BlockPos woodMarker = woodRig.at(1, 2, 1);
        woodRig.placeMarker(woodMarker);
        Rig dirtRig = aMinerHoldingAPickaxe(helper);
        putInSlot(dirtRig.companion, A_BAG_SLOT, Items.IRON_SHOVEL);
        BlockPos dirtMarker = dirtRig.at(5, 2, 1);
        dirtRig.placeMarker(dirtMarker);
        helper.runAfterDelay(1, () -> {
            startDiggingTheOneBlockOfASite(woodRig, woodMarker, woodRig.at(1, 2, 0), Blocks.OAK_PLANKS);
            startDiggingTheOneBlockOfASite(dirtRig, dirtMarker, dirtRig.at(5, 2, 0), Blocks.DIRT);

            helper.assertValueEqual(inHand(woodRig.companion), Items.IRON_AXE, "the hand of the miner at the planks");
            helper.assertValueEqual(
                    woodRig.state().breakRequiredTicks(), TICKS_FOR_A_PLANK_WITH_AN_IRON_AXE, "the dig time of a plank with the iron axe from the bag"
            );
            helper.assertValueEqual(inSlot(woodRig.companion, FIRST_HOTBAR_SLOT), Items.IRON_PICKAXE, "the hotbar slot the pickaxe moved to");
            helper.assertValueEqual(inHand(dirtRig.companion), Items.IRON_SHOVEL, "the hand of the miner at the dirt");
            helper.assertValueEqual(dirtRig.state().breakRequiredTicks(), DigTiming.MIN_TICKS, "the dig time of dirt with the iron shovel from the bag");
            helper.assertValueEqual(inSlot(dirtRig.companion, FIRST_HOTBAR_SLOT), Items.IRON_PICKAXE, "the hotbar slot the pickaxe moved to");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aMinerSwapsAWeakPickaxeForOneInTheBagThatCanHarvestTheBlock(GameTestHelper helper) {
        Rig rig = new Rig(helper, null);
        hold(rig.companion, Items.WOODEN_PICKAXE);
        putInSlot(rig.companion, A_BAG_SLOT, Items.IRON_PICKAXE);
        BlockPos marker = rig.at(1, 2, 1);
        rig.placeMarker(marker);
        helper.runAfterDelay(1, () -> {
            startDiggingTheOneBlockOfASite(rig, marker, rig.at(1, 2, 0), Blocks.IRON_ORE);

            helper.assertValueEqual(inHand(rig.companion), Items.IRON_PICKAXE, "the hand of the miner at the iron ore");
            helper.assertValueEqual(
                    rig.state().breakRequiredTicks(), TICKS_FOR_IRON_ORE_WITH_AN_IRON_PICKAXE, "the dig time of iron ore with the iron pickaxe from the bag"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aTrappedCompanionDigsWoodWithTheAxeFromTheBagAndAtAPlayersPaceWithoutOne(GameTestHelper helper) {
        Rig withAnAxe = aMinerHoldingAPickaxe(helper);
        putInSlot(withAnAxe.companion, A_BAG_SLOT, Items.IRON_AXE);
        Rig withoutAnAxe = aMinerHoldingAPickaxe(helper);
        BlockPos planks = withAnAxe.at(1, 2, 0);
        withAnAxe.setStone(planks, Blocks.OAK_PLANKS);

        helper.assertValueEqual(
                CompanionMiningController.ticksToDigForRescue(withAnAxe.companion, helper.getLevel(), planks), TICKS_FOR_A_PLANK_WITH_AN_IRON_AXE,
                "the rescue dig time of a plank with the iron axe from the bag"
        );
        helper.assertValueEqual(inHand(withAnAxe.companion), Items.IRON_AXE, "the hand of the trapped companion with an axe in the bag");
        helper.assertValueEqual(
                CompanionMiningController.ticksToDigForRescue(withoutAnAxe.companion, helper.getLevel(), planks), TICKS_FOR_A_PLANK_WITH_A_PICKAXE,
                "the rescue dig time of a plank with a pickaxe, three seconds as for a player"
        );
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aBlockThatNeedsNoToolTakesAPlayersTimeWithoutTheRightTool(GameTestHelper helper) {
        Rig woodRig = aMinerHoldingAPickaxe(helper);
        BlockPos woodMarker = woodRig.at(1, 2, 1);
        woodRig.placeMarker(woodMarker);
        Rig dirtRig = aMinerHoldingAPickaxe(helper);
        BlockPos dirtMarker = dirtRig.at(5, 2, 1);
        dirtRig.placeMarker(dirtMarker);
        helper.runAfterDelay(1, () -> {
            startDiggingTheOneBlockOfASite(woodRig, woodMarker, woodRig.at(1, 2, 0), Blocks.OAK_PLANKS);
            startDiggingTheOneBlockOfASite(dirtRig, dirtMarker, dirtRig.at(5, 2, 0), Blocks.DIRT);

            helper.assertValueEqual(inHand(woodRig.companion), Items.IRON_PICKAXE, "the hand of the miner with no axe");
            helper.assertValueEqual(
                    woodRig.state().breakRequiredTicks(), TICKS_FOR_A_PLANK_WITH_A_PICKAXE, "the dig time of a plank with a pickaxe, three seconds as for a player"
            );
            helper.assertValueEqual(
                    dirtRig.state().breakRequiredTicks(), TICKS_FOR_DIRT_WITH_A_PICKAXE, "the dig time of dirt with a pickaxe, as for a player"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void aBlockThatNeedsItsOwnToolIsStillDugSlowlyWithoutIt(GameTestHelper helper) {
        Rig rig = aMinerHoldingAPickaxe(helper);
        BlockPos marker = rig.at(1, 2, 1);
        rig.placeMarker(marker);
        helper.runAfterDelay(1, () -> {
            startDiggingTheOneBlockOfASite(rig, marker, rig.at(1, 2, 0), Blocks.COBWEB);

            helper.assertValueEqual(
                    rig.state().breakRequiredTicks(), TICKS_FOR_A_COBWEB_WITH_A_PICKAXE, "the dig time of a cobweb with a pickaxe, which keeps the wrong-tool penalty"
            );
            helper.succeed();
        });
    }
}
