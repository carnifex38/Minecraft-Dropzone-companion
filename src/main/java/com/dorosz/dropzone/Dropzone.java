package com.dorosz.dropzone;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.dorosz.dropzone.ai.formation.FormationAssignment;
import com.dorosz.dropzone.ai.courier.CourierJobBehavior;
import com.dorosz.dropzone.ai.crafting.CraftingJobBehavior;
import com.dorosz.dropzone.ai.crafting.CraftingRecipes;
import com.dorosz.dropzone.ai.farming.FarmingJobBehavior;
import com.dorosz.dropzone.ai.fishing.FishingJobBehavior;
import com.dorosz.dropzone.ai.furnace.FurnaceJobBehavior;
import com.dorosz.dropzone.ai.furnace.FurnaceWorkProfile;
import com.dorosz.dropzone.ai.husbandry.HusbandryJobBehavior;
import com.dorosz.dropzone.ai.mining.MiningJobBehavior;
import com.dorosz.dropzone.ai.woodcutting.WoodCuttingJobBehavior;
import com.dorosz.dropzone.ai.work.WorkJobBehaviorRegistry;
import com.dorosz.dropzone.chat.ChatConfigRegistry;
import com.dorosz.dropzone.client.ChatDisplayConfig;
import com.dorosz.dropzone.client.healthbar.HealthBarConfig;
import com.dorosz.dropzone.compat.CompanionBodyAnimation;
import com.dorosz.dropzone.compat.KnownModIds;
import com.dorosz.dropzone.compat.bettercombat.BetterCombatIntegration;
import com.dorosz.dropzone.compat.curios.CuriosIntegration;
import com.dorosz.dropzone.compat.epicfight.EpicFightIntegration;
import com.dorosz.dropzone.compat.ModIntegrations;
import com.dorosz.dropzone.compat.hackersnslashers.HackersNSlashersIntegration;
import com.dorosz.dropzone.compat.ironsspells.IronsSpellsIntegration;
import com.dorosz.dropzone.compat.sophisticatedbackpacks.SophisticatedBackpacksIntegration;
import com.dorosz.dropzone.entity.CompanionAccessories;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionAttention;
import com.dorosz.dropzone.entity.CompanionBackpacks;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.CompanionSpells;
import com.dorosz.dropzone.entity.ModEntityAttributes;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.homebase.CompanionListing;
import com.dorosz.dropzone.homebase.PendingAssignmentLifecycle;
import com.dorosz.dropzone.homebase.PendingAssignmentState;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.homebase.PartyOrders;
import com.dorosz.dropzone.homebase.PendingCompanionCommandQueue;
import com.dorosz.dropzone.homebase.SummonReadiness;
import com.dorosz.dropzone.social.PersonalityRegistry;
import com.dorosz.dropzone.inventory.ModMenuTypes;
import com.dorosz.dropzone.network.CompanionFishingHookClearPayload;
import com.dorosz.dropzone.network.CompanionFishingHookPayload;
import com.dorosz.dropzone.network.CompanionFishingHookSink;
import com.dorosz.dropzone.network.CompanionBarkDebugPayload;
import com.dorosz.dropzone.network.CompanionBarkDebugSink;
import com.dorosz.dropzone.network.CompanionKitingDebugPayload;
import com.dorosz.dropzone.network.CompanionKitingDebugSink;
import com.dorosz.dropzone.network.CompanionMiningDebugClearPayload;
import com.dorosz.dropzone.network.CompanionMiningDebugPayload;
import com.dorosz.dropzone.network.CompanionMiningDebugSink;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;
import com.dorosz.dropzone.network.CompanionPathDebugClearPayload;
import com.dorosz.dropzone.network.CompanionPathDebugSink;
import com.dorosz.dropzone.network.CompanionScreenPresencePayload;
import com.dorosz.dropzone.network.CompanionSpeechPayload;
import com.dorosz.dropzone.network.CompanionSpellAnimationPayload;
import com.dorosz.dropzone.network.CompanionSpellAnimationSink;
import com.dorosz.dropzone.network.CompanionWeaponSwingPayload;
import com.dorosz.dropzone.network.CompanionWeaponSwingSink;
import com.dorosz.dropzone.network.CompanionSpeechSink;
import com.dorosz.dropzone.sparring.ModSparring;
import com.dorosz.dropzone.sparring.SparringBellRequests;
import com.dorosz.dropzone.network.SparringBellActionPayload;
import com.dorosz.dropzone.worksite.ModWorkSiteBlockEntities;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.ModWorkSiteItems;
import com.dorosz.dropzone.config.DropzoneServerConfig;
import com.dorosz.dropzone.worldgen.ModStructurePieceTypes;
import com.dorosz.dropzone.worldgen.ModStructureTypes;
import com.dorosz.dropzone.worksite.CraftingBill;
import com.dorosz.dropzone.worksite.FoodListEntry;
import com.dorosz.dropzone.worksite.ItemIdSets;
import com.dorosz.dropzone.worksite.StorehouseSorter;
import com.dorosz.dropzone.worksite.WorkSiteKind;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;
import com.dorosz.dropzone.network.CompanionListPayload;
import com.dorosz.dropzone.network.CompanionListSink;
import com.dorosz.dropzone.network.PartyAttackOrderPayload;
import com.dorosz.dropzone.network.PartyBlockOrderPayload;
import com.dorosz.dropzone.network.PartyOrderFeedbackPayload;
import com.dorosz.dropzone.network.PartyOrderFeedbackSink;
import com.dorosz.dropzone.network.PartyOrderPayload;
import com.dorosz.dropzone.growth.ModGrowthItems;
import com.dorosz.dropzone.growth.network.GrowthNetwork;
import com.dorosz.dropzone.network.PersonalityRosterPayload;
import com.dorosz.dropzone.network.PersonalityRosterSink;
import com.dorosz.dropzone.network.PlayerRelationsPayload;
import com.dorosz.dropzone.network.PlayerRelationsSink;
import com.dorosz.dropzone.network.EditPlayerRelationsPayload;
import com.dorosz.dropzone.network.RequestPlayerRelationsPayload;
import com.dorosz.dropzone.social.PlayerRelationsEdits;
import com.dorosz.dropzone.network.ForceAssignCompanionPayload;
import com.dorosz.dropzone.network.OpenCompanionBackpackPayload;
import com.dorosz.dropzone.network.OpenCompanionInventoryPayload;
import com.dorosz.dropzone.network.ReleaseCompanionPayload;
import com.dorosz.dropzone.network.RequestCompanionListPayload;
import com.dorosz.dropzone.network.SendCompanionHomePayload;
import com.dorosz.dropzone.network.SetFormationSlotPayload;
import com.dorosz.dropzone.network.SummonCompanionPayload;
import com.dorosz.dropzone.network.ReleaseWorkSiteClaimPayload;
import com.dorosz.dropzone.network.RequestWorkSiteCompanionCandidatesPayload;
import com.dorosz.dropzone.network.SetWorkSiteCategoryPayload;
import com.dorosz.dropzone.network.SetWorkSiteCraftingBillsPayload;
import com.dorosz.dropzone.network.SetWorkSiteCropPlanPayload;
import com.dorosz.dropzone.network.SetWorkSiteStationFuelPayload;
import com.dorosz.dropzone.network.SetWorkSiteKeptFoodPayload;
import com.dorosz.dropzone.network.SetWorkSiteNeverCollectPayload;
import com.dorosz.dropzone.network.SetWorkSiteStockRulesPayload;
import com.dorosz.dropzone.network.SetWorkSiteIntFieldPayload;
import com.dorosz.dropzone.network.SortStorehousePayload;
import com.dorosz.dropzone.network.SetWorkSiteMiningTaskPayload;
import com.dorosz.dropzone.network.SetArmorVisibilityPayload;
import com.dorosz.dropzone.network.SetCompanionAccessoryRenderPayload;
import com.dorosz.dropzone.network.RequestDismissalPayload;
import com.dorosz.dropzone.network.SetAttentivenessPayload;
import com.dorosz.dropzone.network.SetCombatProfilePayload;
import com.dorosz.dropzone.network.SetCombatStancePayload;
import com.dorosz.dropzone.network.SetFoodAtHandPayload;
import com.dorosz.dropzone.network.SetLowHealthResponsePayload;
import com.dorosz.dropzone.network.SetDodgeStylePayload;
import com.dorosz.dropzone.network.SetGuardStylePayload;
import com.dorosz.dropzone.network.SetPassivePayload;
import com.dorosz.dropzone.network.SetCompanionModePayload;
import com.dorosz.dropzone.network.SetCompanionBioPayload;
import com.dorosz.dropzone.network.SetCompanionPersonalityPayload;
import com.dorosz.dropzone.network.SetCompanionNamePayload;
import com.dorosz.dropzone.network.SetCompanionSkinPayload;
import com.dorosz.dropzone.network.SetCompanionSkinUrlPayload;
import com.dorosz.dropzone.network.SetSkinUrlSlimPayload;
import com.dorosz.dropzone.network.SetHomeDutyPayload;
import com.dorosz.dropzone.network.SetCombatDutyPayload;
import com.dorosz.dropzone.network.SetLanternEnabledPayload;
import com.dorosz.dropzone.network.SetTetherDistancePayload;
import com.dorosz.dropzone.network.SetWanderRadiusPayload;
import com.dorosz.dropzone.network.SetHomeRadiusPayload;
import com.dorosz.dropzone.network.SetWorkRadiusPayload;
import com.dorosz.dropzone.network.SetBreaksEnabledPayload;
import com.dorosz.dropzone.network.SetSparsOnItsOwnPayload;
import com.dorosz.dropzone.network.SetBreakDurationPayload;
import com.dorosz.dropzone.network.SetJobTimerPayload;
import com.dorosz.dropzone.network.SetAllWorkJobsEnabledPayload;
import com.dorosz.dropzone.network.SetWorkJobEnabledPayload;
import com.dorosz.dropzone.network.SetWorkJobTierPayload;
import com.dorosz.dropzone.network.SetWorkJobFieldPayload;
import com.dorosz.dropzone.network.SetWorkJobItemPayload;
import com.dorosz.dropzone.network.SetWorkJobSliderPayload;
import com.dorosz.dropzone.network.SetWorkJobTaskTogglePayload;
import com.dorosz.dropzone.network.StartHomeAssignmentPayload;
import com.dorosz.dropzone.network.SyncChatConfigPayload;
import com.dorosz.dropzone.network.SetInteractionStylePayload;
import com.dorosz.dropzone.interaction.InteractionStyles;
import com.dorosz.dropzone.network.WorkSiteCompanionCandidatesPayload;
import com.dorosz.dropzone.network.WorkSiteCompanionCandidatesSink;
import com.dorosz.dropzone.ranger.ModRangerComponents;
import com.dorosz.dropzone.ranger.ModRangerItems;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(Dropzone.MODID)
public class Dropzone {

