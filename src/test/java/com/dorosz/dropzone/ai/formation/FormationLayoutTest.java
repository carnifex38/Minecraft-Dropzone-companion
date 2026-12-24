package com.dorosz.dropzone.ai.formation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class FormationLayoutTest {
    private static UUID id(int n) {
        return new UUID(0L, n);
    }

    private static FormationLayout.Member auto(int n) {
        return new FormationLayout.Member(id(n), Optional.empty());
    }

    private static FormationLayout.Member manual(int n, int col, int row) {
        return new FormationLayout.Member(id(n), Optional.of(new FormationSlot(col, row)));
    }

    private static List<FormationLayout.Member> autos(int count) {
        List<FormationLayout.Member> members = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            members.add(auto(i));
        }
        return members;
    }

    private static Set<FormationSlot> slotsOf(Map<UUID, FormationSlot> assigned) {
        return Set.copyOf(assigned.values());
    }

    @Test
    void singleAutomaticMemberStandsInTheMiddleOfTheBackRow() {
        Map<UUID, FormationSlot> assigned = FormationLayout.assign(autos(1));

        assertEquals(Map.of(id(1), new FormationSlot(0, 2)), assigned);
    }

    @Test
    void twoAutomaticMembersTakeTheBackCornersInIdOrder() {
        Map<UUID, FormationSlot> assigned = FormationLayout.assign(autos(2));

        assertEquals(new FormationSlot(-2, 2), assigned.get(id(1)));
        assertEquals(new FormationSlot(2, 2), assigned.get(id(2)));
    }

    @Test
    void threeToFiveMembersFillTheBackRowFromTheCornersInwards() {
        assertEquals(Set.of(new FormationSlot(-2, 2), new FormationSlot(0, 2), new FormationSlot(2, 2)),
                slotsOf(FormationLayout.assign(autos(3))));
        assertEquals(Set.of(new FormationSlot(-2, 2), new FormationSlot(-1, 2), new FormationSlot(1, 2), new FormationSlot(2, 2)),
                slotsOf(FormationLayout.assign(autos(4))));
        assertEquals(Set.of(new FormationSlot(-2, 2), new FormationSlot(-1, 2), new FormationSlot(0, 2),
                        new FormationSlot(1, 2), new FormationSlot(2, 2)),
                slotsOf(FormationLayout.assign(autos(5))));
    }

    @Test
    void sixthMemberStartsTheRowNearerTheOwner() {
        Map<UUID, FormationSlot> assigned = FormationLayout.assign(autos(6));

        assertEquals(6, assigned.size());
        assertEquals(new FormationSlot(0, 1), assigned.get(id(6)));
    }

    @Test
    void manualSlotsWinAndAutomaticMembersFillAroundThem() {
        Map<UUID, FormationSlot> assigned = FormationLayout.assign(List.of(manual(1, 0, 1), auto(2)));

        assertEquals(new FormationSlot(0, 1), assigned.get(id(1)));
        assertEquals(new FormationSlot(0, 2), assigned.get(id(2)));
    }

    @Test
    void duplicateManualSlotsKeepTheLowerIdAndDemoteTheOther() {
        Map<UUID, FormationSlot> assigned = FormationLayout.assign(List.of(manual(2, 0, 1), manual(1, 0, 1)));

        assertEquals(new FormationSlot(0, 1), assigned.get(id(1)));
        assertEquals(new FormationSlot(0, 2), assigned.get(id(2)));
    }

    @Test
    void assignmentIgnoresInputOrder() {
        List<FormationLayout.Member> members = new ArrayList<>(List.of(auto(3), manual(5, 2, -1), auto(1), auto(4), auto(2)));
        Map<UUID, FormationSlot> expected = FormationLayout.assign(members);

        Collections.reverse(members);
        assertEquals(expected, FormationLayout.assign(members));
    }

    @Test
    void membersBeyondTheGridGetNoSlot() {
        Map<UUID, FormationSlot> assigned = FormationLayout.assign(autos(26));

        assertEquals(24, assigned.size());
        assertFalse(assigned.containsKey(id(26)));
        assertEquals(24, slotsOf(assigned).size());
    }

    @Test
    void lineOrderPutsTheClosestRowFirstThenTheCentreOfEachRow() {
        Map<UUID, FormationSlot> slots = Map.of(
                id(1), new FormationSlot(0, 2),
                id(2), new FormationSlot(1, 1),
                id(3), new FormationSlot(-1, 1),
                id(4), new FormationSlot(0, 1),
                id(5), new FormationSlot(0, -1));

        assertEquals(List.of(id(5), id(4), id(3), id(2), id(1)), FormationLayout.lineOrder(slots));
    }
}
