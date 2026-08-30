package com.dorosz.dropzone.worksite;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModWorkSiteBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Dropzone.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorkSiteMarkerBlockEntity>> WORK_SITE_MARKER =
            BLOCK_ENTITY_TYPES.register(
                    "work_site_marker",
                    () -> BlockEntityType.Builder.of(
                            WorkSiteMarkerBlockEntity::new, ModWorkSiteBlocks.WORK_SITE_MARKER.get()
                    ).build(null)
            );
}
