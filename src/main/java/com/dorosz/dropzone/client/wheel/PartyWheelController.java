package com.dorosz.dropzone.client.wheel;

import com.dorosz.dropzone.client.DropzoneClientSetup;
import com.dorosz.dropzone.compat.KnownModIds;
import com.dorosz.dropzone.client.skin.SkinLibrary;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.homebase.PartyOrderKind;
import com.dorosz.dropzone.homebase.PartyBlockOrderKind;
import com.dorosz.dropzone.network.PartyAttackOrderPayload;
import com.dorosz.dropzone.network.PartyBlockOrderPayload;
import com.dorosz.dropzone.network.PartyOrderPayload;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class PartyWheelController {
    public static final long HOLD_THRESHOLD_MILLIS = 150L;
    public static final long POST_CLOSE_GRACE_MILLIS = 250L;
    public static final int MAX_PARTY_SIZE = CompanionParty.MAX_FOLLOWERS;
    public static final int TARGET_KEY_COUNT = 4;

    private static final boolean A_QUEUED_ATTACK_CLICK_STARTS_A_BETTER_COMBAT_SWING = ModList.get().isLoaded(KnownModIds.BETTER_COMBAT);
    private static final PartyWheelController INSTANCE = new PartyWheelController();

    private final PartyWheelState state = new PartyWheelState(HOLD_THRESHOLD_MILLIS, POST_CLOSE_GRACE_MILLIS);
    private final WheelFade fade = new WheelFade();
    private final PredictedStances predictedStances = new PredictedStances();
    private final ClickedSelection clicks = new ClickedSelection();
    private WheelOffset offset = WheelOffset.ZERO;
    private int target = PartyTargets.ALL;
    private List<PartyMember> party = List.of();
    private final Set<Integer> heldFromWheel = new HashSet<>();
    private WheelCrosshair crosshair = WheelCrosshair.NOTHING;
    @Nullable
    private IssuedOrder lastOrder;

    private PartyWheelController() {
    }

    public static PartyWheelController get() {
        return INSTANCE;
    }

    public boolean isOpen() {
        return this.state.isOpen();
    }

    public float opacity(long nowMillis) {
        return this.fade.opacity(nowMillis);
    }

    public WheelOffset offset() {
        return this.offset;
    }

    public int target() {
        return this.target;
    }

    public List<PartyMember> party() {
        return this.party;
    }

    public WheelCrosshair crosshair() {
        return this.crosshair;
    }

    public PartyWheelGeometry geometry() {
        return PartyWheelGeometry.forOuterRadius(PartyWheelPainter.outerRadiusFor(Minecraft.getInstance().getWindow().getGuiScaledHeight()));
    }

    public Optional<ResourceLocation> skinOf(int target) {
        Minecraft minecraft = Minecraft.getInstance();
        if (target <= PartyTargets.ALL || target > this.party.size() || minecraft.level == null) {
            return Optional.empty();
        }
        if (minecraft.level.getEntity(this.party.get(target - 1).entityId()) instanceof CompanionEntity companion) {
            return Optional.of(SkinLibrary.textureFor(companion));
        }
        return Optional.empty();
    }

    public StanceReadout stanceReadout() {
        Minecraft minecraft = Minecraft.getInstance();
        List<CombatStance> stances = new ArrayList<>();
        long now = Util.getMillis();
        if (minecraft.level != null) {
            for (int entityId : this.entityIdsFor(this.target)) {
                if (minecraft.level.getEntity(entityId) instanceof CompanionEntity companion) {
                    stances.add(this.predictedStances.effective(entityId, companion.getStance(), now));
                }
            }
        }
        return StanceReadout.of(stances);
    }

    public Component targetName(int target) {
        if (target == PartyTargets.ALL || target > this.party.size()) {
            return Component.translatable("dropzone.wheel.all");
        }
        return this.party.get(target - 1).name();
    }

    public void onClientTick() {
        Minecraft minecraft = Minecraft.getInstance();
        while (DropzoneClientSetup.PARTY_WHEEL.consumeClick()) {
        }
        this.refreshParty(minecraft);
        if (this.state.isOpen()) {
            this.consumeTargetKeys(minecraft);
            this.clicks.cursorOver(this.geometry().hit(this.offset));
        }
        if (this.state.guardsInteractions(Util.getMillis())) {
            this.releaseHeldInteractions(minecraft);
        }
        this.advance(minecraft);
    }

    public void onTurn(CalculatePlayerTurnEvent event) {
        if (!this.state.isOpen()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        MouseHandler mouse = minecraft.mouseHandler;
        double guiScale = minecraft.getWindow().getGuiScale();
        this.offset = this.offset
                .plus(mouse.getXVelocity() / guiScale, mouse.getYVelocity() / guiScale)
                .clampedTo(this.geometry().outerRadius());
        event.setMouseSensitivity(PartyWheelTurnLock.NO_TURN_SENSITIVITY);
        event.setCinematicCameraEnabled(false);
    }

    public void onScroll(InputEvent.MouseScrollingEvent event) {
        if (!this.state.isOpen()) {
            return;
        }
        event.setCanceled(true);
        double scroll = event.getScrollDeltaY();
        if (scroll != 0.0D) {
            this.target = PartyTargets.step(this.target, scroll > 0.0D ? -1 : 1, this.party.size());
        }
    }

    public void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (event.getAction() != GLFW.GLFW_PRESS || !this.state.guardsInteractions(Util.getMillis())) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Options options = minecraft.options;
        int button = event.getButton();
        boolean choosing = options.keyAttack.matchesMouse(button) || options.keyUse.matchesMouse(button);
        if (choosing || options.keyPickItem.matchesMouse(button)) {
            event.setCanceled(true);
        }
        if (choosing && this.state.isOpen()) {
            this.clickSlice(minecraft);
        }
    }

    public boolean guardsInteractions() {
        return this.state.guardsInteractions(Util.getMillis());
    }

    public void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (this.state.guardsInteractions(Util.getMillis())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    private void advance(Minecraft minecraft) {
        boolean keyDown = DropzoneClientSetup.PARTY_WHEEL.isDown();
        boolean interrupted = minecraft.player == null
                || minecraft.screen != null
                || !minecraft.isWindowActive()
                || minecraft.player.isDeadOrDying()
                || (this.state.isOpen() && this.party.isEmpty());
        long now = Util.getMillis();
        PartyWheelState.Transition transition = this.state.update(keyDown, interrupted, !this.party.isEmpty(), now);
        switch (transition) {
            case OPENED -> {
                this.open(minecraft);
                this.fade.fadeIn(now);
            }
            case TAPPED -> this.tap(minecraft);
            case RELEASED -> this.fade.fadeOutAfterHolding(now, this.release(minecraft));
            case CANCELLED -> this.fade.hideAtOnce();
            case REFUSED -> this.say(minecraft, Component.translatable("dropzone.wheel.message.no_party"));
            case NONE -> {
            }
        }
    }

    private void open(Minecraft minecraft) {
        this.offset = WheelOffset.ZERO;
        this.clicks.reset();
        this.target = PartyTargets.clamp(this.target, this.party.size());
        this.crosshair = WheelAim.sample(minecraft);
        this.releaseHeldInteractions(minecraft);
    }

    private void tap(Minecraft minecraft) {
        if (this.lastOrder == null) {
            this.say(minecraft, Component.translatable("dropzone.wheel.message.tap_nothing"));
            return;
        }
        int repeatTarget = PartyTargets.clamp(this.lastOrder.target(), this.party.size());
        PartyOrder order = this.lastOrder.order();
        if (order.needsAim()) {
            this.issueAimed(minecraft, order, repeatTarget, WheelAim.sample(minecraft));
            return;
        }
        this.issue(minecraft, order, repeatTarget);
    }

    private void issueAimed(Minecraft minecraft, PartyOrder order, int orderTarget, WheelCrosshair aim) {
        List<Integer> entityIds = this.entityIdsFor(orderTarget);
        if (entityIds.isEmpty()) {
            return;
        }
        if (order == PartyOrder.ATTACK) {
            this.attack(minecraft, entityIds, aim);
        } else {
            this.move(minecraft, entityIds, aim);
        }
    }

    private void attack(Minecraft minecraft, List<Integer> entityIds, WheelCrosshair aim) {
        if (aim.kind() == WheelCrosshair.Kind.ENTITY) {
            PacketDistributor.sendToServer(new PartyAttackOrderPayload(entityIds, aim.entityId()));
        } else if (aim.orePos() != null) {
            PacketDistributor.sendToServer(new PartyBlockOrderPayload(entityIds, PartyBlockOrderKind.MINE, aim.orePos()));
        } else {
            this.say(minecraft, Component.translatable("dropzone.wheel.message.nothing_to_attack"));
        }
    }

    private void move(Minecraft minecraft, List<Integer> entityIds, WheelCrosshair aim) {
        BlockPos target = aim.moveTarget();
        if (target == null) {
            this.say(minecraft, Component.translatable("dropzone.wheel.message.nothing_to_move_to"));
            return;
        }
        PacketDistributor.sendToServer(new PartyBlockOrderPayload(entityIds, PartyBlockOrderKind.MOVE, target));
        this.heldFromWheel.addAll(entityIds);
    }

    private void issue(Minecraft minecraft, PartyOrder order, int orderTarget) {
        if (order.needsAim()) {
            this.issueAimed(minecraft, order, orderTarget, this.crosshair);
            return;
        }
        Optional<PartyOrderKind> kind = order.sentKind();
        if (kind.isEmpty()) {
            return;
        }
        List<Integer> entityIds = this.entityIdsFor(orderTarget);
        if (entityIds.isEmpty()) {
            return;
        }
        PacketDistributor.sendToServer(new PartyOrderPayload(entityIds, kind.get()));
        switch (kind.get()) {
            case HOLD -> this.heldFromWheel.addAll(entityIds);
            case FOLLOW -> this.heldFromWheel.removeAll(entityIds);
            case NEXT_STANCE -> this.predictNextStance(entityIds);
        }
    }

    private void predictNextStance(List<Integer> entityIds) {
        Minecraft minecraft = Minecraft.getInstance();
        long now = Util.getMillis();
        for (int entityId : entityIds) {
            if (minecraft.level != null && minecraft.level.getEntity(entityId) instanceof CompanionEntity companion) {
                CombatStance next = this.predictedStances.effective(entityId, companion.getStance(), now).next();
                this.predictedStances.predict(entityIds, next, now);
                return;
            }
        }
    }

    private List<Integer> entityIdsFor(int orderTarget) {
        if (orderTarget == PartyTargets.ALL || orderTarget > this.party.size()) {
            return this.party.stream().map(PartyMember::entityId).toList();
        }
        return List.of(this.party.get(orderTarget - 1).entityId());
    }

    private long release(Minecraft minecraft) {
        WheelHit hit = this.geometry().hit(this.offset);
        if (this.clicks.releaseRepeatsTheClick(hit)) {
            return 0L;
        }
        this.apply(minecraft, hit);
        return hit.region() == WheelHit.Region.ORDER ? hit.order().confirmationHoldMillis() : 0L;
    }

    private void clickSlice(Minecraft minecraft) {
        WheelHit hit = this.geometry().hit(this.offset);
        if (this.apply(minecraft, hit)) {
            this.clicks.clicked(hit);
        }
    }

    private boolean apply(Minecraft minecraft, WheelHit hit) {
        return switch (hit.region()) {
            case HUB -> this.selectTarget(minecraft, hit.hubSegment());
            case ORDER -> this.giveOrder(minecraft, hit.order());
            case NONE -> false;
        };
    }

    private boolean selectTarget(Minecraft minecraft, int hubSegment) {
        if (!PartyTargets.isSelectable(hubSegment, this.party.size())) {
            return false;
        }
        this.target = hubSegment;
        this.say(minecraft, Component.translatable("dropzone.wheel.message.commanding", this.targetName(this.target)));
        return true;
    }

    private boolean giveOrder(Minecraft minecraft, PartyOrder order) {
        this.lastOrder = new IssuedOrder(this.target, order);
        this.issue(minecraft, order, this.target);
        return true;
    }

    private void refreshParty(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null) {
            this.party = List.of();
            this.heldFromWheel.clear();
            return;
        }
        Map<Integer, CompanionEntity> companionsById = new HashMap<>();
        List<Integer> followerIds = new ArrayList<>();
        List<Integer> heldIds = new ArrayList<>();
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (!(entity instanceof CompanionEntity companion) || !companion.isTame() || !companion.isOwnedBy(minecraft.player)) {
                continue;
            }
            CompanionMode mode = companion.getMode();
            if (mode == CompanionMode.FOLLOW) {
                followerIds.add(companion.getId());
                companionsById.put(companion.getId(), companion);
            } else if (mode == CompanionMode.STAY && this.heldFromWheel.contains(companion.getId())) {
                heldIds.add(companion.getId());
                companionsById.put(companion.getId(), companion);
            } else if (mode != CompanionMode.STAY) {
                this.heldFromWheel.remove(companion.getId());
            }
        }
        List<PartyMember> members = new ArrayList<>();
        for (int entityId : PartyRoster.select(followerIds, heldIds, MAX_PARTY_SIZE)) {
            members.add(new PartyMember(entityId, companionsById.get(entityId).getDisplayName()));
        }
        this.party = List.copyOf(members);
    }

    private void consumeTargetKeys(Minecraft minecraft) {
        KeyMapping[] hotbar = minecraft.options.keyHotbarSlots;
        for (int index = 0; index < TARGET_KEY_COUNT && index < hotbar.length; index++) {
            while (hotbar[index].consumeClick()) {
                if (PartyTargets.isSelectable(index, this.party.size())) {
                    this.target = index;
                }
            }
        }
    }

    private void releaseHeldInteractions(Minecraft minecraft) {
        minecraft.options.keyAttack.setDown(false);
        minecraft.options.keyUse.setDown(false);
        if (A_QUEUED_ATTACK_CLICK_STARTS_A_BETTER_COMBAT_SWING) {
            while (minecraft.options.keyAttack.consumeClick()) {
            }
        }
    }

    private void say(Minecraft minecraft, Component message) {
        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(message, true);
        }
    }

    static Component orderName(PartyOrder order, WheelCrosshair crosshair) {
        return switch (order) {
            case ATTACK -> switch (crosshair.kind()) {
                case ENTITY -> Component.translatable("dropzone.wheel.order.attack_target", crosshair.name());
                case BLOCK -> crosshair.orePos() != null
                        ? Component.translatable("dropzone.wheel.order.mine_target", crosshair.name())
                        : Component.translatable("dropzone.wheel.order.attack");
                case NOTHING -> Component.translatable("dropzone.wheel.order.attack");
            };
            case FOLLOW -> Component.translatable("dropzone.wheel.order.follow");
            case HOLD -> Component.translatable("dropzone.wheel.order.hold");
            case MOVE -> Component.translatable(crosshair.moveTarget() != null ? "dropzone.wheel.order.move_there" : "dropzone.wheel.order.move");
            case STANCE -> Component.translatable("dropzone.wheel.order.stance");
        };
    }
}
