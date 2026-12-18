package com.dorosz.dropzone.client.wheel;

import com.dorosz.dropzone.client.gui.GuiTheme;
import com.mojang.blaze3d.systems.RenderSystem;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;

public final class PartyWheelPainter {
    private static final double MAX_OUTER_RADIUS = 120.0D;
    private static final double OUTER_RADIUS_OF_GUI_HEIGHT = 0.36D;
    private static final double GAP_PIXELS = 3.0D;
    private static final int BACKDROP = 0x55000000;
    private static final int IDLE_FILL = 0xB0161616;
    private static final int HOVER_FILL = 0xD03BA88A;
    private static final int SELECTED_FILL = 0xA02F7F69;
    private static final int UNAVAILABLE_FILL = 0x70101010;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int TEXT_DIM = 0xFF8C8C8C;
    private static final int TEXT_HINT = 0xFFB3B3B3;
    private static final int CURSOR_OUTLINE = 0xFF000000;
    private static final int CURSOR_FILL = 0xFFFFFFFF;
    private static final int BORDER_HOVERED = 0xFFB8F5DF;
    private static final int BORDER_UNAVAILABLE = 0xFF262626;
    private static final double BORDER_THICKNESS = 1.0D;
    private static final int CARD_PADDING_X = 6;
    private static final int CARD_PADDING_Y = 3;
    private static final int CARD_EDGE_MARGIN = 2;
    private static final int ICON_SIZE = 16;
    private static final int LABEL_MAX_WIDTH = 84;
    private static final int HUB_LABEL_MAX_WIDTH = 52;
    private static final double HEAD_SIZE_OF_HUB_RADIUS = 0.5D;
    private static final int MIN_HEAD_SIZE = 12;
    private static final int MAX_HEAD_SIZE = 24;
    private static final float ICONS_APPEAR_FROM_OPACITY = 0.5F;

    private PartyWheelPainter() {
    }

    public static double outerRadiusFor(int guiHeight) {
        return Math.min(guiHeight * OUTER_RADIUS_OF_GUI_HEIGHT, MAX_OUTER_RADIUS);
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        PartyWheelController wheel = PartyWheelController.get();
        float opacity = wheel.opacity(Util.getMillis());
        if (opacity < WheelFade.MIN_VISIBLE_OPACITY) {
            return;
        }
        float iconOpacity = Mth.clamp((opacity - ICONS_APPEAR_FROM_OPACITY) / (1.0F - ICONS_APPEAR_FROM_OPACITY), 0.0F, 1.0F);
        int text = WheelFade.withOpacity(TEXT, opacity);
        int textDim = WheelFade.withOpacity(TEXT_DIM, opacity);
        int textHint = WheelFade.withOpacity(TEXT_HINT, opacity);
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        double centerX = width / 2.0D;
        double centerY = height / 2.0D;
        PartyWheelGeometry geometry = PartyWheelGeometry.forOuterRadius(outerRadiusFor(height));
        WheelHit hit = geometry.hit(wheel.offset());
        List<PartyMember> party = wheel.party();

        graphics.fill(0, 0, width, height, WheelFade.withOpacity(BACKDROP, opacity));
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f pose = graphics.pose().last().pose();

        double ringInner = geometry.hubRadius() + GAP_PIXELS;
        for (PartyOrder order : PartyOrder.values()) {
            boolean hovered = hit.region() == WheelHit.Region.ORDER && hit.order() == order;
            double center = order.centerDegreesClockwiseFromUp();
            double from = center - PartyOrder.halfSliceDegrees();
            double to = center + PartyOrder.halfSliceDegrees();
            WheelShapes.fillSector(
                    pose, centerX, centerY, ringInner, geometry.outerRadius(), from, to, GAP_PIXELS,
                    WheelFade.withOpacity(hovered ? HOVER_FILL : IDLE_FILL, opacity));
            WheelShapes.strokeSector(
                    pose, centerX, centerY, ringInner, geometry.outerRadius(), from, to, GAP_PIXELS, BORDER_THICKNESS,
                    WheelFade.withOpacity(hovered ? BORDER_HOVERED : GuiTheme.CARD_BORDER, opacity));
        }
        for (int segment = 0; segment < PartyWheelGeometry.HUB_SEGMENT_COUNT; segment++) {
            boolean selectable = PartyTargets.isSelectable(segment, party.size());
            boolean hovered = selectable && hit.region() == WheelHit.Region.HUB && hit.hubSegment() == segment;
            boolean selected = selectable && wheel.target() == segment;
            int fill = !selectable ? UNAVAILABLE_FILL : hovered ? HOVER_FILL : selected ? SELECTED_FILL : IDLE_FILL;
            double center = PartyWheelGeometry.hubSegmentCenterDegrees(segment);
            WheelShapes.fillSector(
                    pose, centerX, centerY, 0.0D, geometry.hubRadius(),
                    center - 45.0D, center + 45.0D, GAP_PIXELS, WheelFade.withOpacity(fill, opacity));
            int border = !selectable ? BORDER_UNAVAILABLE : hovered ? BORDER_HOVERED : selected ? GuiTheme.ACCENT_COLOR() : GuiTheme.CARD_BORDER;
            WheelShapes.strokeSector(
                    pose, centerX, centerY, 0.0D, geometry.hubRadius(),
                    center - 45.0D, center + 45.0D, GAP_PIXELS, BORDER_THICKNESS, WheelFade.withOpacity(border, opacity));
        }

        double ringMiddle = (ringInner + geometry.outerRadius()) / 2.0D;
        for (PartyOrder order : PartyOrder.values()) {
            double radians = Math.toRadians(order.centerDegreesClockwiseFromUp());
            int x = (int) Math.round(centerX + ringMiddle * Math.sin(radians));
            int y = (int) Math.round(centerY - ringMiddle * Math.cos(radians));
            if (iconOpacity > 0.0F) {
                graphics.flush();
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, iconOpacity);
                graphics.renderItem(iconFor(order), x - ICON_SIZE / 2, y - ICON_SIZE + 2);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
            Component label = fit(font, PartyWheelController.orderName(order, wheel.crosshair()), LABEL_MAX_WIDTH);
            graphics.drawCenteredString(font, label, x, y + 5, text);
            if (order == PartyOrder.STANCE) {
                stanceLine(wheel.stanceReadout()).ifPresent(line ->
                        graphics.drawCenteredString(font, fit(font, line, LABEL_MAX_WIDTH), x, y + 5 + font.lineHeight, textHint));
            }
        }
        double hubMiddle = geometry.hubRadius() * 0.58D;
        for (int segment = 0; segment < PartyWheelGeometry.HUB_SEGMENT_COUNT; segment++) {
            boolean selectable = PartyTargets.isSelectable(segment, party.size());
            double radians = Math.toRadians(PartyWheelGeometry.hubSegmentCenterDegrees(segment));
            int x = (int) Math.round(centerX + hubMiddle * Math.sin(radians));
            int y = (int) Math.round(centerY - hubMiddle * Math.cos(radians));
            Optional<ResourceLocation> skin = selectable ? wheel.skinOf(segment) : Optional.empty();
            if (skin.isPresent()) {
                int headSize = headSizeFor(geometry);
                int headLeft = x - headSize / 2;
                int headTop = y - headSize / 2;
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, opacity);
                PlayerFaceRenderer.draw(graphics, skin.get(), headLeft, headTop, headSize);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                String number = Integer.toString(segment + 1);
                graphics.drawString(font, number, headLeft + headSize - font.width(number), headTop + headSize - font.lineHeight + 1, text, true);
                continue;
            }
            Component name = selectable ? wheel.targetName(segment) : Component.literal("-");
            graphics.drawCenteredString(font, fit(font, name, HUB_LABEL_MAX_WIDTH), x, y - font.lineHeight, selectable ? text : textDim);
            graphics.drawCenteredString(font, Integer.toString(segment + 1), x, y + 1, textDim);
        }

