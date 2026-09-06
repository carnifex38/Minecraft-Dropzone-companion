package com.dorosz.dropzone.ai.furnace;

import java.util.List;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.worksite.StationKind;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

public record FurnaceWorkProfile(
        WorkJob job, String logTag, String siteName, int maxItemsPerBatch, List<StationKind> stations, boolean usesCraftingTable,
        Predicate<ItemStack> resultFilter
) {
    public static final FurnaceWorkProfile COOKING = new FurnaceWorkProfile(
            WorkJob.COOKING, "dropzone-cooking", "kitchen", 16, List.of(StationKind.SMOKER, StationKind.FURNACE), true,
            stack -> stack.has(DataComponents.FOOD)
    );
    public static final FurnaceWorkProfile SMELTING = new FurnaceWorkProfile(
            WorkJob.SMELTING, "dropzone-smelting", "smelter", 64, List.of(StationKind.BLAST_FURNACE, StationKind.FURNACE), false,
            stack -> !stack.has(DataComponents.FOOD)
    );

    private static final List<FurnaceWorkProfile> ALL = List.of(COOKING, SMELTING);

    @Nullable
    public static FurnaceWorkProfile forJob(@Nullable WorkJob job) {
        for (FurnaceWorkProfile profile : ALL) {
            if (profile.job() == job) {
                return profile;
            }
        }
        return null;
    }

    public static boolean isFurnaceJob(@Nullable WorkJob job) {
        return forJob(job) != null;
    }

    public boolean accepts(ItemStack result) {
        return !result.isEmpty() && this.resultFilter.test(result);
    }
}
