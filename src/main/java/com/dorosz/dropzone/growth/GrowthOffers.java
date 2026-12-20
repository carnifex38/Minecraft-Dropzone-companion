package com.dorosz.dropzone.growth;

import java.util.OptionalInt;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class GrowthOffers {
    private GrowthOffers() {}

    public static TagKey<Item> tagOf(String itemTag) {
        ResourceLocation id = ResourceLocation.tryParse(itemTag);
        return TagKey.create(Registries.ITEM, id == null ? ResourceLocation.withDefaultNamespace("invalid") : id);
    }

    public static OptionalInt slotOf(Inventory inventory, String itemTag) {
        TagKey<Item> tag = tagOf(itemTag);
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (inventory.getItem(slot).is(tag)) {
                return OptionalInt.of(slot);
            }
        }
        ItemStack offhand = inventory.getItem(Inventory.SLOT_OFFHAND);
        return offhand.is(tag) ? OptionalInt.of(Inventory.SLOT_OFFHAND) : OptionalInt.empty();
    }

    public static boolean carries(Inventory inventory, String itemTag) {
        return slotOf(inventory, itemTag).isPresent();
    }
}
