package com.dorosz.dropzone.config;

import java.util.EnumMap;
import java.util.Map;

import com.dorosz.dropzone.entity.WorkJob;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class DropzoneServerConfig {
    private DropzoneServerConfig() {}

    public static final ModConfigSpec.EnumValue<HouseFrequency> HOUSE_FREQUENCY;
    public static final ModConfigSpec.IntValue FOLLOWERS_PER_PLAYER;
    public static final ModConfigSpec.IntValue COMPANIONS_PER_PLAYER;
    public static final ModConfigSpec.BooleanValue SKINS_FROM_LINKS;
    public static final ModConfigSpec.BooleanValue DEFEAT_IS_PERMANENT;
    public static final ModConfigSpec.IntValue SUMMON_WAIT_WITH_HOME_SECONDS;
    public static final ModConfigSpec.IntValue SUMMON_WAIT_WITHOUT_HOME_SECONDS;
    public static final ModConfigSpec.DoubleValue DAMAGE_DEALT;
    public static final ModConfigSpec.DoubleValue DAMAGE_TAKEN;
    public static final ModConfigSpec.IntValue LARGEST_WORK_RADIUS;
    public static final ModConfigSpec.IntValue LARGEST_HOME_RADIUS;
    public static final ModConfigSpec.BooleanValue FOLLOW_ACROSS_DIMENSIONS;
    public static final ModConfigSpec.BooleanValue SUMMON;
    public static final ModConfigSpec.IntValue DAYS_BETWEEN_BOUTS_OF_THEIR_OWN;
    public static final ModConfigSpec.DoubleValue EXPERIENCE_RATE;
    private static final Map<WorkJob, ModConfigSpec.BooleanValue> JOBS = new EnumMap<>(WorkJob.class);

    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("world");
        HOUSE_FREQUENCY = builder
                .comment("How often companion houses and camps generate. RARE is about as rare as a village. OFF generates none. A change only affects chunks generated afterwards; land already explored keeps what it has.")
                .defineEnum("houseFrequency", HouseFrequency.DEFAULT);
        builder.pop();

        builder.push("party");
        FOLLOWERS_PER_PLAYER = builder
                .comment("How many companions may follow one player at a time, 1 to 3. The order wheel has three places, so this cannot go above 3. Lowering it leaves current followers alone and only stops more from joining.")
                .defineInRange("followersPerPlayer", ServerRules.MOST_FOLLOWERS_THE_WHEEL_HOLDS, ServerRules.FEWEST_FOLLOWERS, ServerRules.MOST_FOLLOWERS_THE_WHEEL_HOLDS);
        COMPANIONS_PER_PLAYER = builder
                .comment("How many companions one player may own. 0 means no limit. Lowering it leaves the companions a player already has alone and only stops them claiming another.")
                .defineInRange("companionsPerPlayer", ServerRules.NO_COMPANION_LIMIT, ServerRules.NO_COMPANION_LIMIT, ServerRules.HIGHEST_COMPANION_LIMIT);
        builder.pop();

        builder.push("skins");
        SKINS_FROM_LINKS = builder
                .comment("Whether players may give a companion a skin from a web link. Every player's game downloads the picture from that link. When off, links cannot be set and skins already set from a link are not downloaded; those companions show their folder skin or the default.")
                .define("skinsFromLinks", true);
        builder.pop();

        builder.push("defeat");
        DEFEAT_IS_PERMANENT = builder
                .comment("Off: a defeated companion is sent home, or goes away to recover when it has no home, and can be summoned again after the wait below. On: a defeated companion dies for good and drops what it carries, like any other creature. Sparring bouts never kill either way.")
                .define("defeatIsPermanent", false);
        SUMMON_WAIT_WITH_HOME_SECONDS = builder
                .comment("Seconds before a defeated companion that was sent home can be summoned again. 0 means no wait.")
                .defineInRange("summonWaitWithHomeSeconds", ServerRules.SUMMON_WAIT_WITH_HOME_SECONDS, 0, ServerRules.LONGEST_SUMMON_WAIT_SECONDS);
        SUMMON_WAIT_WITHOUT_HOME_SECONDS = builder
                .comment("Seconds before a defeated companion with no home can be summoned again. 0 means no wait.")
                .defineInRange("summonWaitWithoutHomeSeconds", ServerRules.SUMMON_WAIT_WITHOUT_HOME_SECONDS, 0, ServerRules.LONGEST_SUMMON_WAIT_SECONDS);
        builder.pop();

        builder.push("combat");
        DAMAGE_DEALT = builder
                .comment("Multiplies every hit a companion lands. 1 is normal, 0.5 is half, 2 is double. Sparring bouts are not affected.")
                .defineInRange("damageDealt", 1.0, 0.0, ServerRules.HIGHEST_DAMAGE_MULTIPLIER);
        DAMAGE_TAKEN = builder
                .comment("Multiplies every hit a companion takes. 1 is normal, 0.5 is half, 2 is double, 0 makes companions unhurt by ordinary damage. Sparring bouts are not affected.")
                .defineInRange("damageTaken", 1.0, 0.0, ServerRules.HIGHEST_DAMAGE_MULTIPLIER);
        builder.pop();

        builder.push("radius");
        LARGEST_WORK_RADIUS = builder
                .comment("The largest Work radius a player may set, in blocks. A companion whose radius was set higher before is held to this value.")
                .defineInRange("largestWorkRadius", CompanionRadiusLimits.MAX_WORK_RADIUS, CompanionRadiusLimits.MIN_WORK_RADIUS, CompanionRadiusLimits.MAX_WORK_RADIUS);
        LARGEST_HOME_RADIUS = builder
                .comment("The largest Home radius and Wander radius a player may set, in blocks. A companion whose radius was set higher before is held to this value.")
                .defineInRange("largestHomeRadius", CompanionRadiusLimits.MAX_HOME_RADIUS, CompanionRadiusLimits.MIN_HOME_RADIUS, CompanionRadiusLimits.MAX_HOME_RADIUS);
        builder.pop();

        builder.push("travel");
        FOLLOW_ACROSS_DIMENSIONS = builder
                .comment("On: a following companion left behind in another dimension is brought to its owner when the owner changes dimension. Off: it stays where it is unless it walks through the portal itself.")
                .define("followAcrossDimensions", true);
        SUMMON = builder
                .comment("Whether players may use Summon in the Companions window to bring a companion to them from anywhere. A companion that went away to recover after a defeat can always be summoned, since that is the only way to get it back.")
                .define("summon", true);
        builder.pop();

        builder.push("sparring");
        DAYS_BETWEEN_BOUTS_OF_THEIR_OWN = builder
                .comment("About how many game days pass between the bouts idle companions start by themselves at one bell. 0 means they never start one; players can still ring the bell.")
                .defineInRange("daysBetweenBoutsOfTheirOwn", ServerRules.DAYS_BETWEEN_BOUTS_OF_THEIR_OWN, ServerRules.NO_BOUTS_OF_THEIR_OWN, ServerRules.MOST_DAYS_BETWEEN_BOUTS_OF_THEIR_OWN);
        builder.pop();

        builder.push("growth");
        EXPERIENCE_RATE = builder
                .comment("Multiplies the Growth experience companions earn. 1 is normal, 2 is twice as fast, 0 means they earn none.")
                .defineInRange("experienceRate", 1.0, 0.0, ServerRules.HIGHEST_EXPERIENCE_RATE);
        builder.pop();

        builder.comment("Turn a Work job off for every companion on this server. A job that is off here does not run, whatever its switch on the Work tab says. Mining and fishing while following are not jobs and are not affected.")
                .push("jobs");
        for (WorkJob job : WorkJob.values()) {
            JOBS.put(job, builder.define(ServerRules.jobSwitchName(job), true));
        }
        builder.pop();

        SPEC = builder.build();
    }

    public static HouseFrequency houseFrequency() {
        return SPEC.isLoaded() ? HOUSE_FREQUENCY.get() : HouseFrequency.DEFAULT;
    }

    public static int followerLimit() {
        return ServerRules.followerLimit(SPEC.isLoaded() ? FOLLOWERS_PER_PLAYER.get() : ServerRules.MOST_FOLLOWERS_THE_WHEEL_HOLDS);
    }

    public static int companionLimit() {
        return SPEC.isLoaded() ? COMPANIONS_PER_PLAYER.get() : ServerRules.NO_COMPANION_LIMIT;
    }

    public static boolean allowsSkinsFromLinks() {
        return !SPEC.isLoaded() || SKINS_FROM_LINKS.get();
    }

    public static boolean defeatIsPermanent() {
        return SPEC.isLoaded() && DEFEAT_IS_PERMANENT.get();
    }

    public static int summonWaitWithHomeTicks() {
        return ServerRules.ticksOf(SPEC.isLoaded() ? SUMMON_WAIT_WITH_HOME_SECONDS.get() : ServerRules.SUMMON_WAIT_WITH_HOME_SECONDS);
    }

    public static int summonWaitWithoutHomeTicks() {
        return ServerRules.ticksOf(SPEC.isLoaded() ? SUMMON_WAIT_WITHOUT_HOME_SECONDS.get() : ServerRules.SUMMON_WAIT_WITHOUT_HOME_SECONDS);
    }

    public static double damageDealt() {
        return SPEC.isLoaded() ? DAMAGE_DEALT.get() : 1.0;
    }

    public static double damageTaken() {
        return SPEC.isLoaded() ? DAMAGE_TAKEN.get() : 1.0;
    }

    public static int largestWorkRadius() {
        return SPEC.isLoaded() ? LARGEST_WORK_RADIUS.get() : CompanionRadiusLimits.MAX_WORK_RADIUS;
    }

    public static int largestHomeRadius() {
        return SPEC.isLoaded() ? LARGEST_HOME_RADIUS.get() : CompanionRadiusLimits.MAX_HOME_RADIUS;
    }

    public static boolean followsAcrossDimensions() {
        return !SPEC.isLoaded() || FOLLOW_ACROSS_DIMENSIONS.get();
    }

    public static boolean allowsSummon() {
        return !SPEC.isLoaded() || SUMMON.get();
    }

    public static int daysBetweenBoutsOfTheirOwn() {
        return SPEC.isLoaded() ? DAYS_BETWEEN_BOUTS_OF_THEIR_OWN.get() : ServerRules.DAYS_BETWEEN_BOUTS_OF_THEIR_OWN;
    }

    public static double experienceRate() {
        return SPEC.isLoaded() ? EXPERIENCE_RATE.get() : 1.0;
    }

    public static ModConfigSpec.BooleanValue jobSwitch(WorkJob job) {
        return JOBS.get(job);
    }

    public static boolean allowsJob(WorkJob job) {
        return !SPEC.isLoaded() || JOBS.get(job).get();
    }
}
