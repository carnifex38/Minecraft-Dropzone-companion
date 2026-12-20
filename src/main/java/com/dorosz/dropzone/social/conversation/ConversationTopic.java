package com.dorosz.dropzone.social.conversation;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

public enum ConversationTopic {
    OWNER_HURT("owner_hurt", 3.0, 6000L, false, EnumSet.of(ConversationMood.WORRY, ConversationMood.AGREE, ConversationMood.SHRUG)),
    OWNER_HUNGRY("owner_hungry", 2.0, 8000L, false, EnumSet.of(ConversationMood.WORRY, ConversationMood.AGREE, ConversationMood.TEASE)),
    OWNER_SLEEPLESS("owner_sleepless", 1.5, 24000L, false, EnumSet.of(ConversationMood.WORRY, ConversationMood.AGREE, ConversationMood.TEASE, ConversationMood.SHRUG)),
    OWNER_ARMOR("owner_armor", 0.8, 72000L, false, EnumSet.of(ConversationMood.AGREE, ConversationMood.TEASE, ConversationMood.SHRUG)),
    OWNER_DIGGING("owner_digging", 2.0, 14000L, false, EnumSet.of(ConversationMood.AGREE, ConversationMood.TEASE, ConversationMood.WORRY, ConversationMood.SHRUG)),
    PARTNER_HURT("partner_hurt", 2.0, 6000L, false, EnumSet.of(ConversationMood.WORRY, ConversationMood.TEASE, ConversationMood.SHRUG, ConversationMood.AGREE)),
    PARTNER_VETERAN("partner_veteran", 0.8, 48000L, false, EnumSet.of(ConversationMood.AGREE, ConversationMood.TEASE, ConversationMood.SHRUG)),
    AREA_WEATHER("area_weather", 1.2, 12000L, false, EnumSet.of(ConversationMood.AGREE, ConversationMood.SHRUG, ConversationMood.TEASE)),
    AREA_UNDERGROUND("area_underground", 1.2, 18000L, false, EnumSet.of(ConversationMood.AGREE, ConversationMood.WORRY, ConversationMood.SHRUG)),
    AREA_BIOME("area_biome", 3.0, 2400L, true, EnumSet.of(ConversationMood.AGREE, ConversationMood.SHRUG, ConversationMood.TEASE)),
    AREA_DIMENSION("area_dimension", 3.0, 6000L, true, EnumSet.of(ConversationMood.AGREE, ConversationMood.WORRY, ConversationMood.SHRUG)),
    AREA_STRUCTURE("area_structure", 2.5, 12000L, true, EnumSet.of(ConversationMood.AGREE, ConversationMood.WORRY, ConversationMood.SHRUG)),
    RECAP_PLACE("recap_place", 4.0, 3000L, Optional.of("banter.recap.reply")),
    RECAP_FALL("recap_fall", 4.0, 3000L, Optional.of("banter.recap.reply")),
    RECAP_SCARE("recap_scare", 5.0, 3000L, Optional.of("banter.recap.reply")),
    RECAP_VOW("recap_vow", 6.0, 3000L, Optional.of("banter.recap.reply")),
    WORK_MINING("work_mining", 2.0, 9000L, Optional.of("banter.work.reply")),
    WORK_WOOD_CUTTING("work_wood_cutting", 2.0, 9000L, Optional.of("banter.work.reply")),
    WORK_FARMING("work_farming", 2.0, 9000L, Optional.of("banter.work.reply")),
    WORK_FISHING("work_fishing", 2.0, 9000L, Optional.of("banter.work.reply")),
    WORK_HUSBANDRY("work_husbandry", 2.0, 9000L, Optional.of("banter.work.reply")),
    WORK_COOKING("work_cooking", 2.0, 9000L, Optional.of("banter.work.reply")),
    WORK_SMELTING("work_smelting", 2.0, 9000L, Optional.of("banter.work.reply")),
    WORK_CRAFTING("work_crafting", 2.0, 9000L, Optional.of("banter.work.reply"));

    public static final double OWNER_HURT_MAX_HEALTH_FRACTION = 0.35;
    public static final int OWNER_HUNGRY_MAX_FOOD_LEVEL = 6;
    public static final long OWNER_SLEEPLESS_MIN_TICKS = 72000L;
    public static final int OWNER_FINE_ARMOR_MIN_VALUE = 18;
    public static final int OWNER_DIGGING_MIN_BLOCKS = 250;
    public static final double PARTNER_HURT_MAX_HEALTH_FRACTION = 0.5;
    public static final int PARTNER_VETERAN_MIN_DEFEATS = 10;

    private final String key;
    private final double weight;
    private final long cooldownTicks;
    private final boolean requiresNewSubject;
    private final Set<ConversationMood> moods;
    private final Optional<String> fixedReplyKey;

    ConversationTopic(String key, double weight, long cooldownTicks, boolean requiresNewSubject, Set<ConversationMood> moods) {
        this.key = key;
        this.weight = weight;
        this.cooldownTicks = cooldownTicks;
        this.requiresNewSubject = requiresNewSubject;
        this.moods = moods;
        this.fixedReplyKey = Optional.empty();
    }

