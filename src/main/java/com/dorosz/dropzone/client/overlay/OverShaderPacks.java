package com.dorosz.dropzone.client.overlay;

import java.util.Locale;

public enum OverShaderPacks {
    AUTOMATIC,
    ALWAYS,
    NEVER;

    public OverShaderPacks next() {
        OverShaderPacks[] all = values();
        return all[(this.ordinal() + 1) % all.length];
    }

    public String translationKey() {
        return "dropzone.over_shader_packs." + this.name().toLowerCase(Locale.ROOT);
    }

    public boolean drawsOverThePicture(boolean aShaderPackIsInUse) {
        return this == ALWAYS || (this == AUTOMATIC && aShaderPackIsInUse);
    }
}
