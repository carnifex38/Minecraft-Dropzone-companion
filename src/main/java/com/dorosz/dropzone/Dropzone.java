package com.dorosz.dropzone;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityAttributes;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.inventory.ModMenuTypes;
import com.dorosz.dropzone.network.OpenCompanionInventoryPayload;
import com.dorosz.dropzone.network.SetCombatProfilePayload;
import com.dorosz.dropzone.network.SetCombatStancePayload;
import com.dorosz.dropzone.network.SetCompanionModePayload;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(Dropzone.MODID)
public class Dropzone {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "dropzone";
    // Directly reference an slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public Dropzone(IEventBus modEventBus, ModContainer modContainer) {
        // Register the Deferred Register for entity types so companion entities get registered
        ModEntityTypes.ENTITY_TYPES.register(modEventBus);
        // Register entity attribute creation (health, speed, attack damage, etc.)
        modEventBus.addListener(ModEntityAttributes::registerAttributes);
        // CompanionMenu's MenuType - the real container-menu system, first used by the M4
        // equipment inventory screen.
        ModMenuTypes.MENU_TYPES.register(modEventBus);
        // Registered here (common code), not in DropzoneClient, because this is a *server-bound*
        // payload - a dedicated server must be able to receive it, and DropzoneClient never
        // loads there at all. The client-bound debug-path payload is the opposite case; see
        // DropzoneClient for that one and why the split matters.
        modEventBus.addListener(this::registerPayloads);
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(
                SetCompanionModePayload.TYPE,
                SetCompanionModePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setMode(payload.mode());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetCombatStancePayload.TYPE,
                SetCombatStancePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setStance(payload.stance());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetCombatProfilePayload.TYPE,
                SetCombatProfilePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setProfile(payload.profile());
                    }
                }
        );
        event.registrar("1").playToServer(
                OpenCompanionInventoryPayload.TYPE,
                OpenCompanionInventoryPayload.STREAM_CODEC,
                (payload, context) -> {
                    // Unlike the two handlers above (which mutate synced entity data directly),
                    // opening a menu is inherently server-authoritative - openMenu() itself
                    // sends the ClientboundOpenScreenPacket, we don't build or send anything
                    // ourselves here. The Consumer writes the companion's entity id into the
                    // same extra-data buffer ModMenuTypes' IContainerFactory reads back out
                    // client-side to look the entity up again.
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        serverPlayer.openMenu(companion, buf -> buf.writeVarInt(companion.getId()));
                    }
                }
        );
    }
}
