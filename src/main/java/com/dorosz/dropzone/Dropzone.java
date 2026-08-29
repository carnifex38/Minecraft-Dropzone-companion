package com.dorosz.dropzone;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.dorosz.dropzone.ai.work.WorkJobBehaviorRegistry;
import com.dorosz.dropzone.ai.work.mining.MiningJobBehavior;
import com.dorosz.dropzone.attachment.ModAttachmentTypes;
import com.dorosz.dropzone.attachment.WorkSiteMarkerData;
import com.dorosz.dropzone.attachment.WorkSiteMarkerLookup;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityAttributes;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.homebase.PendingAssignmentState;
import com.dorosz.dropzone.inventory.ModMenuTypes;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;
import com.dorosz.dropzone.network.CompanionPathDebugSink;
import com.dorosz.dropzone.network.OpenCompanionInventoryPayload;
import com.dorosz.dropzone.network.OpenWorkSiteMarkerPayload;
import com.dorosz.dropzone.network.OpenWorkSiteMarkerSink;
import com.dorosz.dropzone.network.ReleaseCompanionPayload;
import com.dorosz.dropzone.network.SetArmorVisibilityPayload;
import com.dorosz.dropzone.network.RequestDismissalPayload;
import com.dorosz.dropzone.network.ResetWorkSiteBookmarkPayload;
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
import com.dorosz.dropzone.network.SetAllWorkJobsEnabledPayload;
import com.dorosz.dropzone.network.SetWorkJobEnabledPayload;
import com.dorosz.dropzone.network.SetWorkJobFieldPayload;
import com.dorosz.dropzone.network.SetCompanionMiningMaterialFilterPayload;
import com.dorosz.dropzone.network.SetWorkJobItemPayload;
import com.dorosz.dropzone.network.SetWorkJobOrderPayload;
import com.dorosz.dropzone.network.SetWorkJobSliderPayload;
import com.dorosz.dropzone.network.SetWorkJobTaskTogglePayload;
import com.dorosz.dropzone.network.SetWorkSiteMarkerRulesPayload;
import com.dorosz.dropzone.network.StartChestAssignmentPayload;
import com.dorosz.dropzone.network.StartHomeAssignmentPayload;
import com.dorosz.dropzone.network.StartWorkMarkerCreationPayload;
import com.dorosz.dropzone.network.StartWorkMarkerLinkPayload;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(Dropzone.MODID)
public class Dropzone {

    public static final String MODID = "dropzone";

    public static final Logger LOGGER = LogUtils.getLogger();

