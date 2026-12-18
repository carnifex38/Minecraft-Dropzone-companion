package com.dorosz.dropzone.ai.mining;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class OreFamilyTest {
    @Test
    void aDeepslateOreSharesItsVeinKeyWithTheStoneOre() {
        assertEquals(OreFamily.key("iron_ore"), OreFamily.key("deepslate_iron_ore"));
        assertEquals("iron_ore", OreFamily.key("deepslate_iron_ore"));
    }

    @Test
    void differentOresKeepDifferentVeinKeys() {
        assertNotEquals(OreFamily.key("iron_ore"), OreFamily.key("deepslate_copper_ore"));
        assertNotEquals(OreFamily.key("gold_ore"), OreFamily.key("nether_gold_ore"));
    }

    @Test
    void onlyALeadingDeepslateIsStripped() {
        assertEquals("raw_deepslate_ore", OreFamily.key("raw_deepslate_ore"));
        assertEquals("deepslate_ore", OreFamily.key("deepslate_deepslate_ore"));
    }
}
