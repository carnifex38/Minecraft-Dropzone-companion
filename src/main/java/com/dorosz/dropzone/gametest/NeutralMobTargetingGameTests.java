package com.dorosz.dropzone.gametest;

import java.util.UUID;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.CompanionDefendHomeGoal;
import com.dorosz.dropzone.ai.combat.CompanionHuntHostilesGoal;
import com.dorosz.dropzone.ai.combat.NeutralMobRules;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.HomeDuty;
import com.dorosz.dropzone.entity.ModEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class NeutralMobTargetingGameTests {
    private NeutralMobTargetingGameTests() {}

    private static final int PICK_ATTEMPTS = 400;
    private static final int FLOOR_SIZE = 31;

    private static void layFloor(GameTestHelper helper) {
        for (int x = 0; x <= FLOOR_SIZE; x++) {
            for (int z = 0; z <= FLOOR_SIZE; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
                for (int y = 2; y <= 5; y++) {
                    helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    @SuppressWarnings("removal")
    private static ServerPlayer mockPlayer(GameTestHelper helper) {
        return helper.makeMockServerPlayerInLevel();
    }

    private static CompanionEntity companionOf(GameTestHelper helper, UUID owner, CombatStance stance) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion entity creation failed");
        companion.setUUID(UUID.randomUUID());
        companion.setOwnerUUID(owner);
        BlockPos spot = helper.absolutePos(new BlockPos(4, 2, 10));
        companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        companion.setHomePos(spot, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setStance(stance);
        companion.setTame(true, false);
        companion.setNoAi(true);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static <T extends Mob> T standing(GameTestHelper helper, EntityType<T> type, int x, int z) {
        T mob = type.create(helper.getLevel());
        helper.assertTrue(mob != null, type + " creation failed");
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        if (mob instanceof Piglin piglin) {
            piglin.setImmuneToZombification(true);
        }
        BlockPos spot = helper.absolutePos(new BlockPos(x, 2, z));
        mob.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static Mob firstHunted(CompanionEntity companion, Goal goal) {
        for (int attempt = 0; attempt < PICK_ATTEMPTS; attempt++) {
            if (goal.canUse()) {
                goal.start();
                Mob picked = companion.getTarget() instanceof Mob mob ? mob : null;
                goal.stop();
                companion.setTarget(null);
                return picked;
            }
        }
        return null;
    }

    private static void provokeAgainst(Mob mob, net.minecraft.world.entity.LivingEntity victim) {
        if (mob instanceof Piglin piglin) {
            piglin.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, victim);
        } else {
            mob.setTarget(victim);
        }
    }

    @GameTest(template = "empty")
    public static void anAggressiveCompanionLeavesCalmNeutralMobsAloneAndHuntsTheZombieBeyondThem(GameTestHelper helper) {
        layFloor(helper);
        ServerPlayer owner = mockPlayer(helper);
        CompanionEntity companion = companionOf(helper, owner.getUUID(), CombatStance.AGGRESSIVE);
        Mob enderman = standing(helper, EntityType.ENDERMAN, 7, 10);
        Mob zombifiedPiglin = standing(helper, EntityType.ZOMBIFIED_PIGLIN, 8, 12);
        Mob piglin = standing(helper, EntityType.PIGLIN, 8, 8);
        Mob zombie = standing(helper, EntityType.ZOMBIE, 15, 10);

        helper.runAfterDelay(2, () -> {
            Mob hunted = firstHunted(companion, new CompanionHuntHostilesGoal(companion));
            helper.assertTrue(hunted != null, "the Aggressive companion should still hunt something: the zombie");
            helper.assertTrue(hunted == zombie, "the Aggressive companion hunts the zombie, not a calm neutral mob, but picked " + hunted);
            for (Mob calm : new Mob[] {enderman, zombifiedPiglin, piglin}) {
                helper.assertTrue(calm.getHealth() == calm.getMaxHealth(), calm.getType().getDescriptionId() + " was not touched");
            }
            helper.succeed();
        });
    }

    private static void assertProvokedMobIsHunted(GameTestHelper helper, EntityType<? extends Mob> type, boolean provokeCompanionInstead) {
        layFloor(helper);
        ServerPlayer owner = mockPlayer(helper);
        CompanionEntity companion = companionOf(helper, owner.getUUID(), CombatStance.AGGRESSIVE);
        Mob neutral = standing(helper, type, 8, 10);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(firstHunted(companion, new CompanionHuntHostilesGoal(companion)) == null, "a calm " + type.getDescriptionId() + " is not hunted");
            provokeAgainst(neutral, provokeCompanionInstead ? companion : owner);
            Mob hunted = firstHunted(companion, new CompanionHuntHostilesGoal(companion));
            helper.assertTrue(hunted == neutral, type.getDescriptionId() + " that targets "
                    + (provokeCompanionInstead ? "the companion" : "the owner") + " is hunted, but the pick was " + hunted);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void anEndermanThatTargetsTheOwnerIsHunted(GameTestHelper helper) {
        assertProvokedMobIsHunted(helper, EntityType.ENDERMAN, false);
    }

    @GameTest(template = "empty")
    public static void aZombifiedPiglinThatTargetsTheOwnerIsHunted(GameTestHelper helper) {
        assertProvokedMobIsHunted(helper, EntityType.ZOMBIFIED_PIGLIN, false);
    }

    @GameTest(template = "empty")
    public static void aPiglinThatTargetsTheOwnerIsHunted(GameTestHelper helper) {
        assertProvokedMobIsHunted(helper, EntityType.PIGLIN, false);
    }

    @GameTest(template = "empty")
    public static void anEndermanThatTargetsTheCompanionIsHunted(GameTestHelper helper) {
        assertProvokedMobIsHunted(helper, EntityType.ENDERMAN, true);
    }

    @GameTest(template = "empty")
    public static void anEndermanThatTargetsAnotherCompanionOfTheSameOwnerIsHunted(GameTestHelper helper) {
        layFloor(helper);
        ServerPlayer owner = mockPlayer(helper);
        CompanionEntity companion = companionOf(helper, owner.getUUID(), CombatStance.AGGRESSIVE);
        CompanionEntity sibling = companionOf(helper, owner.getUUID(), CombatStance.PASSIVE);
        sibling.setPos(companion.getX() - 2.0D, companion.getY(), companion.getZ());
        Mob enderman = standing(helper, EntityType.ENDERMAN, 8, 10);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(firstHunted(companion, new CompanionHuntHostilesGoal(companion)) == null, "a calm enderman is not hunted");
            enderman.setTarget(sibling);
            Mob hunted = firstHunted(companion, new CompanionHuntHostilesGoal(companion));
            helper.assertTrue(hunted == enderman, "an enderman that targets the owner's other companion is hunted, but the pick was " + hunted);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aNeutralMobAngryAtAStrangerIsNotHuntedByTheAggressiveGoal(GameTestHelper helper) {
        layFloor(helper);
        ServerPlayer owner = mockPlayer(helper);
        ServerPlayer stranger = mockPlayer(helper);
        helper.assertTrue(!owner.getUUID().equals(stranger.getUUID()), "the two mock players are different people");
        CompanionEntity companion = companionOf(helper, owner.getUUID(), CombatStance.AGGRESSIVE);
        Mob enderman = standing(helper, EntityType.ENDERMAN, 8, 10);
        helper.runAfterDelay(2, () -> {
            enderman.setTarget(stranger);
            helper.assertTrue(firstHunted(companion, new CompanionHuntHostilesGoal(companion)) == null, "an enderman angry at a stranger is not the Aggressive goal's business");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void defendHomeLeavesCalmNeutralMobsAloneAndEngagesProvokedOnes(GameTestHelper helper) {
        layFloor(helper);
        ServerPlayer owner = mockPlayer(helper);
        CompanionEntity companion = companionOf(helper, owner.getUUID(), CombatStance.REACTIVE);
        companion.setDutyEnabled(HomeDuty.DEFEND_HOME, true);
        Mob enderman = standing(helper, EntityType.ENDERMAN, 7, 10);
        Mob piglin = standing(helper, EntityType.PIGLIN, 8, 8);
        Mob zombie = standing(helper, EntityType.ZOMBIE, 13, 10);
        helper.runAfterDelay(2, () -> {
            Mob hunted = firstHunted(companion, new CompanionDefendHomeGoal(companion));
            helper.assertTrue(hunted == zombie, "Defend Home engages the zombie, not a calm neutral mob, but picked " + hunted);
            provokeAgainst(enderman, owner);
            Mob provoked = firstHunted(companion, new CompanionDefendHomeGoal(companion));
            helper.assertTrue(provoked == enderman, "Defend Home engages the enderman once it targets the owner, but picked " + provoked);
            provokeAgainst(enderman, null);
            provokeAgainst(piglin, owner);
            Mob piglinPick = firstHunted(companion, new CompanionDefendHomeGoal(companion));
            helper.assertTrue(piglinPick == piglin, "Defend Home engages the piglin once it targets the owner, but picked " + piglinPick);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void theRuleKnowsNeutralKindsFromPlainHostiles(GameTestHelper helper) {
        Monster zombie = EntityType.ZOMBIE.create(helper.getLevel());
        Monster spider = EntityType.SPIDER.create(helper.getLevel());
        Monster creeper = EntityType.CREEPER.create(helper.getLevel());
        Monster piglinBrute = EntityType.PIGLIN_BRUTE.create(helper.getLevel());
        Monster enderman = EntityType.ENDERMAN.create(helper.getLevel());
        Monster zombifiedPiglin = EntityType.ZOMBIFIED_PIGLIN.create(helper.getLevel());
        Monster piglin = EntityType.PIGLIN.create(helper.getLevel());
        for (Monster mob : new Monster[] {zombie, spider, creeper, piglinBrute, enderman, zombifiedPiglin, piglin}) {
            helper.assertTrue(mob != null, "entity creation failed");
        }
        helper.assertTrue(NeutralMobRules.isNeutralKind(enderman), "an enderman is neutral by the vanilla interface");
        helper.assertTrue(NeutralMobRules.isNeutralKind(zombifiedPiglin), "a zombified piglin is neutral by the vanilla interface");
        helper.assertTrue(NeutralMobRules.isNeutralKind(piglin), "a piglin is neutral because the shipped tag lists it");
        helper.assertFalse(NeutralMobRules.isNeutralKind(zombie), "a zombie is plain hostile");
        helper.assertFalse(NeutralMobRules.isNeutralKind(spider), "a spider is plain hostile");
        helper.assertFalse(NeutralMobRules.isNeutralKind(creeper), "a creeper is plain hostile");
        helper.assertFalse(NeutralMobRules.isNeutralKind(piglinBrute), "a piglin brute is hostile on sight");
        helper.succeed();
    }
}