        int cursorX = (int) Math.round(centerX + wheel.offset().dx());
        int cursorY = (int) Math.round(centerY + wheel.offset().dy());
        graphics.fill(cursorX - 3, cursorY - 3, cursorX + 3, cursorY + 3, WheelFade.withOpacity(CURSOR_OUTLINE, opacity));
        graphics.fill(cursorX - 2, cursorY - 2, cursorX + 2, cursorY + 2, WheelFade.withOpacity(CURSOR_FILL, opacity));

        Component commanding = Component.translatable("dropzone.wheel.commanding", wheel.targetName(wheel.target()));
        int top = (int) Math.round(centerY - geometry.outerRadius()) - font.lineHeight - 8;
        drawCard(graphics, width, (int) centerX, top, font.width(commanding), font.lineHeight, opacity);
        graphics.drawCenteredString(font, commanding, (int) centerX, top, WheelFade.withOpacity(GuiTheme.ACCENT_COLOR(), opacity));
    }

    private static void drawCard(GuiGraphics graphics, int screenWidth, int centerX, int textTop, int textWidth, int textHeight, float opacity) {
        int halfWidth = textWidth / 2 + CARD_PADDING_X;
        int left = Math.max(CARD_EDGE_MARGIN, centerX - halfWidth);
        int right = Math.min(screenWidth - CARD_EDGE_MARGIN, centerX + halfWidth + textWidth % 2);
        int topEdge = textTop - CARD_PADDING_Y;
        int bottomEdge = textTop + textHeight + CARD_PADDING_Y;
        graphics.fill(left, topEdge, right, bottomEdge, WheelFade.withOpacity(GuiTheme.CARD_BG, opacity));
        GuiTheme.drawPanelBorder(graphics, left, topEdge, right, bottomEdge, WheelFade.withOpacity(GuiTheme.CARD_BORDER, opacity));
    }

    static int headSizeFor(PartyWheelGeometry geometry) {
        return Math.max(MIN_HEAD_SIZE, Math.min(MAX_HEAD_SIZE, (int) Math.round(geometry.hubRadius() * HEAD_SIZE_OF_HUB_RADIUS)));
    }

    static Optional<Component> stanceLine(StanceReadout readout) {
        return switch (readout.kind()) {
            case NONE -> Optional.empty();
            case MIXED -> Optional.of(Component.translatable("dropzone.wheel.stance_mix"));
            case SHARED -> Optional.of(Component.translatable("dropzone.stance." + readout.stance().name().toLowerCase(Locale.ROOT)));
        };
    }

    private static ItemStack iconFor(PartyOrder order) {
        return new ItemStack(switch (order) {
            case ATTACK -> Items.IRON_SWORD;
            case FOLLOW -> Items.LEAD;
            case HOLD -> Items.SHIELD;
            case MOVE -> Items.IRON_BOOTS;
            case STANCE -> Items.COMPASS;
        });
    }

    private static Component fit(Font font, Component text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        return Component.literal(font.substrByWidth(text, maxWidth - font.width(ellipsis)).getString() + ellipsis);
    }
}
