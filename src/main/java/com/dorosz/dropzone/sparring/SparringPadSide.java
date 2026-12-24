package com.dorosz.dropzone.sparring;

import net.minecraft.util.StringRepresentable;

public enum SparringPadSide implements StringRepresentable {
    NONE("none"),
    RED("red"),
    BLUE("blue");

    private final String serializedName;

    SparringPadSide(String serializedName) {
        this.serializedName = serializedName;
    }

    public static SparringPadSide shownFor(boolean open, int side) {
        if (!open) {
            return NONE;
        }
        return side == SparringRules.RED ? RED : BLUE;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }
}
