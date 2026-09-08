package com.dorosz.dropzone.worldgen;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public class CompanionHousePiece extends TemplateStructurePiece {
    private static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion_house");
    private static final BlockPos COMPANION_SPAWN_OFFSET = new BlockPos(4, 2, 10);

    public CompanionHousePiece(StructureTemplateManager structureTemplateManager, BlockPos pos, Rotation rotation) {
        super(
                ModStructurePieceTypes.COMPANION_HOUSE.get(),
                0,
                structureTemplateManager,
                TEMPLATE,
                TEMPLATE.toString(),
                makeSettings(rotation),
                pos
        );
    }

    public CompanionHousePiece(StructureTemplateManager structureTemplateManager, CompoundTag tag) {
        super(
                ModStructurePieceTypes.COMPANION_HOUSE.get(),
                tag,
                structureTemplateManager,
                location -> makeSettings(Rotation.valueOf(tag.getString("Rot")))
        );
    }

    private static StructurePlaceSettings makeSettings(Rotation rotation) {
        return new StructurePlaceSettings()
                .setRotation(rotation)
                .setMirror(Mirror.NONE)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", this.placeSettings.getRotation().name());
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
    }

    @Override
    public void postProcess(
            WorldGenLevel level,
            StructureManager structureManager,
            ChunkGenerator generator,
            RandomSource random,
            BoundingBox box,
            ChunkPos chunkPos,
            BlockPos pos
    ) {
        super.postProcess(level, structureManager, generator, random, box, chunkPos, pos);
        BlockPos spawnPos = this.templatePosition.offset(StructureTemplate.calculateRelativePosition(this.placeSettings, COMPANION_SPAWN_OFFSET));
        if (box.isInside(spawnPos)) {
            spawnCompanion(level, random, spawnPos);
        }
    }

    private void spawnCompanion(WorldGenLevel level, RandomSource random, BlockPos spawnPos) {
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
