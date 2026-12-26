package com.dorosz.dropzone.gametest;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.combat.WideSwingTargets;
import com.dorosz.dropzone.ai.CompanionWatchSparringGoal;
import com.dorosz.dropzone.entity.CombatStance;
import net.minecraft.world.entity.ai.goal.Goal;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.sparring.ModSparring;
import com.dorosz.dropzone.sparring.SparringArena;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity;
import com.dorosz.dropzone.sparring.SparringBellBlockEntity.PadView;
import com.dorosz.dropzone.sparring.SparringBellRegistry;
import com.dorosz.dropzone.sparring.SparringDialogue;
import com.dorosz.dropzone.sparring.SparringEngagement;
import com.dorosz.dropzone.sparring.SparringMatchRule;
import com.dorosz.dropzone.sparring.SparringPadBlock;
import com.dorosz.dropzone.sparring.SparringPadSide;
import com.dorosz.dropzone.sparring.SparringRecord;
import com.dorosz.dropzone.sparring.SparringPhase;
import com.dorosz.dropzone.sparring.SparringRules;
import com.dorosz.dropzone.sparring.SparringSpectatorRule;
import com.dorosz.dropzone.sparring.SparringTalents;
import com.dorosz.dropzone.growth.state.GrowthLevels;
import com.dorosz.dropzone.sparring.SparringRules.OutcomeKind;
import com.dorosz.dropzone.sparring.SparringRules.RingResult;
import com.dorosz.dropzone.sparring.SparringYieldEvent;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class SparringBellGameTests {
    private SparringBellGameTests() {}

    private static final int BELL_X = 15;
    private static final int BELL_Z = 15;
    private static final float A_BLOW_NOTHING_SURVIVES = 1000.0F;
    private static final float A_HARDER_BLOW_STILL = 2000.0F;
    private static final int TICKS_FOR_THE_BELL_TO_NOTICE = 3;
    private static final int TICKS_FOR_THE_LOBBY_TO_NOTICE = 25;
    private static final int TICKS_TO_WALK_TO_A_PAD = 60;
    private static final int TICKS_FOR_A_SPECTATOR_TO_ARRIVE_AND_HOP = 600;
    private static final int TICKS_FOR_A_CALLED_FIGHTER_TO_ARRIVE = 380;
    private static final float HEALTH_OF_THE_FIGHTER_MEANT_TO_LOSE = 8.0F;

    private static final class Ring {
        private final GameTestHelper helper;
        private final OpenFloorScene scene;
        private final ServerLevel level;
        private final BlockPos bellPos;
        private final List<BlockPos> blocks = new ArrayList<>();
        private final SparringBellBlockEntity bell;

        private Ring(GameTestHelper helper, int[][] padSpots) {
            this.helper = helper;
            this.scene = new OpenFloorScene(helper);
            this.level = helper.getLevel();
            this.bellPos = this.scene.at(BELL_X, BELL_Z);
            this.level.setBlockAndUpdate(this.bellPos, ModSparring.SPARRING_BELL.get().defaultBlockState());
            this.blocks.add(this.bellPos);
            for (int[] spot : padSpots) {
                BlockPos pad = this.scene.at(spot[0], spot[1]);
                this.level.setBlockAndUpdate(pad, ModSparring.SPARRING_PAD.get().defaultBlockState());
                this.blocks.add(pad);
            }
            helper.assertTrue(this.level.getBlockEntity(this.bellPos) instanceof SparringBellBlockEntity, "test setup: the bell has its block entity");
            this.bell = (SparringBellBlockEntity) this.level.getBlockEntity(this.bellPos);
            this.bell.relinkPads();
            helper.assertValueEqual(this.bell.pads().size(), padSpots.length, "pads the bell linked");
        }

        private static Ring forADuel(GameTestHelper helper) {
            return new Ring(helper, new int[][] {{12, 15}, {18, 15}});
        }

        private static Ring forTeamsOfTwo(GameTestHelper helper) {
            Ring ring = new Ring(helper, new int[][] {{12, 14}, {12, 16}, {18, 14}, {18, 16}});
            ring.helper.assertTrue(ring.bell.setTeamSize(2), "test setup: the board takes teams of two");
            return ring;
        }

        private List<BlockPos> padsOf(int side) {
            List<BlockPos> pads = new ArrayList<>();
            for (PadView pad : this.bell.pads()) {
                if (pad.side() == side && pad.open()) {
                    pads.add(pad.pos());
                }
            }
            return pads;
        }

        private CompanionEntity fighter(ServerPlayer owner, int x, int z, CompanionMode mode, boolean thinks) {
            CompanionEntity companion = this.scene.swordCompanion(owner, x, z, CombatStance.REACTIVE);
            companion.setMode(mode);
            companion.setNoAi(!thinks);
            return companion;
        }

        private void put(ServerPlayer owner, CompanionEntity companion, int side, int padOfThatSide) {
            BlockPos pad = this.padsOf(side).get(padOfThatSide);
            this.helper.assertTrue(this.bell.assign(owner, pad, companion.getUUID()), "test setup: the board takes " + companion.getUUID());
        }

        private PadView padOf(CompanionEntity companion) {
            for (PadView pad : this.bell.pads()) {
                if (pad.fighter() != null && pad.fighter().companionId().equals(companion.getUUID())) {
                    return pad;
                }
            }
            return null;
        }

        private boolean boardIsEmpty() {
            return this.bell.pads().stream().allMatch(pad -> pad.fighter() == null);
        }

        private void knockDown(CompanionEntity victim, CompanionEntity attacker) {
            victim.hurt(this.level.damageSources().mobAttack(attacker), A_BLOW_NOTHING_SURVIVES);
        }

        private void finish(Runnable checks) {
            this.scene.finish(() -> {
                try {
                    checks.run();
                } finally {
                    for (BlockPos block : this.blocks) {
                        this.level.setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
                    }
                }
            });
        }
    }

    private static void assertBackTo(GameTestHelper helper, CompanionEntity companion, CompanionMode mode, String who) {
        helper.assertTrue(!companion.sparring().isEnlisted(), who + " is off the board");
        helper.assertValueEqual(companion.getMode(), mode, "the mode of " + who + " after the match");
    }

    @GameTest(template = "empty", batch = "sparringDuel", timeoutTicks = 2600)
    public static void aDuelEndsWithTheLoserYieldedAtOneHealthAndEveryoneBackInTheirMode(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity red = ring.fighter(owner, 11, 13, CompanionMode.FOLLOW, true);
        CompanionEntity blue = ring.fighter(owner, 19, 13, CompanionMode.WANDER, true);
        CompanionEntity bystander = ring.fighter(owner, 15, 17, CompanionMode.STAY, true);
        Mob villager = ring.scene.standingStill(EntityType.VILLAGER, 15, 13);
        helper.assertTrue(ring.bell.setRestoreHealth(false), "test setup: Restore health is switched off");
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        helper.assertValueEqual(red.getMode(), CompanionMode.STAY, "the mode of a companion waiting on its pad");
        boolean[] rung = new boolean[1];
        boolean[] done = new boolean[1];
        boolean[] fightSeen = new boolean[1];
        int[] entranceTicksSeen = new int[1];
        List<SparringYieldEvent> yields = new ArrayList<>();
        BlockPos bellOfThisDuel = ring.bell.getBlockPos();
        NeoForge.EVENT_BUS.addListener(SparringYieldEvent.class, event -> {
            if (event.bell().equals(bellOfThisDuel)) {
                yields.add(event);
            }
        });

        helper.runAfterDelay(TICKS_TO_WALK_TO_A_PAD, () -> {
            helper.assertTrue(red.isAtStayPost(), "the red fighter walked to its pad, it stands at " + red.position());
            helper.assertTrue(blue.isAtStayPost(), "the blue fighter walked to its pad, it stands at " + blue.position());
            helper.assertTrue(!red.isInSittingPose() && !blue.isInSittingPose(), "fighters stand on their pads");
            helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the only owner on the board rings the bell at once");
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.ENTRANCE, "the phase after the bell");
            helper.assertTrue(!red.sparring().isFighting() && !blue.sparring().isFighting(), "nobody fights before the countdown is over");
            red.setMode(CompanionMode.HOME);
            helper.assertValueEqual(red.getMode(), CompanionMode.STAY, "the mode of a fighter ordered away during the entrance");
            helper.assertTrue(red.sparring().isEnlisted(), "an order during the entrance changes nothing");
            rung[0] = true;
        });
        helper.onEachTick(() -> {
            if (!rung[0] || done[0]) {
                return;
            }
            if (ring.bell.phase() == SparringPhase.ENTRANCE) {
                entranceTicksSeen[0]++;
                helper.assertTrue(red.getTarget() == null && blue.getTarget() == null, "nobody takes a target during the entrance");
                helper.assertTrue(red.isAtStayPost() && blue.isAtStayPost(), "the fighters stay on their pads during the entrance");
                return;
            }
            if (!fightSeen[0]) {
                fightSeen[0] = true;
                helper.assertTrue(entranceTicksSeen[0] >= SparringRules.FIGHT_BEGINS_AT_TICK - 2,
                        "the salute and the three tolls come before the fight, but the entrance took " + entranceTicksSeen[0] + " ticks");
                helper.assertTrue(facesTowards(red, blue) && facesTowards(blue, red), "the fighters face each other when the fight begins");
                blue.setHealth(HEALTH_OF_THE_FIGHTER_MEANT_TO_LOSE);
            }
            for (CompanionEntity fighter : List.of(red, blue)) {
                helper.assertTrue(fighter.isAlive() && fighter.getHealth() >= SparringRules.YIELD_HEALTH,
                        "a fighter never drops below 1 health, but one has " + fighter.getHealth());
            }
            helper.assertTrue(bystander.getTarget() == null, "the bystander companion takes no target in the match");
            if (ring.bell.phase() != SparringPhase.LOBBY) {
                return;
            }
            done[0] = true;
            ring.finish(() -> {
                helper.assertValueEqual(ring.bell.lastOutcome(), SparringRules.Outcome.wonBy(SparringRules.RED), "how the duel ended");
                helper.assertValueEqual(blue.getHealth(), SparringRules.YIELD_HEALTH, "the health of the fighter who yielded");
                helper.assertTrue(blue.isAlive() && !blue.isDeadOrDying(), "the fighter who yielded is alive");
                helper.assertTrue(red.isAlive() && red.getHealth() > SparringRules.YIELD_HEALTH, "the winner is alive and above the yielding line");
                helper.assertTrue(red.getHealth() < red.getMaxHealth(), "the loser landed blows on the winner, whose health is " + red.getHealth());
                helper.assertTrue(ring.boardIsEmpty(), "the board is cleared after the match");
                helper.assertValueEqual(yields.size(), 1, "how many fighters the match reported as yielded");
                SparringYieldEvent yield = yields.get(0);
                helper.assertValueEqual(yield.fighterId(), blue.getUUID(), "the fighter the yield names");
                helper.assertValueEqual(yield.side(), SparringRules.BLUE, "the side the yield names");
                helper.assertValueEqual(yield.cause(), SparringYieldEvent.Cause.KNOCKED_DOWN, "why the fighter yielded");
                helper.assertTrue(yield.broughtDownBy().orElse(null) == red, "the yield names the opponent who landed the last blow");
                assertBackTo(helper, red, CompanionMode.FOLLOW, "the red fighter");
                assertBackTo(helper, blue, CompanionMode.WANDER, "the blue fighter");
                helper.assertTrue(red.getTarget() == null && blue.getTarget() == null, "nobody keeps a target after the match");
                helper.assertValueEqual(bystander.getHealth(), bystander.getMaxHealth(), "the health of the companion beside the ring");
                helper.assertValueEqual(bystander.getMode(), CompanionMode.STAY, "the mode of the companion beside the ring");
                helper.assertValueEqual(villager.getHealth(), villager.getMaxHealth(), "the health of the villager beside the ring");
            });
        });
    }

    @GameTest(template = "empty")
    public static void aFighterIsNeverTakenBelowOneHealthByAnOpponentAHostileOrTheWorld(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        Mob zombie = ring.scene.standingStill(EntityType.ZOMBIE, 15, 12);
        helper.assertTrue(ring.bell.setRestoreHealth(false), "test setup: Restore health is switched off");
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();

        ring.knockDown(red, blue);
        helper.assertValueEqual(red.getHealth(), SparringRules.YIELD_HEALTH, "health after an opponent's blow nothing would survive");
        red.hurt(ring.level.damageSources().magic(), A_HARDER_BLOW_STILL);
        helper.assertValueEqual(red.getHealth(), SparringRules.YIELD_HEALTH, "health after magic nothing would survive");
        blue.hurt(ring.level.damageSources().mobAttack(zombie), A_BLOW_NOTHING_SURVIVES);
        helper.assertValueEqual(blue.getHealth(), SparringRules.YIELD_HEALTH, "health after a zombie's blow nothing would survive");
        helper.assertTrue(red.isAlive() && blue.isAlive(), "both fighters are alive");

        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE, () -> ring.finish(() -> {
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.LOBBY, "the phase once both fighters yielded");
            helper.assertValueEqual(ring.bell.lastOutcome().kind(), OutcomeKind.DRAW, "nobody standing is a draw");
            helper.assertValueEqual(red.getHealth(), SparringRules.YIELD_HEALTH, "health is left alone with Restore health off");
        }));
    }

    @GameTest(template = "empty")
    public static void fightersHurtOnlyTheirOpponentsAndOutsidersCannotHurtFighters(GameTestHelper helper) {
        Ring ring = Ring.forTeamsOfTwo(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        ServerPlayer stranger = ring.scene.owner(17, 22);
        CompanionEntity red = ring.fighter(owner, 12, 14, CompanionMode.WANDER, false);
        CompanionEntity secondRed = ring.fighter(owner, 12, 16, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 14, CompanionMode.WANDER, false);
        CompanionEntity secondBlue = ring.fighter(owner, 18, 16, CompanionMode.WANDER, false);
        CompanionEntity bystander = ring.fighter(owner, 15, 18, CompanionMode.STAY, false);
        Mob villager = ring.scene.standingStill(EntityType.VILLAGER, 15, 13);
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, secondRed, SparringRules.RED, 1);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        ring.put(owner, secondBlue, SparringRules.BLUE, 1);

        helper.assertTrue(red.isAlliedTo(blue), "before the bell every companion of one owner is an ally");
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();
        var sources = ring.level.damageSources();
        ring.finish(() -> {
            helper.assertTrue(!villager.hurt(sources.mobAttack(red), 5.0F), "a fighter's blow does not hurt a villager");
            Arrow arrow = new Arrow(ring.level, red, new ItemStack(Items.ARROW), null);
            helper.assertTrue(!villager.hurt(sources.arrow(arrow, red), 5.0F), "a fighter's arrow does not hurt a villager");
            helper.assertTrue(!villager.hurt(sources.indirectMagic(red, red), 5.0F), "a fighter's spell does not hurt a villager");
            helper.assertTrue(!bystander.hurt(sources.mobAttack(red), 5.0F), "a fighter's blow does not hurt a companion outside the match");
            helper.assertTrue(!secondRed.hurt(sources.mobAttack(red), 5.0F), "a fighter's blow does not hurt its own side");
            helper.assertTrue(!red.hurt(sources.mobAttack(bystander), 5.0F), "a companion outside the match does not hurt a fighter");
            helper.assertTrue(!red.hurt(sources.playerAttack(stranger), 5.0F), "a player does not hurt a fighter");
            helper.assertValueEqual(villager.getHealth(), villager.getMaxHealth(), "the villager's health");
            helper.assertValueEqual(bystander.getHealth(), bystander.getMaxHealth(), "the bystander's health");
            helper.assertValueEqual(red.getHealth(), red.getMaxHealth(), "the red fighter's health");
            helper.assertValueEqual(secondRed.getHealth(), secondRed.getMaxHealth(), "the second red fighter's health");

            helper.assertTrue(blue.hurt(sources.mobAttack(red), 3.0F), "a fighter's blow hurts an opponent");
            helper.assertTrue(blue.getHealth() < blue.getMaxHealth(), "the opponent lost health");

            helper.assertTrue(!red.isAlliedTo(blue), "opponents are not allies while the match runs");
            helper.assertTrue(red.isAlliedTo(secondRed), "fighters of one side stay allies");
            helper.assertTrue(WideSwingTargets.mayCatch(red, blue), "a wide swing may catch an opponent");
            helper.assertTrue(!WideSwingTargets.mayCatch(red, secondRed), "a wide swing never catches the fighter's own side");
            helper.assertTrue(!WideSwingTargets.mayCatch(red, villager), "a wide swing never catches a villager");
            helper.assertTrue(!WideSwingTargets.mayCatch(red, bystander), "a wide swing never catches a companion outside the match");
            helper.assertTrue(!WideSwingTargets.mayCatch(bystander, red), "an outsider's wide swing never catches a fighter");

            bystander.setTarget(red);
            helper.assertTrue(bystander.getTarget() == null, "a companion outside the match cannot target a fighter");
            red.setTarget(bystander);
            helper.assertTrue(red.getTarget() == null, "a fighter cannot target a companion outside the match");
            red.setTarget(secondRed);
            helper.assertTrue(red.getTarget() == null, "a fighter cannot target its own side");
            red.setTarget(blue);
            helper.assertTrue(red.getTarget() == blue, "a fighter targets an opponent");
        });
    }

    @GameTest(template = "empty")
    public static void aMatchOfTwoAgainstTwoEndsOnlyWhenBothFightersOfASideHaveYielded(GameTestHelper helper) {
        Ring ring = Ring.forTeamsOfTwo(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity red = ring.fighter(owner, 12, 14, CompanionMode.WANDER, false);
        CompanionEntity secondRed = ring.fighter(owner, 12, 16, CompanionMode.STAY, false);
        CompanionEntity blue = ring.fighter(owner, 18, 14, CompanionMode.WANDER, false);
        CompanionEntity secondBlue = ring.fighter(owner, 18, 16, CompanionMode.WANDER, false);
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, secondRed, SparringRules.RED, 1);
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.CANNOT_START, "ringing the bell while the blue side is empty");
        ring.put(owner, blue, SparringRules.BLUE, 0);
        ring.put(owner, secondBlue, SparringRules.BLUE, 1);
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();
        blue.hurt(ring.level.damageSources().mobAttack(red), 4.0F);

        ring.knockDown(red, blue);
        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE, () -> {
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.RUNNING, "the phase with one red fighter still standing");
            helper.assertTrue(ring.padOf(red) != null && ring.padOf(red).fighter().yielded(), "the board shows the first red fighter as yielded");
            assertBackTo(helper, red, CompanionMode.WANDER, "the yielded red fighter");
            helper.assertValueEqual(red.getHealth(), red.getMaxHealth(), "Restore health heals a fighter that yielded");
            helper.assertTrue(!red.hurt(ring.level.damageSources().mobAttack(blue), 5.0F), "a fighter that yielded cannot be hurt by a fighter");
            blue.setTarget(red);
            helper.assertTrue(blue.getTarget() == null, "a fighter that yielded cannot be targeted by a fighter");
            ring.knockDown(secondRed, secondBlue);
        });
        helper.runAfterDelay(2 * TICKS_FOR_THE_BELL_TO_NOTICE, () -> ring.finish(() -> {
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.LOBBY, "the phase once the whole red side yielded");
            helper.assertValueEqual(ring.bell.lastOutcome(), SparringRules.Outcome.wonBy(SparringRules.BLUE), "the outcome");
            List<FireworkRocketEntity> rockets = ring.level.getEntitiesOfClass(
                    FireworkRocketEntity.class, new AABB(ring.bell.getBlockPos()).inflate(4.0D, 40.0D, 4.0D),
                    rocket -> rocket.getPersistentData().getBoolean(SparringBellBlockEntity.CELEBRATION_ROCKET_TAG));
            helper.assertTrue(!rockets.isEmpty(), "the bell fires rockets for the winning side");
            float healthBeforeTheRocket = blue.getHealth();
            blue.hurt(ring.level.damageSources().fireworks(rockets.get(0), null), 5.0F);
            helper.assertValueEqual(blue.getHealth(), healthBeforeTheRocket, "the health of a companion caught by a celebration rocket");
            helper.assertTrue(ring.boardIsEmpty(), "the board is cleared after the match");
            assertBackTo(helper, secondRed, CompanionMode.STAY, "the second red fighter");
            helper.assertValueEqual(secondRed.getStayPost().orElse(null), ring.scene.at(12, 16), "the post the second red fighter stays at again");
            assertBackTo(helper, blue, CompanionMode.WANDER, "the blue fighter");
            assertBackTo(helper, secondBlue, CompanionMode.WANDER, "the second blue fighter");
            helper.assertValueEqual(blue.getHealth(), blue.getMaxHealth(), "Restore health heals the winners");
        }));
    }

    @GameTest(template = "empty")
    public static void theBoardAndItsFightersSurviveSavingAndLoading(GameTestHelper helper) {
        Ring ring = Ring.forTeamsOfTwo(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity red = ring.fighter(owner, 12, 14, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 14, CompanionMode.FOLLOW, false);
        ring.finish(() -> {
            BlockPos spare = ring.padsOf(SparringRules.RED).get(1);
            helper.assertTrue(ring.bell.setPadSide(spare, SparringRules.BLUE), "an empty pad moves to the other side");
            helper.assertTrue(ring.bell.setRestoreHealth(false), "Restore health is switched off");
            ring.put(owner, red, SparringRules.RED, 0);
            ring.put(owner, blue, SparringRules.BLUE, 0);

            SparringBellBlockEntity waiting = reloaded(ring);
            helper.assertValueEqual(waiting.pads(), ring.bell.pads(), "the loaded pads, their sides and their fighters");
            helper.assertValueEqual(waiting.teamSize(), 2, "the loaded team size");
            helper.assertTrue(!waiting.restoresHealth(), "the loaded Restore health switch");
            helper.assertValueEqual(waiting.phase(), SparringPhase.LOBBY, "the loaded phase of a waiting board");

            CompanionEntity waitingRed = reloaded(helper, red);
            helper.assertTrue(waitingRed.sparring().isEnlistedAt(ring.bellPos), "a loaded fighter still belongs to its bell");
            helper.assertTrue(!waitingRed.sparring().isFighting(), "a loaded waiting fighter is not fighting");
            helper.assertValueEqual(waitingRed.sparring().modeToReturnTo(), CompanionMode.WANDER, "the mode a loaded fighter returns to");
            helper.assertValueEqual(waitingRed.getMode(), CompanionMode.STAY, "the mode of a loaded waiting fighter");
            helper.assertTrue(!waitingRed.isOrderedToSit(), "a loaded waiting fighter stands");

            helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
            ring.bell.skipTheEntrance();
            SparringBellBlockEntity running = reloaded(ring);
            helper.assertValueEqual(running.phase(), SparringPhase.RUNNING, "the loaded phase of a running match");
            helper.assertValueEqual(running.pads(), ring.bell.pads(), "the loaded pads of a running match");
            CompanionEntity fightingBlue = reloaded(helper, blue);
            helper.assertTrue(fightingBlue.sparring().isFighting(), "a loaded fighter of a running match is fighting");
            helper.assertValueEqual(fightingBlue.sparring().modeToReturnTo(), CompanionMode.FOLLOW, "the mode a loaded fighter returns to");
        });
    }

    @GameTest(template = "empty")
    public static void theArenaDecidesWhichPadsBelongToTheBellAndHowFarAFighterMayGo(GameTestHelper helper) {
        Ring ring = new Ring(helper, new int[][] {{12, 15}, {18, 15}, {20, 20}});
        ServerPlayer owner = ring.scene.owner(15, 22);
        BlockPos cornerPad = ring.scene.at(20, 20);
        CompanionEntity inTheCorner = ring.fighter(owner, 20, 20, CompanionMode.WANDER, false);
        helper.assertValueEqual(ring.bell.arena(), SparringArena.DEFAULT, "the arena of a new bell");
        helper.assertTrue(ring.bell.setTeamSize(2), "test setup: teams of two open the third pad");
        helper.assertTrue(ring.bell.assign(owner, cornerPad, inTheCorner.getUUID()), "test setup: the corner pad takes a companion");

        helper.assertTrue(!ring.bell.setArena(SparringArena.Shape.CIRCLE, SparringArena.MAX_SIZE + 1), "an arena larger than allowed is refused");
        helper.assertTrue(ring.bell.setArena(SparringArena.Shape.CIRCLE, 6), "the arena becomes a circle of six blocks");
        helper.assertValueEqual(ring.bell.pads().size(), 2, "pads inside a circle of six blocks");
        helper.assertTrue(!inTheCorner.sparring().isEnlisted(), "a companion whose pad fell outside the arena is sent back");
        assertBackTo(helper, inTheCorner, CompanionMode.WANDER, "the companion of the corner pad");

        helper.assertTrue(ring.bell.setArena(SparringArena.Shape.SQUARE, 6), "the arena becomes a square of six blocks");
        helper.assertValueEqual(ring.bell.pads().size(), 3, "pads inside a square of six blocks");
        helper.assertTrue(ring.bell.assign(owner, cornerPad, inTheCorner.getUUID()), "the corner pad of a square arena takes a companion");
        helper.assertTrue(inTheCorner.sparring().isInsideTheRing(inTheCorner), "a companion on a corner pad stands inside the square arena");
        helper.assertValueEqual(reloaded(ring).arena(), new SparringArena(SparringArena.Shape.SQUARE, 6), "the arena a saved bell loads with");
        helper.assertValueEqual(reloaded(helper, inTheCorner).sparring().movementReach(), inTheCorner.sparring().movementReach(),
                "the reach a saved fighter loads with");

        helper.assertTrue(ring.bell.setArena(SparringArena.Shape.SQUARE, 4), "the arena shrinks to four blocks");
        helper.assertValueEqual(ring.bell.pads().size(), 2, "pads inside a square of four blocks");
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();
        helper.assertTrue(!ring.bell.setArena(SparringArena.Shape.CIRCLE, 8), "the arena cannot change during a match");
        BlockPos farOutside = ring.scene.at(26, 15);
        blue.teleportTo(farOutside.getX() + 0.5D, farOutside.getY(), farOutside.getZ() + 0.5D);

        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE, () -> ring.finish(() -> {
            helper.assertValueEqual(ring.bell.lastOutcome(), SparringRules.Outcome.wonBy(SparringRules.RED), "a fighter far outside the arena forfeits");
            helper.assertValueEqual(ring.bell.arena(), new SparringArena(SparringArena.Shape.SQUARE, 4), "the arena after the match");
        }));
    }

    @GameTest(template = "empty")
    public static void aMatchGoesOnEachFightersRecordAndTheBellKeepsItsChampion(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        helper.assertTrue(red.getSparringRecord().isEmpty() && ring.bell.champion().isEmpty(), "nothing is on record before the first match");
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the first match");
        ring.bell.skipTheEntrance();
        ring.knockDown(blue, red);

        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE, () -> {
            helper.assertValueEqual(red.getSparringRecord(), new SparringRecord(1, 0, 0, 1, 1), "the winner's record after one match");
            helper.assertValueEqual(blue.getSparringRecord(), new SparringRecord(0, 1, 0, 0, 0), "the loser's record after one match");
            helper.assertValueEqual(ring.bell.champion().orElseThrow().companionId(), red.getUUID(), "the first winner is the bell's champion");
            ring.put(owner, red, SparringRules.RED, 0);
            ring.put(owner, blue, SparringRules.BLUE, 0);
            helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the second match");
            ring.bell.skipTheEntrance();
            ring.knockDown(red, blue);
        });

        helper.runAfterDelay(2 * TICKS_FOR_THE_BELL_TO_NOTICE, () -> ring.finish(() -> {
            helper.assertValueEqual(red.getSparringRecord(), new SparringRecord(1, 1, 0, 0, 1), "a loss ends the streak and keeps the best one");
            helper.assertValueEqual(blue.getSparringRecord(), new SparringRecord(1, 1, 0, 1, 1), "the second winner's record");
            helper.assertValueEqual(ring.bell.champion().orElseThrow().companionId(), red.getUUID(), "an equal tally does not take the title");
            helper.assertValueEqual(reloaded(ring).champion(), ring.bell.champion(), "the champion a saved bell loads with");
            helper.assertValueEqual(reloaded(helper, blue).getSparringRecord(), blue.getSparringRecord(), "the record a saved companion loads with");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void idleCompanionsGatherOutsideTheArenaToWatchAndLeaveWhenTheMatchEnds(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(9, 22);
        ServerPlayer stranger = ring.scene.owner(4, 4);
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        CompanionEntity idle = ring.fighter(owner, 15, 21, CompanionMode.WANDER, true);
        CompanionEntity following = ring.fighter(owner, 13, 21, CompanionMode.FOLLOW, false);
        CompanionEntity someoneElses = ring.fighter(stranger, 17, 21, CompanionMode.WANDER, false);
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        helper.assertTrue(ring.bell.spectators().isEmpty() && !idle.sparring().isWatching(), "nobody watches an empty ring");
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();

        helper.assertValueEqual(ring.bell.spectators(), java.util.Set.of(idle.getUUID()), "the companions called to watch");
        helper.assertTrue(!following.sparring().isWatching() && !someoneElses.sparring().isWatching() && !red.sparring().isWatching(),
                "a follower, another player's companion and a fighter are not called to watch");
        Vec3 spot = idle.sparring().watchSpot().orElseThrow();
        Vec3 fromTheCentre = spot.subtract(Vec3.atBottomCenterOf(ring.bell.arenaCentre()));
        helper.assertTrue(!ring.bell.arena().contains(fromTheCentre.x, fromTheCentre.z, 1.0D), "the watching spot is outside the arena");
        helper.assertTrue(SparringDialogue.cheer(idle, red).orElse("").contains(red.getName().getString()), "a cheer names the fighter who landed the blow");

        boolean[] arrivedAtItsSpot = new boolean[1];
        boolean[] lookedAtAFighterFromItsSpot = new boolean[1];
        boolean[] theMatchWasEnded = new boolean[1];
        Runnable endTheMatch = () -> {
            theMatchWasEnded[0] = true;
            helper.assertTrue(ring.bell.isWatchedBy(idle.getUUID()), "the bell knows its spectator");
            ring.knockDown(blue, red);
            helper.runAfterDelay(TICKS_FOR_THE_LOBBY_TO_NOTICE, () -> ring.finish(() -> {
                helper.assertValueEqual(ring.bell.lastOutcome(), SparringRules.Outcome.wonBy(SparringRules.RED), "the match ended");
                helper.assertTrue(ring.bell.spectators().isEmpty() && !idle.sparring().isWatching(), "the spectators are let go when the match ends");
                helper.assertValueEqual(idle.getMode(), CompanionMode.WANDER, "watching never changed the spectator's mode");
            }));
        };
        helper.onEachTick(() -> {
            if (theMatchWasEnded[0] || !idle.isAlive() || !idle.sparring().isWatching()) {
                return;
            }
            boolean standsAtItsSpot = horizontalDistanceSquared(idle.position(), spot) <= 1.0D;
            arrivedAtItsSpot[0] |= standsAtItsSpot;
            lookedAtAFighterFromItsSpot[0] |= standsAtItsSpot && (looksTowards(idle, red) || looksTowards(idle, blue));
            if (arrivedAtItsSpot[0] && lookedAtAFighterFromItsSpot[0] && idle.sparring().excitedHops() >= 1) {
                endTheMatch.run();
            }
        });
        helper.runAfterDelay(TICKS_FOR_A_SPECTATOR_TO_ARRIVE_AND_HOP, () -> {
            if (theMatchWasEnded[0]) {
                return;
            }
            helper.assertTrue(arrivedAtItsSpot[0], "the spectator walked to its spot, " + idle.position().distanceTo(spot) + " blocks away, at " + idle.position() + " for " + spot
                            + ", path done " + idle.getNavigation().isDone() + ", target " + idle.getTarget() + ", watching " + idle.sparring().isWatching());
            helper.assertTrue(lookedAtAFighterFromItsSpot[0], "the spectator looks at a fighter from its spot");
            helper.assertTrue(idle.sparring().excitedHops() >= 1, "the spectator hopped with excitement while the fight went on");
        });
    }

    private static double horizontalDistanceSquared(Vec3 from, Vec3 to) {
        double x = from.x - to.x;
        double z = from.z - to.z;
        return x * x + z * z;
    }

    private static final int A_MATCH_LONG_ENOUGH_FOR_EVERY_SPECTATOR_TO_ARRIVE = 5;

    @GameTest(template = "empty")
    public static void aGlanceAtSomeoneNearbyCannotTakeASpectatorOffItsWalk(GameTestHelper helper) {
        OpenFloorScene scene = new OpenFloorScene(helper);
        CompanionEntity companion = scene.swordCompanion(scene.owner(9, 22), 12, 15, CombatStance.REACTIVE);
        helper.assertFalse(new CompanionWatchSparringGoal(companion).getFlags().contains(Goal.Flag.LOOK),
                "the watching goal must not need the look flag: a higher look goal would stop it and let the companion wander into the arena");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void spectatorsSprintToTheirSpotsRoundTheOutsideOfTheArena(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(9, 22);
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        java.util.List<CompanionEntity> crowd = new java.util.ArrayList<>();
        for (int x = 11; x <= 19; x += 2) {
            crowd.add(ring.fighter(owner, x, 25, CompanionMode.WANDER, true));
            crowd.add(ring.fighter(owner, x, 26, CompanionMode.WANDER, true));
        }
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        helper.assertTrue(ring.bell.setMatchRule(A_MATCH_LONG_ENOUGH_FOR_EVERY_SPECTATOR_TO_ARRIVE), "test setup: a points match that outlasts the walk");
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();
        helper.assertValueEqual(ring.bell.spectators().size(), crowd.size(), "every idle companion is called to watch");

        Vec3 centre = Vec3.atBottomCenterOf(ring.bell.arenaCentre());
        boolean someSpotIsOnTheFarSide = crowd.stream()
                .anyMatch(spectator -> spectator.sparring().watchSpot().orElseThrow().z < centre.z - ring.bell.arena().edge());
        helper.assertTrue(someSpotIsOnTheFarSide, "test setup: a spectator has a spot on the far side of the arena");
        boolean[] someoneSprinted = new boolean[1];
        boolean[] finished = new boolean[1];
        String[] walkedThroughTheArena = new String[1];
        java.util.Map<CompanionEntity, java.util.ArrayDeque<String>> trails = new java.util.HashMap<>();
        helper.onEachTick(() -> {
            if (finished[0]) {
                return;
            }
            if (ring.bell.phase() != SparringPhase.RUNNING) {
                finished[0] = true;
                helper.fail("test setup: the match ended before every spectator had arrived");
                return;
            }
            boolean everyoneArrived = true;
            for (CompanionEntity spectator : crowd) {
                Vec3 fromTheCentre = spectator.position().subtract(centre);
                java.util.ArrayDeque<String> trail = trails.computeIfAbsent(spectator, ignored -> new java.util.ArrayDeque<>());
                trail.addLast(String.format(java.util.Locale.ROOT, "(%.1f,%.1f%s%s)", fromTheCentre.x, fromTheCentre.z, spectator.isSprinting() ? " s" : "", spectator.hurtTime > 0 ? " hurt" : "")
                        + (spectator.getTarget() != null ? "T=" + spectator.getTarget().getClass().getSimpleName() : "")
                        + spectator.goalSelector.getAvailableGoals().stream().filter(net.minecraft.world.entity.ai.goal.WrappedGoal::isRunning)
                                .map(goal -> goal.getGoal().getClass().getSimpleName().replace("Companion", "").replace("Goal", ""))
                                .filter(name -> !name.contains("Social") && !name.contains("Bark") && !name.contains("Speech"))
                                .collect(java.util.stream.Collectors.joining("+", "[", "]")));
                if (trail.size() > 12) {
                    trail.removeFirst();
                }
                if (walkedThroughTheArena[0] == null && ring.bell.arena().contains(fromTheCentre.x, fromTheCentre.z, 0.0D)) {
                    walkedThroughTheArena[0] = "a spectator walked through the arena at " + fromTheCentre + " on its way to "
                            + spectator.sparring().watchSpot().orElseThrow().subtract(centre) + " trail " + String.join("", trail);
                }
                someoneSprinted[0] |= spectator.isSprinting();
                everyoneArrived &= horizontalDistanceSquared(spectator.position(), spectator.sparring().watchSpot().orElseThrow()) <= 1.0D;
            }
            if (everyoneArrived || walkedThroughTheArena[0] != null) {
                finished[0] = true;
                ring.finish(() -> {
                    helper.assertTrue(walkedThroughTheArena[0] == null, String.valueOf(walkedThroughTheArena[0]));
                    helper.assertTrue(someoneSprinted[0], "a spectator sprinted on the way to its spot");
                    helper.assertTrue(crowd.stream().noneMatch(CompanionEntity::isSprinting), "nobody sprints once everyone stands at a spot");
                });
            }
        });
        helper.runAfterDelay(TICKS_FOR_A_SPECTATOR_TO_ARRIVE_AND_HOP, () -> {
            if (finished[0]) {
                return;
            }
            StringBuilder stragglers = new StringBuilder();
            for (CompanionEntity spectator : crowd) {
                Vec3 spot = spectator.sparring().watchSpot().orElseThrow();
                if (horizontalDistanceSquared(spectator.position(), spot) > 1.0D) {
                    stragglers.append(" [at ").append(spectator.position().subtract(centre)).append(" for ").append(spot.subtract(centre)).append(']');
                }
            }
            helper.fail("not every spectator reached its spot:" + stragglers);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPointsMatchCountsKnockdownsAndTheFighterGetsBackUpUntilTheTimeIsOut(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        helper.assertValueEqual(ring.bell.matchRule(), SparringMatchRule.KNOCKOUT, "the rule of a new bell");
        helper.assertTrue(!ring.bell.setMatchRule(4), "a points match of a length that is not offered is refused");
        helper.assertTrue(ring.bell.setMatchRule(1), "the bell takes a points match of one minute");
        helper.assertValueEqual(reloaded(ring).matchRule(), new SparringMatchRule(1), "the rule a saved bell loads with");
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();
        helper.assertTrue(!ring.bell.setMatchRule(0), "the rule cannot change during a match");
        ring.knockDown(blue, red);

        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE, () -> {
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.RUNNING, "a knockdown does not end a points match");
            helper.assertValueEqual(ring.bell.points(SparringRules.RED), 1, "red's points after knocking blue down");
            helper.assertValueEqual(ring.bell.points(SparringRules.BLUE), 0, "blue's points");
            helper.assertTrue(ring.padOf(blue) != null && ring.padOf(blue).fighter().down() && !ring.padOf(blue).fighter().yielded(),
                    "the fighter knocked down stays on the board, marked as down");
            helper.assertValueEqual(blue.getHealth(), blue.getMaxHealth(), "a fighter knocked down is healed at once");
            helper.assertTrue(!blue.sparring().isFighting() && red.sparring().isFighting(), "only the fighter knocked down rests");
            ring.knockDown(blue, red);
            helper.assertValueEqual(blue.getHealth(), blue.getMaxHealth(), "a fighter that is down cannot be hit");
        });

        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE + SparringMatchRule.GETS_BACK_UP_AFTER_TICKS + 2, () -> {
            helper.assertTrue(blue.sparring().isFighting() && !ring.padOf(blue).fighter().down(), "the fighter is back in the match after three seconds");
            helper.assertValueEqual(ring.bell.points(SparringRules.RED), 1, "resting scored nothing more");
            ring.bell.skipToTheFinalTick();
        });

        helper.runAfterDelay(2 * TICKS_FOR_THE_BELL_TO_NOTICE + SparringMatchRule.GETS_BACK_UP_AFTER_TICKS + 2, () -> ring.finish(() -> {
            helper.assertValueEqual(ring.bell.lastOutcome(), SparringRules.Outcome.wonBy(SparringRules.RED), "the side with more points wins when the time is out");
            helper.assertValueEqual(red.getSparringRecord(), new SparringRecord(1, 0, 0, 1, 1), "a win on points goes on the record");
            assertBackTo(helper, blue, CompanionMode.WANDER, "the loser on points");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void inAFreeForAllEveryFighterIsAloneAndTheLastOneStandingWins(GameTestHelper helper) {
        Ring ring = new Ring(helper, new int[][] {{12, 14}, {12, 16}, {18, 14}, {18, 16}});
        ServerPlayer owner = ring.scene.owner(9, 22);
        CompanionEntity first = ring.fighter(owner, 12, 14, CompanionMode.WANDER, false);
        CompanionEntity second = ring.fighter(owner, 12, 16, CompanionMode.WANDER, false);
        CompanionEntity third = ring.fighter(owner, 18, 14, CompanionMode.WANDER, false);
        helper.assertValueEqual(ring.padsOf(SparringRules.RED).size() + ring.padsOf(SparringRules.BLUE).size(), 2, "pads open in a duel");
        helper.assertTrue(ring.bell.setTeamSize(SparringRules.FREE_FOR_ALL), "the bell takes the free-for-all");
        helper.assertTrue(reloaded(ring).isFreeForAll(), "a saved bell loads as a free-for-all");
        helper.assertValueEqual(ring.padsOf(SparringRules.RED).size() + ring.padsOf(SparringRules.BLUE).size(), 4, "pads open in a free-for-all");
        ring.put(owner, first, SparringRules.RED, 0);
        helper.assertTrue(!ring.bell.everySideHasAFighter(), "one fighter is not enough for a free-for-all");
        ring.put(owner, second, SparringRules.RED, 1);
        helper.assertTrue(ring.bell.everySideHasAFighter(), "two fighters on pads of one colour are enough for a free-for-all");
        ring.put(owner, third, SparringRules.BLUE, 0);
        helper.assertTrue(!ring.bell.setTeamSize(1), "the format cannot shrink while its pads are taken");
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the free-for-all");
        ring.bell.skipTheEntrance();
        helper.assertTrue(SparringEngagement.areOpponents(first, second) && SparringEngagement.areOpponents(first, third)
                && SparringEngagement.areOpponents(second, third), "every fighter is every other fighter's opponent");
        ring.knockDown(second, first);

        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE, () -> {
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.RUNNING, "two fighters are left, so the free-for-all goes on");
            ring.knockDown(first, third);
        });

        helper.runAfterDelay(2 * TICKS_FOR_THE_BELL_TO_NOTICE, () -> ring.finish(() -> {
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.LOBBY, "the free-for-all ends with one fighter left");
            helper.assertValueEqual(ring.bell.lastOutcome().kind(), SparringRules.OutcomeKind.WON, "the outcome of the free-for-all");
            helper.assertValueEqual(third.getSparringRecord(), new SparringRecord(1, 0, 0, 1, 1), "the record of the last fighter standing");
            helper.assertValueEqual(first.getSparringRecord(), new SparringRecord(0, 1, 0, 0, 0), "the record of a fighter knocked out of the free-for-all");
            helper.assertValueEqual(second.getSparringRecord(), new SparringRecord(0, 1, 0, 0, 0), "the record of the first fighter out");
            helper.assertTrue(ring.bell.champion().filter(champion -> champion.companionId().equals(third.getUUID())).isPresent(), "the winner is the bell's champion");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void idleHomeCompanionsStartAKnockoutBoutOfTheirOwnUnlessSwitchedOff(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(9, 22);
        CompanionEntity first = ring.fighter(owner, 13, 17, CompanionMode.HOME, false);
        CompanionEntity second = ring.fighter(owner, 17, 17, CompanionMode.HOME, false);
        CompanionEntity unwilling = ring.fighter(owner, 15, 18, CompanionMode.HOME, false);
        CompanionEntity follower = ring.fighter(owner, 15, 12, CompanionMode.FOLLOW, false);
        helper.assertTrue(first.sparsOnItsOwn(), "a companion spars on its own unless told otherwise");
        unwilling.setSparsOnItsOwn(false);
        second.setSparsOnItsOwn(false);
        helper.assertTrue(!ring.bell.startABoutOfTheirOwn(), "one willing companion at home is not enough for a bout");
        helper.assertTrue(!first.sparring().isEnlisted(), "nobody is enlisted when no bout starts");
        second.setSparsOnItsOwn(true);
        helper.assertTrue(ring.bell.setMatchRule(1), "test setup: the bell is set to a points match");
        helper.assertTrue(ring.bell.startABoutOfTheirOwn(), "two willing idle companions at home start a bout");
        helper.assertValueEqual(ring.bell.phase(), SparringPhase.ENTRANCE, "a bout of their own starts with the entrance");
        helper.assertTrue(ring.bell.isABoutOfTheirOwn(), "the bell knows the bout is the companions' own");
        helper.assertTrue(first.sparring().isEnlisted() && second.sparring().isEnlisted(), "both willing companions are on the board");
        helper.assertTrue(!unwilling.sparring().isEnlisted() && !follower.sparring().isEnlisted(),
                "a companion switched off and a companion not at home are left alone");
        helper.assertTrue(!ring.bell.startABoutOfTheirOwn(), "no second bout starts on a busy bell");
        ring.bell.skipTheEntrance();
        ring.knockDown(second, first);

        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE, () -> ring.finish(() -> {
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.LOBBY, "a bout of their own is a knockout whatever the bell is set to");
            helper.assertTrue(!ring.bell.isABoutOfTheirOwn(), "the bell forgets the bout when it ends");
            helper.assertValueEqual(ring.bell.matchRule(), new SparringMatchRule(1), "the bell keeps the player's match setting");
            helper.assertValueEqual(first.getSparringRecord(), new SparringRecord(1, 0, 0, 1, 1), "a bout of their own goes on the record");
            assertBackTo(helper, first, CompanionMode.HOME, "the winner of the bout");
            assertBackTo(helper, second, CompanionMode.HOME, "the loser of the bout");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theBellsTalentsRuleSwitchesAFightersTalentsOffForTheMatchOnly(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(9, 22);
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        float plainHealth = red.getMaxHealth();
        red.growth().setCombatXp(GrowthLevels.maxXp(50));
        red.growth().recordPick("combat", 0, "dropzone:tough");
        red.growthRuntime().refresh(red);
        float toughHealth = red.getMaxHealth();
        helper.assertTrue(toughHealth > plainHealth, "test setup: the Tough talent raises the fighter's health");
        helper.assertValueEqual(ring.bell.talents(), SparringTalents.COMBAT_ONLY, "the talents rule of a new bell");
        helper.assertTrue(ring.bell.setTalents(SparringTalents.OFF.ordinal()), "the bell takes the rule that switches talents off");
        helper.assertTrue(!ring.bell.setTalents(7), "a rule that does not exist is refused");
        helper.assertValueEqual(reloaded(ring).talents(), SparringTalents.OFF, "the rule a saved bell loads with");
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        red.growthRuntime().refreshIfStale(red);
        helper.assertValueEqual(red.getMaxHealth(), toughHealth, "talents stay on while the fighter only waits on its pad");
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        helper.assertTrue(!ring.bell.setTalents(SparringTalents.ALL.ordinal()), "the rule cannot change during a match");
        red.growthRuntime().refreshIfStale(red);
        helper.assertValueEqual(red.getMaxHealth(), plainHealth, "with talents off the fighter has its plain health in the match");
        ring.bell.skipTheEntrance();
        ring.knockDown(blue, red);

        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE, () -> ring.finish(() -> {
            red.growthRuntime().refreshIfStale(red);
            helper.assertValueEqual(red.getMaxHealth(), toughHealth, "the talents are back when the match is over");
        }));
    }

    @GameTest(template = "empty")
    public static void theArenaCanBeCentredAwayFromTheBell(GameTestHelper helper) {
        Ring ring = new Ring(helper, new int[][] {{12, 15}, {18, 15}, {22, 15}});
        ServerPlayer owner = ring.scene.owner(15, 22);
        BlockPos padLeftBehind = ring.scene.at(12, 15);
        BlockPos newCentre = ring.scene.at(22, 15);
        CompanionEntity leftBehind = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity atTheNewCentre = ring.fighter(owner, 22, 15, CompanionMode.WANDER, false);
        helper.assertValueEqual(ring.bell.arenaCentre(), ring.bellPos, "the centre of a new bell's arena");
        helper.assertTrue(ring.bell.assign(owner, padLeftBehind, leftBehind.getUUID()), "test setup: the pad beside the bell takes a companion");

        helper.assertTrue(!ring.bell.setArenaCentre(ring.bellPos.east(SparringArena.FURTHEST_CENTRE_FROM_THE_BELL + 1)), "a centre too far from the bell is refused");
        helper.assertTrue(ring.bell.setArenaCentre(newCentre), "the arena moves seven blocks east");
        helper.assertValueEqual(ring.bell.pads().size(), 2, "pads inside the moved arena");
        helper.assertTrue(ring.bell.pads().stream().noneMatch(pad -> pad.pos().equals(padLeftBehind)), "the pad the arena moved away from is unlinked");
        helper.assertTrue(!leftBehind.sparring().isEnlisted(), "a companion whose pad the arena moved away from is sent back");

        helper.assertTrue(ring.bell.assign(owner, newCentre, atTheNewCentre.getUUID()), "the pad at the new centre takes a companion");
        helper.assertValueEqual(atTheNewCentre.sparring().arenaCentre(), newCentre, "the centre a fighter keeps to");
        helper.assertTrue(atTheNewCentre.sparring().isInsideTheRing(atTheNewCentre), "a fighter at the new centre stands inside the arena");
        BlockPos farSideOfTheBell = ring.scene.at(8, 15);
        leftBehind.teleportTo(farSideOfTheBell.getX() + 0.5D, farSideOfTheBell.getY(), farSideOfTheBell.getZ() + 0.5D);
        helper.assertTrue(!atTheNewCentre.sparring().isInsideTheRing(leftBehind), "the far side of the bell is outside the moved arena");
        helper.assertValueEqual(reloaded(ring).arenaCentre(), newCentre, "the centre a saved bell loads with");
        helper.assertValueEqual(reloaded(helper, atTheNewCentre).sparring().arenaCentre(), newCentre, "the centre a saved fighter loads with");

        helper.assertTrue(ring.bell.setArenaCentre(ring.bellPos), "the arena goes back to the bell");
        helper.assertValueEqual(ring.bell.pads().size(), 3, "pads around the bell again");
        ring.finish(() -> helper.assertValueEqual(ring.bell.arenaCentre(), ring.bellPos, "the centre after going back"));
    }

    private static SparringBellBlockEntity reloaded(Ring ring) {
        CompoundTag saved = ring.bell.saveWithoutMetadata(ring.level.registryAccess());
        SparringBellBlockEntity loaded = new SparringBellBlockEntity(ring.bellPos, ring.bell.getBlockState());
        loaded.loadWithComponents(saved, ring.level.registryAccess());
        return loaded;
    }

    private static CompanionEntity reloaded(GameTestHelper helper, CompanionEntity companion) {
        CompoundTag saved = companion.saveWithoutId(new CompoundTag());
        CompanionEntity loaded = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(loaded != null, "test setup: companion creation failed");
        loaded.load(saved);
        return loaded;
    }

    @GameTest(template = "empty")
    public static void twoOwnersEachPressReadyAndNobodyMovesAnotherPlayersCompanion(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer anna = ring.scene.owner(13, 22);
        ServerPlayer boris = ring.scene.owner(17, 22);
        ServerPlayer onlooker = ring.scene.owner(15, 24);
        CompanionEntity annas = ring.fighter(anna, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity boriss = ring.fighter(boris, 18, 15, CompanionMode.WANDER, false);
        ring.finish(() -> {
            BlockPos redPad = ring.padsOf(SparringRules.RED).get(0);
            helper.assertTrue(!ring.bell.assign(boris, redPad, annas.getUUID()), "a player cannot put another player's companion on the board");
            ring.put(anna, annas, SparringRules.RED, 0);
            helper.assertTrue(!ring.bell.assign(boris, redPad, boriss.getUUID()), "a taken pad takes no second fighter");
            helper.assertTrue(!ring.bell.remove(boris, annas.getUUID()), "a player cannot take another player's companion off the board");
            ring.put(boris, boriss, SparringRules.BLUE, 0);
            helper.assertValueEqual(ring.padOf(annas).fighter().ownerId(), anna.getUUID(), "the owner the board shows for a fighter");

            helper.assertValueEqual(ring.bell.ring(onlooker), RingResult.NOT_ON_THE_BOARD, "a player with no fighter cannot ring the bell");
            helper.assertValueEqual(ring.bell.ring(anna), RingResult.MARKED_READY, "the first of two owners is marked ready");
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.LOBBY, "the match waits for the second owner");
            helper.assertTrue(ring.bell.readyOwners().contains(anna.getUUID()), "the board shows the first owner as ready");
            helper.assertValueEqual(ring.bell.ring(boris), RingResult.STARTS, "the second owner's Ready starts the match");
            ring.bell.skipTheEntrance();
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.RUNNING, "the phase once both are ready");
            helper.assertTrue(annas.sparring().isFighting() && boriss.sparring().isFighting(), "both fighters are fighting");
            helper.assertTrue(!ring.bell.remove(anna, annas.getUUID()), "a fighter is not taken off the board during a match");
        });
    }

    private static boolean looksTowards(CompanionEntity companion, CompanionEntity other) {
        Vec3 towards = other.position().subtract(companion.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        return Vec3.directionFromRotation(0.0F, companion.getYHeadRot()).dot(towards) > 0.7D;
    }

    private static boolean facesTowards(CompanionEntity companion, CompanionEntity other) {
        Vec3 towards = other.position().subtract(companion.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        Vec3 facing = Vec3.directionFromRotation(0.0F, companion.yBodyRot);
        return facing.dot(towards) > 0.7D;
    }

    @GameTest(template = "empty")
    public static void anEntranceIsAbandonedWhenASideLosesItsLastFighter(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.FOLLOW, false);
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the entrance");
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.MATCH_RUNNING, "ringing the bell again during the entrance");
        helper.assertTrue(!ring.bell.remove(owner, red.getUUID()), "a fighter cannot be taken off the board during the entrance");
        helper.assertTrue(red.sparring().isCommittedToAMatch(), "a fighter is committed from the bell on");
        String blueName = blue.getName().getString();
        helper.assertTrue(SparringDialogue.salute(red, blue).orElse("").contains(blueName), "a salute names the opponent as written, " + blueName);
        helper.assertTrue(SparringDialogue.yieldTo(red, blue).orElse("").contains(blueName), "a yield names the opponent as written, " + blueName);
        helper.assertTrue(SparringDialogue.win(red).filter(line -> !line.contains("%")).isPresent(), "a winner has something to say");
        blue.sparring().forfeit();

        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE, () -> ring.finish(() -> {
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.LOBBY, "the phase once the blue side had nobody left");
            helper.assertValueEqual(ring.bell.lastOutcome().kind(), OutcomeKind.ABANDONED, "how the entrance ended");
            helper.assertTrue(ring.boardIsEmpty(), "the board is cleared");
            assertBackTo(helper, red, CompanionMode.WANDER, "the red fighter");
            helper.assertTrue(!red.sparring().isCommittedToAMatch(), "the red fighter takes orders again");
        }));
    }

    @GameTest(template = "empty")
    public static void aHostileHuntingAFighterCallsTheMatchOff(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.FOLLOW, false);
        Mob zombie = ring.scene.standingStill(EntityType.ZOMBIE, 15, 12);
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();
        blue.hurt(ring.level.damageSources().mobAttack(red), 6.0F);
        zombie.setTarget(red);

        helper.runAfterDelay(12, () -> ring.finish(() -> {
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.LOBBY, "the phase after a zombie went for a fighter");
            helper.assertValueEqual(ring.bell.lastOutcome().kind(), OutcomeKind.CALLED_OFF, "how the match ended");
            assertBackTo(helper, red, CompanionMode.WANDER, "the red fighter");
            assertBackTo(helper, blue, CompanionMode.FOLLOW, "the blue fighter");
            helper.assertValueEqual(blue.getHealth(), blue.getMaxHealth(), "Restore health heals the fighters of a match that was called off");
            helper.assertTrue(zombie.hurt(ring.level.damageSources().mobAttack(red), 2.0F), "a former fighter can defend itself again");
        }));
    }

    @GameTest(template = "empty")
    public static void anOrderInTheLobbyTakesACompanionOffTheBoardAndAMatchIgnoresOrders(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        ring.put(owner, red, SparringRules.RED, 0);
        red.setMode(CompanionMode.FOLLOW);
        helper.assertTrue(!red.sparring().isEnlisted(), "an order in the lobby takes the companion off the board");
        helper.assertValueEqual(red.getMode(), CompanionMode.FOLLOW, "the ordered mode");

        helper.runAfterDelay(TICKS_FOR_THE_LOBBY_TO_NOTICE, () -> {
            helper.assertTrue(ring.boardIsEmpty(), "the board dropped the companion that was ordered away");
            ring.put(owner, red, SparringRules.RED, 0);
            ring.put(owner, blue, SparringRules.BLUE, 0);
            helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
            ring.bell.skipTheEntrance();
            red.setMode(CompanionMode.HOME);
            helper.assertValueEqual(red.getMode(), CompanionMode.STAY, "a fighter's mode during a match");
            helper.assertTrue(red.sparring().isFighting(), "an order during a match changes nothing");
        });
        helper.runAfterDelay(TICKS_FOR_THE_LOBBY_TO_NOTICE + TICKS_FOR_THE_BELL_TO_NOTICE, () -> ring.finish(() -> {
            ring.level.setBlockAndUpdate(ring.bellPos, Blocks.AIR.defaultBlockState());
            assertBackTo(helper, red, CompanionMode.FOLLOW, "the red fighter of a broken bell");
            assertBackTo(helper, blue, CompanionMode.WANDER, "the blue fighter of a broken bell");
            LivingEntity target = red.getTarget();
            helper.assertTrue(target == null, "nobody keeps a target once the bell is gone");
        }));
    }

    @GameTest(template = "empty")
    public static void aFighterThatNeverReachesItsPadIsTakenOffTheBoardWhileOneStandingOnItsPadStays(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity stuck = ring.fighter(owner, 12, 19, CompanionMode.WANDER, false);
        CompanionEntity arrived = ring.fighter(owner, 18, 15, CompanionMode.HOME, false);
        ring.put(owner, stuck, SparringRules.RED, 0);
        ring.put(owner, arrived, SparringRules.BLUE, 0);
        helper.assertTrue(!stuck.isAtStayPost() && arrived.isAtStayPost(), "test setup: one fighter away from its pad, one on it");

        helper.runAfterDelay(TICKS_FOR_THE_LOBBY_TO_NOTICE, () -> {
            helper.assertTrue(stuck.sparring().isEnlisted(), "a fighter still on its way keeps its pad");
            ring.bell.skipToTheLastMomentToReachThePads();
        });
        helper.runAfterDelay(2 * TICKS_FOR_THE_LOBBY_TO_NOTICE, () -> ring.finish(() -> {
            helper.assertTrue(ring.padOf(stuck) == null, "the pad of the fighter that never arrived is free again");
            assertBackTo(helper, stuck, CompanionMode.WANDER, "the fighter that never arrived");
            helper.assertTrue(ring.padOf(arrived) != null && arrived.sparring().isEnlisted(), "the fighter standing on its pad stays on the board");
            helper.assertValueEqual(ring.bell.phase(), SparringPhase.LOBBY, "the bell stays in the lobby");
        }));
    }

    @GameTest(template = "empty")
    public static void theBellSaysWhyNoBoutOfTheirOwnStarts(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(9, 22);
        CompanionEntity first = ring.fighter(owner, 13, 17, CompanionMode.HOME, false);
        helper.assertValueEqual(ring.bell.tryABoutOfTheirOwn(), SparringRules.OwnBoutResult.TOO_FEW_WILLING_COMPANIONS, "with one willing companion");
        ring.put(owner, first, SparringRules.RED, 0);
        helper.assertValueEqual(ring.bell.tryABoutOfTheirOwn(), SparringRules.OwnBoutResult.BOARD_IN_USE, "with a companion on a pad");
        helper.assertTrue(ring.bell.remove(owner, first.getUUID()), "test setup: the companion leaves the board");
        ring.level.setBlockAndUpdate(ring.padsOf(SparringRules.BLUE).get(0), Blocks.AIR.defaultBlockState());
        ring.bell.relinkPads();
        helper.assertValueEqual(ring.bell.tryABoutOfTheirOwn(), SparringRules.OwnBoutResult.TOO_FEW_FREE_PADS, "with one pad");
        helper.runAfterDelay(TICKS_FOR_THE_BELL_TO_NOTICE, () -> ring.finish(() -> {
            helper.assertTrue(SparringBellRegistry.nearestBell(ring.level, ring.bellPos.offset(3, 0, 0), 8).filter(found -> found == ring.bell).isPresent(),
                    "the bell is found from three blocks away once it has loaded");
            helper.assertTrue(SparringBellRegistry.nearestBell(ring.level, ring.bellPos.offset(3, 0, 0), 2).isEmpty(), "no bell is found beyond the reach asked for");
        }));
    }

    @GameTest(template = "empty")
    public static void aPadShowsTheSideItsBellGivesItAndGoesGreyWhenClosedOrLetGo(GameTestHelper helper) {
        Ring ring = Ring.forTeamsOfTwo(helper);
        for (PadView pad : ring.bell.pads()) {
            helper.assertValueEqual(ring.level.getBlockState(pad.pos()).getValue(SparringPadBlock.SIDE),
                    pad.side() == SparringRules.RED ? SparringPadSide.RED : SparringPadSide.BLUE, "the colour of a linked open pad");
        }
        BlockPos turned = ring.padsOf(SparringRules.RED).get(0);
        helper.assertTrue(ring.bell.setTeamSize(1), "test setup: the board goes down to a duel");
        int grey = 0;
        for (PadView pad : ring.bell.pads()) {
            SparringPadSide shown = ring.level.getBlockState(pad.pos()).getValue(SparringPadBlock.SIDE);
            helper.assertTrue(pad.open() == (shown != SparringPadSide.NONE), "only an open pad keeps its colour");
            grey += shown == SparringPadSide.NONE ? 1 : 0;
        }
        helper.assertValueEqual(grey, 2, "pads closed by a duel on a board of four");
        helper.assertTrue(ring.bell.setTeamSize(2), "test setup: the board goes back to teams of two");
        helper.assertTrue(ring.bell.setTeamSize(3), "test setup: teams of three leave room to turn a pad");
        helper.assertTrue(ring.bell.setPadSide(turned, SparringRules.BLUE), "test setup: a red pad is turned blue");
        helper.assertValueEqual(ring.level.getBlockState(turned).getValue(SparringPadBlock.SIDE), SparringPadSide.BLUE, "the colour of a pad turned blue");
        ring.level.setBlockAndUpdate(ring.bellPos, Blocks.AIR.defaultBlockState());
        for (BlockPos block : ring.blocks) {
            if (ring.level.getBlockState(block).getBlock() instanceof SparringPadBlock) {
                helper.assertValueEqual(ring.level.getBlockState(block).getValue(SparringPadBlock.SIDE), SparringPadSide.NONE, "a pad whose bell was broken");
            }
        }
        ring.finish(() -> { });
    }

    @GameTest(template = "empty")
    public static void fightersWalkOntoColouredPadsAndStandOnTopOfThem(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity red = ring.fighter(owner, 9, 18, CompanionMode.WANDER, true);
        CompanionEntity blue = ring.fighter(owner, 21, 12, CompanionMode.WANDER, true);
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        for (SparringPadSide side : SparringPadSide.values()) {
            BlockState pad = ModSparring.SPARRING_PAD.get().defaultBlockState().setValue(SparringPadBlock.SIDE, side);
            helper.assertValueEqual(pad.getCollisionShape(ring.level, ring.bellPos).max(Direction.Axis.Y), 1.0D / 16.0D, "the height of a " + side + " pad");
        }

        helper.runAfterDelay(TICKS_TO_WALK_TO_A_PAD, () -> ring.finish(() -> {
            for (CompanionEntity fighter : List.of(red, blue)) {
                BlockPos pad = ring.padOf(fighter).pos();
                String who = fighter == red ? "the red fighter" : "the blue fighter";
                helper.assertTrue(ring.level.getBlockState(pad).getValue(SparringPadBlock.SIDE) != SparringPadSide.NONE, who + "'s pad is coloured");
                helper.assertTrue(fighter.isAtStayPost(), who + " walked to its pad, it stands at " + fighter.position());
                helper.assertValueEqual(fighter.blockPosition(), pad, "the block " + who + " stands in");
                helper.assertTrue(Math.abs(fighter.getY() - (pad.getY() + 1.0D / 16.0D)) < 0.01D, who + " stands on top of the pad, feet at " + fighter.getY());
                helper.assertTrue(fighter.onGround(), who + " rests on the pad");
            }
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void homeCompanionsFarFromTheBellWalkThereForABoutOfTheirOwn(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity resident = ring.fighter(owner, 30, 30, CompanionMode.HOME, true);
        resident.setHomePos(ring.scene.at(29, 29), ring.level.dimension());
        CompanionEntity neighbour = ring.fighter(owner, 1, 30, CompanionMode.HOME, true);
        neighbour.setHomePos(ring.scene.at(1, 29), ring.level.dimension());
        CompanionEntity livesElsewhere = ring.fighter(owner, 30, 2, CompanionMode.HOME, false);
        livesElsewhere.setHomePos(ring.scene.at(30, 1), ring.level.dimension());
        livesElsewhere.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        helper.assertTrue(
                !ring.bell.isNearEnoughToEnlist(resident.position()) && !ring.bell.isNearEnoughToEnlist(neighbour.position()),
                "test setup: both companions stand far from the bell"
        );

        helper.assertValueEqual(ring.bell.tryABoutOfTheirOwn(), SparringRules.OwnBoutResult.STARTED, "two Home companions whose Work radius reaches the bell");
        helper.assertTrue(resident.sparring().isEnlisted() && neighbour.sparring().isEnlisted(), "both are on the board");
        helper.assertTrue(!livesElsewhere.sparring().isEnlisted(), "a companion whose Work radius stops short of the bell is left alone");
        helper.assertTrue(ring.padOf(resident).fighter().onItsWay() && ring.padOf(neighbour).fighter().onItsWay(), "both are on their way");
        helper.assertValueEqual(ring.bell.phase(), SparringPhase.LOBBY, "the bout waits until they have walked to the arena");
        helper.assertTrue(ring.bell.isABoutOfTheirOwn(), "the bell knows the bout is the companions' own");

        helper.succeedWhen(() -> helper.assertTrue(ring.bell.phase() != SparringPhase.LOBBY, "the bout starts once both have arrived"));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHomeCompanionWhoseWorkRadiusReachesTheBellIsCalledFromFarAwayAndTheBellWaitsForIt(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        CompanionEntity resident = ring.fighter(owner, 30, 30, CompanionMode.HOME, true);
        resident.setHomePos(ring.scene.at(29, 29), ring.level.dimension());
        CompanionEntity passerBy = ring.fighter(owner, 30, 2, CompanionMode.WANDER, false);
        CompanionEntity tooFarFromItsBed = ring.fighter(owner, 1, 30, CompanionMode.HOME, false);
        tooFarFromItsBed.setHomePos(ring.scene.at(1, 29), ring.level.dimension());
        tooFarFromItsBed.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        CompanionEntity neighbour = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        BlockPos redPad = ring.padsOf(SparringRules.RED).get(0);
        helper.assertTrue(!ring.bell.isNearEnoughToEnlist(resident.position()), "test setup: the resident stands far from the bell");
        helper.assertTrue(!ring.bell.assign(owner, redPad, passerBy.getUUID()), "a far companion that does not live here is not called");
        helper.assertTrue(!ring.bell.assign(owner, redPad, tooFarFromItsBed.getUUID()), "a Home companion whose Work radius stops short of the bell is not called");
        helper.assertTrue(ring.bell.assign(owner, redPad, resident.getUUID()), "a Home companion whose Work radius reaches the bell is called");
        ring.put(owner, neighbour, SparringRules.BLUE, 0);
        helper.assertTrue(ring.padOf(resident).fighter().onItsWay() && !ring.padOf(neighbour).fighter().onItsWay(), "only the called fighter is on its way");
        helper.assertTrue(ring.bell.ring(owner) != RingResult.STARTS && ring.bell.phase() == SparringPhase.LOBBY, "the bell waits for a fighter on its way");
        resident.setWorkJobRunning(true);
        helper.assertTrue(resident.isSeenWorking(), "a running job is shown to the client");
        resident.setWorkJobRunning(false);

        boolean[] done = new boolean[1];
        helper.onEachTick(() -> {
            PadView pad = ring.padOf(resident);
            if (done[0] || pad == null || pad.fighter().onItsWay() || resident.position().distanceTo(Vec3.atBottomCenterOf(pad.pos())) > 0.6D) {
                return;
            }
            done[0] = true;
            ring.finish(() -> helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts once the called fighter has arrived"));
        });
        helper.runAfterDelay(TICKS_FOR_A_CALLED_FIGHTER_TO_ARRIVE, () -> {
            if (!done[0]) {
                done[0] = true;
                PadView pad = ring.padOf(resident);
                ring.finish(() -> helper.fail("the called fighter never stood on its pad: on the board " + (pad != null)
                        + ", on its way " + (pad != null && pad.fighter().onItsWay()) + ", at its post " + resident.isAtStayPost()
                        + ", post " + resident.getStayPost().orElse(null) + ", mode " + resident.getMode() + ", path done " + resident.getNavigation().isDone()
                        + ", target " + resident.getTarget() + ", it stands at " + resident.position()));
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCrowdOfSpectatorsIsSpreadEvenlyRoundTheArenaAndNotBunchedOnOneSide(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(9, 22);
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        java.util.List<CompanionEntity> crowd = new java.util.ArrayList<>();
        for (int x = 11; x <= 19; x += 2) {
            crowd.add(ring.fighter(owner, x, 25, CompanionMode.WANDER, false));
            crowd.add(ring.fighter(owner, x, 26, CompanionMode.WANDER, false));
        }
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();

        ring.finish(() -> {
            helper.assertValueEqual(ring.bell.spectators().size(), crowd.size(), "every idle companion is called to watch");
            Vec3 centre = Vec3.atBottomCenterOf(ring.bell.arenaCentre());
            java.util.List<Vec3> spots = new java.util.ArrayList<>();
            boolean east = false;
            boolean west = false;
            boolean north = false;
            boolean south = false;
            for (CompanionEntity spectator : crowd) {
                Vec3 spot = spectator.sparring().watchSpot().orElseThrow();
                Vec3 fromTheCentre = spot.subtract(centre);
                helper.assertTrue(!ring.bell.arena().contains(fromTheCentre.x, fromTheCentre.z, 0.5D), "a watching spot is outside the arena: " + fromTheCentre);
                for (Vec3 other : spots) {
                    helper.assertTrue(other.distanceTo(spot) >= 2.0D, "two spectators stand " + other.distanceTo(spot) + " blocks apart");
                }
                spots.add(spot);
                east |= fromTheCentre.x > 4.0D;
                west |= fromTheCentre.x < -4.0D;
                south |= fromTheCentre.z > 4.0D;
                north |= fromTheCentre.z < -4.0D;
            }
            helper.assertTrue(east && west && north && south, "the crowd stands on every side of the arena: " + spots);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCompanionNearTheBellButOutsideASmallArenaKeepsItsPadWhileItWalksIn(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(15, 22);
        helper.assertTrue(ring.bell.setArena(SparringArena.Shape.CIRCLE, SparringArena.MIN_SIZE), "test setup: the arena is made small");
        CompanionEntity outside = ring.fighter(owner, 15, 25, CompanionMode.WANDER, true);
        helper.assertTrue(ring.bell.isNearEnoughToEnlist(outside.position()), "test setup: the companion is near enough to the bell");
        ring.put(owner, outside, SparringRules.RED, 0);
        helper.assertTrue(ring.padOf(outside).fighter().onItsWay(), "a fighter assigned from outside the arena is on its way");

        boolean[] done = new boolean[1];
        helper.onEachTick(() -> {
            if (done[0]) {
                return;
            }
            PadView pad = ring.padOf(outside);
            if (pad == null) {
                done[0] = true;
                ring.finish(() -> helper.fail("the fighter vanished from its pad while walking in, it stands at " + outside.position()));
            } else if (!pad.fighter().onItsWay()) {
                done[0] = true;
                ring.finish(() -> helper.assertTrue(outside.isAtStayPost(), "the fighter counts as arrived only on its pad"));
            }
        });
        helper.runAfterDelay(280, () -> {
            if (!done[0]) {
                done[0] = true;
                ring.finish(() -> helper.fail("the fighter never arrived, it stands at " + outside.position()));
            }
        });
    }

    private static java.util.List<CompanionEntity> aBaseWithADuelReady(Ring ring, ServerPlayer owner) {
        CompanionEntity red = ring.fighter(owner, 12, 15, CompanionMode.WANDER, false);
        CompanionEntity blue = ring.fighter(owner, 18, 15, CompanionMode.WANDER, false);
        CompanionEntity idle = ring.fighter(owner, 15, 26, CompanionMode.WANDER, false);
        CompanionEntity busy = ring.fighter(owner, 17, 26, CompanionMode.WANDER, false);
        busy.setWorkJobRunning(true);
        CompanionEntity resident = ring.fighter(owner, 30, 30, CompanionMode.HOME, false);
        resident.setHomePos(ring.scene.at(29, 29), ring.level.dimension());
        resident.setWorkJobRunning(true);
        CompanionEntity follower = ring.fighter(owner, 13, 26, CompanionMode.FOLLOW, false);
        ring.put(owner, red, SparringRules.RED, 0);
        ring.put(owner, blue, SparringRules.BLUE, 0);
        return java.util.List.of(idle, busy, resident, follower);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void withSpectatorsOffNobodyIsCalledToWatch(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(9, 22);
        aBaseWithADuelReady(ring, owner);
        helper.assertTrue(ring.bell.setSpectatorRule(SparringSpectatorRule.OFF.ordinal()), "the bell takes the Off rule");
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();
        ring.finish(() -> {
            helper.assertTrue(ring.bell.spectators().isEmpty(), "with spectators off nobody is called: " + ring.bell.spectators());
            helper.assertTrue(!ring.bell.setSpectatorRule(SparringSpectatorRule.EVERYONE.ordinal()), "the rule is locked while a match runs");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theEveryoneRuleCallsTheWholeBaseToWatchEvenFromAJob(GameTestHelper helper) {
        Ring ring = Ring.forADuel(helper);
        ServerPlayer owner = ring.scene.owner(9, 22);
        java.util.List<CompanionEntity> base = aBaseWithADuelReady(ring, owner);
        helper.assertTrue(ring.bell.setSpectatorRule(SparringSpectatorRule.EVERYONE.ordinal()), "the bell takes the Everyone rule");
        helper.assertValueEqual(ring.bell.ring(owner), RingResult.STARTS, "the bell starts the match");
        ring.bell.skipTheEntrance();
        ring.finish(() -> {
            helper.assertValueEqual(ring.bell.spectators(), java.util.Set.of(base.get(0).getUUID(), base.get(1).getUUID(), base.get(2).getUUID()),
                    "Everyone calls the idle one, the one at a job and the one at home far away");
            helper.assertTrue(!base.get(3).sparring().isWatching(), "a follower is never called");
        });
    }
}
