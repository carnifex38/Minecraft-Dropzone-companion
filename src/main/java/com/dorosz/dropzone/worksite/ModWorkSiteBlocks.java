package com.dorosz.dropzone.worksite;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModWorkSiteBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Dropzone.MODID);

    public static final DeferredBlock<WorkSiteMarkerBlock> WORK_SITE_MARKER = BLOCKS.registerBlock(
            "work_site_marker",
            WorkSiteMarkerBlock::new,
            BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.STONE).noOcclusion()
    );
}
