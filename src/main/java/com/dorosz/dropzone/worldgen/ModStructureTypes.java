package com.dorosz.dropzone.worldgen;

import com.dorosz.dropzone.Dropzone;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModStructureTypes {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Dropzone.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<CompanionHouseStructure>> COMPANION_HOUSE =
            STRUCTURE_TYPES.register("companion_house", () -> asType(CompanionHouseStructure.CODEC));

    private static StructureType<CompanionHouseStructure> asType(MapCodec<CompanionHouseStructure> codec) {
        return () -> codec;
    }
}
