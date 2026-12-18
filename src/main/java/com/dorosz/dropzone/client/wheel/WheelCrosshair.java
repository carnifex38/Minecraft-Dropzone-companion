package com.dorosz.dropzone.client.wheel;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public record WheelCrosshair(Kind kind, @Nullable Component name, int entityId, @Nullable BlockPos orePos, @Nullable BlockPos moveTarget) {
    public enum Kind {
        NOTHING,
        ENTITY,
        BLOCK
    }

    public static final WheelCrosshair NOTHING = new WheelCrosshair(Kind.NOTHING, null, -1, null, null);

    public static WheelCrosshair creature(Component name, int entityId, BlockPos standsAt) {
        return new WheelCrosshair(Kind.ENTITY, name, entityId, null, standsAt);
    }

    public static WheelCrosshair block(Component name, @Nullable BlockPos orePos, BlockPos spaceInFront) {
        return new WheelCrosshair(Kind.BLOCK, name, -1, orePos, spaceInFront);
    }
}
