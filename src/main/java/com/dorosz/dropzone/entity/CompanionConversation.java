package com.dorosz.dropzone.entity;

import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.social.NotableStructure;
import com.dorosz.dropzone.social.PersonalityCompatibility;
import com.dorosz.dropzone.social.RelationshipTier;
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
import net.minecraft.world.level.Level;

public final class CompanionConversation {
    public record Result(boolean handled, Optional<String> line) {
        static final Result NOT_HANDLED = new Result(false, Optional.empty());
        static final Result HELD_BACK = new Result(true, Optional.empty());
    }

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
        CompanionEntity partner = this.companion.findTopicPartner(level, owner);
        if (partner == null) {
            return Result.NOT_HANDLED;
        }
        ConversationSituation situation = this.situation(level, owner, partner, ledger, now);
        Optional<ConversationChoice> choice = ConversationPlanner.plan(situation, ledger, now, this.companion.getRandom()::nextDouble);
        if (choice.isEmpty()) {
            return Result.NOT_HANDLED;
        }
        ConversationTopic topic = choice.get().topic();
        RelationshipTier tier = this.companion.getRelationship(owner.getUUID()).tier();
        if (!this.companion.hasLinesFor(topic.openKey(), tier)) {
            return Result.NOT_HANDLED;
        }
        if (!this.companion.passesChattinessRoll() || !this.companion.tryConsumeBanterThrottle()) {
            return Result.HELD_BACK;
        }
        Optional<String> opener = this.companion.speakTopicLine(topic.openKey(), tier, -1L, (Object[]) topic.openerArgs(situation));
        if (opener.isEmpty()) {
            return Result.HELD_BACK;
        }
        ledger.recordTopic(topic, choice.get().subjectKey(), now);
        this.reply(partner, topic, tier, situation.ownerName());
        return new Result(true, opener);
    }

    private void reply(CompanionEntity partner, ConversationTopic topic, RelationshipTier tier, String ownerName) {
        PersonalityCompatibility compatibility = this.companion.resolvePersonality()
                .flatMap(mine -> partner.resolvePersonality().map(theirs -> PersonalityCompatibility.between(mine, theirs)))
                .orElse(PersonalityCompatibility.NEUTRAL);
        List<ConversationMood> preference = switch (compatibility) {
            case FRIENDLY -> ConversationMood.FRIENDLY_PREFERENCE;
            case NEUTRAL -> ConversationMood.NEUTRAL_PREFERENCE;
            case RIVAL -> ConversationMood.RIVAL_PREFERENCE;
        };
        ConversationMood mood = ConversationMood.choose(topic.moods(), preference, this.companion.getRandom()::nextDouble);
        long delay = CompanionEntity.BANTER_REPLY_DELAY_MIN_TICKS
                + this.companion.getRandom().nextInt(CompanionEntity.BANTER_REPLY_DELAY_MAX_TICKS - CompanionEntity.BANTER_REPLY_DELAY_MIN_TICKS + 1);
        partner.speakTopicLine(mood.poolKey(), tier, delay, this.companion.getName().getString(), ownerName);
    }

    private ConversationSituation situation(ServerLevel level, ServerPlayer owner, CompanionEntity partner, ConversationLedger ledger, long now) {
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
        return builder.build();
    }

    private static String structureWord(NotableStructure structure) {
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
