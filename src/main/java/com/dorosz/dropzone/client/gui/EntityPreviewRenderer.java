package com.dorosz.dropzone.client.gui;

import com.dorosz.dropzone.client.render.CompanionPortraitDrawing;
import com.dorosz.dropzone.entity.CompanionBody;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;

import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class EntityPreviewRenderer {
    private EntityPreviewRenderer() {}

    private static final float REFERENCE_BOX_SIZE = 70.0F;
    private static final float REFERENCE_SCALE = 30.0F;

    public static void renderRotating(
            GuiGraphics guiGraphics, int x1, int y1, int x2, int y2, float yOffset,
            float bodyYawDegrees, LivingEntity entity
    ) {
        float centerX = (float) (x1 + x2) / 2.0F;
        float centerY = (float) (y1 + y2) / 2.0F;

        float scale = REFERENCE_SCALE * Math.min(x2 - x1, y2 - y1) / REFERENCE_BOX_SIZE;
        guiGraphics.enableScissor(x1, y1, x2, y2);

        Quaternionf tilt = new Quaternionf();
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);

        float prevBodyRot = entity.yBodyRot;
        float prevYRot = entity.getYRot();
        float prevXRot = entity.getXRot();
        float prevYHeadRotO = entity.yHeadRotO;
        float prevYHeadRot = entity.yHeadRot;

        entity.yBodyRot = bodyYawDegrees;
        entity.setYRot(bodyYawDegrees);
        entity.setXRot(0.0F);
        entity.yHeadRot = entity.getYRot();
        entity.yHeadRotO = entity.getYRot();

        float entityScale = entity.getScale();
        Vector3f translate = new Vector3f(0.0F, CompanionBody.drawnHeightOf(entity) / 2.0F + yOffset * entityScale, 0.0F);
        float finalScale = scale / entityScale;
        CompanionPortraitDrawing.draw(() ->
                InventoryScreen.renderEntityInInventory(guiGraphics, centerX, centerY, finalScale, translate, pose, tilt, entity));

        entity.yBodyRot = prevBodyRot;
        entity.setYRot(prevYRot);
        entity.setXRot(prevXRot);
        entity.yHeadRotO = prevYHeadRotO;
        entity.yHeadRot = prevYHeadRot;

        guiGraphics.disableScissor();
    }
}
