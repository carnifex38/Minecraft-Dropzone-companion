package com.dorosz.dropzone.inventory;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(Registries.MENU, Dropzone.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<CompanionMenu>> COMPANION_MENU =
            MENU_TYPES.register("companion", () -> IMenuTypeExtension.create(
                    (windowId, inventory, data) -> new CompanionMenu(
                            windowId, inventory, (CompanionEntity) inventory.player.level().getEntity(data.readVarInt())
                    )
            ));
}
