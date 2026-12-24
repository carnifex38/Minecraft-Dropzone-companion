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

    public static ModConfigSpec.BooleanValue jobSwitch(WorkJob job) {
        return JOBS.get(job);
    }

    public static boolean allowsJob(WorkJob job) {
        return !SPEC.isLoaded() || JOBS.get(job).get();
    }
}