    public static final String MODID = "dropzone";

    public static final Logger LOGGER = LogUtils.getLogger();

    private static ModIntegrations integrations = ModIntegrations.none();

    public static ModIntegrations integrations() {
        return integrations;
    }

    public Dropzone(IEventBus modEventBus, ModContainer modContainer) {

        integrations = ModIntegrations.detect(ModList.get()::isLoaded, List.of(
                new ModIntegrations.Candidate(KnownModIds.HACKERS_N_SLASHERS, () -> new HackersNSlashersIntegration()),
                new ModIntegrations.Candidate(KnownModIds.SOPHISTICATED_BACKPACKS, () -> new SophisticatedBackpacksIntegration()),
                new ModIntegrations.Candidate(KnownModIds.CURIOS, () -> new CuriosIntegration()),
                new ModIntegrations.Candidate(KnownModIds.IRONS_SPELLBOOKS, () -> new IronsSpellsIntegration()),
                new ModIntegrations.Candidate(KnownModIds.EPIC_FIGHT, () -> new EpicFightIntegration()),
                new ModIntegrations.Candidate(KnownModIds.BETTER_COMBAT, () -> new BetterCombatIntegration(CompanionBodyAnimation.isTakenOver()))
        ));
        integrations.activeModIds().forEach(modId -> LOGGER.info(
                "[dropzone] optional mod integration active for {}: {}", modId, integrations.get(modId).orElseThrow().summary()));
        integrations.failures().forEach(failure -> LOGGER.warn(
                "[dropzone] optional mod integration for {} failed to activate and stays disabled", failure.modId(), failure.cause()));

        ModEntityTypes.ENTITY_TYPES.register(modEventBus);

        modEventBus.addListener(ModEntityAttributes::registerAttributes);

        ModMenuTypes.MENU_TYPES.register(modEventBus);

        ModWorkSiteBlocks.BLOCKS.register(modEventBus);
        ModWorkSiteBlockEntities.BLOCK_ENTITY_TYPES.register(modEventBus);
        ModWorkSiteItems.ITEMS.register(modEventBus);
        ModSparring.register(modEventBus);
        ModRangerComponents.DATA_COMPONENTS.register(modEventBus);
        ModRangerItems.ITEMS.register(modEventBus);
        ModGrowthItems.ITEMS.register(modEventBus);

        ModStructurePieceTypes.STRUCTURE_PIECE_TYPES.register(modEventBus);
        ModStructureTypes.STRUCTURE_TYPES.register(modEventBus);
        ModStructureTypes.PLACEMENT_TYPES.register(modEventBus);

        WorkJobBehaviorRegistry.register(WorkJob.MINING, new MiningJobBehavior());
        WorkJobBehaviorRegistry.register(WorkJob.WOOD_CUTTING, new WoodCuttingJobBehavior());
        WorkJobBehaviorRegistry.register(WorkJob.FARMING, new FarmingJobBehavior());
        WorkJobBehaviorRegistry.register(WorkJob.FISHING, new FishingJobBehavior());
        WorkJobBehaviorRegistry.register(WorkJob.HUSBANDRY, new HusbandryJobBehavior());
        WorkJobBehaviorRegistry.register(WorkJob.CRAFTING, new CraftingJobBehavior());
        WorkJobBehaviorRegistry.register(WorkJob.COOKING, new FurnaceJobBehavior(FurnaceWorkProfile.COOKING));
        WorkJobBehaviorRegistry.register(WorkJob.SMELTING, new FurnaceJobBehavior(FurnaceWorkProfile.SMELTING));
        WorkJobBehaviorRegistry.register(WorkJob.COURIER, new CourierJobBehavior());

        modEventBus.addListener(this::registerPayloads);
        modEventBus.addListener(this::addCreativeTabItems);

        modContainer.registerConfig(ModConfig.Type.SERVER, DropzoneServerConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, ChatDisplayConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, HealthBarConfig.SPEC, "dropzone-health-bars-client.toml");
    }

