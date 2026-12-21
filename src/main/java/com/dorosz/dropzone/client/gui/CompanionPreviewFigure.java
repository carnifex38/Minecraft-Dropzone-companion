package com.dorosz.dropzone.client.gui;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.network.CompanionListPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

final class CompanionPreviewFigure {
    private static final float START_YAW = 155.0F;
    private static final float DEGREES_PER_PIXEL = 1.0F;
    private static final float FULL_TURN = 360.0F;
    private static final float Y_OFFSET = 0.0625F;

    private final CompanionEntity figure = new CompanionEntity(ModEntityTypes.COMPANION.get(), Minecraft.getInstance().level);
    private float yaw = START_YAW;

    void turn(double draggedPixels) {
        this.yaw = (float) ((this.yaw - draggedPixels * DEGREES_PER_PIXEL) % FULL_TURN);
    }

    void reset() {
        this.yaw = START_YAW;
    }

    void dress(CompanionListPayload.Entry entry, @Nullable CompanionEntity loaded) {
        this.wear(entry.skinId(), entry.skinUrl(), loaded);
    }

    void dressAs(CompanionEntity companion) {
        this.wear(companion.getSkinId(), companion.getSkinUrl(), companion);
    }

    private void wear(String skinId, String skinUrl, @Nullable CompanionEntity loaded) {
        this.figure.setSkinId(skinId);
        this.figure.setSkinUrl(skinUrl);
        this.figure.setSkinUrlSlim(loaded != null && loaded.isSkinUrlSlim());
        this.figure.setAutoSkinEnabled(loaded != null && loaded.isAutoSkinEnabled());
        if (loaded != null) {
            this.figure.setUUID(loaded.getUUID());
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack wanted = loaded == null || loaded.isArmorHidden(slot) ? ItemStack.EMPTY : loaded.getItemBySlot(slot);
            if (!ItemStack.matches(this.figure.getItemBySlot(slot), wanted)) {
                this.figure.setItemSlot(slot, wanted.copy());
            }
        }
    }

    void render(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2) {
        EntityPreviewRenderer.renderRotating(guiGraphics, x1, y1, x2, y2, Y_OFFSET, this.yaw, this.figure);
    }
}
