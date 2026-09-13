package com.dorosz.dropzone.client.gui;

import static com.dorosz.dropzone.client.gui.GuiTheme.drawPanelBorder;

import java.util.List;
import java.util.UUID;

import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.network.CompanionListPayload;
import com.dorosz.dropzone.network.CompanionListSink;
import com.dorosz.dropzone.network.RequestCompanionListPayload;
import com.dorosz.dropzone.network.SendCompanionHomePayload;
import com.dorosz.dropzone.network.SetFormationSlotPayload;
import com.dorosz.dropzone.network.SummonCompanionPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

public class CompanionListScreen extends Screen {
    private enum View { MAIN, PICKER, FORMATION }

    private static final int PANEL_WIDTH = 260;
    private static final int PANEL_PADDING = 14;
    private static final int TITLE_HEIGHT = 20;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int INFO_HEIGHT = 14;
    private static final int ICON_SIZE = ROW_HEIGHT;
    private static final int ICON_GUTTER = ICON_SIZE + 8;
    private static final int PANEL_FILL_COLOR = 0xF0101010;
    private static final int FORMATION_REFRESH_INTERVAL_TICKS = 20;

    private long lastSeenRevision = -1;
    private UUID selectedId;
    private View view = View.MAIN;
    private View pickerReturnView = View.MAIN;
    private int ticksSinceRefreshRequest;

    protected CompanionListScreen() {
        super(Component.translatable("dropzone.screen.companion_list.title"));
    }

