package com.dorosz.dropzone.client;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.crafting.CraftingRecipes;
import com.dorosz.dropzone.client.debug.ClientKitingDebugCache;
import com.dorosz.dropzone.client.debug.ClientMiningDebugCache;
import com.dorosz.dropzone.client.debug.ClientPathDebugCache;
import com.dorosz.dropzone.client.debug.HomeRadiusDebugRenderer;
import com.dorosz.dropzone.client.debug.HomeRadiusDebugState;
import com.dorosz.dropzone.client.debug.SparringArenaDisplayState;
import com.dorosz.dropzone.client.debug.SparringArenaRenderer;
import com.dorosz.dropzone.client.debug.BarkDebugRenderer;
import com.dorosz.dropzone.client.debug.KitingDebugRenderer;
import com.dorosz.dropzone.client.debug.MiningDebugRenderer;
import com.dorosz.dropzone.client.debug.PathDebugRenderer;
import com.dorosz.dropzone.client.render.FishingLineRenderer;
import com.dorosz.dropzone.client.debug.WorkRadiusDebugRenderer;
import com.dorosz.dropzone.client.debug.WorkRadiusDebugState;
import com.dorosz.dropzone.client.debug.WorkSitePreviewRenderer;
import com.dorosz.dropzone.client.debug.WorkSitePreviewState;
import com.dorosz.dropzone.client.gui.CompanionListScreen;
import com.dorosz.dropzone.client.feedback.ClientOrderMarkers;
import com.dorosz.dropzone.client.feedback.AttackTargetOutline;
import com.dorosz.dropzone.client.feedback.OrderMarkerRenderer;
import com.dorosz.dropzone.client.gui.CompanionScreen;
import com.dorosz.dropzone.client.gui.SparringBellScreen;
import com.dorosz.dropzone.client.gui.WorkSiteScreen;
import com.dorosz.dropzone.client.healthbar.HealthBarRenderer;
import com.dorosz.dropzone.client.healthbar.HealthBarTracker;
import com.dorosz.dropzone.client.overlay.NameTagsOverShaders;
import com.dorosz.dropzone.client.speech.SpeechBubbleRenderer;
import com.dorosz.dropzone.client.wheel.PartyWheelController;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionListSink;
import com.dorosz.dropzone.network.PersonalityRosterSink;
import com.dorosz.dropzone.network.PlayerRelationsSink;
import com.dorosz.dropzone.network.WorkSiteCompanionCandidatesSink;
import com.dorosz.dropzone.network.SparringBellActionPayload;
import com.dorosz.dropzone.sparring.SparringArena;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import com.dorosz.dropzone.interaction.CompanionClick;
import com.dorosz.dropzone.social.GiftCategoryResolver;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Dropzone.MODID, value = Dist.CLIENT)
public class DropzoneClient {

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        while (DropzoneClientSetup.OPEN_COMPANION_LIST.consumeClick()) {
            if (Minecraft.getInstance().screen == null) {
                CompanionListScreen.open();
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRenderNameTag(RenderNameTagEvent event) {
        NameTagsOverShaders.onRenderNameTag(event);
    }

    @SubscribeEvent
    static void onRenderLevelStage(RenderLevelStageEvent event) {
        PathDebugRenderer.onRenderLevelStage(event);
        KitingDebugRenderer.onRenderLevelStage(event);
        MiningDebugRenderer.onRenderLevelStage(event);
        BarkDebugRenderer.onRenderLevelStage(event);
        HomeRadiusDebugRenderer.onRenderLevelStage(event);
        SparringArenaRenderer.onRenderLevelStage(event);
        WorkRadiusDebugRenderer.onRenderLevelStage(event);
        WorkSitePreviewRenderer.onRenderLevelStage(event);
        FishingLineRenderer.onRenderLevelStage(event);
        SpeechBubbleRenderer.onRenderLevelStage(event);
        HealthBarRenderer.onRenderLevelStage(event);
        NameTagsOverShaders.onRenderLevelStage(event);
        OrderMarkerRenderer.onRenderLevelStage(event);
        AttackTargetOutline.onRenderLevelStage(event);
    }

    @SubscribeEvent
    static void onRecipesUpdated(RecipesUpdatedEvent event) {
        CraftingRecipes.invalidate(event.getRecipeManager());
    }

    @SubscribeEvent
    static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!event.getEntity().level().isClientSide()
                || !(event.getTarget() instanceof CompanionEntity companion)
                || !companion.isTame()
                || !companion.isOwnedBy(event.getEntity())) {
            return;
        }
        ItemStack held = event.getItemStack();
        CompanionClick.Action action = CompanionClick.byTheOwner(
                InteractionStyleSync.chosen(), event.getEntity().isShiftKeyDown(), held.isEmpty(),
                GiftCategoryResolver.resolve(held).isPresent());
        if (action == CompanionClick.Action.OPEN_WINDOW) {
            CompanionScreen.open(companion);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onUseClickSwallowedByAnotherMod(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!event.isCanceled() || !event.isUseItem() || minecraft.player == null || minecraft.level == null) {
            return;
        }
        if (SwallowedUseClick.isGivenBack(
                PartyWheelController.get().guardsInteractions(),
                event.getHand() == InteractionHand.MAIN_HAND,
                minecraft.player.getMainHandItem().isEmpty(),
                aimOf(minecraft.hitResult, minecraft.level))) {
            event.setCanceled(false);
            event.setSwingHand(true);
        }
    }

    private static SwallowedUseClick.Aim aimOf(HitResult hit, Level level) {
        if (hit instanceof EntityHitResult onAnEntity && onAnEntity.getEntity() instanceof CompanionEntity) {
            return SwallowedUseClick.Aim.COMPANION;
        }
        if (hit instanceof BlockHitResult onABlock && hit.getType() == HitResult.Type.BLOCK) {
            if (SparringArenaDisplayState.bellWhoseArenaIsBeingMoved().isPresent()) {
                return SwallowedUseClick.Aim.BLOCK_WHILE_MOVING_THE_ARENA;
            }
            String namespace = BuiltInRegistries.BLOCK.getKey(level.getBlockState(onABlock.getBlockPos()).getBlock()).getNamespace();
            if (Dropzone.MODID.equals(namespace)) {
                return SwallowedUseClick.Aim.OWN_BLOCK;
            }
        }
        return SwallowedUseClick.Aim.SOMETHING_ELSE;
    }

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (level.isClientSide() && SparringArenaDisplayState.bellWhoseArenaIsBeingMoved().isPresent()) {
            moveTheArenaTo(event, pos);
            return;
        }
        if (level.isClientSide()
                && !event.getEntity().isSecondaryUseActive()
                && level.getBlockEntity(pos) instanceof SparringBellBlockEntity bell) {
            SparringBellScreen.open(bell);
            return;
        }
        if (!level.isClientSide()
                || !CompanionClick.opensAWorkSite(InteractionStyleSync.chosen(), event.getEntity().isShiftKeyDown(),
                        event.getHand() == InteractionHand.MAIN_HAND, event.getItemStack().isEmpty())
                || !(level.getBlockState(pos).getBlock() instanceof WorkSiteMarkerBlock)
                || !(level.getBlockEntity(pos) instanceof WorkSiteMarkerBlockEntity site)
                || !site.isPlacedBy(event.getEntity())) {
            return;
        }
        WorkSiteScreen.open(site);
    }

