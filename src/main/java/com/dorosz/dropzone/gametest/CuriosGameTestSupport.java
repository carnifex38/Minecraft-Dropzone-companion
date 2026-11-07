package com.dorosz.dropzone.gametest;

import net.minecraft.world.item.Item;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

final class CuriosGameTestSupport {
    private CuriosGameTestSupport() {}

    static void registerAsGenericCurio(Item item) {
        CuriosApi.registerCurio(item, new ICurioItem() {});
    }
}
