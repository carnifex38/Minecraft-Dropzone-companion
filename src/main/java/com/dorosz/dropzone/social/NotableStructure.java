package com.dorosz.dropzone.social;

import java.util.Optional;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

public enum NotableStructure {
    VILLAGE("event.village_found"),
    STRONGHOLD("event.stronghold_found"),
    TEMPLE("event.temple_found"),
    FORTRESS("event.fortress_found"),
    MINESHAFT("event.mineshaft_found"),
    ANCIENT_CITY("event.ancient_city_found"),
    OCEAN_MONUMENT("event.ocean_monument_found");

    private final String triggerKey;

    NotableStructure(String triggerKey) {
        this.triggerKey = triggerKey;
    }

    public String triggerKey() {
        return this.triggerKey;
    }

    public static Optional<NotableStructure> fromStructure(Holder<Structure> structure) {
        if (structure.is(StructureTags.VILLAGE)) {
            return Optional.of(VILLAGE);
        }
        if (structure.is(BuiltinStructures.STRONGHOLD)) {
            return Optional.of(STRONGHOLD);
        }
        if (structure.is(BuiltinStructures.DESERT_PYRAMID) || structure.is(BuiltinStructures.JUNGLE_TEMPLE)) {
            return Optional.of(TEMPLE);
        }
        if (structure.is(BuiltinStructures.FORTRESS)) {
            return Optional.of(FORTRESS);
        }
        if (structure.is(StructureTags.MINESHAFT)) {
            return Optional.of(MINESHAFT);
        }
        if (structure.is(BuiltinStructures.ANCIENT_CITY)) {
            return Optional.of(ANCIENT_CITY);
        }
        if (structure.is(BuiltinStructures.OCEAN_MONUMENT)) {
            return Optional.of(OCEAN_MONUMENT);
        }
        return Optional.empty();
    }

    public static Optional<NotableStructure> fromPosition(StructureManager structures, BlockPos pos) {
        StructureStart start = structures.getStructureWithPieceAt(pos, (Predicate<Holder<Structure>>) holder -> fromStructure(holder).isPresent());
        if (!start.isValid()) {
            return Optional.empty();
        }
        Registry<Structure> registry = structures.registryAccess().registryOrThrow(Registries.STRUCTURE);
        return fromStructure(registry.wrapAsHolder(start.getStructure()));
    }
}
