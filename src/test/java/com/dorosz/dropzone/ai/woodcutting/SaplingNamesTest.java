package com.dorosz.dropzone.ai.woodcutting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class SaplingNamesTest {
    @Test
    void aLogNamesItsSaplingByDroppingTheTrunkSuffix() {
        assertEquals(Optional.of("oak_sapling"), SaplingNames.saplingPathFor("oak_log"));
        assertEquals(Optional.of("dark_oak_sapling"), SaplingNames.saplingPathFor("dark_oak_log"));
    }

    @Test
    void aBarkOnlyBlockAndAStrippedBlockNameTheSameSaplingAsTheLog() {
        assertEquals(Optional.of("birch_sapling"), SaplingNames.saplingPathFor("birch_wood"));
        assertEquals(Optional.of("birch_sapling"), SaplingNames.saplingPathFor("stripped_birch_log"));
        assertEquals(Optional.of("birch_sapling"), SaplingNames.saplingPathFor("stripped_birch_wood"));
    }

    @Test
    void aModdedTrunkFollowsTheSameConvention() {
        assertEquals(Optional.of("blue_archwood_sapling"), SaplingNames.saplingPathFor("blue_archwood_log"));
        assertEquals(Optional.of("twilight_oak_sapling"), SaplingNames.saplingPathFor("stripped_twilight_oak_wood"));
    }

    @Test
    void somethingThatIsNotATrunkNamesNoSapling() {
        assertEquals(Optional.empty(), SaplingNames.saplingPathFor("oak_planks"));
        assertEquals(Optional.empty(), SaplingNames.saplingPathFor("crimson_stem"));
        assertEquals(Optional.empty(), SaplingNames.saplingPathFor("_log"));
        assertEquals(Optional.empty(), SaplingNames.saplingPathFor("stripped__wood"));
    }

    @Test
    void onlyANameEndingInSaplingNamesASapling() {
        assertTrue(SaplingNames.namesASapling("oak_sapling"));
        assertTrue(SaplingNames.namesASapling("blue_archwood_sapling"));
        assertFalse(SaplingNames.namesASapling("mangrove_propagule"));
        assertFalse(SaplingNames.namesASapling("azalea"));
        assertFalse(SaplingNames.namesASapling("_sapling"));
    }
}
