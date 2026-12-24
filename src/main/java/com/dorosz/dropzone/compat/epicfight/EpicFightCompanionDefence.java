package com.dorosz.dropzone.compat.epicfight;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.pathfinding.ClearGround;
import com.dorosz.dropzone.ai.pathfinding.StraightLane;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionSpells;
import com.dorosz.dropzone.entity.DodgeStyle;
import com.dorosz.dropzone.entity.GuardStyle;
import com.dorosz.dropzone.entity.StaminaStrip;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.particle.HitParticleType;
import yesman.epicfight.registry.entries.EpicFightParticles;
import yesman.epicfight.registry.entries.EpicFightSounds;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;
import yesman.epicfight.world.damagesource.EpicFightDamageSources;
import yesman.epicfight.world.damagesource.EpicFightDamageTypeTags;

final class EpicFightCompanionDefence {
    private record Threat(double towardsItX, double towardsItZ, int ticksUntilItLands, DefenceRules.Kind kind, float impact) {}

    private record ComingBlow(int ticksUntilItLands, float impact) {}

    private static final long LONG_BEFORE_ANY_FIGHT = Long.MIN_VALUE / 4;
    private static final double SHORTEST_WAY_WITH_A_DIRECTION = 1.0E-4D;
    private static final double BLOCKS_UNDER_THE_FEET_THAT_COUNT_AS_GROUND = 0.1D;
    private static volatile boolean inUse = true;

    private final EpicFightCompanionPatch body;
    private final CompanionEntity companion;
    private final CompanionStamina stamina = new CompanionStamina();
    private ClearGround groundADodgeCrosses;
    private AssetAccessor<? extends StaticAnimation> moveUnderWay;
    private boolean moveUnderWayIsADodge;
    private boolean guardIsUp;
    private boolean guardIsAShield;
    private boolean guardIsWornOut;
    private boolean awaitsABlowToParry;
    private int blocksInARow;
    private long gameTimeOfTheLastBlock = LONG_BEFORE_ANY_FIGHT;
    private long gameTimeTheGuardWasLastNeeded = LONG_BEFORE_ANY_FIGHT;
    private long gameTimeAParryWasLastTimed = LONG_BEFORE_ANY_FIGHT;
    private long gameTimeOfTheLastParry = LONG_BEFORE_ANY_FIGHT;
    private int dodgesBegun;
    private int blowsBlocked;
    private int blowsParried;
    private int heavyBlowsSoftened;
    private int guardsBroken;

    EpicFightCompanionDefence(EpicFightCompanionPatch body) {
        this.body = body;
        this.companion = body.getOriginal();
    }

    void tick() {
        if (inUse) {
            try {
                this.followWhatThreatensTheCompanion();
            } catch (RuntimeException | LinkageError failure) {
                giveUp(failure);
                this.standDown();
            }
        }
        this.companion.setStaminaPercent(inUse
                ? StaminaStrip.percentOf(this.stamina.points(), this.stamina.most())
                : StaminaStrip.NO_STAMINA_PERCENT);
    }

    boolean blocks(DamageSource blow, float damage) {
        if (!inUse || !this.guardIsUp) {
            return false;
        }
        try {
            return this.takeOnTheGuard(blow, damage);
        } catch (RuntimeException | LinkageError failure) {
            giveUp(failure);
            this.standDown();
            return false;
        }
    }

    void forgetTheRowOfBlocks() {
        this.blocksInARow = 0;
    }

    boolean guardsInsteadOfSwinging() {
        if (this.guardIsUp) {
            return true;
        }
        if (!inUse || !this.awaitsABlowToParry) {
            return false;
        }
        try {
            this.raiseTheGuardBetweenTwoSwings();
            return true;
        } catch (RuntimeException | LinkageError failure) {
            giveUp(failure);
            this.standDown();
            return false;
        }
    }

    boolean holdsTheCompanionStill() {
        return this.moveUnderWay != null && this.body.getEntityState().movementLocked();
    }

    boolean isDodging() {
        return this.moveUnderWay != null && this.moveUnderWayIsADodge;
    }

