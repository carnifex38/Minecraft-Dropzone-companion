package com.dorosz.dropzone.growth;

import java.util.Optional;

import com.dorosz.dropzone.chat.DialogueCategory;
import com.dorosz.dropzone.entity.CompanionConversation;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.view.PerkText;
import com.dorosz.dropzone.social.conversation.AdventureEvent;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

public final class GrowthCeremony {
    private static final int HEART_COUNT = 12;
    private static final int SPARKLE_COUNT = 16;

    private GrowthCeremony() {}

    public static Optional<String> perform(ServerPlayer owner, CompanionEntity companion, String perkId) {
        if (!(companion.level() instanceof ServerLevel level)) {
            return Optional.empty();
        }
        level.sendParticles(ParticleTypes.HEART, companion.getX(), companion.getY() + 1.4D, companion.getZ(), HEART_COUNT, 0.4D, 0.4D, 0.4D, 0.02D);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, companion.getX(), companion.getY() + 1.0D, companion.getZ(), SPARKLE_COUNT, 0.5D, 0.6D, 0.5D, 0.02D);
        level.playSound(null, companion.blockPosition(), SoundEvents.ALLAY_ITEM_GIVEN, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.playSound(null, companion.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0F, 1.2F);
        owner.displayClientMessage(
                Component.translatable("dropzone.growth.vow_sworn", companion.getName(), Component.translatable(PerkText.nameKey(perkId)))
                        .withStyle(ChatFormatting.GOLD),
                false
        );
        CompanionConversation.recordAdventure(
                level, owner.getUUID(), AdventureEvent.Kind.VOW, CompanionConversation.PRIORITY_VOW,
                companion.getName().getString(), Optional.of(companion.getUUID()), companion.blockPosition()
        );
        return companion.speakLine(owner, DialogueCategory.EVENT_BARK, PerkText.vowBarkKey(perkId));
    }
}
