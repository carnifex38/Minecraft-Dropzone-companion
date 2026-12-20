package com.dorosz.dropzone.growth.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class GrowthNetwork {
    private GrowthNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                GrowthDefinitionsPayload.TYPE,
                GrowthDefinitionsPayload.STREAM_CODEC,
                (payload, context) -> GrowthDefinitionsSink.handle(payload)
        );
    }
}
