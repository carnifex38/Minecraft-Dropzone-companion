package com.dorosz.dropzone.client.gui;

import static com.dorosz.dropzone.client.gui.GuiTheme.drawPanel;
import static com.dorosz.dropzone.client.gui.GuiTheme.drawPanelBorder;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.CompanionListPayload;
import com.dorosz.dropzone.network.CompanionListSink;
import com.dorosz.dropzone.network.RequestCompanionListPayload;
import com.dorosz.dropzone.network.SendCompanionHomePayload;
import com.dorosz.dropzone.network.SetFormationSlotPayload;
import com.dorosz.dropzone.network.SummonCompanionPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

import org.lwjgl.glfw.GLFW;

public class CompanionListScreen extends DialogScreen {
    private enum View { MAIN, FORMATION }

    private record ShownFrom(boolean empty, UUID selectedId, String subtitle, boolean manualSlot, boolean awayRecovering) {}

    private static final int PANEL_FILL_COLOR = 0xF0101010;
    private static final int SUBTITLE_COLOR = 0xFFAAAAAA;
    private static final int DONE_MAX_WIDTH = 200;
    private static final int MAX_SUBTITLE_LINES = 2;

    private long lastSeenRevision = -1;
    private UUID selectedId;
    private View view = View.MAIN;
    private final CompanionListRefreshClock refreshClock = new CompanionListRefreshClock();
    private ShownFrom builtFrom;
    private boolean selectedLoadedOnClient;
    @Nullable
    private CompanionEntity previewEntity;
    private CompanionPreviewFigure previewFigure;
    private final CompanionRosterWidget.Scroll rosterScroll = new CompanionRosterWidget.Scroll();
    private CompanionListLayout.Frame frame;
    private CanvasLayout.Panel emptyPanel = new CanvasLayout.Panel(0, 0, 0, 0);
    private List<FormattedCharSequence> subtitleLines = List.of();
    @Nullable
    private Button summonButton;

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
        long revision = CompanionListSink.revision();
        if (revision != this.lastSeenRevision) {
            if (this.shownFrom().equals(this.builtFrom)) {
                this.lastSeenRevision = revision;
            } else {
                this.rebuild();
            }
        }
        if (this.selectedId != null) {
            CompanionEntity nearby = findOnClient(this.selectedId);
            this.previewEntity = nearby;
            if ((nearby != null) != this.selectedLoadedOnClient && this.view == View.MAIN) {
                this.rebuild();
            }
        }
        if (this.refreshClock.tick()) {
            PacketDistributor.sendToServer(new RequestCompanionListPayload());
        }
        this.showSummonCountdown();
    }

    private void showSummonCountdown() {
        CompanionListPayload.Entry selected = this.selectedEntry();
        if (this.summonButton == null || selected == null) {
            return;
        }
        long gameTime = CompanionRosterWidget.clientGameTime();
        boolean ready = selected.ticksUntilSummon(gameTime) <= 0L;
        Component label = CompanionListText.summonLabel(selected, gameTime);
        if (!label.getString().equals(this.summonButton.getMessage().getString())) {
            this.summonButton.setMessage(label);
        }
        if (this.summonButton.active != ready) {
            this.summonButton.active = ready;
            this.summonButton.setTooltip(ready ? null : Tooltip.create(Component.translatable("dropzone.screen.companion_list.summon_locked_hint")));
        }
    }

    private ShownFrom shownFrom() {
        List<CompanionListPayload.Entry> entries = this.entries();
        if (entries.isEmpty()) {
            return new ShownFrom(true, null, "", false, false);
        }
        CompanionListPayload.Entry selected = entries.get(this.selectedIndex(entries));
        return new ShownFrom(false, selected.companionId(), this.subtitleText(selected, entries).getString(), selected.manualSlot(),
                selected.awayRecovering());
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

    @Nullable
    private CompanionListPayload.Entry selectedEntry() {
        List<CompanionListPayload.Entry> entries = this.entries();
        return entries.isEmpty() ? null : entries.get(this.selectedIndex(entries));
    }

    private void select(UUID companionId) {
        if (!companionId.equals(this.selectedId)) {
            this.selectedId = companionId;
            if (this.previewFigure != null) {
                this.previewFigure.reset();
            }
            this.resetBodyScroll();
            this.rebuild();
        }
    }

    private void selectRelative(int step) {
        List<CompanionListPayload.Entry> entries = this.entries();
        if (!entries.isEmpty()) {
            int next = Math.floorMod(this.selectedIndex(entries) + step, entries.size());
            this.select(entries.get(next).companionId());
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        int step = switch (keyCode) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_LEFT -> -1;
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_RIGHT -> 1;
            default -> 0;
        };
        if (step != 0 && !this.entries().isEmpty()) {
            this.selectRelative(step);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void showView(View next) {
        this.view = next;
        this.resetBodyScroll();
        this.rebuild();
    }

    private void assign(int col, int row) {
        if (this.selectedId != null) {
            PacketDistributor.sendToServer(new SetFormationSlotPayload(this.selectedId, col, row));
        }
    }

    private Component subtitleText(CompanionListPayload.Entry selected, List<CompanionListPayload.Entry> entries) {
        if (this.view == View.FORMATION) {
            return Component.translatable(selected.following()
                    ? "dropzone.screen.companion_list.formation_following"
                    : "dropzone.screen.companion_list.formation_not_following");
        }
        return Component.translatable("dropzone.screen.companion_list.following_count", CompanionListText.followingCount(entries), entries.size());
    }

    private CompanionListLayout.Frame measureFrame(CompanionListPayload.Entry selected, List<CompanionListPayload.Entry> entries) {
        boolean formation = this.view == View.FORMATION;
        CompanionListLayout.Frame probe = CompanionListLayout.compute(this.width, this.height, formation, 1);
        List<FormattedCharSequence> wrapped = this.font.split(this.subtitleText(selected, entries), probe.innerWidth());
        this.subtitleLines = wrapped.size() > MAX_SUBTITLE_LINES ? wrapped.subList(0, MAX_SUBTITLE_LINES) : wrapped;
        return this.subtitleLines.size() > 1
                ? CompanionListLayout.compute(this.width, this.height, formation, this.subtitleLines.size())
                : probe;
    }

    @Override
    protected void rebuild() {
        this.resetWidgets();
        this.summonButton = null;
        this.lastSeenRevision = CompanionListSink.revision();
        this.builtFrom = this.shownFrom();

        List<CompanionListPayload.Entry> entries = this.entries();
        if (entries.isEmpty()) {
            this.frame = null;
            this.emptyPanel = CompanionListLayout.emptyPanel(this.width, this.height);
            this.layoutBody(0, 0, 0, 0, 0);
            int doneWidth = Math.min(DONE_MAX_WIDTH, this.emptyPanel.width() - 2 * CompanionListLayout.PADDING);
            this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                    .bounds(this.emptyPanel.left() + (this.emptyPanel.width() - doneWidth) / 2,
                            this.emptyPanel.bottom() - CompanionListLayout.PADDING - CompanionListLayout.BUTTON_HEIGHT,
                            doneWidth, CompanionListLayout.BUTTON_HEIGHT).build());
            return;
        }

        CompanionListPayload.Entry selected = entries.get(this.selectedIndex(entries));
        this.selectedId = selected.companionId();
        this.previewEntity = findOnClient(this.selectedId);
        this.selectedLoadedOnClient = this.previewEntity != null;
        CompanionListLayout.Frame f = this.measureFrame(selected, entries);
        this.frame = f;

        if (f.compact()) {
            this.layoutBody(f.innerLeft(), f.content().top(), f.innerWidth(), f.contentViewportHeight(), f.content().height());
        } else {
            this.layoutBody(f.innerLeft(), f.bodyTop(), 0, 0, 0);
        }
        int shift = f.compact() ? this.bodyScrollPixels() : 0;

        this.addRenderableWidget(new CompanionRosterWidget(f.roster().left(), f.roster().top(), f.roster().width(), f.roster().height(),
                f.compact(), this::entries, () -> this.selectedId, this::select, this.rosterScroll));

        if (this.view == View.FORMATION) {
            this.buildFormation(f, selected, shift);
            return;
        }

        if (!f.compact()) {
            if (this.previewFigure == null) {
                this.previewFigure = new CompanionPreviewFigure();
            }
            this.addRenderableWidget(new CompanionPreviewWidget(f.content().left(), f.content().top(), f.content().width(), f.content().height(),
                    this.previewFigure, () -> this.previewEntity, this::selectedEntry));
        }
        int gap = CompanionListLayout.BUTTON_GAP;
        int half = (f.buttons().width() - gap) / 2;
        int left = f.buttons().left();
        int right = left + half + gap;
        int top = f.buttons().top() - shift;
        int bottomRow = top + CompanionListLayout.BUTTON_HEIGHT + gap;
        this.summonButton = Button.builder(Component.translatable("dropzone.screen.companion_list.summon"), b -> this.summon(selected))
                .bounds(left, top, half, CompanionListLayout.BUTTON_HEIGHT).build();
        this.addPlaced(f, this.summonButton);
        this.showSummonCountdown();
        Button homeButton = Button.builder(Component.translatable("dropzone.screen.companion_list.home"), b -> this.sendHome(selected))
                .bounds(right, top, half, CompanionListLayout.BUTTON_HEIGHT).build();
        if (selected.awayRecovering()) {
            homeButton.active = false;
            homeButton.setTooltip(Tooltip.create(Component.translatable("dropzone.screen.companion_list.away_hint")));
        }
        this.addPlaced(f, homeButton);
        this.addPlaced(f, this.manageButton(left, bottomRow, half, selected));
        this.addPlaced(f, Button.builder(Component.translatable("dropzone.screen.companion_list.formation"), b -> this.showView(View.FORMATION))
                .bounds(right, bottomRow, half, CompanionListLayout.BUTTON_HEIGHT).build());

        int doneWidth = Math.min(DONE_MAX_WIDTH, f.innerWidth());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(f.panel().left() + (f.panel().width() - doneWidth) / 2, f.footerY(), doneWidth, CompanionListLayout.BUTTON_HEIGHT).build());
    }

    private void buildFormation(CompanionListLayout.Frame f, CompanionListPayload.Entry selected, int shift) {
        int gridX = f.content().left() + (f.content().width() - FormationGridWidget.SIZE) / 2;
        FormationGridWidget grid = new FormationGridWidget(gridX, f.content().top() - shift, this::entries, () -> this.selectedId, this::assign);
        if (f.compact()) {
            this.addBodyWidget(grid);
        } else {
            this.addRenderableWidget(grid);
        }
        int gap = CompanionListLayout.BUTTON_GAP;
        int half = (f.buttons().width() - gap) / 2;
        Button auto = Button.builder(Component.translatable("dropzone.screen.companion_list.formation_auto"), b -> this.assign(0, 0))
                .bounds(f.buttons().left(), f.buttons().top(), half, CompanionListLayout.BUTTON_HEIGHT).build();
        auto.active = selected.manualSlot();
        this.addRenderableWidget(auto);
        this.addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> this.showView(View.MAIN))
                .bounds(f.buttons().left() + half + gap, f.buttons().top(), half, CompanionListLayout.BUTTON_HEIGHT).build());
    }

    private void addPlaced(CompanionListLayout.Frame f, Button button) {
        if (f.compact()) {
            this.addBodyWidget(button);
        } else {
            this.addRenderableWidget(button);
        }
    }

    private Button manageButton(int x, int y, int width, CompanionListPayload.Entry entry) {
        boolean loadedHere = this.previewEntity != null;
        Button button = Button.builder(Component.translatable("dropzone.screen.companion_list.manage"), b -> this.openOptions(entry))
                .bounds(x, y, width, CompanionListLayout.BUTTON_HEIGHT).build();
        button.active = loadedHere;
        button.setTooltip(Tooltip.create(Component.translatable(loadedHere
                ? "dropzone.screen.companion_list.manage_hint"
                : entry.awayRecovering() ? "dropzone.screen.companion_list.away_hint" : "dropzone.screen.companion_list.options_too_far")));
        return button;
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

    private void openOptions(CompanionListPayload.Entry entry) {
        CompanionEntity companion = findOnClient(entry.companionId());
        if (companion != null) {
            CompanionScreen.open(companion, CompanionScreen.Tab.BEHAVIOR);
        }
    }

    private void summon(CompanionListPayload.Entry entry) {
        PacketDistributor.sendToServer(new SummonCompanionPayload(entry.companionId()));
        this.refreshClock.requestSoon();
    }

    private void sendHome(CompanionListPayload.Entry entry) {
        PacketDistributor.sendToServer(new SendCompanionHomePayload(entry.companionId()));
        this.refreshClock.requestSoon();
    }

    @Override
    protected void renderBodyDecorations(GuiGraphics guiGraphics) {
        CompanionListPayload.Entry selected = this.selectedEntry();
        if (this.frame == null || selected == null || !this.frame.compact() || this.view != View.MAIN) {
            return;
        }
        CompanionRosterWidget.drawCard(guiGraphics, this.font, selected, this.frame.content().left(),
                this.frame.content().top() - this.bodyScrollPixels(), this.frame.content().width(), false, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (this.frame == null) {
            this.renderEmpty(guiGraphics);
        } else {
            this.renderFrame(guiGraphics);
        }
        this.renderBody(guiGraphics, mouseX, mouseY, partialTick);
        for (Renderable renderable : this.renderables) {
            renderable.render(guiGraphics, mouseX, mouseY, partialTick);
        }
    }

    private void renderEmpty(GuiGraphics guiGraphics) {
        CanvasLayout.Panel panel = this.emptyPanel;
        guiGraphics.fill(panel.left(), panel.top(), panel.right(), panel.bottom(), PANEL_FILL_COLOR);
        drawPanelBorder(guiGraphics, panel.left(), panel.top(), panel.right(), panel.bottom());
        int innerWidth = panel.width() - 2 * CompanionListLayout.PADDING;
        int centerX = panel.left() + panel.width() / 2;
        GuiText.drawCentered(guiGraphics, this.font, this.title, centerX, panel.top() + CompanionListLayout.PADDING, innerWidth, GuiTheme.ACCENT_COLOR());
        int y = panel.top() + CompanionListLayout.PADDING + CompanionListLayout.TITLE_LINE;
        for (FormattedCharSequence line : this.font.split(Component.translatable("dropzone.screen.companion_list.empty"), innerWidth)) {
            guiGraphics.drawString(this.font, line, centerX - this.font.width(line) / 2, y, SUBTITLE_COLOR);
            y += CompanionListLayout.SUBTITLE_LINE;
        }
    }

    private void renderFrame(GuiGraphics guiGraphics) {
        CompanionListLayout.Frame f = this.frame;
        CanvasLayout.Panel panel = f.panel();
        guiGraphics.fill(panel.left(), panel.top(), panel.right(), panel.bottom(), PANEL_FILL_COLOR);
        drawPanelBorder(guiGraphics, panel.left(), panel.top(), panel.right(), panel.bottom());
        int centerX = panel.left() + panel.width() / 2;
        Component heading = this.view == View.FORMATION ? Component.translatable("dropzone.screen.companion_list.formation_heading") : this.title;
        GuiText.drawCentered(guiGraphics, this.font, heading, centerX, f.titleY(), f.innerWidth(), GuiTheme.ACCENT_COLOR());
        int y = f.subtitleY();
        for (FormattedCharSequence line : this.subtitleLines) {
            guiGraphics.drawString(this.font, line, centerX - this.font.width(line) / 2, y, SUBTITLE_COLOR);
            y += CompanionListLayout.SUBTITLE_LINE;
        }
        CompanionListLayout.Rect detail = f.detail();
        if (detail != null) {
            drawPanel(guiGraphics, detail.left(), detail.top(), detail.right(), detail.bottom());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
