package com.dorosz.dropzone.client.wheel;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PartyRosterTest {
    @Test
    void followersAndHeldCompanionsShareOneListInEntityIdOrder() {
        assertEquals(List.of(4, 9, 12), PartyRoster.select(List.of(12, 4), List.of(9), 3));
    }

    @Test
    void aHeldCompanionKeepsItsSlotAmongTheFollowersAroundIt() {
        assertEquals(List.of(3, 5, 8), PartyRoster.select(List.of(3, 8), List.of(5), 3));
        assertEquals(List.of(3, 8), PartyRoster.select(List.of(3, 8), List.of(), 3));
    }

    @Test
    void followersTakeTheSlotsBeforeHeldCompanionsWhenTheListIsFull() {
        assertEquals(List.of(7, 8, 9), PartyRoster.select(List.of(9, 8, 7), List.of(1), 3));
        assertEquals(List.of(1, 8, 9), PartyRoster.select(List.of(9, 8), List.of(1, 2), 3));
    }

    @Test
    void aCompanionListedAsBothFollowerAndHeldAppearsOnce() {
        assertEquals(List.of(6), PartyRoster.select(List.of(6), List.of(6), 3));
    }

    @Test
    void anEmptyPartyStaysEmpty() {
        assertEquals(List.of(), PartyRoster.select(List.of(), List.of(), 3));
    }
}
