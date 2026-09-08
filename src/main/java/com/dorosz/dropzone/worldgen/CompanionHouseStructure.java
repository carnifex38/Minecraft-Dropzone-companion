package com.dorosz.dropzone.worldgen;

import com.mojang.serialization.MapCodec;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

public class CompanionHouseStructure extends Structure {
    public static final MapCodec<CompanionHouseStructure> CODEC = simpleCodec(CompanionHouseStructure::new);

    public CompanionHouseStructure(Structure.StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder -> generatePieces(builder, context));
    }

    private void generatePieces(StructurePiecesBuilder builder, Structure.GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int x = chunkPos.getMinBlockX();
        int z = chunkPos.getMinBlockZ();
        int y = context.chunkGenerator()
                .getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        Rotation rotation = Rotation.getRandom(context.random());
        builder.addPiece(new CompanionHousePiece(context.structureTemplateManager(), new BlockPos(x, y, z), rotation));
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.COMPANION_HOUSE.get();
    }
}
