package com.dorosz.dropzone.gametest;

import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.CompanionOrderedAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionSteering;
import com.dorosz.dropzone.ai.formation.FormationResolver;
import com.dorosz.dropzone.ai.hazard.DangerZone;
import com.dorosz.dropzone.ai.hazard.DangerZones;
import com.dorosz.dropzone.ai.pathfinding.ClearGround;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.homebase.CompanionDimensionTravel;
import com.dorosz.dropzone.homebase.CompanionRegistry;
import com.dorosz.dropzone.homebase.HomePositioning;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class DangerZoneGameTests {
    private DangerZoneGameTests() {}

    private static final float FIREBALL_CLOUD_RADIUS = 3.0F;
    private static final float SITTING_BREATH_RADIUS = 5.0F;
    private static final int MIDDLE = 16;
    private static final int SEEN = OpenFloorScene.TICKS_UNTIL_A_NEW_ZONE_IS_SEEN;
    private static final int TICKS_TO_WALK_AROUND = 200;
    private static final int TICKS_WATCHED_AT_THE_EDGE = 160;
    private static final int TICKS_BEFORE_A_NEW_CLOUD_FIRST_HURTS = 20;
    private static final int TICKS_TO_LEAVE_AND_SETTLE = 100;
    private static final int TICKS_FOR_A_FOLLOWER_TO_COME_TO_REST = 40;
    private static final int FOLLOWER_AND_OWNER_THIS_FAR_EITHER_SIDE = 5;
    private static final double FARTHEST_A_WALKER_MOVES_IN_ONE_TICK = 1.0D;
    private static final int TICKS_UNTIL_A_STALLED_RETURN_TO_THE_POST_WOULD_TELEPORT = 300;
    private static final int TICKS_UNTIL_THE_FORMATION_IS_WORKED_OUT_AGAIN = 40;
    private static final float SMALL_CLOUD_RADIUS = 0.5F;
    private static final double TO_THE_EAST_DEGREES = 0.0D;
    private static final int TICKS_OF_SHOOTING = 240;
    private static final int TELEPORTS_TRIED = 12;
    private static final double TOLERANCE = 0.01D;
    private static final double CLOSE_ENOUGH_TO_HAVE_COME_TO_THE_EDGE = 4.0D;

    private static final class Watch {
        private int ticksInside;
        private float lowestHealth = Float.MAX_VALUE;
        private Vec3 lastSeenAt;
        private double longestMoveInOneTick;

        private void over(GameTestHelper helper, CompanionEntity companion, AreaEffectCloud cloud) {
            this.over(helper, companion, new AreaEffectCloud[] {cloud});
        }

        private void over(GameTestHelper helper, CompanionEntity companion, AreaEffectCloud[] cloudOnceItExists) {
            helper.onEachTick(() -> {
                AreaEffectCloud cloud = cloudOnceItExists[0];
                if (!companion.isAlive()) {
                    return;
                }
                this.lowestHealth = Math.min(this.lowestHealth, companion.getHealth());
                if (this.lastSeenAt != null) {
                    this.longestMoveInOneTick = Math.max(this.longestMoveInOneTick, companion.position().distanceTo(this.lastSeenAt));
                }
                this.lastSeenAt = companion.position();
                if (cloud != null && cloud.tickCount >= TICKS_BEFORE_A_NEW_CLOUD_FIRST_HURTS && OpenFloorScene.isInside(cloud, companion)) {
                    this.ticksInside++;
                }
            });
        }

        private void assertNeverHurt(GameTestHelper helper, CompanionEntity companion, String who) {
            helper.assertTrue(this.ticksInside == 0, who + " was never inside the cloud once it could hurt, but was for " + this.ticksInside + " ticks");
            helper.assertTrue(this.lowestHealth == companion.getMaxHealth(),
                    who + " never lost health, but dropped to " + this.lowestHealth + " of " + companion.getMaxHealth());
            helper.assertFalse(companion.isAwayRecovering(), who + " was not defeated");
        }

        private void assertWalkedEveryStep(GameTestHelper helper, String who) {
            helper.assertTrue(this.longestMoveInOneTick <= FARTHEST_A_WALKER_MOVES_IN_ONE_TICK,
                    who + " walked the whole way and was not teleported, but moved " + this.longestMoveInOneTick + " blocks in one tick");
        }
    }

    private static double nearestStepTo(AreaEffectCloud cloud, Path path) {
        double nearest = Double.MAX_VALUE;
        for (int index = 0; index < path.getNodeCount(); index++) {
            BlockPos step = path.getNodePos(index);
            double dx = step.getX() + 0.5D - cloud.getX();
            double dz = step.getZ() + 0.5D - cloud.getZ();
            nearest = Math.min(nearest, Math.sqrt(dx * dx + dz * dz));
        }
        return nearest;
    }

    private static Path routeAcross(GameTestHelper helper, OpenFloorScene scene, CompanionEntity companion) {
        Path route = companion.getNavigation().createPath(scene.at(26, MIDDLE), 0);
        helper.assertTrue(route != null && route.canReach(), "there is a route across the floor");
        return route;
    }

    @GameTest(template = "empty", batch = "dangerZoneRoutes", timeoutTicks = 200)
    public static void routesGoAroundAHarmfulCloudAndStraightThroughAHarmlessOne(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(2, 2);
        CompanionEntity companion = scene.swordCompanion(owner, 6, MIDDLE, CombatStance.PASSIVE);
        companion.setNoAi(true);
        double clearOfTheCloud = FIREBALL_CLOUD_RADIUS + DangerZone.ROUTE_MARGIN - TOLERANCE;
        AreaEffectCloud[] cloud = {scene.breathCloud(MIDDLE, MIDDLE, FIREBALL_CLOUD_RADIUS)};

        helper.runAfterDelay(SEEN, () -> {
            helper.assertTrue(DangerZones.isHarmful(cloud[0]), "dragon breath is harmful");
            double nearest = nearestStepTo(cloud[0], routeAcross(helper, scene, companion));
            helper.assertTrue(nearest >= clearOfTheCloud, "the route keeps clear of the dragon breath, but its nearest step is " + nearest + " from the middle");
            scene.remove(cloud[0]);
        });
        helper.runAfterDelay(2 * SEEN, () -> {
            double nearest = nearestStepTo(cloud[0], routeAcross(helper, scene, companion));
            helper.assertTrue(nearest < 1.0D, "with the cloud gone the route runs straight through where it was, but its nearest step is " + nearest);
            cloud[0] = scene.potionCloud(MIDDLE, MIDDLE, FIREBALL_CLOUD_RADIUS, Potions.POISON);
        });
        helper.runAfterDelay(3 * SEEN, () -> {
            helper.assertTrue(DangerZones.isHarmful(cloud[0]), "a lingering Poison potion is harmful");
            double nearest = nearestStepTo(cloud[0], routeAcross(helper, scene, companion));
            helper.assertTrue(nearest >= clearOfTheCloud, "the route keeps clear of the Poison cloud, but its nearest step is " + nearest + " from the middle");
            scene.remove(cloud[0]);
            cloud[0] = scene.potionCloud(MIDDLE, MIDDLE, FIREBALL_CLOUD_RADIUS, Potions.HEALING);
        });
        helper.runAfterDelay(4 * SEEN, () -> scene.finish(() -> {
            helper.assertFalse(DangerZones.isHarmful(cloud[0]), "a lingering Healing potion is not harmful");
            helper.assertTrue(DangerZones.in(helper.getLevel()).isEmpty(), "a Healing cloud is not a danger zone");
            double nearest = nearestStepTo(cloud[0], routeAcross(helper, scene, companion));
            helper.assertTrue(nearest < 1.0D, "the route runs straight through the Healing cloud, but its nearest step is " + nearest);
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneFromTheEdge", timeoutTicks = 100)
    public static void aRoutePlannedFromTheVeryEdgeOfACloudGoesAroundItNotThroughIt(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(2, 2);
        CompanionEntity companion = scene.swordCompanion(owner, MIDDLE + 4, MIDDLE, CombatStance.PASSIVE);
        companion.setNoAi(true);
        AreaEffectCloud cloud = scene.breathCloud(MIDDLE, MIDDLE, FIREBALL_CLOUD_RADIUS);

        helper.runAfterDelay(SEEN, () -> scene.finish(() -> {
            helper.assertTrue(DangerZones.reachesCell(helper.getLevel(), companion.blockPosition()),
                    "test setup: the companion stands on a block that routes keep clear of");
            helper.assertTrue(DangerZones.around(companion).isEmpty(), "test setup: the companion is not in the cloud, so nothing makes it leave");
            Path route = companion.getNavigation().createPath(scene.at(MIDDLE - 6, MIDDLE), 0);
            helper.assertTrue(route != null && route.canReach(), "there is a route to the far side of the cloud");
            double nearest = nearestStepTo(cloud, route);
            helper.assertTrue(nearest > FIREBALL_CLOUD_RADIUS,
                    "a route planned from the edge stays out of the cloud, but its nearest step is " + nearest + " from the middle");
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneWalkAround", timeoutTicks = 400)
    public static void aFollowerWalksAroundDragonBreathToReachItsOwner(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(MIDDLE - FOLLOWER_AND_OWNER_THIS_FAR_EITHER_SIDE, MIDDLE);
        AreaEffectCloud cloud = scene.breathCloud(MIDDLE, MIDDLE, FIREBALL_CLOUD_RADIUS);
        CompanionEntity companion = scene.swordCompanion(owner, MIDDLE + FOLLOWER_AND_OWNER_THIS_FAR_EITHER_SIDE, MIDDLE, CombatStance.PASSIVE);
        companion.setNoAi(true);
        Watch watch = new Watch();
        watch.over(helper, companion, cloud);

        helper.runAfterDelay(SEEN, () -> companion.setNoAi(false));
        helper.runAfterDelay(SEEN + TICKS_TO_WALK_AROUND, () -> scene.finish(() -> {
            watch.assertNeverHurt(helper, companion, "the follower");
            watch.assertWalkedEveryStep(helper, "the follower");
            double fromOwner = companion.distanceTo(owner);
            helper.assertTrue(fromOwner <= 4.5D, "the follower reached its owner on the far side of the cloud, but stands " + fromOwner + " blocks away");
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneOwnerInside", timeoutTicks = 400)
    public static void aFollowerWaitsAtTheEdgeWhileItsOwnerStandsInDragonBreath(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(MIDDLE, MIDDLE);
        AreaEffectCloud cloud = scene.breathCloud(MIDDLE, MIDDLE, FIREBALL_CLOUD_RADIUS);
        CompanionEntity companion = scene.swordCompanion(owner, 26, MIDDLE, CombatStance.PASSIVE);
        companion.setNoAi(true);
        Watch watch = new Watch();
        watch.over(helper, companion, cloud);

        helper.runAfterDelay(SEEN, () -> companion.setNoAi(false));
        helper.runAfterDelay(SEEN + TICKS_WATCHED_AT_THE_EDGE, () -> scene.finish(() -> {
            watch.assertNeverHurt(helper, companion, "the follower");
            double fromTheMiddle = OpenFloorScene.blocksFromTheMiddleOf(cloud, companion);
            helper.assertTrue(fromTheMiddle <= FIREBALL_CLOUD_RADIUS + CLOSE_ENOUGH_TO_HAVE_COME_TO_THE_EDGE,
                    "the follower came up to the edge of the cloud, but stands " + fromTheMiddle + " blocks from its middle");
        }));
    }

    private static void assertLeavesACloudThatLandsOnIt(GameTestHelper helper, CompanionMode mode, int ownerX, int companionX, int ticksWatched) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(ownerX, MIDDLE);
        CompanionEntity companion = scene.swordCompanion(owner, companionX, MIDDLE, CombatStance.PASSIVE);
        companion.setMode(mode);
        AreaEffectCloud[] cloud = new AreaEffectCloud[1];
        Watch watch = new Watch();
        watch.over(helper, companion, cloud);

        helper.runAfterDelay(TICKS_FOR_A_FOLLOWER_TO_COME_TO_REST, () -> {
            cloud[0] = scene.breathCloud(MIDDLE, MIDDLE, FIREBALL_CLOUD_RADIUS);
            helper.assertTrue(OpenFloorScene.isInside(cloud[0], companion), "test setup: the cloud landed over the companion");
            helper.assertTrue(companion.getNavigation().isDone(), "test setup: the companion was at rest when the cloud landed, going nowhere by itself");
        });
        helper.runAfterDelay(TICKS_FOR_A_FOLLOWER_TO_COME_TO_REST + ticksWatched, () -> scene.finish(() -> {
            watch.assertNeverHurt(helper, companion, "the companion in " + mode + " mode");
            double fromTheMiddle = OpenFloorScene.blocksFromTheMiddleOf(cloud[0], companion);
            helper.assertTrue(fromTheMiddle >= FIREBALL_CLOUD_RADIUS + DangerZone.BODY_MARGIN,
                    "the companion in " + mode + " mode walked out of the cloud, but stands " + fromTheMiddle + " blocks from its middle");
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneLeaveFollowing", timeoutTicks = 300)
    public static void aFollowerLeavesDragonBreathThatLandsOnIt(GameTestHelper helper) {
        assertLeavesACloudThatLandsOnIt(helper, CompanionMode.FOLLOW, MIDDLE + 4, MIDDLE + 2, TICKS_TO_LEAVE_AND_SETTLE);
    }

    @GameTest(template = "empty", batch = "dangerZoneLeaveStaying", timeoutTicks = 500)
    public static void aCompanionToldToStayLeavesDragonBreathThatLandsOnItAndIsNotPutBackOnItsPost(GameTestHelper helper) {
        assertLeavesACloudThatLandsOnIt(helper, CompanionMode.STAY, 9, 14, TICKS_UNTIL_A_STALLED_RETURN_TO_THE_POST_WOULD_TELEPORT);
    }

    @GameTest(template = "empty", batch = "dangerZoneClearGround", timeoutTicks = 100)
    public static void groundInADangerZoneIsNotClearGroundForStraightLineWalking(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(2, 2);
        CompanionEntity companion = scene.swordCompanion(owner, 6, MIDDLE, CombatStance.PASSIVE);
        companion.setNoAi(true);
        AreaEffectCloud cloud = scene.breathCloud(MIDDLE, MIDDLE, FIREBALL_CLOUD_RADIUS);
        BlockPos inTheMiddle = scene.at(MIDDLE, MIDDLE);
        BlockPos oneBlockBeyondTheEdge = scene.at(MIDDLE - 4, MIDDLE);
        BlockPos twoBlocksBeyondTheEdge = scene.at(MIDDLE - 5, MIDDLE);

        helper.runAfterDelay(SEEN, () -> scene.finish(() -> {
            ClearGround ground = new ClearGround(companion);
            ground.startLooking(helper.getLevel().getGameTime());
            helper.assertFalse(ground.isClear(inTheMiddle.getX(), inTheMiddle.getY(), inTheMiddle.getZ()), "the middle of the cloud is not clear ground");
            helper.assertFalse(ground.isClear(oneBlockBeyondTheEdge.getX(), oneBlockBeyondTheEdge.getY(), oneBlockBeyondTheEdge.getZ()),
                    "the block beside the cloud's edge is not clear ground");
            helper.assertTrue(ground.isClear(twoBlocksBeyondTheEdge.getX(), twoBlocksBeyondTheEdge.getY(), twoBlocksBeyondTheEdge.getZ()),
                    "two blocks beyond the edge the ground is clear");
            ground.stopLooking();
            scene.remove(cloud);
            ground.startLooking(helper.getLevel().getGameTime());
            helper.assertTrue(ground.isClear(inTheMiddle.getX(), inTheMiddle.getY(), inTheMiddle.getZ()), "with the cloud gone the same ground is clear again");
            ground.stopLooking();
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneBackOff", timeoutTicks = 100)
    public static void aCompanionBackingOffNeverPicksAHeadingIntoADangerZone(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(2, 2);
        CompanionEntity companion = scene.swordCompanion(owner, 10, MIDDLE, CombatStance.PASSIVE);
        companion.setNoAi(true);
        Vec3 withNoCloud = CompanionSteering.firstOpenHeading(companion, TO_THE_EAST_DEGREES);
        helper.assertTrue(withNoCloud != null && withNoCloud.x > 0.99D, "with no cloud about, backing off east picks east, but picked " + withNoCloud);
        scene.breathCloud(15, MIDDLE, FIREBALL_CLOUD_RADIUS);

        helper.runAfterDelay(SEEN, () -> scene.finish(() -> {
            Vec3 heading = CompanionSteering.firstOpenHeading(companion, TO_THE_EAST_DEGREES);
            helper.assertTrue(heading != null, "another way to back off is still found");
            helper.assertTrue(heading.x < 0.5D, "with dragon breath to the east, backing off east is not picked, but the heading is " + heading);
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneFormation", timeoutTicks = 200)
    public static void aFollowersFormationSpotIsNeverInADangerZone(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(MIDDLE, 10);
        for (int z = 10; z <= MIDDLE; z++) {
            scene.stand(owner, MIDDLE, z);
            FormationResolver.recordOwnerStep(owner);
        }
        CompanionEntity companion = scene.swordCompanion(owner, MIDDLE, 6, CombatStance.PASSIVE);
        companion.setNoAi(true);
        CompanionRegistry.refresh(companion);
        BlockPos inTheBackRow = scene.at(MIDDLE, MIDDLE - 2);

        helper.runAfterDelay(SEEN, () -> {
            Optional<BlockPos> spot = FormationResolver.targetFor(companion, owner);
            helper.assertTrue(spot.filter(inTheBackRow::equals).isPresent(),
                    "test setup: with no cloud about, the follower's spot is the middle of the back row behind its owner, but is " + spot);
            scene.potionCloud(MIDDLE, MIDDLE - 2, SMALL_CLOUD_RADIUS, Potions.SLOWNESS);
        });
        helper.runAfterDelay(SEEN + TICKS_UNTIL_THE_FORMATION_IS_WORKED_OUT_AGAIN, () -> scene.finish(() -> {
            try {
                Optional<BlockPos> spot = FormationResolver.targetFor(companion, owner);
                helper.assertFalse(spot.filter(inTheBackRow::equals).isPresent(), "the middle of the back row is in the cloud, so it is no longer the follower's spot");
                helper.assertTrue(spot.map(cell -> !DangerZones.reachesCell(helper.getLevel(), cell)).orElse(true),
                        "the follower's spot is clear of the cloud, but is " + spot);
                if (FormationResolver.teleportToSlot(companion, owner)) {
                    helper.assertTrue(DangerZones.around(companion).isEmpty(), "a teleport to the formation spot lands clear of the cloud");
                }
            } finally {
                FormationResolver.forget(owner.getUUID());
            }
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneNoChase", timeoutTicks = 400)
    public static void aSwordCompanionDoesNotChaseItsTargetIntoDragonBreath(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(27, MIDDLE);
        AreaEffectCloud cloud = scene.breathCloud(MIDDLE, MIDDLE, FIREBALL_CLOUD_RADIUS);
        Zombie zombie = scene.standingStill(EntityType.ZOMBIE, MIDDLE, MIDDLE);
        CompanionEntity companion = scene.swordCompanion(owner, 25, MIDDLE, CombatStance.PASSIVE);
        companion.setNoAi(true);
        Watch watch = new Watch();
        watch.over(helper, companion, cloud);

        helper.runAfterDelay(SEEN, () -> {
            companion.setNoAi(false);
            companion.attackOrder().issue(zombie.getUUID(), helper.getLevel().getGameTime() + CompanionOrderedAttackGoal.ORDER_DURATION_TICKS);
        });
        helper.runAfterDelay(SEEN + TICKS_WATCHED_AT_THE_EDGE, () -> scene.finish(() -> {
            watch.assertNeverHurt(helper, companion, "the sword companion");
            double fromTheMiddle = OpenFloorScene.blocksFromTheMiddleOf(cloud, companion);
            helper.assertTrue(fromTheMiddle <= FIREBALL_CLOUD_RADIUS + CLOSE_ENOUGH_TO_HAVE_COME_TO_THE_EDGE,
                    "the sword companion went after its target as far as the edge of the cloud, but stands " + fromTheMiddle + " blocks from its middle");
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneArcher", timeoutTicks = 500)
    public static void anArcherShootsATargetThatStandsInAHarmfulCloudFromOutsideIt(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(27, MIDDLE);
        AreaEffectCloud cloud = scene.potionCloud(MIDDLE, MIDDLE, FIREBALL_CLOUD_RADIUS, Potions.POISON);
        Zombie zombie = scene.standingStill(EntityType.ZOMBIE, MIDDLE, MIDDLE);
        CompanionEntity archer = scene.archer(owner, 25, MIDDLE, CombatStance.PASSIVE);
        archer.setNoAi(true);
        Watch watch = new Watch();
        watch.over(helper, archer, cloud);

        helper.runAfterDelay(SEEN, () -> {
            archer.setNoAi(false);
            archer.attackOrder().issue(zombie.getUUID(), helper.getLevel().getGameTime() + CompanionOrderedAttackGoal.ORDER_DURATION_TICKS);
        });
        helper.runAfterDelay(SEEN + TICKS_OF_SHOOTING, () -> scene.finish(() -> {
            watch.assertNeverHurt(helper, archer, "the archer");
            helper.assertFalse(archer.hasEffect(MobEffects.POISON), "the archer was never poisoned");
            helper.assertTrue(!zombie.isAlive() || zombie.getHealth() < zombie.getMaxHealth(),
                    "the archer hurt the zombie from outside the cloud, but the zombie's health is " + zombie.getHealth());
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneFollowTeleport", timeoutTicks = 200)
    public static void aTeleportToTheOwnerNeverLandsInDragonBreath(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(MIDDLE, MIDDLE);
        CompanionEntity companion = scene.swordCompanion(owner, 30, MIDDLE, CombatStance.PASSIVE);
        companion.setNoAi(true);
        AreaEffectCloud[] cloud = new AreaEffectCloud[1];

        helper.runAfterDelay(SEEN, () -> {
            int landedBesideTheOwner = 0;
            for (int attempt = 0; attempt < TELEPORTS_TRIED; attempt++) {
                scene.stand(companion, 30, MIDDLE);
                double before = companion.distanceTo(owner);
                companion.tryToTeleportToOwner();
                double fromOwner = companion.distanceTo(owner);
                helper.assertTrue(fromOwner == before || fromOwner <= CompanionEntity.FARTHEST_A_TELEPORT_LANDS_FROM_THE_OWNER,
                        "with no cloud about, the game's own teleport either finds no spot or lands beside the owner, but landed " + fromOwner + " blocks away");
                landedBesideTheOwner += fromOwner <= CompanionEntity.FARTHEST_A_TELEPORT_LANDS_FROM_THE_OWNER ? 1 : 0;
            }
            helper.assertTrue(landedBesideTheOwner > 0, "with no cloud about, the game's own teleport still lands beside the owner");
            scene.stand(companion, 30, MIDDLE);
            cloud[0] = scene.breathCloud(MIDDLE, MIDDLE, SITTING_BREATH_RADIUS);
        });
        helper.runAfterDelay(2 * SEEN, () -> {
            for (int attempt = 0; attempt < TELEPORTS_TRIED; attempt++) {
                scene.stand(companion, 30 - attempt, 2 + attempt);
                companion.tryToTeleportToOwner();
                double fromTheMiddle = OpenFloorScene.blocksFromTheMiddleOf(cloud[0], companion);
                helper.assertFalse(companion.lastTeleportToOwnerFailed(), "the teleport to an owner standing in the middle of the cloud still happens");
                helper.assertTrue(fromTheMiddle >= SITTING_BREATH_RADIUS + DangerZone.ROUTE_MARGIN - TOLERANCE,
                        "the teleport lands clear of the cloud its owner stands in, but landed " + fromTheMiddle + " blocks from its middle");
                helper.assertTrue(fromTheMiddle <= SITTING_BREATH_RADIUS + CLOSE_ENOUGH_TO_HAVE_COME_TO_THE_EDGE,
                        "the teleport lands just outside the cloud, but landed " + fromTheMiddle + " blocks from its middle");
            }
            scene.stand(owner, MIDDLE + 7, MIDDLE);
        });
        helper.runAfterDelay(2 * SEEN + 1, () -> scene.finish(() -> {
            for (int attempt = 0; attempt < TELEPORTS_TRIED; attempt++) {
                scene.stand(companion, 2, 2 + 2 * attempt);
                companion.tryToTeleportToOwner();
                double fromTheMiddle = OpenFloorScene.blocksFromTheMiddleOf(cloud[0], companion);
                double fromOwner = companion.distanceTo(owner);
                helper.assertFalse(companion.lastTeleportToOwnerFailed(), "the teleport to an owner standing beside the cloud still happens");
                helper.assertTrue(fromTheMiddle >= SITTING_BREATH_RADIUS + DangerZone.ROUTE_MARGIN - TOLERANCE,
                        "the teleport lands clear of the cloud beside its owner, but landed " + fromTheMiddle + " blocks from its middle");
                helper.assertTrue(fromOwner <= CompanionEntity.FARTHEST_A_TELEPORT_LANDS_FROM_THE_OWNER,
                        "the teleport still lands beside the owner, but landed " + fromOwner + " blocks away");
            }
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneSummon", timeoutTicks = 200)
    public static void summonAndOtherSafeLandingsNeverLandInDragonBreath(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        ServerPlayer owner = scene.owner(MIDDLE, MIDDLE);
        CompanionEntity companion = scene.swordCompanion(owner, 30, 30, CombatStance.PASSIVE);
        companion.setNoAi(true);
        BlockPos wanted = scene.at(MIDDLE, MIDDLE);
        Optional<HomePositioning.StandingSpot> withNoCloud = HomePositioning.resolveSafeStandingSpot(helper.getLevel(), companion, wanted);
        helper.assertTrue(withNoCloud.filter(spot -> spot.cell().equals(wanted)).isPresent(), "with no cloud about, the landing is the spot asked for");
        AreaEffectCloud cloud = scene.breathCloud(MIDDLE, MIDDLE, SITTING_BREATH_RADIUS);

        helper.runAfterDelay(SEEN, () -> scene.finish(() -> {
            for (int dx = -4; dx <= 4; dx += 2) {
                for (int dz = -4; dz <= 4; dz += 2) {
                    BlockPos inside = scene.at(MIDDLE + dx, MIDDLE + dz);
                    Optional<HomePositioning.StandingSpot> landing = HomePositioning.resolveSafeStandingSpot(helper.getLevel(), companion, inside);
                    helper.assertTrue(landing.isPresent(), "a landing is still found for a spot inside the cloud");
                    Vec3 feet = landing.get().position();
                    double fromTheMiddle = Math.sqrt(cloud.distanceToSqr(feet.x, cloud.getY(), feet.z));
                    helper.assertTrue(fromTheMiddle >= SITTING_BREATH_RADIUS + DangerZone.ROUTE_MARGIN - TOLERANCE,
                            "the landing for a spot inside the cloud is clear of it, but is " + fromTheMiddle + " blocks from its middle");
                }
            }
            helper.assertTrue(CompanionDimensionTravel.travelTo(companion, helper.getLevel(), wanted) == companion, "the Summon to the owner still happens");
            double fromTheMiddle = OpenFloorScene.blocksFromTheMiddleOf(cloud, companion);
            helper.assertTrue(fromTheMiddle >= SITTING_BREATH_RADIUS + DangerZone.ROUTE_MARGIN - TOLERANCE,
                    "the Summon lands clear of the cloud its owner stands in, but landed " + fromTheMiddle + " blocks from its middle");
        }));
    }

    @GameTest(template = "empty", batch = "dangerZoneTag", timeoutTicks = 100)
    public static void theDangerZoneEntityTagLoadsAndShipsEmpty(GameTestHelper helper) {
        var tagged = helper.getLevel().registryAccess().registryOrThrow(Registries.ENTITY_TYPE).getTag(DangerZones.ZONE_ENTITY_TYPES);
        helper.assertTrue(tagged.isPresent(), "the dropzone:danger_zones entity type tag loads");
        helper.assertTrue(tagged.get().size() == 0, "the tag ships with nothing in it, but holds " + tagged.get().size() + " entity types");
        helper.succeed();
    }
}
