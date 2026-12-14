package com.dorosz.dropzone.client.gui;

import java.util.function.Supplier;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionListPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class CompanionPreviewWidget extends AbstractWidget {
    private static final int BACKDROP_FILL = 0x66000000;

    private final CompanionPreviewFigure figure;
    private final Supplier<CompanionEntity> loaded;
    private final Supplier<CompanionListPayload.Entry> entry;

    CompanionPreviewWidget(int x, int y, int width, int height, CompanionPreviewFigure figure, Supplier<CompanionEntity> loaded,
                           Supplier<CompanionListPayload.Entry> entry) {
        super(x, y, width, height, Component.translatable("dropzone.widget.companion_preview"));
        this.figure = figure;
        this.loaded = loaded;
        this.entry = entry;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int right = this.getX() + this.getWidth();
        int bottom = this.getY() + this.getHeight();
        g.fill(this.getX(), this.getY(), right, bottom, BACKDROP_FILL);
        GuiTheme.drawPanelBorder(g, this.getX(), this.getY(), right, bottom);
        @Nullable CompanionListPayload.Entry shown = this.entry.get();
        if (shown == null) {
            return;
        }
        this.figure.dress(shown, this.loaded.get());
        this.figure.render(g, this.getX() + 1, this.getY() + 1, right - 1, bottom - 1);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return button == 0 && this.isMouseOver(mouseX, mouseY);
    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
        this.figure.turn(dragX);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
