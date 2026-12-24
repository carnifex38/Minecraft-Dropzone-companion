package com.dorosz.dropzone.ai.formation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class FormationLayout {
    private FormationLayout() {}

    public record Member(UUID id, Optional<FormationSlot> manualSlot) {}

    private static final int[] ROW_FILL_ORDER = {FormationSlot.GRID_RADIUS, 1, 0, -1, -2};
    private static final int[][] SYMMETRIC_COLUMNS = {
            {},
            {0},
            {-1, 1},
            {-1, 0, 1},
            {-2, -1, 1, 2},
            {-2, -1, 0, 1, 2}
    };
    private static final int[][] SPREAD_TO_THE_CORNERS_COLUMNS = {
            {},
            {0},
            {-2, 2},
            {-2, 0, 2},
            {-2, -1, 1, 2},
            {-2, -1, 0, 1, 2}
    };
    private static final Comparator<FormationSlot> LINE_ORDER = Comparator
            .comparingInt(FormationSlot::row)
            .thenComparingInt(slot -> Math.abs(slot.col()))
            .thenComparingInt(FormationSlot::col);
    private static final Comparator<Integer> CLOSEST_TO_CENTRE = Comparator
            .comparingInt((Integer col) -> Math.abs(col))
            .thenComparingInt(col -> col);

    public static Map<UUID, FormationSlot> assign(Collection<Member> members) {
        List<Member> ordered = new ArrayList<>(members);
        ordered.sort(Comparator.comparing(Member::id));

        Map<UUID, FormationSlot> assigned = new HashMap<>();
        Set<FormationSlot> taken = new HashSet<>();
        List<UUID> automatic = new ArrayList<>();
        for (Member member : ordered) {
            Optional<FormationSlot> manual = member.manualSlot();
            if (manual.isPresent() && taken.add(manual.get())) {
                assigned.put(member.id(), manual.get());
            } else {
                automatic.add(member.id());
            }
        }

        int next = 0;
        for (int row : ROW_FILL_ORDER) {
            if (next >= automatic.size()) {
                break;
            }
            for (int col : chooseColumns(row, automatic.size() - next, taken)) {
                FormationSlot slot = new FormationSlot(col, row);
                taken.add(slot);
                assigned.put(automatic.get(next++), slot);
            }
        }
        return assigned;
    }

    public static List<UUID> lineOrder(Map<UUID, FormationSlot> slots) {
        List<Map.Entry<UUID, FormationSlot>> entries = new ArrayList<>(slots.entrySet());
        entries.sort(Map.Entry.<UUID, FormationSlot>comparingByValue(LINE_ORDER).thenComparing(Map.Entry.comparingByKey()));
        return entries.stream().map(Map.Entry::getKey).toList();
    }

    private static List<Integer> chooseColumns(int row, int wanted, Set<FormationSlot> taken) {
        List<Integer> free = new ArrayList<>();
        for (int col = -FormationSlot.GRID_RADIUS; col <= FormationSlot.GRID_RADIUS; col++) {
            if (FormationSlot.isAssignable(col, row) && !taken.contains(new FormationSlot(col, row))) {
                free.add(col);
            }
        }
        int count = Math.min(wanted, free.size());
        List<Integer> chosen = new ArrayList<>();
        int[][] preferred = Math.abs(row) == FormationSlot.GRID_RADIUS ? SPREAD_TO_THE_CORNERS_COLUMNS : SYMMETRIC_COLUMNS;
        for (int col : preferred[count]) {
            if (free.contains(col)) {
                chosen.add(col);
            }
        }
        List<Integer> padding = new ArrayList<>(free);
        padding.sort(CLOSEST_TO_CENTRE);
        for (int col : padding) {
            if (chosen.size() >= count) {
                break;
            }
            if (!chosen.contains(col)) {
                chosen.add(col);
            }
        }
        chosen.sort(Comparator.naturalOrder());
        return chosen;
    }
}
