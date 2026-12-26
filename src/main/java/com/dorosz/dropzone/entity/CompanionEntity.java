package com.dorosz.dropzone.entity;

import com.dorosz.dropzone.config.CompanionRadiusLimits;
import com.dorosz.dropzone.config.ServerRules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IllegalFormatException;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import com.dorosz.dropzone.config.DropzoneServerConfig;
import com.dorosz.dropzone.DebugSettings;
import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.chat.ChatConfigRegistry;
import com.dorosz.dropzone.chat.DialogueCategory;
import com.dorosz.dropzone.chat.DialogueDelivery;
import com.dorosz.dropzone.compat.CombatIntegration;
import com.dorosz.dropzone.compat.SpellcastingIntegration;
import com.dorosz.dropzone.ai.CompanionArrivalDropOffGoal;
import com.dorosz.dropzone.ai.CompanionAttendOwnerGoal;
import com.dorosz.dropzone.ai.CompanionBedSleepGoal;
import com.dorosz.dropzone.ai.CompanionDismissalGoal;
import com.dorosz.dropzone.ai.CompanionFollowGoal;
import com.dorosz.dropzone.ai.CompanionHomeWanderGoal;
import com.dorosz.dropzone.ai.CompanionLanternGoal;
import com.dorosz.dropzone.ai.CompanionLookAtOwnerGoal;
import com.dorosz.dropzone.ai.CompanionMoveFlagWatchGoal;
import com.dorosz.dropzone.ai.CompanionReturnToPostGoal;
import com.dorosz.dropzone.ai.CompanionSitWhenOrderedToGoal;
import com.dorosz.dropzone.ai.CompanionWanderGoal;
import com.dorosz.dropzone.ai.CompanionWatchSparringGoal;
import com.dorosz.dropzone.ai.courier.CompanionCourierState;
import com.dorosz.dropzone.ai.furnace.FurnaceWorkState;
import com.dorosz.dropzone.ai.crafting.CompanionCraftingState;
import com.dorosz.dropzone.ai.farming.CompanionFarmingState;
import com.dorosz.dropzone.ai.fishing.CompanionFishingState;
import com.dorosz.dropzone.ai.food.CompanionFoodRestockGoal;
import com.dorosz.dropzone.ai.food.FoodRules;
import com.dorosz.dropzone.ai.husbandry.CompanionHusbandryState;
import com.dorosz.dropzone.ai.fishing.CompanionFisherBedtimeDropOffGoal;
import com.dorosz.dropzone.ai.fishing.CompanionOpportunisticFishingGoal;
import com.dorosz.dropzone.ai.mining.CompanionMineOrder;
import com.dorosz.dropzone.ai.mining.CompanionMiningState;
import com.dorosz.dropzone.ai.mining.CompanionOpportunisticMiningGoal;
import com.dorosz.dropzone.ai.woodcutting.CompanionWoodCuttingState;
import com.dorosz.dropzone.ai.work.CompanionJobGoal;
import com.dorosz.dropzone.ai.work.WorkJobBehavior;
import com.dorosz.dropzone.ai.work.WorkJobBehaviorRegistry;
import com.dorosz.dropzone.ai.combat.CompanionActiveDefenseGoal;
import com.dorosz.dropzone.ai.combat.CompanionAssistAllyGoal;
import com.dorosz.dropzone.ai.combat.CompanionAssistStrangerGoal;
import com.dorosz.dropzone.ai.combat.CompanionAssistOwnerGoal;
import com.dorosz.dropzone.ai.combat.BodyParts;
import com.dorosz.dropzone.ai.combat.CompanionAttackOrder;
import com.dorosz.dropzone.ai.combat.OwnerCredit;
import com.dorosz.dropzone.ai.combat.OwnerStrikeMemory;
import com.dorosz.dropzone.ai.combat.CompanionOrderedAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionSparringTargetGoal;
import com.dorosz.dropzone.ai.combat.CompanionDefendOwnerGoal;
import com.dorosz.dropzone.ai.combat.CompanionEmergencyRetreatGoal;
import com.dorosz.dropzone.ai.combat.CompanionEquipmentUpgradeGoal;
import com.dorosz.dropzone.ai.combat.CompanionHealthEatingGoal;
import com.dorosz.dropzone.ai.combat.CompanionDefendHomeGoal;
import com.dorosz.dropzone.ai.combat.CompanionHuntEnemyPlayersGoal;
import com.dorosz.dropzone.ai.combat.CompanionHuntHostilesGoal;
import com.dorosz.dropzone.ai.combat.CompanionFinishAttackersGoal;
import com.dorosz.dropzone.ai.combat.CompanionKitingGoal;
import com.dorosz.dropzone.ai.combat.CompanionThreatSensor;
import com.dorosz.dropzone.ai.combat.CompanionLookAtThreatGoal;
import com.dorosz.dropzone.ai.combat.CompanionMeleeAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionRangedAttackGoal;
import com.dorosz.dropzone.ai.combat.CompanionSelfDefenseGoal;
import com.dorosz.dropzone.ai.combat.CompanionSpellcasterGoal;
import com.dorosz.dropzone.ai.combat.CompanionSpellcastingGoal;
import com.dorosz.dropzone.ai.combat.CompanionSwingFootwork;
import com.dorosz.dropzone.ai.combat.CompanionTargetReachabilityGoal;
import com.dorosz.dropzone.ai.combat.CompanionShieldGuardGoal;
import com.dorosz.dropzone.ai.combat.CompanionWeaponSelectionGoal;
import com.dorosz.dropzone.ai.pathfinding.CompanionFenceGateGoal;
import com.dorosz.dropzone.ai.pathfinding.CompanionFloatGoal;
import com.dorosz.dropzone.ai.pathfinding.CompanionMoveControl;
import com.dorosz.dropzone.ai.pathfinding.CompanionPathNavigation;
import com.dorosz.dropzone.ai.pathfinding.RailTracks;
import com.dorosz.dropzone.ai.rescue.CompanionPitRescueGoal;
import com.dorosz.dropzone.ai.social.CompanionBarkGoal;
import com.dorosz.dropzone.ai.social.CompanionPendingSpeechGoal;
import com.dorosz.dropzone.ai.social.CompanionPeriodicSocialGoal;
import com.dorosz.dropzone.growth.GrowthService;
import com.dorosz.dropzone.growth.effect.DialogueWeights;
import com.dorosz.dropzone.growth.effect.GrowthRuntime;
import com.dorosz.dropzone.growth.state.CompanionGrowth;
import com.dorosz.dropzone.growth.state.CompanionGrowthTag;
import com.dorosz.dropzone.growth.state.GrowthKeepsake;
import com.dorosz.dropzone.homebase.HomePositioning;
import com.dorosz.dropzone.homebase.OpenChestHolder;
import com.dorosz.dropzone.interaction.CompanionClick;
import com.dorosz.dropzone.interaction.InteractionStyles;
import com.dorosz.dropzone.homebase.AssignedStorage;
import com.dorosz.dropzone.homebase.CompanionParty;
import com.dorosz.dropzone.homebase.CompanionRegistry;
import com.dorosz.dropzone.homebase.PendingAssignmentLifecycle;
import com.dorosz.dropzone.inventory.CompanionMenu;
import com.dorosz.dropzone.network.CompanionSpeechPayload;
import com.dorosz.dropzone.profiling.ProfiledWrappedGoal;
import com.dorosz.dropzone.ai.work.TickThrottle;
import com.dorosz.dropzone.ai.formation.FormationResolver;
import com.dorosz.dropzone.ai.hazard.CompanionLeaveDangerZoneGoal;
import com.dorosz.dropzone.ai.hazard.DangerZones;
import com.dorosz.dropzone.ai.formation.FormationSlot;
import com.dorosz.dropzone.ranger.AnimalCopyKeeper;
import com.dorosz.dropzone.social.DefeatMilestone;
import com.dorosz.dropzone.social.DialogueDetail;
import com.dorosz.dropzone.social.DailyGiftAllowance;
import com.dorosz.dropzone.social.FoodTastes;
import com.dorosz.dropzone.social.GiftAffinity;
import com.dorosz.dropzone.social.GiftCategory;
import com.dorosz.dropzone.social.GiftCategoryResolver;
import com.dorosz.dropzone.social.GiftRewardPool;
import com.dorosz.dropzone.social.RankedGiftFoods;
import com.dorosz.dropzone.social.NotableBiome;
import com.dorosz.dropzone.social.NotableStructure;
import com.dorosz.dropzone.social.PassiveBond;
import com.dorosz.dropzone.social.PersonalityCompatibility;
import com.dorosz.dropzone.social.PersonalityDefinition;
import com.dorosz.dropzone.social.UndergroundDepthBand;
import com.dorosz.dropzone.social.PersonalityRegistry;
import com.dorosz.dropzone.social.PlayerRelations;
import com.dorosz.dropzone.sparring.SparringEngagement;
import com.dorosz.dropzone.sparring.SparringRules;
import com.dorosz.dropzone.social.RelationshipData;
import com.dorosz.dropzone.social.RelationshipMemoryEntry;
import com.dorosz.dropzone.social.RelationshipTier;
import com.dorosz.dropzone.social.RelationshipTierChangeEvent;
import com.dorosz.dropzone.social.conversation.ConversationBook;
import com.dorosz.dropzone.social.conversation.ConversationLedger;
import com.dorosz.dropzone.social.notice.LineMemory;
import com.dorosz.dropzone.sparring.SparringRecord;
import com.dorosz.dropzone.worksite.ItemIdSets;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.items.ItemHandlerHelper;

public class CompanionEntity extends TamableAnimal implements MenuProvider, RangedAttackMob {

    public static final int SAFE_FALL_HEIGHT = 3;

