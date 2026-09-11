package com.dorosz.dropzone.ai.formation;

import java.util.Optional;

public record FormationSlot(int col, int row) {
    public static final int GRID_RADIUS = 2;

    public FormationSlot {
        if (!isAssignable(col, row)) {
            throw new IllegalArgumentException("Not an assignable formation slot: col=" + col + " row=" + row);
        }
    }

    public static boolean isAssignable(int col, int row) {
        return Math.abs(col) <= GRID_RADIUS && Math.abs(row) <= GRID_RADIUS && !(col == 0 && row == 0);
    }

    public static Optional<FormationSlot> of(int col, int row) {
        return isAssignable(col, row) ? Optional.of(new FormationSlot(col, row)) : Optional.empty();
    }
}
