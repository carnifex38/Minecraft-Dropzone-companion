package com.dorosz.dropzone.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.CompanionRangedAttackGoal;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.growth.GrowthService;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.GrowthRegistry;
import com.dorosz.dropzone.growth.data.GrowthRules;
import com.dorosz.dropzone.growth.data.PerkDefinition;
import com.dorosz.dropzone.growth.effect.GrowthAttributeModifiers;
import com.dorosz.dropzone.growth.effect.GrowthBoards;
import com.dorosz.dropzone.growth.state.GrowthLevels;
import com.dorosz.dropzone.growth.state.GrowthPicks;
import com.dorosz.dropzone.social.RelationshipData;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class GrowthEffectGameTests {
    private static final float STRIKE = 10.0F;
    private static final double TOLERANCE = 0.02D;
    private static final int BONDED_POINTS = 700;

    private GrowthEffectGameTests() {}

    private static void floor(GameTestHelper helper, int size) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(origin, origin.offset(size, 0, size))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
    }

    @SuppressWarnings("removal")
    private static ServerPlayer owner(GameTestHelper helper, int x) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        moveTo(helper, owner, x);
        return owner;
    }

    private static void moveTo(GameTestHelper helper, LivingEntity entity, int x) {
        BlockPos spot = helper.absolutePos(new BlockPos(x, 2, 2));
        entity.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
    }

    private static CompanionEntity fighter(GameTestHelper helper, UUID ownerId, int x, String... picks) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion creation failed");
        companion.setUUID(UUID.randomUUID());
        companion.setTame(true, false);
        companion.setOwnerUUID(ownerId);
        companion.setMode(CompanionMode.FOLLOW);
        companion.setRelationship(ownerId, RelationshipData.EMPTY.withPoints(BONDED_POINTS));
        companion.growth().setCombatXp(GrowthLevels.maxXp(50));
        for (String pick : picks) {
            String[] parts = pick.split("/");
            companion.growth().recordPick(parts[0], Integer.parseInt(parts[1]), "dropzone:" + parts[2]);
        }
        moveTo(helper, companion, x);
        companion.growthRuntime().refresh(companion);
        return companion;
    }

    private static CompanionEntity fighter(GameTestHelper helper, ServerPlayer owner, int x, String... picks) {
        return fighter(helper, owner.getUUID(), x, picks);
    }

    private static Cow dummy(GameTestHelper helper, int x) {
        Cow cow = EntityType.COW.create(helper.getLevel());
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
        cow.setHealth(1000.0F);
        moveTo(helper, cow, x);
        return cow;
    }

    private static float strike(CompanionEntity attacker, LivingEntity target, float amount) {
        float before = target.getHealth();
        target.invulnerableTime = 0;
        target.hurt(attacker.damageSources().mobAttack(attacker), amount);
        return before - target.getHealth();
    }

    private static float wound(LivingEntity victim, LivingEntity attacker, float amount) {
        float before = victim.getHealth();
        victim.invulnerableTime = 0;
        victim.hurt(victim.damageSources().mobAttack(attacker), amount);
        return before - victim.getHealth();
    }

    private static Zombie bystander(GameTestHelper helper) {
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        zombie.setNoAi(true);
        return zombie;
    }

    private static void assertRatio(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < TOLERANCE, what + ": expected " + expected + " but got " + actual);
    }

    private static void assertNear(GameTestHelper helper, double actual, double expected, double tolerance, String what) {
        helper.assertTrue(Math.abs(actual - expected) < tolerance, what + ": expected " + expected + " but got " + actual);
    }

    private static void withDefinitions(GrowthDefinitions replacement, Runnable body) {
        GrowthDefinitions original = GrowthRegistry.definitions();
        GrowthRegistry.publish(replacement.withRevision(original.revision() + 1L));
        try {
            body.run();
        } finally {
            GrowthRegistry.publish(original.withRevision(GrowthRegistry.revision() + 1L));
        }
    }

    @GameTest(template = "empty")
    public static void aDamagePerkRaisesTheCompanionsHit(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        float plain = strike(fighter(helper, owner, 2), dummy(helper, 4), STRIKE);
        float perked = strike(fighter(helper, owner, 3, "combat/0/fierce"), dummy(helper, 4), STRIKE);
        assertRatio(helper, perked / plain, 1.1D, "damage with Fierce against none");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void damageBonusesFromTwoPerksAddInsteadOfCompounding(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        float plain = strike(fighter(helper, owner, 2), dummy(helper, 4), STRIKE);
        float perked = strike(fighter(helper, owner, 3, "combat/0/fierce", "heart/1/brave_heart"), dummy(helper, 4), STRIKE);
        assertRatio(helper, perked / plain, 1.2D, "Fierce plus Brave Heart");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aTakenReductionLowersTheHitTheCompanionSuffers(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        Zombie zombie = bystander(helper);
        float plain = wound(fighter(helper, owner, 2), zombie, STRIKE);
        float guarded = wound(fighter(helper, owner, 3, "heart/4/spouse"), zombie, STRIKE);
        assertRatio(helper, guarded / plain, 0.85D, "damage taken with Spouse near the owner");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aNearOwnerReductionDoesNothingWhenTheOwnerIsFarAway(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity guarded = fighter(helper, owner, 2, "heart/4/spouse");
        moveTo(helper, owner, 60);
        float far = wound(guarded, bystander(helper), STRIKE);
        assertRatio(helper, far / STRIKE, 1.0D, "damage taken with the owner far away");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void summedReductionsStopAtTheRulesCap(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity guarded = fighter(helper, owner, 2, "combat/2/ironhide", "heart/4/spouse");
        guarded.invulnerableTime = 0;
        float before = guarded.getHealth();
        guarded.hurt(guarded.damageSources().onFire(), STRIKE);
        float lost = before - guarded.getHealth();
        assertRatio(helper, lost / STRIKE, 0.4D, "fire damage with 65 percent of reductions against a 60 percent cap");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ironhideOnlyHelpsAgainstHazards(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity guarded = fighter(helper, owner, 2, "combat/2/ironhide");
        float blow = wound(guarded, bystander(helper), STRIKE);
        assertRatio(helper, blow / STRIKE, 1.0D, "ordinary blow with Ironhide");
        guarded.invulnerableTime = 0;
        float before = guarded.getHealth();
        guarded.hurt(guarded.damageSources().onFire(), STRIKE);
        assertRatio(helper, (before - guarded.getHealth()) / STRIKE, 0.5D, "fire damage with Ironhide");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void siphonHealsAFractionOfTheDamageDealt(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity drinker = fighter(helper, owner, 2, "combat/3/siphon");
        drinker.setHealth(10.0F);
        float dealt = strike(drinker, dummy(helper, 4), 20.0F);
        assertNear(helper, drinker.getHealth(), 10.0D + dealt * 0.05D, 0.05D, "health after a siphoned hit");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void enduranceFiresOnceThenCoolsDown(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity survivor = fighter(helper, owner, 2, "heart/3/endurance");
        survivor.setHealth(10.0F);
        wound(survivor, bystander(helper), 100.0F);
        assertNear(helper, survivor.getHealth(), 4.0D, 0.01D, "health left by the first lethal blow");
        helper.assertFalse(survivor.growthRuntime().timers().isSurviveReady(helper.getLevel().getGameTime()), "Endurance should now be cooling down");

        List<Float> seen = new ArrayList<>();
        Consumer<LivingDamageEvent.Pre> recorder = event -> {
            seen.add(event.getNewDamage());
            event.setNewDamage(0.0F);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, recorder);
        try {
            wound(survivor, bystander(helper), 100.0F);
        } finally {
            NeoForge.EVENT_BUS.unregister(recorder);
        }
        helper.assertValueEqual(seen.size(), 1, "damage events seen while Endurance was cooling down");
        assertNear(helper, seen.get(0), 100.0D, 0.01D, "the second blow must reach the lowest priority untouched");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void enduranceNeverSavesTheCompanionFromTheVoid(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity survivor = fighter(helper, owner, 2, "heart/3/endurance");
        survivor.setHealth(10.0F);
        List<Float> seen = new ArrayList<>();
        Consumer<LivingDamageEvent.Pre> recorder = event -> {
            seen.add(event.getNewDamage());
            event.setNewDamage(0.0F);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, recorder);
        try {
            survivor.invulnerableTime = 0;
            survivor.hurt(survivor.damageSources().fellOutOfWorld(), 100.0F);
        } finally {
            NeoForge.EVENT_BUS.unregister(recorder);
        }
        helper.assertValueEqual(seen.size(), 1, "damage events seen for the void blow");
        assertNear(helper, seen.get(0), 100.0D, 0.01D, "void damage must not be reduced by Endurance");
        helper.assertTrue(survivor.growthRuntime().timers().isSurviveReady(helper.getLevel().getGameTime()), "the void must not spend Endurance");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void momentumStartsAfterThreeQuickHits(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity striker = fighter(helper, owner, 2, "combat/2/momentum");
        Cow target = dummy(helper, 4);
        for (int hit = 0; hit < 2; hit++) {
            assertRatio(helper, strike(striker, target, STRIKE) / STRIKE, 1.0D, "hit " + (hit + 1) + " before the streak");
        }
        strike(striker, target, STRIKE);
        assertRatio(helper, strike(striker, target, STRIKE) / STRIKE, 1.15D, "the hit after three quick hits");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void momentumNeverStartsWhenHitsAreSpreadOut(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity striker = fighter(helper, owner, 2, "combat/2/momentum");
        Cow target = dummy(helper, 4);
        strike(striker, target, STRIKE);
        helper.runAfterDelay(70L, () -> {
            strike(striker, target, STRIKE);
            helper.runAfterDelay(70L, () -> {
                strike(striker, target, STRIKE);
                assertRatio(helper, strike(striker, target, STRIKE) / STRIKE, 1.0D, "the fourth hit when the first three were 70 ticks apart");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void openingStrikeOnlyBoostsTheFirstHitOnEachTarget(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity striker = fighter(helper, owner, 2, "combat/1/opening_strike");
        Cow first = dummy(helper, 4);
        Cow second = dummy(helper, 5);
        assertRatio(helper, strike(striker, first, STRIKE) / STRIKE, 1.5D, "first hit on the first target");
        assertRatio(helper, strike(striker, first, STRIKE) / STRIKE, 1.0D, "second hit on the first target");
        assertRatio(helper, strike(striker, second, STRIKE) / STRIKE, 1.5D, "first hit on a new target");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void giantSlayerNeedsABigTarget(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity striker = fighter(helper, owner, 2, "combat/4/giant_slayer");
        Cow giant = dummy(helper, 4);
        assertRatio(helper, strike(striker, giant, STRIKE) / STRIKE, 1.25D, "hit on a 1000 health target");
        Cow small = EntityType.COW.create(helper.getLevel());
        moveTo(helper, small, 5);
        assertRatio(helper, strike(striker, small, 5.0F) / 5.0D, 1.0D, "hit on a 10 health target");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void hordeBreakerCountsNearbyEnemiesUpToItsMaximum(GameTestHelper helper) {
        floor(helper, 12);
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity striker = fighter(helper, owner, 2, "combat/4/horde_breaker");
        Cow target = dummy(helper, 4);
        assertRatio(helper, strike(striker, target, STRIKE) / STRIKE, 1.0D, "hit with no enemies around");
        List<Creeper> crowd = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            Creeper creeper = EntityType.CREEPER.create(helper.getLevel());
            creeper.setNoAi(true);
            creeper.setPersistenceRequired();
            moveTo(helper, creeper, 3 + index % 3);
            helper.getLevel().addFreshEntity(creeper);
            crowd.add(creeper);
            if (index == 0) {
                assertRatio(helper, strike(striker, target, STRIKE) / STRIKE, 1.1D, "hit with one enemy around");
            }
        }
        assertRatio(helper, strike(striker, target, STRIKE) / STRIKE, 1.3D, "hit with five enemies around, capped at three");
        crowd.forEach(creeper -> creeper.discard());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bloodiedOnlyAppliesBelowHalfHealth(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity striker = fighter(helper, owner, 2, "combat/3/bloodied");
        assertRatio(helper, strike(striker, dummy(helper, 4), STRIKE) / STRIKE, 1.0D, "hit at full health");
        striker.setHealth(striker.getMaxHealth() * 0.4F);
        assertRatio(helper, strike(striker, dummy(helper, 4), STRIKE) / STRIKE, 1.25D, "hit below half health");
        assertRatio(helper, wound(striker, bystander(helper), 4.0F) / 4.0D, 0.85D, "damage taken below half health");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void valorStacksGrowWithEachKill(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity striker = fighter(helper, owner, 2, "heart/3/valor");
        Cow prey = EntityType.COW.create(helper.getLevel());
        moveTo(helper, prey, 4);
        prey.setHealth(1.0F);
        strike(striker, prey, STRIKE);
        helper.assertTrue(prey.isDeadOrDying(), "the prey should be dead");
        helper.assertValueEqual(striker.growthRuntime().timers().activeStacks(helper.getLevel().getGameTime()), 1, "stacks after one kill");
        assertRatio(helper, strike(striker, dummy(helper, 5), STRIKE) / STRIKE, 1.2D, "hit with one stack");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sunderMarksATargetForEveryCompanionOfTheSameOwner(GameTestHelper helper) {
        GrowthBoards.clear();
        try {
            ServerPlayer owner = owner(helper, 5);
            CompanionEntity carrier = fighter(helper, owner, 2, "combat/4/sunder");
            CompanionEntity partner = fighter(helper, owner, 3);
            CompanionEntity stranger = fighter(helper, UUID.randomUUID(), 4);
            Cow marked = dummy(helper, 6);
            assertRatio(helper, strike(partner, dummy(helper, 7), STRIKE) / STRIKE, 1.0D, "partner hit before any mark");
            assertRatio(helper, strike(carrier, marked, STRIKE) / STRIKE, 1.0D, "the hit that places the mark");
            assertRatio(helper, strike(partner, marked, STRIKE) / STRIKE, 1.1D, "partner hit on the marked target");
            assertRatio(helper, strike(carrier, marked, STRIKE) / STRIKE, 1.1D, "carrier hit on its own mark");
            assertRatio(helper, strike(stranger, marked, STRIKE) / STRIKE, 1.0D, "hit from another owner's companion");
            assertRatio(helper, strike(partner, dummy(helper, 8), STRIKE) / STRIKE, 1.0D, "partner hit on an unmarked target");
        } finally {
            GrowthBoards.clear();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wardingPresenceShieldsNeighboursButNotDistantCompanions(GameTestHelper helper) {
        floor(helper, 60);
        GrowthBoards.clear();
        CompanionEntity carrier = null;
        CompanionEntity near = null;
        CompanionEntity far = null;
        try {
            ServerPlayer owner = owner(helper, 5);
            carrier = fighter(helper, owner, 2, "combat/4/warding_presence");
            near = fighter(helper, owner, 6);
            far = fighter(helper, owner, 40);
            for (CompanionEntity companion : List.of(carrier, near, far)) {
                companion.setNoAi(true);
                helper.getLevel().addFreshEntity(companion);
            }
            Zombie zombie = bystander(helper);
            assertRatio(helper, wound(carrier, zombie, STRIKE) / STRIKE, 0.9D, "damage taken by the carrier");
            assertRatio(helper, wound(near, zombie, STRIKE) / STRIKE, 0.9D, "damage taken by a neighbour inside the radius");
            assertRatio(helper, wound(far, zombie, STRIKE) / STRIKE, 1.0D, "damage taken by a companion outside the radius");
        } finally {
            for (CompanionEntity companion : new CompanionEntity[] {carrier, near, far}) {
                if (companion != null) {
                    companion.discard();
                }
            }
            GrowthBoards.clear();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void comfortHealsOnceTheIntervalHasPassedAndOnlyOutOfCombatNearTheOwner(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity patient = fighter(helper, owner, 2, "heart/1/comfort");
        patient.setHealth(10.0F);
        for (int second = 0; second < 19; second++) {
            patient.growthRuntime().tickSecond(patient);
        }
        assertNear(helper, patient.getHealth(), 10.0D, 0.01D, "health before a full interval");
        patient.growthRuntime().tickSecond(patient);
        assertNear(helper, patient.getHealth(), 12.0D, 0.01D, "health after twenty seconds");
        moveTo(helper, owner, 60);
        for (int second = 0; second < 40; second++) {
            patient.growthRuntime().tickSecond(patient);
        }
        assertNear(helper, patient.getHealth(), 12.0D, 0.01D, "health while the owner is far away");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void guardiansResolveOpensWhenTheOwnerIsHurtAndThenCoolsDown(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity guardian = fighter(helper, owner, 2, "heart/2/guardians_resolve");
        Zombie zombie = bystander(helper);
        assertRatio(helper, wound(guardian, zombie, STRIKE) / STRIKE, 1.0D, "damage taken while the owner is healthy");
        owner.setHealth(owner.getMaxHealth() * 0.25F);
        guardian.growthRuntime().tickSecond(guardian);
        assertRatio(helper, wound(guardian, zombie, STRIKE) / STRIKE, 0.75D, "damage taken while the owner is hurt");
        long now = helper.getLevel().getGameTime();
        helper.assertFalse(guardian.growthRuntime().timers().isWindowReady(0, now + 200L), "the window should be cooling down after it closes");
        helper.assertTrue(guardian.growthRuntime().timers().isWindowReady(0, now + 1400L), "the window should be ready again after its cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void rallyAddsSpeedAndDamageOnlyInsideTheWindow(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity rallier = fighter(helper, owner, 2, "heart/2/rally");
        double baseSpeed = rallier.getAttributeValue(Attributes.MOVEMENT_SPEED);
        assertRatio(helper, strike(rallier, dummy(helper, 4), STRIKE) / STRIKE, 1.0D, "hit before the owner is hurt");
        owner.setHealth(owner.getMaxHealth() * 0.25F);
        rallier.growthRuntime().tickSecond(rallier);
        assertRatio(helper, rallier.getAttributeValue(Attributes.MOVEMENT_SPEED) / baseSpeed, 1.3D, "speed inside the window");
        assertRatio(helper, strike(rallier, dummy(helper, 4), STRIKE) / STRIKE, 1.15D, "hit inside the window");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sturdyBondAddsArmourOnlyWhileTheOwnerIsNear(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        double bare = fighter(helper, owner, 3).getAttributeValue(Attributes.ARMOR);
        CompanionEntity companion = fighter(helper, owner, 2, "heart/0/sturdy_bond");
        assertNear(helper, companion.getAttributeValue(Attributes.ARMOR), bare + 4.0D, 0.001D, "armour with the owner near at the compile");
        moveTo(helper, owner, 60);
        companion.growthRuntime().tickSecond(companion);
        assertNear(helper, companion.getAttributeValue(Attributes.ARMOR), bare, 0.001D, "armour with the owner far away");
        moveTo(helper, owner, 5);
        companion.growthRuntime().tickSecond(companion);
        assertNear(helper, companion.getAttributeValue(Attributes.ARMOR), bare + 4.0D, 0.001D, "armour with the owner near");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anAttributePerkAppliesAndIsSweptOnReset(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity tough = fighter(helper, owner, 2, "combat/0/tough");
        double baseMaxHealth = 20.0D;
        assertNear(helper, tough.getMaxHealth(), baseMaxHealth + 4.0D, 0.001D, "maximum health with Tough");
        helper.assertTrue(tough.getAttribute(Attributes.MAX_HEALTH).hasModifier(GrowthAttributeModifiers.modifierId(0)), "the transient modifier should be present");
        GrowthService.resetPicks(tough);
        assertNear(helper, tough.getMaxHealth(), baseMaxHealth, 0.001D, "maximum health after a reset");
        helper.assertFalse(tough.getAttribute(Attributes.MAX_HEALTH).hasModifier(GrowthAttributeModifiers.modifierId(0)), "the modifier should be swept by the reset");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aStaleGrowthModifierIsSweptOnTheNextCompile(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity companion = fighter(helper, owner, 2);
        companion.getAttribute(Attributes.MAX_HEALTH).addTransientModifier(
                new AttributeModifier(GrowthAttributeModifiers.modifierId(7), 6.0D, AttributeModifier.Operation.ADD_VALUE));
        assertNear(helper, companion.getMaxHealth(), 26.0D, 0.001D, "maximum health with a leftover modifier");
        companion.growthRuntime().refresh(companion);
        assertNear(helper, companion.getMaxHealth(), 20.0D, 0.001D, "maximum health after the compile swept it");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theSavedHealthSurvivesALoadThatRaisesMaximumHealth(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity tough = fighter(helper, owner, 2, "combat/0/tough");
        tough.setHealth(24.0F);
        CompoundTag tag = tough.saveWithoutId(new CompoundTag());
        CompanionEntity copy = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        copy.setUUID(UUID.randomUUID());
        copy.load(tag);
        assertNear(helper, copy.getMaxHealth(), 24.0D, 0.001D, "maximum health after load");
        assertNear(helper, copy.getHealth(), 24.0D, 0.001D, "health after load");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aReloadThatRemovesAPerkTurnsItsEffectOffAndKeepsThePick(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        double plainResistance = fighter(helper, owner, 3).getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        CompanionEntity striker = fighter(helper, owner, 2, "combat/0/fierce", "combat/1/steady_footing");
        assertNear(helper, striker.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), plainResistance + 0.6D, 0.001D, "knockback resistance with Steady Footing");
        assertRatio(helper, strike(striker, dummy(helper, 4), STRIKE) / STRIKE, 1.1D, "hit before the reload");

        GrowthDefinitions original = GrowthRegistry.definitions();
        Map<String, PerkDefinition> without = new HashMap<>(original.perks());
        without.remove("dropzone:fierce");
        without.remove("dropzone:steady_footing");
        GrowthDefinitions trimmed = new GrowthDefinitions(original.rules(), without, original.trees(), original.unavailablePerks(), 0L);
        withDefinitions(trimmed, () -> {
            striker.growthRuntime().refreshIfStale(striker);
            assertRatio(helper, strike(striker, dummy(helper, 4), STRIKE) / STRIKE, 1.0D, "hit after the perk left the data");
            assertNear(helper, striker.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), plainResistance, 0.001D, "knockback resistance after the reload");
        });
        helper.assertValueEqual(striker.growth().pickAt("combat", 0).orElse("?"), "dropzone:fierce", "the saved pick");
        striker.growthRuntime().refreshIfStale(striker);
        assertRatio(helper, strike(striker, dummy(helper, 4), STRIKE) / STRIKE, 1.1D, "hit after the perk came back");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theMasterSwitchStopsEveryEffectButKeepsThePicks(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity striker = fighter(helper, owner, 2, "combat/0/fierce", "combat/2/ironhide");
        GrowthDefinitions original = GrowthRegistry.definitions();
        GrowthRules rules = original.rules();
        GrowthDefinitions off = new GrowthDefinitions(
                new GrowthRules(false, rules.maxLevel(), rules.orbShare(), rules.orbShareRadius(), rules.maxDamageReduction()),
                original.perks(), original.trees(), original.unavailablePerks(), 0L);
        withDefinitions(off, () -> {
            striker.growthRuntime().refreshIfStale(striker);
            assertRatio(helper, strike(striker, dummy(helper, 4), STRIKE) / STRIKE, 1.0D, "hit with growth switched off");
        });
        helper.assertValueEqual(striker.growth().pickCount(), 2, "picks kept while the switch was off");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aHeartPerkFollowsTheBondTierDownAndBackUp(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity companion = fighter(helper, owner, 2, "heart/1/brave_heart");
        assertRatio(helper, strike(companion, dummy(helper, 4), STRIKE) / STRIKE, 1.1D, "hit at the Bonded tier");
        companion.adjustRelationshipPoints(owner.getUUID(), -(BONDED_POINTS - 100));
        assertRatio(helper, strike(companion, dummy(helper, 4), STRIKE) / STRIKE, 1.0D, "hit after the bond fell to Acquaintance");
        helper.assertValueEqual(companion.growth().pickAt("heart", 1).orElse("?"), "dropzone:brave_heart", "the pick must be kept");
        companion.adjustRelationshipPoints(owner.getUUID(), BONDED_POINTS - 100);
        assertRatio(helper, strike(companion, dummy(helper, 4), STRIKE) / STRIKE, 1.1D, "hit after the bond recovered");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aPickMadeThroughTheServiceTakesEffectAtOnce(GameTestHelper helper) {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity companion = fighter(helper, owner, 2);
        assertRatio(helper, strike(companion, dummy(helper, 4), STRIKE) / STRIKE, 1.0D, "hit before the pick");
        GrowthPicks.Result result = GrowthService.pick(companion, owner.getUUID(), new GrowthPicks.Request("combat", 0, 0, 1));
        helper.assertValueEqual(result, GrowthPicks.Result.OK, "pick result");
        assertRatio(helper, strike(companion, dummy(helper, 4), STRIKE) / STRIKE, 1.1D, "hit after picking Fierce");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void swiftArrowsFlyFasterAndPiercingArrowsPierce(GameTestHelper helper) {
        floor(helper, 20);
        ServerPlayer owner = owner(helper, 5);
        Cow target = dummy(helper, 12);
        CompanionEntity plain = fighter(helper, owner, 2);
        CompanionEntity swift = fighter(helper, owner, 2, "combat/1/swift_arrows", "combat/3/piercing_arrows");
        plain.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        swift.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        AbstractArrow plainArrow = shoot(helper, plain, target);
        AbstractArrow swiftArrow = shoot(helper, swift, target);
        try {
            double ratio = swiftArrow.getDeltaMovement().length() / plainArrow.getDeltaMovement().length();
            helper.assertTrue(Math.abs(ratio - 1.3D) < 0.08D, "arrow speed ratio should be about 1.3, got " + ratio);
            helper.assertValueEqual((int) plainArrow.getPierceLevel(), 0, "pierce level without Piercing Arrows");
            helper.assertValueEqual((int) swiftArrow.getPierceLevel(), 1, "pierce level with Piercing Arrows");
        } finally {
            plainArrow.discard();
            swiftArrow.discard();
        }
        helper.succeed();
    }

    private static AbstractArrow shoot(GameTestHelper helper, CompanionEntity shooter, LivingEntity target) {
        List<AbstractArrow> before = arrowsAround(helper, shooter);
        shooter.performRangedAttack(target, 1.0F);
        List<AbstractArrow> after = arrowsAround(helper, shooter);
        after.removeAll(before);
        helper.assertValueEqual(after.size(), 1, "arrows fired");
        return after.get(0);
    }

    private static List<AbstractArrow> arrowsAround(GameTestHelper helper, CompanionEntity shooter) {
        AABB area = shooter.getBoundingBox().inflate(6.0D);
        return new ArrayList<>(helper.getLevel().getEntitiesOfClass(AbstractArrow.class, area));
    }

    @GameTest(template = "empty")
    public static void quickDrawShortensTheBowGoalsCooldownWhenItStarts(GameTestHelper helper) throws ReflectiveOperationException {
        ServerPlayer owner = owner(helper, 5);
        CompanionEntity plain = fighter(helper, owner, 2);
        CompanionEntity quick = fighter(helper, owner, 3, "combat/1/quick_draw");
        CompanionRangedAttackGoal plainGoal = new CompanionRangedAttackGoal(plain);
        CompanionRangedAttackGoal quickGoal = new CompanionRangedAttackGoal(quick);
        plainGoal.start();
        quickGoal.start();
        Field interval = RangedBowAttackGoal.class.getDeclaredField("attackIntervalMin");
        interval.setAccessible(true);
        helper.assertValueEqual(interval.getInt(plainGoal), CompanionRangedAttackGoal.DEFAULT_ATTACK_INTERVAL_TICKS, "bow interval without Quick Draw");
        helper.assertValueEqual(interval.getInt(quickGoal), 12, "bow interval with Quick Draw");
        helper.succeed();
    }
}
