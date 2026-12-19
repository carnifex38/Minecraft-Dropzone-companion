package com.dorosz.dropzone.social.conversation;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConversationPlannerTest {
    private static ConversationSituation.Builder calm() {
        return ConversationSituation.builder("Peter", "Mia");
    }

    @Test
    void nothingIsPlannedWhenNothingIsGoingOn() {
        assertTrue(ConversationPlanner.plan(calm().build(), new ConversationLedger(), 10000L, () -> 0.0).isEmpty());
    }

    @Test
    void theOnlyEligibleTopicIsTheOneChosen() {
        Optional<ConversationChoice> choice = ConversationPlanner.plan(
                calm().ownerHealthFraction(0.2).build(), new ConversationLedger(), 10000L, () -> 0.7);

        assertEquals(ConversationTopic.OWNER_HURT, choice.orElseThrow().topic());
    }

    @Test
    void nothingIsPlannedWhileTheLedgerIsClosed() {
        ConversationLedger ledger = new ConversationLedger();
        ledger.recordExchange(10000L);

        assertTrue(ConversationPlanner.plan(calm().ownerHealthFraction(0.2).build(), ledger, 10001L, () -> 0.0).isEmpty());
    }

    @Test
    void aTopicThatIsCoolingDownIsSkipped() {
        ConversationLedger ledger = new ConversationLedger();
        ledger.recordTopic(ConversationTopic.OWNER_HURT, "", 10000L);
        long afterTheGap = 10000L + ConversationLedger.EXCHANGE_GAP_TICKS;

        assertTrue(ConversationPlanner.plan(calm().ownerHealthFraction(0.2).build(), ledger, afterTheGap, () -> 0.0).isEmpty());
        assertEquals(ConversationTopic.OWNER_HURT, ConversationPlanner.plan(
                calm().ownerHealthFraction(0.2).build(), ledger, 10000L + ConversationTopic.OWNER_HURT.cooldownTicks(), () -> 0.0).orElseThrow().topic());
    }

    @Test
    void aPlaceTheOwnerWasAlreadyToldAboutIsSkippedButANewOneIsNot() {
        ConversationLedger ledger = new ConversationLedger();
        ledger.recordTopic(ConversationTopic.AREA_BIOME, "minecraft:plains", 10000L);
        long afterTheCooldown = 10000L + ConversationTopic.AREA_BIOME.cooldownTicks();

        assertTrue(ConversationPlanner.plan(calm().biome("minecraft:plains", "plains").build(), ledger, afterTheCooldown, () -> 0.0).isEmpty());
        ConversationChoice desert = ConversationPlanner.plan(calm().biome("minecraft:desert", "desert").build(), ledger, afterTheCooldown, () -> 0.0).orElseThrow();
        assertEquals(ConversationTopic.AREA_BIOME, desert.topic());
        assertEquals("minecraft:desert", desert.subjectKey());
    }

    @Test
    void severalEligibleTopicsAreChosenInProportionToTheirWeight() {
        ConversationSituation busy = calm().ownerHealthFraction(0.2).ownerArmorValue(20).build();
        Map<ConversationTopic, Integer> chosen = new EnumMap<>(ConversationTopic.class);
        for (int step = 0; step < 1000; step++) {
            double roll = step / 1000.0;
            ConversationPlanner.plan(busy, new ConversationLedger(), 10000L, () -> roll)
                    .ifPresent(choice -> chosen.merge(choice.topic(), 1, Integer::sum));
        }

        int hurt = chosen.get(ConversationTopic.OWNER_HURT);
        int armor = chosen.get(ConversationTopic.OWNER_ARMOR);
        assertEquals(1000, hurt + armor);
        assertEquals(ConversationTopic.OWNER_HURT.weight() / (ConversationTopic.OWNER_HURT.weight() + ConversationTopic.OWNER_ARMOR.weight()) * 1000.0, hurt, 2.0);
    }

    @Test
    void aRetoldEventBeatsTheEverydayTopicsMostOfTheTime() {
        ConversationSituation situation = calm().biome("minecraft:plains", "plains").recap(AdventureEvent.Kind.SCARE, "3", "Peter").build();
        int scare = 0;
        for (int step = 0; step < 1000; step++) {
            double roll = step / 1000.0;
            Optional<ConversationChoice> choice = ConversationPlanner.plan(situation, new ConversationLedger(), 10000L, () -> roll);
            if (choice.orElseThrow().topic() == ConversationTopic.RECAP_SCARE) {
                scare++;
            }
        }

        assertEquals(ConversationTopic.RECAP_SCARE.weight() / (ConversationTopic.RECAP_SCARE.weight() + ConversationTopic.AREA_BIOME.weight()) * 1000.0, scare, 2.0);
    }

    @Test
    void aSituationWithEveryAreaTopicStillPlansExactlyOne() {
        ConversationSituation everything = calm()
                .weather(ConversationSituation.Weather.RAIN)
                .underground(true)
                .biome("minecraft:plains", "plains")
                .dimension("minecraft:the_nether", "Nether")
                .structure("VILLAGE", "village")
                .build();

        assertTrue(ConversationPlanner.plan(everything, new ConversationLedger(), 10000L, () -> 0.5).isPresent());
    }
}
