package com.dorosz.dropzone.client;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.client.debug.ClientBarkDebugCache;
import com.dorosz.dropzone.client.debug.ClientKitingDebugCache;
import com.dorosz.dropzone.client.debug.ClientMiningDebugCache;
import com.dorosz.dropzone.client.debug.ClientPathDebugCache;
import com.dorosz.dropzone.client.feedback.ClientOrderMarkers;
import com.dorosz.dropzone.client.gui.ChatConfigScreen;
import com.dorosz.dropzone.client.gui.CompanionInventoryScreen;
import com.dorosz.dropzone.client.render.ClientFishingHookCache;
import com.dorosz.dropzone.client.render.CompanionRenderer;
import com.dorosz.dropzone.compat.curios.client.CuriosCompanionLayer;
import com.dorosz.dropzone.compat.hackersnslashers.client.HackersNSlashersPoseAnimator;
import com.dorosz.dropzone.compat.CompanionBodyAnimation;
import com.dorosz.dropzone.compat.bettercombat.client.BetterCombatPoseAnimator;
import com.dorosz.dropzone.compat.epicfight.client.EpicFightCompanionDrawing;
import com.dorosz.dropzone.compat.ironsspells.client.IronsSpellsPoseAnimator;
import com.dorosz.dropzone.compat.sophisticatedbackpacks.client.CompanionBackpackScreenButtons;
import com.dorosz.dropzone.compat.KnownModIds;
import com.dorosz.dropzone.client.render.CompanionPoseAnimators;
import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.client.speech.ClientSpeechBubbleCache;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.inventory.ModMenuTypes;
import com.dorosz.dropzone.network.CompanionBarkDebugSink;
import com.dorosz.dropzone.network.CompanionFishingHookSink;
import com.dorosz.dropzone.network.CompanionKitingDebugSink;
import com.dorosz.dropzone.network.CompanionMiningDebugSink;
import com.dorosz.dropzone.network.CompanionPathDebugSink;
import com.dorosz.dropzone.network.CompanionSpeechSink;
import com.dorosz.dropzone.network.CompanionWeaponSwingSink;
import com.dorosz.dropzone.network.PartyOrderFeedbackSink;
import com.dorosz.dropzone.ranger.ModRangerComponents;
import com.dorosz.dropzone.ranger.ModRangerItems;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Dropzone.MODID, value = Dist.CLIENT)
public class DropzoneClientSetup {
    public static final KeyMapping OPEN_COMPANION_LIST = new KeyMapping(
            ModKeyNames.COMPANION_LIST, GLFW.GLFW_KEY_K, "key.categories.dropzone");
    public static final KeyMapping PARTY_WHEEL = new KeyMapping(
            ModKeyNames.PARTY_WHEEL, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_GRAVE_ACCENT, "key.categories.dropzone");

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        CompanionPathDebugSink.install(ClientPathDebugCache::handle, ClientPathDebugCache::clear);
        CompanionMiningDebugSink.install(ClientMiningDebugCache::handle, ClientMiningDebugCache::clear);
        CompanionBarkDebugSink.install(ClientBarkDebugCache::handle);
        CompanionKitingDebugSink.install(ClientKitingDebugCache::handle);
        CompanionSpeechSink.install(ClientSpeechBubbleCache::handle);
        PartyOrderFeedbackSink.install(ClientOrderMarkers::handle);
        CompanionFishingHookSink.install(ClientFishingHookCache::handle, ClientFishingHookCache::clear);
        SkinLibrary.scan();
        event.registerEntityRenderer(ModEntityTypes.COMPANION.get(), CompanionRenderer::new);
        installCompanionPoseAnimator();
        installSpellCastAnimator();
        installWeaponSwingAnimator();
        installWholeBodyAnimation();
        installBackpackScreenButtons();

