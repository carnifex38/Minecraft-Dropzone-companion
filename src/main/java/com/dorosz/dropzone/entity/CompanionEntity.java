package com.dorosz.dropzone.entity;

import java.util.Optional;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionBedSleepGoal;
import com.dorosz.dropzone.ai.CompanionDismissalGoal;
import com.dorosz.dropzone.ai.CompanionFollowGoal;
import com.dorosz.dropzone.ai.CompanionHomeWanderGoal;
import com.dorosz.dropzone.ai.CompanionLanternGoal;
import com.dorosz.dropzone.ai.CompanionWanderGoal;
import com.dorosz.dropzone.ai.combat.CompanionActiveDefenseGoal;
import com.dorosz.dropzone.ai.combat.CompanionAssistOwnerGoal;
import com.dorosz.dropzone.ai.combat.CompanionDefendOwnerGoal;
import com.dorosz.dropzone.ai.combat.CompanionEmergencyRetreatGoal;
import com.dorosz.dropzone.ai.combat.CompanionEquipmentUpgradeGoal;
import com.dorosz.dropzone.ai.combat.CompanionHealthEatingGoal;
import com.dorosz.dropzone.ai.combat.CompanionDefendHomeGoal;
import com.dorosz.dropzone.ai.combat.CompanionHuntHostilesGoal;
import com.dorosz.dropzone.ai.combat.CompanionKitingGoal;
import com.dorosz.dropzone.ai.combat.CompanionMeleeAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionRangedAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionSelfDefenseGoal;
import com.dorosz.dropzone.ai.combat.CompanionTargetReachabilityGoal;
import com.dorosz.dropzone.ai.combat.CompanionWeaponSelectionGoal;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.client.gui.CompanionScreen;
import com.dorosz.dropzone.inventory.CompanionMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.entity.decoration.ArmorStand;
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
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * M1 + behavior-mode pass: uses CompanionPathNavigation (still behaviorally vanilla-equivalent
 * - see that class), and a CompanionMode (FOLLOW/STAY/WANDER/HOME, see that enum) selected via a
 * right-click "dialogue" (CompanionScreen) rather than a bare sit toggle. isOrderedToSit()
 * is still what actually drives vanilla's SitWhenOrderedToGoal under the hood - setMode()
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

    /** Tether Distance - Peter's own ask: a player-facing dial on the real vanilla teleport-to-
     *  owner safety net (see shouldTryTeleportToOwner()'s own doc comment). Same synced+NBT shape
     *  as Mode/Stance/Profile. */
    private static final EntityDataAccessor<Integer> DATA_TETHER_DISTANCE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);

    /**
     * Companion Customization - an opaque "&lt;classic|slim&gt;/&lt;sanitized-stem&gt;" skin id
     * (or "" for "no skin chosen"). The server never interprets this string beyond storing/
     * syncing/persisting it verbatim - mirrors how homeDimension is already kept as an opaque
     * value elsewhere in this file. Deliberately not paired with a separate synced boolean for
     * model variant: the client's own SkinLibrary is the only thing that can resolve the id to a
     * variant anyway (a client without the file can't know the original chooser's variant
     * either), so a second field would only be one more thing to go stale. EntityDataSerializers
     * has no OPTIONAL_STRING serializer, so an empty-string sentinel is genuinely the simplest
     * correct choice for "none" here, unlike HomePos/HomeChestPos above which DO have a real
     * OPTIONAL_BLOCK_POS serializer to use instead.
     */
    private static final EntityDataAccessor<String> DATA_SKIN_ID =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    /** Defensive length caps for SetCompanionNamePayload/SetCompanionSkinPayload - not "is this a
     *  real skin" validation (the server has no local way to check that meaningfully, see
     *  getSkinId()'s own doc comment), just bounding how much a client can make the server store
     *  and sync, the same discipline every other network payload in this project already applies
     *  to numeric ranges (e.g. SetHomeRadiusPayload's own re-clamp). */
    public static final int MAX_NAME_LENGTH = 32;
    public static final int MAX_SKIN_ID_LENGTH = 64;

    /** Lantern Behavior - Peter's own ask: a player-facing toggle enabling the companion to
     *  equip a real lantern in OFFHAND while dark, displacing a shield if one's equipped. Just
     *  the toggle itself - see CompanionLanternGoal for the debounced dark/awake decision, and
     *  setLanternWanted() below for the actual equipment swap. */
    private static final EntityDataAccessor<Boolean> DATA_LANTERN_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);

    /**
     * Companion Customization follow-up - Peter's own ask: a per-armor-piece VISUAL-ONLY hide
     * toggle ("The character will still retain the armor value/bonus. This is purely visual.").
     * Same "one generic pair over several named EntityDataAccessor&lt;Boolean&gt; fields" shape
     * HomeDuty already established in this file (isDutyEnabled/setDutyEnabled) - not a bitmask,
     * to avoid introducing a second toggle-storage idiom alongside that existing one. Synced (the
     * client needs this for rendering) and NBT-persisted, same as every other piece of real
     * companion state in this file.
     */
    private static final EntityDataAccessor<Boolean> DATA_ARMOR_HIDDEN_HEAD =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ARMOR_HIDDEN_CHEST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ARMOR_HIDDEN_LEGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ARMOR_HIDDEN_FEET =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);

    // Home Base Foundation (M1 of the Home Base & Companion Management System) - see HomeDuty's
    // own doc comment for why the three duty booleans are exposed through one generic pair
    // instead of three named ones the way Mode/Stance/Profile are.
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_HOME_POS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_HOME_CHEST_POS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Integer> DATA_HOME_RADIUS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DEFEND_HOME =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CROP_FARMING =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ANIMAL_GATHERING =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int MIN_HOME_RADIUS = 8;
    public static final int MAX_HOME_RADIUS = 64;
    private static final int DEFAULT_HOME_RADIUS = 16;
    /** The dimension HomePos was captured in - deliberately NOT synced entity data (the Home
     *  Base tab only needs to display coordinates, per that tab's own scope note; nothing
     *  consumes this until later Home Base milestones), just a plain server-only field with its
     *  own NBT round-trip, mirroring how this class already keeps some state (e.g. internal
     *  goal-driven fields elsewhere in this codebase) off SynchedEntityData when the client has
     *  no real need to see it. Null exactly when getHomePos() is empty. */
    @Nullable
    private ResourceKey<Level> homeDimension;

    /** Bounded Wander - Peter's own ask: WANDER mode shouldn't be able to drift arbitrarily far
     *  ("won't go missing or [travel] extremely far"). Reuses the exact same MIN/MAX range Home
     *  Radius already uses (a real, already-tuned "how big should a roam-restriction radius be
     *  allowed to get" range, not a Home-specific concept despite the constant names) rather than
     *  adding a redundant Wander-specific pair. Own default, since it's a different concept with
     *  a different natural default than Home Radius's own 16. */
    private static final EntityDataAccessor<Integer> DATA_WANDER_RADIUS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final int DEFAULT_WANDER_RADIUS = 24;
    /** The live center of the companion's current wander area - captured fresh every time WANDER
     *  mode is (re-)selected (see setMode()'s own doc comment for why this needs no dedicated
     *  network payload or persistence of its own). Deliberately NOT synced/NBT-persisted - same
     *  plain server-only shape homeDimension already uses above; the client never needs to see
     *  this directly, and re-deriving it via setMode() on load is simpler and just as correct as
     *  saving/loading a second copy (see setMode()'s own doc comment). Null exactly when the
     *  companion has never been in WANDER mode this "session" (fresh spawn, or freshly loaded
     *  before setMode() runs during NBT restore). */
    @Nullable
    private BlockPos wanderAnchor;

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
                // separately kicks in at the player's own Tether Distance setting (12/32/64
                // blocks - see shouldTryTeleportToOwner()'s own doc comment; 12 by default,
                // real vanilla's own unconfigured value) regardless of this attribute, so this
                // mainly matters for "can the search itself even see that far", not the rescue.
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                // The three attributes sweep-attack support needs, none of which
                // LivingEntity.createLivingAttributes() registers by default - confirmed by
                // reading Player.createAttributes() directly, all three are only ever added
                // there, not generically for every LivingEntity. Registered with vanilla's own
                // real base defaults (unmodified) rather than tuned values: ATTACK_SPEED=4.0
                // means an equipped sword's own real attribute modifier (~-2.4, applied
                // automatically via the same generic equip-attribute-sync mechanism confirmed
                // for armor - see the earlier armor-parity investigation) brings this down to a
                // real ~1.6, exactly like a player wielding the same sword; SWEEPING_DAMAGE_RATIO=0.0
                // (its own real default) means secondary sweep-hit damage stays vanilla's own
                // flat baseline unless a Sweeping Edge-enchanted weapon boosts the ratio, via
                // that same equip-sync mechanism; ENTITY_INTERACTION_RANGE=3.0 (its own real
                // default too) bounds how far a sweep can reach a secondary target.
                .add(Attributes.ATTACK_SPEED)
                .add(Attributes.SWEEPING_DAMAGE_RATIO)
                .add(Attributes.ENTITY_INTERACTION_RANGE);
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
        builder.define(DATA_TETHER_DISTANCE, TetherDistance.DEFAULT.ordinal());
        builder.define(DATA_SKIN_ID, "");
        builder.define(DATA_LANTERN_ENABLED, false);
        builder.define(DATA_ARMOR_HIDDEN_HEAD, false);
        builder.define(DATA_ARMOR_HIDDEN_CHEST, false);
        builder.define(DATA_ARMOR_HIDDEN_LEGS, false);
        builder.define(DATA_ARMOR_HIDDEN_FEET, false);
        builder.define(DATA_HOME_POS, Optional.empty());
        builder.define(DATA_HOME_CHEST_POS, Optional.empty());
        builder.define(DATA_HOME_RADIUS, DEFAULT_HOME_RADIUS);
        builder.define(DATA_WANDER_RADIUS, DEFAULT_WANDER_RADIUS);
        builder.define(DATA_DEFEND_HOME, false);
        builder.define(DATA_CROP_FARMING, false);
        builder.define(DATA_ANIMAL_GATHERING, false);
    }

    public CompanionMode getMode() {
        int ordinal = this.entityData.get(DATA_MODE);
        CompanionMode[] modes = CompanionMode.values();
        return ordinal >= 0 && ordinal < modes.length ? modes[ordinal] : CompanionMode.WANDER;
    }

    public void setMode(CompanionMode mode) {
        this.entityData.set(DATA_MODE, mode.ordinal());
        // Keep vanilla's own sit machinery (SitWhenOrderedToGoal, unableToMoveToOwner()) in
        // sync with the mode rather than duplicating "stand still" logic ourselves. Deliberately
        // excludes HOME - see CompanionMode's own doc comment for why a "stationed at base"
        // companion must stay free to move/fight, not sit-locked the way STAY is.
        this.setOrderedToSit(mode == CompanionMode.STAY);
        // Bounded Wander - the WHOLE "auto-capture the wander area's center" mechanism (Peter's
        // own approved design, via AskUserQuestion): every time WANDER is (re-)selected, capture
        // wherever the companion is standing RIGHT NOW as the new anchor - no dedicated network
        // payload, no separate persistence needed for wanderAnchor itself. This also covers a
        // companion loading back into WANDER mode for free: setMode() is already called from
        // readAdditionalSaveData()'s own Mode-restoration branch below, so a freshly-loaded
        // WANDER-mode companion re-anchors to wherever it was saved standing - the exact same
        // rule as a live player click, just triggered by load instead of a click.
        if (mode == CompanionMode.WANDER) {
            this.wanderAnchor = this.blockPosition();
        }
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

    public TetherDistance getTetherDistance() {
        int ordinal = this.entityData.get(DATA_TETHER_DISTANCE);
        TetherDistance[] values = TetherDistance.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : TetherDistance.DEFAULT;
    }

    public void setTetherDistance(TetherDistance tetherDistance) {
        this.entityData.set(DATA_TETHER_DISTANCE, tetherDistance.ordinal());
    }

    /**
     * The entire real mechanism behind Tether Distance - overriding vanilla
     * TamableAnimal.shouldTryTeleportToOwner() (public, not final, confirmed by reading it
     * directly) is the whole thing. Its real body is exactly
     * `return owner != null && this.distanceToSqr(owner) >= 144.0;` - a flat, hardcoded 12-block
     * threshold; this mirrors that body exactly, substituting the configurable value. No new
     * goal or tick hook needed: FollowOwnerGoal.tick() (real vanilla source, confirmed) already
     * calls this exact method every recalc cycle and teleports instead of pathing when it returns
     * true - CompanionFollowGoal (which extends FollowOwnerGoal) already runs it, so the override
     * alone is enough. Only ever matters while mode == FOLLOW, the only mode
     * CompanionFollowGoal.canUse() lets the goal run at all - matches Peter's own framing of this
     * as a follow-time safety net.
     */
    @Override
    public boolean shouldTryTeleportToOwner() {
        LivingEntity owner = this.getOwner();
        double threshold = this.getTetherDistance().blocks();
        return owner != null && this.distanceToSqr(owner) >= threshold * threshold;
    }

    /** See DATA_SKIN_ID's own doc comment - an opaque id this class never interprets itself. */
    public String getSkinId() {
        return this.entityData.get(DATA_SKIN_ID);
    }

    public void setSkinId(String skinId) {
        this.entityData.set(DATA_SKIN_ID, skinId);
    }

    public boolean isLanternEnabled() {
        return this.entityData.get(DATA_LANTERN_ENABLED);
    }

    public void setLanternEnabled(boolean enabled) {
        this.entityData.set(DATA_LANTERN_ENABLED, enabled);
    }

    /** A real, hand-held vanilla lantern - either variant, both work identically for this
     *  purpose. */
    public static boolean isLantern(ItemStack stack) {
        return stack.is(Items.LANTERN) || stack.is(Items.SOUL_LANTERN);
    }

    /**
     * The real equipment-swap logic behind Lantern Behavior - called only by
     * CompanionLanternGoal, which owns the actual dark/awake/debounce decision (this method just
     * executes it). Deliberately reads live reality (isLantern() on the CURRENT OFFHAND item)
     * rather than trusting a separately-tracked boolean field - correct regardless of when/
     * whether this has been called before, including the very first check right after a fresh
     * load (vanilla's own equipment save/load has already restored the real item by then, so
     * there's nothing to independently track or get out of sync).
     *
     * Deliberately does NOT need to know about syncOffhandShieldToWeaponCategory() when EQUIPPING
     * a lantern - that method only ever acts when OFFHAND currently holds a real ShieldItem or is
     * empty (confirmed by reading both its branches), so once OFFHAND holds a lantern it already
     * leaves it completely alone on its own. Only the reverse direction (giving the lantern up)
     * needs to call it - to naturally restore a shield if the current weapon category still wants
     * one, reusing that existing logic rather than duplicating it.
     */
    public void setLanternWanted(boolean wantsLantern) {
        ItemStack offhand = this.getItemBySlot(EquipmentSlot.OFFHAND);
        if (wantsLantern == isLantern(offhand)) {
            return; // already matches reality, including right after a fresh load
        }
        if (wantsLantern) {
            int lanternSlot = this.findInventorySlot(CompanionEntity::isLantern);
            if (lanternSlot < 0) {
                return; // nothing to swap to - leave whatever's currently equipped alone
            }
            if (!offhand.isEmpty()) {
                int emptySlot = this.findInventorySlot(ItemStack::isEmpty);
                if (emptySlot < 0) {
                    return; // no room to stow the current item - never discard it; the next
                            // periodic check retries automatically once room frees up
                }
                this.inventory.setItem(emptySlot, offhand);
            }
            ItemStack lantern = this.inventory.getItem(lanternSlot);
            this.inventory.setItem(lanternSlot, ItemStack.EMPTY);
            this.setItemSlot(EquipmentSlot.OFFHAND, lantern);
        } else {
            int emptySlot = this.findInventorySlot(ItemStack::isEmpty);
            if (emptySlot < 0) {
                return; // no room to stow the lantern - leave it equipped, retries next check
            }
            this.inventory.setItem(emptySlot, offhand);
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            this.syncOffhandShieldToWeaponCategory();
        }
    }

    /** Whether this armor piece is currently hidden from rendering - see DATA_ARMOR_HIDDEN_HEAD's
     *  own doc comment. Always false for a non-armor slot (MAINHAND/OFFHAND/BODY) - there's
     *  nothing to toggle for those, and CompanionRenderer's own getItemBySlot() spoof relies on
     *  this returning false there to never touch held-item rendering. */
    public boolean isArmorHidden(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> this.entityData.get(DATA_ARMOR_HIDDEN_HEAD);
            case CHEST -> this.entityData.get(DATA_ARMOR_HIDDEN_CHEST);
            case LEGS -> this.entityData.get(DATA_ARMOR_HIDDEN_LEGS);
            case FEET -> this.entityData.get(DATA_ARMOR_HIDDEN_FEET);
            default -> false;
        };
    }

    public void setArmorHidden(EquipmentSlot slot, boolean hidden) {
        switch (slot) {
            case HEAD -> this.entityData.set(DATA_ARMOR_HIDDEN_HEAD, hidden);
            case CHEST -> this.entityData.set(DATA_ARMOR_HIDDEN_CHEST, hidden);
            case LEGS -> this.entityData.set(DATA_ARMOR_HIDDEN_LEGS, hidden);
            case FEET -> this.entityData.set(DATA_ARMOR_HIDDEN_FEET, hidden);
            default -> {
                // No-op for a non-armor slot - nothing to toggle, matches isArmorHidden()'s own
                // default branch rather than throwing on a call nothing should ever make anyway.
            }
        }
    }

    /**
     * Client-only, render-scoped spoof window - toggled ONLY by CompanionRenderer, bracketing
     * ONLY its own super.render() call (in a try/finally). Deliberately not a permanent override
     * of getItemBySlot(): that method is also what the equipment GUI slots themselves read from
     * (EquipmentSlotContainer.getTheItem()), so an unconditional spoof would make a hidden-but-
     * still-equipped item vanish from the inventory screen too, not just off the rendered model -
     * this flag is what keeps the spoof scoped to exactly the one real consumer (HumanoidArmorLayer,
     * via CompanionRenderer's own layer set) that needs it, while attribute computation (server-
     * side, never touches this client-only field), the equipment GUI, and death drops all
     * continue to see the real item unconditionally.
     */
    private boolean armorRenderSpoofActive;

    public void setArmorRenderSpoofActive(boolean active) {
        this.armorRenderSpoofActive = active;
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        if (this.armorRenderSpoofActive && this.isArmorHidden(slot)) {
            return ItemStack.EMPTY;
        }
        return super.getItemBySlot(slot);
    }

    public Optional<BlockPos> getHomePos() {
        return this.entityData.get(DATA_HOME_POS);
    }

    /** The dimension getHomePos() was captured in, if any - null exactly when getHomePos() is
     *  empty. Server-only (see homeDimension's own doc comment for why this isn't synced). */
    @Nullable
    public ResourceKey<Level> getHomeDimension() {
        return this.homeDimension;
    }

    /** Sets HomePos to the given position/dimension - called by BlockAssignmentListener once a
     *  shift-right-click lands during that player's pending HOME assignment window (Peter's own
     *  follow-up ask: "Set Home" works the same shift-right-click way "Assign Base Chest"
     *  always has, not an instant capture of the companion's own current position). */
    public void setHomePos(BlockPos pos, ResourceKey<Level> dimension) {
        this.entityData.set(DATA_HOME_POS, Optional.of(pos));
        this.homeDimension = dimension;
    }

    public Optional<BlockPos> getHomeChestPos() {
        return this.entityData.get(DATA_HOME_CHEST_POS);
    }

    /** Sets HomeChestPos - called by BlockAssignmentListener once a shift-right-click on a real
     *  container lands during that player's pending CHEST assignment window. Assumed to be in the
     *  same dimension as HomePos (a base is one dimension) - no separate dimension field for the
     *  chest, matching the scope trim already noted for this milestone. */
    public void setHomeChestPos(BlockPos pos) {
        this.entityData.set(DATA_HOME_CHEST_POS, Optional.of(pos));
    }

    public int getHomeRadius() {
        return this.entityData.get(DATA_HOME_RADIUS);
    }

    /** Clamped here too, not just trusted from the client's own already-clamped slider - the
     *  same "don't trust the network payload's own range" discipline SetHomeRadiusPayload's
     *  handler doc comment already calls out. */
    public void setHomeRadius(int radius) {
        this.entityData.set(DATA_HOME_RADIUS, Mth.clamp(radius, MIN_HOME_RADIUS, MAX_HOME_RADIUS));
    }

    public int getWanderRadius() {
        return this.entityData.get(DATA_WANDER_RADIUS);
    }

    /** Clamped here too, not just trusted from the client - same discipline setHomeRadius() above
     *  already applies, reusing the exact same real MIN/MAX range (see DATA_WANDER_RADIUS's own
     *  doc comment for why). */
    public void setWanderRadius(int radius) {
        this.entityData.set(DATA_WANDER_RADIUS, Mth.clamp(radius, MIN_HOME_RADIUS, MAX_HOME_RADIUS));
    }

    /** One generic pair for all three Home Base duties rather than three named ones - see
     *  HomeDuty's own doc comment for why this is a deliberate deviation from the
     *  Mode/Stance/Profile shape, not an inconsistency. */
    public boolean isDutyEnabled(HomeDuty duty) {
        return switch (duty) {
            case DEFEND_HOME -> this.entityData.get(DATA_DEFEND_HOME);
            case CROP_FARMING -> this.entityData.get(DATA_CROP_FARMING);
            case ANIMAL_GATHERING -> this.entityData.get(DATA_ANIMAL_GATHERING);
        };
    }

    public void setDutyEnabled(HomeDuty duty, boolean enabled) {
        switch (duty) {
            case DEFEND_HOME -> this.entityData.set(DATA_DEFEND_HOME, enabled);
            case CROP_FARMING -> this.entityData.set(DATA_CROP_FARMING, enabled);
            case ANIMAL_GATHERING -> this.entityData.set(DATA_ANIMAL_GATHERING, enabled);
        }
    }

    /** Set by RequestDismissalPayload's handler when "Return to Home" is clicked, consumed by
     *  CompanionDismissalGoal.canUse()/start(). Deliberately a plain, non-persisted field - not
     *  SynchedEntityData (the client never needs to see this) and not saved to NBT (losing
     *  "still walking home" across a server restart and just reverting to normal Follow/Wander
     *  is low-stakes, matching the same "not worth persisting" reasoning already used for
     *  several other transient combat-goal fields in this project). Mirrors
     *  CompanionEmergencyRetreatGoal's own "clear-and-drive-via-internal-goal-state" shape - the
     *  request flag itself only needs to survive from the click to the goal's own start(), not
     *  for the whole dismissal journey. */
    private boolean dismissalRequested;

    public void requestDismissal() {
        this.dismissalRequested = true;
    }

    /** Pure peek, no side effect - CompanionDismissalGoal.canUse() uses this (not
     *  consumeDismissalRequest()) specifically so an eligible-but-not-yet-actually-started
     *  request (e.g. a combat goal at the same priority is currently running, so GoalSelector's
     *  own flag-conflict rules never let this goal reach start()) stays pending and gets
     *  re-checked next tick, rather than being silently dropped the instant canUse() was merely
     *  ASKED but the goal didn't actually win control. */
    public boolean isDismissalRequested() {
        return this.dismissalRequested;
    }

    /** Clears the pending flag - called from CompanionDismissalGoal.start(), once the goal has
     *  actually won control and begun the journey, not from canUse(). */
    public void consumeDismissalRequest() {
        this.dismissalRequested = false;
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
        // Same story as updateSwingTime() above, one field over: `attackStrengthTicker` is
        // declared on LivingEntity itself (protected, inheritable), but only Player's own code
        // ever increments or resets it (verified by reading LivingEntity.java AND Player.java
        // directly - Mob/MeleeAttackGoal reference it nowhere at all). Needed for
        // doHurtTarget()'s own sweep-eligibility check below, which mirrors Player.attack()'s
        // real "attack recharge >= 90%" gate - without this increment the ticker would just sit
        // at its initial 0 forever and sweep could never become eligible.
        this.attackStrengthTicker++;
        this.tickWellFedRegen();
        if (!this.level().isClientSide()) {
            this.syncMovementRestriction();
        }
        super.aiStep();
    }

    /**
     * Keeps vanilla's own generic movement-restriction primitive (Mob.restrictTo/
     * isWithinRestriction - real, public, the same one iron golems/villagers use to stay near
     * their village) in sync with the CURRENT mode every tick, rather than special-casing every
     * mutation site (setMode/setHomePos/setHomeRadius/setWanderRadius) individually - always
     * correct regardless of when Home is (re)set, the radius sliders change mid-session, or the
     * companion switches between HOME and WANDER. This alone is what makes
     * CompanionHomeWanderGoal/CompanionBedSleepGoal (HOME, M4) and CompanionWanderGoal (WANDER,
     * Bounded Wander) respect their own radius with zero extra bounding code in any of them -
     * they all already check isWithinRestriction() internally (real vanilla
     * RandomPos/GoalUtils/MoveToBlockGoal).
     *
     * Named "movement" rather than "home" since Bounded Wander made this the one real consumer
     * of Mob's single restriction slot for BOTH modes (Mob.restrictTo()/clearRestriction() hold
     * exactly one center+radius at a time, not one per mode - confirmed by reading Mob directly -
     * so this can never be two separate sync methods without them fighting over that one slot).
     * HOME is checked first and wins if both HomePos and a live WANDER anchor happen to be set
     * (impossible in practice - CompanionMode is a single value, never both modes at once - but
     * the ordering is still worth being explicit about).
     *
     * NOTE (accepted, minor): this restriction is a real 3D sphere (isWithinRestriction uses
     * BlockPos.distSqr, including Y), while HomeRadius is otherwise visualized in this project as
     * a flat horizontal circle (see HomeRadiusDebugRenderer's own "flat circle outline" doc
     * comment). For a very tall/multi-level base this restriction is therefore slightly MORE
     * conservative than the drawn circle - a safe-direction discrepancy, not a functional bug.
     */
    private void syncMovementRestriction() {
        if (this.getMode() == CompanionMode.HOME && this.getHomePos().isPresent()) {
            this.restrictTo(this.getHomePos().get(), this.getHomeRadius());
        } else if (this.getMode() == CompanionMode.WANDER && this.wanderAnchor != null) {
            this.restrictTo(this.wanderAnchor, this.getWanderRadius());
        } else if (this.hasRestriction()) {
            this.clearRestriction();
        }
    }

    /** Flat "well fed" duration granted by eating ANY real food item, regardless of type -
     *  deliberately NOT scaled by nutrition or any other stat. Peter's own explicit correction:
     *  no hunger system, no bookkeeping, no "which food is better" to think about - eating food
     *  is a simple, occasional bonus, not something to manage. Every food item does the exact
     *  same thing: a flat 30-second window of passive regen, full stop. */
    private static final int WELL_FED_DURATION_TICKS = 600;
    /** Vanilla's own real slow-regen interval (FoodData.tick()'s foodLevel&gt;=18 branch,
     *  verified against source) - 80 ticks, 4 seconds, +1 HP. */
    private static final int REGEN_INTERVAL_TICKS = 80;
    private int wellFedTicks;
    private int regenTickTimer;

    /** Called by CompanionHealingConsumption whenever real food finishes being eaten - see
     *  tickWellFedRegen()'s own doc comment for the full reasoning. Not additive with itself in
     *  any special way - just resets the flat window, so eating again before it expires simply
     *  refreshes it rather than stacking durations. */
    public void addWellFed() {
        this.wellFedTicks = WELL_FED_DURATION_TICKS;
    }

    /** Whether a well-fed regen window from a previous bite is still actively counting down -
     *  lets CompanionHealthEatingGoal avoid eating MORE food while it's already passively
     *  healing from the last piece, rather than spamming through its whole supply one bite per
     *  cooldown tick just because health hasn't crossed back above the eating threshold yet
     *  (regen is deliberately slow, vanilla's own real rate, so it can take a while). */
    public boolean isWellFed() {
        return this.wellFedTicks > 0;
    }

    /**
     * Real vanilla player passive health regen (verified against source, not guessed) is driven
     * entirely by the hunger/saturation system - eating food itself never heals directly, it
     * just raises foodLevel/saturationLevel, and separately, EVERY tick, FoodData.tick() checks
     * "is hunger high enough and is the player hurt" - if so, heals over time (the slow, common
     * path: 1 HP every 80 ticks / 4 seconds once foodLevel &gt;= 18). A companion has no hunger/
     * saturation system at all to plug into, so plain food (bread, meat - anything without a
     * real FoodProperties.effects() entry) genuinely did nothing for it, matching what plain
     * food ALSO does for a player: nothing, directly. Peter asked for a companion-side
     * equivalent of just that regen-over-time PERK, explicitly NOT a hunger system - no gauge,
     * no depletion, no requirement to keep feeding it, no penalty for never feeding it at all.
     * This is that perk: a flat countdown started by eating any real food (see addWellFed()),
     * which heals at exactly vanilla's own real slow rate while it's still counting down AND
     * the companion is actually hurt, then simply expires on its own with no consequence.
     * Deliberately not persisted across save/load - a short-lived bonus (30 seconds at most),
     * not core stat data worth the extra NBT.
     */
    private void tickWellFedRegen() {
        if (this.wellFedTicks <= 0) {
            return;
        }
        this.wellFedTicks--;
        if (this.getHealth() < this.getMaxHealth()) {
            this.regenTickTimer++;
            if (this.regenTickTimer >= REGEN_INTERVAL_TICKS) {
                this.heal(1.0F);
                this.regenTickTimer = 0;
            }
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        // Claims Goal.Flag.MOVE (real vanilla PanicGoal precedent for "claim MOVE to force a
        // flee") at priority 2 - low enough to preempt the attack goals(3)/Follow(4) it needs
        // to interrupt, but still above Sit(1)/Float(0) so an explicit STAY order isn't
        // overridden by an emergency retreat. Deliberately never touches setTarget() - see the
        // goal's own class doc for why (three of the four target-selector goals are edge-
        // triggered on an already-consumed hurt-event timestamp, so clearing the target would
        // often mean it never gets re-acquired for the same fight under REACTIVE, the
        // documented default stance).
        this.goalSelector.addGoal(2, new CompanionEmergencyRetreatGoal(this));
        // No MOVE/LOOK flags (see the goal's own class doc), so it never competes with the
        // combat/follow/wander goals for priority - registered at a LOWER priority number than
        // the two attack goals below specifically so it runs first each tick (GoalSelector
        // evaluates canUse() in priority order) and the right weapon category is already
        // equipped by the time those goals check what's in MAINHAND.
        this.goalSelector.addGoal(2, new CompanionWeaponSelectionGoal(this));
        // No MOVE/LOOK/TARGET flags either (same shape as CompanionWeaponSelectionGoal right
        // above, same priority for the same reason - a side-effecting check should run before the
        // combat goals below decide anything this tick, though its own internal 20-tick throttle
        // means exact same-tick ordering between the two doesn't materially matter either way).
        // Fixes the real bug Peter reported: a hostile aggro'd onto the companion from outside a
        // fenced arena (genuinely no path in, ever) that the companion kept trying to engage
        // instead of switching to something it could actually fight - see the goal's own class
        // doc for why this needs to be a separate, general safety net rather than a fix inside
        // the four target-selector goals themselves.
        this.goalSelector.addGoal(2, new CompanionTargetReachabilityGoal(this));
        // No MOVE/LOOK/TARGET flags either, same shape as the two goals right above - a pure
        // per-tick reflex, never "running." Peter's own ask: ordinary (below-swarm) combat should
        // also hit whichever hostile is actually closest/currently chasing, not stay fixated on
        // whatever companion.getTarget() happens to be - generalizes Kiting's own "hit nearest
        // chaser" reflex (below, priority 3) down to normal 1-2 hostile fights. Explicitly skips
        // while isAggressive() (Kiting's own active-lifetime flag) to avoid double-attacking the
        // same hostile Kiting is already handling itself - see the goal's own class doc for the
        // full reasoning.
        this.goalSelector.addGoal(2, new CompanionActiveDefenseGoal(this));
        // Lantern Behavior - same flagless "side-effecting reflex" shape as the three goals
        // right above (canContinueToUse() always false, everything happens inside canUse() as a
        // side effect) - never competes with anything for MOVE/LOOK/TARGET, priority number is
        // nominal here too.
        this.goalSelector.addGoal(2, new CompanionLanternGoal(this));
        // Priority 3, sub-milestone 3/5 (Swarm Kiting) - the whole 3-7 tier below was shifted up
        // by one integer (previously 3-6) specifically to open this slot. GoalSelector's own
        // flag-preemption rule (WrappedGoal.canBeReplacedBy: this.isInterruptable() &amp;&amp;
        // other.getPriority() &lt; this.getPriority(), strictly-less-than, verified against real
        // source) means this goal MUST sit strictly below CompanionEmergencyRetreatGoal(2) - a
        // health-critical retreat always wins over a kiting maneuver - and strictly above the
        // attack goals below so it can force-stop an already-running melee fight the instant a
        // 3rd chaser appears mid-combat. No integer exists between 2 and 3 without renumbering;
        // sharing priority 2 with EmergencyRetreat would have permanently locked EmergencyRetreat
        // out whenever Kiting was already running (same-priority goals can never preempt each
        // other) - the identical trap CompanionHealthEatingGoal's own priority-5-&gt;3 move
        // (documented below) already proved out once before in this exact file. Depends on
        // CompanionWeaponSelectionGoal(2) having already run this tick and resolved the mainhand
        // category - same ordering dependency CompanionMeleeAttackGoal's own canWieldMelee()
        // already relies on, safe here for the identical reason (registered after it, in
        // ascending-priority insertion order).
        this.goalSelector.addGoal(3, new CompanionKitingGoal(this));
        // Priority 4, ahead of CompanionFollowGoal (now 5) - whenever either attack goal has a
        // target to chase (only ever set by the stance-gated target-selector goals below), it
        // preempts ordinary following/wandering for the shared MOVE/LOOK flags, same relative
        // ordering vanilla's own Wolf uses (MeleeAttackGoal(5) < FollowOwnerGoal(6)). No stance
        // check needed here: if PASSIVE means no target-selector goal ever calls setTarget(...),
        // these goals' own canUse() (which requires mob.getTarget() != null) naturally never
        // fires - one gate to keep in sync, not two. Melee and ranged share this same priority
        // number - GoalSelector allows that, and in practice they're mutually exclusive (each
        // gates on CombatProfile plus, for ranged, actually holding a bow), so at most one of
        // them is ever actually usable at once.
        this.goalSelector.addGoal(4, new CompanionMeleeAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(4, new CompanionRangedAttackGoal(this));
        // Priority 4, tied with the attack goals right above - NOT left at 5 (alongside
        // CompanionEquipmentUpgradeGoal below), which is where this goal used to live back when
        // it was flagless. Real bug Peter reported ("quite a delay before it eats"), root-caused
        // by re-reading GoalSelector's own flag-preemption rule (WrappedGoal.canBeReplacedBy:
        // this.isInterruptable() && other.getPriority() &lt; this.getPriority()) once this goal
        // claimed Flag.MOVE/Flag.LOOK (added several rounds back, in the real-held-item-process
        // correction - the priority number was never revisited when that happened): at the old
        // priority 5 it could never preempt CompanionFollowGoal (then priority 4) - 5 is not less
        // than 4 - so whenever Follow was actively running (owner moving around nearby,
        // completely normal while testing or playing), Eating was structurally blocked from ever
        // starting at all, not just slow to react, until Follow released MOVE on its own (owner
        // standing still long enough for it to catch up). Moving up to (what is now, after the
        // Kiting-goal renumbering above) priority 4 lets it preempt Follow immediately once
        // canUse() goes true. Safe to share priority 4 with the attack goals - no new conflict:
        // Eating's own canUse() already refuses to start while getTarget() != null, and the
        // attack goals require a target to run at all, so the two are already mutually exclusive
        // by their own logic regardless of priority number. Still correctly ranked below
        // CompanionEmergencyRetreatGoal(2)/CompanionKitingGoal(3) - a genuinely critical retreat
        // or an active kiting maneuver should still win over a casual top-up bite.
        this.goalSelector.addGoal(4, new CompanionHealthEatingGoal(this));
        // M2 (Smart Dismissal) - priority 4, TIED with the attack/eating goals above on purpose:
        // same-priority goals never preempt each other, so an active fight/heal simply keeps
        // running (the dismissal request stays pending, re-checked every tick via
        // isDismissalRequested() - see that method's own doc comment) until it naturally ends,
        // rather than "go home" yanking control away mid-combat. Still strictly above
        // CompanionFollowGoal(5)/CompanionWanderGoal(7) so it cleanly interrupts either.
        this.goalSelector.addGoal(4, new CompanionDismissalGoal(this));
        this.goalSelector.addGoal(5, new CompanionFollowGoal(this, 1.0D, 3.0F, 1.5F));
        // No MOVE/LOOK flags (see the goal's own class doc) so it never competes with the
        // combat/follow/wander goals above and below it for priority - priority number here is
        // mostly nominal, just filling the one open slot in this list.
        this.goalSelector.addGoal(6, new CompanionEquipmentUpgradeGoal(this));
        this.goalSelector.addGoal(7, new CompanionWanderGoal(this, 1.0D));
        // M4 (Idle Base Life) - priorities 8/9, both gated on mode == HOME (see CompanionMode's
        // own doc comment) so neither ever competes with FOLLOW(5)/WANDER(7), which already
        // exclude themselves via their own mode gates. Sleep(8) sits above idle-Wander(9) so it
        // can preempt an in-progress idle stroll the instant it's night and a bed is found
        // (WrappedGoal.canBeReplacedBy is strictly-less-than); both still lose to everything at
        // 0-7, so any real combat/dismissal/eating need immediately overrides idle base life.
        this.goalSelector.addGoal(8, new CompanionBedSleepGoal(this));
        this.goalSelector.addGoal(9, new CompanionHomeWanderGoal(this, 1.0D));

        // Ordered to match vanilla Wolf's own target-selector priority (defend owner > assist
        // owner > self-defense) for the first three, then M5's home-defense duty ahead of general
        // AGGRESSIVE hunting - see CompanionDefendHomeGoal's own class doc for why that specific
        // ordering (not the reverse) is required to keep its "never chase past HomeRadius"
        // guarantee airtight: real vanilla WrappedGoal.canBeReplacedBy only lets a strictly lower
        // priority NUMBER preempt an already-running goal, so CompanionHuntHostilesGoal(5) can
        // never hijack an in-progress CompanionDefendHomeGoal(4) fight and carry it past the
        // boundary using HuntHostiles' own boundary-unaware continuation rules, while
        // CompanionDefendHomeGoal(4) CAN still preempt an in-progress HuntHostiles(5) chase the
        // instant a separate hostile enters HomeRadius - the behaviorally correct direction. See
        // each class's own javadoc for which CombatStance tier activates it.
        this.targetSelector.addGoal(1, new CompanionDefendOwnerGoal(this));
        this.targetSelector.addGoal(2, new CompanionAssistOwnerGoal(this));
        this.targetSelector.addGoal(3, new CompanionSelfDefenseGoal(this).setAlertOthers());
        this.targetSelector.addGoal(4, new CompanionDefendHomeGoal(this));
        this.targetSelector.addGoal(5, new CompanionHuntHostilesGoal(this));
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        // Refuse to fight other tamed animals regardless of whose pet they are - a cheap,
        // defense-in-depth safety net against friendly fire (matches vanilla Wolf's own
        // override of this exact method). TamableAnimal.canAttack() already refuses to target
        // the owner specifically; this covers the broader "don't attack someone's pet" case.
        return !(target instanceof TamableAnimal tamed && tamed.isTame());
    }

    /**
     * Real bug Peter reported: two same-owner companions fighting each other in "chaotic"
     * multi-companion combat. Root-caused against real vanilla source, not guessed:
     * performSweepAttack() already excludes `isAlliedTo(nearby)` from its secondary-hit sweep
     * (mirrors Player.attack()'s own sweep-loop exclusion list) - but real vanilla
     * Entity.isAlliedTo(Entity) is PURELY scoreboard-Team-based
     * (`getTeam() != null ? getTeam().isAlliedTo(team) : false`), and this mod never assigns
     * companions to a scoreboard team, so that exclusion was a complete no-op for same-owner
     * companions. Two companions finishing off the same hostile in melee range would sweep-clip
     * each other, and since CompanionSelfDefenseGoal's own real vanilla base (HurtByTargetGoal)
     * never consults wantsToAttack() at all (only OwnerHurtByTargetGoal/OwnerHurtTargetGoal do -
     * confirmed via decompiled source), the hit companion's self-defense would retaliate for
     * real, escalating into an actual fight from there.
     *
     * Fixes the root cause directly: once this returns true for a same-owner tamed companion (or
     * the owner itself), performSweepAttack()'s EXISTING exclusion starts actually working,
     * without needing to touch that method at all. Deliberately broader than "just other
     * CompanionEntity instances" - matches wantsToAttack()'s own already-established "any tamed
     * animal" philosophy, so a player's other pets (a tamed wolf, say) alongside a companion also
     * won't be swept into a fight.
     */
    @Override
    public boolean isAlliedTo(Entity entity) {
        if (super.isAlliedTo(entity)) {
            return true;
        }
        LivingEntity myOwner = this.getOwner();
        if (myOwner == null) {
            return false;
        }
        return entity == myOwner || (entity instanceof TamableAnimal tamed && tamed.isTame() && tamed.getOwner() == myOwner);
    }

    /**
     * Peter's own ask: let a player give up a companion entirely - no longer under their control,
     * free to be tamed by someone else (mobInteract()'s own existing `!isTame()` branch already
     * handles that for free, real vanilla TamableAnimal.tame() doesn't care who tamed it before),
     * or genuinely killed (real drops, real removal) - see CompanionDeathRecoveryListener's own
     * isTame() gate for the other half of that.
     *
     * Deliberately wipes Home Base state (HomePos/HomeChestPos/HomeRadius/duties, Mode reset to
     * WANDER) rather than leaving it intact - a genuinely fresh start for whoever claims it next,
     * rather than a new owner instantly learning exactly where the previous owner's base and
     * storage chest are just by claiming an old companion. Inventory/equipment and CombatStance/
     * CombatProfile are NOT touched - neither is sensitive/location data, and Peter's own spec
     * only mentions dropping inventory once the released companion is actually killed, not on
     * release itself.
     */
    public void release() {
        LivingEntity formerOwner = this.getOwner();

        this.setTame(false, false);
        this.setOwnerUUID(null);
        this.entityData.set(DATA_HOME_POS, Optional.empty());
        this.homeDimension = null;
        this.entityData.set(DATA_HOME_CHEST_POS, Optional.empty());
        this.setHomeRadius(DEFAULT_HOME_RADIUS);
        for (HomeDuty duty : HomeDuty.values()) {
            this.setDutyEnabled(duty, false);
        }
        // setMode()'s own setOrderedToSit() side effect correctly clears sit for free if the
        // companion was in STAY mode - no separate call needed.
        this.setMode(CompanionMode.WANDER);

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.0D, this.getZ(), 15, 0.3, 0.4, 0.3, 0.02);
        }
        // Real vanilla "a leash bond was broken" sound - the closest fitting real precedent for
        // "this tamed animal's bond to its owner just ended," distinct from Dismissal's own
        // ENDERMAN_TELEPORT ("walked away") and Death Recovery's own TOTEM_USE ("survived a
        // killing blow").
        this.level().playSound(null, this.blockPosition(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.NEUTRAL, 1.0F, 1.0F);
        if (formerOwner instanceof ServerPlayer formerOwnerPlayer) {
            formerOwnerPlayer.displayClientMessage(
                    Component.literal("You have released your companion. It can now be claimed by anyone - or killed for real."), false
            );
        }
    }

    /**
     * A companion should never silently despawn purely from being far from any player - real
     * vanilla Mob.checkDespawn() would otherwise eventually discard() a non-persistent mob past
     * its EntityType's own despawn distance, and neither TamableAnimal nor this class previously
     * overrode anything to prevent that (confirmed via decompiled source: real vanilla tameness
     * alone does NOT set persistenceRequired). This was already a latent gap for an ordinary
     * owned companion stationed at home while its owner adventures far away (M4/M5), and now
     * matters even more directly for a released() companion, which Peter's own spec explicitly
     * expects to stick around until someone actually claims or kills it, not vanish on its own.
     */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    /**
     * Guaranteed drop (real vanilla convention - any value &gt; 1.0F, matching Mob's own
     * setGuaranteedDrop()) for every equipped item on a real death, rather than vanilla's own low
     * random default (0.085F, meant for "a naturally spawned mob's equipment sometimes drops").
     * Peter's own explicit spec for a released-then-killed companion: "it will drop its contents
     * that it was holding" - unconditionally, not usually. Harmless to leave unconditional here -
     * a still-owned, tamed companion's death is always canceled before any drop logic is ever
     * reached at all (CompanionDeathRecoveryListener), so this only ever matters post-release.
     */
    @Override
    public float getEquipmentDropChance(EquipmentSlot slot) {
        return 2.0F;
    }

    /**
     * Real vanilla Mob.dropCustomDeathLoot() already handles the 6 equipment slots (gated on
     * getEquipmentDropChance() above) via its own super call - but has no idea this class's own
     * separate hotbar/storage `inventory` container exists at all, since it was never wired into
     * any vanilla death-loot path (confirmed - see CompanionDeathRecoveryListener's own doc
     * comment, written when that was still true for every companion unconditionally). Now that a
     * released() companion can die for real, its own inventory needs to spill too -
     * Containers.dropContents() is the same real, generic vanilla utility block-entity containers
     * themselves use for exactly this (e.g. a destroyed chest).
     */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, damageSource, recentlyHit);
        Containers.dropContents(this.level(), this, this.inventory);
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
        // Full reimplementation of Mob.doHurtTarget() (verified against real source, not
        // guessed) rather than calling super and adjusting after the fact - the crit multiplier
        // has to be applied to `damage` BEFORE target.hurt(...) is ever called, and that call
        // happens deep inside Mob's own version with no seam to inject into from outside. This
        // mirrors the real body exactly (damage attribute -> enchantment modification ->
        // target.hurt -> knockback/post-attack-effects/sound on a landed hit) with the crit
        // condition/multiplier/feedback folded in at the same points Player.attack() itself
        // folds its own crit handling in.
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        DamageSource damageSource = this.damageSources().mobAttack(this);
        if (this.level() instanceof ServerLevel serverLevel) {
            damage = EnchantmentHelper.modifyDamage(serverLevel, this.getWeaponItem(), target, damageSource, damage);
        }

        // Real vanilla PLAYER critical-hit condition (Player.attack()'s own flag1, verified
        // against source) - mobs have no crit concept at all natively (Mob.doHurtTarget just
        // deals flat attribute damage, confirmed by reading it directly), so this is genuinely
        // new behavior, not something already lurking in the inherited method. Deliberately
        // omits the ONE player-only piece of that condition - attackStrengthScale() > 0.9F, a
        // charge-up mechanic tied to the player's own attack-cooldown UI that a Mob's melee
        // attack doesn't use or scale by at all, so every companion swing already counts as
        // "fully wound up." Everything else carries over exactly: falling (not on ground, not
        // climbing, not in water, no blindness, not a passenger), not sprinting, target must be
        // a LivingEntity. The companion's own real parkour pathfinding already puts it airborne
        // mid-jump routinely, so this genuinely triggers during real gameplay the same way a
        // player's own jump-attack crit does - "if given the time or breathing room," matching
        // Peter's own framing, not guaranteed on every single hit.
        boolean isCrit = this.fallDistance > 0.0F
                && !this.onGround()
                && !this.onClimbable()
                && !this.isInWater()
                && !this.hasEffect(MobEffects.BLINDNESS)
                && !this.isPassenger()
                && !this.isSprinting()
                && target instanceof LivingEntity;
        if (isCrit) {
            damage *= 1.5F; // the real vanilla crit multiplier
        }

        // Real vanilla sweep-attack eligibility (Player.attack()'s own flag2 condition,
        // verified against source), adapted for a Mob attacker rather than assumed to translate
        // 1:1: attackStrengthScale > 0.9F needs its own tracking here (see the aiStep()/
        // attackStrengthTicker doc comments - nothing in the Mob hierarchy increments or resets
        // that field on its own), roughly-stationary (walkDist delta under movement speed,
        // exactly like the real player check - both fields/methods are genuinely generic on
        // Entity/LivingEntity, not player-only), grounded, not already a crit (crit requires
        // airborne, sweep requires grounded, so these are mutually exclusive by construction
        // anyway - kept explicit to mirror vanilla's own structure), and the held weapon
        // actually supports the SWORD_SWEEP item ability - the same real NeoForge check vanilla
        // itself uses (not a hardcoded SwordItem check), so a modded sword that registers this
        // ability sweeps too, matching Peter's own explicit ask ("any weapon from a mod that
        // has this requirement").
        float attackStrengthScale = Mth.clamp((float) this.attackStrengthTicker / this.getCompanionAttackStrengthDelay(), 0.0F, 1.0F);
        double walkDistDelta = this.walkDist - this.walkDistO;
        boolean canSweep = attackStrengthScale > 0.9F
                && !isCrit
                && this.onGround()
                && walkDistDelta < (double) this.getSpeed()
                && this.getWeaponItem().canPerformAction(ItemAbilities.SWORD_SWEEP);

        boolean landed = target.hurt(damageSource, damage);
        if (landed) {
            float knockback = this.getKnockback(target, damageSource);
            if (knockback > 0.0F && target instanceof LivingEntity livingTarget) {
                livingTarget.knockback(
                        knockback * 0.5F,
                        Mth.sin(this.getYRot() * (float) (Math.PI / 180.0)),
                        -Mth.cos(this.getYRot() * (float) (Math.PI / 180.0))
                );
                this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 1.0, 0.6));
            }
            if (this.level() instanceof ServerLevel serverLevel) {
                EnchantmentHelper.doPostAttackEffects(serverLevel, target, damageSource);
            }
            this.setLastHurtMob(target);
            this.playAttackSound();

            if (isCrit && this.level() instanceof ServerLevel serverLevel) {
                // Real vanilla crit feedback: the same sound Player.attack() plays on its own
                // flag1 branch, and a burst of the same ParticleTypes.CRIT particles at the
                // target. The real player-side visual (LocalPlayer.crit() -> particleEngine.
                // createTrackingEmitter(...), verified by reading LocalPlayer.java directly) is
                // a client-only, local-player-only API that can't be called for an arbitrary
                // server-side Mob - ServerLevel.sendParticles(...) is the real general
                // server->all-nearby-clients equivalent (the same method Player.sweepAttack()
                // itself already uses for ITS OWN particle burst), just aimed at the target's
                // position instead of tracking it continuously.
                this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.0F);
                serverLevel.sendParticles(
                        ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(),
                        10, 0.3, 0.3, 0.3, 0.0
                );
            }

            if (canSweep && this.level() instanceof ServerLevel serverLevel) {
                this.performSweepAttack(serverLevel, target, damage, damageSource);
            }
        }

        this.attackStrengthTicker = 0; // real vanilla resets this after every attack, hit or miss
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] combat attack: target={} landed={} damage={} crit={} sweep={}",
                    target, landed, damage, isCrit, canSweep
            );
        }
        return landed;
    }

    /** Mirrors Player.getCurrentItemAttackStrengthDelay() (real formula, verified against
     *  source) - full recharge in ticks for the entity's own current ATTACK_SPEED attribute
     *  (which, per createAttributes()'s own doc comment, reflects whatever weapon is actually
     *  equipped via the generic equip-attribute-sync mechanism, same as a player's would). */
    private float getCompanionAttackStrengthDelay() {
        return (float) (1.0D / this.getAttributeValue(Attributes.ATTACK_SPEED) * 20.0D);
    }

    /** Whether the companion's own melee swing has fully recharged, per the same real
     *  ATTACK_SPEED-driven timing doHurtTarget() itself already uses for its crit/sweep
     *  eligibility window above - exposed as a public accessor so CompanionKitingGoal (which
     *  calls doHurtTarget(Entity) directly on a dynamically-retargeted hostile, rather than
     *  going through vanilla MeleeAttackGoal's own private ticksUntilNextAttack field) can gate
     *  its own attack timing on the SAME real cooldown the swing itself will reset, instead of
     *  inventing a second, parallel cooldown concept. attackStrengthTicker is `protected` on
     *  LivingEntity - reachable here since this class body IS a subclass of LivingEntity (JLS
     *  6.6.2), but not reachable from a separate Goal class merely holding a CompanionEntity
     *  reference, same reasoning already documented for canReplaceCurrentItem() elsewhere in
     *  this file - hence this accessor. */
    public boolean isAttackReady() {
        return this.attackStrengthTicker >= this.getCompanionAttackStrengthDelay();
    }

    /**
     * The actual sweep - hits every other LivingEntity in a box around the PRIMARY target (real
     * vanilla default sweep hit-box geometry, target.getBoundingBox().inflate(1.0, 0.25, 1.0) -
     * confirmed from IItemExtension.getSweepHitBox()'s own real default body; not called
     * directly since that method is hard-typed to take a Player as the attacker, not a generic
     * LivingEntity, so it can't be invoked for a Mob at all - this replicates the same real
     * default geometry directly instead of going through that player-only indirection),
     * excluding self, the primary target (already hit above), allies, and marker armor stands -
     * same exclusions Player.attack()'s own sweep loop uses. Secondary-hit damage uses
     * EnchantmentHelper.modifyDamage() (the Mob-appropriate generic enchantment path, matching
     * how the primary hit's own damage was computed above) rather than Player-only
     * getEnchantedDamage() (confirmed to be an empty no-op on the base LivingEntity class -
     * only Player overrides it with real logic).
     */
    private void performSweepAttack(ServerLevel serverLevel, Entity primaryTarget, float damage, DamageSource damageSource) {
        float sweepDamageBase = 1.0F + (float) this.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO) * damage;
        double reachSqr = Mth.square(this.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
        for (LivingEntity nearby : this.level().getEntitiesOfClass(LivingEntity.class, primaryTarget.getBoundingBox().inflate(1.0D, 0.25D, 1.0D))) {
            if (nearby == this || nearby == primaryTarget || this.isAlliedTo(nearby)
                    || (nearby instanceof ArmorStand armorStand && armorStand.isMarker())
                    || this.distanceToSqr(nearby) >= reachSqr) {
                continue;
            }
            float secondaryDamage = EnchantmentHelper.modifyDamage(serverLevel, this.getWeaponItem(), nearby, damageSource, sweepDamageBase);
            nearby.knockback(
                    0.4F,
                    Mth.sin(this.getYRot() * (float) (Math.PI / 180.0)),
                    -Mth.cos(this.getYRot() * (float) (Math.PI / 180.0))
            );
            nearby.hurt(damageSource, secondaryDamage);
            EnchantmentHelper.doPostAttackEffects(serverLevel, nearby, damageSource);
        }

        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.0F);
        // Real vanilla sweep-particle call (Player.sweepAttack()'s own body, verified against
        // source), just aimed from this entity's own position/facing instead of the player's.
        double facingX = -Mth.sin(this.getYRot() * (float) (Math.PI / 180.0));
        double facingZ = Mth.cos(this.getYRot() * (float) (Math.PI / 180.0));
        serverLevel.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX() + facingX, this.getY(0.5), this.getZ() + facingZ, 0, facingX, 0.0, facingZ, 0.0);
    }

    /**
     * Health &amp; Resource Management (multi-mob AI overhaul, sub-milestone 1/5) - finds the
     * hotbar slot of the single best "healing item," WITHOUT consuming it. Two passes, strongest
     * benefit first: (1) a food item whose real FoodProperties.effects() list is non-empty
     * (golden apple's real Regeneration+Absorption, etc. - verified during planning:
     * Foods.GOLDEN_APPLE has real effects, Foods.GOLDEN_CARROT has none) or a potion with at
     * least one real effect - both apply an immediate, strong benefit; (2) only if nothing from
     * pass one exists, ANY plain food item at all (bread, meat, whatever - just needs real
     * FoodProperties), which grants the flat passive-regen "well fed" perk instead (see
     * addWellFed()) - a real but gentler bonus, correctly deprioritized behind the stronger
     * pass-one items rather than competing with them index-by-index.
     *
     * Query-only, deliberately - ai.combat.CompanionHealingConsumption is what actually drives
     * the real equip/use/consume(/throw) process across multiple ticks once it has this slot
     * index, replacing an earlier version where this same method both found AND instantly
     * consumed the item in one call - Peter reported that version skipped the real held-item
     * animation/particles a player gets, and splash potions need to be thrown, not drunk, which
     * an instant single-call design can't represent at all.
     *
     * @return the hotbar slot index of the best healing item, or -1 if none found
     */
    public int findBestHealingItemSlot() {
        int plainFoodFallback = -1;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (candidate.isEmpty()) {
                continue;
            }
            FoodProperties foodProperties = candidate.getFoodProperties(this);
            if (foodProperties != null) {
                if (!foodProperties.effects().isEmpty()) {
                    return i;
                }
                if (plainFoodFallback < 0) {
                    plainFoodFallback = i;
                }
                continue;
            }
            if (candidate.getItem() instanceof PotionItem && hasRealEffects(candidate)) {
                return i;
            }
        }
        return plainFoodFallback;
    }

    /** Whether a potion stack actually has at least one real effect - shared by
     *  findBestHealingItemSlot() (deciding whether it's worth grabbing) and drinkPotion()
     *  (deciding whether there's anything to apply). */
    private static boolean hasRealEffects(ItemStack potionStack) {
        PotionContents potionContents = potionStack.get(DataComponents.POTION_CONTENTS);
        if (potionContents == null) {
            return false;
        }
        for (MobEffectInstance ignored : potionContents.getAllEffects()) {
            return true;
        }
        return false;
    }

    /**
     * Replicates the real effect-application core of PotionItem.finishUsingItem() (verified
     * during planning, not guessed) for a generic companion rather than calling that
     * Player-shaped method directly (it checks `instanceof Player`, awards player stats/
     * advancements - none of which apply here, and critically only consumes the stack
     * `if (player != null)`, which would silently leave a non-player drinker's potion
     * unconsumed forever). Reads the stack's real PotionContents and applies each effect via
     * the same applyInstantenousEffect/addEffect split the real method uses
     * (MobEffect.applyInstantenousEffect explicitly accepts nullable source/indirectSource -
     * confirmed safe to call with null here, no player required), then shrinks the stack the
     * same way (stack.consume(1, this), the same call PotionItem itself uses) unconditionally.
     * Keeps the real method's own `!level.isClientSide()` guard around the effect application -
     * addEffect/applyInstantenousEffect don't self-guard that. Public so
     * CompanionHealingConsumption (ai/combat - a different package) can call it once its own
     * multi-tick drinking process completes.
     *
     * @return true if the stack actually had at least one effect to apply (and was consumed)
     */
    public boolean drinkPotion(ItemStack stack) {
        if (!hasRealEffects(stack)) {
            return false;
        }
        if (!this.level().isClientSide()) {
            PotionContents potionContents = stack.get(DataComponents.POTION_CONTENTS);
            potionContents.forEachEffect(effect -> {
                if (effect.getEffect().value().isInstantenous()) {
                    effect.getEffect().value().applyInstantenousEffect(null, null, this, effect.getAmplifier(), 1.0D);
                } else {
                    this.addEffect(effect);
                }
            });
        }
        stack.consume(1, this);
        return true;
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
            // The 4th arg is "firedFromWeapon" - real vanilla AbstractArrow's own constructor
            // (verified against decompiled source, not guessed) only skips its weapon-validity
            // check when this is Java null; passing ItemStack.EMPTY still counts as "a weapon was
            // given" (non-null) but then immediately fails `firedFromWeapon.isEmpty()`, throwing
            // "Invalid weapon firing an arrow". This is only ever a throwaway test arrow (created
            // purely to read getBaseDamage() for comparison, then discarded below, never actually
            // fired), so it genuinely has no real weapon behind it - null is correct here, not
            // ItemStack.EMPTY. Real crash Peter hit: companion holding a bow, arrows in its
            // hotbar, attacked a mob - selectArrow() ran this exact line server-side and crashed
            // the ticking entity.
            AbstractArrow testArrow = arrowItem.createArrow(this.level(), candidate, this, null);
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
        tag.putString("TetherDistance", this.getTetherDistance().name());
        // Companion Customization - see getSkinId()'s own doc comment; the real Entity.CustomName/
        // CustomNameVisible round-trip for the rename half is already fully handled by
        // super.addAdditionalSaveData() above, nothing to add here for that.
        tag.putString("SkinId", this.getSkinId());
        tag.putBoolean("LanternEnabled", this.isLanternEnabled());
        tag.putBoolean("ArmorHiddenHead", this.isArmorHidden(EquipmentSlot.HEAD));
        tag.putBoolean("ArmorHiddenChest", this.isArmorHidden(EquipmentSlot.CHEST));
        tag.putBoolean("ArmorHiddenLegs", this.isArmorHidden(EquipmentSlot.LEGS));
        tag.putBoolean("ArmorHiddenFeet", this.isArmorHidden(EquipmentSlot.FEET));
        // Home Base Foundation (M1) - NbtUtils.writeBlockPos/readBlockPos is the same real
        // vanilla idiom used broadly (e.g. bed/respawn positions) for a single BlockPos.
        this.getHomePos().ifPresent(pos -> {
            tag.put("HomePos", NbtUtils.writeBlockPos(pos));
            if (this.homeDimension != null) {
                tag.putString("HomeDimension", this.homeDimension.location().toString());
            }
        });
        this.getHomeChestPos().ifPresent(pos -> tag.put("HomeChestPos", NbtUtils.writeBlockPos(pos)));
        tag.putInt("HomeRadius", this.getHomeRadius());
        tag.putInt("WanderRadius", this.getWanderRadius());
        tag.putBoolean("DefendHome", this.isDutyEnabled(HomeDuty.DEFEND_HOME));
        tag.putBoolean("CropFarming", this.isDutyEnabled(HomeDuty.CROP_FARMING));
        tag.putBoolean("AnimalGathering", this.isDutyEnabled(HomeDuty.ANIMAL_GATHERING));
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
        if (tag.contains("TetherDistance")) {
            try {
                this.setTetherDistance(TetherDistance.valueOf(tag.getString("TetherDistance")));
            } catch (IllegalArgumentException ignored) {
                this.setTetherDistance(TetherDistance.DEFAULT);
            }
        }
        if (tag.contains("SkinId")) {
            this.setSkinId(tag.getString("SkinId"));
        }
        if (tag.contains("LanternEnabled")) {
            this.setLanternEnabled(tag.getBoolean("LanternEnabled"));
        }
        if (tag.contains("ArmorHiddenHead")) {
            this.setArmorHidden(EquipmentSlot.HEAD, tag.getBoolean("ArmorHiddenHead"));
        }
        if (tag.contains("ArmorHiddenChest")) {
            this.setArmorHidden(EquipmentSlot.CHEST, tag.getBoolean("ArmorHiddenChest"));
        }
        if (tag.contains("ArmorHiddenLegs")) {
            this.setArmorHidden(EquipmentSlot.LEGS, tag.getBoolean("ArmorHiddenLegs"));
        }
        if (tag.contains("ArmorHiddenFeet")) {
            this.setArmorHidden(EquipmentSlot.FEET, tag.getBoolean("ArmorHiddenFeet"));
        }
        if (tag.contains("CompanionInventory")) {
            ContainerHelper.loadAllItems(tag.getCompound("CompanionInventory"), this.inventory.getItems(), this.registryAccess());
        }
        // Home Base Foundation (M1). NbtUtils.readBlockPos() already returns Optional, so
        // ifPresent() alone covers "was HomePos ever set" - no separate tag.contains() check
        // needed the way the enum fields above need one.
        NbtUtils.readBlockPos(tag, "HomePos").ifPresent(pos -> {
            this.entityData.set(DATA_HOME_POS, Optional.of(pos));
            if (tag.contains("HomeDimension")) {
                try {
                    this.homeDimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("HomeDimension")));
                } catch (RuntimeException ignored) {
                    // Malformed/unparsable dimension id somehow saved - leave homeDimension null
                    // rather than fail the whole load; the coordinates themselves still loaded
                    // fine above, matching this file's own "no surprise behavior change, degrade
                    // gracefully" fallback style used for the enum fields above.
                    this.homeDimension = null;
                }
            }
        });
        NbtUtils.readBlockPos(tag, "HomeChestPos").ifPresent(pos -> this.entityData.set(DATA_HOME_CHEST_POS, Optional.of(pos)));
        if (tag.contains("HomeRadius")) {
            this.setHomeRadius(tag.getInt("HomeRadius"));
        }
        if (tag.contains("WanderRadius")) {
            this.setWanderRadius(tag.getInt("WanderRadius"));
        }
        if (tag.contains("DefendHome")) {
            this.setDutyEnabled(HomeDuty.DEFEND_HOME, tag.getBoolean("DefendHome"));
        }
        if (tag.contains("CropFarming")) {
            this.setDutyEnabled(HomeDuty.CROP_FARMING, tag.getBoolean("CropFarming"));
        }
        if (tag.contains("AnimalGathering")) {
            this.setDutyEnabled(HomeDuty.ANIMAL_GATHERING, tag.getBoolean("AnimalGathering"));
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
