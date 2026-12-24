package com.dorosz.dropzone.worldgen;

import com.dorosz.dropzone.config.DropzoneServerConfig;
import com.dorosz.dropzone.config.HouseFrequency;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

public class ConfiguredSpreadPlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<ConfiguredSpreadPlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("salt").forGetter(ConfiguredSpreadPlacement::salt)
    ).apply(instance, ConfiguredSpreadPlacement::new));

    public ConfiguredSpreadPlacement(int salt) {
        super(HouseFrequency.DEFAULT.spacingInChunks(), HouseFrequency.DEFAULT.separationInChunks(), RandomSpreadType.LINEAR, salt);
    }

    @Override
    public int spacing() {
        return DropzoneServerConfig.houseFrequency().spacingInChunks();
    }

    @Override
    public int separation() {
        return DropzoneServerConfig.houseFrequency().separationInChunks();
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int chunkX, int chunkZ) {
        int spacing = this.spacing();
        int cellX = Math.floorDiv(chunkX, spacing);
        int cellZ = Math.floorDiv(chunkZ, spacing);
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureWithSalt(seed, cellX, cellZ, this.salt());
        int room = spacing - this.separation();
        int offsetX = RandomSpreadType.LINEAR.evaluate(random, room);
        int offsetZ = RandomSpreadType.LINEAR.evaluate(random, room);
        return new ChunkPos(cellX * spacing + offsetX, cellZ * spacing + offsetZ);
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState structureState, int chunkX, int chunkZ) {
        if (!DropzoneServerConfig.houseFrequency().generates()) {
            return false;
        }
        ChunkPos candidate = this.getPotentialStructureChunk(structureState.getLevelSeed(), chunkX, chunkZ);
        return candidate.x == chunkX && candidate.z == chunkZ;
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModStructureTypes.CONFIGURED_SPREAD.get();
    }
}
