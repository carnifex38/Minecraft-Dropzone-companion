package com.dorosz.dropzone.entity;

import net.minecraft.world.entity.Entity;

public final class CompanionBody {
    private CompanionBody() {}

    public static final float WIDTH = 0.6F;
    public static final float HEIGHT = 1.8F;
    public static final float EYE_HEIGHT = 1.6575F;
    public static final float DRAWN_FIGURE_HEIGHT = 1.95F;

    public static float drawnHeightOf(Entity entity) {
        return entity instanceof CompanionEntity ? DRAWN_FIGURE_HEIGHT : entity.getBbHeight();
    }
}
