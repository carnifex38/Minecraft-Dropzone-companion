package com.dorosz.dropzone.worldgen;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModStructurePieceTypes {
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, Dropzone.MODID);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> COMPANION_HOUSE = STRUCTURE_PIECE_TYPES.register(
            "companion_house",
            () -> (StructurePieceType.StructureTemplateType) CompanionHousePiece::new
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> COMPANION_CAMP = STRUCTURE_PIECE_TYPES.register(
            "companion_camp",
            () -> (StructurePieceType.StructureTemplateType) CompanionCampPiece::new
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> DESERT_HUT = STRUCTURE_PIECE_TYPES.register(
            "desert_hut",
            () -> (StructurePieceType.StructureTemplateType) DesertHutPiece::new
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> SNOWY_CABIN = STRUCTURE_PIECE_TYPES.register(
            "snowy_cabin",
            () -> (StructurePieceType.StructureTemplateType) SnowyCabinPiece::new
    );
}
