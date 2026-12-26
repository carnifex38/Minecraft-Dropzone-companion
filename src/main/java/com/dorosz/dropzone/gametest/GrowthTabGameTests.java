package com.dorosz.dropzone.gametest;

import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.GrowthService;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.data.GrowthRules;
import com.dorosz.dropzone.growth.network.ChooseGrowthPerkPayload;
import com.dorosz.dropzone.growth.network.GrowthDefinitionsPayload;
import com.dorosz.dropzone.growth.network.GrowthRequests;
import com.dorosz.dropzone.growth.network.GrowthStatePayload;
import com.dorosz.dropzone.growth.network.GrowthStateSink;
import com.dorosz.dropzone.growth.network.RequestGrowthStatePayload;
import com.dorosz.dropzone.growth.network.ResetGrowthPayload;
import com.dorosz.dropzone.growth.state.GrowthLevels;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.social.RelationshipData;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class GrowthTabGameTests {
    private static final String LONG_ID = "x".repeat(ChooseGrowthPerkPayload.MAX_TRACK_ID_LENGTH + 1);

    private GrowthTabGameTests() {}

    private static CompanionEntity companionAt(GameTestHelper helper, ServerPlayer owner, int combatLevel, int bondPoints, CombatProfile profile) {
        CompanionEntity companion = GrowthEffectGameTests.fighter(helper, owner, 2);
        companion.growth().setCombatXp(GrowthLevels.totalXpForLevel(combatLevel));
        companion.setRelationship(owner.getUUID(), RelationshipData.EMPTY.withPoints(bondPoints));
        companion.setProfile(profile);
        companion.setNoAi(true);
        companion.growthRuntime().refresh(companion);
        helper.getLevel().addFreshEntity(companion);
        return companion;
    }

    private static ChooseGrowthPerkPayload choose(CompanionEntity companion, String track, int tier, int slot, int option) {
        return new ChooseGrowthPerkPayload(companion.getId(), track, tier, slot, option);
    }

    private static GrowthDefinitions withRules(GrowthRules rules) {
        GrowthDefinitions original = GrowthRegistry.definitions();
        return new GrowthDefinitions(rules, original.perks(), original.trees(), original.unavailablePerks(), 0L);
    }

    private static <T> T roundTrip(net.minecraft.network.codec.StreamCodec<FriendlyByteBuf, T> codec, T payload) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        codec.encode(buffer, payload);
        return codec.decode(buffer);
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void theOwnersFirstPickIsStoredAndTheNextOneInTheSameTierIsRefused(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = companionAt(helper, owner, 5, 0, CombatProfile.MELEE);
        try {
            GrowthRequests.Outcome first = GrowthRequests.choose(owner, choose(companion, "combat", 0, 0, 1));
            helper.assertTrue(first.accepted(), "the owner's first pick must be accepted, got " + first);
            helper.assertValueEqual(companion.growth().pickAt("combat", 0), Optional.of("dropzone:fierce"), "the stored pick");

            GrowthRequests.Outcome second = GrowthRequests.choose(owner, choose(companion, "combat", 0, 0, 0));
            helper.assertTrue(!second.accepted(), "a second pick in the same tier must be refused");
            helper.assertValueEqual(second.pick(), Optional.of(GrowthPicks.Result.ALREADY_PICKED), "why the second pick was refused");
            helper.assertValueEqual(companion.growth().pickAt("combat", 0), Optional.of("dropzone:fierce"), "the first pick must stay");
        } finally {
            companion.discard();
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void everyPayloadRefusesAPlayerWhoDoesNotOwnTheCompanion(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        ServerPlayer stranger = GrowthEffectGameTests.owner(helper, 6);
        CompanionEntity companion = companionAt(helper, owner, 5, 0, CombatProfile.MELEE);
        companion.growth().recordPick("combat", 0, "dropzone:tough");
        try {
            GrowthRequests.Outcome chosen = GrowthRequests.choose(stranger, choose(companion, "combat", 1, 0, 0));
            helper.assertValueEqual(chosen.status(), GrowthRequests.Status.NOT_OWNER, "a stranger's pick");
            helper.assertTrue(companion.growth().pickAt("combat", 1).isEmpty(), "a stranger must not add a pick");

            GrowthRequests.Outcome reset = GrowthRequests.reset(stranger, new ResetGrowthPayload(companion.getId()));
            helper.assertValueEqual(reset.status(), GrowthRequests.Status.NOT_OWNER, "a stranger's reset");
            helper.assertTrue(companion.growth().pickAt("combat", 0).isPresent(), "a stranger must not clear a pick");

            helper.assertTrue(!GrowthRequests.sendState(stranger, companion.getId()), "a stranger must not be sent the state");
        } finally {
            companion.discard();
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void aPayloadNamingNoCompanionIsIgnored(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        GrowthRequests.Outcome chosen = GrowthRequests.choose(owner, new ChooseGrowthPerkPayload(-1, "combat", 0, 0, 0));
        helper.assertValueEqual(chosen.status(), GrowthRequests.Status.NO_SUCH_COMPANION, "a pick for an unknown entity");
        helper.assertValueEqual(GrowthRequests.reset(owner, new ResetGrowthPayload(owner.getId())).status(), GrowthRequests.Status.NO_SUCH_COMPANION, "a reset naming the player");
        helper.assertTrue(!GrowthRequests.sendState(owner, -1), "no state for an unknown entity");
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void aTierBelowTheCompanionsLevelIsRefusedAsLocked(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = companionAt(helper, owner, 4, 0, CombatProfile.MELEE);
        try {
            GrowthRequests.Outcome locked = GrowthRequests.choose(owner, choose(companion, "combat", 0, 0, 0));
            helper.assertValueEqual(locked.pick(), Optional.of(GrowthPicks.Result.TIER_LOCKED), "a pick one level short of the tier");
            GrowthRequests.Outcome heart = GrowthRequests.choose(owner, choose(companion, "heart", 0, 0, 0));
            helper.assertValueEqual(heart.pick(), Optional.of(GrowthPicks.Result.TIER_LOCKED), "a Heart pick below the Friend tier");
            helper.assertTrue(companion.growth().pickCount() == 0, "no pick may be stored");
        } finally {
            companion.discard();
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void aLaneTheCompanionsProfileDoesNotUseIsRefused(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = companionAt(helper, owner, 10, 0, CombatProfile.MELEE);
        companion.growth().recordPick("combat", 0, "dropzone:tough");
        try {
            GrowthRequests.Outcome magic = GrowthRequests.choose(owner, choose(companion, "combat", 1, 2, 0));
            helper.assertValueEqual(magic.pick(), Optional.of(GrowthPicks.Result.LANE_INACTIVE), "a magic pick for a melee companion");
            GrowthRequests.Outcome ranged = GrowthRequests.choose(owner, choose(companion, "combat", 1, 1, 0));
            helper.assertValueEqual(ranged.pick(), Optional.of(GrowthPicks.Result.LANE_INACTIVE), "a ranged pick for a melee companion");
            GrowthRequests.Outcome melee = GrowthRequests.choose(owner, choose(companion, "combat", 1, 0, 0));
            helper.assertTrue(melee.accepted(), "the melee lane must be accepted, got " + melee);
        } finally {
            companion.discard();
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void aTierIsRefusedUntilTheOneBeforeItIsPicked(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = companionAt(helper, owner, 10, 0, CombatProfile.MELEE);
        try {
            GrowthRequests.Outcome skipped = GrowthRequests.choose(owner, choose(companion, "combat", 1, 0, 0));
            helper.assertValueEqual(skipped.pick(), Optional.of(GrowthPicks.Result.PREVIOUS_TIER_UNPICKED), "tier II before tier I");
        } finally {
            companion.discard();
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void malformedIndicesAreRefusedWithoutAnException(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = companionAt(helper, owner, 50, 700, CombatProfile.ADAPTIVE);
        try {
            List<ChooseGrowthPerkPayload> bad = List.of(
                    choose(companion, "nonsense", 0, 0, 0),
                    choose(companion, "combat", -1, 0, 0),
                    choose(companion, "combat", 99, 0, 0),
                    choose(companion, "combat", 0, 9, 0),
                    choose(companion, "combat", 0, 0, 5),
                    choose(companion, "combat", 0, -2, -3),
                    choose(companion, "", 0, 0, 0)
            );
            for (ChooseGrowthPerkPayload payload : bad) {
                helper.assertTrue(!GrowthRequests.choose(owner, payload).accepted(), "must refuse " + payload);
            }
            helper.assertTrue(companion.growth().pickCount() == 0, "no pick may be stored");
        } finally {
            companion.discard();
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void theLifeBondTierIsRefusedWhileTheOwnerCarriesNoKeepsake(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = companionAt(helper, owner, 50, 700, CombatProfile.MELEE);
        for (int tier = 0; tier < 4; tier++) {
            companion.growth().recordPick("heart", tier, "dropzone:eager");
        }
        try {
            GrowthPicks.Request request = new GrowthPicks.Request("heart", 4, 0, 0);
            helper.assertValueEqual(GrowthService.check(companion, owner.getUUID(), request), GrowthPicks.Result.OK, "the rules alone accept the secret tier");
            GrowthRequests.Outcome refused = GrowthRequests.choose(owner, choose(companion, "heart", 4, 0, 0));
            helper.assertValueEqual(refused.status(), GrowthRequests.Status.MISSING_ITEM, "the secret pick without its item");
            helper.assertTrue(companion.growth().pickAt("heart", 4).isEmpty(), "no pick may be stored");
            helper.assertTrue(companion.keepsake().isEmpty(), "no keepsake may be stored");
        } finally {
            companion.discard();
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void thePicksAreRefusedWhileGrowthIsSwitchedOff(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = companionAt(helper, owner, 5, 0, CombatProfile.MELEE);
        try {
            GrowthEffectGameTests.withDefinitions(withRules(GrowthRules.DISABLED), () -> {
                GrowthRequests.Outcome refused = GrowthRequests.choose(owner, choose(companion, "combat", 0, 0, 0));
                helper.assertValueEqual(refused.pick(), Optional.of(GrowthPicks.Result.GROWTH_DISABLED), "a pick with the master switch off");
            });
            helper.assertTrue(companion.growth().pickCount() == 0, "no pick may be stored");
        } finally {
            companion.discard();
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void resetClearsEveryPickButKeepsTheCombatXp(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = companionAt(helper, owner, 10, 700, CombatProfile.MELEE);
        companion.growth().recordPick("combat", 0, "dropzone:tough");
        companion.growth().recordPick("heart", 0, "dropzone:eager");
        int xp = companion.growth().combatXp();
        try {
            GrowthRequests.Outcome reset = GrowthRequests.reset(owner, new ResetGrowthPayload(companion.getId()));
            helper.assertTrue(reset.accepted(), "the owner's reset must be accepted");
            helper.assertTrue(companion.growth().pickCount() == 0, "every pick must be gone");
            helper.assertValueEqual(companion.growth().combatXp(), xp, "the Combat XP after a reset");
            helper.assertTrue(GrowthRequests.choose(owner, choose(companion, "combat", 0, 0, 1)).accepted(), "a pick after a reset must work");
        } finally {
            companion.discard();
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void theStatePayloadCarriesXpBondTreeAndPicks(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 8);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = companionAt(helper, owner, 12, 400, CombatProfile.MELEE);
        companion.growth().recordPick("combat", 0, "dropzone:fierce");
        companion.growth().recordPick("heart", 0, "dropzone:eager");
        try {
            GrowthStatePayload state = GrowthRequests.stateOf(companion, owner.getUUID());
            helper.assertValueEqual(state.entityId(), companion.getId(), "the entity id");
            helper.assertValueEqual(state.combatXp(), GrowthLevels.totalXpForLevel(12), "the Combat XP");
            helper.assertValueEqual(state.bondPoints(), 400, "the bond points");
            helper.assertValueEqual(state.treeId(), "dropzone:default", "the tree id");
            helper.assertValueEqual(
                    state.picks(),
                    List.of(new GrowthStatePayload.Pick("combat", 0, "dropzone:fierce"), new GrowthStatePayload.Pick("heart", 0, "dropzone:eager")),
                    "the picks"
            );
            GrowthStatePayload decoded = roundTrip(GrowthStatePayload.STREAM_CODEC, state);
            helper.assertValueEqual(decoded, state, "the state after a codec round trip");
        } finally {
            companion.discard();
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = "empty")
    public static void theClientSinkKeepsTheSameObjectForAnUnchangedState(GameTestHelper helper) {
        GrowthStatePayload first = new GrowthStatePayload(987_001, 10, 20, "dropzone:default", List.of(), "");
        GrowthStatePayload same = new GrowthStatePayload(987_001, 10, 20, "dropzone:default", List.of(), "");
        GrowthStatePayload changed = new GrowthStatePayload(987_001, 11, 20, "dropzone:default", List.of(), "");
        try {
            GrowthStateSink.handle(first);
            GrowthStateSink.handle(same);
            helper.assertTrue(GrowthStateSink.get(987_001).orElseThrow() == first, "an equal state must not replace the stored one");
            GrowthStateSink.handle(changed);
            helper.assertTrue(GrowthStateSink.get(987_001).orElseThrow() == changed, "a changed state must replace it");
            GrowthStateSink.handle(new GrowthStatePayload(987_002, 1, 2, "dropzone:default", List.of(), ""));
            GrowthStateSink.forget(987_001);
            helper.assertTrue(GrowthStateSink.get(987_001).isEmpty(), "a companion that left the world must not keep its stored state");
            helper.assertTrue(GrowthStateSink.get(987_002).isPresent(), "forgetting one companion must leave the others");
        } finally {
            GrowthStateSink.clear();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyPayloadRoundTripsAndRefusesAnOverLongString(GameTestHelper helper) {
        ChooseGrowthPerkPayload choose = new ChooseGrowthPerkPayload(7, "combat", 2, 1, 0);
        helper.assertValueEqual(roundTrip(ChooseGrowthPerkPayload.STREAM_CODEC, choose), choose, "a choose payload after a round trip");
        helper.assertValueEqual(roundTrip(ResetGrowthPayload.STREAM_CODEC, new ResetGrowthPayload(7)), new ResetGrowthPayload(7), "a reset payload");
        helper.assertValueEqual(roundTrip(RequestGrowthStatePayload.STREAM_CODEC, new RequestGrowthStatePayload(7)), new RequestGrowthStatePayload(7), "a request payload");

        FriendlyByteBuf longTrack = new FriendlyByteBuf(Unpooled.buffer());
        longTrack.writeVarInt(7);
        longTrack.writeUtf(LONG_ID);
        longTrack.writeVarInt(0);
        longTrack.writeVarInt(0);
        longTrack.writeVarInt(0);
        refuses(helper, () -> ChooseGrowthPerkPayload.STREAM_CODEC.decode(longTrack), "a choose payload with an over-long track id");

        FriendlyByteBuf longPerk = new FriendlyByteBuf(Unpooled.buffer());
        longPerk.writeVarInt(7);
        longPerk.writeVarInt(0);
        longPerk.writeVarInt(0);
        longPerk.writeUtf("dropzone:default");
        longPerk.writeVarInt(1);
        longPerk.writeUtf("combat");
        longPerk.writeVarInt(0);
        longPerk.writeUtf("x".repeat(GrowthDefinitionsPayload.MAX_ID_LENGTH + 1), GrowthDefinitionsPayload.MAX_ID_LENGTH * 4);
        refuses(helper, () -> GrowthStatePayload.STREAM_CODEC.decode(longPerk), "a state payload with an over-long perk id");

        FriendlyByteBuf tooMany = new FriendlyByteBuf(Unpooled.buffer());
        tooMany.writeVarInt(7);
        tooMany.writeVarInt(0);
        tooMany.writeVarInt(0);
        tooMany.writeUtf("dropzone:default");
        tooMany.writeVarInt(GrowthStatePayload.MAX_PICKS + 1);
        refuses(helper, () -> GrowthStatePayload.STREAM_CODEC.decode(tooMany), "a state payload listing too many picks");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theDefinitionsPayloadCarriesTheDisplayValuesAndRequiredMod(GameTestHelper helper) {
        GrowthDefinitionsPayload payload = GrowthDefinitionsPayload.of(GrowthRegistry.definitions());
        GrowthDefinitionsPayload.PerkEntry fierce = payload.perks().stream().filter(perk -> perk.id().equals("dropzone:fierce")).findFirst().orElseThrow();
        helper.assertValueEqual(fierce.values(), List.of("10"), "Fierce's display values");
        helper.assertValueEqual(fierce.requiresMod(), "", "Fierce's required mod");
        GrowthDefinitionsPayload.PerkEntry deepWell = payload.perks().stream().filter(perk -> perk.id().equals("dropzone:deep_well")).findFirst().orElseThrow();
        helper.assertValueEqual(deepWell.requiresMod(), "irons_spellbooks", "Deep Well's required mod");
        GrowthDefinitionsPayload decoded = roundTrip(GrowthDefinitionsPayload.STREAM_CODEC, payload);
        helper.assertValueEqual(decoded.perks(), payload.perks(), "the perk entries after a round trip");
        helper.succeed();
    }

    private static void refuses(GameTestHelper helper, Runnable decode, String what) {
        try {
            decode.run();
        } catch (DecoderException expected) {
            return;
        }
        helper.fail("expected " + what + " to be refused");
    }
}
