package com.dorosz.dropzone.client.wheel;

import com.mojang.blaze3d.systems.RenderSystem;

import java.util.List;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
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
    private static final int ICON_SIZE = 16;
    private static final int LABEL_MAX_WIDTH = 84;
    private static final int HUB_LABEL_MAX_WIDTH = 52;

    private PartyWheelPainter() {
    }

    public static double outerRadiusFor(int guiHeight) {
        return Math.min(guiHeight * OUTER_RADIUS_OF_GUI_HEIGHT, MAX_OUTER_RADIUS);
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        PartyWheelController wheel = PartyWheelController.get();
        if (!wheel.isOpen()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        double centerX = width / 2.0D;
        double centerY = height / 2.0D;
        PartyWheelGeometry geometry = PartyWheelGeometry.forOuterRadius(outerRadiusFor(height));
        WheelHit hit = geometry.hit(wheel.offset());
        List<PartyMember> party = wheel.party();

        graphics.fill(0, 0, width, height, BACKDROP);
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
            WheelShapes.fillSector(
                    pose, centerX, centerY, ringInner, geometry.outerRadius(),
                    center - 45.0D, center + 45.0D, GAP_PIXELS,
                    hovered ? HOVER_FILL : IDLE_FILL);
        }
        for (int segment = 0; segment < PartyWheelGeometry.HUB_SEGMENT_COUNT; segment++) {
            boolean selectable = PartyTargets.isSelectable(segment, party.size());
            boolean hovered = selectable && hit.region() == WheelHit.Region.HUB && hit.hubSegment() == segment;
            boolean selected = selectable && wheel.target() == segment;
            int fill = !selectable ? UNAVAILABLE_FILL : hovered ? HOVER_FILL : selected ? SELECTED_FILL : IDLE_FILL;
            double center = PartyWheelGeometry.hubSegmentCenterDegrees(segment);
            WheelShapes.fillSector(
                    pose, centerX, centerY, 0.0D, geometry.hubRadius(),
                    center - 45.0D, center + 45.0D, GAP_PIXELS, fill);
        }

        double ringMiddle = (ringInner + geometry.outerRadius()) / 2.0D;
        for (PartyOrder order : PartyOrder.values()) {
            double radians = Math.toRadians(order.centerDegreesClockwiseFromUp());
            int x = (int) Math.round(centerX + ringMiddle * Math.sin(radians));
            int y = (int) Math.round(centerY - ringMiddle * Math.cos(radians));
            graphics.renderItem(iconFor(order), x - ICON_SIZE / 2, y - ICON_SIZE + 2);
            Component label = fit(font, PartyWheelController.orderName(order, wheel.crosshair()), LABEL_MAX_WIDTH);
            graphics.drawCenteredString(font, label, x, y + 5, TEXT);
        }
        double hubMiddle = geometry.hubRadius() * 0.58D;
        for (int segment = 0; segment < PartyWheelGeometry.HUB_SEGMENT_COUNT; segment++) {
            boolean selectable = PartyTargets.isSelectable(segment, party.size());
            double radians = Math.toRadians(PartyWheelGeometry.hubSegmentCenterDegrees(segment));
            int x = (int) Math.round(centerX + hubMiddle * Math.sin(radians));
            int y = (int) Math.round(centerY - hubMiddle * Math.cos(radians));
            Component name = selectable ? wheel.targetName(segment) : Component.literal("-");
            graphics.drawCenteredString(font, fit(font, name, HUB_LABEL_MAX_WIDTH), x, y - font.lineHeight, selectable ? TEXT : TEXT_DIM);
            graphics.drawCenteredString(font, Integer.toString(segment + 1), x, y + 1, TEXT_DIM);
        }

        int cursorX = (int) Math.round(centerX + wheel.offset().dx());
        int cursorY = (int) Math.round(centerY + wheel.offset().dy());
        graphics.fill(cursorX - 3, cursorY - 3, cursorX + 3, cursorY + 3, CURSOR_OUTLINE);
        graphics.fill(cursorX - 2, cursorY - 2, cursorX + 2, cursorY + 2, CURSOR_FILL);

        int top = (int) Math.round(centerY - geometry.outerRadius()) - font.lineHeight - 8;
        graphics.drawCenteredString(
                font, Component.translatable("dropzone.wheel.commanding", wheel.targetName(wheel.target())), (int) centerX, top, TEXT);
        int bottom = (int) Math.round(centerY + geometry.outerRadius()) + 8;
        graphics.drawCenteredString(font, Component.translatable("dropzone.wheel.hint"), (int) centerX, bottom, TEXT_HINT);
        graphics.drawCenteredString(font, Component.translatable("dropzone.wheel.attack_not_sent"), (int) centerX, bottom + font.lineHeight + 2, TEXT_DIM);
    }

    private static ItemStack iconFor(PartyOrder order) {
        return new ItemStack(switch (order) {
            case ATTACK -> Items.IRON_SWORD;
            case FOLLOW -> Items.LEAD;
            case HOLD -> Items.SHIELD;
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
