package com.dorosz.dropzone.compat.curios;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.dorosz.dropzone.compat.AccessoryIntegration;
import com.dorosz.dropzone.compat.AccessorySlotGroup;

import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.CuriosCapability;
import top.theillusivec4.curios.api.type.ISlotType;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import top.theillusivec4.curios.common.network.server.sync.SPacketSyncRender;

final class CuriosBridge implements AccessoryIntegration {
    private static final int UNORDERED_SLOT_TYPE = Integer.MAX_VALUE;

    void probe() {
        Objects.requireNonNull(CuriosCapability.INVENTORY);
        Objects.requireNonNull(SPacketSyncRender.TYPE);
    }

    @Override
    public List<AccessorySlotGroup> slotGroups(LivingEntity wearer) {
        Optional<ICuriosItemHandler> inventory = CuriosApi.getCuriosInventory(wearer);
        if (inventory.isEmpty()) {
            return List.of();
        }
        List<Map.Entry<String, ICurioStacksHandler>> slotTypes = new ArrayList<>(inventory.get().getCurios().entrySet());
        slotTypes.sort(Comparator
                .<Map.Entry<String, ICurioStacksHandler>>comparingInt(entry -> orderOf(wearer, entry.getKey()))
                .thenComparing(Map.Entry::getKey));
        List<AccessorySlotGroup> groups = new ArrayList<>();
        for (Map.Entry<String, ICurioStacksHandler> entry : slotTypes) {
            String slotId = entry.getKey();
            ICurioStacksHandler handler = entry.getValue();
            if (!handler.isVisible() || handler.getSlots() <= 0) {
                continue;
            }
            groups.add(new AccessorySlotGroup(
                    slotId,
                    Component.translatableWithFallback("curios.identifier." + slotId, capitalized(slotId)),
                    () -> liveStacks(wearer, slotId),
                    CuriosApi.getSlot(slotId, wearer.level()).map(ISlotType::getIcon).orElse(null),
                    handler.canToggleRendering(),
                    index -> renderVisible(wearer, slotId, index)
            ));
        }
        return groups;
    }

    @Override
    public List<ItemStack> wornIn(LivingEntity wearer, String slotId) {
        Optional<ICurioStacksHandler> handler = stacksHandler(wearer, slotId);
        if (handler.isEmpty()) {
            return List.of();
        }
        IDynamicStackHandler stacks = handler.get().getStacks();
        List<ItemStack> worn = null;
        for (int index = 0; index < stacks.getSlots(); index++) {
            ItemStack stack = stacks.getStackInSlot(index);
            if (!stack.isEmpty()) {
                if (worn == null) {
                    worn = new ArrayList<>();
                }
                worn.add(stack);
            }
        }
        return worn == null ? List.of() : worn;
    }

    @Override
    public boolean equip(LivingEntity wearer, String slotId, ItemStack stack) {
        Optional<ICurioStacksHandler> handler = stacksHandler(wearer, slotId);
        if (handler.isEmpty()) {
            return false;
        }
        IDynamicStackHandler stacks = handler.get().getStacks();
        for (int index = 0; index < stacks.getSlots(); index++) {
            if (stacks.getStackInSlot(index).isEmpty() && stacks.isItemValid(index, stack)) {
                stacks.setStackInSlot(index, stack.copy());
                return true;
            }
        }
        return false;
    }

    @Override
    public void setRenderVisible(LivingEntity wearer, String slotId, int index, boolean visible) {
        Optional<ICurioStacksHandler> handler = stacksHandler(wearer, slotId);
        if (handler.isEmpty()) {
            return;
        }
        NonNullList<Boolean> renders = handler.get().getRenders();
        if (index < 0 || index >= renders.size() || renders.get(index) == visible) {
            return;
        }
        renders.set(index, visible);
        if (!wearer.level().isClientSide()) {
            PacketDistributor.sendToPlayersTrackingEntity(wearer, new SPacketSyncRender(wearer.getId(), slotId, index, visible));
        }
    }

    private static Optional<ICurioStacksHandler> stacksHandler(LivingEntity wearer, String slotId) {
        return CuriosApi.getCuriosInventory(wearer).flatMap(inventory -> inventory.getStacksHandler(slotId));
    }

    private static IItemHandlerModifiable liveStacks(LivingEntity wearer, String slotId) {
        return stacksHandler(wearer, slotId)
                .<IItemHandlerModifiable>map(ICurioStacksHandler::getStacks)
                .orElse(AccessorySlotGroup.NO_STACKS);
    }

    private static boolean renderVisible(LivingEntity wearer, String slotId, int index) {
        return stacksHandler(wearer, slotId)
                .map(handler -> {
                    NonNullList<Boolean> renders = handler.getRenders();
                    return index >= 0 && index < renders.size() && renders.get(index);
                })
                .orElse(false);
    }

    private static int orderOf(LivingEntity wearer, String slotId) {
        return CuriosApi.getSlot(slotId, wearer.level()).map(ISlotType::getOrder).orElse(UNORDERED_SLOT_TYPE);
    }

    private static String capitalized(String slotId) {
        return slotId.isEmpty() ? slotId : Character.toUpperCase(slotId.charAt(0)) + slotId.substring(1);
    }
}
