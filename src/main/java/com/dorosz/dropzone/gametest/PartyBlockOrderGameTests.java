package com.dorosz.dropzone.gametest;

import java.util.HashSet;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionFollowGoal;
import com.dorosz.dropzone.ai.mining.OreVein;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.homebase.PartyBlockOrderKind;
import com.dorosz.dropzone.homebase.PartyOrderKind;
import com.dorosz.dropzone.homebase.PartyOrders;
import com.dorosz.dropzone.network.PartyBlockOrderPayload;
import com.dorosz.dropzone.network.PartyOrderPayload;
import com.dorosz.dropzone.social.PersonalityDefinition;
import com.dorosz.dropzone.social.PersonalityRegistry;
import com.dorosz.dropzone.social.RelationshipTier;
import com.dorosz.dropzone.ai.formation.FormationResolver;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class PartyBlockOrderGameTests {
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState COAL = Blocks.COAL_ORE.defaultBlockState();
    private static final List<String> LINE_TRIGGERS = List.of(
            "chat.cmd_hold", "chat.cmd_attack", "chat.cmd_move", "chat.cmd_mine", "chat.cmd_mine_no_pickaxe");
    private static final Set<String> TRIGGERS_NAMING_THEIR_SUBJECT = Set.of("chat.cmd_attack", "chat.cmd_mine", "chat.cmd_mine_no_pickaxe");

    private static final int OWNER_WALKED_OFF_BLOCKS = 70;
    private static final int SECOND_ORDER_REACTION_TICKS = 8;

    private PartyBlockOrderGameTests() {}

    private static BlockPos abs(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

    private static void fill(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        ServerLevel level = helper.getLevel();
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    level.setBlock(abs(helper, x, y, z), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void moveOrderSendsACompanionToTheAimedSpotAndHoldsItThere(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity companion = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        BlockPos target = abs(helper, 12, 2, 12);

        PartyOrders.blockOrder(owner, PartyOrderGameTests.idsOf(companion), PartyBlockOrderKind.MOVE, target);

        helper.assertValueEqual(companion.getMode(), CompanionMode.STAY, "mode of a companion sent to a spot");
        helper.assertValueEqual(companion.getStayPost().orElse(null), target, "post of a companion sent to an open floor cell");
        helper.succeedWhen(() -> helper.assertTrue(companion.isAtStayPost(), "the companion must walk to the spot it was sent to"));
    }

    @GameTest(template = "empty")
    public static void moveOrderSpreadsSeveralCompanionsOverDistinctSpotsAroundTheTarget(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity first = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        CompanionEntity second = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.FOLLOW);
        CompanionEntity third = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 2, CompanionMode.FOLLOW);
        BlockPos target = abs(helper, 12, 2, 12);

        PartyOrders.blockOrder(owner, PartyOrderGameTests.idsOf(first, second, third), PartyBlockOrderKind.MOVE, target);

        Set<BlockPos> posts = new HashSet<>();
        for (CompanionEntity companion : List.of(first, second, third)) {
            helper.assertValueEqual(companion.getMode(), CompanionMode.STAY, "mode of a companion sent with the party");
            BlockPos post = companion.getStayPost().orElseThrow();
            helper.assertTrue(post.distSqr(target) <= 4.0D, "a spread post must stay within two blocks of the aimed spot, " + post + " is not");
            posts.add(post);
        }
        helper.assertValueEqual(posts.size(), 3, "number of distinct posts for three companions");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void moveOrderIsRefusedWhenNothingNearTheTargetCanBeStoodOn(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        BlockPos ownerSpot = abs(helper, 2, 2, 2);
        owner.setPos(ownerSpot.getX() + 0.5, ownerSpot.getY(), ownerSpot.getZ() + 0.5);
        CompanionEntity companion = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        fill(helper, 7, 0, 7, 17, 8, 17, STONE);

        PartyOrders.blockOrder(owner, PartyOrderGameTests.idsOf(companion), PartyBlockOrderKind.MOVE, abs(helper, 12, 3, 12));

        helper.assertValueEqual(companion.getMode(), CompanionMode.FOLLOW, "mode of a companion sent into solid rock");
        helper.assertTrue(companion.getStayPost().isEmpty(), "a companion sent into solid rock must not get a post");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aNewModeOrderEndsAnAttackOrderAndAMineOrderThatWereStillRunning(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity holder = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        CompanionEntity mover = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.FOLLOW);
        Cow cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "cow creation failed");
        BlockPos cowPos = abs(helper, 8, 2, 6);
        cow.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 0.5);
        cow.setNoAi(true);
        cow.setPersistenceRequired();
        helper.getLevel().addFreshEntity(cow);
        for (CompanionEntity companion : List.of(holder, mover)) {
            PartyOrders.attack(owner, PartyOrderGameTests.idsOf(companion), cow.getId());
            companion.mineOrder().issue(List.of(abs(helper, 9, 2, 9)), helper.getLevel().getGameTime() + 1000L);
            helper.assertTrue(companion.attackOrder().targetId().isPresent() && !companion.mineOrder().remaining().isEmpty(),
                    "test setup: both orders should be running");
        }

        PartyOrders.apply(owner, PartyOrderGameTests.idsOf(holder), PartyOrderKind.HOLD);
        PartyOrders.blockOrder(owner, PartyOrderGameTests.idsOf(mover), PartyBlockOrderKind.MOVE, abs(helper, 12, 2, 12));

        for (CompanionEntity companion : List.of(holder, mover)) {
            helper.assertTrue(companion.attackOrder().targetId().isEmpty(), "a hold or move order must end a running attack order");
            helper.assertTrue(companion.mineOrder().remaining().isEmpty(), "a hold or move order must end a running mine order");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void oreVeinFollowsDiagonalLinksAndSiblingOresAndStopsAtOtherBlocks(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos origin = abs(helper, 5, 3, 5);
        BlockPos diagonal = abs(helper, 6, 4, 6);
        BlockPos beside = abs(helper, 7, 4, 6);
        BlockPos deepslateSibling = abs(helper, 4, 3, 5);
        BlockPos otherOre = abs(helper, 5, 3, 6);
        BlockPos apart = abs(helper, 10, 3, 5);
        level.setBlockAndUpdate(origin, COAL);
        level.setBlockAndUpdate(diagonal, COAL);
        level.setBlockAndUpdate(beside, COAL);
        level.setBlockAndUpdate(deepslateSibling, Blocks.DEEPSLATE_COAL_ORE.defaultBlockState());
        level.setBlockAndUpdate(otherOre, Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(apart, COAL);

        List<BlockPos> vein = OreVein.collect(level, origin);

        helper.assertValueEqual(Set.copyOf(vein), Set.of(origin, diagonal, beside, deepslateSibling), "blocks of the vein");
        helper.assertValueEqual(vein.get(0), origin, "the aimed block must come first");
        helper.assertTrue(OreVein.collect(level, abs(helper, 1, 1, 1)).isEmpty(), "a block that is not an ore has no vein");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void oreVeinStopsAtTheBlockCap(GameTestHelper helper) {
        PartyOrderGameTests.ownerOnAFloor(helper);
        ServerLevel level = helper.getLevel();
        for (int x = 3; x <= 7; x++) {
            for (int y = 2; y <= 6; y++) {
                for (int z = 3; z <= 7; z++) {
                    level.setBlockAndUpdate(abs(helper, x, y, z), COAL);
                }
            }
        }

        List<BlockPos> vein = OreVein.collect(level, abs(helper, 5, 4, 5));

        helper.assertValueEqual(vein.size(), OreVein.MAX_BLOCKS, "size of a vein bigger than the cap");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void mineOrderIsRefusedForNonOresHoldersAndCompanionsWithoutAPickaxeStrongEnoughForTheOre(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity capable = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        CompanionEntity bareHanded = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.FOLLOW);
        CompanionEntity holding = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 2, CompanionMode.FOLLOW);
        CompanionEntity tooWeak = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 3, CompanionMode.FOLLOW);
        capable.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        holding.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        tooWeak.getInventory().setItem(0, new ItemStack(Items.WOODEN_PICKAXE));
        holding.setMode(CompanionMode.STAY);
        BlockPos diamond = abs(helper, 10, 2, 10);
        BlockPos plainStone = abs(helper, 11, 2, 10);
        helper.getLevel().setBlockAndUpdate(diamond, Blocks.DIAMOND_ORE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(plainStone, STONE);
        List<Integer> everyone = PartyOrderGameTests.idsOf(capable, bareHanded, holding, tooWeak);

        PartyOrders.blockOrder(owner, everyone, PartyBlockOrderKind.MINE, plainStone);
        helper.assertTrue(capable.mineOrder().remaining().isEmpty(), "a block that is not an ore must not become a mine order");

        PartyOrders.blockOrder(owner, everyone, PartyBlockOrderKind.MINE, diamond);
        helper.assertFalse(capable.mineOrder().remaining().isEmpty(), "a companion with a pickaxe that can break the ore must obey");
        helper.assertTrue(bareHanded.mineOrder().remaining().isEmpty(), "a companion without a pickaxe must refuse");
        helper.assertTrue(holding.mineOrder().remaining().isEmpty(), "a companion holding position must refuse");
        helper.assertTrue(tooWeak.mineOrder().remaining().isEmpty(), "a companion whose pickaxe cannot break the ore must refuse");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1500)
    public static void aMineOrderClearsTheWholeConnectedVeinWithTheMiningJobOffAndTheOreOnTheBlacklist(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        fill(helper, 0, -4, 0, 62, 14, 24, STONE);
        fill(helper, 2, 2, 10, 60, 4, 12, AIR);
        List<BlockPos> vein = List.of(
                abs(helper, 30, 2, 9), abs(helper, 30, 3, 9), abs(helper, 31, 3, 9),
                abs(helper, 31, 3, 8), abs(helper, 31, 3, 7), abs(helper, 32, 4, 9));
        BlockPos unconnected = abs(helper, 36, 3, 9);
        for (BlockPos pos : vein) {
            level.setBlock(pos, COAL, Block.UPDATE_CLIENTS);
        }
        level.setBlock(unconnected, COAL, Block.UPDATE_CLIENTS);

        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ownerSpot = abs(helper, 29, 2, 11);
        owner.setPos(ownerSpot.getX() + 0.5D, ownerSpot.getY(), ownerSpot.getZ() + 0.5D);
        owner.setOnGround(true);
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(level);
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        BlockPos start = abs(helper, 27, 2, 11);
        companion.setPos(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
        companion.setMode(CompanionMode.FOLLOW);
        ResourceLocation coalOreItem = BuiltInRegistries.ITEM.getKey(Items.COAL_ORE);
        companion.setWorkJobBlacklist(WorkJob.MINING, Set.of(coalOreItem));
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        level.addFreshEntity(companion);
        companion.setOnGround(true);
        helper.onEachTick(() -> FormationResolver.recordOwnerStep(owner));

        PartyOrders.blockOrder(owner, PartyOrderGameTests.idsOf(companion), PartyBlockOrderKind.MINE, vein.get(0));
        helper.assertValueEqual(companion.mineOrder().remaining().size(), vein.size(), "blocks the order took from the vein");

        helper.succeedWhen(() -> {
            long left = vein.stream().filter(pos -> level.getBlockState(pos).is(Blocks.COAL_ORE)).count();
            helper.assertTrue(left == 0L, left + " of " + vein.size() + " ore blocks of the ordered vein were left standing");
            helper.assertTrue(level.getBlockState(unconnected).is(Blocks.COAL_ORE), "an ore block that is not part of the vein must be left alone");
            helper.assertTrue(companion.mineOrder().remaining().isEmpty(), "a finished vein must leave no order behind");
        });
    }

    private static CompanionEntity corridorCompanion(GameTestHelper helper, ServerPlayer owner, BlockPos at, ItemStack tool) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        companion.setPos(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D);
        companion.setMode(CompanionMode.FOLLOW);
        companion.getInventory().setItem(0, tool);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static ServerPlayer ownerAt(GameTestHelper helper, BlockPos spot) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        owner.setPos(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
        owner.setOnGround(true);
        return owner;
    }

    @GameTest(template = "empty")
    public static void anOrderedErrandSuspendsTheTetherAndTheFollowGoalUntilItEnds(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity companion = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        companion.setPos(Vec3.atBottomCenterOf(abs(helper, 48, 2, 3)));
        CompanionFollowGoal follow = new CompanionFollowGoal(companion, 1.0D, 3.0F, 1.5F);
        long now = helper.getLevel().getGameTime();
        BlockPos oreBlock = abs(helper, 48, 2, 4);

        helper.assertTrue(companion.shouldTryTeleportToOwner(), "test setup: a companion 40 blocks from its owner is beyond the tether");
        helper.assertTrue(follow.canUse(), "test setup: the follow goal must want to walk a far companion back");
        helper.assertFalse(companion.isOnOrderedErrand(), "no order, no errand");

        companion.attackOrder().issue(UUID.randomUUID(), now + 1000L);
        helper.assertTrue(companion.isOnOrderedErrand(), "a running attack order is an errand");
        helper.assertFalse(companion.shouldTryTeleportToOwner(), "the tether must not teleport a companion on an attack order");
        helper.assertFalse(follow.canUse(), "the follow goal must not start for a companion on an attack order");
        helper.assertFalse(follow.canContinueToUse(), "the follow goal must let go of a companion that is given an attack order");
        companion.attackOrder().clear();
        helper.assertTrue(companion.shouldTryTeleportToOwner() && follow.canUse(), "the tether must apply again once the attack order is over");

        companion.mineOrder().issue(List.of(oreBlock), now + 1000L);
        helper.assertFalse(companion.isOnOrderedErrand(), "a mine order without a pickaxe is not an errand the companion can carry out");
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(companion.isOnOrderedErrand(), "a running mine order with a pickaxe is an errand");
        helper.assertFalse(companion.shouldTryTeleportToOwner(), "the tether must not teleport a companion on a mine order");
        helper.assertFalse(follow.canUse(), "the follow goal must not start for a companion on a mine order");
        companion.mineOrder().finish(oreBlock);
        helper.assertTrue(companion.shouldTryTeleportToOwner() && follow.canUse(), "the tether must apply again once the vein is finished");

        companion.mineOrder().issue(List.of(oreBlock), now);
        helper.assertFalse(companion.isOnOrderedErrand(), "an expired order is not an errand");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1500)
    public static void aMineOrderKeepsMiningWhileTheOwnerWalksFarBeyondTheTetherAndTheOldLeash(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        fill(helper, 0, -4, 0, 62, 14, 24, STONE);
        fill(helper, 2, 2, 10, 60, 4, 12, AIR);
        List<BlockPos> vein = List.of(
                abs(helper, 30, 2, 9), abs(helper, 30, 3, 9), abs(helper, 31, 3, 9), abs(helper, 31, 3, 8), abs(helper, 32, 4, 9));
        for (BlockPos pos : vein) {
            level.setBlock(pos, COAL, Block.UPDATE_CLIENTS);
        }
        ServerPlayer owner = ownerAt(helper, abs(helper, 29, 2, 11));
        CompanionEntity companion = corridorCompanion(helper, owner, abs(helper, 27, 2, 11), new ItemStack(Items.IRON_PICKAXE));
        helper.onEachTick(() -> FormationResolver.recordOwnerStep(owner));

        PartyOrders.blockOrder(owner, PartyOrderGameTests.idsOf(companion), PartyBlockOrderKind.MINE, vein.get(0));
        helper.assertValueEqual(companion.mineOrder().remaining().size(), vein.size(), "blocks the order took from the vein");
        BlockPos walkedOffTo = abs(helper, 29, 2, 11 + OWNER_WALKED_OFF_BLOCKS);
        owner.setPos(walkedOffTo.getX() + 0.5D, walkedOffTo.getY(), walkedOffTo.getZ() + 0.5D);
        boolean[] pulledBackToTheOwner = {false};
        helper.onEachTick(() -> pulledBackToTheOwner[0] |= companion.distanceTo(owner) < OWNER_WALKED_OFF_BLOCKS / 2.0D);

        helper.succeedWhen(() -> {
            long left = vein.stream().filter(pos -> level.getBlockState(pos).is(Blocks.COAL_ORE)).count();
            helper.assertTrue(left == 0L, left + " of " + vein.size() + " ore blocks were left standing");
            helper.assertFalse(pulledBackToTheOwner[0], "the tether pulled the miner back to its owner before the vein was finished");
            helper.assertTrue(companion.shouldTryTeleportToOwner(), "the tether must apply again once the vein is finished");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void anAttackOrderIsNotPulledBackByTheTetherWhileTheOwnerIsFarAway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity companion = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        Cow cow = EntityType.COW.create(level);
        BlockPos cowSpot = abs(helper, 12, 2, 12);
        cow.setPos(cowSpot.getX() + 0.5D, cowSpot.getY(), cowSpot.getZ() + 0.5D);
        cow.setNoAi(true);
        cow.setPersistenceRequired();
        level.addFreshEntity(cow);

        PartyOrders.attack(owner, PartyOrderGameTests.idsOf(companion), cow.getId());
        helper.assertTrue(companion.attackOrder().targetId().isPresent(), "the attack order must be accepted");
        BlockPos walkedOffTo = abs(helper, 8, 2, 8 + OWNER_WALKED_OFF_BLOCKS);
        owner.setPos(walkedOffTo.getX() + 0.5D, walkedOffTo.getY(), walkedOffTo.getZ() + 0.5D);
        boolean[] pulledBackToTheOwner = {false};
        helper.onEachTick(() -> pulledBackToTheOwner[0] |= cow.isAlive() && companion.distanceTo(owner) < OWNER_WALKED_OFF_BLOCKS / 2.0D);

        helper.succeedWhen(() -> {
            helper.assertFalse(cow.isAlive(), "the ordered target must be dead");
            helper.assertFalse(pulledBackToTheOwner[0], "the tether pulled the attacker back to its owner before the target was dead");
        });
    }

    private static Cow cowAt(GameTestHelper helper, int x, int z) {
        Cow cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "cow creation failed");
        BlockPos pos = abs(helper, x, 2, z);
        cow.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        cow.setNoAi(true);
        cow.setPersistenceRequired();
        helper.getLevel().addFreshEntity(cow);
        return cow;
    }

    private static CompanionEntity armedCompanion(GameTestHelper helper, ServerPlayer owner, ItemStack... tools) {
        CompanionEntity companion = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        for (int slot = 0; slot < tools.length; slot++) {
            companion.getInventory().setItem(slot, tools[slot]);
        }
        return companion;
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSecondAttackOrderReplacesTheFirstInsteadOfFinishingIt(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity companion = armedCompanion(helper, owner, new ItemStack(Items.IRON_SWORD));
        Cow first = cowAt(helper, 9, 6);
        Cow second = cowAt(helper, 13, 13);
        List<Integer> ids = PartyOrderGameTests.idsOf(companion);
        PartyOrders.attack(owner, ids, first.getId());
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(companion.getTarget() == first, "test setup: the companion must be on the first target");
            PartyOrders.attack(owner, ids, second.getId());
            helper.assertValueEqual(companion.attackOrder().targetId().orElse(null), second.getUUID(), "target of the order right after the second order");
        });
        boolean[] firstWasHurt = {false};
        helper.onEachTick(() -> firstWasHurt[0] |= first.getHealth() < first.getMaxHealth());

        helper.succeedWhen(() -> {
            helper.assertFalse(second.isAlive(), "the second ordered target must be dead");
            helper.assertFalse(firstWasHurt[0], "the companion kept fighting the first target after the second order");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aMoveOrderDropsARunningAttackAndItsTargetInsteadOfFinishingTheFight(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity companion = armedCompanion(helper, owner, new ItemStack(Items.IRON_SWORD));
        Cow cow = cowAt(helper, 9, 6);
        List<Integer> ids = PartyOrderGameTests.idsOf(companion);
        PartyOrders.attack(owner, ids, cow.getId());
        boolean[] moveOrdered = {false};
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(companion.getTarget() == cow, "test setup: the companion must be on the ordered target");
            PartyOrders.blockOrder(owner, ids, PartyBlockOrderKind.MOVE, abs(helper, 12, 2, 12));
            moveOrdered[0] = true;
            helper.assertTrue(companion.getTarget() == null, "a move order must drop the creature the companion was fighting");
            helper.assertTrue(companion.attackOrder().targetId().isEmpty(), "a move order must end the attack order");
        });
        boolean[] cowWasHurt = {false};
        helper.onEachTick(() -> cowWasHurt[0] |= cow.getHealth() < cow.getMaxHealth());

        helper.succeedWhen(() -> {
            helper.assertTrue(moveOrdered[0], "the move order has not been given yet");
            helper.assertTrue(companion.isAtStayPost(), "the companion must walk to the spot it was sent to");
            helper.assertFalse(cowWasHurt[0], "the companion finished the fight instead of going where it was sent");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSecondMoveOrderRedirectsACompanionStillWalkingToTheFirstSpot(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity companion = armedCompanion(helper, owner);
        List<Integer> ids = PartyOrderGameTests.idsOf(companion);
        BlockPos secondSpot = abs(helper, 2, 2, 14);
        PartyOrders.blockOrder(owner, ids, PartyBlockOrderKind.MOVE, abs(helper, 14, 2, 3));
        double[] eastmostSinceTheSecondOrder = {Double.NEGATIVE_INFINITY};
        double[] eastAtTheSecondOrder = {0.0D};
        double[] southAtTheSecondOrder = {0.0D};
        helper.runAfterDelay(15, () -> {
            helper.assertFalse(companion.isAtStayPost(), "test setup: the companion must still be walking to the first spot");
            eastAtTheSecondOrder[0] = companion.getX();
            southAtTheSecondOrder[0] = companion.getZ();
            eastmostSinceTheSecondOrder[0] = companion.getX();
            PartyOrders.blockOrder(owner, ids, PartyBlockOrderKind.MOVE, secondSpot);
        });
        helper.runAfterDelay(15 + SECOND_ORDER_REACTION_TICKS, () -> helper.assertTrue(
                companion.getZ() - southAtTheSecondOrder[0] > 0.3D,
                "the companion had not turned toward the second spot " + SECOND_ORDER_REACTION_TICKS + " ticks after the second order"));
        helper.onEachTick(() -> eastmostSinceTheSecondOrder[0] = Math.max(eastmostSinceTheSecondOrder[0], eastAtTheSecondOrder[0] == 0.0D ? Double.NEGATIVE_INFINITY : companion.getX()));

        helper.succeedWhen(() -> {
            helper.assertTrue(eastAtTheSecondOrder[0] != 0.0D, "the second move order has not been given yet");
            helper.assertValueEqual(companion.getStayPost().orElse(null), secondSpot, "post after the second move order");
            helper.assertTrue(companion.isAtStayPost(), "the companion must end at the second spot");
            double overshoot = eastmostSinceTheSecondOrder[0] - eastAtTheSecondOrder[0];
            helper.assertTrue(overshoot < 2.5D, "the companion walked " + overshoot + " blocks further toward the first spot after the second order");
        });
    }

    @GameTest(template = "empty")
    public static void everyModeOrderAlsoDropsTheCreatureTheCompanionWasFighting(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity companion = armedCompanion(helper, owner);
        Cow cow = cowAt(helper, 9, 6);
        List<Integer> ids = PartyOrderGameTests.idsOf(companion);

        companion.setTarget(cow);
        PartyOrders.apply(owner, ids, PartyOrderKind.FOLLOW);
        helper.assertTrue(companion.getTarget() == null, "a follow order must drop the creature the companion was fighting");

        companion.setTarget(cow);
        PartyOrders.apply(owner, ids, PartyOrderKind.HOLD);
        helper.assertTrue(companion.getTarget() == null, "a hold order must drop the creature the companion was fighting");

        companion.setTarget(cow);
        PartyOrders.apply(owner, ids, PartyOrderKind.FOLLOW);
        helper.assertTrue(companion.getTarget() == null, "a follow order must drop the creature a held companion was fighting");

        companion.setTarget(cow);
        PartyOrders.blockOrder(owner, ids, PartyBlockOrderKind.MOVE, abs(helper, 12, 2, 12));
        helper.assertTrue(companion.getTarget() == null, "a move order must drop the creature the companion was fighting");

        companion.setTarget(cow);
        PartyOrders.apply(owner, ids, PartyOrderKind.NEXT_STANCE);
        helper.assertTrue(companion.getTarget() == cow, "a stance change is not a task and must leave the fight alone");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFollowOrderEndsAMineOrderAndAnAttackOrderThatWereStillRunning(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity companion = armedCompanion(helper, owner, new ItemStack(Items.IRON_PICKAXE));
        long expiresAt = helper.getLevel().getGameTime() + 1000L;
        companion.mineOrder().issue(List.of(abs(helper, 9, 2, 9)), expiresAt);
        companion.attackOrder().issue(UUID.randomUUID(), expiresAt);
        helper.assertTrue(companion.isOnOrderedErrand(), "test setup: the companion must be on an errand");

        PartyOrders.apply(owner, PartyOrderGameTests.idsOf(companion), PartyOrderKind.FOLLOW);

        helper.assertTrue(companion.mineOrder().remaining().isEmpty(), "a follow order must end a running mine order");
        helper.assertTrue(companion.attackOrder().targetId().isEmpty(), "a follow order must end a running attack order");
        helper.assertFalse(companion.isOnOrderedErrand(), "after a follow order the tether and the follow goal apply again");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anAttackOrderEndsAMineOrderAndAMineOrderEndsAnAttackOrderThatWereStillRunning(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity companion = armedCompanion(helper, owner, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_SWORD));
        BlockPos orePos = abs(helper, 9, 2, 9);
        helper.getLevel().setBlock(orePos, COAL, Block.UPDATE_CLIENTS);
        Cow cow = cowAt(helper, 9, 6);
        List<Integer> ids = PartyOrderGameTests.idsOf(companion);

        PartyOrders.blockOrder(owner, ids, PartyBlockOrderKind.MINE, orePos);
        helper.assertTrue(companion.mineOrder().isActive(helper.getLevel().getGameTime()), "test setup: the mine order must be running");

        PartyOrders.attack(owner, ids, cow.getId());
        helper.assertTrue(companion.mineOrder().remaining().isEmpty(), "an attack order must end a running mine order");
        helper.assertValueEqual(companion.attackOrder().targetId().orElse(null), cow.getUUID(), "target of the attack order");
        companion.setTarget(cow);

        PartyOrders.blockOrder(owner, ids, PartyBlockOrderKind.MINE, orePos);
        helper.assertTrue(companion.attackOrder().targetId().isEmpty(), "a mine order must end a running attack order");
        helper.assertTrue(companion.getTarget() == null, "a mine order must drop the creature the companion was fighting");
        helper.assertTrue(companion.mineOrder().isActive(helper.getLevel().getGameTime()), "the new mine order must be running");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aRefusedOrderLeavesTheRunningTaskAlone(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        owner.setPos(abs(helper, 2, 2, 2).getX() + 0.5D, abs(helper, 2, 2, 2).getY(), abs(helper, 2, 2, 2).getZ() + 0.5D);
        CompanionEntity companion = armedCompanion(helper, owner, new ItemStack(Items.IRON_SWORD));
        Cow cow = cowAt(helper, 9, 6);
        BlockPos orePos = abs(helper, 9, 2, 9);
        helper.getLevel().setBlock(orePos, COAL, Block.UPDATE_CLIENTS);
        List<Integer> ids = PartyOrderGameTests.idsOf(companion);
        PartyOrders.attack(owner, ids, cow.getId());
        companion.setTarget(cow);

        PartyOrders.blockOrder(owner, ids, PartyBlockOrderKind.MINE, orePos);
        helper.assertValueEqual(companion.attackOrder().targetId().orElse(null), cow.getUUID(), "attack order after a mine order refused for want of a pickaxe");
        helper.assertTrue(companion.getTarget() == cow, "target after a mine order refused for want of a pickaxe");

        PartyOrders.attack(owner, ids, owner.getId());
        helper.assertValueEqual(companion.attackOrder().targetId().orElse(null), cow.getUUID(), "attack order after an attack order refused for the commander");

        fill(helper, 7, 0, 7, 17, 8, 17, STONE);
        PartyOrders.blockOrder(owner, ids, PartyBlockOrderKind.MOVE, abs(helper, 12, 3, 12));
        helper.assertValueEqual(companion.getMode(), CompanionMode.FOLLOW, "mode after a move order refused for solid rock");
        helper.assertValueEqual(companion.attackOrder().targetId().orElse(null), cow.getUUID(), "attack order after a move order refused for solid rock");
        helper.assertTrue(companion.getTarget() == cow, "target after a move order refused for solid rock");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void blockOrdersSurviveTheWireAndRefuseOversizedTargetLists(GameTestHelper helper) {
        PartyBlockOrderPayload sent = new PartyBlockOrderPayload(List.of(3, 90000), PartyBlockOrderKind.MINE, new BlockPos(-1200, 64, 29999999));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        PartyBlockOrderPayload.STREAM_CODEC.encode(buffer, sent);
        helper.assertValueEqual(PartyBlockOrderPayload.STREAM_CODEC.decode(buffer), sent, "block order decoded after encoding");

        FriendlyByteBuf oversized = new FriendlyByteBuf(Unpooled.buffer());
        oversized.writeVarInt(PartyOrderPayload.MAX_TARGETS + 1);
        for (int index = 0; index <= PartyOrderPayload.MAX_TARGETS; index++) {
            oversized.writeVarInt(index);
        }
        oversized.writeEnum(PartyBlockOrderKind.MOVE);
        oversized.writeBlockPos(BlockPos.ZERO);
        boolean refused = false;
        try {
            PartyBlockOrderPayload.STREAM_CODEC.decode(oversized);
        } catch (DecoderException expected) {
            refused = true;
        }
        helper.assertTrue(refused, "a block order naming more companions than a party holds must be refused on decode");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyPersonalityAnswersHoldAttackMoveAndMineOrdersAtEveryRelationshipTier(GameTestHelper helper) {
        for (Map.Entry<ResourceLocation, PersonalityDefinition> entry : PersonalityRegistry.all().entrySet()) {
            PersonalityDefinition personality = entry.getValue();
            for (String trigger : LINE_TRIGGERS) {
                for (RelationshipTier tier : RelationshipTier.values()) {
                    List<String> lines = personality.linesFor(trigger, tier);
                    helper.assertFalse(lines.isEmpty(), entry.getKey() + " is missing a " + trigger + " line for " + tier);
                    for (String line : lines) {
                        String spoken = "";
                        try {
                            spoken = String.format(line, "iron ore");
                        } catch (IllegalFormatException e) {
                            helper.fail(entry.getKey() + " has a " + trigger + " line that cannot be formatted: " + line);
                        }
                        helper.assertTrue(spoken.contains("iron ore") == TRIGGERS_NAMING_THEIR_SUBJECT.contains(trigger),
                                entry.getKey() + " " + trigger + " line has the wrong number of name slots: " + line);
                    }
                }
            }
        }
        helper.succeed();
    }
}
