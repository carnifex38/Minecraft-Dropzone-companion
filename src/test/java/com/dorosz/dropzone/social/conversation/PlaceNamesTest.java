package com.dorosz.dropzone.social.conversation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlaceNamesTest {
    @Test
    void aTranslatedNameIsSpokenInLowerCase() {
        assertEquals("cherry grove", PlaceNames.spoken("Cherry Grove", "biome.minecraft.cherry_grove", "cherry_grove"));
    }

    @Test
    void anUntranslatedNameFallsBackToTheIdPath() {
        assertEquals("glowing caverns", PlaceNames.spoken("biome.mod.glowing_caverns", "biome.mod.glowing_caverns", "glowing_caverns"));
        assertEquals("deep forest", PlaceNames.spoken("", "biome.mod.deep/forest", "deep/forest"));
        assertEquals("old growth", PlaceNames.spoken(null, "biome.mod.old_growth", "old_growth"));
    }
}