    public static void open() {
        PacketDistributor.sendToServer(new RequestCompanionListPayload());
        Minecraft.getInstance().setScreen(new CompanionListScreen());
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    @Override
    public void tick() {
        super.tick();
        if (CompanionListSink.revision() != this.lastSeenRevision) {
            this.rebuild();
        }
        if (this.view == View.FORMATION && ++this.ticksSinceRefreshRequest >= FORMATION_REFRESH_INTERVAL_TICKS) {
            this.ticksSinceRefreshRequest = 0;
            PacketDistributor.sendToServer(new RequestCompanionListPayload());
        }
    }

    private List<CompanionListPayload.Entry> entries() {
        return CompanionListSink.get();
    }

    private int selectedIndex(List<CompanionListPayload.Entry> entries) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).companionId().equals(this.selectedId)) {
                return i;
            }
        }
        return 0;
    }

    private int panelLeft() {
        return (this.width - PANEL_WIDTH) / 2;
    }

    private int panelTop() {
        return Math.max(24, (this.height - this.panelHeight()) / 2);
    }

    private int panelHeight() {
        List<CompanionListPayload.Entry> entries = this.entries();
        int contentHeight;
        if (entries.isEmpty()) {
            contentHeight = ROW_HEIGHT;
        } else if (this.view == View.PICKER) {
            int rows = entries.size() + 1;
            contentHeight = rows * ROW_HEIGHT + (rows - 1) * ROW_GAP;
        } else if (this.view == View.FORMATION) {
            contentHeight = ROW_HEIGHT + ROW_GAP + INFO_HEIGHT + ROW_GAP + FormationGridWidget.SIZE + ROW_GAP + ROW_HEIGHT;
        } else {
            contentHeight = ROW_HEIGHT + ROW_GAP + INFO_HEIGHT + ROW_GAP + ROW_HEIGHT + ROW_GAP + ROW_HEIGHT + ROW_GAP + ROW_HEIGHT;
        }
        return PANEL_PADDING * 2 + TITLE_HEIGHT + contentHeight;
    }

    private void showView(View next) {
        this.view = next;
        this.ticksSinceRefreshRequest = 0;
        this.rebuild();
    }

    private void assign(int col, int row) {
        if (this.selectedId != null) {
            PacketDistributor.sendToServer(new SetFormationSlotPayload(this.selectedId, col, row));
        }
    }

    private void rebuild() {
        this.clearWidgets();
        this.lastSeenRevision = CompanionListSink.revision();

        List<CompanionListPayload.Entry> entries = this.entries();
        int x = this.panelLeft() + PANEL_PADDING;
        int w = PANEL_WIDTH - PANEL_PADDING * 2;
        int y = this.panelTop() + PANEL_PADDING + TITLE_HEIGHT;

        if (entries.isEmpty()) {
            this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                    .bounds(x, y, w, ROW_HEIGHT).build());
            return;
        }
        CompanionListPayload.Entry selected = entries.get(this.selectedIndex(entries));
        this.selectedId = selected.companionId();

        if (this.view == View.PICKER) {
            for (CompanionListPayload.Entry entry : entries) {
                boolean current = entry.companionId().equals(this.selectedId);
                this.addRenderableWidget(new DropdownOptionRow(x + ICON_GUTTER, y, w - ICON_GUTTER, ROW_HEIGHT,
                        Component.literal(entry.name()), current, () -> {
                    this.selectedId = entry.companionId();
                    this.showView(this.pickerReturnView);
                }));
                y += ROW_HEIGHT + ROW_GAP;
            }
            this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> this.showView(this.pickerReturnView))
                    .bounds(x, y, w, ROW_HEIGHT).build());
            return;
        }

        this.addRenderableWidget(new FieldRow(x + ICON_GUTTER, y, w - ICON_GUTTER, ROW_HEIGHT, Component.translatable("dropzone.screen.companion_list.companion_label"),
                Component.literal(selected.name()), () -> {
            this.pickerReturnView = this.view;
            this.showView(View.PICKER);
        }));
        y += ROW_HEIGHT + ROW_GAP + INFO_HEIGHT + ROW_GAP;

        int gap = 6;
        if (this.view == View.FORMATION) {
            int gridX = this.panelLeft() + (PANEL_WIDTH - FormationGridWidget.SIZE) / 2;
            this.addRenderableWidget(new FormationGridWidget(gridX, y, this::entries, () -> this.selectedId, this::assign));
            y += FormationGridWidget.SIZE + ROW_GAP;

            Button auto = Button.builder(Component.translatable("dropzone.screen.companion_list.formation_auto"), b -> this.assign(0, 0))
                    .bounds(x, y, (w - gap) / 2, ROW_HEIGHT).build();
            auto.active = selected.manualSlot();
            this.addRenderableWidget(auto);
            this.addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> this.showView(View.MAIN))
                    .bounds(x + (w - gap) / 2 + gap, y, (w - gap) / 2, ROW_HEIGHT).build());
            return;
        }

        this.addRenderableWidget(Button.builder(Component.translatable("dropzone.screen.companion_list.summon"), b -> this.summon(selected))
                .bounds(x, y, (w - gap) / 2, ROW_HEIGHT).build());
        this.addRenderableWidget(Button.builder(Component.translatable("dropzone.screen.companion_list.home"), b -> this.sendHome(selected))
                .bounds(x + (w - gap) / 2 + gap, y, (w - gap) / 2, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.translatable("dropzone.screen.companion_list.formation"), b -> this.showView(View.FORMATION))
                .bounds(x, y, w, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(x, y, w, ROW_HEIGHT).build());
    }

    private void summon(CompanionListPayload.Entry entry) {
        PacketDistributor.sendToServer(new SummonCompanionPayload(entry.companionId()));
    }

    private void sendHome(CompanionListPayload.Entry entry) {
        PacketDistributor.sendToServer(new SendCompanionHomePayload(entry.companionId()));
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int left = this.panelLeft();
        int top = this.panelTop();
        int right = left + PANEL_WIDTH;
        int bottom = top + this.panelHeight();
        guiGraphics.fill(left, top, right, bottom, PANEL_FILL_COLOR);
        drawPanelBorder(guiGraphics, left, top, right, bottom);
        Component heading = switch (this.view) {
            case PICKER -> Component.translatable("dropzone.screen.companion_list.picker_heading");
            case FORMATION -> Component.translatable("dropzone.screen.companion_list.formation_heading");
            case MAIN -> this.title;
        };
        guiGraphics.drawCenteredString(this.font, heading, left + PANEL_WIDTH / 2, top + PANEL_PADDING, 0xFFFFFFFF);

        List<CompanionListPayload.Entry> entries = this.entries();
        int contentTop = top + PANEL_PADDING + TITLE_HEIGHT;
        if (entries.isEmpty()) {
            guiGraphics.drawCenteredString(this.font, Component.translatable("dropzone.screen.companion_list.empty"),
                    left + PANEL_WIDTH / 2, contentTop + 6, 0xFFAAAAAA);
        } else if (this.view == View.PICKER) {
            int rowY = contentTop;
            for (CompanionListPayload.Entry entry : entries) {
                ResourceLocation rowTexture = SkinLibrary.textureFor(entry.skinId(), entry.skinUrl());
                PlayerFaceRenderer.draw(guiGraphics, rowTexture, left + PANEL_PADDING, rowY, ICON_SIZE);
                rowY += ROW_HEIGHT + ROW_GAP;
            }
        } else {
            CompanionListPayload.Entry selected = entries.get(this.selectedIndex(entries));
            ResourceLocation texture = SkinLibrary.textureFor(selected.skinId(), selected.skinUrl());
            PlayerFaceRenderer.draw(guiGraphics, texture, left + PANEL_PADDING, contentTop, ICON_SIZE);

            int textY = contentTop + ROW_HEIGHT + ROW_GAP + (INFO_HEIGHT - this.font.lineHeight) / 2;
            Component info = this.view == View.FORMATION
                    ? Component.translatable(selected.following()
                            ? "dropzone.screen.companion_list.formation_following"
                            : "dropzone.screen.companion_list.formation_not_following")
                    : Component.translatable("dropzone.screen.companion_list.location", dimensionLabel(selected.dimensionId()),
                            selected.position().getX(), selected.position().getY(), selected.position().getZ());
            guiGraphics.drawCenteredString(this.font, info, left + PANEL_WIDTH / 2, textY, 0xFFAAAAAA);
        }

        for (Renderable renderable : this.renderables) {
            renderable.render(guiGraphics, mouseX, mouseY, partialTick);
        }
    }

    private static Component dimensionLabel(String dimensionId) {
        return switch (dimensionId) {
            case "minecraft:overworld" -> Component.translatable("dropzone.dimension.overworld");
            case "minecraft:the_nether" -> Component.translatable("dropzone.dimension.nether");
            case "minecraft:the_end" -> Component.translatable("dropzone.dimension.end");
            default -> Component.literal(dimensionId);
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
