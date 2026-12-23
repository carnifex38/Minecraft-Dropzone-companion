package com.dorosz.dropzone.ai.rescue;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.mining.CompanionMiningController;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.CompanionDimensionTravel;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class CompanionPitRescueGoal extends Goal {
    public static final int CHECK_INTERVAL_TICKS = 40;
    public static final int CONFINED_BEFORE_DIGGING_TICKS = 200;
    public static final int CONFINED_BEFORE_GIVING_UP_ON_DIGGING_TICKS = 600;
    public static final int CONFINED_BEFORE_ANY_TELEPORT_TICKS = 2400;
    public static final int DIG_BUDGET_BLOCKS = 16;
    private static final int FREE_BEFORE_FORGETTING_THE_BUDGET_TICKS = 1200;
    private static final int TELEPORT_RETRY_TICKS = 200;
    private static final int NOT_ON_GROUND_RETRY_TICKS = 5;
    private static final int WALK_REORDER_TICKS = 10;
    private static final int WALK_OUT_TICKS = 400;
    private static final double WALK_OUT_ARRIVED_HORIZONTAL_SQR = 1.0D;
    private static final double WALK_OUT_ARRIVED_VERTICAL = 1.6D;
    private static final int SWING_INTERVAL_TICKS = 5;
    private static final double DIG_REACH_SQR = 4.0D * 4.0D;
    private static final int OWNER_CELL_VERTICAL_SLACK = 1;
    private static final long NONE = -1L;

    private enum Action { NONE, DIG, WALK_OUT, TELEPORT }

    private final CompanionEntity companion;
    private long confinedSinceTick = NONE;
    private long freeSinceTick = NONE;
    private long nextCheckTick;
    private long teleportRetryAtTick;
    private long nextWalkOrderTick;
    private int blocksDug;
    private boolean noDiggingRoute;
    @Nullable
    private EscapePlanner.DigStep step;
    private int digIndex;
    private int digProgressTicks;
    private int digNeededTicks;
    @Nullable
    private BlockPos crackedBlock;
    @Nullable
    private BlockPos exitCell;
    @Nullable
    private BlockPos walkOutTarget;
    private long walkOutDeadlineTick;

    public CompanionPitRescueGoal(CompanionEntity companion) {
        this.companion = companion;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        this.refreshConfinement();
        return this.nextAction() != Action.NONE;
    }

    @Override
    public boolean canContinueToUse() {
        this.refreshConfinement();
        return this.nextAction() != Action.NONE;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.forgetCurrentStep();
    }

    @Override
    public void stop() {
        this.forgetCurrentStep();
        this.companion.getNavigation().stop();
    }

    @Override
    public void tick() {
        this.refreshConfinement();
        Action action = this.nextAction();
        if (action == Action.TELEPORT) {
            this.teleportOut();
        } else if (action == Action.WALK_OUT) {
            this.walkOut();
        } else if (action == Action.DIG && this.companion.level() instanceof ServerLevel level) {
            this.dig(level);
        }
    }

    private long confinedForTicks() {
        return this.confinedSinceTick == NONE ? 0L : this.companion.tickCount - this.confinedSinceTick;
    }

    private Action nextAction() {
        if (this.walkOutTarget != null && this.companion.tickCount < this.walkOutDeadlineTick) {
            return Action.WALK_OUT;
        }
        if (this.confinedSinceTick == NONE) {
            return Action.NONE;
        }
        long confinedFor = this.confinedForTicks();
        boolean canDig = this.canDig();
        if (confinedFor >= CONFINED_BEFORE_ANY_TELEPORT_TICKS
                || (!canDig && confinedFor >= CONFINED_BEFORE_GIVING_UP_ON_DIGGING_TICKS)) {
            return this.companion.tickCount >= this.teleportRetryAtTick ? Action.TELEPORT : Action.NONE;
        }
        return canDig && confinedFor >= CONFINED_BEFORE_DIGGING_TICKS ? Action.DIG : Action.NONE;
    }

    private boolean canDig() {
        return !this.noDiggingRoute && this.blocksDug < DIG_BUDGET_BLOCKS && this.companion.hasToolType(PickaxeItem.class);
    }

    private void refreshConfinement() {
        long now = this.companion.tickCount;
        if (now < this.nextCheckTick) {
            return;
        }
        this.nextCheckTick = now + CHECK_INTERVAL_TICKS;
        if (!(this.companion.level() instanceof ServerLevel level) || this.isIneligible()) {
            this.endEpisode();
            return;
        }
        if (!this.companion.onGround()) {
            this.nextCheckTick = now + NOT_ON_GROUND_RETRY_TICKS;
            return;
        }
        PocketExplorer.Result reachable = PocketExplorer.explore(level, this.companion.blockPosition(), Set.of(), this.cellsBesideTheFollowedOwner());
        if (!reachable.escaped()) {
            if (this.confinedSinceTick == NONE) {
                this.confinedSinceTick = now;
                Dropzone.LOGGER.info("[dropzone-rescue] {} is confined at {} with no way out", this.companion.getUUID(), this.companion.blockPosition());
            }
            this.freeSinceTick = NONE;
            return;
        }
        if (reachable.reached() != null) {
            this.exitCell = null;
        } else if (this.confinedSinceTick != NONE) {
            this.beginWalkingOut();
        }
        this.confinedSinceTick = NONE;
        this.noDiggingRoute = false;
        this.forgetCurrentStep();
        if (this.freeSinceTick == NONE) {
            this.freeSinceTick = now;
        } else if (now - this.freeSinceTick >= FREE_BEFORE_FORGETTING_THE_BUDGET_TICKS) {
            this.blocksDug = 0;
        }
    }

    private Predicate<BlockPos> cellsBesideTheFollowedOwner() {
        if (this.companion.getMode() != CompanionMode.FOLLOW
                || !(this.companion.getOwner() instanceof ServerPlayer owner)
                || owner.isSpectator()) {
            return cell -> false;
        }
        BlockPos ownerBlock = owner.blockPosition();
        return cell -> cell.getX() == ownerBlock.getX()
                && cell.getZ() == ownerBlock.getZ()
                && Math.abs(cell.getY() - ownerBlock.getY()) <= OWNER_CELL_VERTICAL_SLACK;
    }

    private boolean isIneligible() {
        return this.companion.getMode() == CompanionMode.STAY
                || this.companion.isSleeping()
                || this.companion.isPassenger()
                || this.companion.isDeadOrDying()
                || this.companion.getTarget() != null
                || this.companion.getMiningState().activeSiteTask() != null;
    }

    private void endEpisode() {
        this.confinedSinceTick = NONE;
        this.freeSinceTick = NONE;
        this.noDiggingRoute = false;
        this.blocksDug = 0;
        this.exitCell = null;
        this.walkOutTarget = null;
        this.forgetCurrentStep();
    }

    private void beginWalkingOut() {
        if (this.exitCell != null && this.blocksDug > 0) {
            this.walkOutTarget = this.exitCell;
            this.walkOutDeadlineTick = this.companion.tickCount + WALK_OUT_TICKS;
        }
        this.exitCell = null;
    }

    private void walkOut() {
        BlockPos target = this.walkOutTarget;
        if (target == null) {
            return;
        }
        double horizontalSqr = this.companion.position().subtract(Vec3.atBottomCenterOf(target)).horizontalDistanceSqr();
        double vertical = Math.abs(this.companion.getY() - target.getY());
        if (horizontalSqr <= WALK_OUT_ARRIVED_HORIZONTAL_SQR && vertical <= WALK_OUT_ARRIVED_VERTICAL) {
            this.walkOutTarget = null;
            this.companion.getNavigation().stop();
            return;
        }
        this.walkTo(target);
    }

    private void forgetCurrentStep() {
        if (this.crackedBlock != null && this.companion.level() instanceof ServerLevel level) {
            level.destroyBlockProgress(this.companion.getId(), this.crackedBlock, -1);
        }
        this.crackedBlock = null;
        this.step = null;
        this.digIndex = 0;
        this.digProgressTicks = 0;
        this.digNeededTicks = 0;
    }

    private void dig(ServerLevel level) {
        if (this.step == null && !this.planNextStep(level)) {
            return;
        }
        EscapePlanner.DigStep currentStep = this.step;
        if (currentStep == null) {
            return;
        }
        BlockPos target = this.nextBlockToDig(level, currentStep);
        if (target == null) {
            this.forgetCurrentStep();
            return;
        }
        if (this.companion.getEyePosition().distanceToSqr(Vec3.atCenterOf(target)) > DIG_REACH_SQR) {
            this.walkTo(currentStep.standAt());
            return;
        }
        this.companion.getNavigation().stop();
        this.companion.getLookControl().setLookAt(Vec3.atCenterOf(target));
        if (this.digNeededTicks == 0) {
            this.digNeededTicks = CompanionMiningController.ticksToDigForRescue(this.companion, level, target);
        }
        this.digProgressTicks++;
        if (this.digProgressTicks % SWING_INTERVAL_TICKS == 1) {
            this.companion.swing(InteractionHand.MAIN_HAND);
        }
        this.crackedBlock = target;
        level.destroyBlockProgress(this.companion.getId(), target, Math.min(9, this.digProgressTicks * 10 / this.digNeededTicks));
        if (this.digProgressTicks < this.digNeededTicks) {
            return;
        }
        level.destroyBlockProgress(this.companion.getId(), target, -1);
        this.crackedBlock = null;
        if (!CompanionMiningController.digBlockForRescue(this.companion, level, target)) {
            Dropzone.LOGGER.info("[dropzone-rescue] {} could not break {} so digging out is off", this.companion.getUUID(), target);
            this.noDiggingRoute = true;
            this.forgetCurrentStep();
            return;
        }
        this.blocksDug++;
        this.digIndex++;
        this.digProgressTicks = 0;
        this.digNeededTicks = 0;
        Dropzone.LOGGER.info("[dropzone-rescue] {} dug {} ({} of {} blocks)", this.companion.getUUID(), target, this.blocksDug, DIG_BUDGET_BLOCKS);
    }

    @Nullable
    private BlockPos nextBlockToDig(ServerLevel level, EscapePlanner.DigStep currentStep) {
        List<BlockPos> blocks = currentStep.blocks();
        while (this.digIndex < blocks.size()) {
            BlockPos candidate = blocks.get(this.digIndex);
            BlockState state = level.getBlockState(candidate);
            if (!state.isAir() && EscapePlanner.isSafeToDig(level, candidate)) {
                return candidate;
            }
            if (state.isAir()) {
                this.digIndex++;
            } else {
                return null;
            }
        }
        return null;
    }

    private boolean planNextStep(ServerLevel level) {
        PocketExplorer.Result pocket = PocketExplorer.explore(level, this.companion.blockPosition(), Set.of(), cell -> false);
        if (pocket.escaped()) {
            this.beginWalkingOut();
            this.confinedSinceTick = NONE;
            return false;
        }
        Optional<EscapePlanner.DigStep> planned = EscapePlanner.planNextStep(level, this.companion.blockPosition(), pocket.cells());
        if (planned.isEmpty()) {
            Dropzone.LOGGER.info("[dropzone-rescue] {} has no way to dig out of a pocket of {} cells", this.companion.getUUID(), pocket.cells().size());
            this.noDiggingRoute = true;
            return false;
        }
        this.step = planned.get();
        this.exitCell = planned.get().exit();
        this.digIndex = 0;
        this.digProgressTicks = 0;
        this.digNeededTicks = 0;
        return true;
    }

    private void walkTo(BlockPos standAt) {
        if (this.companion.tickCount >= this.nextWalkOrderTick) {
            this.nextWalkOrderTick = this.companion.tickCount + WALK_REORDER_TICKS;
            this.companion.getNavigation().moveTo(standAt.getX() + 0.5D, standAt.getY(), standAt.getZ() + 0.5D, 1.0D);
        }
    }

    private void teleportOut() {
        if (!(this.companion.level() instanceof ServerLevel level)) {
            return;
        }
        this.forgetCurrentStep();
        this.companion.getNavigation().stop();
        ServerPlayer owner = this.companion.getOwner() instanceof ServerPlayer player ? player : null;
        Vec3 before = this.companion.position();
        boolean toOwner = this.companion.getMode() == CompanionMode.FOLLOW && owner != null;
        CompanionEntity arrived = toOwner ? this.travelToOwner(owner) : this.travelHome(level);
        if (arrived == null) {
            arrived = toOwner ? this.travelHome(level) : this.travelToOwner(owner);
            toOwner = !toOwner;
        }
        if (arrived == null) {
            Dropzone.LOGGER.warn("[dropzone-rescue] {} is confined at {} and there is nowhere safe to send her", this.companion.getUUID(), this.companion.blockPosition());
            this.teleportRetryAtTick = this.companion.tickCount + TELEPORT_RETRY_TICKS;
            return;
        }
        Dropzone.LOGGER.info("[dropzone-rescue] {} was sent {} after {} ticks confined", arrived.getUUID(), toOwner ? "to her owner" : "home", this.confinedForTicks());
        CompanionDimensionTravel.playTeleportEffects(level, before);
        CompanionDimensionTravel.playTeleportEffects((ServerLevel) arrived.level(), arrived.position());
        if (owner != null) {
            owner.displayClientMessage(Component.translatable(toOwner ? "dropzone.message.pit_rescue_to_owner" : "dropzone.message.pit_rescue_home", arrived.getDisplayName()), false);
        }
        this.endEpisode();
    }

    @Nullable
    private CompanionEntity travelToOwner(@Nullable ServerPlayer owner) {
        if (owner == null || !(owner.level() instanceof ServerLevel ownerLevel)) {
            return null;
        }
        return CompanionDimensionTravel.travelTo(this.companion, ownerLevel, owner.blockPosition());
    }

    @Nullable
    private CompanionEntity travelHome(ServerLevel level) {
        Optional<BlockPos> homePos = this.companion.getHomePos();
        if (homePos.isEmpty() || this.companion.getHomeDimension() == null) {
            return null;
        }
        ServerLevel homeLevel = level.getServer().getLevel(this.companion.getHomeDimension());
        if (homeLevel == null || !homeLevel.hasChunkAt(homePos.get())) {
            return null;
        }
        return CompanionDimensionTravel.travelTo(this.companion, homeLevel, homePos.get());
    }
}
