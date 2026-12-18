package com.dorosz.dropzone.client.wheel;

import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.homebase.PartyOrderKind;

public enum PartyOrder {
    ATTACK(null),
    FOLLOW(PartyOrderKind.FOLLOW),
    HOLD(PartyOrderKind.HOLD),
    MOVE(null),
    STANCE(PartyOrderKind.NEXT_STANCE);

    public static final long STANCE_CONFIRMATION_HOLD_MILLIS = 500L;

    private static final double FULL_TURN_DEGREES = 360.0D;

    @Nullable
    private final PartyOrderKind sentKind;

    PartyOrder(@Nullable PartyOrderKind sentKind) {
        this.sentKind = sentKind;
    }

    public Optional<PartyOrderKind> sentKind() {
        return Optional.ofNullable(this.sentKind);
    }

    public long confirmationHoldMillis() {
        return this == STANCE ? STANCE_CONFIRMATION_HOLD_MILLIS : 0L;
    }

    public boolean needsAim() {
        return this == ATTACK || this == MOVE;
    }

    public double centerDegreesClockwiseFromUp() {
        return this.ordinal() * sliceDegrees();
    }

    public static double sliceDegrees() {
        return FULL_TURN_DEGREES / values().length;
    }

    public static double halfSliceDegrees() {
        return sliceDegrees() / 2.0D;
    }

    public static PartyOrder atSliceIndex(int sliceIndex) {
        return values()[Math.floorMod(sliceIndex, values().length)];
    }
}
