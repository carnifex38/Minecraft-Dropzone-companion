package com.dorosz.dropzone.growth.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class GrowthNetwork {
    private GrowthNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                GrowthDefinitionsPayload.TYPE,
                GrowthDefinitionsPayload.STREAM_CODEC,
                (payload, context) -> GrowthDefinitionsSink.handle(payload)
        );
        event.registrar("1").playToClient(
                GrowthStatePayload.TYPE,
                GrowthStatePayload.STREAM_CODEC,
                (payload, context) -> GrowthStateSink.handle(payload)
        );
        event.registrar("1").playToServer(
                RequestGrowthStatePayload.TYPE,
                RequestGrowthStatePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        GrowthRequests.sendState(player, payload.entityId());
                    }
                }
        );
        event.registrar("1").playToServer(
                ChooseGrowthPerkPayload.TYPE,
                ChooseGrowthPerkPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        GrowthRequests.choose(player, payload);
                        GrowthRequests.sendState(player, payload.entityId());
                    }
                }
        );
        event.registrar("1").playToServer(
                ResetGrowthPayload.TYPE,
                ResetGrowthPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        GrowthRequests.reset(player, payload);
                        GrowthRequests.sendState(player, payload.entityId());
                    }
                }
        );
    }
}
