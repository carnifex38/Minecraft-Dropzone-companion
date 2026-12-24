package com.dorosz.dropzone.compat;

import java.util.Optional;

public final class CompanionBodyAnimation {
    private static volatile String modAnimatingTheWholeBody;

    private CompanionBodyAnimation() {}

    public static void takenOverBy(String modId) {
        modAnimatingTheWholeBody = modId;
    }

    public static boolean isTakenOver() {
        return modAnimatingTheWholeBody != null;
    }

    public static Optional<String> modAnimatingTheWholeBody() {
        return Optional.ofNullable(modAnimatingTheWholeBody);
    }
}
