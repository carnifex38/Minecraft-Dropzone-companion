package com.dorosz.dropzone.compat.sophisticatedbackpacks.client;

import com.dorosz.dropzone.compat.sophisticatedbackpacks.SophisticatedBackpacksIntegration;
import com.dorosz.dropzone.network.OpenCompanionInventoryPayload;

import io.netty.buffer.Unpooled;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;

public final class CompanionBackpackScreenButtons {
    private static final int NOT_A_COMPANION_BACKPACK = -1;

    private CompanionBackpackScreenButtons() {}

    public static void install() {
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Init.Post.class, CompanionBackpackScreenButtons::onScreenInit);
    }

    private static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof BackpackScreen screen)) {
            return;
        }
        int companionId = companionIdOf(screen.getMenu());
        if (companionId == NOT_A_COMPANION_BACKPACK) {
            return;
        }
        event.addListener(Button.builder(
                        Component.translatable("dropzone.screen.inventory.back"),
                        button -> PacketDistributor.sendToServer(new OpenCompanionInventoryPayload(companionId)))
                .bounds(4, 4, 50, 14)
                .build());
    }

    private static int companionIdOf(BackpackContainer menu) {
        BackpackContext context = menu.getBackpackContext();
        if (context.getType() != BackpackContext.ContextType.ITEM_BACKPACK) {
            return NOT_A_COMPANION_BACKPACK;
        }
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            context.addToBuffer(buffer);
            if (!SophisticatedBackpacksIntegration.COMPANION_HANDLER_NAME.equals(buffer.readUtf())) {
                return NOT_A_COMPANION_BACKPACK;
            }
            return Integer.parseInt(buffer.readUtf());
        } catch (NumberFormatException malformedIdentifier) {
            return NOT_A_COMPANION_BACKPACK;
        } finally {
            buffer.release();
        }
    }
}
