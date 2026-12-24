package com.dorosz.dropzone.growth.effect;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.annotation.Nullable;

import com.dorosz.dropzone.sparring.SparringTalents;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.GrowthService;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.social.RelationshipTier;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;

public final class GrowthRuntime {
    public static final int TICK_PERIOD = 20;

    private record Signature(
            long registryRevision,
            CompanionGrowth growth,
            int structureRevision,
            int combatLevel,
            @Nullable UUID owner,
            RelationshipTier bondTier,
            SparringTalents talents
    ) {}

    private ActiveGrowth active = ActiveGrowth.NONE;
    private final GrowthTimers timers = new GrowthTimers();
    @Nullable
    private Signature signature;
    private List<Holder<Attribute>> termHolders = List.of();
    private boolean[] termApplied = new boolean[0];
    @Nullable
    private UUID auraOwner;
    private int auraCarrierId;

    public ActiveGrowth active() {
        return this.active;
    }

    public GrowthTimers timers() {
        return this.timers;
    }

    public void refreshIfStale(CompanionEntity companion) {
        if (companion.level().isClientSide()) {
            return;
        }
        if (this.signature == null || !this.signature.equals(this.currentSignature(companion))) {
            this.refresh(companion);
        }
    }

    public void refresh(CompanionEntity companion) {
        if (companion.level().isClientSide()) {
            return;
        }
        GrowthAttributeModifiers.sweep(companion);
        this.unregisterAura();
        GrowthDefinitions definitions = GrowthRegistry.definitions();
        CompanionGrowth growth = companion.growth();
        Signature current = this.currentSignature(companion);
        this.active = current.owner() == null
                ? ActiveGrowth.NONE
                : ActiveGrowthCompiler.compile(new ActiveGrowthCompiler.Inputs(
                        definitions,
                        GrowthService.treeFor(growth, definitions),
                        growth,
                        current.combatLevel(),
                        current.bondTier(),
                        GrowthAttributeModifiers::isKnown
                ), current.talents()::allows);
        this.timers.adaptTo(this.active);
        this.resolveAttributeHolders();
        this.registerAura(current.owner(), companion.getId());
        this.signature = current;
        this.applyAttributeTerms(companion, GrowthFacts.forTaken(companion), companion.level().getGameTime());
    }

    public void detach() {
        this.unregisterAura();
        this.signature = null;
    }

    public void tickSecond(CompanionEntity companion) {
        if (companion.growth().pickCount() == 0 && this.active == ActiveGrowth.NONE) {
            return;
        }
        this.refreshIfStale(companion);
        if (!this.active.needsPeriodicTick()) {
            return;
        }
        long now = companion.level().getGameTime();
        this.openOwnerWindows(companion, now);
        ConditionFacts facts = GrowthFacts.forTaken(companion);
        this.tickRegen(companion, facts);
        this.applyAttributeTerms(companion, facts, now);
    }

    public void onLandedHit(CompanionEntity attacker, LivingEntity target, float damageDealt, long now) {
        ActiveGrowth.StreakSpec streak = this.active.streak();
        if (streak != null) {
            this.timers.recordLandedHit(streak, now);
        }
        if (this.active.needsTargetTracking()) {
            this.timers.rememberHit(target.getId());
        }
        if (this.active.healOnHitFraction() > 0.0D) {
            attacker.heal((float) (damageDealt * this.active.healOnHitFraction()));
        }
        ActiveGrowth.MarkSpec mark = this.active.mark();
        UUID owner = attacker.getOwnerUUID();
        if (mark != null && owner != null) {
            GrowthBoards.MARKS.mark(target.getId(), owner, mark.bonus(), now, mark.durationTicks());
        }
    }

    public void onKill(long now) {
        ActiveGrowth.StackSpec stacks = this.active.stacks();
        if (stacks != null) {
            this.timers.recordKill(stacks, now);
        }
    }

    private Signature currentSignature(CompanionEntity companion) {
        GrowthDefinitions definitions = GrowthRegistry.definitions();
        CompanionGrowth growth = companion.growth();
        UUID owner = companion.isTame() ? companion.getOwnerUUID() : null;
        RelationshipTier tier = owner == null ? RelationshipTier.STRANGER : companion.getRelationship(owner).tier();
        return new Signature(
                GrowthRegistry.revision(),
                growth,
                growth.structureRevision(),
                GrowthService.combatLevel(growth, definitions),
                owner,
                tier,
                companion.sparring().talentsInForce()
        );
    }

    private void resolveAttributeHolders() {
        List<Holder<Attribute>> holders = new ArrayList<>();
        for (ActiveGrowth.AttributeTerm term : this.active.attributeTerms()) {
            Optional<Holder.Reference<Attribute>> holder = GrowthAttributeModifiers.resolve(term.attributeId());
            holders.add(holder.orElseThrow());
        }
        this.termHolders = List.copyOf(holders);
        this.termApplied = new boolean[holders.size()];
    }

    private void registerAura(@Nullable UUID owner, int carrierId) {
        ActiveGrowth.AuraSpec aura = this.active.aura();
        if (aura == null || owner == null) {
            return;
        }
        GrowthBoards.AURAS.register(owner, carrierId, aura);
        this.auraOwner = owner;
        this.auraCarrierId = carrierId;
    }

    private void unregisterAura() {
        if (this.auraOwner != null) {
            GrowthBoards.AURAS.unregister(this.auraOwner, this.auraCarrierId);
            this.auraOwner = null;
        }
    }

    private void openOwnerWindows(CompanionEntity companion, long now) {
        ActiveGrowth.WindowSpec[] windows = this.active.windows();
        if (windows.length == 0) {
            return;
        }
        LivingEntity owner = companion.getOwner();
        if (owner == null || !owner.isAlive()) {
            return;
        }
        double ownerHealth = GrowthFacts.healthFraction(owner);
        for (int slot = 0; slot < windows.length; slot++) {
            if (ownerHealth < windows[slot].ownerBelow() && !this.timers.isWindowOpen(slot, now)
                    && this.timers.isWindowReady(slot, now)) {
                this.timers.openWindow(slot, windows[slot], now);
            }
        }
    }

    private void tickRegen(CompanionEntity companion, ConditionFacts facts) {
        ActiveGrowth.RegenSpec regen = this.active.regen();
        if (regen == null || companion.getHealth() >= companion.getMaxHealth() || !regen.when().holds(facts)) {
            return;
        }
        double healed = this.timers.advanceRegen(regen, TICK_PERIOD);
        if (healed > 0.0D) {
            companion.heal((float) healed);
        }
    }

    private void applyAttributeTerms(CompanionEntity companion, ConditionFacts facts, long now) {
        ActiveGrowth.AttributeTerm[] terms = this.active.attributeTerms();
        for (int index = 0; index < terms.length; index++) {
            ActiveGrowth.AttributeTerm term = terms[index];
            boolean wanted = this.timers.isWindowOpen(term.windowSlot(), now) && isNearOwnerIfRequired(term, facts);
            if (wanted == this.termApplied[index]) {
                continue;
            }
            if (wanted) {
                GrowthAttributeModifiers.apply(companion, this.termHolders.get(index), index, term);
            } else {
                GrowthAttributeModifiers.remove(companion, this.termHolders.get(index), index);
            }
            this.termApplied[index] = wanted;
        }
    }

    private static boolean isNearOwnerIfRequired(ActiveGrowth.AttributeTerm term, ConditionFacts facts) {
        return term.nearOwnerRadius() == EffectConditions.UNSET
                || facts.ownerDistanceSquared() <= term.nearOwnerRadius() * term.nearOwnerRadius();
    }
}
