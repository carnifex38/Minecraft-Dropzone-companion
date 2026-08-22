package com.dorosz.dropzone.inventory;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * MenuType registration for CompanionMenu - the first real vanilla container-menu type this
 * project registers (everything before this, mode/stance, used a client-only Screen with no
 * server-authoritative menu at all).
 *
 * Uses NeoForge's IMenuTypeExtension.create(IContainerFactory) rather than a plain
 * MenuType.create(...) reference - verified by reading MenuType.java directly that its real
 * constructor is private and its own MenuSupplier factory shape only carries (windowId,
 * Inventory), with no room for extra data. IMenuTypeExtension is NeoForge's supported way to
 * register a menu that needs something more - here, the companion's entity id, read back out
 * of the extra data buffer the server writes when opening the menu (see
 * OpenCompanionInventoryPayload's handler in Dropzone.registerPayloads()).
 *
 * Same DeferredRegister shape as ModEntityTypes - no DeferredRegister.createMenuTypes()
 * shorthand exists at this Minecraft version either, so this uses the same generic
 * DeferredRegister.create(...) form against the vanilla MENU registry key.
 */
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