    boolean isGuardUp() {
        return this.guardIsUp;
    }

    CompanionStamina stamina() {
        return this.stamina;
    }

    int dodgesBegun() {
        return this.dodgesBegun;
    }

    int blowsBlocked() {
        return this.blowsBlocked;
    }

    int blowsParried() {
        return this.blowsParried;
    }

    int heavyBlowsSoftened() {
        return this.heavyBlowsSoftened;
    }

    int guardsBroken() {
        return this.guardsBroken;
    }

    private static void giveUp(Throwable failure) {
        if (!inUse) {
            return;
        }
        inUse = false;
        Dropzone.LOGGER.warn("[dropzone] Epic Fight dodging and guarding failed and are off; companions keep fighting without them", failure);
    }

    private void standDown() {
        this.awaitsABlowToParry = false;
        this.moveUnderWay = null;
        this.moveUnderWayIsADodge = false;
        this.companion.setHeldStillByItsBody(false);
        this.lowerTheGuard();
    }

    private void followWhatThreatensTheCompanion() {
        this.awaitsABlowToParry = false;
        EntityState state = this.body.getEntityState();
        this.stamina.tick(state.inaction());
        if (this.moveUnderWay != null && !this.body.getServerAnimator().isPlaying(this.moveUnderWay)) {
            this.moveUnderWay = null;
            this.moveUnderWayIsADodge = false;
        }
        this.companion.setHeldStillByItsBody(this.moveUnderWay != null && state.movementLocked());
        if (this.guardIsUp && this.guardIsAShield && !this.companion.isGuardingWithShield()) {
            this.guardIsUp = false;
        }
        DodgeStyle dodge = this.companion.getDodgeStyle();
        GuardStyle guard = this.companion.getGuardStyle();
        if ((dodge == DodgeStyle.NONE && guard == GuardStyle.NONE) || !this.mayDefendItself()) {
            this.lowerTheGuard();
            return;
        }
        long now = this.companion.level().getGameTime();
        this.blocksInARow = DefenceRules.blocksInARowAfter(this.blocksInARow, now - this.gameTimeOfTheLastBlock);
        this.guardIsWornOut = DefenceRules.staysWornOut(this.guardIsWornOut, this.stamina.points());
        EpicFightGuards.GuardMoves guardMoves = guard == GuardStyle.NONE ? null : EpicFightGuards.ofWhatIsHeldBy(this.body);
        EpicFightCompanionPassives passives = this.body.passives();
        boolean couldBeginAMove = this.couldBeginAMove(this.companion.onGround());
        DefenceRules.Standing standing = new DefenceRules.Standing(
                dodge,
                guard,
                guardMoves != null,
                suitsTheChosenGuard(guard, guardMoves),
                this.guardIsWornOut,
                this.stamina.points(),
                this.blocksInARow,
                this.guardIsUp,
                now - this.gameTimeOfTheLastParry,
                couldBeginAMove && !state.inaction(),
                passives.mayDodgeOutOfWhatHoldsTheBody(state) && this.couldBeginAMove(this.standsOnTheGround()),
                passives.healthADodgeMaySpend(),
                passives.hasAFreeDodgeReady());
        Threat threat = this.soonestThreat(
                dodge != DodgeStyle.NONE || DefenceRules.guardStops(DefenceRules.Kind.SHOT, standing),
                DefenceRules.guardStops(DefenceRules.Kind.BLAST, standing));
        DefenceRules.Blow blow = threat == null
                ? null
                : new DefenceRules.Blow(threat.ticksUntilItLands(), this.isInFront(threat), threat.kind(), threat.impact());
        if (this.guardIsUp) {
            if (blow != null && DefenceRules.guardsAgainst(blow, standing)) {
                this.gameTimeTheGuardWasLastNeeded = now;
            }
            if (guardMoves == null || !DefenceRules.keepsTheGuardUp(blow, standing, now - this.gameTimeTheGuardWasLastNeeded)) {
                this.lowerTheGuard();
            } else {
                this.stamina.holdTheRefillBack();
            }
        }
        int enemiesNearby = blow != null && DefenceRules.parriesWithItsWeapon(standing) ? this.enemiesAfterItNearby() : 0;
        this.awaitsABlowToParry = DefenceRules.holdsTheNextSwingBackForAParry(blow, standing, enemiesNearby);
        if (DefenceRules.timesAParry(blow, standing, now - this.gameTimeAParryWasLastTimed)) {
            this.gameTimeAParryWasLastTimed = now;
        }
        switch (DefenceRules.responseTo(blow, standing)) {
            case RAISE_THE_GUARD:
                this.raiseTheGuard(guardMoves, now);
                break;
            case DODGE:
                this.dodgeAwayFrom(threat, dodge);
                break;
            default:
                break;
        }
    }

