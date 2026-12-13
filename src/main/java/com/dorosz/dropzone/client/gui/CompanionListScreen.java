package com.dorosz.dropzone.client.gui;

import static com.dorosz.dropzone.client.gui.GuiTheme.drawPanelBorder;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;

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
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

public class CompanionListScreen extends DialogScreen {
    private enum View { MAIN, PICKER, FORMATION }

    private static final int PANEL_WIDTH = 260;
    private static final int PANEL_PADDING = 14;
    private static final int TITLE_HEIGHT = 20;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int INFO_MIN_HEIGHT = 14;
    private static final int INFO_VERTICAL_PADDING = 5;
    private static final int ICON_SIZE = ROW_HEIGHT;
    private static final int ICON_GUTTER = ICON_SIZE + 8;
    private static final int PANEL_FILL_COLOR = 0xF0101010;
    private static final int FORMATION_REFRESH_INTERVAL_TICKS = 20;

    private long lastSeenRevision = -1;
    private UUID selectedId;
    private View view = View.MAIN;
    private View pickerReturnView = View.MAIN;
    private int ticksSinceRefreshRequest;
    private boolean selectedLoadedOnClient;
    private CanvasLayout.Panel panel = new CanvasLayout.Panel(0, 0, 0, 0);
    private List<FormattedCharSequence> infoLines = List.of();
    private int infoHeight = INFO_MIN_HEIGHT;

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
        if (this.view == View.MAIN && this.selectedId != null && loadedOnClient(this.selectedId) != this.selectedLoadedOnClient) {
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

    private int innerWidth() {
        return CanvasLayout.dialogWidth(this.width, PANEL_WIDTH) - PANEL_PADDING * 2;
    }

    private Component infoText(CompanionListPayload.Entry selected) {
        if (this.view == View.FORMATION) {
            return Component.translatable(selected.following()
                    ? "dropzone.screen.companion_list.formation_following"
                    : "dropzone.screen.companion_list.formation_not_following");
        }
        return Component.translatable("dropzone.screen.companion_list.location", dimensionLabel(selected.dimensionId()),
                selected.position().getX(), selected.position().getY(), selected.position().getZ());
    }

    private void measureInfo(List<CompanionListPayload.Entry> entries) {
        if (entries.isEmpty() || this.view == View.PICKER) {
            this.infoLines = List.of();
            this.infoHeight = INFO_MIN_HEIGHT;
            return;
        }
        CompanionListPayload.Entry selected = entries.get(this.selectedIndex(entries));
        this.infoLines = this.font.split(this.infoText(selected), this.innerWidth());
        this.infoHeight = Math.max(INFO_MIN_HEIGHT, this.infoLines.size() * this.font.lineHeight + INFO_VERTICAL_PADDING);
    }

    private int bodyContentHeight(List<CompanionListPayload.Entry> entries) {
        if (entries.isEmpty()) {
            return ROW_HEIGHT;
        }
        if (this.view == View.PICKER) {
            return entries.size() * ROW_HEIGHT + (entries.size() - 1) * ROW_GAP;
        }
        int selectorAndInfo = ROW_HEIGHT + ROW_GAP + this.infoHeight + ROW_GAP;
        if (this.view == View.FORMATION) {
            return selectorAndInfo + FormationGridWidget.SIZE;
        }
        return selectorAndInfo + 3 * ROW_HEIGHT + 2 * ROW_GAP;
    }

    private void showView(View next) {
        this.view = next;
        this.ticksSinceRefreshRequest = 0;
        this.resetBodyScroll();
        this.rebuild();
    }

    private void assign(int col, int row) {
        if (this.selectedId != null) {
            PacketDistributor.sendToServer(new SetFormationSlotPayload(this.selectedId, col, row));
        }
    }

    @Override
    protected void rebuild() {
        this.resetWidgets();
        this.lastSeenRevision = CompanionListSink.revision();

        List<CompanionListPayload.Entry> entries = this.entries();
        this.measureInfo(entries);
        int bodyContent = this.bodyContentHeight(entries);
        int desiredHeight = PANEL_PADDING * 2 + TITLE_HEIGHT + bodyContent + ROW_GAP + ROW_HEIGHT;
        this.panel = CanvasLayout.dialog(this.width, this.height, PANEL_WIDTH, desiredHeight);

        int x = this.panel.left() + PANEL_PADDING;
        int w = this.panel.width() - PANEL_PADDING * 2;
        int bodyTop = this.panel.top() + PANEL_PADDING + TITLE_HEIGHT;
        int footerY = this.panel.bottom() - PANEL_PADDING - ROW_HEIGHT;
        this.layoutBody(x, bodyTop, w, footerY - ROW_GAP - bodyTop, bodyContent);
        int y = bodyTop - this.bodyScrollPixels();

        if (entries.isEmpty()) {
            this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                    .bounds(x, footerY, w, ROW_HEIGHT).build());
            return;
        }
        CompanionListPayload.Entry selected = entries.get(this.selectedIndex(entries));
        this.selectedId = selected.companionId();

        if (this.view == View.PICKER) {
            for (CompanionListPayload.Entry entry : entries) {
                boolean current = entry.companionId().equals(this.selectedId);
                this.addBodyWidget(new DropdownOptionRow(x + ICON_GUTTER, y, w - ICON_GUTTER, ROW_HEIGHT,
                        Component.literal(entry.name()), current, () -> {
                    this.selectedId = entry.companionId();
                    this.showView(this.pickerReturnView);
                }));
                y += ROW_HEIGHT + ROW_GAP;
            }
            this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> this.showView(this.pickerReturnView))
                    .bounds(x, footerY, w, ROW_HEIGHT).build());
            return;
        }

        this.addBodyWidget(new FieldRow(x + ICON_GUTTER, y, w - ICON_GUTTER, ROW_HEIGHT, Component.translatable("dropzone.screen.companion_list.companion_label"),
                Component.literal(selected.name()), () -> {
            this.pickerReturnView = this.view;
            this.showView(View.PICKER);
        }));
        y += ROW_HEIGHT + ROW_GAP + this.infoHeight + ROW_GAP;

        int gap = 6;
        if (this.view == View.FORMATION) {
            int gridX = this.panel.left() + (this.panel.width() - FormationGridWidget.SIZE) / 2;
            this.addBodyWidget(new FormationGridWidget(gridX, y, this::entries, () -> this.selectedId, this::assign));

            Button auto = Button.builder(Component.translatable("dropzone.screen.companion_list.formation_auto"), b -> this.assign(0, 0))
                    .bounds(x, footerY, (w - gap) / 2, ROW_HEIGHT).build();
            auto.active = selected.manualSlot();
            this.addRenderableWidget(auto);
            this.addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> this.showView(View.MAIN))
                    .bounds(x + (w - gap) / 2 + gap, footerY, (w - gap) / 2, ROW_HEIGHT).build());
            return;
        }

        this.addBodyWidget(Button.builder(Component.translatable("dropzone.screen.companion_list.summon"), b -> this.summon(selected))
                .bounds(x, y, (w - gap) / 2, ROW_HEIGHT).build());
        this.addBodyWidget(Button.builder(Component.translatable("dropzone.screen.companion_list.home"), b -> this.sendHome(selected))
                .bounds(x + (w - gap) / 2 + gap, y, (w - gap) / 2, ROW_HEIGHT).build());
        y += ROW_HEIGHT + ROW_GAP;

        boolean loadedHere = loadedOnClient(selected.companionId());
        this.selectedLoadedOnClient = loadedHere;
        this.addBodyWidget(this.optionsButton(x, y, (w - gap) / 2, "dropzone.screen.tab.behavior", selected, CompanionScreen.Tab.BEHAVIOR, loadedHere));
        this.addBodyWidget(this.optionsButton(
                x + (w - gap) / 2 + gap, y, (w - gap) / 2, "dropzone.screen.tab.work", selected, CompanionScreen.Tab.WORK, loadedHere
        ));
        y += ROW_HEIGHT + ROW_GAP;

        this.addBodyWidget(Button.builder(Component.translatable("dropzone.screen.companion_list.formation"), b -> this.showView(View.FORMATION))
                .bounds(x, y, w, ROW_HEIGHT).build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(x, footerY, w, ROW_HEIGHT).build());
    }

    @Nullable
    private static CompanionEntity findOnClient(UUID companionId) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof CompanionEntity companion && companion.isAlive() && companion.getUUID().equals(companionId)) {
                return companion;
            }
        }
        return null;
    }

    private static boolean loadedOnClient(UUID companionId) {
        return findOnClient(companionId) != null;
    }

    private Button optionsButton(int x, int y, int width, String labelKey, CompanionListPayload.Entry entry, CompanionScreen.Tab tab, boolean loadedHere) {
        Button button = Button.builder(Component.translatable(labelKey), b -> this.openOptions(entry, tab))
                .bounds(x, y, width, ROW_HEIGHT).build();
        button.active = loadedHere;
        if (!loadedHere) {
            button.setTooltip(Tooltip.create(Component.translatable("dropzone.screen.companion_list.options_too_far")));
        }
        return button;
    }

    private void openOptions(CompanionListPayload.Entry entry, CompanionScreen.Tab tab) {
        CompanionEntity companion = findOnClient(entry.companionId());
        if (companion != null) {
            CompanionScreen.open(companion, tab);
        }
    }

    private void summon(CompanionListPayload.Entry entry) {
        PacketDistributor.sendToServer(new SummonCompanionPayload(entry.companionId()));
    }

    private void sendHome(CompanionListPayload.Entry entry) {
        PacketDistributor.sendToServer(new SendCompanionHomePayload(entry.companionId()));
    }

    @Override
    protected void renderBodyDecorations(GuiGraphics guiGraphics) {
        List<CompanionListPayload.Entry> entries = this.entries();
        int top = this.bodyTop() - this.bodyScrollPixels();
        int left = this.panel.left() + PANEL_PADDING;
        int centerX = this.panel.left() + this.panel.width() / 2;
        if (entries.isEmpty()) {
            GuiText.drawCentered(guiGraphics, this.font, Component.translatable("dropzone.screen.companion_list.empty"),
                    centerX, top + (ROW_HEIGHT - this.font.lineHeight) / 2, this.innerWidth(), 0xFFAAAAAA);
            return;
        }
        if (this.view == View.PICKER) {
            int rowY = top;
            for (CompanionListPayload.Entry entry : entries) {
                ResourceLocation rowTexture = SkinLibrary.textureFor(entry.skinId(), entry.skinUrl());
                PlayerFaceRenderer.draw(guiGraphics, rowTexture, left, rowY, ICON_SIZE);
                rowY += ROW_HEIGHT + ROW_GAP;
            }
            return;
        }
        CompanionListPayload.Entry selected = entries.get(this.selectedIndex(entries));
        ResourceLocation texture = SkinLibrary.textureFor(selected.skinId(), selected.skinUrl());
        PlayerFaceRenderer.draw(guiGraphics, texture, left, top, ICON_SIZE);

        int textY = top + ROW_HEIGHT + ROW_GAP + (this.infoHeight - this.infoLines.size() * this.font.lineHeight) / 2;
        for (FormattedCharSequence line : this.infoLines) {
            guiGraphics.drawCenteredString(this.font, line, centerX, textY, 0xFFAAAAAA);
            textY += this.font.lineHeight;
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fill(this.panel.left(), this.panel.top(), this.panel.right(), this.panel.bottom(), PANEL_FILL_COLOR);
        drawPanelBorder(guiGraphics, this.panel.left(), this.panel.top(), this.panel.right(), this.panel.bottom());
        Component heading = switch (this.view) {
            case PICKER -> Component.translatable("dropzone.screen.companion_list.picker_heading");
            case FORMATION -> Component.translatable("dropzone.screen.companion_list.formation_heading");
            case MAIN -> this.title;
        };
        GuiText.drawCentered(guiGraphics, this.font, heading, this.panel.left() + this.panel.width() / 2, this.panel.top() + PANEL_PADDING,
                this.innerWidth(), 0xFFFFFFFF);

        this.renderBody(guiGraphics, mouseX, mouseY, partialTick);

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
