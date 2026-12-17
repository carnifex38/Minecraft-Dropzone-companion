package com.dorosz.dropzone.client.wheel;

public enum PartyOrder {
    ATTACK(0),
    FOLLOW(90),
    HOLD(180),
    STANCE(270);

    private final int centerDegreesClockwiseFromUp;

    PartyOrder(int centerDegreesClockwiseFromUp) {
        this.centerDegreesClockwiseFromUp = centerDegreesClockwiseFromUp;
    }

    public int centerDegreesClockwiseFromUp() {
        return this.centerDegreesClockwiseFromUp;
    }

    public static PartyOrder atSliceIndex(int sliceIndex) {
        return values()[Math.floorMod(sliceIndex, values().length)];
    }
}
