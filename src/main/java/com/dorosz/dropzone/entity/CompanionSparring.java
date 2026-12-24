package com.dorosz.dropzone.entity;

import java.util.Optional;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity;
import com.dorosz.dropzone.sparring.SparringRole;
import com.dorosz.dropzone.sparring.SparringRules;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class CompanionSparring {
    private static final String TAG = "Sparring";
    private static final int CHECKS_ITS_BELL_EVERY_TICKS = 20;
    private static final double RING_REACH = SparringRules.BELL_RADIUS + SparringRules.RING_LEASH_MARGIN;

    private final CompanionEntity companion;
    @Nullable
    private BlockPos bellPos;
    @Nullable
    private BlockPos padPos;
    private int side;
    private boolean fighting;
    @Nullable
    private SparringRole role;
    private CompanionMode previousMode = CompanionMode.WANDER;
    @Nullable
    private BlockPos previousStayPost;
    @Nullable
    private BlockPos previousWanderAnchor;
    private boolean changingModeItself;

    CompanionSparring(CompanionEntity companion) {
        this.companion = companion;
    }

    public boolean isEnlisted() {
        return this.bellPos != null;
    }

    public boolean isEnlistedAt(BlockPos bell) {
        return bell.equals(this.bellPos);
    }

    public boolean isFighting() {
        return this.fighting;
    }

    @Nullable
    public SparringRole role() {
        return this.role;
    }

    public Optional<BlockPos> bellPos() {
        return Optional.ofNullable(this.bellPos);
    }

    public Optional<BlockPos> padPos() {
        return Optional.ofNullable(this.padPos);
    }

    public CompanionMode modeToReturnTo() {
        return this.previousMode;
    }

    public boolean isInsideTheRing(Entity entity) {
        return this.bellPos != null && entity.position().distanceToSqr(Vec3.atCenterOf(this.bellPos)) <= RING_REACH * RING_REACH;
    }

    public void enlist(BlockPos bell, BlockPos pad, int padSide) {
        if (this.bellPos == null) {
            this.previousMode = this.companion.getMode();
            this.previousStayPost = this.companion.getStayPost().orElse(null);
            this.previousWanderAnchor = this.companion.wanderAnchor();
        }
        this.bellPos = bell.immutable();
        this.padPos = pad.immutable();
        this.side = padSide;
        this.fighting = false;
        this.refreshRole();
        this.changeModeItself(() -> {
            this.companion.holdAt(this.padPos);
            this.companion.setOrderedToSit(false);
        });
    }

    public void beginFighting() {
        if (this.bellPos == null) {
            return;
        }
        this.fighting = true;
        this.refreshRole();
        this.companion.setOrderedToSit(false);
        this.companion.setTarget(null);
    }

    public void leave(boolean restoreHealth) {
        if (this.bellPos == null) {
            return;
        }
        CompanionMode mode = this.previousMode;
        BlockPos stayPost = this.previousStayPost;
        BlockPos wanderAnchor = this.previousWanderAnchor;
        this.forget();
        this.companion.setTarget(null);
        this.companion.getNavigation().stop();
        this.changeModeItself(() -> this.returnTo(mode, stayPost, wanderAnchor));
        if (restoreHealth && this.companion.isAlive()) {
            this.companion.setHealth(this.companion.getMaxHealth());
        }
    }

    public void forfeit() {
        if (this.bellPos == null) {
            return;
        }
        this.forget();
        this.companion.setTarget(null);
    }

    boolean letsTheModeChange() {
        if (this.changingModeItself || this.bellPos == null) {
            return true;
        }
        if (this.fighting) {
            return false;
        }
        this.forget();
        return true;
    }

    void tick() {
        if (this.bellPos == null || this.companion.tickCount % CHECKS_ITS_BELL_EVERY_TICKS != 0) {
            return;
        }
        Level level = this.companion.level();
        if (!level.isLoaded(this.bellPos)) {
            return;
        }
        if (!(level.getBlockEntity(this.bellPos) instanceof SparringBellBlockEntity bell) || !bell.hasOnTheBoard(this.companion.getUUID())) {
            this.leave(false);
        }
    }

    void save(CompoundTag companionTag) {
        if (this.bellPos == null || this.padPos == null) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Bell", NbtUtils.writeBlockPos(this.bellPos));
        tag.put("Pad", NbtUtils.writeBlockPos(this.padPos));
        tag.putInt("Side", this.side);
        tag.putBoolean("Fighting", this.fighting);
        tag.putString("PreviousMode", this.previousMode.name());
        if (this.previousStayPost != null) {
            tag.put("PreviousStayPost", NbtUtils.writeBlockPos(this.previousStayPost));
        }
        if (this.previousWanderAnchor != null) {
            tag.put("PreviousWanderAnchor", NbtUtils.writeBlockPos(this.previousWanderAnchor));
        }
        companionTag.put(TAG, tag);
    }

    void load(CompoundTag companionTag) {
        this.forget();
        if (!companionTag.contains(TAG)) {
            return;
        }
        CompoundTag tag = companionTag.getCompound(TAG);
        Optional<BlockPos> bell = NbtUtils.readBlockPos(tag, "Bell");
        Optional<BlockPos> pad = NbtUtils.readBlockPos(tag, "Pad");
        if (bell.isEmpty() || pad.isEmpty()) {
            return;
        }
        this.bellPos = bell.get();
        this.padPos = pad.get();
        this.side = tag.getInt("Side");
        this.fighting = tag.getBoolean("Fighting");
        try {
            this.previousMode = CompanionMode.valueOf(tag.getString("PreviousMode"));
        } catch (IllegalArgumentException ignored) {
            this.previousMode = CompanionMode.WANDER;
        }
        this.previousStayPost = NbtUtils.readBlockPos(tag, "PreviousStayPost").orElse(null);
        this.previousWanderAnchor = NbtUtils.readBlockPos(tag, "PreviousWanderAnchor").orElse(null);
        this.refreshRole();
        this.companion.setOrderedToSit(false);
    }

    private void returnTo(CompanionMode mode, @Nullable BlockPos stayPost, @Nullable BlockPos wanderAnchor) {
        if (mode == CompanionMode.FOLLOW && !this.hasRoomInTheParty()) {
            this.companion.setMode(CompanionMode.STAY);
            return;
        }
        if (mode == CompanionMode.STAY && stayPost != null) {
            this.companion.holdAt(stayPost);
            return;
        }
        this.companion.setMode(mode);
        if (mode == CompanionMode.WANDER && wanderAnchor != null) {
            this.companion.restoreWanderAnchor(wanderAnchor);
        }
    }

    private boolean hasRoomInTheParty() {
        MinecraftServer server = this.companion.getServer();
        UUID ownerId = this.companion.getOwnerUUID();
        return server == null || ownerId == null || CompanionParty.hasRoomFor(server, ownerId, this.companion.getUUID());
    }

    private void changeModeItself(Runnable change) {
        this.changingModeItself = true;
        try {
            change.run();
        } finally {
            this.changingModeItself = false;
        }
    }

    private void forget() {
        this.bellPos = null;
        this.padPos = null;
        this.side = 0;
        this.fighting = false;
        this.role = null;
        this.previousStayPost = null;
        this.previousWanderAnchor = null;
    }

    private void refreshRole() {
        this.role = this.bellPos == null ? null : new SparringRole(this.bellPos, this.side, this.fighting);
    }
}