    private static boolean suitsTheChosenGuard(GuardStyle guard, EpicFightGuards.GuardMoves guardMoves) {
        if (guardMoves == null) {
            return false;
        }
        switch (guard) {
            case PARRYING:
                return guardMoves.parries();
            case IMPACT_GUARD:
                return guardMoves.takesHeavyBlows();
            default:
                return false;
        }
    }

    private boolean mayDefendItself() {
        return this.companion.isAlive()
                && !this.companion.isSleeping()
                && !this.companion.isPassenger()
                && !this.companion.isInSittingPose()
                && !this.companion.isEmergencyRetreating()
                && !this.companion.isWorkJobRunning();
    }

    private void raiseTheGuardBetweenTwoSwings() {
        EntityState state = this.body.getEntityState();
        boolean inTheMiddleOfASwing = state.inaction() && !state.canBasicAttack();
        if (inTheMiddleOfASwing || this.moveUnderWay != null || !this.couldBeginAMove(this.standsOnTheGround())) {
            return;
        }
        EpicFightGuards.GuardMoves guardMoves = EpicFightGuards.ofWhatIsHeldBy(this.body);
        if (guardMoves != null) {
            this.raiseTheGuard(guardMoves, this.companion.level().getGameTime());
        }
    }

    private boolean standsOnTheGround() {
        return this.companion.onGround()
                || !this.companion.level().noCollision(
                        this.companion, this.companion.getBoundingBox().move(0.0D, -BLOCKS_UNDER_THE_FEET_THAT_COUNT_AS_GROUND, 0.0D));
    }

    private boolean couldBeginAMove(boolean onTheGround) {
        return onTheGround
                && !this.body.isChargingASpecialMove()
                && !this.companion.isInWater()
                && !CompanionSpells.isCasting(this.companion)
                && !this.isEatingOrDrinking();
    }

    private boolean isEatingOrDrinking() {
        if (!this.companion.isUsingItem()) {
            return false;
        }
        UseAnim use = this.companion.getUseItem().getUseAnimation();
        return use == UseAnim.EAT || use == UseAnim.DRINK;
    }

    private boolean isInFront(Threat threat) {
        Vec3 look = this.companion.getViewVector(1.0F);
        return DefenceRules.isFromTheFront(look.x, look.z, threat.towardsItX(), threat.towardsItZ());
    }

