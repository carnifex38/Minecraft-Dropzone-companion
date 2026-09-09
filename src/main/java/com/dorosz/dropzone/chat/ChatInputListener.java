package com.dorosz.dropzone.chat;

import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ServerChatEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class ChatInputListener {
    private static final String FALLBACK_TRIGGER_KEY = "chat.fallback";

    private ChatInputListener() {}

    @SubscribeEvent
    static void onServerChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        List<String> words = ChatNormalizer.words(event.getRawText());
        if (words.isEmpty()) {
            return;
        }

        Optional<ChatIntent> intent = ChatIntent.match(words);
        Optional<CompanionEntity> named = NearbyCompanionResolver.resolveNamedAddressee(player, words);

        if (named.isPresent()) {
            CompanionEntity companion = named.get();
            if (!companion.tryConsumeChatCooldown()) {
                return;
            }
            companion.speakLine(player, intent.map(ChatIntent::triggerKey).orElse(FALLBACK_TRIGGER_KEY));
            event.setCanceled(true);
            return;
        }

        if (intent.isPresent()) {
            NearbyCompanionResolver.nearest(player).ifPresent(companion -> {
                if (companion.tryConsumeChatCooldown()) {
                    companion.speakLine(player, intent.get().triggerKey());
                    event.setCanceled(true);
                }
            });
        }
    }
}
