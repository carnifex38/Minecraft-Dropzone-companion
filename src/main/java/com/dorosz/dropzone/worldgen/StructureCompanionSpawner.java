package com.dorosz.dropzone.worldgen;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;

public final class StructureCompanionSpawner {
    private StructureCompanionSpawner() {}

    public static void spawnAt(WorldGenLevel level, RandomSource random, BlockPos spawnPos) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(level.getLevel());
        if (companion == null) {
            return;
        }
        companion.setAutoSkinEnabled(true);
        companion.moveTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
        companion.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos), MobSpawnType.STRUCTURE, null);
        level.addFreshEntityWithPassengers(companion);
    }
}
