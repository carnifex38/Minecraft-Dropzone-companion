package com.dorosz.dropzone.ai.courier;

import java.util.LinkedHashSet;
import java.util.Set;

import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.worksite.FieldCropKind;
import com.dorosz.dropzone.worksite.FieldGeometry;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

public final class FieldSeedReserve {
    public static final int KEPT_PER_SEED = 64;

    private FieldSeedReserve() {}

    public static Set<Item> plannedSeeds(ServerLevel level, WorkSiteMarkerBlockEntity site) {
        Set<Item> seeds = new LinkedHashSet<>();
        if (site.category() != WorkJob.FARMING) {
            return seeds;
        }
        for (FieldGeometry.FieldCell cell : FieldGeometry.cells(site)) {
            Block planned = site.cropBlockAt(cell.side(), cell.forward());
            if (planned == null || FieldCropKind.of(planned) == null) {
                continue;
            }
            Item seed = FieldCropKind.seedItem(planned, level);
            if (seed != Items.AIR) {
                seeds.add(seed);
            }
        }
        return seeds;
    }
}
