package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.LowHealthResponse;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.homebase.PartyOrderKind;
import com.dorosz.dropzone.homebase.PartyOrders;
import com.dorosz.dropzone.network.PartyAttackOrderPayload;
import com.dorosz.dropzone.network.PartyOrderPayload;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class PartyOrderGameTests {
    private PartyOrderGameTests() {}

    static ServerPlayer ownerOnAFloor(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(15, 0, 15))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ownerPos = helper.absolutePos(new BlockPos(8, 2, 8));
        owner.setPos(ownerPos.getX() + 0.5, ownerPos.getY(), ownerPos.getZ() + 0.5);
        return owner;
    }

    static CompanionEntity companionOwnedBy(GameTestHelper helper, UUID ownerId, int slot, CompanionMode mode) {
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

    static List<Integer> idsOf(CompanionEntity... companions) {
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

    private static Cow standingCow(GameTestHelper helper) {
        Cow cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "cow creation failed");
        BlockPos pos = helper.absolutePos(new BlockPos(8, 2, 6));
        cow.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        cow.setNoAi(true);
        cow.setPersistenceRequired();
        helper.getLevel().addFreshEntity(cow);
        return cow;
    }

    @GameTest(template = "empty")
    public static void attackOrderMakesAPassiveCompanionTargetTheAimedCreature(GameTestHelper helper) {
        ServerPlayer owner = ownerOnAFloor(helper);
        CompanionEntity passive = companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        passive.setStance(CombatStance.PASSIVE);
        Cow cow = standingCow(helper);

        PartyOrders.attack(owner, idsOf(passive), cow.getId());

        helper.succeedWhen(() -> helper.assertTrue(passive.getTarget() == cow, "a passive companion ordered to attack must target the cow"));
    }

    @GameTest(template = "empty")
    public static void attackOrderIsRefusedForNonEnemyPlayersAndTamedAnimalsButNotForOtherCreatures(GameTestHelper helper) {
        ServerPlayer owner = ownerOnAFloor(helper);
        CompanionEntity companion = companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        ServerPlayer bystander = helper.makeMockServerPlayerInLevel();
        Wolf pet = EntityType.WOLF.create(helper.getLevel());
        helper.assertTrue(pet != null, "wolf creation failed");
        BlockPos petPos = helper.absolutePos(new BlockPos(6, 2, 6));
        pet.setPos(petPos.getX() + 0.5, petPos.getY(), petPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(pet);
        pet.tame(owner);
        Cow cow = standingCow(helper);

        PartyOrders.attack(owner, idsOf(companion), bystander.getId());
        helper.assertTrue(companion.attackOrder().targetId().isEmpty(), "a player who is not an enemy must be refused");
        PartyOrders.attack(owner, idsOf(companion), owner.getId());
        helper.assertTrue(companion.attackOrder().targetId().isEmpty(), "the commander must be refused");
        PartyOrders.attack(owner, idsOf(companion), pet.getId());
        helper.assertTrue(companion.attackOrder().targetId().isEmpty(), "a tamed animal must be refused");
        PartyOrders.attack(owner, idsOf(companion), companion.getId());
        helper.assertTrue(companion.attackOrder().targetId().isEmpty(), "the companion itself must be refused");

        PartyOrders.attack(owner, idsOf(companion), cow.getId());
        helper.assertValueEqual(companion.attackOrder().targetId().orElse(null), cow.getUUID(), "order target for an ordinary creature");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void attackOrderEndsWhenTheTargetDies(GameTestHelper helper) {
        ServerPlayer owner = ownerOnAFloor(helper);
        CompanionEntity companion = companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        Cow cow = standingCow(helper);
        PartyOrders.attack(owner, idsOf(companion), cow.getId());

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(companion.getTarget() == cow, "the companion must be on the ordered target before it dies");
            cow.kill();
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(companion.attackOrder().targetId().isEmpty(), "the order must end when its target dies");
            helper.assertTrue(companion.getTarget() == null, "the companion must drop a dead target");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void attackOrderEndsBelowTheLowHealthLineUnlessTheCompanionStandsItsGround(GameTestHelper helper) {
        ServerPlayer owner = ownerOnAFloor(helper);
        CompanionEntity wary = companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.FOLLOW);
        CompanionEntity stubborn = companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.FOLLOW);
        wary.setLowHealthResponse(LowHealthResponse.RETREAT_TO_HEAL);
        stubborn.setLowHealthResponse(LowHealthResponse.STAND_GROUND);
        wary.setHealth(1.0F);
        stubborn.setHealth(1.0F);
        Cow cow = standingCow(helper);

        PartyOrders.attack(owner, idsOf(wary, stubborn), cow.getId());

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(wary.attackOrder().targetId().isEmpty(), "a companion below its low health line must drop the order");
            helper.assertTrue(stubborn.attackOrder().targetId().isPresent(), "a companion told to stand its ground must keep the order");
            helper.assertTrue(stubborn.getTarget() == cow, "a companion told to stand its ground must stay on the ordered target");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void partyOrdersSurviveTheWireAndRefuseOversizedTargetLists(GameTestHelper helper) {
        PartyOrderPayload sent = new PartyOrderPayload(List.of(14, 200, 70000), PartyOrderKind.NEXT_STANCE);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        PartyOrderPayload.STREAM_CODEC.encode(buffer, sent);
        helper.assertValueEqual(PartyOrderPayload.STREAM_CODEC.decode(buffer), sent, "order decoded after encoding");

        PartyAttackOrderPayload attackSent = new PartyAttackOrderPayload(List.of(3, 90000), 123456);
        FriendlyByteBuf attackBuffer = new FriendlyByteBuf(Unpooled.buffer());
        PartyAttackOrderPayload.STREAM_CODEC.encode(attackBuffer, attackSent);
        helper.assertValueEqual(PartyAttackOrderPayload.STREAM_CODEC.decode(attackBuffer), attackSent, "attack order decoded after encoding");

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