    private Threat soonestThreat(boolean watchesShots, boolean watchesBlasts) {
        Level level = this.companion.level();
        Threat soonest = null;
        for (Mob attacker : level.getEntitiesOfClass(
                Mob.class,
                this.companion.getBoundingBox().inflate(DefenceRules.BLOCKS_A_BLOW_REACHES),
                mob -> mob != this.companion && mob.isAlive() && mob.getTarget() == this.companion)) {
            ComingBlow coming = this.blowOnItsWayFrom(attacker);
            if (coming != null && (soonest == null || coming.ticksUntilItLands() < soonest.ticksUntilItLands())) {
                soonest = this.threatFrom(
                        attacker.getX() - this.companion.getX(),
                        attacker.getZ() - this.companion.getZ(),
                        coming.ticksUntilItLands(),
                        DefenceRules.Kind.STRIKE,
                        coming.impact());
            }
        }
        if (watchesShots) {
            for (Projectile shot : level.getEntitiesOfClass(
                    Projectile.class,
                    this.companion.getBoundingBox().inflate(DefenceRules.BLOCKS_A_SHOT_IS_WATCHED_FROM),
                    this::isAShotToAvoid)) {
                Vec3 flight = shot.getDeltaMovement();
                int ticks = DefenceRules.ticksUntilAShotArrives(
                        this.companion.getX() - shot.getX(),
                        this.companion.getY() - shot.getY(),
                        this.companion.getZ() - shot.getZ(),
                        flight.x,
                        flight.y,
                        flight.z,
                        this.companion.getBbWidth() * 0.5D,
                        this.companion.getBbHeight());
                if (ticks != DefenceRules.NEVER && (soonest == null || ticks < soonest.ticksUntilItLands())) {
                    soonest = this.threatFrom(-flight.x, -flight.z, ticks, DefenceRules.Kind.SHOT, DefenceRules.IMPACT_OF_A_PLAIN_BLOW);
                }
            }
        }
        if (watchesBlasts) {
            for (Creeper creeper : level.getEntitiesOfClass(
                    Creeper.class,
                    this.companion.getBoundingBox().inflate(DefenceRules.BLOCKS_A_BLAST_IS_WATCHED_FROM),
                    swelling -> swelling.isAlive() && (swelling.getSwellDir() > 0 || swelling.isIgnited()))) {
                int ticks = DefenceRules.ticksUntilACreeperBlasts(creeper.getSwelling(1.0F));
                float damage = DefenceRules.damageOfABlastAt(
                        this.companion.distanceTo(creeper),
                        creeper.isPowered() ? DefenceRules.POWER_OF_A_CHARGED_CREEPER_BLAST : DefenceRules.POWER_OF_A_CREEPER_BLAST);
                if (damage > 0.0F && (soonest == null || ticks < soonest.ticksUntilItLands())) {
                    soonest = this.threatFrom(
                            creeper.getX() - this.companion.getX(),
                            creeper.getZ() - this.companion.getZ(),
                            ticks,
                            DefenceRules.Kind.BLAST,
                            damage);
                }
            }
        }
        return soonest;
    }

    private int enemiesAfterItNearby() {
        return this.companion.level().getEntitiesOfClass(
                Mob.class,
                this.companion.getBoundingBox().inflate(DefenceRules.BLOCKS_AROUND_ENEMIES_COUNT_AS_NEARBY),
                mob -> mob != this.companion && mob.isAlive() && mob.getTarget() == this.companion).size();
    }

    private Threat threatFrom(double towardsItX, double towardsItZ, int ticksUntilItLands, DefenceRules.Kind kind, float impact) {
        double length = Math.sqrt(towardsItX * towardsItX + towardsItZ * towardsItZ);
        if (length < SHORTEST_WAY_WITH_A_DIRECTION) {
            Vec3 look = this.companion.getViewVector(1.0F);
            double lookLength = Math.sqrt(look.x * look.x + look.z * look.z);
            return lookLength < SHORTEST_WAY_WITH_A_DIRECTION
                    ? new Threat(0.0D, 1.0D, ticksUntilItLands, kind, impact)
                    : new Threat(look.x / lookLength, look.z / lookLength, ticksUntilItLands, kind, impact);
        }
        return new Threat(towardsItX / length, towardsItZ / length, ticksUntilItLands, kind, impact);
    }

    private boolean isAShotToAvoid(Projectile shot) {
        if (!shot.isAlive() || shot instanceof FishingHook) {
            return false;
        }
        Entity shooter = shot.getOwner();
        return shooter == null || (shooter != this.companion && !this.companion.isAlliedTo(shooter));
    }

