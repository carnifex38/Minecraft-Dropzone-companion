package com.dorosz.dropzone.gametest;

import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.CombatXpSharing;
import com.dorosz.dropzone.growth.GrowthService;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.data.GrowthRules;
import com.dorosz.dropzone.growth.state.CombatProgress;
import com.dorosz.dropzone.growth.state.CombatXpAward;
import com.dorosz.dropzone.growth.state.GrowthLevels;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.homebase.CompanionListing;
import com.dorosz.dropzone.homebase.CompanionRegistry;
import com.dorosz.dropzone.network.CompanionListPayload;
import com.dorosz.dropzone.social.PersonalityDefinition;
import com.dorosz.dropzone.social.PersonalityRegistry;
import com.dorosz.dropzone.social.RelationshipTier;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class GrowthXpGameTests {
    private static final int MAX_XP = GrowthLevels.maxXp(50);

    private GrowthXpGameTests() {}

    private static CompanionEntity learner(GameTestHelper helper, UUID ownerId, int x) {
        CompanionEntity companion = GrowthEffectGameTests.fighter(helper, ownerId, x);
        companion.growth().setCombatXp(0);
        companion.growthRuntime().refresh(companion);
        companion.setNoAi(true);
        helper.getLevel().addFreshEntity(companion);
        return companion;
    }

    private static CompanionEntity learner(GameTestHelper helper, ServerPlayer owner, int x) {
        return learner(helper, owner.getUUID(), x);
    }

    private static void pickUp(GameTestHelper helper, ServerPlayer owner, int value) {
        ExperienceOrb orb = new ExperienceOrb(helper.getLevel(), owner.getX(), owner.getY(), owner.getZ(), value);
        helper.getLevel().addFreshEntity(orb);
        owner.takeXpDelay = 0;
        orb.playerTouch(owner);
    }

    private static void discardAll(CompanionEntity... companions) {
        for (CompanionEntity companion : companions) {
            companion.discard();
        }
    }

    private static GrowthDefinitions withRules(GrowthRules rules) {
        GrowthDefinitions original = GrowthRegistry.definitions();
        return new GrowthDefinitions(rules, original.perks(), original.trees(), original.unavailablePerks(), 0L);
    }

    @GameTest(template = "empty")
    public static void anOrbPickupGivesAnOwnedCompanionInRangeHalfItsValueAndStillFeedsThePlayer(GameTestHelper helper) {
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = learner(helper, owner, 2);
        try {
            int playerBefore = owner.totalExperience;
            pickUp(helper, owner, 10);
            helper.assertValueEqual(companion.growth().combatXp(), 5, "Combat XP after a 10-point orb");
            helper.assertValueEqual(owner.totalExperience - playerBefore, 10, "the player must still receive the whole orb");
        } finally {
            discardAll(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyCompanionOfTheOwnerInRangeGetsTheFullShareAndOthersGetNothing(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 60);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity first = learner(helper, owner, 2);
        CompanionEntity second = learner(helper, owner, 8);
        CompanionEntity strangers = learner(helper, UUID.randomUUID(), 3);
        try {
            pickUp(helper, owner, 10);
            helper.assertValueEqual(first.growth().combatXp(), 5, "first companion");
            helper.assertValueEqual(second.growth().combatXp(), 5, "second companion, the share is not split");
            helper.assertValueEqual(strangers.growth().combatXp(), 0, "another owner's companion");
        } finally {
            discardAll(first, second, strangers);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionBeyondTheShareRadiusGetsNothing(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 60);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity inside = learner(helper, owner, 35);
        CompanionEntity outside = learner(helper, owner, 45);
        try {
            pickUp(helper, owner, 10);
            helper.assertValueEqual(inside.growth().combatXp(), 5, "a companion 30 blocks away");
            helper.assertValueEqual(outside.growth().combatXp(), 0, "a companion 40 blocks away");
        } finally {
            discardAll(inside, outside);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theShareAndRadiusComeFromTheRulesData(GameTestHelper helper) {
        GrowthEffectGameTests.floor(helper, 60);
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity close = learner(helper, owner, 8);
        CompanionEntity distant = learner(helper, owner, 15);
        try {
            GrowthRules rules = new GrowthRules(true, 50, 1.0D, 5, 0.6D);
            GrowthEffectGameTests.withDefinitions(withRules(rules), () -> pickUp(helper, owner, 10));
            helper.assertValueEqual(close.growth().combatXp(), 10, "a companion 3 blocks away with a full share");
            helper.assertValueEqual(distant.growth().combatXp(), 0, "a companion 10 blocks away with a 5 block radius");
        } finally {
            discardAll(close, distant);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theShareRoundsDownSoASmallOrbGivesNothing(GameTestHelper helper) {
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = learner(helper, owner, 2);
        try {
            pickUp(helper, owner, 1);
            helper.assertValueEqual(companion.growth().combatXp(), 0, "Combat XP after a 1-point orb");
            pickUp(helper, owner, 7);
            helper.assertValueEqual(companion.growth().combatXp(), 3, "Combat XP after a 7-point orb");
        } finally {
            discardAll(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void experienceStopsAtTheMaximumLevelAndAMaxedCompanionIsNotCounted(GameTestHelper helper) {
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity nearlyThere = learner(helper, owner, 2);
        CompanionEntity maxed = learner(helper, owner, 3);
        nearlyThere.growth().setCombatXp(MAX_XP - 3);
        maxed.growth().setCombatXp(MAX_XP);
        try {
            helper.assertValueEqual(CombatXpSharing.shareOrb(owner, 100), 1, "only the companion below the cap is credited");
            helper.assertValueEqual(nearlyThere.growth().combatXp(), MAX_XP, "the nearly maxed companion stops at the cap");
            helper.assertValueEqual(maxed.growth().combatXp(), MAX_XP, "the maxed companion stays at the cap");
            helper.assertValueEqual(CombatXpSharing.shareOrb(owner, 100), 0, "nobody is credited once everyone is at the cap");
        } finally {
            discardAll(nearlyThere, maxed);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aDisabledGrowthSwitchStopsTheShareButTheSwitchComingBackRestoresIt(GameTestHelper helper) {
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = learner(helper, owner, 2);
        try {
            GrowthEffectGameTests.withDefinitions(withRules(new GrowthRules(false, 50, 0.5D, 32, 0.6D)), () -> {
                pickUp(helper, owner, 10);
                helper.assertValueEqual(companion.growth().combatXp(), 0, "Combat XP while growth is switched off");
                helper.assertValueEqual(CombatXpSharing.shareOrb(owner, 10), 0, "companions credited while growth is switched off");
            });
            pickUp(helper, owner, 10);
            helper.assertValueEqual(companion.growth().combatXp(), 5, "Combat XP once growth is switched back on");
        } finally {
            discardAll(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theCompanionListCarriesThePicksWaitingLiveAndFromTheRegistry(GameTestHelper helper) {
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = learner(helper, owner, 2);
        MinecraftServer server = helper.getLevel().getServer();
        try {
            CompanionRegistry.refresh(companion);
            helper.assertValueEqual(listed(server, owner, companion).picksWaiting(), 4, "four Heart tiers wait for a Bonded companion at level 1");
            helper.assertTrue(listed(server, owner, companion).hasAPickWaiting(), "a waiting pick shows the badge");
            companion.growth().setCombatXp(GrowthLevels.totalXpForLevel(25));
            helper.assertValueEqual(listed(server, owner, companion).picksWaiting(), 9, "a loaded companion is listed with its live count");
            helper.assertValueEqual(CompanionRegistry.entryOf(server, companion.getUUID()).picksWaiting(), 4, "the registry keeps the count of its last refresh");
            CompanionRegistry.refresh(companion);
            helper.assertValueEqual(CompanionRegistry.entryOf(server, companion.getUUID()).picksWaiting(), 9, "the registry count after a refresh");
        } finally {
            CompanionRegistry.forget(server, companion.getUUID());
            discardAll(companion);
        }
        helper.succeed();
    }

    private static CompanionListPayload.Entry listed(MinecraftServer server, ServerPlayer owner, CompanionEntity companion) {
        return CompanionListing.build(server, owner).entries().stream()
                .filter(entry -> entry.companionId().equals(companion.getUUID()))
                .findFirst()
                .orElseThrow();
    }

    @GameTest(template = "empty")
    public static void theLevelReadoutAndThePicksWaitingCountFollowTheExperience(GameTestHelper helper) {
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = GrowthEffectGameTests.fighter(helper, owner, 2);
        companion.growth().setCombatXp(GrowthLevels.totalXpForLevel(25) + 43);
        CombatProgress progress = GrowthService.progress(companion);
        helper.assertValueEqual(progress.level(), 25, "level readout");
        helper.assertValueEqual(progress.xpIntoLevel(), 43, "experience into the level");
        helper.assertValueEqual(progress.xpForNextLevel(), 87, "experience the level needs");
        helper.assertValueEqual(GrowthService.picksWaiting(companion, owner.getUUID()), 9, "five Combat tiers and four Heart tiers wait at level 25 and Bonded");
        GrowthPicks.Result result = GrowthService.pick(companion, owner.getUUID(), new GrowthPicks.Request("combat", 0, 0, 1));
        helper.assertValueEqual(result, GrowthPicks.Result.OK, "pick result");
        helper.assertValueEqual(GrowthService.picksWaiting(companion, owner.getUUID()), 8, "one fewer after a pick");
        GrowthEffectGameTests.withDefinitions(withRules(new GrowthRules(false, 50, 0.5D, 32, 0.6D)), () ->
                helper.assertValueEqual(GrowthService.picksWaiting(companion, owner.getUUID()), 0, "nothing waits while growth is switched off"));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void crossingATierUnlockMakesTheCompanionSpeakOnceInItsOwnVoice(GameTestHelper helper) {
        ServerPlayer owner = GrowthEffectGameTests.owner(helper, 5);
        CompanionEntity companion = learner(helper, owner, 2);
        companion.setPersonalityId("dropzone:knight");
        companion.growth().setCombatXp(GrowthLevels.totalXpForLevel(5) - 2);
        try {
            CombatXpAward within = GrowthService.addCombatXp(companion, 1);
            helper.assertFalse(within.unlockedAnyTier(), "one point short of level 5 unlocks nothing");
            helper.assertTrue(CombatXpSharing.announceWaitingPicks(companion, owner, within).isEmpty(), "no notice without a tier");

            CombatXpAward crossing = GrowthService.addCombatXp(companion, 1);
            helper.assertValueEqual(crossing.levelAfter(), 5, "level after the crossing");
            helper.assertValueEqual(crossing.tiersUnlocked(), 1, "tiers unlocked by reaching level 5");
            Optional<String> line = CombatXpSharing.announceWaitingPicks(companion, owner, crossing);
            helper.assertTrue(line.isPresent(), "the knight should announce the new tier");
            PersonalityDefinition knight = companion.resolvePersonality().orElseThrow();
            helper.assertTrue(
                    knight.linesFor(CombatXpSharing.PICK_WAITING_TRIGGER, RelationshipTier.BONDED).contains(line.get()),
                    "the line must come from the knight's own pick-waiting pool");

            CombatXpAward after = GrowthService.addCombatXp(companion, 3);
            helper.assertTrue(CombatXpSharing.announceWaitingPicks(companion, owner, after).isEmpty(), "no second notice inside the same level band");
        } finally {
            discardAll(companion);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyPersonalityHasAPickWaitingLineForEveryBondTier(GameTestHelper helper) {
        helper.assertFalse(PersonalityRegistry.all().isEmpty(), "personalities should be loaded");
        for (var entry : PersonalityRegistry.all().entrySet()) {
            for (RelationshipTier tier : RelationshipTier.values()) {
                helper.assertFalse(entry.getValue().linesFor(CombatXpSharing.PICK_WAITING_TRIGGER, tier).isEmpty(),
                        entry.getKey() + " is missing an " + CombatXpSharing.PICK_WAITING_TRIGGER + " line for " + tier);
            }
        }
        helper.succeed();
    }
}
