package com.dorosz.dropzone.social;

import java.util.Optional;
import java.util.function.IntFunction;
import java.util.function.LongSupplier;

import com.mojang.datafixers.util.Pair;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class WorldQueryLocator {
    public static final long SEARCH_BUDGET_NANOS = 30_000_000L;
    private static final int STRUCTURE_FIRST_RINGS = 1;
    private static final int STRUCTURE_MAX_RINGS = 50;
    private static final int BIOME_FIRST_RADIUS_BLOCKS = 160;
    private static final int BIOME_MAX_RADIUS_BLOCKS = 3200;
    private static final int BIOME_SEARCH_HORIZONTAL_STEP = 32;
    private static final int BIOME_SEARCH_VERTICAL_STEP = 64;
    private static final String[] COMPASS_POINTS = {
            "north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"
    };

    private WorldQueryLocator() {
    }

    public static Optional<String> locateStructure(ServerLevel level, BlockPos from, NotableStructure structure) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        HolderSet<Structure> targets = searchHolders(registry, structure);
        return searchWithBudget(STRUCTURE_FIRST_RINGS, STRUCTURE_MAX_RINGS, SEARCH_BUDGET_NANOS, System::nanoTime, rings -> {
            Pair<BlockPos, Holder<Structure>> found = level.getChunkSource()
                    .getGenerator()
                    .findNearestMapStructure(level, targets, from, rings, false);
            return found == null ? null : found.getFirst();
        }).map(position -> describe(from, position));
    }

    public static Optional<String> locateBiome(ServerLevel level, BlockPos from, NotableBiome biome) {
        return searchWithBudget(BIOME_FIRST_RADIUS_BLOCKS, BIOME_MAX_RADIUS_BLOCKS, SEARCH_BUDGET_NANOS, System::nanoTime, radius -> {
            Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(
                    holder -> NotableBiome.fromBiome(holder).filter(candidate -> candidate == biome).isPresent(),
                    from, radius, BIOME_SEARCH_HORIZONTAL_STEP, BIOME_SEARCH_VERTICAL_STEP);
            return found == null ? null : found.getFirst();
        }).map(position -> describe(from, position));
    }

    public static Optional<BlockPos> searchWithBudget(
            int firstRadius, int maxRadius, long budgetNanos, LongSupplier nanoClock, IntFunction<BlockPos> searchAt) {
        long deadline = nanoClock.getAsLong() + budgetNanos;
        int radius = Math.min(firstRadius, maxRadius);
        while (true) {
            BlockPos found = searchAt.apply(radius);
            if (found != null) {
                return Optional.of(found);
            }
            if (radius >= maxRadius || nanoClock.getAsLong() >= deadline) {
                return Optional.empty();
            }
            radius = Math.min(maxRadius, Math.max(radius + 1, radius + radius / 2));
        }
    }

    private static HolderSet<Structure> searchHolders(Registry<Structure> registry, NotableStructure structure) {
        return switch (structure) {
            case VILLAGE -> registry.getOrCreateTag(StructureTags.VILLAGE);
            case MINESHAFT -> registry.getOrCreateTag(StructureTags.MINESHAFT);
            case STRONGHOLD -> HolderSet.direct(registry.getHolderOrThrow(BuiltinStructures.STRONGHOLD));
            case FORTRESS -> HolderSet.direct(registry.getHolderOrThrow(BuiltinStructures.FORTRESS));
            case ANCIENT_CITY -> HolderSet.direct(registry.getHolderOrThrow(BuiltinStructures.ANCIENT_CITY));
            case OCEAN_MONUMENT -> HolderSet.direct(registry.getHolderOrThrow(BuiltinStructures.OCEAN_MONUMENT));
            case TEMPLE -> HolderSet.direct(
                    registry.getHolderOrThrow(BuiltinStructures.DESERT_PYRAMID),
                    registry.getHolderOrThrow(BuiltinStructures.JUNGLE_TEMPLE));
        };
    }

    public static String describe(BlockPos from, BlockPos to) {
        if (from.getX() == to.getX() && from.getZ() == to.getZ()) {
            return "right here";
        }
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        long distance = Math.round(Math.sqrt(dx * dx + dz * dz));
        return distance + " blocks to the " + direction(from, to);
    }

    public static String direction(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        if (dx == 0 && dz == 0) {
            return "north";
        }
        double degrees = (Math.toDegrees(Math.atan2(dx, -dz)) + 360.0) % 360.0;
        int index = (int) Math.round(degrees / 45.0) % COMPASS_POINTS.length;
        return COMPASS_POINTS[index];
    }
}