    private ComingBlow blowOnItsWayFrom(Mob attacker) {
        LivingEntityPatch<?> attackerBody = EpicFightCapabilities.getEntityPatch(attacker, LivingEntityPatch.class);
        if (attackerBody == null) {
            return null;
        }
        AnimationPlayer player = attackerBody.<Animator>getAnimator().getPlayerFor(null);
        DynamicAnimation playing = player.getAnimation().get();
        if (!(player.getRealAnimation().get() instanceof AttackAnimation move) || move.phases.length == 0) {
            return null;
        }
        float speed = playing.getPlaySpeed(attackerBody, playing);
        float elapsed = player.getElapsedTime();
        AttackAnimation.Phase phase;
        int ticks;
        if (playing.isLinkAnimation()) {
            phase = move.phases[0];
            ticks = DefenceRules.ticksUntil(playing.getTotalTime() - elapsed + phase.preDelay, speed);
        } else {
            phase = move.getPhaseByTime(elapsed);
            if (elapsed >= phase.contact) {
                return null;
            }
            ticks = DefenceRules.ticksUntil(phase.preDelay - elapsed, speed);
        }
        float impact = move.getEpicFightDamageSource(attackerBody, this.companion, phase).calculateImpact();
        return new ComingBlow(ticks, Math.max(impact, 0.0F));
    }

    private void raiseTheGuard(EpicFightGuards.GuardMoves guardMoves, long now) {
        this.gameTimeTheGuardWasLastNeeded = now;
        if (this.guardIsUp) {
            return;
        }
        if (guardMoves.withAShield()) {
            this.companion.raiseShield();
            if (!this.companion.isGuardingWithShield()) {
                return;
            }
        } else {
            this.companion.setGuardingWithItsWeapon(true);
        }
        this.guardIsUp = true;
        this.guardIsAShield = guardMoves.withAShield();
    }

    private void lowerTheGuard() {
        this.companion.setGuardingWithItsWeapon(false);
        if (this.guardIsUp && this.guardIsAShield) {
            this.companion.lowerShield();
        }
        this.guardIsUp = false;
    }

