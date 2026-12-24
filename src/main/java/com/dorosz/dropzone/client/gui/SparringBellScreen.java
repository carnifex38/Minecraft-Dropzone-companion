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
import com.dorosz.dropzone.sparring.ModSparring;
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
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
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
    private static final int PAD_MARKER = 11;
    private static final int BELL_MARKER = 7;
    private static final int ARENA_OUTLINE_DOTS = 96;
    private static final int ARENA_OUTLINE_COLOR = 0xFF7A8C8A;
    private static final int ARENA_CORNER_NODE = 4;
    private static final int STATUS_TEXT_COLOR = 0xFFD0D0D0;
    private static final int CARD_FILL = 0x66101010;
    private static final int PILL_FILL = 0xAA000000;
    private static final int MARKER_SHADE = 0xAA000000;
    private static final int MAP_FILL = 0xCC0B1517;
    private static final int MAP_GRID_COLOR = 0x12FFFFFF;
    private static final int MAP_GRID_CELLS = 8;
    private static final int MAP_FACE_SIZE = 9;
    private static final int MAP_LABEL_WIDTH = 48;
    private static final int CORNER_BRACKET = 6;
    private static final int CARD_PADDING = 4;
    private static final int ROW_SPACING = 2;
    private static final int PILL_PADDING = 1;
    private static final int HEART_PIXELS = 9;
    private static final int HEART_TEXT_GAP = 2;
    private static final int ITEM_ICON_SIZE = 16;
    private static final ResourceLocation HEART_SPRITE = ResourceLocation.withDefaultNamespace("hud/heart/full");
    private static final Component READY_PILL = Component.translatable("dropzone.screen.sparring.pill.ready");
    private static final Component WAITING_PILL = Component.translatable("dropzone.screen.sparring.pill.waiting");
    private static final Component FIGHTING_PILL = Component.translatable("dropzone.screen.sparring.pill.fighting");
    private static final Component YIELDED_PILL = Component.translatable("dropzone.screen.sparring.pill.yielded");
    private static final Component ON_ITS_WAY_PILL = Component.translatable("dropzone.screen.sparring.pill.on_its_way");
    private static final int WORKING_COLOR = 0xFF6CC5E8;
    private static final Component DOWN_PILL = Component.translatable("dropzone.screen.sparring.pill.down");
    private static final long TICKS_A_SECOND = 20L;
    private static final long SECONDS_A_MINUTE = 60L;
    private static final double REACH = SparringRules.BOARD_REACH;

    private final BlockPos bellPos;
    private SparringBellLayout.Frame frame;
    private List<CompanionEntity> roster = List.of();
    private int firstRosterIndex;
    @Nullable
    private UUID selectedCompanion;
    private SparringOptionRow sizeButton;
    private SparringOptionRow restoreButton;
    private SparringOptionRow matchButton;
    private SparringActionButton ringButton;
    private SparringOptionRow arenaShapeButton;
    private SparringOptionRow arenaSizeButton;
    private SparringOptionRow showArenaButton;
    private SparringOptionRow moveArenaButton;
    private SparringOptionRow talentsButton;
    private SparringOptionRow spectatorsButton;
    private final ItemStack bellIcon = new ItemStack(ModSparring.SPARRING_BELL.get());
    private float textScale = 1.0F;
    private int lineHeight = SparringBellLayout.TEXT_LINE;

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
        this.frame = SparringBellLayout.of(this.width, this.height, bell == null ? SparringRules.MIN_TEAM_SIZE : bell.padsOpenPerColour());
        this.arenaShapeButton = this.addRenderableWidget(new SparringOptionRow(this.frame.arenaShapeButton(),
                Component.translatable("dropzone.screen.sparring.option.shape"), () -> this.changeArena(true)));
        this.arenaSizeButton = this.addRenderableWidget(new SparringOptionRow(this.frame.arenaSizeButton(),
                Component.translatable("dropzone.screen.sparring.option.arena_size"), () -> this.changeArena(false)));
        this.showArenaButton = this.addRenderableWidget(new SparringOptionRow(this.frame.showArenaButton(),
                Component.translatable("dropzone.screen.sparring.option.show_arena"), () -> SparringArenaDisplayState.toggle(this.bellPos)));
        this.moveArenaButton = this.addRenderableWidget(new SparringOptionRow(this.frame.moveArenaButton(),
                Component.translatable("dropzone.screen.sparring.move_arena"), this::beginMovingTheArena));
        this.sizeButton = this.addRenderableWidget(new SparringOptionRow(this.frame.sizeButton(),
                Component.translatable("dropzone.screen.sparring.option.size"), this::cycleTeamSize));
        this.matchButton = this.addRenderableWidget(new SparringOptionRow(this.frame.matchButton(),
                Component.translatable("dropzone.screen.sparring.option.match"), this::cycleMatchRule));
        this.talentsButton = this.addRenderableWidget(new SparringOptionRow(this.frame.talentsButton(),
                Component.translatable("dropzone.screen.sparring.option.talents"), this::cycleTalents));
        this.talentsButton.setTooltip(Tooltip.create(Component.translatable("dropzone.screen.sparring.talents.tooltip")));
        this.restoreButton = this.addRenderableWidget(new SparringOptionRow(this.frame.restoreButton(),
                Component.translatable("dropzone.screen.sparring.option.restore_health"), this::toggleRestoreHealth));
        this.spectatorsButton = this.addRenderableWidget(new SparringOptionRow(this.frame.spectatorsButton(),
                Component.translatable("dropzone.screen.sparring.option.spectators"), this::cycleSpectators));
        this.spectatorsButton.setTooltip(Tooltip.create(Component.translatable("dropzone.screen.sparring.spectators.tooltip")));
        this.ringButton = this.addRenderableWidget(new SparringActionButton(this.frame.ringButton(),
                Component.translatable("dropzone.screen.sparring.ring"), SparringRingTone.UNAVAILABLE, () -> this.send(SparringBellActionPayload.ring(this.bellPos))));
        this.addRenderableWidget(new SparringActionButton(this.frame.doneButton(), Component.translatable("gui.done"), SparringRingTone.PLAIN, this::onClose));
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
        if (this.frame.redSlots().size() != bell.padsOpenPerColour()) {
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
        List<CompanionEntity> nearby = new ArrayList<>();
        for (Entity entity : this.minecraft.level.entitiesForRendering()) {
            if (entity instanceof CompanionEntity companion && companion.isAlive() && companion.isTame()
                    && companion.isOwnedBy(this.minecraft.player) && bell.mayCall(companion)) {
                nearby.add(companion);
            }
        }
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
        this.arenaShapeButton.showValue(Component.translatable(arena.shape() == SparringArena.Shape.SQUARE
                ? "dropzone.screen.sparring.value.square" : "dropzone.screen.sparring.value.circle"));
        this.arenaShapeButton.active = lobby;
        this.arenaSizeButton.showValue(Component.literal(Integer.toString(arena.size())));
        this.arenaSizeButton.active = lobby;
        this.showArenaButton.showValue(onOrOff(SparringArenaDisplayState.isShown(this.bellPos)));
        this.moveArenaButton.active = lobby;
        this.talentsButton.showValue(Component.translatable("dropzone.screen.sparring.value.talents." + bell.talents().name().toLowerCase(java.util.Locale.ROOT)));
        this.talentsButton.active = lobby;
        this.spectatorsButton.showValue(Component.translatable(
                "dropzone.screen.sparring.value.spectators." + bell.spectatorRule().name().toLowerCase(java.util.Locale.ROOT)));
        this.spectatorsButton.active = lobby;
        this.sizeButton.showValue(bell.isFreeForAll()
                ? Component.translatable("dropzone.screen.sparring.value.free_for_all")
                : Component.translatable("dropzone.screen.sparring.value.teams", bell.teamSize(), bell.teamSize()));
        this.sizeButton.active = lobby;
        this.matchButton.showValue(bell.matchRule().countsPoints()
                ? Component.translatable("dropzone.screen.sparring.value.points", bell.matchRule().pointsMatchMinutes())
                : Component.translatable("dropzone.screen.sparring.value.knockout"));
        this.matchButton.active = lobby;
        this.restoreButton.showValue(onOrOff(bell.restoresHealth()));
        this.restoreButton.active = lobby;
        boolean mayRing = lobby && owners.contains(me) && SparringRules.mayBeRung(bell.everySideHasAFighter(), bell.aFighterIsStillOnItsWay());
        this.ringButton.active = mayRing;
        boolean severalOwners = owners.size() > 1;
        boolean markedReady = bell.readyOwners().contains(me);
        SparringRingTone tone = SparringRingTone.of(lobby, mayRing, severalOwners, markedReady);
        if (!lobby) {
            this.ringButton.show(Component.translatable(bell.phase() == SparringPhase.ENTRANCE
                    ? "dropzone.screen.sparring.ring.entrance" : "dropzone.screen.sparring.ring.running"), tone);
        } else if (severalOwners) {
            this.ringButton.show(Component.translatable(markedReady
                    ? "dropzone.screen.sparring.ready.cancel" : "dropzone.screen.sparring.ready"), tone);
        } else {
            this.ringButton.show(Component.translatable("dropzone.screen.sparring.ring"), tone);
        }
    }

    private static Component onOrOff(boolean on) {
        return Component.translatable(on ? "dropzone.screen.sparring.value.on" : "dropzone.screen.sparring.value.off");
    }

    private void cycleTeamSize() {
        SparringBellBlockEntity bell = this.bell();
        if (bell != null) {
            int next = bell.isFreeForAll() ? SparringRules.MIN_TEAM_SIZE : bell.teamSize() + 1;
            this.send(SparringBellActionPayload.teamSize(this.bellPos, next));
        }
    }

    private void cycleSpectators() {
        SparringBellBlockEntity bell = this.bell();
        if (bell != null) {
            this.send(SparringBellActionPayload.spectators(this.bellPos, bell.spectatorRule().next()));
        }
    }

    private void cycleTalents() {
        SparringBellBlockEntity bell = this.bell();
        if (bell != null) {
            this.send(SparringBellActionPayload.talents(this.bellPos, bell.talents().next()));
        }
    }

    private void cycleMatchRule() {
        SparringBellBlockEntity bell = this.bell();
        if (bell != null) {
            this.send(SparringBellActionPayload.matchRule(this.bellPos, bell.matchRule().next()));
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
        this.textScale = ScaledText.currentScale();
        this.lineHeight = ScaledText.lineHeight(this.textScale);
        this.drawTitle(guiGraphics);
        SparringBellLayout.Rect settings = this.frame.settings();
        GuiTheme.drawPanel(guiGraphics, settings.left(), settings.top(), settings.right(), settings.bottom());
        this.drawRuledHeading(guiGraphics, Component.translatable("dropzone.screen.sparring.heading.arena"), this.frame.arenaHeading(), MUTED_TEXT_COLOR, false);
        this.drawRuledHeading(guiGraphics, Component.translatable("dropzone.screen.sparring.heading.rules"), this.frame.rulesHeading(), MUTED_TEXT_COLOR, false);
        SparringBellBlockEntity bell = this.bell();
        Component tooltip = null;
        if (bell != null && this.minecraft != null && this.minecraft.player != null) {
            UUID me = this.minecraft.player.getUUID();
            List<PadView> pads = bell.pads();
            this.drawCentred(guiGraphics, this.statusOf(bell, pads), this.frame.status(), STATUS_TEXT_COLOR);
            this.drawChampion(guiGraphics, bell);
            Component redTooltip = this.drawSide(guiGraphics, bell, pads, SparringRules.RED, this.frame.redHeader(), me, mouseX, mouseY);
            Component blueTooltip = this.drawSide(guiGraphics, bell, pads, SparringRules.BLUE, this.frame.blueHeader(), me, mouseX, mouseY);
            tooltip = redTooltip != null ? redTooltip : blueTooltip;
            Component mapTooltip = this.drawMap(guiGraphics, bell, pads, mouseX, mouseY);
            tooltip = mapTooltip != null ? mapTooltip : tooltip;
            Component rosterTooltip = this.drawRoster(guiGraphics, bell, pads, mouseX, mouseY);
            tooltip = rosterTooltip != null ? rosterTooltip : tooltip;
        }
        for (Renderable renderable : this.renderables) {
            renderable.render(guiGraphics, mouseX, mouseY, partialTick);
        }
        if (tooltip != null) {
            guiGraphics.renderTooltip(this.font, tooltip, mouseX, mouseY);
        }
    }

    private void drawTitle(GuiGraphics guiGraphics) {
        SparringBellLayout.Rect title = this.frame.title();
        int iconSize = title.height();
        int startX = title.left() + (title.width() - this.font.width(this.title) - iconSize - SparringBellLayout.GAP) / 2;
        float iconScale = iconSize / (float) ITEM_ICON_SIZE;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(startX, title.top() - 1, 0.0F);
        guiGraphics.pose().scale(iconScale, iconScale, 1.0F);
        guiGraphics.renderItem(this.bellIcon, 0, 0);
        guiGraphics.pose().popPose();
        guiGraphics.drawString(this.font, this.title, startX + iconSize + SparringBellLayout.GAP,
                GuiTheme.centeredTextY(title.top(), title.height(), this.font.lineHeight - 1), GuiTheme.ACCENT_COLOR());
    }

    private Component statusOf(SparringBellBlockEntity bell, List<PadView> pads) {
        if (bell.phase() == SparringPhase.ENTRANCE) {
            return Component.translatable("dropzone.screen.sparring.status.entrance");
        }
        if (bell.phase() == SparringPhase.RUNNING && bell.matchRule().countsPoints() && this.minecraft != null && this.minecraft.level != null) {
            long secondsLeft = Math.max(0L, bell.matchEndsAtGameTime() - this.minecraft.level.getGameTime() + TICKS_A_SECOND - 1) / TICKS_A_SECOND;
            if (bell.isFreeForAll()) {
                String leader = "";
                int most = -1;
                for (int index = 0; index < pads.size(); index++) {
                    FighterView fighter = pads.get(index).fighter();
                    if (fighter != null && !fighter.yielded() && bell.points(index) > most) {
                        most = bell.points(index);
                        leader = fighter.companionName();
                    }
                }
                return Component.translatable("dropzone.screen.sparring.status.free_for_all_points", leader, Math.max(0, most),
                        secondsLeft / SECONDS_A_MINUTE, String.format("%02d", secondsLeft % SECONDS_A_MINUTE));
            }
            return Component.translatable("dropzone.screen.sparring.status.points", bell.points(SparringRules.RED), bell.points(SparringRules.BLUE),
                    secondsLeft / SECONDS_A_MINUTE, String.format("%02d", secondsLeft % SECONDS_A_MINUTE));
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
        if (bell.everySideHasAFighter()) {
            return Component.translatable("dropzone.screen.sparring.status.assigned");
        }
        return Component.translatable("dropzone.screen.sparring.status.lobby");
    }

    @Nullable
    private Component drawSide(GuiGraphics guiGraphics, SparringBellBlockEntity bell, List<PadView> pads, int side,
                               SparringBellLayout.Rect header, UUID me, int mouseX, int mouseY) {
        int color = side == SparringRules.RED ? RED_COLOR : BLUE_COLOR;
        SparringBellBlockEntity shown = this.bell();
        this.drawRuledHeading(guiGraphics, shown != null && shown.isFreeForAll()
                ? Component.translatable("dropzone.screen.sparring.free_for_all_header")
                : Component.translatable("dropzone.screen.sparring.side_header", SparringBellBlockEntity.sideName(side)), header, color, true);
        List<PadView> open = openPadsOf(pads, side);
        List<SparringBellLayout.Rect> slots = this.frame.slots(side);
        boolean lobby = bell.phase() == SparringPhase.LOBBY;
        Component tooltip = null;
        for (int slot = 0; slot < slots.size(); slot++) {
            SparringBellLayout.Rect rect = slots.get(slot);
            PadView pad = slot < open.size() ? open.get(slot) : null;
            FighterView fighter = pad == null ? null : pad.fighter();
            boolean mine = fighter != null && fighter.ownerId().equals(me);
            boolean clickable = lobby && pad != null && (fighter == null ? this.selectedCompanion != null : mine);
            boolean hovered = rect.contains(mouseX, mouseY);
            guiGraphics.fill(rect.left(), rect.top(), rect.right(), rect.bottom(), CARD_FILL);
            if (fighter != null) {
                guiGraphics.fill(rect.left(), rect.top(), rect.right(), rect.bottom(), side == SparringRules.RED ? RED_FILL : BLUE_FILL);
            }
            if (clickable && hovered) {
                guiGraphics.fill(rect.left(), rect.top(), rect.right(), rect.bottom(), HOVER_FILL);
            }
            GuiTheme.drawPanelBorder(guiGraphics, rect.left(), rect.top(), rect.right(), rect.bottom(), fighter != null ? color : dimmed(color));
            if (pad == null) {
                this.drawCentred(guiGraphics, Component.translatable("dropzone.screen.sparring.slot.no_pad"), rect, MUTED_TEXT_COLOR);
            } else if (fighter == null) {
                this.drawCentred(guiGraphics, Component.translatable("dropzone.screen.sparring.slot.free"), rect, MUTED_TEXT_COLOR);
            } else {
                this.drawFighter(guiGraphics, bell, rect, fighter, side, mine);
                SparringRecord record = this.recordOf(fighter);
                if (hovered && !record.isEmpty()) {
                    tooltip = Component.translatable("dropzone.screen.sparring.roster.record", fighter.companionName(), record.wins(), record.losses(), record.streak());
                }
            }
        }
        return tooltip;
    }

    private void drawFighter(GuiGraphics guiGraphics, SparringBellBlockEntity bell, SparringBellLayout.Rect rect, FighterView fighter, int side, boolean mine) {
        int color = side == SparringRules.RED ? RED_COLOR : BLUE_COLOR;
        int heartSize = (int) Math.ceil(HEART_PIXELS * this.textScale);
        int rowHeight = Math.max(this.lineHeight, heartSize);
        int pillHeight = this.lineHeight + 2 * PILL_PADDING;
        int inner = rect.height() - 2 * CARD_PADDING;
        boolean footer = inner >= 2 * rowHeight + ROW_SPACING + pillHeight + ROW_SPACING;
        int faceRoom = footer ? inner - pillHeight - ROW_SPACING : inner;
        int faceSize = Math.max(0, Math.min(SparringBellLayout.LARGE_FACE_SIZE, faceRoom));
        int faceTop = rect.top() + CARD_PADDING + (faceRoom - faceSize) / 2;
        PlayerFaceRenderer.draw(guiGraphics, this.skinOf(fighter), rect.left() + CARD_PADDING, faceTop, faceSize);

        Component pill = this.pillOf(bell, fighter);
        int pillColor = fighter.yielded() || pill == WAITING_PILL || pill == DOWN_PILL || pill == ON_ITS_WAY_PILL ? MUTED_TEXT_COLOR : color;
        int pillWidth = ScaledText.width(this.font, pill, this.textScale) + 2 * PILL_PADDING + 2;
        int textLeft = rect.left() + CARD_PADDING + faceSize + CARD_PADDING;
        int textRight = rect.right() - CARD_PADDING;
        CompanionEntity entity = this.entityOf(fighter);
        boolean twoRows = faceRoom >= 2 * rowHeight + ROW_SPACING;
        int rowsHeight = twoRows ? 2 * rowHeight + ROW_SPACING : rowHeight;
        int nameTop = rect.top() + CARD_PADDING + (faceRoom - rowsHeight) / 2;
        int nameWidth = footer ? textRight - textLeft : textRight - textLeft - pillWidth - CARD_PADDING;
        this.drawText(guiGraphics, Component.literal(fighter.companionName()), textLeft, nameTop + (rowHeight - this.lineHeight) / 2, nameWidth,
                fighter.yielded() ? MUTED_TEXT_COLOR : TEXT_COLOR);
        if (twoRows && entity != null) {
            int healthTop = nameTop + rowHeight + ROW_SPACING;
            guiGraphics.blitSprite(HEART_SPRITE, textLeft, healthTop + (rowHeight - heartSize) / 2, heartSize, heartSize);
            this.drawText(guiGraphics, Component.literal(Mth.ceil(entity.getHealth()) + "/" + Mth.ceil(entity.getMaxHealth())),
                    textLeft + heartSize + HEART_TEXT_GAP, healthTop + (rowHeight - this.lineHeight) / 2, textRight - textLeft - heartSize - HEART_TEXT_GAP, TEXT_COLOR);
        }
        int pillTop = footer ? rect.bottom() - CARD_PADDING - pillHeight : nameTop + (rowHeight - pillHeight) / 2;
        this.drawPill(guiGraphics, pill, textRight - pillWidth, pillTop, pillColor);
        if (footer) {
            SparringRecord record = this.recordOf(fighter);
            Component line = !mine
                    ? Component.literal(fighter.ownerName())
                    : record.isEmpty()
                            ? Component.translatable("dropzone.screen.sparring.slot.assigned", SparringBellBlockEntity.sideName(side))
                            : Component.translatable("dropzone.screen.sparring.slot.record", record.wins(), record.losses());
            this.drawText(guiGraphics, line, rect.left() + CARD_PADDING, pillTop + PILL_PADDING,
                    rect.width() - 3 * CARD_PADDING - pillWidth, MUTED_TEXT_COLOR);
        }
    }

    private Component pillOf(SparringBellBlockEntity bell, FighterView fighter) {
        if (fighter.yielded()) {
            return YIELDED_PILL;
        }
        if (fighter.down()) {
            return DOWN_PILL;
        }
        if (bell.phase() != SparringPhase.LOBBY) {
            return FIGHTING_PILL;
        }
        if (fighter.onItsWay()) {
            return ON_ITS_WAY_PILL;
        }
        return bell.ownersOnTheBoard().size() <= 1 || bell.readyOwners().contains(fighter.ownerId()) ? READY_PILL : WAITING_PILL;
    }

    private void drawPill(GuiGraphics guiGraphics, Component text, int left, int top, int color) {
        int width = ScaledText.width(this.font, text, this.textScale) + 2 * PILL_PADDING + 2;
        int height = this.lineHeight + 2 * PILL_PADDING;
        guiGraphics.fill(left, top, left + width, top + height, PILL_FILL);
        GuiTheme.drawPanelBorder(guiGraphics, left, top, left + width, top + height, color);
        ScaledText.draw(guiGraphics, this.font, text.getVisualOrderText(), left + PILL_PADDING + 1, top + PILL_PADDING, color, this.textScale);
    }

    @Nullable
    private Component drawMap(GuiGraphics guiGraphics, SparringBellBlockEntity bell, List<PadView> pads, int mouseX, int mouseY) {
        SparringBellLayout.Rect map = this.frame.map();
        SparringBellLayout.Rect ring = this.frame.ring();
        guiGraphics.fill(map.left(), map.top(), map.right(), map.bottom(), MAP_FILL);
        GuiTheme.drawPanelBorder(guiGraphics, map.left(), map.top(), map.right(), map.bottom());
        this.drawCornerBrackets(guiGraphics, map);
        if (this.frame.mapTitle().height() > 0) {
            int open = 0;
            int filled = 0;
            for (PadView pad : pads) {
                if (pad.open()) {
                    open++;
                    filled += pad.fighter() != null ? 1 : 0;
                }
            }
            this.drawCentred(guiGraphics, Component.translatable("dropzone.screen.sparring.map.title"), this.frame.mapTitle(), TEXT_COLOR);
            this.drawCentred(guiGraphics, Component.translatable("dropzone.screen.sparring.map.pads", filled, open), this.frame.mapStatus(), MUTED_TEXT_COLOR);
        }
        for (int line = 1; line < MAP_GRID_CELLS; line++) {
            int offset = ring.width() * line / MAP_GRID_CELLS;
            guiGraphics.fill(ring.left() + offset, ring.top(), ring.left() + offset + 1, ring.bottom(), MAP_GRID_COLOR);
            guiGraphics.fill(ring.left(), ring.top() + offset, ring.right(), ring.top() + offset + 1, MAP_GRID_COLOR);
        }
        int centreX = ring.left() + ring.width() / 2;
        int centreY = ring.top() + ring.height() / 2;
        int arenaSize = bell.arena().size();
        if (bell.arena().shape() == SparringArena.Shape.CIRCLE) {
            double radius = ring.width() / 2.0D - 1.0D;
            for (int step = 0; step < ARENA_OUTLINE_DOTS; step++) {
                double angle = 2.0D * Math.PI * step / ARENA_OUTLINE_DOTS;
                int dotX = (int) Math.round(centreX + radius * Math.cos(angle));
                int dotY = (int) Math.round(centreY + radius * Math.sin(angle));
                guiGraphics.fill(dotX, dotY, dotX + 1, dotY + 1, ARENA_OUTLINE_COLOR);
            }
        } else {
            GuiTheme.drawPanelBorder(guiGraphics, ring.left(), ring.top(), ring.right(), ring.bottom(), ARENA_OUTLINE_COLOR);
            for (int corner = 0; corner < 4; corner++) {
                int nodeX = corner % 2 == 0 ? ring.left() : ring.right() - ARENA_CORNER_NODE;
                int nodeY = corner < 2 ? ring.top() : ring.bottom() - ARENA_CORNER_NODE;
                guiGraphics.fill(nodeX, nodeY, nodeX + ARENA_CORNER_NODE, nodeY + ARENA_CORNER_NODE, ARENA_OUTLINE_COLOR);
            }
        }
        int quarterTurns = quarterTurnsOf(pads);
        BlockPos centre = bell.arenaCentre();
        SparringBellLayout.RingOffset bellOffset = SparringBellLayout.turned(
                Mth.clamp(this.bellPos.getX() - centre.getX(), -arenaSize, arenaSize), Mth.clamp(this.bellPos.getZ() - centre.getZ(), -arenaSize, arenaSize), quarterTurns);
        int bellX = centreX + SparringBellLayout.padCentreOffset(bellOffset.right(), arenaSize, ring.width(), BELL_MARKER);
        int bellY = centreY + SparringBellLayout.padCentreOffset(bellOffset.down(), arenaSize, ring.height(), BELL_MARKER);
        guiGraphics.fill(bellX - BELL_MARKER / 2, bellY - BELL_MARKER / 2, bellX + BELL_MARKER / 2 + 1, bellY + BELL_MARKER / 2 + 1, MARKER_SHADE);
        guiGraphics.fill(bellX - BELL_MARKER / 2 + 1, bellY - BELL_MARKER / 2 + 1, bellX + BELL_MARKER / 2, bellY + BELL_MARKER / 2, BELL_COLOR);

        Component tooltip = null;
        boolean lobby = bell.phase() == SparringPhase.LOBBY;
        for (PadView pad : pads) {
            SparringBellLayout.Rect marker = this.markerOf(pad, quarterTurns, arenaSize);
            int sideColor = pad.side() == SparringRules.RED ? RED_COLOR : BLUE_COLOR;
            int markerColor = pad.open() ? sideColor : CLOSED_PAD_COLOR;
            guiGraphics.fill(marker.left(), marker.top(), marker.right(), marker.bottom(), markerColor);
            guiGraphics.fill(marker.left() + 2, marker.top() + 2, marker.right() - 2, marker.bottom() - 2, MARKER_SHADE);
            guiGraphics.fill(marker.left() + 3, marker.top() + 3, marker.right() - 3, marker.bottom() - 3, markerColor);
            if (!pad.open()) {
                GuiTheme.drawPanelBorder(guiGraphics, marker.left(), marker.top(), marker.right(), marker.bottom(), sideColor);
            }
            if (pad.fighter() != null) {
                boolean leftOfCentre = marker.left() + marker.width() / 2 < centreX;
                int faceLeft = leftOfCentre ? marker.left() - MAP_FACE_SIZE - 1 : marker.right() + 1;
                faceLeft = Mth.clamp(faceLeft, map.left() + 1, map.right() - 1 - MAP_FACE_SIZE);
                PlayerFaceRenderer.draw(guiGraphics, this.skinOf(pad.fighter()), faceLeft, marker.top() + (marker.height() - MAP_FACE_SIZE) / 2, MAP_FACE_SIZE);
                Component name = Component.literal(pad.fighter().companionName());
                int labelWidth = Math.min(ScaledText.width(this.font, name, this.textScale), MAP_LABEL_WIDTH) + 2 * PILL_PADDING + 2;
                int labelLeft = Mth.clamp(marker.left() + marker.width() / 2 - labelWidth / 2, map.left() + 1, Math.max(map.left() + 1, map.right() - 1 - labelWidth));
                int labelTop = Math.min(marker.bottom() + 2, map.bottom() - 1 - this.lineHeight - 2 * PILL_PADDING);
                guiGraphics.fill(labelLeft, labelTop, labelLeft + labelWidth, labelTop + this.lineHeight + 2 * PILL_PADDING, PILL_FILL);
                GuiTheme.drawPanelBorder(guiGraphics, labelLeft, labelTop, labelLeft + labelWidth, labelTop + this.lineHeight + 2 * PILL_PADDING, sideColor);
                this.drawText(guiGraphics, name, labelLeft + PILL_PADDING + 1, labelTop + PILL_PADDING, labelWidth - 2 * PILL_PADDING - 2, sideColor);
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

    private void drawCornerBrackets(GuiGraphics guiGraphics, SparringBellLayout.Rect rect) {
        int accent = GuiTheme.ACCENT_COLOR();
        for (int corner = 0; corner < 4; corner++) {
            boolean right = corner % 2 == 1;
            boolean bottom = corner >= 2;
            int x = right ? rect.right() - CORNER_BRACKET : rect.left();
            int y = bottom ? rect.bottom() - 1 : rect.top();
            guiGraphics.fill(x, y, x + CORNER_BRACKET, y + 1, accent);
            int edgeX = right ? rect.right() - 1 : rect.left();
            int edgeY = bottom ? rect.bottom() - CORNER_BRACKET : rect.top();
            guiGraphics.fill(edgeX, edgeY, edgeX + 1, edgeY + CORNER_BRACKET, accent);
        }
    }

    @Nullable
    private Component drawRoster(GuiGraphics guiGraphics, SparringBellBlockEntity bell, List<PadView> pads, int mouseX, int mouseY) {
        SparringBellLayout.Rect label = this.frame.rosterLabel();
        if (this.roster.isEmpty()) {
            this.drawText(guiGraphics, Component.translatable("dropzone.screen.sparring.roster.none"),
                    label.left(), GuiTheme.centeredTextY(label.top(), label.height(), this.lineHeight), label.width(), MUTED_TEXT_COLOR);
            return null;
        }
        this.drawRuledHeading(guiGraphics, Component.translatable("dropzone.screen.sparring.roster"), label, MUTED_TEXT_COLOR, false);
        Component tooltip = null;
        List<SparringBellLayout.Rect> cells = this.frame.rosterCells();
        int pillHeight = this.lineHeight + 2 * PILL_PADDING;
        for (int cell = 0; cell < cells.size(); cell++) {
            int index = this.firstRosterIndex + cell;
            if (index >= this.roster.size()) {
                break;
            }
            CompanionEntity companion = this.roster.get(index);
            SparringBellLayout.Rect rect = cells.get(cell);
            boolean selected = companion.getUUID().equals(this.selectedCompanion);
            boolean hovered = rect.contains(mouseX, mouseY);
            guiGraphics.fill(rect.left(), rect.top(), rect.right(), rect.bottom(), hovered ? HOVER_FILL : CARD_FILL);
            GuiTheme.drawPanelBorder(guiGraphics, rect.left(), rect.top(), rect.right(), rect.bottom(), selected ? GuiTheme.ACCENT_COLOR() : GuiTheme.CARD_BORDER);
            int faceTop = rect.top() + (rect.height() - SparringBellLayout.FACE_SIZE) / 2;
            PlayerFaceRenderer.draw(guiGraphics, SkinLibrary.textureFor(companion), rect.left() + CARD_PADDING, faceTop, SparringBellLayout.FACE_SIZE);
            int textLeft = rect.left() + CARD_PADDING + SparringBellLayout.FACE_SIZE + CARD_PADDING;
            int textWidth = rect.right() - CARD_PADDING - textLeft;
            int blockTop = rect.top() + Math.max(1, (rect.height() - this.lineHeight - 1 - pillHeight) / 2);
            this.drawText(guiGraphics, companion.getName(), textLeft, blockTop, textWidth, TEXT_COLOR);
            int side = sideOf(pads, companion.getUUID());
            Component state = selected
                    ? Component.translatable("dropzone.screen.sparring.roster.selected")
                    : side >= 0
                            ? Component.translatable("dropzone.screen.sparring.roster.assigned", SparringBellBlockEntity.sideName(side))
                            : companion.isSeenWorking()
                                    ? Component.translatable("dropzone.screen.sparring.roster.working")
                                    : Component.translatable("dropzone.mode." + companion.getMode().name().toLowerCase(java.util.Locale.ROOT));
            int stateColor = selected ? GuiTheme.ACCENT_COLOR()
                    : side >= 0 ? (side == SparringRules.RED ? RED_COLOR : BLUE_COLOR)
                    : companion.isSeenWorking() ? WORKING_COLOR : CompanionModeColor.of(companion.getMode());
            if (ScaledText.width(this.font, state, this.textScale) + 2 * PILL_PADDING + 2 <= textWidth) {
                this.drawPill(guiGraphics, state, textLeft, blockTop + this.lineHeight + 1, stateColor);
            }
            if (hovered) {
                SparringRecord record = companion.getSparringRecord();
                tooltip = record.isEmpty()
                        ? companion.getName()
                        : Component.translatable("dropzone.screen.sparring.roster.record", companion.getName(), record.wins(), record.losses(), record.streak());
            }
        }
        return tooltip;
    }

    private static int sideOf(List<PadView> pads, UUID companionId) {
        for (PadView pad : pads) {
            if (pad.fighter() != null && pad.fighter().companionId().equals(companionId)) {
                return pad.side();
            }
        }
        return -1;
    }

    private void drawChampion(GuiGraphics guiGraphics, SparringBellBlockEntity bell) {
        SparringChampions.Tally champion = bell.champion().orElse(null);
        if (champion == null) {
            return;
        }
        SparringBellLayout.Rect title = this.frame.title();
        int room = (title.width() - this.font.width(this.title)) / 2 - SparringBellLayout.TEXT_LINE - 2 * SparringBellLayout.GAP;
        Component text = Component.translatable("dropzone.screen.sparring.champion", champion.companionName(), champion.wins());
        int width = Math.min(room, ScaledText.width(this.font, text, this.textScale));
        this.drawText(guiGraphics, text, title.right() - width, GuiTheme.centeredTextY(title.top(), title.height(), this.lineHeight), room, MUTED_TEXT_COLOR);
    }

    @Nullable
    private CompanionEntity entityOf(FighterView fighter) {
        return this.minecraft != null && this.minecraft.level != null
                && this.minecraft.level.getEntity(fighter.entityId()) instanceof CompanionEntity companion
                && companion.getUUID().equals(fighter.companionId()) ? companion : null;
    }

    private SparringRecord recordOf(FighterView fighter) {
        CompanionEntity companion = this.entityOf(fighter);
        return companion == null ? SparringRecord.EMPTY : companion.getSparringRecord();
    }

    private ResourceLocation skinOf(FighterView fighter) {
        CompanionEntity companion = this.entityOf(fighter);
        return companion == null ? SkinLibrary.DEFAULT_TEXTURE : SkinLibrary.textureFor(companion);
    }

    private static int dimmed(int color) {
        return (color & 0x00FFFFFF) | 0x66000000;
    }

    private void drawText(GuiGraphics guiGraphics, Component text, int left, int top, int width, int color) {
        ScaledText.draw(guiGraphics, this.font, ScaledText.fit(this.font, text, Math.max(0, width), this.textScale), left, top, color, this.textScale);
    }

    private void drawCentred(GuiGraphics guiGraphics, Component text, SparringBellLayout.Rect rect, int color) {
        int width = Math.min(rect.width(), ScaledText.width(this.font, text, this.textScale));
        this.drawText(guiGraphics, text, rect.left() + (rect.width() - width) / 2,
                GuiTheme.centeredTextY(rect.top(), rect.height(), this.lineHeight), rect.width(), color);
    }

    private void drawRuledHeading(GuiGraphics guiGraphics, Component text, SparringBellLayout.Rect rect, int color, boolean centred) {
        int width = Math.min(rect.width(), ScaledText.width(this.font, text, this.textScale));
        int left = centred ? rect.left() + (rect.width() - width) / 2 : rect.left();
        int ruleY = rect.top() + rect.height() / 2;
        this.drawText(guiGraphics, text, left, GuiTheme.centeredTextY(rect.top(), rect.height(), this.lineHeight), rect.width(), color);
        if (centred && left - SparringBellLayout.GAP > rect.left()) {
            guiGraphics.fill(rect.left(), ruleY, left - SparringBellLayout.GAP, ruleY + 1, dimmed(color));
        }
        if (left + width + SparringBellLayout.GAP < rect.right()) {
            guiGraphics.fill(left + width + SparringBellLayout.GAP, ruleY, rect.right(), ruleY + 1, dimmed(color));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
