package com.dorosz.dropzone.social.notice;

import java.util.OptionalLong;

public final class OwnerPresence {
    public static final double ARRIVAL_BLOCKS = 16.0D;
    public static final double DEPARTURE_BLOCKS = 48.0D;

    private boolean present;

    public OptionalLong observe(NoticeLedger ledger, double distanceBlocks, long now) {
        if (this.present) {
            if (distanceBlocks > DEPARTURE_BLOCKS) {
                this.present = false;
            } else {
                ledger.markPresent(now);
            }
            return OptionalLong.empty();
        }
        if (distanceBlocks > ARRIVAL_BLOCKS) {
            return OptionalLong.empty();
        }
        this.present = true;
        long lastPresent = ledger.lastPresentTick();
        ledger.markPresent(now);
        if (lastPresent == NoticeLedger.UNKNOWN || lastPresent > now) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(now - lastPresent);
    }
}
