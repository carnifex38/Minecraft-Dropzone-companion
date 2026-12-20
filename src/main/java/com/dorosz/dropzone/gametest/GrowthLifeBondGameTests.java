package com.dorosz.dropzone.gametest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.growth.GrowthCeremony;
import com.dorosz.dropzone.growth.GrowthService;
import com.dorosz.dropzone.growth.ModGrowthItems;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.network.ChooseGrowthPerkPayload;
import com.dorosz.dropzone.growth.network.GrowthRequests;
import com.dorosz.dropzone.growth.network.GrowthStatePayload;
import com.dorosz.dropzone.growth.network.ResetGrowthPayload;
import com.dorosz.dropzone.growth.state.GrowthKeepsake;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.growth.view.GrowthTreeView;
import com.dorosz.dropzone.social.PersonalityDefinition;
import com.dorosz.dropzone.social.PersonalityRegistry;
import com.dorosz.dropzone.social.RelationshipData;
import com.dorosz.dropzone.social.RelationshipTier;
import com.dorosz.dropzone.social.conversation.AdventureEvent;
import com.dorosz.dropzone.social.conversation.ConversationBook;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class GrowthLifeBondGameTests {
    private static final String[] VOW_SWORN = {"heart/0/cheerful", "heart/1/comfort", "heart/2/rally", "heart/3/endurance"};
    private static final String HEART = "heart";
    private static final int LIFE_BOND_TIER = 4;
    private static final int SPOUSE = 0;
    private static final int SWORN_FRIEND = 1;

    private GrowthLifeBondGameTests() {}

    private static CompanionEntity vowSworn(GameTestHelper helper, ServerPlayer owner, int x) {
        CompanionEntity companion = GrowthEffectGameTests.fighter(helper, owner, x, VOW_SWORN);
        companion.setNoAi(true);
        helper.getLevel().addFreshEntity(companion);
        return companion;
    }

    private static ChooseGrowthPerkPayload offer(CompanionEntity companion, int option) {
        return new ChooseGrowthPerkPayload(companion.getId(), HEART, LIFE_BOND_TIER, 0, option);
    }

    private static ItemStack ring() {
        return new ItemStack(ModGrowthItems.PROMISE_RING.get());
    }

    private static ItemStack charm() {
        return new ItemStack(ModGrowthItems.OATH_CHARM.get());
    }

    private static int count(Inventory inventory, Item item) {
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(item)) {
                total += inventory.getItem(slot).getCount();
            }
        }
        return total;
    }

    private static List<ItemEntity> droppedRings(GameTestHelper helper, CompanionEntity companion) {
        return helper.getLevel().getEntitiesOfClass(
                ItemEntity.class, companion.getBoundingBox().inflate(3.0D), entity -> entity.getItem().is(ModGrowthItems.PROMISE_RING.get()));
    }

    private static CompanionEntity blankCompanion(GameTestHelper helper) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion creation failed");
        companion.setUUID(UUID.randomUUID());
        return companion;
    }

    private static void sweep(CompanionEntity... companions) {
        for (CompanionEntity companion : companions) {
            companion.discard();
        }
    }

    @GameTest(template = "empty")
    public static void aHeartTierOpensAtItsBondTierAndNotBefore(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = GrowthEffectGameTests.fighter(helper, owner, 2);
        companion.setNoAi(true);
        helper.getLevel().addFreshEntity(companion);
        try {
            ChooseGrowthPerkPayload friendTier = new ChooseGrowthPerkPayload(companion.getId(), HEART, 0, 0, 0);
            companion.setRelationship(owner.getUUID(), RelationshipData.EMPTY.withPoints(149));
            GrowthRequests.Outcome early = GrowthRequests.choose(owner, friendTier);
            helper.assertValueEqual(early.pick(), Optional.of(GrowthPicks.Result.TIER_LOCKED), "the Friend tier one point short");
            helper.assertTrue(companion.growth().pickAt(HEART, 0).isEmpty(), "no pick before the bond tier");

            companion.setRelationship(owner.getUUID(), RelationshipData.EMPTY.withPoints(150));
            helper.assertTrue(GrowthRequests.choose(owner, friendTier).accepted(), "the Friend tier at 150 points");
            helper.assertValueEqual(companion.growth().pickAt(HEART, 0), Optional.of("dropzone:cheerful"), "the stored Heart pick");
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theLifeBondTierStaysHiddenAndRefusedUntilAVowIsSworn(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = GrowthEffectGameTests.fighter(helper, owner, 2, "heart/0/cheerful", "heart/1/comfort", "heart/2/rally");
        companion.setNoAi(true);
        helper.getLevel().addFreshEntity(companion);
        owner.getInventory().add(ring());
        try {
            GrowthDefinitions definitions = GrowthRegistry.definitions();
            TreeDefinition tree = definitions.defaultTree().orElseThrow();
            GrowthPicks.Standing standing = GrowthService.standing(companion, owner.getUUID(), definitions);
            GrowthTreeView before = GrowthTreeView.build(true, tree, companion.growth(), standing, definitions::isPerkUsable);
            helper.assertValueEqual(tierState(before, LIFE_BOND_TIER), GrowthTreeView.TierState.HIDDEN, "the secret tier before the Vow");
            helper.assertValueEqual(tierState(before, 3), GrowthTreeView.TierState.WAITING, "the Vow tier");

            GrowthRequests.Outcome refused = GrowthRequests.choose(owner, offer(companion, SPOUSE));
            helper.assertValueEqual(refused.pick(), Optional.of(GrowthPicks.Result.PREVIOUS_TIER_UNPICKED), "the offer before the Vow");
            helper.assertValueEqual(count(owner.getInventory(), ModGrowthItems.PROMISE_RING.get()), 1, "the ring must stay in the inventory");
            helper.assertTrue(companion.keepsake().isEmpty(), "no keepsake before the Vow");

            companion.growth().recordPick(HEART, 3, "dropzone:endurance");
            GrowthTreeView after = GrowthTreeView.build(true, tree, companion.growth(), standing, definitions::isPerkUsable);
            helper.assertValueEqual(tierState(after, LIFE_BOND_TIER), GrowthTreeView.TierState.WAITING, "the secret tier after the Vow");
            helper.assertValueEqual(after.picksWaiting(), before.picksWaiting() - 1, "picking the Vow takes one waiting pick off the badge and the secret tier adds none");
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    private static GrowthTreeView.TierState tierState(GrowthTreeView view, int tierIndex) {
        return view.tracks().stream()
                .filter(track -> track.id().equals(HEART))
                .flatMap(track -> track.tiers().stream())
                .filter(tier -> tier.index() == tierIndex)
                .findFirst()
                .orElseThrow()
                .state();
    }

    @GameTest(template = "empty")
    public static void offeringTheRingMovesExactlyOneItemIntoTheKeepsake(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        owner.getInventory().add(ring());
        owner.getInventory().add(ring());
        owner.getInventory().add(new ItemStack(Items.GOLD_INGOT, 3));
        owner.getInventory().add(new ItemStack(Items.HEART_OF_THE_SEA));
        owner.getInventory().add(charm());
        try {
            GrowthRequests.Outcome outcome = GrowthRequests.choose(owner, offer(companion, SPOUSE));
            helper.assertTrue(outcome.accepted(), "the offer should be accepted, got " + outcome);
            helper.assertValueEqual(companion.growth().pickAt(HEART, LIFE_BOND_TIER), Optional.of("dropzone:spouse"), "the stored pick");
            helper.assertValueEqual(count(owner.getInventory(), ModGrowthItems.PROMISE_RING.get()), 1, "rings left with the owner");
            helper.assertValueEqual(count(owner.getInventory(), Items.GOLD_INGOT), 3, "gold ingots must be untouched");
            helper.assertValueEqual(count(owner.getInventory(), Items.HEART_OF_THE_SEA), 1, "the raw heart must be untouched");
            helper.assertValueEqual(count(owner.getInventory(), ModGrowthItems.OATH_CHARM.get()), 1, "the charm must be untouched");
            helper.assertTrue(companion.keepsake().stack().is(ModGrowthItems.PROMISE_RING.get()), "the companion holds the ring");
            helper.assertValueEqual(companion.keepsake().stack().getCount(), 1, "exactly one item is kept");
            helper.assertValueEqual(companion.keepsake().trackId(), HEART, "the track the keepsake backs");
            helper.assertValueEqual(companion.keepsake().tierIndex(), LIFE_BOND_TIER, "the tier the keepsake backs");

            GrowthRequests.Outcome again = GrowthRequests.choose(owner, offer(companion, SPOUSE));
            helper.assertValueEqual(again.pick(), Optional.of(GrowthPicks.Result.ALREADY_PICKED), "a second offer to the same tier");
            helper.assertValueEqual(count(owner.getInventory(), ModGrowthItems.PROMISE_RING.get()), 1, "a refused offer must not take another ring");
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theOathCharmAnswersOnlyTheSwornFriendOption(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        owner.getInventory().add(ring());
        try {
            GrowthRequests.Outcome wrongItem = GrowthRequests.choose(owner, offer(companion, SWORN_FRIEND));
            helper.assertValueEqual(wrongItem.status(), GrowthRequests.Status.MISSING_ITEM, "the ring for the Sworn Friend option");
            helper.assertTrue(companion.growth().pickAt(HEART, LIFE_BOND_TIER).isEmpty(), "no pick for the wrong item");
            helper.assertValueEqual(count(owner.getInventory(), ModGrowthItems.PROMISE_RING.get()), 1, "the ring stays");

            owner.getInventory().add(charm());
            helper.assertTrue(GrowthRequests.choose(owner, offer(companion, SWORN_FRIEND)).accepted(), "the charm for the Sworn Friend option");
            helper.assertValueEqual(companion.growth().pickAt(HEART, LIFE_BOND_TIER), Optional.of("dropzone:sworn_friend"), "the stored pick");
            helper.assertTrue(companion.keepsake().stack().is(ModGrowthItems.OATH_CHARM.get()), "the companion holds the charm");
            helper.assertValueEqual(count(owner.getInventory(), ModGrowthItems.PROMISE_RING.get()), 1, "the ring is still the owner's");
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anItemWithoutTheTagIsIgnored(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        owner.getInventory().add(new ItemStack(Items.HEART_OF_THE_SEA));
        owner.getInventory().add(new ItemStack(Items.GOLD_INGOT));
        owner.getInventory().add(new ItemStack(Items.DIAMOND));
        owner.getInventory().add(new ItemStack(Items.ECHO_SHARD));
        owner.getInventory().add(new ItemStack(Items.AMETHYST_SHARD));
        try {
            for (int option : new int[] {SPOUSE, SWORN_FRIEND}) {
                GrowthRequests.Outcome outcome = GrowthRequests.choose(owner, offer(companion, option));
                helper.assertValueEqual(outcome.status(), GrowthRequests.Status.MISSING_ITEM, "raw materials for option " + option);
            }
            helper.assertTrue(companion.growth().pickAt(HEART, LIFE_BOND_TIER).isEmpty(), "no pick for raw materials");
            helper.assertTrue(companion.keepsake().isEmpty(), "no keepsake for raw materials");
            helper.assertValueEqual(count(owner.getInventory(), Items.HEART_OF_THE_SEA), 1, "the heart of the sea stays");
            helper.assertValueEqual(count(owner.getInventory(), Items.ECHO_SHARD), 1, "the echo shard stays");
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aStrangerCannotOfferAKeepsakeToSomeoneElsesCompanion(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        ServerPlayer stranger = GrowthEffectGameTests.owner(helper, 6);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        stranger.getInventory().add(ring());
        try {
            GrowthRequests.Outcome outcome = GrowthRequests.choose(stranger, offer(companion, SPOUSE));
            helper.assertValueEqual(outcome.status(), GrowthRequests.Status.NOT_OWNER, "a stranger's offer");
            helper.assertValueEqual(count(stranger.getInventory(), ModGrowthItems.PROMISE_RING.get()), 1, "the stranger keeps the ring");
            helper.assertTrue(companion.keepsake().isEmpty(), "no keepsake from a stranger");
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void resetDropsTheKeepsakeClearsEveryPickAndKeepsCombatXp(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        companion.growth().recordPick("combat", 0, "dropzone:tough");
        owner.getInventory().add(ring());
        try {
            helper.assertTrue(GrowthRequests.choose(owner, offer(companion, SPOUSE)).accepted(), "the offer");
            int xpBefore = companion.growth().combatXp();

            GrowthRequests.Outcome reset = GrowthRequests.reset(owner, new ResetGrowthPayload(companion.getId()));
            helper.assertTrue(reset.accepted(), "the reset");
            helper.assertValueEqual(companion.growth().pickCount(), 0, "picks after the reset");
            helper.assertValueEqual(companion.growth().combatXp(), xpBefore, "Combat XP after the reset");
            helper.assertTrue(companion.keepsake().isEmpty(), "the companion no longer holds the keepsake");
            List<ItemEntity> dropped = droppedRings(helper, companion);
            helper.assertValueEqual(dropped.size(), 1, "rings on the ground at the companion's feet");
            helper.assertTrue(GrowthKeepsake.isDropped(dropped.get(0)), "the drop must carry the keepsake marker");
            helper.assertValueEqual(dropped.get(0).getItem().getCount(), 1, "one ring dropped");
        } finally {
            sweep(companion);
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16.0D)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void releaseDropsTheKeepsakeAndClearsOnlyTheLifeBondPick(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        companion.growth().recordPick("combat", 0, "dropzone:tough");
        owner.getInventory().add(ring());
        try {
            helper.assertTrue(GrowthRequests.choose(owner, offer(companion, SPOUSE)).accepted(), "the offer");
            int xpBefore = companion.growth().combatXp();

            companion.release();
            helper.assertTrue(companion.growth().pickAt(HEART, LIFE_BOND_TIER).isEmpty(), "the Life bond pick after release");
            helper.assertValueEqual(companion.growth().pickAt(HEART, 3), Optional.of("dropzone:endurance"), "the Vow pick survives release");
            helper.assertValueEqual(companion.growth().pickAt("combat", 0), Optional.of("dropzone:tough"), "Combat picks survive release");
            helper.assertValueEqual(companion.growth().combatXp(), xpBefore, "Combat XP survives release");
            helper.assertTrue(companion.keepsake().isEmpty(), "the companion no longer holds the keepsake");
            helper.assertValueEqual(droppedRings(helper, companion).size(), 1, "rings on the ground after release");
        } finally {
            sweep(companion);
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16.0D)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void releaseClearsALifeBondPickEvenWhenNoKeepsakeIsHeld(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        try {
            helper.assertValueEqual(GrowthService.pick(companion, owner.getUUID(), new GrowthPicks.Request(HEART, LIFE_BOND_TIER, 0, SPOUSE)), GrowthPicks.Result.OK, "the debug pick");
            helper.assertTrue(companion.keepsake().isEmpty(), "the debug pick holds no keepsake");

            companion.release();
            helper.assertTrue(companion.growth().pickAt(HEART, LIFE_BOND_TIER).isEmpty(), "release must clear the Life bond pick by the tree's offers");
            helper.assertValueEqual(companion.growth().pickAt(HEART, 3), Optional.of("dropzone:endurance"), "the Vow pick stays");
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aDeathTheRecoveryListenerHandlesLeavesTheKeepsakeOnTheCompanion(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 10);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        owner.getInventory().add(ring());
        try {
            helper.assertTrue(GrowthRequests.choose(owner, offer(companion, SPOUSE)).accepted(), "the offer");
            companion.setNoAi(false);
            BlockPos home = helper.absolutePos(new BlockPos(8, 2, 8));
            companion.setHomePos(home, helper.getLevel().dimension());

            Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(zombie != null, "zombie creation failed");
            zombie.setPos(companion.getX() + 1.0, companion.getY(), companion.getZ());
            helper.getLevel().addFreshEntity(zombie);
            companion.hurt(companion.damageSources().mobAttack(zombie), companion.getMaxHealth() + 100.0F);

            helper.assertTrue(companion.isAlive(), "death recovery should have kept the companion alive");
            helper.assertTrue(companion.keepsake().stack().is(ModGrowthItems.PROMISE_RING.get()), "the ring stays with the companion");
            helper.assertValueEqual(companion.growth().pickAt(HEART, LIFE_BOND_TIER), Optional.of("dropzone:spouse"), "the Life bond pick stays");
            helper.assertValueEqual(droppedRings(helper, companion).size(), 0, "death must not drop the keepsake");
            zombie.discard();
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aDroppedKeepsakeCanBeOfferedAgain(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        owner.getInventory().add(ring());
        try {
            helper.assertTrue(GrowthRequests.choose(owner, offer(companion, SPOUSE)).accepted(), "the first offer");
            helper.assertTrue(GrowthRequests.reset(owner, new ResetGrowthPayload(companion.getId())).accepted(), "the reset");
            helper.assertValueEqual(count(owner.getInventory(), ModGrowthItems.PROMISE_RING.get()), 0, "the owner holds no ring after the offer");

            List<ItemEntity> dropped = droppedRings(helper, companion);
            helper.assertValueEqual(dropped.size(), 1, "the dropped ring");
            owner.getInventory().add(dropped.get(0).getItem().copy());
            dropped.get(0).discard();
            for (String pick : VOW_SWORN) {
                String[] parts = pick.split("/");
                companion.growth().recordPick(parts[0], Integer.parseInt(parts[1]), "dropzone:" + parts[2]);
            }

            helper.assertTrue(GrowthRequests.choose(owner, offer(companion, SPOUSE)).accepted(), "offering the recovered ring again");
            helper.assertTrue(companion.keepsake().stack().is(ModGrowthItems.PROMISE_RING.get()), "the companion holds it once more");
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionNeverPicksUpItsOwnDroppedKeepsake(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        owner.getInventory().add(ring());
        try {
            helper.assertTrue(GrowthRequests.choose(owner, offer(companion, SPOUSE)).accepted(), "the offer");
            GrowthService.resetPicks(companion);
            ItemEntity ring = droppedRings(helper, companion).get(0);

            companion.pickUpItem(ring);
            helper.assertFalse(ring.isRemoved(), "the dropped ring must stay on the ground");
            helper.assertValueEqual(ring.getItem().getCount(), 1, "the ring stack is untouched");

            ItemEntity ordinary = new ItemEntity(helper.getLevel(), companion.getX(), companion.getY(), companion.getZ(), new ItemStack(Items.GOLD_INGOT));
            helper.getLevel().addFreshEntity(ordinary);
            companion.pickUpItem(ordinary);
            helper.assertTrue(ordinary.isRemoved() || ordinary.getItem().isEmpty(), "an ordinary drop is still collected, so the guard is specific");
            ordinary.discard();
            ring.discard();
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void twoCompanionsOfOnePlayerCanBothSwearTheSameVow(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 10);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 8);
        CompanionEntity first = vowSworn(helper, owner, 2);
        CompanionEntity second = vowSworn(helper, owner, 4);
        owner.getInventory().add(ring());
        owner.getInventory().add(ring());
        try {
            helper.assertTrue(GrowthRequests.choose(owner, offer(first, SPOUSE)).accepted(), "the first Spouse");
            helper.assertTrue(GrowthRequests.choose(owner, offer(second, SPOUSE)).accepted(), "the second Spouse");
            helper.assertValueEqual(first.growth().pickAt(HEART, LIFE_BOND_TIER), Optional.of("dropzone:spouse"), "the first companion's pick");
            helper.assertValueEqual(second.growth().pickAt(HEART, LIFE_BOND_TIER), Optional.of("dropzone:spouse"), "the second companion's pick");
            helper.assertValueEqual(count(owner.getInventory(), ModGrowthItems.PROMISE_RING.get()), 0, "both rings are given");
        } finally {
            sweep(first, second);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theKeepsakeSurvivesTheEntitySaveAndTheDimensionRestore(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        owner.getInventory().add(charm());
        try {
            helper.assertTrue(GrowthRequests.choose(owner, offer(companion, SWORN_FRIEND)).accepted(), "the offer");
            CompoundTag tag = companion.saveWithoutId(new CompoundTag());

            CompanionEntity loaded = blankCompanion(helper);
            loaded.load(tag);
            helper.assertTrue(ItemStack.matches(loaded.keepsake().stack(), companion.keepsake().stack()), "the keepsake after a save and load");
            helper.assertValueEqual(loaded.keepsake().trackId(), HEART, "the backed track after a save and load");
            helper.assertValueEqual(loaded.keepsake().tierIndex(), LIFE_BOND_TIER, "the backed tier after a save and load");
            helper.assertValueEqual(loaded.saveWithoutId(new CompoundTag()).getCompound("Growth"), tag.getCompound("Growth"), "a second save writes the same Growth tag");

            CompanionEntity arrived = blankCompanion(helper);
            arrived.restoreFrom(companion);
            helper.assertTrue(arrived.keepsake().stack().is(ModGrowthItems.OATH_CHARM.get()), "the keepsake after the dimension restore");
            helper.assertValueEqual(arrived.growth().pickAt(HEART, LIFE_BOND_TIER), Optional.of("dropzone:sworn_friend"), "the pick after the dimension restore");
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionWithNoKeepsakeWritesNoKeepsakeTag(GameTestHelper helper) {
        CompanionEntity companion = blankCompanion(helper);
        companion.growth().setCombatXp(40);
        CompoundTag growth = companion.saveWithoutId(new CompoundTag()).getCompound("Growth");
        helper.assertFalse(growth.contains("Keepsake"), "a companion holding nothing must not write a Keepsake tag");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theStatePayloadNamesTheKeepsakeAndEmptiesAfterAReset(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        owner.getInventory().add(ring());
        try {
            helper.assertValueEqual(GrowthRequests.stateOf(companion, owner.getUUID()).keepsakeItem(), "", "the item before an offer");
            helper.assertTrue(GrowthRequests.choose(owner, offer(companion, SPOUSE)).accepted(), "the offer");
            GrowthStatePayload state = GrowthRequests.stateOf(companion, owner.getUUID());
            helper.assertValueEqual(state.keepsakeItem(), "dropzone:promise_ring", "the item after an offer");

            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            GrowthStatePayload.STREAM_CODEC.encode(buffer, state);
            helper.assertValueEqual(GrowthStatePayload.STREAM_CODEC.decode(buffer), state, "the state after a codec round trip");

            GrowthService.resetPicks(companion);
            helper.assertValueEqual(GrowthRequests.stateOf(companion, owner.getUUID()).keepsakeItem(), "", "the item after a reset");
        } finally {
            sweep(companion);
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16.0D)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theOfferHasACeremonyInThePersonalitysVoiceAndTheVowIsRemembered(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 10);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 8);
        CompanionEntity vower = vowSworn(helper, owner, 2);
        CompanionEntity witness = vowSworn(helper, owner, 4);
        vower.setPersonalityId("dropzone:knight");
        owner.getInventory().add(ring());
        try {
            helper.assertTrue(GrowthRequests.choose(owner, offer(vower, SPOUSE)).accepted(), "the offer");

            var told = ConversationBook.adventuresOf(owner.getUUID()).bestFor(witness.getUUID(), UUID.randomUUID(), helper.getLevel().getGameTime());
            helper.assertTrue(told.isPresent(), "a witness should remember the vow");
            helper.assertTrue(told.get().kind() == AdventureEvent.Kind.VOW, "the remembered event is a vow");
            helper.assertValueEqual(told.get().subject(), vower.getName().getString(), "the vow's subject");
            helper.assertValueEqual(told.get().subjectCompanion(), Optional.of(vower.getUUID()), "the vow's companion");

            PersonalityDefinition knight = vower.resolvePersonality().orElseThrow();
            Optional<String> line = GrowthCeremony.perform(owner, vower, "dropzone:spouse");
            helper.assertTrue(line.isPresent(), "the knight should speak at the ceremony");
            helper.assertTrue(
                    knight.linesFor("event.growth_vow_spouse", RelationshipTier.BONDED).contains(line.get()),
                    "the line must come from the knight's own spouse pool");
            Optional<String> friendLine = GrowthCeremony.perform(owner, vower, "dropzone:sworn_friend");
            helper.assertTrue(
                    friendLine.isPresent() && knight.linesFor("event.growth_vow_sworn_friend", RelationshipTier.BONDED).contains(friendLine.get()),
                    "the sworn friend vow has its own pool");
        } finally {
            ConversationBook.clear(owner.getUUID());
            sweep(vower, witness);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyPersonalityHasBothVowLinesForEveryBondTier(GameTestHelper helper) {
        helper.assertFalse(PersonalityRegistry.all().isEmpty(), "personalities should be loaded");
        for (var entry : PersonalityRegistry.all().entrySet()) {
            for (String trigger : List.of("event.growth_vow_spouse", "event.growth_vow_sworn_friend")) {
                for (RelationshipTier tier : RelationshipTier.values()) {
                    helper.assertFalse(entry.getValue().linesFor(trigger, tier).isEmpty(), entry.getKey() + " is missing " + trigger + " for " + tier);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theTwoKeepsakesCraftFromTheirIngredientsInAnyOrder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertValueEqual(
                craft(level, new ItemStack(Items.HEART_OF_THE_SEA), new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.DIAMOND)),
                Optional.of(ModGrowthItems.PROMISE_RING.get()), "heart of the sea, gold ingot, diamond");
        helper.assertValueEqual(
                craft(level, new ItemStack(Items.DIAMOND), new ItemStack(Items.HEART_OF_THE_SEA), new ItemStack(Items.GOLD_INGOT)),
                Optional.of(ModGrowthItems.PROMISE_RING.get()), "the same ingredients in another order");
        helper.assertValueEqual(
                craft(level, new ItemStack(Items.ECHO_SHARD), new ItemStack(Items.AMETHYST_SHARD), new ItemStack(Items.GOLD_INGOT)),
                Optional.of(ModGrowthItems.OATH_CHARM.get()), "echo shard, amethyst shard, gold ingot");
        helper.assertValueEqual(
                craft(level, new ItemStack(Items.HEART_OF_THE_SEA), new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.AMETHYST_SHARD)),
                Optional.empty(), "a mixed set of ingredients");
        helper.succeed();
    }

    private static Optional<Item> craft(ServerLevel level, ItemStack... ingredients) {
        CraftingInput input = CraftingInput.of(3, 1, List.of(ingredients));
        Optional<RecipeHolder<CraftingRecipe>> recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        return recipe.map(holder -> holder.value().assemble(input, level.registryAccess()).getItem());
    }

    @GameTest(template = "empty")
    public static void rightClickingACompanionWithAKeepsakeLeavesItInTheHand(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = vowSworn(helper, owner, 2);
        owner.setItemInHand(InteractionHand.MAIN_HAND, ring());
        try {
            companion.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(owner.getItemInHand(InteractionHand.MAIN_HAND).is(ModGrowthItems.PROMISE_RING.get()), "the ring must stay in the hand");
            helper.assertValueEqual(owner.getItemInHand(InteractionHand.MAIN_HAND).getCount(), 1, "the ring is not consumed as a gift");
            helper.assertTrue(companion.keepsake().isEmpty(), "a right-click is not an offer");
        } finally {
            sweep(companion);
        }
        helper.succeed();
    }
}
