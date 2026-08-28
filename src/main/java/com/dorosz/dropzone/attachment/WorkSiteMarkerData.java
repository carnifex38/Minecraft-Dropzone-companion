package com.dorosz.dropzone.attachment;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import com.dorosz.dropzone.entity.WorkJob;

import net.minecraft.core.UUIDUtil;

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

    public record Bookmark(int advanced) {
        public static final Bookmark EMPTY = new Bookmark(0);
        public static final Codec<Bookmark> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("advanced").forGetter(Bookmark::advanced)
        ).apply(instance, Bookmark::new));
    }

    public record MiningRules(MiningStrategy strategy, int boreWidth, int boreHeight, int maxDistance) {
        public static final MiningRules DEFAULT = new MiningRules(MiningStrategy.STRIP, 2, 3, 32);

        public static final Codec<MiningRules> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                enumCodec(MiningStrategy.class, MiningStrategy.STRIP).fieldOf("strategy").forGetter(MiningRules::strategy),
                Codec.INT.fieldOf("bore_width").forGetter(MiningRules::boreWidth),
                Codec.INT.fieldOf("bore_height").forGetter(MiningRules::boreHeight),
                Codec.INT.fieldOf("max_distance").forGetter(MiningRules::maxDistance)
        ).apply(instance, MiningRules::new));
    }
}
