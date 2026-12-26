package com.dorosz.dropzone.client;

import com.dorosz.dropzone.interaction.InteractionStyle;
import com.dorosz.dropzone.interaction.InteractionStyles;
import com.dorosz.dropzone.network.SetInteractionStylePayload;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;

public final class InteractionStyleSync {
    private InteractionStyleSync() {
    }

    public static InteractionStyle chosen() {
        return ChatDisplayConfig.INTERACTION_STYLE.get();
    }

    public static void tellTheServer() {
        InteractionStyle style = chosen();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            InteractionStyles.update(minecraft.player.getUUID(), style);
        }
        if (minecraft.getConnection() != null) {
            PacketDistributor.sendToServer(new SetInteractionStylePayload(style));
        }
    }
}
