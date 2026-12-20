package com.dorosz.dropzone.gametest;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionConversation;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.social.PersonalityDefinition;
import com.dorosz.dropzone.social.PersonalityRegistry;
import com.dorosz.dropzone.social.RelationshipTier;
import com.dorosz.dropzone.social.conversation.AdventureEvent;
import com.dorosz.dropzone.social.conversation.AdventureLog;
import com.dorosz.dropzone.social.conversation.ConversationBook;
import com.dorosz.dropzone.social.conversation.ConversationLedger;
import com.dorosz.dropzone.social.conversation.ConversationMood;
import com.dorosz.dropzone.social.conversation.ConversationTopic;
import com.dorosz.dropzone.social.conversation.OwnerActivity;
import com.dorosz.dropzone.social.notice.NoticeFloor;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class ConversationGameTests {
    private static final Object[] OPENER_ARGS = {"Subject", "Partner", "Owner", "7"};
    private static final Object[] REPLY_ARGS = {"Opener", "Owner"};

    private ConversationGameTests() {}

    private record Scene(ServerPlayer owner, CompanionEntity first, CompanionEntity second, ConversationLedger ledger, long now) {}

    private static Scene scene(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity first = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.STAY);
        CompanionEntity second = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.STAY);
        owner.setGameMode(GameType.SURVIVAL);
        ConversationBook.clear(owner.getUUID());
        NoticeFloor.clear(owner.getUUID());
        OwnerActivity.clear(owner.getUUID());
        return new Scene(owner, first, second, ConversationBook.of(owner.getUUID()), helper.getLevel().getGameTime());
    }

    private static void coolEverythingExcept(Scene scene, ConversationTopic... keep) {
        Set<ConversationTopic> kept = EnumSet.noneOf(ConversationTopic.class);
        kept.addAll(Arrays.asList(keep));
        for (ConversationTopic topic : ConversationTopic.values()) {
            if (!kept.contains(topic)) {
                scene.ledger().recordTopic(topic, "cooled", scene.now() - ConversationLedger.EXCHANGE_GAP_TICKS);
            }
        }
    }

    private static void putToWork(CompanionEntity companion, WorkJob job) {
        var site = companion.blockPosition();
        switch (job) {
            case MINING -> companion.getMiningState().setActiveSite(site, WorkSiteJobType.TUNNEL);
            case WOOD_CUTTING -> companion.getWoodCuttingState().setActiveSite(site);
            case FARMING -> companion.getFarmingState().setActiveSite(site);
            case FISHING -> companion.getFishingState().setActiveSite(site);
            case HUSBANDRY -> companion.getHusbandryState().setActiveSite(site);
            case COOKING, SMELTING -> companion.getFurnaceWorkState(job).setActiveSite(site);
            case CRAFTING -> companion.getCraftingState().setActiveSite(site);
            case COURIER -> {}
        }
        companion.setWorkJobRunning(true);
    }

    private static void clearWork(CompanionEntity companion) {
        companion.getMiningState().clearActiveSite();
        companion.getWoodCuttingState().clearActiveSite();
        companion.getFarmingState().clearActiveSite();
        companion.getFishingState().clearActiveSite();
        companion.getHusbandryState().clearActiveSite();
        companion.getFurnaceWorkState(WorkJob.COOKING).clearActiveSite();
        companion.getFurnaceWorkState(WorkJob.SMELTING).clearActiveSite();
        companion.getCraftingState().clearActiveSite();
        companion.setWorkJobRunning(false);
    }

    private static boolean spokeTopic(Scene scene, ConversationTopic topic) {
        return scene.ledger().isCoolingDown(topic, scene.now());
    }

    private static void finish(GameTestHelper helper, Scene scene) {
        ConversationBook.clear(scene.owner().getUUID());
        NoticeFloor.clear(scene.owner().getUUID());
        OwnerActivity.clear(scene.owner().getUUID());
        helper.succeed();
    }

    private static void assertTopicSpoken(GameTestHelper helper, Scene scene, ConversationTopic topic, Optional<String> line, String expectedFragment) {
        helper.assertTrue(line.isPresent(), topic + " should have been spoken");
        helper.assertTrue(!line.get().contains("%") && !line.get().contains("null"), topic + " line has an unfilled placeholder: " + line.get());
        helper.assertTrue(line.get().contains(expectedFragment), topic + " line should mention '" + expectedFragment + "': " + line.get());
        helper.assertTrue(spokeTopic(scene, topic), topic + " should be recorded in the ledger");
        helper.assertFalse(scene.ledger().isOpen(scene.now()), "the ledger should be closed right after an exchange");
        helper.assertTrue(scene.second().pendingSpeechCount() == 1, "the partner should have exactly one reply waiting");
    }

    @GameTest(template = "empty")
    public static void everyPersonalityHasFormattableTopicOpenersAndRepliesForEveryTier(GameTestHelper helper) {
        for (Map.Entry<ResourceLocation, PersonalityDefinition> entry : PersonalityRegistry.all().entrySet()) {
            for (ConversationTopic topic : ConversationTopic.values()) {
                for (RelationshipTier tier : RelationshipTier.values()) {
                    var lines = entry.getValue().linesFor(topic.openKey(), tier);
                    helper.assertFalse(lines.isEmpty(), entry.getKey() + " has no " + topic.openKey() + " line for " + tier);
                    for (String line : lines) {
                        String filled = line.formatted(OPENER_ARGS);
                        helper.assertFalse(filled.contains("%") || filled.contains("$s"), entry.getKey() + " " + topic.openKey() + " leaves a placeholder: " + line);
                        boolean lowercaseSubject = topic == ConversationTopic.AREA_WEATHER || topic == ConversationTopic.AREA_BIOME
                                || topic == ConversationTopic.AREA_DIMENSION || topic == ConversationTopic.AREA_STRUCTURE
                                || topic == ConversationTopic.RECAP_PLACE;
                        helper.assertFalse(lowercaseSubject && line.startsWith("%1$s"),
                                entry.getKey() + " " + topic.openKey() + " starts with a lowercase subject: " + line);
                    }
                }
            }
            List<String> replyKeys = new java.util.ArrayList<>();
            for (ConversationMood mood : ConversationMood.values()) {
                replyKeys.add(mood.poolKey());
            }
            for (ConversationTopic topic : ConversationTopic.values()) {
                topic.fixedReplyKey().ifPresent(key -> {
                    if (!replyKeys.contains(key)) {
                        replyKeys.add(key);
                    }
                });
            }
            for (String replyKey : replyKeys) {
                for (RelationshipTier tier : RelationshipTier.values()) {
                    var lines = entry.getValue().linesFor(replyKey, tier);
                    helper.assertFalse(lines.isEmpty(), entry.getKey() + " has no " + replyKey + " line for " + tier);
                    for (String line : lines) {
                        String filled = line.formatted(REPLY_ARGS);
                        helper.assertFalse(filled.contains("%") || filled.contains("$s"), entry.getKey() + " " + replyKey + " leaves a placeholder: " + line);
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aTierSpecificPoolBeatsTheAnyTierPool(GameTestHelper helper) {
        PersonalityDefinition personality = new PersonalityDefinition("Test", "", Map.of(
                "pool", Map.of("any", List.of("any line"), "friend", List.of("friend line")),
                "emptyTier", Map.of("any", List.of("any line"), "friend", List.of())),
                Map.of(), 0.5, 0.0, 0.5, 0.5, 0.5);

        helper.assertTrue(personality.linesFor("pool", RelationshipTier.FRIEND).equals(List.of("friend line")), "a friend-tier pool should win over the any tier");
        helper.assertTrue(personality.linesFor("pool", RelationshipTier.STRANGER).equals(List.of("any line")), "a missing tier should fall back to the any tier");
        helper.assertTrue(personality.linesFor("emptyTier", RelationshipTier.FRIEND).equals(List.of("any line")), "an empty tier list should fall back to the any tier");
        helper.assertTrue(personality.linesFor("missing", RelationshipTier.FRIEND).isEmpty(), "an unknown pool stays empty");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aHurtOwnerIsTalkedAboutAndThePartnerAnswers(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.OWNER_HURT);
        scene.owner().setHealth(4.0F);

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.OWNER_HURT, line, scene.owner().getName().getString());
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void anOwnerInCreativeModeIsNeverTalkedAboutAsHurtOrHungry(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.OWNER_HURT, ConversationTopic.OWNER_HUNGRY);
        scene.owner().setGameMode(GameType.CREATIVE);
        scene.owner().setHealth(2.0F);
        scene.owner().getFoodData().setFoodLevel(0);

        scene.first().tryInitiateBanter();
        scene.second().tryInitiateBanter();

        helper.assertFalse(spokeTopic(scene, ConversationTopic.OWNER_HURT), "a creative owner must not be nagged about health");
        helper.assertFalse(spokeTopic(scene, ConversationTopic.OWNER_HUNGRY), "a creative owner must not be nagged about hunger");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aHungryOwnerIsTalkedAbout(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.OWNER_HUNGRY);
        scene.owner().getFoodData().setFoodLevel(3);

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.OWNER_HUNGRY, line, scene.owner().getName().getString());
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void anOwnerWhoHasNotSleptIsTalkedAbout(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.OWNER_SLEEPLESS);
        scene.owner().getStats().setValue(scene.owner(), Stats.CUSTOM.get(Stats.TIME_SINCE_REST), 80000);

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.OWNER_SLEEPLESS, line, scene.owner().getName().getString());
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void anOwnerInFineArmorIsTalkedAbout(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.OWNER_ARMOR);
        scene.owner().getAttribute(Attributes.ARMOR).setBaseValue(20.0);

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.OWNER_ARMOR, line, scene.owner().getName().getString());
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void anOwnerWhoKeepsDiggingIsTalkedAbout(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.OWNER_DIGGING);
        for (int i = 0; i < 260; i++) {
            OwnerActivity.recordBlockBroken(scene.owner().getUUID(), scene.now());
        }

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.OWNER_DIGGING, line, scene.owner().getName().getString());
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aHurtPartnerIsTalkedAbout(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.PARTNER_HURT);
        scene.second().setHealth(scene.second().getMaxHealth() * 0.25F);

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.PARTNER_HURT, line, scene.second().getName().getString());
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aPartnerWhoHasFallenOftenIsTalkedAboutWithTheirFallCount(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.PARTNER_VETERAN);
        for (int i = 0; i < 12; i++) {
            scene.second().incrementDefeatCount();
        }

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.PARTNER_VETERAN, line, "12");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void theCurrentBiomeIsTalkedAboutOnceAndNotAgainWhileTheSubjectIsUnchanged(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.AREA_BIOME);

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.AREA_BIOME, line, "");
        helper.assertTrue(scene.first().tryInitiateBanter().isEmpty(), "a second topic must not start inside the gap");
        helper.assertTrue(scene.second().tryInitiateBanter().isEmpty(), "the partner must not start a topic inside the gap either");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void theReplyIsSpokenAfterItsDelay(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.OWNER_HURT);
        scene.owner().setHealth(4.0F);
        helper.assertTrue(scene.first().tryInitiateBanter().isPresent(), "the opener should be spoken");
        helper.assertTrue(scene.second().pendingSpeechCount() == 1, "the reply should be waiting");

        helper.runAfterDelay(90, () -> {
            helper.assertTrue(scene.second().pendingSpeechCount() == 0, "the reply should have been delivered by now");
            finish(helper, scene);
        });
    }

    @GameTest(template = "empty")
    public static void nothingIsSaidAboutAnOwnerWhoIsOutOfEarshot(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.OWNER_HURT);
        scene.owner().setHealth(4.0F);
        BlockPos far = helper.absolutePos(new BlockPos(8, 2, 8)).offset(60, 0, 0);
        scene.owner().setPos(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);

        scene.first().tryInitiateBanter();

        helper.assertFalse(spokeTopic(scene, ConversationTopic.OWNER_HURT), "a topic about the owner must not be spent while the owner cannot hear it");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aTopicWaitsWhileAnotherCompanionHasJustSpokenToTheOwner(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.OWNER_HURT);
        scene.owner().setHealth(4.0F);
        NoticeFloor.tryClaim(scene.owner().getUUID(), scene.now());

        scene.first().tryInitiateBanter();

        helper.assertFalse(spokeTopic(scene, ConversationTopic.OWNER_HURT), "a topic must not talk over a notice the owner just heard");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void oldStyleBanterStillRunsWhenThereIsNothingWorthSaying(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene);

        Optional<String> fromFirst = scene.first().tryInitiateBanter();
        Optional<String> fromSecond = scene.second().tryInitiateBanter();

        helper.assertTrue(fromFirst.isPresent() != fromSecond.isPresent(), "exactly one of the pair should open the old-style banter");
        helper.assertFalse(scene.ledger().isOpen(scene.now()), "old-style banter should close the exchange gap too");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aWitnessRetellsAPlaceToACompanionWhoMissedIt(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.RECAP_PLACE);
        AdventureLog adventures = ConversationBook.adventuresOf(scene.owner().getUUID());
        adventures.record(AdventureEvent.Kind.PLACE, 3, "stronghold", Optional.empty(), scene.now(), List.of(scene.first().getUUID()));

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.RECAP_PLACE, line, "stronghold");
        helper.assertTrue(adventures.bestFor(scene.first().getUUID(), scene.second().getUUID(), scene.now()).isEmpty(), "the listener must not be told the same story twice");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aRetoldFallNamesTheCompanionWhoFell(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.RECAP_FALL);
        ConversationBook.adventuresOf(scene.owner().getUUID())
                .record(AdventureEvent.Kind.FALL, 2, "Rin", Optional.of(UUID.randomUUID()), scene.now(), List.of(scene.first().getUUID()));

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.RECAP_FALL, line, "Rin");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aRetoldScareNamesTheOwner(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.RECAP_SCARE);
        String ownerName = scene.owner().getName().getString();
        ConversationBook.adventuresOf(scene.owner().getUUID())
                .record(AdventureEvent.Kind.SCARE, 4, ownerName, Optional.empty(), scene.now(), List.of(scene.first().getUUID()));

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.RECAP_SCARE, line, ownerName);
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aRetoldVowNamesTheCompanionWhoSworeAndTheOwner(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.RECAP_VOW);
        ConversationBook.adventuresOf(scene.owner().getUUID())
                .record(AdventureEvent.Kind.VOW, CompanionConversation.PRIORITY_VOW, "Rin", Optional.of(UUID.randomUUID()), scene.now(), List.of(scene.first().getUUID()));

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.RECAP_VOW, line, "Rin");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aVowOutranksEveryOtherKindOfEventWhenSeveralAreWaitingToBeTold(GameTestHelper helper) {
        Scene scene = scene(helper);
        UUID teller = scene.first().getUUID();
        var adventures = ConversationBook.adventuresOf(scene.owner().getUUID());
        adventures.record(AdventureEvent.Kind.SCARE, CompanionConversation.PRIORITY_SCARE, "Peter", Optional.empty(), scene.now(), List.of(teller));
        adventures.record(AdventureEvent.Kind.VOW, CompanionConversation.PRIORITY_VOW, "Rin", Optional.of(UUID.randomUUID()), scene.now(), List.of(teller));
        adventures.record(AdventureEvent.Kind.PLACE, 3, "stronghold", Optional.empty(), scene.now(), List.of(teller));

        Optional<AdventureEvent> told = adventures.bestFor(teller, UUID.randomUUID(), scene.now());

        helper.assertTrue(told.isPresent() && told.get().kind() == AdventureEvent.Kind.VOW, "the vow should be told first");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void theCompanionWhoMissedTheEventIsChosenOverANearerWitness(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        CompanionEntity teller = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.STAY);
        CompanionEntity witness = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.STAY);
        CompanionEntity absentee = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 2, CompanionMode.STAY);
        ConversationBook.clear(owner.getUUID());
        NoticeFloor.clear(owner.getUUID());
        long now = helper.getLevel().getGameTime();
        Scene scene = new Scene(owner, teller, absentee, ConversationBook.of(owner.getUUID()), now);
        coolEverythingExcept(scene, ConversationTopic.RECAP_PLACE);
        AdventureLog adventures = ConversationBook.adventuresOf(owner.getUUID());
        adventures.record(AdventureEvent.Kind.PLACE, 3, "village", Optional.empty(), now, List.of(teller.getUUID(), witness.getUUID()));

        Optional<String> line = teller.tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.RECAP_PLACE, line, "village");
        helper.assertTrue(witness.pendingSpeechCount() == 0, "the nearer witness must not be the one who answers");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void everyoneWhoWasThereIsNotToldAboutIt(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.RECAP_PLACE);
        ConversationBook.adventuresOf(scene.owner().getUUID())
                .record(AdventureEvent.Kind.PLACE, 3, "village", Optional.empty(), scene.now(), List.of(scene.first().getUUID(), scene.second().getUUID()));

        scene.first().tryInitiateBanter();

        helper.assertFalse(spokeTopic(scene, ConversationTopic.RECAP_PLACE), "two companions who both saw it have nothing to tell each other");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void witnessesOfAnAdventureAreTheOwnersCompanionsWithinRange(GameTestHelper helper) {
        Scene scene = scene(helper);
        CompanionEntity far = PartyOrderGameTests.companionOwnedBy(helper, scene.owner().getUUID(), 0, CompanionMode.STAY);
        far.setPos(far.getX() + 80.0, far.getY(), far.getZ());
        CompanionEntity strangers = PartyOrderGameTests.companionOwnedBy(helper, UUID.randomUUID(), 1, CompanionMode.STAY);

        CompanionConversation.recordAdventure(helper.getLevel(), scene.owner().getUUID(), AdventureEvent.Kind.SCARE,
                CompanionConversation.PRIORITY_SCARE, "Peter", Optional.empty(), scene.first().blockPosition());

        AdventureLog adventures = ConversationBook.adventuresOf(scene.owner().getUUID());
        helper.assertTrue(adventures.bestFor(scene.first().getUUID(), far.getUUID(), scene.now()).isPresent(), "a nearby companion should be able to tell a far one");
        helper.assertTrue(adventures.bestFor(far.getUUID(), scene.first().getUUID(), scene.now()).isEmpty(), "a far companion was not there");
        helper.assertTrue(adventures.bestFor(strangers.getUUID(), far.getUUID(), scene.now()).isEmpty(), "another owner's companion is no witness");
        helper.assertTrue(adventures.bestFor(scene.first().getUUID(), scene.second().getUUID(), scene.now()).isEmpty(), "both nearby companions were there");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aCompanionWhoFallsIsLoggedAsAnAdventureForTheOthers(GameTestHelper helper) {
        Scene scene = scene(helper);
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setNoAi(true);
        zombie.setPos(scene.second().getX() + 1.0, scene.second().getY(), scene.second().getZ());
        helper.getLevel().addFreshEntity(zombie);
        String fallenName = scene.second().getName().getString();

        scene.second().hurt(scene.second().damageSources().mobAttack(zombie), scene.second().getMaxHealth() + 100.0F);

        AdventureLog adventures = ConversationBook.adventuresOf(scene.owner().getUUID());
        var told = adventures.bestFor(scene.first().getUUID(), UUID.randomUUID(), scene.now());
        helper.assertTrue(told.isPresent(), "the fall should be in the owner's adventure log");
        helper.assertTrue(told.get().kind() == AdventureEvent.Kind.FALL && told.get().subject().equals(fallenName), "the log entry should be the fall of " + fallenName);
        zombie.discard();
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void anOwnerBroughtNearDeathIsLoggedAsAnAdventure(GameTestHelper helper) {
        Scene scene = scene(helper);
        scene.owner().setHealth(5.0F);

        scene.owner().hurt(scene.owner().damageSources().genericKill(), 2.0F);

        AdventureLog adventures = ConversationBook.adventuresOf(scene.owner().getUUID());
        var told = adventures.bestFor(scene.first().getUUID(), UUID.randomUUID(), scene.now());
        helper.assertTrue(told.isPresent() && told.get().kind() == AdventureEvent.Kind.SCARE, "a near death should be in the log");
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void everyJobIsReadFromTheStateThatHoldsItsSite(GameTestHelper helper) {
        Scene scene = scene(helper);
        CompanionEntity companion = scene.first();
        helper.assertTrue(companion.activeWorkJob().isEmpty(), "a companion with no job is not working");
        for (WorkJob job : WorkJob.values()) {
            if (job == WorkJob.COURIER) {
                continue;
            }
            clearWork(companion);
            putToWork(companion, job);
            helper.assertTrue(companion.activeWorkJob().equals(Optional.of(job)), "a companion at a " + job + " site should report " + job + " but reports " + companion.activeWorkJob());
        }
        clearWork(companion);
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aCompanionOnABreakOrBetweenJobsIsNotWorking(GameTestHelper helper) {
        Scene scene = scene(helper);
        CompanionEntity companion = scene.first();
        putToWork(companion, WorkJob.FARMING);
        helper.assertTrue(companion.activeWorkJob().isPresent(), "a farmer at a site should be working");

        companion.setBreakEndsAtTick(scene.now() + 200L);
        helper.assertTrue(companion.activeWorkJob().isEmpty(), "a companion on a break is not working");

        companion.setBreakEndsAtTick(0L);
        companion.setWorkJobRunning(false);
        helper.assertTrue(companion.activeWorkJob().isEmpty(), "a companion whose job is not running is not working");
        clearWork(companion);
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void twoCompanionsWorkingNearEachOtherTalkAboutTheJob(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.WORK_FISHING);
        putToWork(scene.first(), WorkJob.FISHING);
        putToWork(scene.second(), WorkJob.WOOD_CUTTING);

        Optional<String> line = scene.first().tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.WORK_FISHING, line, scene.second().getName().getString());
        clearWork(scene.first());
        clearWork(scene.second());
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aWorkerDoesNotTalkJobToACompanionWhoIsNotWorking(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.WORK_MINING);
        putToWork(scene.first(), WorkJob.MINING);

        scene.first().tryInitiateBanter();

        helper.assertFalse(spokeTopic(scene, ConversationTopic.WORK_MINING), "nobody to talk shop with");
        clearWork(scene.first());
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void anIdleCompanionNeverStartsAJobTopic(GameTestHelper helper) {
        Scene scene = scene(helper);
        coolEverythingExcept(scene, ConversationTopic.WORK_MINING, ConversationTopic.WORK_FISHING, ConversationTopic.WORK_FARMING);
        putToWork(scene.second(), WorkJob.MINING);

        scene.first().tryInitiateBanter();

        for (ConversationTopic topic : new ConversationTopic[] {ConversationTopic.WORK_MINING, ConversationTopic.WORK_FISHING, ConversationTopic.WORK_FARMING}) {
            helper.assertFalse(spokeTopic(scene, topic), "an idle speaker has no job to talk about: " + topic);
        }
        clearWork(scene.second());
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aWorkerPrefersAColleagueWhoIsAlsoWorkingOverANearerIdleOne(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        owner.setGameMode(GameType.SURVIVAL);
        CompanionEntity speaker = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.STAY);
        CompanionEntity idle = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 1, CompanionMode.STAY);
        CompanionEntity colleague = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 2, CompanionMode.STAY);
        ConversationBook.clear(owner.getUUID());
        NoticeFloor.clear(owner.getUUID());
        OwnerActivity.clear(owner.getUUID());
        long now = helper.getLevel().getGameTime();
        Scene scene = new Scene(owner, speaker, colleague, ConversationBook.of(owner.getUUID()), now);
        coolEverythingExcept(scene, ConversationTopic.WORK_CRAFTING);
        idle.setPos(speaker.getX() + 1.0, speaker.getY(), speaker.getZ());
        colleague.setPos(speaker.getX() + 6.0, speaker.getY(), speaker.getZ());
        putToWork(speaker, WorkJob.CRAFTING);
        putToWork(colleague, WorkJob.COOKING);

        Optional<String> line = speaker.tryInitiateBanter();

        assertTopicSpoken(helper, scene, ConversationTopic.WORK_CRAFTING, line, colleague.getName().getString());
        helper.assertTrue(idle.pendingSpeechCount() == 0, "the idle companion should not answer");
        clearWork(speaker);
        clearWork(colleague);
        finish(helper, scene);
    }

    @GameTest(template = "empty")
    public static void aCompanionWithNoPartnerNeverStartsATopic(GameTestHelper helper) {
        ServerPlayer owner = PartyOrderGameTests.ownerOnAFloor(helper);
        CompanionEntity alone = PartyOrderGameTests.companionOwnedBy(helper, owner.getUUID(), 0, CompanionMode.STAY);
        ConversationBook.clear(owner.getUUID());
        owner.setHealth(4.0F);

        helper.assertTrue(alone.tryInitiateBanter().isEmpty(), "a lone companion has nobody to talk to");
        helper.assertTrue(ConversationBook.of(owner.getUUID()).isOpen(helper.getLevel().getGameTime()), "nothing should have been recorded");
        ConversationBook.clear(owner.getUUID());
        helper.succeed();
    }
}