        ModList.get().getModContainerById(Dropzone.MODID).ifPresent(container ->
                container.registerExtensionPoint(IConfigScreenFactory.class,
                        (IConfigScreenFactory) (c, modListScreen) -> new ChatConfigScreen(modListScreen)));
    }

    @SubscribeEvent
    static void addRendererLayers(EntityRenderersEvent.AddLayers event) {
        if (!Dropzone.integrations().isActive(KnownModIds.CURIOS)) {
            return;
        }
        try {
            if (CuriosCompanionLayer.install(event)) {
                Dropzone.LOGGER.info("[dropzone] companions render the Curios items they wear");
            }
        } catch (RuntimeException | LinkageError failure) {
            Dropzone.LOGGER.warn("[dropzone] Curios models on companions are unavailable; "
                    + "the Curios slots and screen still work", failure);
        }
    }

    private static void installBackpackScreenButtons() {
        if (!Dropzone.integrations().isActive(KnownModIds.SOPHISTICATED_BACKPACKS)) {
            return;
        }
        try {
            CompanionBackpackScreenButtons.install();
        } catch (RuntimeException | LinkageError failure) {
            Dropzone.LOGGER.warn("[dropzone] the Back button on a companion's backpack screen is unavailable; "
                    + "the screen still opens and closes normally", failure);
        }
    }

    private static void installCompanionPoseAnimator() {
        ModList mods = ModList.get();
        if (!mods.isLoaded(KnownModIds.HACKERS_N_SLASHERS) || !mods.isLoaded(KnownModIds.PLAYER_ANIMATION_LIBRARY)) {
            return;
        }
        try {
            CompanionPoseAnimators.install(HackersNSlashersPoseAnimator.create());
            Dropzone.LOGGER.info("[dropzone] companions play Hackers 'n Slashers' own player attack animations through the Player Animation Library");
        } catch (RuntimeException | LinkageError failure) {
            Dropzone.LOGGER.warn("[dropzone] Hackers 'n Slashers player-animation playback for companions is unavailable; "
                    + "companions keep the mod's mob animations", failure);
        }
    }

    private static void installWholeBodyAnimation() {
        if (!Dropzone.integrations().isActive(KnownModIds.EPIC_FIGHT)) {
            return;
        }
        try {
            EpicFightCompanionDrawing.install();
            Dropzone.LOGGER.info("[dropzone] companions are drawn with Epic Fight's animated body, wearing their own skin, armor and held items");
        } catch (RuntimeException | LinkageError failure) {
            Dropzone.LOGGER.warn("[dropzone] Epic Fight's animated body for companions is unavailable; companions are drawn the usual way", failure);
        }
    }

    private static void installWeaponSwingAnimator() {
        CompanionWeaponSwingSink.install(ClientWeaponSwingFallback::handle);
        ModList mods = ModList.get();
        if (!mods.isLoaded(KnownModIds.BETTER_COMBAT) || !mods.isLoaded(KnownModIds.PLAYER_ANIMATOR) || CompanionBodyAnimation.isTakenOver()) {
            return;
        }
        try {
            CompanionPoseAnimators.install(BetterCombatPoseAnimator.create());
            Dropzone.LOGGER.info("[dropzone] companions play Better Combat's own attack animations and weapon stances through Player Animator");
        } catch (RuntimeException | LinkageError failure) {
            Dropzone.LOGGER.warn("[dropzone] Better Combat attack animations and weapon stances for companions are unavailable; "
                    + "companions keep swinging the vanilla way", failure);
        }
    }

    private static void installSpellCastAnimator() {
        ModList mods = ModList.get();
        if (!mods.isLoaded(KnownModIds.IRONS_SPELLBOOKS) || !mods.isLoaded(KnownModIds.PLAYER_ANIMATOR)) {
            return;
        }
        try {
            CompanionPoseAnimators.install(IronsSpellsPoseAnimator.create());
            Dropzone.LOGGER.info("[dropzone] companions play Iron's Spells 'n Spellbooks' own cast animations through Player Animator");
        } catch (RuntimeException | LinkageError failure) {
            Dropzone.LOGGER.warn("[dropzone] Iron's Spells 'n Spellbooks cast animations for companions are unavailable; "
                    + "companions keep casting without them", failure);
        }
    }

    @SubscribeEvent
    static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenuTypes.COMPANION_MENU.get(), CompanionInventoryScreen::new);
    }

    @SubscribeEvent
    static void registerItemProperties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(
                ModRangerItems.ANIMAL_TAG.get(),
                ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "registered"),
                (stack, level, entity, seed) -> stack.has(ModRangerComponents.REGISTERED_ANIMAL.get()) ? 1.0F : 0.0F
        ));
    }

    @SubscribeEvent
    static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_COMPANION_LIST);
        event.register(PARTY_WHEEL);
    }
}
