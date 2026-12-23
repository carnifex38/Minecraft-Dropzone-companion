package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.CompanionShieldGuardGoal;
import com.dorosz.dropzone.ai.combat.WideSwingTargets;
import com.dorosz.dropzone.compat.CombatIntegration;
import com.dorosz.dropzone.compat.KnownModIds;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionWeaponSwings;
import com.dorosz.dropzone.entity.CompanionWeapons;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.network.CompanionWeaponSwingPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class BetterCombatGameTests {
    private BetterCombatGameTests() {}

    private static final int FLOOR_SIZE = 16;
    private static final double CENTRE = 8.5D;
    private static final int TICKS_UNTIL_AN_ATTACK_IS_READY = 30;
    private static final int TICKS_UNTIL_EQUIPMENT_COUNTS = 5;
    private static final int TICKS_BETWEEN_SWINGS = 13;
    private static final int TICKS_THAT_END_A_COMBO = 50;
    private static final float WALKING_SPEED_THAT_ALLOWS_A_SWEEP = 0.3F;
    private static final double TOLERANCE = 1.0E-4D;
    private static final int TICKS_FOR_A_DRAGON_SCENE_TO_SETTLE = 3;
    private static final double DRAGON_HEAD_HEIGHT_ABOVE_THE_FLOOR = 0.5D;

    private static boolean betterCombatIsActive() {
        return Dropzone.integrations().isActive(KnownModIds.BETTER_COMBAT) && CompanionCombat.integration().animatedAttacksAvailable();
    }

    private static void layFloor(GameTestHelper helper) {
        for (int x = 0; x <= FLOOR_SIZE; x++) {
            for (int z = 0; z <= FLOOR_SIZE; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
            }
        }
    }

    @SuppressWarnings("removal")
    private static ServerPlayer mockPlayer(GameTestHelper helper) {
        return helper.makeMockServerPlayerInLevel();
    }

    private static void placeAt(GameTestHelper helper, Entity entity, double x, double z) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
        entity.setPos(origin.getX() + x, origin.getY(), origin.getZ() + z);
    }

    private static CompanionEntity companionAt(GameTestHelper helper, UUID owner, double x, double z, ItemStack weapon) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion entity creation failed");
        companion.setUUID(UUID.randomUUID());
        if (owner != null) {
            companion.setOwnerUUID(owner);
            companion.setTame(true, false);
        }
        placeAt(helper, companion, x, z);
        companion.setNoAi(true);
        if (!weapon.isEmpty()) {
            companion.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        }
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static <T extends Mob> T standing(GameTestHelper helper, EntityType<T> type, double x, double z) {
        T mob = type.create(helper.getLevel());
        helper.assertTrue(mob != null, type + " creation failed");
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        placeAt(helper, mob, x, z);
        helper.getLevel().addFreshEntity(mob);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0D);
        mob.setHealth(400.0F);
        return mob;
    }

    private static final class HitRecord {
        private final Map<Entity, List<Float>> amounts = new HashMap<>();
        private final Map<Entity, List<Long>> gameTimes = new HashMap<>();
        private final Consumer<LivingIncomingDamageEvent> listener;

        HitRecord(CompanionEntity attacker) {
            this.listener = event -> {
                if (event.getSource().getEntity() == attacker) {
                    this.amounts.computeIfAbsent(event.getEntity(), entity -> new ArrayList<>()).add(event.getAmount());
                    this.gameTimes.computeIfAbsent(event.getEntity(), entity -> new ArrayList<>()).add(attacker.level().getGameTime());
                }
            };
            NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, this.listener);
        }

        List<Float> on(Entity victim) {
            return this.amounts.getOrDefault(victim, List.of());
        }

        List<Long> timesOn(Entity victim) {
            return this.gameTimes.getOrDefault(victim, List.of());
        }

        void stop() {
            NeoForge.EVENT_BUS.unregister(this.listener);
        }
    }

    private static final class StandInDelivery implements CombatIntegration {
        boolean present;
        boolean guardsWithShield;
        boolean writesHitDamageIntoBaseAttackDamage;
        boolean restartsAttackPace;
        boolean hitsEveryTarget;
        float damageMultiplier = 1.0F;

        @Override
        public boolean isPresent() {
            return this.present;
        }

        @Override
        public boolean guardsWithShield() {
            return this.guardsWithShield;
        }

        @Override
        public boolean writesHitDamageIntoBaseAttackDamage() {
            return this.writesHitDamageIntoBaseAttackDamage;
        }

        @Override
        public boolean restartsAttackPaceOnDeliveredHits() {
            return this.restartsAttackPace;
        }

        @Override
        public boolean hitsEveryTargetOfItsSwings() {
            return this.hitsEveryTarget;
        }

        @Override
        public boolean isDeliveringAnimatedHit() {
            return true;
        }

        @Override
        public float damageMultiplierAgainst(LivingEntity target) {
            return this.damageMultiplier;
        }
    }

    @GameTest(template = "empty")
    public static void wideSwingsCatchEnemiesButNeverFriendsOrCalmNeutralMobs(GameTestHelper helper) {
        layFloor(helper);
        ServerPlayer owner = mockPlayer(helper);
        ServerPlayer stranger = mockPlayer(helper);
        CompanionEntity companion = companionAt(helper, owner.getUUID(), CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        CompanionEntity partyMember = companionAt(helper, owner.getUUID(), CENTRE + 2.0D, CENTRE, ItemStack.EMPTY);
        CompanionEntity strangersCompanion = companionAt(helper, stranger.getUUID(), CENTRE - 2.0D, CENTRE, ItemStack.EMPTY);
        Mob husk = standing(helper, EntityType.HUSK, CENTRE, CENTRE + 2.0D);
        Mob fallenHusk = standing(helper, EntityType.HUSK, CENTRE, CENTRE - 2.0D);
        fallenHusk.setHealth(0.0F);
        Wolf wildWolf = standing(helper, EntityType.WOLF, CENTRE + 2.0D, CENTRE + 2.0D);
        Wolf angryWolf = standing(helper, EntityType.WOLF, CENTRE - 2.0D, CENTRE + 2.0D);
        angryWolf.setTarget(companion);
        Wolf strangersWolf = standing(helper, EntityType.WOLF, CENTRE + 2.0D, CENTRE - 2.0D);
        strangersWolf.setTame(true, false);
        strangersWolf.setOwnerUUID(stranger.getUUID());
        Mob villager = standing(helper, EntityType.VILLAGER, CENTRE - 2.0D, CENTRE - 2.0D);
        Mob golem = standing(helper, EntityType.IRON_GOLEM, CENTRE + 4.0D, CENTRE);
        ArmorStand armorStand = EntityType.ARMOR_STAND.create(helper.getLevel());
        helper.assertTrue(armorStand != null, "armor stand creation failed");
        placeAt(helper, armorStand, CENTRE - 4.0D, CENTRE);
        helper.getLevel().addFreshEntity(armorStand);

        helper.assertTrue(WideSwingTargets.mayCatch(companion, husk), "a monster beside the aimed target is caught by a wide swing");
        helper.assertTrue(WideSwingTargets.mayCatch(companion, angryWolf), "a neutral mob that has turned on the companion is caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, wildWolf), "a calm neutral mob is never caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, golem), "a calm iron golem is never caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, villager), "a villager is never caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, owner), "the owner is never caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, stranger), "another player is never caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, partyMember), "a companion of the same owner is never caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, strangersCompanion), "another player's companion is never caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, strangersWolf), "another player's pet is never caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, armorStand), "an armor stand is never caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, fallenHusk), "a monster that is already down is never caught");
        helper.assertFalse(WideSwingTargets.mayCatch(companion, companion), "the companion never catches itself");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aDeliveredHitRestartsTheAttackPaceOnlyWhenTheCombatIntegrationAsksForIt(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = companionAt(helper, null, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        Mob husk = standing(helper, EntityType.HUSK, CENTRE, CENTRE + 1.5D);
        helper.runAfterDelay(TICKS_UNTIL_AN_ATTACK_IS_READY, () -> {
            helper.assertTrue(companion.isAttackReady(), "test setup: the attack cooldown must have elapsed");
            StandInDelivery standIn = new StandInDelivery();
            CombatIntegration previous = CompanionCombat.integration();
            try {
                CompanionCombat.install(standIn);
                standIn.restartsAttackPace = false;
                companion.doHurtTarget(husk);
                helper.assertTrue(companion.isAttackReady(),
                        "a hit delivered by an integration that paces its own swings must leave the attack cooldown where the swing's start put it");
                standIn.restartsAttackPace = true;
                companion.doHurtTarget(husk);
                helper.assertFalse(companion.isAttackReady(), "a hit delivered by an integration that asks for it restarts the attack cooldown");
            } finally {
                CompanionCombat.install(previous);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aDeliveredHitSkipsTheSwordSweepOnlyWhenTheCombatIntegrationStrikesEveryTargetItself(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = companionAt(helper, null, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        Mob aimedHusk = standing(helper, EntityType.HUSK, CENTRE, CENTRE + 1.5D);
        Mob neighbour = standing(helper, EntityType.HUSK, CENTRE + 1.0D, CENTRE + 1.5D);
        helper.runAfterDelay(TICKS_UNTIL_AN_ATTACK_IS_READY, () -> {
            helper.assertTrue(companion.isAttackReady(), "test setup: the attack cooldown must have elapsed");
            companion.setOnGround(true);
            companion.setSpeed(WALKING_SPEED_THAT_ALLOWS_A_SWEEP);
            StandInDelivery standIn = new StandInDelivery();
            CombatIntegration previous = CompanionCombat.integration();
            HitRecord hits = new HitRecord(companion);
            try {
                CompanionCombat.install(standIn);
                standIn.hitsEveryTarget = true;
                companion.doHurtTarget(aimedHusk);
                helper.assertValueEqual(hits.on(aimedHusk).size(), 1, "test setup: hits on the aimed husk after the first swing");
                helper.assertValueEqual(hits.on(neighbour).size(), 0,
                        "hits on the neighbour from a swing whose integration strikes every target itself, so the sword sweep must stay out of it");
                aimedHusk.invulnerableTime = 0;
                standIn.hitsEveryTarget = false;
                companion.doHurtTarget(aimedHusk);
                helper.assertValueEqual(hits.on(neighbour).size(), 1,
                        "hits on the neighbour once the integration leaves side targets to the sword sweep, which proves this setup can sweep");
            } finally {
                hits.stop();
                CompanionCombat.install(previous);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aDeliveredHitDealsTheWeaponsDamageTimesTheCombatIntegrationsMultiplier(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = companionAt(helper, null, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        Mob husk = standing(helper, EntityType.HUSK, CENTRE, CENTRE + 1.5D);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            float weaponDamage = (float) companion.getAttributeValue(Attributes.ATTACK_DAMAGE);
            float bareDamage = (float) companion.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
            helper.assertTrue(weaponDamage > bareDamage, "test setup: the iron sword must add to the companion's attack damage, but it is " + weaponDamage);
            StandInDelivery standIn = new StandInDelivery();
            CombatIntegration previous = CompanionCombat.integration();
            HitRecord hits = new HitRecord(companion);
            try {
                CompanionCombat.install(standIn);
                companion.doHurtTarget(husk);
                husk.invulnerableTime = 0;
                standIn.damageMultiplier = 0.5F;
                companion.doHurtTarget(husk);
                husk.invulnerableTime = 0;
                standIn.damageMultiplier = 1.0F;
                standIn.writesHitDamageIntoBaseAttackDamage = true;
                companion.doHurtTarget(husk);
            } finally {
                hits.stop();
                CompanionCombat.install(previous);
            }
            List<Float> amounts = hits.on(husk);
            helper.assertValueEqual(amounts.size(), 3, "delivered hits on the husk");
            helper.assertTrue(Math.abs(amounts.get(0) - weaponDamage) < TOLERANCE,
                    "a delivered hit deals the weapon's full damage of " + weaponDamage + ", but it dealt " + amounts.get(0));
            helper.assertTrue(Math.abs(amounts.get(1) - weaponDamage * 0.5F) < TOLERANCE,
                    "a delivered hit with a multiplier of one half deals " + weaponDamage * 0.5F + ", but it dealt " + amounts.get(1));
            helper.assertTrue(Math.abs(amounts.get(2) - bareDamage) < TOLERANCE,
                    "an integration that writes its hit damage into the base attack damage is read from the base of " + bareDamage + ", but the hit dealt " + amounts.get(2));
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void theShieldGuardOnlyFollowsACombatIntegrationThatGuardsWithShields(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = companionAt(helper, null, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        companion.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        Mob zombie = standing(helper, EntityType.ZOMBIE, CENTRE, CENTRE + 2.0D);
        zombie.setTarget(companion);
        CompanionShieldGuardGoal guard = new CompanionShieldGuardGoal(companion);
        StandInDelivery standIn = new StandInDelivery();
        standIn.present = true;
        CombatIntegration previous = CompanionCombat.integration();
        try {
            CompanionCombat.install(standIn);
            guard.canUse();
            helper.assertFalse(companion.isGuardingWithShield(),
                    "a combat integration that is present but does not guard with shields leaves the shield lowered");
            standIn.guardsWithShield = true;
            guard.canUse();
            helper.assertTrue(companion.isGuardingWithShield(), "a combat integration that guards with shields raises it against a close attacker");
            standIn.guardsWithShield = false;
            guard.canUse();
            helper.assertFalse(companion.isGuardingWithShield(), "the shield comes down again once the integration stops guarding with shields");
        } finally {
            companion.lowerShield();
            CompanionCombat.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void betterCombatWeaponsCountAsMeleeWeaponsAndItsTwoHandedOnesStowTheShield(GameTestHelper helper) {
        if (!betterCombatIsActive()) {
            helper.succeed();
            return;
        }
        ItemStack ironSword = new ItemStack(Items.IRON_SWORD);
        ItemStack twoHandedSword = BetterCombatGameTestSupport.withPreset(Items.IRON_SWORD, BetterCombatGameTestSupport.TWO_HANDED_SWORD_PRESET);
        helper.assertTrue(CompanionEntity.isMeleeWeapon(new ItemStack(Items.TRIDENT)), "the trident counts as a melee weapon through Better Combat's attacks");
        helper.assertTrue(CompanionEntity.isMeleeWeapon(new ItemStack(Items.MACE)), "the mace counts as a melee weapon through Better Combat's attacks");
        helper.assertTrue(CompanionEntity.isMeleeWeapon(twoHandedSword), "a sword carrying a Better Combat weapon preset counts as a melee weapon");
        helper.assertTrue(CompanionWeapons.occupiesBothHands(twoHandedSword), "a weapon Better Combat calls two-handed takes both hands");
        helper.assertFalse(CompanionWeapons.occupiesBothHands(ironSword), "a plain sword stays one-handed");
        helper.assertFalse(CompanionWeapons.occupiesBothHands(new ItemStack(Items.MACE)), "Better Combat's mace is one-handed");
        for (Item notAWeapon : List.of(Items.STICK, Items.FISHING_ROD, Items.BLAZE_ROD, Items.SHIELD, Items.BOW, Items.CROSSBOW)) {
            helper.assertFalse(CompanionEntity.isMeleeWeapon(new ItemStack(notAWeapon)), notAWeapon + " is not a melee weapon under Better Combat");
            helper.assertFalse(CompanionWeapons.occupiesBothHands(new ItemStack(notAWeapon)), notAWeapon + " never takes both hands");
        }
        ItemStack presetOnAStick = BetterCombatGameTestSupport.withPreset(Items.STICK, BetterCombatGameTestSupport.TWO_HANDED_SWORD_PRESET);
        helper.assertFalse(CompanionEntity.isMeleeWeapon(presetOnAStick), "a weapon preset on an item with no attack damage does not make it a weapon");
        helper.assertFalse(CompanionWeapons.occupiesBothHands(presetOnAStick), "an item with no attack damage never takes both hands");
        helper.assertTrue(CompanionEntity.isRangedWeapon(new ItemStack(Items.BOW)), "the bow stays the ranged weapon");

        CompanionEntity companion = companionAt(helper, null, CENTRE, CENTRE, ItemStack.EMPTY);
        companion.getInventory().setItem(9, new ItemStack(Items.SHIELD));
        companion.setItemSlot(EquipmentSlot.MAINHAND, twoHandedSword);
        helper.assertTrue(companion.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty(), "the off hand stays empty behind a two-handed Better Combat weapon");
        companion.setItemSlot(EquipmentSlot.MAINHAND, ironSword);
        helper.assertTrue(companion.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SHIELD), "a one-handed sword brings the shield back out");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBetterCombatWeaponReachesAsFarAsItsRangeSays(GameTestHelper helper) {
        if (!betterCombatIsActive()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = companionAt(helper, null, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        Mob husk = standing(helper, EntityType.HUSK, CENTRE, CENTRE + 3.6D);
        double swordReach = CompanionCombat.integration().meleeReach(companion);
        helper.assertTrue(swordReach > 0.0D, "a sword has a Better Combat reach, but it was " + swordReach);
        helper.assertFalse(companion.isWithinMeleeAttackRange(husk), "a husk 3.6 blocks away is beyond the sword's reach of " + swordReach);

        companion.setItemSlot(EquipmentSlot.MAINHAND, BetterCombatGameTestSupport.withPreset(Items.IRON_SWORD, BetterCombatGameTestSupport.SPEAR_PRESET));
        double spearReach = CompanionCombat.integration().meleeReach(companion);
        helper.assertTrue(Math.abs(spearReach - swordReach - 1.0D) < TOLERANCE, "a spear reaches one block further than the sword's " + swordReach + ", but it reaches " + spearReach);
        helper.assertTrue(companion.isWithinMeleeAttackRange(husk), "a husk 3.6 blocks away is inside the spear's reach of " + spearReach);

        companion.setItemSlot(EquipmentSlot.MAINHAND, BetterCombatGameTestSupport.withPreset(Items.IRON_SWORD, BetterCombatGameTestSupport.DAGGER_PRESET));
        double daggerReach = CompanionCombat.integration().meleeReach(companion);
        helper.assertTrue(Math.abs(swordReach - daggerReach - 0.5D) < TOLERANCE, "a dagger reaches half a block less than the sword's " + swordReach + ", but it reaches " + daggerReach);

        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
        helper.assertValueEqual(CompanionCombat.integration().meleeReach(companion), 0.0D, "reach reported for an item Better Combat gives no attacks");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBetterCombatSwingLandsAfterItsWindUpAndAnnouncesItsAnimation(GameTestHelper helper) {
        if (!betterCombatIsActive()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        ItemStack ironSword = new ItemStack(Items.IRON_SWORD);
        CompanionEntity companion = companionAt(helper, null, CENTRE, CENTRE, ironSword);
        Mob husk = standing(helper, EntityType.HUSK, CENTRE, CENTRE + 1.5D);
        List<CompanionWeaponSwingPayload> announced = new ArrayList<>();
        Runnable stopListening = CompanionWeaponSwings.listen(payload -> {
            if (payload.entityId() == companion.getId()) {
                announced.add(payload);
            }
        });
        HitRecord hits = new HitRecord(companion);
        long[] swingStartedAt = {0L};
        boolean[] started = {false, false, false, false};
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            swingStartedAt[0] = helper.getLevel().getGameTime();
            started[0] = companion.doHurtTarget(husk);
            started[1] = hits.on(husk).isEmpty();
            started[2] = CompanionCombat.integration().isWindingUp(companion);
            started[3] = companion.doHurtTarget(husk);
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + 20, () -> {
            hits.stop();
            stopListening.run();
            helper.assertTrue(started[0], "the swing is accepted");
            helper.assertTrue(started[1], "nothing lands when the swing starts");
            helper.assertTrue(started[2], "the companion winds up once the swing has started");
            helper.assertFalse(started[3], "a second swing cannot start during the wind-up");
            helper.assertValueEqual(announced.size(), 1, "swings announced to watching players");
            CompanionWeaponSwingPayload swing = announced.get(0);
            helper.assertValueEqual(swing.animationId(), BetterCombatGameTestSupport.attackAnimationsOf(ironSword).get(0), "animation announced for the first swing");
            helper.assertTrue(swing.windUpTicks() >= 2, "an iron sword winds up for more than a tick at Better Combat's default settings, but it took " + swing.windUpTicks());
            helper.assertTrue(swing.swingTicks() > swing.windUpTicks(), "the whole swing of " + swing.swingTicks() + " ticks outlasts its wind-up of " + swing.windUpTicks());
            helper.assertValueEqual(hits.on(husk).size(), 1, "hits landed by one swing");
            helper.assertValueEqual(hits.timesOn(husk).get(0) - swingStartedAt[0], (long) swing.windUpTicks(), "ticks between the swing's start and its hit");
            float expectedDamage = (float) (companion.getAttributeValue(Attributes.ATTACK_DAMAGE) * BetterCombatGameTestSupport.damageMultiplierOf(ironSword, 0));
            helper.assertTrue(Math.abs(hits.on(husk).get(0) - expectedDamage) < TOLERANCE,
                    "the hit deals the weapon's damage times the attack's multiplier, " + expectedDamage + ", but it dealt " + hits.on(husk).get(0));
            helper.assertFalse(CompanionCombat.integration().isWindingUp(companion), "the wind-up is over once the hit has landed");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(companion), 1, "swings counted for the companion");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void betterCombatSwingsWalkThroughTheWeaponsComboAndStartOverAfterAPause(GameTestHelper helper) {
        if (!betterCombatIsActive()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        ItemStack ironSword = new ItemStack(Items.IRON_SWORD);
        CompanionEntity companion = companionAt(helper, null, CENTRE, CENTRE, ironSword);
        Mob husk = standing(helper, EntityType.HUSK, CENTRE, CENTRE + 1.5D);
        List<String> announced = new ArrayList<>();
        Runnable stopListening = CompanionWeaponSwings.listen(payload -> {
            if (payload.entityId() == companion.getId()) {
                announced.add(payload.animationId());
            }
        });
        int swingsInARow = 4;
        for (int swing = 0; swing < swingsInARow; swing++) {
            helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + (long) swing * TICKS_BETWEEN_SWINGS, () -> companion.doHurtTarget(husk));
        }
        long afterThePause = TICKS_UNTIL_EQUIPMENT_COUNTS + (long) (swingsInARow - 1) * TICKS_BETWEEN_SWINGS + TICKS_THAT_END_A_COMBO;
        helper.runAfterDelay(afterThePause, () -> companion.doHurtTarget(husk));
        helper.runAfterDelay(afterThePause + 2, () -> {
            stopListening.run();
            List<String> combo = BetterCombatGameTestSupport.attackAnimationsOf(ironSword);
            helper.assertValueEqual(combo.size(), 3, "test setup: attacks in the iron sword's combo");
            helper.assertValueEqual(announced, List.of(combo.get(0), combo.get(1), combo.get(2), combo.get(0), combo.get(0)),
                    "four swings in a row walk the combo and wrap around, and a swing after a long pause starts the combo over");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aWideBetterCombatSwingStrikesEveryEnemyInItsArcAndNothingElse(GameTestHelper helper) {
        if (!betterCombatIsActive()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        ServerPlayer owner = mockPlayer(helper);
        CompanionEntity companion = companionAt(helper, owner.getUUID(), CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        Mob aimedHusk = standing(helper, EntityType.HUSK, CENTRE + 2.0D, CENTRE);
        Mob huskInTheArc = standing(helper, EntityType.HUSK, CENTRE + 1.8D, CENTRE + 1.3D);
        Mob huskBehind = standing(helper, EntityType.HUSK, CENTRE - 2.0D, CENTRE);
        Mob huskOutOfReach = standing(helper, EntityType.HUSK, CENTRE + 3.6D, CENTRE + 1.5D);
        Mob calmWolf = standing(helper, EntityType.WOLF, CENTRE + 1.0D, CENTRE - 1.6D);
        CompanionEntity partyMember = companionAt(helper, owner.getUUID(), CENTRE + 1.8D, CENTRE - 1.3D, ItemStack.EMPTY);
        HitRecord hits = new HitRecord(companion);
        int swings = 3;
        for (int swing = 0; swing < swings; swing++) {
            helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + (long) swing * TICKS_BETWEEN_SWINGS, () -> companion.doHurtTarget(aimedHusk));
        }
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + (long) swings * TICKS_BETWEEN_SWINGS, () -> {
            hits.stop();
            helper.assertValueEqual(hits.on(aimedHusk).size(), 3, "hits on the aimed husk from two slashes and a stab");
            helper.assertValueEqual(hits.on(huskInTheArc).size(), 2, "hits on the husk beside it, which both sideways slashes cover and the stab does not");
            helper.assertValueEqual(hits.on(huskBehind).size(), 0, "hits on the husk behind the companion");
            helper.assertValueEqual(hits.on(huskOutOfReach).size(), 0, "hits on the husk that stands inside the arc but beyond the sword's reach");
            helper.assertValueEqual(hits.on(calmWolf).size(), 0, "hits on the calm wolf inside the arc");
            helper.assertValueEqual(hits.on(partyMember).size(), 0, "hits on the party member inside the arc");
            float sharedSlash = hits.on(aimedHusk).get(0);
            float loneStab = hits.on(aimedHusk).get(2);
            helper.assertTrue(Math.abs(hits.on(huskInTheArc).get(0) - sharedSlash) < TOLERANCE,
                    "both husks caught by one slash take the same damage, but they took " + sharedSlash + " and " + hits.on(huskInTheArc).get(0));
            if (BetterCombatGameTestSupport.crowdedSwingsAreWeakened()) {
                helper.assertTrue(sharedSlash < loneStab, "a slash shared between two targets deals less than a stab at one, but they dealt " + sharedSlash + " and " + loneStab);
            } else {
                helper.assertTrue(Math.abs(sharedSlash - loneStab) < TOLERANCE, "with crowd weakening off every hit deals the same, but they dealt " + sharedSlash + " and " + loneStab);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aPlayersWideBetterCombatSwingSparesACompanionWhoseOwnerIsAway(GameTestHelper helper) {
        if (!betterCombatIsActive()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        ServerPlayer attacker = mockPlayer(helper);
        CompanionEntity ownerAway = companionAt(helper, UUID.randomUUID(), CENTRE, CENTRE, ItemStack.EMPTY);
        CompanionEntity ownerless = companionAt(helper, null, CENTRE + 2.0D, CENTRE, ItemStack.EMPTY);
        Mob husk = standing(helper, EntityType.HUSK, CENTRE - 2.0D, CENTRE);
        helper.assertTrue(ownerAway.getOwner() == null, "test setup: the companion's owner must be away");
        helper.assertTrue(BetterCombatGameTestSupport.aPlayersWideSwingMayCatch(attacker, husk), "test setup: a player's wide swing still catches a monster");
        helper.assertFalse(BetterCombatGameTestSupport.aPlayersWideSwingMayCatch(attacker, ownerAway),
                "a player's wide swing must not catch a companion whose owner is away");
        helper.assertFalse(BetterCombatGameTestSupport.aPlayersWideSwingMayCatch(attacker, ownerless), "a player's wide swing must not catch a companion nobody owns");
        helper.assertTrue(BetterCombatGameTestSupport.aPlayersAimedHitMayLandOn(attacker, ownerAway),
                "a hit aimed straight at the companion still lands at Better Combat's default settings");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "betterCombatBodyParts", timeoutTicks = 200)
    public static void aBetterCombatSwingTreatsACreatureMadeOfBodyPartsByThePartInReach(GameTestHelper helper) {
        if (!betterCombatIsActive()) {
            helper.succeed();
            return;
        }
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 10);
        CompanionEntity companion = scene.swordCompanion(owner, 10, 10, CombatStance.PASSIVE);
        companion.setNoAi(true);
        EnderDragon dragon = scene.dragonStandingStill(14, 10);
        Mob husk = scene.standingStill(EntityType.HUSK, 12, 10);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0D);
        husk.setHealth(400.0F);
        float[] dragonHealth = new float[2];
        float[] huskHealth = new float[1];

        helper.runAfterDelay(TICKS_FOR_A_DRAGON_SCENE_TO_SETTLE, () -> {
            helper.assertTrue(companion.getBoundingBox().intersects(dragon.getBoundingBox()), "test setup: the companion stands inside the dragon's own 16 block box");
            helper.assertFalse(companion.isWithinMeleeAttackRange(dragon), "test setup: no body part of the dragon is in reach");
            dragonHealth[0] = dragon.getHealth();
            huskHealth[0] = husk.getHealth();
            helper.assertTrue(companion.doHurtTarget(husk), "the wide swing at the husk is accepted");
        });
        helper.runAfterDelay(TICKS_FOR_A_DRAGON_SCENE_TO_SETTLE + TICKS_BETWEEN_SWINGS, () -> {
            helper.assertTrue(husk.getHealth() < huskHealth[0], "test setup: the wide swing landed on the husk");
            helper.assertValueEqual(dragon.getHealth(), dragonHealth[0],
                    "health of a dragon whose body parts are all out of reach after a wide swing made inside its box");
            scene.hold(dragon.head, 12, DRAGON_HEAD_HEIGHT_ABOVE_THE_FLOOR, 9);
            helper.assertTrue(companion.isWithinMeleeAttackRange(dragon), "test setup: the dragon's head is now in reach");
            huskHealth[0] = husk.getHealth();
            helper.assertTrue(companion.doHurtTarget(husk), "the second wide swing at the husk is accepted");
        });
        helper.runAfterDelay(TICKS_FOR_A_DRAGON_SCENE_TO_SETTLE + 2L * TICKS_BETWEEN_SWINGS, () -> {
            helper.assertTrue(husk.getHealth() < huskHealth[0], "test setup: the second wide swing landed on the husk");
            helper.assertTrue(dragon.getHealth() < dragonHealth[0], "a wide swing catches the dragon through the head that stands inside its arc");
            helper.assertTrue(dragon.getKillCredit() == owner, "the caught dragon's damage is credited to the companion's owner, but the credit is " + dragon.getKillCredit());
            scene.hold(dragon.head, 12, DRAGON_HEAD_HEIGHT_ABOVE_THE_FLOOR, 11);
            husk.discard();
            dragonHealth[1] = dragon.getHealth();
            helper.assertTrue(companion.doHurtTarget(dragon), "the swing aimed at the dragon is accepted");
            helper.assertValueEqual(dragon.getHealth(), dragonHealth[1], "health of the dragon when the swing aimed at it has only started");
        });
        helper.runAfterDelay(TICKS_FOR_A_DRAGON_SCENE_TO_SETTLE + 3L * TICKS_BETWEEN_SWINGS, () -> scene.finish(() ->
                helper.assertTrue(dragon.getHealth() < dragonHealth[1], "the swing aimed at the dragon lands on its head after the wind-up")));
    }
}
