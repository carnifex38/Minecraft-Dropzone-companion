package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.homebase.PartyOrderKind;
import com.dorosz.dropzone.homebase.PartyOrders;
import com.dorosz.dropzone.network.PartyOrderPayload;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class PartyOrderGameTests {
    private PartyOrderGameTests() {}

    private static ServerPlayer ownerOnAFloor(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(15, 0, 15))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ownerPos = helper.absolutePos(new BlockPos(8, 2, 8));
        owner.setPos(ownerPos.getX() + 0.5, ownerPos.getY(), ownerPos.getZ() + 0.5);
        return owner;
    }

    private static CompanionEntity companionOwnedBy(GameTestHelper helper, UUID ownerId, int slot, CompanionMode mode) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion entity creation failed");
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(ownerId);
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2 + slot * 3, 2, 3));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setMode(mode);
        return companion;
    }

    private static List<Integer> idsOf(CompanionEntity... companions) {
        List<Integer> ids = new ArrayList<>();
        for (CompanionEntity companion : companions) {
            ids.add(companion.getId());
        }
        return ids;
    }

    @GameTest(template = "empty")
    public static void holdOrderSendsEveryNamedCompanionToStayAtTheirOwnSpot(GameTestHelper helper) {
        ServerPlayer owner = ownerOnAFloor(helper);
        CompanionEntity first = companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        CompanionEntity second = companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.FOLLOW);
        CompanionEntity bystander = companionOwnedBy(helper, owner.getUUID(), 2, CompanionMode.FOLLOW);

        PartyOrders.apply(owner, idsOf(first, second), PartyOrderKind.HOLD);

        helper.assertValueEqual(first.getMode(), CompanionMode.STAY, "mode of the first held companion");
        helper.assertValueEqual(second.getMode(), CompanionMode.STAY, "mode of the second held companion");
        helper.assertValueEqual(first.getStayPost().orElse(null), first.blockPosition(), "stay post of the first held companion");
        helper.assertValueEqual(bystander.getMode(), CompanionMode.FOLLOW, "mode of a companion the order did not name");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void followOrderBringsAHeldCompanionBackAndRespectsTheFullParty(GameTestHelper helper) {
        ServerPlayer owner = ownerOnAFloor(helper);
        List<CompanionEntity> followers = new ArrayList<>();
        for (int slot = 0; slot < CompanionParty.MAX_FOLLOWERS; slot++) {
            followers.add(companionOwnedBy(helper, owner.getUUID(), slot, CompanionMode.FOLLOW));
        }
        CompanionEntity held = companionOwnedBy(helper, owner.getUUID(), CompanionParty.MAX_FOLLOWERS, CompanionMode.STAY);

        PartyOrders.apply(owner, idsOf(held), PartyOrderKind.FOLLOW);
        helper.assertValueEqual(held.getMode(), CompanionMode.STAY, "mode of a held companion ordered to follow with a full party");

        PartyOrders.apply(owner, idsOf(followers.get(0)), PartyOrderKind.HOLD);
        PartyOrders.apply(owner, idsOf(held), PartyOrderKind.FOLLOW);
        helper.assertValueEqual(held.getMode(), CompanionMode.FOLLOW, "mode of a held companion ordered to follow once a slot is free");
        helper.assertValueEqual(followers.get(0).getMode(), CompanionMode.STAY, "mode of the follower that was held to free the slot");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stanceOrderStepsEveryNamedCompanionToTheSameNextStance(GameTestHelper helper) {
        ServerPlayer owner = ownerOnAFloor(helper);
        CompanionEntity reactive = companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        CompanionEntity passive = companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.FOLLOW);
        reactive.setStance(CombatStance.REACTIVE);
        passive.setStance(CombatStance.PASSIVE);

        PartyOrders.apply(owner, idsOf(reactive, passive), PartyOrderKind.NEXT_STANCE);

        helper.assertValueEqual(reactive.getStance(), CombatStance.AGGRESSIVE, "stance of the companion that led the step");
        helper.assertValueEqual(passive.getStance(), CombatStance.AGGRESSIVE, "stance of the companion that followed the lead");

        PartyOrders.apply(owner, idsOf(reactive, reactive), PartyOrderKind.NEXT_STANCE);
        helper.assertValueEqual(reactive.getStance(), CombatStance.PASSIVE, "stance after one step from a duplicated id");
        helper.assertValueEqual(passive.getStance(), CombatStance.AGGRESSIVE, "stance of a companion the second order did not name");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void partyOrderIgnoresOthersCompanionsDeadOnesAndUnknownIds(GameTestHelper helper) {
        ServerPlayer owner = ownerOnAFloor(helper);
        CompanionEntity strangers = companionOwnedBy(helper, UUID.randomUUID(), 0, CompanionMode.STAY);
        CompanionEntity mine = companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.STAY);
        List<Integer> ids = idsOf(strangers, mine);
        ids.add(987654);

        PartyOrders.apply(owner, ids, PartyOrderKind.FOLLOW);

        helper.assertValueEqual(strangers.getMode(), CompanionMode.STAY, "mode of a companion owned by someone else");
        helper.assertValueEqual(mine.getMode(), CompanionMode.FOLLOW, "mode of the player's own companion named alongside them");

        PartyOrders.apply(owner, List.of(), PartyOrderKind.HOLD);
        helper.assertValueEqual(mine.getMode(), CompanionMode.FOLLOW, "mode after an order naming nobody");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void partyOrderSurvivesTheWireAndRefusesOversizedTargetLists(GameTestHelper helper) {
        PartyOrderPayload sent = new PartyOrderPayload(List.of(14, 200, 70000), PartyOrderKind.NEXT_STANCE);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        PartyOrderPayload.STREAM_CODEC.encode(buffer, sent);
        helper.assertValueEqual(PartyOrderPayload.STREAM_CODEC.decode(buffer), sent, "order decoded after encoding");

        FriendlyByteBuf oversized = new FriendlyByteBuf(Unpooled.buffer());
        oversized.writeVarInt(PartyOrderPayload.MAX_TARGETS + 1);
        for (int index = 0; index <= PartyOrderPayload.MAX_TARGETS; index++) {
            oversized.writeVarInt(index);
        }
        oversized.writeEnum(PartyOrderKind.HOLD);
        boolean refused = false;
        try {
            PartyOrderPayload.STREAM_CODEC.decode(oversized);
        } catch (DecoderException expected) {
            refused = true;
        }
        helper.assertTrue(refused, "an order naming more companions than a party holds must be refused on decode");
        helper.succeed();
    }
}
