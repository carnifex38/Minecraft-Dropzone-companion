package com.dorosz.dropzone.entity;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import com.dorosz.dropzone.growth.effect.DialogueWeights;
import com.dorosz.dropzone.social.NotableBiome;
import com.dorosz.dropzone.social.NotableStructure;
import com.dorosz.dropzone.social.PersonalityCompatibility;
import com.dorosz.dropzone.social.RelationshipTier;
import com.dorosz.dropzone.social.conversation.AdventureEvent;
import com.dorosz.dropzone.social.conversation.AdventureLog;
import com.dorosz.dropzone.social.conversation.ConversationBook;
import com.dorosz.dropzone.social.conversation.ConversationChoice;
import com.dorosz.dropzone.social.conversation.ConversationLedger;
import com.dorosz.dropzone.social.conversation.ConversationMood;
import com.dorosz.dropzone.social.conversation.ConversationPlanner;
import com.dorosz.dropzone.social.conversation.ConversationSituation;
import com.dorosz.dropzone.social.conversation.ConversationTopic;
import com.dorosz.dropzone.social.conversation.OwnerActivity;
import com.dorosz.dropzone.social.conversation.PlaceNames;
import com.dorosz.dropzone.social.notice.NoticeFloor;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;

public final class CompanionConversation {
    public record Result(boolean handled, Optional<String> line) {
        static final Result NOT_HANDLED = new Result(false, Optional.empty());
        static final Result HELD_BACK = new Result(true, Optional.empty());
    }

    public static final int PRIORITY_BIOME = 1;
    public static final int PRIORITY_FALL = 2;
    public static final int PRIORITY_STRUCTURE = 3;
    public static final int PRIORITY_SCARE = 4;
    public static final int PRIORITY_VOW = 5;
    private static final double WITNESS_RANGE = 32.0;

    private final CompanionEntity companion;

    CompanionConversation(CompanionEntity companion) {
        this.companion = companion;
    }

    Result tryTopic(ServerPlayer owner) {
        if (this.companion.isSleeping() || !(this.companion.level() instanceof ServerLevel level) || owner.level() != level) {
            return Result.NOT_HANDLED;
        }
        if (!this.companion.isWithinDialogueHearingRange(owner)) {
            return Result.NOT_HANDLED;
        }
        long now = level.getGameTime();
        ConversationLedger ledger = ConversationBook.of(owner.getUUID());
        if (!ledger.isOpen(now) || !NoticeFloor.isClear(owner.getUUID(), now)) {
            return Result.NOT_HANDLED;
        }
        List<CompanionEntity> neighbours = this.companion.topicNeighbours(level, owner);
        if (neighbours.isEmpty()) {
            return Result.NOT_HANDLED;
        }
        AdventureLog adventures = ConversationBook.adventuresOf(owner.getUUID());
        Optional<WorkJob> job = this.companion.activeWorkJob();
        CompanionEntity partner = neighbours.stream()
                .filter(neighbour -> adventures.bestFor(this.companion.getUUID(), neighbour.getUUID(), now).isPresent())
                .findFirst()
                .or(() -> job.isPresent()
                        ? neighbours.stream().filter(neighbour -> neighbour.activeWorkJob().isPresent()).findFirst()
                        : Optional.empty())
                .orElse(neighbours.get(0));
        ConversationSituation situation = this.situation(level, owner, partner, ledger, adventures, now);
        Optional<ConversationChoice> choice = ConversationPlanner.plan(situation, ledger, now, this.companion.getRandom()::nextDouble);
        if (choice.isEmpty()) {
            return Result.NOT_HANDLED;
        }
        ConversationTopic topic = choice.get().topic();
        RelationshipTier tier = this.companion.getRelationship(owner.getUUID()).tier();
        if (!this.companion.hasLinesFor(topic.openKey(), tier)) {
            return Result.NOT_HANDLED;
        }
        String weightKey = topic.isRecap() ? DialogueWeights.RETELLING : DialogueWeights.BANTER;
        if (!this.companion.passesChattinessRoll(weightKey) || !this.companion.tryConsumeBanterThrottle()) {
            return Result.HELD_BACK;
        }
        Optional<String> opener = this.companion.speakTopicLine(topic.openKey(), tier, -1L, (Object[]) topic.openerArgs(situation));
        if (opener.isEmpty()) {
            return Result.HELD_BACK;
        }
        ledger.recordTopic(topic, choice.get().subjectKey(), now);
        if (topic.isRecap()) {
            adventures.markHeardByAbsentees(Long.parseLong(choice.get().subjectKey()), neighbours.stream().map(CompanionEntity::getUUID).toList());
        }
        this.reply(partner, topic, tier, situation.ownerName());
        return new Result(true, opener);
    }

