package com.dorosz.dropzone.compat.epicfight.client;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.client.healthbar.HealthBarConfig;
import com.dorosz.dropzone.client.render.ClientFishingHookCache;
import com.dorosz.dropzone.client.render.CompanionPoseAnimator;
import com.dorosz.dropzone.client.render.CompanionPoseAnimators;
import com.dorosz.dropzone.client.render.CompanionPortraitDrawing;
import com.dorosz.dropzone.compat.epicfight.EpicFightCompanionPatch;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.client.event.types.registry.RegisterPatchedRenderersEvent;

public final class EpicFightCompanionDrawing {
    private static volatile boolean installed;

    private EpicFightCompanionDrawing() {}

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        EpicFightClientEventHooks.Registry.ADD_PATCHED_ENTITY.registerEvent(EpicFightCompanionDrawing::offerTheCompanionRenderer);
        EpicFightCompanionPatch.drawTheUsualWayWhen(EpicFightCompanionDrawing::hasNoEpicFightLookRightNow);
        EpicFightCompanionPatch.markAsATargetWhen(EpicFightCompanionDrawing::isMarkedAsATarget);
    }

    private static void offerTheCompanionRenderer(RegisterPatchedRenderersEvent.AddEntity renderers) {
        keepEpicFightsOverheadDisplaysOffCompanions();
        renderers.addPatchedEntityRenderer(
                ModEntityTypes.COMPANION.get(),
                entityType -> new EpicFightCompanionRenderer(renderers.getContext(), entityType).initLayerLast(renderers.getContext(), entityType));
    }

    private static void keepEpicFightsOverheadDisplaysOffCompanions() {
        try {
            EpicFightOverheadDisplays.keepOffCompanions();
        } catch (RuntimeException | LinkageError failure) {
            Dropzone.LOGGER.warn("[dropzone] Epic Fight's own health bar and target marker stay over companions: {}", failure.toString());
        }
    }

    static boolean isMarkedAsATarget(CompanionEntity companion) {
        LocalPlayer viewer = Minecraft.getInstance().player;
        return viewer == null
                || !viewer.getUUID().equals(companion.getOwnerUUID())
                || HealthBarConfig.EPIC_FIGHT_TARGET_OUTLINE_ON_OWN_COMPANIONS.get();
    }

    static boolean hasNoEpicFightLookRightNow(CompanionEntity companion) {
        return !companion.isAddedToLevel()
                || CompanionPortraitDrawing.isUnderWay()
                || ClientFishingHookCache.hasALineOut(companion.getId())
                || CompanionPoseAnimators.current().poseStrength(companion) >= CompanionPoseAnimator.ACTION_POSE;
    }
}
