package com.dorosz.dropzone.client.render;

public final class CompanionPoseAnimators {
    private static volatile CompanionPoseAnimator current = CompanionPoseAnimator.NONE;

    private CompanionPoseAnimators() {
    }

    public static CompanionPoseAnimator current() {
        return current;
    }

    public static void install(CompanionPoseAnimator animator) {
        current = animator;
    }

    public static void uninstall(CompanionPoseAnimator animator) {
        if (current == animator) {
            current = CompanionPoseAnimator.NONE;
        }
    }
}