    @SubscribeEvent
    static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof CompanionEntity companion) {
            ClientPathDebugCache.clear(companion.getId());
            ClientKitingDebugCache.clear(companion.getId());
            ClientMiningDebugCache.clear(companion.getId());
            HomeRadiusDebugState.remove(companion.getId());
            WorkRadiusDebugState.remove(companion.getId());
            HealthBarTracker.remove(companion.getId());
        }
    }

    @SubscribeEvent
    static void onClientLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        clearConnectionState();
        ChatDisplayConfig.sendToServer();
        InteractionStyleSync.tellTheServer();
    }

    @SubscribeEvent
    static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clearConnectionState();
    }

    @SubscribeEvent
    static void onClientPlayerClone(ClientPlayerNetworkEvent.Clone event) {
        clearDebugState();
    }

    @SubscribeEvent
    static void onClientPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity().level().isClientSide()) {
            clearDebugState();
        }
    }

    private static void moveTheArenaTo(PlayerInteractEvent.RightClickBlock event, BlockPos clicked) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        BlockPos bell = SparringArenaDisplayState.bellWhoseArenaIsBeingMoved().orElseThrow();
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        BlockPos fromTheBell = clicked.equals(bell) ? BlockPos.ZERO : clicked.above().subtract(bell);
        if (!SparringArena.mayCentreAt(fromTheBell.getX(), fromTheBell.getY(), fromTheBell.getZ())) {
            event.getEntity().displayClientMessage(
                    Component.translatable("dropzone.message.sparring.move_arena.too_far", SparringArena.FURTHEST_CENTRE_FROM_THE_BELL), true);
            return;
        }
        SparringArenaDisplayState.stopMovingTheArena();
        PacketDistributor.sendToServer(SparringBellActionPayload.arenaCentre(bell, clicked));
        event.getEntity().displayClientMessage(Component.translatable(clicked.equals(bell)
                ? "dropzone.message.sparring.move_arena.reset" : "dropzone.message.sparring.move_arena.done"), true);
    }

    private static void clearConnectionState() {
        clearDebugState();
        PersonalityRosterSink.clear();
    }

    private static void clearDebugState() {
        ClientPathDebugCache.clearAll();
        ClientKitingDebugCache.clearAll();
        ClientMiningDebugCache.clearAll();
        HomeRadiusDebugState.clear();
        SparringArenaDisplayState.clear();
        WorkRadiusDebugState.clear();
        WorkSitePreviewState.clear();
        HealthBarTracker.clear();
        HealthBarRenderer.forgetDrawnCompanions();
        WorkSiteCompanionCandidatesSink.clear();
        CompanionListSink.clear();
        PlayerRelationsSink.clear();
        ClientOrderMarkers.clear();
    }
}
