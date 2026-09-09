package com.dorosz.dropzone.social;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.network.PersonalityRosterPayload;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

@EventBusSubscriber(modid = Dropzone.MODID)
public final class PersonalityRegistry extends SimpleJsonResourceReloadListener {
    private static Map<ResourceLocation, PersonalityDefinition> personalities = Map.of();

    public PersonalityRegistry() {
        super(new Gson(), "personality");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, PersonalityDefinition> loaded = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
            PersonalityDefinition.CODEC.parse(JsonOps.INSTANCE, entry.getValue())
                    .resultOrPartial(error -> Dropzone.LOGGER.error("Couldn't parse personality {}: {}", entry.getKey(), error))
                    .ifPresent(definition -> loaded.put(entry.getKey(), definition));
        }
        personalities = Map.copyOf(loaded);

        if (ServerLifecycleHooks.getCurrentServer() != null) {
            PersonalityRosterPayload payload = new PersonalityRosterPayload(rosterEntries());
            for (ServerPlayer serverPlayer : ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayers()) {
                if (serverPlayer.connection.hasChannel(PersonalityRosterPayload.TYPE)) {
                    PacketDistributor.sendToPlayer(serverPlayer, payload);
                }
            }
        }
    }

    public static Optional<PersonalityDefinition> get(ResourceLocation id) {
        return Optional.ofNullable(personalities.get(id));
    }

    public static Map<ResourceLocation, PersonalityDefinition> all() {
        return personalities;
    }

    public static List<PersonalityRosterPayload.Entry> rosterEntries() {
        return personalities.entrySet().stream()
                .map(entry -> new PersonalityRosterPayload.Entry(entry.getKey().toString(), entry.getValue().displayName()))
                .sorted(Comparator.comparing(PersonalityRosterPayload.Entry::displayName))
                .toList();
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new PersonalityRegistry());
    }

    @SubscribeEvent
    static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer
                && serverPlayer.connection.hasChannel(PersonalityRosterPayload.TYPE)) {
            PacketDistributor.sendToPlayer(serverPlayer, new PersonalityRosterPayload(rosterEntries()));
        }
    }
}
