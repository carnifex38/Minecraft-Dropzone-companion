package com.dorosz.dropzone.client.wheel;

public final class PartyTargets {
    public static final int ALL = 0;

    private PartyTargets() {
    }

    public static boolean isSelectable(int target, int companionCount) {
        return target >= ALL && target <= companionCount;
    }

    public static int clamp(int target, int companionCount) {
        return isSelectable(target, companionCount) ? target : ALL;
    }

    public static int step(int current, int delta, int companionCount) {
        return Math.floorMod(clamp(current, companionCount) + delta, companionCount + 1);
    }
}
