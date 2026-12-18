package com.dorosz.dropzone.client.feedback;

import java.util.List;

import com.dorosz.dropzone.network.PartyOrderFeedbackPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class ClientOrderMarkers {
    public record Shape(ResourceKey<Level> dimension, int targetEntityId, List<BlockPos> blocks) {}

    private static final OrderMarkerBook<Shape> BOOK = new OrderMarkerBook<>();

    private ClientOrderMarkers() {}

    public static void handle(PartyOrderFeedbackPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Shape shape = new Shape(level.dimension(), payload.targetEntityId(), payload.blocks());
        BOOK.place(payload.kind(), payload.companionIds(), shape, level.getGameTime());
    }

    static List<OrderMarkerBook.Entry<Shape>> activeIn(ClientLevel level) {
        return BOOK.active(level.getGameTime()).stream()
                .filter(entry -> entry.payload().dimension().equals(level.dimension()))
                .toList();
    }

    public static void clear() {
        BOOK.clear();
    }
}
