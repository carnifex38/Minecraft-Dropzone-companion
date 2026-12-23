package com.dorosz.dropzone.gametest;

import java.util.List;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.CompanionDefendHomeGoal;
import com.dorosz.dropzone.ai.combat.CompanionFinishAttackersGoal;
import com.dorosz.dropzone.ai.combat.CompanionHuntHostilesGoal;
import com.dorosz.dropzone.ai.combat.CompanionOrderedAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionThreatSensor;
import com.dorosz.dropzone.ai.combat.OwnerCredit;
import com.dorosz.dropzone.compat.CombatIntegration;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.HomeDuty;
import com.dorosz.dropzone.homebase.PartyOrders;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class BodyPartCreatureGameTests {
    private BodyPartCreatureGameTests() {}

    private static final int PICK_ATTEMPTS = 400;
    private static final int TICKS_TO_SETTLE = 3;
    private static final int TICKS_BETWEEN_BLOWS_THAT_BOTH_COUNT = 25;
    private static final int TICKS_TO_NOTICE_THE_OWNERS_BLOW = 12;
    private static final int TICKS_TO_WALK_UP_AND_STRIKE = 200;
    private static final int TICKS_FOR_AN_ARROW_TO_LAND = 10;
    private static final double HEAD_HEIGHT_ABOVE_THE_FLOOR = 0.5D;
    private static final int PODIUM_PILLAR_HEIGHT = 4;
    private static final int ROOF_HEIGHT_ABOVE_THE_FLOOR = 3;
    private static final int TICKS_TO_STRIKE_WHAT_IS_ALREADY_IN_REACH = 60;
    private static final float HEALTH_ONE_BLOW_ON_THE_BODY_TAKES = 4.0F;
    private static final List<EntityType<? extends Mob>> HOSTILE_KINDS_THAT_ARE_NOT_MONSTERS = List.of(
            EntityType.ENDER_DRAGON, EntityType.SLIME, EntityType.MAGMA_CUBE, EntityType.PHANTOM,
            EntityType.SHULKER, EntityType.HOGLIN, EntityType.GHAST);

    private static LivingEntity firstPicked(CompanionEntity companion, Goal goal) {
        for (int attempt = 0; attempt < PICK_ATTEMPTS; attempt++) {
            if (goal.canUse()) {
                goal.start();
                LivingEntity picked = companion.getTarget();
                goal.stop();
                companion.setTarget(null);
                return picked;
            }
        }
        return null;
    }

    private static boolean landsAPlainBlow(CompanionEntity companion, LivingEntity target) {
        CombatIntegration installed = CompanionCombat.integration();
        CompanionCombat.install(CombatIntegration.NONE);
        try {
            return companion.doHurtTarget(target);
        } finally {
            CompanionCombat.install(installed);
        }
    }

    private static void turnOn(Mob hostile, LivingEntity victim) {
        if (hostile instanceof Hoglin hoglin) {
            hoglin.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, victim);
        } else {
            hostile.setTarget(victim);
        }
    }

    @GameTest(template = "empty", batch = "bodyPartOrder", timeoutTicks = 100)
    public static void anAttackOrderAimedAtAnyBodyPartOrdersTheAttackOnTheCreatureItBelongsTo(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 4);
        CompanionEntity companion = scene.swordCompanion(owner, 6, 4, CombatStance.PASSIVE);
        EnderDragon dragon = scene.dragonStandingStill(20, 20);
        Zombie zombie = scene.standingStill(EntityType.ZOMBIE, 8, 8);

        helper.runAfterDelay(TICKS_TO_SETTLE, () -> scene.finish(() -> {
            helper.assertTrue(PartyOrders.orderableCreature(dragon.head, owner).filter(creature -> creature == dragon).isPresent(),
                    "aiming at the dragon's head picks the dragon");
            helper.assertTrue(PartyOrders.orderableCreature(dragon, owner).isEmpty(),
                    "the dragon's own box cannot be aimed at, so it is never the thing picked");
            helper.assertTrue(PartyOrders.orderableCreature(zombie, owner).filter(creature -> creature == zombie).isPresent(),
                    "an ordinary creature is still picked as itself");
            helper.assertTrue(PartyOrders.orderableCreature(companion, owner).isEmpty(), "the commander's own companion is never picked");
            helper.assertTrue(PartyOrders.orderableCreature(null, owner).isEmpty(), "aiming at nothing picks nothing");
            for (EnderDragonPart bodyPart : dragon.getSubEntities()) {
                companion.attackOrder().clear();
                PartyOrders.attack(owner, List.of(companion.getId()), bodyPart.getId());
                helper.assertTrue(companion.attackOrder().targetId().filter(dragon.getUUID()::equals).isPresent(),
                        "an attack order aimed at the dragon's " + bodyPart.name + " orders the attack on the dragon");
            }
            companion.attackOrder().clear();
            PartyOrders.attack(owner, List.of(companion.getId()), zombie.getId());
            helper.assertTrue(companion.attackOrder().targetId().filter(zombie.getUUID()::equals).isPresent(),
                    "an attack order aimed at an ordinary creature still orders the attack on it");
        }));
    }

    @GameTest(template = "empty", batch = "bodyPartAssist", timeoutTicks = 200)
    public static void aCompanionJoinsItsOwnerWhoStruckACreatureThroughABodyPart(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 10);
        CompanionEntity defender = scene.swordCompanion(owner, 6, 10, CombatStance.REACTIVE);
        CompanionEntity bystander = scene.swordCompanion(owner, 6, 12, CombatStance.PASSIVE);
        EnderDragon dragon = scene.dragonStandingStill(22, 10);
        scene.hold(dragon.head, 5, HEAD_HEIGHT_ABOVE_THE_FLOOR, 8);

        helper.runAfterDelay(TICKS_TO_SETTLE + TICKS_TO_NOTICE_THE_OWNERS_BLOW, () -> {
            helper.assertTrue(defender.getTarget() == null, "nobody has struck the dragon yet, so the Defensive companion leaves it alone");
            float before = dragon.getHealth();
            owner.attack(dragon.head);
            helper.assertTrue(dragon.getHealth() < before, "test setup: the owner's blow on the head hurts the dragon");
            helper.assertTrue(owner.getLastHurtMob() == null, "test setup: the game does not remember a body part as the owner's last victim");
        });
        helper.runAfterDelay(TICKS_TO_SETTLE + 2 * TICKS_TO_NOTICE_THE_OWNERS_BLOW, () -> scene.finish(() -> {
            helper.assertTrue(defender.getTarget() == dragon,
                    "the Defensive companion joins its owner against the dragon, but targets " + defender.getTarget());
            helper.assertTrue(bystander.getTarget() == null, "the Passive companion still stays out of it, but targets " + bystander.getTarget());
        }));
    }

    @GameTest(template = "empty", batch = "bodyPartCredit", timeoutTicks = 200)
    public static void aCompanionsBlowOnTheEnderDragonCountsAndIsCreditedToItsOwner(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 10);
        CompanionEntity companion = scene.swordCompanion(owner, 10, 10, CombatStance.PASSIVE);
        EnderDragon dragon = scene.dragonStandingStill(14, 10);
        Zombie zombie = scene.standingStill(EntityType.ZOMBIE, 10, 12);

        helper.runAfterDelay(TICKS_TO_SETTLE, () -> scene.finish(() -> {
            float before = dragon.getHealth();
            helper.assertTrue(landsAPlainBlow(companion, dragon), "the blow lands");
            helper.assertTrue(dragon.getHealth() < before,
                    "the companion's blow takes health off the dragon, but it went from " + before + " to " + dragon.getHealth());
            helper.assertTrue(dragon.getKillCredit() == owner, "the blow is credited to the companion's owner, but the credit is " + dragon.getKillCredit());

            helper.assertTrue(landsAPlainBlow(companion, zombie), "the blow on the zombie lands");
            helper.assertTrue(zombie.getLastHurtByMob() == companion,
                    "a blow on an ordinary creature stays in the companion's own name, but is in the name of " + zombie.getLastHurtByMob());
        }));
    }

    @GameTest(template = "empty", batch = "bodyPartArrow", timeoutTicks = 200)
    public static void aCompanionsArrowThatHitsTheEnderDragonCountsAndIsCreditedToItsOwner(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 10);
        CompanionEntity companion = scene.archer(owner, 6, 10, CombatStance.PASSIVE);
        EnderDragon dragon = scene.dragonStandingStill(24, 10);
        scene.hold(dragon.head, 12, HEAD_HEIGHT_ABOVE_THE_FLOOR, 10);
        Zombie zombie = scene.standingStill(EntityType.ZOMBIE, 10, 14);

        helper.runAfterDelay(TICKS_TO_SETTLE, () -> {
            Arrow atTheZombie = new Arrow(helper.getLevel(), companion, new ItemStack(Items.ARROW), null);
            helper.assertFalse(OwnerCredit.creditToTheOwner(atTheZombie, zombie), "an arrow at an ordinary creature is not credited to the owner");
            helper.assertTrue(atTheZombie.getOwner() == companion, "an arrow at an ordinary creature stays the companion's own");

            Arrow atTheDragon = new Arrow(helper.getLevel(), companion, new ItemStack(Items.ARROW), null);
            Vec3 head = dragon.head.getBoundingBox().getCenter();
            atTheDragon.setPos(head.x - 2.0D, head.y, head.z);
            atTheDragon.shoot(1.0D, 0.0D, 0.0D, 1.6F, 0.0F);
            scene.add(atTheDragon);
        });
        helper.runAfterDelay(TICKS_TO_SETTLE + TICKS_FOR_AN_ARROW_TO_LAND, () -> scene.finish(() -> {
            helper.assertTrue(dragon.getHealth() < dragon.getMaxHealth(),
                    "the companion's arrow takes health off the dragon, but its health is " + dragon.getHealth());
            helper.assertTrue(dragon.getKillCredit() == owner, "the arrow is credited to the companion's owner, but the credit is " + dragon.getKillCredit());
            helper.assertTrue(companion.ownerStrikes().recent(helper.getLevel()).isEmpty(),
                    "a companion's own arrow is not remembered as a blow struck by its owner");
        }));
    }

    @GameTest(template = "empty", batch = "bodyPartReach", timeoutTicks = 200)
    public static void meleeReachOnACreatureMadeOfBodyPartsIsMeasuredToTheNearestPart(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 10);
        CompanionEntity companion = scene.swordCompanion(owner, 10, 10, CombatStance.PASSIVE);
        EnderDragon dragon = scene.dragonStandingStill(14, 10);
        EnderDragonPart head = dragon.head;
        EnderDragonPart body = dragon.getSubEntities()[2];
        float[] healthLostThroughTheHead = new float[1];

        helper.runAfterDelay(TICKS_TO_SETTLE, () -> {
            helper.assertTrue(companion.getBoundingBox().intersects(dragon.getBoundingBox()),
                    "test setup: the companion stands inside the dragon's own 16 block box");
            helper.assertFalse(companion.isWithinMeleeAttackRange(dragon), "standing in the dragon's box with no body part near is not in reach");
            scene.hold(head, 16, HEAD_HEIGHT_ABOVE_THE_FLOOR, 10);
            helper.assertFalse(companion.isWithinMeleeAttackRange(dragon), "a body part six blocks away is not in reach");
            scene.hold(head, 12, HEAD_HEIGHT_ABOVE_THE_FLOOR, 10);
            helper.assertTrue(companion.isWithinMeleeAttackRange(dragon), "a body part two blocks away is in reach");
            helper.assertTrue(companion.bodyPartInReach(dragon).filter(part -> part == head).isPresent(), "the part in reach is the head");
            helper.assertTrue(companion.canSeeToStrike(dragon), "nothing stands between the companion and the head");

            float before = dragon.getHealth();
            helper.assertTrue(landsAPlainBlow(companion, dragon), "the blow on the head lands");
            healthLostThroughTheHead[0] = before - dragon.getHealth();
            helper.assertTrue(healthLostThroughTheHead[0] > 0.0F, "the blow on the head takes health off the dragon");
        });
        helper.runAfterDelay(TICKS_TO_SETTLE + TICKS_BETWEEN_BLOWS_THAT_BOTH_COUNT, () -> scene.finish(() -> {
            scene.hold(head, 16, HEAD_HEIGHT_ABOVE_THE_FLOOR, 10);
            scene.hold(body, 8, HEAD_HEIGHT_ABOVE_THE_FLOOR, 10);
            helper.assertTrue(companion.bodyPartInReach(dragon).filter(part -> part == body).isPresent(), "the part in reach is now the body");
            float before = dragon.getHealth();
            helper.assertTrue(landsAPlainBlow(companion, dragon), "the blow on the body lands");
            float healthLostThroughTheBody = before - dragon.getHealth();
            helper.assertTrue(healthLostThroughTheBody > 0.0F, "the blow on the body takes health off the dragon");
            helper.assertTrue(healthLostThroughTheHead[0] > 2.0F * healthLostThroughTheBody,
                    "the blow lands on the part that is in reach: the head takes the full blow (" + healthLostThroughTheHead[0]
                            + ") and the body about a quarter (" + healthLostThroughTheBody + ")");
        }));
    }

    @GameTest(template = "empty", batch = "bodyPartHiddenEye", timeoutTicks = 200)
    public static void aCompanionStrikesABodyPartItCanSeeWhileTheCreaturesOwnEyeIsHidden(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 10);
        CompanionEntity companion = scene.swordCompanion(owner, 10, 10, CombatStance.PASSIVE);
        companion.setNoAi(true);
        EnderDragon dragon = scene.dragonStandingStill(14, 10);
        scene.hold(dragon.head, 12, HEAD_HEIGHT_ABOVE_THE_FLOOR, 10);
        for (int x = 7; x <= 18; x++) {
            for (int z = 7; z <= 13; z++) {
                scene.bedrock(x, ROOF_HEIGHT_ABOVE_THE_FLOOR, z);
            }
        }

        helper.runAfterDelay(TICKS_TO_SETTLE, () -> {
            helper.assertFalse(companion.hasLineOfSight(dragon), "test setup: the roof hides the dragon's own eye from the companion");
            helper.assertTrue(companion.distanceToSqr(dragon) > 9.0D, "test setup: the dragon's own middle is beyond reach");
            helper.assertTrue(companion.canSeeToStrike(dragon), "the head under the roof can be seen and struck");
            helper.assertTrue(new CompanionThreatSensor(companion).canReachByMelee(dragon),
                    "a creature with a body part in reach counts as one a sword can get at, whether or not its own eye can be seen");
            companion.setNoAi(false);
            companion.attackOrder().issue(dragon.getUUID(), helper.getLevel().getGameTime() + CompanionOrderedAttackGoal.ORDER_DURATION_TICKS);
        });
        helper.runAfterDelay(TICKS_TO_SETTLE + TICKS_TO_STRIKE_WHAT_IS_ALREADY_IN_REACH, () -> scene.finish(() -> {
            helper.assertFalse(companion.hasLineOfSight(dragon), "test setup: the companion stayed under the roof");
            helper.assertTrue(dragon.getHealth() < dragon.getMaxHealth(),
                    "the companion struck the head it could see, but the dragon's health is " + dragon.getHealth());
        }));
    }

    @GameTest(template = "empty", batch = "bodyPartWalkUp", timeoutTicks = 400)
    public static void aCompanionOrderedOntoTheDragonWalksUpToItsNearestBodyPartAndHurtsIt(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 16);
        CompanionEntity companion = scene.swordCompanion(owner, 6, 16, CombatStance.PASSIVE);
        EnderDragon dragon = scene.dragonStandingStill(24, 16);
        Entity[] bodyParts = dragon.getSubEntities();
        scene.hold(bodyParts[0], 17, HEAD_HEIGHT_ABOVE_THE_FLOOR, 16);
        scene.hold(bodyParts[1], 20, HEAD_HEIGHT_ABOVE_THE_FLOOR, 16);
        scene.hold(bodyParts[2], 24, HEAD_HEIGHT_ABOVE_THE_FLOOR, 16);

        helper.runAfterDelay(TICKS_TO_SETTLE, () -> PartyOrders.attack(owner, List.of(companion.getId()), dragon.head.getId()));
        helper.runAfterDelay(TICKS_TO_SETTLE + TICKS_TO_WALK_UP_AND_STRIKE, () -> scene.finish(() -> {
            helper.assertTrue(companion.getTarget() == dragon, "the ordered companion is fighting the dragon, but targets " + companion.getTarget());
            helper.assertTrue(dragon.getHealth() < dragon.getMaxHealth(),
                    "the ordered companion walked up and took health off the dragon, but its health is " + dragon.getHealth()
                            + " and the companion stands " + Math.sqrt(companion.distanceToSqr(dragon.head)) + " blocks from the head");
            helper.assertTrue(dragon.getKillCredit() == owner, "the fight is credited to the owner, but the credit is " + dragon.getKillCredit());
        }));
    }

    @GameTest(template = "empty", batch = "bodyPartPillar", timeoutTicks = 400)
    public static void anAggressiveCompanionPicksADragonSittingOnAPillarAndStrikesItsBodyFromBelow(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 16);
        CompanionEntity companion = scene.swordCompanion(owner, 6, 16, CombatStance.AGGRESSIVE);
        companion.setNoAi(true);
        EnderDragon dragon = scene.dragonSittingStillOnAPillar(16, 16, PODIUM_PILLAR_HEIGHT);
        scene.hold(dragon.getSubEntities()[2], 16, PODIUM_PILLAR_HEIGHT, 16);

        helper.runAfterDelay(TICKS_TO_SETTLE, () -> {
            Path toTheDragon = companion.getNavigation().createPath(dragon, 0);
            helper.assertTrue(toTheDragon != null && !toTheDragon.canReach(), "test setup: no route leads onto the pillar the dragon sits on");
            LivingEntity hunted = firstPicked(companion, new CompanionHuntHostilesGoal(companion));
            helper.assertTrue(hunted == dragon, "the dragon on its pillar counts as one a sword can get at, but the companion picked " + hunted);
            helper.assertFalse(companion.isWithinMeleeAttackRange(dragon), "test setup: the companion starts out of reach");
            companion.setNoAi(false);
        });
        helper.runAfterDelay(TICKS_TO_SETTLE + TICKS_TO_WALK_UP_AND_STRIKE, () -> scene.finish(() -> {
            helper.assertTrue(companion.getTarget() == dragon, "the Aggressive companion is fighting the dragon, but targets " + companion.getTarget());
            helper.assertTrue(dragon.getHealth() < dragon.getMaxHealth() - HEALTH_ONE_BLOW_ON_THE_BODY_TAKES,
                    "the companion walked up beside the pillar and struck the body above it more than once, but the dragon's health is " + dragon.getHealth()
                            + " and the companion stands " + Math.sqrt(companion.distanceToSqr(dragon)) + " blocks from it");
        }));
    }

    @GameTest(template = "empty", batch = "bodyPartHunt", timeoutTicks = 200)
    public static void anAggressiveCompanionHuntsEveryHostileKindNotOnlyMonsters(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 16);
        CompanionEntity companion = scene.swordCompanion(owner, 6, 16, CombatStance.AGGRESSIVE);
        companion.setNoAi(true);

        helper.runAfterDelay(TICKS_TO_SETTLE, () -> scene.finish(() -> {
            Mob cow = scene.standingStill(EntityType.COW, 12, 14);
            helper.assertTrue(firstPicked(companion, new CompanionHuntHostilesGoal(companion)) == null, "a cow is not hunted");
            for (EntityType<? extends Mob> kind : HOSTILE_KINDS_THAT_ARE_NOT_MONSTERS) {
                Mob hostile = scene.standingStill(kind, 14, 16);
                LivingEntity hunted = firstPicked(companion, new CompanionHuntHostilesGoal(companion));
                helper.assertTrue(hunted == hostile, "an Aggressive companion hunts " + kind.getDescriptionId() + ", but picked " + hunted);

                turnOn(hostile, companion);
                LivingEntity finished = firstPicked(companion, new CompanionFinishAttackersGoal(companion));
                helper.assertTrue(finished == hostile, "a companion finishes " + kind.getDescriptionId() + " that targets it, but picked " + finished);
                scene.remove(hostile);
            }
            helper.assertTrue(cow.isAlive(), "the cow was left alone");
        }));
    }

    @GameTest(template = "empty", batch = "bodyPartDefendHome", timeoutTicks = 200)
    public static void aHomeCompanionDefendsItsHomeFromEveryHostileKindNotOnlyMonsters(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(4, 16);
        CompanionEntity companion = scene.swordCompanion(owner, 6, 16, CombatStance.REACTIVE);
        companion.setHomePos(scene.at(6, 16), helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setDutyEnabled(HomeDuty.DEFEND_HOME, true);
        companion.setNoAi(true);

        helper.runAfterDelay(TICKS_TO_SETTLE, () -> scene.finish(() -> {
            helper.assertTrue(firstPicked(companion, new CompanionDefendHomeGoal(companion)) == null, "with nothing hostile near, nothing is picked");
            for (EntityType<? extends Mob> kind : HOSTILE_KINDS_THAT_ARE_NOT_MONSTERS) {
                Mob hostile = scene.standingStill(kind, 14, 16);
                LivingEntity picked = firstPicked(companion, new CompanionDefendHomeGoal(companion));
                helper.assertTrue(picked == hostile, "a Home companion defends its home from " + kind.getDescriptionId() + ", but picked " + picked);
                scene.remove(hostile);
            }
        }));
    }
}
