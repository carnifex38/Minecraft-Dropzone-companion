package com.dorosz.dropzone.entity;

public enum WorkJob {
    MINING(true, false),
    FISHING(false),
    FARMING(),
    HUSBANDRY(true, true, true, true, true),
    WOOD_CUTTING(false),
    COOKING(),
    SMELTING(),
    CRAFTING(),
    COURIER(true);

    private final boolean[] defaultTaskToggles;

    WorkJob(boolean... defaultTaskToggles) {
        this.defaultTaskToggles = defaultTaskToggles;
    }

    public int taskToggleCount() {
        return this.defaultTaskToggles.length;
    }

    public boolean defaultTaskToggle(int toggleIndex) {
        return toggleIndex >= 0 && toggleIndex < this.defaultTaskToggles.length && this.defaultTaskToggles[toggleIndex];
    }
}
