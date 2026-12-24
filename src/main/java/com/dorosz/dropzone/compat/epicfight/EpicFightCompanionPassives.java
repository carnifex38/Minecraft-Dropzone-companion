package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionPassive;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.event.EntityEventListener;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.IdentifierProvider;
import yesman.epicfight.api.event.types.entity.DealDamageEvent;
import yesman.epicfight.api.event.types.entity.KillEntityEvent;
import yesman.epicfight.api.event.types.entity.ModifyAttackSpeedEvent;
import yesman.epicfight.api.event.types.entity.ModifyBaseDamageEvent;
import yesman.epicfight.api.event.types.entity.TakeDamageEvent;
import yesman.epicfight.api.utils.math.ValueModifier;
import yesman.epicfight.registry.entries.EpicFightSounds;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.damagesource.EpicFightDamageTypeTags;

final class EpicFightCompanionPassives {
    private static final IdentifierProvider LISTENS_AS =
            IdentifierProvider.constant(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "companion_passive"));
    private static final ResourceLocation BONUS_OF_THE_PASSIVE = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "epic_fight_passive");
    private static final long LONG_BEFORE_ANY_FIGHT = Long.MIN_VALUE / 4;
    private static volatile boolean inUse = true;

    private final EpicFightCompanionPatch body;
    private final CompanionEntity companion;
    private CompanionPassive passiveItsBonusesSuit = CompanionPassive.NONE;
    private PassiveRules.HitsInARow hitsInARow = PassiveRules.HitsInARow.NONE_YET;
    private int idOfTheMarked = PassiveRules.NO_ONE;
    private long gameTimeTheMarkWasFed = LONG_BEFORE_ANY_FIGHT;
    private long gameTimeTheBonusAfterADefeatEnds = LONG_BEFORE_ANY_FIGHT;
    private PassiveRules.Skin skin = PassiveRules.Skin.BARE;
    private long gameTimeTheSkinLastHardened = LONG_BEFORE_ANY_FIGHT;
    private long gameTimeEnduranceMayBeUsedAgain = LONG_BEFORE_ANY_FIGHT;
    private long gameTimeTheStunShieldEnds = LONG_BEFORE_ANY_FIGHT;
    private boolean holdsAStunShield;
    private long gameTimeHyperVitalityMayBeUsedAgain = LONG_BEFORE_ANY_FIGHT;
    private long gameTimeADodgeIsFreeAgain = LONG_BEFORE_ANY_FIGHT;
    private boolean theDodgeUnderWayMayStillAvoidAHit;
    private int timesItTookEffect;

    EpicFightCompanionPassives(EpicFightCompanionPatch body) {
        this.body = body;
        this.companion = body.getOriginal();
        try {
            EntityEventListener listener = body.getEventListener();
            listener.registerEvent(EpicFightEventHooks.Entity.MODIFY_ATTACK_SPEED, event -> this.safely(() -> this.changeTheAttackSpeed(event)), LISTENS_AS);
            listener.registerEvent(EpicFightEventHooks.Entity.MODIFY_ATTACK_DAMAGE, event -> this.safely(() -> this.changeTheAttackDamage(event)), LISTENS_AS);
            listener.registerEvent(EpicFightEventHooks.Entity.DELIVER_DAMAGE_PRE, event -> this.safely(() -> this.changeTheDamageDealt(event)), LISTENS_AS);
            listener.registerEvent(EpicFightEventHooks.Entity.TAKE_DAMAGE_PRE, event -> this.safely(() -> this.changeTheDamageTaken(event)), LISTENS_AS);
            listener.registerEvent(EpicFightEventHooks.Entity.KILL_ENTITY, event -> this.safely(() -> this.anEnemyWasDefeated(event)), LISTENS_AS);
        } catch (RuntimeException | LinkageError failure) {
            giveUp(failure);
        }
    }

    void tick() {
        this.safely(this::keepInStepWithTheChoice);
    }

    int timesItTookEffect() {
        return this.timesItTookEffect;
    }

    boolean hasAFreeDodgeReady() {
        return inUse
                && this.companion.getPassive() == CompanionPassive.EMERGENCY_ESCAPE
                && this.now() >= this.gameTimeADodgeIsFreeAgain;
    }

    void useTheFreeDodge() {
        this.gameTimeADodgeIsFreeAgain = this.now() + PassiveRules.EMERGENCY_ESCAPE_TICKS_BETWEEN_FREE_DODGES;
        this.timesItTookEffect++;
        this.safely(() -> this.body.playSound(EpicFightSounds.EMERGENCY_ESCAPE.get(), 1.0F, 1.0F));
    }

    boolean mayDodgeOutOfWhatHoldsTheBody(EntityState state) {
        if (!inUse || this.companion.getPassive() != CompanionPassive.EMERGENCY_ESCAPE) {
            return false;
        }
        if (state.hurt()) {
            return this.hasAFreeDodgeReady();
        }
        return this.body.isPlayingAnAttackMove()
                && !this.body.isASpecialMoveUnderWay()
                && isEscapedWith(this.body.getHoldingItemCapability(InteractionHand.MAIN_HAND));
    }

    float healthADodgeMaySpend() {
        if (!inUse) {
            return 0.0F;
        }
        return PassiveRules.healthADodgeMaySpend(this.companion.getPassive(), this.companion.getHealth(), this.companion.getMaxHealth());
    }

    void payForADodgeWithHealth(float health) {
        this.companion.setHealth(this.companion.getHealth() - health);
        this.timesItTookEffect++;
        this.safely(() -> {
            this.body.playSound(EpicFightSounds.FORBIDDEN_STRENGTH.get(), 1.0F, 1.0F);
            if (this.companion.level() instanceof ServerLevel level) {
                level.sendParticles(
                        ParticleTypes.DAMAGE_INDICATOR, this.companion.getX(), this.companion.getY(0.5D), this.companion.getZ(),
                        Math.max(1, (int) health), 0.1D, 0.0D, 0.1D, 0.2D);
            }
        });
    }

    void aDodgeBegan() {
        this.theDodgeUnderWayMayStillAvoidAHit = true;
    }

    void aDodgeAvoidedAHit(Vec3 whereTheHitFell) {
        if (!this.theDodgeUnderWayMayStillAvoidAHit) {
            return;
        }
        this.theDodgeUnderWayMayStillAvoidAHit = false;
        this.safely(() -> this.rewardTheDodge(whereTheHitFell));
    }

    boolean mayBuyASpecialMove(float chargeTheMoveNeeds) {
        return inUse
                && this.companion.getPassive() == CompanionPassive.HYPER_VITALITY
                && chargeTheMoveNeeds > 0.0F
                && this.now() >= this.gameTimeHyperVitalityMayBeUsedAgain
                && this.body.staminaPool().covers(PassiveRules.staminaAnUnearnedSpecialMoveCosts(chargeTheMoveNeeds));
    }

    void buyASpecialMove(float chargeTheMoveNeeds) {
        this.body.staminaPool().pay(PassiveRules.staminaAnUnearnedSpecialMoveCosts(chargeTheMoveNeeds));
        this.gameTimeHyperVitalityMayBeUsedAgain = this.now() + PassiveRules.ticksHyperVitalityRestsAfter(chargeTheMoveNeeds);
        this.timesItTookEffect++;
        this.safely(() -> this.body.playSound(EpicFightSounds.HYPERVITALITY.get(), 1.0F, 1.0F));
    }

    private static void giveUp(Throwable failure) {
        if (!inUse) {
            return;
        }
        inUse = false;
        Dropzone.LOGGER.warn("[dropzone] Epic Fight passive skills failed and are off; companions keep fighting without them", failure);
    }

    private void safely(Runnable work) {
        if (!inUse) {
            return;
        }
        try {
            work.run();
        } catch (RuntimeException | LinkageError failure) {
            giveUp(failure);
        }
    }

    private long now() {
        return this.companion.level().getGameTime();
    }

    private void keepInStepWithTheChoice() {
        CompanionPassive passive = this.companion.getPassive();
        if (passive != this.passiveItsBonusesSuit) {
            this.fitItsBonusesTo(passive);
        }
        this.body.staminaPool().setLimits(PassiveRules.staminaMostWith(passive), PassiveRules.staminaRefillRateWith(passive));
        long now = this.now();
        if (this.holdsAStunShield && (now >= this.gameTimeTheStunShieldEnds || passive != CompanionPassive.ENDURANCE)) {
            this.body.setStunShield(0.0F);
            this.body.setMaxStunShield(0.0F);
            this.holdsAStunShield = false;
        }
        if (this.hitsInARow.idOfTheEnemy() != PassiveRules.NO_ONE && this.isGone(this.hitsInARow.idOfTheEnemy())) {
            this.hitsInARow = PassiveRules.HitsInARow.NONE_YET;
        }
        if (this.idOfTheMarked != PassiveRules.NO_ONE
                && (this.isGone(this.idOfTheMarked) || PassiveRules.vengeanceMarkHasRunOut(now - this.gameTimeTheMarkWasFed))) {
            this.idOfTheMarked = PassiveRules.NO_ONE;
        }
        if (this.skin.layers() > 0 && PassiveRules.adaptiveSkinForgets(now - this.gameTimeTheSkinLastHardened)) {
            this.skin = PassiveRules.Skin.BARE;
        }
    }

    private boolean isGone(int idOfAnEnemy) {
        Entity enemy = this.companion.level().getEntity(idOfAnEnemy);
        return enemy == null || !enemy.isAlive();
    }

    private void fitItsBonusesTo(CompanionPassive passive) {
        this.setTheBonus(Attributes.MAX_HEALTH, PassiveRules.healthAddedBy(passive), AttributeModifier.Operation.ADD_VALUE);
        this.setTheBonus(Attributes.ATTACK_DAMAGE, PassiveRules.shareOfAttackDamageAddedBy(passive), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        this.setTheBonus(Attributes.ATTACK_SPEED, PassiveRules.shareOfAttackSpeedAddedBy(passive), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (this.companion.getHealth() > this.companion.getMaxHealth()) {
            this.companion.setHealth(this.companion.getMaxHealth());
        }
        this.passiveItsBonusesSuit = passive;
        this.hitsInARow = PassiveRules.HitsInARow.NONE_YET;
        this.idOfTheMarked = PassiveRules.NO_ONE;
        this.gameTimeTheBonusAfterADefeatEnds = LONG_BEFORE_ANY_FIGHT;
        this.skin = PassiveRules.Skin.BARE;
    }

    private void setTheBonus(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = this.companion.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(BONUS_OF_THE_PASSIVE);
        if (amount != 0.0D) {
            instance.addTransientModifier(new AttributeModifier(BONUS_OF_THE_PASSIVE, amount, operation));
        }
    }

    private void changeTheAttackSpeed(ModifyAttackSpeedEvent event) {
        switch (this.companion.getPassive()) {
            case BERSERKER:
                event.setAttackSpeed(PassiveRules.berserkerAttackSpeed(
                        event.getAttackSpeed(), this.companion.getHealth(), this.companion.getMaxHealth()));
                break;
            case SWORDMASTER:
                if (isSwungFasterByASwordmaster(event.getItemCapability())) {
                    event.setAttackSpeed(PassiveRules.swordmasterAttackSpeed(event.getAttackSpeed()));
                }
                break;
            default:
                break;
        }
    }

    private static boolean isSwungFasterByASwordmaster(CapabilityItem held) {
        if (held == null || !(held.getWeaponCategory() instanceof CapabilityItem.WeaponCategories kind)) {
            return false;
        }
        switch (kind) {
            case SWORD:
            case LONGSWORD:
            case UCHIGATANA:
            case TACHI:
                return true;
            default:
                return false;
        }
    }

    private static boolean isEscapedWith(CapabilityItem held) {
        if (held == null || !(held.getWeaponCategory() instanceof CapabilityItem.WeaponCategories kind)) {
            return false;
        }
        switch (kind) {
            case SWORD:
            case UCHIGATANA:
            case DAGGER:
                return true;
            default:
                return false;
        }
    }

    private void changeTheAttackDamage(ModifyBaseDamageEvent event) {
        if (this.companion.getPassive() != CompanionPassive.BERSERKER) {
            return;
        }
        float factor = PassiveRules.berserkerDamageFactor(this.companion.getHealth(), this.companion.getMaxHealth());
        if (factor != 1.0F) {
            event.attachValueModifier(ValueModifier.multiplier(factor));
            this.timesItTookEffect++;
        }
    }

    private void changeTheDamageDealt(DealDamageEvent.Pre event) {
        LivingEntity enemy = event.getTarget();
        float factor = 1.0F;
        switch (this.companion.getPassive()) {
            case BONEBREAKER:
                factor = this.hitInARowOn(enemy);
                break;
            case VENGEANCE:
                boolean hitsTheMarked = this.idOfTheMarked == enemy.getId();
                if (hitsTheMarked) {
                    this.gameTimeTheMarkWasFed = this.now();
                }
                factor = PassiveRules.vengeanceDamageFactor(hitsTheMarked, this.gameTimeTheBonusAfterADefeatEnds - this.now());
                break;
            default:
                break;
        }
        if (factor != 1.0F) {
            event.getDamageSource().attachDamageModifier(ValueModifier.multiplier(factor));
            this.timesItTookEffect++;
        }
    }

    private float hitInARowOn(LivingEntity enemy) {
        List<LivingEntity> hitByTheMove = this.body.getCurrentlyActuallyHitEntities();
        Entity marked = this.hitsInARow.idOfTheEnemy() == PassiveRules.NO_ONE
                ? null
                : this.companion.level().getEntity(this.hitsInARow.idOfTheEnemy());
        boolean theMoveHitOthersButNotTheMarked = !hitByTheMove.isEmpty() && (marked == null || !hitByTheMove.contains(marked));
        int idOfTheFirstItHit = hitByTheMove.isEmpty() ? enemy.getId() : hitByTheMove.get(0).getId();
        PassiveRules.HitInARow hit = PassiveRules.bonebreakerHit(this.hitsInARow, enemy.getId(), theMoveHitOthersButNotTheMarked, idOfTheFirstItHit);
        this.hitsInARow = hit.after();
        return hit.damageFactor();
    }

    private void changeTheDamageTaken(TakeDamageEvent.Pre event) {
        DamageSource blow = event.getDamageSource();
        long now = this.now();
        switch (this.companion.getPassive()) {
            case ADAPTIVE_SKIN:
                this.hardenTheSkinAgainst(event, blow, now);
                break;
            case VENGEANCE:
                if (blow.getEntity() instanceof LivingEntity attacker && attacker != this.companion) {
                    this.markForVengeance(attacker, now);
                }
                break;
            case ENDURANCE:
                this.endureTheBlow(blow, now);
                break;
            default:
                break;
        }
    }

    private void hardenTheSkinAgainst(TakeDamageEvent.Pre event, DamageSource blow, long now) {
        PassiveRules.SkinAfterAHit hit = PassiveRules.adaptiveSkinAfterAHit(this.skin, kindsOf(blow));
        if (hit.shareOfTheDamageTaken() < 1.0F) {
            event.attachValueModifier(ValueModifier.multiplier(hit.shareOfTheDamageTaken()));
            this.timesItTookEffect++;
        }
        if (hit.hardenedAgainstTheHit()) {
            this.gameTimeTheSkinLastHardened = now;
        }
        PassiveRules.Skin before = this.skin;
        this.skin = hit.skin();
        if (!this.skin.equals(before)) {
            this.body.playSound(
                    this.skin.layers() > before.layers() ? EpicFightSounds.ADAPTIVE_SKIN_INCREASE.get() : EpicFightSounds.ADAPTIVE_SKIN_DECREASE.get(),
                    1.0F, 0.0F, 0.0F);
        }
    }

    private static List<PassiveRules.DamageKind> kindsOf(DamageSource blow) {
        List<PassiveRules.DamageKind> kinds = new ArrayList<>();
        if (blow.is(EpicFightDamageTypeTags.IS_MELEE)) {
            kinds.add(PassiveRules.DamageKind.MELEE);
        }
        if (blow.is(DamageTypeTags.IS_PROJECTILE)) {
            kinds.add(PassiveRules.DamageKind.SHOT);
        }
        if (blow.is(DamageTypeTags.IS_FIRE)) {
            kinds.add(PassiveRules.DamageKind.FIRE);
        }
        if (blow.is(EpicFightDamageTypeTags.IS_MAGIC)) {
            kinds.add(PassiveRules.DamageKind.MAGIC);
        }
        if (blow.is(DamageTypeTags.IS_EXPLOSION)) {
            kinds.add(PassiveRules.DamageKind.BLAST);
        }
        return kinds;
    }

    private void markForVengeance(LivingEntity attacker, long now) {
        if (this.idOfTheMarked == attacker.getId()) {
            this.gameTimeTheMarkWasFed = now;
            return;
        }
        if (this.idOfTheMarked != PassiveRules.NO_ONE && !PassiveRules.vengeanceMayMarkAnother(now - this.gameTimeTheMarkWasFed)) {
            return;
        }
        this.idOfTheMarked = attacker.getId();
        this.gameTimeTheMarkWasFed = now;
        this.body.playSound(EpicFightSounds.VENGEANCE.get(), 1.0F, 1.0F);
    }

    private void endureTheBlow(DamageSource blow, long now) {
        if (!this.body.isWindingUpAnAttackMove()
                || blow.getEntity() == null
                || now < this.gameTimeEnduranceMayBeUsedAgain) {
            return;
        }
        this.gameTimeEnduranceMayBeUsedAgain = now + PassiveRules.ENDURANCE_TICKS_BETWEEN_USES;
        CompanionStamina stamina = this.body.staminaPool();
        float spent = PassiveRules.staminaEnduranceSpends(stamina.points());
        if (!stamina.pay(spent)) {
            return;
        }
        this.body.setMaxStunShield(spent);
        this.body.setStunShield(spent);
        this.holdsAStunShield = true;
        this.gameTimeTheStunShieldEnds = now + PassiveRules.ENDURANCE_TICKS_ITS_SHIELD_LASTS;
        this.timesItTookEffect++;
        this.body.playSound(EpicFightSounds.ENDURACNE.get(), 1.0F, 1.0F);
    }

    private void anEnemyWasDefeated(KillEntityEvent event) {
        LivingEntity defeated = event.getKilledEntity();
        CompanionStamina stamina = this.body.staminaPool();
        long now = this.now();
        switch (this.companion.getPassive()) {
            case STAMINA_PILLAGER:
                float givenBack = PassiveRules.staminaADefeatGivesBack(stamina.points(), stamina.most());
                if (givenBack > 0.0F) {
                    stamina.give(givenBack);
                    this.timesItTookEffect++;
                }
                defeated.playSound(EpicFightSounds.STAMINA_PILLAGER_DEATH.get());
                break;
            case ADRENALINE_FIEND:
                if (stamina.isWaitingToRefill() && stamina.points() < stamina.most()) {
                    stamina.letItRefillNow();
                    this.timesItTookEffect++;
                }
                break;
            case DEATH_HARVEST:
                if (this.body.isASpecialMoveUnderWay()) {
                    this.body.creditLandedHits(PassiveRules.HITS_A_DODGE_OR_A_DEFEAT_COUNTS_AS);
                    this.timesItTookEffect++;
                    this.companion.level().playSound(
                            null, this.companion.getX(), this.companion.getY(), this.companion.getZ(),
                            SoundEvents.WITHER_AMBIENT, this.companion.getSoundSource(), 0.3F, 1.25F);
                }
                break;
            case VENGEANCE:
                if (now >= this.gameTimeTheBonusAfterADefeatEnds && defeated.getId() == this.idOfTheMarked) {
                    this.gameTimeTheBonusAfterADefeatEnds = now + PassiveRules.VENGEANCE_TICKS_ITS_BONUS_AFTER_A_DEFEAT_LASTS;
                    this.idOfTheMarked = PassiveRules.NO_ONE;
                    this.timesItTookEffect++;
                    this.body.playSound(EpicFightSounds.VENGEANCE.get(), 1.0F, 1.0F);
                }
                break;
            default:
                break;
        }
    }

    private void rewardTheDodge(Vec3 whereTheHitFell) {
        switch (this.companion.getPassive()) {
            case TECHNICIAN:
                this.body.staminaPool().give(DefenceRules.staminaADodgeCosts(this.companion.getDodgeStyle()));
                this.timesItTookEffect++;
                this.body.playSound(EpicFightSounds.TECHNICIAN.get(), 1.0F, 1.0F);
                if (this.companion.level() instanceof ServerLevel level) {
                    level.sendParticles(ParticleTypes.POOF, whereTheHitFell.x, whereTheHitFell.y, whereTheHitFell.z, 4, 0.0D, 0.0D, 0.0D, 0.075D);
                }
                break;
            case CATHARSIS:
                if (!this.body.hasLandedTheHitsASpecialMoveNeeds()) {
                    this.body.creditLandedHits(PassiveRules.HITS_A_DODGE_OR_A_DEFEAT_COUNTS_AS);
                    this.timesItTookEffect++;
                    this.body.playSound(EpicFightSounds.CATHARSIS.get(), 1.0F, 1.0F);
                }
                break;
            default:
                break;
        }
    }
}
