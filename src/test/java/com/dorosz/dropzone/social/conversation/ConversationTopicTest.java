package com.dorosz.dropzone.social.conversation;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConversationTopicTest {
    private static ConversationSituation.Builder calm() {
        return ConversationSituation.builder("Peter", "Mia");
    }

    @Test
    void aCalmSituationMakesNoTopicEligible() {
        ConversationSituation calm = calm().build();

        for (ConversationTopic topic : ConversationTopic.values()) {
            assertFalse(topic.isEligible(calm), topic + " should not be eligible when nothing is going on");
        }
    }

    @Test
    void everyTopicHasAUniqueKeyAMoodAndAnOpenerPool() {
        Set<String> keys = new HashSet<>();
        for (ConversationTopic topic : ConversationTopic.values()) {
            assertTrue(keys.add(topic.key()), "duplicate key " + topic.key());
            assertTrue(!topic.moods().isEmpty() || topic.fixedReplyKey().isPresent(), topic + " has no reply");
            assertEquals("banter.topic." + topic.key() + ".open", topic.openKey());
            assertTrue(topic.weight() > 0.0);
        }
    }

    @Test
    void everyCooldownOutlastsTheGapBetweenExchanges() {
        for (ConversationTopic topic : ConversationTopic.values()) {
            assertTrue(topic.cooldownTicks() > ConversationLedger.EXCHANGE_GAP_TICKS, topic + " would be eligible again as soon as the gap ends");
        }
    }

    @Test
    void aBadlyHurtOwnerIsWorthMentioningOnlyInSurvival() {
        assertTrue(ConversationTopic.OWNER_HURT.isEligible(calm().ownerHealthFraction(0.35).build()));
        assertFalse(ConversationTopic.OWNER_HURT.isEligible(calm().ownerHealthFraction(0.36).build()));
        assertFalse(ConversationTopic.OWNER_HURT.isEligible(calm().ownerHealthFraction(0.1).ownerSurvival(false).build()));
    }

    @Test
    void aHungryOwnerIsWorthMentioningOnlyInSurvival() {
        assertTrue(ConversationTopic.OWNER_HUNGRY.isEligible(calm().ownerFoodLevel(6).build()));
        assertFalse(ConversationTopic.OWNER_HUNGRY.isEligible(calm().ownerFoodLevel(7).build()));
        assertFalse(ConversationTopic.OWNER_HUNGRY.isEligible(calm().ownerFoodLevel(0).ownerSurvival(false).build()));
    }

    @Test
    void anOwnerWhoHasNotSleptForThreeDaysIsWorthMentioning() {
        assertTrue(ConversationTopic.OWNER_SLEEPLESS.isEligible(calm().ticksSinceRest(72000L).build()));
        assertFalse(ConversationTopic.OWNER_SLEEPLESS.isEligible(calm().ticksSinceRest(71999L).build()));
        assertFalse(ConversationTopic.OWNER_SLEEPLESS.isEligible(calm().ticksSinceRest(200000L).ownerSurvival(false).build()));
    }

    @Test
    void fineArmorLongDiggingAndAHurtPartnerHaveTheirOwnThresholds() {
        assertTrue(ConversationTopic.OWNER_ARMOR.isEligible(calm().ownerArmorValue(18).build()));
        assertFalse(ConversationTopic.OWNER_ARMOR.isEligible(calm().ownerArmorValue(17).build()));
        assertTrue(ConversationTopic.OWNER_DIGGING.isEligible(calm().blocksBrokenRecently(250).build()));
        assertFalse(ConversationTopic.OWNER_DIGGING.isEligible(calm().blocksBrokenRecently(249).build()));
        assertTrue(ConversationTopic.PARTNER_HURT.isEligible(calm().partnerHealthFraction(0.5).build()));
        assertFalse(ConversationTopic.PARTNER_HURT.isEligible(calm().partnerHealthFraction(0.51).build()));
        assertTrue(ConversationTopic.PARTNER_VETERAN.isEligible(calm().partnerDefeatCount(10).build()));
        assertFalse(ConversationTopic.PARTNER_VETERAN.isEligible(calm().partnerDefeatCount(9).build()));
    }

    @Test
    void theAreaTopicsFollowWhatTheSituationReports() {
        assertTrue(ConversationTopic.AREA_WEATHER.isEligible(calm().weather(ConversationSituation.Weather.RAIN).build()));
        assertTrue(ConversationTopic.AREA_WEATHER.isEligible(calm().weather(ConversationSituation.Weather.THUNDER).build()));
        assertTrue(ConversationTopic.AREA_UNDERGROUND.isEligible(calm().underground(true).build()));
        assertTrue(ConversationTopic.AREA_BIOME.isEligible(calm().biome("minecraft:plains", "plains").build()));
        assertTrue(ConversationTopic.AREA_DIMENSION.isEligible(calm().dimension("minecraft:the_nether", "Nether").build()));
        assertTrue(ConversationTopic.AREA_STRUCTURE.isEligible(calm().structure("VILLAGE", "village").build()));
    }

    @Test
    void aRetellingTopicIsEligibleOnlyForItsOwnKindOfEvent() {
        ConversationSituation place = calm().recap(AdventureEvent.Kind.PLACE, "7", "village").build();
        ConversationSituation fall = calm().recap(AdventureEvent.Kind.FALL, "8", "Rin").build();
        ConversationSituation scare = calm().recap(AdventureEvent.Kind.SCARE, "9", "Peter").build();
        ConversationSituation vow = calm().recap(AdventureEvent.Kind.VOW, "10", "Rin").build();

        assertTrue(ConversationTopic.RECAP_VOW.isEligible(vow));
        assertFalse(ConversationTopic.RECAP_VOW.isEligible(scare));
        assertFalse(ConversationTopic.RECAP_SCARE.isEligible(vow));
        assertEquals("10", ConversationTopic.RECAP_VOW.subjectKey(vow));
        assertArrayEquals(new String[] {"Rin", "Mia", "Peter", ""}, ConversationTopic.RECAP_VOW.openerArgs(vow));
        assertEquals("banter.recap.reply", ConversationTopic.RECAP_VOW.fixedReplyKey().orElseThrow());
        assertTrue(ConversationTopic.RECAP_VOW.isRecap());
        assertTrue(ConversationTopic.RECAP_PLACE.isEligible(place));
        assertFalse(ConversationTopic.RECAP_FALL.isEligible(place));
        assertTrue(ConversationTopic.RECAP_FALL.isEligible(fall));
        assertFalse(ConversationTopic.RECAP_SCARE.isEligible(fall));
        assertTrue(ConversationTopic.RECAP_SCARE.isEligible(scare));
        assertFalse(ConversationTopic.RECAP_PLACE.isEligible(scare));
    }

    @Test
    void aRetellingOpenerGetsTheSubjectTheHearerAndTheOwnerAndTracksTheEvent() {
        ConversationSituation situation = calm().recap(AdventureEvent.Kind.PLACE, "7", "ancient city").build();

        assertArrayEquals(new String[] {"ancient city", "Mia", "Peter", ""}, ConversationTopic.RECAP_PLACE.openerArgs(situation));
        assertEquals("7", ConversationTopic.RECAP_PLACE.subjectKey(situation));
        assertTrue(ConversationTopic.RECAP_PLACE.isRecap());
        assertFalse(ConversationTopic.OWNER_HURT.isRecap());
        assertEquals("banter.recap.reply", ConversationTopic.RECAP_FALL.fixedReplyKey().orElseThrow());
    }

    @Test
    void aWorkTopicIsEligibleOnlyForTheJobThePairIsDoing() {
        ConversationSituation mining = calm().work("mining").build();

        for (ConversationTopic topic : ConversationTopic.values()) {
            assertEquals(topic == ConversationTopic.WORK_MINING, topic.isEligible(mining), topic + " against a mining pair");
        }
        assertTrue(ConversationTopic.WORK_MINING.isWork());
        assertFalse(ConversationTopic.RECAP_PLACE.isWork());
    }

    @Test
    void everyWorkJobHasItsOwnTopicAndNoWorkTopicTracksASubject() {
        for (String job : new String[] {"mining", "wood_cutting", "farming", "fishing", "husbandry", "cooking", "smelting", "crafting"}) {
            ConversationSituation situation = calm().work(job).build();
            long eligible = java.util.Arrays.stream(ConversationTopic.values()).filter(topic -> topic.isEligible(situation)).count();
            assertEquals(1L, eligible, job);
            ConversationTopic topic = ConversationTopic.valueOf("WORK_" + job.toUpperCase(java.util.Locale.ROOT));
            assertEquals("", topic.subjectKey(situation));
            assertFalse(topic.requiresNewSubject());
            assertEquals(java.util.Optional.of("banter.work.reply"), topic.fixedReplyKey());
        }
    }

    @Test
    void aWorkOpenerAddressesThePartner() {
        String[] args = ConversationTopic.WORK_FARMING.openerArgs(calm().work("farming").build());

        assertEquals("Mia", args[1]);
        assertEquals("Peter", args[2]);
    }

    @Test
    void weatherIsRainOnlyWhileItRainsAndThunderOnlyDuringAStorm() {
        assertEquals(ConversationSituation.Weather.CLEAR, ConversationSituation.Weather.of(false, false));
        assertEquals(ConversationSituation.Weather.CLEAR, ConversationSituation.Weather.of(false, true));
        assertEquals(ConversationSituation.Weather.RAIN, ConversationSituation.Weather.of(true, false));
        assertEquals(ConversationSituation.Weather.THUNDER, ConversationSituation.Weather.of(true, true));
    }

    @Test
    void undergroundMeansNoSkyAndTwelveBlocksBelowSeaLevel() {
        assertTrue(ConversationSituation.isUnderground(false, 51, 63));
        assertFalse(ConversationSituation.isUnderground(false, 52, 63));
        assertFalse(ConversationSituation.isUnderground(true, 0, 63));
        assertTrue(ConversationSituation.isUnderground(false, -80, -63));
        assertFalse(ConversationSituation.isUnderground(false, -60, -63));
    }

    @Test
    void novelPlacesTrackTheirOwnKeyAndOtherTopicsTrackNone() {
        ConversationSituation situation = calm()
                .biome("minecraft:plains", "plains")
                .dimension("minecraft:the_nether", "Nether")
                .structure("VILLAGE", "village")
                .weather(ConversationSituation.Weather.RAIN)
                .build();

        assertEquals("minecraft:plains", ConversationTopic.AREA_BIOME.subjectKey(situation));
        assertEquals("minecraft:the_nether", ConversationTopic.AREA_DIMENSION.subjectKey(situation));
        assertEquals("VILLAGE", ConversationTopic.AREA_STRUCTURE.subjectKey(situation));
        assertEquals("RAIN", ConversationTopic.AREA_WEATHER.subjectKey(situation));
        assertEquals("", ConversationTopic.OWNER_HURT.subjectKey(situation));
    }

    @Test
    void openersReceiveTheSubjectThePartnerTheOwnerAndAnExtra() {
        ConversationSituation situation = calm()
                .biome("minecraft:cherry_grove", "cherry grove")
                .partnerDefeatCount(31)
                .weather(ConversationSituation.Weather.THUNDER)
                .build();

        assertArrayEquals(new String[] {"Peter", "Mia", "Peter", ""}, ConversationTopic.OWNER_HURT.openerArgs(situation));
        assertArrayEquals(new String[] {"Mia", "Mia", "Peter", "31"}, ConversationTopic.PARTNER_VETERAN.openerArgs(situation));
        assertArrayEquals(new String[] {"Mia", "Mia", "Peter", ""}, ConversationTopic.PARTNER_HURT.openerArgs(situation));
        assertArrayEquals(new String[] {"cherry grove", "Mia", "Peter", ""}, ConversationTopic.AREA_BIOME.openerArgs(situation));
        assertArrayEquals(new String[] {"thunder", "Mia", "Peter", ""}, ConversationTopic.AREA_WEATHER.openerArgs(situation));
    }
}
