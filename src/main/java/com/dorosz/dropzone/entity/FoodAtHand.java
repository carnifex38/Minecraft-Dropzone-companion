package com.dorosz.dropzone.entity;

public enum FoodAtHand {
    OFF(0),
    THREE(3),
    FIVE(5),
    EIGHT(8),
    TWELVE(12),
    SIXTEEN(16);

    public static final FoodAtHand DEFAULT = FIVE;

    private final int items;

    FoodAtHand(int items) {
        this.items = items;
    }

    public int items() {
        return this.items;
    }
}
