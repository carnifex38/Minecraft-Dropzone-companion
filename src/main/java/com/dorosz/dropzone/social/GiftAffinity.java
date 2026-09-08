package com.dorosz.dropzone.social;

public enum GiftAffinity {
    HATED(-20),
    DISLIKED(-8),
    NEUTRAL(3),
    LIKED(10),
    LOVED(20);

    private final int pointDelta;

    GiftAffinity(int pointDelta) {
        this.pointDelta = pointDelta;
    }

    public int pointDelta() {
        return this.pointDelta;
    }
}
