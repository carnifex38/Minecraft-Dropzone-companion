package com.dorosz.dropzone.client.gui;

enum SparringRingTone {
    GO(0xFF2F8F5B, 0xFF3FB574, 0xFF7DE3A6),
    WAITING(0xFF9A6B14, 0xFFB98320, 0xFFF2C94C),
    LIVE(0xFF7A2A25, 0xFF7A2A25, 0xFFE2574C),
    UNAVAILABLE(0xFF2A2A2A, 0xFF2A2A2A, 0xFF4A4A4A),
    PLAIN(0xFF333333, 0xFF4A4A4A, 0xFF6A6A6A);

    private final int fill;
    private final int hoveredFill;
    private final int border;

    SparringRingTone(int fill, int hoveredFill, int border) {
        this.fill = fill;
        this.hoveredFill = hoveredFill;
        this.border = border;
    }

    int fill(boolean hovered) {
        return hovered ? this.hoveredFill : this.fill;
    }

    int border() {
        return this.border;
    }

    static SparringRingTone of(boolean lobby, boolean mayRing, boolean severalOwners, boolean markedReady) {
        if (!lobby) {
            return LIVE;
        }
        if (!mayRing) {
            return UNAVAILABLE;
        }
        return severalOwners && markedReady ? WAITING : GO;
    }
}
