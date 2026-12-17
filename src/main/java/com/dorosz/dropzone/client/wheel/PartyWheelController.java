package com.dorosz.dropzone.client.wheel;

import com.dorosz.dropzone.client.DropzoneClientSetup;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.homebase.PartyOrderKind;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class PartyWheelController {
    public static final long HOLD_THRESHOLD_MILLIS = 150L;
    public static final long POST_CLOSE_GRACE_MILLIS = 250L;
    public static final int MAX_PARTY_SIZE = CompanionParty.MAX_FOLLOWERS;
    public static final int TARGET_KEY_COUNT = 4;

    private static final PartyWheelController INSTANCE = new PartyWheelController();

    private final PartyWheelState state = new PartyWheelState(HOLD_THRESHOLD_MILLIS, POST_CLOSE_GRACE_MILLIS);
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
        Options options = Minecraft.getInstance().options;
        int button = event.getButton();
        if (options.keyAttack.matchesMouse(button) || options.keyUse.matchesMouse(button) || options.keyPickItem.matchesMouse(button)) {
            event.setCanceled(true);
        }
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
        PartyWheelState.Transition transition = this.state.update(keyDown, interrupted, !this.party.isEmpty(), Util.getMillis());
        switch (transition) {
            case OPENED -> this.open(minecraft);
            case TAPPED -> this.tap(minecraft);
            case RELEASED -> this.release(minecraft);
            case REFUSED -> this.say(minecraft, Component.translatable("dropzone.wheel.message.no_party"));
            case CANCELLED, NONE -> {
            }
        }
    }

    private void open(Minecraft minecraft) {
        this.offset = WheelOffset.ZERO;
        this.target = PartyTargets.clamp(this.target, this.party.size());
        this.crosshair = sampleCrosshair(minecraft);
        this.releaseHeldInteractions(minecraft);
    }

    private void tap(Minecraft minecraft) {
        if (this.lastOrder == null) {
            this.say(minecraft, Component.translatable("dropzone.wheel.message.tap_nothing"));
            return;
        }
        int repeatTarget = PartyTargets.clamp(this.lastOrder.target(), this.party.size());
        PartyOrder order = this.lastOrder.order();
        if (order.sentKind().isPresent()) {
            this.issue(minecraft, order, repeatTarget);
            return;
        }
        this.say(minecraft, Component.translatable(
                "dropzone.wheel.message.tap_repeat",
                orderName(order, WheelCrosshair.NOTHING),
                this.targetName(repeatTarget)));
    }

    private void issue(Minecraft minecraft, PartyOrder order, int orderTarget) {
        Optional<PartyOrderKind> kind = order.sentKind();
        if (kind.isEmpty()) {
            this.say(minecraft, Component.translatable(
                    "dropzone.wheel.message.ordered", orderName(order, this.crosshair), this.targetName(orderTarget)));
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
            case NEXT_STANCE -> {
            }
        }
    }

    private List<Integer> entityIdsFor(int orderTarget) {
        if (orderTarget == PartyTargets.ALL || orderTarget > this.party.size()) {
            return this.party.stream().map(PartyMember::entityId).toList();
        }
        return List.of(this.party.get(orderTarget - 1).entityId());
    }

    private void release(Minecraft minecraft) {
        WheelHit hit = this.geometry().hit(this.offset);
        switch (hit.region()) {
            case HUB -> {
                if (PartyTargets.isSelectable(hit.hubSegment(), this.party.size())) {
                    this.target = hit.hubSegment();
                    this.say(minecraft, Component.translatable("dropzone.wheel.message.commanding", this.targetName(this.target)));
                }
            }
            case ORDER -> {
                PartyOrder order = hit.order();
                this.lastOrder = new IssuedOrder(this.target, order);
                this.issue(minecraft, order, this.target);
            }
            case NONE -> {
            }
        }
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
                case BLOCK -> Component.translatable("dropzone.wheel.order.mine_target", crosshair.name());
                case NOTHING -> Component.translatable("dropzone.wheel.order.attack");
            };
            case FOLLOW -> Component.translatable("dropzone.wheel.order.follow");
            case HOLD -> Component.translatable("dropzone.wheel.order.hold");
            case STANCE -> Component.translatable("dropzone.wheel.order.stance");
        };
    }

    private static WheelCrosshair sampleCrosshair(Minecraft minecraft) {
        HitResult hit = minecraft.hitResult;
        if (hit instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof LivingEntity living
                && !(living instanceof CompanionEntity companion && minecraft.player != null && companion.isOwnedBy(minecraft.player))) {
            return new WheelCrosshair(WheelCrosshair.Kind.ENTITY, living.getDisplayName());
        }
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK && minecraft.level != null) {
            BlockState block = minecraft.level.getBlockState(blockHit.getBlockPos());
            if (!block.isAir()) {
                return new WheelCrosshair(WheelCrosshair.Kind.BLOCK, block.getBlock().getName());
            }
        }
        return WheelCrosshair.NOTHING;
    }
}