    private void addCreativeTabItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ModWorkSiteItems.WORK_SITE_MARKER);
            event.accept(ModSparring.SPARRING_BELL_ITEM);
            event.accept(ModSparring.SPARRING_PAD_ITEM);
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModRangerItems.ANIMAL_TAG);
            event.accept(ModGrowthItems.PROMISE_RING);
            event.accept(ModGrowthItems.OATH_CHARM);
        }
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        GrowthNetwork.register(event);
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
                CompanionKitingDebugPayload.TYPE,
                CompanionKitingDebugPayload.STREAM_CODEC,
                (payload, context) -> CompanionKitingDebugSink.handle(payload)
        );
        event.registrar("1").playToClient(
                CompanionMiningDebugPayload.TYPE,
                CompanionMiningDebugPayload.STREAM_CODEC,
                (payload, context) -> CompanionMiningDebugSink.handle(payload)
        );
        event.registrar("1").playToClient(
                CompanionBarkDebugPayload.TYPE,
                CompanionBarkDebugPayload.STREAM_CODEC,
                (payload, context) -> CompanionBarkDebugSink.handle(payload)
        );
        event.registrar("1").playToClient(
                CompanionSpeechPayload.TYPE,
                CompanionSpeechPayload.STREAM_CODEC,
                (payload, context) -> CompanionSpeechSink.handle(payload)
        );
        event.registrar("1").playToClient(
                PartyOrderFeedbackPayload.TYPE,
                PartyOrderFeedbackPayload.STREAM_CODEC,
                (payload, context) -> PartyOrderFeedbackSink.handle(payload)
        );
        event.registrar("1").playToClient(
                CompanionMiningDebugClearPayload.TYPE,
                CompanionMiningDebugClearPayload.STREAM_CODEC,
                (payload, context) -> CompanionMiningDebugSink.clear(payload)
        );
        event.registrar("1").playToClient(
                CompanionFishingHookPayload.TYPE,
                CompanionFishingHookPayload.STREAM_CODEC,
                (payload, context) -> CompanionFishingHookSink.handle(payload)
        );
        event.registrar("1").playToClient(
                CompanionFishingHookClearPayload.TYPE,
                CompanionFishingHookClearPayload.STREAM_CODEC,
                (payload, context) -> CompanionFishingHookSink.clear(payload)
        );
        event.registrar("1").playToClient(
                WorkSiteCompanionCandidatesPayload.TYPE,
                WorkSiteCompanionCandidatesPayload.STREAM_CODEC,
                (payload, context) -> WorkSiteCompanionCandidatesSink.handle(payload)
        );
        event.registrar("1").playToClient(
                CompanionListPayload.TYPE,
                CompanionListPayload.STREAM_CODEC,
                (payload, context) -> CompanionListSink.handle(payload)
        );
        event.registrar("1").playToClient(
                PlayerRelationsPayload.TYPE,
                PlayerRelationsPayload.STREAM_CODEC,
                (payload, context) -> PlayerRelationsSink.handle(payload)
        );
        event.registrar("1").playToClient(
                PersonalityRosterPayload.TYPE,
                PersonalityRosterPayload.STREAM_CODEC,
                (payload, context) -> PersonalityRosterSink.handle(payload)
        );
        event.registrar("1").playToServer(
                SetCompanionModePayload.TYPE,
                SetCompanionModePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        if (payload.mode() != CompanionMode.FOLLOW) {
                            companion.setMode(payload.mode());
                        } else if (!CompanionParty.tryJoin(companion, serverPlayer)) {
                            serverPlayer.displayClientMessage(CompanionParty.partyFullMessage(serverPlayer.getServer(), serverPlayer), false);
                        }
                    }
                }
        );
        event.registrar("1").playToServer(
                PartyAttackOrderPayload.TYPE,
                PartyAttackOrderPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        PartyOrders.attack(serverPlayer, payload.entityIds(), payload.victimEntityId());
                    }
                }
        );
        event.registrar("1").playToServer(
                PartyBlockOrderPayload.TYPE,
                PartyBlockOrderPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        PartyOrders.blockOrder(serverPlayer, payload.entityIds(), payload.kind(), payload.pos());
                    }
                }
        );
        event.registrar("1").playToServer(
                PartyOrderPayload.TYPE,
                PartyOrderPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        PartyOrders.apply(serverPlayer, payload.entityIds(), payload.kind());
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
                SetFoodAtHandPayload.TYPE,
                SetFoodAtHandPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setFoodAtHand(payload.value());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetLowHealthResponsePayload.TYPE,
                SetLowHealthResponsePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setLowHealthResponse(payload.response());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetDodgeStylePayload.TYPE,
                SetDodgeStylePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setDodgeStyle(payload.style());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetGuardStylePayload.TYPE,
                SetGuardStylePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setGuardStyle(payload.style());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetPassivePayload.TYPE,
                SetPassivePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setPassive(payload.passive());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetAttentivenessPayload.TYPE,
                SetAttentivenessPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setAttentiveness(payload.attentiveness());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetCombatProfilePayload.TYPE,
                SetCombatProfilePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)
                            && (!payload.profile().castsSpells() || CompanionSpells.isPresent())) {
                        companion.setProfile(payload.profile());
                        if (payload.profile() != CombatProfile.RANGER) {
                            companion.returnAnimalTag(serverPlayer);
                        }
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
                CompanionScreenPresencePayload.TYPE,
                CompanionScreenPresencePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        CompanionAttention.onOptionsScreenPresence(serverPlayer, payload.entityId(), payload.open());
                    }
                }
        );
        event.registrar("1").playToClient(
                CompanionSpellAnimationPayload.TYPE,
                CompanionSpellAnimationPayload.STREAM_CODEC,
                (payload, context) -> CompanionSpellAnimationSink.handle(payload)
        );
        event.registrar("1").playToClient(
                CompanionWeaponSwingPayload.TYPE,
                CompanionWeaponSwingPayload.STREAM_CODEC,
                (payload, context) -> CompanionWeaponSwingSink.handle(payload)
        );
        event.registrar("1").playToServer(
                OpenCompanionBackpackPayload.TYPE,
                OpenCompanionBackpackPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)
                            && serverPlayer.canInteractWithEntity(companion, 4.0D)
                            && !CompanionBackpacks.open(serverPlayer, companion)) {
                        serverPlayer.displayClientMessage(Component.translatable("dropzone.message.no_backpack"), true);
                    }
                }
        );
        event.registrar("1").playToServer(
                SetCompanionAccessoryRenderPayload.TYPE,
                SetCompanionAccessoryRenderPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)
                            && serverPlayer.canInteractWithEntity(companion, 4.0D)) {
                        CompanionAccessories.setRenderVisible(companion, payload.slotId(), payload.index(), payload.visible());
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
                        serverPlayer.displayClientMessage(PendingAssignmentLifecycle.homeInstruction(InteractionStyles.of(serverPlayer.getUUID())), true);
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
                SetWorkRadiusPayload.TYPE,
                SetWorkRadiusPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {

                        companion.setWorkRadius(payload.radius());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetSparsOnItsOwnPayload.TYPE,
                SetSparsOnItsOwnPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setSparsOnItsOwn(payload.allowed());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetBreaksEnabledPayload.TYPE,
                SetBreaksEnabledPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {

                        companion.setBreaksEnabled(payload.enabled());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetBreakDurationPayload.TYPE,
                SetBreakDurationPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {

                        companion.setBreakDurationTicks(payload.ticks());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetJobTimerPayload.TYPE,
                SetJobTimerPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {

                        companion.setJobTimerTicks(payload.ticks());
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
                SetCombatDutyPayload.TYPE,
                SetCombatDutyPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setCombatDutyEnabled(payload.duty(), payload.enabled());
                    }
                }
        );

        event.registrar("1").playToServer(
                EditPlayerRelationsPayload.TYPE,
                EditPlayerRelationsPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        PlayerRelationsEdits.apply(serverPlayer, payload);
                    }
                }
        );

        event.registrar("1").playToServer(
                RequestPlayerRelationsPayload.TYPE,
                RequestPlayerRelationsPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        PlayerRelationsEdits.sendSnapshot(serverPlayer);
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
                RequestCompanionListPayload.TYPE,
                RequestCompanionListPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player() instanceof ServerPlayer serverPlayer)) {
                        return;
                    }
                    CompanionListing.send(serverPlayer);
                }
        );

        event.registrar("1").playToServer(
                SummonCompanionPayload.TYPE,
                SummonCompanionPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer && serverPlayer.getServer() != null) {
                        if (SummonReadiness.refuseWhileRecovering(serverPlayer.getServer(), serverPlayer, payload.companionId())) {
                            return;
                        }
                        if (SummonReadiness.refuseWhereTheServerForbidsIt(serverPlayer.getServer(), serverPlayer, payload.companionId())) {
                            return;
                        }
                        if (!CompanionParty.hasRoomFor(serverPlayer.getServer(), serverPlayer.getUUID(), payload.companionId())) {
                            serverPlayer.displayClientMessage(CompanionParty.partyFullMessage(serverPlayer.getServer(), serverPlayer), false);
                            return;
                        }
                        PendingCompanionCommandQueue.enqueue(serverPlayer.getServer(), payload.companionId(),
                                serverPlayer.getUUID(), PendingCompanionCommandQueue.Action.SUMMON);
                    }
                }
        );

        event.registrar("1").playToServer(
                SendCompanionHomePayload.TYPE,
                SendCompanionHomePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer && serverPlayer.getServer() != null) {
                        PendingCompanionCommandQueue.enqueue(serverPlayer.getServer(), payload.companionId(),
                                serverPlayer.getUUID(), PendingCompanionCommandQueue.Action.HOME);
                    }
                }
        );

        event.registrar("1").playToServer(
                SetFormationSlotPayload.TYPE,
                SetFormationSlotPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player() instanceof ServerPlayer serverPlayer) || serverPlayer.getServer() == null) {
                        return;
                    }
                    FormationAssignment.Result result = FormationAssignment.apply(
                            serverPlayer.getServer(), serverPlayer, payload.companionId(), payload.col(), payload.row());
                    switch (result) {
                        case ASSIGNED, SWAPPED, CLEARED -> CompanionListing.send(serverPlayer);
                        case NOT_LOADED -> serverPlayer.displayClientMessage(Component.translatable("dropzone.message.companion_unreachable"), false);
                        case NOT_OWNER, INVALID_SLOT -> { }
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
                        companion.setAutoSkinEnabled(false);
                    }
                }
        );
        event.registrar("1").playToServer(
                SetCompanionSkinUrlPayload.TYPE,
                SetCompanionSkinUrlPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {

                        String trimmed = payload.skinUrl().trim();
                        if (!trimmed.isEmpty() && !DropzoneServerConfig.allowsSkinsFromLinks()) {
                            serverPlayer.displayClientMessage(Component.translatable("dropzone.message.server.skin_links_off"), false);
                        } else if (trimmed.isEmpty() || isHttpUrl(trimmed)) {
                            companion.setSkinUrl(trimmed);
                            companion.setAutoSkinEnabled(false);
                        }
                    }
                }
        );
        event.registrar("1").playToServer(
                SetSkinUrlSlimPayload.TYPE,
                SetSkinUrlSlimPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setSkinUrlSlim(payload.slim());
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
                SetCompanionBioPayload.TYPE,
                SetCompanionBioPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setCustomBio(payload.bio().trim());
                    }
                }
        );

        event.registrar("1").playToServer(
                SetCompanionPersonalityPayload.TYPE,
                SetCompanionPersonalityPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.isCreative()
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        ResourceLocation personalityId = ResourceLocation.tryParse(payload.personalityId());
                        if (personalityId != null && PersonalityRegistry.get(personalityId).isPresent()) {
                            companion.setPersonalityId(payload.personalityId());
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
                        if (payload.enabled() && !DropzoneServerConfig.allowsJob(payload.job())) {
                            serverPlayer.displayClientMessage(Component.translatable("dropzone.message.server.job_off"), false);
                        }
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkJobTierPayload.TYPE,
                SetWorkJobTierPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && serverPlayer.level().getEntity(payload.entityId()) instanceof CompanionEntity companion
                            && companion.isOwnedBy(serverPlayer)) {
                        companion.setJobTier(payload.job(), payload.tier());
                    }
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
                        companion.setWorkJobSettings(
                                payload.job(),
                                current.withTaskToggle(payload.job(), payload.toggleIndex(), payload.on())
                        );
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
                SetWorkSiteCategoryPayload.TYPE,
                SetWorkSiteCategoryPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isPlacedBy(serverPlayer)) {
                        if (payload.kind() == WorkSiteKind.STOREHOUSE) {
                            site.setKind(WorkSiteKind.STOREHOUSE);
                        } else {
                            site.applyPlayerCategory(payload.category());
                        }
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkSiteMiningTaskPayload.TYPE,
                SetWorkSiteMiningTaskPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isPlacedBy(serverPlayer)) {
                        site.applyPlayerMiningTask(payload.miningTask());
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkSiteCropPlanPayload.TYPE,
                SetWorkSiteCropPlanPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isPlacedBy(serverPlayer)) {
                        site.setCropPlan(payload.plan());
                    }
                }
        );
        event.registrar("1").playToServer(
                SparringBellActionPayload.TYPE,
                SparringBellActionPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        SparringBellRequests.handle(serverPlayer, payload);
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkSiteCraftingBillsPayload.TYPE,
                SetWorkSiteCraftingBillsPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isPlacedBy(serverPlayer)) {
                        FurnaceWorkProfile furnaceProfile = FurnaceWorkProfile.forJob(site.category());
                        Predicate<Item> producible = furnaceProfile != null
                                ? item -> furnaceProfile.isProducible(serverPlayer.level(), item)
                                : CraftingRecipes.of(serverPlayer.level())::isCraftable;
                        List<CraftingBill> accepted = new ArrayList<>();
                        for (CraftingBill bill : CraftingBill.decodeList(payload.encodedBills())) {
                            Item item = BuiltInRegistries.ITEM.get(bill.item());
                            if (item != Items.AIR && producible.test(item)) {
                                accepted.add(bill);
                            }
                        }
                        site.setCraftingBills(accepted);
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkSiteStockRulesPayload.TYPE,
                SetWorkSiteStockRulesPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isPlacedBy(serverPlayer)) {
                        List<CraftingBill> accepted = new ArrayList<>();
                        for (CraftingBill rule : CraftingBill.decodeList(payload.encodedRules())) {
                            if (BuiltInRegistries.ITEM.containsKey(rule.item())) {
                                accepted.add(rule.withMode(CraftingBill.Mode.UNTIL_HAVE));
                            }
                        }
                        site.setStockRules(accepted);
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkSiteNeverCollectPayload.TYPE,
                SetWorkSiteNeverCollectPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isPlacedBy(serverPlayer)) {
                        Set<ResourceLocation> accepted = new LinkedHashSet<>();
                        for (ResourceLocation item : ItemIdSets.decode(payload.encodedItems())) {
                            if (BuiltInRegistries.ITEM.containsKey(item)) {
                                accepted.add(item);
                            }
                        }
                        site.setNeverCollect(accepted);
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkSiteKeptFoodPayload.TYPE,
                SetWorkSiteKeptFoodPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isPlacedBy(serverPlayer)) {
                        site.setKeptFood(FoodListEntry.registeredOnly(FoodListEntry.decode(payload.encodedEntries())));
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkSiteStationFuelPayload.TYPE,
                SetWorkSiteStationFuelPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isPlacedBy(serverPlayer)) {
                        Set<ResourceLocation> accepted = new LinkedHashSet<>();
                        for (ResourceLocation item : ItemIdSets.decode(payload.encodedItems())) {
                            if (BuiltInRegistries.ITEM.containsKey(item)) {
                                accepted.add(item);
                            }
                        }
                        site.setStationFuel(accepted);
                    }
                }
        );
        event.registrar("1").playToServer(
                ReleaseWorkSiteClaimPayload.TYPE,
                ReleaseWorkSiteClaimPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isPlacedBy(serverPlayer)) {
                        site.forceReleaseClaim();
                    }
                }
        );
        event.registrar("1").playToServer(
                SetWorkSiteIntFieldPayload.TYPE,
                SetWorkSiteIntFieldPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isPlacedBy(serverPlayer)) {
                        site.applyPlayerIntField(payload.field(), payload.value());
                    }
                }
        );
        event.registrar("1").playToServer(
                SortStorehousePayload.TYPE,
                SortStorehousePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer
                            && loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site
                            && site.isStorehouse()
                            && site.isPlacedBy(serverPlayer)) {
                        serverPlayer.displayClientMessage(StorehouseSorter.message(StorehouseSorter.sort(serverPlayer.serverLevel(), site)), true);
                    }
                }
        );
        event.registrar("1").playToServer(
                RequestWorkSiteCompanionCandidatesPayload.TYPE,
                RequestWorkSiteCompanionCandidatesPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player() instanceof ServerPlayer serverPlayer)
                            || !(loadedBlockEntity(serverPlayer.serverLevel(), payload.pos()) instanceof WorkSiteMarkerBlockEntity site)
                            || !site.isPlacedBy(serverPlayer)) {
                        return;
                    }
                    double searchSize = CompanionEntity.MAX_WORK_RADIUS * 2.0;
                    AABB searchBounds = AABB.ofSize(Vec3.atCenterOf(payload.pos()), searchSize, searchSize, searchSize);
                    List<WorkSiteCompanionCandidatesPayload.Option> options = new ArrayList<>();
                    for (CompanionEntity companion : serverPlayer.level().getEntitiesOfClass(CompanionEntity.class, searchBounds, c -> c.isOwnedBy(serverPlayer))) {
                        double radius = companion.getWorkRadius();
                        if (companion.blockPosition().distSqr(payload.pos()) <= radius * radius) {
                            options.add(new WorkSiteCompanionCandidatesPayload.Option(companion.getUUID(), companion.getName().getString()));
                        }
                    }
                    PacketDistributor.sendToPlayer(serverPlayer, new WorkSiteCompanionCandidatesPayload(payload.pos(), options));
                }
        );
        event.registrar("1").playToServer(
                ForceAssignCompanionPayload.TYPE,
                ForceAssignCompanionPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player() instanceof ServerPlayer serverPlayer)
                            || !(serverPlayer.level() instanceof ServerLevel serverLevel)
                            || !(loadedBlockEntity(serverLevel, payload.pos()) instanceof WorkSiteMarkerBlockEntity site)
                            || !site.isPlacedBy(serverPlayer)
                            || !(serverLevel.getEntity(payload.companionId()) instanceof CompanionEntity companion)
                            || !companion.isOwnedBy(serverPlayer)) {
                        return;
                    }
                    double radius = companion.getWorkRadius();
                    if (companion.blockPosition().distSqr(payload.pos()) > radius * radius) {
                        return;
                    }
                    if (site.isStorehouse()) {
                        return;
                    }
                    site.forceClaim(companion);
                    if (site.category() == WorkJob.MINING) {
                        companion.getMiningState().setActiveSite(site.getBlockPos(), site.miningTask());
                    } else if (site.category() == WorkJob.WOOD_CUTTING) {
                        companion.getWoodCuttingState().setActiveSite(site.getBlockPos());
                    } else if (site.category() == WorkJob.FARMING) {
                        companion.getFarmingState().setActiveSite(site.getBlockPos());
                    } else if (site.category() == WorkJob.FISHING) {
                        companion.getFishingState().setActiveSite(site.getBlockPos());
                    } else if (site.category() == WorkJob.HUSBANDRY) {
                        companion.getHusbandryState().setActiveSite(site.getBlockPos());
                    } else if (site.category() == WorkJob.CRAFTING) {
                        companion.getCraftingState().setActiveSite(site.getBlockPos());
                    } else if (FurnaceWorkProfile.isFurnaceJob(site.category())) {
                        companion.getFurnaceWorkState(site.category()).setActiveSite(site.getBlockPos());
                    }
                    if (!companion.isJobEnabled(site.category())) {
                        companion.setJobEnabled(site.category(), true);
                        serverPlayer.displayClientMessage(
                                Component.translatable("dropzone.message.job_auto_enabled", companion.getName()),
                                false
                        );
                    }
                    companion.setMode(CompanionMode.HOME);
                    companion.setBreakEndsAtTick(0L);
                    companion.requestForcedJob(site.category());
                }
        );

        event.registrar("1").playToServer(
                SyncChatConfigPayload.TYPE,
                SyncChatConfigPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        ChatConfigRegistry.update(serverPlayer.getUUID(), payload.snapshot());
                    }
                }
        );

        event.registrar("1").playToServer(
                SetInteractionStylePayload.TYPE,
                SetInteractionStylePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        InteractionStyles.update(serverPlayer.getUUID(), payload.style());
                    }
                }
        );
    }

    @Nullable
    private static BlockEntity loadedBlockEntity(ServerLevel level, BlockPos pos) {
        return level.isAreaLoaded(pos, 0) ? level.getBlockEntity(pos) : null;
    }

    private static boolean isHttpUrl(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            return uri.getHost() != null && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme));
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
