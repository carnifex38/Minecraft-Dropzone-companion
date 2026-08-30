package com.dorosz.dropzone.worksite;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModWorkSiteItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Dropzone.MODID);

    public static final DeferredItem<BlockItem> WORK_SITE_MARKER = ITEMS.registerSimpleBlockItem(
            "work_site_marker", ModWorkSiteBlocks.WORK_SITE_MARKER, new Item.Properties()
    );
}
