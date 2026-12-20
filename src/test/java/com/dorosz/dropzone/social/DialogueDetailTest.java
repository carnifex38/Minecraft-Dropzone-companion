package com.dorosz.dropzone.social;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DialogueDetailTest {
    @Test
    void aCompanionNameKeepsItsCaseInEveryBanterLine() {
        assertEquals("Luna", DialogueDetail.forTrigger("banter.friendly.open", "Luna"));
        assertEquals("Luna", DialogueDetail.forTrigger("banter.neutral.reply", "Luna"));
        assertEquals("Luna", DialogueDetail.forTrigger("banter.rival.open", "Luna"));
    }

    @Test
    void aCompanionNameKeepsItsCaseInEveryAllyLine() {
        assertEquals("Luna", DialogueDetail.forTrigger("event.ally_in_combat", "Luna"));
        assertEquals("Luna", DialogueDetail.forTrigger("event.ally_recovered_field", "Luna"));
        assertEquals("Luna", DialogueDetail.forTrigger("event.ally_recovered_home", "Luna"));
    }

    @Test
    void aRememberedNameKeepsItsCaseWhenTheCompanionRecallsIt() {
        assertEquals("Luna", DialogueDetail.forTrigger("callback.banter.friendly", "Luna"));
        assertEquals("Luna", DialogueDetail.forTrigger("callback.event.ally_in_combat", "Luna"));
    }

    @Test
    void everyOtherDetailIsLowercasedSoItReadsMidSentence() {
        assertEquals("zombie", DialogueDetail.forTrigger("event.mob_encounter", "Zombie"));
        assertEquals("iron ore", DialogueDetail.forTrigger("event.ore_found", "Iron Ore"));
        assertEquals("coal ore, iron ore", DialogueDetail.forTrigger("chat.query.recall_found", "Coal Ore, Iron Ore"));
        assertEquals("zombie", DialogueDetail.forTrigger("callback.event.mob_defeated", "Zombie"));
        assertEquals("a village is about 12 blocks to the north", DialogueDetail.forTrigger("chat.query.locate_found", "A Village is about 12 blocks to the north"));
    }

    @Test
    void onlyKeysThatNameACompanionAreRecognised() {
        assertTrue(DialogueDetail.namesACompanion("banter.friendly.open"));
        assertTrue(DialogueDetail.namesACompanion("callback.event.ally_recovered_home"));
        assertFalse(DialogueDetail.namesACompanion("event.mob_defeated"));
        assertFalse(DialogueDetail.namesACompanion("callback.event.ore_found"));
        assertFalse(DialogueDetail.namesACompanion("chat.cmd_attack"));
    }

    @Test
    void aVowelInitialNameTurnsAIntoAn() {
        assertEquals("Something's out there - an enderman. Stay sharp.", DialogueDetail.format("Something's out there - a %s. Stay sharp.", "event.mob_encounter", "Enderman"));
        assertEquals("an iron golem", DialogueDetail.format("a %s", "event.mob_encounter", "Iron Golem"));
        assertEquals("an elder guardian", DialogueDetail.format("a %s", "chat.cmd_attack", "Elder Guardian"));
    }

    @Test
    void aCapitalArticleKeepsItsCapital() {
        assertEquals("An evoker! Perfect.", DialogueDetail.format("A %s! Perfect.", "event.mob_encounter", "Evoker"));
        assertEquals("A zombie! Perfect.", DialogueDetail.format("A %s! Perfect.", "event.mob_encounter", "Zombie"));
    }

    @Test
    void aConsonantInitialNameKeepsOrRestoresA() {
        assertEquals("a zombie", DialogueDetail.format("a %s", "event.mob_encounter", "Zombie"));
        assertEquals("a zombie", DialogueDetail.format("an %s", "event.mob_encounter", "Zombie"));
        assertEquals("an enderman", DialogueDetail.format("an %s", "event.mob_encounter", "Enderman"));
    }

    @Test
    void onlyAWholeWordArticleDirectlyBeforeTheSlotIsAdjusted() {
        assertEquals("Dan fights the enderman", DialogueDetail.format("Dan fights the %s", "event.mob_encounter", "Enderman"));
        assertEquals("Sedan enderman", DialogueDetail.format("Sedan %s", "event.mob_encounter", "Enderman"));
        assertEquals("a quick look at an %s, a zombie after", DialogueDetail.agreeArticles("a quick look at a %s, a zombie after", "enderman"));
        assertEquals("Trust me on enderman", DialogueDetail.format("Trust me on %s", "event.mob_encounter", "Enderman"));
    }

    @Test
    void aLineWithoutADetailIsLeftExactlyAsWritten() {
        assertEquals("a %s", DialogueDetail.agreeArticles("a %s", ""));
        assertEquals("an %s", DialogueDetail.agreeArticles("an %s", ""));
    }

    @Test
    void aCompanionNameAfterAnArticleKeepsItsCase() {
        assertEquals("an Ernie", DialogueDetail.format("a %s", "banter.friendly.open", "Ernie"));
    }
}
