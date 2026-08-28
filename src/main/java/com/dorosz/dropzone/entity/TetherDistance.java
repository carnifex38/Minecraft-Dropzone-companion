package com.dorosz.dropzone.entity;

public enum TetherDistance {
    DEFAULT(12.0D),
    LARGE(32.0D),
    MAX(64.0D);

    private final double blocks;

    TetherDistance(double blocks) {
        this.blocks = blocks;
    }

    public double blocks() {
        return this.blocks;
    }
}
