package com.dorosz.dropzone.growth;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModGrowthItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Dropzone.MODID);

    public static final DeferredItem<KeepsakeItem> PROMISE_RING = ITEMS.registerItem(
            "promise_ring", KeepsakeItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
    );
    public static final DeferredItem<KeepsakeItem> OATH_CHARM = ITEMS.registerItem(
            "oath_charm", KeepsakeItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
    );

    private ModGrowthItems() {}
}
