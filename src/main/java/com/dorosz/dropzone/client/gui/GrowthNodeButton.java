package com.dorosz.dropzone.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class GrowthNodeButton extends AbstractWidget {
    static final int WAITING_COLOR = 0xFFF2C94C;
    static final int IDLE_FILL = 0xFF1E1E1E;
    static final int IDLE_BORDER = 0xFF4A4A4A;
    static final int MUTED_FILL = 0xFF151515;
    static final int MUTED_BORDER = 0xFF3A3A3A;
    private static final int ICON_SIZE = 16;
    private static final int OVERLAY_Z = 200;

    enum Look {
        PICKED,
        OPEN,
        IDLE,
        OUT,
        INACTIVE,
        SECRET
    }

    private final ItemStack icon;
    private final Look look;
    private final boolean selected;
    private final boolean clickable;
    private final Runnable onClick;

    GrowthNodeButton(int x, int y, int size, ItemStack icon, Look look, boolean selected, boolean clickable, Component name, Component status, Runnable onClick) {
        super(x, y, size, size, name);
        this.icon = icon;
        this.look = look;
        this.selected = selected;
        this.clickable = clickable;
        this.onClick = onClick;
        this.setTooltip(Tooltip.create(Component.empty().append(name).append("\n").append(status.copy().withStyle(ChatFormatting.GRAY))));
    }

    static int mix(int from, int to, float amount) {
        int a = (int) (((from >>> 24) & 0xFF) * (1.0F - amount) + ((to >>> 24) & 0xFF) * amount);
        int r = (int) (((from >>> 16) & 0xFF) * (1.0F - amount) + ((to >>> 16) & 0xFF) * amount);
        int g = (int) (((from >>> 8) & 0xFF) * (1.0F - amount) + ((to >>> 8) & 0xFF) * amount);
        int b = (int) ((from & 0xFF) * (1.0F - amount) + (to & 0xFF) * amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static int borderFor(Look look) {
        return switch (look) {
            case PICKED -> GuiTheme.ACCENT_COLOR();
            case OPEN -> WAITING_COLOR;
            case IDLE -> IDLE_BORDER;
            case OUT, INACTIVE, SECRET -> MUTED_BORDER;
        };
    }

    static int fillFor(Look look) {
        return switch (look) {
            case PICKED -> mix(IDLE_FILL, GuiTheme.ACCENT_COLOR(), 0.22F);
            case OPEN -> mix(IDLE_FILL, WAITING_COLOR, 0.2F);
            case IDLE -> IDLE_FILL;
            case OUT, INACTIVE, SECRET -> MUTED_FILL;
        };
    }

    static boolean dashed(Look look) {
        return look == Look.INACTIVE || look == Look.SECRET;
    }

    static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color, boolean dashed) {
        if (!dashed) {
            GuiTheme.drawPanelBorder(g, x, y, x + w, y + h, color);
            return;
        }
        for (int offset = 0; offset < w; offset += 4) {
            int end = Math.min(offset + 2, w);
            g.fill(x + offset, y, x + end, y + 1, color);
            g.fill(x + offset, y + h - 1, x + end, y + h, color);
        }
        for (int offset = 0; offset < h; offset += 4) {
            int end = Math.min(offset + 2, h);
            g.fill(x, y + offset, x + 1, y + end, color);
            g.fill(x + w - 1, y + offset, x + w, y + end, color);
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = this.getX();
        int y = this.getY();
        int size = this.width;
        int fill = fillFor(this.look);
        int border = borderFor(this.look);
        if (this.clickable && this.isHovered) {
            border = mix(border, 0xFFFFFFFF, 0.55F);
        }
        g.fill(x, y, x + size, y + size, fill);
        drawBorder(g, x, y, size, size, border, dashed(this.look));
        if (this.selected) {
            GuiTheme.drawPanelBorder(g, x - 1, y - 1, x + size + 1, y + size + 1, 0xFFFFFFFF);
        }

        int iconX = x + (size - ICON_SIZE) / 2;
        int iconY = y + (size - ICON_SIZE) / 2;
        Font font = Minecraft.getInstance().font;
        if (this.look == Look.SECRET) {
            g.drawCenteredString(font, "?", x + size / 2, y + (size - font.lineHeight) / 2 + 1, 0xFF6B6B6B);
            return;
        }
        if (!this.icon.isEmpty()) {
            g.renderItem(this.icon, iconX, iconY);
        }
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, OVERLAY_Z);
        int dim = switch (this.look) {
            case IDLE -> 0x66;
            case OUT -> 0xA8;
            case INACTIVE -> 0xC0;
            default -> 0;
        };
        if (dim > 0) {
            g.fill(iconX, iconY, iconX + ICON_SIZE, iconY + ICON_SIZE, (dim << 24) | (fill & 0x00FFFFFF));
        }
        if (this.look == Look.OUT) {
            drawStrike(g, x, y, size);
        }
        if (this.look == Look.PICKED) {
            drawCheck(g, x + size - 5, y + size - 4);
        }
        g.pose().popPose();
    }

    private static void drawStrike(GuiGraphics g, int x, int y, int size) {
        int span = size - 6;
        for (int step = 0; step < span; step++) {
            int px = x + 3 + step;
            int py = y + size - 4 - step;
            g.fill(px, py, px + 2, py + 1, 0xFF8A8A8A);
        }
    }

    private static void drawCheck(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 8, y + 7, 0xE0101010);
        int color = GuiTheme.ACCENT_COLOR();
        int[][] pixels = {{0, 3}, {1, 4}, {2, 5}, {3, 4}, {4, 3}, {5, 2}, {6, 1}, {7, 0}};
        for (int[] pixel : pixels) {
            g.fill(x + pixel[0], y + pixel[1], x + pixel[0] + 1, y + pixel[1] + 2, color);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !this.clickable || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        this.playDownSound(Minecraft.getInstance().getSoundManager());
        this.onClick.run();
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
    }
}