    public static final int HOTBAR_SIZE = 9;
    public static final double BASE_ATTACK_DAMAGE = 4.0D;
    public static final int MAIN_INV_SIZE = 27;
    private final SimpleContainer inventory = new SimpleContainer(MAIN_INV_SIZE + HOTBAR_SIZE);
    private final SimpleContainer animalTagSlot = new SimpleContainer(1);
    @Nullable
    private UUID animalCopyId;
    private long animalCopyReturnsAt;
    private final Map<UUID, RelationshipData> relationships = new HashMap<>();
    private CompanionGrowth growth = new CompanionGrowth();
    private GrowthKeepsake keepsake = new GrowthKeepsake();
    private final GrowthRuntime growthRuntime = new GrowthRuntime();
    @Nullable
    private FormationSlot manualFormationSlot;

    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STANCE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PROFILE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Integer> DATA_TETHER_DISTANCE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LOW_HEALTH_RESPONSE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FOOD_AT_HAND =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DODGE_STYLE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GUARD_STYLE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PASSIVE =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_GUARDING_WITH_ITS_WEAPON =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_ATTENTIVENESS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ENGAGED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_MANA_PERCENT =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STAMINA_PERCENT =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<String> DATA_SKIN_ID =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_SKIN_URL =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_SKIN_URL_SLIM =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_AUTO_SKIN_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_PERSONALITY_ID =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_GIFT_AFFINITIES =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_PERSONALITY_BIO =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_CUSTOM_BIO =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_OWNER_RELATIONSHIP_TIER =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);

    public static final int MAX_NAME_LENGTH = 32;
    public static final int MAX_SKIN_ID_LENGTH = 64;
    public static final int MAX_SKIN_URL_LENGTH = 256;
    public static final int MAX_PERSONALITY_ID_LENGTH = 64;
    public static final int MAX_BIO_LENGTH = 256;
    private static final int MANA_DISPLAY_INTERVAL_TICKS = 10;
    private static final double BOW_DRAW_MOVEMENT_FACTOR = 0.2D;
    private static final int BARK_COOLDOWN_TICKS = 3000;
    private static final int CALLBACK_COOLDOWN_TICKS = 6000;
    private static final long CALLBACK_MIN_MEMORY_AGE_TICKS = 1200L;
    private static final long CALLBACK_MAX_MEMORY_AGE_TICKS = 24000L;
    private static final long UNDERGROUND_EXTENDED_MIN_TICKS = 3000L;
    private static final long CHAT_COOLDOWN_TICKS = 20L;
    private static final long BANTER_COOLDOWN_TICKS = 4800L;
    private static final long WORLD_QUERY_COOLDOWN_TICKS = 600L;
    private static final double BANTER_RANGE = 8.0;
    private static final double TOPIC_RANGE = 12.0;
    private static final double COMBAT_REACTION_RANGE = 12.0;
    private static final int RESPONSE_DELAY_MIN_TICKS = 10;
    private static final int RESPONSE_DELAY_MAX_TICKS = 25;
    static final int BANTER_REPLY_DELAY_MIN_TICKS = 30;
    static final int BANTER_REPLY_DELAY_MAX_TICKS = 50;
    private static final int NOTICE_DELAY_MIN_TICKS = 20;
    private static final int NOTICE_DELAY_MAX_TICKS = 50;
    private static final int NOTICING_CHECK_INTERVAL_TICKS = 40;
    private static final int PASSIVE_BOND_CHECK_INTERVAL_TICKS = 40;
    private static final String PASSIVE_BOND_TAG = "PassiveBond";

    private final TickThrottle barkThrottle;
    private final TickThrottle callbackThrottle;
    private final TickThrottle chatThrottle;
    private final TickThrottle banterThrottle;
    private final TickThrottle worldQueryThrottle;
    private int defeatCount;
    private final Set<NotableBiome> seenBiomes = EnumSet.noneOf(NotableBiome.class);
    private final Set<NotableStructure> foundStructures = EnumSet.noneOf(NotableStructure.class);
    private final Set<ResourceLocation> discoveredOres = new HashSet<>();
    private long undergroundSinceTick = -1L;
    private int deepestYThisTrip;
    private boolean undergroundExtendedBarked;
    private final List<PendingSpeech> pendingSpeeches = new ArrayList<>(2);

    private record PendingSpeech(DialogueCategory category, String line, long fireAtTick, boolean bubbleOnly) {}

    private static final EntityDataAccessor<Boolean> DATA_LANTERN_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Boolean> DATA_ARMOR_HIDDEN_HEAD =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ARMOR_HIDDEN_CHEST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ARMOR_HIDDEN_LEGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ARMOR_HIDDEN_FEET =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Optional<BlockPos>> DATA_HOME_POS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Integer> DATA_HOME_RADIUS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DEFEND_HOME =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CROP_FARMING =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ANIMAL_GATHERING =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ASSIST_STRANGERS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RETALIATE_AGAINST_PLAYERS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int MIN_HOME_RADIUS = CompanionRadiusLimits.MIN_HOME_RADIUS;
    public static final int MAX_HOME_RADIUS = CompanionRadiusLimits.MAX_HOME_RADIUS;
    private static final int DEFAULT_HOME_RADIUS = 16;

    private static final EntityDataAccessor<Integer> DATA_WORK_RADIUS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    public static final int MIN_WORK_RADIUS = CompanionRadiusLimits.MIN_WORK_RADIUS;
    public static final int MAX_WORK_RADIUS = CompanionRadiusLimits.MAX_WORK_RADIUS;
    private static final int DEFAULT_WORK_RADIUS = 32;

    private static final EntityDataAccessor<Boolean> DATA_WORK_JOB_RUNNING =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SPARS_ON_ITS_OWN =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_BREAKS_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_BREAK_DURATION_TICKS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_BREAK_ENDS_AT_TICK =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.LONG);
    public static final int MIN_BREAK_DURATION_TICKS = 600;
    public static final int MAX_BREAK_DURATION_TICKS = 3600;
    public static final int BREAK_DURATION_STEP_TICKS = 600;
    private static final int DEFAULT_BREAK_DURATION_TICKS = 1800;

    private static final EntityDataAccessor<Integer> DATA_JOB_TIMER_TICKS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    public static final int[] JOB_TIMER_STEP_TICKS = {6000, 12000, 18000, 36000};
    private static final int DEFAULT_JOB_TIMER_TICKS = 18000;

    @Nullable
    private ResourceKey<Level> homeDimension;

    private static final EntityDataAccessor<Integer> DATA_WANDER_RADIUS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final int DEFAULT_WANDER_RADIUS = 24;

    @Nullable
    private BlockPos wanderAnchor;

    public static final int STAY_GUARD_RADIUS = 16;
    private static final double STAY_GUARD_RADIUS_SQR = (double) STAY_GUARD_RADIUS * STAY_GUARD_RADIUS;
    private static final double AT_STAY_POST_DISTANCE_SQR = 1.0D;
    private static final double ON_A_SPARRING_PAD_DISTANCE_SQR = 0.4D * 0.4D;
    private static final double BED_REACH = 1.0D;

    @Nullable
    private BlockPos stayPost;
    private Vec3 stayPostCenter = Vec3.ZERO;

    private static final EntityDataAccessor<Boolean> DATA_WORK_MINING_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WORK_FISHING_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WORK_FARMING_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WORK_HUSBANDRY_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WORK_WOOD_CUTTING_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WORK_COOKING_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WORK_SMELTING_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WORK_CRAFTING_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WORK_COURIER_ENABLED =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<String> DATA_WORK_JOB_TIERS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    public static final int MIN_JOB_TIER = 1;
    public static final int MAX_JOB_TIER = 4;
    public static final int DEFAULT_JOB_TIER = 3;

    private static final EntityDataAccessor<String> DATA_WORK_MINING_SETTINGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_FISHING_SETTINGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_FARMING_SETTINGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_HUSBANDRY_SETTINGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_WOOD_CUTTING_SETTINGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_COOKING_SETTINGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_SMELTING_SETTINGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_CRAFTING_SETTINGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_COURIER_SETTINGS =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);

    private static final EntityDataAccessor<String> DATA_WORK_MINING_WHITELIST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_MINING_BLACKLIST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_FARMING_WHITELIST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_FARMING_BLACKLIST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_WOOD_CUTTING_WHITELIST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_WOOD_CUTTING_BLACKLIST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_COOKING_WHITELIST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_SMELTING_WHITELIST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_WORK_CRAFTING_WHITELIST =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_SPARRING_RECORD =
            SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);

    private static final String DEFAULT_WORK_SETTINGS_TWO_SLIDERS = "0;2,2;";
    private static final String DEFAULT_WORK_SETTINGS_HUSBANDRY = "0;2,2,2;true,true,true,true";

    public CompanionEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        this.moveControl = new CompanionMoveControl(this);
        this.setPathfindingMalus(PathType.RAIL, RailTracks.COST_OF_A_STEP_ON_A_TRACK);
        this.setPathfindingMalus(PathType.UNPASSABLE_RAIL, RailTracks.COST_OF_A_STEP_ON_A_TRACK);
        this.barkThrottle = new TickThrottle(this.getId() % BARK_COOLDOWN_TICKS);
        this.callbackThrottle = new TickThrottle(this.getId() % CALLBACK_COOLDOWN_TICKS);
        this.chatThrottle = new TickThrottle(this.getId() % CHAT_COOLDOWN_TICKS);
        this.banterThrottle = new TickThrottle(this.getId() % BANTER_COOLDOWN_TICKS);
        this.worldQueryThrottle = new TickThrottle(this.getId() % WORLD_QUERY_COOLDOWN_TICKS);
    }

    public SimpleContainer getInventory() {
        return this.inventory;
    }

    public SimpleContainer getAnimalTagSlot() {
        return this.animalTagSlot;
    }

    public ItemStack getEquippedAnimalTag() {
        return this.animalTagSlot.getItem(0);
    }

    @Nullable
    public UUID getAnimalCopyId() {
        return this.animalCopyId;
    }

    public void setAnimalCopyId(@Nullable UUID copyId) {
        this.animalCopyId = copyId;
    }

    public long getAnimalCopyReturnsAt() {
        return this.animalCopyReturnsAt;
    }

    public void setAnimalCopyReturnsAt(long gameTime) {
        this.animalCopyReturnsAt = gameTime;
    }

    public void returnAnimalTag(@Nullable Player recipient) {
        ItemStack tag = this.animalTagSlot.removeItemNoUpdate(0);
        if (tag.isEmpty()) {
            return;
        }
        if (recipient != null) {
            ItemHandlerHelper.giveItemToPlayer(recipient, tag);
            return;
        }
        ItemStack leftover = this.inventory.addItem(tag);
        if (!leftover.isEmpty() && !this.level().isClientSide) {
            this.spawnAtLocation(leftover);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.ATTACK_DAMAGE, BASE_ATTACK_DAMAGE)

                .add(Attributes.FOLLOW_RANGE, 64.0D)

                .add(Attributes.ATTACK_SPEED)
                .add(Attributes.SWEEPING_DAMAGE_RATIO)
                .add(Attributes.ENTITY_INTERACTION_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MODE, CompanionMode.WANDER.ordinal());

        builder.define(DATA_STANCE, CombatStance.REACTIVE.ordinal());

        builder.define(DATA_PROFILE, CombatProfile.MELEE.ordinal());
        builder.define(DATA_TETHER_DISTANCE, TetherDistance.DEFAULT.ordinal());
        builder.define(DATA_LOW_HEALTH_RESPONSE, LowHealthResponse.RETREAT_TO_HEAL.ordinal());
        builder.define(DATA_FOOD_AT_HAND, FoodAtHand.DEFAULT.ordinal());
        builder.define(DATA_DODGE_STYLE, DodgeStyle.NONE.ordinal());
        builder.define(DATA_GUARD_STYLE, GuardStyle.NONE.ordinal());
        builder.define(DATA_PASSIVE, CompanionPassive.NONE.ordinal());
        builder.define(DATA_GUARDING_WITH_ITS_WEAPON, false);
        builder.define(DATA_ATTENTIVENESS, Attentiveness.NORMAL.ordinal());
        builder.define(DATA_ENGAGED, false);
        builder.define(DATA_MANA_PERCENT, SpellcastingIntegration.NO_MANA_PERCENT);
        builder.define(DATA_STAMINA_PERCENT, StaminaStrip.NO_STAMINA_PERCENT);
        builder.define(DATA_SKIN_ID, "");
        builder.define(DATA_SKIN_URL, "");
        builder.define(DATA_SKIN_URL_SLIM, false);
        builder.define(DATA_AUTO_SKIN_ENABLED, false);
        builder.define(DATA_PERSONALITY_ID, "");
        builder.define(DATA_GIFT_AFFINITIES, "");
        builder.define(DATA_PERSONALITY_BIO, "");
        builder.define(DATA_CUSTOM_BIO, "");
        builder.define(DATA_OWNER_RELATIONSHIP_TIER, RelationshipTier.STRANGER.ordinal());
        builder.define(DATA_LANTERN_ENABLED, false);
        builder.define(DATA_ARMOR_HIDDEN_HEAD, false);
        builder.define(DATA_ARMOR_HIDDEN_CHEST, false);
        builder.define(DATA_ARMOR_HIDDEN_LEGS, false);
        builder.define(DATA_ARMOR_HIDDEN_FEET, false);
        builder.define(DATA_HOME_POS, Optional.empty());
        builder.define(DATA_HOME_RADIUS, DEFAULT_HOME_RADIUS);
        builder.define(DATA_WORK_RADIUS, DEFAULT_WORK_RADIUS);
        builder.define(DATA_BREAKS_ENABLED, true);
        builder.define(DATA_SPARS_ON_ITS_OWN, true);
        builder.define(DATA_WORK_JOB_RUNNING, false);
        builder.define(DATA_BREAK_DURATION_TICKS, DEFAULT_BREAK_DURATION_TICKS);
        builder.define(DATA_BREAK_ENDS_AT_TICK, 0L);
        builder.define(DATA_JOB_TIMER_TICKS, DEFAULT_JOB_TIMER_TICKS);
        builder.define(DATA_WANDER_RADIUS, DEFAULT_WANDER_RADIUS);
        builder.define(DATA_DEFEND_HOME, false);
        builder.define(DATA_CROP_FARMING, false);
        builder.define(DATA_ANIMAL_GATHERING, false);
        builder.define(DATA_ASSIST_STRANGERS, false);
        builder.define(DATA_RETALIATE_AGAINST_PLAYERS, true);

        builder.define(DATA_WORK_MINING_ENABLED, false);
        builder.define(DATA_WORK_FISHING_ENABLED, false);
        builder.define(DATA_WORK_FARMING_ENABLED, false);
        builder.define(DATA_WORK_HUSBANDRY_ENABLED, false);
        builder.define(DATA_WORK_WOOD_CUTTING_ENABLED, false);
        builder.define(DATA_WORK_COOKING_ENABLED, false);
        builder.define(DATA_WORK_SMELTING_ENABLED, false);
        builder.define(DATA_WORK_CRAFTING_ENABLED, false);
        builder.define(DATA_WORK_COURIER_ENABLED, false);
        builder.define(DATA_WORK_JOB_TIERS, "");
        builder.define(DATA_WORK_MINING_SETTINGS, DEFAULT_WORK_SETTINGS_TWO_SLIDERS);
        builder.define(DATA_WORK_FISHING_SETTINGS, DEFAULT_WORK_SETTINGS_TWO_SLIDERS);
        builder.define(DATA_WORK_FARMING_SETTINGS, DEFAULT_WORK_SETTINGS_TWO_SLIDERS);
        builder.define(DATA_WORK_HUSBANDRY_SETTINGS, DEFAULT_WORK_SETTINGS_HUSBANDRY);
        builder.define(DATA_WORK_WOOD_CUTTING_SETTINGS, DEFAULT_WORK_SETTINGS_TWO_SLIDERS);
        builder.define(DATA_WORK_COOKING_SETTINGS, DEFAULT_WORK_SETTINGS_TWO_SLIDERS);
        builder.define(DATA_WORK_SMELTING_SETTINGS, DEFAULT_WORK_SETTINGS_TWO_SLIDERS);
        builder.define(DATA_WORK_CRAFTING_SETTINGS, DEFAULT_WORK_SETTINGS_TWO_SLIDERS);
        builder.define(DATA_WORK_COURIER_SETTINGS, DEFAULT_WORK_SETTINGS_TWO_SLIDERS);
        builder.define(DATA_WORK_MINING_WHITELIST, "");
        builder.define(DATA_WORK_MINING_BLACKLIST, "");
        builder.define(DATA_WORK_FARMING_WHITELIST, "");
        builder.define(DATA_WORK_FARMING_BLACKLIST, "");
        builder.define(DATA_WORK_WOOD_CUTTING_WHITELIST, "");
        builder.define(DATA_WORK_WOOD_CUTTING_BLACKLIST, "");
        builder.define(DATA_WORK_COOKING_WHITELIST, "");
        builder.define(DATA_WORK_SMELTING_WHITELIST, "");
        builder.define(DATA_WORK_CRAFTING_WHITELIST, "");
        builder.define(DATA_SPARRING_RECORD, "");
    }

    public CompanionMode getMode() {
        int ordinal = this.entityData.get(DATA_MODE);
        CompanionMode[] modes = CompanionMode.values();
        return ordinal >= 0 && ordinal < modes.length ? modes[ordinal] : CompanionMode.WANDER;
    }

    public void holdAt(BlockPos post) {
        this.setMode(CompanionMode.STAY);
        this.setStayPost(post);
    }

    public void setMode(CompanionMode mode) {
        if (this.isAwayRecovering() || !this.sparring.letsTheModeChange()) {
            return;
        }
        this.ownerAbsence.forget();
        this.entityData.set(DATA_MODE, mode.ordinal());
        this.attackOrder.clear();
        this.mineOrder.clear();

        this.setOrderedToSit(mode == CompanionMode.STAY);
        this.setStayPost(mode == CompanionMode.STAY ? this.blockPosition() : null);

        if (mode == CompanionMode.WANDER) {
            this.wanderAnchor = this.blockPosition();
        }
        CompanionRegistry.refresh(this);
    }

    public boolean followsAgainWhenTheOwnerReturns() {
        return this.ownerAbsence.followsAgainWhenTheOwnerReturns();
    }

    private void respondToTheOwnerBeingAway() {
        UUID ownerId = this.getOwnerUUID();
        MinecraftServer server = this.getServer();
        if (ownerId == null || server == null) {
            return;
        }
        boolean ownerOnTheServer = server.getPlayerList().getPlayer(ownerId) != null;
        OwnerAbsence.Response response = OwnerAbsence.responseTo(
                this.getMode(),
                ownerOnTheServer,
                this.ownerAbsence.followsAgainWhenTheOwnerReturns(),
                this.standsWithinWorkRadiusOfHome(),
                this.onGround() || this.isInWaterOrBubble());
        switch (response) {
            case GO_HOME -> this.waitForTheOwnerIn(CompanionMode.HOME);
            case HOLD_POSITION -> this.waitForTheOwnerIn(CompanionMode.STAY);
            case FOLLOW_AGAIN -> this.followTheReturnedOwner(server, ownerId);
            case KEEP_MODE -> { }
        }
    }

    private boolean standsWithinWorkRadiusOfHome() {
        Optional<BlockPos> home = this.getHomePos();
        int workRadius = this.getWorkRadius();
        return home.isPresent()
                && this.level().dimension().equals(this.homeDimension)
                && home.get().distSqr(this.blockPosition()) <= (double) workRadius * workRadius;
    }

    private void waitForTheOwnerIn(CompanionMode mode) {
        this.setMode(mode);
        this.ownerAbsence.rememberToFollowAgain();
        if (DebugSettings.hasPathDebugViewers()) {
            Dropzone.LOGGER.info("[dropzone-follow] {} owner is not on the server, waiting in mode {}", this.getUUID(), mode);
        }
    }

    private void followTheReturnedOwner(MinecraftServer server, UUID ownerId) {
        this.ownerAbsence.forget();
        boolean roomInTheParty = CompanionParty.hasRoomFor(server, ownerId, this.getUUID());
        if (roomInTheParty) {
            this.setMode(CompanionMode.FOLLOW);
        }
        if (DebugSettings.hasPathDebugViewers()) {
            Dropzone.LOGGER.info("[dropzone-follow] {} owner is back on the server, following again: {}", this.getUUID(), roomInTheParty);
        }
    }

    public Optional<BlockPos> getStayPost() {
        return Optional.ofNullable(this.stayPost);
    }

    private void setStayPost(@Nullable BlockPos post) {
        this.stayPost = post;
        this.stayPostCenter = post == null ? Vec3.ZERO : new Vec3(post.getX() + 0.5D, post.getY(), post.getZ() + 0.5D);
    }

    public Vec3 stayPostCenter() {
        return this.stayPost != null ? this.stayPostCenter : this.position();
    }

    public boolean isAtStayPost() {
        double near = this.sparring.isEnlisted() ? ON_A_SPARRING_PAD_DISTANCE_SQR : AT_STAY_POST_DISTANCE_SQR;
        return this.stayPost == null || this.position().distanceToSqr(this.stayPostCenter()) <= near;
    }

    public boolean isWithinStayGuardRadius(Entity entity) {
        if (this.sparring.isEnlisted()) {
            return this.sparring.isInsideTheRing(entity);
        }
        return this.getMode() != CompanionMode.STAY
                || this.stayPost == null
                || entity.position().distanceToSqr(this.stayPostCenter()) <= STAY_GUARD_RADIUS_SQR;
    }

    public boolean hasEngageableTarget() {
        LivingEntity target = this.getTarget();
        return target != null && target.isAlive() && this.isWithinStayGuardRadius(target);
    }

    public boolean shouldKeepSittingAtPost() {
        return this.isAtStayPost() && !this.hasEngageableTarget() && !CompanionHealthEatingGoal.wantsToStartHealing(this);
    }

    public boolean wantsToReturnToPost() {
        return this.getMode() == CompanionMode.STAY
                && this.stayPost != null
                && !this.isAtStayPost()
                && !this.hasEngageableTarget();
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !this.isAllyPlayer(target)
                && SparringEngagement.mayTarget(this, target)
                && super.canAttack(target)
                && this.isWithinStayGuardRadius(target);
    }

    public void resyncMode() {
        this.entityData.set(DATA_MODE, this.entityData.get(DATA_MODE), true);
    }

    public CombatStance getStance() {
        int ordinal = this.entityData.get(DATA_STANCE);
        CombatStance[] stances = CombatStance.values();
        return ordinal >= 0 && ordinal < stances.length ? stances[ordinal] : CombatStance.REACTIVE;
    }

    public RelationshipTier getDisplayedRelationshipTier() {
        int ordinal = this.entityData.get(DATA_OWNER_RELATIONSHIP_TIER);
        RelationshipTier[] tiers = RelationshipTier.values();
        return ordinal >= 0 && ordinal < tiers.length ? tiers[ordinal] : RelationshipTier.STRANGER;
    }

    public void setStance(CombatStance stance) {
        this.entityData.set(DATA_STANCE, stance.ordinal());
        if (stance == CombatStance.PASSIVE) {
            this.setTarget(null);
            this.setAggressive(false);
            this.getNavigation().stop();
        }
    }

    public LowHealthResponse getLowHealthResponse() {
        int ordinal = this.entityData.get(DATA_LOW_HEALTH_RESPONSE);
        LowHealthResponse[] responses = LowHealthResponse.values();
        return ordinal >= 0 && ordinal < responses.length ? responses[ordinal] : LowHealthResponse.RETREAT_TO_HEAL;
    }

    public void setLowHealthResponse(LowHealthResponse response) {
        this.entityData.set(DATA_LOW_HEALTH_RESPONSE, response.ordinal());
    }

    public DodgeStyle getDodgeStyle() {
        int ordinal = this.entityData.get(DATA_DODGE_STYLE);
        DodgeStyle[] styles = DodgeStyle.values();
        return ordinal >= 0 && ordinal < styles.length ? styles[ordinal] : DodgeStyle.NONE;
    }

    public void setDodgeStyle(DodgeStyle style) {
        this.entityData.set(DATA_DODGE_STYLE, style.ordinal());
    }

    public GuardStyle getGuardStyle() {
        int ordinal = this.entityData.get(DATA_GUARD_STYLE);
        GuardStyle[] styles = GuardStyle.values();
        return ordinal >= 0 && ordinal < styles.length ? styles[ordinal] : GuardStyle.NONE;
    }

    public void setGuardStyle(GuardStyle style) {
        this.entityData.set(DATA_GUARD_STYLE, style.ordinal());
    }

    public CompanionPassive getPassive() {
        int ordinal = this.entityData.get(DATA_PASSIVE);
        CompanionPassive[] passives = CompanionPassive.values();
        return ordinal >= 0 && ordinal < passives.length ? passives[ordinal] : CompanionPassive.NONE;
    }

    public void setPassive(CompanionPassive passive) {
        this.entityData.set(DATA_PASSIVE, passive.ordinal());
    }

    private boolean heldStillByItsBody;

    public void setHeldStillByItsBody(boolean held) {
        this.heldStillByItsBody = held;
    }

    public boolean isGuardingWithItsWeapon() {
        return this.entityData.get(DATA_GUARDING_WITH_ITS_WEAPON);
    }

    public void setGuardingWithItsWeapon(boolean guarding) {
        if (this.isGuardingWithItsWeapon() != guarding) {
            this.entityData.set(DATA_GUARDING_WITH_ITS_WEAPON, guarding);
        }
    }

    public Attentiveness getAttentiveness() {
        int ordinal = this.entityData.get(DATA_ATTENTIVENESS);
        Attentiveness[] levels = Attentiveness.values();
        return ordinal >= 0 && ordinal < levels.length ? levels[ordinal] : Attentiveness.NORMAL;
    }

    public void setAttentiveness(Attentiveness attentiveness) {
        this.entityData.set(DATA_ATTENTIVENESS, attentiveness.ordinal());
    }

    public boolean isEngaged() {
        return this.entityData.get(DATA_ENGAGED);
    }

    public int getManaPercent() {
        return this.entityData.get(DATA_MANA_PERCENT);
    }

    public int getStaminaPercent() {
        return this.entityData.get(DATA_STAMINA_PERCENT);
    }

    public void setStaminaPercent(int percent) {
        this.entityData.set(DATA_STAMINA_PERCENT, percent);
    }

    private void syncEngagedState() {
        LivingEntity target = this.getTarget();
        this.entityData.set(DATA_ENGAGED, target != null && target.isAlive());
    }

    public void syncManaDisplay() {
        this.entityData.set(DATA_MANA_PERCENT, CompanionSpells.manaPercent(this));
    }

    public static final float RETREAT_HEALTH_FRACTION = 0.35F;

    public boolean isBelowRetreatHealth() {
        return this.getHealth() < this.getMaxHealth() * RETREAT_HEALTH_FRACTION;
    }

    private final CompanionAttackOrder attackOrder = new CompanionAttackOrder();
    private final CompanionMineOrder mineOrder = new CompanionMineOrder();

    public CompanionMineOrder mineOrder() {
        return this.mineOrder;
    }

    public boolean isOnOrderedErrand() {
        long now = this.level().getGameTime();
        return this.attackOrder.isActive(now) || (this.mineOrder.isActive(now) && this.hasToolType(PickaxeItem.class));
    }

    public void dropTheCurrentTaskForANewOrder() {
        this.attackOrder.clear();
        this.mineOrder.clear();
        this.setTarget(null);
        this.getNavigation().stop();
    }

    public CompanionAttackOrder attackOrder() {
        return this.attackOrder;
    }

    private final OwnerStrikeMemory ownerStrikes = new OwnerStrikeMemory();

    public OwnerStrikeMemory ownerStrikes() {
        return this.ownerStrikes;
    }

    private boolean emergencyRetreating;

    public boolean isEmergencyRetreating() {
        return this.emergencyRetreating;
    }

    public void setEmergencyRetreating(boolean emergencyRetreating) {
        this.emergencyRetreating = emergencyRetreating;
    }

    private boolean fightingLastStand;

    public boolean isFightingLastStand() {
        return this.fightingLastStand;
    }

    public void setFightingLastStand(boolean fightingLastStand) {
        this.fightingLastStand = fightingLastStand;
    }

    public boolean hasHealingItemInHotbar() {
        return this.findBestHealingItemSlot() >= 0;
    }

    public CombatProfile getProfile() {
        CombatProfile stored = this.getStoredProfile();
        return stored.castsSpells() && !CompanionSpells.isPresent() ? CombatProfile.ADAPTIVE : stored;
    }

    private static final CombatProfile[] PROFILES = CombatProfile.values();

    private CombatProfile getStoredProfile() {
        int ordinal = this.entityData.get(DATA_PROFILE);
        return ordinal >= 0 && ordinal < PROFILES.length ? PROFILES[ordinal] : CombatProfile.MELEE;
    }

    public void setProfile(CombatProfile profile) {
        this.entityData.set(DATA_PROFILE, profile.ordinal());
    }

    public TetherDistance getTetherDistance() {
        int ordinal = this.entityData.get(DATA_TETHER_DISTANCE);
        TetherDistance[] values = TetherDistance.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : TetherDistance.DEFAULT;
    }

    public void setTetherDistance(TetherDistance tetherDistance) {
        this.entityData.set(DATA_TETHER_DISTANCE, tetherDistance.ordinal());
    }

    public FoodAtHand getFoodAtHand() {
        int ordinal = this.entityData.get(DATA_FOOD_AT_HAND);
        FoodAtHand[] values = FoodAtHand.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : FoodAtHand.DEFAULT;
    }

    public void setFoodAtHand(FoodAtHand foodAtHand) {
        this.entityData.set(DATA_FOOD_AT_HAND, foodAtHand.ordinal());
    }

    public Optional<FormationSlot> getManualFormationSlot() {
        return Optional.ofNullable(this.manualFormationSlot);
    }

    public void setManualFormationSlot(@Nullable FormationSlot slot) {
        this.manualFormationSlot = slot;
    }

    public static final double FARTHEST_A_TELEPORT_LANDS_FROM_THE_OWNER = 4.5D;
    private boolean lastTeleportToOwnerFailed = true;

    @Override
    public void tryToTeleportToOwner() {
        LivingEntity owner = this.getOwner();
        if (owner != null && FormationResolver.teleportToSlot(this, owner)) {
            this.lastTeleportToOwnerFailed = false;
            return;
        }
        if (owner != null && DangerZones.isWithin(owner, FARTHEST_A_TELEPORT_LANDS_FROM_THE_OWNER)) {
            this.lastTeleportToOwnerFailed = !this.landBesideClearOfDangerZones(owner);
            return;
        }
        super.tryToTeleportToOwner();
        this.lastTeleportToOwnerFailed = this.shouldTryTeleportToOwner();
    }

    public boolean lastTeleportToOwnerFailed() {
        return this.lastTeleportToOwnerFailed;
    }

    private boolean landBesideClearOfDangerZones(LivingEntity owner) {
        Optional<HomePositioning.StandingSpot> spot = HomePositioning.standingSpotBeside(this.level(), this, owner.blockPosition());
        if (spot.isEmpty()) {
            return false;
        }
        Vec3 landing = spot.get().position();
        this.moveTo(landing.x, landing.y, landing.z, this.getYRot(), this.getXRot());
        this.navigation.stop();
        return true;
    }

    @Override
    public boolean shouldTryTeleportToOwner() {
        LivingEntity owner = this.getOwner();
        if (this.isOnOrderedErrand()) {
            return false;
        }
        double threshold = this.getTetherDistance().blocks();
        return owner != null && this.distanceToSqr(owner) >= threshold * threshold;
    }

    public String getSkinId() {
        return this.entityData.get(DATA_SKIN_ID);
    }

    public void setSkinId(String skinId) {
        this.entityData.set(DATA_SKIN_ID, skinId.length() <= MAX_SKIN_ID_LENGTH
                ? skinId
                : skinId.substring(0, MAX_SKIN_ID_LENGTH));
    }

    public String getPersonalityId() {
        return this.entityData.get(DATA_PERSONALITY_ID);
    }

    public void setPersonalityId(String personalityId) {
        this.setPersonalityIdForDisplay(personalityId);
        this.resolvePersonality().ifPresentOrElse(this::syncPersonalityDerivedData, () -> {
            this.entityData.set(DATA_GIFT_AFFINITIES, "");
            this.entityData.set(DATA_PERSONALITY_BIO, "");
        });
    }

    public void setPersonalityIdForDisplay(String personalityId) {
        this.entityData.set(DATA_PERSONALITY_ID, personalityId.length() <= MAX_PERSONALITY_ID_LENGTH
                ? personalityId
                : personalityId.substring(0, MAX_PERSONALITY_ID_LENGTH));
    }

    public Optional<PersonalityDefinition> resolvePersonality() {
        String id = this.getPersonalityId();
        if (id.isEmpty()) {
            return Optional.empty();
        }
        ResourceLocation location = ResourceLocation.tryParse(id);
        return location == null ? Optional.empty() : PersonalityRegistry.get(location);
    }

    public String getBio() {
        String custom = this.entityData.get(DATA_CUSTOM_BIO);
        return !custom.isEmpty() ? custom : this.entityData.get(DATA_PERSONALITY_BIO);
    }

    public void setCustomBio(String bio) {
        this.entityData.set(DATA_CUSTOM_BIO, bio.length() <= MAX_BIO_LENGTH ? bio : bio.substring(0, MAX_BIO_LENGTH));
    }

    private void syncPersonalityDerivedData(PersonalityDefinition personality) {
        this.syncGiftAffinities(personality);
        String bio = personality.bio();
        this.entityData.set(DATA_PERSONALITY_BIO, bio.length() <= MAX_BIO_LENGTH ? bio : bio.substring(0, MAX_BIO_LENGTH));
    }

    private void syncGiftAffinities(PersonalityDefinition personality) {
        StringBuilder encoded = new StringBuilder();
        for (GiftCategory category : GiftCategory.values()) {
            if (encoded.length() > 0) {
                encoded.append(',');
            }
            encoded.append(category.name()).append(':').append(personality.affinityFor(category).name());
        }
        this.entityData.set(DATA_GIFT_AFFINITIES, encoded.toString());
    }

    public Map<GiftCategory, GiftAffinity> getDisplayableGiftAffinities() {
        Map<GiftCategory, GiftAffinity> result = new EnumMap<>(GiftCategory.class);
        for (String entry : this.entityData.get(DATA_GIFT_AFFINITIES).split(",")) {
            int separator = entry.indexOf(':');
            if (separator < 0) {
                continue;
            }
            try {
                GiftCategory category = GiftCategory.valueOf(entry.substring(0, separator));
                GiftAffinity affinity = GiftAffinity.valueOf(entry.substring(separator + 1));
                result.put(category, affinity);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return result;
    }

    public Optional<String> speakLine(Player player, DialogueCategory category, String triggerKey) {
        return this.speakLine(player, category, triggerKey, "");
    }

    public Optional<String> speakLine(Player player, DialogueCategory category, String triggerKey, String detail) {
        RelationshipTier tier = this.getRelationship(player.getUUID()).tier();
        return this.speakLineAtTier(category, triggerKey, detail, tier);
    }

    public Optional<String> speakLineAtTier(DialogueCategory category, String triggerKey, String detail, RelationshipTier tier) {
        return this.speakLineAtTier(category, triggerKey, detail, tier, -1L);
    }

    private Optional<String> speakLineAtTier(DialogueCategory category, String triggerKey, String detail, RelationshipTier tier, long explicitDelayTicks) {
        if (this.isAwayRecovering()) {
            return Optional.empty();
        }
        Optional<String> line = this.chooseLine(triggerKey, detail, tier);
        if (line.isEmpty()) {
            return Optional.empty();
        }
        long delayTicks = explicitDelayTicks >= 0 ? explicitDelayTicks : this.defaultResponseDelayTicks(category);
        this.scheduleOrSpeak(category, line.get(), delayTicks, false);
        return line;
    }

    Optional<String> chooseNoticeLine(RelationshipTier tier, String triggerKey, String detail) {
        return this.chooseLine(triggerKey, detail, tier);
    }

    void deliverNoticeLine(String line, boolean alsoToChat) {
        this.scheduleOrSpeak(DialogueCategory.NOTICING, line, this.defaultResponseDelayTicks(DialogueCategory.NOTICING), !alsoToChat);
    }

    private Optional<String> chooseLine(String triggerKey, String detail, RelationshipTier tier) {
        Optional<String> raw = this.pickRawLine(triggerKey, tier);
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        String line = raw.get();
        if (!detail.isEmpty()) {
            try {
                line = DialogueDetail.format(line, triggerKey, detail);
            } catch (IllegalFormatException e) {
                Dropzone.LOGGER.warn("Personality dialogue line for trigger '{}' is not a valid format string for detail '{}', speaking it unsubstituted: {}", triggerKey, detail, line);
            }
        }
        return Optional.of(line);
    }

    private Optional<String> pickRawLine(String triggerKey, RelationshipTier tier) {
        PersonalityDefinition personality = this.resolvePersonality().orElseGet(() -> {
            List<Map.Entry<ResourceLocation, PersonalityDefinition>> candidates = List.copyOf(PersonalityRegistry.all().entrySet());
            if (candidates.isEmpty()) {
                return null;
            }
            Map.Entry<ResourceLocation, PersonalityDefinition> chosen = candidates.get(this.getRandom().nextInt(candidates.size()));
            this.setPersonalityId(chosen.getKey().toString());
            return chosen.getValue();
        });
        if (personality == null) {
            return Optional.empty();
        }
        List<String> lines = personality.linesFor(triggerKey, tier);
        if (lines.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(this.lineMemory.pick(triggerKey + "@" + tier.name(), lines, this.getRandom()::nextInt));
    }

    Optional<String> speakTopicLine(String poolKey, RelationshipTier tier, long explicitDelayTicks, Object... args) {
        if (this.isAwayRecovering()) {
            return Optional.empty();
        }
        Optional<String> raw = this.pickRawLine(poolKey, tier);
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        String line = raw.get();
        try {
            line = String.format(line, args);
        } catch (IllegalFormatException e) {
            Dropzone.LOGGER.warn("Personality dialogue line for trigger '{}' is not a valid format string, speaking it unsubstituted: {}", poolKey, line);
        }
        long delayTicks = explicitDelayTicks >= 0 ? explicitDelayTicks : this.defaultResponseDelayTicks(DialogueCategory.BANTER);
        this.scheduleOrSpeak(DialogueCategory.BANTER, line, delayTicks, false);
        return Optional.of(line);
    }

    boolean hasLinesFor(String triggerKey, RelationshipTier tier) {
        return this.resolvePersonality().map(personality -> !personality.linesFor(triggerKey, tier).isEmpty()).orElse(true);
    }

    boolean passesChattinessRoll(String dialogueWeightKey) {
        double chattiness = this.resolvePersonality().map(PersonalityDefinition::chattiness).orElse(1.0);
        return this.getRandom().nextDouble() < chattiness * this.growthRuntime.active().dialogueWeight(dialogueWeightKey);
    }

    boolean tryConsumeBanterThrottle() {
        return this.banterThrottle.ready(this.level().getGameTime(), BANTER_COOLDOWN_TICKS);
    }

    private long defaultResponseDelayTicks(DialogueCategory category) {
        return switch (category) {
            case CHAT_RESPONSE, COMMAND_ACKNOWLEDGMENT, BANTER ->
                    RESPONSE_DELAY_MIN_TICKS + this.getRandom().nextInt(RESPONSE_DELAY_MAX_TICKS - RESPONSE_DELAY_MIN_TICKS + 1);
            case NOTICING ->
                    NOTICE_DELAY_MIN_TICKS + this.getRandom().nextInt(NOTICE_DELAY_MAX_TICKS - NOTICE_DELAY_MIN_TICKS + 1);
            case EVENT_BARK, MEMORY_CALLBACK, UNGATED -> 0L;
        };
    }

    private void scheduleOrSpeak(DialogueCategory category, String line, long delayTicks, boolean bubbleOnly) {
        if (this.isAwayRecovering()) {
            return;
        }
        if (delayTicks <= 0) {
            this.broadcastDialogueToNearbyPlayers(category, line, bubbleOnly);
            return;
        }
        this.pendingSpeeches.add(new PendingSpeech(category, line, this.level().getGameTime() + delayTicks, bubbleOnly));
    }

    public int pendingSpeechCount() {
        return this.pendingSpeeches.size();
    }

    public void tickPendingSpeech(long gameTime) {
        if (this.pendingSpeeches.isEmpty() || this.isSleeping()) {
            return;
        }
        Iterator<PendingSpeech> iterator = this.pendingSpeeches.iterator();
        while (iterator.hasNext()) {
            PendingSpeech pending = iterator.next();
            if (gameTime < pending.fireAtTick()) {
                continue;
            }
            this.broadcastDialogueToNearbyPlayers(pending.category(), pending.line(), pending.bubbleOnly());
            iterator.remove();
        }
    }

    private static final double DIALOGUE_HEARING_RANGE = 30.0;

    public boolean isWithinDialogueHearingRange(Entity other) {
        return this.distanceToSqr(other) <= DIALOGUE_HEARING_RANGE * DIALOGUE_HEARING_RANGE;
    }

    public Component formatDialogueMessage(String line) {
        return Component.translatable("chat.type.text", this.getDisplayName(), line);
    }

    private void broadcastDialogueToNearbyPlayers(DialogueCategory category, String line, boolean bubbleOnly) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Component message = this.formatDialogueMessage(line);
        CompanionSpeechPayload speechPayload = new CompanionSpeechPayload(this.getId(), line);
        for (ServerPlayer nearbyPlayer : serverLevel.players()) {
            if (!this.isWithinDialogueHearingRange(nearbyPlayer)) {
                continue;
            }
            if (!ChatConfigRegistry.allows(nearbyPlayer.getUUID(), category, this.getRandom())) {
                continue;
            }
            boolean bubbleAvailable = ChatConfigRegistry.allowsBubble(nearbyPlayer.getUUID())
                    && nearbyPlayer.connection.hasChannel(CompanionSpeechPayload.TYPE);
            DialogueDelivery delivery = DialogueDelivery.of(bubbleOnly, bubbleAvailable);
            if (delivery.chat()) {
                nearbyPlayer.displayClientMessage(message, false);
            }
            if (delivery.bubble()) {
                PacketDistributor.sendToPlayer(nearbyPlayer, speechPayload);
            }
        }
    }

    private static final int GOLDEN_FOOD_GIFT_BONUS_POINTS = 35;
    private final DailyGiftAllowance dailyGiftAllowance = new DailyGiftAllowance();
    private static final float CURRENCY_REWARD_ITEM_CHANCE = 0.33F;

    private void receiveGift(Player player, ItemStack stack, GiftCategory category) {
        GiftAffinity affinity;
        int points;
        boolean eatsItOnTheSpot;

        if (GiftCategoryResolver.isGoldenFood(stack)) {
            affinity = GiftAffinity.LOVED;
            points = GOLDEN_FOOD_GIFT_BONUS_POINTS;
            eatsItOnTheSpot = true;
        } else {
            affinity = category == GiftCategory.FOOD
                    ? this.foodTastes().affinityFor(stack.getItem())
                    : this.resolvePersonality().map(p -> p.affinityFor(category)).orElse(GiftAffinity.NEUTRAL);
            points = affinity.pointDelta();
            eatsItOnTheSpot = category == GiftCategory.FOOD && points > 0;
        }

        long today = DailyGiftAllowance.dayOf(this.level().getDayTime());
        if (points > 0) {
            if (!this.dailyGiftAllowance.hasRoomOn(today)) {
                player.displayClientMessage(Component.translatable("dropzone.message.gift.enough_for_today", this.getDisplayName()), true);
                return;
            }
            this.dailyGiftAllowance.countOneOn(today);
        }

        ItemStack singleUnit = stack.copyWithCount(1);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        if (eatsItOnTheSpot) {
            this.eatAGiftOnTheSpot(singleUnit);
        }
        if (category == GiftCategory.CURRENCY && (affinity == GiftAffinity.LIKED || affinity == GiftAffinity.LOVED)) {
            this.maybeGrantRandomRewardItem();
        }
        this.adjustRelationshipPoints(player.getUUID(), points);
        this.speakLine(player, DialogueCategory.UNGATED, "gift." + affinity.name().toLowerCase(Locale.ROOT));
    }

    private void eatAGiftOnTheSpot(ItemStack singleUnit) {
        FoodProperties food = singleUnit.getFoodProperties(this);
        if (food == null) {
            return;
        }
        this.heal(food.nutrition());
        this.eat(this.level(), singleUnit, food);
    }

    public FoodTastes<Item> foodTastes() {
        GiftAffinity personalityFeelingAboutFood =
                this.getDisplayableGiftAffinities().getOrDefault(GiftCategory.FOOD, GiftAffinity.NEUTRAL);
        return RankedGiftFoods.tastesOf(this.getUUID(), personalityFeelingAboutFood);
    }

    public DailyGiftAllowance dailyGiftAllowance() {
        return this.dailyGiftAllowance;
    }

    private void maybeGrantRandomRewardItem() {
        if (this.getRandom().nextFloat() >= CURRENCY_REWARD_ITEM_CHANCE) {
            return;
        }
        GiftRewardPool.randomRewardItem(this.getRandom()).ifPresent(item -> this.tryBankItemInHotbar(new ItemStack(item)));
    }

    private void tryBankItemInHotbar(ItemStack singleUnit) {
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack existing = this.inventory.getItem(i);
            if (existing.isEmpty()) {
                this.inventory.setItem(i, singleUnit);
                return;
            }
            if (ItemStack.isSameItemSameComponents(existing, singleUnit) && existing.getCount() < existing.getMaxStackSize()) {
                existing.grow(1);
                return;
            }
        }
        Containers.dropItemStack(this.level(), this.getX(), this.getY(), this.getZ(), singleUnit);
    }

    public Optional<String> tryBark(String triggerKey) {
        return this.tryBark(triggerKey, "");
    }

    public Optional<String> tryBark(String triggerKey, String detail) {
        return this.tryAmbientLine(DialogueCategory.EVENT_BARK, triggerKey, triggerKey, detail, this.barkThrottle, BARK_COOLDOWN_TICKS);
    }

    public Optional<String> tryBanter(String rememberKey, String speakKey, String detail) {
        return this.tryAmbientLine(DialogueCategory.BANTER, rememberKey, speakKey, detail, this.banterThrottle, BANTER_COOLDOWN_TICKS);
    }

    private Optional<String> tryAmbientLine(
            DialogueCategory category, String rememberKey, String speakKey, String detail, TickThrottle throttle, long cooldownTicks
    ) {
        if (!this.isTame() || this.level().isClientSide() || this.isSleeping()) {
            return Optional.empty();
        }
        if (!(this.getOwner() instanceof Player owner)) {
            return Optional.empty();
        }
        if (!this.passesChattinessRoll(DialogueWeights.BANTER)) {
            return Optional.empty();
        }
        if (!throttle.ready(this.level().getGameTime(), cooldownTicks)) {
            return Optional.empty();
        }
        Optional<String> spoken = this.speakLine(owner, category, speakKey, detail);
        spoken.ifPresent(line -> this.rememberEvent(owner, rememberKey, detail));
        return spoken;
    }

    private void rememberEvent(Player owner, String triggerKey, String detail) {
        RelationshipData current = this.getRelationship(owner.getUUID());
        RelationshipMemoryEntry entry = new RelationshipMemoryEntry(triggerKey, this.level().getGameTime(), detail);
        this.setRelationship(owner.getUUID(), current.withMemoryEntryAdded(entry));
    }

    public Optional<String> tryMemoryCallback() {
        if (!this.isTame() || this.level().isClientSide() || this.isSleeping()) {
            return Optional.empty();
        }
        if (!(this.getOwner() instanceof Player owner)) {
            return Optional.empty();
        }

        RelationshipData data = this.getRelationship(owner.getUUID());
        long now = this.level().getGameTime();
        RelationshipMemoryEntry chosen = null;
        for (RelationshipMemoryEntry entry : data.memoryLog()) {
            long age = now - entry.gameTime();
            if (age >= CALLBACK_MIN_MEMORY_AGE_TICKS && age <= CALLBACK_MAX_MEMORY_AGE_TICKS) {
                chosen = entry;
                break;
            }
        }
        if (chosen == null) {
            return Optional.empty();
        }

        double callbackChance = this.resolvePersonality().map(PersonalityDefinition::callbackChance).orElse(0.3);
        if (this.getRandom().nextDouble() >= callbackChance) {
            return Optional.empty();
        }
        if (!this.callbackThrottle.ready(now, CALLBACK_COOLDOWN_TICKS)) {
            return Optional.empty();
        }

        this.setRelationship(owner.getUUID(), data.withMemoryEntryRemoved(chosen));
        return this.speakLine(owner, DialogueCategory.MEMORY_CALLBACK, "callback." + chosen.triggerKey(), chosen.detail());
    }

    public Optional<String> tryInitiateBanter() {
        if (!this.isTame() || !(this.level() instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        if (this.getTarget() != null) {
            return Optional.empty();
        }
        if (!(this.getOwner() instanceof Player owner)) {
            return Optional.empty();
        }
        if (owner instanceof ServerPlayer serverOwner) {
            CompanionConversation.Result topical = this.conversation.tryTopic(serverOwner);
            if (topical.handled()) {
                return topical.line();
            }
        }
        ConversationLedger ledger = ConversationBook.of(owner.getUUID());
        if (!ledger.isOpen(serverLevel.getGameTime())) {
            return Optional.empty();
        }
        CompanionEntity partner = this.findBanterPartner(serverLevel, owner);
        if (partner == null) {
            return Optional.empty();
        }
        PersonalityCompatibility compatibility = this.resolvePersonality()
                .flatMap(mine -> partner.resolvePersonality().map(theirs -> PersonalityCompatibility.between(mine, theirs)))
                .orElse(PersonalityCompatibility.NEUTRAL);
        String baseKey = "banter." + compatibility.name().toLowerCase(Locale.ROOT);
        String partnerName = partner.getName().getString();
        Optional<String> spoken = this.tryBanter(baseKey, baseKey + ".open", partnerName);
        spoken.ifPresent(line -> {
            ledger.recordExchange(serverLevel.getGameTime());
            RelationshipTier sharedTier = this.getRelationship(owner.getUUID()).tier();
            long replyDelayTicks = BANTER_REPLY_DELAY_MIN_TICKS
                    + this.getRandom().nextInt(BANTER_REPLY_DELAY_MAX_TICKS - BANTER_REPLY_DELAY_MIN_TICKS + 1);
            partner.speakLineAtTier(DialogueCategory.BANTER, baseKey + ".reply", this.getName().getString(), sharedTier, replyDelayTicks);
        });
        return spoken;
    }

    public Optional<String> tryReactToNearbyCombat() {
        if (!this.isTame() || !(this.level() instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        if (this.getTarget() != null) {
            return Optional.empty();
        }
        if (!(this.getOwner() instanceof Player owner)) {
            return Optional.empty();
        }
        CompanionEntity fightingAlly = this.findFightingAlly(serverLevel, owner);
        if (fightingAlly == null) {
            return Optional.empty();
        }
        return this.tryBark("event.ally_in_combat", fightingAlly.getName().getString());
    }

    @Nullable
    private CompanionEntity findFightingAlly(ServerLevel level, Player owner) {
        AABB area = this.getBoundingBox().inflate(COMBAT_REACTION_RANGE);
        return level.getEntitiesOfClass(CompanionEntity.class, area).stream()
                .filter(other -> other != this)
                .filter(other -> other.isOwnedBy(owner))
                .filter(other -> other.getTarget() instanceof Monster)
                .min(Comparator.comparingDouble(this::distanceToSqr))
                .orElse(null);
    }

    @Nullable
    public CompanionEntity findBanterPartner(ServerLevel level, Player owner) {
        return this.idleOwnedNeighbours(level, owner, BANTER_RANGE)
                .filter(other -> this.getUUID().compareTo(other.getUUID()) < 0)
                .min(Comparator.comparingDouble(this::distanceToSqr))
                .orElse(null);
    }

    List<CompanionEntity> topicNeighbours(ServerLevel level, Player owner) {
        return this.idleOwnedNeighbours(level, owner, TOPIC_RANGE)
                .sorted(Comparator.comparingDouble(this::distanceToSqr))
                .toList();
    }

    private Stream<CompanionEntity> idleOwnedNeighbours(ServerLevel level, Player owner, double range) {
        AABB area = this.getBoundingBox().inflate(range);
        return level.getEntitiesOfClass(CompanionEntity.class, area).stream()
                .filter(other -> other != this)
                .filter(other -> other.isOwnedBy(owner))
                .filter(other -> !other.isSleeping() && !other.isAwayRecovering() && other.getTarget() == null);
    }

    public int getDefeatCount() {
        return this.defeatCount;
    }

    public Optional<DefeatMilestone> incrementDefeatCount() {
        DefeatMilestone before = DefeatMilestone.fromCount(this.defeatCount);
        this.defeatCount++;
        DefeatMilestone after = DefeatMilestone.fromCount(this.defeatCount);
        return after != before ? Optional.of(after) : Optional.empty();
    }

    private final DefeatRecovery defeatRecovery = new DefeatRecovery();
    private final OwnerAbsence ownerAbsence = new OwnerAbsence();
    @Nullable
    private Vec3 positionAtLastServerTick;

    public boolean isAwayRecovering() {
        return this.defeatRecovery.isAway();
    }

    public long summonReadyAt() {
        return this.defeatRecovery.summonReadyAt();
    }

    public void delaySummonUntil(long gameTime) {
        this.defeatRecovery.waitUntil(gameTime);
        CompanionRegistry.refresh(this);
    }

    public void recoverAtHomeAfterDefeat() {
        this.defeatRecovery.recoverAtHome(this.level().getGameTime(), DropzoneServerConfig.summonWaitWithHomeTicks());
        CompanionRegistry.refresh(this);
    }

    public void goAwayToRecover() {
        this.wakeUp(CompanionSleep.WakeCause.TRAVEL);
        this.stopRiding();
        this.ejectPassengers();
        this.dropLeash(true, false);
        this.pendingSpeeches.clear();
        this.dropTheCurrentTaskForANewOrder();
        this.clearFire();
        this.setDeltaMovement(Vec3.ZERO);
        this.resetFallDistance();
        this.liftOutOfTheVoid();
        AnimalCopyKeeper.dismiss(this);
        this.setMode(CompanionMode.STAY);
        this.defeatRecovery.goAway(this.level().getGameTime(), DropzoneServerConfig.summonWaitWithoutHomeTicks());
        CompanionRegistry.refresh(this);
        ClientTrackingRenewal.renew(this);
        this.positionAtLastServerTick = this.position();
    }

    public void returnFromAwayRecovery() {
        this.defeatRecovery.comeBack();
        this.setDeltaMovement(Vec3.ZERO);
        this.resetFallDistance();
        ClientTrackingRenewal.renew(this);
        this.positionAtLastServerTick = this.position();
        CompanionRegistry.refresh(this);
        this.tryBark("event.respawn");
    }

    public void reintroduceToClientsAfterMovingFrom(Vec3 from) {
        ClientTrackingRenewal.renewAfterFarMove(this, from);
        this.positionAtLastServerTick = this.position();
    }

    private void liftOutOfTheVoid() {
        int lowestBuildHeight = this.level().getMinBuildHeight();
        if (this.getY() < lowestBuildHeight) {
            this.setPos(this.getX(), lowestBuildHeight, this.getZ());
        }
    }

    private void reintroduceToClientsAfterAFarMove() {
        Vec3 now = this.position();
        if (this.positionAtLastServerTick != null && ClientTrackingRenewal.isFarMove(this.positionAtLastServerTick, now)) {
            ClientTrackingRenewal.renew(this);
        }
        this.positionAtLastServerTick = now;
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide()) {
            if (this.isAwayRecovering() && this.isAlive()) {
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
            this.reintroduceToClientsAfterAFarMove();
        }
        super.tick();
    }

    @Override
    public boolean broadcastToPlayer(ServerPlayer player) {
        return !this.isAwayRecovering() && super.broadcastToPlayer(player);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (this.isAwayRecovering()) {
            return !source.is(DamageTypes.GENERIC_KILL);
        }
        return super.isInvulnerableTo(source);
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !this.isAwayRecovering() && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean isPickable() {
        return !this.isAwayRecovering() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return !this.isAwayRecovering() && super.isPushable();
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return this.isAwayRecovering() ? PushReaction.IGNORE : super.getPistonPushReaction();
    }

    public boolean hasSeenBiome(NotableBiome biome) {
        return this.seenBiomes.contains(biome);
    }

    public void markBiomeSeen(NotableBiome biome) {
        this.seenBiomes.add(biome);
    }

    public Optional<String> tryDiscoverBiome() {
        if (!this.isTame() || this.level().isClientSide()) {
            return Optional.empty();
        }
        Optional<NotableBiome> notable = NotableBiome.fromBiome(this.level().getBiome(this.blockPosition()));
        if (notable.isEmpty() || this.hasSeenBiome(notable.get())) {
            return Optional.empty();
        }
        this.markBiomeSeen(notable.get());
        CompanionConversation.recordPlace(this, CompanionConversation.biomeWord(notable.get()), CompanionConversation.PRIORITY_BIOME);
        return this.tryBark(notable.get().triggerKey());
    }

    public boolean hasFoundStructure(NotableStructure structure) {
        return this.foundStructures.contains(structure);
    }

    public void markStructureFound(NotableStructure structure) {
        this.foundStructures.add(structure);
    }

    public Optional<String> tryDiscoverStructure() {
        if (!this.isTame() || !(this.level() instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        Optional<NotableStructure> notable = NotableStructure.fromPosition(serverLevel.structureManager(), this.blockPosition());
        if (notable.isEmpty() || this.hasFoundStructure(notable.get())) {
            return Optional.empty();
        }
        this.markStructureFound(notable.get());
        CompanionConversation.recordPlace(this, CompanionConversation.structureWord(notable.get()), CompanionConversation.PRIORITY_STRUCTURE);
        return this.tryBark(notable.get().triggerKey());
    }

    public void recordOreDiscovered(BlockState oreState) {
        this.discoveredOres.add(BuiltInRegistries.BLOCK.getKey(oreState.getBlock()));
    }

    public Set<ResourceLocation> discoveredOres() {
        return Set.copyOf(this.discoveredOres);
    }

    public boolean tryConsumeWorldQueryCooldown() {
        return this.worldQueryThrottle.ready(this.level().getGameTime(), WORLD_QUERY_COOLDOWN_TICKS);
    }

    public void tickUndergroundTracking() {
        if (!this.isTame() || this.level().isClientSide()) {
            return;
        }
        boolean underground = !this.level().canSeeSky(this.blockPosition());
        long now = this.level().getGameTime();
        if (underground) {
            if (this.undergroundSinceTick < 0) {
                this.undergroundSinceTick = now;
                this.deepestYThisTrip = this.getBlockY();
                this.undergroundExtendedBarked = false;
                return;
            }
            this.deepestYThisTrip = Math.min(this.deepestYThisTrip, this.getBlockY());
            long duration = now - this.undergroundSinceTick;
            if (!this.undergroundExtendedBarked && duration >= UNDERGROUND_EXTENDED_MIN_TICKS) {
                UndergroundDepthBand band = UndergroundDepthBand.classify(this.deepestYThisTrip, duration);
                if (band != UndergroundDepthBand.SHALLOW) {
                    Optional<String> spoken = this.tryBark("event.underground_extended_" + band.name().toLowerCase(Locale.ROOT));
                    if (spoken.isPresent()) {
                        this.undergroundExtendedBarked = true;
                    }
                }
            }
        } else if (this.undergroundSinceTick >= 0) {
            long duration = now - this.undergroundSinceTick;
            UndergroundDepthBand band = UndergroundDepthBand.classify(this.deepestYThisTrip, duration);
            this.undergroundSinceTick = -1L;
            if (band != UndergroundDepthBand.SHALLOW) {
                this.tryBark("event.sunlight_return_" + band.name().toLowerCase(Locale.ROOT));
            }
        }
    }

    public boolean tryConsumeChatCooldown() {
        return this.chatThrottle.ready(this.level().getGameTime(), CHAT_COOLDOWN_TICKS);
    }

    public int getBarkCooldownSecondsRemaining() {
        long ticks = this.barkThrottle.ticksUntilReady(this.level().getGameTime(), BARK_COOLDOWN_TICKS);
        return (int) (ticks / 20L);
    }

    public int getChattinessPercent() {
        double chattiness = this.resolvePersonality().map(PersonalityDefinition::chattiness).orElse(1.0);
        return (int) Math.round(chattiness * 100.0);
    }

    public String getSkinUrl() {
        return this.entityData.get(DATA_SKIN_URL);
    }

    public void setSkinUrl(String skinUrl) {
        String trimmed = skinUrl.trim();
        this.entityData.set(DATA_SKIN_URL, trimmed.length() <= MAX_SKIN_URL_LENGTH
                ? trimmed
                : trimmed.substring(0, MAX_SKIN_URL_LENGTH));
    }

    public boolean isSkinUrlSlim() {
        return this.entityData.get(DATA_SKIN_URL_SLIM);
    }

    public void setSkinUrlSlim(boolean slim) {
        this.entityData.set(DATA_SKIN_URL_SLIM, slim);
    }

    public boolean isAutoSkinEnabled() {
        return this.entityData.get(DATA_AUTO_SKIN_ENABLED);
    }

    public void setAutoSkinEnabled(boolean enabled) {
        this.entityData.set(DATA_AUTO_SKIN_ENABLED, enabled);
    }

    public boolean isLanternEnabled() {
        return this.entityData.get(DATA_LANTERN_ENABLED);
    }

    public void setLanternEnabled(boolean enabled) {
        this.entityData.set(DATA_LANTERN_ENABLED, enabled);
    }

    public static boolean isLantern(ItemStack stack) {
        return stack.is(Items.LANTERN) || stack.is(Items.SOUL_LANTERN);
    }

    public void setLanternWanted(boolean wantsLantern) {
        ItemStack offhand = this.getItemBySlot(EquipmentSlot.OFFHAND);
        if (wantsLantern == isLantern(offhand)) {
            return;
        }
        if (wantsLantern) {
            int lanternSlot = this.findInventorySlot(CompanionEntity::isLantern);
            if (lanternSlot < 0) {
                return;
            }
            if (!offhand.isEmpty()) {
                int emptySlot = this.findInventorySlot(ItemStack::isEmpty);
                if (emptySlot < 0) {
                    return;

                }
                this.inventory.setItem(emptySlot, offhand);
            }
            ItemStack lantern = this.inventory.getItem(lanternSlot);
            this.inventory.setItem(lanternSlot, ItemStack.EMPTY);
            this.setItemSlot(EquipmentSlot.OFFHAND, lantern);
        } else {
            int emptySlot = this.findInventorySlot(ItemStack::isEmpty);
            if (emptySlot < 0) {
                return;
            }
            this.inventory.setItem(emptySlot, offhand);
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            this.syncOffhandShieldToWeaponCategory();
        }
    }

    public boolean isArmorHidden(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> this.entityData.get(DATA_ARMOR_HIDDEN_HEAD);
            case CHEST -> this.entityData.get(DATA_ARMOR_HIDDEN_CHEST);
            case LEGS -> this.entityData.get(DATA_ARMOR_HIDDEN_LEGS);
            case FEET -> this.entityData.get(DATA_ARMOR_HIDDEN_FEET);
            default -> false;
        };
    }

    public void setArmorHidden(EquipmentSlot slot, boolean hidden) {
        switch (slot) {
            case HEAD -> this.entityData.set(DATA_ARMOR_HIDDEN_HEAD, hidden);
            case CHEST -> this.entityData.set(DATA_ARMOR_HIDDEN_CHEST, hidden);
            case LEGS -> this.entityData.set(DATA_ARMOR_HIDDEN_LEGS, hidden);
            case FEET -> this.entityData.set(DATA_ARMOR_HIDDEN_FEET, hidden);
            default -> {

            }
        }
    }

    private boolean armorRenderSpoofActive;

    public void setArmorRenderSpoofActive(boolean active) {
        this.armorRenderSpoofActive = active;
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        if (this.armorRenderSpoofActive && this.isArmorHidden(slot)) {
            return ItemStack.EMPTY;
        }
        return super.getItemBySlot(slot);
    }

    public Optional<BlockPos> getHomePos() {
        return this.entityData.get(DATA_HOME_POS);
    }

    @Nullable
    public ResourceKey<Level> getHomeDimension() {
        return this.homeDimension;
    }

    public void setHomePos(BlockPos pos, ResourceKey<Level> dimension) {
        this.entityData.set(DATA_HOME_POS, Optional.of(pos));
        this.homeDimension = dimension;
    }

    public int getHomeRadius() {
        return ServerRules.radiusWithin(this.entityData.get(DATA_HOME_RADIUS), MIN_HOME_RADIUS, DropzoneServerConfig.largestHomeRadius());
    }

    public void setHomeRadius(int radius) {
        this.entityData.set(DATA_HOME_RADIUS, ServerRules.radiusWithin(radius, MIN_HOME_RADIUS, DropzoneServerConfig.largestHomeRadius()));
    }

    public int getWorkRadius() {
        return ServerRules.radiusWithin(this.entityData.get(DATA_WORK_RADIUS), MIN_WORK_RADIUS, DropzoneServerConfig.largestWorkRadius());
    }

    public void setWorkRadius(int radius) {
        this.entityData.set(DATA_WORK_RADIUS, ServerRules.radiusWithin(radius, MIN_WORK_RADIUS, DropzoneServerConfig.largestWorkRadius()));
    }

    public boolean sparsOnItsOwn() {
        return this.entityData.get(DATA_SPARS_ON_ITS_OWN);
    }

    public void setSparsOnItsOwn(boolean allowed) {
        this.entityData.set(DATA_SPARS_ON_ITS_OWN, allowed);
    }

    public boolean isBreaksEnabled() {
        return this.entityData.get(DATA_BREAKS_ENABLED);
    }

    public void setBreaksEnabled(boolean enabled) {
        this.entityData.set(DATA_BREAKS_ENABLED, enabled);
    }

    public int getBreakDurationTicks() {
        return this.entityData.get(DATA_BREAK_DURATION_TICKS);
    }

    public void setBreakDurationTicks(int ticks) {
        int clamped = Mth.clamp(ticks, MIN_BREAK_DURATION_TICKS, MAX_BREAK_DURATION_TICKS);
        int snapped = Math.round((float) clamped / BREAK_DURATION_STEP_TICKS) * BREAK_DURATION_STEP_TICKS;
        this.entityData.set(DATA_BREAK_DURATION_TICKS, Mth.clamp(snapped, MIN_BREAK_DURATION_TICKS, MAX_BREAK_DURATION_TICKS));
    }

    public long getBreakEndsAtTick() {
        return this.entityData.get(DATA_BREAK_ENDS_AT_TICK);
    }

    public void setBreakEndsAtTick(long tick) {
        this.entityData.set(DATA_BREAK_ENDS_AT_TICK, tick);
    }

    public boolean isOnBreak() {
        return this.getBreakEndsAtTick() > this.level().getGameTime();
    }

    public int getJobTimerTicks() {
        return this.entityData.get(DATA_JOB_TIMER_TICKS);
    }

    public void setJobTimerTicks(int ticks) {
        int closest = JOB_TIMER_STEP_TICKS[0];
        int closestDiff = Math.abs(ticks - closest);
        for (int step : JOB_TIMER_STEP_TICKS) {
            int diff = Math.abs(ticks - step);
            if (diff < closestDiff) {
                closest = step;
                closestDiff = diff;
            }
        }
        this.entityData.set(DATA_JOB_TIMER_TICKS, closest);
    }

    public int getWanderRadius() {
        return ServerRules.radiusWithin(this.entityData.get(DATA_WANDER_RADIUS), MIN_HOME_RADIUS, DropzoneServerConfig.largestHomeRadius());
    }

    public void setWanderRadius(int radius) {
        this.entityData.set(DATA_WANDER_RADIUS, ServerRules.radiusWithin(radius, MIN_HOME_RADIUS, DropzoneServerConfig.largestHomeRadius()));
    }

    public boolean isDutyEnabled(HomeDuty duty) {
        return switch (duty) {
            case DEFEND_HOME -> this.entityData.get(DATA_DEFEND_HOME);
            case CROP_FARMING -> this.entityData.get(DATA_CROP_FARMING);
            case ANIMAL_GATHERING -> this.entityData.get(DATA_ANIMAL_GATHERING);
        };
    }

    public void setDutyEnabled(HomeDuty duty, boolean enabled) {
        switch (duty) {
            case DEFEND_HOME -> this.entityData.set(DATA_DEFEND_HOME, enabled);
            case CROP_FARMING -> this.entityData.set(DATA_CROP_FARMING, enabled);
            case ANIMAL_GATHERING -> this.entityData.set(DATA_ANIMAL_GATHERING, enabled);
        }
    }

    public boolean isCombatDutyEnabled(CombatDuty duty) {
        return switch (duty) {
            case ASSIST_STRANGERS -> this.entityData.get(DATA_ASSIST_STRANGERS);
            case RETALIATE_AGAINST_PLAYERS -> this.entityData.get(DATA_RETALIATE_AGAINST_PLAYERS);
        };
    }

    public void setCombatDutyEnabled(CombatDuty duty, boolean enabled) {
        switch (duty) {
            case ASSIST_STRANGERS -> this.entityData.set(DATA_ASSIST_STRANGERS, enabled);
            case RETALIATE_AGAINST_PLAYERS -> this.entityData.set(DATA_RETALIATE_AGAINST_PLAYERS, enabled);
        }
    }

    private void migrateAdventureSettings() {
        this.setWorkJobSettings(
                WorkJob.MINING,
                AdventureSettingsMigration.forMining(this.isJobEnabled(WorkJob.MINING), this.getWorkJobSettings(WorkJob.MINING))
        );
        this.setWorkJobSettings(
                WorkJob.FISHING,
                AdventureSettingsMigration.forFishing(this.isJobEnabled(WorkJob.FISHING), this.getWorkJobSettings(WorkJob.FISHING))
        );
    }

    public boolean mayWork(WorkJob job) {
        return this.isJobEnabled(job) && DropzoneServerConfig.allowsJob(job);
    }

    public boolean isJobEnabled(WorkJob job) {
        return switch (job) {
            case MINING -> this.entityData.get(DATA_WORK_MINING_ENABLED);
            case FISHING -> this.entityData.get(DATA_WORK_FISHING_ENABLED);
            case FARMING -> this.entityData.get(DATA_WORK_FARMING_ENABLED);
            case HUSBANDRY -> this.entityData.get(DATA_WORK_HUSBANDRY_ENABLED);
            case WOOD_CUTTING -> this.entityData.get(DATA_WORK_WOOD_CUTTING_ENABLED);
            case COOKING -> this.entityData.get(DATA_WORK_COOKING_ENABLED);
            case SMELTING -> this.entityData.get(DATA_WORK_SMELTING_ENABLED);
            case CRAFTING -> this.entityData.get(DATA_WORK_CRAFTING_ENABLED);
            case COURIER -> this.entityData.get(DATA_WORK_COURIER_ENABLED);
        };
    }

    public void setJobEnabled(WorkJob job, boolean enabled) {
        switch (job) {
            case MINING -> this.entityData.set(DATA_WORK_MINING_ENABLED, enabled);
            case FISHING -> this.entityData.set(DATA_WORK_FISHING_ENABLED, enabled);
            case FARMING -> this.entityData.set(DATA_WORK_FARMING_ENABLED, enabled);
            case HUSBANDRY -> this.entityData.set(DATA_WORK_HUSBANDRY_ENABLED, enabled);
            case WOOD_CUTTING -> this.entityData.set(DATA_WORK_WOOD_CUTTING_ENABLED, enabled);
            case COOKING -> this.entityData.set(DATA_WORK_COOKING_ENABLED, enabled);
            case SMELTING -> this.entityData.set(DATA_WORK_SMELTING_ENABLED, enabled);
            case CRAFTING -> this.entityData.set(DATA_WORK_CRAFTING_ENABLED, enabled);
            case COURIER -> this.entityData.set(DATA_WORK_COURIER_ENABLED, enabled);
        }
    }

    public void setAllJobsEnabled(boolean enabled) {
        for (WorkJob job : WorkJob.values()) {
            this.setJobEnabled(job, enabled);
        }
    }

    public int getJobTier(WorkJob job) {
        String raw = this.entityData.get(DATA_WORK_JOB_TIERS);
        for (String entry : raw.split(",")) {
            int separator = entry.indexOf(':');
            if (separator <= 0 || !entry.substring(0, separator).equals(job.name())) {
                continue;
            }
            try {
                return Mth.clamp(Integer.parseInt(entry.substring(separator + 1)), MIN_JOB_TIER, MAX_JOB_TIER);
            } catch (NumberFormatException ignored) {
                return DEFAULT_JOB_TIER;
            }
        }
        return DEFAULT_JOB_TIER;
    }

    public void setJobTier(WorkJob job, int tier) {
        int clamped = Mth.clamp(tier, MIN_JOB_TIER, MAX_JOB_TIER);
        StringBuilder builder = new StringBuilder();
        for (WorkJob candidate : WorkJob.values()) {
            if (builder.length() > 0) {
                builder.append(',');
            }
            builder.append(candidate.name()).append(':').append(candidate == job ? clamped : this.getJobTier(candidate));
        }
        this.entityData.set(DATA_WORK_JOB_TIERS, builder.toString());
    }

    private void resetJobTiers() {
        this.entityData.set(DATA_WORK_JOB_TIERS, "");
    }

    private final EnumMap<WorkJob, Long> lastServedTicks = new EnumMap<>(WorkJob.class);

    public long lastServedTick(WorkJob job) {
        return this.lastServedTicks.getOrDefault(job, Long.MIN_VALUE);
    }

    public void markJobServed(WorkJob job) {
        this.lastServedTicks.put(job, this.level().getGameTime());
    }

    private int workedTicksSinceBreak;

    public int workedTicksSinceBreak() {
        return this.workedTicksSinceBreak;
    }

    public void addWorkedTick() {
        this.workedTicksSinceBreak++;
    }

    public void restFromWork(int ticks) {
        this.workedTicksSinceBreak = Math.max(0, this.workedTicksSinceBreak - ticks);
    }

    public void resetWorkStretch() {
        this.workedTicksSinceBreak = 0;
    }

    public boolean isWorkStretchExhausted() {
        return this.workedTicksSinceBreak >= this.getJobTimerTicks();
    }

    private boolean anglerRigInUse;

    public boolean isAnglerRigInUse() {
        return this.anglerRigInUse;
    }

    public void setAnglerRigInUse(boolean inUse) {
        this.anglerRigInUse = inUse;
    }

    private boolean workCheckpointPending;

    public void markWorkCheckpoint() {
        this.workCheckpointPending = true;
    }

    public boolean consumeWorkCheckpoint() {
        boolean pending = this.workCheckpointPending;
        this.workCheckpointPending = false;
        return pending;
    }

    public WorkJobSettings getWorkJobSettings(WorkJob job) {
        return WorkJobSettings.decode(this.entityData.get(workJobSettingsAccessor(job)));
    }

    public void setWorkJobSettings(WorkJob job, WorkJobSettings settings) {
        this.entityData.set(workJobSettingsAccessor(job), settings.encode());
    }

    public boolean isWorkToggleOn(WorkJob job, int toggleIndex) {
        return this.getWorkJobSettings(job).isTaskToggleOn(job, toggleIndex);
    }

    private static EntityDataAccessor<String> workJobSettingsAccessor(WorkJob job) {
        return switch (job) {
            case MINING -> DATA_WORK_MINING_SETTINGS;
            case FISHING -> DATA_WORK_FISHING_SETTINGS;
            case FARMING -> DATA_WORK_FARMING_SETTINGS;
            case HUSBANDRY -> DATA_WORK_HUSBANDRY_SETTINGS;
            case WOOD_CUTTING -> DATA_WORK_WOOD_CUTTING_SETTINGS;
            case COOKING -> DATA_WORK_COOKING_SETTINGS;
            case SMELTING -> DATA_WORK_SMELTING_SETTINGS;
            case CRAFTING -> DATA_WORK_CRAFTING_SETTINGS;
            case COURIER -> DATA_WORK_COURIER_SETTINGS;
        };
    }

    public Set<ResourceLocation> getWorkJobWhitelist(WorkJob job) {
        EntityDataAccessor<String> accessor = workJobWhitelistAccessor(job);
        return accessor == null ? Set.of() : decodeItemSet(this.entityData.get(accessor));
    }

    public void setWorkJobWhitelist(WorkJob job, Set<ResourceLocation> items) {
        EntityDataAccessor<String> accessor = workJobWhitelistAccessor(job);
        if (accessor != null) {
            this.entityData.set(accessor, encodeItemSet(items));
        }
    }

    public Set<ResourceLocation> getWorkJobBlacklist(WorkJob job) {
        EntityDataAccessor<String> accessor = workJobBlacklistAccessor(job);
        return accessor == null ? Set.of() : decodeItemSet(this.entityData.get(accessor));
    }

    public void setWorkJobBlacklist(WorkJob job, Set<ResourceLocation> items) {
        EntityDataAccessor<String> accessor = workJobBlacklistAccessor(job);
        if (accessor != null) {
            this.entityData.set(accessor, encodeItemSet(items));
        }
    }

    @Nullable
    private static EntityDataAccessor<String> workJobWhitelistAccessor(WorkJob job) {
        return switch (job) {
            case MINING -> DATA_WORK_MINING_WHITELIST;
            case FARMING -> DATA_WORK_FARMING_WHITELIST;
            case WOOD_CUTTING -> DATA_WORK_WOOD_CUTTING_WHITELIST;
            case COOKING -> DATA_WORK_COOKING_WHITELIST;
            case SMELTING -> DATA_WORK_SMELTING_WHITELIST;
            case CRAFTING -> DATA_WORK_CRAFTING_WHITELIST;
            case FISHING, HUSBANDRY, COURIER -> null;
        };
    }

    @Nullable
    private static EntityDataAccessor<String> workJobBlacklistAccessor(WorkJob job) {
        return switch (job) {
            case MINING -> DATA_WORK_MINING_BLACKLIST;
            case FARMING -> DATA_WORK_FARMING_BLACKLIST;
            case WOOD_CUTTING -> DATA_WORK_WOOD_CUTTING_BLACKLIST;
            case FISHING, HUSBANDRY, COOKING, SMELTING, CRAFTING, COURIER -> null;
        };
    }

    private static String encodeItemSet(Set<ResourceLocation> items) {
        return ItemIdSets.encode(items);
    }

    private static Set<ResourceLocation> decodeItemSet(String raw) {
        return ItemIdSets.decode(raw);
    }

    private boolean dismissalRequested;

    public void requestDismissal() {
        this.dismissalRequested = true;
    }

    public boolean isDismissalRequested() {
        return this.dismissalRequested;
    }

    public void consumeDismissalRequest() {
        this.dismissalRequested = false;
    }

    private boolean sprintToMatchOwner;

    public void setSprintToMatchOwner(boolean sprintToMatchOwner) {
        this.sprintToMatchOwner = sprintToMatchOwner;
    }

    public boolean wantsSprintToMatchOwner() {
        return this.sprintToMatchOwner;
    }

    @Nullable
    private WorkJob forcedJob;
    private boolean forcedJobSwitchPending;

    public void requestForcedJob(WorkJob job) {
        this.forcedJob = job;
        this.forcedJobSwitchPending = true;
    }

    @Nullable
    public WorkJob forcedJob() {
        return this.forcedJob;
    }

    public boolean isForcedJobSwitchPending() {
        return this.forcedJobSwitchPending;
    }

    public boolean consumeForcedJobSwitch() {
        boolean pending = this.forcedJobSwitchPending;
        this.forcedJobSwitchPending = false;
        return pending;
    }

    public void clearForcedJob() {
        this.forcedJob = null;
        this.forcedJobSwitchPending = false;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        super.setItemSlot(slot, stack);
        if (slot == EquipmentSlot.MAINHAND) {
            this.syncOffhandShieldToWeaponCategory();
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new CompanionPathNavigation(this, level);
    }

    @Override
    public void push(Entity entity) {
        if (entity instanceof CompanionEntity other && (this.isWalkingAPath() || other.isWalkingAPath())) {
            return;
        }
        super.push(entity);
    }

    private boolean isWalkingAPath() {
        return !this.getNavigation().isDone();
    }

    @Override
    public int getMaxFallDistance() {
        return SAFE_FALL_HEIGHT;
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.heldStillByItsBody) {
            super.travel(new Vec3(0.0D, travelVector.y, 0.0D));
        } else if (this.isDrawingBow()) {
            super.travel(new Vec3(travelVector.x * BOW_DRAW_MOVEMENT_FACTOR, travelVector.y, travelVector.z * BOW_DRAW_MOVEMENT_FACTOR));
        } else {
            super.travel(travelVector);
        }
    }

    public boolean isDrawingBow() {
        return this.isUsingItem() && this.getUseItem().getUseAnimation() == UseAnim.BOW;
    }

    @Override
    public void aiStep() {
        this.dropDyingLeanWhileAlive();
        this.updateSwingTime();

        this.attackStrengthTicker++;
        this.tickWellFedRegen();
        if (!this.level().isClientSide()) {
            this.settleSleepState();
            this.bedRest.tick();
            this.dropDeadTarget();
            CompanionSpells.tick(this);
            this.syncEngagedState();
            if (this.tickCount % MANA_DISPLAY_INTERVAL_TICKS == 0) {
                this.syncManaDisplay();
            }
            AnimalCopyKeeper.maintain(this);
            this.pinBaseAttackDamage();
            this.sparring.tick();
            this.syncMovementRestriction();
            this.rememberBeingAwayFromHome();
            if (CompanionCombat.integration().suspendsAiForSwing(this)) {
                this.swingFootwork.continueWhileSwinging(this);
            }
            if (this.tickCount % OwnerAbsence.CHECK_INTERVAL_TICKS == 0) {
                this.respondToTheOwnerBeingAway();
            }
            if (this.tickCount % 20 == 0) {
                CompanionRegistry.refresh(this);
            }
        }
        super.aiStep();
        if (!this.level().isClientSide() && DebugSettings.hasPathDebugViewers()) {
            this.checkForUnexpectedFollowGap();
        }
    }

    private void dropDeadTarget() {
        LivingEntity target = this.getTarget();
        if (target != null && !target.isAlive() && CompanionCombat.integration().isPresent()) {
            this.setTarget(null);
        }
    }

    private void dropDyingLeanWhileAlive() {
        if (this.deathTime > 0 && !this.isDeadOrDying()) {
            this.deathTime = 0;
        }
    }

    private void settleSleepState() {
        if (!this.isSleeping()) {
            if (this.getPose() == Pose.SLEEPING) {
                this.setPose(Pose.STANDING);
            }
            return;
        }
        if (!CompanionSleep.wantsToBeInBed(this)) {
            this.wakeUp(this.sleep.causeOfNoLongerWantingBed());
        } else if (!this.isLyingInItsBed()) {
            this.wakeUp(CompanionSleep.WakeCause.NOT_IN_BED);
        }
    }

    public void wakeUp(CompanionSleep.WakeCause cause) {
        if (this.isSleeping()) {
            this.sleep.expectWake(cause);
            this.stopSleeping();
        }
    }

    @Override
    public void startSleeping(BlockPos pos) {
        boolean wasAsleep = this.isSleeping();
        super.startSleeping(pos);
        if (!wasAsleep && !this.level().isClientSide()) {
            this.sleep.onLaidDown(this.level().getGameTime());
        }
    }

    @Override
    public void stopSleeping() {
        boolean wasAsleep = this.isSleeping();
        if (wasAsleep && this.sleep.refusesThisWake()) {
            return;
        }
        if (wasAsleep && !this.isLyingInItsBed()) {
            this.getSleepingPos().filter(this.level()::hasChunkAt).ifPresent(this::releaseBed);
            Vec3 where = this.position();
            this.setPose(Pose.STANDING);
            this.setPos(where.x, where.y, where.z);
            this.clearSleepingPos();
        } else {
            super.stopSleeping();
        }
        if (wasAsleep && !this.level().isClientSide()) {
            this.sleep.onWoke(this.level().getGameTime());
        }
    }

    private boolean isLyingInItsBed() {
        BlockPos bed = this.getSleepingPos().orElse(null);
        return bed != null
                && Math.abs(this.getX() - (bed.getX() + 0.5D)) <= BED_REACH
                && Math.abs(this.getZ() - (bed.getZ() + 0.5D)) <= BED_REACH
                && Math.abs(this.getY() - bed.getY()) <= BED_REACH;
    }

    private void releaseBed(BlockPos bed) {
        BlockState state = this.level().getBlockState(bed);
        if (state.isBed(this.level(), bed, this)) {
            state.setBedOccupied(this.level(), bed, this, false);
        }
    }

    private static final int UNEXPECTED_FOLLOW_GAP_GRACE_TICKS = 20;
    private boolean loggedUnexpectedFollowGap;
    private int unexpectedFollowGapTicks;

    private void resetUnexpectedFollowGap() {
        this.loggedUnexpectedFollowGap = false;
        this.unexpectedFollowGapTicks = 0;
    }

    private void checkForUnexpectedFollowGap() {
        if (this.getMode() != CompanionMode.FOLLOW || this.unableToMoveToOwner() || this.isOnOrderedErrand()) {
            this.resetUnexpectedFollowGap();
            return;
        }
        LivingEntity owner = this.getOwner();
        if (owner == null || this.distanceToSqr(CompanionFollowGoal.followTarget(this, owner)) < 9.0D) {
            this.resetUnexpectedFollowGap();
            return;
        }
        boolean followRunning = this.goalSelector.getAvailableGoals().stream()
                .anyMatch(wrapped -> wrapped.getGoal() instanceof CompanionFollowGoal && wrapped.isRunning());
        if (followRunning) {
            this.resetUnexpectedFollowGap();
            return;
        }
        if (this.loggedUnexpectedFollowGap || ++this.unexpectedFollowGapTicks < UNEXPECTED_FOLLOW_GAP_GRACE_TICKS) {
            return;
        }
        this.loggedUnexpectedFollowGap = true;
        String runningGoals = this.goalSelector.getAvailableGoals().stream()
                .filter(WrappedGoal::isRunning)
                .map(wrapped -> wrapped.getGoal().getClass().getSimpleName() + "(prio=" + wrapped.getPriority() + ")")
                .collect(Collectors.joining(", "));
        Dropzone.LOGGER.info(
                "[dropzone-follow] {} unexpectedly not following despite mode=FOLLOW and owner far away; currently running goals: [{}]",
                this.getUUID(), runningGoals);
    }

    @Override
    public boolean canPickUpLoot() {
        return true;
    }

    @Override
    public boolean canTrample(BlockState state, BlockPos pos, float fallDistance) {
        return false;
    }

    private static final int PICKUP_RETRY_TICKS = 20;
    private int pickupRetryTick;

    private final CompanionAttention attention = new CompanionAttention(this);
    private final CompanionNoticing noticing = new CompanionNoticing(this);
    private final PassiveBond passiveBond = new PassiveBond();
    private final CompanionConversation conversation = new CompanionConversation(this);
    private final CompanionSleep sleep = new CompanionSleep(this);
    private final CompanionSparring sparring = new CompanionSparring(this);
    private final CompanionBedRest bedRest = new CompanionBedRest(this);
    private final LineMemory lineMemory = new LineMemory();

    public CompanionAttention attention() {
        return this.attention;
    }

    public CompanionSparring sparring() {
        return this.sparring;
    }

    public SparringRecord getSparringRecord() {
        return SparringRecord.decoded(this.entityData.get(DATA_SPARRING_RECORD));
    }

    public void setSparringRecord(SparringRecord record) {
        this.entityData.set(DATA_SPARRING_RECORD, record.encoded());
    }

    @Nullable
    BlockPos wanderAnchor() {
        return this.wanderAnchor;
    }

    void restoreWanderAnchor(BlockPos anchor) {
        this.wanderAnchor = anchor;
    }

    public CompanionSleep sleep() {
        return this.sleep;
    }

    public CompanionBedRest bedRest() {
        return this.bedRest;
    }

    public CompanionNoticing noticing() {
        return this.noticing;
    }

    @Override
    public void pickUpItem(ItemEntity itemEntity) {
        if (this.tickCount < this.pickupRetryTick || GrowthKeepsake.isDropped(itemEntity)) {
            return;
        }
        ItemStack stack = itemEntity.getItem();
        ItemStack remainder = AssignedStorage.insertIntoCargo(this, stack.copy());
        int inserted = stack.getCount() - remainder.getCount();
        if (inserted <= 0) {
            this.pickupRetryTick = this.tickCount + PICKUP_RETRY_TICKS;
            return;
        }
        this.onItemPickup(itemEntity);
        this.take(itemEntity, inserted);
        stack.shrink(inserted);
        if (stack.isEmpty()) {
            itemEntity.discard();
        }
    }

    private boolean workJobRunning;

    public boolean isWorkJobRunning() {
        return this.workJobRunning;
    }

    public void setWorkJobRunning(boolean running) {
        this.workJobRunning = running;
        if (this.entityData.get(DATA_WORK_JOB_RUNNING) != running) {
            this.entityData.set(DATA_WORK_JOB_RUNNING, running);
        }
    }

    public boolean isSeenWorking() {
        return this.entityData.get(DATA_WORK_JOB_RUNNING);
    }

    private final CompanionSwingFootwork swingFootwork = new CompanionSwingFootwork();

    public CompanionSwingFootwork swingFootwork() {
        return this.swingFootwork;
    }

    private final CompanionMiningState miningState = new CompanionMiningState();

    public CompanionMiningState getMiningState() {
        return this.miningState;
    }

    private final CompanionWoodCuttingState woodCuttingState = new CompanionWoodCuttingState();

    public CompanionWoodCuttingState getWoodCuttingState() {
        return this.woodCuttingState;
    }

    private final CompanionFishingState fishingState = new CompanionFishingState();

    public CompanionFishingState getFishingState() {
        return this.fishingState;
    }

    private final CompanionFarmingState farmingState = new CompanionFarmingState();

    public CompanionFarmingState getFarmingState() {
        return this.farmingState;
    }

    private final CompanionHusbandryState husbandryState = new CompanionHusbandryState();

    public CompanionHusbandryState getHusbandryState() {
        return this.husbandryState;
    }

    private final CompanionCraftingState craftingState = new CompanionCraftingState();

    public CompanionCraftingState getCraftingState() {
        return this.craftingState;
    }

    private final EnumMap<WorkJob, FurnaceWorkState> furnaceWorkStates = new EnumMap<>(WorkJob.class);

    public FurnaceWorkState getFurnaceWorkState(WorkJob job) {
        return this.furnaceWorkStates.computeIfAbsent(job, ignored -> new FurnaceWorkState());
    }

    private final CompanionCourierState courierState = new CompanionCourierState();

    public CompanionCourierState getCourierState() {
        return this.courierState;
    }

    private long lastToolFetchTick = Long.MIN_VALUE;

    public long lastToolFetchTick() {
        return this.lastToolFetchTick;
    }

    public void markToolFetchAttempt(long tick) {
        this.lastToolFetchTick = tick;
    }

    private long lastFoodRestockAttemptTick = Long.MIN_VALUE;

    public long lastFoodRestockAttemptTick() {
        return this.lastFoodRestockAttemptTick;
    }

    public void markFoodRestockAttempt(long tick) {
        this.lastFoodRestockAttemptTick = tick;
    }

    private boolean arrivalDropOffPending;

    public boolean isArrivalDropOffPending() {
        return this.arrivalDropOffPending;
    }

    public void markArrivalDropOffPending() {
        this.arrivalDropOffPending = true;
    }

    public void clearArrivalDropOffPending() {
        this.arrivalDropOffPending = false;
    }

    private void rememberBeingAwayFromHome() {
        if (this.getMode() != CompanionMode.HOME) {
            this.arrivalDropOffPending = true;
        }
    }

    public Optional<WorkJob> activeWorkJob() {
        if (!this.workJobRunning || this.isOnBreak()) {
            return Optional.empty();
        }
        if (this.miningState.activeSitePos() != null) {
            return Optional.of(WorkJob.MINING);
        }
        if (this.woodCuttingState.activeSitePos() != null) {
            return Optional.of(WorkJob.WOOD_CUTTING);
        }
        if (this.farmingState.activeSitePos() != null) {
            return Optional.of(WorkJob.FARMING);
        }
        if (this.fishingState.activeSitePos() != null) {
            return Optional.of(WorkJob.FISHING);
        }
        if (this.husbandryState.activeSitePos() != null) {
            return Optional.of(WorkJob.HUSBANDRY);
        }
        if (this.getFurnaceWorkState(WorkJob.COOKING).activeSitePos() != null) {
            return Optional.of(WorkJob.COOKING);
        }
        if (this.getFurnaceWorkState(WorkJob.SMELTING).activeSitePos() != null) {
            return Optional.of(WorkJob.SMELTING);
        }
        if (this.craftingState.activeSitePos() != null) {
            return Optional.of(WorkJob.CRAFTING);
        }
        return Optional.empty();
    }

    public Optional<BlockPos> activeWorkSitePos() {
        for (BlockPos sitePos : this.claimedSitePositions()) {
            if (sitePos != null) {
                return Optional.of(sitePos);
            }
        }
        return Optional.empty();
    }

    @Nullable
    private BlockPos lastWorkSitePos;

    public void rememberLastWorkSite(@Nullable BlockPos sitePos) {
        this.lastWorkSitePos = sitePos == null ? null : sitePos.immutable();
    }

    public Optional<BlockPos> lastWorkSitePos() {
        return Optional.ofNullable(this.lastWorkSitePos);
    }

    private BlockPos[] claimedSitePositions() {
        return new BlockPos[] {
                this.miningState.activeSitePos(),
                this.woodCuttingState.activeSitePos(),
                this.farmingState.activeSitePos(),
                this.fishingState.activeSitePos(),
                this.husbandryState.activeSitePos(),
                this.craftingState.activeSitePos(),
                this.getFurnaceWorkState(WorkJob.COOKING).activeSitePos(),
                this.getFurnaceWorkState(WorkJob.SMELTING).activeSitePos()
        };
    }

    public static final int COMBAT_PURSUIT_MARGIN = 6;
    public static final int COMBAT_PURSUIT_MAX_EXTENSION = 32;

    private void syncMovementRestriction() {
        if (this.sparring.isEnlisted()) {
            this.restrictTo(this.sparring.arenaCentre(), this.sparring.movementReach());
        } else if (this.getMode() == CompanionMode.HOME && this.getHomePos().isPresent()) {
            BlockPos center = this.getHomePos().get();
            int radius = this.workJobRunning ? this.getWorkRadius() : this.getHomeRadius();
            this.restrictTo(center, this.combatAwareRadius(center, radius));
        } else if (this.getMode() == CompanionMode.WANDER && this.wanderAnchor != null) {
            this.restrictTo(this.wanderAnchor, this.combatAwareRadius(this.wanderAnchor, this.getWanderRadius()));
        } else if (this.hasRestriction()) {
            this.clearRestriction();
        }
    }

    private int combatAwareRadius(BlockPos center, int normalRadius) {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || this.getStance() == CombatStance.PASSIVE) {
            return normalRadius;
        }
        int distanceToTarget = (int) Math.ceil(Math.sqrt(center.distSqr(target.blockPosition())));
        int pursuitRadius = distanceToTarget + COMBAT_PURSUIT_MARGIN;
        int maxRadius = normalRadius + COMBAT_PURSUIT_MAX_EXTENSION;
        return Mth.clamp(pursuitRadius, normalRadius, maxRadius);
    }

    private static final int WELL_FED_DURATION_TICKS = 600;

    private static final int REGEN_INTERVAL_TICKS = 80;
    private int wellFedTicks;
    private int regenTickTimer;

    public void addWellFed() {
        this.wellFedTicks = WELL_FED_DURATION_TICKS;
    }

    public boolean isWellFed() {
        return this.wellFedTicks > 0;
    }

    private void tickWellFedRegen() {
        if (this.wellFedTicks <= 0) {
            return;
        }
        this.wellFedTicks--;
        if (this.getHealth() < this.getMaxHealth()) {
            this.regenTickTimer++;
            if (this.regenTickTimer >= REGEN_INTERVAL_TICKS) {
                this.heal(1.0F);
                this.regenTickTimer = 0;
            }
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new CompanionFloatGoal(this));
        this.goalSelector.addGoal(0, new CompanionLeaveDangerZoneGoal(this));
        this.goalSelector.addGoal(1, new CompanionSitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(1, new CompanionAttendOwnerGoal(this));

        this.goalSelector.addGoal(2, new CompanionSpellcastingGoal(this, SpellcastingIntegration.Role.HEAL));
        this.goalSelector.addGoal(2, new CompanionEmergencyRetreatGoal(this));
        this.goalSelector.addGoal(2, new CompanionReturnToPostGoal(this));
        this.goalSelector.addGoal(2, new CompanionPitRescueGoal(this));

        this.goalSelector.addGoal(2, new CompanionWeaponSelectionGoal(this));

        this.goalSelector.addGoal(2, new CompanionTargetReachabilityGoal(this));

        CompanionKitingGoal kitingGoal = new CompanionKitingGoal(this);
        this.goalSelector.addGoal(2, new CompanionActiveDefenseGoal(this, kitingGoal));

        this.goalSelector.addGoal(2, new CompanionShieldGuardGoal(this));

        this.goalSelector.addGoal(2, new CompanionLanternGoal(this));

        this.goalSelector.addGoal(2, new CompanionBarkGoal(this));

        this.goalSelector.addGoal(2, new CompanionPeriodicSocialGoal(this, CompanionEntity::tryMemoryCallback));

        this.goalSelector.addGoal(2, new CompanionPeriodicSocialGoal(this, CompanionEntity::tryDiscoverBiome));

        this.goalSelector.addGoal(2, new CompanionPeriodicSocialGoal(this, CompanionEntity::tryDiscoverStructure));

        this.goalSelector.addGoal(2, new CompanionPeriodicSocialGoal(this, CompanionEntity::tickUndergroundTracking));

        this.goalSelector.addGoal(2, new CompanionPeriodicSocialGoal(this, CompanionEntity::tryInitiateBanter));

        this.goalSelector.addGoal(2, new CompanionPeriodicSocialGoal(this, CompanionEntity::tryReactToNearbyCombat));

        this.goalSelector.addGoal(2, new CompanionPeriodicSocialGoal(this, NOTICING_CHECK_INTERVAL_TICKS, companion -> companion.noticing().tickPresence()));

        this.goalSelector.addGoal(2, new CompanionPeriodicSocialGoal(this, PASSIVE_BOND_CHECK_INTERVAL_TICKS, CompanionEntity::tickPassiveBond));

        this.goalSelector.addGoal(2, new CompanionPendingSpeechGoal(this));
        this.goalSelector.addGoal(2, new CompanionMoveFlagWatchGoal(this));

        this.goalSelector.addGoal(2, new OpenDoorGoal(this, true));

        this.goalSelector.addGoal(2, new CompanionFenceGateGoal(this));

        this.goalSelector.addGoal(2, new CompanionLookAtThreatGoal(this));
        this.goalSelector.addGoal(3, new CompanionLookAtOwnerGoal(this));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));

        this.goalSelector.addGoal(3, kitingGoal);
        this.goalSelector.addGoal(3, new CompanionSpellcastingGoal(this, SpellcastingIntegration.Role.BUFF));
        this.goalSelector.addGoal(3, new CompanionSpellcastingGoal(this, SpellcastingIntegration.Role.ATTACK));

        this.goalSelector.addGoal(4, new CompanionSpellcasterGoal(this));
        this.goalSelector.addGoal(4, new CompanionMeleeAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(4, new CompanionRangedAttackGoal(this));

        this.goalSelector.addGoal(4, new CompanionHealthEatingGoal(this));

        this.goalSelector.addGoal(4, new CompanionDismissalGoal(this));
        this.goalSelector.addGoal(4, new CompanionOpportunisticMiningGoal(this));
        this.goalSelector.addGoal(5, new CompanionFollowGoal(this, 1.0D, 3.0F, 1.5F));

        this.goalSelector.addGoal(6, new CompanionWatchSparringGoal(this));
        this.goalSelector.addGoal(6, new CompanionEquipmentUpgradeGoal(this));
        this.goalSelector.addGoal(6, new CompanionOpportunisticFishingGoal(this));
        this.goalSelector.addGoal(6, new CompanionFoodRestockGoal(this));
        this.goalSelector.addGoal(6, new CompanionArrivalDropOffGoal(this));
        this.goalSelector.addGoal(7, new CompanionWanderGoal(this, 1.0D));
        this.goalSelector.addGoal(7, new CompanionFisherBedtimeDropOffGoal(this));

        this.goalSelector.addGoal(8, new CompanionBedSleepGoal(this));
        this.goalSelector.addGoal(9, new CompanionJobGoal(this));
        this.goalSelector.addGoal(10, new CompanionHomeWanderGoal(this, 1.0D));

        this.goalSelector.addGoal(11, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(0, new CompanionSparringTargetGoal(this));
        this.targetSelector.addGoal(0, new CompanionOrderedAttackGoal(this));
        this.targetSelector.addGoal(1, new CompanionDefendOwnerGoal(this));
        this.targetSelector.addGoal(2, new CompanionAssistOwnerGoal(this));
        this.targetSelector.addGoal(3, new CompanionSelfDefenseGoal(this));
        this.targetSelector.addGoal(3, new CompanionFinishAttackersGoal(this));
        this.targetSelector.addGoal(4, new CompanionDefendHomeGoal(this));
        this.targetSelector.addGoal(4, new CompanionHuntEnemyPlayersGoal(this));
        this.targetSelector.addGoal(5, new CompanionHuntHostilesGoal(this));
        this.targetSelector.addGoal(6, new CompanionAssistAllyGoal(this));
        this.targetSelector.addGoal(7, new CompanionAssistStrangerGoal(this));

        ProfiledWrappedGoal.wrapAll(this.goalSelector);
        ProfiledWrappedGoal.wrapAll(this.targetSelector);
    }

    @Override
    public boolean canAttackType(EntityType<?> type) {
        return true;
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof Player player) {
            if (this.isAllyPlayer(player)) {
                return false;
            }
            return this.isEnemyPlayer(player) || this.isCombatDutyEnabled(CombatDuty.RETALIATE_AGAINST_PLAYERS);
        }
        if (target instanceof TamableAnimal tamed && tamed.isTame()) {
            return !this.isAlliedTo(tamed) && this.isCombatDutyEnabled(CombatDuty.RETALIATE_AGAINST_PLAYERS);
        }
        return true;
    }

    public boolean isProtectedFromDamageBy(@Nullable Entity attacker) {
        if (!(attacker instanceof Player player) || !(this.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        UUID ownerId = this.getOwnerUUID();
        if (ownerId == null) {
            return false;
        }
        PlayerRelations relations = PlayerRelations.get(serverLevel.getServer());
        return ownerId.equals(player.getUUID()) ? relations.protectsFromOwner(ownerId) : relations.isAlly(ownerId, player.getUUID());
    }

    public boolean isAllyPlayer(Entity entity) {
        return this.hasRelationTo(entity, PlayerRelations.Kind.ALLY);
    }

    public boolean isEnemyPlayer(Entity entity) {
        return this.hasRelationTo(entity, PlayerRelations.Kind.ENEMY);
    }

    public boolean hasEnemyPlayers() {
        UUID ownerId = this.getOwnerUUID();
        return ownerId != null && this.level() instanceof ServerLevel serverLevel
                && PlayerRelations.get(serverLevel.getServer()).hasAny(ownerId, PlayerRelations.Kind.ENEMY);
    }

    private boolean hasRelationTo(Entity entity, PlayerRelations.Kind kind) {
        if (!(entity instanceof Player player) || !(this.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        UUID ownerId = this.getOwnerUUID();
        return ownerId != null && PlayerRelations.get(serverLevel.getServer()).has(ownerId, kind, player.getUUID());
    }

    @Override
    public boolean isAlliedTo(Entity entity) {
        if (SparringEngagement.areOpponents(this, entity)) {
            return false;
        }
        if (super.isAlliedTo(entity)) {
            return true;
        }
        UUID ownerId = this.getOwnerUUID();
        if (ownerId == null) {
            return false;
        }
        if (ownerId.equals(entity.getUUID())) {
            return true;
        }
        return entity instanceof TamableAnimal tamed
                && tamed.isTame()
                && ownerId.equals(tamed.getOwnerUUID());
    }

    public void release() {
        LivingEntity formerOwner = this.getOwner();

        if (this.level() instanceof ServerLevel serverLevel) {
            PendingAssignmentLifecycle.cancelForCompanion(
                    serverLevel.getServer(),
                    this.getUUID(),
                    Component.translatable("dropzone.message.assignment_canceled", Component.translatable("dropzone.reason.companion_released"))
            );
            CompanionRegistry.forget(serverLevel.getServer(), this.getUUID());
        }

        this.sparring.forfeit();
        this.setTame(false, false);
        this.setOwnerUUID(null);
        this.entityData.set(DATA_HOME_POS, Optional.empty());
        this.homeDimension = null;
        this.lastWorkSitePos = null;
        this.setHomeRadius(DEFAULT_HOME_RADIUS);
        this.setWorkRadius(DEFAULT_WORK_RADIUS);
        this.setBreaksEnabled(true);
        this.setBreakDurationTicks(DEFAULT_BREAK_DURATION_TICKS);
        this.setBreakEndsAtTick(0L);
        this.setJobTimerTicks(DEFAULT_JOB_TIMER_TICKS);
        for (HomeDuty duty : HomeDuty.values()) {
            this.setDutyEnabled(duty, false);
        }
        this.setCombatDutyEnabled(CombatDuty.ASSIST_STRANGERS, false);
        this.setCombatDutyEnabled(CombatDuty.RETALIATE_AGAINST_PLAYERS, true);
        this.setAttentiveness(Attentiveness.NORMAL);
        this.noticing.reset();
        this.passiveBond.reset();
        GrowthService.releaseLifeBond(this);
        this.setAllJobsEnabled(false);
        this.resetJobTiers();
        this.lastServedTicks.clear();
        this.resetWorkStretch();
        this.clearForcedJob();
        for (WorkJob job : WorkJob.values()) {
            WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(job);
            if (behavior != null) {
                behavior.debugReset(this);
            }
        }

        this.setMode(CompanionMode.WANDER);
        this.returnAnimalTag(formerOwner instanceof ServerPlayer releasingPlayer ? releasingPlayer : null);

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.0D, this.getZ(), 15, 0.3, 0.4, 0.3, 0.02);
        }

        this.level().playSound(null, this.blockPosition(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.NEUTRAL, 1.0F, 1.0F);
        if (formerOwner instanceof ServerPlayer formerOwnerPlayer) {
            formerOwnerPlayer.displayClientMessage(
                    Component.translatable("dropzone.message.companion_released"), false
            );
        }
    }

    @Override
    public void setOwnerUUID(@Nullable UUID ownerId) {
        UUID previousOwnerId = this.getOwnerUUID();
        super.setOwnerUUID(ownerId);
        this.refreshOwnerRelationshipTierSync();
        if (previousOwnerId != null
                && !previousOwnerId.equals(ownerId)
                && this.level() instanceof ServerLevel serverLevel) {
            PendingAssignmentLifecycle.cancelForCompanion(
                    serverLevel.getServer(),
                    this.getUUID(),
                    Component.translatable("dropzone.message.assignment_canceled", Component.translatable("dropzone.reason.ownership_changed"))
            );
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (this.level().isClientSide()) {
            return;
        }
        CompanionSpells.forget(this);
        this.releaseWorkSiteClaims();
        for (WorkJob job : WorkJob.values()) {
            WorkJobBehavior behavior = WorkJobBehaviorRegistry.get(job);
            if (behavior != null) {
                behavior.debugReset(this);
            }
        }
        for (WrappedGoal wrapped : this.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof OpenChestHolder holder) {
                holder.closeOpenChests();
            }
        }
    }

    private void releaseWorkSiteClaims() {
        for (BlockPos sitePos : this.claimedSitePositions()) {
            if (sitePos != null && this.level().isAreaLoaded(sitePos, 0)
                    && this.level().getBlockEntity(sitePos) instanceof WorkSiteMarkerBlockEntity site) {
                site.release(this);
            }
        }
    }

    @Override
    public float getEquipmentDropChance(EquipmentSlot slot) {
        return 2.0F;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, damageSource, recentlyHit);
        Containers.dropContents(this.level(), this, this.inventory);
        Containers.dropContents(this.level(), this, this.animalTagSlot);
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CompanionMenu(containerId, playerInventory, this);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && (this.isAllyPlayer(target) || !SparringEngagement.mayTarget(this, target))) {
            return;
        }

        if (target != this.getTarget()) {
            this.debugCombatLog("combat target changed: {} -> {} (stance={})", this.getTarget(), target, this.getStance());
        }
        if (target instanceof Monster && target != this.getTarget()) {
            this.tryBark("event.mob_encounter", target.getType().getDescription().getString());
        }
        super.setTarget(target);
    }

    public boolean leavesTheReachBeyondAPlainBlowToAnimatedAttacks() {
        return this.wieldsMeleeWeapon() && CompanionCombat.integration().distanceAnimatedAttacksMayStartFrom(this) > 0.0D;
    }

    public boolean beginAnAnimatedAttackOrNothing(LivingEntity target) {
        CombatIntegration integration = CompanionCombat.integration();
        if (!target.isAlive() || !this.wieldsMeleeWeapon() || integration.isDeliveringAnimatedHit()) {
            return false;
        }
        if (integration.beginAnimatedAttack(this, target) != CombatIntegration.AttackStart.SCHEDULED) {
            return false;
        }
        this.lowerShield();
        this.attackStrengthTicker = 0;
        this.debugCombatLog("combat attack: animated swing {} scheduled against {} from beyond a plain blow",
                integration.describeLastAnimatedAttack(this), target);
        return true;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!target.isAlive() && CompanionCombat.integration().isPresent()) {
            return false;
        }
        this.lowerShield();
        if (!CompanionCombat.integration().isDeliveringAnimatedHit()) {
            CombatIntegration.AttackStart animatedStart = this.wieldsMeleeWeapon()
                    ? CompanionCombat.integration().beginAnimatedAttack(this, target)
                    : CombatIntegration.AttackStart.NOT_HANDLED;
            if (animatedStart == CombatIntegration.AttackStart.SCHEDULED) {
                this.attackStrengthTicker = 0;
                this.debugCombatLog("combat attack: animated swing {} scheduled against {}",
                        CompanionCombat.integration().describeLastAnimatedAttack(this), target);
                return true;
            }
            if (animatedStart == CombatIntegration.AttackStart.BUSY) {
                this.debugCombatLog("combat attack: still mid-swing, skipped {}", target);
                return false;
            }
            this.swing(InteractionHand.MAIN_HAND);
        }

        float damage = (float) this.attackDamageThisHit();
        DamageSource damageSource = this.damageSources().mobAttack(this);
        if (this.level() instanceof ServerLevel serverLevel) {
            damage = EnchantmentHelper.modifyDamage(serverLevel, this.getWeaponItem(), target, damageSource, damage);
        }

        boolean isCrit = this.fallDistance > 0.0F
                && !this.onGround()
                && !this.onClimbable()
                && !this.isInWater()
                && !this.hasEffect(MobEffects.BLINDNESS)
                && !this.isPassenger()
                && !this.isSprinting()
                && target instanceof LivingEntity;
        if (isCrit) {
            damage *= 1.5F;
        }
        if (target instanceof LivingEntity livingTarget) {
            float integrationMultiplier = CompanionCombat.integration().damageMultiplierAgainst(livingTarget);
            if (integrationMultiplier != 1.0F) {
                damage *= integrationMultiplier;
                this.debugCombatLog("combat damage multiplier: x{} against {}", integrationMultiplier, target);
            }
        }

        float attackStrengthScale = Mth.clamp((float) this.attackStrengthTicker / this.getCompanionAttackStrengthDelay(), 0.0F, 1.0F);
        double walkDistDelta = this.walkDist - this.walkDistO;
        CombatIntegration combat = CompanionCombat.integration();
        boolean deliveredHit = combat.isDeliveringAnimatedHit();
        boolean canSweep = attackStrengthScale > 0.9F
                && !isCrit
                && this.onGround()
                && walkDistDelta < (double) this.getSpeed()
                && this.getWeaponItem().canPerformAction(ItemAbilities.SWORD_SWEEP)
                && !(deliveredHit && combat.hitsEveryTargetOfItsSwings());

        Entity struck = target instanceof LivingEntity creature ? this.bodyPartInReach(creature).orElse(target) : target;
        boolean landed = struck.hurt(OwnerCredit.meleeSource(this, target), damage);
        if (landed) {
            float knockback = this.getKnockback(target, damageSource);
            if (knockback > 0.0F && target instanceof LivingEntity livingTarget) {
                livingTarget.knockback(
                        knockback * 0.5F,
                        Mth.sin(this.getYRot() * (float) (Math.PI / 180.0)),
                        -Mth.cos(this.getYRot() * (float) (Math.PI / 180.0))
                );
                this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 1.0, 0.6));
            }
            if (this.level() instanceof ServerLevel serverLevel) {
                EnchantmentHelper.doPostAttackEffects(serverLevel, target, damageSource);
            }
            this.setLastHurtMob(target);
            this.playAttackSound();

            if (isCrit && this.level() instanceof ServerLevel serverLevel) {

                this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.0F);
                serverLevel.sendParticles(
                        ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(),
                        10, 0.3, 0.3, 0.3, 0.0
                );
            }

            if (canSweep && this.level() instanceof ServerLevel serverLevel) {
                this.performSweepAttack(serverLevel, target, damage, damageSource);
            }
        }

        if (!deliveredHit || combat.restartsAttackPaceOnDeliveredHits()) {
            this.attackStrengthTicker = 0;
        }
        this.debugCombatLog(
                "combat attack: target={} landed={} damage={} crit={} sweep={}",
                target, landed, damage, isCrit, canSweep
        );
        return landed;
    }

    private void pinBaseAttackDamage() {
        AttributeInstance attackDamage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamage != null && attackDamage.getBaseValue() != BASE_ATTACK_DAMAGE) {
            this.debugCombatLog("combat attack damage: base pulled back from {} to {}", attackDamage.getBaseValue(), BASE_ATTACK_DAMAGE);
            attackDamage.setBaseValue(BASE_ATTACK_DAMAGE);
        }
    }

    private double attackDamageThisHit() {
        AttributeInstance attackDamage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        CombatIntegration combat = CompanionCombat.integration();
        if (attackDamage != null && combat.isDeliveringAnimatedHit() && combat.writesHitDamageIntoBaseAttackDamage()) {
            return attackDamage.getBaseValue();
        }
        return this.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    public void debugCombatLog(String message, Object... args) {
        if (!DebugSettings.isCombatDebugEnabled()) {
            return;
        }
        Object[] withCompanion = new Object[args.length + 1];
        withCompanion[0] = this;
        System.arraycopy(args, 0, withCompanion, 1, args.length);
        Dropzone.LOGGER.info("[dropzone] companion={} " + message, withCompanion);
    }

    public static final int REACHABILITY_MEMORY_TICKS = 20;
    private static final int REACHABILITY_MEMORY_CAPACITY = 32;

    private final Map<Integer, Long> meleeReachabilityMemory = new HashMap<>();

    @Nullable
    public Boolean rememberedMeleeReachability(LivingEntity target, long time) {
        Long packed = this.meleeReachabilityMemory.get(target.getId());
        if (packed == null || time - (packed >> 1) >= REACHABILITY_MEMORY_TICKS) {
            return null;
        }
        return (packed & 1L) == 1L;
    }

    public void rememberMeleeReachability(LivingEntity target, long time, boolean reachable) {
        if (this.meleeReachabilityMemory.size() >= REACHABILITY_MEMORY_CAPACITY) {
            this.meleeReachabilityMemory.clear();
        }
        this.meleeReachabilityMemory.put(target.getId(), (time << 1) | (reachable ? 1L : 0L));
    }

    private long threatReadingsTick = Long.MIN_VALUE;
    private double threatReadingsRadius;
    private List<CompanionThreatSensor.ThreatReading> threatReadings = List.of();

    @Nullable
    public List<CompanionThreatSensor.ThreatReading> sharedThreatReadings(double radius) {
        if (this.threatReadingsTick != this.level().getGameTime() || this.threatReadingsRadius < radius) {
            return null;
        }
        if (this.threatReadingsRadius == radius) {
            return this.threatReadings;
        }
        AABB within = this.getBoundingBox().inflate(radius);
        List<CompanionThreatSensor.ThreatReading> narrowed = new ArrayList<>(this.threatReadings.size());
        for (CompanionThreatSensor.ThreatReading reading : this.threatReadings) {
            if (within.intersects(reading.hostile().getBoundingBox())) {
                narrowed.add(reading);
            }
        }
        return narrowed;
    }

    public void rememberThreatReadings(double radius, List<CompanionThreatSensor.ThreatReading> readings) {
        this.threatReadingsTick = this.level().getGameTime();
        this.threatReadingsRadius = radius;
        this.threatReadings = readings;
    }

    public static final float WORK_PROBE_RANGE = 48.0F;
    public static final int WORK_PROBE_NODES = 384;

    public boolean canProbePathNow() {
        return !(this.getNavigation() instanceof CompanionPathNavigation navigation) || navigation.canSearchNow();
    }

    public boolean moveToWithMinimumSearchNodes(double x, double y, double z, double speed, int minimumNodes) {
        if (this.getNavigation() instanceof CompanionPathNavigation navigation) {
            return navigation.moveToWithMinimumSearchNodes(x, y, z, speed, minimumNodes);
        }
        return this.getNavigation().moveTo(x, y, z, speed);
    }

    @Nullable
    public Path probePath(BlockPos target, int accuracy, float range, int maxVisitedNodes) {
        if (this.getNavigation() instanceof CompanionPathNavigation navigation) {
            return navigation.createProbePath(target, accuracy, range, maxVisitedNodes);
        }
        return this.getNavigation().createPath(target, accuracy);
    }

    @Nullable
    public Path probePath(Set<BlockPos> targets, int accuracy, float range, int maxVisitedNodes) {
        if (this.getNavigation() instanceof CompanionPathNavigation navigation) {
            return navigation.createProbePath(targets, accuracy, range, maxVisitedNodes);
        }
        return this.getNavigation().createPath(targets, accuracy);
    }

    @Nullable
    public Path probePath(Entity target, int accuracy, float range, int maxVisitedNodes) {
        if (this.getNavigation() instanceof CompanionPathNavigation navigation) {
            return navigation.createProbePath(target, accuracy, range, maxVisitedNodes);
        }
        return this.getNavigation().createPath(target, accuracy);
    }

    public boolean isWorkTargetReachable(BlockPos target, double arrivalRangeSqr) {
        if (!this.canProbePathNow()) {
            return true;
        }
        return isPathUsable(this.probePath(target, 1, WORK_PROBE_RANGE, WORK_PROBE_NODES), target, arrivalRangeSqr);
    }

    public boolean isWorkTargetReachable(Entity target, double arrivalRangeSqr) {
        if (!this.canProbePathNow()) {
            return true;
        }
        return isPathUsable(this.probePath(target, 1, WORK_PROBE_RANGE, WORK_PROBE_NODES), target.blockPosition(), arrivalRangeSqr);
    }

    private float getCompanionAttackStrengthDelay() {
        return (float) (1.0D / this.getAttributeValue(Attributes.ATTACK_SPEED) * 20.0D);
    }

    public boolean isAttackReady() {
        return this.attackStrengthTicker >= this.getCompanionAttackStrengthDelay();
    }

    public boolean wieldsMeleeWeapon() {
        return isMeleeWeapon(this.getItemBySlot(EquipmentSlot.MAINHAND));
    }

    private static final int CASTER_READINESS_REFRESH_TICKS = 10;
    private long casterMeleeFallbackUntil;
    private boolean casterEngaged;
    private long casterReadinessCheckTick = Long.MIN_VALUE / 4;
    private boolean casterKnowsSpells;
    private boolean casterHasReadySpell;

    public boolean fightsAsCaster() {
        return this.refreshCasterState() && this.casterKnowsSpells && (this.casterEngaged || this.casterHasReadySpell);
    }

    public boolean keepsCasterDistance() {
        return this.refreshCasterState() && this.casterKnowsSpells;
    }

    private boolean refreshCasterState() {
        if (!this.getProfile().castsFromDistance()) {
            return false;
        }
        long now = this.level().getGameTime();
        if (now < this.casterMeleeFallbackUntil) {
            return false;
        }
        if (now - this.casterReadinessCheckTick >= CASTER_READINESS_REFRESH_TICKS) {
            this.casterReadinessCheckTick = now;
            SpellcastingIntegration.Readiness readiness = CompanionSpells.readiness(this, SpellcastingIntegration.Role.ATTACK);
            this.casterKnowsSpells = readiness != SpellcastingIntegration.Readiness.NO_SPELLS;
            this.casterHasReadySpell = readiness == SpellcastingIntegration.Readiness.READY;
        }
        return true;
    }

    public void setCasterEngaged(boolean engaged) {
        this.casterEngaged = engaged;
    }

    public void fallBackToMeleeUntil(long gameTime) {
        this.casterMeleeFallbackUntil = gameTime;
        this.casterEngaged = false;
    }

    public boolean leavesMainHandAlone() {
        return this.getProfile().castsFromDistance();
    }

    public Optional<Entity> bodyPartInReach(LivingEntity creature) {
        return BodyParts.nearestWithin(creature, this.getEyePosition(), this.reachAgainstBodyParts());
    }

    public boolean couldStrikeABodyPartStandingAt(BlockPos feetCell, LivingEntity creature) {
        Vec3 eyes = Vec3.atBottomCenterOf(feetCell).add(0.0D, this.getEyeHeight(), 0.0D);
        return BodyParts.nearestWithin(creature, eyes, this.reachAgainstBodyParts()).isPresent();
    }

    private double reachAgainstBodyParts() {
        double bridgedReach = this.wieldsMeleeWeapon() ? CompanionCombat.integration().meleeReach(this) : 0.0D;
        return Math.max(bridgedReach, this.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
    }

    public boolean canSeeToStrike(LivingEntity target) {
        Optional<Entity> part = this.bodyPartInReach(target);
        if (part.isEmpty()) {
            return this.getSensing().hasLineOfSight(target);
        }
        Vec3 eyes = this.getEyePosition();
        ClipContext toThePart = new ClipContext(
                eyes, BodyParts.nearestPointOf(part.get(), eyes), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this);
        return this.level().clip(toThePart).getType() == HitResult.Type.MISS;
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        if (BodyParts.isMadeOfParts(target)) {
            return this.bodyPartInReach(target).isPresent();
        }
        if (this.wieldsMeleeWeapon()) {
            double reach = CompanionCombat.integration().meleeReach(this);
            if (reach > 0.0D) {
                return this.distanceToSqr(target) <= reach * reach;
            }
            return super.isWithinMeleeAttackRange(target);
        }
        return this.getAttackBoundingBox().intersects(target.getHitbox());
    }

    public static final int PARRY_WINDOW_TICKS = 12;
    private long shieldRaisedGameTime = Long.MIN_VALUE / 4;

    public boolean hasShieldInOffhand() {
        return this.getItemBySlot(EquipmentSlot.OFFHAND).getItem() instanceof ShieldItem;
    }

    public boolean isGuardingWithShield() {
        return this.isUsingItem()
                && this.getUsedItemHand() == InteractionHand.OFF_HAND
                && this.getUseItem().getItem() instanceof ShieldItem;
    }

    public void raiseShield() {
        if (this.isUsingItem() || !this.hasShieldInOffhand()) {
            return;
        }
        this.startUsingItem(InteractionHand.OFF_HAND);
        this.shieldRaisedGameTime = this.level().getGameTime();
        this.debugCombatLog("shield raised");
    }

    public void reopenParryWindow() {
        if (!this.isGuardingWithShield()) {
            return;
        }
        this.stopUsingItem();
        this.startUsingItem(InteractionHand.OFF_HAND);
        this.shieldRaisedGameTime = this.level().getGameTime();
        this.debugCombatLog("shield re-raised for a wind-up");
    }

    public boolean isHoldingGuard() {
        return this.isGuardingWithShield() && this.ticksSinceShieldRaised() <= PARRY_WINDOW_TICKS;
    }

    public void lowerShield() {
        if (this.isGuardingWithShield()) {
            this.debugCombatLog("shield lowered after {} ticks", this.ticksSinceShieldRaised());
            this.stopUsingItem();
        }
    }

    public long ticksSinceShieldRaised() {
        return this.level().getGameTime() - this.shieldRaisedGameTime;
    }

    public boolean isInParryWindow() {
        return this.isBlocking() && this.ticksSinceShieldRaised() <= PARRY_WINDOW_TICKS;
    }

    public void onParried(LivingEntity attacker, float negatedDamage) {
        this.debugCombatLog("shield parry: negated {} from {} ({} ticks after raising)", negatedDamage, attacker, this.ticksSinceShieldRaised());
        if (attacker != null) {
            CompanionCombat.integration().onParry(this, attacker);
        }
    }

    private void performSweepAttack(ServerLevel serverLevel, Entity primaryTarget, float damage, DamageSource damageSource) {
        float sweepDamageBase = 1.0F + (float) this.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO) * damage;
        double reachSqr = Mth.square(this.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
        for (LivingEntity nearby : this.level().getEntitiesOfClass(LivingEntity.class, primaryTarget.getBoundingBox().inflate(1.0D, 0.25D, 1.0D))) {
            if (nearby == this || nearby == primaryTarget || this.isAlliedTo(nearby)
                    || !SparringEngagement.mayStrike(this, nearby)
                    || (nearby instanceof ArmorStand armorStand && armorStand.isMarker())
                    || this.distanceToSqr(nearby) >= reachSqr) {
                continue;
            }
            float secondaryDamage = EnchantmentHelper.modifyDamage(serverLevel, this.getWeaponItem(), nearby, damageSource, sweepDamageBase);
            nearby.knockback(
                    0.4F,
                    Mth.sin(this.getYRot() * (float) (Math.PI / 180.0)),
                    -Mth.cos(this.getYRot() * (float) (Math.PI / 180.0))
            );
            nearby.hurt(damageSource, secondaryDamage);
            EnchantmentHelper.doPostAttackEffects(serverLevel, nearby, damageSource);
        }

        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.0F);

        double facingX = -Mth.sin(this.getYRot() * (float) (Math.PI / 180.0));
        double facingZ = Mth.cos(this.getYRot() * (float) (Math.PI / 180.0));
        serverLevel.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX() + facingX, this.getY(0.5), this.getZ() + facingZ, 0, facingX, 0.0, facingZ, 0.0);
    }

    public int findBestHealingItemSlot() {
        int plainFoodFallback = -1;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (candidate.isEmpty()) {
                continue;
            }
            FoodProperties foodProperties = candidate.getFoodProperties(this);
            if (foodProperties != null) {
                if (!FoodRules.isSafeToEat(this, candidate)) {
                    continue;
                }
                if (!foodProperties.effects().isEmpty()) {
                    return i;
                }
                if (plainFoodFallback < 0) {
                    plainFoodFallback = i;
                }
                continue;
            }
            if (candidate.getItem() instanceof PotionItem && hasRealEffects(candidate)) {
                return i;
            }
        }
        return plainFoodFallback;
    }

    private static boolean hasRealEffects(ItemStack potionStack) {
        PotionContents potionContents = potionStack.get(DataComponents.POTION_CONTENTS);
        if (potionContents == null) {
            return false;
        }
        for (MobEffectInstance ignored : potionContents.getAllEffects()) {
            return true;
        }
        return false;
    }

    public boolean drinkPotion(ItemStack stack) {
        if (!hasRealEffects(stack)) {
            return false;
        }
        if (!this.level().isClientSide()) {
            PotionContents potionContents = stack.get(DataComponents.POTION_CONTENTS);
            potionContents.forEachEffect(effect -> {
                if (effect.getEffect().value().isInstantenous()) {
                    effect.getEffect().value().applyInstantenousEffect(null, null, this, effect.getAmplifier(), 1.0D);
                } else {
                    this.addEffect(effect);
                }
            });
        }
        stack.consume(1, this);
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isProtectedFromDamageBy(source.getEntity())) {
            return false;
        }
        float healthBefore = this.getHealth();
        boolean landed;
        this.sleep.damageStarted();
        try {
            landed = super.hurt(source, amount);
        } finally {
            this.sleep.damageFinished();
        }
        this.debugCombatLog(
                "companion hurt: source={} rawAmount={} armor={} armorToughness={} health={}->{}",
                source, amount, this.getArmorValue(), this.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
                healthBefore, this.getHealth()
        );
        return landed;
    }

    public boolean trySwapToBetterMainhand() {
        if (this.leavesMainHandAlone()) {
            return false;
        }
        ItemStack currentMainhand = this.getItemBySlot(EquipmentSlot.MAINHAND);

        boolean currentIsRanged = isRangedWeapon(currentMainhand);
        boolean currentIsMelee = isMeleeWeapon(currentMainhand);
        int bestIndex = -1;
        ItemStack best = ItemStack.EMPTY;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (!isMeleeWeapon(candidate) && !isRangedWeapon(candidate)) {
                continue;
            }
            if (currentIsRanged && isMeleeWeapon(candidate)) {
                continue;
            }
            if (currentIsMelee && isRangedWeapon(candidate)) {
                continue;
            }
            if (!currentIsRanged && !currentIsMelee) {

                CombatProfile profile = this.getProfile();
                if (!profile.allowsBow() && isRangedWeapon(candidate)) {
                    continue;
                }
                if (profile.fightsFromRange() && isMeleeWeapon(candidate)) {
                    continue;
                }
            }

            ItemStack baseline = best.isEmpty() ? currentMainhand : best;
            if (this.canReplaceCurrentItem(candidate, baseline)) {
                bestIndex = i;
                best = candidate;
            }
        }
        if (bestIndex < 0) {
            return false;
        }
        this.inventory.setItem(bestIndex, currentMainhand);
        this.setItemSlot(EquipmentSlot.MAINHAND, best);
        this.debugCombatLog(
                "weapon swap: {} -> {} (from hotbar slot {})",
                currentMainhand, best, bestIndex
        );
        return true;
    }

    public static boolean isMeleeWeapon(ItemStack stack) {
        return CompanionWeapons.isMeleeWeapon(stack);
    }

    public static boolean isRangedWeapon(ItemStack stack) {
        return CompanionWeapons.isRangedWeapon(stack);
    }

    @Override
    protected boolean canReplaceCurrentItem(ItemStack candidate, ItemStack existing) {
        if (existing.isEmpty()
                || CompanionWeapons.vanillaUpgradeRulesCompare(candidate, existing)
                || !isMeleeWeapon(candidate)
                || !isMeleeWeapon(existing)) {
            return super.canReplaceCurrentItem(candidate, existing);
        }
        double baseDamage = this.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
        double candidateDamage = CompanionWeapons.attackDamageWith(candidate, baseDamage);
        double existingDamage = CompanionWeapons.attackDamageWith(existing, baseDamage);
        if (candidateDamage != existingDamage) {
            return candidateDamage > existingDamage;
        }
        return this.canReplaceEqualItem(candidate, existing);
    }

    public boolean trySwapToWeaponOfCategory(Predicate<ItemStack> categoryFilter) {
        ItemStack currentMainhand = this.getItemBySlot(EquipmentSlot.MAINHAND);
        int bestIndex = -1;
        ItemStack best = ItemStack.EMPTY;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (!candidate.isEmpty() && categoryFilter.test(candidate) && this.canReplaceCurrentItem(candidate, best)) {
                bestIndex = i;
                best = candidate;
            }
        }
        if (bestIndex < 0) {
            return false;
        }
        this.inventory.setItem(bestIndex, currentMainhand);

        this.setItemSlot(EquipmentSlot.MAINHAND, best);
        this.debugCombatLog(
                "weapon category switch: {} -> {} (from hotbar slot {})",
                currentMainhand, best, bestIndex
        );
        return true;
    }

    public boolean trySwapToToolType(Class<? extends Item> toolClass) {
        return this.takeInHand(stack -> toolClass.isInstance(stack.getItem()));
    }

    public boolean trySwapToToolForDrops(Class<? extends Item> toolClass, BlockState state) {
        return this.takeInHand(stack -> toolClass.isInstance(stack.getItem()) && stack.isCorrectToolForDrops(state))
                || this.trySwapToToolType(toolClass);
    }

    private boolean takeInHand(Predicate<ItemStack> wanted) {
        if (wanted.test(this.getItemBySlot(EquipmentSlot.MAINHAND))) {
            return true;
        }
        return this.trySwapToWeaponOfCategory(wanted) || this.tryTakeFromTheBag(wanted);
    }

    private boolean tryTakeFromTheBag(Predicate<ItemStack> wanted) {
        int bagSlot = this.bagSlotItCanTakeFrom(wanted);
        if (bagSlot < 0) {
            return false;
        }
        ItemStack held = this.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack taken = this.inventory.getItem(bagSlot);
        this.inventory.setItem(bagSlot, ItemStack.EMPTY);
        if (!held.isEmpty()) {
            this.inventory.setItem(this.firstEmptyHotbarSlot(), held);
        }
        this.setItemSlot(EquipmentSlot.MAINHAND, taken);
        return true;
    }

    private int bagSlotItCanTakeFrom(Predicate<ItemStack> wanted) {
        if (!this.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty() && this.firstEmptyHotbarSlot() < 0) {
            return -1;
        }
        int bestSlot = -1;
        ItemStack best = ItemStack.EMPTY;
        for (int slot = HOTBAR_SIZE; slot < this.inventory.getContainerSize(); slot++) {
            ItemStack candidate = this.inventory.getItem(slot);
            if (!candidate.isEmpty() && wanted.test(candidate) && this.canReplaceCurrentItem(candidate, best)) {
                bestSlot = slot;
                best = candidate;
            }
        }
        return bestSlot;
    }

    private int firstEmptyHotbarSlot() {
        for (int slot = 0; slot < HOTBAR_SIZE; slot++) {
            if (this.inventory.getItem(slot).isEmpty()) {
                return slot;
            }
        }
        return -1;
    }

    public boolean hasToolType(Class<? extends Item> toolClass) {
        return this.hasToolMatching(toolClass, stack -> true);
    }

    public boolean hasToolForDrops(Class<? extends Item> toolClass, BlockState state) {
        return this.hasToolMatching(toolClass, stack -> stack.isCorrectToolForDrops(state));
    }

    private boolean hasToolMatching(Class<? extends Item> toolClass, Predicate<ItemStack> filter) {
        Predicate<ItemStack> wanted = stack -> toolClass.isInstance(stack.getItem()) && filter.test(stack);
        if (wanted.test(this.getItemBySlot(EquipmentSlot.MAINHAND))) {
            return true;
        }
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (!candidate.isEmpty() && wanted.test(candidate)) {
                return true;
            }
        }
        return this.bagSlotItCanTakeFrom(wanted) >= 0;
    }

    public static boolean isPathUsable(@Nullable Path path, BlockPos target, double rangeSqr) {
        if (path == null || path.getNodeCount() == 0) {
            return false;
        }
        if (path.canReach()) {
            return true;
        }
        BlockPos end = path.getNode(path.getNodeCount() - 1).asBlockPos();
        return end.distSqr(target) <= rangeSqr;
    }

    private void syncOffhandShieldToWeaponCategory() {
        ItemStack offhand = this.getItemBySlot(EquipmentSlot.OFFHAND);
        ItemStack mainhand = this.getItemBySlot(EquipmentSlot.MAINHAND);
        boolean mainhandNeedsBothHands = isRangedWeapon(mainhand) || CompanionWeapons.occupiesBothHands(mainhand);
        if (mainhandNeedsBothHands && offhand.getItem() instanceof ShieldItem) {
            int emptySlot = this.findInventorySlot(ItemStack::isEmpty);
            if (emptySlot >= 0) {
                this.inventory.setItem(emptySlot, offhand);
                this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            }
        } else if (!mainhandNeedsBothHands && offhand.isEmpty()) {
            int shieldSlot = this.findInventorySlot(stack -> stack.getItem() instanceof ShieldItem);
            if (shieldSlot >= 0) {
                ItemStack shield = this.inventory.getItem(shieldSlot);
                this.inventory.setItem(shieldSlot, ItemStack.EMPTY);
                this.setItemSlot(EquipmentSlot.OFFHAND, shield);
            }
        }
    }

    private int findInventorySlot(Predicate<ItemStack> filter) {
        int totalSlots = HOTBAR_SIZE + MAIN_INV_SIZE;
        for (int i = 0; i < totalSlots; i++) {
            if (filter.test(this.inventory.getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    private static final double ARROW_GRAVITY = 0.05D;
    private static final double ARROW_DRAG = 0.99D;

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        ItemStack weapon = this.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack ammo = this.selectArrow();
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, ammo, velocity, weapon);

        if (velocity == 1.0F) {
            arrow.setCritArrow(true);
        }
        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333333333333333) - arrow.getY();
        double dz = target.getZ() - this.getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        float launchSpeed = velocity * 3.0F * (float) this.growthRuntime.active().arrowSpeedMultiplier();
        double verticalLaunchComponent = solveVerticalLaunchComponent(horizontalDistance, dy, launchSpeed);
        arrow.shoot(dx, verticalLaunchComponent, dz, launchSpeed, 1.0F);
        this.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (this.getRandom().nextFloat() * 0.4F + 0.8F));
        this.level().addFreshEntity(arrow);
        this.debugCombatLog("ranged attack: target={} ammo={} power={}", target, ammo, velocity);
    }

    private static double solveVerticalLaunchComponent(double horizontalDistance, double heightDifference, float speed) {
        if (horizontalDistance < 1.0e-3D) {
            return heightDifference;
        }

        double low = heightDifference;
        double high = heightDifference + horizontalDistance * 3.0D;
        for (int i = 0; i < 24; i++) {
            double mid = (low + high) / 2.0D;
            double landingHeight = simulateLandingHeight(horizontalDistance, mid, speed);
            if (landingHeight < heightDifference) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return (low + high) / 2.0D;
    }

    private static double simulateLandingHeight(double horizontalDistance, double verticalComponent, float speed) {
        double magnitude = Math.sqrt(horizontalDistance * horizontalDistance + verticalComponent * verticalComponent);
        double vx = horizontalDistance / magnitude * speed;
        double vy = verticalComponent / magnitude * speed;
        double x = 0.0D;
        double y = 0.0D;

        for (int tick = 0; tick < 200 && x < horizontalDistance; tick++) {
            x += vx;
            y += vy;
            vx *= ARROW_DRAG;
            vy = vy * ARROW_DRAG - ARROW_GRAVITY;
        }
        return y;
    }

    private ItemStack selectArrow() {
        int bestIndex = -1;
        double bestDamage = -1.0D;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack candidate = this.inventory.getItem(i);
            if (candidate.isEmpty() || !(candidate.getItem() instanceof ArrowItem arrowItem)) {
                continue;
            }

            AbstractArrow testArrow = arrowItem.createArrow(this.level(), candidate, this, null);
            double damage = testArrow.getBaseDamage();
            testArrow.discard();
            if (damage > bestDamage) {
                bestDamage = damage;
                bestIndex = i;
            }
        }
        if (bestIndex < 0) {

            return new ItemStack(Items.ARROW);
        }
        return this.inventory.removeItem(bestIndex, 1);
    }

    public CompanionGrowth growth() {
        return this.growth;
    }

    public GrowthKeepsake keepsake() {
        return this.keepsake;
    }

    public GrowthRuntime growthRuntime() {
        return this.growthRuntime;
    }

    public RelationshipData getRelationship(UUID playerId) {
        return this.relationships.getOrDefault(playerId, RelationshipData.EMPTY);
    }

    public void setRelationship(UUID playerId, RelationshipData data) {
        this.relationships.put(playerId, data);
    }

    public RelationshipTier adjustRelationshipPoints(UUID playerId, int delta) {
        RelationshipData current = this.getRelationship(playerId);
        RelationshipTier oldTier = current.tier();
        RelationshipData updated = current.withPoints(Math.max(0, current.points() + delta));
        this.setRelationship(playerId, updated);
        RelationshipTier newTier = updated.tier();
        this.refreshOwnerRelationshipTierSync();
        if (newTier != oldTier && !this.level().isClientSide()) {
            NeoForge.EVENT_BUS.post(new RelationshipTierChangeEvent(this, playerId, oldTier, newTier));
        }
        return newTier;
    }

    private void tickPassiveBond() {
        if (this.level() instanceof ServerLevel serverLevel && this.isTame()) {
            this.applyPassiveBond(serverLevel.getGameTime());
        }
    }

    public int applyPassiveBond(long gameTime) {
        int points = this.passiveBond.pass(gameTime, this.isTogetherWithOwner());
        UUID ownerId = this.getOwnerUUID();
        if (ownerId == null) {
            return 0;
        }
        for (int point = 0; point < points; point++) {
            this.adjustRelationshipPoints(ownerId, 1);
        }
        return points;
    }

    private boolean isTogetherWithOwner() {
        if (!(this.getOwner() instanceof ServerPlayer owner)) {
            return false;
        }
        return new PassiveBond.Circumstances(
                this.getMode() == CompanionMode.FOLLOW,
                this.isSleeping(),
                owner.isAlive(),
                owner.isSpectator(),
                owner.distanceToSqr(this)
        ).together();
    }

    private void refreshOwnerRelationshipTierSync() {
        if (this.level().isClientSide()) {
            return;
        }
        UUID ownerId = this.getOwnerUUID();
        RelationshipTier tier = ownerId != null ? this.getRelationship(ownerId).tier() : RelationshipTier.STRANGER;
        this.entityData.set(DATA_OWNER_RELATIONSHIP_TIER, tier.ordinal());
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isTame() && this.isOwnedBy(player)) {
            Optional<GiftCategory> gift = GiftCategoryResolver.resolve(stack);
            CompanionClick.Action action = CompanionClick.byTheOwner(
                    InteractionStyles.of(player.getUUID()), player.isShiftKeyDown(), stack.isEmpty(), gift.isPresent());
            if (action == CompanionClick.Action.NOTHING) {
                return super.mobInteract(player, hand);
            }
            if (!this.level().isClientSide()) {
                if (action == CompanionClick.Action.GIVE) {
                    this.receiveGift(player, stack, gift.get());
                } else if (action == CompanionClick.Action.TALK) {
                    this.speakLine(player, DialogueCategory.UNGATED, "greeting");
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (!stack.isEmpty()) {
            return super.mobInteract(player, hand);
        }

        if (!this.isTame()) {
            if (player instanceof ServerPlayer serverPlayer) {
                if (!CompanionParty.mayClaimAnother(serverPlayer.getServer(), serverPlayer.getUUID())) {
                    player.displayClientMessage(Component.translatable("dropzone.message.server.companion_limit", DropzoneServerConfig.companionLimit()), true);
                    return InteractionResult.SUCCESS;
                }
                this.tame(player);
                if (CompanionParty.tryJoin(this, serverPlayer)) {
                    player.displayClientMessage(Component.translatable("dropzone.message.now_following"), true);
                } else {
                    this.setMode(CompanionMode.STAY);
                    player.displayClientMessage(Component.translatable("dropzone.message.party_full_tamed", this.getName(),
                            CompanionParty.followerCount(serverPlayer.getServer(), serverPlayer.getUUID()), CompanionParty.followerLimit()), true);
                }
            }
            return InteractionResult.SUCCESS;
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Mode", this.getMode().name());
        if (this.stayPost != null) {
            tag.put("StayPost", NbtUtils.writeBlockPos(this.stayPost));
        }
        this.sparring.save(tag);
        tag.putString("SparringRecord", this.entityData.get(DATA_SPARRING_RECORD));
        tag.putString("Stance", this.getStance().name());
        tag.putString("Profile", this.getStoredProfile().name());
        tag.putString("TetherDistance", this.getTetherDistance().name());
        tag.putString("LowHealthResponse", this.getLowHealthResponse().name());
        tag.putString("DodgeStyle", this.getDodgeStyle().name());
        tag.putString("GuardStyle", this.getGuardStyle().name());
        tag.putString("Passive", this.getPassive().name());
        tag.putString("FoodAtHand", this.getFoodAtHand().name());
        tag.putString("Attentiveness", this.getAttentiveness().name());
        tag.putLongArray("Noticing", this.noticing.ledger().toArray());
        if (!this.passiveBond.isFresh()) {
            tag.putLongArray(PASSIVE_BOND_TAG, this.passiveBond.toArray());
        }
        if (!this.growth.isEmpty() || !this.keepsake.isEmpty()) {
            CompoundTag growthTag = CompanionGrowthTag.save(this.growth);
            CompanionGrowthTag.putKeepsake(growthTag, this.keepsake, this.registryAccess());
            tag.put(CompanionGrowthTag.KEY, growthTag);
        }
        if (this.manualFormationSlot != null) {
            tag.putInt("FormationSlotCol", this.manualFormationSlot.col());
            tag.putInt("FormationSlotRow", this.manualFormationSlot.row());
        }

        tag.putString("SkinId", this.getSkinId());
        tag.putString("PersonalityId", this.getPersonalityId());
        tag.putString("CustomBio", this.entityData.get(DATA_CUSTOM_BIO));
        tag.putInt("DefeatCount", this.defeatCount);
        tag.putLong("GiftDay", this.dailyGiftAllowance.savedDay());
        tag.putInt("GiftsCountedThatDay", this.dailyGiftAllowance.savedCount());
        this.defeatRecovery.save(tag);
        this.ownerAbsence.save(tag);
        ListTag seenBiomesTag = new ListTag();
        for (NotableBiome biome : this.seenBiomes) {
            seenBiomesTag.add(StringTag.valueOf(biome.name()));
        }
        tag.put("SeenBiomes", seenBiomesTag);
        ListTag foundStructuresTag = new ListTag();
        for (NotableStructure structure : this.foundStructures) {
            foundStructuresTag.add(StringTag.valueOf(structure.name()));
        }
        tag.put("FoundStructures", foundStructuresTag);
        ListTag discoveredOresTag = new ListTag();
        for (ResourceLocation oreId : this.discoveredOres) {
            discoveredOresTag.add(StringTag.valueOf(oreId.toString()));
        }
        tag.put("DiscoveredOres", discoveredOresTag);
        tag.putString("SkinUrl", this.getSkinUrl());
        tag.putBoolean("SkinUrlSlim", this.isSkinUrlSlim());
        tag.putBoolean("AutoSkinEnabled", this.isAutoSkinEnabled());
        tag.putBoolean("LanternEnabled", this.isLanternEnabled());
        tag.putBoolean("ArmorHiddenHead", this.isArmorHidden(EquipmentSlot.HEAD));
        tag.putBoolean("ArmorHiddenChest", this.isArmorHidden(EquipmentSlot.CHEST));
        tag.putBoolean("ArmorHiddenLegs", this.isArmorHidden(EquipmentSlot.LEGS));
        tag.putBoolean("ArmorHiddenFeet", this.isArmorHidden(EquipmentSlot.FEET));

        this.getHomePos().ifPresent(pos -> {
            tag.put("HomePos", NbtUtils.writeBlockPos(pos));
            if (this.homeDimension != null) {
                tag.putString("HomeDimension", this.homeDimension.location().toString());
            }
        });
        tag.putInt("HomeRadius", this.getHomeRadius());
        tag.putInt("WorkRadius", this.getWorkRadius());
        tag.putBoolean("BreaksEnabled", this.isBreaksEnabled());
        tag.putBoolean("SparsOnItsOwn", this.sparsOnItsOwn());
        tag.putInt("BreakDurationTicks", this.getBreakDurationTicks());
        tag.putInt("JobTimerTicks", this.getJobTimerTicks());
        tag.putInt("WanderRadius", this.getWanderRadius());
        tag.putBoolean("DefendHome", this.isDutyEnabled(HomeDuty.DEFEND_HOME));
        tag.putBoolean("CropFarming", this.isDutyEnabled(HomeDuty.CROP_FARMING));
        tag.putBoolean("AnimalGathering", this.isDutyEnabled(HomeDuty.ANIMAL_GATHERING));
        tag.putBoolean("AssistStrangers", this.isCombatDutyEnabled(CombatDuty.ASSIST_STRANGERS));
        tag.putBoolean("RetaliateAgainstPlayers", this.isCombatDutyEnabled(CombatDuty.RETALIATE_AGAINST_PLAYERS));

        tag.putString("WorkJobTiers", this.entityData.get(DATA_WORK_JOB_TIERS));
        for (WorkJob job : WorkJob.values()) {
            tag.putBoolean("WorkEnabled." + job.name(), this.isJobEnabled(job));
            tag.putString("WorkSettings." + job.name(), this.getWorkJobSettings(job).encode());
        }
        tag.putInt(AdventureSettingsMigration.VERSION_KEY, AdventureSettingsMigration.CURRENT_VERSION);
        tag.putString("WorkWhitelist.MINING", encodeItemSet(this.getWorkJobWhitelist(WorkJob.MINING)));
        tag.putString("WorkBlacklist.MINING", encodeItemSet(this.getWorkJobBlacklist(WorkJob.MINING)));
        tag.putString("WorkWhitelist.FARMING", encodeItemSet(this.getWorkJobWhitelist(WorkJob.FARMING)));
        tag.putString("WorkBlacklist.FARMING", encodeItemSet(this.getWorkJobBlacklist(WorkJob.FARMING)));
        tag.putString("WorkWhitelist.WOOD_CUTTING", encodeItemSet(this.getWorkJobWhitelist(WorkJob.WOOD_CUTTING)));
        tag.putString("WorkBlacklist.WOOD_CUTTING", encodeItemSet(this.getWorkJobBlacklist(WorkJob.WOOD_CUTTING)));
        tag.putString("WorkWhitelist.COOKING", encodeItemSet(this.getWorkJobWhitelist(WorkJob.COOKING)));
        tag.putString("WorkWhitelist.SMELTING", encodeItemSet(this.getWorkJobWhitelist(WorkJob.SMELTING)));
        tag.putString("WorkWhitelist.CRAFTING", encodeItemSet(this.getWorkJobWhitelist(WorkJob.CRAFTING)));

        CompoundTag inventoryTag = new CompoundTag();
        ContainerHelper.saveAllItems(inventoryTag, this.inventory.getItems(), this.registryAccess());
        tag.put("CompanionInventory", inventoryTag);

        CompoundTag animalTagSlotTag = new CompoundTag();
        ContainerHelper.saveAllItems(animalTagSlotTag, this.animalTagSlot.getItems(), this.registryAccess());
        tag.put("AnimalTagSlot", animalTagSlotTag);
        tag.putLong("AnimalCopyReturnsAt", this.animalCopyReturnsAt);

        ListTag relationshipsTag = new ListTag();
        for (Map.Entry<UUID, RelationshipData> entry : this.relationships.entrySet()) {
            CompoundTag relationshipTag = entry.getValue().save();
            relationshipTag.putUUID("Player", entry.getKey());
            relationshipsTag.add(relationshipTag);
        }
        tag.put("Relationships", relationshipsTag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Mode")) {
            try {
                this.setMode(CompanionMode.valueOf(tag.getString("Mode")));
            } catch (IllegalArgumentException ignored) {
                this.setMode(CompanionMode.WANDER);
            }
        } else {
            this.setMode(CompanionMode.WANDER);
        }
        if (this.getMode() == CompanionMode.STAY) {
            NbtUtils.readBlockPos(tag, "StayPost").ifPresent(this::setStayPost);
        }
        this.sparring.load(tag);
        this.setSparringRecord(SparringRecord.decoded(tag.getString("SparringRecord")));
        if (tag.contains("Stance")) {
            try {
                this.setStance(CombatStance.valueOf(tag.getString("Stance")));
            } catch (IllegalArgumentException ignored) {
                this.setStance(CombatStance.REACTIVE);
            }
        }
        if (tag.contains("Profile")) {
            try {
                this.setProfile(CombatProfile.valueOf(tag.getString("Profile")));
            } catch (IllegalArgumentException ignored) {
                this.setProfile(CombatProfile.MELEE);
            }
        }
        if (tag.contains("LowHealthResponse")) {
            try {
                this.setLowHealthResponse(LowHealthResponse.valueOf(tag.getString("LowHealthResponse")));
            } catch (IllegalArgumentException ignored) {
                this.setLowHealthResponse(LowHealthResponse.RETREAT_TO_HEAL);
            }
        }
        if (tag.contains("DodgeStyle")) {
            try {
                this.setDodgeStyle(DodgeStyle.valueOf(tag.getString("DodgeStyle")));
            } catch (IllegalArgumentException ignored) {
                this.setDodgeStyle(DodgeStyle.NONE);
            }
        }
        if (tag.contains("GuardStyle")) {
            try {
                this.setGuardStyle(GuardStyle.valueOf(tag.getString("GuardStyle")));
            } catch (IllegalArgumentException ignored) {
                this.setGuardStyle(GuardStyle.NONE);
            }
        }
        if (tag.contains("Passive")) {
            try {
                this.setPassive(CompanionPassive.valueOf(tag.getString("Passive")));
            } catch (IllegalArgumentException ignored) {
                this.setPassive(CompanionPassive.NONE);
            }
        }
        if (tag.contains("Attentiveness")) {
            try {
                this.setAttentiveness(Attentiveness.valueOf(tag.getString("Attentiveness")));
            } catch (IllegalArgumentException ignored) {
                this.setAttentiveness(Attentiveness.NORMAL);
            }
        }
        this.noticing.ledger().restore(tag.getLongArray("Noticing"));
        this.passiveBond.restore(tag.getLongArray(PASSIVE_BOND_TAG));
        this.growth = tag.contains(CompanionGrowthTag.KEY, 10)
                ? CompanionGrowthTag.load(tag.getCompound(CompanionGrowthTag.KEY))
                : new CompanionGrowth();
        this.keepsake = tag.contains(CompanionGrowthTag.KEY, 10)
                ? CompanionGrowthTag.loadKeepsake(tag.getCompound(CompanionGrowthTag.KEY), this.registryAccess())
                : new GrowthKeepsake();
        if (tag.contains("TetherDistance")) {
            try {
                this.setTetherDistance(TetherDistance.valueOf(tag.getString("TetherDistance")));
            } catch (IllegalArgumentException ignored) {
                this.setTetherDistance(TetherDistance.DEFAULT);
            }
        }
        if (tag.contains("FoodAtHand")) {
            try {
                this.setFoodAtHand(FoodAtHand.valueOf(tag.getString("FoodAtHand")));
            } catch (IllegalArgumentException ignored) {
                this.setFoodAtHand(FoodAtHand.DEFAULT);
            }
        }
        this.manualFormationSlot = tag.contains("FormationSlotCol") && tag.contains("FormationSlotRow")
                ? FormationSlot.of(tag.getInt("FormationSlotCol"), tag.getInt("FormationSlotRow")).orElse(null)
                : null;
        if (tag.contains("SkinId")) {
            this.setSkinId(tag.getString("SkinId"));
        }
        if (tag.contains("PersonalityId")) {
            this.setPersonalityId(tag.getString("PersonalityId"));
        }
        if (tag.contains("CustomBio")) {
            this.setCustomBio(tag.getString("CustomBio"));
        }
        if (tag.contains("GiftDay")) {
            this.dailyGiftAllowance.restore(tag.getLong("GiftDay"), tag.getInt("GiftsCountedThatDay"));
        }
        if (tag.contains("DefeatCount")) {
            this.defeatCount = tag.getInt("DefeatCount");
        }
        this.defeatRecovery.load(tag);
        this.ownerAbsence.load(tag);
        this.seenBiomes.clear();
        ListTag seenBiomesTag = tag.getList("SeenBiomes", 8);
        for (int i = 0; i < seenBiomesTag.size(); i++) {
            try {
                this.seenBiomes.add(NotableBiome.valueOf(seenBiomesTag.getString(i)));
            } catch (IllegalArgumentException ignoredUnknownBiomeName) {
                continue;
            }
        }
        this.foundStructures.clear();
        ListTag foundStructuresTag = tag.getList("FoundStructures", 8);
        for (int i = 0; i < foundStructuresTag.size(); i++) {
            try {
                this.foundStructures.add(NotableStructure.valueOf(foundStructuresTag.getString(i)));
            } catch (IllegalArgumentException ignoredUnknownStructureName) {
                continue;
            }
        }
        if (tag.contains("DiscoveredOres")) {
            this.discoveredOres.clear();
            ListTag discoveredOresTag = tag.getList("DiscoveredOres", 8);
            for (int i = 0; i < discoveredOresTag.size(); i++) {
                this.discoveredOres.add(ResourceLocation.parse(discoveredOresTag.getString(i)));
            }
        }
        if (tag.contains("SkinUrl")) {
            this.setSkinUrl(tag.getString("SkinUrl"));
        }
        if (tag.contains("SkinUrlSlim")) {
            this.setSkinUrlSlim(tag.getBoolean("SkinUrlSlim"));
        }
        if (tag.contains("AutoSkinEnabled")) {
            this.setAutoSkinEnabled(tag.getBoolean("AutoSkinEnabled"));
        }
        if (tag.contains("LanternEnabled")) {
            this.setLanternEnabled(tag.getBoolean("LanternEnabled"));
        }
        if (tag.contains("ArmorHiddenHead")) {
            this.setArmorHidden(EquipmentSlot.HEAD, tag.getBoolean("ArmorHiddenHead"));
        }
        if (tag.contains("ArmorHiddenChest")) {
            this.setArmorHidden(EquipmentSlot.CHEST, tag.getBoolean("ArmorHiddenChest"));
        }
        if (tag.contains("ArmorHiddenLegs")) {
            this.setArmorHidden(EquipmentSlot.LEGS, tag.getBoolean("ArmorHiddenLegs"));
        }
        if (tag.contains("ArmorHiddenFeet")) {
            this.setArmorHidden(EquipmentSlot.FEET, tag.getBoolean("ArmorHiddenFeet"));
        }
        if (tag.contains("CompanionInventory")) {
            ContainerHelper.loadAllItems(tag.getCompound("CompanionInventory"), this.inventory.getItems(), this.registryAccess());
        }
        if (tag.contains("AnimalTagSlot")) {
            ContainerHelper.loadAllItems(tag.getCompound("AnimalTagSlot"), this.animalTagSlot.getItems(), this.registryAccess());
        }
        this.animalCopyReturnsAt = tag.getLong("AnimalCopyReturnsAt");
        this.relationships.clear();
        if (tag.contains("Relationships")) {
            ListTag relationshipsTag = tag.getList("Relationships", 10);
            for (int i = 0; i < relationshipsTag.size(); i++) {
                CompoundTag relationshipTag = relationshipsTag.getCompound(i);
                if (relationshipTag.hasUUID("Player")) {
                    this.relationships.put(relationshipTag.getUUID("Player"), RelationshipData.load(relationshipTag));
                }
            }
        }
        this.refreshOwnerRelationshipTierSync();
        if (!this.level().isClientSide()) {
            this.growthRuntime.refresh(this);
            if (tag.contains("Health", 99)) {
                this.setHealth(tag.getFloat("Health"));
            }
        }

        NbtUtils.readBlockPos(tag, "HomePos").ifPresent(pos -> {
            this.entityData.set(DATA_HOME_POS, Optional.of(pos));
            if (tag.contains("HomeDimension")) {
                try {
                    this.homeDimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("HomeDimension")));
                } catch (RuntimeException ignored) {

                    this.homeDimension = null;
                }
            }
        });
        if (tag.contains("HomeRadius")) {
            this.setHomeRadius(tag.getInt("HomeRadius"));
        }
        if (tag.contains("WorkRadius")) {
            this.setWorkRadius(tag.getInt("WorkRadius"));
        }
        if (tag.contains("BreaksEnabled")) {
            this.setBreaksEnabled(tag.getBoolean("BreaksEnabled"));
        }
        if (tag.contains("SparsOnItsOwn")) {
            this.setSparsOnItsOwn(tag.getBoolean("SparsOnItsOwn"));
        }
        if (tag.contains("BreakDurationTicks")) {
            this.setBreakDurationTicks(tag.getInt("BreakDurationTicks"));
        }
        if (tag.contains("JobTimerTicks")) {
            this.setJobTimerTicks(tag.getInt("JobTimerTicks"));
        }
        if (tag.contains("WanderRadius")) {
            this.setWanderRadius(tag.getInt("WanderRadius"));
        }
        if (tag.contains("DefendHome")) {
            this.setDutyEnabled(HomeDuty.DEFEND_HOME, tag.getBoolean("DefendHome"));
        }
        if (tag.contains("CropFarming")) {
            this.setDutyEnabled(HomeDuty.CROP_FARMING, tag.getBoolean("CropFarming"));
        }
        if (tag.contains("AnimalGathering")) {
            this.setDutyEnabled(HomeDuty.ANIMAL_GATHERING, tag.getBoolean("AnimalGathering"));
        }
        if (tag.contains("AssistStrangers")) {
            this.setCombatDutyEnabled(CombatDuty.ASSIST_STRANGERS, tag.getBoolean("AssistStrangers"));
        }
        if (tag.contains("RetaliateAgainstPlayers")) {
            this.setCombatDutyEnabled(CombatDuty.RETALIATE_AGAINST_PLAYERS, tag.getBoolean("RetaliateAgainstPlayers"));
        }

        if (tag.contains("WorkJobTiers")) {
            this.entityData.set(DATA_WORK_JOB_TIERS, tag.getString("WorkJobTiers"));
        }
        for (WorkJob job : WorkJob.values()) {
            if (tag.contains("WorkEnabled." + job.name())) {
                this.setJobEnabled(job, tag.getBoolean("WorkEnabled." + job.name()));
            }
            if (tag.contains("WorkSettings." + job.name())) {
                this.setWorkJobSettings(job, WorkJobSettings.decode(tag.getString("WorkSettings." + job.name())));
            }
        }
        if (!tag.contains(AdventureSettingsMigration.VERSION_KEY)) {
            this.migrateAdventureSettings();
        }
        if (tag.contains("WorkWhitelist.MINING")) {
            this.setWorkJobWhitelist(WorkJob.MINING, decodeItemSet(tag.getString("WorkWhitelist.MINING")));
        }
        if (tag.contains("WorkBlacklist.MINING")) {
            this.setWorkJobBlacklist(WorkJob.MINING, decodeItemSet(tag.getString("WorkBlacklist.MINING")));
        }
        if (tag.contains("WorkWhitelist.FARMING")) {
            this.setWorkJobWhitelist(WorkJob.FARMING, decodeItemSet(tag.getString("WorkWhitelist.FARMING")));
        }
        if (tag.contains("WorkBlacklist.FARMING")) {
            this.setWorkJobBlacklist(WorkJob.FARMING, decodeItemSet(tag.getString("WorkBlacklist.FARMING")));
        }
        if (tag.contains("WorkWhitelist.WOOD_CUTTING")) {
            this.setWorkJobWhitelist(WorkJob.WOOD_CUTTING, decodeItemSet(tag.getString("WorkWhitelist.WOOD_CUTTING")));
        }
        if (tag.contains("WorkBlacklist.WOOD_CUTTING")) {
            this.setWorkJobBlacklist(WorkJob.WOOD_CUTTING, decodeItemSet(tag.getString("WorkBlacklist.WOOD_CUTTING")));
        }
        if (tag.contains("WorkWhitelist.COOKING")) {
            this.setWorkJobWhitelist(WorkJob.COOKING, decodeItemSet(tag.getString("WorkWhitelist.COOKING")));
        }
        if (tag.contains("WorkWhitelist.SMELTING")) {
            this.setWorkJobWhitelist(WorkJob.SMELTING, decodeItemSet(tag.getString("WorkWhitelist.SMELTING")));
        }
        if (tag.contains("WorkWhitelist.CRAFTING")) {
            this.setWorkJobWhitelist(WorkJob.CRAFTING, decodeItemSet(tag.getString("WorkWhitelist.CRAFTING")));
        }

        this.syncOffhandShieldToWeaponCategory();
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {

        return null;
    }

    @Override
    public boolean isFood(ItemStack stack) {

        return false;
    }
}
