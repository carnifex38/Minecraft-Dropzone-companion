package com.dorosz.dropzone.entity;

public final class AdventureSettingsMigration {
    public static final String VERSION_KEY = "AdventureSettingsVersion";
    public static final int CURRENT_VERSION = 1;

    private static final int MINE_WHILE_FOLLOWING_TOGGLE_INDEX = 1;
    private static final boolean LEGACY_MINE_WHILE_FOLLOWING_DEFAULT = true;
    private static final int FISH_WHILE_FOLLOWING_TOGGLE_INDEX = 0;
    private static final int LEGACY_AUTO_FISHING_FIELD_INDEX = 0;

    private AdventureSettingsMigration() {
    }

    public static WorkJobSettings forMining(boolean jobEnabled, WorkJobSettings legacy) {
        boolean[] toggles = legacy.taskToggles();
        boolean legacyOn = toggles.length > MINE_WHILE_FOLLOWING_TOGGLE_INDEX
                ? toggles[MINE_WHILE_FOLLOWING_TOGGLE_INDEX]
                : LEGACY_MINE_WHILE_FOLLOWING_DEFAULT;
        return legacy.withTaskToggle(WorkJob.MINING, MINE_WHILE_FOLLOWING_TOGGLE_INDEX, jobEnabled && legacyOn);
    }

    public static WorkJobSettings forFishing(boolean jobEnabled, WorkJobSettings legacy) {
        boolean legacyOn = legacy.fieldIndex() == LEGACY_AUTO_FISHING_FIELD_INDEX;
        return legacy.withTaskToggle(WorkJob.FISHING, FISH_WHILE_FOLLOWING_TOGGLE_INDEX, jobEnabled && legacyOn);
    }
}
