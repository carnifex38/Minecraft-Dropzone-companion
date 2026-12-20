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

    @Test
    void aDetailAtTheStartOfALineIsCapitalized() {
        assertEquals("Obsidian is beyond this pick.", DialogueDetail.format("%s is beyond this pick.", "chat.cmd_mine_no_pickaxe", "Obsidian"));
        assertEquals("Zombie ahead! I've got this.", DialogueDetail.format("%s ahead! I've got this.", "event.mob_encounter", "Zombie"));
        assertEquals("Iron ore, and a good vein of it.", DialogueDetail.format("%s, and a good vein of it.", "event.ore_found", "Iron Ore"));
        assertEquals("A village is about 12 blocks to the north, I'd say.", DialogueDetail.format("%s, I'd say.", "chat.query.locate_found", "a Village is about 12 blocks to the north"));
    }

    @Test
    void aDetailAfterTheEndOfASentenceIsCapitalized() {
        assertEquals("Nothing yet. Zombie ahead.", DialogueDetail.format("Nothing yet. %s ahead.", "event.mob_encounter", "Zombie"));
        assertEquals("Watch out! Zombie ahead.", DialogueDetail.format("Watch out! %s ahead.", "event.mob_encounter", "Zombie"));
        assertEquals("Ready? Zombie ahead.", DialogueDetail.format("Ready? %s ahead.", "event.mob_encounter", "Zombie"));
        assertEquals("He said \"go.\" Zombie ahead.", DialogueDetail.format("He said \"go.\" %s ahead.", "event.mob_encounter", "Zombie"));
    }

    @Test
    void aDetailInTheMiddleOfASentenceStaysLowercase() {
        assertEquals("Spotted a zombie ahead.", DialogueDetail.format("Spotted a %s ahead.", "event.mob_encounter", "Zombie"));
        assertEquals("Okay, so, zombie.", DialogueDetail.format("Okay, so, %s.", "event.mob_encounter", "Zombie"));
        assertEquals("Listen up: zombie.", DialogueDetail.format("Listen up: %s.", "event.mob_encounter", "Zombie"));
        assertEquals("No sign of a village nearby.", DialogueDetail.format("No sign of %s nearby.", "chat.query.locate_not_found", "a Village"));
    }

    @Test
    void anEllipsisDoesNotStartASentence() {
        assertEquals("I think... a village is about 12 blocks to the north. I'm sure.", DialogueDetail.format("I think... %s. I'm sure.", "chat.query.locate_found", "a Village is about 12 blocks to the north"));
    }

    @Test
    void anArticleBeforeTheSlotIsNotASentenceStartSoOnlyTheArticleKeepsItsCapital() {
        assertEquals("An enderman! Perfect.", DialogueDetail.format("A %s! Perfect.", "event.mob_encounter", "Enderman"));
    }

    @Test
    void aCompanionNameAtTheStartOfALineIsCapitalizedAndOtherwiseKeepsItsCase() {
        assertEquals("Luna fights.", DialogueDetail.format("%s fights.", "event.ally_in_combat", "luna"));
        assertEquals("Help Luna.", DialogueDetail.format("Help %s.", "event.ally_in_combat", "Luna"));
    }

    @Test
    void aLineWithoutAnyDetailIsUntouchedByTheCapitalization() {
        assertEquals("Hello there.", DialogueDetail.format("Hello there.", "greeting", ""));
        assertEquals("", DialogueDetail.capitalizeAtSentenceStart("%s down.", ""));
    }
}