    private void reply(CompanionEntity partner, ConversationTopic topic, RelationshipTier tier, String ownerName) {
        long delay = CompanionEntity.BANTER_REPLY_DELAY_MIN_TICKS
                + this.companion.getRandom().nextInt(CompanionEntity.BANTER_REPLY_DELAY_MAX_TICKS - CompanionEntity.BANTER_REPLY_DELAY_MIN_TICKS + 1);
        if (topic.fixedReplyKey().isPresent()) {
            partner.speakTopicLine(topic.fixedReplyKey().get(), tier, delay, this.companion.getName().getString(), ownerName);
            return;
        }
        PersonalityCompatibility compatibility = this.companion.resolvePersonality()
                .flatMap(mine -> partner.resolvePersonality().map(theirs -> PersonalityCompatibility.between(mine, theirs)))
                .orElse(PersonalityCompatibility.NEUTRAL);
        List<ConversationMood> preference = switch (compatibility) {
            case FRIENDLY -> ConversationMood.FRIENDLY_PREFERENCE;
            case NEUTRAL -> ConversationMood.NEUTRAL_PREFERENCE;
            case RIVAL -> ConversationMood.RIVAL_PREFERENCE;
        };
        ConversationMood mood = ConversationMood.choose(topic.moods(), preference, this.companion.getRandom()::nextDouble);
        partner.speakTopicLine(mood.poolKey(), tier, delay, this.companion.getName().getString(), ownerName);
    }

    private ConversationSituation situation(ServerLevel level, ServerPlayer owner, CompanionEntity partner, ConversationLedger ledger, AdventureLog adventures, long now) {
        BlockPos ownerPos = owner.blockPosition();
        ConversationSituation.Builder builder = ConversationSituation.builder(owner.getName().getString(), partner.getName().getString())
                .ownerSurvival(owner.gameMode.isSurvival())
                .ownerHealthFraction(owner.getHealth() / Math.max(1.0F, owner.getMaxHealth()))
                .ownerFoodLevel(owner.getFoodData().getFoodLevel())
                .ticksSinceRest(owner.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST)))
                .ownerArmorValue(owner.getArmorValue())
                .blocksBrokenRecently(OwnerActivity.blocksBrokenRecently(owner.getUUID(), now))
                .partnerHealthFraction(partner.getHealth() / Math.max(1.0F, partner.getMaxHealth()))
                .partnerDefeatCount(partner.getDefeatCount())
                .weather(ConversationSituation.Weather.of(level.isRainingAt(ownerPos), level.isThundering()))
                .underground(ConversationSituation.isUnderground(level.canSeeSky(ownerPos), ownerPos.getY(), level.getSeaLevel()));
        level.getBiome(ownerPos).unwrapKey().ifPresent(key -> {
            ResourceLocation id = key.location();
            String translationKey = Util.makeDescriptionId("biome", id);
            builder.biome(id.toString(), PlaceNames.spoken(Language.getInstance().getOrDefault(translationKey), translationKey, id.getPath()));
        });
        if (level.dimension() == Level.NETHER) {
            builder.dimension(Level.NETHER.location().toString(), "Nether");
        } else if (level.dimension() == Level.END) {
            builder.dimension(Level.END.location().toString(), "End");
        }
        if (!ledger.isCoolingDown(ConversationTopic.AREA_STRUCTURE, now)) {
            NotableStructure.fromPosition(level.structureManager(), ownerPos)
                    .ifPresent(structure -> builder.structure(structure.name(), structureWord(structure)));
        }
        if (partner.activeWorkJob().isPresent()) {
            this.companion.activeWorkJob().ifPresent(job -> builder.work(job.name().toLowerCase(Locale.ROOT)));
        }
        adventures.bestFor(this.companion.getUUID(), partner.getUUID(), now)
                .ifPresent(event -> builder.recap(event.kind(), Long.toString(event.id()), event.subject()));
        return builder.build();
    }

    public static void recordAdventure(
            ServerLevel level, UUID ownerId, AdventureEvent.Kind kind, int priority, String subject, Optional<UUID> subjectCompanion, BlockPos center
    ) {
        List<UUID> witnesses = level.getEntitiesOfClass(CompanionEntity.class, new AABB(center).inflate(WITNESS_RANGE),
                        companion -> ownerId.equals(companion.getOwnerUUID()))
                .stream()
                .map(CompanionEntity::getUUID)
                .toList();
        ConversationBook.adventuresOf(ownerId).record(kind, priority, subject, subjectCompanion, level.getGameTime(), witnesses);
    }

    public static void recordPlace(CompanionEntity discoverer, String spokenPlace, int priority) {
        UUID ownerId = discoverer.getOwnerUUID();
        if (ownerId != null && discoverer.level() instanceof ServerLevel level) {
            recordAdventure(level, ownerId, AdventureEvent.Kind.PLACE, priority, spokenPlace, Optional.empty(), discoverer.blockPosition());
        }
    }

    public static String biomeWord(NotableBiome biome) {
        return switch (biome) {
            case DESERT -> "desert";
            case TAIGA -> "taiga";
            case JUNGLE -> "jungle";
            case MUSHROOM -> "mushroom fields";
            case DEEP_DARK -> "deep dark";
        };
    }

    public static String structureWord(NotableStructure structure) {
        return switch (structure) {
            case VILLAGE -> "village";
            case STRONGHOLD -> "stronghold";
            case TEMPLE -> "temple";
            case FORTRESS -> "fortress";
            case MINESHAFT -> "mineshaft";
            case ANCIENT_CITY -> "ancient city";
            case OCEAN_MONUMENT -> "ocean monument";
        };
    }
}