    ConversationTopic(String key, double weight, long cooldownTicks, Optional<String> fixedReplyKey) {
        this.key = key;
        this.weight = weight;
        this.cooldownTicks = cooldownTicks;
        this.requiresNewSubject = false;
        this.moods = EnumSet.noneOf(ConversationMood.class);
        this.fixedReplyKey = fixedReplyKey;
    }

    public String key() {
        return this.key;
    }

    public String openKey() {
        return "banter.topic." + this.key + ".open";
    }

    public double weight() {
        return this.weight;
    }

    public long cooldownTicks() {
        return this.cooldownTicks;
    }

    public boolean requiresNewSubject() {
        return this.requiresNewSubject;
    }

    public Set<ConversationMood> moods() {
        return this.moods;
    }

    public boolean isWork() {
        return this.key.startsWith("work_");
    }

    public boolean isRecap() {
        return this.key.startsWith("recap_");
    }

    public Optional<String> fixedReplyKey() {
        return this.fixedReplyKey;
    }

    public boolean isEligible(ConversationSituation situation) {
        return switch (this) {
            case OWNER_HURT -> situation.ownerSurvival() && situation.ownerHealthFraction() <= OWNER_HURT_MAX_HEALTH_FRACTION;
            case OWNER_HUNGRY -> situation.ownerSurvival() && situation.ownerFoodLevel() <= OWNER_HUNGRY_MAX_FOOD_LEVEL;
            case OWNER_SLEEPLESS -> situation.ownerSurvival() && situation.ticksSinceRest() >= OWNER_SLEEPLESS_MIN_TICKS;
            case OWNER_ARMOR -> situation.ownerArmorValue() >= OWNER_FINE_ARMOR_MIN_VALUE;
            case OWNER_DIGGING -> situation.blocksBrokenRecently() >= OWNER_DIGGING_MIN_BLOCKS;
            case PARTNER_HURT -> situation.partnerHealthFraction() <= PARTNER_HURT_MAX_HEALTH_FRACTION;
            case PARTNER_VETERAN -> situation.partnerDefeatCount() >= PARTNER_VETERAN_MIN_DEFEATS;
            case AREA_WEATHER -> situation.weather() != ConversationSituation.Weather.CLEAR;
            case AREA_UNDERGROUND -> situation.underground();
            case AREA_BIOME -> situation.biome().isPresent();
            case AREA_DIMENSION -> situation.dimension().isPresent();
            case AREA_STRUCTURE -> situation.structure().isPresent();
            case RECAP_PLACE -> hasRecap(situation, AdventureEvent.Kind.PLACE);
            case RECAP_FALL -> hasRecap(situation, AdventureEvent.Kind.FALL);
            case RECAP_SCARE -> hasRecap(situation, AdventureEvent.Kind.SCARE);
            case RECAP_VOW -> hasRecap(situation, AdventureEvent.Kind.VOW);
            case WORK_MINING, WORK_WOOD_CUTTING, WORK_FARMING, WORK_FISHING, WORK_HUSBANDRY, WORK_COOKING, WORK_SMELTING, WORK_CRAFTING -> situation.workKey().filter(job -> ("work_" + job).equals(this.key)).isPresent();
        };
    }

    private static boolean hasRecap(ConversationSituation situation, AdventureEvent.Kind kind) {
        return situation.recap().filter(recap -> recap.kind() == kind).isPresent();
    }

    public String subjectKey(ConversationSituation situation) {
        return switch (this) {
            case AREA_BIOME -> situation.biome().map(ConversationSituation.Place::key).orElse("");
            case AREA_DIMENSION -> situation.dimension().map(ConversationSituation.Place::key).orElse("");
            case AREA_STRUCTURE -> situation.structure().map(ConversationSituation.Place::key).orElse("");
            case AREA_WEATHER -> situation.weather().name();
            case RECAP_PLACE, RECAP_FALL, RECAP_SCARE, RECAP_VOW -> situation.recap().map(ConversationSituation.Recap::eventId).orElse("");
            default -> "";
        };
    }

    public String[] openerArgs(ConversationSituation situation) {
        String subject = switch (this) {
            case PARTNER_HURT, PARTNER_VETERAN -> situation.partnerName();
            case AREA_WEATHER -> situation.weather().word();
            case AREA_BIOME -> situation.biome().map(ConversationSituation.Place::name).orElse("");
            case AREA_DIMENSION -> situation.dimension().map(ConversationSituation.Place::name).orElse("");
            case AREA_STRUCTURE -> situation.structure().map(ConversationSituation.Place::name).orElse("");
            case RECAP_PLACE, RECAP_FALL, RECAP_SCARE, RECAP_VOW -> situation.recap().map(ConversationSituation.Recap::subject).orElse("");
            default -> situation.ownerName();
        };
        String extra = this == PARTNER_VETERAN ? Integer.toString(situation.partnerDefeatCount()) : "";
        return new String[] {subject, situation.partnerName(), situation.ownerName(), extra};
    }
}
