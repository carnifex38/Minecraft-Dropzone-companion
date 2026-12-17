package com.dorosz.dropzone.client.wheel;

import javax.annotation.Nullable;

import net.minecraft.network.chat.Component;

public record WheelCrosshair(Kind kind, @Nullable Component name) {
    public enum Kind {
        NOTHING,
        ENTITY,
        BLOCK
    }

    public static final WheelCrosshair NOTHING = new WheelCrosshair(Kind.NOTHING, null);
}
