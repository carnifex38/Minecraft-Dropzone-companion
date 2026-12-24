package com.dorosz.dropzone.entity;

import java.util.Optional;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.sparring.SparringTalents;
import com.dorosz.dropzone.sparring.SparringArena;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity;
import com.dorosz.dropzone.sparring.SparringPhase;
import com.dorosz.dropzone.sparring.SparringRole;
import com.dorosz.dropzone.sparring.SparringRules;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class CompanionSparring {
    private static final String TAG = "Sparring";
    private static final int CHECKS_ITS_BELL_EVERY_TICKS = 20;

    private final CompanionEntity companion;
    @Nullable
    private BlockPos bellPos;
    @Nullable
    private BlockPos padPos;
    private int side;
    private SparringArena arena = SparringArena.DEFAULT;
    @Nullable
    private BlockPos arenaCentre;
    private boolean fighting;
    private SparringTalents talents = SparringTalents.ALL;
    private boolean committedToAMatch;
    @Nullable
    private SparringRole role;
    private CompanionMode previousMode = CompanionMode.WANDER;
    @Nullable
    private BlockPos previousStayPost;
    @Nullable
    private BlockPos previousWanderAnchor;
    private boolean changingModeItself;
    @Nullable
    private BlockPos watchedBell;
    @Nullable
    private Vec3 watchSpot;
    private int excitedHops;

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
        if (this.bellPos == null) {
            return false;
        }
        Vec3 fromTheCentre = entity.position().subtract(Vec3.atBottomCenterOf(this.arenaCentre()));
        return Math.abs(fromTheCentre.y) <= SparringRules.BELL_RADIUS
                && this.arena.contains(fromTheCentre.x, fromTheCentre.z, SparringRules.RING_LEASH_MARGIN);
    }

    public BlockPos arenaCentre() {
        return this.arenaCentre != null ? this.arenaCentre : this.bellPos;
    }

    public int movementReach() {
        return (int) Math.ceil(this.arena.furthestPointFromTheCentre());
    }

    public void enlist(BlockPos bell, BlockPos pad, int padSide, SparringArena arenaOfTheBell, BlockPos centreOfTheArena) {
        this.stopWatching();
        if (this.bellPos == null) {
            this.previousMode = this.companion.getMode();
            this.previousStayPost = this.companion.getStayPost().orElse(null);
            this.previousWanderAnchor = this.companion.wanderAnchor();
        }
        this.bellPos = bell.immutable();
        this.padPos = pad.immutable();
        this.side = padSide;
        this.arena = arenaOfTheBell;
        this.arenaCentre = centreOfTheArena.immutable();
        this.fighting = false;
        this.committedToAMatch = false;
        this.refreshRole();
        this.changeModeItself(() -> {
            this.companion.holdAt(this.padPos);
            this.companion.setOrderedToSit(false);
        });
    }

    public boolean isCommittedToAMatch() {
        return this.committedToAMatch;
    }

    public SparringTalents talentsInForce() {
        return this.bellPos != null && this.committedToAMatch ? this.talents : SparringTalents.ALL;
    }

    public void takeTalentsRule(SparringTalents rule) {
        if (this.bellPos != null) {
            this.talents = rule;
        }
    }

    public void takeSide(int combatSide) {
        if (this.bellPos != null) {
            this.side = combatSide;
            this.refreshRole();
        }
    }

    public void commitToTheMatch() {
        if (this.bellPos != null) {
            this.committedToAMatch = true;
        }
    }

    public void salute(Vec3 towards) {
        this.companion.lookAt(EntityAnchorArgument.Anchor.EYES, towards);
        this.companion.getLookControl().setLookAt(towards.x, towards.y, towards.z);
    }

    public void beginFighting() {
        if (this.bellPos == null) {
            return;
        }
        this.committedToAMatch = true;
        this.fighting = true;
        this.refreshRole();
        this.companion.setOrderedToSit(false);
        this.companion.setTarget(null);
    }

    public void rest() {
        if (this.bellPos == null) {
            return;
        }
        this.fighting = false;
        this.refreshRole();
        this.companion.setTarget(null);
        this.companion.getNavigation().stop();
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
        if (this.fighting || this.committedToAMatch) {
            return false;
        }
        this.forget();
        return true;
    }

    public boolean isWatching() {
        return this.watchedBell != null;
    }

    public Optional<BlockPos> watchedBell() {
        return Optional.ofNullable(this.watchedBell);
    }

    public Optional<Vec3> watchSpot() {
        return Optional.ofNullable(this.watchSpot);
    }

    public void watch(BlockPos bell, Vec3 spot) {
        this.watchedBell = bell.immutable();
        this.watchSpot = spot;
    }

    public void stopWatching() {
        this.watchedBell = null;
        this.watchSpot = null;
    }

    public boolean isWatchingAFightInFullSwing() {
        return this.watchedBell != null
                && this.companion.level().isLoaded(this.watchedBell)
                && this.companion.level().getBlockEntity(this.watchedBell) instanceof SparringBellBlockEntity bell
                && bell.phase() == SparringPhase.RUNNING;
    }

    public boolean hopWithExcitement() {
        if (this.watchedBell == null || this.companion.getTarget() != null || !this.companion.onGround()) {
            return false;
        }
        this.companion.getJumpControl().jump();
        this.excitedHops++;
        return true;
    }

    public int excitedHops() {
        return this.excitedHops;
    }

    public void cheer() {
        if (this.watchedBell == null || this.companion.getTarget() != null) {
            return;
        }
        this.companion.swing(InteractionHand.MAIN_HAND, true);
        if (this.companion.onGround()) {
            this.companion.getJumpControl().jump();
        }
    }

    private void checkTheMatchItWatches() {
        Level level = this.companion.level();
        if (this.watchedBell == null || !level.isLoaded(this.watchedBell)) {
            return;
        }
        if (!(level.getBlockEntity(this.watchedBell) instanceof SparringBellBlockEntity bell) || !bell.isWatchedBy(this.companion.getUUID())) {
            this.stopWatching();
        }
    }

    void tick() {
        if (this.companion.tickCount % CHECKS_ITS_BELL_EVERY_TICKS != 0) {
            return;
        }
        this.checkTheMatchItWatches();
        if (this.bellPos == null) {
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
        tag.putString("ArenaShape", this.arena.shape().name());
        tag.putInt("ArenaSize", this.arena.size());
        tag.put("ArenaCentre", NbtUtils.writeBlockPos(this.arenaCentre()));
        tag.putBoolean("Fighting", this.fighting);
        tag.putBoolean("Committed", this.committedToAMatch);
        tag.putString("Talents", this.talents.name());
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
        this.talents = tag.contains("Talents") ? SparringTalents.byName(tag.getString("Talents")) : SparringTalents.ALL;
        this.arenaCentre = NbtUtils.readBlockPos(tag, "ArenaCentre").orElse(null);
        this.arena = tag.contains("ArenaSize")
                ? new SparringArena(SparringArena.Shape.byName(tag.getString("ArenaShape")), tag.getInt("ArenaSize"))
                : new SparringArena(SparringArena.Shape.CIRCLE, SparringArena.MAX_SIZE);
        this.fighting = tag.getBoolean("Fighting");
        this.committedToAMatch = this.fighting || tag.getBoolean("Committed");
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
        this.arena = SparringArena.DEFAULT;
        this.arenaCentre = null;
        this.fighting = false;
        this.committedToAMatch = false;
        this.role = null;
        this.previousStayPost = null;
        this.previousWanderAnchor = null;
    }

    private void refreshRole() {
        this.role = this.bellPos == null ? null : new SparringRole(this.bellPos, this.side, this.fighting);
    }
}
