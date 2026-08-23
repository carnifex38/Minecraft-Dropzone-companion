package com.dorosz.dropzone.ai.combat;

import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.LingeringPotionItem;
import net.minecraft.world.item.SplashPotionItem;

/**
 * Drives the real, visible, multi-tick process of the companion using a healing item from its
 * hotbar - eating/drinking with the real vanilla held-item animation and particles, or equipping
 * and throwing a splash/lingering potion instead of drinking it - rather than the instant
 * single-call version this replaced (Peter reported that version skipped the real held-item
 * process a player goes through entirely: no visible switch to holding the item, no animation,
 * no particles, and a splash potion should be thrown, not drunk).
 *
 * Not a Goal itself - a plain tick-driven state machine, mirroring ai.pathfinding.
 * PathExecutionController's own established shape, owned and ticked by whichever goal is
 * currently using it (CompanionHealthEatingGoal, or CompanionEmergencyRetreatGoal's own
 * healing phase).
 *
 * See the plan's own research notes for exactly why each path works the way it does - in short:
 * food's whole animation -&gt; particles -&gt; effect -&gt; consumption chain is fully automatic
 * once startUsingItem() is called (LivingEntity.updatingUsingItem() drives all of it
 * generically for ANY LivingEntity, and Item.finishUsingItem()'s real default body is exactly
 * companion.eat(...)); potions need a one-tick-early manual intervention because
 * PotionItem.finishUsingItem()'s real stack consumption is gated behind `player != null` and
 * would otherwise leave a non-player drinker's potion unconsumed forever; splash/lingering
 * potions are never drunk in vanilla at all (ThrowablePotionItem.use() throws immediately
 * instead of entering the hold-to-drink flow), so they get their own equip-then-throw phase.
 */
public class CompanionHealingConsumption {
    private enum Phase { IDLE, THROW_WINDUP, USING_FOOD, USING_POTION }

    /** How long the potion is visibly held in MAINHAND before being thrown - long enough to
     *  actually be seen, short enough not to feel like a real combat delay. */
    private static final int THROW_WINDUP_TICKS = 10;
    /** Steep-downward, short-range toss aimed at the companion's own feet (not a real forward
     *  throw) - a self-heal needs the burst to reliably reach the companion itself. */
    private static final float THROW_VELOCITY = 0.35F;

    private final CompanionEntity companion;
    private Phase phase = Phase.IDLE;
    private int hotbarSlot = -1;
    private ItemStack displacedHandItem = ItemStack.EMPTY;
    private int windupTicksRemaining;
    /** Our OWN reference to the potion being drunk, captured once at tryStart() - deliberately
     *  NOT re-read from companion.getUseItem() at completion time. See the USING_POTION case in
     *  tick() for why: a live reproduction showed getUseItem() reading back as empty air right
     *  when the completion check fired, meaning vanilla's own internal countdown had already
     *  raced ahead and cleared it first, dispatching to the real (non-consuming-for-non-players)
     *  PotionItem.finishUsingItem() before this class's own "one tick early" margin actually won
     *  the race in practice. Holding our own reference and our own elapsed-tick counter (below)
     *  makes completion correct regardless of exactly how that race resolves on any given tick -
     *  the real stack this hand is holding is what gets consumed, full stop, not whatever the
     *  entity's own (contested) use-item bookkeeping happens to report at that instant. */
    private ItemStack activeItem = ItemStack.EMPTY;
    /** Our own elapsed-tick counter for the USING_POTION phase - deliberately independent of
     *  companion.getTicksUsingItem()/getUseItemRemainingTicks(), which are the exact values
     *  vanilla's own natural completion logic also reads and races against. */
    private int potionTicksElapsed;
    private int potionDuration;

    public CompanionHealingConsumption(CompanionEntity companion) {
        this.companion = companion;
    }

    public boolean isActive() {
        return this.phase != Phase.IDLE;
    }

    /**
     * Finds the best healing item and begins the real process for it - equipping a splash/
     * lingering potion into MAINHAND for a brief throw windup, or a food/regular-potion item
     * into OFFHAND and starting the real vanilla use-item flow.
     *
     * @return true if a healing item was found and the process has started
     */
    public boolean tryStart() {
        int slot = this.companion.findBestHealingItemSlot();
        if (slot < 0) {
            return false;
        }
        ItemStack item = this.companion.getInventory().getItem(slot);
        this.hotbarSlot = slot;
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info("[dropzone] healing: starting on {} (hotbar slot {})", item, slot);
        }

