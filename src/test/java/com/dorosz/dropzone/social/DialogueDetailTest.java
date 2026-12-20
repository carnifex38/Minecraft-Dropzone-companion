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
}
