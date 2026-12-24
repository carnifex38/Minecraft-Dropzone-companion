package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.network.SparringBellActionPayload;
import com.dorosz.dropzone.client.debug.SparringArenaDisplayState;
import com.dorosz.dropzone.sparring.SparringArena;
import com.dorosz.dropzone.sparring.SparringChampions;
import com.dorosz.dropzone.sparring.SparringRecord;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity.FighterView;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity.PadView;
import com.dorosz.dropzone.sparring.SparringPhase;
import com.dorosz.dropzone.sparring.SparringRules;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SparringBellScreen extends Screen {
    private static final int PANEL_FILL_COLOR = 0xF0101010;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int MUTED_TEXT_COLOR = 0xFFA0A0A0;
    private static final int RED_COLOR = 0xFFE2574C;
    private static final int BLUE_COLOR = 0xFF4C8FE2;
    private static final int RED_FILL = 0x33E2574C;
    private static final int BLUE_FILL = 0x334C8FE2;
    private static final int CLOSED_PAD_COLOR = 0xFF5A5A5A;
    private static final int READY_COLOR = 0xFF58D26B;
    private static final int BELL_COLOR = 0xFFF2C94C;
    private static final int HOVER_FILL = 0x33FFFFFF;
    private static final int ON_THE_BOARD_SHADE = 0x99000000;
    private static final int RING_FILL = 0x22FFFFFF;
    private static final int PAD_MARKER = 9;
    private static final int ARENA_OUTLINE_DOTS = 96;
    private static final int ARENA_OUTLINE_COLOR = 0xFFFF7340;
    private static final int READY_DOT = 4;
    private static final int TEXT_INSET = 3;
    private static final double REACH = SparringRules.BOARD_REACH;

    private final BlockPos bellPos;
    private SparringBellLayout.Frame frame;
    private List<CompanionEntity> roster = List.of();
    private int firstRosterIndex;
    @Nullable
    private UUID selectedCompanion;
    private Button sizeButton;
    private Button restoreButton;
    private Button ringButton;
    private Button arenaShapeButton;
    private Button arenaSizeButton;
    private Button showArenaButton;
    private Button moveArenaButton;

    private SparringBellScreen(BlockPos bellPos) {
        super(Component.translatable("dropzone.screen.sparring.title"));
        this.bellPos = bellPos;
    }

    public static void open(SparringBellBlockEntity bell) {
        Minecraft.getInstance().setScreen(new SparringBellScreen(bell.getBlockPos()));
    }

    @Nullable
    private SparringBellBlockEntity bell() {
        return this.minecraft != null && this.minecraft.level != null
                && this.minecraft.level.getBlockEntity(this.bellPos) instanceof SparringBellBlockEntity bell ? bell : null;
    }

    @Override
    protected void init() {
        SparringBellBlockEntity bell = this.bell();
        this.frame = SparringBellLayout.of(this.width, this.height, bell == null ? SparringRules.MIN_TEAM_SIZE : bell.teamSize());
        this.sizeButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> this.cycleTeamSize())
                .bounds(this.frame.sizeButton().left(), this.frame.sizeButton().top(), this.frame.sizeButton().width(), this.frame.sizeButton().height()).build());
        this.restoreButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> this.toggleRestoreHealth())
                .bounds(this.frame.restoreButton().left(), this.frame.restoreButton().top(), this.frame.restoreButton().width(), this.frame.restoreButton().height()).build());
        this.arenaShapeButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> this.changeArena(true))
                .bounds(this.frame.arenaShapeButton().left(), this.frame.arenaShapeButton().top(), this.frame.arenaShapeButton().width(), this.frame.arenaShapeButton().height()).build());
        this.arenaSizeButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> this.changeArena(false))
                .bounds(this.frame.arenaSizeButton().left(), this.frame.arenaSizeButton().top(), this.frame.arenaSizeButton().width(), this.frame.arenaSizeButton().height()).build());
        this.showArenaButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> SparringArenaDisplayState.toggle(this.bellPos))
                .bounds(this.frame.showArenaButton().left(), this.frame.showArenaButton().top(), this.frame.showArenaButton().width(), this.frame.showArenaButton().height()).build());
        this.moveArenaButton = this.addRenderableWidget(Button.builder(Component.translatable("dropzone.screen.sparring.move_arena"), button -> this.beginMovingTheArena())
                .bounds(this.frame.moveArenaButton().left(), this.frame.moveArenaButton().top(), this.frame.moveArenaButton().width(), this.frame.moveArenaButton().height()).build());
        this.ringButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> this.send(SparringBellActionPayload.ring(this.bellPos)))
                .bounds(this.frame.ringButton().left(), this.frame.ringButton().top(), this.frame.ringButton().width(), this.frame.ringButton().height()).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> this.onClose())
                .bounds(this.frame.doneButton().left(), this.frame.doneButton().top(), this.frame.doneButton().width(), this.frame.doneButton().height()).build());
        this.refresh();
    }

    @Override
    public void tick() {
        super.tick();
        SparringBellBlockEntity bell = this.bell();
        if (bell == null || this.minecraft.player == null
                || this.minecraft.player.distanceToSqr(Vec3.atCenterOf(this.bellPos)) > REACH * REACH) {
            this.onClose();
            return;
        }
        if (this.frame.redSlots().size() != bell.teamSize()) {
            this.rebuildWidgets();
            return;
        }
        this.refresh();
    }

    private void refresh() {
        SparringBellBlockEntity bell = this.bell();
        if (bell == null || this.minecraft == null || this.minecraft.player == null || this.minecraft.level == null) {
            return;
        }
        List<CompanionEntity> nearby = new ArrayList<>(this.minecraft.level.getEntitiesOfClass(
                CompanionEntity.class,
                new AABB(this.bellPos).minmax(new AABB(bell.arenaCentre())).inflate(SparringArena.MAX_SIZE + SparringRules.RING_LEASH_MARGIN + 1.0D),
                companion -> companion.isAlive() && companion.isTame() && companion.isOwnedBy(this.minecraft.player)
                        && bell.isNearEnoughToEnlist(companion.position())));
        nearby.sort(Comparator.<CompanionEntity, String>comparing(companion -> companion.getName().getString())
                .thenComparing(CompanionEntity::getUUID));
        this.roster = nearby;
        this.firstRosterIndex = SparringBellLayout.firstRosterIndexShowing(this.firstRosterIndex, nearby.size(), this.frame.rosterCells().size());
        if (this.selectedCompanion != null && nearby.stream().noneMatch(companion -> companion.getUUID().equals(this.selectedCompanion))) {
            this.selectedCompanion = null;
        }

        boolean lobby = bell.phase() == SparringPhase.LOBBY;
        UUID me = this.minecraft.player.getUUID();
        Set<UUID> owners = bell.ownersOnTheBoard();
        SparringArena arena = bell.arena();
        this.arenaShapeButton.setMessage(Component.translatable(arena.shape() == SparringArena.Shape.SQUARE
                ? "dropzone.screen.sparring.arena.square" : "dropzone.screen.sparring.arena.circle"));
        this.arenaShapeButton.active = lobby;
        this.arenaSizeButton.setMessage(Component.translatable("dropzone.screen.sparring.arena_size", arena.size()));
        this.arenaSizeButton.active = lobby;
        this.showArenaButton.setMessage(Component.translatable(SparringArenaDisplayState.isShown(this.bellPos)
                ? "dropzone.screen.sparring.show_arena.on" : "dropzone.screen.sparring.show_arena.off"));
        this.moveArenaButton.active = lobby;
        this.sizeButton.setMessage(Component.translatable("dropzone.screen.sparring.size", bell.teamSize(), bell.teamSize()));
        this.sizeButton.active = lobby;
        this.restoreButton.setMessage(Component.translatable(bell.restoresHealth()
                ? "dropzone.screen.sparring.restore_health.on" : "dropzone.screen.sparring.restore_health.off"));
        this.restoreButton.active = lobby;
        boolean mayRing = lobby && owners.contains(me) && bell.everySideHasAFighter();
        this.ringButton.active = mayRing;
        if (!lobby) {
            this.ringButton.setMessage(Component.translatable(bell.phase() == SparringPhase.ENTRANCE
                    ? "dropzone.screen.sparring.ring.entrance" : "dropzone.screen.sparring.ring.running"));
        } else if (owners.size() > 1) {
            this.ringButton.setMessage(Component.translatable(bell.readyOwners().contains(me)
                    ? "dropzone.screen.sparring.ready.cancel" : "dropzone.screen.sparring.ready"));
        } else {
            this.ringButton.setMessage(Component.translatable("dropzone.screen.sparring.ring"));
        }
    }

    private void cycleTeamSize() {
        SparringBellBlockEntity bell = this.bell();
        if (bell != null) {
            int next = bell.teamSize() >= SparringRules.MAX_TEAM_SIZE ? SparringRules.MIN_TEAM_SIZE : bell.teamSize() + 1;
            this.send(SparringBellActionPayload.teamSize(this.bellPos, next));
        }
    }

    private void changeArena(boolean shape) {
        SparringBellBlockEntity bell = this.bell();
        if (bell != null) {
            SparringArena arena = bell.arena();
            this.send(SparringBellActionPayload.arena(this.bellPos, shape
                    ? new SparringArena(arena.shape().next(), arena.size())
                    : new SparringArena(arena.shape(), arena.nextSize())));
        }
    }

    private void beginMovingTheArena() {
        SparringArenaDisplayState.beginMovingTheArenaOf(this.bellPos);
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.displayClientMessage(Component.translatable("dropzone.message.sparring.move_arena.pick"), true);
        }
        this.onClose();
    }

    private void toggleRestoreHealth() {
        SparringBellBlockEntity bell = this.bell();
        if (bell != null) {
            this.send(SparringBellActionPayload.restoreHealth(this.bellPos, !bell.restoresHealth()));
        }
    }

    private void send(SparringBellActionPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    private static List<PadView> openPadsOf(List<PadView> pads, int side) {
        List<PadView> open = new ArrayList<>();
        for (PadView pad : pads) {
            if (pad.open() && pad.side() == side) {
                open.add(pad);
            }
        }
        return open;
    }

    private static int quarterTurnsOf(List<PadView> pads) {
        double[] east = new double[2];
        double[] south = new double[2];
        int[] count = new int[2];
        for (PadView pad : pads) {
            int side = pad.side() == SparringRules.RED ? 0 : 1;
            east[side] += pad.pos().getX();
            south[side] += pad.pos().getZ();
            count[side]++;
        }
        if (count[0] == 0 || count[1] == 0) {
            return 0;
        }
        return SparringBellLayout.quarterTurnsPuttingRedOnTheLeft(
                east[1] / count[1] - east[0] / count[0], south[1] / count[1] - south[0] / count[0]);
    }

    private SparringBellLayout.Rect markerOf(PadView pad, int quarterTurns, int arenaSize) {
        SparringBellLayout.Rect ring = this.frame.ring();
        SparringBellBlockEntity bell = this.bell();
        BlockPos centre = bell == null ? this.bellPos : bell.arenaCentre();
        SparringBellLayout.RingOffset fromTheBell = SparringBellLayout.turned(
                pad.pos().getX() - centre.getX(), pad.pos().getZ() - centre.getZ(), quarterTurns);
        int centreX = ring.left() + ring.width() / 2 + SparringBellLayout.padCentreOffset(fromTheBell.right(), arenaSize, ring.width(), PAD_MARKER);
        int centreY = ring.top() + ring.height() / 2 + SparringBellLayout.padCentreOffset(fromTheBell.down(), arenaSize, ring.height(), PAD_MARKER);
        return new SparringBellLayout.Rect(centreX - PAD_MARKER / 2, centreY - PAD_MARKER / 2, PAD_MARKER, PAD_MARKER);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        SparringBellBlockEntity bell = this.bell();
        if (button != 0 || bell == null || this.minecraft == null || this.minecraft.player == null) {
            return false;
        }
        List<SparringBellLayout.Rect> cells = this.frame.rosterCells();
        for (int cell = 0; cell < cells.size(); cell++) {
            int index = this.firstRosterIndex + cell;
            if (index < this.roster.size() && cells.get(cell).contains(mouseX, mouseY)) {
                UUID clicked = this.roster.get(index).getUUID();
                this.selectedCompanion = clicked.equals(this.selectedCompanion) ? null : clicked;
                return true;
            }
        }
        if (bell.phase() != SparringPhase.LOBBY) {
            return false;
        }
        List<PadView> pads = bell.pads();
        UUID me = this.minecraft.player.getUUID();
        for (int side = 0; side < SparringRules.TEAM_SIDES; side++) {
            List<PadView> open = openPadsOf(pads, side);
            List<SparringBellLayout.Rect> slots = this.frame.slots(side);
            for (int slot = 0; slot < slots.size() && slot < open.size(); slot++) {
                if (slots.get(slot).contains(mouseX, mouseY)) {
                    this.clickSlot(open.get(slot), me);
                    return true;
                }
            }
        }
        for (PadView pad : pads) {
            if (pad.fighter() == null && this.markerOf(pad, quarterTurnsOf(pads), bell.arena().size()).contains(mouseX, mouseY)) {
                int otherSide = pad.side() == SparringRules.RED ? SparringRules.BLUE : SparringRules.RED;
                this.send(SparringBellActionPayload.padSide(this.bellPos, pad.pos(), otherSide));
                return true;
            }
        }
        return false;
    }

    private void clickSlot(PadView pad, UUID me) {
        FighterView fighter = pad.fighter();
        if (fighter == null) {
            if (this.selectedCompanion != null) {
                this.send(SparringBellActionPayload.assign(this.bellPos, pad.pos(), this.selectedCompanion));
                this.selectedCompanion = null;
            }
        } else if (fighter.ownerId().equals(me)) {
            this.send(SparringBellActionPayload.remove(this.bellPos, fighter.companionId()));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0.0D && this.roster.size() > this.frame.rosterCells().size()) {
            this.firstRosterIndex = SparringBellLayout.firstRosterIndexShowing(
                    this.firstRosterIndex - (int) Math.signum(scrollY), this.roster.size(), this.frame.rosterCells().size());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        SparringBellLayout.Rect panel = this.frame.panel();
        guiGraphics.fill(panel.left(), panel.top(), panel.right(), panel.bottom(), PANEL_FILL_COLOR);
        GuiTheme.drawPanelBorder(guiGraphics, panel.left(), panel.top(), panel.right(), panel.bottom());
        this.drawCentred(guiGraphics, this.title, this.frame.title(), GuiTheme.ACCENT_COLOR());
        SparringBellBlockEntity bell = this.bell();
        Component tooltip = null;
        if (bell != null && this.minecraft != null && this.minecraft.player != null) {
            UUID me = this.minecraft.player.getUUID();
            List<PadView> pads = bell.pads();
            this.drawCentred(guiGraphics, this.statusOf(bell, pads), this.frame.status(), MUTED_TEXT_COLOR);
            this.drawChampion(guiGraphics, bell);
            this.drawSide(guiGraphics, bell, pads, SparringRules.RED, this.frame.redHeader(), me, mouseX, mouseY);
            this.drawSide(guiGraphics, bell, pads, SparringRules.BLUE, this.frame.blueHeader(), me, mouseX, mouseY);
            tooltip = this.drawRing(guiGraphics, bell, pads, mouseX, mouseY);
            Component rosterTooltip = this.drawRoster(guiGraphics, bell, mouseX, mouseY);
            tooltip = rosterTooltip != null ? rosterTooltip : tooltip;
        }
        for (Renderable renderable : this.renderables) {
            renderable.render(guiGraphics, mouseX, mouseY, partialTick);
        }
        if (tooltip != null) {
            guiGraphics.renderTooltip(this.font, tooltip, mouseX, mouseY);
        }
    }

    private Component statusOf(SparringBellBlockEntity bell, List<PadView> pads) {
        if (bell.phase() == SparringPhase.ENTRANCE) {
            return Component.translatable("dropzone.screen.sparring.status.entrance");
        }
        if (bell.phase() == SparringPhase.RUNNING) {
            return Component.translatable("dropzone.screen.sparring.status.running");
        }
        if (pads.isEmpty()) {
            return Component.translatable("dropzone.screen.sparring.status.no_pads");
        }
        Set<UUID> owners = bell.ownersOnTheBoard();
        if (owners.size() > 1 && bell.everySideHasAFighter()) {
            return Component.translatable("dropzone.screen.sparring.status.ready_count", bell.readyOwners().size(), owners.size());
        }
        return Component.translatable("dropzone.screen.sparring.status.lobby");
    }

    private void drawSide(GuiGraphics guiGraphics, SparringBellBlockEntity bell, List<PadView> pads, int side,
                          SparringBellLayout.Rect header, UUID me, int mouseX, int mouseY) {
        int color = side == SparringRules.RED ? RED_COLOR : BLUE_COLOR;
        this.drawCentred(guiGraphics, Component.translatable("dropzone.screen.sparring.side_header", SparringBellBlockEntity.sideName(side)), header, color);
        List<PadView> open = openPadsOf(pads, side);
        List<SparringBellLayout.Rect> slots = this.frame.slots(side);
        Set<UUID> ready = bell.readyOwners();
        boolean lobby = bell.phase() == SparringPhase.LOBBY;
        for (int slot = 0; slot < slots.size(); slot++) {
            SparringBellLayout.Rect rect = slots.get(slot);
            PadView pad = slot < open.size() ? open.get(slot) : null;
            FighterView fighter = pad == null ? null : pad.fighter();
            boolean mine = fighter != null && fighter.ownerId().equals(me);
            boolean clickable = lobby && pad != null && (fighter == null ? this.selectedCompanion != null : mine);
            guiGraphics.fill(rect.left(), rect.top(), rect.right(), rect.bottom(), side == SparringRules.RED ? RED_FILL : BLUE_FILL);
            if (clickable && rect.contains(mouseX, mouseY)) {
                guiGraphics.fill(rect.left(), rect.top(), rect.right(), rect.bottom(), HOVER_FILL);
            }
            GuiTheme.drawPanelBorder(guiGraphics, rect.left(), rect.top(), rect.right(), rect.bottom(),
                    mine ? GuiTheme.ACCENT_COLOR() : fighter != null ? color : GuiTheme.CARD_BORDER);
            if (pad == null) {
                this.drawCentred(guiGraphics, Component.translatable("dropzone.screen.sparring.slot.no_pad"), rect, MUTED_TEXT_COLOR);
            } else if (fighter == null) {
                this.drawCentred(guiGraphics, Component.translatable("dropzone.screen.sparring.slot.free"), rect, MUTED_TEXT_COLOR);
            } else {
                this.drawFighter(guiGraphics, rect, fighter, mine, ready.contains(fighter.ownerId()));
            }
        }
    }

    private void drawFighter(GuiGraphics guiGraphics, SparringBellLayout.Rect rect, FighterView fighter, boolean mine, boolean ready) {
        int faceSize = Math.min(SparringBellLayout.FACE_SIZE, rect.height() - 2 * TEXT_INSET);
        int faceTop = rect.top() + (rect.height() - faceSize) / 2;
        PlayerFaceRenderer.draw(guiGraphics, this.skinOf(fighter), rect.left() + TEXT_INSET, faceTop, faceSize);
        int textLeft = rect.left() + TEXT_INSET + faceSize + TEXT_INSET;
        int textWidth = rect.right() - TEXT_INSET - textLeft;
        boolean twoLines = rect.height() >= 2 * this.font.lineHeight + 2 * TEXT_INSET;
        int firstLineTop = twoLines ? rect.top() + (rect.height() - 2 * this.font.lineHeight) / 2 : GuiTheme.centeredTextY(rect.top(), rect.height(), this.font.lineHeight - 1);
        guiGraphics.drawString(this.font, this.fitted(fighter.companionName(), textWidth), textLeft, firstLineTop, fighter.yielded() ? MUTED_TEXT_COLOR : TEXT_COLOR);
        if (twoLines) {
            SparringRecord record = this.recordOf(fighter);
            Component second = fighter.yielded()
                    ? Component.translatable("dropzone.screen.sparring.slot.yielded")
                    : record.isEmpty()
                            ? Component.literal(fighter.ownerName())
                            : Component.translatable("dropzone.screen.sparring.slot.record", fighter.ownerName(), record.wins(), record.losses());
            guiGraphics.drawString(this.font, this.fitted(second.getString(), textWidth), textLeft, firstLineTop + this.font.lineHeight,
                    mine && !fighter.yielded() ? GuiTheme.ACCENT_COLOR() : MUTED_TEXT_COLOR);
        }
        if (ready) {
            guiGraphics.fill(rect.right() - READY_DOT - 2, rect.top() + 2, rect.right() - 2, rect.top() + 2 + READY_DOT, READY_COLOR);
        }
    }

    @Nullable
    private Component drawRing(GuiGraphics guiGraphics, SparringBellBlockEntity bell, List<PadView> pads, int mouseX, int mouseY) {
        SparringBellLayout.Rect ring = this.frame.ring();
        guiGraphics.fill(ring.left(), ring.top(), ring.right(), ring.bottom(), RING_FILL);
        GuiTheme.drawPanelBorder(guiGraphics, ring.left(), ring.top(), ring.right(), ring.bottom());
        int centreX = ring.left() + ring.width() / 2;
        int centreY = ring.top() + ring.height() / 2;
        if (bell.arena().shape() == SparringArena.Shape.CIRCLE) {
            double radius = ring.width() / 2.0D - 1.0D;
            for (int step = 0; step < ARENA_OUTLINE_DOTS; step++) {
                double angle = 2.0D * Math.PI * step / ARENA_OUTLINE_DOTS;
                int dotX = (int) Math.round(centreX + radius * Math.cos(angle));
                int dotY = (int) Math.round(centreY + radius * Math.sin(angle));
                guiGraphics.fill(dotX, dotY, dotX + 1, dotY + 1, ARENA_OUTLINE_COLOR);
            }
        }
        guiGraphics.fill(centreX - 2, centreY - 2, centreX + 3, centreY + 3, BELL_COLOR);
        Component tooltip = null;
        boolean lobby = bell.phase() == SparringPhase.LOBBY;
        int quarterTurns = quarterTurnsOf(pads);
        for (PadView pad : pads) {
            SparringBellLayout.Rect marker = this.markerOf(pad, quarterTurns, bell.arena().size());
            int sideColor = pad.side() == SparringRules.RED ? RED_COLOR : BLUE_COLOR;
            guiGraphics.fill(marker.left(), marker.top(), marker.right(), marker.bottom(), pad.open() ? sideColor : CLOSED_PAD_COLOR);
            if (!pad.open()) {
                GuiTheme.drawPanelBorder(guiGraphics, marker.left(), marker.top(), marker.right(), marker.bottom(), sideColor);
            }
            if (pad.fighter() != null) {
                PlayerFaceRenderer.draw(guiGraphics, this.skinOf(pad.fighter()), marker.left() + 1, marker.top() + 1, PAD_MARKER - 2);
            }
            if (marker.contains(mouseX, mouseY)) {
                if (pad.fighter() != null) {
                    tooltip = Component.literal(pad.fighter().companionName());
                } else if (lobby) {
                    tooltip = Component.translatable("dropzone.screen.sparring.pad.switch_side");
                }
            }
        }
        return tooltip;
    }

    @Nullable
    private Component drawRoster(GuiGraphics guiGraphics, SparringBellBlockEntity bell, int mouseX, int mouseY) {
        SparringBellLayout.Rect label = this.frame.rosterLabel();
        if (this.roster.isEmpty()) {
            guiGraphics.drawString(this.font, this.fitted(Component.translatable("dropzone.screen.sparring.roster.none", SparringRules.BELL_RADIUS).getString(), label.width()),
                    label.left(), label.top(), MUTED_TEXT_COLOR);
            return null;
        }
        guiGraphics.drawString(this.font, this.fitted(Component.translatable("dropzone.screen.sparring.roster").getString(), label.width()),
                label.left(), label.top(), MUTED_TEXT_COLOR);
        Component tooltip = null;
        List<SparringBellLayout.Rect> cells = this.frame.rosterCells();
        int inset = (SparringBellLayout.ROSTER_CELL - SparringBellLayout.FACE_SIZE) / 2;
        for (int cell = 0; cell < cells.size(); cell++) {
            int index = this.firstRosterIndex + cell;
            if (index >= this.roster.size()) {
                break;
            }
            CompanionEntity companion = this.roster.get(index);
            SparringBellLayout.Rect rect = cells.get(cell);
            boolean selected = companion.getUUID().equals(this.selectedCompanion);
            boolean hovered = rect.contains(mouseX, mouseY);
            guiGraphics.fill(rect.left(), rect.top(), rect.right(), rect.bottom(), hovered ? HOVER_FILL : RING_FILL);
            PlayerFaceRenderer.draw(guiGraphics, SkinLibrary.textureFor(companion), rect.left() + inset, rect.top() + inset, SparringBellLayout.FACE_SIZE);
            if (bell.hasOnTheBoard(companion.getUUID())) {
                guiGraphics.fill(rect.left() + inset, rect.top() + inset, rect.right() - inset, rect.bottom() - inset, ON_THE_BOARD_SHADE);
            }
            GuiTheme.drawPanelBorder(guiGraphics, rect.left(), rect.top(), rect.right(), rect.bottom(),
                    selected ? GuiTheme.ACCENT_COLOR() : GuiTheme.CARD_BORDER);
            if (hovered) {
                SparringRecord record = companion.getSparringRecord();
                tooltip = record.isEmpty()
                        ? companion.getName()
                        : Component.translatable("dropzone.screen.sparring.roster.record", companion.getName(), record.wins(), record.losses(), record.streak());
            }
        }
        return tooltip;
    }

    private void drawChampion(GuiGraphics guiGraphics, SparringBellBlockEntity bell) {
        SparringChampions.Tally champion = bell.champion().orElse(null);
        if (champion == null) {
            return;
        }
        SparringBellLayout.Rect title = this.frame.title();
        int room = (title.width() - this.font.width(this.title)) / 2 - SparringBellLayout.GAP;
        String text = this.fitted(Component.translatable("dropzone.screen.sparring.champion", champion.companionName(), champion.wins()).getString(), room);
        guiGraphics.drawString(this.font, text, title.right() - this.font.width(text), title.top(), MUTED_TEXT_COLOR);
    }

    private SparringRecord recordOf(FighterView fighter) {
        if (this.minecraft != null && this.minecraft.level != null
                && this.minecraft.level.getEntity(fighter.entityId()) instanceof CompanionEntity companion
                && companion.getUUID().equals(fighter.companionId())) {
            return companion.getSparringRecord();
        }
        return SparringRecord.EMPTY;
    }

    private ResourceLocation skinOf(FighterView fighter) {
        if (this.minecraft != null && this.minecraft.level != null
                && this.minecraft.level.getEntity(fighter.entityId()) instanceof CompanionEntity companion
                && companion.getUUID().equals(fighter.companionId())) {
            return SkinLibrary.textureFor(companion);
        }
        return SkinLibrary.DEFAULT_TEXTURE;
    }

    private String fitted(String text, int width) {
        if (this.font.width(text) <= width) {
            return text;
        }
        String ellipsis = "...";
        return this.font.plainSubstrByWidth(text, Math.max(0, width - this.font.width(ellipsis))) + ellipsis;
    }

    private void drawCentred(GuiGraphics guiGraphics, Component text, SparringBellLayout.Rect rect, int color) {
        String fitted = this.fitted(text.getString(), rect.width());
        guiGraphics.drawString(this.font, fitted, rect.left() + (rect.width() - this.font.width(fitted)) / 2,
                GuiTheme.centeredTextY(rect.top(), rect.height(), this.font.lineHeight - 1), color);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
