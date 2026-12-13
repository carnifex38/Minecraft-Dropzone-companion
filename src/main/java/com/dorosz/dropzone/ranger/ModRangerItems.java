package com.dorosz.dropzone.ranger;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRangerItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Dropzone.MODID);

    public static final DeferredItem<AnimalTagItem> ANIMAL_TAG = ITEMS.registerItem(
            "animal_tag", AnimalTagItem::new, new Item.Properties().stacksTo(1)
    );

    private ModRangerItems() {}
}