        if (item.getItem() instanceof SplashPotionItem || item.getItem() instanceof LingeringPotionItem) {
            this.displacedHandItem = this.companion.getItemBySlot(EquipmentSlot.MAINHAND);
            this.companion.getInventory().setItem(slot, ItemStack.EMPTY);
            this.companion.setItemSlot(EquipmentSlot.MAINHAND, item);
            this.windupTicksRemaining = THROW_WINDUP_TICKS;
            this.phase = Phase.THROW_WINDUP;
        } else {
            // ANY food counts here - not just food with real FoodProperties.effects() (golden
            // apple etc). The old `!effects().isEmpty()` check was borrowed from
            // findBestHealingItemSlot()'s priority ordering (prefer strong food over plain), but
            // reusing it here was a real bug: plain food (bread, cooked mutton - most of what
            // actually gets fed to it) has an EMPTY effects list, so it was silently routed into
            // the USING_POTION branch below instead. Vanilla's own natural eat-completion still
            // quietly finished it in the background (confirmed via debug log - the stack count
            // really did drop each cycle), which is why nothing looked visibly broken about the
            // eating itself, but addWellFed() only lives in the USING_FOOD case - so the regen
            // perk was never once granted, health never rose, and the eating goal just kept
            // re-triggering forever. Exactly Peter's reported "continuously eating, no healing".
            FoodProperties foodProperties = item.getFoodProperties(this.companion);
            boolean isFood = foodProperties != null;
            this.displacedHandItem = this.companion.getItemBySlot(EquipmentSlot.OFFHAND);
            this.companion.getInventory().setItem(slot, ItemStack.EMPTY);
            this.companion.setItemSlot(EquipmentSlot.OFFHAND, item);
            this.companion.startUsingItem(InteractionHand.OFF_HAND);
            if (isFood) {
                this.phase = Phase.USING_FOOD;
            } else {
                this.activeItem = item;
                this.potionDuration = item.getUseDuration(this.companion);
                this.potionTicksElapsed = 0;
                this.phase = Phase.USING_POTION;
            }
        }
        return true;
    }

    /** Call once per tick while isActive() is true.
     *  @return true once the whole process has finished (item consumed/thrown, hand restored) */
    public boolean tick() {
        switch (this.phase) {
            case THROW_WINDUP -> {
                this.windupTicksRemaining--;
                if (this.windupTicksRemaining <= 0) {
                    this.throwPotion();
                    this.finishAndRestoreHand(EquipmentSlot.MAINHAND);
                }
            }
            case USING_FOOD -> {
                // LivingEntity's own natural completion handles everything (animation,
                // particles, eat(), stack consumption) - just watch for it to finish, matching
                // the real Item.finishUsingItem() default body being exactly companion.eat(...).
                if (!this.companion.isUsingItem()) {
                    // The companion-side equivalent of the real player passive-regen-from-food
                    // perk (see CompanionEntity.addWellFed()'s own doc comment) - NOT a hunger
                    // system, just a flat temporary bonus every real food item grants uniformly.
                    this.companion.addWellFed();
                    if (DebugSettings.isCombatDebugEnabled()) {
                        Dropzone.LOGGER.info(
                                "[dropzone] healing: finished eating (hotbar slot {}, offhand now {})",
                                this.hotbarSlot, this.companion.getItemBySlot(EquipmentSlot.OFFHAND)
                        );
                    }
                    this.finishAndRestoreHand(EquipmentSlot.OFFHAND);
                }
            }
            case USING_POTION -> {
                // Our own counter/reference, not the entity's - see activeItem's own doc
                // comment for why: a live reproduction showed companion.getUseItem() reading
                // back as empty air by completion time, meaning vanilla's own internal
                // countdown had already raced ahead and cleared it first via the real, non-
                // consuming-for-non-players PotionItem.finishUsingItem(). One tick early
                // (potionDuration - 1) is still the intent - just measured against a counter
                // nothing else can race - to still get the drawn-out real animation/particles
                // for the full real duration before completing.
                this.potionTicksElapsed++;
                if (this.potionTicksElapsed >= this.potionDuration - 1) {
                    ItemStack beforeConsume = this.activeItem.copy();
                    if (this.companion.isUsingItem()) {
                        this.companion.stopUsingItem();
                    }
                    boolean drank = this.companion.drinkPotion(this.activeItem);
                    if (DebugSettings.isCombatDebugEnabled()) {
                        Dropzone.LOGGER.info(
                                "[dropzone] healing: drank {} -> {} (drank={}, hotbar slot {}, potionTicksElapsed={}/{})",
                                beforeConsume, this.activeItem, drank, this.hotbarSlot, this.potionTicksElapsed, this.potionDuration
                        );
                    }
                    this.activeItem = ItemStack.EMPTY;
                    this.finishAndRestoreHand(EquipmentSlot.OFFHAND);
                }
            }
            case IDLE -> {
            }
        }
        return this.phase == Phase.IDLE;
    }

    private void throwPotion() {
        ItemStack potionStack = this.companion.getItemBySlot(EquipmentSlot.MAINHAND);
        if (this.companion.level() instanceof ServerLevel) {
            ThrownPotion thrownPotion = new ThrownPotion(this.companion.level(), this.companion);
            thrownPotion.setItem(potionStack);
            // Real recipe from ThrowablePotionItem.use() (verified during planning), just
            // aimed straight down (xRot=90) instead of from the thrower's own look direction -
            // a purely vertical launch with zero horizontal component lands right at the
            // companion's own feet, matching the self-heal intent.
            thrownPotion.shootFromRotation(this.companion, 90.0F, this.companion.getYRot(), 0.0F, THROW_VELOCITY, 1.0F);
            this.companion.level().addFreshEntity(thrownPotion);
            // ThrownPotion.setItem() only copies the potion data onto the projectile, it
            // doesn't touch the source stack - shrink it ourselves, matching
            // ThrowablePotionItem.use()'s own real itemstack.consume(1, player) call.
            potionStack.consume(1, this.companion);
            if (DebugSettings.isCombatDebugEnabled()) {
                Dropzone.LOGGER.info("[dropzone] healing: threw {} (from hotbar slot {})", potionStack, this.hotbarSlot);
            }
        }
    }

    /** Whatever's left of the consumed/thrown stack (e.g. 2 golden apples remaining out of a
     *  stack of 3) goes back into the exact hotbar slot it came from, rather than being
     *  discarded when the hand's original contents (a shield, a weapon, or nothing) are
     *  restored. */
    private void finishAndRestoreHand(EquipmentSlot hand) {
        ItemStack remaining = this.companion.getItemBySlot(hand);
        if (!remaining.isEmpty()) {
            this.companion.getInventory().setItem(this.hotbarSlot, remaining);
        }
        if (DebugSettings.isCombatDebugEnabled()) {
            Dropzone.LOGGER.info(
                    "[dropzone] healing: restoring {} - stack after use was {} (hotbar slot {} gets {})",
                    hand, remaining, this.hotbarSlot, remaining.isEmpty() ? "nothing back" : remaining
            );
        }
        this.companion.setItemSlot(hand, this.displacedHandItem);
        this.displacedHandItem = ItemStack.EMPTY;
        this.phase = Phase.IDLE;
    }

    /**
     * Cleanly aborts an in-progress consumption - the missing piece that let a companion end up
     * with two different healing items stuck in two different hands at once, never consumed,
     * never returned to the hotbar: if this goal gets PREEMPTED (e.g. CompanionEmergencyRetreatGoal
     * force-stopping CompanionHealthEatingGoal mid-eat because health crashed further while it
     * was already chewing - both goals share Flag.MOVE, and GoalSelector's own preemption rule
     * lets the lower-numbered EmergencyRetreat stop it), the owning Goal's own stop() is called
     * by GoalSelector, but without this, nothing here ever knew to react - the item just stayed
     * wherever it was equipped, abandoned, while the OTHER goal's own CompanionHealingConsumption
     * (a completely separate instance) went and grabbed a second item into whatever hand IT
     * needed. Nothing was actually eaten/drunk/thrown in an aborted attempt, so the full item
     * (not a shrunk remainder) goes back into its hotbar slot, exactly like a normal completion.
     * Safe to call even when nothing is in progress (no-op).
     */
    public void cancel() {
        if (this.phase == Phase.IDLE) {
            return;
        }
        if (this.companion.isUsingItem()) {
            this.companion.stopUsingItem();
        }
        EquipmentSlot hand = this.phase == Phase.THROW_WINDUP ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
        this.finishAndRestoreHand(hand);
    }
}