    private boolean takeOnTheGuard(DamageSource blow, float damage) {
        EpicFightGuards.GuardMoves guardMoves = EpicFightGuards.ofWhatIsHeldBy(this.body);
        Entity offender = blow.getDirectEntity() == null ? blow.getEntity() : blow.getDirectEntity();
        Vec3 from = blow.getSourcePosition();
        if (guardMoves == null || offender == null || from == null) {
            return false;
        }
        GuardStyle guard = this.companion.getGuardStyle();
        boolean parries = guard == GuardStyle.PARRYING && guardMoves.parries();
        boolean takesHeavyBlows = guard == GuardStyle.IMPACT_GUARD && guardMoves.takesHeavyBlows();
        if (!isAKindTheGuardStops(blow, parries, takesHeavyBlows) || !this.comesFromTheFront(offender, from)) {
            return false;
        }
        boolean carriesAnImpactOfItsOwn = blow instanceof EpicFightDamageSource;
        float impactOfTheBlow = blow instanceof EpicFightDamageSource weighed ? weighed.calculateImpact() : DefenceRules.IMPACT_OF_A_PLAIN_BLOW;
        float impact = blow.is(DamageTypeTags.IS_EXPLOSION) ? damage : impactOfTheBlow;
        long now = this.companion.level().getGameTime();
        boolean parried = parries && DefenceRules.isParried(now - this.gameTimeAParryWasLastTimed);
        float push = DefenceRules.pushOfABlockedBlow(carriesAnImpactOfItsOwn, impactOfTheBlow);
        boolean paid = true;
        if (parried) {
            this.gameTimeAParryWasLastTimed = LONG_BEFORE_ANY_FIGHT;
            this.gameTimeOfTheLastParry = now;
            float cost = DefenceRules.staminaAParryCosts(impact);
            if (this.stamina.covers(cost)) {
                this.stamina.pay(cost);
            }
            push *= DefenceRules.SHARE_OF_THE_PUSH_A_PARRY_LEAVES;
        } else {
            this.blocksInARow = DefenceRules.blocksInARowAfter(this.blocksInARow, now - this.gameTimeOfTheLastBlock) + 1;
            this.gameTimeOfTheLastBlock = now;
            paid = this.stamina.pay(DefenceRules.staminaABlockCosts(
                    DefenceRules.staminaEachBlockInARowAdds(takesHeavyBlows), this.blocksInARow, impact));
        }
        this.body.playSound(EpicFightSounds.CLASH.get(), -0.05F, 0.1F);
        if (this.companion.level() instanceof ServerLevel level) {
            EpicFightParticles.HIT_BLUNT.get().spawnParticleWithArgument(level, HitParticleType.FRONT_OF_EYES, HitParticleType.ZERO, this.companion, offender);
            if (takesHeavyBlows) {
                EpicFightParticles.AIR_BURST.get().spawnParticleWithArgument(level, this.companion, offender);
            }
        }
        this.body.knockBackEntity(offender.position(), push);
        if (takesHeavyBlows && isAHeavyKind(blow)) {
            this.letAShareThrough(blow, damage);
        }
        this.body.countHurtTime(damage);
        LivingEntityPatch<?> attackerBody = EpicFightCapabilities.getEntityPatch(blow.getEntity(), LivingEntityPatch.class);
        if (attackerBody != null) {
            attackerBody.setLastAttackEntity(this.companion);
        }
        if (blow.getDirectEntity() instanceof LivingEntity) {
            LivingEntityPatch<?> strikerBody = EpicFightCapabilities.getEntityPatch(blow.getDirectEntity(), LivingEntityPatch.class);
            if (strikerBody != null) {
                strikerBody.onAttackBlocked(blow, this.body);
            }
        }
        if (parried) {
            this.blowsParried++;
            if (DefenceRules.lowersTheGuardAfterAParry(this.enemiesAfterItNearby())) {
                this.lowerTheGuard();
            }
            this.play(guardMoves.whenABlowIsParried(this.blowsParried), false);
        } else if (paid) {
            this.blowsBlocked++;
            this.play(guardMoves.whenABlowIsBlocked(), false);
        } else {
            this.guardsBroken++;
            this.guardIsWornOut = true;
            this.lowerTheGuard();
            this.play(guardMoves.whenTheGuardBreaks(), false);
            this.body.playSound(EpicFightSounds.NEUTRALIZE_MOBS.get(), 3.0F, 0.0F, 0.1F);
        }
        return true;
    }

    private void letAShareThrough(DamageSource blow, float damage) {
        EpicFightDamageSource softened = blow instanceof EpicFightDamageSource own ? own : EpicFightDamageSources.fromVanillaDamageSource(blow);
        softened.addRuntimeTag(EpicFightDamageTypeTags.UNBLOCKALBE);
        softened.addRuntimeTag(EpicFightDamageTypeTags.NO_STUN);
        this.heavyBlowsSoftened++;
        this.companion.hurt(softened, damage * DefenceRules.SHARE_OF_THE_DAMAGE_AN_IMPACT_GUARD_LETS_THROUGH);
    }

    private boolean comesFromTheFront(Entity offender, Vec3 from) {
        Vec3 look = this.companion.getViewVector(1.0F);
        if (offender instanceof Projectile shot) {
            Vec3 flight = shot.getDeltaMovement();
            if (flight.x * flight.x + flight.z * flight.z > SHORTEST_WAY_WITH_A_DIRECTION) {
                return DefenceRules.isFromTheFront(look.x, look.z, -flight.x, -flight.z);
            }
        }
        return DefenceRules.isFromTheFront(look.x, look.z, from.x - this.companion.getX(), from.z - this.companion.getZ());
    }

    private static boolean isAKindTheGuardStops(DamageSource blow, boolean parries, boolean takesHeavyBlows) {
        if (blow.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || blow.is(EpicFightDamageTypeTags.UNBLOCKALBE)
                || blow.is(EpicFightDamageTypeTags.GUARD_PUNCTURE)) {
            return false;
        }
        if (takesHeavyBlows) {
            return true;
        }
        if (blow.is(DamageTypeTags.IS_PROJECTILE)) {
            return parries;
        }
        return !blow.is(DamageTypeTags.BYPASSES_ARMOR)
                && !blow.is(DamageTypeTags.IS_EXPLOSION)
                && !blow.is(DamageTypes.MAGIC)
                && !blow.is(DamageTypeTags.IS_FIRE);
    }

