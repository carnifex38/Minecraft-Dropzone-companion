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

        Optional<ChatCommand> command = ChatCommand.match(words);
        Optional<ChatQuery> query = ChatQuery.match(words);
        Optional<ChatIntent> intent = ChatIntent.match(words);
        boolean wantsNearestLookup = ChatQuery.wantsNearestLookup(words);
        Optional<CompanionEntity> named = NearbyCompanionResolver.resolveNamedAddressee(player, words);
        long gameTime = player.level().getGameTime();

        if (named.isPresent()) {
            CompanionEntity companion = named.get();
            if (!companion.tryConsumeChatCooldown()) {
                return;
            }
            if (command.isPresent()) {
                ChatCommandHandler.handle(companion, player, command.get());
            } else if (query.isPresent()) {
                ChatQueryHandler.handle(companion, player, query.get(), wantsNearestLookup);
            } else {
                companion.speakLine(player, DialogueCategory.CHAT_RESPONSE, intent.map(ChatIntent::triggerKey).orElse(FALLBACK_TRIGGER_KEY));
            }
            ConversationState.remember(player, companion, gameTime);
            event.setCanceled(true);
            return;
        }

        if (command.isPresent()) {
            ConversationState.resolveAddressee(player, gameTime).ifPresent(companion -> {
                if (companion.tryConsumeChatCooldown()) {
                    ChatCommandHandler.handle(companion, player, command.get());
                    ConversationState.remember(player, companion, gameTime);
                    event.setCanceled(true);
                }
            });
            return;
        }

        if (query.isPresent()) {
            ConversationState.resolveAddressee(player, gameTime).ifPresent(companion -> {
                if (companion.tryConsumeChatCooldown()) {
                    ChatQueryHandler.handle(companion, player, query.get(), wantsNearestLookup);
                    ConversationState.remember(player, companion, gameTime);
                    event.setCanceled(true);
                }
            });
            return;
        }

        if (intent.isPresent()) {
            ConversationState.resolveAddressee(player, gameTime).ifPresent(companion -> {
                if (companion.tryConsumeChatCooldown()) {
                    companion.speakLine(player, DialogueCategory.CHAT_RESPONSE, intent.get().triggerKey());
                    ConversationState.remember(player, companion, gameTime);
                    event.setCanceled(true);
                }
            });
        }
    }
}
