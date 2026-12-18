package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.mining.OreVein;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.PartyBlockOrderKind;
import com.dorosz.dropzone.homebase.PartyFeedbackKind;
import com.dorosz.dropzone.homebase.PartyOrderFeedback;
import com.dorosz.dropzone.homebase.PartyOrderKind;
import com.dorosz.dropzone.homebase.PartyOrders;
import com.dorosz.dropzone.network.PartyOrderFeedbackPayload;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class PartyOrderFeedbackGameTests {
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState COAL = Blocks.COAL_ORE.defaultBlockState();

    private record Sent(ServerPlayer commander, PartyOrderFeedbackPayload payload) {}

    private PartyOrderFeedbackGameTests() {}

    private static List<Sent> sentWhile(Runnable orders) {
        List<Sent> sent = new ArrayList<>();
        PartyOrderFeedback.Sender previous = PartyOrderFeedback.replaceSender((commander, payload) -> sent.add(new Sent(commander, payload)));
        try {
            orders.run();
        } finally {
            PartyOrderFeedback.replaceSender(previous);
        }
        return sent;
    }

    private static BlockPos abs(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

    private static Cow standingCow(GameTestHelper helper) {
        Cow cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "cow creation failed");
        BlockPos pos = abs(helper, 8, 2, 6);
        cow.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        cow.setNoAi(true);
        cow.setPersistenceRequired();
        helper.getLevel().addFreshEntity(cow);
        return cow;
    }

    @GameTest(template = "empty")
    public static void aMoveOrderSendsOneBeamAtTheFirstSpotNamingEveryCompanionThatGotOne(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity first = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        CompanionEntity second = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.FOLLOW);

        List<Sent> sent = sentWhile(() ->
                PartyOrders.blockOrder(owner, PartyOrderGameTests.idsOf(first, second), PartyBlockOrderKind.MOVE, abs(helper, 12, 2, 12)));

        helper.assertValueEqual(sent.size(), 1, "feedback messages for one move order");
        PartyOrderFeedbackPayload payload = sent.get(0).payload();
        helper.assertTrue(sent.get(0).commander() == owner, "the feedback must go to the player who gave the order");
        helper.assertValueEqual(payload.kind(), PartyFeedbackKind.MOVE, "kind of the feedback");
        helper.assertValueEqual(payload.companionIds(), PartyOrderGameTests.idsOf(first, second), "companions named by the feedback");
        helper.assertValueEqual(payload.blocks(), List.of(first.getStayPost().orElseThrow()), "the beam stands on the first companion's spot");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aMoveOrderNamesOnlyTheCompanionsThatGotASpotAndAnUnreachableOneSendsNothing(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        BlockPos ownerSpot = abs(helper, 2, 2, 2);
        owner.setPos(ownerSpot.getX() + 0.5, ownerSpot.getY(), ownerSpot.getZ() + 0.5);
        CompanionEntity companion = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : BlockPos.betweenClosed(abs(helper, 7, 0, 7), abs(helper, 17, 8, 17))) {
            level.setBlock(pos, STONE, Block.UPDATE_CLIENTS);
        }

        List<Sent> sent = sentWhile(() ->
                PartyOrders.blockOrder(owner, PartyOrderGameTests.idsOf(companion), PartyBlockOrderKind.MOVE, abs(helper, 12, 3, 12)));

        helper.assertTrue(sent.isEmpty(), "a move order nobody could obey must not show a beam");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anAttackOrderSendsTheTargetAndOnlyForAnObeyedOrder(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity first = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        CompanionEntity second = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.FOLLOW);
        Cow cow = standingCow(helper);
        Wolf pet = EntityType.WOLF.create(helper.getLevel());
        helper.assertTrue(pet != null, "wolf creation failed");
        BlockPos petPos = abs(helper, 6, 2, 6);
        pet.setPos(petPos.getX() + 0.5, petPos.getY(), petPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(pet);
        pet.tame(owner);

        List<Sent> refused = sentWhile(() -> PartyOrders.attack(owner, PartyOrderGameTests.idsOf(first, second), pet.getId()));
        helper.assertTrue(refused.isEmpty(), "an attack order every companion refused must not outline anything");

        List<Sent> obeyed = sentWhile(() -> PartyOrders.attack(owner, PartyOrderGameTests.idsOf(first, second), cow.getId()));
        helper.assertValueEqual(obeyed.size(), 1, "feedback messages for one attack order");
        PartyOrderFeedbackPayload payload = obeyed.get(0).payload();
        helper.assertValueEqual(payload.kind(), PartyFeedbackKind.ATTACK, "kind of the feedback");
        helper.assertValueEqual(payload.targetEntityId(), cow.getId(), "creature the outline follows");
        helper.assertValueEqual(payload.companionIds(), PartyOrderGameTests.idsOf(first, second), "companions named by the feedback");
        helper.assertTrue(payload.blocks().isEmpty(), "an attack outline marks a creature and no blocks");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aMineOrderSendsTheWholeVeinNamingOnlyTheCompanionsThatMine(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity miner = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        CompanionEntity bareHanded = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.FOLLOW);
        CompanionEntity holding = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 2, CompanionMode.FOLLOW);
        miner.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        holding.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        holding.setMode(CompanionMode.STAY);
        List<BlockPos> vein = List.of(abs(helper, 10, 2, 10), abs(helper, 10, 3, 10), abs(helper, 11, 3, 11));
        for (BlockPos pos : vein) {
            helper.getLevel().setBlock(pos, COAL, Block.UPDATE_CLIENTS);
        }
        BlockPos plainStone = abs(helper, 13, 2, 10);
        helper.getLevel().setBlock(plainStone, STONE, Block.UPDATE_CLIENTS);
        List<Integer> everyone = PartyOrderGameTests.idsOf(miner, bareHanded, holding);

        List<Sent> notAnOre = sentWhile(() -> PartyOrders.blockOrder(owner, everyone, PartyBlockOrderKind.MINE, plainStone));
        helper.assertTrue(notAnOre.isEmpty(), "a block that is not an ore must not outline a vein");

        List<Sent> refusedByAll = sentWhile(() ->
                PartyOrders.blockOrder(owner, PartyOrderGameTests.idsOf(bareHanded, holding), PartyBlockOrderKind.MINE, vein.get(0)));
        helper.assertTrue(refusedByAll.isEmpty(), "a mine order every companion refused must not outline the vein");

        List<Sent> sent = sentWhile(() -> PartyOrders.blockOrder(owner, everyone, PartyBlockOrderKind.MINE, vein.get(0)));
        helper.assertValueEqual(sent.size(), 1, "feedback messages for one mine order");
        PartyOrderFeedbackPayload payload = sent.get(0).payload();
        helper.assertValueEqual(payload.kind(), PartyFeedbackKind.MINE, "kind of the feedback");
        helper.assertValueEqual(payload.companionIds(), PartyOrderGameTests.idsOf(miner), "only the companion that mines is named");
        helper.assertValueEqual(new HashSet<>(payload.blocks()), new HashSet<>(vein), "blocks outlined for a mine order");
        helper.assertValueEqual(payload.blocks().size(), OreVein.collect(helper.getLevel(), vein.get(0)).size(), "no block outlined twice");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFollowOrderAndAHoldOrderSendAReleaseForTheCompanionsTheyNamed(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity first = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        CompanionEntity second = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.FOLLOW);
        CompanionEntity bystander = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 2, CompanionMode.FOLLOW);
        List<Integer> named = PartyOrderGameTests.idsOf(first, second);

        List<Sent> hold = sentWhile(() -> PartyOrders.apply(owner, named, PartyOrderKind.HOLD));
        helper.assertValueEqual(hold.size(), 1, "feedback messages for one hold order");
        helper.assertValueEqual(hold.get(0).payload().kind(), PartyFeedbackKind.RELEASE, "kind of the feedback after a hold");
        helper.assertValueEqual(hold.get(0).payload().companionIds(), named, "companions released by a hold");

        List<Sent> follow = sentWhile(() -> PartyOrders.apply(owner, named, PartyOrderKind.FOLLOW));
        helper.assertValueEqual(follow.size(), 1, "feedback messages for one follow order");
        helper.assertValueEqual(follow.get(0).payload().kind(), PartyFeedbackKind.RELEASE, "kind of the feedback after a follow");
        helper.assertTrue(!follow.get(0).payload().companionIds().contains(bystander.getId()), "a companion the order did not name must not be released");

        List<Sent> stance = sentWhile(() -> PartyOrders.apply(owner, named, PartyOrderKind.NEXT_STANCE));
        helper.assertTrue(stance.isEmpty(), "a stance change does not end a task, so it must not clear a marker");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orderFeedbackSurvivesTheWireAndRefusesTooManyBlocks(GameTestHelper helper) {
        List<BlockPos> blocks = List.of(new BlockPos(-1200, 64, 29999999), new BlockPos(3, -60, 4));
        for (PartyFeedbackKind kind : PartyFeedbackKind.values()) {
            PartyOrderFeedbackPayload sent = new PartyOrderFeedbackPayload(kind, List.of(3, 90000), 77, blocks);
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            PartyOrderFeedbackPayload.STREAM_CODEC.encode(buffer, sent);
            helper.assertValueEqual(PartyOrderFeedbackPayload.STREAM_CODEC.decode(buffer), sent, kind + " feedback decoded after encoding");
        }

        PartyOrderFeedbackPayload noTarget = new PartyOrderFeedbackPayload(PartyFeedbackKind.MOVE, List.of(5), PartyOrderFeedbackPayload.NO_TARGET, List.of());
        FriendlyByteBuf noTargetBuffer = new FriendlyByteBuf(Unpooled.buffer());
        PartyOrderFeedbackPayload.STREAM_CODEC.encode(noTargetBuffer, noTarget);
        helper.assertValueEqual(PartyOrderFeedbackPayload.STREAM_CODEC.decode(noTargetBuffer), noTarget, "feedback with no target and no blocks decoded after encoding");

        FriendlyByteBuf oversized = new FriendlyByteBuf(Unpooled.buffer());
        oversized.writeEnum(PartyFeedbackKind.MINE);
        oversized.writeVarInt(1);
        oversized.writeVarInt(5);
        oversized.writeVarInt(PartyOrderFeedbackPayload.NO_TARGET);
        oversized.writeVarInt(PartyOrderFeedbackPayload.MAX_BLOCKS + 1);
        Set<BlockPos> filler = new HashSet<>();
        for (int index = 0; index <= PartyOrderFeedbackPayload.MAX_BLOCKS; index++) {
            BlockPos pos = new BlockPos(index, 70, 0);
            filler.add(pos);
            oversized.writeBlockPos(pos);
        }
        boolean refused = false;
        try {
            PartyOrderFeedbackPayload.STREAM_CODEC.decode(oversized);
        } catch (DecoderException expected) {
            refused = true;
        }
        helper.assertTrue(refused, "feedback marking more blocks than a vein holds must be refused on decode");
        helper.succeed();
    }
}