    private static boolean isAHeavyKind(DamageSource blow) {
        return blow.is(DamageTypeTags.IS_EXPLOSION)
                || blow.is(DamageTypes.MAGIC)
                || blow.is(DamageTypeTags.IS_FIRE)
                || blow.is(DamageTypeTags.IS_PROJECTILE)
                || blow.is(DamageTypeTags.BYPASSES_ARMOR);
    }

    private void play(AssetAccessor<? extends StaticAnimation> move, boolean isADodge) {
        this.moveUnderWay = move;
        this.moveUnderWayIsADodge = isADodge;
        this.body.playAnimationSynchronized(move, 0.0F);
        this.body.updateEntityState();
        this.companion.setHeldStillByItsBody(this.body.getEntityState().movementLocked());
    }

    private void dodgeAwayFrom(Threat threat, DodgeStyle style) {
        boolean awayFromAShot = threat.kind() == DefenceRules.Kind.SHOT;
        for (DefenceRules.Side side : DefenceRules.sidesToTry(awayFromAShot, this.companion.getRandom().nextBoolean())) {
            EpicFightDodges.DodgeMove move = EpicFightDodges.awayFrom(style, side, threat.towardsItX(), threat.towardsItZ());
            if (this.hasClearGroundFor(move)) {
                this.begin(move, style);
                return;
            }
        }
    }

    private boolean hasClearGroundFor(EpicFightDodges.DodgeMove move) {
        AttributeInstance speed = this.companion.getAttribute(Attributes.MOVEMENT_SPEED);
        double stretch = speed == null || speed.getBaseValue() <= 0.0D ? 1.0D : Math.max(1.0D, speed.getValue() / speed.getBaseValue());
        double blocks = move.blocks() * stretch;
        if (this.groundADodgeCrosses == null) {
            this.groundADodgeCrosses = new ClearGround(this.companion);
        }
        ClearGround ground = this.groundADodgeCrosses;
        int feetY = this.companion.getBlockY();
        ground.startLooking(this.companion.level().getGameTime());
        try {
            return StraightLane.everyColumnPasses(
                    this.companion.getX(),
                    this.companion.getZ(),
                    this.companion.getX() + move.towardsX() * blocks,
                    this.companion.getZ() + move.towardsZ() * blocks,
                    this.companion.getBbWidth() * 0.5D,
                    (x, z) -> ground.isClear(x, feetY, z));
        } finally {
            ground.stopLooking();
        }
    }

    private void begin(EpicFightDodges.DodgeMove move, DodgeStyle style) {
        EpicFightCompanionPassives passives = this.body.passives();
        DefenceRules.DodgeBill bill = DefenceRules.billForADodge(
                style, this.stamina.points(), passives.hasAFreeDodgeReady(), this.body.getEntityState().hurt());
        if (bill.health() > passives.healthADodgeMaySpend()) {
            return;
        }
        if (bill.stamina() > 0.0F) {
            this.stamina.pay(bill.stamina());
        }
        if (bill.usesTheFreeDodge()) {
            passives.useTheFreeDodge();
        }
        if (bill.health() > 0.0F) {
            passives.payForADodgeWithHealth(bill.health());
        }
        this.lowerTheGuard();
        if (this.companion.isUsingItem()) {
            this.companion.stopUsingItem();
        }
        this.companion.getNavigation().stop();
        float yaw = move.yawOfTheBody();
        this.companion.setYRot(yaw);
        this.companion.yRotO = yaw;
        this.companion.setYBodyRot(yaw);
        this.companion.yBodyRotO = yaw;
        this.companion.setYHeadRot(yaw);
        this.companion.yHeadRotO = yaw;
        this.dodgesBegun++;
        passives.aDodgeBegan();
        this.play(move.animation(), true);
    }
}
