package com.dorosz.dropzone.client.wheel;

import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.homebase.PartyOrderKind;

public enum PartyOrder {
    ATTACK(0, null),
    FOLLOW(90, PartyOrderKind.FOLLOW),
    HOLD(180, PartyOrderKind.HOLD),
    STANCE(270, PartyOrderKind.NEXT_STANCE);

    private final int centerDegreesClockwiseFromUp;
    @Nullable
    private final PartyOrderKind sentKind;

    PartyOrder(int centerDegreesClockwiseFromUp, @Nullable PartyOrderKind sentKind) {
        this.centerDegreesClockwiseFromUp = centerDegreesClockwiseFromUp;
        this.sentKind = sentKind;
    }

    public Optional<PartyOrderKind> sentKind() {
        return Optional.ofNullable(this.sentKind);
    }

    public int centerDegreesClockwiseFromUp() {
        return this.centerDegreesClockwiseFromUp;
    }

    public static PartyOrder atSliceIndex(int sliceIndex) {
        return values()[Math.floorMod(sliceIndex, values().length)];
    }
}
