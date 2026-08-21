package com.dorosz.dropzone.entity;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.CompanionFollowGoal;
import com.dorosz.dropzone.ai.CompanionWanderGoal;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.client.gui.CompanionModeScreen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * M1 + behavior-mode pass: uses CompanionPathNavigation (still behaviorally vanilla-equivalent
 * - see that class), and a CompanionMode (FOLLOW/STAY/WANDER, see that enum) selected via a
 * right-click "dialogue" (CompanionModeScreen) rather than a bare sit toggle. isOrderedToSit()
 * is still what actually drives vanilla's SitWhenOrderedToGoal under the hood - applyMode()
 * just keeps it in sync with the chosen mode so we get that goal for free.
 *
 * Follow-up milestones (see plan):
 *   - M2: parkour movement types in CompanionNodeEvaluator + PathExecutionController
 *   - M3/M4: combat goals (CompanionAttackGoal, CompanionTargetGoal, DefendOwnerGoal, GuardPositionGoal)
 *   - Later: real taming item/ritual (currently: free instant-tame on interact, a dev stand-in),
 *     a GUARD mode (guard-post position + goal), Brain-based chores/sleep
 */
public class CompanionEntity extends TamableAnimal {

    /**
     * Max blocks the companion will voluntarily drop while pathfinding (used by
     * CompanionNodeEvaluator's descending-jump/shortcut candidates and by the
     * getMaxFallDistance() override below) - real fall damage in vanilla only starts past 3
     * blocks, so this is "however far it can drop and land clean," not a tuned guess.
     *
     * Explicitly owned here rather than relying on the inherited Mob.getMaxFallDistance()
     * default (which happens to also be 3 right now, but only while the mob has no combat
     * target - Mob computes a health/difficulty-scaled value once a target is set, meant for
     * "how reckless is this mob willing to be mid-fight"). Pathfinding shortcuts should stay
     * conservative regardless of combat state, so this is pinned to a real constant instead of
     * inheriting behavior that's coincidentally right today but would silently drift once M3/M4
     * combat gives the companion a target.
     */
    public static final int SAFE_FALL_HEIGHT = 3;

    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);

    public CompanionEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                // Bounds both the pathfinding search region (PathNavigation sizes it off this)
                // and how far a target can be for goals like CompanionFollowGoal to even
                // consider engaging - 32 was plausibly too tight for a large built course.
                // Vanilla's own teleport-to-owner safety net (inherited via FollowOwnerGoal)
                // separately kicks in at just 12 blocks regardless of this value, so this mainly
                // matters for "can the search itself even see that far", not the teleport rescue.
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MODE, CompanionMode.WANDER.ordinal());
    }

    public CompanionMode getMode() {
        int ordinal = this.entityData.get(DATA_MODE);
        CompanionMode[] modes = CompanionMode.values();
        return ordinal >= 0 && ordinal < modes.length ? modes[ordinal] : CompanionMode.WANDER;
    }

    public void setMode(CompanionMode mode) {
        this.entityData.set(DATA_MODE, mode.ordinal());
        // Keep vanilla's own sit machinery (SitWhenOrderedToGoal, unableToMoveToOwner()) in
        // sync with the mode rather than duplicating "stand still" logic ourselves.
        this.setOrderedToSit(mode == CompanionMode.STAY);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new CompanionPathNavigation(this, level);
    }

    @Override
    public int getMaxFallDistance() {
        return SAFE_FALL_HEIGHT;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(2, new CompanionFollowGoal(this, 1.0D, 3.0F, 1.5F));
        this.goalSelector.addGoal(5, new CompanionWanderGoal(this, 1.0D));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.isEmpty()) {
            return super.mobInteract(player, hand);
        }

        if (!this.isTame()) {
            if (!this.level().isClientSide()) {
                this.tame(player);
                this.setMode(CompanionMode.FOLLOW);
                player.displayClientMessage(Component.literal("Companion is now following you."), true);
            }
            return InteractionResult.SUCCESS;
        }

        if (this.isOwnedBy(player)) {
            // CompanionModeScreen is client-only; referencing it from this common class is safe
            // here specifically because the call is behind isClientSide() - the JVM never
            // resolves/loads the class on a branch that doesn't execute, so a dedicated server
            // (which lacks Screen/Minecraft entirely) never touches it. Don't call it unguarded.
            if (this.level().isClientSide()) {
                CompanionModeScreen.open(this);
            }
            return InteractionResult.SUCCESS;
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Mode", this.getMode().name());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Mode")) {
            try {
                this.setMode(CompanionMode.valueOf(tag.getString("Mode")));
            } catch (IllegalArgumentException ignored) {
                this.setMode(CompanionMode.WANDER);
            }
        }
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        // The companion is not a breedable animal - no offspring possible.
        return null;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        // No feeding/breeding item for now - revisit once a real taming flow is designed.
        return false;
    }
}
