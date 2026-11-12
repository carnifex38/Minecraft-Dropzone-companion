package com.dorosz.dropzone.gametest;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import io.netty.buffer.Unpooled;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.dorosz.dropzone.DebugSettings;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.ai.CompanionAttendOwnerGoal;
import com.dorosz.dropzone.ai.CompanionBedSleepGoal;
import com.dorosz.dropzone.ai.CompanionFollowGoal;
import com.dorosz.dropzone.ai.CompanionHomeWanderGoal;
import com.dorosz.dropzone.ai.combat.CompanionAssistAllyGoal;
import com.dorosz.dropzone.ai.combat.CompanionAssistStrangerGoal;
import com.dorosz.dropzone.ai.combat.CompanionEmergencyRetreatGoal;
import com.dorosz.dropzone.ai.combat.CompanionKitingGoal;
import com.dorosz.dropzone.ai.combat.CompanionTargetReachabilityGoal;
import com.dorosz.dropzone.ai.combat.CompanionThreatSensor;
import com.dorosz.dropzone.ai.combat.CompanionMeleeAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionShieldGuardGoal;
import com.dorosz.dropzone.ai.combat.CompanionSpellcasterGoal;
import com.dorosz.dropzone.ai.combat.CompanionSpellcastingGoal;
import com.dorosz.dropzone.ai.combat.CompanionWeaponSelectionGoal;
import com.dorosz.dropzone.ai.combat.TargetCompanionGoal;
import com.dorosz.dropzone.ai.pathfinding.CompanionNodeEvaluator;
import com.dorosz.dropzone.ai.furnace.FurnacePlanner;
import com.dorosz.dropzone.ai.furnace.FurnaceRecipeIndex;
import com.dorosz.dropzone.ai.furnace.FurnaceWorkController;
import com.dorosz.dropzone.ai.furnace.FurnaceWorkProfile;
import com.dorosz.dropzone.ai.furnace.FurnaceWorkState;
import com.dorosz.dropzone.ai.courier.CompanionCourierController;
import com.dorosz.dropzone.ai.courier.CompanionCourierState;
import com.dorosz.dropzone.ai.crafting.CompanionCraftingController;
import com.dorosz.dropzone.ai.crafting.CompanionCraftingState;
import com.dorosz.dropzone.ai.crafting.CraftPlanner;
import com.dorosz.dropzone.ai.crafting.CraftingRecipes;
import com.dorosz.dropzone.ai.fishing.CompanionAnglerRig;
import com.dorosz.dropzone.ai.fishing.CompanionFishingController;
import com.dorosz.dropzone.ai.fishing.CompanionOpportunisticFishingGoal;
import com.dorosz.dropzone.ai.fishing.FishingSpotFinder;
import com.dorosz.dropzone.ai.husbandry.CompanionHusbandryController;
import com.dorosz.dropzone.ai.husbandry.CompanionHusbandryState;
import com.dorosz.dropzone.ai.mining.BranchBuildState;
import com.dorosz.dropzone.ai.mining.CompanionMiningController;
import com.dorosz.dropzone.ai.mining.FailedTargetTracker;
import com.dorosz.dropzone.ai.mining.QuarryDigState;
import com.dorosz.dropzone.ai.pathfinding.CompanionFenceGateGoal;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.ai.pathfinding.PathSearchBudget;
import com.dorosz.dropzone.ai.social.CompanionBarkGoal;
import com.dorosz.dropzone.ai.farming.CompanionFarmingController;
import com.dorosz.dropzone.ai.formation.FormationResolver;
import com.dorosz.dropzone.ai.formation.FormationAssignment;
import com.dorosz.dropzone.homebase.CompanionListing;
import com.dorosz.dropzone.network.CompanionListPayload;
import net.minecraft.server.MinecraftServer;
import com.dorosz.dropzone.ai.formation.FormationSlot;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.homebase.CompanionRegistry;
import com.dorosz.dropzone.ai.woodcutting.CompanionWoodCuttingController;
import com.dorosz.dropzone.ai.work.CompanionBreakController;
import com.dorosz.dropzone.ai.work.CompanionJobGoal;
import com.dorosz.dropzone.ai.work.ControlLossReason;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.compat.AccessoryIntegration;
import com.dorosz.dropzone.compat.AccessorySlotGroup;
import com.dorosz.dropzone.compat.BackpackIntegration;
import com.dorosz.dropzone.compat.KnownModIds;
import com.dorosz.dropzone.compat.SpellcastingIntegration;
import com.dorosz.dropzone.compat.WeaponClassifier;
import com.dorosz.dropzone.compat.ironsspells.SpellRoles;
import com.dorosz.dropzone.entity.CombatDuty;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CombatStance;
import com.dorosz.dropzone.compat.hackersnslashers.HackersNSlashersCombatBridge;
import com.dorosz.dropzone.entity.Attentiveness;
import com.dorosz.dropzone.entity.CompanionAccessories;
import com.dorosz.dropzone.entity.CompanionAttention;
import com.dorosz.dropzone.entity.CompanionBackpacks;
import com.dorosz.dropzone.entity.CompanionCombat;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionNoticing;
import com.dorosz.dropzone.entity.CompanionSpellAnimations;
import com.dorosz.dropzone.entity.CompanionSpells;
import com.dorosz.dropzone.entity.CompanionWeapons;
import com.dorosz.dropzone.entity.LowHealthResponse;
import com.dorosz.dropzone.entity.CompanionInfoPanelEvent;
import com.dorosz.dropzone.entity.CompanionMode;
import com.dorosz.dropzone.entity.ModEntityTypes;
import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkJobSettings;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.ChestTripController;
import com.dorosz.dropzone.homebase.CompanionDeathRecoveryListener;
import com.dorosz.dropzone.homebase.CompanionCrossDimensionRecallListener;
import com.dorosz.dropzone.homebase.PendingCompanionCommandQueue;
import com.dorosz.dropzone.homebase.ChestVisit;
import com.dorosz.dropzone.homebase.CompanionDimensionTravel;
import com.dorosz.dropzone.homebase.StorageNetwork;
import com.dorosz.dropzone.homebase.ToolSupply;
import com.dorosz.dropzone.homebase.CargoSupplyController;
import com.dorosz.dropzone.homebase.ContainerAnimation;
import com.dorosz.dropzone.homebase.HomePositioning;
import com.dorosz.dropzone.homebase.PendingAssignmentLifecycle;
import com.dorosz.dropzone.homebase.PendingAssignmentState;
import com.dorosz.dropzone.homebase.StandingSpots;
import com.dorosz.dropzone.inventory.AccessorySlot;
import com.dorosz.dropzone.inventory.CompanionMenu;
import com.dorosz.dropzone.network.CompanionPathDebugPayload;
import com.dorosz.dropzone.network.CompanionSpellAnimationPayload;
import com.dorosz.dropzone.network.PersonalityRosterPayload;
import com.dorosz.dropzone.profiling.AiProfiler;
import com.dorosz.dropzone.profiling.ProfiledWrappedGoal;
import com.dorosz.dropzone.social.DefeatMilestone;
import com.dorosz.dropzone.social.NotableBiome;
import com.dorosz.dropzone.social.NotableStructure;
import com.dorosz.dropzone.social.PersonalityCompatibility;
import com.dorosz.dropzone.social.UndergroundDepthBand;
import com.dorosz.dropzone.social.WorldQueryLocator;
import com.dorosz.dropzone.chat.ChatCommand;
import com.dorosz.dropzone.chat.ChatCommandHandler;
import com.dorosz.dropzone.chat.ChatIntent;
import com.dorosz.dropzone.chat.ChatNormalizer;
import com.dorosz.dropzone.chat.ChatQuery;
import com.dorosz.dropzone.chat.ChatQueryHandler;
import com.dorosz.dropzone.chat.ChatConfigRegistry;
import com.dorosz.dropzone.chat.ChatConfigSnapshot;
import com.dorosz.dropzone.chat.ConversationState;
import com.dorosz.dropzone.chat.DialogueCategory;
import com.dorosz.dropzone.chat.FuzzyMatch;
import com.dorosz.dropzone.chat.NearbyCompanionResolver;
import com.dorosz.dropzone.chat.WorldQueryCooldown;
import com.dorosz.dropzone.social.GiftAffinity;
import com.dorosz.dropzone.social.GiftCategory;
import com.dorosz.dropzone.social.GiftCategoryResolver;
import com.dorosz.dropzone.social.PersonalityDefinition;
import com.dorosz.dropzone.social.PersonalityRegistry;
import com.dorosz.dropzone.social.RelationshipData;
import com.dorosz.dropzone.social.RelationshipTierChangeBarkListener;
import com.dorosz.dropzone.social.RelationshipTierChangeEvent;
import com.dorosz.dropzone.social.ThresholdLevels;
import com.dorosz.dropzone.social.RelationshipMemoryEntry;
import com.dorosz.dropzone.social.RelationshipTier;
import com.dorosz.dropzone.social.notice.NoticeFloor;
import com.dorosz.dropzone.social.notice.NoticeLedger;
import com.dorosz.dropzone.social.notice.NoticeMoment;
import com.dorosz.dropzone.social.notice.NoticePlanner;
import com.dorosz.dropzone.network.SyncChatConfigPayload;
import com.dorosz.dropzone.worksite.BranchGeometry;
import com.dorosz.dropzone.worksite.ModWorkSiteBlocks;
import com.dorosz.dropzone.worksite.QuarryGeometry;
import com.dorosz.dropzone.worksite.StaircaseMaterials;
import com.dorosz.dropzone.worksite.TunnelGeometry;
import com.dorosz.dropzone.worksite.WorkSiteFinder;
import com.dorosz.dropzone.worksite.WorkSiteIntField;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlock;
import com.dorosz.dropzone.worksite.CraftingBill;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;
import com.dorosz.dropzone.worksite.WorkSiteKind;
import com.dorosz.dropzone.worksite.StorehouseGeometry;
import com.dorosz.dropzone.worksite.FurnaceSiteGeometry;
import com.dorosz.dropzone.worksite.StationKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.KeybindContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder(Dropzone.MODID)
@PrefixGameTestTemplate(false)
public final class DropzoneGameTests {
    private DropzoneGameTests() {}

    @GameTest(template = "empty")
    public static void companionStateRoundTrips(GameTestHelper helper) {
        CompanionEntity classic = createCompanion(helper);
        classic.setSkinId("classic/alpha");
        classic.setSkinUrl("https://example.com/skin.png");
        classic.setSkinUrlSlim(true);
        classic.setMode(CompanionMode.FOLLOW);
        classic.setCustomName(Component.literal("Alpha"));
        classic.setCustomNameVisible(true);
        classic.setArmorHidden(EquipmentSlot.HEAD, true);
        classic.setCombatDutyEnabled(CombatDuty.ASSIST_STRANGERS, true);
        classic.setCombatDutyEnabled(CombatDuty.RETALIATE_AGAINST_PLAYERS, true);
        classic.setPersonalityId("dropzone:reluctant_pragmatist");

        CompanionEntity loadedClassic = loadCopy(helper, classic);
        helper.assertValueEqual(loadedClassic.getSkinId(), "classic/alpha", "classic skin id");
        helper.assertValueEqual(loadedClassic.getSkinUrl(), "https://example.com/skin.png", "skin url");
        helper.assertTrue(loadedClassic.isSkinUrlSlim(), "skin url slim did not round-trip");
        helper.assertValueEqual(loadedClassic.getMode(), CompanionMode.FOLLOW, "mode");
        helper.assertValueEqual(loadedClassic.getCustomName().getString(), "Alpha", "name");
        helper.assertTrue(loadedClassic.isArmorHidden(EquipmentSlot.HEAD), "armor visibility did not round-trip");
        helper.assertTrue(loadedClassic.isCombatDutyEnabled(CombatDuty.ASSIST_STRANGERS), "assist strangers did not round-trip");
        helper.assertTrue(loadedClassic.isCombatDutyEnabled(CombatDuty.RETALIATE_AGAINST_PLAYERS), "retaliate against players did not round-trip");
        helper.assertValueEqual(loadedClassic.getPersonalityId(), "dropzone:reluctant_pragmatist", "personality id did not round-trip");

        CompanionEntity slim = createCompanion(helper);
        slim.setSkinId("slim/bravo");
        CompanionEntity loadedSlim = loadCopy(helper, slim);
        helper.assertValueEqual(loadedSlim.getSkinId(), "slim/bravo", "slim skin id");

        CompoundTag olderSave = classic.saveWithoutId(new CompoundTag());
        olderSave.remove("SkinId");
        olderSave.remove("SkinUrl");
        olderSave.remove("SkinUrlSlim");
        olderSave.remove("Mode");
        CompanionEntity loadedOlderSave = createCompanion(helper);
        loadedOlderSave.load(olderSave);
        helper.assertValueEqual(loadedOlderSave.getSkinId(), "", "missing skin default");
        helper.assertValueEqual(loadedOlderSave.getSkinUrl(), "", "missing skin url default");
        helper.assertTrue(!loadedOlderSave.isSkinUrlSlim(), "missing skin url slim default");
        helper.assertValueEqual(loadedOlderSave.getMode(), CompanionMode.WANDER, "missing mode default");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void relationshipDataRoundTrips(GameTestHelper helper) {
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();

        CompanionEntity companion = createCompanion(helper);
        helper.assertValueEqual(companion.getRelationship(playerA), RelationshipData.EMPTY, "unset relationship should read as EMPTY");
        helper.assertValueEqual(companion.getRelationship(playerA).tier(), RelationshipTier.STRANGER, "unset relationship should be STRANGER tier");

        RelationshipData dataA = RelationshipData.EMPTY
                .withPoints(180)
                .withMemoryEntryAdded(new RelationshipMemoryEntry("bark.ore_found", 100L, "diamond ore"))
                .withMemoryEntryAdded(new RelationshipMemoryEntry("gift.liked", 250L, ""));
        companion.setRelationship(playerA, dataA);
        companion.setRelationship(playerB, RelationshipData.EMPTY.withPoints(10));

        CompanionEntity loaded = loadCopy(helper, companion);

        RelationshipData loadedA = loaded.getRelationship(playerA);
        helper.assertValueEqual(loadedA.points(), 180, "player A points did not round-trip");
        helper.assertValueEqual(loadedA.tier(), RelationshipTier.FRIEND, "player A tier did not round-trip");
        helper.assertValueEqual(loadedA.memoryLog().size(), 2, "player A memory log size did not round-trip");
        helper.assertValueEqual(loadedA.memoryLog().get(0).triggerKey(), "bark.ore_found", "player A first memory entry did not round-trip");
        helper.assertValueEqual(loadedA.memoryLog().get(0).detail(), "diamond ore", "player A first memory entry's detail did not round-trip");
        helper.assertValueEqual(loadedA.memoryLog().get(1).gameTime(), 250L, "player A second memory entry timestamp did not round-trip");

        RelationshipData loadedB = loaded.getRelationship(playerB);
        helper.assertValueEqual(loadedB.points(), 10, "player B points did not round-trip");
        helper.assertValueEqual(loadedB.tier(), RelationshipTier.STRANGER, "player B tier did not round-trip");

        helper.assertValueEqual(loaded.getRelationship(UUID.randomUUID()), RelationshipData.EMPTY, "unrelated player should still read as EMPTY");

        RelationshipData capped = RelationshipData.EMPTY;
        for (int i = 0; i < RelationshipData.MAX_MEMORY_ENTRIES + 5; i++) {
            capped = capped.withMemoryEntryAdded(new RelationshipMemoryEntry("bark.test." + i, i, ""));
        }
        helper.assertValueEqual(capped.memoryLog().size(), RelationshipData.MAX_MEMORY_ENTRIES, "memory log did not cap at MAX_MEMORY_ENTRIES");
        helper.assertValueEqual(capped.memoryLog().get(0).triggerKey(), "bark.test.5", "memory log did not evict oldest entries first");

        CompoundTag olderSave = companion.saveWithoutId(new CompoundTag());
        olderSave.remove("Relationships");
        CompanionEntity loadedOlderSave = createCompanion(helper);
        loadedOlderSave.load(olderSave);
        helper.assertValueEqual(
                loadedOlderSave.getRelationship(playerA), RelationshipData.EMPTY, "missing Relationships tag should degrade to EMPTY, not crash"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workJobSettingsRoundTrip(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setJobEnabled(WorkJob.FARMING, false);
        WorkJobSettings miningSettings = new WorkJobSettings(2, new int[] {1, 3}, new boolean[0]);
        companion.setWorkJobSettings(WorkJob.MINING, miningSettings);
        Set<ResourceLocation> whitelist = Set.of(
                ResourceLocation.withDefaultNamespace("iron_ore"), ResourceLocation.withDefaultNamespace("diamond_ore")
        );
        companion.setWorkJobWhitelist(WorkJob.MINING, whitelist);
        Set<ResourceLocation> blacklist = Set.of(ResourceLocation.withDefaultNamespace("stone"));
        companion.setWorkJobBlacklist(WorkJob.MINING, blacklist);

        CompanionEntity loaded = loadCopy(helper, companion);

        helper.assertTrue(loaded.isJobEnabled(WorkJob.MINING), "mining enabled did not round-trip");
        helper.assertFalse(loaded.isJobEnabled(WorkJob.FARMING), "farming disabled did not round-trip");
        WorkJobSettings loadedMiningSettings = loaded.getWorkJobSettings(WorkJob.MINING);
        helper.assertValueEqual(loadedMiningSettings.fieldIndex(), miningSettings.fieldIndex(), "mining field index");
        helper.assertTrue(
                Arrays.equals(loadedMiningSettings.sliderIndices(), miningSettings.sliderIndices()), "mining slider indices"
        );
        helper.assertTrue(
                Arrays.equals(loadedMiningSettings.taskToggles(), miningSettings.taskToggles()), "mining task toggles"
        );
        helper.assertValueEqual(loaded.getWorkJobWhitelist(WorkJob.MINING), whitelist, "mining whitelist");
        helper.assertValueEqual(loaded.getWorkJobBlacklist(WorkJob.MINING), blacklist, "mining blacklist");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workRadiusAppliesWhileJobRunsAndReverts(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setHomeRadius(20);
        companion.setWorkRadius(70);

        companion.aiStep();
        helper.assertValueEqual((int) companion.getRestrictRadius(), 20, "home radius applied while no job is running");

        companion.setWorkJobRunning(true);
        companion.aiStep();
        helper.assertValueEqual((int) companion.getRestrictRadius(), 70, "work radius did not apply while a job runs");

        companion.setWorkJobRunning(false);
        companion.aiStep();
        helper.assertValueEqual((int) companion.getRestrictRadius(), 20, "home radius was not restored after the job stopped");

        CompanionEntity loaded = loadCopy(helper, companion);
        helper.assertValueEqual(loaded.getWorkRadius(), 70, "work radius did not round-trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jobGoalDistinguishesInterruptedFromReleased(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);

        List<ControlLossReason> reasons = new ArrayList<>();
        var probe = new WorkJobBehavior() {
            boolean active = true;

            @Override
            public boolean isActive(CompanionEntity c) {
                return this.active;
            }

            @Override
            public void onGainControl(CompanionEntity c) {}

            @Override
            public void tick(CompanionEntity c) {}

            @Override
            public void onLoseControl(CompanionEntity c, ControlLossReason reason) {
                reasons.add(reason);
            }
        };
        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> job == WorkJob.MINING ? probe : null);

        helper.runAfterDelay(45, () -> {
            helper.assertTrue(goal.canUse(), "goal did not want to start with an active enabled job");
            goal.start();
            goal.stop();
            helper.assertValueEqual(reasons.size(), 1, "expected exactly one control-loss notification");
            helper.assertValueEqual(
                    reasons.get(0), ControlLossReason.INTERRUPTED,
                    "a still-active job stopped externally was not reported as interrupted"
            );
            helper.assertFalse(companion.isOnBreak(), "an interrupted job incorrectly started a break");

            helper.runAfterDelay(45, () -> {
                helper.assertTrue(goal.canUse(), "goal did not want to restart with an active enabled job");
                goal.start();
                probe.active = false;
                goal.stop();
                helper.assertValueEqual(reasons.size(), 2, "expected a second control-loss notification");
                helper.assertValueEqual(
                        reasons.get(1), ControlLossReason.RELEASED,
                        "a job that finished on its own was not reported as released"
                );
                helper.assertFalse(
                        companion.isOnBreak(),
                        "running out of work must not start a break - breaks are earned by a full work stretch, so the next job can start at once"
                );
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void jobGoalDoesNotStartABreakWhenTheModeLeavesHome(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);

        List<ControlLossReason> reasons = new ArrayList<>();
        var probe = new WorkJobBehavior() {
            @Override
            public boolean isActive(CompanionEntity c) {
                return true;
            }

            @Override
            public void onGainControl(CompanionEntity c) {}

            @Override
            public void tick(CompanionEntity c) {}

            @Override
            public void onLoseControl(CompanionEntity c, ControlLossReason reason) {
                reasons.add(reason);
            }
        };
        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> job == WorkJob.MINING ? probe : null);

        helper.assertTrue(goal.canUse(), "goal did not want to start with an active enabled job");
        goal.start();
        companion.setMode(CompanionMode.FOLLOW);
        helper.assertFalse(goal.canContinueToUse(), "the job goal must yield as soon as the companion leaves Home mode");
        goal.stop();
        helper.assertValueEqual(reasons.size(), 1, "expected exactly one control-loss notification");
        helper.assertValueEqual(reasons.get(0), ControlLossReason.RELEASED, "leaving Home mode should still release the job");
        helper.assertFalse(
                companion.isOnBreak(),
                "leaving Home mode must not start a break - the companion would otherwise refuse to work for the whole break window once sent back Home"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void forcedJobRequestStopsTheRunningJobAndSelectsTheForcedJobAheadOfThePriorityOrder(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.setJobTier(WorkJob.FISHING, 2);

        List<ControlLossReason> reasons = new ArrayList<>();
        var alwaysActive = new WorkJobBehavior() {
            @Override
            public boolean isActive(CompanionEntity c) {
                return true;
            }

            @Override
            public void onGainControl(CompanionEntity c) {}

            @Override
            public void tick(CompanionEntity c) {}

            @Override
            public void onLoseControl(CompanionEntity c, ControlLossReason reason) {
                reasons.add(reason);
            }
        };
        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> alwaysActive);

        helper.assertTrue(goal.canUse(), "goal did not want to start with active enabled jobs");
        helper.assertValueEqual(goal.activeJob(), WorkJob.FISHING, "normal selection should follow the tiers");
        goal.start();
        helper.assertTrue(goal.canContinueToUse(), "the running job should continue while nothing is forced");

        companion.requestForcedJob(WorkJob.MINING);
        helper.assertFalse(goal.canContinueToUse(), "a pending forced job must stop the running job instead of waiting for its slice to end");
        goal.stop();
        helper.assertValueEqual(reasons.get(0), ControlLossReason.INTERRUPTED, "a job stopped by a forced request is interrupted, not released");
        helper.assertFalse(companion.isOnBreak(), "a forced job switch must not start a break");

        helper.assertTrue(goal.canUse(), "the forced job should be selectable immediately, bypassing the evaluation throttle");
        helper.assertValueEqual(goal.activeJob(), WorkJob.MINING, "the forced job should be selected ahead of a better tier");
        helper.assertFalse(companion.isForcedJobSwitchPending(), "selecting the forced job should consume the switch request");
        helper.assertValueEqual(companion.forcedJob(), WorkJob.MINING, "the forced job stays forced until it runs out of work");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void forcedJobStaysAheadOfHigherTiersUntilItRunsOutOfWork(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setJobEnabled(WorkJob.FARMING, true);
        companion.setJobTier(WorkJob.FARMING, 1);
        companion.setJobTier(WorkJob.MINING, 4);

        boolean[] miningHasWork = {true};
        WorkJobBehavior mining = probe(c -> miningHasWork[0]);
        WorkJobBehavior farming = probe(c -> true);
        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> job == WorkJob.MINING ? mining : job == WorkJob.FARMING ? farming : null);

        companion.requestForcedJob(WorkJob.MINING);
        helper.assertTrue(goal.canUse(), "the forced job should be selectable");
        helper.assertValueEqual(goal.activeJob(), WorkJob.MINING, "the forced tier 4 job must beat an unforced tier 1 job with work");
        goal.start();

        companion.markWorkCheckpoint();
        helper.assertTrue(goal.canContinueToUse(), "a forced job must not yield to a higher tier at a checkpoint");
        goal.stop();

        helper.assertTrue(goal.canUse(), "the forced job should be reselected after an external stop");
        helper.assertValueEqual(goal.activeJob(), WorkJob.MINING, "the forced job stays forced across stops");
        goal.start();

        miningHasWork[0] = false;
        helper.assertFalse(goal.canContinueToUse(), "a forced job with no work left must release");
        goal.stop();
        helper.assertTrue(goal.canUse(), "normal selection should resume once the forced job is out of work");
        helper.assertValueEqual(goal.activeJob(), WorkJob.FARMING, "with the forced job exhausted, the tier 1 job should win");
        helper.assertTrue(companion.forcedJob() == null, "an exhausted forced job should be cleared");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jobGoalYieldsToAHigherTierJobOnlyAtACheckpoint(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setJobEnabled(WorkJob.FARMING, true);
        companion.setJobTier(WorkJob.MINING, 2);
        companion.setJobTier(WorkJob.FARMING, 1);

        boolean[] farmingHasWork = {false};
        List<ControlLossReason> reasons = new ArrayList<>();
        WorkJobBehavior mining = probe(c -> true, reasons::add);
        WorkJobBehavior farming = probe(c -> farmingHasWork[0]);
        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> job == WorkJob.MINING ? mining : job == WorkJob.FARMING ? farming : null);

        helper.assertTrue(goal.canUse(), "goal should start the only job with work");
        helper.assertValueEqual(goal.activeJob(), WorkJob.MINING, "mining should run while farming has nothing to do");
        goal.start();

        farmingHasWork[0] = true;
        helper.assertTrue(goal.canContinueToUse(), "a higher tier gaining work must not interrupt mid-unit, only at a checkpoint");

        companion.markWorkCheckpoint();
        helper.assertFalse(goal.canContinueToUse(), "at a checkpoint the running tier 2 job must yield to the tier 1 job with work");
        goal.stop();
        helper.assertValueEqual(reasons.get(0), ControlLossReason.YIELDED, "a checkpoint yield is reported as YIELDED, not interrupted or released");
        helper.assertFalse(companion.isOnBreak(), "yielding to a higher tier must not start a break");

        helper.assertTrue(goal.canUse(), "the yield should be followed by an immediate reselection");
        helper.assertValueEqual(goal.activeJob(), WorkJob.FARMING, "the tier 1 job should take over");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jobGoalDoesNotYieldToAnEqualOrLowerTierJobBeforeTheStretchEnds(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.setJobEnabled(WorkJob.FARMING, true);
        companion.setJobTier(WorkJob.FARMING, 4);

        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> probe(c -> true));

        helper.assertTrue(goal.canUse(), "goal should start");
        helper.assertValueEqual(goal.activeJob(), WorkJob.MINING, "the first job in the fixed job order wins among equal, never-served tier 3 jobs");
        goal.start();

        for (int i = 0; i < 200; i++) {
            goal.tick();
        }
        companion.markWorkCheckpoint();
        helper.assertTrue(goal.canContinueToUse(), "same-tier and lower-tier peers must wait for the stretch to end, not preempt at every checkpoint");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void jobGoalEndsTheStretchAtACheckpointAndStartsABreak(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setJobTimerTicks(0);
        helper.assertValueEqual(companion.getJobTimerTicks(), 6000, "expected the job timer to clamp to its smallest step for this test");

        List<ControlLossReason> reasons = new ArrayList<>();
        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> job == WorkJob.MINING ? probe(c -> true, reasons::add) : null);

        helper.assertTrue(goal.canUse(), "goal should start");
        goal.start();
        for (int i = 0; i < companion.getJobTimerTicks() - 1; i++) {
            goal.tick();
        }
        companion.markWorkCheckpoint();
        helper.assertTrue(goal.canContinueToUse(), "one tick short of the work stretch, a checkpoint must not end it");

        goal.tick();
        helper.assertTrue(goal.canContinueToUse(), "reaching the stretch limit mid-unit must not stop the job until the next checkpoint");

        helper.runAfterDelay(CompanionJobGoal.CHECKPOINT_INTERVAL_TICKS + 1, () -> {
            companion.markWorkCheckpoint();
            helper.assertFalse(goal.canContinueToUse(), "an exhausted work stretch must end at the next checkpoint");
            goal.stop();
            helper.assertValueEqual(reasons.get(0), ControlLossReason.YIELDED, "a stretch ending is a yield, so the behavior releases its claim for peers");
            helper.assertTrue(companion.isOnBreak(), "an exhausted stretch with breaks enabled must start a break");
            helper.assertValueEqual(companion.workedTicksSinceBreak(), 0, "starting a break resets the work stretch");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void jobGoalRotatesToTheLeastRecentlyServedPeerWhenTheStretchEndsWithBreaksDisabled(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setMode(CompanionMode.HOME);
        companion.setBreaksEnabled(false);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.setJobTimerTicks(0);

        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> probe(c -> true));

        helper.assertTrue(goal.canUse(), "goal should start");
        helper.assertValueEqual(goal.activeJob(), WorkJob.MINING, "mining is first in the fixed job order");
        goal.start();
        for (int i = 0; i < companion.getJobTimerTicks(); i++) {
            goal.tick();
        }
        companion.markWorkCheckpoint();
        helper.assertFalse(goal.canContinueToUse(), "an exhausted stretch must end at a checkpoint even with breaks disabled");
        goal.stop();
        helper.assertFalse(companion.isOnBreak(), "breaks are disabled, so no break should start");

        helper.assertTrue(goal.canUse(), "the next job should be selected immediately");
        helper.assertValueEqual(goal.activeJob(), WorkJob.FISHING, "the never-served same-tier peer must be served before the job that just ran");
        goal.start();
        for (int i = 0; i < companion.getJobTimerTicks(); i++) {
            goal.tick();
        }
        helper.runAfterDelay(CompanionJobGoal.CHECKPOINT_INTERVAL_TICKS + 1, () -> {
            companion.markWorkCheckpoint();
            helper.assertFalse(goal.canContinueToUse(), "the second stretch should end too");
            goal.stop();
            helper.assertTrue(goal.canUse(), "selection should continue");
            helper.assertValueEqual(goal.activeJob(), WorkJob.MINING, "rotation should come back around to the job served longest ago");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void jobTiersClampAndRoundTrip(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        helper.assertValueEqual(companion.getJobTier(WorkJob.MINING), CompanionEntity.DEFAULT_JOB_TIER, "every job should default to tier 3");

        companion.setJobTier(WorkJob.FARMING, 1);
        companion.setJobTier(WorkJob.MINING, 9);
        companion.setJobTier(WorkJob.FISHING, -2);
        helper.assertValueEqual(companion.getJobTier(WorkJob.MINING), CompanionEntity.MAX_JOB_TIER, "tier did not clamp to the maximum");
        helper.assertValueEqual(companion.getJobTier(WorkJob.FISHING), CompanionEntity.MIN_JOB_TIER, "tier did not clamp to the minimum");
        helper.assertValueEqual(companion.getJobTier(WorkJob.HUSBANDRY), CompanionEntity.DEFAULT_JOB_TIER, "untouched jobs should keep the default tier");

        CompanionEntity loaded = loadCopy(helper, companion);
        helper.assertValueEqual(loaded.getJobTier(WorkJob.FARMING), 1, "tier did not round-trip");
        helper.assertValueEqual(loaded.getJobTier(WorkJob.MINING), CompanionEntity.MAX_JOB_TIER, "clamped tier did not round-trip");
        helper.succeed();
    }

    private static WorkJobBehavior probe(Predicate<CompanionEntity> hasWork) {
        return probe(hasWork, reason -> {});
    }

    private static WorkJobBehavior probe(Predicate<CompanionEntity> hasWork, java.util.function.Consumer<ControlLossReason> onLoseControl) {
        return new WorkJobBehavior() {
            @Override
            public boolean isActive(CompanionEntity c) {
                return hasWork.test(c);
            }

            @Override
            public void onGainControl(CompanionEntity c) {}

            @Override
            public void tick(CompanionEntity c) {}

            @Override
            public void onLoseControl(CompanionEntity c, ControlLossReason reason) {
                onLoseControl.accept(reason);
            }
        };
    }

    @GameTest(template = "empty")
    public static void breakSettingsClampAndRoundTrip(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setBreaksEnabled(false);
        companion.setBreakDurationTicks(2500);
        helper.assertValueEqual(companion.getBreakDurationTicks(), 2400, "break duration did not snap to the nearest step");

        companion.setBreakDurationTicks(50);
        helper.assertValueEqual(companion.getBreakDurationTicks(), CompanionEntity.MIN_BREAK_DURATION_TICKS, "break duration did not clamp to the minimum");

        companion.setBreakDurationTicks(999999);
        helper.assertValueEqual(companion.getBreakDurationTicks(), CompanionEntity.MAX_BREAK_DURATION_TICKS, "break duration did not clamp to the maximum");

        companion.setBreakDurationTicks(1800);
        CompanionEntity loaded = loadCopy(helper, companion);
        helper.assertFalse(loaded.isBreaksEnabled(), "breaksEnabled did not round-trip");
        helper.assertValueEqual(loaded.getBreakDurationTicks(), 1800, "break duration did not round-trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jobTimerSnapsToNearestStepAndRoundTrips(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);

        companion.setJobTimerTicks(7000);
        helper.assertValueEqual(companion.getJobTimerTicks(), 6000, "job timer did not snap to the nearest step below");

        companion.setJobTimerTicks(16000);
        helper.assertValueEqual(companion.getJobTimerTicks(), 18000, "job timer did not snap to the nearest step above");

        companion.setJobTimerTicks(0);
        helper.assertValueEqual(companion.getJobTimerTicks(), 6000, "job timer did not clamp to the smallest step for an out-of-range value");

        companion.setJobTimerTicks(999999);
        helper.assertValueEqual(companion.getJobTimerTicks(), 36000, "job timer did not clamp to the largest step for an out-of-range value");

        companion.setJobTimerTicks(12000);
        CompanionEntity loaded = loadCopy(helper, companion);
        helper.assertValueEqual(loaded.getJobTimerTicks(), 12000, "job timer did not round-trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void assignedStorageDepositsCargoNotHotbar(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        companion.setHomePos(helper.absolutePos(new BlockPos(0, 2, 0)), helper.getLevel().dimension());

        companion.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.IRON_ORE, 40));

        Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
        boolean depositedAny = AssignedStorage.depositCargo(companion, chest);

        helper.assertTrue(depositedAny, "expected cargo to be deposited");
        helper.assertTrue(companion.getInventory().getItem(0).is(Items.DIAMOND_PICKAXE), "hotbar item should not be touched");
        helper.assertTrue(companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE).isEmpty(), "cargo slot should be emptied into the chest");

        int totalIronOre = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (chest.getItem(slot).is(Items.IRON_ORE)) {
                totalIronOre += chest.getItem(slot).getCount();
            }
        }
        helper.assertValueEqual(totalIronOre, 40, "iron ore was not fully deposited into the chest");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void assignedStorageLeavesRemainderWhenDestinationIsFull(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        companion.setHomePos(helper.absolutePos(new BlockPos(0, 2, 0)), helper.getLevel().dimension());

        Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.COBBLESTONE, 32));

        boolean depositedAny = AssignedStorage.depositCargo(companion, chest);

        helper.assertFalse(depositedAny, "nothing should have been deposited into a full chest");
        helper.assertValueEqual(companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE).getCount(), 32, "cargo should be unchanged when storage is full");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void assignedStorageInsertIntoCargoSkipsHotbar(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));

        ItemStack remainder = AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.RAW_IRON, 5));

        helper.assertTrue(remainder.isEmpty(), "expected the full stack to be inserted into cargo");
        helper.assertTrue(companion.getInventory().getItem(0).is(Items.DIAMOND_PICKAXE), "hotbar slot should not receive cargo insertions");
        boolean foundInCargo = false;
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
            ItemStack stack = companion.getInventory().getItem(slot);
            if (stack.is(Items.RAW_IRON) && stack.getCount() == 5) {
                foundInCargo = true;
            }
        }
        helper.assertTrue(foundInCargo, "raw iron was not inserted into a cargo slot");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionPicksUpGroundItemsDirectlyIntoCargo(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        helper.assertTrue(companion.canPickUpLoot(), "companion should always be willing to pick up ground items, like a player walking over them");

        ItemEntity itemEntity = new ItemEntity(helper.getLevel(), 0, 0, 0, new ItemStack(Items.OAK_SAPLING, 2));
        companion.pickUpItem(itemEntity);

        helper.assertTrue(itemEntity.isRemoved(), "a fully picked-up item entity should be discarded from the world");
        boolean foundInCargo = false;
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
            ItemStack stack = companion.getInventory().getItem(slot);
            if (stack.is(Items.OAK_SAPLING) && stack.getCount() == 2) {
                foundInCargo = true;
            }
        }
        helper.assertTrue(foundInCargo, "picked-up items should land in cargo rather than being auto-equipped or discarded");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionPartiallyPicksUpGroundItemWhenCargoIsAlmostFull(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            cargo.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        cargo.setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.COBBLESTONE, 60));

        ItemEntity itemEntity = new ItemEntity(helper.getLevel(), 0, 0, 0, new ItemStack(Items.COBBLESTONE, 10));
        companion.pickUpItem(itemEntity);

        helper.assertFalse(itemEntity.isRemoved(), "an item entity should survive when only part of its stack fits in cargo");
        helper.assertValueEqual(itemEntity.getItem().getCount(), 6, "the leftover count on the ground should reflect only what did not fit");
        helper.assertValueEqual(cargo.getItem(CompanionEntity.HOTBAR_SIZE).getCount(), 64, "cargo should have absorbed only as much as it had room for");
        helper.succeed();
    }

    private static CompanionEntity setUpHomeMiner(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.MINING, true);
        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        return companion;
    }

    private static void placeExposedOre(GameTestHelper helper, BlockPos pos, BlockState ore, BlockPos... keepIntact) {
        Set<BlockPos> keep = Set.of(keepIntact);
        for (Direction face : Direction.values()) {
            BlockPos neighbor = pos.relative(face);
            if (!keep.contains(neighbor)) {
                helper.getLevel().setBlockAndUpdate(neighbor, Blocks.AIR.defaultBlockState());
            }
        }
        helper.getLevel().setBlockAndUpdate(pos, ore);
    }

    @GameTest(template = "empty")
    public static void miningFindsAndMinesExposedOreIntoCargo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));

        BlockPos orePos = helper.absolutePos(new BlockPos(1, 2, 0));
        placeExposedOre(helper, orePos, Blocks.IRON_ORE.defaultBlockState());

        helper.assertTrue(CompanionMiningController.isActive(companion), "expected mining to find the exposed ore");
        helper.assertValueEqual(companion.getMiningState().targetPos(), orePos, "wrong mining target chosen");

        CompanionMiningController.tick(companion);

        helper.assertTrue(helper.getLevel().getBlockState(orePos).isAir(), "ore block was not mined");
        helper.assertTrue(companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_PICKAXE), "pickaxe was not equipped from hotbar");
        boolean gotRawIron = false;
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
            if (companion.getInventory().getItem(slot).is(Items.RAW_IRON)) {
                gotRawIron = true;
            }
        }
        helper.assertTrue(gotRawIron, "mined ore drops were not deposited into cargo");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningNeverTargetsOreOnlyExposedToLava(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);

        BlockPos orePos = helper.absolutePos(new BlockPos(2, 2, 0));
        for (Direction face : Direction.values()) {
            helper.getLevel().setBlockAndUpdate(orePos.relative(face), Blocks.STONE.defaultBlockState());
        }
        helper.getLevel().setBlockAndUpdate(orePos.relative(Direction.UP), Blocks.LAVA.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(orePos, Blocks.IRON_ORE.defaultBlockState());

        CompanionMiningController.isActive(companion);
        helper.assertTrue(
                !orePos.equals(companion.getMiningState().targetPos()), "ore exposed only via lava should never be targeted"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningTargetsOreWithAtLeastOneSafeFace(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));

        BlockPos orePos = helper.absolutePos(new BlockPos(2, 2, 0));
        for (Direction face : Direction.values()) {
            helper.getLevel().setBlockAndUpdate(orePos.relative(face), Blocks.STONE.defaultBlockState());
        }
        helper.getLevel().setBlockAndUpdate(orePos.relative(Direction.NORTH), Blocks.WATER.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(orePos.relative(Direction.UP), Blocks.AIR.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(orePos, Blocks.IRON_ORE.defaultBlockState());

        helper.assertTrue(CompanionMiningController.isActive(companion), "ore with a safe open face should be targeted despite an adjacent fluid");
        helper.assertValueEqual(companion.getMiningState().targetPos(), orePos, "wrong mining target chosen");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningIdleWhenMobGriefingDisabled(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        BlockPos orePos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(orePos, Blocks.IRON_ORE.defaultBlockState());

        GameRules.BooleanValue mobGriefing = helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        mobGriefing.set(false, helper.getLevel().getServer());
        try {
            helper.assertFalse(CompanionMiningController.isActive(companion), "mining should respect mobGriefing being disabled");
        } finally {
            mobGriefing.set(true, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningSkipsExposedOreWithNoReachablePath(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);

        BlockPos orePos = helper.absolutePos(new BlockPos(10, 2, 10));
        BlockPos bubble = orePos.above();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos pos = orePos.offset(dx, dy, dz);
                    if (pos.equals(orePos) || pos.equals(bubble)) {
                        continue;
                    }
                    helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                }
            }
        }
        helper.getLevel().setBlockAndUpdate(bubble, Blocks.AIR.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(orePos, Blocks.IRON_ORE.defaultBlockState());

        helper.assertFalse(
                CompanionMiningController.isActive(companion),
                "ore exposed only into a sealed pocket with no external opening should never be reachable"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningBlacklistExcludesConfiguredOre(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setWorkJobBlacklist(WorkJob.MINING, Set.of(BuiltInRegistries.ITEM.getKey(Items.IRON_ORE)));

        BlockPos orePos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(orePos, Blocks.IRON_ORE.defaultBlockState());

        CompanionMiningController.isActive(companion);
        helper.assertTrue(!orePos.equals(companion.getMiningState().targetPos()), "blacklisted ore should never be targeted");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningWhitelistRestrictsToConfiguredOres(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        companion.setWorkJobWhitelist(WorkJob.MINING, Set.of(BuiltInRegistries.ITEM.getKey(Items.DIAMOND_ORE)));

        BlockPos ironPos = helper.absolutePos(new BlockPos(1, 2, 0));
        placeExposedOre(helper, ironPos, Blocks.IRON_ORE.defaultBlockState());
        CompanionMiningController.isActive(companion);
        helper.assertTrue(
                !ironPos.equals(companion.getMiningState().targetPos()), "non-whitelisted ore should be skipped when a whitelist is set"
        );
        CompanionMiningController.debugReset(companion);

        BlockPos diamondPos = helper.absolutePos(new BlockPos(2, 2, 0));
        placeExposedOre(helper, diamondPos, Blocks.DIAMOND_ORE.defaultBlockState(), ironPos);
        helper.assertTrue(CompanionMiningController.isActive(companion), "whitelisted ore should be targeted");
        helper.assertValueEqual(companion.getMiningState().targetPos(), diamondPos, "whitelisted ore was not selected as the target");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningScoutReportsNoWorkWithoutAPickaxeThatCanActuallyMineTheOre(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);

        BlockPos orePos = helper.absolutePos(new BlockPos(1, 2, 0));
        placeExposedOre(helper, orePos, Blocks.DIAMOND_ORE.defaultBlockState());

        CompanionMiningController.isActive(companion);
        helper.assertTrue(
                !orePos.equals(companion.getMiningState().targetPos()),
                "with no pickaxe at all Scout must not target ore it cannot mine - it would otherwise walk there, fail, and repeat on every retry"
        );

        companion.getInventory().setItem(0, new ItemStack(Items.WOODEN_PICKAXE));
        CompanionMiningController.isActive(companion);
        helper.assertTrue(
                !orePos.equals(companion.getMiningState().targetPos()), "a pickaxe too weak to get drops from the ore is the same as no pickaxe"
        );

        companion.getInventory().setItem(1, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(CompanionMiningController.isActive(companion), "a pickaxe that can mine the ore should make Scout active again");
        helper.assertValueEqual(companion.getMiningState().targetPos(), orePos, "the ore should be targeted once a capable pickaxe is in the hotbar");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningFreeRoamToggleGatesOnlyNewTargetSelection(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));

        BlockPos orePos = helper.absolutePos(new BlockPos(1, 2, 0));
        placeExposedOre(helper, orePos, Blocks.IRON_ORE.defaultBlockState());

        WorkJobSettings defaultSettings = companion.getWorkJobSettings(WorkJob.MINING);
        companion.setWorkJobSettings(
                WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {false})
        );
        helper.assertFalse(CompanionMiningController.isActive(companion), "disabling free-roam mining should stop Scout from selecting loose ore");

        companion.setWorkJobSettings(
                WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {true})
        );
        helper.assertTrue(CompanionMiningController.isActive(companion), "re-enabling free-roam mining should let Scout target ore again");
        helper.assertValueEqual(companion.getMiningState().targetPos(), orePos, "ore should be selected once free-roam mining is re-enabled");
        helper.succeed();
    }

    private static LongSupplier expiredScanClock() {
        long[] calls = {0L};
        return () -> calls[0]++ == 0L ? 0L : 10_000_000L;
    }

    private static CompanionEntity setUpHomeMinerWithAPickaxe(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        return companion;
    }

    @GameTest(template = "empty")
    public static void miningScoutStillFindsTheOreBesideItAfterItsTimeBudgetHasRunOut(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMinerWithAPickaxe(helper);
        BlockPos orePos = helper.absolutePos(new BlockPos(1, 2, 0));
        placeExposedOre(helper, orePos, Blocks.IRON_ORE.defaultBlockState());

        helper.assertValueEqual(
                CompanionMiningController.findScoutTarget(companion, expiredScanClock()), Optional.of(orePos),
                "an ore beside the companion must be found even when the scan's time budget is already spent"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningScoutStillFindsAnOreWithinReachAfterItsTimeBudgetHasRunOut(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMinerWithAPickaxe(helper);
        BlockPos orePos = helper.absolutePos(new BlockPos(4, 2, 0));
        placeExposedOre(helper, orePos, Blocks.IRON_ORE.defaultBlockState());

        helper.assertValueEqual(
                CompanionMiningController.findScoutTarget(companion, expiredScanClock()), Optional.of(orePos),
                "the scan must examine everything the companion can mine from where it stands before it honors its time budget"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void miningScoutStopsForAnOreBeyondReachOnceItsTimeBudgetHasRunOut(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMinerWithAPickaxe(helper);
        placeExposedOre(helper, helper.absolutePos(new BlockPos(5, 2, 0)), Blocks.IRON_ORE.defaultBlockState());

        helper.assertValueEqual(
                CompanionMiningController.findScoutTarget(companion, expiredScanClock()), Optional.empty(),
                "an ore beyond reach must not be pursued, and its path probe must not start, once the time budget is spent"
        );
        helper.succeed();
    }

    private static CompanionEntity setUpHomeWoodcutter(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.WOOD_CUTTING, true);
        companion.setWorkJobSettings(WorkJob.WOOD_CUTTING, new WorkJobSettings(0, new int[] {0}, new boolean[] {true}));
        return companion;
    }

    @GameTest(template = "empty")
    public static void woodCuttingStaysInsideGrovesUnlessFreeRoamIsEnabled(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.setWorkJobSettings(WorkJob.WOOD_CUTTING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));

        BlockPos logPos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(logPos, Blocks.OAK_LOG.defaultBlockState());

        helper.assertFalse(
                CompanionWoodCuttingController.isActive(companion),
                "with the Free-Roam toggle never set, Wood Cutting must ignore loose trees and only work Grove Work Sites"
        );

        companion.setWorkJobSettings(WorkJob.WOOD_CUTTING, new WorkJobSettings(0, new int[] {0}, new boolean[] {true}));
        helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "opting into Free-Roam Wood Cutting should target the loose tree");
        helper.assertValueEqual(companion.getWoodCuttingState().targetPos(), logPos, "the loose log should be the free-roam target");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void woodCuttingFindsAndChopsExposedLogIntoCargo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));

        BlockPos logPos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(logPos, Blocks.OAK_LOG.defaultBlockState());

        helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "expected wood cutting to find the exposed log");
        helper.assertValueEqual(companion.getWoodCuttingState().targetPos(), logPos, "wrong wood cutting target chosen");

        CompanionWoodCuttingController.tick(companion);

        helper.assertTrue(helper.getLevel().getBlockState(logPos).isAir(), "log block was not chopped");
        helper.assertTrue(companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_AXE), "axe was not equipped from hotbar");
        boolean gotLog = false;
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
            if (companion.getInventory().getItem(slot).is(Items.OAK_LOG)) {
                gotLog = true;
            }
        }
        helper.assertTrue(gotLog, "chopped log was not deposited into cargo");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void woodCuttingClimbsWholeTrunkOneLogAtATime(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));

        BlockPos base = helper.absolutePos(new BlockPos(1, 2, 0));
        int trunkHeight = 6;
        for (int i = 0; i < trunkHeight; i++) {
            helper.getLevel().setBlockAndUpdate(base.above(i), Blocks.OAK_LOG.defaultBlockState());
        }

        helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "expected wood cutting to find the trunk");
        helper.assertValueEqual(companion.getWoodCuttingState().targetPos(), base, "should start at the lowest exposed log");

        CompanionWoodCuttingController.tick(companion);
        helper.assertTrue(companion.getWoodCuttingState().isFelling(), "should keep felling the rest of the tree after the first chop");

        for (int i = 1; i < trunkHeight; i++) {
            BlockPos expected = base.above(i);
            helper.assertValueEqual(companion.getWoodCuttingState().targetPos(), expected, "wrong trunk log targeted at height " + i);
            CompanionWoodCuttingController.tick(companion);
        }

        for (int i = 0; i < trunkHeight; i++) {
            helper.assertTrue(helper.getLevel().getBlockState(base.above(i)).isAir(), "log at height " + i + " was not chopped");
        }
        int logCount = 0;
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
            ItemStack stack = companion.getInventory().getItem(slot);
            if (stack.is(Items.OAK_LOG)) {
                logCount += stack.getCount();
            }
        }
        helper.assertValueEqual(logCount, trunkHeight, "expected every trunk log in cargo");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void woodCuttingFellsTheWholeTreeFromAMidTrunkStartIncludingBranchesAndLogsBelow(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.OAK_SAPLING, 4));

        BlockPos base = helper.absolutePos(new BlockPos(3, 2, 0));
        helper.getLevel().setBlockAndUpdate(base.below(), Blocks.DIRT.defaultBlockState());
        int trunkHeight = 5;
        for (int i = 0; i < trunkHeight; i++) {
            helper.getLevel().setBlockAndUpdate(base.above(i), Blocks.OAK_LOG.defaultBlockState());
        }
        BlockPos branch = helper.absolutePos(new BlockPos(2, 6, 0));
        helper.getLevel().setBlockAndUpdate(branch, Blocks.OAK_LOG.defaultBlockState());
        BlockPos branchTip = helper.absolutePos(new BlockPos(1, 7, 1));
        helper.getLevel().setBlockAndUpdate(branchTip, Blocks.OAK_LOG.defaultBlockState());

        helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "expected wood cutting to find the tree");
        helper.assertValueEqual(
                companion.getWoodCuttingState().targetPos(), branchTip,
                "the nearest exposed log is a branch tip, the exact case that used to leave the rest of the tree standing"
        );

        int totalLogs = trunkHeight + 2;
        for (int i = 0; i < totalLogs; i++) {
            helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "felling should stay active until the whole tree is down");
            CompanionWoodCuttingController.tick(companion);
        }

        for (int i = 0; i < trunkHeight; i++) {
            helper.assertTrue(helper.getLevel().getBlockState(base.above(i)).isAir(), "trunk log at height " + i + " was not chopped");
        }
        helper.assertTrue(helper.getLevel().getBlockState(branch).isAir(), "the side branch was not chopped");
        helper.assertTrue(helper.getLevel().getBlockState(branchTip).isAir(), "the branch tip was not chopped");
        helper.assertFalse(companion.getWoodCuttingState().isFelling(), "felling should be finished once every log is down");
        helper.assertTrue(
                helper.getLevel().getBlockState(base).isAir(), "free-roam felling must not replant, even with a matching sapling in cargo"
        );
        helper.assertValueEqual(
                companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE).getCount(), 4, "free-roam felling must not consume saplings"
        );
        helper.assertFalse(CompanionWoodCuttingController.isActive(companion), "nothing should be left to fell, so no second trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void woodCuttingNeverTouchesLeaves(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));

        BlockPos logPos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(logPos, Blocks.OAK_LOG.defaultBlockState());
        BlockPos leafBesidePos = logPos.relative(Direction.NORTH);
        helper.getLevel().setBlockAndUpdate(leafBesidePos, Blocks.OAK_LEAVES.defaultBlockState());
        BlockPos leafAbovePos = logPos.above().relative(Direction.NORTH);
        helper.getLevel().setBlockAndUpdate(leafAbovePos, Blocks.OAK_LEAVES.defaultBlockState());

        helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "expected wood cutting to find the log next to leaves");
        CompanionWoodCuttingController.tick(companion);

        helper.assertTrue(helper.getLevel().getBlockState(logPos).isAir(), "log was not chopped");
        helper.assertTrue(helper.getLevel().getBlockState(leafBesidePos).is(Blocks.OAK_LEAVES), "leaves beside the log should be left alone");
        helper.assertTrue(helper.getLevel().getBlockState(leafAbovePos).is(Blocks.OAK_LEAVES), "leaves above the trunk should be left alone");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void woodCuttingReportsNoWorkWithoutAnAxe(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);

        BlockPos logPos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(logPos, Blocks.OAK_LOG.defaultBlockState());

        helper.assertFalse(
                CompanionWoodCuttingController.isActive(companion),
                "with no axe anywhere in the hotbar Wood Cutting must report no work instead of walking tree to tree failing every chop"
        );

        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));
        helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "an axe in the hotbar should make Wood Cutting active again");
        helper.assertValueEqual(companion.getWoodCuttingState().targetPos(), logPos, "the log should be targeted once an axe is available");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void woodCuttingBlacklistExcludesConfiguredLog(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.setWorkJobBlacklist(WorkJob.WOOD_CUTTING, Set.of(BuiltInRegistries.ITEM.getKey(Items.OAK_LOG)));

        BlockPos logPos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(logPos, Blocks.OAK_LOG.defaultBlockState());

        CompanionWoodCuttingController.isActive(companion);
        helper.assertTrue(!logPos.equals(companion.getWoodCuttingState().targetPos()), "blacklisted log should never be targeted");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void woodCuttingWhitelistRestrictsToConfiguredLogs(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));
        companion.setWorkJobWhitelist(WorkJob.WOOD_CUTTING, Set.of(BuiltInRegistries.ITEM.getKey(Items.SPRUCE_LOG)));

        BlockPos oakPos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(oakPos, Blocks.OAK_LOG.defaultBlockState());
        CompanionWoodCuttingController.isActive(companion);
        helper.assertTrue(
                !oakPos.equals(companion.getWoodCuttingState().targetPos()), "non-whitelisted log should be skipped when a whitelist is set"
        );
        CompanionWoodCuttingController.debugReset(companion);

        BlockPos sprucePos = helper.absolutePos(new BlockPos(2, 2, 0));
        helper.getLevel().setBlockAndUpdate(sprucePos, Blocks.SPRUCE_LOG.defaultBlockState());
        helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "whitelisted log should be targeted");
        helper.assertValueEqual(companion.getWoodCuttingState().targetPos(), sprucePos, "whitelisted log was not selected as the target");
        helper.succeed();
    }

    private static CompanionEntity setUpHomeWoodcutterWithAnAxe(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));
        return companion;
    }

    @GameTest(template = "empty")
    public static void woodCuttingScanStillFindsTheLogBesideItAfterItsTimeBudgetHasRunOut(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutterWithAnAxe(helper);
        BlockPos logPos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(logPos, Blocks.OAK_LOG.defaultBlockState());

        helper.assertValueEqual(
                CompanionWoodCuttingController.findScanTarget(companion, helper.getLevel(), expiredScanClock()), Optional.of(logPos),
                "a log beside the companion must be found even when the scan's time budget is already spent"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void woodCuttingScanStillFindsALogWithinReachAfterItsTimeBudgetHasRunOut(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutterWithAnAxe(helper);
        BlockPos logPos = helper.absolutePos(new BlockPos(4, 2, 0));
        helper.getLevel().setBlockAndUpdate(logPos, Blocks.OAK_LOG.defaultBlockState());

        helper.assertValueEqual(
                CompanionWoodCuttingController.findScanTarget(companion, helper.getLevel(), expiredScanClock()), Optional.of(logPos),
                "the scan must examine everything the companion can chop from where it stands before it honors its time budget"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void woodCuttingScanStopsForALogBeyondReachOnceItsTimeBudgetHasRunOut(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutterWithAnAxe(helper);
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(5, 2, 0)), Blocks.OAK_LOG.defaultBlockState());

        helper.assertValueEqual(
                CompanionWoodCuttingController.findScanTarget(companion, helper.getLevel(), expiredScanClock()), Optional.empty(),
                "a log beyond reach must not be pursued, and its path probe must not start, once the time budget is spent"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void woodCuttingIdleWhenMobGriefingDisabled(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        BlockPos logPos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(logPos, Blocks.OAK_LOG.defaultBlockState());

        GameRules.BooleanValue mobGriefing = helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        mobGriefing.set(false, helper.getLevel().getServer());
        try {
            helper.assertFalse(CompanionWoodCuttingController.isActive(companion), "wood cutting should respect mobGriefing being disabled");
        } finally {
            mobGriefing.set(true, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void groveClaimsFellsWholeTrunkAndReplantsSapling(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.OAK_SAPLING, 1));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.WOOD_CUTTING);
            site.setGroveWidth(3);
            site.setGroveLength(3);

            BlockPos base = helper.absolutePos(new BlockPos(1, 2, 0));
            helper.getLevel().setBlockAndUpdate(base.below(), Blocks.DIRT.defaultBlockState());
            int trunkHeight = 3;
            for (int i = 0; i < trunkHeight; i++) {
                helper.getLevel().setBlockAndUpdate(base.above(i), Blocks.OAK_LOG.defaultBlockState());
            }

            for (int i = 0; i < trunkHeight; i++) {
                helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "expected the companion to claim and target the grove");
                helper.assertValueEqual(
                        companion.getWoodCuttingState().activeSitePos(), markerPos, "companion should be tracking the claimed grove site while felling"
                );
                helper.assertTrue(site.isClaimedBy(companion), "site should remain claimed by this companion while it is being worked");
                CompanionWoodCuttingController.tick(companion);
            }

            for (int i = 1; i < trunkHeight; i++) {
                helper.assertTrue(helper.getLevel().getBlockState(base.above(i)).isAir(), "trunk log at height " + i + " was not chopped");
            }
            helper.assertTrue(helper.getLevel().getBlockState(base).is(Blocks.OAK_SAPLING), "a sapling should have been replanted at the felled trunk's base");

            boolean gotLog = false;
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                if (companion.getInventory().getItem(slot).is(Items.OAK_LOG)) {
                    gotLog = true;
                }
            }
            helper.assertTrue(gotLog, "felled logs were not deposited into cargo");

            helper.assertTrue(companion.getWoodCuttingState().activeSitePos() == null, "the site should no longer be tracked as active once nothing is left to fell");
            helper.assertFalse(site.isClaimed(), "a grove with nothing left to fell should release its claim");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void groveFetchesAMatchingSaplingFromTheSiteChestBeforeFellingAndReplants(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));

        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow().setItem(0, new ItemStack(Items.OAK_SAPLING, 2));

        BlockPos markerPos = helper.absolutePos(new BlockPos(2, 2, 2));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.WOOD_CUTTING);
            site.setGroveWidth(3);
            site.setGroveLength(3);

            BlockPos base = helper.absolutePos(new BlockPos(2, 2, 1));
            helper.getLevel().setBlockAndUpdate(base.below(), Blocks.DIRT.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(base, Blocks.OAK_LOG.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(base.above(), Blocks.OAK_LOG.defaultBlockState());

            helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "expected the companion to claim the grove");
            helper.assertTrue(
                    companion.getWoodCuttingState().isWithdrawing(),
                    "with no sapling in cargo but one in the chest, the companion should fetch it before felling"
            );
            helper.assertTrue(helper.getLevel().getBlockState(base).is(Blocks.OAK_LOG), "nothing should be chopped before the sapling trip");

            companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);
            for (int tick = 0; tick < 20 && companion.getWoodCuttingState().isWithdrawing(); tick++) {
                CompanionWoodCuttingController.tick(companion);
            }
            helper.assertFalse(companion.getWoodCuttingState().isWithdrawing(), "the sapling trip should finish once the companion is at the chest");
            helper.assertTrue(AssignedStorage.hasInCargo(companion, Items.OAK_SAPLING), "the saplings should now be in cargo");

            for (int i = 0; i < 2; i++) {
                helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "felling should proceed after the trip");
                CompanionWoodCuttingController.tick(companion);
            }
            helper.assertTrue(helper.getLevel().getBlockState(base.above()).isAir(), "the trunk should be felled after the trip");
            helper.assertTrue(helper.getLevel().getBlockState(base).is(Blocks.OAK_SAPLING), "a fetched sapling should be replanted at the base");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void groveFellsAnywayWhenNoSaplingExistsAnywhere(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));

        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());

        BlockPos markerPos = helper.absolutePos(new BlockPos(2, 2, 2));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.WOOD_CUTTING);
            site.setGroveWidth(3);
            site.setGroveLength(3);

            BlockPos base = helper.absolutePos(new BlockPos(2, 2, 1));
            helper.getLevel().setBlockAndUpdate(base.below(), Blocks.DIRT.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(base, Blocks.OAK_LOG.defaultBlockState());

            helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "expected the companion to claim the grove");
            helper.assertFalse(
                    companion.getWoodCuttingState().isWithdrawing(), "with no sapling in cargo or chest there is nothing to fetch, so no trip"
            );
            CompanionWoodCuttingController.tick(companion);
            helper.assertTrue(helper.getLevel().getBlockState(base).isAir(), "the tree should still be felled without a sapling");
            helper.assertFalse(helper.getLevel().getBlockState(base).is(Blocks.OAK_SAPLING), "nothing should be replanted without a sapling");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void groveDoesNotReplantWithoutAMatchingSaplingInCargo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.WOOD_CUTTING);
            site.setGroveWidth(3);
            site.setGroveLength(3);

            BlockPos base = helper.absolutePos(new BlockPos(1, 2, 0));
            helper.getLevel().setBlockAndUpdate(base, Blocks.OAK_LOG.defaultBlockState());

            helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "expected the companion to claim and target the grove");
            CompanionWoodCuttingController.tick(companion);

            helper.assertTrue(helper.getLevel().getBlockState(base).isAir(), "the trunk should still be felled even without a sapling to replant");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void breakDepositTripKeepsReplantableSaplingsInCargo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        BlockPos siteMarker = helper.absolutePos(new BlockPos(1, 2, 2));
        placeFieldMarker(helper, siteMarker);
        companion.rememberLastWorkSite(siteMarker);
        companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);

        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.OAK_SAPLING, 3));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE + 1, new ItemStack(Items.OAK_LOG, 10));

        ChestVisit chestVisit = new ChestVisit();
        boolean finished = false;
        for (int tick = 0; tick < 20 && !finished; tick++) {
            finished = CompanionBreakController.tickDepositTrip(companion, tick, chestVisit);
        }

        helper.assertTrue(finished, "the deposit trip should finish once the companion has arrived, deposited, and held the lid open briefly");
        helper.assertValueEqual(
                companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE).getCount(), 3, "the sapling should stay in cargo so it remains available to replant"
        );
        helper.assertTrue(companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE + 1).isEmpty(), "non-reserved cargo should still be deposited normally");

        Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
        int chestLogs = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            helper.assertFalse(stack.is(Items.OAK_SAPLING), "the reserved sapling should never reach the chest");
            if (stack.is(Items.OAK_LOG)) {
                chestLogs += stack.getCount();
            }
        }
        helper.assertValueEqual(chestLogs, 10, "logs should still have been deposited into the chest");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void breakDepositTripDepositsSaplingsWhenWoodCuttingIsDisabled(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.setJobEnabled(WorkJob.WOOD_CUTTING, false);
        BlockPos chestPos = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        BlockPos siteMarker = helper.absolutePos(new BlockPos(1, 2, 2));
        placeFieldMarker(helper, siteMarker);
        companion.rememberLastWorkSite(siteMarker);
        companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);

        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.OAK_SAPLING, 3));

        ChestVisit chestVisit = new ChestVisit();
        for (int tick = 0; tick < 20; tick++) {
            if (CompanionBreakController.tickDepositTrip(companion, tick, chestVisit)) {
                break;
            }
        }

        helper.assertTrue(companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE).isEmpty(), "saplings should not be hoarded once Wood Cutting is disabled");
        Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
        boolean chestHasSapling = false;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (chest.getItem(slot).is(Items.OAK_SAPLING)) {
                chestHasSapling = true;
            }
        }
        helper.assertTrue(chestHasSapling, "a sapling should deposit normally once the job that reserves it is disabled");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void groveFellsRegardlessOfWhitelistAndBlacklist(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));
        companion.setWorkJobBlacklist(WorkJob.WOOD_CUTTING, Set.of(BuiltInRegistries.ITEM.getKey(Items.OAK_LOG)));
        companion.setWorkJobWhitelist(WorkJob.WOOD_CUTTING, Set.of(BuiltInRegistries.ITEM.getKey(Items.SPRUCE_LOG)));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.WOOD_CUTTING);
            site.setGroveWidth(3);
            site.setGroveLength(3);

            BlockPos base = helper.absolutePos(new BlockPos(1, 2, 0));
            helper.getLevel().setBlockAndUpdate(base, Blocks.OAK_LOG.defaultBlockState());

            helper.assertTrue(CompanionWoodCuttingController.isActive(companion), "grove should fell a species that is blacklisted/not-whitelisted for free-roam anyway");
            helper.assertValueEqual(companion.getWoodCuttingState().targetPos(), base, "expected the oak log to be targeted despite the blacklist/whitelist");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void groveNeverClaimsAFootprintWithNothingToFell(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.WOOD_CUTTING);
            site.setGroveWidth(3);
            site.setGroveLength(3);

            helper.assertFalse(CompanionWoodCuttingController.isActive(companion), "an empty grove footprint should never be claimed");
            helper.assertFalse(site.isClaimed(), "a grove with nothing to fell should never show as claimed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void groveIgnoresTreesRootedOutsideItsFootprint(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeWoodcutter(helper);
        companion.setWorkJobSettings(WorkJob.WOOD_CUTTING, new WorkJobSettings(0, new int[] {0}, new boolean[] {false}));
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.WOOD_CUTTING);
            site.setGroveWidth(1);
            site.setGroveLength(1);

            BlockPos outsidePos = helper.absolutePos(new BlockPos(6, 2, 6));
            helper.getLevel().setBlockAndUpdate(outsidePos, Blocks.OAK_LOG.defaultBlockState());

            helper.assertFalse(
                    CompanionWoodCuttingController.isActive(companion), "a tree rooted outside the grove's own footprint should never be claimed or free-roam targeted"
            );
            helper.assertFalse(site.isClaimed(), "the grove should not claim itself over a tree it cannot actually target");
            helper.succeed();
        });
    }

    private static CompanionEntity setUpHomeFarmer(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.FARMING, true);
        companion.setWorkJobSettings(WorkJob.FARMING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        return companion;
    }

    private static void placeFieldMarker(GameTestHelper helper, BlockPos markerPos) {
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
    }

    @GameTest(template = "empty")
    public static void farmingHarvestsMatureCropAndReplantsFromItsOwnDrop(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);
            site.setCrop(BuiltInRegistries.BLOCK.getKey(Blocks.CARROTS));

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7));

            helper.assertTrue(CompanionFarmingController.isActive(companion), "expected the companion to claim and target the mature carrot");
            helper.assertValueEqual(companion.getFarmingState().activeSitePos(), markerPos, "companion should be tracking the claimed field site");
            helper.assertValueEqual(companion.getFarmingState().targetPos(), ground.above(), "wrong harvest target chosen");

            CompanionFarmingController.tick(companion);

            helper.assertTrue(
                    helper.getLevel().getBlockState(ground.above()).is(Blocks.CARROTS), "a fresh carrot crop should have been replanted immediately"
            );
            helper.assertValueEqual(
                    helper.getLevel().getBlockState(ground.above()).getValue(CropBlock.AGE), Integer.valueOf(0),
                    "the replanted crop should start at age 0"
            );
            helper.assertTrue(companion.getFarmingState().targetPos() == null, "target should be cleared once the action completes");
            helper.assertTrue(companion.consumeWorkCheckpoint(), "finishing one harvest must mark a work checkpoint for the job goal");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void yieldedFarmerReleasesItsFieldSoAnotherCompanionCanClaimIt(GameTestHelper helper) {
        CompanionEntity first = setUpHomeFarmer(helper);
        CompanionEntity second = setUpHomeFarmer(helper);

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);
            site.setCrop(BuiltInRegistries.BLOCK.getKey(Blocks.CARROTS));

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7));

            helper.assertTrue(CompanionFarmingController.isActive(first), "expected the first companion to claim the field");
            helper.assertTrue(site.isClaimedBy(first), "the field should be claimed by the first companion");
            helper.assertFalse(CompanionFarmingController.isActive(second), "a second companion must not take a field another companion holds");

            CompanionFarmingController.onLoseControl(first, ControlLossReason.YIELDED);
            helper.assertFalse(site.isClaimed(), "yielding must release the field claim");
            helper.assertTrue(CompanionFarmingController.isActive(second), "the second companion should be able to claim the released field");
            helper.assertTrue(site.isClaimedBy(second), "the field should now belong to the second companion");
            helper.assertFalse(CompanionFarmingController.isActive(first), "the first companion must not steal the field back while the second holds it");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingHarvestedCropDepositsIntoCargo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));

            helper.assertTrue(CompanionFarmingController.isActive(companion), "expected the companion to claim and target the mature wheat");
            CompanionFarmingController.tick(companion);

            boolean gotWheat = false;
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                if (companion.getInventory().getItem(slot).is(Items.WHEAT)) {
                    gotWheat = true;
                }
            }
            helper.assertTrue(gotWheat, "harvested wheat was not deposited into cargo");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingPlantsSeedFromCargoOnBareFarmland(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.WHEAT_SEEDS, 1));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.AIR.defaultBlockState());

            helper.assertTrue(CompanionFarmingController.isActive(companion), "expected the companion to target the bare farmland for planting");
            helper.assertValueEqual(companion.getFarmingState().targetPos(), ground.above(), "wrong plant target chosen");

            CompanionFarmingController.tick(companion);

            helper.assertTrue(helper.getLevel().getBlockState(ground.above()).is(Blocks.WHEAT), "a wheat crop should have been planted");
            helper.assertTrue(
                    companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE).isEmpty(), "the planted seed should have been consumed from cargo"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingDoesNotPlantWithoutSeedInCargo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.AIR.defaultBlockState());

            CompanionFarmingController.isActive(companion);
            CompanionFarmingController.tick(companion);

            helper.assertTrue(helper.getLevel().getBlockState(ground.above()).isAir(), "nothing should be planted without a seed in cargo");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingTillsBareDirtWithHoeInHotbar(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_HOE));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.DIRT.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.AIR.defaultBlockState());

            helper.assertTrue(CompanionFarmingController.isActive(companion), "expected the companion to target the bare dirt for tilling");
            CompanionFarmingController.tick(companion);

            helper.assertTrue(helper.getLevel().getBlockState(ground).is(Blocks.FARMLAND), "dirt should have been tilled into farmland");
            helper.assertTrue(companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_HOE), "hoe was not equipped from hotbar");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingDoesNotTillWithoutAHoeInHotbar(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.DIRT.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.AIR.defaultBlockState());

            CompanionFarmingController.isActive(companion);
            CompanionFarmingController.tick(companion);

            helper.assertTrue(helper.getLevel().getBlockState(ground).is(Blocks.DIRT), "dirt should stay untilled without a hoe available");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingNeverClaimsAFootprintWithNothingToDo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.AIR.defaultBlockState());

            helper.assertFalse(CompanionFarmingController.isActive(companion), "a footprint with nothing tillable or growable should never be claimed");
            helper.assertFalse(site.isClaimed(), "a field with nothing to do should never show as claimed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingIgnoresACropOfADifferentSpeciesInItsFootprint(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7));

            helper.assertFalse(
                    CompanionFarmingController.isActive(companion), "a field configured for wheat should ignore a different species growing in its footprint"
            );
            helper.assertTrue(helper.getLevel().getBlockState(ground.above()).is(Blocks.CARROTS), "the unrelated carrot crop should be left untouched");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingWorksRegardlessOfCompanionCropWhitelistAndBlacklist(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);
        companion.setWorkJobBlacklist(WorkJob.FARMING, Set.of(BuiltInRegistries.ITEM.getKey(Items.WHEAT_SEEDS)));
        companion.setWorkJobWhitelist(WorkJob.FARMING, Set.of(BuiltInRegistries.ITEM.getKey(Items.CARROT)));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));

            helper.assertTrue(
                    CompanionFarmingController.isActive(companion), "a field's own configured crop should be worked regardless of the companion's whitelist/blacklist"
            );
            helper.assertValueEqual(companion.getFarmingState().targetPos(), ground.above(), "expected the wheat to be targeted despite the blacklist/whitelist");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingClearsReplaceableVegetationBeforeTilling(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_HOE));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.DIRT.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.SHORT_GRASS.defaultBlockState());

            helper.assertTrue(
                    CompanionFarmingController.isActive(companion), "expected the companion to target dirt with replaceable grass on top for tilling"
            );
            helper.assertValueEqual(companion.getFarmingState().targetPos(), ground, "wrong till target chosen");

            CompanionFarmingController.tick(companion);

            helper.assertTrue(helper.getLevel().getBlockState(ground).is(Blocks.FARMLAND), "dirt should have been tilled despite the grass sitting on top");
            helper.assertTrue(
                    helper.getLevel().getBlockState(ground.above()).isAir(), "the grass should have been cleared, not left floating over the new farmland"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingPrioritizesTillingOverAnAlreadyMatureHarvest(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_HOE));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(3);
            site.setFieldLength(3);
            site.setCrop(BuiltInRegistries.BLOCK.getKey(Blocks.CARROTS));

            BlockPos matureCarrot = helper.absolutePos(new BlockPos(0, 1, 0));
            helper.getLevel().setBlockAndUpdate(matureCarrot, Blocks.FARMLAND.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(matureCarrot.above(), Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7));

            BlockPos untilled = helper.absolutePos(new BlockPos(2, 1, 0));
            helper.getLevel().setBlockAndUpdate(untilled, Blocks.DIRT.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(untilled.above(), Blocks.AIR.defaultBlockState());

            helper.assertTrue(CompanionFarmingController.isActive(companion), "expected the companion to find something to do in the field");
            helper.assertValueEqual(companion.getFarmingState().targetPos(), untilled, "tilling should be picked over harvesting an already-mature crop");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void farmingWithdrawsSeedsFromTheSiteChestWhenCargoIsEmpty(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFarmer(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_HOE));

        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow().setItem(0, new ItemStack(Items.WHEAT_SEEDS, 5));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FARMING);
            site.setFieldWidth(1);
            site.setFieldLength(1);

            BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.getLevel().setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(ground.above(), Blocks.AIR.defaultBlockState());

            helper.assertTrue(CompanionFarmingController.isActive(companion), "expected the companion to notice the bare farmland needs planting");
            helper.assertTrue(
                    companion.getFarmingState().isWithdrawing(), "with no seed in cargo the companion should head to its home chest instead of stalling"
            );

            companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);
            for (int tick = 0; tick < 20 && companion.getFarmingState().isWithdrawing(); tick++) {
                CompanionFarmingController.tick(companion);
            }

            helper.assertFalse(
                    companion.getFarmingState().isWithdrawing(), "the withdraw trip should finish once the companion has arrived, withdrawn, and held the lid open briefly"
            );
            boolean gotSeeds = false;
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                if (companion.getInventory().getItem(slot).is(Items.WHEAT_SEEDS)) {
                    gotSeeds = true;
                }
            }
            helper.assertTrue(gotSeeds, "wheat seeds should have been withdrawn from the chest into cargo");

            helper.assertTrue(CompanionFarmingController.isActive(companion), "expected the companion to now target the bare farmland for planting");
            CompanionFarmingController.tick(companion);
            helper.assertTrue(helper.getLevel().getBlockState(ground.above()).is(Blocks.WHEAT), "a wheat crop should have been planted with the withdrawn seed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void tunnelStillWorksWhenFreeRoamMiningIsDisabled(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        WorkJobSettings defaultSettings = companion.getWorkJobSettings(WorkJob.MINING);
        companion.setWorkJobSettings(
                WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {false})
        );

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setWidth(1);
            site.setHeight(1);
            site.setLength(1);
            BlockPos target = helper.absolutePos(new BlockPos(1, 2, 0));
            helper.getLevel().setBlockAndUpdate(target, Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(target.above(), Blocks.AIR.defaultBlockState());

            helper.assertTrue(
                    CompanionMiningController.isActive(companion), "a claimable Tunnel Work Site should still be worked with free-roam mining disabled"
            );
            helper.assertValueEqual(
                    companion.getMiningState().activeSitePos(), markerPos, "companion should target the Tunnel site, not free-roam ore"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void miningSearchRadiusSliderMapsToConfiguredDistance(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);

        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        helper.assertValueEqual(
                CompanionMiningController.searchRadiusBlocks(companion),
                CompanionMiningController.SEARCH_RADIUS_STEPS[0],
                "search radius slider index 0 did not map to the smallest step"
        );

        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(0, new int[] {3}, new boolean[0]));
        helper.assertValueEqual(
                CompanionMiningController.searchRadiusBlocks(companion),
                CompanionMiningController.SEARCH_RADIUS_STEPS[3],
                "search radius slider index 3 did not map to the largest step"
        );

        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(0, new int[] {99}, new boolean[0]));
        helper.assertValueEqual(
                CompanionMiningController.searchRadiusBlocks(companion),
                CompanionMiningController.SEARCH_RADIUS_STEPS[CompanionMiningController.SEARCH_RADIUS_STEPS.length - 1],
                "an out-of-range slider index did not clamp to the largest step"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelDiscoversClaimsDigsAndReleasesWorkSite(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setWidth(1);
            site.setHeight(2);
            site.setLength(2);

            BlockPos[] targets = {
                    helper.absolutePos(new BlockPos(1, 2, 0)),
                    helper.absolutePos(new BlockPos(1, 3, 0)),
                    helper.absolutePos(new BlockPos(1, 2, -1)),
                    helper.absolutePos(new BlockPos(1, 3, -1))
            };
            for (BlockPos pos : targets) {
                helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }

            for (int i = 0; i < targets.length; i++) {
                helper.assertTrue(CompanionMiningController.isActive(companion), "expected the companion to claim and target the tunnel");
                helper.assertValueEqual(
                        companion.getMiningState().activeSitePos(), markerPos, "companion should be tracking the claimed work site while digging"
                );
                helper.assertTrue(site.isClaimedBy(companion), "site should remain claimed by this companion while it is being dug");
                CompanionMiningController.tick(companion);
            }

            for (BlockPos pos : targets) {
                helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(), "tunnel position was not cleared: " + pos);
            }
            boolean gotCobblestone = false;
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                if (companion.getInventory().getItem(slot).is(Items.COBBLESTONE)) {
                    gotCobblestone = true;
                }
            }
            helper.assertTrue(gotCobblestone, "mined stone spoil was not deposited into cargo");

            helper.assertTrue(companion.getMiningState().activeSitePos() == null, "the finished site should no longer be tracked as active");
            helper.assertFalse(site.isClaimed(), "a fully-dug site should release its claim rather than holding it indefinitely");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void tunnelSwitchesToolToMatchEachBlock(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        companion.getInventory().setItem(1, new ItemStack(Items.IRON_SHOVEL));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setWidth(1);
            site.setHeight(1);
            site.setLength(2);

            BlockPos dirtPos = helper.absolutePos(new BlockPos(1, 2, 0));
            BlockPos stonePos = helper.absolutePos(new BlockPos(1, 2, -1));
            helper.getLevel().setBlockAndUpdate(dirtPos, Blocks.DIRT.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(dirtPos.above(), Blocks.AIR.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(stonePos.above(), Blocks.AIR.defaultBlockState());

            helper.assertTrue(CompanionMiningController.isActive(companion), "expected the companion to claim and target the tunnel");
            CompanionMiningController.tick(companion);
            helper.assertTrue(helper.getLevel().getBlockState(dirtPos).isAir(), "dirt block was not cleared");
            helper.assertTrue(
                    companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_SHOVEL), "expected a shovel equipped for a dirt block"
            );

            helper.assertTrue(CompanionMiningController.isActive(companion), "expected the companion to keep targeting the tunnel");
            CompanionMiningController.tick(companion);
            helper.assertTrue(helper.getLevel().getBlockState(stonePos).isAir(), "stone block was not cleared");
            helper.assertTrue(
                    companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_PICKAXE),
                    "expected the companion to switch back to a pickaxe for stone"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void workSiteMarkerPersistsFacingAndJobType(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.EAST);
        helper.getLevel().setBlockAndUpdate(pos, placed);

        helper.assertValueEqual(
                helper.getLevel().getBlockState(pos).getValue(WorkSiteMarkerBlock.FACING), Direction.EAST, "facing was not preserved on placement"
        );
        helper.assertTrue(
                helper.getLevel().getBlockState(pos).getRenderShape() != RenderShape.INVISIBLE,
                "a BaseEntityBlock defaults to RenderShape.INVISIBLE and must override getRenderShape() or the block never renders"
        );

        WorkSiteMarkerBlockEntity site = markerAt(helper, pos);
        helper.assertTrue(site != null, "block entity was not created");
        helper.assertValueEqual(site.miningTask(), WorkSiteJobType.TUNNEL, "default mining task should be Tunnel");

        site.cycleMiningTask();
        helper.assertValueEqual(site.miningTask(), WorkSiteJobType.BRANCH, "mining task did not cycle to Branch");
        site.cycleMiningTask();
        helper.assertValueEqual(site.miningTask(), WorkSiteJobType.QUARRY, "mining task did not cycle to Quarry");
        site.cycleMiningTask();
        helper.assertValueEqual(site.miningTask(), WorkSiteJobType.TUNNEL, "mining task did not wrap back to Tunnel");

        CompoundTag saved = site.saveWithoutMetadata(helper.getLevel().registryAccess());
        site.cycleMiningTask();
        WorkSiteMarkerBlockEntity reloaded = new WorkSiteMarkerBlockEntity(pos, placed);
        reloaded.loadCustomOnly(saved, helper.getLevel().registryAccess());
        helper.assertValueEqual(reloaded.miningTask(), WorkSiteJobType.TUNNEL, "mining task did not round-trip through save/load");

        site.setCategory(WorkJob.WOOD_CUTTING);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteMarkerCyclesCategoryAndGatesAccessToPlacer(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(pos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState());
        WorkSiteMarkerBlockEntity site = markerAt(helper, pos);

        helper.assertValueEqual(site.category(), WorkJob.MINING, "default category should be Mining");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.WOOD_CUTTING, "category did not cycle to Wood Cutting");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.FARMING, "category did not cycle to Farming");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.HUSBANDRY, "category did not cycle to Husbandry");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.FISHING, "category did not cycle to Fishing");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.CRAFTING, "category did not cycle to Crafting");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.COOKING, "category did not cycle to Cooking");
        site.cycleCategory();
        helper.assertValueEqual(site.category(), WorkJob.SMELTING, "category did not cycle to Smelting");
        site.cycleCategory();
        helper.assertTrue(site.isStorehouse(), "after the last job the marker should cycle to Storehouse");
        site.cycleCategory();
        helper.assertFalse(site.isStorehouse(), "cycling past Storehouse should return to a work site");
        helper.assertValueEqual(site.category(), WorkJob.MINING, "category did not wrap back to Mining");

        Player placer = helper.makeMockPlayer(GameType.CREATIVE);
        Player stranger = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(site.isPlacedBy(placer), "a site with no recorded placer should be open to anyone");

        site.setPlacedBy(placer.getUUID());
        helper.assertTrue(site.isPlacedBy(placer), "the recorded placer should be recognized");
        helper.assertFalse(site.isPlacedBy(stranger), "a different player should not be recognized as the placer");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteMarkerClampsIntFieldsAndPersistsThemAcrossSaveLoad(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState();
        helper.getLevel().setBlockAndUpdate(pos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, pos);

        helper.assertValueEqual(site.width(), WorkSiteMarkerBlockEntity.MIN_WIDTH, "default width should be the minimum");
        helper.assertValueEqual(site.height(), WorkSiteMarkerBlockEntity.MIN_HEIGHT, "default height should be the minimum");
        helper.assertValueEqual(site.length(), 16, "default length should be 16");
        helper.assertValueEqual(site.offsetForward(), WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, "default forward offset should start clear of the marker, not inside it");
        helper.assertValueEqual(site.offsetSide(), 0, "default side offset should be 0");
        helper.assertValueEqual(site.offsetVertical(), 0, "default vertical offset should be 0");
        helper.assertValueEqual(site.floorCount(), WorkSiteMarkerBlockEntity.MIN_FLOOR_COUNT, "default floor count should be the minimum");
        helper.assertValueEqual(site.branchesPerFloor(), WorkSiteMarkerBlockEntity.MIN_BRANCHES_PER_FLOOR, "default branches per floor should be the minimum");

        site.setWidth(99);
        helper.assertValueEqual(site.width(), WorkSiteMarkerBlockEntity.MAX_WIDTH, "width did not clamp to its maximum");
        site.setHeight(-5);
        helper.assertValueEqual(site.height(), WorkSiteMarkerBlockEntity.MIN_HEIGHT, "height did not clamp to its minimum");
        site.setLength(1000);
        helper.assertValueEqual(site.length(), WorkSiteMarkerBlockEntity.MAX_LENGTH, "length did not clamp to its maximum");
        site.setOffsetForward(-5);
        helper.assertValueEqual(site.offsetForward(), WorkSiteMarkerBlockEntity.MIN_OFFSET_FORWARD, "forward offset did not clamp to its minimum");
        site.setOffsetSide(-99);
        helper.assertValueEqual(site.offsetSide(), WorkSiteMarkerBlockEntity.MIN_OFFSET_SIDE, "side offset did not clamp to its minimum");
        site.setOffsetVertical(99);
        helper.assertValueEqual(site.offsetVertical(), WorkSiteMarkerBlockEntity.MAX_OFFSET_VERTICAL, "vertical offset did not clamp to its maximum");
        site.setFloorCount(99);
        helper.assertValueEqual(site.floorCount(), WorkSiteMarkerBlockEntity.MAX_FLOOR_COUNT, "floor count did not clamp to its maximum");
        site.setFloorCount(-5);
        helper.assertValueEqual(site.floorCount(), WorkSiteMarkerBlockEntity.MIN_FLOOR_COUNT, "floor count did not clamp to its minimum");
        site.setBranchesPerFloor(99);
        helper.assertValueEqual(site.branchesPerFloor(), WorkSiteMarkerBlockEntity.MAX_BRANCHES_PER_FLOOR, "branches per floor did not clamp to its maximum");
        site.setBranchesPerFloor(-5);
        helper.assertValueEqual(site.branchesPerFloor(), WorkSiteMarkerBlockEntity.MIN_BRANCHES_PER_FLOOR, "branches per floor did not clamp to its minimum");

        site.setIntField(WorkSiteIntField.WIDTH, 3);
        helper.assertValueEqual(site.getIntField(WorkSiteIntField.WIDTH), 3, "setIntField/getIntField dispatch did not round-trip for WIDTH");

        site.setWidth(2);
        site.setHeight(3);
        site.setLength(20);
        site.setOffsetForward(4);
        site.setOffsetSide(-2);
        site.setOffsetVertical(1);
        site.setFloorCount(3);
        site.setBranchesPerFloor(2);

        CompoundTag saved = site.saveWithoutMetadata(helper.getLevel().registryAccess());
        WorkSiteMarkerBlockEntity reloaded = new WorkSiteMarkerBlockEntity(pos, placed);
        reloaded.loadCustomOnly(saved, helper.getLevel().registryAccess());
        helper.assertValueEqual(reloaded.width(), 2, "width did not round-trip through save/load");
        helper.assertValueEqual(reloaded.height(), 3, "height did not round-trip through save/load");
        helper.assertValueEqual(reloaded.length(), 20, "length did not round-trip through save/load");
        helper.assertValueEqual(reloaded.offsetForward(), 4, "forward offset did not round-trip through save/load");
        helper.assertValueEqual(reloaded.offsetSide(), -2, "side offset did not round-trip through save/load");
        helper.assertValueEqual(reloaded.offsetVertical(), 1, "vertical offset did not round-trip through save/load");
        helper.assertValueEqual(reloaded.floorCount(), 3, "floor count did not round-trip through save/load");
        helper.assertValueEqual(reloaded.branchesPerFloor(), 2, "branches per floor did not round-trip through save/load");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelGeometryComputesExpectedBounds(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);

        site.setOffsetForward(2);
        site.setOffsetSide(1);
        site.setOffsetVertical(1);
        site.setWidth(2);
        site.setHeight(3);
        site.setLength(4);

        TunnelGeometry.Bounds bounds = TunnelGeometry.compute(site);
        BlockPos expectedMin = helper.absolutePos(new BlockPos(1, 3, -4));
        BlockPos expectedMax = helper.absolutePos(new BlockPos(2, 5, -1));
        helper.assertValueEqual(bounds.min(), expectedMin, "tunnel bounds minimum corner did not match the expected geometry");
        helper.assertValueEqual(bounds.max(), expectedMax, "tunnel bounds maximum corner did not match the expected geometry");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryComputesShaftBranchesAndStaircase(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);

        site.setOffsetForward(2);
        site.setOffsetSide(1);
        site.setOffsetVertical(1);
        site.setWidth(2);
        site.setHeight(3);
        site.setLength(4);
        site.setFloorCount(2);

        TunnelGeometry.Bounds shaftFloor0 = BranchGeometry.shaftBounds(site, 0);
        helper.assertValueEqual(shaftFloor0.min(), helper.absolutePos(new BlockPos(1, 3, -5)), "floor 0 shaft chamber minimum corner did not match the expected geometry");
        helper.assertValueEqual(shaftFloor0.max(), helper.absolutePos(new BlockPos(3, 5, -1)), "floor 0 shaft chamber maximum corner did not match the expected geometry");

        TunnelGeometry.Bounds shaftFloor1 = BranchGeometry.shaftBounds(site, 1);
        helper.assertValueEqual(shaftFloor1.min(), helper.absolutePos(new BlockPos(1, -2, -5)), "floor 1 shaft chamber minimum corner did not match the expected geometry");
        helper.assertValueEqual(shaftFloor1.max(), helper.absolutePos(new BlockPos(3, 0, -1)), "floor 1 shaft chamber maximum corner did not match the expected geometry");
        int shaftFloorGapBlocks = shaftFloor0.min().getY() - shaftFloor1.max().getY() - 1;
        helper.assertValueEqual(shaftFloorGapBlocks, BranchGeometry.FLOOR_GAP, "consecutive floors' shaft chambers should always be exactly FLOOR_GAP blocks apart, same as their branches");

        TunnelGeometry.Bounds branchPositiveFloor0 = BranchGeometry.branchBounds(site, 0, 0, true);
        helper.assertValueEqual(branchPositiveFloor0.min(), helper.absolutePos(new BlockPos(4, 3, -5)), "floor 0 positive-side branch minimum corner did not match the expected geometry");
        helper.assertValueEqual(branchPositiveFloor0.max(), helper.absolutePos(new BlockPos(7, 5, -4)), "floor 0 positive-side branch maximum corner did not match the expected geometry");

        TunnelGeometry.Bounds branchNegativeFloor0 = BranchGeometry.branchBounds(site, 0, 0, false);
        helper.assertValueEqual(branchNegativeFloor0.min(), helper.absolutePos(new BlockPos(-3, 3, -5)), "floor 0 negative-side branch minimum corner did not match the expected geometry");
        helper.assertValueEqual(branchNegativeFloor0.max(), helper.absolutePos(new BlockPos(0, 5, -4)), "floor 0 negative-side branch maximum corner did not match the expected geometry");

        TunnelGeometry.Bounds branchPositiveFloor1 = BranchGeometry.branchBounds(site, 1, 0, true);
        helper.assertValueEqual(branchPositiveFloor1.min(), helper.absolutePos(new BlockPos(4, -2, -5)), "floor 1 positive-side branch minimum corner did not match the expected geometry");
        helper.assertValueEqual(branchPositiveFloor1.max(), helper.absolutePos(new BlockPos(7, 0, -4)), "floor 1 positive-side branch maximum corner did not match the expected geometry");
        helper.assertValueEqual(
                branchPositiveFloor1.min().getY(), branchPositiveFloor0.min().getY() - (site.height() + BranchGeometry.FLOOR_GAP),
                "floor 1 should sit exactly FLOOR_GAP blocks below the bottom of floor 0's own cross-section"
        );
        int floorGapBlocks = branchPositiveFloor0.min().getY() - branchPositiveFloor1.max().getY() - 1;
        helper.assertValueEqual(floorGapBlocks, BranchGeometry.FLOOR_GAP, "consecutive floors should always be exactly FLOOR_GAP blocks apart");

        TunnelGeometry.Bounds staircase = BranchGeometry.staircaseColumn(site);
        helper.assertValueEqual(staircase.min(), helper.absolutePos(new BlockPos(4, -2, -3)), "staircase minimum corner did not match the expected geometry");
        helper.assertValueEqual(staircase.max(), helper.absolutePos(new BlockPos(6, 5, -1)), "staircase maximum corner did not match the expected geometry");
        helper.assertValueEqual(
                staircase.min().getY(), shaftFloor1.min().getY(),
                "unlike the per-floor shaft chambers, the staircase should stay continuous and span every floor with no gaps"
        );
        helper.assertValueEqual(
                staircase.max().getY(), shaftFloor0.max().getY(),
                "unlike the per-floor shaft chambers, the staircase should stay continuous and span every floor with no gaps"
        );

        List<BranchGeometry.Piece> pieces = BranchGeometry.compute(site);
        helper.assertValueEqual(pieces.size(), 7, "compute() should return one shaft chamber per floor, 2 branches per floor across 2 floors, and the staircase");
        int shaftCount = 0;
        int branchCount = 0;
        int staircaseCount = 0;
        for (BranchGeometry.Piece piece : pieces) {
            switch (piece.type()) {
                case SHAFT -> shaftCount++;
                case BRANCH -> branchCount++;
                case STAIRCASE -> staircaseCount++;
            }
        }
        helper.assertValueEqual(shaftCount, 2, "there should be one shaft chamber piece per floor");
        helper.assertValueEqual(branchCount, 4, "there should be 2 branches per floor across 2 floors");
        helper.assertValueEqual(staircaseCount, 1, "there should be exactly one staircase piece when floor count is above 1");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryKeepsExactlyTwoBlocksBetweenMultipleBranchesOnTheSameFloor(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);

        site.setOffsetForward(2);
        site.setOffsetSide(1);
        site.setOffsetVertical(1);
        site.setWidth(2);
        site.setHeight(3);
        site.setLength(4);
        site.setBranchesPerFloor(2);

        TunnelGeometry.Bounds branch0 = BranchGeometry.branchBounds(site, 0, 0, true);
        helper.assertValueEqual(branch0.min(), helper.absolutePos(new BlockPos(4, 3, -5)), "the first branch's bounds did not match the expected geometry");
        helper.assertValueEqual(branch0.max(), helper.absolutePos(new BlockPos(7, 5, -4)), "the first branch's bounds did not match the expected geometry");

        TunnelGeometry.Bounds branch1 = BranchGeometry.branchBounds(site, 0, 1, true);
        helper.assertValueEqual(branch1.min(), helper.absolutePos(new BlockPos(4, 3, -9)), "the second branch's bounds did not match the expected geometry");
        helper.assertValueEqual(branch1.max(), helper.absolutePos(new BlockPos(7, 5, -8)), "the second branch's bounds did not match the expected geometry");

        int gapBlocks = branch0.min().getZ() - branch1.max().getZ() - 1;
        helper.assertValueEqual(gapBlocks, BranchGeometry.BRANCH_GAP, "consecutive branches on the same floor should always be exactly BRANCH_GAP blocks apart");

        List<BranchGeometry.Piece> pieces = BranchGeometry.compute(site);
        helper.assertValueEqual(pieces.size(), 5, "compute() should return the shaft plus 2 branches per side across 2 branches-per-floor, with no staircase at floor count 1");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryShaftDepthAutomaticallyExtendsToReachTheLastBranch(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);

        site.setOffsetForward(2);
        site.setOffsetSide(1);
        site.setOffsetVertical(1);
        site.setWidth(2);
        site.setHeight(3);
        site.setLength(4);
        site.setFloorCount(2);
        site.setBranchesPerFloor(2);

        TunnelGeometry.Bounds shaft = BranchGeometry.shaftBounds(site, 0);
        helper.assertValueEqual(shaft.min(), helper.absolutePos(new BlockPos(1, 3, -9)), "adding a second branch should automatically push the shaft's far corner out to meet it");
        helper.assertValueEqual(shaft.max(), helper.absolutePos(new BlockPos(3, 5, -1)), "the shaft's near corner (the entrance, closest to the marker) should not move when branch count changes");

        TunnelGeometry.Bounds staircase = BranchGeometry.staircaseColumn(site);
        helper.assertValueEqual(staircase.min(), helper.absolutePos(new BlockPos(4, -2, -3)), "the staircase sits next to the entrance, so it should not move when branch count changes");
        helper.assertValueEqual(staircase.max(), helper.absolutePos(new BlockPos(6, 5, -1)), "the staircase sits next to the entrance, so it should not move when branch count changes");

        TunnelGeometry.Bounds branch0 = BranchGeometry.branchBounds(site, 0, 0, true);
        helper.assertValueEqual(branch0.min(), helper.absolutePos(new BlockPos(4, 3, -5)), "the first branch's position should not depend on how many branches follow it");
        helper.assertValueEqual(branch0.max(), helper.absolutePos(new BlockPos(7, 5, -4)), "the first branch's position should not depend on how many branches follow it");

        TunnelGeometry.Bounds branch1 = BranchGeometry.branchBounds(site, 0, 1, true);
        helper.assertValueEqual(branch1.min(), helper.absolutePos(new BlockPos(4, 3, -9)), "the second branch's bounds did not match the expected geometry");
        helper.assertValueEqual(branch1.max(), helper.absolutePos(new BlockPos(7, 5, -8)), "the second branch's bounds did not match the expected geometry");
        helper.assertValueEqual(shaft.min().getZ(), branch1.min().getZ(), "the shaft's far corner should land exactly on the last branch's own far corner, with no gap and no overhang");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryContainsRecognizesShaftAndBranchButNotStaircaseOrFloorGap(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setOffsetForward(2);
        site.setOffsetSide(1);
        site.setOffsetVertical(1);
        site.setWidth(2);
        site.setHeight(3);
        site.setLength(4);
        site.setFloorCount(2);

        BlockPos inShaft = helper.absolutePos(new BlockPos(2, 4, -3));
        BlockPos inBranch = helper.absolutePos(new BlockPos(5, 4, -4));
        BlockPos inFloorGap = helper.absolutePos(new BlockPos(2, 1, -3));
        BlockPos inStaircase = helper.absolutePos(new BlockPos(5, 4, -2));

        helper.assertTrue(BranchGeometry.contains(site, inShaft), "a point inside the shaft chamber should be contained");
        helper.assertTrue(BranchGeometry.contains(site, inBranch), "a point inside a branch should be contained");
        helper.assertFalse(BranchGeometry.contains(site, inFloorGap), "the natural floor gap between floors should not be part of the dig scope");
        helper.assertFalse(BranchGeometry.contains(site, inStaircase), "the staircase's own footprint should not be part of the dig scope this pass");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryScanClearsShaftBeforeBranchesWithinAFloor(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setLength(4);

        fillWithAir(helper, BranchGeometry.shaftBounds(site, 0));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, true));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, false));

        BlockPos shaftStone = BranchGeometry.floorOrigin(site, 0);
        BlockPos branchStone = BranchGeometry.branchBounds(site, 0, 0, true).min();
        helper.getLevel().setBlockAndUpdate(shaftStone, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(branchStone, Blocks.STONE.defaultBlockState());

        Predicate<BlockPos> neverFailed = pos -> false;
        TunnelGeometry.ScanResult scan = BranchGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, neverFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "expected an uncleared shaft position to be found");
        helper.assertValueEqual(scan.pos(), shaftStone, "the shaft chamber should be cleared before any branch, even when a branch also has an uncleared block");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryScanForFloorOnlyScansThatFloorsOwnShaftAndBranches(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setLength(4);
        site.setFloorCount(2);

        fillWithAir(helper, BranchGeometry.shaftBounds(site, 0));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, true));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, false));

        Predicate<BlockPos> neverFailed = pos -> false;
        TunnelGeometry.ScanResult floor0Scan = BranchGeometry.findNextUnclearedPositionForFloor(site, 0, helper.getLevel(), markerPos, neverFailed, neverFailed);
        helper.assertValueEqual(floor0Scan.outcome(), TunnelGeometry.ScanOutcome.COMPLETE, "floor 0's own scan should report complete without ever considering floor 1");

        TunnelGeometry.ScanResult floor1Scan = BranchGeometry.findNextUnclearedPositionForFloor(site, 1, helper.getLevel(), markerPos, neverFailed, neverFailed);
        helper.assertValueEqual(floor1Scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "floor 1's own scan should still find its own uncleared shaft chamber");
        helper.assertValueEqual(floor1Scan.pos(), BranchGeometry.floorOrigin(site, 1), "floor 1's scan should target its own shaft, not anything left over from floor 0");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryScanReportsCompleteOnceEveryFloorsShaftAndBranchesAreCleared(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setLength(4);
        site.setFloorCount(2);

        fillWithAir(helper, BranchGeometry.shaftBounds(site, 0));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, true));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, false));
        fillWithAir(helper, BranchGeometry.shaftBounds(site, 1));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 1, 0, true));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 1, 0, false));

        Predicate<BlockPos> neverFailed = pos -> false;
        TunnelGeometry.ScanResult scan = BranchGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, neverFailed);
        helper.assertValueEqual(
                scan.outcome(), TunnelGeometry.ScanOutcome.COMPLETE,
                "a Branch site with every floor's shaft and branches cleared should report itself complete"
        );

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryHandlesRecentlyAndPermanentlyFailedPositionsLikeTunnelDoes(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setLength(4);

        fillWithAir(helper, BranchGeometry.shaftBounds(site, 0));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, true));
        fillWithAir(helper, BranchGeometry.branchBounds(site, 0, 0, false));

        Direction forward = TunnelGeometry.forward(site);
        BlockPos floorOrigin = BranchGeometry.floorOrigin(site, 0);
        BlockPos stuck = floorOrigin;
        BlockPos next = floorOrigin.relative(forward, 1);
        helper.getLevel().setBlockAndUpdate(stuck, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(next, Blocks.STONE.defaultBlockState());

        Predicate<BlockPos> neverFailed = pos -> false;
        Predicate<BlockPos> onlyStuckHasFailed = pos -> pos.equals(stuck);
        TunnelGeometry.ScanResult scan = BranchGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, onlyStuckHasFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "a recently-failed position should not stop the scan from finding the next one");
        helper.assertValueEqual(scan.pos(), next, "the scan should skip the recently-failed shaft position and return the next uncleared one");

        FailedTargetTracker tracker = new FailedTargetTracker();
        for (int attempt = 0; attempt < 3; attempt++) {
            tracker.recordFailure(stuck);
        }
        helper.getLevel().setBlockAndUpdate(next, Blocks.AIR.defaultBlockState());
        TunnelGeometry.ScanResult permanentScan = BranchGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, tracker::isPermanentlyFailed, tracker::isRecentlyFailed);
        helper.assertValueEqual(
                permanentScan.outcome(), TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE,
                "a permanently-failed shaft position is a reachability problem, not proof the block is indestructible - the Branch site must keep reporting itself blocked rather than silently completing with real material left unmined"
        );

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryApproachWaypointProjectsOntoTheRightFloorForEachRegion(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setLength(4);
        site.setFloorCount(2);

        BlockPos floorOrigin = BranchGeometry.floorOrigin(site, 0);
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);

        BlockPos shaftTarget = floorOrigin.relative(forward, 2).relative(side, 1).above(1);
        BlockPos expectedShaftWaypoint = floorOrigin.relative(forward, 1).relative(side, 1);
        helper.assertValueEqual(
                BranchGeometry.approachWaypoint(site, helper.getLevel(), markerPos, shaftTarget), expectedShaftWaypoint,
                "a shaft target's waypoint should project onto the shaft's own floor and step back one toward the entrance"
        );

        BlockPos branchTarget = floorOrigin.relative(side, 4).relative(forward, 3).above(1);
        BlockPos expectedBranchWaypoint = floorOrigin.relative(side, 3).relative(forward, 3);
        helper.assertValueEqual(
                BranchGeometry.approachWaypoint(site, helper.getLevel(), markerPos, branchTarget), expectedBranchWaypoint,
                "a branch target's waypoint should project onto the branch's own floor and step back one toward the shaft"
        );

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryApproachWaypointForABranchsFirstRowLandsInsideTheClearedShaft(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);

        BlockPos floorOrigin = BranchGeometry.floorOrigin(site, 0);
        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);

        BlockPos firstRowTarget = floorOrigin.relative(side, BranchGeometry.SHAFT_HALF_SPAN + 1).relative(forward, 3);
        BlockPos expectedWaypoint = floorOrigin.relative(side, BranchGeometry.SHAFT_HALF_SPAN).relative(forward, 3);
        helper.assertValueEqual(
                BranchGeometry.approachWaypoint(site, helper.getLevel(), markerPos, firstRowTarget), expectedWaypoint,
                "a branch's first-row waypoint should land one step inside the already-cleared shaft chamber, not on the target itself"
        );

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryApproachWaypointForADeeperFloorsShaftEntranceUsesThePreviousFloorsStaircase(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setFloorCount(2);

        BlockPos floor1Entrance = BranchGeometry.floorOrigin(site, 1);

        TunnelGeometry.Bounds previousSegment = BranchGeometry.staircaseSegmentBounds(site, 0);
        fillWithAir(helper, previousSegment);

        BlockPos waypoint = BranchGeometry.approachWaypoint(site, helper.getLevel(), markerPos, floor1Entrance);
        helper.assertFalse(waypoint.equals(floor1Entrance), "the waypoint should never be the (still solid, unreachable) target itself");
        helper.assertTrue(
                helper.getLevel().getBlockState(waypoint).isAir(),
                "the fallback waypoint should be a real, currently-open position, not merely a different-looking unreachable one"
        );

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchGeometryStaircaseRotatesOneStairAroundASolidPillarEachLevel(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setHeight(2);
        site.setFloorCount(3);
        site.setOffsetVertical(16);

        TunnelGeometry.Bounds column = BranchGeometry.staircaseColumn(site);
        fillWithStone(helper, column);

        Direction forward = TunnelGeometry.forward(site);
        Direction side = TunnelGeometry.side(site);
        BlockPos xzRef = TunnelGeometry.origin(site).relative(side, BranchGeometry.SHAFT_HALF_SPAN + 1);
        Predicate<BlockPos> neverFailed = pos -> false;
        Block material = Blocks.COBBLESTONE;

        int[][] expectedSlots = {
                {1, 0}, {2, 0}, {2, 1}, {2, 2}, {1, 2}, {0, 2}, {0, 1}, {0, 0},
                {1, 0}, {2, 0},
        };

        int topY = column.max().getY();
        int bottomY = column.min().getY();
        int levelIndex = 0;
        for (int y = topY; y >= bottomY; y--) {
            BlockPos treadPos = null;
            for (int i = 0; i < 9; i++) {
                BranchGeometry.StaircaseScanResult scan = BranchGeometry.findNextIncompleteStaircaseCell(
                        site, helper.getLevel(), markerPos, material, neverFailed, neverFailed
                );
                helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "expected an incomplete staircase cell at y=" + y);
                helper.assertValueEqual(scan.pos().getY(), y, "a lower level's cell should never be offered before this level finishes");
                helper.assertFalse(scan.expectedState().getBlock() instanceof StairBlock, "no staircase cell should ever be a vanilla stairs blockstate");

                int dx = scan.pos().getX() - xzRef.getX();
                int dz = scan.pos().getZ() - xzRef.getZ();
                int localForward = dx * forward.getStepX() + dz * forward.getStepZ();
                int localSide = dx * side.getStepX() + dz * side.getStepZ();
                boolean isPillar = localForward == 1 && localSide == 1;

                if (isPillar) {
                    helper.assertValueEqual(scan.expectedState(), material.defaultBlockState(), "the pillar should always be a plain block");
                } else if (!scan.expectedState().isAir()) {
                    helper.assertTrue(treadPos == null, "only one cell per level should become a solid tread");
                    helper.assertValueEqual(scan.expectedState(), material.defaultBlockState(), "the active tread should always be a plain block");
                    treadPos = scan.pos();
                } else {
                    helper.assertTrue(scan.expectedState().isAir(), "every cell other than the pillar and the active tread should be open air");
                }
                helper.getLevel().setBlockAndUpdate(scan.pos(), scan.expectedState());
            }
            helper.assertTrue(treadPos != null, "expected exactly one solid tread at y=" + y + ", found none");

            int dx = treadPos.getX() - xzRef.getX();
            int dz = treadPos.getZ() - xzRef.getZ();
            int localForward = dx * forward.getStepX() + dz * forward.getStepZ();
            int localSide = dx * side.getStepX() + dz * side.getStepZ();
            helper.assertValueEqual(localForward, expectedSlots[levelIndex][0], "wrong tread forward-offset at level " + levelIndex);
            helper.assertValueEqual(localSide, expectedSlots[levelIndex][1], "wrong tread side-offset at level " + levelIndex);

            levelIndex++;
        }

        BranchGeometry.StaircaseScanResult finalScan = BranchGeometry.findNextIncompleteStaircaseCell(
                site, helper.getLevel(), markerPos, material, neverFailed, neverFailed
        );
        helper.assertValueEqual(finalScan.outcome(), TunnelGeometry.ScanOutcome.COMPLETE, "a fully built staircase column should report itself complete");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void staircaseMaterialsSelectMaterialPrefersCobblestoneAndExcludesUnsafeBlocks(GameTestHelper helper) {
        SimpleContainer preferCobblestone = new SimpleContainer(9);
        preferCobblestone.setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        preferCobblestone.setItem(1, new ItemStack(Items.STONE, 64));
        helper.assertValueEqual(
                StaircaseMaterials.selectMaterial(preferCobblestone, 0, preferCobblestone.getContainerSize()), Optional.of(Blocks.COBBLESTONE),
                "cobblestone should be preferred even when another material is far more plentiful"
        );

        SimpleContainer noCobblestone = new SimpleContainer(9);
        noCobblestone.setItem(0, new ItemStack(Items.GRAVEL, 64));
        noCobblestone.setItem(1, new ItemStack(Items.STONE, 4));
        noCobblestone.setItem(2, new ItemStack(Items.FURNACE, 8));
        noCobblestone.setItem(3, new ItemStack(Items.RAW_IRON, 64));
        helper.assertValueEqual(
                StaircaseMaterials.selectMaterial(noCobblestone, 0, noCobblestone.getContainerSize()), Optional.of(Blocks.STONE),
                "should fall back to the most plentiful placeable block, excluding falling blocks, container blocks, and non-block items even when they'd otherwise win by count"
        );

        SimpleContainer nothingUsable = new SimpleContainer(9);
        nothingUsable.setItem(0, new ItemStack(Items.SAND, 64));
        helper.assertTrue(
                StaircaseMaterials.selectMaterial(nothingUsable, 0, nothingUsable.getContainerSize()).isEmpty(), "should report no usable material when everything present is excluded"
        );

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void branchSiteEntersBuildingPhaseAndReleasesOnlyOnceStaircaseIsComplete(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        WorkJobSettings defaultSettings = companion.getWorkJobSettings(WorkJob.MINING);
        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {false}));
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.COBBLESTONE, 64));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setMiningTask(WorkSiteJobType.BRANCH);
            site.setWidth(1);
            site.setHeight(2);
            site.setLength(4);
            site.setFloorCount(2);
            site.setBranchesPerFloor(1);

            Direction forward = TunnelGeometry.forward(site);
            Direction side = TunnelGeometry.side(site);
            for (int floor = 0; floor < 2; floor++) {
                fillWithAir(helper, BranchGeometry.shaftBounds(site, floor));
                fillWithAir(helper, BranchGeometry.branchBounds(site, floor, 0, true));
                fillWithAir(helper, BranchGeometry.branchBounds(site, floor, 0, false));
            }
            BlockPos floor0Origin = BranchGeometry.floorOrigin(site, 0);
            BlockPos floorGapSample = floor0Origin.below(1);
            helper.getLevel().setBlockAndUpdate(floorGapSample, Blocks.STONE.defaultBlockState());

            TunnelGeometry.Bounds column = BranchGeometry.staircaseColumn(site);
            fillWithDeepslate(helper, column);

            int maxIterations = 3000;
            int iterations = 0;
            while (CompanionMiningController.isActive(companion) && iterations < maxIterations) {
                BlockPos target = companion.getMiningState().targetPos();
                if (target != null) {
                    companion.setPos(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
                }
                CompanionMiningController.tick(companion);
                iterations++;
            }
            helper.assertTrue(iterations < maxIterations, "site did not finish digging and building within the expected number of ticks");
            helper.assertFalse(site.isClaimed(), "a fully-built staircase should release its claim");

            Predicate<BlockPos> neverFailed = pos -> false;
            BranchGeometry.StaircaseScanResult finalScan = BranchGeometry.findNextIncompleteStaircaseCell(
                    site, helper.getLevel(), markerPos, Blocks.COBBLESTONE, neverFailed, neverFailed
            );
            helper.assertValueEqual(finalScan.outcome(), TunnelGeometry.ScanOutcome.COMPLETE, "every staircase cell should match its expected block state once finished");

            BlockPos xzRef = TunnelGeometry.origin(site).relative(side, BranchGeometry.SHAFT_HALF_SPAN + 1);
            int topY = column.max().getY();
            BlockPos shaftAdjacentXz = xzRef.relative(forward, 1);
            BlockPos pillarXz = shaftAdjacentXz.relative(side, 1);
            BlockPos shaftAdjacentTopCell = new BlockPos(shaftAdjacentXz.getX(), topY, shaftAdjacentXz.getZ());
            BlockPos pillarTopCell = new BlockPos(pillarXz.getX(), topY, pillarXz.getZ());
            helper.assertValueEqual(
                    helper.getLevel().getBlockState(shaftAdjacentTopCell), Blocks.COBBLESTONE.defaultBlockState(),
                    "the topmost row's shaft-adjacent tread should be a plain block, never a vanilla stairs shape"
            );
            helper.assertValueEqual(
                    helper.getLevel().getBlockState(pillarTopCell), Blocks.COBBLESTONE.defaultBlockState(), "the pillar should always be a plain block"
            );

            helper.assertValueEqual(
                    helper.getLevel().getBlockState(floorGapSample), Blocks.STONE.defaultBlockState(),
                    "the natural floor gap outside the staircase's own footprint should never be dug through"
            );

            int levelCount = column.max().getY() - column.min().getY() + 1;
            int placedCellCount = levelCount * 2;
            int remaining = companion.getInventory().getItem(CompanionEntity.HOTBAR_SIZE).getCount();
            int expectedRemaining = 64 - placedCellCount;
            helper.assertTrue(
                    remaining >= expectedRemaining && remaining <= expectedRemaining + 4,
                    "expected roughly one cobblestone consumed per pillar/tread cell (remaining " + expectedRemaining
                            + "-" + (expectedRemaining + 4) + "), but was " + remaining
            );

            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void branchSiteBuildsTheStaircaseCorrectlyWithMultipleBranchesPerFloor(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        WorkJobSettings defaultSettings = companion.getWorkJobSettings(WorkJob.MINING);
        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {false}));
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.COBBLESTONE, 64));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setMiningTask(WorkSiteJobType.BRANCH);
            site.setWidth(2);
            site.setHeight(3);
            site.setLength(4);
            site.setFloorCount(2);
            site.setBranchesPerFloor(2);

            for (int floor = 0; floor < 2; floor++) {
                fillWithAir(helper, BranchGeometry.shaftBounds(site, floor));
                for (int branch = 0; branch < 2; branch++) {
                    fillWithAir(helper, BranchGeometry.branchBounds(site, floor, branch, true));
                    fillWithAir(helper, BranchGeometry.branchBounds(site, floor, branch, false));
                }
            }
            BlockPos floorGapSample = BranchGeometry.floorOrigin(site, 0).below(1);
            helper.getLevel().setBlockAndUpdate(floorGapSample, Blocks.STONE.defaultBlockState());

            fillWithDeepslate(helper, BranchGeometry.staircaseColumn(site));

            BlockPos home = companion.getHomePos().orElseThrow();
            int maxIterations = 4000;
            int iterations = 0;
            while (iterations < maxIterations) {
                companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
                if (!CompanionMiningController.isActive(companion)) {
                    break;
                }
                BlockPos target = companion.getMiningState().targetPos();
                if (target != null) {
                    companion.setPos(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
                }
                CompanionMiningController.tick(companion);
                iterations++;
            }
            helper.assertTrue(iterations < maxIterations, "site did not finish digging and building within the expected number of ticks");
            helper.assertFalse(site.isClaimed(), "a fully-built staircase should release its claim");

            helper.assertTrue(site.isComplete(), "a site that finished digging and building should be marked permanently complete");
            helper.assertTrue(
                    WorkSiteFinder.findClaimableSite(companion, helper.getLevel(), WorkJob.MINING, WorkSiteJobType.BRANCH, companion.getWorkRadius()).isEmpty(),
                    "a complete site must never be claimable again"
            );
            helper.assertValueEqual(
                    helper.getLevel().getBlockState(floorGapSample), Blocks.STONE.defaultBlockState(),
                    "the natural floor gap outside the staircase's own footprint should never be dug through"
            );

            Predicate<BlockPos> neverFailed = pos -> false;
            BranchGeometry.StaircaseScanResult staircaseScan = BranchGeometry.findNextIncompleteStaircaseCell(
                    site, helper.getLevel(), markerPos, Blocks.COBBLESTONE, neverFailed, neverFailed
            );
            helper.assertValueEqual(
                    staircaseScan.outcome(), TunnelGeometry.ScanOutcome.COMPLETE,
                    "the staircase should be genuinely fully built - first mismatch at " + staircaseScan.pos() + " expected " + staircaseScan.expectedState()
            );

            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void branchSiteWithdrawsFromTheSiteChestWhenCargoRunsOutMidBuild(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        WorkJobSettings defaultSettings = companion.getWorkJobSettings(WorkJob.MINING);
        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {false}));
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));

        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow().setItem(0, new ItemStack(Items.COBBLESTONE, 64));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setMiningTask(WorkSiteJobType.BRANCH);
            site.setWidth(1);
            site.setHeight(2);
            site.setLength(4);
            site.setFloorCount(2);
            site.setBranchesPerFloor(1);

            for (int floor = 0; floor < 2; floor++) {
                fillWithAir(helper, BranchGeometry.shaftBounds(site, floor));
                fillWithAir(helper, BranchGeometry.branchBounds(site, floor, 0, true));
                fillWithAir(helper, BranchGeometry.branchBounds(site, floor, 0, false));
            }

            fillWithDeepslate(helper, BranchGeometry.staircaseColumn(site));

            int maxIterations = 3000;
            int iterations = 0;
            boolean sawWithdraw = false;
            while (CompanionMiningController.isActive(companion) && iterations < maxIterations) {
                BranchBuildState build = companion.getMiningState().branchBuildState();
                if (build != null && build.isWithdrawing()) {
                    sawWithdraw = true;
                    companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);
                } else {
                    BlockPos target = companion.getMiningState().targetPos();
                    if (target != null) {
                        companion.setPos(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
                    }
                }
                CompanionMiningController.tick(companion);
                iterations++;
            }
            helper.assertTrue(iterations < maxIterations, "site did not finish within the expected number of ticks");
            helper.assertTrue(sawWithdraw, "expected the companion to actually enter a withdraw trip at some point");
            helper.assertFalse(site.isClaimed(), "a fully-built staircase should release its claim even after a mid-build resupply trip");

            Predicate<BlockPos> neverFailed = pos -> false;
            BranchGeometry.StaircaseScanResult finalScan = BranchGeometry.findNextIncompleteStaircaseCell(
                    site, helper.getLevel(), markerPos, Blocks.COBBLESTONE, neverFailed, neverFailed
            );
            helper.assertValueEqual(finalScan.outcome(), TunnelGeometry.ScanOutcome.COMPLETE, "the staircase should be fully built using material withdrawn from the chest");

            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void assignedStorageIsCargoFullReflectsWhetherEveryCargoSlotIsAFullStack(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            cargo.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        helper.assertTrue(AssignedStorage.isCargoFull(companion), "every cargo slot holding a full stack should count as full");

        cargo.setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.COBBLESTONE, 63));
        helper.assertFalse(AssignedStorage.isCargoFull(companion), "a partial stack should not count as full");

        cargo.setItem(CompanionEntity.HOTBAR_SIZE, ItemStack.EMPTY);
        helper.assertFalse(AssignedStorage.isCargoFull(companion), "an empty slot should not count as full");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void quarryGeometryClassifiesRingAndCoreCellsAndOrdersTheRingContinuously(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setMiningTask(WorkSiteJobType.QUARRY);
        site.setQuarryWidth(4);
        site.setQuarryLength(5);

        List<QuarryGeometry.RingCell> ring = QuarryGeometry.ringCells(site);
        int expectedRingSize = 2 * (4 + 5) - 4;
        helper.assertValueEqual(ring.size(), expectedRingSize, "wrong ring cell count for a 4x5 footprint");

        Set<QuarryGeometry.RingCell> seen = new HashSet<>();
        for (QuarryGeometry.RingCell cell : ring) {
            helper.assertTrue(seen.add(cell), "ring cell " + cell + " was visited more than once");
            helper.assertTrue(
                    QuarryGeometry.isRingCell(site, cell.forwardOffset(), cell.sideOffset()),
                    "ringCells() produced a cell isRingCell() disagrees with: " + cell
            );
        }

        int ringCellCountByClassification = 0;
        for (int f = 0; f < 5; f++) {
            for (int s = 0; s < 4; s++) {
                if (QuarryGeometry.isRingCell(site, f, s)) {
                    ringCellCountByClassification++;
                }
            }
        }
        helper.assertValueEqual(ringCellCountByClassification, expectedRingSize, "isRingCell()'s own count should match ringCells()'s own list size");
        helper.assertFalse(QuarryGeometry.isRingCell(site, 1, 1), "an interior cell of a 4x5 footprint should be core, not ring");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void quarryGeometryActiveRingCellRotatesThroughEveryCellAndWrapsAround(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.WOOD_CUTTING);
        site.setMiningTask(WorkSiteJobType.QUARRY);
        site.setQuarryWidth(3);
        site.setQuarryLength(3);

        List<QuarryGeometry.RingCell> ring = QuarryGeometry.ringCells(site);
        for (int layer = 0; layer < ring.size(); layer++) {
            helper.assertValueEqual(QuarryGeometry.activeRingCell(site, layer), ring.get(layer), "wrong active ring cell at layer " + layer);
        }
        helper.assertValueEqual(
                QuarryGeometry.activeRingCell(site, ring.size()), ring.get(0), "the rotation should wrap back to the first ring cell after one full pass"
        );

        Block material = Blocks.COBBLESTONE;
        for (int f = 0; f < 3; f++) {
            for (int s = 0; s < 3; s++) {
                BlockState state = QuarryGeometry.layerCellState(site, 0, f, s, material);
                helper.assertFalse(state.getBlock() instanceof StairBlock, "a quarry staircase cell should never be a vanilla stairs blockstate");
                if (f == ring.get(0).forwardOffset() && s == ring.get(0).sideOffset()) {
                    helper.assertValueEqual(state, material.defaultBlockState(), "the active ring cell should be a plain block of the chosen material");
                } else {
                    helper.assertTrue(state.isAir(), "every non-active cell at this layer should be open air");
                }
            }
        }

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void quarrySiteFullyDigsAndBuildsThePerimeterStaircase(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        WorkJobSettings defaultSettings = companion.getWorkJobSettings(WorkJob.MINING);
        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {false}));
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.COBBLESTONE, 64));

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setMiningTask(WorkSiteJobType.QUARRY);
            site.setQuarryWidth(3);
            site.setQuarryLength(3);
            site.setQuarryDepth(3);

            fillWithDeepslate(helper, QuarryGeometry.bounds(site));

            int maxIterations = 3000;
            int iterations = 0;
            while (CompanionMiningController.isActive(companion) && iterations < maxIterations) {
                BlockPos target = companion.getMiningState().targetPos();
                if (target != null) {
                    companion.setPos(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
                }
                CompanionMiningController.tick(companion);
                iterations++;
            }
            helper.assertTrue(iterations < maxIterations, "the quarry did not finish digging and building within the expected number of ticks");
            helper.assertFalse(site.isClaimed(), "a fully-dug and built quarry should release its claim");

            Predicate<BlockPos> neverFailed = pos -> false;
            for (int layer = 0; layer < site.quarryDepth(); layer++) {
                QuarryGeometry.StaircaseScanResult scan = QuarryGeometry.findNextIncompleteStaircaseCellForLayer(
                        site, layer, helper.getLevel(), Blocks.COBBLESTONE, neverFailed, neverFailed
                );
                helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.COMPLETE, "layer " + layer + "'s staircase cell should be finished");
            }

            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void quarrySiteDepositsCargoAtTheSiteChestBeforeContinuingWhenFull(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        WorkJobSettings defaultSettings = companion.getWorkJobSettings(WorkJob.MINING);
        companion.setWorkJobSettings(WorkJob.MINING, new WorkJobSettings(defaultSettings.fieldIndex(), defaultSettings.sliderIndices(), new boolean[] {false}));
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            cargo.setItem(slot, new ItemStack(Items.DIRT, 64));
        }

        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());

        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setMiningTask(WorkSiteJobType.QUARRY);
            site.setQuarryWidth(3);
            site.setQuarryLength(3);
            site.setQuarryDepth(3);
            fillWithDeepslate(helper, QuarryGeometry.bounds(site));

            helper.assertTrue(CompanionMiningController.isActive(companion), "expected the companion to claim the full-cargo quarry site");
            QuarryDigState quarry = companion.getMiningState().quarryDigState();
            helper.assertTrue(quarry != null && quarry.trip() == QuarryDigState.Trip.DEPOSITING, "cargo starting full should trigger a deposit trip before any digging");

            int maxIterations = 200;
            int iterations = 0;
            while (quarry.trip() == QuarryDigState.Trip.DEPOSITING && iterations < maxIterations) {
                companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);
                CompanionMiningController.tick(companion);
                iterations++;
            }
            helper.assertTrue(iterations < maxIterations, "the deposit trip never concluded");
            helper.assertFalse(AssignedStorage.isCargoFull(companion), "cargo should have room again after depositing at the chest");

            boolean chestGotDirt = false;
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                if (chest.getItem(slot).is(Items.DIRT)) {
                    chestGotDirt = true;
                }
            }
            helper.assertTrue(chestGotDirt, "the deposited cargo should have actually reached the chest beside the quarry");

            helper.succeed();
        });
    }

    private static void fillWithAir(GameTestHelper helper, TunnelGeometry.Bounds bounds) {
        fillWithAir(helper, bounds.min(), bounds.max());
    }

    private static void fillWithAir(GameTestHelper helper, BlockPos corner1, BlockPos corner2) {
        fillWith(helper, corner1, corner2, Blocks.AIR.defaultBlockState());
    }

    private static void fillWithStone(GameTestHelper helper, TunnelGeometry.Bounds bounds) {
        fillWith(helper, bounds.min(), bounds.max(), Blocks.STONE.defaultBlockState());
    }

    private static void fillWithDeepslate(GameTestHelper helper, TunnelGeometry.Bounds bounds) {
        fillWith(helper, bounds.min(), bounds.max(), Blocks.DEEPSLATE.defaultBlockState());
    }

    private static void fillWith(GameTestHelper helper, BlockPos corner1, BlockPos corner2, BlockState state) {
        int minX = Math.min(corner1.getX(), corner2.getX());
        int minY = Math.min(corner1.getY(), corner2.getY());
        int minZ = Math.min(corner1.getZ(), corner2.getZ());
        int maxX = Math.max(corner1.getX(), corner2.getX());
        int maxY = Math.max(corner1.getY(), corner2.getY());
        int maxZ = Math.max(corner1.getZ(), corner2.getZ());
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    helper.getLevel().setBlockAndUpdate(new BlockPos(x, y, z), state);
                }
            }
        }
    }

    @GameTest(template = "empty")
    public static void tunnelGeometryFindsNextUnclearedPositionAndSkipsUnbreakableBlocks(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setWidth(1);
        site.setHeight(1);
        site.setLength(3);
        BlockPos first = helper.absolutePos(new BlockPos(1, 2, 0));
        BlockPos second = helper.absolutePos(new BlockPos(1, 2, -1));
        BlockPos third = helper.absolutePos(new BlockPos(1, 2, -2));
        helper.getLevel().setBlockAndUpdate(first, Blocks.AIR.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(second, Blocks.BEDROCK.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(third, Blocks.STONE.defaultBlockState());
        for (BlockPos pos : new BlockPos[] {first, second, third}) {
            helper.getLevel().setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        }

        Predicate<BlockPos> neverFailed = pos -> false;
        TunnelGeometry.ScanResult scan = TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, neverFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "expected an uncleared, breakable position to be found");
        helper.assertValueEqual(scan.pos(), third, "an already-air position and an unbreakable bedrock position should both be skipped");

        helper.assertTrue(TunnelGeometry.contains(site, third), "third position should be inside the tunnel bounds");
        helper.assertFalse(TunnelGeometry.contains(site, third.relative(Direction.WEST)), "a position outside the tunnel's width should not be contained");

        helper.getLevel().setBlockAndUpdate(third, Blocks.AIR.defaultBlockState());
        helper.assertValueEqual(
                TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, neverFailed).outcome(), TunnelGeometry.ScanOutcome.COMPLETE,
                "a tunnel with nothing left to clear but an unbreakable block should report itself complete"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelSkipsRecentlyFailedPositionInsteadOfStallingOrCompleting(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setWidth(1);
        site.setHeight(1);
        site.setLength(2);

        BlockPos stuck = helper.absolutePos(new BlockPos(1, 2, 0));
        BlockPos next = helper.absolutePos(new BlockPos(1, 2, -1));
        helper.getLevel().setBlockAndUpdate(stuck, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(next, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(stuck.above(), Blocks.AIR.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(next.above(), Blocks.AIR.defaultBlockState());

        Predicate<BlockPos> neverFailed = pos -> false;
        Predicate<BlockPos> onlyStuckHasFailed = pos -> pos.equals(stuck);
        TunnelGeometry.ScanResult scan = TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, onlyStuckHasFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "a recently-failed position should not stop the scan from finding the next one");
        helper.assertValueEqual(scan.pos(), next, "the scan should skip the recently-failed position and return the next uncleared one");

        helper.getLevel().setBlockAndUpdate(next, Blocks.AIR.defaultBlockState());
        TunnelGeometry.ScanResult allFailedOrClear = TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, neverFailed, onlyStuckHasFailed);
        helper.assertValueEqual(
                allFailedOrClear.outcome(), TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE,
                "a tunnel where everything else is clear but one position is only temporarily failed should report itself blocked, not complete"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelReportsBlockedInsteadOfCompleteWhenAPositionIsPermanentlyFailed(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setWidth(1);
        site.setHeight(1);
        site.setLength(1);

        BlockPos unreachable = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(unreachable, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(unreachable.above(), Blocks.AIR.defaultBlockState());

        FailedTargetTracker tracker = new FailedTargetTracker();
        for (int attempt = 0; attempt < 3; attempt++) {
            tracker.recordFailure(unreachable);
        }
        helper.assertTrue(tracker.isPermanentlyFailed(unreachable), "three failures should be enough to mark a position permanently failed");

        TunnelGeometry.ScanResult scan = TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), markerPos, tracker::isPermanentlyFailed, tracker::isRecentlyFailed);
        helper.assertValueEqual(
                scan.outcome(), TunnelGeometry.ScanOutcome.BLOCKED_BY_RECENT_FAILURE,
                "a permanently-failed position is a reachability problem, not proof the block is indestructible - the tunnel must keep reporting itself blocked rather than silently completing with real material left unmined"
        );
        helper.succeed();
    }

    private static void blockTheFirstTunnelCell(GameTestHelper helper, CompanionEntity companion) {
        BlockPos blocked = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.getLevel().setBlockAndUpdate(blocked, Blocks.STONE.defaultBlockState());
        for (int attempt = 0; attempt < 3; attempt++) {
            companion.getMiningState().failedTargets().recordFailure(blocked);
        }
    }

    private static WorkSiteMarkerBlockEntity prepareBlockedTunnelSite(GameTestHelper helper, CompanionEntity companion, BlockPos markerPos) {
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setWidth(1);
        site.setHeight(2);
        site.setLength(4);
        blockTheFirstTunnelCell(helper, companion);
        return site;
    }

    @GameTest(template = "empty")
    public static void aBlockedTunnelSiteIsNotRescannedUntilItsRetryWindowEnds(GameTestHelper helper) {
        helper.assertTrue(CompanionMiningController.BLOCKED_SITE_SCAN_RETRY_TICKS > 1, "a blocked site must wait more than a tick before it is scanned again");
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        BlockPos newCell = helper.absolutePos(new BlockPos(1, 2, -1));
        long[] firstScanTick = {-1L};

        helper.onEachTick(() -> {
            if (helper.getTick() < 1) {
                return;
            }
            if (firstScanTick[0] < 0) {
                prepareBlockedTunnelSite(helper, companion, markerPos);
                helper.assertTrue(CompanionMiningController.isActive(companion), "a held site whose only uncleared cell is blocked keeps the job active");
                helper.assertTrue(companion.getMiningState().targetPos() == null, "a blocked site offers no target");
                firstScanTick[0] = helper.getLevel().getGameTime();
                helper.getLevel().setBlockAndUpdate(newCell, Blocks.STONE.defaultBlockState());
                return;
            }
            CompanionMiningController.isActive(companion);
            BlockPos target = companion.getMiningState().targetPos();
            long elapsed = helper.getLevel().getGameTime() - firstScanTick[0];
            if (elapsed < CompanionMiningController.BLOCKED_SITE_SCAN_RETRY_TICKS) {
                helper.assertTrue(target == null, "a blocked site was scanned again " + elapsed + " ticks after it came back blocked");
                return;
            }
            helper.assertValueEqual(target, newCell, "once the retry window ends the site is scanned again and finds the cell that appeared");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aSettingsChangeOnABlockedMiningSiteIsScannedForAtOnce(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = prepareBlockedTunnelSite(helper, companion, markerPos);
            helper.assertTrue(CompanionMiningController.isActive(companion), "a held site whose only uncleared cell is blocked keeps the job active");
            helper.assertTrue(companion.getMiningState().targetPos() == null, "a blocked site offers no target");

            BlockPos newCell = helper.absolutePos(new BlockPos(1, 2, -1));
            helper.getLevel().setBlockAndUpdate(newCell, Blocks.STONE.defaultBlockState());
            site.setWidth(1);
            helper.assertTrue(CompanionMiningController.isActive(companion), "the held site stays active after its settings change");
            helper.assertValueEqual(
                    companion.getMiningState().targetPos(), newCell, "editing a blocked site must be scanned for at once instead of waiting out the retry window"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aHeldMiningSiteNeverFallsThroughToAFreeRoamOreTarget(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        placeExposedOre(helper, helper.absolutePos(new BlockPos(2, 2, 2)), Blocks.IRON_ORE.defaultBlockState());
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);

        helper.runAfterDelay(1, () -> {
            prepareBlockedTunnelSite(helper, companion, markerPos);
            helper.assertTrue(CompanionMiningController.isActive(companion), "a held site whose only uncleared cell is blocked keeps the job active");
            helper.assertValueEqual(companion.getMiningState().activeSitePos(), markerPos, "the companion holds the blocked site");
            helper.assertTrue(
                    companion.getMiningState().targetPos() == null,
                    "a held site's job must not take a free-roam ore target, which the held site's own validity check rejects at once"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void tunnelApproachWaypointStaysOnTheFloorEvenForAnOverheadTarget(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);

        BlockPos groundTarget = helper.absolutePos(new BlockPos(1, 2, -2));
        helper.assertValueEqual(
                TunnelGeometry.approachWaypoint(site, groundTarget), groundTarget.relative(Direction.SOUTH),
                "a ground-level target's waypoint should be one step back at the same height"
        );

        BlockPos overheadTarget = helper.absolutePos(new BlockPos(1, 4, -2));
        BlockPos overheadWaypoint = TunnelGeometry.approachWaypoint(site, overheadTarget);
        helper.assertValueEqual(
                overheadWaypoint, groundTarget.relative(Direction.SOUTH),
                "an overhead target's waypoint should stay on the tunnel floor, one step back at the same forward/side column"
        );

        BlockPos entranceTarget = helper.absolutePos(new BlockPos(1, 2, 0));
        helper.assertValueEqual(
                TunnelGeometry.approachWaypoint(site, entranceTarget), entranceTarget,
                "the first mining position's waypoint must not step back past the tunnel's own origin"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tunnelPicksNearestUnclearedPositionWithinTheSameDepthSliceInsteadOfFixedIterationOrder(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setWidth(3);
        site.setHeight(1);
        site.setLength(1);

        BlockPos west = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 0));
        BlockPos east = helper.absolutePos(new BlockPos(2, 2, 0));
        for (BlockPos pos : new BlockPos[] {west, center, east}) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        }

        Predicate<BlockPos> neverFailed = pos -> false;
        BlockPos companionNearEast = helper.absolutePos(new BlockPos(2, 2, 10));
        TunnelGeometry.ScanResult scan = TunnelGeometry.findNextUnclearedPosition(site, helper.getLevel(), companionNearEast, neverFailed, neverFailed);
        helper.assertValueEqual(scan.outcome(), TunnelGeometry.ScanOutcome.FOUND, "expected an uncleared position to be found");
        helper.assertValueEqual(
                scan.pos(), east,
                "the scan should pick the position nearest the companion within the same depth slice, not always the first one in iteration order"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void homeWanderGoalStaysWithinHomeRadiusEvenWhenFarFromHome(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeMiner(helper);
        companion.setJobEnabled(WorkJob.MINING, false);
        BlockPos home = companion.getHomePos().orElseThrow();
        int radius = 10;
        companion.setHomeRadius(radius);
        BlockPos farFromHome = home.offset(50, 0, 0);
        companion.setPos(farFromHome.getX() + 0.5, farFromHome.getY(), farFromHome.getZ() + 0.5);
        companion.setOnGround(true);

        CompanionHomeWanderGoal goal = new CompanionHomeWanderGoal(companion, 1.0D);
        boolean started = false;
        for (int attempt = 0; attempt < 20 && !started; attempt++) {
            goal.trigger();
            if (goal.canUse()) {
                goal.start();
                started = true;
            }
        }
        helper.assertTrue(started, "expected the wander goal to find a valid position within a bounded number of attempts");

        BlockPos wanderTarget = companion.getNavigation().getTargetPos();
        double horizontalDistSqr = home.distSqr(new BlockPos(wanderTarget.getX(), home.getY(), wanderTarget.getZ()));
        helper.assertTrue(
                horizontalDistSqr <= (double) radius * radius,
                "wander target " + wanderTarget + " should stay within the configured Home Radius of " + home + ", not near wherever the companion currently stands"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionOpensAndClosesAWoodenDoorBlockingItsPath(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 2; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
            }
        }
        for (int z = 0; z <= 2; z++) {
            if (z == 1) {
                continue;
            }
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(2, 2, z)), Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(2, 3, z)), Blocks.STONE.defaultBlockState());
        }
        BlockPos doorLower = helper.absolutePos(new BlockPos(2, 2, 1));
        BlockPos doorUpper = helper.absolutePos(new BlockPos(2, 3, 1));
        helper.getLevel().setBlockAndUpdate(doorLower, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.getLevel().setBlockAndUpdate(doorUpper, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));

        CompanionEntity companion = createCompanion(helper);
        BlockPos startPos = helper.absolutePos(new BlockPos(1, 2, 1));
        companion.setPos(startPos.getX() + 0.5, startPos.getY(), startPos.getZ() + 0.5);
        companion.setOnGround(true);

        BlockPos targetPos = helper.absolutePos(new BlockPos(3, 2, 1));
        companion.getNavigation().moveTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5, 1.0D);
        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null && !path.isDone(), "expected a real computed path toward the far room");

        boolean routesThroughDoorway = false;
        for (int i = 0; i < path.getNodeCount(); i++) {
            Node node = path.getNode(i);
            if (node.x == doorLower.getX() && node.z == doorLower.getZ()) {
                routesThroughDoorway = true;
                break;
            }
        }
        helper.assertTrue(routesThroughDoorway, "expected the already-walkable-door graph node to route the path straight through the doorway, not around it");

        companion.horizontalCollision = true;
        OpenDoorGoal goal = new OpenDoorGoal(companion, true);
        helper.assertTrue(goal.canUse(), "expected the goal to recognize the closed wooden door ahead in the path");

        goal.start();
        helper.assertTrue(
                helper.getLevel().getBlockState(doorLower).getValue(DoorBlock.OPEN),
                "expected the door to open once the goal starts"
        );

        companion.setPos(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5);
        for (int tick = 0; tick < 19; tick++) {
            goal.tick();
            helper.assertTrue(goal.canContinueToUse(), "expected the goal to keep the door open through its 20-tick forget window, tick " + tick);
        }
        goal.tick();
        helper.assertFalse(goal.canContinueToUse(), "expected the goal to give up holding the door open once its 20-tick forget window elapses");

        goal.stop();
        helper.assertFalse(
                helper.getLevel().getBlockState(doorLower).getValue(DoorBlock.OPEN),
                "expected the door to close again once the goal stops"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionOpensAndClosesAFenceGateBlockingItsPath(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 2; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
            }
        }
        for (int z = 0; z <= 2; z++) {
            if (z == 1) {
                continue;
            }
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(2, 2, z)), Blocks.OAK_FENCE.defaultBlockState());
        }
        BlockPos gatePos = helper.absolutePos(new BlockPos(2, 2, 1));
        helper.getLevel().setBlockAndUpdate(
                gatePos,
                Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.EAST)
        );

        CompanionEntity companion = createCompanion(helper);
        BlockPos startPos = helper.absolutePos(new BlockPos(1, 2, 1));
        companion.setPos(startPos.getX() + 0.5, startPos.getY(), startPos.getZ() + 0.5);
        companion.setOnGround(true);

        BlockPos targetPos = helper.absolutePos(new BlockPos(3, 2, 1));
        companion.getNavigation().moveTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5, 1.0D);
        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null && !path.isDone(), "expected a real computed path toward the far side of the fence");

        boolean routesThroughGate = false;
        for (int i = 0; i < path.getNodeCount(); i++) {
            Node node = path.getNode(i);
            if (node.x == gatePos.getX() && node.z == gatePos.getZ()) {
                routesThroughGate = true;
                break;
            }
        }
        helper.assertTrue(
                routesThroughGate,
                "expected the closed fence gate to be reclassified as a walkable-door node, routing the path straight through it"
        );

        helper.assertFalse(
                helper.getLevel().getBlockState(gatePos).getValue(FenceGateBlock.OPEN),
                "expected the gate to still be physically closed before the goal opens it"
        );

        companion.horizontalCollision = true;
        CompanionFenceGateGoal goal = new CompanionFenceGateGoal(companion);
        helper.assertTrue(goal.canUse(), "expected the goal to recognize the closed fence gate ahead in the path");

        goal.start();
        helper.assertTrue(
                helper.getLevel().getBlockState(gatePos).getValue(FenceGateBlock.OPEN),
                "expected the gate to open once the goal starts"
        );

        for (int tick = 0; tick < 19; tick++) {
            goal.tick();
            helper.assertTrue(goal.canContinueToUse(), "expected the goal to keep the gate open through its 20-tick forget window, tick " + tick);
        }
        goal.tick();
        helper.assertFalse(goal.canContinueToUse(), "expected the goal to give up holding the gate open once its 20-tick forget window elapses");

        goal.stop();
        helper.assertFalse(
                helper.getLevel().getBlockState(gatePos).getValue(FenceGateBlock.OPEN),
                "expected the gate to close again once its forget window elapses"
        );

        helper.assertTrue(goal.canUse(), "expected the goal to recognize the still-closed gate again for a second approach");
        goal.start();
        helper.assertTrue(
                helper.getLevel().getBlockState(gatePos).getValue(FenceGateBlock.OPEN),
                "expected the gate to reopen for the second approach"
        );

        companion.setPos(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5);
        goal.tick();
        helper.assertFalse(
                goal.canContinueToUse(),
                "expected the goal to notice the companion already walked past the gate and stop holding it open"
        );

        goal.stop();
        helper.assertFalse(
                helper.getLevel().getBlockState(gatePos).getValue(FenceGateBlock.OPEN),
                "expected the gate to close again once the companion has passed through and the goal stops"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionNeverJumpsOverAPlainFenceItCannotOpen(GameTestHelper helper) {
        for (int x = -4; x <= 10; x++) {
            for (int y = 0; y <= 4; y++) {
                for (int z = -7; z <= 9; z++) {
                    helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState());
                }
            }
        }
        for (int x = 0; x <= 6; x++) {
            for (int z = -3; z <= 5; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
            }
        }
        for (int z = -3; z <= 5; z++) {
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(2, 2, z)), Blocks.OAK_FENCE.defaultBlockState());
        }

        CompanionEntity companion = createCompanion(helper);
        BlockPos startPos = helper.absolutePos(new BlockPos(1, 2, 1));
        companion.setPos(startPos.getX() + 0.5, startPos.getY(), startPos.getZ() + 0.5);
        companion.setOnGround(true);

        BlockPos targetPos = helper.absolutePos(new BlockPos(6, 2, 1));
        companion.getNavigation().moveTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5, 1.0D);
        Path path = companion.getNavigation().getPath();

        helper.assertTrue(
                path == null || !path.canReach(),
                "a plain fence with no gate and nothing to stand on should never be a route the companion can complete"
        );

        if (path != null) {
            for (int i = 1; i < path.getNodeCount(); i++) {
                Node prev = path.getNode(i - 1);
                Node curr = path.getNode(i);
                int chebyshev = Math.max(Math.abs(curr.x - prev.x), Math.abs(curr.z - prev.z));
                helper.assertTrue(
                        chebyshev < 2,
                        "expected only ordinary single-step edges around a plain fence, found a " + chebyshev + "-block hop from ("
                                + prev.x + "," + prev.z + ") to (" + curr.x + "," + curr.z
                                + ") - the companion should never gap-jump over a fence it cannot open"
                );
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionPathClimbsALadderToReachAnElevatedTarget(GameTestHelper helper) {
        for (int x = 0; x <= 3; x++) {
            for (int z = 0; z <= 1; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
            }
        }
        for (int y = 2; y <= 8; y++) {
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(2, y, 0)), Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(
                    helper.absolutePos(new BlockPos(2, y, 1)),
                    Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH)
            );
        }

        CompanionEntity companion = createCompanion(helper);
        BlockPos startPos = helper.absolutePos(new BlockPos(1, 2, 1));
        companion.setPos(startPos.getX() + 0.5, startPos.getY(), startPos.getZ() + 0.5);
        companion.setOnGround(true);

        BlockPos targetPos = helper.absolutePos(new BlockPos(2, 8, 1));
        companion.getNavigation().moveTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5, 1.0D);
        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path != null, "expected a path to be found up through the ladder");
        helper.assertTrue(path.canReach(), "expected the path to actually reach the top of the ladder");

        List<Integer> columnHeights = new ArrayList<>();
        for (int i = 0; i < path.getNodeCount(); i++) {
            Node node = path.getNode(i);
            if (node.x == targetPos.getX() && node.z == targetPos.getZ()) {
                columnHeights.add(node.y);
            }
        }
        helper.assertTrue(
                columnHeights.size() >= 5,
                "expected the path to include most of the ladder's own rungs as separate nodes, got heights " + columnHeights
        );
        for (int i = 1; i < columnHeights.size(); i++) {
            helper.assertValueEqual(
                    columnHeights.get(i), columnHeights.get(i - 1) + 1,
                    "expected consecutive rungs with no height skipped, got heights " + columnHeights
            );
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionPathDoesNotClimbWithoutARealLadder(GameTestHelper helper) {
        for (int x = 0; x <= 3; x++) {
            for (int z = 0; z <= 1; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
            }
        }
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(3, 5, 1)), Blocks.STONE.defaultBlockState());

        CompanionEntity companion = createCompanion(helper);
        BlockPos startPos = helper.absolutePos(new BlockPos(1, 2, 1));
        companion.setPos(startPos.getX() + 0.5, startPos.getY(), startPos.getZ() + 0.5);
        companion.setOnGround(true);

        BlockPos targetPos = helper.absolutePos(new BlockPos(3, 6, 1));
        companion.getNavigation().moveTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5, 1.0D);
        Path path = companion.getNavigation().getPath();
        helper.assertTrue(path == null || !path.canReach(), "expected no route to the elevated target without a real climbable column to reach it through");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void homeWanderGoalYieldsToAnActivelyRunningJobButNotToABreak(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeAngler(helper);
        companion.setOnGround(true);
        CompanionHomeWanderGoal goal = new CompanionHomeWanderGoal(companion, 1.0D);

        companion.setWorkJobRunning(true);
        for (int attempt = 0; attempt < 20; attempt++) {
            goal.trigger();
            helper.assertFalse(goal.canUse(), "the wander goal should not preempt an actively running work job, such as a companion mid-cast at a claimed Fishing Hole");
        }

        companion.setWorkJobRunning(false);
        boolean started = false;
        for (int attempt = 0; attempt < 20 && !started; attempt++) {
            goal.trigger();
            if (goal.canUse()) {
                started = true;
            }
        }
        helper.assertTrue(
                started, "the wander goal should be free to run once the work job is not actively running - this is what lets a companion wander during a break"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jobGoalOutranksHomeWanderSoAnAvailableJobCanInterruptIdleWandering(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);

        Integer jobGoalPriority = null;
        Integer homeWanderPriority = null;
        for (WrappedGoal wrapped : companion.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof CompanionJobGoal) {
                jobGoalPriority = wrapped.getPriority();
            } else if (wrapped.getGoal() instanceof CompanionHomeWanderGoal) {
                homeWanderPriority = wrapped.getPriority();
            }
        }

        helper.assertTrue(jobGoalPriority != null, "expected CompanionJobGoal to be registered on the goal selector");
        helper.assertTrue(homeWanderPriority != null, "expected CompanionHomeWanderGoal to be registered on the goal selector");
        helper.assertTrue(
                jobGoalPriority < homeWanderPriority,
                "CompanionJobGoal must be registered at a lower (higher-precedence) priority number than CompanionHomeWanderGoal - "
                        + "WrappedGoal.canBeReplacedBy only lets a lower-numbered goal preempt an already-running one, so with the "
                        + "numbers reversed an already-wandering companion could never be interrupted by a newly available job: the job "
                        + "never gets to start() and set isWorkJobRunning in the first place, which Home Wander's own yield check depends on"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteClaimIsExclusiveAndReleasable(GameTestHelper helper) {
        CompanionEntity companionA = createCompanion(helper);
        CompanionEntity companionB = createCompanion(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(pos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState());
        WorkSiteMarkerBlockEntity site = markerAt(helper, pos);
        site.setCategory(WorkJob.WOOD_CUTTING);

        helper.assertTrue(site.tryClaim(companionA, 0L), "first claim should succeed");
        helper.assertFalse(site.tryClaim(companionB, 10L), "a second companion should not be able to claim an actively-held site");
        helper.assertTrue(site.tryClaim(companionA, 20L), "the claimant renewing its own claim should succeed");

        site.release(companionB);
        helper.assertTrue(site.isClaimedBy(companionA), "release by a non-claimant must not clear the claim");

        site.release(companionA);
        helper.assertFalse(site.isClaimed(), "release by the claimant should clear the claim");
        helper.assertTrue(site.tryClaim(companionB, 30L), "an unclaimed site should be claimable by anyone");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteClaimBecomesReclaimableAfterTimeout(GameTestHelper helper) {
        CompanionEntity companionA = createCompanion(helper);
        CompanionEntity companionB = createCompanion(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(pos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState());
        WorkSiteMarkerBlockEntity site = markerAt(helper, pos);
        site.setCategory(WorkJob.WOOD_CUTTING);

        helper.assertTrue(site.tryClaim(companionA, 0L), "first claim should succeed");
        helper.assertFalse(
                site.tryClaim(companionB, WorkSiteMarkerBlockEntity.CLAIM_TIMEOUT_TICKS - 1),
                "a claim within the timeout window should not be reclaimable by another companion"
        );
        helper.assertTrue(
                site.tryClaim(companionB, WorkSiteMarkerBlockEntity.CLAIM_TIMEOUT_TICKS + 1),
                "a claim that has gone stale past the timeout should become reclaimable"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void workSiteFinderRespectsJobTypeClaimAndRadius(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);

        BlockPos branchPos = helper.absolutePos(new BlockPos(2, 2, 3));
        helper.getLevel().setBlockAndUpdate(branchPos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState());
        WorkSiteMarkerBlockEntity branchSite = markerAt(helper, branchPos);
        branchSite.cycleMiningTask();
        branchSite.setCategory(WorkJob.WOOD_CUTTING);

        BlockPos tunnelPos = helper.absolutePos(new BlockPos(3, 2, -2));
        helper.getLevel().setBlockAndUpdate(tunnelPos, ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState());

        helper.runAfterDelay(1, () -> {
            Optional<WorkSiteMarkerBlockEntity> wrongType =
                    WorkSiteFinder.findClaimableSite(companion, helper.getLevel(), WorkJob.MINING, WorkSiteJobType.TUNNEL, 6);
            helper.assertTrue(
                    wrongType.isEmpty() || !wrongType.get().getBlockPos().equals(branchPos),
                    "a Branch site should never satisfy a Tunnel search"
            );

            Optional<WorkSiteMarkerBlockEntity> found =
                    WorkSiteFinder.findClaimableSite(companion, helper.getLevel(), WorkJob.MINING, WorkSiteJobType.TUNNEL, 6);
            helper.assertTrue(
                    found.isPresent() && found.get().getBlockPos().equals(tunnelPos),
                    "expected the matching unclaimed Tunnel site to be found"
            );

            WorkSiteMarkerBlockEntity tunnelSite = markerAt(helper, tunnelPos);
            tunnelSite.tryClaim(createCompanion(helper), 0L);
            Optional<WorkSiteMarkerBlockEntity> foundAfterClaim =
                    WorkSiteFinder.findClaimableSite(companion, helper.getLevel(), WorkJob.MINING, WorkSiteJobType.TUNNEL, 6);
            helper.assertTrue(
                    foundAfterClaim.isEmpty() || !foundAfterClaim.get().getBlockPos().equals(tunnelPos),
                    "a site claimed by another companion should not be found as claimable"
            );

            Optional<WorkSiteMarkerBlockEntity> foundOutOfRange =
                    WorkSiteFinder.findClaimableSite(companion, helper.getLevel(), WorkJob.MINING, WorkSiteJobType.TUNNEL, 1);
            helper.assertTrue(
                    foundOutOfRange.isEmpty() || !foundOutOfRange.get().getBlockPos().equals(tunnelPos),
                    "a site beyond the search radius should not be found"
            );
            tunnelSite.setCategory(WorkJob.WOOD_CUTTING);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void ownershipGatesMutation(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        Player stranger = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(owner.getUUID());

        helper.assertTrue(companion.isOwnedBy(owner), "owner was rejected");
        helper.assertFalse(companion.isOwnedBy(stranger), "non-owner was accepted");

        if (companion.isOwnedBy(owner)) {
            companion.setMode(CompanionMode.FOLLOW);
        }
        if (companion.isOwnedBy(stranger)) {
            companion.setMode(CompanionMode.STAY);
        }
        helper.assertValueEqual(companion.getMode(), CompanionMode.FOLLOW, "owner-only mutation result");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pendingAssignmentsReplaceExpireAndCancel(GameTestHelper helper) {
        UUID player = UUID.randomUUID();
        UUID secondPlayer = UUID.randomUUID();
        UUID firstCompanion = UUID.randomUUID();
        UUID secondCompanion = UUID.randomUUID();

        helper.assertTrue(PendingAssignmentState.begin(
                player, firstCompanion, PendingAssignmentState.AssignmentType.HOME, Level.OVERWORLD, 100L
        ).isEmpty(), "first assignment unexpectedly replaced another assignment");
        helper.assertValueEqual(PendingAssignmentState.begin(
                player, secondCompanion, PendingAssignmentState.AssignmentType.HOME, Level.OVERWORLD, 200L
        ).orElseThrow().companionId(), firstCompanion, "replacement assignment");

        PendingAssignmentState.LookupResult active = PendingAssignmentState.lookup(player, Level.OVERWORLD, 201L);
        helper.assertValueEqual(active.status(), PendingAssignmentState.LookupStatus.ACTIVE, "active assignment status");
        helper.assertValueEqual(active.assignment().orElseThrow().companionId(), secondCompanion, "active companion");

        PendingAssignmentState.LookupResult dimensionChanged = PendingAssignmentState.lookup(player, Level.NETHER, 202L);
        helper.assertValueEqual(
                dimensionChanged.status(), PendingAssignmentState.LookupStatus.DIMENSION_CHANGED, "dimension cancellation"
        );

        PendingAssignmentState.begin(
                player, secondCompanion, PendingAssignmentState.AssignmentType.HOME, Level.OVERWORLD, 300L
        );
        long expiration = PendingAssignmentState.lookup(player, Level.OVERWORLD, 300L)
                .assignment().orElseThrow().expiresAtTick();
        helper.assertValueEqual(
                PendingAssignmentState.lookup(player, Level.OVERWORLD, expiration).status(),
                PendingAssignmentState.LookupStatus.EXPIRED,
                "expiration status"
        );

        PendingAssignmentState.begin(
                player, secondCompanion, PendingAssignmentState.AssignmentType.HOME, Level.OVERWORLD, 400L
        );
        PendingAssignmentState.begin(
                secondPlayer, secondCompanion, PendingAssignmentState.AssignmentType.HOME, Level.OVERWORLD, 400L
        );
        helper.assertTrue(
                PendingAssignmentState.cancelForCompanion(secondCompanion).containsAll(java.util.Set.of(player, secondPlayer)),
                "companion cancellation did not remove every player"
        );
        helper.assertValueEqual(
                PendingAssignmentState.lookup(player, Level.OVERWORLD, 401L).status(),
                PendingAssignmentState.LookupStatus.NONE,
                "canceled assignment remained active"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pathDebugPayloadIsBounded(GameTestHelper helper) {
        List<Node> nodes = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            nodes.add(new Node(i, 64, 0));
        }
        Path path = new Path(nodes, new BlockPos(299, 64, 0), true);
        path.setNextNodeIndex(150);

        CompanionPathDebugPayload payload = CompanionPathDebugPayload.of(42, path, Float.POSITIVE_INFINITY);

        helper.assertValueEqual(payload.nodes().size(), CompanionPathDebugPayload.MAX_NODES, "bounded node count");
        helper.assertValueEqual(payload.nodes().getFirst().x, 149, "bounded path start");
        helper.assertValueEqual(payload.nextNodeIndex(), 1, "adjusted next-node index");
        helper.assertValueEqual(payload.maxNodeDistance(), 0.0F, "finite render distance");
        helper.assertValueEqual(payload.toPath().getNextNodeIndex(), 1, "decoded next-node index");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void homePositionRequiresSafeStandingSpace(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        BlockPos standing = floor.above();
        helper.getLevel().setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());

        Optional<HomePositioning.StandingSpot> safe = HomePositioning.resolveSafeStandingSpot(helper.getLevel(), companion, standing);
        helper.assertTrue(safe.isPresent(), "safe home position was not found");
        helper.assertValueEqual(safe.get().cell(), standing, "an open cell on solid ground is its own standing spot");

        BlockPos buried = helper.absolutePos(new BlockPos(10, 8, 10));
        fillWith(helper, buried.offset(-6, -6, -6), buried.offset(6, 6, 6), Blocks.STONE.defaultBlockState());
        Optional<HomePositioning.StandingSpot> blocked = HomePositioning.resolveSafeStandingSpot(helper.getLevel(), companion, buried);
        helper.assertTrue(blocked.isEmpty(), "a home buried deeper in rock than the search reaches unexpectedly resolved to " + blocked);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aHomeInsideARockWallResolvesToTheOpenSpaceBesideItNotTheSurfaceAbove(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 20, 20);
        CompanionEntity companion = createCompanion(helper);
        fillWith(helper, helper.absolutePos(new BlockPos(0, 2, 0)), helper.absolutePos(new BlockPos(20, 12, 20)), Blocks.STONE.defaultBlockState());
        fillWith(helper, helper.absolutePos(new BlockPos(3, 2, 3)), helper.absolutePos(new BlockPos(8, 4, 8)), Blocks.AIR.defaultBlockState());
        BlockPos insideTheWall = helper.absolutePos(new BlockPos(9, 3, 5));

        Optional<HomePositioning.StandingSpot> resolved = HomePositioning.resolveSafeStandingSpot(helper.getLevel(), companion, insideTheWall);
        helper.assertTrue(resolved.isPresent(), "a home in the wall of a room should resolve to the room");
        BlockPos roomLow = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos roomHigh = helper.absolutePos(new BlockPos(8, 4, 8));
        BlockPos cell = resolved.get().cell();
        helper.assertTrue(cell.getX() >= roomLow.getX() && cell.getX() <= roomHigh.getX()
                        && cell.getY() >= roomLow.getY() && cell.getY() <= roomHigh.getY()
                        && cell.getZ() >= roomLow.getZ() && cell.getZ() <= roomHigh.getZ(),
                "the standing spot " + cell + " is not in the room " + roomLow + " to " + roomHigh);
        helper.succeed();
    }

    private static final BlockPos ROCK_BED_FOOT = new BlockPos(5, 2, 7);

    private static void buildRockWithABedroom(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 14, 14);
        fillWith(helper, helper.absolutePos(new BlockPos(0, 2, 0)), helper.absolutePos(new BlockPos(14, 10, 14)), Blocks.STONE.defaultBlockState());
        fillWith(helper, helper.absolutePos(new BlockPos(3, 2, 3)), helper.absolutePos(new BlockPos(11, 4, 11)), Blocks.AIR.defaultBlockState());
        placeTestBed(helper, ROCK_BED_FOOT);
    }

    private static void assertInsideTheRockBedroom(GameTestHelper helper, BlockPos spot, String what) {
        BlockPos low = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos high = helper.absolutePos(new BlockPos(11, 4, 11));
        helper.assertTrue(spot.getX() >= low.getX() && spot.getX() <= high.getX()
                        && spot.getY() >= low.getY() && spot.getY() <= high.getY()
                        && spot.getZ() >= low.getZ() && spot.getZ() <= high.getZ(),
                what + " is " + spot + ", outside the bedroom that spans " + low + " to " + high);
    }

    @GameTest(template = "empty")
    public static void aHomeOnTopOfABedStaysInsideItsRoomInsteadOfClimbingOntoTheRoof(GameTestHelper helper) {
        buildRockWithABedroom(helper);
        CompanionEntity companion = createCompanion(helper);
        BlockPos bedHead = helper.absolutePos(ROCK_BED_FOOT.east());

        Optional<HomePositioning.StandingSpot> resolved = HomePositioning.resolveSafeStandingSpot(helper.getLevel(), companion, bedHead.above());
        helper.assertTrue(resolved.isPresent(), "a bed in a room is a safe place to stand beside");
        assertInsideTheRockBedroom(helper, resolved.get().cell(), "the standing spot for a home set on top of a bed");
        helper.succeed();
    }

    private static void buildRockWithABedInATunnel(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 14, 14);
        fillWith(helper, helper.absolutePos(new BlockPos(0, 2, 0)), helper.absolutePos(new BlockPos(14, 10, 14)), Blocks.STONE.defaultBlockState());
        fillWith(helper, helper.absolutePos(new BlockPos(3, 2, 5)), helper.absolutePos(new BlockPos(11, 3, 5)), Blocks.AIR.defaultBlockState());
        placeTestBed(helper, new BlockPos(5, 2, 5));
    }

    @GameTest(template = "empty")
    public static void aHomeOnABedInANarrowTunnelStaysInsideTheTunnel(GameTestHelper helper) {
        buildRockWithABedInATunnel(helper);
        CompanionEntity companion = createCompanion(helper);
        BlockPos bedHead = helper.absolutePos(new BlockPos(6, 2, 5));

        Optional<HomePositioning.StandingSpot> resolved = HomePositioning.resolveSafeStandingSpot(helper.getLevel(), companion, bedHead.above());
        helper.assertTrue(resolved.isPresent(), "a bed in a tunnel has standing room beside it");
        BlockPos tunnelLow = helper.absolutePos(new BlockPos(3, 2, 5));
        BlockPos tunnelHigh = helper.absolutePos(new BlockPos(11, 3, 5));
        BlockPos cell = resolved.get().cell();
        helper.assertTrue(cell.getX() >= tunnelLow.getX() && cell.getX() <= tunnelHigh.getX()
                        && cell.getY() >= tunnelLow.getY() && cell.getY() <= tunnelHigh.getY()
                        && cell.getZ() == tunnelLow.getZ(),
                "the standing spot " + cell + " is outside the tunnel " + tunnelLow + " to " + tunnelHigh);
        helper.assertTrue(resolved.get().position().y - cell.getY() < 0.2D,
                "a companion 1.8 blocks tall cannot stand on the bed in a two-block tunnel, but the spot is " + resolved.get().position());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "farRecall")
    public static void aCompanionThatIsAlreadyLoadedIsSummonedAtOnce(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        ServerPlayer owner = placeMockOwner(helper, 4, 4);
        ServerLevel level = helper.getLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        BlockPos start = helper.absolutePos(new BlockPos(26, 2, 26));
        companion.setPos(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
        companion.setMode(CompanionMode.STAY);
        level.addFreshEntity(companion);

        PendingCompanionCommandQueue.enqueue(level.getServer(), companion.getUUID(), owner.getUUID(), PendingCompanionCommandQueue.Action.SUMMON);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(companion.distanceToSqr(owner) < 16.0D, "a loaded companion should be at its owner's side within a tick or two, but is at " + companion.position());
            helper.assertValueEqual(companion.getMode(), CompanionMode.FOLLOW, "a summoned companion follows");
            CompanionRegistry.forget(level.getServer(), companion.getUUID());
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void sneakClickingTheTopOfABedSetsTheHomeInsideItsRoom(GameTestHelper helper) {
        buildRockWithABedroom(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos start = helper.absolutePos(new BlockPos(8, 2, 5));
        companion.setPos(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(companion);
        BlockPos bedHead = helper.absolutePos(ROCK_BED_FOOT.east());

        try {
            PendingAssignmentState.begin(player.getUUID(), companion.getUUID(), PendingAssignmentState.AssignmentType.HOME,
                    helper.getLevel().dimension(), helper.getLevel().getServer().getTickCount());
            player.setShiftKeyDown(true);
            BlockHitResult topOfTheBed = new BlockHitResult(Vec3.atCenterOf(bedHead).add(0.0D, 0.28D, 0.0D), Direction.UP, bedHead, false);
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, bedHead, topOfTheBed));

            helper.assertTrue(companion.getHomePos().isPresent(), "the sneak-click should have set a home");
            assertInsideTheRockBedroom(helper, companion.getHomePos().get(), "the home set by sneak-clicking the top of a bed");
        } finally {
            PendingAssignmentState.cancel(player.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionCanBeBroughtToAnOwnerStandingOnCarpetSlabsPathsAndFarmland(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        CompanionEntity companion = createCompanion(helper);
        BlockPos start = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(companion);

        List<BlockState> floors = List.of(
                Blocks.WHITE_CARPET.defaultBlockState(),
                Blocks.STONE_SLAB.defaultBlockState(),
                Blocks.DIRT_PATH.defaultBlockState(),
                Blocks.FARMLAND.defaultBlockState(),
                Blocks.SOUL_SAND.defaultBlockState(),
                Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 3));
        for (int i = 0; i < floors.size(); i++) {
            BlockPos ownerCell = helper.absolutePos(new BlockPos(6 + i * 4, 2, 12));
            helper.getLevel().setBlock(ownerCell, floors.get(i), 18);
            CompanionEntity arrived = CompanionDimensionTravel.travelTo(companion, helper.getLevel(), ownerCell);
            helper.assertTrue(arrived == companion, "no safe spot was found beside an owner standing on " + floors.get(i));
            helper.assertTrue(companion.position().distanceTo(Vec3.atBottomCenterOf(ownerCell)) < 4.0D,
                    "the companion should land with an owner standing on " + floors.get(i) + " but is at " + companion.position());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void menuIndicesMapToDocumentedContainers(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        AccessoryIntegration previousAccessories = CompanionAccessories.integration();
        BackpackIntegration previousBackpacks = CompanionBackpacks.integration();
        CompanionMenu menu;
        try {
            CompanionAccessories.install(AccessoryIntegration.NONE);
            CompanionBackpacks.install(BackpackIntegration.NONE);
            menu = new CompanionMenu(1, new Inventory(player), companion);
        } finally {
            CompanionAccessories.install(previousAccessories);
            CompanionBackpacks.install(previousBackpacks);
        }

        helper.assertValueEqual(menu.slots.size(), 83, "menu slot count");
        assertSlot(helper, menu, 6, 9);
        assertSlot(helper, menu, 32, 35);
        assertSlot(helper, menu, 33, 0);
        assertSlot(helper, menu, 41, 8);
        assertSlot(helper, menu, 42, 36);
        assertSlot(helper, menu, 46, 40);
        assertSlot(helper, menu, 47, 9);
        assertSlot(helper, menu, 73, 35);
        assertSlot(helper, menu, 74, 0);
        assertSlot(helper, menu, 82, 8);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fishingSpotFinderRequiresAFull3x3PatchOfSourceWater(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.getLevel().setBlockAndUpdate(origin.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(origin.offset(dx, 0, dz), Blocks.WATER.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(origin.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
            }
        }
        helper.assertTrue(
                FishingSpotFinder.findSpot(helper.getLevel(), origin, 4) != null, "a full 3x3 water patch should be a valid spot"
        );

        helper.getLevel().setBlockAndUpdate(origin.offset(1, 0, 1), Blocks.AIR.defaultBlockState());
        helper.assertTrue(
                FishingSpotFinder.findSpot(helper.getLevel(), origin, 4) == null, "a patch missing one corner should not be a valid spot"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fishingSpotFinderFindsADryShorePositionNextToThePool(GameTestHelper helper) {
        BlockPos poolCenter = helper.absolutePos(new BlockPos(0, 2, 0));
        placeWaterPool(helper, poolCenter, 1);

        BlockPos standPos = FishingSpotFinder.findShorePosition(helper.getLevel(), poolCenter, 4);
        helper.assertTrue(standPos != null, "expected a dry shore position to be found next to the pool");
        helper.assertFalse(
                helper.getLevel().getFluidState(standPos).is(net.minecraft.tags.FluidTags.WATER),
                "the companion must never be told to stand in the water it's fishing"
        );
        helper.assertTrue(
                FishingSpotFinder.isShorePosition(helper.getLevel(), standPos), "the found position should satisfy its own shore-position check"
        );
        helper.succeed();
    }

    private static BlockPos anglerPoolCenter(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(16, 2, 16));
    }

    private static boolean anyHookHasNeverTicked(GameTestHelper helper, BlockPos center) {
        for (net.minecraft.world.entity.Entity entity : helper.getLevel().getEntities(
                (net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(center).inflate(8)
        )) {
            if (entity instanceof net.minecraft.world.entity.projectile.FishingHook hook && hook.tickCount == 0) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty")
    public static void anglerRigReportsNoRodThenCastsOnceOneIsEquipped(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos spot = anglerPoolCenter(helper);
        companion.setPos(spot.getX(), spot.getY(), spot.getZ() - 2);

        helper.assertValueEqual(
                CompanionAnglerRig.tick(companion, spot, drops -> {}), CompanionAnglerRig.CastState.NO_ROD,
                "expected NO_ROD without a fishing rod anywhere in the hotbar"
        );

        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));
        helper.assertValueEqual(
                CompanionAnglerRig.tick(companion, spot, drops -> {}), CompanionAnglerRig.CastState.CASTING,
                "expected the companion to cast once a rod is available"
        );
        helper.assertTrue(companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.FISHING_ROD), "rod was not equipped from hotbar");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anglerRigReusesTheSameHookAcrossRepeatedTicks(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos poolCenter = anglerPoolCenter(helper);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, 0, dz), Blocks.WATER.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
            }
        }
        companion.setPos(poolCenter.getX() + 0.5, poolCenter.getY(), poolCenter.getZ() - 4.0);
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));

        for (int i = 0; i < 20; i++) {
            CompanionAnglerRig.tick(companion, poolCenter, drops -> {});
        }

        int hookCount = 0;
        for (net.minecraft.world.entity.Entity entity : helper.getLevel().getEntities(
                (net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(poolCenter).inflate(6)
        )) {
            if (entity instanceof net.minecraft.world.entity.projectile.FishingHook) {
                hookCount++;
            }
        }
        helper.assertValueEqual(hookCount, 1, "repeated ticks should keep reusing the same cast hook, not spawn a new one every time");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void anglerRigCastsFromASafeApproachDistanceReliablyLandInWater(GameTestHelper helper) {
        BlockPos poolCenter = anglerPoolCenter(helper);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, 0, dz), Blocks.WATER.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
            }
        }
        for (double standoff : new double[] {3.0, 3.5, 4.0}) {
            int hits = 0;
            int trials = 8;
            for (int trial = 0; trial < trials; trial++) {
                CompanionEntity companion = createCompanion(helper);
                companion.setPos(poolCenter.getX() + 0.5, poolCenter.getY(), poolCenter.getZ() - standoff);
                companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));
                CompanionAnglerRig.tick(companion, poolCenter, drops -> {});
                for (int i = 0; i < 30; i++) {
                    for (net.minecraft.world.entity.Entity entity : helper.getLevel().getEntities(
                            (net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(poolCenter).inflate(6)
                    )) {
                        if (entity instanceof net.minecraft.world.entity.projectile.FishingHook hook) {
                            hook.tick();
                        }
                    }
                }
                boolean landedInWater = false;
                for (net.minecraft.world.entity.Entity entity : helper.getLevel().getEntities(
                        (net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(poolCenter).inflate(6)
                )) {
                    if (entity instanceof net.minecraft.world.entity.projectile.FishingHook hook) {
                        landedInWater = helper.getLevel().getFluidState(hook.blockPosition()).is(net.minecraft.tags.FluidTags.WATER);
                        hook.discard();
                    }
                }
                if (landedInWater) {
                    hits++;
                }
            }
            helper.assertTrue(
                    hits >= trials - 1, "expected casts from " + standoff + " blocks (the controller stands 3 to 4 blocks back) to almost always land in a bare 3x3 pool, got " + hits + "/" + trials
            );
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void anglerRigCatchesFishFromOpenWater(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos poolCenter = anglerPoolCenter(helper);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, 0, dz), Blocks.WATER.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
            }
        }
        companion.setPos(poolCenter.getX() + 0.5, poolCenter.getY(), poolCenter.getZ() - 4.0);
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));

        List<ItemStack> caught = new ArrayList<>();
        helper.succeedWhen(() -> {
            CompanionAnglerRig.CastState state = CompanionAnglerRig.tick(companion, poolCenter, caught::addAll);
            if (helper.getTick() > 5) {
                helper.assertFalse(anyHookHasNeverTicked(helper, poolCenter), "the hook was never ticked: a cast must start and stay inside the test box");
            }
            helper.assertTrue(state == CompanionAnglerRig.CastState.CAUGHT, "no catch yet");
            helper.assertFalse(caught.isEmpty(), "reeling in produced no items");
        });
    }

    private static final int WATER_POOL_SHORE_MARGIN = 4;

    // Builds a raised-bank pond, not a flush one: the shore's walkable surface (Y+1) sits one block above
    // the water (Y0), with solid stone at Y0 everywhere outside the water's own footprint containing it.
    // A flush shore (open air at the water's own level, no containment) lets vanilla's own fluid spread
    // physics flood it within a few ticks - a real defect this exact test setup used to hit.
    private static void placeWaterPool(GameTestHelper helper, BlockPos center, int halfSize) {
        int outer = halfSize + WATER_POOL_SHORE_MARGIN;
        for (int dx = -outer; dx <= outer; dx++) {
            for (int dz = -outer; dz <= outer; dz++) {
                boolean isWater = Math.abs(dx) <= halfSize && Math.abs(dz) <= halfSize;
                helper.getLevel().setBlockAndUpdate(center.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(
                        center.offset(dx, 0, dz), isWater ? Blocks.WATER.defaultBlockState() : Blocks.STONE.defaultBlockState()
                );
                helper.getLevel().setBlockAndUpdate(center.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(center.offset(dx, 2, dz), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static CompanionEntity setUpHomeAngler(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        return companion;
    }

    private static void placeFishingMarker(GameTestHelper helper, BlockPos markerPos) {
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
    }

    @GameTest(template = "empty", timeoutTicks = 350)
    public static void anglerRigKeepsTheHookFromDriftingOutOfATightPool(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos poolCenter = anglerPoolCenter(helper);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, 0, dz), Blocks.WATER.defaultBlockState());
                helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
            }
        }
        companion.setPos(poolCenter.getX() + 0.5, poolCenter.getY(), poolCenter.getZ() - 4.0);
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));

        long startTick = helper.getLevel().getGameTime();
        helper.succeedWhen(() -> {
            CompanionAnglerRig.tick(companion, poolCenter, drops -> {});
            if (helper.getTick() > 5) {
                helper.assertFalse(anyHookHasNeverTicked(helper, poolCenter), "the hook was never ticked: a cast must start and stay inside the test box");
            }
            for (net.minecraft.world.entity.Entity entity : helper.getLevel().getEntities(
                    (net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(poolCenter).inflate(4)
            )) {
                if (entity instanceof net.minecraft.world.entity.projectile.FishingHook hook) {
                    helper.assertTrue(
                            hook.position().distanceToSqr(Vec3.atCenterOf(poolCenter)) <= 2.25,
                            "the hook should never be allowed to drift out of a minimal 3x3 pool while waiting"
                    );
                }
            }
            helper.assertTrue(helper.getLevel().getGameTime() - startTick >= 300, "still observing the hook for drift");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void fishingHoleClaimsSiteAndDepositsItsCatchIntoCargo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeAngler(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeFishingMarker(helper, markerPos);
        BlockPos poolCenter = helper.absolutePos(new BlockPos(8, 2, 3));
        placeWaterPool(helper, poolCenter, 1);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FISHING);

            BlockPos standPos = FishingSpotFinder.findShorePosition(helper.getLevel(), poolCenter, 4);
            helper.assertTrue(standPos != null, "expected a dry shore position to exist next to the pool");
            companion.setPos(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5);

            helper.succeedWhen(() -> {
                helper.assertTrue(CompanionFishingController.isActive(companion), "expected the companion to find and claim the fishing hole");
                CompanionFishingController.tick(companion);
                boolean gotCatch = false;
                for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                    if (!companion.getInventory().getItem(slot).isEmpty()) {
                        gotCatch = true;
                    }
                }
                helper.assertTrue(gotCatch, "no catch deposited into cargo yet");
            });
        });
    }

    @GameTest(template = "empty")
    public static void fishingHoleNeverClaimsASiteWithNoQualifyingWater(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeAngler(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeFishingMarker(helper, markerPos);
        BlockPos puddleCenter = helper.absolutePos(new BlockPos(2, 2, 3));
        helper.getLevel().setBlockAndUpdate(puddleCenter, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(puddleCenter.offset(1, 0, 0), Blocks.WATER.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(puddleCenter.offset(0, 0, 1), Blocks.WATER.defaultBlockState());

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FISHING);

            helper.assertFalse(
                    CompanionFishingController.isActive(companion), "a puddle smaller than 3x3 should never be claimed as a fishing spot"
            );
            helper.assertFalse(site.isClaimed(), "the site should remain unclaimed with no qualifying water nearby");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void fishingHoleReleasesClaimWhenItsWaterIsDrained(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeAngler(helper);
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeFishingMarker(helper, markerPos);
        BlockPos poolCenter = helper.absolutePos(new BlockPos(8, 2, 3));
        placeWaterPool(helper, poolCenter, 1);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FISHING);

            helper.assertTrue(CompanionFishingController.isActive(companion), "expected the companion to claim the fishing hole");
            helper.assertTrue(site.isClaimed(), "claiming the site should mark it claimed");

            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    helper.getLevel().setBlockAndUpdate(poolCenter.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
                }
            }

            helper.assertFalse(
                    CompanionFishingController.isActive(companion), "draining the pond to below 3x3 should stop the companion from continuing to fish it"
            );
            helper.assertFalse(site.isClaimed(), "the site should release its claim once its water no longer qualifies");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void fishingHoleWithdrawsRodFromStorageWhenNoneEquipped(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeAngler(helper);

        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        placeStorehouse(helper, companion, helper.absolutePos(new BlockPos(1, 2, 1)), 3, 3, 3);
        AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow().setItem(0, new ItemStack(Items.FISHING_ROD));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeFishingMarker(helper, markerPos);
        BlockPos poolCenter = helper.absolutePos(new BlockPos(8, 2, 3));
        placeWaterPool(helper, poolCenter, 1);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FISHING);

            helper.assertTrue(CompanionFishingController.isActive(companion), "expected the companion to claim the fishing hole even without a rod yet");
            BlockPos standPos = FishingSpotFinder.findShorePosition(helper.getLevel(), poolCenter, 4);
            helper.assertTrue(standPos != null, "expected a dry shore position to exist next to the pool");
            companion.setPos(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5);
            CompanionFishingController.tick(companion);
            helper.assertTrue(
                    companion.getFishingState().isWithdrawing(), "with no rod equipped the companion should head to its home chest instead of stalling"
            );

            companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);
            for (int tick = 0; tick < 20 && companion.getFishingState().isWithdrawing(); tick++) {
                CompanionFishingController.tick(companion);
            }
            helper.assertFalse(
                    companion.getFishingState().isWithdrawing(), "the withdraw trip should finish once the companion has arrived, withdrawn, and held the lid open briefly"
            );
            helper.assertTrue(
                    companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.FISHING_ROD), "a fishing rod should have been withdrawn and equipped from the chest"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void fishingHoleYieldsInsteadOfFreezingWhenNoRodExistsAnywhere(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeAngler(helper);

        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        placeStorehouse(helper, companion, helper.absolutePos(new BlockPos(1, 2, 1)), 3, 3, 3);

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeFishingMarker(helper, markerPos);
        BlockPos poolCenter = helper.absolutePos(new BlockPos(8, 2, 3));
        placeWaterPool(helper, poolCenter, 1);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.FISHING);

            helper.assertFalse(
                    CompanionFishingController.isActive(companion),
                    "with no rod in the hotbar or in storage the job must report no work, so the job goal yields instead of holding the "
                            + "companion frozen in place for the whole job-timer slice"
            );
            helper.assertFalse(site.isClaimed(), "a fishing hole must not be claimed by a companion that has no way to fish it");
            helper.assertFalse(
                    companion.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.FISHING_ROD), "the chest had no spare rod, so nothing should have been equipped"
            );

            AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow().setItem(0, new ItemStack(Items.FISHING_ROD));
            helper.assertTrue(
                    CompanionFishingController.isActive(companion), "a rod appearing in the storehouse should make the fishing hole workable again"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void opportunisticFishingActivatesInFollowModeWithAutoAndQualifyingWater(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.setMode(CompanionMode.FOLLOW);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.setWorkJobSettings(WorkJob.FISHING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));
        placeWaterPool(helper, origin.offset(3, 0, 0), 1);

        CompanionOpportunisticFishingGoal goal = new CompanionOpportunisticFishingGoal(companion);
        helper.assertFalse(goal.canUse(), "expected the goal to wait out its commit delay rather than activate the instant it becomes eligible");

        helper.runAfterDelay(CompanionOpportunisticFishingGoal.COMMIT_DELAY_TICKS, () -> {
            helper.assertTrue(
                    goal.canUse(),
                    "expected the goal to activate once its commit delay has elapsed, with Auto set, a rod equipped, and qualifying water in range"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void opportunisticFishingCommitDelayResetsIfEligibilityBreaksMidWait(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.setMode(CompanionMode.FOLLOW);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.setWorkJobSettings(WorkJob.FISHING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));
        placeWaterPool(helper, origin.offset(3, 0, 0), 1);

        CompanionOpportunisticFishingGoal goal = new CompanionOpportunisticFishingGoal(companion);
        helper.assertFalse(goal.canUse(), "expected the goal to start waiting out its commit delay");

        int halfway = CompanionOpportunisticFishingGoal.COMMIT_DELAY_TICKS / 2;
        helper.runAfterDelay(halfway, () -> {
            companion.setMode(CompanionMode.HOME);
            helper.assertFalse(goal.canUse(), "expected the goal to stay inactive once mode leaves Follow/Wander mid-delay");
            companion.setMode(CompanionMode.FOLLOW);

            helper.runAfterDelay(halfway + 10, () -> {
                helper.assertFalse(
                        goal.canUse(),
                        "expected the interruption to have reset the commit delay - it should still be waiting, not counting time from before the interruption"
                );
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void opportunisticFishingCommitDelayOnlyStartsOnceTheCompanionStopsMoving(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.setMode(CompanionMode.FOLLOW);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.setWorkJobSettings(WorkJob.FISHING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));
        placeWaterPool(helper, origin.offset(3, 0, 0), 1);
        companion.setDeltaMovement(0.3, 0.0, 0.0);

        CompanionOpportunisticFishingGoal goal = new CompanionOpportunisticFishingGoal(companion);
        helper.assertFalse(goal.canUse(), "expected the goal to refuse to even start its commit delay while the companion is still moving");

        helper.runAfterDelay(50, () -> {
            helper.assertFalse(goal.canUse(), "the companion never stopped moving, so no commit delay should have started counting yet");

            companion.setDeltaMovement(0.0, 0.0, 0.0);
            helper.assertFalse(goal.canUse(), "expected the very first still tick to start the commit delay, not satisfy it immediately");

            helper.runAfterDelay(CompanionOpportunisticFishingGoal.COMMIT_DELAY_TICKS - 1, () -> {
                helper.assertFalse(goal.canUse(), "expected the goal to still be waiting one tick before its commit delay elapses");

                helper.runAfterDelay(1, () -> {
                    helper.assertTrue(
                            goal.canUse(), "expected the goal to activate once it had genuinely been standing still for the full commit delay"
                    );
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty")
    public static void opportunisticFishingStaysInactiveInManualMode(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.setMode(CompanionMode.FOLLOW);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.setWorkJobSettings(WorkJob.FISHING, new WorkJobSettings(1, new int[] {2}, new boolean[0]));
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));
        placeWaterPool(helper, origin.offset(6, 0, 0), 1);

        CompanionOpportunisticFishingGoal goal = new CompanionOpportunisticFishingGoal(companion);
        helper.assertFalse(goal.canUse(), "Manual mode should mean Work Site only - the opportunistic goal must never activate");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void opportunisticFishingStaysInactiveOutsideFollowOrWanderMode(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));
        placeWaterPool(helper, origin.offset(6, 0, 0), 1);

        CompanionOpportunisticFishingGoal goal = new CompanionOpportunisticFishingGoal(companion);
        helper.assertFalse(goal.canUse(), "the opportunistic goal must never activate in Home mode - that is the Work Site's job to do");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void opportunisticFishingStaysInactiveWithNoQualifyingWaterInRange(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.setMode(CompanionMode.WANDER);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.setWorkJobSettings(WorkJob.FISHING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));

        CompanionOpportunisticFishingGoal goal = new CompanionOpportunisticFishingGoal(companion);
        helper.assertFalse(goal.canUse(), "expected the goal to be waiting out its commit delay, not yet even searching for water");

        helper.runAfterDelay(CompanionOpportunisticFishingGoal.COMMIT_DELAY_TICKS, () -> {
            helper.assertFalse(
                    goal.canUse(), "with no qualifying water anywhere nearby the goal should still not activate once its commit delay elapses"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void opportunisticFishingDeliversACatchToTheAssignedChestWithoutABreak(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        companion.setMode(CompanionMode.WANDER);
        companion.setJobEnabled(WorkJob.FISHING, true);
        companion.setWorkJobSettings(WorkJob.FISHING, new WorkJobSettings(0, new int[] {0}, new boolean[0]));
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));

        BlockPos chestPos = helper.absolutePos(new BlockPos(-8, 2, 0));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        companion.setHomePos(chestPos, helper.getLevel().dimension());
        placeStorehouse(helper, companion, helper.absolutePos(new BlockPos(-8, 2, 1)), 3, 3, 3);

        BlockPos poolCenter = helper.absolutePos(new BlockPos(3, 2, 0));
        placeWaterPool(helper, poolCenter, 1);

        CompanionOpportunisticFishingGoal goal = new CompanionOpportunisticFishingGoal(companion);
        helper.assertFalse(goal.canUse(), "expected the goal to wait out its commit delay before searching for water at all");

        helper.runAfterDelay(CompanionOpportunisticFishingGoal.COMMIT_DELAY_TICKS, () -> {
            helper.assertTrue(goal.canUse(), "expected the goal to find the qualifying water once its commit delay elapsed");
            goal.start();

            BlockPos standPos = FishingSpotFinder.findShorePosition(helper.getLevel(), poolCenter, 4);
            helper.assertTrue(standPos != null, "expected a dry shore position to exist next to the pool");
            companion.setPos(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5);

            helper.succeedWhen(() -> {
                helper.assertTrue(goal.canContinueToUse(), "expected the goal to keep running");
                goal.tick();
                Container chest = (Container) helper.getLevel().getBlockEntity(chestPos);
                boolean gotCatch = false;
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    if (!chest.getItem(slot).isEmpty()) {
                        gotCatch = true;
                    }
                }
                helper.assertTrue(gotCatch, "no catch deposited into the storehouse chest yet");
                helper.assertFalse(companion.isOnBreak(), "opportunistic fishing must never trigger a between-job break");
            });
        });
    }

    private static CompanionEntity setUpHomeHusbandryCompanion(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.HUSBANDRY, true);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        return companion;
    }

    private static void placeHusbandryMarker(GameTestHelper helper, BlockPos markerPos) {
        var placed = ModWorkSiteBlocks.WORK_SITE_MARKER.get().defaultBlockState().setValue(WorkSiteMarkerBlock.FACING, Direction.SOUTH);
        helper.getLevel().setBlockAndUpdate(markerPos, placed);
    }

    @GameTest(template = "empty")
    public static void jobControllersNeverLoadAChunkToResolveAClaimedSiteWhoseChunkIsNotLoaded(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(8, 0, 8))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }
        CompanionEntity companion = createCompanion(helper);
        BlockPos standingPos = helper.absolutePos(new BlockPos(4, 2, 4));
        companion.setPos(standingPos.getX() + 0.5, standingPos.getY(), standingPos.getZ() + 0.5);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        companion.getInventory().setItem(0, new ItemStack(Items.FISHING_ROD));
        companion.setOnGround(true);

        BlockPos farBase = helper.absolutePos(BlockPos.ZERO).offset(100_000, 64, 100_000);
        BlockPos miningSite = farBase;
        BlockPos groveSite = farBase.offset(64, 0, 0);
        BlockPos fieldSite = farBase.offset(128, 0, 0);
        BlockPos fishingSite = farBase.offset(192, 0, 0);
        BlockPos penSite = farBase.offset(256, 0, 0);
        BlockPos orePos = farBase.offset(320, 0, 0);
        List<BlockPos> farPositions = List.of(miningSite, groveSite, fieldSite, fishingSite, penSite, orePos);
        for (BlockPos pos : farPositions) {
            helper.assertFalse(helper.getLevel().isAreaLoaded(pos, 0), "test setup: the chunk at " + pos + " must start out unloaded");
        }

        companion.getMiningState().setActiveSite(miningSite, WorkSiteJobType.TUNNEL);
        companion.getWoodCuttingState().setActiveSite(groveSite);
        companion.getFarmingState().setActiveSite(fieldSite);
        companion.getFishingState().setActiveSite(fishingSite);
        companion.getHusbandryState().setActiveSite(penSite);

        helper.assertFalse(CompanionMiningController.isActive(companion), "mining must report no work for a claimed site whose chunk is not loaded");
        helper.assertFalse(CompanionWoodCuttingController.isActive(companion), "wood cutting must report no work for a claimed site whose chunk is not loaded");
        helper.assertFalse(CompanionFarmingController.isActive(companion), "farming must report no work for a claimed site whose chunk is not loaded");
        helper.assertFalse(CompanionFishingController.isActive(companion), "fishing must report no work for a claimed site whose chunk is not loaded");
        helper.assertFalse(CompanionHusbandryController.isActive(companion), "husbandry must report no work for a claimed site whose chunk is not loaded");
        helper.assertFalse(CompanionMiningController.isSafeToMine(helper.getLevel(), orePos),
                "an ore whose neighbours sit in unloaded chunks is never safe to mine");

        for (BlockPos pos : farPositions) {
            helper.assertFalse(helper.getLevel().isAreaLoaded(pos, 0),
                    "resolving a claimed site or an ore's neighbours must never load a chunk, but the one at " + pos + " is loaded now");
        }
        helper.assertTrue(companion.getMiningState().activeSitePos() == null, "the unloaded mining site should have been dropped");
        helper.assertTrue(companion.getWoodCuttingState().activeSitePos() == null, "the unloaded grove site should have been dropped");
        helper.assertTrue(companion.getFarmingState().activeSitePos() == null, "the unloaded field site should have been dropped");
        helper.assertTrue(companion.getFishingState().activeSitePos() == null, "the unloaded fishing site should have been dropped");
        helper.assertTrue(companion.getHusbandryState().activeSitePos() == null, "the unloaded pen site should have been dropped");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void husbandryProbesAtMostFiveAnimalsPerSearchAndWorksThroughAnUnreachablePen(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(31, 0, 31))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }
        for (int x = 9; x <= 23; x++) {
            for (int z = 6; z <= 20; z++) {
                if (x == 9 || x == 23 || z == 6 || z == 20) {
                    helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 2, z)), Blocks.OAK_FENCE.defaultBlockState());
                }
            }
        }

        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, false, false, true}));
        BlockPos outsideThePen = helper.absolutePos(new BlockPos(26, 2, 15));
        companion.setPos(outsideThePen.getX() + 0.5, outsideThePen.getY(), outsideThePen.getZ() + 0.5);
        companion.setOnGround(true);

        BlockPos markerPos = helper.absolutePos(new BlockPos(16, 2, 25));
        placeHusbandryMarker(helper, markerPos);

        int cowCount = 14;
        List<Cow> cows = new ArrayList<>();
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            for (int i = 0; i < cowCount; i++) {
                Cow cow = EntityType.COW.create(helper.getLevel());
                helper.assertTrue(cow != null, "cow entity creation failed");
                cow.setNoAi(true);
                BlockPos cowPos = helper.absolutePos(new BlockPos(15 + (i % 3), 2, 12 + ((i / 3) % 3)));
                cow.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 0.5);
                helper.getLevel().addFreshEntity(cow);
                cows.add(cow);
            }
        });

        long[] probesBeforeSearch = {0L};
        for (int search = 1; search <= 4; search++) {
            int searchNumber = search;
            helper.runAfterDelay(1 + search, () -> {
                CompanionHusbandryState state = companion.getHusbandryState();
                probesBeforeSearch[0] = state.reachabilityProbesPerformed();
                boolean active = CompanionHusbandryController.isActive(companion);
                long probesThisSearch = state.reachabilityProbesPerformed() - probesBeforeSearch[0];
                helper.assertFalse(active, "test setup: no cow may be reachable from outside the fence (the marker must stay too far from the ring "
                        + "to serve as a jump perch over it), but search " + searchNumber + " found work");
                helper.assertTrue(probesThisSearch <= CompanionHusbandryController.MAX_REACHABILITY_PROBES_PER_SEARCH,
                        "expected search " + searchNumber + " to probe at most " + CompanionHusbandryController.MAX_REACHABILITY_PROBES_PER_SEARCH
                                + " animals, but it probed " + probesThisSearch);
                if (searchNumber == 1) {
                    helper.assertValueEqual(probesThisSearch, (long) CompanionHusbandryController.MAX_REACHABILITY_PROBES_PER_SEARCH,
                            "expected the first search against " + cowCount + " unreachable cows to stop exactly at the probe cap");
                }
                if (searchNumber == 4) {
                    helper.assertValueEqual(state.reachabilityProbesPerformed(), (long) cowCount,
                            "expected the searches to have probed every cow exactly once between them, walking on through the pen "
                                    + "instead of re-probing the animals already remembered as unreachable");
                    helper.assertTrue(cows.stream().allMatch(Entity::isAlive), "no cow should have been slaughtered through the fence");
                    helper.succeed();
                }
            });
        }
    }

    @GameTest(template = "empty")
    public static void husbandryClaimsMarkerAndReleasesWhenNothingToDo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, true, false, false}));
        companion.getInventory().setItem(0, new ItemStack(Items.SHEARS));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            helper.assertFalse(CompanionHusbandryController.isActive(companion), "no sheep nearby yet, should not claim");
            helper.assertFalse(site.isClaimed(), "the site should remain unclaimed with nothing to shear");

            Sheep sheep = EntityType.SHEEP.create(helper.getLevel());
            helper.assertTrue(sheep != null, "sheep entity creation failed");
            BlockPos sheepPos = helper.absolutePos(new BlockPos(2, 2, 1));
            sheep.setPos(sheepPos.getX() + 0.5, sheepPos.getY(), sheepPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(sheep);

            helper.assertTrue(CompanionHusbandryController.isActive(companion), "expected the companion to claim the pen once a shearable sheep exists");
            helper.assertTrue(site.isClaimedBy(companion), "claiming the site should mark it claimed by this companion");

            sheep.discard();

            helper.assertFalse(
                    CompanionHusbandryController.isActive(companion), "removing the only sheep should stop the companion from continuing to work this pen"
            );
            helper.assertFalse(site.isClaimed(), "the site should release its claim once there is nothing left to do");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryMilksNearbyAdultCowIntoCargoUsingBucketFromCargo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {true, false, false, false}));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.BUCKET, 1));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos cowPos = helper.absolutePos(new BlockPos(2, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Cow cow = EntityType.COW.create(helper.getLevel());
            helper.assertTrue(cow != null, "cow entity creation failed");
            cow.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(cow);
            companion.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 1.5);

            helper.succeedWhen(() -> {
                helper.assertTrue(CompanionHusbandryController.isActive(companion), "expected the companion to claim the pen and target the cow");
                CompanionHusbandryController.tick(companion);
                boolean gotMilk = false;
                for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                    if (companion.getInventory().getItem(slot).is(Items.MILK_BUCKET)) {
                        gotMilk = true;
                    }
                }
                helper.assertTrue(gotMilk, "no milk bucket deposited into cargo yet");
            });
        });
    }

    @GameTest(template = "empty")
    public static void husbandryNeverMilksBabyCow(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {true, false, false, false}));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.BUCKET, 1));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos cowPos = helper.absolutePos(new BlockPos(2, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Cow cow = EntityType.COW.create(helper.getLevel());
            helper.assertTrue(cow != null, "cow entity creation failed");
            cow.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 0.5);
            cow.setAge(-24000);
            helper.getLevel().addFreshEntity(cow);
            companion.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 1.5);

            helper.assertFalse(
                    CompanionHusbandryController.isActive(companion), "a baby cow should never be considered a valid milk target"
            );
            helper.assertFalse(site.isClaimed(), "the site should not be claimed when the only cow present is a baby");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryShearsAdultSheepIntoCargoAndSkipsAlreadySheared(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, true, false, false}));
        companion.getInventory().setItem(0, new ItemStack(Items.SHEARS));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos sheepPos = helper.absolutePos(new BlockPos(2, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Sheep sheep = EntityType.SHEEP.create(helper.getLevel());
            helper.assertTrue(sheep != null, "sheep entity creation failed");
            sheep.setPos(sheepPos.getX() + 0.5, sheepPos.getY(), sheepPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(sheep);
            companion.setPos(sheepPos.getX() + 0.5, sheepPos.getY(), sheepPos.getZ() + 1.5);

            helper.assertTrue(CompanionHusbandryController.isActive(companion), "expected the companion to target the shearable sheep");
            for (int tick = 0; tick < 5 && !sheep.isSheared(); tick++) {
                CompanionHusbandryController.tick(companion);
            }
            helper.assertTrue(sheep.isSheared(), "the sheep should be sheared now");
            boolean gotDrop = false;
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                if (!companion.getInventory().getItem(slot).isEmpty()) {
                    gotDrop = true;
                }
            }
            helper.assertTrue(gotDrop, "expected wool to land in cargo");
            helper.assertFalse(
                    CompanionHusbandryController.isActive(companion), "an already-sheared sheep should no longer be a valid target"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryCollectsDroppedEggWithinThePen(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, false, true, false}));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos eggPos = helper.absolutePos(new BlockPos(2, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            ItemEntity egg = new ItemEntity(helper.getLevel(), eggPos.getX() + 0.5, eggPos.getY(), eggPos.getZ() + 0.5, new ItemStack(Items.EGG));
            helper.getLevel().addFreshEntity(egg);
            companion.setPos(eggPos.getX() + 0.5, eggPos.getY(), eggPos.getZ() + 0.5);

            helper.assertTrue(CompanionHusbandryController.isActive(companion), "expected the companion to target the dropped egg");
            CompanionHusbandryController.tick(companion);
            helper.assertTrue(
                    companion.getHusbandryState().targetEntityUuid() == null,
                    "arriving at the egg should clear the target immediately, handing off to the companion's own passive pickup"
            );

            companion.pickUpItem(egg);
            boolean gotEgg = false;
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                if (companion.getInventory().getItem(slot).is(Items.EGG)) {
                    gotEgg = true;
                }
            }
            helper.assertTrue(gotEgg, "expected the companion's already-tested passive pickup to place the egg into cargo");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryForceLaysWhenNoEggIsAlreadyOnTheGround(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, false, true, false}));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos chickenPos = helper.absolutePos(new BlockPos(2, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Chicken chicken = EntityType.CHICKEN.create(helper.getLevel());
            helper.assertTrue(chicken != null, "chicken entity creation failed");
            chicken.setPos(chickenPos.getX() + 0.5, chickenPos.getY(), chickenPos.getZ() + 0.5);
            chicken.eggTime = 6000;
            helper.getLevel().addFreshEntity(chicken);
            companion.setPos(chickenPos.getX() + 0.5, chickenPos.getY(), chickenPos.getZ() + 1.5);

            helper.assertTrue(
                    CompanionHusbandryController.isActive(companion), "expected the companion to target the chicken to nudge its lay timer"
            );
            CompanionHusbandryController.tick(companion);
            helper.assertTrue(chicken.eggTime <= 1, "expected the chicken's lay timer to be nudged down to fire on its own next tick");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryBreedsTwoEligibleCowsWithWheatFromCargo(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, false, false, false, true}));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.WHEAT, 2));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos cowPos = helper.absolutePos(new BlockPos(2, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Cow cowA = EntityType.COW.create(helper.getLevel());
            Cow cowB = EntityType.COW.create(helper.getLevel());
            helper.assertTrue(cowA != null && cowB != null, "cow entity creation failed");
            cowA.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 0.5);
            cowB.setPos(cowPos.getX() + 1.5, cowPos.getY(), cowPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(cowA);
            helper.getLevel().addFreshEntity(cowB);
            companion.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 1.5);

            helper.succeedWhen(() -> {
                CompanionHusbandryController.isActive(companion);
                CompanionHusbandryController.tick(companion);
                helper.assertTrue(cowA.isInLove() && cowB.isInLove(), "expected both cows to have been fed wheat into love mode");
            });
        });
    }

    @GameTest(template = "empty")
    public static void husbandryNeverBreedsWithOnlyOneEligibleAnimal(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, false, false, false, true}));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.WHEAT, 2));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos cowPos = helper.absolutePos(new BlockPos(2, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Cow cow = EntityType.COW.create(helper.getLevel());
            helper.assertTrue(cow != null, "cow entity creation failed");
            cow.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(cow);
            companion.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 1.5);

            helper.assertFalse(
                    CompanionHusbandryController.isActive(companion), "a single cow with no mate should never be a valid breeding target"
            );
            helper.assertFalse(site.isClaimed(), "the site should remain unclaimed with only one breedable cow and nothing else to do");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryBreedingWithdrawsFeedFromTheSiteChestWhenCargoIsEmpty(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, false, false, false, true}));

        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow().setItem(0, new ItemStack(Items.WHEAT, 4));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos cowPos = helper.absolutePos(new BlockPos(3, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Cow cowA = EntityType.COW.create(helper.getLevel());
            Cow cowB = EntityType.COW.create(helper.getLevel());
            helper.assertTrue(cowA != null && cowB != null, "cow entity creation failed");
            cowA.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 0.5);
            cowB.setPos(cowPos.getX() + 1.5, cowPos.getY(), cowPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(cowA);
            helper.getLevel().addFreshEntity(cowB);

            CompanionHusbandryController.isActive(companion);
            CompanionHusbandryController.tick(companion);
            helper.assertTrue(
                    companion.getHusbandryState().isWithdrawing(), "with no wheat anywhere the companion should head to its home chest"
            );

            companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);
            for (int tick = 0; tick < 20 && companion.getHusbandryState().isWithdrawing(); tick++) {
                CompanionHusbandryController.tick(companion);
            }
            helper.assertFalse(
                    companion.getHusbandryState().isWithdrawing(), "the withdraw trip should finish once the companion has arrived and withdrawn"
            );
            boolean gotWheat = false;
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                if (companion.getInventory().getItem(slot).is(Items.WHEAT)) {
                    gotWheat = true;
                }
            }
            helper.assertTrue(gotWheat, "wheat should have been withdrawn from the chest into cargo");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void husbandrySlaughtersSurplusButNeverBelowThreshold(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {1}, new boolean[] {false, false, false, true}));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);

        List<Chicken> chickens = new ArrayList<>();
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            for (int i = 0; i < 9; i++) {
                Chicken chicken = EntityType.CHICKEN.create(helper.getLevel());
                helper.assertTrue(chicken != null, "chicken entity creation failed");
                BlockPos pos = helper.absolutePos(new BlockPos(1 + (i % 3), 2, 2 - (i / 3)));
                chicken.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                helper.getLevel().addFreshEntity(chicken);
                chickens.add(chicken);
            }
            BlockPos standPos = helper.absolutePos(new BlockPos(2, 2, 1));
            companion.setPos(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5);

            helper.succeedWhen(() -> {
                CompanionHusbandryController.isActive(companion);
                CompanionHusbandryController.tick(companion);
                long alive = chickens.stream().filter(Entity::isAlive).count();
                helper.assertTrue(alive >= 6, "population should never drop below the threshold of 6");
                helper.assertTrue(alive == 6, "population has not yet converged to the threshold");
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void husbandrySlaughtersAcrossMultipleSpeciesIndependentlyAndNeverTouchesAMooshroom(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, false, false, true}));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);

        List<Cow> cows = new ArrayList<>();
        List<Pig> pigs = new ArrayList<>();
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            for (int i = 0; i < 5; i++) {
                Cow cow = EntityType.COW.create(helper.getLevel());
                helper.assertTrue(cow != null, "cow entity creation failed");
                BlockPos pos = helper.absolutePos(new BlockPos(1 + i, 2, 2));
                cow.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                helper.getLevel().addFreshEntity(cow);
                cows.add(cow);
            }
            MushroomCow mooshroom = EntityType.MOOSHROOM.create(helper.getLevel());
            helper.assertTrue(mooshroom != null, "mooshroom entity creation failed");
            BlockPos mooshroomPos = helper.absolutePos(new BlockPos(3, 2, 1));
            mooshroom.setPos(mooshroomPos.getX() + 0.5, mooshroomPos.getY(), mooshroomPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(mooshroom);
            for (int i = 0; i < 5; i++) {
                Pig pig = EntityType.PIG.create(helper.getLevel());
                helper.assertTrue(pig != null, "pig entity creation failed");
                BlockPos pos = helper.absolutePos(new BlockPos(1 + i, 2, 0));
                pig.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                helper.getLevel().addFreshEntity(pig);
                pigs.add(pig);
            }
            BlockPos standPos = helper.absolutePos(new BlockPos(2, 2, 1));
            companion.setPos(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5);

            helper.succeedWhen(() -> {
                CompanionHusbandryController.isActive(companion);
                CompanionHusbandryController.tick(companion);
                long aliveCows = cows.stream().filter(Entity::isAlive).count();
                long alivePigs = pigs.stream().filter(Entity::isAlive).count();
                helper.assertTrue(aliveCows >= 4, "cow population should never drop below the threshold of 4");
                helper.assertTrue(alivePigs >= 4, "pig population should never drop below the threshold of 4");
                helper.assertTrue(mooshroom.isAlive(), "a mooshroom must never be touched by a cow surplus cull");
                helper.assertTrue(aliveCows == 4 && alivePigs == 4, "both species should have converged to the threshold of 4");
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void husbandryNeverSlaughtersNamedLeashedOrJuvenileAnimals(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, false, false, true}));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Chicken named = EntityType.CHICKEN.create(helper.getLevel());
            Chicken leashed = EntityType.CHICKEN.create(helper.getLevel());
            Chicken baby = EntityType.CHICKEN.create(helper.getLevel());
            Chicken plainA = EntityType.CHICKEN.create(helper.getLevel());
            Chicken plainB = EntityType.CHICKEN.create(helper.getLevel());
            Chicken plainC = EntityType.CHICKEN.create(helper.getLevel());
            helper.assertTrue(
                    named != null && leashed != null && baby != null && plainA != null && plainB != null && plainC != null,
                    "chicken entity creation failed"
            );
            named.setCustomName(Component.literal("Henrietta"));
            leashed.setLeashedTo(companion, false);
            baby.setAge(-24000);

            Chicken[] chickens = {named, leashed, baby, plainA, plainB, plainC};
            for (int i = 0; i < chickens.length; i++) {
                BlockPos pos = helper.absolutePos(new BlockPos(1 + i, 2, 1));
                chickens[i].setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                helper.getLevel().addFreshEntity(chickens[i]);
            }
            BlockPos standPos = helper.absolutePos(new BlockPos(3, 2, 1));
            companion.setPos(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5);

            helper.succeedWhen(() -> {
                CompanionHusbandryController.isActive(companion);
                CompanionHusbandryController.tick(companion);
                long alivePlain = List.of(plainA, plainB, plainC).stream().filter(Entity::isAlive).count();
                helper.assertTrue(named.isAlive(), "a named chicken must never be slaughtered");
                helper.assertTrue(leashed.isAlive(), "a leashed chicken must never be slaughtered");
                helper.assertTrue(baby.isAlive(), "a baby chicken must never be slaughtered");
                helper.assertTrue(alivePlain >= 2, "only the plain, unprotected chickens should ever be culled");
                helper.assertTrue(alivePlain == 2, "expected exactly one plain chicken culled to bring adults down to the threshold of 4");
            });
        });
    }

    @GameTest(template = "empty")
    public static void husbandryMilkingWithdrawsBucketsFromTheSiteChestWhenCargoIsEmpty(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {true, false, false, false}));

        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow().setItem(0, new ItemStack(Items.BUCKET, 4));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos cowPos = helper.absolutePos(new BlockPos(3, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Cow cow = EntityType.COW.create(helper.getLevel());
            helper.assertTrue(cow != null, "cow entity creation failed");
            cow.setPos(cowPos.getX() + 0.5, cowPos.getY(), cowPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(cow);

            CompanionHusbandryController.isActive(companion);
            CompanionHusbandryController.tick(companion);
            helper.assertTrue(
                    companion.getHusbandryState().isWithdrawing(), "with no bucket anywhere on the companion it should head to its home chest"
            );

            companion.setPos(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5);
            for (int tick = 0; tick < 20 && companion.getHusbandryState().isWithdrawing(); tick++) {
                CompanionHusbandryController.tick(companion);
            }
            helper.assertFalse(
                    companion.getHusbandryState().isWithdrawing(), "the withdraw trip should finish once the companion has arrived and withdrawn"
            );
            boolean gotBucket = false;
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                if (companion.getInventory().getItem(slot).is(Items.BUCKET)) {
                    gotBucket = true;
                }
            }
            helper.assertTrue(gotBucket, "a bucket should have been withdrawn from the chest into cargo");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryShearWithoutShearsSkipsWithoutAChestTrip(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, true, false, false}));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos sheepPos = helper.absolutePos(new BlockPos(2, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Sheep sheep = EntityType.SHEEP.create(helper.getLevel());
            helper.assertTrue(sheep != null, "sheep entity creation failed");
            sheep.setPos(sheepPos.getX() + 0.5, sheepPos.getY(), sheepPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(sheep);

            helper.assertFalse(
                    CompanionHusbandryController.isActive(companion), "with no shears anywhere the companion should never claim the pen for shearing"
            );
            helper.assertFalse(companion.getHusbandryState().isWithdrawing(), "shears are never fetched from the chest, unlike a bucket");
            helper.assertFalse(site.isClaimed(), "the site should remain unclaimed with nothing actionable");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryAnimalLeavingPenAreaMidApproachFailsSafely(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, true, false, false}));
        companion.getInventory().setItem(0, new ItemStack(Items.SHEARS));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos sheepPos = helper.absolutePos(new BlockPos(3, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Sheep sheep = EntityType.SHEEP.create(helper.getLevel());
            helper.assertTrue(sheep != null, "sheep entity creation failed");
            sheep.setPos(sheepPos.getX() + 0.5, sheepPos.getY(), sheepPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(sheep);

            helper.assertTrue(CompanionHusbandryController.isActive(companion), "expected the companion to target the sheep");
            helper.assertTrue(companion.getHusbandryState().targetEntityUuid() != null, "expected a real target to be set");

            BlockPos farPos = helper.absolutePos(new BlockPos(30, 2, 1));
            sheep.setPos(farPos.getX() + 0.5, farPos.getY(), farPos.getZ() + 0.5);

            CompanionHusbandryController.tick(companion);
            helper.assertTrue(
                    companion.getHusbandryState().targetEntityUuid() == null,
                    "a sheep that wandered outside the pen area mid-approach should be dropped as a target, not chased"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryKeepsClaimThroughACombatInterruption(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, true, false, false}));
        companion.getInventory().setItem(0, new ItemStack(Items.SHEARS));

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);
        BlockPos sheepPos = helper.absolutePos(new BlockPos(2, 2, 1));

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            site.setHusbandryWidth(16);
            site.setHusbandryLength(16);

            Sheep sheep = EntityType.SHEEP.create(helper.getLevel());
            helper.assertTrue(sheep != null, "sheep entity creation failed");
            sheep.setPos(sheepPos.getX() + 0.5, sheepPos.getY(), sheepPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(sheep);

            helper.assertTrue(CompanionHusbandryController.isActive(companion), "expected the companion to claim the pen");
            helper.assertTrue(site.isClaimedBy(companion), "expected the pen to be claimed");

            CompanionHusbandryController.onLoseControl(companion, ControlLossReason.INTERRUPTED);
            helper.assertTrue(
                    site.isClaimedBy(companion), "an interrupted companion should keep its claim on the pen, not release it, so it can resume the same pen"
            );
            helper.assertTrue(companion.getHusbandryState().activeSitePos() != null, "activeSitePos should survive an interruption");

            CompanionHusbandryController.onLoseControl(companion, ControlLossReason.YIELDED);
            helper.assertFalse(
                    site.isClaimed(), "a companion that yields the pen at a checkpoint must release it so another companion can take the same work"
            );
            helper.assertTrue(companion.getHusbandryState().activeSitePos() == null, "activeSitePos should be cleared on a yield");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void removingACompanionFromTheLevelReleasesItsClaimAndClosesItsOpenChest(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);

        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        helper.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());

        BlockPos markerPos = helper.absolutePos(new BlockPos(0, 2, 3));
        placeHusbandryMarker(helper, markerPos);

        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.HUSBANDRY);
            helper.getLevel().addFreshEntity(companion);

            site.forceClaim(companion);
            companion.getHusbandryState().setActiveSite(markerPos);
            ContainerAnimation.open(helper.getLevel(), chestPos);
            companion.getHusbandryState().chestVisit().open(chestPos, 0);
            helper.assertTrue(site.isClaimedBy(companion), "expected the pen to be claimed before removal");
            helper.assertTrue(ContainerAnimation.isHeldOpen(helper.getLevel(), chestPos), "expected the chest to be held open before removal");

            companion.discard();

            helper.assertFalse(
                    site.isClaimed(),
                    "a companion removed from the level loses its in-memory job state, so its site claim must be released instead of dangling for the claim timeout"
            );
            helper.assertFalse(
                    ContainerAnimation.isHeldOpen(helper.getLevel(), chestPos),
                    "a companion removed mid-visit must close its chest, or the lid stays open with a stale visitor count until server restart"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryServicesLongestWaitingRanchFirst(GameTestHelper helper) {
        for (int x = -1; x <= 11; x++) {
            for (int z = 0; z <= 3; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
            }
        }

        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkRadius(24);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, false, false, false, true}));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.WHEAT, 4));

        // Ranches stay 8 blocks apart (both animal groups within direct WORK_RANGE of the companion's
        // equidistant spot, so pathfinding can't confound the ready-order assertion), and pens are narrowed
        // to 6 wide instead of the usual 16 so a pen's ±3/+2 span can't bleed into the other ranch's animals.
        BlockPos markerAPos = helper.absolutePos(new BlockPos(0, 2, 3));
        BlockPos markerBPos = helper.absolutePos(new BlockPos(8, 2, 3));
        placeHusbandryMarker(helper, markerAPos);
        placeHusbandryMarker(helper, markerBPos);
        BlockPos midpointPos = helper.absolutePos(new BlockPos(5, 2, 1));

        helper.runAfterDelay(1, () -> {
            helper.assertTrue(
                    helper.getLevel().getBlockEntity(markerAPos) instanceof WorkSiteMarkerBlockEntity, "ranch A marker block entity missing"
            );
            helper.assertTrue(
                    helper.getLevel().getBlockEntity(markerBPos) instanceof WorkSiteMarkerBlockEntity, "ranch B marker block entity missing"
            );
            WorkSiteMarkerBlockEntity siteA = markerAt(helper, markerAPos);
            WorkSiteMarkerBlockEntity siteB = markerAt(helper, markerBPos);
            siteA.setCategory(WorkJob.HUSBANDRY);
            siteA.setHusbandryWidth(6);
            siteA.setHusbandryLength(16);
            siteB.setCategory(WorkJob.HUSBANDRY);
            siteB.setHusbandryWidth(6);
            siteB.setHusbandryLength(16);

            for (int i = 0; i < 2; i++) {
                Cow cow = EntityType.COW.create(helper.getLevel());
                helper.assertTrue(cow != null, "cow entity creation failed");
                BlockPos pos = helper.absolutePos(new BlockPos(1 + i, 2, 1));
                cow.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                helper.getLevel().addFreshEntity(cow);
            }
            for (int i = 0; i < 2; i++) {
                Cow cow = EntityType.COW.create(helper.getLevel());
                helper.assertTrue(cow != null, "cow entity creation failed");
                BlockPos pos = helper.absolutePos(new BlockPos(9 + i, 2, 1));
                cow.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                helper.getLevel().addFreshEntity(cow);
            }
            companion.setPos(midpointPos.getX() + 0.5, midpointPos.getY(), midpointPos.getZ() + 0.5);

            // Companion is positioned equidistant from both ranches so reachability can't tip the result either way;
            // ranch A is marked as having become ready first, ranch B second.
            siteB.markHusbandryReady(200L);
            siteA.markHusbandryReady(100L);

            helper.assertTrue(CompanionHusbandryController.isActive(companion), "expected the companion to claim a ranch");
            helper.assertValueEqual(
                    companion.getHusbandryState().activeSitePos(), markerAPos,
                    "expected the ranch that became ready first to be serviced before the one that became ready second"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void husbandryNeverAbandonsRealWorkForAnotherReadyRanch(GameTestHelper helper) {
        for (int x = -1; x <= 11; x++) {
            for (int z = 0; z <= 3; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState());
            }
        }

        CompanionEntity companion = setUpHomeHusbandryCompanion(helper);
        companion.setWorkRadius(24);
        companion.setWorkJobSettings(WorkJob.HUSBANDRY, new WorkJobSettings(0, new int[] {0}, new boolean[] {false, false, false, false, true}));
        companion.getInventory().setItem(CompanionEntity.HOTBAR_SIZE, new ItemStack(Items.WHEAT, 4));

        // Ranches stay 8 blocks apart, and pens are narrowed to 6 wide instead of the usual 16 so a pen's
        // ±3/+2 span can't bleed into the other ranch's animals - at the usual 16-wide pen, ranch B would
        // already "see" ranch A's cows through the overlap and go ready in the same tick, defeating the
        // "ranch B only becomes ready later" premise this test relies on.
        BlockPos markerAPos = helper.absolutePos(new BlockPos(0, 2, 3));
        BlockPos markerBPos = helper.absolutePos(new BlockPos(8, 2, 3));
        placeHusbandryMarker(helper, markerAPos);
        placeHusbandryMarker(helper, markerBPos);
        BlockPos cowAPos = helper.absolutePos(new BlockPos(1, 2, 1));

        helper.runAfterDelay(1, () -> {
            helper.assertTrue(
                    helper.getLevel().getBlockEntity(markerAPos) instanceof WorkSiteMarkerBlockEntity, "ranch A marker block entity missing"
            );
            helper.assertTrue(
                    helper.getLevel().getBlockEntity(markerBPos) instanceof WorkSiteMarkerBlockEntity, "ranch B marker block entity missing"
            );
            WorkSiteMarkerBlockEntity siteA = markerAt(helper, markerAPos);
            WorkSiteMarkerBlockEntity siteB = markerAt(helper, markerBPos);
            siteA.setCategory(WorkJob.HUSBANDRY);
            siteA.setHusbandryWidth(6);
            siteA.setHusbandryLength(16);
            siteB.setCategory(WorkJob.HUSBANDRY);
            siteB.setHusbandryWidth(6);
            siteB.setHusbandryLength(16);

            // Only ranch A has animals so far, so it claims unambiguously - avoids a tie with ranch B for who's "ready first".
            for (int i = 0; i < 2; i++) {
                Cow cow = EntityType.COW.create(helper.getLevel());
                helper.assertTrue(cow != null, "cow entity creation failed");
                BlockPos pos = helper.absolutePos(new BlockPos(1 + i, 2, 1));
                cow.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                helper.getLevel().addFreshEntity(cow);
            }
            companion.setPos(cowAPos.getX() + 0.5, cowAPos.getY(), cowAPos.getZ() + 1.5);

            helper.assertTrue(CompanionHusbandryController.isActive(companion), "expected the companion to claim ranch A");
            helper.assertValueEqual(companion.getHusbandryState().activeSitePos(), markerAPos, "expected ranch A to be claimed");

            // Ranch B only becomes ready now, with ranch A still mid-batch (its second cow still needs feeding).
            for (int i = 0; i < 2; i++) {
                Cow cow = EntityType.COW.create(helper.getLevel());
                helper.assertTrue(cow != null, "cow entity creation failed");
                BlockPos pos = helper.absolutePos(new BlockPos(9 + i, 2, 1));
                cow.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                helper.getLevel().addFreshEntity(cow);
            }

            CompanionHusbandryController.tick(companion);
            helper.assertValueEqual(
                    companion.getHusbandryState().activeSitePos(), markerAPos,
                    "ranch A still has a second cow waiting to be fed - the companion must not abandon it just because ranch B also has work"
            );
            helper.assertTrue(siteA.isClaimedBy(companion), "ranch A's claim should not have been released mid-batch");
            helper.succeed();
        });
    }

    private static final int WORKSHOP_PLACEMENT_TICK = 2;

    private static CompanionEntity setUpHomeCrafter(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.CRAFTING, true);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        return companion;
    }

    private static void placeWorkshop(GameTestHelper helper, BlockPos markerPos, BlockPos tablePos) {
        placeFieldMarker(helper, markerPos);
        helper.getLevel().setBlockAndUpdate(tablePos, Blocks.CRAFTING_TABLE.defaultBlockState());
    }

    private static WorkSiteMarkerBlockEntity workshopAt(GameTestHelper helper, BlockPos markerPos, BlockPos chestPos, BlockPos tablePos) {
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(WorkJob.CRAFTING);
        if (!helper.getLevel().getBlockState(chestPos).is(Blocks.CHEST) || !helper.getLevel().getBlockState(tablePos).is(Blocks.CRAFTING_TABLE)) {
            throw new GameTestAssertException("the workshop's chest or crafting table is gone; a neighboring test's structure overwrote it");
        }
        return site;
    }

    private static void layStoneFloor(GameTestHelper helper, int fromX, int fromZ, int toX, int toZ) {
        fillWith(helper, helper.absolutePos(new BlockPos(fromX, 1, fromZ)), helper.absolutePos(new BlockPos(toX, 1, toZ)), Blocks.STONE.defaultBlockState());
    }

    private static CraftingBill bill(Item item, CraftingBill.Mode mode, int count) {
        return new CraftingBill(BuiltInRegistries.ITEM.getKey(item), mode, count);
    }

    private static int runCraftingUntilIdle(CompanionEntity companion, BlockPos chestPos, BlockPos tablePos, int maxTicks) {
        CompanionCraftingState state = companion.getCraftingState();
        for (int ticks = 0; ticks < maxTicks; ticks++) {
            switch (state.phase()) {
                case IDLE -> {
                    return ticks;
                }
                case SUPPLY, DELIVER -> {
                    BlockPos stop = state.chestVisit().currentTarget();
                    BlockPos at = stop != null ? stop : chestPos;
                    companion.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
                }
                case APPROACH, CRAFT -> companion.setPos(tablePos.getX() + 1.5, tablePos.getY(), tablePos.getZ() + 0.5);
            }
            CompanionCraftingController.tick(companion);
        }
        return maxTicks;
    }

    @GameTest(template = "empty")
    public static void craftingBillsLiveOnTheWorkshopMarkerAndRoundTrip(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, pos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, pos);
            site.setCategory(WorkJob.CRAFTING);
            site.setCraftingBills(List.of(
                    bill(Items.STICK, CraftingBill.Mode.TIMES, 5000),
                    bill(Items.CHEST, CraftingBill.Mode.UNTIL_HAVE, 0)
            ));
            List<CraftingBill> bills = site.craftingBills();
            helper.assertValueEqual(bills.size(), 2, "both bills should be stored");
            helper.assertValueEqual(bills.get(0).count(), CraftingBill.MAX_COUNT, "an oversized count should clamp to the maximum");
            helper.assertValueEqual(bills.get(1).count(), CraftingBill.MIN_COUNT, "a zero count should clamp to the minimum");
            helper.assertValueEqual(bills.get(1).mode(), CraftingBill.Mode.UNTIL_HAVE, "the repeat mode should survive the marker's string codec");

            CompoundTag saved = site.saveWithoutMetadata(helper.getLevel().registryAccess());
            WorkSiteMarkerBlockEntity reloaded = new WorkSiteMarkerBlockEntity(pos, site.getBlockState());
            reloaded.loadCustomOnly(saved, helper.getLevel().registryAccess());
            helper.assertValueEqual(reloaded.craftingBills(), bills, "bills did not survive the marker's save and load");

            List<CraftingBill> tooMany = new ArrayList<>();
            for (int i = 0; i <= CraftingBill.MAX_BILLS; i++) {
                tooMany.add(bill(Items.STICK, CraftingBill.Mode.TIMES, i + 1));
            }
            site.setCraftingBills(tooMany);
            helper.assertValueEqual(site.craftingBills().size(), CraftingBill.MAX_BILLS, "a marker holds at most the bill cap");
            helper.assertValueEqual(CraftingBill.decodeList("garbage;minecraft:stick|TIMES|3").size(), 1, "a malformed entry should be skipped, not fail the whole list");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void craftingRecipeIndexOnlyListsFixedResultRecipes(GameTestHelper helper) {
        CraftingRecipes recipes = CraftingRecipes.of(helper.getLevel());
        helper.assertTrue(recipes.isCraftable(Items.STICK), "sticks have an ordinary crafting-table recipe");
        helper.assertTrue(recipes.isCraftable(Items.CAKE), "cake has an ordinary shaped recipe");
        helper.assertFalse(recipes.isCraftable(Items.TIPPED_ARROW), "tipped arrows only have a special recipe with no fixed result");
        helper.assertFalse(recipes.isCraftable(Items.SUSPICIOUS_STEW), "suspicious stew only has a special recipe");
        helper.assertFalse(recipes.isCraftable(Items.ELYTRA), "elytra are not craftable at all");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void craftingRecipeIndexIsCachedPerRecipeManagerUntilInvalidated(GameTestHelper helper) {
        CraftingRecipes first = CraftingRecipes.of(helper.getLevel());
        helper.assertTrue(first == CraftingRecipes.of(helper.getLevel()), "the index is built once per recipe manager, not per arbitration pass");
        CraftingRecipes.invalidate(helper.getLevel().getRecipeManager());
        CraftingRecipes rebuilt = CraftingRecipes.of(helper.getLevel());
        helper.assertFalse(first == rebuilt, "invalidating drops the cached index so a reload is picked up");
        helper.assertTrue(rebuilt.isCraftable(Items.STICK), "the rebuilt index is complete");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void craftPlannerUsesAnyPlankForSticksAndCapsByMaterials(GameTestHelper helper) {
        CraftingRecipes recipes = CraftingRecipes.of(helper.getLevel());
        var registries = helper.getLevel().registryAccess();

        CraftPlanner.Plan plan = CraftPlanner.plan(recipes, registries, Items.STICK, Map.of(Items.BIRCH_PLANKS, 5), 100, 16).orElseThrow();
        helper.assertValueEqual(plan.resultCount(), 4, "one stick craft yields four sticks");
        helper.assertValueEqual(plan.perCraft().get(Items.BIRCH_PLANKS), 2, "sticks take two planks per craft, satisfied by the planks tag");
        helper.assertValueEqual(plan.crafts(), 2, "five planks allow two crafts, whatever the bill wants");

        helper.assertValueEqual(
                CraftPlanner.plan(recipes, registries, Items.STICK, Map.of(Items.OAK_PLANKS, 64), 4, 16).orElseThrow().crafts(), 1,
                "wanting four sticks needs exactly one craft"
        );
        helper.assertTrue(
                CraftPlanner.plan(recipes, registries, Items.STICK, Map.of(Items.COBBLESTONE, 64), 4, 16).isEmpty(),
                "cobblestone cannot satisfy any stick recipe"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void craftingWorkshopIsOnlyClaimedWithATableAndAWorkableBill(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos tablePos = helper.absolutePos(new BlockPos(4, 2, 3));
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeChest(helper, chestPos).setItem(0, new ItemStack(Items.OAK_PLANKS, 8));
            placeFieldMarker(helper, markerPos);
            markerAt(helper, markerPos).setCraftingBills(List.of(bill(Items.STICK, CraftingBill.Mode.TIMES, 4)));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.CRAFTING);
            helper.assertTrue(helper.getLevel().getBlockState(chestPos).is(Blocks.CHEST), "the chest is gone; a neighboring test's structure overwrote it");

            helper.assertFalse(CompanionCraftingController.isActive(companion), "a workshop with no crafting table must not be worked");
            helper.assertFalse(site.isClaimed(), "a workshop with no crafting table must not be claimed");

            helper.getLevel().setBlockAndUpdate(tablePos, Blocks.CRAFTING_TABLE.defaultBlockState());
            helper.assertTrue(CompanionCraftingController.isActive(companion), "with a table, planks in the chest, and a stick bill there is work");
            helper.assertTrue(site.isClaimedBy(companion), "the workshop should be claimed once a batch is planned");
            helper.assertValueEqual(
                    companion.getCraftingState().phase(), CompanionCraftingState.Phase.SUPPLY, "with empty cargo the batch should start with a supply trip"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void craftingCraftsAOneTimeBillAndDeliversToTheChest(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos tablePos = helper.absolutePos(new BlockPos(4, 2, 3));
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeChest(helper, chestPos).setItem(0, new ItemStack(Items.OAK_PLANKS, 4));
            placeWorkshop(helper, markerPos, tablePos);
            markerAt(helper, markerPos).setCraftingBills(List.of(bill(Items.STICK, CraftingBill.Mode.TIMES, 8)));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity site = workshopAt(helper, markerPos, chestPos, tablePos);
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();

            helper.assertTrue(CompanionCraftingController.isActive(companion), "expected the crafter to plan a stick batch");
            int ticks = runCraftingUntilIdle(companion, chestPos, tablePos, 300);
            helper.assertTrue(ticks < 300, "the batch should finish: supply trip, two crafts, and a delivery trip");

            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.STICK), 8, "eight sticks should have been delivered to the chest");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.OAK_PLANKS), 0, "all four planks should have been used");
            helper.assertFalse(AssignedStorage.hasInCargo(companion, Items.STICK), "the sticks should not be left in cargo");
            helper.assertTrue(site.craftingBills().isEmpty(), "a one-time bill removes itself from the marker once its count is met");
            helper.assertTrue(companion.consumeWorkCheckpoint(), "finishing a batch must mark a work checkpoint");
            helper.assertFalse(CompanionCraftingController.isActive(companion), "with no bills left there is no work");
            helper.assertFalse(site.isClaimed(), "the workshop should be released once nothing is left to craft");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void craftingUntilYouHaveStopsOnceStockMeetsTheTarget(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos tablePos = helper.absolutePos(new BlockPos(4, 2, 3));
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            Container chest = placeChest(helper, chestPos);
            chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 8));
            chest.setItem(1, new ItemStack(Items.STICK, 4));
            placeWorkshop(helper, markerPos, tablePos);
            markerAt(helper, markerPos).setCraftingBills(List.of(bill(Items.STICK, CraftingBill.Mode.UNTIL_HAVE, 4)));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity site = workshopAt(helper, markerPos, chestPos, tablePos);
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();

            helper.assertFalse(CompanionCraftingController.isActive(companion), "stock already meets the target, so there is nothing to craft");
            helper.assertFalse(site.isClaimed(), "no batch means no claim");

            chest.setItem(1, ItemStack.EMPTY);
            helper.assertTrue(CompanionCraftingController.isActive(companion), "with the sticks gone the bill needs four more");
            int ticks = runCraftingUntilIdle(companion, chestPos, tablePos, 300);
            helper.assertTrue(ticks < 300, "the batch should finish");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.STICK), 4, "exactly one craft of four sticks restores the target");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.OAK_PLANKS), 6, "one craft uses two planks");
            helper.assertValueEqual(site.craftingBills().size(), 1, "an until-you-have bill stays on the marker");
            helper.assertFalse(CompanionCraftingController.isActive(companion), "the target is met again, so no further work");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void craftingWithNoMaterialsSetsTheBillAsideAndReportsNoWork(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos tablePos = helper.absolutePos(new BlockPos(4, 2, 3));
        ResourceLocation stick = BuiltInRegistries.ITEM.getKey(Items.STICK);
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeChest(helper, chestPos);
            placeWorkshop(helper, markerPos, tablePos);
            markerAt(helper, markerPos).setCraftingBills(List.of(new CraftingBill(stick, CraftingBill.Mode.TIMES, 4)));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity site = workshopAt(helper, markerPos, chestPos, tablePos);
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
            long now = helper.getLevel().getGameTime();

            helper.assertFalse(CompanionCraftingController.isActive(companion), "with no materials anywhere the job must report no work so other jobs can run");
            helper.assertTrue(companion.getCraftingState().isBillBlocked(stick, now), "the unfulfillable bill should be set aside on a cooldown");
            helper.assertFalse(site.isClaimed(), "no batch means no claim");

            chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 8));
            helper.assertFalse(CompanionCraftingController.isActive(companion), "a bill on cooldown is not re-planned until the cooldown elapses");
            CompanionCraftingController.debugReset(companion);
            helper.assertTrue(CompanionCraftingController.isActive(companion), "once the cooldown clears and materials exist, the bill is planned");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void craftingReturnsContainerItemsFromAShapedRecipe(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos tablePos = helper.absolutePos(new BlockPos(4, 2, 3));
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            Container chest = placeChest(helper, chestPos);
            chest.setItem(0, new ItemStack(Items.MILK_BUCKET));
            chest.setItem(1, new ItemStack(Items.MILK_BUCKET));
            chest.setItem(2, new ItemStack(Items.MILK_BUCKET));
            chest.setItem(3, new ItemStack(Items.SUGAR, 2));
            chest.setItem(4, new ItemStack(Items.EGG));
            chest.setItem(5, new ItemStack(Items.WHEAT, 3));
            placeWorkshop(helper, markerPos, tablePos);
            markerAt(helper, markerPos).setCraftingBills(List.of(bill(Items.CAKE, CraftingBill.Mode.TIMES, 1)));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            workshopAt(helper, markerPos, chestPos, tablePos);
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();

            helper.assertTrue(CompanionCraftingController.isActive(companion), "expected the crafter to plan a cake");
            int ticks = runCraftingUntilIdle(companion, chestPos, tablePos, 300);
            helper.assertTrue(ticks < 300, "the cake batch should finish");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.CAKE), 1, "one cake should be delivered");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.BUCKET), 3, "the three milk buckets should come back as empty buckets");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.MILK_BUCKET), 0, "the milk should be consumed");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.SUGAR), 0, "both sugar should be consumed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void craftingYieldReleasesTheWorkshopButAnInterruptionKeepsIt(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(0, 2, 1));
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos tablePos = helper.absolutePos(new BlockPos(4, 2, 3));
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeChest(helper, chestPos).setItem(0, new ItemStack(Items.OAK_PLANKS, 8));
            placeWorkshop(helper, markerPos, tablePos);
            markerAt(helper, markerPos).setCraftingBills(List.of(bill(Items.STICK, CraftingBill.Mode.TIMES, 4)));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity site = workshopAt(helper, markerPos, chestPos, tablePos);

            helper.assertTrue(CompanionCraftingController.isActive(companion), "expected a batch");
            helper.assertTrue(site.isClaimedBy(companion), "expected the workshop to be claimed");

            CompanionCraftingController.onLoseControl(companion, ControlLossReason.INTERRUPTED);
            helper.assertTrue(site.isClaimedBy(companion), "a combat interruption keeps the workshop claim");
            helper.assertTrue(companion.getCraftingState().phase() != CompanionCraftingState.Phase.IDLE, "an interruption keeps the batch to resume");

            CompanionCraftingController.onLoseControl(companion, ControlLossReason.YIELDED);
            helper.assertFalse(site.isClaimed(), "yielding at a checkpoint must release the workshop for another crafter");
            helper.assertValueEqual(companion.getCraftingState().phase(), CompanionCraftingState.Phase.IDLE, "a yield drops the batch");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void craftingSkipsANearerWorkshopWithoutBillsForAFartherOneWithWork(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos nearMarker = helper.absolutePos(new BlockPos(2, 2, 3));
        BlockPos nearTable = helper.absolutePos(new BlockPos(2, 2, 4));
        BlockPos farMarker = helper.absolutePos(new BlockPos(6, 2, 3));
        BlockPos farTable = helper.absolutePos(new BlockPos(7, 2, 3));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeChest(helper, chestPos).setItem(0, new ItemStack(Items.OAK_PLANKS, 8));
            placeWorkshop(helper, nearMarker, nearTable);
            placeWorkshop(helper, farMarker, farTable);
            markerAt(helper, farMarker).setCraftingBills(List.of(bill(Items.STICK, CraftingBill.Mode.TIMES, 4)));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity near = workshopAt(helper, nearMarker, chestPos, nearTable);
            WorkSiteMarkerBlockEntity far = workshopAt(helper, farMarker, chestPos, farTable);

            helper.assertTrue(CompanionCraftingController.isActive(companion), "the farther workshop has a workable bill");
            helper.assertFalse(near.isClaimed(), "a workshop with no bills must be skipped even though it is nearer and has a table");
            helper.assertTrue(far.isClaimedBy(companion), "the workshop with the bill should be claimed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void chestTripWaitsBesideTheChestInsteadOfOnTopOfIt(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos chestPos = helper.absolutePos(new BlockPos(2, 2, 2));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            layStoneFloor(helper, 0, 0, 5, 5);
            placeChest(helper, chestPos);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(chestPos).is(Blocks.CHEST), "the chest is gone; a neighboring test's structure overwrote it");
            ChestVisit visit = new ChestVisit();
            visit.beginRoute(List.of(chestPos));

            companion.setPos(chestPos.getX() + 0.5, chestPos.getY() + 0.875, chestPos.getZ() + 0.5);
            companion.setOnGround(true);
            helper.assertTrue(StandingSpots.isStandingOnStation(companion), "feet resting on the chest lid count as standing on it");
            helper.assertFalse(ChestTripController.tick(companion, 1, 600, visit, chest -> {}), "the trip is not over while the companion is still on the lid");
            helper.assertFalse(visit.isOpen(), "the chest must not be opened from on top of it");
            BlockPos target = companion.getNavigation().getTargetPos();
            helper.assertTrue(
                    target != null && target.getY() == chestPos.getY() && target.distManhattan(chestPos) == 1,
                    "the companion should be sent to the ground beside the chest, got " + target
            );

            companion.setPos(chestPos.getX() + 2.5, chestPos.getY(), chestPos.getZ() + 0.5);
            companion.setOnGround(true);
            helper.assertFalse(ChestTripController.tick(companion, 2, 600, visit, chest -> {}), "two blocks away is not arrived either");
            helper.assertFalse(visit.isOpen(), "the chest must not be opened from two blocks away");

            companion.setPos(chestPos.getX() + 1.5, chestPos.getY(), chestPos.getZ() + 0.5);
            helper.assertFalse(StandingSpots.isStandingOnStation(companion), "standing on the floor beside the chest is not standing on it");
            helper.assertFalse(ChestTripController.tick(companion, 3, 600, visit, chest -> {}), "arrival opens the lid and holds it, so the trip is not over yet");
            helper.assertTrue(visit.isOpen(), "the chest should open once the companion stands beside it");
            ChestTripController.abandon(companion, visit);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void standingSpotsPreferGroundLevelBesideAStationAndNeverAnotherStation(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos table = helper.absolutePos(new BlockPos(3, 2, 3));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            var level = helper.getLevel();
            layStoneFloor(helper, 0, 0, 7, 7);
            level.setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
            level.setBlockAndUpdate(table.east(), Blocks.FURNACE.defaultBlockState());
            level.setBlockAndUpdate(table.west(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(table.south(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(table.south().above(), Blocks.STONE.defaultBlockState());
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            var level = helper.getLevel();
            companion.setPos(table.getX() + 0.5, table.getY(), table.getZ() + 3.5);
            helper.assertValueEqual(
                    StandingSpots.findBeside(companion, table).orElseThrow(), table.north(),
                    "open ground north of the table beats the stone step to the west, the furnace to the east, and the walled south"
            );

            level.setBlockAndUpdate(table.north(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(table.north().above(), Blocks.STONE.defaultBlockState());
            helper.assertValueEqual(
                    StandingSpots.findBeside(companion, table).orElseThrow(), table.west().above(),
                    "with every level side blocked, a plain block beside the table is the next best spot, never the furnace top"
            );

            level.setBlockAndUpdate(table.west().above(), Blocks.STONE.defaultBlockState());
            BlockPos diagonal = StandingSpots.findBeside(companion, table).orElseThrow();
            helper.assertTrue(
                    diagonal.getY() == table.getY() && Math.abs(diagonal.getX() - table.getX()) == 1 && Math.abs(diagonal.getZ() - table.getZ()) == 1,
                    "only the diagonal ground spots are left, got " + diagonal
            );

            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    level.setBlockAndUpdate(table.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(table.offset(dx, 1, dz), Blocks.STONE.defaultBlockState());
                }
            }
            helper.assertTrue(StandingSpots.findBeside(companion, table).isEmpty(), "a fully enclosed table has no spot beside it");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void craftingWaitsBesideTheTableInsteadOfOnTopOfIt(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos tablePos = helper.absolutePos(new BlockPos(4, 2, 3));
        AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.OAK_PLANKS, 4));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            layStoneFloor(helper, 0, 0, 7, 6);
            placeWorkshop(helper, markerPos, tablePos);
            markerAt(helper, markerPos).setCraftingBills(List.of(bill(Items.STICK, CraftingBill.Mode.TIMES, 4)));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            markerAt(helper, markerPos).setCategory(WorkJob.CRAFTING);
            helper.assertTrue(helper.getLevel().getBlockState(tablePos).is(Blocks.CRAFTING_TABLE), "the table is gone; a neighboring test's structure overwrote it");
            helper.assertTrue(CompanionCraftingController.isActive(companion), "planks already in cargo and no chest means the batch starts by walking to the table");
            helper.assertValueEqual(companion.getCraftingState().phase(), CompanionCraftingState.Phase.APPROACH, "no chest means no supply trip");

            companion.setPos(tablePos.getX() + 0.5, tablePos.getY() + 1.0, tablePos.getZ() + 0.5);
            companion.setOnGround(true);
            CompanionCraftingController.tick(companion);
            helper.assertValueEqual(companion.getCraftingState().phase(), CompanionCraftingState.Phase.APPROACH, "standing on the table is not arriving at it");
            BlockPos target = companion.getNavigation().getTargetPos();
            helper.assertTrue(
                    target != null && target.getY() == tablePos.getY() && target.distManhattan(tablePos) == 1,
                    "the companion should be sent to the ground beside the table, got " + target
            );

            companion.setPos(tablePos.getX() + 1.5, tablePos.getY(), tablePos.getZ() + 0.5);
            CompanionCraftingController.tick(companion);
            helper.assertValueEqual(companion.getCraftingState().phase(), CompanionCraftingState.Phase.CRAFT, "standing beside the table starts crafting");
            helper.succeed();
        });
    }

    private static UUID ownerOf(CompanionEntity companion) {
        if (companion.getOwnerUUID() == null) {
            companion.setOwnerUUID(UUID.randomUUID());
        }
        return companion.getOwnerUUID();
    }

    private static WorkSiteMarkerBlockEntity placeStorehouse(GameTestHelper helper, CompanionEntity owner, BlockPos markerPos, int width, int length, int height) {
        placeFieldMarker(helper, markerPos);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setPlacedBy(ownerOf(owner));
        site.setKind(WorkSiteKind.STOREHOUSE);
        site.setStorehouseWidth(width);
        site.setStorehouseLength(length);
        site.setStorehouseHeight(height);
        return site;
    }

    private static Container placeChest(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return AssignedStorage.resolveContainerAt(helper.getLevel(), pos).orElseThrow();
    }

    private static boolean runDepositTrip(CompanionEntity companion, ChestVisit visit, BlockPos fallback, int maxTicks) {
        for (int tick = 1; tick <= maxTicks; tick++) {
            BlockPos stop = visit.currentTarget();
            BlockPos at = stop != null ? stop : fallback;
            companion.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            if (CompanionBreakController.tickDepositTrip(companion, tick, visit)) {
                return true;
            }
        }
        return false;
    }

    private static boolean runSupplyTrip(CompanionEntity companion, ChestVisit visit, Item item, BlockPos fallback, int maxTicks) {
        for (int tick = 1; tick <= maxTicks; tick++) {
            BlockPos stop = visit.currentTarget();
            BlockPos at = stop != null ? stop : fallback;
            companion.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            if (CargoSupplyController.tick(companion, tick, item, visit)) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty")
    public static void storehouseFootprintCountsEachContainerOnceAndRescansOnASchedule(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos singleChest = helper.absolutePos(new BlockPos(5, 2, 4));
        BlockPos doubleLeft = helper.absolutePos(new BlockPos(3, 2, 5));
        BlockPos doubleRight = helper.absolutePos(new BlockPos(4, 2, 5));
        BlockPos barrel = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos furnace = helper.absolutePos(new BlockPos(5, 2, 3));
        BlockPos farChest = helper.absolutePos(new BlockPos(9, 2, 4));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            var level = helper.getLevel();
            placeStorehouse(helper, createCompanion(helper), markerPos, 5, 5, 3);
            level.setBlockAndUpdate(singleChest, Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(doubleLeft, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
            level.setBlockAndUpdate(doubleRight, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
            level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(furnace, Blocks.FURNACE.defaultBlockState());
            level.setBlockAndUpdate(farChest, Blocks.CHEST.defaultBlockState());
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            helper.assertTrue(site.isStorehouse(), "the marker should have become a storehouse");
            List<BlockPos> containers = StorehouseGeometry.containerPositions(helper.getLevel(), site);
            helper.assertTrue(containers.contains(singleChest), "the single chest belongs to the storehouse");
            helper.assertTrue(containers.contains(doubleLeft), "a double chest is listed once, by its left half");
            helper.assertFalse(containers.contains(doubleRight), "the right half of a double chest must not be listed a second time");
            helper.assertTrue(containers.contains(barrel), "barrels are storage");
            helper.assertFalse(containers.contains(furnace), "a furnace is not storage");
            helper.assertFalse(containers.contains(farChest), "a chest outside the footprint is not part of the storehouse");
            helper.assertValueEqual(containers.size(), 3, "exactly the single chest, the double chest, and the barrel");

            int cached = site.storehouseContainerPositions(helper.getLevel(), 1000L).size();
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(3, 2, 3)), Blocks.CHEST.defaultBlockState());
            helper.assertValueEqual(site.storehouseContainerPositions(helper.getLevel(), 1050L).size(), cached, "the container list is cached between rescans");
            helper.assertValueEqual(site.storehouseContainerPositions(helper.getLevel(), 1100L).size(), cached + 1, "a rescan picks up the new chest");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void storageNetworkListsStorehouseContainersNearestFirstAndRoutesToThem(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos nearMarker = helper.absolutePos(new BlockPos(5, 2, 5));
        BlockPos nearChest = helper.absolutePos(new BlockPos(6, 2, 5));
        BlockPos farMarker = helper.absolutePos(new BlockPos(9, 2, 7));
        BlockPos farChest = helper.absolutePos(new BlockPos(10, 2, 7));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeStorehouse(helper, companion, nearMarker, 5, 5, 3);
            placeChest(helper, nearChest);
            placeStorehouse(helper, companion, farMarker, 3, 3, 3);
            placeChest(helper, farChest).setItem(0, new ItemStack(Items.OAK_PLANKS, 8));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            List<StorageNetwork.Source> sources = StorageNetwork.sources(companion, helper.getLevel());
            helper.assertValueEqual(sources.size(), 2, "one chest per storehouse");
            helper.assertValueEqual(sources.get(0).pos(), nearChest, "the nearer storehouse's chest comes first");
            helper.assertValueEqual(sources.get(1).pos(), farChest, "then the farther storehouse's chest");

            helper.assertValueEqual(
                    StorageNetwork.findSourceWithItem(companion, helper.getLevel(), Items.OAK_PLANKS).orElseThrow().pos(), farChest,
                    "planks only exist in the far storehouse"
            );
            AssignedStorage.resolveContainerAt(helper.getLevel(), nearChest).orElseThrow().setItem(0, new ItemStack(Items.OAK_PLANKS, 2));
            helper.assertValueEqual(
                    StorageNetwork.findSourceWithItem(companion, helper.getLevel(), Items.OAK_PLANKS).orElseThrow().pos(), nearChest,
                    "once the nearer storehouse has planks it is preferred"
            );
            ChestVisit visit = new ChestVisit();
            helper.assertTrue(StorageNetwork.beginWithdrawRoute(companion, helper.getLevel(), visit, Items.OAK_PLANKS), "a route should be planned");
            helper.assertValueEqual(visit.currentTarget(), nearChest, "the route goes to the nearer storehouse first");
            helper.assertFalse(StorageNetwork.beginWithdrawRoute(companion, helper.getLevel(), visit, Items.DIAMOND), "no source has diamonds");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void craftingPullsFromTheStorehouseAndDeliversThere(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos tablePos = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos storeMarker = helper.absolutePos(new BlockPos(7, 2, 6));
        BlockPos storeChest = helper.absolutePos(new BlockPos(8, 2, 6));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeWorkshop(helper, markerPos, tablePos);
            markerAt(helper, markerPos).setCraftingBills(List.of(bill(Items.STICK, CraftingBill.Mode.TIMES, 8)));
            placeStorehouse(helper, companion, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest).setItem(0, new ItemStack(Items.OAK_PLANKS, 4));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity site = workshopAt(helper, markerPos, storeChest, tablePos);
            helper.assertTrue(helper.getLevel().getBlockState(storeChest).is(Blocks.CHEST), "the storehouse chest is gone; a neighboring test's structure overwrote it");
            Container store = AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow();

            helper.assertTrue(CompanionCraftingController.isActive(companion), "planks in the storehouse are enough to plan the batch");
            helper.assertValueEqual(companion.getCraftingState().phase(), CompanionCraftingState.Phase.SUPPLY, "the batch starts with a supply trip");
            helper.assertValueEqual(companion.getCraftingState().chestVisit().currentTarget(), storeChest, "the supply route goes straight to the storehouse chest");
            int ticks = runCraftingUntilIdle(companion, storeChest, tablePos, 300);
            helper.assertTrue(ticks < 300, "the batch should finish");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.STICK), 8, "with no chest beside the Workshop the sticks are delivered to the storehouse, which receives deposits");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.OAK_PLANKS), 0, "the storehouse planks were used");
            helper.assertTrue(site.craftingBills().isEmpty(), "the one-time bill is done");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void craftingSupplyVisitsTwoChestsForTwoIngredients(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos siteChest = helper.absolutePos(new BlockPos(3, 2, 5));
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos tablePos = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos storeMarker = helper.absolutePos(new BlockPos(7, 2, 6));
        BlockPos storeChest = helper.absolutePos(new BlockPos(8, 2, 6));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeChest(helper, siteChest).setItem(0, new ItemStack(Items.STICK, 2));
            placeWorkshop(helper, markerPos, tablePos);
            markerAt(helper, markerPos).setCraftingBills(List.of(bill(Items.TORCH, CraftingBill.Mode.TIMES, 8)));
            placeStorehouse(helper, companion, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest).setItem(0, new ItemStack(Items.COAL, 2));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            workshopAt(helper, markerPos, siteChest, tablePos);
            helper.assertTrue(helper.getLevel().getBlockState(storeChest).is(Blocks.CHEST), "the storehouse chest is gone; a neighboring test's structure overwrote it");
            Container site = AssignedStorage.resolveContainerAt(helper.getLevel(), siteChest).orElseThrow();
            Container store = AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow();

            helper.assertTrue(CompanionCraftingController.isActive(companion), "sticks beside the Workshop plus coal in the storehouse make torches");
            helper.assertValueEqual(companion.getCraftingState().chestVisit().currentTarget(), siteChest, "the route starts at the Workshop's own chest for the sticks");
            int ticks = runCraftingUntilIdle(companion, siteChest, tablePos, 300);
            helper.assertTrue(ticks < 300, "the batch should finish after both stops");
            helper.assertValueEqual(AssignedStorage.countItem(site, Items.TORCH), 8, "two crafts of four torches, delivered beside the Workshop");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.COAL), 0, "the coal was used");
            helper.assertValueEqual(AssignedStorage.countItem(site, Items.STICK), 0, "the sticks were used");
            helper.succeed();
        });
    }

    private static final FurnaceWorkController COOK = new FurnaceWorkController(FurnaceWorkProfile.COOKING);
    private static final FurnaceWorkController SMELTER = new FurnaceWorkController(FurnaceWorkProfile.SMELTING);

    private static CompanionEntity setUpHomeFurnaceWorker(GameTestHelper helper, WorkJob job) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(job, true);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        return companion;
    }

    private static WorkSiteMarkerBlockEntity furnaceSiteAt(GameTestHelper helper, BlockPos markerPos, WorkJob job) {
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setCategory(job);
        return site;
    }

    private static void driveFurnaceWorkerOneTick(FurnaceWorkController controller, CompanionEntity companion, BlockPos chestPos, BlockPos stationPos) {
        FurnaceWorkState state = controller.state(companion);
        switch (state.phase()) {
            case IDLE -> {
            }
            case SUPPLY, DELIVER -> {
                BlockPos stop = state.chestVisit().currentTarget();
                BlockPos at = stop != null ? stop : chestPos;
                companion.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            }
            case APPROACH, TEND -> companion.setPos(stationPos.getX() + 1.5, stationPos.getY(), stationPos.getZ() + 0.5);
        }
        controller.tick(companion);
    }

    @GameTest(template = "empty")
    public static void furnaceRecipeIndexesSplitFoodFromEverythingElse(GameTestHelper helper) {
        FurnaceRecipeIndex cooking = FurnaceRecipeIndex.of(helper.getLevel(), FurnaceWorkProfile.COOKING);
        helper.assertTrue(cooking.isProducible(Items.COOKED_BEEF), "cooked beef comes from smelting and smoking");
        helper.assertTrue(cooking.isProducible(Items.BAKED_POTATO), "baked potato is cookable");
        helper.assertTrue(cooking.isProducible(Items.DRIED_KELP), "dried kelp is cookable food");
        helper.assertFalse(cooking.isProducible(Items.IRON_INGOT), "smelting iron is not cooking");
        helper.assertFalse(cooking.isProducible(Items.CHARCOAL), "charcoal is fuel, not food");
        helper.assertFalse(cooking.recipesFor(Items.COOKED_BEEF, RecipeType.SMOKING).isEmpty(), "a smoker can make cooked beef");
        helper.assertFalse(cooking.recipesFor(Items.COOKED_BEEF, RecipeType.SMELTING).isEmpty(), "a furnace can make cooked beef");
        helper.assertTrue(cooking.recipesFor(Items.COOKED_BEEF, RecipeType.CAMPFIRE_COOKING).isEmpty(), "campfires are not indexed in this slice");

        FurnaceRecipeIndex smelting = FurnaceRecipeIndex.of(helper.getLevel(), FurnaceWorkProfile.SMELTING);
        helper.assertTrue(smelting.isProducible(Items.IRON_INGOT), "iron ingots are smelted");
        helper.assertTrue(smelting.isProducible(Items.GLASS), "glass is smelted");
        helper.assertTrue(smelting.isProducible(Items.CHARCOAL), "charcoal is smelted from logs");
        helper.assertTrue(smelting.isProducible(Items.STONE), "stone is smelted from cobblestone");
        helper.assertFalse(smelting.isProducible(Items.COOKED_BEEF), "food belongs to the kitchen");
        helper.assertFalse(smelting.isProducible(Items.BAKED_POTATO), "baked potato belongs to the kitchen");
        helper.assertFalse(smelting.recipesFor(Items.IRON_INGOT, RecipeType.BLASTING).isEmpty(), "a blast furnace makes iron ingots");
        helper.assertFalse(smelting.recipesFor(Items.IRON_INGOT, RecipeType.SMELTING).isEmpty(), "a furnace makes iron ingots too");
        helper.assertTrue(smelting.recipesFor(Items.GLASS, RecipeType.BLASTING).isEmpty(), "a blast furnace never makes glass");
        helper.assertFalse(smelting.recipesFor(Items.GLASS, RecipeType.SMELTING).isEmpty(), "glass needs the plain furnace");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void furnaceSitesFindTheirOwnStationsAndPreferTheFastOne(GameTestHelper helper) {
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos furnacePos = helper.absolutePos(new BlockPos(5, 2, 3));
        BlockPos smokerPos = helper.absolutePos(new BlockPos(3, 2, 5));
        BlockPos tablePos = helper.absolutePos(new BlockPos(1, 2, 3));
        BlockPos blastPos = helper.absolutePos(new BlockPos(3, 2, 1));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, markerPos);
            helper.getLevel().setBlockAndUpdate(furnacePos, Blocks.FURNACE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(smokerPos, Blocks.SMOKER.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(tablePos, Blocks.CRAFTING_TABLE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(blastPos, Blocks.BLAST_FURNACE.defaultBlockState());
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity site = furnaceSiteAt(helper, markerPos, WorkJob.COOKING);
            FurnaceWorkProfile cooking = FurnaceWorkProfile.COOKING;
            FurnaceSiteGeometry.Stations kitchen = FurnaceSiteGeometry.findStations(helper.getLevel(), site, cooking.stations(), cooking.usesCraftingTable());
            helper.assertValueEqual(kitchen.position(StationKind.SMOKER), smokerPos, "the smoker is found");
            helper.assertValueEqual(kitchen.position(StationKind.FURNACE), furnacePos, "the furnace is found");
            helper.assertValueEqual(kitchen.craftingTable(), tablePos, "the crafting table is found");
            helper.assertFalse(kitchen.has(StationKind.BLAST_FURNACE), "a kitchen never counts a blast furnace");
            helper.assertValueEqual(kitchen.preferredStation().orElse(null), smokerPos, "the smoker is preferred over the furnace");
            helper.assertValueEqual(FurnaceSiteGeometry.kindAt(helper.getLevel(), smokerPos, cooking.stations()), StationKind.SMOKER, "a smoker is a smoker");
            helper.assertValueEqual(FurnaceSiteGeometry.kindAt(helper.getLevel(), furnacePos, cooking.stations()), StationKind.FURNACE, "a furnace is a furnace");
            helper.assertTrue(FurnaceSiteGeometry.kindAt(helper.getLevel(), blastPos, cooking.stations()) == null, "a blast furnace is not a kitchen station");
            helper.assertValueEqual(StationKind.SMOKER.recipeType(), RecipeType.SMOKING, "a smoker runs smoking recipes");
            helper.assertValueEqual(StationKind.BLAST_FURNACE.recipeType(), RecipeType.BLASTING, "a blast furnace runs blasting recipes");
            helper.assertValueEqual(StationKind.FURNACE.recipeType(), RecipeType.SMELTING, "a furnace runs smelting recipes");

            FurnaceWorkProfile smelting = FurnaceWorkProfile.SMELTING;
            FurnaceSiteGeometry.Stations smelter = FurnaceSiteGeometry.findStations(helper.getLevel(), site, smelting.stations(), smelting.usesCraftingTable());
            helper.assertValueEqual(smelter.position(StationKind.BLAST_FURNACE), blastPos, "the blast furnace is found");
            helper.assertValueEqual(smelter.position(StationKind.FURNACE), furnacePos, "the smelter's furnace is found");
            helper.assertFalse(smelter.has(StationKind.SMOKER), "a smelter never counts a smoker");
            helper.assertTrue(smelter.craftingTable() == null, "a smelter has no use for the crafting table");
            helper.assertValueEqual(smelter.preferredStation().orElse(null), blastPos, "the blast furnace is preferred over the furnace");

            helper.getLevel().setBlockAndUpdate(smokerPos, Blocks.AIR.defaultBlockState());
            helper.assertValueEqual(
                    FurnaceSiteGeometry.findStations(helper.getLevel(), site, cooking.stations(), true).preferredStation().orElse(null), furnacePos,
                    "without a smoker the furnace serves"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void cookingIsOnlyClaimedWithAStationFuelAndAWorkableBill(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFurnaceWorker(helper, WorkJob.COOKING);
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos smokerPos = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos chestPos = helper.absolutePos(new BlockPos(3, 2, 5));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, markerPos);
            placeChest(helper, chestPos);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity kitchen = furnaceSiteAt(helper, markerPos, WorkJob.COOKING);
            kitchen.setCraftingBills(List.of(bill(Items.COOKED_BEEF, CraftingBill.Mode.TIMES, 4)));
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
            ResourceLocation cookedBeef = BuiltInRegistries.ITEM.getKey(Items.COOKED_BEEF);

            helper.assertFalse(COOK.isActive(companion), "a kitchen with no smoker or furnace must not be worked");
            helper.assertFalse(kitchen.isClaimed(), "a kitchen with no station must not be claimed");

            helper.getLevel().setBlockAndUpdate(smokerPos, Blocks.SMOKER.defaultBlockState());
            helper.assertFalse(COOK.isActive(companion), "with no raw beef anywhere there is nothing to cook");
            helper.assertTrue(companion.getFurnaceWorkState(WorkJob.COOKING).isBillBlocked(cookedBeef, helper.getLevel().getGameTime()), "the unfulfillable bill is set aside");
            COOK.debugReset(companion);

            chest.setItem(0, new ItemStack(Items.BEEF, 8));
            helper.assertFalse(COOK.isActive(companion), "raw beef without any listed fuel cannot be cooked");
            helper.assertFalse(kitchen.isClaimed(), "no batch means no claim");
            COOK.debugReset(companion);

            chest.setItem(1, new ItemStack(Items.COAL, 2));
            helper.assertTrue(COOK.isActive(companion), "raw beef, coal, and a smoker make a batch");
            FurnaceWorkState state = companion.getFurnaceWorkState(WorkJob.COOKING);
            helper.assertTrue(kitchen.isClaimedBy(companion), "the kitchen is claimed once a batch is planned");
            helper.assertValueEqual(state.phase(), FurnaceWorkState.Phase.SUPPLY, "with empty cargo the batch starts with a supply trip");
            helper.assertValueEqual(state.itemsPlanned(), 4, "a one-time bill for four cooks four");
            helper.assertValueEqual(state.stationKind(), StationKind.SMOKER, "the smoker runs the batch");
            helper.assertValueEqual(state.ingredient(), Items.BEEF, "raw beef is the ingredient");
            helper.assertValueEqual(state.fuelItem(), Items.COAL, "coal is the fuel");
            helper.assertValueEqual(state.fuelUnits(), 1, "four smoker cooks at 100 ticks fit inside one coal's 800 smoker ticks");
            helper.assertValueEqual(state.chestVisit().currentTarget(), chestPos, "the supply route goes to the kitchen's own chest");
            helper.assertTrue(COOK.isReservedSupply(companion, new ItemStack(Items.COAL)), "the batch's fuel is reserved cargo");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void cookSmokesABatchWithFuelAndDeliversBesideTheKitchen(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFurnaceWorker(helper, WorkJob.COOKING);
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos smokerPos = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos chestPos = helper.absolutePos(new BlockPos(3, 2, 5));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, markerPos);
            helper.getLevel().setBlockAndUpdate(smokerPos, Blocks.SMOKER.defaultBlockState());
            Container chest = placeChest(helper, chestPos);
            chest.setItem(0, new ItemStack(Items.BEEF, 8));
            chest.setItem(1, new ItemStack(Items.COAL, 2));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity kitchen = furnaceSiteAt(helper, markerPos, WorkJob.COOKING);
            kitchen.setCraftingBills(List.of(bill(Items.COOKED_BEEF, CraftingBill.Mode.TIMES, 4)));
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
            Container smoker = AssignedStorage.resolveContainerAt(helper.getLevel(), smokerPos).orElseThrow();

            helper.assertTrue(COOK.isActive(companion), "expected the cook to plan a beef batch");
            helper.succeedWhen(() -> {
                driveFurnaceWorkerOneTick(COOK, companion, chestPos, smokerPos);
                helper.assertValueEqual(companion.getFurnaceWorkState(WorkJob.COOKING).phase(), FurnaceWorkState.Phase.IDLE, "the batch should finish");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.COOKED_BEEF), 4, "four cooked beef should be delivered beside the kitchen");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.BEEF), 4, "four raw beef should be left");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.COAL), 1, "one coal should have been taken for the batch");
                helper.assertFalse(AssignedStorage.hasInCargo(companion, Items.COOKED_BEEF), "nothing cooked should be left in cargo");
                helper.assertTrue(smoker.getItem(0).isEmpty() && smoker.getItem(2).isEmpty(), "the smoker should be empty of food afterwards");
                helper.assertTrue(kitchen.craftingBills().isEmpty(), "the one-time bill removes itself once four are cooked");
                helper.assertTrue(companion.consumeWorkCheckpoint(), "finishing a batch must mark a work checkpoint");
                helper.assertFalse(COOK.isActive(companion), "with no bills left there is no work");
                helper.assertFalse(kitchen.isClaimed(), "the kitchen should be released once nothing is left to cook");
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void cookCollectsFoodLeftInAStationBeforeAnythingElse(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFurnaceWorker(helper, WorkJob.COOKING);
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos smokerPos = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos chestPos = helper.absolutePos(new BlockPos(3, 2, 5));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, markerPos);
            helper.getLevel().setBlockAndUpdate(smokerPos, Blocks.SMOKER.defaultBlockState());
            placeChest(helper, chestPos);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity kitchen = furnaceSiteAt(helper, markerPos, WorkJob.COOKING);
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
            Container smoker = AssignedStorage.resolveContainerAt(helper.getLevel(), smokerPos).orElseThrow();
            smoker.setItem(FurnaceSiteGeometry.OUTPUT_SLOT, new ItemStack(Items.COOKED_PORKCHOP, 3));

            helper.assertTrue(COOK.isActive(companion), "finished food left in the station is work even without a bill");
            FurnaceWorkState state = companion.getFurnaceWorkState(WorkJob.COOKING);
            helper.assertTrue(state.isCollectOnly(), "the task is a collection, not a batch");
            helper.assertValueEqual(state.stationPos(), smokerPos, "the cook heads for the smoker");
            helper.assertTrue(kitchen.isClaimedBy(companion), "collecting claims the kitchen like any other task");
            helper.succeedWhen(() -> {
                driveFurnaceWorkerOneTick(COOK, companion, chestPos, smokerPos);
                helper.assertValueEqual(state.phase(), FurnaceWorkState.Phase.IDLE, "the collection should finish");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.COOKED_PORKCHOP), 3, "the porkchops land beside the kitchen");
                helper.assertTrue(smoker.getItem(FurnaceSiteGeometry.OUTPUT_SLOT).isEmpty(), "the output slot is emptied");
            });
        });
    }

    @GameTest(template = "empty")
    public static void stationFuelListRoundTripsAndOnlyListedFuelBurns(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, pos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity kitchen = furnaceSiteAt(helper, pos, WorkJob.COOKING);
            ResourceLocation coal = BuiltInRegistries.ITEM.getKey(Items.COAL);
            ResourceLocation planks = BuiltInRegistries.ITEM.getKey(Items.OAK_PLANKS);
            helper.assertTrue(kitchen.stationFuel().contains(coal), "coal is on the default fuel list");
            helper.assertTrue(kitchen.stationFuel().contains(BuiltInRegistries.ITEM.getKey(Items.CHARCOAL)), "charcoal is on the default fuel list");
            helper.assertFalse(kitchen.stationFuel().contains(planks), "planks are not burned unless the player says so");

            kitchen.setStationFuel(Set.of(planks));
            CompoundTag saved = kitchen.saveWithoutMetadata(helper.getLevel().registryAccess());
            WorkSiteMarkerBlockEntity reloaded = new WorkSiteMarkerBlockEntity(pos, kitchen.getBlockState());
            reloaded.loadCustomOnly(saved, helper.getLevel().registryAccess());
            helper.assertValueEqual(reloaded.stationFuel(), Set.of(planks), "the fuel list survives save and load");
            WorkSiteMarkerBlockEntity fresh = new WorkSiteMarkerBlockEntity(pos, kitchen.getBlockState());
            helper.assertTrue(fresh.stationFuel().contains(coal), "a fresh marker starts with the default list");

            String encodedPlanks = saved.getString("StationFuel");
            saved.remove("StationFuel");
            saved.putString("KitchenFuel", encodedPlanks);
            WorkSiteMarkerBlockEntity legacy = new WorkSiteMarkerBlockEntity(pos, kitchen.getBlockState());
            legacy.loadCustomOnly(saved, helper.getLevel().registryAccess());
            helper.assertValueEqual(legacy.stationFuel(), Set.of(planks), "a marker saved under the old Kitchen fuel key keeps its list");

            helper.assertTrue(
                    FurnacePlanner.chooseFuel(Set.of(coal), Map.of(Items.OAK_PLANKS, 64), StationKind.SMOKER, 4, 100).isEmpty(),
                    "fuel that is not on the list is never chosen, however much of it there is"
            );
            FurnacePlanner.Fuel withPlanks = FurnacePlanner.chooseFuel(Set.of(planks), Map.of(Items.OAK_PLANKS, 64), StationKind.SMOKER, 4, 100).orElseThrow();
            helper.assertValueEqual(withPlanks.item(), Items.OAK_PLANKS, "listed planks are chosen");
            helper.assertValueEqual(withPlanks.burnTicksPerUnit(), 150, "a plank's 300 ticks are halved in a smoker");
            helper.assertValueEqual(withPlanks.units(), 3, "four cooks at 100 ticks need three planks at 150");
            helper.assertValueEqual(withPlanks.itemsCovered(), 4, "three planks cover the whole batch");
            FurnacePlanner.Fuel shortCoal = FurnacePlanner.chooseFuel(Set.of(coal), Map.of(Items.COAL, 1), StationKind.SMOKER, 16, 100).orElseThrow();
            helper.assertValueEqual(shortCoal.units(), 1, "only the one coal in reach can be used");
            helper.assertValueEqual(shortCoal.itemsCovered(), 8, "one coal covers eight smoker cooks, so the batch shrinks to eight");
            FurnacePlanner.Fuel blastCoal = FurnacePlanner.chooseFuel(Set.of(coal), Map.of(Items.COAL, 8), StationKind.BLAST_FURNACE, 64, 100).orElseThrow();
            helper.assertValueEqual(blastCoal.burnTicksPerUnit(), 800, "a blast furnace halves burn time exactly as a smoker does");
            helper.assertValueEqual(blastCoal.units(), 8, "a full stack of ore at 100 ticks needs eight coal in a blast furnace");
            ResourceLocation lavaBucket = BuiltInRegistries.ITEM.getKey(Items.LAVA_BUCKET);
            FurnacePlanner.Fuel lava = FurnacePlanner.chooseFuel(Set.of(lavaBucket), Map.of(Items.LAVA_BUCKET, 3), StationKind.FURNACE, 64, 200).orElseThrow();
            helper.assertValueEqual(lava.units(), 1, "one lava bucket covers a full stack in a furnace");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void smelterPicksTheBlastFurnaceForOreAndTheFurnaceForGlass(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFurnaceWorker(helper, WorkJob.SMELTING);
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos blastPos = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos furnacePos = helper.absolutePos(new BlockPos(2, 2, 3));
        BlockPos chestPos = helper.absolutePos(new BlockPos(3, 2, 5));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, markerPos);
            helper.getLevel().setBlockAndUpdate(blastPos, Blocks.BLAST_FURNACE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(furnacePos, Blocks.FURNACE.defaultBlockState());
            Container chest = placeChest(helper, chestPos);
            chest.setItem(0, new ItemStack(Items.RAW_IRON, 8));
            chest.setItem(1, new ItemStack(Items.SAND, 8));
            chest.setItem(2, new ItemStack(Items.COAL, 4));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity smelter = furnaceSiteAt(helper, markerPos, WorkJob.SMELTING);
            ResourceLocation glass = BuiltInRegistries.ITEM.getKey(Items.GLASS);
            FurnaceWorkState state = companion.getFurnaceWorkState(WorkJob.SMELTING);

            smelter.setCraftingBills(List.of(bill(Items.IRON_INGOT, CraftingBill.Mode.TIMES, 4)));
            helper.assertTrue(SMELTER.isActive(companion), "raw iron, coal, and a blast furnace make a batch");
            helper.assertTrue(smelter.isClaimedBy(companion), "the smelter is claimed once a batch is planned");
            helper.assertValueEqual(state.stationKind(), StationKind.BLAST_FURNACE, "ore goes to the blast furnace");
            helper.assertValueEqual(state.stationPos(), blastPos, "the batch is planned at the blast furnace");
            helper.assertValueEqual(state.cookTime(), 100, "blasting takes half a furnace's time");
            helper.assertValueEqual(state.ingredient(), Items.RAW_IRON, "raw iron is the ingredient");
            helper.assertValueEqual(state.fuelUnits(), 1, "four blasts at 100 ticks fit inside one coal's 800 blast furnace ticks");
            SMELTER.debugReset(companion);
            smelter.forceReleaseClaim();

            smelter.setCraftingBills(List.of(bill(Items.GLASS, CraftingBill.Mode.TIMES, 4)));
            helper.assertTrue(SMELTER.isActive(companion), "sand, coal, and a furnace make a glass batch");
            helper.assertValueEqual(state.stationKind(), StationKind.FURNACE, "glass has no blasting recipe, so it goes to the furnace");
            helper.assertValueEqual(state.stationPos(), furnacePos, "the batch is planned at the furnace");
            helper.assertValueEqual(state.cookTime(), 200, "smelting takes the full furnace time");
            SMELTER.debugReset(companion);
            smelter.forceReleaseClaim();

            helper.getLevel().setBlockAndUpdate(furnacePos, Blocks.AIR.defaultBlockState());
            helper.assertFalse(SMELTER.isActive(companion), "with only a blast furnace there is no way to make glass");
            helper.assertTrue(state.isBillBlocked(glass, helper.getLevel().getGameTime()), "the glass bill is set aside rather than retried every tick");
            helper.assertFalse(smelter.isClaimed(), "no batch means no claim");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void smelterBlastsABatchPopsTheExperienceAndDeliversBesideTheSmelter(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFurnaceWorker(helper, WorkJob.SMELTING);
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos blastPos = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos chestPos = helper.absolutePos(new BlockPos(3, 2, 5));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, markerPos);
            helper.getLevel().setBlockAndUpdate(blastPos, Blocks.BLAST_FURNACE.defaultBlockState());
            Container chest = placeChest(helper, chestPos);
            chest.setItem(0, new ItemStack(Items.RAW_IRON, 8));
            chest.setItem(1, new ItemStack(Items.COAL, 2));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity smelter = furnaceSiteAt(helper, markerPos, WorkJob.SMELTING);
            smelter.setCraftingBills(List.of(bill(Items.IRON_INGOT, CraftingBill.Mode.TIMES, 4)));
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
            AbstractFurnaceBlockEntity blastFurnace = (AbstractFurnaceBlockEntity) helper.getLevel().getBlockEntity(blastPos);

            helper.assertTrue(SMELTER.isActive(companion), "expected the smelter to plan an iron batch");
            helper.succeedWhen(() -> {
                driveFurnaceWorkerOneTick(SMELTER, companion, chestPos, blastPos);
                helper.assertValueEqual(companion.getFurnaceWorkState(WorkJob.SMELTING).phase(), FurnaceWorkState.Phase.IDLE, "the batch should finish");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.IRON_INGOT), 4, "four iron ingots should be delivered beside the smelter");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.RAW_IRON), 4, "four raw iron should be left");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.COAL), 1, "one coal should have been taken for the batch");
                helper.assertFalse(AssignedStorage.hasInCargo(companion, Items.IRON_INGOT), "nothing smelted should be left in cargo");
                helper.assertTrue(blastFurnace.getItem(0).isEmpty() && blastFurnace.getItem(2).isEmpty(), "the blast furnace should be empty of ore afterwards");
                helper.assertTrue(blastFurnace.recipesUsed.isEmpty(), "the experience banked in the blast furnace was paid out");
                helper.assertEntityPresent(EntityType.EXPERIENCE_ORB);
                helper.assertTrue(smelter.craftingBills().isEmpty(), "the one-time bill removes itself once four are smelted");
                helper.assertFalse(SMELTER.isActive(companion), "with no bills left there is no work");
                helper.assertFalse(smelter.isClaimed(), "the smelter should be released once nothing is left to smelt");
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void smelterBurnsALavaBucketAndBringsTheEmptyBucketBack(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFurnaceWorker(helper, WorkJob.SMELTING);
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos furnacePos = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos chestPos = helper.absolutePos(new BlockPos(3, 2, 5));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, markerPos);
            helper.getLevel().setBlockAndUpdate(furnacePos, Blocks.FURNACE.defaultBlockState());
            Container chest = placeChest(helper, chestPos);
            chest.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
            chest.setItem(1, new ItemStack(Items.LAVA_BUCKET));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity smelter = furnaceSiteAt(helper, markerPos, WorkJob.SMELTING);
            smelter.setStationFuel(Set.of(BuiltInRegistries.ITEM.getKey(Items.LAVA_BUCKET)));
            smelter.setCraftingBills(List.of(bill(Items.STONE, CraftingBill.Mode.TIMES, 4)));
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
            Container furnace = AssignedStorage.resolveContainerAt(helper.getLevel(), furnacePos).orElseThrow();

            helper.assertTrue(SMELTER.isActive(companion), "cobblestone, a listed lava bucket, and a furnace make a batch");
            FurnaceWorkState state = companion.getFurnaceWorkState(WorkJob.SMELTING);
            helper.assertValueEqual(state.fuelItem(), Items.LAVA_BUCKET, "the lava bucket is the fuel");
            helper.assertValueEqual(state.fuelUnits(), 1, "one bucket covers a hundred furnace smelts");
            helper.succeedWhen(() -> {
                driveFurnaceWorkerOneTick(SMELTER, companion, chestPos, furnacePos);
                helper.assertValueEqual(state.phase(), FurnaceWorkState.Phase.IDLE, "the batch should finish");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.STONE), 4, "four stone should be delivered beside the smelter");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.BUCKET), 1, "the empty bucket comes back to the chest");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.LAVA_BUCKET), 0, "the lava was burned");
                helper.assertTrue(furnace.getItem(FurnaceSiteGeometry.FUEL_SLOT).isEmpty(), "the spent bucket never jams the fuel slot");
                helper.assertFalse(AssignedStorage.hasInCargo(companion, Items.BUCKET), "the bucket is not kept in cargo");
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void smelterCollectsIngotsAndASpentBucketLeftInAStationBeforeAnythingElse(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeFurnaceWorker(helper, WorkJob.SMELTING);
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos furnacePos = helper.absolutePos(new BlockPos(4, 2, 3));
        BlockPos chestPos = helper.absolutePos(new BlockPos(3, 2, 5));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, markerPos);
            helper.getLevel().setBlockAndUpdate(furnacePos, Blocks.FURNACE.defaultBlockState());
            placeChest(helper, chestPos);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity smelter = furnaceSiteAt(helper, markerPos, WorkJob.SMELTING);
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), chestPos).orElseThrow();
            Container furnace = AssignedStorage.resolveContainerAt(helper.getLevel(), furnacePos).orElseThrow();
            furnace.setItem(FurnaceSiteGeometry.OUTPUT_SLOT, new ItemStack(Items.IRON_INGOT, 3));
            furnace.setItem(FurnaceSiteGeometry.FUEL_SLOT, new ItemStack(Items.BUCKET));

            helper.assertTrue(SMELTER.isActive(companion), "ingots and a spent bucket left in the station are work even without a bill");
            FurnaceWorkState state = companion.getFurnaceWorkState(WorkJob.SMELTING);
            helper.assertTrue(state.isCollectOnly(), "the task is a collection, not a batch");
            helper.assertValueEqual(state.stationPos(), furnacePos, "the smelter heads for the furnace");
            helper.assertTrue(smelter.isClaimedBy(companion), "collecting claims the smelter like any other task");
            helper.succeedWhen(() -> {
                driveFurnaceWorkerOneTick(SMELTER, companion, chestPos, furnacePos);
                helper.assertValueEqual(state.phase(), FurnaceWorkState.Phase.IDLE, "the collection should finish");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.IRON_INGOT), 3, "the ingots land beside the smelter");
                helper.assertValueEqual(AssignedStorage.countItem(chest, Items.BUCKET), 1, "the spent bucket lands beside the smelter too");
                helper.assertTrue(furnace.getItem(FurnaceSiteGeometry.OUTPUT_SLOT).isEmpty(), "the output slot is emptied");
                helper.assertTrue(furnace.getItem(FurnaceSiteGeometry.FUEL_SLOT).isEmpty(), "the fuel slot is emptied of the bucket");
            });
        });
    }

    @GameTest(template = "empty")
    public static void breakDepositGoesToTheStorehouseOnlyWhileItReceivesDeposits(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos storeMarker = helper.absolutePos(new BlockPos(5, 2, 5));
        BlockPos storeChest = helper.absolutePos(new BlockPos(6, 2, 5));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeStorehouse(helper, companion, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity storehouse = markerAt(helper, storeMarker);
            helper.assertTrue(helper.getLevel().getBlockState(storeChest).is(Blocks.CHEST), "the storehouse chest is gone; a neighboring test's structure overwrote it");
            Container store = AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow();

            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 10));
            ChestVisit visit = new ChestVisit();
            helper.assertTrue(runDepositTrip(companion, visit, storeChest, 100), "the deposit trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.COBBLESTONE), 10, "a receiving storehouse takes the deposit");

            storehouse.setReceivesDeposits(false);
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 5));
            helper.assertFalse(StorageNetwork.hasDepositTarget(companion, helper.getLevel()), "a storehouse that stopped receiving leaves nowhere to deposit");
            helper.assertTrue(runDepositTrip(companion, visit, storeChest, 100), "a trip with nowhere to go ends at once");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.COBBLESTONE), 10, "a storehouse that stopped receiving gets nothing new");
            helper.assertValueEqual(AssignedStorage.cargoCounts(companion).getOrDefault(Items.COBBLESTONE, 0), 5, "the cargo stays with the companion");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void storehouseIsNeverAJobSiteAndDropsAnyClaimWhenConverted(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos markerPos = helper.absolutePos(new BlockPos(3, 2, 3));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> placeFieldMarker(helper, markerPos));
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
            site.setCategory(WorkJob.MINING);
            helper.assertTrue(site.tryClaim(companion), "a work site can be claimed");
            helper.assertTrue(
                    WorkSiteFinder.claimableSites(companion, helper.getLevel(), WorkJob.MINING, null, CompanionEntity.MIN_WORK_RADIUS).contains(site),
                    "before conversion the marker is a Mining site"
            );

            site.setPlacedBy(ownerOf(companion));
            site.setKind(WorkSiteKind.STOREHOUSE);
            helper.assertFalse(site.isClaimed(), "becoming a storehouse drops the claim");
            helper.assertFalse(
                    WorkSiteFinder.claimableSites(companion, helper.getLevel(), WorkJob.MINING, null, CompanionEntity.MIN_WORK_RADIUS).contains(site),
                    "a storehouse is never offered as a job site, whatever category it still remembers"
            );
            helper.assertTrue(StorageNetwork.storehousesFor(companion, helper.getLevel()).contains(site), "it is offered as storage instead");

            site.setCategory(WorkJob.FARMING);
            helper.assertFalse(site.isStorehouse(), "picking a job again makes it a work site");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void storehouseSettingsRoundTripThroughSaveAndLoad(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, pos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, pos);
            site.setKind(WorkSiteKind.STOREHOUSE);
            site.setStorehouseWidth(9);
            site.setStorehouseLength(7);
            site.setStorehouseHeight(4);
            site.setReceivesDeposits(false);
            helper.assertValueEqual(site.storehouseWidth(), 9, "width should be stored");

            CompoundTag saved = site.saveWithoutMetadata(helper.getLevel().registryAccess());
            WorkSiteMarkerBlockEntity reloaded = new WorkSiteMarkerBlockEntity(pos, site.getBlockState());
            reloaded.loadCustomOnly(saved, helper.getLevel().registryAccess());
            helper.assertTrue(reloaded.isStorehouse(), "the kind did not round-trip");
            helper.assertValueEqual(reloaded.storehouseWidth(), 9, "width did not round-trip");
            helper.assertValueEqual(reloaded.storehouseLength(), 7, "length did not round-trip");
            helper.assertValueEqual(reloaded.storehouseHeight(), 4, "height did not round-trip");
            helper.assertFalse(reloaded.receivesDeposits(), "the receive-deposits flag did not round-trip");
            site.setStorehouseWidth(100);
            helper.assertValueEqual(site.storehouseWidth(), WorkSiteMarkerBlockEntity.MAX_STOREHOUSE_WIDTH, "width clamps to the maximum");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void seedFetchRoutesToTheStorehouse(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos storeMarker = helper.absolutePos(new BlockPos(5, 2, 5));
        BlockPos storeChest = helper.absolutePos(new BlockPos(6, 2, 5));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeStorehouse(helper, companion, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest).setItem(0, new ItemStack(Items.WHEAT_SEEDS, 12));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(storeChest).is(Blocks.CHEST), "the storehouse chest is gone; a neighboring test's structure overwrote it");
            ChestVisit visit = new ChestVisit();
            helper.assertTrue(StorageNetwork.beginWithdrawRoute(companion, helper.getLevel(), visit, Items.WHEAT_SEEDS), "seeds exist in the storehouse");
            helper.assertValueEqual(visit.currentTarget(), storeChest, "the trip is routed to the storehouse chest");
            helper.assertTrue(runSupplyTrip(companion, visit, Items.WHEAT_SEEDS, storeChest, 100), "the supply trip should finish");
            helper.assertTrue(AssignedStorage.hasInCargo(companion, Items.WHEAT_SEEDS), "the seeds should be in cargo");
            helper.assertFalse(visit.hasRoute(), "a finished trip leaves no route behind");
            helper.assertValueEqual(
                    AssignedStorage.countItem(AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow(), Items.WHEAT_SEEDS), 0,
                    "the whole seed stack was taken"
            );
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void siteLocalChestIsUsedBeforeTheStorehouse(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos fieldMarker = helper.absolutePos(new BlockPos(6, 2, 2));
        BlockPos fieldChest = helper.absolutePos(new BlockPos(7, 2, 2));
        BlockPos storeMarker = helper.absolutePos(new BlockPos(2, 2, 7));
        BlockPos storeChest = helper.absolutePos(new BlockPos(3, 2, 7));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, fieldMarker);
            placeChest(helper, fieldChest).setItem(0, new ItemStack(Items.LAPIS_LAZULI, 4));
            placeStorehouse(helper, companion, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest).setItem(0, new ItemStack(Items.LAPIS_LAZULI, 4));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity field = markerAt(helper, fieldMarker);
            field.setCategory(WorkJob.FARMING);
            helper.assertTrue(helper.getLevel().getBlockState(fieldChest).is(Blocks.CHEST) && helper.getLevel().getBlockState(storeChest).is(Blocks.CHEST),
                    "a chest is gone; a neighboring test's structure overwrote it");

            List<BlockPos> beforeClaim = StorageNetwork.sources(companion, helper.getLevel()).stream().map(StorageNetwork.Source::pos).toList();
            helper.assertValueEqual(beforeClaim, List.of(storeChest), "with no site claimed only the storehouse is a source");

            helper.assertTrue(field.tryClaim(companion), "the field should be claimable");
            companion.getFarmingState().setActiveSite(fieldMarker);
            List<BlockPos> working = StorageNetwork.sources(companion, helper.getLevel()).stream().map(StorageNetwork.Source::pos).toList();
            helper.assertValueEqual(working, List.of(fieldChest, storeChest), "the claimed site's chest comes before the storehouse");

            ChestVisit visit = new ChestVisit();
            helper.assertTrue(StorageNetwork.beginWithdrawRoute(companion, helper.getLevel(), visit, Items.LAPIS_LAZULI), "the item exists in both chests");
            helper.assertValueEqual(visit.currentTarget(), fieldChest, "a fetch goes to the field's chest first");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void depositGoesToTheChestBesideTheSiteBeforeTheStorehouse(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos fieldMarker = helper.absolutePos(new BlockPos(6, 2, 2));
        BlockPos fieldChest = helper.absolutePos(new BlockPos(7, 2, 2));
        BlockPos storeMarker = helper.absolutePos(new BlockPos(2, 2, 7));
        BlockPos storeChest = helper.absolutePos(new BlockPos(3, 2, 7));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, fieldMarker);
            placeChest(helper, fieldChest);
            placeStorehouse(helper, companion, storeMarker, 3, 3, 3).setReceivesDeposits(false);
            placeChest(helper, storeChest);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity field = markerAt(helper, fieldMarker);
            field.setCategory(WorkJob.FARMING);
            WorkSiteMarkerBlockEntity storehouse = markerAt(helper, storeMarker);
            Container siteChest = AssignedStorage.resolveContainerAt(helper.getLevel(), fieldChest).orElseThrow();
            Container store = AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow();

            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 10));
            helper.assertFalse(StorageNetwork.hasDepositTarget(companion, helper.getLevel()), "an unclaimed site's chest is nobody's deposit target");

            helper.assertTrue(field.tryClaim(companion), "the field should be claimable");
            companion.getFarmingState().setActiveSite(fieldMarker);
            helper.assertTrue(StorageNetwork.hasDepositTarget(companion, helper.getLevel()), "the chest beside the claimed site is a deposit target on its own");
            ChestVisit visit = new ChestVisit();
            helper.assertTrue(runDepositTrip(companion, visit, fieldChest, 100), "the first deposit trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.COBBLESTONE), 10, "the deposit lands beside the site");

            storehouse.setReceivesDeposits(true);
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 5));
            helper.assertTrue(runDepositTrip(companion, visit, fieldChest, 100), "the second deposit trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.COBBLESTONE), 15, "the site chest wins over a receiving storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.COBBLESTONE), 0, "the storehouse gets nothing while the site chest has room");

            field.release(companion);
            companion.getFarmingState().clearActiveSite();
            companion.rememberLastWorkSite(fieldMarker);
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 3));
            helper.assertTrue(runDepositTrip(companion, visit, fieldChest, 100), "the third deposit trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.COBBLESTONE), 18, "on a break the chest beside the site just worked still takes the deposit");

            companion.rememberLastWorkSite(null);
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 2));
            helper.assertTrue(runDepositTrip(companion, visit, storeChest, 100), "the fourth deposit trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.COBBLESTONE), 2, "with no site to remember the receiving storehouse is next");

            for (int slot = 0; slot < siteChest.getContainerSize(); slot++) {
                siteChest.setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            companion.rememberLastWorkSite(fieldMarker);
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 1));
            helper.assertTrue(runDepositTrip(companion, visit, storeChest, 100), "the fifth deposit trip should finish");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.COBBLESTONE), 3, "a full site chest is skipped for the storehouse");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void jobGoalRemembersTheSiteItJustWorkedOnlyWhileItStaysHome(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        companion.setJobEnabled(WorkJob.MINING, true);
        BlockPos fieldMarker = helper.absolutePos(new BlockPos(6, 2, 2));
        WorkJobBehavior probe = new WorkJobBehavior() {
            @Override
            public boolean isActive(CompanionEntity c) {
                return true;
            }

            @Override
            public void onGainControl(CompanionEntity c) {
            }

            @Override
            public void tick(CompanionEntity c) {
            }

            @Override
            public void onLoseControl(CompanionEntity c, ControlLossReason reason) {
                c.getFarmingState().clearActiveSite();
            }
        };
        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> job == WorkJob.MINING ? probe : null);

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> placeFieldMarker(helper, fieldMarker));
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            companion.getFarmingState().setActiveSite(fieldMarker);
            helper.assertTrue(goal.canUse(), "the probe always has work");
            goal.start();
            goal.stop();
            helper.assertTrue(companion.getFarmingState().activeSitePos() == null, "the probe released its site on stop, as every real behavior does on a yield");
            helper.assertValueEqual(companion.lastWorkSitePos().orElse(null), fieldMarker, "ending a job remembers the site it held for the break deposit");
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 50, () -> {
            helper.assertTrue(goal.canUse(), "the probe still has work");
            goal.start();
            goal.stop();
            helper.assertTrue(companion.lastWorkSitePos().isEmpty(), "a job that held no site clears the memory");
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 100, () -> {
            companion.getFarmingState().setActiveSite(fieldMarker);
            helper.assertTrue(goal.canUse(), "the probe still has work");
            goal.start();
            companion.setMode(CompanionMode.FOLLOW);
            goal.stop();
            helper.assertTrue(companion.lastWorkSitePos().isEmpty(), "a job ended by leaving Home mode remembers nothing");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void jobGoalDepositsGatheredCargoBesideTheSiteBeforeLeavingAJob(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        companion.setJobEnabled(WorkJob.MINING, true);
        BlockPos fieldMarker = helper.absolutePos(new BlockPos(6, 2, 2));
        BlockPos fieldChest = helper.absolutePos(new BlockPos(7, 2, 2));
        boolean[] hasWork = {true};
        List<String> events = new ArrayList<>();
        WorkJobBehavior probe = new WorkJobBehavior() {
            @Override
            public boolean isActive(CompanionEntity c) {
                return hasWork[0];
            }

            @Override
            public void onGainControl(CompanionEntity c) {
                c.getFarmingState().setActiveSite(fieldMarker);
            }

            @Override
            public void tick(CompanionEntity c) {
            }

            @Override
            public void onLoseControl(CompanionEntity c, ControlLossReason reason) {
                events.add("lose:" + reason);
                c.getFarmingState().clearActiveSite();
            }
        };
        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> job == WorkJob.MINING ? probe : null);

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeFieldMarker(helper, fieldMarker);
            placeChest(helper, fieldChest);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), fieldChest).orElseThrow();
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 10));
            helper.assertTrue(goal.canUse(), "the probe has work");
            goal.start();
            goal.tick();
            hasWork[0] = false;
            helper.assertTrue(goal.canContinueToUse(), "with gathered cargo and a chest beside the site the job lingers to deposit before it ends");
            helper.assertValueEqual(events, List.of("lose:RELEASED"), "the behavior is detached before the walk, so its claim is already free for a peer");
            helper.assertValueEqual(companion.lastWorkSitePos().orElse(null), fieldMarker, "the site the job held is remembered for the deposit");
            int ticks = 0;
            while (ticks < 100 && goal.canContinueToUse()) {
                companion.setPos(fieldChest.getX() + 1.5, fieldChest.getY(), fieldChest.getZ() + 0.5);
                goal.tick();
                ticks++;
            }
            helper.assertTrue(ticks < 100, "the departure deposit should finish");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.COBBLESTONE), 10, "the cobblestone is left beside the site");
            helper.assertFalse(AssignedStorage.hasInCargo(companion, Items.COBBLESTONE), "nothing gathered stays in cargo");
            goal.stop();
            helper.assertValueEqual(events.size(), 1, "stop() does not detach the behavior a second time");
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 50, () -> {
            hasWork[0] = true;
            helper.assertTrue(goal.canUse(), "the probe has work again");
            goal.start();
            goal.tick();
            hasWork[0] = false;
            helper.assertFalse(goal.canContinueToUse(), "with nothing gathered the job ends at once");
            goal.stop();
            helper.assertValueEqual(events.size(), 2, "the behavior was detached exactly once more");
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 100, () -> {
            hasWork[0] = true;
            AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 4));
            helper.assertTrue(goal.canUse(), "the probe has work once more");
            goal.start();
            goal.tick();
            companion.setMode(CompanionMode.FOLLOW);
            helper.assertFalse(goal.canContinueToUse(), "a mode switch never waits for a deposit");
            goal.stop();
            helper.assertTrue(AssignedStorage.hasInCargo(companion, Items.COBBLESTONE), "the cargo leaves with the companion");
            companion.setMode(CompanionMode.HOME);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void toolFetchEquipsTheLeastWornToolFromStorage(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        BlockPos storeMarker = helper.absolutePos(new BlockPos(5, 2, 5));
        BlockPos storeChest = helper.absolutePos(new BlockPos(6, 2, 5));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeStorehouse(helper, companion, storeMarker, 3, 3, 3);
            Container store = placeChest(helper, storeChest);
            ItemStack worn = new ItemStack(Items.IRON_AXE);
            worn.setDamageValue(200);
            store.setItem(0, worn);
            store.setItem(1, new ItemStack(Items.IRON_AXE));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(storeChest).is(Blocks.CHEST), "the storehouse chest is gone; a neighboring test's structure overwrote it");
            helper.assertFalse(companion.hasToolType(AxeItem.class), "the companion starts without an axe");
            helper.assertTrue(ToolSupply.hasOrCanFetch(companion, AxeItem.class), "an axe in the storehouse counts as available");

            ChestVisit visit = new ChestVisit();
            helper.assertTrue(ToolSupply.beginFetchRoute(companion, helper.getLevel(), visit, AxeItem.class), "a fetch route should exist");
            helper.assertValueEqual(visit.currentTarget(), storeChest, "the fetch goes to the storehouse chest");
            boolean finished = false;
            for (int tick = 1; tick <= 100 && !finished; tick++) {
                BlockPos at = visit.currentTarget() != null ? visit.currentTarget() : storeChest;
                companion.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
                finished = ToolSupply.tick(companion, tick, AxeItem.class, visit);
            }
            helper.assertTrue(finished, "the fetch trip should finish");
            helper.assertTrue(companion.hasToolType(AxeItem.class), "the axe should be in the hotbar");
            Container store = AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow();
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.IRON_AXE), 1, "exactly one axe was taken");
            helper.assertValueEqual(store.getItem(0).getDamageValue(), 200, "the worn axe was left behind, the fresh one taken");

            store.setItem(0, ItemStack.EMPTY);
            companion.getInventory().clearContent();
            helper.assertFalse(ToolSupply.hasOrCanFetch(companion, AxeItem.class), "with no axe anywhere the job has no tool to fetch");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void jobGoalFetchesTheJobsToolBeforeHandingControlToTheBehavior(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCrafter(helper);
        companion.setJobEnabled(WorkJob.MINING, true);
        BlockPos storeMarker = helper.absolutePos(new BlockPos(5, 2, 5));
        BlockPos storeChest = helper.absolutePos(new BlockPos(6, 2, 5));
        List<String> events = new ArrayList<>();
        WorkJobBehavior probe = new WorkJobBehavior() {
            @Override
            public boolean isActive(CompanionEntity c) {
                return true;
            }

            @Override
            public void onGainControl(CompanionEntity c) {
                events.add("gain");
            }

            @Override
            public void tick(CompanionEntity c) {
                events.add("tick");
            }

            @Override
            public void onLoseControl(CompanionEntity c, ControlLossReason reason) {
                events.add("lose");
            }

            @Override
            public Class<? extends Item> preferredTool(CompanionEntity c) {
                return AxeItem.class;
            }
        };
        CompanionJobGoal goal = new CompanionJobGoal(companion, job -> job == WorkJob.MINING ? probe : null);

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeStorehouse(helper, companion, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest).setItem(0, new ItemStack(Items.IRON_AXE));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(storeChest).is(Blocks.CHEST), "the storehouse chest is gone; a neighboring test's structure overwrote it");
            helper.assertTrue(goal.canUse(), "the probe always has work");
            goal.start();
            helper.assertTrue(events.isEmpty(), "control is withheld while the axe is being fetched");

            int ticks = 0;
            while (ticks < 100 && events.isEmpty()) {
                companion.setPos(storeChest.getX() + 1.5, storeChest.getY(), storeChest.getZ() + 0.5);
                goal.tick();
                ticks++;
            }
            helper.assertValueEqual(events.isEmpty() ? "" : events.get(0), "gain", "the behavior gains control once the axe is in hand");
            helper.assertTrue(companion.hasToolType(AxeItem.class), "the axe should have been fetched");
            goal.tick();
            helper.assertValueEqual(events.get(events.size() - 1), "tick", "after the fetch the behavior ticks normally");
            goal.stop();
            helper.succeed();
        });
    }

    private static CompanionEntity setUpHomeCourier(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setJobEnabled(WorkJob.COURIER, true);
        companion.setWorkRadius(CompanionEntity.MIN_WORK_RADIUS);
        ownerOf(companion);
        return companion;
    }

    private static WorkSiteMarkerBlockEntity placeStockedSite(GameTestHelper helper, CompanionEntity owner, BlockPos markerPos, Item item, int keep) {
        placeFieldMarker(helper, markerPos);
        WorkSiteMarkerBlockEntity site = markerAt(helper, markerPos);
        site.setPlacedBy(ownerOf(owner));
        site.setCategory(WorkJob.FARMING);
        site.setStockRules(List.of(bill(item, CraftingBill.Mode.UNTIL_HAVE, keep)));
        return site;
    }

    private static int runCourierUntilIdle(CompanionEntity companion, BlockPos fallback, int maxTicks) {
        CompanionCourierState state = companion.getCourierState();
        for (int ticks = 0; ticks < maxTicks; ticks++) {
            if (state.phase() == CompanionCourierState.Phase.IDLE) {
                return ticks;
            }
            BlockPos stop = state.chestVisit().currentTarget();
            BlockPos at = stop != null ? stop : fallback;
            companion.setPos(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            CompanionCourierController.tick(companion);
        }
        return maxTicks;
    }

    @GameTest(template = "empty")
    public static void stockRulesRoundTripOnTheMarker(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        placeFieldMarker(helper, pos);
        helper.runAfterDelay(1, () -> {
            WorkSiteMarkerBlockEntity site = markerAt(helper, pos);
            site.setStockRules(List.of(bill(Items.WHEAT_SEEDS, CraftingBill.Mode.UNTIL_HAVE, 5000), bill(Items.BONE_MEAL, CraftingBill.Mode.UNTIL_HAVE, 8)));
            helper.assertValueEqual(site.stockRules().size(), 2, "both rules should be stored");
            helper.assertValueEqual(site.stockRules().get(0).count(), CraftingBill.MAX_COUNT, "an oversized count clamps");

            CompoundTag saved = site.saveWithoutMetadata(helper.getLevel().registryAccess());
            WorkSiteMarkerBlockEntity reloaded = new WorkSiteMarkerBlockEntity(pos, site.getBlockState());
            reloaded.loadCustomOnly(saved, helper.getLevel().registryAccess());
            helper.assertValueEqual(reloaded.stockRules(), site.stockRules(), "stock rules did not survive save and load");

            UUID first = UUID.randomUUID();
            UUID second = UUID.randomUUID();
            ResourceLocation seeds = BuiltInRegistries.ITEM.getKey(Items.WHEAT_SEEDS);
            helper.assertTrue(site.tryClaimDelivery(seeds, first, 100L), "the first courier claims the seed delivery");
            helper.assertTrue(site.isDeliveryClaimedByAnother(seeds, second, 101L), "the second courier sees the claim");
            helper.assertFalse(site.isDeliveryClaimedByAnother(seeds, first, 101L), "the claimant does not block itself");
            helper.assertFalse(site.isDeliveryClaimedByAnother(seeds, second, 100L + WorkSiteMarkerBlockEntity.DELIVERY_CLAIM_TICKS), "claims expire");
            helper.assertTrue(site.tryClaimDelivery(seeds, first, 200L), "re-claim after expiry");
            site.releaseDelivery(seeds, first);
            helper.assertFalse(site.isDeliveryClaimedByAnother(seeds, second, 201L), "a released claim is gone");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void courierDeliversAStockRuleFromTheStorehouseToTheSiteChest(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCourier(helper);
        BlockPos fieldMarker = helper.absolutePos(new BlockPos(2, 2, 6));
        BlockPos fieldChest = helper.absolutePos(new BlockPos(3, 2, 6));
        BlockPos storeMarker = helper.absolutePos(new BlockPos(8, 2, 2));
        BlockPos storeChest = helper.absolutePos(new BlockPos(9, 2, 2));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeStockedSite(helper, companion, fieldMarker, Items.WHEAT_SEEDS, 16);
            placeChest(helper, fieldChest);
            placeStorehouse(helper, companion, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest).setItem(0, new ItemStack(Items.WHEAT_SEEDS, 64));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity field = markerAt(helper, fieldMarker);
            Container siteChest = AssignedStorage.resolveContainerAt(helper.getLevel(), fieldChest).orElseThrow();
            Container store = AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow();

            helper.assertTrue(CompanionCourierController.isActive(companion), "a short site chest with seeds in the storehouse is courier work");
            CompanionCourierState state = companion.getCourierState();
            helper.assertValueEqual(state.phase(), CompanionCourierState.Phase.PICKUP, "the task starts with a pickup");
            helper.assertValueEqual(state.chestVisit().currentTarget(), storeChest, "the pickup goes to the storehouse chest");
            helper.assertTrue(
                    field.isDeliveryClaimedByAnother(BuiltInRegistries.ITEM.getKey(Items.WHEAT_SEEDS), UUID.randomUUID(), helper.getLevel().getGameTime()),
                    "the delivery is claimed while in progress"
            );
            int ticks = runCourierUntilIdle(companion, storeChest, 300);
            helper.assertTrue(ticks < 300, "the delivery should finish");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.WHEAT_SEEDS), 16, "exactly the rule's count is delivered");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.WHEAT_SEEDS), 48, "the rest stays in the storehouse");
            helper.assertFalse(AssignedStorage.hasInCargo(companion, Items.WHEAT_SEEDS), "nothing is left in cargo");
            helper.assertFalse(
                    field.isDeliveryClaimedByAnother(BuiltInRegistries.ITEM.getKey(Items.WHEAT_SEEDS), UUID.randomUUID(), helper.getLevel().getGameTime()),
                    "the claim is released afterwards"
            );
            helper.assertTrue(companion.consumeWorkCheckpoint(), "a finished delivery is a work checkpoint");
            helper.assertFalse(CompanionCourierController.isActive(companion), "a satisfied rule is no more work");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void courierTopsUpOnlyTheShortfallAndSkipsAClaimedRule(GameTestHelper helper) {
        CompanionEntity first = setUpHomeCourier(helper);
        CompanionEntity second = setUpHomeCourier(helper);
        second.setOwnerUUID(first.getOwnerUUID());
        BlockPos fieldMarker = helper.absolutePos(new BlockPos(2, 2, 6));
        BlockPos fieldChest = helper.absolutePos(new BlockPos(3, 2, 6));
        BlockPos storeMarker = helper.absolutePos(new BlockPos(8, 2, 2));
        BlockPos storeChest = helper.absolutePos(new BlockPos(9, 2, 2));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeStockedSite(helper, first, fieldMarker, Items.WHEAT_SEEDS, 16);
            placeChest(helper, fieldChest).setItem(0, new ItemStack(Items.WHEAT_SEEDS, 10));
            placeStorehouse(helper, first, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest).setItem(0, new ItemStack(Items.WHEAT_SEEDS, 64));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            Container siteChest = AssignedStorage.resolveContainerAt(helper.getLevel(), fieldChest).orElseThrow();
            Container store = AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow();

            helper.assertTrue(CompanionCourierController.isActive(first), "the first courier takes the delivery");
            helper.assertValueEqual(first.getCourierState().amount(), 6, "only the shortfall is carried");
            helper.assertFalse(CompanionCourierController.isActive(second), "the second courier finds the only rule already claimed");

            int ticks = runCourierUntilIdle(first, storeChest, 300);
            helper.assertTrue(ticks < 300, "the delivery should finish");
            helper.assertValueEqual(AssignedStorage.countItem(siteChest, Items.WHEAT_SEEDS), 16, "topped up to the rule's count");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.WHEAT_SEEDS), 58, "six seeds left the storehouse");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void courierHasNoWorkWithoutStockInStorageOrWithoutASiteChest(GameTestHelper helper) {
        CompanionEntity companion = setUpHomeCourier(helper);
        BlockPos fieldMarker = helper.absolutePos(new BlockPos(2, 2, 6));
        BlockPos fieldChest = helper.absolutePos(new BlockPos(3, 2, 6));
        BlockPos storeMarker = helper.absolutePos(new BlockPos(8, 2, 2));
        BlockPos storeChest = helper.absolutePos(new BlockPos(9, 2, 2));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeStockedSite(helper, companion, fieldMarker, Items.WHEAT_SEEDS, 16);
            placeStorehouse(helper, companion, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            helper.assertFalse(CompanionCourierController.isActive(companion), "no chest beside the site means nowhere to deliver");
            placeChest(helper, fieldChest);
            markerAt(helper, fieldMarker).siteContainerPositions(helper.getLevel(), helper.getLevel().getGameTime() + WorkSiteMarkerBlockEntity.STOREHOUSE_RESCAN_TICKS);
            helper.assertFalse(CompanionCourierController.isActive(companion), "no seeds anywhere in storage means nothing to deliver");
            AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow().setItem(0, new ItemStack(Items.WHEAT_SEEDS, 4));
            helper.assertTrue(CompanionCourierController.isActive(companion), "seeds in the storehouse make the rule deliverable");
            helper.assertValueEqual(companion.getCourierState().amount(), 16, "the task asks for the whole shortfall even if the storehouse holds less");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void courierHaulsAChestBesideAMarkerAsSiteOutputAndRespectsTheCollectToggle(GameTestHelper helper) {
        CompanionEntity courier = setUpHomeCourier(helper);
        BlockPos siteChest = helper.absolutePos(new BlockPos(6, 2, 7));
        BlockPos fieldMarker = helper.absolutePos(new BlockPos(8, 2, 8));
        BlockPos storeMarker = helper.absolutePos(new BlockPos(12, 2, 2));
        BlockPos storeChest = helper.absolutePos(new BlockPos(13, 2, 2));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeChest(helper, siteChest).setItem(0, new ItemStack(Items.COBBLESTONE, 20));
            placeFieldMarker(helper, fieldMarker);
            WorkSiteMarkerBlockEntity field = markerAt(helper, fieldMarker);
            field.setPlacedBy(courier.getOwnerUUID());
            field.setCategory(WorkJob.FARMING);
            placeStorehouse(helper, courier, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            helper.assertTrue(CompanionCourierController.isActive(courier), "loose cobblestone in a chest within 4 blocks of a job marker is that site's output to haul");
            CompanionCourierState state = courier.getCourierState();
            helper.assertValueEqual(state.taskKind(), CompanionCourierState.TaskKind.HAUL, "the task is a haul");
            helper.assertValueEqual(state.sitePos(), fieldMarker, "the haul belongs to the field");
            CompanionCourierController.debugReset(courier);

            courier.setWorkJobSettings(WorkJob.COURIER, new WorkJobSettings(0, new int[0], new boolean[] {false}));
            helper.assertFalse(CompanionCourierController.isActive(courier), "with Collect Site Chests off the courier only delivers stock rules");

            courier.setWorkJobSettings(WorkJob.COURIER, new WorkJobSettings(0, new int[0], new boolean[] {true}));
            AssignedStorage.resolveContainerAt(helper.getLevel(), siteChest).orElseThrow().setItem(0, new ItemStack(Items.WHEAT_SEEDS, 20));
            helper.assertFalse(CompanionCourierController.isActive(courier), "a chest holding only Never Collect items is not a haul");
            WorkSiteMarkerBlockEntity storehouse = markerAt(helper, storeMarker);
            storehouse.setNeverCollect(Set.of());
            helper.assertTrue(CompanionCourierController.isActive(courier), "clearing the storehouse's list makes the seeds fair game");
            CompanionCourierController.debugReset(courier);

            helper.getLevel().setBlockAndUpdate(fieldMarker, Blocks.AIR.defaultBlockState());
            helper.assertFalse(CompanionCourierController.isActive(courier), "without a marker the same chest belongs to nobody and is left alone");

            CompoundTag saved = storehouse.saveWithoutMetadata(helper.getLevel().registryAccess());
            WorkSiteMarkerBlockEntity reloaded = new WorkSiteMarkerBlockEntity(storeMarker, storehouse.getBlockState());
            reloaded.loadCustomOnly(saved, helper.getLevel().registryAccess());
            helper.assertTrue(reloaded.neverCollect().isEmpty(), "the emptied list survives save and load");
            WorkSiteMarkerBlockEntity fresh = new WorkSiteMarkerBlockEntity(storeMarker, storehouse.getBlockState());
            helper.assertTrue(fresh.neverCollect().contains(BuiltInRegistries.ITEM.getKey(Items.OAK_SAPLING)), "a fresh storehouse starts with saplings on the list");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void courierHaulsSiteChestOutputToTheStorehouseButLeavesStockAndNeverCollectItems(GameTestHelper helper) {
        CompanionEntity courier = setUpHomeCourier(helper);
        BlockPos fieldMarker = helper.absolutePos(new BlockPos(8, 2, 8));
        BlockPos fieldChest = helper.absolutePos(new BlockPos(9, 2, 8));
        BlockPos secondMarker = helper.absolutePos(new BlockPos(10, 2, 3));
        BlockPos storeMarker = helper.absolutePos(new BlockPos(12, 2, 2));
        BlockPos storeChest = helper.absolutePos(new BlockPos(13, 2, 2));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeStockedSite(helper, courier, fieldMarker, Items.WHEAT_SEEDS, 16);
            Container chest = placeChest(helper, fieldChest);
            chest.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 16));
            chest.setItem(1, new ItemStack(Items.WHEAT, 20));
            chest.setItem(2, new ItemStack(Items.OAK_SAPLING, 5));
            placeStorehouse(helper, courier, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            WorkSiteMarkerBlockEntity field = markerAt(helper, fieldMarker);
            WorkSiteMarkerBlockEntity storehouse = markerAt(helper, storeMarker);
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), fieldChest).orElseThrow();
            Container store = AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow();

            helper.assertTrue(CompanionCourierController.isActive(courier), "wheat beside a field with a seed rule is output to haul");
            CompanionCourierState state = courier.getCourierState();
            helper.assertValueEqual(state.taskKind(), CompanionCourierState.TaskKind.HAUL, "a stocked site with nothing missing yields a haul, not a delivery");
            helper.assertValueEqual(state.sitePos(), fieldMarker, "the haul belongs to the field");
            helper.assertValueEqual(state.chestVisit().currentTarget(), fieldChest, "the pickup goes to the field's chest");
            helper.assertTrue(field.isHaulClaimedByAnother(UUID.randomUUID(), helper.getLevel().getGameTime()), "the site is claimed for hauling while the trip runs");

            int ticks = runCourierUntilIdle(courier, fieldChest, 300);
            helper.assertTrue(ticks < 300, "the haul should finish");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.WHEAT), 20, "the wheat lands in the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.WHEAT), 0, "the field's chest is emptied of it");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.WHEAT_SEEDS), 16, "the stock rule's seeds stay beside the field");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.OAK_SAPLING), 5, "saplings stay because of the storehouse's Never Collect list");
            helper.assertFalse(AssignedStorage.hasInCargo(courier, Items.WHEAT), "nothing is left in the courier's cargo");
            helper.assertFalse(field.isHaulClaimedByAnother(UUID.randomUUID(), helper.getLevel().getGameTime()), "the site claim is released afterwards");
            helper.assertFalse(CompanionCourierController.isActive(courier), "nothing loose is left beside the field");

            storehouse.setNeverCollect(Set.of());
            helper.assertTrue(CompanionCourierController.isActive(courier), "clearing Never Collect makes the saplings haulable");
            ticks = runCourierUntilIdle(courier, fieldChest, 300);
            helper.assertTrue(ticks < 300, "the sapling haul should finish");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.OAK_SAPLING), 5, "the saplings follow the wheat to the storehouse");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.WHEAT_SEEDS), 16, "the stock rule alone still protects the seeds");
            helper.assertFalse(CompanionCourierController.isActive(courier), "only protected stock remains");

            field.setStockRules(List.of());
            helper.assertTrue(CompanionCourierController.isActive(courier), "without the rule or the list the seeds are output like anything else");
            helper.assertValueEqual(courier.getCourierState().taskKind(), CompanionCourierState.TaskKind.HAUL, "and they leave by haul");
            CompanionCourierController.debugReset(courier);
            field.setStockRules(List.of(bill(Items.WHEAT_SEEDS, CraftingBill.Mode.UNTIL_HAVE, 16)));

            placeFieldMarker(helper, secondMarker);
            WorkSiteMarkerBlockEntity second = markerAt(helper, secondMarker);
            second.setPlacedBy(courier.getOwnerUUID());
            second.setCategory(WorkJob.FARMING);
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 2, () -> {
            helper.assertTrue(
                    markerAt(helper, secondMarker).siteContainerPositions(helper.getLevel(), helper.getLevel().getGameTime()).contains(storeChest),
                    "the second marker's box reaches the storehouse chest"
            );
            helper.assertFalse(CompanionCourierController.isActive(courier), "a storehouse chest inside a job marker's box is never hauled as that site's output");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void courierHaulsRatherThanDeliversToAFullSiteChest(GameTestHelper helper) {
        CompanionEntity courier = setUpHomeCourier(helper);
        BlockPos fieldMarker = helper.absolutePos(new BlockPos(8, 2, 8));
        BlockPos fieldChest = helper.absolutePos(new BlockPos(9, 2, 8));
        BlockPos storeMarker = helper.absolutePos(new BlockPos(12, 2, 2));
        BlockPos storeChest = helper.absolutePos(new BlockPos(13, 2, 2));

        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK, () -> {
            placeStockedSite(helper, courier, fieldMarker, Items.WHEAT_SEEDS, 16);
            Container chest = placeChest(helper, fieldChest);
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                chest.setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            placeStorehouse(helper, courier, storeMarker, 3, 3, 3);
            placeChest(helper, storeChest).setItem(0, new ItemStack(Items.WHEAT_SEEDS, 64));
        });
        helper.runAfterDelay(WORKSHOP_PLACEMENT_TICK + 1, () -> {
            Container chest = AssignedStorage.resolveContainerAt(helper.getLevel(), fieldChest).orElseThrow();
            Container store = AssignedStorage.resolveContainerAt(helper.getLevel(), storeChest).orElseThrow();

            helper.assertTrue(CompanionCourierController.isActive(courier), "a full site chest of dirt is still work");
            CompanionCourierState state = courier.getCourierState();
            helper.assertValueEqual(state.taskKind(), CompanionCourierState.TaskKind.HAUL, "a rule whose chest has no room is skipped, so the dirt is hauled first");
            int ticks = runCourierUntilIdle(courier, fieldChest, 300);
            helper.assertTrue(ticks < 300, "the haul should finish");
            helper.assertValueEqual(AssignedStorage.countItem(store, Items.DIRT), CompanionCourierController.MAX_HAUL_STACKS_PER_TRIP * 64, "one trip's worth of dirt reaches the storehouse");

            helper.assertTrue(CompanionCourierController.isActive(courier), "with room freed the seed rule is deliverable");
            helper.assertValueEqual(state.taskKind(), CompanionCourierState.TaskKind.DELIVERY, "the delivery comes before any further hauling");
            ticks = runCourierUntilIdle(courier, fieldChest, 300);
            helper.assertTrue(ticks < 300, "the delivery should finish");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.WHEAT_SEEDS), 16, "the seeds are delivered into the freed slots");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void hostileMobsGainTheCompanionTargetingGoalOnJoin(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);

        boolean hasCompanionTarget = zombie.targetSelector.getAvailableGoals().stream()
                .anyMatch(goal -> goal.getGoal() instanceof TargetCompanionGoal);
        helper.assertTrue(hasCompanionTarget, "expected a hostile mob joining the level to gain a TargetCompanionGoal");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void neutralMobsDoNotGainTheCompanionTargetingGoal(GameTestHelper helper) {
        BlockPos endermanPos = helper.absolutePos(new BlockPos(2, 2, 2));
        Mob enderman = EntityType.ENDERMAN.create(helper.getLevel());
        helper.assertTrue(enderman != null, "enderman entity creation failed");
        enderman.setPos(endermanPos.getX() + 0.5, endermanPos.getY(), endermanPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(enderman);

        BlockPos piglinPos = helper.absolutePos(new BlockPos(4, 2, 2));
        Mob zombifiedPiglin = EntityType.ZOMBIFIED_PIGLIN.create(helper.getLevel());
        helper.assertTrue(zombifiedPiglin != null, "zombified piglin entity creation failed");
        zombifiedPiglin.setPos(piglinPos.getX() + 0.5, piglinPos.getY(), piglinPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombifiedPiglin);

        boolean endermanHasCompanionTarget = enderman.targetSelector.getAvailableGoals().stream()
                .anyMatch(goal -> goal.getGoal() instanceof TargetCompanionGoal);
        boolean piglinHasCompanionTarget = zombifiedPiglin.targetSelector.getAvailableGoals().stream()
                .anyMatch(goal -> goal.getGoal() instanceof TargetCompanionGoal);
        helper.assertFalse(endermanHasCompanionTarget, "an Enderman is neutral until provoked and must not proactively hunt companions");
        helper.assertFalse(piglinHasCompanionTarget, "a Zombified Piglin is neutral until provoked and must not proactively hunt companions");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void movementRestrictionWidensToChaseAFarCombatTargetAndReverts(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setHomeRadius(16);

        companion.aiStep();
        helper.assertValueEqual((int) companion.getRestrictRadius(), 16, "baseline home radius with no target");

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(home.getX() + 0.5 + 25, home.getY(), home.getZ() + 0.5);
        companion.setTarget(zombie);
        companion.aiStep();
        helper.assertTrue(
                companion.getRestrictRadius() > 16,
                "expected the restriction to widen to let the companion reach a target beyond its normal radius"
        );
        helper.assertTrue(
                companion.isWithinRestriction(zombie.blockPosition()), "the widened restriction should actually cover the target's position"
        );

        companion.setTarget(null);
        companion.aiStep();
        helper.assertValueEqual((int) companion.getRestrictRadius(), 16, "the restriction should revert once combat ends");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void movementRestrictionWideningIsBoundedAndSkippedWhenPassive(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        companion.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        companion.setHomePos(home, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setHomeRadius(16);

        Mob farZombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(farZombie != null, "zombie entity creation failed");
        farZombie.setPos(home.getX() + 0.5 + 500, home.getY(), home.getZ() + 0.5);
        companion.setTarget(farZombie);
        companion.aiStep();
        helper.assertTrue(
                companion.getRestrictRadius() < 500, "an extremely distant target must not widen the restriction to cover the full distance"
        );

        companion.setStance(CombatStance.PASSIVE);
        companion.aiStep();
        helper.assertValueEqual((int) companion.getRestrictRadius(), 16, "a Passive companion should never widen its restriction to chase anything");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void allyCompanionsJoinAFightAgainstTheSameAttacker(GameTestHelper helper) {
        CompanionEntity first = createCompanion(helper);
        CompanionEntity second = createCompanion(helper);
        first.setOwnerUUID(UUID.randomUUID());
        first.setTame(true, false);
        second.setOwnerUUID(first.getOwnerUUID());
        second.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        first.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        second.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(first);
        helper.getLevel().addFreshEntity(second);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        first.setTarget(zombie);

        CompanionAssistAllyGoal assistGoal = new CompanionAssistAllyGoal(second);
        helper.assertTrue(assistGoal.canUse(), "expected the second companion to notice its ally's fight and want to join in");
        assistGoal.start();
        helper.assertTrue(second.getTarget() == zombie, "expected the second companion to target the same attacker as its ally");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nonAlliedCompanionsDoNotAssistEachOther(GameTestHelper helper) {
        CompanionEntity first = createCompanion(helper);
        CompanionEntity second = createCompanion(helper);
        first.setOwnerUUID(UUID.randomUUID());
        first.setTame(true, false);
        second.setOwnerUUID(UUID.randomUUID());
        second.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        first.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        second.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(first);
        helper.getLevel().addFreshEntity(second);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        first.setTarget(zombie);

        CompanionAssistAllyGoal assistGoal = new CompanionAssistAllyGoal(second);
        helper.assertFalse(assistGoal.canUse(), "companions with different owners must never assist each other");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void passiveCompanionsDoNotAssistAllies(GameTestHelper helper) {
        CompanionEntity first = createCompanion(helper);
        CompanionEntity second = createCompanion(helper);
        first.setOwnerUUID(UUID.randomUUID());
        first.setTame(true, false);
        second.setOwnerUUID(first.getOwnerUUID());
        second.setTame(true, false);
        second.setStance(CombatStance.PASSIVE);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        first.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        second.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(first);
        helper.getLevel().addFreshEntity(second);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        first.setTarget(zombie);

        CompanionAssistAllyGoal assistGoal = new CompanionAssistAllyGoal(second);
        helper.assertFalse(assistGoal.canUse(), "a Passive companion must never join an ally's fight");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionAssistAllyGoalThrottlesRepeatedScans(GameTestHelper helper) {
        CompanionEntity first = createCompanion(helper);
        CompanionEntity second = createCompanion(helper);
        first.setOwnerUUID(UUID.randomUUID());
        first.setTame(true, false);
        second.setOwnerUUID(first.getOwnerUUID());
        second.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        first.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        second.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(first);
        helper.getLevel().addFreshEntity(second);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        first.setTarget(zombie);

        CompanionAssistAllyGoal assistGoal = new CompanionAssistAllyGoal(second);
        helper.assertTrue(assistGoal.canUse(), "the first call, on a fresh throttle, must still scan and find the fight");
        helper.assertFalse(assistGoal.canUse(),
                "an immediately-repeated call within the same throttle window must be skipped without re-scanning, even though the underlying fight is still there to find - this is what actually makes the throttle effective, not just present");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fourCompanionsFightingALargeZombieHordeThrottleAllyScanning(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(24, 0, 24))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }

        UUID ownerId = UUID.randomUUID();
        BlockPos center = helper.absolutePos(new BlockPos(12, 2, 12));
        BlockPos[] companionOffsets = {
                new BlockPos(-2, 0, -2), new BlockPos(2, 0, -2), new BlockPos(-2, 0, 2), new BlockPos(2, 0, 2)
        };
        List<CompanionEntity> companions = new ArrayList<>();
        for (BlockPos offset : companionOffsets) {
            CompanionEntity companion = createCompanion(helper);
            companion.setOwnerUUID(ownerId);
            companion.setTame(true, false);
            companion.setStance(CombatStance.REACTIVE);
            companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            BlockPos spawnPos = center.offset(offset.getX(), 0, offset.getZ());
            companion.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(companion);
            companions.add(companion);
        }

        int zombieCount = 20;
        List<Mob> zombies = new ArrayList<>();
        for (int i = 0; i < zombieCount; i++) {
            Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(zombie != null, "zombie entity creation failed");
            double angle = (2.0 * Math.PI * i) / zombieCount;
            double radius = 8.0 + (i % 3);
            zombie.setPos(center.getX() + 0.5 + Math.cos(angle) * radius, center.getY(), center.getZ() + 0.5 + Math.sin(angle) * radius);
            helper.getLevel().addFreshEntity(zombie);
            zombie.setTarget(companions.get(i % companions.size()));
            zombies.add(zombie);
        }

        helper.runAfterDelay(100, () -> {
            long scans = companions.stream().mapToLong(DropzoneGameTests::assistAllyScans).sum();
            helper.assertTrue(scans <= 50L,
                    "expected the throttled Assist Ally scan to fire nowhere near once per companion per tick even with 4 companions and a "
                            + zombieCount + "-zombie horde in combat for 100 ticks, but it fired " + scans + " times");

            long companionsWithATarget = companions.stream().filter(companion -> companion.getTarget() != null).count();
            long zombiesEngaged = zombies.stream().filter(zombie -> !zombie.isAlive() || zombie.getHealth() < zombie.getMaxHealth()).count();
            helper.assertTrue(companionsWithATarget > 0 || zombiesEngaged > 0,
                    "expected real combat to have happened over 100 ticks - no companion ever held a target and no zombie took damage");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void targetReachabilityReplacementSearchIsCappedAgainstAVisibleUnreachableCrowd(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(30, 0, 30))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }
        for (int x = 7; x <= 23; x++) {
            for (int z = 7; z <= 23; z++) {
                boolean onIsland = x >= 13 && x <= 17 && z >= 13 && z <= 17;
                if (!onIsland) {
                    helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.AIR.defaultBlockState());
                }
            }
        }

        BlockPos penCenter = helper.absolutePos(new BlockPos(15, 2, 15));
        CompanionEntity companion = createCompanion(helper);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        companion.setPos(penCenter.getX() + 0.5, penCenter.getY(), penCenter.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);

        int candidateCount = 9;
        List<Mob> candidates = new ArrayList<>();
        for (int i = 0; i < candidateCount; i++) {
            Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(zombie != null, "zombie entity creation failed");
            double angle = (2.0 * Math.PI * i) / candidateCount;
            double radius = 13.0;
            zombie.setPos(penCenter.getX() + 0.5 + Math.cos(angle) * radius, penCenter.getY(), penCenter.getZ() + 0.5 + Math.sin(angle) * radius);
            helper.getLevel().addFreshEntity(zombie);
            candidates.add(zombie);
        }

        Mob currentTarget = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(currentTarget != null, "zombie entity creation failed");
        currentTarget.setPos(penCenter.getX() + 0.5, penCenter.getY(), penCenter.getZ() - 13.5);
        helper.getLevel().addFreshEntity(currentTarget);

        for (Mob candidate : candidates) {
            helper.assertTrue(companion.getSensing().hasLineOfSight(candidate),
                    "test setup: every candidate must be visible across the open moat");
        }
        Path pathAcrossTheMoat = companion.getNavigation().createPath(candidates.get(0), 0);
        helper.assertTrue(pathAcrossTheMoat == null || !pathAcrossTheMoat.canReach(),
                "test setup: the moat must actually block a real path across, not just look wide");

        CompanionTargetReachabilityGoal.resetReplacementChecksPerformed();
        CompanionTargetReachabilityGoal reachabilityGoal = new CompanionTargetReachabilityGoal(companion);
        Monster replacement = reachabilityGoal.findReachableReplacement(currentTarget);

        helper.assertTrue(replacement == null, "expected no reachable replacement to be found - every candidate is across the moat");
        helper.assertValueEqual(CompanionTargetReachabilityGoal.replacementChecksPerformed(), 8L,
                "expected the search to stop at the cap (8) rather than running a real pathfind against all "
                        + candidateCount + " visible-but-unreachable candidates");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void kitingReachabilityRefreshIsPhaseStaggeredAcrossASwarmedGroupOfCompanions(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(26, 0, 20))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }

        int companionCount = 12;
        int idBase = 50_000_000;
        BlockPos[] chaserOffsets = {new BlockPos(1, 0, 0), new BlockPos(-1, 0, 0), new BlockPos(0, 0, 1)};
        List<CompanionEntity> companions = new ArrayList<>();
        List<CompanionKitingGoal> kitingGoals = new ArrayList<>();
        for (int i = 0; i < companionCount; i++) {
            CompanionEntity companion = createCompanion(helper);
            companion.setId(idBase + i);
            BlockPos spawnPos = helper.absolutePos(new BlockPos(4 + (i % 4) * 6, 2, 4 + (i / 4) * 6));
            companion.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
            companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            helper.getLevel().addFreshEntity(companion);
            companion.setOnGround(true);

            Mob primaryTarget = null;
            for (BlockPos chaserOffset : chaserOffsets) {
                Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
                helper.assertTrue(zombie != null, "zombie entity creation failed");
                BlockPos zombiePos = spawnPos.offset(chaserOffset);
                zombie.setPos(zombiePos.getX() + 0.5, zombiePos.getY(), zombiePos.getZ() + 0.5);
                zombie.setNoAi(true);
                zombie.setInvulnerable(true);
                helper.getLevel().addFreshEntity(zombie);
                zombie.setTarget(companion);
                if (primaryTarget == null) {
                    primaryTarget = zombie;
                }
            }
            companion.setTarget(primaryTarget);
            companions.add(companion);
            kitingGoals.add(new CompanionKitingGoal(companion));
        }

        int warmupTick = 2;
        int checkTicks = 62;
        int[] maxRefreshesInOneTick = {0};
        for (int t = warmupTick; t <= checkTicks; t++) {
            boolean isWarmupTick = t == warmupTick;
            boolean isFinalTick = t == checkTicks;
            helper.runAfterDelay(t, () -> {
                int refreshedThisTick = 0;
                for (int i = 0; i < companionCount; i++) {
                    CompanionEntity companion = companions.get(i);
                    companion.setDeltaMovement(Vec3.ZERO);
                    companion.setOnGround(true);
                    CompanionKitingGoal goal = kitingGoals.get(i);
                    goal.canUse();
                    if (goal.refreshedOnLastCheck()) {
                        refreshedThisTick++;
                    }
                }
                if (isWarmupTick) {
                    helper.assertTrue(refreshedThisTick == companionCount,
                            "test setup: every companion's very first reachability check should refresh unconditionally regardless of phase, but only "
                                    + refreshedThisTick + "/" + companionCount + " did");
                    return;
                }
                if (refreshedThisTick > maxRefreshesInOneTick[0]) {
                    maxRefreshesInOneTick[0] = refreshedThisTick;
                }
                if (isFinalTick) {
                    helper.assertTrue(maxRefreshesInOneTick[0] <= 2,
                            "expected the phase-staggered kiting reachability refresh to spread " + companionCount
                                    + " simultaneously-swarmed companions across the throttle's own 10-tick window "
                                    + "(at most 2 ever sharing a tick, since these ids span exactly ten distinct phases), but "
                                    + maxRefreshesInOneTick[0] + " companions refreshed on the same tick");
                    helper.succeed();
                }
            });
        }
    }

    private static final int KITING_LOOK_AHEAD_TICKS = 30;
    private static final int KITING_LOOK_AHEAD_MAX_LOOKUPS = 60;

    @GameTest(template = "empty")
    public static void kitingLookAheadCostsFewPathTypeLookupsPerTick(GameTestHelper helper) {
        layStoneFloor(helper);
        BlockPos standingPos = helper.absolutePos(new BlockPos(12, 2, 12));
        CompanionEntity companion = spawnSwordCompanionWithoutAi(helper, standingPos);
        List<Mob> chasers = spawnChasersTargeting(helper, companion,
                standingPos.getCenter().add(1.5, -0.5, 1.5),
                standingPos.getCenter().add(-1.5, -0.5, 1.5),
                standingPos.getCenter().add(0.0, -0.5, 2.0));
        companion.setTarget(chasers.get(0));

        CompanionKitingGoal goal = new CompanionKitingGoal(companion);
        helper.assertTrue(goal.canUse(), "test setup: three adjacent chasers must put the companion in a swarm");
        goal.start();
        CompanionNodeEvaluator evaluator = (CompanionNodeEvaluator) companion.getNavigation().getNodeEvaluator();
        int[] lookupsBefore = {evaluator.uncachedPathTypeLookups()};
        for (int t = 1; t <= KITING_LOOK_AHEAD_TICKS; t++) {
            boolean isFinalTick = t == KITING_LOOK_AHEAD_TICKS;
            helper.runAfterDelay(t, () -> {
                companion.setDeltaMovement(Vec3.ZERO);
                companion.setOnGround(true);
                goal.tick();
                if (isFinalTick) {
                    int lookups = evaluator.uncachedPathTypeLookups() - lookupsBefore[0];
                    helper.assertTrue(lookups <= KITING_LOOK_AHEAD_MAX_LOOKUPS,
                            "expected the strafe look-ahead to cost at most " + KITING_LOOK_AHEAD_MAX_LOOKUPS
                                    + " path-type lookups over " + KITING_LOOK_AHEAD_TICKS
                                    + " ticks of kiting on an open floor, but it cost " + lookups);
                    helper.succeed();
                }
            });
        }
    }

    private static CompanionEntity spawnSwordCompanionWithoutAi(GameTestHelper helper, BlockPos standingPos) {
        CompanionEntity companion = createCompanion(helper);
        companion.setPos(standingPos.getX() + 0.5, standingPos.getY(), standingPos.getZ() + 0.5);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        companion.setNoAi(true);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static List<Mob> spawnChasersTargeting(GameTestHelper helper, CompanionEntity companion, Vec3... positions) {
        return spawnChasersTargeting(helper, companion, true, positions);
    }

    private static void makeDurable(Mob mob) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
        mob.setHealth(200.0F);
    }

    private static List<Mob> spawnChasersTargeting(GameTestHelper helper, CompanionEntity companion, boolean invulnerable, Vec3... positions) {
        return spawnChasersTargeting(helper, companion, EntityType.ZOMBIE, invulnerable, positions);
    }

    private static List<Mob> spawnChasersTargeting(GameTestHelper helper, CompanionEntity companion, EntityType<? extends Monster> type,
            boolean invulnerable, Vec3... positions) {
        List<Mob> chasers = new ArrayList<>();
        for (Vec3 position : positions) {
            Mob chaser = type.create(helper.getLevel());
            helper.assertTrue(chaser != null, type + " entity creation failed");
            chaser.setPos(position.x, position.y, position.z);
            chaser.setNoAi(true);
            chaser.setInvulnerable(invulnerable);
            chaser.setPersistenceRequired();
            helper.getLevel().addFreshEntity(chaser);
            chaser.setTarget(companion);
            chasers.add(chaser);
        }
        return chasers;
    }

    private static void layStoneFloor(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 24, 24);
    }

    private static Vec3[] ringAround(CompanionEntity companion, double radius, double... bearingsDegrees) {
        Vec3[] positions = new Vec3[bearingsDegrees.length];
        for (int i = 0; i < bearingsDegrees.length; i++) {
            double radians = Math.toRadians(bearingsDegrees[i]);
            positions[i] = companion.position().add(Math.cos(radians) * radius, 0.0D, Math.sin(radians) * radius);
        }
        return positions;
    }

    private static double angularDistance(double a, double b) {
        return Math.abs(Mth.wrapDegrees(a - b));
    }

    @GameTest(template = "empty")
    public static void kitingRunsThroughTheWidestGapWhenSurrounded(GameTestHelper helper) {
        layStoneFloor(helper);
        BlockPos standingPos = helper.absolutePos(new BlockPos(12, 2, 12));
        CompanionEntity companion = spawnSwordCompanionWithoutAi(helper, standingPos);
        List<Mob> chasers = spawnChasersTargeting(helper, companion,
                ringAround(companion, 2.5D, 0.0D, 60.0D, 120.0D, 180.0D, 300.0D));
        companion.setTarget(chasers.get(0));

        CompanionKitingGoal goal = new CompanionKitingGoal(companion);
        helper.assertTrue(goal.canUse(), "test setup: five chasers in reach must put the companion in a swarm");
        goal.start();
        helper.runAfterDelay(1, () -> {
            companion.setOnGround(true);
            goal.tick();
            helper.assertValueEqual(goal.pace(), CompanionKitingGoal.Pace.RUN, "pace while surrounded");
            double bearing = goal.headingBearingDegrees();
            helper.assertTrue(angularDistance(bearing, 240.0D) <= 15.0D,
                    "expected the escape heading to bisect the widest gap, between the chasers at 180 and 300 degrees, "
                            + "so about 240 degrees, but it was " + bearing);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void kitingBacksOffInsideTwoBlocksHoldsBeyondAndStrikesAtItsOwnReach(GameTestHelper helper) {
        layStoneFloor(helper);
        BlockPos standingPos = helper.absolutePos(new BlockPos(12, 2, 12));
        CompanionEntity companion = spawnSwordCompanionWithoutAi(helper, standingPos);
        List<Mob> chasers = spawnChasersTargeting(helper, companion, ringAround(companion, 1.8D, 90.0D));
        chasers.addAll(spawnChasersTargeting(helper, companion, ringAround(companion, 2.4D, 60.0D, 120.0D)));
        Mob frontRunner = chasers.get(0);
        companion.setTarget(frontRunner);

        CompanionKitingGoal goal = new CompanionKitingGoal(companion);
        helper.assertTrue(goal.canUse(), "test setup: three chasers in reach must put the companion in a swarm");
        helper.assertTrue(goal.strikeRange() > 2.5D,
                "test setup: the strike range must exceed a zombie's reach, but it is " + goal.strikeRange());
        goal.start();
        helper.runAfterDelay(1, () -> {
            companion.setOnGround(true);
            goal.tick();
            helper.assertValueEqual(goal.pace(), CompanionKitingGoal.Pace.WALK, "pace with one chaser inside the back-off distance");
            double bearing = goal.headingBearingDegrees();
            helper.assertTrue(angularDistance(bearing, 270.0D) <= 25.0D,
                    "expected to back straight away from a pack centred at 90 degrees, so about 270 degrees, "
                            + "but the heading was " + bearing);
            for (Mob chaser : chasers) {
                chaser.setPos(chaser.getX(), chaser.getY(), chaser.getZ() + 1.5D);
            }
        });
        helper.runAfterDelay(5, () -> {
            companion.setOnGround(true);
            goal.tick();
            helper.assertValueEqual(goal.pace(), CompanionKitingGoal.Pace.HOLD, "pace once every chaser is beyond the release distance");
            helper.assertFalse(hasStruck(companion), "no swing while every chaser is beyond the strike range");
            frontRunner.setPos(frontRunner.getX(), frontRunner.getY(), frontRunner.getZ() - 0.8D);
        });
        helper.runAfterDelay(20, () -> {
            companion.setOnGround(true);
            helper.assertTrue(companion.isAttackReady(), "test setup: the attack cooldown must have elapsed");
            goal.tick();
            helper.assertTrue(hasStruck(companion),
                    "expected a swing at the chaser 2.5 blocks away, inside the companion's reach and outside a zombie's");
            helper.succeed();
        });
    }

    private static boolean hasStruck(CompanionEntity companion) {
        return companion.swinging || CompanionCombat.integration().isWindingUp(companion);
    }

    @GameTest(template = "empty")
    public static void kitingLookAheadAcceptsAOneBlockStepBehindTheCompanion(GameTestHelper helper) {
        layStoneFloor(helper);
        BlockPos ledgeOrigin = helper.absolutePos(new BlockPos(0, 2, 0));
        for (BlockPos ledgePos : BlockPos.betweenClosed(ledgeOrigin, ledgeOrigin.offset(24, 0, 10))) {
            helper.getLevel().setBlockAndUpdate(ledgePos, Blocks.STONE.defaultBlockState());
        }
        BlockPos standingPos = helper.absolutePos(new BlockPos(12, 2, 12));
        CompanionEntity companion = spawnSwordCompanionWithoutAi(helper, standingPos);
        List<Mob> chasers = spawnChasersTargeting(helper, companion, ringAround(companion, 2.0D, 60.0D, 90.0D, 120.0D));
        companion.setTarget(chasers.get(0));

        CompanionKitingGoal goal = new CompanionKitingGoal(companion);
        helper.assertTrue(goal.canUse(), "test setup: three chasers in reach must put the companion in a swarm");
        goal.start();
        helper.runAfterDelay(1, () -> {
            companion.setOnGround(true);
            goal.tick();
            helper.assertTrue(goal.pace() != CompanionKitingGoal.Pace.HOLD,
                    "expected the companion to move with three chasers two blocks away, but the pace was HOLD");
            double bearing = goal.headingBearingDegrees();
            helper.assertTrue(angularDistance(bearing, 270.0D) <= 15.0D,
                    "expected the look-ahead to accept the one-block step up behind the companion and keep the straight-back "
                            + "heading of about 270 degrees, but it was " + bearing);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void threatScansAreSharedBetweenGoalsWithinOneTick(GameTestHelper helper) {
        layStoneFloor(helper);
        BlockPos standingPos = helper.absolutePos(new BlockPos(12, 2, 12));
        CompanionEntity companion = spawnSwordCompanionWithoutAi(helper, standingPos);
        spawnChasersTargeting(helper, companion,
                companion.position().add(4.0D, 0.0D, 0.0D),
                companion.position().add(10.0D, 0.0D, 0.0D));

        CompanionThreatSensor.resetEntityScansPerformed();
        List<CompanionThreatSensor.ThreatReading> wide = new CompanionThreatSensor(companion).scanThreats(24.0D);
        List<CompanionThreatSensor.ThreatReading> narrow = new CompanionThreatSensor(companion).scanThreats(6.0D);
        helper.assertTrue(wide.size() >= 2, "test setup: the wide scan must see both zombies, but saw " + wide.size());
        helper.assertValueEqual(narrow.size(), 1, "zombies within the narrow radius, filtered from the shared wide scan");
        helper.assertValueEqual(CompanionThreatSensor.entityScansPerformed(), 1L, "entity scans for two sensors asking in the same tick");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void emergencyRetreatDoesNotSampleAnEscapeWhileAirborneAndStillTrapsAtTheDeadline(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(24, 0, 24))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }

        BlockPos standingPos = helper.absolutePos(new BlockPos(12, 2, 12));
        CompanionEntity companion = spawnLowHealthCompanionWithBread(helper, standingPos, true);
        List<Mob> zombies = spawnIdleZombiesBeside(helper, standingPos, 3);
        companion.setTarget(zombies.get(0));
        CompanionEmergencyRetreatGoal retreat = emergencyRetreatGoalOf(helper, companion);

        float lowHealth = companion.getHealth();
        for (int t = 1; t < 60; t++) {
            helper.runAfterDelay(t, () -> companion.setHealth(lowHealth));
        }
        helper.runAfterDelay(60, () -> {
            helper.assertFalse(companion.onGround(), "test setup: the companion must still be hovering above the floor, not standing on it");
            helper.assertValueEqual(retreat.fleeSamplesPerformed(), 0L,
                    "expected no escape sampling at all while the navigation cannot start a path, but the goal sampled "
                            + retreat.fleeSamplesPerformed() + " times");
            helper.assertTrue(companion.isAggressive(),
                    "expected the companion to have declared itself trapped at the " + CompanionEmergencyRetreatGoal.FLEE_DEADLINE_TICKS
                            + "-tick deadline and to be healing in place");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void emergencyRetreatStopsSamplingOnceWalledInAndStillHeals(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(30, 0, 30))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }
        for (int x = 11; x <= 19; x++) {
            for (int z = 11; z <= 19; z++) {
                boolean onWall = x == 11 || x == 19 || z == 11 || z == 19;
                if (!onWall) {
                    continue;
                }
                for (int y = 2; y <= 4; y++) {
                    helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, y, z)), Blocks.STONE.defaultBlockState());
                }
            }
        }

        BlockPos standingPos = helper.absolutePos(new BlockPos(15, 2, 15));
        CompanionEntity companion = spawnLowHealthCompanionWithBread(helper, standingPos, false);
        List<Mob> zombies = spawnIdleZombiesBeside(helper, standingPos, 3);
        companion.setTarget(zombies.get(0));
        CompanionEmergencyRetreatGoal retreat = emergencyRetreatGoalOf(helper, companion);

        boolean[] healedOnce = {false};
        for (int t = 1; t < 160; t++) {
            helper.runAfterDelay(t, () -> {
                if (!healedOnce[0] && companion.getInventory().getItem(0).getCount() < 3) {
                    healedOnce[0] = true;
                    companion.setHealth(companion.getMaxHealth());
                }
            });
        }
        helper.runAfterDelay(160, () -> {
            helper.assertTrue(healedOnce[0], "expected the walled-in retreat to give up on fleeing and eat one bread within 160 ticks");
            BlockPos where = companion.blockPosition();
            helper.assertTrue(Math.abs(where.getX() - standingPos.getX()) <= 3 && Math.abs(where.getZ() - standingPos.getZ()) <= 3,
                    "test setup: the companion must not have left the walled arena, but it is at " + where);
            long budget = 1L + CompanionEmergencyRetreatGoal.MAX_HEAL_RETREATS;
            helper.assertTrue(retreat.fleeSamplesPerformed() <= budget,
                    "expected one escape sample for the flee plus at most " + CompanionEmergencyRetreatGoal.MAX_HEAL_RETREATS
                            + " while healing, but the walled-in goal sampled " + retreat.fleeSamplesPerformed() + " times");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void emergencyRetreatStillFleesAcrossOpenGroundWithinItsSampleBudget(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(31, 0, 31))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }

        BlockPos standingPos = helper.absolutePos(new BlockPos(15, 2, 15));
        CompanionEntity companion = spawnLowHealthCompanionWithBread(helper, standingPos, false);
        List<Mob> zombies = spawnIdleZombiesBeside(helper, standingPos, 3);
        companion.setTarget(zombies.get(0));
        CompanionEmergencyRetreatGoal retreat = emergencyRetreatGoalOf(helper, companion);

        Vec3 startPosition = companion.position();
        double[] farthestDistanceSqr = {0.0D};
        boolean[] healedOnce = {false};
        for (int t = 1; t < 160; t++) {
            helper.runAfterDelay(t, () -> {
                farthestDistanceSqr[0] = Math.max(farthestDistanceSqr[0], companion.position().distanceToSqr(startPosition));
                if (!healedOnce[0] && companion.getInventory().getItem(0).getCount() < 3) {
                    healedOnce[0] = true;
                    companion.setHealth(companion.getMaxHealth());
                }
            });
        }
        helper.runAfterDelay(60, () -> helper.assertTrue(farthestDistanceSqr[0] >= 9.0D,
                "expected the companion to have fled at least 3 blocks across open ground within 60 ticks, but its farthest point was "
                        + Math.sqrt(farthestDistanceSqr[0]) + " blocks away"));
        helper.runAfterDelay(160, () -> {
            helper.assertTrue(healedOnce[0], "expected the retreat to finish its flee and eat one bread within 160 ticks");
            long budget = 1L + CompanionEmergencyRetreatGoal.MAX_HEAL_RETREATS;
            helper.assertTrue(retreat.fleeSamplesPerformed() <= budget,
                    "expected one escape sample for the flee plus at most " + CompanionEmergencyRetreatGoal.MAX_HEAL_RETREATS
                            + " while healing, but the goal sampled " + retreat.fleeSamplesPerformed() + " times");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void meleeReachabilityIsRememberedForASecondThenRecomputed(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(14, 0, 14))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }

        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 7));
        CompanionEntity companion = createCompanion(helper);
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);

        BlockPos targetPos = helper.absolutePos(new BlockPos(12, 2, 7));
        Mob target = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(target != null, "zombie entity creation failed");
        target.setPos(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5);
        target.setNoAi(true);
        helper.getLevel().addFreshEntity(target);

        helper.assertTrue(companion.getSensing().hasLineOfSight(target), "test setup: the target must be visible across the open floor");

        CompanionThreatSensor sensor = new CompanionThreatSensor(companion);

        boolean firstCall = sensor.canReachByMelee(target);
        boolean secondCall = sensor.canReachByMelee(target);
        boolean thirdCall = sensor.canReachByMelee(target);

        helper.assertTrue(firstCall, "test setup: the target sits on the same open floor and must be genuinely reachable");
        helper.assertTrue(secondCall == firstCall && thirdCall == firstCall,
                "a remembered reachability answer must be identical to the probe result it came from");
        helper.assertValueEqual(sensor.realPathfindsPerformed(), 1L,
                "probes run by three same-tick reachability checks against the identical target");

        helper.runAfterDelay(1, () -> {
            sensor.canReachByMelee(target);
            helper.assertValueEqual(sensor.realPathfindsPerformed(), 1L,
                    "probes run after a fourth check on the following tick, which must still be answered from memory");
            helper.runAfterDelay(CompanionEntity.REACHABILITY_MEMORY_TICKS, () -> {
                sensor.canReachByMelee(target);
                helper.assertValueEqual(sensor.realPathfindsPerformed(), 2L,
                        "probes run after a check once the " + CompanionEntity.REACHABILITY_MEMORY_TICKS + "-tick memory has expired");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void meleeReachabilityTrustsAChaserWhoseOwnPathAlreadyReachesTheCompanion(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(14, 0, 14))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }

        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 7));
        CompanionEntity companion = createCompanion(helper);
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        BlockPos chaserPos = helper.absolutePos(new BlockPos(12, 2, 7));
        Mob chaser = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(chaser != null, "zombie entity creation failed");
        chaser.setPos(chaserPos.getX() + 0.5, chaserPos.getY(), chaserPos.getZ() + 0.5);
        chaser.setPersistenceRequired();
        helper.getLevel().addFreshEntity(chaser);
        chaser.setOnGround(true);
        chaser.setTarget(companion);

        CompanionThreatSensor sensor = new CompanionThreatSensor(companion);

        helper.runAfterDelay(5, () -> {
            Path chaserPath = chaser.getNavigation().getPath();
            helper.assertTrue(chaserPath != null && chaserPath.canReach(),
                    "test setup: the chasing zombie should have computed a complete path to the companion by now (removed: "
                            + chaser.getRemovalReason() + ", target: " + chaser.getTarget() + ", on ground: " + chaser.onGround() + ")");
            helper.assertTrue(companion.distanceToSqr(chaser) > 9.0D, "test setup: the zombie must still be outside melee reach");
            helper.assertTrue(companion.getSensing().hasLineOfSight(chaser), "test setup: the zombie must be visible across the open floor");
            helper.assertTrue(sensor.canReachByMelee(chaser), "a chaser whose own path reaches the companion must count as melee-reachable");
            helper.assertValueEqual(sensor.realPathfindsPerformed(), 0L, "probes run for a chaser whose own path already reaches the companion");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void navigationRemembersAFailedSearchForASecondInsteadOfRepeatingIt(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(29, 0, 29))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }
        BlockPos pillarBase = helper.absolutePos(new BlockPos(24, 2, 24));
        for (BlockPos pillarPos : BlockPos.betweenClosed(pillarBase, pillarBase.above(2))) {
            helper.getLevel().setBlockAndUpdate(pillarPos, Blocks.STONE.defaultBlockState());
        }
        BlockPos pillarTop = pillarBase.above(3);

        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);

        CompanionPathNavigation navigation = (CompanionPathNavigation) companion.getNavigation();
        long tick = helper.getLevel().getGameTime();
        PathSearchBudget.reset();

        Path firstAttempt = navigation.createPath(pillarTop, 0);
        helper.assertTrue(firstAttempt != null && !firstAttempt.canReach(), "test setup: expected a partial path toward the unreachable pillar top");
        int searchesAfterFirstAttempt = PathSearchBudget.searchesThisTick(tick);
        Path secondAttempt = navigation.createPath(pillarTop, 0);
        helper.assertTrue(secondAttempt == null, "a request repeated right after a failed search must be answered from memory, not searched again");
        helper.assertValueEqual(PathSearchBudget.searchesThisTick(tick), searchesAfterFirstAttempt,
                "searches run for a repeated request against a target that just failed");

        helper.runAfterDelay(CompanionPathNavigation.FAILED_SEARCH_MEMORY_TICKS, () -> {
            long laterTick = helper.getLevel().getGameTime();
            int searchesBeforeRetry = PathSearchBudget.searchesThisTick(laterTick);
            Path retry = navigation.createPath(pillarTop, 0);
            helper.assertTrue(retry != null, "once the failure memory has expired the search must run again");
            helper.assertValueEqual(PathSearchBudget.searchesThisTick(laterTick), searchesBeforeRetry + 1,
                    "searches run for a retry after the failure memory expired");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void meleeReachabilityProbeStopsAtItsSmallNodeBudgetWhereAFullSearchKeepsGoing(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(29, 0, 29))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }
        BlockPos pillarBase = helper.absolutePos(new BlockPos(24, 2, 24));
        for (BlockPos pillarPos : BlockPos.betweenClosed(pillarBase, pillarBase.above(2))) {
            helper.getLevel().setBlockAndUpdate(pillarPos, Blocks.STONE.defaultBlockState());
        }

        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);

        BlockPos pillarTop = pillarBase.above(3);
        Mob target = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(target != null, "zombie entity creation failed");
        target.setPos(pillarTop.getX() + 0.5, pillarTop.getY(), pillarTop.getZ() + 0.5);
        target.setNoAi(true);
        helper.getLevel().addFreshEntity(target);
        target.setOnGround(true);
        helper.assertTrue(companion.getSensing().hasLineOfSight(target), "test setup: the zombie on the pillar must be visible across the open floor");

        CompanionPathNavigation navigation = (CompanionPathNavigation) companion.getNavigation();
        PathSearchBudget.reset();
        Path fullSearch = navigation.createPath(target, 0);
        int fullSearchVisited = navigation.lastVisitedNodes();
        helper.assertTrue(fullSearch == null || !fullSearch.canReach(), "test setup: a zombie on top of a 3-block pillar must be unreachable on foot");
        helper.assertTrue(fullSearchVisited > CompanionThreatSensor.REACHABILITY_PROBE_NODES,
                "test setup: a full navigation search for the unreachable zombie should sweep more than "
                        + CompanionThreatSensor.REACHABILITY_PROBE_NODES + " nodes of the 30x30 floor, but it visited " + fullSearchVisited);

        CompanionThreatSensor sensor = new CompanionThreatSensor(companion);
        boolean reachable = sensor.canReachByMelee(target);
        int probeVisited = navigation.lastVisitedNodes();
        helper.assertValueEqual(sensor.realPathfindsPerformed(), 1L, "probes run by the reachability check");
        helper.assertFalse(reachable, "the melee reachability probe must still report the pillar zombie as unreachable");
        helper.assertTrue(probeVisited <= CompanionThreatSensor.REACHABILITY_PROBE_NODES,
                "expected the melee reachability check to stop at its " + CompanionThreatSensor.REACHABILITY_PROBE_NODES
                        + "-node probe budget, but it visited " + probeVisited);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void navigationSearchesDegradeToTheProbeBudgetOnceTheTickBudgetIsSpent(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos floorPos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(29, 0, 29))) {
            helper.getLevel().setBlockAndUpdate(floorPos, Blocks.STONE.defaultBlockState());
        }
        BlockPos[] pillarBases = {helper.absolutePos(new BlockPos(24, 2, 24)), helper.absolutePos(new BlockPos(5, 2, 24))};
        for (BlockPos pillarBase : pillarBases) {
            for (BlockPos pillarPos : BlockPos.betweenClosed(pillarBase, pillarBase.above(2))) {
                helper.getLevel().setBlockAndUpdate(pillarPos, Blocks.STONE.defaultBlockState());
            }
        }
        BlockPos firstPillarTop = pillarBases[0].above(3);
        BlockPos secondPillarTop = pillarBases[1].above(3);

        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);

        CompanionPathNavigation navigation = (CompanionPathNavigation) companion.getNavigation();
        long tick = helper.getLevel().getGameTime();
        PathSearchBudget.reset();

        Path fullSearch = navigation.createPath(firstPillarTop, 0);
        int fullSearchVisited = navigation.lastVisitedNodes();
        helper.assertTrue(fullSearch != null && !fullSearch.canReach(), "test setup: expected a partial path toward the unreachable first pillar top");
        helper.assertTrue(fullSearchVisited > PathSearchBudget.DEGRADED_NODES,
                "test setup: a full search for the unreachable pillar top should sweep more than "
                        + PathSearchBudget.DEGRADED_NODES + " nodes of the 30x30 floor, but it visited " + fullSearchVisited);
        helper.assertValueEqual(PathSearchBudget.degradedSearchesThisTick(tick), 0, "degraded searches before the tick budget is spent");

        PathSearchBudget.charge(tick, PathSearchBudget.MAX_NANOS_PER_TICK, false);
        Path degradedSearch = navigation.createPath(secondPillarTop, 0);
        int degradedVisited = navigation.lastVisitedNodes();
        helper.assertTrue(degradedSearch != null, "an over-budget search must still hand back a partial path instead of nothing");
        helper.assertTrue(degradedVisited <= PathSearchBudget.DEGRADED_NODES,
                "expected the over-budget search to stop at " + PathSearchBudget.DEGRADED_NODES + " nodes, but it visited " + degradedVisited);
        helper.assertValueEqual(PathSearchBudget.degradedSearchesThisTick(tick), 1, "degraded searches after the tick budget was spent");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void followGoalWalksBeyondTheTetherOnlyWhileTeleportingToTheOwnerFails(GameTestHelper helper) {
        layFormationFloor(helper, 1);

        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ownerPos = helper.absolutePos(new BlockPos(10, 2, 10));
        owner.setPos(ownerPos.getX() + 0.5, ownerPos.getY(), ownerPos.getZ() + 0.5);
        owner.setOnGround(true);

        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(1, 2, 1));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        CompanionFollowGoal followGoal = new CompanionFollowGoal(companion, 1.0D, 3.0F, 1.5F);

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(companion.onGround(), "test setup: companion should have settled onto the floor by now");
            enlistFollower(companion, owner);
            walkOwnerSouth(helper, owner, 10, 2, 7, 10);
            helper.assertTrue(companion.shouldTryTeleportToOwner(), "test setup: an owner 13 blocks away must be beyond the default 12-block tether");
            followGoal.start();

            for (int attempt = 0; attempt < 5 && companion.shouldTryTeleportToOwner(); attempt++) {
                companion.tryToTeleportToOwner();
            }
            helper.assertFalse(companion.shouldTryTeleportToOwner(), "test setup: teleporting to an owner standing mid-floor must succeed within a few attempts");
            helper.assertFalse(companion.lastTeleportToOwnerFailed(), "a successful teleport must be remembered as a success");

            BlockPos farOwnerPos = helper.absolutePos(new BlockPos(28, 2, 28));
            owner.setPos(farOwnerPos.getX() + 0.5, farOwnerPos.getY(), farOwnerPos.getZ() + 0.5);
            helper.assertTrue(companion.shouldTryTeleportToOwner(), "test setup: the owner must be beyond the tether again");
            companion.getNavigation().stop();
            long tick = helper.getLevel().getGameTime();
            int searchesBefore = PathSearchBudget.searchesThisTick(tick);
            helper.assertTrue(followGoal.canContinueToUse(), "the follow goal must keep control while it waits to teleport again");
            helper.assertValueEqual(PathSearchBudget.searchesThisTick(tick), searchesBefore,
                    "pathfinding searches run by canContinueToUse beyond the tether while teleporting works");
            helper.assertFalse(companion.getNavigation().isInProgress(), "no walking path should be started toward an owner the companion will teleport to");

            BlockPos hoveringOwnerPos = helper.absolutePos(new BlockPos(1, 14, 1));
            owner.setPos(hoveringOwnerPos.getX() + 0.5, hoveringOwnerPos.getY(), hoveringOwnerPos.getZ() + 0.5);
            owner.setOnGround(false);
            companion.tryToTeleportToOwner();
            helper.assertTrue(companion.shouldTryTeleportToOwner(), "test setup: there is no footing to teleport to around an owner hovering 12 blocks up");
            helper.assertTrue(companion.lastTeleportToOwnerFailed(), "a failed teleport must be remembered as a failure");
            helper.assertTrue(followGoal.canContinueToUse(), "the follow goal must keep control after a failed teleport");
            helper.assertValueEqual(PathSearchBudget.searchesThisTick(tick), searchesBefore + 1,
                    "pathfinding searches run by canContinueToUse beyond the tether once teleporting has failed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void threatReadingEvaluatesLineOfSightOnlyWhenReadAndRemembersIt(GameTestHelper helper) {
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie instanceof Monster, "zombie entity creation failed");
        int[] evaluations = {0};
        CompanionThreatSensor.ThreatReading reading = new CompanionThreatSensor.ThreatReading((Monster) zombie, 4.0D, false, () -> {
            evaluations[0]++;
            return true;
        });
        helper.assertValueEqual(evaluations[0], 0, "line-of-sight evaluations right after a threat reading is built");
        helper.assertTrue(reading.hasLineOfSight(), "the reading must report the supplier's answer");
        helper.assertTrue(reading.hasLineOfSight(), "the remembered answer must not change");
        helper.assertValueEqual(evaluations[0], 1, "line-of-sight evaluations after reading the same value twice");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void gapJumpProbingReusesTheSearchsPathTypeCacheOnSlopedGround(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (int x = 0; x < 24; x++) {
            int height = x / 2;
            for (int z = 0; z < 8; z++) {
                for (int y = 0; y <= height; y++) {
                    helper.getLevel().setBlockAndUpdate(origin.offset(x, y, z), Blocks.STONE.defaultBlockState());
                }
            }
        }

        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(1, 2, 4));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);

        CompanionPathNavigation navigation = (CompanionPathNavigation) companion.getNavigation();
        PathSearchBudget.reset();
        BlockPos rampTop = helper.absolutePos(new BlockPos(22, 13, 4));
        Path path = navigation.createPath(rampTop, 0);
        int visited = navigation.lastVisitedNodes();
        int uncachedLookups = navigation.lastUncachedPathTypeLookups();
        int arcChecks = navigation.lastArcCollisionChecks();
        int maxArcChecksPerNode = 3;
        helper.assertTrue(path != null && path.canReach(), "test setup: the top of a ramp rising one block every two blocks must be walkable");
        helper.assertTrue(visited > 0, "test setup: the search must have expanded nodes");
        helper.assertValueEqual(uncachedLookups, 0,
                "path-type lookups that bypassed the per-search cache while climbing the ramp (" + visited + " nodes visited)");
        helper.assertTrue(arcChecks <= maxArcChecksPerNode * visited,
                "expected at most " + maxArcChecksPerNode + " jump-arc collision checks per visited node on sloped ground, but the search ran "
                        + arcChecks + " over " + visited + " nodes");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chaseTargetForAFlyingOwnerIsTheGroundBeneathThem(GameTestHelper helper) {
        layFormationFloor(helper, 1);

        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos hoverPos = helper.absolutePos(new BlockPos(9, 10, 5));
        owner.setPos(hoverPos.getX() + 0.5, hoverPos.getY(), hoverPos.getZ() + 0.5);
        owner.setOnGround(false);
        owner.getAbilities().flying = true;

        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 5));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);

        PathSearchBudget.reset();
        Path path = companion.getNavigation().createPath(owner, 1);
        BlockPos groundBeneathOwner = helper.absolutePos(new BlockPos(9, 2, 5));
        helper.assertTrue(path != null, "expected a path toward the ground beneath the flying owner");
        helper.assertValueEqual(path.getTarget(), groundBeneathOwner, "path target while the owner hovers 8 blocks above the floor");
        helper.assertTrue(path.canReach(), "the ground beneath a flying owner must be reachable across an open floor");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void partyCapRefusesAFourthFollowerUntilASlotIsFreed(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ownerPos = helper.absolutePos(new BlockPos(8, 2, 8));
        owner.setPos(ownerPos.getX() + 0.5, ownerPos.getY(), ownerPos.getZ() + 0.5);
        MinecraftServer server = helper.getLevel().getServer();

        List<CompanionEntity> companions = new ArrayList<>();
        for (int i = 0; i <= CompanionParty.MAX_FOLLOWERS; i++) {
            CompanionEntity companion = createCompanion(helper);
            companion.setOwnerUUID(owner.getUUID());
            companion.setTame(true, false);
            BlockPos pos = helper.absolutePos(new BlockPos(2 + i * 3, 2, 3));
            companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(companion);
            companion.setMode(CompanionMode.STAY);
            companions.add(companion);
        }

        for (int i = 0; i < CompanionParty.MAX_FOLLOWERS; i++) {
            helper.assertTrue(CompanionParty.tryJoin(companions.get(i), owner),
                    "follower " + (i + 1) + " of " + CompanionParty.MAX_FOLLOWERS + " must be allowed to join the party");
        }
        CompanionEntity extra = companions.get(CompanionParty.MAX_FOLLOWERS);
        helper.assertFalse(CompanionParty.tryJoin(extra, owner), "a companion beyond the party cap must be refused");
        helper.assertValueEqual(extra.getMode(), CompanionMode.STAY, "mode of the refused companion");
        helper.assertValueEqual(CompanionParty.followerCount(server, owner.getUUID()), CompanionParty.MAX_FOLLOWERS, "followers counted with a full party");
        helper.assertTrue(CompanionParty.tryJoin(companions.get(0), owner), "a companion that already follows must always be accepted");
        helper.assertFalse(CompanionParty.hasRoomFor(server, owner.getUUID(), extra.getUUID()), "summoning a non-follower must be refused with a full party");
        helper.assertTrue(CompanionParty.hasRoomFor(server, owner.getUUID(), companions.get(0).getUUID()), "summoning an existing follower must stay allowed");

        companions.get(0).setMode(CompanionMode.STAY);
        helper.assertTrue(CompanionParty.tryJoin(extra, owner), "freeing a slot must let the waiting companion join");
        helper.assertValueEqual(extra.getMode(), CompanionMode.FOLLOW, "mode of the companion that joined after a slot was freed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tamingWithAFullPartyLeavesTheNewCompanionStaying(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ownerPos = helper.absolutePos(new BlockPos(8, 2, 8));
        owner.setPos(ownerPos.getX() + 0.5, ownerPos.getY(), ownerPos.getZ() + 0.5);

        for (int i = 0; i < CompanionParty.MAX_FOLLOWERS; i++) {
            CompanionEntity follower = createCompanion(helper);
            follower.setTame(true, false);
            BlockPos pos = helper.absolutePos(new BlockPos(2 + i * 3, 2, 3));
            follower.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(follower);
            enlistFollower(follower, owner);
        }

        CompanionEntity newcomer = createCompanion(helper);
        BlockPos newcomerPos = helper.absolutePos(new BlockPos(8, 2, 12));
        newcomer.setPos(newcomerPos.getX() + 0.5, newcomerPos.getY(), newcomerPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(newcomer);

        InteractionResult result = newcomer.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(result, InteractionResult.SUCCESS, "interaction result when taming with a full party");
        helper.assertTrue(newcomer.isTame() && newcomer.isOwnedBy(owner), "the newcomer must still be tamed and owned");
        helper.assertValueEqual(newcomer.getMode(), CompanionMode.STAY, "mode of a companion tamed while the party is full");
        helper.assertValueEqual(CompanionParty.followerCount(helper.getLevel().getServer(), owner.getUUID()), CompanionParty.MAX_FOLLOWERS,
                "followers counted after taming with a full party");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void profiledGoalWrappersPreserveGoalIdentityAndRecordTiming(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        CompanionEntity companion = createCompanion(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        for (WrappedGoal wrapped : companion.goalSelector.getAvailableGoals()) {
            helper.assertTrue(wrapped instanceof ProfiledWrappedGoal,
                    "every goal-selector entry must be re-wrapped for profiling, but found " + wrapped.getClass().getSimpleName());
        }
        for (WrappedGoal wrapped : companion.targetSelector.getAvailableGoals()) {
            helper.assertTrue(wrapped instanceof ProfiledWrappedGoal,
                    "every target-selector entry must be re-wrapped for profiling, but found " + wrapped.getClass().getSimpleName());
        }
        boolean followStillFindable = companion.goalSelector.getAvailableGoals().stream()
                .anyMatch(wrapped -> wrapped.getGoal() instanceof CompanionFollowGoal);
        helper.assertTrue(followStillFindable, "getGoal() must still expose the original goal so instanceof checks keep working");

        AiProfiler.setEnabled(true);
        try {
            for (int i = 0; i < 4; i++) {
                companion.goalSelector.tick();
            }
            String bucket = AiProfiler.GOAL_PREFIX + "CompanionLookAtThreatGoal.canUse";
            helper.assertTrue(AiProfiler.callCount(bucket) > 0L,
                    "expected the profiler to have recorded goal-selector canUse calls under " + bucket + " once enabled");
        } finally {
            AiProfiler.setEnabled(false);
        }
        helper.assertValueEqual(AiProfiler.start(), 0L, "a disabled profiler must hand back the zero sentinel so callers skip recording");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionAssistsAStrangerAgainstAHostileMobWhenEnabled(GameTestHelper helper) {
        CompanionEntity helperCompanion = createCompanion(helper);
        helperCompanion.setOwnerUUID(UUID.randomUUID());
        helperCompanion.setTame(true, false);
        helperCompanion.setCombatDutyEnabled(CombatDuty.ASSIST_STRANGERS, true);

        CompanionEntity stranger = createCompanion(helper);
        stranger.setOwnerUUID(UUID.randomUUID());
        stranger.setTame(true, false);

        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        helperCompanion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        stranger.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(helperCompanion);
        helper.getLevel().addFreshEntity(stranger);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        zombie.setTarget(stranger);

        CompanionAssistStrangerGoal assistStrangerGoal = new CompanionAssistStrangerGoal(helperCompanion);
        helper.assertTrue(assistStrangerGoal.canUse(), "expected Assist Strangers to notice a stranger's companion being hunted by a hostile mob");
        assistStrangerGoal.start();
        helper.assertTrue(helperCompanion.getTarget() == zombie, "expected the helper to target the hostile mob, not the stranger");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void assistStrangersDisabledDoesNotJoinAStrangersFight(GameTestHelper helper) {
        CompanionEntity helperCompanion = createCompanion(helper);
        helperCompanion.setOwnerUUID(UUID.randomUUID());
        helperCompanion.setTame(true, false);

        CompanionEntity stranger = createCompanion(helper);
        stranger.setOwnerUUID(UUID.randomUUID());
        stranger.setTame(true, false);

        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        helperCompanion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        stranger.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(helperCompanion);
        helper.getLevel().addFreshEntity(stranger);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        zombie.setTarget(stranger);

        CompanionAssistStrangerGoal assistStrangerGoal = new CompanionAssistStrangerGoal(helperCompanion);
        helper.assertFalse(assistStrangerGoal.canUse(), "Assist Strangers must stay off by default");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionAssistStrangerGoalThrottlesRepeatedScans(GameTestHelper helper) {
        CompanionEntity helperCompanion = createCompanion(helper);
        helperCompanion.setOwnerUUID(UUID.randomUUID());
        helperCompanion.setTame(true, false);
        helperCompanion.setCombatDutyEnabled(CombatDuty.ASSIST_STRANGERS, true);

        CompanionEntity stranger = createCompanion(helper);
        stranger.setOwnerUUID(UUID.randomUUID());
        stranger.setTame(true, false);

        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        helperCompanion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        stranger.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(helperCompanion);
        helper.getLevel().addFreshEntity(stranger);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        zombie.setTarget(stranger);

        CompanionAssistStrangerGoal assistStrangerGoal = new CompanionAssistStrangerGoal(helperCompanion);
        helper.assertTrue(assistStrangerGoal.canUse(), "the first call, on a fresh throttle, must still scan and find the fight");
        helper.assertFalse(assistStrangerGoal.canUse(),
                "an immediately-repeated call within the same throttle window must be skipped without re-scanning, even though the underlying fight is still there to find - this is what actually makes the throttle effective, not just present");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wantsToAttackGatesPlayersAndStrangersCompanionsBehindRetaliate(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(UUID.randomUUID());
        companion.setTame(true, false);

        CompanionEntity ally = createCompanion(helper);
        ally.setOwnerUUID(companion.getOwnerUUID());
        ally.setTame(true, false);

        CompanionEntity stranger = createCompanion(helper);
        stranger.setOwnerUUID(UUID.randomUUID());
        stranger.setTame(true, false);

        Player player = helper.makeMockPlayer(GameType.CREATIVE);

        helper.assertTrue(companion.wantsToAttack(player, companion), "must retaliate against a player by default, matching pre-existing self-defense behavior");
        helper.assertTrue(companion.wantsToAttack(stranger, companion), "must retaliate against a stranger's companion by default");
        helper.assertFalse(companion.wantsToAttack(ally, companion), "must never want to attack its own ally");

        companion.setCombatDutyEnabled(CombatDuty.RETALIATE_AGAINST_PLAYERS, false);
        helper.assertFalse(companion.wantsToAttack(player, companion), "expected disabling retaliation to stop attacking a player");
        helper.assertFalse(companion.wantsToAttack(stranger, companion), "expected disabling retaliation to stop attacking a stranger's companion");
        helper.assertFalse(companion.wantsToAttack(ally, companion), "must never want to attack its own ally even with retaliation disabled");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void thresholdLevelsResolvesBoundariesCorrectly(GameTestHelper helper) {
        NavigableMap<Integer, String> thresholds = new TreeMap<>();
        thresholds.put(0, "low");
        thresholds.put(10, "mid");
        thresholds.put(20, "high");
        helper.assertValueEqual(ThresholdLevels.levelFor(-5, thresholds, "baseline"), "baseline", "below the lowest threshold should return the baseline");
        helper.assertValueEqual(ThresholdLevels.levelFor(0, thresholds, "baseline"), "low", "exact match on the lowest threshold");
        helper.assertValueEqual(ThresholdLevels.levelFor(9, thresholds, "baseline"), "low", "just below the next threshold");
        helper.assertValueEqual(ThresholdLevels.levelFor(10, thresholds, "baseline"), "mid", "exact match on the middle threshold");
        helper.assertValueEqual(ThresholdLevels.levelFor(1000, thresholds, "baseline"), "high", "well above the highest threshold");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void relationshipTierFromPointsMatchesExpectedBoundaries(GameTestHelper helper) {
        helper.assertValueEqual(RelationshipTier.fromPoints(0), RelationshipTier.STRANGER, "0 points");
        helper.assertValueEqual(RelationshipTier.fromPoints(49), RelationshipTier.STRANGER, "49 points, just below Acquaintance");
        helper.assertValueEqual(RelationshipTier.fromPoints(50), RelationshipTier.ACQUAINTANCE, "50 points, exact Acquaintance boundary");
        helper.assertValueEqual(RelationshipTier.fromPoints(150), RelationshipTier.FRIEND, "150 points, exact Friend boundary");
        helper.assertValueEqual(RelationshipTier.fromPoints(349), RelationshipTier.FRIEND, "349 points, just below Close");
        helper.assertValueEqual(RelationshipTier.fromPoints(350), RelationshipTier.CLOSE, "350 points, exact Close boundary");
        helper.assertValueEqual(RelationshipTier.fromPoints(700), RelationshipTier.BONDED, "700 points, exact Bonded boundary");
        helper.assertValueEqual(RelationshipTier.fromPoints(10000), RelationshipTier.BONDED, "well above Bonded stays Bonded");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void adjustRelationshipPointsClampsAtZeroAndFiresTierChangeEvent(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        UUID playerId = UUID.randomUUID();

        List<RelationshipTierChangeEvent> firedEvents = new ArrayList<>();
        Consumer<RelationshipTierChangeEvent> listener = firedEvents::add;
        NeoForge.EVENT_BUS.addListener(RelationshipTierChangeEvent.class, listener);
        try {
            RelationshipTier afterSmallGain = companion.adjustRelationshipPoints(playerId, 10);
            helper.assertValueEqual(afterSmallGain, RelationshipTier.STRANGER, "10 points should still be Stranger");
            helper.assertValueEqual(companion.getRelationship(playerId).points(), 10, "points did not accumulate");
            helper.assertTrue(firedEvents.isEmpty(), "no tier-change event should fire while staying in the same tier");

            RelationshipTier afterCrossing = companion.adjustRelationshipPoints(playerId, 45);
            helper.assertValueEqual(afterCrossing, RelationshipTier.ACQUAINTANCE, "55 total points should cross into Acquaintance");
            helper.assertValueEqual(firedEvents.size(), 1, "expected exactly one tier-change event when crossing a threshold");
            helper.assertValueEqual(firedEvents.get(0).oldTier(), RelationshipTier.STRANGER, "event old tier");
            helper.assertValueEqual(firedEvents.get(0).newTier(), RelationshipTier.ACQUAINTANCE, "event new tier");
            helper.assertTrue(firedEvents.get(0).companion() == companion, "event should carry the same companion instance");
            helper.assertValueEqual(firedEvents.get(0).playerId(), playerId, "event should carry the correct player id");

            RelationshipTier afterLargeLoss = companion.adjustRelationshipPoints(playerId, -1000);
            helper.assertValueEqual(companion.getRelationship(playerId).points(), 0, "points must clamp at zero, never go negative");
            helper.assertValueEqual(afterLargeLoss, RelationshipTier.STRANGER, "clamped-to-zero points should be back to Stranger");
            helper.assertValueEqual(firedEvents.size(), 2, "dropping back to Stranger should fire a second tier-change event");
            helper.assertValueEqual(firedEvents.get(1).oldTier(), RelationshipTier.ACQUAINTANCE, "second event old tier");
            helper.assertValueEqual(firedEvents.get(1).newTier(), RelationshipTier.STRANGER, "second event new tier");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void relationshipTierChangeBarkListenerChoosesTheCorrectDirectionForTierChanges(GameTestHelper helper) {
        helper.assertValueEqual(
                RelationshipTierChangeBarkListener.triggerKeyFor(RelationshipTier.STRANGER, RelationshipTier.ACQUAINTANCE),
                "event.relationship_tier_up", "crossing upward should pick the tier-up trigger");
        helper.assertValueEqual(
                RelationshipTierChangeBarkListener.triggerKeyFor(RelationshipTier.ACQUAINTANCE, RelationshipTier.BONDED),
                "event.relationship_tier_up", "jumping multiple tiers upward should still pick the tier-up trigger");
        helper.assertValueEqual(
                RelationshipTierChangeBarkListener.triggerKeyFor(RelationshipTier.BONDED, RelationshipTier.FRIEND),
                "event.relationship_tier_down", "dropping downward should pick the tier-down trigger");
        helper.assertValueEqual(
                RelationshipTierChangeBarkListener.triggerKeyFor(RelationshipTier.FRIEND, RelationshipTier.STRANGER),
                "event.relationship_tier_down", "dropping all the way to Stranger should still pick the tier-down trigger");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void personalityRelationshipTierChangeDialogueExistsForEveryReachableTier(GameTestHelper helper) {
        RelationshipTier[] upTiers = {RelationshipTier.ACQUAINTANCE, RelationshipTier.FRIEND, RelationshipTier.CLOSE, RelationshipTier.BONDED};
        RelationshipTier[] downTiers = {RelationshipTier.STRANGER, RelationshipTier.ACQUAINTANCE, RelationshipTier.FRIEND, RelationshipTier.CLOSE};
        for (Map.Entry<ResourceLocation, PersonalityDefinition> entry : PersonalityRegistry.all().entrySet()) {
            PersonalityDefinition personality = entry.getValue();
            for (RelationshipTier tier : upTiers) {
                helper.assertFalse(personality.linesFor("event.relationship_tier_up", tier).isEmpty(),
                        entry.getKey() + " is missing an event.relationship_tier_up line for " + tier);
            }
            for (RelationshipTier tier : downTiers) {
                helper.assertFalse(personality.linesFor("event.relationship_tier_down", tier).isEmpty(),
                        entry.getKey() + " is missing an event.relationship_tier_down line for " + tier);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ownerRelationshipTierSyncTracksOnlyTheOwnersRelationshipAndSurvivesReload(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        UUID otherPlayerId = UUID.randomUUID();
        CompanionEntity companion = createCompanion(helper);
        helper.assertValueEqual(companion.getDisplayedRelationshipTier(), RelationshipTier.STRANGER,
                "a freshly created companion should default to Stranger");

        companion.adjustRelationshipPoints(owner.getUUID(), 200);
        helper.assertValueEqual(companion.getDisplayedRelationshipTier(), RelationshipTier.STRANGER,
                "no owner is set yet, so the displayed tier must not reflect this player's relationship");

        companion.setOwnerUUID(owner.getUUID());
        helper.assertValueEqual(companion.getDisplayedRelationshipTier(), RelationshipTier.FRIEND,
                "setting the owner should immediately refresh the displayed tier to that owner's existing relationship");

        companion.adjustRelationshipPoints(otherPlayerId, 1000);
        helper.assertValueEqual(companion.getDisplayedRelationshipTier(), RelationshipTier.FRIEND,
                "a non-owner's relationship changing must not affect the displayed tier");

        companion.adjustRelationshipPoints(owner.getUUID(), -1000);
        helper.assertValueEqual(companion.getDisplayedRelationshipTier(), RelationshipTier.STRANGER,
                "the displayed tier should track the owner's relationship dropping back to Stranger");

        companion.adjustRelationshipPoints(owner.getUUID(), 60);
        CompanionEntity reloaded = loadCopy(helper, companion);
        helper.assertValueEqual(reloaded.getDisplayedRelationshipTier(), RelationshipTier.ACQUAINTANCE,
                "the displayed tier must be recomputed from persisted data on load, not just on live changes");

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void relationshipTierChangeEventReachesTheBarkListenerForOnlineAndOfflinePlayers(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId("dropzone:reluctant_pragmatist");
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        companion.adjustRelationshipPoints(player.getUUID(), 60);
        companion.adjustRelationshipPoints(player.getUUID(), -1000);

        UUID offlinePlayerId = UUID.randomUUID();
        companion.adjustRelationshipPoints(offlinePlayerId, 60);
        companion.adjustRelationshipPoints(offlinePlayerId, -1000);

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void personalityRegistryLoadsRealDataAndResolvesAGreetingLine(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reluctant_pragmatist");
        Optional<PersonalityDefinition> personality = PersonalityRegistry.get(id);
        helper.assertTrue(personality.isPresent(), "expected the reluctant_pragmatist personality to be loaded from data/dropzone/personality");
        helper.assertValueEqual(personality.get().displayName(), "The Reluctant Pragmatist", "loaded display name");

        List<String> strangerLines = personality.get().linesFor("greeting", RelationshipTier.STRANGER);
        helper.assertFalse(strangerLines.isEmpty(), "expected at least one stranger-tier greeting line");

        List<String> madeUpTriggerLines = personality.get().linesFor("no_such_trigger", RelationshipTier.STRANGER);
        helper.assertTrue(madeUpTriggerLines.isEmpty(), "an unknown trigger key should resolve to no lines, not crash");

        CompanionEntity companion = createCompanion(helper);
        companion.setPersonalityId(id.toString());
        Optional<PersonalityDefinition> resolved = companion.resolvePersonality();
        helper.assertTrue(resolved.isPresent(), "expected the companion to resolve its personality by id");
        helper.assertValueEqual(resolved.get().displayName(), "The Reluctant Pragmatist", "resolved display name");

        CompanionEntity blank = createCompanion(helper);
        helper.assertTrue(blank.resolvePersonality().isEmpty(), "a companion with no personality id must resolve to empty, not crash");

        CompanionEntity garbage = createCompanion(helper);
        garbage.setPersonalityId("not a valid resource location!!");
        helper.assertTrue(garbage.resolvePersonality().isEmpty(), "an invalid personality id must resolve to empty, not throw");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void plainInteractSpeaksButSneakInteractDoesNotForAnOwnedCompanion(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        helper.assertTrue(companion.getPersonalityId().isEmpty(), "companion should start with no personality assigned");

        player.setShiftKeyDown(true);
        InteractionResult sneakResult = companion.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(sneakResult, InteractionResult.SUCCESS, "sneak-interact with an owned companion should still succeed");
        helper.assertTrue(companion.getPersonalityId().isEmpty(), "sneak-interact must not trigger speech - that gesture opens the GUI instead");

        player.setShiftKeyDown(false);
        InteractionResult plainResult = companion.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(plainResult, InteractionResult.SUCCESS, "plain interact with an owned companion should succeed");
        helper.assertFalse(companion.getPersonalityId().isEmpty(), "plain interact should have triggered speech, auto-assigning a personality as a side effect");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theHomePromptNamesWhicheverKeyThePlayerBoundToSneakInsteadOfAFixedKey(GameTestHelper helper) {
        Component prompt = PendingAssignmentLifecycle.homeInstruction();
        helper.assertTrue(prompt.getContents() instanceof TranslatableContents, "the home prompt must be a translatable component");
        TranslatableContents contents = (TranslatableContents) prompt.getContents();
        helper.assertValueEqual(contents.getArgs().length, 1, "the home prompt carries the key binding as its one argument");
        helper.assertTrue(contents.getArgs()[0] instanceof Component argument
                        && argument.getContents() instanceof KeybindContents binding
                        && binding.getName().equals("key.sneak"),
                "the home prompt must name the sneak key binding so the client shows the player's own key, but its argument is " + contents.getArgs()[0]);

        String template;
        try (BufferedReader reader = new BufferedReader(new java.io.InputStreamReader(
                Dropzone.class.getResourceAsStream("/assets/dropzone/lang/en_us.json"), java.nio.charset.StandardCharsets.UTF_8))) {
            template = JsonParser.parseReader(reader).getAsJsonObject().get(contents.getKey()).getAsString();
        } catch (IOException failure) {
            throw new GameTestAssertException("could not read the English language file: " + failure);
        }
        helper.assertTrue(template.contains("%s") && !template.toLowerCase(Locale.ROOT).contains("shift"),
                "the English text must show the key binding in place of a hardcoded key, but reads: " + template);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void giftCategoryResolverResolvesKnownCategoriesAndFallsBackForUntaggedItems(GameTestHelper helper) {
        helper.assertValueEqual(GiftCategoryResolver.resolve(new ItemStack(Items.BREAD)).orElse(null), GiftCategory.FOOD, "bread should resolve to the food category via its food component");
        helper.assertValueEqual(GiftCategoryResolver.resolve(new ItemStack(Items.ROTTEN_FLESH)).orElse(null), GiftCategory.ROTTEN_FOOD, "rotten flesh should resolve to the rotten food category, not plain food");
        helper.assertValueEqual(GiftCategoryResolver.resolve(new ItemStack(Items.EMERALD)).orElse(null), GiftCategory.CURRENCY, "an emerald should resolve to the currency category");
        helper.assertTrue(GiftCategoryResolver.resolve(new ItemStack(Items.DIAMOND_PICKAXE)).isEmpty(), "a tool is no longer a recognized gift category");
        helper.assertTrue(GiftCategoryResolver.resolve(new ItemStack(Items.DIRT)).isEmpty(), "an untagged item like dirt should resolve to no category");
        helper.assertTrue(GiftCategoryResolver.isGoldenFood(new ItemStack(Items.GOLDEN_APPLE)), "a golden apple should be recognized as golden food");
        helper.assertFalse(GiftCategoryResolver.isGoldenFood(new ItemStack(Items.APPLE)), "a plain apple is not golden food");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void personalityAffinityForFallsBackToNeutralForUnknownOrMissingCategories(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reluctant_pragmatist");
        PersonalityDefinition personality = PersonalityRegistry.get(id).orElseThrow();
        helper.assertValueEqual(personality.affinityFor(GiftCategory.FOOD), GiftAffinity.LIKED, "reluctant_pragmatist should like food gifts per its data file");
        helper.assertValueEqual(personality.affinityFor(GiftCategory.CURRENCY), GiftAffinity.LIKED, "reluctant_pragmatist should like currency gifts per its data file");
        helper.assertValueEqual(personality.affinityFor(GiftCategory.ROTTEN_FOOD), GiftAffinity.HATED, "reluctant_pragmatist should hate rotten food gifts per its data file");

        PersonalityDefinition blank = new PersonalityDefinition("Blank", "", Map.of(), Map.of(), 1.0, 0.3, 0.5, 0.5, 0.5);
        helper.assertValueEqual(blank.affinityFor(GiftCategory.FOOD), GiftAffinity.NEUTRAL, "a personality with no gift_affinities entry for a category must fall back to neutral");

        PersonalityDefinition malformed = new PersonalityDefinition("Malformed", "", Map.of(), Map.of("food", "not_a_real_affinity"), 1.0, 0.3, 0.5, 0.5, 0.5);
        helper.assertValueEqual(malformed.affinityFor(GiftCategory.FOOD), GiftAffinity.NEUTRAL, "an unrecognized affinity string must fall back to neutral, not throw");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void givingAGiftConsumesOneItemAdjustsRelationshipAndSpeaksAReactionLine(GameTestHelper helper) {
        ResourceLocation personalityId = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reluctant_pragmatist");
        PersonalityDefinition personality = PersonalityRegistry.get(personalityId).orElseThrow();
        helper.assertFalse(personality.linesFor("gift.liked", RelationshipTier.STRANGER).isEmpty(), "expected at least one gift.liked line at stranger tier");
        helper.assertFalse(personality.linesFor("gift.hated", RelationshipTier.STRANGER).isEmpty(), "expected at least one gift.hated line at stranger tier");

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId(personalityId.toString());
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        player.getAbilities().instabuild = false;

        ItemStack likedGift = new ItemStack(Items.BREAD, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, likedGift);
        InteractionResult result = companion.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(result, InteractionResult.SUCCESS, "gifting an owned companion should succeed");
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "the gifted item should be consumed from the player's hand");
        helper.assertValueEqual(companion.getRelationship(player.getUUID()).points(), GiftAffinity.LIKED.pointDelta(), "a liked gift should apply the liked point delta");

        player.getAbilities().instabuild = true;
        ItemStack creativeGift = new ItemStack(Items.ROTTEN_FLESH, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, creativeGift);
        companion.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertFalse(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "creative mode must not consume the gifted item");
        helper.assertValueEqual(companion.getRelationship(player.getUUID()).points(), Math.max(0, GiftAffinity.LIKED.pointDelta() + GiftAffinity.HATED.pointDelta()), "a hated gift should apply the hated point delta on top of the prior liked gift, clamped at zero");
        player.getAbilities().instabuild = false;

        int pointsBeforeUntaggedItem = companion.getRelationship(player.getUUID()).points();
        ItemStack untaggedItem = new ItemStack(Items.DIRT, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, untaggedItem);
        InteractionResult untaggedResult = companion.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(untaggedResult, InteractionResult.SUCCESS, "holding an unrecognized item should still succeed as a talk interaction");
        helper.assertFalse(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "an item with no recognized gift category must not be consumed - it falls through to ordinary conversation instead");
        helper.assertValueEqual(companion.getRelationship(player.getUUID()).points(), pointsBeforeUntaggedItem, "an unrecognized item must not change relationship points - it is not treated as a gift at all");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void goldenFoodAlwaysOverridesToLovedAndBanksAsHealingFood(GameTestHelper helper) {
        ResourceLocation personalityId = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reluctant_pragmatist");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId(personalityId.toString());
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE, 1));
        companion.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(companion.getRelationship(player.getUUID()).points(), 35, "golden food should always grant its fixed, elevated bonus regardless of personality");
        helper.assertTrue(containsItem(companion, Items.GOLDEN_APPLE), "a liked/loved food gift (golden food included) should be banked into the companion's own inventory as a healing item");

        int pointsBeforeRottenGift = companion.getRelationship(player.getUUID()).points();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ROTTEN_FLESH, 1));
        companion.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(companion.getRelationship(player.getUUID()).points(), pointsBeforeRottenGift + GiftAffinity.HATED.pointDelta(), "rotten food should be hated per this personality's own data");
        helper.assertFalse(containsItem(companion, Items.ROTTEN_FLESH), "hated food must not be banked as a healing item");

        int pointsBeforeEmeraldGift = companion.getRelationship(player.getUUID()).points();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD, 1));
        companion.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(companion.getRelationship(player.getUUID()).points(), pointsBeforeEmeraldGift + GiftAffinity.LIKED.pointDelta(), "a currency gift now applies the same personality-driven affinity as any other category, not a fixed override");
        helper.assertFalse(containsItem(companion, Items.EMERALD), "a currency gift disappears rather than being banked - it is not food");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 1));
        companion.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(containsItem(companion, Items.BREAD), "an ordinary liked food gift (not golden) should also be banked as a healing item, not just golden food");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void likedCurrencyGiftsCanRandomlyGrantAToolWeaponOrArmorReward(GameTestHelper helper) {
        ResourceLocation personalityId = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reluctant_pragmatist");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = true;
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId(personalityId.toString());
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        boolean rewardSeen = false;
        for (int i = 0; i < 100 && !rewardSeen; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD, 1));
            companion.mobInteract(player, InteractionHand.MAIN_HAND);
            for (int slot = 0; slot < CompanionEntity.HOTBAR_SIZE + CompanionEntity.MAIN_INV_SIZE; slot++) {
                if (!companion.getInventory().getItem(slot).isEmpty() && !companion.getInventory().getItem(slot).is(Items.EMERALD)) {
                    rewardSeen = true;
                    break;
                }
            }
        }
        helper.assertTrue(rewardSeen, "gifting currency repeatedly should eventually grant a random tool/weapon/armor reward item (33% chance per gift, 100 attempts)");
        helper.succeed();
    }

    private static boolean containsItem(CompanionEntity companion, Item item) {
        for (int i = 0; i < CompanionEntity.HOTBAR_SIZE + CompanionEntity.MAIN_INV_SIZE; i++) {
            if (companion.getInventory().getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty")
    public static void companionSyncsDisplayableGiftAffinitiesWhenPersonalityIsSet(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        helper.assertTrue(companion.getDisplayableGiftAffinities().isEmpty(), "a companion with no personality should have no displayable gift affinities");
        helper.assertTrue(companion.getBio().isEmpty(), "a companion with no personality should have no bio");

        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reluctant_pragmatist");
        companion.setPersonalityId(id.toString());
        Map<GiftCategory, GiftAffinity> affinities = companion.getDisplayableGiftAffinities();
        helper.assertValueEqual(affinities.get(GiftCategory.FOOD), GiftAffinity.LIKED, "synced affinities should reflect the real personality data for food");
        helper.assertValueEqual(affinities.get(GiftCategory.ROTTEN_FOOD), GiftAffinity.HATED, "synced affinities should reflect the real personality data for rotten food");
        helper.assertValueEqual(affinities.size(), GiftCategory.values().length, "every gift category should have a synced entry once a personality is resolved");
        helper.assertFalse(companion.getBio().isEmpty(), "a resolved personality with real bio text should sync a non-empty bio");

        companion.setPersonalityId("not a valid resource location!!");
        helper.assertTrue(companion.getDisplayableGiftAffinities().isEmpty(), "an invalid personality id must clear the synced affinities rather than keep stale data");
        helper.assertTrue(companion.getBio().isEmpty(), "an invalid personality id must clear the synced bio rather than keep stale data");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void setPersonalityIdForDisplayLeavesAffinitiesAndBioUntouched(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reluctant_pragmatist");
        companion.setPersonalityId(id.toString());
        Map<GiftCategory, GiftAffinity> affinitiesBefore = companion.getDisplayableGiftAffinities();
        String bioBefore = companion.getBio();
        helper.assertFalse(affinitiesBefore.isEmpty(), "the setup personality should have real affinities to compare against");
        helper.assertFalse(bioBefore.isEmpty(), "the setup personality should have a real bio to compare against");

        companion.setPersonalityIdForDisplay("dropzone:this_personality_does_not_exist");
        helper.assertValueEqual(companion.getPersonalityId(), "dropzone:this_personality_does_not_exist", "the display-only setter must still update the id itself, so the client-side picker and name label reflect the pick immediately");
        helper.assertValueEqual(companion.getDisplayableGiftAffinities(), affinitiesBefore,
                "the display-only setter must never resolve a PersonalityDefinition to derive affinities - on a real multiplayer client PersonalityRegistry is never populated, so doing so here would always wipe them to blank instead of waiting for the server's authoritative sync");
        helper.assertValueEqual(companion.getBio(), bioBefore, "the display-only setter must leave the bio untouched for the same reason");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionInfoPanelEventLetsListenersAppendEntries(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        CompanionInfoPanelEvent event = new CompanionInfoPanelEvent(companion);
        helper.assertTrue(event.getEntries().isEmpty(), "a freshly created event should start with no entries");
        helper.assertTrue(event.getCompanion() == companion, "the event should expose the companion it was built for");

        event.addEntry(Component.literal("Mana"), Component.literal("42"));
        helper.assertValueEqual(event.getEntries().size(), 1, "addEntry should record the appended entry");
        helper.assertValueEqual(event.getEntries().get(0).label().getString(), "Mana", "the appended entry should keep its label");
        helper.assertValueEqual(event.getEntries().get(0).value().getString(), "42", "the appended entry should keep its value");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void meleeAttackGoalCanStartWhileLookAtThreatGoalIsAlsoEligible(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 1.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        companion.setTarget(zombie);

        boolean meleeStarted = false;
        for (int tick = 0; tick < 20 && !meleeStarted; tick++) {
            companion.goalSelector.tick();
            meleeStarted = companion.goalSelector.getAvailableGoals().stream()
                    .anyMatch(goal -> goal.getGoal() instanceof CompanionMeleeAttackGoal && goal.isRunning());
        }
        helper.assertTrue(
                meleeStarted,
                "expected CompanionMeleeAttackGoal to actually start while a target exists, not be starved for the LOOK flag by CompanionLookAtThreatGoal"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void adaptiveProfileStaysMeleeForAReachableTargetEvenWhileMomentarilyAirborne(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        companion.setProfile(CombatProfile.ADAPTIVE);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        companion.getInventory().setItem(1, new ItemStack(Items.BOW));
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        BlockPos zombiePos = helper.absolutePos(new BlockPos(2, 2, 8));
        zombie.setPos(zombiePos.getX() + 0.5, zombiePos.getY(), zombiePos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        companion.setTarget(zombie);

        helper.assertTrue(companion.distanceToSqr(zombie) > 9.0D, "test setup: target should be beyond melee reach (3 blocks)");
        Path groundedPath = companion.getNavigation().createPath(zombie, 0);
        helper.assertTrue(groundedPath != null && groundedPath.canReach(),
                "test setup: target should be genuinely reachable by melee over open ground");

        companion.setOnGround(false);
        new CompanionWeaponSelectionGoal(companion).canUse();

        helper.assertFalse(
                CompanionEntity.isRangedWeapon(companion.getItemBySlot(EquipmentSlot.MAINHAND)),
                "a genuinely reachable target should stay melee even when the reachability check happens to land on an airborne tick"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void adaptiveProfileSwitchesFromBowToSwordAsTargetCloses(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(4, 0, 28))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        companion.setProfile(CombatProfile.ADAPTIVE);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        companion.getInventory().setItem(1, new ItemStack(Items.BOW));
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);

        for (int y = 2; y <= 60; y++) {
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(2, y, 2)), Blocks.AIR.defaultBlockState());
        }
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(companionPos.getX() + 0.5, companionPos.getY() + 55.0, companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        companion.setTarget(zombie);

        helper.assertTrue(companion.distanceToSqr(zombie) >= 225.0D,
                "test setup: target should be beyond the 15-block melee-switch distance");
        helper.assertTrue(companion.getSensing().hasLineOfSight(zombie), "test setup: target should be visible with nothing blocking the shot");

        new CompanionWeaponSelectionGoal(companion).canUse();
        helper.assertTrue(
                CompanionEntity.isRangedWeapon(companion.getItemBySlot(EquipmentSlot.MAINHAND)),
                "a target beyond melee-switch distance should make the companion draw its bow"
        );

        BlockPos midPos = helper.absolutePos(new BlockPos(2, 2, 27));
        zombie.setPos(midPos.getX() + 0.5, midPos.getY(), midPos.getZ() + 0.5);
        helper.assertTrue(companion.distanceToSqr(zombie) >= 225.0D && companion.distanceToSqr(zombie) < 2500.0D,
                "test setup: mid-range target should be well inside the ranged attack goal's own 50-block engage radius but still beyond the 15-block melee-switch distance");
        Path midPath = companion.getNavigation().createPath(zombie, 0);
        helper.assertTrue(midPath != null && midPath.canReach(),
                "test setup: the mid-range target must be genuinely reachable on foot, or the unrelated unreachable-fallback rule would mask what this checkpoint is actually testing");

        new CompanionWeaponSelectionGoal(companion).canUse();
        helper.assertTrue(
                CompanionEntity.isRangedWeapon(companion.getItemBySlot(EquipmentSlot.MAINHAND)),
                "the companion should keep sniping from mid-range rather than closing to melee just because the target happens to be reachable"
        );

        BlockPos closePos = helper.absolutePos(new BlockPos(2, 2, 8));
        zombie.setPos(closePos.getX() + 0.5, closePos.getY(), closePos.getZ() + 0.5);
        helper.assertTrue(companion.distanceToSqr(zombie) < 225.0D, "test setup: target should now be inside the 15-block melee-switch distance");
        Path closePath = companion.getNavigation().createPath(zombie, 0);
        helper.assertTrue(closePath != null && closePath.canReach(), "test setup: the closer target should be genuinely reachable by melee");

        new CompanionWeaponSelectionGoal(companion).canUse();
        helper.assertFalse(
                CompanionEntity.isRangedWeapon(companion.getItemBySlot(EquipmentSlot.MAINHAND)),
                "once the target closes inside melee-switch distance and is reachable, the companion should switch back to its sword"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void dimensionTravelTeleportsWithinTheSameDimension(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos startFloor = helper.absolutePos(new BlockPos(2, 1, 2));
        helper.getLevel().setBlockAndUpdate(startFloor, Blocks.STONE.defaultBlockState());
        BlockPos start = startFloor.above();
        companion.setPos(start.getX() + 0.5, start.getY(), start.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        BlockPos destinationFloor = helper.absolutePos(new BlockPos(6, 1, 6));
        helper.getLevel().setBlockAndUpdate(destinationFloor, Blocks.STONE.defaultBlockState());
        BlockPos destination = destinationFloor.above();
        CompanionEntity arrived = CompanionDimensionTravel.travelTo(companion, helper.getLevel(), destination);

        helper.assertTrue(arrived != null, "expected travelTo to find a safe position and succeed within the same dimension");
        helper.assertTrue(arrived == companion, "same-dimension travel should reuse the same entity instance, not replace it");
        helper.assertValueEqual(arrived.blockPosition(), destination, "expected the companion to land exactly at the requested destination");
        helper.succeed();
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void followGoalRepathsInsteadOfStoppingWhenPathFinishesEarly(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(15, 0, 15))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }

        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ownerPos = helper.absolutePos(new BlockPos(12, 2, 12));
        owner.setPos(ownerPos.getX() + 0.5, ownerPos.getY(), ownerPos.getZ() + 0.5);

        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setTame(true, false);
        // Owner/mode are deliberately not set yet: this entity is a real, live, ticking mob with
        // its own registered CompanionFollowGoal instance, entirely separate from the standalone
        // one this test drives manually below. Leaving getOwner() null until the assertions run
        // keeps that real goal inert while gravity settles the companion onto the floor, so it
        // can't move the companion on its own and skew the distance this test depends on.

        CompanionFollowGoal followGoal = new CompanionFollowGoal(companion, 1.0D, 3.0F, 1.5F);

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(companion.onGround(), "test setup: companion should have settled onto the floor by now");
            companion.setOwnerUUID(owner.getUUID());
            companion.setMode(CompanionMode.FOLLOW);
            helper.assertTrue(owner.isAlive(), "test setup: mock owner should still be alive at tick 10");
            helper.assertTrue(companion.getOwner() != null, "test setup: getOwner() returned null at tick 10");
            helper.assertFalse(companion.unableToMoveToOwner(), "test setup: unableToMoveToOwner() was true");
            helper.assertTrue(companion.distanceToSqr(owner) >= 9.0D,
                    "test setup: distance to owner was " + Math.sqrt(companion.distanceToSqr(owner)) + ", expected >= 3");
            helper.assertTrue(followGoal.canUse(), "expected the follow goal to want control with the owner far away");
            followGoal.start();
            boolean moveToSucceeded = companion.getNavigation().moveTo(owner, 1.0D);
            helper.assertTrue(moveToSucceeded, "test setup: moveTo should report success");
            helper.assertTrue(companion.getNavigation().isInProgress(), "expected a real path toward the owner");

            // Simulate the companion having consumed its whole path early - e.g. it caught up to
            // where the owner was several ticks ago, before FollowOwnerGoal's own 10-tick timer
            // fired again. This is the normal case while chasing a continuously moving owner on
            // flat, obstacle-free ground, not a jump or terrain issue.
            companion.getNavigation().stop();
            helper.assertFalse(companion.getNavigation().isInProgress(), "test setup: navigation should be done here");

            boolean stillWantsControl = followGoal.canContinueToUse();
            helper.assertTrue(stillWantsControl,
                    "the follow goal should not drop out just because its path finished early while the owner is still far away");
            helper.assertTrue(companion.getNavigation().isInProgress(),
                    "canContinueToUse should have immediately requested a fresh path instead of leaving the companion standing still");

            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void chaseTargetTracksHorizontalPositionEvenWhileAirborne(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(15, 0, 15))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }

        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos groundedOwnerPos = helper.absolutePos(new BlockPos(5, 2, 5));
        owner.setPos(groundedOwnerPos.getX() + 0.5, groundedOwnerPos.getY(), groundedOwnerPos.getZ() + 0.5);
        owner.setOnGround(true);

        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(companion.onGround(), "test setup: companion should have settled onto the floor by now");

            Path groundedPath = companion.getNavigation().createPath(owner, 1);
            helper.assertTrue(groundedPath != null, "test setup: expected a path while the owner is grounded");
            helper.assertValueEqual(groundedPath.getTarget(), groundedOwnerPos, "target while the owner is grounded");

            // Simulate mid-hop: the owner has advanced several blocks but is currently airborne,
            // as during any bunny hop's arc.
            BlockPos airborneOwnerPos = helper.absolutePos(new BlockPos(9, 3, 5));
            owner.setPos(airborneOwnerPos.getX() + 0.5, airborneOwnerPos.getY(), airborneOwnerPos.getZ() + 0.5);
            owner.setOnGround(false);

            Path airbornePath = companion.getNavigation().createPath(owner, 1);
            helper.assertTrue(airbornePath != null, "expected a path while the owner is airborne");
            BlockPos expectedAirborneTarget =
                    new BlockPos(airborneOwnerPos.getX(), groundedOwnerPos.getY(), airborneOwnerPos.getZ());
            helper.assertValueEqual(airbornePath.getTarget(), expectedAirborneTarget,
                    "expected the target to track the owner's current X/Z while airborne but keep the last grounded Y");

            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void followGoalRepeatedEarlyCompletionsAllRepathImmediately(GameTestHelper helper) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(15, 0, 15))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }

        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ownerPos = helper.absolutePos(new BlockPos(12, 2, 12));
        owner.setPos(ownerPos.getX() + 0.5, ownerPos.getY(), ownerPos.getZ() + 0.5);

        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        CompanionFollowGoal followGoal = new CompanionFollowGoal(companion, 1.0D, 3.0F, 1.5F);

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(companion.onGround(), "test setup: companion should have settled onto the floor by now");
            companion.setOwnerUUID(owner.getUUID());
            companion.setMode(CompanionMode.FOLLOW);
            walkOwnerSouth(helper, owner, 12, 2, 9, 12);
            followGoal.start();

            // Every one of these repeats an isDone()-while-still-far scenario within the very
            // same game tick (no cooldown-clearing delay possible between them), simulating a
            // companion that keeps catching up to a fresh path faster than any fixed cooldown
            // would allow. None of these should ever be skipped for being "too soon" - only a
            // repath that actually fails should ever start a cooldown, and every one of these
            // succeeds since the owner never moves and stays reachable throughout.
            for (int i = 0; i < 5; i++) {
                companion.getNavigation().stop();
                helper.assertFalse(companion.getNavigation().isInProgress(), "iteration " + i + ": test setup expected navigation done");
                boolean stillWantsControl = followGoal.canContinueToUse();
                helper.assertTrue(stillWantsControl, "iteration " + i + ": follow goal dropped out instead of repathing");
                helper.assertTrue(companion.getNavigation().isInProgress(),
                        "iteration " + i + ": repath was skipped even though the previous attempt succeeded");
            }

            helper.succeed();
        });
    }

    private static WorkSiteMarkerBlockEntity markerAt(GameTestHelper helper, BlockPos pos) {
        if (helper.getLevel().getBlockEntity(pos) instanceof WorkSiteMarkerBlockEntity marker) {
            return marker;
        }
        throw new GameTestAssertException(
                "Work Site marker at " + pos + " is gone (found " + helper.getLevel().getBlockState(pos)
                        + ") - a neighboring test's structure overwrote it in the shared GameTest world, not a mod defect"
        );
    }

    @GameTest(template = "empty")
    public static void personalityDefinitionParsesChattinessFromRealData(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reluctant_pragmatist");
        PersonalityDefinition personality = PersonalityRegistry.get(id).orElseThrow();
        helper.assertValueEqual(personality.chattiness(), 0.4, "reluctant_pragmatist should load its own low chattiness value");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void personalityCompatibilityClassifiesFriendlyNeutralAndRivalByAxisDifference(GameTestHelper helper) {
        PersonalityDefinition base = new PersonalityDefinition("Base", "", Map.of(), Map.of(), 1.0, 0.3, 0.5, 0.5, 0.5);
        PersonalityDefinition identical = new PersonalityDefinition("Identical", "", Map.of(), Map.of(), 1.0, 0.3, 0.5, 0.5, 0.5);
        PersonalityDefinition slightlyDifferent = new PersonalityDefinition("SlightlyDifferent", "", Map.of(), Map.of(), 1.0, 0.3, 0.6, 0.6, 0.6);
        PersonalityDefinition moderatelyDifferent = new PersonalityDefinition("ModeratelyDifferent", "", Map.of(), Map.of(), 1.0, 0.3, 1.0, 1.0, 0.5);
        PersonalityDefinition opposite = new PersonalityDefinition("Opposite", "", Map.of(), Map.of(), 1.0, 0.3, 1.0, 1.0, 0.0);

        helper.assertValueEqual(PersonalityCompatibility.between(base, identical), PersonalityCompatibility.FRIENDLY, "identical axis values should classify as FRIENDLY");
        helper.assertValueEqual(PersonalityCompatibility.between(base, slightlyDifferent), PersonalityCompatibility.FRIENDLY, "small axis differences should still classify as FRIENDLY");
        helper.assertValueEqual(PersonalityCompatibility.between(base, moderatelyDifferent), PersonalityCompatibility.NEUTRAL, "a moderate axis difference should classify as NEUTRAL");
        helper.assertValueEqual(PersonalityCompatibility.between(base, opposite), PersonalityCompatibility.RIVAL, "large, opposite axis differences should classify as RIVAL");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tryInitiateBanterRequiresATamedNearbyCompanionSharingTheSameOwner(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        helper.assertTrue(companion.tryInitiateBanter().isEmpty(), "a companion with no nearby companion partner must not initiate banter");

        CompanionEntity untamed = createCompanion(helper);
        helper.assertTrue(untamed.tryInitiateBanter().isEmpty(), "an untamed companion must never initiate banter");

        CompanionEntity strangersCompanion = createCompanion(helper);
        strangersCompanion.setOwnerUUID(UUID.randomUUID());
        strangersCompanion.setTame(true, false);
        strangersCompanion.setPos(pos.getX() + 1.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(strangersCompanion);
        helper.assertTrue(companion.tryInitiateBanter().isEmpty(), "a nearby companion belonging to a different owner must never be a banter partner");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tryInitiateBanterOnlyLetsTheLowerUuidCompanionOfAPairInitiate(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companionA = createCompanion(helper);
        companionA.setOwnerUUID(player.getUUID());
        companionA.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companionA.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companionA);

        CompanionEntity companionB = createCompanion(helper);
        companionB.setOwnerUUID(player.getUUID());
        companionB.setTame(true, false);
        companionB.setPos(pos.getX() + 2.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companionB);

        Optional<String> resultA = companionA.tryInitiateBanter();
        Optional<String> resultB = companionB.tryInitiateBanter();
        helper.assertTrue(resultA.isPresent() != resultB.isPresent(), "exactly one companion of a pair (the lower-UUID one) should ever initiate banter, never both and never neither");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void speakLineAtTierUsesTheProvidedTierRegardlessOfTheCompanionsOwnRelationship(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId("dropzone:reluctant_pragmatist");
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        companion.adjustRelationshipPoints(player.getUUID(), 1000);
        helper.assertValueEqual(companion.getRelationship(player.getUUID()).tier(), RelationshipTier.BONDED, "the companion's own relationship should now genuinely be BONDED");

        Optional<String> strangerLine = companion.speakLineAtTier(DialogueCategory.BANTER, "banter.friendly.open", "", RelationshipTier.STRANGER);
        helper.assertValueEqual(strangerLine, Optional.of("Not bad having %s around."),
                "speakLineAtTier should use the explicitly provided STRANGER tier, not the companion's own actual BONDED relationship tier - this is what keeps a banter exchange's opener and reply at one consistent warmth level");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ambientLinesAndCallbacksAreSuppressedWhileSleeping(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        companion.startSleeping(pos);
        helper.assertTrue(companion.isSleeping(), "companion should now be marked as sleeping");
        helper.assertTrue(companion.tryBark("event.ore_found", "diamond ore").isEmpty(), "a sleeping companion must not bark");

        RelationshipMemoryEntry entry = new RelationshipMemoryEntry("event.ore_found", helper.getLevel().getGameTime() - 2000L, "diamond ore");
        companion.setRelationship(player.getUUID(), RelationshipData.EMPTY.withMemoryEntryAdded(entry));
        helper.assertTrue(companion.tryMemoryCallback().isEmpty(), "a sleeping companion must not surface a memory callback");

        companion.stopSleeping();
        helper.assertFalse(companion.isSleeping(), "companion should no longer be marked as sleeping after waking");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void banterPartnerSelectionExcludesSleepingOrCombatEngagedCompanions(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity seeker = createCompanion(helper);
        seeker.setUUID(new UUID(0L, 1L));
        seeker.setOwnerUUID(player.getUUID());
        seeker.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        seeker.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(seeker);

        CompanionEntity candidate = createCompanion(helper);
        candidate.setUUID(new UUID(0L, 2L));
        candidate.setOwnerUUID(player.getUUID());
        candidate.setTame(true, false);
        candidate.setPos(pos.getX() + 2.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(candidate);

        ServerLevel serverLevel = (ServerLevel) helper.getLevel();
        helper.assertValueEqual(seeker.findBanterPartner(serverLevel, player), candidate, "with neither sleeping nor fighting, the lower-UUID companion should find the other as a valid partner - confirms the deterministic setup itself works before testing exclusions");

        candidate.startSleeping(pos);
        helper.assertTrue(seeker.findBanterPartner(serverLevel, player) == null, "a sleeping companion must never be found as a banter partner");
        candidate.stopSleeping();

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 10.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        candidate.setTarget(zombie);
        helper.assertTrue(seeker.findBanterPartner(serverLevel, player) == null, "a companion currently targeting a hostile mob must never be found as a banter partner");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tryReactToNearbyCombatFindsAFightingAllyUnlessAlreadyFighting(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity reactor = createCompanion(helper);
        reactor.setOwnerUUID(player.getUUID());
        reactor.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        reactor.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(reactor);

        helper.assertTrue(reactor.tryReactToNearbyCombat().isEmpty(), "no nearby fighting ally yet, nothing to react to");

        CompanionEntity fighter = createCompanion(helper);
        fighter.setOwnerUUID(player.getUUID());
        fighter.setTame(true, false);
        fighter.setPos(pos.getX() + 2.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(fighter);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 5.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        fighter.setTarget(zombie);

        helper.assertTrue(reactor.tryReactToNearbyCombat().isPresent(), "a companion should react to a nearby ally that just entered combat");

        reactor.setTarget(zombie);
        helper.assertTrue(reactor.tryReactToNearbyCombat().isEmpty(), "a companion already fighting something itself should not react to another ally's fight");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void findNearbyWitnessesExcludesTheDefeatedCompanionAndStrangersCompanions(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity defeated = createCompanion(helper);
        defeated.setOwnerUUID(player.getUUID());
        defeated.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        defeated.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(defeated);

        CompanionEntity witness = createCompanion(helper);
        witness.setOwnerUUID(player.getUUID());
        witness.setTame(true, false);
        witness.setPos(pos.getX() + 3.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(witness);

        CompanionEntity strangersCompanion = createCompanion(helper);
        strangersCompanion.setOwnerUUID(UUID.randomUUID());
        strangersCompanion.setTame(true, false);
        strangersCompanion.setPos(pos.getX() + 1.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(strangersCompanion);

        List<CompanionEntity> witnesses = CompanionDeathRecoveryListener.findNearbyWitnesses((ServerLevel) helper.getLevel(), pos, defeated, player);
        helper.assertTrue(witnesses.contains(witness), "a nearby same-owner companion should be found as a witness");
        helper.assertFalse(witnesses.contains(defeated), "the defeated companion itself must never be its own witness");
        helper.assertFalse(witnesses.contains(strangersCompanion), "a stranger's companion must never be counted as a witness");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deathRecoveryClearsResidualDyingAndMotionState(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        BlockPos home = helper.absolutePos(new BlockPos(8, 2, 8));
        companion.setHomePos(home, helper.getLevel().dimension());
        helper.getLevel().addFreshEntity(companion);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(companionPos.getX() + 1.0, companionPos.getY(), companionPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);

        companion.deathTime = 6;
        companion.hurtTime = 8;
        companion.hurtDuration = 10;
        companion.setDeltaMovement(new Vec3(1.5, 1.2, -0.8));
        companion.fallDistance = 4.0F;

        companion.hurt(companion.damageSources().mobAttack(zombie), companion.getMaxHealth() + 100.0F);

        helper.assertTrue(companion.isAlive(), "the companion should never actually die - death recovery must cancel it");
        helper.assertValueEqual(companion.getHealth(), companion.getMaxHealth(), "expected health fully restored");
        helper.assertValueEqual(companion.deathTime, 0, "deathTime must be cleared or the dying-lean render animation keeps playing");
        helper.assertValueEqual(companion.hurtTime, 0, "hurtTime must be cleared");
        helper.assertValueEqual(companion.hurtDuration, 0, "hurtDuration must be cleared");
        helper.assertValueEqual(companion.getDeltaMovement(), Vec3.ZERO, "residual knockback velocity must be cleared, or the companion can take a fresh collision/fall hit right after arriving");
        helper.assertValueEqual(companion.fallDistance, 0.0F, "fall distance must be reset");
        helper.assertValueEqual(companion.blockPosition(), home, "expected the companion to arrive at its home position");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aliveCompanionDropsAStaleDyingLeanOnItsNextTick(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        CompanionEntity recovered = createCompanion(helper);
        recovered.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(recovered);
        recovered.deathTime = 3;

        CompanionEntity dying = createCompanion(helper);
        dying.setPos(pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(dying);
        dying.setHealth(0.0F);

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(recovered.isAlive(), "the recovered companion stays alive");
            helper.assertValueEqual(recovered.deathTime, 0,
                    "a living companion must drop a dying lean it never earned: the renderer tilts the model off deathTime every frame");
            helper.assertTrue(dying.deathTime > 0, "a companion that is really dead keeps its vanilla death animation ticking");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void stayCompanionStandsUpToKillACloseThreatAndSitsBackDownAtItsPost(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        CompanionEntity companion = placeStayCompanion(helper, post);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));

        Mob husk = placeIdleHusk(helper, post.getX() + 0.5, post.getY(), post.getZ() + 4.5);
        husk.setHealth(1.0F);
        husk.setTarget(companion);
        companion.setTarget(husk);
        Vec3 postCenter = companion.position();
        boolean[] leftPost = new boolean[1];

        helper.onEachTick(() -> {
            if (companion.distanceToSqr(postCenter) > 1.0D) {
                leftPost[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(husk.isAlive(), "a Stay companion stands up and kills the husk that came for it");
            helper.assertTrue(leftPost[0], "the companion left its post to reach the husk");
            helper.assertTrue(companion.isAtStayPost(), "the companion walked back to its post after the kill");
            helper.assertTrue(companion.isInSittingPose(), "the companion sat back down at its post");
            helper.assertValueEqual(companion.getStayPost().orElse(null), post, "the post itself never moved");
        });
    }

    @GameTest(template = "empty")
    public static void stayCompanionKeepsSittingWhenItsTargetIsBeyondTheGuardRadius(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        BlockPos post = helper.absolutePos(new BlockPos(2, 2, 2));
        CompanionEntity companion = placeStayCompanion(helper, post);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));

        Mob farHusk = placeIdleHusk(helper, post.getX() + 0.5, post.getY(), post.getZ() + CompanionEntity.STAY_GUARD_RADIUS + 8.5);
        Mob nearHusk = placeIdleHusk(helper, post.getX() + 0.5, post.getY(), post.getZ() + 8.5);
        companion.setTarget(farHusk);

        helper.runAfterDelay(30, () -> {
            helper.assertValueEqual(companion.getTarget(), farHusk, "test setup sanity check: the distant target is still set");
            helper.assertFalse(companion.canAttack(farHusk), "a hostile beyond the guard radius is never a valid target for a Stay companion");
            helper.assertTrue(companion.canAttack(nearHusk), "a hostile inside the guard radius stays a valid target");
            helper.assertFalse(companion.hasEngageableTarget(), "a target beyond the guard radius does not count as engageable");
            helper.assertTrue(companion.isInSittingPose(), "a target too far from the post leaves the companion seated");
            helper.assertTrue(companion.isAtStayPost(), "the companion never left its post for the distant target");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void stayCompanionWalksBackToItsPostAfterBeingDisplaced(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        CompanionEntity companion = placeStayCompanion(helper, post);
        boolean[] displaced = new boolean[1];

        helper.runAfterDelay(5, () -> {
            helper.assertTrue(companion.isInSittingPose(), "a fresh Stay companion sits down at its post first");
            BlockPos away = helper.absolutePos(new BlockPos(10, 2, 3));
            companion.setPos(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
            companion.setOnGround(true);
            helper.assertFalse(companion.isAtStayPost(), "test setup sanity check: the companion is now well away from its post");
            displaced[0] = true;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(displaced[0], "wait for the displacement");
            helper.assertTrue(companion.isAtStayPost(), "the displaced companion walks back to its post");
            helper.assertTrue(companion.isInSittingPose(), "and sits back down there");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void stayCompanionStandsUpToEatWhenWoundedAndSitsBackDown(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        CompanionEntity companion = placeStayCompanion(helper, post);
        companion.getInventory().setItem(0, new ItemStack(Items.BREAD, 4));
        companion.setHealth(companion.getMaxHealth() * 0.3F);
        float woundedHealth = companion.getHealth();

        helper.succeedWhen(() -> {
            helper.assertTrue(companion.getHealth() > woundedHealth, "a wounded Stay companion eats from its hotbar instead of sitting hurt");
            helper.assertTrue(companion.isInSittingPose(), "and sits back down once the bite is done");
            helper.assertTrue(companion.isAtStayPost(), "without leaving its post");
        });
    }

    @GameTest(template = "empty")
    public static void stayPostSurvivesSaveAndLoadEvenWhenTheCompanionWasAwayFromIt(GameTestHelper helper) {
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        CompanionEntity companion = placeStayCompanion(helper, post);
        BlockPos away = helper.absolutePos(new BlockPos(9, 2, 9));
        companion.setPos(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);

        CompanionEntity copy = loadCopy(helper, companion);
        helper.assertValueEqual(copy.getMode(), CompanionMode.STAY, "mode after reload");
        helper.assertValueEqual(copy.getStayPost().orElse(null), post,
                "a reloaded Stay companion keeps the post it was told to hold, not the spot the chunk saved it at");
        helper.assertTrue(copy.wantsToReturnToPost(), "and heads back to it");

        companion.setMode(CompanionMode.FOLLOW);
        helper.assertTrue(companion.getStayPost().isEmpty(), "leaving Stay forgets the post");
        helper.succeed();
    }

    private static CompanionEntity placeStayCompanion(GameTestHelper helper, BlockPos post) {
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.setMode(CompanionMode.STAY);
        return companion;
    }

    private static Mob placeIdleHusk(GameTestHelper helper, double x, double y, double z) {
        Mob husk = EntityType.HUSK.create(helper.getLevel());
        helper.assertTrue(husk != null, "husk entity creation failed");
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        husk.setPos(x, y, z);
        helper.getLevel().addFreshEntity(husk);
        return husk;
    }

    @GameTest(template = "empty")
    public static void dialogueHearingRangeIncludesNearbyPlayersAndExcludesDistantOnes(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        ServerPlayer nearPlayer = helper.makeMockServerPlayerInLevel();
        nearPlayer.setPos(pos.getX() + 10.0, pos.getY(), pos.getZ() + 0.5);
        ServerPlayer farPlayer = helper.makeMockServerPlayerInLevel();
        farPlayer.setPos(pos.getX() + 50.0, pos.getY(), pos.getZ() + 0.5);
        ServerPlayer boundaryPlayer = helper.makeMockServerPlayerInLevel();
        boundaryPlayer.setPos(pos.getX() + 30.0, pos.getY(), pos.getZ() + 0.5);

        helper.assertTrue(companion.isWithinDialogueHearingRange(nearPlayer), "a player well within the hearing range should hear the companion");
        helper.assertFalse(companion.isWithinDialogueHearingRange(farPlayer), "a player well outside the hearing range should not hear the companion");
        helper.assertTrue(companion.isWithinDialogueHearingRange(boundaryPlayer), "a player exactly at the hearing range boundary should still hear the companion");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tryBarkSpeaksOnFirstAttemptAndRespectsCooldown(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        helper.assertTrue(companion.getPersonalityId().isEmpty(), "companion should start with no personality assigned");
        Optional<String> first = companion.tryBark("event.ore_found", "diamond ore");
        helper.assertTrue(first.isPresent(), "a fresh companion's first bark attempt should speak a line (chattiness defaults to 1.0 before any personality is resolved)");
        helper.assertTrue(first.get().toLowerCase(Locale.ROOT).contains("diamond ore"), "the auto-assigned personality's event.ore_found line should have the real detail substituted in, whichever of the full roster got picked");
        helper.assertFalse(companion.getPersonalityId().isEmpty(), "the first bark should have auto-assigned some real personality from the roster");

        Optional<String> second = companion.tryBark("event.ore_found", "diamond ore");
        helper.assertTrue(second.isEmpty(), "a second bark attempt immediately after the first must be blocked by the shared cooldown");

        Optional<String> untamed = createCompanion(helper).tryBark("event.ore_found", "diamond ore");
        helper.assertTrue(untamed.isEmpty(), "an untamed companion must never bark");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void mobEncounterTriggersABarkOnlyForHostileTargets(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 1.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);

        helper.assertTrue(companion.getPersonalityId().isEmpty(), "companion should start with no personality assigned");
        companion.setTarget(zombie);
        helper.assertFalse(companion.getPersonalityId().isEmpty(), "acquiring a hostile target should trigger a bark, auto-assigning a personality as a side effect");

        CompanionEntity other = createCompanion(helper);
        other.setOwnerUUID(player.getUUID());
        other.setTame(true, false);
        other.setPos(pos.getX() + 5.5, pos.getY(), pos.getZ() + 5.5);
        helper.getLevel().addFreshEntity(other);
        other.setTarget(player);
        helper.assertTrue(other.getPersonalityId().isEmpty(), "targeting a non-hostile entity (a player) must never trigger a mob-encounter bark");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void defeatCountIncrementsAndRoundTripsThroughNbt(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        helper.assertValueEqual(companion.getDefeatCount(), 0, "a fresh companion should start with zero defeats");
        companion.incrementDefeatCount();
        companion.incrementDefeatCount();
        helper.assertValueEqual(companion.getDefeatCount(), 2, "incrementDefeatCount should accumulate");

        CompanionEntity copy = loadCopy(helper, companion);
        helper.assertValueEqual(copy.getDefeatCount(), 2, "defeat count must persist through an NBT save/load round trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void defeatingAHostileMobTriggersABark(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setPos(pos.getX() + 1.0, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);

        helper.assertTrue(companion.getPersonalityId().isEmpty(), "companion should start with no personality assigned");
        zombie.hurt(companion.damageSources().mobAttack(companion), 1000.0F);
        helper.assertTrue(zombie.isDeadOrDying(), "the zombie should have died from the companion's attack");
        helper.assertFalse(companion.getPersonalityId().isEmpty(), "defeating a hostile mob should trigger a bark, auto-assigning a personality as a side effect");

        CompanionEntity other = createCompanion(helper);
        other.setOwnerUUID(player.getUUID());
        other.setTame(true, false);
        other.setPos(pos.getX() + 5.5, pos.getY(), pos.getZ() + 5.5);
        helper.getLevel().addFreshEntity(other);

        Mob cow = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(cow != null, "cow entity creation failed");
        cow.setPos(pos.getX() + 6.0, pos.getY(), pos.getZ() + 5.5);
        helper.getLevel().addFreshEntity(cow);
        cow.hurt(other.damageSources().mobAttack(other), 1000.0F);
        helper.assertTrue(cow.isDeadOrDying(), "the cow should have died from the companion's attack");
        helper.assertTrue(other.getPersonalityId().isEmpty(), "defeating a non-hostile animal must never trigger a mob-defeated bark");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void personalityDefinitionParsesCallbackChanceFromRealData(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reluctant_pragmatist");
        PersonalityDefinition personality = PersonalityRegistry.get(id).orElseThrow();
        helper.assertValueEqual(personality.callbackChance(), 0.25, "reluctant_pragmatist should load its own callback_chance value");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tryBarkRecordsASuccessfulBarkIntoTheMemoryLog(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        helper.assertTrue(companion.getRelationship(player.getUUID()).memoryLog().isEmpty(), "a fresh companion should start with no memory entries");
        Optional<String> first = companion.tryBark("event.ore_found", "diamond ore");
        helper.assertTrue(first.isPresent(), "a fresh companion's first bark attempt should speak a line");

        List<RelationshipMemoryEntry> memoryLog = companion.getRelationship(player.getUUID()).memoryLog();
        helper.assertValueEqual(memoryLog.size(), 1, "a successful bark should record exactly one memory entry");
        helper.assertValueEqual(memoryLog.get(0).triggerKey(), "event.ore_found", "the recorded memory entry should carry the bark's own trigger key");
        helper.assertValueEqual(memoryLog.get(0).detail(), "diamond ore", "the recorded memory entry should carry the bark's own detail");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tryMemoryCallbackIgnoresMemoriesOutsideTheEligibleAgeWindow(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        helper.assertTrue(companion.tryMemoryCallback().isEmpty(), "a companion with no memory entries must never produce a callback");

        long now = helper.getLevel().getGameTime();
        companion.setRelationship(player.getUUID(),
                RelationshipData.EMPTY.withMemoryEntryAdded(new RelationshipMemoryEntry("event.ore_found", now - 500L, "diamond ore")));
        helper.assertTrue(companion.tryMemoryCallback().isEmpty(), "a memory entry younger than the minimum callback age must not be surfaced");

        companion.setRelationship(player.getUUID(),
                RelationshipData.EMPTY.withMemoryEntryAdded(new RelationshipMemoryEntry("event.ore_found", now - 30000L, "diamond ore")));
        helper.assertTrue(companion.tryMemoryCallback().isEmpty(), "a memory entry older than the maximum callback age must not be surfaced");

        helper.assertTrue(createCompanion(helper).tryMemoryCallback().isEmpty(), "an untamed companion must never produce a callback");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tryMemoryCallbackEventuallySpeaksAndRetiresTheMemoryEntry(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        String personalityId = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "reluctant_pragmatist").toString();
        boolean succeededAtLeastOnce = false;

        for (int i = 0; i < 100; i++) {
            CompanionEntity companion = createCompanion(helper);
            companion.setOwnerUUID(player.getUUID());
            companion.setTame(true, false);
            companion.setPersonalityId(personalityId);
            BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
            companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(companion);

            long now = helper.getLevel().getGameTime();
            companion.setRelationship(player.getUUID(),
                    RelationshipData.EMPTY.withMemoryEntryAdded(new RelationshipMemoryEntry("event.ore_found", now - 2000L, "diamond ore")));

            Optional<String> callback = companion.tryMemoryCallback();
            if (callback.isPresent()) {
                succeededAtLeastOnce = true;
                helper.assertTrue(callback.get().contains("diamond ore"), "the surfaced callback line should have the memory's own detail substituted in");
                helper.assertTrue(companion.getRelationship(player.getUUID()).memoryLog().isEmpty(),
                        "a surfaced memory entry should be removed from the log once the callback speaks");
            } else {
                helper.assertValueEqual(companion.getRelationship(player.getUUID()).memoryLog().size(), 1,
                        "a failed callback attempt must not consume the memory entry");
            }
        }
        helper.assertTrue(succeededAtLeastOnce, "reluctant_pragmatist's 0.25 callback_chance should succeed at least once across 100 independent attempts");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void incrementDefeatCountReturnsTheNewlyReachedMilestoneOnlyOnCrossing(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);

        Optional<DefeatMilestone> first = companion.incrementDefeatCount();
        helper.assertTrue(first.isPresent() && first.get() == DefeatMilestone.FIRST, "the very first defeat should cross into the FIRST milestone");

        for (int i = 0; i < 3; i++) {
            helper.assertTrue(companion.incrementDefeatCount().isEmpty(), "defeats 2-4 stay within the FIRST milestone, no new threshold crossed");
        }

        Optional<DefeatMilestone> fifth = companion.incrementDefeatCount();
        helper.assertTrue(fifth.isPresent() && fifth.get() == DefeatMilestone.SEASONED, "the fifth defeat should cross into the SEASONED milestone");
        helper.assertValueEqual(companion.getDefeatCount(), 5, "defeat count should have accumulated to 5");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void notableBiomeFromBiomeResolvesEachTrackedBiomeAndIgnoresOthers(GameTestHelper helper) {
        Registry<Biome> biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);

        helper.assertValueEqual(NotableBiome.fromBiome(biomes.getHolderOrThrow(Biomes.DESERT)), Optional.of(NotableBiome.DESERT), "desert should resolve to the DESERT notable biome");
        helper.assertValueEqual(NotableBiome.fromBiome(biomes.getHolderOrThrow(Biomes.TAIGA)), Optional.of(NotableBiome.TAIGA), "taiga should resolve to the TAIGA notable biome via #minecraft:is_taiga");
        helper.assertValueEqual(NotableBiome.fromBiome(biomes.getHolderOrThrow(Biomes.SNOWY_TAIGA)), Optional.of(NotableBiome.TAIGA), "snowy taiga should also resolve to TAIGA via the same tag");
        helper.assertValueEqual(NotableBiome.fromBiome(biomes.getHolderOrThrow(Biomes.JUNGLE)), Optional.of(NotableBiome.JUNGLE), "jungle should resolve to the JUNGLE notable biome via #minecraft:is_jungle");
        helper.assertValueEqual(NotableBiome.fromBiome(biomes.getHolderOrThrow(Biomes.BAMBOO_JUNGLE)), Optional.of(NotableBiome.JUNGLE), "bamboo jungle should also resolve to JUNGLE via the same tag");
        helper.assertValueEqual(NotableBiome.fromBiome(biomes.getHolderOrThrow(Biomes.MUSHROOM_FIELDS)), Optional.of(NotableBiome.MUSHROOM), "mushroom fields should resolve to the MUSHROOM notable biome");
        helper.assertValueEqual(NotableBiome.fromBiome(biomes.getHolderOrThrow(Biomes.DEEP_DARK)), Optional.of(NotableBiome.DEEP_DARK), "deep dark should resolve to the DEEP_DARK notable biome");
        helper.assertTrue(NotableBiome.fromBiome(biomes.getHolderOrThrow(Biomes.PLAINS)).isEmpty(), "an ordinary biome like plains should not resolve to any notable biome");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void seenBiomesRoundTripThroughNbt(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        helper.assertFalse(companion.hasSeenBiome(NotableBiome.DESERT), "a fresh companion should not have seen any notable biome yet");

        companion.markBiomeSeen(NotableBiome.DESERT);
        companion.markBiomeSeen(NotableBiome.DEEP_DARK);
        helper.assertTrue(companion.hasSeenBiome(NotableBiome.DESERT), "marking a biome seen should be reflected immediately");
        helper.assertTrue(companion.hasSeenBiome(NotableBiome.DEEP_DARK), "marking a second biome seen should not clear the first");
        helper.assertFalse(companion.hasSeenBiome(NotableBiome.TAIGA), "marking two biomes seen must not affect an unrelated third one");

        CompanionEntity copy = loadCopy(helper, companion);
        helper.assertTrue(copy.hasSeenBiome(NotableBiome.DESERT), "seen-biome state must persist through an NBT save/load round trip");
        helper.assertTrue(copy.hasSeenBiome(NotableBiome.DEEP_DARK), "seen-biome state must persist through an NBT save/load round trip");
        helper.assertFalse(copy.hasSeenBiome(NotableBiome.JUNGLE), "an unmarked biome must still read as unseen after a round trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tryDiscoverBiomeDoesNothingInAnOrdinaryBiomeOrWhenUntamed(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        helper.assertTrue(companion.tryDiscoverBiome().isEmpty(), "the GameTest world's own biome is not one of the tracked notable biomes, so nothing should fire");

        helper.assertTrue(createCompanion(helper).tryDiscoverBiome().isEmpty(), "an untamed companion must never discover a biome");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void notableStructureFromStructureResolvesEachTrackedStructureAndIgnoresOthers(GameTestHelper helper) {
        Registry<Structure> structures = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);

        helper.assertValueEqual(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.VILLAGE_PLAINS)), Optional.of(NotableStructure.VILLAGE), "a plains village should resolve to VILLAGE via #minecraft:village");
        helper.assertValueEqual(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.VILLAGE_TAIGA)), Optional.of(NotableStructure.VILLAGE), "a taiga village should also resolve to VILLAGE via the same tag");
        helper.assertValueEqual(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.STRONGHOLD)), Optional.of(NotableStructure.STRONGHOLD), "a stronghold should resolve to STRONGHOLD");
        helper.assertValueEqual(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.DESERT_PYRAMID)), Optional.of(NotableStructure.TEMPLE), "a desert pyramid should resolve to TEMPLE");
        helper.assertValueEqual(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.JUNGLE_TEMPLE)), Optional.of(NotableStructure.TEMPLE), "a jungle temple should also resolve to TEMPLE");
        helper.assertValueEqual(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.FORTRESS)), Optional.of(NotableStructure.FORTRESS), "a nether fortress should resolve to FORTRESS");
        helper.assertValueEqual(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.MINESHAFT)), Optional.of(NotableStructure.MINESHAFT), "a mineshaft should resolve to MINESHAFT via #minecraft:mineshaft");
        helper.assertValueEqual(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.MINESHAFT_MESA)), Optional.of(NotableStructure.MINESHAFT), "a mesa mineshaft should also resolve to MINESHAFT via the same tag");
        helper.assertValueEqual(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.ANCIENT_CITY)), Optional.of(NotableStructure.ANCIENT_CITY), "an ancient city should resolve to ANCIENT_CITY");
        helper.assertValueEqual(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.OCEAN_MONUMENT)), Optional.of(NotableStructure.OCEAN_MONUMENT), "an ocean monument should resolve to OCEAN_MONUMENT");
        helper.assertTrue(NotableStructure.fromStructure(structures.getHolderOrThrow(BuiltinStructures.PILLAGER_OUTPOST)).isEmpty(), "an untracked structure like a pillager outpost should not resolve to any notable structure");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void foundStructuresRoundTripThroughNbt(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        helper.assertFalse(companion.hasFoundStructure(NotableStructure.VILLAGE), "a fresh companion should not have found any notable structure yet");

        companion.markStructureFound(NotableStructure.VILLAGE);
        companion.markStructureFound(NotableStructure.ANCIENT_CITY);
        helper.assertTrue(companion.hasFoundStructure(NotableStructure.VILLAGE), "marking a structure found should be reflected immediately");
        helper.assertTrue(companion.hasFoundStructure(NotableStructure.ANCIENT_CITY), "marking a second structure found should not clear the first");
        helper.assertFalse(companion.hasFoundStructure(NotableStructure.FORTRESS), "marking two structures found must not affect an unrelated third one");

        CompanionEntity copy = loadCopy(helper, companion);
        helper.assertTrue(copy.hasFoundStructure(NotableStructure.VILLAGE), "found-structure state must persist through an NBT save/load round trip");
        helper.assertTrue(copy.hasFoundStructure(NotableStructure.ANCIENT_CITY), "found-structure state must persist through an NBT save/load round trip");
        helper.assertFalse(copy.hasFoundStructure(NotableStructure.TEMPLE), "an unmarked structure must still read as unfound after a round trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tryDiscoverStructureDoesNothingWhenNoStructureIsPresentOrWhenUntamed(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        helper.assertTrue(companion.tryDiscoverStructure().isEmpty(), "the empty GameTest world has no generated structures, so nothing should fire");

        helper.assertTrue(createCompanion(helper).tryDiscoverStructure().isEmpty(), "an untamed companion must never discover a structure");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void undergroundDepthBandClassifiesByDepthAndDurationTogether(GameTestHelper helper) {
        helper.assertValueEqual(UndergroundDepthBand.classify(64, 0L), UndergroundDepthBand.SHALLOW, "surface-level depth should classify as SHALLOW regardless of duration");
        helper.assertValueEqual(UndergroundDepthBand.classify(40, 999999L), UndergroundDepthBand.SHALLOW, "the shallow threshold boundary (Y=40) should still classify as SHALLOW even with a very long duration");
        helper.assertValueEqual(UndergroundDepthBand.classify(39, 0L), UndergroundDepthBand.MID, "just below the shallow threshold should classify as MID");
        helper.assertValueEqual(UndergroundDepthBand.classify(20, 999999L), UndergroundDepthBand.MID, "mid-range depth should classify as MID regardless of duration - duration alone should never escalate a mid-depth trip");
        helper.assertValueEqual(UndergroundDepthBand.classify(0, 0L), UndergroundDepthBand.MID, "the deep threshold boundary (Y=0) should still classify as MID");
        helper.assertValueEqual(UndergroundDepthBand.classify(-1, 0L), UndergroundDepthBand.DEEP, "just below the deep threshold with a short duration should classify as DEEP, not EXTREME");
        helper.assertValueEqual(UndergroundDepthBand.classify(-60, 11999L), UndergroundDepthBand.DEEP, "deep with a duration just under the long-duration threshold should stay DEEP");
        helper.assertValueEqual(UndergroundDepthBand.classify(-60, 12000L), UndergroundDepthBand.EXTREME, "deep with a duration at or over the long-duration threshold should escalate to EXTREME");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tickUndergroundTrackingRunsWithoutErrorForTamedAndUntamedCompanions(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        companion.tickUndergroundTracking();
        companion.tickUndergroundTracking();

        CompanionEntity untamed = createCompanion(helper);
        untamed.tickUndergroundTracking();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fuzzyMatchToleratesTyposScaledToWordLength(GameTestHelper helper) {
        helper.assertValueEqual(FuzzyMatch.levenshteinDistance("kitten", "sitting"), 3, "levenshteinDistance should compute the standard textbook example correctly");

        helper.assertTrue(FuzzyMatch.matches("hi", "hi"), "an exact match should always succeed regardless of word length");
        helper.assertFalse(FuzzyMatch.matches("ho", "hi"), "a short (<=3 char) keyword should require an exact match, no fuzz tolerance");

        helper.assertTrue(FuzzyMatch.matches("helo", "hello"), "a medium-length keyword should tolerate a single-character typo (one deleted letter)");
        helper.assertFalse(FuzzyMatch.matches("hxxlo", "hello"), "a medium-length keyword should not tolerate two typos");

        helper.assertTrue(FuzzyMatch.matches("feelinvz", "feelings"), "a long keyword should tolerate two-character typos");
        helper.assertFalse(FuzzyMatch.matches("xyzlings", "feelings"), "a long keyword should not tolerate three-character typos");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatNormalizerLowercasesStripsPunctuationAndSplitsOnWhitespace(GameTestHelper helper) {
        helper.assertValueEqual(ChatNormalizer.words("Hello, Rex!!  How ARE you?"), List.of("hello", "rex", "how", "are", "you"), "normalization should lowercase, strip punctuation, and split on whitespace");
        helper.assertTrue(ChatNormalizer.words("   ").isEmpty(), "whitespace-only input should normalize to no words");
        helper.assertTrue(ChatNormalizer.words("").isEmpty(), "empty input should normalize to no words");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatIntentMatchesGreetingAndFeelingsKeywordsIncludingFuzzyVariants(GameTestHelper helper) {
        helper.assertValueEqual(ChatIntent.match(List.of("hello")), Optional.of(ChatIntent.GREETING), "an exact greeting keyword should match GREETING");
        helper.assertValueEqual(ChatIntent.match(List.of("helo")), Optional.of(ChatIntent.GREETING), "a typo'd greeting keyword should still fuzzy-match GREETING");
        helper.assertValueEqual(ChatIntent.match(List.of("feelings")), Optional.of(ChatIntent.FEELINGS), "an exact feelings keyword should match FEELINGS");
        helper.assertTrue(ChatIntent.match(List.of("banana")).isEmpty(), "an unrelated word should not match any intent");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nearbyCompanionResolverFindsOwnedCompanionsByFuzzyNameAndFallsBackToNearest(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 2, 2));
        player.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);

        CompanionEntity buddy = createCompanion(helper);
        buddy.setOwnerUUID(player.getUUID());
        buddy.setTame(true, false);
        buddy.setCustomName(Component.literal("Buddy"));
        buddy.setPos(origin.getX() + 6.0, origin.getY(), origin.getZ());
        helper.getLevel().addFreshEntity(buddy);

        CompanionEntity nameless = createCompanion(helper);
        nameless.setOwnerUUID(player.getUUID());
        nameless.setTame(true, false);
        nameless.setPos(origin.getX() + 1.0, origin.getY(), origin.getZ());
        helper.getLevel().addFreshEntity(nameless);

        CompanionEntity strangersCompanion = createCompanion(helper);
        strangersCompanion.setOwnerUUID(UUID.randomUUID());
        strangersCompanion.setTame(true, false);
        strangersCompanion.setCustomName(Component.literal("Buddy"));
        strangersCompanion.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ());
        helper.getLevel().addFreshEntity(strangersCompanion);

        helper.assertValueEqual(NearbyCompanionResolver.resolveNamedAddressee(player, List.of("hey", "buddy")), Optional.of(buddy), "an exact name mention should resolve to the owned companion with that name");
        helper.assertValueEqual(NearbyCompanionResolver.resolveNamedAddressee(player, List.of("hey", "budy")), Optional.of(buddy), "a typo'd name mention should still fuzzy-resolve to the owned companion");
        helper.assertTrue(NearbyCompanionResolver.resolveNamedAddressee(player, List.of("hello", "there")).isEmpty(), "a message naming no companion should not resolve an addressee");
        helper.assertValueEqual(NearbyCompanionResolver.nearest(player), Optional.of(nameless), "with no name given, the nearest owned companion should be the fallback");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatInputListenerRespondsToNamedGreetingCancelsTheEventAndRespectsItsCooldown(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setCustomName(Component.literal("Rex"));
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        ServerChatEvent first = new ServerChatEvent(player, "hey rex", Component.literal("hey rex"));
        NeoForge.EVENT_BUS.post(first);
        helper.assertTrue(first.isCanceled(), "a chat message naming and greeting an owned companion should be recognized and canceled so it does not broadcast");

        ServerChatEvent second = new ServerChatEvent(player, "hey rex", Component.literal("hey rex"));
        NeoForge.EVENT_BUS.post(second);
        helper.assertFalse(second.isCanceled(), "a second chat-triggered response within the cooldown window must be rate-limited, not canceled");

        ServerChatEvent unrelated = new ServerChatEvent(player, "anyone want to trade diamonds", Component.literal("anyone want to trade diamonds"));
        NeoForge.EVENT_BUS.post(unrelated);
        helper.assertFalse(unrelated.isCanceled(), "ordinary chat naming no companion and matching no known intent must pass through unmodified");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatCommandMatchesFollowHomeAndStanceKeywordsIncludingFuzzyVariants(GameTestHelper helper) {
        helper.assertValueEqual(ChatCommand.match(List.of("follow")), Optional.of(ChatCommand.FOLLOW), "an exact follow keyword should match FOLLOW");
        helper.assertValueEqual(ChatCommand.match(List.of("home")), Optional.of(ChatCommand.GO_HOME), "an exact home keyword should match GO_HOME");
        helper.assertValueEqual(ChatCommand.match(List.of("aggressive")), Optional.of(ChatCommand.STANCE_AGGRESSIVE), "an exact aggressive keyword should match STANCE_AGGRESSIVE");
        helper.assertValueEqual(ChatCommand.match(List.of("defend")), Optional.of(ChatCommand.STANCE_DEFENSIVE), "the defend synonym should also match STANCE_DEFENSIVE");
        helper.assertValueEqual(ChatCommand.match(List.of("agressive")), Optional.of(ChatCommand.STANCE_AGGRESSIVE), "a typo'd stance keyword should still fuzzy-match");
        helper.assertTrue(ChatCommand.match(List.of("banana")).isEmpty(), "an unrelated word should not match any command");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatCommandHandlerAppliesFollowAndStanceChanges(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        companion.setMode(CompanionMode.STAY);
        Optional<String> followResult = ChatCommandHandler.handle(companion, player, ChatCommand.FOLLOW);
        helper.assertValueEqual(companion.getMode(), CompanionMode.FOLLOW, "the follow command should switch the companion into Follow mode");
        helper.assertTrue(followResult.isPresent(), "the follow command should give a spoken acknowledgment");

        Optional<String> stanceResult = ChatCommandHandler.handle(companion, player, ChatCommand.STANCE_AGGRESSIVE);
        helper.assertValueEqual(companion.getStance(), CombatStance.AGGRESSIVE, "the aggressive stance command should apply the real stance change");
        helper.assertTrue(stanceResult.isPresent(), "the stance command should give a spoken acknowledgment");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatCommandHandlerGoHomeAcknowledgesDifferentlyBasedOnWhetherAHomeIsSet(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        try {
            helper.assertTrue(companion.getHomePos().isEmpty(), "a fresh companion should start with no home set");
            Optional<String> noHomeResult = ChatCommandHandler.handle(companion, player, ChatCommand.GO_HOME);
            helper.assertTrue(noHomeResult.isPresent(), "the go-home command should still give a spoken acknowledgment when no home is set");

            companion.setHomePos(pos, helper.getLevel().dimension());
            helper.assertTrue(companion.getHomePos().isPresent(), "the companion should now have a home set");
            Optional<String> homeSetResult = ChatCommandHandler.handle(companion, player, ChatCommand.GO_HOME);
            helper.assertTrue(homeSetResult.isPresent(), "the go-home command should give a spoken acknowledgment once a home is set");
            helper.assertFalse(noHomeResult.equals(homeSetResult), "the no-home-set fallback and the real acknowledgment must be genuinely different lines");
        } finally {
            PendingCompanionCommandQueue.clear();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatCommandHandlerStillAppliesTheCommandWhenAcknowledgmentsAreMuted(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        try {
            ChatConfigRegistry.update(player.getUUID(), new ChatConfigSnapshot(
                    true, true,
                    Map.of(DialogueCategory.COMMAND_ACKNOWLEDGMENT, false),
                    Map.of()
            ));
            helper.assertFalse(ChatConfigRegistry.allows(player.getUUID(), DialogueCategory.COMMAND_ACKNOWLEDGMENT, player.getRandom()),
                    "test setup sanity check: this player's command acknowledgments must actually be muted");

            companion.setMode(CompanionMode.STAY);
            ChatCommandHandler.handle(companion, player, ChatCommand.FOLLOW);
            helper.assertValueEqual(companion.getMode(), CompanionMode.FOLLOW,
                    "the command's real effect must still apply even when this player has muted the in-character acknowledgment for it - "
                            + "muting is a personal chat preference, not a way to make commands silently fail");

            companion.setHomePos(pos, helper.getLevel().dimension());
            Optional<String> homeResult = ChatCommandHandler.handle(companion, player, ChatCommand.GO_HOME);
            helper.assertTrue(homeResult.isPresent(),
                    "the go-home command must still run to completion (choosing and returning a line, and enqueuing the real action) when acknowledgments are muted for this player - only this player's own delivery is suppressed, not the command itself");
        } finally {
            ChatConfigRegistry.clear(player.getUUID());
            PendingCompanionCommandQueue.clear();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatInputListenerRoutesACommandThroughToARealBehaviorChange(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setMode(CompanionMode.STAY);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        ServerChatEvent event = new ServerChatEvent(player, "follow me", Component.literal("follow me"));
        NeoForge.EVENT_BUS.post(event);
        helper.assertTrue(event.isCanceled(), "a recognized command near an owned companion should be canceled so it does not broadcast");
        helper.assertValueEqual(companion.getMode(), CompanionMode.FOLLOW, "the follow command typed in chat should apply the real mode change, not just speak a line");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void worldQueryLocatorDirectionResolvesAllEightCompassPointsAndTheSamePositionCase(GameTestHelper helper) {
        BlockPos from = new BlockPos(0, 64, 0);
        helper.assertValueEqual(WorldQueryLocator.direction(from, new BlockPos(0, 64, -10)), "north", "due negative-Z should read as north");
        helper.assertValueEqual(WorldQueryLocator.direction(from, new BlockPos(10, 64, -10)), "north-east", "positive X and negative Z should read as north-east");
        helper.assertValueEqual(WorldQueryLocator.direction(from, new BlockPos(10, 64, 0)), "east", "due positive-X should read as east");
        helper.assertValueEqual(WorldQueryLocator.direction(from, new BlockPos(10, 64, 10)), "south-east", "positive X and positive Z should read as south-east");
        helper.assertValueEqual(WorldQueryLocator.direction(from, new BlockPos(0, 64, 10)), "south", "due positive-Z should read as south");
        helper.assertValueEqual(WorldQueryLocator.direction(from, new BlockPos(-10, 64, 10)), "south-west", "negative X and positive Z should read as south-west");
        helper.assertValueEqual(WorldQueryLocator.direction(from, new BlockPos(-10, 64, 0)), "west", "due negative-X should read as west");
        helper.assertValueEqual(WorldQueryLocator.direction(from, new BlockPos(-10, 64, -10)), "north-west", "negative X and negative Z should read as north-west");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void worldQueryLocatorDescribeReportsRoundedDistanceAndHandlesTheSamePositionCase(GameTestHelper helper) {
        BlockPos from = new BlockPos(0, 64, 0);
        helper.assertValueEqual(WorldQueryLocator.describe(from, new BlockPos(30, 90, 40)), "50 blocks to the south-east", "distance should be the real horizontal-equivalent 3D distance, rounded, with the correct direction");
        helper.assertValueEqual(WorldQueryLocator.describe(from, from), "right here", "the exact same column position must not be reported as a fabricated direction");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void worldQuerySearchDeepensUntilFoundAndStillReachesTheMaximumWhenNothingExists(GameTestHelper helper) {
        BlockPos target = new BlockPos(7, 64, 7);
        List<Integer> asked = new ArrayList<>();
        Optional<BlockPos> found = WorldQueryLocator.searchWithBudget(1, 50, Long.MAX_VALUE / 2, () -> 0L, radius -> {
            asked.add(radius);
            return radius >= 9 ? target : null;
        });
        helper.assertValueEqual(found, Optional.of(target), "the search must return the first radius that finds something");
        helper.assertValueEqual(asked, List.of(1, 2, 3, 4, 6, 9), "the radius must grow by about half each step and stop as soon as something is found");

        List<Integer> never = new ArrayList<>();
        Optional<BlockPos> none = WorldQueryLocator.searchWithBudget(1, 50, Long.MAX_VALUE / 2, () -> 0L, radius -> {
            never.add(radius);
            return null;
        });
        helper.assertTrue(none.isEmpty(), "a search that finds nothing must report nothing");
        helper.assertValueEqual(never.get(never.size() - 1), 50, "a cheap search must still reach the configured maximum radius");
        for (int i = 1; i < never.size(); i++) {
            helper.assertTrue(never.get(i) > never.get(i - 1) && never.get(i) <= 50, "every step must grow the radius and never pass the maximum");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void worldQuerySearchStopsDeepeningOnceItsTimeBudgetIsSpent(GameTestHelper helper) {
        long[] now = {0L};
        List<Integer> asked = new ArrayList<>();
        Optional<BlockPos> none = WorldQueryLocator.searchWithBudget(1, 50, 30_000_000L, () -> now[0], radius -> {
            asked.add(radius);
            now[0] += 20_000_000L;
            return null;
        });
        helper.assertTrue(none.isEmpty(), "a search that runs out of budget without a hit must report nothing");
        helper.assertValueEqual(asked, List.of(1, 2), "two 20 ms steps spend a 30 ms budget, so the search must stop instead of deepening into a multi-second one");

        BlockPos target = new BlockPos(3, 64, 3);
        long[] late = {0L};
        Optional<BlockPos> lateHit = WorldQueryLocator.searchWithBudget(1, 50, 10_000_000L, () -> late[0], radius -> {
            late[0] += 50_000_000L;
            return target;
        });
        helper.assertValueEqual(lateHit, Optional.of(target), "a hit found on a step that overran the budget is still a real answer and must be returned");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void worldQueryCooldownIsPerPlayerExpiresAndClears(GameTestHelper helper) {
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();
        long start = 1000L;
        helper.assertTrue(WorldQueryCooldown.tryConsume(playerA, start), "a player's first search must be allowed");
        helper.assertFalse(WorldQueryCooldown.isReady(playerA, start + 1), "checking readiness must not need the cooldown consumed again");
        helper.assertFalse(WorldQueryCooldown.tryConsume(playerA, start + WorldQueryCooldown.COOLDOWN_TICKS - 1), "a second search inside the window must be refused");
        helper.assertTrue(WorldQueryCooldown.tryConsume(playerB, start + 1), "one player's cooldown must not affect another player");
        helper.assertTrue(WorldQueryCooldown.tryConsume(playerA, start + WorldQueryCooldown.COOLDOWN_TICKS), "the cooldown must expire after its full window");
        WorldQueryCooldown.clear(playerA);
        helper.assertTrue(WorldQueryCooldown.isReady(playerA, start + WorldQueryCooldown.COOLDOWN_TICKS + 1), "clearing a player on logout must reset their cooldown");
        WorldQueryCooldown.clear(playerB);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatQueryHandlerLocateIsRateLimitedPerPlayerAcrossCompanionsWithoutBurningTheCompanionCooldown(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity first = createCompanion(helper);
        CompanionEntity second = createCompanion(helper);
        int offset = 2;
        for (CompanionEntity companion : List.of(first, second)) {
            companion.setOwnerUUID(player.getUUID());
            companion.setTame(true, false);
            BlockPos pos = helper.absolutePos(new BlockPos(offset++, 2, 2));
            companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(companion);
        }
        WorldQueryCooldown.clear(player.getUUID());

        helper.assertTrue(ChatQueryHandler.handle(first, player, ChatQuery.VILLAGE, true).isPresent(), "the first locate query from a player must be answered");
        helper.assertTrue(
                ChatQueryHandler.handle(second, player, ChatQuery.VILLAGE, true).isEmpty(),
                "a different companion asked by the same player inside the window must not start another world search"
        );

        WorldQueryCooldown.clear(player.getUUID());
        helper.assertTrue(
                ChatQueryHandler.handle(second, player, ChatQuery.VILLAGE, true).isPresent(),
                "a refused query must not have used up the second companion's own cooldown"
        );
        WorldQueryCooldown.clear(player.getUUID());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionDialogueIsPrefixedWithTheCompanionsNameLikeAPlayersChatLine(GameTestHelper helper) {
        CompanionEntity alpha = createCompanion(helper);
        alpha.setCustomName(Component.literal("Alpha"));
        CompanionEntity bravo = createCompanion(helper);
        bravo.setCustomName(Component.literal("Bravo"));
        CompanionEntity unnamed = createCompanion(helper);

        for (CompanionEntity speaker : List.of(alpha, bravo, unnamed)) {
            Component message = speaker.formatDialogueMessage("On my way.");
            helper.assertTrue(message.getContents() instanceof TranslatableContents, "a spoken line must use vanilla's chat format so it reads like a player's");
            TranslatableContents contents = (TranslatableContents) message.getContents();
            helper.assertValueEqual(contents.getKey(), "chat.type.text", "the line must use the same translation key as a player's chat message");
            helper.assertValueEqual(((Component) contents.getArgs()[0]).getString(), speaker.getName().getString(), "the speaker's own name must lead the line");
            helper.assertValueEqual(contents.getArgs()[1], "On my way.", "the spoken text must follow the name unchanged");
        }
        helper.assertValueEqual(
                ((Component) ((TranslatableContents) alpha.formatDialogueMessage("Hi").getContents()).getArgs()[0]).getString(), "Alpha",
                "a named companion must show its custom name"
        );
        helper.assertFalse(
                alpha.formatDialogueMessage("Hi").getString().equals(bravo.formatDialogueMessage("Hi").getString()),
                "two companions saying the same words must be distinguishable in chat"
        );
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void recordOreDiscoveredTracksDistinctOresAndPersistsThroughASaveLoadRoundTrip(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        helper.assertTrue(companion.discoveredOres().isEmpty(), "a fresh companion should not have discovered any ore yet");

        companion.recordOreDiscovered(Blocks.IRON_ORE.defaultBlockState());
        companion.recordOreDiscovered(Blocks.COAL_ORE.defaultBlockState());
        companion.recordOreDiscovered(Blocks.IRON_ORE.defaultBlockState());
        helper.assertValueEqual(companion.discoveredOres().size(), 2, "recording the same ore twice must not create a duplicate entry");

        CompanionEntity copy = loadCopy(helper, companion);
        helper.assertValueEqual(copy.discoveredOres().size(), 2, "discovered-ore state must persist through an NBT save/load round trip");
        helper.assertTrue(copy.discoveredOres().contains(BuiltInRegistries.BLOCK.getKey(Blocks.IRON_ORE)), "iron ore must still be recorded after a round trip");
        helper.assertTrue(copy.discoveredOres().contains(BuiltInRegistries.BLOCK.getKey(Blocks.COAL_ORE)), "coal ore must still be recorded after a round trip");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatQueryMatchesTopicKeywordsAndFuzzyVariantsAndDistinguishesLocateFromRecallPhrasing(GameTestHelper helper) {
        helper.assertValueEqual(ChatQuery.match(List.of("seen", "any", "ore")), Optional.of(ChatQuery.ORE), "the word ore should match the ORE query");
        helper.assertValueEqual(ChatQuery.match(List.of("where's", "the", "nearest", "village")), Optional.of(ChatQuery.VILLAGE), "the word village should match the VILLAGE query");
        helper.assertValueEqual(ChatQuery.match(List.of("found", "a", "dessert")), Optional.of(ChatQuery.DESERT), "a typo'd biome keyword should still fuzzy-match DESERT");
        helper.assertTrue(ChatQuery.match(List.of("hello", "there")).isEmpty(), "an unrelated greeting should not match any query topic");

        helper.assertTrue(ChatQuery.wantsNearestLookup(List.of("where's", "the", "nearest", "village")), "a message containing nearest/where should request a locate-style lookup");
        helper.assertTrue(ChatQuery.wantsNearestLookup(List.of("what's", "the", "closest", "desert")), "closest should also request a locate-style lookup");
        helper.assertFalse(ChatQuery.wantsNearestLookup(List.of("have", "you", "seen", "any", "ore")), "a plain recall-style question must not be treated as a locate request");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatQueryHandlerAnswersOreAndStructureRecallTruthfully(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        Optional<String> oreNotFound = ChatQueryHandler.handle(companion, player, ChatQuery.ORE, false);
        helper.assertTrue(oreNotFound.isPresent(), "an ore recall query should always give a spoken answer");

        companion.recordOreDiscovered(Blocks.IRON_ORE.defaultBlockState());
        Optional<String> oreFound = ChatQueryHandler.handle(companion, player, ChatQuery.ORE, false);
        helper.assertTrue(oreFound.isPresent(), "an ore recall query should always give a spoken answer");
        helper.assertFalse(oreNotFound.equals(oreFound), "once ore has actually been found, the answer must genuinely change, never invent a find before it happened");
        helper.assertTrue(oreFound.get().toLowerCase(Locale.ROOT).contains("iron"), "the truthful answer should name the real ore that was found");

        helper.assertFalse(companion.hasFoundStructure(NotableStructure.VILLAGE), "a fresh companion should not have found a village yet");
        Optional<String> villageNotFound = ChatQueryHandler.handle(companion, player, ChatQuery.VILLAGE, false);
        companion.markStructureFound(NotableStructure.VILLAGE);
        Optional<String> villageFound = ChatQueryHandler.handle(companion, player, ChatQuery.VILLAGE, false);
        helper.assertFalse(villageNotFound.equals(villageFound), "the village recall answer must change once the companion has actually found one");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatQueryHandlerLocateGivesAnHonestNotFoundAnswerAndConsumesItsOwnCooldown(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        Optional<String> first = ChatQueryHandler.handle(companion, player, ChatQuery.VILLAGE, true);
        helper.assertTrue(first.isPresent(), "a locate query must always give a spoken answer, whether or not a village was actually found nearby");

        Optional<String> second = ChatQueryHandler.handle(companion, player, ChatQuery.VILLAGE, true);
        helper.assertTrue(second.isEmpty(), "a second locate query within the world-query cooldown window must be suppressed, since a real search is not free");

        Optional<String> oreLocateFallsBackToRecall = ChatQueryHandler.handle(companion, player, ChatQuery.ORE, true);
        helper.assertTrue(oreLocateFallsBackToRecall.isPresent(), "asking to locate ore has no positional answer, so it must gracefully fall back to the truthful recall answer instead of failing silently");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatInputListenerRoutesAQueryThroughToATruthfulAnswer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        ServerChatEvent event = new ServerChatEvent(player, "have you seen any ore", Component.literal("have you seen any ore"));
        NeoForge.EVENT_BUS.post(event);
        helper.assertTrue(event.isCanceled(), "a recognized world-state query near an owned companion should be canceled so it does not broadcast");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void conversationStateRemembersTheAddresseeAndExpiresAfterTheStickyWindow(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        try {
            helper.assertTrue(ConversationState.resolveSticky(player, 0L).isEmpty(), "a player who has never been remembered should have no sticky addressee");

            ConversationState.remember(player, companion, 100L);
            helper.assertValueEqual(ConversationState.resolveSticky(player, 100L).orElse(null), companion, "the just-addressed companion should be sticky immediately");
            helper.assertValueEqual(ConversationState.resolveSticky(player, 400L).orElse(null), companion, "the sticky addressee should still resolve well within the short window");
            helper.assertTrue(ConversationState.resolveSticky(player, 800L).isEmpty(), "the sticky addressee must expire once the short window has genuinely elapsed");
        } finally {
            ConversationState.clearAll();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void conversationStateResolveStickyRequiresTheCompanionToStillBeNearby(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        try {
            ConversationState.remember(player, companion, 100L);
            helper.assertTrue(ConversationState.resolveSticky(player, 100L).isPresent(), "the sticky addressee should resolve while still nearby");

            companion.setPos(pos.getX() + 0.5, pos.getY() + 40, pos.getZ() + 0.5);
            helper.assertTrue(ConversationState.resolveSticky(player, 100L).isEmpty(), "a sticky addressee that has wandered far away must not keep silently answering for it");
        } finally {
            ConversationState.clearAll();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void conversationStateResolveAddresseePrefersTheStickyCompanionOverAPhysicallyCloserOne(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity sticky = createCompanion(helper);
        sticky.setOwnerUUID(player.getUUID());
        sticky.setTame(true, false);
        CompanionEntity closer = createCompanion(helper);
        closer.setOwnerUUID(player.getUUID());
        closer.setTame(true, false);

        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        sticky.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 4.5);
        closer.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        helper.getLevel().addFreshEntity(sticky);
        helper.getLevel().addFreshEntity(closer);

        try {
            helper.assertValueEqual(ConversationState.resolveAddressee(player, 100L).orElse(null), closer, "with no sticky addressee yet, resolution should fall back to whichever companion is physically nearest");

            ConversationState.remember(player, sticky, 100L);
            helper.assertValueEqual(ConversationState.resolveAddressee(player, 150L).orElse(null), sticky, "once a companion is the sticky addressee, a follow-up should keep going to it, not to a different companion that merely happens to be closer");
        } finally {
            ConversationState.clearAll();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void conversationStateClearsOnPlayerLogout(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        try {
            ConversationState.remember(player, companion, 100L);
            helper.assertTrue(ConversationState.resolveSticky(player, 100L).isPresent(), "the addressee should be remembered before logout fires");

            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player));
            helper.assertTrue(ConversationState.resolveSticky(player, 100L).isEmpty(), "a real PlayerLoggedOutEvent must clear the departed player's sticky addressee, not just leak it for the life of the server");
        } finally {
            ConversationState.clearAll();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void debugLifecycleListenerClearsBarkDebugOnPlayerLogout(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();

        try {
            DebugSettings.toggleBarkDebug(player.getUUID());
            helper.assertTrue(DebugSettings.isBarkDebugEnabled(player.getUUID()), "bark debug should be enabled before logout fires");

            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player));
            helper.assertFalse(DebugSettings.isBarkDebugEnabled(player.getUUID()), "a real PlayerLoggedOutEvent must disable bark debug for the departed player, not leave it enabled forever");
        } finally {
            DebugSettings.disableBarkDebug(player.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatInputListenerRemembersTheAddresseeAfterATypedExchange(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setCustomName(Component.literal("Rex"));
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        try {
            ServerChatEvent event = new ServerChatEvent(player, "hey rex", Component.literal("hey rex"));
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(event.isCanceled(), "greeting a named companion should be answered and canceled");
            helper.assertValueEqual(
                    ConversationState.resolveSticky(player, companion.level().getGameTime()).orElse(null),
                    companion,
                    "a real typed exchange through the actual listener must remember its addressee, not just the direct-call test of ConversationState itself");
        } finally {
            ConversationState.clearAll();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void dayNightBarkGoalTransitionTriggerKeyIsCorrect(GameTestHelper helper) {
        helper.assertTrue(CompanionBarkGoal.transitionTriggerKey(true, true).isEmpty(), "no transition (day to day) should produce no trigger");
        helper.assertTrue(CompanionBarkGoal.transitionTriggerKey(false, false).isEmpty(), "no transition (night to night) should produce no trigger");
        helper.assertValueEqual(CompanionBarkGoal.transitionTriggerKey(false, true).orElse(null), "event.day", "night-to-day should trigger event.day");
        helper.assertValueEqual(CompanionBarkGoal.transitionTriggerKey(true, false).orElse(null), "event.night", "day-to-night should trigger event.night");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatConfigSnapshotDefaultAllowsEveryGatedCategoryAndUngated(GameTestHelper helper) {
        for (DialogueCategory category : ChatConfigSnapshot.GATED_CATEGORIES) {
            helper.assertTrue(ChatConfigSnapshot.DEFAULT.allows(category), "the default snapshot should allow " + category);
        }
        helper.assertTrue(ChatConfigSnapshot.DEFAULT.allows(DialogueCategory.UNGATED), "UNGATED must always be allowed regardless of configuration");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatConfigSnapshotMasterSwitchOverridesEveryGatedCategoryButNotUngated(GameTestHelper helper) {
        ChatConfigSnapshot allOff = new ChatConfigSnapshot(false, true, Map.of(), Map.of());
        for (DialogueCategory category : ChatConfigSnapshot.GATED_CATEGORIES) {
            helper.assertFalse(allOff.allows(category), "the master switch being off should short-circuit " + category + " even though its own category flag defaulted to true");
        }
        helper.assertTrue(allOff.allows(DialogueCategory.UNGATED), "the master switch must never silence a direct response like a greeting or a gift reaction");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatConfigSnapshotPerCategoryToggleOnlyAffectsThatCategory(GameTestHelper helper) {
        ChatConfigSnapshot snapshot = new ChatConfigSnapshot(true, true, Map.of(DialogueCategory.BANTER, false), Map.of());
        helper.assertFalse(snapshot.allows(DialogueCategory.BANTER), "a muted category must be blocked");
        helper.assertTrue(snapshot.allows(DialogueCategory.EVENT_BARK), "an unrelated category must be unaffected by another category's mute");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatConfigSnapshotFrequencyIsSeparateFromTheOnOffToggle(GameTestHelper helper) {
        ChatConfigSnapshot snapshot = new ChatConfigSnapshot(true, true, Map.of(), Map.of(DialogueCategory.EVENT_BARK, 0.25));
        helper.assertTrue(snapshot.allows(DialogueCategory.EVENT_BARK), "allows() only reflects the on/off state - frequency thinning is applied separately, by the registry");
        helper.assertValueEqual(snapshot.frequencyFor(DialogueCategory.EVENT_BARK), 0.25, "a configured frequency must round-trip exactly");
        helper.assertValueEqual(snapshot.frequencyFor(DialogueCategory.BANTER), 1.0, "a category with no configured frequency must default to full frequency, not zero");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatConfigRegistryDefaultsToFullyPermissiveForAPlayerWhoNeverSyncedSettings(GameTestHelper helper) {
        UUID unknownPlayer = UUID.randomUUID();
        RandomSource random = RandomSource.create();
        try {
            for (DialogueCategory category : ChatConfigSnapshot.GATED_CATEGORIES) {
                helper.assertTrue(ChatConfigRegistry.allows(unknownPlayer, category, random),
                        "a player who has never synced a config must default to fully permissive, matching behavior from before milestone 11 existed");
            }
            helper.assertTrue(ChatConfigRegistry.allowsBubble(unknownPlayer), "bubble display must also default to on");
        } finally {
            ChatConfigRegistry.clear(unknownPlayer);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chatConfigRegistryUpdateAndClearRoundTrip(GameTestHelper helper) {
        UUID playerId = UUID.randomUUID();
        RandomSource random = RandomSource.create();
        try {
            ChatConfigSnapshot muted = new ChatConfigSnapshot(false, false, Map.of(), Map.of());
            ChatConfigRegistry.update(playerId, muted);
            helper.assertFalse(ChatConfigRegistry.allows(playerId, DialogueCategory.EVENT_BARK, random), "an updated snapshot must actually take effect");
            helper.assertFalse(ChatConfigRegistry.allowsBubble(playerId), "the bubble flag must also take effect");

            ChatConfigRegistry.clear(playerId);
            helper.assertTrue(ChatConfigRegistry.allows(playerId, DialogueCategory.EVENT_BARK, random),
                    "clearing a player's entry (e.g. on logout) must fall back to the permissive default, not stay stuck muted");
        } finally {
            ChatConfigRegistry.clear(playerId);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void mutingAPlayersEventBarksDoesNotStopTheCompanionFromHavingSpoken(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId("dropzone:reluctant_pragmatist");
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        try {
            ChatConfigRegistry.update(player.getUUID(), new ChatConfigSnapshot(false, true, Map.of(), Map.of()));
            Optional<String> spoken = companion.speakLine(player, DialogueCategory.EVENT_BARK, "event.ore_found", "diamond ore");
            helper.assertTrue(spoken.isPresent(),
                    "muting a nearby player's dialogue must not stop the companion itself from choosing and returning a line - "
                            + "only that specific player's own delivery is filtered, since a different nearby player might still want to hear it");
        } finally {
            ChatConfigRegistry.clear(player.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void speakLineAtTierDefersDelayedCategoriesInsteadOfBroadcastingImmediately(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId("dropzone:reluctant_pragmatist");
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        long now = companion.level().getGameTime();
        Optional<String> spoken = companion.speakLineAtTier(DialogueCategory.CHAT_RESPONSE, "greeting", "", RelationshipTier.STRANGER);
        helper.assertTrue(spoken.isPresent(), "a line should still be chosen and returned immediately, even though delivery is deferred");
        helper.assertValueEqual(companion.pendingSpeechCount(), 1, "a delayed category must queue a pending speech rather than broadcasting on the spot");

        companion.tickPendingSpeech(now);
        helper.assertValueEqual(companion.pendingSpeechCount(), 1, "ticking before the delay has elapsed must not fire it early");

        companion.tickPendingSpeech(now + 100L);
        helper.assertValueEqual(companion.pendingSpeechCount(), 0, "ticking well past the delay must fire and clear the pending speech");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void speakLineAtTierBroadcastsInstantCategoriesImmediately(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId("dropzone:reluctant_pragmatist");
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        companion.speakLineAtTier(DialogueCategory.EVENT_BARK, "greeting", "", RelationshipTier.STRANGER);
        helper.assertValueEqual(companion.pendingSpeechCount(), 0,
                "event barks (which include combat-reaction/witnessed-recovery lines) must stay instant, never queued - helping out in combat should never wait on a conversational pause");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pendingSpeechWaitsForTheCompanionToWakeUpInsteadOfBeingDropped(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId("dropzone:reluctant_pragmatist");
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        long now = companion.level().getGameTime();
        companion.speakLineAtTier(DialogueCategory.COMMAND_ACKNOWLEDGMENT, "greeting", "", RelationshipTier.STRANGER);
        helper.assertValueEqual(companion.pendingSpeechCount(), 1, "a pending speech should be queued before the sleep check matters");

        companion.startSleeping(pos);
        companion.tickPendingSpeech(now + 100L);
        helper.assertValueEqual(companion.pendingSpeechCount(), 1,
                "a companion that fell asleep during the delay window must keep the pending line queued rather than dropping it - the player is still owed a response");

        companion.stopSleeping();
        companion.tickPendingSpeech(now + 100L);
        helper.assertValueEqual(companion.pendingSpeechCount(), 0,
                "once the companion wakes back up, the queued line must still fire rather than having been lost while asleep");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void personalityRosterEntriesCoverTheWholeRegistrySortedByDisplayName(GameTestHelper helper) {
        List<PersonalityRosterPayload.Entry> roster = PersonalityRegistry.rosterEntries();
        helper.assertValueEqual(roster.size(), PersonalityRegistry.all().size(), "the roster sent to clients must cover every registered personality, none dropped or duplicated");

        for (int i = 1; i < roster.size(); i++) {
            helper.assertTrue(
                    roster.get(i - 1).displayName().compareTo(roster.get(i).displayName()) <= 0,
                    "the roster must be sorted alphabetically by display name, so a client's picker order is stable and deterministic run to run - unlike the auto-assign fallback's own Map-iteration-order bug this session already hit once"
            );
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationSingleFollowerTargetsTheBlockDirectlyBehindTheOwner(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(8, 2, 2));

        helper.runAfterDelay(10, () -> {
            enlistFollower(companion, owner);
            Optional<BlockPos> target = FormationResolver.targetFor(companion, owner);
            helper.assertTrue(target.isPresent(), "expected a formation target on open ground");
            helper.assertValueEqual(target.get(), helper.absolutePos(new BlockPos(8, 2, 7)), "single follower slot");
            helper.assertFalse(FormationResolver.isSingleFile(owner.getUUID()), "open ground should not collapse the formation");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationTwoFollowersFlankBehindTheOwnerOnDistinctBlocks(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity first = spawnFollowerCandidate(helper, new BlockPos(6, 2, 2));
        CompanionEntity second = spawnFollowerCandidate(helper, new BlockPos(10, 2, 2));

        helper.runAfterDelay(10, () -> {
            enlistFollower(first, owner);
            enlistFollower(second, owner);
            Set<BlockPos> targets = Set.of(
                    FormationResolver.targetFor(first, owner).orElseThrow(),
                    FormationResolver.targetFor(second, owner).orElseThrow());
            Set<BlockPos> expected = Set.of(helper.absolutePos(new BlockPos(7, 2, 7)), helper.absolutePos(new BlockPos(9, 2, 7)));
            helper.assertValueEqual(targets, expected, "two followers should flank the block behind the owner");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationStepsUpOneBlockForARaisedSlot(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(7, 2, 7)), Blocks.STONE.defaultBlockState());
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity first = spawnFollowerCandidate(helper, new BlockPos(6, 2, 2));
        CompanionEntity second = spawnFollowerCandidate(helper, new BlockPos(10, 2, 2));

        helper.runAfterDelay(10, () -> {
            enlistFollower(first, owner);
            enlistFollower(second, owner);
            Set<BlockPos> targets = Set.of(
                    FormationResolver.targetFor(first, owner).orElseThrow(),
                    FormationResolver.targetFor(second, owner).orElseThrow());
            Set<BlockPos> expected = Set.of(helper.absolutePos(new BlockPos(7, 3, 7)), helper.absolutePos(new BlockPos(9, 2, 7)));
            helper.assertValueEqual(targets, expected, "a one-block step should lift the slot rather than reject it");
            helper.assertFalse(FormationResolver.isSingleFile(owner.getUUID()), "a one-block step must not collapse the formation");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationCollapsesToSingleFileWhenASideSlotIsWalledOff(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(9, 2, 7)), Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(9, 3, 7)), Blocks.STONE.defaultBlockState());
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity first = spawnFollowerCandidate(helper, new BlockPos(6, 2, 2));
        CompanionEntity second = spawnFollowerCandidate(helper, new BlockPos(10, 2, 2));

        helper.runAfterDelay(10, () -> {
            enlistFollower(first, owner);
            enlistFollower(second, owner);
            Set<BlockPos> targets = Set.of(
                    FormationResolver.targetFor(first, owner).orElseThrow(),
                    FormationResolver.targetFor(second, owner).orElseThrow());
            helper.assertTrue(FormationResolver.isSingleFile(owner.getUUID()), "a walled-off slot should collapse the formation");
            Set<BlockPos> expected = Set.of(helper.absolutePos(new BlockPos(8, 2, 7)), helper.absolutePos(new BlockPos(8, 2, 6)));
            helper.assertValueEqual(targets, expected, "single file should trail the owner's own footsteps");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationCollapsesToSingleFileOnAOneBlockWideBridge(GameTestHelper helper) {
        for (int z = 0; z <= 15; z++) {
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(8, 3, z)), Blocks.STONE.defaultBlockState());
        }
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 4, 4, 8);
        CompanionEntity first = spawnFollowerCandidate(helper, new BlockPos(8, 4, 0));
        CompanionEntity second = spawnFollowerCandidate(helper, new BlockPos(8, 4, 1));

        helper.runAfterDelay(10, () -> {
            enlistFollower(first, owner);
            enlistFollower(second, owner);
            Set<BlockPos> targets = Set.of(
                    FormationResolver.targetFor(first, owner).orElseThrow(),
                    FormationResolver.targetFor(second, owner).orElseThrow());
            helper.assertTrue(FormationResolver.isSingleFile(owner.getUUID()), "slots hanging over the drop should collapse the formation");
            Set<BlockPos> expected = Set.of(helper.absolutePos(new BlockPos(8, 4, 7)), helper.absolutePos(new BlockPos(8, 4, 6)));
            helper.assertValueEqual(targets, expected, "single file on a bridge should stay on the bridge");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationFallsBackToPlainFollowingWhileTheOwnerStaysAirborne(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(8, 2, 2));

        helper.runAfterDelay(10, () -> {
            enlistFollower(companion, owner);
            helper.assertTrue(FormationResolver.targetFor(companion, owner).isPresent(), "test setup: expected a slot while grounded");
            owner.setOnGround(false);
            for (int i = 0; i < 11; i++) {
                FormationResolver.recordOwnerStep(owner);
            }
            helper.assertTrue(FormationResolver.targetFor(companion, owner).isEmpty(), "a long-airborne owner should disable the formation");
            helper.assertValueEqual(CompanionFollowGoal.followTarget(companion, owner), owner.position(), "fallback follow target");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void followGoalPathsToTheFormationSlotNotTheOwner(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(8, 2, 2));
        CompanionFollowGoal followGoal = new CompanionFollowGoal(companion, 1.0D, 3.0F, 1.5F);

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(companion.onGround(), "test setup: companion should have settled onto the floor by now");
            enlistFollower(companion, owner);
            BlockPos slot = helper.absolutePos(new BlockPos(8, 2, 7));
            helper.assertValueEqual(FormationResolver.targetFor(companion, owner).orElseThrow(), slot, "test setup: slot");
            helper.assertTrue(followGoal.canUse(), "expected the follow goal to want control with the slot far away");
            followGoal.start();
            followGoal.tick();
            Path path = companion.getNavigation().getPath();
            helper.assertTrue(path != null, "expected the follow goal to request a path");
            helper.assertValueEqual(path.getTarget(), slot, "the follow goal should path to the formation slot");
            helper.assertTrue(path.canReach(), "the slot path should reach the slot itself");
            helper.assertValueEqual(path.getEndNode().asBlockPos(), slot, "the slot path should end in the slot, not one block short");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationManualSlotWinsAndTheOtherFollowerFillsBesideIt(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity pinned = spawnFollowerCandidate(helper, new BlockPos(6, 2, 2));
        CompanionEntity automatic = spawnFollowerCandidate(helper, new BlockPos(10, 2, 2));
        pinned.setManualFormationSlot(new FormationSlot(0, 1));

        helper.runAfterDelay(10, () -> {
            enlistFollower(pinned, owner);
            enlistFollower(automatic, owner);
            helper.assertValueEqual(FormationResolver.targetFor(pinned, owner).orElseThrow(),
                    helper.absolutePos(new BlockPos(8, 2, 7)), "a manual slot should be honoured");
            helper.assertValueEqual(FormationResolver.targetFor(automatic, owner).orElseThrow(),
                    helper.absolutePos(new BlockPos(9, 2, 7)), "the automatic follower should take the next free cell in the row");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void formationManualSlotRoundTripsThroughNbtAndDefaultsToAutomatic(GameTestHelper helper) {
        CompanionEntity pinned = createCompanion(helper);
        pinned.setManualFormationSlot(new FormationSlot(-1, 1));
        helper.assertValueEqual(loadCopy(helper, pinned).getManualFormationSlot(), Optional.of(new FormationSlot(-1, 1)),
                "manual slot did not round-trip");

        CompanionEntity fresh = createCompanion(helper);
        helper.assertTrue(fresh.getManualFormationSlot().isEmpty(), "a fresh companion should be automatic");
        helper.assertTrue(loadCopy(helper, fresh).getManualFormationSlot().isEmpty(), "a save without the keys should load as automatic");

        CompoundTag corrupt = pinned.saveWithoutId(new CompoundTag());
        corrupt.putInt("FormationSlotCol", 0);
        corrupt.putInt("FormationSlotRow", 0);
        CompanionEntity loadedCorrupt = createCompanion(helper);
        loadedCorrupt.load(corrupt);
        helper.assertTrue(loadedCorrupt.getManualFormationSlot().isEmpty(), "the centre cell must never load as a manual slot");
        helper.succeed();
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void followGoalHoldsItsSlotWhileTheOwnerKeepsMoving(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(8, 2, 7));
        CompanionFollowGoal followGoal = new CompanionFollowGoal(companion, 1.0D, 3.0F, 1.5F);

        helper.runAfterDelay(10, () -> {
            walkOwnerSouth(helper, owner, 8, 2, 4, 8);
            enlistFollower(companion, owner);
            helper.assertValueEqual(FormationResolver.targetFor(companion, owner).orElseThrow(),
                    helper.absolutePos(new BlockPos(8, 2, 7)), "test setup: slot");
            helper.assertTrue(FormationResolver.isOwnerMoving(owner), "test setup: the owner should count as moving right after stepping");
            followGoal.start();
            helper.assertTrue(followGoal.canContinueToUse(), "standing in the slot must not end the goal while the owner is still moving");
            helper.assertTrue(companion.getNavigation().isDone(), "holding position in the slot must not request a path");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void followGoalStopsInItsSlotOnceTheOwnerStandsStill(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(8, 2, 7));
        CompanionFollowGoal followGoal = new CompanionFollowGoal(companion, 1.0D, 3.0F, 1.5F);

        helper.runAfterDelay(30, () -> {
            enlistFollower(companion, owner);
            helper.assertFalse(FormationResolver.isOwnerMoving(owner), "test setup: the owner should count as standing still after 30 ticks");
            followGoal.start();
            helper.assertFalse(followGoal.canContinueToUse(), "standing in the slot with a stationary owner should end the goal");
            helper.assertFalse(followGoal.canUse(), "a follower already in its slot must not restart while the owner stands still");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void followGoalStartsTwoBlocksOutWhileTheOwnerIsMoving(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(8, 2, 5));
        CompanionFollowGoal followGoal = new CompanionFollowGoal(companion, 1.0D, 3.0F, 1.5F);

        helper.runAfterDelay(10, () -> {
            walkOwnerSouth(helper, owner, 8, 2, 4, 8);
            enlistFollower(companion, owner);
            helper.assertTrue(followGoal.canUse(), "two blocks from the slot of a moving owner should already start the follow goal");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void followGoalWaitsForTheStartDistanceWhileTheOwnerStandsStill(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(8, 2, 5));
        CompanionFollowGoal followGoal = new CompanionFollowGoal(companion, 1.0D, 3.0F, 1.5F);

        helper.runAfterDelay(30, () -> {
            enlistFollower(companion, owner);
            helper.assertFalse(followGoal.canUse(), "two blocks from the slot of a stationary owner should not start the follow goal");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void crossDimensionAutoRecallWakesOnlyFollowModeCompanionsRegisteredElsewhere(GameTestHelper helper) {
        UUID ownerId = UUID.randomUUID();
        MinecraftServer server = helper.getLevel().getServer();
        CompanionEntity follower = spawnFollowerCandidate(helper, new BlockPos(4, 2, 4));
        CompanionEntity homebody = spawnFollowerCandidate(helper, new BlockPos(8, 2, 4));
        follower.setOwnerUUID(ownerId);
        follower.setMode(CompanionMode.FOLLOW);
        CompanionRegistry.refresh(follower);
        homebody.setOwnerUUID(ownerId);
        homebody.setMode(CompanionMode.HOME);
        CompanionRegistry.refresh(homebody);

        try {
            List<UUID> toAnotherDimension = CompanionCrossDimensionRecallListener.autoRecallCandidates(server, ownerId, Level.NETHER);
            helper.assertValueEqual(toAnotherDimension, List.of(follower.getUUID()),
                    "only the Follow-mode companion should be woken and recalled when its owner enters another dimension; "
                            + "a Home-mode one stays at its base and must not have its chunk loaded for a command that would be dropped");
            List<UUID> withinThisDimension = CompanionCrossDimensionRecallListener.autoRecallCandidates(server, ownerId, helper.getLevel().dimension());
            helper.assertTrue(withinThisDimension.isEmpty(), "companions already registered in the destination dimension are never recalled");
        } finally {
            CompanionRegistry.forget(server, follower.getUUID());
            CompanionRegistry.forget(server, homebody.getUUID());
        }
        helper.succeed();
    }

    private static BlockPos preparePlatformInFarChunk(ServerLevel level, ChunkPos chunk) {
        level.setChunkForced(chunk.x, chunk.z, true);
        level.getChunk(chunk.x, chunk.z);
        BlockPos floor = new BlockPos(chunk.getMiddleBlockX(), 200, chunk.getMiddleBlockZ());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(floor.offset(dx, 0, dz), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        return floor.above();
    }

    @GameTest(template = "empty", timeoutTicks = 800, batch = "farRecall")
    public static void aCompanionWhoseChunkHasUnloadedIsWokenAndSummonedToItsOwner(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        ServerPlayer owner = placeMockOwner(helper, 4, 4);
        ServerLevel level = helper.getLevel();
        ChunkPos farChunk = new ChunkPos(300, 300);
        BlockPos farSpot = preparePlatformInFarChunk(level, farChunk);
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        companion.setPos(farSpot.getX() + 0.5D, farSpot.getY(), farSpot.getZ() + 0.5D);
        companion.setMode(CompanionMode.STAY);
        level.addFreshEntity(companion);
        UUID companionId = companion.getUUID();
        awaitSummonOfAnUnloadedCompanion(helper, owner, companionId, farSpot, null, farChunk);
    }

    @GameTest(template = "empty", timeoutTicks = 800, batch = "farRecall")
    public static void aCompanionWhoseRegisteredChunkIsNextToHerRealOneIsStillSummoned(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        ServerPlayer owner = placeMockOwner(helper, 4, 4);
        ServerLevel level = helper.getLevel();
        ChunkPos registeredChunk = new ChunkPos(400, 400);
        ChunkPos realChunk = new ChunkPos(401, 400);
        BlockPos registeredSpot = preparePlatformInFarChunk(level, registeredChunk);
        BlockPos realSpot = preparePlatformInFarChunk(level, realChunk);
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        companion.setPos(registeredSpot.getX() + 0.5D, registeredSpot.getY(), registeredSpot.getZ() + 0.5D);
        companion.setMode(CompanionMode.STAY);
        level.addFreshEntity(companion);
        companion.setPos(realSpot.getX() + 0.5D, realSpot.getY(), realSpot.getZ() + 0.5D);
        UUID companionId = companion.getUUID();
        awaitSummonOfAnUnloadedCompanion(helper, owner, companionId, realSpot, registeredChunk, registeredChunk, realChunk);
    }

    private static void awaitSummonOfAnUnloadedCompanion(GameTestHelper helper, ServerPlayer owner, UUID companionId, BlockPos whereSheIs,
                                                         @Nullable ChunkPos chunkTheRegistryMustStillHold, ChunkPos... heldChunks) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Runnable cleanUp = () -> {
            CompanionRegistry.forget(server, companionId);
            for (ChunkPos chunk : heldChunks) {
                level.setChunkForced(chunk.x, chunk.z, false);
            }
        };
        int[] phase = {0};
        long[] enqueuedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            try {
                if (phase[0] == 0) {
                    if (level.getEntity(companionId) != null) {
                        for (ChunkPos chunk : heldChunks) {
                            level.setChunkForced(chunk.x, chunk.z, false);
                        }
                        phase[0] = 1;
                    } else {
                        helper.assertTrue(tick < 100L, "test setup: the companion never became reachable in her forced chunk");
                    }
                    return;
                }
                if (phase[0] == 1) {
                    boolean unloaded = level.getEntity(companionId) == null
                            && Arrays.stream(heldChunks).noneMatch(chunk -> level.hasChunk(chunk.x, chunk.z));
                    if (!unloaded) {
                        helper.assertTrue(tick < 300L, "test setup: the far chunks never unloaded");
                        return;
                    }
                    if (chunkTheRegistryMustStillHold != null) {
                        helper.assertValueEqual(CompanionRegistry.ownedBy(server, owner.getUUID()).get(companionId).chunkPos(), chunkTheRegistryMustStillHold,
                                "test setup: the registry should still hold the chunk she was in when she joined");
                    }
                    enqueuedAt[0] = tick;
                    phase[0] = 2;
                    PendingCompanionCommandQueue.enqueue(server, companionId, owner.getUUID(), PendingCompanionCommandQueue.Action.SUMMON);
                    return;
                }
                if (level.getEntity(companionId) instanceof CompanionEntity arrived && arrived.distanceToSqr(owner) < 100.0D) {
                    helper.assertValueEqual(arrived.getMode(), CompanionMode.FOLLOW, "a summoned companion follows");
                    cleanUp.run();
                    helper.succeed();
                } else {
                    helper.assertTrue(tick - enqueuedAt[0] < 250L, "the summoned companion never reached its owner within 250 ticks of the request; she was at " + whereSheIs);
                }
            } catch (RuntimeException failure) {
                cleanUp.run();
                throw failure;
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = "farRecall")
    public static void aCompanionSentHomeToAnUnloadedChunkWaitsForItAndThenArrives(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        ServerPlayer owner = placeMockOwner(helper, 4, 4);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ChunkPos homeChunk = new ChunkPos(350, 350);
        BlockPos homeSpot = preparePlatformInFarChunk(level, homeChunk);
        level.setChunkForced(homeChunk.x, homeChunk.z, false);

        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        BlockPos start = helper.absolutePos(new BlockPos(6, 2, 6));
        companion.setPos(start.getX() + 0.5D, start.getY(), start.getZ() + 0.5D);
        level.addFreshEntity(companion);
        companion.setMode(CompanionMode.FOLLOW);
        companion.setHomePos(homeSpot, level.dimension());
        UUID companionId = companion.getUUID();
        Runnable cleanUp = () -> {
            CompanionRegistry.forget(server, companionId);
            companion.discard();
            level.setChunkForced(homeChunk.x, homeChunk.z, false);
        };

        long[] enqueuedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            try {
                if (enqueuedAt[0] < 0L) {
                    if (!level.hasChunkAt(homeSpot)) {
                        enqueuedAt[0] = tick;
                        PendingCompanionCommandQueue.enqueue(server, companionId, owner.getUUID(), PendingCompanionCommandQueue.Action.HOME);
                    } else {
                        helper.assertTrue(tick < 200L, "test setup: the home chunk never unloaded");
                    }
                    return;
                }
                if (companion.getMode() == CompanionMode.HOME && companion.position().distanceToSqr(Vec3.atBottomCenterOf(homeSpot)) < 9.0D) {
                    cleanUp.run();
                    helper.succeed();
                } else {
                    helper.assertTrue(tick - enqueuedAt[0] < 250L, "the companion never reached a home in an unloaded chunk within 250 ticks of the request; she is at " + companion.position());
                }
            } catch (RuntimeException failure) {
                cleanUp.run();
                throw failure;
            }
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationAssignmentRejectsStrangersTheCentreAndOutOfRangeSlots(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(8, 2, 2));
        companion.setOwnerUUID(owner.getUUID());
        CompanionRegistry.refresh(companion);
        MinecraftServer server = helper.getLevel().getServer();

        helper.assertValueEqual(FormationAssignment.apply(server, stranger, companion.getUUID(), 0, 1),
                FormationAssignment.Result.NOT_OWNER, "a stranger must be rejected");
        helper.assertValueEqual(FormationAssignment.apply(server, owner, companion.getUUID(), 3, 1),
                FormationAssignment.Result.INVALID_SLOT, "an out-of-range slot must be rejected");
        helper.assertValueEqual(FormationAssignment.apply(server, owner, UUID.randomUUID(), 0, 1),
                FormationAssignment.Result.NOT_LOADED, "an unknown companion must be reported as not loaded");
        helper.assertTrue(companion.getManualFormationSlot().isEmpty(), "rejected requests must not change the slot");
        helper.assertValueEqual(FormationAssignment.apply(server, owner, companion.getUUID(), 0, 1),
                FormationAssignment.Result.ASSIGNED, "the owner may assign a valid slot");
        helper.assertValueEqual(companion.getManualFormationSlot(), Optional.of(new FormationSlot(0, 1)), "assigned slot");
        helper.assertValueEqual(FormationAssignment.apply(server, owner, companion.getUUID(), 0, 0),
                FormationAssignment.Result.CLEARED, "the centre clears the assignment back to automatic");
        helper.assertTrue(companion.getManualFormationSlot().isEmpty(), "cleared slot");
        helper.succeed();
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationAssignmentSwapsWithTheCompanionHoldingThatSlot(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        CompanionEntity first = spawnFollowerCandidate(helper, new BlockPos(6, 2, 2));
        CompanionEntity second = spawnFollowerCandidate(helper, new BlockPos(10, 2, 2));
        for (CompanionEntity companion : List.of(first, second)) {
            companion.setOwnerUUID(owner.getUUID());
            CompanionRegistry.refresh(companion);
        }
        MinecraftServer server = helper.getLevel().getServer();

        FormationAssignment.apply(server, owner, first.getUUID(), -1, 1);
        FormationAssignment.apply(server, owner, second.getUUID(), 1, 1);
        helper.assertValueEqual(FormationAssignment.apply(server, owner, second.getUUID(), -1, 1),
                FormationAssignment.Result.SWAPPED, "taking a slot another companion holds manually should swap");
        helper.assertValueEqual(second.getManualFormationSlot(), Optional.of(new FormationSlot(-1, 1)), "the requester takes the slot");
        helper.assertValueEqual(first.getManualFormationSlot(), Optional.of(new FormationSlot(1, 1)), "the previous holder takes the requester's old slot");

        FormationAssignment.apply(server, owner, first.getUUID(), 0, 0);
        helper.assertValueEqual(FormationAssignment.apply(server, owner, first.getUUID(), -1, 1),
                FormationAssignment.Result.SWAPPED, "an automatic requester still swaps");
        helper.assertValueEqual(first.getManualFormationSlot(), Optional.of(new FormationSlot(-1, 1)), "the automatic requester takes the slot");
        helper.assertTrue(second.getManualFormationSlot().isEmpty(), "the previous holder becomes automatic when the requester had no slot");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionListingReportsEachCompanionsLivePosition(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos ownerPos = helper.absolutePos(new BlockPos(8, 2, 8));
        owner.setPos(ownerPos.getX() + 0.5, ownerPos.getY(), ownerPos.getZ() + 0.5);

        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        companion.setOwnerUUID(owner.getUUID());
        BlockPos startPos = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(startPos.getX() + 0.5, startPos.getY(), startPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setMode(CompanionMode.STAY);

        MinecraftServer server = helper.getLevel().getServer();
        CompanionListPayload.Entry listed = listedEntryFor(CompanionListing.build(server, owner), companion);
        helper.assertValueEqual(listed.position(), startPos, "listed position right after registering");
        helper.assertValueEqual(listed.dimensionId(), helper.getLevel().dimension().location().toString(), "listed dimension");

        BlockPos movedPos = helper.absolutePos(new BlockPos(12, 2, 12));
        companion.setPos(movedPos.getX() + 0.5, movedPos.getY(), movedPos.getZ() + 0.5);
        CompanionListPayload.Entry relisted = listedEntryFor(CompanionListing.build(server, owner), companion);
        helper.assertValueEqual(relisted.position(), movedPos,
                "listed position of a loaded companion must be live rather than waiting for the registry's 20-tick refresh");
        helper.succeed();
    }

    private static CompanionListPayload.Entry listedEntryFor(CompanionListPayload payload, CompanionEntity companion) {
        return payload.entries().stream()
                .filter(entry -> entry.companionId().equals(companion.getUUID()))
                .findFirst()
                .orElseThrow();
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void companionListingReportsFollowingAndEffectiveSlots(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity first = spawnFollowerCandidate(helper, new BlockPos(6, 2, 2));
        CompanionEntity second = spawnFollowerCandidate(helper, new BlockPos(10, 2, 2));
        CompanionEntity homebody = spawnFollowerCandidate(helper, new BlockPos(12, 2, 2));
        homebody.setManualFormationSlot(new FormationSlot(2, -2));

        helper.runAfterDelay(10, () -> {
            enlistFollower(first, owner);
            enlistFollower(second, owner);
            homebody.setOwnerUUID(owner.getUUID());
            homebody.setMode(CompanionMode.HOME);
            CompanionRegistry.refresh(homebody);

            CompanionListPayload payload = CompanionListing.build(helper.getLevel().getServer(), owner);
            helper.assertValueEqual(payload.entries().size(), 3, "all three owned companions should be listed");
            Set<FormationSlot> followingSlots = new HashSet<>();
            for (CompanionListPayload.Entry entry : payload.entries()) {
                if (entry.companionId().equals(homebody.getUUID())) {
                    helper.assertFalse(entry.following(), "a Home-mode companion is not in the follow group");
                    helper.assertTrue(entry.manualSlot(), "the manual flag should be reported");
                    helper.assertValueEqual(entry.slot(), Optional.of(new FormationSlot(2, -2)), "a non-follower reports its manual slot");
                } else {
                    helper.assertTrue(entry.following(), "followers should be reported as following");
                    helper.assertFalse(entry.manualSlot(), "automatic followers should not be flagged manual");
                    followingSlots.add(entry.slot().orElseThrow());
                }
            }
            helper.assertValueEqual(followingSlots, Set.of(new FormationSlot(-1, 1), new FormationSlot(1, 1)),
                    "the listing should carry the same effective slots the followers use");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void followGoalKeepsItsPathWhenARecalcLandsMidAir(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(8, 2, 2));
        CompanionFollowGoal followGoal = new CompanionFollowGoal(companion, 1.0D, 3.0F, 1.5F);

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(companion.onGround(), "test setup: companion should have settled onto the floor by now");
            enlistFollower(companion, owner);
            followGoal.start();
            followGoal.tick();
            helper.assertTrue(companion.getNavigation().getPath() != null, "test setup: the first tick should request a path");
            companion.setOnGround(false);
            for (int i = 0; i < 6; i++) {
                followGoal.tick();
            }
            helper.assertTrue(companion.getNavigation().getPath() != null,
                    "a recalc that lands while the companion is airborne must keep the path it is already following");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationRejectsASlotThePathfinderWouldNotStandOn(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(7, 1, 7)), Blocks.MAGMA_BLOCK.defaultBlockState());
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity first = spawnFollowerCandidate(helper, new BlockPos(6, 2, 2));
        CompanionEntity second = spawnFollowerCandidate(helper, new BlockPos(10, 2, 2));

        helper.runAfterDelay(10, () -> {
            enlistFollower(first, owner);
            enlistFollower(second, owner);
            Set<BlockPos> targets = Set.of(
                    FormationResolver.targetFor(first, owner).orElseThrow(),
                    FormationResolver.targetFor(second, owner).orElseThrow());
            helper.assertTrue(FormationResolver.isSingleFile(owner.getUUID()), "a slot over magma must count as unsafe");
            Set<BlockPos> expected = Set.of(helper.absolutePos(new BlockPos(8, 2, 7)), helper.absolutePos(new BlockPos(8, 2, 6)));
            helper.assertValueEqual(targets, expected, "the group should fall into single file behind the owner");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationCollapsesWhenADiagonalSlotIsFencedOff(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(7, 2, 8)), Blocks.OAK_FENCE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(8, 2, 7)), Blocks.OAK_FENCE.defaultBlockState());
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity first = spawnFollowerCandidate(helper, new BlockPos(6, 2, 2));
        CompanionEntity second = spawnFollowerCandidate(helper, new BlockPos(10, 2, 2));

        helper.runAfterDelay(10, () -> {
            enlistFollower(first, owner);
            enlistFollower(second, owner);
            Set<BlockPos> targets = Set.of(
                    FormationResolver.targetFor(first, owner).orElseThrow(),
                    FormationResolver.targetFor(second, owner).orElseThrow());
            helper.assertTrue(FormationResolver.isSingleFile(owner.getUUID()), "a diagonal slot walled off by fences must count as unsafe");
            Set<BlockPos> expected = Set.of(helper.absolutePos(new BlockPos(8, 2, 6)), helper.absolutePos(new BlockPos(8, 2, 5)));
            helper.assertValueEqual(targets, expected, "single file should skip the fenced crumb and use the next ones");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationPlacesSlotsOnDirtPathsAndCarpets(GameTestHelper helper) {
        layFormationFloor(helper, 0);
        layFormationFloor(helper, 1);
        for (int z = 4; z <= 8; z++) {
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(8, 1, z)), Blocks.DIRT_PATH.defaultBlockState());
        }
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(7, 1, 7)), Blocks.DIRT_PATH.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(9, 2, 7)), Blocks.RED_CARPET.defaultBlockState());
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 1.9375D, 4, 8);
        CompanionEntity first = spawnFollowerCandidate(helper, new BlockPos(6, 2, 2));
        CompanionEntity second = spawnFollowerCandidate(helper, new BlockPos(10, 2, 2));

        helper.runAfterDelay(10, () -> {
            enlistFollower(first, owner);
            enlistFollower(second, owner);
            Set<BlockPos> targets = Set.of(
                    FormationResolver.targetFor(first, owner).orElseThrow(),
                    FormationResolver.targetFor(second, owner).orElseThrow());
            helper.assertFalse(FormationResolver.isSingleFile(owner.getUUID()), "partial-height floors must not collapse the formation");
            Set<BlockPos> expected = Set.of(helper.absolutePos(new BlockPos(7, 2, 7)), helper.absolutePos(new BlockPos(9, 2, 7)));
            helper.assertValueEqual(targets, expected, "slots should sit where the pathfinder puts its nodes: above a dirt path, inside a carpet cell");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void formationSingleFileStaysOnADirtPath(GameTestHelper helper) {
        layFormationFloor(helper, 0);
        layFormationFloor(helper, 1);
        for (int z = 4; z <= 8; z++) {
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(8, 1, z)), Blocks.DIRT_PATH.defaultBlockState());
        }
        for (int x : new int[] {7, 9}) {
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 2, 7)), Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 3, 7)), Blocks.STONE.defaultBlockState());
        }
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 1.9375D, 4, 8);
        CompanionEntity first = spawnFollowerCandidate(helper, new BlockPos(6, 2, 2));
        CompanionEntity second = spawnFollowerCandidate(helper, new BlockPos(10, 2, 2));

        helper.runAfterDelay(10, () -> {
            enlistFollower(first, owner);
            enlistFollower(second, owner);
            Set<BlockPos> targets = Set.of(
                    FormationResolver.targetFor(first, owner).orElseThrow(),
                    FormationResolver.targetFor(second, owner).orElseThrow());
            helper.assertTrue(FormationResolver.isSingleFile(owner.getUUID()), "walled-off flanks should collapse the formation");
            Set<BlockPos> expected = Set.of(helper.absolutePos(new BlockPos(8, 2, 7)), helper.absolutePos(new BlockPos(8, 2, 6)));
            helper.assertValueEqual(targets, expected, "the single-file line should stand on the dirt path cells the owner walked, at the pathfinder's node above each");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void followTeleportLandsInTheFormationSlot(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(2, 2, 0));

        helper.runAfterDelay(10, () -> {
            enlistFollower(companion, owner);
            BlockPos slot = helper.absolutePos(new BlockPos(8, 2, 7));
            helper.assertValueEqual(FormationResolver.targetFor(companion, owner).orElseThrow(), slot, "test setup: slot");
            companion.getNavigation().moveTo(owner, 1.0D);
            companion.tryToTeleportToOwner();
            helper.assertValueEqual(companion.blockPosition(), slot, "the tether teleport should land in the formation slot");
            helper.assertTrue(companion.getNavigation().isDone(), "teleporting should stop any path in progress");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    @SuppressWarnings("removal")
    public static void followTeleportFallsBackToVanillaWithoutASlot(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        walkOwnerSouth(helper, owner, 8, 2, 4, 8);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(2, 2, 0));

        helper.runAfterDelay(10, () -> {
            enlistFollower(companion, owner);
            owner.setOnGround(false);
            for (int i = 0; i < 11; i++) {
                FormationResolver.recordOwnerStep(owner);
            }
            helper.assertTrue(FormationResolver.targetFor(companion, owner).isEmpty(), "test setup: no slot while the owner is airborne");
            companion.tryToTeleportToOwner();
            helper.assertTrue(companion.distanceToSqr(owner) <= 4.5D * 4.5D,
                    "without a slot the vanilla teleport should still bring the companion to the owner's side");
            helper.assertTrue(companion.distanceToSqr(owner) >= 2.0D * 2.0D - 1.0D,
                    "the vanilla teleport keeps its minimum spacing from the owner");
            helper.succeed();
        });
    }

    private static void layFormationFloor(GameTestHelper helper, int y) {
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, y, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(15, 0, 15))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
    }

    private static void walkOwnerSouth(GameTestHelper helper, ServerPlayer owner, int x, double y, int fromZ, int toZ) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        for (int z = fromZ; z <= toZ; z++) {
            owner.setPos(origin.getX() + x + 0.5D, origin.getY() + y, origin.getZ() + z + 0.5D);
            owner.setOnGround(true);
            FormationResolver.recordOwnerStep(owner);
        }
    }

    private static CompanionEntity spawnFollowerCandidate(GameTestHelper helper, BlockPos relativePos) {
        CompanionEntity companion = createCompanion(helper);
        BlockPos pos = helper.absolutePos(relativePos);
        companion.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(companion);
        companion.setTame(true, false);
        return companion;
    }

    private static void enlistFollower(CompanionEntity companion, ServerPlayer owner) {
        companion.setOwnerUUID(owner.getUUID());
        companion.setMode(CompanionMode.FOLLOW);
        CompanionRegistry.refresh(companion);
    }

    @GameTest(template = "empty")
    public static void lowHealthResponseSurvivesSaveAndLoad(GameTestHelper helper) {
        CompanionEntity source = createCompanion(helper);
        helper.getLevel().addFreshEntity(source);
        helper.assertValueEqual(source.getLowHealthResponse(), LowHealthResponse.RETREAT_TO_HEAL, "default low-health response");
        source.setLowHealthResponse(LowHealthResponse.STAND_GROUND);
        CompanionEntity copy = loadCopy(helper, source);
        helper.assertValueEqual(copy.getLowHealthResponse(), LowHealthResponse.STAND_GROUND, "low-health response after save and load");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void kitingStartsFromASingleCloseChaserOnlyWhileWounded(GameTestHelper helper) {
        layStoneFloor(helper);
        BlockPos standingPos = helper.absolutePos(new BlockPos(12, 2, 12));
        CompanionEntity companion = spawnSwordCompanionWithoutAi(helper, standingPos);
        List<Mob> chasers = spawnChasersTargeting(helper, companion, standingPos.getCenter().add(2.4, -0.5, 0.0));
        companion.setTarget(chasers.get(0));
        CompanionKitingGoal goal = new CompanionKitingGoal(companion);

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!goal.canUse(), "a healthy companion must not kite a single chaser");
            companion.setHealth(companion.getMaxHealth() * 0.3F);
        });
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(goal.canUse(), "a wounded companion must kite even a single chaser inside 6 blocks");
            chasers.get(0).setPos(standingPos.getX() + 8.5, standingPos.getY(), standingPos.getZ() + 0.5);
        });
        helper.runAfterDelay(26, () -> {
            helper.assertTrue(!goal.canUse(), "a wounded companion must not kite a single chaser 8 blocks away");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 140)
    public static void retreatToHealNeverRetreatsWithoutFoodAndKeepsFighting(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        BlockPos standingPos = helper.absolutePos(new BlockPos(16, 2, 16));
        CompanionEntity companion = spawnLowHealthCompanionWithBread(helper, standingPos, false);
        companion.getInventory().setItem(0, ItemStack.EMPTY);
        companion.setLowHealthResponse(LowHealthResponse.RETREAT_TO_HEAL);
        List<Mob> chasers = spawnChasersTargeting(helper, companion, false,
                standingPos.getCenter().add(2.4, -0.5, -0.4),
                standingPos.getCenter().add(2.4, -0.5, 0.4));
        companion.setTarget(chasers.get(0));
        CompanionEmergencyRetreatGoal retreat = emergencyRetreatGoalOf(helper, companion);
        float startingHealth = chasers.get(0).getHealth();
        float[] lowestChaserHealth = {startingHealth};
        for (int t = 1; t <= 120; t++) {
            helper.runAfterDelay(t, () -> {
                for (Mob chaser : chasers) {
                    lowestChaserHealth[0] = Math.min(lowestChaserHealth[0], chaser.getHealth());
                }
            });
        }
        helper.runAfterDelay(120, () -> {
            helper.assertValueEqual(retreat.retreatsStarted(), 0L, "retreats started without food under Retreat to heal");
            helper.assertTrue(lowestChaserHealth[0] < startingHealth,
                    "expected the wounded companion to keep fighting without food, but no chaser lost health in 120 ticks");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 140)
    public static void standYourGroundNeverRetreatsEvenWithFood(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        BlockPos standingPos = helper.absolutePos(new BlockPos(16, 2, 16));
        CompanionEntity companion = spawnLowHealthCompanionWithBread(helper, standingPos, false);
        companion.setLowHealthResponse(LowHealthResponse.STAND_GROUND);
        List<Mob> chasers = spawnChasersTargeting(helper, companion,
                standingPos.getCenter().add(2.4, -0.5, 0.0),
                standingPos.getCenter().add(-2.4, -0.5, 0.0));
        companion.setTarget(chasers.get(0));
        CompanionEmergencyRetreatGoal retreat = emergencyRetreatGoalOf(helper, companion);
        helper.runAfterDelay(120, () -> {
            helper.assertValueEqual(retreat.retreatsStarted(), 0L, "retreats started under Stand your ground");
            helper.assertValueEqual(companion.getInventory().getItem(0).getCount(), 3, "bread left while standing ground");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void alwaysRetreatWithoutFoodCoolsDownInsteadOfRestartingEveryTick(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        BlockPos standingPos = helper.absolutePos(new BlockPos(16, 2, 16));
        CompanionEntity companion = spawnLowHealthCompanionWithBread(helper, standingPos, false);
        companion.getInventory().setItem(0, ItemStack.EMPTY);
        companion.setLowHealthResponse(LowHealthResponse.ALWAYS_RETREAT);
        List<Mob> chasers = spawnChasersTargeting(helper, companion,
                standingPos.getCenter().add(2.4, -0.5, 0.0),
                standingPos.getCenter().add(-2.4, -0.5, 0.0));
        companion.setTarget(chasers.get(0));
        CompanionEmergencyRetreatGoal retreat = emergencyRetreatGoalOf(helper, companion);
        helper.runAfterDelay(240, () -> {
            helper.assertTrue(retreat.retreatsStarted() >= 1L,
                    "expected a wounded Always-retreat companion with two hostiles beside it to retreat at least once");
            helper.assertTrue(retreat.retreatsStarted() <= 2L,
                    "expected the " + CompanionEmergencyRetreatGoal.RETREAT_COOLDOWN_TICKS
                            + "-tick cooldown to allow at most two retreats in 240 ticks, but the goal started " + retreat.retreatsStarted() + " times");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void retreatToHealEatsOnceThenHoldsWhileRegenerating(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        BlockPos standingPos = helper.absolutePos(new BlockPos(16, 2, 16));
        CompanionEntity companion = spawnLowHealthCompanionWithBread(helper, standingPos, false);
        List<Mob> chasers = spawnChasersTargeting(helper, companion,
                standingPos.getCenter().add(2.4, -0.5, 0.0),
                standingPos.getCenter().add(-2.4, -0.5, 0.0));
        companion.setTarget(chasers.get(0));
        CompanionEmergencyRetreatGoal retreat = emergencyRetreatGoalOf(helper, companion);
        helper.runAfterDelay(240, () -> {
            helper.assertTrue(retreat.retreatsStarted() >= 1L && retreat.retreatsStarted() <= 2L,
                    "expected one retreat (two if the first found no escape), but the goal started " + retreat.retreatsStarted() + " times");
            helper.assertValueEqual(companion.getInventory().getItem(0).getCount(), 2,
                    "bread left: the companion must eat exactly once and then wait for regeneration");
            helper.assertTrue(companion.isWellFed(), "expected the companion to be well-fed after eating");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void companionFinishesHostilesStillTargetingItAfterAKill(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        BlockPos standingPos = helper.absolutePos(new BlockPos(16, 2, 16));
        CompanionEntity companion = createCompanion(helper);
        companion.setPos(standingPos.getX() + 0.5, standingPos.getY(), standingPos.getZ() + 0.5);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.getLevel().addFreshEntity(companion);
        List<Mob> chasers = spawnChasersTargeting(helper, companion, false,
                standingPos.getCenter().add(3.0, -0.5, 0.0),
                standingPos.getCenter().add(-3.0, -0.5, 0.0));
        chasers.forEach(DropzoneGameTests::makeDurable);
        LivingEntity[] firstTarget = {null};
        helper.runAfterDelay(60, () -> {
            LivingEntity target = companion.getTarget();
            helper.assertTrue(target != null && chasers.contains(target),
                    "expected the companion to turn on one of the zombies still targeting it, but its target is " + target);
            firstTarget[0] = target;
            target.kill();
        });
        helper.runAfterDelay(140, () -> {
            LivingEntity target = companion.getTarget();
            helper.assertTrue(target != null && target != firstTarget[0] && chasers.contains(target),
                    "expected the companion to turn on the remaining zombie after the kill, but its target is " + target);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void companionAtHomeFinishesAnAttackerOutsideItsHomeRadius(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        BlockPos standingPos = helper.absolutePos(new BlockPos(16, 2, 16));
        CompanionEntity companion = createCompanion(helper);
        companion.setPos(standingPos.getX() + 0.5, standingPos.getY(), standingPos.getZ() + 0.5);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.getLevel().addFreshEntity(companion);
        companion.setHomePos(standingPos, helper.getLevel().dimension());
        companion.setMode(CompanionMode.HOME);
        companion.setHomeRadius(CompanionEntity.MIN_HOME_RADIUS);
        List<Mob> chasers = spawnChasersTargeting(helper, companion, false, standingPos.getCenter().add(12.0, -0.5, 0.0));
        chasers.forEach(DropzoneGameTests::makeDurable);
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(companion.getTarget() == chasers.get(0),
                    "expected the home companion to engage the zombie targeting it from outside its home radius, but its target is " + companion.getTarget());
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void optionalModIntegrationsMirrorTheLoadedModList(GameTestHelper helper) {
        boolean hackersNSlashersLoaded = ModList.get().isLoaded(KnownModIds.HACKERS_N_SLASHERS);
        helper.assertValueEqual(Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS), hackersNSlashersLoaded,
                "Hackers 'n Slashers integration active exactly when the mod is loaded");
        boolean sophisticatedBackpacksLoaded = ModList.get().isLoaded(KnownModIds.SOPHISTICATED_BACKPACKS);
        helper.assertValueEqual(Dropzone.integrations().isActive(KnownModIds.SOPHISTICATED_BACKPACKS), sophisticatedBackpacksLoaded,
                "Sophisticated Backpacks integration active exactly when the mod is loaded");
        boolean curiosLoaded = ModList.get().isLoaded(KnownModIds.CURIOS);
        helper.assertValueEqual(Dropzone.integrations().isActive(KnownModIds.CURIOS), curiosLoaded,
                "Curios integration active exactly when the mod is loaded");
        boolean ironsSpellbooksLoaded = ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS);
        helper.assertValueEqual(Dropzone.integrations().isActive(KnownModIds.IRONS_SPELLBOOKS), ironsSpellbooksLoaded,
                "Iron's Spells 'n Spellbooks integration active exactly when the mod is loaded");
        helper.assertTrue(Dropzone.integrations().failures().isEmpty(),
                "no optional integration may fail to activate, but these did: " + Dropzone.integrations().failures());
        helper.assertValueEqual(CompanionWeapons.classifiers().size(), hackersNSlashersLoaded ? 1 : 0,
                "weapon classifiers registered by active integrations");
        for (String modId : Dropzone.integrations().activeModIds()) {
            Dropzone.integrations().get(modId).orElseThrow().selfChecks().forEach((check, passed) ->
                    helper.assertTrue(passed, modId + " integration self-check failed: " + check));
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void weaponClassificationUsesVanillaRulesFirstThenRegisteredClassifiers(GameTestHelper helper) {
        ItemStack stick = new ItemStack(Items.STICK);
        helper.assertTrue(CompanionEntity.isMeleeWeapon(new ItemStack(Items.IRON_SWORD)), "a sword is a melee weapon by the vanilla rule");
        helper.assertTrue(CompanionEntity.isMeleeWeapon(new ItemStack(Items.IRON_PICKAXE)), "a digger tool is a melee weapon by the vanilla rule");
        helper.assertTrue(CompanionEntity.isRangedWeapon(new ItemStack(Items.BOW)), "a bow is the ranged weapon");
        helper.assertFalse(CompanionEntity.isMeleeWeapon(stick), "a stick is no weapon without a classifier claiming it");
        helper.assertFalse(CompanionWeapons.occupiesBothHands(stick), "nothing is two-handed without a classifier");
        helper.assertFalse(CompanionEntity.isMeleeWeapon(ItemStack.EMPTY), "an empty hand is never a melee weapon");

        WeaponClassifier sticksAreTwoHandedClubs = new WeaponClassifier() {
            @Override
            public boolean isMeleeWeapon(ItemStack stack) {
                return stack.is(Items.STICK);
            }

            @Override
            public boolean occupiesBothHands(ItemStack stack) {
                return stack.is(Items.STICK);
            }
        };
        CompanionWeapons.addClassifier(sticksAreTwoHandedClubs);
        try {
            helper.assertTrue(CompanionEntity.isMeleeWeapon(stick), "the registered classifier makes the stick a melee weapon");
            helper.assertTrue(CompanionWeapons.occupiesBothHands(stick), "the registered classifier makes the stick two-handed");
            helper.assertFalse(CompanionEntity.isRangedWeapon(stick), "classifiers never add ranged weapons");
            helper.assertFalse(CompanionEntity.isMeleeWeapon(new ItemStack(Items.APPLE)), "an item no rule claims stays a non-weapon");

            CompanionEntity companion = createCompanion(helper);
            companion.getInventory().setItem(9, new ItemStack(Items.SHIELD));
            companion.setItemSlot(EquipmentSlot.MAINHAND, stick);
            helper.assertTrue(companion.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty(),
                    "a two-handed main hand must leave the shield in the inventory");
            companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            helper.assertTrue(companion.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SHIELD),
                    "a one-handed melee main hand equips the shield");
            companion.setItemSlot(EquipmentSlot.MAINHAND, stick);
            helper.assertTrue(companion.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty(),
                    "switching back to a two-handed weapon stows the shield again");
            helper.assertTrue(companion.getInventory().countItem(Items.SHIELD) == 1, "the stowed shield returns to the inventory");
        } finally {
            CompanionWeapons.removeClassifier(sticksAreTwoHandedClubs);
        }
        helper.assertFalse(CompanionEntity.isMeleeWeapon(stick), "removing the classifier restores the vanilla rules");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aWornBackpackIsFilledBeforeCargoAndEveryCargoHelperSeesBoth(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ItemStackHandler contents = new ItemStackHandler(2) {
            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return this.getStackInSlot(slot).is(Items.DIAMOND) ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
            }
        };
        BackpackIntegration previous = CompanionBackpacks.integration();
        try {
            CompanionBackpacks.install(BackpackIntegration.NONE);
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
            helper.assertTrue(CompanionBackpacks.worn(companion).isEmpty(), "nothing counts as a backpack while no integration is installed");
            helper.assertTrue(AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 10)).isEmpty(), "plain cargo takes the stack");
            helper.assertValueEqual(companion.getInventory().countItem(Items.COBBLESTONE), 10, "without an integration the stack lands in the companion's own cargo");
            companion.getInventory().clearContent();

            CompanionBackpacks.install(chestBackedBackpackStandIn(contents));
            helper.assertFalse(CompanionBackpacks.worn(companion).isEmpty(), "the stand-in recognises the worn chest as its backpack");
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            helper.assertTrue(CompanionBackpacks.worn(companion).isEmpty(), "armor in the chest slot is no backpack");
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));

            helper.assertTrue(AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 100)).isEmpty(), "the backpack takes the first stack");
            helper.assertValueEqual(countInHandler(contents, Items.COBBLESTONE), 100, "the backpack is filled first");
            helper.assertValueEqual(companion.getInventory().countItem(Items.COBBLESTONE), 0, "nothing reaches the companion's own cargo while the backpack has room");
            helper.assertTrue(AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 40)).isEmpty(), "the overflow still fits somewhere");
            helper.assertValueEqual(countInHandler(contents, Items.COBBLESTONE), 128, "the backpack fills to its capacity");
            helper.assertValueEqual(companion.getInventory().countItem(Items.COBBLESTONE), 12, "what the backpack cannot hold falls through to the companion's own cargo");
            helper.assertValueEqual(AssignedStorage.cargoCounts(companion).get(Items.COBBLESTONE), 140, "counts combine both stores");
            helper.assertTrue(AssignedStorage.hasInCargo(companion, Items.COBBLESTONE), "carried cobblestone is found");
            helper.assertFalse(AssignedStorage.hasInCargo(companion, Items.EMERALD), "an item nobody carries is not found");

            helper.assertValueEqual(AssignedStorage.extractFromCargo(companion, Items.COBBLESTONE, 20).getCount(), 20, "extraction spans both stores");
            helper.assertValueEqual(AssignedStorage.cargoCounts(companion).get(Items.COBBLESTONE), 120, "what was taken is gone from the stores");

            List<ItemStack> outgoing = AssignedStorage.depositableCargo(companion, stack -> false);
            helper.assertValueEqual(outgoing.stream().mapToInt(ItemStack::getCount).sum(), 120, "deposit planning lists both stores");
            helper.assertTrue(AssignedStorage.hasCargoToDeposit(companion), "there is something to deposit");
            helper.assertFalse(AssignedStorage.hasCargoToDeposit(companion, stack -> stack.is(Items.COBBLESTONE)), "kept items are no deposit candidates in either store");

            SimpleContainer chest = new SimpleContainer(27);
            helper.assertTrue(AssignedStorage.depositCargo(companion, chest, stack -> false), "the deposit moved something");
            helper.assertValueEqual(AssignedStorage.countItem(chest, Items.COBBLESTONE), 120, "everything carried reaches the chest");
            helper.assertTrue(AssignedStorage.cargoCounts(companion).isEmpty(), "the companion carries nothing afterwards");
            helper.assertFalse(AssignedStorage.hasCargoToDeposit(companion), "nothing is left to deposit");

            contents.setStackInSlot(0, new ItemStack(Items.DIAMOND, 5));
            helper.assertFalse(AssignedStorage.hasInCargo(companion, Items.DIAMOND), "an item the backpack refuses to give back is not counted as carried");
            helper.assertTrue(AssignedStorage.cargoCounts(companion).isEmpty(), "locked items are not counted");
            helper.assertFalse(AssignedStorage.hasCargoToDeposit(companion), "locked items are no deposit candidates, so a trip never loops on them");
            helper.assertFalse(AssignedStorage.depositCargo(companion, chest, stack -> false), "a deposit leaves locked items alone");
            helper.assertValueEqual(countInHandler(contents, Items.DIAMOND), 5, "the locked diamonds are still in the backpack");

            contents.setStackInSlot(0, new ItemStack(Items.DIRT, 64));
            contents.setStackInSlot(1, new ItemStack(Items.DIRT, 64));
            for (int slot = CompanionEntity.HOTBAR_SIZE; slot < companion.getInventory().getContainerSize(); slot++) {
                companion.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
            }
            helper.assertTrue(AssignedStorage.isCargoFull(companion), "a full backpack and full cargo is full");
            contents.setStackInSlot(1, ItemStack.EMPTY);
            helper.assertFalse(AssignedStorage.isCargoFull(companion), "room in the backpack alone keeps the cargo from being full");
        } finally {
            CompanionBackpacks.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pickingUpItemsFillsAWornBackpackFirst(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ItemStackHandler contents = new ItemStackHandler(4);
        BackpackIntegration previous = CompanionBackpacks.integration();
        try {
            CompanionBackpacks.install(chestBackedBackpackStandIn(contents));
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
            ItemEntity loot = new ItemEntity(helper.getLevel(), 0.5D, 2.0D, 0.5D, new ItemStack(Items.COBBLESTONE, 30));
            companion.pickUpItem(loot);
            helper.assertValueEqual(countInHandler(contents, Items.COBBLESTONE), 30, "picked-up loot goes into the backpack");
            helper.assertValueEqual(companion.getInventory().countItem(Items.COBBLESTONE), 0, "the companion's own cargo stays empty while the backpack has room");
            helper.assertTrue(loot.getItem().isEmpty(), "the whole stack was picked up");
        } finally {
            CompanionBackpacks.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFailingBackpackIntegrationDisablesItselfAndLeavesCargoVanilla(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        BackpackIntegration previous = CompanionBackpacks.integration();
        try {
            ItemStackHandler broken = new ItemStackHandler(2) {
                @Override
                public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                    throw new IllegalStateException("backpack api changed");
                }
            };
            CompanionBackpacks.install(chestBackedBackpackStandIn(broken));
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
            helper.assertTrue(CompanionBackpacks.isPresent(), "the stand-in is installed");
            helper.assertTrue(AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 10)).isEmpty(), "the stack still fits in the companion's own cargo");
            helper.assertValueEqual(companion.getInventory().countItem(Items.COBBLESTONE), 10, "a failing backpack falls back to the companion's own cargo");
            helper.assertFalse(CompanionBackpacks.isPresent(), "a failure disables the integration");

            CompanionBackpacks.install(new BackpackIntegration() {
                @Override
                public boolean isBackpack(ItemStack stack) {
                    throw new NoClassDefFoundError("backpack classes are gone");
                }
            });
            helper.assertTrue(CompanionBackpacks.worn(companion).isEmpty(), "a linkage failure while recognising the backpack reads as no backpack");
            helper.assertFalse(CompanionBackpacks.isPresent(), "a linkage failure disables the integration");
        } finally {
            CompanionBackpacks.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void staircaseMaterialsAreFoundInAWornBackpack(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ItemStackHandler contents = new ItemStackHandler(2);
        contents.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 12));
        BackpackIntegration previous = CompanionBackpacks.integration();
        try {
            CompanionBackpacks.install(BackpackIntegration.NONE);
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
            helper.assertTrue(StaircaseMaterials.selectMaterial(companion).isEmpty(), "no material is carried without a backpack integration");
            CompanionBackpacks.install(chestBackedBackpackStandIn(contents));
            helper.assertValueEqual(StaircaseMaterials.selectMaterial(companion), Optional.of(Blocks.COBBLESTONE),
                    "cobblestone in the backpack is a staircase material");
        } finally {
            CompanionBackpacks.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sophisticatedBackpacksCarryACompanionsCargoThroughTheRealBackpack(GameTestHelper helper) {
        boolean loaded = ModList.get().isLoaded(KnownModIds.SOPHISTICATED_BACKPACKS);
        helper.assertValueEqual(CompanionBackpacks.isPresent(), loaded, "the backpack seam is installed exactly when Sophisticated Backpacks is loaded");
        if (!loaded) {
            helper.succeed();
            return;
        }
        Item backpackItem = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(KnownModIds.SOPHISTICATED_BACKPACKS, "backpack"));
        helper.assertFalse(backpackItem == Items.AIR, "Sophisticated Backpacks registers its backpack item");
        CompanionEntity companion = createCompanion(helper);
        helper.assertTrue(CompanionBackpacks.worn(companion).isEmpty(), "a companion without a backpack wears none");
        companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(backpackItem));
        helper.assertFalse(CompanionBackpacks.worn(companion).isEmpty(), "a real backpack in the chest slot is recognised");
        helper.assertTrue(AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 200)).isEmpty(), "the real backpack takes the stack");
        helper.assertValueEqual(companion.getInventory().countItem(Items.COBBLESTONE), 0, "the companion's own cargo stays empty while the backpack has room");
        helper.assertValueEqual(AssignedStorage.cargoCounts(companion).getOrDefault(Items.COBBLESTONE, 0), 200, "the backpack holds what was inserted");

        CompanionEntity reloaded = loadCopy(helper, companion);
        helper.assertValueEqual(AssignedStorage.cargoCounts(reloaded).getOrDefault(Items.COBBLESTONE, 0), 200, "the contents survive saving and loading the companion");

        helper.assertValueEqual(AssignedStorage.extractFromCargo(companion, Items.COBBLESTONE, 50).getCount(), 50, "extraction works through the real backpack");
        SimpleContainer chest = new SimpleContainer(54);
        helper.assertTrue(AssignedStorage.depositCargo(companion, chest, stack -> false), "a deposit moves the backpack's contents");
        helper.assertValueEqual(AssignedStorage.countItem(chest, Items.COBBLESTONE), 150, "the chest receives the rest");
        helper.assertTrue(AssignedStorage.cargoCounts(companion).isEmpty(), "the backpack is empty afterwards");
        helper.succeed();
    }

    private static BackpackIntegration chestBackedBackpackStandIn(IItemHandler storage) {
        return new BackpackIntegration() {
            @Override
            public boolean isBackpack(ItemStack stack) {
                return stack.is(Items.CHEST);
            }

            @Override
            public Optional<IItemHandler> storage(ItemStack backpack) {
                return Optional.of(storage);
            }
        };
    }

    private static int countInHandler(IItemHandler handler, Item item) {
        int total = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    @GameTest(template = "empty")
    public static void aRefusedPickupIsNotRetriedEveryTick(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 10, 10);
        BlockPos spot = helper.absolutePos(new BlockPos(4, 2, 4));
        CompanionEntity companion = createCompanion(helper);
        companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        SimpleContainer cargo = companion.getInventory();
        for (int slot = CompanionEntity.HOTBAR_SIZE; slot < cargo.getContainerSize(); slot++) {
            cargo.setItem(slot, new ItemStack(Items.DIAMOND_PICKAXE));
        }
        ItemEntity drop = new ItemEntity(helper.getLevel(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, new ItemStack(Items.COBBLESTONE, 4));
        helper.getLevel().addFreshEntity(drop);

        companion.pickUpItem(drop);
        helper.assertValueEqual(drop.getItem().getCount(), 4, "a full cargo refuses the stack");
        cargo.setItem(CompanionEntity.HOTBAR_SIZE, ItemStack.EMPTY);
        companion.pickUpItem(drop);
        helper.assertValueEqual(drop.getItem().getCount(), 4, "a refused pickup is not retried inside its retry window, which spares scanning every slot each tick");
        companion.tickCount += 20;
        companion.pickUpItem(drop);
        helper.assertTrue(drop.isRemoved(), "once the retry window has passed the freed slot takes the stack");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionsBaseAttackDamageIsPinnedToItsDesignValue(GameTestHelper helper) {
        CompanionEntity corrupted = createCompanion(helper);
        corrupted.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(998.0D);
        CompanionEntity reloaded = loadCopy(helper, corrupted);
        helper.assertValueEqual(reloaded.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), 998.0D, "test setup: a saved companion keeps the base it was saved with");
        BlockPos spot = helper.absolutePos(new BlockPos(2, 2, 2));
        reloaded.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(reloaded);
        CompanionEntity live = createCompanion(helper);
        live.setPos(spot.getX() + 2.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(live);
        live.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(703.0D);
        helper.runAfterDelay(3, () -> {
            helper.assertValueEqual(reloaded.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), 4.0D, "a companion loaded with a grown base attack damage is back to 4 within a tick or two");
            helper.assertValueEqual(live.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), 4.0D, "a companion whose base attack damage grows while it lives is pulled back to 4");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void animatedSwingsDoNotCompoundTheCompanionsAttackDamage(GameTestHelper helper) {
        if (!Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS) || !CompanionCombat.integration().animatedAttacksAvailable()) {
            helper.succeed();
            return;
        }
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(10, 0, 10))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        BlockPos post = helper.absolutePos(new BlockPos(4, 2, 4));
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        Mob husk = EntityType.HUSK.create(helper.getLevel());
        helper.assertTrue(husk != null, "husk entity creation failed");
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        husk.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 1.6);
        helper.getLevel().addFreshEntity(husk);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000.0D);
        husk.setHealth(100000.0F);
        List<Float> hits = new ArrayList<>();
        Consumer<LivingIncomingDamageEvent> recorder = event -> {
            if (event.getEntity() == husk && event.getSource().getEntity() == companion) {
                hits.add(event.getAmount());
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, recorder);
        companion.setTarget(husk);
        helper.runAfterDelay(500, () -> {
            NeoForge.EVENT_BUS.unregister(recorder);
            helper.assertTrue(hits.size() >= 8, "the companion lands at least eight animated hits in 500 ticks, but landed " + hits);
            helper.assertTrue(Collections.max(hits) <= 40.0F,
                    "no hit deals more than the diamond sword's 10 damage times the move's multiplier of at most 2, but the hits were " + hits);
            helper.assertValueEqual(companion.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), 4.0D, "swinging leaves the base attack damage alone");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void kitingIgnoresArchersThatShootInsteadOfClosingIn(GameTestHelper helper) {
        layStoneFloor(helper);
        BlockPos standingPos = helper.absolutePos(new BlockPos(12, 2, 12));
        CompanionEntity companion = spawnSwordCompanionWithoutAi(helper, standingPos);
        List<Mob> archers = spawnChasersTargeting(helper, companion, EntityType.SKELETON, true,
                ringAround(companion, 9.0D, 0.0D, 90.0D, 180.0D, 270.0D));
        companion.setTarget(archers.get(0));
        CompanionKitingGoal goal = new CompanionKitingGoal(companion);

        helper.assertFalse(goal.canUse(), "four skeletons shooting from nine blocks are not a melee swarm to back away from");
        helper.assertTrue(goal.refreshedOnLastCheck(), "test setup: the chaser census must have run");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void kitingCountsOnlyTheChasersThatCloseInOnTheCompanion(GameTestHelper helper) {
        layStoneFloor(helper);
        BlockPos standingPos = helper.absolutePos(new BlockPos(12, 2, 12));
        CompanionEntity companion = spawnSwordCompanionWithoutAi(helper, standingPos);
        List<Mob> zombies = spawnChasersTargeting(helper, companion, ringAround(companion, 6.0D, 0.0D, 120.0D));
        spawnChasersTargeting(helper, companion, EntityType.SKELETON, true, ringAround(companion, 8.0D, 180.0D, 300.0D));
        companion.setTarget(zombies.get(0));
        CompanionKitingGoal goal = new CompanionKitingGoal(companion);

        helper.runAfterDelay(2, () -> {
            helper.assertFalse(goal.canUse(), "two zombies and two skeletons are only two chasers, so the companion must not kite");
            spawnChasersTargeting(helper, companion, ringAround(companion, 6.0D, 240.0D));
        });
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(goal.canUse(), "a third zombie makes a swarm whatever else is shooting");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aWoundedCompanionDoesNotKiteFromASingleArcher(GameTestHelper helper) {
        layStoneFloor(helper);
        BlockPos standingPos = helper.absolutePos(new BlockPos(12, 2, 12));
        CompanionEntity companion = spawnSwordCompanionWithoutAi(helper, standingPos);
        companion.setHealth(companion.getMaxHealth() * 0.3F);
        List<Mob> archers = spawnChasersTargeting(helper, companion, EntityType.SKELETON, true, standingPos.getCenter().add(4.0, -0.5, 0.0));
        companion.setTarget(archers.get(0));
        CompanionKitingGoal goal = new CompanionKitingGoal(companion);

        helper.runAfterDelay(2, () -> {
            helper.assertFalse(goal.canUse(), "a wounded companion must not stand and hold against a skeleton that shoots from range");
            helper.succeed();
        });
    }

    private static final double KITING_FIGHT_BEYOND_A_ZOMBIES_REACH = 2.0D;

    private static final class KitingFight {
        private final CompanionEntity companion;
        private final List<Mob> mobs = new ArrayList<>();
        private final WrappedGoal kitingWrapper;
        private Consumer<LivingIncomingDamageEvent> recorder;
        private float damageTaken;
        private int hitsDealt;
        private int hitsFromBeyondAZombiesReach;
        private int kitingTicks;

        private KitingFight(CompanionEntity companion) {
            this.companion = companion;
            this.kitingWrapper = companion.goalSelector.getAvailableGoals().stream()
                    .filter(wrapped -> wrapped.getGoal() instanceof CompanionKitingGoal).findFirst().orElseThrow();
        }

        private long mobsLeft() {
            return this.mobs.stream().filter(Mob::isAlive).count();
        }

        private void stopRecording() {
            NeoForge.EVENT_BUS.unregister(this.recorder);
        }
    }

    private static KitingFight startKitingFight(GameTestHelper helper, int[][] offsets, float mobHealth, float companionMaxHealth, float companionStartHealth) {
        layStoneFloor(helper, 0, 0, 30, 30);
        for (BlockPos roofPos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 7, 0)), helper.absolutePos(new BlockPos(30, 7, 30)))) {
            helper.getLevel().setBlockAndUpdate(roofPos, Blocks.STONE.defaultBlockState());
        }
        BlockPos center = helper.absolutePos(new BlockPos(15, 2, 15));
        CompanionEntity companion = createCompanion(helper);
        companion.setPos(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        companion.getAttribute(Attributes.MAX_HEALTH).setBaseValue(companionMaxHealth);
        companion.setHealth(companionStartHealth);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        KitingFight fight = new KitingFight(companion);
        for (int[] offset : offsets) {
            Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(zombie != null, "zombie entity creation failed");
            zombie.setPersistenceRequired();
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mobHealth);
            zombie.setHealth(mobHealth);
            zombie.setPos(center.getX() + 0.5 + offset[0], center.getY(), center.getZ() + 0.5 + offset[1]);
            helper.getLevel().addFreshEntity(zombie);
            zombie.setTarget(companion);
            fight.mobs.add(zombie);
        }
        fight.recorder = event -> {
            Entity source = event.getSource().getEntity();
            if (source == companion && fight.mobs.contains(event.getEntity())) {
                fight.hitsDealt++;
                if (companion.distanceTo(event.getEntity()) >= KITING_FIGHT_BEYOND_A_ZOMBIES_REACH) {
                    fight.hitsFromBeyondAZombiesReach++;
                }
            } else if (event.getEntity() == companion && source != null && fight.mobs.contains(source)) {
                fight.damageTaken += event.getAmount();
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, fight.recorder);
        helper.onEachTick(() -> {
            if (fight.kitingWrapper.isRunning()) {
                fight.kitingTicks++;
            }
        });
        return fight;
    }

    @GameTest(template = "empty", timeoutTicks = 760)
    public static void kitingBringsDownAPackFromOneSideWhileTakingFewHits(GameTestHelper helper) {
        KitingFight fight = startKitingFight(helper, new int[][] {{9, -3}, {9, -1}, {9, 1}, {9, 3}}, 40.0F, 100.0F, 100.0F);
        helper.runAfterDelay(600, () -> {
            fight.stopRecording();
            helper.assertValueEqual(fight.mobsLeft(), 0L, "zombies left standing after 600 ticks");
            helper.assertTrue(fight.kitingTicks >= 30, "the pack of four must have put the companion into kiting, but it kited for " + fight.kitingTicks + " ticks");
            helper.assertTrue(fight.damageTaken <= 45.0F,
                    "kiting a pack of four should cost at most fifteen zombie hits, but the companion took " + fight.damageTaken + " damage");
            if (!CompanionCombat.integration().animatedAttacksAvailable()) {
                helper.assertTrue(fight.hitsFromBeyondAZombiesReach >= 3,
                        "expected at least three strikes from beyond a zombie's reach, but there were " + fight.hitsFromBeyondAZombiesReach
                                + " of " + fight.hitsDealt + " hits");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 560)
    public static void aWoundedCompanionKitesASingleZombieDownBeforeItLandsMoreThanOneHit(GameTestHelper helper) {
        KitingFight fight = startKitingFight(helper, new int[][] {{9, 0}}, 40.0F, 20.0F, 6.0F);
        helper.runAfterDelay(400, () -> {
            fight.stopRecording();
            helper.assertTrue(fight.companion.isAlive(), "a wounded companion that kites should outlive one zombie");
            helper.assertValueEqual(fight.mobsLeft(), 0L, "zombies left standing after 400 ticks");
            helper.assertTrue(fight.kitingTicks >= 20, "the wounded companion must have kited the zombie, but it kited for " + fight.kitingTicks + " ticks");
            helper.assertTrue(fight.damageTaken <= 3.0F, "expected at most one zombie hit, but the companion took " + fight.damageTaken + " damage");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void hackersNSlashersStylesCountAsMeleeWeaponsAndTwoHandedStylesStowTheShield(GameTestHelper helper) {
        boolean hackersNSlashers = Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS);
        ItemStack mace = new ItemStack(Items.MACE);
        helper.assertValueEqual(CompanionEntity.isMeleeWeapon(mace), hackersNSlashers,
                "the mace counts as a melee weapon only through Hackers 'n Slashers");
        helper.assertValueEqual(CompanionEntity.isMeleeWeapon(new ItemStack(Items.TRIDENT)), hackersNSlashers,
                "the trident counts as a melee weapon only through Hackers 'n Slashers");
        helper.assertValueEqual(CompanionWeapons.occupiesBothHands(mace), hackersNSlashers,
                "the mace is two-handed only through Hackers 'n Slashers' mace preset");
        helper.assertFalse(CompanionWeapons.occupiesBothHands(new ItemStack(Items.IRON_SWORD)), "a sword stays one-handed");
        for (Item notAWeapon : List.of(Items.FISHING_ROD, Items.BLAZE_ROD, Items.END_ROD, Items.LIGHTNING_ROD, Items.SUGAR_CANE, Items.STICK, Items.CARROT_ON_A_STICK)) {
            ItemStack stack = new ItemStack(notAWeapon);
            helper.assertFalse(CompanionEntity.isMeleeWeapon(stack), notAWeapon + " is never a melee weapon, even though Hackers 'n Slashers reads 'rod' and 'cane' as staff words");
            helper.assertFalse(CompanionWeapons.occupiesBothHands(stack), notAWeapon + " never takes both hands, so it never stows the shield");
        }
        helper.assertFalse(CompanionEntity.isMeleeWeapon(new ItemStack(Items.SHIELD)), "a shield is never a melee weapon");
        helper.assertFalse(CompanionEntity.isMeleeWeapon(new ItemStack(Items.BOW)), "the bow never counts as melee");
        helper.assertTrue(CompanionEntity.isRangedWeapon(new ItemStack(Items.BOW)), "the bow stays the ranged weapon");
        helper.assertFalse(CompanionEntity.isRangedWeapon(new ItemStack(Items.CROSSBOW)),
                "a crossbow is never equipped as a ranged weapon, since the ranged goal can only draw a bow");

        CompanionEntity companion = createCompanion(helper);
        companion.getInventory().setItem(9, new ItemStack(Items.SHIELD));
        companion.setItemSlot(EquipmentSlot.MAINHAND, mace);
        helper.assertValueEqual(companion.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty(), hackersNSlashers,
                "the off hand stays empty behind a two-handed mace only under Hackers 'n Slashers");
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(companion.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SHIELD),
                "a one-handed sword equips the shield with or without Hackers 'n Slashers");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionNeverEquipsAHotbarItemThatIsNoWeapon(GameTestHelper helper) {
        for (CombatProfile profile : new CombatProfile[] {
                CombatProfile.MELEE, CombatProfile.RANGED, CombatProfile.ADAPTIVE, CombatProfile.MELEE_FIRST}) {
            CompanionEntity bareHanded = createCompanion(helper);
            bareHanded.setProfile(profile);
            bareHanded.getInventory().setItem(0, new ItemStack(Items.LANTERN));
            bareHanded.getInventory().setItem(1, new ItemStack(Items.GOLDEN_APPLE, 13));
            bareHanded.getInventory().setItem(2, new ItemStack(Items.BREAD, 4));
            helper.assertFalse(bareHanded.trySwapToBetterMainhand(),
                    profile + " companion with bare hands does not swap to a lantern, apples, or bread");
            helper.assertTrue(bareHanded.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty(),
                    profile + " companion keeps an empty hand, but holds " + bareHanded.getItemBySlot(EquipmentSlot.MAINHAND));
            helper.assertTrue(bareHanded.getInventory().getItem(0).is(Items.LANTERN), "the lantern stays in its hotbar slot");
        }

        CompanionEntity archer = createCompanion(helper);
        archer.setProfile(CombatProfile.RANGED);
        archer.getInventory().setItem(0, new ItemStack(Items.LANTERN));
        archer.getInventory().setItem(1, new ItemStack(Items.BOW));
        helper.assertTrue(archer.trySwapToBetterMainhand(), "a bow in the hotbar is equipped by a bare-handed archer");
        helper.assertTrue(archer.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BOW), "main hand holds the bow, not the lantern");
        helper.assertTrue(archer.getInventory().getItem(0).is(Items.LANTERN), "the lantern stays where it was");

        CompanionEntity eater = createCompanion(helper);
        eater.setProfile(CombatProfile.ADAPTIVE);
        eater.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.APPLE));
        eater.getInventory().setItem(0, new ItemStack(Items.LANTERN));
        eater.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
        eater.getInventory().setItem(2, new ItemStack(Items.BREAD, 4));
        helper.assertTrue(eater.trySwapToBetterMainhand(), "a sword in the hotbar still replaces a held apple");
        helper.assertTrue(eater.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_SWORD), "main hand holds the sword");
        helper.assertTrue(eater.getInventory().getItem(1).is(Items.APPLE), "the apple went back to the slot the sword came from");
        helper.assertTrue(eater.getInventory().getItem(0).is(Items.LANTERN), "the lantern stays where it was");

        CompanionEntity swordsman = createCompanion(helper);
        swordsman.setProfile(CombatProfile.MELEE);
        swordsman.getInventory().setItem(0, new ItemStack(Items.LANTERN));
        swordsman.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(swordsman.trySwapToBetterMainhand(), "a bare-handed companion picks the sword past the lantern");
        helper.assertTrue(swordsman.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_SWORD), "main hand holds the sword");
        helper.assertTrue(swordsman.getInventory().getItem(1).isEmpty(), "the empty hand left the sword's slot empty");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompanionFightingBareHandedNeverPullsJunkOutOfItsHotbar(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 24, 24);
        CompanionEntity junkOnly = createCompanion(helper);
        CompanionEntity junkAndSword = createCompanion(helper);
        int column = 3;
        for (CompanionEntity companion : new CompanionEntity[] {junkOnly, junkAndSword}) {
            companion.setTame(true, false);
            companion.setProfile(CombatProfile.ADAPTIVE);
            BlockPos post = helper.absolutePos(new BlockPos(column, 2, 3));
            companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
            helper.getLevel().addFreshEntity(companion);
            companion.setOnGround(true);
            companion.getInventory().setItem(0, new ItemStack(Items.LANTERN));
            companion.getInventory().setItem(1, new ItemStack(Items.GOLDEN_APPLE, 13));
            companion.setTarget(spawnStillHusk(helper, new BlockPos(column, 2, 12)));
            column += 10;
        }
        junkAndSword.getInventory().setItem(2, new ItemStack(Items.IRON_SWORD));
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(junkAndSword.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.IRON_SWORD),
                    "the equipment goals do run, and take a real sword, but the hand holds " + junkAndSword.getItemBySlot(EquipmentSlot.MAINHAND));
            helper.assertTrue(junkOnly.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty(),
                    "a companion with nothing but a lantern and apples fights bare-handed, but holds " + junkOnly.getItemBySlot(EquipmentSlot.MAINHAND));
            helper.assertTrue(junkOnly.getInventory().getItem(0).is(Items.LANTERN), "the lantern stays in its hotbar slot");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void weaponUpgradesCompareHackersNSlashersWeaponsByAttackDamage(GameTestHelper helper) {
        boolean hackersNSlashers = Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS);

        CompanionEntity swordsman = createCompanion(helper);
        swordsman.setProfile(CombatProfile.MELEE);
        swordsman.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
        swordsman.getInventory().setItem(0, new ItemStack(Items.MACE));
        helper.assertValueEqual(swordsman.trySwapToBetterMainhand(), hackersNSlashers,
                "a mace replaces a wooden sword only once Hackers 'n Slashers makes it a comparable weapon");
        helper.assertValueEqual(swordsman.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.MACE), hackersNSlashers,
                "main hand holds the mace only under Hackers 'n Slashers");

        CompanionEntity maceBearer = createCompanion(helper);
        maceBearer.setProfile(CombatProfile.MELEE);
        maceBearer.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.MACE));
        maceBearer.getInventory().setItem(0, new ItemStack(Items.WOODEN_SWORD));
        helper.assertValueEqual(maceBearer.trySwapToBetterMainhand(), !hackersNSlashers,
                "vanilla rules trade any non-sword for a sword, Hackers 'n Slashers keeps the harder-hitting mace");
        helper.assertValueEqual(maceBearer.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.MACE), hackersNSlashers,
                "main hand keeps the mace only under Hackers 'n Slashers");

        CompanionEntity upgrader = createCompanion(helper);
        upgrader.setProfile(CombatProfile.MELEE);
        upgrader.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.MACE));
        upgrader.getInventory().setItem(0, new ItemStack(Items.NETHERITE_SWORD));
        helper.assertTrue(upgrader.trySwapToBetterMainhand(), "a netherite sword out-damages a mace under either rule set");
        helper.assertTrue(upgrader.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.NETHERITE_SWORD), "main hand holds the netherite sword");
        helper.assertTrue(upgrader.getInventory().getItem(0).is(Items.MACE), "the mace went back to the hotbar slot the sword came from");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void companionBehaviorOverrideForHackersNSlashersShipsWithTheMod(GameTestHelper helper) {
        ResourceLocation overrideFile = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "mob_behavior_override/companion.json");
        Optional<Resource> resource = helper.getLevel().getServer().getResourceManager().getResource(overrideFile);
        helper.assertTrue(resource.isPresent(), "the companion mob_behavior_override datapack entry must ship in the mod jar");
        JsonObject json;
        try (BufferedReader reader = resource.get().openAsReader()) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException readFailure) {
            throw new GameTestAssertException("could not read " + overrideFile + ": " + readFailure.getMessage());
        }
        JsonObject perception = json.getAsJsonObject("perception");
        helper.assertTrue(perception != null, "the override declares a perception section");
        helper.assertTrue(perception.get("hasTrueSight").getAsBoolean(), "companions always see players, so Hackers 'n Slashers stealth never vetoes a player target or a glance");
        helper.assertValueEqual(perception.get("fieldOfView").getAsInt(), 360, "field of view covering every direction");
        helper.assertFalse(perception.get("canSwitchTargets").getAsBoolean(), "Hackers 'n Slashers threat retargeting stays off for companions");
        JsonObject combat = json.getAsJsonObject("combat");
        helper.assertTrue(combat != null, "the override declares the animated combat moveset");
        JsonObject moveset = combat.getAsJsonObject("moveset");
        helper.assertValueEqual(moveset.getAsJsonObject("one_handed").getAsJsonArray("single").size(), 2,
                "one-handed combo steps: the player's left and right sword swings");
        helper.assertValueEqual(moveset.getAsJsonObject("one_handed").getAsJsonArray("dual").size(), 2, "one-handed-with-shield combo steps");
        helper.assertValueEqual(moveset.getAsJsonArray("two_handed").size(), 2, "two-handed combo steps: the player's greatsword swings");
        for (String style : List.of("axe", "battleaxe", "chakram", "dagger", "glaive", "greatsword", "hammer", "hoe", "katana", "mace",
                "pickaxe", "rapier", "scythe", "shovel", "spear", "staff", "sword", "trident")) {
            helper.assertTrue(moveset.has("dropzone:style/" + style) && moveset.getAsJsonArray("dropzone:style/" + style).size() >= 1,
                    "the " + style + " style has its own combo, the way the player's " + style + " preset does");
        }
        helper.assertValueEqual(moveset.getAsJsonArray("dropzone:style/mace").size(), 2, "a mace gets the player's two smash swings");
        helper.assertValueEqual(moveset.getAsJsonArray("dropzone:style/trident").size(), 1, "a trident gets the player's thrust");
        helper.assertValueEqual(moveset.getAsJsonArray("dropzone:style/katana").size(), 4, "a katana gets the player's four-step combo");
        helper.assertFalse(moveset.has("minecraft:mace") || moveset.has("minecraft:trident"),
                "weapons are told apart by their Hackers 'n Slashers style, not by a hard-coded item id");
        helper.assertFalse(moveset.has("unarmed"), "fists keep the instant vanilla punch");
        helper.assertFalse(moveset.has("dropzone:charged_attack"),
                "the power attack rides on each combo step like the player's preset instead of living in its own entry");
        JsonObject firstSwing = moveset.getAsJsonObject("one_handed").getAsJsonArray("single").get(0).getAsJsonObject();
        helper.assertValueEqual(firstSwing.getAsJsonObject("onPowerAttack").get("attack").getAsString(), "dropzone:companion/power_sword_thrust",
                "a one-handed step names the player's sword thrust as its power attack");
        helper.assertValueEqual(moveset.getAsJsonArray("dropzone:jump_attack").size(), 1,
                "the jumping opener lives in its own entry, outside the chained combo, so the bridge can put it on a cooldown");
        Set<String> referencedMoves = new TreeSet<>();
        collectCompanionMoves(moveset, referencedMoves);
        Set<String> powerMoves = new TreeSet<>();
        collectPowerMoves(moveset, powerMoves);
        helper.assertTrue(referencedMoves.size() >= 20, "the combos name every style's swings and power attacks, got " + referencedMoves);
        helper.assertTrue(powerMoves.size() >= 8, "every style with a power attack names one, got " + powerMoves);
        for (String moveName : referencedMoves) {
            ResourceLocation moveFile = ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "moves/companion/" + moveName + ".json");
            Optional<Resource> moveResource = helper.getLevel().getServer().getResourceManager().getResource(moveFile);
            helper.assertTrue(moveResource.isPresent(), "move definition " + moveName + " ships in the mod jar");
            JsonObject move;
            try (BufferedReader reader = moveResource.get().openAsReader()) {
                move = JsonParser.parseReader(reader).getAsJsonObject();
            } catch (IOException readFailure) {
                throw new GameTestAssertException("could not read " + moveFile + ": " + readFailure.getMessage());
            }
            String animation = move.get("animation").getAsString();
            helper.assertTrue(animation.startsWith("hackersandslashers:hnsattack_"),
                    moveName + " names one of the player's own Hackers 'n Slashers attack animations by id, got " + animation);
            helper.assertFalse(move.has("trailBones"), moveName + " leaves the trail on the held weapon, not on a model bone");
            helper.assertTrue(move.has("attack_window_start") && move.has("attack_window_end") && move.has("durationSeconds"),
                    moveName + " declares explicit timing so a dedicated server never falls back to defaults");
            float windupStart = move.get("attack_window_start").getAsFloat();
            float windupEnd = move.get("attack_window_end").getAsFloat();
            helper.assertTrue(windupStart < windupEnd && windupEnd <= move.get("durationSeconds").getAsFloat(), moveName + " timing is ordered");
            boolean power = powerMoves.contains(moveName);
            helper.assertValueEqual(moveName.startsWith("power_"), power, moveName + " is named a power move exactly when a combo step uses it as its power attack");
            if (power) {
                helper.assertTrue(windupStart >= 0.5F, moveName + " opens its hit window after the charge-up the client plays before it");
            }
            if (Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS)) {
                String animationFile = animation.substring("hackersandslashers:".length());
                helper.assertTrue(Files.exists(ModList.get().getModFileById("hackersandslashers").getFile()
                        .findResource("assets", "hackersandslashers", "player_animations", animationFile + ".json")),
                        moveName + " names " + animation + ", which the installed Hackers 'n Slashers must ship as a player animation");
            }
        }
        helper.succeed();
    }

    private static void collectPowerMoves(JsonElement element, Set<String> names) {
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("onPowerAttack") && object.get("onPowerAttack").isJsonObject()) {
                collectCompanionMoves(object.get("onPowerAttack"), names);
            }
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                collectPowerMoves(entry.getValue(), names);
            }
        } else if (element.isJsonArray()) {
            for (JsonElement inner : element.getAsJsonArray()) {
                collectPowerMoves(inner, names);
            }
        }
    }

    private static void collectCompanionMoves(JsonElement element, Set<String> names) {
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("attack") && object.get("attack").isJsonPrimitive()) {
                String attack = object.get("attack").getAsString();
                String prefix = Dropzone.MODID + ":companion/";
                if (attack.startsWith(prefix)) {
                    names.add(attack.substring(prefix.length()));
                }
            }
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                collectCompanionMoves(entry.getValue(), names);
            }
        } else if (element.isJsonArray()) {
            for (JsonElement inner : element.getAsJsonArray()) {
                collectCompanionMoves(inner, names);
            }
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void companionGuardsWithItsShieldWhileAnAttackerIsCloseAndLowersItToSwing(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        companion.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.setNoAi(true);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setNoAi(true);
        zombie.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 2.5);
        helper.getLevel().addFreshEntity(zombie);
        makeDurable(zombie);
        zombie.setTarget(companion);

        CompanionShieldGuardGoal guard = new CompanionShieldGuardGoal(companion);
        helper.assertFalse(companion.isGuardingWithShield(), "test setup: the shield starts lowered");
        guard.canUse();
        if (!Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS)) {
            helper.assertFalse(companion.isGuardingWithShield(),
                    "without Hackers 'n Slashers the shield stays cosmetic, exactly as before the integration");
            helper.succeed();
            return;
        }
        helper.assertTrue(companion.isGuardingWithShield(), "an attacker inside the guard radius raises the shield");
        helper.assertFalse(companion.isBlocking(), "a freshly raised shield is not blocking yet");
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(companion.isBlocking(), "six ticks after raising, the shield blocks");
            helper.assertTrue(companion.isInParryWindow(), "six ticks after raising is inside the parry window");
            helper.assertTrue(companion.isHoldingGuard(), "inside the parry window the raised shield holds the swing back");
            guard.canUse();
            helper.assertTrue(companion.isGuardingWithShield(), "the guard holds while the attacker stays close");
            companion.doHurtTarget(zombie);
            helper.assertFalse(companion.isGuardingWithShield(), "swinging lowers the shield");
            zombie.setTarget(null);
            guard.canUse();
            helper.assertFalse(companion.isGuardingWithShield(), "with nothing attacking it the companion keeps the shield down");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void shieldParryInsideTheWindowNegatesAFrontalHitAndALateGuardHalvesIt(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        companion.setYRot(0.0F);
        companion.setYBodyRot(0.0F);
        companion.setYHeadRot(0.0F);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        companion.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.setNoAi(true);
        float fullHealth = companion.getHealth();

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setNoAi(true);
        zombie.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 2.5);
        helper.getLevel().addFreshEntity(zombie);
        makeDurable(zombie);
        zombie.setTarget(companion);

        boolean hackersNSlashers = Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS);
        Optional<Holder.Reference<MobEffect>> stagger = BuiltInRegistries.MOB_EFFECT.getHolder(
                ResourceLocation.fromNamespaceAndPath(KnownModIds.HACKERS_N_SLASHERS, "stagger"));
        helper.assertValueEqual(stagger.isPresent(), hackersNSlashers, "the stagger effect exists exactly when Hackers 'n Slashers is loaded");

        companion.raiseShield();
        helper.assertTrue(companion.isGuardingWithShield(), "test setup: the shield is raised");
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(companion.isInParryWindow(), "six ticks after raising is inside the parry window");
            companion.hurt(helper.getLevel().damageSources().mobAttack(zombie), 6.0F);
            helper.assertValueEqual(companion.getHealth(), fullHealth, "a frontal hit inside the parry window is negated");
            helper.assertTrue(companion.isGuardingWithShield(), "the shield stays up after a parry");
            stagger.ifPresent(effect -> helper.assertTrue(zombie.hasEffect(effect), "a parry staggers the attacker under Hackers 'n Slashers"));
        });
        helper.runAfterDelay(32, () -> {
            helper.assertFalse(companion.isInParryWindow(), "thirty-two ticks after raising is outside the parry window");
            helper.assertTrue(companion.isBlocking(), "the shield is still up and blocking");
            helper.assertFalse(companion.isHoldingGuard(), "outside the parry window the raised shield no longer holds the swing back");
        });
        helper.runAfterDelay(44, () -> {
            helper.assertTrue(companion.isGuardingWithShield(), "the shield is still up");
            stagger.ifPresent(effect -> helper.assertFalse(zombie.hasEffect(effect),
                    "the parry stagger has worn off, so Hackers 'n Slashers no longer cancels the zombie's own hits"));
            companion.hurt(helper.getLevel().damageSources().mobAttack(zombie), 6.0F);
            if (hackersNSlashers) {
                helper.assertValueEqual(companion.getHealth(), fullHealth - 3.0F, "a late guard lets half of the hit through");
            } else {
                helper.assertValueEqual(companion.getHealth(), fullHealth,
                        "without the mod the block listener stays out of the way and a raised shield blocks all or nothing, as vanilla does");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void animatedSwingDefersTheHitOnlyWhileHackersNSlashersMobCombatIsOn(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        CompanionEntity companion = createCompanion(helper);
        BlockPos companionPos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.setNoAi(true);

        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setNoAi(true);
        zombie.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 1.6);
        helper.getLevel().addFreshEntity(zombie);
        makeDurable(zombie);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0D);
        zombie.setHealth(400.0F);
        zombie.setTarget(companion);
        float healthBefore = zombie.getHealth();

        helper.assertTrue(companion.doHurtTarget(zombie), "the swing is accepted");
        boolean deferred = CompanionCombat.integration().isWindingUp(companion);
        if (helper.getLevel().players().isEmpty()) {
            helper.assertValueEqual(deferred, CompanionCombat.integration().animatedAttacksAvailable(),
                    "the swing is deferred exactly when Hackers 'n Slashers animated mob combat is available");
        }
        if (deferred) {
            helper.assertValueEqual(zombie.getHealth(), healthBefore, "an animated swing holds its damage until the wind-up ends");
            helper.assertValueEqual(CompanionCombat.integration().describeLastAnimatedAttack(companion), "dropzone:companion/jump_slam",
                    "a fresh engagement with the jump off cooldown opens with the player's jumping slam");
            helper.runAfterDelay(16, () -> helper.assertTrue(zombie.getHealth() < healthBefore, "the deferred hit lands after the half-second wind-up"));
            helper.runAfterDelay(62, () -> {
                helper.assertTrue(companion.doHurtTarget(zombie), "a swing 62 ticks later, inside the combo window, is accepted");
                helper.assertValueEqual(CompanionCombat.integration().describeLastAnimatedAttack(companion), "dropzone:companion/sword_leftswing",
                        "the jump opener leaves the combo on its first step, so the next swing is the player's left swing");
            });
            helper.runAfterDelay(80, () -> {
                helper.assertTrue(companion.doHurtTarget(zombie), "the second swing of the combo is accepted once the left swing has finished");
                helper.assertValueEqual(CompanionCombat.integration().describeLastAnimatedAttack(companion), "dropzone:companion/sword_rightswing",
                        "the combo continues with the player's right swing");
            });
            helper.runAfterDelay(98, () -> {
                helper.assertTrue(companion.doHurtTarget(zombie), "the third swing of the combo is accepted");
                helper.assertValueEqual(CompanionCombat.integration().describeLastAnimatedAttack(companion), "dropzone:companion/sword_leftswing",
                        "the two-step combo wraps back to the left swing");
            });
            helper.runAfterDelay(116, () -> {
                helper.assertTrue(companion.doHurtTarget(zombie), "a fourth swing is accepted");
                helper.assertValueEqual(CompanionCombat.integration().describeLastAnimatedAttack(companion), "dropzone:companion/sword_rightswing",
                        "and alternates again, exactly like a player who keeps clicking");
                helper.succeed();
            });
        } else {
            helper.assertTrue(zombie.getHealth() < healthBefore, "without animated mob combat the hit lands at once");
            helper.succeed();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void animatedSwingsFollowTheHeldWeaponStyle(GameTestHelper helper) {
        if (!Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS) || !CompanionCombat.integration().animatedAttacksAvailable()) {
            helper.succeed();
            return;
        }
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(30, 0, 30))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        List<Item> weapons = List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_PICKAXE, Items.IRON_HOE, Items.TRIDENT, Items.MACE);
        List<List<String>> expected = List.of(
                List.of("jump_slam", "sword_leftswing", "sword_rightswing", "sword_leftswing"),
                List.of("jump_slam", "sword_leftswing", "sword_rightswing", "sword_leftswing"),
                List.of("jump_slam", "sword_leftswing", "sword_rightswing", "sword_leftswing"),
                List.of("sword_leftswing", "sword_rightswing", "sword_leftswing", "sword_rightswing"),
                List.of("trident_thrust", "trident_thrust", "trident_thrust", "trident_thrust"),
                List.of("jump_slam", "smash_rightswing", "smash_leftswing", "smash_rightswing"));
        List<CompanionEntity> companions = new ArrayList<>();
        List<Mob> targets = new ArrayList<>();
        for (int i = 0; i < weapons.size(); i++) {
            CompanionEntity companion = createCompanion(helper);
            BlockPos spot = helper.absolutePos(new BlockPos(2 + i * 4, 2, 2));
            companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapons.get(i)));
            helper.getLevel().addFreshEntity(companion);
            companion.setOnGround(true);
            companion.setNoAi(true);
            Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(zombie != null, "zombie entity creation failed");
            zombie.setNoAi(true);
            zombie.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 1.6);
            helper.getLevel().addFreshEntity(zombie);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000.0D);
            zombie.setHealth(2000.0F);
            companions.add(companion);
            targets.add(zombie);
        }
        for (int swing = 0; swing < 4; swing++) {
            int index = swing;
            helper.runAfterDelay(5 + swing * 45L, () -> {
                for (int i = 0; i < weapons.size(); i++) {
                    CompanionEntity companion = companions.get(i);
                    String holding = weapons.get(i).getDescription().getString();
                    helper.assertTrue(companion.doHurtTarget(targets.get(i)), "swing " + (index + 1) + " of a companion holding " + holding + " is accepted");
                    helper.assertValueEqual(CompanionCombat.integration().describeLastAnimatedAttack(companion), "dropzone:companion/" + expected.get(i).get(index),
                            "swing " + (index + 1) + " of a companion holding " + holding + " follows that weapon's own combo");
                }
                if (index == 3) {
                    helper.succeed();
                }
            });
        }
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void aPowerAttackChargesBeforeItLands(GameTestHelper helper) {
        if (!Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS) || !CompanionCombat.integration().animatedAttacksAvailable()) {
            helper.succeed();
            return;
        }
        layFormationFloor(helper, 1);
        CompanionEntity companion = createCompanion(helper);
        BlockPos spot = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.setNoAi(true);
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setNoAi(true);
        zombie.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5 + 2.4D);
        helper.getLevel().addFreshEntity(zombie);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000.0D);
        zombie.setHealth(2000.0F);
        float healthBefore = zombie.getHealth();

        helper.assertTrue(companion.doHurtTarget(zombie), "the opening swing is accepted");
        helper.assertValueEqual(CompanionCombat.integration().describeLastAnimatedAttack(companion), "dropzone:companion/power_trident_thrust",
                "a trident has no jump attack, so a target still more than two blocks away is opened on with the power attack");
        helper.runAfterDelay(10, () -> helper.assertValueEqual(zombie.getHealth(), healthBefore,
                "ten ticks in, the power attack is still charging and has not hit"));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(zombie.getHealth() < healthBefore, "the power attack lands once the charge-up and the swing's own wind-up are over");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void animatedReachFollowsTheHeldWeapon(GameTestHelper helper) {
        if (!Dropzone.integrations().isActive(KnownModIds.HACKERS_N_SLASHERS) || !CompanionCombat.integration().animatedAttacksAvailable()) {
            helper.succeed();
            return;
        }
        layFormationFloor(helper, 1);
        List<Item> weapons = List.of(Items.IRON_SWORD, Items.IRON_HOE, Items.MACE, Items.TRIDENT);
        List<Double> reaches = List.of(2.5D, 2.5D, 3.0D, 3.3D);
        for (int i = 0; i < weapons.size(); i++) {
            double reach = reaches.get(i);
            String holding = weapons.get(i).getDescription().getString();
            CompanionEntity companion = createCompanion(helper);
            BlockPos spot = helper.absolutePos(new BlockPos(2 + i * 3, 2, 8));
            companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapons.get(i)));
            helper.getLevel().addFreshEntity(companion);
            companion.setNoAi(true);
            Mob inside = EntityType.ZOMBIE.create(helper.getLevel());
            Mob outside = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(inside != null && outside != null, "zombie entity creation failed");
            inside.setNoAi(true);
            outside.setNoAi(true);
            inside.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5 + reach - 0.1D);
            outside.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5 - reach - 0.1D);
            helper.getLevel().addFreshEntity(inside);
            helper.getLevel().addFreshEntity(outside);
            helper.assertTrue(companion.isWithinMeleeAttackRange(inside), "a companion holding " + holding + " reaches a target " + (reach - 0.1D) + " blocks away");
            helper.assertFalse(companion.isWithinMeleeAttackRange(outside), "a companion holding " + holding + " does not reach a target " + (reach + 0.1D) + " blocks away");
            CompanionKitingGoal goal = new CompanionKitingGoal(companion);
            helper.assertTrue(Math.abs(goal.strikeRange() - (reach + 0.3D)) < 1.0E-6D,
                    "the kiting strike range of a companion holding " + holding + " is its reach plus 0.3, got " + goal.strikeRange());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionWithoutAMeleeWeaponPunchesInsteadOfSwingingTheSwordMoves(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        List<ItemStack> unarmedHands = List.of(ItemStack.EMPTY, new ItemStack(Items.BREAD), new ItemStack(Items.BOOK));
        for (int i = 0; i < unarmedHands.size(); i++) {
            ItemStack held = unarmedHands.get(i);
            CompanionEntity companion = createCompanion(helper);
            BlockPos companionPos = helper.absolutePos(new BlockPos(2 + i * 6, 2, 2));
            companion.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 0.5);
            companion.setItemSlot(EquipmentSlot.MAINHAND, held.copy());
            helper.getLevel().addFreshEntity(companion);
            companion.setOnGround(true);
            companion.setNoAi(true);

            Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(zombie != null, "zombie entity creation failed");
            zombie.setNoAi(true);
            zombie.setPos(companionPos.getX() + 0.5, companionPos.getY(), companionPos.getZ() + 1.6);
            helper.getLevel().addFreshEntity(zombie);
            makeDurable(zombie);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0D);
            zombie.setHealth(400.0F);
            float healthBefore = zombie.getHealth();

            String holding = held.isEmpty() ? "nothing" : held.getHoverName().getString();
            helper.assertTrue(companion.doHurtTarget(zombie), "a companion holding " + holding + " still punches");
            helper.assertFalse(CompanionCombat.integration().isWindingUp(companion),
                    "a companion holding " + holding + " must not wind up an animated sword swing");
            helper.assertValueEqual(CompanionCombat.integration().animatedSwingCount(companion), 0,
                    "a companion holding " + holding + " must not have started a sword move ("
                            + CompanionCombat.integration().describeLastAnimatedAttack(companion) + ")");
            helper.assertTrue(zombie.getHealth() < healthBefore, "the punch of a companion holding " + holding + " lands at once");
        }

        boolean extendedReach = CompanionCombat.integration().animatedAttacksAvailable();
        CompanionEntity armed = createCompanion(helper);
        CompanionEntity unarmed = createCompanion(helper);
        for (int i = 0; i < 2; i++) {
            CompanionEntity companion = i == 0 ? armed : unarmed;
            BlockPos spot = helper.absolutePos(new BlockPos(2 + i * 6, 2, 8));
            companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            companion.setItemSlot(EquipmentSlot.MAINHAND, i == 0 ? new ItemStack(Items.IRON_SWORD) : ItemStack.EMPTY);
            helper.getLevel().addFreshEntity(companion);
            companion.setNoAi(true);
        }
        Mob nearArmed = spawnStillHusk(helper, new BlockPos(2, 2, 10));
        Mob nearUnarmed = spawnStillHusk(helper, new BlockPos(8, 2, 10));
        helper.assertValueEqual(armed.isWithinMeleeAttackRange(nearArmed), extendedReach,
                "a companion with a sword reaches 2 blocks exactly when Hackers 'n Slashers mob combat extends the reach to 2.5");
        helper.assertFalse(unarmed.isWithinMeleeAttackRange(nearUnarmed), "a companion without a weapon reaches only as far as a fist, with or without Hackers 'n Slashers");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void animatedFlurryKeepsAdvancingAgainstALiveAttacker(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        companion.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0D);
        companion.setHealth(400.0F);

        Mob husk = EntityType.HUSK.create(helper.getLevel());
        helper.assertTrue(husk != null, "husk entity creation failed");
        husk.setPersistenceRequired();
        husk.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 1.6);
        helper.getLevel().addFreshEntity(husk);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0D);
        husk.setHealth(400.0F);
        husk.setTarget(companion);
        companion.setTarget(husk);

        helper.assertTrue(companion.doHurtTarget(husk), "the opening swing is accepted");
        if (!CompanionCombat.integration().isWindingUp(companion)) {
            helper.succeed();
            return;
        }
        List<String> swings = new ArrayList<>();
        List<Long> swingTicks = new ArrayList<>();
        swings.add(CompanionCombat.integration().describeLastAnimatedAttack(companion));
        swingTicks.add(helper.getTick());
        int[] seenSwings = {CompanionCombat.integration().animatedSwingCount(companion)};
        helper.onEachTick(() -> {
            int count = CompanionCombat.integration().animatedSwingCount(companion);
            if (count != seenSwings[0]) {
                seenSwings[0] = count;
                swings.add(CompanionCombat.integration().describeLastAnimatedAttack(companion));
                swingTicks.add(helper.getTick());
            }
        });
        helper.runAfterDelay(200, () -> {
            String timeline = swings + " at ticks " + swingTicks;
            helper.assertTrue(swings.size() >= 4,
                    "a companion guarding with a shield still lands at least four animated swings in 200 ticks of a live fight: " + timeline);
            List<String> cycle = List.of("dropzone:companion/sword_leftswing", "dropzone:companion/sword_rightswing");
            int position = cycle.indexOf(swings.get(0)) + 1;
            for (int i = 1; i < swings.size(); i++) {
                if (swingTicks.get(i) - swingTicks.get(i - 1) > HackersNSlashersCombatBridge.COMBO_RESET_TICKS) {
                    position = 0;
                }
                helper.assertValueEqual(swings.get(i), cycle.get(position % cycle.size()),
                        "swing " + (i + 1) + " continues the flurry across shield holds and wind-ups: " + timeline);
                position++;
            }
            helper.assertTrue(swings.contains("dropzone:companion/sword_leftswing") && swings.contains("dropzone:companion/sword_rightswing"),
                    "both of the player's sword swings appear within 200 ticks of a live fight: " + timeline);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 420)
    public static void aCompanionStopsSwingingOnceTheTargetItWasFlurryingIsDead(GameTestHelper helper) {
        if (!CompanionCombat.integration().isPresent()) {
            helper.succeed();
            return;
        }
        BlockPos floorOrigin = helper.absolutePos(new BlockPos(0, 1, 0));
        for (BlockPos pos : BlockPos.betweenClosed(floorOrigin, floorOrigin.offset(30, 0, 30))) {
            helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        int count = 49;
        List<CompanionEntity> companions = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            companions.add(createCompanion(helper));
        }
        List<Mob> husks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            CompanionEntity companion = companions.get(i);
            companion.setTame(true, false);
            BlockPos post = helper.absolutePos(new BlockPos(2 + (i % 7) * 4, 2, 2 + (i / 7) * 4));
            companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
            companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            if (i % 2 == 0) {
                companion.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            }
            helper.getLevel().addFreshEntity(companion);
            companion.setOnGround(true);
            companion.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0D);
            companion.setHealth(400.0F);

            Mob husk = EntityType.HUSK.create(helper.getLevel());
            helper.assertTrue(husk != null, "husk entity creation failed");
            husk.setPersistenceRequired();
            husk.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 1.6);
            helper.getLevel().addFreshEntity(husk);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0D);
            husk.setHealth(400.0F);
            husks.add(husk);
            helper.runAfterDelay(2 + i, () -> {
                husk.setTarget(companion);
                companion.setTarget(husk);
            });
        }
        helper.runAfterDelay(80, () -> {
            for (int i = 0; i < count; i++) {
                husks.get(i).hurt(helper.getLevel().damageSources().genericKill(), 1000.0F);
            }
        });
        int[] swingsOnceEverySwingCouldHaveFinished = new int[count];
        helper.runAfterDelay(140, () -> {
            for (int i = 0; i < count; i++) {
                swingsOnceEverySwingCouldHaveFinished[i] = CompanionCombat.integration().animatedSwingCount(companions.get(i));
            }
        });
        helper.runAfterDelay(300, () -> {
            StringBuilder swinging = new StringBuilder();
            StringBuilder stale = new StringBuilder();
            for (int i = 0; i < count; i++) {
                CompanionEntity companion = companions.get(i);
                if (CompanionCombat.integration().animatedSwingCount(companion) != swingsOnceEverySwingCouldHaveFinished[i]) {
                    swinging.append(" ").append(companion.getId());
                }
                if (companion.getTarget() != null) {
                    stale.append(" ").append(companion.getId());
                }
            }
            helper.assertTrue(swinging.length() == 0, "companions (entity ids" + swinging + ") kept swinging for 160 ticks after every target died");
            helper.assertTrue(stale.length() == 0, "companions (entity ids" + stale + ") still hold a dead target 220 ticks after it died");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void accessoriesAreAbsentUntilAnAccessoryIntegrationIsInstalled(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        AccessoryIntegration previous = CompanionAccessories.integration();
        try {
            CompanionAccessories.install(AccessoryIntegration.NONE);
            helper.assertFalse(CompanionAccessories.isPresent(), "nothing is present without an integration");
            helper.assertTrue(CompanionAccessories.slotGroups(companion).isEmpty(), "no slot groups without an integration");
            helper.assertTrue(CompanionAccessories.wornIn(companion, CompanionAccessories.BACK_SLOT).isEmpty(), "nothing is worn without an integration");
            helper.assertFalse(CompanionAccessories.equip(companion, "ring", new ItemStack(Items.GOLD_INGOT)), "nothing is equipped without an integration");

            AccessoryStandIn standIn = new AccessoryStandIn().withGroup("ring", 2, Items.GOLD_INGOT).withGroup("back", 1, Items.CHEST);
            CompanionAccessories.install(standIn);
            helper.assertValueEqual(CompanionAccessories.slotGroups(companion).stream().map(AccessorySlotGroup::id).toList(), List.of("ring", "back"),
                    "slot groups keep the order the integration gave them");
            helper.assertTrue(CompanionAccessories.equip(companion, "ring", new ItemStack(Items.GOLD_INGOT)), "a valid item is equipped");
            helper.assertFalse(CompanionAccessories.equip(companion, "ring", new ItemStack(Items.DIRT)), "an item the group refuses is not equipped");
            helper.assertTrue(CompanionAccessories.equip(companion, "ring", new ItemStack(Items.GOLD_INGOT)), "the second ring slot takes a second ring");
            helper.assertFalse(CompanionAccessories.equip(companion, "ring", new ItemStack(Items.GOLD_INGOT)), "a full group takes no more");
            helper.assertValueEqual(CompanionAccessories.wornIn(companion, "ring").size(), 2, "both rings are worn");
            helper.assertTrue(CompanionAccessories.wornIn(companion, "back").isEmpty(), "an empty group wears nothing");
            helper.assertTrue(CompanionAccessories.wornIn(companion, "belt").isEmpty(), "an unknown group wears nothing");

            AccessorySlotGroup ring = CompanionAccessories.slotGroups(companion).get(0);
            helper.assertTrue(ring.renderVisible().test(1), "worn items are shown on the model by default");
            CompanionAccessories.setRenderVisible(companion, "ring", 1, false);
            helper.assertFalse(CompanionAccessories.slotGroups(companion).get(0).renderVisible().test(1), "hiding one slot model is remembered");
            helper.assertTrue(CompanionAccessories.slotGroups(companion).get(0).renderVisible().test(0), "the other slot keeps its model");
        } finally {
            CompanionAccessories.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBackpackInTheBackAccessorySlotIsPreferredOverOneInTheChestSlot(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        ItemStackHandler chestStorage = new ItemStackHandler(2);
        ItemStackHandler barrelStorage = new ItemStackHandler(2);
        BackpackIntegration twoKinds = new BackpackIntegration() {
            @Override
            public boolean isBackpack(ItemStack stack) {
                return stack.is(Items.CHEST) || stack.is(Items.BARREL);
            }

            @Override
            public Optional<IItemHandler> storage(ItemStack backpack) {
                return Optional.of(backpack.is(Items.BARREL) ? barrelStorage : chestStorage);
            }
        };
        AccessoryIntegration previousAccessories = CompanionAccessories.integration();
        BackpackIntegration previousBackpacks = CompanionBackpacks.integration();
        try {
            AccessoryStandIn standIn = new AccessoryStandIn().withGroup("back", 1, Items.BARREL);
            CompanionAccessories.install(standIn);
            CompanionBackpacks.install(twoKinds);
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
            helper.assertTrue(CompanionBackpacks.worn(companion).is(Items.CHEST), "with an empty back slot the chest-slot backpack still counts");

            standIn.handler("back").setStackInSlot(0, new ItemStack(Items.BARREL));
            helper.assertTrue(CompanionBackpacks.worn(companion).is(Items.BARREL), "a backpack in the back slot wins over the chest slot");
            helper.assertTrue(AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 30)).isEmpty(), "the stack fits");
            helper.assertValueEqual(countInHandler(barrelStorage, Items.COBBLESTONE), 30, "cargo goes into the back-slot backpack");
            helper.assertValueEqual(countInHandler(chestStorage, Items.COBBLESTONE), 0, "the chest-slot backpack is left alone");

            standIn.handler("back").setStackInSlot(0, new ItemStack(Items.GOLD_INGOT));
            helper.assertTrue(CompanionBackpacks.worn(companion).is(Items.CHEST), "a back-slot item that is no backpack is ignored");

            standIn.handler("back").setStackInSlot(0, new ItemStack(Items.BARREL));
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            helper.assertTrue(CompanionBackpacks.worn(companion).is(Items.BARREL), "the back-slot backpack works while armor fills the chest slot");

            CompanionAccessories.install(AccessoryIntegration.NONE);
            helper.assertTrue(CompanionBackpacks.worn(companion).isEmpty(), "without the accessory integration the back slot does not exist");
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
            helper.assertTrue(CompanionBackpacks.worn(companion).is(Items.CHEST), "without the accessory integration the chest slot is the only place");
        } finally {
            CompanionAccessories.install(previousAccessories);
            CompanionBackpacks.install(previousBackpacks);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFailingAccessoryIntegrationDisablesItselfAndLeavesEquipmentVanilla(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        AccessoryIntegration previousAccessories = CompanionAccessories.integration();
        BackpackIntegration previousBackpacks = CompanionBackpacks.integration();
        try {
            CompanionAccessories.install(new AccessoryIntegration() {
                @Override
                public List<AccessorySlotGroup> slotGroups(LivingEntity wearer) {
                    throw new IllegalStateException("accessory api changed");
                }
            });
            helper.assertTrue(CompanionAccessories.isPresent(), "the failing stand-in is installed");
            helper.assertTrue(CompanionAccessories.slotGroups(companion).isEmpty(), "a failing integration offers no slots");
            helper.assertFalse(CompanionAccessories.isPresent(), "a failure disables the integration");

            CompanionAccessories.install(new AccessoryIntegration() {
                @Override
                public List<ItemStack> wornIn(LivingEntity wearer, String slotId) {
                    throw new NoClassDefFoundError("accessory classes are gone");
                }
            });
            helper.assertTrue(CompanionAccessories.wornIn(companion, "back").isEmpty(), "a linkage failure reads as nothing worn");
            helper.assertFalse(CompanionAccessories.isPresent(), "a linkage failure disables the integration");

            CompanionAccessories.install(new AccessoryIntegration() {
                @Override
                public List<AccessorySlotGroup> slotGroups(LivingEntity wearer) {
                    return List.of(new AccessorySlotGroup("ring", Component.literal("ring"), () -> {
                        throw new IllegalStateException("handler lookup failed");
                    }, null, true, index -> true));
                }
            });
            AccessorySlotGroup group = CompanionAccessories.slotGroups(companion).get(0);
            helper.assertTrue(CompanionAccessories.isPresent(), "building the group alone does not fail");
            helper.assertTrue(group.stacks().get() == AccessorySlotGroup.NO_STACKS, "a failing handler lookup reads as an empty group");
            helper.assertFalse(CompanionAccessories.isPresent(), "a failing handler lookup disables the integration");

            CompanionAccessories.install(new AccessoryIntegration() {
                @Override
                public List<ItemStack> wornIn(LivingEntity wearer, String slotId) {
                    throw new IllegalStateException("accessory api changed");
                }
            });
            CompanionBackpacks.install(chestBackedBackpackStandIn(new ItemStackHandler(2)));
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
            helper.assertFalse(CompanionBackpacks.worn(companion).isEmpty(), "a failing accessory lookup still leaves the chest-slot backpack");
            helper.assertFalse(CompanionAccessories.isPresent(), "the accessory integration disabled itself");
            helper.assertTrue(CompanionBackpacks.isPresent(), "the backpack integration is unaffected");
        } finally {
            CompanionAccessories.install(previousAccessories);
            CompanionBackpacks.install(previousBackpacks);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theCompanionMenuAppendsAccessorySlotsAsAColumnLeftOfTheCompanionPanel(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        AccessoryIntegration previousAccessories = CompanionAccessories.integration();
        BackpackIntegration previousBackpacks = CompanionBackpacks.integration();
        try {
            CompanionBackpacks.install(BackpackIntegration.NONE);
            CompanionAccessories.install(AccessoryIntegration.NONE);
            helper.assertValueEqual(new CompanionMenu(1, new Inventory(player), companion).slots.size(), 83, "without integrations the menu keeps only its documented slots");

            AccessoryStandIn standIn = new AccessoryStandIn()
                    .withGroup("ring", 2, Items.GOLD_INGOT).withGroup("back", 1, Items.CHEST).withGroup("curio", 9, Items.EMERALD);
            CompanionAccessories.install(standIn);
            Inventory inventory = new Inventory(player);
            CompanionMenu menu = new CompanionMenu(1, inventory, companion);

            helper.assertValueEqual(menu.slots.size(), 83 + 12, "twelve accessory slots follow the documented ones");
            helper.assertValueEqual(menu.accessorySlots().size(), 12, "one menu slot per accessory slot");
            helper.assertValueEqual(menu.slots.indexOf(menu.accessorySlots().get(0)), 83, "accessory slots start right after the documented indices");
            helper.assertValueEqual(menu.accessoryPanelWidth(), 2 * 18 + 14, "twelve slots need two columns");
            helper.assertValueEqual(menu.accessoryPanelX(), -2 - (2 * 18 + 14), "the panel sits two pixels left of the companion panel");
            helper.assertValueEqual(menu.accessoryPanelHeight(), 8 * 18 + 14, "a full column is eight slots tall");
            AccessorySlot first = menu.accessorySlots().get(0);
            helper.assertValueEqual(first.x, menu.accessoryPanelX() + 8, "first slot x");
            helper.assertValueEqual(first.y, 8, "first slot y lines up with the armor column");
            helper.assertValueEqual(menu.accessorySlots().get(7).y, 8 + 7 * 18, "the eighth slot ends the first column");
            helper.assertValueEqual(menu.accessorySlots().get(7).x, first.x, "the first column keeps one x");
            helper.assertValueEqual(menu.accessorySlots().get(8).x, first.x + 18, "the ninth slot starts the second column");
            helper.assertValueEqual(menu.accessorySlots().get(8).y, 8, "the second column starts at the top");
            helper.assertValueEqual(menu.accessorySlots().get(2).group().id(), "back", "the third slot belongs to the back group");
            helper.assertValueEqual(menu.accessorySlots().get(1).indexInGroup(), 1, "the second slot is the second ring");
            helper.assertTrue(menu.slots.get(83).mayPlace(new ItemStack(Items.GOLD_INGOT)), "a ring fits a ring slot");
            helper.assertFalse(menu.slots.get(83).mayPlace(new ItemStack(Items.DIRT)), "dirt fits no ring slot");
            helper.assertFalse(menu.slots.get(85).mayPlace(new ItemStack(Items.GOLD_INGOT)), "a ring does not fit the back slot");

            inventory.setItem(0, new ItemStack(Items.GOLD_INGOT));
            inventory.setItem(1, new ItemStack(Items.DIRT));
            helper.assertTrue(menu.quickMoveStack(player, 74).is(Items.GOLD_INGOT), "shift-clicking a ring moves it");
            helper.assertTrue(standIn.handler("ring").getStackInSlot(0).is(Items.GOLD_INGOT), "the ring lands in a ring slot");
            helper.assertValueEqual(countInInventory(inventory, Items.GOLD_INGOT), 0, "the ring left the inventory of the viewer");
            menu.quickMoveStack(player, 75);
            helper.assertTrue(standIn.handler("ring").getStackInSlot(1).isEmpty(), "dirt never lands in an accessory slot");
            helper.assertValueEqual(countInInventory(inventory, Items.DIRT), 1, "the dirt stays with the viewer");

            helper.assertTrue(menu.quickMoveStack(player, 83).is(Items.GOLD_INGOT), "shift-clicking a worn ring takes it off");
            helper.assertTrue(standIn.handler("ring").getStackInSlot(0).isEmpty(), "the ring slot is empty again");
            helper.assertValueEqual(countInInventory(inventory, Items.GOLD_INGOT), 1, "the ring is back in the inventory of the viewer");
        } finally {
            CompanionAccessories.install(previousAccessories);
            CompanionBackpacks.install(previousBackpacks);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void accessorySlotsFollowAReplacedHandlerAndSurviveAShrunkenOne(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        AtomicReference<ItemStackHandler> live = new AtomicReference<>(new ItemStackHandler(2));
        live.get().setStackInSlot(1, new ItemStack(Items.GOLD_INGOT));
        AccessoryIntegration previousAccessories = CompanionAccessories.integration();
        BackpackIntegration previousBackpacks = CompanionBackpacks.integration();
        try {
            CompanionBackpacks.install(BackpackIntegration.NONE);
            CompanionAccessories.install(new AccessoryIntegration() {
                @Override
                public List<AccessorySlotGroup> slotGroups(LivingEntity wearer) {
                    return List.of(new AccessorySlotGroup("ring", Component.literal("ring"), live::get, null, false, index -> true));
                }
            });
            CompanionMenu menu = new CompanionMenu(1, new Inventory(player), companion);
            helper.assertTrue(menu.slots.get(84).getItem().is(Items.GOLD_INGOT), "a slot reads the content of its handler");

            ItemStackHandler replacement = new ItemStackHandler(2);
            replacement.setStackInSlot(1, new ItemStack(Items.EMERALD));
            live.set(replacement);
            helper.assertTrue(menu.slots.get(84).getItem().is(Items.EMERALD), "a slot follows a replaced handler");

            live.set(new ItemStackHandler(1));
            helper.assertTrue(menu.slots.get(84).getItem().isEmpty(), "a slot beyond a shrunken handler reads empty");
            helper.assertFalse(menu.slots.get(84).mayPlace(new ItemStack(Items.GOLD_INGOT)), "a slot beyond a shrunken handler refuses items");
            helper.assertFalse(menu.slots.get(84).mayPickup(player), "a slot beyond a shrunken handler gives nothing");
            menu.slots.get(84).set(new ItemStack(Items.GOLD_INGOT));
            helper.assertTrue(live.get().getStackInSlot(0).isEmpty(), "a write beyond a shrunken handler is ignored");
        } finally {
            CompanionAccessories.install(previousAccessories);
            CompanionBackpacks.install(previousBackpacks);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theAccessoryColumnsStopAtFortyEightSlots(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        AccessoryIntegration previousAccessories = CompanionAccessories.integration();
        BackpackIntegration previousBackpacks = CompanionBackpacks.integration();
        try {
            CompanionBackpacks.install(BackpackIntegration.NONE);
            CompanionAccessories.install(new AccessoryStandIn().withGroup("curio", 60, Items.GOLD_INGOT));
            CompanionMenu menu = new CompanionMenu(1, new Inventory(player), companion);
            helper.assertValueEqual(menu.accessorySlots().size(), CompanionMenu.MAX_ACCESSORY_SLOTS, "extra slots are left out");
            helper.assertValueEqual(menu.slots.size(), 83 + 48, "the documented slots plus the capped column set");
            helper.assertValueEqual(menu.accessoryPanelWidth(), 6 * 18 + 14, "forty-eight slots fill six columns");
        } finally {
            CompanionAccessories.install(previousAccessories);
            CompanionBackpacks.install(previousBackpacks);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theBackpackWindowOpensScrollsAndWritesThroughToTheWornPack(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        ItemStackHandler contents = new ItemStackHandler(81);
        contents.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 5));
        contents.setStackInSlot(30, new ItemStack(Items.EMERALD, 2));
        contents.setStackInSlot(80, new ItemStack(Items.DIAMOND, 1));
        AccessoryIntegration previousAccessories = CompanionAccessories.integration();
        BackpackIntegration previousBackpacks = CompanionBackpacks.integration();
        try {
            CompanionAccessories.install(AccessoryIntegration.NONE);
            CompanionBackpacks.install(backpackStandInWithContents(contents));
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
            CompanionMenu menu = new CompanionMenu(1, new Inventory(player), companion);

            helper.assertValueEqual(menu.slots.size(), 83 + 54, "the backpack window adds fifty-four slots");
            helper.assertValueEqual(menu.backpackWindowSlots().size(), 54, "the window is nine columns by six rows");
            helper.assertValueEqual(menu.backpackSlotCount(), 81, "the menu knows the size of the worn pack when it is created");
            helper.assertTrue(menu.backpackAvailable(), "a worn pack makes the backpack button available");
            helper.assertFalse(menu.backpackPanelShown(), "the panel starts closed");
            helper.assertTrue(menu.backpackWindowSlots().stream().noneMatch(Slot::isActive), "closed window slots are inactive");
            helper.assertFalse(menu.canTakeItemForPickAll(new ItemStack(Items.COBBLESTONE), menu.backpackWindowSlots().get(0)), "a double click cannot pull from a closed window");

            helper.assertTrue(menu.clickMenuButton(player, CompanionMenu.OPEN_BACKPACK_PANEL), "the open request is accepted");
            helper.assertTrue(menu.backpackPanelShown(), "the panel is open");
            helper.assertValueEqual(menu.backpackVisibleRows(), 6, "a nine-row pack shows six rows");
            helper.assertTrue(menu.backpackScrollable(), "a nine-row pack scrolls");
            Slot first = menu.backpackWindowSlots().get(0);
            helper.assertTrue(first.isActive(), "open window slots are active");
            helper.assertTrue(first.getItem().is(Items.COBBLESTONE), "window slot 0 shows pack slot 0");
            helper.assertValueEqual(first.x, 8, "first window slot x");
            helper.assertValueEqual(first.y, 166 + 17, "first window slot y sits below the companion panel header");
            helper.assertValueEqual(menu.backpackWindowSlots().get(53).x, 8 + 8 * 18, "last window slot x");
            helper.assertValueEqual(menu.backpackWindowSlots().get(53).y, 166 + 17 + 5 * 18, "last window slot y");
            helper.assertTrue(menu.canTakeItemForPickAll(new ItemStack(Items.COBBLESTONE), first), "a double click may pull from an open window");

            helper.assertTrue(menu.clickMenuButton(player, CompanionMenu.SCROLL_BACKPACK_BASE + 3), "the scroll request is accepted");
            helper.assertValueEqual(menu.backpackScrollRow(), 3, "the window scrolled three rows");
            helper.assertTrue(menu.backpackWindowSlots().get(3).getItem().is(Items.EMERALD), "window slot 3 now shows pack slot 30");
            helper.assertTrue(menu.backpackWindowSlots().get(53).getItem().is(Items.DIAMOND), "the last window slot shows the last pack slot");
            menu.clickMenuButton(player, CompanionMenu.SCROLL_BACKPACK_BASE + 99);
            helper.assertValueEqual(menu.backpackScrollRow(), 3, "scrolling stops at the end");

            menu.backpackWindowSlots().get(0).set(new ItemStack(Items.GOLD_INGOT, 3));
            helper.assertTrue(contents.getStackInSlot(27).is(Items.GOLD_INGOT), "a write lands in the scrolled pack slot");
            helper.assertValueEqual(contents.getStackInSlot(27).getCount(), 3, "the written count is kept");
            helper.assertTrue(contents.getStackInSlot(0).is(Items.COBBLESTONE), "the first pack slot is untouched");

            companion.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            menu.broadcastChanges();
            helper.assertValueEqual(menu.backpackSlotCount(), 0, "taking the pack off empties the window");
            helper.assertFalse(menu.backpackPanelShown(), "the panel closes with the pack");
            helper.assertValueEqual(menu.backpackScrollRow(), 0, "the scroll position resets with the pack");
            helper.assertTrue(menu.backpackWindowSlots().get(0).getItem().isEmpty(), "a window without a pack reads empty");
        } finally {
            CompanionAccessories.install(previousAccessories);
            CompanionBackpacks.install(previousBackpacks);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theBackpackWindowClosesRowsPastTheEndOfThePack(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        AccessoryIntegration previousAccessories = CompanionAccessories.integration();
        BackpackIntegration previousBackpacks = CompanionBackpacks.integration();
        try {
            CompanionAccessories.install(AccessoryIntegration.NONE);
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));

            CompanionBackpacks.install(backpackStandInWithContents(new ItemStackHandler(45)));
            CompanionMenu small = new CompanionMenu(1, new Inventory(player), companion);
            small.clickMenuButton(player, CompanionMenu.OPEN_BACKPACK_PANEL);
            helper.assertValueEqual(small.backpackVisibleRows(), 5, "a forty-five slot pack shows five rows");
            helper.assertFalse(small.backpackScrollable(), "a pack of up to six rows does not scroll");
            helper.assertTrue(small.backpackWindowSlots().get(44).isActive(), "the last pack slot is shown");
            helper.assertFalse(small.backpackWindowSlots().get(45).isActive(), "the sixth row does not exist for this pack");

            CompanionBackpacks.install(backpackStandInWithContents(new ItemStackHandler(120)));
            CompanionMenu large = new CompanionMenu(2, new Inventory(player), companion);
            large.clickMenuButton(player, CompanionMenu.OPEN_BACKPACK_PANEL);
            helper.assertValueEqual(CompanionMenu.maxScrollRow(120), 8, "a 120 slot pack scrolls eight rows");
            large.clickMenuButton(player, CompanionMenu.SCROLL_BACKPACK_BASE + 8);
            helper.assertTrue(large.backpackWindowSlots().get(47).isActive(), "pack slot 119 is the last real slot");
            helper.assertFalse(large.backpackWindowSlots().get(48).isActive(), "pack slot 120 does not exist");
            helper.assertFalse(large.backpackWindowSlots().get(53).isActive(), "the rest of the last row is closed");
            helper.assertFalse(large.backpackWindowSlots().get(48).mayPlace(new ItemStack(Items.COBBLESTONE)), "a closed slot refuses items");
        } finally {
            CompanionAccessories.install(previousAccessories);
            CompanionBackpacks.install(previousBackpacks);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void shiftClickingMovesItemsBetweenTheOpenBackpackAndTheViewer(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        ItemStackHandler contents = new ItemStackHandler(27);
        AccessoryIntegration previousAccessories = CompanionAccessories.integration();
        BackpackIntegration previousBackpacks = CompanionBackpacks.integration();
        try {
            CompanionAccessories.install(AccessoryIntegration.NONE);
            CompanionBackpacks.install(backpackStandInWithContents(contents));
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
            Inventory inventory = new Inventory(player);
            CompanionMenu menu = new CompanionMenu(1, inventory, companion);

            inventory.setItem(0, new ItemStack(Items.COBBLESTONE, 20));
            menu.quickMoveStack(player, 74);
            helper.assertValueEqual(countInHandler(contents, Items.COBBLESTONE), 0, "a closed panel leaves the pack alone");
            helper.assertValueEqual(countInInventory(inventory, Items.COBBLESTONE), 20, "the stack only moved inside the viewer inventory");

            menu.clickMenuButton(player, CompanionMenu.OPEN_BACKPACK_PANEL);
            inventory.clearContent();
            inventory.setItem(2, new ItemStack(Items.COBBLESTONE, 20));
            helper.assertTrue(menu.quickMoveStack(player, 76).is(Items.COBBLESTONE), "shift-clicking into an open panel moves the stack");
            helper.assertValueEqual(countInHandler(contents, Items.COBBLESTONE), 20, "the pack received the stack");
            helper.assertValueEqual(countInInventory(inventory, Items.COBBLESTONE), 0, "the viewer gave it up");

            helper.assertTrue(menu.quickMoveStack(player, 83).is(Items.COBBLESTONE), "shift-clicking a window slot takes the stack out");
            helper.assertValueEqual(countInHandler(contents, Items.COBBLESTONE), 0, "the pack gave the stack up");
            helper.assertValueEqual(countInInventory(inventory, Items.COBBLESTONE), 20, "the viewer got it back");
        } finally {
            CompanionAccessories.install(previousAccessories);
            CompanionBackpacks.install(previousBackpacks);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFailingBackpackContentsLookupClosesTheWindowAndDisablesTheIntegration(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        CompanionEntity companion = createCompanion(helper);
        AccessoryIntegration previousAccessories = CompanionAccessories.integration();
        BackpackIntegration previousBackpacks = CompanionBackpacks.integration();
        try {
            CompanionAccessories.install(AccessoryIntegration.NONE);
            companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
            CompanionBackpacks.install(new BackpackIntegration() {
                @Override
                public boolean isBackpack(ItemStack stack) {
                    return stack.is(Items.CHEST);
                }

                @Override
                public Optional<IItemHandlerModifiable> contents(ItemStack backpack) {
                    throw new IllegalStateException("backpack api changed");
                }
            });
            CompanionMenu menu = new CompanionMenu(1, new Inventory(player), companion);
            helper.assertFalse(CompanionBackpacks.isPresent(), "the failing lookup disabled the integration");
            helper.assertValueEqual(menu.backpackSlotCount(), 0, "no pack size is reported");
            helper.assertFalse(menu.backpackAvailable(), "the backpack button stays unavailable");
            helper.assertTrue(menu.backpackWindowSlots().get(0).getItem().isEmpty(), "the window reads empty");

            ItemStackHandler broken = new ItemStackHandler(27) {
                @Override
                public ItemStack getStackInSlot(int slot) {
                    throw new IllegalStateException("handler failed");
                }
            };
            CompanionBackpacks.install(backpackStandInWithContents(broken));
            CompanionMenu second = new CompanionMenu(2, new Inventory(player), companion);
            second.clickMenuButton(player, CompanionMenu.OPEN_BACKPACK_PANEL);
            helper.assertTrue(second.backpackWindowSlots().get(0).getItem().isEmpty(), "a failing handler call reads as an empty slot");
            helper.assertFalse(CompanionBackpacks.isPresent(), "a failing handler call disables the integration");
        } finally {
            CompanionAccessories.install(previousAccessories);
            CompanionBackpacks.install(previousBackpacks);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aSophisticatedBackpackOpensInlineInTheCompanionMenu(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.SOPHISTICATED_BACKPACKS)) {
            helper.succeed();
            return;
        }
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        Item backpackItem = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(KnownModIds.SOPHISTICATED_BACKPACKS, "backpack"));
        CompanionEntity companion = createCompanion(helper);
        companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(backpackItem));
        Inventory inventory = new Inventory(player);
        CompanionMenu menu = new CompanionMenu(1, inventory, companion);
        helper.assertValueEqual(menu.backpackSlotCount(), 27, "a leather backpack has 27 slots by default");
        helper.assertTrue(menu.clickMenuButton(player, CompanionMenu.OPEN_BACKPACK_PANEL), "the panel opens for a real pack");
        Slot first = menu.backpackWindowSlots().get(0);
        helper.assertTrue(first.isActive(), "the first window slot is shown");
        helper.assertTrue(first.mayPlace(new ItemStack(Items.COBBLESTONE)), "the real pack accepts cobblestone");
        first.set(new ItemStack(Items.DIAMOND, 7));
        helper.assertValueEqual(AssignedStorage.cargoCounts(companion).getOrDefault(Items.DIAMOND, 0), 7, "a window write reaches the real pack");
        helper.assertValueEqual(first.getMaxStackSize(new ItemStack(Items.DIAMOND)), 64, "an unupgraded pack stacks to the normal limit");
        helper.assertValueEqual(AssignedStorage.cargoCounts(companion).getOrDefault(Items.DIAMOND, 0), 7, "asking for the limit leaves the contents alone");

        helper.assertTrue(menu.quickMoveStack(player, first.index).is(Items.DIAMOND), "shift-clicking a window slot takes the stack out");
        helper.assertValueEqual(countInInventory(inventory, Items.DIAMOND), 7, "the viewer received it");
        helper.assertTrue(AssignedStorage.cargoCounts(companion).isEmpty(), "the pack gave it up");

        inventory.setItem(0, new ItemStack(Items.COBBLESTONE, 30));
        menu.quickMoveStack(player, 74);
        helper.assertValueEqual(AssignedStorage.cargoCounts(companion).getOrDefault(Items.COBBLESTONE, 0), 30, "shift-clicking into the open panel fills the real pack");
        helper.succeed();
    }

    private static BackpackIntegration backpackStandInWithContents(IItemHandlerModifiable contents) {
        return new BackpackIntegration() {
            @Override
            public boolean isBackpack(ItemStack stack) {
                return stack.is(Items.CHEST);
            }

            @Override
            public Optional<IItemHandler> storage(ItemStack backpack) {
                return Optional.of(contents);
            }

            @Override
            public Optional<IItemHandlerModifiable> contents(ItemStack backpack) {
                return Optional.of(contents);
            }
        };
    }

    @GameTest(template = "empty")
    public static void curiosGivesCompanionsTheirDatapackSlotsAndKeepsAndDropsWhatTheyWear(GameTestHelper helper) {
        boolean loaded = ModList.get().isLoaded(KnownModIds.CURIOS);
        helper.assertValueEqual(CompanionAccessories.isPresent(), loaded, "the accessory seam is installed exactly when Curios is loaded");
        if (!loaded) {
            helper.succeed();
            return;
        }
        CompanionEntity companion = createCompanion(helper);
        BlockPos spot = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        List<String> ids = CompanionAccessories.slotGroups(companion).stream().map(AccessorySlotGroup::id).toList();
        helper.assertTrue(ids.containsAll(List.of("head", "necklace", "back", "body", "bracelet", "hands", "ring", "belt", "charm", "curio")),
                "the datapack gives a companion every default Curios slot, but it has " + ids);
        CuriosGameTestSupport.registerAsGenericCurio(Items.GOLD_INGOT);
        helper.assertFalse(CompanionAccessories.equip(companion, "curio", new ItemStack(Items.DIRT)), "an item that is no curio fits no slot");
        helper.assertFalse(CompanionAccessories.equip(companion, "ring", new ItemStack(Items.GOLD_INGOT)), "a generic curio does not fit a ring slot, which wants the ring tag");
        helper.assertTrue(CompanionAccessories.equip(companion, "curio", new ItemStack(Items.GOLD_INGOT)), "the generic curio slot takes a curio");
        helper.assertValueEqual(CompanionAccessories.wornIn(companion, "curio").size(), 1, "the worn item is listed");

        CompanionEntity reloaded = loadCopy(helper, companion);
        helper.assertValueEqual(CompanionAccessories.wornIn(reloaded, "curio").size(), 1, "the worn item survives saving and loading the companion");
        helper.assertTrue(CompanionAccessories.wornIn(reloaded, "curio").get(0).is(Items.GOLD_INGOT), "it is the same item");

        AccessorySlotGroup curioGroup = CompanionAccessories.slotGroups(companion).stream().filter(group -> group.id().equals("curio")).findFirst().orElseThrow();
        helper.assertTrue(curioGroup.renderToggleable(), "the model of a curio can be hidden");
        helper.assertTrue(curioGroup.renderVisible().test(0), "a worn curio is shown by default");
        CompanionAccessories.setRenderVisible(companion, "curio", 0, false);
        helper.assertFalse(CompanionAccessories.slotGroups(companion).stream().filter(group -> group.id().equals("curio")).findFirst().orElseThrow()
                .renderVisible().test(0), "hiding the model is stored in Curios");

        companion.hurt(helper.getLevel().damageSources().genericKill(), 1000.0F);
        helper.runAfterDelay(5, () -> {
            boolean dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, companion.getBoundingBox().inflate(4.0D)).stream()
                    .anyMatch(drop -> drop.getItem().is(Items.GOLD_INGOT));
            helper.assertTrue(dropped, "what a companion wears drops where it dies");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aSophisticatedBackpackWornInTheCuriosBackSlotCarriesTheCargo(GameTestHelper helper) {
        boolean bothLoaded = ModList.get().isLoaded(KnownModIds.CURIOS) && ModList.get().isLoaded(KnownModIds.SOPHISTICATED_BACKPACKS);
        if (!bothLoaded) {
            helper.succeed();
            return;
        }
        Item backpackItem = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(KnownModIds.SOPHISTICATED_BACKPACKS, "backpack"));
        helper.assertFalse(backpackItem == Items.AIR, "Sophisticated Backpacks registers its backpack item");
        CompanionEntity companion = createCompanion(helper);
        helper.getLevel().addFreshEntity(companion);
        helper.assertTrue(CompanionBackpacks.worn(companion).isEmpty(), "a companion without a backpack wears none");
        helper.assertTrue(CompanionAccessories.equip(companion, CompanionAccessories.BACK_SLOT, new ItemStack(backpackItem)),
                "Curios accepts a Sophisticated Backpack in the back slot");
        helper.assertTrue(companion.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "the chest slot stays free for armor");
        helper.assertFalse(CompanionBackpacks.worn(companion).isEmpty(), "the back-slot backpack is the backpack of the companion");
        helper.assertTrue(AssignedStorage.insertIntoCargo(companion, new ItemStack(Items.COBBLESTONE, 200)).isEmpty(), "the backpack takes the stack");
        helper.assertValueEqual(companion.getInventory().countItem(Items.COBBLESTONE), 0, "the own cargo of the companion stays empty while the backpack has room");

        CompanionEntity reloaded = loadCopy(helper, companion);
        helper.assertValueEqual(AssignedStorage.cargoCounts(reloaded).getOrDefault(Items.COBBLESTONE, 0), 200, "the contents survive saving and loading the companion");
        helper.assertValueEqual(AssignedStorage.extractFromCargo(companion, Items.COBBLESTONE, 50).getCount(), 50, "extraction works through the back-slot backpack");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void spellcastingIsAbsentUntilASpellcastingIntegrationIsInstalled(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        SpellcastingIntegration previous = CompanionSpells.integration();
        try {
            CompanionSpells.install(SpellcastingIntegration.NONE);
            helper.assertFalse(CompanionSpells.isPresent(), "nothing is present without an integration");
            CompanionSpells.tick(companion);
            helper.assertFalse(CompanionSpells.canCast(companion, SpellcastingIntegration.Role.ATTACK, companion), "nothing can be cast without an integration");
            helper.assertFalse(CompanionSpells.begin(companion, SpellcastingIntegration.Role.HEAL, null), "no cast begins without an integration");
            helper.assertFalse(CompanionSpells.isCasting(companion), "nothing is being cast without an integration");
            helper.assertFalse(CompanionSpells.holdsStill(companion), "nothing holds the companion still without an integration");
            CompanionSpells.forget(companion);
            CompanionSpells.cancel(companion);

            SpellStandIn standIn = new SpellStandIn();
            CompanionSpells.install(standIn);
            helper.assertTrue(CompanionSpells.isPresent(), "the stand-in is installed");
            CompanionSpells.tick(companion);
            helper.assertValueEqual(standIn.ticks, 1, "the holder forwards the per-tick call");
            standIn.ready.put(SpellcastingIntegration.Role.HEAL, true);
            helper.assertTrue(CompanionSpells.begin(companion, SpellcastingIntegration.Role.HEAL, null), "the holder forwards a cast");
            helper.assertTrue(CompanionSpells.isCasting(companion), "the cast is reported");
            CompanionSpells.cancel(companion);
            helper.assertFalse(CompanionSpells.isCasting(companion), "a cancelled cast stops");
        } finally {
            CompanionSpells.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theSpellcastingGoalCastsAtTargetsItCanSeeAndHealsWhenHurt(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 12, 12);
        fillWith(helper, helper.absolutePos(new BlockPos(5, 2, 1)), helper.absolutePos(new BlockPos(5, 5, 3)), Blocks.STONE.defaultBlockState());
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        BlockPos post = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        Mob visible = spawnStillHusk(helper, new BlockPos(2, 2, 9));
        Mob hidden = spawnStillHusk(helper, new BlockPos(9, 2, 2));

        SpellcastingIntegration previous = CompanionSpells.integration();
        SpellStandIn standIn = new SpellStandIn();
        try {
            CompanionSpells.install(standIn);
            standIn.ready.put(SpellcastingIntegration.Role.ATTACK, true);
            helper.assertFalse(new CompanionSpellcastingGoal(companion, SpellcastingIntegration.Role.ATTACK).canUse(), "an attack spell needs a target");

            companion.setTarget(hidden);
            helper.assertFalse(new CompanionSpellcastingGoal(companion, SpellcastingIntegration.Role.ATTACK).canUse(), "an attack spell needs a clear line to the target");

            companion.setTarget(visible);
            standIn.ready.put(SpellcastingIntegration.Role.ATTACK, false);
            helper.assertFalse(new CompanionSpellcastingGoal(companion, SpellcastingIntegration.Role.ATTACK).canUse(), "nothing happens while no spell is ready");
            standIn.ready.put(SpellcastingIntegration.Role.ATTACK, true);
            CompanionSpellcastingGoal attack = new CompanionSpellcastingGoal(companion, SpellcastingIntegration.Role.ATTACK);
            helper.assertTrue(attack.canUse(), "a ready attack spell and a target in sight start the goal");
            helper.assertFalse(attack.canUse(), "the goal does not look again before its check interval has passed");
            attack.start();
            helper.assertValueEqual(standIn.calls, List.of("begin ATTACK"), "starting the goal begins one attack cast");
            helper.assertTrue(standIn.lastTarget == visible, "the cast is aimed at the target of the companion");
            helper.assertTrue(attack.canContinueToUse(), "the goal runs while the cast does");
            attack.stop();
            helper.assertValueEqual(standIn.cancels, 1, "interrupting the goal cancels the cast");
            helper.assertFalse(attack.canContinueToUse(), "the goal ends with the cast");

            standIn.ready.put(SpellcastingIntegration.Role.HEAL, true);
            helper.assertFalse(new CompanionSpellcastingGoal(companion, SpellcastingIntegration.Role.HEAL).canUse(), "a healthy companion does not heal");
            companion.setHealth(companion.getMaxHealth() * 0.4F);
            CompanionSpellcastingGoal heal = new CompanionSpellcastingGoal(companion, SpellcastingIntegration.Role.HEAL);
            helper.assertTrue(heal.canUse(), "a companion below half health heals");
            heal.start();
            helper.assertValueEqual(standIn.calls, List.of("begin ATTACK", "begin HEAL"), "the heal begins as a heal cast");
            standIn.finishCast();
            helper.assertFalse(heal.canContinueToUse(), "the heal goal ends when the cast completes by itself");
            heal.stop();
            helper.assertValueEqual(standIn.cancels, 1, "a completed cast is not cancelled again");
        } finally {
            CompanionSpells.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFailingSpellcastingIntegrationDisablesItselfAndLeavesCombatVanilla(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        SpellcastingIntegration previous = CompanionSpells.integration();
        try {
            assertSpellcastingFailureDisables(helper, new SpellcastingIntegration() {
                @Override
                public void tick(LivingEntity caster) {
                    throw new IllegalStateException("magic api changed");
                }
            }, () -> CompanionSpells.tick(companion), "tick");
            assertSpellcastingFailureDisables(helper, new SpellcastingIntegration() {
                @Override
                public boolean canCast(LivingEntity caster, Role role, LivingEntity enemy, List<LivingEntity> allies) {
                    throw new NoClassDefFoundError("spell classes are gone");
                }
            }, () -> helper.assertFalse(CompanionSpells.canCast(companion, SpellcastingIntegration.Role.ATTACK, companion), "a failing check reads as nothing castable"), "canCast");
            assertSpellcastingFailureDisables(helper, new SpellcastingIntegration() {
                @Override
                public boolean begin(LivingEntity caster, Role role, LivingEntity enemy, List<LivingEntity> allies) {
                    throw new IllegalStateException("magic api changed");
                }
            }, () -> helper.assertFalse(CompanionSpells.begin(companion, SpellcastingIntegration.Role.HEAL, null), "a failing begin reads as no cast"), "begin");
            assertSpellcastingFailureDisables(helper, new SpellcastingIntegration() {
                @Override
                public List<SpellEntry> classSpells(CombatProfile profile) {
                    throw new IllegalStateException("magic api changed");
                }
            }, () -> helper.assertTrue(CompanionSpells.classSpells(CombatProfile.CLERIC).isEmpty(), "a failing class lookup reads as no spells"), "classSpells");
            assertSpellcastingFailureDisables(helper, new SpellcastingIntegration() {
                @Override
                public SpellListing listing(LivingEntity caster, CombatProfile profile) {
                    throw new NoClassDefFoundError("spell classes are gone");
                }
            }, () -> helper.assertTrue(CompanionSpells.listing(companion, CombatProfile.CLERIC).usable().isEmpty(), "a failing listing reads as no spells"), "listing");
            assertSpellcastingFailureDisables(helper, new SpellcastingIntegration() {
                @Override
                public boolean isCasting(LivingEntity caster) {
                    throw new IllegalStateException("magic api changed");
                }
            }, () -> helper.assertFalse(CompanionSpells.isCasting(companion), "a failing lookup reads as not casting"), "isCasting");
            assertSpellcastingFailureDisables(helper, new SpellcastingIntegration() {
                @Override
                public boolean holdsStill(LivingEntity caster) {
                    throw new IllegalStateException("magic api changed");
                }
            }, () -> helper.assertFalse(CompanionSpells.holdsStill(companion), "a failing lookup holds nothing still"), "holdsStill");
            assertSpellcastingFailureDisables(helper, new SpellcastingIntegration() {
                @Override
                public void cancel(LivingEntity caster) {
                    throw new IllegalStateException("magic api changed");
                }
            }, () -> CompanionSpells.cancel(companion), "cancel");
            assertSpellcastingFailureDisables(helper, new SpellcastingIntegration() {
                @Override
                public void forget(LivingEntity caster) {
                    throw new IllegalStateException("magic api changed");
                }
            }, () -> CompanionSpells.forget(companion), "forget");
        } finally {
            CompanionSpells.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theSpellcasterProfileNeedsTheIntegrationAndStepsAsideForSpells(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 24, 24);
        SpellcastingIntegration previous = CompanionSpells.integration();
        SpellStandIn standIn = new SpellStandIn();
        try {
            CompanionSpells.install(SpellcastingIntegration.NONE);
            CompanionEntity bare = spawnSpellcaster(helper, 2, 2, 6);
            helper.assertValueEqual(bare.getProfile(), CombatProfile.ADAPTIVE, "without the spellcasting integration the Spellcaster profile reads as Adaptive");
            helper.assertFalse(bare.fightsAsCaster(), "nobody fights as a caster without the integration");

            CompanionSpells.install(standIn);
            standIn.readiness.put(SpellcastingIntegration.Role.ATTACK, SpellcastingIntegration.Readiness.NO_SPELLS);
            CompanionEntity spellless = spawnSpellcaster(helper, 6, 2, 6);
            helper.assertValueEqual(spellless.getProfile(), CombatProfile.SPELLCASTER, "with the integration the profile is the Spellcaster profile");
            helper.assertFalse(spellless.fightsAsCaster(), "a spellcaster with no spell of its own fights like an adaptive companion");
            helper.assertTrue(new CompanionMeleeAttackGoal(spellless, 1.0D, true).canUse(), "and the melee goal runs for it");

            standIn.readiness.put(SpellcastingIntegration.Role.ATTACK, SpellcastingIntegration.Readiness.WAITING);
            CompanionEntity waiting = spawnSpellcaster(helper, 10, 2, 6);
            helper.assertFalse(waiting.fightsAsCaster(), "a spellcaster whose spells are all on cooldown or out of mana does not start a caster fight");
            helper.assertTrue(new CompanionMeleeAttackGoal(waiting, 1.0D, true).canUse(), "and fights in melee meanwhile");

            standIn.readiness.put(SpellcastingIntegration.Role.ATTACK, SpellcastingIntegration.Readiness.READY);
            CompanionEntity ready = spawnSpellcaster(helper, 14, 2, 6);
            helper.assertTrue(ready.fightsAsCaster(), "a spellcaster with a ready attack spell fights as a caster");
            helper.assertFalse(new CompanionMeleeAttackGoal(ready, 1.0D, true).canUse(), "the melee goal leaves the fight to the caster goal");
            ready.getInventory().setItem(0, new ItemStack(Items.LANTERN));
            ready.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
            helper.assertTrue(ready.leavesMainHandAlone(), "the spellcaster profile leaves the main hand to the player");
            helper.assertFalse(ready.trySwapToBetterMainhand(), "a bare-handed spellcaster does not pick up the hotbar sword by itself");
            helper.assertTrue(ready.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty(), "and its hand stays empty");
            ready.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOOK));
            helper.assertFalse(ready.trySwapToBetterMainhand(), "nor does it trade the book in its hand for the sword");
            helper.assertTrue(ready.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BOOK), "the book stays in hand");
            ready.setProfile(CombatProfile.MELEE);
            helper.assertFalse(ready.leavesMainHandAlone(), "other profiles manage their own main hand");
            helper.assertTrue(ready.trySwapToBetterMainhand(), "a melee companion does trade the book for the sword");
            helper.assertFalse(ready.fightsAsCaster(), "other profiles never fight as a caster");
        } finally {
            CompanionSpells.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theSpellcasterGoalKeepsACastingDistanceAndCastsFirst(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 28, 28);
        SpellcastingIntegration previous = CompanionSpells.integration();
        SpellStandIn standIn = new SpellStandIn();
        try {
            CompanionSpells.install(standIn);
            standIn.readiness.put(SpellcastingIntegration.Role.ATTACK, SpellcastingIntegration.Readiness.READY);
            standIn.ready.put(SpellcastingIntegration.Role.ATTACK, true);
            int[][] casterAndTargetZ = {{14, 17}, {2, 12}, {2, 22}};
            String[] labels = {"too close", "at a good distance", "too far away"};
            for (int i = 0; i < casterAndTargetZ.length; i++) {
                CompanionEntity caster = spawnSpellcaster(helper, 3 + i * 8, casterAndTargetZ[i][0], casterAndTargetZ[i][1] - casterAndTargetZ[i][0]);
                LivingEntity husk = caster.getTarget();
                standIn.calls.clear();
                CompanionSpellcasterGoal goal = new CompanionSpellcasterGoal(caster);
                helper.assertTrue(goal.canUse(), "the caster goal starts for a target " + labels[i]);
                goal.start();
                goal.tick();
                helper.assertValueEqual(standIn.calls, List.of("begin ATTACK"), "the first thing a caster does with a target " + labels[i] + " is cast");
                standIn.finishCast();
                goal.tick();
                double distance = caster.distanceTo(husk);
                switch (i) {
                    case 0 -> {
                        helper.assertTrue(caster.getNavigation().isInProgress(), "a caster " + labels[i] + " steps away");
                        helper.assertTrue(caster.getNavigation().getPath().getEndNode().asBlockPos().distSqr(husk.blockPosition()) > distance * distance,
                                "and steps away from the target, not toward it");
                    }
                    case 1 -> helper.assertFalse(caster.getNavigation().isInProgress(), "a caster " + labels[i] + " holds its ground");
                    default -> {
                        helper.assertTrue(caster.getNavigation().isInProgress(), "a caster " + labels[i] + " closes in");
                        helper.assertTrue(caster.getNavigation().getPath().getEndNode().asBlockPos().distSqr(husk.blockPosition()) < distance * distance,
                                "and closes in on the target, not away from it");
                    }
                }
                goal.stop();
                helper.assertFalse(caster.getNavigation().isInProgress(), "stopping the goal stops the walking");
            }
        } finally {
            CompanionSpells.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aSpellcasterThatCannotCastSoonHandsTheFightToMeleeButWaitsOutAShortCooldown(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 24, 24);
        SpellcastingIntegration previous = CompanionSpells.integration();
        SpellStandIn standIn = new SpellStandIn();
        try {
            CompanionSpells.install(standIn);
            standIn.readiness.put(SpellcastingIntegration.Role.ATTACK, SpellcastingIntegration.Readiness.READY);

            CompanionEntity briefWait = spawnSpellcaster(helper, 4, 4, 10);
            CompanionSpellcasterGoal briefGoal = new CompanionSpellcasterGoal(briefWait);
            helper.assertTrue(briefGoal.canUse(), "the caster goal starts while a spell is ready");
            briefGoal.start();
            standIn.readiness.put(SpellcastingIntegration.Role.ATTACK, SpellcastingIntegration.Readiness.WAITING);
            standIn.waitTicks = 10;
            briefGoal.tick();
            helper.assertTrue(briefWait.fightsAsCaster(), "a spellcaster whose next spell is ready within half a second keeps the fight");
            helper.assertTrue(briefGoal.canContinueToUse(), "and its caster goal keeps running");

            CompanionEntity longWait = spawnSpellcaster(helper, 12, 4, 10);
            CompanionSpellcasterGoal longGoal = new CompanionSpellcasterGoal(longWait);
            standIn.readiness.put(SpellcastingIntegration.Role.ATTACK, SpellcastingIntegration.Readiness.READY);
            helper.assertTrue(longGoal.canUse(), "the caster goal starts while a spell is ready");
            longGoal.start();
            standIn.readiness.put(SpellcastingIntegration.Role.ATTACK, SpellcastingIntegration.Readiness.WAITING);
            standIn.waitTicks = 140;
            longGoal.tick();
            helper.assertFalse(longWait.fightsAsCaster(), "a spellcaster that cannot cast for seven seconds fights in melee instead");
            helper.assertFalse(longGoal.canContinueToUse(), "its caster goal lets go");
            helper.assertTrue(new CompanionMeleeAttackGoal(longWait, 1.0D, true).canUse(), "and the melee goal takes over");
        } finally {
            CompanionSpells.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 280)
    public static void aSpellcasterCompanionHoldsItsDistanceAndCastsInsteadOfCharging(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 24, 24);
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        companion.setProfile(CombatProfile.SPELLCASTER);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", IronsSpellsGameTestSupport.spellbookWith(3, "irons_spellbooks:firebolt", "irons_spellbooks:icicle", "irons_spellbooks:magic_missile")),
                "the spellbook fits the spellbook slot");
        Mob target = spawnStillHusk(helper, new BlockPos(3, 2, 15));
        companion.setTarget(target);
        IronsSpellsGameTestSupport.ManaWatch manaWatch = new IronsSpellsGameTestSupport.ManaWatch(companion);
        double[] closest = {Double.MAX_VALUE};
        helper.onEachTick(() -> {
            manaWatch.sample();
            closest[0] = Math.min(closest[0], companion.distanceTo(target));
        });
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(manaWatch.spent(), "a spellcaster casts at its target");
            helper.assertTrue(closest[0] > 8.0D, "a spellcaster holds its ground instead of charging, but came as near as " + closest[0] + " blocks");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 280)
    public static void aSpellcasterWithoutManaFightsInMeleeUntilItCanCastAgain(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 24, 24);
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        companion.setProfile(CombatProfile.SPELLCASTER);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", IronsSpellsGameTestSupport.spellbookWith(3, "irons_spellbooks:firebolt")),
                "the spellbook fits the spellbook slot");
        IronsSpellsGameTestSupport.setMana(companion, 0.0F);
        Mob target = spawnStillHusk(helper, new BlockPos(3, 2, 13));
        companion.setTarget(target);
        helper.succeedWhen(() -> helper.assertTrue(companion.distanceTo(target) < 3.0D,
                "a spellcaster with no mana walks up to fight in melee, but is " + companion.distanceTo(target) + " blocks away"));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSpellcasterKeepsTheStaffInItsHandInsteadOfSwappingToASword(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 24, 24);
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        companion.setProfile(CombatProfile.SPELLCASTER);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        ItemStack staff = IronsSpellsGameTestSupport.staffWith(2, "irons_spellbooks:magic_missile");
        companion.setItemSlot(EquipmentSlot.MAINHAND, staff);
        companion.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        Mob target = spawnStillHusk(helper, new BlockPos(3, 2, 12));
        companion.setTarget(target);
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(companion.getItemBySlot(EquipmentSlot.MAINHAND).is(staff.getItem()),
                    "a spellcaster keeps its spell staff in hand, but holds " + companion.getItemBySlot(EquipmentSlot.MAINHAND));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSpellcasterWithTheSavedGoldBookKillsAChargingHuskFromRange(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 31, 31);
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        companion.setProfile(CombatProfile.SPELLCASTER);
        BlockPos post = helper.absolutePos(new BlockPos(15, 2, 14));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        ItemStack book = IronsSpellsGameTestSupport.parseItem(helper.getLevel().registryAccess(), IronsSpellsGameTestSupport.SAVED_GOLD_BOOK_ARGUMENT);
        helper.assertValueEqual(IronsSpellsGameTestSupport.spellIdsIn(book), List.of("irons_spellbooks:magic_missile"),
                "the gold book as saved in the dev world holds only Magic Missile");
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", book), "the gold book fits the spellbook slot");
        Mob husk = EntityType.HUSK.create(helper.getLevel());
        helper.assertTrue(husk != null, "husk entity creation failed");
        husk.setPersistenceRequired();
        BlockPos spot = helper.absolutePos(new BlockPos(15, 2, 30));
        husk.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(husk);
        husk.setOnGround(true);
        husk.setTarget(companion);
        companion.setTarget(husk);
        IronsSpellsGameTestSupport.ManaWatch manaWatch = new IronsSpellsGameTestSupport.ManaWatch(companion);
        double[] closest = {Double.MAX_VALUE};
        helper.onEachTick(() -> {
            manaWatch.sample();
            IronsSpellsGameTestSupport.trimCooldownsTo(companion, 25);
            if (husk.isAlive()) {
                closest[0] = Math.min(closest[0], companion.distanceTo(husk));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(husk.isAlive(), "the spellcaster has not killed the charging husk yet");
            helper.assertTrue(manaWatch.spent(), "the husk died without the spellcaster casting");
            helper.assertTrue(closest[0] > 2.5D, "the husk reached punching range, as near as " + closest[0] + " blocks");
            helper.assertTrue(companion.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty(),
                    "the spellcaster's hand stayed empty, but holds " + companion.getItemBySlot(EquipmentSlot.MAINHAND));
        });
    }

    private static CompanionEntity spawnSpellcaster(GameTestHelper helper, int x, int z, int targetOffsetZ) {
        CompanionEntity caster = createCompanion(helper);
        caster.setProfile(CombatProfile.SPELLCASTER);
        BlockPos spot = helper.absolutePos(new BlockPos(x, 2, z));
        caster.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(caster);
        caster.setOnGround(true);
        caster.setNoAi(true);
        Mob husk = spawnStillHusk(helper, new BlockPos(x, 2, z + targetOffsetZ));
        caster.setTarget(husk);
        return caster;
    }

    private static void assertSpellcastingFailureDisables(GameTestHelper helper, SpellcastingIntegration failing, Runnable call, String what) {
        CompanionSpells.install(failing);
        helper.assertTrue(CompanionSpells.isPresent(), "the failing " + what + " stand-in is installed");
        call.run();
        helper.assertFalse(CompanionSpells.isPresent(), "a failing " + what + " disables the integration");
    }

    private static Mob spawnStillHusk(GameTestHelper helper, BlockPos relativePos) {
        Mob husk = EntityType.HUSK.create(helper.getLevel());
        helper.assertTrue(husk != null, "husk entity creation failed");
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        husk.getAttribute(Attributes.ARMOR).setBaseValue(10.0D);
        BlockPos spot = helper.absolutePos(relativePos);
        husk.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(husk);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
        husk.setHealth(1000.0F);
        return husk;
    }

    private static final class SpellStandIn implements SpellcastingIntegration {
        final Map<Role, Boolean> ready = new HashMap<>();
        final Map<Role, Readiness> readiness = new HashMap<>();
        int waitTicks = Integer.MAX_VALUE;
        final List<String> calls = new ArrayList<>();
        LivingEntity castingCaster;
        LivingEntity lastTarget;
        List<LivingEntity> lastAllies = List.of();
        final Map<CombatProfile, List<SpellEntry>> classSpells = new HashMap<>();
        SpellListing listing = SpellListing.EMPTY;
        final List<LivingEntity> forgotten = new ArrayList<>();
        int ticks;
        int cancels;

        @Override
        public void tick(LivingEntity caster) {
            this.ticks++;
        }

        @Override
        public boolean canCast(LivingEntity caster, Role role, LivingEntity enemy, List<LivingEntity> allies) {
            return this.castingCaster == null && this.ready.getOrDefault(role, false);
        }

        @Override
        public boolean begin(LivingEntity caster, Role role, LivingEntity enemy, List<LivingEntity> allies) {
            if (!this.canCast(caster, role, enemy, allies)) {
                return false;
            }
            this.castingCaster = caster;
            this.lastTarget = enemy;
            this.lastAllies = allies;
            this.calls.add("begin " + role);
            return true;
        }

        @Override
        public List<SpellEntry> classSpells(CombatProfile profile) {
            return this.classSpells.getOrDefault(profile, List.of());
        }

        @Override
        public SpellListing listing(LivingEntity caster, CombatProfile profile) {
            return this.listing;
        }

        @Override
        public Readiness readiness(LivingEntity caster, Role role) {
            return this.readiness.getOrDefault(role, Readiness.NO_SPELLS);
        }

        @Override
        public int ticksUntilReady(LivingEntity caster, Role role) {
            return this.waitTicks;
        }

        @Override
        public boolean isCasting(LivingEntity caster) {
            return this.castingCaster == caster;
        }

        @Override
        public void cancel(LivingEntity caster) {
            if (this.castingCaster == caster) {
                this.castingCaster = null;
                this.cancels++;
            }
        }

        @Override
        public void forget(LivingEntity caster) {
            this.forgotten.add(caster);
        }

        void finishCast() {
            this.castingCaster = null;
        }
    }

    @GameTest(template = "empty")
    public static void theClericProfileNeedsTheIntegrationAndFightsAsACasterWithAnAttackSpell(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 24, 24);
        helper.assertTrue(CombatProfile.CLERIC.castsSpells() && CombatProfile.SPELLCASTER.castsSpells(), "both spell profiles cast spells");
        helper.assertFalse(CombatProfile.ADAPTIVE.castsSpells() || CombatProfile.MELEE.castsSpells(), "the weapon profiles do not");
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_profile");
        SpellcastingIntegration previous = CompanionSpells.integration();
        SpellStandIn standIn = new SpellStandIn();
        try {
            CompanionSpells.install(SpellcastingIntegration.NONE);
            CompanionEntity bare = placeSpellTestCompanion(helper, team, new BlockPos(2, 2, 2), CombatProfile.CLERIC, true);
            helper.assertValueEqual(bare.getProfile(), CombatProfile.ADAPTIVE, "without the spellcasting integration the Cleric profile reads as Adaptive");

            CompanionSpells.install(standIn);
            standIn.readiness.put(SpellcastingIntegration.Role.ATTACK, SpellcastingIntegration.Readiness.READY);
            CompanionEntity cleric = placeSpellTestCompanion(helper, team, new BlockPos(8, 2, 2), CombatProfile.CLERIC, true);
            helper.assertValueEqual(cleric.getProfile(), CombatProfile.CLERIC, "with the integration the profile is the Cleric profile");
            helper.assertTrue(cleric.fightsAsCaster(), "a cleric with a ready attack spell fights as a caster");
            helper.assertTrue(cleric.leavesMainHandAlone(), "the Cleric profile leaves the main hand to the player");
            cleric.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
            helper.assertFalse(cleric.trySwapToBetterMainhand(), "a bare-handed cleric does not pick up the hotbar sword by itself");
        } finally {
            CompanionSpells.install(previous);
            helper.getLevel().getScoreboard().removePlayerTeam(team);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aSavedCasterProfileIsKeptWhenTheSpellcastingIntegrationIsMissing(GameTestHelper helper) {
        SpellcastingIntegration previous = CompanionSpells.integration();
        try {
            for (CombatProfile caster : List.of(CombatProfile.SPELLCASTER, CombatProfile.CLERIC)) {
                CompanionSpells.install(SpellcastingIntegration.NONE);
                CompanionEntity companion = createCompanion(helper);
                companion.setProfile(caster);
                helper.assertValueEqual(companion.getProfile(), CombatProfile.ADAPTIVE, caster + " reads as Adaptive without the integration");
                CompanionEntity reloaded = loadCopy(helper, companion);
                helper.assertValueEqual(reloaded.getProfile(), CombatProfile.ADAPTIVE,
                        caster + " still reads as Adaptive after a save and load without the integration");
                CompanionSpells.install(new SpellStandIn());
                helper.assertValueEqual(reloaded.getProfile(), caster,
                        caster + " comes back once the integration returns, because the save kept it");
            }
        } finally {
            CompanionSpells.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theClericHealGoalOffersEveryAllyInSightNeediestFirst(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 30, 12);
        fillWith(helper, helper.absolutePos(new BlockPos(12, 2, 1)), helper.absolutePos(new BlockPos(12, 5, 5)), Blocks.STONE.defaultBlockState());
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_heal_goal");
        PlayerTeam strangers = freshTeam(helper, "dropzone_cleric_heal_goal_strangers");
        SpellcastingIntegration previous = CompanionSpells.integration();
        SpellStandIn standIn = new SpellStandIn();
        try {
            CompanionSpells.install(standIn);
            standIn.ready.put(SpellcastingIntegration.Role.HEAL, true);
            standIn.readiness.put(SpellcastingIntegration.Role.HEAL, SpellcastingIntegration.Readiness.READY);
            CompanionEntity cleric = placeSpellTestCompanion(helper, team, new BlockPos(2, 2, 3), CombatProfile.CLERIC, true);
            CompanionEntity wounded = placeSpellTestCompanion(helper, team, new BlockPos(6, 2, 3), CombatProfile.MELEE, true);
            CompanionEntity bruised = placeSpellTestCompanion(helper, team, new BlockPos(8, 2, 5), CombatProfile.MELEE, true);
            CompanionEntity behindWall = placeSpellTestCompanion(helper, team, new BlockPos(16, 2, 3), CombatProfile.MELEE, true);
            CompanionEntity stranger = placeSpellTestCompanion(helper, strangers, new BlockPos(5, 2, 7), CombatProfile.MELEE, true);
            CompanionEntity tooFar = placeSpellTestCompanion(helper, team, new BlockPos(29, 2, 10), CombatProfile.MELEE, true);
            helper.assertFalse(new CompanionSpellcastingGoal(cleric, SpellcastingIntegration.Role.HEAL).canUse(),
                    "nobody is hurt, so no heal starts however ready the spell is");
            wounded.setHealth(4.0F);
            bruised.setHealth(10.0F);
            behindWall.setHealth(2.0F);
            stranger.setHealth(2.0F);
            tooFar.setHealth(2.0F);

            CompanionSpellcastingGoal heal = new CompanionSpellcastingGoal(cleric, SpellcastingIntegration.Role.HEAL);
            helper.assertTrue(heal.canUse(), "a cleric with allies to heal and a ready heal starts the goal");
            heal.start();
            helper.assertValueEqual(standIn.calls, List.of("begin HEAL"), "starting the goal begins one heal cast");
            helper.assertValueEqual(standIn.lastAllies, List.of(wounded, bruised),
                    "the cast is offered the hurt allies in sight and in range, neediest first");

            standIn.finishCast();
            cleric.setHealth(12.0F);
            CompanionSpellcastingGoal healSelf = new CompanionSpellcastingGoal(cleric, SpellcastingIntegration.Role.HEAL);
            helper.assertTrue(healSelf.canUse(), "a hurt cleric and hurt allies start the goal again");
            healSelf.start();
            helper.assertValueEqual(standIn.lastAllies, List.of(wounded, bruised, cleric),
                    "a cleric that is hurt itself is offered too, after the allies that are worse off");
        } finally {
            CompanionSpells.install(previous);
            helper.getLevel().getScoreboard().removePlayerTeam(team);
            helper.getLevel().getScoreboard().removePlayerTeam(strangers);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theClericBuffGoalWaitsForAThreatAndOnlyClericsBuff(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 20, 20);
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_buff_goal");
        SpellcastingIntegration previous = CompanionSpells.integration();
        SpellStandIn standIn = new SpellStandIn();
        try {
            CompanionSpells.install(standIn);
            standIn.ready.put(SpellcastingIntegration.Role.BUFF, true);
            standIn.readiness.put(SpellcastingIntegration.Role.BUFF, SpellcastingIntegration.Readiness.READY);
            CompanionEntity cleric = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 3), CombatProfile.CLERIC, true);
            CompanionEntity friend = placeSpellTestCompanion(helper, team, new BlockPos(6, 2, 3), CombatProfile.MELEE, true);
            CompanionEntity spellcaster = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 10), CombatProfile.SPELLCASTER, true);
            CompanionEntity calmCleric = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 28), CombatProfile.CLERIC, true);
            Mob husk = spawnStillHusk(helper, new BlockPos(14, 2, 3));
            husk.setTarget(friend);

            helper.assertFalse(new CompanionSpellcastingGoal(calmCleric, SpellcastingIntegration.Role.BUFF).canUse(), "a cleric with no hostile within sixteen blocks does not buff");
            CompanionSpellcastingGoal buff = new CompanionSpellcastingGoal(cleric, SpellcastingIntegration.Role.BUFF);
            helper.assertTrue(buff.canUse(), "a hostile that targets an ally within sixteen blocks starts the buff goal");
            buff.start();
            helper.assertValueEqual(standIn.calls, List.of("begin BUFF"), "starting the goal begins one buff cast");
            helper.assertTrue(standIn.lastTarget == husk, "the threat is passed as the enemy, which decides how close a timed cast may be");
            helper.assertTrue(standIn.lastAllies.contains(friend) && standIn.lastAllies.contains(cleric), "the buff is offered the ally and the cleric itself");
            standIn.finishCast();
            helper.assertFalse(new CompanionSpellcastingGoal(spellcaster, SpellcastingIntegration.Role.BUFF).canUse(), "a Spellcaster never buffs, threat or not");
        } finally {
            CompanionSpells.install(previous);
            helper.getLevel().getScoreboard().removePlayerTeam(team);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionRemovedFromTheLevelIsForgottenByTheSpellcastingIntegration(GameTestHelper helper) {
        PlayerTeam team = freshTeam(helper, "dropzone_forget_caster");
        SpellcastingIntegration previous = CompanionSpells.integration();
        SpellStandIn standIn = new SpellStandIn();
        try {
            CompanionSpells.install(standIn);
            CompanionEntity companion = placeSpellTestCompanion(helper, team, new BlockPos(2, 2, 2), CombatProfile.CLERIC, true);
            helper.assertTrue(standIn.forgotten.isEmpty(), "nothing is forgotten while the companion is in the level");
            companion.discard();
            helper.assertTrue(standIn.forgotten.contains(companion), "removing the companion tells the integration to drop whatever it keeps for it, such as a cast in flight");
        } finally {
            CompanionSpells.install(previous);
            helper.getLevel().getScoreboard().removePlayerTeam(team);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void eachSpellClassOwnsAnExplicitSpellList(GameTestHelper helper) {
        Map<String, SpellRoles.Entry> spellcaster = SpellRoles.table(CombatProfile.SPELLCASTER);
        helper.assertValueEqual(spellcaster.size(), 14, "the Spellcaster list keeps its twelve attacks and two heals");
        helper.assertValueEqual(spellIdsWithRole(spellcaster, SpellcastingIntegration.Role.ATTACK).size(), 12, "twelve attack spells");
        helper.assertValueEqual(spellIdsWithRole(spellcaster, SpellcastingIntegration.Role.HEAL),
                List.of("irons_spellbooks:heal", "irons_spellbooks:greater_heal"), "the two self heals");
        helper.assertTrue(spellIdsWithRole(spellcaster, SpellcastingIntegration.Role.BUFF).isEmpty(), "the Spellcaster casts no buffs");
        for (CombatProfile profile : List.of(CombatProfile.MELEE, CombatProfile.RANGED, CombatProfile.ADAPTIVE, CombatProfile.MELEE_FIRST)) {
            helper.assertTrue(SpellRoles.table(profile) == spellcaster, profile + " casts from the Spellcaster list, as it did before the Cleric existed");
        }

        Map<String, SpellRoles.Entry> cleric = SpellRoles.table(CombatProfile.CLERIC);
        helper.assertValueEqual(spellIdsWithRole(cleric, SpellcastingIntegration.Role.HEAL),
                List.of("irons_spellbooks:blessing_of_life", "irons_spellbooks:heal", "irons_spellbooks:healing_circle", "irons_spellbooks:greater_heal"),
                "the Cleric heals with Blessing of Life, Heal, Healing Circle and Greater Heal");
        helper.assertValueEqual(spellIdsWithRole(cleric, SpellcastingIntegration.Role.BUFF),
                List.of("irons_spellbooks:fortify", "irons_spellbooks:haste"), "the Cleric buffs with Fortify and Haste");
        helper.assertValueEqual(spellIdsWithRole(cleric, SpellcastingIntegration.Role.ATTACK),
                List.of("irons_spellbooks:guiding_bolt", "irons_spellbooks:wisp", "irons_spellbooks:sunbeam"), "the Cleric attacks with holy spells only");
        helper.assertFalse(cleric.containsKey("irons_spellbooks:firebolt"), "the Cleric does not cast the Spellcaster's elemental attacks");
        helper.assertTrue(cleric.values().stream().filter(entry -> entry.role() == SpellcastingIntegration.Role.BUFF).allMatch(entry -> entry.effect() != null),
                "every buff names the effect that shows it is active");
        helper.assertTrue(SpellRoles.spellIds().containsAll(cleric.keySet()) && SpellRoles.spellIds().containsAll(spellcaster.keySet()),
                "the combined list covers both classes");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void aClericHealsAnHurtAllyWithBlessingOfLife(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 16, 16);
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_blessing");
        CompanionEntity cleric = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 3), CombatProfile.CLERIC, false);
        CompanionEntity patient = placeSpellTestCompanion(helper, team, new BlockPos(9, 2, 3), CombatProfile.MELEE, true);
        helper.assertTrue(CompanionAccessories.equip(cleric, "spellbook", IronsSpellsGameTestSupport.spellbookWith(2, "irons_spellbooks:blessing_of_life")),
                "the spellbook fits the spellbook slot");
        IronsSpellsGameTestSupport.ManaWatch manaWatch = new IronsSpellsGameTestSupport.ManaWatch(cleric);
        patient.setHealth(4.0F);
        helper.succeedWhen(() -> {
            manaWatch.sample();
            helper.assertTrue(patient.getHealth() > 8.0F, "the cleric healed its hurt ally, which has " + patient.getHealth());
            helper.assertTrue(manaWatch.spent(), "the heal cost mana");
            helper.assertTrue(cleric.getHealth() >= cleric.getMaxHealth(), "the cleric itself was never hurt");
            helper.getLevel().getScoreboard().removePlayerTeam(team);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aClericBuffsItsAlliesWithFortifyAndHasteWhenAHostileTargetsTheGroup(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 20, 20);
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_buffs");
        CompanionEntity cleric = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 3), CombatProfile.CLERIC, false);
        CompanionEntity friend = placeSpellTestCompanion(helper, team, new BlockPos(7, 2, 3), CombatProfile.MELEE, true);
        helper.assertTrue(CompanionAccessories.equip(cleric, "spellbook", IronsSpellsGameTestSupport.spellbookWith(1, "irons_spellbooks:fortify", "irons_spellbooks:haste")),
                "the spellbook fits the spellbook slot");
        IronsSpellsGameTestSupport.raiseMaxMana(cleric, 400.0D);
        Mob husk = spawnStillHusk(helper, new BlockPos(3, 2, 14));
        husk.setTarget(friend);
        Holder<MobEffect> fortify = effectHolder("irons_spellbooks:fortify");
        Holder<MobEffect> hastened = effectHolder("irons_spellbooks:hastened");
        helper.succeedWhen(() -> {
            helper.assertTrue(friend.hasEffect(fortify), "the ally is fortified");
            helper.assertTrue(friend.hasEffect(hastened), "the ally is hastened");
            helper.assertTrue(cleric.hasEffect(fortify), "the fortify area includes the cleric itself");
            helper.getLevel().getScoreboard().removePlayerTeam(team);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClericKeepsItsBuffsForAFightAndItsManaForHealing(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 20, 20);
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_peace");
        CompanionEntity cleric = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 3), CombatProfile.CLERIC, false);
        CompanionEntity friend = placeSpellTestCompanion(helper, team, new BlockPos(7, 2, 3), CombatProfile.MELEE, true);
        helper.assertTrue(CompanionAccessories.equip(cleric, "spellbook", IronsSpellsGameTestSupport.spellbookWith(1, "irons_spellbooks:fortify", "irons_spellbooks:haste")),
                "the spellbook fits the spellbook slot");
        IronsSpellsGameTestSupport.raiseMaxMana(cleric, 400.0D);

        CompanionEntity reservingCleric = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 12), CombatProfile.CLERIC, true);
        CompanionEntity freeSpellcaster = placeSpellTestCompanion(helper, team, new BlockPos(9, 2, 12), CombatProfile.SPELLCASTER, true);
        for (CompanionEntity caster : List.of(reservingCleric, freeSpellcaster)) {
            helper.assertTrue(CompanionAccessories.equip(caster, "spellbook", IronsSpellsGameTestSupport.spellbookWith(1, "irons_spellbooks:guiding_bolt", "irons_spellbooks:heal")),
                    "the spellbook fits the spellbook slot");
        }
        int boltCost = IronsSpellsGameTestSupport.manaCost("irons_spellbooks:guiding_bolt", 1);
        int healCost = IronsSpellsGameTestSupport.manaCost("irons_spellbooks:heal", 1);
        IronsSpellsGameTestSupport.setMana(freeSpellcaster, boltCost);
        helper.assertValueEqual(CompanionSpells.readiness(freeSpellcaster, SpellcastingIntegration.Role.ATTACK), SpellcastingIntegration.Readiness.READY,
                "a Spellcaster spends its last mana on an attack");
        IronsSpellsGameTestSupport.setMana(reservingCleric, boltCost);
        helper.assertValueEqual(CompanionSpells.readiness(reservingCleric, SpellcastingIntegration.Role.ATTACK), SpellcastingIntegration.Readiness.WAITING,
                "a cleric keeps the price of its cheapest heal in reserve");
        IronsSpellsGameTestSupport.setMana(reservingCleric, boltCost + healCost);
        helper.assertValueEqual(CompanionSpells.readiness(reservingCleric, SpellcastingIntegration.Role.ATTACK), SpellcastingIntegration.Readiness.READY,
                "a cleric attacks again once the reserve is covered");

        Holder<MobEffect> fortify = effectHolder("irons_spellbooks:fortify");
        Holder<MobEffect> hastened = effectHolder("irons_spellbooks:hastened");
        helper.runAfterDelay(120, () -> {
            helper.assertFalse(friend.hasEffect(fortify) || friend.hasEffect(hastened) || cleric.hasEffect(fortify), "a cleric does not buff while nothing threatens the group");
            helper.assertTrue(IronsSpellsGameTestSupport.mana(cleric) >= 399.0D, "and spends no mana on it");
            helper.getLevel().getScoreboard().removePlayerTeam(team);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void theClericBridgeChoosesSpellsByWhoNeedsThem(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 31, 12);
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_choice");
        CompanionEntity cleric = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 3), CombatProfile.CLERIC, true);
        CompanionEntity healthy = placeSpellTestCompanion(helper, team, new BlockPos(8, 2, 3), CombatProfile.MELEE, true);
        CompanionEntity hurt = placeSpellTestCompanion(helper, team, new BlockPos(14, 2, 3), CombatProfile.MELEE, true);
        CompanionEntity distant = placeSpellTestCompanion(helper, team, new BlockPos(30, 2, 3), CombatProfile.MELEE, true);
        hurt.setHealth(5.0F);
        distant.setHealth(5.0F);
        helper.assertTrue(CompanionAccessories.equip(cleric, "spellbook", IronsSpellsGameTestSupport.spellbookWith(1, "irons_spellbooks:blessing_of_life", "irons_spellbooks:fortify")),
                "the spellbook fits the spellbook slot");
        IronsSpellsGameTestSupport.raiseMaxMana(cleric, 400.0D);

        helper.assertFalse(CompanionSpells.canCast(cleric, SpellcastingIntegration.Role.HEAL, null, List.of(cleric, healthy)), "nobody is hurt, so nothing is healed");
        helper.assertTrue(CompanionSpells.canCast(cleric, SpellcastingIntegration.Role.HEAL, null, List.of(hurt, cleric)), "a hurt ally in range is healed");
        helper.assertFalse(CompanionSpells.canCast(cleric, SpellcastingIntegration.Role.HEAL, null, List.of(distant)), "a hurt ally beyond twenty-four blocks is out of reach");
        helper.assertTrue(CompanionSpells.canCast(cleric, SpellcastingIntegration.Role.BUFF, null, List.of(cleric, healthy)), "fortify covers allies within eight blocks");
        helper.assertFalse(CompanionSpells.canCast(cleric, SpellcastingIntegration.Role.BUFF, null, List.of(hurt)), "fortify does not reach an ally eleven blocks away");
        helper.assertValueEqual(CompanionSpells.readiness(cleric, SpellcastingIntegration.Role.ATTACK), SpellcastingIntegration.Readiness.NO_SPELLS,
                "a book without holy attacks gives the cleric nothing to attack with");

        Holder<MobEffect> fortify = effectHolder("irons_spellbooks:fortify");
        for (CompanionEntity member : List.of(cleric, healthy)) {
            member.addEffect(new MobEffectInstance(fortify, 600, 0));
        }
        helper.assertFalse(CompanionSpells.canCast(cleric, SpellcastingIntegration.Role.BUFF, null, List.of(cleric, healthy)), "allies that already have the effect are not buffed again");
        helper.getLevel().getScoreboard().removePlayerTeam(team);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aClericHealsTheNeediestAllyBeforeItselfWhicheverHealIsReady(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 31, 12);
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_neediest");
        CompanionEntity cleric = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 3), CombatProfile.CLERIC, true);
        CompanionEntity ally = placeSpellTestCompanion(helper, team, new BlockPos(9, 2, 3), CombatProfile.MELEE, true);
        ally.setHealth(4.0F);
        cleric.setHealth(11.0F);
        helper.assertTrue(CompanionAccessories.equip(cleric, "spellbook",
                IronsSpellsGameTestSupport.spellbookWith(1, "irons_spellbooks:blessing_of_life", "irons_spellbooks:heal", "irons_spellbooks:healing_circle")),
                "the spellbook fits the spellbook slot");
        IronsSpellsGameTestSupport.raiseMaxMana(cleric, 400.0D);
        for (int trial = 0; trial < 12; trial++) {
            cleric.setYRot(0.0F);
            helper.assertTrue(CompanionSpells.begin(cleric, SpellcastingIntegration.Role.HEAL, null, List.of(ally, cleric)), "a heal begins on trial " + trial);
            helper.assertTrue(Math.abs(Mth.wrapDegrees(cleric.getYRot() + 90.0F)) < 5.0F,
                    "trial " + trial + ": the cleric turned to the ally who is worse off instead of healing itself");
            CompanionSpells.cancel(cleric);
        }
        helper.getLevel().getScoreboard().removePlayerTeam(team);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionRemovedMidCastLeavesNoCastSessionBehind(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 31, 12);
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_removed_mid_cast");
        CompanionEntity cleric = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 3), CombatProfile.CLERIC, true);
        CompanionEntity ally = placeSpellTestCompanion(helper, team, new BlockPos(9, 2, 3), CombatProfile.MELEE, true);
        ally.setHealth(4.0F);
        helper.assertTrue(CompanionAccessories.equip(cleric, "spellbook", IronsSpellsGameTestSupport.spellbookWith(1, "irons_spellbooks:blessing_of_life")),
                "the spellbook fits the spellbook slot");
        IronsSpellsGameTestSupport.raiseMaxMana(cleric, 400.0D);
        helper.assertTrue(CompanionSpells.begin(cleric, SpellcastingIntegration.Role.HEAL, null, List.of(ally, cleric)), "the heal begins");
        helper.assertTrue(CompanionSpells.isCasting(cleric), "a cast is in flight");
        cleric.discard();
        helper.assertFalse(CompanionSpells.isCasting(cleric), "removing the caster drops its cast session, which would otherwise pin the target and its level");
        helper.getLevel().getScoreboard().removePlayerTeam(team);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCastInFlightEndsWhenItsCasterIsNoLongerAlive(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 31, 12);
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_dying_mid_cast");
        CompanionEntity cleric = placeSpellTestCompanion(helper, team, new BlockPos(3, 2, 3), CombatProfile.CLERIC, true);
        CompanionEntity ally = placeSpellTestCompanion(helper, team, new BlockPos(9, 2, 3), CombatProfile.MELEE, true);
        ally.setHealth(4.0F);
        helper.assertTrue(CompanionAccessories.equip(cleric, "spellbook", IronsSpellsGameTestSupport.spellbookWith(1, "irons_spellbooks:blessing_of_life")),
                "the spellbook fits the spellbook slot");
        IronsSpellsGameTestSupport.raiseMaxMana(cleric, 400.0D);
        helper.assertTrue(CompanionSpells.begin(cleric, SpellcastingIntegration.Role.HEAL, null, List.of(ally, cleric)), "the heal begins");
        cleric.setHealth(0.0F);
        CompanionSpells.tick(cleric);
        cleric.setHealth(cleric.getMaxHealth());
        helper.assertFalse(CompanionSpells.isCasting(cleric), "a caster that is no longer alive stops casting instead of finishing the spell");
        helper.getLevel().getScoreboard().removePlayerTeam(team);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 420)
    public static void everySpellInTheClericTableCastsAndDoesItsJob(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 30, 30);
        PlayerTeam team = freshTeam(helper, "dropzone_cleric_table");
        List<String> spellIds = new ArrayList<>(SpellRoles.table(CombatProfile.CLERIC).keySet());
        List<CompanionEntity> casters = new ArrayList<>();
        List<CompanionEntity> allies = new ArrayList<>();
        for (int i = 0; i < spellIds.size(); i++) {
            BlockPos slot = relativeCasterSlot(i);
            CompanionEntity caster = placeSpellTestCompanion(helper, team, slot, CombatProfile.CLERIC, true);
            caster.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0D);
            caster.setHealth(400.0F);
            helper.assertTrue(CompanionAccessories.equip(caster, "spellbook", IronsSpellsGameTestSupport.spellbookWith(1, spellIds.get(i))),
                    "the spellbook of " + spellIds.get(i) + " fits the spellbook slot");
            IronsSpellsGameTestSupport.setMana(caster, (float) IronsSpellsGameTestSupport.maxMana(caster));
            casters.add(caster);
            allies.add(placeSpellTestCompanion(helper, team, slot.offset(3, 0, 0), CombatProfile.MELEE, true));
        }
        Holder<MobEffect> fortify = effectHolder("irons_spellbooks:fortify");
        Holder<MobEffect> hastened = effectHolder("irons_spellbooks:hastened");
        boolean[] spentMana = new boolean[casters.size()];
        helper.runAfterDelay(4, () -> {
            for (int i = 0; i < casters.size(); i++) {
                CompanionEntity caster = casters.get(i);
                CompanionEntity ally = allies.get(i);
                SpellRoles.Entry entry = SpellRoles.forSpell(spellIds.get(i), CombatProfile.CLERIC);
                Mob husk = spawnStillHusk(helper, relativeCasterSlot(i).offset(0, 0, 6));
                boolean began;
                switch (entry.role()) {
                    case ATTACK -> {
                        caster.setTarget(husk);
                        began = CompanionSpells.begin(caster, SpellcastingIntegration.Role.ATTACK, husk, List.of(caster));
                    }
                    case HEAL -> {
                        boolean healsSelf = entry.aim() == SpellRoles.Aim.SELF;
                        (healsSelf ? caster : ally).setHealth(healsSelf ? 2.0F : 4.0F);
                        began = CompanionSpells.begin(caster, SpellcastingIntegration.Role.HEAL, null, List.of(healsSelf ? caster : ally, caster));
                    }
                    case BUFF -> began = CompanionSpells.begin(caster, SpellcastingIntegration.Role.BUFF, husk, List.of(ally, caster));
                    default -> began = false;
                }
                helper.assertTrue(began, spellIds.get(i) + " begins when its caster is ready and its subject is in range");
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < casters.size(); i++) {
                if (IronsSpellsGameTestSupport.mana(casters.get(i)) < IronsSpellsGameTestSupport.maxMana(casters.get(i)) - 1.0D) {
                    spentMana[i] = true;
                }
            }
            helper.assertTrue(CompanionSpells.isPresent(), "a spell of the Cleric table disabled the integration");
            for (int i = 0; i < casters.size(); i++) {
                String spellId = spellIds.get(i);
                CompanionEntity caster = casters.get(i);
                CompanionEntity ally = allies.get(i);
                helper.assertTrue(spentMana[i], spellId + " has not cost mana yet");
                helper.assertFalse(CompanionSpells.isCasting(caster), spellId + " is still casting");
                switch (spellId) {
                    case "irons_spellbooks:blessing_of_life" -> helper.assertTrue(ally.getHealth() > 6.0F, "Blessing of Life healed the ally, which has " + ally.getHealth());
                    case "irons_spellbooks:healing_circle" -> helper.assertTrue(ally.getHealth() > 6.0F, "Healing Circle healed the ally standing in it, which has " + ally.getHealth());
                    case "irons_spellbooks:heal" -> helper.assertTrue(caster.getHealth() > 5.0F, "Heal restored the cleric, which has " + caster.getHealth());
                    case "irons_spellbooks:greater_heal" -> helper.assertTrue(caster.getHealth() >= 399.0F, "Greater Heal restored the cleric fully, which has " + caster.getHealth());
                    case "irons_spellbooks:fortify" -> helper.assertTrue(ally.hasEffect(fortify) && caster.hasEffect(fortify), "Fortify reached the ally and the cleric");
                    case "irons_spellbooks:haste" -> helper.assertTrue(ally.hasEffect(hastened), "Haste reached the ally");
                    default -> { }
                }
            }
            helper.getLevel().getScoreboard().removePlayerTeam(team);
        });
    }

    @GameTest(template = "empty")
    public static void theSpellListShowsWhatEachClassCarriesAndIgnores(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        CompanionEntity companion = createCompanion(helper);
        BlockPos spot = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", IronsSpellsGameTestSupport.spellbookWith(2, "irons_spellbooks:heal", "irons_spellbooks:firebolt", "irons_spellbooks:fortify")),
                "the spellbook fits the spellbook slot");

        SpellcastingIntegration.SpellListing cleric = CompanionSpells.listing(companion, CombatProfile.CLERIC);
        helper.assertValueEqual(spellLevel(cleric, "irons_spellbooks:heal"), 2, "the cleric carries Heal at level two");
        helper.assertValueEqual(spellLevel(cleric, "irons_spellbooks:fortify"), 2, "the cleric carries Fortify at level two");
        helper.assertValueEqual(spellLevel(cleric, "irons_spellbooks:wisp"), 0, "a spell the class can cast and the companion lacks is listed with level zero");
        helper.assertValueEqual(cleric.usable().size(), 9, "the Cleric list has nine spells");
        helper.assertValueEqual(cleric.ignored(), List.of("irons_spellbooks:firebolt"), "Firebolt is in the book but never cast by a cleric");

        SpellcastingIntegration.SpellListing spellcaster = CompanionSpells.listing(companion, CombatProfile.SPELLCASTER);
        helper.assertValueEqual(spellLevel(spellcaster, "irons_spellbooks:firebolt"), 2, "the Spellcaster carries Firebolt at level two");
        helper.assertValueEqual(spellcaster.ignored(), List.of("irons_spellbooks:fortify"), "Fortify is in the book but never cast by a Spellcaster");

        List<SpellcastingIntegration.SpellEntry> clericClass = CompanionSpells.classSpells(CombatProfile.CLERIC);
        helper.assertValueEqual(clericClass.size(), 9, "the class list for tooltips has nine spells");
        helper.assertTrue(clericClass.stream().allMatch(entry -> entry.level() == 0), "the class list does not depend on any companion");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theDocumentedClericBookGivesAClericEverythingItCanUseWithoutIgnoredSpells(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        ItemStack book = IronsSpellsGameTestSupport.parseItem(helper.getLevel().registryAccess(), IronsSpellsGameTestSupport.DOCUMENTED_CLERIC_GIVE_ARGUMENT);
        helper.assertValueEqual(IronsSpellsGameTestSupport.spellIdsIn(book),
                List.of("irons_spellbooks:blessing_of_life", "irons_spellbooks:heal", "irons_spellbooks:healing_circle", "irons_spellbooks:fortify",
                        "irons_spellbooks:haste", "irons_spellbooks:guiding_bolt", "irons_spellbooks:wisp"),
                "the book from the documented Cleric give command holds its seven spells");
        CompanionEntity companion = createCompanion(helper);
        companion.setProfile(CombatProfile.CLERIC);
        helper.getLevel().addFreshEntity(companion);
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", book), "a companion accepts the book from the documented Cleric give command");
        SpellcastingIntegration.SpellListing listing = CompanionSpells.listing(companion, CombatProfile.CLERIC);
        helper.assertTrue(listing.ignored().isEmpty(), "a Cleric ignores nothing in its own book, but ignores " + listing.ignored());
        helper.assertValueEqual(listing.usable().stream().filter(entry -> entry.level() > 0).count(), 7L, "seven of the nine Cleric spells are in the book");
        helper.assertValueEqual(listing.usable().stream().filter(entry -> entry.level() == 0).map(SpellcastingIntegration.SpellEntry::spellId).toList(),
                List.of("irons_spellbooks:greater_heal", "irons_spellbooks:sunbeam"), "the two spells the book leaves out show as not carried");
        helper.succeed();
    }

    private static int spellLevel(SpellcastingIntegration.SpellListing listing, String spellId) {
        return listing.usable().stream().filter(entry -> entry.spellId().equals(spellId)).mapToInt(SpellcastingIntegration.SpellEntry::level).findFirst().orElse(-1);
    }

    private static List<String> spellIdsWithRole(Map<String, SpellRoles.Entry> table, SpellcastingIntegration.Role role) {
        return table.entrySet().stream().filter(entry -> entry.getValue().role() == role).map(Map.Entry::getKey).toList();
    }

    private static Holder<MobEffect> effectHolder(String effectId) {
        return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(effectId)).orElseThrow();
    }

    private static PlayerTeam freshTeam(GameTestHelper helper, String name) {
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(name);
        if (team == null) {
            team = scoreboard.addPlayerTeam(name);
        }
        for (String member : List.copyOf(team.getPlayers())) {
            scoreboard.removePlayerFromTeam(member, team);
        }
        return team;
    }

    private static CompanionEntity placeSpellTestCompanion(GameTestHelper helper, PlayerTeam team, BlockPos relative, CombatProfile profile, boolean noAi) {
        CompanionEntity companion = createCompanion(helper);
        companion.setProfile(profile);
        BlockPos spot = helper.absolutePos(relative);
        companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.setNoAi(noAi);
        helper.getLevel().getScoreboard().addPlayerToTeam(companion.getScoreboardName(), team);
        return companion;
    }

    @GameTest(template = "empty")
    public static void ironsSpellbooksGivesCompanionsASpellbookSlotAndTheManaAttribute(GameTestHelper helper) {
        boolean loaded = ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS);
        helper.assertValueEqual(CompanionSpells.isPresent(), loaded, "the spellcasting seam is installed exactly when Iron's Spells 'n Spellbooks is loaded");
        if (!loaded) {
            helper.succeed();
            return;
        }
        CompanionEntity companion = createCompanion(helper);
        BlockPos spot = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        List<String> ids = CompanionAccessories.slotGroups(companion).stream().map(AccessorySlotGroup::id).toList();
        helper.assertTrue(ids.contains("spellbook"), "the datapack gives a companion the spellbook slot, but it has " + ids);
        helper.assertValueEqual(IronsSpellsGameTestSupport.maxMana(companion), 100.0D, "a companion has the default mana pool");
        helper.assertFalse(CompanionAccessories.equip(companion, "spellbook", new ItemStack(Items.DIRT)), "an item that is no spellbook fits no spellbook slot");
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", IronsSpellsGameTestSupport.spellbookWith(1, "irons_spellbooks:firebolt")),
                "a spellbook fits the spellbook slot");
        helper.assertValueEqual(CompanionAccessories.wornIn(companion, "spellbook").size(), 1, "the worn spellbook is listed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theDocumentedGiveCommandBuildsASpellbookWithItsSpells(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        ItemStack book = IronsSpellsGameTestSupport.parseItem(helper.getLevel().registryAccess(), IronsSpellsGameTestSupport.DOCUMENTED_GIVE_ARGUMENT);
        helper.assertValueEqual(IronsSpellsGameTestSupport.spellIdsIn(book),
                List.of("irons_spellbooks:firebolt", "irons_spellbooks:magic_missile", "irons_spellbooks:icicle", "irons_spellbooks:heal"),
                "the book from the documented give command holds its four spells");
        CompanionEntity companion = createCompanion(helper);
        helper.getLevel().addFreshEntity(companion);
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", book), "a companion accepts the book from the documented give command");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void aCompanionWithAFireboltSpellbookCastsAtItsTargetAndPaysMana(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 14, 14);
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", IronsSpellsGameTestSupport.spellbookWith(3, "irons_spellbooks:firebolt")),
                "the spellbook fits the spellbook slot");
        Mob target = spawnStillHusk(helper, new BlockPos(3, 2, 12));
        companion.setTarget(target);
        IronsSpellsGameTestSupport.ManaWatch manaWatch = new IronsSpellsGameTestSupport.ManaWatch(companion);
        helper.succeedWhen(() -> {
            manaWatch.sample();
            helper.assertTrue(CompanionSpells.isPresent(), "the integration disabled itself during real casts");
            helper.assertTrue(manaWatch.spent(), "the companion has not spent mana on a spell yet");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void aStaffInTheMainHandCastsItsImbuedSpell(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 14, 14);
        CompanionEntity companion = createCompanion(helper);
        companion.setTame(true, false);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.setItemSlot(EquipmentSlot.MAINHAND, IronsSpellsGameTestSupport.staffWith(2, "irons_spellbooks:magic_missile"));
        helper.assertTrue(CompanionAccessories.wornIn(companion, "spellbook").isEmpty(), "the companion wears no spellbook");
        Mob target = spawnStillHusk(helper, new BlockPos(3, 2, 12));
        companion.setTarget(target);
        IronsSpellsGameTestSupport.ManaWatch manaWatch = new IronsSpellsGameTestSupport.ManaWatch(companion);
        helper.succeedWhen(() -> {
            manaWatch.sample();
            helper.assertTrue(CompanionSpells.isPresent(), "the integration disabled itself during real casts");
            helper.assertTrue(manaWatch.spent(), "the staff has not cost mana yet");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHurtCompanionHealsItselfWithAHealingSpellFromItsSpellbook(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 8, 8);
        CompanionEntity companion = createCompanion(helper);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", IronsSpellsGameTestSupport.spellbookWith(2, "irons_spellbooks:heal")),
                "the spellbook fits the spellbook slot");
        companion.setHealth(4.0F);
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(companion.getHealth() > 8.0F, "the heal spell restored health, but the companion has " + companion.getHealth());
            helper.assertTrue(IronsSpellsGameTestSupport.mana(companion) < IronsSpellsGameTestSupport.maxMana(companion), "the heal cost mana");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 320)
    public static void everySpellInTheRoleTableCastsWithoutDisablingTheIntegration(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 30, 30);
        List<String> attackSpells = IronsSpellsGameTestSupport.spellIdsWithRole(SpellcastingIntegration.Role.ATTACK);
        List<String> healSpells = IronsSpellsGameTestSupport.spellIdsWithRole(SpellcastingIntegration.Role.HEAL);
        helper.assertFalse(attackSpells.isEmpty() || healSpells.isEmpty(), "the role table has both attack and heal spells");
        List<String> spellIds = new ArrayList<>(attackSpells);
        spellIds.addAll(healSpells);
        List<CompanionEntity> casters = new ArrayList<>();
        for (int i = 0; i < spellIds.size(); i++) {
            casters.add(spawnStillCaster(helper, i, spellIds.get(i)));
        }
        boolean[] spentMana = new boolean[casters.size()];
        helper.runAfterDelay(4, () -> {
            for (int i = 0; i < casters.size(); i++) {
                CompanionEntity caster = casters.get(i);
                boolean attack = attackSpells.contains(spellIds.get(i));
                Mob target = null;
                if (attack) {
                    target = spawnStillHusk(helper, relativeCasterSlot(i).offset(0, 0, 6));
                    caster.setTarget(target);
                } else {
                    caster.setHealth(2.0F);
                }
                helper.assertTrue(CompanionSpells.begin(caster, attack ? SpellcastingIntegration.Role.ATTACK : SpellcastingIntegration.Role.HEAL, target),
                        spellIds.get(i) + " begins when its caster is ready and the target is in range");
            }
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < casters.size(); i++) {
                CompanionEntity caster = casters.get(i);
                if (IronsSpellsGameTestSupport.mana(caster) < IronsSpellsGameTestSupport.maxMana(caster) - 1.0D) {
                    spentMana[i] = true;
                }
            }
            helper.assertTrue(CompanionSpells.isPresent(), "a spell of the role table disabled the integration");
            for (int i = 0; i < casters.size(); i++) {
                helper.assertTrue(spentMana[i], spellIds.get(i) + " has not cost mana yet");
                helper.assertFalse(CompanionSpells.isCasting(casters.get(i)), spellIds.get(i) + " is still casting");
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void spellManaRegeneratesAndASavedCastingStateIsClearedWhenACompanionLoads(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 8, 8);
        CompanionEntity companion = createCompanion(helper);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        IronsSpellsGameTestSupport.setMana(companion, 0.0F);
        IronsSpellsGameTestSupport.markSavedAsCasting(companion, "irons_spellbooks:firebolt");
        helper.assertTrue(IronsSpellsGameTestSupport.isMarkedAsCasting(companion), "the saved casting state is in place");

        CompanionEntity reloaded = loadCopy(helper, companion);
        helper.assertTrue(IronsSpellsGameTestSupport.isMarkedAsCasting(reloaded), "the stale casting state survives saving and loading");
        reloaded.setUUID(UUID.randomUUID());
        reloaded.setPos(post.getX() + 2.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(reloaded);
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(IronsSpellsGameTestSupport.mana(companion) >= 8.0F, "mana regenerates, but the companion has " + IronsSpellsGameTestSupport.mana(companion));
            helper.assertFalse(IronsSpellsGameTestSupport.isMarkedAsCasting(companion), "a casting state without a cast of this session is cleared");
            helper.assertFalse(IronsSpellsGameTestSupport.isMarkedAsCasting(reloaded), "a reloaded companion is not stuck in a stale cast");
            helper.succeed();
        });
    }

    private static CompanionEntity spawnStillCaster(GameTestHelper helper, int slot, String spellId) {
        CompanionEntity caster = createCompanion(helper);
        caster.setTame(true, false);
        BlockPos spot = helper.absolutePos(relativeCasterSlot(slot));
        caster.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(caster);
        caster.setOnGround(true);
        caster.setNoAi(true);
        caster.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0D);
        caster.setHealth(400.0F);
        helper.assertTrue(CompanionAccessories.equip(caster, "spellbook", IronsSpellsGameTestSupport.spellbookWith(1, spellId)),
                "the spellbook of " + spellId + " fits the spellbook slot");
        IronsSpellsGameTestSupport.setMana(caster, (float) IronsSpellsGameTestSupport.maxMana(caster));
        return caster;
    }

    private static BlockPos relativeCasterSlot(int slot) {
        return new BlockPos(2 + (slot % 4) * 7, 2, 2 + (slot / 4) * 7);
    }

    private static final class AccessoryStandIn implements AccessoryIntegration {
        private final Map<String, ItemStackHandler> handlers = new LinkedHashMap<>();
        private final Map<String, boolean[]> renders = new HashMap<>();

        AccessoryStandIn withGroup(String id, int size, Item accepted) {
            this.handlers.put(id, new ItemStackHandler(size) {
                @Override
                public boolean isItemValid(int slot, ItemStack stack) {
                    return stack.is(accepted);
                }
            });
            boolean[] visible = new boolean[size];
            for (int index = 0; index < size; index++) {
                visible[index] = true;
            }
            this.renders.put(id, visible);
            return this;
        }

        ItemStackHandler handler(String id) {
            return this.handlers.get(id);
        }

        @Override
        public List<AccessorySlotGroup> slotGroups(LivingEntity wearer) {
            List<AccessorySlotGroup> groups = new ArrayList<>();
            this.handlers.forEach((id, handler) -> groups.add(new AccessorySlotGroup(
                    id, Component.literal(id), () -> handler, null, true, index -> this.renders.get(id)[index])));
            return groups;
        }

        @Override
        public List<ItemStack> wornIn(LivingEntity wearer, String slotId) {
            ItemStackHandler handler = this.handlers.get(slotId);
            List<ItemStack> worn = new ArrayList<>();
            if (handler != null) {
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    if (!handler.getStackInSlot(slot).isEmpty()) {
                        worn.add(handler.getStackInSlot(slot));
                    }
                }
            }
            return worn;
        }

        @Override
        public boolean equip(LivingEntity wearer, String slotId, ItemStack stack) {
            ItemStackHandler handler = this.handlers.get(slotId);
            if (handler == null) {
                return false;
            }
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                if (handler.getStackInSlot(slot).isEmpty() && handler.isItemValid(slot, stack)) {
                    handler.setStackInSlot(slot, stack.copy());
                    return true;
                }
            }
            return false;
        }

        @Override
        public void setRenderVisible(LivingEntity wearer, String slotId, int index, boolean visible) {
            this.renders.get(slotId)[index] = visible;
        }
    }

    private static int countInInventory(Inventory inventory, Item item) {
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(item)) {
                total += inventory.getItem(slot).getCount();
            }
        }
        return total;
    }

    private static CompanionEntity spawnLowHealthCompanionWithBread(GameTestHelper helper, BlockPos standingPos, boolean hovering) {
        CompanionEntity companion = createCompanion(helper);
        companion.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        companion.getInventory().setItem(0, new ItemStack(Items.BREAD, 3));
        companion.setNoGravity(hovering);
        companion.setPos(standingPos.getX() + 0.5, standingPos.getY() + (hovering ? 2.0 : 0.0), standingPos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(!hovering);
        companion.setHealth(companion.getMaxHealth() * 0.3F);
        return companion;
    }

    private static List<Mob> spawnIdleZombiesBeside(GameTestHelper helper, BlockPos standingPos, int count) {
        List<Mob> zombies = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(zombie != null, "zombie entity creation failed");
            zombie.setNoAi(true);
            BlockPos zombiePos = standingPos.offset(-2, 0, i - 1);
            zombie.setPos(zombiePos.getX() + 0.5, zombiePos.getY(), zombiePos.getZ() + 0.5);
            helper.getLevel().addFreshEntity(zombie);
            zombies.add(zombie);
        }
        return zombies;
    }

    private static CompanionEmergencyRetreatGoal emergencyRetreatGoalOf(GameTestHelper helper, CompanionEntity companion) {
        CompanionEmergencyRetreatGoal retreat = companion.goalSelector.getAvailableGoals().stream()
                .map(WrappedGoal::getGoal)
                .filter(goal -> goal instanceof CompanionEmergencyRetreatGoal)
                .map(goal -> (CompanionEmergencyRetreatGoal) goal)
                .findFirst()
                .orElse(null);
        helper.assertTrue(retreat != null, "test setup: the companion registers no emergency retreat goal");
        return retreat;
    }

    private static long assistAllyScans(CompanionEntity companion) {
        return companion.targetSelector.getAvailableGoals().stream()
                .map(WrappedGoal::getGoal)
                .filter(goal -> goal instanceof CompanionAssistAllyGoal)
                .mapToLong(goal -> ((CompanionAssistAllyGoal) goal).scanInvocations())
                .sum();
    }

    @GameTest(template = "empty", timeoutTicks = 1700)
    public static void sleepersWakeForAMonsterInViewStayUpWhileItIsThereAndGoBackToBedOnceItIsGone(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        helper.getLevel().setDayTime(14000L);
        buildTestBedroom(helper, 0, true);
        List<CompanionEntity> sleepers = List.of(placeBedroomCompanion(helper, 0, 2), placeBedroomCompanion(helper, 0, 3));
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        BlockPos watchSpot = helper.absolutePos(new BlockPos(14, 2, 2));
        zombie.setPos(watchSpot.getX() + 0.5, watchSpot.getY(), watchSpot.getZ() + 0.5);

        boolean[] sleptWhileWatched = {false};
        boolean[] wokeAfterSettling = {false};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (tick >= 520 && tick < 900 && sleepers.stream().anyMatch(CompanionEntity::isSleeping)) {
                sleptWhileWatched[0] = true;
            }
            if (tick >= 1500 && sleepers.stream().anyMatch(sleeper -> !sleeper.isSleeping())) {
                wokeAfterSettling[0] = true;
            }
        });
        helper.runAfterDelay(440, () -> sleepers.forEach(sleeper ->
                helper.assertTrue(sleeper.isSleeping(), "both companions are in bed before the monster shows up")));
        helper.runAfterDelay(450, () -> helper.getLevel().addFreshEntity(zombie));
        helper.runAfterDelay(520, () -> sleepers.forEach(sleeper ->
                helper.assertFalse(sleeper.isSleeping(), "a monster that can see the beds wakes the sleepers")));
        helper.runAfterDelay(900, () -> {
            helper.assertFalse(sleptWhileWatched[0], "a companion lay down again while the monster could still see its bed");
            zombie.discard();
        });
        helper.runAfterDelay(1500, () -> sleepers.forEach(sleeper ->
                helper.assertTrue(sleeper.isSleeping(), "both companions are back in bed once the monster is gone")));
        helper.runAfterDelay(1600, () -> {
            helper.assertFalse(wokeAfterSettling[0], "a companion got out of bed again with nothing in view");
            helper.succeed();
        });
    }

    private static CompanionEntity bedroomSleeper(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        helper.getLevel().setDayTime(14000L);
        buildTestBedroom(helper, 0, false);
        return placeBedroomCompanion(helper, 0, 2);
    }

    private static void assertAwakeAndUpright(GameTestHelper helper, CompanionEntity companion, String moment) {
        helper.assertFalse(companion.isSleeping(), moment + ": the companion is still marked asleep");
        helper.assertTrue(companion.getPose() == Pose.STANDING, moment + ": the companion's pose is " + companion.getPose());
    }

    private static void assertSleepStateIsCoherent(GameTestHelper helper, CompanionEntity companion, String moment) {
        helper.assertTrue(companion.isSleeping() == (companion.getPose() == Pose.SLEEPING),
                moment + ": isSleeping=" + companion.isSleeping() + " but the pose is " + companion.getPose());
        BlockPos bed = companion.getSleepingPos().orElse(null);
        if (bed != null) {
            helper.assertTrue(Math.abs(companion.getX() - (bed.getX() + 0.5D)) <= 1.0D
                            && Math.abs(companion.getZ() - (bed.getZ() + 0.5D)) <= 1.0D
                            && Math.abs(companion.getY() - (bed.getY() + 0.6875D)) <= 1.0D,
                    moment + ": the companion lies at " + companion.position() + " but its bed is at " + bed);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSleeperGetsUpWhenItsModeLeavesHome(GameTestHelper helper) {
        CompanionEntity sleeper = bedroomSleeper(helper);
        long[] changedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (changedAt[0] < 0L) {
                if (sleeper.isSleeping()) {
                    changedAt[0] = tick;
                    sleeper.setMode(CompanionMode.FOLLOW);
                } else {
                    helper.assertTrue(tick < 300L, "test setup: the companion never went to bed");
                }
                return;
            }
            if (tick >= changedAt[0] + 5L) {
                assertSleepStateIsCoherent(helper, sleeper, "after the mode left Home");
            }
            if (tick == changedAt[0] + 20L) {
                assertAwakeAndUpright(helper, sleeper, "20 ticks after the mode left Home");
            }
            if (tick == changedAt[0] + 120L) {
                assertAwakeAndUpright(helper, sleeper, "120 ticks after the mode left Home");
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSleeperSummonedAwayStandsAtItsDestinationNotBackAtTheBed(GameTestHelper helper) {
        CompanionEntity sleeper = bedroomSleeper(helper);
        BlockPos destination = helper.absolutePos(new BlockPos(24, 2, 24));
        long[] changedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (changedAt[0] < 0L) {
                if (sleeper.isSleeping()) {
                    changedAt[0] = tick;
                    helper.assertTrue(CompanionDimensionTravel.travelTo(sleeper, helper.getLevel(), destination) == sleeper,
                            "test setup: the summon finds a safe spot");
                    sleeper.setMode(CompanionMode.FOLLOW);
                } else {
                    helper.assertTrue(tick < 300L, "test setup: the companion never went to bed");
                }
                return;
            }
            if (tick >= changedAt[0] + 5L) {
                assertSleepStateIsCoherent(helper, sleeper, "after the summon");
            }
            if (tick == changedAt[0] + 40L) {
                assertAwakeAndUpright(helper, sleeper, "40 ticks after the summon");
                helper.assertTrue(sleeper.distanceToSqr(Vec3.atBottomCenterOf(destination)) < 16.0D,
                        "the summoned companion should stand with the summoner, but is at " + sleeper.position());
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSleeperSummonedTheMomentItLoadsStandsAtItsDestination(GameTestHelper helper) {
        CompanionEntity original = bedroomSleeper(helper);
        BlockPos destination = helper.absolutePos(new BlockPos(24, 2, 24));
        CompanionEntity[] subject = {original};
        long[] changedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (changedAt[0] < 0L) {
                if (original.isSleeping()) {
                    changedAt[0] = tick;
                    CompanionEntity reloaded = loadCopy(helper, original);
                    original.discard();
                    helper.getLevel().addFreshEntity(reloaded);
                    subject[0] = reloaded;
                    helper.assertTrue(reloaded.isSleeping() && reloaded.getPose() == Pose.SLEEPING, "test setup: the reloaded companion is still asleep");
                    helper.assertTrue(CompanionDimensionTravel.travelTo(reloaded, helper.getLevel(), destination) == reloaded,
                            "test setup: the summon finds a safe spot");
                    reloaded.setMode(CompanionMode.FOLLOW);
                } else {
                    helper.assertTrue(tick < 300L, "test setup: the companion never went to bed");
                }
                return;
            }
            if (tick >= changedAt[0] + 5L) {
                assertSleepStateIsCoherent(helper, subject[0], "after the summon of a freshly loaded sleeper");
            }
            if (tick == changedAt[0] + 40L) {
                assertAwakeAndUpright(helper, subject[0], "40 ticks after the summon of a freshly loaded sleeper");
                helper.assertTrue(subject[0].distanceToSqr(Vec3.atBottomCenterOf(destination)) < 16.0D,
                        "the summoned companion should stand with the summoner, but is at " + subject[0].position());
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aSleeperSentHomeWhileAsleepWakesThereAndWalksBackToBed(GameTestHelper helper) {
        CompanionEntity sleeper = bedroomSleeper(helper);
        BlockPos home = helper.absolutePos(new BlockPos(3, 2, 3));
        long[] changedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (changedAt[0] < 0L) {
                if (sleeper.isSleeping()) {
                    changedAt[0] = tick;
                    helper.assertTrue(CompanionDimensionTravel.travelTo(sleeper, helper.getLevel(), home) == sleeper,
                            "test setup: the trip home finds a safe spot");
                    sleeper.setMode(CompanionMode.HOME);
                } else {
                    helper.assertTrue(tick < 300L, "test setup: the companion never went to bed");
                }
                return;
            }
            long since = tick - changedAt[0];
            assertSleepStateIsCoherent(helper, sleeper, "after being sent home");
            if (since == 5L) {
                assertAwakeAndUpright(helper, sleeper, "5 ticks after being sent home");
                helper.assertTrue(sleeper.distanceToSqr(Vec3.atBottomCenterOf(home)) < 4.0D,
                        "she should wake where she was sent, but is at " + sleeper.position());
            }
            if (since == 400L) {
                helper.assertTrue(sleeper.isSleeping(), "at night a companion sent home should walk back to bed");
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSleeperMovedAwayFromItsBedWakesWhereItLies(GameTestHelper helper) {
        CompanionEntity sleeper = bedroomSleeper(helper);
        BlockPos moved = helper.absolutePos(new BlockPos(3, 2, 3));
        long[] changedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (changedAt[0] < 0L) {
                if (sleeper.isSleeping()) {
                    changedAt[0] = tick;
                    sleeper.setPos(moved.getX() + 0.5D, moved.getY(), moved.getZ() + 0.5D);
                } else {
                    helper.assertTrue(tick < 300L, "test setup: the companion never went to bed");
                }
                return;
            }
            if (tick == changedAt[0] + 3L) {
                assertAwakeAndUpright(helper, sleeper, "3 ticks after being moved off its bed");
                helper.assertTrue(sleeper.distanceToSqr(Vec3.atBottomCenterOf(moved)) < 4.0D,
                        "a companion moved off its bed should wake where it lies, but is at " + sleeper.position());
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLyingPoseWithNoBedBehindItIsDropped(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 8, 8);
        CompanionEntity companion = createCompanion(helper);
        BlockPos spot = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(companion);
        companion.setPose(Pose.SLEEPING);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(companion.getPose() == Pose.STANDING, "a lying pose with no sleeping position must be dropped, but the pose is " + companion.getPose());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSleeperLoadedOutOfHomeModeGetsUp(GameTestHelper helper) {
        CompanionEntity original = bedroomSleeper(helper);
        CompanionEntity[] subject = {original};
        long[] changedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (changedAt[0] < 0L) {
                if (original.isSleeping()) {
                    changedAt[0] = tick;
                    CompanionEntity reloaded = loadCopy(helper, original);
                    original.discard();
                    reloaded.setMode(CompanionMode.WANDER);
                    helper.getLevel().addFreshEntity(reloaded);
                    subject[0] = reloaded;
                } else {
                    helper.assertTrue(tick < 300L, "test setup: the companion never went to bed");
                }
                return;
            }
            if (tick >= changedAt[0] + 5L) {
                assertSleepStateIsCoherent(helper, subject[0], "after loading out of Home mode");
            }
            if (tick == changedAt[0] + 40L) {
                assertAwakeAndUpright(helper, subject[0], "40 ticks after loading out of Home mode");
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "sleepLoadedAfterDawn")
    public static void aSleeperLoadedAfterDawnGetsUp(GameTestHelper helper) {
        CompanionEntity original = bedroomSleeper(helper);
        CompanionEntity[] subject = {original};
        long[] changedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (changedAt[0] < 0L) {
                if (original.isSleeping()) {
                    changedAt[0] = tick;
                    CompanionEntity reloaded = loadCopy(helper, original);
                    original.discard();
                    helper.getLevel().setDayTime(1000L);
                    helper.getLevel().addFreshEntity(reloaded);
                    subject[0] = reloaded;
                } else {
                    helper.assertTrue(tick < 300L, "test setup: the companion never went to bed");
                }
                return;
            }
            if (tick >= changedAt[0] + 5L) {
                assertSleepStateIsCoherent(helper, subject[0], "after loading in daylight");
            }
            if (tick == changedAt[0] + 40L) {
                assertAwakeAndUpright(helper, subject[0], "40 ticks after loading in daylight");
                helper.getLevel().setDayTime(14000L);
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "sleepDawn")
    public static void aSleeperGetsUpAtDawnAndStaysUp(GameTestHelper helper) {
        CompanionEntity sleeper = bedroomSleeper(helper);
        long[] changedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (changedAt[0] < 0L) {
                if (sleeper.isSleeping()) {
                    changedAt[0] = tick;
                    helper.getLevel().setDayTime(1000L);
                } else {
                    helper.assertTrue(tick < 300L, "test setup: the companion never went to bed");
                }
                return;
            }
            if (tick >= changedAt[0] + 5L) {
                assertSleepStateIsCoherent(helper, sleeper, "after dawn");
            }
            if (tick == changedAt[0] + 20L) {
                assertAwakeAndUpright(helper, sleeper, "20 ticks after dawn");
            }
            if (tick == changedAt[0] + 120L) {
                assertAwakeAndUpright(helper, sleeper, "120 ticks after dawn");
                helper.getLevel().setDayTime(14000L);
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSleeperWhoseBedIsBrokenIsNotLeftLying(GameTestHelper helper) {
        CompanionEntity sleeper = bedroomSleeper(helper);
        long[] changedAt = {-1L};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (changedAt[0] < 0L) {
                if (sleeper.isSleeping()) {
                    changedAt[0] = tick;
                    BlockPos head = sleeper.getSleepingPos().orElseThrow();
                    helper.getLevel().setBlock(head, Blocks.AIR.defaultBlockState(), 3);
                    helper.getLevel().setBlock(head.west(), Blocks.AIR.defaultBlockState(), 3);
                } else {
                    helper.assertTrue(tick < 300L, "test setup: the companion never went to bed");
                }
                return;
            }
            if (tick >= changedAt[0] + 5L) {
                assertSleepStateIsCoherent(helper, sleeper, "after its bed was broken");
            }
            if (tick == changedAt[0] + 100L) {
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 1700)
    public static void aMonsterThatKeepsComingAndGoingDoesNotMakeASleeperFlicker(GameTestHelper helper) {
        layStoneFloor(helper, 0, 0, 31, 31);
        helper.getLevel().setDayTime(14000L);
        buildTestBedroom(helper, 0, true);
        CompanionEntity sleeper = placeBedroomCompanion(helper, 0, 2);
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        BlockPos watchSpot = helper.absolutePos(new BlockPos(14, 2, 2));
        BlockPos awaySpot = helper.absolutePos(new BlockPos(14, 2, 28));
        zombie.setPos(awaySpot.getX() + 0.5, awaySpot.getY(), awaySpot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);

        int[] lieDowns = {0};
        int[] wakes = {0};
        boolean[] wasSleeping = {false};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            boolean visible = tick >= 450L && (tick - 450L) % 120L < 40L;
            BlockPos spot = visible ? watchSpot : awaySpot;
            zombie.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            boolean sleeping = sleeper.isSleeping();
            if (sleeping && !wasSleeping[0]) {
                lieDowns[0]++;
            }
            if (!sleeping && wasSleeping[0]) {
                wakes[0]++;
            }
            wasSleeping[0] = sleeping;
            if (tick == 1650L) {
                zombie.discard();
                helper.assertTrue(lieDowns[0] >= 1, "the companion never went to bed even though the monster was away for most of the night");
                helper.assertTrue(lieDowns[0] <= 6, "a monster that keeps showing up and leaving made the companion lie down " + lieDowns[0]
                        + " times and get up " + wakes[0] + " times in 1650 ticks");
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty")
    public static void eachRepeatedGiveUpOfTheBedWaitsTwiceAsLongUpToTheCap(GameTestHelper helper) {
        long[] expected = {100L, 200L, 400L, 800L, 1600L, 1600L, 1600L};
        for (int streak = 1; streak <= expected.length; streak++) {
            helper.assertValueEqual(CompanionBedSleepGoal.giveUpCooldownTicks(streak), expected[streak - 1], "cooldown after give-up number " + streak);
        }
        helper.assertValueEqual(CompanionBedSleepGoal.giveUpCooldownTicks(Integer.MAX_VALUE), (long) CompanionBedSleepGoal.LONGEST_GIVE_UP_COOLDOWN_TICKS,
                "a huge streak must stay at the cap instead of overflowing");
        helper.succeed();
    }

    private static void buildTestBedroom(GameTestHelper helper, int z0, boolean openEast) {
        for (int x = 0; x <= 10; x++) {
            for (int z = z0; z <= z0 + 5; z++) {
                boolean wall = x == 0 || (x == 10 && !openEast) || z == z0 || z == z0 + 5;
                for (int y = 2; y <= 4; y++) {
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)),
                            wall ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState(), 18);
                }
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 5, z)), Blocks.OAK_PLANKS.defaultBlockState(), 18);
            }
        }
        placeTestBed(helper, new BlockPos(8, 2, z0 + 1));
        placeTestBed(helper, new BlockPos(8, 2, z0 + 4));
    }

    private static void placeTestBed(GameTestHelper helper, BlockPos footRelative) {
        BlockState foot = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.FOOT);
        BlockState head = foot.setValue(BedBlock.PART, BedPart.HEAD);
        helper.getLevel().setBlock(helper.absolutePos(footRelative), foot, 18);
        helper.getLevel().setBlock(helper.absolutePos(footRelative.east()), head, 18);
    }

    private static CompanionEntity placeBedroomCompanion(GameTestHelper helper, int z0, int relativeZ) {
        CompanionEntity companion = createCompanion(helper);
        companion.setHomePos(helper.absolutePos(new BlockPos(8, 2, z0 + 3)), helper.getLevel().dimension());
        companion.setHomeRadius(6);
        companion.setMode(CompanionMode.HOME);
        BlockPos spot = helper.absolutePos(new BlockPos(5, 2, relativeZ));
        companion.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        return companion;
    }

    private static CompanionEntity createCompanion(GameTestHelper helper) {
        CompanionEntity companion = ModEntityTypes.COMPANION.get().create(helper.getLevel());
        helper.assertTrue(companion != null, "companion entity creation failed");
        companion.setUUID(UUID.randomUUID());
        return companion;
    }

    private static CompanionEntity loadCopy(GameTestHelper helper, CompanionEntity source) {
        CompoundTag tag = source.saveWithoutId(new CompoundTag());
        CompanionEntity copy = createCompanion(helper);
        copy.load(tag);
        return copy;
    }

    private static void assertSlot(GameTestHelper helper, CompanionMenu menu, int menuIndex, int containerIndex) {
        helper.assertValueEqual(menu.slots.get(menuIndex).getSlotIndex(), containerIndex, "menu slot " + menuIndex);
    }

    @SuppressWarnings("removal")
    private static ServerPlayer placeMockOwner(GameTestHelper helper, int x, int z) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(x, 2, z));
        owner.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        owner.setOnGround(true);
        return owner;
    }

    private static void assertHeldStillThenFreed(GameTestHelper helper, CompanionEntity companion, Runnable hold, Runnable release, String what) {
        Vec3 start = companion.position();
        hold.run();
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(companion.position().distanceTo(start) < 0.5D,
                    what + " must keep the companion where it stands, but it moved " + companion.position().distanceTo(start) + " blocks");
            release.run();
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(companion.position().distanceTo(start) > 2.0D,
                        "test setup: once released the same follower walks to its owner, so the first half proved something");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFollowingCompanionStandsStillWhileItsOwnerHasItsInventoryOpen(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = placeMockOwner(helper, 9, 3);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(3, 2, 3));
        helper.runAfterDelay(5, () -> {
            enlistFollower(companion, owner);
            assertHeldStillThenFreed(helper, companion,
                    () -> owner.containerMenu = new CompanionMenu(1, owner.getInventory(), companion),
                    () -> owner.containerMenu = owner.inventoryMenu,
                    "an open inventory menu");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFollowingCompanionStandsStillWhileItsOwnerHasItsOptionsScreenOpen(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = placeMockOwner(helper, 9, 3);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(3, 2, 3));
        helper.runAfterDelay(5, () -> {
            enlistFollower(companion, owner);
            assertHeldStillThenFreed(helper, companion,
                    () -> CompanionAttention.onOptionsScreenPresence(owner, companion.getId(), true),
                    () -> CompanionAttention.onOptionsScreenPresence(owner, companion.getId(), false),
                    "an open options screen");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void aCompanionTurnsToItsOwnerWhileItsOptionsScreenIsOpen(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = placeMockOwner(helper, 9, 3);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(3, 2, 3));
        companion.setOwnerUUID(owner.getUUID());
        float towardsOwner = (float) (Mth.atan2(owner.getZ() - companion.getZ(), owner.getX() - companion.getX()) * 57.2957763671875D) - 90.0F;
        helper.assertTrue(Mth.degreesDifferenceAbs(companion.getYHeadRot(), towardsOwner) > 45.0F, "test setup: the companion starts out facing away from its owner");
        helper.runAfterDelay(5, () -> {
            CompanionAttention.onOptionsScreenPresence(owner, companion.getId(), true);
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(Mth.degreesDifferenceAbs(companion.getYHeadRot(), towardsOwner) < 15.0F,
                        "the companion must look at its owner, but its head faces " + companion.getYHeadRot() + " instead of " + towardsOwner);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void aCompanionWithAThreatKeepsFightingWhileItsOwnerHasItsInventoryOpen(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = placeMockOwner(helper, 9, 3);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(3, 2, 3));
        WrappedGoal attendance = companion.goalSelector.getAvailableGoals().stream()
                .filter(wrapped -> wrapped.getGoal() instanceof CompanionAttendOwnerGoal)
                .findFirst().orElseThrow();
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity creation failed");
        BlockPos zombiePos = helper.absolutePos(new BlockPos(3, 2, 13));
        zombie.setPos(zombiePos.getX() + 0.5, zombiePos.getY(), zombiePos.getZ() + 0.5);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        helper.getLevel().addFreshEntity(zombie);
        helper.runAfterDelay(5, () -> {
            enlistFollower(companion, owner);
            owner.containerMenu = new CompanionMenu(1, owner.getInventory(), companion);
            companion.setTarget(zombie);
            helper.runAfterDelay(10, () -> {
                helper.assertFalse(attendance.isRunning(), "a companion with a living target must keep fighting instead of holding still for an open menu");
                companion.setTarget(null);
                companion.setLastHurtByMob(zombie);
                helper.assertFalse(attendance.getGoal().canUse(), "a companion a mob has just hit must not hold still for an open menu either");
                companion.setLastHurtByMob(null);
                zombie.discard();
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(attendance.isRunning(), "once the fight is over the same companion attends its owner again");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty")
    public static void theOptionsScreenFlagOnlyHoldsACompanionForItsOwnerWithinReach(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = placeMockOwner(helper, 9, 3);
        ServerPlayer stranger = placeMockOwner(helper, 5, 3);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(3, 2, 3));
        companion.setOwnerUUID(owner.getUUID());
        BlockPos near = helper.absolutePos(new BlockPos(9, 2, 3));
        BlockPos far = helper.absolutePos(new BlockPos(3, 2, 14));

        CompanionAttention.onOptionsScreenPresence(stranger, companion.getId(), true);
        helper.assertTrue(companion.attention().viewer() == null, "someone else cannot hold a companion by sending a presence packet");

        owner.setPos(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
        CompanionAttention.onOptionsScreenPresence(owner, companion.getId(), true);
        owner.setPos(near.getX() + 0.5, near.getY(), near.getZ() + 0.5);
        helper.assertTrue(companion.attention().viewer() == null, "a presence request from beyond interaction reach is ignored");

        CompanionAttention.onOptionsScreenPresence(owner, companion.getId(), true);
        helper.assertTrue(companion.attention().viewer() == owner, "an owner within reach holds the companion with the options screen");

        owner.setPos(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
        helper.assertTrue(companion.attention().viewer() == null, "an owner who is far away no longer holds the companion");
        owner.setPos(near.getX() + 0.5, near.getY(), near.getZ() + 0.5);
        helper.assertTrue(companion.attention().viewer() == null, "the stale flag was dropped, so coming back does not hold the companion again");

        CompanionAttention.onOptionsScreenPresence(owner, companion.getId(), true);
        owner.setPos(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
        CompanionAttention.onOptionsScreenPresence(owner, companion.getId(), false);
        owner.setPos(near.getX() + 0.5, near.getY(), near.getZ() + 0.5);
        helper.assertTrue(companion.attention().viewer() == null, "closing the screen releases the companion from any distance");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCompanionAttendsTheBackpackScreenItsOwnerOpenedThroughTheSeam(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = placeMockOwner(helper, 5, 3);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(3, 2, 3));
        companion.setOwnerUUID(owner.getUUID());
        companion.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHEST));
        BackpackIntegration previous = CompanionBackpacks.integration();
        try {
            CompanionBackpacks.install(new BackpackIntegration() {
                @Override
                public boolean isBackpack(ItemStack stack) {
                    return stack.is(Items.CHEST);
                }

                @Override
                public boolean open(ServerPlayer viewer, LivingEntity wearer) {
                    viewer.containerMenu = net.minecraft.world.inventory.ChestMenu.threeRows(3, viewer.getInventory());
                    return true;
                }
            });
            helper.assertTrue(companion.attention().viewer() == null, "nobody is attended before the backpack screen opens");
            helper.assertTrue(CompanionBackpacks.open(owner, companion), "test setup: the stand-in backpack screen opens");
            helper.assertTrue(companion.attention().viewer() == owner, "the companion attends the backpack screen that was opened for it");
            owner.containerMenu = owner.inventoryMenu;
            helper.assertTrue(companion.attention().viewer() == null, "closing that screen releases the companion");
        } finally {
            CompanionBackpacks.install(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aSleepingCompanionIsNotWokenByAnOpenMenu(GameTestHelper helper) {
        layFormationFloor(helper, 1);
        ServerPlayer owner = placeMockOwner(helper, 5, 3);
        CompanionEntity companion = spawnFollowerCandidate(helper, new BlockPos(3, 2, 3));
        companion.setOwnerUUID(owner.getUUID());
        owner.containerMenu = new CompanionMenu(1, owner.getInventory(), companion);
        CompanionAttendOwnerGoal attendance = new CompanionAttendOwnerGoal(companion);
        helper.assertTrue(attendance.canUse(), "test setup: an awake companion attends an open menu");
        companion.startSleeping(companion.blockPosition());
        helper.assertTrue(companion.isSleeping(), "test setup: the companion is asleep");
        helper.assertFalse(attendance.canUse(), "a sleeping companion is already still, so an open menu must not wake it");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theSpellAnimationPayloadSurvivesAnEncodeAndDecode(GameTestHelper helper) {
        for (CompanionSpellAnimationPayload.Phase phase : CompanionSpellAnimationPayload.Phase.values()) {
            CompanionSpellAnimationPayload sent = new CompanionSpellAnimationPayload(1234, "irons_spellbooks:heal", phase);
            net.minecraft.network.FriendlyByteBuf buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            CompanionSpellAnimationPayload.STREAM_CODEC.encode(buffer, sent);
            helper.assertValueEqual(CompanionSpellAnimationPayload.STREAM_CODEC.decode(buffer), sent, "the " + phase + " announcement after a round trip");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCastingCompanionAnnouncesTheStartAndTheFinishOfItsSpellForTheClientAnimation(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 8, 8);
        CompanionEntity companion = createCompanion(helper);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", IronsSpellsGameTestSupport.spellbookWith(2, "irons_spellbooks:heal")),
                "the spellbook fits the spellbook slot");
        companion.setHealth(4.0F);
        List<CompanionSpellAnimationPayload> heard = new ArrayList<>();
        Runnable stopListening = CompanionSpellAnimations.listen(payload -> {
            if (payload.entityId() == companion.getId()) {
                heard.add(payload);
            }
        });
        helper.runAfterDelay(80, () -> {
            stopListening.run();
            List<CompanionSpellAnimationPayload.Phase> phases = heard.stream().map(CompanionSpellAnimationPayload::phase).toList();
            helper.assertTrue(!phases.isEmpty() && phases.get(0) == CompanionSpellAnimationPayload.Phase.START,
                    "the first announcement of a cast must be its start, but the companion announced " + phases);
            helper.assertTrue(heard.stream().allMatch(payload -> payload.spellId().equals("irons_spellbooks:heal")), "every announcement names the spell it cast");
            helper.assertTrue(phases.contains(CompanionSpellAnimationPayload.Phase.FINISH), "a finished cast must be announced, but the companion announced " + phases);
            helper.assertFalse(phases.contains(CompanionSpellAnimationPayload.Phase.CANCEL), "nothing interrupted this cast, so no cancel may be announced");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCancelledCastAnnouncesTheCancelForTheClientAnimation(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        layStoneFloor(helper, 0, 0, 14, 14);
        IronsSpellsGameTestSupport.TimedSpell timed = IronsSpellsGameTestSupport.firstTimedSpell();
        String timedSpell = timed.id();
        CompanionEntity companion = createCompanion(helper);
        companion.setProfile(CombatProfile.SPELLCASTER);
        BlockPos post = helper.absolutePos(new BlockPos(3, 2, 3));
        companion.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        companion.setOnGround(true);
        companion.setNoAi(true);
        helper.assertTrue(CompanionAccessories.equip(companion, "spellbook", IronsSpellsGameTestSupport.spellbookWith(3, timedSpell)),
                "the spellbook fits the spellbook slot");
        IronsSpellsGameTestSupport.raiseMaxMana(companion, 400.0D);
        companion.setHealth(4.0F);
        Mob target = spawnStillHusk(helper, new BlockPos(3, 2, 12));
        List<CompanionSpellAnimationPayload> heard = new ArrayList<>();
        Runnable stopListening = CompanionSpellAnimations.listen(payload -> {
            if (payload.entityId() == companion.getId()) {
                heard.add(payload);
            }
        });
        try {
            helper.assertTrue(CompanionSpells.begin(companion, timed.role(), timed.role() == SpellcastingIntegration.Role.ATTACK ? target : null, List.of(companion)),
                    "test setup: the timed spell " + timedSpell + " begins");
            CompanionSpells.cancel(companion);
        } finally {
            stopListening.run();
        }
        helper.assertValueEqual(heard.stream().map(CompanionSpellAnimationPayload::phase).toList(),
                List.of(CompanionSpellAnimationPayload.Phase.START, CompanionSpellAnimationPayload.Phase.CANCEL), "the announcements of a timed cast that was cancelled");
        helper.assertTrue(heard.stream().allMatch(payload -> payload.spellId().equals(timedSpell)), "both announcements name the spell " + timedSpell);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyCastAnimationTheRoleTablesNameIsOneIronsShips(GameTestHelper helper) {
        if (!ModList.get().isLoaded(KnownModIds.IRONS_SPELLBOOKS)) {
            helper.succeed();
            return;
        }
        List<String> missing = IronsSpellsGameTestSupport.castAnimationsMissingFromIronsFile();
        helper.assertTrue(missing.isEmpty(), "spells whose cast animation Iron's animation file does not define: " + missing);
        int animated = IronsSpellsGameTestSupport.castAnimationCountInTheTables();
        helper.assertTrue(animated >= 8, "test setup: expected most spells of the two tables to carry a cast animation, but only " + animated + " do");
        helper.succeed();
    }

    private static CompanionEntity attentiveBondedCompanion(GameTestHelper helper, ServerPlayer owner, int x, int z) {
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(owner.getUUID());
        companion.setTame(true, false);
        companion.setMode(CompanionMode.HOME);
        companion.setPersonalityId("dropzone:reluctant_pragmatist");
        companion.adjustRelationshipPoints(owner.getUUID(), RelationshipTier.BONDED.minPoints());
        companion.setAttentiveness(Attentiveness.ATTENTIVE);
        BlockPos pos = helper.absolutePos(new BlockPos(x, 2, z));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);
        return companion;
    }

    @GameTest(template = "empty")
    public static void attentivenessDefaultsToNormalAndItsNoticingHistorySurvivesSaveAndLoad(GameTestHelper helper) {
        CompanionEntity companion = createCompanion(helper);
        helper.assertValueEqual(companion.getAttentiveness(), Attentiveness.NORMAL, "default attentiveness");
        companion.setAttentiveness(Attentiveness.ATTENTIVE);
        companion.noticing().ledger().markPresent(4321L);
        companion.noticing().ledger().recordAbsence(8000L);

        CompanionEntity copy = loadCopy(helper, companion);

        helper.assertValueEqual(copy.getAttentiveness(), Attentiveness.ATTENTIVE, "attentiveness after save and load");
        helper.assertValueEqual(copy.noticing().ledger().lastPresentTick(), 4321L, "last present tick after save and load");
        helper.assertValueEqual(copy.noticing().ledger().usualAbsenceTicks(), 8000L, "usual absence after save and load");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aSavedCompanionWithoutOrWithBrokenNoticingDataLoadsWithDefaults(GameTestHelper helper) {
        CompanionEntity source = createCompanion(helper);
        source.setAttentiveness(Attentiveness.RESERVED);
        source.noticing().ledger().markPresent(99L);
        CompoundTag tag = source.saveWithoutId(new CompoundTag());
        tag.remove("Attentiveness");
        tag.remove("Noticing");
        CompanionEntity older = createCompanion(helper);
        older.load(tag);
        helper.assertValueEqual(older.getAttentiveness(), Attentiveness.NORMAL, "a save from before attentiveness existed");
        helper.assertValueEqual(older.noticing().ledger().lastPresentTick(), NoticeLedger.UNKNOWN, "a save from before noticing existed");

        tag.putString("Attentiveness", "SHOUTY");
        tag.putLongArray("Noticing", new long[] {1L, 2L});
        CompanionEntity broken = createCompanion(helper);
        broken.load(tag);
        helper.assertValueEqual(broken.getAttentiveness(), Attentiveness.NORMAL, "an unknown attentiveness name");
        helper.assertValueEqual(broken.noticing().ledger().lastPresentTick(), NoticeLedger.UNKNOWN, "a noticing array of the wrong length");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void releasingACompanionForgetsItsAttentivenessAndNoticingHistory(GameTestHelper helper) {
        ServerPlayer owner = placeMockOwner(helper, 3, 3);
        CompanionEntity companion = attentiveBondedCompanion(helper, owner, 4, 3);
        companion.noticing().ledger().markPresent(500L);
        companion.noticing().ledger().recordAbsence(9000L);

        companion.release();

        helper.assertValueEqual(companion.getAttentiveness(), Attentiveness.NORMAL, "attentiveness after release");
        helper.assertValueEqual(companion.noticing().ledger().lastPresentTick(), NoticeLedger.UNKNOWN, "noticing history after release");
        helper.assertValueEqual(companion.noticing().ledger().usualAbsenceTicks(), 0L, "usual absence after release");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyPersonalityHasNoticingLinesForEveryTierThatCanReachThem(GameTestHelper helper) {
        Map<String, List<RelationshipTier>> required = new LinkedHashMap<>();
        required.put("notice.return.brief", List.of(RelationshipTier.FRIEND, RelationshipTier.CLOSE, RelationshipTier.BONDED));
        required.put("notice.return.long", List.of(RelationshipTier.ACQUAINTANCE, RelationshipTier.FRIEND, RelationshipTier.CLOSE, RelationshipTier.BONDED));
        required.put("notice.morning", List.of(RelationshipTier.FRIEND, RelationshipTier.CLOSE, RelationshipTier.BONDED));
        required.put("notice.bedtime", List.of(RelationshipTier.FRIEND, RelationshipTier.CLOSE, RelationshipTier.BONDED));
        for (Map.Entry<ResourceLocation, PersonalityDefinition> entry : PersonalityRegistry.all().entrySet()) {
            for (Map.Entry<String, List<RelationshipTier>> pool : required.entrySet()) {
                for (RelationshipTier tier : pool.getValue()) {
                    List<String> lines = entry.getValue().linesFor(pool.getKey(), tier);
                    helper.assertFalse(lines.isEmpty(), entry.getKey() + " is missing a " + pool.getKey() + " line for " + tier);
                    for (String line : lines) {
                        int placeholders = line.split("%s", -1).length - 1;
                        helper.assertTrue(placeholders == (pool.getKey().equals("notice.return.long") ? 1 : 0),
                                entry.getKey() + " " + pool.getKey() + " " + tier + " has " + placeholders + " placeholders: " + line);
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aLineIsNeverSaidTwiceInARowWhileItsPoolHasAnAlternative(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId("dropzone:reluctant_pragmatist");
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        String previous = companion.speakLineAtTier(DialogueCategory.EVENT_BARK, "greeting", "", RelationshipTier.STRANGER).orElseThrow();
        for (int i = 0; i < 30; i++) {
            String next = companion.speakLineAtTier(DialogueCategory.EVENT_BARK, "greeting", "", RelationshipTier.STRANGER).orElseThrow();
            helper.assertFalse(next.equals(previous), "the same greeting was spoken twice in a row: " + next);
            previous = next;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aNoticingLineWaitsAMomentAndNamesTheDuration(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CompanionEntity companion = createCompanion(helper);
        companion.setOwnerUUID(player.getUUID());
        companion.setTame(true, false);
        companion.setPersonalityId("dropzone:reluctant_pragmatist");
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        companion.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(companion);

        Optional<String> line = companion.speakLineAtTier(DialogueCategory.NOTICING, "notice.return.long", "three days", RelationshipTier.FRIEND);

        helper.assertTrue(line.isPresent() && line.get().contains("three days"), "the long-return line should name the duration: " + line);
        helper.assertValueEqual(companion.pendingSpeechCount(), 1, "a noticing line must wait a moment instead of landing the instant the owner arrives");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aWaitingCompanionSpeaksWhenItsOwnerReturnsAfterALongAbsence(GameTestHelper helper) {
        ServerPlayer owner = placeMockOwner(helper, 3, 3);
        CompanionEntity companion = attentiveBondedCompanion(helper, owner, 4, 3);
        try {
            long now = companion.level().getGameTime();
            companion.noticing().onOwnerReturned(3L * NoticePlanner.LONG_ABSENCE_TICKS, () -> 1.0D);

            helper.assertValueEqual(companion.pendingSpeechCount(), 1, "a bonded, attentive companion should speak after three days away");
            helper.assertValueEqual(companion.noticing().ledger().ticksSinceFired(NoticeMoment.RETURN, now), 0L, "the return should be on record");
            helper.assertValueEqual(companion.noticing().ledger().linesOn(NoticePlanner.dayIndex(helper.getLevel().getDayTime())), 1, "the line should count against today's cap");
        } finally {
            NoticeFloor.clear(owner.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFollowingCompanionDoesNotGreetItsOwnerAsIfTheyHadBeenApart(GameTestHelper helper) {
        ServerPlayer owner = placeMockOwner(helper, 3, 3);
        CompanionEntity companion = attentiveBondedCompanion(helper, owner, 4, 3);
        companion.setMode(CompanionMode.FOLLOW);
        try {
            companion.noticing().onOwnerReturned(3L * NoticePlanner.LONG_ABSENCE_TICKS, () -> 1.0D);

            helper.assertValueEqual(companion.pendingSpeechCount(), 0, "a companion that follows its owner has nothing to welcome them back from");
        } finally {
            NoticeFloor.clear(owner.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aSleepingCompanionStaysQuietButStillLearnsHowLongTheOwnerWasAway(GameTestHelper helper) {
        ServerPlayer owner = placeMockOwner(helper, 3, 3);
        CompanionEntity companion = attentiveBondedCompanion(helper, owner, 4, 3);
        companion.startSleeping(companion.blockPosition());
        try {
            companion.noticing().onOwnerReturned(3L * NoticePlanner.LONG_ABSENCE_TICKS, () -> 1.0D);

            helper.assertValueEqual(companion.pendingSpeechCount(), 0, "a sleeping companion cannot greet anyone");
            helper.assertValueEqual(companion.noticing().ledger().usualAbsenceTicks(), 3L * NoticePlanner.LONG_ABSENCE_TICKS, "the absence should still teach the usual absence");
        } finally {
            NoticeFloor.clear(owner.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyOneCompanionSpeaksPerMomentAndTheOthersJustLookUp(GameTestHelper helper) {
        ServerPlayer owner = placeMockOwner(helper, 3, 3);
        CompanionEntity first = attentiveBondedCompanion(helper, owner, 4, 3);
        CompanionEntity second = attentiveBondedCompanion(helper, owner, 5, 3);
        try {
            first.noticing().onOwnerReturned(3L * NoticePlanner.LONG_ABSENCE_TICKS, () -> 1.0D);
            second.noticing().onOwnerReturned(3L * NoticePlanner.LONG_ABSENCE_TICKS, () -> 1.0D);

            helper.assertValueEqual(first.pendingSpeechCount(), 1, "the first companion to react should speak");
            helper.assertValueEqual(second.pendingSpeechCount(), 0, "a second companion must not talk over the first");
            helper.assertTrue(second.attention().lookTarget() == owner, "the second companion should still look up at its owner");
        } finally {
            NoticeFloor.clear(owner.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aWaitingCompanionNoticesItsOwnerArrivingThroughItsPeriodicCheck(GameTestHelper helper) {
        ServerPlayer owner = placeMockOwner(helper, 3, 3);
        CompanionEntity companion = attentiveBondedCompanion(helper, owner, 4, 3);
        long now = companion.level().getGameTime();
        companion.noticing().ledger().markPresent(now - 30000L);
        try {
            companion.noticing().tickPresence();

            helper.assertValueEqual(companion.noticing().ledger().lastPresentTick(), now, "the owner is here again, so the companion has seen them just now");
            helper.assertValueEqual(companion.noticing().ledger().usualAbsenceTicks(), 30000L, "the absence that just ended should be on record");
        } finally {
            NoticeFloor.clear(owner.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anOwnerWakingInTheMorningIsEvaluatedOncePerDayAndNeverAtNight(GameTestHelper helper) {
        ServerPlayer owner = placeMockOwner(helper, 3, 3);
        CompanionEntity companion = attentiveBondedCompanion(helper, owner, 4, 3);
        try {
            helper.getLevel().setDayTime(30000L);
            NeoForge.EVENT_BUS.post(new PlayerWakeUpEvent(owner, false, false));
            helper.assertTrue(companion.noticing().ledger().wasEvaluatedOn(NoticeMoment.MORNING, 1L), "waking at dawn should have rolled the morning");
            helper.assertFalse(companion.noticing().ledger().wasEvaluatedOn(NoticeMoment.MORNING, 2L), "tomorrow's morning must not be used up in advance");

            helper.getLevel().setDayTime(24000L * 2L + 15000L);
            NeoForge.EVENT_BUS.post(new PlayerWakeUpEvent(owner, false, false));
            helper.assertFalse(companion.noticing().ledger().wasEvaluatedOn(NoticeMoment.MORNING, 2L), "getting out of bed in the middle of the night is not a morning");
        } finally {
            NoticeFloor.clear(owner.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aMorningThatFindsTheCompanionAsleepWaitsForItToWakeUp(GameTestHelper helper) {
        ServerPlayer owner = placeMockOwner(helper, 3, 3);
        CompanionEntity companion = attentiveBondedCompanion(helper, owner, 4, 3);
        companion.startSleeping(companion.blockPosition());
        try {
            helper.getLevel().setDayTime(30000L);
            NeoForge.EVENT_BUS.post(new PlayerWakeUpEvent(owner, false, false));
            helper.assertFalse(companion.noticing().ledger().wasEvaluatedOn(NoticeMoment.MORNING, 1L), "a sleeping companion cannot notice the morning yet");

            companion.stopSleeping();
            companion.noticing().tickPresence();
            helper.assertTrue(companion.noticing().ledger().wasEvaluatedOn(NoticeMoment.MORNING, 1L), "once awake, the companion should still have its morning");
        } finally {
            NoticeFloor.clear(owner.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anOwnerGoingToBedIsEvaluatedOncePerNightAndTeachesTheUsualBedtime(GameTestHelper helper) {
        ServerPlayer owner = placeMockOwner(helper, 3, 3);
        CompanionEntity companion = attentiveBondedCompanion(helper, owner, 4, 3);
        BlockPos bed = helper.absolutePos(new BlockPos(2, 2, 2));
        try {
            helper.getLevel().setDayTime(14000L);
            NeoForge.EVENT_BUS.post(new CanPlayerSleepEvent(owner, bed, null));
            helper.assertTrue(companion.noticing().ledger().wasEvaluatedOn(NoticeMoment.BEDTIME, 0L), "going to bed should have rolled the bedtime");
            helper.assertValueEqual(companion.noticing().ledger().bedtimeLatenessTicks(15500L), 1500, "the usual bedtime should now be 14000");

            helper.getLevel().setDayTime(24000L + 14000L);
            NeoForge.EVENT_BUS.post(new CanPlayerSleepEvent(owner, bed, Player.BedSleepingProblem.NOT_POSSIBLE_NOW));
            helper.assertFalse(companion.noticing().ledger().wasEvaluatedOn(NoticeMoment.BEDTIME, 1L), "a refused attempt to sleep is not going to bed");
        } finally {
            NoticeFloor.clear(owner.getUUID());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aGlanceTurnsTheHeadTowardTheOwnerBrieflyWithoutHoldingTheCompanionStill(GameTestHelper helper) {
        ServerPlayer owner = placeMockOwner(helper, 3, 3);
        CompanionEntity companion = attentiveBondedCompanion(helper, owner, 4, 3);
        long now = companion.level().getGameTime();

        companion.attention().glanceAtOwner(now + CompanionNoticing.GLANCE_TICKS);
        helper.assertTrue(companion.attention().lookTarget() == owner, "a glance should name the owner as the thing to look at");
        helper.assertTrue(companion.attention().viewer() == null, "a glance must not stand the companion still the way an open screen does");

        companion.attention().glanceAtOwner(now - 1L);
        helper.assertTrue(companion.attention().lookTarget() == null, "an expired glance should stop drawing the head");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void noticingHasItsOwnConfigToggleThatTravelsThroughTheSyncPayload(GameTestHelper helper) {
        ChatConfigSnapshot snapshot = new ChatConfigSnapshot(true, false, Map.of(DialogueCategory.NOTICING, false), Map.of(DialogueCategory.BANTER, 0.5));
        helper.assertFalse(snapshot.allows(DialogueCategory.NOTICING), "a muted noticing category must be blocked");
        helper.assertTrue(snapshot.allows(DialogueCategory.EVENT_BARK), "muting noticing must not mute other dialogue");

        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        SyncChatConfigPayload.STREAM_CODEC.encode(buffer, new SyncChatConfigPayload(snapshot));
        ChatConfigSnapshot decoded = SyncChatConfigPayload.STREAM_CODEC.decode(buffer).snapshot();

        helper.assertFalse(decoded.allows(DialogueCategory.NOTICING), "the noticing toggle should survive the sync payload");
        helper.assertTrue(decoded.allows(DialogueCategory.COMMAND_ACKNOWLEDGMENT), "the other toggles should survive the sync payload too");
        helper.assertFalse(decoded.bubbleEnabled(), "the bubble switch should survive the sync payload");
        helper.assertValueEqual(decoded.frequencyFor(DialogueCategory.BANTER), 0.5, "a configured frequency should survive the sync payload");
        helper.succeed();
    }
}
