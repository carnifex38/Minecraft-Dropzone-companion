package com.dorosz.dropzone;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityAttributes;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.homebase.PendingAssignmentState;
import com.dorosz.dropzone.inventory.ModMenuTypes;
import com.dorosz.dropzone.network.OpenCompanionInventoryPayload;
import com.dorosz.dropzone.network.ReleaseCompanionPayload;
import com.dorosz.dropzone.network.SetArmorVisibilityPayload;
import com.dorosz.dropzone.network.RequestDismissalPayload;
import com.dorosz.dropzone.network.SetCombatProfilePayload;
import com.dorosz.dropzone.network.SetCombatStancePayload;
import com.dorosz.dropzone.network.SetCompanionModePayload;
import com.dorosz.dropzone.network.SetCompanionNamePayload;
import com.dorosz.dropzone.network.SetCompanionSkinPayload;
import com.dorosz.dropzone.network.SetHomeDutyPayload;
import com.dorosz.dropzone.network.SetLanternEnabledPayload;
import com.dorosz.dropzone.network.SetTetherDistancePayload;
import com.dorosz.dropzone.network.SetWanderRadiusPayload;
import com.dorosz.dropzone.network.SetHomeRadiusPayload;
import com.dorosz.dropzone.network.StartChestAssignmentPayload;
import com.dorosz.dropzone.network.StartHomeAssignmentPayload;

import net.minecraft.network.chat.Component;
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
        // Home Base Foundation (M1) - four new payloads, same ownership-check shape as every
        // handler above. Set Home and Assign Base Chest are now both pure "arm pending
        // assignment mode" handlers (neither mutates the companion directly) - see
        // PendingAssignmentState/BlockAssignmentListener's own doc comments for the shared
        // shift-right-click completion flow.
        event.registrar("1").playToServer(
                StartHomeAssignmentPayload.TYPE,
                StartHomeAssignmentPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        PendingAssignmentState.begin(serverPlayer.getUUID(), companion.getId(), PendingAssignmentState.AssignmentType.HOME);
                        serverPlayer.displayClientMessage(
                                Component.literal("Shift + Right-Click a space to set as Home"), true
                        );
                    }
                }
        );
        event.registrar("1").playToServer(
                StartChestAssignmentPayload.TYPE,
                StartChestAssignmentPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        PendingAssignmentState.begin(serverPlayer.getUUID(), companion.getId(), PendingAssignmentState.AssignmentType.CHEST);
                        serverPlayer.displayClientMessage(
                                Component.literal("Shift + Right-Click a chest or container to assign as Base Storage"), true
                        );
                    }
                }
        );
        event.registrar("1").playToServer(
                SetHomeRadiusPayload.TYPE,
                SetHomeRadiusPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        // setHomeRadius() re-clamps 8-64 itself - see that method's own doc
                        // comment for why the client's own already-clamped value still isn't
                        // trusted blindly here.
                        companion.setHomeRadius(payload.radius());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetHomeDutyPayload.TYPE,
                SetHomeDutyPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setDutyEnabled(payload.duty(), payload.enabled());
                    }
                }
        );
        // M2 (Smart Dismissal) - doesn't mutate the companion beyond arming the request flag;
        // CompanionDismissalGoal picks it up on its own next canUse() evaluation.
        event.registrar("1").playToServer(
                RequestDismissalPayload.TYPE,
                RequestDismissalPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.requestDismissal();
                    }
                }
        );
        // Release Companion - all the real state changes + feedback (particle/sound/chat) live
        // inside CompanionEntity.release() itself, not here, matching how CompanionDismissalGoal's
        // own vanish effects live in the goal rather than the network handler - this stays a
        // plain ownership-check-then-call, same shape as every other handler above.
        event.registrar("1").playToServer(
                ReleaseCompanionPayload.TYPE,
                ReleaseCompanionPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.release();
                    }
                }
        );
        // Companion Customization follow-up - purely visual, see
        // CompanionEntity.isArmorHidden()'s own doc comment; armor value/attribute bonuses are
        // completely untouched by this, same ownership-check shape as every other handler above.
        event.registrar("1").playToServer(
                SetArmorVisibilityPayload.TYPE,
                SetArmorVisibilityPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setArmorHidden(payload.slot(), payload.hidden());
                    }
                }
        );
        // Lantern Behavior - just flips the stored preference; the actual dark/awake decision
        // and equipment swap both live server-side in CompanionLanternGoal/
        // CompanionEntity.setLanternWanted(), same ownership-check shape as every handler above.
        event.registrar("1").playToServer(
                SetLanternEnabledPayload.TYPE,
                SetLanternEnabledPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setLanternEnabled(payload.enabled());
                    }
                }
        );
        // Companion Customization - the server never interprets either value itself (see
        // CompanionEntity.getSkinId()'s own doc comment), just stores/syncs it after the same
        // ownership check every handler above already does.
        event.registrar("1").playToServer(
                SetCompanionSkinPayload.TYPE,
                SetCompanionSkinPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setSkinId(payload.skinId());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetCompanionNamePayload.TYPE,
                SetCompanionNamePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        // Never trust the client EditBox's own cap alone - same discipline
                        // SetHomeRadiusPayload's handler already applies to its numeric value.
                        String trimmed = payload.name().trim();
                        if (trimmed.length() > CompanionEntity.MAX_NAME_LENGTH) {
                            trimmed = trimmed.substring(0, CompanionEntity.MAX_NAME_LENGTH);
                        }
                        if (trimmed.isEmpty()) {
                            companion.setCustomName(null);
                            companion.setCustomNameVisible(false);
                        } else {
                            companion.setCustomName(Component.literal(trimmed));
                            companion.setCustomNameVisible(true);
                        }
                    }
                }
        );
        // Tether Distance & Bounded Wander - both just store a value; the real behavior lives
        // entirely in CompanionEntity.shouldTryTeleportToOwner()/syncMovementRestriction(), same
        // ownership-check shape as every handler above.
        event.registrar("1").playToServer(
                SetTetherDistancePayload.TYPE,
                SetTetherDistancePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setTetherDistance(payload.value());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWanderRadiusPayload.TYPE,
                SetWanderRadiusPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        // setWanderRadius() re-clamps itself - see that method's own doc comment
                        // for why the client's own already-clamped value still isn't trusted
                        // blindly here.
                        companion.setWanderRadius(payload.radius());
                    }
                }
        );
    }
}
