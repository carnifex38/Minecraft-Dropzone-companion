package com.dorosz.dropzone.compat.epicfight.client;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import yesman.epicfight.client.gui.EntityUI;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

public final class EpicFightOverheadDisplays {
    private static boolean keptOffCompanions;

    private EpicFightOverheadDisplays() {}

    public static synchronized void keepOffCompanions() {
        if (keptOffCompanions) {
            return;
        }
        keptOffCompanions = true;
        drawOnlyOver(EntityUI.TARGET_INDICATOR, EpicFightCompanionDrawing::isMarkedAsATarget);
        drawOnlyOver(EntityUI.HEALTH_BAR, companion -> false);
    }

    private static void drawOnlyOver(EntityUI display, Predicate<CompanionEntity> companionsItIsDrawnOver) {
        int place = EntityUI.ENTITY_UI_LIST.indexOf(display);
        if (place < 0) {
            return;
        }
        EntityUI guarded = new GuardedDisplay(display, companionsItIsDrawnOver);
        EntityUI.ENTITY_UI_LIST.remove(guarded);
        EntityUI.ENTITY_UI_LIST.set(place, guarded);
    }

    private static final class GuardedDisplay extends EntityUI {
        private final EntityUI display;
        private final Predicate<CompanionEntity> companionsItIsDrawnOver;

        private GuardedDisplay(EntityUI display, Predicate<CompanionEntity> companionsItIsDrawnOver) {
            this.display = display;
            this.companionsItIsDrawnOver = companionsItIsDrawnOver;
        }

        @Override
        public boolean shouldDraw(LivingEntity entity, @Nullable LivingEntityPatch<?> entityPatch, LocalPlayerPatch viewerPatch, float partialTicks) {
            if (entity instanceof CompanionEntity companion && !this.companionsItIsDrawnOver.test(companion)) {
                return false;
            }
            return this.display.shouldDraw(entity, entityPatch, viewerPatch, partialTicks);
        }

        @Override
        public void draw(
                LivingEntity entity,
                @Nullable LivingEntityPatch<?> entityPatch,
                LocalPlayerPatch viewerPatch,
                PoseStack poseStack,
                MultiBufferSource buffers,
                float partialTicks
        ) {
            this.display.draw(entity, entityPatch, viewerPatch, poseStack, buffers, partialTicks);
        }
    }
}
