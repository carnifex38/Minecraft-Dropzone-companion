package com.dorosz.dropzone.homebase;

import com.dorosz.dropzone.config.DropzoneServerConfig;
import com.dorosz.dropzone.client.ModKeyNames;
import com.dorosz.dropzone.entity.DefeatRecovery;
import com.dorosz.dropzone.interaction.InteractionStyle;

import net.minecraft.network.chat.Component;

public final class DefeatMessages {
    private DefeatMessages() {}

    public static final String DEFEATED_AT_HOME = "dropzone.message.defeated_home";
    public static final String DEFEATED_WITHOUT_HOME = "dropzone.message.defeated_no_home";
    public static final String HOME_TIP = "dropzone.message.defeated_no_home_tip";
    public static final String HOME_TIP_SNEAKING = "dropzone.message.defeated_no_home_tip_sneaking";
    public static final String STILL_RECOVERING = "dropzone.message.summon_recovering";
    public static final String READY_TO_SUMMON = "dropzone.message.recovered_ready";
    public static final String AWAY_SUMMON_FIRST = "dropzone.message.away_summon_first";

    public static Component defeatedAtHome(Component name) {
        return Component.translatable(DEFEATED_AT_HOME, name, DefeatRecovery.clock(DropzoneServerConfig.summonWaitWithHomeTicks()));
    }

    public static Component defeatedWithoutHome(Component name) {
        return Component.translatable(DEFEATED_WITHOUT_HOME, name, DefeatRecovery.clock(DropzoneServerConfig.summonWaitWithoutHomeTicks()));
    }

    public static Component homeTip(InteractionStyle style) {
        return style == InteractionStyle.RIGHT_CLICK_OPENS
                ? Component.translatable(HOME_TIP)
                : Component.translatable(HOME_TIP_SNEAKING, Component.keybind("key.sneak"));
    }

    public static Component stillRecovering(Component name, long ticksLeft) {
        return Component.translatable(STILL_RECOVERING, name, DefeatRecovery.clock(ticksLeft));
    }

    public static Component readyToSummon(Component name) {
        return Component.translatable(READY_TO_SUMMON, name, Component.keybind(ModKeyNames.COMPANION_LIST));
    }

    public static Component awaySummonFirst(Component name) {
        return Component.translatable(AWAY_SUMMON_FIRST, name);
    }
}
