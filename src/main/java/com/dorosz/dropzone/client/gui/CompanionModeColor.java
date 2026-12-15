package com.dorosz.dropzone.client.gui;

import com.dorosz.dropzone.entity.CompanionMode;

final class CompanionModeColor {
    private static final int IDLE = 0xFFAAAAAA;
    private static final int HOME = 0xFFFFD447;
    private static final int FOLLOWING = 0xFF5CE65C;

    private CompanionModeColor() {}

    static int of(CompanionMode mode) {
        return switch (mode) {
            case FOLLOW -> FOLLOWING;
            case HOME -> HOME;
            default -> IDLE;
        };
    }
}
