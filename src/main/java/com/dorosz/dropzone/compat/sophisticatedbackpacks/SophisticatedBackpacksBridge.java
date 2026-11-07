package com.dorosz.dropzone.compat.sophisticatedbackpacks;

import java.util.Collections;
import java.util.Objects;
import java.util.Optional;

import com.dorosz.dropzone.compat.BackpackIntegration;
import com.dorosz.dropzone.entity.CompanionBackpacks;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;

final class SophisticatedBackpacksBridge implements BackpackIntegration {
    static final String HANDLER_NAME = SophisticatedBackpacksIntegration.COMPANION_HANDLER_NAME;

    void probe() {
        Objects.requireNonNull(PlayerInventoryProvider.get());
        new BackpackContext.Item(HANDLER_NAME, "0", 0).getType();
    }

    void registerInventoryHandler() {
        PlayerInventoryProvider.get().addPlayerInventoryHandler(
                HANDLER_NAME,
                player -> Collections.emptySet(),
                (player, identifier) -> 1,
                (player, identifier, slot) -> wornBackpack(player, identifier),
                false,
                false,
                false,
                false
        );
    }

    boolean isHandlerRegistered() {
        return PlayerInventoryProvider.get().getPlayerInventoryHandler(HANDLER_NAME).isPresent();
    }

    private static ItemStack wornBackpack(Player viewer, String identifier) {
        try {
            if (viewer.level().getEntity(Integer.parseInt(identifier)) instanceof CompanionEntity companion) {
                return CompanionBackpacks.worn(companion);
            }
        } catch (NumberFormatException malformedIdentifier) {
            return ItemStack.EMPTY;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isBackpack(ItemStack stack) {
        return stack.getItem() instanceof BackpackItem;
    }

    @Override
    public Optional<IItemHandler> storage(ItemStack backpack) {
        IBackpackWrapper wrapper = BackpackWrapper.fromStack(backpack);
        if (wrapper instanceof IBackpackWrapper.Noop) {
            return Optional.empty();
        }
        return Optional.of(wrapper.getInventoryForInputOutput());
    }

    @Override
    public Optional<IItemHandlerModifiable> contents(ItemStack backpack) {
        IBackpackWrapper wrapper = BackpackWrapper.fromStack(backpack);
        if (wrapper instanceof IBackpackWrapper.Noop) {
            return Optional.empty();
        }
        return Optional.of(wrapper.getInventoryHandler());
    }

    @Override
    public boolean open(ServerPlayer viewer, LivingEntity wearer, ItemStack backpack) {
        CompanionBackpackContext context = new CompanionBackpackContext(HANDLER_NAME, Integer.toString(wearer.getId()), wearer);
        viewer.openMenu(
                new SimpleMenuProvider(
                        (windowId, inventory, player) -> new BackpackContainer(windowId, player, context),
                        Component.translatable("container.dropzone.backpack", wearer.getDisplayName())
                ),
                buffer -> context.toBuffer(buffer, viewer)
        );
        return true;
    }
}