    public Dropzone(IEventBus modEventBus, ModContainer modContainer) {

        ModEntityTypes.ENTITY_TYPES.register(modEventBus);

        modEventBus.addListener(ModEntityAttributes::registerAttributes);

        ModMenuTypes.MENU_TYPES.register(modEventBus);

        ModAttachmentTypes.ATTACHMENT_TYPES.register(modEventBus);

        WorkJobBehaviorRegistry.register(WorkJob.MINING, new MiningJobBehavior());

        modEventBus.addListener(this::registerPayloads);
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                CompanionPathDebugPayload.TYPE,
                CompanionPathDebugPayload.STREAM_CODEC,
                (payload, context) -> CompanionPathDebugSink.handle(payload)
        );
        event.registrar("1").playToClient(
                CompanionPathDebugClearPayload.TYPE,
                CompanionPathDebugClearPayload.STREAM_CODEC,
                (payload, context) -> CompanionPathDebugSink.clear(payload)
        );
        event.registrar("1").playToClient(
                OpenWorkSiteMarkerPayload.TYPE,
                OpenWorkSiteMarkerPayload.STREAM_CODEC,
                (payload, context) -> OpenWorkSiteMarkerSink.handle(payload)
        );
        event.registrar("1").playToServer(
                SetWorkSiteMarkerRulesPayload.TYPE,
                SetWorkSiteMarkerRulesPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player() instanceof ServerPlayer serverPlayer)
                            || !(serverPlayer.level().getBlockEntity(payload.pos()) instanceof SignBlockEntity sign)) {
                        return;
                    }
                    WorkSiteMarkerData data = sign.getExistingData(ModAttachmentTypes.WORK_SITE_MARKER.get()).orElse(null);
                    if (data == null || data.bookmarks().keySet().stream().noneMatch(id -> ownsCompanion(serverPlayer, id))) {
                        return;
                    }
                    WorkSiteMarkerData.MiningRules rules = new WorkSiteMarkerData.MiningRules(
                            payload.strategy(), payload.boreWidth(), payload.boreHeight(), payload.maxDistance(), payload.invertDirection(),
                            payload.totalBranches(), payload.branchFloors(), payload.branchLength(), payload.quarryDepth()
                    );
                    WorkSiteMarkerData updated = data.withMiningRules(rules);
                    if (!rules.equals(data.miningRules())) {
                        // Every companion's bookmark encodes progress in terms of the rules that were active
                        // when it was made - changing any of them (direction, bore size, branch counts, ...)
                        // can make that progress point at geometry that was never actually dug, leaving a
                        // companion permanently stuck. Resetting on any real change keeps that from happening
                        // silently; the owner can always dig back through the old rows again if they want to.
                        updated = updated.withAllBookmarksCleared();
                    }
                    sign.setData(ModAttachmentTypes.WORK_SITE_MARKER.get(), updated);
                    sign.setChanged();
                }
        );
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

                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)
                            && serverPlayer.canInteractWithEntity(companion, 4.0D)) {
                        serverPlayer.openMenu(companion, buf -> buf.writeVarInt(companion.getId()));
                    }
                }
        );

        event.registrar("1").playToServer(
                StartHomeAssignmentPayload.TYPE,
                StartHomeAssignmentPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        PendingAssignmentState.begin(
                                serverPlayer.getUUID(), companion.getUUID(), PendingAssignmentState.AssignmentType.HOME,
                                serverPlayer.level().dimension(), serverPlayer.getServer().getTickCount()
                        );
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
                        PendingAssignmentState.begin(
                                serverPlayer.getUUID(), companion.getUUID(), PendingAssignmentState.AssignmentType.CHEST,
                                serverPlayer.level().dimension(), serverPlayer.getServer().getTickCount()
                        );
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

                        companion.setWanderRadius(payload.radius());
                    }
                }
        );

        event.registrar("1").playToServer(
                SetWorkJobEnabledPayload.TYPE,
                SetWorkJobEnabledPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setJobEnabled(payload.job(), payload.enabled());
                    }
                }
        );
        event.registrar("1").playToServer(
                ResetWorkSiteBookmarkPayload.TYPE,
                ResetWorkSiteBookmarkPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player() instanceof ServerPlayer serverPlayer)
                            || !(serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion)
                            || !companion.isOwnedBy(serverPlayer)) {
                        return;
                    }
                    WorkSiteMarkerLookup.resolveHandle(companion, payload.job()).ifPresent(handle ->
                            handle.save(handle.data().withBookmark(companion.getUUID(), WorkSiteMarkerData.Bookmark.EMPTY))
                    );
                }
        );
        event.registrar("1").playToServer(
                SetAllWorkJobsEnabledPayload.TYPE,
                SetAllWorkJobsEnabledPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setAllJobsEnabled(payload.enabled());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkJobOrderPayload.TYPE,
                SetWorkJobOrderPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setWorkJobOrder(payload.order());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkJobFieldPayload.TYPE,
                SetWorkJobFieldPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        WorkJobSettings current = companion.getWorkJobSettings(payload.job());
                        companion.setWorkJobSettings(
                                payload.job(),
                                new WorkJobSettings(payload.fieldIndex(), current.sliderIndices(), current.taskToggles())
                        );
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkJobSliderPayload.TYPE,
                SetWorkJobSliderPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        WorkJobSettings current = companion.getWorkJobSettings(payload.job());
                        if (payload.sliderIndex() >= 0 && payload.sliderIndex() < current.sliderIndices().length) {
                            int[] sliderIndices = current.sliderIndices().clone();
                            sliderIndices[payload.sliderIndex()] = payload.stepIndex();
                            companion.setWorkJobSettings(
                                    payload.job(),
                                    new WorkJobSettings(current.fieldIndex(), sliderIndices, current.taskToggles())
                            );
                        }
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkJobTaskTogglePayload.TYPE,
                SetWorkJobTaskTogglePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        WorkJobSettings current = companion.getWorkJobSettings(payload.job());
                        if (payload.toggleIndex() >= 0 && payload.toggleIndex() < current.taskToggles().length) {
                            boolean[] taskToggles = current.taskToggles().clone();
                            taskToggles[payload.toggleIndex()] = payload.on();
                            companion.setWorkJobSettings(
                                    payload.job(),
                                    new WorkJobSettings(current.fieldIndex(), current.sliderIndices(), taskToggles)
                            );
                        }
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkJobItemPayload.TYPE,
                SetWorkJobItemPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        Set<ResourceLocation> items = new LinkedHashSet<>(
                                payload.blacklist() ? companion.getWorkJobBlacklist(payload.job()) : companion.getWorkJobWhitelist(payload.job())
                        );
                        if (payload.added()) {
                            items.add(payload.item());
                        } else {
                            items.remove(payload.item());
                        }
                        if (payload.blacklist()) {
                            companion.setWorkJobBlacklist(payload.job(), items);
                        } else {
                            companion.setWorkJobWhitelist(payload.job(), items);
                        }
                    }
                }
        );
        event.registrar("1").playToServer(
                SetCompanionMiningMaterialFilterPayload.TYPE,
                SetCompanionMiningMaterialFilterPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setMiningAnyBuildingBlock(payload.anyBuildingBlock());
                        companion.setMiningBuildingMaterials(WorkSiteMarkerData.BuildingMaterial.fromBitmask(payload.buildingMaterialsMask()));
                    }
                }
        );
        event.registrar("1").playToServer(
                StartWorkMarkerCreationPayload.TYPE,
                StartWorkMarkerCreationPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        PendingAssignmentState.begin(
                                serverPlayer.getUUID(), companion.getUUID(), PendingAssignmentState.AssignmentType.WORK_MARKER_CREATE,
                                serverPlayer.level().dimension(), serverPlayer.getServer().getTickCount(), payload.job()
                        );
                        ItemStack sign = new ItemStack(Items.OAK_SIGN);
                        if (!serverPlayer.getInventory().add(sign)) {
                            Containers.dropItemStack(serverPlayer.level(), serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(), sign);
                        }
                        serverPlayer.displayClientMessage(Component.literal("Place the sign to mark the work site"), true);
                    }
                }
        );
        event.registrar("1").playToServer(
                StartWorkMarkerLinkPayload.TYPE,
                StartWorkMarkerLinkPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        PendingAssignmentState.begin(
                                serverPlayer.getUUID(), companion.getUUID(), PendingAssignmentState.AssignmentType.WORK_MARKER_LINK,
                                serverPlayer.level().dimension(), serverPlayer.getServer().getTickCount(), payload.job()
                        );
                        serverPlayer.displayClientMessage(Component.literal("Shift + Right-Click an existing marker to link this companion"), true);
                    }
                }
        );
    }

    private static boolean ownsCompanion(ServerPlayer player, UUID companionId) {
        for (ServerLevel level : player.getServer().getAllLevels()) {
            if (level.getEntity(companionId) instanceof CompanionEntity companion) {
                return companion.isOwnedBy(player);
            }
        }
        return false;
    }
}
