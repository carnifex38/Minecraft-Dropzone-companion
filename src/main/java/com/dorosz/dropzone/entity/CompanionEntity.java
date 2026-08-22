package com.dorosz.dropzone.entity;

import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionFollowGoal;
import com.dorosz.dropzone.ai.CompanionWanderGoal;
import com.dorosz.dropzone.ai.combat.CompanionAssistOwnerGoal;
import com.dorosz.dropzone.ai.combat.CompanionDefendOwnerGoal;
import com.dorosz.dropzone.ai.combat.CompanionEquipmentUpgradeGoal;
import com.dorosz.dropzone.ai.combat.CompanionHuntHostilesGoal;
import com.dorosz.dropzone.ai.combat.CompanionMeleeAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionRangedAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionSelfDefenseGoal;
import com.dorosz.dropzone.ai.combat.CompanionWeaponSelectionGoal;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.client.gui.CompanionScreen;
import com.dorosz.dropzone.inventory.CompanionMenu;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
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
public class CompanionEntity extends TamableAnimal implements MenuProvider, RangedAttackMob {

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

    /**
     * General-purpose storage the companion carries, separate from its 6 real equipment slots
     * (CompanionMenu's equip panel) - two purposes, per Peter's own framing: HOTBAR_SIZE slots
     * (indices 0..HOTBAR_SIZE-1) meant as weapon/tool candidates a future combat-AI pass can
     * read from when deciding to swap what's equipped (that decision logic itself is explicitly
     * NOT built yet - this only reserves the storage + a clear index range for it to read
     * later), and MAIN_INV_SIZE slots after that for plain "hold whatever I hand you" storage,
     * no AI significance. A plain SimpleContainer, not tied to LivingEntity's own equipment
     * system the way the 6 equip slots are - this is just cargo.
     */
    public static final int HOTBAR_SIZE = 9;
    public static final int MAIN_INV_SIZE = 27;
    private final SimpleContainer inventory = new SimpleContainer(MAIN_INV_SIZE + HOTBAR_SIZE);

    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STANCE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PROFILE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);

    public CompanionEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    public SimpleContainer getInventory() {
        return this.inventory;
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
        // MELEE is the default so every existing (pre-patch) saved companion, and every newly
        // tamed one, keeps today's always-melee behavior unless a player deliberately opts into
        // ranged/adaptive tactics - no surprise behavior change just from this feature shipping.
        builder.define(DATA_PROFILE, CombatProfile.MELEE.ordinal());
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

    public CombatProfile getProfile() {
        int ordinal = this.entityData.get(DATA_PROFILE);
        CombatProfile[] profiles = CombatProfile.values();
        return ordinal >= 0 && ordinal < profiles.length ? profiles[ordinal] : CombatProfile.MELEE;
    }

    public void setProfile(CombatProfile profile) {
        this.entityData.set(DATA_PROFILE, profile.ordinal());
    }

    /**
     * Central hook for the shield/bow sync, found necessary after Peter reported the shield
     * still showing even though the profile was correctly set - root cause was that
     * syncOffhandShieldToWeaponCategory() only ran as a side effect of trySwapToWeaponOfCategory()
     * actually performing a swap, so a companion that ALREADY had a bow equipped (e.g. dragged
     * in manually via the inventory screen, exactly what the screenshot showed) never triggered
     * it at all - there was no "swap" for it to be a side effect of.
     *
     * Overriding setItemSlot() itself instead - rather than calling the sync from every
     * individual site that can change MAINHAND - catches every real way it can change with one
     * hook: CompanionEntity's own AI-driven swaps (trySwapToWeaponOfCategory/
     * trySwapToBetterMainhand both call this), AND a player manually dragging gear into the
     * companion's MAINHAND slot via CompanionInventoryScreen (EquipmentSlotContainer.setTheItem()
     * calls owner.setItemSlot() too, and Java's normal virtual dispatch resolves that back to
     * THIS override since the owner is a real CompanionEntity at runtime - confirmed by reading
     * EquipmentSlotContainer directly, not assumed).
     *
     * Deliberately safe from NBT-load reentrancy: verified by reading Mob.readAdditionalSaveData
     * directly that vanilla's own equipment deserialization writes straight into the backing
     * armorItems/handItems lists, never through setItemSlot() at all - so this override never
     * fires mid-load, and can't race against this.inventory or CombatProfile not being loaded
     * yet. A stale MISMATCH that was already saved to disk (from before this sync existed) still
     * needs its own one-time fix-up after a full load instead - see readAdditionalSaveData().
     */
    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        super.setItemSlot(slot, stack);
        if (slot == EquipmentSlot.MAINHAND) {
            this.syncOffhandShieldToWeaponCategory();
        }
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
        // No MOVE/LOOK flags (see the goal's own class doc), so it never competes with the
        // combat/follow/wander goals for priority - registered at a LOWER priority number than
        // the two attack goals below specifically so it runs first each tick (GoalSelector
        // evaluates canUse() in priority order) and the right weapon category is already
        // equipped by the time those goals check what's in MAINHAND.
        this.goalSelector.addGoal(2, new CompanionWeaponSelectionGoal(this));
        // Priority 3, ahead of CompanionFollowGoal (now 4) - whenever either attack goal has a
        // target to chase (only ever set by the stance-gated target-selector goals below), it
        // preempts ordinary following/wandering for the shared MOVE/LOOK flags, same relative
        // ordering vanilla's own Wolf uses (MeleeAttackGoal(5) < FollowOwnerGoal(6)). No stance
        // check needed here: if PASSIVE means no target-selector goal ever calls setTarget(...),
        // these goals' own canUse() (which requires mob.getTarget() != null) naturally never
        // fires - one gate to keep in sync, not two. Melee and ranged share this same priority
        // number - GoalSelector allows that, and in practice they're mutually exclusive (each
        // gates on CombatProfile plus, for ranged, actually holding a bow), so at most one of
        // them is ever actually usable at once.
        this.goalSelector.addGoal(3, new CompanionMeleeAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(3, new CompanionRangedAttackGoal(this));
        this.goalSelector.addGoal(4, new CompanionFollowGoal(this, 1.0D, 3.0F, 1.5F));
        // No MOVE/LOOK flags (see the goal's own class doc) so it never competes with the
        // combat/follow/wander goals above and below it for priority - priority number here is
        // mostly nominal, just filling the one open slot in this list.
        this.goalSelector.addGoal(5, new CompanionEquipmentUpgradeGoal(this));
        this.goalSelector.addGoal(6, new CompanionWanderGoal(this, 1.0D));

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

    // MenuProvider - opens CompanionMenu (the real drag-and-drop equipment screen). getDisplayName()
    // needed by the interface is already inherited from Entity, nothing to add for that half.
    // Actually opening this for a player happens server-side via ServerPlayer.openMenu(this, ...) -
    // see the OpenCompanionInventoryPayload handler in Dropzone.registerPayloads() - not here;
    // this class just needs to be able to produce the menu when asked.
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CompanionMenu(containerId, playerInventory, this);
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

    /**
     * The missing counterpart to doHurtTarget()'s own debug log above - that one covers damage
     * the companion DEALS, this covers damage it TAKES, added after Peter asked whether armor
     * reduction is really applied the same way it is for a player (verified yes, by reading
     * source directly - LivingEntity.createLivingAttributes() already includes ARMOR/
     * ARMOR_TOUGHNESS for every LivingEntity, not just players, and LivingEntity's own generic
     * per-tick detectEquipmentUpdates()/collectEquipmentChanges() pushes the real attribute
     * modifiers from whatever's equipped onto ANY entity's attribute map automatically - nothing
     * player-specific, nothing this class needs to opt into). Since that mechanism is already
     * confirmed correct, this log exists to make it VISIBLE with real numbers rather than just
     * asserted - rawAmount is the damage source's raw pre-armor amount, health before/after
     * shows what the real formula (CombatRules.getDamageAfterAbsorb, the same one a player's own
     * damage goes through) actually did with it. Also doubles as the general "what's actually
     * killing this thing" tool for cases armor was never going to help with anyway - fall
     * damage, drowning, and other DamageTypeTags.BYPASSES_ARMOR sources are real vanilla
     * exceptions to armor reduction for anyone, player or mob.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        float healthBefore = this.getHealth();
        boolean landed = super.hurt(source, amount);
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] companion hurt: source={} rawAmount={} armor={} armorToughness={} health={}->{}",
                    source, amount, this.getArmorValue(), this.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
                    healthBefore, this.getHealth()
            );
        }
        return landed;
    }

    /**
     * Scans the reserved hotbar range of `inventory` (indices 0..HOTBAR_SIZE-1 - never the
     * main-storage range past it, which is plain cargo with no AI significance) for a weapon
     * Mob.canReplaceCurrentItem() considers a genuine upgrade over whatever's currently
     * equipped in MAINHAND, and swaps to it if one exists.
     *
     * canReplaceCurrentItem() is vanilla's own real mechanism - the same one zombies/skeletons/
     * piglins use when deciding whether to pick up a better weapon/tool/armor piece off the
     * ground (Mob.pickUpItem -> equipItemIfPossible -> canReplaceCurrentItem, verified by
     * reading Mob.java directly). It's `protected`, but that's exactly why this method lives
     * here rather than in a Goal class: per JLS 6.6.2, protected access from outside the
     * declaring package is only legal from within a genuine subclass's own code (CompanionEntity
     * IS a Mob subclass; a separate Goal that merely holds a CompanionEntity reference is NOT).
     * This is `public` specifically so CompanionEquipmentUpgradeGoal can trigger it without
     * needing that protected access itself.
     *
     * Deliberately does NOT reuse equipItemIfPossible() wholesale - that method assumes "found
     * this on the ground" (drop-chance for the displaced item, discards the picked-up stack's
     * leftover count) which is the wrong semantics for "swap within my own owned inventory."
     * The displaced current MAINHAND item goes back into the exact hotbar slot the new one came
     * from instead - nothing is ever dropped or discarded by this method.
     *
     * @return true if a swap happened
     */
    public boolean trySwapToBetterMainhand() {
        ItemStack currentMainhand = this.getItemBySlot(EquipmentSlot.MAINHAND);
        // This scan must NEVER change weapon CATEGORY on its own - that's
        // CompanionWeaponSelectionGoal's exclusive job (see that class). Discovered the hard
        // way: canReplaceCurrentItem()'s own sword branch is asymmetric, not a clean "same
        // category only" gate - `candidate instanceof SwordItem && !(existing instanceof
        // SwordItem)` returns true UNCONDITIONALLY, meaning a sword candidate "replaces" a
        // currently-equipped BOW too, not just a worse sword (verified against the exact
        // decompiled branch structure). Left unguarded, this goal would silently swap a
        // deliberately-equipped bow back out for a sword sitting in the hotbar the moment
        // CompanionWeaponSelectionGoal had just switched to ranged - undoing ADAPTIVE/
        // MELEE_FIRST's own category choice within the same or next tick. Fixed by constraining
        // candidates to the SAME category as whatever's currently equipped, whenever mainhand
        // already holds a real weapon - the empty-mainhand case still falls back to
        // CombatProfile (below) since there's no existing category to preserve there.
        boolean currentIsRanged = isRangedWeapon(currentMainhand);
        boolean currentIsMelee = isMeleeWeapon(currentMainhand);
        int bestIndex = -1;
        ItemStack best = ItemStack.EMPTY;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (candidate.isEmpty()) {
                continue;
            }
            if (currentIsRanged && isMeleeWeapon(candidate)) {
                continue;
            }
            if (currentIsMelee && isRangedWeapon(candidate)) {
                continue;
            }
            if (!currentIsRanged && !currentIsMelee) {
                // MAINHAND is empty (or something non-weapon) - no existing category to
                // preserve, so fall back to CombatProfile: MELEE/RANGED still forbid ever
                // equipping the other category, even from empty (without this, canReplaceCurrentItem's
                // own existing.isEmpty() -> true shortcut would accept literally anything,
                // which could hand a Pure Melee companion a bow straight out of its own
                // hotbar). ADAPTIVE/MELEE_FIRST allow anything here - CompanionWeaponSelectionGoal
                // will correct the category on its own very next check regardless.
                CombatProfile profile = this.getProfile();
                if (profile == CombatProfile.MELEE && isRangedWeapon(candidate)) {
                    continue;
                }
                if (profile == CombatProfile.RANGED && isMeleeWeapon(candidate)) {
                    continue;
                }
            }
            // Compare against the running best (not always the original current mainhand) so
            // this finds the single best hotbar candidate overall, not just the first one that
            // happens to beat whatever was originally equipped.
            ItemStack baseline = best.isEmpty() ? currentMainhand : best;
            if (this.canReplaceCurrentItem(candidate, baseline)) {
                bestIndex = i;
                best = candidate;
            }
        }
        if (bestIndex < 0) {
            return false;
        }
        this.inventory.setItem(bestIndex, currentMainhand);
        this.setItemSlot(EquipmentSlot.MAINHAND, best);
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] weapon swap: {} -> {} (from hotbar slot {})",
                    currentMainhand, best, bestIndex
            );
        }
        return true;
    }

    /** Vanilla's own item-type checks for a melee weapon (verified during planning: exactly the
     *  categories Mob.canReplaceCurrentItem() itself recognizes as weapon-like). An empty stack
     *  correctly returns false here - "fists" is a valid melee fallback state, but it isn't
     *  itself a weapon to compare or swap toward. */
    public static boolean isMeleeWeapon(ItemStack stack) {
        return stack.getItem() instanceof SwordItem || stack.getItem() instanceof DiggerItem;
    }

    /** Bow only for v1 - see the plan's own scoping note on why crossbow isn't included yet. */
    public static boolean isRangedWeapon(ItemStack stack) {
        return stack.getItem() instanceof BowItem;
    }

    /**
     * Forces MAINHAND to the single best hotbar item matching categoryFilter (pass
     * CompanionEntity::isMeleeWeapon or ::isRangedWeapon), regardless of what's currently
     * equipped - used by CompanionWeaponSelectionGoal when the active CombatProfile wants a
     * different weapon CATEGORY than what's equipped right now. Unlike trySwapToBetterMainhand()
     * (which only ever finds a better item WITHIN the already-equipped category, since
     * canReplaceCurrentItem() structurally can't compare across categories - verified during
     * planning), this method seeds its running-best comparison from EMPTY rather than the
     * current mainhand, specifically because the current mainhand is (by definition, this is
     * only ever called to force a category change) a DIFFERENT category than what's being
     * searched for - comparing a bow candidate against an already-equipped sword baseline would
     * always fail via canReplaceCurrentItem's cross-category block. Seeding from EMPTY instead
     * means the first category-matching candidate always wins the empty-slot shortcut, and every
     * candidate after that gets a real same-category comparison once the running best is itself
     * a same-category item.
     *
     * @return true if a swap happened (i.e. the hotbar had at least one matching item)
     */
    public boolean trySwapToWeaponOfCategory(Predicate<ItemStack> categoryFilter) {
        ItemStack currentMainhand = this.getItemBySlot(EquipmentSlot.MAINHAND);
        int bestIndex = -1;
        ItemStack best = ItemStack.EMPTY;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (!candidate.isEmpty() && categoryFilter.test(candidate) && this.canReplaceCurrentItem(candidate, best)) {
                bestIndex = i;
                best = candidate;
            }
        }
        if (bestIndex < 0) {
            return false;
        }
        this.inventory.setItem(bestIndex, currentMainhand);
        // Triggers setItemSlot(MAINHAND, ...) below, which is what actually runs the shield
        // sync now - see that override's own doc comment for why the sync moved there instead
        // of being called explicitly at every individual site that can change MAINHAND.
        this.setItemSlot(EquipmentSlot.MAINHAND, best);
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] weapon category switch: {} -> {} (from hotbar slot {})",
                    currentMainhand, best, bestIndex
            );
        }
        return true;
    }

    /**
     * Keeps the OFFHAND shield (if any) in sync with the MAINHAND weapon category that just
     * changed - per Peter's own explicit ask: an archer shouldn't be visibly carrying a shield
     * while using a bow. Stateless by design (no "remembered slot" field to track) - each call
     * just does the sensible complementary thing based on OFFHAND's CURRENT contents, which
     * handles ADAPTIVE/MELEE_FIRST repeatedly flipping categories back and forth correctly with
     * no extra bookkeeping: switching to ranged while a shield is equipped stows it in the first
     * empty inventory slot found; switching to melee with an empty offhand searches that same
     * inventory for a shield to bring back. Only ever touches OFFHAND when it specifically holds
     * a ShieldItem (or is empty and a shield is available to restore) - anything else left there
     * is left alone, this isn't a general "clear offhand" mechanism. If there's genuinely no
     * empty slot to stow into, the shield is simply left equipped rather than discarded - matches
     * this class's own established "never drop/discard the player's items" philosophy already
     * used by the weapon-swap methods above.
     */
    private void syncOffhandShieldToWeaponCategory() {
        ItemStack offhand = this.getItemBySlot(EquipmentSlot.OFFHAND);
        boolean nowRanged = isRangedWeapon(this.getItemBySlot(EquipmentSlot.MAINHAND));
        if (nowRanged && offhand.getItem() instanceof ShieldItem) {
            int emptySlot = this.findInventorySlot(ItemStack::isEmpty);
            if (emptySlot >= 0) {
                this.inventory.setItem(emptySlot, offhand);
                this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            }
        } else if (!nowRanged && offhand.isEmpty()) {
            int shieldSlot = this.findInventorySlot(stack -> stack.getItem() instanceof ShieldItem);
            if (shieldSlot >= 0) {
                ItemStack shield = this.inventory.getItem(shieldSlot);
                this.inventory.setItem(shieldSlot, ItemStack.EMPTY);
                this.setItemSlot(EquipmentSlot.OFFHAND, shield);
            }
        }
    }

    /** First slot (hotbar checked before main storage, since it's the lower index range)
     *  across the WHOLE inventory - hotbar and main storage alike, unlike the weapon-scanning
     *  methods above which deliberately only ever look at the hotbar - satisfying filter, or -1. */
    private int findInventorySlot(Predicate<ItemStack> filter) {
        int totalSlots = HOTBAR_SIZE + MAIN_INV_SIZE;
        for (int i = 0; i < totalSlots; i++) {
            if (filter.test(this.inventory.getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Real per-tick physics constants for AbstractArrow's own flight - pulled directly from
     * decompiled source (`AbstractArrow.getDefaultGravity()`, `AbstractArrow.tick()`'s own
     * `float f = 0.99F; ... setDeltaMovement(vec3.scale(f))` drag line), not guessed, and not
     * reused from PathExecutionController's own LivingEntity constants - arrows have separate
     * physics (0.05 gravity vs. a living entity's 0.08; a flat per-tick drag multiplier with no
     * living-entity equivalent, since a walking/jumping mob's horizontal motion is driven by
     * ongoing AI steering, not free flight). Order matters and was verified, not assumed: each
     * tick, AbstractArrow.tick() advances position by the CURRENT velocity FIRST, then scales
     * the whole velocity vector by drag, then applies gravity to the vertical component - see
     * simulateLandingHeight() below, which mirrors that exact order.
     */
    private static final double ARROW_GRAVITY = 0.05D;
    private static final double ARROW_DRAG = 0.99D;

    /**
     * RangedAttackMob - fires an arrow at target. Aiming stays skeleton-style: build the real
     * projectile via ProjectileUtil.getMobArrow (vanilla's own mob-arrow factory), aim directly
     * at the target's coordinates via the shoot(dx, dy, dz, velocity, inaccuracy) overload (NOT
     * shootFromRotation, the player-only variant that aims from look direction) - this overload
     * is what lets a real upward arc-compensation value be baked directly into the aim vector;
     * shootFromRotation gets none of that for free, since LookControl just looks straight at the
     * target with no ballistic lead, so switching to it would make shots fall increasingly short
     * at range instead of arcing to compensate. That's WHY AbstractSkeleton itself uses this
     * overload, not shootFromRotation, despite being an NPC with no real "aim."
     *
     * The launch VELOCITY and INACCURACY values are deliberately the PLAYER's own real numbers
     * (verified against BowItem.releaseUsing), not AbstractSkeleton's - originally copied
     * skeleton's fixed `1.6F` velocity and difficulty-scaled inaccuracy (14-4*difficulty, ~6 on
     * normal) verbatim, which is why a fully-drawn shot still flew slow and wide: skeletons are
     * deliberately weaker archers than players by design, and this companion copied that
     * weakness by accident. `velocity` here is already the real draw power (RangedBowAttackGoal's
     * own BowItem.getPowerForTime() call, 1.0 for CompanionRangedAttackGoal's real ~20-tick full
     * draw - the SAME charge duration a player's own full draw takes; the charging itself was
     * never missing, only what it fed into wasn't using it) - multiplying by 3.0F (the real
     * player bow-speed constant) and using the player's own tight 1.0F inaccuracy (instead of
     * skeleton's much wider spread) makes a fully-charged companion shot fly exactly as fast and
     * as accurately as a player's own fully-charged shot. `velocity` is passed unmodified into
     * getMobArrow() below for damage scaling (setBaseDamageFromMob) - that part was already
     * correct, only the flight-speed use of the same value was wrong.
     *
     * The upward arc compensation is NOT AbstractSkeleton's own fixed horizontalDistance*0.2F
     * coefficient anymore - that was tuned against skeleton's slower 1.6 velocity and short
     * ~15-block range, and once shots switched to the faster real player speed and this
     * companion's 50-block engagement range it badly over-compensated at closer range (reported
     * by Peter: shots sailing clean over a target he could see inside a structure). A faster
     * arrow drops less per block of travel, and the true required lead isn't even linear in
     * distance to begin with (drag makes the real relationship nonlinear) - no single fixed
     * coefficient is right across this companion's whole range. Instead, solveVerticalLaunchComponent()
     * below numerically solves the real answer per shot, simulating AbstractArrow's own actual
     * flight physics - the same methodology PathExecutionController already established for
     * jump-arc physics in this codebase, applied here to arrow flight instead.
     */
    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        ItemStack weapon = this.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack ammo = this.selectArrow();
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, ammo, velocity, weapon);
        // Real vanilla mechanism, not a custom effect: BowItem.releaseUsing marks a shot as a
        // "crit arrow" exactly when it's fully charged (power == 1.0F, verified from source) -
        // that flag is what drives BOTH the trailing ParticleTypes.CRIT sparkle particles Peter
        // asked to match AND a small bonus damage roll (AbstractArrow's own real crit-damage
        // bonus), same as a player's own fully-drawn shot gets. CompanionRangedAttackGoal's
        // underlying RangedBowAttackGoal always draws to a full ~20-tick charge before ever
        // firing (never releases early), so `velocity` here is realistically always exactly
        // 1.0F in practice - every companion shot qualifies, matching Peter's own framing that
        // the AI "has to shoot so far and fully charge its bow" every time.
        if (velocity == 1.0F) {
            arrow.setCritArrow(true);
        }
        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333333333333333) - arrow.getY();
        double dz = target.getZ() - this.getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        float launchSpeed = velocity * 3.0F;
        double verticalLaunchComponent = solveVerticalLaunchComponent(horizontalDistance, dy, launchSpeed);
        arrow.shoot(dx, verticalLaunchComponent, dz, launchSpeed, 1.0F);
        this.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (this.getRandom().nextFloat() * 0.4F + 0.8F));
        this.level().addFreshEntity(arrow);
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone] ranged attack: target={} ammo={} power={}", target, ammo, velocity);
        }
    }

    /**
     * Solves for the vertical component of the launch direction that actually lands a shot on a
     * level target at the real horizontal distance and real launch speed, rather than a single
     * hand-tuned constant - see performRangedAttack()'s own doc comment for why a fixed
     * coefficient (AbstractSkeleton's own 0.2F) doesn't work across this companion's much wider
     * speed/range. Binary search over the launch angle, using simulateLandingHeight() (real
     * AbstractArrow tick physics) to test each candidate.
     *
     * @param horizontalDistance real horizontal distance to the target, in blocks
     * @param heightDifference   target's height minus the arrow's start height (can be negative)
     * @param speed              real launch speed, in blocks/tick
     * @return the vertical component to pass as the Y of the (dx, Y, dz) aim vector
     */
    private static double solveVerticalLaunchComponent(double horizontalDistance, double heightDifference, float speed) {
        if (horizontalDistance < 1.0e-3D) {
            return heightDifference; // degenerate near-zero-range case - no meaningful arc to solve for
        }
        // A shot aimed exactly at the target's own relative height (verticalComponent ==
        // heightDifference, i.e. no compensation at all) always lands BELOW that height by the
        // time it travels the target's real horizontal distance - gravity only ever pulls the
        // real arc down from that straight line, never up - so heightDifference itself is a
        // safe, always-valid lower bound. The upper bound is a generous mortar-style loft that
        // comfortably brackets any realistic engagement shot at this companion's speeds/ranges.
        double low = heightDifference;
        double high = heightDifference + horizontalDistance * 3.0D;
        for (int i = 0; i < 24; i++) {
            double mid = (low + high) / 2.0D;
            double landingHeight = simulateLandingHeight(horizontalDistance, mid, speed);
            if (landingHeight < heightDifference) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return (low + high) / 2.0D;
    }

    /**
     * Simulates AbstractArrow's own real tick-by-tick flight along the vertical plane containing
     * the shot (verified order, not assumed - see the ARROW_GRAVITY/ARROW_DRAG doc comment) and
     * returns the height at the tick horizontal travel first reaches the given distance.
     * Horizontal motion is tracked as a single scalar - dx and dz both decay by the identical
     * drag factor every tick, so their ratio (bearing) never changes in flight, meaning combined
     * horizontal speed alone is all the height-vs-distance relationship actually depends on.
     * Ignores the small random inaccuracy jitter real shots also get (getMovementToShoot's own
     * triangle-distributed perturbation) - this solves the AIMED trajectory, same as the old
     * fixed-coefficient approach did, not every possible random deviation from it.
     */
    private static double simulateLandingHeight(double horizontalDistance, double verticalComponent, float speed) {
        double magnitude = Math.sqrt(horizontalDistance * horizontalDistance + verticalComponent * verticalComponent);
        double vx = horizontalDistance / magnitude * speed;
        double vy = verticalComponent / magnitude * speed;
        double x = 0.0D;
        double y = 0.0D;
        // Generous safety cap - a real shot at this companion's max engagement range/speed
        // resolves in well under 100 ticks; this only guards against a pathological input that
        // would otherwise never reach horizontalDistance at all.
        for (int tick = 0; tick < 200 && x < horizontalDistance; tick++) {
            x += vx;
            y += vy;
            vx *= ARROW_DRAG;
            vy = vy * ARROW_DRAG - ARROW_GRAVITY;
        }
        return y;
    }

    /**
     * Picks what performRangedAttack() actually fires. Peter's own ammo design, decided during
     * planning: infinite ammo as the baseline (matches vanilla skeletons - never runs dry), but
     * if real arrows are actually stocked in the hotbar, prefer and consume the best one -
     * "if I put arrows in, it should use them." There's no static ItemStack-level "this arrow
     * deals more damage" data to compare (vanilla tipped arrows don't actually hit harder - only
     * a genuinely modded ArrowItem/AbstractArrow subclass would differ), so this constructs each
     * real candidate arrow via ArrowItem.createArrow(...) (never added to the world - discarded
     * immediately after reading its damage) and compares the actual modeled
     * AbstractArrow.getBaseDamage(), the real source of truth for arrow "power" - this correctly
     * recognizes a genuinely stronger modded arrow rather than guessing from the item alone.
     */
    private ItemStack selectArrow() {
        int bestIndex = -1;
        double bestDamage = -1.0D;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (candidate.isEmpty() || !(candidate.getItem() instanceof ArrowItem arrowItem)) {
                continue;
            }
            AbstractArrow testArrow = arrowItem.createArrow(this.level(), candidate, this, ItemStack.EMPTY);
            double damage = testArrow.getBaseDamage();
            testArrow.discard();
            if (damage > bestDamage) {
                bestDamage = damage;
                bestIndex = i;
            }
        }
        if (bestIndex < 0) {
            // Infinite-ammo fallback, matching vanilla's own Monster.getProjectile() default -
            // never actually runs dry, just doesn't hit as hard as real stocked ammo would.
            return new ItemStack(Items.ARROW);
        }
        return this.inventory.removeItem(bestIndex, 1);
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
        tag.putString("Profile", this.getProfile().name());
        // ContainerHelper.saveAllItems is the standard vanilla idiom for persisting a whole
        // item list (used broadly, e.g. by block-entity containers) - nested under its own key
        // since saveAllItems itself always writes to an "Items" key on whatever tag it's given,
        // which would collide with anything else using that name directly on `tag`.
        CompoundTag inventoryTag = new CompoundTag();
        ContainerHelper.saveAllItems(inventoryTag, this.inventory.getItems(), this.registryAccess());
        tag.put("CompanionInventory", inventoryTag);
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
        if (tag.contains("Profile")) {
            try {
                this.setProfile(CombatProfile.valueOf(tag.getString("Profile")));
            } catch (IllegalArgumentException ignored) {
                this.setProfile(CombatProfile.MELEE);
            }
        }
        if (tag.contains("CompanionInventory")) {
            ContainerHelper.loadAllItems(tag.getCompound("CompanionInventory"), this.inventory.getItems(), this.registryAccess());
        }
        // One-time self-heal for a bow+shield mismatch that was already saved to disk (from
        // before this sync existed, or from any other stale state) - the setItemSlot() override
        // that normally keeps this in sync never fires during this load (vanilla's own equipment
        // deserialization, above via super.readAdditionalSaveData(), writes the backing item
        // lists directly rather than through setItemSlot() - verified by reading
        // Mob.readAdditionalSaveData() directly), so nothing else would ever catch a
        // mismatch that's been sitting in a save file. Called last, after equipment AND the
        // custom inventory have both fully loaded, so there's a real empty slot to stow into if
        // one's needed.
        this.syncOffhandShieldToWeaponCategory();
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
