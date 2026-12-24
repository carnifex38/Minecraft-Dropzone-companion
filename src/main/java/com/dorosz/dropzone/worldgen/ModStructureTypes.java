package com.dorosz.dropzone.worldgen;

import com.dorosz.dropzone.Dropzone;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModStructureTypes {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Dropzone.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<CompanionHouseStructure>> COMPANION_HOUSE =
            STRUCTURE_TYPES.register("companion_house", () -> asType(CompanionHouseStructure.CODEC));

    public static final DeferredHolder<StructureType<?>, StructureType<CompanionCampStructure>> COMPANION_CAMP =
            STRUCTURE_TYPES.register("companion_camp", () -> asType(CompanionCampStructure.CODEC));

    public static final DeferredHolder<StructureType<?>, StructureType<DesertHutStructure>> DESERT_HUT =
            STRUCTURE_TYPES.register("desert_hut", () -> asType(DesertHutStructure.CODEC));

    public static final DeferredHolder<StructureType<?>, StructureType<SnowyCabinStructure>> SNOWY_CABIN =
            STRUCTURE_TYPES.register("snowy_cabin", () -> asType(SnowyCabinStructure.CODEC));

    public static final DeferredRegister<StructurePlacementType<?>> PLACEMENT_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, Dropzone.MODID);

    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<ConfiguredSpreadPlacement>> CONFIGURED_SPREAD =
            PLACEMENT_TYPES.register("configured_spread", () -> () -> ConfiguredSpreadPlacement.CODEC);

    private static <T extends Structure> StructureType<T> asType(MapCodec<T> codec) {
        return () -> codec;
    }
}
