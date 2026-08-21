package com.dorosz.dropzone.entity;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionFollowGoal;
import com.dorosz.dropzone.ai.CompanionWanderGoal;
import com.dorosz.dropzone.ai.combat.CompanionAssistOwnerGoal;
import com.dorosz.dropzone.ai.combat.CompanionDefendOwnerGoal;
import com.dorosz.dropzone.ai.combat.CompanionHuntHostilesGoal;
import com.dorosz.dropzone.ai.combat.CompanionSelfDefenseGoal;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.client.gui.CompanionScreen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * M1 + behavior-mode pass: uses CompanionPathNavigation (still behaviorally vanilla-equivalent
 * - see that class), and a CompanionMode (FOLLOW/STAY/WANDER, see that enum) selected via a
 * right-click "dialogue" (CompanionScreen) rather than a bare sit toggle. isOrderedToSit()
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
    private static final EntityDataAccessor<Integer> DATA_STANCE =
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
        // REACTIVE (not PASSIVE) is the default so a freshly tamed companion behaves like a
        // vanilla tamed wolf out of the box - matches the temperament Peter explicitly asked
        // for as the baseline ("I like reactive").
        builder.define(DATA_STANCE, CombatStance.REACTIVE.ordinal());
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

    public CombatStance getStance() {
        int ordinal = this.entityData.get(DATA_STANCE);
        CombatStance[] stances = CombatStance.values();
        return ordinal >= 0 && ordinal < stances.length ? stances[ordinal] : CombatStance.REACTIVE;
    }

    public void setStance(CombatStance stance) {
        this.entityData.set(DATA_STANCE, stance.ordinal());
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
    public void aiStep() {
        // LivingEntity.swing() sets `swinging = true` and broadcasts the animation packet to
        // nearby clients just fine for ANY LivingEntity (verified via decompiled source) - but
        // swingTime never actually advances toward a visible pose unless something calls
        // updateSwingTime() every tick, and vanilla only wires that up for Player/RemotePlayer
        // and (via this exact aiStep() override) Monster - not Mob/TamableAnimal generically.
        // Confirmed by grepping every decompiled file for real call sites: exactly those three
        // classes call it, nothing in the Mob/PathfinderMob/TamableAnimal chain does. Explains
        // the reported symptom precisely: doHurtTarget() and the swing packet both fire fine
        // (damage lands, debugcombat logs an attack), but HumanoidModel's attackTime-driven arm
        // swing pose never progresses because attackAnim itself never moves off 0. Mirrors
        // Monster.aiStep()'s exact fix - same call, same position, before super.aiStep().
        this.updateSwingTime();
        super.aiStep();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        // Priority 2, ahead of CompanionFollowGoal (now 3) - whenever this goal has a target to
        // chase (only ever set by the stance-gated target-selector goals below), it preempts
        // ordinary following/wandering for the shared MOVE/LOOK flags, same relative ordering
        // vanilla's own Wolf uses (MeleeAttackGoal(5) < FollowOwnerGoal(6)). No stance check
        // needed here: if PASSIVE means no target-selector goal ever calls setTarget(...), this
        // goal's own canUse() (which requires mob.getTarget() != null) naturally never fires -
        // one gate to keep in sync, not two.
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(3, new CompanionFollowGoal(this, 1.0D, 3.0F, 1.5F));
        this.goalSelector.addGoal(5, new CompanionWanderGoal(this, 1.0D));

        // Ordered to match vanilla Wolf's own target-selector priority (defend owner > assist
        // owner > self-defense > proactive hunting) - see each class's own javadoc for which
        // CombatStance tier activates it.
        this.targetSelector.addGoal(1, new CompanionDefendOwnerGoal(this));
        this.targetSelector.addGoal(2, new CompanionAssistOwnerGoal(this));
        this.targetSelector.addGoal(3, new CompanionSelfDefenseGoal(this).setAlertOthers());
        this.targetSelector.addGoal(4, new CompanionHuntHostilesGoal(this));
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        // Refuse to fight other tamed animals regardless of whose pet they are - a cheap,
        // defense-in-depth safety net against friendly fire (matches vanilla Wolf's own
        // override of this exact method). TamableAnimal.canAttack() already refuses to target
        // the owner specifically; this covers the broader "don't attack someone's pet" case.
        return !(target instanceof TamableAnimal tamed && tamed.isTame());
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        // Logged (gated behind /dropzone debugcombat) because, unlike the pathfinding work,
        // combat has no in-game visual debug tooling yet - when a stance/goal doesn't seem to
        // be doing anything, the first real question is always "did any target-selector goal
        // even acquire a target at all", which this answers directly instead of guessing from
        // in-game behavior alone.
        if (DebugSettings.isCombatDebugEnabled() && target != this.getTarget()) {
            Dropzone.LOGGER.info(
                    "[dropzone] combat target changed: {} -> {} (stance={})",
                    this.getTarget(), target, this.getStance()
            );
        }
        super.setTarget(target);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean landed = super.doHurtTarget(target);
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] combat attack: target={} landed={} attackDamage={}",
                    target, landed, this.getAttributeValue(Attributes.ATTACK_DAMAGE)
            );
        }
        return landed;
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
            // CompanionScreen is client-only; referencing it from this common class is safe
            // here specifically because the call is behind isClientSide() - the JVM never
            // resolves/loads the class on a branch that doesn't execute, so a dedicated server
            // (which lacks Screen/Minecraft entirely) never touches it. Don't call it unguarded.
            if (this.level().isClientSide()) {
                CompanionScreen.open(this);
            }
            return InteractionResult.SUCCESS;
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Mode", this.getMode().name());
        tag.putString("Stance", this.getStance().name());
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
        if (tag.contains("Stance")) {
            try {
                this.setStance(CombatStance.valueOf(tag.getString("Stance")));
            } catch (IllegalArgumentException ignored) {
                this.setStance(CombatStance.REACTIVE);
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
