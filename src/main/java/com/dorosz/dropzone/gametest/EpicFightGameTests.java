package com.dorosz.dropzone.gametest;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.CompanionMeleeAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionRangedAttackGoal;
import com.dorosz.dropzone.compat.CompanionBodyAnimation;
import com.dorosz.dropzone.compat.KnownModIds;
import com.dorosz.dropzone.compat.epicfight.CompanionStamina;
import com.dorosz.dropzone.compat.epicfight.DefenceRules;
import com.dorosz.dropzone.compat.epicfight.PassiveRules;
import com.dorosz.dropzone.compat.epicfight.SpecialMoveRules;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionPassive;
import com.dorosz.dropzone.entity.CompanionWeapons;
import com.dorosz.dropzone.entity.DodgeStyle;
import com.dorosz.dropzone.entity.GuardStyle;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.StaminaStrip;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class EpicFightGameTests {
    private EpicFightGameTests() {}

    private static final int FLOOR_SIZE = 16;
    private static final double CENTRE = 8.5D;
    private static final int TICKS_UNTIL_EQUIPMENT_COUNTS = 5;
    private static final int TICKS_UNTIL_A_STAGGER_SHOWS = 2;
    private static final float HEALTH_OF_A_TRAINING_TARGET = 400.0F;
    private static final int TICKS_AN_ATTACK_MOVE_IS_GIVEN = 30;
    private static final int FEWEST_TICKS_BEFORE_A_WEAPON_COMES_ROUND = 4;
    private static final float TOLERANCE = 0.01F;
    private static final double BLOCKS_INSIDE_A_SWORD_MOVES_START = 1.9D;
    private static final double BLOCKS_BEYOND_A_SWORD_MOVES_START = 2.6D;
    private static final double BLOCKS_A_PLAIN_BLOW_REACHES_ALONG_AN_AXIS = 1.45D;
    private static final float DEGREES_OFF_THAT_STILL_COUNT_AS_FACING = 45.0F;
    private static final float HEALTH_OF_A_WOUNDED_COMPANION = 2.0F;
    private static final String EPIC_FIGHT_NAMESPACE = "epicfight";
    private static final int TICKS_BETWEEN_BLOWS_OF_A_LONG_EXCHANGE = 30;
    private static final int MOST_BLOWS_FIVE_LANDED_HITS_TAKE = 8;
    private static final int TICKS_A_SPECIAL_MOVE_IS_GIVEN = 60;
    private static final float SHARE_OF_TWICE_THE_DAMAGE_A_DOUBLED_HIT_MUST_REACH = 0.95F;
    private static final float LEAST_MULTIPLE_OF_AN_ORDINARY_BLOW_SWEEPING_EDGE_TAKES = 1.7F;
    private static final double REACH_OF_THE_GUILLOTINE = 2.0D;
    private static final double REACH_OF_BATTOJUTSU = 3.0D;
    private static final double REACH_OF_A_SPINNING_GREATSWORD = 2.0D;
    private static final double BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE = 1.5D;
    private static final double BLOCKS_A_WALKING_HUSK_STARTS_FROM = 8.5D;
    private static final double BLOCKS_OUT_OF_A_DAGGERS_REACH = 6.0D;
    private static final int TICKS_UNTIL_A_DAGGER_HAS_STABBED = 8;
    private static final int TICKS_UNTIL_A_DAGGER_TEARS = 16;
    private static final int TICKS_UNTIL_A_TACHI_MAY_GO_ON = 12;
    private static final int TICKS_UNTIL_THE_NEXT_SPECIAL_MOVE_IS_EARNED = (int) SpecialMoveRules.TICKS_BETWEEN_SPECIAL_MOVES + 20;
    private static final float LEAST_MULTIPLE_OF_AN_ORDINARY_BLOW_RUSHING_TEMPO_TAKES = 1.5F;
    private static final double SLACK_IN_BLOCKS_FOR_ONE_TICK_OF_WALKING = 0.3D;
    private static final int TICKS_OF_CHARGE_BEFORE_THE_COMPANION_IS_HIT = 3;
    private static final int TICKS_OF_SLACK_AROUND_THE_END_OF_A_CHARGE = 1;
    private static final double BLOCKS_BETWEEN_COMPANIONS_IN_A_ROW = 1.3D;
    private static final double BLOCKS_AHEAD_A_PAIR_OF_HUSKS_STANDS = 1.6D;
    private static final double BLOCKS_EITHER_SIDE_A_PAIR_OF_HUSKS_STANDS = 0.5D;
    private static final double FAR_CORNER_NEAR = 2.5D;
    private static final double FAR_CORNER_FAR = 14.5D;
    private static final double Z_WITH_ROOM_BEHIND = 6.5D;
    private static final double BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM = 4.0D;
    private static final int TICKS_A_DODGE_IS_WATCHED = 15;
    private static final int TICKS_AFTER_A_DODGE_WITHOUT_A_REFILL = 25;
    private static final int TICKS_A_BLOCKED_BLOW_IS_WATCHED = 5;
    private static final double LEAST_BLOCKS_A_STEP_CARRIES = 1.0D;
    private static final double LEAST_BLOCKS_A_ROLL_CARRIES = 2.5D;
    private static final double LEAST_BLOCKS_A_BLOCKED_BLOW_PUSHES = 0.05D;
    private static final float MOST_STAMINA_ONE_BLOCKED_HUSK_BLOW_COSTS = 1.5F;
    private static final double X_WITH_A_WALL_ON_THE_LEFT = 6.5D;
    private static final double X_WITH_A_WALL_ON_THE_RIGHT = 10.5D;
    private static final double Z_BESIDE_THE_WALL = 5.5D;
    private static final double X_OF_THE_FIRST_OF_FOUR_LANES = 2.5D;
    private static final double BLOCKS_BETWEEN_FOUR_LANES = 4.0D;
    private static final double X_OF_THE_FIRST_OF_EIGHT_LANES = 1.5D;
    private static final double BLOCKS_BETWEEN_EIGHT_LANES = 1.8D;
    private static final double X_OF_THE_LEFT_LANE = 4.5D;
    private static final double X_OF_THE_RIGHT_LANE = 12.5D;
    private static final float STAMINA_TOO_LOW_FOR_A_HEAVY_BLOW = 3.0F;
    private static final float STAMINA_TOO_LOW_FOR_A_PLAIN_BLOCK = 0.1F;
    private static final int FEWEST_TICKS_A_RAISED_SHIELD_STAYS_UP = 4;
    private static final float DAMAGE_OF_A_BLOW_AT_A_RAISED_GUARD = 4.0F;
    private static final double IMPACT_OF_A_HEAVY_BLOW = 10.0D;
    private static final double HEIGHT_AN_ARROW_IS_SHOT_FROM = 1.2D;
    private static final double BLOCKS_AN_ARROW_IS_SHOT_FROM = 9.0D;
    private static final float BLOCKS_AN_ARROW_FLIES_EACH_TICK = 2.0F;
    private static final int TICKS_AN_ARROW_IS_GIVEN = 30;
    private static final float SHARE_OF_A_PLAIN_BLOCK_A_PARRY_COSTS = 1.0F / 6.0F;
    private static final float SHARE_OF_A_PLAIN_BLOCK_AN_IMPACT_GUARD_BLOCK_COSTS = 1.0F / 3.0F;
    private static final float STAMINA_TOLERANCE = 0.02F;
    private static final float DAMAGE_TOLERANCE = 0.05F;
    private static final double BLOCKS_A_SWELLING_CREEPER_STANDS_AWAY = 4.0D;
    private static final double BLOCKS_AN_ARROW_AT_AN_ATTACKING_COMPANION_IS_SHOT_FROM = 6.0D;
    private static final double BLOCKS_BETWEEN_PASSIVE_LANES = 3.5D;
    private static final int PASSIVE_LANES_IN_A_ROW = 4;
    private static final int TICKS_UNTIL_A_PASSIVE_COUNTS = 5;
    private static final float DAMAGE_OF_A_TEST_BLOW = 4.0F;
    private static final float DAMAGE_OF_A_MEASURED_HIT = 10.0F;
    private static final float HEALTH_OF_A_HUSK_ONE_HIT_DEFEATS = 3.0F;
    private static final float STAMINA_TOO_LOW_FOR_A_STEP = 1.0F;
    private static final float CHARGE_SWEEPING_EDGE_NEEDS = 24.0F;
    private static final int TICKS_A_REFILL_IS_WATCHED = 3;
    private static final int TICKS_UNTIL_THE_BODY_HAS_PUBLISHED_ITS_STAMINA = 5;
    private static final int TICKS_UNTIL_SPENT_STAMINA_IS_PUBLISHED = 2;
    private static final float STAMINA_SPENT_TO_BE_SHOWN = 6.0F;
    private static final int PERCENT_SHOWN_AFTER_SPENDING_SIX_OF_FIFTEEN = 60;

    private static boolean epicFightIsActive() {
        return Dropzone.integrations().isActive(KnownModIds.EPIC_FIGHT);
    }

    private static boolean epicFightDrivesTheFighting() {
        return epicFightIsActive() && CompanionCombat.integration().animatedAttacksAvailable() && !ModList.get().isLoaded(KnownModIds.HACKERS_N_SLASHERS);
    }

    private static void layFloor(GameTestHelper helper) {
        for (int x = 0; x <= FLOOR_SIZE; x++) {
            for (int z = 0; z <= FLOOR_SIZE; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
            }
        }
    }

    private static void placeAt(GameTestHelper helper, Entity entity, double x, double z) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
        entity.setPos(origin.getX() + x, origin.getY(), origin.getZ() + z);
    }

    private static CompanionEntity companionWithItsOwnMind(GameTestHelper helper, double x, double z) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion entity creation failed");
        companion.setUUID(UUID.randomUUID());
        placeAt(helper, companion, x, z);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static <T extends Mob> T withItsOwnMind(GameTestHelper helper, EntityType<T> type, double x, double z) {
        T mob = type.create(helper.getLevel());
        helper.assertTrue(mob != null, type + " creation failed");
        mob.setPersistenceRequired();
        placeAt(helper, mob, x, z);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static CompanionEntity armedAndStandingStill(GameTestHelper helper, double x, double z, ItemStack weapon) {
        CompanionEntity companion = companionWithItsOwnMind(helper, x, z);
        companion.setNoAi(true);
        companion.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        return companion;
    }

    private static <T extends Mob> T trainingTarget(GameTestHelper helper, EntityType<T> type, double x, double z) {
        T mob = withItsOwnMind(helper, type, x, z);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH_OF_A_TRAINING_TARGET);
        mob.setHealth(HEALTH_OF_A_TRAINING_TARGET);
        return mob;
    }

    private static float degreesOffFacing(Mob mob, Entity other) {
        float yawTowards = (float) (Mth.atan2(other.getZ() - mob.getZ(), other.getX() - mob.getX()) * (180.0D / Math.PI)) - 90.0F;
        return Math.abs(Mth.wrapDegrees(mob.getYRot() - yawTowards));
    }

    private static boolean hasGoalOfKind(Mob mob, Class<? extends Goal> kind) {
        for (WrappedGoal wrapped : mob.goalSelector.getAvailableGoals()) {
            if (kind.isInstance(wrapped.getGoal())) {
                return true;
            }
        }
        return false;
    }

    private static ItemStack epicFightWeapon(GameTestHelper helper, String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(EPIC_FIGHT_NAMESPACE, path));
        helper.assertTrue(item != Items.AIR, "Epic Fight no longer has the item " + path);
        return new ItemStack(item);
    }

    @GameTest(template = "empty")
    public static void aCompanionGetsTheEpicFightBodyAndKeepsItsOwnFightingGoals(GameTestHelper helper) {
        if (!epicFightIsActive()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = companionWithItsOwnMind(helper, CENTRE, CENTRE);
        Mob husk = withItsOwnMind(helper, EntityType.HUSK, CENTRE + 6.0D, CENTRE + 6.0D);

        helper.assertTrue(EpicFightGameTestSupport.hasTheCompanionBody(companion), "a companion that joins the world has the companion's Epic Fight body");
        helper.assertTrue(CompanionBodyAnimation.isTakenOver(), "the companion's whole-body animation is marked as taken over");
        helper.assertTrue(EpicFightGameTestSupport.hasAnEpicFightBody(husk), "a husk has an Epic Fight body of its own");
        helper.assertFalse(hasGoalOfKind(husk, ZombieAttackGoal.class), "Epic Fight removes a husk's own melee goal, which is what the companion must be spared");
        helper.assertTrue(EpicFightGameTestSupport.hasAnEpicFightAttackGoal(husk), "Epic Fight gives the husk its own attack goals");
        husk.discard();

        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            helper.assertTrue(hasGoalOfKind(companion, CompanionMeleeAttackGoal.class), "the companion's own melee goal survives joining the world and a change of weapon");
            helper.assertTrue(hasGoalOfKind(companion, CompanionRangedAttackGoal.class), "the companion's own bow goal survives joining the world and a change of weapon");
            helper.assertFalse(EpicFightGameTestSupport.hasAnEpicFightAttackGoal(companion), "Epic Fight adds none of its own attack goals to a companion");
            companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
                helper.assertTrue(hasGoalOfKind(companion, CompanionMeleeAttackGoal.class), "the melee goal survives a change to a bow");
                helper.assertFalse(EpicFightGameTestSupport.hasAnEpicFightAttackGoal(companion), "Epic Fight adds no attack goal for a bow either");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void epicFightWeaponsAreMeleeWeaponsAndOnlyTheTwoHandedOnesNeedBothHands(GameTestHelper helper) {
        if (!epicFightIsActive()) {
            helper.succeed();
            return;
        }
        for (String path : new String[] {"iron_greatsword", "iron_tachi", "uchigatana"}) {
            ItemStack weapon = epicFightWeapon(helper, path);
            helper.assertTrue(CompanionWeapons.isMeleeWeapon(weapon), path + " is a melee weapon to a companion");
            helper.assertTrue(CompanionWeapons.occupiesBothHands(weapon), path + " has no one-handed moves, so it needs both hands");
        }
        boolean onlyEpicFightJudgesHands = !Dropzone.integrations().isActive(KnownModIds.BETTER_COMBAT)
                && !Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS);
        for (String path : new String[] {"iron_spear", "iron_longsword", "iron_dagger"}) {
            ItemStack weapon = epicFightWeapon(helper, path);
            helper.assertTrue(CompanionWeapons.isMeleeWeapon(weapon), path + " is a melee weapon to a companion");
            helper.assertFalse(EpicFightGameTestSupport.needsBothHandsByEpicFightsRule(weapon), path + " has one-handed Epic Fight moves");
            if (onlyEpicFightJudgesHands) {
                helper.assertFalse(CompanionWeapons.occupiesBothHands(weapon), path + " has one-handed moves, so a shield may stay beside it");
            }
        }
        helper.assertTrue(CompanionWeapons.isMeleeWeapon(new ItemStack(Items.IRON_SWORD)), "an iron sword stays a melee weapon");
        helper.assertFalse(CompanionWeapons.occupiesBothHands(new ItemStack(Items.IRON_SWORD)), "an iron sword leaves the off hand free");
        helper.assertFalse(CompanionWeapons.isMeleeWeapon(new ItemStack(Items.SHIELD)), "a shield is not a melee weapon");
        helper.assertFalse(CompanionWeapons.isMeleeWeapon(new ItemStack(Items.BOW)), "a bow is not a melee weapon");
        helper.assertFalse(CompanionWeapons.isMeleeWeapon(new ItemStack(Items.CROSSBOW)), "a crossbow is not a melee weapon");
        for (Item vanillaWeapon : new Item[] {Items.MACE, Items.TRIDENT}) {
            ItemStack weapon = new ItemStack(vanillaWeapon);
            helper.assertTrue(CompanionWeapons.isMeleeWeapon(weapon), vanillaWeapon + " has Epic Fight moves, so it is a melee weapon to a companion");
            helper.assertFalse(EpicFightGameTestSupport.needsBothHandsByEpicFightsRule(weapon), vanillaWeapon + " has one-handed Epic Fight moves");
            if (onlyEpicFightJudgesHands) {
                helper.assertFalse(CompanionWeapons.occupiesBothHands(weapon), vanillaWeapon + " has one-handed moves, so a shield may stay beside it");
            }
        }
        helper.assertFalse(CompanionWeapons.isMeleeWeapon(new ItemStack(Items.BREAD)), "bread is not a melee weapon");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anEpicFightStaggerHoldsACompanionBrieflyAndThenLetsItGo(GameTestHelper helper) {
        if (!epicFightIsActive()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = companionWithItsOwnMind(helper, CENTRE, CENTRE);
        helper.runAfterDelay(TICKS_UNTIL_A_STAGGER_SHOWS, () -> {
            helper.assertFalse(EpicFightGameTestSupport.isStaggering(companion), "a companion that was not hit is not staggering");
            helper.assertTrue(EpicFightGameTestSupport.stagger(companion), "Epic Fight has a stagger animation to play on a companion");
            helper.runAfterDelay(TICKS_UNTIL_A_STAGGER_SHOWS, () -> {
                helper.assertTrue(EpicFightGameTestSupport.isStaggering(companion), "the companion staggers right after the stun");
                helper.succeedWhen(() -> {
                    helper.assertFalse(EpicFightGameTestSupport.isStaggering(companion), "the companion is still staggering");
                    helper.assertTrue(companion.isAlive(), "the stagger did not harm the companion");
                    helper.assertTrue(hasGoalOfKind(companion, CompanionMeleeAttackGoal.class), "the companion still has its own melee goal after the stagger");
                });
            });
        });
    }

    @GameTest(template = "empty")
    public static void aBlowAtACreatureThatIsNotTheCompanionsTargetIsAMoveAimedAtThatCreature(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        Mob itsTarget = trainingTarget(helper, EntityType.HUSK, CENTRE, CENTRE + 5.0D);
        Mob biterAtItsSide = trainingTarget(helper, EntityType.HUSK, CENTRE + 1.5D, CENTRE);
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            companion.setTarget(itsTarget);
            helper.assertTrue(degreesOffFacing(companion, biterAtItsSide) > DEGREES_OFF_THAT_STILL_COUNT_AS_FACING,
                    "test setup: the companion starts turned away from the husk at its side");
            helper.assertTrue(companion.doHurtTarget(biterAtItsSide), "the blow at a husk that is not the companion's target is accepted");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(companion), 1, "attack moves started for a blow at something that is not the target");
            helper.assertTrue(hits.on(biterAtItsSide).isEmpty(), "nothing lands when the move starts");
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ATTACK_MOVE_IS_GIVEN, () -> {
            hits.stop();
            helper.assertValueEqual(hits.on(biterAtItsSide).size(), 1, "hits the move landed on the husk it was aimed at");
            helper.assertTrue(hits.on(itsTarget).isEmpty(), "the companion's own target five blocks away is not hit");
            helper.assertTrue(companion.getTarget() == itsTarget, "the companion's target is still its own");
            helper.assertTrue(degreesOffFacing(companion, biterAtItsSide) <= DEGREES_OFF_THAT_STILL_COUNT_AS_FACING,
                    "the move turned the companion towards the husk it was aimed at, but it is " + degreesOffFacing(companion, biterAtItsSide) + " degrees off");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aCompanionBackingAwayStartsAMoveAndARetreatingOrWoundedOneKeepsThePlainBlow(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        ItemStack ironSword = new ItemStack(Items.IRON_SWORD);
        CompanionEntity backingAway = armedAndStandingStill(helper, 3.5D, 3.5D, ironSword.copy());
        Mob chaser = trainingTarget(helper, EntityType.HUSK, 3.5D, 5.0D);
        CompanionEntity retreating = armedAndStandingStill(helper, 10.5D, 3.5D, ironSword.copy());
        Mob pursuer = trainingTarget(helper, EntityType.HUSK, 10.5D, 5.0D);
        CompanionEntity wounded = armedAndStandingStill(helper, 10.5D, 10.5D, ironSword.copy());
        Mob huskBesideTheWounded = trainingTarget(helper, EntityType.HUSK, 10.5D, 12.0D);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            backingAway.setTarget(chaser);
            backingAway.swingFootwork().remember(new Vec3(0.0D, 0.0D, -1.0D), 1.0F, helper.getLevel().getGameTime());
            helper.assertTrue(backingAway.doHurtTarget(chaser), "the blow of a companion backing away from its target is accepted");
            helper.assertValueEqual(chaser.getHealth(), HEALTH_OF_A_TRAINING_TARGET, "health of the chaser when the move of a companion backing away starts");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(backingAway), 1, "attack moves started by a companion backing away");

            retreating.setTarget(pursuer);
            retreating.setEmergencyRetreating(true);
            helper.assertTrue(retreating.doHurtTarget(pursuer), "a retreating companion still strikes its target");
            helper.assertTrue(pursuer.getHealth() < HEALTH_OF_A_TRAINING_TARGET, "the blow of a retreating companion lands at once");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(retreating), 0, "attack moves started by a retreating companion");

            wounded.setTarget(huskBesideTheWounded);
            wounded.setHealth(HEALTH_OF_A_WOUNDED_COMPANION);
            helper.assertTrue(wounded.isBelowRetreatHealth(), "test setup: a companion at " + HEALTH_OF_A_WOUNDED_COMPANION + " health is below its retreat health");
            helper.assertTrue(wounded.doHurtTarget(huskBesideTheWounded), "a wounded companion still strikes its target");
            helper.assertTrue(huskBesideTheWounded.getHealth() < HEALTH_OF_A_TRAINING_TARGET, "the blow of a wounded companion lands at once");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(wounded), 0, "attack moves started by a wounded companion");
            helper.assertValueEqual(CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(wounded), 0.0D,
                    "the distance a wounded companion may start an attack move from");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void anEpicFightMoveStartsAtOnceAndItsHitLandsWhenTheWeaponComesRound(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        Mob husk = trainingTarget(helper, EntityType.HUSK, CENTRE, CENTRE + 1.5D);
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        long[] moveStartedAt = {0L};
        boolean[] atTheStart = new boolean[6];
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            companion.setTarget(husk);
            moveStartedAt[0] = helper.getLevel().getGameTime();
            atTheStart[4] = CompanionCombat.integration().isHeldByItsAnimatedAttack(companion);
            atTheStart[0] = companion.doHurtTarget(husk);
            atTheStart[1] = hits.on(husk).isEmpty();
            atTheStart[2] = CompanionCombat.integration().isWindingUp(companion);
            atTheStart[3] = companion.doHurtTarget(husk);
            atTheStart[5] = CompanionCombat.integration().isHeldByItsAnimatedAttack(companion);
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ATTACK_MOVE_IS_GIVEN, () -> {
            hits.stop();
            helper.assertTrue(atTheStart[0], "the attack move is accepted");
            helper.assertTrue(atTheStart[1], "nothing lands when the move starts");
            helper.assertTrue(atTheStart[2], "the companion winds up once the move has started");
            helper.assertFalse(atTheStart[3], "a second move cannot start while the first is under way");
            helper.assertFalse(atTheStart[4], "no move holds the companion's body before one has started");
            helper.assertTrue(atTheStart[5], "the move holds the companion's body from its start");
            helper.assertFalse(CompanionCombat.integration().isHeldByItsAnimatedAttack(companion), "the move lets the body go once it has recovered");
            helper.assertValueEqual(hits.on(husk).size(), 1, "hits landed by one move");
            long ticksUntilTheHit = hits.timesOn(husk).get(0) - moveStartedAt[0];
            helper.assertTrue(ticksUntilTheHit >= FEWEST_TICKS_BEFORE_A_WEAPON_COMES_ROUND && ticksUntilTheHit < TICKS_AN_ATTACK_MOVE_IS_GIVEN,
                    "the hit lands while the weapon comes round, but it landed " + ticksUntilTheHit + " ticks after the move started");
            float theCompanionsOwnDamage = (float) companion.getAttributeValue(Attributes.ATTACK_DAMAGE);
            helper.assertTrue(Math.abs(hits.on(husk).get(0) - theCompanionsOwnDamage) < TOLERANCE,
                    "the hit is struck with the companion's own damage of " + theCompanionsOwnDamage + ", but it was struck with " + hits.on(husk).get(0));
            helper.assertTrue(husk.getHealth() < HEALTH_OF_A_TRAINING_TARGET, "the hit took health from the husk");
            helper.assertFalse(CompanionCombat.integration().isWindingUp(companion), "the wind-up is over once the hit has landed");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(companion), 1, "attack moves counted for the companion");
            String firstMove = CompanionCombat.integration().describeLastAnimatedAttack(companion);
            helper.assertTrue(firstMove.endsWith("mob_onehand1"), "an iron sword opens with Epic Fight's first one-handed move, but the move was " + firstMove);
            helper.assertTrue(companion.doHurtTarget(husk), "the next move of the series starts once the first has recovered");
            String secondMove = CompanionCombat.integration().describeLastAnimatedAttack(companion);
            helper.assertTrue(secondMove.endsWith("mob_onehand2"), "the series goes on to Epic Fight's second one-handed move, but the move was " + secondMove);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void anAttackMoveStartsFromFurtherThanAPlainBlowReachesAndNothingLandsFromBeyondIt(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity withinTheMovesStart = armedAndStandingStill(helper, 3.5D, 3.5D, new ItemStack(Items.IRON_SWORD));
        Mob huskInFront = trainingTarget(helper, EntityType.HUSK, 3.5D, 3.5D + BLOCKS_INSIDE_A_SWORD_MOVES_START);
        CompanionEntity beyondTheMovesStart = armedAndStandingStill(helper, 10.5D, 3.5D, new ItemStack(Items.IRON_SWORD));
        Mob huskFurtherOff = trainingTarget(helper, EntityType.HUSK, 10.5D, 3.5D + BLOCKS_BEYOND_A_SWORD_MOVES_START);
        CompanionEntity retreating = armedAndStandingStill(helper, 13.5D, 10.5D, new ItemStack(Items.IRON_SWORD));
        CompanionHitRecord hits = new CompanionHitRecord(withinTheMovesStart);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            withinTheMovesStart.setTarget(huskInFront);
            beyondTheMovesStart.setTarget(huskFurtherOff);
            retreating.setEmergencyRetreating(true);
            helper.assertFalse(withinTheMovesStart.isWithinMeleeAttackRange(huskInFront),
                    "test setup: a husk " + BLOCKS_INSIDE_A_SWORD_MOVES_START + " blocks away is beyond a plain blow");
            helper.assertTrue(CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(withinTheMovesStart) >= BLOCKS_INSIDE_A_SWORD_MOVES_START,
                    "a companion may start an attack move from further than a plain blow reaches");
            helper.assertValueEqual(CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(retreating), 0.0D,
                    "the distance a retreating companion may start an attack move from");
            helper.assertTrue(withinTheMovesStart.beginAnAnimatedAttackOrNothing(huskInFront), "an attack move starts at a husk inside the distance Epic Fight gives a sword's moves");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(withinTheMovesStart), 1, "attack moves started from inside that distance");
            helper.assertFalse(beyondTheMovesStart.beginAnAnimatedAttackOrNothing(huskFurtherOff), "no attack is made at a husk beyond the distance Epic Fight gives a sword's moves");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(beyondTheMovesStart), 0, "attack moves started from beyond that distance");
            helper.assertValueEqual(huskFurtherOff.getHealth(), HEALTH_OF_A_TRAINING_TARGET, "health of the husk beyond that distance");
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ATTACK_MOVE_IS_GIVEN, () -> {
            hits.stop();
            helper.assertValueEqual(hits.on(huskInFront).size(), 1, "hits landed by the move that started from further than a plain blow reaches");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionWalkingUpToItsTargetStartsItsMoveBeforeItIsWithinAPlainBlow(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = companionWithItsOwnMind(helper, CENTRE, 3.5D);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        Mob husk = trainingTarget(helper, EntityType.HUSK, CENTRE, 11.5D);
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        double[] blocksAwayWhenTheFirstMoveStarted = {-1.0D};
        companion.setTarget(husk);
        helper.onEachTick(() -> {
            if (blocksAwayWhenTheFirstMoveStarted[0] < 0.0D && CompanionCombat.integration().animatedSwingCount(companion) > 0) {
                blocksAwayWhenTheFirstMoveStarted[0] = companion.distanceTo(husk);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(hits.on(husk).isEmpty(), "the companion has not hit the husk it walked up to");
            hits.stop();
            helper.assertTrue(blocksAwayWhenTheFirstMoveStarted[0] > BLOCKS_A_PLAIN_BLOW_REACHES_ALONG_AN_AXIS,
                    "the first move starts before the husk is within a plain blow, but it started " + blocksAwayWhenTheFirstMoveStarted[0] + " blocks away");
        });
    }

    @GameTest(template = "empty")
    public static void theAttackMoveFollowsTheWeaponInHand(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, CENTRE, CENTRE, epicFightWeapon(helper, "iron_greatsword"));
        Mob husk = trainingTarget(helper, EntityType.HUSK, CENTRE, CENTRE + 1.5D);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            companion.setTarget(husk);
            helper.assertTrue(companion.doHurtTarget(husk), "the attack move is accepted with a greatsword in hand");
            String move = CompanionCombat.integration().describeLastAnimatedAttack(companion);
            helper.assertTrue(move.contains("greatsword"), "a greatsword opens with one of Epic Fight's greatsword moves, but the move was " + move);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void anEpicFightSwingPassesOverBystandersAndStillReachesItsTarget(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        Mob villager = trainingTarget(helper, EntityType.VILLAGER, CENTRE, CENTRE + 0.9D);
        CompanionEntity friend = armedAndStandingStill(helper, CENTRE + 0.7D, CENTRE + 0.9D, ItemStack.EMPTY);
        Mob husk = trainingTarget(helper, EntityType.HUSK, CENTRE, CENTRE + 1.7D);
        float friendsHealth = friend.getHealth();
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            companion.setTarget(husk);
            helper.assertTrue(companion.doHurtTarget(husk), "the attack move is accepted");
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ATTACK_MOVE_IS_GIVEN, () -> {
            hits.stop();
            helper.assertTrue(hits.on(villager).isEmpty(), "a villager standing between the companion and its target is not struck");
            helper.assertValueEqual(villager.getHealth(), HEALTH_OF_A_TRAINING_TARGET, "health of the villager in the weapon's path");
            helper.assertTrue(hits.on(friend).isEmpty(), "another companion standing in the weapon's path is not struck");
            helper.assertValueEqual(friend.getHealth(), friendsHealth, "health of the other companion in the weapon's path");
            helper.assertValueEqual(hits.on(husk).size(), 1, "hits on the target behind the bystanders");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void anEpicFightSwingCatchesAnotherMonsterStandingInItsPath(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        Mob zombieInTheWay = trainingTarget(helper, EntityType.ZOMBIE, CENTRE, CENTRE + 0.9D);
        Mob husk = trainingTarget(helper, EntityType.HUSK, CENTRE, CENTRE + 1.7D);
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            companion.setTarget(husk);
            helper.assertTrue(companion.doHurtTarget(husk), "the attack move is accepted");
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ATTACK_MOVE_IS_GIVEN, () -> {
            hits.stop();
            helper.assertValueEqual(hits.on(zombieInTheWay).size(), 1, "hits on a monster standing between the companion and its target");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void anAimedTargetTooSmallForTheWeaponsArcIsStillStruckAndOneThatSteppedAwayIsNot(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        ItemStack ironSword = new ItemStack(Items.IRON_SWORD);
        CompanionEntity besideASilverfish = armedAndStandingStill(helper, 3.5D, 3.5D, ironSword.copy());
        Mob silverfish = trainingTarget(helper, EntityType.SILVERFISH, 3.5D, 4.6D);
        CompanionEntity besideAnEndermite = armedAndStandingStill(helper, 8.5D, 3.5D, ironSword.copy());
        Mob endermite = trainingTarget(helper, EntityType.ENDERMITE, 8.5D, 4.6D);
        CompanionEntity leftBehind = armedAndStandingStill(helper, 13.5D, 3.5D, ironSword.copy());
        Mob husk = trainingTarget(helper, EntityType.HUSK, 13.5D, 4.9D);
        CompanionHitRecord onTheSilverfish = new CompanionHitRecord(besideASilverfish);
        CompanionHitRecord onTheEndermite = new CompanionHitRecord(besideAnEndermite);
        CompanionHitRecord onTheHusk = new CompanionHitRecord(leftBehind);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            besideASilverfish.setTarget(silverfish);
            besideAnEndermite.setTarget(endermite);
            leftBehind.setTarget(husk);
            helper.assertTrue(besideASilverfish.doHurtTarget(silverfish), "the attack move at a silverfish is accepted");
            helper.assertTrue(besideAnEndermite.doHurtTarget(endermite), "the attack move at an endermite is accepted");
            helper.assertTrue(leftBehind.doHurtTarget(husk), "the attack move at a husk is accepted");
            placeAt(helper, husk, 13.5D, 12.5D);
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ATTACK_MOVE_IS_GIVEN, () -> {
            onTheSilverfish.stop();
            onTheEndermite.stop();
            onTheHusk.stop();
            helper.assertValueEqual(onTheSilverfish.on(silverfish).size(), 1, "hits on a silverfish that stayed within the companion's reach");
            helper.assertValueEqual(onTheEndermite.on(endermite).size(), 1, "hits on an endermite that stayed within the companion's reach");
            helper.assertTrue(onTheHusk.on(husk).isEmpty(), "a husk that was nine blocks away when the weapon came round is not struck");
            helper.succeed();
        });
    }

    private static Mob walkingHusk(GameTestHelper helper, double x, double z, CompanionEntity prey) {
        Mob husk = withItsOwnMind(helper, EntityType.HUSK, x, z);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH_OF_A_TRAINING_TARGET);
        husk.setHealth(HEALTH_OF_A_TRAINING_TARGET);
        husk.targetSelector.removeAllGoals(goal -> true);
        husk.setTarget(prey);
        return husk;
    }

    private static Mob walkingHuskWhoseBlowsDoNoDamage(GameTestHelper helper, double x, double z, CompanionEntity prey) {
        Mob husk = walkingHusk(helper, x, z, prey);
        husk.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0.0D);
        return husk;
    }

    private static void earnASpecialMove(CompanionEntity companion) {
        EpicFightGameTestSupport.creditLandedHits(companion, SpecialMoveRules.LANDED_HITS_THAT_EARN_A_SPECIAL_MOVE);
    }

    private static void askForAMoveAsTheMeleeGoalDoes(CompanionEntity companion, Mob enemy) {
        if (companion.distanceTo(enemy) <= CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(companion)) {
            companion.beginAnAnimatedAttackOrNothing(enemy);
        }
    }

    private static void strikeSoThatItReels(GameTestHelper helper, Mob husk) {
        husk.hurt(helper.getLevel().damageSources().generic(), 1.0F);
        helper.assertTrue(husk.hurtTime > 0, "test setup: the husk reels from the blow it just took");
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aSpecialMoveIsEarnedByFiveLandedHitsAndEightSecondsAndIsSpentWhenUsed(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        Mob husk = trainingTarget(helper, EntityType.HUSK, CENTRE - 0.5D, CENTRE + 1.6D);
        Mob huskBesideIt = trainingTarget(helper, EntityType.HUSK, CENTRE + 0.5D, CENTRE + 1.6D);
        int[] tick = {0};
        int[] blows = {0};
        int[] tickOfTheFirstSpecialMove = {-1};
        boolean[] aBlowWaitedForTheEightSeconds = {false};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                companion.setTarget(husk);
            }
            if (tick[0] < TICKS_UNTIL_EQUIPMENT_COUNTS || (tick[0] - TICKS_UNTIL_EQUIPMENT_COUNTS) % TICKS_BETWEEN_BLOWS_OF_A_LONG_EXCHANGE != 0) {
                return;
            }
            placeAt(helper, husk, CENTRE - 0.5D, CENTRE + 1.6D);
            placeAt(helper, huskBesideIt, CENTRE + 0.5D, CENTRE + 1.6D);
            int hitsLanded = EpicFightGameTestSupport.hitsLandedTowardsTheNextSpecialMove(companion);
            int begunBefore = EpicFightGameTestSupport.specialMovesBegun(companion);
            boolean enoughHits = hitsLanded >= SpecialMoveRules.LANDED_HITS_THAT_EARN_A_SPECIAL_MOVE;
            boolean eightSecondsOn = tickOfTheFirstSpecialMove[0] < 0
                    || tick[0] - tickOfTheFirstSpecialMove[0] >= SpecialMoveRules.TICKS_BETWEEN_SPECIAL_MOVES;
            blows[0]++;
            helper.assertTrue(companion.doHurtTarget(husk), "blow " + blows[0] + " at the husk is accepted");
            int begun = EpicFightGameTestSupport.specialMovesBegun(companion);
            if (!enoughHits || !eightSecondsOn) {
                helper.assertValueEqual(begun, begunBefore, "special moves begun by a blow after " + hitsLanded + " landed hits"
                        + (eightSecondsOn ? "" : " and less than eight seconds after the last special move"));
                helper.assertTrue(begun > 0 || blows[0] <= MOST_BLOWS_FIVE_LANDED_HITS_TAKE,
                        "test setup: " + blows[0] + " blows at two husks landed only " + hitsLanded + " hits");
                aBlowWaitedForTheEightSeconds[0] |= enoughHits;
                return;
            }
            helper.assertValueEqual(begun, begunBefore + 1, "special moves begun by the blow that follows " + hitsLanded
                    + " landed hits, with two husks put back inside the sweep");
            String move = EpicFightGameTestSupport.nameOfTheMoveUnderWay(companion);
            helper.assertTrue(move.contains("sweeping_edge"), "a sword's special move is Sweeping Edge, but the move was " + move);
            helper.assertValueEqual(EpicFightGameTestSupport.hitsLandedTowardsTheNextSpecialMove(companion), 0,
                    "landed hits still counted after the special move was used");
            if (begun == 1) {
                tickOfTheFirstSpecialMove[0] = tick[0];
                earnASpecialMove(companion);
                return;
            }
            helper.assertTrue(aBlowWaitedForTheEightSeconds[0], "a blow with five landed hits waited for the eight seconds to pass");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void anEarnedQuickMoveWaitsForAnEnemyThatWasJustStruckOrTwoEnemiesInsideItsSweep(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        ItemStack ironSword = new ItemStack(Items.IRON_SWORD);
        CompanionEntity facingOneHusk = armedAndStandingStill(helper, 2.5D, 2.5D, ironSword.copy());
        Mob huskOnItsFeet = trainingTarget(helper, EntityType.HUSK, 2.5D, 4.1D);
        CompanionEntity facingAStruckHusk = armedAndStandingStill(helper, 8.5D, 2.5D, ironSword.copy());
        Mob huskJustStruck = trainingTarget(helper, EntityType.HUSK, 8.5D, 4.1D);
        CompanionEntity facingTwoHusks = armedAndStandingStill(helper, 13.5D, 2.5D, ironSword.copy());
        Mob huskOfAPair = trainingTarget(helper, EntityType.HUSK, 13.0D, 4.1D);
        trainingTarget(helper, EntityType.HUSK, 14.0D, 4.1D);
        CompanionEntity withAHuskBehindIt = armedAndStandingStill(helper, 2.5D, 10.5D, ironSword.copy());
        Mob huskInFront = trainingTarget(helper, EntityType.HUSK, 2.5D, 12.1D);
        trainingTarget(helper, EntityType.HUSK, 2.5D, 8.9D);
        CompanionEntity wounded = armedAndStandingStill(helper, 10.5D, 10.5D, ironSword.copy());
        Mob huskBesideTheWounded = trainingTarget(helper, EntityType.HUSK, 10.0D, 12.1D);
        trainingTarget(helper, EntityType.HUSK, 11.0D, 12.1D);
        CompanionEntity facingAHuskThatIsDown = armedAndStandingStill(helper, 14.5D, 10.5D, ironSword.copy());
        Mob huskThatIsDown = trainingTarget(helper, EntityType.HUSK, 14.5D, 12.1D);
        float[] healthOfTheStruckHuskBeforeTheSpecialMove = {0.0F};
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            for (CompanionEntity companion : new CompanionEntity[] {
                    facingOneHusk, facingAStruckHusk, facingTwoHusks, withAHuskBehindIt, wounded, facingAHuskThatIsDown}) {
                earnASpecialMove(companion);
            }

            facingOneHusk.setTarget(huskOnItsFeet);
            helper.assertTrue(facingOneHusk.doHurtTarget(huskOnItsFeet), "the blow at a lone husk on its feet is accepted");
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(facingOneHusk), 0, "special moves begun at a lone husk that was not struck");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(facingOneHusk), 1, "ordinary moves begun at a lone husk that was not struck");

            facingAStruckHusk.setTarget(huskJustStruck);
            strikeSoThatItReels(helper, huskJustStruck);
            healthOfTheStruckHuskBeforeTheSpecialMove[0] = huskJustStruck.getHealth();
            helper.assertTrue(facingAStruckHusk.doHurtTarget(huskJustStruck), "the blow at a husk that was just struck is accepted");
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(facingAStruckHusk), 1, "special moves begun at a husk that was just struck");

            facingTwoHusks.setTarget(huskOfAPair);
            helper.assertTrue(facingTwoHusks.doHurtTarget(huskOfAPair), "the blow at one of two husks is accepted");
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(facingTwoHusks), 1, "special moves begun with two husks inside the sweep");

            withAHuskBehindIt.setTarget(huskInFront);
            helper.assertTrue(withAHuskBehindIt.doHurtTarget(huskInFront), "the blow at the husk in front is accepted");
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(withAHuskBehindIt), 0,
                    "special moves begun with one husk in front and the other behind the companion's back");

            wounded.setHealth(HEALTH_OF_A_WOUNDED_COMPANION);
            wounded.setTarget(huskBesideTheWounded);
            helper.assertTrue(wounded.doHurtTarget(huskBesideTheWounded), "a badly wounded companion still strikes");
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(wounded), 0, "special moves begun by a badly wounded companion");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(wounded), 0, "attack moves begun by a badly wounded companion");

            facingAHuskThatIsDown.setTarget(huskThatIsDown);
            helper.assertTrue(EpicFightGameTestSupport.knockDown(huskThatIsDown), "Epic Fight has a knock-down to play on a husk");
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_UNTIL_A_STAGGER_SHOWS, () -> {
            helper.assertTrue(EpicFightGameTestSupport.isDown(huskThatIsDown), "test setup: the husk is knocked down");
            facingAHuskThatIsDown.doHurtTarget(huskThatIsDown);
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(facingAHuskThatIsDown), 0,
                    "special moves begun at a husk that is knocked down, which only a finishing blow can strike");
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ATTACK_MOVE_IS_GIVEN, () -> {
            float takenByAnOrdinaryBlow = HEALTH_OF_A_TRAINING_TARGET - huskOnItsFeet.getHealth();
            float takenBySweepingEdge = healthOfTheStruckHuskBeforeTheSpecialMove[0] - huskJustStruck.getHealth();
            helper.assertTrue(takenByAnOrdinaryBlow > 0.0F, "test setup: the ordinary blow at the lone husk landed");
            helper.assertTrue(takenBySweepingEdge >= LEAST_MULTIPLE_OF_AN_ORDINARY_BLOW_SWEEPING_EDGE_TAKES * takenByAnOrdinaryBlow,
                    "Sweeping Edge takes close to twice the " + takenByAnOrdinaryBlow + " health an ordinary blow takes, but it took " + takenBySweepingEdge);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aReelingHuskBesideTheCompanionDrawsTheSpecialMoveOfEachWeaponKindThatHasOneForCloseCombatAndOfNoOtherKind(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        ItemStack nothing = ItemStack.EMPTY;
        ItemStack[][] hands = {
                {new ItemStack(Items.IRON_SWORD), nothing},
                {new ItemStack(Items.IRON_SWORD), new ItemStack(Items.IRON_SWORD)},
                {epicFightWeapon(helper, "iron_spear"), new ItemStack(Items.SHIELD)},
                {new ItemStack(Items.IRON_AXE), nothing},
                {epicFightWeapon(helper, "uchigatana"), nothing},
                {epicFightWeapon(helper, "iron_greatsword"), nothing},
                {epicFightWeapon(helper, "iron_longsword"), new ItemStack(Items.SHIELD)},
                {epicFightWeapon(helper, "iron_longsword"), nothing},
                {epicFightWeapon(helper, "iron_dagger"), nothing},
                {epicFightWeapon(helper, "iron_tachi"), nothing},
                {epicFightWeapon(helper, "iron_spear"), nothing},
                {new ItemStack(Items.TRIDENT), nothing}
        };
        String[] quickMoves = {"sweeping_edge", "dancing_edge", "heartpiercer", "", "", "steel_whirlwind", "", "", "eviscerate", "rushing_tempo", "", ""};
        int kinds = hands.length;
        CompanionEntity[] companions = new CompanionEntity[kinds];
        Mob[] husks = new Mob[kinds];
        CompanionHitRecord[] hits = new CompanionHitRecord[kinds];
        for (int kind = 0; kind < kinds; kind++) {
            double x = 2.5D + 4.0D * (kind % 4);
            double z = 2.5D + 5.0D * (kind / 4);
            companions[kind] = armedAndStandingStill(helper, x, z, hands[kind][0]);
            companions[kind].setItemSlot(EquipmentSlot.OFFHAND, hands[kind][1]);
            husks[kind] = trainingTarget(helper, EntityType.HUSK, x, z + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE);
            hits[kind] = new CompanionHitRecord(companions[kind]);
        }
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            for (int kind = 0; kind < kinds; kind++) {
                String weapon = hands[kind][0].getItem() + (hands[kind][1].isEmpty() ? "" : " with " + hands[kind][1].getItem());
                companions[kind].setTarget(husks[kind]);
                earnASpecialMove(companions[kind]);
                strikeSoThatItReels(helper, husks[kind]);
                companions[kind].doHurtTarget(husks[kind]);
                int begun = EpicFightGameTestSupport.specialMovesBegun(companions[kind]);
                if (quickMoves[kind].isEmpty()) {
                    helper.assertValueEqual(begun, 0, "special moves begun beside a reeling husk with " + weapon);
                    continue;
                }
                helper.assertValueEqual(begun, 1, "special moves begun beside a reeling husk with " + weapon);
                String move = EpicFightGameTestSupport.nameOfTheMoveUnderWay(companions[kind]);
                helper.assertTrue(move.contains(quickMoves[kind]), "the special move of " + weapon + " is " + quickMoves[kind] + ", but the move was " + move);
            }
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_A_SPECIAL_MOVE_IS_GIVEN, () -> {
            for (int kind = 0; kind < kinds; kind++) {
                hits[kind].stop();
                if (!quickMoves[kind].isEmpty()) {
                    helper.assertFalse(hits[kind].on(husks[kind]).isEmpty(),
                            quickMoves[kind] + " did not land on a husk " + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE + " blocks away");
                }
            }
            helper.assertTrue(CompanionCombat.integration().animatedAttacksAvailable(), "Epic Fight's attack moves are still in use after every weapon kind was asked for its special move");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aChargedMoveBeginsWhileItsEnemyClosesFromFourToSevenBlocksAndIsLetGoWhenTheEnemyComesWithinReach(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, 5.5D, 2.5D, epicFightWeapon(helper, "iron_greatsword"));
        CompanionEntity withNothingEarned = armedAndStandingStill(helper, 12.5D, 2.5D, epicFightWeapon(helper, "iron_greatsword"));
        Mob husk = walkingHusk(helper, 5.5D, 2.5D + BLOCKS_A_WALKING_HUSK_STARTS_FROM, companion);
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        double[] speedWithTheGreatswordInHand = {0.0D};
        int[] tick = {0};
        double[] blocksAwayWhenTheChargeBegan = {-1.0D};
        double[] blocksAwayAfterTheLastTick = {-1.0D};
        double[] blocksAwayWhenItWasLetGo = {-1.0D};
        double[] slowestSpeedWhileCharging = {Double.MAX_VALUE};
        int[] ticksCharged = {0};
        int[] tickItWasLetGo = {-1};
        boolean[] wasChargingAfterTheLastTick = {false};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] < TICKS_UNTIL_EQUIPMENT_COUNTS || tickItWasLetGo[0] >= 0) {
                return;
            }
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                speedWithTheGreatswordInHand[0] = companion.getAttributeValue(Attributes.MOVEMENT_SPEED);
                companion.setTarget(husk);
                earnASpecialMove(companion);
                helper.assertValueEqual(CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(companion), SpecialMoveRules.FURTHEST_A_CHARGE_BEGINS_FROM,
                        "blocks a companion with a charged move earned may start its move from");
                helper.assertTrue(CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(withNothingEarned) < SpecialMoveRules.FURTHEST_A_CHARGE_BEGINS_FROM,
                        "a companion with nothing earned starts its moves from nearer than a charge begins");
            }
            boolean charging = EpicFightGameTestSupport.isChargingASpecialMove(companion);
            if (wasChargingAfterTheLastTick[0] && !charging) {
                blocksAwayWhenItWasLetGo[0] = blocksAwayAfterTheLastTick[0];
                tickItWasLetGo[0] = tick[0];
                String move = EpicFightGameTestSupport.nameOfTheMoveUnderWay(companion);
                helper.assertTrue(move.contains("steel_whirlwind") && !move.contains("charging"), "the charge is let go into Steel Whirlwind, but the move was " + move);
                return;
            }
            if (charging) {
                ticksCharged[0] = EpicFightGameTestSupport.ticksCharged(companion);
                slowestSpeedWhileCharging[0] = Math.min(slowestSpeedWhileCharging[0], companion.getAttributeValue(Attributes.MOVEMENT_SPEED));
            }
            askForAMoveAsTheMeleeGoalDoes(companion, husk);
            wasChargingAfterTheLastTick[0] = EpicFightGameTestSupport.isChargingASpecialMove(companion);
            if (wasChargingAfterTheLastTick[0] && blocksAwayWhenTheChargeBegan[0] < 0.0D) {
                blocksAwayWhenTheChargeBegan[0] = companion.distanceTo(husk);
                helper.assertTrue(hits.on(husk).isEmpty(), "nothing lands when the charge begins");
            }
            blocksAwayAfterTheLastTick[0] = companion.distanceTo(husk);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tickItWasLetGo[0] >= 0 && tick[0] >= tickItWasLetGo[0] + TICKS_A_SPECIAL_MOVE_IS_GIVEN, "the charge has not been let go and played out yet");
            hits.stop();
            helper.assertTrue(blocksAwayWhenTheChargeBegan[0] >= SpecialMoveRules.NEAREST_A_CHARGE_BEGINS_FROM
                            && blocksAwayWhenTheChargeBegan[0] <= SpecialMoveRules.FURTHEST_A_CHARGE_BEGINS_FROM,
                    "the charge begins while the husk is four to seven blocks away, but it began at " + blocksAwayWhenTheChargeBegan[0]);
            helper.assertTrue(ticksCharged[0] >= SpecialMoveRules.SHORTEST_CHARGE_TICKS - 1, "the charge was held for only " + ticksCharged[0] + " ticks");
            helper.assertTrue(blocksAwayWhenItWasLetGo[0] <= REACH_OF_A_SPINNING_GREATSWORD + SLACK_IN_BLOCKS_FOR_ONE_TICK_OF_WALKING,
                    "the charge is let go when the husk is within the spin's reach, but the husk was " + blocksAwayWhenItWasLetGo[0] + " blocks away");
            helper.assertTrue(slowestSpeedWhileCharging[0] < speedWithTheGreatswordInHand[0], "a charging companion is slowed, but its speed stayed " + slowestSpeedWhileCharging[0]);
            helper.assertTrue(companion.isAlive(), "the companion is still on its feet a moment after the spin");
            helper.assertValueEqual(companion.getAttributeValue(Attributes.MOVEMENT_SPEED), speedWithTheGreatswordInHand[0], "speed of the companion after the charge");
            helper.assertFalse(hits.on(husk).isEmpty(), "the spin did not land on the husk");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aChargeIsDroppedWhenTheCompanionIsHit(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, CENTRE, 2.5D, epicFightWeapon(helper, "iron_greatsword"));
        Mob husk = walkingHusk(helper, CENTRE, 2.5D + BLOCKS_A_WALKING_HUSK_STARTS_FROM, companion);
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        double[] speedWithTheGreatswordInHand = {0.0D};
        int[] tick = {0};
        int[] tickItWasHit = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] < TICKS_UNTIL_EQUIPMENT_COUNTS || tickItWasHit[0] >= 0) {
                return;
            }
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                speedWithTheGreatswordInHand[0] = companion.getAttributeValue(Attributes.MOVEMENT_SPEED);
                companion.setTarget(husk);
                earnASpecialMove(companion);
            }
            if (EpicFightGameTestSupport.ticksCharged(companion) >= TICKS_OF_CHARGE_BEFORE_THE_COMPANION_IS_HIT) {
                float healthBefore = companion.getHealth();
                companion.hurt(helper.getLevel().damageSources().generic(), 1.0F);
                helper.assertTrue(companion.getHealth() < healthBefore, "test setup: the blow hurt the charging companion");
                tickItWasHit[0] = tick[0];
                return;
            }
            askForAMoveAsTheMeleeGoalDoes(companion, husk);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tickItWasHit[0] >= 0 && tick[0] >= tickItWasHit[0] + TICKS_AN_ATTACK_MOVE_IS_GIVEN, "the charging companion has not been hit yet");
            hits.stop();
            helper.assertFalse(EpicFightGameTestSupport.isChargingASpecialMove(companion), "a companion that was hit lets its charge go unused");
            helper.assertTrue(hits.on(husk).isEmpty(), "a dropped charge strikes nothing");
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(companion), 1, "special moves begun");
            helper.assertTrue(companion.isAlive(), "the companion is still on its feet a moment after the dropped charge");
            helper.assertValueEqual(companion.getAttributeValue(Attributes.MOVEMENT_SPEED), speedWithTheGreatswordInHand[0], "speed of the companion after the dropped charge");
            helper.assertTrue(CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(companion) < SpecialMoveRules.FURTHEST_A_CHARGE_BEGINS_FROM,
                    "a dropped charge is not tried again at once");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSlowMoveBeginsWhileAClosingEnemyIsJustOutOfReachAndNeverWithAnEnemyAlreadyWithinReach(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        ItemStack[] weapons = {new ItemStack(Items.IRON_AXE), epicFightWeapon(helper, "uchigatana")};
        String[] slowMoves = {"the_guillotine", "battojutsu"};
        double[] reaches = {REACH_OF_THE_GUILLOTINE, REACH_OF_BATTOJUTSU};
        int lanes = weapons.length;
        CompanionEntity[] companions = new CompanionEntity[lanes];
        Mob[] husks = new Mob[lanes];
        int[] tickTheMoveBegan = new int[lanes];
        double[] blocksAwayWhenTheMoveBegan = new double[lanes];
        float[] attackDamage = new float[lanes];
        for (int lane = 0; lane < lanes; lane++) {
            double x = 2.5D + 5.0D * lane;
            companions[lane] = armedAndStandingStill(helper, x, 2.5D, weapons[lane]);
            husks[lane] = walkingHusk(helper, x, 2.5D + BLOCKS_A_WALKING_HUSK_STARTS_FROM, companions[lane]);
            tickTheMoveBegan[lane] = -1;
        }
        CompanionEntity withAHuskBesideIt = armedAndStandingStill(helper, 13.5D, 2.5D, new ItemStack(Items.IRON_AXE));
        trainingTarget(helper, EntityType.HUSK, 13.5D + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE, 2.5D);
        Mob huskWalkingUpToThePair = walkingHusk(helper, 13.5D, 2.5D + BLOCKS_A_WALKING_HUSK_STARTS_FROM, withAHuskBesideIt);
        int[] tick = {0};
        double[] nearestTheHuskCameToThePair = {Double.MAX_VALUE};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] < TICKS_UNTIL_EQUIPMENT_COUNTS) {
                return;
            }
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                for (int lane = 0; lane < lanes; lane++) {
                    attackDamage[lane] = (float) companions[lane].getAttributeValue(Attributes.ATTACK_DAMAGE);
                    companions[lane].setTarget(husks[lane]);
                    earnASpecialMove(companions[lane]);
                }
                withAHuskBesideIt.setTarget(huskWalkingUpToThePair);
                earnASpecialMove(withAHuskBesideIt);
            }
            for (int lane = 0; lane < lanes; lane++) {
                if (tickTheMoveBegan[lane] >= 0) {
                    continue;
                }
                double blocksAway = companions[lane].distanceTo(husks[lane]);
                askForAMoveAsTheMeleeGoalDoes(companions[lane], husks[lane]);
                if (EpicFightGameTestSupport.specialMovesBegun(companions[lane]) > 0) {
                    tickTheMoveBegan[lane] = tick[0];
                    blocksAwayWhenTheMoveBegan[lane] = blocksAway;
                    String move = EpicFightGameTestSupport.nameOfTheMoveUnderWay(companions[lane]);
                    helper.assertTrue(move.contains(slowMoves[lane]), "the special move is " + slowMoves[lane] + ", but the move was " + move);
                    helper.assertValueEqual(husks[lane].getHealth(), HEALTH_OF_A_TRAINING_TARGET, "health of the husk when " + slowMoves[lane] + " begins");
                } else {
                    helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(companions[lane]), 0,
                            "ordinary moves begun before " + slowMoves[lane] + ", with the husk " + blocksAway + " blocks away");
                }
            }
            nearestTheHuskCameToThePair[0] = Math.min(nearestTheHuskCameToThePair[0], withAHuskBesideIt.distanceTo(huskWalkingUpToThePair));
            askForAMoveAsTheMeleeGoalDoes(withAHuskBesideIt, huskWalkingUpToThePair);
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(withAHuskBesideIt), 0,
                    "slow special moves begun with a husk already within reach and another " + nearestTheHuskCameToThePair[0] + " blocks away");
        });
        helper.succeedWhen(() -> {
            for (int lane = 0; lane < lanes; lane++) {
                helper.assertTrue(tickTheMoveBegan[lane] >= 0 && tick[0] >= tickTheMoveBegan[lane] + TICKS_A_SPECIAL_MOVE_IS_GIVEN,
                        slowMoves[lane] + " has not begun and played out yet");
            }
            for (int lane = 0; lane < lanes; lane++) {
                helper.assertTrue(blocksAwayWhenTheMoveBegan[lane] > reaches[lane]
                                && blocksAwayWhenTheMoveBegan[lane] <= reaches[lane] + SpecialMoveRules.BLOCKS_AN_ENEMY_COVERS_DURING_A_SLOW_WIND_UP,
                        slowMoves[lane] + " begins while the husk is just beyond its reach of " + reaches[lane] + " blocks, but it began at " + blocksAwayWhenTheMoveBegan[lane]);
                float taken = HEALTH_OF_A_TRAINING_TARGET - husks[lane].getHealth();
                helper.assertTrue(taken >= 2.0F * attackDamage[lane] * SHARE_OF_TWICE_THE_DAMAGE_A_DOUBLED_HIT_MUST_REACH,
                        slowMoves[lane] + " takes about twice the companion's attack damage of " + attackDamage[lane] + " or more, but it took " + taken);
            }
            helper.assertTrue(nearestTheHuskCameToThePair[0] <= REACH_OF_THE_GUILLOTINE + SpecialMoveRules.BLOCKS_AN_ENEMY_COVERS_DURING_A_SLOW_WIND_UP,
                    "test setup: the walking husk came within the blocks a slow move begins from, but its nearest was " + nearestTheHuskCameToThePair[0]);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSpinningGreatswordStrikesTheHuskThatClosedInAndSparesTheBystandersBesideTheCompanion(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, CENTRE, 3.5D, epicFightWeapon(helper, "iron_greatsword"));
        Mob husk = walkingHuskWhoseBlowsDoNoDamage(helper, CENTRE, 3.5D + BLOCKS_A_WALKING_HUSK_STARTS_FROM, companion);
        Mob villager = trainingTarget(helper, EntityType.VILLAGER, CENTRE + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE, 3.5D);
        CompanionEntity friend = armedAndStandingStill(helper, CENTRE - BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE, 3.5D, ItemStack.EMPTY);
        float friendsHealth = friend.getHealth();
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        int[] tick = {0};
        boolean[] chargeBegan = {false};
        int[] tickTheChargeEnded = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] < TICKS_UNTIL_EQUIPMENT_COUNTS || tickTheChargeEnded[0] >= 0) {
                return;
            }
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                companion.setTarget(husk);
                earnASpecialMove(companion);
            }
            if (chargeBegan[0]) {
                if (!EpicFightGameTestSupport.isChargingASpecialMove(companion)) {
                    tickTheChargeEnded[0] = tick[0];
                }
                return;
            }
            askForAMoveAsTheMeleeGoalDoes(companion, husk);
            chargeBegan[0] = EpicFightGameTestSupport.isChargingASpecialMove(companion);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tickTheChargeEnded[0] >= 0 && tick[0] >= tickTheChargeEnded[0] + TICKS_A_SPECIAL_MOVE_IS_GIVEN,
                    "the charged spin has not been let go and played out yet");
            hits.stop();
            helper.assertFalse(hits.on(husk).isEmpty(), "the spin did not land on the husk that closed in");
            helper.assertTrue(hits.on(villager).isEmpty(), "a villager beside the spinning companion is not struck");
            helper.assertValueEqual(villager.getHealth(), HEALTH_OF_A_TRAINING_TARGET, "health of the villager beside the spinning companion");
            helper.assertTrue(hits.on(friend).isEmpty(), "another companion beside the spinning companion is not struck");
            helper.assertValueEqual(friend.getHealth(), friendsHealth, "health of the other companion beside the spinning companion");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aChargedMoveIsChargedBrieflyWhenAnEnemyWithinReachWasJustStruckOrTwoStandInsideItsSweep(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity facingOneHusk = armedAndStandingStill(helper, 2.5D, 2.5D, epicFightWeapon(helper, "iron_greatsword"));
        Mob huskOnItsFeet = trainingTarget(helper, EntityType.HUSK, 2.5D, 2.5D + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE);
        CompanionEntity facingAStruckHusk = armedAndStandingStill(helper, 8.5D, 2.5D, epicFightWeapon(helper, "iron_greatsword"));
        Mob huskJustStruck = trainingTarget(helper, EntityType.HUSK, 8.5D, 2.5D + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE);
        CompanionEntity facingTwoHusks = armedAndStandingStill(helper, 13.5D, 2.5D, epicFightWeapon(helper, "iron_greatsword"));
        Mob huskOfAPair = trainingTarget(helper, EntityType.HUSK, 13.5D - BLOCKS_EITHER_SIDE_A_PAIR_OF_HUSKS_STANDS, 2.5D + BLOCKS_AHEAD_A_PAIR_OF_HUSKS_STANDS);
        trainingTarget(helper, EntityType.HUSK, 13.5D + BLOCKS_EITHER_SIDE_A_PAIR_OF_HUSKS_STANDS, 2.5D + BLOCKS_AHEAD_A_PAIR_OF_HUSKS_STANDS);
        CompanionHitRecord hitsAfterTheStrike = new CompanionHitRecord(facingAStruckHusk);
        CompanionHitRecord hitsAtThePair = new CompanionHitRecord(facingTwoHusks);
        int[] tick = {0};
        int[] longestSeenCharging = {0};
        int[] tickItWasLetGo = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] < TICKS_UNTIL_EQUIPMENT_COUNTS || tickItWasLetGo[0] >= 0) {
                return;
            }
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                earnASpecialMove(facingOneHusk);
                earnASpecialMove(facingAStruckHusk);
                earnASpecialMove(facingTwoHusks);

                facingOneHusk.setTarget(huskOnItsFeet);
                helper.assertTrue(facingOneHusk.doHurtTarget(huskOnItsFeet), "the blow at a lone husk on its feet is accepted");
                helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(facingOneHusk), 0,
                        "special moves begun by a greatsword at a lone husk within reach that was not struck");
                helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(facingOneHusk), 1,
                        "ordinary moves begun by a greatsword at a lone husk within reach that was not struck");

                facingAStruckHusk.setTarget(huskJustStruck);
                strikeSoThatItReels(helper, huskJustStruck);
                facingAStruckHusk.doHurtTarget(huskJustStruck);
                helper.assertValueEqual(EpicFightGameTestSupport.quickChargesBegun(facingAStruckHusk), 1, "quick charges begun at a husk within reach that was just struck");
                helper.assertTrue(EpicFightGameTestSupport.isChargingASpecialMove(facingAStruckHusk), "the greatsword is being charged");
                helper.assertTrue(hitsAfterTheStrike.on(huskJustStruck).isEmpty(), "nothing lands when the quick charge begins");

                facingTwoHusks.setTarget(huskOfAPair);
                facingTwoHusks.doHurtTarget(huskOfAPair);
                helper.assertValueEqual(EpicFightGameTestSupport.quickChargesBegun(facingTwoHusks), 1, "quick charges begun with two husks inside the sweep");
                return;
            }
            if (EpicFightGameTestSupport.isChargingASpecialMove(facingAStruckHusk)) {
                longestSeenCharging[0] = EpicFightGameTestSupport.ticksCharged(facingAStruckHusk);
                return;
            }
            tickItWasLetGo[0] = tick[0];
            String move = EpicFightGameTestSupport.nameOfTheMoveUnderWay(facingAStruckHusk);
            helper.assertTrue(move.contains("steel_whirlwind") && !move.contains("charging"), "the quick charge is let go into Steel Whirlwind, but the move was " + move);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tickItWasLetGo[0] >= 0 && tick[0] >= tickItWasLetGo[0] + TICKS_A_SPECIAL_MOVE_IS_GIVEN, "the quick charge has not been let go and played out yet");
            hitsAfterTheStrike.stop();
            hitsAtThePair.stop();
            int ticksHeld = tickItWasLetGo[0] - TICKS_UNTIL_EQUIPMENT_COUNTS;
            helper.assertTrue(longestSeenCharging[0] <= SpecialMoveRules.TICKS_A_QUICK_CHARGE_IS_HELD
                            && ticksHeld <= SpecialMoveRules.TICKS_A_QUICK_CHARGE_IS_HELD + TICKS_OF_SLACK_AROUND_THE_END_OF_A_CHARGE,
                    "a quick charge is let go after " + SpecialMoveRules.TICKS_A_QUICK_CHARGE_IS_HELD + " ticks, but it was held for " + ticksHeld);
            helper.assertFalse(hitsAfterTheStrike.on(huskJustStruck).isEmpty(), "the spin after a quick charge did not land on the husk that was just struck");
            helper.assertFalse(hitsAtThePair.on(huskOfAPair).isEmpty(), "the spin after a quick charge did not land on the aimed husk of the pair");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aChargeAHitInterruptedIsTriedAgainAsAQuickChargeAfterTwoSecondsAndNotBefore(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, CENTRE, 2.5D, epicFightWeapon(helper, "iron_greatsword"));
        Mob husk = walkingHusk(helper, CENTRE, 2.5D + BLOCKS_A_WALKING_HUSK_STARTS_FROM, companion);
        Mob huskOfAPair = trainingTarget(helper, EntityType.HUSK, FAR_CORNER_NEAR, FAR_CORNER_FAR);
        Mob otherOfThePair = trainingTarget(helper, EntityType.HUSK, FAR_CORNER_FAR, FAR_CORNER_FAR);
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        int[] tick = {0};
        int[] tickItWasHit = {-1};
        int[] tickOfTheSecondTry = {-1};
        int[] hitsOnThePairBeforeTheSpin = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] < TICKS_UNTIL_EQUIPMENT_COUNTS || tickOfTheSecondTry[0] >= 0) {
                return;
            }
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                companion.setTarget(husk);
                earnASpecialMove(companion);
            }
            if (tickItWasHit[0] < 0) {
                if (EpicFightGameTestSupport.ticksCharged(companion) < TICKS_OF_CHARGE_BEFORE_THE_COMPANION_IS_HIT) {
                    askForAMoveAsTheMeleeGoalDoes(companion, husk);
                    return;
                }
                helper.assertValueEqual(EpicFightGameTestSupport.quickChargesBegun(companion), 0, "quick charges begun at a husk that is still walking in");
                float healthBefore = companion.getHealth();
                companion.hurt(helper.getLevel().damageSources().generic(), 1.0F);
                helper.assertTrue(companion.getHealth() < healthBefore, "test setup: the blow hurt the charging companion");
                tickItWasHit[0] = tick[0];
                husk.discard();
                companion.setTarget(huskOfAPair);
                return;
            }
            placeAt(helper, huskOfAPair, CENTRE - BLOCKS_EITHER_SIDE_A_PAIR_OF_HUSKS_STANDS, 2.5D + BLOCKS_AHEAD_A_PAIR_OF_HUSKS_STANDS);
            placeAt(helper, otherOfThePair, CENTRE + BLOCKS_EITHER_SIDE_A_PAIR_OF_HUSKS_STANDS, 2.5D + BLOCKS_AHEAD_A_PAIR_OF_HUSKS_STANDS);
            int ticksSinceTheHit = tick[0] - tickItWasHit[0];
            askForAMoveAsTheMeleeGoalDoes(companion, huskOfAPair);
            int begun = EpicFightGameTestSupport.specialMovesBegun(companion);
            if (ticksSinceTheHit < SpecialMoveRules.TICKS_BEFORE_ANOTHER_TRY_AFTER_AN_INTERRUPTED_CHARGE) {
                helper.assertValueEqual(begun, 1, "special moves begun " + ticksSinceTheHit + " ticks after a hit interrupted the charge, with two husks inside the sweep");
                return;
            }
            if (begun > 1) {
                tickOfTheSecondTry[0] = tick[0];
                hitsOnThePairBeforeTheSpin[0] = hits.on(huskOfAPair).size() + hits.on(otherOfThePair).size();
                helper.assertValueEqual(EpicFightGameTestSupport.quickChargesBegun(companion), 1, "quick charges begun by the second try");
                helper.assertTrue(EpicFightGameTestSupport.isChargingASpecialMove(companion), "the second try charges the greatsword again");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tickItWasHit[0] >= 0, "the charging companion has not been hit yet");
            helper.assertTrue(tickOfTheSecondTry[0] >= 0 && tick[0] >= tickOfTheSecondTry[0] + TICKS_A_SPECIAL_MOVE_IS_GIVEN,
                    "the interrupted charge has not been tried again and played out yet, " + (tick[0] - tickItWasHit[0]) + " ticks after the hit");
            hits.stop();
            int hitsOnThePair = hits.on(huskOfAPair).size() + hits.on(otherOfThePair).size();
            helper.assertTrue(hitsOnThePair > hitsOnThePairBeforeTheSpin[0], "the spin of the second try did not land on either husk of the pair");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aChargeNobodyWalksIntoIsGivenUpAfterThreeSecondsAndIsNotTriedAgainForEightSeconds(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, CENTRE, 2.5D, epicFightWeapon(helper, "iron_greatsword"));
        Mob husk = walkingHusk(helper, CENTRE, 2.5D + BLOCKS_A_WALKING_HUSK_STARTS_FROM, companion);
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        int[] tick = {0};
        int[] tickTheChargeBegan = {-1};
        int[] tickItWasGivenUp = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] < TICKS_UNTIL_EQUIPMENT_COUNTS) {
                return;
            }
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                companion.setTarget(husk);
                earnASpecialMove(companion);
            }
            if (tickTheChargeBegan[0] < 0) {
                askForAMoveAsTheMeleeGoalDoes(companion, husk);
                if (EpicFightGameTestSupport.isChargingASpecialMove(companion)) {
                    tickTheChargeBegan[0] = tick[0];
                    husk.setNoAi(true);
                }
                return;
            }
            if (tickItWasGivenUp[0] < 0) {
                if (!EpicFightGameTestSupport.isChargingASpecialMove(companion)) {
                    tickItWasGivenUp[0] = tick[0];
                    int ticksHeld = tick[0] - tickTheChargeBegan[0];
                    helper.assertTrue(Math.abs(ticksHeld - SpecialMoveRules.LONGEST_A_CHARGE_IS_HELD_TICKS) <= TICKS_OF_SLACK_AROUND_THE_END_OF_A_CHARGE,
                            "a charge nobody walks into is held for " + SpecialMoveRules.LONGEST_A_CHARGE_IS_HELD_TICKS + " ticks, but it ended after " + ticksHeld);
                    String move = EpicFightGameTestSupport.nameOfTheMoveUnderWay(companion);
                    helper.assertTrue(move.isEmpty(), "a charge that is given up is not let go into a move, but the move was " + move);
                }
                return;
            }
            int ticksSinceItWasGivenUp = tick[0] - tickItWasGivenUp[0];
            if (ticksSinceItWasGivenUp < SpecialMoveRules.TICKS_BETWEEN_SPECIAL_MOVES - TICKS_OF_SLACK_AROUND_THE_END_OF_A_CHARGE) {
                helper.assertTrue(CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(companion) < SpecialMoveRules.FURTHEST_A_CHARGE_BEGINS_FROM,
                        "a charge that was given up is not tried again " + ticksSinceItWasGivenUp + " ticks later");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tickItWasGivenUp[0] >= 0
                            && tick[0] >= tickItWasGivenUp[0] + SpecialMoveRules.TICKS_BETWEEN_SPECIAL_MOVES + TICKS_OF_SLACK_AROUND_THE_END_OF_A_CHARGE,
                    "the charge has not been given up and waited out yet");
            hits.stop();
            helper.assertTrue(hits.on(husk).isEmpty(), "a charge that was given up strikes nothing");
            helper.assertValueEqual(CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(companion), SpecialMoveRules.FURTHEST_A_CHARGE_BEGINS_FROM,
                    "blocks the next charge may begin from once eight seconds have passed");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDaggerStabsAndThenTearsAtAHuskItStruckAndOnlyStabsAtAHuskThatGotAwayAndTwoDaggersHaveNoSpecialMove(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = armedAndStandingStill(helper, 4.5D, 4.5D, epicFightWeapon(helper, "iron_dagger"));
        Mob husk = trainingTarget(helper, EntityType.HUSK, 4.5D, 4.5D + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE);
        CompanionEntity companionThatMisses = armedAndStandingStill(helper, 11.5D, 4.5D, epicFightWeapon(helper, "iron_dagger"));
        Mob huskThatGetsAway = trainingTarget(helper, EntityType.HUSK, 11.5D, 4.5D + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE);
        CompanionEntity withTwoDaggers = armedAndStandingStill(helper, 8.0D, 11.5D, epicFightWeapon(helper, "iron_dagger"));
        withTwoDaggers.setItemSlot(EquipmentSlot.OFFHAND, epicFightWeapon(helper, "iron_dagger"));
        Mob huskOfTheTwoDaggers = trainingTarget(helper, EntityType.HUSK, 8.0D, 11.5D + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE);
        CompanionHitRecord hits = new CompanionHitRecord(companion);
        CompanionHitRecord hitsOfTheOneThatMisses = new CompanionHitRecord(companionThatMisses);
        float[] healthBeforeTheStab = new float[1];
        float[] healthAfterTheStab = new float[1];
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            CompanionEntity[] daggers = {companion, companionThatMisses};
            Mob[] husks = {husk, huskThatGetsAway};
            for (int pair = 0; pair < daggers.length; pair++) {
                daggers[pair].setTarget(husks[pair]);
                earnASpecialMove(daggers[pair]);
                strikeSoThatItReels(helper, husks[pair]);
                daggers[pair].doHurtTarget(husks[pair]);
                helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(daggers[pair]), 1, "special moves begun with a dagger beside a reeling husk");
                String move = EpicFightGameTestSupport.nameOfTheMoveUnderWay(daggers[pair]);
                helper.assertTrue(move.contains("eviscerate_first"), "a dagger's special move begins with its stab, but the move was " + move);
            }
            healthBeforeTheStab[0] = husk.getHealth();
            placeAt(helper, huskThatGetsAway, 11.5D, 4.5D + BLOCKS_OUT_OF_A_DAGGERS_REACH);
            withTwoDaggers.setTarget(huskOfTheTwoDaggers);
            earnASpecialMove(withTwoDaggers);
            strikeSoThatItReels(helper, huskOfTheTwoDaggers);
            helper.assertTrue(withTwoDaggers.doHurtTarget(huskOfTheTwoDaggers), "the blow of two daggers at a reeling husk is accepted");
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(withTwoDaggers), 0, "special moves begun with two daggers beside a reeling husk");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(withTwoDaggers), 1, "ordinary moves begun with two daggers beside a reeling husk");
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_UNTIL_A_DAGGER_HAS_STABBED, () -> healthAfterTheStab[0] = husk.getHealth());
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_UNTIL_A_DAGGER_TEARS, () -> {
            String move = EpicFightGameTestSupport.nameOfTheMoveUnderWay(companion);
            helper.assertTrue(move.contains("eviscerate_second"), "the stab that landed is followed by the tear, but the move was " + move);
            helper.assertValueEqual(EpicFightGameTestSupport.nameOfTheMoveUnderWay(companionThatMisses), "", "move under way after a stab that missed");
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_A_SPECIAL_MOVE_IS_GIVEN, () -> {
            hits.stop();
            hitsOfTheOneThatMisses.stop();
            helper.assertValueEqual(hits.on(husk).size(), 2, "blows of a dagger's special move on the husk it struck");
            float takenByTheStab = healthBeforeTheStab[0] - healthAfterTheStab[0];
            float takenByTheTear = healthAfterTheStab[0] - husk.getHealth();
            helper.assertTrue(takenByTheStab > 0.0F, "the stab took no health before the tear began");
            helper.assertTrue(takenByTheTear > takenByTheStab, "the tear took " + takenByTheTear + " health, no more than the stab's " + takenByTheStab);
            helper.assertTrue(hitsOfTheOneThatMisses.on(huskThatGetsAway).isEmpty(), "a husk that got away was struck all the same");
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(companion), 1, "special moves begun by a stab and its tear");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTachiTakesItsTwoSlashesInTurnAndGoesOnWithAnOrdinaryMoveRightAfterASlashWhereASwordWaitsItsSpecialMoveOut(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity withATachi = armedAndStandingStill(helper, 4.5D, 4.5D, epicFightWeapon(helper, "iron_tachi"));
        Mob husk = trainingTarget(helper, EntityType.HUSK, 4.5D, 4.5D + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE);
        CompanionEntity withASword = armedAndStandingStill(helper, 11.5D, 4.5D, new ItemStack(Items.IRON_SWORD));
        Mob huskOfTheSword = trainingTarget(helper, EntityType.HUSK, 11.5D, 4.5D + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE);
        CompanionHitRecord hits = new CompanionHitRecord(withATachi);
        float[] healthBeforeTheFirstSlash = new float[1];
        float[] healthAfterTheFirstSlash = new float[1];
        float[] healthAfterTheOrdinaryMove = new float[1];
        float[] healthBeforeTheSecondSlash = new float[1];
        int[] blowsBeforeTheSecondSlash = new int[1];
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            withATachi.setTarget(husk);
            earnASpecialMove(withATachi);
            strikeSoThatItReels(helper, husk);
            healthBeforeTheFirstSlash[0] = husk.getHealth();
            withATachi.doHurtTarget(husk);
            withASword.setTarget(huskOfTheSword);
            earnASpecialMove(withASword);
            strikeSoThatItReels(helper, huskOfTheSword);
            withASword.doHurtTarget(huskOfTheSword);
            String slash = EpicFightGameTestSupport.nameOfTheMoveUnderWay(withATachi);
            helper.assertTrue(slash.contains("rushing_tempo1"), "a tachi's first special move is its first slash, but the move was " + slash);
            String sweep = EpicFightGameTestSupport.nameOfTheMoveUnderWay(withASword);
            helper.assertTrue(sweep.contains("sweeping_edge"), "test setup: a sword's special move is Sweeping Edge, but the move was " + sweep);
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_UNTIL_A_TACHI_MAY_GO_ON, () -> {
            healthAfterTheFirstSlash[0] = husk.getHealth();
            helper.assertValueEqual(hits.on(husk).size(), 1, "blows a tachi's first slash landed before the ordinary move was asked for");
            withATachi.doHurtTarget(husk);
            withASword.doHurtTarget(huskOfTheSword);
            String afterTheSlash = EpicFightGameTestSupport.nameOfTheMoveUnderWay(withATachi);
            helper.assertTrue(!afterTheSlash.isEmpty() && !afterTheSlash.contains("rushing_tempo"),
                    "a tachi goes on with an ordinary move right after its slash, but the move was " + afterTheSlash);
            String afterTheSweep = EpicFightGameTestSupport.nameOfTheMoveUnderWay(withASword);
            helper.assertTrue(afterTheSweep.contains("sweeping_edge"), "a sword waits Sweeping Edge out, but the move was " + afterTheSweep);
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(withATachi), 1, "special moves begun with a tachi before the next one is earned");
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_UNTIL_THE_NEXT_SPECIAL_MOVE_IS_EARNED, () -> {
            earnASpecialMove(withATachi);
            blowsBeforeTheSecondSlash[0] = hits.on(husk).size();
            healthAfterTheOrdinaryMove[0] = husk.getHealth();
            strikeSoThatItReels(helper, husk);
            healthBeforeTheSecondSlash[0] = husk.getHealth();
            withATachi.doHurtTarget(husk);
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(withATachi), 2, "special moves begun with a tachi once the second is earned");
            String slash = EpicFightGameTestSupport.nameOfTheMoveUnderWay(withATachi);
            helper.assertTrue(slash.contains("rushing_tempo2"), "a tachi's second special move is its second slash, but the move was " + slash);
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_UNTIL_THE_NEXT_SPECIAL_MOVE_IS_EARNED + TICKS_A_SPECIAL_MOVE_IS_GIVEN, () -> {
            hits.stop();
            int ordinaryBlows = blowsBeforeTheSecondSlash[0] - 1;
            helper.assertTrue(ordinaryBlows >= 1, "the ordinary move between a tachi's two slashes landed no blow");
            helper.assertValueEqual(hits.on(husk).size(), blowsBeforeTheSecondSlash[0] + 1, "blows landed once the second slash is over");
            float takenByTheFirstSlash = healthBeforeTheFirstSlash[0] - healthAfterTheFirstSlash[0];
            float takenByAnOrdinaryBlow = (healthAfterTheFirstSlash[0] - healthAfterTheOrdinaryMove[0]) / ordinaryBlows;
            float takenByTheSecondSlash = healthBeforeTheSecondSlash[0] - husk.getHealth();
            helper.assertTrue(takenByAnOrdinaryBlow > 0.0F, "test setup: the ordinary move between the slashes took health");
            helper.assertTrue(takenByTheFirstSlash >= LEAST_MULTIPLE_OF_AN_ORDINARY_BLOW_RUSHING_TEMPO_TAKES * takenByAnOrdinaryBlow,
                    "the first slash took " + takenByTheFirstSlash + " health against " + takenByAnOrdinaryBlow + " for an ordinary blow");
            helper.assertTrue(takenByTheSecondSlash >= LEAST_MULTIPLE_OF_AN_ORDINARY_BLOW_RUSHING_TEMPO_TAKES * takenByAnOrdinaryBlow,
                    "the second slash took " + takenByTheSecondSlash + " health against " + takenByAnOrdinaryBlow + " for an ordinary blow");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aCompanionStandsWalksAndRunsWithEachWeaponInTheAnimationsThatWeaponGivesAPlayer(GameTestHelper helper) {
        if (!epicFightIsActive()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        ItemStack[] weapons = {
                epicFightWeapon(helper, "iron_greatsword"),
                epicFightWeapon(helper, "iron_tachi"),
                epicFightWeapon(helper, "uchigatana"),
                epicFightWeapon(helper, "iron_spear"),
                epicFightWeapon(helper, "iron_longsword"),
                epicFightWeapon(helper, "iron_dagger"),
                new ItemStack(Items.IRON_SWORD),
                new ItemStack(Items.IRON_AXE),
                new ItemStack(Items.TRIDENT),
                new ItemStack(Items.BOW),
                new ItemStack(Items.CROSSBOW)
        };
        CompanionEntity[] companions = new CompanionEntity[weapons.length];
        for (int i = 0; i < weapons.length; i++) {
            companions[i] = armedAndStandingStill(helper, 1.5D + i * BLOCKS_BETWEEN_COMPANIONS_IN_A_ROW, CENTRE, weapons[i]);
        }
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            for (int i = 0; i < weapons.length; i++) {
                Map<String, String> givenToAPlayer = EpicFightGameTestSupport.animationsTheWeaponInHandGivesAPlayer(companions[i]);
                Map<String, String> shown = EpicFightGameTestSupport.animationsTheCompanionMovesWith(companions[i]);
                for (Map.Entry<String, String> entry : givenToAPlayer.entrySet()) {
                    helper.assertValueEqual(String.valueOf(shown.get(entry.getKey())), entry.getValue(),
                            "animation of a companion holding " + weapons[i].getItem() + " while its motion is " + entry.getKey());
                }
            }
            Map<String, String> withAGreatsword = EpicFightGameTestSupport.animationsTheCompanionMovesWith(companions[0]);
            helper.assertValueEqual(withAGreatsword.get("IDLE"), EPIC_FIGHT_NAMESPACE + ":biped/living/hold_greatsword", "animation of a standing companion with a greatsword");
            helper.assertValueEqual(withAGreatsword.get("WALK"), EPIC_FIGHT_NAMESPACE + ":biped/living/walk_greatsword", "animation of a walking companion with a greatsword");
            helper.assertValueEqual(withAGreatsword.get("RUN"), EPIC_FIGHT_NAMESPACE + ":biped/living/run_greatsword", "animation of a running companion with a greatsword");
            helper.succeed();
        });
    }

    private static CompanionEntity standingWithoutGoals(GameTestHelper helper, double x, double z, ItemStack weapon) {
        CompanionEntity companion = companionWithItsOwnMind(helper, x, z);
        companion.goalSelector.removeAllGoals(goal -> true);
        companion.targetSelector.removeAllGoals(goal -> true);
        companion.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        return companion;
    }

    private static void raiseStone(GameTestHelper helper, int fromX, int toX, int fromZ, int toZ) {
        for (int x = fromX; x <= toX; x++) {
            for (int z = fromZ; z <= toZ; z++) {
                for (int y = 2; y <= 3; y++) {
                    helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, y, z)), Blocks.STONE.defaultBlockState());
                }
            }
        }
    }

    private static void standOnRaisedStone(GameTestHelper helper, Entity entity, double x, double z) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 4, 0));
        entity.teleportTo(origin.getX() + x, origin.getY(), origin.getZ() + z);
    }

    private static void watchADodgeAwayFromAHusksBlow(GameTestHelper helper, DodgeStyle style, double leastBlocksItCarries) {
        layFloor(helper);
        CompanionEntity companion = standingWithoutGoals(helper, CENTRE, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
        companion.setDodgeStyle(style);
        Mob husk = walkingHusk(helper, CENTRE, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companion);
        float healthAtTheStart = companion.getHealth();
        float staminaAfterOneDodge = CompanionStamina.MOST - DefenceRules.staminaADodgeCosts(style);
        int[] tick = {0};
        int[] tickOfTheDodge = {-1};
        double[] zBeforeTheDodge = {companion.getZ()};
        double[] xBeforeTheDodge = {companion.getX()};
        float[] staminaRightAfterTheDodge = {0.0F};
        float[] staminaAWhileAfterTheDodge = {-1.0F};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tickOfTheDodge[0] < 0) {
                if (EpicFightGameTestSupport.dodgesBegun(companion) == 0) {
                    zBeforeTheDodge[0] = companion.getZ();
                    xBeforeTheDodge[0] = companion.getX();
                    return;
                }
                tickOfTheDodge[0] = tick[0];
                staminaRightAfterTheDodge[0] = EpicFightGameTestSupport.stamina(companion);
            }
            if (tick[0] == tickOfTheDodge[0] + TICKS_A_DODGE_IS_WATCHED) {
                helper.assertValueEqual(companion.getHealth(), healthAtTheStart, "health of a companion that dodged a husk's blow with a " + style);
                double carried = zBeforeTheDodge[0] - companion.getZ();
                helper.assertTrue(carried >= leastBlocksItCarries, "a " + style + " carries the companion back from the husk, but it moved " + carried + " blocks");
                helper.assertTrue(Math.abs(companion.getX() - xBeforeTheDodge[0]) < carried, "a dodge away from the husk in front goes further back than aside");
                helper.assertValueEqual(staminaRightAfterTheDodge[0], staminaAfterOneDodge, "stamina right after one " + style);
                helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(companion), 1, "dodges begun against one blow");
                husk.discard();
            }
            if (tick[0] == tickOfTheDodge[0] + TICKS_AFTER_A_DODGE_WITHOUT_A_REFILL) {
                staminaAWhileAfterTheDodge[0] = EpicFightGameTestSupport.stamina(companion);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(staminaAWhileAfterTheDodge[0] >= 0.0F, "the companion has not dodged the husk's blow yet");
            helper.assertValueEqual(staminaAWhileAfterTheDodge[0], staminaAfterOneDodge, "stamina a second after the dodge, before any refill");
            helper.assertValueEqual(EpicFightGameTestSupport.stamina(companion), CompanionStamina.MOST, "stamina once it has refilled");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSteppingCompanionStepsBackFromAHusksBlowUnhurtForThreeStaminaThatRefills(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        watchADodgeAwayFromAHusksBlow(helper, DodgeStyle.STEP, LEAST_BLOCKS_A_STEP_CARRIES);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRollingCompanionRollsBackFromAHusksBlowUnhurtForFourStaminaThatRefills(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        watchADodgeAwayFromAHusksBlow(helper, DodgeStyle.ROLL, LEAST_BLOCKS_A_ROLL_CARRIES);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDodgingCompanionWithADropOnEverySideStaysAndTakesTheBlow(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        raiseStone(helper, 7, 9, 4, 9);
        CompanionEntity companion = standingWithoutGoals(helper, 2.5D, 2.5D, new ItemStack(Items.IRON_SWORD));
        companion.setDodgeStyle(DodgeStyle.ROLL);
        standOnRaisedStone(helper, companion, CENTRE, 5.5D);
        Mob husk = walkingHusk(helper, 13.5D, 13.5D, companion);
        standOnRaisedStone(helper, husk, CENTRE, 8.5D);
        float healthAtTheStart = companion.getHealth();
        helper.succeedWhen(() -> {
            helper.assertTrue(companion.getHealth() < healthAtTheStart, "the husk has not struck the companion on the raised stone yet");
            helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(companion), 0, "dodges begun with a drop on every side");
            helper.assertValueEqual(EpicFightGameTestSupport.stamina(companion), CompanionStamina.MOST, "stamina of a companion that could not dodge");
        });
    }

    private static void watchDodgesOfAnArrowToTheOnlyOpenSide(GameTestHelper helper, DodgeStyle style, double leastBlocksItCarries) {
        layFloor(helper);
        raiseStone(helper, 8, 8, 4, 7);
        CompanionEntity openToItsRight = standingWithoutGoals(helper, X_WITH_A_WALL_ON_THE_LEFT, Z_BESIDE_THE_WALL, new ItemStack(Items.IRON_SWORD));
        CompanionEntity openToItsLeft = standingWithoutGoals(helper, X_WITH_A_WALL_ON_THE_RIGHT, Z_BESIDE_THE_WALL, new ItemStack(Items.IRON_SWORD));
        CompanionEntity[] companions = {openToItsRight, openToItsLeft};
        double[] xAtTheStart = {openToItsRight.getX(), openToItsLeft.getX()};
        double zAtTheStart = openToItsRight.getZ();
        double[] wayAlongXThatIsOpen = {-1.0D, 1.0D};
        String[] names = {"with only its right open", "with only its left open"};
        for (CompanionEntity companion : companions) {
            companion.setDodgeStyle(style);
        }
        float healthAtTheStart = openToItsRight.getHealth();
        int[] tick = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                for (CompanionEntity companion : companions) {
                    shootAnArrowAt(helper, companion);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tick[0] >= TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ARROW_IS_GIVEN, "the arrows are still on their way");
            for (int i = 0; i < companions.length; i++) {
                helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(companions[i]), 1, "dodges begun against one arrow by the companion " + names[i]);
                double carriedTowardsTheOpenSide = (companions[i].getX() - xAtTheStart[i]) * wayAlongXThatIsOpen[i];
                helper.assertTrue(carriedTowardsTheOpenSide >= leastBlocksItCarries,
                        "a " + style + " of the companion " + names[i] + " goes to that side, but it moved " + carriedTowardsTheOpenSide + " blocks that way");
                helper.assertTrue(Math.abs(companions[i].getZ() - zAtTheStart) < 0.5D, "a " + style + " aside from an arrow goes straight aside for the companion " + names[i]);
                helper.assertValueEqual(companions[i].getHealth(), healthAtTheStart, "health of the companion " + names[i] + " after its " + style);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSteppingCompanionWithAWallOnOneSideStepsToTheOtherSideOfAnArrow(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        watchDodgesOfAnArrowToTheOnlyOpenSide(helper, DodgeStyle.STEP, LEAST_BLOCKS_A_STEP_CARRIES);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRollingCompanionWithAWallOnOneSideRollsToTheOtherSideOfAnArrow(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        watchDodgesOfAnArrowToTheOnlyOpenSide(helper, DodgeStyle.ROLL, LEAST_BLOCKS_A_ROLL_CARRIES);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSteppingCompanionWithAWallBehindItStepsAsideFromAHusksBlow(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        raiseStone(helper, 5, 11, 4, 4);
        CompanionEntity companion = standingWithoutGoals(helper, CENTRE, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
        companion.setDodgeStyle(DodgeStyle.STEP);
        walkingHusk(helper, CENTRE, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companion);
        float healthAtTheStart = companion.getHealth();
        double xAtTheStart = companion.getX();
        int[] tick = {0};
        int[] tickOfTheDodge = {-1};
        double[] asideBy = {0.0D};
        float[] healthAfterTheDodge = {0.0F};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tickOfTheDodge[0] < 0 && EpicFightGameTestSupport.dodgesBegun(companion) > 0) {
                tickOfTheDodge[0] = tick[0];
            }
            if (tickOfTheDodge[0] >= 0 && tick[0] == tickOfTheDodge[0] + TICKS_A_DODGE_IS_WATCHED) {
                asideBy[0] = Math.abs(companion.getX() - xAtTheStart);
                healthAfterTheDodge[0] = companion.getHealth();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tickOfTheDodge[0] >= 0 && tick[0] >= tickOfTheDodge[0] + TICKS_A_DODGE_IS_WATCHED, "the companion has not dodged the husk's blow yet");
            helper.assertTrue(asideBy[0] >= LEAST_BLOCKS_A_STEP_CARRIES, "with a wall behind it the step goes aside, but the companion moved " + asideBy[0] + " blocks aside");
            helper.assertValueEqual(healthAfterTheDodge[0], healthAtTheStart, "health of a companion that stepped aside");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aGuardingCompanionFightingWithItsOwnGoalsKeepsItsShieldUpUntilTheBlowIsBlocked(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = companionWithItsOwnMind(helper, CENTRE, Z_WITH_ROOM_BEHIND);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        companion.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        companion.setGuardStyle(GuardStyle.GUARD);
        Mob husk = walkingHusk(helper, CENTRE, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companion);
        companion.setTarget(husk);
        int[] ticksTheShieldHasBeenUp = {0};
        int[] longestTheShieldStayedUp = {0};
        helper.onEachTick(() -> {
            ticksTheShieldHasBeenUp[0] = companion.isGuardingWithShield() ? ticksTheShieldHasBeenUp[0] + 1 : 0;
            longestTheShieldStayedUp[0] = Math.max(longestTheShieldStayedUp[0], ticksTheShieldHasBeenUp[0]);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(EpicFightGameTestSupport.blowsBlocked(companion) > 0, "the companion has not blocked a blow with its shield yet");
            helper.assertTrue(longestTheShieldStayedUp[0] >= FEWEST_TICKS_A_RAISED_SHIELD_STAYS_UP,
                    "the shield stays up from the wind-up to the blow, but the longest it stayed up was " + longestTheShieldStayedUp[0] + " ticks");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSteppingCompanionStepsAsideFromAnArrowThatWouldHaveHitIt(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity stepping = standingWithoutGoals(helper, X_OF_THE_LEFT_LANE, 5.5D, new ItemStack(Items.IRON_SWORD));
        stepping.setDodgeStyle(DodgeStyle.STEP);
        CompanionEntity standing = standingWithoutGoals(helper, X_OF_THE_RIGHT_LANE, 5.5D, new ItemStack(Items.IRON_SWORD));
        float healthAtTheStart = stepping.getHealth();
        double xAtTheStart = stepping.getX();
        int[] tick = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                shootAnArrowAt(helper, stepping);
                shootAnArrowAt(helper, standing);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tick[0] >= TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ARROW_IS_GIVEN, "the arrows are still on their way");
            helper.assertTrue(standing.getHealth() < healthAtTheStart, "test setup: the arrow hits a companion that does not dodge");
            helper.assertValueEqual(stepping.getHealth(), healthAtTheStart, "health of a companion that stepped aside from an arrow");
            helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(stepping), 1, "dodges begun against one arrow");
            double asideBy = Math.abs(stepping.getX() - xAtTheStart);
            helper.assertTrue(asideBy >= LEAST_BLOCKS_A_STEP_CARRIES, "a step away from an arrow goes aside, but the companion moved " + asideBy + " blocks aside");
            helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(standing), 0, "dodges begun by a companion with no dodge chosen");
        });
    }

    private static void shootAnArrowAt(GameTestHelper helper, CompanionEntity mark) {
        shootAnArrowAt(helper, mark, BLOCKS_AN_ARROW_IS_SHOT_FROM);
    }

    private static void shootAnArrowAt(GameTestHelper helper, CompanionEntity mark, double blocksAway) {
        Arrow arrow = new Arrow(
                helper.getLevel(), mark.getX(), mark.getY() + HEIGHT_AN_ARROW_IS_SHOT_FROM, mark.getZ() + blocksAway, new ItemStack(Items.ARROW), null);
        arrow.shoot(0.0D, 0.0D, -1.0D, BLOCKS_AN_ARROW_FLIES_EACH_TICK, 0.0F);
        helper.getLevel().addFreshEntity(arrow);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGuardingCompanionRaisesItsSwordAndAHusksBlowFromTheFrontIsBlockedForStamina(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = standingWithoutGoals(helper, CENTRE, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
        companion.setGuardStyle(GuardStyle.GUARD);
        walkingHusk(helper, CENTRE, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companion);
        float healthAtTheStart = companion.getHealth();
        int[] tick = {0};
        int[] tickOfTheBlock = {-1};
        boolean[] raisedItsWeapon = {false};
        boolean[] guardWasUpWhenTheBlowLanded = {false};
        String[] handsWhileGuarding = {""};
        double[] zBeforeTheBlock = {companion.getZ()};
        float[] staminaRightAfterTheBlock = {0.0F};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tickOfTheBlock[0] >= 0) {
                return;
            }
            if (EpicFightGameTestSupport.blowsBlocked(companion) > 0) {
                tickOfTheBlock[0] = tick[0];
                staminaRightAfterTheBlock[0] = EpicFightGameTestSupport.stamina(companion);
                guardWasUpWhenTheBlowLanded[0] = EpicFightGameTestSupport.isGuardUp(companion);
                return;
            }
            zBeforeTheBlock[0] = companion.getZ();
            if (companion.isGuardingWithItsWeapon() && !raisedItsWeapon[0]) {
                raisedItsWeapon[0] = true;
                handsWhileGuarding[0] = EpicFightGameTestSupport.motionOfTheHandsShownNow(companion);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tickOfTheBlock[0] >= 0 && tick[0] >= tickOfTheBlock[0] + TICKS_A_BLOCKED_BLOW_IS_WATCHED, "the companion has not blocked the husk's blow yet");
            helper.assertValueEqual(companion.getHealth(), healthAtTheStart, "health of a companion that blocked a husk's blow");
            helper.assertTrue(raisedItsWeapon[0], "the companion raised its sword before the blow landed");
            helper.assertTrue(guardWasUpWhenTheBlowLanded[0], "the guard stays up after a blocked blow");
            helper.assertValueEqual(handsWhileGuarding[0], "BLOCK", "motion of the hands of a companion guarding with its sword");
            helper.assertTrue(EpicFightGameTestSupport.animationsTheCompanionMovesWith(companion).containsKey("BLOCK"), "a sword gives the companion a guard pose");
            helper.assertFalse(companion.isGuardingWithShield(), "a companion without a shield raises none");
            helper.assertTrue(staminaRightAfterTheBlock[0] < CompanionStamina.MOST, "a blocked blow costs stamina");
            helper.assertTrue(staminaRightAfterTheBlock[0] >= CompanionStamina.MOST - MOST_STAMINA_ONE_BLOCKED_HUSK_BLOW_COSTS,
                    "one blocked blow of a husk costs little, but stamina fell to " + staminaRightAfterTheBlock[0]);
            double pushedBack = zBeforeTheBlock[0] - companion.getZ();
            helper.assertTrue(pushedBack > LEAST_BLOCKS_A_BLOCKED_BLOW_PUSHES, "a blocked blow pushes the companion back a little, but it moved " + pushedBack + " blocks");
            helper.assertValueEqual(EpicFightGameTestSupport.guardsBroken(companion), 0, "guards broken by a husk's ordinary blow");
            helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(companion), 0, "dodges begun with no dodge chosen");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGuardingCompanionWithAShieldRaisesTheShieldAndTheBlowIsBlocked(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = standingWithoutGoals(helper, CENTRE, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
        companion.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        companion.setGuardStyle(GuardStyle.GUARD);
        walkingHusk(helper, CENTRE, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companion);
        float healthAtTheStart = companion.getHealth();
        boolean[] raisedItsShield = {false};
        boolean[] raisedItsWeapon = {false};
        helper.onEachTick(() -> {
            raisedItsShield[0] |= companion.isGuardingWithShield();
            raisedItsWeapon[0] |= companion.isGuardingWithItsWeapon();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(EpicFightGameTestSupport.blowsBlocked(companion) > 0, "the companion has not blocked the husk's blow yet");
            helper.assertValueEqual(companion.getHealth(), healthAtTheStart, "health of a companion that blocked a husk's blow with its shield");
            helper.assertTrue(raisedItsShield[0], "a companion with a shield guards with the shield");
            helper.assertFalse(raisedItsWeapon[0], "a companion with a shield does not guard with its sword");
            helper.assertTrue(EpicFightGameTestSupport.stamina(companion) < CompanionStamina.MOST, "a blow blocked with the shield costs stamina");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBlowTheStaminaLeftCannotPayForBreaksARaisedGuardStillDoesNoDamageAndStunsTheCompanion(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = standingWithoutGoals(helper, CENTRE, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
        companion.setGuardStyle(GuardStyle.GUARD);
        Mob husk = walkingHusk(helper, CENTRE, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companion);
        float healthAtTheStart = companion.getHealth();
        int[] tick = {0};
        int[] tickTheGuardBroke = {-1};
        boolean[] stunnedAfterTheBreak = {false};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tickTheGuardBroke[0] >= 0) {
                stunnedAfterTheBreak[0] |= EpicFightGameTestSupport.isStaggering(companion);
                return;
            }
            if (EpicFightGameTestSupport.isGuardUp(companion)) {
                EpicFightGameTestSupport.setStamina(companion, STAMINA_TOO_LOW_FOR_A_PLAIN_BLOCK);
                companion.hurt(helper.getLevel().damageSources().mobAttack(husk), DAMAGE_OF_A_BLOW_AT_A_RAISED_GUARD);
                husk.discard();
                tickTheGuardBroke[0] = tick[0];
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tickTheGuardBroke[0] >= 0 && tick[0] >= tickTheGuardBroke[0] + TICKS_UNTIL_A_STAGGER_SHOWS, "the companion has not raised its guard yet");
            helper.assertValueEqual(EpicFightGameTestSupport.guardsBroken(companion), 1, "guards broken by a blow the stamina left cannot pay for");
            helper.assertValueEqual(companion.getHealth(), healthAtTheStart, "health of a companion whose guard broke");
            helper.assertValueEqual(EpicFightGameTestSupport.blowsBlocked(companion), 0, "blows blocked cleanly");
            helper.assertValueEqual(EpicFightGameTestSupport.stamina(companion), STAMINA_TOO_LOW_FOR_A_PLAIN_BLOCK, "stamina after a broken guard, which takes none");
            helper.assertTrue(stunnedAfterTheBreak[0], "a companion whose guard broke is stunned for a moment");
            helper.assertFalse(EpicFightGameTestSupport.isGuardUp(companion), "a broken guard is down");
            helper.assertFalse(companion.isGuardingWithItsWeapon(), "a broken guard is no longer shown");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHeavyBlowCostsMoreStaminaToBlockAndNoGuardIsRaisedAgainstOneTheStaminaLeftCannotPayFor(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity rested = standingWithoutGoals(helper, X_OF_THE_LEFT_LANE, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
        CompanionEntity tired = standingWithoutGoals(helper, X_OF_THE_RIGHT_LANE, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
        CompanionEntity[] companions = {rested, tired};
        double[] laneX = {X_OF_THE_LEFT_LANE, X_OF_THE_RIGHT_LANE};
        for (int i = 0; i < companions.length; i++) {
            companions[i].setGuardStyle(GuardStyle.GUARD);
            Mob husk = walkingHusk(helper, laneX[i], Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companions[i]);
            EpicFightGameTestSupport.makeItsBlowsHeavy(husk, IMPACT_OF_A_HEAVY_BLOW);
        }
        float healthAtTheStart = rested.getHealth();
        float[] staminaOfTheRestedAfterItsFirstBlock = {-1.0F};
        float[] healthOfTheRestedAtItsFirstBlock = {0.0F};
        boolean[] theTiredEverGuarded = {false};
        helper.onEachTick(() -> {
            if (tired.getHealth() == healthAtTheStart) {
                EpicFightGameTestSupport.setStamina(tired, STAMINA_TOO_LOW_FOR_A_HEAVY_BLOW);
            }
            theTiredEverGuarded[0] |= EpicFightGameTestSupport.isGuardUp(tired) || tired.isGuardingWithItsWeapon();
            if (staminaOfTheRestedAfterItsFirstBlock[0] < 0.0F && EpicFightGameTestSupport.blowsBlocked(rested) > 0) {
                staminaOfTheRestedAfterItsFirstBlock[0] = EpicFightGameTestSupport.stamina(rested);
                healthOfTheRestedAtItsFirstBlock[0] = rested.getHealth();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(staminaOfTheRestedAfterItsFirstBlock[0] >= 0.0F, "the rested companion has not blocked the heavy blow yet");
            helper.assertTrue(tired.getHealth() < healthAtTheStart, "the heavy blow has not struck the tired companion yet");
            helper.assertValueEqual(healthOfTheRestedAtItsFirstBlock[0], healthAtTheStart, "health of the rested companion at its first blocked blow");
            helper.assertTrue(staminaOfTheRestedAfterItsFirstBlock[0] < CompanionStamina.MOST - MOST_STAMINA_ONE_BLOCKED_HUSK_BLOW_COSTS,
                    "a heavy blow costs more to block than a husk's ordinary one, but stamina only fell to " + staminaOfTheRestedAfterItsFirstBlock[0]);
            helper.assertFalse(theTiredEverGuarded[0], "no guard is raised against a blow the stamina left cannot pay for");
            helper.assertValueEqual(EpicFightGameTestSupport.blowsBlocked(tired), 0, "blows blocked by the tired companion");
            helper.assertValueEqual(EpicFightGameTestSupport.guardsBroken(tired), 0, "guards broken of the tired companion");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCompanionWithADaggerOrBareHandsCannotGuardAndTakesTheBlow(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity withADagger = standingWithoutGoals(helper, X_OF_THE_LEFT_LANE, Z_WITH_ROOM_BEHIND, epicFightWeapon(helper, "iron_dagger"));
        CompanionEntity bareHanded = standingWithoutGoals(helper, X_OF_THE_RIGHT_LANE, Z_WITH_ROOM_BEHIND, ItemStack.EMPTY);
        CompanionEntity[] companions = {withADagger, bareHanded};
        boolean[] everGuarded = {false};
        for (CompanionEntity companion : companions) {
            companion.setGuardStyle(GuardStyle.GUARD);
            walkingHusk(helper, companion.getX() - helper.absolutePos(BlockPos.ZERO).getX(), Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companion);
        }
        float healthAtTheStart = withADagger.getHealth();
        helper.onEachTick(() -> {
            for (CompanionEntity companion : companions) {
                everGuarded[0] |= EpicFightGameTestSupport.isGuardUp(companion) || companion.isGuardingWithItsWeapon();
            }
        });
        helper.succeedWhen(() -> {
            for (CompanionEntity companion : companions) {
                String holding = companion.getMainHandItem().isEmpty() ? "bare hands" : "a dagger";
                helper.assertTrue(companion.getHealth() < healthAtTheStart, "the husk has not struck the companion with " + holding + " yet");
                helper.assertValueEqual(EpicFightGameTestSupport.blowsBlocked(companion), 0, "blows blocked with " + holding);
                helper.assertValueEqual(EpicFightGameTestSupport.stamina(companion), CompanionStamina.MOST, "stamina of a companion with " + holding);
            }
            helper.assertFalse(everGuarded[0], "neither a dagger nor bare hands raise a guard");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void withBothChosenABlowFromTheFrontIsGuardedAndABlowFromBehindIsDodged(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity struckFromTheFront = standingWithoutGoals(helper, X_OF_THE_LEFT_LANE, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
        CompanionEntity struckFromBehind = standingWithoutGoals(helper, X_OF_THE_RIGHT_LANE, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
        for (CompanionEntity companion : new CompanionEntity[] {struckFromTheFront, struckFromBehind}) {
            companion.setGuardStyle(GuardStyle.GUARD);
            companion.setDodgeStyle(DodgeStyle.STEP);
        }
        walkingHusk(helper, X_OF_THE_LEFT_LANE, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, struckFromTheFront);
        walkingHusk(helper, X_OF_THE_RIGHT_LANE, Z_WITH_ROOM_BEHIND - BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, struckFromBehind);
        float healthAtTheStart = struckFromTheFront.getHealth();
        int[] dodgesWhenTheFirstBlowWasBlocked = {-1};
        int[] blocksWhenTheFirstBlowWasDodged = {-1};
        float[] lowestHealth = {healthAtTheStart};
        int[] tick = {0};
        int[] tickOfTheDodge = {-1};
        helper.onEachTick(() -> {
            tick[0]++;
            if (dodgesWhenTheFirstBlowWasBlocked[0] < 0 && EpicFightGameTestSupport.blowsBlocked(struckFromTheFront) > 0) {
                dodgesWhenTheFirstBlowWasBlocked[0] = EpicFightGameTestSupport.dodgesBegun(struckFromTheFront);
                lowestHealth[0] = Math.min(lowestHealth[0], struckFromTheFront.getHealth());
            }
            if (blocksWhenTheFirstBlowWasDodged[0] < 0 && EpicFightGameTestSupport.dodgesBegun(struckFromBehind) > 0) {
                blocksWhenTheFirstBlowWasDodged[0] = EpicFightGameTestSupport.blowsBlocked(struckFromBehind);
                tickOfTheDodge[0] = tick[0];
            }
            if (tick[0] == tickOfTheDodge[0] + TICKS_A_DODGE_IS_WATCHED) {
                lowestHealth[0] = Math.min(lowestHealth[0], struckFromBehind.getHealth());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(dodgesWhenTheFirstBlowWasBlocked[0] >= 0, "the blow from the front has not been blocked yet");
            helper.assertTrue(tickOfTheDodge[0] >= 0 && tick[0] >= tickOfTheDodge[0] + TICKS_A_DODGE_IS_WATCHED, "the blow from behind has not been dodged yet");
            helper.assertValueEqual(dodgesWhenTheFirstBlowWasBlocked[0], 0, "dodges begun against a blow from the front that the guard stops");
            helper.assertValueEqual(blocksWhenTheFirstBlowWasDodged[0], 0, "blows blocked from behind");
            helper.assertValueEqual(lowestHealth[0], healthAtTheStart, "health of the two companions after their first blow");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCompanionWithNeitherChosenOrOneThatFleesWorksOrRidesNeitherDodgesNorGuards(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        String[] names = {"with neither chosen", "that flees", "that works", "that rides"};
        CompanionEntity[] companions = new CompanionEntity[names.length];
        for (int i = 0; i < companions.length; i++) {
            double x = X_OF_THE_FIRST_OF_FOUR_LANES + i * BLOCKS_BETWEEN_FOUR_LANES;
            companions[i] = standingWithoutGoals(helper, x, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
            if (i > 0) {
                companions[i].setGuardStyle(GuardStyle.GUARD);
                companions[i].setDodgeStyle(DodgeStyle.ROLL);
            }
            walkingHusk(helper, x, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companions[i]);
        }
        companions[1].setEmergencyRetreating(true);
        companions[2].setWorkJobRunning(true);
        Minecart cart = new Minecart(helper.getLevel(), companions[3].getX(), companions[3].getY(), companions[3].getZ());
        helper.getLevel().addFreshEntity(cart);
        helper.assertTrue(companions[3].startRiding(cart, true), "test setup: the companion sits in the minecart");
        float healthAtTheStart = companions[0].getHealth();
        boolean[] everGuarded = {false};
        helper.onEachTick(() -> {
            for (CompanionEntity companion : companions) {
                everGuarded[0] |= EpicFightGameTestSupport.isGuardUp(companion) || companion.isGuardingWithItsWeapon();
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < companions.length; i++) {
                helper.assertTrue(companions[i].getHealth() < healthAtTheStart, "the husk has not struck the companion " + names[i] + " yet");
                helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(companions[i]), 0, "dodges begun by the companion " + names[i]);
                helper.assertValueEqual(EpicFightGameTestSupport.blowsBlocked(companions[i]), 0, "blows blocked by the companion " + names[i]);
                helper.assertValueEqual(EpicFightGameTestSupport.stamina(companions[i]), CompanionStamina.MOST, "stamina of the companion " + names[i]);
            }
            helper.assertFalse(everGuarded[0], "none of the four raises a guard");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void eachWeaponKindThatGuardsBlocksAHusksBlowWithTheGuardAnimationOfThatKind(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        String[] names = {"a sword", "two swords", "a longsword", "a tachi", "an uchigatana", "a greatsword", "a spear in both hands", "an axe"};
        ItemStack[] weapons = {
                new ItemStack(Items.IRON_SWORD),
                new ItemStack(Items.IRON_SWORD),
                epicFightWeapon(helper, "iron_longsword"),
                epicFightWeapon(helper, "iron_tachi"),
                epicFightWeapon(helper, "uchigatana"),
                epicFightWeapon(helper, "iron_greatsword"),
                epicFightWeapon(helper, "iron_spear"),
                new ItemStack(Items.IRON_AXE)
        };
        String[] guardAnimations = {
                "guard_sword_hit", "guard_dualsword_hit", "guard_longsword_hit", "guard_longsword_hit",
                "guard_uchigatana_hit", "guard_greatsword_hit", "guard_spear_hit", "guard_sword_hit"
        };
        CompanionEntity[] companions = new CompanionEntity[weapons.length];
        Mob[] husks = new Mob[weapons.length];
        for (int i = 0; i < weapons.length; i++) {
            double x = X_OF_THE_FIRST_OF_EIGHT_LANES + i * BLOCKS_BETWEEN_EIGHT_LANES;
            companions[i] = standingWithoutGoals(helper, x, Z_WITH_ROOM_BEHIND, weapons[i]);
            companions[i].setGuardStyle(GuardStyle.GUARD);
            husks[i] = walkingHusk(helper, x, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companions[i]);
        }
        companions[1].setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.IRON_SWORD));
        float healthAtTheStart = companions[0].getHealth();
        String[] animationOfTheFirstBlock = new String[weapons.length];
        float[] healthAtTheFirstBlock = new float[weapons.length];
        helper.onEachTick(() -> {
            for (int i = 0; i < companions.length; i++) {
                if (animationOfTheFirstBlock[i] == null && EpicFightGameTestSupport.blowsBlocked(companions[i]) > 0) {
                    animationOfTheFirstBlock[i] = EpicFightGameTestSupport.nameOfTheAnimationPlaying(companions[i]);
                    healthAtTheFirstBlock[i] = companions[i].getHealth();
                }
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < companions.length; i++) {
                helper.assertTrue(animationOfTheFirstBlock[i] != null, "the companion with " + names[i] + " has not blocked a blow yet: its health is "
                        + companions[i].getHealth() + " and its husk is " + companions[i].distanceTo(husks[i]) + " blocks away");
                helper.assertValueEqual(animationOfTheFirstBlock[i], EPIC_FIGHT_NAMESPACE + ":biped/skill/" + guardAnimations[i], "animation of a blocked blow with " + names[i]);
                helper.assertValueEqual(healthAtTheFirstBlock[i], healthAtTheStart, "health of the companion with " + names[i] + " at its first blocked blow");
            }
        });
    }

    @GameTest(template = "empty")
    public static void aStepCarriesItsUserNearlyTwoBlocksAndARollThreeAndAHalf(GameTestHelper helper) {
        if (!epicFightIsActive()) {
            helper.succeed();
            return;
        }
        double step = EpicFightGameTestSupport.blocksAStepBackCarriesItsUser();
        double roll = EpicFightGameTestSupport.blocksARollBackCarriesItsUser();
        helper.assertTrue(step > 1.5D && step < 2.2D, "blocks the ground is checked for before a step, from Epic Fight's own animation: " + step);
        helper.assertTrue(roll > 3.0D && roll < 4.0D, "blocks the ground is checked for before a roll, from Epic Fight's own animation: " + roll);
        helper.succeed();
    }

    private static void assertNear(GameTestHelper helper, float value, float expected, float tolerance, String what) {
        helper.assertTrue(Math.abs(value - expected) <= tolerance, what + ": expected " + expected + " but was " + value);
    }

    private static Mob unarmouredTrainingHusk(GameTestHelper helper, double x, double z) {
        Mob husk = trainingTarget(helper, EntityType.HUSK, x, z);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0.0D);
        return husk;
    }

    private static float damageOfAStrikeAt(CompanionEntity companion, Mob enemy) {
        float before = enemy.getHealth();
        EpicFightGameTestSupport.strikeAsAnAttackMoveDoes(companion, enemy);
        return before - enemy.getHealth();
    }

    private static void holdStaminaAt(CompanionEntity companion, float points) {
        EpicFightGameTestSupport.setStamina(companion, points + 1.0F);
        EpicFightGameTestSupport.spendStamina(companion, 1.0F);
    }

    private static double xOfPassiveLane(int lane) {
        return X_OF_THE_FIRST_OF_FOUR_LANES + (lane % PASSIVE_LANES_IN_A_ROW) * BLOCKS_BETWEEN_PASSIVE_LANES;
    }

    private static double zOfPassiveLane(int lane) {
        return X_OF_THE_FIRST_OF_FOUR_LANES + (lane / PASSIVE_LANES_IN_A_ROW) * BLOCKS_BETWEEN_PASSIVE_LANES;
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aParryingCompanionParriesWithASwordForASixthOfABlockAndBlocksThePlainWayWithAnAxe(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        String[] names = {"a parrying companion with a sword", "a parrying companion with an axe", "a guarding companion with a sword"};
        ItemStack[] weapons = {new ItemStack(Items.IRON_SWORD), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SWORD)};
        GuardStyle[] guards = {GuardStyle.PARRYING, GuardStyle.PARRYING, GuardStyle.GUARD};
        int lanes = names.length;
        CompanionEntity[] companions = new CompanionEntity[lanes];
        for (int i = 0; i < lanes; i++) {
            double x = X_OF_THE_FIRST_OF_FOUR_LANES + i * BLOCKS_BETWEEN_FOUR_LANES;
            companions[i] = standingWithoutGoals(helper, x, Z_WITH_ROOM_BEHIND, weapons[i]);
            companions[i].setGuardStyle(guards[i]);
            walkingHusk(helper, x, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companions[i]);
        }
        float healthAtTheStart = companions[0].getHealth();
        float[] staminaTheFirstBlowCost = {-1.0F, -1.0F, -1.0F};
        int[] parriedByTheFirstBlow = new int[lanes];
        int[] blockedByTheFirstBlow = new int[lanes];
        boolean[] guardUpRightAfterIt = new boolean[lanes];
        String[] animationRightAfterIt = new String[lanes];
        float[] healthRightAfterIt = new float[lanes];
        helper.onEachTick(() -> {
            for (int i = 0; i < lanes; i++) {
                int parried = EpicFightGameTestSupport.blowsParried(companions[i]);
                int blocked = EpicFightGameTestSupport.blowsBlocked(companions[i]);
                if (staminaTheFirstBlowCost[i] >= 0.0F || parried + blocked == 0) {
                    continue;
                }
                staminaTheFirstBlowCost[i] = CompanionStamina.MOST - EpicFightGameTestSupport.stamina(companions[i]);
                parriedByTheFirstBlow[i] = parried;
                blockedByTheFirstBlow[i] = blocked;
                guardUpRightAfterIt[i] = EpicFightGameTestSupport.isGuardUp(companions[i]);
                animationRightAfterIt[i] = EpicFightGameTestSupport.nameOfTheAnimationPlaying(companions[i]);
                healthRightAfterIt[i] = companions[i].getHealth();
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < lanes; i++) {
                helper.assertTrue(staminaTheFirstBlowCost[i] >= 0.0F, names[i] + " has not met its husk's blow yet");
                helper.assertValueEqual(healthRightAfterIt[i], healthAtTheStart, "health of " + names[i] + " right after the blow");
            }
            helper.assertValueEqual(parriedByTheFirstBlow[0], 1, "blows parried with a sword");
            helper.assertValueEqual(blockedByTheFirstBlow[0], 0, "blows blocked the plain way by a parry");
            helper.assertFalse(guardUpRightAfterIt[0], "the guard comes down right after a parry");
            helper.assertTrue(animationRightAfterIt[0].contains("guard_sword_hit_active"), "a parry with a sword plays the parry animation, but it played " + animationRightAfterIt[0]);
            helper.assertValueEqual(parriedByTheFirstBlow[1], 0, "blows parried with an axe");
            helper.assertValueEqual(blockedByTheFirstBlow[1], 1, "blows blocked the plain way with an axe");
            helper.assertValueEqual(animationRightAfterIt[1], EPIC_FIGHT_NAMESPACE + ":biped/skill/guard_sword_hit", "animation of a blow blocked with an axe");
            helper.assertValueEqual(blockedByTheFirstBlow[2], 1, "blows blocked by the guarding companion");
            helper.assertTrue(staminaTheFirstBlowCost[2] > 0.0F, "test setup: a plain block of a husk's blow costs stamina");
            assertNear(helper, staminaTheFirstBlowCost[0], staminaTheFirstBlowCost[2] * SHARE_OF_A_PLAIN_BLOCK_A_PARRY_COSTS, STAMINA_TOLERANCE,
                    "stamina a parry costs, a sixth of the " + staminaTheFirstBlowCost[2] + " a plain block costs");
            assertNear(helper, staminaTheFirstBlowCost[1], staminaTheFirstBlowCost[2], STAMINA_TOLERANCE, "stamina a block with an axe costs a parrying companion");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aParryingCompanionWithASwordParriesAnArrowFromTheFrontThatAGuardingOneTakes(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity parrying = standingWithoutGoals(helper, X_OF_THE_LEFT_LANE, 5.5D, new ItemStack(Items.IRON_SWORD));
        parrying.setGuardStyle(GuardStyle.PARRYING);
        CompanionEntity guarding = standingWithoutGoals(helper, X_OF_THE_RIGHT_LANE, 5.5D, new ItemStack(Items.IRON_SWORD));
        guarding.setGuardStyle(GuardStyle.GUARD);
        float healthAtTheStart = parrying.getHealth();
        int[] tick = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                shootAnArrowAt(helper, parrying);
                shootAnArrowAt(helper, guarding);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tick[0] >= TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ARROW_IS_GIVEN, "the arrows are still on their way");
            helper.assertTrue(guarding.getHealth() < healthAtTheStart, "an arrow hits a companion with the plain guard");
            helper.assertValueEqual(EpicFightGameTestSupport.blowsBlocked(guarding), 0, "arrows blocked by the plain guard");
            helper.assertValueEqual(parrying.getHealth(), healthAtTheStart, "health of a parrying companion an arrow was shot at");
            helper.assertValueEqual(EpicFightGameTestSupport.blowsParried(parrying), 1, "arrows parried with a sword");
            helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(parrying), 0, "dodges begun with no dodge chosen");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aParryingCompanionFightingWithItsOwnGoalsParriesABlow(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = companionWithItsOwnMind(helper, CENTRE, Z_WITH_ROOM_BEHIND);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        companion.setGuardStyle(GuardStyle.PARRYING);
        Mob husk = walkingHuskWhoseBlowsDoNoDamage(helper, CENTRE, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companion);
        companion.setTarget(husk);
        helper.succeedWhen(() -> helper.assertTrue(EpicFightGameTestSupport.blowsParried(companion) > 0,
                "the companion has not parried a blow yet: it blocked " + EpicFightGameTestSupport.blowsBlocked(companion) + " the plain way"));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anImpactGuardBlocksWithAGreatswordForAThirdOfWhatItCostsWithASword(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity withAGreatsword = standingWithoutGoals(helper, X_OF_THE_LEFT_LANE, Z_WITH_ROOM_BEHIND, epicFightWeapon(helper, "iron_greatsword"));
        CompanionEntity withASword = standingWithoutGoals(helper, X_OF_THE_RIGHT_LANE, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
        CompanionEntity[] companions = {withAGreatsword, withASword};
        double[] laneX = {X_OF_THE_LEFT_LANE, X_OF_THE_RIGHT_LANE};
        for (int i = 0; i < companions.length; i++) {
            companions[i].setGuardStyle(GuardStyle.IMPACT_GUARD);
            walkingHusk(helper, laneX[i], Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companions[i]);
        }
        float healthAtTheStart = withASword.getHealth();
        float[] staminaTheFirstBlockCost = {-1.0F, -1.0F};
        float[] healthAtTheFirstBlock = new float[companions.length];
        helper.onEachTick(() -> {
            for (int i = 0; i < companions.length; i++) {
                if (staminaTheFirstBlockCost[i] < 0.0F && EpicFightGameTestSupport.blowsBlocked(companions[i]) > 0) {
                    staminaTheFirstBlockCost[i] = CompanionStamina.MOST - EpicFightGameTestSupport.stamina(companions[i]);
                    healthAtTheFirstBlock[i] = companions[i].getHealth();
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(staminaTheFirstBlockCost[0] >= 0.0F, "the companion with a greatsword has not blocked its husk's blow yet");
            helper.assertTrue(staminaTheFirstBlockCost[1] >= 0.0F, "the companion with a sword has not blocked its husk's blow yet");
            helper.assertTrue(staminaTheFirstBlockCost[1] > 0.0F, "test setup: a block with a sword costs stamina");
            assertNear(helper, staminaTheFirstBlockCost[0], staminaTheFirstBlockCost[1] * SHARE_OF_A_PLAIN_BLOCK_AN_IMPACT_GUARD_BLOCK_COSTS, STAMINA_TOLERANCE,
                    "stamina an impact guard block with a greatsword costs, a third of the " + staminaTheFirstBlockCost[1] + " with a sword");
            for (int i = 0; i < companions.length; i++) {
                helper.assertValueEqual(healthAtTheFirstBlock[i], healthAtTheStart, "health at the first blocked blow in lane " + i);
                helper.assertValueEqual(EpicFightGameTestSupport.heavyBlowsSoftened(companions[i]), 0, "ordinary blows let through at a fifth in lane " + i);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anImpactGuardWithAGreatswordTakesAnArrowAtAFifthOfItsDamage(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity withAnImpactGuard = standingWithoutGoals(helper, X_OF_THE_LEFT_LANE, 5.5D, epicFightWeapon(helper, "iron_greatsword"));
        withAnImpactGuard.setGuardStyle(GuardStyle.IMPACT_GUARD);
        CompanionEntity withAPlainGuard = standingWithoutGoals(helper, X_OF_THE_RIGHT_LANE, 5.5D, epicFightWeapon(helper, "iron_greatsword"));
        withAPlainGuard.setGuardStyle(GuardStyle.GUARD);
        float healthAtTheStart = withAPlainGuard.getHealth();
        int[] tick = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                shootAnArrowAt(helper, withAnImpactGuard);
                shootAnArrowAt(helper, withAPlainGuard);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tick[0] >= TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ARROW_IS_GIVEN, "the arrows are still on their way");
            float takenWhole = healthAtTheStart - withAPlainGuard.getHealth();
            helper.assertTrue(takenWhole > 0.0F, "an arrow hits a companion with the plain guard");
            helper.assertValueEqual(EpicFightGameTestSupport.heavyBlowsSoftened(withAnImpactGuard), 1, "arrows taken on the impact guard");
            helper.assertValueEqual(EpicFightGameTestSupport.blowsBlocked(withAnImpactGuard), 1, "blows blocked by the impact guard");
            assertNear(helper, healthAtTheStart - withAnImpactGuard.getHealth(), takenWhole * DefenceRules.SHARE_OF_THE_DAMAGE_AN_IMPACT_GUARD_LETS_THROUGH,
                    DAMAGE_TOLERANCE, "damage of an arrow on the impact guard, a fifth of the " + takenWhole + " it does unguarded");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anImpactGuardWithAGreatswordIsRaisedBeforeACreeperBlastsAndTakesAFifthOfTheBlast(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        for (int x = 0; x <= FLOOR_SIZE; x++) {
            for (int z = 0; z <= FLOOR_SIZE; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.OBSIDIAN.defaultBlockState());
            }
        }
        CompanionEntity withAnImpactGuard = standingWithoutGoals(helper, FAR_CORNER_NEAR, Z_WITH_ROOM_BEHIND, epicFightWeapon(helper, "iron_greatsword"));
        withAnImpactGuard.setGuardStyle(GuardStyle.IMPACT_GUARD);
        CompanionEntity withAPlainGuard = standingWithoutGoals(helper, FAR_CORNER_FAR, Z_WITH_ROOM_BEHIND, epicFightWeapon(helper, "iron_greatsword"));
        withAPlainGuard.setGuardStyle(GuardStyle.GUARD);
        CompanionEntity[] companions = {withAnImpactGuard, withAPlainGuard};
        double[] laneX = {FAR_CORNER_NEAR, FAR_CORNER_FAR};
        Creeper[] creepers = new Creeper[companions.length];
        float healthAtTheStart = withAPlainGuard.getHealth();
        boolean[] raisedBeforeTheBlast = new boolean[companions.length];
        int[] tick = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                for (int i = 0; i < companions.length; i++) {
                    creepers[i] = withItsOwnMind(helper, EntityType.CREEPER, laneX[i], Z_WITH_ROOM_BEHIND + BLOCKS_A_SWELLING_CREEPER_STANDS_AWAY);
                    creepers[i].setNoAi(true);
                    creepers[i].ignite();
                }
            }
            for (int i = 0; i < companions.length; i++) {
                if (creepers[i] != null && creepers[i].isAlive()) {
                    raisedBeforeTheBlast[i] |= EpicFightGameTestSupport.isGuardUp(companions[i]);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(creepers[0] != null && !creepers[0].isAlive() && !creepers[1].isAlive(), "the creepers have not blasted yet");
            float takenWhole = healthAtTheStart - withAPlainGuard.getHealth();
            helper.assertTrue(takenWhole > 0.0F && withAPlainGuard.isAlive(), "test setup: the blast hurts a companion with the plain guard without defeating it");
            helper.assertFalse(raisedBeforeTheBlast[1], "the plain guard is not raised for a swelling creeper");
            helper.assertTrue(raisedBeforeTheBlast[0], "the impact guard is raised while the creeper swells");
            helper.assertValueEqual(EpicFightGameTestSupport.heavyBlowsSoftened(withAnImpactGuard), 1, "blasts taken on the impact guard");
            assertNear(helper, healthAtTheStart - withAnImpactGuard.getHealth(), takenWhole * DefenceRules.SHARE_OF_THE_DAMAGE_AN_IMPACT_GUARD_LETS_THROUGH,
                    DAMAGE_TOLERANCE * 2.0F, "damage of a blast on the impact guard, a fifth of the " + takenWhole + " it does unguarded");
            assertNear(helper, CompanionStamina.MOST - EpicFightGameTestSupport.stamina(withAnImpactGuard),
                    takenWhole * DefenceRules.STAMINA_EACH_IMPACT_GUARD_BLOCK_IN_A_ROW_ADDS, 3.0F * STAMINA_TOLERANCE,
                    "stamina the blast cost on the impact guard, a fifth of a point for each point of its damage");
        });
    }

    @GameTest(template = "empty")
    public static void eachPassiveGivesItsHealthStaminaDamageAndSpeedAndTakesThemBackWhenItIsUnchosen(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionPassive[] passives = CompanionPassive.values();
        CompanionEntity[] companions = new CompanionEntity[passives.length];
        double[] damageBefore = new double[passives.length];
        double[] speedBefore = new double[passives.length];
        for (int i = 0; i < passives.length; i++) {
            companions[i] = standingWithoutGoals(helper, xOfPassiveLane(i), zOfPassiveLane(i), new ItemStack(Items.IRON_SWORD));
        }
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            for (int i = 0; i < passives.length; i++) {
                damageBefore[i] = companions[i].getAttributeValue(Attributes.ATTACK_DAMAGE);
                speedBefore[i] = companions[i].getAttributeValue(Attributes.ATTACK_SPEED);
                helper.assertValueEqual(companions[i].getPassive(), CompanionPassive.NONE, "the default passive");
                companions[i].setPassive(passives[i]);
            }
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_UNTIL_A_PASSIVE_COUNTS, () -> {
            for (int i = 0; i < passives.length; i++) {
                String with = " with " + passives[i];
                assertNear(helper, companions[i].getMaxHealth(), 20.0F + (float) PassiveRules.healthAddedBy(passives[i]), TOLERANCE, "most health" + with);
                assertNear(helper, EpicFightGameTestSupport.mostStamina(companions[i]), PassiveRules.staminaMostWith(passives[i]), TOLERANCE, "most stamina" + with);
                assertNear(helper, (float) companions[i].getAttributeValue(Attributes.ATTACK_DAMAGE),
                        (float) (damageBefore[i] * (1.0D + PassiveRules.shareOfAttackDamageAddedBy(passives[i]))), TOLERANCE, "attack damage" + with);
                assertNear(helper, (float) companions[i].getAttributeValue(Attributes.ATTACK_SPEED),
                        (float) (speedBefore[i] * (1.0D + PassiveRules.shareOfAttackSpeedAddedBy(passives[i]))), TOLERANCE, "attack speed" + with);
                companions[i].setHealth(companions[i].getMaxHealth());
                companions[i].setPassive(CompanionPassive.NONE);
            }
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + 2 * TICKS_UNTIL_A_PASSIVE_COUNTS, () -> {
            for (int i = 0; i < passives.length; i++) {
                String after = " after " + passives[i] + " was unchosen";
                assertNear(helper, companions[i].getMaxHealth(), 20.0F, TOLERANCE, "most health" + after);
                assertNear(helper, companions[i].getHealth(), 20.0F, TOLERANCE, "health" + after);
                assertNear(helper, EpicFightGameTestSupport.mostStamina(companions[i]), CompanionStamina.MOST, TOLERANCE, "most stamina" + after);
                assertNear(helper, EpicFightGameTestSupport.stamina(companions[i]), CompanionStamina.MOST, TOLERANCE, "stamina" + after);
                assertNear(helper, (float) companions[i].getAttributeValue(Attributes.ATTACK_DAMAGE), (float) damageBefore[i], TOLERANCE, "attack damage" + after);
                assertNear(helper, (float) companions[i].getAttributeValue(Attributes.ATTACK_SPEED), (float) speedBefore[i], TOLERANCE, "attack speed" + after);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aBerserkerAtHalfHealthAttacksAQuarterFasterAndHitsHarderAndASwordmasterSwingsOnlySwordsFaster(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionPassive[] passives = {
                CompanionPassive.NONE, CompanionPassive.BERSERKER, CompanionPassive.SWORDMASTER, CompanionPassive.NONE, CompanionPassive.SWORDMASTER
        };
        Item[] weapons = {Items.IRON_SWORD, Items.IRON_SWORD, Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_AXE};
        CompanionEntity[] companions = new CompanionEntity[passives.length];
        for (int i = 0; i < passives.length; i++) {
            companions[i] = standingWithoutGoals(helper, xOfPassiveLane(i), zOfPassiveLane(i), new ItemStack(weapons[i]));
            companions[i].setPassive(passives[i]);
        }
        Mob husk = unarmouredTrainingHusk(helper, FAR_CORNER_FAR, FAR_CORNER_FAR);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            companions[1].setHealth(companions[1].getMaxHealth() * 0.5F);
            float withASword = EpicFightGameTestSupport.attackSpeedOfTheBody(companions[0]);
            float withAnAxe = EpicFightGameTestSupport.attackSpeedOfTheBody(companions[3]);
            assertNear(helper, EpicFightGameTestSupport.attackSpeedOfTheBody(companions[1]), withASword * 1.25F, TOLERANCE, "attack speed of a berserker at half health");
            assertNear(helper, EpicFightGameTestSupport.attackSpeedOfTheBody(companions[2]),
                    withASword * (1.0F + PassiveRules.SWORDMASTER_SHARE_OF_SPEED), TOLERANCE, "attack speed of a swordmaster with a sword");
            assertNear(helper, EpicFightGameTestSupport.attackSpeedOfTheBody(companions[4]), withAnAxe, TOLERANCE, "attack speed of a swordmaster with an axe");
            float[] damage = new float[2];
            for (int i = 0; i < damage.length; i++) {
                husk.invulnerableTime = 0;
                float before = husk.getHealth();
                husk.hurt(helper.getLevel().damageSources().mobAttack(companions[i]), DAMAGE_OF_A_MEASURED_HIT);
                damage[i] = before - husk.getHealth();
            }
            helper.assertTrue(damage[0] > 0.0F, "test setup: a measured hit hurts the husk");
            assertNear(helper, damage[1], damage[0] * 1.15F, DAMAGE_TOLERANCE, "damage of a berserker at half health, against " + damage[0] + " without a passive");
            companions[1].setHealth(companions[1].getMaxHealth());
            assertNear(helper, EpicFightGameTestSupport.attackSpeedOfTheBody(companions[1]), withASword, TOLERANCE, "attack speed of a berserker at full health");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aBonebreakerHitsTheSameHuskHarderEachTimeAndAnotherHuskNoHarder(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = standingWithoutGoals(helper, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        companion.setPassive(CompanionPassive.BONEBREAKER);
        Mob marked = unarmouredTrainingHusk(helper, CENTRE - 0.5D, CENTRE + 1.5D);
        Mob other = unarmouredTrainingHusk(helper, CENTRE + 0.5D, CENTRE + 1.5D);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            float first = damageOfAStrikeAt(companion, marked);
            helper.assertTrue(first > 0.0F, "test setup: a strike hurts the husk");
            assertNear(helper, damageOfAStrikeAt(companion, marked), first * 1.1F, DAMAGE_TOLERANCE, "damage of the second hit in a row");
            assertNear(helper, damageOfAStrikeAt(companion, marked), first * 1.2F, DAMAGE_TOLERANCE, "damage of the third hit in a row");
            assertNear(helper, damageOfAStrikeAt(companion, other), first, DAMAGE_TOLERANCE, "damage of a hit on another husk");
            assertNear(helper, damageOfAStrikeAt(companion, marked), first * 1.3F, DAMAGE_TOLERANCE, "damage of the fourth hit on the marked husk");
            helper.assertValueEqual(EpicFightGameTestSupport.timesThePassiveTookEffect(companion), 3, "hits the passive made harder");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void vengeanceHitsTheHuskThatHurtTheCompanionHarderAndEveryoneAfterThatHuskIsDefeated(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = standingWithoutGoals(helper, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        companion.setPassive(CompanionPassive.VENGEANCE);
        Mob offender = unarmouredTrainingHusk(helper, CENTRE - 0.5D, CENTRE + 1.5D);
        Mob bystander = unarmouredTrainingHusk(helper, CENTRE + 0.5D, CENTRE + 1.5D);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            float plain = damageOfAStrikeAt(companion, bystander);
            helper.assertTrue(plain > 0.0F, "test setup: a strike hurts the husk");
            assertNear(helper, damageOfAStrikeAt(companion, offender), plain, DAMAGE_TOLERANCE, "damage to a husk that has not hurt the companion");
            companion.invulnerableTime = 0;
            companion.hurt(helper.getLevel().damageSources().mobAttack(offender), 1.0F);
            assertNear(helper, damageOfAStrikeAt(companion, offender), plain * (1.0F + PassiveRules.VENGEANCE_SHARE_OF_DAMAGE), DAMAGE_TOLERANCE,
                    "damage to the husk that hurt the companion");
            assertNear(helper, damageOfAStrikeAt(companion, bystander), plain, DAMAGE_TOLERANCE, "damage to the bystander while the offender lives");
            offender.setHealth(1.0F);
            EpicFightGameTestSupport.strikeAsAnAttackMoveDoes(companion, offender);
            helper.assertFalse(offender.isAlive(), "test setup: the strike defeats the offender");
            assertNear(helper, damageOfAStrikeAt(companion, bystander), plain * (1.0F + PassiveRules.VENGEANCE_SHARE_OF_DAMAGE), DAMAGE_TOLERANCE,
                    "damage to the bystander right after the offender was defeated");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void anAdaptiveSkinTakesLessFromEachHitInARowOfOneKindAndLosesALayerToAnotherKind(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity companion = standingWithoutGoals(helper, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        companion.setPassive(CompanionPassive.ADAPTIVE_SKIN);
        Mob husk = trainingTarget(helper, EntityType.HUSK, CENTRE, CENTRE + 3.0D);
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            float[] shareOfEachMeleeHit = {1.0F, 0.85F, 0.7F, 0.55F, 0.55F};
            for (int hit = 0; hit < shareOfEachMeleeHit.length; hit++) {
                assertNear(helper, damageTakenFrom(companion, helper.getLevel().damageSources().mobAttack(husk)), DAMAGE_OF_A_TEST_BLOW * shareOfEachMeleeHit[hit],
                        DAMAGE_TOLERANCE, "damage of melee hit " + (hit + 1) + " in a row");
            }
            assertNear(helper, damageTakenFrom(companion, helper.getLevel().damageSources().mobProjectile(husk, husk)), DAMAGE_OF_A_TEST_BLOW,
                    DAMAGE_TOLERANCE, "damage of a shot at a skin hardened against melee");
            assertNear(helper, damageTakenFrom(companion, helper.getLevel().damageSources().mobAttack(husk)), DAMAGE_OF_A_TEST_BLOW * 0.7F,
                    DAMAGE_TOLERANCE, "damage of a melee hit after the shot took one layer off");
            helper.succeed();
        });
    }

    private static float damageTakenFrom(CompanionEntity companion, DamageSource blow) {
        companion.setHealth(companion.getMaxHealth());
        companion.invulnerableTime = 0;
        float before = companion.getHealth();
        companion.hurt(blow, DAMAGE_OF_A_TEST_BLOW);
        return before - companion.getHealth();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void enduranceSpendsStaminaWhenHitWhileWindingUpAnAttackAndKeepsTheCompanionFromStaggering(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionEntity enduring = standingWithoutGoals(helper, X_OF_THE_LEFT_LANE, CENTRE, new ItemStack(Items.IRON_SWORD));
        enduring.setPassive(CompanionPassive.ENDURANCE);
        CompanionEntity plain = standingWithoutGoals(helper, X_OF_THE_RIGHT_LANE, CENTRE, new ItemStack(Items.IRON_SWORD));
        CompanionEntity[] companions = {enduring, plain};
        double[] laneX = {X_OF_THE_LEFT_LANE, X_OF_THE_RIGHT_LANE};
        Mob[] dummies = new Mob[companions.length];
        Mob[] attackers = new Mob[companions.length];
        for (int i = 0; i < companions.length; i++) {
            dummies[i] = trainingTarget(helper, EntityType.HUSK, laneX[i], CENTRE + 1.5D);
            attackers[i] = trainingTarget(helper, EntityType.HUSK, laneX[i], CENTRE - 3.0D);
        }
        int[] tick = {0};
        int[] tickOfTheHit = {-1, -1};
        float[] staminaRightAfterTheHit = new float[companions.length];
        boolean[] staggeredAfterTheHit = new boolean[companions.length];
        helper.onEachTick(() -> {
            tick[0]++;
            for (int i = 0; i < companions.length; i++) {
                if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                    companions[i].setTarget(dummies[i]);
                    companions[i].doHurtTarget(dummies[i]);
                }
                if (tickOfTheHit[i] >= 0) {
                    staggeredAfterTheHit[i] |= EpicFightGameTestSupport.isStaggering(companions[i]);
                    continue;
                }
                if (tick[0] > TICKS_UNTIL_EQUIPMENT_COUNTS && EpicFightGameTestSupport.isWindingUpAnAttackMove(companions[i])) {
                    EpicFightGameTestSupport.setStamina(companions[i], 10.0F);
                    EpicFightGameTestSupport.strikeWithAnEpicFightBlow(attackers[i], companions[i], 1.0F);
                    EpicFightGameTestSupport.strikeWithAnEpicFightBlow(attackers[i], companions[i], 1.0F);
                    staminaRightAfterTheHit[i] = EpicFightGameTestSupport.stamina(companions[i]);
                    tickOfTheHit[i] = tick[0];
                }
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < companions.length; i++) {
                helper.assertTrue(tickOfTheHit[i] >= 0 && tick[0] >= tickOfTheHit[i] + TICKS_UNTIL_A_STAGGER_SHOWS + 1,
                        "the companion in lane " + i + " has not been hit while winding up yet");
            }
            helper.assertValueEqual(EpicFightGameTestSupport.timesThePassiveTookEffect(enduring), 1, "times endurance was used by two hits in one wind-up");
            assertNear(helper, staminaRightAfterTheHit[0], 10.0F - PassiveRules.staminaEnduranceSpends(10.0F), TOLERANCE, "stamina right after endurance was used");
            helper.assertFalse(staggeredAfterTheHit[0], "a companion with endurance does not stagger from a hit while winding up");
            helper.assertTrue(staggeredAfterTheHit[1], "test setup: the same hit staggers a companion without a passive");
            assertNear(helper, staminaRightAfterTheHit[1], 10.0F, TOLERANCE, "stamina of the companion without a passive");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDodgeThatAvoidsAHitGivesATechnicianTheStaminaBackAndCatharsisALandedHit(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionPassive[] passives = {CompanionPassive.NONE, CompanionPassive.TECHNICIAN, CompanionPassive.CATHARSIS};
        CompanionEntity[] companions = new CompanionEntity[passives.length];
        Mob[] husks = new Mob[passives.length];
        for (int i = 0; i < passives.length; i++) {
            double x = X_OF_THE_FIRST_OF_FOUR_LANES + i * BLOCKS_BETWEEN_FOUR_LANES;
            companions[i] = standingWithoutGoals(helper, x, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
            companions[i].setDodgeStyle(DodgeStyle.STEP);
            companions[i].setPassive(passives[i]);
            husks[i] = walkingHusk(helper, x, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companions[i]);
        }
        float healthAtTheStart = companions[0].getHealth();
        int[] tick = {0};
        int[] tickOfTheDodge = {-1, -1, -1};
        float[] staminaAWhileAfterTheDodge = {-1.0F, -1.0F, -1.0F};
        int[] hitsAWhileAfterTheDodge = new int[passives.length];
        float[] healthAWhileAfterTheDodge = new float[passives.length];
        helper.onEachTick(() -> {
            tick[0]++;
            for (int i = 0; i < passives.length; i++) {
                if (tickOfTheDodge[i] < 0 && EpicFightGameTestSupport.dodgesBegun(companions[i]) > 0) {
                    tickOfTheDodge[i] = tick[0];
                }
                if (tickOfTheDodge[i] >= 0 && tick[0] == tickOfTheDodge[i] + TICKS_A_DODGE_IS_WATCHED) {
                    staminaAWhileAfterTheDodge[i] = EpicFightGameTestSupport.stamina(companions[i]);
                    hitsAWhileAfterTheDodge[i] = EpicFightGameTestSupport.hitsLandedTowardsTheNextSpecialMove(companions[i]);
                    healthAWhileAfterTheDodge[i] = companions[i].getHealth();
                    husks[i].discard();
                }
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < passives.length; i++) {
                helper.assertTrue(staminaAWhileAfterTheDodge[i] >= 0.0F, "the companion with " + passives[i] + " has not dodged its husk's blow yet");
                helper.assertValueEqual(healthAWhileAfterTheDodge[i], healthAtTheStart, "health after the dodge with " + passives[i]);
            }
            float afterAStep = CompanionStamina.MOST - DefenceRules.STAMINA_A_STEP_COSTS;
            assertNear(helper, staminaAWhileAfterTheDodge[0], afterAStep, TOLERANCE, "stamina after a step without a passive");
            helper.assertValueEqual(hitsAWhileAfterTheDodge[0], 0, "landed hits a dodge gives without a passive");
            assertNear(helper, staminaAWhileAfterTheDodge[1], CompanionStamina.MOST, TOLERANCE, "stamina of a technician after a step that avoided the blow");
            helper.assertValueEqual(hitsAWhileAfterTheDodge[1], 0, "landed hits a dodge gives a technician");
            helper.assertValueEqual(EpicFightGameTestSupport.timesThePassiveTookEffect(companions[1]), 1, "times one dodge paid a technician back");
            assertNear(helper, staminaAWhileAfterTheDodge[2], afterAStep, TOLERANCE, "stamina after a step with catharsis");
            helper.assertValueEqual(hitsAWhileAfterTheDodge[2], PassiveRules.HITS_A_DODGE_OR_A_DEFEAT_COUNTS_AS, "landed hits one dodge gives with catharsis");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void forbiddenStrengthPaysForADodgeWithHealthOnlyWhileAboveHalfHealth(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        String[] names = {"forbidden strength above half health", "forbidden strength at half health", "no passive"};
        CompanionPassive[] passives = {CompanionPassive.FORBIDDEN_STRENGTH, CompanionPassive.FORBIDDEN_STRENGTH, CompanionPassive.NONE};
        CompanionEntity[] companions = new CompanionEntity[passives.length];
        Mob[] husks = new Mob[passives.length];
        for (int i = 0; i < passives.length; i++) {
            double x = X_OF_THE_FIRST_OF_FOUR_LANES + i * BLOCKS_BETWEEN_FOUR_LANES;
            companions[i] = standingWithoutGoals(helper, x, Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_SWORD));
            companions[i].setDodgeStyle(DodgeStyle.STEP);
            companions[i].setPassive(passives[i]);
            husks[i] = walkingHusk(helper, x, Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companions[i]);
        }
        float[] healthBeforeTheBlow = new float[passives.length];
        int[] tick = {0};
        int[] tickOfTheDodge = {-1};
        float[] staminaRightAfterTheDodge = {-1.0F};
        float[] healthAWhileAfterTheDodge = {-1.0F};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                companions[1].setHealth(companions[1].getMaxHealth() * PassiveRules.FORBIDDEN_STRENGTH_SHARE_OF_HEALTH_KEPT);
                for (int i = 0; i < passives.length; i++) {
                    healthBeforeTheBlow[i] = companions[i].getHealth();
                }
            }
            for (int i = 0; i < passives.length; i++) {
                if (EpicFightGameTestSupport.dodgesBegun(companions[i]) == 0 && (tick[0] < TICKS_UNTIL_EQUIPMENT_COUNTS || companions[i].getHealth() == healthBeforeTheBlow[i])) {
                    holdStaminaAt(companions[i], STAMINA_TOO_LOW_FOR_A_STEP);
                }
            }
            if (tickOfTheDodge[0] < 0 && EpicFightGameTestSupport.dodgesBegun(companions[0]) > 0) {
                tickOfTheDodge[0] = tick[0];
                staminaRightAfterTheDodge[0] = EpicFightGameTestSupport.stamina(companions[0]);
            }
            if (tickOfTheDodge[0] >= 0 && tick[0] == tickOfTheDodge[0] + TICKS_A_DODGE_IS_WATCHED) {
                healthAWhileAfterTheDodge[0] = companions[0].getHealth();
                husks[0].discard();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(healthAWhileAfterTheDodge[0] >= 0.0F, "the companion with " + names[0] + " has not dodged yet");
            for (int i = 1; i < passives.length; i++) {
                helper.assertTrue(companions[i].getHealth() < healthBeforeTheBlow[i], "the husk has not struck the companion with " + names[i] + " yet");
                helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(companions[i]), 0, "dodges begun on too little stamina with " + names[i]);
            }
            float healthItCost = DefenceRules.STAMINA_A_STEP_COSTS - STAMINA_TOO_LOW_FOR_A_STEP;
            assertNear(helper, healthAWhileAfterTheDodge[0], healthBeforeTheBlow[0] - healthItCost, TOLERANCE, "health after a step paid for with " + healthItCost + " health");
            assertNear(helper, staminaRightAfterTheDodge[0], 0.0F, TOLERANCE, "stamina right after a step that took all the stamina there was");
            helper.assertValueEqual(EpicFightGameTestSupport.timesThePassiveTookEffect(companions[0]), 1, "dodges paid for with health");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void emergencyEscapeGivesOneFreeDodgeWhenThereIsNoStaminaForIt(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionPassive[] passives = {CompanionPassive.EMERGENCY_ESCAPE, CompanionPassive.NONE};
        double[] laneX = {X_OF_THE_LEFT_LANE, X_OF_THE_RIGHT_LANE};
        CompanionEntity[] companions = new CompanionEntity[passives.length];
        Mob[] husks = new Mob[passives.length];
        for (int i = 0; i < passives.length; i++) {
            companions[i] = standingWithoutGoals(helper, laneX[i], Z_WITH_ROOM_BEHIND, new ItemStack(Items.IRON_AXE));
            companions[i].setDodgeStyle(DodgeStyle.STEP);
            companions[i].setPassive(passives[i]);
            husks[i] = walkingHusk(helper, laneX[i], Z_WITH_ROOM_BEHIND + BLOCKS_AN_ATTACKING_HUSK_STARTS_FROM, companions[i]);
        }
        float healthAtTheStart = companions[0].getHealth();
        int[] tick = {0};
        int[] tickOfTheDodge = {-1};
        float[] healthAWhileAfterTheDodge = {-1.0F};
        helper.onEachTick(() -> {
            tick[0]++;
            for (int i = 0; i < passives.length; i++) {
                if (EpicFightGameTestSupport.dodgesBegun(companions[i]) == 0 && companions[i].getHealth() == healthAtTheStart) {
                    holdStaminaAt(companions[i], 0.0F);
                }
            }
            if (tickOfTheDodge[0] < 0 && EpicFightGameTestSupport.dodgesBegun(companions[0]) > 0) {
                tickOfTheDodge[0] = tick[0];
            }
            if (tickOfTheDodge[0] >= 0 && tick[0] == tickOfTheDodge[0] + TICKS_A_DODGE_IS_WATCHED) {
                healthAWhileAfterTheDodge[0] = companions[0].getHealth();
                husks[0].discard();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(healthAWhileAfterTheDodge[0] >= 0.0F, "the companion with emergency escape has not dodged yet");
            helper.assertTrue(companions[1].getHealth() < healthAtTheStart, "the husk has not struck the companion without a passive yet");
            helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(companions[1]), 0, "dodges begun without stamina and without a passive");
            helper.assertValueEqual(healthAWhileAfterTheDodge[0], healthAtTheStart, "health after the free dodge");
            helper.assertValueEqual(EpicFightGameTestSupport.timesThePassiveTookEffect(companions[0]), 1, "free dodges used");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void emergencyEscapeDodgesAnArrowOutOfASwordAttackThatHoldsACompanionWithoutIt(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionPassive[] passives = {CompanionPassive.EMERGENCY_ESCAPE, CompanionPassive.NONE};
        double[] laneX = {X_OF_THE_LEFT_LANE, X_OF_THE_RIGHT_LANE};
        CompanionEntity[] companions = new CompanionEntity[passives.length];
        Mob[] dummies = new Mob[passives.length];
        for (int i = 0; i < passives.length; i++) {
            companions[i] = standingWithoutGoals(helper, laneX[i], 5.5D, new ItemStack(Items.IRON_SWORD));
            companions[i].setDodgeStyle(DodgeStyle.STEP);
            companions[i].setPassive(passives[i]);
            dummies[i] = trainingTarget(helper, EntityType.HUSK, laneX[i] + 1.5D, 5.5D);
        }
        float healthAtTheStart = companions[0].getHealth();
        float[] staminaRightAfterTheDodge = {-1.0F};
        int[] tick = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == TICKS_UNTIL_EQUIPMENT_COUNTS) {
                for (int i = 0; i < passives.length; i++) {
                    companions[i].setTarget(dummies[i]);
                    helper.assertTrue(companions[i].doHurtTarget(dummies[i]), "test setup: the companion in lane " + i + " begins an attack move");
                    shootAnArrowAt(helper, companions[i], BLOCKS_AN_ARROW_AT_AN_ATTACKING_COMPANION_IS_SHOT_FROM);
                }
            }
            if (staminaRightAfterTheDodge[0] < 0.0F && EpicFightGameTestSupport.dodgesBegun(companions[0]) > 0) {
                staminaRightAfterTheDodge[0] = EpicFightGameTestSupport.stamina(companions[0]);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tick[0] >= TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_AN_ARROW_IS_GIVEN, "the arrows are still on their way");
            helper.assertTrue(companions[1].getHealth() < healthAtTheStart, "an arrow hits a companion held by its own attack");
            helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(companions[1]), 0, "dodges begun out of an attack without a passive");
            helper.assertValueEqual(EpicFightGameTestSupport.dodgesBegun(companions[0]), 1, "dodges begun out of a sword attack with emergency escape");
            helper.assertValueEqual(companions[0].getHealth(), healthAtTheStart, "health of the companion that dodged out of its attack");
            assertNear(helper, staminaRightAfterTheDodge[0], CompanionStamina.MOST - DefenceRules.STAMINA_A_STEP_COSTS, TOLERANCE,
                    "stamina right after a dodge out of an attack, which still costs its stamina");
        });
    }

    @GameTest(template = "empty")
    public static void defeatingAnEnemyGivesAPillagerStaminaBackAndLetsAnAdrenalineFiendRefillAtOnce(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionPassive[] passives = {CompanionPassive.STAMINA_PILLAGER, CompanionPassive.ADRENALINE_FIEND, CompanionPassive.NONE};
        CompanionEntity[] companions = new CompanionEntity[passives.length];
        Mob[] husks = new Mob[passives.length];
        for (int i = 0; i < passives.length; i++) {
            double x = X_OF_THE_FIRST_OF_FOUR_LANES + i * BLOCKS_BETWEEN_FOUR_LANES;
            companions[i] = standingWithoutGoals(helper, x, CENTRE, new ItemStack(Items.IRON_SWORD));
            companions[i].setPassive(passives[i]);
            husks[i] = trainingTarget(helper, EntityType.HUSK, x, CENTRE + 1.5D);
        }
        float[] staminaRightAfterTheDefeat = new float[passives.length];
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            for (int i = 0; i < passives.length; i++) {
                husks[i].setHealth(HEALTH_OF_A_HUSK_ONE_HIT_DEFEATS);
                EpicFightGameTestSupport.setStamina(companions[i], 10.0F);
                EpicFightGameTestSupport.spendStamina(companions[i], 5.0F);
                EpicFightGameTestSupport.strikeAsAnAttackMoveDoes(companions[i], husks[i]);
                helper.assertFalse(husks[i].isAlive(), "test setup: the strike defeats the husk in lane " + i);
                staminaRightAfterTheDefeat[i] = EpicFightGameTestSupport.stamina(companions[i]);
            }
            assertNear(helper, staminaRightAfterTheDefeat[0], 5.0F + PassiveRules.STAMINA_PILLAGER_MOST_GIVEN_BACK, TOLERANCE, "stamina of a pillager right after a defeat");
            assertNear(helper, staminaRightAfterTheDefeat[1], 5.0F, TOLERANCE, "stamina of an adrenaline fiend right after a defeat");
            assertNear(helper, staminaRightAfterTheDefeat[2], 5.0F, TOLERANCE, "stamina without a passive right after a defeat");
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_A_REFILL_IS_WATCHED, () -> {
            helper.assertTrue(EpicFightGameTestSupport.stamina(companions[1]) > 5.0F + TOLERANCE,
                    "an adrenaline fiend's stamina refills at once after a defeat, but it is " + EpicFightGameTestSupport.stamina(companions[1]));
            assertNear(helper, EpicFightGameTestSupport.stamina(companions[2]), 5.0F, TOLERANCE, "stamina without a passive three ticks after spending some");
            assertNear(helper, EpicFightGameTestSupport.stamina(companions[0]), staminaRightAfterTheDefeat[0], TOLERANCE, "stamina of a pillager three ticks after spending some");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDefeatByTheSpecialMoveCountsAsALandedHitWithDeathHarvest(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionPassive[] passives = {CompanionPassive.DEATH_HARVEST, CompanionPassive.NONE};
        double[] laneX = {X_OF_THE_LEFT_LANE, X_OF_THE_RIGHT_LANE};
        CompanionEntity[] companions = new CompanionEntity[passives.length];
        Mob[] husks = new Mob[passives.length];
        for (int i = 0; i < passives.length; i++) {
            companions[i] = armedAndStandingStill(helper, laneX[i], CENTRE, new ItemStack(Items.IRON_SWORD));
            companions[i].setPassive(passives[i]);
            husks[i] = trainingTarget(helper, EntityType.HUSK, laneX[i], CENTRE + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE);
        }
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            for (int i = 0; i < passives.length; i++) {
                husks[i].setHealth(HEALTH_OF_A_HUSK_ONE_HIT_DEFEATS);
                companions[i].setTarget(husks[i]);
                earnASpecialMove(companions[i]);
                strikeSoThatItReels(helper, husks[i]);
                companions[i].doHurtTarget(husks[i]);
                helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(companions[i]), 1, "special moves begun in lane " + i);
            }
        });
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS + TICKS_A_SPECIAL_MOVE_IS_GIVEN, () -> {
            for (int i = 0; i < passives.length; i++) {
                helper.assertFalse(husks[i].isAlive(), "test setup: the special move defeats the husk in lane " + i);
            }
            helper.assertValueEqual(EpicFightGameTestSupport.hitsLandedTowardsTheNextSpecialMove(companions[0]), PassiveRules.HITS_A_DODGE_OR_A_DEFEAT_COUNTS_AS,
                    "landed hits after a special move that defeated one husk, with death harvest");
            helper.assertValueEqual(EpicFightGameTestSupport.hitsLandedTowardsTheNextSpecialMove(companions[1]), 0,
                    "landed hits after a special move that defeated one husk, without a passive");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void hyperVitalityBuysASpecialMoveThatIsNotEarnedForATenthOfItsChargeInStamina(GameTestHelper helper) {
        if (!epicFightDrivesTheFighting()) {
            helper.succeed();
            return;
        }
        layFloor(helper);
        CompanionPassive[] passives = {CompanionPassive.HYPER_VITALITY, CompanionPassive.NONE};
        double[] laneX = {X_OF_THE_LEFT_LANE, X_OF_THE_RIGHT_LANE};
        CompanionEntity[] companions = new CompanionEntity[passives.length];
        Mob[] husks = new Mob[passives.length];
        for (int i = 0; i < passives.length; i++) {
            companions[i] = armedAndStandingStill(helper, laneX[i], CENTRE, new ItemStack(Items.IRON_SWORD));
            companions[i].setPassive(passives[i]);
            husks[i] = trainingTarget(helper, EntityType.HUSK, laneX[i], CENTRE + BLOCKS_TO_A_HUSK_WITHIN_EVERY_SPECIAL_MOVE);
        }
        helper.runAfterDelay(TICKS_UNTIL_EQUIPMENT_COUNTS, () -> {
            for (int i = 0; i < passives.length; i++) {
                float most = EpicFightGameTestSupport.mostStamina(companions[i]);
                EpicFightGameTestSupport.setStamina(companions[i], most);
                companions[i].setTarget(husks[i]);
                strikeSoThatItReels(helper, husks[i]);
                companions[i].doHurtTarget(husks[i]);
            }
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(companions[0]), 1, "special moves bought with no landed hits");
            helper.assertTrue(EpicFightGameTestSupport.nameOfTheMoveUnderWay(companions[0]).contains("sweeping_edge"),
                    "the move bought with a sword is Sweeping Edge, but it was " + EpicFightGameTestSupport.nameOfTheMoveUnderWay(companions[0]));
            assertNear(helper, EpicFightGameTestSupport.stamina(companions[0]),
                    EpicFightGameTestSupport.mostStamina(companions[0]) - PassiveRules.staminaAnUnearnedSpecialMoveCosts(CHARGE_SWEEPING_EDGE_NEEDS), TOLERANCE,
                    "stamina right after buying Sweeping Edge");
            helper.assertValueEqual(EpicFightGameTestSupport.specialMovesBegun(companions[1]), 0, "special moves begun with no landed hits and no passive");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theStaminaShownToClientsIsFullAtRestFallsByWhatIsSpentAndIsFullAgainAfterTheRefillAndThereIsNoneWithoutEpicFight(GameTestHelper helper) {
        layFloor(helper);
        CompanionEntity companion = standingWithoutGoals(helper, CENTRE, CENTRE, new ItemStack(Items.IRON_SWORD));
        if (!epicFightIsActive()) {
            helper.runAfterDelay(TICKS_UNTIL_THE_BODY_HAS_PUBLISHED_ITS_STAMINA, () -> {
                helper.assertValueEqual(companion.getStaminaPercent(), StaminaStrip.NO_STAMINA_PERCENT, "stamina shown without Epic Fight");
                helper.succeed();
            });
            return;
        }
        int[] tick = {0};
        boolean[] sawTheSpentStamina = {false};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == TICKS_UNTIL_THE_BODY_HAS_PUBLISHED_ITS_STAMINA) {
                helper.assertValueEqual(companion.getStaminaPercent(), StaminaStrip.FULL_PERCENT, "stamina shown at rest");
                EpicFightGameTestSupport.spendStamina(companion, STAMINA_SPENT_TO_BE_SHOWN);
            }
            if (tick[0] == TICKS_UNTIL_THE_BODY_HAS_PUBLISHED_ITS_STAMINA + TICKS_UNTIL_SPENT_STAMINA_IS_PUBLISHED) {
                helper.assertValueEqual(companion.getStaminaPercent(), PERCENT_SHOWN_AFTER_SPENDING_SIX_OF_FIFTEEN, "stamina shown after spending six of fifteen");
                helper.assertTrue(StaminaStrip.hasSomethingToShow(companion.getStaminaPercent()), "spent stamina gives the strip something to show");
                sawTheSpentStamina[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(sawTheSpentStamina[0], "the spent stamina has not been looked at yet");
            helper.assertValueEqual(EpicFightGameTestSupport.stamina(companion), CompanionStamina.MOST, "stamina once it has refilled");
            helper.assertValueEqual(companion.getStaminaPercent(), StaminaStrip.FULL_PERCENT, "stamina shown once it has refilled");
        });
    }
}
