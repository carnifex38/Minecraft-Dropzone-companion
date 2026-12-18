package com.dorosz.dropzone.client.feedback;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.dorosz.dropzone.homebase.PartyFeedbackKind;

class OrderMarkerBookTest {
    private static final long START = 1_000L;

    private static List<String> payloads(OrderMarkerBook<String> book, long now) {
        return book.active(now).stream().map(OrderMarkerBook.Entry::payload).toList();
    }

    @Test
    void aFreshBookShowsNothing() {
        assertTrue(new OrderMarkerBook<String>().active(START).isEmpty());
    }

    @Test
    void aPlacedMarkerIsActiveUntilItsLifetimeIsUp() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MOVE, List.of(1), "beam", START);

        assertEquals(List.of("beam"), payloads(book, START));
        assertEquals(List.of("beam"), payloads(book, START + OrderMarkerTimeline.MOVE_LIFETIME_TICKS - 1));
        assertTrue(payloads(book, START + OrderMarkerTimeline.MOVE_LIFETIME_TICKS).isEmpty());
    }

    @Test
    void eachKindKeepsItsOwnLifetime() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MOVE, List.of(1), "beam", START);
        book.place(PartyFeedbackKind.ATTACK, List.of(2), "target", START);
        book.place(PartyFeedbackKind.MINE, List.of(3), "vein", START);

        assertEquals(3, book.active(START + OrderMarkerTimeline.ATTACK_LIFETIME_TICKS - 1).size());
        assertEquals(List.of("beam", "vein"), payloads(book, START + OrderMarkerTimeline.ATTACK_LIFETIME_TICKS));
        assertEquals(List.of("vein"), payloads(book, START + OrderMarkerTimeline.MOVE_LIFETIME_TICKS));
        assertTrue(payloads(book, START + OrderMarkerTimeline.MINE_LIFETIME_TICKS).isEmpty());
    }

    @Test
    void aNewOrderForTheSameCompanionReplacesItsOldMarker() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MINE, List.of(1), "vein", START);
        book.place(PartyFeedbackKind.ATTACK, List.of(1), "target", START + 10);

        assertEquals(List.of("target"), payloads(book, START + 11));
    }

    @Test
    void aSecondMoveForTheSameCompanionReplacesTheFirstBeam() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MOVE, List.of(1), "first", START);
        book.place(PartyFeedbackKind.MOVE, List.of(1), "second", START + 5);

        assertEquals(List.of("second"), payloads(book, START + 6));
    }

    @Test
    void aMarkerForAnotherCompanionIsLeftAlone() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MINE, List.of(1), "vein", START);
        book.place(PartyFeedbackKind.MOVE, List.of(2), "beam", START + 10);

        assertEquals(List.of("vein", "beam"), payloads(book, START + 11));
    }

    @Test
    void aNewOrderForOnlyPartOfAGroupKeepsTheMarkerForTheRest() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MINE, List.of(1, 2), "vein", START);
        book.place(PartyFeedbackKind.MOVE, List.of(1), "beam", START + 10);

        assertEquals(List.of("vein", "beam"), payloads(book, START + 11));
    }

    @Test
    void aNewOrderForTheWholeGroupReplacesTheirMarker() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MINE, List.of(1, 2), "vein", START);
        book.place(PartyFeedbackKind.ATTACK, List.of(2, 1, 3), "target", START + 10);

        assertEquals(List.of("target"), payloads(book, START + 11));
    }

    @Test
    void aNewOrderForOneCompanionClearsAMarkerThatOnlyThatCompanionHad() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MOVE, List.of(1), "solo", START);
        book.place(PartyFeedbackKind.MOVE, List.of(1, 2), "pair", START + 10);

        assertEquals(List.of("pair"), payloads(book, START + 11));
    }

    @Test
    void aReleaseClearsTheMarkersOfTheReleasedCompanionsAndDrawsNothing() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MOVE, List.of(1), "beam", START);
        book.place(PartyFeedbackKind.MINE, List.of(2), "vein", START);
        book.place(PartyFeedbackKind.RELEASE, List.of(1), "ignored", START + 10);

        assertEquals(List.of("vein"), payloads(book, START + 11));
    }

    @Test
    void aMarkerNamingNoCompanionIsNotKept() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MOVE, Set.of(), "orphan", START);

        assertTrue(payloads(book, START).isEmpty());
    }

    @Test
    void aClockThatRunsBackwardsDropsTheMarker() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MOVE, List.of(1), "beam", START);

        assertTrue(payloads(book, START - 500).isEmpty());
        assertTrue(payloads(book, START).isEmpty());
    }

    @Test
    void clearingEmptiesTheBook() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MOVE, List.of(1), "beam", START);
        book.place(PartyFeedbackKind.MINE, List.of(2), "vein", START);
        book.clear();

        assertTrue(payloads(book, START).isEmpty());
    }

    @Test
    void theActiveListIsASnapshotThatLaterPlacementsDoNotChange() {
        OrderMarkerBook<String> book = new OrderMarkerBook<>();
        book.place(PartyFeedbackKind.MOVE, List.of(1), "beam", START);
        List<OrderMarkerBook.Entry<String>> snapshot = book.active(START);
        book.place(PartyFeedbackKind.MOVE, List.of(1), "newer", START + 1);

        assertEquals(1, snapshot.size());
        assertEquals("beam", snapshot.get(0).payload());
    }
}
