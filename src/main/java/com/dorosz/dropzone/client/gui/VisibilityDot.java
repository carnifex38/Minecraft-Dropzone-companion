package com.dorosz.dropzone.client.gui;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class VisibilityDot extends AbstractWidget {
    private static final int BORDER_COLOR = 0xFF000000;
    private static final int SHOWN_COLOR = 0xFFFFFFFF;
    private static final int HIDDEN_COLOR = 0xFF3F3F3F;

    private final Tooltip hiddenTooltip;
    private final Tooltip shownTooltip;
    private final BooleanSupplier isHidden;
    private final Consumer<Boolean> onToggle;

    public VisibilityDot(
            int x, int y, int size, Component narrationName, String hiddenTooltipKey, String shownTooltipKey,
            BooleanSupplier isHidden, Consumer<Boolean> onToggle
    ) {
        super(x, y, size, size, narrationName);
        this.hiddenTooltip = Tooltip.create(Component.translatable(hiddenTooltipKey, narrationName));
        this.shownTooltip = Tooltip.create(Component.translatable(shownTooltipKey, narrationName));
        this.isHidden = isHidden;
        this.onToggle = onToggle;
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        boolean hidden = this.isHidden.getAsBoolean();

        this.setTooltip(hidden ? this.hiddenTooltip : this.shownTooltip);
        guiGraphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, BORDER_COLOR);
        guiGraphics.fill(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + this.height - 1, hidden ? HIDDEN_COLOR : SHOWN_COLOR);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.active && this.visible && button == 0 && this.isMouseOver(mouseX, mouseY)) {
            this.onToggle.accept(!this.isHidden.getAsBoolean());
            return true;
        }
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
