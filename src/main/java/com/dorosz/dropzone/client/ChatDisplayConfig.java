package com.dorosz.dropzone.client;

import java.util.EnumMap;
import java.util.Map;

import com.dorosz.dropzone.chat.ChatConfigSnapshot;
import com.dorosz.dropzone.chat.DialogueCategory;
import com.dorosz.dropzone.interaction.InteractionStyle;
import com.dorosz.dropzone.network.SyncChatConfigPayload;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ChatDisplayConfig {
    private ChatDisplayConfig() {}

    public static final ModConfigSpec.BooleanValue MASTER_ENABLED;
    public static final ModConfigSpec.BooleanValue BUBBLE_ENABLED;
    public static final ModConfigSpec.BooleanValue EVENT_BARKS_ENABLED;
    public static final ModConfigSpec.DoubleValue EVENT_BARKS_FREQUENCY;
    public static final ModConfigSpec.BooleanValue MEMORY_CALLBACKS_ENABLED;
    public static final ModConfigSpec.DoubleValue MEMORY_CALLBACKS_FREQUENCY;
    public static final ModConfigSpec.BooleanValue BANTER_ENABLED;
    public static final ModConfigSpec.DoubleValue BANTER_FREQUENCY;
    public static final ModConfigSpec.BooleanValue CHAT_RESPONSES_ENABLED;
    public static final ModConfigSpec.BooleanValue COMMAND_ACKNOWLEDGMENTS_ENABLED;
    public static final ModConfigSpec.BooleanValue NOTICING_ENABLED;
    public static final ModConfigSpec.EnumValue<InteractionStyle> INTERACTION_STYLE;

    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("dialogue");
        MASTER_ENABLED = builder
                .comment("Master switch for all companion chat, barks, callbacks and banter. Companions keep their normal behavior, they just stop talking.")
                .define("masterEnabled", true);
        BUBBLE_ENABLED = builder
                .comment("Show the floating speech bubble above a companion's head. Independent of whether dialogue appears in chat.")
                .define("bubbleEnabled", true);

        builder.push("eventBarks");
        EVENT_BARKS_ENABLED = builder
                .comment("Ambient event lines - ore found, mob encounters, day/night, milestones, discoveries.")
                .define("enabled", true);
        EVENT_BARKS_FREQUENCY = builder
                .comment("Fraction of event barks you actually see, once enabled.")
                .defineInRange("frequency", 1.0, 0.0, 1.0);
        builder.pop();

        builder.push("memoryCallbacks");
        MEMORY_CALLBACKS_ENABLED = builder
                .comment("Companions bringing up something from a few minutes ago.")
                .define("enabled", true);
        MEMORY_CALLBACKS_FREQUENCY = builder
                .comment("Fraction of memory callbacks you actually see, once enabled.")
                .defineInRange("frequency", 1.0, 0.0, 1.0);
        builder.pop();

        builder.push("banter");
        BANTER_ENABLED = builder
                .comment("Companion-to-companion small talk between two of your own companions.")
                .define("enabled", true);
        BANTER_FREQUENCY = builder
                .comment("Fraction of banter exchanges you actually see, once enabled.")
                .defineInRange("frequency", 1.0, 0.0, 1.0);
        builder.pop();

        builder.push("chatResponses");
        CHAT_RESPONSES_ENABLED = builder
                .comment("Replies when you talk to a companion in chat - questions, recall, and general conversation.")
                .define("enabled", true);
        builder.pop();

        builder.push("commandAcknowledgments");
        COMMAND_ACKNOWLEDGMENTS_ENABLED = builder
                .comment("A companion's in-character reply when you give it a chat command (follow, home, stance).")
                .define("enabled", true);
        builder.pop();

        builder.push("noticing");
        NOTICING_ENABLED = builder
                .comment("A companion noticing you: a few words when you come back after a while, wake up, or go to bed. Its glance is unaffected.")
                .define("enabled", true);
        builder.pop();

        builder.pop();

        builder.push("controls");
        INTERACTION_STYLE = builder
                .comment("What a right-click does to your own companion and to a Work Site you placed. RIGHT_CLICK_OPENS: a right-click opens the window, whatever you hold; holding something the companion accepts as a gift gives it instead; sneaking while you right-click a companion makes them talk. SNEAK_RIGHT_CLICK_OPENS, the way it was before: a right-click makes the companion talk or gives the held gift, sneaking while you right-click with an empty hand opens the companion's window, and a Work Site opens only with an empty hand.")
                .defineEnum("interactionStyle", InteractionStyle.RIGHT_CLICK_OPENS);
        builder.pop();

        SPEC = builder.build();
    }

    public static ChatConfigSnapshot currentSnapshot() {
        Map<DialogueCategory, Boolean> enabled = new EnumMap<>(DialogueCategory.class);
        Map<DialogueCategory, Double> frequency = new EnumMap<>(DialogueCategory.class);

        enabled.put(DialogueCategory.EVENT_BARK, EVENT_BARKS_ENABLED.get());
        frequency.put(DialogueCategory.EVENT_BARK, EVENT_BARKS_FREQUENCY.get());
        enabled.put(DialogueCategory.MEMORY_CALLBACK, MEMORY_CALLBACKS_ENABLED.get());
        frequency.put(DialogueCategory.MEMORY_CALLBACK, MEMORY_CALLBACKS_FREQUENCY.get());
        enabled.put(DialogueCategory.BANTER, BANTER_ENABLED.get());
        frequency.put(DialogueCategory.BANTER, BANTER_FREQUENCY.get());
        enabled.put(DialogueCategory.CHAT_RESPONSE, CHAT_RESPONSES_ENABLED.get());
        frequency.put(DialogueCategory.CHAT_RESPONSE, 1.0);
        enabled.put(DialogueCategory.COMMAND_ACKNOWLEDGMENT, COMMAND_ACKNOWLEDGMENTS_ENABLED.get());
        frequency.put(DialogueCategory.COMMAND_ACKNOWLEDGMENT, 1.0);
        enabled.put(DialogueCategory.NOTICING, NOTICING_ENABLED.get());
        frequency.put(DialogueCategory.NOTICING, 1.0);

        return new ChatConfigSnapshot(MASTER_ENABLED.get(), BUBBLE_ENABLED.get(), Map.copyOf(enabled), Map.copyOf(frequency));
    }

    public static void sendToServer() {
        PacketDistributor.sendToServer(new SyncChatConfigPayload(currentSnapshot()));
    }
}
