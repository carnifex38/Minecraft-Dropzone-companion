package com.dorosz.dropzone.client.gui;

import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.network.CompanionListPayload;

final class CompanionModeColor {
    private static final int IDLE = 0xFFAAAAAA;
    private static final int HOME = 0xFFFFD447;
    private static final int FOLLOWING = 0xFF5CE65C;
    private static final int RECOVERING = 0xFFE08A3C;
    private static final int READY_TO_SUMMON = FOLLOWING;

    private CompanionModeColor() {}

    static int of(CompanionListPayload.Entry entry) {
        return entry.awayRecovering() ? RECOVERING : of(entry.mode());
    }

    static int whereabouts(CompanionListPayload.Entry entry, long gameTime, int usualColor) {
        if (entry.ticksUntilSummon(gameTime) > 0L) {
            return RECOVERING;
        }
        return entry.awayRecovering() ? READY_TO_SUMMON : usualColor;
    }

    static int of(CompanionMode mode) {
        return switch (mode) {
            case FOLLOW -> FOLLOWING;
            case HOME -> HOME;
            default -> IDLE;
        };
    }
}
