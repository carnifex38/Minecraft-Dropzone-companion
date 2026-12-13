package com.dorosz.dropzone.ranger;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.CompanionEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class AnimalTagListener {
    private AnimalTagListener() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModRangerItems.ANIMAL_TAG.get()) || !(event.getTarget() instanceof Mob animal) || animal instanceof CompanionEntity) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getEntity() instanceof ServerPlayer player) {
            AnimalTagRegistration.Outcome outcome = AnimalTagRegistration.register(player, stack, animal);
            player.displayClientMessage(message(outcome, animal), true);
        }
    }

    static Component message(AnimalTagRegistration.Outcome outcome, Mob animal) {
        Component name = animal.getDisplayName();
        return switch (outcome) {
            case REGISTERED -> Component.translatable("dropzone.message.animal_tag.registered", name);
            case NOT_YOURS -> Component.translatable("dropzone.message.animal_tag.not_yours");
            case CANNOT_WALK -> Component.translatable("dropzone.message.animal_tag.cannot_walk", name);
            case UNSUPPORTED -> Component.translatable("dropzone.message.animal_tag.unsupported", name);
        };
    }
}
