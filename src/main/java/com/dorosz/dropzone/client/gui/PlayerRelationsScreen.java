package com.dorosz.dropzone.client.gui;

import static com.dorosz.dropzone.client.gui.GuiTheme.drawPanelBorder;

import java.util.List;

import com.dorosz.dropzone.entity.CombatDuty;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.EditPlayerRelationsPayload;
import com.dorosz.dropzone.network.PlayerRelationsSink;
import com.dorosz.dropzone.network.RequestPlayerRelationsPayload;
import com.dorosz.dropzone.network.SetCombatDutyPayload;
import com.dorosz.dropzone.social.PlayerRelations;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PlayerRelationsScreen extends DialogScreen {
    private static final int PANEL_WIDTH = 280;
    private static final int PANEL_PADDING = 14;
    private static final int TITLE_HEIGHT = 20;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int SECTION_HEIGHT = 12;
    private static final int PREFERRED_BODY_HEIGHT = 150;
    private static final int FOOTER_ROWS = 3;
    private static final int SWITCH_ROWS = 3;
    private static final int PANEL_FILL_COLOR = 0xF0101010;

    private final Screen parent;
    private final CompanionEntity companion;
    private CanvasLayout.Panel panel = new CanvasLayout.Panel(0, 0, 0, 0);
    private long lastSeenRevision = -1;
    private String typedName = "";
    private EditBox nameBox;

    public PlayerRelationsScreen(Screen parent, CompanionEntity companion) {
        super(Component.translatable("dropzone.screen.relations.title"));
        this.parent = parent;
        this.companion = companion;
    }

    public static void open(Screen parent, CompanionEntity companion) {
        PacketDistributor.sendToServer(new RequestPlayerRelationsPayload());
        Minecraft.getInstance().setScreen(new PlayerRelationsScreen(parent, companion));
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    @Override
    public void tick() {
        super.tick();
        if (PlayerRelationsSink.revision() != this.lastSeenRevision) {
            this.rebuild();
        }
    }

    private static int listHeight(int entries) {
        return SECTION_HEIGHT + Math.max(1, entries) * ROW_HEIGHT + Math.max(0, Math.max(1, entries) - 1) * ROW_GAP + ROW_GAP;
    }

    private static int contentHeight(PlayerRelations.Snapshot snapshot) {
        return SWITCH_ROWS * (ROW_HEIGHT + ROW_GAP) + listHeight(snapshot.allies().size()) + listHeight(snapshot.enemies().size()) - ROW_GAP;
    }

    private static int footerHeight() {
        return FOOTER_ROWS * ROW_HEIGHT + (FOOTER_ROWS - 1) * ROW_GAP;
    }

    @Override
    protected void rebuild() {
        boolean nameBoxHadFocus = this.nameBox != null && this.nameBox.isFocused();
        this.resetWidgets();
        this.lastSeenRevision = PlayerRelationsSink.revision();
        PlayerRelations.Snapshot snapshot = PlayerRelationsSink.get();

        int desiredHeight = PANEL_PADDING * 2 + TITLE_HEIGHT + Math.min(PREFERRED_BODY_HEIGHT, contentHeight(snapshot)) + ROW_GAP + footerHeight();
        this.panel = CanvasLayout.dialog(this.width, this.height, PANEL_WIDTH, desiredHeight);

        int x = this.panel.left() + PANEL_PADDING;
        int w = this.panel.width() - PANEL_PADDING * 2;
        int bodyTop = this.panel.top() + PANEL_PADDING + TITLE_HEIGHT;
        int footerTop = this.panel.bottom() - PANEL_PADDING - footerHeight();
        this.layoutBody(x, bodyTop, w, footerTop - ROW_GAP - bodyTop, contentHeight(snapshot));
        int y = bodyTop - this.bodyScrollPixels();

        this.addBodyWidget(new ToggleRow(x, y, w, ROW_HEIGHT, Component.translatable("dropzone.screen.relations.protect_from_owner"),
                snapshot.protectFromOwner(), on -> PacketDistributor.sendToServer(EditPlayerRelationsPayload.setProtectFromOwner(on))));
        y += ROW_HEIGHT + ROW_GAP;
        this.addBodyWidget(new ToggleRow(x, y, w, ROW_HEIGHT, Component.translatable("dropzone.screen.relations.retaliate_against_players"),
                this.companion.isCombatDutyEnabled(CombatDuty.RETALIATE_AGAINST_PLAYERS),
                on -> this.setCombatDuty(CombatDuty.RETALIATE_AGAINST_PLAYERS, on)));
        y += ROW_HEIGHT + ROW_GAP;
        this.addBodyWidget(new ToggleRow(x, y, w, ROW_HEIGHT, Component.translatable("dropzone.screen.relations.assist_strangers"),
                this.companion.isCombatDutyEnabled(CombatDuty.ASSIST_STRANGERS),
                on -> this.setCombatDuty(CombatDuty.ASSIST_STRANGERS, on)));
        y += ROW_HEIGHT + ROW_GAP;
        y = this.addList(x, y, w, "dropzone.screen.relations.allies", snapshot.allies());
        this.addList(x, y, w, "dropzone.screen.relations.enemies", snapshot.enemies());

        this.nameBox = new EditBox(this.font, x, footerTop, w, ROW_HEIGHT, Component.translatable("dropzone.screen.relations.name_label"));
        this.nameBox.setMaxLength(PlayerRelations.MAX_NAME_LENGTH);
        this.nameBox.setValue(this.typedName);
        this.nameBox.setHint(Component.translatable("dropzone.screen.relations.name_hint"));
        this.nameBox.setResponder(value -> this.typedName = value);
        this.addRenderableWidget(this.nameBox);
        if (nameBoxHadFocus) {
            this.setFocused(this.nameBox);
        }

        int addRowTop = footerTop + ROW_HEIGHT + ROW_GAP;
        int halfWidth = (w - ROW_GAP) / 2;
        this.addRenderableWidget(Button.builder(Component.translatable("dropzone.screen.relations.add_ally"), b -> this.addTyped(PlayerRelations.Kind.ALLY))
                .bounds(x, addRowTop, halfWidth, ROW_HEIGHT).build());
        this.addRenderableWidget(Button.builder(Component.translatable("dropzone.screen.relations.add_enemy"), b -> this.addTyped(PlayerRelations.Kind.ENEMY))
                .bounds(x + halfWidth + ROW_GAP, addRowTop, w - halfWidth - ROW_GAP, ROW_HEIGHT).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(x, addRowTop + ROW_HEIGHT + ROW_GAP, w, ROW_HEIGHT).build());
    }

    private int addList(int x, int y, int w, String titleKey, List<PlayerRelations.Entry> entries) {
        this.addBodyWidget(new SectionLabel(x, y, w, Component.translatable(titleKey)));
        y += SECTION_HEIGHT;
        if (entries.isEmpty()) {
            this.addBodyWidget(new InfoRow(x, y, w, ROW_HEIGHT, Component.translatable("dropzone.screen.relations.none"), Component.empty(), 0xB3FFFFFF));
            return y + ROW_HEIGHT + ROW_GAP;
        }
        for (PlayerRelations.Entry entry : entries) {
            this.addBodyWidget(new FieldRow(x, y, w, ROW_HEIGHT, Component.literal(entry.name()),
                    Component.translatable("dropzone.screen.relations.remove"),
                    () -> PacketDistributor.sendToServer(EditPlayerRelationsPayload.remove(entry.id()))));
            y += ROW_HEIGHT + ROW_GAP;
        }
        return y;
    }

    private void setCombatDuty(CombatDuty duty, boolean enabled) {
        this.companion.setCombatDutyEnabled(duty, enabled);
        PacketDistributor.sendToServer(new SetCombatDutyPayload(this.companion.getId(), duty, enabled));
        this.rebuild();
    }

    private void addTyped(PlayerRelations.Kind kind) {
        String name = this.typedName.trim();
        if (name.isEmpty()) {
            return;
        }
        PacketDistributor.sendToServer(EditPlayerRelationsPayload.add(kind, name));
        this.typedName = "";
        this.nameBox.setValue("");
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.fill(this.panel.left(), this.panel.top(), this.panel.right(), this.panel.bottom(), PANEL_FILL_COLOR);
        drawPanelBorder(guiGraphics, this.panel.left(), this.panel.top(), this.panel.right(), this.panel.bottom());
        guiGraphics.drawCenteredString(this.font, this.title, this.panel.left() + this.panel.width() / 2, this.panel.top() + PANEL_PADDING, 0xFFFFFFFF);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderBody(guiGraphics, mouseX, mouseY, partialTick);
    }
}
