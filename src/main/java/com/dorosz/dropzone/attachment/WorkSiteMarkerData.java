package com.dorosz.dropzone.attachment;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.core.UUIDUtil;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

public record WorkSiteMarkerData(WorkJob job, WorkSiteMarkerData.MiningRules miningRules, Map<UUID, WorkSiteMarkerData.Bookmark> bookmarks) {
    public static final Codec<WorkSiteMarkerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            enumCodec(WorkJob.class, WorkJob.MINING).fieldOf("job").forGetter(WorkSiteMarkerData::job),
            MiningRules.CODEC.fieldOf("mining_rules").forGetter(WorkSiteMarkerData::miningRules),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Bookmark.CODEC).fieldOf("bookmarks").forGetter(WorkSiteMarkerData::bookmarks)
    ).apply(instance, WorkSiteMarkerData::new));

    public static WorkSiteMarkerData create(WorkJob job, UUID firstCompanion) {
        return new WorkSiteMarkerData(job, MiningRules.DEFAULT, Map.of(firstCompanion, Bookmark.EMPTY));
    }

    public WorkSiteMarkerData withCompanion(UUID companionId) {
        Map<UUID, Bookmark> updated = new HashMap<>(this.bookmarks);
        updated.putIfAbsent(companionId, Bookmark.EMPTY);
        return new WorkSiteMarkerData(this.job, this.miningRules, Map.copyOf(updated));
    }

    public WorkSiteMarkerData withoutCompanion(UUID companionId) {
        Map<UUID, Bookmark> updated = new HashMap<>(this.bookmarks);
        updated.remove(companionId);
        return new WorkSiteMarkerData(this.job, this.miningRules, Map.copyOf(updated));
    }

    public WorkSiteMarkerData withBookmark(UUID companionId, Bookmark updated) {
        Map<UUID, Bookmark> bookmarksUpdated = new HashMap<>(this.bookmarks);
        bookmarksUpdated.put(companionId, updated);
        return new WorkSiteMarkerData(this.job, this.miningRules, Map.copyOf(bookmarksUpdated));
    }

    public WorkSiteMarkerData withMiningRules(MiningRules rules) {
        return new WorkSiteMarkerData(this.job, rules, this.bookmarks);
    }

    public WorkSiteMarkerData withAllBookmarksCleared() {
        Map<UUID, Bookmark> reset = new HashMap<>();
        for (UUID companionId : this.bookmarks.keySet()) {
            reset.put(companionId, Bookmark.EMPTY);
        }
        return new WorkSiteMarkerData(this.job, this.miningRules, Map.copyOf(reset));
    }

    static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type, E fallback) {
        return Codec.STRING.xmap(
                name -> {
                    try {
                        return Enum.valueOf(type, name);
                    } catch (IllegalArgumentException malformed) {
                        return fallback;
                    }
                },
                Enum::name
        );
    }

    public enum MiningStrategy {
        STRIP,
        BRANCH,
        QUARRY,
        CAVING
    }

    public enum BranchPhase {
        TRUNK,
        LEFT_BRANCH,
        RIGHT_BRANCH,
        DESCENDING
    }

    // The fixed set of blocks a Custom-mode Construction Material Filter can select from. Each carries its own
    // match predicate so MiningJobBehavior never needs a hardcoded item reference outside this enum.
    public enum BuildingMaterial {
        COBBLESTONE(stack -> stack.is(Items.COBBLESTONE)),
        STONE(stack -> stack.is(Items.STONE)),
        DIRT(stack -> stack.is(Items.DIRT)),
        PLANKS(stack -> stack.is(ItemTags.PLANKS));

        private final Predicate<ItemStack> matcher;

        BuildingMaterial(Predicate<ItemStack> matcher) {
            this.matcher = matcher;
        }

        public boolean matches(ItemStack stack) {
            return this.matcher.test(stack);
        }

        // Compact wire format for network payloads - one bit per ordinal, far simpler to send than a list.
        public static int toBitmask(Set<BuildingMaterial> materials) {
            int mask = 0;
            for (BuildingMaterial material : materials) {
                mask |= 1 << material.ordinal();
            }
            return mask;
        }

        public static Set<BuildingMaterial> fromBitmask(int mask) {
            Set<BuildingMaterial> materials = new HashSet<>();
            for (BuildingMaterial material : values()) {
                if ((mask & (1 << material.ordinal())) != 0) {
                    materials.add(material);
                }
            }
            return materials;
        }
    }

    public record Bookmark(int advanced, BranchPhase branchPhase, int branchPairIndex, int branchProgress, int floor) {
        public static final Bookmark EMPTY = new Bookmark(0, BranchPhase.TRUNK, 0, 0, 0);
        public static final Codec<Bookmark> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("advanced").forGetter(Bookmark::advanced),
                enumCodec(BranchPhase.class, BranchPhase.TRUNK).optionalFieldOf("branch_phase", BranchPhase.TRUNK)
                        .forGetter(Bookmark::branchPhase),
                Codec.INT.optionalFieldOf("branch_pair_index", 0).forGetter(Bookmark::branchPairIndex),
                Codec.INT.optionalFieldOf("branch_progress", 0).forGetter(Bookmark::branchProgress),
                Codec.INT.optionalFieldOf("floor", 0).forGetter(Bookmark::floor)
        ).apply(instance, Bookmark::new));
    }

    public record MiningRules(
            MiningStrategy strategy, int boreWidth, int boreHeight, int maxDistance, boolean invertDirection,
            int totalBranches, int branchFloors, int branchLength, int quarryDepth
    ) {
        public static final int MIN_BORE_WIDTH = 1;
        public static final int MAX_BORE_WIDTH = 16;
        public static final int MIN_BORE_HEIGHT = 1;
        public static final int MAX_BORE_HEIGHT = 16;
        public static final int MIN_MAX_DISTANCE = 1;
        public static final int MAX_MAX_DISTANCE = 256;
        public static final int MIN_TOTAL_BRANCHES = 0;
        public static final int MAX_TOTAL_BRANCHES = 16;
        public static final int MIN_BRANCH_FLOORS = 1;
        public static final int MAX_BRANCH_FLOORS = 8;
        public static final int MIN_BRANCH_LENGTH = 1;
        public static final int MAX_BRANCH_LENGTH = 64;
        public static final int MIN_QUARRY_DEPTH = 1;
        public static final int MAX_QUARRY_DEPTH = 64;

        public static final MiningRules DEFAULT = new MiningRules(MiningStrategy.STRIP, 2, 3, 32, false, 2, 1, 8);

        // Pre-Quarry callers (the ~35 test call sites built before quarryDepth existed) never need to name a
        // depth at all, so they keep compiling unchanged against this instead of every one of them needing a
        // 9th argument that means nothing to them.
        public MiningRules(
                MiningStrategy strategy, int boreWidth, int boreHeight, int maxDistance, boolean invertDirection,
                int totalBranches, int branchFloors, int branchLength
        ) {
            this(strategy, boreWidth, boreHeight, maxDistance, invertDirection, totalBranches, branchFloors, branchLength, 8);
        }

        // A single choke point every construction path funnels through - the network handler, the GUI's own
        // currentRules(), codec decode of a hand-edited or corrupted save, tests - so nothing can ever hand this
        // codebase an unbounded dig job or blow up Preview Pattern's per-frame row-box rendering. Mirrors how
        // CompanionEntity.setHomeRadius clamps at its own single choke point rather than trusting every caller.
        public MiningRules {
            boreWidth = Mth.clamp(boreWidth, MIN_BORE_WIDTH, MAX_BORE_WIDTH);
            boreHeight = Mth.clamp(boreHeight, MIN_BORE_HEIGHT, MAX_BORE_HEIGHT);
            maxDistance = Mth.clamp(maxDistance, MIN_MAX_DISTANCE, MAX_MAX_DISTANCE);
            totalBranches = Mth.clamp(totalBranches, MIN_TOTAL_BRANCHES, MAX_TOTAL_BRANCHES);
            branchFloors = Mth.clamp(branchFloors, MIN_BRANCH_FLOORS, MAX_BRANCH_FLOORS);
            branchLength = Mth.clamp(branchLength, MIN_BRANCH_LENGTH, MAX_BRANCH_LENGTH);
            quarryDepth = Mth.clamp(quarryDepth, MIN_QUARRY_DEPTH, MAX_QUARRY_DEPTH);
        }

        public static final Codec<MiningRules> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                enumCodec(MiningStrategy.class, MiningStrategy.STRIP).fieldOf("strategy").forGetter(MiningRules::strategy),
                Codec.INT.fieldOf("bore_width").forGetter(MiningRules::boreWidth),
                Codec.INT.fieldOf("bore_height").forGetter(MiningRules::boreHeight),
                Codec.INT.fieldOf("max_distance").forGetter(MiningRules::maxDistance),
                Codec.BOOL.optionalFieldOf("invert_direction", false).forGetter(MiningRules::invertDirection),
                Codec.INT.optionalFieldOf("total_branches", 2).forGetter(MiningRules::totalBranches),
                Codec.INT.optionalFieldOf("branch_floors", 1).forGetter(MiningRules::branchFloors),
                Codec.INT.optionalFieldOf("branch_length", 8).forGetter(MiningRules::branchLength),
                Codec.INT.optionalFieldOf("quarry_depth", 8).forGetter(MiningRules::quarryDepth)
        ).apply(instance, MiningRules::new));
    }
}
